package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CancellationException;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Maximum a posteriori over some of the nodes (issue #3105), compared with a direct sum over all combinations of states.
 */
public class MapOverSomeNodesTest {

	private static final int NETWORKS = 1500;

	private static class Sample {
		final ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		final List<ProbabilisticNode> nodes = new ArrayList<>();
		final List<List<Integer>> parents = new ArrayList<>();
		final List<float[]> tables = new ArrayList<>();
		/** For each node, the factor of each state that its finding gives. */
		final List<double[]> findings = new ArrayList<>();
		/** True if the node is checked. */
		final List<Boolean> selected = new ArrayList<>();

		Sample(int seed) throws Exception {
			Random random = new Random(seed);
			int count = 2 + random.nextInt(6);
			boolean isWithTies = random.nextInt(5) == 0, isWithZeros = random.nextInt(4) == 0;
			for (int n = 0; n < count; n++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("N" + n);
				int states = 2 + random.nextInt(2), columns = 1;
				for (int s = 0; s < states; s++) {
					node.appendState("s" + s);
				}
				PotentialTable cpt = node.getProbabilityFunction();
				cpt.addVariable(node);
				net.addNode(node);
				List<Integer> parentsOfNode = new ArrayList<>();
				for (int p = Math.max(0, n - 4); p < n; p++) {
					if (parentsOfNode.size() < 3 && random.nextInt(5) < 2) {
						parentsOfNode.add(p);
						columns *= nodes.get(p).getStatesSize();
						net.addEdge(new Edge(nodes.get(p), node));
					}
				}
				float[] table = new float[states * columns];
				for (int c = 0; c < table.length; c += states) {
					float sum = 0;
					for (int s = 0; s < states; s++) {
						float value = isWithTies ? 1 + random.nextInt(2)
								: isWithZeros && s > 0 && random.nextBoolean() ? 0 : 1 + random.nextInt(97);
						table[c + s] = value;
						sum += value;
					}
					for (int s = 0; s < states; s++) {
						table[c + s] /= sum;
						cpt.setValue(c + s, table[c + s]);
					}
				}
				double[] all = new double[states];
				java.util.Arrays.fill(all, 1);
				nodes.add(node);
				parents.add(parentsOfNode);
				tables.add(table);
				findings.add(all);
				selected.add(random.nextBoolean());
			}
			int first = random.nextInt(count);
			selected.set(first, true); // at least one is checked, and at least one isn't
			selected.set((first + 1) % count, false);
		}

		/** Enters up to two findings of any kind, on any node. */
		void find(Random random) {
			for (int f = random.nextInt(3); f > 0; f--) {
				int n = random.nextInt(nodes.size());
				double[] factors = findings.get(n);
				if (java.util.Arrays.stream(factors).anyMatch(value -> value != 1)) {
					continue; // a second finding would replace the first one
				}
				int state = random.nextInt(factors.length), kind = random.nextInt(3);
				if (kind == 0) {
					nodes.get(n).addFinding(state);
					for (int s = 0; s < factors.length; s++) {
						factors[s] = s == state ? 1 : 0;
					}
				} else if (kind == 1) {
					nodes.get(n).addFinding(state, true);
					factors[state] = 0;
				} else {
					float[] likelihood = new float[factors.length];
					for (int s = 0; s < factors.length; s++) {
						likelihood[s] = .1f + .8f * random.nextFloat();
						factors[s] = likelihood[s];
					}
					nodes.get(n).addLikeliHood(likelihood);
				}
			}
		}

		private int size() {
			int size = 1;
			for (double[] states : findings) {
				size *= states.length;
			}
			return size;
		}

		private int[] states(int combination) {
			int[] states = new int[nodes.size()];
			for (int n = 0; n < states.length; n++) {
				states[n] = combination % findings.get(n).length;
				combination /= findings.get(n).length;
			}
			return states;
		}

		/** The number of the combination of the checked nodes' states: the others count as their first state. */
		private int checkedOnly(int[] states) {
			int number = 0, step = 1;
			for (int n = 0; n < states.length; n++) {
				number += selected.get(n) ? step * states[n] : 0;
				step *= findings.get(n).length;
			}
			return number;
		}

		/** The state's own probability, given the findings. */
		double ordinary(int node, int state) {
			double with = 0, all = 0;
			for (int c = 0; c < size(); c++) {
				int[] states = states(c);
				double product = 1;
				for (int n = 0; n < states.length; n++) {
					int cell = states[n], step = findings.get(n).length;
					for (int p : parents.get(n)) {
						cell += step * states[p];
						step *= findings.get(p).length;
					}
					product *= tables.get(n)[cell] * findings.get(n)[states[n]];
				}
				all += product;
				with += states[node] == state ? product : 0;
			}
			return with / all;
		}

		/** For each combination of the checked nodes, the sum of the probabilities over all the others. */
		double[] sums(boolean isWithFindings) {
			double[] sums = new double[size()];
			for (int c = 0; c < sums.length; c++) {
				int[] states = states(c);
				double product = 1;
				for (int n = 0; n < states.length; n++) {
					int cell = states[n], step = findings.get(n).length;
					for (int p : parents.get(n)) {
						cell += step * states[p];
						step *= findings.get(p).length;
					}
					product *= tables.get(n)[cell] * (isWithFindings ? findings.get(n)[states[n]] : 1);
				}
				sums[checkedOnly(states)] += product;
			}
			return sums;
		}
	}

	private static void check(int seed, Sample sample, JunctionTreeMAPAlgorithm algorithm) {
		double[] sums = sample.sums(true);
		double best = 0, all = 0;
		for (double sum : sums) {
			best = Math.max(best, sum);
			all += sum;
		}
		if (best == 0) {
			return; // the findings can't all be true
		}
		for (int n = 0; n < sample.nodes.size(); n++) {
			for (int s = 0; s < sample.findings.get(n).length; s++) {
				double expected = 0;
				for (int c = 0; c < sums.length; c++) {
					if (sample.selected.get(n) && sample.states(c)[n] == s) {
						expected = Math.max(expected, sums[c] / best);
					}
				}
				if (!sample.selected.get(n)) {
					expected = sample.ordinary(n, s);
				}
				assertEquals("network " + seed + ", node " + n + ", state " + s, expected,
						sample.nodes.get(n).getMarginalAt(s), 1e-4);
			}
		}
		Map<INode, Integer> named = ((IExplanationJunctionTree) sample.net.getJunctionTree())
				.calculateExplanation(sample.net, algorithm).get(0);
		int[] states = new int[sample.nodes.size()];
		for (int n = 0; n < states.length; n++) {
			assertEquals("network " + seed + ", node " + n + " in the explanation", sample.selected.get(n),
					named.containsKey(sample.nodes.get(n)));
			states[n] = sample.selected.get(n) ? named.get(sample.nodes.get(n)) : 0;
		}
		assertEquals("network " + seed + ", the named combination", 1, sums[sample.checkedOnly(states)] / best, 1e-4);
	}

	private static JunctionTreeMAPAlgorithm compile(Sample sample) throws Exception {
		JunctionTreeMAPAlgorithm algorithm = new JunctionTreeMAPAlgorithm(sample.net);
		List<INode> ignored = new ArrayList<>();
		for (int n = 0; n < sample.nodes.size(); n++) {
			if (!sample.selected.get(n)) {
				ignored.add(sample.nodes.get(n));
			}
		}
		algorithm.getNodesToIgnore().clear();
		algorithm.getNodesToIgnore().addAll(ignored);
		algorithm.run();
		return algorithm;
	}

	@Test
	public void someNodesAgainstADirectSum() throws Exception {
		StringBuilder wrong = new StringBuilder();
		int count = 0;
		for (int seed = 0; seed < NETWORKS; seed++) {
			Sample sample = new Sample(seed);
			JunctionTreeMAPAlgorithm algorithm = compile(sample);
			sample.find(new Random(seed + 1000000));
			algorithm.propagate();
			try {
				check(seed, sample, algorithm);
			} catch (AssertionError e) {
				wrong.append(count++ < 3 ? "\n" + e.getMessage() : "");
			}
		}
		algorithmReset();
		assertEquals(count + " of " + NETWORKS + " wrong." + wrong, 0, count);
	}

	/** The builder is shared: the other tests must not get nodes to ignore from here. */
	private static void algorithmReset() {
		new JunctionTreeMAPAlgorithm().getNodesToIgnore().clear();
	}

	/** A class with many features, and the class isn't checked: the sum over it joins all the features. */
	private static Sample manyFeatures(int features) throws Exception {
		Sample sample = new Sample(0);
		ProbabilisticNetwork net = sample.net;
		for (Node node : new ArrayList<>(net.getNodes())) {
			net.removeNode(node);
		}
		sample.nodes.clear();
		ProbabilisticNode root = binary(net, "C", null);
		sample.nodes.add(root);
		for (int f = 0; f < features; f++) {
			sample.nodes.add(binary(net, "F" + f, root));
		}
		return sample;
	}

	private static ProbabilisticNode binary(ProbabilisticNetwork net, String name, ProbabilisticNode parent) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		if (parent != null) {
			net.addEdge(new Edge(parent, node));
		}
		float[] values = parent == null ? new float[] { .3f, .7f } : new float[] { .9f, .1f, .2f, .8f };
		for (int c = 0; c < values.length; c++) {
			node.getProbabilityFunction().setValue(c, values[c]);
		}
		return node;
	}

	private static JunctionTreeMAPAlgorithm compileWithoutTheClass(Sample sample) throws Exception {
		JunctionTreeMAPAlgorithm algorithm = new JunctionTreeMAPAlgorithm(sample.net);
		algorithm.getNodesToIgnore().clear();
		algorithm.getNodesToIgnore().add(sample.nodes.get(0));
		algorithm.run();
		return algorithm;
	}

	@Test
	public void observedNodesDoNotMakeTheTablesLarge() throws Exception {
		Sample sample = manyFeatures(23);
		JunctionTreeMAPAlgorithm algorithm = compileWithoutTheClass(sample);
		for (int f = 1; f < sample.nodes.size(); f++) {
			sample.nodes.get(f).addFinding(f % 2);
		}
		algorithm.propagate();
		double yes = .3, no = .7;
		for (int f = 1; f < sample.nodes.size(); f++) {
			yes *= f % 2 == 0 ? .9 : .1;
			no *= f % 2 == 0 ? .2 : .8;
		}
		assertEquals(yes / (yes + no), sample.nodes.get(0).getMarginalAt(0), 1e-4);
		assertEquals(1, sample.nodes.get(1).getMarginalAt(1), 0);
		algorithmReset();
	}

	@Test
	public void aCalculationThatIsTooLargeLeavesTheProbabilitiesAsTheyWere() throws Exception {
		Sample sample = manyFeatures(23);
		JunctionTreeMAPAlgorithm algorithm = compileWithoutTheClass(sample);
		float[] before = new float[sample.nodes.size()];
		for (int n = 0; n < before.length; n++) {
			before[n] = sample.nodes.get(n).getMarginalAt(0);
		}
		try {
			algorithm.propagate();
			org.junit.Assert.fail("the sum over the class joins 23 features");
		} catch (IllegalStateException e) {
			assertEquals(LPEText.get("mapTooLarge"), e.getMessage());
		}
		for (int n = 0; n < before.length; n++) {
			assertEquals("node " + n, before[n], sample.nodes.get(n).getMarginalAt(0), 0);
		}
		algorithmReset();
	}

	/** <i>Cancel</i> (#4649): whenever it comes, the probabilities are as before, and the next propagation is right. */
	@Test
	public void aCanceledCalculationLeavesTheProbabilitiesAsTheyWere() throws Exception {
		Sample sample = manyFeatures(6);
		JunctionTreeMAPAlgorithm algorithm = compileWithoutTheClass(sample);
		assertTrue("such a calculation can take long", algorithm.isPropagationLong());
		float[] before = firstStates(sample);
		sample.nodes.get(1).addFinding(0);
		float[] entered = firstStates(sample); // a finding writes 100% into its node
		int canceled = 0;
		for (int looks = 0;; looks++) { // Cancel comes at the first look, at the second, and so on
			int[] left = { looks };
			algorithm.setFitCanceled(() -> left[0]-- <= 0);
			try {
				algorithm.propagate();
				break; // it was done before the Cancel
			} catch (CancellationException e) {
				canceled++;
			}
			float[] now = firstStates(sample);
			for (int n = 0; n < before.length; n++) {
				assertTrue("node " + n + " after " + looks, now[n] == before[n] || now[n] == entered[n]);
			}
		}
		assertTrue("canceled " + canceled + " times", canceled > 5);
		algorithm.setFitCanceled(null);
		double yes = .3 * .9, no = .7 * .2;
		assertEquals(yes / (yes + no), sample.nodes.get(0).getMarginalAt(0), 1e-4);
		algorithmReset();
		assertFalse("nothing is summed out", new JunctionTreeMAPAlgorithm().isPropagationLong());
	}

	private static float[] firstStates(Sample sample) {
		float[] ret = new float[sample.nodes.size()];
		for (int n = 0; n < ret.length; n++) {
			ret[n] = ((TreeVariable) sample.nodes.get(n)).getMarginalAt(0);
		}
		return ret;
	}

	/** The five sets of the issue on asia.net with X-ray = yes, against a sum over all 256 combinations. */
	@Test
	public void theSetsOfTheIssue() throws Exception {
		for (String names : new String[] { "L", "S L B", "T L B", "S L", "A S T L B" }) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File("../../examples/bn/net/asia.net"));
			List<Node> nodes = net.getNodes();
			JunctionTreeMAPAlgorithm algorithm = new JunctionTreeMAPAlgorithm(net);
			algorithm.getNodesToIgnore().clear();
			for (Node node : nodes) {
				if (!java.util.Arrays.asList(names.split(" ")).contains(node.getName())) {
					algorithm.getNodesToIgnore().add(node);
				}
			}
			algorithm.run();
			((TreeVariable) net.getNode("X")).addFinding(0);
			Map<String, Double> sums = new java.util.HashMap<>();
			double best = 0;
			int x = nodes.indexOf(net.getNode("X"));
			for (int c = 0; c < 1 << nodes.size(); c++) {
				if ((c >> x & 1) != 0) {
					continue;
				}
				double product = 1;
				String checked = "";
				for (int n = 0; n < nodes.size(); n++) {
					PotentialTable table = ((ProbabilisticNode) nodes.get(n)).getProbabilityFunction();
					int cell = 0;
					for (int v = 0, step = 1; v < table.getVariablesSize(); v++, step *= 2) {
						cell += step * (c >> nodes.indexOf(table.getVariableAt(v)) & 1);
					}
					product *= table.getValue(cell);
					checked += algorithm.getNodesToIgnore().contains(nodes.get(n)) ? "-" : c >> n & 1;
				}
				sums.merge(checked, product, Double::sum);
				best = Math.max(best, sums.get(checked));
			}
			algorithm.propagate();

			Map<INode, Integer> named = ((IExplanationJunctionTree) net.getJunctionTree()).calculateExplanation(net, algorithm)
					.get(0);
			String states = "";
			for (Node node : nodes) {
				states += named.containsKey(node) ? String.valueOf(named.get(node)) : "-";
			}
			assertEquals(names, 1, sums.get(states) / best, 1e-5);
		}
		algorithmReset();
	}

	/** The status line of the window, and {@code PET()} for a program: the probability of the named states. */
	@Test
	public void theProbabilityOfTheNamedStates() throws Exception {
		for (int seed = 0; seed < 300; seed++) {
			Sample sample = new Sample(seed);
			JunctionTreeMAPAlgorithm algorithm = compile(sample);
			algorithm.setToCalculateProbOfNonMPE(false);
			int n = sample.selected.indexOf(Boolean.FALSE);
			boolean isNot = seed % 2 == 1; // "not this state" leaves the other states possible
			sample.nodes.get(n).addFinding(0, isNot); // a finding on a node that isn't checked
			for (int state = 0; state < sample.findings.get(n).length; state++) {
				sample.findings.get(n)[state] = (state == 0) != isNot ? 1 : 0;
			}
			double best = 0;
			for (double sum : sample.sums(true)) {
				best = Math.max(best, sum);
			}
			if (best == 0) {
				continue;
			}
			algorithm.propagate();
			assertEquals("network " + seed, 1, sample.net.PET() / best, 1e-3);
			TreeVariable found = sample.nodes.get(n);
			assertEquals("network " + seed + ", the finding stays as entered", isNot, found.isNegativeFinding());
			assertEquals("network " + seed, 0, found.getEvidence());
		}
		algorithmReset();
	}
}
