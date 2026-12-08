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
}
