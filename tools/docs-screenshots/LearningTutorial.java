import java.io.File;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Learn a network from data" ({@code docs/tutorials/learning.md}), issues #414 and #443.
 * Run it with the Learning plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the
 * one the page describes, through the same menus and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-variables.png}: Tools &gt; Learning, the data file chosen, the dialog that picks the
 * variables;</li>
 * <li>{@code 02-compacted.png}: the question whether the file is compacted;</li>
 * <li>{@code 03-algorithm.png}: the variable order, paradigm, algorithm and metric;</li>
 * <li>{@code 04-structure.png}: the learned arcs, in the dialog where they can be changed;</li>
 * <li>{@code 05-learned.png}: the learned network, opened compiled, with its probabilities;</li>
 * <li>{@code 06-xray.png}: XRay = Abnormal entered and propagated.</li>
 * </ol>
 * Arguments: output folder, data file ({@code Chest_Clinic.txt}).
 */
public final class LearningTutorial {

	private LearningTutorial() {
	}

	/**
	 * @param args the output folder and the path of the data file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. Tools > Learning opens a file chooser; then the variables to use
		Dialogs.clickLater(Dialogs.menuItem(frame, "Learning", "Aprendizagem"));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JDialog variables = Dialogs.waitForDialogOfClass("ChooseVariablesWindow");
		Dialogs.shootWithDialog(frame, variables, out, "01-variables.png");
		Dialogs.click(variables, "OK");

		// 2. Not a compacted file (no count column)
		JDialog compacted = Dialogs.waitForDialogOfClass("CompactFileWindow");
		Dialogs.shootWithDialog(frame, compacted, out, "02-compacted.png");
		Dialogs.click(compacted, "No", "N\u00e3o"); // EN, PT (#492)

		// 3. Keep the column order and the defaults: Scoring, K2, MDL
		JDialog algorithm = Dialogs.waitForDialogOfClass("OrdenationWindow");
		Dialogs.shootWithDialog(frame, algorithm, out, "03-algorithm.png");
		Dialogs.click(algorithm, "Continue", "Continuar"); // EN, PT (#492)

		// 4. The learned structure, which can still be changed; the second toolbar button learns the
		// probabilities and opens the network
		JDialog structure = Dialogs.waitForDialogOfClass("LearningPNEditionDialog");
		Dialogs.shootWithDialog(frame, structure, out, "04-structure.png");
		Dialogs.clickLater((javax.swing.AbstractButton) Dialogs.component(structure, javax.swing.JToolBar.class)
				.getComponent(1));

		// 5. The learned network opens in its own window, already compiled
		NetworkWindow window = waitForNetworkWindow(frame);
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.shoot(frame, out, "05-learned.png");

		// 6. An abnormal X-ray
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("XRay"),
				"Abnormal"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.shoot(frame, out, "06-xray.png");

		Shots.quit();
	}

	/** Waits for the window of the learned network. */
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
		throw new IllegalStateException("the learned network did not open");
	}
}
