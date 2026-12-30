package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;

/**
 * Within one condition a parent's name stands for one and the same parent (#4405). {@code C(s0, s1)} reads {@code T} twice for the one
 * entity of type X, through {@code T(s, x)} and {@code T(t, x)}.
 */
public class SameParentTwiceTest extends NumberTestModel {

	private static final String[] AB = { "a", "b" };

	/** @return C, with the parents T(s, x) and T(t, x), and with U(s, x) and U(t, x) if asked for */
	private ResidentNode model(boolean twoU) throws Exception {
		clear();
		type("S", "s0", "s1");
		type("X", "x0");
		for (String parent : new String[] { "T", "U" }) {
			mfrag(parent + "Frag", "s:S", "x:X").states(parent, Arrays.asList(AB), "s", "x").setTableFunction("[ a = .5, b = .5 ]");
		}
		MFragOf c = mfrag("CFrag", "s:S", "t:S", "x:X");
		ResidentNode node = c.states("C", Arrays.asList("yes", "no"), "s", "t");
		c.input("T", "s", "x");
		c.input("T", "t", "x");
		c.input("U", "s", "x");
		if (twoU) {
			c.input("U", "t", "x");
		}
		return node;
	}

	private float yes(ResidentNode node, String table, String... states) throws Exception {
		return yesFor(node, table, "s1", states);
	}

	/** @return the probability of yes for C(s0, second) */
	private float yesFor(ResidentNode node, String table, String second, String... states) throws Exception {
		node.setTableFunction(table);
		forget();
		find("T", states[0], "s0", "x0");
		find("T", states[1], "s1", "x0");
		find("U", states[2], "s0", "x0");
		if (states.length > 3) {
			find("U", states[3], "s1", "x0");
		}
		Answer answer = ask("C", "s0", second);
		return (float) answer.getMarginals()[answer.getStates().indexOf("yes")];
	}

	@Test
	public void aConditionThatNoParentMeetsIsFalse() throws Exception {
		String table = "if any x have ( T = a & T = b ) [ yes = .9, no = .1 ] else [ yes = .1, no = .9 ]";
		assertEquals(.1f, yes(model(false), table, "a", "b", "a"), 1e-6f);
		assertEquals(.1f, yes(model(false), table, "b", "a", "a"), 1e-6f);
	}

	@Test
	public void eachParentIsCountedOnce() throws Exception {
		String table = "if any x have ( T = a | T = b ) [ yes = CARDINALITY(x) / 4, no = 1 - CARDINALITY(x) / 4 ] else [ yes = 0, no = 1 ]";
		assertEquals(.5f, yes(model(false), table, "a", "a", "a"), 1e-6f);
	}

	/** For C(s0, s0), T(s, x) and T(t, x) are two names of one parent, and so are those of U: one match (#4725). */
	@Test
	public void oneParentWithTwoNamesIsOneMatch() throws Exception {
		String table = "if any x have ( T = a & U = b ) [ yes = CARDINALITY(x) / 4, no = 1 - CARDINALITY(x) / 4 ] else [ yes = 0, no = 1 ]";
		for (boolean twoU : new boolean[] { false, true }) {
			assertEquals(.25f, yesFor(model(twoU), table, "s0", "a", "b", "b"), 1e-6f);
		}
		String one = "if any x have ( T = a ) [ yes = CARDINALITY(x) / 4, no = 1 - CARDINALITY(x) / 4 ] else [ yes = 0, no = 1 ]";
		assertEquals(.25f, yesFor(model(false), one, "s0", "a", "b", "b"), 1e-6f);
	}

	/** The new table language counts them once too. */
	@Test
	public void theNewLanguageCountsOneParentOnce() throws Exception {
		for (String condition : new String[] { "T(s, x) = a", "T(s, x) = a or T(t, x) = a" }) {
			String table = "lpd2 case { count { x : " + condition + " } = 1 -> yes; else -> no }";
			assertEquals(condition, 1f, yesFor(model(false), table, "s0", "a", "b", "b"), 1e-6f);
		}
	}

