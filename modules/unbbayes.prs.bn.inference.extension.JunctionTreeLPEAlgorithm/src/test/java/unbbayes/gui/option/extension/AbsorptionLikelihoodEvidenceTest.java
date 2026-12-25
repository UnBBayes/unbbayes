package unbbayes.gui.option.extension;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * The algorithm of this panel is built on the incremental junction tree without virtual nodes. Its listeners don't reset
 * the tree, so soft evidence isn't lost, as it was in that plug-in's own panel (#3851).
 */
public class AbsorptionLikelihoodEvidenceTest {

	@Test
	public void softEvidenceChangesTheProbabilities() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode smoking = add(net, "Smoking");
		ProbabilisticNode bronchitis = add(net, "Bronchitis");
		net.addEdge(new Edge(smoking, bronchitis));
		fill(smoking, 0.5f, 0.5f);
		fill(bronchitis, 0.6f, 0.4f, 0.3f, 0.7f);
		IInferenceAlgorithm algorithm = new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();

		smoking.addLikeliHood(new float[] { 0.9f, 0.1f }, null);
		algorithm.propagate();
		assertEquals("the new probability", 0.9, smoking.getMarginalAt(0), 1e-4);
		assertEquals("0.9 * 0.6 + 0.1 * 0.3", 0.57, bronchitis.getMarginalAt(0), 1e-4);

		smoking.addLikeliHood(new float[] { 0.2f, 0.8f }, null);
		algorithm.propagate();
		assertEquals("the next one counts instead", 0.2, smoking.getMarginalAt(0), 1e-4);
		assertEquals("0.2 * 0.6 + 0.8 * 0.3", 0.36, bronchitis.getMarginalAt(0), 1e-4);
	}

	private static ProbabilisticNode add(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, float... table) {
		for (int cell = 0; cell < table.length; cell++) {
			node.getProbabilityFunction().setValue(cell, table[cell]);
		}
	}
}
