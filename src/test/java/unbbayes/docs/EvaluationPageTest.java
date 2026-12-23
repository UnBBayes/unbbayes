package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.ExactEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Executable example for the documentation page {@code docs/user-guide/evaluation.md} ("Evaluating a
 * network"), issue #151.
 * <p>
 * The page evaluates {@code examples/bn/net/asia.net} with target B (bronchitis) and evidence X, D and S,
 * and quotes the exact values of the probability of correct classification (PCC), the confusion matrix and
 * the MPCC, MI and IPCC columns. The editor's dialog samples the network (likelihood weighting), so its
 * numbers vary a little from run to run; this test computes the exact values with {@link ExactEvaluation},
 * and checks that the dialog's estimator, {@link FastLWApproximateEvaluation}, is close to them at the
 * sample size the page uses.
 * <p>
 * <b>If this test fails, the numbers on that page are out of date.</b> Update its tables in the same PR.
 */
public class EvaluationPageTest {

	private static final String ASIA = "examples/bn/net/asia.net";
	private static final List<String> TARGET = Arrays.asList("B");
	private static final List<String> EVIDENCE = Arrays.asList("X", "D", "S");

	private static ProbabilisticNetwork load() throws Exception {
		File file = new File(System.getProperty("basedir", "."), ASIA);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		net.compile();
		return net;
	}

	/** "Read the results": the exact values in the page's tables, in percent with two decimals. */
	@Test
	public void exactValues() throws Exception {
		ExactEvaluation evaluation = new ExactEvaluation();
		evaluation.evaluate(load(), TARGET, EVIDENCE, false);

		assertPercent("PCC", 74.62, evaluation.getEvidenceSetPCC());
		assertEquals(0f, evaluation.getError(), 0f);

		// Confusion matrix: row = state assigned, column = true state; states yes, no.
		float[][] cm = evaluation.getEvidenceSetCM();
		assertPercent("CM yes|yes", 72.08, cm[0][0]);
		assertPercent("CM yes|no", 22.84, cm[0][1]);
		assertPercent("CM no|yes", 27.92, cm[1][0]);
		assertPercent("CM no|no", 77.16, cm[1][1]);

		// The output table, in the dialog's order (largest MI first).
		Map<String, EvidenceEvaluation> rows = new HashMap<String, EvidenceEvaluation>();
		StringBuilder order = new StringBuilder();
		for (EvidenceEvaluation row : evaluation.getBestMarginalImprovement()) {
			row.setCost(100f);	// the dialog's default cost
			rows.put(row.getName(), row);
			order.append(row.getName());
		}
		assertEquals("row order", "DSX", order.toString());

		assertRow(rows.get("D"), 54.55, 20.07, 73.02, 1.3695);
		assertRow(rows.get("S"), 73.43, 1.19, 54.55, 1.8333);
		assertRow(rows.get("X"), 74.10, 0.52, 50.08, 1.9968);
	}

	/**
	 * "Sample size and error": the dialog's estimator at 100,000 trials is within four standard errors of
	 * the exact PCC, and its Error field (the estimated standard error) is "about 8E-4". A fixed seed keeps
	 * the test repeatable.
	 */
	@Test
	public void dialogEstimateIsClose() throws Exception {
		FastLWApproximateEvaluation evaluation = new FastLWApproximateEvaluation(100000, 151L);
		evaluation.evaluate(load(), TARGET, EVIDENCE, true);
		float error = evaluation.getError();
		assertTrue("Error field \"about 8E-4\" on docs/user-guide/evaluation.md (computed: " + error + ")",
				error > 0.0006f && error < 0.0010f);
		assertEquals("sampled PCC within four errors of the exact 74.62% on docs/user-guide/evaluation.md",
				0.7462, evaluation.getEvidenceSetPCC(), 4 * error + 0.00005);
	}

	private static void assertRow(EvidenceEvaluation row, double mpcc, double mi, double ipcc, double marginalCost)
			throws Exception {
		assertPercent(row.getName() + " MPCC", mpcc, row.getMarginalPCC());
		assertPercent(row.getName() + " MI", mi, row.getMarginalImprovement());
		assertPercent(row.getName() + " IPCC", ipcc, row.getIndividualPCC());
		assertEquals(row.getName() + " Marginal Cost on docs/user-guide/evaluation.md",
				marginalCost, row.getMarginalCost(), 0.00005);
	}

	/** The page shows percentages with two decimals, as the dialog does. */
	private static void assertPercent(String what, double pagePercent, double value) {
		assertEquals(what + " on docs/user-guide/evaluation.md (computed: " + value + ")",
				Math.round(pagePercent * 100), Math.round(value * 10000));
	}
}
