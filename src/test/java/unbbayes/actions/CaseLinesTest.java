package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;

import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Problem;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** What the user fills in for a number (#2804): what it means, what is wrong in it, and the words that depend on it. */
public class CaseLinesTest {

	private static final Locale PT = Locale.forLanguageTag("pt-BR");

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
				CaseLines lines = CaseLines.from(part, locale);
				assertEquals(each[1], Collections.emptyMap(), lines.getProblems());
				assertEquals("also the steps", part, lines.toPart(part));
			}
		}
		NumericPart unit = start.with(Field.UNIT, "kW").toPart(null);
		assertEquals("kW", unit.getType().getUnit());
		assertEquals("kW", CaseLines.from(unit, PT).getText(Field.UNIT));
	}

	@Test
	public void whatOneLineCannotShowIsNotShown() {
		for (String text : new String[] { "truncate(normal(5, 1), 0, 50)", "truncate(normal(Load, 1), 0, 100)", "bins { 0..10: 0.2, 10..100: 0.8 }",
				"case { Load > 3 -> uniform(0, 5); else -> uniform(1, 5) }" }) {
			assertNull(text, CaseLines.from(part("Real[0..100]", text), Locale.ENGLISH));
		}
	}

	@Test
	public void aNumberIsTypedWithAPointOrAComma() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, PT }) {
			for (String text : new String[] { "12.5", "12,5" }) {
				CaseLines lines = CaseLines.starting(locale).with(Field.FIRST, text);
				assertEquals(Collections.emptyMap(), lines.getProblems());
				assertTrue(lines.toPart(null).getDistribution().toString().contains("mean: 12.5,"));
			}
		}
	}

	/** A comma before three digits is a decimal sign in one language and separates thousands in the other; nobody guesses. */
	@Test
	public void whatCouldBeThousandsIsAskedAgain() {
		assertProblem(Problem.TWO_WAYS, Field.HIGHEST, start.with(Field.HIGHEST, "1,000"));
		assertProblem(Problem.TWO_WAYS, Field.HIGHEST, CaseLines.starting(PT).with(Field.HIGHEST, "1.000"));
		assertEquals(Collections.emptyMap(), start.with(Field.HIGHEST, "51.125").getProblems());
		assertEquals(Collections.emptyMap(), CaseLines.starting(PT).with(Field.HIGHEST, "51,125").getProblems());
		assertEquals("0.125 has only one meaning", Collections.emptyMap(), CaseLines.starting(PT).with(Field.SECOND, "0.125").getProblems());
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
		assertEquals("one whole number", Collections.emptyMap(),
				uniform.withWhole(true).with(Field.FIRST, "3").with(Field.SECOND, "3").getProblems());
	}

	@Test(expected = NumericModelException.class)
	public void aProblemGivesNoPart() {
		start.with(Field.FIRST, "abc").toPart(null);
	}

	/** Nothing of a normal is left when its average is far outside the ends; the engine says so, and the sentences stay away. */
	@Test
	public void anAverageFarOutsideHasNoSentence() {
		CaseLines far = start.with(Field.FIRST, "1e9").with(Field.SECOND, "1e-3");
		assertEquals(Collections.emptyMap(), far.getProblems());
		far.getMovedAverage();
		far.getTwoInThree();
	}

	/** Found in the review: twelve digits of an end can lie outside it. */
	@Test
	public void theUniformHasTheEndsAsTheyAre() {
		CaseLines uniform = start.with(Field.LOWEST, "-0.03647867896345821").with(Field.HIGHEST, "-0.020205318484715684")
				.following().withShape(Shape.UNIFORM);
		assertEquals("-0.03647867896345821", uniform.getText(Field.FIRST));
		assertEquals(Collections.emptyMap(), uniform.getProblems());
	}

	/** Every language of the computer gets numbers that can be read again, also one with a decimal sign of its own. */
	@Test
	public void whatIsWrittenCanBeReadInEveryLanguage() {
		for (Locale locale : Locale.getAvailableLocales()) {
			NumericPart part = part("Real[0..200]", "truncate(normal(85.5, 0.25), 0, 200)");
			assertEquals(locale.toString(), part, CaseLines.from(part, locale).toPart(part));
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

	private static void assertProblem(Problem expected, Field field, CaseLines lines) {
		Map<Field, Problem> problems = lines.getProblems();
		assertEquals(Collections.singletonMap(field, expected), problems);
	}
}
