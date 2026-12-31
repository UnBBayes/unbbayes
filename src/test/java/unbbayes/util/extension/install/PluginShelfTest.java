package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.install.PluginEntry.Problem;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf.Blocked;
import unbbayes.util.extension.install.PluginShelf.Connection;

/** What the plug-in manager's window shows and does, with a server on this computer (#4069). */
public class PluginShelfTest {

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

	private static String names(List<PluginEntry> all) {
		return all.stream().map(PluginEntry::getId).sorted().collect(Collectors.joining(", "));
	}

	private void assertState(String name, State state) {
		assertEquals(name, state, shelf.get(name).getState());
	}

	/** The check of the whole way in #4069: a UnBBayes 5 that starts with old plug-ins, <i>Update all</i>, and one restart. */
	@Test
	public void updateAllAndOneRestartLeaveEveryPluginInUse() throws Exception {
		Folder.unzip(folder.program, "base", Folder.manifest("base", "2.0.0", "5.0.0"));
		Folder.unzip(folder.plugins, "user-1.3.0", Folder.manifest("user", "1.3.0", "4.0.0", "base 1.0.0"));
		Folder.unzip(folder.plugins, "alone-1.0.0", Folder.manifest("alone", "1.0.0", "4.0.0"));
		Folder.unzip(folder.plugins, "river-1.0.2", Folder.manifest("org.river", "1.0.2", "4.0.0"));
		open("base, 2.0.0", "base, 2.1.0", "user, 2.0.0, base 2.1.0", "alone, 2.0.0");

		assertEquals("alone, base, user", names(shelf.shelf.getUpdatable()));
		assertEquals(Problem.MADE_FOR_OLDER, shelf.get("user").getProblem());
		assertEquals("4", shelf.get("user").getProblemVersion());
		assertNull("it is in use", shelf.get("base").getProblem());
		assertEquals("base", names(shelf.get("user").getOffer().getAlsoUpdated()));
		assertState("org.river", State.NOTHING);
		assertTrue(shelf.get("org.river").isByHand());

		shelf.run(() -> shelf.shelf.getAll());
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		for (String each : new String[] { "alone", "base", "user" }) {
			assertState(each, State.UPDATED);
		}
		assertTrue("nothing is left to update", shelf.shelf.getUpdatable().isEmpty());
		shelf.close();

		folder.restart();
		open("base, 2.1.0", "user, 2.0.0, base 2.1.0", "alone, 2.0.0");
		for (String each : new String[] { "alone", "base", "user" }) {
			assertNull(each + " is in use", shelf.get(each).getProblem());
			assertState(each, State.NOTHING);
			assertEquals(each.equals("base") ? "2.1.0" : "2.0.0", shelf.get(each).getVersion());
		}
		assertEquals("no version for UnBBayes 5 is known", Problem.MADE_FOR_OLDER, shelf.get("org.river").getProblem());
	}

