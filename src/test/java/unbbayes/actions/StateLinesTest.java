package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;
import unbbayes.prs.bn.numeric.DistributionText.Obstacle;
import unbbayes.prs.bn.numeric.NodeDistribution;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentReference;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.bn.numeric.ParentValues;

/** The lines of a node with states below a number: chances that change at limits (#2804, docs/design/numeric-nodes.md). */
public class StateLinesTest {

	private static final List<String> ALARM = Arrays.asList("off", "warning", "siren");
	private static final List<String> SWITCH = Arrays.asList("on", "off");
	private static final NumericType DEGREES = NumericType.real(0, 200).withUnit("\u00b0C");
	private static final Parent TEMPERATURE = Parent.number("Temperature", null, DEGREES);
	private static final Parent TEST = Parent.withStates("Test", null, Arrays.asList("yes", "no"));
	private static final Parent COUNT = Parent.number("Count", null, NumericType.whole(0, 20));
	private static final List<Parent> ABOVE = Arrays.asList(TEST, TEMPERATURE, COUNT);

	private static NodeDistribution read(String text, List<String> states) {
		java.util.Map<String, NumericType> numbers = new java.util.HashMap<String, NumericType>();
		numbers.put("Temperature", DEGREES);
		numbers.put("Count", NumericType.whole(0, 20));
		return NumericParser.discrete(text, states, ParentTypes.of(numbers, Collections.singletonMap("Test", TEST.getStates())));
	}

	private static CaseLines lines(String text, List<String> states) {
		return CaseLines.from(read(text, states), states, ABOVE, Locale.ENGLISH);
	}

	/** Each step in words: when | from | to | chances. */
	private static String seen(CaseLines lines) {
		StringBuilder seen = new StringBuilder();
		for (int i = 0; i < lines.getLineCount(); i++) {
			for (Condition each : lines.getWhenOfCase(i)) {
				seen.append(each.getParent()).append(' ').append(each.getRelation()).append(' ').append(each.getState())
						.append(each.getLow()).append("..").append(each.getHigh()).append(' ');
			}
			seen.append('|').append(lines.getStepStart(i)).append('|').append(lines.getStepEnd(i)).append('|');
			for (int state = 0; state < lines.getOwnStates().size(); state++) {
				seen.append(state == 0 ? "" : " ").append(lines.getChance(i, state));
			}
			seen.append("; ");
		}
		return seen.toString();
	}

	/** Picture 14 of the design page. */
	@Test
	public void threeStatesAndASecondNodeAbove() {
		CaseLines lines = lines("case { Test = yes -> categorical([1, 0, 0]); Temperature < 80 -> categorical([1, 0, 0]);"
				+ " Temperature < 90 -> categorical([0.05, 0.95, 0]); else -> categorical([0, 0.02, 0.98]) }", ALARM);
		assertEquals("Test IS yes.. |null|null|100 0 0; |null|80|100 0 0; |80|90|5 95 0; |90|null|0 2 98; ", seen(lines));
		assertEquals("Temperature", lines.getLimited().getName());
		assertEquals("1 1 1 3", lines.getCaseStart(1) + " " + lines.getCaseStart(2) + " " + lines.getCaseStart(3) + " " + lines.getCaseEnd(1));
		assertEquals("[1, 1, 1, 1]", lines.getUsesOfCases().toString());
		assertEquals(Collections.emptyList(), lines.getMistakes());
		assertEquals(lines, lines.asText().asLines());
	}

	@Test
	public void anotherOrderInTheFileIsPutInSteps() {
		assertEquals("|null|90|0 100; |90|null|100 0; ", seen(lines("case { Temperature >= 90 -> categorical([1, 0]); else -> categorical([0, 1]) }", SWITCH)));
		assertEquals("|null|50|10 90; |50|80|70 30; |80|null|10 90; ", seen(lines(
				"case { Temperature >= 50 and Temperature < 80 -> categorical([0.7, 0.3]); else -> categorical([0.1, 0.9]) }", SWITCH)));
		assertEquals("a part of a case keeps its condition", "Test IS yes.. Temperature FROM 90.. |null|null|100 0; |null|null|0 100; ",
				seen(lines("case { Test = yes and Temperature >= 90 -> categorical([1, 0]); else -> categorical([0, 1]) }", SWITCH)));
		assertEquals("bernoulli of a number", "|null|null|30 70; ", seen(CaseLines.from(read("bernoulli(0.3)", Arrays.asList("true", "false")),
				Arrays.asList("true", "false"), ABOVE, Locale.ENGLISH)));
	}

