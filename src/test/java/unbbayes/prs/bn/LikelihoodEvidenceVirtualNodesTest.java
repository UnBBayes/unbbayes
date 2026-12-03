package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;

/**
 * Likelihood (virtual) evidence must not leave temporary virtual nodes in the network
 * once the evidence is retracted (issue #142).
 * <br/><br/>
 * {@link JunctionTreeAlgorithm#DEFAULT_INFERENCE_ALGORITHM_LISTENER} enters likelihood
 * evidence as a virtual child node with a hard finding. The virtual node is kept while the
 * evidence is in force, so that later propagations still see it, but
 * {@link JunctionTreeAlgorithm#reset()} (retract all evidence) must remove it.
 * The GUI's "remove evidence" of one node is checked in
 * {@code unbbayes.gui.LikelihoodEvidenceRetractGuiTest}.
 */
public class LikelihoodEvidenceVirtualNodesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;
	private List<String> originalNames;
	private int originalCliques;
	private Map<String, float[]> priors;

	@Before
	public void setUp() throws Exception {
		File asia = new File(getClass().getResource("/testCases/asia.net").toURI());
		net = (ProbabilisticNetwork) new NetIO().load(asia);
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		originalNames = names(net);
		originalCliques = net.getJunctionTree().getCliques().size();
		priors = marginals(net, originalNames);
	}

	private static List<String> names(ProbabilisticNetwork net) {
		List<String> names = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			names.add(node.getName());
		}
		return names;
	}

	private static Map<String, float[]> marginals(ProbabilisticNetwork net, List<String> names) {
		Map<String, float[]> marginals = new LinkedHashMap<String, float[]>();
		for (String name : names) {
			TreeVariable node = (TreeVariable) net.getNode(name);
			float[] values = new float[node.getStatesSize()];
			for (int i = 0; i < values.length; i++) {
				values[i] = node.getMarginalAt(i);
			}
			marginals.put(name, values);
		}
		return marginals;
	}

	private static void assertSameMarginals(String message, Map<String, float[]> expected,
			Map<String, float[]> actual) {
		assertEquals(message, expected.keySet(), actual.keySet());
		for (String name : expected.keySet()) {
			float[] e = expected.get(name);
			float[] a = actual.get(name);
			assertEquals(message + " (" + name + ")", e.length, a.length);
			for (int i = 0; i < e.length; i++) {
				assertEquals(message + " (" + name + "[" + i + "])", e[i], a[i], 1e-5f);
			}
		}
	}

	/** Enters likelihood evidence on X (positive X-ray, 0.8 vs 0.2) and propagates. */
	private Map<String, float[]> likelihoodQuery() {
		((TreeVariable) net.getNode("X")).addLikeliHood(new float[] { 0.8f, 0.2f });
		algorithm.propagate();
		return marginals(net, originalNames);
	}

	private void assertOnlyOriginalNodes(String message) {
		assertEquals(message, originalNames, names(net));
		assertEquals(message + ": cliques", originalCliques, net.getJunctionTree().getCliques().size());
		assertTrue(message + ": virtual nodes still registered",
				algorithm.getVirtualNodesToCliquesAndSeparatorsMap().isEmpty());
	}

	/** The likelihood is applied: P(T=yes) and P(L=yes) rise above the prior. */
	@Test
	public void likelihoodEvidenceIsApplied() {
		Map<String, float[]> posteriors = likelihoodQuery();
		assertTrue(posteriors.get("L")[0] > priors.get("L")[0]);
		assertTrue(posteriors.get("E")[0] > priors.get("E")[0]);
	}

	/** Repeated likelihood queries followed by a reset keep the node count constant. */
	@Test
	public void repeatedLikelihoodQueriesKeepNodeCountConstant() {
		Map<String, float[]> first = likelihoodQuery();
		algorithm.reset();
		for (int i = 0; i < 5; i++) {
			assertOnlyOriginalNodes("after query " + (i + 1));
			assertSameMarginals("query " + (i + 2), first, likelihoodQuery());
			algorithm.reset();
		}
		assertOnlyOriginalNodes("after the last query");
	}

	/** Reset (retract all evidence) leaves the original nodes only and restores the priors. */
	@Test
	public void resetLeavesOriginalNodesOnlyAndRestoresPriors() throws Exception {
		likelihoodQuery();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		algorithm.reset();
		assertOnlyOriginalNodes("after reset");
		assertSameMarginals("priors after reset", priors, marginals(net, originalNames));
		// and a hard-evidence query afterwards gives the same result as on a fresh network
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		Map<String, float[]> afterLikelihood = marginals(net, originalNames);
		setUp();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		assertSameMarginals("hard evidence after a likelihood query", marginals(net, originalNames),
				afterLikelihood);
	}

	/**
	 * The likelihood stays in force over later propagations until it is retracted
	 * (another finding entered after it must not drop it).
	 */
	@Test
	public void likelihoodStaysInForceUntilRetracted() throws Exception {
		likelihoodQuery();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		Map<String, float[]> both = marginals(net, originalNames);
		algorithm.reset();

		setUp();
		((TreeVariable) net.getNode("A")).addFinding(0);
		((TreeVariable) net.getNode("X")).addLikeliHood(new float[] { 0.8f, 0.2f });
		algorithm.propagate();
		assertSameMarginals("likelihood and finding entered together", marginals(net, originalNames), both);
	}

	/**
	 * {@link JunctionTreeAlgorithm#removeVirtualNodes(unbbayes.prs.INode)} retracts the likelihood
	 * evidence of one node and keeps the other findings.
	 */
	@Test
	public void removeVirtualNodesRetractsTheLikelihoodOfOneNode() throws Exception {
		likelihoodQuery();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();

		TreeVariable x = (TreeVariable) net.getNode("X");
		x.resetLikelihood();
		x.resetEvidence();
		assertEquals(1, algorithm.removeVirtualNodes(x));
		assertEquals(0, algorithm.removeVirtualNodes(x));
		algorithm.propagate();
		assertOnlyOriginalNodes("after retracting X");
		Map<String, float[]> onlyA = marginals(net, originalNames);

		setUp();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		assertSameMarginals("posteriors after retracting X", marginals(net, originalNames), onlyA);
	}

	/**
	 * The listener that clears virtual nodes after each propagation and an explicit
	 * {@link JunctionTreeAlgorithm#clearVirtualNodes()} before a reset (the workaround of the MCP
	 * prototype, #141) still work and give the same result.
	 */
	@Test
	public void explicitClearVirtualNodesStillWorks() throws Exception {
		Map<String, float[]> withoutCleanup = likelihoodQuery();
		algorithm.reset();
		likelihoodQuery();
		algorithm.clearVirtualNodes();
		algorithm.reset();
		assertOnlyOriginalNodes("after clearVirtualNodes and reset");
		assertSameMarginals("priors", priors, marginals(net, originalNames));
		assertSameMarginals("likelihood query after the cleanup", withoutCleanup, likelihoodQuery());
	}

	/** Saving after a likelihood query writes no extra node. */
	@Test
	public void savingAfterLikelihoodQueryWritesNoExtraNodes() throws Exception {
		likelihoodQuery();
		algorithm.reset();
		File saved = folder.newFile("asia-after-likelihood.net");
		new NetIO().save(saved, net);
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) new NetIO().load(saved);
		assertEquals(originalNames, names(reloaded));
		for (Node node : reloaded.getNodes()) {
			assertFalse(node.getName(), node.getName().startsWith(algorithm.getVirtualNodePrefix()));
		}
	}
}
