package unbbayes.gui;

import java.awt.Component;
import java.io.File;
import java.text.MessageFormat;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.plaf.basic.BasicFileChooserUI;

import unbbayes.io.BaseIO;

/**
 * The file window of Save and Save as. It asks before a file is replaced (#2905): <i>Replace</i> accepts the choice,
 * <i>Cancel</i> goes back to the file window. Saving a window's own file again needs no question.
 * It is public only for the controllers of Core, which save pictures with it (#4581).
 */
public class SaveFileChooser extends JFileChooser {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle texts;
	private final Function<File, List<File>> replaced;

	/**
	 * @param folder the folder to start in
	 * @param texts the texts of the main window
	 * @param replaced the existing files that saving to a chosen file would replace, without the window's own: some
	 *            formats add an extension, or write a second file beside it (#3047)
	 */
	public SaveFileChooser(File folder, ResourceBundle texts, Function<File, List<File>> replaced) {
		super(folder);
		this.texts = texts;
		this.replaced = replaced;
	}

	/** The list of formats at the right, or null. */
	private SaveFormatPanel formats;

	/** Shows the list, and keeps the name's ending to the chosen format's. */
	void setFormats(SaveFormatPanel list) {
		formats = list;
		setAccessory(list);
		filterBy(list);
		list.onChange(() -> {
			if (!(getUI() instanceof BasicFileChooserUI)) {
				// The Mac's own look, which a plug-in may switch to, doesn't say what is typed. A new file filter could
				// empty the box, so leave it: Save gives the name the format's ending anyway (#5119).
				return;
			}
			String typed = getTypedName(); // another file filter empties the box
			filterBy(list);
			setTypedName(list.renamed(typed));
		});
	}

	/** @return what stands in the box of the file's name */
	String getTypedName() {
		return ((BasicFileChooserUI) getUI()).getFileName();
	}

	void setTypedName(String name) {
		((BasicFileChooserUI) getUI()).setFileName(name);
	}

	/** The list of file types follows the chosen format; it only filters what is shown. */
	private void filterBy(SaveFormatPanel list) {
		BaseIO format = list.getChosen();
		resetChoosableFileFilters();
		setFileFilter(new SimpleFileFilter(format.getSupportedFileExtensions(false), format.getSupportedFilesDescription(false)));
	}

	/** Called for Save, Enter and a double-click. Without the call to the parent, the file window stays open. */
	@Override
	public void approveSelection() {
		if (formats != null && getSelectedFile() != null && !getSelectedFile().isDirectory()) {
			setSelectedFile(formats.fileFor(getSelectedFile())); // the format decides the ending, before the question
		}
		if (getSelectedFile() == null || confirmsReplacing(this, texts, replaced.apply(getSelectedFile()))) {
			super.approveSelection();
		}
	}

	/**
	 * Asks before files are replaced, naming each of them.
	 * @param files the existing files; without any there is no question
	 * @return whether to go on
	 */
	static boolean confirmsReplacing(Component parent, ResourceBundle texts, List<File> files) {
		if (files.isEmpty()) {
			return true;
		}
		String names = files.stream().map(File::getName).collect(Collectors.joining("\n"));
		Object[] options = { texts.getString("replaceFileYes"), texts.getString("replaceFileNo") };
		return JOptionPane.showOptionDialog(parent,
				MessageFormat.format(texts.getString(files.size() == 1 ? "replaceFileMessage" : "replaceFilesMessage"), names),
				texts.getString("replaceFileTitle"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options,
				options[1]) == 0; // Cancel is the default button, and closing the question cancels too
	}
}
