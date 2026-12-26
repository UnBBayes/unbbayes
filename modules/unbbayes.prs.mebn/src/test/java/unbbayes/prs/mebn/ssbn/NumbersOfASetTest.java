package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Random;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;

/** The average, the largest or the smallest of a set that can be empty, after a condition that asks whether it is (#4180). */
public class NumbersOfASetTest extends NumberTestModel {

	private static final String NOTHING = "has nothing to choose from: no entity fits";

	private void rooms(String heat, int count, boolean number, String script) throws Exception {
		clear();
		String[] rooms = new String[count];
		for (int i = 0; i < count; i++) {
			rooms[i] = "R" + (i + 1);
		}
		type("Room", rooms);
		type("House", "H1");
		mfrag("Room_MFrag", "x:Room").number("Heat", heat, "x").setTableFunction(heat.startsWith("Int") ? "lpd2 uniform(0, 6)" : "lpd2 normal(3, 2)");
		MFragOf house = mfrag("House_MFrag", "h:House", "x:Room");
		(number ? house.number("Out", "Real", "h") : house.bool("Out", "h")).setTableFunction("lpd2 " + script);
		house.input("Heat", "x");
	}

	@Test
	public void eachWayToAskWhetherTheSetIsEmpty() throws Exception {
		double sum = 0;
		for (int a = 0; a <= 6; a++) {
			for (int b = 0; b <= 6; b++) {
				sum += a > 3 && b > 3 ? (a + b) / 2. : a > 3 ? a : b > 3 ? b : 1;
			}
		}
		for (String condition : new String[] { "count { x : Heat(x) > 3 } > 0", "any { x : Heat(x) > 3 }", "max { x : Heat(x) } > 3", "not (all { x : Heat(x) <= 3 })",
				"any { x : Heat(x) >= 4 }", "any { x : Heat(x) > 5 } or any { x : Heat(x) = 4 or Heat(x) = 5 }" }) {
			rooms("Int[0..6]", 2, true, "case { " + condition + " -> normal(mean { x where Heat(x) > 3 : Heat(x) }, 1); else -> normal(1, 1) }");
			Answer answer = ask("Out", "H1");
			assertEquals(condition, sum / 49, answer.getAverage(), 1e-3);
			assertEquals(condition, "exact", answer.getLabel());
		}
	}

	/** Also in the arm after the question, with a real number, and for an arm that another one contains. */
	@Test
	public void otherPlacesOfTheQuestion() throws Exception {
		rooms("Int[0..6]", 2, false, "case { all { x : Heat(x) <= 3 } -> { true: 0.5, false: 0.5 }; else -> bernoulli(p: max { x where Heat(x) > 3 : Heat(x) } / 10) }");
		assertEquals((16 * .5 + 9 * .4 + 11 * .5 + 13 * .6) / 49, ask("Out", "H1").getMarginal("true"), 1e-6);
		rooms("Real", 2, false, "case { any { x : Heat(x) > 3 } -> bernoulli(p: logistic(mean { x where Heat(x) >= 3 : Heat(x) } - 100)); else -> { true: 1, false: 0 } }");
		assertEquals(.25, ask("Out", "H1").getMarginal("true"), 1e-6);
	}

	@Test
	public void aSetThatCanBeEmptyStillStops() throws Exception {
		for (String condition : new String[] { "any { x : Heat(x) > 2 }", "max { x : Heat(x) } >= 3", "all { x : Heat(x) < 6 }" }) {
			rooms("Int[0..6]", 2, false, "case { " + condition + " -> bernoulli(p: mean { x where Heat(x) > 3 : Heat(x) } / 10); else -> { true: 0.5, false: 0.5 } }");
			try {
				ask("Out", "H1");
				fail(condition);
			} catch (HeadlessMebnException e) {
				assertTrue(e.getMessage(), e.getMessage().contains(NOTHING));
			}
		}
	}

	// ---- random scripts, against all combinations

	private static final String[] OPERATORS = { "<", "<=", ">", ">=", "=", "!=" };
	private Random random;
	/** of the piece that was made last */
	private Predicate<int[]> holds;
	private ToDoubleFunction<int[]> value;
	/** the comparison in the condition that was made last */
	private String lastOperator;
	private int lastLimit;

	private static IntPredicate compared(String operator, int limit) {
		switch (operator) {
		case "<":
			return x -> x < limit;
		case "<=":
			return x -> x <= limit;
		case ">":
			return x -> x > limit;
		case ">=":
			return x -> x >= limit;
		case "=":
			return x -> x == limit;
		default:
			return x -> x != limit;
		}
	}

