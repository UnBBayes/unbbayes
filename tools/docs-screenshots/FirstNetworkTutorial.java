import java.io.File;

import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Screenshots for "Your first Bayesian network" ({@code docs/get-started/first-network.md}), issue #411.
 * Each step is the one the page describes, done through the same GUI path a reader uses:
 * <ol>
 * <li>{@code 01-open.png}: {@code asia.net} opened, in edit mode;</li>
 * <li>{@code 02-table.png}: node D selected, its probability table shown;</li>
 * <li>{@code 03-compiled.png}: after Compile, the prior probabilities;</li>
 * <li>{@code 04-xray.png}: X = yes double-clicked in the evidence tree, then Propagate evidence;</li>
 * <li>{@code 05-explaining-away.png}: D = yes and A = yes added the same way.</li>
 * </ol>
 * Arguments: output folder, network file.
 */
public final class FirstNetworkTutorial {

	private FirstNetworkTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code asia.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		NetworkWindow window = Shots.open(frame, new File(args[1]));
		Shots.shoot(frame, out, "01-open.png");

		// 2. Click a node: its table appears above the drawing
		Shots.onEdt(() -> {
			GraphPane pane = window.getGraphPane();
			Node d = window.getNet().getNode("D");
			pane.selectNode(d);
			pane.showCPT(d);
			frame.validate();
		});
		Shots.shoot(frame, out, "02-table.png");

		// 3. Compile (after a click on empty canvas, so no node is drawn as selected)
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.shoot(frame, out, "03-compiled.png");

		// 4. Double-click X's "yes" in the evidence tree, then Propagate evidence
		evidence(window, "X");
		Shots.shoot(frame, out, "04-xray.png");

		// 5. Dyspnoea, then the visit to Asia: tuberculosis explains away the X-ray
		evidence(window, "D");
		evidence(window, "A");
		Shots.shoot(frame, out, "05-explaining-away.png");

		Shots.quit();
	}

	/** Enters "yes" for a node as a double-click in the evidence tree does, then propagates. */
	private static void evidence(NetworkWindow window, String node) throws Exception {
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode(node), "yes"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.settle();
	}
}
