package unbbayes.simulation.likelihoodweighting.inference;

import unbbayes.simulation.likelihoodweighting.sampling.SecondOrderLikelihoodWeightingSampling;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.apache.commons.math3.distribution.BetaDistribution;
import org.apache.commons.math3.random.RandomGenerator;
import org.apache.commons.math3.random.Well19937c;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.SecondOrderLikelihoodWeighting;

/**
 * The second-order answer with a finding: the tables that are drawn count as much as the finding speaks for them (#4325).
 * The columns of a count table are independent Dirichlet distributions with the counts plus one, so the right probability is
 * the one of the network whose tables are (count + 1) / (column sum + states).
 * <p>
 * Each test draws enough tables for its tolerance to be several standard errors.
 */
public class SecondOrderWeightedTablesTest {

	/** The tables are few here, 100, so the answer varies: the tolerance is several times that. */
	@Test
	public void aRareCauseWithTheDefaultSettings() throws Exception {
		assertEquals(0.009 / 0.0189, yesOfA(1_000_000, 10_000, 990_000, 900_000, 100_000, 10_000, 990_000, 0, 0), 0.15);
	}

	@Test
	public void aRareCause() throws Exception {
		// B is yes with 0.01 if A is no
		assertEquals(0.009 / 0.0189, yesOfA(1_000_000, 10_000, 990_000, 900_000, 100_000, 10_000, 990_000, 100, 4000), 0.04);
		// B is almost never yes if A is no
		assertEquals(0.9999, yesOfA(1_000_000, 10_000, 990_000, 900_000, 100_000, 0, 1_000_000, 100, 4000), 0.02);
	}

	/** With few counts, the finding changes what is known about the tables; the network's own tables don't count. */
	@Test
	public void fewCounts() throws Exception {
		// P(A = yes) = 2/12; P(B = yes | A = yes) = 4/6; P(B = yes | A = no) = 1/6
		double right = (2.0 / 12 * 4 / 6) / (2.0 / 12 * 4 / 6 + 10.0 / 12 * 1 / 6);
		// one table of 100 samples each, as by default: every column a sample uses is drawn, also after the first sample
		assertEquals(right, yesOfA(10, 1, 9, 3, 1, 0, 4, 100, 4000), 0.03);
	}

	/** The standard deviation over the tables, each counted as much as the finding speaks for it. */
	@Test
	public void standardDeviationWithFewCounts() throws Exception {
		// the same answer drawn here: each column of the counts is a Beta distribution. The finding speaks much more for some
		// tables than for others: counting all tables alike would give 0.21 instead of 0.13
		RandomGenerator random = new Well19937c(17);
		BetaDistribution a = new BetaDistribution(random, 1, 10);
		BetaDistribution ifYes = new BetaDistribution(random, 31, 1);
		BetaDistribution ifNo = new BetaDistribution(random, 1, 101);
		double total = 0, sum = 0, squares = 0;
		for (int i = 0; i < 200_000; i++) {
			double pA = a.sample();
			double yesAndB = pA * ifYes.sample();
			double weight = yesAndB + (1 - pA) * ifNo.sample(); // P(B = yes) with this table
			total += weight;
			sum += yesAndB;
			squares += yesAndB * yesAndB / weight;
		}
		double deviation = Math.sqrt(squares / total - (sum / total) * (sum / total));

		ProbabilisticNetwork network = answer(9, 0, 9, 30, 0, 0, 100, 1000, 2000);
		ProbabilisticNode node = (ProbabilisticNode) network.getNode("A");
		assertEquals(deviation, node.getStandardDeviation()[0], 0.02);
	}

	/** With few counts the drawn tables differ much from run to run, unless the seed fixes them too (#5008). */
	@Test
	public void theSameSeedDrawsTheSameTables() throws Exception {
		assertEquals(yesOfA(10, 1, 9, 3, 1, 0, 4, 100, 100), yesOfA(10, 1, 9, 3, 1, 0, 4, 100, 100), 0);
	}

	/** With virtual counts of 0, a column without counts says nothing: no answer instead of one that looks certain (#5008). */
	@Test
	public void aColumnWithoutCountsIsRefused() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("one");
		ProbabilisticNode a = node("A");
		network.addNode(a);
		counts(network, a, 0, 0);
		SecondOrderLikelihoodWeighting algorithm = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting
				.getAlgorithmInstance();
		algorithm.setNetwork(network);
		((SecondOrderLikelihoodWeightingSampling) algorithm.getLikelihoodWeightingSampler()).setInitialVirtualCounts(0);
		try {
			algorithm.run();
			fail("nothing says how likely the states are");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"A\""));
		}
	}

	/**
	 * P(A = yes | B = yes) for A &rarr; B, from the counts of A (yes, no) and of B (yes, no) for each state of A. The tables of
	 * the network itself say 0.5 everywhere, which is not what the counts say.
	 * @param samples of each table, or 0 for the default settings
	 * @param tables how many tables; at least {@code samples}, so that no table is drawn again within one. The number of tables
	 *        is also the number of samples after which the algorithm draws a new table ({@code getNumTrialsHyperParam()}).
	 */
	private static double yesOfA(int total, int aYes, int aNo, int bYesIfYes, int bNoIfYes, int bYesIfNo, int bNoIfNo,
			int samples, int tables) throws Exception {
		ProbabilisticNode a = (ProbabilisticNode) answer(total, aYes, aNo, bYesIfYes, bNoIfYes, bYesIfNo, bNoIfNo, samples, tables)
				.getNode("A");
		// the number on the node is the answer, not the one of the last table
		assertEquals(a.getMean()[0], a.getMarginalAt(0), 0.00001);
		return a.getMarginalAt(0);
	}

	/** The network after B = yes, see {@link #yesOfA} */
	private static ProbabilisticNetwork answer(int total, int aYes, int aNo, int bYesIfYes, int bNoIfYes, int bYesIfNo,
			int bNoIfNo, int samples, int tables) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("two");
		ProbabilisticNode a = node("A"), b = node("B");
		network.addNode(a);
		network.addNode(b);
		network.addEdge(new Edge(a, b));
		counts(network, a, aYes, aNo);
		counts(network, b, bYesIfYes, bNoIfYes, bYesIfNo, bNoIfNo);

		SecondOrderLikelihoodWeighting algorithm = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting
				.getAlgorithmInstance();
		algorithm.setNetwork(network);
		algorithm.setRandom(new Random(4325));
		if (samples > 0) {
			algorithm.setNTrials(samples);
			algorithm.setNumTrialsHyperParam(tables);
		}
		algorithm.run();
		b.addFinding(0);
		algorithm.propagate();
		return network;
	}

	private static void counts(ProbabilisticNetwork network, ProbabilisticNode node, float... counts) {
		PotentialTable table = node.getProbabilityFunction();
		PotentialTable countTable = (PotentialTable) table.clone();
		for (int cell = 0; cell < counts.length; cell++) {
			table.setValue(cell, 0.5f);
			countTable.setValue(cell, counts[cell]);
		}
		network.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName(), countTable);
	}

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.initMarginalList();
		return node;
	}
}
