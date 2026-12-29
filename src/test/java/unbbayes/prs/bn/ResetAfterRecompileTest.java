package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.sensitivity.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm;
import unbbayes.prs.exception.InvalidParentException;

/**
 * A program changes a network and compiles it again: what {@link JunctionTreeAlgorithm#reset()} and
 * {@link JunctionTreeAlgorithm#checkEvidence} put back are the numbers of the last compilation, not of the first one (#3365).
 * Nothing here calls {@link SingleEntityNetwork#setFirstInitialization(boolean)}, except the test that is about it.
 */
public class ResetAfterRecompileTest {

	private static final float DELTA = 1e-5f;

	private ProbabilisticNetwork net;
	private ProbabilisticNode x;
	private ProbabilisticNode y;

	/** X -> Y, with P(X) = 0.2, 0.8 and P(Y=a|X) = 0.9, 0.3: P(Y=a) = 0.42. */
	@Before
	public void setUp() throws InvalidParentException {
		net = new ProbabilisticNetwork("net");
		x = node("X");
		y = node("Y");
		net.addEdge(new Edge(x, y));
		setTable(x, 0.2f, 0.8f);
		setTable(y, 0.9f, 0.1f, 0.3f, 0.7f);
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("a");
		node.appendState("b");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void setTable(ProbabilisticNode node, float... values) {
		assertEquals(values.length, node.getProbabilityFunction().tableSize());
		for (int i = 0; i < values.length; i++) {
			node.getProbabilityFunction().setValue(i, values[i]);
		}
	}

	private JunctionTreeAlgorithm compile() {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		return algorithm;
	}

	private static void assertMarginal(ProbabilisticNode node, float... expected) {
		assertEquals(expected.length, node.getStatesSize());
		for (int i = 0; i < expected.length; i++) {
			assertEquals(node.getName() + ", state " + i, expected[i], node.getMarginalAt(i), DELTA);
		}
	}

	@Test
	public void resetShowsTheNewTable() {
		compile().reset();
		assertMarginal(x, 0.2f, 0.8f);

		setTable(x, 0.7f, 0.3f);
		JunctionTreeAlgorithm algorithm = compile();
		assertMarginal(x, 0.7f, 0.3f);
		algorithm.reset();
		assertMarginal(x, 0.7f, 0.3f);
		assertMarginal(y, 0.72f, 0.28f);
		algorithm.reset();
		assertMarginal(x, 0.7f, 0.3f);
	}

	@Test
	public void theSameAlgorithmCompilesAgain() {
		JunctionTreeAlgorithm algorithm = compile();
		algorithm.reset();
		setTable(x, 0.7f, 0.3f);
		algorithm.run();
		algorithm.reset();
		assertMarginal(x, 0.7f, 0.3f);
		assertMarginal(y, 0.72f, 0.28f);
	}

	@Test
	public void resetAndPropagateAfterAStateWasAdded() {
		compile().reset();
		x.appendState("c");
		setTable(x, 0.5f, 0.3f, 0.2f);
		setTable(y, 0.9f, 0.1f, 0.3f, 0.7f, 0.5f, 0.5f);
		JunctionTreeAlgorithm algorithm = compile();
		algorithm.reset();
		assertMarginal(x, 0.5f, 0.3f, 0.2f);
		assertMarginal(y, 0.64f, 0.36f);
		x.addFinding(2);
		algorithm.propagate();
		assertMarginal(y, 0.5f, 0.5f);
	}

	/** Other changes than a table: an arc or a state less, and an arc more. */
	@Test
	public void resetAfterAnArcWasRemovedAndAddedAgain() throws InvalidParentException {
		JunctionTreeAlgorithm algorithm = compile();
		y.addFinding(0);
		algorithm.propagate();
		algorithm.reset();

		net.removeEdge(net.getEdges().get(0));
		setTable(y, 0.6f, 0.4f);
		compile().reset();
		assertMarginal(x, 0.2f, 0.8f);
		assertMarginal(y, 0.6f, 0.4f);

		net.addEdge(new Edge(x, y));
		setTable(y, 0.5f, 0.5f, 0.1f, 0.9f);
		compile().reset();
		assertMarginal(x, 0.2f, 0.8f);
		assertMarginal(y, 0.18f, 0.82f);
	}

	@Test
	public void resetAfterAStateWasRemoved() {
		x.appendState("c");
		setTable(x, 0.5f, 0.3f, 0.2f);
		setTable(y, 0.9f, 0.1f, 0.3f, 0.7f, 0.5f, 0.5f);
		compile().reset();
		x.removeLastState();
		setTable(x, 0.7f, 0.3f);
		setTable(y, 0.9f, 0.1f, 0.3f, 0.7f);
		compile().reset();
		assertMarginal(x, 0.7f, 0.3f);
		assertMarginal(y, 0.72f, 0.28f);
	}

	@Test
	public void theFindingIsGoneAfterCompileAndReset() {
		JunctionTreeAlgorithm algorithm = compile();
		algorithm.reset();
		y.addFinding(0);
		algorithm.propagate();
		assertMarginal(x, 0.18f / 0.42f, 0.24f / 0.42f);

		algorithm = compile();
		algorithm.reset();
		assertMarginal(x, 0.2f, 0.8f);
		assertMarginal(y, 0.42f, 0.58f);
	}

	/** The first reset after the compilation comes only after a finding was propagated: its numbers aren't the ones to keep. */
	@Test
	public void theFindingIsGoneIfItCameBeforeTheFirstReset() {
		compile().reset();
		setTable(x, 0.7f, 0.3f);
		JunctionTreeAlgorithm algorithm = compile();
		y.addFinding(0);
		algorithm.propagate();
		assertMarginal(x, 0.63f / 0.72f, 0.09f / 0.72f);
		for (int i = 0; i < 2; i++) {
			algorithm.reset();
			assertMarginal(x, 0.7f, 0.3f);
			assertMarginal(y, 0.72f, 0.28f);
		}
	}

	/** Until a compilation works, the last one that did counts. */
	@Test
	public void aFailedCompilationKeepsNoNumbersWithAFinding() {
		JunctionTreeAlgorithm algorithm = compile();
		algorithm.reset();
		y.addFinding(0);
		algorithm.propagate();

		setTable(x, 0.7f, 0.3f);
		try {
			new JunctionTreeAlgorithm(net) {
				@Override
				public List<INode> triangulate(ProbabilisticNetwork network) {
					throw new IllegalStateException("stopped in the middle of the compilation");
				}
			}.run();
			fail("this compilation can't work");
		} catch (IllegalStateException e) {
			// expected
		}
		for (int i = 0; i < 2; i++) {
			algorithm.reset();
			assertMarginal(x, 0.2f, 0.8f);
			assertMarginal(y, 0.42f, 0.58f);
		}

		algorithm.run();
		algorithm.reset();
		assertMarginal(x, 0.7f, 0.3f);
	}

	/** Findings that can't all be true: the nodes go back to the numbers of this compilation, without a reset in between. */
	@Test
	public void impossibleFindingsShowTheNewTable() {
		setTable(y, 1f, 0f, 1f, 0f);
		compile().reset();
		setTable(x, 0.7f, 0.3f);
		JunctionTreeAlgorithm algorithm = compile();
		y.addFinding(1);
		algorithm.propagate();
		try {
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			fail("these findings have no answer");
		} catch (ImpossibleEvidenceException e) {
			assertMarginal(x, 0.7f, 0.3f);
		}
	}

	/**
	 * This algorithm compiles random tables in the middle of a propagation, and with this option it leaves the last ones in the
	 * junction tree: a reset goes back to the numbers of the network's own tables, not to those of a sample.
	 */
	@Test
	public void resetAfterRandomTables() {
		assertResetAfterRandomTables(new IterativeSecondOrderJunctionTreeAlgorithm(), false);
		assertResetAfterRandomTables(new IterativeSecondOrderJunctionTreeAlgorithm(), true);
	}

	/** It has a propagation of its own, which compiles the random tables too. */
	@Test
	public void resetAfterRandomTablesOfTheSensitivityAnalysis() {
		assertResetAfterRandomTables(new SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm(), false);
		assertResetAfterRandomTables(new SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm(), true);
	}

	private void assertResetAfterRandomTables(IterativeSecondOrderJunctionTreeAlgorithm algorithm, boolean isResetFirst) {
		for (ProbabilisticNode node : new ProbabilisticNode[] { x, y }) {
			PotentialTable counts = (PotentialTable) node.getProbabilityFunction().clone();
			for (int i = 0; i < counts.tableSize(); i++) {
				counts.setValue(i, 10 * counts.getValue(i));
			}
			net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName(), counts);
		}
		algorithm.setNetwork(net);
		algorithm.setSeed(7);
		algorithm.setMaxIterations(20);
		algorithm.setToPropagateOnFirstRun(false);
		algorithm.setToPropagateOriginalTableAfterSecondOrderPropagation(false);
		algorithm.run();
		if (isResetFirst) {
			algorithm.reset();
		}
		// the sensitivity analysis doesn't use the seed, so about 1 sample in 50 is too near to the network's own number: draw again
		int draws = 0;
		do {
			if (algorithm instanceof SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm) {
				y.addLikeliHood(new float[] { 1, 1 }); // the node to analyze; without one it does the same as the other algorithm
			}
			algorithm.propagate();
		} while (Math.abs(x.getMarginalAt(0) - 0.2f) <= 0.01f && ++draws < 50);
		assertTrue("the numbers of a sample", Math.abs(x.getMarginalAt(0) - 0.2f) > 0.01f);
		for (int i = 0; i < 2; i++) {
			algorithm.reset();
			assertMarginal(x, 0.2f, 0.8f);
			assertMarginal(y, 0.42f, 0.58f);
		}
	}

