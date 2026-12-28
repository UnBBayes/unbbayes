package unbbayes.evaluation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.evaluation.SamplingEvaluationTest.STANDARD_ERRORS;
import static unbbayes.evaluation.SamplingEvaluationTest.assertCMEquals;
import static unbbayes.evaluation.SamplingEvaluationTest.list;
import static unbbayes.evaluation.SamplingEvaluationTest.load;
import static unbbayes.evaluation.SamplingEvaluationTest.minPrior;
import static unbbayes.evaluation.SamplingEvaluationTest.quietly;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Checks {@link FastLWApproximateEvaluation} when the network has findings, which the GUI
 * evaluation dialog sets from its "condition" column: the sample is drawn given them, and the
 * confusion matrices must be those of the network given them (#61).
 */
public class FastLWApproximateEvaluationTest {

	private static final String ASIA = "src/test/resources/testCases/asia.net";

	/**
	 * Asia, target "Has lung cancer" (L) from A, S and X, given the finding "Dyspnoea" (D) =
	 * yes, every metric, against the exact matrices given D = yes.
	 * <p>
	 * The old estimator was off by -0.068 in PCC here even with 1,000,000 trials: it combined
	 * P(e | T, D=yes), estimated from the weighted sample, with the prior P(T) instead of
	 * P(T | D=yes) (besides the resubstitution bias of #56, and float sums of the weights).
	 * <p>
	 * Tolerance: D is a leaf, so the likelihood weighting sample draws every other node from
	 * its prior and weighs each trial by P(D=yes | B, E), which is 0.9, 0.8, 0.7 or 0.1 in
	 * asia.net. Column j is a weighted mean of values in [0, 1] over about N_j = n P(L=j)
	 * trials, so its standard error is at most 0.5/sqrt(ESS_j), and with weights in [a, b] the
	 * effective sample size ESS_j is at least 4ab/(a+b)^2 N_j = 0.36 N_j.
	 */
	@Test
	public void testMatchesExactMatricesGivenTheFindings() throws Exception {
		String targetName = "L";
		List<String> evidenceNames = list("A", "S", "X");
		int sampleSize = 200000;

		ProbabilisticNetwork net = load(ASIA);
		double delta = STANDARD_ERRORS * 0.5
				/ Math.sqrt(0.36 * sampleSize * minPrior(net, targetName));
		// As the GUI does: a finding on the compiled network, without propagating it.
		((ProbabilisticNode) net.getNode("D")).addFinding(0);
		FastLWApproximateEvaluation approximate = new FastLWApproximateEvaluation(sampleSize, 61L);
		quietly(() -> approximate.evaluate(net, list(targetName), evidenceNames, false));

		ProbabilisticNetwork exactNet = load(ASIA);
		assertCMEquals("evidence set", exactCM(exactNet, targetName, evidenceNames, "D", 0),
				approximate.getEvidenceSetCM(), delta);
		assertEquals("PCC", pcc(exactCM(exactNet, targetName, evidenceNames, "D", 0)),
				approximate.getEvidenceSetPCC(), delta);
		for (EvidenceEvaluation a : approximate.getEvidenceEvaluationList()) {
			List<String> marginal = list(evidenceNames.toArray(new String[0]));
			marginal.remove(a.getName());
			assertCMEquals(a.getName() + " individual",
					exactCM(exactNet, targetName, list(a.getName()), "D", 0), a.getIndividualLCM(), delta);
			assertCMEquals(a.getName() + " marginal",
					exactCM(exactNet, targetName, marginal, "D", 0), a.getMarginalCM(), delta);
		}
	}

	/**
	 * The reference of the test above, {@link #exactCM}, gives the matrices of
	 * {@link ExactEvaluation} when there is no finding.
	 */
	@Test
	public void testExactReferenceMatchesExactEvaluation() throws Exception {
		List<String> evidenceNames = list("A", "S", "X");
		ExactEvaluation exact = new ExactEvaluation();
		quietly(() -> exact.evaluate(load(ASIA), list("L"), evidenceNames, true));
		assertCMEquals("evidence set", exact.getEvidenceSetCM(),
				exactCM(load(ASIA), "L", evidenceNames, null, 0), 1e-5);
	}

	/** The finding "D is not yes" gives the matrices of "D is no" (#4260); it used to give those of "D is yes". */
	@Test
	public void testNotThisStateIsACondition() throws Exception {
		List<String> evidenceNames = list("A", "S", "X");
		int sampleSize = 200000;
		ProbabilisticNetwork net = load(ASIA);
		double delta = STANDARD_ERRORS * 0.5 / Math.sqrt(0.36 * sampleSize * minPrior(net, "L")); // weights 0.1 to 0.9, as above
		((ProbabilisticNode) net.getNode("D")).addFinding(0, true);
		FastLWApproximateEvaluation approximate = new FastLWApproximateEvaluation(sampleSize, 4260L);
		quietly(() -> approximate.evaluate(net, list("L"), evidenceNames, false));
		ProbabilisticNetwork exactNet = load(ASIA);
		float[][] exact = exactCM(exactNet, "L", evidenceNames, "D", 1);
		assertCMEquals("evidence set", exact, approximate.getEvidenceSetCM(), delta);
		assertEquals("PCC", pcc(exact), approximate.getEvidenceSetPCC(), delta);
		assertTrue("the wrong condition would show", Math.abs(pcc(exact) - pcc(exactCM(exactNet, "L", evidenceNames, "D", 0))) > delta);
	}

	/** Uncertain evidence on D (#4260). In the exact network it is the first state of an extra node below D. */
	@Test
	public void testUncertainEvidenceIsACondition() throws Exception {
		List<String> evidenceNames = list("A", "S", "X");
		int sampleSize = 200000;
		float[] numbers = { .2f, .9f };
		ProbabilisticNetwork net = load(ASIA);
		double delta = STANDARD_ERRORS * 0.5 / Math.sqrt(0.36 * sampleSize * minPrior(net, "L")); // weights 0.2 to 0.9, as above
		((ProbabilisticNode) net.getNode("D")).addLikeliHood(numbers);
		FastLWApproximateEvaluation approximate = new FastLWApproximateEvaluation(sampleSize, 4260L);
		quietly(() -> approximate.evaluate(net, list("L"), evidenceNames, false));
		ProbabilisticNetwork exactNet = load(ASIA);
		ProbabilisticNode report = new ProbabilisticNode();
		report.setName("report");
		report.appendState("this");
		report.appendState("other");
		report.getProbabilityFunction().addVariable(report);
		exactNet.addNode(report);
		exactNet.addEdge(new Edge(exactNet.getNode("D"), report));
		report.getProbabilityFunction().setValues(new float[] { numbers[0], 1 - numbers[0], numbers[1], 1 - numbers[1] });
		float[][] exact = exactCM(exactNet, "L", evidenceNames, "report", 0);
		assertCMEquals("evidence set", exact, approximate.getEvidenceSetCM(), delta);
		assertEquals("PCC", pcc(exact), approximate.getEvidenceSetPCC(), delta);
		assertTrue("the first state would show", Math.abs(pcc(exact) - pcc(exactCM(load(ASIA), "L", evidenceNames, "D", 0))) > delta);
	}

	/** Programs that extend the class still find the observed states, and only these (#4260). */
	@Test
	@SuppressWarnings("deprecation")
	public void testConditionsHoldTheObservedStates() throws Exception {
		ProbabilisticNetwork net = load(ASIA);
		TreeVariable observed = (TreeVariable) net.getNode("D");
		observed.addFinding(1);
		((TreeVariable) net.getNode("S")).addFinding(0, true);
		((TreeVariable) net.getNode("X")).addLikeliHood(new float[] { .2f, .9f });
		FastLWApproximateEvaluation evaluation = new FastLWApproximateEvaluation(1000, 4260L);
		quietly(() -> evaluation.evaluate(net, list("L"), list("A"), false));
		assertEquals(Collections.singletonMap(observed, 1), evaluation.conditions);
	}

	/** Its exact part has no place for numbers that depend on another node, so it says so (#4260). */
	@Test
	public void testDependentEvidenceIsRefused() throws Exception {
		ProbabilisticNetwork net = load(ASIA);
		((ProbabilisticNode) net.getNode("D")).addLikeliHood(new float[] { .2f, .9f, .5f, .5f }, Arrays.asList((INode) net.getNode("E")));
		try {
			new FastLWApproximateEvaluation(100, 4260L).evaluate(net, list("L"), list("A"), false);
			fail("the numbers depend on E");
		} catch (EvaluationException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(" D "));
		}
	}

	/**
	 * Computes CM[i][j] = SUM_e P(T=i | e, c) P(e | T=j, c) by enumerating every evidence
	 * configuration e, with the junction tree: P(e | c) by the chain rule, and
	 * P(e | T=j, c) = P(T=j | e, c) P(e | c) / P(T=j | c).
	 * @param conditionName the node of the finding c, or null for none.
	 */
	private static float[][] exactCM(ProbabilisticNetwork net, String targetName,
			List<String> evidenceNames, String conditionName, int conditionState) throws Exception {
		TreeVariable target = (TreeVariable) net.getNode(targetName);
		TreeVariable condition = conditionName == null ? null : (TreeVariable) net.getNode(conditionName);
		TreeVariable[] evidence = new TreeVariable[evidenceNames.size()];
		int configurations = 1;
		for (int k = 0; k < evidence.length; k++) {
			evidence[k] = (TreeVariable) net.getNode(evidenceNames.get(k));
			configurations *= evidence[k].getStatesSize();
		}
		int states = target.getStatesSize();
		net.compile();
		if (condition != null) {
			condition.addFinding(conditionState);
			net.updateEvidences();
		}
		double[] targetGivenCondition = new double[states];
		for (int i = 0; i < states; i++) {
			targetGivenCondition[i] = target.getMarginalAt(i);
		}
		double[][] cm = new double[states][states];
		for (int c = 0; c < configurations; c++) {
			net.initialize();
			if (condition != null) {
				condition.addFinding(conditionState);
			}
			double evidenceProbability = 1;
			int rest = c;
			for (int k = 0; k < evidence.length; k++) {
				int state = rest % evidence[k].getStatesSize();
				rest /= evidence[k].getStatesSize();
				net.updateEvidences();
				evidenceProbability *= evidence[k].getMarginalAt(state);
				if (evidenceProbability == 0) {
					break;
				}
				evidence[k].addFinding(state);
			}
			if (evidenceProbability == 0) {
				continue;
			}
			net.updateEvidences();
			for (int i = 0; i < states; i++) {
				for (int j = 0; j < states; j++) {
					cm[i][j] += target.getMarginalAt(i) * target.getMarginalAt(j)
							* evidenceProbability / targetGivenCondition[j];
				}
			}
		}
		net.initialize();
		float[][] result = new float[states][states];
		for (int i = 0; i < states; i++) {
			for (int j = 0; j < states; j++) {
				result[i][j] = (float) cm[i][j];
			}
		}
		return result;
	}

	private static double pcc(float[][] cm) {
		double sum = 0;
		for (int i = 0; i < cm.length; i++) {
			sum += cm[i][i];
		}
		return sum / cm.length;
	}
}
