import java.io.File;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot for section 6 of "Your first Bayesian network", "Try a bigger model"
 * ({@code docs/get-started/first-network.md}, {@code docs/pt/primeira-rede.md}), issue #2464.
 * <p>
 * {@code 06-insurance.png}: {@code examples/gallery/bnlearn/insurance.net} opened and compiled, then Age =
 * Adolescent double-clicked in the evidence tree and Propagate evidence clicked, the steps the page gives.
 * The page's table of Accident before and after the finding is checked by
 * {@code unbbayes.docs.FirstNetworkPageTest}.
 * <p>
 * Arguments: output folder, the path of {@code insurance.net}. Write to its own folder
 * ({@code docs/assets/tutorials/first-network-bigger}), because {@code capture.sh} empties the output folder.
 */
public final class BiggerModelTutorial {

	private BiggerModelTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code insurance.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		NetworkWindow window = Shots.open(frame, new File(args[1]));

		// 2. Compile (after a click on empty canvas, so no node is drawn as selected)
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();

		// 3. Double-click Age's "Adolescent" in the evidence tree, then Propagate evidence
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("Age"),
				"Adolescent"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.settle();
		Shots.shoot(frame, out, "06-insurance.png");

		Shots.quit();
	}
}
