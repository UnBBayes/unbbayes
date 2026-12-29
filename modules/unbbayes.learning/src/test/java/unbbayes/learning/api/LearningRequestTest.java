package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.junit.Test;

import unbbayes.actions.DataTable;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningProblem.Kind;

/** What a request keeps, and the problems it finds (#3130). */
public class LearningRequestTest {

	private static LearningData data(String names, String... rows) {
		List<String[]> table = new ArrayList<String[]>();
		for (String row : rows) {
			String[] values = row.split(" ");
			for (int i = 0; i < values.length; i++) {
				values[i] = values[i].equals("?") ? null : values[i];
			}
			table.add(values);
		}
		return LearningData.of(new DataTable("t", Arrays.asList(names.split(" ")), table), false);
	}

	private static final LearningData ABC = data("a b c", "x x x", "y y y");

	private static void assertProblems(LearningRequest.Builder request, String... expected) {
		List<String> found = new ArrayList<String>();
		for (LearningProblem problem : request.build().check()) {
			found.add(problem.getKind() + problem.getVariables().toString()
					+ (problem.getSetting().isPresent() ? problem.getSetting().get() : "") + (problem.stopsRun() ? "!" : ""));
		}
		assertEquals(Arrays.asList(expected), found);
	}

	@Test
	public void theRecommendedValues() {
		LearningRequest request = LearningRequest.of(ABC).build();
		assertEquals(LearningMethod.GES, request.getMethod());
		assertEquals(LearningScore.BIC, request.getScore());
		assertEquals(200, request.getResamples());
		assertEquals(50, request.toBuilder().method(LearningMethod.AVERAGED_TABU).build().getResamples());
		assertEquals(1, request.getSeed());
		assertEquals(10, request.getMostParents("a"));
		assertEquals(Arrays.asList("a", "b", "c"), request.getVariables());
		assertTrue(request.check().isEmpty());
	}

	@Test
	public void aRequestCantChange() {
		StructureConstraints facts = new StructureConstraints().require("a", "b");
		LearningRequest.Builder builder = LearningRequest.of(ABC).knowledge(facts).mostParents("b", 2).seed(7);
		LearningRequest request = builder.build();
		facts.forbid("b", "c");
		request.getKnowledge().forbid("b", "c");
		builder.seed(8).mostParents("b", 3).variables(Arrays.asList("a"));
		assertTrue(request.getKnowledge().getForbiddenArcs().isEmpty());
		assertEquals(7, request.getSeed());
		assertEquals(2, request.getMostParents("b"));
		assertEquals(3, request.getVariables().size());

		LearningRequest again = request.toBuilder().method(LearningMethod.TABU).build();
		assertEquals(7, again.getSeed());
		assertEquals(2, again.getMostParents("b"));
		assertTrue(again.getKnowledge().isRequired("a", "b"));
		assertEquals(LearningMethod.GES, request.getMethod());
	}

	@Test
	public void aValueThatIsNeverRightIsRefusedAtOnce() {
		List<Consumer<LearningRequest.Builder>> wrong = Arrays.asList(b -> b.resamples(-1), b -> b.significance(0),
				b -> b.significance(Double.NaN), b -> b.shareToKeep(1), b -> b.leastGain(-1), b -> b.mostParents(-1),
				b -> b.mostParents("a", -1), b -> b.mostParents("nobody", 1), b -> b.equivalentRows(0),
				b -> b.changesAtRestart(0), b -> b.stepsWithoutGain(0), b -> b.method(null), b -> b.score(null), b -> b.order(Arrays.asList("a", "a")),
				b -> b.variables(Collections.singleton("nobody")));
		for (int i = 0; i < wrong.size(); i++) {
			LearningRequest.Builder builder = LearningRequest.of(ABC);
			try {
				wrong.get(i).accept(builder);
			} catch (IllegalArgumentException expected) {
				continue;
			}
			fail("wrong value " + i + " was taken");
		}
	}

	@Test
	public void problemsWithTheData() {
		assertProblems(LearningRequest.of(ABC).variables(Collections.<String>emptyList()), "NO_VARIABLES[]!");
		assertProblems(LearningRequest.of(data("a b")), "NO_ROWS[]!");
		assertProblems(LearningRequest.of(data("a b c", "x ? x", "y ? x")), "NO_VALUES[b]!", "ONE_STATE[c]");
		assertProblems(LearningRequest.of(data("a count", "x 1", "y 2")), "COUNT_COLUMN[count]");
		assertProblems(LearningRequest.of(data("a count", "x 1", "y 2")).variables(Arrays.asList("a")));
	}