	private String condition(int depth) {
		String operator = OPERATORS[random.nextInt(6)];
		int limit = random.nextInt(7);
		lastOperator = operator;
		lastLimit = limit;
		IntPredicate test = compared(operator, limit);
		String text = "Heat(x) " + operator + " " + limit;
		switch (random.nextInt(depth > 0 ? 7 : 5)) {
		case 0:
			holds = all -> java.util.Arrays.stream(all).anyMatch(test);
			return "any { x : " + text + " }";
		case 1:
			holds = all -> java.util.Arrays.stream(all).allMatch(test);
			return "all { x : " + text + " }";
		case 2:
			holds = all -> test.test(java.util.Arrays.stream(all).max().getAsInt());
			return "max { x : Heat(x) } " + operator + " " + limit;
		case 3:
			holds = all -> test.test(java.util.Arrays.stream(all).min().getAsInt());
			return "min { x : Heat(x) } " + operator + " " + limit;
		case 4:
			int least = 1 + random.nextInt(2);
			holds = all -> java.util.Arrays.stream(all).filter(test).count() >= least;
			return "count { x : " + text + " } >= " + least;
		case 5:
			String operand = condition(depth - 1);
			Predicate<int[]> of = holds;
			holds = all -> !of.test(all);
			return "not (" + operand + ")";
		default:
			boolean or = random.nextBoolean();
			String left = condition(depth - 1);
			Predicate<int[]> first = holds;
			String right = condition(depth - 1);
			Predicate<int[]> second = holds;
			holds = all -> or ? first.test(all) || second.test(all) : first.test(all) && second.test(all);
			return "(" + left + (or ? " or " : " and ") + right + ")";
		}
	}

	/** The value is not a number where the script has nothing to choose from. */
	private String body(int depth) {
		if (depth > 0 && random.nextInt(3) == 0) {
			return cases(depth - 1);
		}
		if (random.nextInt(5) < 2) {
			int tenths = random.nextInt(11);
			value = all -> tenths / 10.;
			return "bernoulli(p: " + tenths / 10. + ")";
		}
		boolean asked = random.nextInt(5) > 0; // whether the condition asks about this set
		String operator = asked ? lastOperator : OPERATORS[random.nextInt(6)];
		int limit = asked ? lastLimit : random.nextInt(7);
		String kind = new String[] { "mean", "max", "min" }[random.nextInt(3)];
		IntPredicate test = compared(operator, limit);
		value = all -> {
			java.util.IntSummaryStatistics some = java.util.Arrays.stream(all).filter(test).summaryStatistics();
			return some.getCount() == 0 ? Double.NaN : (kind.equals("mean") ? some.getAverage() : kind.equals("max") ? some.getMax() : some.getMin()) / 10;
		};
		return "bernoulli(p: " + kind + " { x where Heat(x) " + operator + " " + limit + " : Heat(x) } / 10)";
	}

	private String cases(int depth) {
		StringBuilder script = new StringBuilder("case { ");
		int arms = 1 + random.nextInt(2);
		java.util.List<Predicate<int[]>> when = new java.util.ArrayList<Predicate<int[]>>();
		java.util.List<ToDoubleFunction<int[]>> then = new java.util.ArrayList<ToDoubleFunction<int[]>>();
		for (int i = 0; i <= arms; i++) {
			if (i < arms) {
				script.append(condition(1)).append(" -> ");
				when.add(holds);
			} else {
				script.append("else -> ");
				when.add(all -> true);
			}
			script.append(body(depth)).append(i < arms ? "; " : " }");
			then.add(value);
		}
		value = all -> {
			int arm = 0;
			while (!when.get(arm).test(all)) {
				arm++;
			}
			return then.get(arm).applyAsDouble(all);
		};
		return script.toString();
	}

	@Test
	public void randomScripts() throws Exception {
		int scripts = Boolean.getBoolean("unbbayes.test.full") ? 3000 : 300, answered = 0, stopped = 0;
		for (int seed = 0; seed < scripts; seed++) {
			random = new Random(seed);
			String script = cases(1);
			double sum = 0;
			for (int a = 0; a <= 6; a++) {
				for (int b = 0; b <= 6; b++) {
					sum += value.applyAsDouble(new int[] { a, b });
				}
			}
			rooms("Int[0..6]", 2, false, script);
			String about = "seed " + seed + ": " + script;
			try {
				double answer = ask("Out", "H1").getMarginal("true");
				assertEquals(about, sum / 49, answer, 1e-6);
				answered++;
			} catch (HeadlessMebnException e) {
				assertTrue(about + "\n" + e.getMessage(), Double.isNaN(sum) && e.getMessage().contains(NOTHING));
				stopped++;
			}
		}
		System.out.println(answered + " answers (random scripts), " + stopped + " stopped");
		assertTrue(answered + ", " + stopped, answered > scripts / 5 && stopped > scripts / 5);
	}
}
