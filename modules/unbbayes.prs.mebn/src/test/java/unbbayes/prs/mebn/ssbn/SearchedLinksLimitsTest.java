package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/** Special cases of searched links that nobody knows (#4183): many flights, two parents of one flight, two links in one condition, no possible entity. */
public class SearchedLinksLimitsTest extends NumberTestModel {

	private static final double LOADED = 0.4, BIG = 0.5;

	private MFragOf model(int airports, int flights, String script) throws Exception {
		type("Airport", names("A", airports));
		type("Flight", names("F", flights));
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g"); // no table: each airport has the same chance
		mfrag("Alt_MFrag", "i:Flight").entity("Alt", "Airport", "i");
		mfrag("Loaded_MFrag", "l:Flight").bool("Loaded", "l").setTableFunction("lpd2 { true: 0.4, rest }");
		mfrag("Big_MFrag", "m:Flight").bool("Big", "m").setTableFunction("lpd2 { true: 0.5, rest }");
		MFragOf busy = mfrag("Busy_MFrag", "b:Airport", "h:Flight");
		busy.bool("Busy", "b").setTableFunction(script);
		busy.input("Loaded", "h");
		if (script.contains("Big")) {
			busy.input("Big", "h");
		}
		busy.link("b", "Goal", "h");
		return busy;
	}

	private static String[] names(String letter, int many) {
		String[] out = new String[many];
		for (int i = 0; i < many; i++) {
			out[i] = letter + (i + 1);
		}
		return out;
	}

	private Result ask(Question... questions) throws Exception {
		return HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(), Arrays.asList(questions), new Options());
	}

	private static final String ANY = "lpd2 case { any { h : Loaded(h) } -> { true: 0.9, rest }; else -> { true: 0.2, rest } }";

	private static double busy(double hit, int flights) {
		return 0.9 - 0.7 * Math.pow(1 - hit, flights);
	}

	@Test
	public void manyFlights() throws Exception {
		for (int flights : new int[] { 1, 5, 8 }) {
			clear();
			model(10, flights, ANY);
			Result result = ask(new Question("Busy", "A1"));
			assertEquals(busy(0.1 * LOADED, flights), result.getAnswers().get(0).getMarginal("true"), 1e-5);
			assertFalse(result.getWarnings().toString(), result.getWarnings().toString().contains("MEBN left "));
		}
	}

	/** The table would have 3^20 columns. The flights are then left out, and the answer says so. */
	@Test
	public void tooManyFlightsAreLeftOutWithTheMessage() throws Exception {
		model(10, 20, ANY);
		Result result = ask(new Question("Busy", "A1"));
		assertEquals(0.2, result.getAnswers().get(0).getMarginal("true"), 1e-6);
		assertTrue(result.getWarnings().toString(), result.getWarnings().toString().contains("MEBN left 20 entities out"));
	}

	/** Both parents of a flight count or neither does. The columns in which only one counts can't happen. */
	@Test
	public void twoParentsOfOneFlight() throws Exception {
		model(3, 2, "lpd2 case { any { h : Loaded(h) and Big(h) } -> { true: 0.9, rest }; else -> { true: 0.2, rest } }");
		find("Goal", "A2", "F2");
		Result result = ask(new Question("Busy", "A1"), new Question("Busy", "A2"));
		assertEquals(busy(LOADED * BIG / 3, 1), result.getAnswers().get(0).getMarginal("true"), 1e-5);
		assertEquals(0.9 - 0.7 * (1 - LOADED * BIG) * (1 - LOADED * BIG / 3), result.getAnswers().get(1).getMarginal("true"), 1e-5);
	}

	/** Two links that nobody knows decide together: the flight counts where its goal and its alternative are the same airport. */
	@Test
	public void twoLinksForOneFlight() throws Exception {
		model(3, 2, ANY).link("b", "Alt", "h");
		Result result = ask(new Question("Busy", "A1"));
		assertEquals(busy(LOADED / 9, 2), result.getAnswers().get(0).getMarginal("true"), 1e-5);
	}

	/** One condition reads both links: the flight comes back to where it goes. */
	@Test
	public void twoLinksInOneCondition() throws Exception {
		MFragOf busy = model(3, 2, ANY);
		busy.condition(busy.and(busy.isLink("b", "Goal", "h"), busy.isLink("b", "Alt", "h")));
		assertEquals(busy(LOADED / 9, 2), ask(new Question("Busy", "A1")).getAnswers().get(0).getMarginal("true"), 1e-5);
	}

	/** A type without entities stops the question before anything is searched, as before. */
	@Test
	public void aLinkWithoutAPossibleEntityStops() throws Exception {
		model(0, 1, ANY);
		type("Person", "P1");
		try {
			ask(new Question("Loaded", "F1"));
			org.junit.Assert.fail("it was answered");
		} catch (HeadlessMebn.HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Goal(g) has no possible states"));
		}
	}

	/** The knowledge base can spell a name in another way than the model. The message has the model's. */
	@Test
	public void namesAreSpelledAsInTheModel() throws Exception {
		model(2, 1, ANY);
		String warnings = ask(new Question("Busy", "A1")).getWarnings().toString();
		assertTrue(warnings, warnings.contains("Goal(F1)"));
	}
}
