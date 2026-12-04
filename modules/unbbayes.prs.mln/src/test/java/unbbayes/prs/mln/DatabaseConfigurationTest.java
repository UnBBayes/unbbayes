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
 */
public class DatabaseConfigurationTest {

	private File home;
	private String savedHome;

	@Before
	public void setUp() throws IOException {
		home = Files.createTempDirectory("mln-home").toFile();
		savedHome = System.getProperty(ApplicationDirectory.HOME_PROPERTY);
	}

	@After
	public void tearDown() throws IOException {
		if (savedHome == null) {
			System.clearProperty(ApplicationDirectory.HOME_PROPERTY);
		} else {
			System.setProperty(ApplicationDirectory.HOME_PROPERTY, savedHome);
		}
		delete(home);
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
}
