package unbbayes.gui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;

import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.controller.NetworkController;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** A canvas can be drawn from its graph when its controller has no {@link NetworkWindow} (#2959). */
public class GraphPaneWithoutWindowTest {

	/** A controller of a window of another kind, such as the MEBN 2.0 editor's. */
	private static class NoWindowController extends NetworkController {
		private final ProbabilisticNetwork network = new ProbabilisticNetwork("network");

		public Graph getGraph() {
			return network;
		}

		public NetworkWindow getScreen() {
			return null;
		}

		public Node getSelectedNode() {
			return null;
		}
	}

	@Test
	public void theCanvasIsDrawnAgainWithoutAWindow() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			NoWindowController controller = new NoWindowController();
			GraphPane canvas = new GraphPane(controller, new JViewport());
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("rain");
			node.appendState("yes");
			node.setPosition(40, 50);
			controller.network.addNode(node);

			canvas.resetGraph();
			assertNotNull(canvas.getNodeUShape(node));
			assertTrue(canvas.getSelectedGroup().isEmpty());
		});
	}
}
