package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/** What an answer says about links that nobody observed (#4173): which ones counted with every value, and which ones were left out. */
public class UnknownLinkWarningTest extends NumberTestModel {

	private static final String NO_TABLE = "Goal has no table, so each possible value counts with the same chance. That is an assumption. ";
	private static final String ENTER = "If you know more, enter it as a finding.";
	private static final String WRONG = "The answer can be wrong. ";

	private MFragOf busy, goalMFrag;
	private ResidentNode goal;

	/** Delay(f) reads the wind at its airport, and Busy(a) the loads of its flights: the flights are searched. */
	private void flights(String goalTable, int flights) throws Exception {
		String[] names = new String[flights];
		for (int i = 0; i < flights; i++) {
			names[i] = "F" + (i + 1);
		}
		type("Airport", "A1", "A2");
		type("Flight", names);
		mfrag("Airport_MFrag", "p:Airport").bool("Windy", "p").setTableFunction("lpd2 { true: 0.3, rest }");
		mfrag("Load_MFrag", "l:Flight").bool("Loaded", "l").setTableFunction("lpd2 { true: 0.5, rest }");
		goalMFrag = mfrag("Goal_MFrag", "g:Flight");
		goal = goalMFrag.entity("Goal", "Airport", "g");
		if (goalTable != null) {
			goal.setTableFunction(goalTable);
		}
		MFragOf flight = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		flight.bool("Delay", "f").setTableFunction("lpd2 case { any { a : Windy(a) } -> { true: 0.8, rest }; else -> { true: 0.1, rest } }");
		flight.input("Windy", "a");
		flight.link("a", "Goal", "f");
		busy = mfrag("Busy_MFrag", "b:Airport", "h:Flight");
		busy.bool("Busy", "b").setTableFunction("lpd2 case { any { h : Loaded(h) } -> { true: 0.9, rest }; else -> { true: 0.2, rest } }");
		busy.input("Loaded", "h");
		busy.link("b", "Goal", "h");
	}

	private void says(String node, String argument, String... warnings) throws Exception {
		Result result = run(node, argument);
		assertEquals(Arrays.asList(warnings), result.getWarnings());
	}

	@Test
	public void aLinkThatCounted() throws Exception {
		flights(null, 2);
		says("Delay", "F1", "Nobody knows Goal(F1), so every possible value counted.\n" + NO_TABLE + ENTER);
		find("Goal", "A1", "F1");
		says("Delay", "F1");
	}

	@Test
	public void aTableForTheLinkIsNoAssumption() throws Exception {
		flights("lpd2 { A1: 0.9, rest }", 1);
		says("Delay", "F1", "Nobody knows Goal(F1), so every possible value counted.\n" + ENTER);
	}

	@Test
	public void searchedLinksAreLeftOut() throws Exception {
		flights(null, 7);
		says("Busy", "A1", "MEBN left 7 entities out (F1, F2, F3, F4, F5, …), because nobody knows Goal for them.\n" + WRONG + ENTER);
		for (int i = 1; i < 7; i++) {
			find("Goal", "A" + (1 + i % 2), "F" + i);
		}
		says("Busy", "A1", "MEBN left something out, because nobody knows Goal(F7).\n" + WRONG + ENTER);
		find("Goal", "A2", "F7");
		says("Busy", "A1");
	}

	/** Another condition can leave a flight out for sure. If nobody knows whether it does, the message stays. */
	@Test
	public void aLinkThatAnotherConditionRulesOutIsNotNamed() throws Exception {
		flights(null, 1);
		mfrag("Cancelled_MFrag", "c:Flight").bool("Cancelled", "c").setTableFunction("lpd2 { true: 0.1, rest }");
		busy.condition(busy.not(busy.isTrue("Cancelled", "h")));
		String left = "MEBN left something out, because nobody knows Goal(F1).\n" + WRONG + ENTER;
		says("Busy", "A1", left);
		find("Cancelled", "false", "F1");
		says("Busy", "A1", left);
		clear();
		flights(null, 1);
		mfrag("Cancelled_MFrag", "c:Flight").bool("Cancelled", "c").setTableFunction("lpd2 { true: 0.1, rest }");
		busy.condition(busy.not(busy.isTrue("Cancelled", "h")));
		find("Cancelled", "true", "F1");
		says("Busy", "A1");
	}

	/** Many nodes with the same kind of link give one message of each kind. */
	@Test
	public void oneMessageForAllNodes() throws Exception {
		flights(null, 3);
		for (int i = 1; i <= 3; i++) {
			find("Delay", "true", "F" + i);
		}
		List<String> warnings = run("Windy", "A1").getWarnings();
		assertEquals(Collections.singletonList("Nobody knows Goal for 3 entities (F1, F2, F3), so every possible value counted.\n" + NO_TABLE + ENTER), warnings);
	}

	/** Without the arc from F1, pruning takes the observed Busy(A1) away, though it says something about F1. */
	@Test
	public void anObservedNodeThatWasPrunedStillWarns() throws Exception {
		flights("lpd2 { A1: 0.6, rest }", 1);
		find("Busy", "true", "A1");
		String left = "MEBN left something out, because nobody knows Goal(F1).\n" + WRONG + ENTER;
		says("Goal", "F1", left);
		says("Loaded", "F1", left);
		find("Goal", "A2", "F1");
		says("Loaded", "F1");
	}

