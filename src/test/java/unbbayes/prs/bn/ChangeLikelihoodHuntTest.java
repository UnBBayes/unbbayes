package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import org.junit.Ignore;
import org.junit.Test;

import unbbayes.prs.Edge;

/** Hunt: replacing a likelihood (soft) evidence by another one without calling reset(). */
public class ChangeLikelihoodHuntTest {

	/**
	 * Binary node A with prior (0.3, 0.7) and an uninformative binary child B. Likelihood [1, 0.5] is entered
	 * and propagated, then replaced by [0.5, 1] and propagated again (the same way hard evidence can be
	 * replaced by a new addFinding). Expected: P(A) = (0.15, 0.7) / 0.85, because only the last likelihood is
	 * in force. Actual on main: P(A=x) = 0.30, i.e. (0.15, 0.35) / 0.50, both likelihoods applied.
	 */
	@Ignore("#921")
	@Test
	public void replacingLikelihoodReplacesOldOne() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("t");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.appendState("x");
		a.appendState("y");
		a.getProbabilityFunction().addVariable(a);
		a.getProbabilityFunction().setValue(0, 0.3f);
		a.getProbabilityFunction().setValue(1, 0.7f);
		net.addNode(a);
		ProbabilisticNode b = new ProbabilisticNode();
		b.setName("B");
		b.appendState("x");
		b.appendState("y");
		b.getProbabilityFunction().addVariable(b);
		net.addNode(b);
		net.addEdge(new Edge(a, b));
		b.getProbabilityFunction().setValue(0, 0.5f);
		b.getProbabilityFunction().setValue(1, 0.5f);
		b.getProbabilityFunction().setValue(2, 0.5f);
		b.getProbabilityFunction().setValue(3, 0.5f);
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();

		a.addLikeliHood(new float[] { 1f, 0.5f });
		jt.propagate();
		// P(A) is (0.3, 0.35) / 0.65
		assertEquals(0.3f / 0.65f, a.getMarginalAt(0), 1e-3);

		a.addLikeliHood(new float[] { 0.5f, 1f });
		jt.propagate();
		// only the second likelihood: (0.15, 0.7) / 0.85
		assertEquals("P(A=x) after replacing the likelihood", 0.15f / 0.85f, a.getMarginalAt(0), 1e-3);
	}
}
