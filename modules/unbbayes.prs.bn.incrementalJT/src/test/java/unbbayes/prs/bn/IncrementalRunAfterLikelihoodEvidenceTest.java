package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.Edge;

/**
 * The steps of the core's <code>RunAfterLikelihoodEvidenceTest</code> with {@link IncrementalJunctionTreeAlgorithm}, which has
 * a <code>run()</code> of its own (#3967). Only likelihood evidence: compiling again after a state was entered is #3923.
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

	private static final int NODES = 5;

	/** Each node has the one before it as its parent, and maybe one more. */
	private static ProbabilisticNetwork network(long seed) throws Exception {
		Random random = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("net" + seed);
		for (int i = 0; i < NODES; i++) {
			ProbabilisticNode node = node(net, "N" + i);
			for (int parent = Math.max(0, i - 2); parent < i; parent++) {
				if (parent == i - 1 || random.nextBoolean()) {
					net.addEdge(new Edge(net.getNode("N" + parent), node));
				}
			}
			float[] numbers = new float[node.getProbabilityFunction().tableSize()];
			for (int cell = 0; cell < numbers.length; cell += 2) {
				numbers[cell] = .1f + .8f * random.nextFloat();
				numbers[cell + 1] = 1 - numbers[cell];
			}
			fill(node, numbers);
		}
		return net;
	}

	private static void enter(ProbabilisticNetwork net, int node, float[] likelihood) {
		((ProbabilisticNode) net.getNode("N" + node)).addLikeliHood(likelihood.clone());
	}

	/**
	 * Evidence and compilations in a random order, compared with a new network that gets the same evidence once.
	 * @param isNew whether each compilation is done by a new algorithm object
	 * @param isKept whether the listener enters the evidence again after each compilation
	 */
	private static void check(boolean isDynamic, boolean isNew, boolean isKept) throws Exception {
		for (long seed = 0; seed < 300; seed++) {
			Random random = new Random(~seed);
			ProbabilisticNetwork net = network(seed);
			Map<Integer, float[]> evidence = new TreeMap<Integer, float[]>();
			JunctionTreeAlgorithm algorithm = null;
			for (int step = 0; step <= 8; step++) {
				String what = "network " + seed + ", step " + step + (isDynamic ? ", dynamic" : "");
				if (step == 0 || random.nextInt(3) == 0) {
					if (algorithm == null || isNew) {
						algorithm = algorithm(net, isDynamic);
						if (isKept) {
							algorithm.addInferencceAlgorithmListener(
									JunctionTreeAlgorithm.BACKUP_EVIDENCES_BEFORE_RUN_RESTORE_AFTER_RUN);
						}
					}
					algorithm.run();
					if (isKept) {
						algorithm.propagate();
					} else {
						evidence.clear();
						assertEquals(what + ": only the network's own nodes", NODES, net.getNodeCount());
					}
				} else {
					int node = random.nextInt(NODES);
					float[] likelihood = { .1f + .9f * random.nextFloat(), .1f + .9f * random.nextFloat() };
					enter(net, node, likelihood);
					evidence.put(node, likelihood);
					algorithm.propagate();
				}
				ProbabilisticNetwork fresh = network(seed);
				JunctionTreeAlgorithm right = new JunctionTreeAlgorithm(fresh);
				right.run();
				for (Map.Entry<Integer, float[]> each : evidence.entrySet()) {
					enter(fresh, each.getKey(), each.getValue());
				}
				right.propagate();
				for (int i = 0; i < NODES; i++) {
					assertEquals(what + ", N" + i, ((TreeVariable) fresh.getNode("N" + i)).getMarginalAt(0),
							((TreeVariable) net.getNode("N" + i)).getMarginalAt(0), 1e-3);
				}
			}
		}
	}

	@Test
	public void theSameAlgorithmRunsAgain() throws Exception {
		assumeCoreHasTheRepair();
		check(false, false, false);
		check(true, false, false);
	}

	@Test
	public void aNewAlgorithmRunsOnTheSameNetwork() throws Exception {
		assumeCoreHasTheRepair();
		check(false, true, false);
		check(true, true, false);
	}

	@Test
	public void theListenerKeepsTheEvidence() throws Exception {
		assumeCoreHasTheRepair();
		check(false, false, true);
		check(true, false, true);
		check(true, true, true);
	}
}
