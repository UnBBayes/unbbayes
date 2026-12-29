package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * Tables that ask about a flight and its crew if nobody knows where the flights go or who their crews are (#4192), against a sum over all worlds
 * without MEBN.
 */
public class SearchedCombinationsTest extends NumberTestModel {

	private static final double GOAL_A1 = .6, LOADED = .3, SENIOR = .4;
	private static final double[] TEAM = { .5, .3, .2 };

	/** The flights at one airport in one world. */
	private static final class View {
		final int[] team;
		final boolean[] here, loaded, senior;

		View(int[] goal, int airport, int[] team, boolean[] loaded, boolean[] senior) {
			this.team = team;
			this.loaded = loaded;
			this.senior = senior;
			here = new boolean[goal.length];
			for (int f = 0; f < goal.length; f++) {
				here[f] = goal[f] == airport;
			}
		}

		interface Pair {
			boolean holds(boolean loaded, boolean senior);
		}

		int pairs(Pair condition) {
			int out = 0;
			for (int f = 0; f < here.length; f++) {
				out += here[f] && condition.holds(loaded[f], senior[team[f]]) ? 1 : 0;
			}
			return out;
		}

		int flights() {
			return pairs((l, s) -> true);
		}

		TreeSet<Integer> crews() {
			TreeSet<Integer> out = new TreeSet<Integer>();
			for (int f = 0; f < here.length; f++) {
				if (here[f]) {
					out.add(team[f]);
				}
			}
			return out;
		}

		int seniors() {
			return (int) crews().stream().filter(c -> senior[c]).count();
		}

		int loadedOf(int crew) {
			int out = 0;
			for (int f = 0; f < here.length; f++) {
				out += here[f] && team[f] == crew && loaded[f] ? 1 : 0;
			}
			return out;
		}
	}

	private interface Truth {
		/** @return the chance that it is busy, if a flight is there */
		double chance(View view);
	}

	private static double yes(boolean holds) {
		return holds ? .9 : .2;
	}

	private static String lpd2(String condition) {
		return "lpd2 case { " + condition + " -> { true: 0.9, rest }; else -> { true: 0.2, rest } }";
	}

	private static String old(String condition) {
		return "if " + condition + " [ true = 0.9, false = 0.1 ] else [ true = 0.2, false = 0.8 ]";
	}

	private static final String PAIR = "any { f, c : Loaded(f) and Senior(c) }";

	/** Scripts that have an answer whatever is unknown. */
	private static Map<String, Truth> answered() {
		Map<String, Truth> out = new LinkedHashMap<String, Truth>();
		View.Pair both = (l, s) -> l && s, either = (l, s) -> l || s;
		out.put(lpd2(PAIR), v -> yes(v.pairs(both) > 0));
		out.put(lpd2("any { c, f : Loaded(f) and Senior(c) }"), v -> yes(v.pairs(both) > 0));
		out.put(lpd2("all { f, c : Loaded(f) or Senior(c) }"), v -> yes(v.pairs(either) == v.flights()));
		out.put(lpd2("count { f, c : Loaded(f) or Senior(c) } >= 2"), v -> yes(v.pairs(either) >= 2));
		out.put(lpd2("count { f, c : Senior(c) } >= 2"), v -> yes(v.pairs((l, s) -> s) >= 2));
		out.put(lpd2("sum { f, c where Loaded(f) and not Senior(c) : 1 } >= 1"), v -> yes(v.pairs((l, s) -> l && !s) >= 1));
		out.put(lpd2("all { f, c where Loaded(f) : Senior(c) }"), v -> yes(v.pairs((l, s) -> l && !s) == 0));
		out.put(lpd2("any { f : Loaded(f) and any { c : Senior(c) } }"), v -> yes(v.pairs(both) > 0));
		out.put(lpd2("count { f : all { c : Senior(c) } } = 1"), v -> yes(v.pairs((l, s) -> s) == 1));
		out.put(lpd2("any { f, c : f = F1 and Senior(c) }"), v -> yes(v.here[0] && v.senior[v.team[0]]));
		out.put(old("any f.c have ( Loaded = true & Senior = true )"), v -> yes(v.pairs(both) > 0));
		out.put(old("all f.c have ( Loaded = true | Senior = true )"), v -> yes(v.pairs(either) == v.flights()));
		out.put("if any f.c have ( Loaded = true | Senior = true ) [ true = CARDINALITY(f.c) / 5, false = 1 - CARDINALITY(f.c) / 5 ] else [ true = 0.2, false = 0.8 ]",
				v -> v.pairs(either) == 0 ? .2 : v.pairs(either) / 5.);
		// these need the helpers of the crews as well
		out.put(lpd2(PAIR + " and parent_count >= 4"), v -> yes(v.pairs(both) > 0 && v.flights() + v.crews().size() >= 4));
		out.put(lpd2(PAIR + " or parent_count = 3"), v -> yes(v.pairs(both) > 0 || v.flights() + v.crews().size() == 3));
		out.put(lpd2("not " + PAIR + " and any { c : c = C1 and Senior(c) }"), v -> yes(v.pairs(both) == 0 && v.crews().contains(0) && v.senior[0]));
		out.put(lpd2("count { f, c : Senior(c) } > count { c : Senior(c) }"), v -> yes(v.pairs((l, s) -> s) > v.seniors()));
		out.put("lpd2 let n = count { c : Senior(c) }; case { " + PAIR + " and n = 1 -> { true: 0.9, rest }; else -> { true: 0.2, rest } }",
				v -> yes(v.pairs(both) > 0 && v.seniors() == 1));
		out.put(lpd2("not " + PAIR + " and any { f, x in Crew : Loaded(f) and Senior(x) }"),
				v -> yes(v.pairs(both) == 0 && v.pairs((l, s) -> l) > 0 && v.seniors() > 0));
		// and these only them
		out.put(lpd2("any { f : Loaded(f) } and any { c : Senior(c) }"), v -> yes(v.pairs((l, s) -> l) > 0 && v.seniors() > 0));
		out.put(lpd2("any { c : c = C1 and Senior(c) }"), v -> yes(v.crews().contains(0) && v.senior[0]));
		// the old language: a set that is written with both variables and reads the parents of one
		out.put("if any f.c have ( Loaded = true & Senior = true ) [ true = 0.9, false = 0.1 ] else if any f.c have ( Senior = true ) "
				+ "[ true = CARDINALITY(f.c) / 20, false = 1 - CARDINALITY(f.c) / 20 ] else [ true = 0.2, false = 0.8 ]",
				v -> v.pairs(both) > 0 ? .9 : v.seniors() > 0 ? v.seniors() / 20. : .2);
		out.put("if all f.c have ( Loaded = true | Senior = true ) [ true = 0.9, false = 0.1 ] else if any f.c have ( Loaded = true ) "
				+ "[ true = CARDINALITY(f.c) / 20, false = 1 - CARDINALITY(f.c) / 20 ] else [ true = 0.2, false = 0.8 ]",
				v -> v.pairs(either) == v.flights() ? .9 : v.pairs((l, s) -> l) > 0 ? v.pairs((l, s) -> l) / 20. : .2);
		return out;
	}

	/** Scripts for which the helpers don't say enough if the crew of a flight is unknown. */
	private static Map<String, Truth> refused() {
		Map<String, Truth> out = new LinkedHashMap<String, Truth>();
		out.put(lpd2("count { c : Senior(c) and any { f : Loaded(f) } } = 1"), v -> yes(v.crews().stream().filter(c -> v.senior[c] && v.loadedOf(c) > 0).count() == 1));
		out.put(lpd2("any { c : count { f : Loaded(f) } >= 2 }"), v -> yes(v.crews().stream().anyMatch(c -> v.loadedOf(c) >= 2)));
		out.put(lpd2("any { c : all { f : Loaded(f) } }"), v -> yes(v.crews().stream().anyMatch(c -> {
			for (int f = 0; f < v.here.length; f++) {
				if (v.here[f] && v.team[f] == c && !v.loaded[f]) {
					return false;
				}
			}
			return true;
		})));
		out.put(lpd2("any { c : Senior(c) and any { f : Loaded(f) } }"), v -> yes(v.pairs((l, s) -> l && s) > 0));
		out.put(lpd2("any { f, c : Loaded(f) and Senior(c) and c = C1 }"), v -> yes(v.loadedOf(0) > 0 && v.senior[0]));
		out.put(lpd2("any { f : Loaded(f) and count { c : Senior(c) and c != C1 } >= 1 }"), v -> {
			boolean any = false;
			for (int f = 0; f < v.here.length; f++) {
				any |= v.here[f] && v.loaded[f] && v.team[f] != 0 && v.senior[v.team[f]];
			}
			return yes(any);
		});
		return out;
	}

	private static String[] names(String letter, int count) {
		String[] out = new String[count];
		for (int i = 0; i < count; i++) {
			out[i] = letter + (i + 1);
		}
		return out;
	}

	private void model(String script, int flights, int crews) throws Exception {
		clear();
		type("Airport", "A1", "A2");
		type("Flight", names("F", flights));
		type("Crew", names("C", crews));
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g").setTableFunction("lpd2 { A1: " + GOAL_A1 + ", rest }");
		mfrag("Team_MFrag", "h:Flight").entity("Team", "Crew", "h")
				.setTableFunction(crews == 2 ? "lpd2 { C1: " + TEAM[0] + ", rest }" : "lpd2 { C1: " + TEAM[0] + ", C2: " + TEAM[1] + ", rest }");
		mfrag("Loaded_MFrag", "l:Flight").bool("Loaded", "l").setTableFunction("lpd2 { true: " + LOADED + ", rest }");
		mfrag("Senior_MFrag", "r:Crew").bool("Senior", "r").setTableFunction("lpd2 { true: " + SENIOR + ", rest }");
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
		busy.bool("Busy", "a").setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Senior", "c");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
	}

	/** What somebody observed; null for what nobody did. */
	private static final class Seen {
		Integer[] goal, team, loaded, senior;
		Integer busyAtA2;
	}

	private static Integer[] some(Random random, int count, int states, double known) {
		Integer[] out = new Integer[count];
		for (int i = 0; i < count; i++) {
			out[i] = random.nextDouble() < known ? random.nextInt(states) : null;
		}
		return out;
	}

	private void find(Seen seen) {
		for (int f = 0; f < seen.goal.length; f++) {
			find("Goal", "A", seen.goal[f], "F" + (f + 1));
			find("Team", "C", seen.team[f], "F" + (f + 1));
			find("Loaded", "", seen.loaded[f], "F" + (f + 1));
		}
		for (int c = 0; c < seen.senior.length; c++) {
			find("Senior", "", seen.senior[c], "C" + (c + 1));
		}
		find("Busy", "", seen.busyAtA2, "A2");
	}

	private void find(String node, String letter, Integer value, String entity) {
		if (value != null) {
			find(node, letter.isEmpty() ? String.valueOf(value == 1) : letter + (value + 1), entity);
		}
	}

	/** @return the chances that A1 is busy, that F1 goes to A1, that C1 is senior and that F1 has C1 */
	private static double[] byHand(Truth truth, Seen seen) {
		int flights = seen.goal.length, crews = seen.senior.length;
		int[] sizes = new int[3 * flights + crews];
		Arrays.fill(sizes, 2);
		Arrays.fill(sizes, flights, 2 * flights, crews);
		int[] world = new int[sizes.length];
		double all = 0;
		double[] out = new double[4];
		while (true) {
			int[] goal = Arrays.copyOfRange(world, 0, flights), team = Arrays.copyOfRange(world, flights, 2 * flights);
			boolean[] loaded = new boolean[flights], senior = new boolean[crews];
			double p = 1;
			for (int f = 0; f < flights; f++) {
				loaded[f] = world[2 * flights + f] == 1;
				p *= (goal[f] == 0 ? GOAL_A1 : 1 - GOAL_A1) * (crews == 2 && team[f] == 1 ? 1 - TEAM[0] : TEAM[team[f]]) * (loaded[f] ? LOADED : 1 - LOADED);
				p *= fits(seen.goal[f], goal[f]) * fits(seen.team[f], team[f]) * fits(seen.loaded[f], world[2 * flights + f]);
			}
			for (int c = 0; c < crews; c++) {
				senior[c] = world[3 * flights + c] == 1;
				p *= (senior[c] ? SENIOR : 1 - SENIOR) * fits(seen.senior[c], world[3 * flights + c]);
			}
			if (p > 0) {
				double[] busy = new double[2];
				for (int a = 0; a < 2; a++) {
					busy[a] = truth.chance(new View(goal, a, team, loaded, senior));
				}
				p *= seen.busyAtA2 == null ? 1 : seen.busyAtA2 == 1 ? busy[1] : 1 - busy[1];
				all += p;
				out[0] += p * busy[0];
				out[1] += goal[0] == 0 ? p : 0;
				out[2] += senior[0] ? p : 0;
				out[3] += team[0] == 0 ? p : 0;
			}
			int k = 0;
			while (k < world.length && ++world[k] == sizes[k]) {
				world[k++] = 0;
			}
			if (k == world.length) {
				break;
			}
		}
		for (int i = 0; i < out.length; i++) {
			out[i] /= all;
		}
		return out;
	}

	private static double fits(Integer seen, int state) {
		return seen == null || seen == state ? 1 : 0;
	}

	/** Without a flight, a table gives its last else, whatever its sets would say about nothing. */
	private static Truth withDefault(Truth truth) {
		return view -> view.flights() == 0 ? .2 : truth.chance(view);
	}

	private Result ask() throws Exception {
		return HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(), Arrays.asList(new Question("Busy", "A1"), new Question("Goal", "F1"),
				new Question("Senior", "C1"), new Question("Team", "F1")), new Options());
	}

	private static String text(String script, Seen seen) {
		return script + ", goals " + Arrays.toString(seen.goal) + ", teams " + Arrays.toString(seen.team) + ", loaded " + Arrays.toString(seen.loaded) + ", senior "
				+ Arrays.toString(seen.senior) + ", busy " + seen.busyAtA2;
	}

	private static boolean isLeavingOut(Result result) {
		return result.getWarnings().toString().contains("MEBN left ");
	}

	private void compare(String script, Truth truth, Seen seen, Result result) {
		double[] right = byHand(withDefault(truth), seen);
		String[] states = { "true", "A1", "true", "C1" };
		for (int i = 0; i < right.length; i++) {
			assertEquals(i + ": " + text(script, seen), right[i], result.getAnswers().get(i).getMarginal(states[i]), 1e-5);
		}
	}

	private Seen random(Random random, int round) {
		return random(random, round, 2 + random.nextInt(2));
	}

	private Seen random(Random random, int round, int flights) {
		int crews = 2 + random.nextInt(2);
		Seen seen = new Seen();
		seen.goal = some(random, flights, 2, round % 3 == 0 ? 1 : .4);
		seen.team = some(random, flights, crews, round % 3 == 1 ? 1 : .3);
		seen.loaded = some(random, flights, 2, .4);
		seen.senior = some(random, crews, 2, .3);
		seen.busyAtA2 = random.nextInt(3) == 0 ? random.nextInt(2) : null;
		return seen;
	}

	@Test
	public void theAnswersAreThoseOfASumOverAllWorlds() throws Exception {
		Random random = new Random(41922);
		int unknown = 0;
		for (int round = 0; round < 12; round++) {
			for (Map.Entry<String, Truth> script : answered().entrySet()) {
				Seen seen = random(random, round);
				model(script.getKey(), seen.goal.length, seen.senior.length);
				find(seen);
				Result result = ask();
				assertTrue(text(script.getKey(), seen) + result.getWarnings(), !isLeavingOut(result));
				compare(script.getKey(), script.getValue(), seen, result);
				unknown += Arrays.asList(seen.team).contains(null) ? 1 : 0;
			}
		}
		assertTrue("models with an unknown crew: " + unknown, unknown > 100);
	}

	/** With four flights, the helpers of one flight can have no crew that fits after those of the flights before it had one. */
	@Test
	public void theAnswersWithFourFlightsAreThoseOfASumOverAllWorlds() throws Exception {
		String[] scripts = { lpd2("any { f, c : f = F1 and Senior(c) }"), lpd2("count { f, c : Senior(c) } >= 2"), lpd2(PAIR) };
		for (int i = 0; i < scripts.length; i++) { // only the crew of F1 is known
			Seen seen = new Seen();
			seen.goal = new Integer[4];
			seen.team = new Integer[] { 0, null, null, null };
			seen.loaded = new Integer[4];
			seen.senior = new Integer[i == 0 ? 2 : 3];
			check(scripts[i], answered().get(scripts[i]), seen);
		}
		Random random = new Random(41924);
		int answered = 0;
		for (int round = 0; round < 2; round++) {
			for (Map.Entry<String, Truth> script : answered().entrySet()) {
				Seen seen = random(random, round + 2, 4); // rounds 2 and 3: some crews are unknown
				answered += check(script.getKey(), script.getValue(), seen) ? 1 : 0;
			}
		}
		assertTrue("models that fit: " + answered, answered > 30);
	}

	/** @return false if the model is too large for MEBN, which says so; else the answers have to be right */
	private boolean check(String script, Truth truth, Seen seen) throws Exception {
		model(script, seen.goal.length, seen.senior.length);
		find(seen);
		Result result = ask();
		if (isLeavingOut(result)) {
			return false;
		}
		compare(script, truth, seen, result);
		return true;
	}

	/** The new helpers look the same in worlds with other answers. A wrong answer has to come with a warning. */
	@Test
	public void whatTheHelpersCantSayGetsTheWarning() throws Exception {
		Random random = new Random(41923);
		int refused = 0, answered = 0;
		for (int round = 0; round < 24; round++) {
			for (Map.Entry<String, Truth> script : refused().entrySet()) {
				Seen seen = random(random, round);
				model(script.getKey(), seen.goal.length, seen.senior.length);
				find(seen);
				Result result = ask();
				boolean isOpen = false;
				for (int f = 0; f < seen.goal.length; f++) {
					isOpen |= seen.team[f] == null && (seen.goal[f] == null || seen.goal[f] == 0);
				}
				if (isLeavingOut(result)) {
					refused++;
				} else {
					assertTrue(text(script.getKey(), seen), !isOpen);
					compare(script.getKey(), script.getValue(), seen, result);
					answered++;
				}
			}
		}
		assertTrue(refused + " refused, " + answered + " answered", refused > 40 && answered > 40);
	}

	/** A script that needs the helpers of the flights and those of the crews gets too large with four flights, unless some links are known. */
	@Test
	public void whatIsTooLargeIsLeftOutWithAWarning() throws Exception {
		String script = lpd2(PAIR + " and parent_count >= 1");
		String before = System.getProperty(SSBNTableBudget.MAX_JUNCTION_TREE_CELLS_PROPERTY);
		System.setProperty(SSBNTableBudget.MAX_JUNCTION_TREE_CELLS_PROPERTY, "2000000"); // the test may not depend on the computer's memory
		try {
			for (int flights = 3; flights <= 4; flights++) {
				model(script, flights, 3);
				Result result = ask();
				String warnings = result.getWarnings().toString();
				assertEquals(flights + ": " + warnings, flights == 4, isLeavingOut(result));
				if (flights == 4) {
					assertTrue(warnings, warnings.contains("MEBN left 4 entities out (F1, F2, F3, F4), because nobody knows Goal for them."));
					assertTrue(warnings, warnings.contains("MEBN left 4 entities out (F1, F2, F3, F4), because nobody knows Team for them."));
					assertTrue(warnings, warnings.contains("The answer can be wrong."));
				}
			}
			model(script, 4, 3);
			for (int f = 1; f <= 3; f++) {
				find("Team", "C" + f, "F" + f);
			}
			assertTrue("if some crews are known, it fits", !isLeavingOut(ask()));
		} finally {
			if (before == null) {
				System.clearProperty(SSBNTableBudget.MAX_JUNCTION_TREE_CELLS_PROPERTY);
			} else {
				System.setProperty(SSBNTableBudget.MAX_JUNCTION_TREE_CELLS_PROPERTY, before);
			}
		}
	}
}
