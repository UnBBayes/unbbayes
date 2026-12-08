package unbbayes.prs.sbn.sensitivity;

import static org.junit.Assert.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.Map;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;

/**
 * JUnit test for {@link WhatIfSBNSensitivityAnalysis}
 * 
 * @author Shou Matsumoto
 *
 */
class WhatIfSBNSensitivityAnalysisTest {

	/** Seed of the CPT sampling, so that the statistics checked below are the same on every run (#791). */
	private static final int SEED = 561;

	/**
	 * @return a {@link WhatIfSBNSensitivityAnalysis} whose algorithm samples with {@link #SEED}.
	 *         {@link WhatIfSBNSensitivityAnalysis#getInstance()} uses an unseeded algorithm, so its
	 *         min/max statistics change between runs (#791).
	 */
	private static ISBNSensitivityAnalysis newSeededAnalysis() {
		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setSeed(SEED);
		return WhatIfSBNSensitivityAnalysis.getInstance(algorithm);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeAll
	static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	static void tearDownAfterClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.sensitivity.WhatIfSBNSensitivityAnalysis#run(unbbayes.prs.Graph, java.lang.String, java.lang.String)}
	 * which queries the index of belief mass.
	 */
	@Test
	final void testRun() throws Exception {

		File netFile = new File(getClass().getResource("/DEF.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		ISBNSensitivityAnalysis analysis = newSeededAnalysis();

		Map<String, StatisticalSummary> results = analysis.run(net, "D", "0");

		assertEquals(2, results.size());

		assertTrue(results.keySet().contains("E"));
		assertTrue(results.keySet().contains("F"));

		/**
		 * Expected approximate values: E -> [.0, .27]; F -> [.05, .15];
		 */
		assertEquals(.0, results.get("E").getMin(), .1);
		assertEquals(.27, results.get("E").getMax(), .1);
		assertEquals(.05, results.get("F").getMin(), .1);
		assertEquals(.15, results.get("F").getMax(), .1);
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.sensitivity.WhatIfSBNSensitivityAnalysis#run(unbbayes.prs.Graph, java.lang.String, java.lang.String)}
	 * which queries the index of uncertainty mass.
	 */
	@Test
	final void testRunUncertainty() throws Exception {

		File netFile = new File(getClass().getResource("/DEF.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		ISBNSensitivityAnalysis analysis = newSeededAnalysis();

		// query the uncertainty state "2"
		Map<String, StatisticalSummary> results = analysis.run(net, "D", "2");

		assertEquals(2, results.size());

		assertTrue(results.keySet().contains("E"));
		assertTrue(results.keySet().contains("F"));

		/**
		 * Expected approximate values: E -> [.15, .37]; F -> [.15, .40];
		 */
		assertEquals(.15, results.get("E").getMin(), .15);
		assertEquals(.37, results.get("E").getMax(), .15);
		assertEquals(.15, results.get("F").getMin(), .15);
		assertEquals(.40, results.get("F").getMax(), .15);
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.sensitivity.WhatIfSBNSensitivityAnalysis#run(unbbayes.prs.Graph, java.lang.String, java.lang.String)}
	 * with the expression "b + 0.5u".
	 */
	@Test
	final void testRunExpression() throws Exception {

		File netFile = new File(getClass().getResource("/DEF.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		ISBNSensitivityAnalysis analysis = newSeededAnalysis();

		// query the expression "belief + a*uncertainty", with a = 1/2.
		Map<String, StatisticalSummary> results = analysis.run(net, "D", "b + 0.5u");

		assertEquals(2, results.size());

		assertTrue(results.keySet().contains("E"));
		assertTrue(results.keySet().contains("F"));

		// Compare with expected approximate values of b + au
		assertEquals(0.50495, results.get("E").getMin(), .15);
		assertEquals(0.89375, results.get("E").getMax(), .15);
		assertEquals(0.621, results.get("F").getMin(), .15);
		assertEquals(0.8039, results.get("F").getMax(), .15);
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.sensitivity.WhatIfSBNSensitivityAnalysis#run(unbbayes.prs.Graph, java.lang.String, java.lang.String)}
	 * with the expression "1 - (b0 + b1)", which should be the same results of
	 * {@link #testRunUncertainty()}.
	 */
	@Test
	final void testRunExpression2() throws Exception {

		File netFile = new File(getClass().getResource("/DEF.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		ISBNSensitivityAnalysis analysis = newSeededAnalysis();

		// query the expression "1 - belief - disbelief"
		Map<String, StatisticalSummary> results = analysis.run(net, "D", "1 - (b0 + b1)");

		assertEquals(2, results.size());

		assertTrue(results.keySet().contains("E"));
		assertTrue(results.keySet().contains("F"));

		/**
		 * Expected approximate values are the same of {@link #testRunUncertainty()}
		 */
		assertEquals(.15, results.get("E").getMin(), .15);
		assertEquals(.37, results.get("E").getMax(), .15);
		assertEquals(.15, results.get("F").getMin(), .15);
		assertEquals(.40, results.get("F").getMax(), .15);
	}

}
