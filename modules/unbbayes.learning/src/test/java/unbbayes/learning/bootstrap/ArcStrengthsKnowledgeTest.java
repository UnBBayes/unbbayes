package unbbayes.learning.bootstrap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.StructureMetrics;

/** The averaged network obeys the facts, also where the averaged arcs would close a circle (#3131). */
public class ArcStrengthsKnowledgeTest {

	private static final String[] NAMES = { "a", "b", "c", "d", "e" };

	private static ArcStrengths strengths(double[][] weight) {
		return strengths(Arrays.copyOf(NAMES, weight.length), weight, 10);
	}

	/** Strengths from the number of resamples with each arc, also for the tests of other packages. */
	public static ArcStrengths strengths(String[] names, double[][] weight, int resamples) {
		return new ArcStrengths(names, weight, resamples, 0, null);
	}

	/** The three facts allow only a -> b, b -> c and c -> a, so one of the three can't be there. */
	@Test
	public void theWeakestArcOfACircleOfFactsIsLeftOut() {
		StructureConstraints facts = new StructureConstraints().forbid("b", "a").forbid("c", "b").forbid("a", "c");
		ArcStrengths strengths = strengths(new double[][] { { 0, 9, 0 }, { 0, 0, 7 }, { 8, 0, 0 } });
		assertEquals(Arrays.asList("a->b", "c->a"), strengths.averagedNetwork(0.5, facts).arcNames());
		facts.require("b", "c");
		assertEquals("a required arc comes before a stronger one", Arrays.asList("a->b", "b->c"),
				strengths.averagedNetwork(0.5, facts).arcNames());
	}

	/** Random numbers and random facts that a network can obey. */
	@Test
	public void noFactIsEverBroken() {
		Random random = new Random(1);
		int leftOut = 0;
		for (int run = 0; run < 3000; run++) {
			int n = NAMES.length;
			StructureConstraints facts = new StructureConstraints();
			for (int i = 0; i < 5; i++) {
				int from = random.nextInt(n), to = random.nextInt(n);
				if (from < to && random.nextInt(3) == 0 && facts.isAllowed(NAMES[from], NAMES[to])) {
					facts.require(NAMES[from], NAMES[to]); // only forward, so they make no circle
				} else if (from != to && !facts.isRequired(NAMES[from], NAMES[to])) {
					facts.forbid(NAMES[from], NAMES[to]);
				}
			}
			double[][] weight = new double[n][n];
			for (int from = 0; from < n; from++) {
				for (int to = from + 1; to < n; to++) {
					boolean forward = facts.isAllowed(NAMES[from], NAMES[to]), back = facts.isAllowed(NAMES[to], NAMES[from]);
					double both = random.nextInt(11);
					double part = facts.isRequired(NAMES[from], NAMES[to]) ? both = 10
							: !back ? both : !forward ? 0 : random.nextInt((int) both + 1);
					weight[from][to] = forward || back ? part : 0;
					weight[to][from] = forward || back ? both - part : 0;
				}
			}
			ArcStrengths strengths = strengths(weight);
			Dag averaged = strengths.averagedNetwork(0.5, facts);
			Dag network = StructureMetrics.extend(averaged).dag; // as the averaged methods do
			assertTrue(network.isAcyclic());
			for (int from = 0; from < n; from++) {
				for (int to = 0; to < n; to++) {
					if (from == to) {
						continue;
					}
					String arc = NAMES[from] + " -> " + NAMES[to] + " in run " + run;
					assertFalse(arc, network.hasArc(from, to) && !facts.isAllowed(NAMES[from], NAMES[to]));
					assertTrue(arc, network.hasArc(from, to) || !facts.isRequired(NAMES[from], NAMES[to]));
					assertFalse(arc, averaged.adjacent(from, to) && strengths.getStrength(from, to) <= 0.5);
					if (strengths.getStrength(from, to) > 0.5 && !averaged.adjacent(from, to)) {
						leftOut++;
						assertFalse("left out, but both directions were allowed: " + arc,
								facts.isAllowed(NAMES[from], NAMES[to]) && facts.isAllowed(NAMES[to], NAMES[from]));
					}
				}
			}
			assertEquals("without facts, nothing changes", strengths.averagedNetwork(0.5).arcNames(),
					strengths.averagedNetwork(0.5, new StructureConstraints()).arcNames());
		}
		assertTrue("the test needs some circles", leftOut > 0);
	}
}
