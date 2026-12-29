package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * Sets over two and three variables if links are unknown, in models with other conditions than {@link SearchedCombinationsTest} (#4192). Each answer is
 * compared with a sum over all worlds without MEBN. A set that the helpers can't answer has to come with a warning.
 */
public class SearchedCombinationShapesTest extends NumberTestModel {

	private static final double YES = .9, NO = .2;

	/** One node about one entity, in the sum. */
	private static final class Unknown {
		final String node, prefix;
		final String[] arguments;
		final double[] chances;
		int now;
		Integer seen;

		Unknown(String node, String prefix, double[] chances, String... arguments) {
			this.node = node;
			this.prefix = prefix;
			this.chances = chances;
			this.arguments = arguments;
		}

		String state(int state) {
			return prefix.isEmpty() ? String.valueOf(state == 1) : prefix + (state + 1);
		}
	}

	private final List<Unknown> unknowns = new ArrayList<Unknown>();
	private final Map<String, Unknown> named = new HashMap<String, Unknown>();

	private interface Truth {
		/** @return whether the set holds; null if no flight is there */
		Boolean holds();
	}

	private void unknown(String node, String prefix, double[] chances, String... arguments) {
		Unknown out = new Unknown(node, prefix, chances, arguments);
		unknowns.add(out);
		named.put(node + String.join(",", arguments), out);
	}

	private int at(String node, String... arguments) {
		return named.get(node + String.join(",", arguments)).now;
	}

	private boolean is(String node, String... arguments) {
		return at(node, arguments) == 1;
	}

	private static String f(int i) {
		return "F" + (i + 1);
	}

	private static String c(int i) {
		return "C" + (i + 1);
	}

	private void start() {
		clear();
		unknowns.clear();
		named.clear();
	}

	private void sum(int next, double chance, Truth truth, double[] out) {
		if (chance == 0) {
			return;
		}
		if (next == unknowns.size()) {
			out[0] += chance;
			out[1] += chance * (Boolean.TRUE.equals(truth.holds()) ? YES : NO);
			return;
		}
		Unknown each = unknowns.get(next);
		for (each.now = 0; each.now < each.chances.length; each.now++) {
			if (each.seen == null || each.seen == each.now) {
				sum(next + 1, chance * each.chances[each.now], truth, out);
			}
		}
	}

	private static String lpd2(String condition) {
		return "lpd2 case { " + condition + " -> { true: 0.9, rest }; else -> { true: 0.2, rest } }";
	}

	/** Observes some nodes, asks, and compares. @return whether MEBN left something out */
	private boolean isLeftOut(String script, Truth truth, Random random, double observed) throws Exception {
		StringBuilder text = new StringBuilder(script);
		for (Unknown each : unknowns) {
			if (random.nextDouble() < observed) {
				each.seen = random.nextInt(each.chances.length);
				find(each.node, each.state(each.seen), each.arguments);
				text.append(", ").append(each.node).append(String.join(",", each.arguments)).append(" = ").append(each.state(each.seen));
			}
		}
		Result result = run("Busy", "A1");
		if (result.getWarnings().toString().contains("MEBN left ")) {
			return true;
		}
		double[] out = new double[2];
		sum(0, 1, truth, out);
		assertEquals(text.toString() + result.getWarnings(), out[1] / out[0], result.getAnswers().get(0).getMarginal("true"), 1e-5);
		return false;
	}

	private interface Model {
		void build(String script) throws Exception;
	}

	/** @param isAnswered whether it has an answer if nobody observed anything */
	private void check(Model model, String condition, Truth truth, boolean isAnswered) throws Exception {
		Random random = new Random(condition.hashCode());
		for (int round = 0; round < 10; round++) {
			start();
			model.build(lpd2(condition));
			boolean isLeftOut = isLeftOut(condition, truth, random, round == 0 ? 0 : .35);
			if (isAnswered || round == 0) {
				assertEquals("left out, round " + round + ": " + condition, !isAnswered, isLeftOut);
			}
		}
	}

	private void node(String mfrag, String type, String node, String prefix, String states, String table, double[] chances, String... entities) throws Exception {
		MFragOf made = mfrag(mfrag, "v:" + type);
		(states == null ? made.bool(node, "v") : made.entity(node, states, "v")).setTableFunction(table);
		for (String entity : entities) {
			unknown(node, prefix, chances, entity);
		}
	}

	private void flights(boolean isTeam) throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1", "F2");
		type("Crew", "C1", "C2");
		node("Goal_MFrag", "Flight", "Goal", "A", "Airport", "lpd2 { A1: 0.6, rest }", new double[] { .6, .4 }, "F1", "F2");
		if (isTeam) {
			node("Team_MFrag", "Flight", "Team", "C", "Crew", "lpd2 { C1: 0.7, rest }", new double[] { .7, .3 }, "F1", "F2");
		} else {
			node("Base_MFrag", "Crew", "Base", "A", "Airport", "lpd2 { A1: 0.7, rest }", new double[] { .7, .3 }, "C1", "C2");
		}
		node("Loaded_MFrag", "Flight", "Loaded", "", null, "lpd2 { true: 0.3, rest }", new double[] { .7, .3 }, "F1", "F2");
		node("Senior_MFrag", "Crew", "Senior", "", null, "lpd2 { true: 0.4, rest }", new double[] { .6, .4 }, "C1", "C2");
	}

	/** Counts the pairs of a flight and a crew that count and that the condition accepts. */
	private int pairs(boolean isTeam, java.util.function.BiPredicate<Integer, Integer> accepts) {
		int out = 0;
		for (int f = 0; f < 2; f++) {
			for (int c = 0; c < 2; c++) {
				boolean counts = at("Goal", f(f)) == 0 && (isTeam ? at("Team", f(f)) == c : at("Base", c(c)) == 0);
				out += counts && accepts.test(f, c) ? 1 : 0;
			}
		}
		return out;
	}

	private void based(String script) throws Exception {
		flights(false);
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Senior", "c");
		busy.link("a", "Goal", "f");
		busy.link("a", "Base", "c");
	}

	/** No link says who belongs to whom, so today's helpers are enough for every set, also for those that compare a crew. */
	@Test
	public void noUnknownLinkSaysWhoBelongsToWhom() throws Exception {
		check(this::based, "any { f, c : Loaded(f) and Senior(c) }", () -> pairs(false, (f, c) -> is("Loaded", f(f)) && is("Senior", c(c))) > 0, true);
		check(this::based, "count { f, c : Loaded(f) or Senior(c) } >= 2", () -> pairs(false, (f, c) -> is("Loaded", f(f)) || is("Senior", c(c))) >= 2, true);
		check(this::based, "any { f, c : Loaded(f) and c = C1 }", () -> pairs(false, (f, c) -> is("Loaded", f(f)) && c == 0) > 0, true);
		check(this::based, "count { c : Senior(c) and any { f : Loaded(f) } } = 1", () -> {
			int out = 0;
			for (int c = 0; c < 2; c++) {
				int crew = c;
				out += pairs(false, (f, other) -> other == crew && is("Loaded", f(f)) && is("Senior", c(other))) > 0 ? 1 : 0;
			}
			return out == 1;
		}, true);
	}

	private void shifts(String script) throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1", "F2");
		type("Crew", "C1", "C2");
		type("Plan", "P1", "P2");
		mfrag("Plan_MFrag", "v:Flight").entity("PlanOf", "Plan", "v");
		mfrag("Shift_MFrag", "v:Crew").entity("Shift", "Plan", "v");
		node("Place_MFrag", "Plan", "Place", "A", "Airport", "lpd2 { A1: 0.6, rest }", new double[] { .6, .4 }, "P1", "P2");
		node("Loaded_MFrag", "Flight", "Loaded", "", null, "lpd2 { true: 0.3, rest }", new double[] { .7, .3 }, "F1", "F2");
		node("Senior_MFrag", "Crew", "Senior", "", null, "lpd2 { true: 0.4, rest }", new double[] { .6, .4 }, "C1", "C2");
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "p:Plan", "f:Flight", "c:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Senior", "c");
		busy.link("p", "PlanOf", "f");
		busy.link("p", "Shift", "c");
		busy.link("a", "Place", "p");
		for (int i = 1; i <= 2; i++) {
			find("PlanOf", "P" + i, "F" + i);
			find("Shift", "P" + i, "C" + i);
		}
	}

	/** The plan isn't in the set, but where a plan is used says which flight goes with which crew. */
	@Test
	public void anUnknownConditionOnAVariableOutsideTheSet() throws Exception {
		Random random = new Random(5);
		int answered = 0;
		for (String condition : new String[] { "any { f, c : Loaded(f) and Senior(c) }", "any { c, f : Loaded(f) and Senior(c) }", "any { f, c : Loaded(f) and c = C1 }" }) {
			for (int round = 0; round < 10; round++) {
				start();
				shifts(lpd2(condition));
				Truth truth = () -> {
					boolean out = false;
					for (int i = 0; i < 2; i++) {
						out |= at("Place", "P" + (i + 1)) == 0 && is("Loaded", f(i)) && (condition.contains("C1") ? i == 0 : is("Senior", c(i)));
					}
					return out;
				};
				answered += isLeftOut(condition, truth, random, round == 0 ? 0 : .35) ? 0 : 1;
			}
		}
		assertTrue("answered: " + answered, answered > 0);
	}

	private void bosses(String script) throws Exception {
		flights(true);
		type("Boss", "B1", "B2");
		node("BossOf_MFrag", "Crew", "BossOf", "B", "Boss", "lpd2 { B1: 0.2, rest }", new double[] { .2, .8 }, "C1", "C2");
		node("Strict_MFrag", "Boss", "Strict", "", null, "lpd2 { true: 0.5, rest }", new double[] { .5, .5 }, "B1", "B2");
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew", "b:Boss");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Senior", "c");
		busy.input("Strict", "b");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
		busy.link("b", "BossOf", "c");
	}

	private boolean isStrict(int crew) {
		return is("Strict", "B" + (at("BossOf", c(crew)) + 1));
	}

	@Test
	public void aChainOfThreeUnknownLinks() throws Exception {
		check(this::bosses, "any { f, c, b : Loaded(f) and Senior(c) and Strict(b) }",
				() -> pairs(true, (f, c) -> is("Loaded", f(f)) && is("Senior", c(c)) && isStrict(c)) > 0, true);
		check(this::bosses, "count { f, b : Loaded(f) or Strict(b) } >= 2", () -> pairs(true, (f, c) -> is("Loaded", f(f)) || isStrict(c)) >= 2, true);
		check(this::bosses, "any { f : Loaded(f) and any { c : Senior(c) and any { b : Strict(b) } } }",
				() -> pairs(true, (f, c) -> is("Loaded", f(f)) && is("Senior", c(c)) && isStrict(c)) > 0, true);
		check(this::bosses, "count { c, b : Senior(c) and Strict(b) } = 1", () -> {
			int out = 0;
			for (int c = 0; c < 2; c++) {
				int crew = c;
				out += pairs(true, (f, other) -> other == crew) > 0 && is("Senior", c(c)) && isStrict(c) ? 1 : 0;
			}
			return out == 1;
		}, false);
	}

	private void trained(String script) throws Exception {
		trained(script, false);
	}

	private void trainedWithCrew(String script) throws Exception {
		trained(script, true);
	}

	private void trained(String script, boolean isCrewAParent) throws Exception {
		flights(true);
		MFragOf trained = mfrag("Trained_MFrag", "v:Crew", "w:Flight");
		trained.bool("Trained", "v", "w").setTableFunction("lpd2 { true: 0.4, rest }");
		for (int i = 0; i < 4; i++) {
			unknown("Trained", "", new double[] { .6, .4 }, c(i / 2), f(i % 2));
		}
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Trained", "c", "f");
		if (isCrewAParent) {
			busy.input("Senior", "c");
		}
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
	}

	@Test
	public void aParentWithBothVariables() throws Exception {
		check(this::trained, "any { f, c : Loaded(f) and Trained(c, f) }", () -> pairs(true, (f, c) -> is("Loaded", f(f)) && is("Trained", c(c), f(f))) > 0, true);
		check(this::trained, "count { c, f : Trained(c, f) } = 1", () -> pairs(true, (f, c) -> is("Trained", c(c), f(f))) == 1, true);
		// the parent counts for a flight and a crew if they belong together, so these need no other helper
		check(this::trained, "any { f, c : Trained(c, f) and c = C1 }", () -> pairs(true, (f, c) -> is("Trained", c(c), f(f)) && c == 0) > 0, true);
		check(this::trained, "any { f, c : Loaded(f) and c = C1 }", () -> pairs(true, (f, c) -> is("Loaded", f(f)) && c == 0) > 0, true);
		check(this::trained, "count { c : any { f : Loaded(f) and Trained(c, f) } } = 1", () -> {
			int out = 0;
			for (int c = 0; c < 2; c++) {
				int crew = c;
				out += pairs(true, (f, other) -> other == crew && is("Loaded", f(f)) && is("Trained", c(other), f(f))) > 0 ? 1 : 0;
			}
			return out == 1;
		}, true);
		check(this::trained, "count { c : any { f : Loaded(f) } } = 1", () -> { // no set reads the parent with both
			int out = 0;
			for (int c = 0; c < 2; c++) {
				int crew = c;
				out += pairs(true, (f, other) -> other == crew && is("Loaded", f(f))) > 0 ? 1 : 0;
			}
			return out == 1;
		}, true);
	}

	/** The parents need their own helpers for parent_count. Those of the flights as well would only make the table larger. */
	@Test
	public void aParentWithBothVariablesNeedsNoSecondKindOfHelper() throws Exception {
		check(this::trainedWithCrew, "all { c, f : Trained(c, f) } and parent_count >= 4", () -> {
			java.util.Set<Integer> crews = new java.util.HashSet<Integer>();
			int flights = pairs(true, (f, c) -> crews.add(c) || true);
			return flights > 0 && pairs(true, (f, c) -> !is("Trained", c(c), f(f))) == 0 && 2 * flights + crews.size() >= 4;
		}, true);
		long[] largest = new long[2];
		for (int i = 0; i < 2; i++) { // the comparison refuses the helpers of the flights
			start();
			trainedWithCrew(lpd2("all { c, f : Trained(c, f)" + (i == 0 ? "" : " and c != C3") + " } and parent_count >= 4"));
			largest[i] = run("Busy", "A1").getLargestCliqueCells();
		}
		assertEquals(largest[1], largest[0]);
	}

	private void couples(String script) throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1", "F2");
		type("Crew", "C1", "C2");
		node("Goal_MFrag", "Flight", "Goal", "A", "Airport", "lpd2 { A1: 0.6, rest }", new double[] { .6, .4 }, "F1", "F2");
		node("Team_MFrag", "Flight", "Team", "C", "Crew", "lpd2 { C1: 0.7, rest }", new double[] { .7, .3 }, "F1", "F2");
		node("Next_MFrag", "Flight", "Next", "C", "Crew", "lpd2 { C1: 0.2, rest }", new double[] { .2, .8 }, "F1", "F2");
		mfrag("Knows_MFrag", "v:Crew", "w:Crew").bool("Knows", "v", "w").setTableFunction("lpd2 { true: 0.4, rest }");
		for (int i = 0; i < 4; i++) {
			unknown("Knows", "", new double[] { .6, .4 }, c(i / 2), c(i % 2));
		}
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "x:Crew", "y:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Knows", "x", "y");
		busy.input("Knows", "y", "x");
		busy.link("a", "Goal", "f");
		busy.link("x", "Team", "f");
		busy.link("y", "Next", "f");
	}

	/** Knows(C1, C2) can count because of a flight with C1 and then C2, because of one with C2 and then C1, or because of both. */
	@Test
	public void theSameParentUnderTwoNames() throws Exception {
		String[] conditions = { "any { x, y : Knows(x, y) and not Knows(y, x) }", "any { x, y : Knows(x, y) and x = C1 }", "count { x, y : Knows(x, y) or Knows(y, x) } = 1",
				"any { y, x : Knows(y, x) and x = C1 and y = C2 }" };
		for (int i = 0; i < conditions.length; i++) {
			int script = i;
			check(this::couples, conditions[i], () -> {
				java.util.Set<Integer> pairs = new java.util.HashSet<Integer>();
				for (int f = 0; f < 2; f++) {
					int x = at("Team", f(f)), y = at("Next", f(f));
					boolean one = is("Knows", c(x), c(y)), other = is("Knows", c(y), c(x));
					if (at("Goal", f(f)) == 0 && (script == 0 ? one && !other : script == 1 ? one && x == 0 : script == 2 ? one || other : other && x == 0 && y == 1)) {
						pairs.add(2 * x + y);
					}
				}
				return script == 2 ? pairs.size() == 1 : !pairs.isEmpty();
			}, true);
		}
	}

	private void gates(String script) throws Exception {
		flights(true);
		type("Gate", "G1", "G2");
		node("GateOf_MFrag", "Flight", "GateOf", "G", "Gate", "lpd2 { G1: 0.2, rest }", new double[] { .2, .8 }, "F1", "F2");
		mfrag("Fits_MFrag", "v:Flight", "w:Crew", "z:Gate").bool("Fits", "v", "w", "z").setTableFunction("lpd2 { true: 0.4, rest }");
		for (int i = 0; i < 8; i++) {
			unknown("Fits", "", new double[] { .6, .4 }, f(i / 4), c(i / 2 % 2), "G" + (i % 2 + 1));
		}
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew", "g:Gate");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Fits", "f", "c", "g");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
		busy.link("g", "GateOf", "f");
	}

	/** A parent with a third variable that isn't in the set doesn't count as one with all variables of the set. */
	@Test
	public void aParentWithAVariableOutsideTheSet() throws Exception {
		check(this::gates, "any { f, c : Loaded(f) and c = C1 }", () -> pairs(true, (f, c) -> is("Loaded", f(f)) && c == 0) > 0, false);
		check(this::gates, "any { f, c, g : Fits(f, c, g) and c = C1 }",
				() -> pairs(true, (f, c) -> is("Fits", f(f), c(c), "G" + (at("GateOf", f(f)) + 1)) && c == 0) > 0, true);
	}

	/** A condition that only tests what others found has to be observed. The message says so, and what helps in the script. */
	@Test
	public void aRefusedSetCanStopTheQuestion() throws Exception {
		for (boolean isAnswered : new boolean[] { false, true }) {
			start();
			flights(true);
			mfrag("Seen_MFrag", "v:Flight").entity("Seen", "Airport", "v");
			MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
			busy.bool("Busy", "a").setTableFunction(lpd2(isAnswered ? "any { f, c : Loaded(f) and Senior(c) }" : "any { c : Senior(c) and any { f : Loaded(f) } }"));
			busy.input("Loaded", "f");
			busy.input("Senior", "c");
			busy.link("a", "Seen", "f");
			busy.link("a", "Goal", "f");
			busy.link("c", "Team", "f");
			for (int f = 0; f < 2; f++) {
				find("Seen", "A1", f(f));
			}
			try {
				run("Busy", "A1");
				assertTrue(isAnswered);
			} catch (HeadlessMebn.HeadlessMebnException e) {
				assertTrue(e.getMessage(), !isAnswered && e.getMessage().contains("Add that finding") && e.getMessage().contains("change the script of Busy"));
			}
		}
	}

	private void routes(String script) throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1", "F2");
		type("Crew", "C1", "C2");
		type("Boss", "B1", "B2");
		node("Goal_MFrag", "Flight", "Goal", "A", "Airport", "lpd2 { A1: 0.6, rest }", new double[] { .6, .4 }, "F1", "F2");
		node("Team_MFrag", "Flight", "Team", "C", "Crew", "lpd2 { C1: 0.7, rest }", new double[] { .7, .3 }, "F1", "F2");
		node("Head_MFrag", "Flight", "Head", "B", "Boss", "lpd2 { B1: 0.2, rest }", new double[] { .2, .8 }, "F1", "F2");
		node("Senior_MFrag", "Crew", "Senior", "", null, "lpd2 { true: 0.4, rest }", new double[] { .6, .4 }, "C1", "C2");
		mfrag("Knows_MFrag", "v:Crew", "w:Boss").bool("Knows", "v", "w").setTableFunction("lpd2 { true: 0.4, rest }");
		for (int i = 0; i < 4; i++) {
			unknown("Knows", "", new double[] { .6, .4 }, c(i / 2), "B" + (i % 2 + 1));
		}
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew", "b:Boss");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Senior", "c");
		busy.input("Knows", "c", "b");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
		busy.link("b", "Head", "f");
	}

	/** Two flights with the same crew and boss are one pair. The example Licitacao has such a set. */
	@Test
	public void aSetWithoutTheFlightIfAParentHasBothOthers() throws Exception {
		String[] conditions = { "any { c, b : Knows(c, b) }", "count { c, b : Knows(c, b) or Senior(c) } = 1", "count { b, c : Senior(c) } = 2" };
		for (int i = 0; i < conditions.length; i++) {
			int script = i;
			check(this::routes, conditions[i], () -> {
				java.util.Set<Integer> pairs = new java.util.HashSet<Integer>();
				for (int f = 0; f < 2; f++) {
					int crew = at("Team", f(f)), boss = at("Head", f(f));
					boolean knows = is("Knows", c(crew), "B" + (boss + 1)), senior = is("Senior", c(crew));
					if (at("Goal", f(f)) == 0 && (script == 0 ? knows : script == 1 ? knows || senior : senior)) {
						pairs.add(2 * crew + boss);
					}
				}
				return script == 0 ? !pairs.isEmpty() : pairs.size() == script;
			}, true);
		}
	}

	private void hours(String script) throws Exception {
		flights(true);
		mfrag("Hours_MFrag", "v:Crew").number("Hours", "Int[0..3]", "v").setTableFunction("lpd2 uniform(0, 3)");
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Hours", "c");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
	}

	/** A helper has states, not values. */
	@Test
	public void theValueOfANumberGetsTheWarning() throws Exception {
		for (String function : new String[] { "sum", "mean", "min", "max" }) {
			start();
			hours(lpd2(function + " { f, c where Loaded(f) : Hours(c) } > 1"));
			assertTrue(function, isLeftOut(function, () -> null, new Random(1), 0));
		}
	}

	private void sharing(String script) throws Exception {
		flights(true);
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "f2:Flight", "c:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Loaded", "f2");
		busy.input("Senior", "c");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
		busy.link("c", "Team", "f2");
	}

	@Test
	public void twoFlightsWithTheSameCrewGetTheWarning() throws Exception {
		check(this::sharing, "any { f, f2 : f != f2 and Loaded(f) and Loaded(f2) }", () -> at("Team", "F1") == at("Team", "F2")
				&& is("Loaded", "F1") && is("Loaded", "F2") && (at("Goal", "F1") == 0 || at("Goal", "F2") == 0), false);
	}
}
