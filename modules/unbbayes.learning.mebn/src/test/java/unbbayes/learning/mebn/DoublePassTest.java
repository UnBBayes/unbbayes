package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.Arrays;
import org.junit.Test;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** R43 (#2076): the double-precision pass on the engine's own junction tree gives the exact posterior of a small network (a diamond with evidence). */
public class DoublePassTest {

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		for (int i = 0; i < states; i++) {
			n.appendState("s" + i);
		}
		PotentialTable t = n.getProbabilityFunction();
		t.addVariable(n);
		net.addNode(n);
		return n;
	}

	private static void edge(ProbabilisticNetwork net, ProbabilisticNode parent, ProbabilisticNode child) throws Exception {
		net.addEdge(new Edge(parent, child));
	}

	/** Fills the table of {@code n} with a conditional distribution of {@code n} (its variable 0) for every configuration of its parents, from a fixed formula. */
	private static void fill(ProbabilisticNode n, double seed) {
		PotentialTable t = n.getProbabilityFunction();
		int size = t.tableSize();
		java.util.Map<String, Double> sums = new java.util.HashMap<String, Double>();
		double[] raw = new double[size];
		String[] key = new String[size];
		for (int lin = 0; lin < size; lin++) {
			int[] coord = t.getMultidimensionalCoord(lin);
			long h = 17 + (long) seed * 101;
			for (int v = 0; v < coord.length; v++) {
				h = (h * 31 + coord[v] + 1) * 2654435761L;
			}
			raw[lin] = 1 + Math.floorMod(h >>> 7, 9L);
			key[lin] = Arrays.toString(Arrays.copyOfRange(coord, 1, coord.length));
			sums.merge(key[lin], raw[lin], Double::sum);
		}
		for (int lin = 0; lin < size; lin++) {
			t.setValue(lin, (float) (raw[lin] / sums.get(key[lin])));
		}
	}

	@Test
	public void theDoublePassMatchesExactEnumerationOfTheSameTables() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("diamond");
		ProbabilisticNode a = node(net, "A", 2), b = node(net, "B", 3), c = node(net, "C", 2), d = node(net, "D", 3), e = node(net, "E", 2);
		edge(net, a, b);
		edge(net, a, c);
		edge(net, b, d);
		edge(net, c, d);
		edge(net, d, e);
		int k = 0;
		for (ProbabilisticNode n : new ProbabilisticNode[] { a, b, c, d, e }) {
			fill(n, k++);
		}
		net.compile();
		e.addFinding(1);
		a.addFinding(0);
		net.updateEvidences();
		double[] exact = enumerate(net, d);
		double[] pass = DoublePass.marginal(net, d);
		assertNotNull(pass);
		assertEquals("a fixture with a posterior that is not uniform", true, Math.abs(exact[0] - exact[1]) > 0.05);
		for (int i = 0; i < exact.length; i++) {
			assertEquals("state " + i, exact[i], pass[i], 1e-14);
			assertEquals("the engine's float32 answer is near, not exact", exact[i], d.getMarginalAt(i), 1e-5);
		}
		assertEquals(1.0, Arrays.stream(pass).sum(), 1e-14);
	}

	/** A node whose table is in no clique, or in two, would give a wrong answer without a word: the pass refuses it. */
	@Test
	public void aNodeThatIsNotPlacedInExactlyOneCliqueIsRefused() throws Exception {
		for (boolean twice : new boolean[] { false, true }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
			ProbabilisticNode a = node(net, "A", 2), b = node(net, "B", 2), c = node(net, "C", 2);
			edge(net, a, b);
			edge(net, b, c);
			int k = 0;
			for (ProbabilisticNode n : new ProbabilisticNode[] { a, b, c }) {
				fill(n, k++);
			}
			net.compile();
			assertNotNull(DoublePass.marginal(net, c));
			unbbayes.prs.bn.Clique holder = null;
			for (unbbayes.prs.bn.Clique q : net.getJunctionTree().getCliques()) {
				if (holder == null && q.getAssociatedProbabilisticNodesList().contains(b)) {
					holder = q;
				}
			}
			assertNotNull(holder);
			if (twice) {
				holder.getAssociatedProbabilisticNodesList().add(b);
			} else {
				holder.getAssociatedProbabilisticNodesList().remove(b);
			}
			try {
				DoublePass.marginal(net, c);
				org.junit.Assert.fail("a node placed " + (twice ? "twice" : "nowhere") + " must be refused");
			} catch (IllegalStateException e) {
				org.junit.Assert.assertTrue(e.getMessage(), e.getMessage().contains("B"));
			}
		}
	}

	/** The posterior of {@code q} by summing the product of every table over all joint states that agree with the evidence, in double. */
	private static double[] enumerate(ProbabilisticNetwork net, ProbabilisticNode q) {
		java.util.List<unbbayes.prs.Node> nodes = net.getNodes();
		int n = nodes.size();
		int[] state = new int[n];
		double[] out = new double[q.getStatesSize()];
		long total = 1;
		for (unbbayes.prs.Node x : nodes) {
			total *= x.getStatesSize();
		}
		for (long j = 0; j < total; j++) {
			long rest = j;
			for (int i = n - 1; i >= 0; i--) {
				state[i] = (int) (rest % nodes.get(i).getStatesSize());
				rest /= nodes.get(i).getStatesSize();
			}
			double p = 1;
			for (int i = 0; i < n; i++) {
				ProbabilisticNode x = (ProbabilisticNode) nodes.get(i);
				if (x.hasEvidence() && x.getEvidence() != state[i]) {
					p = 0;
				}
				PotentialTable t = x.getProbabilityFunction();
				int[] coord = new int[t.variableCount()];
				for (int v = 0; v < coord.length; v++) {
					coord[v] = state[nodes.indexOf(t.getVariableAt(v))];
				}
				p *= t.getValue(coord);
			}
			out[state[nodes.indexOf(q)]] += p;
		}
		double z = Arrays.stream(out).sum();
		for (int i = 0; i < out.length; i++) {
			out[i] /= z;
		}
		return out;
	}
}
