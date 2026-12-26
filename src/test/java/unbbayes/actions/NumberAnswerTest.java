package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.CalculatedNumbers;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** The picture and the words of a number, without a window (#4031). */
public class NumberAnswerTest {

	private static NumericSummary summary(NumericType type, String text) {
		ProbabilisticNetwork network = new ProbabilisticNetwork("one");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("X");
		node.appendState("not computed");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		ParentTypes none = ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap());
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, none), Collections.<Double>emptyList(), 16));
		NumericTables.compute(network);
		new JunctionTreeAlgorithm(network).run();
		return CalculatedNumbers.of(network).summary(node);
	}

	private static NumberAnswer answer(NumericType type, String text) {
		NumericSummary summary = summary(type, text);
		return NumberAnswer.of(summary, type, NumberAnswer.shownBy(summary, type));
	}

	@Test
	public void theCurveOfANormal() {
		NumberAnswer answer = answer(NumericType.REAL, "normal(72, 9)");
		assertEquals("0.1 % is at 44.2 and at 99.8", 40, answer.getLow(), 0);
		assertEquals(100, answer.getHigh(), 0);
		double[] at = answer.getValues();
		double[] heights = answer.getHeights();
		assertEquals(241, at.length);
		for (int i = 1; i < at.length - 1; i++) {
			double z = (at[i] - 72) / 9;
			assertEquals("at " + at[i], Math.exp(-z * z / 2), heights[i], 0.002);
		}
		assertEquals("72.0", answer.writeAverage(Locale.ENGLISH));
		assertEquals("57", answer.writeEnd(answer.getNineOfTen()[0].getValue(), Locale.ENGLISH));
		assertEquals("87", answer.writeEnd(answer.getNineOfTen()[1].getValue(), Locale.ENGLISH));
	}

	@Test
	public void aUniformIsAsHighAtItsEnds() {
		for (double height : answer(NumericType.real(2, 8), "uniform(2, 8)").getHeights()) {
			assertEquals(1, height, 1e-4);
		}
	}

	@Test
	public void oneBarForEachWholeNumber() {
		NumberAnswer answer = answer(NumericType.whole(0, 4), "uniform(0, 4)");
		assertEquals(NumberAnswer.Kind.BARS, answer.getKind());
		assertArrayEquals(new double[] { 0, 1, 2, 3, 4, 5 }, answer.getValues(), 0);
		assertArrayEquals(new double[] { 1, 1, 1, 1, 1 }, answer.getHeights(), 1e-5);
		assertEquals("the last number, not where its bar ends", 4, answer.getHigh(), 0);
	}

	@Test
	public void aBarForSeveralIfThereAreMany() {
		NumberAnswer answer = answer(NumericType.whole(0, 2000), "uniform(300, 499)");
		assertTrue(answer.getHeights().length <= 60);
		double[] at = answer.getValues();
		assertEquals(at[1] - at[0], at[2] - at[1], 0);
		assertTrue(at[1] - at[0] > 1);
		assertEquals(answer.getHigh() + 1, at[at.length - 1], 0);
	}

	/** A range that begins and ends inside a group: no bar stands on a number that can't be, and none is too low because of them. */
	@Test
	public void aGroupEndsWhereTheRangeDoes() {
		NumericType type = NumericType.whole(0, 500);
		double[] usual = NumberAnswer.shownBy(summary(type, "uniform(100, 299)"), type);
		NumericSummary summary = summary(type, "uniform(151, 252)");
		double[] groups = NumberAnswer.of(summary, type, usual).getValues();
		assertTrue(Arrays.binarySearch(groups, 151) < 0 && Arrays.binarySearch(groups, 253) < 0);

		NumberAnswer answer = NumberAnswer.of(summary, type, usual, NumericFinding.range(151, 252));
		double[] at = answer.getValues();
		double[] heights = answer.getHeights();
		double sum = 0;
		for (int i = 0; i < heights.length; i++) {
			assertEquals("from " + at[i], at[i] >= 151 && at[i + 1] <= 253 ? 1 : 0, heights[i], 1e-4);
			sum += heights[i] * answer.getTop() * (at[i + 1] - at[i]);
		}
		assertEquals(1, sum, 1e-4);
		assertEquals("only two more", groups.length + 2, at.length);
		assertArrayEquals("an open end is no end", groups, NumberAnswer.of(summary, type, usual,
				NumericFinding.range(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)).getValues(), 0);
	}

	/** Else the card would show an empty scale. */
	@Test
	public void thePictureGrowsIfTheAnswerIsOutside() {
		NumericType type = NumericType.REAL;
		double[] usual = NumberAnswer.shownBy(summary(type, "normal(80, 5)"), type);
		NumberAnswer moved = NumberAnswer.of(summary(type, "normal(130, 2)"), type, usual);
		assertEquals(usual[0], moved.getLow(), 0);
		assertTrue(moved.getHigh() > 135);
		NumberAnswer inside = NumberAnswer.of(summary(type, "normal(82, 2)"), type, usual);
		assertArrayEquals(usual, new double[] { inside.getLow(), inside.getHigh() }, 0);
	}

	@Test
	public void stepsWithoutAnEnd() {
		double open = Double.POSITIVE_INFINITY;
		NumberAnswer answer = NumberAnswer.ofSteps(new double[] { -open, 10, 14, open }, new double[] { 0.2, 0.3, 0.5 }, NumericType.REAL, true);
		assertArrayEquals("as wide as the step beside them", new double[] { 6, 10, 14, 18 }, answer.getValues(), 0);
		assertArrayEquals(new double[] { 14, open }, answer.getLikelyStep(), 0);
		assertEquals(0.5, answer.getLikelyChance(), 0);
		assertTrue(Double.isNaN(answer.getAverage()));
		assertNull(answer.getNineOfTen());
		assertArrayEquals(new double[] { 0, 1 }, NumberAnswer.ofSteps(new double[] { -open, 1 }, new double[] { 1 }, NumericType.REAL, true)
				.getValues(), 0);
		for (double end : NumberAnswer.ofSteps(new double[] { -open, open }, new double[] { 1 }, NumericType.REAL, true).getValues()) {
			assertFalse(Double.isInfinite(end));
		}
	}

	@Test
	public void theAverageAlone() {
		NumberAnswer answer = NumberAnswer.averageOf(summary(NumericType.REAL, "normal(72.44, 9)"), NumericType.REAL);
		assertFalse(answer.isComplete());
		assertEquals("72,4", answer.writeAverage(new Locale("pt", "BR")));
	}
}
