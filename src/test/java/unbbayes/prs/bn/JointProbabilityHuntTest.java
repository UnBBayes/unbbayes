package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.Ignore;
import org.junit.Test;

/** Hunt: JunctionTreeAlgorithm.getJointProbability / entropy / mutual information vs enumeration. */
public class JointProbabilityHuntTest {

	@Test
	public void sanityPlainPosteriorMatchesEnumeration() throws Exception {
		ProbabilisticNetwork net = InferenceHuntSupport.randomNet(1, 12, 2, 2, 3);
		double[] joint = InferenceHuntSupport.joint(net);
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		double[][] w = new double[net.getNodeCount()][];
		double[][] exp = InferenceHuntSupport.posterior(net, joint, w);
		for (int i = 0; i < net.getNodeCount(); i++) {
			ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(i);
			for (int k = 0; k < n.getStatesSize(); k++) {
				assertEquals(exp[i][k], n.getMarginalAt(k), 1e-4);
			}
		}
	}

	/**
	 * Expected: P(N0 != s0, N9 != s2) from the joint distribution.
	 * Uses 3-state nodes so "not state" covers two other states.
	 */
	// Actual on main (seed 1): expected 0.4347 but was 0.0084 (see negativeStateOfThreeStateNodeIsSumOfOtherStates)
	@Ignore("#920")
	@Test
	public void jointWithNegativeStateNonLocal() throws Exception {
		for (long seed = 1; seed <= 20; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 10, 2, 3, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			jt.setToCalculateJointProbabilityLocally(false);
			jt.setToUseEstimatedTotalProbability(false);
			ProbabilisticNode a = (ProbabilisticNode) net.getNodes().get(0);
			ProbabilisticNode b = (ProbabilisticNode) net.getNodes().get(9);
			double[][] w = new double[net.getNodeCount()][];
			w[0] = new double[] { 0, 1, 1 };
			w[9] = new double[] { 1, 1, 0 };
			double expected = InferenceHuntSupport.evidenceProb(net, joint, w);
			Map<ProbabilisticNode, Integer> q = new HashMap<ProbabilisticNode, Integer>();
			q.put(a, -1); // not state 0
			q.put(b, -3); // not state 2
			assertEquals("seed " + seed, expected, jt.getJointProbability(q), 1e-4);
		}
	}

