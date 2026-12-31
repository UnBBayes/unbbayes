package edu.gmu.ace.scicast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import junit.framework.TestCase;

/**
 * After a resolution a new question can take the identifier of another one, so two asset nodes can have one identifier and are equal by
 * it. Their hash codes have to stay apart, or a map puts both on one key and the cash under assumptions depends on their order
 * (UnBBayes#37).
 */
public class CashAfterResolveTest extends TestCase {

	public void testCashDoesNotDependOnTheOrderOfTheAssumptions() {
		MarkovEngineImpl engine = (MarkovEngineImpl) MarkovEngineImpl.getInstance((float) Math.E, (float) (10.0 / Math.log(100)), 0);
		engine.setDefaultInitialAssetTableValue(0f);
		engine.setToDeleteResolvedNode(true);
		engine.initialize();
		engine.setToAddArcsOnlyToProbabilisticNetwork(false);
		long user = 1;
		engine.addCash(null, new Date(), user, 100, "");
		for (long question = 1; question <= 3; question++) {
			engine.addQuestion(null, new Date(), question, 2, null);
		}
		trade(engine, user, 3, .8f);
		engine.resolveQuestion(null, new Date(), 1, 0);
		engine.addQuestion(null, new Date(), 4, 2, null);
		trade(engine, user, 3, .3f);
		trade(engine, user, 4, .9f);

		for (int third = 0; third < 2; third++) {
			for (int fourth = 0; fourth < 2; fourth++) {
				float one = engine.getCash(user, Arrays.asList(3L, 4L), Arrays.asList(third, fourth));
				float other = engine.getCash(user, Arrays.asList(4L, 3L), Arrays.asList(fourth, third));
				assertEquals("states " + third + "," + fourth, one, other, .001f);
			}
		}
	}

	private static void trade(MarkovEngineImpl engine, long user, long question, float first) {
		List<Float> values = new ArrayList<Float>(Arrays.asList(first, 1 - first));
		engine.addTrade(null, new Date(), user + " " + question + " " + first, user, question, values, null, null, true);
	}
}
