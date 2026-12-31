package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * {@link SecondOrderMonteCarloSampling} and {@link IterativeSecondOrderJunctionTreeSampler} with a finding that a node is not
 * in a state, or with uncertain evidence (#4260). The first took the excluded state, or the first one, for the observed one; the
 * second forgot the finding after the first sample. The
 * counts are so large that the sampled tables hardly differ from the tables of the network.
 */
public class SecondOrderOpenEvidenceTest {

	private static final int SAMPLES = 20000;

	/** About four standard errors of a share of {@link #SAMPLES} samples. */
	private static final double TOLERANCE = 0.015;

	private ProbabilisticNetwork network;
	private ProbabilisticNode a, b;

	/** A &rarr; B, three states each. */
	@Before
	public void build() throws Exception {
		network = new ProbabilisticNetwork("two");
		a = node("A");
		b = node("B");
		network.addEdge(new Edge(a, b));
		table(a, .5f, .3f, .2f);
		table(b, .7f, .2f, .1f, .1f, .6f, .3f, .2f, .2f, .6f);
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < 3; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	private void table(ProbabilisticNode node, float... values) {
		PotentialTable table = node.getProbabilityFunction();
		table.setValues(values);
		PotentialTable counts = (PotentialTable) table.clone();
		for (int i = 0; i < values.length; i++) {
			counts.setValue(i, values[i] * 1e6f);
		}
		network.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName(), counts);
	}

	/** @return the share of the samples in each state of the node */
	private double[] sample(ProbabilisticNode node) {
		return sample(node, new SecondOrderMonteCarloSampling());
	}

	private double[] sample(ProbabilisticNode node, SecondOrderMonteCarloSampling sampling) {
		sampling.setRandom(new Random(4260));
		sampling.start(network, SAMPLES, Long.MAX_VALUE);
		int column = sampling.getSamplingNodeOrderQueue().indexOf((Node) node);
		double[] shares = new double[3];
		for (byte[] row : sampling.getSampledStatesMatrix()) {
			shares[row[column]] += 1. / SAMPLES;
		}
		return shares;
	}

	@Test
	public void theOtherStatesKeepTheirProportions() {
		a.addFinding(0, true);
		assertArrayEquals(new double[] { 0, .6, .4 }, sample(a), TOLERANCE);
		// B follows A, without a finding of its own: .6 * (.1, .6, .3) + .4 * (.2, .2, .6)
		assertArrayEquals(new double[] { .14, .44, .42 }, sample(b), TOLERANCE);
	}

	/** Two at once. The samples have no weights, so a finding changes what comes after its node, not what is before it. */
	@Test
	public void twoSuchFindings() {
		a.addFinding(0, true);
		b.addFinding(2, true);
		assertArrayEquals(new double[] { 0, .6, .4 }, sample(a), TOLERANCE);
		assertArrayEquals(new double[] { .6 / 7 + .4 / 2, .6 * 6 / 7 + .4 / 2, 0 }, sample(b), TOLERANCE);
	}

	/** It has no weights to count the numbers with, so it says so instead of taking the first state for the observed one. */
	@Test
	public void uncertainEvidenceIsRefused() {
		b.addLikeliHood(new float[] { .2f, .3f, .5f });
		try {
			sample(b);
			fail("uncertain evidence needs weights");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"B\"") && e.getMessage().contains("uncertain evidence"));
		}
	}

	/** Its samples follow the answer of the junction tree, so here a finding counts for the nodes before it too. */
	private void assertIterativeSampler(double[] ofA, double[] ofB) {
		new JunctionTreeAlgorithm(network).run();
		b.addFinding(2, true);
		IterativeSecondOrderJunctionTreeSampler sampler = new IterativeSecondOrderJunctionTreeSampler();
		int samples = 2000;
		sampler.start(network, samples);
		double[][] shares = new double[2][3];
		for (byte[] row : sampler.getSampledStatesMatrix()) {
			shares[0][row[sampler.getSamplingNodeOrderQueue().indexOf(a)]] += 1. / samples;
			shares[1][row[sampler.getSamplingNodeOrderQueue().indexOf(b)]] += 1. / samples;
		}
		assertArrayEquals(ofA, shares[0], 0.05); // it draws without a seed: more than four standard errors
		assertArrayEquals(ofB, shares[1], 0.05);
		assertTrue("the finding is still there", b.isNegativeFinding());
	}

	@Test
	public void theIterativeSamplerKeepsTheFindingInEverySample() {
		double rest = .5 * .9 + .3 * .7 + .2 * .4;
		assertIterativeSampler(new double[] { .45 / rest, .21 / rest, .08 / rest }, new double[] { .42 / rest, .32 / rest, 0 });
	}

	/** With small counts the drawn tables differ much from run to run, unless the seed fixes them too (#5008). */
	@Test
	public void theSameSeedDrawsTheSameTables() {
		for (Node node : new Node[] { a, b }) {
			PotentialTable counts = (PotentialTable) network.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName());
			for (int i = 0; i < counts.tableSize(); i++) {
				counts.setValue(i, 1);
			}
		}
		assertArrayEquals(sample(b), sample(b), 0);
	}

	/** With virtual counts of 0, a column without counts says nothing: no samples instead of ones that look certain (#5008). */
	@Test
	public void aColumnWithoutCountsIsRefused() {
		PotentialTable counts = (PotentialTable) network.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "A");
		for (int i = 0; i < counts.tableSize(); i++) {
			counts.setValue(i, 0);
		}
		SecondOrderMonteCarloSampling sampling = new SecondOrderMonteCarloSampling();
		sampling.setInitialVirtualCounts(0);
		try {
			sample(a, sampling);
			fail("nothing says how likely the states are");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"A\""));
		}
	}

	@Test
	public void anObservedStateStaysOne() {
		a.addFinding(1);
		assertArrayEquals(new double[] { 0, 1, 0 }, sample(a), 1e-9);
	}

	@Test
	public void aNodeWithoutAnotherStateIsRefused() {
		table(a, 1, 0, 0);
		a.addFinding(0, true);
		SecondOrderMonteCarloSampling sameTables = new SecondOrderMonteCarloSampling() {
			@Override
			protected void sampleCPT(ProbabilisticNode node, ProbabilisticNetwork net, List<Integer> parents, int[] states) {
				// sampled counts would give the other states a little
			}
		};
		try {
			sample(a, sameTables);
			fail("nothing was left to draw");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"A\"") && e.getMessage().contains("\"s0\""));
		}
	}
}
