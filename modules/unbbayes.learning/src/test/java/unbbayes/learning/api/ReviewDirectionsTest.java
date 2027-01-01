package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Random;

import org.junit.Test;

import unbbayes.actions.DataTable;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningResult.NoShares;
import unbbayes.learning.bootstrap.ArcStrengthsKnowledgeTest;
import unbbayes.learning.constraint.Pdag;

/** Directions that fit together, and arcs that compete (#3132). */
public class ReviewDirectionsTest {

	private static final String[] NAMES = { "a", "b", "c", "d" };

	private static LearningRun run(String[]... rows) {
		return new LearningRun(LearningRequest.of(LearningData.of(new DataTable("t", Arrays.asList(NAMES),
				Arrays.asList(rows)), false)).build());
	}

	/** A review of these arcs; {@code "a-b"} is shown as a -> b and is open. */
	private static ReviewModel review(String... arcs) {
		List<LearnedArc> learned = new ArrayList<LearnedArc>();
		for (String arc : arcs) {
			learned.add(new LearnedArc(arc.substring(0, 1), arc.substring(2), arc.charAt(1) == '-', false,
					OptionalDouble.empty()));
		}
		return new ReviewModel(new LearningResult(run(new String[] { "x", "x", "x", "x" }, new String[] { "y", "y", "y", "y" }),
				learned, NoShares.NOT_ASKED_FOR, 0, null));
	}

	private static String text(List<LearnedArc> arcs) {
		List<String> text = new ArrayList<String>();
		for (LearnedArc arc : arcs) {
			text.add(arc.getFrom() + (arc.isOpen() ? "-" : ">") + arc.getTo());
		}
		Collections.sort(text);
		return String.join(" ", text);
	}

	/** As on the design page: two arcs are turned to Fumante, and the offer points both away from it. */
	@Test
	public void twoChoicesThatMeetInANewWay() {
		ReviewModel review = review("a-b", "a-c");
		assertTrue(review.checkDirections().isFitting());
		assertFalse(review.direct("b", "a").isPresent());
		assertTrue(review.checkDirections().isFitting());
		assertFalse(review.direct("c", "a").isPresent());

		DirectionCheck check = review.checkDirections();
		assertFalse(check.isFitting());
		assertEquals(Arrays.asList("a", "b", "c"), check.getInTheWay());
		assertEquals("a>b a>c", text(check.getDirections()).replace('-', '>'));
		assertEquals("a check changes nothing", "b>a c>a", text(review.getArcs()));

		assertTrue(review.useDirectionsThatFit());
		assertEquals("a>b a>c", text(review.getArcs()));
		assertTrue(review.checkDirections().isFitting());
		review.undo();
		assertEquals("b>a c>a", text(review.getArcs()));
	}

	/** What followed a choice goes with it: a changed choice leaves the arcs as if it had been the first. */
	@Test
	public void aChangedChoiceIsAsAFirstOne() {
		ReviewModel fresh = review("a-b", "b-c");
		fresh.direct("b", "a");
		ReviewModel review = review("a-b", "b-c");
		review.direct("a", "b"); // so b -> c
		assertFalse(review.direct("b", "a").isPresent());
		assertEquals(text(fresh.getArcs()), text(review.getArcs()));

		fresh = review("a-b", "b-c");
		fresh.direct("b", "c");
		review = review("a-b", "b-c");
		review.direct("b", "c");
		review.direct("c", "b"); // so b -> a
		review.direct("b", "c");
		assertEquals(text(fresh.getArcs()), text(review.getArcs()));
		review.undo();
		assertEquals("b>a c>b", text(review.getArcs()));
	}

	/** An arc that followed can be turned too, and what followed from it goes with it. */
	@Test
	public void aTurnedFollowerIsAsChosenFirst() {
		ReviewModel fresh = review("a-b", "b-c", "c-d");
		fresh.direct("c", "b");
		fresh.direct("a", "b");
		ReviewModel review = review("a-b", "b-c", "c-d");
		review.direct("a", "b"); // so b -> c -> d
		review.direct("c", "b");
		assertEquals(text(fresh.getArcs()), text(review.getArcs()));
	}

