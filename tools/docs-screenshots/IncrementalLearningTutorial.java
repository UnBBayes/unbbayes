import java.io.File;
import java.nio.file.Files;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JInternalFrame;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Update a network with new data" ({@code docs/tutorials/incremental-learning.md}), issues
 * #415 and #443. Run it with the Incremental Learning plug-in installed (see {@code capture.sh},
 * {@code UNBBAYES_HOME}). Each step is the one the page describes, through the same menus, file choosers and
 * dialogs a reader uses. Tools &gt; Incremental Learning runs twice:
 * <ol>
 * <li>the first time with the network learned from {@code Chest_Clinic.txt}, no frontier set and the same
 * data, to save the frontier set ({@code 01-network-file.png}, {@code 02-frontier-set.png},
 * {@code 03-training-set.png}, {@code 04-structure.png}, {@code 05-save-network.png},
 * {@code 06-save-frontier-set.png});</li>
 * <li>the second time with the saved network and frontier set and the new cases
 * ({@code 07-structure.png}, {@code 08-updated.png});</li>
 * <li>then Asia = Visit entered and propagated in the updated network ({@code 09-visit.png}).</li>
 * </ol>
 * Arguments: output folder, the plug-in's {@code examples} folder (with {@code Chest_Clinic_learned.net},
 * {@code Chest_Clinic.txt} and {@code Chest_Clinic_new_cases.txt}).
 */
public final class IncrementalLearningTutorial {

	private IncrementalLearningTutorial() {
	}

	/**
	 * @param args the output folder and the examples folder
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File examples = new File(args[1]);
		// the reader's own folder, where the updated network and the frontier set are saved
		File work = Files.createTempDirectory("incremental-learning").toFile();
		File network = new File(work, "clinic.net");
		File frontierSet = new File(work, "clinic.obj");
		UnBBayesFrame frame = Shots.start();

		// 1. First run: the network, no frontier set yet, the data it was learned from
		Dialogs.clickLater(Dialogs.menuItem(frame, "Incremental Learning", "Aprendizagem Incremental"));
		JDialog chooser = Dialogs.waitForFileChooser();
		Dialogs.shootWithDialog(frame, chooser, out, "01-network-file.png");
		Dialogs.chooseFile(chooser, new File(examples, "Chest_Clinic_learned.net"));

		chooser = nextFileChooser(chooser);
		Dialogs.shootWithDialog(frame, chooser, out, "02-frontier-set.png");
		cancel(chooser);

		chooser = nextFileChooser(chooser);
		Dialogs.shootWithDialog(frame, chooser, out, "03-training-set.png");
		Dialogs.chooseFile(chooser, new File(examples, "Chest_Clinic.txt"));
		answerDataDialogs();

		JDialog structure = Dialogs.waitForDialogOfClass("LearningPNEditionDialog");
		Dialogs.shootWithDialog(frame, structure, out, "04-structure.png");
		rebuild(structure);

		// the network opens; then the plug-in asks where to save it and the frontier set
		chooser = Dialogs.waitForFileChooser();
		maximize(frame);
		Dialogs.shootWithDialog(frame, chooser, out, "05-save-network.png");
		Dialogs.chooseFile(chooser, network);
		chooser = nextFileChooser(chooser);
		Dialogs.shootWithDialog(frame, chooser, out, "06-save-frontier-set.png");
		Dialogs.chooseFile(chooser, frontierSet);
		waitUntilClosed(chooser);
		closeNetworkWindows(frame);

		// 2. Second run: the saved network and frontier set, and the new cases
		Dialogs.clickLater(Dialogs.menuItem(frame, "Incremental Learning", "Aprendizagem Incremental"));
		chooser = Dialogs.waitForFileChooser();
		Dialogs.chooseFile(chooser, network);
		chooser = nextFileChooser(chooser);
		Dialogs.chooseFile(chooser, frontierSet);
		chooser = nextFileChooser(chooser);
		Dialogs.chooseFile(chooser, new File(examples, "Chest_Clinic_new_cases.txt"));
		answerDataDialogs();

		structure = Dialogs.waitForDialogOfClass("LearningPNEditionDialog");
		Dialogs.shootWithDialog(frame, structure, out, "07-structure.png");
		rebuild(structure);

		chooser = Dialogs.waitForFileChooser();
		maximize(frame);
		Dialogs.chooseFile(chooser, new File(work, "clinic-updated.net"));
		chooser = nextFileChooser(chooser);
		Dialogs.chooseFile(chooser, new File(work, "clinic-updated.obj"));
		waitUntilClosed(chooser);
		Shots.shoot(frame, out, "08-updated.png");

		// 3. A patient who visited Asia
		Shots.onEdt(() -> {
			NetworkWindow window = (NetworkWindow) frame.getSelectedWindow();
			window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("Asia"), "Visit");
		});
		Shots.settle();
		Shots.onEdt(() -> ((NetworkWindow) frame.getSelectedWindow()).getNetWindowCompilation().getPropagate()
				.doClick());
		Shots.shoot(frame, out, "09-visit.png");

		Shots.quit();
	}

	/** Keeps every column ({@code OK}) and says the file is not compacted ({@code No}). */
	private static void answerDataDialogs() throws Exception {
		// by class and by each language's text: the windows read their texts from EN/PT bundles (#492)
		// the compacted-file question comes before the variables since #1857
		Dialogs.click(Dialogs.waitForDialogOfClass("CompactFileWindow"), "No", "N\u00e3o");
		Dialogs.click(Dialogs.waitForDialogOfClass("ChooseVariablesWindow"), "OK");
	}

	/** Clicks the second toolbar button, Rebuild net structure and return to edit mode. */
	private static void rebuild(JDialog structure) {
		Dialogs.clickLater((AbstractButton) Dialogs.component(structure, JToolBar.class).getComponent(1));
	}

	/** Clicks Cancel in a file chooser, as a reader does when there is no frontier set yet. */
	private static void cancel(JDialog chooser) {
		JFileChooser fileChooser = Dialogs.component(chooser, JFileChooser.class);
		SwingUtilities.invokeLater(fileChooser::cancelSelection);
	}

	/** Waits until the given chooser closes and the next one opens. */
	private static JDialog nextFileChooser(JDialog previous) throws Exception {
		waitUntilClosed(previous);
		return Dialogs.waitForFileChooser();
	}

	private static void waitUntilClosed(JDialog dialog) throws Exception {
		for (int i = 0; i < 300 && dialog.isShowing(); i++) {
			Thread.sleep(100);
		}
		Shots.settle();
	}

	/** Maximizes the network window the plug-in opened. */
	private static void maximize(UnBBayesFrame frame) throws Exception {
		Shots.onEdt(() -> {
			JInternalFrame selected = frame.getSelectedWindow();
			if (selected instanceof NetworkWindow) {
				try {
					selected.setMaximum(true);
				} catch (java.beans.PropertyVetoException e) {
					throw new RuntimeException(e);
				}
			}
		});
		Shots.settle();
	}

	/** Closes the network windows of the first run, so the second run's window is the only one. */
	private static void closeNetworkWindows(UnBBayesFrame frame) throws Exception {
		Shots.onEdt(() -> {
			for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
				if (window instanceof NetworkWindow) {
					window.dispose();
				}
			}
		});
		Shots.settle();
	}
}
