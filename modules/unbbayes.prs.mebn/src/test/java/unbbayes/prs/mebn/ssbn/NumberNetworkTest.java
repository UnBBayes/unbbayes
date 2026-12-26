package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.apache.commons.math3.special.Erf;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;


/** Questions to small models with numbers (#2595, part C). What must come out is worked out in each test, from the normal distribution. */
public class NumberNetworkTest extends NumberTestModel {

	/** @return the probability of a value below x */
	private static double normal(double mean, double sd, double x) {
		return .5 * Erf.erfc((mean - x) / sd / Math.sqrt(2));
	}

	private String refusal(ErrorCode code, String node, String... arguments) throws Exception {
		try {
			ask(node, arguments);
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), code, e.getCode());
			return e.getMessage();
		}
		fail("it answers");
		return null;
	}

	// ---- the model of the design note: a room, its sensors and an alarm

	private void room(String alarm, int sensors) throws Exception {
		String[] names = new String[sensors];
		for (int i = 0; i < sensors; i++) {
			names[i] = "S" + (i + 1);
		}
		type("Sensor", names);
		type("Room", "R1");
		mfrag("Room_MFrag", "r:Room").number("Room_heat", "Real", "r").setTableFunction("lpd2 normal(20, 5)");
		MFragOf sensor = mfrag("Sensor_MFrag", "s:Sensor", "x:Room");
		sensor.number("Reading", "Real", "s", "x").setTableFunction("lpd2 normal(mean: Room_heat(x), sd: 1)");
		sensor.input("Room_heat", "x");
		MFragOf alarms = mfrag("Alarm_MFrag", "y:Room", "t:Sensor");
		alarms.bool("Alarm", "y").setTableFunction(alarm);
		alarms.input("Reading", "t", "y");
		alarms.input("Room_heat", "y");
	}

	@Test
	public void anObservedNumberIsItsValue() throws Exception {
		room("lpd2 case { Room_heat(y) > 25 -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }", 2);
		find("Reading", "28", "S1", "R1");
		Answer heat = ask("Room_heat", "R1");
		double mean = (20 / 25. + 28) / (1 / 25. + 1);
		double sd = Math.sqrt(1 / (1 / 25. + 1));
		assertEquals(mean, heat.getAverage(), .1);
		assertEquals(mean - 1.645 * sd, heat.getNineOfTen()[0], .3);
		assertEquals("approximate", heat.getLabel());
		assertEquals("Reading(S1, R1) uses the value of Room_heat(R1)", heat.getLabelReason());
		assertEquals(1 - normal(mean, sd, 25), ask("Alarm", "R1").getMarginal("true"), .01);
		Answer reading = ask("Reading", "S1", "R1");
		assertEquals(28, reading.getAverage(), 0);
		assertArrayEquals(new double[] { 28, 28 }, reading.getNineOfTen(), 0);
		double all = 0;
		for (double each : reading.getMarginals()) {
			all += each;
		}
		assertEquals("one step has it", 1, all, 0);
		String json = run("Room_heat", "R1").toJson();
		assertTrue(json, json.contains("\"label\":\"approximate\",\"labelReason\":\"Reading(S1, R1) uses the value of Room_heat(R1)\",\"average\":27."));
	}

	@Test
	public void aNumberThatIsOnlyComparedGivesAnExactAnswer() throws Exception {
		room("lpd2 case { Room_heat(y) > 30 -> { true: 0.9, false: 0.1 }; Room_heat(y) >= 22 -> { true: 0.5, rest }; else -> { true: 0.01, false: 0.99 } }", 2);
		double above30 = 1 - normal(20, 5, 30);
		double above22 = 1 - normal(20, 5, 22);
		Answer answer = ask("Alarm", "R1");
		assertEquals(.9 * above30 + .5 * (above22 - above30) + .01 * (1 - above22), answer.getMarginal("true"), 1e-6);
		assertEquals("exact", answer.getLabel());
		assertNull(answer.getLabelReason());
		assertNull(answer.getAverage());
		assertEquals("the alarm, the heat and the two readings that its table could read", 4, run("Alarm", "R1").getSsbnNodes());
		assertEquals(1, run("Alarm", "R1").getHelperNodes());
	}

	/** The new network needs no steps for ten observed sensors, though the core alone would need 2 x 32^10 cells. */
	@Test
	public void tenObservedSensors() throws Exception {
		room("lpd2 bernoulli(p: logistic(max { t : Reading(t, y) } - 30))", 10);
		for (int i = 1; i <= 10; i++) {
			find("Reading", String.valueOf(20 + i / 2.), "S" + i, "R1");
		}
		assertEquals(1 / (1 + Math.exp(5)), ask("Alarm", "R1").getMarginal("true"), 1e-6);
		assertEquals("exact", ask("Alarm", "R1").getLabel());
	}

	/** The core alone would join the values that are improbable, and then the second formula has no whole number to calculate with. */
	@Test
	public void eachValueOfASmallWholeNumberHasItsOwnStep() throws Exception {
		type("Thing", "E1");
		MFragOf things = mfrag("Thing_MFrag", "e:Thing");
		things.number("X", "Int[0..10]", "e").setTableFunction("lpd2 uniform(2, 5)");
		things.number("Bins", "Int[0..10]", "e").setTableFunction("lpd2 bins { 0..5: 0.3, 5..10: 0.7 }");
		MFragOf seconds = mfrag("Second_MFrag", "e:Thing");
		seconds.number("Z", "Int[0..12]", "e").setTableFunction("lpd2 uniform(0, X(e) + 1)");
		seconds.input("X", "e");
		Answer z = ask("Z", "E1");
		assertEquals("exact", z.getLabel());
		assertEquals(2.25, z.getAverage(), 1e-6);
		assertEquals(13, z.getStates().size());
		assertEquals((1 / 4. + 1 / 5. + 1 / 6. + 1 / 7.) / 4, z.getMarginals()[0], 1e-6);
		Answer bins = ask("Bins", "E1"); // says itself where its steps may start
		assertEquals("exact", bins.getLabel());
		double sum = 0;
		for (int i = 0; i < bins.getStates().size(); i++) {
			sum += Double.parseDouble(bins.getStates().get(i).split("\\.\\.")[0]) < 5 ? bins.getMarginals()[i] : 0;
		}
		assertEquals(.3, sum, 1e-6);
	}

	/** The advice names what makes the table large. */
	@Test
	public void manyParentsWithStatesAndOneNumber() throws Exception {
		type("Room", "R1");
		String[] sensors = new String[21];
		for (int i = 0; i < sensors.length; i++) {
			sensors[i] = "S" + i;
		}
		type("Sensor", sensors);
		mfrag("Room_MFrag", "r:Room").number("Heat", "Real", "r").setTableFunction("lpd2 normal(20, 5)");
		mfrag("Sensor_MFrag", "s:Sensor").bool("On", "s").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
		MFragOf alarm = mfrag("Alarm_MFrag", "r:Room", "s:Sensor");
		alarm.bool("Alarm", "r").setTableFunction("lpd2 case { any { s : On(s) } and Heat(r) > 25 -> { true: 0.9, false: 0.1 }; else -> { true: 0.1, false: 0.9 } }");
		alarm.input("On", "s");
		alarm.input("Heat", "r");
		String message = refusal(ErrorCode.CELL_CAP_EXCEEDED, "Alarm", "R1");
		assertTrue(message, message.contains("It compares numbers that nobody observed (1), and its table would have 8,388,608 cells."));
		assertTrue(message, message.contains("Most of the size comes from its other parents. What helps: observe some of them"));
	}

	/** Whether the largest of some numbers is above a limit doesn't need their values, so it is exact and stays small. */
	@Test
	public void theLargestAndTheSmallestComparedWithALimit() throws Exception {
		type("Room", "R1", "R2", "R3", "R4", "R5", "R6");
		type("House", "H1");
		mfrag("Room_MFrag", "r:Room").number("Heat", "Real", "r").setTableFunction("lpd2 normal(20, 5)");
		MFragOf house = mfrag("House_MFrag", "h:House", "x:Room");
		house.bool("Hot", "h").setTableFunction("lpd2 case { max { x : Heat(x) } > 25 -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }");
		house.bool("Cold", "h").setTableFunction("lpd2 case { min { x : Heat(x) } <= 15 -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }");
		house.input("Heat", "x");
		for (String node : new String[] { "Hot", "Cold" }) {
			Answer answer = ask(node, "H1");
			assertEquals(1 - Math.pow(normal(20, 5, 25), 6), answer.getMarginal("true"), 1e-6);
			assertEquals("exact", answer.getLabel());
		}
		find("Heat", "25", "R1"); // on the limit, so it isn't above it
		assertEquals(1 - Math.pow(normal(20, 5, 25), 5), ask("Hot", "H1").getMarginal("true"), 1e-6);
	}

	/** A question stops for the script of a number as for any other: if its node is in the network, and not else. */
	@Test
	public void aWrongScriptStopsTheSameQuestionsAsOneOfANodeWithStates() throws Exception {
		type("Room", "R1");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		room.number("Heat", "Real", "r").setTableFunction("lpd2 normal(20, -5)");
		room.bool("Lit", "r").setTableFunction("lpd2 { true: 2, false: -1 }");
		mfrag("Other_MFrag", "o:Room").bool("Alone", "o").setTableFunction("lpd2 { true: 0.3, false: 0.7 }");
		MFragOf reads = mfrag("Reads_MFrag", "q:Room");
		reads.bool("Warm", "q").setTableFunction("lpd2 case { Heat(q) > 20 -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }");
		reads.input("Heat", "q");
		MFragOf lamp = mfrag("Lamp_MFrag", "l:Room");
		lamp.bool("Lamp", "l").setTableFunction("lpd2 case { Lit(l) -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }");
		lamp.input("Lit", "l");
		assertEquals(.3, ask("Alone", "R1").getMarginal("true"), 1e-6);
		for (String node : new String[] { "Heat", "Warm", "Lit", "Lamp" }) {
			String message = refusal(ErrorCode.SSBN_FAILED, node, "R1");
			assertTrue(message, message.contains(node.equals("Heat") || node.equals("Warm") ? "Heat" : "Lit"));
		}
	}

	// ---- what is too large

	@Test
	public void theValuesOfTooManyNumbers() throws Exception {
		room("lpd2 bernoulli(p: logistic(mean { t : Reading(t, y) } - 30))", 5);
		String message = refusal(ErrorCode.CELL_CAP_EXCEEDED, "Alarm", "R1");
		assertTrue(message, message.startsWith("Alarm(R1) can't be calculated. Its formula uses the values of numbers that nobody observed (5): Reading(S"));
		assertTrue(message, message.endsWith("Its table would have 67,108,864 cells, and the limit is 4,194,304 (system property unbbayes.numeric.maxTableCells)."
				+ " What helps: observe one of them. Or give Reading 16 steps."));
		find("Reading", "20", "S1", "R1");
		find("Reading", "20", "S2", "R1");
		assertEquals("approximate", ask("Alarm", "R1").getLabel());
	}

	@Test
	public void comparisonsWithTooManyNumbers() throws Exception {
		room("lpd2 case { any { t : Reading(t, y) > 30 } -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }", 25);
		String message = refusal(ErrorCode.CELL_CAP_EXCEEDED, "Alarm", "R1");
		assertTrue(message, message.startsWith("Alarm(R1) can't be calculated. It compares numbers that nobody observed (25), and its table would have 67,108,864 cells."
				+ " The limit is "));
		assertTrue(message, message.endsWith(" (system property unbbayes.mebn.maxTableCells). What helps: observe some of these numbers."
				+ " Each one makes the table at most half as large."));
	}

	/** A file can ask for any number of steps, and they must not be made first. */
	@Test(timeout = 20000)
	public void tooManySteps() throws Exception {
		type("Room", "R1");
		mfrag("Room_MFrag", "r:Room").number("Room_heat", new NodeNumber(NumericType.parse("Real"), 2000000000, Collections.<Double>emptyList()), "r")
				.setTableFunction("lpd2 normal(20, 5)");
		assertEquals("Room_heat(R1) can't be calculated. It would have 2,000,000,000 steps, and the limit is 4,194,304 (system property"
				+ " unbbayes.numeric.maxTableCells). What helps: give Room_heat 32 steps.",
				refusal(ErrorCode.CELL_CAP_EXCEEDED, "Room_heat", "R1"));
	}

	// ---- uncertain links and conditions

	private void flights(String delay, String cost, String... names) throws Exception {
		type("Airport", names);
		type("Flight", "F1");
		MFragOf airports = mfrag("Airport_MFrag", "p:Airport");
		airports.bool("Coast", "p").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
		airports.number("Wind", "Real", "p").setTableFunction("lpd2 case { p = A1 -> normal(20, 5); else -> normal(10, 5) }");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		MFragOf flights = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		flights.bool("Delay", "f").setTableFunction(delay);
		flights.number("Cost", "Real", "f").setTableFunction(cost);
		flights.input("Wind", "a");
		flights.input("Coast", "a");
		flights.link("a", "Goal", "f");
	}

	@Test
	public void anUnknownLinkIsAMixture() throws Exception {
		flights("lpd2 case { any { a : Wind(a) > 20 } -> { true: 0.8, false: 0.2 }; else -> { true: 0.1, false: 0.9 } }", "lpd2 normal(100 + max { a : Wind(a) }, 1)", "A1", "A2");
		double first = .1 + .7 * (1 - normal(20, 5, 20));
		double second = .1 + .7 * (1 - normal(10, 5, 20));
		Answer delay = ask("Delay", "F1");
		assertEquals((first + second) / 2, delay.getMarginal("true"), 1e-6);
		assertEquals("exact", delay.getLabel());
		Answer cost = ask("Cost", "F1");
		assertEquals(115, cost.getAverage(), .05);
		assertEquals("approximate", cost.getLabel());
	}

	@Test
	public void aFindingForTheLinkLeavesOneCandidate() throws Exception {
		flights("lpd2 case { any { a : Wind(a) > 20 } -> { true: 0.8, false: 0.2 }; else -> { true: 0.1, false: 0.9 } }", "lpd2 normal(100 + max { a : Wind(a) }, 1)", "A1", "A2");
		find("Goal", "A2", "F1");
		assertEquals(.1 + .7 * (1 - normal(10, 5, 20)), ask("Delay", "F1").getMarginal("true"), 1e-6);
		assertEquals(110, ask("Cost", "F1").getAverage(), .05);
	}

	private void uncertainCondition() throws Exception {
		type("Room", "R1");
		mfrag("Used_MFrag", "u:Room").bool("Used", "u").setTableFunction("lpd2 { true: 0.25, false: 0.75 }");
		mfrag("Heat_MFrag", "h:Room").number("Heat", "Real", "h").setTableFunction("lpd2 normal(20, 5)");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		room.bool("Warm", "r").setTableFunction("lpd2 case { Heat(r) > 20 -> { true: 0.8, false: 0.2 }; else -> { true: 0.1, false: 0.9 } }");
		room.number("Bill", "Real", "r").setTableFunction("lpd2 case { Heat(r) > 20 -> normal(100, 1); else -> normal(50, 1) }");
		room.input("Heat", "r");
		room.holds("Used", "r");
	}

	/** This is the setting for all models: nobody said that the condition holds. */
	@Test
	public void anUncertainConditionGivesTheLastElse() throws Exception {
		uncertainCondition();
		assertEquals(.1, ask("Warm", "R1").getMarginal("true"), 1e-6);
		assertEquals(50, ask("Bill", "R1").getAverage(), .01);
		find("Used", "true", "R1");
		assertEquals(.45, ask("Warm", "R1").getMarginal("true"), 1e-6);
		assertEquals(75, ask("Bill", "R1").getAverage(), .01);
	}

	/** The option for uncertain conditions makes the condition's node a parent. */
	@Test
	public void orCountsWithItsProbability() throws Exception {
		uncertainCondition();
		SSBN ssbn = network("Warm", null, true);
		assertEquals(.25 * .45 + .75 * .1, trueOf(ssbn, "Warm__R1"), 1e-6);
		ssbn = network("Bill", null, true);
		assertEquals(.25 * 75 + .75 * 50, ssbn.getNumbers().getSummary(ssbn.getNetwork().getNode("Bill__R1")).average(), .01);
	}

	/** Asks behind the link, and against its direction. */
	@Test
	public void anUnknownLinkWithFindings() throws Exception {
		flights("lpd2 case { any { a : Wind(a) > 20 } -> { true: 0.8, false: 0.2 }; else -> { true: 0.1, false: 0.9 } }",
				"lpd2 normal(100 + max { a : Wind(a) }, 1)", "A1", "A2");
		find("Delay", "true", "F1");
		double above = 1 - normal(10, 5, 20); // the wind at A2
		double sumAbove = 10 * above + 25 * Math.exp(-2) / Math.sqrt(2 * Math.PI) / 5; // of the wind times its density, above 20
		double ifFirst = .1 + .7 * (1 - normal(20, 5, 20));
		assertEquals((ifFirst * 10 + .1 * 10 + .7 * sumAbove) / (ifFirst + .1 + .7 * above), ask("Wind", "A2").getAverage(), 1e-3);
		forget();
		find("Wind", "25", "A1");
		assertEquals((.8 + .1 + .7 * above) / 2, ask("Delay", "F1").getMarginal("true"), 1e-6);
	}

	@Test
	public void anUnknownLinkWithTooManyCandidates() throws Exception {
		flights("lpd2 { true: 0.5, false: 0.5 }", "lpd2 normal(100 + max { a : Wind(a) }, 1)", "A1", "A2", "A3", "A4");
		assertEquals("Cost(F1) can't be calculated. No finding says which of 4 entities a is in the condition ( a = Goal(f) ), so its table needs the parents of all of them. It would"
				+ " have 2,147,483,648 cells, and the limit is 4,194,304 (system property unbbayes.numeric.maxTableCells). What helps most: a finding that decides it.",
				refusal(ErrorCode.CELL_CAP_EXCEEDED, "Cost", "F1"));
		find("Goal", "A3", "F1");
		assertEquals(110, ask("Cost", "F1").getAverage(), .05);
	}

	// ---- time

	/** Each step the room keeps its heat, more or less. The first step has no step before, and takes the last else. */
	@Test
	public void aNumberDependsOnItselfOneStepBefore() throws Exception {
		ordered("TimeStep", "M0", "M1", "M2");
		type("Room", "R1");
		MFragOf room = mfrag("Room_MFrag", "r:Room", "t:TimeStep", "tPrev:TimeStep");
		room.number("Heat", "Real", "r", "t").setTableFunction(
				"lpd2 case { any { tPrev : Heat(r, tPrev) > -1000 } -> normal(sum { tPrev : Heat(r, tPrev) }, 2); else -> normal(20, 5) }");
		room.input("Heat", "r", "tPrev");
		assertEquals(20, ask("Heat", "R1", "M2").getAverage(), .1);
		find("Heat", "30", "R1", "M1");
		assertEquals(30, ask("Heat", "R1", "M2").getAverage(), .05);
		Answer first = ask("Heat", "R1", "M0");
		assertEquals("approximate", first.getLabel());
		assertEquals((20 / 25. + 30 / 4.) / (1 / 25. + 1 / 4.), first.getAverage(), .4); // 32 steps, and 30 is two standard deviations away
	}

	// ---- findings that make a formula impossible

	@Test
	public void aFindingThatMakesAFormulaImpossibleIsNamed() throws Exception {
		type("Room", "R1");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		room.number("Spread", "Real[0..10]", "r").setTableFunction("lpd2 uniform(1, 5)");
		room.number("Share", "Real[0..10]", "r");
		MFragOf heat = mfrag("Heat_MFrag", "h:Room");
		heat.number("Heat", "Real", "h").setTableFunction("lpd2 normal(20, Spread(h))");
		heat.number("Part", "Real", "h").setTableFunction("lpd2 normal(1 / Share(h), 1)");
		heat.input("Spread", "h");
		heat.input("Share", "h");
		find("Spread", "0", "R1");
		find("Share", "0", "R1");
		assertEquals("The SSBN could not be built: Table of 'Heat(R1)', line 1, column 17: a standard deviation must be above 0, and Spread(h) is not."
				+ " The formula of Heat(R1) uses these findings: Spread(R1) = 0.", refusal(ErrorCode.SSBN_FAILED, "Heat", "R1"));
		assertEquals("The SSBN could not be built: Table of 'Part(R1)', line 1, column 13: '1 / Share(h)' can't be calculated with the values it has here."
				+ " The formula of Part(R1) uses these findings: Share(R1) = 0.", refusal(ErrorCode.SSBN_FAILED, "Part", "R1"));
	}

	@Test
	public void twoFindingsThatMakeItImpossibleTogetherAreBothNamed() throws Exception {
		type("Room", "R1");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		for (String node : new String[] { "High", "Low", "Other" }) {
			room.number(node, "Real[0..10]", "r");
		}
		MFragOf heat = mfrag("Heat_MFrag", "h:Room");
		heat.number("Heat", "Real", "h").setTableFunction("lpd2 normal(20, High(h) - Low(h))");
		heat.input("High", "h");
		heat.input("Low", "h");
		heat.input("Other", "h");
		find("High", "4", "R1");
		find("Low", "4", "R1");
		find("Other", "7", "R1");
		String message = refusal(ErrorCode.SSBN_FAILED, "Heat", "R1");
		assertTrue(message, message.contains("a standard deviation must be above 0"));
		assertTrue(message, message.contains("High(R1) = 4") && message.contains("Low(R1) = 4"));
	}

	/** A finding exactly on a limit of the bins belongs to the side that each comparison says. */
	@Test
	public void aFindingOnALimitOfTheBins() throws Exception {
		type("Person", "P1");
		mfrag("Person_MFrag", "p:Person").number("Age", "Real", "p").setTableFunction("lpd2 bins { 0..13: 0.2, 13..41: 0.5, 41..90: 0.3 }");
		MFragOf group = mfrag("Group_MFrag", "g:Person");
		String[][] nodes = { { "Below", "<", "false" }, { "To", "<=", "true" }, { "Above", ">", "false" }, { "From", ">=", "true" } };
		for (String[] node : nodes) {
			group.bool(node[0], "g").setTableFunction("lpd2 case { Age(g) " + node[1] + " 13 -> { true: 1, false: 0 }; else -> { true: 0, false: 1 } }");
		}
		group.input("Age", "g");
		find("Age", "13", "P1");
		for (String[] node : nodes) {
			assertEquals(node[1], 1, ask(node[0], "P1").getMarginal(node[2]), 0);
		}
	}

	@Test
	public void anImpossibleValueIsImpossibleEvidence() throws Exception {
		type("Room", "R1");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		room.bool("Warm", "r").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
		room.number("Heat", "Real[0..100]", "r").setTableFunction("lpd2 case { Warm(r) -> uniform(20, 30); else -> uniform(10, 20) }");
		room.edge(mebn.getDomainResidentNode("Warm"), mebn.getDomainResidentNode("Heat"));
		find("Heat", "50", "R1");
		assertEquals("Heat(R1) can't be 50: its distribution never gives that.", refusal(ErrorCode.IMPOSSIBLE_EVIDENCE, "Warm", "R1"));
	}

	// ---- numbers without a table

	@Test
	public void aNumberWithoutATable() throws Exception {
		type("Room", "R1");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		room.number("Bounded", "Real[0..100]", "r");
		room.number("Open", "Real", "r");
		assertEquals(50, ask("Bounded", "R1").getAverage(), 1e-6);
		assertEquals("The SSBN could not be built: Open(R1) can't be calculated. It has no table, and a number without limits can't have the same probability"
				+ " everywhere. Write a table for it, or give it limits.", refusal(ErrorCode.SSBN_FAILED, "Open", "R1"));
	}

	// ---- MEBN Learning: a number with bins and its group, asked through the network

	@Test
	public void aProgramReadsTheNetworkItself() throws Exception {
		type("Person", "P1");
		MFragOf person = mfrag("Person_MFrag", "p:Person");
		person.bool("Works", "p").setTableFunction("[ true = 0.5, false = 0.5 ]");
		person.number("Age", "Int", "p").setTableFunction("lpd2 case { Works(p) = true -> bins { -inf..13: 0.2, 13..41: 0.5, 41..inf: 0.3 };"
				+ " else -> bins { -inf..13: 0.6, 13..41: 0.3, 41..inf: 0.1 } }");
		person.edge(mebn.getDomainResidentNode("Works"), mebn.getDomainResidentNode("Age"));
		MFragOf group = mfrag("Group_MFrag", "g:Person");
		group.states("Age_group", Arrays.asList("up_to_12", "above_12_up_to_40", "above_40"), "g")
				.setTableFunction("lpd2 case { Age(g) < 13 -> up_to_12; Age(g) < 41 -> above_12_up_to_40; else -> above_40 }");
		group.input("Age", "g");
		MFragOf vote = mfrag("Vote_MFrag", "v:Person");
		vote.bool("Votes", "v").setTableFunction("if any v have ( Age_group = above_40 ) [ true = 0.9, false = 0.1 ] else [ true = 0.4, false = 0.6 ]");
		vote.input("Age_group", "v");

		SSBN ssbn = network("Votes", null, false);
		ProbabilisticNode age = (ProbabilisticNode) ssbn.getNetwork().getNode("Age__P1");
		assertEquals(3, age.getStatesSize());
		assertArrayEquals(new double[] { .4, .4, .2 }, beliefs(age), 1e-6);
		ProbabilisticNode groups = (ProbabilisticNode) ssbn.getNetwork().getNode("Age_group__P1");
		for (int i = 0; i < 3; i++) {
			assertEquals(groups.getStateAt(i).equals("above_40") ? .2 : .4, groups.getMarginalAt(i), 1e-6);
		}
		assertEquals(.2 * .9 + .8 * .4, trueOf(ssbn, "Votes__P1"), 1e-6);
		assertTrue(ssbn.getNumbers().hasBins(age));
		assertTrue(ssbn.getNumbers().getPrecision(ssbn.getNetwork().getNode("Votes__P1")).isExact());
		assertEquals(1, ssbn.getHelperNodes().size());
		assertTrue(ssbn.getNetwork().getNodes().containsAll(ssbn.getHelperNodes()));
		for (SSBNNode node : ssbn.getSsbnNodeList()) {
			assertTrue(node.toString(), ssbn.getNetwork().getNodes().contains(node.getProbNode()));
		}

		// 12 counts for the lower group, and says something about work: 0.2 / 13 of the first against 0.6 / 13 of the second
		ssbn = network("Votes", "12", false);
		assertEquals(.4, trueOf(ssbn, "Votes__P1"), 1e-6);
		age = (ProbabilisticNode) ssbn.getNetwork().getNode("Age__P1");
		assertEquals("its value and the others", 2, age.getStatesSize());
		assertEquals(0, age.getEvidence());
		ssbn = network("Works", "12", false);
		assertEquals(.25, trueOf(ssbn, "Works__P1"), 1e-6);
		ssbn.reinitializeSSBN();
		assertEquals("again, as the window does it", .25, trueOf(ssbn, "Works__P1"), 1e-6);
	}

	private static double[] beliefs(ProbabilisticNode node) {
		double[] out = new double[node.getStatesSize()];
		for (int i = 0; i < out.length; i++) {
			out[i] = node.getMarginalAt(i);
		}
		return out;
	}

	private static double trueOf(SSBN ssbn, String name) {
		Node node = ssbn.getNetwork().getNode(name);
		return ((ProbabilisticNode) node).getMarginalAt(node.getStateAt(0).equals("true") ? 0 : 1);
	}

	private SSBN network(String question, String age, boolean uncertainConditions) throws Exception {
		KnowledgeBase base = PowerLoomKB.getNewInstanceKB();
		RandomVariableFinding finding = null;
		if (age != null) {
			finding = new RandomVariableFinding(mebn.getDomainResidentNode("Age"),
					new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName("P1") }, NumberEntity.read(age), mebn);
			mebn.getDomainResidentNode("Age").addRandomVariableFinding(finding);
		}
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(mebn, base);
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int each : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE,
				LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(each, "true");
		}
		parameters.setParameterValue(LaskeyAlgorithmParameters.ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY, String.valueOf(uncertainConditions));
		SSBN ssbn = service.generateSSBN(Collections.singletonList(service.createQuery(mebn, question, question.equals("Warm") || question.equals("Bill") ? "R1" : "P1")), base, new LaskeySSBNGenerator(parameters));
		if (finding != null) {
			mebn.getDomainResidentNode("Age").removeRandomVariableFinding(finding);
		}
		return ssbn;
	}
}
