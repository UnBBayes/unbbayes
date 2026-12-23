import java.io.File;

import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JTabbedPane;

import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Screenshots for "Try subjective Bayesian networks" ({@code docs/tutorials/sbn.md}), issues #504 and #443.
 * Run it with the SBN plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the one
 * the page describes, through the same menus and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-reader.png}: File &gt; Open, the file chosen, the question which reader to use,
 * NET (Dirichlet dist.) chosen;</li>
 * <li>{@code 02-opinion.png}: node Alarm selected, its Opinion Table tab;</li>
 * <li>{@code 03-algorithm.png}: Global Option with Monte-Carlo SBN chosen;</li>
 * <li>{@code 04-compiled.png}: after Compile;</li>
 * <li>{@code 05-alarm.png}: Alarm = on entered and propagated (Monte Carlo: numbers vary between runs).</li>
 * </ol>
 * Since #565 no module asks to open a {@code .net} file besides the Bayesian network editor, so File &gt; Open
 * asks only which reader to use (#1546). If an installed plug-in still claims {@code .net} files, the scenario
 * keeps the default module (Probabilistic Network) without a picture and goes on to the reader question.
 * Arguments: output folder, network file ({@code intruder.net}). Uses only core classes, so it compiles
 * without the plug-in's jars.
 */
public final class SbnTutorial {

	/** The reader that keeps a {@code .net} file's tables as counts, as the I/O extension conflict lists it. */
	private static final String DIRICHLET_READER = "NET (Dirichlet dist.)";

	private SbnTutorial() {
	}

	/**
	 * Tells whether a question dialog's combo box lists an item, to tell the reader question from the module one.
	 *
	 * @param dialog the question
	 * @param item the item's text
	 * @return true if the dialog's first combo box has the item
	 */
	private static boolean offers(JDialog dialog, String item) throws Exception {
		boolean[] found = new boolean[1];
		Shots.onEdt(() -> {
			JComboBox<?> combo = Dialogs.component(dialog, JComboBox.class);
			for (int i = 0; i < combo.getItemCount(); i++) {
				found[0] |= item.equals(String.valueOf(combo.getItemAt(i)));
			}
		});
		return found[0];
	}

	/**
	 * @param args the output folder and the path of the network file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open; two readers handle .net files, so UnBBayes asks which one to use
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JDialog conflict = waitForDialogWithCombo(null);
		if (!offers(conflict, DIRICHLET_READER)) {
			// a plug-in still claims .net files and asks which module opens it (not the case since #565):
			// keep the default, the Bayesian network editor ("Probabilistic Network"), and wait for the reader
			Dialogs.click(conflict, "OK");
			conflict = waitForDialogWithCombo(conflict);
		}
		// which reader: the one that keeps the counts
		JComboBox<?> readers = Dialogs.component(conflict, JComboBox.class);
		Shots.onEdt(() -> readers.setSelectedItem(DIRICHLET_READER));
		Dialogs.shootWithDialog(frame, conflict, out, "01-reader.png");
		Dialogs.click(conflict, "OK");

		NetworkWindow window = waitForNetworkWindow(frame);
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});

		// 2. Click Alarm, then the Opinion Table tab above the drawing
		Shots.onEdt(() -> {
			GraphPane pane = window.getGraphPane();
			Node alarm = window.getNet().getNode("Alarm");
			pane.selectNode(alarm);
			pane.showCPT(alarm);
			frame.validate();
		});
		Shots.settle();
		Shots.onEdt(() -> {
			JTabbedPane tabs = Dialogs.component(window.getNetWindowEdition(), JTabbedPane.class);
			tabs.setSelectedIndex(tabs.indexOfTab("Opinion Table"));
			frame.validate();
		});
		Shots.settle();
		// the tab opens too short to show the table (#563): drag the bar below it down, as a reader does
		Shots.onEdt(() -> {
			window.getNetWindowEdition().getCenterPanel().setDividerLocation(260);
			frame.validate();
		});
		Shots.shoot(frame, out, "02-opinion.png");

		// 3. Global Option: choose the Monte-Carlo SBN algorithm and confirm
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Dialogs.clickLater(window.getNetWindowEdition().getBtnGlobalOption());
		JDialog options = Dialogs.waitForDialogOfClass("GlobalOptionsDialog");
		// the dialog lists the algorithms of the installed plug-ins a moment after it opens
		javax.swing.AbstractButton sbn = null;
		for (int i = 0; i < 50 && sbn == null; i++) {
			Shots.onEdt(() -> { });
			sbn = radio(options, "Monte-Carlo SBN");
			if (sbn == null) {
				Thread.sleep(200);
			}
		}
		if (sbn == null) {
			StringBuilder all = new StringBuilder();
			listButtons(options, all);
			throw new IllegalStateException("no algorithm Monte-Carlo SBN; the dialog has " + all);
		}
		javax.swing.AbstractButton chosen = sbn;
		Shots.onEdt(chosen::doClick);
		Shots.settle();
		Dialogs.shootWithDialog(frame, options, out, "03-algorithm.png");
		Dialogs.click(options, Dialogs.button(options, "Confirm") != null ? "Confirm" : "Confirmar");
		Shots.settle();

		// 4. Compile
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.shoot(frame, out, "04-compiled.png");

		// 5. The alarm went off
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("Alarm"), "on"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.shoot(frame, out, "05-alarm.png");

		Shots.quit();
	}

	/**
	 * Waits for an input dialog with a combo box (the questions which module and which reader to use).
	 *
	 * @param previous a dialog to ignore (the previous question, which may still be closing), or null
	 */
	private static JDialog waitForDialogWithCombo(JDialog previous) throws Exception {
		for (int i = 0; i < 300; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (java.awt.Window w : java.awt.Window.getWindows()) {
					if (w instanceof JDialog && w != previous && w.isShowing() && Dialogs.component((JDialog) w, JComboBox.class) != null) {
						found[0] = (JDialog) w;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no dialog asked which reader to use");
	}

	/**
	 * Finds the algorithm's radio button in the Global Option dialog: a {@link javax.swing.JRadioButton} today,
	 * a {@link JRadioButtonMenuItem} in older versions (#2035).
	 */
	private static javax.swing.AbstractButton radio(java.awt.Container root, String text) {
		for (java.awt.Component c : root.getComponents()) {
			if ((c instanceof javax.swing.JRadioButton || c instanceof JRadioButtonMenuItem)
					&& text.equals(((javax.swing.AbstractButton) c).getText())) {
				return (javax.swing.AbstractButton) c;
			}
			if (c instanceof java.awt.Container) {
				javax.swing.AbstractButton inner = radio((java.awt.Container) c, text);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/** Lists the texts of every button in a container, for the error message. */
	private static void listButtons(java.awt.Container root, StringBuilder all) {
		for (java.awt.Component c : root.getComponents()) {
			if (c instanceof javax.swing.AbstractButton) {
				all.append(c.getClass().getSimpleName()).append('=').append(((javax.swing.AbstractButton) c).getText()).append("; ");
			}
			if (c instanceof java.awt.Container) {
				listButtons((java.awt.Container) c, all);
			}
		}
	}

	/** Waits for the window of the opened network. */
	private static NetworkWindow waitForNetworkWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] selected = new JInternalFrame[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] instanceof NetworkWindow) {
				Shots.settle();
				return (NetworkWindow) selected[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the network did not open");
	}
}