	/** To press the direction that an arc got from another choice is a choice too, and no later one turns it. */
	@Test
	public void aPressedFollowerIsAChoice() {
		ReviewModel review = review("a-b", "b-c");
		review.direct("a", "b"); // so b -> c
		review.direct("b", "c");
		assertTrue(review.isChosen(review.getArcs().get(1)));
		review.undo();
		assertFalse(review.isChosen(review.getArcs().get(1)));
		assertEquals("a>b b>c", text(review.getArcs()));
		review.redo();
		review.direct("b", "a");
		assertEquals("b>a b>c", text(review.getArcs()));
		assertTrue(review.isChosen(LearnedArc.find(review.getArcs(), "b", "c")));
	}

	/** The choices fit, but an arc that followed from an older choice doesn't fit them any more. */
	@Test
	public void choicesThatFitAreKept() {
		ReviewModel review = review("a-b", "b-c", "c-d");
		review.direct("a", "b"); // so b -> c and c -> d
		review.direct("d", "c");
		assertEquals(Arrays.asList("a", "b", "c", "d"), review.checkDirections().getInTheWay());
		review.remove("a", "b"); // now b -> c <- d is left
		DirectionCheck check = review.checkDirections();
		assertFalse(check.isFitting());
		assertEquals(Collections.<String>emptyList(), check.getInTheWay());
		assertTrue(review.useDirectionsThatFit());
		assertEquals("c>b d>c", text(review.getArcs()));
	}

	/** Every other set of directions closes a circle with the arc that was drawn, so the search must go back. */
	@Test
	public void aDrawnArcClosesNoCircle() {
		ReviewModel review = review("a-b", "a-c");
		review.direct("b", "a");
		review.direct("c", "a");
		assertFalse(review.add("b", "d").isPresent());
		assertFalse(review.add("d", "a").isPresent());
		DirectionCheck check = review.checkDirections(); // a -> b would close a -> b -> d -> a
		assertEquals("a>c b>a b>d d>a", text(check.getDirections()).replace('-', '>'));
	}

	/** Compares with every set of directions, on random networks with random choices. */
	@Test
	public void agreesWithTryingEverySet() {
		Random random = new Random(3132);
		int clashes = 0;
		for (int round = 0; round < 1500; round++) {
			Pdag dag = new Pdag(Arrays.asList(NAMES));
			for (int from = 0; from < 4; from++) {
				for (int to = from + 1; to < 4; to++) {
					if (random.nextInt(3) > 0) {
						dag.addDirected(from, to);
					}
				}
			}
			Pdag same = dag.toCpdag();
			List<String> arcs = new ArrayList<String>();
			for (String to : NAMES) {
				for (String from : dag.getParents(to)) {
					arcs.add(from + (same.isUndirected(from, to) ? "-" : ">") + to);
				}
			}
			if (arcs.isEmpty()) {
				continue;
			}
			ReviewModel review = review(arcs.toArray(new String[0]));
			List<String> choices = new ArrayList<String>();
			for (int change = 0; change < 3; change++) {
				LearnedArc arc = review.getArcs().get(random.nextInt(arcs.size()));
				boolean turn = random.nextBoolean();
				String from = turn ? arc.getTo() : arc.getFrom(), to = turn ? arc.getFrom() : arc.getTo();
				boolean counts = turn || arc.isOpen();
				if (!review.direct(from, to).isPresent() && counts) {
					choices.remove(to + ">" + from);
					choices.remove(from + ">" + to);
					choices.add(from + ">" + to);
				}
			}
			String where = arcs + " with " + choices;
			DirectionCheck check = review.checkDirections();
			assertEquals(where, fits(same, review.getArcs()), check.isFitting());
			assertTrue(where, fits(same, check.getDirections()));
			boolean choicesFit = false;
			for (int set = 0; set < 1 << arcs.size(); set++) {
				List<LearnedArc> all = new ArrayList<LearnedArc>();
				for (int at = 0; at < arcs.size(); at++) {
					String one = arcs.get(at).substring(0, 1), other = arcs.get(at).substring(2);
					boolean turn = (set >> at & 1) == 1;
					all.add(new LearnedArc(turn ? other : one, turn ? one : other, false, false, OptionalDouble.empty()));
				}
				choicesFit |= fits(same, all) && Arrays.asList(text(all).split(" ")).containsAll(choices);
			}
			assertEquals(where, choicesFit, check.getInTheWay().isEmpty());
			if (choicesFit) {
				assertTrue(where, Arrays.asList(text(check.getDirections()).replace('-', '>').split(" ")).containsAll(choices));
			} else {
				clashes++;
			}
			assertTrue(where, review.useDirectionsThatFit());
			assertTrue(where, fits(same, review.getArcs()));
			assertTrue(where, review.checkDirections().isFitting());
		}
		assertTrue("only " + clashes + " clashes", clashes > 200);
	}

