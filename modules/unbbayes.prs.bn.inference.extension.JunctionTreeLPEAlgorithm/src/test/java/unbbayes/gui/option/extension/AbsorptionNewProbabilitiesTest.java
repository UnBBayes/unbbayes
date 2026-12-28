package unbbayes.gui.option.extension;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.NewProbabilitiesException;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.Separator;
import unbbayes.prs.bn.inference.extension.AssetAwareInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * New probabilities with absorption: together with a finding, or on two nodes, they didn't end on the numbers that were typed
 * (#4309). Here every answer is compared with a sum over all combinations of states, which uses no inference algorithm.
 */
public class AbsorptionNewProbabilitiesTest {

	private static final int NODES = 6;
	private static final int NETWORKS = 60;

	private ProbabilisticNetwork network;
	private IInferenceAlgorithm algorithm;
	private int[] states;
	/** The probability of each combination of states, as the network should have it now. */
	private double[] joint;

	/** Nodes X0 to X5 with two to four states, each with up to two parents among those before it. */
	private void random(Random random) throws Exception {
		network = new ProbabilisticNetwork("random");
		states = new int[NODES];
		for (int i = 0; i < NODES; i++) {
			states[i] = 2 + random.nextInt(3);
			ProbabilisticNode node = add("X" + i, states[i]);
			for (int j = Math.max(0, i - 2); j < i; j++) {
				if (random.nextInt(3) > 0) {
					network.addEdge(new Edge(node(j), node));
				}
			}
			PotentialTable table = node.getProbabilityFunction();
			for (int column = 0; column < table.tableSize(); column += states[i]) {
				float[] numbers = numbers(random, states[i]);
				for (int j = 0; j < states[i]; j++) {
					table.setValue(column + j, numbers[j]);
				}
			}
		}
		compile();
		multiplyTables();
	}

	private ProbabilisticNode add(String name, int size) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int j = 0; j < size; j++) {
			node.appendState("s" + j);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	private void compile() {
		algorithm = new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm();
		algorithm.setNetwork(network);
		algorithm.run();
	}

	private ProbabilisticNode node(int index) {
		return (ProbabilisticNode) network.getNode("X" + index);
	}

	private static float[] numbers(Random random, int size) {
		float[] numbers = new float[size];
		float sum = 0;
		for (int j = 0; j < size; j++) {
			sum += numbers[j] = .05f + random.nextFloat();
		}
		for (int j = 0; j < size; j++) {
			numbers[j] /= sum;
		}
		return numbers;
	}

	/** @return the state of a node in a combination */
	private int state(int combination, int node) {
		for (int i = 0; i < node; i++) {
			combination /= states[i];
		}
		return combination % states[node];
	}

	private void multiplyTables() {
		int size = 1;
		for (int each : states) {
			size *= each;
		}
		joint = new double[size];
		for (int c = 0; c < size; c++) {
			joint[c] = 1;
			for (int i = 0; i < NODES; i++) {
				PotentialTable table = node(i).getProbabilityFunction();
				int[] at = new int[table.getVariablesSize()];
				for (int v = 0; v < at.length; v++) {
					at[v] = state(c, Integer.parseInt(table.getVariableAt(v).getName().substring(1)));
				}
				joint[c] *= table.getValue(at);
			}
		}
	}

	private double[] marginal(int node) {
		double[] sums = new double[states[node]];
		double total = 0;
		for (int c = 0; c < joint.length; c++) {
			sums[state(c, node)] += joint[c];
			total += joint[c];
		}
		for (int j = 0; j < sums.length; j++) {
			sums[j] /= total;
		}
		return sums;
	}

	/** One step of the fit: the node gets its numbers, and everything else keeps its probabilities given the node. */
	private void set(int node, float[] numbers) {
		double[] now = marginal(node);
		for (int c = 0; c < joint.length; c++) {
			joint[c] *= numbers[state(c, node)] / now[state(c, node)];
		}
	}

	/** The same for one state of a condition. */
	private void set(int node, float[] numbers, int condition) {
		double[] sums = new double[numbers.length], totals = new double[states[condition]];
		for (int c = 0; c < joint.length; c++) {
			sums[state(c, node) + states[node] * state(c, condition)] += joint[c];
			totals[state(c, condition)] += joint[c];
		}
		for (int c = 0; c < joint.length; c++) {
			int given = state(c, condition), cell = state(c, node) + states[node] * given;
			joint[c] *= totals[given] == 0 ? 1 : numbers[cell] * totals[given] / sums[cell];
		}
	}

	private void find(int node, int state, boolean isNot) {
		for (int c = 0; c < joint.length; c++) {
			if ((state(c, node) == state) == isNot) {
				joint[c] = 0;
			}
		}
	}

	private void compare(String when) {
		for (int i = 0; i < NODES; i++) {
			if (node(i) == null) {
				continue; // it had a state as its finding
			}
			double[] expected = marginal(i);
			for (int j = 0; j < states[i]; j++) {
				assertEquals(when + ", X" + i + ", state " + j, expected[j], node(i).getMarginalAt(j), 1e-3);
			}
		}
	}

	/** One node and two nodes, without a finding, with a state and with "not this state", all entered at once. */
	@Test
	public void everyNodeEndsOnItsNumbers() throws Exception {
		for (int seed = 0; seed < NETWORKS; seed++) {
			for (int with = 0; with < 6; with++) {
				Random random = new Random(seed);
				random(random);
				String when = "seed " + seed + ", case " + with;
				List<Integer> order = order(random);
				int first = order.get(0), second = order.get(1), found = order.get(2);
				float[] one = numbers(random, states[first]), two = numbers(random, states[second]);
				boolean isTwo = with >= 3;
				node(first).addLikeliHood(one.clone());
				if (isTwo) {
					node(second).addLikeliHood(two.clone());
				}
				if (with % 3 > 0) {
					int state = random.nextInt(states[found]);
					node(found).addFinding(state, with % 3 == 2);
					find(found, state, with % 3 == 2);
				}
				for (int round = 0; round < (isTwo ? 200 : 1); round++) {
					if (isTwo) {
						set(second, two);
					}
					set(first, one);
				}
				algorithm.propagate();
				compare(when);
				assertEquals(when, with % 3 != 1, node(found) != null);
			}
		}
	}

	private static List<Integer> order(Random random) {
		List<Integer> order = new ArrayList<Integer>();
		for (int i = 0; i < NODES; i++) {
			order.add(i);
		}
		Collections.shuffle(order, random);
		return order;
	}

	/** What an earlier propagation absorbed belongs to the network: a later finding moves that node like any other. */
	@Test
	public void oneAfterTheOther() throws Exception {
		for (int seed = 0; seed < NETWORKS; seed++) {
			for (boolean isNot : new boolean[] { false, true }) {
				Random random = new Random(seed);
				random(random);
				String when = "seed " + seed + (isNot ? ", not" : ", state");
				List<Integer> order = order(random);
				int first = order.get(0), second = order.get(1), found = order.get(2);
				float[] one = numbers(random, states[first]), two = numbers(random, states[second]);
				int state = random.nextInt(states[found]);

				node(first).addLikeliHood(one.clone());
				set(first, one);
				algorithm.propagate();
				compare(when + ", numbers");

				node(found).addFinding(state, isNot);
				find(found, state, isNot);
				algorithm.propagate();
				compare(when + ", then a finding");

				node(second).addLikeliHood(two.clone());
				set(second, two);
				algorithm.propagate();
				compare(when + ", then numbers of another node");
			}
		}
	}

	/** Numbers for each state of a parent, also when the parent has the finding and is deleted. */
	@Test
	public void numbersThatDependOnAnotherNode() throws Exception {
		int compared = 0;
		for (int seed = 0; seed < NETWORKS; seed++) {
			for (int with = 0; with < 4; with++) {
				Random random = new Random(seed);
				random(random);
				int child = 1 + random.nextInt(NODES - 1);
				if (node(child).getParentNodes().isEmpty()) {
					continue;
				}
				int parent = Integer.parseInt(node(child).getParentNodes().get(0).getName().substring(1));
				float[] numbers = new float[states[child] * states[parent]];
				for (int j = 0; j < states[parent]; j++) {
					System.arraycopy(numbers(random, states[child]), 0, numbers, j * states[child], states[child]);
				}
				List<Integer> others = order(random);
				others.remove((Integer) child);
				others.remove((Integer) parent);
				if (with > 0) {
					int found = with == 3 ? parent : others.get(0);
					int state = random.nextInt(states[found]);
					node(found).addFinding(state, with == 2);
					find(found, state, with == 2);
				}
				node(child).addLikeliHood(numbers.clone(), Collections.<INode>singletonList(node(parent)));
				set(child, numbers, parent);
				algorithm.propagate();
				compare("seed " + seed + ", case " + with);
				compared++;
			}
		}
		assertTrue(compared + " compared", compared > NETWORKS);
	}

	/** B is a copy of A, so they can't have different numbers. C has a finding, which must not be absorbed either. */
	@Test
	public void nothingChangesIfTheNumbersDoNotFit() throws Exception {
		copyOfA();
		ProbabilisticNode a = (ProbabilisticNode) network.getNode("A"), b = (ProbabilisticNode) network.getNode("B");
		ProbabilisticNode c = (ProbabilisticNode) network.getNode("C");
		List<float[]> before = tables();
		a.addLikeliHood(new float[] { .9f, .1f });
		b.addLikeliHood(new float[] { .2f, .8f });
		c.addFinding(0);
		try {
			algorithm.propagate();
			fail("no probabilities fit");
		} catch (NewProbabilitiesException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("A") && e.getMessage().contains("B"));
		}
		assertUnchanged(before);
		assertArrayEquals("the numbers are still there", new float[] { .9f, .1f }, a.getLikelihood(), 0);
		assertArrayEquals("the numbers are still there", new float[] { .2f, .8f }, b.getLikelihood(), 0);
		assertTrue("the finding is still there", c.hasEvidence() && c.getEvidence() == 0);

		// with other numbers it goes on from there
		b.addLikeliHood(new float[] { .9f, .1f });
		algorithm.propagate();
		assertEquals(.9, a.getMarginalAt(0), 1e-4);
		assertEquals(.9, b.getMarginalAt(0), 1e-4);
	}

	/** The finding on B makes a state of A impossible that gets a probability, and two findings can't both be true. */
	@Test
	public void nothingChangesIfTheFindingRulesItOut() throws Exception {
		copyOfA();
		ProbabilisticNode a = (ProbabilisticNode) network.getNode("A"), b = (ProbabilisticNode) network.getNode("B");
		ProbabilisticNode c = (ProbabilisticNode) network.getNode("C");
		List<float[]> before = tables();
		a.addLikeliHood(new float[] { .9f, .1f });
		b.addFinding(0);
		try {
			algorithm.propagate();
			fail("A can't have its second state");
		} catch (NewProbabilitiesException e) {
			assertUnchanged(before);
		}
		a.addFinding(1);
		c.addLikeliHood(new float[] { .5f, .5f });
		try {
			algorithm.propagate();
			fail("A and B can't be different");
		} catch (ImpossibleEvidenceException e) {
			assertUnchanged(before);
		}
	}

	/** B is a copy of A, and its numbers say that it is always the other state. No node may end with 0% everywhere. */
	@Test
	public void nothingChangesIfNumbersThatDependOnANodeDoNotFit() throws Exception {
		copyOfA();
		ProbabilisticNode a = (ProbabilisticNode) network.getNode("A"), b = (ProbabilisticNode) network.getNode("B");
		List<float[]> before = tables();
		b.addLikeliHood(new float[] { 0, 1, 1, 0 }, Collections.<INode>singletonList(a));
		try {
			algorithm.propagate();
			fail("B can't be different from A");
		} catch (ImpossibleEvidenceException e) {
			assertUnchanged(before);
		}
		assertEquals("shown as before", .5, a.getMarginalAt(0), 1e-6);
		assertEquals("shown as before", .5, b.getMarginalAt(0), 1e-6);
	}

	/** Numbers for each state of A can't be combined with those of another node. The user gets the junction tree's message. */
	@Test
	public void numbersThatDependOnANodeAreRefusedTogetherWithOthers() throws Exception {
		String[] messages = new String[2];
		for (int i = 0; i < 2; i++) {
			copyOfA();
			if (i == 1) {
				JunctionTreeAlgorithm plain = new JunctionTreeAlgorithm(network);
				plain.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
				plain.run();
				algorithm = plain;
			}
			List<float[]> before = tables();
			((ProbabilisticNode) network.getNode("C")).addLikeliHood(new float[] { .2f, .8f, .6f, .4f },
					Collections.<INode>singletonList(network.getNode("A")));
			((ProbabilisticNode) network.getNode("B")).addLikeliHood(new float[] { .9f, .1f });
			try {
				algorithm.propagate();
				fail("they can't be combined");
			} catch (NewProbabilitiesException e) {
				messages[i] = e.getMessage();
			}
			if (i == 0) {
				assertUnchanged(before);
			}
		}
		assertTrue(messages[0], messages[0].contains("C") && messages[0].contains("A"));
		assertEquals(messages[1], messages[0]);
	}

	/** Two findings that can't both be true, while a third node has numbers. A very improbable finding is another matter. */
	@Test
	public void onlyFindingsThatContradictEachOtherAreRefused() throws Exception {
		copyOfA();
		ProbabilisticNode a = (ProbabilisticNode) network.getNode("A"), b = (ProbabilisticNode) network.getNode("B");
		ProbabilisticNode c = (ProbabilisticNode) network.getNode("C");
		List<float[]> before = tables();
		a.addFinding(0);
		b.addFinding(1);
		c.addLikeliHood(new float[] { .5f, .5f });
		try {
			algorithm.propagate();
			fail("A and B can't be different");
		} catch (ImpossibleEvidenceException e) {
			assertFalse(e.getMessage(), e instanceof NewProbabilitiesException);
			assertUnchanged(before);
		}

		network = new ProbabilisticNetwork("improbable");
		a = add("A", 2);
		b = add("B", 2);
		c = add("C", 2);
		network.addEdge(new Edge(a, b));
		network.addEdge(new Edge(a, c));
		fill(a, 1e-30f, 1);
		fill(b, 1, 0, 1e-25f, 1);
		fill(c, .7f, .3f, .4f, .6f);
		compile();
		b.addFinding(0); // 1e-25: A is in its second state all the same
		c.addLikeliHood(new float[] { .5f, .5f });
		algorithm.propagate();
		assertEquals(.5, c.getMarginalAt(0), 1e-4);
		assertEquals(1, a.getMarginalAt(1), 1e-4);
	}

	/** The numbers are fitted for this node alone only while they wait, so the choice of the panel stays. */
	@Test
	public void theAlgorithmStillTakesNewProbabilities() throws Exception {
		random(new Random(1));
		node(0).addLikeliHood(numbers(new Random(2), states[0]));
		algorithm.propagate();
		assertTrue(((AssetAwareInferenceAlgorithm) algorithm)
				.getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor);
	}

	/** The window's Cancel button reaches the fit, and the status line can say how it went. */
	@Test
	public void theWindowCanCancelAndReport() throws Exception {
		copyOfA();
		AssetAwareInferenceAlgorithm window = (AssetAwareInferenceAlgorithm) algorithm;
		ProbabilisticNode a = (ProbabilisticNode) network.getNode("A"), c = (ProbabilisticNode) network.getNode("C");
		List<float[]> before = tables();
		a.addLikeliHood(new float[] { .9f, .1f });
		c.addFinding(0);
		window.setFitCanceled(() -> true);
		try {
			algorithm.propagate();
			fail("it was canceled");
		} catch (CancellationException e) {
			assertUnchanged(before);
		}
		window.setFitCanceled(null);
		algorithm.propagate();
		assertEquals(.9, a.getMarginalAt(0), 1e-4);
		assertTrue(window.getSoftEvidenceFit().isExact());
		assertEquals("of the finding: .5 * .7 + .5 * .4", .55, window.getSoftEvidenceFit().getProbabilityOfEvidence(), 1e-5);
		algorithm.propagate();
		assertNull("nothing to fit", window.getSoftEvidenceFit());
	}

	private void copyOfA() throws Exception {
		network = new ProbabilisticNetwork("copy");
		ProbabilisticNode a = add("A", 2), b = add("B", 2), c = add("C", 2);
		network.addEdge(new Edge(a, b));
		network.addEdge(new Edge(a, c));
		fill(a, .5f, .5f);
		fill(b, 1, 0, 0, 1);
		fill(c, .7f, .3f, .4f, .6f);
		compile();
	}

	private static void fill(ProbabilisticNode node, float... table) {
		for (int cell = 0; cell < table.length; cell++) {
			node.getProbabilityFunction().setValue(cell, table[cell]);
		}
	}

	/** @return the tables of the nodes, the cliques and the separators */
	private List<float[]> tables() {
		List<PotentialTable> all = new ArrayList<PotentialTable>();
		for (Node each : network.getNodes()) {
			all.add(((ProbabilisticNode) each).getProbabilityFunction());
		}
		for (Clique each : network.getJunctionTree().getCliques()) {
			all.add(each.getProbabilityFunction());
		}
		for (Separator each : network.getJunctionTree().getSeparators()) {
			all.add(each.getProbabilityFunction());
		}
		List<float[]> values = new ArrayList<float[]>();
		for (PotentialTable each : all) {
			values.add(java.util.Arrays.copyOf(each.getValues(), each.tableSize()));
		}
		return values;
	}

	private void assertUnchanged(List<float[]> before) {
		for (String name : new String[] { "A", "B", "C" }) {
			assertNotNull(name + " was deleted", network.getNode(name));
		}
		assertEquals(3, network.getNodeCount());
		List<float[]> now = tables();
		assertEquals(before.size(), now.size());
		for (int i = 0; i < now.size(); i++) {
			assertArrayEquals("table " + i, before.get(i), now.get(i), 0);
		}
	}
}
