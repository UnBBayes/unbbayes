package unbbayes.gui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * #291: a right-click on a state of a decision node in the evidence tree did nothing useful: it cast the node to a chance
 * node and showed "class unbbayes.prs.id.DecisionNode cannot be cast to class unbbayes.prs.bn.ProbabilisticNode". A
 * decision or utility node takes no likelihood evidence, so the gesture is now ignored for them.
 */
public class EvidenceTreeDecisionRightClickTest {

	/** Only a chance node takes likelihood evidence. */
	@Test
	public void onlyAChanceNodeTakesLikelihood() {
		assertTrue(EvidenceTree.takesLikelihood(new ProbabilisticNode()));
		assertFalse(EvidenceTree.takesLikelihood(new DecisionNode()));
		assertFalse(EvidenceTree.takesLikelihood(new UtilityNode()));
		assertFalse(EvidenceTree.takesLikelihood(null));
	}

	/**
	 * The right-click path on car_buyer.net's decision node D3 returns without a dialog or an error. It runs on a
	 * thread that is given a few seconds: the old code opened a modal error dialog there, which never returns.
	 */
	@Test(timeout = 60000)
	public void rightClickOnADecisionNodeDoesNothing() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/car_buyer.net"));
		new JunctionTreeAlgorithm(net).run();
		final EvidenceTree tree = new EvidenceTree(net, new NetworkWindow(net));
		tree.updateTree(false);
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		DefaultMutableTreeNode decisionRow = null;
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
			Node mapped = tree.getNodeMap(row);
			if (mapped instanceof DecisionNode) {
				decisionRow = row;
			}
		}
		assertTrue("car_buyer.net has a decision node row", decisionRow != null);
		final DefaultMutableTreeNode row = decisionRow;
		final Method show = EvidenceTree.class.getDeclaredMethod("showLikelihood", DefaultMutableTreeNode.class);
		show.setAccessible(true);
		final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		Thread thread = new Thread(new Runnable() {
			public void run() {
				try {
					show.invoke(tree, row);
				} catch (Throwable t) {
					failure.set(t);
				}
			}
		});
		thread.setDaemon(true);
		thread.start();
		thread.join(5000);
		assertFalse("showLikelihood on a decision node must return, not wait on a dialog", thread.isAlive());
		assertNull("showLikelihood on a decision node must not throw: " + failure.get(), failure.get());
	}
}
