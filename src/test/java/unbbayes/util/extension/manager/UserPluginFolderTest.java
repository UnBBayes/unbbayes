package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.PluginDescriptor;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.util.extension.loader.TinyPlugins;

/**
 * #1782: the app image is read-only, so plug-ins load from the app's own plug-in folder and from a per-user folder
 * (<code>~/.unbbayes/plugins</code>), which is created on first start.
 * #3421: of several copies of a plug-in, the newest one that can be used loads, whichever folder it is in.
 */
@RunWith(Parameterized.class)
public class UserPluginFolderTest {

	/** Each test runs with JPF's loader and with ours (#2395). */
	@Parameters(name = "{0}")
	public static Object[] loaders() {
		return new Object[] { "jpf", "own" };
	}

	@Parameter
	public String pluginLoader;

	@Before
	public void chooseTheLoader() {
		TinyPlugins.use(pluginLoader);
	}

	@After
	public void leaveTheLoader() {
		TinyPlugins.reset();
	}

	private static final String CORE = "unbbayes.util.extension.core";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private void plugin(File plugins, String folder, String id, String version, String... needs) throws IOException {
		File dir = new File(plugins, folder);
		dir.mkdirs();
		String xml = "<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"" + version + "\">" + (needs.length == 0 ? "" : "<requires>");
		for (String need : needs) {
			String[] parts = need.split(" ");
			xml += "<import plugin-id=\"" + parts[0] + "\" plugin-version=\"" + parts[1] + "\" match=\"compatible\"/>";
		}
		xml += (needs.length == 0 ? "" : "</requires>") + "</plugin>\n";
		Files.write(new File(dir, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}

	private UnBBayesPluginContextHolder holder(File app, File user) {
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(app.getAbsolutePath());
		holder.setUserPluginsDirectory(user);
		return holder;
	}

	@Test
	public void pluginsLoadFromBothFolders() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "bundled", "test.bundled", "1.0.0");
		plugin(user, "mine", "test.mine", "1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		h.publishPlugins();
		assertNotNull(h.getPluginManager().getRegistry().getPluginDescriptor("test.bundled"));
		assertNotNull(h.getPluginManager().getRegistry().getPluginDescriptor("test.mine"));
	}

	@Test
	public void theUserFolderIsCreatedOnFirstStart() throws IOException {
		File app = tmp.newFolder("app");
		File user = new File(tmp.getRoot(), "home/.unbbayes/plugins");
		assertFalse(user.exists());
		holder(app, user).publishPlugins();
		assertTrue(user.isDirectory());
	}

	/** Publishes, and returns what the console says. */
	private static String publish(UnBBayesPluginContextHolder holder) throws IOException {
		PrintStream err = System.err;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		System.setErr(new PrintStream(out, true));
		try {
			holder.publishPlugins();
		} finally {
			System.setErr(err);
		}
		return out.toString();
	}

	private static String loaded(UnBBayesPluginContextHolder holder, String id) {
		PluginDescriptor plugin = holder.getPluginManager().getRegistry().getPluginDescriptor(id);
		return plugin.getVersion() + " " + new File(plugin.getLocation().getPath()).getParentFile().getName();
	}

	/** By number and not by letter, so 1.10.0 is newer than 1.9.0; and nothing for the user to do, so no notice. */
	@Test
	public void theNewestCopyLoadsWhereverItIs() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "a", "test.user.newer", "1.0.0");
		plugin(user, "b", "test.user.newer", "2.0.0");
		plugin(app, "c", "test.app.newer", "1.10.0");
		plugin(user, "d", "test.app.newer", "1.9.0");
		plugin(user, "e-1.23.1", "test.both.user", "1.23.1");
		plugin(user, "e-1.23.2", "test.both.user", "1.23.2");
		plugin(app, "f-1.10.0", "test.both.app", "1.10.0");
		plugin(app, "f-1.9.0", "test.both.app", "1.9.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		String said = publish(h);
		assertEquals("2.0.0 b", loaded(h, "test.user.newer"));
		assertEquals("1.10.0 c", loaded(h, "test.app.newer"));
		assertEquals("1.23.2 e-1.23.2", loaded(h, "test.both.user"));
		assertEquals("1.10.0 f-1.10.0", loaded(h, "test.both.app"));
		assertTrue(said, said.contains(new File(user, "e-1.23.1").getAbsolutePath() + " (version 1.23.1) was not loaded: version 1.23.2 of"
				+ " test.both.user is used, from " + new File(user, "e-1.23.2").getAbsolutePath()));
		assertEquals("one line for each", 4, said.split("was not loaded", -1).length - 1);
		assertEquals(Collections.emptyList(), h.takeUnshownPluginProblems());
		assertEquals("a reload doesn't say it again", "", publish(h));
	}

