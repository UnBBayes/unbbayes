package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Findings that can't all be true get a message, not zeros and strengths made of them (issue #4239). */
public class ContradictingFindingsTest {

	private static final int YES = 0;
	private static final int NO = 1;

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, float[] cells, Node... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		net.addNode(node);
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < cells.length; i++) {
			table.setValue(i, cells[i]);
		}
		return node;
	}

	/** The network of the issue: A and B always equal X, and C follows A. */
	private static ProbabilisticNetwork copies() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("copies");
		Node x = node(net, "X", new float[] { .3f, .7f });
		Node a = node(net, "A", new float[] { 1, 0, 0, 1 }, x);
		node(net, "B", new float[] { 1, 0, 0, 1 }, x);
		node(net, "C", new float[] { .9f, .1f, .2f, .8f }, a);
		return net;
	}

	private static void find(ProbabilisticNetwork net, String name, int state) {
		((ProbabilisticNode) net.getNode(name)).addFinding(state);
	}

	/** What the network window does. */
	private static void calculate(IInferenceAlgorithm algorithm) {
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
	}

	private static void compile(IInferenceAlgorithm algorithm, ProbabilisticNetwork net) {
		algorithm.setNetwork(net);
		algorithm.run();
	}

	private static float[] beliefs(ProbabilisticNetwork net) {
		float[] all = new float[2 * net.getNodeCount()];
		for (int i = 0; i < all.length; i++) {
			all[i] = ((ProbabilisticNode) net.getNodeAt(i / 2)).getMarginalAt(i % 2);
		}
		return all;
	}

	/** Contradicting findings get a message; without one of them, the numbers are those of a fresh network. */
	private static void check(IInferenceAlgorithm algorithm, IInferenceAlgorithm fresh) throws Exception {
		ProbabilisticNetwork net = copies();
		compile(algorithm, net);
		find(net, "A", YES);
		calculate(algorithm); // no exception
		algorithm.reset();
		find(net, "A", YES);
		find(net, "B", NO);
		try {
			calculate(algorithm);
			fail("no message");
		} catch (ImpossibleEvidenceException e) {
			assertFalse(e.isTooImprobable());
			assertNotNull(e.getMessage());
		}
		ProbabilisticNode x = (ProbabilisticNode) net.getNode("X");
		assertTrue("zeros are shown", x.getMarginalAt(YES) > 0 && x.getMarginalAt(NO) > 0);
		assertEquals("the findings stay", YES, ((ProbabilisticNode) net.getNode("A")).getEvidence());
		assertEquals("the findings stay", NO, ((ProbabilisticNode) net.getNode("B")).getEvidence());
		if (algorithm instanceof IEdgeStrengthAlgorithm) {
			for (Edge edge : net.getEdges()) {
				assertNull("" + edge, ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge));
			}
		}

		algorithm.reset();
		find(net, "B", NO);
		calculate(algorithm);
		ProbabilisticNetwork other = copies();
		compile(fresh, other);
		find(other, "B", NO);
		calculate(fresh);
		org.junit.Assert.assertArrayEquals(beliefs(other), beliefs(net), 1e-5f);
		if (algorithm instanceof IEdgeStrengthAlgorithm) {
			int strengths = 0;
			for (Edge edge : net.getEdges()) {
				Edge same = other.getEdge(other.getNode(edge.getOriginNode().getName()), other.getNode(edge.getDestinationNode().getName()));
				Float strength = ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge);
				Float expected = ((IEdgeStrengthAlgorithm) fresh).getStrength(same);
				if (expected == null) {
					assertNull("" + edge, strength); // the Bayes factor has only the arcs that lead to its main node
				} else {
					assertEquals("" + edge, expected, strength, 1e-5f);
					strengths++;
				}
			}
			assertTrue("no strengths", strengths > 0);
		}
	}

	@Test
	public void mutualInformation() throws Exception {
		check(new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()), new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	@Test
	public void bayesFactor() throws Exception {
		check(new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()), new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	@Test
	public void mostProbableExplanation() throws Exception {
		check(new JunctionTreeMAPAlgorithm(), new JunctionTreeMAPAlgorithm());
	}

	@Test
	public void leastProbableExplanation() throws Exception {
		check(new JunctionTreeLPEAlgorithm(), new JunctionTreeLPEAlgorithm());
	}

	/** Random networks with many zeros: a message if the sum over all combinations of states is 0, and only then. */
	@Test
	public void aMessageOnlyIfItIsImpossible() throws Exception {
		int impossible = 0;
		for (int seed = 0; seed < 150; seed++) {
			for (int which = 0; which < 4; which++) {
				Random random = new Random(seed);
				ProbabilisticNetwork net = new ProbabilisticNetwork("random");
				for (int i = 0; i < 6; i++) {
					Node[] parents = i == 0 || random.nextInt(5) == 0 ? new Node[0]
							: i == 1 || random.nextBoolean() ? new Node[] { net.getNodeAt(random.nextInt(i)) }
									: new Node[] { net.getNodeAt(i - 1), net.getNodeAt(random.nextInt(i - 1)) };
					float[] cells = new float[2 << parents.length];
					for (int c = 0; c < cells.length; c += 2) {
						cells[c] = random.nextInt(3) == 0 ? 1 : random.nextInt(2) == 0 ? 0 : .1f + .8f * random.nextFloat();
						cells[c + 1] = 1 - cells[c];
					}
					node(net, "N" + i, cells, parents);
				}
				IInferenceAlgorithm algorithm = which == 0 ? new JunctionTreeMAPAlgorithm() : which == 1 ? new JunctionTreeLPEAlgorithm()
						: which == 2 ? new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm())
								: new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
				int[] found = new int[6];
				for (int i = 0; i < 6; i++) {
					found[i] = random.nextInt(4) - 2; // below 0: no finding
				}
				boolean isPossible = isPossible(net, found);
				compile(algorithm, net);
				for (int i = 0; i < 6; i++) {
					if (found[i] >= 0) {
						find(net, "N" + i, found[i]);
					}
				}
				String name = "network " + seed + ", algorithm " + which;
				try {
					calculate(algorithm);
					assertTrue(name + " shows an answer", isPossible);
				} catch (ImpossibleEvidenceException e) {
					assertFalse(name + " shows no answer", isPossible);
					assertFalse(name, e.isTooImprobable());
					impossible++;
				}
			}
		}
		assertTrue(impossible + " impossible", impossible > 100 && impossible < 500);
	}

	private static boolean isPossible(ProbabilisticNetwork net, int[] found) {
		for (int all = 0; all < 64; all++) {
			boolean isPossible = true;
			for (int i = 0; i < 6 && isPossible; i++) {
				PotentialTable table = ((ProbabilisticNode) net.getNode("N" + i)).getProbabilityFunction();
				int[] states = new int[table.variableCount()];
				for (int v = 0; v < states.length; v++) {
					states[v] = all >> Integer.parseInt(table.getVariableAt(v).getName().substring(1)) & 1;
				}
				isPossible = table.getValue(states) > 0 && (found[i] < 0 || found[i] == states[0]);
			}
			if (isPossible) {
				return true;
			}
		}
		return false;
	}
}
