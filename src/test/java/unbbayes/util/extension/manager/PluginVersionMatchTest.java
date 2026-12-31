package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.java.plugin.PluginLifecycleException;
import org.java.plugin.PluginManager;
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
 * How JPF decides whether a plug-in fits the installed core (issue #1434). {@code docs/design/versioning.md} section 6
 * relies on {@code match="compatible"}: a 5.0 core refuses a plug-in made for 4.x when it loads, with a clear message.
 */
@RunWith(Parameterized.class)
public class PluginVersionMatchTest {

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

	/** The same major version, and at least the one named. */
	@Test
	public void compatibleNeedsTheSameMajorAndAtLeastThatVersion() throws Exception {
		String rule = "plugin-version=\"4.49.0\" match=\"compatible\"";
		assertRefused("4.48.9", rule);
		assertAccepted("4.49.0", rule);
		assertAccepted("4.49.1", rule);
		assertAccepted("4.52.0", rule);
		assertRefused("5.0.0", rule);
		assertRefused("5.49.0", rule);
	}

	/** A plug-in made for 5.0 is refused by a 4.x core too. */
	@Test
	public void compatibleRefusesAnOlderMajor() throws Exception {
		assertRefused("4.52.0", "plugin-version=\"5.0.0\" match=\"compatible\"");
	}

	/** Without a match rule, JPF uses "compatible". */
	@Test
	public void aVersionWithoutARuleIsCompatible() throws Exception {
		assertAccepted("4.52.0", "plugin-version=\"4.22.19\"");
		assertRefused("5.0.0", "plugin-version=\"4.22.19\"");
	}

	/** The framework would let these two into a 5.0 core. The rule of UnBBayes 5 doesn't (#2395); more in RefusedPluginTest. */
	@Test
	public void greaterOrEqualAndNoVersionDoNotGetAroundTheMajor() throws Exception {
		assertRefused("5.0.0", "plugin-version=\"4.38.64\" match=\"greater-or-equal\"");
		assertRefused("5.0.0", "");
		assertAccepted("4.55.0", "plugin-version=\"4.38.64\" match=\"greater-or-equal\"");
		assertAccepted("4.55.0", "");
	}

	/**
	 * The core's descriptor keeps the release's number while the POM says "-rc1" (#1438), and it is the descriptor that
	 * an import is compared with: a plug-in that asks for that number loads, one that asks for another doesn't.
	 */
	@Test
	public void theImportIsComparedWithTheDescriptorOfThisCore() throws Exception {
		// read as text: an XML parser would fetch the DTD from the network
		Matcher version = Pattern.compile("<plugin id=\"[^\"]+\" version=\"([^\"]+)\"").matcher(new String(
				Files.readAllBytes(new File(System.getProperty("basedir", "."), "plugins/unbbayes.core/plugin.xml").toPath()),
				StandardCharsets.UTF_8));
		assertTrue(version.find());
		String core = version.group(1);
		assertTrue("the descriptor has no candidate's suffix: " + core, core.matches("\\d+\\.\\d+\\.\\d+"));
		String[] parts = core.split("\\.");
		assertAccepted(core, "plugin-version=\"" + core + "\" match=\"compatible\"");
		// a newer 5 than this one, and both other majors
		assertEquals(1, load(core, "plugin-version=\"" + parts[0] + "." + (Integer.parseInt(parts[1]) + 1)
				+ ".0\" match=\"compatible\"").findPluginProblems().size());
		assertRefused(core, "plugin-version=\"" + (Integer.parseInt(parts[0]) + 1) + ".0.0\" match=\"compatible\"");
		assertRefused(core, "plugin-version=\"4.54.0\" match=\"compatible\"");
	}

	/** The message a person sees names both versions and says which one to change. */
	@Test
	public void theRefusalSaysThatThePluginIsForAnotherVersion() throws Exception {
		List<RefusedPlugin> refused = load("5.0.0", "plugin-version=\"4.49.0\" match=\"compatible\"").takeUnshownRefusals();
		assertEquals(refused.toString(), 1, refused.size());
		assertEquals("The plug-in test.user (version 1.0.0) was not loaded: it was made for UnBBayes 4."
				+ " Install a newer version, made for this UnBBayes.", refused.get(0).toString());
	}

	private void assertAccepted(String core, String rule) throws Exception {
		UnBBayesPluginContextHolder holder = load(core, rule);
		assertEquals("core " + core + ", " + rule, 0, holder.findPluginProblems().size());
		PluginManager manager = holder.getPluginManager();
		manager.activatePlugin("test.user");
		assertTrue(manager.isPluginActivated(manager.getRegistry().getPluginDescriptor("test.user")));
	}

	/** Refused when it loads: JPF does not start the plug-in, or UnBBayes 5 does not give it to JPF, and the problem is reported. */
	private void assertRefused(String core, String rule) throws Exception {
		UnBBayesPluginContextHolder holder = load(core, rule);
		if (core.startsWith("5")) { // not even registered
			assertEquals("core " + core + ", " + rule, 1, holder.takeUnshownRefusals().size());
			assertFalse(holder.getPluginManager().getRegistry().isPluginDescriptorAvailable("test.user"));
			return;
		}
		assertEquals("core " + core + ", " + rule, 1, holder.findPluginProblems().size());
		PluginManager manager = holder.getPluginManager();
		try {
			manager.activatePlugin("test.user");
			fail("core " + core + " started a plug-in with " + rule);
		} catch (PluginLifecycleException e) {
			assertNotNull(e.getMessage());
		}
		assertFalse(manager.isPluginActivated(manager.getRegistry().getPluginDescriptor("test.user")));
	}

	/** Loads a core of the given version and a plug-in that asks for it with the given attributes. */
	private UnBBayesPluginContextHolder load(String core, String rule) throws IOException {
		File plugins = tmp.newFolder();
		write(plugins, CORE, core, "");
		write(plugins, "test.user", "1.0.0", "<requires><import plugin-id=\"" + CORE + "\" " + rule + "/></requires>");
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.publishPlugins();
		return holder;
	}

	private static void write(File plugins, String id, String version, String body) throws IOException {
		File dir = new File(plugins, id);
		assertTrue(dir.mkdirs());
		String xml = "<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"" + version + "\">" + body + "</plugin>\n";
		Files.write(new File(dir, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}
}