	@Test
	public void whatLinesCannotShowStaysAText() {
		String curve = "categorical(softmax([0.19975 * Temperature - 18.976, 0]))";
		CaseLines text = lines(curve, SWITCH);
		assertTrue(text.isText());
		assertEquals(Obstacle.FORMULA, text.getObstacle());
		assertNull(text.asLines());
		assertEquals(read(curve, SWITCH), text.toPart(null).getDistribution());
		CaseLines or = lines("case { Test = yes or Temperature < 5 -> categorical([1, 0]); else -> categorical([0, 1]) }", SWITCH);
		assertEquals(Obstacle.OR, or.getObstacle());
		CaseLines wrong = or.with(Field.TEXT, "categorcal([1, 0])");
		assertEquals("[TEXT UNKNOWN_DISTRIBUTION[categorcal] use categorical]", wrong.getMistakes().toString());
	}

	@Test
	public void typingAChance() {
		CaseLines lines = CaseLines.ofStates(SWITCH, new double[] { 1, 0 }, ABOVE, Locale.ENGLISH);
		assertEquals("the other state gets the rest", "|null|null|12.3 87.7; ", seen(lines.withChance(0, 0, " 12.3 % ")));
		assertEquals("|null|null|99.9 0.1; ", seen(lines.withChance(0, 1, "0.1")));
		assertEquals("[0 CHANCE NOT_A_CHANCE[]]", lines.withChance(0, 0, "120").getMistakes().toString());
		assertEquals("[0 CHANCE EMPTY[]]", lines.withChance(0, 0, "").getMistakes().toString());
		CaseLines three = CaseLines.ofStates(ALARM, new double[] { 1, 0, 0 }, ABOVE, Locale.ENGLISH).withChance(0, 1, "5");
		assertEquals("[0 CHANCE CHANCES_SUM[105]]", three.getMistakes().toString());
		assertEquals("categorical([0.95, 0.05, 0])", three.withChance(0, 0, "95").toPart(null).getDistribution().toString());
		CaseLines comma = CaseLines.ofStates(SWITCH, new double[] { 1, 0 }, ABOVE, Locale.forLanguageTag("pt-BR")).withChance(0, 0, "12,5");
		assertEquals("|null|null|12,5 87,5; ", seen(comma));
	}

	@Test
	public void limitsComeAndGoWithoutChangingAChance() {
		CaseLines lines = CaseLines.ofStates(SWITCH, new double[] { 0.2, 0.8 }, Arrays.asList(TEST, TEMPERATURE), Locale.ENGLISH).withNewLimit(0);
		assertEquals("|null|100|20 80; |100|null|20 80; ", seen(lines));
		lines = lines.withStepEnd(0, "90").withNewLimit(0);
		assertEquals("|null|90|20 80; |90|145|20 80; |145|null|20 80; ", seen(lines));
		assertEquals("[1 LIMIT LIMIT_ORDER[]]", lines.withStepEnd(1, "90").getMistakes().toString());
		assertEquals("[1 LIMIT EMPTY[]]", lines.withStepEnd(1, "").getMistakes().toString());
		CaseLines outside = lines.withStepEnd(1, "200");
		assertEquals("[1 LIMIT LIMIT_OUTSIDE[Temperature, 0, 200 \u00b0C, 200]]", outside.getLimitsOutside().toString());
		assertEquals("it does no harm", Collections.emptyList(), outside.getMistakes());
		assertEquals("[true, true, false]", Arrays.asList(outside.isStepPossible(0), outside.isStepPossible(1), outside.isStepPossible(2)).toString());
		assertEquals("|null|90|20 80; |90|null|20 80; ", seen(lines.withoutLine(1)));

		CaseLines cases = lines.withoutLine(1).withNewCase();
		assertEquals("Test IS yes.. |null|90|20 80; Test IS yes.. |90|null|20 80; |null|90|20 80; |90|null|20 80; ", seen(cases));
		assertEquals("Test IS no.. |null|90|20 80; Test IS no.. |90|null|20 80; |null|90|20 80; |90|null|20 80; ",
				seen(cases.withWhenOfCase(1, Arrays.asList(Condition.state("Test", Relation.IS, "no")))));
		assertEquals(lines.withoutLine(1), cases.withoutCase(0));
		CaseLines two = cases.withoutLine(0).withNewCase().withChance(1, 0, "7");
		assertEquals("Test IS yes.. |null|null|20 80; Test IS no.. |null|90|7 93; Test IS no.. |90|null|20 80; ",
				seen(two).substring(0, seen(two).indexOf("; |") + 2));
		CaseLines moved = two.withCaseMoved(2, 0);
		assertTrue(seen(moved), seen(moved).startsWith("Test IS no.. |null|90|7 93; Test IS no.. |90|null|20 80; Test IS yes.. "));
		assertEquals(two, moved.withCaseMoved(0, 2));
	}

