package unbbayes.prs.bn;

import java.io.File;

import junit.framework.TestCase;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionNode;

/**
 * Issue #193: in an influence diagram, P(evidence) was 0 after any finding and
 * the chance marginals were not normalised.
 */
public class InfluenceDiagramEvidenceTest extends TestCase {

	private ProbabilisticNetwork load() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/car_buyer.net"));
	}

	public void testEvidenceProbabilityAndNormalisedMarginals() throws Exception {
		ProbabilisticNetwork net = load();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();

		ProbabilisticNode c7 = (ProbabilisticNode) net.getNode("C7");
		float prior = c7.getMarginalAt(0);
		assertEquals(1f, c7.getMarginalAt(0) + c7.getMarginalAt(1), 1e-4);

		c7.addFinding(0); // peach
		algorithm.propagate();

		assertEquals("P(C7=peach)", prior, net.PET(), 1e-4);
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				ProbabilisticNode chance = (ProbabilisticNode) node;
				float sum = 0;
				for (int i = 0; i < chance.getStatesSize(); i++) {
					sum += chance.getMarginalAt(i);
				}
				assertEquals("marginals of " + node.getName(), 1f, sum, 1e-4);
			}
		}
	}

	/**
	 * C5 depends on a decision, so the evidence is impossible under some decisions.
	 * P(evidence) must still match the engine's own prior marginal, which weights the
	 * undecided decisions uniformly.
	 */
	public void testDecisionDependentEvidenceMatchesPriorMarginal() throws Exception {
		ProbabilisticNetwork net = load();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		ProbabilisticNode c5 = (ProbabilisticNode) net.getNode("C5");
		int states = c5.getStatesSize();
		float[] prior = new float[states];
		for (int i = 0; i < states; i++) {
			prior[i] = c5.getMarginalAt(i);
		}
		for (int i = 0; i < states; i++) {
			if (prior[i] <= 0) {
				continue;
			}
			net = load();
			algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			((ProbabilisticNode) net.getNode("C5")).addFinding(i);
			algorithm.propagate();
			assertEquals("P(C5=" + c5.getStateAt(i) + ")", prior[i], net.PET(), 1e-4);
		}
	}
}
