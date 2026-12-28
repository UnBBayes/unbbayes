package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Many findings that contradict each other, or are very improbable, get the right answer (#2923). Floats lost the states
 * that only later findings make likely. The right numbers here come from sums of logarithms in double, over all
 * combinations of states or in closed form, and never from a junction tree.
 */
public class ContradictingFindingsTest {

	private static final double TOLERANCE = 1e-4;

	/** A node with the given table: the states of the node change fastest. */
	private static ProbabilisticNode add(ProbabilisticNetwork net, String name, ProbabilisticNode parent, int states,
			double... cells) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int s = 0; s < states; s++) {
			node.appendState("s" + s);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		if (parent != null) {
			net.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < cells.length; i++) {
			node.getProbabilityFunction().setValue(i, (float) cells[i]);
		}
		return node;
	}

	private static double logSum(double[] logs) {
		double max = Double.NEGATIVE_INFINITY;
		for (double log : logs) {
			max = Math.max(max, log);
		}
		if (max == Double.NEGATIVE_INFINITY) {
			return max;
		}
		double sum = 0;
		for (double log : logs) {
			sum += Math.exp(log - max);
		}
		return max + Math.log(sum);
	}

	/**
	 * A root and its observed children: counts[s] children say "state s" with probability high, and low[s'] is their
	 * probability in every other state.
	 */
	private static void star(double[] prior, int[] counts, double high, double low, boolean mixed) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("star");
		int states = prior.length;
		ProbabilisticNode root = add(net, "T", null, states, prior);
		double[] logs = new double[states];
		for (int s = 0; s < states; s++) {
			logs[s] = Math.log((float) prior[s]);
		}
		List<Integer> order = new ArrayList<Integer>();
		for (int s = 0; s < states; s++) {
			for (int i = 0; i < counts[s]; i++) {
				order.add(s);
			}
		}
		if (mixed) {
			java.util.Collections.shuffle(order, new Random(5));
		}
		for (int i = 0; i < order.size(); i++) {
			double[] cells = new double[2 * states];
			for (int s = 0; s < states; s++) {
				double p = s == order.get(i) ? high : low;
				cells[2 * s] = p;
				cells[2 * s + 1] = 1 - p;
				logs[s] += Math.log((float) p);
			}
			add(net, "R" + i, root, 2, cells);
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (int i = 0; i < order.size(); i++) {
			((TreeVariable) net.getNode("R" + i)).addFinding(0);
		}
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		double total = logSum(logs);
		String name = Arrays.toString(counts) + " " + high + "/" + low + (mixed ? " mixed" : "");
		for (int s = 0; s < states; s++) {
			assertEquals(name + ", state " + s, Math.exp(logs[s] - total), root.getMarginalAt(s), TOLERANCE);
		}
		assertEquals(name + ", total", total, net.getJunctionTree().getLogN(), 1e-3);
	}

	/** The observations of the issue and its comments, one state after the other and mixed. */
	@Test
	public void manyObservationsOfOneNode() throws Exception {
		double[] three = { .2, .3, .5 };
		for (boolean mixed : new boolean[] { false, true }) {
			star(three, new int[] { 15, 15, 15 }, .98, .01, mixed);
			star(three, new int[] { 60, 60, 60 }, .98, .01, mixed);
			star(three, new int[] { 35, 40, 0 }, .98, .02, mixed);
			star(three, new int[] { 35, 40, 0 }, .98, .14, mixed);
			star(three, new int[] { 100, 0, 0 }, .98, .01, mixed);
			star(three, new int[] { 300, 299, 298 }, .98, .01, mixed);
			star(new double[] { .5, .5 }, new int[] { 25, 25 }, .98, .02, mixed);
			star(new double[] { .5, .5 }, new int[] { 4, 4 }, .98, 1e-12, mixed);
			star(new double[] { .999999, .000001 }, new int[] { 40, 41 }, .98, .0001, mixed);
		}
	}

	/** The three cases from the review of #3053, with the children in their order. */
	@Test
	public void casesOfTheReview() throws Exception {
		check(new double[] { 1e-4, .49995, .49995 }, agreeing("2 0 0 0 1 2 0 0 1 0 0 1 2 0 1 1 0 1 1 0 0 0 1 1 1 2 2 1 1 2 2 1 2 2 2 1 0 0 2 2"),
				-240.163298, .00019998, .99980001, .00000001);
		check(new double[] { 1e-10, .49999999995, .49999999995 }, agreeing("0 1 1 0 1 0 2 1 0 2 1 2 2 0 1 0 2 0 1 1 2 2 2 0 0 0 1 0 2"),
				-184.197760, .009899, .495050, .495050);
		// only state 0 of T allows all nine findings
		check(new double[] { 1e-20, .5, .5 }, new double[][] { { 1e-6, 1, 1e-6 }, { 1e-6, 0, 1 }, { 1e-6, 1, 0 }, { 1e-6, 1, 1e-6 },
				{ 1e-6, 1, 0 }, { 1, 1e-6, 0 }, { 1e-6, 1, 1e-6 }, { 1e-6, 1e-6, 1 }, { 1, 1e-6, 0 } }, -142.760276, 1, 0, 0);
	}

	/** For each child, its probability of the observed state: 0.9999 in the listed state of T, and 0.0001 in the others. */
	private static double[][] agreeing(String states) {
		String[] list = states.split(" ");
		double[][] children = new double[list.length][3];
		for (int i = 0; i < list.length; i++) {
			Arrays.fill(children[i], .0001);
			children[i][Integer.parseInt(list[i])] = .9999;
		}
		return children;
	}

	private static void check(double[] prior, double[][] children, double logTotal, double... marginals) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("review");
		ProbabilisticNode root = add(net, "T", null, 3, prior);
		for (int i = 0; i < children.length; i++) {
			double[] p = children[i];
			add(net, "R" + i, root, 2, p[0], 1 - p[0], p[1], 1 - p[1], p[2], 1 - p[2]);
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (int i = 0; i < children.length; i++) {
			((TreeVariable) net.getNode("R" + i)).addFinding(0);
		}
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		assertEquals(logTotal, net.getJunctionTree().getLogN(), 1e-4);
		for (int s = 0; s < 3; s++) {
			assertEquals("state " + s, marginals[s], root.getMarginalAt(s), 1e-5);
		}
	}

	/** Networks of twelve nodes with cells down to 1e-15 and some real zeros, against the sum over all combinations. */
	@Test
	public void randomNetworksWithExtremeTables() throws Exception {
		int answered = 0;
		int impossible = 0;
		int belowFloat = 0;
		for (int seed = 1; seed <= 400; seed++) {
			Random random = new Random(seed);
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 12, 3, 2, 2);
			makeExtreme(net, random, seed % 4 == 0 ? .1 : 0);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			double[][] weights = new double[12][];
			for (int i = 0; i < 12; i++) {
				if (random.nextInt(4) > 0) {
					TreeVariable node = (TreeVariable) net.getNodes().get(i);
					int state = random.nextInt(2);
					boolean not = random.nextInt(4) == 0;
					node.addFinding(state, not);
					weights[i] = new double[] { (0 == state) != not ? 1 : 0, (1 == state) != not ? 1 : 0 };
				}
			}
			double[][] right = logPosterior(net, weights);
			algorithm.propagate();
			try {
				JunctionTreeAlgorithm.checkEvidence(algorithm);
			} catch (ImpossibleEvidenceException e) {
				assertEquals("seed " + seed + " " + e.getMessage(), Double.NEGATIVE_INFINITY, right[12][0], 0);
				assertTrue("seed " + seed, !e.isTooImprobable());
				impossible++;
				continue;
			}
			answered++;
			belowFloat += right[12][0] < Math.log(1e-38) ? 1 : 0;
			assertEquals("seed " + seed + ", total", right[12][0], net.getJunctionTree().getLogN(), 1e-3);
			for (int i = 0; i < 12; i++) {
				for (int s = 0; s < 2; s++) {
					assertEquals("seed " + seed + ", node " + i, right[i][s], ((TreeVariable) net.getNodes().get(i)).getMarginalAt(s), TOLERANCE);
				}
			}
		}
		assertTrue(answered + " answered, " + impossible + " impossible, " + belowFloat + " below a float",
				answered >= 200 && impossible > 5 && belowFloat > 20);
	}

	/** Replaces every table: in each row one state gets a tiny probability, or 0 with the given chance. */
	private static void makeExtreme(ProbabilisticNetwork net, Random random, double zeros) {
		for (Node node : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int row = 0; row < table.tableSize(); row += 2) {
				float small = random.nextDouble() < zeros ? 0 : (float) Math.pow(10, -15 * random.nextDouble());
				int state = random.nextInt(2);
				table.setValue(row + state, small);
				table.setValue(row + 1 - state, 1 - small);
			}
		}
	}

	/** The marginals of each node, and in one more row the logarithm of the total. Every node has two states. */
	private static double[][] logPosterior(ProbabilisticNetwork net, double[][] weights) {
		int n = net.getNodes().size();
		double[] logs = new double[1 << n];
		for (int combination = 0; combination < logs.length; combination++) {
			for (int i = 0; i < n; i++) {
				PotentialTable table = ((ProbabilisticNode) net.getNodes().get(i)).getProbabilityFunction();
				int[] coordinate = new int[table.variableCount()];
				for (int v = 0; v < coordinate.length; v++) {
					coordinate[v] = combination >> net.getNodes().indexOf(table.getVariableAt(v)) & 1;
				}
				logs[combination] += Math.log(table.getValue(coordinate));
				if (weights[i] != null) {
					logs[combination] += Math.log(weights[i][combination >> i & 1]);
				}
			}
		}
		double total = logSum(logs);
		double[][] result = new double[n + 1][2];
		result[n][0] = total;
		for (int i = 0; i < n; i++) {
			for (int combination = 0; combination < logs.length; combination++) {
				result[i][combination >> i & 1] += Math.exp(logs[combination] - total);
			}
		}
		return result;
	}

	/** Findings of every kind count once, also when the user propagates after each one and once more at the end. */
	@Test
	public void eachFindingCountsOnceStepByStep() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("steps");
		ProbabilisticNode root = add(net, "T", null, 3, .2, .3, .5);
		double[] logs = { Math.log(.2f), Math.log(.3f), Math.log(.5f) };
		for (int i = 0; i < 60; i++) {
			double[] cells = new double[6];
			for (int s = 0; s < 3; s++) {
				cells[2 * s] = s == i / 20 ? .98 : .001;
				cells[2 * s + 1] = 1 - cells[2 * s];
				logs[s] += Math.log((float) cells[2 * s]);
			}
			add(net, "R" + i, root, 2, cells);
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (int i = 0; i < 60; i++) {
			((TreeVariable) net.getNode("R" + i)).addFinding(i % 2, i % 2 == 1); // "yes" or "not no"
			algorithm.propagate();
		}
		root.addLikeliHood(new float[] { .9f, .3f, .1f });
		algorithm.propagate();
		algorithm.propagate();
		logs[0] += Math.log(.9f);
		logs[1] += Math.log(.3f);
		logs[2] += Math.log(.1f);
		double total = logSum(logs);
		for (int s = 0; s < 3; s++) {
			assertEquals("state " + s, Math.exp(logs[s] - total), root.getMarginalAt(s), TOLERANCE);
		}
		algorithm.reset();
		assertArrayEquals("the priors are back", new float[] { .2f, .3f, .5f },
				new float[] { root.getMarginalAt(0), root.getMarginalAt(1), root.getMarginalAt(2) }, 1e-6f);
	}

	/** Two parts of a network with no arc between them: each has its own answer, and the total is the product. */
	@Test
	public void separateParts() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("parts");
		double total = 0;
		for (String part : new String[] { "A", "B" }) {
			ProbabilisticNode root = add(net, part, null, 2, .5, .5);
			for (int i = 0; i < 60; i++) {
				double p = i < 30 ? .98 : .01;
				add(net, part + i, root, 2, p, 1 - p, .99 - p, .01 + p);
			}
			total += 30 * (Math.log(.98f) + Math.log(.01f));
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (Node node : net.getNodes()) {
			if (node.getName().length() > 1) {
				((TreeVariable) node).addFinding(0);
			}
		}
		algorithm.propagate();
		assertEquals(.5, ((TreeVariable) net.getNode("A")).getMarginalAt(0), TOLERANCE);
		assertEquals(.5, ((TreeVariable) net.getNode("B")).getMarginalAt(0), TOLERANCE);
		assertEquals(total, net.getJunctionTree().getLogN(), 1e-3);
	}

	/** An influence diagram isn't repeated with logarithms: it says that there is no answer, and never shows a wrong one. */
	@Test
	public void influenceDiagramSaysTooImprobable() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("diagram");
		ProbabilisticNode root = add(net, "T", null, 3, .2, .3, .5);
		DecisionNode decision = new DecisionNode();
		decision.setName("D");
		decision.appendState("a");
		decision.appendState("b");
		net.addNode(decision);
		UtilityNode utility = new UtilityNode();
		utility.setName("U");
		utility.getProbabilityFunction().addVariable(utility);
		net.addNode(utility);
		net.addEdge(new Edge(root, utility));
		net.addEdge(new Edge(decision, utility));
		for (int i = 0; i < 6; i++) {
			utility.getProbabilityFunction().setValue(i, i);
		}
		for (int i = 0; i < 45; i++) {
			double[] cells = new double[6];
			for (int s = 0; s < 3; s++) {
				cells[2 * s] = s == i / 15 ? .98 : .01;
				cells[2 * s + 1] = 1 - cells[2 * s];
			}
			add(net, "R" + i, root, 2, cells);
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (int i = 0; i < 45; i++) {
			((TreeVariable) net.getNode("R" + i)).addFinding(0);
		}
		algorithm.propagate();
		try {
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			assertEquals(.2, root.getMarginalAt(0), TOLERANCE);
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		}
	}

	/** The repeated propagation agrees with the ordinary one where that is right, on a large network with cells just below 0. */
	@Test
	public void agreesWithTheFloatsOnOrdinaryFindings() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File("examples/bn/net/Pathfinder.net"));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (boolean fromNodes : new boolean[] { false, true }) {
			algorithm.reset();
			Random random = new Random(3);
			for (Node node : net.getNodes()) {
				if (random.nextInt(10) == 0) {
					((TreeVariable) node).addFinding(0);
				}
			}
			algorithm.propagate();
			double log = net.getJunctionTree().getLogN();
			double[] marginals = new double[net.getNodes().size()];
			for (int i = 0; i < marginals.length; i++) {
				marginals[i] = ((TreeVariable) net.getNodes().get(i)).getMarginalAt(0);
			}
			assertEquals(log, LogPropagation.run(net, (JunctionTree) net.getJunctionTree(), fromNodes, null), 1e-4);
			net.updateMarginals();
			for (int i = 0; i < marginals.length; i++) {
				assertEquals(net.getNodes().get(i).getName(), marginals[i], ((TreeVariable) net.getNodes().get(i)).getMarginalAt(0), TOLERANCE);
			}
		}
	}

	/** A root with children that are 0 with the given probabilities: one row of children for each child, one column for each state. */
	private static JunctionTreeAlgorithm compiledStar(double[] prior, double[][] children) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("star");
		ProbabilisticNode root = add(net, "T", null, prior.length, prior);
		for (int i = 0; i < children.length; i++) {
			double[] cells = new double[2 * prior.length];
			for (int s = 0; s < prior.length; s++) {
				cells[2 * s] = children[i][s];
				cells[2 * s + 1] = 1 - children[i][s];
			}
			add(net, "R" + i, root, 2, cells);
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		return algorithm;
	}

	private static TreeVariable node(JunctionTreeAlgorithm algorithm, String name) {
		return (TreeVariable) algorithm.getNet().getNode(name);
	}

	private static void assertRoot(String message, double[] logs, JunctionTreeAlgorithm algorithm) {
		double total = logSum(logs);
		for (int s = 0; s < logs.length; s++) {
			assertEquals(message + ", state " + s, Math.exp(logs[s] - total), node(algorithm, "T").getMarginalAt(s), TOLERANCE);
		}
	}

	/**
	 * Both sides of the limit, one finding at a time. The first two make a state so improbable that a float loses it, while
	 * the total is still ordinary; the answer is right without the second pass. The later ones make that state the likely
	 * one, and the total passes 1e-20 on the way.
	 */
	@Test
	public void aStateLostAboveTheLimitComesBackBelowIt() throws Exception {
		double[][] children = { { 1e-30, .9 }, { 1e-30, .9 }, { .98, 1e-12 }, { .98, 1e-12 }, { .98, 1e-12 }, { .98, 1e-12 },
				{ .98, 1e-12 }, { .98, 1e-12 } };
		JunctionTreeAlgorithm algorithm = compiledStar(new double[] { .5, .5 }, children);
		double[] logs = { Math.log(.5f), Math.log(.5f) };
		for (int i = 0; i < children.length; i++) {
			node(algorithm, "R" + i).addFinding(0);
			algorithm.propagate();
			logs[0] += Math.log((float) children[i][0]);
			logs[1] += Math.log((float) children[i][1]);
			assertRoot("after finding " + i, logs, algorithm);
			if (i == 1) {
				assertTrue("above the limit", logSum(logs) > Math.log(1e-20));
				assertEquals("the state is lost", 0f, node(algorithm, "T").getMarginalAt(0), 0f);
			}
		}
		assertTrue("below the limit", logSum(logs) < Math.log(1e-20));
		assertEquals("the lost state is the likely one", 1, node(algorithm, "T").getMarginalAt(0), TOLERANCE);
	}

	/** Likelihoods of 100 to 1 make the total larger than 1, although the findings contradict each other. */
	@Test
	public void likelihoodsAboveOneDoNotHideASmallTotal() throws Exception {
		double[][] children = new double[60][];
		double[] logs = { Math.log(.5f), Math.log(.5f) };
		for (int i = 0; i < children.length; i++) {
			children[i] = i < 30 ? new double[] { .98, .001 } : new double[] { .001, .98 };
			for (int s = 0; s < 2; s++) {
				double p = (float) children[i][s];
				logs[s] += Math.log(100 * p + (float) (1 - children[i][s]));
			}
		}
		assertTrue("the total is large", logSum(logs) > 0);
		JunctionTreeAlgorithm algorithm = compiledStar(new double[] { .5, .5 }, children);
		for (int i = 0; i < children.length; i++) {
			node(algorithm, "R" + i).addLikeliHood(new float[] { 100, 1 });
		}
		algorithm.propagate();
		assertRoot("likelihoods", logs, algorithm);
	}

	/** A likelihood of R0 that depends on the state of T, together with findings that contradict each other. */
	@Test
	public void likelihoodThatDependsOnAnotherNode() throws Exception {
		double[][] children = new double[61][];
		double[] logs = { Math.log(.2f), Math.log(.3f), Math.log(.5f) };
		children[0] = new double[] { .6, .3, .1 };
		for (int i = 1; i <= 60; i++) {
			children[i] = new double[3];
			for (int s = 0; s < 3; s++) {
				children[i][s] = s == (i - 1) / 20 ? .98 : .001;
				logs[s] += Math.log((float) children[i][s]);
			}
		}
		JunctionTreeAlgorithm algorithm = compiledStar(new double[] { .2, .3, .5 }, children);
		// the state of R0 changes fastest, then the state of T
		float[] likelihood = { .9f, .2f, .5f, .4f, .1f, .7f };
		for (int s = 0; s < 3; s++) {
			logs[s] += Math.log(children[0][s] * likelihood[2 * s] + (1 - children[0][s]) * likelihood[2 * s + 1]);
		}
		node(algorithm, "R0").addLikeliHood(likelihood, new ArrayList<unbbayes.prs.INode>(Arrays.asList(algorithm.getNet().getNode("T"))));
		for (int i = 1; i <= 60; i++) {
			node(algorithm, "R" + i).addFinding(0);
		}
		algorithm.propagate();
		assertRoot("dependent likelihood", logs, algorithm);
		algorithm.propagate();
		assertRoot("propagated again", logs, algorithm);
	}

	/** Without memory for the second pass there is a message, and the next propagation is right again. */
	@Test
	public void withoutMemoryThereIsAMessage() throws Exception {
		double[][] children = new double[45][3];
		double[] logs = { Math.log(.2f), Math.log(.3f), Math.log(.5f) };
		for (int i = 0; i < 45; i++) {
			for (int s = 0; s < 3; s++) {
				children[i][s] = s == i / 15 ? .98 : .01;
				logs[s] += Math.log((float) children[i][s]);
			}
		}
		JunctionTreeAlgorithm algorithm = compiledStar(new double[] { .2, .3, .5 }, children);
		for (int i = 0; i < 45; i++) {
			node(algorithm, "R" + i).addFinding(0);
		}
		LogPropagation.beforeWriting = new Runnable() {
			public void run() {
				throw new OutOfMemoryError("test");
			}
		};
		try {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			org.junit.Assert.fail("there must be a message");
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		} finally {
			LogPropagation.beforeWriting = null;
		}
		// with memory again, first as it is, and then with fewer findings, as the window does it
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		assertRoot("the same findings", logs, algorithm);
		algorithm.reset();
		double[] few = { Math.log(.2f), Math.log(.3f), Math.log(.5f) };
		for (int i = 0; i < 3; i++) {
			node(algorithm, "R" + i).addFinding(0);
			for (int s = 0; s < 3; s++) {
				few[s] += Math.log((float) children[i][s]);
			}
		}
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		assertRoot("fewer findings", few, algorithm);
	}

	/**
	 * Findings that are made permanent go into the compiled tables, and the total starts again. The second pass wrote these
	 * tables, so later findings get an answer, and aren't refused because the permanent ones together were improbable.
	 */
	@Test
	public void findingsAfterPermanentOnesThatContradictEachOther() throws Exception {
		for (int each : new int[] { 15, 40 }) {
			double[][] children = new double[3 * each + 2][3];
			double[] logs = { Math.log(.2f), Math.log(.3f), Math.log(.5f) };
			for (int i = 0; i < children.length; i++) {
				for (int s = 0; s < 3; s++) {
					children[i][s] = s == (i < 3 * each ? i / each : 1) ? .98 : .01;	// the last two are for state 1
				}
			}
			JunctionTreeAlgorithm algorithm = compiledStar(new double[] { .2, .3, .5 }, children);
			java.util.Map<INode, List<Float>> permanent = new java.util.HashMap<INode, List<Float>>();
			for (int i = 0; i < 3 * each; i++) {
				permanent.put(node(algorithm, "R" + i), java.util.Arrays.asList(1f, 0f));
				for (int s = 0; s < 3; s++) {
					logs[s] += Math.log((float) children[i][s]);
				}
			}
			algorithm.setAsPermanentEvidence(permanent, false);
			for (int i = 3 * each; i < children.length; i++) {
				node(algorithm, "R" + i).addFinding(0);
				for (int s = 0; s < 3; s++) {
					logs[s] += Math.log((float) children[i][s]);
				}
				algorithm.propagate();
				JunctionTreeAlgorithm.checkEvidence(algorithm);
				assertRoot(each + " permanent findings for each state, then finding " + i, logs, algorithm);
			}
		}
	}
}
