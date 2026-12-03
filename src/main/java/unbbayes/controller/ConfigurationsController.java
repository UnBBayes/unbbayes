package unbbayes.controller;

import java.io.File;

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
	}
	
	public static ConfigurationsController getInstance(){
		if(singleton == null){
			singleton = new ConfigurationsController(); 
		}
		return singleton; 
	}
	
	/**
	 * Obtains the path of the configuration file (by default "config.cfg"),
	 * resolved with {@link ApplicationDirectory#resolve(String)}: the file is looked up
	 * next to the UnBBayes jar before the working directory, so the same file is
	 * used wherever UnBBayes is started from (issue #34).
	 * If the file does not exist yet, this is where it will be created.
	 * @return path of the configuration file.
	 */
	public String getFileConfigurationsPath(){
		return ApplicationDirectory.resolve(fileConfigurations).getPath(); 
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
