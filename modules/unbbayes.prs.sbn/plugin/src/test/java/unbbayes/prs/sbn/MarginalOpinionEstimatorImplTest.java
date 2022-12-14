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
	public static final float ERROR_MARGIN_APPROX = 0.05f;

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

}
