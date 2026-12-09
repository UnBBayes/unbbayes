package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.INode;

/** Hunt 2026-12-09, core inference: permanent evidence, many parents, zero-heavy tables, vs enumeration. */
public class PermanentEvidenceHuntTest {

	private static List<Float> hard(int states, int on) {
		List<Float> l = new ArrayList<Float>();
		for (int k = 0; k < states; k++) l.add(k == on ? 1f : 0f);
		return l;
	}

	private void permanent(boolean delete, long base) throws Exception {
		for (long seed = base; seed < base + 30; seed++) {
			Random r = new Random(seed);
			int nodes = 7;
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, nodes, 2, 2, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			int idx = r.nextInt(nodes);
			ProbabilisticNode ev = (ProbabilisticNode) net.getNodes().get(idx);
			int st = r.nextInt(ev.getStatesSize());
			double[][] w = new double[nodes][];
			w[idx] = new double[ev.getStatesSize()];
			w[idx][st] = 1;
			double[][] exp = InferenceHuntSupport.posterior(net, joint, w);
			if (exp == null) continue;
			String name = ev.getName();
			Map<INode, List<Float>> m = new HashMap<INode, List<Float>>();
			m.put(ev, hard(ev.getStatesSize(), st));
			try {
				jt.setAsPermanentEvidence(m, delete);
				jt.propagate();
			} catch (Throwable t) {
				throw new AssertionError("seed " + seed + " delete=" + delete + " " + t, t);
			}
			for (int i = 0; i < nodes; i++) {
				if (i == idx) continue;
				ProbabilisticNode n = (ProbabilisticNode) net.getNode("N" + i);
				if (n == null) continue;
				for (int k = 0; k < n.getStatesSize(); k++) {
					assertEquals("seed " + seed + " delete=" + delete + " ev=" + name + "=" + st + " node " + n.getName() + " state " + k,
							exp[i][k], n.getMarginalAt(k), 2e-3);
				}
			}
		}
	}

	/** Expected: posteriors of the other nodes equal enumeration given the permanent finding. */
	@Test public void permanentHardEvidenceKeepNode() throws Exception { permanent(false, 700); }

	/** Same, with the evidence node deleted from the network. Expected: as above. Actual: propagate() after the call gives wrong marginals (#1224). */
	@org.junit.Ignore("#1224")
	@Test public void permanentHardEvidenceDeleteNode() throws Exception { permanent(true, 800); }

	/** 10-12 node nets, up to 5 parents, 3-4 states: priors and hard evidence vs enumeration. */
	@Test public void manyParentsLargerNets() throws Exception {
		for (long seed = 900; seed < 915; seed++) {
			Random r = new Random(seed);
			int nodes = 10;
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, nodes, 5, 2, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			double[][] w = new double[nodes][];
			for (int e = 0; e < 2; e++) {
				int i = r.nextInt(nodes);
				ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(i);
				int s = r.nextInt(n.getStatesSize());
				w[i] = new double[n.getStatesSize()];
				w[i][s] = 1;
				n.addFinding(s);
			}
			double[][] exp = InferenceHuntSupport.posterior(net, joint, w);
			if (exp == null) continue;
			jt.propagate();
			for (int i = 0; i < nodes; i++) {
				ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(i);
				for (int k = 0; k < n.getStatesSize(); k++) {
					assertEquals("seed " + seed + " node " + n.getName() + " state " + k, exp[i][k], n.getMarginalAt(k), 2e-3);
				}
			}
		}
	}

	/** Zero-heavy CPTs (half the cells 0 or 1e-6): posteriors given evidence vs enumeration. */
	@Test public void zeroHeavyTables() throws Exception {
		for (long seed = 1000; seed < 1030; seed++) {
			Random r = new Random(seed);
			int nodes = 7;
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, nodes, 3, 2, 3);
			for (unbbayes.prs.Node nd : net.getNodes()) {
				PotentialTable t = ((ProbabilisticNode) nd).getProbabilityFunction();
				int own = ((ProbabilisticNode) nd).getStatesSize();
				int iv = t.indexOfVariable(nd);
				// zero a random state in each parent configuration, renormalize
				java.util.Map<String, List<Integer>> g = new java.util.LinkedHashMap<String, List<Integer>>();
				for (int c = 0; c < t.tableSize(); c++) {
					int[] co = t.getMultidimensionalCoord(c);
					StringBuilder sb = new StringBuilder();
					for (int v = 0; v < co.length; v++) if (v != iv) sb.append(co[v]).append(',');
					List<Integer> l = g.get(sb.toString());
					if (l == null) { l = new ArrayList<Integer>(); g.put(sb.toString(), l); }
					l.add(c);
				}
				for (List<Integer> l : g.values()) {
					int z = r.nextInt(l.size());
					double sum = 0;
					for (int j = 0; j < l.size(); j++) {
						float v = j == z ? (r.nextBoolean() ? 0f : 1e-6f) : t.getValue(l.get(j));
						t.setValue(l.get(j), v);
						sum += v;
					}
					for (int j = 0; j < l.size(); j++) t.setValue(l.get(j), (float) (t.getValue(l.get(j)) / sum));
				}
			}
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			double[][] w = new double[nodes][];
			int i = r.nextInt(nodes);
			ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(i);
			int s = r.nextInt(n.getStatesSize());
			w[i] = new double[n.getStatesSize()];
			w[i][s] = 1;
			double[][] exp = InferenceHuntSupport.posterior(net, joint, w);
			if (exp == null) continue;
			n.addFinding(s);
			try { jt.propagate(); } catch (Throwable t) { throw new AssertionError("seed " + seed + " " + t, t); }
			for (int a = 0; a < nodes; a++) {
				ProbabilisticNode x = (ProbabilisticNode) net.getNodes().get(a);
				for (int k = 0; k < x.getStatesSize(); k++) {
					assertEquals("seed " + seed + " node " + x.getName() + " state " + k, exp[a][k], x.getMarginalAt(k), 2e-3);
				}
			}
		}
	}

	/**
	 * Shrunk: A -> B, P(A=t)=0.3, P(B=t|A=t)=0.9, P(B=t|A=f)=0.2. Permanent evidence A=t with
	 * node deletion, then propagate(). Expected P(B=t)=0.9. Actual 0.6585 (#1224).
	 */
	@org.junit.Ignore("#1224")
	@Test public void deleteNodeThenPropagateIsIdempotent() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("t");
		ProbabilisticNode a = node(net, "A"), b = node(net, "B");
		net.addEdge(new unbbayes.prs.Edge(a, b));
		a.getProbabilityFunction().setValue(0, 0.3f);
		a.getProbabilityFunction().setValue(1, 0.7f);
		PotentialTable t = b.getProbabilityFunction();
		for (int i = 0; i < t.tableSize(); i++) {
			int[] c = t.getMultidimensionalCoord(i);
			float p = c[t.indexOfVariable(a)] == 0 ? 0.9f : 0.2f;
			t.setValue(i, c[t.indexOfVariable(b)] == 0 ? p : 1 - p);
		}
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		Map<INode, List<Float>> m = new HashMap<INode, List<Float>>();
		m.put(a, hard(2, 0));
		jt.setAsPermanentEvidence(m, true);
		assertEquals("right after the call", 0.9, b.getMarginalAt(0), 1e-4);
		jt.propagate();
		assertEquals("after propagate()", 0.9, b.getMarginalAt(0), 1e-4);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		n.appendState("t");
		n.appendState("f");
		n.getProbabilityFunction().addVariable(n);
		net.addNode(n);
		return n;
	}
}
