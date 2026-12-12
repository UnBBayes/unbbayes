package unbbayes.evaluation;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationException;

public class WetGrassEvaluationTest {
	
	private static IEvaluation evaluationApproximate;
	
	private final float DELTA = .01f;
	private static final float COST_C = 10f;
	private static final float COST_R = 100f;
	private static final float COST_W = 1000f;
	
	/**
	 * Fixed seed for the Monte Carlo sample. With an unseeded sampler the estimates
	 * wander around the expected values and testLCM failed now and then (e.g. 0.351
	 * against 0.34 +- 0.01); a fixed seed makes every run see the same sample (#43).
	 * <p>
	 * The expected values are the exact ones, from ExactEvaluation on this network, rounded
	 * to 4 decimals (#56). They used to be estimates; all were within DELTA of the exact
	 * values, but some were off by up to 0.0032 (MI of Cloudy: 0.035 against 0.0318).
	 * Over 20 seeds at 100,000 trials no confusion matrix entry or PCC checked here was more
	 * than 0.0064 away from its exact value.
	 */
	private static final long SEED = 43L;
	
	@BeforeClass
	public static void oneTimeSetUp() throws Exception {
		boolean computeTime = true;
		long time = 0;
		
		List<String> targetNodeNameList = new ArrayList<String>();
		targetNodeNameList.add("Springler");

		List<String> evidenceNodeNameList = new ArrayList<String>();
		evidenceNodeNameList.add("Cloudy");
		evidenceNodeNameList.add("Rain");
		evidenceNodeNameList.add("Wet");

		String netFileName = "src/test/resources/testCases/evaluation/WetGrass.xml";

		int sampleSize = 100000;

		evaluationApproximate = new FastMCApproximateEvaluation(sampleSize, SEED);
		if (computeTime) {
			time = System.currentTimeMillis();
		}
		evaluationApproximate.evaluate(netFileName, targetNodeNameList,
				evidenceNodeNameList, false);
		if (computeTime) {
			time = System.currentTimeMillis() - time;
			System.out.println("Time to compute evaluation: " + (float)(time)/1000 + " seconds");
		}
		
		List<EvidenceEvaluation> list = evaluationApproximate.getEvidenceEvaluationList();
		for (EvidenceEvaluation evidenceEvaluation : list) {
			if (evidenceEvaluation.getName().equals("Cloudy")) {
				evidenceEvaluation.setCost(COST_C);
			} else if (evidenceEvaluation.getName().equals("Rain")) {
				evidenceEvaluation.setCost(COST_R);
			} else if (evidenceEvaluation.getName().equals("Wet")) {
				evidenceEvaluation.setCost(COST_W);
			}
		}
		
	}
	
	@AfterClass
	public static void oneTimeTearDown() throws Exception {
		evaluationApproximate = null;
	}
	
	@Test
	public void testCM() {
		float[][] cm = evaluationApproximate.getEvidenceSetCM();
		
		// CM
		// [73.71 11.27]
		// [26.29 88.73]
		
		// Columns add to one
		assertEquals(.7371, cm[0][0], DELTA);
		assertEquals(1-.7371, cm[1][0], DELTA);
		assertEquals(.8873, cm[1][1], DELTA);
		assertEquals(1-.8873, cm[0][1], DELTA);
	}
	
	@Test
	public void testPcc() throws EvaluationException {
		
		float pcc = evaluationApproximate.getEvidenceSetPCC();
		
		// Pcc = 81.22
		assertEquals(.8122, pcc, DELTA);
	}
	