	/** Found in the review: this was marked as wrong, although the engine takes it. */
	@Test
	public void aConditionThatStartsAtTheLowestValue() {
		CaseLines lines = lines("case { Temperature >= 0 and Temperature < 37 -> categorical([1, 0]); else -> categorical([0, 1]) }", SWITCH);
		assertEquals("|null|0|0 100; |0|37|100 0; |37|null|0 100; ", seen(lines));
		assertEquals(Collections.emptyList(), lines.getMistakes());
		assertEquals("[0 LIMIT LIMIT_OUTSIDE[Temperature, 0, 200 \u00b0C, 0]]", lines.getLimitsOutside().toString());
		assertFalse(lines.isStepPossible(0));
		assertTrue(lines.isStepPossible(1) && lines.isStepPossible(2));
		assertEquals("|null|37|100 0; |37|null|0 100; ", seen(lines.withoutLimit(0)));
	}

	/** Of a limit above all values, the chances that count are the ones before it. */
	@Test
	public void withoutALimitThatNoValuePasses() {
		String text = "case { Temperature < 90 -> categorical([1, 0]); Temperature < 300 -> categorical([0.3, 0.7]); else -> categorical([0, 1]) }";
		assertEquals("|null|90|100 0; |90|null|30 70; ", seen(lines(text, SWITCH).withoutLimit(1)));
		assertEquals("|null|300|30 70; |300|null|0 100; ", seen(lines(text, SWITCH).withoutLimit(0)));
	}

	@Test
	public void noLimitWhereNoValueIsLeft() {
		CaseLines lines = CaseLines.from(read("case { Count < 20 -> categorical([1, 0]); else -> categorical([0, 1]) }", SWITCH), SWITCH,
				Arrays.asList(COUNT), Locale.ENGLISH);
		assertTrue("20 is the last one", lines == lines.withNewLimit(1));
		lines = lines.withStepEnd(0, "19");
		assertEquals("|null|19|100 0; |19|19|0 100; |20|null|0 100; ", seen(lines.withNewLimit(1)));
	}

	/** With whole numbers only, both ends of a step count: below 3, 3 to 5, from 6 up. */
	@Test
	public void theStepsOfWholeNumbers() {
		CaseLines lines = CaseLines.from(read("case { Count < 3 -> categorical([1, 0]); Count < 6 -> categorical([0.5, 0.5]); else -> categorical([0, 1]) }",
				SWITCH), SWITCH, Arrays.asList(COUNT), Locale.ENGLISH);
		assertEquals("|null|3|100 0; |3|5|50 50; |6|null|0 100; ", seen(lines));
		assertEquals("|null|3|100 0; |3|7|50 50; |8|null|0 100; ", seen(lines.withStepEnd(1, "7")));
		assertEquals("|null|3|100 0; |3|3|50 50; |4|null|0 100; ", seen(lines.withStepEnd(1, "3")));
		assertEquals("[1 LIMIT LIMIT_ORDER[]]", lines.withStepEnd(1, "2").getMistakes().toString());
	}

