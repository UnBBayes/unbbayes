package unbbayes.controller;

import java.io.File;

import javax.swing.filechooser.FileSystemView;


/**
 * Remembers the folder where the Open and Save windows start: the last one used since UnBBayes started, or the one
 * {@link #getStartDirectory(String, String, boolean)} gives before that.
 * <p>
 * It only remembers a path and never lists the folder. It is created at start-up, and on macOS listing Documents asks
 * the user for permission, which must wait until they choose Open or Save (#2905).
 */
public class FileHistoryController
{	 /** A instance of this object */
	private static FileHistoryController singleton;

	/** Set by the launcher of the desktop app (made with jpackage) to its own path; absent in the ZIP and in an IDE. */
	private static final String DESKTOP_APP_PROPERTY = "jpackage.app-path";

	/** Where the next Open or Save window starts. */
	private File currentDirectory = getStartDirectory(System.getProperty("user.dir"),
			System.getProperty("user.home"), System.getProperty(DESKTOP_APP_PROPERTY) != null);

	//--------------------------------------------------------------//

	/**
	 * @return the folder where an Open or Save window should start
	 */
	public File getCurrentDirectory()
	{	 return currentDirectory;
	}

	//--------------------------------------------------------------//

	/**
	 * Remembers the folder the user went to, for the next Open or Save window.
	 * @param file a folder. For a file, or a folder that no longer exists, the nearest folder above it is taken; null
	 *        means the system's default folder, as in a file chooser.
	 */
	public void setCurrentDirectory(File file)
	{	 File directory = (file == null) ? null : file.getAbsoluteFile();
		while (directory != null && !directory.isDirectory())
		{	 directory = directory.getParentFile();
		}
		currentDirectory = (directory != null) ? directory : FileSystemView.getFileSystemView().getDefaultDirectory();
	}

	//--------------------------------------------------------------//

	/**
	 * @return the user's Documents folder; without one by that name, their home folder or the system's default folder
	 */
	public static File getDocumentsDirectory()
	{	 return getStartDirectory(null, System.getProperty("user.home"), true);
	}

	//--------------------------------------------------------------//

	/**
	 * Chooses where the first Open or Save window starts (#2905). A double-click on the desktop app gives it a working
	 * folder the user never chose: the root of the disk on macOS, the app's own folder on Windows. So the desktop app
	 * starts in the user's Documents folder. The ZIP starts in its working folder, as it always has: that is where the
	 * user started it, or its own folder with the examples. The root of the disk is never taken.
	 * <p>
	 * It takes the property values as arguments so that the rules can be tested without changing system properties.
	 * @param workingDirectory value of the {@code user.dir} system property; may be null
	 * @param userHome value of the {@code user.home} system property; may be null
	 * @param desktopApp whether this is the desktop app, which has its own launcher
	 * @return the working folder if it may be used; else Documents in the user's home, if there is one by that name; else
	 *         the home folder; else the system's default folder
	 */
	static File getStartDirectory(String workingDirectory, String userHome, boolean desktopApp)
	{	 if (!desktopApp && workingDirectory != null)
		{	 File directory = new File(workingDirectory).getAbsoluteFile();
			if (directory.isDirectory() && directory.getParentFile() != null) // the root has no parent
			{	 return directory;
			}
		}
		if (userHome != null)
		{	 File home = new File(userHome);
			File documents = new File(home, "Documents");
			if (documents.isDirectory())
			{	 return documents;
			}
			if (home.isDirectory())
			{	 return home;
			}
		}
		return FileSystemView.getFileSystemView().getDefaultDirectory();
	}

	//--------------------------------------------------------------//

	/** 
	 * default constructor. S may be instanciated by getInstance method 
	 */
	protected FileHistoryController(){	 
	}

	//--------------------------------------------------------------//

	/**
	 * Returns an instance of this object. If the object is already instanciated once, it
	 * returns the current object, otherwise it returns a new object.
	 * @return Options object
	 */
	public static FileHistoryController getInstance()
	{	 if (singleton == null)
		{	 singleton = new FileHistoryController();
		}
		// TODO change this to a thread-safe singleton implementation
		return singleton;
	}

	//--------------------------------------------------------------//

//	public InstanceSet getInstanceSet(File file, Component component) throws Exception {
//		/* Get the attributes' type information */
//		AttributeTypeChooserController attributeTypeChooser;
//		attributeTypeChooser = new AttributeTypeChooserController(file, component);
//		Loader loader = attributeTypeChooser.getLoader();
//		
//		/* Check if the user cancelled the opening operation */
//		if (loader == null) {
//			return null;
//		}
//		
//		/* Starts loading and shows a status screen */
//		String fileName = file.getName();
//		ProgressDialog progressDialog = new ProgressDialog (fileName, loader);
//		boolean successStatus = progressDialog.load();
//
//		InstanceSet inst = loader.getInstanceSet();
//
//		if (successStatus) {
//			return inst;
//		} else {
//			return null;
//		}
//	}

	//--------------------------------------------------------------//

//	public void saveInstanceSet(File output, InstanceSet instanceSet,
//			int[] selectedAttributes) throws IOException {
//		Saver saver;
//		String fileName = output.getName();
//		boolean compacted;
//		
//		if (instanceSet.counterIndex == -1) {
//			compacted = false;
//		} else {
//			compacted = true;
//		}
//		
//		if (fileName.regionMatches(true, fileName.length() - 5, ".arff", 0, 5)) {
//			saver = new ArffSaver(output, instanceSet, selectedAttributes, compacted);
//		} else if (fileName.regionMatches(true, fileName.length() - 4, ".txt", 0, 4)) {
//			saver = new TxtSaver(output, instanceSet, selectedAttributes, compacted);
//		} else {
//			throw new IOException(resourceNaiveBayesian.getString("fileExtensionException"));
//		}
//
//		//starts loading and shows a status screen
//		ProgressDialog progressDialog = new ProgressDialog (output.getName(), saver);
//		progressDialog.load();
//	}

}
