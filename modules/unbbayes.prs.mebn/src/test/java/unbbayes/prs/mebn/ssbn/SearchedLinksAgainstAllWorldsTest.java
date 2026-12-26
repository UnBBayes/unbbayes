package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.After;
import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * Searched links that nobody knows (#4183), against a sum over all worlds without MEBN. Busy(a) reads the wind at the airport and whether the pilots
 * of its flights are tired: {@code a = Goal(h)} and {@code p = Pilot(h)}, so two flights can lead to the same pilot.
 */
public class SearchedLinksAgainstAllWorldsTest extends NumberTestModel {

	/** What the scripts say: chance of true if there are no flights at the airport, then by the number of tired pilots and of pilots. */
	private enum Script {
		ANY("if any h.p have ( Tired = true ) [ true = .9, false = .1, absurd = 0 ] else [ true = .2, false = .8, absurd = 0 ]",
				"lpd2 case { any { h, p : Tired(p) } -> { true: 0.9, rest }; else -> { true: 0.2, rest } }") {
			double chance(int pilots, int tired, boolean windy) {
				return tired > 0 ? 0.9 : 0.2;
			}
		},
		ALL_WITH_AN_ELSE_INSIDE(
				"if any a have ( Windy = true ) [ if all h.p have ( Tired = true ) [ true = .9, false = .1, absurd = 0 ] else [ true = .4, false = .6, absurd = 0 ] ]"
						+ " else [ true = .2, false = .8, absurd = 0 ]",
				"lpd2 case { Windy(b) -> case { all { h, p : Tired(p) } -> { true: 0.9, rest }; else -> { true: 0.4, rest } }; else -> { true: 0.2, rest } }") {
			double chance(int pilots, int tired, boolean windy) {
				return pilots == 0 ? 0.2 : !windy ? 0.2 : tired == pilots ? 0.9 : 0.4; // without a flight, the last else of the whole script
			}
		},
		HOW_MANY(null, "lpd2 case { count { h, p : Tired(p) } >= 2 -> { true: 0.9, rest }; Windy(b) -> { true: 0.5, rest }; else -> { true: 0.2, rest } }") {
			double chance(int pilots, int tired, boolean windy) {
				return tired >= 2 ? 0.9 : pilots > 0 && windy ? 0.5 : 0.2;
			}
		};

		final String old, lpd2;

		Script(String old, String lpd2) {
			this.old = old;
			this.lpd2 = lpd2;
		}

		abstract double chance(int pilots, int tired, boolean windy);
	}

	private static final double WINDY = 0.3, TIRED = 0.4;
	private static final double[] GOAL = { 0.5, 0.3, 0.2 }, PILOT = { 0.6, 0.4 };

	@After
	public void reset() {
		System.clearProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY);
	}

	private void model(int flights, String script) throws Exception {
		type("Airport", "A1", "A2", "A3");
		type("Person", "P1", "P2");
		String[] names = new String[flights];
		for (int i = 0; i < flights; i++) {
			names[i] = "F" + (i + 1);
		}
		type("Flight", names);
		mfrag("Windy_MFrag", "w:Airport").bool("Windy", "w").setTableFunction("lpd2 { true: 0.3, rest }");
		mfrag("Tired_MFrag", "t:Person").bool("Tired", "t").setTableFunction("lpd2 { true: 0.4, rest }");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g").setTableFunction("lpd2 { A1: 0.5, A2: 0.3, rest }");
		mfrag("Pilot_MFrag", "i:Flight").entity("Pilot", "Person", "i").setTableFunction("lpd2 { P1: 0.6, rest }");
		MFragOf busy = mfrag("Busy_MFrag", "b:Airport", "h:Flight", "p:Person");
		busy.bool("Busy", "b").setTableFunction(script);
		busy.input("Windy", "b");
		busy.input("Tired", "p");
		busy.link("b", "Goal", "h");
		busy.link("p", "Pilot", "h");
	}

	@Test
	public void allScripts() throws Exception {
		Random random = new Random(41831);
		int asked = 0, unknown = 0;
		for (int k = 0; k < 72; k++) {
			Script script = Script.values()[k % 3];
			boolean old = script.old != null && k % 2 == 0;
			int flights = 1 + random.nextInt(3);
			clear();
			model(flights, old ? script.old.replace("any a have", "any b have") : script.lpd2);
			Integer[] goal = new Integer[flights], pilot = new Integer[flights], windy = new Integer[3], tired = new Integer[2], busy = new Integer[3];
			for (int f = 0; f < flights; f++) {
				if (random.nextInt(3) == 0) {
					find("Goal", "A" + (1 + (goal[f] = random.nextInt(3))), "F" + (f + 1));
				} else {
					unknown++;
				}
				if (random.nextInt(2) == 0) {
					find("Pilot", "P" + (1 + (pilot[f] = random.nextInt(2))), "F" + (f + 1));
				}
			}
			for (int a = 0; a < 3; a++) {
				if (random.nextInt(4) == 0) {
					find("Windy", String.valueOf((windy[a] = random.nextInt(2)) == 1), "A" + (a + 1));
				}
				if (a > 0 && random.nextInt(3) == 0) {
					find("Busy", String.valueOf((busy[a] = random.nextInt(2)) == 1), "A" + (a + 1));
				}
			}
			for (int p = 0; p < 2; p++) {
				if (random.nextInt(4) == 0) {
					find("Tired", String.valueOf((tired[p] = random.nextInt(2)) == 1), "P" + (p + 1));
				}
			}
			double[] right = byHand(script, flights, goal, pilot, windy, tired, busy);
			for (boolean prune : new boolean[] { true, false }) {
				Result result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(),
						Arrays.asList(new Question("Busy", "A1"), new Question("Goal", "F1"), new Question("Tired", "P1")), new Options().prune(prune));
				String what = script + (old ? " old" : " lpd2") + ", prune " + prune + ", goals " + Arrays.toString(goal) + ", pilots " + Arrays.toString(pilot) + ", busy "
						+ Arrays.toString(busy) + ", windy " + Arrays.toString(windy) + ", tired " + Arrays.toString(tired);
				assertEquals(what, right[0], result.getAnswers().get(0).getMarginal("true"), 1e-5);
				assertEquals(what, right[1], result.getAnswers().get(1).getMarginal("A1"), 1e-5);
				assertEquals(what, right[2], result.getAnswers().get(2).getMarginal("true"), 1e-5);
				assertTrue(result.getWarnings().toString(), !result.getWarnings().toString().contains("MEBN left "));
				asked += 3;
			}
		}
		assertTrue(asked + " answers, " + unknown + " unknown goals", asked == 432 && unknown > 60);
	}

	/** @return the chances that A1 is busy, that F1 goes to A1, and that P1 is tired */
	private static double[] byHand(Script script, int flights, Integer[] goal, Integer[] pilot, Integer[] windy, Integer[] tired, Integer[] busy) {
		double all = 0;
		double[] out = new double[3];
		int[] g = new int[flights], q = new int[flights];
		for (int world = 0; world < Math.pow(6, flights) * 32; world++) {
			int left = world;
			double p = 1;
			for (int f = 0; f < flights; f++) {
				g[f] = left % 3;
				left /= 3;
				q[f] = left % 2;
				left /= 2;
				p *= GOAL[g[f]] * PILOT[q[f]] * (goal[f] == null || goal[f] == g[f] ? 1 : 0) * (pilot[f] == null || pilot[f] == q[f] ? 1 : 0);
			}
			boolean[] w = new boolean[3], t = new boolean[2];
			for (int i = 0; i < 5; i++) {
				boolean on = (left >> i & 1) == 1;
				Integer known = i < 3 ? windy[i] : tired[i - 3];
				p *= (on ? i < 3 ? WINDY : TIRED : i < 3 ? 1 - WINDY : 1 - TIRED) * (known == null || known == (on ? 1 : 0) ? 1 : 0);
				if (i < 3) {
					w[i] = on;
				} else {
					t[i - 3] = on;
				}
			}
			double first = 0;
			for (int a = 0; a < 3; a++) {
				boolean[] there = new boolean[2];
				for (int f = 0; f < flights; f++) {
					there[q[f]] |= g[f] == a;
				}
				int pilots = (there[0] ? 1 : 0) + (there[1] ? 1 : 0), tiredOnes = (there[0] && t[0] ? 1 : 0) + (there[1] && t[1] ? 1 : 0);
				double chance = script.chance(pilots, tiredOnes, w[a]);
				if (a == 0) {
					first = chance;
				}
				p *= busy[a] == null ? 1 : busy[a] == 1 ? chance : 1 - chance;
			}
			all += p;
			out[0] += p * first;
			out[1] += g[0] == 0 ? p : 0;
			out[2] += t[0] ? p : 0;
		}
		for (int i = 0; i < 3; i++) {
			out[i] /= all;
		}
		return out;
	}
}