	/** The network has Holiday(F1) and the observed Busy(A1), but not Goal(F1) between them. */
	@Test
	public void aCauseOfALinkThatIsNotInTheNetworkWarns() throws Exception {
		flights(null, 1);
		mfrag("Holiday_MFrag", "c:Flight").bool("Holiday", "c").setTableFunction("lpd2 { true: 0.5, rest }");
		mfrag("Other_MFrag", "o:Flight").bool("Other", "o").setTableFunction("lpd2 { true: 0.5, rest }");
		goalMFrag.input("Holiday", "g");
		goal.setTableFunction("lpd2 case { Holiday(g) -> { A1: 0.9, rest }; else -> { A1: 0.3, rest } }");
		find("Busy", "true", "A1");
		says("Holiday", "F1", "MEBN left something out, because nobody knows Goal(F1).\n" + WRONG + ENTER);
		says("Other", "F1");
	}

	/** Compares with all worlds of the model: an answer that is wrong has to say so. */
	@Test
	public void noAnswerIsWrongWithoutAWarning() throws Exception {
		Random random = new Random(4183);
		int right = 0, wrong = 0, needless = 0;
		for (int k = 0; k < 60; k++) {
			clear();
			int flights = 1 + random.nextInt(2);
			flights("lpd2 { A1: 0.6, rest }", flights);
			String[] names = { "Windy A1", "Windy A2", "Busy A1", "Busy A2", "Loaded F1", "Goal F1", "Delay F1", "Loaded F2", "Goal F2", "Delay F2" };
			int nodes = 4 + 3 * flights;
			Integer[] known = new Integer[nodes];
			for (int i = 0; i < nodes; i++) {
				if (random.nextInt(3) == 0) {
					known[i] = random.nextInt(2);
					find(names[i].substring(0, names[i].indexOf(' ')), state(names[i], known[i]), names[i].substring(names[i].indexOf(' ') + 1));
				}
			}
			double[] first = byHand(flights, known);
			for (int i = 0; i < nodes; i++) {
				if (known[i] != null) {
					continue;
				}
				String[] asked = names[i].split(" ");
				Result result = run(asked[0], asked[1]);
				boolean warned = result.getWarnings().toString().contains("MEBN left ");
				if (Math.abs(first[i] - result.getAnswers().get(0).getMarginal(state(names[i], 1))) < 1e-5) {
					right++;
					needless += warned ? 1 : 0;
				} else {
					wrong++;
					assertTrue(names[i] + " with " + Arrays.toString(known) + ": " + result.getWarnings(), warned);
				}
			}
		}
		System.out.println("LEFT OUT>> " + right + " right, " + needless + " of them with a warning; " + wrong + " wrong, all with a warning");
		assertTrue(right + " right, " + wrong + " wrong", right > 100 && wrong > 50);
	}

	/** 1 stands for true, and for the airport A1. */
	private static String state(String node, int value) {
		return node.startsWith("Goal") ? value == 1 ? "A1" : "A2" : String.valueOf(value == 1);
	}

	/** @return how likely 1 is for each node: the wind and the traffic at A1 and A2, then load, goal and delay of each flight */
	private static double[] byHand(int flights, Integer[] known) {
		int nodes = known.length;
		double all = 0;
		double[] out = new double[nodes];
		for (int world = 0; world < 1 << nodes; world++) {
			int[] v = new int[nodes];
			for (int i = 0; i < nodes; i++) {
				v[i] = world >> i & 1;
			}
			double p = 1;
			for (int airport = 0; airport < 2; airport++) {
				boolean loaded = false;
				for (int f = 0; f < flights; f++) {
					loaded |= v[4 + 3 * f] == 1 && v[5 + 3 * f] == 1 - airport;
				}
				p *= chance(0.3, v[airport]) * chance(loaded ? 0.9 : 0.2, v[2 + airport]);
			}
			for (int f = 0; f < flights; f++) {
				int goal = v[5 + 3 * f];
				p *= chance(0.5, v[4 + 3 * f]) * chance(0.6, goal) * chance(v[1 - goal] == 1 ? 0.8 : 0.1, v[6 + 3 * f]);
			}
			for (int i = 0; i < nodes; i++) {
				p *= known[i] == null || known[i] == v[i] ? 1 : 0;
			}
			all += p;
			for (int i = 0; i < nodes; i++) {
				out[i] += p * v[i];
			}
		}
		for (int i = 0; i < nodes; i++) {
			out[i] /= all;
		}
		return out;
	}

	private static double chance(double one, int value) {
		return value == 1 ? one : 1 - one;
	}

	/** What pruning took away doesn't matter to the answer. */
	@Test
	public void aLinkThatTheQuestionDoesNotNeedIsNotNamed() throws Exception {
		flights(null, 2);
		find("Goal", "A1", "F1");
		assertTrue(run("Delay", "F1").getWarnings().isEmpty());
		says("Loaded", "F1");
	}
}