	/** Whether these arcs make a network of the same class: no circle, and the same variables that meet. */
	private static boolean fits(Pdag same, List<LearnedArc> arcs) {
		Pdag graph = new Pdag(Arrays.asList(NAMES));
		for (LearnedArc arc : arcs) {
			graph.addDirected(arc.getFrom(), arc.getTo());
		}
		return !graph.hasDirectedCycle() && graph.toCpdag().getEdges().equals(same.getEdges());
	}

	@Test
	public void anotherVariableCompetes() {
		LearningRun run = run(new String[] { "x", "x", "x", "x" }, new String[] { "y", "y", "y", "y" },
				new String[] { "x", "y", "x", "x" }, new String[] { "y", null, "x", "x" });
		double[][] weight = new double[4][4];
		weight[0][3] = 80; // a -> d
		weight[1][3] = 20;
		weight[3][1] = 10; // b and d, in either direction
		weight[2][3] = 24;
		ReviewModel review = new ReviewModel(new LearningResult(run,
				Arrays.asList(new LearnedArc("a", "d", false, false, OptionalDouble.empty())),
				ArcStrengthsKnowledgeTest.strengths(NAMES, weight, 100)));
		List<CompetingArc> competing = review.getCompeting(review.getArcs().get(0));
		assertEquals("[b -> d (0.3), different in 1 of 3]", competing.toString());
		assertFalse(competing.get(0).isNearlyTheSame());
		assertFalse(review.add("b", "d").isPresent());
		assertTrue("it is in the network now", review.getCompeting(review.getArcs().get(0)).isEmpty());
	}

	@Test
	public void nearlyTheSameIsFrom95Percent() {
		assertTrue(new CompetingArc("a", "b", 0.5, 5, 100).isNearlyTheSame());
		assertFalse(new CompetingArc("a", "b", 0.5, 6, 100).isNearlyTheSame());
		assertFalse(new CompetingArc("a", "b", 0.5, 0, 0).isNearlyTheSame());
	}

	@Test
	public void statesArePairedAsWellAsPossible() {
		Random random = new Random(1);
		for (int round = 0; round < 300; round++) {
			int n = 1 + random.nextInt(4);
			long[][] table = new long[n][n];
			for (long[] row : table) {
				for (int column = 0; column < n; column++) {
					row[column] = random.nextInt(9);
				}
			}
			assertEquals(best(table, 0, new boolean[n]), CompetingArc.mostInPairs(table));
		}
	}

	private static long best(long[][] table, int row, boolean[] used) {
		long best = 0;
		for (int column = 0; row < table.length && column < used.length; column++) {
			if (!used[column]) {
				used[column] = true;
				best = Math.max(best, table[row][column] + best(table, row + 1, used));
				used[column] = false;
			}
		}
		return best;
	}

	/** The design page's example: TbOrca and Cance differ in only 6 of the 1,000 rows. */
	@Test
	public void theColumnsOfTheDesignPage() throws Exception {
		LearningRequest request = LearningRequest.of(LearningData.read(new File("examples/Chest_Clinic.txt"))).resamples(60)
				.seed(1).build();
		ReviewModel review = new ReviewModel(new LearningRun(request).learn());
		List<String> found = new ArrayList<String>();
		for (LearnedArc arc : review.getArcs()) {
			for (CompetingArc other : review.getCompeting(arc)) {
				if (other.isNearlyTheSame()) {
					found.add(arc.getFrom() + ">" + arc.getTo() + " " + other);
				}
			}
		}
		assertEquals(1, found.size());
		assertTrue(found.toString(), found.get(0).startsWith("Cance>Dispneia TbOrca -> Dispneia"));
		assertTrue(found.toString(), found.get(0).endsWith("different in 6 of 1000")); // False is Absent, True is Present
	}
}
