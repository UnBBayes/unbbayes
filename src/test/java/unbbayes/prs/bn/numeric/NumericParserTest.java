package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static unbbayes.prs.bn.numeric.NumericDistributionTest.refusal;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

/** The small parser and the evaluator: Part A's forms in the syntax of LPD 2 (#2803). */
public class NumericParserTest {

	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final List<String> LEVELS = Arrays.asList("low", "mid", "high");
	private static final NumericType SCORE = NumericType.real(0, 200);
	private static final ParentTypes PARENTS = parents();

	private static ParentTypes parents() {
		Map<String, NumericType> numeric = new HashMap<String, NumericType>();
		for (String name : new String[] { "X", "Load", "Oil temperature", "count", "min" }) {
			numeric.put(name, NumericType.REAL);
		}
		Map<String, List<String>> discrete = new HashMap<String, List<String>>();
		discrete.put("IsFaulty", YES_NO);
		discrete.put("Mode", Arrays.asList("rest", "1.5 L", "fast"));
		return ParentTypes.of(numeric, discrete);
	}

	/** Values by name: numbers for numeric parents, texts for discrete ones. */
	private static ParentValues values(Object... namesAndValues) {
		Map<String, Object> map = new HashMap<String, Object>();
		for (int i = 0; i < namesAndValues.length; i += 2) {
			map.put((String) namesAndValues[i], namesAndValues[i + 1]);
		}
		return new ParentValues() {
			@Override
			public double number(ParentReference parent) {
				return ((Number) map.get(parent.toString())).doubleValue();
			}

			@Override
			public String state(ParentReference parent) {
				return (String) map.get(parent.toString());
			}
		};
	}

	private static double value(String formula, Object... parents) {
		Expression expression = NumericParser.expression(formula, PARENTS);
		assertEquals("reads back the same", expression, NumericParser.expression(expression.toString(), PARENTS));
		double value = expression.evaluate(values(parents));
		assertEquals("same value", value, NumericParser.expression(expression.toString(), PARENTS).evaluate(values(parents)), 0);
		return value;
	}

	private static boolean holds(String condition, Object... parents) {
		Condition tree = NumericParser.condition(condition, PARENTS);
		assertEquals("reads back the same", tree, NumericParser.condition(tree.toString(), PARENTS));
		return tree.test(values(parents));
	}

	private static String numericRefusal(String text) {
		return refusal(() -> NumericParser.numeric(text, SCORE, PARENTS));
	}

	@Test
	public void formulas() {
		assertEquals(7, value("1 + 2 * 3"), 0);
		assertEquals(-4, value("1 - 2 - 3"), 0);
		assertEquals(2, value("1 - (2 - 3)"), 0);
		assertEquals(2, value("8 / 2 / 2"), 0);
		assertEquals(8, value("8 / (2 / 2)"), 0);
		assertEquals(-6, value("-2 * 3"), 0);
		assertEquals(-6, value("2 * -3"), 0);
		assertEquals(3, value("-(X - 5)", "X", 2), 0);
		assertEquals(62.5, value("60 + 0.5 * Load // a comment", "Load", 5), 0);
		assertEquals(91, value("`Oil temperature` + 1", "`Oil temperature`", 90), 0);
		assertEquals(0.002, value("2e-3"), 0);
		assertEquals(3, value("max(min(5, 3), abs(-2), 1)"), 0);
		assertEquals(Math.E, value("exp(1)"), 1e-15);
		assertEquals(2, value("sqrt(4) + log(1)"), 0);
		assertEquals("a parent may have a function's name", 4, value("count + min", "count", 1, "min", 3), 0);
	}

	/** The links keep their digits far out. */
	@Test
	public void links() {
		assertEquals(0.5, value("logistic(0)"), 0);
		assertEquals(0.7310585786300049, value("logistic(1)"), 1e-15);
		assertEquals(1, value("logistic(-50)") / 1.9287498479639178e-22, 1e-13);
		assertEquals(0.8413447460685429, value("probit(1)"), 1e-14);
		assertEquals(1, value("probit(-10)") / 7.619853024160527e-24, 1e-11);
	}

