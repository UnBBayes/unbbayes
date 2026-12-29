package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import org.junit.Test;

import unbbayes.prs.Edge;

/**
 * Findings that can't all be true give a message with the incremental junction tree too, and other findings give none
 * (issue #4343). The nodes used to show 0% for every state, or numbers that look normal.
 * <p>
 * What is right comes from the sum over all combinations of states, not from the engine.
 */
public class ImpossibleFindingsTest {

	/** No message, and the numbers are right. */
	private static final String ANSWER = "answer";
	private static final String IMPOSSIBLE = "can't all be true";
	private static final String TOO_IMPROBABLE = "too improbable";

	/** The arcs of a network with a loop: with at most 4 cells for a clique, the plug-in's tree is approximate. */
	private static final int[][] LOOP = { {}, { 0 }, { 0 }, { 1 }, { 2 }, { 3, 4 } };

	/** A network with two states for each node, and its tables beside it. */
	private static final class Case {
		private final int[][] parents;
		private final float[][] tables;
		private final ProbabilisticNetwork net = new ProbabilisticNetwork("findings");
		private final List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		/** The state found for each node with a finding. */
		private final Map<Integer, Integer> findings = new TreeMap<Integer, Integer>();
		private final IncrementalJunctionTreeAlgorithm algorithm;

		private Case(int[][] parents, float[][] tables, boolean isApproximate) throws Exception {
			this.parents = parents;
			this.tables = tables;
			for (int i = 0; i < parents.length; i++) {
				ProbabilisticNode node = node(net, "N" + i);
				nodes.add(node);
				for (int parent : parents[i]) {
					net.addEdge(new Edge(nodes.get(parent), node));
				}
				for (int cell = 0; cell < tables[i].length; cell++) {
					node.getProbabilityFunction().setValue(cell, tables[i][cell]);
				}
			}
			algorithm = new IncrementalJunctionTreeAlgorithm(net);
			if (isApproximate) {
				algorithm.setLoopyBPCliqueSizeThreshold(4);
			}
			algorithm.run();
			assertEquals("approximate", isApproximate, algorithm.isLoopy());
		}

		/** Takes all evidence back, enters the findings and calculates. */
		private String propagate(double tolerance) throws Exception {
			net.initialize();
			for (Map.Entry<Integer, Integer> finding : findings.entrySet()) {
				nodes.get(finding.getKey()).addFinding(finding.getValue());
			}
			String message = messageAfterPropagation(algorithm);
			if (message.equals(ANSWER)) {
				double[] sums = sums();
				for (int i = 0; i < nodes.size() && sums[nodes.size()] > 0; i++) {
					assertEquals("N" + i, sums[i] / sums[nodes.size()], nodes.get(i).getMarginalAt(0), tolerance);
				}
			}
			return message;
		}

		private boolean isPossible() {
			return sums()[nodes.size()] > 0;
		}

