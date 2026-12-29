package unbbayes.controller;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericType;

/** Where <i>Add steps there</i> cuts (#4031). */
public class AddedStepsTest {

	private static List<Double> cut(NumericType type, double low, double high, Double... ends) {
		return AddedSteps.newEnds(BinEdges.of(type, Collections.<Double>emptyList(), Arrays.asList(ends), Collections.<Double>emptyList()),
				new double[] { low, high });
	}

	@Test
	public void eightEqualPartsOfTheStepAndTheTwoBesideIt() {
		List<Double> ends = cut(NumericType.real(0, 100), 40, 48, 32.0, 40.0, 48.0, 56.0, 64.0);
		assertEquals(Arrays.asList(33.0, 34.0, 35.0, 36.0, 37.0, 38.0, 39.0, 41.0, 42.0, 43.0, 44.0, 45.0, 46.0, 47.0, 49.0, 50.0, 51.0, 52.0,
				53.0, 54.0, 55.0), ends);
	}

	/** The first as far away as the step beside it is wide, each next one twice as far from the one before. */
	@Test
	public void aStepWithoutAnEnd() {
		List<Double> above = cut(NumericType.REAL, 108, Double.POSITIVE_INFINITY, 0.0, 100.0, 108.0);
		assertEquals(Arrays.asList(116.0, 132.0, 164.0, 228.0, 356.0, 612.0, 1124.0), above.subList(7, 14));
		assertEquals(14, above.size());
		List<Double> below = cut(NumericType.REAL, Double.NEGATIVE_INFINITY, 10, 10.0, 18.0, 100.0);
		assertEquals(Arrays.asList(-1006.0, -494.0, -238.0, -110.0, -46.0, -14.0, 2.0), below.subList(0, 7));
	}

	@Test
	public void wholeNumbersAreNotCutFurtherThanOne() {
		assertEquals(Arrays.asList(1.0, 2.0, 3.0, 5.0), cut(NumericType.whole(0, 20), 4, 6, 4.0, 6.0, 7.0));
	}

	@Test
	public void nothingToCut() {
		assertEquals("nothing says how far away an end should be", Collections.emptyList(),
				cut(NumericType.REAL, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY));
		assertEquals(Collections.emptyList(), cut(NumericType.whole(0, 2), 1, 2, 1.0, 2.0));
	}
}
