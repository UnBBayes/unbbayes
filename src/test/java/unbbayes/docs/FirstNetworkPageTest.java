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
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Executable example for the documentation page
 * {@code docs/get-started/first-network.md} ("Your first Bayesian network") and its Portuguese
 * version {@code docs/pt/primeira-rede.md} ("Sua primeira rede bayesiana"), issue #152.
 * <p>
 * The pages quote the probabilities of the Asia network before and after evidence, in percent with two
 * decimals. This test loads the same file, {@code examples/bn/net/asia.net}, compiles it with the junction
 * tree, applies the same evidence steps as the pages (X = yes, then D = yes, then A = yes, propagating after
 * each one, as in the editor), and checks every number in the tables to 4 decimals.
 * <p>
 * <b>If this test fails, the numbers on those two pages are out of date.</b> Update the tables in sections
 * 3 and 4 of both pages, and the command-line output in "Check it from the command line", in the same PR.
 */
public class FirstNetworkPageTest {

	/** The example the page opens, relative to the project folder. */
	private static final String ASIA = "examples/bn/net/asia.net";

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	@Before
	public void compileAsia() throws Exception {
		File file = new File(System.getProperty("basedir", "."), ASIA);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(net);
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	/** Section 3, "Compile": the prior probabilities of yes. */
	@Test
	public void priors() {
		assertYes("A", 1.00);
		assertYes("S", 50.00);
		assertYes("T", 1.04);
		assertYes("L", 5.50);
		assertYes("B", 45.00);
		assertYes("E", 6.48);
		assertYes("X", 11.03);
		assertYes("D", 43.60);
	}

	/**
	 * Section 4, "Enter evidence and read the posteriors": the first table (X = yes) and the three columns of
	 * the second table (X = yes; X = yes, D = yes; X = yes, D = yes, A = yes).
	 */
	@Test
	public void posteriors() {
		// 1. Under X, double-click yes; Propagate evidence.
		addYesAndPropagate("X");
		assertYes("T", 9.24);
		assertYes("L", 48.87);
		assertYes("B", 50.63);
		assertYes("E", 57.60);
		assertYes("S", 68.78);
		assertYes("D", 64.08);
		assertYes("A", 1.32);

		// 2. The patient also has dyspnoea.
		addYesAndPropagate("D");
		assertYes("T", 11.39);
		assertYes("L", 62.13);
		assertYes("B", 68.19);
		assertYes("E", 72.87);
		assertYes("S", 78.56);

		// 3. The patient recently visited Asia.
		addYesAndPropagate("A");
		assertYes("T", 39.17);
		assertYes("L", 44.43);
		assertYes("B", 62.88);
		assertYes("E", 81.38);
		assertYes("S", 70.20);
	}

	/** "Check it from the command line": the yes column of the text-mode output, to 4 decimals. */
	@Test
	public void commandLineOutput() {
		addYesAndPropagate("X");
		assertYes("T", 9.24);	// T=0.092410885,0.9075891
		assertYes("L", 48.87);	// L=0.48871133,0.51128864
		assertYes("B", 50.63);	// B=0.50632614,0.4936738
	}

	private void addYesAndPropagate(String nodeName) {
		ProbabilisticNode node = node(nodeName);
		node.addFinding(stateIndex(node, "yes"));
		algorithm.propagate();
	}

	/**
	 * Asserts P(node = yes), rounded to 4 decimals, equals the percentage quoted on the page
	 * (two decimals, so the same 4 decimals of a probability).
	 */
	private void assertYes(String nodeName, double pagePercent) {
		ProbabilisticNode node = node(nodeName);
		double p = node.getMarginalAt(stateIndex(node, "yes"));
		assertEquals("P(" + nodeName + " = yes) on docs/get-started/first-network.md and docs/pt/primeira-rede.md"
				+ " (computed: " + p + ")",
				Math.round(pagePercent * 100), Math.round(p * 10000));
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " in " + ASIA, node);
		return node;
	}

	private static int stateIndex(ProbabilisticNode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName() + " in " + ASIA);
	}
}