	@Test
	public void conditions() {
		assertTrue(holds("X < 3.5", "X", 3));
		assertTrue(!holds("X < 3", "X", 3));
		assertTrue(holds("X <= 3 and X >= 3 and X = 3 and not X != 3", "X", 3));
		assertTrue(holds("(X + 1) * 2 > 4", "X", 2));
		assertTrue(holds("(X > 5 or X < 1) and true", "X", 0));
		assertTrue("and binds more tightly", holds("true or false and false"));
		assertTrue(!holds("(true or false) and false"));
		assertTrue(holds("IsFaulty", "IsFaulty", "true"));
		assertTrue(holds("not IsFaulty and IsFaulty != true", "IsFaulty", "false"));
		assertTrue(holds("Mode = `1.5 L` or Mode = `rest`", "Mode", "1.5 L"));
		assertTrue("the first part guards the second", !holds("X > 0 and 1 / X < 2", "X", 0));
		assertTrue(holds("((((X)))) < 3", "X", 1));
	}

	/** The example of the design note, for a plain network. */
	@Test
	public void theNotesExample() {
		NodeDistribution d = NumericParser.numeric("lpd2\ncase {\n  IsFaulty = true -> truncate(normal(mean: 85, sd: 10), 0, 200);\n"
				+ "  else -> truncate(normal(mean: 60 + 0.5 * Load, sd: 5), 0, 200)\n}", SCORE, PARENTS);
		assertEquals("[IsFaulty, Load]", d.getParents().toString());
		assertEquals("case { IsFaulty = true -> truncate(normal(mean: 85, sd: 10), 0, 200); else -> "
				+ "truncate(normal(mean: 60 + 0.5 * Load, sd: 5), 0, 200) }", d.toString());
		assertEquals(d, NumericParser.numeric(d.toString(), SCORE, PARENTS));
		assertEquals(85, d.numeric(SCORE, values("IsFaulty", "true")).mean(), 1e-9);
		assertEquals(70, d.numeric(SCORE, values("IsFaulty", "false", "Load", 20)).mean(), 1e-9);
	}

	/** Arguments by position, by name and in another order are the same distribution; leaving the range is refused. */
	@Test
	public void families() {
		NodeDistribution normal = NumericParser.numeric("normal(85, 10)", SCORE, PARENTS);
		assertEquals(normal, NumericParser.numeric("normal(sd: 10, mean: 85)", SCORE, PARENTS));
		assertEquals("normal(mean: 85, sd: 10) can leave the range of Real[0..200]. Write "
				+ "truncate(normal(mean: 85, sd: 10), 0, 200) if that is what you mean.", refusal(() -> normal.numeric(SCORE, values())));
		NumericType above = NumericType.parse("Real[0..inf]");
		String suggested = "truncate(normal(mean: 1, sd: 2), 0, inf)";
		assertEquals("a range open at one end", suggested, NumericParser.numeric(suggested, above, PARENTS).toString());
		assertEquals(0, NumericParser.numeric(suggested, above, PARENTS).numeric(above, values()).getLow(), 0);
		assertEquals(4, NumericParser.numeric("uniform(1, 6 + 1)", SCORE, PARENTS).numeric(SCORE, values()).mean(), 0);
		NumericType die = NumericType.parse("Int[1..6]");
		assertEquals(1 / 6.0, NumericParser.numeric("uniform(1, 6)", die, PARENTS).numeric(die, values()).density(6), 1e-16);
		NodeDistribution bins = NumericParser.numeric("bins { 0..10: 0.2, 10..200: 1 - 0.2 }", SCORE, PARENTS);
		assertEquals("bins { 0..10: 0.2, 10..200: 1 - 0.2 }", bins.toString());
		assertEquals(0.8, bins.numeric(SCORE, values()).probability(10, 200), 1e-15);
	}

	@Test
	public void discreteChildren() {
		NodeDistribution thresholds = NumericParser.discrete("case { X < 3.5 -> low; X < 7 -> mid; else -> high; }", LEVELS, PARENTS);
		assertArrayEquals(new double[] { 0, 1, 0 }, thresholds.discrete(LEVELS, values("X", 3.5)), 0);
		assertArrayEquals(new double[] { 0, 0, 1 }, thresholds.discrete(LEVELS, values("X", 7)), 0);
		assertEquals(thresholds, NumericParser.discrete(thresholds.toString(), LEVELS, PARENTS));
		NodeDistribution link = NumericParser.discrete("bernoulli(logistic(2 * X - 1))", YES_NO, PARENTS);
		double p = 1 / (1 + Math.exp(-3));
		assertArrayEquals(new double[] { p, 1 - p }, link.discrete(YES_NO, values("X", 2)), 1e-15);
		double far = link.discrete(YES_NO, values("X", 50))[1];
		assertEquals("the rest isn't lost", 1, far / Math.exp(-99), 1e-12);
		List<String> withAbsurd = Arrays.asList("false", "absurd", "true");
		assertArrayEquals(new double[] { 0.75, 0, 0.25 },
				NumericParser.discrete("bernoulli(0.25)", withAbsurd, PARENTS).discrete(withAbsurd, values()), 0);
		NodeDistribution softmax = NumericParser.discrete("categorical(softmax([1000 * X, 1000 * X + 1, 0]))", LEVELS, PARENTS);
		assertArrayEquals(new double[] { 1 / (1 + Math.E), Math.E / (1 + Math.E), 0 }, softmax.discrete(LEVELS, values("X", 5)), 1e-15);
		assertEquals(softmax, NumericParser.discrete(softmax.toString(), LEVELS, PARENTS));
		assertArrayEquals(new double[] { 0.2, 0.3, 0.5 },
				NumericParser.discrete("categorical([0.2, 0.3, 0.5])", LEVELS, PARENTS).discrete(LEVELS, values()), 0);
		assertTrue(refusal(() -> NumericParser.discrete("categorical([0.2, 0.3, 0.4])", LEVELS, PARENTS).discrete(LEVELS, values()))
				.contains("add up to 1"));
	}

