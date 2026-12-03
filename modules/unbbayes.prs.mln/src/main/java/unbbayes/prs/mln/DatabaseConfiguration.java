package unbbayes.prs.mln;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.util.Properties;

import javax.swing.JOptionPane;

public class DatabaseConfiguration {

	private static String applicationPropertyPath = "configuration.properties";

	private String jdbc; 
	private String user; 

	private String password; 
	
	private String configFileName = ""; 
	
	public DatabaseConfiguration () throws IOException{
		
        
		Properties property = new Properties();
		
		String directory = getPluginDirectory();
		
		configFileName= directory + applicationPropertyPath; 
		
		
		System.out.println("Config File Name = " + configFileName);
		
		File file = new File(configFileName); 
				
		Reader is = new FileReader(file); 
		
		property.load(is);
		
		this.jdbc     = property.getProperty("jdbc"); 
		this.user     = property.getProperty("user"); 
		this.password = property.getProperty("password"); 
		
		System.out.println("JDBC: " + property.getProperty("jdbc"));
		System.out.println("User: " + property.getProperty("user"));
		
	}

	private String getPluginDirectory() throws IOException {
		String directory = ""; 
		
		File pluginDirectory = new File ("plugins"); 
		
		boolean directoryOK = false; 
		
		if (pluginDirectory.isDirectory()){
			directory+= pluginDirectory + "/"; 
			for (String names: pluginDirectory.list()){
				if (names.contains("unbbayes.prs.mln")){
					directory+=names + "/"; 
					directoryOK = true;
				}
			}
		}
		
		if (!directoryOK){
			throw new IOException("MLN Plugin Directory not found! Can't find configuration.properties file. ");
		}
		
		return directory;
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
