package edu.gmu.ace.scicast;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;

import org.junit.Before;
import org.junit.Test;

/**
 * Adding an arc changes no probability, not even the dependence that trades made between two parents of a question.
 * The cliques of the junction tree hold that dependence; the conditional tables of the nodes can't (issue #4470).
 * The expected numbers come from a joint table of questions 3, 6 and 7 that the test keeps itself.
 */
public class ArcKeepsTradeDependenceTest {

	/** P(3, 6, 7); bit 2 of the index is the state of question 3, bit 1 of question 6, bit 0 of question 7. */
	private final double[] joint = new double[8];

	private MarkovEngineImpl engine;

	/** Two arcs into question 7, each followed by a trade on 7 that assumes a state of the new parent. */
	@Before
	public void tradeOnBothParents() {
		engine = (MarkovEngineImpl) MarkovEngineImpl.getInstance((float) Math.E, (float) (10.0 / Math.log(100)), 0);
		engine.initialize();
		Arrays.fill(joint, 1.0 / 8);
		for (long question : new long[] { 3, 5, 6, 7, 10 }) {
			engine.addQuestion(null, new Date(), question, 2, null);
		}
		addArc(6, 7);
		trade(.84f, 6, 1, 1);
		addArc(3, 7);
		trade(.25f, 3, 0, 2);
		assertJoint();
	}

	@Test
	public void anArcBetweenOtherQuestionsKeepsTheDependence() {
		addArc(5, 10);
		assertJoint();
	}

	/** Here the cliques of 3, 6 and 7 are among those compiled again. */
	@Test
	public void anArcIntoTheTradedQuestionKeepsTheDependence() {
		addArc(10, 7);
		assertJoint();
	}

	/** After these arcs, an old clique of the other questions fits in no clique of a tree compiled from the arcs alone. */
	@Test
	public void arcsAmongOtherQuestionsThatNeedASecondCompilationKeepTheDependence() {
		for (long question = 11; question <= 14; question++) {
			engine.addQuestion(null, new Date(), question, 2, null);
		}
		long[][] arcs = { { 12, 13 }, { 10, 11 }, { 10, 14 }, { 11, 12 }, { 13, 14 }, { 10, 12 } };
		for (long[] arc : arcs) {
			addArc(arc[0], arc[1]);
			assertJoint();
		}
	}

	private void addArc(long parent, long child) {
		engine.addQuestionAssumption(null, new Date(), child, Collections.singletonList(parent), null);
	}

	/**
	 * Sets P(7 = first state | given = state) in the engine, and in the joint table by scaling the cells of that
	 * condition: the probability of the condition and everything outside it stay as they were.
	 * @param bit : the bit of the given question in the index of the joint table
	 */
	private void trade(float probability, long given, int state, int bit) {
		engine.addTrade(null, new Date(), "trade", 0, 7, Arrays.asList(probability, 1 - probability),
				Collections.singletonList(given), Collections.singletonList(state), true);
		double condition = 0;
		double first = 0;
		for (int i = 0; i < joint.length; i++) {
			if ((i >> bit & 1) == state) {
				condition += joint[i];
				first += (i & 1) == 0 ? joint[i] : 0;
			}
		}
		for (int i = 0; i < joint.length; i++) {
			if ((i >> bit & 1) == state) {
				joint[i] *= (i & 1) == 0 ? probability / (first / condition) : (1 - probability) / (1 - first / condition);
			}
		}
	}

	private void assertJoint() {
		for (int i = 0; i < joint.length; i++) {
			assertEquals("cell " + i, joint[i],
					engine.getJointProbability(new ArrayList<Long>(Arrays.asList(3L, 6L, 7L)),
							new ArrayList<Integer>(Arrays.asList(i >> 2 & 1, i >> 1 & 1, i & 1))), 1e-5);
		}
	}
}
