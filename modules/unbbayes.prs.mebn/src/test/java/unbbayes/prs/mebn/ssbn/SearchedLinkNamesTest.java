package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * A search that finds the same parent under different names (#4183): the wind at A2 is that at a flight's alternative {@code b}, and also that at its
 * goal {@code a} if the flight goes there. The script treats the two names differently.
 */
public class SearchedLinkNamesTest extends NumberTestModel {

	private static final String LPD2 = "lpd2 case { any { a : Windy(a) } -> { true: 0.9, rest }; any { b : Windy(b) } -> { true: 0.5, rest }; else -> { true: 0.1, rest } }";
	private static final String OLD = "if any a have ( Windy = true ) [ true = 0.9, false = 0.1, absurd = 0 ] else if any b have ( Windy = true ) [ true = 0.5, false = 0.5, absurd = 0 ]"
			+ " else [ true = 0.1, false = 0.9, absurd = 0 ]";

	private void model(String script, int flights) throws Exception {
		clear();
		type("Airport", "A1", "A2");
		type("City", "C1", "C2");
		type("Flight", flights == 1 ? new String[] { "F1" } : new String[] { "F1", "F2" });
		mfrag("Windy_MFrag", "p:Airport").bool("Windy", "p").setTableFunction("lpd2 { true: 0.3, rest }");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g").setTableFunction("lpd2 { A1: 0.6, rest }");
		mfrag("Alt_MFrag", "l:Flight").entity("Alt", "Airport", "l").setTableFunction("lpd2 { A1: 0.2, rest }");
		mfrag("Home_MFrag", "h:Flight").entity("Home", "City", "h").setTableFunction("lpd2 { C1: 0.7, rest }");
		MFragOf port = mfrag("Port_MFrag", "x:City", "f:Flight", "a:Airport", "b:Airport");
		port.bool("Port", "x").setTableFunction(script);
		port.input("Windy", "a");
		port.input("Windy", "b");
		port.link("x", "Home", "f");
		port.link("a", "Goal", "f");
		port.link("b", "Alt", "f");
	}

	@Test
	public void theNamesOfAParentBelongToTheLinks() throws Exception {
		for (String script : new String[] { LPD2, OLD }) {
			model(script, 1);
			find("Windy", "false", "A1");
			find("Windy", "true", "A2");
			find("Alt", "A2", "F1");
			find("Home", "C1", "F1");
			assertEquals(0.6 * 0.5 + 0.4 * 0.9, run("Port", "C1").getAnswers().get(0).getMarginal("true"), 1e-6);
		}
	}

	/** Everything is known, and only the findings change between two questions. The old language keeps tables from one question to the next. */
	@Test
	public void theNamesCanChangeBetweenTwoQuestions() throws Exception {
		for (String script : new String[] { LPD2, OLD }) {
			model(script, 1);
			for (int goal : new int[] { 1, 2, 1 }) {
				forget();
				find("Windy", "false", "A1");
				find("Windy", "true", "A2");
				find("Goal", "A" + goal, "F1");
				find("Alt", "A" + (3 - goal), "F1");
				find("Home", "C1", "F1");
				assertEquals(goal == 2 ? 0.9 : 0.5, run("Port", "C1").getAnswers().get(0).getMarginal("true"), 1e-6);
			}
		}
	}

	/** F1 is at C1 for sure, so it makes no difference whether F2 is there too. Its home isn't asked for, and there is no message about it. */
	@Test
	public void aLinkThatCannotChangeAnythingStaysOut() throws Exception {
		model(LPD2, 2);
		find("Home", "C1", "F1");
		for (int f = 1; f <= 2; f++) {
			find("Goal", "A1", "F" + f);
			find("Alt", "A1", "F" + f);
		}
		Result result = run("Port", "C1");
		assertEquals(0.3 * 0.9 + 0.7 * 0.1, result.getAnswers().get(0).getMarginal("true"), 1e-6);
		assertEquals(2, result.getSsbnNodes());
		assertEquals(0, result.getHelperNodes());
		assertEquals("[]", result.getWarnings().toString());
	}

	@Test
	public void likeASumOverAllWorlds() throws Exception {
		Random random = new Random(41971);
		String[][] entities = { { "A1", "A2" }, { "A1", "A2" }, { "C1", "C2" } };
		String[] nodes = { "Goal", "Alt", "Home" };
		double[] first = { 0.6, 0.2, 0.7 };
		for (int k = 0; k < 60; k++) {
			int flights = 1 + k / 2 % 2;
			model(k % 2 == 0 ? OLD : LPD2, flights);
			Integer[] known = new Integer[2 + 3 * flights + 1]; // the wind at A1 and A2, three links of each flight, Port(C2); 0 is the first state
			for (int a = 0; a < 2; a++) {
				if (random.nextInt(4) == 0) {
					find("Windy", (known[a] = random.nextInt(2)) == 0 ? "true" : "false", "A" + (a + 1));
				}
			}
			for (int i = 0; i < 3 * flights; i++) {
				if (random.nextInt(3) == 0) {
					find(nodes[i % 3], entities[i % 3][known[2 + i] = random.nextInt(2)], "F" + (i / 3 + 1));
				}
			}
			int last = known.length - 1;
			if (random.nextInt(3) == 0) {
				find("Port", (known[last] = random.nextInt(2)) == 0 ? "true" : "false", "C2");
			}
			double all = 0, port = 0, goal = 0, windy = 0;
			for (int world = 0; world < 1 << last; world++) {
				double p = 1;
				for (int i = 0; i < last; i++) {
					int is = world >> i & 1;
					double chance = i < 2 ? 0.3 : first[(i - 2) % 3];
					p *= known[i] != null && known[i] != is ? 0 : is == 0 ? chance : 1 - chance;
				}
				double[] chance = new double[2];
				for (int city = 0; city < 2; city++) {
					boolean a = false, b = false;
					for (int f = 0; f < flights; f++) {
						if ((world >> 4 + 3 * f & 1) == city) {
							a |= (world >> (world >> 2 + 3 * f & 1) & 1) == 0;
							b |= (world >> (world >> 3 + 3 * f & 1) & 1) == 0;
						}
					}
					chance[city] = a ? 0.9 : b ? 0.5 : 0.1;
				}
				p *= known[last] == null ? 1 : known[last] == 0 ? chance[1] : 1 - chance[1];
				all += p;
				port += p * chance[0];
				goal += (world >> 2 & 1) == 0 ? p : 0;
				windy += (world >> 1 & 1) == 0 ? p : 0;
			}
			for (boolean prune : new boolean[] { true, false }) {
				Result result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(),
						Arrays.asList(new Question("Port", "C1"), new Question("Goal", "F1"), new Question("Windy", "A2")), new Options().prune(prune));
				String what = k + ", prune " + prune + ", " + Arrays.toString(known);
				assertEquals(what, port / all, result.getAnswers().get(0).getMarginal("true"), 1e-5);
				assertEquals(what, goal / all, result.getAnswers().get(1).getMarginal("A1"), 1e-5);
				assertEquals(what, windy / all, result.getAnswers().get(2).getMarginal("true"), 1e-5);
				assertFalse(what, result.getWarnings().toString().contains("MEBN left "));
			}
		}
	}
}
