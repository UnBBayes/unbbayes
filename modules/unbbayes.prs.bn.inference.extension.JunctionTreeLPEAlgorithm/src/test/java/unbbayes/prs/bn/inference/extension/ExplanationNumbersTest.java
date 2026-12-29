package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The numbers that the least and the most probable explanation show on the nodes (issue #4333), compared with all
 * combinations of states: the explanation's states have 100%, another state has how its best combination compares, and a
 * state that is not possible has 0%.
 */
public class ExplanationNumbersTest {

	/** The kinds of networks and findings; each gets {@link #NETWORKS} random networks. */
	private enum Situation {
		NO_FINDING, FINDING, NOT_THIS_STATE, UNCERTAIN, ZEROS, VERY_SMALL, TIES
	}

	private static final int NETWORKS = 300;

	/** A random network, with what is needed to go through all of its combinations. */
	private static class Sample {
		final ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		final List<ProbabilisticNode> nodes = new ArrayList<>();
		final List<List<Integer>> parents = new ArrayList<>();
		final List<float[]> tables = new ArrayList<>();
		/** For each node, the factor of each state that its finding gives. */
		final List<double[]> findings = new ArrayList<>();

		void add(int states, List<Integer> parentsOfNode, float[] table) throws Exception {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + nodes.size());
			double[] all = new double[states];
			for (int s = 0; s < states; s++) {
				node.appendState("s" + s);
				all[s] = 1;
			}
			PotentialTable cpt = node.getProbabilityFunction();
			cpt.addVariable(node);
			net.addNode(node);
			for (int p : parentsOfNode) {
				net.addEdge(new Edge(nodes.get(p), node));
			}
			for (int c = 0; c < table.length; c++) {
				cpt.setValue(c, table[c]);
			}
			nodes.add(node);
			parents.add(parentsOfNode);
			tables.add(table);
			findings.add(all);
		}

		double probability(int[] states) {
			double product = 1;
			for (int n = 0; n < states.length; n++) {
				int cell = states[n], step = findings.get(n).length;
				for (int p : parents.get(n)) {
					cell += step * states[p];
					step *= findings.get(p).length;
				}
				product *= tables.get(n)[cell] * findings.get(n)[states[n]];
			}
			return product;
		}

		/** For each state of each node, the probability of the least or most probable combination that has it; 0 if none can. */
		double[][] best(boolean least) {
			double[][] best = new double[nodes.size()][];
			int count = 1;
			for (int n = 0; n < best.length; n++) {
				best[n] = new double[findings.get(n).length];
				count *= best[n].length;
			}
			int[] states = new int[best.length];
			for (int c = 0; c < count; c++) {
				int rest = c;
				for (int n = 0; n < states.length; n++) {
					states[n] = rest % best[n].length;
					rest /= best[n].length;
				}
				double p = probability(states);
				for (int n = 0; p > 0 && n < states.length; n++) {
					double old = best[n][states[n]];
					best[n][states[n]] = old == 0 ? p : least ? Math.min(old, p) : Math.max(old, p);
				}
			}
			return best;
		}
	}

	private static Sample random(Situation situation, int seed) throws Exception {
		Random random = new Random(seed * 31L + situation.ordinal());
		Sample sample = new Sample();
		int count = 1 + random.nextInt(6);
		for (int n = 0; n < count; n++) {
			int states = 2 + random.nextInt(2), columns = 1;
			List<Integer> parents = new ArrayList<>();
			for (int p = Math.max(0, n - 3); p < n; p++) {
				if (parents.size() < 2 && random.nextBoolean()) {
					parents.add(p);
					columns *= sample.findings.get(p).length;
				}
			}
			float[] table = new float[states * columns];
			for (int c = 0; c < table.length; c += states) {
				float sum = 0;
				for (int s = 0; s < states; s++) {
					float value = 1 + random.nextInt(97);
					if (situation == Situation.TIES) {
						value = 1 + random.nextInt(2);
					} else if (situation == Situation.VERY_SMALL && s > 0 && random.nextInt(3) == 0) {
						value = (float) Math.pow(10, -3 - 3 * random.nextDouble());
					} else if (situation == Situation.ZEROS && s > 0 && random.nextInt(2) == 0) {
						value = 0;
					}
					table[c + s] = value;
					sum += value;
				}
				for (int s = 0; s < states; s++) {
					table[c + s] /= sum;
				}
			}
			sample.add(states, parents, table);
		}
		return sample;
	}

	/** Enters one finding of the situation's kind. */
	private static void find(Sample sample, Situation situation, Random random) {
		int n = random.nextInt(sample.nodes.size());
		ProbabilisticNode node = sample.nodes.get(n);
		double[] factors = sample.findings.get(n);
		int state = random.nextInt(factors.length);
		if (situation == Situation.FINDING) {
			node.addFinding(state);
			for (int s = 0; s < factors.length; s++) {
				factors[s] = s == state ? 1 : 0;
			}
		} else if (situation == Situation.NOT_THIS_STATE) {
			node.addFinding(state, true);
			factors[state] = 0;
		} else if (situation == Situation.UNCERTAIN) {
			float[] likelihood = new float[factors.length];
			for (int s = 0; s < factors.length; s++) {
				likelihood[s] = .1f + .8f * random.nextFloat();
				factors[s] = likelihood[s];
			}
			node.addLikeliHood(likelihood);
		}
	}

	/** What the nodes have to show, and that the least probable combination is named and marked. */
	private static void check(Situation situation, int seed, Sample sample, JunctionTreeMAPAlgorithm algorithm, boolean least) {
		String where = situation + " " + seed;
		double[][] best = sample.best(least);
		double overall = 0;
		for (double p : best[0]) {
			if (p > 0 && (overall == 0 || (least ? p < overall : p > overall))) {
				overall = p;
			}
		}
		for (int n = 0; n < best.length; n++) {
			for (int s = 0; s < best[n].length; s++) {
				double expected = best[n][s] == 0 ? 0 : least ? overall / best[n][s] : best[n][s] / overall;
				assertEquals(where + ", node " + n + ", state " + s, expected, sample.nodes.get(n).getMarginalAt(s), 1e-4);
			}
		}
		Map<INode, Integer> named = ((IExplanationJunctionTree) sample.net.getJunctionTree())
				.calculateExplanation(sample.net, algorithm).get(0);
		int[] states = new int[best.length];
		for (int n = 0; n < states.length; n++) {
			states[n] = named.get(sample.nodes.get(n));
			assertEquals(where + ", node " + n + ", the named state", 1, sample.nodes.get(n).getMarginalAt(states[n]), 1e-5);
		}
		// one combination, not states of two that tie (#4429)
		assertEquals(where + ", the named combination", 1, sample.probability(states) / overall, 1e-4);
		if (situation != Situation.UNCERTAIN) { // the status line leaves the likelihood out
			assertEquals(where + ", the probability in the status line", 1, sample.net.PET() / overall, 1e-3);
		}
	}

	/** The same without the numbers of other states, as a Java program can ask for: the combination is entered as findings. */
	private static void checkEntered(Situation situation, int seed, boolean least) throws Exception {
		Sample sample = random(situation, seed);
		JunctionTreeMAPAlgorithm algorithm = algorithm(sample, least);
		algorithm.setToCalculateProbOfNonMPE(false);
		algorithm.run();
		find(sample, situation, new Random(seed));
		algorithm.propagate();
		double[][] best = sample.best(least);
		double overall = 0;
		for (double p : best[0]) {
			if (p > 0 && (overall == 0 || (least ? p < overall : p > overall))) {
				overall = p;
			}
		}
		int[] states = new int[best.length];
		for (int n = 0; n < states.length; n++) {
			states[n] = sample.nodes.get(n).getEvidence();
			assertEquals(situation + " " + seed + ", node " + n + ", entered", 1, sample.nodes.get(n).getMarginalAt(states[n]), 1e-5);
		}
		assertEquals(situation + " " + seed + ", the entered combination", 1, sample.probability(states) / overall, 1e-4);
	}

	private static JunctionTreeMAPAlgorithm algorithm(Sample sample, boolean least) {
		return least ? new JunctionTreeLPEAlgorithm(sample.net) : new JunctionTreeMAPAlgorithm(sample.net);
	}

	private static void compare(boolean least) throws Exception {
		StringBuilder wrong = new StringBuilder();
		int all = 0;
		for (Situation situation : Situation.values()) {
			int count = 0;
			String first = "";
			for (int seed = 0; seed < NETWORKS; seed++) {
				Sample sample = random(situation, seed);
				JunctionTreeMAPAlgorithm algorithm = algorithm(sample, least);
				algorithm.run();
				find(sample, situation, new Random(seed));
				algorithm.propagate();
				try {
					check(situation, seed, sample, algorithm, least);
					checkEntered(situation, seed, least);
				} catch (AssertionError e) {
					first = count++ == 0 ? e.getMessage() : first;
				}
			}
			all += count;
			wrong.append("\n").append(situation).append(": ").append(count).append(" of ").append(NETWORKS).append(" wrong. ")
					.append(first);
		}
		assertEquals(wrong.toString(), 0, all);
	}

	@Test
	public void leastProbableAgainstAllCombinations() throws Exception {
		compare(true);
	}

	@Test
	public void mostProbableAgainstAllCombinations() throws Exception {
		compare(false);
	}

	/** A decision with a chance node under it, compiled with the least probable explanation. */
	private static void compileAnInfluenceDiagram() throws Exception {
		Sample sample = new Sample();
		sample.add(2, new ArrayList<>(), new float[] { .3f, .7f });
		DecisionNode decision = new DecisionNode();
		decision.setName("D");
		decision.appendState("yes");
		decision.appendState("no");
		sample.net.addNode(decision);
		sample.net.addEdge(new Edge(decision, sample.nodes.get(0)));
		new JunctionTreeLPEAlgorithm(sample.net).run();
	}

	/** The tree of the influence diagram stayed for every network after it, and propagating failed (#4442). */
	@Test
	public void afterAnInfluenceDiagram() throws Exception {
		compileAnInfluenceDiagram();
		compare(true);
	}

	@Test
	public void aNetworkWhoseDecisionWasDeleted() throws Exception {
		Sample sample = random(Situation.FINDING, 1);
		DecisionNode decision = new DecisionNode();
		decision.setName("D");
		decision.appendState("yes");
		sample.net.addNode(decision);
		sample.net.removeNode(decision);
		JunctionTreeMAPAlgorithm algorithm = algorithm(sample, true);
		algorithm.run();
		find(sample, Situation.FINDING, new Random(1));
		algorithm.propagate();
		check(Situation.FINDING, 1, sample, algorithm, true);
	}

	/** One node without arcs, as in the issue, after both explanations: the least probable first. */
	private static float[][] oneNode(int excluded, float... table) throws Exception {
		float[][] shown = new float[2][table.length];
		for (int which = 0; which < 2; which++) {
			Sample sample = new Sample();
			sample.add(table.length, new ArrayList<>(), table);
			JunctionTreeMAPAlgorithm algorithm = which == 0 ? new JunctionTreeLPEAlgorithm(sample.net)
					: new JunctionTreeMAPAlgorithm(sample.net);
			algorithm.run();
			if (excluded >= 0) {
				sample.nodes.get(0).addFinding(excluded, true);
			}
			algorithm.propagate();
			for (int s = 0; s < table.length; s++) {
				shown[which][s] = sample.nodes.get(0).getMarginalAt(s);
			}
		}
		return shown;
	}

	@Test
	public void theExcludedStateIsNotMarked() throws Exception {
		float[][] shown = oneNode(0, .2f, .3f, .5f);
		assertArrayEquals("least probable", new float[] { 0, 1, .6f }, shown[0], 1e-6f);
		assertArrayEquals("most probable", new float[] { 0, .6f, 1 }, shown[1], 1e-6f);
	}

	@Test
	public void verySmallProbabilitiesAreToldApart() throws Exception {
		float[][] shown = oneNode(-1, 1e-8f, 2e-8f, 1);
		assertArrayEquals("least probable", new float[] { 1, .5f, 1e-8f }, shown[0], 1e-6f);
		assertArrayEquals("most probable", new float[] { 1e-8f, 2e-8f, 1 }, shown[1], 1e-6f);
	}

	@Test
	public void theOnlyPossibleStateHasANumber() throws Exception {
		for (float[] shown : oneNode(-1, 1, 0)) {
			assertArrayEquals(new float[] { 1, 0 }, shown, 0);
		}
	}

	@Test
	public void statesThatTieAreAllMarked() throws Exception {
		float[][] shown = oneNode(-1, .25f, .25f, .5f);
		assertArrayEquals("least probable", new float[] { 1, 1, .5f }, shown[0], 1e-6f);
		assertTrue("most probable", shown[1][2] == 1 && shown[1][0] < 1);
	}
}
