package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.Edge;

/**
 * The steps of the core's {@link RunAfterLikelihoodEvidenceTest} with {@link IncrementalJunctionTreeAlgorithm}, which has a
 * <code>run()</code> of its own (#3967). Only likelihood evidence: compiling again after a state was entered is #3923.
 * <p>
 * The random networks need a core with the repair of #3967: the plug-in is built on core 4.49.0, whose own junction tree gives wrong
 * answers there. They run in the nightly job <code>modules-own-core</code>.
 */
public class IncrementalRunAfterLikelihoodEvidenceTest {

	/** @param isDynamic whether small networks are compiled incrementally too, and not only those of more than 100 nodes */
	private static JunctionTreeAlgorithm algorithm(ProbabilisticNetwork net, boolean isDynamic) {
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm(net);
		algorithm.setToCreateVirtualNode(true);
		if (isDynamic) {
			algorithm.setDynamicJunctionTreeNetSizeThreshold(0);
		}
		return algorithm;
	}

	private static void assumeCoreHasTheRepair() {
		boolean isRepaired = false;
		for (java.lang.reflect.Method method : ProbabilisticNetwork.class.getDeclaredMethods()) {
			isRepaired |= method.getName().equals("isToKeepVirtualNodes");
		}
		Assume.assumeTrue("the core has the repair of #3967", isRepaired);
	}

	/** By hand, and with any core: A is yes with 0.6, and B is yes with 0.6 if A is, else with 0.8. */
	@Test
	public void theEvidenceIsGoneAfterRunningAgain() throws Exception {
		for (boolean isDynamic : new boolean[] { false, true }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("net");
			ProbabilisticNode a = node(net, "A");
			ProbabilisticNode b = node(net, "B");
			net.addEdge(new Edge(a, b));
			fill(a, .6f, .4f);
			fill(b, .6f, .4f, .8f, .2f);
			JunctionTreeAlgorithm algorithm = algorithm(net, isDynamic);
			algorithm.run();
			a.addLikeliHood(new float[] { .2f, .4f });
			algorithm.propagate();
			assertEquals("0.12 / (0.12 + 0.16)", .4286, a.getMarginalAt(0), 1e-4);

			algorithm.run();
			assertEquals("only the network's own nodes", 2, net.getNodeCount());
			assertEquals("A without evidence", .6, a.getMarginalAt(0), 1e-4);
			assertEquals("B without evidence", .68, b.getMarginalAt(0), 1e-4);

			b.addLikeliHood(new float[] { .2f, .3f });
			algorithm.propagate();
			assertEquals("B: 0.136 / (0.136 + 0.096)", .5862, b.getMarginalAt(0), 1e-4);
			assertEquals("A: 0.6 * (0.12 + 0.12) / 0.232", .6207, a.getMarginalAt(0), 1e-4);
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, float... numbers) {
		for (int i = 0; i < numbers.length; i++) {
			node.getProbabilityFunction().setValue(i, numbers[i]);
		}
	}

	@Test
	public void theSameAlgorithmRunsAgain() throws Exception {
		assumeCoreHasTheRepair();
		for (boolean isDynamic : new boolean[] { false, true }) {
			RunAfterLikelihoodEvidenceTest.check(net -> algorithm(net, isDynamic), false, algorithm -> {
				algorithm.run();
				return algorithm;
			});
		}
	}

	@Test
	public void aNewAlgorithmRunsOnTheSameNetwork() throws Exception {
		assumeCoreHasTheRepair();
		for (boolean isDynamic : new boolean[] { false, true }) {
			RunAfterLikelihoodEvidenceTest.check(net -> algorithm(net, isDynamic), false, algorithm -> {
				JunctionTreeAlgorithm another = algorithm(algorithm.getNet(), isDynamic);
				another.run();
				return another;
			});
		}
	}

	@Test
	public void theListenerKeepsTheEvidence() throws Exception {
		assumeCoreHasTheRepair();
		for (boolean isDynamic : new boolean[] { false, true }) {
			RunAfterLikelihoodEvidenceTest.check(net -> algorithm(net, isDynamic), true, algorithm -> {
				RunAfterLikelihoodEvidenceTest.withListener(algorithm).run();
				return algorithm;
			});
		}
	}
}
