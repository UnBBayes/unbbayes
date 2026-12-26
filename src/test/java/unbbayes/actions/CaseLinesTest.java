package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.Problem;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** What the user fills in for a number (#2804): what it means, what is wrong in it, and the words that depend on it. */
public class CaseLinesTest {

	private static final Locale PT = Locale.forLanguageTag("pt-BR");

	private static final List<Parent> NONE = Collections.<Parent>emptyList();
	private static final Parent TYPE = Parent.withStates("Type", null, Arrays.asList("press", "drill", "saw", "lathe"));
	private static final Parent AGE = Parent.withStates("Age", "Age of it", Arrays.asList("new", "used", "old"));
	private static final Parent LOAD = Parent.number("Load", "Machine load", NumericType.real(0, 100).withUnit("kW"));
	private static final List<Parent> WORKSHOP = Arrays.asList(TYPE, AGE, LOAD);

	private final CaseLines start = CaseLines.starting(Locale.ENGLISH);

	private static NumericPart part(String type, String text) {
		NumericType numbers = NumericType.parse(type);
		ParentTypes parents = ParentTypes.of(Collections.singletonMap("Load", NumericType.REAL), new HashMap<String, List<String>>());
		return NumericPart.numeric(numbers, NumericParser.numeric(text, numbers, parents), Arrays.asList(10.0), 8);
	}

	@Test
	public void theStartingNumbersWorkAtOnce() {
		NumericPart part = start.toPart(null);
		assertEquals("Real[0..100]", part.getType().toString());
		assertEquals("truncate(normal(mean: 50, sd: 20), 0, 100)", part.getDistribution().toString());
		assertEquals(NumericPart.DEFAULT_BINS, part.getWantedBins());
		assertArrayEquals(new String[] { "30", "70" }, start.getTwoInThree());
		assertNull(start.getMovedAverage());
	}

	/** The words of the design page: 10 and 20 on a scale from 0 to 100. */
	@Test
	public void anEndThatCutsOffAVisiblePartMovesTheAverage() {
		assertEquals("20.2", start.with(Field.FIRST, "10").getMovedAverage());
		assertEquals("20,2", CaseLines.starting(PT).with(Field.FIRST, "10").getMovedAverage());
		assertNull("there is no scale to compare it with", start.with(Field.FIRST, "10").with(Field.HIGHEST, "").getMovedAverage());
	}

	@Test
	public void theStartingNumbersFollowTheEnds() {
		CaseLines longer = start.with(Field.HIGHEST, "200");
		assertFalse(longer.hasStartingNumbers());
		assertEquals("100", longer.following().getText(Field.FIRST));
		assertEquals("40", longer.following().getText(Field.SECOND));
		assertTrue(longer.following().hasStartingNumbers());
		assertEquals("0.15", start.with(Field.LOWEST, "0.1").with(Field.HIGHEST, "0.2").following().getText(Field.FIRST));
		assertNull("an end is empty", start.with(Field.HIGHEST, "").following());
		assertNull("an end is wrong", start.with(Field.HIGHEST, "x").following());
	}

	@Test
	public void anEmptyEndIsNoEnd() {
		assertEquals("truncate(normal(mean: 50, sd: 20), 0, inf)",
				start.with(Field.HIGHEST, "").toPart(null).getDistribution().toString());
		NumericPart open = start.with(Field.HIGHEST, "").with(Field.LOWEST, " ").toPart(null);
		assertEquals("normal(mean: 50, sd: 20)", open.getDistribution().toString());
		assertEquals("Real", open.getType().toString());
	}

	@Test
	public void whatOneLineCanShowComesBackTheSame() {
		String[][] parts = { { "Real[0..200]", "truncate(normal(85.5, 10), 0, 200)" }, { "Real[0..inf]", "truncate(normal(1e-7, 2e20), 0, inf)" },
				{ "Real", "normal(-3, 1)" }, { "Real[0..10]", "uniform(2, 3.25)" }, { "Int[0..20]", "uniform(2, 11)" } };
		for (Locale locale : new Locale[] { Locale.ENGLISH, PT }) {
			for (String[] each : parts) {
				NumericPart part = part(each[0], each[1]);
				CaseLines lines = CaseLines.from(part, NONE, locale);
				assertEquals(each[1], Collections.emptyList(), lines.getMistakes());
				assertEquals("also the steps", part, lines.toPart(part));
			}
		}
		NumericPart unit = start.with(Field.UNIT, "kW").toPart(null);
		assertEquals("kW", unit.getType().getUnit());
		assertEquals("kW", CaseLines.from(unit, NONE, PT).getText(Field.UNIT));
	}

	/** What lines can't show stays a text, which says the same, and names the reason. */
	@Test
	public void whatLinesCannotShowIsAText() {
		List<String> reasons = new ArrayList<String>();
		for (String text : new String[] { "truncate(normal(5, 1), 0, 50)", "bins { 0..10: 0.2, 10..100: 0.8 }",
				"case { Load > 3 -> uniform(0, 5); else -> uniform(1, 5) }", "case { Load < 2 * 3 -> uniform(0, 5); else -> uniform(1, 5) }",
				"case { 3 > Load -> uniform(0, 5); else -> uniform(1, 5) }", "case { not Load < 3 -> uniform(0, 5); else -> uniform(1, 5) }",
				"case { Load < 3 or Load >= 5 -> uniform(0, 5); else -> uniform(1, 5) }",
				"case { Load < 3 -> case { Load < 1 -> uniform(0, 5); else -> uniform(1, 2) }; else -> uniform(1, 5) }" }) {
			NumericPart part = part("Real[0..100]", text);
			CaseLines shown = CaseLines.from(part, Arrays.asList(LOAD), Locale.ENGLISH);
			assertTrue(text, shown.isText());
			assertEquals(text, Collections.emptyList(), shown.getMistakes());
			assertEquals(text, part, shown.toPart(part));
			assertNull(text, shown.asLines());
			assertNull("no lines, so no curves", LineCurves.of(shown, name -> 1));
			reasons.add(shown.getObstacle().toString());
		}
		assertEquals("[TRUNCATE, PROBABILITIES, CONDITION, CONDITION, CONDITION, CONDITION, OR, CASE_INSIDE]", reasons.toString());
	}

	@Test
	public void aNumberIsTypedWithAPointOrAComma() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, PT }) {
			for (String text : new String[] { "12.5", "12,5" }) {
				CaseLines lines = CaseLines.starting(locale).with(Field.FIRST, text);
				assertEquals(Collections.emptyList(), lines.getMistakes());
				assertTrue(lines.toPart(null).getDistribution().toString().contains("mean: 12.5,"));
			}
		}
	}

	/** A comma before three digits is a decimal sign in one language and separates thousands in the other; nobody guesses. */
	@Test
	public void whatCouldBeThousandsIsAskedAgain() {
		assertProblem(Problem.TWO_WAYS, Field.HIGHEST, start.with(Field.HIGHEST, "1,000"));
		assertProblem(Problem.TWO_WAYS, Field.HIGHEST, CaseLines.starting(PT).with(Field.HIGHEST, "1.000"));
		assertEquals(Collections.emptyList(), start.with(Field.HIGHEST, "51.125").getMistakes());
		assertEquals(Collections.emptyList(), CaseLines.starting(PT).with(Field.HIGHEST, "51,125").getMistakes());
		assertEquals("0.125 has only one meaning", Collections.emptyList(), CaseLines.starting(PT).with(Field.SECOND, "0.125").getMistakes());
	}

	@Test
	public void whatIsWrongIsNamedInItsField() {
		assertProblem(Problem.EMPTY, Field.FIRST, start.with(Field.FIRST, ""));
		for (String text : new String[] { "abc", "1 2", "NaN", "Infinity", "0x1p3", "5d", "1e999", "-" }) {
			assertProblem(Problem.NOT_A_NUMBER, Field.SECOND, start.with(Field.SECOND, text));
		}
		assertProblem(Problem.ENDS_ORDER, Field.HIGHEST, start.with(Field.HIGHEST, "0"));
		assertProblem(Problem.DEVIATION_NOT_POSITIVE, Field.SECOND, start.with(Field.SECOND, "0"));
		assertProblem(Problem.DEVIATION_NOT_POSITIVE, Field.SECOND, start.with(Field.SECOND, "-1"));
		CaseLines uniform = start.withShape(Shape.UNIFORM);
		assertProblem(Problem.UNIFORM_ORDER, Field.SECOND, uniform.with(Field.SECOND, "0"));
		assertProblem(Problem.OUTSIDE_THE_ENDS, Field.SECOND, uniform.with(Field.SECOND, "101"));
		assertProblem(Problem.NOT_WHOLE, Field.FIRST, uniform.withWhole(true).with(Field.FIRST, "2.5"));
		assertEquals("one whole number", Collections.emptyList(),
				uniform.withWhole(true).with(Field.FIRST, "3").with(Field.SECOND, "3").getMistakes());
	}

	@Test(expected = NumericModelException.class)
	public void aProblemGivesNoPart() {
		start.with(Field.FIRST, "abc").toPart(null);
	}

	/** Nothing of a normal is left when its average is far outside the ends; the engine says so, and the sentences stay away. */
	@Test
	public void anAverageFarOutsideHasNoSentence() {
		CaseLines far = start.with(Field.FIRST, "1e9").with(Field.SECOND, "1e-3");
		assertEquals(Collections.emptyList(), far.getMistakes());
		far.getMovedAverage();
		far.getTwoInThree();
	}

	/** Found in the review: twelve digits of an end can lie outside it. */
	@Test
	public void theUniformHasTheEndsAsTheyAre() {
		CaseLines uniform = start.with(Field.LOWEST, "-0.03647867896345821").with(Field.HIGHEST, "-0.020205318484715684")
				.following().withShape(Shape.UNIFORM);
		assertEquals("-0.03647867896345821", uniform.getText(Field.FIRST));
		assertEquals(Collections.emptyList(), uniform.getMistakes());
	}

	/** Every language of the computer gets numbers that can be read again, also one with a decimal sign of its own. */
	@Test
	public void whatIsWrittenCanBeReadInEveryLanguage() {
		for (Locale locale : Locale.getAvailableLocales()) {
			NumericPart part = part("Real[0..200]", "truncate(normal(85.5, 0.25), 0, 200)");
			assertEquals(locale.toString(), part, CaseLines.from(part, NONE, locale).toPart(part));
		}
	}

	@Test
	public void anotherShapeKeepsTheNumbersClose() {
		CaseLines uniform = start.withShape(Shape.UNIFORM);
		assertEquals("0 to 100", uniform.getText(Field.FIRST) + " to " + uniform.getText(Field.SECOND));
		assertNull(uniform.getTwoInThree());
		assertEquals(start, uniform.withShape(Shape.NORMAL));
		CaseLines open = start.with(Field.HIGHEST, "").withShape(Shape.UNIFORM);
		assertEquals("two standard deviations", "90", open.getText(Field.SECOND));
		assertFalse("a normal has decimals", start.withWhole(true).isWhole());
		CaseLines whole = uniform.withWhole(true);
		assertEquals(Shape.UNIFORM, whole.withShape(Shape.NORMAL).getShape());
		assertEquals("Int[0..100]", whole.toPart(null).getType().toString());
	}

	/** A file has 1.125 * Load with a decimal point, in every language. */
	@Test
	public void aFormulaFromAFileIsntThousands() {
		CaseLines lines = CaseLines.from(part("Real", "normal(1.125 * Load, 5)"), WORKSHOP, PT);
		assertEquals(Collections.emptyList(), lines.getMistakes());
		assertEquals("its number may stay", Collections.emptyList(), lines.with(Field.FIRST, "1.125 * Load + 3").getMistakes());
		assertMistake("0 FIRST POINT_TWO_WAYS[3.000, 3000, 3.0]", lines.with(Field.FIRST, "1.125 * Load + 3.000"));
	}

	private static void assertProblem(Problem expected, Field field, CaseLines lines) {
		assertMistake((field.isScale() ? "" : "0 ") + field + " " + expected + "[]", lines);
	}

	/** @param expected as {@link CaseLines.Mistake#toString()} writes it */
	private static void assertMistake(String expected, CaseLines lines) {
		assertEquals("[" + expected + "]", lines.getMistakes().toString());
	}

	private static Condition is(Parent parent, String state) {
		return Condition.state(parent.getName(), Relation.IS, state);
	}

	private CaseLines workshop() {
		return start.with(Field.HIGHEST, "200").withParents(WORKSHOP).withNewLine().withNewLine().withNewLine()
				.withWhen(0, Arrays.asList(is(TYPE, "press"), is(AGE, "old"))).withWhen(1, Arrays.asList(is(TYPE, "press")))
				.withWhen(2, Arrays.asList(is(AGE, "old")))
				.with(0, Field.FIRST, "90").with(1, Field.FIRST, "50 + 0.5*Load").with(2, Field.FIRST, "45 + 0.5 * Load")
				.with(3, Field.FIRST, "40 + 0.5 * Load");
	}

	/** The example of the design page, with the cases it says. */
	@Test
	public void severalLinesSayWhatTheyAreUsedFor() {
		CaseLines lines = workshop();
		assertEquals(Collections.emptyList(), lines.getMistakes());
		assertEquals("[1, 2, 3, 6]", lines.getUses().toString());
		assertEquals(12, lines.getCaseCount());
		assertEquals("case { Type = press and Age = old -> truncate(normal(mean: 90, sd: 20), 0, 200);"
				+ " Type = press -> truncate(normal(mean: 50 + 0.5 * Load, sd: 20), 0, 200);"
				+ " Age = old -> truncate(normal(mean: 45 + 0.5 * Load, sd: 20), 0, 200);"
				+ " else -> truncate(normal(mean: 40 + 0.5 * Load, sd: 20), 0, 200) }", lines.toPart(null).getDistribution().toString());
		assertEquals("the first line that matches", "[3, 0, 3, 6]", lines.withLineMoved(1, 0).getUses().toString());
	}

	@Test
	public void aConditionOnANumberTakesAPartOfACase() {
		CaseLines lines = start.withParents(WORKSHOP).withNewLine().withNewLine()
				.withWhen(0, Arrays.asList(is(AGE, "old"), Condition.number("Load", Relation.BELOW, "", "50")))
				.withWhen(1, Arrays.asList(is(AGE, "old")));
		assertEquals("[part of 4, part of 4, 8]", lines.getUses().toString());
		CaseLines never = lines.withLineMoved(1, 0);
		assertEquals("[4, 0, 8]", never.getUses().toString());
		assertNull("it isn't clear yet", lines.withWhen(0, Arrays.asList(Condition.number("Load", Relation.BELOW, "", "x"))).getUses());
		assertEquals("[part of 12, part of 12]", start.withParents(WORKSHOP).withNewLine()
				.withWhen(0, Arrays.asList(Condition.number("Load", Relation.FROM, "50", ""))).getUses().toString());
	}

	/** Nobody waits for a count: many nodes that no line names cost nothing, and too many that the lines name aren't counted. */
	@Test(timeout = 10000)
	public void manyNodesAboveAreCountedOrNotAtAll() {
		List<Parent> many = new ArrayList<Parent>();
		for (int i = 0; i < 40; i++) {
			many.add(Parent.withStates("N" + i, null, Arrays.asList("a", "b")));
		}
		CaseLines lines = start.withParents(many).withNewLine();
		assertEquals("[" + (1L << 39) + ", " + (1L << 39) + "]", lines.getUses().toString());
		List<Condition> all = new ArrayList<Condition>();
		many.forEach(each -> all.add(is(each, "a")));
		assertNull(lines.withWhen(0, all).getUses());
	}

	@Test
	public void aNewLineChangesNothingUntilItIsTypedIn() {
		CaseLines lines = start.withParents(WORKSHOP);
		assertSame("nothing to depend on", start, start.withNewLine());
		CaseLines more = lines.withNewLine().withNewLine();
		assertEquals("[Type|IS|press||]", more.getWhen(0).toString());
		assertEquals("the next state", "[Type|IS|drill||]", more.getWhen(1).toString());
		assertEquals(Collections.emptyList(), more.getWhen(2));
		for (int i = 0; i < 3; i++) {
			assertEquals("50 20", more.getText(i, Field.FIRST) + " " + more.getText(i, Field.SECOND));
		}
		assertEquals(lines, more.withoutLine(1).withoutLine(0));
		assertNull("several lines don't follow the ends", more.following());
		assertEquals("[Load|BELOW|||50]", start.withParents(Arrays.asList(LOAD)).withNewLine().getWhen(0).toString());
		assertEquals("the last one stays the last", more, more.withLineMoved(0, 2).withLineMoved(2, 0).withLineMoved(0, -1));
	}

	@Test
	public void aFormulaSaysWhatIsWrongInIt() {
		CaseLines lines = start.withParents(WORKSHOP);
		assertMistake("0 FIRST UNKNOWN_NAME[Laod] use Load", lines.with(Field.FIRST, "40 + 0.5 * Laod"));
		assertEquals("40 + 0.5 * Load", lines.with(Field.FIRST, "40 + 0.5 * Laod").getMistakes().get(0).getCorrected());
		assertMistake("0 FIRST UNKNOWN_NAME[Weather]", lines.with(Field.FIRST, "40 + Weather"));
		assertMistake("0 FIRST UNKNOWN_NAME[Machine load] use Load", lines.with(Field.FIRST, "2 * Machine load"));
		assertMistake("0 SECOND HAS_STATES[Age]", lines.with(Field.SECOND, "2 * Age"));
		assertMistake("0 FIRST DECIMAL_COMMA[] use 0.5", lines.with(Field.FIRST, "40 + 0,5 * Load"));
		assertEquals("40 + 0.5 * Load", lines.with(Field.FIRST, "40 + 0,5 * Load").getMistakes().get(0).getCorrected());
		assertMistake("0 FIRST TWO_WAYS[]", lines.with(Field.FIRST, "Load+1,000"));
		assertMistake("0 FIRST TWO_WAYS[]", lines.with(Field.FIRST, "0,5 * Load + 1,000,000"));
		assertMistake("0 FIRST DECIMAL_COMMA[] use 0.5", lines.with(Field.FIRST, "Load + 0,500"));
		CaseLines inPortuguese = CaseLines.starting(PT).withParents(WORKSHOP);
		assertMistake("0 FIRST POINT_TWO_WAYS[1.000, 1000, 1.0]", inPortuguese.with(Field.FIRST, "1.000 + Load"));
		assertMistake("0 FIRST POINT_TWO_WAYS[14.125, 14125, 14.1250]", inPortuguese.with(Field.FIRST, "14.125 * Load"));
		assertMistake("0 FIRST TWO_WAYS[]", inPortuguese.with(Field.FIRST, "14.125"));
		String[][] commas = { { "14,125 * Load", "14.1250" }, { "1,000 + Load", "1.0" }, { "0,125 * Load", "0.125" },
				{ "14,120 * Load + 2,000", "14.12" } };
		for (String[] each : commas) {
			CaseLines typed = inPortuguese.with(Field.FIRST, each[0]);
			assertMistake("0 FIRST DECIMAL_COMMA[] use " + each[1], typed);
			assertEquals("the button isn't a dead end: " + each[0], Collections.emptyList(),
					typed.with(Field.FIRST, typed.getMistakes().get(0).getCorrected()).getMistakes());
		}
		assertMistake("0 FIRST TWO_WAYS[]", inPortuguese.with(Field.FIRST, "Load * 12.500.000"));
		for (String formula : new String[] { "0.5 * Load", "1.5 + Load", "0.125 * Load", "1000 + Load" }) {
			assertEquals(formula, Collections.emptyList(), inPortuguese.with(Field.FIRST, formula).getMistakes());
		}
		assertEquals("in English it is a decimal point", Collections.emptyList(), lines.with(Field.FIRST, "1.000 + Load").getMistakes());
		assertMistake("0 FIRST NOT_A_FORMULA[]", lines.with(Field.FIRST, "40 + "));
		assertMistake("0 FIRST NOT_A_FORMULA[) + 1]", lines.with(Field.FIRST, "Load) + 1"));
		assertMistake("0 FIRST NOT_A_NUMBER[]", start.with(Field.FIRST, "Load"));
		for (String right : new String[] { "sqrt(Load)", "max(1,5)", "-Load", "`Load` / 2e1", "sqrt(0.04)" }) {
			assertEquals(right, Collections.emptyList(), lines.with(Field.FIRST, right).getMistakes());
		}
		assertEquals("a comment doesn't take the rest away", "truncate(normal(mean: Load, sd: 20), 0, 100)",
				lines.with(Field.FIRST, "Load // so far").toPart(null).getDistribution().toString());
	}

	/** Two names that are as close: nobody guesses. */
	@Test
	public void aNameIsOfferedOnlyWhenOneIsClosest() {
		CaseLines lines = start.withParents(Arrays.asList(Parent.number("Load1", null, NumericType.REAL),
				Parent.number("Load2", null, NumericType.REAL), Parent.number("My speed", null, NumericType.REAL)));
		assertMistake("0 FIRST UNKNOWN_NAME[Load]", lines.with(Field.FIRST, "Load"));
		assertMistake("0 FIRST UNKNOWN_NAME[Lod1] use Load1", lines.with(Field.FIRST, "Lod1"));
		assertEquals("in back-quotes, as the language writes it", "2 * `My speed`",
				lines.with(Field.FIRST, "2 * Myspeed").getMistakes().get(0).getCorrected());
	}

	/** From 3 to 5 is 3, 4 or 5 where there are only whole numbers; the engine writes that as from 3 to below 6. */
	@Test
	public void betweenWholeNumbersCountsBothEnds() {
		Parent count = Parent.number("Count", null, NumericType.whole(0, 10));
		CaseLines lines = start.withParents(Arrays.asList(count)).withNewLine().with(0, Field.FIRST, "70");
		lines = lines.withWhen(0, Arrays.asList(Condition.number("Count", Relation.BETWEEN, "3", "5")));
		NumericPart part = lines.toPart(null);
		assertTrue(part.getDistribution().toString(), part.getDistribution().toString().contains("Count >= 3 and Count < 6"));
		assertEquals(lines, CaseLines.from(part, Arrays.asList(count), Locale.ENGLISH));
		assertEquals("also from a text", lines, lines.asText().asLines());
		CaseLines one = lines.withWhen(0, Arrays.asList(Condition.number("Count", Relation.BETWEEN, "3", "3")));
		assertEquals("one value is a range", Collections.emptyList(), one.getMistakes());
		assertEquals(one, CaseLines.from(one.toPart(null), Arrays.asList(count), Locale.ENGLISH));
		assertMistake("0 WHEN UNIFORM_ORDER[]", lines.withWhen(0, Arrays.asList(Condition.number("Count", Relation.BETWEEN, "3", "2"))));
		CaseLines below = lines.withWhen(0, Arrays.asList(Condition.number("Count", Relation.BELOW, "", "5")));
		assertTrue("below stays below", below.toPart(null).getDistribution().toString().contains("Count < 5"));

		Parent real = Parent.number("Count", null, NumericType.real(0, 10));
		assertEquals("it goes on meaning the same", "6", lines.withParents(Arrays.asList(real)).getWhen(0).get(0).getHigh());
		assertEquals(lines, lines.withParents(Arrays.asList(real)).withParents(Arrays.asList(count)));
		CaseLines half = lines.withWhen(0, Arrays.asList(Condition.number("Count", Relation.BETWEEN, "3", "2")));
		assertEquals("typed text stays", half, half.withParents(Arrays.asList(count)));
	}

	/** Every range in a file is shown without a mistake and is written again with the same meaning, odd ones too. */
	@Test
	public void rangesOfWholeNumbersFromAFileKeepTheirMeaning() {
		Parent count = Parent.number("Count", null, NumericType.whole(0, 10));
		String[] numbers = { "2", "2.5", "3", "3.2", "4", "5.5" };
		for (String low : numbers) {
			for (String high : numbers) {
				if (Double.parseDouble(low) < Double.parseDouble(high)) {
					NumericPart part = NumericPart.numeric(NumericType.REAL, NumericParser.numeric("case { Count >= " + low + " and Count < " + high
							+ " -> normal(1, 1); else -> normal(2, 1) }", NumericType.REAL,
							ParentTypes.of(Collections.singletonMap("Count", NumericType.whole(0, 10)), Collections.<String, List<String>>emptyMap())),
							Collections.<Double>emptyList(), 4);
					CaseLines lines = CaseLines.from(part, Arrays.asList(count), Locale.ENGLISH);
					assertEquals(low + " " + high, Collections.emptyList(), lines.getMistakes());
					Condition again = CaseLines.from(lines.toPart(null), Arrays.asList(Parent.number("Count", null, NumericType.REAL)),
							Locale.ENGLISH).getWhen(0).get(0);
					for (int value = 0; value <= 10; value++) {
						assertEquals(low + " " + high + " " + value, value >= Double.parseDouble(low) && value < Double.parseDouble(high),
								value >= Double.parseDouble(again.getLow()) && value < Double.parseDouble(again.getHigh()));
					}
				}
			}
		}
	}

	@Test
	public void aConditionSaysWhatIsWrongInIt() {
		CaseLines lines = start.withParents(WORKSHOP).withNewLine();
		assertMistake("0 WHEN EMPTY[]", lines.withWhen(0, Arrays.asList(Condition.number("Load", Relation.BELOW, "", " "))));
		assertMistake("0 WHEN TWO_WAYS[]", lines.withWhen(0, Arrays.asList(Condition.number("Load", Relation.FROM, "1,000", ""))));
		assertMistake("0 WHEN UNIFORM_ORDER[]", lines.withWhen(0, Arrays.asList(Condition.number("Load", Relation.BETWEEN, "5", "5"))));
		assertMistake("0 WHEN PARENT_GONE[Type]", lines.withParents(Arrays.asList(AGE, LOAD)));
		assertMistake("0 WHEN STATE_GONE[Type, press]",
				lines.withParents(Arrays.asList(Parent.withStates("Type", null, Arrays.asList("drill", "saw")))));
		assertMistake("0 WHEN OTHER_VALUES[Type]", lines.withParents(Arrays.asList(Parent.number("Type", null, NumericType.REAL))));
		assertNull(lines.withParents(NONE).getUses());
	}

	/** Typed lines become the text of the file, and the same lines again; what is counted is what the engine chooses. */
	@Test
	public void randomLinesComeBackTheSame() {
		Random random = new Random(2804);
		for (int round = 0; round < 3000; round++) {
			Locale locale = round % 2 == 0 ? Locale.ENGLISH : PT;
			boolean whole = random.nextInt(4) == 0;
			CaseLines lines = CaseLines.starting(locale).with(Field.HIGHEST, random.nextInt(5) == 0 ? "" : "120").withParents(WORKSHOP);
			int count = random.nextInt(5);
			for (int i = 0; i < count; i++) {
				lines = lines.withNewLine().withWhen(i, randomConditions(random, locale));
			}
			for (int i = 0; i <= count; i++) {
				if (whole || random.nextInt(3) == 0) {
					lines = lines.withShape(i, Shape.UNIFORM).with(i, Field.FIRST, "" + random.nextInt(50))
							.with(i, Field.SECOND, "" + (50 + random.nextInt(50)));
				} else if (random.nextBoolean()) {
					lines = lines.with(i, Field.FIRST, CaseLines.write(random.nextInt(900) / 4.0, Locale.ENGLISH) + " * Load - " + random.nextInt(50));
				} else {
					lines = lines.with(i, Field.FIRST, CaseLines.write(random.nextInt(900) / 8.0, locale));
				}
			}
			lines = lines.withWhole(whole);
			assertEquals(Collections.emptyList(), lines.getMistakes());
			NumericPart part = lines.toPart(null);
			CaseLines again = CaseLines.from(part, WORKSHOP, locale);
			assertEquals(part.getDistribution().toString(), lines, again);
			assertEquals(part, again.toPart(part));
			CaseLines text = lines.asText();
			assertEquals(Collections.emptyList(), text.getMistakes());
			assertEquals("lines, text, lines", lines, text.asLines());
			assertEquals(part, text.toPart(null));
			assertEquals("typed, it is read the same", text, text.with(Field.TEXT, text.getText(Field.TEXT).replaceAll("\\s+", " ")));
			assertEquals("another end moves both", lines.with(Field.LOWEST, "-7").toPart(null), text.with(Field.LOWEST, "-7").toPart(null));
			assertEquals(lines.with(Field.HIGHEST, "").toPart(null), text.with(Field.HIGHEST, "").toPart(null));
			assertEquals(part.getDistribution().toString(), chosen(lines), lines.getUses().toString());
			if (round % 10 < 2) { // in both languages
				assertRenamed(part, lines);
			}
		}
	}

	/** New names give what the engine's own renaming gives. */
	private static void assertRenamed(NumericPart part, CaseLines lines) {
		Map<String, String> none = Collections.<String, String>emptyMap();
		CaseLines load = lines.renamed("Load", "My load", none)
				.withParents(Arrays.asList(TYPE, AGE, Parent.number("My load", null, NumericType.real(0, 100).withUnit("kW"))));
		assertEquals(part.withDistribution(part.getDistribution().renamed("Load", "My load", none)), load.toPart(null));
		Map<String, String> states = new HashMap<String, String>();
		states.put("press", "saw"); // they swap
		states.put("saw", "press");
		CaseLines type = lines.renamed("Type", "Kind", states)
				.withParents(Arrays.asList(Parent.withStates("Kind", null, Arrays.asList("saw", "drill", "press", "lathe")), AGE, LOAD));
		assertEquals(part.withDistribution(part.getDistribution().renamed("Type", "Kind", states)), type.toPart(null));
	}

	/** A node may be called mean or case; what isn't the node keeps its word, also in a text that isn't right yet. */
	@Test
	public void newNameLeavesTheWordsOfTheLanguage() {
		Map<String, String> none = Collections.emptyMap();
		CaseLines text = start.withParents(WORKSHOP).asText().with(Field.TEXT,
				"case { `case` = a -> normal(mean : mean + 1, sd: 2); else -> normal(mean: `case` + inf, sd: `mean`) oops");
		assertEquals("case { `case` = a -> normal(mean : Back + 1, sd: 2); else -> normal(mean: `case` + inf, sd: Back) oops",
				text.renamed("mean", "Back", none).getText(0, Field.TEXT));
		assertEquals("case { Kind = a -> normal(mean : mean + 1, sd: 2); else -> normal(mean: Kind + inf, sd: `mean`) oops",
				text.renamed("case", "Kind", none).getText(0, Field.TEXT));
		assertEquals(text.getText(0, Field.TEXT), text.renamed("inf", "Back", none).getText(0, Field.TEXT));
	}

	/** The network goes on with the lines that are left. */
	@Test
	public void withoutWhatIsGone() {
		CaseLines lines = start.withParents(WORKSHOP).withNewLine().withNewLine()
				.withWhen(0, Arrays.asList(is(TYPE, "press"), is(AGE, "new"))).with(0, Field.FIRST, "10")
				.withWhen(1, Arrays.asList(is(AGE, "old"))).with(1, Field.FIRST, "20").with(2, Field.FIRST, "Load / 2");
		lines = CaseLines.from(lines.toPart(null), WORKSHOP, Locale.ENGLISH); // as the network has them
		assertSame("nothing is gone", lines, lines.withoutWhatIsGone());
		CaseLines noType = lines.withParents(Arrays.asList(AGE, LOAD)).withoutWhatIsGone();
		assertEquals("20 Load / 2", noType.getText(0, Field.FIRST) + " " + noType.getText(1, Field.FIRST));
		CaseLines noLoad = lines.withParents(Arrays.asList(TYPE, AGE)).withoutWhatIsGone();
		assertEquals("10 20 50 20", noLoad.getText(0, Field.FIRST) + " " + noLoad.getText(1, Field.FIRST) + " "
				+ noLoad.getText(2, Field.FIRST) + " " + noLoad.getText(2, Field.SECOND));
		CaseLines text = lines.asText().withParents(Arrays.asList(TYPE, AGE)).withoutWhatIsGone();
		assertFalse(text.isText());
		assertEquals(CaseLines.starting(Locale.ENGLISH).toPart(null), text.toPart(null));
		for (String[] ends : new String[][] { { "", "" }, { "5", "" }, { "", "5" }, { "0", "100" } }) {
			for (boolean whole : new boolean[] { false, true }) {
				CaseLines open = start.withParents(WORKSHOP).with(Field.LOWEST, ends[0]).with(Field.HIGHEST, ends[1])
						.withShape(Shape.UNIFORM).with(Field.FIRST, "5").with(Field.SECOND, "Load + 5").withWhole(whole);
				open = CaseLines.from(open.toPart(null), WORKSHOP, Locale.ENGLISH).withParents(NONE).withoutWhatIsGone();
				assertEquals(ends[0] + ".." + ends[1] + " " + whole, Collections.emptyList(), open.getMistakes());
				assertFalse(open.toPart(null).getDistribution().toString().contains("Load"));
			}
		}
	}

	private static CaseLines text(Locale locale, String typed) {
		return CaseLines.starting(locale).withParents(WORKSHOP).asText().with(Field.TEXT, typed);
	}

	@Test
	public void aTextHasACaseOnEachLine() {
		CaseLines lines = start.withParents(WORKSHOP).withNewLine().withWhen(0, Arrays.asList(is(AGE, "used"))).asText();
		assertEquals("case {\n  Age = used -> truncate(normal(mean: 50, sd: 20), 0, 100);\n  else -> truncate(normal(mean: 50, sd: 20), 0, 100)\n}",
				lines.getText(Field.TEXT));
		assertEquals("the same object", lines, lines.asText());
		CaseLines wide = lines.with(Field.TEXT, "case { Age = used and Type = press -> normal(50 + 0.5 * Load, 20); else -> normal(50, 20) }");
		assertEquals("a long one has two lines", "case {\n  Age = used and Type = press ->\n    truncate(normal(mean: 50 + 0.5 * Load, sd: 20), 0, 100);\n"
				+ "  else -> truncate(normal(mean: 50, sd: 20), 0, 100)\n}", wide.getText(Field.TEXT));
	}

	/** A normal is kept between the ends as in the lines, however it is typed; one that is cut off elsewhere is left alone. */
	@Test
	public void theTextFollowsTheEnds() {
		CaseLines typed = text(Locale.ENGLISH, "normal(40 + 0.5*Load, 5)");
		assertEquals("truncate(normal(mean: 40 + 0.5 * Load, sd: 5), 0, 100)", typed.getText(Field.TEXT));
		assertEquals("truncate(normal(mean: 40 + 0.5 * Load, sd: 5), 0, 200)", typed.with(Field.HIGHEST, "200").getText(Field.TEXT));
		CaseLines open = typed.with(Field.HIGHEST, "").with(Field.LOWEST, "");
		assertEquals("normal(mean: 40 + 0.5 * Load, sd: 5)", open.getText(Field.TEXT));
		assertEquals("through a wrong end and back", typed, open.with(Field.LOWEST, "x").with(Field.LOWEST, "0").with(Field.HIGHEST, "100"));
		CaseLines cut = text(Locale.ENGLISH, "truncate(normal(40, 5), 10, 50)").with(Field.HIGHEST, "200");
		assertEquals("truncate(normal(mean: 40, sd: 5), 10, 50)", cut.getText(Field.TEXT));
		CaseLines wrong = text(Locale.ENGLISH, "truncate(normal(40, 5), 0, 100").with(Field.HIGHEST, "200");
		assertEquals("a text that can't be read yet follows later", "truncate(normal(mean: 40, sd: 5), 0, 200)",
				wrong.with(Field.TEXT, "truncate(normal(40, 5), 0, 100)").getText(Field.TEXT));
	}

	@Test
	public void startingNumbersFollowTheScaleInTheTextToo() {
		CaseLines text = start.asText();
		assertTrue(text.hasStartingNumbers());
		assertEquals("truncate(normal(mean: 100, sd: 40), 0, 200)", text.with(Field.HIGHEST, "200").following().getText(Field.TEXT));
		assertNull(text(Locale.ENGLISH, "uniform(0, 5)").following());
	}

	/** @param use what the button offers and the text it makes, or null */
	private static void assertWrongText(String expected, String corrected, CaseLines text) {
		assertEquals(text.getMistakes().toString(), 1, text.getMistakes().size());
		CaseLines.Mistake mistake = text.getMistakes().get(0);
		assertEquals(expected, mistake.getPosition() + " " + mistake);
		assertEquals(corrected, mistake.getCorrected());
		assertNull("no way to the lines", text.asLines());
		if (corrected != null) {
			assertEquals(Collections.emptyList(), text.with(Field.TEXT, corrected).getMistakes());
		}
	}

	@Test
	public void aTextSaysWhatIsWrongAndWhere() {
		Locale en = Locale.ENGLISH;
		assertWrongText("0 TEXT NOT_A_FORMULA[]", null, text(en, ""));
		assertWrongText("12 TEXT NOT_A_FORMULA[]", null, text(en, "normal(40, 5"));
		assertWrongText("7 TEXT NOT_A_FORMULA[* 40, 5)]", null, text(en, "normal(* 40, 5)"));
		assertWrongText("7 TEXT UNKNOWN_NAME[Laod] use Load", "normal(Load, 5)", text(en, "normal(Laod, 5)"));
		assertWrongText("7 TEXT UNKNOWN_NAME[Zebra]", null, text(en, "normal(Zebra, 5)"));
		assertWrongText("0 TEXT UNKNOWN_DISTRIBUTION[norml] use normal", "normal(40, 5)", text(en, "norml(40, 5)"));
		assertWrongText("0 TEXT UNKNOWN_DISTRIBUTION[lognormal]", null, text(en, "lognormal(40, 5)"));
		assertWrongText("7 TEXT HAS_STATES[Age, new]", null, text(en, "normal(Age, 5)"));
		assertWrongText("13 TEXT STATE_GONE[Age, usde] use used", "case { Age = used -> uniform(0, 5); else -> uniform(1, 5) }",
				text(en, "case { Age = usde -> uniform(0, 5); else -> uniform(1, 5) }"));
		assertWrongText("-1 TEXT DEVIATION_NOT_POSITIVE[]", null, text(en, "normal(40, 0)"));
		assertWrongText("-1 TEXT OUTSIDE_THE_ENDS[]", null, text(en, "uniform(40, 500)"));
		assertWrongText("7 TEXT TWO_WAYS[]", null, text(en, "normal(1,000, 5)"));
		assertWrongText("7 TEXT DECIMAL_COMMA[] use 72.5", "normal(72.5, 5)", text(PT, "normal(72,5, 5)"));
		assertWrongText("7 TEXT POINT_TWO_WAYS[14.125, 14125, 14.1250]", null, text(PT, "normal(14.125, 5)"));
		CaseLines whole = CaseLines.starting(en).withShape(Shape.UNIFORM).withWhole(true).asText();
		assertWrongText("0 TEXT NORMAL_NOT_WHOLE[]", null, whole.with(Field.TEXT, "normal(40, 5)"));
	}

	private static String randomText(Random random, int depth) {
		String formula = random.nextBoolean() ? "" + random.nextInt(40) : random.nextInt(9) / 8.0 + " * Load + 3";
		int kind = random.nextInt(depth > 2 ? 4 : 7);
		if (kind > 3) {
			String[] conditions = { "Type = press", "not Age = new", "Load < 7.5", "Load >= 2 and Load < 9", "Load * 2 > 8 or Type != saw",
					"(Age = old or Load <= 3) and Type = saw" };
			return "case { " + conditions[random.nextInt(6)] + " -> " + randomText(random, depth + 1) + "; else -> "
					+ randomText(random, depth + 1) + " }";
		}
		return new String[] { "normal(" + formula + ", 5)", "uniform(3, 50)", "truncate(normal(" + formula + ", 5), 10, 50)",
				"bins { 0..10: 0.25, 10..120: 0.75 }" }[kind];
	}

	/** Every text comes back the same, and one with something typed into it or taken out is read or has a mistake, never both. */
	@Test
	public void randomTextsAreReadOrHaveAMistake() {
		Random random = new Random(42);
		int right = 0;
		for (int round = 0; round < 4000; round++) {
			Locale locale = round % 2 == 0 ? Locale.ENGLISH : PT;
			CaseLines text = text(locale, "uniform(0, 1)").with(Field.HIGHEST, "120").with(Field.TEXT, randomText(random, 0));
			String typed = text.getText(Field.TEXT);
			assertEquals(typed, Collections.emptyList(), text.getMistakes());
			CaseLines again = CaseLines.from(text.toPart(null), WORKSHOP, locale);
			assertEquals(typed, typed, again.asText().getText(Field.TEXT));
			assertEquals(typed, again.isText(), text.asLines() == null);
			assertEquals(typed, again.isText(), text.getObstacle() != null);
			if (round % 10 < 2) {
				assertRenamed(text.toPart(null), text);
			}
			int at = random.nextInt(typed.length());
			String put = new String[] { "", "`", "x", ",", ".", "(", "}", " or ", "5", "\n" }[random.nextInt(10)];
			CaseLines changed = text.with(Field.TEXT, typed.substring(0, at) + put + typed.substring(at + random.nextInt(2)));
			changed.getNames(Field.TEXT, typed, at);
			if (changed.getMistakes().isEmpty()) {
				right++;
				changed.toPart(null);
			} else {
				assertNull(changed.asLines());
			}
		}
		assertTrue("both happen: " + right, right > 400 && right < 3600);
	}

	/** The engine's own 14.125 isn't asked about in Portuguese, also after another part of the text changes. */
	@Test
	public void aDecimalPointFromTheEngineIsRight() {
		CaseLines text = CaseLines.starting(PT).with(Field.FIRST, "14,125").asText();
		assertEquals(Collections.emptyList(), text.getMistakes());
		CaseLines changed = text.with(Field.TEXT, text.getText(Field.TEXT).replace("sd: 20", "sd: 7"));
		assertEquals(Collections.emptyList(), changed.getMistakes());
		assertEquals("14,125", changed.asLines().getText(Field.FIRST));
	}

	private String names(Field field, String typed) {
		int caret = typed.indexOf('|');
		return start.withParents(ODD).getNames(field, typed.replace("|", ""), caret).toString();
	}

	private static final List<Parent> ODD = Arrays.asList(Parent.withStates("Type", "Kind of machine", Arrays.asList("press", "hand press", "true")),
			Parent.number("Load", "Weight on it", NumericType.REAL), Parent.number("Load 2", null, NumericType.REAL),
			Parent.number("Loa", null, NumericType.REAL));

	@Test
	public void namesAreOfferedWhileOneIsTyped() {
		assertEquals("[0 Load, 0 `Load 2`, 0 Loa]", names(Field.FIRST, "l|"));
		assertEquals("the one that is there is first", "[11 Loa, 11 Load, 11 `Load 2`]", names(Field.FIRST, "40 + 0.5 * Loa|"));
		assertEquals("the long name", "[4 Load]", names(Field.SECOND, "2 + weig| * 3"));
		assertEquals("only numbers in a formula", "[]", names(Field.FIRST, "Typ|"));
		assertEquals("[7 Type]", names(Field.TEXT, "case { ty|"));
		assertEquals("[14 press]", names(Field.TEXT, "case { Type = pr|"));
		assertEquals("[15 `hand press`]", names(Field.TEXT, "case { Type != h|"));
		assertEquals("[14 true]", names(Field.TEXT, "case { Type = tr|"));
		assertEquals("[4 `Load 2`]", names(Field.FIRST, "2 * `load |"));
		for (String nothing : new String[] { "|", "2|", "2e|", "Load + |", "Lo|ad", "x|", "`Load 2`|" }) {
			assertEquals(nothing, "[]", names(Field.FIRST, nothing));
		}
		CaseLines order = start.withParents(Arrays.asList(Parent.number("Order", "Minimum order", NumericType.REAL),
				Parent.number("Normal_load", null, NumericType.REAL)));
		for (String word : new String[] { "or", "min", "normal" }) { // else Enter would put the node in its place
			assertEquals(word, "[]", order.getNames(Field.TEXT, "case { Order < 5 " + word, 17 + word.length()).toString());
			assertEquals(word, 1, order.getNames(Field.TEXT, "case { Order < 5 " + word.substring(0, word.length() - 1), 16 + word.length()).size());
		}
		assertEquals("one more letter", 1, order.getNames(Field.TEXT, "case { ord", 10).size());
		assertEquals("in quotes it is a name", 1, order.getNames(Field.TEXT, "case { `or", 10).size());
		assertEquals("nothing is left to offer", "[]", start.withParents(Arrays.asList(LOAD)).getNames(Field.FIRST, "Load", 4).toString());
	}

	private static List<Condition> randomConditions(Random random, Locale locale) {
		List<Condition> when = new ArrayList<Condition>();
		for (Parent parent : WORKSHOP) {
			if (random.nextBoolean()) {
				continue;
			}
			int low = random.nextInt(60);
			Relation relation = Relation.values()[2 + random.nextInt(3)];
			when.add(parent.isNumber()
					? Condition.number(parent.getName(), relation, CaseLines.write(low + 0.5, locale), "" + (low + 1 + random.nextInt(40)))
					: Condition.state(parent.getName(), Relation.values()[random.nextInt(2)],
							parent.getStates().get(random.nextInt(parent.getStates().size()))));
		}
		return when.isEmpty() ? Arrays.asList(is(AGE, "used")) : when;
	}

	/** Counts by hand: in which cases a line matches and none before it takes the whole case. */
	private static String chosen(CaseLines lines) {
		int[] cases = new int[lines.getLineCount()];
		boolean[] part = new boolean[lines.getLineCount()];
		for (String type : TYPE.getStates()) {
			for (String age : AGE.getStates()) {
				boolean open = false;
				for (int i = 0; i < cases.length; i++) {
					boolean matches = true;
					boolean number = false;
					for (Condition each : lines.getWhen(i)) {
						String state = each.getParent().equals("Type") ? type : each.getParent().equals("Age") ? age : null;
						number |= state == null;
						matches &= state == null || state.equals(each.getState()) == (each.getRelation() == Relation.IS);
					}
					if (matches) {
						open |= number;
						cases[i]++;
						part[i] |= open;
						if (!number) {
							break;
						}
					}
				}
			}
		}
		List<String> uses = new ArrayList<String>();
		for (int i = 0; i < cases.length; i++) {
			uses.add((part[i] ? "part of " : "") + cases[i]);
		}
		return uses.toString();
	}
}
