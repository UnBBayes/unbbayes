package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Golden tests: each structure learning algorithm, run through {@link TextModeLearningToolkit} on
 * {@code examples/Chest_Clinic.txt} (1,000 cases sampled from the Asia network, columns Asia,
 * Tuberculose, Fumante, Cance, TbOrca, XRay, Bronquite, Dispneia), learns the arcs recorded here
 * (issue #375).
 * <p>
 * The expected arcs are what the algorithms learn today, not the true network. The true Asia
 * network has Asia-&gt;Tuberculose, Fumante-&gt;Cance, Fumante-&gt;Bronquite,
 * Tuberculose-&gt;TbOrca, Cance-&gt;TbOrca, TbOrca-&gt;XRay, TbOrca-&gt;Dispneia and
 * Bronquite-&gt;Dispneia; comments say where a result differs. If a fix changes what an
 * algorithm learns, check the new arcs against that network and update the expected set.
 */
public class LearningAlgorithmsGoldenTest {

	private static final String DATA = "examples/Chest_Clinic.txt";

	/** Column of Dispneia, the class variable of the TAN and BAN tests. */
	private static final int CLASS_INDEX = 7;

	private static final String CLASS_NAME = "Dispneia";

	/**
	 * Learns a network from {@link #DATA}.
	 * 
	 * @param classIndex : column of the class variable, or -1 for no class (non-augmented
	 *                   learning).
	 * @param pamp       : paradigm, algorithm, metric and parameter, as
	 *                   {@link AlgorithmController} reads them.
	 */
	static ProbabilisticNetwork learn(int classIndex, String... pamp) throws IOException {
		TextModeConstructionController controller = new TextModeConstructionController(new File(DATA), null);
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, controller.getVariablesList());
		kit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());
		kit.setParadigmAlgorithmMetricParam(pamp);
		kit.setClassVariableIndex(classIndex);
		kit.buildNet(true);
		kit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber());
		ProbabilisticNetwork net = kit.getLearnedNet();
		assertEquals(8, net.getNodeCount());
		return net;
	}

	/** @return the arcs of the network as "From-&gt;To", sorted. */
	static Set<String> arcs(ProbabilisticNetwork net) {
		Set<String> ret = new TreeSet<String>();
		for (Edge edge : net.getEdges()) {
			ret.add(edge.getOriginNode().getName() + "->" + edge.getDestinationNode().getName());
		}
		return ret;
	}

	private static void assertArcs(ProbabilisticNetwork net, String... expected) {
		assertEquals(new TreeSet<String>(Arrays.asList(expected)), arcs(net));
	}

	/** The arcs K2 learns with the column order of the data, with any of its metrics. */
	private static final String[] K2_ARCS = { "Bronquite->Dispneia", "Cance->Dispneia", "Cance->TbOrca",
			"Fumante->Bronquite", "Fumante->Cance", "TbOrca->XRay", "Tuberculose->TbOrca" };

	@Test
	public void k2WithMdl() throws Exception {
		// differs from the true network: misses Asia->Tuberculose and TbOrca->Dispneia,
		// has Cance->Dispneia instead
		assertArcs(learn(-1, "Scoring", "K2", "MDL", ""), K2_ARCS);
	}

	@Test
	public void k2WithGh() throws Exception {
		assertArcs(learn(-1, "Scoring", "K2", "GH", ""), K2_ARCS);
	}

	@Test
	public void k2WithGhs() throws Exception {
		assertArcs(learn(-1, "Scoring", "K2", "GHS", ""), K2_ARCS);
	}

	@Test
	public void bWithMdl() throws Exception {
		// MDL scores an arc and its reverse the same. Those ties used to be broken by one-ulp noise,
		// which differs between macOS and Linux (issue #779); BToolkit now breaks them by column
		// order, and B finds the same arcs as K2: the true network without Asia->Tuberculose
		assertArcs(learn(-1, "Scoring", "B", "MDL", ""), K2_ARCS);
	}

	@Test
	public void bWithGh() throws Exception {
		// Fumante gains exactly the same from Tuberculose as from TbOrca; the column-order
		// tie-break (issue #779) picks Tuberculose->Fumante, where the old last-cell rule picked
		// TbOrca->Fumante. B ignores the column order otherwise, so several arcs point the other way
		assertArcs(learn(-1, "Scoring", "B", "GH", ""), "Bronquite->Fumante", "Cance->Bronquite", "Cance->Fumante",
				"Cance->TbOrca", "Dispneia->Bronquite", "TbOrca->Dispneia", "TbOrca->XRay", "Tuberculose->Fumante",
				"Tuberculose->TbOrca");
	}

	@Test
	public void cblA() throws Exception {
		// the true network without Asia->Tuberculose
		assertArcs(learn(-1, "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLA, "", "0.01"),
				"Bronquite->Dispneia", "Cance->TbOrca", "Fumante->Bronquite", "Fumante->Cance", "TbOrca->Dispneia",
				"TbOrca->XRay", "Tuberculose->TbOrca");
	}

	@Test
	public void cblB() throws Exception {
		// the true skeleton without Asia-Tuberculose; Cance->Fumante points the other way. Fumante-Bronquite is
		// undirected in CBL-B's result; since #391 the network keeps it as Fumante->Bronquite (an acyclic
		// orientation of the undirected edges) instead of Bronquite->Fumante (the first one visited)
		assertArcs(learn(-1, "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLB, "", "0.01"),
				"Bronquite->Dispneia", "Cance->Fumante", "Cance->TbOrca", "Fumante->Bronquite", "TbOrca->Dispneia",
				"TbOrca->XRay", "Tuberculose->TbOrca");
	}

	/** Arcs from the class variable to every other variable, as TAN and BAN add them. */
	private static final List<String> CLASS_ARCS = Arrays.asList("Dispneia->Asia", "Dispneia->Bronquite",
			"Dispneia->Cance", "Dispneia->Fumante", "Dispneia->TbOrca", "Dispneia->Tuberculose", "Dispneia->XRay");

	@Test
	public void banWithK2() throws Exception {
		// K2's arcs among the attributes (K2_ARCS without the two into Dispneia) plus the class arcs
		Set<String> expected = new TreeSet<String>(CLASS_ARCS);
		expected.addAll(Arrays.asList("Cance->TbOrca", "Fumante->Bronquite", "Fumante->Cance", "TbOrca->XRay",
				"Tuberculose->TbOrca"));
		assertEquals(expected, arcs(learn(CLASS_INDEX, "Scoring", "K2", "MDL", "")));
	}

	@Test
	public void banWithCblB() throws Exception {
		Set<String> expected = new TreeSet<String>(CLASS_ARCS);
		// Fumante->Bronquite: CBL-B leaves that edge undirected, and #391 orients undirected edges acyclically
		expected.addAll(Arrays.asList("Cance->Fumante", "Cance->TbOrca", "Fumante->Bronquite", "TbOrca->XRay",
				"Tuberculose->TbOrca"));
		assertEquals(expected, arcs(learn(CLASS_INDEX, "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLB, "", "0.01")));
	}

	/**
	 * TAN: every attribute has the class as a parent plus at most one attribute parent. Only the
	 * shape is checked, not the tree: open PRs on TAN (#360, #366) change how the tree is chosen.
	 */
	@Test
	public void tan() throws Exception {
		ProbabilisticNetwork net = learn(CLASS_INDEX, AlgorithmController.PARADIGMS.TreeAugmented.name(), "", "", "");
		Set<String> arcs = arcs(net);
		assertTrue(arcs.toString(), arcs.containsAll(CLASS_ARCS));
		Node classNode = net.getNode(CLASS_NAME);
		assertTrue(classNode.getParents().isEmpty());
		int attributeArcs = 0;
		for (Node node : net.getNodes()) {
			if (node == classNode) {
				continue;
			}
			assertTrue(node + " has " + node.getParents(), node.getParents().contains(classNode));
			assertTrue(node + " has " + node.getParents(), node.getParents().size() <= 2);
			attributeArcs += node.getParents().size() - 1;
		}
		// a tree over the 7 attributes has 6 arcs; today's TAN learns a forest (5 arcs here)
		assertTrue(arcs.toString(), attributeArcs >= 1 && attributeArcs <= 6);
	}
}
