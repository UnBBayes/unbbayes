package unbbayes.prs.bn;

import static org.junit.Assert.fail;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URL;
import java.util.HashMap;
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
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.ResourceController;
import unbbayes.prs.Node;
import unbbayes.util.Debug;

/**
 * Smoke test on {@link IterativeSecondOrderJunctionTreeAlgorithm}
 * 
 * @author cardialfly
 */
public class IterativeSecondOrderJunctionTreeAlgorithmTest {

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

	/** A &rarr; nothing: one node with these counts, propagated without virtual counts. */
	private static IterativeSecondOrderJunctionTreeAlgorithm withCounts(float yes, float no) {
		ProbabilisticNetwork net = new ProbabilisticNetwork("one");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.appendState("yes");
		a.appendState("no");
		a.getProbabilityFunction().addVariable(a);
		a.getProbabilityFunction().setValues(new float[] { .5f, .5f });
		a.initMarginalList();
		net.addNode(a);
		PotentialTable counts = (PotentialTable) a.getProbabilityFunction().clone();
		counts.setValues(new float[] { yes, no });
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "A", counts);
		IterativeSecondOrderJunctionTreeAlgorithm algorithm = new IterativeSecondOrderJunctionTreeAlgorithm();
		algorithm.setNet(net);
		algorithm.setInitialVirtualCounts(0);
		return algorithm;
	}

	/** With virtual counts of 0, a column without counts says nothing: no result instead of one that looks certain. */
	@Test
	public void aColumnWithoutCountsIsRefused() {
		try {
			IterativeSecondOrderJunctionTreeAlgorithm algorithm = withCounts(0, 0);
			algorithm.run();
			algorithm.propagate();
			fail("nothing says how likely the states are");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"A\""));
		}
	}

	/** A finding on a state that was never counted: no table allows it, so there are no means to show. */
	@Test
	public void evidenceThatNoSampleAllowsIsRefused() {
		IterativeSecondOrderJunctionTreeAlgorithm algorithm = withCounts(5, 0);
		algorithm.run();
		((ProbabilisticNode) ((ProbabilisticNetwork) algorithm.getNet()).getNode("A")).addFinding(1);
		try {
			algorithm.propagate();
			fail("no sample allows the evidence");
		} catch (IllegalStateException e) {
			assertEquals(ResourceController.newInstance().getBundle(BnResources.class.getName())
					.getString("secondOrderNoSample"), e.getMessage());
		}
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
		IterativeSecondOrderJunctionTreeAlgorithm alg = new IterativeSecondOrderJunctionTreeAlgorithm();
		alg.setNet(net);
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
		@SuppressWarnings({ "unchecked", "rawtypes" })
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
	}

	/**
	 * Regression test for #178. With
	 * {@link IterativeSecondOrderJunctionTreeAlgorithm#setToPropagateOnFirstRun(boolean)}
	 * on, {@link IterativeSecondOrderJunctionTreeAlgorithm#propagate()} with
	 * evidence used to re-enter itself through {@link JunctionTreeAlgorithm#reset()}
	 * (called by the default listener before each propagation). The nested
	 * call backed up a sampled CPT as the original one, so the net was left
	 * with a random CPT and the marginals were the posterior of that random
	 * CPT. This test checks that the CPTs are restored, that the marginals are
	 * the exact posterior of the original CPTs, and that the summary
	 * statistics hold one value per sample.
	 */
	@Test
	public void testPropagateWithEvidenceRestoresTables() throws Exception {
		URL url = getClass().getResource("/N1N2N3_counts.net");
		assertNotNull(url);

		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO()
				.load(new File(url.toURI()));
		// a second copy of the same net, for the exact posterior
		ProbabilisticNetwork exactNet = (ProbabilisticNetwork) new CountCompatibleNetIO()
				.load(new File(url.toURI()));

		// back up the original CPTs
		Map<String, float[]> originalTables = new HashMap<String, float[]>();
		for (Node node : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node)
					.getProbabilityFunction();
			float[] values = new float[table.tableSize()];
			for (int i = 0; i < values.length; i++) {
				values[i] = table.getValue(i);
			}
			originalTables.put(node.getName(), values);
		}

		int iterations = 50;
		IterativeSecondOrderJunctionTreeAlgorithm alg = new IterativeSecondOrderJunctionTreeAlgorithm(
				net, iterations, 60000);
		alg.setToPropagateOnFirstRun(true);
		alg.run();
		assertTablesEqual(originalTables, net);

		// exact posterior of the original CPTs, with the same evidence
		JunctionTreeAlgorithm exact = new JunctionTreeAlgorithm(exactNet);
		exact.run();
		((ProbabilisticNode) exactNet.getNode("N3")).addFinding(0);
		exact.propagate();

		((ProbabilisticNode) net.getNode("N3")).addFinding(0);

		// propagate more than once, as a user would after each new finding
		for (int run = 0; run < 3; run++) {
			alg.propagate();

			// the CPTs must be the original ones
			assertTablesEqual(originalTables, net);

			// the marginals must be the posterior of the original CPTs
			for (Node node : net.getNodes()) {
				ProbabilisticNode exactNode = (ProbabilisticNode) exactNet
						.getNode(node.getName());
				for (int state = 0; state < node.getStatesSize(); state++) {
					assertEquals("run " + run + ", " + node + ", state " + state,
							exactNode.getMarginalAt(state),
							((ProbabilisticNode) node).getMarginalAt(state),
							0.0001f);
				}
			}

			// the means are averages over the samples of this propagation
			// only (one value per sample, no nested propagation)
			@SuppressWarnings({ "unchecked", "rawtypes" })
			Map<ProbabilisticNode, List<StatisticalSummary>> statMap = ((Map) net
					.getProperty(
							IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME));
			assertNotNull(statMap);
			for (Entry<ProbabilisticNode, List<StatisticalSummary>> entry : statMap
					.entrySet()) {
				double[] means = entry.getKey().getMean();
				assertNotNull(means);
				double sum = 0;
				for (int state = 0; state < entry.getValue().size(); state++) {
					StatisticalSummary summary = entry.getValue().get(state);
					assertEquals(entry.getKey().toString(), iterations,
							summary.getN());
					assertEquals(summary.getMean(), means[state], 0.000001);
					sum += means[state];
				}
				assertEquals(entry.getKey().toString(), 1d, sum, 0.0001);
			}
			assertEquals(1d, net.getNode("N3").getMean()[0], 0.00005);
		}
	}

	private static void assertTablesEqual(Map<String, float[]> expected,
			ProbabilisticNetwork net) {
		for (Entry<String, float[]> entry : expected.entrySet()) {
			PotentialTable table = ((ProbabilisticNode) net
					.getNode(entry.getKey())).getProbabilityFunction();
			assertEquals(entry.getKey(), entry.getValue().length,
					table.tableSize());
			for (int i = 0; i < entry.getValue().length; i++) {
				assertEquals("CPT of " + entry.getKey() + ", cell " + i,
						entry.getValue()[i], table.getValue(i), 0f);
			}
		}
	}

	/** With a seed, repeated propagations of the same net and evidence give the same marginals (#561). */
	@Test
	public void testSeedMakesPropagationReproducible() throws Exception {
		URL url = getClass().getResource("/N1N2N3_counts.net");
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO()
				.load(new File(url.toURI()));
		IterativeSecondOrderJunctionTreeAlgorithm alg = new IterativeSecondOrderJunctionTreeAlgorithm();
		alg.setNet(net);
		alg.run();
		ProbabilisticNode node3 = (ProbabilisticNode) net.getNode("N3");
		alg.setSeed(Integer.valueOf(42));
		assertEquals(Integer.valueOf(42), alg.getSeed());

		node3.addFinding(0);
		alg.propagate();
		double first = sampledMean(net);
		for (int i = 0; i < 3; i++) {
			alg.propagate();
			assertEquals(first, sampledMean(net), 0d);
		}

		// without a seed, results differ between runs
		alg.setSeed(null);
		boolean differs = false;
		for (int i = 0; i < 5 && !differs; i++) {
			alg.propagate();
			differs = sampledMean(net) != first;
		}
		assertTrue(differs);
	}

	/** Mean, over the sampled CPTs, of P(N1 = first state). */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private double sampledMean(ProbabilisticNetwork net) {
		Map<ProbabilisticNode, List<StatisticalSummary>> statMap = (Map) net
				.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
		return statMap.get(net.getNode("N1")).get(0).getMean();
	}
}