	/** Each refusal says what is wrong and, in a text, where. */
	@Test
	public void refusals() {
		String[][] cases = { { "normal(85, 10", "Expected ) but found the end of the text (line 1, column 14)" },
				{ "normal(85)", "normal needs its sd" }, { "normal(85, 1, 2)", "normal takes mean, sd" },
				{ "normal(mean: 1, 2)", "the others need one too" }, { "normal(mean: 1, mean: 2)", "mean is given twice" },
				{ "normal(variance: 1, sd: 2)", "normal takes mean, sd" }, { "normal(IsFaulty, 1)", "IsFaulty has states, not numbers" },
				{ "normal(Speed, 1)", "There is no parent Speed (line 1, column 8)" }, { "gamma(1, 2)", "isn't available yet" },
				{ "bernoulli(0.5)", "is for a node with states" }, { "case { X < 1 -> normal(1, 1) }", "needs else" },
				{ "case { else -> normal(1, 1); X < 1 -> normal(2, 1) }", "Nothing can follow the else arm" },
				{ "case { Mode = slow -> normal(1, 1); else -> normal(2, 1) }", "There is no state slow in Mode" },
				{ "case { Mode = rest -> normal(1, 1); else -> normal(2, 1) }", "back-quotes" },
				{ "case { Mode -> normal(1, 1); else -> normal(2, 1) }", "compared with one of its states" },
				{ "case { any { x : X } -> normal(1, 1); else -> normal(2, 1) }", "belongs to MEBN scripts" },
				{ "normal(count { x : X }, 1)", "belongs to MEBN scripts" }, { "let a = 1; normal(a, 1)", "belongs to MEBN scripts" },
				{ "bins { 0..1: 0.5, 2..3: 0.5 }", "must start where the one before ends, at 1" }, { "bins { 1..0: 1 }", "below the second" },
				{ "truncate(5, 0, 1)", "needs a distribution" }, { "truncate(bins { 0..1: 1 }, 0, 1)", "can't be truncated" },
				{ "normal(softmax([1]), 1)", "goes directly into categorical" }, { "normal(sin(1), 1)", "There is no function sin" },
				{ "normal(log(1, 2), 1)", "takes one number" }, { "normal(1, 1) normal", "should end before normal" },
				{ "normal(1 $ 2, 1)", "no meaning here: $" }, { "normal(`X, 1)", "no closing one" }, { "normal(2x, 1)", "start with a digit" },
				{ "\n  normal(1e999, 1)", "too large (line 2, column 10)" }, { "", "Expected a number or a parent" } };
		for (String[] each : cases) {
			String message = numericRefusal(each[0]);
			assertTrue(each[0] + ": " + message, message.contains(each[1]));
		}
		assertTrue(refusal(() -> NumericParser.numeric("normal(1, 1)", NumericType.INT, PARENTS)).contains("gives real numbers"));
		assertTrue(refusal(() -> NumericParser.discrete("lowest", LEVELS, PARENTS)).contains("Its states are low, mid, high"));
		assertTrue(refusal(() -> NumericParser.discrete("normal(1, 1)", LEVELS, PARENTS)).contains("is for a numeric node"));
		assertTrue(refusal(() -> value("1 / X", "X", 0)).contains("isn't a number"));
		assertTrue(refusal(() -> value("log(X)", "X", -1)).contains("isn't a number"));
		assertTrue(refusal(() -> NumericParser.numeric("normal(1, X)", NumericType.REAL, PARENTS).numeric(NumericType.REAL,
				values("X", 0))).contains("must be above 0"));
		String fixed = refusal(() -> NumericParser.numeric("2 * X", NumericType.REAL, PARENTS).numeric(NumericType.REAL, values("X", 1)));
		assertTrue(fixed, fixed.contains("has no density") && fixed.contains("normal(mean: 2 * X, sd: 0.01)"));
	}

