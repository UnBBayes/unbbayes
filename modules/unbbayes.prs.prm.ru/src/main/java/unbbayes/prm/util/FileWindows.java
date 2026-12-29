package unbbayes.prm.util;

import java.io.File;

import javax.swing.JFileChooser;

import unbbayes.controller.FileHistoryController;

/**
 * The folder that PRM (RU)'s file windows start in: the one File &gt; Open and Save of UnBBayes use, not the folder
 * UnBBayes was started from, which is the root of the disk in the macOS desktop app (#3002).
 */
public final class FileWindows {

	private FileWindows() {
		// static methods only
	}

	/**
	 * @return the path of the folder that the next file window starts in
	 */
	public static String startFolder() {
		return FileHistoryController.getInstance().getCurrentDirectory().getPath();
	}

	/**
	 * Makes the folder of the file the user accepted the one that the next file window starts in, File &gt; Open's
	 * included.
	 *
	 * @param chooser a file window the user has just accepted
	 */
	public static void remember(JFileChooser chooser) {
		// the selected file's own folder: a path typed in the window can lead out of the folder it shows
		File folder = chooser.getSelectedFile().getAbsoluteFile().getParentFile();
		if (folder != null) { // null when the user picked the root of a disk
			FileHistoryController.getInstance().setCurrentDirectory(folder);
		}
	}
}
