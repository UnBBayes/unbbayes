package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Ignore;
import org.junit.Test;

import unbbayes.prs.INode;

/** Hunt: likelihood (soft) evidence, plain and conditional, vs enumeration. */
public class SoftEvidenceHuntTest {

	private static void compare(String msg, ProbabilisticNetwork net, double[][] exp, double tol) {
		for (int i = 0; i < exp.length; i++) {
			ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(i);
			for (int k = 0; k < n.getStatesSize(); k++) {
				assertEquals(msg + " node " + n.getName() + " state " + k, exp[i][k], n.getMarginalAt(k), tol);
			}
		}
	}

	/** Likelihood ratios are scale-free: [4,1,2] must act like [1,0.25,0.5]. Also zeros. */
	@Test
	public void likelihoodRatiosAboveOneAndZeros() throws Exception {
		for (long seed = 500; seed < 530; seed++) {
			Random r = new Random(seed);
			int nodes = 7;
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, nodes, 2, 2, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			double[][] w = new double[nodes][];
			int idx = r.nextInt(nodes);
			ProbabilisticNode n = (ProbabilisticNode) net.getNodes().get(idx);
			int s = n.getStatesSize();
			w[idx] = new double[s];
			float[] l = new float[s];
			for (int k = 0; k < s; k++) {
				l[k] = (seed % 2 == 0) ? 1f + 9f * r.nextFloat() : (k == 0 ? 0f : 0.2f + r.nextFloat());
				w[idx][k] = l[k];
			}
			n.addLikeliHood(l);
			double[][] exp = InferenceHuntSupport.posterior(net, joint, w);
			jt.propagate();
			compare("seed " + seed + " L=" + Arrays.toString(l), net, exp, 2e-3);
		}
	}

	/** Conditional soft evidence P(e | X, D) as a function of X and a second node D. */
	@Test
	public void conditionalLikelihoodEvidence() throws Exception {
		for (long seed = 600; seed < 625; seed++) {
			Random r = new Random(seed);
			int nodes = 6;
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, nodes, 2, 2, 3);
			double[] joint = InferenceHuntSupport.joint(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
			jt.run();
			// pick a node with a parent, so that both are in one clique
			ProbabilisticNode x = null, d = null;
			for (unbbayes.prs.Node cand : net.getNodes()) {
				if (!cand.getParentNodes().isEmpty()) { x = (ProbabilisticNode) cand; d = (ProbabilisticNode) cand.getParentNodes().get(0); }
			}
			if (x == null) continue;
			int sx = x.getStatesSize(), sd = d.getStatesSize();
			float[] l = new float[sx * sd];
			for (int i = 0; i < l.length; i++) l[i] = 0.1f + 0.9f * r.nextFloat();
			// expected: weight over joint on (x,d); x varies fastest in the likelihood array
			int ix = net.getNodes().indexOf(x), id = net.getNodes().indexOf(d);
			int[] card = InferenceHuntSupport.states(net);
			double[] weighted = joint.clone();
			int[] st = new int[nodes];
			for (int idxJ = 0; idxJ < joint.length; idxJ++) {
				int rem = idxJ;
				for (int i = nodes - 1; i >= 0; i--) { st[i] = rem % card[i]; rem /= card[i]; }
				weighted[idxJ] *= l[st[ix] + sx * st[id]];
			}
			double[][] exp = InferenceHuntSupport.posterior(net, weighted, new double[nodes][]);
			List<INode> deps = new ArrayList<INode>();
			deps.add(d);
			x.addLikeliHood(l, deps);
			jt.propagate();
			compare("seed " + seed + " x=" + x + " L=" + Arrays.toString(l), net, exp, 2e-3);
		}
	}

	/**
	 * Conditional soft evidence whose nodes share no clique cannot be entered. Expected: a clear error
	 * (IllegalArgumentException/UnsupportedOperationException/IllegalStateException with a message).
	 * Actual on main: java.lang.NullPointerException ("marginalProbabilities" is null) from the fallback in
	 * DEFAULT_INFERENCE_ALGORITHM_LISTENER.onBeforePropagate, hiding the real cause
	 * ("No clique was found for the following nodes").
	 */
	@Ignore("#922")
	@Test
	public void conditionalLikelihoodWithoutCommonCliqueFailsClearly() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("t");
		ProbabilisticNode x = new ProbabilisticNode(), d = new ProbabilisticNode();
		x.setName("X"); d.setName("D");
		for (ProbabilisticNode n : new ProbabilisticNode[] { x, d }) {
			n.appendState("a"); n.appendState("b");
			n.getProbabilityFunction().addVariable(n);
			n.getProbabilityFunction().setValue(0, 0.5f);
			n.getProbabilityFunction().setValue(1, 0.5f);
			net.addNode(n);
		}
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		List<INode> deps = new ArrayList<INode>();
		deps.add(d);
		x.addLikeliHood(new float[] { .2f, .5f, .7f, .9f }, deps);
		try {
			jt.propagate();
		} catch (NullPointerException e) {
			org.junit.Assert.fail("NullPointerException instead of a clear error: " + e);
		} catch (RuntimeException expectedKind) {
			// acceptable: a clear error
		}
	}
}
