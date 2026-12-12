package unbbayes.evaluation;


import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationException;

//TODO ROMMEL - CREATE TEST CASE FOR OTHER EVALUATION ALGORITHMS AND FOR LIKELIHOOD INFERENCE
public class AirIDEvaluationTest {
	
	private static IEvaluation evaluationApproximate;
	
	private final float DELTA = .01f;
	
	/**
	 * Fixed seed for the Monte Carlo sample, as in WetGrassEvaluationTest (#43, #47). It was
	 * chosen (the issue number) before looking at any results. With it every run sees the
	 * same sample instead of a new random one.
	 * <p>
	 * The expected values below are the exact confusion matrix, from ExactEvaluation on this
	 * network (about 6 minutes, see AirIDExactEvaluationTest, which has the same values).
	 * They used to be what the estimator gave at 500,000 trials (PCC 0.7599), which was
	 * optimistic because it took the posterior of the target from the same sample it then
	 * scored (#56). With the exact posterior per sampled evidence, 20 seeds at 500,000 trials
	 * stayed within 0.0032 of the exact value in every entry (PCC standard deviation 0.0004),
	 * well inside DELTA; at 100,000 trials the worst entry was 0.0087 off, too close to DELTA.
	 */
	private static final long SEED = 47L;
	
	@BeforeClass
	public static void oneTimeSetUp() throws Exception {
		boolean computeTime = true;
		long time = 0;
		
		List<String> targetNodeNameList = new ArrayList<String>();
		targetNodeNameList.add("TargetType");

		List<String> evidenceNodeNameList = new ArrayList<String>();
		evidenceNodeNameList.add("UHRR_Confusion");
		evidenceNodeNameList.add("ModulationFrequency");
		evidenceNodeNameList.add("CenterFrequency");
		evidenceNodeNameList.add("PRI");
		evidenceNodeNameList.add("PRF");

		String netFileName = "src/test/resources/testCases/evaluation/AirID.xml";

		int sampleSize = 500000;

		evaluationApproximate = new FastMCApproximateEvaluation(sampleSize, SEED);
		if (computeTime) {
			time = System.currentTimeMillis();
		}
		evaluationApproximate.evaluate(netFileName, targetNodeNameList,
				evidenceNodeNameList, true);
		if (computeTime) {
			time = System.currentTimeMillis() - time;
			System.out.println("Time to compute evaluation: " + (float)(time)/1000 + " seconds");
		}
		
	}
	
	@AfterClass
	public static void oneTimeTearDown() throws Exception {
		evaluationApproximate = null;
	}
	
	@Test
	public void testCM() {
		float[][] cm = evaluationApproximate.getEvidenceSetCM();
		
		// CM (ExactEvaluation)
		// [0.7655 0.1087 0.0353 0.0353 0.0517 0.0586]
		// [0.1087 0.7680 0.0348 0.0348 0.0503 0.0571]
		// [0.0353 0.0348 0.7661 0.1087 0.0517 0.0586]
		// [0.0353 0.0348 0.1087 0.7661 0.0517 0.0586]
		// [0.0258 0.0252 0.0258 0.0258 0.6094 0.1851]
		// [0.0293 0.0286 0.0293 0.0293 0.1851 0.5818]

		// Columns add to one
		assertEquals(.7655, cm[0][0], DELTA);
		assertEquals(.1087, cm[1][0], DELTA);
		assertEquals(.0353, cm[2][0], DELTA);
		assertEquals(.0353, cm[3][0], DELTA);
		assertEquals(.0258, cm[4][0], DELTA);
		assertEquals(.0293, cm[5][0], DELTA);
		
		assertEquals(.1087, cm[0][1], DELTA);
		assertEquals(.7680, cm[1][1], DELTA);
		assertEquals(.0348, cm[2][1], DELTA);
		assertEquals(.0348, cm[3][1], DELTA);
		assertEquals(.0252, cm[4][1], DELTA);
		assertEquals(.0286, cm[5][1], DELTA);
		
		assertEquals(.0353, cm[0][2], DELTA);
		assertEquals(.0348, cm[1][2], DELTA);
		assertEquals(.7661, cm[2][2], DELTA);
		assertEquals(.1087, cm[3][2], DELTA);
		assertEquals(.0258, cm[4][2], DELTA);
		assertEquals(.0293, cm[5][2], DELTA);
		
		assertEquals(.0353, cm[0][3], DELTA);
		assertEquals(.0348, cm[1][3], DELTA);
		assertEquals(.1087, cm[2][3], DELTA);
		assertEquals(.7661, cm[3][3], DELTA);
		assertEquals(.0258, cm[4][3], DELTA);
		assertEquals(.0293, cm[5][3], DELTA);
		
		assertEquals(.0517, cm[0][4], DELTA);
		assertEquals(.0503, cm[1][4], DELTA);
		assertEquals(.0517, cm[2][4], DELTA);
		assertEquals(.0517, cm[3][4], DELTA);
		assertEquals(.6094, cm[4][4], DELTA);
		assertEquals(.1851, cm[5][4], DELTA);
		
		assertEquals(.0586, cm[0][5], DELTA);
		assertEquals(.0571, cm[1][5], DELTA);
		assertEquals(.0586, cm[2][5], DELTA);
		assertEquals(.0586, cm[3][5], DELTA);
		assertEquals(.1851, cm[4][5], DELTA);
		assertEquals(.5818, cm[5][5], DELTA);
	}
	
	@Test
	public void testPcc() throws EvaluationException {
		
		float pcc = evaluationApproximate.getEvidenceSetPCC();
		
		// Pcc = 70.95 (ExactEvaluation: 0.709467)
		assertEquals(.7095, pcc, DELTA);
	}
	
}
