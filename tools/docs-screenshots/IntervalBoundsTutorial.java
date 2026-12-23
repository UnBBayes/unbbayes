import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import unbbayes.gui.EvidenceTree;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Screenshots of "See how sure an answer is" ({@code docs/tutorials/interval-answers.md}, #2589, #2856): the disease
 * test, whose tables have ranges, open, compiled and with Test = positive. Run it through {@code capture.sh}:
 * <pre>
 * tools/docs-screenshots/capture.sh IntervalBoundsTutorial examples/bn/net/DiseaseTest.net \
 *   docs/assets/tutorials/interval-answers [en|pt]
 * </pre>
 * 03-positive.png is also the picture of the what's-new page. The last step, Test = negative, is played and printed,
 * not shot: it shows that the page's instructions work without a reset in between.
 */
public class IntervalBoundsTutorial {

	/**
	 * @param args the output folder, then the network file, which needs its side file next to it
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		Shots.failFast();
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		NetworkWindow window = Shots.open(frame, new File(args[1]));
		// click Disease: its table appears above the drawing
		Shots.onEdt(() -> {
			Node disease = window.getNet().getNode("Disease");
			window.getGraphPane().selectNode(disease);
			window.getGraphPane().showCPT(disease);
			frame.validate();
		});
		Shots.shoot(frame, out, "01-open.png");
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Thread.sleep(3000); // compiles on a background thread, then the first answer
		Shots.settle();
		Shots.shoot(frame, out, "02-compiled.png");
		enter(window, 0);
		Shots.shoot(frame, out, "03-positive.png");
		enter(window, 1);
		ProbabilisticNode disease = (ProbabilisticNode) window.getNet().getNode("Disease");
		System.out.println("wrote nothing; Test = negative gives Disease = yes " + disease.getMarginalAt(0));
		Shots.quit();
	}

	/** Double-clicks a state of Test and propagates, so that the beliefs follow too. */
	private static void enter(NetworkWindow window, int state) throws Exception {
		Shots.onEdt(() -> doubleClick(window.getEvidenceTree(), "Test", state));
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Thread.sleep(2000); // the bounds are computed on a background thread
		Shots.settle();
	}

	/** Sets a finding as a user does: a double-click on the state's row, sent to the tree (no real mouse). */
	@SuppressWarnings("deprecation") // the tree reads the old BUTTON1_MASK through getModifiers()
	private static void doubleClick(EvidenceTree tree, String node, int state) {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
			Node mapped = tree.getNodeMap(row);
			if (mapped != null && mapped.getName().equals(node)) {
				tree.expandPath(new TreePath(row.getPath()));
				TreePath path = new TreePath(((DefaultMutableTreeNode) row.getChildAt(state)).getPath());
				Rectangle r = tree.getPathBounds(path);
				tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
						InputEvent.BUTTON1_MASK, r.x + r.width / 2, r.y + r.height / 2, 2, false, MouseEvent.BUTTON1));
				return;
			}
		}
		throw new IllegalStateException("no row for " + node);
	}
}
