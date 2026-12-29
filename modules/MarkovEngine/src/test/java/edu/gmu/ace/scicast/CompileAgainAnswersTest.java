package edu.gmu.ace.scicast;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/**
 * The engine keeps its trades in the junction tree and compiles again while it runs, so the repair of issue #3923 leaves its
 * tree alone. Its probabilities are compared with a joint table of all questions worked out here: a new question is
 * independent, a trade reweights the states of one question, an arc changes nothing and a resolved question is conditioned
 * on and leaves the table.
 */
public class CompileAgainAnswersTest {

	/** The joint probability of the states of binary questions: bit i of the index is the state of question ids.get(i). */
	private static final class Joint {
		private final List<Long> ids = new ArrayList<Long>();
		private double[] table = { 1 };

		void add(long id) {
			double[] bigger = new double[table.length * 2];
			for (int c = 0; c < bigger.length; c++) {
				bigger[c] = table[c % table.length] / 2;
			}
			table = bigger;
			ids.add(id);
		}

		double probabilityOfFirst(long id) {
			int bit = ids.indexOf(id);
			double sum = 0;
			for (int c = 0; c < table.length; c++) {
				sum += (c >> bit & 1) == 0 ? table[c] : 0;
			}
			return sum;
		}

		void trade(long id, double first) {
			int bit = ids.indexOf(id);
			double old = probabilityOfFirst(id);
			for (int c = 0; c < table.length; c++) {
				table[c] *= (c >> bit & 1) == 0 ? first / old : (1 - first) / (1 - old);
			}
		}

		void resolve(long id, int state) {
			int bit = ids.indexOf(id);
			double[] smaller = new double[table.length / 2];
			double sum = 0;
			for (int c = 0; c < smaller.length; c++) {
				smaller[c] = table[(c & (1 << bit) - 1) | (c >> bit << bit + 1) | state << bit];
				sum += smaller[c];
			}
			for (int c = 0; c < smaller.length; c++) {
				smaller[c] /= sum;
			}
			table = smaller;
			ids.remove(bit);
		}
	}

	private static void compare(MarkovEngineImpl engine, Joint joint, String step) {
		for (long id : joint.ids) {
			assertEquals("question " + id + " after " + step, joint.probabilityOfFirst(id),
					engine.getProbList(id, null, null).get(0), 1e-4);
		}
	}

	@Test
	public void theProbabilitiesStayRightWhileQuestionsArcsAndResolutionsChangeTheNetwork() {
		for (int seed = 0; seed < 100; seed++) {
			Random random = new Random(seed);
			MarkovEngineImpl engine = (MarkovEngineImpl) MarkovEngineImpl.getInstance((float) Math.E,
					(float) (10.0 / Math.log(100)), 0);
			engine.initialize();
			Joint joint = new Joint();
			List<String> arcs = new ArrayList<String>();
			long next = 1;
			String steps = "seed " + seed;
			for (int i = 0; i < 25; i++) {
				int what = joint.ids.size() < 2 ? 0 : random.nextInt(10);
				if (what == 0 || what == 1 && joint.ids.size() < 7) {
					engine.addQuestion(null, new Date(), next, 2, null);
					joint.add(next++);
					steps += ", new question";
				} else if (what == 2) {
					long child = joint.ids.get(random.nextInt(joint.ids.size()));
					long parent = joint.ids.get(random.nextInt(joint.ids.size()));
					// only from an older question to a newer one, so there is no cycle
					if (parent >= child || arcs.contains(parent + ">" + child)) {
						continue;
					}
					engine.addQuestionAssumption(null, new Date(), child, Collections.singletonList(parent), null);
					arcs.add(parent + ">" + child);
					steps += ", arc " + parent + ">" + child;
				} else if (what == 3) {
					long id = joint.ids.get(random.nextInt(joint.ids.size()));
					int state = random.nextInt(2);
					engine.resolveQuestion(null, new Date(), id, state);
					joint.resolve(id, state);
					steps += ", resolved " + id;
				} else {
					long id = joint.ids.get(random.nextInt(joint.ids.size()));
					float first = .1f + .8f * random.nextFloat();
					engine.addTrade(null, new Date(), "trade", 0, id, Arrays.asList(first, 1 - first), null, null, true);
					joint.trade(id, first);
					steps += ", trade " + id;
				}
				compare(engine, joint, steps);
			}
		}
	}
}