	/** Text that is far too deep or long is refused, not a stack overflow. */
	@Test
	public void hugeTexts() {
		String open = String.join("", Collections.nCopies(20000, "("));
		assertTrue(refusal(() -> NumericParser.expression(open + "1", PARENTS)).contains("too deeply"));
		assertTrue(refusal(() -> NumericParser.condition(open + "true", PARENTS)).contains("too deeply"));
		assertTrue(refusal(() -> NumericParser.condition(String.join("", Collections.nCopies(20000, "not ")) + "true", PARENTS))
				.contains("too deeply"));
		assertTrue(refusal(() -> NumericParser.expression("1" + String.join("", Collections.nCopies(20000, " + 1")), PARENTS))
				.contains("too long"));
	}

	/** In a MEBN script, parents have arguments, and a parent's name wins over a built-in one. */
	@Test
	public void parentsWithArguments() {
		ParentTypes mebn = new ParentTypes() {
			@Override
			public NumericType numericType(ParentReference parent) {
				return parent.getName().equals("Load") || parent.getName().equals("exp") ? NumericType.REAL : null;
			}

			@Override
			public List<String> states(ParentReference parent) {
				return parent.getName().equals("IsFaulty") ? YES_NO : null;
			}

			@Override
			public boolean takesArguments(String name) {
				return !name.equals("normal") && !name.equals("log");
			}
		};
		NodeDistribution d = NumericParser.numeric("case { IsFaulty(m) -> normal(Load(m, t), 1); else -> normal(exp(m), 1) }",
				NumericType.REAL, mebn);
		assertEquals("[IsFaulty(m), Load(m, t), exp(m)]", d.getParents().toString());
		assertEquals(7, d.numeric(NumericType.REAL, values("IsFaulty(m)", "true", "Load(m, t)", 7)).mean(), 0);
		assertEquals(d, NumericParser.numeric(d.toString(), NumericType.REAL, mebn));
	}

	/** Random formulas and conditions: the text of the tree reads back as the same tree and gives the same value. */
	@Test
	public void randomRoundTrips() {
		Random random = new Random(2803);
		for (int i = 0; i < 2000; i++) {
			String formula = formula(random, 4);
			Expression tree = NumericParser.expression(formula, PARENTS);
			Expression again = NumericParser.expression(tree.toString(), PARENTS);
			assertEquals(formula, tree, again);
			assertEquals(formula, tree.compute(values("X", 1.5, "Load", -2)), again.compute(values("X", 1.5, "Load", -2)), 0);
			String condition = condition(random, 3);
			Condition test = NumericParser.condition(condition, PARENTS);
			Condition testAgain = NumericParser.condition(test.toString(), PARENTS);
			assertEquals(condition, test, testAgain);
			for (String faulty : YES_NO) {
				ParentValues values = values("X", 1.5, "Load", -2, "IsFaulty", faulty);
				assertEquals(condition, test.test(values), testAgain.test(values));
			}
		}
	}

	/** A formula that never divides by 0, so that each part of it has a value. */
	private static String formula(Random random, int depth) {
		if (depth == 0 || random.nextInt(5) == 0) {
			return new String[] { "X", "Load", "2", "0.25" }[random.nextInt(4)];
		}
		String a = formula(random, depth - 1);
		String b = formula(random, depth - 1);
		switch (random.nextInt(5)) {
		case 0:
			return "(" + a + ") - (" + b + ")";
		case 1:
			return a + " + " + b;
		case 2:
			return "-(" + a + ") * (" + b + ")";
		case 3:
			return "(" + a + ") / 4 / (2 / 8)";
		default:
			return "max(" + a + ", " + b + ")";
		}
	}

	private static String condition(Random random, int depth) {
		if (depth == 0) {
			return random.nextBoolean() ? "IsFaulty = false" : "(" + formula(random, 2) + ") < " + formula(random, 1);
		}
		String a = condition(random, depth - 1);
		String b = condition(random, depth - 1);
		return new String[] { "(" + a + ") and (" + b + ")", a + " or " + b, "not (" + a + ")" }[random.nextInt(3)];
	}
}
