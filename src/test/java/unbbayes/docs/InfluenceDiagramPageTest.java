package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.JunctionTreeID;

/**
 * Executable example for the documentation page {@code docs/user-guide/influence-diagrams.md}
 * ("Influence diagrams") and its Portuguese version {@code docs/pt/diagramas-de-influencia.md}, issue #151.
 * <p>
 * The pages open {@code examples/bn/net/car_buyer.net}, compile it, and walk through its decisions: the
 * expected utilities of the first test (D1), then of the second test (D2) after choosing D1 = transmission
 * and observing R1 = no defect, then of the purchase (D3) after choosing D2 = differential and observing
 * R2. This test applies the same steps, propagating after each one as the editor does, and checks every
 * number the pages quote. The numbers were also checked against an independent brute-force evaluation
 * of the decision tree (PR for #151).
 * <p>
 * <b>If this test fails, the numbers on those two pages are out of date.</b> Update the tables and the
 * text-mode output on both pages in the same PR.
 */
public class InfluenceDiagramPageTest {

	/** The example the page opens, relative to the project folder. */
	private static final String CAR_BUYER = "examples/bn/net/car_buyer.net";

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	@Before
	public void compileCarBuyer() throws Exception {
		File file = new File(System.getProperty("basedir", "."), CAR_BUYER);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(net);
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	/** "Open and compile": the network is an influence diagram, with three decisions. */
	@Test
	public void isInfluenceDiagram() {
		assertTrue(net.isID());
		assertTrue(net.getJunctionTree() instanceof JunctionTreeID);
		for (String decision : new String[] {"D1", "D2", "D3"}) {
			assertTrue(decision + " is a decision node", net.getNode(decision) instanceof DecisionNode);
		}
	}

	/** "Read the expected utilities": the first table, and the text-mode output. */
	@Test
	public void firstDecision() {
		assertValues("D1", 28.0, 32.6, 32.87, 42.8);	// D1=28.0,32.6,32.866722,42.800003
		// Chance nodes before any decision is entered (the page explains the 25%).
		assertValues("C5", 0.25, 0.5667, 0.1667, 0.0167);
		assertValues("C7", 0.80, 0.20);
	}

	/** "Follow the decisions": each step of the walk-through table. */
	@Test
	public void walkThrough() {
		// 1. Choose D1 = transmission.
		enterAndPropagate("D1", "transmission");
		assertValues("C5", 0.0, 0.80, 0.20, 0.0);

		// 2. Observe R1 = no defect: the second decision.
		enterAndPropagate("C5", "no defect");
		assertValues("D2", 34.0, 44.0);
		assertValues("C7", 0.90, 0.10);

		// 3. Choose D2 = differential, observe R2 = no result: the purchase.
		enterAndPropagate("D2", "differential");
		enterAndPropagate("C6", "no result");
		assertValues("D3", -14.0, 46.0, 6.0);
		assertValues("C7", 1.0, 0.0);
	}

	/** "Follow the decisions": the other outcomes the page quotes. */
	@Test
	public void otherOutcomes() {
		enterAndPropagate("D1", "transmission");
		enterAndPropagate("C5", "one defect");
		assertValues("D2", 38.0, 18.0);

		algorithm.reset();
		enterAndPropagate("D1", "transmission");
		enterAndPropagate("C5", "no defect");
		enterAndPropagate("D2", "differential");
		enterAndPropagate("C6", "no defect");
		assertValues("D3", -14.0, -114.0, 26.0);
	}

	private void enterAndPropagate(String nodeName, String state) {
		TreeVariable node = node(nodeName);
		node.addFinding(stateIndex(node, state));
		algorithm.propagate();
	}

	/**
	 * Asserts the values the editor shows for a node, to the precision the page quotes: expected utilities
	 * for a decision node, probabilities for a chance node (the page shows them in percent).
	 */
	private void assertValues(String nodeName, double... page) {
		TreeVariable node = node(nodeName);
		assertEquals("states of " + nodeName, page.length, node.getStatesSize());
		for (int i = 0; i < page.length; i++) {
			assertEquals(nodeName + " = " + node.getStateAt(i)
					+ " on docs/user-guide/influence-diagrams.md and docs/pt/diagramas-de-influencia.md",
					page[i], node.getMarginalAt(i), 0.005);
		}
	}

	private TreeVariable node(String name) {
		TreeVariable node = (TreeVariable) net.getNode(name);
		assertNotNull("Node " + name + " in " + CAR_BUYER, node);
		return node;
	}

	private static int stateIndex(TreeVariable node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName() + " in " + CAR_BUYER);
	}
}