	@Test
	public void testBestMarginalImprovement() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		assertTrue(list.get(0).getMarginalImprovement() >= list.get(1).getMarginalImprovement());
		assertTrue(list.get(1).getMarginalImprovement() >= list.get(2).getMarginalImprovement());
	}
	
	@Test
	public void testBestIndividualPcc() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestIndividualPCC();
		
		assertTrue(list.get(0).getIndividualPCC() >= list.get(1).getIndividualPCC());
		assertTrue(list.get(1).getIndividualPCC() >= list.get(2).getIndividualPCC());
	}
	
	@Test
	public void testBestIndividualCostRate() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestIndividualCostRate();
		
		assertTrue(list.get(0).getMarginalCost() >= list.get(1).getMarginalCost());
		assertTrue(list.get(1).getMarginalCost() >= list.get(2).getMarginalCost());
	}
	
	@Test
	public void testMCM() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		// ***Wet***
		EvidenceEvaluation evidenceEvaluation = list.get(0);
		
		assertEquals("Wet", evidenceEvaluation.getName());
		
		float[][] cm = evidenceEvaluation.getMarginalCM();
		
		// MCM
		// [43.33 24.29]
		// [56.67 75.71]
		
		// Columns add to one
		assertEquals(.4333, cm[0][0], DELTA);
		assertEquals(1-.4333, cm[1][0], DELTA);
		assertEquals(.7571, cm[1][1], DELTA);
		assertEquals(1-.7571, cm[0][1], DELTA);
		
		
		
		// ***Rain***
		evidenceEvaluation = list.get(1);
		
		assertEquals("Rain", evidenceEvaluation.getName());
		
		cm = evidenceEvaluation.getMarginalCM();
		
		// MCM
		// [66.70 14.27]
		// [33.30 85.73]
		
		// Columns add to one
		assertEquals(.6670, cm[0][0], DELTA);
		assertEquals(1-.6670, cm[1][0], DELTA);
		assertEquals(.8573, cm[1][1], DELTA);
		assertEquals(1-.8573, cm[0][1], DELTA);
		
		
		
		// ***Cloudy***
		evidenceEvaluation = list.get(2);
		
		assertEquals("Cloudy", evidenceEvaluation.getName());
		
		cm = evidenceEvaluation.getMarginalCM();
		
		// MCM
		// [69.26 13.18]
		// [30.74 86.82]
		
		// Columns add to one
		assertEquals(.6926, cm[0][0], DELTA);
		assertEquals(1-.6926, cm[1][0], DELTA);
		assertEquals(.8682, cm[1][1], DELTA);
		assertEquals(1-.8682, cm[0][1], DELTA);
		
	}
	
	@Test
	public void testMPcc() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		// ***Wet***
		EvidenceEvaluation evidenceEvaluation = list.get(0);
		
		assertEquals("Wet", evidenceEvaluation.getName());
		
		float pcc = evidenceEvaluation.getMarginalPCC();
		
		// MPcc = 59.52
		assertEquals(.5952, pcc, DELTA);
		
		
		
		// ***Rain***
		evidenceEvaluation = list.get(1);
		
		assertEquals("Rain", evidenceEvaluation.getName());
		
		pcc = evidenceEvaluation.getMarginalPCC();
		
		// MPcc = 76.21
		assertEquals(.7621, pcc, DELTA);
		
		
		
		// ***Cloudy***
		evidenceEvaluation = list.get(2);
		
		assertEquals("Cloudy", evidenceEvaluation.getName());
		
		pcc = evidenceEvaluation.getMarginalPCC();
		
		// MPcc = 78.04
		assertEquals(.7804, pcc, DELTA);
		
	}
	
	@Test
	public void testMI() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		// ***Wet***
		EvidenceEvaluation evidenceEvaluation = list.get(0);
		
		assertEquals("Wet", evidenceEvaluation.getName());
		
		float mi = evidenceEvaluation.getMarginalImprovement();
		
		// MI = 21.70
		assertEquals(.2170, mi, DELTA);
		
		
		
		// ***Rain***
		evidenceEvaluation = list.get(1);
		
		assertEquals("Rain", evidenceEvaluation.getName());
		
		mi = evidenceEvaluation.getMarginalImprovement();
		
		// MI = 5.01
		assertEquals(.0501, mi, DELTA);
		
		
		
		// ***Cloudy***
		evidenceEvaluation = list.get(2);
		
		assertEquals("Cloudy", evidenceEvaluation.getName());
		
		mi = evidenceEvaluation.getMarginalImprovement();
		
		// MI = 3.18
		assertEquals(.0318, mi, DELTA);
		
	}
	
	@Test
	public void testLCM() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		// ***Wet***
		EvidenceEvaluation evidenceEvaluation = list.get(0);
		
		assertEquals("Wet", evidenceEvaluation.getName());
		
		float[][] cm = evidenceEvaluation.getIndividualLCM();
		
		// LCM
		// [40.29 25.59]
		// [59.71 74.41]
		
		// Columns add to one
		assertEquals(.4029, cm[0][0], DELTA);
		assertEquals(1-.4029, cm[1][0], DELTA);
		assertEquals(.7441, cm[1][1], DELTA);
		assertEquals(1-.7441, cm[0][1], DELTA);
		
		
		
		// ***Rain***
		evidenceEvaluation = list.get(1);
		
		assertEquals("Rain", evidenceEvaluation.getName());
		
		cm = evidenceEvaluation.getIndividualLCM();
		
		// LCM
		// [34.80 27.94]
		// [65.20 72.06]
		// The expected value used to be 34.0, which made the first column add to 99 and sat
		// at the edge of DELTA: the exact value is 0.3480, so unseeded runs failed now and
		// then with values like 0.351 (#43).
		
		// Columns add to one
		assertEquals(.3480, cm[0][0], DELTA);
		assertEquals(1-.3480, cm[1][0], DELTA);
		assertEquals(.7206, cm[1][1], DELTA);
		assertEquals(1-.7206, cm[0][1], DELTA);
		
		
		
		// ***Cloudy***
		evidenceEvaluation = list.get(2);
		
		assertEquals("Cloudy", evidenceEvaluation.getName());
		
		cm = evidenceEvaluation.getIndividualLCM();
		
		// LCM
		// [43.33 24.29]
		// [56.67 75.71]
		
		// Columns add to one
		assertEquals(.4333, cm[0][0], DELTA);
		assertEquals(1-.4333, cm[1][0], DELTA);
		assertEquals(.7571, cm[1][1], DELTA);
		assertEquals(1-.7571, cm[0][1], DELTA);
		
	}
	
	@Test
	public void testLPcc() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		// ***Wet***
		EvidenceEvaluation evidenceEvaluation = list.get(0);
		
		assertEquals("Wet", evidenceEvaluation.getName());
		
		float pcc = evidenceEvaluation.getIndividualPCC();
		
		// Pcc = 57.35
		assertEquals(.5735, pcc, DELTA);
		
		
		
		// ***Rain***
		evidenceEvaluation = list.get(1);
		
		assertEquals("Rain", evidenceEvaluation.getName());
		
		pcc = evidenceEvaluation.getIndividualPCC();
		
		// Pcc = 53.43
		assertEquals(.5343, pcc, DELTA);
		
		
		
		// ***Cloudy***
		evidenceEvaluation = list.get(2);
		
		assertEquals("Cloudy", evidenceEvaluation.getName());
		
		pcc = evidenceEvaluation.getIndividualPCC();
		
		// Pcc = 59.52
		assertEquals(.5952, pcc, DELTA);
		
	}
	
	@Test
	public void testCostRatio() throws EvaluationException {
		List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
		
		// ***Wet***
		EvidenceEvaluation evidenceEvaluation = list.get(0);
		
		assertEquals("Wet", evidenceEvaluation.getName());
		
		float cost = COST_W;
		
		assertEquals(cost, evidenceEvaluation.getCost(), 0);
		
		assertEquals(.5735/cost, evidenceEvaluation.getIndividualPCC()/evidenceEvaluation.getCost(), DELTA/cost);
		
		
		
		// ***Rain***
		evidenceEvaluation = list.get(1);
		
		assertEquals("Rain", evidenceEvaluation.getName());
		
		cost = COST_R;
		
		assertEquals(cost, evidenceEvaluation.getCost(), 0);
		
		assertEquals(.5343/cost, evidenceEvaluation.getIndividualPCC()/evidenceEvaluation.getCost(), DELTA/cost);
		
		
		
		// ***Cloudy***
		evidenceEvaluation = list.get(2);
		
		assertEquals("Cloudy", evidenceEvaluation.getName());
		
		cost = COST_C;
		
		assertEquals(cost, evidenceEvaluation.getCost(), 0);
		
		assertEquals(.5952/cost, evidenceEvaluation.getIndividualPCC()/evidenceEvaluation.getCost(), DELTA/cost);
		
	}

}
