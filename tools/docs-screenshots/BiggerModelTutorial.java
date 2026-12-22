import java.io.File;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import unbbayes.gui.EvidenceTree;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot for section 6 of "Your first Bayesian network", "Try a bigger model"
 * ({@code docs/get-started/first-network.md}, {@code docs/pt/primeira-rede.md}), issue #2464.
 * <p>
 * {@code 06-insurance.png}: {@code examples/gallery/bnlearn/insurance.net} opened and compiled, then Age =
 * Adolescent double-clicked in the evidence tree and Propagate evidence clicked, then Accident opened in
 * the tree (the others closed) and the tree scrolled to it: the steps the page gives.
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

		// 4. Open Accident: in the tree only Age (the finding) and Accident stay open, scrolled to Accident
		Shots.onEdt(() -> {
			EvidenceTree tree = window.getEvidenceTree();
			tree.collapseTree();
			for (int row = tree.getRowCount() - 1; row >= 0; row--) {
				TreePath path = tree.getPathForRow(row);
				unbbayes.prs.Node node = tree.getNodeMap((DefaultMutableTreeNode) path.getLastPathComponent());
				if (node != null && ("Age".equals(node.getName()) || "Accident".equals(node.getName()))) {
					tree.expandPath(path);
				}
			}
			tree.scrollRowToVisible(tree.getRowCount() - 1);
			for (int row = 0; row < tree.getRowCount(); row++) {
				TreePath path = tree.getPathForRow(row);
				unbbayes.prs.Node node = tree.getNodeMap((DefaultMutableTreeNode) path.getLastPathComponent());
				if (node != null && "Accident".equals(node.getName())) {
					tree.scrollRowToVisible(Math.min(row + 4, tree.getRowCount() - 1)); // its four states
				}
			}
		});
		Shots.settle();
		Shots.shoot(frame, out, "06-insurance.png");

		Shots.quit();
	}
}