	@Test
	public void whatIsGoneGoesAndTheRestStays() {
		CaseLines lines = lines("case { Test = yes -> categorical([1, 0]); Temperature < 90 -> categorical([0, 1]); else -> categorical([0.3, 0.7]) }", SWITCH);
		CaseLines without = lines.withParents(Arrays.asList(TEST));
		assertEquals("[1 WHEN PARENT_GONE[Temperature]]", without.getMistakes().toString());
		assertEquals("Test IS yes.. |null|null|100 0; |null|null|30 70; ", seen(without.withoutWhatIsGone()));
		CaseLines text = CaseLines.textFrom(read("bernoulli(logistic(Temperature))", Arrays.asList("true", "false")), Arrays.asList("true", "false"),
				Arrays.asList(TEST), Locale.ENGLISH);
		assertTrue(text.getMistakes().get(0).getProblem().isAboutNodesAbove());
		assertEquals("|null|null|50 50; ", seen(text.withoutWhatIsGone()));
		assertEquals("Heat", lines.renamed("Temperature", "Heat", Collections.<String, String>emptyMap()).getWhen(1).get(0).getParent());
	}

	/** Random cases as a file can have them: shown as steps and written again, they give the same chances everywhere. */
	@Test
	public void stepsKeepTheirMeaning() {
		int inSteps = 0;
		for (int seed = 0; seed < 3000; seed++) {
			Random random = new Random(seed);
			StringBuilder text = new StringBuilder("case { ");
			for (int i = 1 + random.nextInt(5); i > 0; i--) {
				List<String> when = new ArrayList<String>();
				if (random.nextInt(3) == 0) {
					when.add("Test " + (random.nextBoolean() ? "= " : "!= ") + (random.nextBoolean() ? "yes" : "no"));
				}
				if (random.nextInt(8) == 0) {
					when.add("Count >= " + random.nextInt(4));
				}
				if (when.isEmpty() || random.nextInt(4) > 0) {
					int low = random.nextInt(5);
					int kind = random.nextInt(4);
					when.add(kind == 0 ? "Temperature >= " + low : kind == 1 ? "Temperature >= " + low + " and Temperature < " + (low + 1 + random.nextInt(3))
							: "Temperature < " + (1 + low));
				}
				text.append(String.join(" and ", when)).append(" -> ").append(chances(random)).append("; ");
			}
			NodeDistribution first = read(text.append("else -> ").append(chances(random)).append(" }").toString(), SWITCH);
			CaseLines lines = CaseLines.from(first, SWITCH, ABOVE, Locale.ENGLISH);
			assertFalse(first.toString(), lines.isText());
			if (!lines.getMistakes().isEmpty()) { // a limit below another one, which nothing can come up to
				continue;
			}
			NodeDistribution again = lines.toPart(null).getDistribution();
			for (int i = 1; i < lines.getLineCount(); i++) {
				inSteps += lines.getStepStart(i) == null ? 0 : 1;
			}
			for (double temperature = 0; temperature < 9; temperature += 0.5) {
				for (int count = 0; count < 5; count++) {
					for (String test : TEST.getStates()) {
						ParentValues at = values(temperature, count, test);
						assertEquals(first + " at " + temperature + " " + count + " " + test, first.discrete(SWITCH, at)[0], again.discrete(SWITCH, at)[0], 1e-12);
					}
				}
			}
			assertEquals("the same again", lines, CaseLines.from(again, SWITCH, ABOVE, Locale.ENGLISH));
		}
		assertTrue("" + inSteps, inSteps > 1000);
	}

	private static String chances(Random random) {
		int percent = random.nextInt(100);
		return "categorical([" + percent / 100.0 + ", " + (100 - percent) / 100.0 + "])";
	}

	private static ParentValues values(double temperature, double count, String test) {
		return new ParentValues() {
			@Override
			public double number(ParentReference parent) {
				return parent.getName().equals("Count") ? count : temperature;
			}

			@Override
			public String state(ParentReference parent) {
				return test;
			}
		};
	}
}
