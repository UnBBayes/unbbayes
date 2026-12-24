package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.function.UnaryOperator;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.actions.DataTable;
import unbbayes.learning.AlgorithmController;
import unbbayes.learning.BootstrapStructureRunner;
import unbbayes.learning.ClassOrientation;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.constraint.KnownDirections;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Node;

/** A run gives the arcs that today's classes give (#3130), and refuses what it can't learn. */
public class LearningRunTest {

	private static final File CHEST = new File("examples/Chest_Clinic.txt");
	private static final File GAPS = new File("examples/contact-lenses_missing.txt");
	private static LearningData chest;

	@BeforeClass
	public static void read() throws Exception {
		chest = LearningData.read(CHEST);
	}

	private static List<String> learn(LearningRequest.Builder request) {
		if (!request.build().getMethod().isAveraged()) {
			request.resamples(0); // only the arcs are looked at
		}
		List<String> arcs = new ArrayList<String>();
		for (LearnedArc arc : new LearningRun(request.build()).learn().getArcs()) {
			arcs.add(arc.getFrom() + "->" + arc.getTo());
		}
		return arcs;
	}

	/** The arcs from today's reader and algorithms, each table's parents in their order. */
	private static List<String> today(File file, StructureConstraints facts, String... pamp) throws Exception {
		TextModeConstructionController data = new TextModeConstructionController(file, null);
		List<Node> nodes = new ArrayList<Node>(data.getVariablesList());
		new AlgorithmController(nodes, data.getMatrix(), data.getRepeatingRows(), data.getCaseNumber(), pamp,
				data.isCompacted(), facts);
		ClassOrientation.orientMutualParents(nodes);
		return arcs(nodes);
	}

	private static List<String> arcs(List<Node> nodes) {
		List<String> arcs = new ArrayList<String>();
		for (Node node : nodes) {
			for (Node parent : node.getParents()) {
				arcs.add(parent.getName() + "->" + node.getName());
			}
		}
		return arcs;
	}

	private static void assertAsToday(LearningMethod method, UnaryOperator<LearningRequest.Builder> settings,
			String... pamp) throws Exception {
		for (File file : new File[] { CHEST, GAPS }) {
			List<String> expected = today(file, null, pamp);
			assertEquals(method + " on " + file, expected,
					learn(settings.apply(LearningRequest.of(LearningData.read(file)).method(method))));
			assertFalse(method + " on " + file + " finds nothing, which compares nothing",
					file == CHEST && expected.isEmpty());
		}
	}

	@Test
	public void everyMethodGivesTodaysArcs() throws Exception {
		UnaryOperator<LearningRequest.Builder> none = r -> r;
		assertAsToday(LearningMethod.GES, none, "Scoring", "GES", "BIC", "");
		assertAsToday(LearningMethod.TABU, none, "Scoring", "Tabu", "BIC", "");
		assertAsToday(LearningMethod.HILL_CLIMBING, none, "Scoring", "HillClimbing", "BIC", "");
		assertAsToday(LearningMethod.K2, none, "Scoring", "K2", "BIC", "");
		assertAsToday(LearningMethod.PC_STABLE, none, "IC", "PC-stable", "", "");
		assertAsToday(LearningMethod.MMHC, none, "Scoring", "MMHC", "BIC", "");
		assertAsToday(LearningMethod.B, none, "Scoring", "B", "BIC", "");
	}

	@Test
	public void everyScoreGivesTodaysArcs() throws Exception {
		for (LearningScore score : LearningScore.values()) {
			assertAsToday(LearningMethod.TABU, r -> r.score(score), "Scoring", "Tabu", score.name(), "");
		}
	}

