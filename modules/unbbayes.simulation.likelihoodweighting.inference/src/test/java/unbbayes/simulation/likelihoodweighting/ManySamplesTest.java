package unbbayes.simulation.likelihoodweighting;

import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;

/**
 * More samples give a better answer, also with millions of them (#4317). The weights were added up in a <code>float</code>.
 */
public class ManySamplesTest {

	private static final int SAMPLES = 5000000;

	private static ProbabilisticNode node(ProbabilisticNetwork network, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	/** P(A = yes | B = no) = 0.3 &middot; 0.1 / (0.3 &middot; 0.1 + 0.7 &middot; 0.8). The tolerance is more than four standard errors. */
	@Test
	public void likelihoodWeighting() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("two");
		ProbabilisticNode a = node(network, "A"), b = node(network, "B");
		network.addEdge(new Edge(a, b));
		a.getProbabilityFunction().setValues(new float[] { .3f, .7f });
		b.getProbabilityFunction().setValues(new float[] { .9f, .1f, .2f, .8f });
		LikelihoodWeightingInference algorithm = new LikelihoodWeightingInference(network, 1000);
		((LikelihoodWeightingSampling) algorithm.getLikelihoodWeightingSampler()).setRandom(new Random(4317));
		algorithm.run();
		b.addFinding(1);
		algorithm.setNTrials(SAMPLES);
		algorithm.setTimeMillis(600000); // all samples, also on a slow machine
		algorithm.propagate();

		assertEquals(0.03 / 0.59, a.getMarginalAt(0), 0.0008);
		assertEquals(0.56 / 0.59, a.getMarginalAt(1), 0.0008);
	}
}
