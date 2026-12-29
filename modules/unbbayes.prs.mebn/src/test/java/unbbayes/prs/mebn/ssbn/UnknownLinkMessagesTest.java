package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.bayesballalgorithm.BayesBallSSBNGenerator;
import unbbayes.prs.mebn.ssbn.giaalgorithm.ExplosiveSSBNGenerator;

/** What MEBN says when it can't calculate with an unknown link (#4173): each message names the link, because a finding on it helps. */
public class UnknownLinkMessagesTest extends NumberTestModel {

	private interface Ask {
		Object ask() throws Exception;
	}

	private static void stops(Ask ask, String... texts) {
		try {
			ask.ask();
		} catch (Exception e) {
			for (String text : texts) {
				assertTrue(text + " isn't in: " + e.getMessage(), String.valueOf(e.getMessage()).contains(text));
			}
			assertFalse(e.getMessage(), e.getMessage().contains("Exception") || e.getMessage().contains("Cycle found"));
			return;
		}
		fail("answers, instead of: " + Arrays.toString(texts));
	}

	/** Delay(f) depends on Windy(a) with a = Goal(f). */
	private ResidentNode flights(int airports, String table) throws Exception {
		String[] names = new String[airports];
		for (int i = 0; i < airports; i++) {
			names[i] = "A" + (i + 1);
		}
		type("Airport", names);
		type("Flight", "F1", "F2");
		mfrag("Airport_MFrag", "p:Airport").bool("Windy", "p").setTableFunction("lpd2 { true: 0.3, rest }");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		MFragOf flight = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		ResidentNode delay = flight.bool("Delay", "f");
		delay.setTableFunction(table);
		flight.input("Windy", "a");
		flight.link("a", "Goal", "f");
		return delay;
	}

	private static final String TABLE = "lpd2 case { any { a : Windy(a) } -> { true: 0.8, rest }; else -> { true: 0.1, rest } }";

	@Test
	public void aCircleThroughALinkNamesTheLink() throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1", "F2");
		mfrag("Airport_MFrag", "p:Airport").bool("Windy", "p").setTableFunction("lpd2 { true: 0.3, rest }");
		MFragOf goal = mfrag("Goal_MFrag", "g:Flight");
		goal.entity("Goal", "Airport", "g");
		MFragOf flight = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		flight.bool("Delay", "f").setTableFunction(TABLE);
		flight.input("Windy", "a");
		flight.link("a", "Goal", "f");
		goal.input("Delay", "g"); // where the plane goes depends on its delay
		stops(() -> run("Delay", "F1"), "Goal(F1)", "depend on itself");
		find("Goal", "A2", "F1");
		assertTrue(ask("Delay", "F1").getMarginals()[0] > 0);
	}

	@Test
	public void aLinkBetweenThingsOfTheSameKindNamesTheLink() throws Exception {
		type("Flight", "F1", "F2");
		mfrag("Previous_MFrag", "g:Flight").entity("Previous", "Flight", "g");
		MFragOf flight = mfrag("Flight_MFrag", "f:Flight", "e:Flight");
		flight.bool("Late", "f").setTableFunction("lpd2 case { any { e : Late(e) } -> { true: 0.8, rest }; else -> { true: 0.1, rest } }");
		flight.input("Late", "e");
		flight.link("e", "Previous", "f");
		stops(() -> run("Late", "F1"), "Previous(F", "depend on itself");
	}

	@Test
	public void theOlderMethodsStop() throws Exception {
		ResidentNode delay = flights(2, TABLE);
		KnowledgeBase base = PowerLoomKB.getNewInstanceKB();
		base.createGenerativeKnowledgeBase(mebn);
		base.fillFindings(delay);
		Entity flight = mebn.getObjectEntityContainer().getEntityInstanceByName("F1");
		OVInstance argument = OVInstance.getInstance(delay.getOrdinaryVariableList().get(0), LiteralEntityInstance.getInstance(flight.getName(), flight.getType()));
		List<Query> questions = Collections.singletonList(new Query(delay, Collections.singletonList(argument)));
		stops(() -> new BayesBallSSBNGenerator().generateSSBN(questions, base), "Goal(F1)", "Laskey");
		SSBNNode asked = SSBNNode.getInstance(delay);
		asked.addArgument(argument);
		File log = new File("LogSSBN.log"); // this method always writes one
		boolean was = log.exists();
		stops(() -> new ExplosiveSSBNGenerator().generateSSBN(Collections.singletonList(new Query(base, asked, mebn)), base), "Goal(F1)", "Laskey");
		if (!was) {
			log.delete();
		}
	}

	@Test
	public void aScriptThatFailsForOneAirportNamesIt() throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1");
		mfrag("Airport_MFrag", "p:Airport").number("Wind", "Real", "p").setTableFunction("lpd2 normal(10, 1)");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		MFragOf flight = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		flight.number("Fuel", "Real", "f").setTableFunction("lpd2 normal(5, sum { a : Wind(a) })");
		flight.input("Wind", "a");
		flight.link("a", "Goal", "f");
		find("Wind", "3", "A1");
		find("Wind", "-3", "A2"); // no standard deviation
		stops(() -> run("Fuel", "F1"), "Goal(F1) = A2");
	}

	@Test
	public void tooManyCombinationsNameTheLinks() throws Exception {
		String[] airports = new String[70];
		for (int i = 0; i < airports.length; i++) {
			airports[i] = "A" + (i + 1);
		}
		type("Airport", airports);
		type("Flight", "F1");
		mfrag("Airport_MFrag", "p:Airport").bool("Windy", "p").setTableFunction("lpd2 { true: 0.3, rest }");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		mfrag("Alt_MFrag", "g:Flight").entity("Alt", "Airport", "g");
		MFragOf flight = mfrag("Flight_MFrag", "f:Flight", "a:Airport", "b:Airport");
		flight.bool("Delay", "f").setTableFunction(TABLE);
		flight.input("Windy", "a");
		flight.link("a", "Goal", "f");
		flight.link("b", "Alt", "f");
		stops(() -> run("Delay", "F1"), "4096", "Goal(F1)", "Alt(F1)");
	}
}