	/** The same for the older way to compile, which has code of its own for a network without decisions. */
	@Test
	public void compileOfTheNetwork() throws Exception {
		net.compile();
		net.initialize();
		assertMarginal(x, 0.2f, 0.8f);
		setTable(x, 0.7f, 0.3f);
		net.compile();
		net.initialize();
		assertMarginal(x, 0.7f, 0.3f);
		assertMarginal(y, 0.72f, 0.28f);
	}

	/**
	 * New probabilities that are refused after a finding was propagated: the nodes show what they have without findings, also
	 * if there was no reset since the compilation.
	 */
	@Test
	public void refusedNewProbabilitiesAfterAFinding() throws InvalidParentException {
		ProbabilisticNode z = node("Z");
		setTable(z, 0.6f, 0.4f);
		JunctionTreeAlgorithm algorithm = compile();
		algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		y.addFinding(0);
		algorithm.propagate();
		assertMarginal(x, 0.18f / 0.42f, 0.24f / 0.42f);

		y.resetEvidence();
		y.addLikeliHood(new float[] { 0.6f, 0.4f, 0.1f, 0.9f }, Collections.singletonList((INode) x));
		z.addLikeliHood(new float[] { 0.3f, 0.7f });
		try {
			algorithm.propagate();
			fail("Y's numbers depend on X, so they can't be combined with Z's");
		} catch (ImpossibleEvidenceException e) {
			assertMarginal(x, 0.2f, 0.8f);
		}
	}

	/** Programs that know about the flag set it before they compile, as the window does. */
	@Test
	public void callersThatSetTheFlagGetTheSame() {
		compile().reset();
		setTable(x, 0.7f, 0.3f);
		net.setFirstInitialization(true);
		JunctionTreeAlgorithm algorithm = compile();
		algorithm.reset();
		assertMarginal(x, 0.7f, 0.3f);
		y.addFinding(0);
		algorithm.propagate();
		algorithm.reset();
		assertMarginal(x, 0.7f, 0.3f);
		assertTrue(!y.hasEvidence());
	}
}
