package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The asset algorithm is given nodes of another network than the one it works on: the same name means the same variable (issue #37). */
public class SameNameAssetTest {

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("assets");
	private AssetAwareInferenceAlgorithm algorithm;

	@Before
	public void compile() throws Exception {
		ProbabilisticNode a = node("A");
		ProbabilisticNode b = node("B");
		net.addNode(a);
		net.addNode(b);
		net.addNode(node("C"));
		net.addEdge(new Edge(a, b));
		fill(a.getProbabilityFunction());
		fill(b.getProbabilityFunction());
		fill(((ProbabilisticNode) net.getNode("C")).getProbabilityFunction());
		IncrementalJunctionTreeAlgorithm probabilities = new IncrementalJunctionTreeAlgorithm(net);
		probabilities.run(); // the asset network takes its cliques from the compiled tree
		algorithm = (AssetAwareInferenceAlgorithm) AssetAwareInferenceAlgorithm.getInstance(probabilities);
		algorithm.setToUseQValues(false);
		algorithm.setDefaultInitialAssetTableValue(algorithm.getqToAssetConverter().getScoreFromQValues(100));
		algorithm.setToPropagateForGlobalConsistency(true);
	}

	/** Arcs given as the Markov Engine does, with the probability network's nodes, leave only asset nodes in the asset cliques. */
	@Test
	public void theCliquesOfAssetsHoldOnlyAssetNodes() throws Exception {
		List<INode> parents = Arrays.<INode>asList(net.getNode("A"), net.getNode("B"));
		algorithm.getAssetPropagationDelegator().addEdgesToNet(
				Collections.<INode, List<INode>>singletonMap(net.getNode("C"), parents), false, new ArrayList<Edge>());
		int held = 0;
		for (Clique clique : algorithm.getAssetNetwork().getJunctionTree().getCliques()) {
			for (Node node : clique.getNodesList()) {
				assertSame(node.getName() + " in " + clique, algorithm.getAssetNetwork().getNode(node.getName()), node);
				held++;
			}
		}
		assertTrue("no clique to check", held >= 3);
	}

	/** A clique asked for with the nodes of another network is built of this network's nodes, each variable once. */
	@Test
	public void aCliqueAskedForWithOtherNodesHoldsEachVariableOnce() {
		List<INode> asked = Arrays.<INode>asList(node("A"), node("C"));
		Collection<Clique> cliques = algorithm.new JTConditionalProbabilityExtractor()
				.getCliquesContainingAllNodes(net, asked, Integer.MAX_VALUE);
		assertEquals(1, cliques.size());
		Set<String> names = new HashSet<String>();
		for (Node node : cliques.iterator().next().getNodesList()) {
			assertTrue(node.getName() + " twice", names.add(node.getName()));
			assertSame(net.getNode(node.getName()), node);
		}
		assertTrue(names.toString(), names.containsAll(Arrays.asList("A", "C")));
	}

	/** A variable kept as permanent evidence twice, by two node objects, is kept once. */
	@Test
	public void permanentEvidenceIsKeptOncePerVariable() throws Exception {
		algorithm.setToUpdateAssets(false); // the asset side rewrites the list it gets
		List<Float> notTheFirstState = Arrays.asList(0f, 1f);
		algorithm.setAsPermanentEvidence(Collections.<INode, List<Float>>singletonMap(net.getNode("A"), notTheFirstState), false);
		algorithm.setAsPermanentEvidence(Collections.<INode, List<Float>>singletonMap(node("A"), notTheFirstState), false);
		assertEquals(1, algorithm.getPermanentEvidenceMap().size());
	}

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.initMarginalList();
		return node;
	}

	private static void fill(PotentialTable table) {
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, .5f);
		}
	}
}
