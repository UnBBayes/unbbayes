package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.Configurations;
import unbbayes.io.configurations.ConfigurationsIOInputStream;
import unbbayes.util.ApplicationDirectory;

/**
 * Tests where {@link ConfigurationsController} reads and writes config.cfg: the user's own
 * file first, the installation copy as defaults, and saving only to the user's file (#45).
 */
public class ConfigurationsControllerTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	/** Simulated installation folder (where the jar and the default config.cfg are) */
	private File install;
	/** Simulated per-user configuration folder (e.g. ~/.unbbayes); not created yet */
	private File userDirectory;
	/** System properties changed by the tests, restored after each one */
	private String previousHome;
	private String previousConfigDirectory;

	@Before
	public void setUp() throws IOException {
		install = temp.newFolder("install");
		userDirectory = new File(temp.getRoot(), "home/.unbbayes");
		previousHome = System.getProperty(ApplicationDirectory.HOME_PROPERTY);
		previousConfigDirectory = System.getProperty(ConfigurationsController.USER_CONFIGURATIONS_DIRECTORY_PROPERTY);
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, install.getPath());
		System.setProperty(ConfigurationsController.USER_CONFIGURATIONS_DIRECTORY_PROPERTY, userDirectory.getPath());
	}

	@After
	public void tearDown() {
		restore(ApplicationDirectory.HOME_PROPERTY, previousHome);
		restore(ConfigurationsController.USER_CONFIGURATIONS_DIRECTORY_PROPERTY, previousConfigDirectory);
		// make the folder deletable again if a test made it read-only
		install.setWritable(true);
	}

	private static void restore(String property, String value) {
		if (value == null) {
			System.clearProperty(property);
		} else {
			System.setProperty(property, value);
		}
	}

	/** Writes a configuration file listing the given recent file. */
	private static void writeConfigurations(File file, String recentFile) throws IOException {
		Configurations configurations = new Configurations();
		configurations.addPreviewFile(recentFile);
		new ConfigurationsIOInputStream().save(file, configurations);
	}

	// ---- per-user folder ----

	/** The explicit property wins over the home folder. */
	@Test
	public void testUserDirectoryPropertyWins() {
		assertEquals(new File("/portable/settings"),
				ConfigurationsController.getUserConfigurationsDirectory(" /portable/settings ", "/home/someone"));
	}

	/** By default the per-user folder is .unbbayes in the user's home. */
	@Test
	public void testUserDirectoryDefaultsToDotUnbbayesInHome() {
		assertEquals(new File("/home/someone", ".unbbayes"),
				ConfigurationsController.getUserConfigurationsDirectory(null, "/home/someone"));
		assertEquals(new File("/home/someone", ".unbbayes"),
				ConfigurationsController.getUserConfigurationsDirectory("  ", "/home/someone"));
	}

	/** Without a property or a home folder there is no per-user folder. */
	@Test
	public void testNoUserDirectoryWithoutHome() {
		assertNull(ConfigurationsController.getUserConfigurationsDirectory(null, null));
		assertNull(ConfigurationsController.getUserConfigurationsDirectory("", " "));
	}

	/** The per-user file is config.cfg in the per-user folder, and differs from the install copy. */
	@Test
	public void testUserFileIsInUserDirectory() {
		ConfigurationsController controller = ConfigurationsController.getInstance();
		assertEquals(new File(userDirectory, "config.cfg"), controller.getUserConfigurationsFile());
		assertEquals(new File(install, "config.cfg").getPath(), controller.getFileConfigurationsPath());
	}

	// ---- lookup order, with temporary folders ----

	/** Neither file exists (first run without defaults): the per-user file is reported. */
	@Test
	public void testLoadNeitherExists() {
		assertEquals(new File(userDirectory, "config.cfg"),
				ConfigurationsController.getInstance().getConfigurationsFileToLoad());
	}

	/** Only the installation copy exists: it is read as defaults. */
	@Test
	public void testLoadInstallationDefaults() throws IOException {
		File defaults = new File(install, "config.cfg");
		writeConfigurations(defaults, "defaults.xml");
		assertEquals(defaults, ConfigurationsController.getInstance().getConfigurationsFileToLoad());
	}

	/** Once the user has a file, it wins over the installation copy. */
	@Test
	public void testLoadUserFileWinsOverDefaults() throws IOException {
		writeConfigurations(new File(install, "config.cfg"), "defaults.xml");
		assertTrue(userDirectory.mkdirs());
		File own = new File(userDirectory, "config.cfg");
		writeConfigurations(own, "mine.xml");
		assertEquals(own, ConfigurationsController.getInstance().getConfigurationsFileToLoad());
	}

	/** Only the user's file exists: it is read. */
	@Test
	public void testLoadUserFileWithoutDefaults() throws IOException {
		assertTrue(userDirectory.mkdirs());
		File own = new File(userDirectory, "config.cfg");
		writeConfigurations(own, "mine.xml");
		assertEquals(own, ConfigurationsController.getInstance().getConfigurationsFileToLoad());
	}

	/** A folder named config.cfg is not a configuration file and is skipped. */
	@Test
	public void testChooseSkipsFolders() throws IOException {
		File userFile = temp.newFolder("user", "config.cfg");
		File installFile = temp.newFile("config.cfg");
		assertEquals(installFile, ConfigurationsController.chooseConfigurationsFileToLoad(userFile, installFile));
	}

	// ---- saving ----

	/**
	 * Saving creates the per-user folder and writes there, never to the installation
	 * copy, even when the installation folder is read-only; the next load reads the saved
	 * settings back.
	 */
	@Test
	public void testSaveGoesToUserFolderOnReadOnlyInstall() throws IOException {
		File defaults = new File(install, "config.cfg");
		writeConfigurations(defaults, "defaults.xml");
		long defaultsLength = defaults.length();
		long defaultsModified = defaults.lastModified();
		install.setWritable(false);

		ConfigurationsController controller = ConfigurationsController.getInstance();
		assertFalse(userDirectory.exists());
		File target = controller.prepareUserConfigurationsFile();
		assertTrue("the per-user folder is created", userDirectory.isDirectory());
		assertEquals(new File(userDirectory, "config.cfg"), target);
		writeConfigurations(target, "mine.xml");

		// the installation copy is untouched
		assertEquals(defaultsLength, defaults.length());
		assertEquals(defaultsModified, defaults.lastModified());
		// and the user's settings are what is loaded next time
		File toLoad = controller.getConfigurationsFileToLoad();
		assertEquals(target, toLoad);
		assertEquals(Arrays.asList("mine.xml"),
				new ConfigurationsIOInputStream().load(toLoad).getPreviewOpenFiles());
	}

	/** A per-user folder that cannot be created is reported as an IOException. */
	@Test(expected = IOException.class)
	public void testPrepareFailsWhenFolderCannotBeCreated() throws IOException {
		// a regular file where the folder's parent should be
		File blocker = temp.newFile("blocker");
		System.setProperty(ConfigurationsController.USER_CONFIGURATIONS_DIRECTORY_PROPERTY,
				new File(blocker, "settings").getPath());
		ConfigurationsController.getInstance().prepareUserConfigurationsFile();
	}
}
