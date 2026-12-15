import java.awt.Component;
import java.awt.Container;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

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
 * <li>{@code 01-variables.png}: Tools &gt; Learning, the data file chosen, the dialog that picks the
 * variables;</li>
 * <li>{@code 02-compacted.png}: the question whether the file is compacted;</li>
 * <li>{@code 03-algorithm.png}: the variable order, paradigm, algorithm and metric, with the dialog's defaults
 * (GES and BIC since #1083) and the bootstrap option of #1863;</li>
 * <li>{@code 04-structure.png}: the learned arcs, in the dialog where they can be changed; GES leaves two
 * edges undirected, which the reader then orients by clicking them, as the page says (#1086);</li>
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

		// 3. Keep the column order and the defaults: Scoring, GES, BIC (#1083); GES needs no order, so no K2
		// warning comes up
		JDialog algorithm = Dialogs.waitForDialogOfClass("OrdenationWindow");
		Dialogs.shootWithDialog(frame, algorithm, out, "03-algorithm.png");
		Dialogs.click(algorithm, "Continue", "Continuar"); // EN, PT (#492)

		// 4. The learned structure, which can still be changed; the second toolbar button learns the
		// probabilities and opens the network
		JDialog structure = Dialogs.waitForDialogOfClass("LearningPNEditionDialog");
		Dialogs.shootWithDialog(frame, structure, out, "04-structure.png");
		// GES returns an equivalence class: Fumante - Cance and Fumante - Bronquite come without an arrow, and
		// the rebuild button refuses undirected lines ("All arcs must be directed."). The page has the reader
		// click each one once, which points it away from Fumante (#1086).
		orientUndirectedLines(structure);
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
	 * Clicks, once each, the lines of the structure dialog that have no arrow, as the reader does: a left click on
	 * an undirected line gives it a direction (see {@code UShapeLine#mouseClicked}). The events go through the
	 * line's own listeners, on the event thread; nothing touches the real mouse. Prints the edges afterwards, so
	 * the run's log shows the orientation the page describes, and fails if a line is still undirected.
	 *
	 * @param structure the Edit the Learned Network dialog
	 */
	private static void orientUndirectedLines(JDialog structure) throws Exception {
		Shots.onEdt(() -> {
			List<UShapeLine> lines = new ArrayList<UShapeLine>();
			collectLines(structure.getContentPane(), lines);
			for (UShapeLine line : lines) {
				Edge edge = line.getEdge();
				if (edge != null && !edge.hasDirection()) {
					line.dispatchEvent(new MouseEvent(line, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
							InputEvent.BUTTON1_DOWN_MASK, 2, 2, 1, false, MouseEvent.BUTTON1));
				}
			}
			for (UShapeLine line : lines) {
				Edge edge = line.getEdge();
				if (edge == null) {
					continue;
				}
				System.out.println("edge " + edge.getOriginNode().getName() + " -> "
						+ edge.getDestinationNode().getName() + (edge.hasDirection() ? "" : " (undirected)"));
				if (!edge.hasDirection()) {
					throw new IllegalStateException("still undirected after a click: " + edge);
				}
			}
		});
		Shots.settle();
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
