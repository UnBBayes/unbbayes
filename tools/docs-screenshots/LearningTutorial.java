import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;

import unbbayes.draw.UShapeLine;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Edge;

/**
 * Screenshots for "Learn a network from data" ({@code docs/tutorials/learning.md}), issues #414 and #443.
 * Run it with the Learning plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the
 * one the page describes, through the same menus and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-compacted.png}: Tools &gt; Learning, the data file chosen, the question whether the file is
 * compacted, which comes first so that a count column is not offered as a variable (#1857);</li>
 * <li>{@code 02-variables.png}: the dialog that picks the variables;</li>
 * <li>{@code 03-algorithm.png}: the variable order, paradigm, algorithm and metric, with the dialog's defaults
 * (GES and BIC since #1083) and the bootstrap option of #1863;</li>
 * <li>{@code 04-structure.png}: the learned arcs, in the dialog where they can be changed; the two edges GES
 * leaves undirected come with the direction the API gives them, drawn dashed, and the dialog goes on with no
 * click, as the page says (#1086, #1906);</li>
 * <li>{@code 05-learned.png}: the learned network, opened compiled, with its probabilities;</li>
 * <li>{@code 06-xray.png}: XRay = Abnormal entered and propagated;</li>
 * <li>{@code 07-pcstable.png}: the algorithm dialog of step 3 with the paradigm IC and PC-stable chosen, which
 * enables PC-stable's limit on sparse tests and its "No limit (may be slow)" option (#2266); taken before step 4,
 * which then runs with the defaults again.</li>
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

		// Tools > Learning opens a file chooser
		Dialogs.clickLater(Dialogs.menuItem(frame, "Learning", "Aprendizagem"));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		// 1. Not a compacted file (no count column); the question comes first since #1857
		JDialog compacted = Dialogs.waitForDialogOfClass("CompactFileWindow");
		Dialogs.shootWithDialog(frame, compacted, out, "01-compacted.png");
		Dialogs.click(compacted, "No", "N\u00e3o"); // EN, PT (#492)

		// 2. The variables to use
		JDialog variables = Dialogs.waitForDialogOfClass("ChooseVariablesWindow");
		Dialogs.shootWithDialog(frame, variables, out, "02-variables.png");
		Dialogs.click(variables, "OK");

		// 3. Keep the column order and the defaults: Scoring, GES, BIC (#1083); GES needs no order, so no K2
		// warning comes up
		JDialog algorithm = Dialogs.waitForDialogOfClass("OrdenationWindow");
		Dialogs.shootWithDialog(frame, algorithm, out, "03-algorithm.png");
		// 7. The PC-stable limit (#2266), enabled once the paradigm IC and PC-stable are chosen; then back to the
		// defaults, so steps 4 to 6 are the same as without this shot
		shootPcStable(frame, algorithm, out);
		Dialogs.click(algorithm, "Continue", "Continuar"); // EN, PT (#492)

		// 4. The learned structure, which can still be changed; the second toolbar button learns the
		// probabilities and opens the network
		JDialog structure = Dialogs.waitForDialogOfClass("LearningPNEditionDialog");
		Dialogs.shootWithDialog(frame, structure, out, "04-structure.png");
		// GES returns an equivalence class: Cance - Fumante and Fumante - Bronquite come oriented as the API
		// orients them, drawn dashed, and the rebuild button goes on with no click (#1906)
		printLines(structure);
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
		printMarginals(window, "before");

		// 6. An abnormal X-ray
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("XRay"),
				"Abnormal"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.shoot(frame, out, "06-xray.png");
		printMarginals(window, "given XRay = Abnormal");

		Shots.quit();
	}

	/**
	 * Chooses the paradigm IC (whose first algorithm is PC-stable), paints the dialog into {@code 07-pcstable.png}
	 * with PC-stable's limit and its "No limit (may be slow)" option enabled (#2266), then chooses Scoring, GES
	 * and BIC again. The dialog's combo boxes are, in order, the paradigm, the algorithm and the metric.
	 *
	 * @param frame the main window
	 * @param algorithm the algorithm dialog
	 * @param out the output folder
	 */
	private static void shootPcStable(UnBBayesFrame frame, JDialog algorithm, File out) throws Exception {
		List<JComboBox<?>> combos = new ArrayList<JComboBox<?>>();
		Shots.onEdt(() -> collectCombos(algorithm.getContentPane(), combos));
		if (combos.size() < 3) {
			throw new IllegalStateException("expected the paradigm, algorithm and metric lists, found " + combos.size());
		}
		Shots.onEdt(() -> combos.get(0).setSelectedItem("IC"));
		Shots.settle();
		Shots.onEdt(() -> System.out.println("pc-stable shot: " + combos.get(1).getSelectedItem()));
		Dialogs.shootWithDialog(frame, algorithm, out, "07-pcstable.png");
		Shots.onEdt(() -> {
			combos.get(0).setSelectedItem("Scoring");
			combos.get(1).setSelectedItem("GES");
			combos.get(2).setSelectedItem("BIC");
		});
		Shots.settle();
		Shots.onEdt(() -> System.out.println("back to: " + combos.get(0).getSelectedItem() + ", "
				+ combos.get(1).getSelectedItem() + ", " + combos.get(2).getSelectedItem()));
	}

	/** Adds every {@link JComboBox} under {@code root} to {@code combos}, in the order of the component tree. */
	private static void collectCombos(Container root, List<JComboBox<?>> combos) {
		for (Component child : root.getComponents()) {
			if (child instanceof JComboBox) {
				combos.add((JComboBox<?>) child);
			}
			if (child instanceof Container) {
				collectCombos((Container) child, combos);
			}
		}
	}

	/**
	 * Prints the lines of the structure dialog, each with "(dashed)" when it is drawn as an arc the class leaves
	 * undirected, so the run's log shows the orientation the page describes; fails if a line has no arrow, which
	 * the rebuild button would refuse (#1906). Only reads the dialog: nothing is clicked.
	 *
	 * @param structure the Edit the Learned Network dialog
	 */
	private static void printLines(JDialog structure) throws Exception {
		Shots.onEdt(() -> {
			List<UShapeLine> lines = new ArrayList<UShapeLine>();
			collectLines(structure.getContentPane(), lines);
			for (UShapeLine line : lines) {
				Edge edge = line.getEdge();
				if (edge == null) {
					continue;
				}
				boolean dashed = line.getStroke() != null && line.getStroke().getDashArray() != null;
				System.out.println("edge " + edge.getOriginNode().getName() + " -> "
						+ edge.getDestinationNode().getName() + (dashed ? " (dashed)" : "")
						+ (edge.hasDirection() ? "" : " (undirected)"));
				if (!edge.hasDirection()) {
					throw new IllegalStateException("a line without an arrow: " + edge);
				}
			}
		});
	}

	/** Adds every {@link UShapeLine} under {@code root} to {@code lines}. */
	private static void collectLines(Container root, List<UShapeLine> lines) {
		for (Component child : root.getComponents()) {
			if (child instanceof UShapeLine) {
				lines.add((UShapeLine) child);
			}
			if (child instanceof Container) {
				collectLines((Container) child, lines);
			}
		}
	}

	/**
	 * Prints every node's probabilities as the window shows them, so the run's log can be compared with the
	 * page's table (which {@code LearningPageTest} checks against the API).
	 */
	private static void printMarginals(NetworkWindow window, String when) throws Exception {
		Shots.onEdt(() -> {
			for (unbbayes.prs.Node node : window.getNet().getNodes()) {
				StringBuilder line = new StringBuilder("marginals " + when + ": " + node.getName());
				unbbayes.prs.bn.ProbabilisticNode p = (unbbayes.prs.bn.ProbabilisticNode) node;
				for (int i = 0; i < p.getStatesSize(); i++) {
					line.append(String.format(java.util.Locale.ROOT, " %s=%.2f%%", p.getStateAt(i),
							p.getMarginalAt(i) * 100));
				}
				System.out.println(line);
			}
		});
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
