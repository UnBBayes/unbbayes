package unbbayes.prs.bn;

import java.util.Random;

import junit.framework.TestCase;
import unbbayes.prs.Edge;

/**
 * Issue #2916: with many findings, the probability of the evidence was far too large or NaN, because it was kept as one
 * float and because the table of a clique with many neighbours left the range of a float.
 * {@link IJunctionTree#getLogN()} gives it as a logarithm.
 */
public class EvidenceLogTotalTest extends TestCase {

	private static ProbabilisticNode add(ProbabilisticNetwork net, String name, ProbabilisticNode parent, int states,
			double... table) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		if (parent != null) {
			net.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < table.length; i++) {
			node.getProbabilityFunction().setValue(i, (float) table[i]);
		}
		return node;
	}

	private static double log10(ProbabilisticNetwork net) {
		return net.getJunctionTree().getLogN() / Math.log(10);
	}

	/** A hidden chain with noisy readings, all observed. The right total comes from a forward pass in double. */
	public void testLongChains() throws Exception {
		double[] expected = { -20.93, -28.71, -38.70, -46.31, -61.89 };
		int[] sizes = { 120, 180, 240, 300, 400 };
		for (int c = 0; c < sizes.length; c++) {
			int n = sizes[c];
			ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
			Random random = new Random(3);
			ProbabilisticNode[] readings = new ProbabilisticNode[n];
			ProbabilisticNode a = null;
			int hidden = 0;
			double f0 = 0.5;
			double f1 = 0.5;
			double right = 0;
			for (int t = 0; t < n; t++) {
				a = t == 0 ? add(net, "A0", null, 2, 0.5, 0.5) : add(net, "A" + t, a, 2, 0.9, 0.1, 0.1, 0.9);
				if (t > 0 && random.nextDouble() < 0.1) {
					hidden = 1 - hidden;
				}
				double x = 2 * hidden + random.nextGaussian();
				double l0 = -x * x / 2;
				double l1 = -(x - 2) * (x - 2) / 2;
				double max = Math.max(l0, l1);
				double w0 = StrictMath.exp(l0 - max);
				double w1 = StrictMath.exp(l1 - max);
				readings[t] = add(net, "X" + t, a, 2, w0, 1 - w0, w1, 1 - w1);
				if (t > 0) {
					double g0 = 0.9 * f0 + 0.1 * f1;
					double g1 = 0.1 * f0 + 0.9 * f1;
					f0 = g0;
					f1 = g1;
				}
				f0 *= w0;
				f1 *= w1;
				double z = f0 + f1;
				f0 /= z;
				f1 /= z;
				right += Math.log10(z);
			}
			assertEquals("the forward pass, " + n + " readings", expected[c], right, 0.01);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			for (ProbabilisticNode reading : readings) {
				reading.addFinding(0);
			}
			algorithm.propagate();
			assertEquals(n + " readings", right, log10(net), 0.001);
			double total = Math.pow(10, right);
			assertEquals(n + " readings, as a float", total, net.getJunctionTree().getN(),
					Math.max(total * 0.002, Float.MIN_VALUE));
			assertEquals("the last hidden state", f0, a.getMarginalAt(0), 1e-4);
		}
	}

	/** One node with equally likely states and an observed child per entry of {@code blocks}, which names a state. */
	private static ProbabilisticNetwork star(int states, int... blocks) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("star");
		double[] prior = new double[states];
		java.util.Arrays.fill(prior, 1.0 / states);
		ProbabilisticNode root = add(net, "T", null, states, prior);
		ProbabilisticNode[] children = new ProbabilisticNode[blocks.length];
		for (int i = 0; i < blocks.length; i++) {
			double[] table = new double[2 * states];
			for (int s = 0; s < states; s++) {
				table[2 * s] = s == blocks[i] ? 0.98 : 0.01;
				table[2 * s + 1] = 1 - table[2 * s];
			}
			children[i] = add(net, "R" + i, root, 2, table);
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (ProbabilisticNode child : children) {
			child.addFinding(0);
		}
		algorithm.propagate();
		return net;
	}

	/** Findings that agree: 4.50.0 gave NaN from 100 on, although their probability is about 0.04. */
	public void testManyAgreeingFindings() throws Exception {
		for (int n : new int[] { 10, 80, 100, 200, 400 }) {
			ProbabilisticNetwork net = star(3, new int[n]);
			double right = n * Math.log10(0.98) - Math.log10(3);
			assertEquals(n + " findings", right, log10(net), 0.001);
			assertEquals(n + " findings, as a float", Math.pow(10, right), net.getJunctionTree().getN(),
					Math.pow(10, right) * 0.002);
			ProbabilisticNode root = (ProbabilisticNode) net.getNode("T");
			assertEquals(1f, root.getMarginalAt(0), 1e-5f);
			assertEquals(0f, root.getMarginalAt(1), 1e-5f);
			assertEquals(0f, root.getMarginalAt(2), 1e-5f);
		}
	}

	/** A message can multiply a rare state by 1 / its probability: a few agreeing findings overflowed the table. */
	public void testAgreeingFindingsOnARareState() throws Exception {
		double[][] cases = { { 1e-4, 0.9999, 0.0001 }, { 1e-6, 0.999999, 0.000001 }, { 1e-6, 1, 0 }, { 1e-20, 1, 0 },
				{ 1e-36, 1, 0 } };
		for (double[] c : cases) {
			for (int n : new int[] { 1, 3, 12, 16, 40, 200 }) {
				ProbabilisticNetwork net = new ProbabilisticNetwork("rare");
				ProbabilisticNode root = add(net, "T", null, 2, c[0], 1 - c[0]);
				ProbabilisticNode[] children = new ProbabilisticNode[n];
				for (int i = 0; i < n; i++) {
					children[i] = add(net, "R" + i, root, 2, c[1], 1 - c[1], c[2], 1 - c[2]);
				}
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				algorithm.run();
				for (ProbabilisticNode child : children) {
					child.addFinding(0);
				}
				algorithm.propagate();
				double state = c[0] * Math.pow(c[1], n);
				double right = state + (1 - c[0]) * Math.pow(c[2], n);
				String name = "P(state) = " + c[0] + ", " + c[1] + " / " + c[2] + ", " + n + " findings";
				assertEquals(name, Math.log(right), net.getJunctionTree().getLogN(), 1e-3);
				assertEquals(name, state / right, root.getMarginalAt(0), 1e-4);
			}
		}
	}

	/** Findings so contradicting that every cell of a table became 0 in float: the total and the numbers are right (#2923). */
	public void testTooImprobableForAFloatIsNotImpossible() throws Exception {
		int[] blocks = new int[180];
		for (int i = 0; i < blocks.length; i++) {
			blocks[i] = i / 60;
		}
		ProbabilisticNetwork net = star(3, blocks);
		// each state has 60 findings for it and 120 against it, so the findings tell nothing about the root
		assertEquals(60 * Math.log(.98f) + 120 * Math.log(.01f), net.getJunctionTree().getLogN(), 1e-3);
		assertEquals("too small for a float", 0f, net.getJunctionTree().getN());
		ProbabilisticNode root = (ProbabilisticNode) net.getNode("T");
		for (int s = 0; s < 3; s++) {
			assertEquals(root.getProbabilityFunction().getValue(s), root.getMarginalAt(s), 1e-4);
		}
	}

	/** Impossible evidence stays a true zero, also next to many ordinary findings. */
	public void testImpossibleEvidence() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("impossible");
		ProbabilisticNode a = add(net, "A", null, 2, 0.5, 0.5);
		ProbabilisticNode b = add(net, "B", a, 2, 1, 0, 0, 1);
		ProbabilisticNode c = add(net, "C", b, 2, 0.3, 0.7, 0.6, 0.4);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		a.addFinding(0);
		b.addFinding(1);
		c.addFinding(0);
		algorithm.propagate();
		assertEquals(Double.NEGATIVE_INFINITY, net.getJunctionTree().getLogN());
		assertEquals(0f, net.getJunctionTree().getN());
	}

	/** Few findings: the logarithm of the same total; without findings, 0. */
	public void testFewFindings() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("small");
		ProbabilisticNode a = add(net, "A", null, 2, 0.01, 0.99);
		ProbabilisticNode b = add(net, "B", a, 2, 0.9, 0.1, 0.05, 0.95);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		algorithm.propagate();
		assertEquals(0, net.getJunctionTree().getLogN(), 1e-6);
		b.addFinding(0);
		algorithm.propagate();
		assertEquals(Math.log(0.0585), net.getJunctionTree().getLogN(), 1e-6);
		assertEquals(0.0585f, net.getJunctionTree().getN(), 1e-7f);
	}

	/** A tree with a total of its own, such as the max-product tree of the LPE plug-in, gets the logarithm of that. */
	public void testSubclassWithItsOwnTotal() {
		assertEquals(Math.log(0.25), new JunctionTree() {
			private static final long serialVersionUID = 1L;

			@Override
			public float getN() {
				return 0.25f;
			}
		}.getLogN(), 1e-12);
	}
}