	@Test
	public void problemsWithTheMethod() {
		assertProblems(LearningRequest.of(ABC).significance(0.01).equivalentRows(10).mostParents("a", 2),
				"SETTING_NOT_USED[]EQUIVALENT_ROWS", "SETTING_NOT_USED[]SIGNIFICANCE");
		assertProblems(LearningRequest.of(ABC).score(LearningScore.BDEU).equivalentRows(10));
		LearningRequest.Builder climbing = LearningRequest.of(ABC).method(LearningMethod.HILL_CLIMBING).changesAtRestart(2);
		assertProblems(climbing, "SETTING_NOT_USED[]CHANGES_AT_RESTART");
		assertProblems(climbing.restarts(1));
		assertProblems(LearningRequest.of(ABC).method(LearningMethod.PC_STABLE).mostParents("a", 2),
				"SETTING_NOT_USED[]MOST_PARENTS");
		StructureConstraints fact = new StructureConstraints().forbid("a", "b");
		for (LearningMethod method : LearningMethod.values()) {
			boolean refused = false;
			for (LearningProblem problem : LearningRequest.of(ABC).method(method).knowledge(fact).build().check()) {
				refused |= problem.getKind() == Kind.KNOWLEDGE_NOT_OBEYED;
			}
			assertEquals(method.name(), !method.obeysKnowledge(), refused);
		}
		LearningData gaps = data("a b c", "x ? x", "y y y", "y z y");
		assertProblems(LearningRequest.of(gaps));
		assertProblems(LearningRequest.of(gaps).method(LearningMethod.AVERAGED_TABU).resamples(0), "NO_RESAMPLES[]!",
				"GAPS[b]!");
		assertProblems(LearningRequest.of(gaps).method(LearningMethod.AVERAGED_TABU).variables(Arrays.asList("a", "c")));
	}

	@Test
	public void problemsWithTheFacts() {
		assertProblems(LearningRequest.of(ABC)
				.knowledge(new StructureConstraints().require("a", "b").require("b", "c").require("c", "a")),
				"CIRCLE[b, c, a]!");
		assertProblems(LearningRequest.of(ABC).knowledge(new StructureConstraints().require("a", "b").forbid("a", "b")),
				"REQUIRED_AND_FORBIDDEN[a, b]!");
		assertProblems(LearningRequest.of(ABC).variables(Arrays.asList("a", "b"))
				.knowledge(new StructureConstraints().forbid("c", "b")), "UNKNOWN_VARIABLE[c]!");
	}

	@Test
	public void factsThatMakeACircleTogether() {
		assertProblems(LearningRequest.of(ABC)
				.knowledge(new StructureConstraints().require("a", "b").require("b", "c").comesBefore("c", "a")),
				"CIRCLE_WITH_ORDER[b, c, a]!");
		assertProblems(LearningRequest.of(ABC)
				.knowledge(new StructureConstraints().comesBefore("a", "b").comesBefore("b", "a")), "CIRCLE_WITH_ORDER[b, a]!");
		// an arc that can't be there says nothing about a longer way
		assertProblems(LearningRequest.of(ABC)
				.knowledge(new StructureConstraints().require("a", "b").require("b", "c").forbid("a", "c")));
		assertProblems(LearningRequest.of(ABC)
				.knowledge(new StructureConstraints().comesBefore("a", "b").comesBefore("b", "c").comesBefore("a", "c")));
		// two lines about the same pair are named once
		assertProblems(LearningRequest.of(ABC)
				.knowledge(new StructureConstraints().require("a", "b").comesBefore("b", "a")), "REQUIRED_AND_FORBIDDEN[a, b]!");
		assertProblems(LearningRequest.of(ABC).method(LearningMethod.K2).order(Arrays.asList("c", "b", "a"))
				.knowledge(new StructureConstraints().comesBefore("a", "c")), "ORDER_AGAINST_KNOWLEDGE[a, c]!");
	}

	@Test
	public void problemsWithTheOrder() {
		assertProblems(LearningRequest.of(ABC).method(LearningMethod.K2), "ORDER_NOT_SET[]");
		LearningRequest.Builder ordered = LearningRequest.of(ABC).method(LearningMethod.K2)
				.order(Arrays.asList("c", "b", "a"));
		assertProblems(ordered);
		assertProblems(ordered.knowledge(new StructureConstraints().require("a", "c")), "ORDER_AGAINST_KNOWLEDGE[a, c]!");
		assertProblems(ordered.knowledge(new StructureConstraints().addTier(Arrays.asList("b")).addTier(Arrays.asList("c"))),
				"ORDER_AGAINST_KNOWLEDGE[b, c]!");
		assertProblems(LearningRequest.of(ABC).method(LearningMethod.K2).order(Arrays.asList("b")), "ORDER_INCOMPLETE[a, c]!");
		assertFalse(LearningRequest.of(ABC).order(Arrays.asList("b")).build().check().get(0).stopsRun());
	}
}
