package unbbayes.learning.mebn.gui;

import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ResourceBundle;

import javax.swing.JEditorPane;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;

import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.WindowStyle;
import unbbayes.gui.mebn.extension.MEBNWindowBuilder;
import unbbayes.util.extension.UnBBayesModule;

/**
 * Shows a finished run (#2582): the original and the learned MTheory in two MEBN editor windows, where File, Edit and
 * the query work as for any opened MTheory. Both are new models there, without their file (#4872). The window of 4.x
 * places them side by side; the window of 5.0 shows tabs, and places nothing. Call on the event dispatch thread.
 */
public class ResultsView {

	/** With this, a window without a file is named by its title and not by its model (the core's {@code EXAMPLE_TITLE}). */
	static final String NAMED_BY_TITLE = "unbbayes.exampleTitle";

	private final UnBBayesFrame frame;
	private final ResourceBundle resource;
	private UnBBayesModule original;
	private UnBBayesModule learned;
	private JInternalFrame report;

	public ResultsView(UnBBayesFrame frame, ResourceBundle resource) {
		this.frame = frame;
		this.resource = resource;
	}

	/**
	 * Opens the run's three files and tiles them over the desktop: the two MTheories on top, the report below.
	 *
	 * @param folder a run folder with nothing {@link RunFolder#missing() missing}
	 * @param name   what the run learned, for the names of the two windows
	 * @return false if a file could not be opened (the user was told which)
	 */
	public boolean show(RunFolder folder, String name) {
		boolean both = showModels(folder, name);
		report = openReport(folder.reportMarkdown());
		tile();
		selectFront();
		return both && report != null;
	}

	/**
	 * Opens the original and the learned MTheory side by side. What differs is on the page <i>Compare</i> (#3024).
	 *
	 * @return false if one could not be opened (the user was told which)
	 */
	public boolean showModels(RunFolder folder, String name) {
		original = openUbf(folder.original(), "originalTitle", name);
		learned = openUbf(folder.learned(), "learnedTitle", name);
		tile();
		selectFront();
		return original != null && learned != null;
	}

	/** In tabs only one is seen, and it is the original; side by side the learned one has the focus. */
	private void selectFront() {
		UnBBayesModule front = WindowStyle.current() == WindowStyle.NEW ? original : learned;
		if (front != null) {
			try {
				front.setSelected(true);
			} catch (java.beans.PropertyVetoException e) {
				// another window keeps the focus; nothing to do
			}
		}
	}

	/**
	 * Opens the model of a run as a new one, without its file: <i>Save</i> then asks where, and the run keeps what it learned.
	 *
	 * @return false if it could not be opened (the user was told)
	 */
	public boolean openLearned(File ubf, String name) {
		learned = openUbf(ubf, "learnedTitle", name);
		return learned != null;
	}

	public UnBBayesModule getOriginal() {
		return original;
	}

	public UnBBayesModule getLearned() {
		return learned;
	}

	public JInternalFrame getReport() {
		return report;
	}

	/** Opens a model of a run without its file, so that <i>Save</i> asks where and can't write over the run's own. */
	private UnBBayesModule openUbf(File ubf, String titleKey, String name) {
		try {
			// built as the plug-in framework builds the MEBN module, so the window has its controller and UBF I/O
			// (a window from MEBNNetworkWindow's no-argument constructor has neither)
			UnBBayesModule module = new MEBNWindowBuilder().buildUnBBayesModule().openFile(ubf);
			asNewModel(module, MessageFormat.format(resource.getString(titleKey), name));
			frame.addWindow(module);
			module.setVisible(true);
			return module;
		} catch (IOException | RuntimeException e) {
			fail(ubf, e);
			return null;
		}
	}

	/** Takes the file from a window, so that <i>Save</i> asks for one, and names its tab. */
	static void asNewModel(UnBBayesModule module, String title) {
		module.setFile(null);
		module.putClientProperty(NAMED_BY_TITLE, title); // the title itself: the core reads it as one
		module.setTitle(title);
	}

	private JInternalFrame openReport(File md) {
		try {
			String text = new String(Files.readAllBytes(md.toPath()), StandardCharsets.UTF_8);
			JEditorPane pane = new JEditorPane("text/html", MarkdownHtml.toHtml(text));
			pane.setEditable(false);
			pane.setCaretPosition(0);
			JInternalFrame f = new JInternalFrame(
					MessageFormat.format(resource.getString("reportTitle"), md.getParentFile().getName()), true, true,
					true, true);
			f.setContentPane(new JScrollPane(pane));
			frame.addWindow(f);
			f.setVisible(true);
			return f;
		} catch (IOException | RuntimeException e) {
			fail(md, e);
			return null;
		}
	}

	private void tile() {
		if (WindowStyle.current() == WindowStyle.NEW) {
			return; // tabs: Window > Tile puts them side by side
		}
		Dimension d = frame.getDesktop().getSize();
		if (d.width <= 0 || d.height <= 0) {
			d = new Dimension(1200, 800);
		}
		int top = d.height * 3 / 5;
		int half = d.width / 2;
		if (original != null) {
			original.setBounds(0, 0, half, top);
		}
		if (learned != null) {
			learned.setBounds(half, 0, d.width - half, top);
		}
		if (report != null) {
			report.setBounds(0, top, d.width, d.height - top);
		}
	}

	private void fail(File file, Exception e) {
		e.printStackTrace(); // the dialog shows the message; the console keeps the cause
		JOptionPane.showMessageDialog(frame,
				MessageFormat.format(resource.getString("openFailed"), file.getAbsolutePath(), String.valueOf(e.getMessage())),
				resource.getString("dialogTitle"), JOptionPane.ERROR_MESSAGE);
	}
}