	/** A plug-in that the loader couldn't start needs attention, and one that did start doesn't (#4558). */
	@Test
	public void aPluginThatDidNotStartNeedsAttention() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		open("alone, 2.0.0");
		assertNull(shelf.get("alone").getProblem());
		shelf.run(() -> shelf.shelf.setNotStarted(Collections.singleton("alone"), Collections.<String, String> emptyMap()));
		assertEquals(Problem.DIDNT_START, shelf.get("alone").getProblem());
		assertTrue("it can be removed, which is what the sentence says to do", shelf.get("alone").isRemovable());
	}

	/** One that needs a plug-in that didn't start needs attention too, and says which (#4558). */
	@Test
	public void aPluginThatNeedsOneThatDidNotStartNeedsAttention() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		open("alone, 2.0.0");
		shelf.run(() -> shelf.shelf.setNotStarted(Collections.<String> emptySet(), Collections.singletonMap("alone", "base")));
		assertEquals(Problem.NEEDS_UNUSABLE, shelf.get("alone").getProblem());
		assertEquals("base", shelf.get("alone").getProblemName());
	}

	@Test
	public void theTextsSayWhereItStands() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		open("alone, 2.0.0", "more, 1.0.0");
		assertTrue(shelf.get("alone").isInstalled());
		assertFalse(shelf.get("more").isInstalled());
		assertState("more", State.CAN_INSTALL);
		assertEquals("Name of more", shelf.get("more").getName(Locale.ENGLISH));
		assertEquals("Nome de more", shelf.get("more").getName(new Locale("pt", "BR")));
		assertEquals("another language shows English", "Name of more", shelf.get("more").getName(Locale.FRENCH));
		assertFalse(shelf.get("more").isByHand());
	}

	/** Without the internet, what is installed is there, and nothing is called up to date or can be clicked. */
	@Test
	public void withoutTheList() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		shelf = new Shelf(folder, null, true, "alone, 2.0.0");
		shelf.check();
		assertEquals(Connection.OFFLINE, shelf.shelf.getConnection());
		assertState("alone", State.NOTHING);
		assertEquals("2.0.0", shelf.get("alone").getVersion());
		assertTrue(shelf.shelf.getUpdatable().isEmpty());
	}

	/** An update that stops another plug-in is offered in its row only. */
	@Test
	public void updateAllLeavesOutWhatWouldStopAnother() throws Exception {
		folder.install(Folder.list("base, 2.0.0", "strict, 2.0.0, base 2.0.0", "alone, 2.0.0"), "strict 2.0.0", "alone 2.0.0");
		open("base, 2.0.0", "base, 3.0.0", "strict, 2.0.0, base 2.0.0", "alone, 2.1.0");
		assertEquals("alone", names(shelf.shelf.getUpdatable()));
		assertState("base", State.CAN_UPDATE);
		assertEquals("strict", names(shelf.get("base").getOffer().getStopping()));
		assertTrue(shelf.get("base").getOffer().isCertain());

		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("base"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("base", State.UPDATED);
		assertNull("the user knows it, and it is still in use", shelf.get("strict").getProblem());
	}

	@Test
	public void installBringsWhatItNeedsAndUndoTakesItBack() throws Exception {
		open("base, 2.0.0", "user, 2.0.0, base 2.0.0");
		assertEquals("base", names(shelf.get("user").getOffer().getAlsoInstalled()));
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("user"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("user", State.INSTALLED);
		assertState("base", State.INSTALLED);
		assertFalse("it keeps its place", shelf.get("user").isInstalled());
		assertEquals("user", names(shelf.get("base").getTakenBackWith()));
		shelf.run(() -> shelf.shelf.undo(shelf.get("user")));
		assertState("user", State.CAN_INSTALL);
		assertState("base", State.CAN_INSTALL);
		folder.restart();
		assertEquals("", folder.installed());
	}

	@Test
	public void removeTakesThoseThatNeedIt() throws Exception {
		PluginList list = Folder.list("base, 2.0.0", "user, 2.0.0, base 2.0.0");
		folder.install(list, "user 2.0.0");
		open("base, 2.0.0", "user, 2.0.0, base 2.0.0");
		assertTrue(shelf.get("base").isRemovable());
		assertEquals("base, user", names(shelf.shelf.getRemovedWith(shelf.get("base")).getRemoved()));
		shelf.run(() -> shelf.shelf.remove(shelf.get("base")));
		assertState("base", State.REMOVED);
		assertState("user", State.REMOVED);
		shelf.run(() -> shelf.shelf.undo(shelf.get("base")));
		assertState("base", State.NOTHING);
		assertState("user", State.NOTHING);
		shelf.run(() -> shelf.shelf.remove(shelf.get("user")));
		folder.restart();
		assertEquals("base 2.0.0", folder.installed());
	}

	/** @return the manifest of a plug-in that names its UnBBayes with <code>match="greater-or-equal"</code>, as many of UnBBayes 4 do */
	private static String orNewer(String id, String core) {
		return Folder.manifest(id, "1.0.0", core).replace("plugin-version=\"" + core + "\"", "plugin-version=\"" + core + "\" match=\"greater-or-equal\"");
	}

	/**
	 * #5116: the loader refuses a plug-in made for another major version of UnBBayes, also one that says it is good for that version or a
	 * newer one, so the manager must say so: one of ours or added by hand, with the list, without it and without internet.
	 */
	@Test
	public void oneThatSaysUnBBayes4OrNewerIsOneOfUnBBayes4() throws Exception {
		Folder.unzip(folder.plugins, "mine-1.0.0", orNewer("org.mine", "4.0.0"));
		Folder.unzip(folder.plugins, "alone-1.0.0", orNewer("alone", "4.0.0"));
		for (String when : new String[] { "before the list is read", "with the list", "without internet" }) {
			shelf = new Shelf(folder, null, when.startsWith("without"), "alone, 2.0.0");
			if (!when.startsWith("before")) {
				shelf.check();
			}
			for (String name : new String[] { "org.mine", "alone" }) {
				assertEquals(when + ", " + name, Problem.MADE_FOR_OLDER, shelf.get(name).getProblem());
				assertEquals("4", shelf.get(name).getProblemVersion());
			}
			shelf.shelf.close();
			shelf = null;
		}
	}

	@Test
	public void oneThatSaysThisUnBBayesOrNewerIsInUse() throws Exception {
		Folder.unzip(folder.plugins, "mine-1.0.0", orNewer("org.mine", "5.0.0"));
		open("base, 2.0.0");
		assertNull(shelf.get("org.mine").getProblem());
	}

	@Test
	public void byHandCanBeRemovedAndTakenBack() throws Exception {
		Folder.unzip(folder.plugins, "river-1.0.2", Folder.manifest("org.river", "1.0.2", "4.0.0"));
		open("base, 2.0.0");
		shelf.run(() -> shelf.shelf.remove(shelf.get("org.river")));
		assertState("org.river", State.REMOVED);
		shelf.run(() -> shelf.shelf.undo(shelf.get("org.river")));
		assertState("org.river", State.NOTHING);
	}

	/** A copy that was installed here once doesn't count when UnBBayes comes with a newer one, which is in use. */
	@Test
	public void theNewerCopyInTheProgramIsUpToDate() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		Folder.unzip(folder.program, "alone", Folder.manifest("alone", "2.1.0", "5.0.0"));
		open("alone, 2.0.0", "alone, 2.1.0");
		assertUpToDate("2.1.0");
	}

	@Test
	public void theNewerCopyAddedByHandIsUpToDate() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		Folder.unzip(folder.plugins, "alone by hand", Folder.manifest("alone", "2.1.0", "5.0.0"));
		open("alone, 2.0.0", "alone, 2.1.0");
		assertUpToDate("2.1.0");
	}

	private void assertUpToDate(String version) {
		assertEquals(version, shelf.get("alone").getVersion());
		assertState("alone", State.NOTHING);
		assertTrue(shelf.shelf.getUpdatable().isEmpty());
	}

	/** The other way round: an old copy in the program's folder beside the one in use, and both older than the published one. */
	@Test
	public void theCopyInUseCanBeUpdated() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		Folder.unzip(folder.program, "alone", Folder.manifest("alone", "1.9.0", "5.0.0"));
		open("alone, 2.0.0", "alone, 2.1.0");
		assertEquals("2.0.0", shelf.get("alone").getVersion());
		assertState("alone", State.CAN_UPDATE);
	}

	/** Remove takes the copy that the card names, and the older one is there after the restart. */
	@Test
	public void removeTakesTheCopyThatIsShown() throws Exception {
		Folder.unzip(folder.plugins, "river-1.0.0", Folder.manifest("org.river", "1.0.0", "4.0.0"));
		Folder.unzip(folder.plugins, "river-1.1.0", Folder.manifest("org.river", "1.1.0", "4.0.0"));
		open("base, 2.0.0");
		assertEquals("1.1.0", shelf.get("org.river").getVersion());
		shelf.run(() -> shelf.shelf.remove(shelf.get("org.river")));
		assertState("org.river", State.REMOVED);
		shelf.close();
		folder.restart();
		open("base, 2.0.0");
		assertEquals("1.0.0", shelf.get("org.river").getVersion());
		assertTrue(shelf.get("org.river").isRemovable());
	}

	/** The download of a closed window can still end when the next one has saved something. It changes nothing there. */
	@Test
	public void theDownloadOfAClosedWindowChangesNothing() throws Exception {
		Shelf old = new Shelf(folder, "other, 1.0.0", "alone, 1.0.0");
		try {
			old.check();
			old.hold("other");
			old.run(() -> old.shelf.get(Collections.singletonList(old.get("other"))));
			old.await(() -> old.get("other").getDone() > 0); // half of it is there
			old.closeWindow();
			open("other, 1.0.0", "alone, 1.0.0");
			// the same one again, and one that the old window doesn't know about
			shelf.run(() -> shelf.shelf.get(java.util.Arrays.asList(shelf.get("alone"), shelf.get("other"))));
			shelf.await(() -> shelf.shelf.getBatch().isEmpty());
			old.letGo();
			old.awaitDownloads();
			assertState("alone", State.INSTALLED);
			assertState("other", State.INSTALLED);
			folder.restart();
			assertEquals("alone 1.0.0, other 1.0.0", folder.installed());
		} finally {
			old.letGo();
			old.close();
		}
	}

	/** Another plug-in can bring a version that isn't the newest. The row names the one that comes. */
	@Test
	public void theRowNamesTheVersionThatComes() throws Exception {
		folder.install(Folder.list("base, 2.0.0"), "base 2.0.0");
		open("base, 2.0.0", "base, 2.1.0", "base, 3.0.0", "user, 1.0.0, base 2.1.0");
		assertEquals("3.0.0", shelf.get("base").getNewVersion());
		shelf.corrupt("base-2.1.0");
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("user"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("base", State.FAILED);
		assertEquals("Not installed, because it needs this one", "2.1.0", shelf.get("user").getFailedWith().getNewVersion());

		shelf.repair();
		shelf.run(() -> shelf.shelf.get(shelf.shelf.getFailed())); // the same versions again: 3.0.0 wouldn't fit
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("base", State.UPDATED);
		assertEquals("2.1.0", shelf.get("base").getNewVersion());
		shelf.run(() -> shelf.shelf.undo(shelf.get("base"))); // and user with it
		assertState("base", State.CAN_UPDATE);
		assertEquals("3.0.0", shelf.get("base").getNewVersion());
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("user"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		folder.restart();
		assertEquals("base 2.1.0, user 1.0.0", folder.installed());
	}

	/** One that waits for the restart, and that a later update stops, isn't there after the restart. So it doesn't wait any more. */
	@Test
	public void anUpdateTakesBackAWaitingOneThatItStops() throws Exception {
		folder.install(Folder.list("base, 2.0.0"), "base 2.0.0");
		open("base, 2.0.0", "base, 3.0.0", "strict, 1.0.0, base 2.0.0");
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("strict"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("strict", State.INSTALLED);
		assertEquals("strict", names(shelf.get("base").getOffer().getStopping()));
		assertNull(shelf.get("strict").getVersion());
		assertEquals("for the question", "1.0.0", shelf.get("strict").getNextVersion());

		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("base"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("base", State.UPDATED);
		assertFalse("it says that it comes: " + shelf.get("strict").getState(), shelf.get("strict").getState() == State.INSTALLED);
		folder.restart();
		assertEquals("base 3.0.0", folder.installed());
	}

	/** The same while it is still downloaded: that download stops, and the update goes on. */
	@Test
	public void anUpdateStopsTheDownloadOfOneThatItStops() throws Exception {
		folder.install(Folder.list("base, 2.0.0"), "base 2.0.0");
		open("base, 2.0.0", "base, 3.0.0", "strict, 1.0.0, base 2.0.0");
		shelf.hold("strict");
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("strict"))));
		shelf.await(() -> shelf.get("strict").getDone() > 0);
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("base"))));
		shelf.letGo();
		shelf.await(() -> shelf.shelf.getBatch().isEmpty() && shelf.get("base").getState() == State.UPDATED);
		assertNull(shelf.get("strict").getFailure());
		folder.restart();
		assertEquals("base 3.0.0", folder.installed());
	}

	/** One that fails doesn't stop the others, except those that need it. */
	@Test
	public void oneThatFailsStopsOnlyThoseThatNeedIt() throws Exception {
		open("base, 2.0.0", "user, 2.0.0, base 2.0.0", "alone, 2.0.0");
		shelf.corrupt("base-2.0.0");
		shelf.run(() -> shelf.shelf.get(java.util.Arrays.asList(shelf.get("user"), shelf.get("alone"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("alone", State.INSTALLED);
		assertEquals(PluginInstallException.Kind.WRONG_FILE, shelf.get("base").getFailure());
		assertNull(shelf.get("base").getFailedWith());
		assertEquals(shelf.get("base"), shelf.get("user").getFailedWith());
		assertEquals("base, user", names(shelf.shelf.getFailed()));
		shelf.repair();
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("user"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("user", State.INSTALLED);
		assertTrue(shelf.shelf.getFailed().isEmpty());
	}

	/** What is ready stays, and the same plug-in can be asked for again at once. */
	@Test
	public void cancelKeepsWhatIsReady() throws Exception {
		open("alone, 2.0.0", "other, 2.0.0");
		shelf.hold("other-2.0.0");
		shelf.run(() -> shelf.shelf.get(java.util.Arrays.asList(shelf.get("alone"), shelf.get("other"))));
		shelf.await(() -> shelf.get("alone").getState() == State.INSTALLED && shelf.get("other").getState() == State.DOWNLOADING);
		assertEquals("alone, other", names(shelf.shelf.getBatch()));
		shelf.run(() -> shelf.shelf.cancel());
		assertState("alone", State.INSTALLED);
		assertState("other", State.CAN_INSTALL);
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("other"))));
		shelf.letGo();
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertState("other", State.INSTALLED);
		folder.restart();
		assertEquals("alone 2.0.0, other 2.0.0", folder.installed());
	}

	@Test
	public void partsOfUnBBayesArentListed() throws Exception {
		Folder.unzip(folder.program, "unbbayes.io.NetIO", Folder.manifest("unbbayes.io.NetIO", "5.0.0", "5.0.0"));
		Folder.unzip(folder.plugins, "unbbayes.io.NetIO", Folder.manifest("unbbayes.io.NetIO", "5.0.0", "5.0.0"));
		open("alone, 2.0.0");
		assertEquals("alone", names(shelf.shelf.getEntries()));
	}

	@Test
	public void aNewerVersionForANewerUnBBayesIsNamed() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		open("alone, 2.0.0", "alone@5.1.0, 2.2.0");
		assertState("alone", State.NEEDS_NEWER_UNBBAYES);
		assertEquals("2.2.0", shelf.get("alone").getForNewer());
		assertEquals("5.1", shelf.get("alone").getNewerUnBBayes());
	}

	/** Two open programs: only the first one may change plug-ins. */
	@Test
	public void nothingCanBeChangedWhileAnotherOneDoes() throws Exception {
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		shelf = new Shelf(folder, Blocked.ANOTHER_OPEN, false, "alone, 2.1.0");
		shelf.check();
		shelf.run(() -> shelf.shelf.get(Collections.singletonList(shelf.get("alone"))));
		assertState("alone", State.CAN_UPDATE);
		shelf.run(() -> shelf.shelf.remove(shelf.get("alone")));
		assertState("alone", State.CAN_UPDATE);
	}

	@Test
	public void theTextsInsideUnBBayesCanBeRead() {
		assertEquals("Learning", PluginPage.readAll().get("unbbayes.learning").getName(Locale.ENGLISH));
		assertEquals("the same folders as in the repository", new java.io.File("plugin-pages").list((dir, name) -> new java.io.File(dir, name + "/page.json").isFile()).length,
				PluginPage.readAll().size());
	}

	/** The plan for two together takes a version that isn't the newest one. Update all has to ask for that plan (review of #4468). */
	@Test
	public void updateAllMakesThePlanThatItShowed() throws Exception {
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "base, 3.0.0", "user, 1.0.0, base 2.0.0", "user, 2.0.0", "user, 3.0.0, base 1.0.0" };
		folder.install(Folder.list(releases), "base 2.0.0", "user 1.0.0");
		open(releases);
		assertEquals("base, user", names(shelf.shelf.getUpdatable()));
		shelf.run(shelf.shelf::getAll);
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertEquals("base 3.0.0, user 2.0.0", shelf.restart());
	}
}
