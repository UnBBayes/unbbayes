package unbbayes.evaluation;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.evaluation.SamplingEvaluationTest.list;
import static unbbayes.evaluation.SamplingEvaluationTest.quietly;

import java.util.List;

import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * #73: {@link ExactEvaluation} enumerates every combination of the target and evidence states
 * with an int index. When there were more combinations than an int holds, the count silently
 * wrapped: with a binary target and 32 binary evidence nodes (2^33 combinations) it became 0,
 * so the evaluation enumerated nothing and returned a confusion matrix of zeros (PCC 0) as if
 * it were the result; with 31 nodes it became negative and failed with a
 * NegativeArraySizeException. Such a space is far too large to enumerate anyway, so the
 * evaluation now fails at once with an {@link EvaluationException} that says so.
 */
public class ExactEvaluationOverflowTest {

	/** 2^33 combinations, which wrapped to exactly 0 in an int. */
	@Test
	public void testCountWrappingToZeroIsRejected() throws Exception {
		assertRejected(32, "8589934592");
	}

	/** 2^32 combinations, which wrapped to a negative int. */
	@Test
	public void testCountWrappingToNegativeIsRejected() throws Exception {
		assertRejected(31, "4294967296");
	}

	private static void assertRejected(int evidenceNodes, String count) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("wide");
		newUniformNode(net, "T");
		List<String> evidence = list();
		for (int i = 0; i < evidenceNodes; i++) {
			newUniformNode(net, "E" + i);
			evidence.add("E" + i);
		}

		ExactEvaluation exact = new ExactEvaluation();
		try {
			quietly(() -> exact.evaluate(net, list("T"), evidence, true));
			fail("expected an EvaluationException, got PCC " + exact.getEvidenceSetPCC());
		} catch (EvaluationException e) {
			String message = e.getMessage();
			assertTrue(message, message.contains(count));
			assertTrue(message, message.contains(String.valueOf(Integer.MAX_VALUE)));
		}
	}

	private static ProbabilisticNode newUniformNode(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState(name + "0");
		node.appendState(name + "1");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		table.setValue(0, 0.5f);
		table.setValue(1, 0.5f);
		net.addNode(node);
		return node;
	}
}