	@Test
	public void theInstalledCopyLoadsIfTheVersionIsTheSame() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "z", "test.same", "1.0.0");
		plugin(user, "a", "test.same", "1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		assertEquals("1.0.0 z", loaded(h, "test.same"));
		assertEquals(Collections.emptyList(), h.takeUnshownPluginProblems());
	}

	/** <i>Reload Plugins</i>, after a newer copy was unzipped into the user's folder: what runs can't be replaced. */
	@Test
	public void aNewerCopyWaitsForTheNextStart() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "p1", "test.p", "1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		plugin(user, "p2", "test.p", "1.1.0");
		String said = publish(h);
		assertEquals("1.0.0 p1", loaded(h, "test.p"));
		assertEquals(Collections.singletonList("version 1.1.0 of the plug-in test.p is not used yet: version 1.0.0 is running. Close UnBBayes and"
				+ " start it again to use version 1.1.0."), h.takeUnshownPluginProblems());
		assertFalse(said, said.contains("was not loaded"));

		UnBBayesPluginContextHolder next = holder(app, user);
		publish(next);
		assertEquals("1.1.0 p2", loaded(next, "test.p"));
	}

	/** Somebody can start UnBBayes 4 and 5 with the same folder of their own. */
	@Test
	public void aCopyForANewerUnBBayesGivesWayAndTheNoticeSaysSo() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(user, "p-1.0.0", "test.p", "1.0.0", CORE + " 4.40.0");
		plugin(user, "p-1.2.0", "test.p", "1.2.0", CORE + " 4.50.0");
		plugin(user, "p-2.0.0", "test.p", "2.0.0", CORE + " 5.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		String said = publish(h);
		assertEquals("1.2.0 p-1.2.0", loaded(h, "test.p"));
		assertEquals(Collections.singletonList("version 2.0.0 of the plug-in test.p is not used: it needs UnBBayes 5.0.0 or newer, and this is"
				+ " UnBBayes 4.53.0. Update UnBBayes. Version 1.2.0 is used instead."), h.takeUnshownPluginProblems());
		assertTrue(said, said.contains("p-1.0.0 (version 1.0.0) was not loaded") && !said.contains("p-2.0.0 (version"));
	}

	/** Somebody copied the whole folder of UnBBayes 5 into their own: the core there doesn't make this one an UnBBayes 5. */
	@Test
	public void aCoreInTheUsersFolderNeverCounts() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(app, "p1", "test.p", "1.0.0", CORE + " 4.0.0");
		plugin(user, "core5", CORE, "5.0.0");
		plugin(user, "p2", "test.p", "2.0.0", CORE + " 5.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		String said = publish(h);
		assertEquals("4.53.0 core", loaded(h, CORE));
		assertEquals("1.0.0 p1", loaded(h, "test.p"));
		assertTrue(said, said.contains("core5 (version 5.0.0) was not loaded: it is the core of an UnBBayes"));
		String notice = h.takeUnshownPluginProblems().toString();
		assertTrue(notice, notice.startsWith("[version 2.0.0 of the plug-in test.p is not used: it needs UnBBayes 5.0.0 or newer"));
	}

	/** Its id and version can be read, but the framework refuses the file: here the same import is there twice. */
	@Test
	public void aCopyWithAMistakeInItsManifestGivesWay() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(app, "p1", "test.p", "1.0.0", CORE + " 4.0.0");
		plugin(user, "p2", "test.p", "1.1.0", CORE + " 4.0.0", CORE + " 4.0.0");
		plugin(app, "q", "test.q", "1.0.0", "test.p 1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		assertEquals("1.0.0 p1", loaded(h, "test.p"));
		assertEquals(Collections.singletonList("version 1.1.0 of the plug-in test.p is not used: there is a mistake in its plugin.xml, or it"
				+ " extends a plug-in that is not there. Version 1.0.0 is used instead."), h.takeUnshownPluginProblems());
	}

	/** What a reload adds has to fit what is running, and not what comes with the next start. */
	@Test
	public void aReloadTakesTheCopyThatFitsWhatRuns() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "base1", "test.base", "1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		plugin(user, "base2", "test.base", "2.0.0");
		plugin(user, "q1", "test.q", "1.0.0", "test.base 1.0.0");
		plugin(user, "q2", "test.q", "2.0.0", "test.base 2.0.0");
		publish(h);
		assertEquals("1.0.0 base1", loaded(h, "test.base"));
		assertEquals("1.0.0 q1", loaded(h, "test.q"));
		assertEquals(Collections.emptyList(), h.findPluginProblems());
		assertTrue(h.takeUnshownPluginProblems().get(0).startsWith("version 2.0.0 of the plug-in test.base is not used yet"));
		UnBBayesPluginContextHolder next = holder(app, user);
		publish(next);
		assertEquals("2.0.0 q2", loaded(next, "test.q"));
	}

	/** A restart wouldn't help either, so a reload says why, and only once. */
	@Test
	public void aReloadNamesACopyThatCannotBeUsed() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(app, "p1", "test.p", "1.0.0", CORE + " 4.0.0");
		plugin(app, "q1", "test.q", "1.0.0", CORE + " 4.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		plugin(user, "p2", "test.p", "2.0.0", CORE + " 5.0.0");
		plugin(user, "q2", "test.q", "1.1.0", CORE + " 4.0.0", CORE + " 4.0.0");
		publish(h);
		List<String> problems = h.takeUnshownPluginProblems();
		assertEquals(problems.toString(), 2, problems.size());
		assertEquals("version 2.0.0 of the plug-in test.p is not used: it needs UnBBayes 5.0.0 or newer, and this is UnBBayes 4.53.0. Update"
				+ " UnBBayes. Version 1.0.0 is used instead.", problems.get(0));
		assertTrue(problems.get(1), problems.get(1).startsWith("version 1.1.0 of the plug-in test.q is not used: there is a mistake"));
		publish(h);
		assertEquals(Collections.emptyList(), h.takeUnshownPluginProblems());
	}

	/** The running copy was replaced on the disk. The notice mustn't promise that a restart helps. */
	@Test
	public void aReloadNamesTheOnlyCopyIfItCannotBeUsed() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(user, "p", "test.p", "1.0.0", CORE + " 4.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		assertTrue(new File(user, "p/plugin.xml").delete());
		plugin(user, "p2", "test.p", "2.0.0", CORE + " 5.0.0");
		publish(h);
		assertEquals(Collections.singletonList("version 2.0.0 of the plug-in test.p is not used: it needs UnBBayes 5.0.0 or newer, and this is"
				+ " UnBBayes 4.53.0. Update UnBBayes. Version 1.0.0 is used instead."), h.takeUnshownPluginProblems());
	}

	/** As if there was only one: the newest is there, and the notice says why it doesn't work. */
	@Test
	public void ifNoCopyCanBeUsedTheNoticeNamesTheNewest() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(app, "p1", "test.p", "1.0.0", CORE + " 3.0.0");
		plugin(user, "p2", "test.p", "2.0.0", CORE + " 5.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		assertEquals("2.0.0 p2", loaded(h, "test.p"));
		assertEquals(Collections.singletonList("the plug-in test.p cannot be used and will not appear in UnBBayes: it needs UnBBayes 5.0.0 or"
				+ " newer, and this is UnBBayes 4.53.0. Update UnBBayes."), h.takeUnshownPluginProblems());
	}

	/** Each version of the one needs its own version of the other, and the newest of the other is for UnBBayes 5. */
	@Test
	public void plugInsThatNeedEachOtherStepDownTogether() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "core", CORE, "4.53.0");
		plugin(app, "base1", "test.base", "1.0.0", CORE + " 4.0.0");
		plugin(user, "base2", "test.base", "2.0.0", CORE + " 5.0.0");
		plugin(app, "a.top1", "a.top", "1.0.0", "test.base 1.0.0");
		plugin(user, "a.top2", "a.top", "2.0.0", "test.base 2.0.0");
		plugin(app, "old", "test.other", "1.0.0");
		plugin(user, "new", "test.other", "1.5.0", "test.base 1.0.0"); // it fits as soon as the base has changed
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		assertEquals("1.0.0 base1", loaded(h, "test.base"));
		assertEquals("1.0.0 a.top1", loaded(h, "a.top"));
		assertEquals("1.5.0 new", loaded(h, "test.other"));
		assertEquals(2, h.takeUnshownPluginProblems().size());
		assertEquals(Collections.emptyList(), h.findPluginProblems());
	}

	/** A newer plug-in needs another one that isn't installed. */
	@Test
	public void aCopyThatNeedsAMissingPlugInGivesWay() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "p1", "test.p", "1.0.0");
		plugin(user, "p2", "test.p", "1.1.0", "test.absent 1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		publish(h);
		assertEquals("1.0.0 p1", loaded(h, "test.p"));
		String problem = h.takeUnshownPluginProblems().toString();
		assertTrue(problem, problem.contains("version 1.1.0 of the plug-in test.p is not used: it needs the plug-in test.absent, which is not"
				+ " installed.") && problem.endsWith("Version 1.0.0 is used instead.]"));
	}

	@Test
	public void theSystemPropertyMovesTheUserFolder() throws IOException {
		String old = System.getProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
		File moved = new File(tmp.getRoot(), "moved");
		System.setProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY, moved.getAbsolutePath());
		try {
			assertEquals(moved, new UnBBayesPluginContextHolder().getUserPluginsDirectory());
		} finally {
			if (old == null) {
				System.clearProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
			} else {
				System.setProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY, old);
			}
		}
	}

	/** The build points the property at target/, so no test touches the real home folder. */
	@Test
	public void theBuildKeepsTestsOffTheRealHomeFolder() {
		String configured = System.getProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
		assertNotNull("surefire sets " + UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY, configured);
		assertFalse(configured, new File(configured).getAbsolutePath()
				.startsWith(new File(System.getProperty("user.home"), ".unbbayes").getAbsolutePath()));
	}

	/** #4072: UnBBayes' own folder is loaded beside the one that UnBBayes 4 uses, and of the same version it wins over that one. */
	@Test
	public void unbbayesOwnFolderLoadsBesideTheSharedOne() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		File own = tmp.newFolder("own");
		plugin(app, "core", CORE, "5.0.0");
		String core = CORE + " 5.0.0";
		plugin(own, "mine", "test.own", "1.0.0", core);
		plugin(user, "theirs", "test.shared", "1.0.0", core);
		plugin(own, "both-own", "test.both", "1.0.0", core);
		plugin(user, "both-user", "test.both", "1.0.0", core);
		UnBBayesPluginContextHolder h = holder(app, user);
		h.setOwnPluginsDirectory(own);
		h.setPluginCoreID(CORE);
		publish(h);
		assertNotNull(h.getPluginManager().getRegistry().getPluginDescriptor("test.own"));
		assertNotNull(h.getPluginManager().getRegistry().getPluginDescriptor("test.shared"));
		assertEquals("1.0.0 both-own", loaded(h, "test.both"));
		assertTrue("the start takes the lock of the folder", new File(own, ".arriving").isDirectory());
	}
	/** A plug-in with one class, made for the given major version of UnBBayes. */
	private static void helper(File plugins, String version, int madeFor, String answer) throws IOException {
		File dir = new File(plugins, "test.helper-" + answer);
		TinyPlugins.manifest(dir, "test.helper", version, "<requires><import plugin-id=\"" + CORE + "\" plugin-version=\""
				+ madeFor + ".0.0\" match=\"compatible\"/></requires><runtime><library id=\"code\" type=\"code\""
				+ " path=\"classes/\"><export prefix=\"*\"/></library></runtime>");
		TinyPlugins.compile(new File(dir, "classes"), "helper.Helper", answer);
	}

	/** #4730: the copy made for UnBBayes 4 never takes the place of the one for 5, whatever its number or folder. */
	@Test
	public void theCopyMadeForThisUnBBayesLoadsWithItsOwnClasses() throws Exception {
		for (String oldVersion : new String[] { "1.0.0", "2.0.0" }) {
			for (boolean oldInTheApp : new boolean[] { true, false }) {
				File app = tmp.newFolder();
				File user = tmp.newFolder();
				TinyPlugins.manifest(new File(app, "core"), CORE, "5.0.0", "");
				helper(oldInTheApp ? app : user, oldVersion, 4, "for4");
				helper(oldInTheApp ? user : app, "1.0.0", 5, "for5");
				UnBBayesPluginContextHolder h = holder(app, user);
				publish(h);
				String what = oldVersion + (oldInTheApp ? " old in the app" : " old in the user's folder");
				assertEquals(what, "1.0.0 test.helper-for5", loaded(h, "test.helper"));
				PluginManager manager = h.getPluginManager();
				manager.activatePlugin("test.helper");
				Class<?> found = manager.getPluginClassLoader(manager.getRegistry().getPluginDescriptor("test.helper"))
						.loadClass("helper.Helper");
				assertEquals(what, "for5", found.getMethod("where").invoke(null));
			}
		}
	}

}
