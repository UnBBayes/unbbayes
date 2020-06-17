package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.bn.sensitivity.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm;
import unbbayes.util.Debug;

/**
 * Smoke test on
 * {@link SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithmTest}
 * 
 * @author cardialfly
 */
public class SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithmTest {

	private static boolean debugBkp;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		// force debug mode, but restore after this unit test
		debugBkp = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugBkp);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Uses a 2nd order Bayes net (a BN with counts -- BN whose CPTs represent
	 * Dirichlet distribution) to run a smoke test on
	 * {@link IterativeSecondOrderJunctionTreeAlgorithm}. The BN has the
	 * following structure:
	 * 
	 * <pre>
	 * N1(false,true)   N2(false,true)
	 *       |           |
	 *       V           V
	 *     N3(false,true,state new)
	 * </pre>
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Test
	public void test() throws Exception {
		URL url = getClass().getResource("/N1N2N3_counts.net");
		assertNotNull(url);

		// load the above file
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		ProbabilisticNetwork net = (ProbabilisticNetwork) io
				.load(new File(url.toURI()));
		assertNotNull(net);

		// make sure the loaded net has the expected nodes
		ProbabilisticNode node1 = (ProbabilisticNode) net.getNode("N1");
		ProbabilisticNode node2 = (ProbabilisticNode) net.getNode("N2");
		ProbabilisticNode node3 = (ProbabilisticNode) net.getNode("N3");
		assertNotNull(node1);
		assertNotNull(node2);
		assertNotNull(node3);
		assertEquals(2, node1.getStatesSize());
		assertEquals(2, node2.getStatesSize());
		assertEquals(3, node3.getStatesSize());

		// make sure the loaded net has counts
		PotentialTable countTable1 = (PotentialTable) net
				.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
						+ node1.getName());
		PotentialTable countTable2 = (PotentialTable) net
				.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
						+ node2.getName());
		PotentialTable countTable3 = (PotentialTable) net
				.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
						+ node3.getName());
		assertNotNull(countTable1);
		assertNotNull(countTable2);
		assertNotNull(countTable3);

		// make sure the count table has expected values
		// table of N1
		assertEquals(2, countTable1.tableSize());
		assertEquals(3f, countTable1.getValue(0), 0.00005);
		assertEquals(7f, countTable1.getValue(1), 0.00005);

		// table of N2
		assertEquals(2, countTable2.tableSize());
		assertEquals(10f, countTable2.getValue(0), 0.00005);
		assertEquals(0f, countTable2.getValue(1), 0.00005);

		// table of N3
		assertEquals(2 * 2 * 3, countTable3.tableSize());
		assertEquals(2f, countTable3.getValue(0), 0.00005);
		assertEquals(1f, countTable3.getValue(1), 0.00005);
		assertEquals(0f, countTable3.getValue(2), 0.00005);
		assertEquals(1f, countTable3.getValue(3), 0.00005);
		assertEquals(1f, countTable3.getValue(4), 0.00005);
		assertEquals(1f, countTable3.getValue(5), 0.00005);
		assertEquals(0f, countTable3.getValue(6), 0.00005);
		assertEquals(0f, countTable3.getValue(7), 0.00005);
		assertEquals(2f, countTable3.getValue(8), 0.00005);
		assertEquals(0f, countTable3.getValue(9), 0.00005);
		assertEquals(2f, countTable3.getValue(10), 0.00005);
		assertEquals(0f, countTable3.getValue(11), 0.00005);

		// smoke test on IterativeSecondOrderJunctionTreeAlgorithm
		// run 100 iterations for at most 3 min.
		SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm alg = new SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm(
				net, 100, 3 * 60 * 1000);
		alg.run();

		// marginals should be [0,1] and sum up to 1
		// marginal of node 1
		assertTrue(node1.getMarginalAt(0) >= -0.00005);
		assertTrue(node1.getMarginalAt(0) <= 1.00005);
		assertTrue(node1.getMarginalAt(1) >= -0.00005);
		assertTrue(node1.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, node1.getMarginalAt(0) + node1.getMarginalAt(1),
				0.00005f);

		// marginal of node 2
		assertTrue(node2.getMarginalAt(0) >= -0.00005);
		assertTrue(node2.getMarginalAt(0) <= 1.00005);
		assertTrue(node2.getMarginalAt(1) >= -0.00005);
		assertTrue(node2.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, node2.getMarginalAt(0) + node2.getMarginalAt(1),
				0.00005f);

		// marginal of node 3
		assertTrue(node3.getMarginalAt(0) >= -0.00005);
		assertTrue(node3.getMarginalAt(0) <= 1.00005);
		assertTrue(node3.getMarginalAt(1) >= -0.00005);
		assertTrue(node3.getMarginalAt(1) <= 1.00005);
		assertTrue(node3.getMarginalAt(2) >= -0.00005);
		assertTrue(node3.getMarginalAt(2) <= 1.00005);
		assertEquals(1f, node3.getMarginalAt(0) + node3.getMarginalAt(1)
				+ node3.getMarginalAt(2), 0.00005f);

		// add evidence to node 3
		node3.addFinding(0);

		// propagate evidence
		alg.propagate();

		// sanity check of marginals

		// marginals should be [0,1] and sum up to 1
		// marginal of node 1
		assertTrue(node1.getMarginalAt(0) >= -0.00005);
		assertTrue(node1.getMarginalAt(0) <= 1.00005);
		assertTrue(node1.getMarginalAt(1) >= -0.00005);
		assertTrue(node1.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, node1.getMarginalAt(0) + node1.getMarginalAt(1),
				0.00005f);

		// marginal of node 2
		assertTrue(node2.getMarginalAt(0) >= -0.00005);
		assertTrue(node2.getMarginalAt(0) <= 1.00005);
		assertTrue(node2.getMarginalAt(1) >= -0.00005);
		assertTrue(node2.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, node2.getMarginalAt(0) + node2.getMarginalAt(1),
				0.00005f);

		// marginal of node 3
		assertEquals(1f, node3.getMarginalAt(0), 0.00005f);
		assertEquals(1f, node3.getMarginalAt(0) + node3.getMarginalAt(1)
				+ node3.getMarginalAt(2), 0.00005f);

		// make sure we can extract statistics
		Map<ProbabilisticNode, List<StatisticalSummary>> statMap = ((Map) net
				.getProperty(
						IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME));
		assertNotNull(statMap);
		assertEquals(3, statMap.size());

		// node 3 should have evidence
		List<StatisticalSummary> stat = statMap.get(node3);
		assertNotNull(stat);
		assertEquals(node3.getStatesSize(), stat.size());
		assertEquals(1d, stat.get(0).getMax(), 0.00005);
		assertEquals(1d, stat.get(0).getMean(), 0.00005);
		assertEquals(1d, stat.get(0).getMin(), 0.00005);
		assertEquals(0d, stat.get(0).getStandardDeviation(), 0.00005);
		assertEquals(0d, stat.get(0).getVariance(), 0.00005);

		// N can be defined as either the data counts in BN (10)
		// or the number of iterations
		assertTrue("N = " + stat.get(0).getN(),
				stat.get(0).getN() == alg.getMaxIterations()
						|| stat.get(0).getN() == 10);
		assertEquals((double) stat.get(0).getN(), stat.get(0).getSum(),
				0.00005);

		// sanity check on statistics of marginals
		for (Entry<ProbabilisticNode, List<StatisticalSummary>> entry : statMap
				.entrySet()) {
			ProbabilisticNode node = entry.getKey();
			assertNotNull(node);
			stat = entry.getValue();
			assertNotNull(stat);
			assertEquals(node.toString(), node.getStatesSize(), stat.size());

			// check that statistics about marginals are [0,1]
			for (StatisticalSummary summary : stat) {
				assertTrue(node.toString(), summary.getMax() >= -0.00005);
				assertTrue(node.toString(), summary.getMax() <= 1.00005);
				assertTrue(node.toString(), summary.getMin() >= -0.00005);
				assertTrue(node.toString(), summary.getMin() <= 1.00005);
				assertTrue(node.toString(), summary.getMean() >= -0.00005);
				assertTrue(node.toString(), summary.getMean() <= 1.00005);

				// N can be defined as either the data counts in BN (10)
				// or the number of iterations
				assertTrue("Node = " + node + ", N = " + summary.getN(),
						summary.getN() == alg.getMaxIterations()
								|| summary.getN() == 10);
			}
		}

		// force statistics to be reset
		net.removeProperty(
				IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);

		// do sensitivity analysis given node 2
		float[] likelihood = new float[node2.getStatesSize()];
		// fill with uniform likelihood to indicate that we shall run
		// quasi monte carlo method on this node
		Arrays.fill(likelihood, 1f);
		node2.addLikeliHood(likelihood);

		// run analysis
		alg.propagate();

		// sanity check of marginals

		// marginals should be [0,1] and sum up to 1
		// marginal of node 1
		assertTrue(node1.getMarginalAt(0) >= -0.00005);
		assertTrue(node1.getMarginalAt(0) <= 1.00005);
		assertTrue(node1.getMarginalAt(1) >= -0.00005);
		assertTrue(node1.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, node1.getMarginalAt(0) + node1.getMarginalAt(1),
				0.00005f);

		// marginal of node 2
		assertTrue(node2.getMarginalAt(0) >= -0.00005);
		assertTrue(node2.getMarginalAt(0) <= 1.00005);
		assertTrue(node2.getMarginalAt(1) >= -0.00005);
		assertTrue(node2.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, node2.getMarginalAt(0) + node2.getMarginalAt(1),
				0.00005f);

		// evidence on node 3 must be kept
		assertEquals(1f, node3.getMarginalAt(0), 0.00005f);
		assertEquals(1f, node3.getMarginalAt(0) + node3.getMarginalAt(1)
				+ node3.getMarginalAt(2), 0.00005f);

		// make sure we can extract statistics again
		statMap = ((Map) net.getProperty(
				IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME));
		assertNotNull(statMap);
		assertEquals(3, statMap.size());

		// node 3 should still have evidence
		stat = statMap.get(node3);
		assertNotNull(stat);
		assertEquals(node3.getStatesSize(), stat.size());
		assertEquals(1d, stat.get(0).getMax(), 0.00005);
		assertEquals(1d, stat.get(0).getMean(), 0.00005);
		assertEquals(1d, stat.get(0).getMin(), 0.00005);
		assertEquals(0d, stat.get(0).getStandardDeviation(), 0.00005);
		assertEquals(0d, stat.get(0).getVariance(), 0.00005);

		// node 2 (selected for quasi monte carlo)
		// shall have min = 0 and max = 1
		// (indicating that hard evidence were added artificially).
		stat = statMap.get(node2);
		assertNotNull(stat);
		assertEquals(2, stat.size());
		assertEquals(1d, stat.get(0).getMax(), 0.00005);
		assertEquals(0d, stat.get(0).getMin(), 0.00005);
		assertEquals(1d, stat.get(1).getMax(), 0.00005);
		assertEquals(0d, stat.get(1).getMin(), 0.00005);

		// sanity check on statistics of marginals
		for (Entry<ProbabilisticNode, List<StatisticalSummary>> entry : statMap
				.entrySet()) {
			ProbabilisticNode node = entry.getKey();
			assertNotNull(node);
			stat = entry.getValue();
			assertNotNull(stat);
			assertEquals(node.toString(), node.getStatesSize(), stat.size());

			// check that statistics about marginals are [0,1]
			for (StatisticalSummary summary : stat) {
				assertTrue(node.toString(), summary.getMax() >= -0.00005);
				assertTrue(node.toString(), summary.getMax() <= 1.00005);
				assertTrue(node.toString(), summary.getMin() >= -0.00005);
				assertTrue(node.toString(), summary.getMin() <= 1.00005);
				assertTrue(node.toString(), summary.getMean() >= -0.00005);
				assertTrue(node.toString(), summary.getMean() <= 1.00005);

				// N can be defined as either the data counts in BN (10)
				// or the number of iterations * number of quasi monte-carlo
				// simulations
				// the number of quasi monte carlo is equal to product of states
				// of nodes selected for analysis.
				assertTrue("Node = " + node + ", N = " + summary.getN(),
						summary.getN() == (alg.getMaxIterations()
								* node2.getStatesSize())
								|| summary.getN() == 10);
			}
		}
	}
}
