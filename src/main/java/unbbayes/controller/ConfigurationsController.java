package unbbayes.controller;

import java.io.File;
import java.io.IOException;

import unbbayes.gui.Configurations;
import unbbayes.util.ApplicationDirectory;

/**
 * Manages recently opened files.
 * @author Laecio
 */
public class ConfigurationsController {

	private boolean altered;
	private boolean fileOpenedSucessfull; 
	private Configurations configurations; 

//	private static final int MAX_RECENT_FILE_LIST = 10;  
	
	private String fileConfigurations = "config.cfg"; 
	
	private static ConfigurationsController singleton; 
	
	private ConfigurationsController(){
		configurations = new Configurations(); 
		// the reading code is told where the user's choice of reader is kept
		unbbayes.io.ReaderChoices.setStore(new unbbayes.io.ReaderChoices.Store() {
			@Override
			public String get(String file) {
				return getConfigurations().getReader(file);
			}

			@Override
			public void set(String file, String id) {
				getConfigurations().setReader(file, id);
			}
		});
	}
	
	public static ConfigurationsController getInstance(){
		if(singleton == null){
			singleton = new ConfigurationsController(); 
		}
		return singleton; 
	}
	
	/**
	 * Name of the system property that, when set, is the folder holding the per-user
	 * configuration file instead of {@value #USER_DIRECTORY_NAME} in the user's home
	 * (e.g. <code>-Dunbbayes.config.dir=/path/to/portable/settings</code>).
	 */
	public static final String USER_CONFIGURATIONS_DIRECTORY_PROPERTY = "unbbayes.config.dir";

	/** Name of the per-user folder, in the user's home, that holds the configuration file. */
	public static final String USER_DIRECTORY_NAME = ".unbbayes";

	/**
	 * Obtains the path of the installation copy of the configuration file (by default
	 * "config.cfg"), resolved with {@link ApplicationDirectory#resolve(String)}: the file is
	 * looked up next to the UnBBayes jar before the working directory, so the same file is
	 * used wherever UnBBayes is started from (issue #34).
	 * <p>
	 * This copy is only read, as defaults for users who have not saved their own
	 * configuration yet; settings are saved to {@link #getUserConfigurationsFile()}, because
	 * the installation folder may be read-only (issue #45).
	 * @return path of the installation copy of the configuration file. It may not exist.
	 * @see #getConfigurationsFileToLoad()
	 */
	public String getFileConfigurationsPath(){
		return ApplicationDirectory.resolve(fileConfigurations).getPath(); 
	}

	/**
	 * Obtains the per-user configuration file, where the configuration is saved (issue #45).
	 * It is in the folder named by the {@value #USER_CONFIGURATIONS_DIRECTORY_PROPERTY}
	 * system property if set, else in {@value #USER_DIRECTORY_NAME} in the user's home
	 * (e.g. <code>~/.unbbayes/config.cfg</code>). The file and its folder may not exist yet.
	 * @return the per-user configuration file, or the installation copy
	 * ({@link #getFileConfigurationsPath()}) if the user's home is unknown.
	 */
	public File getUserConfigurationsFile() {
		File directory = getUserConfigurationsDirectory(
				System.getProperty(USER_CONFIGURATIONS_DIRECTORY_PROPERTY),
				System.getProperty("user.home"));
		if (directory == null) {
			// no home folder: keep the behaviour from before #45
			return new File(getFileConfigurationsPath());
		}
		return new File(directory, fileConfigurations);
	}

	/**
	 * Obtains the per-user configuration file ({@link #getUserConfigurationsFile()}) to save
	 * the configuration to, creating its folder if needed (e.g. <code>~/.unbbayes</code> does
	 * not exist before the first save). The installation copy is never written, so saving
	 * works on a read-only installation (issue #45).
	 * @return the file to write
	 * @throws IOException if the folder does not exist and cannot be created
	 */
	public File prepareUserConfigurationsFile() throws IOException {
		File file = getUserConfigurationsFile();
		File directory = file.getAbsoluteFile().getParentFile();
		if (directory != null && !directory.isDirectory() && !directory.mkdirs()) {
			throw new IOException("Could not create the folder " + directory + " for the configuration file");
		}
		return file;
	}

	/**
	 * Obtains the configuration file to read at start-up: the per-user file if the user has
	 * saved one, else the installation copy as defaults (issue #45).
	 * @return the file to load. If neither exists, the per-user file (loading it then fails
	 * as a missing file, as on a first run before #45).
	 */
	public File getConfigurationsFileToLoad() {
		return chooseConfigurationsFileToLoad(getUserConfigurationsFile(), new File(getFileConfigurationsPath()));
	}

	/**
	 * Obtains the folder of the per-user configuration file. This holds the rules of
	 * {@link #getUserConfigurationsFile()}; it takes the property values as arguments so that
	 * they can be tested without changing system properties.
	 * @param configurationsDirectory value of {@value #USER_CONFIGURATIONS_DIRECTORY_PROPERTY};
	 * null or blank if not set. If set, it is used as is.
	 * @param userHome value of the <code>user.home</code> system property; null or blank if unknown.
	 * @return the folder, or null if neither value is set.
	 */
	static File getUserConfigurationsDirectory(String configurationsDirectory, String userHome) {
		if (configurationsDirectory != null && configurationsDirectory.trim().length() > 0) {
			return new File(configurationsDirectory.trim());
		}
		if (userHome != null && userHome.trim().length() > 0) {
			return new File(userHome.trim(), USER_DIRECTORY_NAME);
		}
		return null;
	}

	/**
	 * Chooses which configuration file to read: the user's own settings win over the
	 * installation defaults, and the defaults are used until the user saves (issue #45).
	 * @param userFile the per-user configuration file
	 * @param installationFile the installation copy of the configuration file
	 * @return userFile if it exists; else installationFile if it exists; else userFile.
	 */
	static File chooseConfigurationsFileToLoad(File userFile, File installationFile) {
		if (userFile.isFile()) {
			return userFile;
		}
		if (installationFile.isFile()) {
			return installationFile;
		}
		return userFile;
	}
	
	public boolean isAltered() {
		return altered;
	}

	public void setAltered(boolean altered) {
		this.altered = altered;
	}

	public Configurations getConfigurations() {
		return configurations;
	}

	public void setConfigurations(Configurations configurations) {
		this.configurations = configurations;
	}

	public boolean isFileOpenedSucessfull() {
		return fileOpenedSucessfull;
	}

	public void setFileOpenedSucessfull(boolean fileOpenedSucessfull) {
		this.fileOpenedSucessfull = fileOpenedSucessfull;
	} 
	
	public void addFileToListRecentFiles(File file){
		
		this.configurations.addPreviewFile(file.toString()); 
		
	}
	
}
