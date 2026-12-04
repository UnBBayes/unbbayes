package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.ConfigurationsController;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Tests {@link ApplicationDirectory}, which resolves the plugins folder and
 * config.cfg independently of the working directory (issue #34).
 */
public class ApplicationDirectoryTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	/** Simulated installation folder (where the jar would be) */
	private File install;
	/** Simulated working directory (where UnBBayes was started from) */
	private File work;
	/** Value of {@link ApplicationDirectory#HOME_PROPERTY} before the test, restored after it */
	private String previousHome;

	@Before
	public void setUp() throws IOException {
		install = temp.newFolder("install");
		work = temp.newFolder("work");
		previousHome = System.getProperty(ApplicationDirectory.HOME_PROPERTY);
		System.clearProperty(ApplicationDirectory.HOME_PROPERTY);
	}

	@After
	public void tearDown() {
		if (previousHome == null) {
			System.clearProperty(ApplicationDirectory.HOME_PROPERTY);
		} else {
			System.setProperty(ApplicationDirectory.HOME_PROPERTY, previousHome);
		}
	}

	/** Absolute paths must not be changed. */
	@Test
	public void testAbsolutePathIsUnchanged() {
		File absolute = new File(temp.getRoot(), "elsewhere/plugins").getAbsoluteFile();
		assertEquals(absolute, ApplicationDirectory.resolve(absolute.getPath(), "/some/home", install, work));
	}

	/** The home property wins, even if the file does not exist there. */
	@Test
	public void testHomePropertyWins() throws IOException {
		new File(install, "plugins").mkdir();
		new File(work, "plugins").mkdir();
		File home = temp.newFolder("home");
		assertEquals(new File(home, "plugins"),
				ApplicationDirectory.resolve("plugins", "  " + home.getPath() + " ", install, work));
		assertEquals(new File(home, "config.cfg"),
				ApplicationDirectory.resolve("config.cfg", home.getPath(), install, work));
	}

	/** A blank home property is ignored. */
	@Test
	public void testBlankHomePropertyIsIgnored() {
		new File(install, "plugins").mkdir();
		assertEquals(new File(install, "plugins"), ApplicationDirectory.resolve("plugins", " ", install, work));
	}

	/** If the file exists next to the jar, it is used even if it also exists in the working directory. */
	@Test
	public void testInstallationDirectoryBeforeWorkingDirectory() {
		new File(install, "plugins").mkdir();
		new File(work, "plugins").mkdir();
		assertEquals(new File(install, "plugins"), ApplicationDirectory.resolve("plugins", null, install, work));
	}

	/** If the file exists only in the working directory (e.g. running from the project folder), it is used. */
	@Test
	public void testWorkingDirectoryWhenOnlyThere() {
		new File(work, "plugins").mkdir();
		assertEquals(new File(work, "plugins"), ApplicationDirectory.resolve("plugins", null, install, work));
		// also when not running from a jar
		assertEquals(new File(work, "plugins"), ApplicationDirectory.resolve("plugins", null, null, work));
	}

	/** A missing file (e.g. config.cfg on first run) is placed next to the jar, or in the working directory without a jar. */
	@Test
	public void testMissingFile() {
		assertEquals(new File(install, "config.cfg"), ApplicationDirectory.resolve("config.cfg", null, install, work));
		assertEquals(new File(work, "config.cfg"), ApplicationDirectory.resolve("config.cfg", null, null, work));
		// unknown working directory: keep it relative
		assertEquals(new File("config.cfg"), ApplicationDirectory.resolve("config.cfg", null, null, null));
	}

	/** Null paths are rejected. */
	@Test(expected = IllegalArgumentException.class)
	public void testNullPath() {
		ApplicationDirectory.resolve(null, null, install, work);
	}

	/** The installation directory is the folder of the jar, and there is none for a classes folder. */
	@Test
	public void testInstallationDirectoryFromCodeLocation() throws Exception {
		// folder name with a space, to check URL decoding
		File folder = temp.newFolder("un bbayes");
		File jar = new File(folder, "unbbayes.jar");
		assertTrue(jar.createNewFile());
		assertEquals(folder.getAbsoluteFile(), ApplicationDirectory.getInstallationDirectory(jar.toURI().toURL()));

		// classes folder (development): no installation directory
		assertNull(ApplicationDirectory.getInstallationDirectory(folder.toURI().toURL()));
		assertNull(ApplicationDirectory.getInstallationDirectory(null));
		assertNull(ApplicationDirectory.getInstallationDirectory(new java.net.URL("http://example.org/unbbayes.jar")));
	}

	/** The system property is honoured by {@link ApplicationDirectory#resolve(String)} and the classes that use it. */
	@Test
	public void testSystemPropertyIsUsedByPluginsAndConfiguration() {
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, install.getPath());
		assertEquals(new File(install, "plugins"), ApplicationDirectory.resolve("plugins"));
		assertEquals(new File(install, "config.cfg").getPath(),
				ConfigurationsController.getInstance().getFileConfigurationsPath());
		UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
		assertEquals(new File(install, holder.getPluginsDirectoryName()), holder.getPluginsDirectory());
	}

	/** Without the property, running the tests from the project folder still finds the project's plugins folder. */
	@Test
	public void testDefaultFindsProjectPlugins() {
		File plugins = ApplicationDirectory.resolve("plugins");
		assertTrue(plugins + " should exist", plugins.isDirectory());
		assertTrue(new File(plugins, "unbbayes.io.NetIO").isDirectory());
	}
}