	/** U is there once, so it goes with each T. */
	@Test
	public void aParentThatIsThereOnceGoesWithEach() throws Exception {
		String table = "if any x have ( T = a & U = b ) [ yes = CARDINALITY(x) / 4, no = 1 - CARDINALITY(x) / 4 ] else [ yes = 0, no = 1 ]";
		assertEquals(.25f, yes(model(false), table, "a", "b", "b"), 1e-6f);
		assertEquals(.5f, yes(model(false), table, "a", "a", "b"), 1e-6f);
	}

	@Test
	public void twoParentsThatAreBothThereTwiceAreRefused() throws Exception {
		String table = "if any x have ( T = a & U = b ) [ yes = 1, no = 0 ] else [ yes = 0, no = 1 ]";
		try {
			yes(model(true), table, "a", "b", "b", "a");
			fail("nothing says which U goes with which T");
		} catch (Exception e) {
			assertTrue(e.getMessage(), e.getMessage().contains("T and U are both a parent twice"));
		}
	}

	/** The new table language names the parent with its arguments, as the message says. */
	@Test
	public void argumentsSayWhichParent() throws Exception {
		String table = "lpd2 case { any { x : T(s, x) = a and U(t, x) = b } -> yes; else -> no }";
		assertEquals(1f, yes(model(true), table, "a", "b", "a", "b"), 1e-6f);
		assertEquals(0f, yes(model(true), table, "a", "b", "b", "a"), 1e-6f);
	}

	/** Random conditions against the same sums done here, without MEBN, with counting chains off and on. */
	@Test
	public void randomConditionsAreThoseOfASumWithoutMebn() throws Exception {
		List<Long> seeds = new ArrayList<Long>(Arrays.asList(23518L, 23970L));
		for (long seed = 1; seed <= 150; seed++) {
			seeds.add(seed);
		}
		for (String chains : new String[] { "off", "always" }) {
			System.setProperty(CountingChains.MODE_PROPERTY, chains);
			try {
				for (long seed : seeds) {
					random(seed, chains, false);
					random(seed, chains, true);
				}
			} finally {
				System.clearProperty(CountingChains.MODE_PROPERTY);
			}
		}
	}

	/** With U twice, only C(s0, s0) is asked: for C(s0, s1) nothing says which U goes with which T. */
	private void random(long seed, String chains, boolean twoU) throws Exception {
		Random random = new Random(seed);
		clear();
		type("S", "s0", "s1");
		int entities = 1 + random.nextInt(3);
		String[] names = new String[entities];
		for (int i = 0; i < entities; i++) {
			names[i] = "x" + i;
		}
		type("X", names);
		for (String parent : new String[] { "T", "U" }) {
			mfrag(parent + "Frag", "s:S", "x:X").states(parent, Arrays.asList(AB), "s", "x").setTableFunction("[ a = .5, b = .5 ]");
		}
		MFragOf c = mfrag("CFrag", "s:S", "t:S", "x:X");
		ResidentNode node = c.states("C", Arrays.asList("yes", "no"), "s", "t");
		c.input("T", "s", "x");
		c.input("T", "t", "x");
		c.input("U", "s", "x");
		if (twoU) {
			c.input("U", "t", "x");
		}

		// the states of T(s0, x), T(s1, x) and U(s0, x), for each x
		String[][] states = new String[entities][3];
		for (int i = 0; i < entities; i++) {
			for (int j = 0; j < 3; j++) {
				states[i][j] = AB[random.nextInt(2)];
			}
			find("T", states[i][0], "s0", names[i]);
			find("T", states[i][1], "s1", names[i]);
			find("U", states[i][2], "s0", names[i]);
			if (twoU) {
				find("U", states[i][2], "s1", names[i]);
			}
		}

		Clause outer = new Clause(random);
		Clause inner = new Clause(random);
		String table = "if " + outer.text() + " [ if " + inner.text() + " [ yes = CARDINALITY(x) / 10, no = 1 - CARDINALITY(x) / 10 ]"
				+ " else [ yes = .9, no = .1 ] ] else if " + inner.text() + " [ yes = .7, no = .3 ] else [ yes = .05, no = .95 ]";
		node.setTableFunction(table);

		double expected = outer.holds(states) ? (inner.holds(states) ? inner.matches(states) / 10.0 : .9) : (inner.holds(states) ? .7 : .05);
		// C(s0, s0) reads T(s0, x) under both names
		String[][] same = new String[entities][];
		for (int i = 0; i < entities; i++) {
			same[i] = new String[] { states[i][0], states[i][0], states[i][2] };
		}
		double once = outer.holds(same) ? (inner.holds(same) ? inner.once(same) / 10.0 : .9) : (inner.holds(same) ? .7 : .05);
		Answer twice = ask("C", "s0", "s0");
		assertEquals("seed " + seed + " C(s0, s0), chains " + chains + ": " + table + " " + Arrays.deepToString(states), once,
				twice.getMarginals()[twice.getStates().indexOf("yes")], 1e-5);
		if (!twoU) {
			Answer answer = ask("C", "s0", "s1");
			assertEquals("seed " + seed + ", chains " + chains + ": " + table + " " + Arrays.deepToString(states), expected,
					answer.getMarginals()[answer.getStates().indexOf("yes")], 1e-5);
		}
	}