	@Test
	public void theSettingsReachTheMethod() throws Exception {
		assertAsToday(LearningMethod.GES, r -> r.mostSteps(3).turning(false), "Scoring", "GES", "BIC", "maxMoves=3,turning=0");
		assertAsToday(LearningMethod.TABU, r -> r.score(LearningScore.BDEU).equivalentRows(50).mostSteps(4).tabuLength(3)
				.stepsWithoutGain(2), "Scoring", "Tabu", "BDEU:50", "maxMoves=4,tabu=3,maxNoImprovement=2");
		assertAsToday(LearningMethod.HILL_CLIMBING, r -> r.restarts(5).changesAtRestart(3).seed(4), "Scoring",
				"HillClimbing", "BIC", "restarts=5,perturb=3,seed=4");
		assertAsToday(LearningMethod.K2, r -> r.leastGain(100), "Scoring", "K2", "BIC", "2");
		assertAsToday(LearningMethod.PC_STABLE, r -> r.significance(0.0001).limitSparseTests(false), "IC", "PC-stable", "",
				"0.0001, rows=0");
		assertAsToday(LearningMethod.MMHC, r -> r.significance(0.0001).mostConditions(1), "Scoring", "MMHC", "BIC",
				"alpha=0.0001,maxCond=1");
	}

	@Test
	public void theAveragedMethodsGiveTodaysArcs() throws Exception {
		for (LearningMethod method : new LearningMethod[] { LearningMethod.AVERAGED_TABU,
				LearningMethod.AVERAGED_HILL_CLIMBING }) {
			TextModeConstructionController data = new TextModeConstructionController(CHEST, null);
			List<Node> nodes = new ArrayList<Node>(data.getVariablesList());
			BootstrapStructureRunner.applyTo(new BootstrapStructureRunner(12, 0.4, 3).learn(
					BootstrapStructureRunner.baseLearner(new String[] { "Scoring", method.algorithm(), "BIC", "" }, nodes),
					BootstrapStructureRunner.dataset(nodes, data.getMatrix(), data.getRepeatingRows(), data.getCaseNumber(),
							data.isCompacted()),
					null, null), nodes);
			assertEquals(arcs(nodes), learn(LearningRequest.of(chest).method(method).resamples(12).shareToKeep(0.4).seed(3)));
		}
	}

	@Test
	public void aCountIsWorthThatManyRows() throws Exception {
		LearningData counted = LearningData.from(new File("examples/contact-lenses3.txt")).countColumn("tot").read();
		assertEquals(5, counted.getNames().size());
		List<String[]> rows = new ArrayList<String[]>();
		for (int r = 0; r < counted.getRowCount(); r++) {
			String[] row = new String[5];
			for (int c = 0; c < 5; c++) {
				row[c] = counted.getValue(r, counted.getNames().get(c)).get();
			}
			rows.addAll(Collections.nCopies(counted.getCount(r), row));
		}
		assertEquals(300, rows.size()); // the counts are 1 to 24
		LearningData writtenOut = LearningData.of(new DataTable("t", counted.getNames(), rows), true);
		for (LearningMethod method : LearningMethod.values()) {
			assertEquals(method.name(), learn(LearningRequest.of(writtenOut).method(method)),
					learn(LearningRequest.of(counted).method(method)));
		}
		for (LearningScore score : LearningScore.values()) { // MDL took the number of rows for the number of cases
			LearningRequest.Builder request = LearningRequest.of(writtenOut).method(LearningMethod.TABU).score(score);
			assertEquals(score.name(), learn(request), learn(LearningRequest.of(counted).method(LearningMethod.TABU).score(score)));
		}
	}

	@Test
	public void theFactsHold() throws Exception {
		StructureConstraints facts = new StructureConstraints().require("Asia", "Tuberculose").forbid("Fumante", "Cance")
				.addTier(Arrays.asList("Bronquite")).addTier(Arrays.asList("Fumante"));
		for (LearningMethod method : LearningMethod.values()) {
			if (!method.obeysKnowledge()) {
				continue;
			}
			LearningRequest.Builder request = LearningRequest.of(chest).method(method).knowledge(facts);
			List<String> arcs = learn(request);
			if (!method.isAveraged()) { // today's averaging takes no facts
				assertEquals(method.name(), today(CHEST, facts, "Scoring", method.algorithm(), "BIC", ""), arcs);
			}
			assertTrue(method + " " + arcs, arcs.contains("Asia->Tuberculose"));
			assertFalse(method + " " + arcs, arcs.contains("Fumante->Cance") || arcs.contains("Fumante->Bronquite"));
			for (LearnedArc arc : new LearningRun(request.build()).learn().getArcs()) {
				assertEquals(arc.toString(), arc.getFrom().equals("Asia"), arc.isRequired());
				assertFalse(arc.toString(), arc.isRequired() && arc.isOpen());
			}
		}
	}

