package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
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
		net.addEdge(new Edge(a, b));
		fill(a.getProbabilityFunction());
		fill(b.getProbabilityFunction());
		IncrementalJunctionTreeAlgorithm probabilities = new IncrementalJunctionTreeAlgorithm(net);
		probabilities.run(); // the asset network takes its cliques from the compiled tree
		algorithm = (AssetAwareInferenceAlgorithm) AssetAwareInferenceAlgorithm.getInstance(probabilities);
		algorithm.setToUseQValues(false);
		algorithm.setDefaultInitialAssetTableValue(algorithm.getqToAssetConverter().getScoreFromQValues(100));
		algorithm.setToPropagateForGlobalConsistency(true);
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