	/** {@code any x} or {@code all x} and a condition on T and U. */
	private static final class Clause {
		private final boolean any;
		private final Condition condition;

		Clause(Random random) {
			any = random.nextBoolean();
			condition = new Condition(random, 2);
		}

		String text() {
			return (any ? "any" : "all") + " x have ( " + condition.text + " )";
		}

		/** @return for how many ways to take, for one x, one parent for each name the condition reads */
		int matches(String[][] states) {
			int matches = 0;
			for (boolean each : all(states)) {
				matches += each ? 1 : 0;
			}
			return matches;
		}

		/** @return for how many x the condition holds, where each x has one T */
		int once(String[][] states) {
			int matches = 0;
			for (String[] x : states) {
				matches += condition.test(x[0], x[2]) ? 1 : 0;
			}
			return matches;
		}

		boolean holds(String[][] states) {
			return any ? matches(states) > 0 : matches(states) == all(states).size();
		}

		private List<Boolean> all(String[][] states) {
			List<Boolean> out = new ArrayList<Boolean>();
			for (String[] x : states) {
				for (int t = 0; t < (condition.text.contains("T") ? 2 : 1); t++) {
					out.add(condition.test(x[t], x[2]));
				}
			}
			return out;
		}
	}

	/** A comparison of T or U with a state, or {@code ~}, {@code &} and {@code |} of such. */
	private static final class Condition {
		private final String text;
		private final char operator;
		private final Condition left;
		private final Condition right;

		Condition(Random random, int depth) {
			operator = depth == 0 ? '=' : "==~&&||".charAt(random.nextInt(7));
			if (operator == '=') {
				left = right = null;
				text = (random.nextInt(3) == 0 ? "U" : "T") + " = " + AB[random.nextInt(2)];
			} else {
				left = new Condition(random, depth - 1);
				right = operator == '~' ? null : new Condition(random, depth - 1);
				text = operator == '~' ? "~( " + left.text + " )" : "( " + left.text + " " + operator + " " + right.text + " )";
			}
		}

		boolean test(String t, String u) {
			switch (operator) {
			case '~':
				return !left.test(t, u);
			case '&':
				return left.test(t, u) && right.test(t, u);
			case '|':
				return left.test(t, u) || right.test(t, u);
			default:
				return (text.startsWith("T") ? t : u).equals(text.substring(4));
			}
		}
	}

}
