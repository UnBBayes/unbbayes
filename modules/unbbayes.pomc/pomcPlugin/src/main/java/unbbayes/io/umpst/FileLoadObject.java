package unbbayes.io.umpst;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;

import unbbayes.model.umpst.project.UMPSTProject;

public class FileLoadObject {

	/**
	 * Classes a project saved by {@link FileSaveObject} may contain (an {@link ObjectInputFilter}
	 * pattern). Anything else is rejected when reading (#369).
	 */
	public static final String PROJECT_CLASSES = "unbbayes.**;java.lang.*;java.util.*;java.math.*;!*";


	public  UMPSTProject loadUbf(File file,UMPSTProject _umpstProject) 
			throws InvalidClassException, IOException, ClassNotFoundException {

		//File file = new File("images/file.ump");
		FileInputStream fis = new FileInputStream(file);
		ObjectInputStream in = new ObjectInputStream(fis);
		// a serialized project holds UnBBayes model classes and JDK collections: refuse any other class (#369)
		in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(PROJECT_CLASSES));
		
		UMPSTProject umpstProject = (UMPSTProject) in.readObject(); 
		
		return umpstProject; 
	}
	
	
}
