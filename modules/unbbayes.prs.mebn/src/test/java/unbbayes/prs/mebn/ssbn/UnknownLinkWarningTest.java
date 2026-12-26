package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/** What an answer says about links that nobody observed (#4173): which ones counted with every value, and which ones were left out. */
public class UnknownLinkWarningTest extends NumberTestModel {

	private static final String NO_TABLE = "Goal has no table, so each possible value counts with the same chance. That is an assumption. ";
	private static final String ENTER = "If you know more, enter it as a finding.";
	private static final String WRONG = "The answer can be wrong. ";

	private MFragOf busy;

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
		ResidentNode goal = mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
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

	/** What pruning took away doesn't matter to the answer. */
	@Test
	public void aLinkThatTheQuestionDoesNotNeedIsNotNamed() throws Exception {
		flights(null, 2);
		find("Goal", "A1", "F1");
		assertTrue(run("Delay", "F1").getWarnings().isEmpty());
		says("Loaded", "F1");
	}
}
