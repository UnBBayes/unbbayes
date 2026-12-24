package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;

import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * A node remembers its finding: "this state", "not this state" or a likelihood (#3049, #2923). A new propagation used to
 * read the finding back from the marginals, which the propagation before it had replaced: a likelihood became certainty in
 * the first state, and a finding of an impossible observation became "not this state".
 * <p>
 * The expected numbers of the oil wildcatter are the ones checked by hand on #3049; the others are compared with the same
 * evidence entered at once in a network that was just compiled.
 */
public class RememberedFindingTest {

	private static final float TOLERANCE = 1e-4f;

	/** An algorithm that can't make a virtual node for one variable, as every algorithm on an influence diagram. */
	private static class NoVirtualNodeFor extends JunctionTreeAlgorithm {
		private final String name;

		NoVirtualNodeFor(ProbabilisticNetwork net, String name) {
			super(net);
			this.name = name;
		}

		@Override
		public INode addVirtualNode(Graph graph, List<INode> parentNodes) throws Exception {
			if (parentNodes.get(0).getName().equals(name)) {
				throw new IllegalArgumentException("no virtual node for " + name + " in this test");
			}
			return super.addVirtualNode(graph, parentNodes);
		}
	}

	private static ProbabilisticNetwork oil() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/oil-wildcatter.net"));
	}

	private static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
	}

	private static JunctionTreeAlgorithm compile(JunctionTreeAlgorithm algorithm) {
		algorithm.run();
		return algorithm;
	}

	private static TreeVariable node(ProbabilisticNetwork net, String name) {
		return (TreeVariable) net.getNode(name);
	}

	private static void assertNode(ProbabilisticNetwork net, String name, double... expected) {
		TreeVariable node = node(net, name);
		for (int i = 0; i < expected.length; i++) {
			assertEquals(name + " = " + node.getStateAt(i), expected[i], node.getMarginalAt(i), TOLERANCE);
		}
	}

	private static void assertSame(ProbabilisticNetwork expected, ProbabilisticNetwork actual) {
		for (Node n : expected.getNodes()) {
			for (int i = 0; n instanceof ProbabilisticNode && i < n.getStatesSize(); i++) {
				assertEquals(n.getName() + " = " + n.getStateAt(i), ((TreeVariable) n).getMarginalAt(i),
						node(actual, n.getName()).getMarginalAt(i), TOLERANCE);
			}
		}
	}

	/** #3049, second row of its table: nothing changed between the two propagations. */
	@Test
	public void likelihoodInInfluenceDiagramStaysTheSame() throws Exception {
		ProbabilisticNetwork net = oil();
		JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
		node(net, "Oil").addLikeliHood(new float[] { .8f, .5f, .2f });
		for (int i = 0; i < 4; i++) {
			algorithm.propagate();
			assertNode(net, "Oil", .67797, .25424, .06780);
			assertNode(net, "Seismic", .25565, .33277, .41158);
		}
		assertArrayEquals(new float[] { .8f, .5f, .2f }, node(net, "Oil").getVectorFinding(), 0f);
	}

	/** #3049, third row: another finding is entered between the two propagations. */
	@Test
	public void likelihoodInInfluenceDiagramWithALaterFinding() throws Exception {
		ProbabilisticNetwork net = oil();
		JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
		node(net, "Oil").addLikeliHood(new float[] { .8f, .5f, .2f });
		algorithm.propagate();
		node(net, "Test").addFinding(0);
		algorithm.propagate();
		assertNode(net, "Oil", .67797, .25424, .06780);
		assertNode(net, "Seismic", .17797, .33220, .48983);
	}

	/** With 0 for the first state, the likelihood used to turn into "not the first state". */
	@Test
	public void likelihoodOfZeroForTheFirstState() throws Exception {
		ProbabilisticNetwork net = oil();
		JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
		node(net, "Oil").addLikeliHood(new float[] { 0f, .5f, .2f });
		algorithm.propagate();
		float wet = node(net, "Oil").getMarginalAt(1);
		algorithm.propagate();
		// prior .5, .3, .2: .15 and .04
		assertNode(net, "Oil", 0, .15 / .19, .04 / .19);
		assertEquals(wet, node(net, "Oil").getMarginalAt(1), TOLERANCE);
	}

	/** The evidence can be replaced and removed as before. */
	@Test
	public void likelihoodIsReplacedAndRemoved() throws Exception {
		ProbabilisticNetwork net = oil();
		JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
		TreeVariable oil = node(net, "Oil");
		oil.addLikeliHood(new float[] { .8f, .5f, .2f });
		algorithm.propagate();
		oil.addLikeliHood(new float[] { .2f, .5f, .8f });
		algorithm.propagate();
		algorithm.propagate();
		assertNode(net, "Oil", .1 / .41, .15 / .41, .16 / .41);
		oil.addFinding(0, true);
		algorithm.propagate();
		algorithm.propagate();
		assertNull(oil.getVectorFinding());
		assertNode(net, "Oil", 0, .6, .4);
		oil.resetEvidence();
		algorithm.propagate();
		assertNode(net, "Oil", .5, .3, .2);
	}

	/** Compiling again with the listener that keeps the evidence. */
	@Test
	public void backupListenerKeepsEveryKindOfFinding() throws Exception {
		ProbabilisticNetwork net = asia();
		JunctionTreeAlgorithm algorithm = compile(new NoVirtualNodeFor(net, "S"));
		algorithm.addInferencceAlgorithmListener(JunctionTreeAlgorithm.BACKUP_EVIDENCES_BEFORE_RUN_RESTORE_AFTER_RUN);
		enter(net);
		algorithm.propagate();
		algorithm.run();
		algorithm.propagate();
		assertSame(allAtOnce(null), net);
	}

	/** A new likelihood on another node retracts its old one and enters the rest again. */
	@Test
	public void retractingAnOldLikelihoodKeepsEveryKindOfFinding() throws Exception {
		ProbabilisticNetwork net = asia();
		JunctionTreeAlgorithm algorithm = compile(new NoVirtualNodeFor(net, "S"));
		enter(net);
		node(net, "B").addLikeliHood(new float[] { .9f, .1f });
		algorithm.propagate();
		node(net, "B").addLikeliHood(new float[] { .3f, .6f });
		algorithm.propagate();
		assertSame(allAtOnce(new float[] { .3f, .6f }), net);
	}

	/** The second-order algorithm saves and restores the findings itself; at the end it propagates the original tables. */
	@Test
	public void secondOrderAlgorithmKeepsEveryKindOfFinding() throws Exception {
		File file = new File("src/test/resources/N1N2N3_counts.net");
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		IterativeSecondOrderJunctionTreeAlgorithm algorithm = new IterativeSecondOrderJunctionTreeAlgorithm() {
			@Override
			public INode addVirtualNode(Graph graph, List<INode> parentNodes) throws Exception {
				throw new IllegalArgumentException("no virtual nodes in this test");
			}
		};
		algorithm.setNet(net);
		algorithm.setMaxIterations(20);
		algorithm.setToPropagateOriginalTableAfterSecondOrderPropagation(true);
		algorithm.run();

		ProbabilisticNetwork expected = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		JunctionTreeAlgorithm exact = compile(new NoVirtualNodeFor(expected, "N1"));
		for (ProbabilisticNetwork n : new ProbabilisticNetwork[] { net, expected }) {
			node(n, "N1").addLikeliHood(new float[] { .2f, .9f });
			node(n, "N3").addFinding(0, true);
		}
		exact.propagate();
		for (int i = 0; i < 3; i++) {
			algorithm.propagate();
			assertSame(expected, net);
		}
	}

	/** Plug-ins from before 4.51.1 restore "not this state" as a finding followed by the old marginals. */
	@Test
	public void findingRestoredWithItsMarginals() throws Exception {
		for (boolean negative : new boolean[] { true, false }) {
			ProbabilisticNetwork net = asia();
			JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
			TreeVariable smoker = node(net, "S");
			smoker.addFinding(0, negative);
			algorithm.propagate();
			float[] marginals = { smoker.getMarginalAt(0), smoker.getMarginalAt(1) };
			float cancer = node(net, "L").getMarginalAt(0);

			smoker.resetEvidence();
			algorithm.propagate();
			smoker.addFinding(0);
			smoker.setMarginalProbabilities(marginals);
			assertEquals(negative, smoker.isNegativeFinding());
			algorithm.propagate();
			assertEquals(negative ? 0f : 1f, smoker.getMarginalAt(0), TOLERANCE);
			assertEquals(cancer, node(net, "L").getMarginalAt(0), TOLERANCE);
		}
	}

	/** Restored after impossible evidence, when every marginal is 0, "this state" stays "this state". */
	@Test
	public void findingRestoredWithAllZeros() throws Exception {
		ProbabilisticNetwork net = asia();
		JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
		TreeVariable smoker = node(net, "S");
		smoker.addFinding(0);
		algorithm.propagate();
		float cancer = node(net, "L").getMarginalAt(0);
		smoker.resetEvidence();
		algorithm.propagate();
		smoker.addFinding(0);
		smoker.setMarginalProbabilities(new float[] { 0f, 0f });
		algorithm.propagate();
		assertEquals(1f, smoker.getMarginalAt(0), TOLERANCE);
		assertEquals(cancer, node(net, "L").getMarginalAt(0), TOLERANCE);
	}

	/** The marginals turn "this" into "not", never back, and not when all are 0 or for a likelihood. */
	@Test
	public void marginalsThatDoNotChangeTheKindOfFinding() throws Exception {
		TreeVariable smoker = node(asia(), "S");
		smoker.initMarginalList();
		smoker.addFinding(0);
		smoker.setMarginalProbabilities(new float[] { 0f, 0f }); // after impossible evidence
		assertFalse(smoker.isNegativeFinding());
		smoker.addFinding(0, true);
		smoker.setMarginalProbabilities(new float[] { 1f, 0f });
		assertTrue("never back", smoker.isNegativeFinding());
		smoker.resetEvidence();
		smoker.setMarginalProbabilities(new float[] { 0f, 1f });
		assertFalse("no finding", smoker.isNegativeFinding());

		smoker.addVectorFinding(new float[] { 0f, .4f });
		assertFalse("a likelihood", smoker.isNegativeFinding());
		assertArrayEquals(new float[] { 0f, .4f }, smoker.getVectorFinding(), 0f);
		smoker.setMarginalProbabilities(new float[] { 0f, 1f });
		assertFalse("the result of a likelihood", smoker.isNegativeFinding());

		ContinuousNode continuous = new ContinuousNode();
		continuous.initMarginalList();
		continuous.addFinding(0);
		continuous.setMarginalProbabilities(new float[] { 0f, 1f }); // mean 0, variance 1
		assertFalse("mean and variance", continuous.isNegativeFinding());
	}

	/** One finding of each kind: a likelihood without a virtual node, "not this state" and "this state". */
	private static void enter(ProbabilisticNetwork net) {
		node(net, "S").addLikeliHood(new float[] { .3f, .9f });
		node(net, "A").addFinding(1, true);
		node(net, "D").addFinding(0);
	}

	private static ProbabilisticNetwork allAtOnce(float[] likelihoodOfB) throws Exception {
		ProbabilisticNetwork net = asia();
		JunctionTreeAlgorithm algorithm = compile(new NoVirtualNodeFor(net, "S"));
		enter(net);
		if (likelihoodOfB != null) {
			node(net, "B").addLikeliHood(likelihoodOfB);
		}
		algorithm.propagate();
		return net;
	}

	/**
	 * #2923: after observations that can't all be true, every marginal is 0. The findings then looked like "not this
	 * state", so removing the wrong one gave normal looking, wrong numbers.
	 */
	@Test
	public void removingAnImpossibleObservationGivesTheRightNumbers() throws Exception {
		ProbabilisticNetwork net = asia();
		JunctionTreeAlgorithm algorithm = compile(new JunctionTreeAlgorithm(net));
		// E is "T or L": E = no with T = yes is impossible
		node(net, "T").addFinding(0);
		node(net, "E").addFinding(1);
		try {
			algorithm.propagate();
		} catch (RuntimeException e) {
			// refusing impossible evidence is fine here too; the findings must stay
		}
		assertTrue(node(net, "T").hasEvidence());
		assertEquals(0, node(net, "T").getEvidence());
		node(net, "E").resetEvidence();
		algorithm.propagate();

		ProbabilisticNetwork expected = asia();
		JunctionTreeAlgorithm fresh = compile(new JunctionTreeAlgorithm(expected));
		node(expected, "T").addFinding(0);
		fresh.propagate();
		assertSame(expected, net);
	}

	/** The memory of the node itself. */
	@Test
	public void kindsOfFinding() throws Exception {
		TreeVariable t = node(asia(), "T");
		t.initMarginalList();
		assertFalse(t.isNegativeFinding());
		t.addFinding(1, true);
		assertTrue(t.isNegativeFinding());
		t.setMarginalAt(1, .4f);
		assertTrue("the marginals don't count", t.isNegativeFinding());
		TreeVariable copy = ((ProbabilisticNode) t).basicClone();
		assertTrue("a copy keeps it", copy.isNegativeFinding());
		t.addFinding(1);
		t.setMarginalAt(1, 0f);
		assertFalse(t.isNegativeFinding());
		t.addFinding(0, true);
		t.addLikeliHood(new float[] { .2f, .3f });
		assertFalse("a likelihood is not a negative finding", t.isNegativeFinding());
		t.addFinding(0, true);
		t.resetEvidence();
		assertFalse(t.isNegativeFinding());
	}
}
