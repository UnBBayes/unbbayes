package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Random;

import javax.swing.JInternalFrame;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

public class PositionAdjustmentUtilsTest {

	private static boolean debugMode;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	@Test
	public final void testAdjustPositionProbabilisticNetwork()
			throws Exception {

		int numNode = 10;
		int numArcs = 12;
		long seed = 1;

		// create a probabilistic network from scratch
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");

		// create nodes in net
		for (int i = 0; i < numNode; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("Node" + i);
			node.appendState("false");
			node.appendState("true");
			node.getProbabilityFunction().addVariable(node);

			// all nodes are in same position
			node.setPosition(0, 0);
			net.addNode(node);
		}

		// randomly create arcs
		Random rand = new Random(seed);
		for (int i = 0; i < numArcs; i++) {
			// randomly pick a node
			Node node1 = net.getNodeAt(rand.nextInt(net.getNodeCount()));

			// randomly pick another node
			Node node2 = null;
			do {
				node2 = net.getNodeAt(rand.nextInt(net.getNodeCount()));
			} while (node1 == node2);

			// ensure consistent ordering by ensuring that
			// index(node1) < index(node2)
			if (net.getNodeIndex(node1.getName()) >= net
					.getNodeIndex(node2.getName())) {
				Node swap = node1;
				node1 = node2;
				node2 = swap;
			}

			// create and add the arc to net
			if (net.getEdge(node2, node1) != null) {
				// arc exists. Randomly pick nodes again
				i--;
				continue;
			}

			net.addEdge(new Edge(node2, node1));

		}

		// make sure number of nodes and arcs are fine
		assertEquals(net.getNodes().size(), net.getNodeCount());
		assertEquals(numNode, net.getNodeCount());
		assertEquals(numArcs, net.getEdges().size());

		// all nodes are in same position (0,0) with error margin 0.5
		for (Node node : net.getNodes()) {
			assertEquals(0d, node.getPosition().getX(), 0.5);
			assertEquals(0d, node.getPosition().getY(), 0.5);
		}

		// reorganize position of nodes
		PositionAdjustmentUtils.adjustPositionProbabilisticNetwork(net);

		// make sure number of nodes and arcs are fine
		assertEquals(net.getNodes().size(), net.getNodeCount());
		assertEquals(numNode, net.getNodeCount());
		assertEquals(numArcs, net.getEdges().size());

		// at least one node was moved from position (0,0)
		int numMovedNodes = 0;
		for (Node node : net.getNodes()) {
			if (Math.abs(node.getPosition().getX()) > 0.5) {
				// sufficiently moved in X axis
				numMovedNodes++;
			} else if (Math.abs(node.getPosition().getY()) > 0.5) {
				// sufficiently moved in Y axis
				numMovedNodes++;
			}
		}
		assertTrue("Num moved noddes = " + numMovedNodes, numMovedNodes > 0);

		// eyeball network if environment variable is set
		if (Boolean.parseBoolean(System.getenv("eclipse_IDE"))) {
			// make sure save/load operations won't cause errors
			NetIO io = new NetIO();
			File netFile = File.createTempFile("PositionAdjustmentUtilsTest",
					".net");
			io.save(netFile, net);
			ProbabilisticNetwork net2 = (ProbabilisticNetwork) io.load(netFile);
			assertNotNull(net2);

			// make sure number of nodes and arcs are fine
			assertEquals(net.getNodeCount(), net2.getNodeCount());
			assertEquals(net.getEdges().size(), net2.getEdges().size());

			// sanity check of position of nodes
			for (Node node : net.getNodes()) {
				Node node2 = net2.getNode(node.getName());
				assertNotNull(node2);
				assertEquals(node.getPosition().getX(),
						node2.getPosition().getX(), 0.5);
				assertEquals(node.getPosition().getY(),
						node2.getPosition().getY(), 0.5);
			}

			// show loaded network
			MainController controller = new MainController();
			controller.showProbabilisticNetwork(net2);
			for (JInternalFrame inner : controller.getScreen().getDesktop().getAllFrames()) {
				inner.setVisible(true);
				inner.setMaximum(true);
				if (inner instanceof NetworkWindow) {
					NetworkWindow netWindow = (NetworkWindow)inner;
					netWindow.changeToPNEditionPane();
					netWindow.setVisible(true);
					netWindow.getController().saveNetImage();
				}
			}
			
		}

	}

}
