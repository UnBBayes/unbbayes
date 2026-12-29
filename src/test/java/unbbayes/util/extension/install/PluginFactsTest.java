package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginFacts.Leftover;
import unbbayes.util.extension.install.PluginShelf.Connection;
import unbbayes.util.extension.install.PluginShelf.Picture;

/** Tests what the page of a plug-in knows about it (#4071). The plug-ins are in real folders. */
public class PluginFactsTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;
	private Shelf shelf;

	@Before
	public void makeFolder() throws Exception {
		folder = new Folder(root.getRoot());
	}

	@After
	public void close() {
		if (shelf != null) {
			shelf.close();
		}
	}

	private void open(String... releases) throws Exception {
		shelf = new Shelf(folder, releases);
		shelf.check();
	}

	private PluginFacts facts(String name) {
		return shelf.shelf.getFacts(shelf.get(name));
	}

	private static String names(List<PluginEntry> all) {
		return all.stream().map(PluginEntry::getId).sorted().collect(Collectors.joining(", "));
	}

	private void came(String name, String version, String... needs) throws Exception {
		Folder.unzip(folder.program, name, Folder.manifest(name, version, "5.0.0", needs));
	}

	/** Each ZIP has a second plug-in, <code>part.NAME</code>, which needs the first one. */
	@Test
	public void whatComesInTheSameZipIsntNamed() throws Exception {
		String[] releases = { "base, 2.0.0", "user, 2.0.0, base 2.0.0", "other, 2.0.0, base 2.0.0" };
		folder.install(Folder.list(releases), "user 2.0.0");
		open(releases);
		assertEquals("", names(facts("base").getNeeds()));
		assertEquals("user", names(facts("base").getNeededBy()));
		assertEquals("other", names(facts("base").getNeededByOthers()));
		assertEquals("base", names(facts("user").getNeeds()));
		assertEquals("", names(facts("user").getNeededBy()));
		assertEquals("one that isn't installed", "base", names(facts("other").getNeeds()));
	}

	@Test
	public void withoutTheListNobodyKnowsWhatAnotherOneNeeds() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		shelf = new Shelf(folder, null, true, "alone, 2.0.0", "more, 1.0.0");
		shelf.check();
		assertFalse(facts("more").isKnown());
		assertTrue(facts("alone").isKnown());
		assertNull(facts("more").getAllChanges());
	}

	@Test
	public void theWayBackToTheOneThatCameWithUnBBayes() throws Exception {
		came("base", "2.0.0");
		String[] releases = { "base, 2.0.0", "base, 2.1.0" };
		folder.install(Folder.list(releases), "base 2.1.0");
		open(releases);
		assertEquals("2.1.0", shelf.get("base").getVersion());
		assertEquals("2.0.0", facts("base").getCameWith());
		assertEquals("2.0.0", facts("base").getBackTo());
		assertTrue("it is the way back, not a leftover", facts("base").getLeftovers().isEmpty());
		assertEquals("", names(facts("base").getKeeping()));
		shelf.run(() -> shelf.shelf.remove(shelf.get("base")));
		assertEquals(State.REMOVED, shelf.get("base").getState());
		assertEquals("the page still says where it goes", "2.0.0", facts("base").getBackTo());
		shelf.close();
		assertEquals("", shelf.restart());
		open(releases);
		assertEquals("2.0.0", shelf.get("base").getVersion());
		assertNull(facts("base").getBackTo());
		assertNull(facts("base").getCameWith());
		assertTrue(facts("base").isWithUnBBayes());
	}

	@Test
	public void thereIsNoWayBackWhileAnotherOneNeedsTheNewer() throws Exception {
		came("base", "2.0.0");
		String[] releases = { "base, 2.0.0", "base, 2.1.0", "user, 2.0.0, base 2.1.0" };
		folder.install(Folder.list(releases), "base 2.1.0", "user 2.0.0");
		open(releases);
		assertEquals("user", names(facts("base").getKeeping()));
		assertEquals("", names(facts("user").getKeeping()));
	}

	@Test
	public void anOlderCopyGoesAlone() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		Folder.unzip(folder.plugins, "alone-1.24.0", Folder.manifest("alone", "1.24.0", "4.0.0"));
		Folder.unzip(folder.plugins, "alone-1.9.0", Folder.manifest("alone", "1.9.0", "5.0.0"));
		open("alone, 2.0.0");
		List<Leftover> left = facts("alone").getLeftovers();
		assertEquals("[1.24.0 FOR_OLDER, 1.9.0 OLDER]", left.stream().map(each -> each.getVersion() + " " + each.getKind()).sorted().collect(Collectors.toList()).toString());
		Leftover old = left.stream().filter(each -> each.getKind() == Leftover.Kind.FOR_OLDER).findFirst().get();
		assertEquals("4", old.getUnBBayes());
		assertTrue(old.isRemovable());
		shelf.run(() -> shelf.shelf.remove(old));
		assertEquals("the plug-in itself stays", State.NOTHING, shelf.get("alone").getState());
		assertEquals(1, shelf.shelf.getLeaving());
		Leftover leaving = facts("alone").getLeftovers().stream().filter(Leftover::isLeaving).findFirst().get();
		assertEquals("1.24.0", leaving.getVersion());
		assertFalse(leaving.isRemovable());
		shelf.run(() -> shelf.shelf.undo(leaving));
		assertEquals(0, shelf.shelf.getLeaving());
		shelf.run(() -> shelf.shelf.remove(facts("alone").getLeftovers().stream().filter(each -> each.getVersion().equals("1.24.0")).findFirst().get()));
		shelf.close();
		String after = shelf.restart();
		assertTrue(after, after.contains("alone 2.0.0") && after.contains("alone 1.9.0") && !after.contains("1.24.0"));
	}

	/** UnBBayes brings a newer version than the one that the plug-in manager installed. That change has the plug-in's name, but isn't about it. */
	@Test
	public void anUnusedCopyThatWasInstalledGoesAlone() throws Exception {
		came("base", "2.0.0");
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "base, 2.1.0" };
		folder.install(Folder.list(releases), "base 1.0.0");
		open(releases);
		assertEquals("2.0.0", shelf.get("base").getVersion());
		assertEquals(State.CAN_UPDATE, shelf.get("base").getState());
		shelf.run(() -> shelf.shelf.remove(facts("base").getLeftovers().get(0)));
		shelf.await(() -> shelf.get("base").getState() != State.CHECKING);
		assertEquals("the update is still offered", State.CAN_UPDATE, shelf.get("base").getState());
		assertEquals(1, shelf.shelf.getLeaving());
		assertTrue(facts("base").getLeftovers().get(0).isLeaving());
		shelf.run(() -> shelf.shelf.undo(shelf.get("base")));
		assertEquals("nothing waits for the plug-in itself", 1, shelf.shelf.getLeaving());
		shelf.run(() -> shelf.shelf.undo(facts("base").getLeftovers().get(0)));
		assertEquals(0, shelf.shelf.getLeaving());
		shelf.run(() -> shelf.shelf.remove(facts("base").getLeftovers().get(0)));
		shelf.close();
		assertEquals("", shelf.restart());
		open(releases);
		assertEquals("2.0.0", shelf.get("base").getVersion());
		assertTrue(facts("base").getLeftovers().isEmpty());
	}

	/** The update takes the place of the unused copy, so nothing is left to say about that one. */
	@Test
	public void anUpdateTakesThePlaceOfTheUnusedCopy() throws Exception {
		came("base", "2.0.0");
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "base, 2.1.0" };
		folder.install(Folder.list(releases), "base 1.0.0");
		open(releases);
		shelf.await(() -> shelf.get("base").getOffer() != null);
		shelf.run(() -> shelf.shelf.get(java.util.Collections.singletonList(shelf.get("base"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertEquals(State.UPDATED, shelf.get("base").getState());
		assertTrue(facts("base").getLeftovers().isEmpty());
		assertEquals(0, shelf.shelf.getLeaving());
	}

	/** After a removal, the next copy in the user's own folder is used. When that one goes too, nothing is left. */
	@Test
	public void theNextCopyIsInTheSameFolder() throws Exception {
		folder.install(Folder.list("alone, 1.0.0"), "alone 1.0.0");
		Folder.unzip(folder.plugins, "alone-0.9.0", Folder.manifest("alone", "0.9.0", "5.0.0"));
		open("alone, 1.0.0");
		assertEquals("0.9.0", facts("alone").getBackTo());
		assertEquals(PluginFacts.Place.OWN, facts("alone").getNextPlace());
		shelf.run(() -> shelf.shelf.remove(shelf.get("alone")));
		assertEquals("0.9.0", facts("alone").getNext());
		shelf.run(() -> shelf.shelf.remove(facts("alone").getLeftovers().get(0)));
		assertNull(facts("alone").getNext());
		assertNull(facts("alone").getStaying());
		shelf.run(() -> shelf.shelf.undo(facts("alone").getLeftovers().get(0)));
		shelf.close();
		assertEquals("alone 0.9.0", shelf.restart().trim());
	}

	@Test
	public void theSameVersionTwice() throws Exception {
		came("solo", "2.0.0");
		Folder.unzip(folder.plugins, "solo-2.0.0", Folder.manifest("solo", "2.0.0", "5.0.0"));
		open("solo!, 2.0.0");
		assertEquals(1, facts("solo").getLeftovers().size());
		assertEquals(Leftover.Kind.TWICE, facts("solo").getLeftovers().get(0).getKind());
	}

	/** UnBBayes 4 uses that folder too, so nothing is changed there from here. */
	@Test
	public void aCopyInTheSharedFolderStays() throws Exception {
		Folder.unzip(folder.program, "alone-1.24.0", Folder.manifest("alone", "1.24.0", "4.0.0"));
		PluginCopy shared = PluginCopy.readSharedFolder(folder.program).get(0);
		assertTrue(shared.isShared());
		assertFalse(shared.isInProgram());
		assertFalse(shared.isChangeable());
		assertTrue(PluginCopy.readOtherFolder(folder.program).get(0).isInProgram());
	}

	@Test
	public void theAuthorOfOneThatWasAddedByHand() throws Exception {
		Folder.unzip(folder.plugins, "river-1.0.2", Folder.manifest("river", "1.0.2", "4.0.0").replace("<plugin id", "<plugin vendor=\"Ana Lima\" id"));
		Folder.unzip(folder.plugins, "soil-1.0.0", Folder.manifest("soil", "1.0.0", "5.0.0"));
		open("alone, 1.0.0");
		assertEquals("Ana Lima", facts("river").getAuthor());
		assertNull(facts("soil").getAuthor());
		assertEquals("river-1.0.2", facts("river").getFolder().getName());
		assertTrue(facts("river").getFolder().isDirectory());
		assertTrue("it isn't in use, and it can go", facts("river").isRemovable());
	}

	@Test
	public void theSizeOnThisComputerIsCountedOnce() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		open("alone, 2.0.0");
		long[] size = { 0 };
		shelf.run(() -> size[0] = shelf.shelf.getSizeOnDisk(shelf.get("alone")));
		assertEquals("not yet", -1, size[0]);
		shelf.await(() -> shelf.shelf.getSizeOnDisk(shelf.get("alone")) >= 0);
		shelf.run(() -> size[0] = shelf.shelf.getSizeOnDisk(shelf.get("alone")));
		long all = 0;
		for (java.io.File each : shelf.get("alone").getCopy().getFiles()) {
			try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(each.toPath())) {
				all += files.map(java.nio.file.Path::toFile).filter(java.io.File::isFile).mapToLong(java.io.File::length).sum();
			}
		}
		assertTrue(all > 0);
		assertEquals("both folders of its ZIP", all, size[0]);
	}

	@Test
	public void theReleaseIsShownInTheBrowser() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		open("alone, 2.0.0");
		assertEquals("https://github.com/UnBBayes/unbbayes/releases/tag/v1", facts("alone").getAllChanges().toString());
		assertEquals("2.0.0", facts("alone").getNewIn());
		assertTrue(facts("alone").getWhatsNew(Locale.ENGLISH).isEmpty());
	}

	private PluginScreenshot shot(int color) throws Exception {
		BufferedImage image = new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB);
		image.setRGB(3, 3, color);
		JSONObject text = new JSONObject().put("caption", new JSONObject().put("en", "What it shows")).put("file", new JSONObject().put("en", Shelf.picture(image)));
		return PluginScreenshot.read(new JSONArray().put(text).get(0), null, Locale.ENGLISH);
	}

	private Picture.Kind look(PluginScreenshot shot) throws Exception {
		shelf.await(() -> shelf.shelf.getPicture(shot).getKind() != Picture.Kind.LOADING);
		return shelf.shelf.getPicture(shot).getKind();
	}

	@Test
	public void aPictureComesWhenItIsShownAndIsKept() throws Exception {
		PluginScreenshot shot = shot(0x123456);
		open("alone, 2.0.0");
		assertFalse("nobody looked yet", new java.io.File(folder.plugins.getParentFile(), "plugin-pictures").exists());
		assertEquals(Picture.Kind.READY, look(shot));
		assertEquals(30, ((BufferedImage) shelf.shelf.getPicture(shot).getImage()).getWidth());
		shelf.close();
		shelf = new Shelf(folder, null, true, "alone, 2.0.0");
		shelf.check();
		assertEquals("the next time also without the internet", Picture.Kind.READY, look(shot));
	}

	@Test
	public void withoutTheInternetItIsTriedAgainLater() throws Exception {
		PluginScreenshot shot = shot(0x234567);
		open("alone, 2.0.0");
		shelf.run(() -> shelf.setConnection(Connection.OFFLINE));
		assertEquals(Picture.Kind.NEEDS_INTERNET, look(shot));
		shelf.check();
		assertEquals(Picture.Kind.READY, look(shot));
	}

	@Test
	public void aPictureThatIsntThePublishedOneIsLeftOut() throws Exception {
		PluginScreenshot shot = shot(0x345678);
		open("alone, 2.0.0");
		shelf.corrupt(shot.getSha256());
		assertEquals(Picture.Kind.UNUSABLE, look(shot));
		assertNull(shelf.shelf.getPicture(shot).getImage());
	}
}
