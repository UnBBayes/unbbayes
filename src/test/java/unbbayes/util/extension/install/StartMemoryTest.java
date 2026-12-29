package unbbayes.util.extension.install;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.install.PluginEntry.Problem;

/** What the message at the start of UnBBayes 5 names, one test for each row of the design page's table (#4072). */
public class StartMemoryTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;
	private Shelf shelf;
	private StartMemory memory;

	@Before
	public void makeFolder() throws Exception {
		folder = new Folder(root.getRoot());
		memory = StartMemory.read(folder.plugins);
	}

	@After
	public void close() {
		if (shelf != null) {
			shelf.close();
		}
	}

	/** A plug-in in the folder that UnBBayes 4 uses too. */
	private void old(String folderName, String id, String version) throws Exception {
		Folder.unzip(folder.getShared(), folderName, Folder.manifest(id, version, "4.0.0"));
	}

	private void fiveOldPlugins() throws Exception {
		old("a", "org.a", "1.3.2");
		old("b", "org.b", "0.1.1");
		old("c", "org.c", "1.3.2");
		old("d", "org.d", "1.2.2");
		old("e", "org.e", "1.0.2");
	}

	private String named() throws Exception {
		if (shelf != null) {
			shelf.close();
		}
		shelf = new Shelf(folder, null, true); // without the internet: what is named doesn't depend on the list
		List<PluginEntry> named = memory.named(shelf.shelf);
		return named.stream().map(each -> each.getId() + " " + each.getVersion() + " " + each.getProblem()).collect(Collectors.joining(", "));
	}

	@Test
	public void fivePluginsMadeFor4AreAllNamed() throws Exception {
		fiveOldPlugins();
		assertEquals("org.a 1.3.2 MADE_FOR_OLDER, org.b 0.1.1 MADE_FOR_OLDER, org.c 1.3.2 MADE_FOR_OLDER, org.d 1.2.2 MADE_FOR_OLDER, "
				+ "org.e 1.0.2 MADE_FOR_OLDER", named());
	}

	/** Row 1: the newest copy is in use, and an older one made for UnBBayes 4 is left out. So the message still names five. */
	@Test
	public void anOlderCopyOfAPluginThatIsInUseIsNotNamed() throws Exception {
		fiveOldPlugins();
		Folder.unzip(folder.program, "mebn-2.0.0", Folder.manifest("mebn", "2.0.0", "5.0.0"));
		old("mebn-1.24.0", "mebn", "1.24.0");
		assertEquals(5, named().split(", ").length);
		assertFalse(named().contains("mebn"));
	}

	/** Row 2: the newest copy can't be used, and an older one is in use in its place. */
	@Test
	public void aNewestCopyThatCanNotBeUsedIsNamed() throws Exception {
		Folder.unzip(folder.program, "lib-2.0.0", Folder.manifest("lib", "2.0.0", "5.0.0"));
		Folder.unzip(folder.plugins, "lib-3.0.0", Folder.manifest("lib", "3.0.0", "6.0.0"));
		assertEquals("lib 2.0.0 " + Problem.NEWEST_NEEDS_UNBBAYES, named());
	}

	/** Row 3: no copy can be used. It is named once, with its newest version. */
	@Test
	public void aPluginWithNoUsableCopyIsNamedOnceWithItsNewestVersion() throws Exception {
		old("x-1.0.0", "org.x", "1.0.0");
		old("x-1.1.0", "org.x", "1.1.0");
		assertEquals("org.x 1.1.0 MADE_FOR_OLDER", named());
	}

	@Test
	public void aPluginThatTheUserRemovedIsNotNamed() throws Exception {
		old("x", "org.x", "1.0.0");
		memory.getRemoved().add("org.x 1.0.0");
		assertEquals("", named());
		old("x-added", "org.x", "1.1.0"); // added again by hand
		assertEquals("org.x 1.1.0 MADE_FOR_OLDER", named());
	}

	@Test
	public void theMessageComesBackOnlyWhenItWouldNameSomethingElse() throws Exception {
		old("x", "org.x", "1.0.0");
		named();
		assertTrue(memory.isNews(memory.named(shelf.shelf)));
		memory.tell(memory.named(shelf.shelf));
		memory = StartMemory.read(folder.plugins);
		assertFalse("the next start says nothing", memory.isNews(memory.named(shelf.shelf)));
		old("y", "org.y", "1.0.0");
		named();
		assertTrue(memory.isNews(memory.named(shelf.shelf)));
	}

	/** After one of the things that the message told is resolved, the others aren't news again (#4558). */
	@Test
	public void aResolvedPluginIsNotNews() throws Exception {
		old("x", "org.x", "1.0.0");
		old("y", "org.y", "1.0.0");
		named();
		List<PluginEntry> both = memory.named(shelf.shelf);
		memory.tell(both);
		assertFalse(memory.isNews(both.subList(0, 1)));
		assertFalse("nothing left", memory.isNews(both.subList(0, 0)));
		memory.tell(both.subList(0, 1));
		assertTrue("back after it was resolved", memory.isNews(both));
	}

	/** What a start changed is kept in the file for the window (#4558). */
	@Test
	public void theChangesAreKeptUntilTheyAreSaid() {
		StartMemory memory = StartMemory.read(folder.plugins);
		memory.getChanged().put("updated", new StartMemory.Change("1.0.0", false));
		memory.getChanged().put("installed", new StartMemory.Change(null, false));
		memory.getChanged().put("removed", new StartMemory.Change("2.0.0", true));
		memory.write();
		assertEquals(memory.getChanged(), StartMemory.read(folder.plugins).getChanged());
	}

	/** What was kept of the version that went is remembered with its change, also when a name starts like another one (#4558). */
	@Test
	public void theKeptFilesGoWithTheirChange() throws Exception {
		memory.getChanged().put("a", new StartMemory.Change("1.0.0", false));
		memory.getChanged().put("a-b", new StartMemory.Change("2.0.0", true));
		memory.write();
		Folder.unzip(folder.plugins, ".replaced/a-b-2.0.0-0a1b2c3d/files", Folder.manifest("a-b", "2.0.0", "5.0.0"));
		PluginStart.rememberKept(folder.plugins, KeptFiles.keep(folder.plugins, root.newFolder("kept"), true, new Disk()));
		assertEquals(null, StartMemory.read(folder.plugins).getChanged().get("a").kept());
		assertTrue(StartMemory.read(folder.plugins).getChanged().get("a-b").kept().endsWith("a-b-2.0.0"));
	}

	/** A user who never looks isn't told at the next start, in the line, the box or the rows (#4558). */
	@Test
	public void theNextStartForgetsWhatTheStartBeforeChanged() {
		memory.getChanged().put("updated", new StartMemory.Change("1.0.0", false));
		memory.write();
		PluginStart.run(folder.plugins, folder.program, null, org.java.plugin.registry.Version.parse("5.0.0"));
		assertTrue(StartMemory.read(folder.plugins).getChanged().isEmpty());
	}

	/** <i>Update all</i> and the restart write only in UnBBayes 5's folder, so UnBBayes 4 keeps every plug-in (#4072). */
	@Test
	public void updateAllLeavesTheFolderOfUnBBayes4AsItIs() throws Exception {
		old("alone-1.0.0", "alone", "1.0.0");
		old("river", "org.river", "1.0.2");
		byte[] before = Files.readAllBytes(new File(folder.getShared(), "alone-1.0.0/plugin.xml").toPath());
		List<String> names = list(folder.getShared());
		folder.install(Folder.list("alone, 2.0.0"), "alone 2.0.0");
		assertEquals("alone 2.0.0", folder.installed());
		assertEquals(names, list(folder.getShared()));
		assertArrayEquals(before, Files.readAllBytes(new File(folder.getShared(), "alone-1.0.0/plugin.xml").toPath()));
	}

	private static List<String> list(File dir) throws Exception {
		try (Stream<java.nio.file.Path> all = Files.walk(dir.toPath())) {
			return all.map(each -> dir.toPath().relativize(each).toString()).sorted().collect(Collectors.toList());
		}
	}
}
