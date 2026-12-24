package unbbayes.gui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ResourceBundle;
import java.util.function.UnaryOperator;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;

/**
 * The file window of Save and Save as. It asks before a file is replaced (#2905): <i>Replace</i> accepts the choice,
 * <i>Cancel</i> goes back to the file window. Saving a window's own file again needs no question.
 */
class SaveFileChooser extends JFileChooser {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle texts;
	private final File ownFile;
	private final UnaryOperator<File> written;

	/**
	 * @param folder the folder to start in
	 * @param texts the texts of the main window
	 * @param ownFile the file of the window to save, or null if it has none yet
	 * @param written the file that saving to a chosen file really writes: some formats add an extension
	 */
	SaveFileChooser(File folder, ResourceBundle texts, File ownFile, UnaryOperator<File> written) {
		super(folder);
		this.texts = texts;
		this.ownFile = ownFile;
		this.written = written;
	}

	/** Called for Save, Enter and a double-click. Without the call to the parent, the file window stays open. */
	@Override
	public void approveSelection() {
		File file = getSelectedFile() == null ? null : written.apply(getSelectedFile());
		if (file == null || !file.isFile() || isOwnFile(file) || confirmsReplacing(file)) {
			super.approveSelection();
		}
	}

	private boolean isOwnFile(File file) {
		try {
			return ownFile != null && ownFile.isFile() && Files.isSameFile(ownFile.toPath(), file.toPath());
		} catch (IOException e) {
			return false; // cannot tell: ask
		}
	}

	private boolean confirmsReplacing(File file) {
		Object[] options = { texts.getString("replaceFileYes"), texts.getString("replaceFileNo") };
		return JOptionPane.showOptionDialog(this,
				MessageFormat.format(texts.getString("replaceFileMessage"), file.getName()),
				texts.getString("replaceFileTitle"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options,
				options[1]) == 0; // Cancel is the default button, and closing the question cancels too
	}
}
