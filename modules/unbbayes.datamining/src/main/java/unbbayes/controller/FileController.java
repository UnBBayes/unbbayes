package unbbayes.controller;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.util.ResourceBundle;

import unbbayes.datamining.datamanipulation.ArffSaver;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.datamining.datamanipulation.Loader;
import unbbayes.datamining.datamanipulation.Saver;
import unbbayes.datamining.datamanipulation.TxtSaver;
import unbbayes.datamining.gui.datamanipulation.AttributeTypeChooserController;

/**
 * File Controller for some files of UnBMiner (arff and txt)
 */
public class FileController
{	 /** A instance of this object */
	private static FileController singleton;


	private ResourceBundle resourceNaiveBayesian = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.datamining.gui.naivebayes.resources.NaiveBayesResource.class.getName(),
			java.util.Locale.getDefault(), this.getClass().getClassLoader());
	
	//--------------------------------------------------------------//

	/**
	 * Where UnBMiner's next file window starts: the folder that File &gt; Open and Save of UnBBayes use, not the
	 * folder UnBBayes was started from, which is the root of the disk in the macOS desktop app (#3002).
	 * @return the folder
	 */
	public File getCurrentDirectory()
	{	 return FileHistoryController.getInstance().getCurrentDirectory();
	}

	//--------------------------------------------------------------//

	/**
	 * Remembers the folder the user went to, for the next file window of UnBMiner and of UnBBayes (#3002).
	 * @param file the folder
	 */
	public void setCurrentDirectory(File file)
	{	 FileHistoryController.getInstance().setCurrentDirectory(file);
	}

	//--------------------------------------------------------------//

	/** 
	 * default constructor. S may be instanciated by getInstance method 
	 */
	protected FileController(){	 
	}

	//--------------------------------------------------------------//

	/**
	 * Returns an instance of this object. If the object is already instanciated once, it
	 * returns the current object, otherwise it returns a new object.
	 * @return Options object
	 */
	public static FileController getInstance()
	{	 if (singleton == null)
		{	 singleton = new FileController();
		}
		return singleton;
	}

	//--------------------------------------------------------------//

	public InstanceSet getInstanceSet(File file, Component component) throws Exception {
		/* Get the attributes' type information */
		AttributeTypeChooserController attributeTypeChooser;
		attributeTypeChooser = new AttributeTypeChooserController(file, component);
		Loader loader = attributeTypeChooser.getLoader();
		
		/* Check if the user cancelled the opening operation */
		if (loader == null) {
			return null;
		}
		
		/* Starts loading and shows a status screen */
		String fileName = file.getName();
		ProgressDialog progressDialog = new ProgressDialog (fileName, loader);
		boolean successStatus = progressDialog.load();

		InstanceSet inst = loader.getInstanceSet();

		if (successStatus) {
			return inst;
		} else {
			return null;
		}
	}

	//--------------------------------------------------------------//

	public void saveInstanceSet(File output, InstanceSet instanceSet,
			int[] selectedAttributes) throws IOException {
		
		boolean compacted = instanceSet.counterIndex != -1;
		this.saveInstanceSet(output, instanceSet, selectedAttributes, compacted);
		
	}
	
	public void saveInstanceSet(File output, InstanceSet instanceSet,
			int[] selectedAttributes, boolean isCompactTextFormat) throws IOException {
		Saver saver;
		String fileName = output.getName();
		
		if (fileName.regionMatches(true, fileName.length() - 5, ".arff", 0, 5)) {
			saver = new ArffSaver(output, instanceSet, selectedAttributes, isCompactTextFormat);
		} else if (fileName.regionMatches(true, fileName.length() - 4, ".txt", 0, 4)) {
			saver = new TxtSaver(output, instanceSet, selectedAttributes, isCompactTextFormat);
		} else {
			throw new IOException(resourceNaiveBayesian.getString("fileExtensionException"));
		}

		// Without a display (batch runs, tests) there is no status screen: save
		// directly, as ProgressDialog.load() does for small files (#500).
		if (GraphicsEnvironment.isHeadless()) {
			while (saver.next());
			return;
		}

		//starts loading and shows a status screen
		ProgressDialog progressDialog = new ProgressDialog (output.getName(), saver);
		progressDialog.load();
	}

}
