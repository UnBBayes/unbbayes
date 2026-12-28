package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Evidence of one node can be replaced or taken back, and the likelihood evidence of the other nodes still counts (#3686).
 * The right numbers come from adding up all combinations of states, never from the junction tree.
 */
public class ReplacedLikelihoodEvidenceTest {

	/** Evidence of one node: a value for each state, or for each state and each state of the node it depends on. */
	private static final class Evidence {
		private final float[] values;
		private final int condition;

		private Evidence(int condition, float... values) {
			this.condition = condition;
			this.values = values;
		}
	}

	/** A network with its tables beside it, and the evidence that is in force. */
	private static final class Case {
		private final int[] states;
		private final int[][] parents;
		private final float[][] tables;
		private final ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		private final List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		private final JunctionTreeAlgorithm algorithm;
		private final Map<Integer, Evidence> evidence = new TreeMap<Integer, Evidence>();

		private Case(int[] states, int[][] parents, float[][] tables) throws Exception {
			this.states = states;
			this.parents = parents;
			this.tables = tables;
			for (int i = 0; i < states.length; i++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("N" + i);
				for (int state = 0; state < states[i]; state++) {
					node.appendState("s" + state);
				}
				node.getProbabilityFunction().addVariable(node);
				net.addNode(node);
				nodes.add(node);
				for (int parent : parents[i]) {
					net.addEdge(new Edge(nodes.get(parent), node));
				}
				for (int cell = 0; cell < tables[i].length; cell++) {
					node.getProbabilityFunction().setValue(cell, tables[i][cell]);
				}
			}
			algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
		}

		/** As the window's <i>Remove evidence</i> does, without the propagation. */
		private void takeBack(int node) {
			nodes.get(node).resetLikelihood();
			nodes.get(node).resetEvidence();
			algorithm.removeVirtualNodes(nodes.get(node));
			evidence.remove(node);
		}

		/** Likelihood evidence replaces what the node had, without taking it back first. */
		private void likelihood(int node, int condition, float... values) {
			evidence.put(node, new Evidence(condition, values.clone()));
			List<INode> given = condition < 0 ? null : Collections.<INode>singletonList(nodes.get(condition));
			nodes.get(node).addLikeliHood(values, given);
		}

		private void finding(int node, int state) {
			takeBack(node);
			float[] values = new float[states[node]];
			values[state] = 1;
			evidence.put(node, new Evidence(-1, values));
			nodes.get(node).addFinding(state);
		}

		/** @return false if the engine says that the evidence is impossible */
		private boolean propagate() {
			algorithm.propagate();
			try {
				JunctionTreeAlgorithm.checkEvidence(algorithm);
				return true;
			} catch (ImpossibleEvidenceException e) {
				return false;
			}
		}

		/** @return the probability of each state of each node, or null if the evidence is impossible */
		private double[][] addUpAllCombinations() {
			double[][] sums = new double[states.length][];
			int combinations = 1;
			for (int i = 0; i < states.length; i++) {
				sums[i] = new double[states[i]];
				combinations *= states[i];
			}
			double total = 0;
			int[] at = new int[states.length];
			for (int combination = 0; combination < combinations; combination++) {
				int rest = combination;
				for (int i = 0; i < at.length; i++) {
					at[i] = rest % states[i];
					rest /= states[i];
				}
				double weight = 1;
				for (int i = 0; i < at.length; i++) {
					int cell = at[i];
					int step = states[i];
					for (int parent : parents[i]) {
						cell += step * at[parent];
						step *= states[parent];
					}
					weight *= tables[i][cell];
					Evidence of = evidence.get(i);
					if (of != null) {
						weight *= of.values[at[i] + (of.condition < 0 ? 0 : states[i] * at[of.condition])];
					}
				}
				total += weight;
				for (int i = 0; i < at.length; i++) {
					sums[i][at[i]] += weight;
				}
			}
			if (total == 0) {
				return null;
			}
			for (double[] sum : sums) {
				for (int state = 0; state < sum.length; state++) {
					sum[state] /= total;
				}
			}
			return sums;
		}

		private void assertRight(String message) {
			double[][] right = addUpAllCombinations();
			assertEquals(message + ": there is an answer", right != null, propagate());
			for (int i = 0; right != null && i < right.length; i++) {
				for (int state = 0; state < right[i].length; state++) {
					assertEquals(message + ", N" + i + " state " + state, right[i][state], nodes.get(i).getMarginalAt(state), 2e-3);
				}
			}
		}
	}

	/** P(A = yes) = 0.6 and P(B = yes) = 0.6 if A = yes, else 0.8: the example of the issue. */
	private static Case example() throws Exception {
		return new Case(new int[] { 2, 2 }, new int[][] { {}, { 0 } },
				new float[][] { { 0.6f, 0.4f }, { 0.6f, 0.4f, 0.8f, 0.2f } });
	}

	@Test
	public void theOtherNodesEvidenceCountsAfterOneIsReplacedAndTakenBack() throws Exception {
		Case example = example();
		example.likelihood(0, -1, 0.4f, 0.2f);
		example.assertRight("evidence on A");
		example.likelihood(1, -1, 0.2f, 0.3f);
		example.assertRight("evidence on A and B");
		example.likelihood(0, -1, 0.3f, 0.6f);
		example.assertRight("A replaced");
		example.takeBack(0);
		example.assertRight("A taken back");
		// worked by hand: P(B = yes) = 0.68, so 0.68 * 0.2 / (0.68 * 0.2 + 0.32 * 0.3) = 0.586
		assertEquals(0.621, example.nodes.get(0).getMarginalAt(0), 5e-4);
		assertEquals(0.586, example.nodes.get(1).getMarginalAt(0), 5e-4);
	}

	@Test
	public void evidenceCountsAgainAfterTheEngineRefusedSome() throws Exception {
		Case example = new Case(new int[] { 2, 2 }, new int[][] { {}, { 0 } },
				new float[][] { { 0.3f, 0.7f }, { 1, 0, 0.4f, 0.6f } });
		example.likelihood(1, -1, 0.8f, 0.4f);
		example.assertRight("evidence on B");
		example.likelihood(0, -1, 0.5f, 0);
		example.assertRight("and on A");
		example.likelihood(1, -1, 0, 0.5f);
		assertFalse("B can't be 'no' when A is 'yes'", example.propagate());
		example.likelihood(1, -1, 0.8f, 0.4f);
		example.assertRight("B as before");
		assertEquals("A is still ruled to be 'yes'", 1, example.nodes.get(0).getMarginalAt(0), 1e-6);
	}

	/** The clique of (B given A) also holds A and is small, but A's own evidence must not hang on it. */
	@Test
	public void evidenceDoesNotHangOnTheEvidenceOfAnotherNode() throws Exception {
		Case chain = new Case(new int[] { 2, 2, 3, 3 }, new int[][] { {}, { 0 }, { 0, 1 }, { 0, 1 } },
				new float[][] { { 0.6f, 0.4f }, { 0.6f, 0.4f, 0.8f, 0.2f },
						{ 0.2f, 0.3f, 0.5f, 0.1f, 0.1f, 0.8f, 0.3f, 0.3f, 0.4f, 0.7f, 0.2f, 0.1f },
						{ 0.2f, 0.3f, 0.5f, 0.1f, 0.1f, 0.8f, 0.3f, 0.3f, 0.4f, 0.7f, 0.2f, 0.1f } });
		chain.likelihood(1, 0, 0.2f, 0.3f, 0.9f, 0.1f);
		chain.assertRight("B given A");
		chain.likelihood(0, -1, 0.4f, 0.2f);
		chain.assertRight("and A");
		chain.takeBack(1);
		chain.assertRight("only A");
	}

	/** With <i>Use soft evidence</i>, a node stays on its new probabilities when those of another node change or go (#3494). */
	@Test
	public void newProbabilitiesOfAnotherNodeCountAfterOneIsTakenBack() throws Exception {
		Case example = example();
		example.algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		example.nodes.get(0).addLikeliHood(new float[] { 0.3f, 0.7f });
		assertTrue(example.propagate());
		example.nodes.get(1).addLikeliHood(new float[] { 0.5f, 0.5f });
		assertTrue(example.propagate());
		assertEquals("B is where it was put", 0.5, example.nodes.get(1).getMarginalAt(0), 1e-4);
		example.nodes.get(0).addLikeliHood(new float[] { 0.8f, 0.2f });
		assertTrue(example.propagate());
		assertEquals("A is where it was put", 0.8, example.nodes.get(0).getMarginalAt(0), 1e-4);
		assertEquals("and B still is", 0.5, example.nodes.get(1).getMarginalAt(0), 1e-4);
		example.takeBack(0);
		// without evidence, A is 0.6 and B is 0.6 * 0.6 + 0.4 * 0.8 = 0.68, so B's likelihood is 0.5 / 0.68 to 0.5 / 0.32
		example.evidence.put(1, new Evidence(-1, 0.5f / 0.68f, 0.5f / 0.32f));
		example.assertRight("only B");
	}

	/**
	 * Evidence on A given B, when only a temporary clique holds both. The approximate tree of the incremental junction tree
	 * plug-in makes such cliques. A message says that there is no clique, and nothing of the attempt stays behind.
	 */
	@Test
	public void aTemporaryCliqueIsNoSubstituteForOneOfTheNetwork() throws Exception {
		Case apart = new Case(new int[] { 2, 2 }, new int[][] { {}, {} }, new float[][] { { 0.6f, 0.4f }, { 0.3f, 0.7f } });
		apart.propagate();
		ProbabilisticNode temporary = new ProbabilisticNode();
		temporary.setName("temporary");
		temporary.appendState("yes");
		Clique clique = new Clique();
		clique.getNodesList().addAll(Arrays.<Node>asList(temporary, apart.nodes.get(0), apart.nodes.get(1)));
		for (Node node : clique.getNodesList()) {
			clique.getProbabilityFunction().addVariable(node);
		}
		clique.setInternalIdentificator(100);
		JunctionTree tree = (JunctionTree) apart.net.getJunctionTree();
		Clique own = tree.getCliques().get(0);
		Separator separator = new Separator(own, clique);
		separator.setNodes(new ArrayList<Node>(own.getNodesList()));
		tree.getCliques().add(clique);
		tree.addSeparator(separator);
		separator.setInternalIdentificator(-100);
		apart.algorithm.getVirtualNodesToCliquesAndSeparatorsMap().put(temporary, Arrays.<IRandomVariable>asList(clique, separator));
		List<INode> both = Arrays.<INode>asList(apart.nodes.get(0), apart.nodes.get(1));
		assertEquals("the temporary clique holds both", 1, tree.getCliquesContainingAllNodes(both, 9).size());

		apart.nodes.get(0).addLikeliHood(new float[] { 0.2f, 0.3f, 0.9f, 0.1f }, Collections.<INode>singletonList(apart.nodes.get(1)));
		try {
			apart.algorithm.addVirtualNode(apart.net, both);
			fail("the evidence would be lost together with the temporary clique");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("N0") && e.getMessage().contains("N1"));
		}
		assertEquals("no node is left behind", 2, apart.net.getNodes().size());
	}

	/** The same message for two nodes that no clique holds, and the network can still be used after it. */
	@Test
	public void theNetworkWorksAfterEvidenceThatHasNoClique() throws Exception {
		Case apart = new Case(new int[] { 2, 2 }, new int[][] { {}, {} }, new float[][] { { 0.6f, 0.4f }, { 0.3f, 0.7f } });
		apart.likelihood(0, 1, 0.2f, 0.3f, 0.9f, 0.1f);
		try {
			apart.propagate();
			fail("no clique holds both nodes");
		} catch (RuntimeException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("N0") && e.getMessage().contains("N1"));
		}
		apart.takeBack(0);
		apart.likelihood(1, -1, 0.5f, 0.1f);
		apart.assertRight("other evidence");
	}

	/** Also networks in several parts, zeros in the tables, and evidence that is refused on the way. */
	@Test
	public void randomSequencesAgreeWithAddingUpAllCombinations() throws Exception {
		int refused = 0;
		int conditional = 0;
		for (int seed = 0; seed < 1500; seed++) {
			Random random = new Random(seed * 0x9E3779B97F4A7C15L);
			Case each = randomCase(random);
			int cliques = each.net.getJunctionTree().getCliques().size();
			int separators = each.net.getJunctionTree().getSeparators().size();
			for (int step = 0; step < 12; step++) {
				int node = random.nextInt(each.states.length);
				int kind = random.nextInt(6);
				if (each.evidence.containsKey(node) && kind < 2) {
					each.takeBack(node);
				} else if (kind == 2) {
					each.finding(node, random.nextInt(each.states[node]));
				} else {
					int condition = kind == 3 && each.parents[node].length > 0 ? each.parents[node][0] : -1;
					float[] values = new float[each.states[node] * (condition < 0 ? 1 : each.states[condition])];
					for (int i = 0; i < values.length; i++) {
						values[i] = (1 + random.nextInt(9)) / 10f;
					}
					each.likelihood(node, condition, values);
					conditional += condition < 0 ? 0 : 1;
				}
				each.assertRight("network " + seed + ", step " + step);
				refused += each.addUpAllCombinations() == null ? 1 : 0;
				assertNumbersAreUnique(each);
			}
			for (int node = 0; node < each.states.length; node++) {
				each.takeBack(node);
			}
			assertEquals("nothing temporary is left", cliques, each.net.getJunctionTree().getCliques().size());
			assertEquals("nothing temporary is left", separators, each.net.getJunctionTree().getSeparators().size());
		}
		assertTrue("the sequences also go through refused evidence", refused > 100);
		assertTrue("and through evidence that depends on another node", conditional > 100);
	}

	private static void assertNumbersAreUnique(Case each) {
		Set<Integer> numbers = new HashSet<Integer>();
		for (Clique clique : each.net.getJunctionTree().getCliques()) {
			assertTrue("a clique's number is its own", numbers.add(clique.getInternalIdentificator()));
		}
		for (Separator separator : each.net.getJunctionTree().getSeparators()) {
			assertTrue("a separator's number is its own", numbers.add(separator.getInternalIdentificator()));
		}
	}

	private static Case randomCase(Random random) throws Exception {
		int size = 2 + random.nextInt(4);
		int[] states = new int[size];
		int[][] parents = new int[size][];
		float[][] tables = new float[size][];
		boolean zeros = random.nextBoolean();
		for (int i = 0; i < size; i++) {
			states[i] = 2 + random.nextInt(2);
			int cells = states[i];
			int[] of = new int[2];
			int count = 0;
			for (int parent = 0; parent < i && count < 2; parent++) {
				if (random.nextInt(5) < 2) {
					of[count++] = parent;
					cells *= states[parent];
				}
			}
			parents[i] = Arrays.copyOf(of, count);
			tables[i] = new float[cells];
			for (int column = 0; column < cells; column += states[i]) {
				float sum = 0;
				for (int state = 0; state < states[i]; state++) {
					boolean zero = zeros && random.nextInt(4) == 0 && (state < states[i] - 1 || sum > 0);
					tables[i][column + state] = zero ? 0 : 1 + random.nextInt(9);
					sum += tables[i][column + state];
				}
				for (int state = 0; state < states[i]; state++) {
					tables[i][column + state] /= sum;
				}
			}
		}
		return new Case(states, parents, tables);
	}
}
