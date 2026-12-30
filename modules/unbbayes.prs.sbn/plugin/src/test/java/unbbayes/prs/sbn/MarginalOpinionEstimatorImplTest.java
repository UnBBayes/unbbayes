package unbbayes.prs.sbn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.sbn.IMarginalOpinionEstimator.IOpinionDTO;

/**
 * Unit test of {@link MarginalOpinionEstimatorImpl}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class MarginalOpinionEstimatorImplTest {

	public static final float ERROR_MARGIN = 0.00005f;
	public static final float ERROR_MARGIN_APPROX = 0.1f;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeAll
	public static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	public static void tearDownAfterClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	public void tearDown() throws Exception {
	}

	/**
	 * This is just a helper method
	 * 
	 * @param marginals
	 * @return just the normalized values of marginals.
	 */
	public List<Float> normalizeMarginals(List<Float> marginals) {
		float sum = 0f;
		for (Float marginal : marginals) {
			sum += marginal;
		}
		List<Float> ret = new ArrayList<>(marginals.size());
		for (Float marginal : marginals) {
			ret.add(marginal.floatValue() / sum);
		}
		return ret;
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.MarginalOpinionEstimatorImpl#getOpinion(unbbayes.prs.INode, java.util.List)}
	 * when evidence := P(E = true) = 100%.
	 */
	@Test
	void testGetOpinion_ETrue() throws Exception {

		// the object to test
		MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();

		// load network
		File netFile = new File(getClass().getResource("/DEF.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		// use old algorithm to estimate means and variance
		IterativeSecondOrderJunctionTreeAlgorithm algorithm = new IterativeSecondOrderJunctionTreeAlgorithm();
		algorithm.setNet(net);
		algorithm.run();

		// add evidence to E = true
		ProbabilisticNode nodeE = (ProbabilisticNode) net.getNode("E");
		nodeE.addFinding(1);
		algorithm.propagate();

		// extract the statistics of E
		List<StatisticalSummary> statsE = toTest.getMarginalStatistics(net, nodeE);

		// extract the statistics of D
		ProbabilisticNode nodeD = (ProbabilisticNode) net.getNode("D");
		List<StatisticalSummary> statsD = toTest.getMarginalStatistics(net, nodeD);

		// extract the statistics of F
		ProbabilisticNode nodeF = (ProbabilisticNode) net.getNode("F");
		List<StatisticalSummary> statsF = toTest.getMarginalStatistics(net, nodeF);

		// calculate marginal opinions of D
		ProbabilisticNode currentNode = nodeD;
		IOpinionDTO opinion = toTest.getOpinion(currentNode, statsD);
		// D is not evidence, so the uncertainty should be non-zero
		assertNotEquals(0f, opinion.getEpistemicUncertainty(), ERROR_MARGIN);
		// marginal opinions should be proportional to classic BN's marginals
		List<Float> normalized = normalizeMarginals(opinion.getMarginals());
		for (int state = 0; state < currentNode.getStatesSize(); state++) {
			assertEquals(currentNode.getMarginalAt(state), normalized.get(state), ERROR_MARGIN_APPROX,
					"State = " + state);
		}

		// calculate marginal opinions of E (evidence)
		currentNode = nodeE;
		opinion = toTest.getOpinion(currentNode, statsE);
		// E is evidence, so the uncertainty should be zero
		assertEquals(0f, opinion.getEpistemicUncertainty(), ERROR_MARGIN);
		// marginal opinions should be proportional to classic BN's marginals
		normalized = normalizeMarginals(opinion.getMarginals());
		for (int state = 0; state < currentNode.getStatesSize(); state++) {
			assertEquals(currentNode.getMarginalAt(state), normalized.get(state), ERROR_MARGIN_APPROX,
					"State = " + state);
		}

		// calculate marginal opinions of F
		currentNode = nodeF;
		opinion = toTest.getOpinion(currentNode, statsF);
		// F is not evidence, so the uncertainty should be non-zero
		assertNotEquals(0f, opinion.getEpistemicUncertainty(), ERROR_MARGIN);
		// marginal opinions should be proportional to classic BN's marginals
		normalized = normalizeMarginals(opinion.getMarginals());
		for (int state = 0; state < currentNode.getStatesSize(); state++) {
			assertEquals(currentNode.getMarginalAt(state), normalized.get(state), ERROR_MARGIN_APPROX,
					"State = " + state);
		}

	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.MarginalOpinionEstimatorImpl#getOpinion(unbbayes.prs.INode, java.util.List)}
	 * when evidence := P(D = true) = 100%.
	 */
	@Test
	void testGetOpinion_DTrue() throws Exception {

		// the object to test
		MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();

		// load network
		File netFile = new File(getClass().getResource("/DEF.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		// use old algorithm to estimate means and variance
		IterativeSecondOrderJunctionTreeAlgorithm algorithm = new IterativeSecondOrderJunctionTreeAlgorithm();
		algorithm.setNet(net);
		algorithm.run();

		// add evidence to D = true
		ProbabilisticNode nodeD = (ProbabilisticNode) net.getNode("D");
		nodeD.addFinding(1);
		algorithm.propagate();

		// extract the statistics of D
		List<StatisticalSummary> statsD = toTest.getMarginalStatistics(net, nodeD);

		// extract the statistics of E
		ProbabilisticNode nodeE = (ProbabilisticNode) net.getNode("E");
		List<StatisticalSummary> statsE = toTest.getMarginalStatistics(net, nodeE);

		// extract the statistics of F
		ProbabilisticNode nodeF = (ProbabilisticNode) net.getNode("F");
		List<StatisticalSummary> statsF = toTest.getMarginalStatistics(net, nodeF);

		// calculate marginal opinions of D (evidence)
		ProbabilisticNode currentNode = nodeD;
		IOpinionDTO opinion = toTest.getOpinion(currentNode, statsD);
		// D is evidence, so the uncertainty should be zero
		assertEquals(0f, opinion.getEpistemicUncertainty(), ERROR_MARGIN);
		// marginal opinions should be proportional to classic BN's marginals
		List<Float> normalized = normalizeMarginals(opinion.getMarginals());
		for (int state = 0; state < currentNode.getStatesSize(); state++) {
			assertEquals(currentNode.getMarginalAt(state), normalized.get(state), ERROR_MARGIN_APPROX,
					"State = " + state);
		}

		// calculate marginal opinions of E
		currentNode = nodeE;
		opinion = toTest.getOpinion(currentNode, statsE);
		// E is not evidence, so the uncertainty should be non-zero
		assertNotEquals(0f, opinion.getEpistemicUncertainty(), ERROR_MARGIN);
		// marginal opinions should be proportional to classic BN's marginals
		normalized = normalizeMarginals(opinion.getMarginals());
		for (int state = 0; state < currentNode.getStatesSize(); state++) {
			assertEquals(currentNode.getMarginalAt(state), normalized.get(state), ERROR_MARGIN_APPROX,
					"State = " + state);
		}

		// calculate marginal opinions of F
		currentNode = nodeF;
		opinion = toTest.getOpinion(currentNode, statsF);
		// F is not evidence, so the uncertainty should be non-zero
		assertNotEquals(0f, opinion.getEpistemicUncertainty(), ERROR_MARGIN);
		// marginal opinions should be proportional to classic BN's marginals
		normalized = normalizeMarginals(opinion.getMarginals());
		for (int state = 0; state < currentNode.getStatesSize(); state++) {
			assertEquals(currentNode.getMarginalAt(state), normalized.get(state), ERROR_MARGIN_APPROX,
					"State = " + state);
		}

	}

	/** A small variance is a finding only if the mean is 0 or 1: 10 % with many cases stays 10 % (#4662). */
	@Test
	void testSmallVarianceIsNotAFinding() {
		MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();
		for (float mean : new float[] { 0.001f, 0.1f, 0.999f }) {
			IOpinionDTO opinion = toTest.getBinomialOpinion(null, mean, mean * (1 - mean) / 100001);
			assertEquals(mean, opinion.getMarginals().get(1), 1e-4f);
			assertEquals(mean, 1 - opinion.getMarginals().get(0), 1e-4f);
			assertEquals(0f, opinion.getEpistemicUncertainty(), 1e-4f);
		}
		// no variance at all: nothing to divide by
		IOpinionDTO opinion = toTest.getBinomialOpinion(null, 0.25f, 0f);
		assertEquals(0.25f, opinion.getMarginals().get(1), 0f);
		assertEquals(0f, opinion.getEpistemicUncertainty(), 0f);
	}

	/** For three states the shares of the beliefs are the means, however noisy each variance is (#4662). */
	@Test
	void testMultinomialSharesAreTheMeans() {
		MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();
		double[] mean = { 0.1, 0.2, 0.7 };
		double[] variance = { 0.00012, 0.00013, 0.00024 };
		List<StatisticalSummary> stats = new ArrayList<>();
		for (int state = 0; state < mean.length; state++) {
			// two samples with this mean and this (sample) variance
			double half = Math.sqrt(variance[state] / 2);
			stats.add(new SummaryStatisticsOf(mean[state] - half, mean[state] + half).summary);
		}
		IOpinionDTO opinion = toTest.getOpinion(null, stats);
		float uncertainty = opinion.getEpistemicUncertainty();
		for (int state = 0; state < mean.length; state++) {
			// each belief is its share minus one case
			assertEquals(mean[state] - uncertainty / 3, opinion.getMarginals().get(state), 1e-5);
		}
	}

	/**
	 * With no state above one case, all is uncertainty: from 0 cases, or just below 0 by sampling noise, a state used to
	 * come out as certain.
	 */
	@Test
	void testAlmostNoCases() {
		MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();
		// the variance of a node with no case at all, and 1 % more and less
		for (double factor : new double[] { 0.99, 1, 1.01 }) {
			List<StatisticalSummary> stats = new ArrayList<>();
			for (double mean : new double[] { 0.2, 0.3, 0.5 }) {
				double half = Math.sqrt(factor * mean * (1 - mean) / 2);
				stats.add(new SummaryStatisticsOf(mean - half, mean + half).summary);
			}
			IOpinionDTO opinion = toTest.getOpinion(null, stats);
			assertEquals(List.of(0f, 0f, 0f), opinion.getMarginals(), "factor " + factor);
			assertEquals(1f, opinion.getEpistemicUncertainty(), 0f, "factor " + factor);
		}
	}

	/** The same for two states, which have a method of their own (#4935), with either base rate. */
	@Test
	void testAlmostNoCasesOfTwoStates() {
		for (boolean priorAsBaseRate : new boolean[] { false, true }) {
			MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();
			toTest.setApplyBaseRateAsPriorProbability(priorAsBaseRate);
			// the variance of a node with no case at all, and 1 % more and less
			for (double factor : new double[] { 0.99, 1, 1.01 }) {
				List<StatisticalSummary> stats = new ArrayList<>();
				for (double mean : new double[] { 0.25, 0.75 }) {
					double half = Math.sqrt(factor * mean * (1 - mean) / 2);
					stats.add(new SummaryStatisticsOf(mean - half, mean + half).summary);
				}
				IOpinionDTO opinion = toTest.getOpinion(null, stats);
				assertEquals(List.of(0f, 0f), opinion.getMarginals(), "factor " + factor);
				assertEquals(1f, opinion.getEpistemicUncertainty(), 0f, "factor " + factor);
			}
		}
	}

	/** A belief above 1 is rounded to 1, and the others to 0; it used to become 0 itself. */
	@Test
	void testBeliefAboveOne() {
		MarginalOpinionEstimatorImpl toTest = (MarginalOpinionEstimatorImpl) MarginalOpinionEstimatorImpl.getInstance();
		List<Float> alphas = List.of(5f, -1f, -1f);
		IOpinionDTO opinion = toTest.calculateMultinomialOpinionBeliefsAndUncertainty(alphas);
		assertEquals(List.of(1f, 0f, 0f), opinion.getMarginals());
		assertEquals(0f, opinion.getEpistemicUncertainty(), 0f);
	}

	/** The mean and variance of some samples. */
	private static final class SummaryStatisticsOf {
		private final org.apache.commons.math3.stat.descriptive.SummaryStatistics summary = new org.apache.commons.math3.stat.descriptive.SummaryStatistics();

		private SummaryStatisticsOf(double... samples) {
			for (double sample : samples) {
				summary.addValue(sample);
			}
		}
	}

}
