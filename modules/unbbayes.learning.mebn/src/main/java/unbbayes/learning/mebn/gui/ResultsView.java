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
import unbbayes.gui.mebn.extension.MEBNWindowBuilder;
import unbbayes.util.extension.UnBBayesModule;

/**
 * Shows a finished run (#2582): the original and the learned MTheory in two MEBN editor windows side by side, where
 * File, Edit and the query work as for any opened MTheory, and the comparison report under them. Call on the event
 * dispatch thread.
 */
public class ResultsView {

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
	 * @return false if a file could not be opened (the user was told which)
	 */
	public boolean show(RunFolder folder) {
		boolean both = showModels(folder);
		report = openReport(folder.reportMarkdown());
		tile();
		selectLearned();
		return both && report != null;
	}

	/**
	 * Opens the original and the learned MTheory side by side. What differs is on the page <i>Compare</i> (#3024).
	 *
	 * @return false if one could not be opened (the user was told which)
	 */
	public boolean showModels(RunFolder folder) {
		original = openUbf(folder.original(), "originalTitle", true);
		learned = openUbf(folder.learned(), "learnedTitle", true);
		tile();
		selectLearned();
		return original != null && learned != null;
	}

	private void selectLearned() {
		if (learned != null) {
			try {
				learned.setSelected(true);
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
	public boolean openLearned(File ubf) {
		learned = openUbf(ubf, "learnedTitle", false);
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

	/** @param own whether the window saves to this file; otherwise it asks where */
	private UnBBayesModule openUbf(File ubf, String titleKey, boolean own) {
		try {
			// built as the plug-in framework builds the MEBN module, so the window has its controller and UBF I/O
			// (a window from MEBNNetworkWindow's no-argument constructor has neither)
			UnBBayesModule module = new MEBNWindowBuilder().buildUnBBayesModule().openFile(ubf);
			module.setFile(own ? ubf : null);
			frame.addWindow(module);
			module.setTitle(MessageFormat.format(resource.getString(titleKey), ubf.getName()));
			module.setVisible(true);
			return module;
		} catch (IOException | RuntimeException e) {
			fail(ubf, e);
			return null;
		}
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