	@Test
	public void k2UsesTheOrderAndTheLimits() {
		List<String> order = new ArrayList<String>(chest.getNames());
		Collections.reverse(order);
		LearningRequest.Builder request = LearningRequest.of(chest).method(LearningMethod.K2).order(order)
				.mostParents(1).mostParents("Fumante", 0);
		List<LearnedArc> arcs = new LearningRun(request.build()).learn().getArcs();
		assertFalse(arcs.isEmpty());
		List<String> children = new ArrayList<String>();
		for (LearnedArc arc : arcs) {
			assertTrue(arc.toString(), order.indexOf(arc.getFrom()) < order.indexOf(arc.getTo()));
			assertFalse("the order chose the direction of " + arc, arc.isOpen());
			children.add(arc.getTo());
		}
		assertEquals("one parent each", new HashSet<String>(children).size(), children.size());
		assertFalse(children.contains("Fumante"));
	}

	@Test
	public void onlyTheChosenVariablesAreLearned() {
		List<String> some = Arrays.asList("Fumante", "Bronquite", "Dispneia");
		List<LearnedArc> arcs = new LearningRun(LearningRequest.of(chest).variables(some).build()).learn().getArcs();
		assertFalse(arcs.isEmpty());
		for (LearnedArc arc : arcs) {
			assertTrue(arc.toString(), some.contains(arc.getFrom()) && some.contains(arc.getTo()));
		}
	}

	@Test
	public void anArcIsOpenWhenTheDataCantTell() {
		LearningRequest.Builder two = LearningRequest.of(chest).variables(Arrays.asList("Fumante", "Bronquite"));
		assertTrue(only(two).isOpen());
		assertFalse("GH rates the two directions differently", only(two.score(LearningScore.GH)).isOpen());
		LearnedArc told = only(two.score(LearningScore.BIC)
				.knowledge(new StructureConstraints().forbid("Fumante", "Bronquite")));
		assertEquals("Bronquite", told.getFrom());
		assertFalse(told.isOpen());
	}

	private static LearnedArc only(LearningRequest.Builder request) {
		List<LearnedArc> arcs = new LearningRun(request.build()).learn().getArcs();
		assertEquals(arcs.toString(), 1, arcs.size());
		return arcs.get(0);
	}

	/** a - b, a - c, a - d, c - d, d - b, without b - c: the facts c -> d and d -> b leave only a -> b. */
	@Test
	public void theFourthRuleIsUsedWithFacts() {
		Pdag network = new Pdag(Arrays.asList("a", "b", "c", "d"));
		for (String arc : new String[] { "ab", "ac", "ad", "cd", "db" }) {
			network.addDirected(arc.substring(0, 1), arc.substring(1));
		}
		assertTrue(KnownDirections.of(network, new StructureConstraints()).isUndirected("a", "b"));
		Pdag sure = KnownDirections.of(network, new StructureConstraints().require("c", "d").require("d", "b"));
		assertTrue(sure.getEdges().toString(), sure.isDirected("a", "b"));
		assertTrue(sure.getEdges().toString(), sure.isUndirected("a", "c"));
	}

	@Test
	public void aProblemThatStopsTheRunIsRefused() {
		StructureConstraints circle = new StructureConstraints().require("Asia", "Cance").require("Cance", "Asia");
		LearningRequest request = LearningRequest.of(chest).knowledge(circle).significance(0.1).build();
		try {
			new LearningRun(request).learn();
			fail("learned with facts that make a circle");
		} catch (LearningRefusedException e) {
			assertEquals("only what stops it", 1, e.getProblems().size());
			assertEquals(LearningProblem.Kind.CIRCLE, e.getProblems().get(0).getKind());
			assertTrue(e.getMessage(), e.getMessage().contains("circle"));
		}
	}

	@Test
	public void aRunIsUsedOnceAndCanBeCancelled() {
		LearningRun run = new LearningRun(LearningRequest.of(chest).build());
		run.learn();
		try {
			run.learn();
			fail("learned twice");
		} catch (IllegalStateException expected) {
			// a run is used once
		}
		LearningRun cancelled = new LearningRun(LearningRequest.of(chest).build());
		cancelled.cancel();
		try {
			cancelled.learn();
			fail("learned after cancel");
		} catch (LearningCancelledException expected) {
			// as asked
		}
	}
}
