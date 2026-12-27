package unbbayes.prs.mln;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.CodeSource;
import java.util.Arrays;
import java.util.Properties;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Database settings of the MLN plug-in: where Tuffy's PostgreSQL server is ({@code jdbc}), and its {@code user}
 * and {@code password}.
 * <p>
 * They are read from the first file that exists (issue #318):
 * <ol>
 * <li>{@value #USER_CONFIGURATION_FILE_NAME} in the user's UnBBayes folder, {@code ~/.unbbayes}
 * ({@link #userConfigurationFile()}): each user keeps their own password there, outside the plug-in;</li>
 * <li>{@value #CONFIGURATION_FILE_NAME} in the plug-in's folder, which the plug-in ZIP ships without a
 * password.</li>
 * </ol>
 * The plug-in's folder is found (issue #320) as:
 * <ol>
 * <li>the folder of the jar this class was loaded from, when it has {@value #CONFIGURATION_FILE_NAME}
 * (the plug-in installed from its ZIP);</li>
 * <li>otherwise, the first folder (by name) whose name contains {@value #PLUGIN_FOLDER_PREFIX} and that has
 * {@value #CONFIGURATION_FILE_NAME}, in UnBBayes' configured plug-ins folder
 * ({@link UnBBayesPluginContextHolder#getPluginsDirectory()}, which does not depend on the working
 * directory). Files such as a plug-in ZIP left there are skipped.</li>
 * </ol>
 */
public class DatabaseConfiguration {

	/** Name of the settings file in the plug-in folder */
	public static final String CONFIGURATION_FILE_NAME = "configuration.properties";

	/** Name of the per-user settings file in {@code ~/.unbbayes}, read before the plug-in's own (#318) */
	public static final String USER_CONFIGURATION_FILE_NAME = "mln.properties";

	/** Part of the name of the plug-in folder (e.g. unbbayes.prs.mln-1.1.0) */
	public static final String PLUGIN_FOLDER_PREFIX = "unbbayes.prs.mln";

	private String jdbc;
	private String user;
	private String password;

	private String configFileName = "";

	/**
	 * Reads the settings from the per-user file, or else from the plug-in folder (see the class description).
	 * @throws IOException if neither the per-user file nor the plug-in folder's settings file can be found or
	 *         read
	 */
	public DatabaseConfiguration() throws IOException {
		this(findConfigurationFile());
	}

	/**
	 * Reads the settings from the given file.
	 * @throws IOException if the file cannot be read
	 */
	public DatabaseConfiguration(File configurationFile) throws IOException {
		Properties property = new Properties();
		configFileName = configurationFile.getPath();
		try (InputStream is = new FileInputStream(configurationFile)) {
			property.load(is);
		}
		this.jdbc = property.getProperty("jdbc");
		this.user = property.getProperty("user");
		this.password = property.getProperty("password");
	}

	/**
	 * @return the per-user settings file, {@code ~/.unbbayes/}{@value #USER_CONFIGURATION_FILE_NAME} (from the
	 *         {@code user.home} system property), whether or not it exists
	 */
	public static File userConfigurationFile() {
		return new File(new File(System.getProperty("user.home"), ".unbbayes"), USER_CONFIGURATION_FILE_NAME);
	}

	/**
	 * @return the per-user settings file if it exists, or else the settings file of the installed plug-in (see the
	 *         class description)
	 * @throws IOException if neither can be found
	 */
	static File findConfigurationFile() throws IOException {
		File userFile = userConfigurationFile();
		if (userFile.isFile()) {
			return userFile;
		}
		return findPluginConfigurationFile();
	}

	/**
	 * @return the settings file of the installed plug-in, in its folder (see the class description)
	 * @throws IOException if it cannot be found
	 */
	static File findPluginConfigurationFile() throws IOException {
		return findPluginFile(CONFIGURATION_FILE_NAME);
	}

	/**
	 * @param name the name of a file that the plug-in ships in its folder
	 * @return the file, in the plug-in's folder, wherever UnBBayes was started (see the class description)
	 * @throws IOException if it cannot be found
	 */
	static File findPluginFile(String name) throws IOException {
		File jarFolder = codeSourceFolder();
		if (jarFolder != null && new File(jarFolder, name).isFile()) {
			return new File(jarFolder, name);
		}
		File pluginsDirectory = UnBBayesPluginContextHolder.newInstance().getPluginsDirectory();
		File pluginDirectory = findPluginDirectory(pluginsDirectory);
		if (pluginDirectory == null) {
			throw new IOException("MLN plug-in folder not found in " + pluginsDirectory
					+ ": can't find " + name);
		}
		return new File(pluginDirectory, name);
	}

	/**
	 * @param pluginsDirectory UnBBayes' plug-ins folder
	 * @return the first sub-folder, by name, whose name contains {@value #PLUGIN_FOLDER_PREFIX} and that
	 *         has {@value #CONFIGURATION_FILE_NAME}; null if there is none. Files (e.g. a ZIP) are skipped.
	 */
	static File findPluginDirectory(File pluginsDirectory) {
		if (pluginsDirectory == null) {
			return null;
		}
		File[] entries = pluginsDirectory.listFiles();
		if (entries == null) {
			return null;
		}
		Arrays.sort(entries);
		for (File entry : entries) {
			if (entry.isDirectory() && entry.getName().contains(PLUGIN_FOLDER_PREFIX)
					&& new File(entry, CONFIGURATION_FILE_NAME).isFile()) {
				return entry;
			}
		}
		return null;
	}

	/** @return the folder of the jar (or class folder's parent) this class was loaded from, or null */
	private static File codeSourceFolder() {
		try {
			CodeSource source = DatabaseConfiguration.class.getProtectionDomain().getCodeSource();
			URL location = (source == null) ? null : source.getLocation();
			if (location == null || !"file".equals(location.getProtocol())) {
				return null;
			}
			File file = new File(location.toURI());
			return file.isFile() ? file.getParentFile() : null;
		} catch (URISyntaxException | SecurityException e) {
			return null;
		}
	}

	/** @return the path of the settings file that was read */
	public String getConfigFileName() {
		return configFileName;
	}

	public String getJdbc() {
		return jdbc;
	}

	public String getUser() {
		return user;
	}

	public String getPassword() {
		return password;
	}

}
