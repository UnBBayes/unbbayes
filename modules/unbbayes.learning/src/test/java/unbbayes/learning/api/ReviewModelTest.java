package unbbayes.learning.api;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.DataTable;
import unbbayes.learning.LearnedFromFileNote;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.learning.api.LearningProblem.Kind;
import unbbayes.learning.api.LearningResult.NoShares;
import unbbayes.learning.bootstrap.ArcStrengthsKnowledgeTest;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** What a person can change in the learned arcs, and the network that comes out (#3130). */
public class ReviewModelTest {

	private static final File CHEST = new File("examples/Chest_Clinic.txt");

	/** A review of these arcs; {@code "a-b"} is shown as a -> b and is open. */
	private static ReviewModel review(StructureConstraints facts, String... arcs) {
		LearningData data = LearningData.of(new DataTable("t", Arrays.asList("a", "b", "c", "d"),
				Arrays.asList(new String[] { "x", "x", "x", "x" }, new String[] { "y", "y", "y", "y" })), false);
		List<LearnedArc> learned = new ArrayList<LearnedArc>();
		for (String arc : arcs) {
			String from = arc.substring(0, 1), to = arc.substring(arc.length() - 1);
			learned.add(new LearnedArc(from, to, !arc.contains(">"), facts.isRequired(from, to),
					OptionalDouble.empty()));
		}
		return new ReviewModel(result(LearningRequest.of(data).knowledge(facts).build(), learned));
	}

	private static LearningResult result(LearningRequest request, List<LearnedArc> arcs) {
		return new LearningResult(new LearningRun(request), arcs, NoShares.NOT_ASKED_FOR, 0, null);
	}

	private static ReviewModel review(String... arcs) {
		return review(new StructureConstraints(), arcs);
	}

	private static void assertArcs(ReviewModel review, String... expected) {
		List<String> arcs = new ArrayList<String>();
		for (LearnedArc arc : review.getArcs()) {
			arcs.add(arc.getFrom() + (arc.isOpen() ? "-" : ">") + arc.getTo());
		}
		assertEquals(Arrays.asList(expected), arcs);
	}

	private static void assertRefused(Kind kind, String variables, Optional<LearningProblem> problem) {
		assertTrue("the change was made", problem.isPresent());
		assertEquals(kind, problem.get().getKind());
		assertEquals(variables, String.join("", problem.get().getVariables()));
	}

	@Test
	public void confirmingADirectionClosesIt() {
		ReviewModel review = review("a-b", "b-c");
		assertFalse(review.direct("a", "b").isPresent());
		assertArcs(review, "a>b", "b>c"); // c -> b would now meet a -> b
	}

	@Test
	public void turningAnArcTurnsTheOpenOnesThatDependOnIt() {
		ReviewModel review = review("a-b", "b-c", "c-d");
		assertFalse(review.direct("c", "b").isPresent());
		assertArcs(review, "b>a", "c>b", "c-d");
		review.undo();
		assertArcs(review, "a-b", "b-c", "c-d");
		review.redo();
		assertArcs(review, "b>a", "c>b", "c-d");
	}

	@Test
	public void removingAnArcChangesNoOther() {
		ReviewModel review = review("a-b", "b-c", "a-c");
		assertFalse(review.remove("c", "b").isPresent());
		assertArcs(review, "a-b", "a-c");
		// b and c are joined in the data, so b -> a says nothing about a - c
		assertFalse(review.direct("b", "a").isPresent());
		assertArcs(review, "b>a", "a-c");
		assertFalse(review.add("b", "c").isPresent());
		assertArcs(review, "b>a", "a-c", "b>c");
	}

	@Test
	public void anArcCanBeAdded() {
		ReviewModel review = review("a>b");
		assertFalse(review.add("a", "d").isPresent());
		assertFalse("an arc that is there is directed", review.add("b", "a").isPresent());
		assertArcs(review, "b>a", "a>d");
	}

	@Test
	public void aCircleIsRefusedWithItsVariables() {
		ReviewModel review = review("a>b", "b>c");
		assertRefused(Kind.CHANGE_CLOSES_CIRCLE, "cab", review.add("c", "a"));
		assertArcs(review, "a>b", "b>c");
		assertFalse(review.canUndo());
	}

	@Test
	public void aFactHasToGoFirst() {
		ReviewModel review = review(new StructureConstraints().require("a", "b").forbid("d", "c"), "a>b");
		assertTrue(review.getArcs().get(0).isRequired());
		assertRefused(Kind.CHANGE_AGAINST_KNOWLEDGE, "ab", review.remove("a", "b"));
		assertRefused(Kind.CHANGE_AGAINST_KNOWLEDGE, "ba", review.direct("b", "a"));
		assertRefused(Kind.CHANGE_AGAINST_KNOWLEDGE, "dc", review.add("d", "c"));
		assertFalse(review.add("c", "d").isPresent());
		assertArcs(review, "a>b", "c>d");
	}

	@Test
	public void aStepIsOnlyAChange() {
		ReviewModel review = review("a>b");
		review.direct("a", "b");
		assertFalse("it pointed that way", review.canUndo());
		review.undo();
		review.remove("a", "b");
		review.undo();
		assertTrue(review.canRedo());
		review.add("c", "d");
		assertFalse("a new change ends redo", review.canRedo());
		assertArcs(review, "a>b", "c>d");
	}

	@Test
	public void aMistakeOfTheProgramIsAnException() {
		ReviewModel review = review("a>b");
		for (Runnable wrong : Arrays.<Runnable>asList(() -> review.direct("a", "c"), () -> review.remove("a", "c"),
				() -> review.add("a", "nobody"), () -> review.add("a", "a"))) {
			try {
				wrong.run();
			} catch (IllegalArgumentException expected) {
				continue;
			}
			fail("no exception");
		}
	}

	@Test
	public void theNetworkOfAnUnchangedReviewIsTodays() throws Exception {
		TextModeConstructionController data = new TextModeConstructionController(CHEST, null);
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, data.getVariablesList());
		kit.setData(data.getVariablesList(), data.getMatrix(), data.getRepeatingRows(), data.getCaseNumber(),
				data.isCompacted());
		kit.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "GES", "BIC", "" });
		kit.setClassVariableIndex(-1);
		kit.buildNet(true);
		kit.runParameterLearning(data.getVariablesList(), data.getMatrix(), data.getRepeatingRows(), data.getCaseNumber());
		ProbabilisticNetwork today = kit.getLearnedNet();

		LearningResult result = new LearningRun(LearningRequest.of(LearningData.read(CHEST)).resamples(0).build()).learn();
		for (ProbabilisticNetwork network : Arrays.asList(result.createNetwork(), new ReviewModel(result).createNetwork())) {
			assertEquals(today.getNodeCount(), network.getNodeCount());
			assertEquals(today.getEdges().size(), network.getEdges().size());
			for (Node node : network.getNodes()) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				PotentialTable expected = ((ProbabilisticNode) today.getNode(node.getName())).getProbabilityFunction();
				assertEquals(expected.variableCount(), table.variableCount());
				for (int v = 0; v < table.variableCount(); v++) {
					assertEquals(expected.getVariableAt(v).getName(), table.getVariableAt(v).getName());
				}
				float[] cells = new float[table.tableSize()], todays = new float[cells.length];
				for (int i = 0; i < cells.length; i++) {
					cells[i] = table.getValue(i);
					todays[i] = expected.getValue(i);
				}
				assertArrayEquals(node.getName(), todays, cells, 1e-6f);
			}
			network.compile();
		}
	}

	@Test
	public void theNetworkHasTheChanges() throws Exception {
		LearningRequest request = LearningRequest.of(LearningData.read(CHEST)).method(LearningMethod.K2)
				.variables(Arrays.asList("Fumante", "Bronquite", "XRay")).resamples(0).build();
		ReviewModel review = new ReviewModel(new LearningRun(request).learn());
		review.direct("Bronquite", "Fumante");
		review.add("Bronquite", "XRay");
		ProbabilisticNetwork network = review.createNetwork();
		assertTrue(network.getNode("Fumante").getParents().contains(network.getNode("Bronquite")));
		assertTrue(network.getNode("XRay").getParents().contains(network.getNode("Bronquite")));
		network.compile();
	}

	@Test
	public void theTablesUseTheRowsWithGapsAndTheCounts() {
		DataTable table = new DataTable("t", Arrays.asList("a", "b"), Arrays.asList(new String[] { "x", "x" },
				new String[] { "x", null }, new String[] { "x", null }, new String[] { "y", "y" }));
		LearningRequest request = LearningRequest.of(LearningData.of(table, false)).build();
		ProbabilisticNetwork network = result(request, new ArrayList<LearnedArc>()).createNetwork();
		assertEquals(4 / 6f, ((ProbabilisticNode) network.getNode("a")).getProbabilityFunction().getValue(0), 1e-6);
	}

	@Test
	public void theNoteSaysThatItCameFromAFile() throws Exception {
		LearningData data = LearningData.from(new File("examples/contact-lenses3.txt")).countColumn("tot").read();
		LearningRequest request = LearningRequest.of(data).variables(Arrays.asList("age", "contact")).build();
		ProbabilisticNetwork network = result(request, new ArrayList<LearnedArc>()).createNetwork();
		JSONObject note = new JSONObject((String) network.getProperty(LearnedFromFileNote.PROPERTY));
		assertEquals("[\"age\",\"contact\"]", note.getJSONArray("columns").toString());
		// the counts 1 to 24 are 300 cases, and the 8 young ones are the first
		assertEquals(37 / 303f, ((ProbabilisticNode) network.getNode("age")).getProbabilityFunction().getValue(0), 1e-6);

		assertNull(review("a>b").createNetwork().getProperty(LearnedFromFileNote.PROPERTY));
	}

	/** A review with shares; {@code "a>b 0.9"}. Those that start with {@code !} are pairs without an arc. */
	private static LearningResult withShares(LearningRun run, String... arcs) {
		List<LearnedArc> learned = new ArrayList<LearnedArc>();
		double[][] weight = new double[4][4];
		for (String arc : arcs) {
			String two = arc.substring(0, arc.indexOf(' ')).replace("!", "");
			String from = two.substring(0, 1), to = two.substring(2);
			weight["abcd".indexOf(from)]["abcd".indexOf(to)] = 100 * Double.parseDouble(arc.substring(arc.indexOf(' ')));
			if (!arc.startsWith("!")) {
				learned.add(new LearnedArc(from, to, !two.contains(">"),
						run.getRequest().getKnowledge().isRequired(from, to), OptionalDouble.empty()));
			}
		}
		return new LearningResult(run, learned,
				ArcStrengthsKnowledgeTest.strengths(new String[] { "a", "b", "c", "d" }, weight, 100));
	}

	private static LearningRun run(StructureConstraints facts) {
		LearningData data = LearningData.of(new DataTable("t", Arrays.asList("a", "b", "c", "d"),
				Arrays.asList(new String[] { "x", "x", "x", "x" }, new String[] { "y", "y", "y", "y" })), false);
		return new LearningRun(LearningRequest.of(data).knowledge(facts).build());
	}

	private static void assertLeftOut(ReviewModel review, String... expected) {
		List<String> pairs = new ArrayList<String>();
		for (LeftOutPair pair : review.getLeftOut()) {
			pairs.add(pair.getFrom() + pair.getTo() + " " + pair.getStrength());
		}
		assertEquals(Arrays.asList(expected), pairs);
	}

	@Test
	public void weakArcsAreLeftOutAndComeBack() {
		ReviewModel review = new ReviewModel(withShares(run(new StructureConstraints()), "a>b 0.9", "a>c 0.4", "b>c 0.5",
				"a>d 0.7", "!d>c 0.2"));
		assertLeftOut(review, "dc 0.2");
		review.leaveOutBelow(0.5);
		assertArcs(review, "a>b", "b>c", "a>d"); // 0.5 isn't below 0.5
		assertLeftOut(review, "ac 0.4", "dc 0.2");
		review.leaveOutBelow(0.8);
		assertArcs(review, "a>b");
		review.leaveOutBelow(0.5);
		assertArcs(review, "a>b", "b>c", "a>d");
		review.leaveOutBelow(0);
		assertArcs(review, "a>b", "a>c", "b>c", "a>d"); // in the order of the table
		review.undo();
		review.undo();
		assertArcs(review, "a>b");
		assertFalse(review.remove("a", "b").isPresent());
		review.leaveOutBelow(0);
		assertArcs(review, "a>c", "b>c", "a>d");
		assertLeftOut(review, "ab 0.9", "dc 0.2");
	}

	@Test
	public void theLevelNeverTakesAnArcOfThePerson() {
		ReviewModel review = new ReviewModel(withShares(run(new StructureConstraints().require("a", "b")), "a>b 0.1",
				"a-c 0.1", "b>d 0.1", "!d>c 0.2"));
		review.direct("a", "c");
		review.add("d", "c");
		review.leaveOutBelow(1);
		assertArcs(review, "a>b", "a>c", "d>c");
		assertFalse("brought back", review.add("b", "d").isPresent());
		review.leaveOutBelow(0.5);
		assertArcs(review, "a>b", "a>c", "d>c", "b>d");
		assertEquals(0.2, LearnedArc.find(review.getArcs(), "c", "d").getStrength().getAsDouble(), 0);
	}

	@Test
	public void anArcThatWouldCloseACircleStaysOut() {
		ReviewModel review = new ReviewModel(withShares(run(new StructureConstraints()), "a>b 0.9", "b>c 0.3"));
		review.leaveOutBelow(0.5);
		assertFalse(review.add("c", "a").isPresent());
		review.leaveOutBelow(0);
		assertArcs(review, "c>a", "a>b");
		assertLeftOut(review, "bc 0.3");
		assertFalse(review.remove("c", "a").isPresent());
		review.leaveOutBelow(0.1);
		assertArcs(review, "a>b", "b>c");
	}

	/** b - c is out when a -> b comes to point the other way, and has to fit when it comes back. */
	@Test
	public void anArcThatIsOutTurnsWithTheOthers() {
		ReviewModel review = new ReviewModel(withShares(run(new StructureConstraints()), "a-b 0.9", "b-c 0.3"));
		review.leaveOutBelow(0.5);
		review.direct("a", "b");
		review.undo();
		review.leaveOutBelow(0);
		assertArcs(review, "a-b", "b-c");
		review = new ReviewModel(withShares(run(new StructureConstraints()), "b-a 0.3", "b-c 0.9"));
		review.leaveOutBelow(0.5);
		assertFalse(review.direct("c", "b").isPresent());
		assertArcs(review, "c>b");
		review.leaveOutBelow(0);
		assertArcs(review, "b>a", "c>b");
	}

	@Test
	public void sharesComeLaterAndTheChangesStay() {
		LearningRun run = run(new StructureConstraints());
		String[] learned = { "a>b 0.9", "a>c 0.2", "b>d 0.3", "!d>c 0.2" };
		LearningResult done = withShares(run, learned);
		List<LearnedArc> without = new ArrayList<LearnedArc>();
		for (LearnedArc arc : done.getArcs()) {
			without.add(arc.withStrength(OptionalDouble.empty()));
		}
		ReviewModel review = new ReviewModel(new LearningResult(run, without, NoShares.NOT_READY, 0, null));
		review.leaveOutBelow(0.5);
		assertArcs(review, "a>b", "a>c", "b>d");
		review.direct("d", "b");
		review.remove("a", "b");
		review.undo();
		assertTrue(review.getLeftOut().isEmpty());
		review.useShares(done);
		assertArcs(review, "a>b", "d>b"); // a -> c waited for its share, and the person turned d -> b
		assertLeftOut(review, "ac 0.2", "dc 0.2");
		assertEquals(0.3, review.getArcs().get(1).getStrength().getAsDouble(), 0);
		review.redo();
		assertArcs(review, "d>b");
		review.undo();
		review.undo();
		assertArcs(review, "a>b");
		review.undo();
		assertArcs(review, "a>b", "a>c", "b>d");
		assertEquals(0.2, review.getArcs().get(1).getStrength().getAsDouble(), 0);
		assertFalse("the shares aren't a step", review.canUndo());
		try {
			review.useShares(withShares(run(new StructureConstraints()), learned));
			fail("shares of another run");
		} catch (IllegalArgumentException expected) {
			// they could be about other arcs
		}
	}

	/** b -> c stays out because of c -> a, so the shares must not bring it back. */
	@Test(timeout = 60000)
	public void theSameSharesAgainChangeNothing() throws Exception {
		LearningResult result = withShares(run(new StructureConstraints()), "a>b 0.9", "b>c 0.3");
		ReviewModel review = new ReviewModel(result);
		review.leaveOutBelow(0.5);
		review.add("c", "a");
		review.leaveOutBelow(0);
		review.useShares(result);
		assertArcs(review, "c>a", "a>b");
		review.createNetwork().compile();
		review.undo();
		review.redo();
		assertArcs(review, "c>a", "a>b");
	}

	@Test
	public void anArcOfThePersonHasTheShareZeroIfNoResampleHasIt() {
		ReviewModel review = new ReviewModel(withShares(run(new StructureConstraints())));
		assertFalse(review.add("a", "b").isPresent());
		assertEquals(0, review.getArcs().get(0).getStrength().getAsDouble(), 0);
	}

	@Test
	public void aShareIsFromZeroToOne() {
		ReviewModel review = review("a>b");
		for (double wrong : new double[] { -0.1, 1.1, Double.NaN }) {
			try {
				review.leaveOutBelow(wrong);
				fail("took " + wrong);
			} catch (IllegalArgumentException expected) {
				// not a share
			}
		}
		review.leaveOutBelow(0.5);
		assertArcs(review, "a>b"); // it has no share
	}
}
