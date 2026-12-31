package unbbayes.gui.continuous;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;

/** A mean or variance confirmed in a continuous node's panel is one Undo step (#4974). */
public class ContinuousTypingUndoTest {

	@Test
	public void aConfirmedValueIsOneStep() throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			ProbabilisticNetwork net = new ProbabilisticNetwork("typed");
			ContinuousNode node = new ContinuousNode();
			node.setName("X");
			net.addNode(node);
			ProbabilisticNode parent = new ProbabilisticNode();
			parent.setName("D");
			parent.appendState("yes");
			parent.appendState("no");
			net.addNode(parent);
			try {
				net.addEdge(new Edge(parent, node));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			UnBBayesFrame frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			try {
				NetworkWindow window = new NetworkWindow(net);
				frame.addWindow(window);
				window.setVisible(true);
				window.getNetworkController().createTable(node);
				ContinuousNormalDistributionPane pane = find(window);
				CNNormalDistribution distribution = node.getCnNormalDistribution();

				pane.selectParentState("D", 1);
				pane.setMeanText("100");
				pane.setVarianceText("9");
				pane.getConfirmButton().doClick();
				assertEquals(100, distribution.getMean(1), 0);
				assertEquals(9, distribution.getVariance(1), 0);

				pane.getConfirmButton().doClick(); // the same numbers again: no second step
				window.getGraphPane().getUndoManager().undo();
				assertEquals(0, distribution.getMean(1), 0);
				assertEquals(1, distribution.getVariance(1), 0);
				assertEquals(1, find(window).getDiscreteParentNodeStateSelectedList()[0]); // the state is still chosen
				assertEquals("0.0", find(window).getMeanText());
				assertEquals(false, window.getGraphPane().getUndoManager().canUndo());

				window.getGraphPane().getUndoManager().redo();
				assertEquals(100, distribution.getMean(1), 0);
				assertEquals("100.0", find(window).getMeanText()); // the panel shows it too
			} finally {
				frame.dispose();
			}
		});
	}

	private static ContinuousNormalDistributionPane find(Container in) {
		for (Component each : in.getComponents()) {
			if (each instanceof ContinuousNormalDistributionPane) {
				return (ContinuousNormalDistributionPane) each;
			}
			ContinuousNormalDistributionPane inside = each instanceof Container ? find((Container) each) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}
}
