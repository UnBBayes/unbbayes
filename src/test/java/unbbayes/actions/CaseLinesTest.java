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

	/** What is refused here stays a text, or a table: nothing is shown that says something else. */
	@Test
	public void whatLinesCannotShowIsNotShown() {
		for (String text : new String[] { "truncate(normal(5, 1), 0, 50)", "bins { 0..10: 0.2, 10..100: 0.8 }",
				"case { Load > 3 -> uniform(0, 5); else -> uniform(1, 5) }", "case { Load < 2 * 3 -> uniform(0, 5); else -> uniform(1, 5) }",
				"case { 3 > Load -> uniform(0, 5); else -> uniform(1, 5) }", "case { not Load < 3 -> uniform(0, 5); else -> uniform(1, 5) }",
				"case { Load < 3 or Load >= 5 -> uniform(0, 5); else -> uniform(1, 5) }",
				"case { Load < 3 -> case { Load < 1 -> uniform(0, 5); else -> uniform(1, 2) }; else -> uniform(1, 5) }" }) {
			assertNull(text, CaseLines.from(part("Real[0..100]", text), Arrays.asList(LOAD), Locale.ENGLISH));
		}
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
			assertEquals(part.getDistribution().toString(), chosen(lines), lines.getUses().toString());
		}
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