	@Test
	public void jointPositiveNonLocalEstimated() throws Exception {
		for (boolean est : new boolean[] { true, false }) {
			for (long seed = 1; seed <= 20; seed++) {
				ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 10, 2, 2, 3);
				double[] joint = InferenceHuntSupport.joint(net);
				JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
				jt.run();
				jt.setToCalculateJointProbabilityLocally(false);
				jt.setToUseEstimatedTotalProbability(est);
				ProbabilisticNode a = (ProbabilisticNode) net.getNodes().get(0);
				ProbabilisticNode b = (ProbabilisticNode) net.getNodes().get(9);
				ProbabilisticNode c = (ProbabilisticNode) net.getNodes().get(5);
				double[][] w = new double[net.getNodeCount()][];
				w[0] = new double[a.getStatesSize()]; w[0][1] = 1;
				w[9] = new double[b.getStatesSize()]; w[9][0] = 1;
				w[5] = new double[c.getStatesSize()]; w[5][1] = 1;
				double expected = InferenceHuntSupport.evidenceProb(net, joint, w);
				Map<ProbabilisticNode, Integer> q = new HashMap<ProbabilisticNode, Integer>();
				q.put(a, 1);
				q.put(b, 0);
				q.put(c, 1);
				assertEquals("est=" + est + " seed " + seed, expected, jt.getJointProbability(q), 1e-4);
			}
		}
	}

	@Test
	public void jointLocalWithNegativeState() throws Exception {
		for (long seed = 1; seed <= 20; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 8, 2, 3, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			// take two nodes sharing a clique: a node and its first parent, if any
			for (unbbayes.prs.Node n : net.getNodes()) {
				if (n.getParentNodes().isEmpty()) continue;
				ProbabilisticNode a = (ProbabilisticNode) n;
				ProbabilisticNode b = (ProbabilisticNode) n.getParentNodes().get(0);
				int ia = net.getNodes().indexOf(a), ib = net.getNodes().indexOf(b);
				double[][] w = new double[net.getNodeCount()][];
				w[ia] = new double[] { 0, 1, 1 };
				w[ib] = new double[] { 1, 0, 0 };
				double expected = InferenceHuntSupport.evidenceProb(net, joint, w);
				Map<ProbabilisticNode, Integer> q = new HashMap<ProbabilisticNode, Integer>();
				q.put(a, -1);
				q.put(b, 0);
				assertEquals("seed " + seed + " " + a + "," + b, expected, jt.getJointProbability(q), 1e-4);
				break;
			}
		}
	}

	@Test
	public void entropyAndMutualInformation() throws Exception {
		for (long seed = 1; seed <= 15; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 9, 2, 2, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			int[] card = InferenceHuntSupport.states(net);
			for (int i = 0; i < 9; i++) {
				for (int j = i + 1; j < 9; j++) {
					double[][] w = new double[9][];
					double[][] mi = new double[1][1];
					// pairwise joint by enumeration
					double[][] pj = new double[card[i]][card[j]];
					for (int a = 0; a < card[i]; a++) {
						for (int b = 0; b < card[j]; b++) {
							double[][] ww = new double[9][];
							ww[i] = new double[card[i]]; ww[i][a] = 1;
							ww[j] = new double[card[j]]; ww[j][b] = 1;
							pj[a][b] = InferenceHuntSupport.evidenceProb(net, joint, ww);
						}
					}
					double[] pa = new double[card[i]], pb = new double[card[j]];
					for (int a = 0; a < card[i]; a++) for (int b = 0; b < card[j]; b++) { pa[a] += pj[a][b]; pb[b] += pj[a][b]; }
					double expected = 0;
					for (int a = 0; a < card[i]; a++) for (int b = 0; b < card[j]; b++) {
						if (pj[a][b] > 0) expected += pj[a][b] * Math.log(pj[a][b] / (pa[a] * pb[b]));
					}
					double actual = jt.getMutualInformation(net.getNodes().get(i), net.getNodes().get(j));
					assertEquals("seed " + seed + " MI(" + i + "," + j + ")", expected, actual, 2e-3);
				}
				double h = 0;
				ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(i);
				double[][] p = InferenceHuntSupport.posterior(net, joint, new double[9][]);
				for (double v : p[i]) if (v > 0) h -= v * Math.log(v);
				assertEquals("seed " + seed + " H(" + i + ")", h, jt.getEntropy(n), 2e-3);
			}
		}
	}

	/**
	 * Chain A -> B -> C, A with 3 states (0.2, 0.3, 0.5), B and C independent of A (so P(A=not s0, C=s0) is a plain
	 * product). Expected: P(A != s0, C = s0) = 0.8 * 0.5 = 0.4.
	 * Actual on main with isToCalculateJointProbabilityLocally=false and isToUseEstimatedTotalProbability=false:
	 * 0.075: the "not state" branch of getJointProbability multiplies the marginals of the other states
	 * (0.3 * 0.5 = 0.15, then * 0.5 for C) instead of adding them (0.3 + 0.5 = 0.8, then * 0.5 = 0.4).
	 */
	@Ignore("#920")
	@Test
	public void negativeStateOfThreeStateNodeIsSumOfOtherStates() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
		ProbabilisticNode a = new ProbabilisticNode(), b = new ProbabilisticNode(), c = new ProbabilisticNode();
		a.setName("A"); b.setName("B"); c.setName("C");
		a.appendState("s0"); a.appendState("s1"); a.appendState("s2");
		b.appendState("s0"); b.appendState("s1");
		c.appendState("s0"); c.appendState("s1");
		for (ProbabilisticNode n : new ProbabilisticNode[] { a, b, c }) {
			n.getProbabilityFunction().addVariable(n);
			net.addNode(n);
		}
		net.addEdge(new unbbayes.prs.Edge(a, b));
		net.addEdge(new unbbayes.prs.Edge(b, c));
		a.getProbabilityFunction().setValue(0, 0.2f);
		a.getProbabilityFunction().setValue(1, 0.3f);
		a.getProbabilityFunction().setValue(2, 0.5f);
		for (int i = 0; i < b.getProbabilityFunction().tableSize(); i++) b.getProbabilityFunction().setValue(i, 0.5f);
		for (int i = 0; i < c.getProbabilityFunction().tableSize(); i++) c.getProbabilityFunction().setValue(i, 0.5f);
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		jt.setToCalculateJointProbabilityLocally(false);
		jt.setToUseEstimatedTotalProbability(false);
		Map<ProbabilisticNode, Integer> q = new HashMap<ProbabilisticNode, Integer>();
		q.put(a, -1);
		q.put(c, 0);
		assertEquals(0.4f, jt.getJointProbability(q), 1e-3);
	}
}
