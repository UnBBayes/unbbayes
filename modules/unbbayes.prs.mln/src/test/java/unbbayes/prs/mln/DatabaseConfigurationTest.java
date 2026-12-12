package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.util.ApplicationDirectory;

/**
 * Issue #320: the MLN plug-in finds its folder in UnBBayes' configured plug-ins folder, whatever the
 * working directory, and picks one folder even if several entries match.
 * <p>
 * Issue #318: a per-user file, {@code ~/.unbbayes/mln.properties}, comes first, and the plug-in ships its own
 * file without a password. Each test runs with {@code user.home} set to an empty temporary folder, so a real
 * per-user file on the machine doesn't change the results.
 */
public class DatabaseConfigurationTest {

	private File home;
	private File userHome;
	private String savedHome;
	private String savedUserHome;

	@Before
	public void setUp() throws IOException {
		home = Files.createTempDirectory("mln-home").toFile();
		userHome = Files.createTempDirectory("mln-user").toFile();
		savedHome = System.getProperty(ApplicationDirectory.HOME_PROPERTY);
		savedUserHome = System.getProperty("user.home");
		System.setProperty("user.home", userHome.getAbsolutePath());
	}

	@After
	public void tearDown() throws IOException {
		if (savedHome == null) {
			System.clearProperty(ApplicationDirectory.HOME_PROPERTY);
		} else {
			System.setProperty(ApplicationDirectory.HOME_PROPERTY, savedHome);
		}
		System.setProperty("user.home", savedUserHome);
		delete(home);
		delete(userHome);
	}

	private static void delete(File file) {
		File[] children = file.listFiles();
		if (children != null) {
			for (File child : children) {
				delete(child);
			}
		}
		file.delete();
	}

	private static File pluginFolder(File plugins, String name, String user) throws IOException {
		File folder = new File(plugins, name);
		folder.mkdirs();
		write(new File(folder, DatabaseConfiguration.CONFIGURATION_FILE_NAME),
				"jdbc=jdbc:postgresql://localhost:5432/" + name + "\nuser=" + user + "\npassword=secret\n");
		return folder;
	}

	private static void write(File file, String text) throws IOException {
		Files.write(file.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
	}

	@Test
	public void picksOneFolderAndSkipsZips() throws IOException {
		File plugins = new File(home, "plugins");
		plugins.mkdirs();
		// a ZIP left next to the extracted folder, and a second (newer) folder
		write(new File(plugins, "unbbayes.prs.mln-1.0.0-dist.zip"), "not a folder");
		File first = pluginFolder(plugins, "unbbayes.prs.mln-1.1.0", "first");
		pluginFolder(plugins, "unbbayes.prs.mln-1.2.0", "second");
		new File(plugins, "unbbayes.prs.mln-empty").mkdirs(); // matches, but has no settings file

		assertEquals(first, DatabaseConfiguration.findPluginDirectory(plugins));
	}

	@Test
	public void noMatchingFolder() throws IOException {
		File plugins = new File(home, "plugins");
		plugins.mkdirs();
		write(new File(plugins, "unbbayes.prs.mln-1.0.0-dist.zip"), "not a folder");
		assertNull(DatabaseConfiguration.findPluginDirectory(plugins));
		assertNull(DatabaseConfiguration.findPluginDirectory(new File(home, "missing")));
	}

	@Test
	public void readsTheConfiguredPluginsFolderNotTheWorkingDirectory() throws IOException {
		// the module folder (the working directory of the tests) has plugins/unbbayes.prs.mln too;
		// the settings must come from UnBBayes' home instead
		File plugins = new File(home, "plugins");
		plugins.mkdirs();
		pluginFolder(plugins, "unbbayes.prs.mln-1.1.0", "fromHome");
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, home.getAbsolutePath());

		DatabaseConfiguration configuration = new DatabaseConfiguration();

		assertEquals("fromHome", configuration.getUser());
		assertEquals("jdbc:postgresql://localhost:5432/unbbayes.prs.mln-1.1.0", configuration.getJdbc());
	}

	/** #318: the per-user file, ~/.unbbayes/mln.properties, is read before the plug-in's own file. */
	@Test
	public void perUserFileComesFirst() throws IOException {
		File plugins = new File(home, "plugins");
		plugins.mkdirs();
		pluginFolder(plugins, "unbbayes.prs.mln-1.1.0", "fromPlugin");
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, home.getAbsolutePath());
		File userFile = new File(new File(userHome, ".unbbayes"), "mln.properties");
		userFile.getParentFile().mkdirs();
		write(userFile, "jdbc=jdbc:postgresql://localhost:5433/mine\nuser=me\npassword=mine\n");

		DatabaseConfiguration configuration = new DatabaseConfiguration();

		assertEquals(userFile, DatabaseConfiguration.userConfigurationFile());
		assertEquals("me", configuration.getUser());
		assertEquals("mine", configuration.getPassword());
		assertEquals("jdbc:postgresql://localhost:5433/mine", configuration.getJdbc());
		assertEquals(userFile.getPath(), configuration.getConfigFileName());
	}

	/** #318: without a per-user file, the plug-in's file is read, as before. */
	@Test
	public void pluginFileWithoutPerUserFile() throws IOException {
		File plugins = new File(home, "plugins");
		plugins.mkdirs();
		File folder = pluginFolder(plugins, "unbbayes.prs.mln-1.1.0", "fromPlugin");
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, home.getAbsolutePath());

		DatabaseConfiguration configuration = new DatabaseConfiguration();

		assertEquals("fromPlugin", configuration.getUser());
		assertEquals(new File(folder, DatabaseConfiguration.CONFIGURATION_FILE_NAME).getPath(),
				configuration.getConfigFileName());
	}

	/** #318: the settings file the plug-in ZIP ships holds no password. */
	@Test
	public void shippedFileHasNoPassword() throws IOException {
		// the tests run in the module's folder
		File shipped = new File("plugins/unbbayes.prs.mln", DatabaseConfiguration.CONFIGURATION_FILE_NAME);
		DatabaseConfiguration configuration = new DatabaseConfiguration(shipped);
		assertEquals("", configuration.getPassword());
		assertEquals("jdbc:postgresql://localhost:5432/tuffydb", configuration.getJdbc());
	}
}