		/** @return for each node, the probability of its first state and the findings; last, the one of the findings */
		private double[] sums() {
			double[] sums = new double[parents.length + 1];
			for (int states = 0; states < 1 << parents.length; states++) {
				double weight = 1;
				for (int i = 0; i < parents.length; i++) {
					int state = states >> i & 1;
					int cell = state;
					int step = 2;
					for (int parent : parents[i]) {
						cell += step * (states >> parent & 1);
						step *= 2;
					}
					Integer found = findings.get(i);
					weight *= found != null && found != state ? 0 : tables[i][cell];
				}
				for (int i = 0; i < parents.length; i++) {
					sums[i] += (states >> i & 1) == 0 ? weight : 0;
				}
				sums[parents.length] += weight;
			}
			return sums;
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

	/** Calculates, and asks for the message as the window does. */
	private static String messageAfterPropagation(JunctionTreeAlgorithm algorithm) {
		algorithm.propagate();
		try {
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			return ANSWER;
		} catch (ImpossibleEvidenceException e) {
			return e.isTooImprobable() ? TOO_IMPROBABLE : IMPOSSIBLE;
		}
	}

	/** A network of 3 to 7 nodes; about half of its columns are a 0 and a 1. */
	private static Case random(Random random, int[][] arcs) throws Exception {
		int[][] parents = arcs != null ? arcs : new int[3 + random.nextInt(5)][];
		float[][] tables = new float[parents.length][];
		for (int i = 0; i < parents.length; i++) {
			if (arcs == null) {
				parents[i] = new int[random.nextInt(Math.min(i, 2) + 1)];
				for (int k = 0; k < parents[i].length; k++) {
					parents[i][k] = i - 1 - k;
				}
			}
			tables[i] = new float[2 << parents[i].length];
			for (int cell = 0; cell < tables[i].length; cell += 2) {
				tables[i][cell] = random.nextBoolean() ? random.nextInt(2) : (1 + random.nextInt(9)) / 10f;
				tables[i][cell + 1] = 1 - tables[i][cell];
			}
		}
		return new Case(parents, tables, arcs != null);
	}

	/** Enters one to three findings, calculates, takes one back and calculates again. */
	private static void compareRandomNetworks(int[][] arcs, String messageForImpossible, double tolerance) throws Exception {
		int impossible = 0;
		int possible = 0;
		for (int seed = 0; seed < 300; seed++) {
			Random random = new Random(seed * 104729L * 7919L);
			Case each = random(random, arcs);
			List<Integer> order = new ArrayList<Integer>();
			for (int i = 0; i < each.nodes.size(); i++) {
				order.add(i);
			}
			Collections.shuffle(order, random);
			for (int k = seed % 3; k >= 0; k--) {
				each.findings.put(order.get(k), random.nextInt(2));
			}
			for (int step = 0; step < 2; step++) {
				boolean isPossible = each.isPossible();
				assertEquals("network " + seed + ", findings " + each.findings, isPossible ? ANSWER : messageForImpossible,
						each.propagate(tolerance));
				impossible += isPossible ? 0 : 1;
				possible += isPossible ? 1 : 0;
				each.findings.remove(order.get(0));
			}
		}
		assertTrue("enough that can't be true: " + impossible, impossible > 60);
		assertTrue("enough that can: " + possible, possible > 200);
	}

	@Test
	public void onlyFindingsThatCannotAllBeTrueGiveTheMessage() throws Exception {
		compareRandomNetworks(null, IMPOSSIBLE, 1e-5);
	}

	/** Rounding can end in zeros there too, so the message only says that there is no answer. */
	@Test
	public void theApproximateTreeSaysThatThereIsNoAnswer() throws Exception {
		compareRandomNetworks(LOOP, TOO_IMPROBABLE, 0.3);
	}

	/** Three causes of one node with 1E-20 each: their product is 0 in a float, and the three findings are possible all the same. */
	@Test
	public void veryImprobableFindingsAreNotCalledImpossible() throws Exception {
		float[] rare = { 1e-20f, 1 };
		float[] effect = new float[16];
		Arrays.fill(effect, 0.5f);
		Case each = new Case(new int[][] { {}, {}, {}, { 0, 1, 2 } }, new float[][] { rare, rare, rare, effect }, false);
		for (int i = 0; i < 3; i++) {
			each.findings.put(i, 0);
		}
		assertTrue(each.isPossible());
		assertEquals(TOO_IMPROBABLE, each.propagate(1e-5));
		each.findings.remove(1);
		each.findings.remove(2);
		assertEquals("only one of them", ANSWER, each.propagate(1e-5));
	}

	/** In a network of more than 100 nodes, a new node without parents makes the plug-in change its tree and keep the rest. */
	@Test
	public void aLargeNetworkGivesTheMessageAfterItsTreeWasChanged() throws Exception {
		final int[] changedTrees = { 0 };
		ProbabilisticNetwork net = new ProbabilisticNetwork("large");
		for (int i = 0; i < 110; i++) {
			ProbabilisticNode node = node(net, "N" + i);
			if (i > 0) {
				net.addEdge(new Edge(net.getNode("N" + (i - 1)), node));
			}
			// the first state only follows the first state
			float[] cells = i == 0 ? new float[] { 0.5f, 0.5f } : new float[] { 0.9f, 0.1f, 0, 1 };
			for (int cell = 0; cell < cells.length; cell++) {
				node.getProbabilityFunction().setValue(cell, cells[cell]);
			}
		}
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm() {
			@Override
			protected void runDynamicJunctionTreeCompilation() throws unbbayes.prs.exception.InvalidParentException {
				super.runDynamicJunctionTreeCompilation();
				changedTrees[0]++;
			}
		};
		algorithm.setNetwork(net);
		algorithm.run();
		ProbabilisticNode added = node(net, "New");
		added.getProbabilityFunction().setValue(0, 0.3f);
		added.getProbabilityFunction().setValue(1, 0.7f);
		net.resetEvidences();
		algorithm.setNetwork(net);
		algorithm.run();
		assertEquals("the tree was changed, not built again", 1, changedTrees[0]);

		((ProbabilisticNode) net.getNode("N60")).addFinding(0);
		assertEquals("one finding", ANSWER, messageAfterPropagation(algorithm));
		assertEquals(1, ((ProbabilisticNode) net.getNode("N20")).getMarginalAt(0), 1e-5);
		net.initialize();
		((ProbabilisticNode) net.getNode("N20")).addFinding(1);
		((ProbabilisticNode) net.getNode("N60")).addFinding(0);
		assertEquals("a state that can't follow", IMPOSSIBLE, messageAfterPropagation(algorithm));
	}
}
