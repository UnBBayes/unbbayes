package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * A program that enters likelihood evidence, calls {@link JunctionTreeAlgorithm#run()} again and enters more (#3967). The nodes
 * that the first evidence added stayed in the network, and later answers were wrong, without a message.
 * <p>
 * Every answer is compared with a new network that gets the same evidence once.
 */
public class RunAfterLikelihoodEvidenceTest {

	private static final int NODES = 5;

	/** Enough for each test below to fail without the repair. */
	private static final int NETWORKS = 300;

	/** How the program compiles again; it returns the algorithm to go on with. */
	private interface Again {
		JunctionTreeAlgorithm run(JunctionTreeAlgorithm algorithm);
	}

	/** Each node has the one before it as its parent, and maybe one more. */
	private static ProbabilisticNetwork network(long seed) throws Exception {
		Random random = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("net" + seed);
		for (int i = 0; i < NODES; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + i);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			if (i > 0) {
				net.addEdge(new Edge(net.getNode("N" + (i - 1)), node));
			}
			if (i > 1 && random.nextBoolean()) {
				net.addEdge(new Edge(net.getNode("N" + (i - 2)), node));
			}
			fill(node, random);
		}
		return net;
	}

	private static void fill(ProbabilisticNode node, Random random) {
		PotentialTable table = node.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell += 2) {
			float yes = .1f + .8f * random.nextFloat();
			table.setValue(cell, yes);
			table.setValue(cell + 1, 1 - yes);
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, int index) {
		return (ProbabilisticNode) net.getNode("N" + index);
	}

	/** Two numbers for the node, or four for the node given its first parent. */
	private static void enter(ProbabilisticNetwork net, int index, float[] values) {
		ProbabilisticNode node = node(net, index);
		if (values.length == 2) {
			node.addLikeliHood(values.clone());
		} else {
			node.addLikeliHood(values.clone(), Collections.<INode>singletonList(node.getParentNodes().get(0)));
		}
	}

	private static float[] numbers(Random random, int count) {
		float[] numbers = new float[count];
		for (int i = 0; i < count; i++) {
			numbers[i] = .1f + .9f * random.nextFloat();
		}
		return numbers;
	}

	private static List<String> names(ProbabilisticNetwork net) {
		List<String> names = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			names.add(node.getName());
		}
		return names;
	}

	private static void assertSameAsNew(String what, long seed, Map<Integer, float[]> evidence, ProbabilisticNetwork net)
			throws Exception {
		ProbabilisticNetwork fresh = network(seed);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(fresh);
		algorithm.run();
		for (Map.Entry<Integer, float[]> each : evidence.entrySet()) {
			enter(fresh, each.getKey(), each.getValue());
		}
		if (!evidence.isEmpty()) {
			algorithm.propagate();
		}
		for (int i = 0; i < NODES; i++) {
			assertEquals(what + ", N" + i, node(fresh, i).getMarginalAt(0), node(net, i).getMarginalAt(0), 1e-3);
		}
	}

	/**
	 * Evidence and compilations in a random order.
	 * @param isKept whether the evidence is still there after compiling again
	 */
	private static void check(boolean isKept, Again again) throws Exception {
		for (long seed = 0; seed < NETWORKS; seed++) {
			Random random = new Random(~seed);
			ProbabilisticNetwork net = network(seed);
			List<String> own = names(net);
			Map<Integer, float[]> evidence = new TreeMap<Integer, float[]>();
			JunctionTreeAlgorithm algorithm = again.run(new JunctionTreeAlgorithm(net));
			for (int step = 1; step <= 8; step++) {
				String what = "network " + seed + ", step " + step;
				if (random.nextInt(3) == 0) {
					algorithm = again.run(algorithm);
					if (isKept) {
						algorithm.propagate();
					} else {
						evidence.clear();
						assertEquals(what + ": only the network's own nodes are compiled", own, names(net));
						assertTrue(what, algorithm.getVirtualNodesToCliquesAndSeparatorsMap().isEmpty());
					}
				} else {
					int index = random.nextInt(NODES);
					float[] values = numbers(random, index > 0 && random.nextInt(4) == 0 ? 4 : 2);
					enter(net, index, values);
					evidence.put(index, values);
					algorithm.propagate();
				}
				assertSameAsNew(what, seed, evidence, net);
			}
		}
	}

	@Test
	public void theSameAlgorithmRunsAgain() throws Exception {
		check(false, algorithm -> {
			algorithm.run();
			return algorithm;
		});
	}

	/** The new object did not add the nodes, but the network knows them. */
	@Test
	public void aNewAlgorithmRunsOnTheSameNetwork() throws Exception {
		check(false, algorithm -> {
			JunctionTreeAlgorithm another = new JunctionTreeAlgorithm(algorithm.getNet());
			another.run();
			return another;
		});
	}

	/** The listener enters all evidence again after compiling, so its nodes have to be in the new tree. */
	@Test
	public void theListenerKeepsTheEvidence() throws Exception {
		check(true, algorithm -> {
			withListener(algorithm).run();
			return algorithm;
		});
	}

	@Test
	public void theListenerKeepsTheEvidenceForANewAlgorithm() throws Exception {
		check(true, algorithm -> {
			JunctionTreeAlgorithm another = withListener(new JunctionTreeAlgorithm(algorithm.getNet()));
			another.run();
			return another;
		});
	}

	private static JunctionTreeAlgorithm withListener(JunctionTreeAlgorithm algorithm) {
		if (!algorithm.getInferenceAlgorithmListeners()
				.contains(JunctionTreeAlgorithm.BACKUP_EVIDENCES_BEFORE_RUN_RESTORE_AFTER_RUN)) {
			algorithm.addInferencceAlgorithmListener(JunctionTreeAlgorithm.BACKUP_EVIDENCES_BEFORE_RUN_RESTORE_AFTER_RUN);
		}
		return algorithm;
	}

	/**
	 * The evidence of a deleted node goes with it, also if it depends on a node that is still there, and so does evidence that
	 * depends on the deleted node. The evidence of the other nodes stays.
	 */
	@Test
	public void theListenerForgetsTheEvidenceOfADeletedNode() throws Exception {
		for (int deleted : new int[] { 0, NODES - 1 }) { // N4 depends on N3, and N1 on N0
			for (int conditional = 0; conditional < 2; conditional++) {
				int on = conditional == 1 && deleted == 0 ? 1 : deleted;
				ProbabilisticNetwork net = network(1);
				ProbabilisticNetwork fresh = network(1);
				JunctionTreeAlgorithm algorithm = withListener(new JunctionTreeAlgorithm(net));
				algorithm.run();
				enter(net, on, conditional == 0 ? new float[] { .2f, .9f } : new float[] { .2f, .9f, .8f, .1f });
				enter(net, 2, new float[] { .7f, .3f });
				algorithm.propagate();
				JunctionTreeAlgorithm right = new JunctionTreeAlgorithm(fresh);
				for (ProbabilisticNetwork each : new ProbabilisticNetwork[] { net, fresh }) {
					each.removeNode(node(each, deleted));
					for (Node node : each.getNodes()) { // a child of the deleted node has a smaller table now
						if (each.getNodeIndex(node.getName()) < NODES - 1) {
							fill((ProbabilisticNode) node, new Random(node.getName().hashCode()));
						}
					}
				}
				algorithm.run();
				algorithm.propagate();
				right.run();
				enter(fresh, 2, new float[] { .7f, .3f });
				right.propagate();
				String what = "N" + deleted + " deleted, evidence on N" + on + (conditional == 0 ? "" : " with a condition");
				for (int i = 0; i < NODES; i++) {
					if (i != deleted) {
						assertEquals(what + ", N" + i, node(fresh, i).getMarginalAt(0), node(net, i).getMarginalAt(0), 1e-4);
					}
				}
				assertEquals(what + ": the evidence node of N2 is left", NODES, net.getNodeCount());
			}
		}
	}

	/** Without the arc between its two nodes, evidence with a condition is what keeps them in one clique. */
	@Test
	public void theListenerKeepsEvidenceWithAConditionWhenItsArcIsDeleted() throws Exception {
		ProbabilisticNetwork net = network(1);
		for (int i = 2; i < NODES; i++) {
			net.removeNode(node(net, i));
		}
		JunctionTreeAlgorithm algorithm = withListener(new JunctionTreeAlgorithm(net));
		algorithm.run();
		enter(net, 1, new float[] { .9f, .2f, .1f, .5f });
		algorithm.propagate();
		net.removeEdge(net.getEdge(node(net, 0), node(net, 1)));
		node(net, 0).getProbabilityFunction().setValue(0, .4f);
		node(net, 0).getProbabilityFunction().setValue(1, .6f);
		node(net, 1).getProbabilityFunction().setValue(0, .3f);
		node(net, 1).getProbabilityFunction().setValue(1, .7f);
		// by hand: yes/yes, yes/no, no/yes, no/no (N0/N1)
		double yesYes = .4 * .3 * .9;
		double yesNo = .4 * .7 * .2;
		double noYes = .6 * .3 * .1;
		double noNo = .6 * .7 * .5;
		double sum = yesYes + yesNo + noYes + noNo;
		for (int run = 1; run <= 2; run++) {
			algorithm.run();
			algorithm.propagate();
			assertEquals("run " + run + ", N0", (yesYes + yesNo) / sum, node(net, 0).getMarginalAt(0), 1e-4);
			assertEquals("run " + run + ", N1", (yesYes + noYes) / sum, node(net, 1).getMarginalAt(0), 1e-4);
			assertEquals("the arc for the compilation is gone", null, net.getMarkovArcsToBeForced());
		}
	}

	/** A compilation that fails changes nothing, and the next one without the listener removes the evidence as always. */
	@Test
	public void theEvidenceIsStillThereAfterACompilationThatFails() throws Exception {
		ProbabilisticNetwork net = network(2);
		JunctionTreeAlgorithm algorithm = withListener(new JunctionTreeAlgorithm(net));
		algorithm.run();
		enter(net, 2, new float[] { .2f, .9f, .6f, .1f }); // with a condition
		algorithm.propagate();
		List<String> before = names(net);
		float yes = node(net, 0).getProbabilityFunction().getValue(0);
		Edge cycle = new Edge(node(net, NODES - 1), node(net, 0));
		net.addEdge(cycle);
		try {
			algorithm.run();
			fail("the arcs go round in a circle");
		} catch (IllegalStateException e) {
			assertEquals("the evidence node is still there", before, names(net));
			assertEquals("with its finding", 0, ((TreeVariable) net.getNodeAt(NODES)).getEvidence());
		}
		net.removeEdge(cycle);
		node(net, 0).getProbabilityFunction().setValue(0, yes);
		node(net, 0).getProbabilityFunction().setValue(1, 1 - yes);
		new JunctionTreeAlgorithm(net).run();
		assertEquals("only the network's own nodes", NODES, net.getNodeCount());
		assertSameAsNew("compiled again", 2, new TreeMap<Integer, float[]>(), net);
	}
}
