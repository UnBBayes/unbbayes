package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.HeldOutResults.Column;
import unbbayes.learning.mebn.gui.HeldOutResults.Label;
import unbbayes.learning.mebn.gui.QualityWords.Card;
import unbbayes.learning.mebn.gui.resources.Resources;

/**
 * The Quality page and its export (#3021), headless. The reports in {@code resources/quality} are whole runs of {@code mebn-learning learn-data}: the
 * page is held against the program's own report.md of the same run.
 */
public class QualityPageTest {

	private static final String[] REPORTS = { "many-regions", "few-regions", "by-month", "shuffled", "flights" };
	private static final Locale PT = new Locale("pt", "BR");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Locale before;
	private Preferences prefs;

	@Before
	public void setUp() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.US);
		prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
	}

	@After
	public void tearDown() throws Exception {
		Locale.setDefault(before);
		prefs.removeNode();
	}

	// ---- reports

	private static final String RULE = "Is it better than a simple rule?";
	private static final String UNCLEAR = "Not clear. In this test, neither this model nor a simpler method predicts clearly better. The simpler method looks at one linked row at a time, from the same parents.";

	private static String resource(String name) throws IOException {
		InputStream in = QualityPageTest.class.getResourceAsStream("/quality/" + name);
		assertNotNull(name, in);
		try {
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] part = new byte[8192];
			for (int n = in.read(part); n > 0; n = in.read(part)) {
				out.write(part, 0, n);
			}
			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		} finally {
			in.close();
		}
	}

	private static JSONObject report(String name) throws IOException {
		return new JSONObject(resource(name + ".json"));
	}

	private static ResourceBundle bundle(Locale locale) {
		return ResourceBundle.getBundle(Resources.class.getName(), Locale.US.equals(locale) ? Locale.ENGLISH : locale);
	}

	private static QualityWords words(JSONObject report, Locale locale) {
		return new QualityWords(bundle(locale), locale, new HeldOutResults(report));
	}

	private static QualityWords words(JSONObject report) {
		return words(report, Locale.US);
	}

	private static JSONObject column(JSONObject report, String name) {
		for (Object c : report.getJSONArray("columns")) {
			if (name.equals(((JSONObject) c).getString("column"))) {
				return (JSONObject) c;
			}
		}
		throw new AssertionError(name);
	}

	private static JSONObject json(String text) {
		return new JSONObject(text.replace('\'', '"'));
	}

	private static String plain(Card card) {
		return card == null ? null : QualityWords.plain(String.join("\n", card.text));
	}

	private static String plain(List<String> texts) {
		return QualityWords.plain(String.join("\n", texts));
	}

	/** @return the text of the card with this title, or null */
	private static String card(QualityWords say, String title) {
		for (List<Card> row : say.cards(false)) {
			for (Card c : row) {
				if (title.equals(c.title)) {
					return plain(c);
				}
			}
		}
		return null;
	}

	private static Column tested(QualityWords say, String name) {
		for (Column c : say.results.columns) {
			if (name.equals(c.name)) {
				return c;
			}
		}
		throw new AssertionError(name);
	}

	// ---- the same words and numbers as the program

	/** The window works out no number: headline, labels, gains, ranges and rows are those of report.md, which Python rounded. */
	@Test
	public void thePageSaysWhatTheProgramSays() throws Exception {
		for (String name : REPORTS) {
			JSONObject report = report(name);
			QualityWords say = words(report);
			assertEquals(name, report.getJSONObject("says").getString("headline"), say.headline() + ".");
			String[] lines = resource(name + ".md").split("\n");
			assertEquals(name, "# " + say.headline(), lines[0]);
			int at = 0;
			while (!lines[at].startsWith("| Column |")) {
				at++;
			}
			boolean random = !say.results.randomDays.isEmpty();
			assertEquals(name, "| Column | " + say.head("prediction") + " | " + say.gainHead() + " | Tested on |" + (random ? " Gain on random days |" : ""), lines[at]);
			at += 2;
			List<Column> all = new ArrayList<Column>(say.results.tested());
			all.addAll(say.results.untested());
			assertEquals(name, report.getJSONArray("columns").length(), all.size());
			for (Column c : all) {
				String row = "| " + c.name + " | " + say.label(c) + " | " + say.gain(c).replace("  ", " ") + " | " + say.testedOn(c) + " |" + (random ? " " + say.random(c) + " |" : "");
				// the window has the design's shorter words: no path to the table, and "60 rows of Region" where each row is its own group
				assertEquals(name, lines[at++].replaceAll(" \\([^()|]*→[^()|]*\\)", "").replaceAll("(\\d+) rows, \\1 groups by", "$1 rows of"), row.replace('−', '-'));
			}
			assertFalse(name + " has no more columns", lines[at].startsWith("|"));
		}
	}

	/** Groups of numbers have the program's names, so the page, report.md and the questions call them the same. */
	@Test
	public void groupsOfNumbersHaveTheProgramsNames() throws Exception {
		QualityWords say = words(report("flights"));
		assertEquals(Arrays.asList("up to 711", "711 to 1,076", "over 1,076"), say.values(tested(say, "flights.distance")));
		assertEquals(Arrays.asList("no", "yes"), say.values(tested(say, "flights.late")));
		assertEquals(Arrays.asList("up to 1999", "1999 to 2004", "over 2004"), values(Locale.US, true, "1999", "2004"));
		assertEquals("a limit's digits are shown until two limits differ", Arrays.asList("up to 1.2345678", "1.2345678 to 1.2345679", "over 1.2345679"),
				values(Locale.US, false, "1.2345678", "1.2345679"));
		assertEquals(Arrays.asList("up to -0.5", "-0.5 to 1,234.567", "over 1,234.567"), values(Locale.US, false, "-0.5", "1234.567"));
		assertEquals("a long quantile of an older report", Arrays.asList("up to 71.0007", "over 71.0007"), values(Locale.US, false, "71.00065333333333"));
		assertEquals(Arrays.asList("até 0,5", "0,5 a 1.500", "acima de 1.500"), values(PT, false, "0.5", "1500"));
		assertEquals(Arrays.asList("any number"), values(Locale.US, false));
	}

	private static List<String> values(Locale locale, boolean years, String... limits) throws IOException {
		JSONObject report = report("many-regions");
		JSONArray picks = new JSONArray();
		for (int i = 0; i <= limits.length; i++) {
			picks.put(json("{'value': 'x" + i + "', 'rows': 4, 'found': 2, 'at_random': 1.5, 'group': {'over': " + (i == 0 ? "null" : limits[i - 1]) + ", 'up_to': "
					+ (i == limits.length ? "null" : limits[i]) + (years ? ", 'years': true" : "") + "}}"));
		}
		column(report, "Report.GISReport").put("picks", picks);
		QualityWords say = words(report, locale);
		return say.values(tested(say, "Report.GISReport"));
	}

	// ---- each result

	@Test
	public void aGoodResultNamesWhatNotToRelyOn() throws Exception {
		QualityWords say = words(report("many-regions"));
		assertEquals("Each column given everything else that is known about the row, on rows it had not seen. Gain is the drop in log-loss: confident mistakes cost most.", say.line());
		assertEquals("Don't rely on this model to predict Weather. It found nothing that goes with Weather, so there it can only repeat how often each value occurs.", plain(say.message()));
		assertTrue(say.isWarning());
		assertEquals("Your tables have no dates, so the hidden rows were picked at random.", say.status());
		assertFalse(say.isUsedAgain());
		assertEquals("GISReport, better, gain 0.62, from 0.49 to 0.75", say.spoken(tested(say, "Report.GISReport")));
		assertEquals("Weather, no better", say.spoken(tested(say, "Region.Weather")));
		assertEquals("the range of ObjectType goes up to 0.0124", UNCLEAR, card(say, RULE));
		assertEquals("random halves of the regions, not test rounds", "5 of the 6 arcs were found in all 20 random halves of Region. TerrainType → Speed was found in 14.\n"
				+ "With the column order reversed, 3 of the 6 still join the same two columns.", card(say, "Would it learn this again?"));
		JSONObject one = report("many-regions");
		one.getJSONObject("reversed_order").put("joined", 1);
		assertTrue(card(words(one), "Would it learn this again?").endsWith("With the column order reversed, 1 of the 6 still joins the same two columns."));
		assertEquals("Of the 6 rows it ranked highest, 6 had OffRoad. Picking 6 at random finds about 1.8.", QualityWords.plain(say.pick(tested(say, "Region.TerrainType"), 0)));
	}

	/** <i>About the same</i> needs the whole range of every compared column within 0.01; a small mean alone shows nothing. */
	@Test
	public void theSimpleRuleIsAsGoodOnlyWhenNoRangeLeavesTheLimit() throws Exception {
		String same = "About the same. A simpler method, which looks at one linked row at a time, predicts just as well from the same parents: no column differs by more than 0.01.";
		String than = "It is compared with a simpler method, which looks at one linked row at a time, from the same parents.", others = " For the other columns, neither predicts clearly better.";
		assertEquals(same, rule(0.002, -0.01, 0.01));
		assertEquals("a difference that is there, but small", same, rule(0.005, 0.002, 0.009));
		assertEquals("a small mean with a wide range", UNCLEAR, rule(0.005, -0.3, 0.31));
		assertEquals("just over the limit", UNCLEAR, rule(0.002, -0.004, 0.0101));
		assertEquals("just under it", UNCLEAR, rule(-0.002, -0.0101, 0.004));
		assertEquals("all above zero, with a mean within the limit", "Better for ObjectType. " + than + others, rule(0.009, 0.002, 0.018));
		assertEquals("all below zero, with a mean within the limit", "Worse for ObjectType. " + than + others, rule(-0.009, -0.018, -0.002));
		assertEquals("from zero on", UNCLEAR, rule(0.009, 0, 0.018));
		assertEquals("up to zero", UNCLEAR, rule(-0.009, -0.018, 0));
		assertEquals("a large mean that can be zero", UNCLEAR, rule(0.2, -0.01, 0.4));
		assertEquals("Better for ObjectType. " + than + others, rule(0.2, 0.1, 0.3));
		assertEquals("Worse for ObjectType. " + than + others, rule(-0.2, -0.3, -0.1));

		JSONObject few = compared(0.2, 0.1, 0.3);
		column(few, "Object.ObjectType").put("groups", 29);
		assertEquals("too few groups for a firm answer", UNCLEAR, card(words(few), RULE));
		column(few, "Object.ObjectType").put("groups", 30);
		assertTrue(card(words(few), RULE).startsWith("Better for ObjectType."));
		JSONObject alone = compared(0.2, 0.1, 0.3);
		column(alone, "Object.ObjectType").put("label_from_parents", "no-better");
		assertEquals("its parents didn't help, so it isn't compared", same, card(words(alone), RULE));
	}

	/** @return the text about the simple rule when ObjectType has this difference, and the others are well within the limit */
	private static String rule(double mean, double low, double high) throws IOException {
		return card(words(compared(mean, low, high)), RULE);
	}

	private static JSONObject compared(double mean, double low, double high) throws IOException {
		JSONObject report = report("many-regions");
		column(report, "Object.ObjectType").put("over_one_row", new JSONObject().put("mean", mean).put("low", low).put("high", high));
		return report;
	}

	/** Without the columns of a link that waits for the user, a model can look complete: the page and the export say it first (#3560). */
	@Test
	public void aLinkThatWaitsForTheUserComesFirst() throws Exception {
		assertNull(words(report("many-regions")).waiting(false));
		JSONObject report = report("many-regions");
		JSONObject check = report.getJSONObject("check").put("links_not_used", new JSONArray().put("Object.Location").put("Report.Day"));
		JSONArray links = new JSONArray().put(json("{'link': 'Object.Location', 'references': 'Region', 'not_learned': ['Object.Location'], 'says': '…'}"));
		check.put("links_proposed", links);
		QualityWords say = words(report);
		String why = " The link from Object.Location to Region is only our proposal, and the model doesn't use it. In Data, confirm the link or say that it isn't one, then learn again.";
		assertEquals("One link waits for your decision, so Location wasn't learned." + why, plain(say.waiting(false)));
		String notes = plain(say.notes());
		assertTrue("it is said once\n" + notes, notes.contains("Links that weren't used: Report.Day."));
		String export = QualityExport.markdown(say, "x"), bold = "**One link waits for your decision, so Location wasn't learned.** The link";
		assertTrue(export, export.indexOf(bold) > 0 && export.indexOf(bold) < export.indexOf("| Column |"));
		assertTrue("also when nothing could be tested", QualityExport.markdown(words(new JSONObject(report.toString()).put("columns", new JSONArray()).put("arcs", new JSONArray())), "x")
				.contains(bold));

		links.put(json("{'link': 'Report.origin+hour', 'references': 'Weather', 'not_learned': ['Report.origin', 'Object.Location'], 'says': '…'}"));
		assertEquals("2 links wait for your decision, so 2 columns weren't learned: Location and origin. These links are only our proposals, and the model doesn't use them: "
				+ "Object.Location to Region, Report.origin+hour to Weather. In Data, confirm each one or say that it isn't a link, then learn again.", plain(words(report).waiting(false)));
		links.remove(1);
		links.getJSONObject(0).put("not_learned", new JSONArray());
		assertEquals("a column of the key", "One link waits for your decision." + why, plain(words(report).waiting(false)));
		links.getJSONObject(0).put("not_learned", new JSONArray().put("Report.Speed"));
		say = words(report);
		assertTrue("another table has a learned column of that name", plain(say.waiting(false)).startsWith("One link waits for your decision, so Report.Speed wasn't learned."));
		assertEquals("Object_TimeStep.Speed", say.name("Object_TimeStep.Speed"));
	}

	/** Six are named on the page, as in the card of untested columns; the export has them all. */
	@Test
	public void manyLinksThatWaitAreCounted() throws Exception {
		JSONObject report = report("many-regions");
		JSONArray links = new JSONArray();
		report.getJSONObject("check").put("links_proposed", links);
		for (int i = 1; i <= 6; i++) {
			links.put(json("{'link': 'T.c" + i + "', 'references': 'R" + i + "', 'not_learned': ['T.c" + i + "']}"));
		}
		String six = plain(words(report).waiting(false));
		assertTrue(six, six.contains("6 columns weren't learned: c1, c2, c3, c4, c5 and c6. ") && six.contains("T.c5 to R5, T.c6 to R6. In Data"));
		for (int i = 7; i <= 8; i++) {
			links.put(json("{'link': 'T.c" + i + "', 'references': 'R" + i + "', 'not_learned': ['T.c" + i + "']}"));
		}
		String page = plain(words(report).waiting(false)), export = QualityExport.markdown(words(report), "x");
		assertTrue(page, page.contains("8 columns weren't learned: c1, c2, c3, c4, c5, c6 and 2 more. ") && page.contains("T.c6 to R6 and 2 more. In Data"));
		assertTrue(export, export.contains("c6, c7 and c8. ") && export.contains("T.c7 to R7, T.c8 to R8. In Data"));
		open(report.toString(), new Check() {
			public void on(LearningWindow w, File dir) {
				String card = texts((Container) Ui.named(w, "qualityWaiting")).toString();
				assertTrue(card, card.contains("c6 and 2 more") && card.contains("T.c6 to R6 and 2 more") && !card.contains("c7"));
			}
		});
	}


	/** Quality names the prior when it isn't the usual one (#3399). A report from before the choice names none. */
	@Test
	public void cell1IsSaid() throws Exception {
		JSONObject report = report("many-regions");
		String note = "Learned with the prior CELL1. Several rows for each person? BDeu1 is safer.";
		assertFalse(words(report).notes().contains(note));
		assertFalse(words(report.put("prior", "BDeu1")).notes().contains(note));
		assertTrue(words(report.put("prior", "CELL1")).notes().toString(), words(report).notes().contains(note));
	}

	/** The limits are copies of the program's: this keeps them together. Only where its sources are beside this module. */
	@Test
	public void theLimitsAreTheProgramsOwn() throws Exception {
		File program = new File("../../python/mebn-learning/src/mebn_learning");
		assumeTrue(program.isDirectory());
		assertEquals(HeldOutResults.FIRM, limit(program, "heldout.py", "FIRM"), 0);
		assertEquals(HeldOutResults.FEW, limit(program, "heldout.py", "FEW"), 0);
		assertEquals(HeldOutResults.LEAST_ROWS, limit(program, "heldout.py", "LEAST_ROWS"), 0);
		assertEquals(QualityWords.SAID_KEPT, limit(program, "learndata.py", "SAID_KEPT"), 0);
	}

	private static double limit(File program, String file, String name) throws IOException {
		String text = new String(Files.readAllBytes(new File(program, file).toPath()), StandardCharsets.UTF_8);
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^" + name + " = ([0-9.]+)").matcher(text);
		assertTrue(name + " in " + file, m.find());
		return Double.parseDouble(m.group(1));
	}

	@Test
	public void tooFewRegionsIsNotAResult() throws Exception {
		JSONObject report = report("few-regions");
		QualityWords say = words(report);
		assertEquals("Too few separate rows of Region for a firm answer. You have 10, and it takes 30. The ranges are here to show how much is still open.", plain(say.message()));
		assertFalse(say.isNothingBetter());
		assertEquals(UNCLEAR, card(say, RULE));
		assertEquals("Too few rows to tell. The one row it ranked highest had OffRoad. Picking one at random finds about 0.3.", QualityWords.plain(say.pick(tested(say, "Region.TerrainType"), 0)));
		JSONObject missed = report("few-regions");
		column(missed, "Region.TerrainType").getJSONArray("picks").getJSONObject(0).put("found", 0);
		QualityWords without = words(missed);
		assertEquals("Too few rows to tell. The one row it ranked highest didn't have OffRoad. Picking one at random finds about 0.3.", QualityWords.plain(without.pick(tested(without, "Region.TerrainType"), 0)));
		for (Object c : report.getJSONArray("columns")) {
			((JSONObject) c).put("groups", 7);
			if (((JSONObject) c).optJSONObject("given_all") != null) {
				((JSONObject) c).getJSONObject("given_all").put("low", JSONObject.NULL).put("high", JSONObject.NULL);
			}
		}
		say = words(report);
		assertTrue(plain(say.message()).endsWith("You have 7, and it takes 30. With fewer than 10, there is no range either."));
		assertEquals("0.48", say.gain(tested(say, "Report.GISReport")));
		assertEquals("GISReport, not clear, gain 0.48", say.spoken(tested(say, "Report.GISReport")));
	}

	@Test
	public void laterMonthsComeBeforeRandomDays() throws Exception {
		QualityWords say = words(report("by-month"));
		assertEquals("Each column given everything else that is known about the row. Learned on the first 4 months, tested once on the last 2.", say.line());
		assertEquals("Learn", say.strip().get(0).title);
		assertEquals("January to April 2024 · 240 rows of Report on 119 days", plain(say.strip().get(0)));
		assertEquals("Test, once", say.strip().get(1).title);
		assertEquals("May and June 2024 · 120 rows of Report on 60 days", plain(say.strip().get(1)));
		assertEquals("On these months, ImageTypeReport did worse than its overall frequencies. On random days it looked useful (0.14). Find out what changed after April 2024 before you use it.",
				plain(say.message()));
		JSONObject bad = report("by-month");
		bad.getJSONArray("random_days").getJSONObject(1).put("label", "not-clear");
		assertEquals("Report.ImageTypeReport", bad.getJSONArray("random_days").getJSONObject(1).getString("column"));
		assertEquals("no hint when it didn't look useful", "On these months, ImageTypeReport did worse than its overall frequencies.", plain(words(bad).message()));
		assertEquals("The test months were used once.", say.status());
		assertEquals("TerrainType, Weather, ObjectType and Speed\nRegion, Object and Object_TimeStep have no date in this test. We assume these values were known from the start.",
				card(say, "Not tested on later months"));
		assertTrue(card(say, "Why two tests?").startsWith("Trust the later months."));
		assertNotNull(card(say, "What can make this happen?"));
		assertNull("only when a column did worse", card(words(report("flights")), "What can make this happen?"));
		assertTrue("the first note", say.notes().get(0).startsWith("Gain is the drop in log-loss"));
	}

	@Test
	public void nothingBetterIsAResultAndSaysWhatToCheck() throws Exception {
		JSONObject report = report("shuffled");
		QualityWords say = words(report);
		assertTrue(say.isNothingBetter());
		assertFalse(say.isWarning());
		assertEquals("This is a result, not an error. In these tables, the learner found no column that helps predict another. The model can only repeat how often each value occurs.", plain(say.message()));
		assertNotNull(card(say, "Check the order"));
		assertNotNull(card(say, "Check the links"));
		assertNotNull(card(say, "Add rows or columns"));
		assertNull(card(say, "Would it learn this again?"));
		assertTrue("there is nothing to pick by", say.pickColumns().isEmpty());
		report.getJSONArray("arcs").put(json("{'parent': 'Region.Weather', 'child': 'Report.GISReport', 'halves': []}"));
		assertEquals("This is a result, not an error. The arcs it found didn't help on hidden rows.", plain(words(report).message()));
	}

	/** Fifteen columns of tables without a date in the test: six names, and the rest on a click and in the export. */
	@Test
	public void manyUntestedColumnsAreCounted() throws Exception {
		QualityWords say = words(report("flights"));
		String untested = card(say, "Not tested on later months");
		assertTrue(untested, untested.startsWith("year, type, manufacturer, model, engines, seats\nplanes and weather have no date in this test. We assume these values were known from the start.\n"
				+ "weather has dates too, in weather.time_hour, but a test can use only one column of dates."));
		assertTrue(untested, untested.endsWith("Order the rows by weather.time_hour, in Columns, only if it says when the things that you want to predict happened."));
		assertEquals(9, say.notNamed());
		assertTrue(plain(say.cards(true).get(0).get(1)).contains("wind_speed, precip, pressure and visib\n"));
		assertTrue(card(say, "Is it better than a simple rule?").startsWith("Worse for late. It is compared with a simpler method"));
		assertEquals("Don't rely on this model to predict late. For late, the test doesn't show that it does better than the column's overall frequencies.", plain(say.message()));
	}

	/** An arc between shared tables is halved for each: its lowest count is the one shown, and the arcs found least often come first. */
	@Test
	public void theArcsFoundLeastOftenAreNamed() throws Exception {
		JSONObject report = report("many-regions");
		String half = "{'found': %d, 'of': ['%s'], 'unit': 'group', 'kept': %s}";
		String[] halves = { "[" + String.format(half, 19, "Region", "0.5") + "]", "[" + String.format(half, 20, "Region", "0.5") + "," + String.format(half, 3, "Region", "0.25") + "]",
				"[" + String.format(half, 11, "Region", "0.5") + "]", "[" + String.format(half, 18, "Region", "0.5") + "]", "[]" };
		JSONArray arcs = new JSONArray();
		for (int i = 0; i < halves.length; i++) {
			arcs.put(json("{'parent': 'T.a" + i + "', 'child': 'T.b', 'halves': " + halves[i] + "}"));
		}
		String said = card(words(report.put("arcs", arcs)), "Would it learn this again?");
		assertTrue(said, said.startsWith("None of the 4 arcs was found in all 20 random halves of Region. Least often: a1 → b (3, each with about 25% of the rows), a2 → b (11) and a3 → b (18).\n"
				+ "1 arc has no count: its tables have too few rows to halve."));
	}

	/** <i>No better</i> counts as zero, whatever its last digits say. */
	@Test
	public void theLargestGainIsFirstAndNoBetterIsZero() throws Exception {
		JSONObject report = report("few-regions");
		column(report, "Region.Weather").put("given_all", json("{'mean': -0.9, 'low': -1, 'high': 0}"));
		List<Column> tested = words(report).results.tested();
		assertEquals("Region.Weather", tested.get(5).name);
		assertEquals("Report.ImageTypeReport", tested.get(6).name);
	}

	/** In a window, a text that gets another width asks for another layout, since its height may no longer fit. */
	@Test
	public void aTextWithAnotherWidthIsLaidOutAgain() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				final int[] asked = { 0 };
				javax.swing.RepaintManager old = javax.swing.RepaintManager.currentManager(null);
				javax.swing.RepaintManager.setCurrentManager(new javax.swing.RepaintManager() {
					@Override
					public synchronized void addInvalidComponent(javax.swing.JComponent c) {
						asked[0]++;
					}
				});
				try {
					JLabel text = Ui.flowing("one two three", 0, Ui.BODY, Color.BLACK);
					Ui.panel(new java.awt.BorderLayout()).add(text);
					asked[0] = 0;
					text.setBounds(0, 0, 40, 20);
					assertEquals(1, asked[0]);
					text.setBounds(0, 5, 40, 30);
					assertEquals("the same width", 1, asked[0]);
				} finally {
					javax.swing.RepaintManager.setCurrentManager(old);
				}
				return null;
			}
		});
	}

	/** From the second use on, and from the first arc that was left out, with dates and without. */
	@Test
	public void aScoreThatIsNoLongerIndependentSaysSo() throws Exception {
		for (String name : new String[] { "many-regions", "by-month" }) {
			JSONObject report = report(name).put("test_uses", 3);
			QualityWords say = words(report);
			assertTrue(name, say.isUsedAgain());
			assertEquals(name, "The test rows were used 3 times on this computer: the score is no longer independent.", say.status());
			assertTrue(name, say.notes().get(0).startsWith("These rows were used for 3 tests on this computer, each with different choices."));
			report.put("test_uses", 1).put("arc_choices", new JSONArray().put(json("{'choice': 'keep'}")));
			assertFalse(name, words(report).isUsedAgain());
			report.put("arc_choices", new JSONArray().put(json("{'choice': 'remove', 'not_used': 'other choice'}")));
			assertFalse(name + ": it had nothing to say in this run", words(report).isUsedAgain());
			report.put("arc_choices", new JSONArray().put(json("{'choice': 'remove'}")));
			say = words(report);
			assertTrue(name, say.isUsedAgain());
			assertEquals(name, "You left out an arc: the score is no longer independent.", say.status());
			assertTrue(name, say.notes().get(0).contains("so the score is no longer an independent test"));
			assertFalse(name, say.line().contains("tested once"));
			report.put("test_uses", JSONObject.NULL).remove("arc_choices");
			assertEquals(name, "This test couldn't be counted, so the score may not be independent.", words(report).status());
		}
		assertEquals("Test, used 3 times on this computer", words(report("by-month").put("test_uses", 3)).strip().get(1).title);
	}

	@Test
	public void picksThatCannotBeCountedSaySo() throws Exception {
		JSONObject report = report("flights");
		column(report, "flights.distance").getJSONArray("picks").getJSONObject(1).put("found", JSONObject.NULL);
		QualityWords say = words(report);
		Column distance = tested(say, "flights.distance");
		assertEquals("Not available for this group: the test rounds cut the numbers into different groups. Picking 190 at random finds about 63.", QualityWords.plain(say.pick(distance, 1)));
		assertEquals("Of the 190 rows it ranked highest, 172 had up to 711. Picking 190 at random finds about 63.", QualityWords.plain(say.pick(distance, 0)));
		assertEquals(Arrays.asList("distance", "711 to 1,076", "190", "Not available for this group", "about 63"), say.pickCells(distance, 1));
	}

	/** Two tables with a column of the same name: only then is the table shown. */
	@Test
	public void aNameThatTwoTablesHaveIsShownWithItsTable() throws Exception {
		JSONObject report = report("many-regions");
		column(report, "Region.Weather").put("column", "Region.GISReport");
		QualityWords say = words(report);
		assertEquals("Region.GISReport", say.name("Region.GISReport"));
		assertEquals("Report.GISReport", say.name("Report.GISReport"));
		assertEquals("Speed", say.name("Object_TimeStep.Speed"));
	}

	/** What else the program can say about the rows and the dates is on the page too. */
	@Test
	public void theNotesSayWhatWasLeftOut() throws Exception {
		JSONObject report = report("by-month");
		report.getJSONObject("dates").put("new_values", new JSONArray().put(json("{'column': 'Report.MTI', 'examples': ['a', 'b', 'c'], 'values': 5, 'rows': 12}")))
				.put("not_read", json("{'Report': 1}")).put("links_later", json("{'Report': 4}"));
		report.getJSONObject("check").put("rows_left_out", 1).put("links_not_used", new JSONArray().put("Report.Object"));
		String notes = plain(words(report).notes());
		for (String said : new String[] { "New in the later months: a, b, c and 2 more of MTI (12 rows). The model had never seen them.", "The date of 1 row of Report is empty, or can't be read.",
				"The test didn't learn from 4 rows of Report:", "1 row of your tables was left out: check/import-report.md", "Links that weren't used: Report.Object.",
				"The model you save is learned again on all your months", "the other rows of the same months" }) {
			assertTrue(said + "\n" + notes, notes.contains(said));
		}
	}

	/** Dates that weren't used, or couldn't be. */
	@Test
	public void withoutATestOnLaterRowsThePageSaysWhy() throws Exception {
		JSONObject report = report("many-regions");
		report.put("dates", json("{'split': 'not-used', 'column': null, 'others': ['Report.Day'], 'unit': null}"));
		QualityWords say = words(report);
		assertEquals("Not tested on later rows", say.headline());
		assertTrue(say.line(), say.line().startsWith("On rows hidden at random: it predicts 6 of your 7 columns better than their overall frequencies."));
		assertEquals("Your tables have dates (Report.Day), and you chose not to use them.", say.status());
		report.put("dates", json("{'split': 'one-period', 'column': 'Report.Day', 'others': [], 'unit': 'week'}"));
		say = words(report);
		assertTrue(say.headline().startsWith("It predicts 6 of your 7"));
		assertTrue(say.status().startsWith("All your rows are from one week"));
		report.put("dates", json("{'split': 'one-period', 'column': 'Report.Day', 'others': [], 'unit': null}"));
		assertTrue(words(report).status().startsWith("No date in Report.Day can be read"));
	}

	@Test
	public void aTestThatCouldNotBeMadeHasNoCards() throws Exception {
		JSONObject report = report("many-regions");
		for (Object c : report.getJSONArray("columns")) {
			((JSONObject) c).put("rows", 0).put("groups", 0).put("label", "untested").put("label_from_parents", "untested").put("picks", new JSONArray()).remove("given_all");
		}
		QualityWords say = words(report);
		assertEquals("This model is untested: all the rows are linked to each other, so none can be hidden", say.headline());
		assertTrue(say.cards(false).isEmpty());
		assertNull(say.message());
		assertEquals(" ", say.status());
		assertTrue("the export still names the columns", QualityExport.markdown(say, "x").contains("| Weather | Not tested | – | no rows |"));
	}

	// ---- both languages

	/** Every text of the page can be made in both languages: no key is missing, and no lone apostrophe swallows a value. */
	@Test
	public void everyTextIsWholeInBothLanguages() throws Exception {
		for (Locale locale : new Locale[] { Locale.US, PT }) {
			ResourceBundle b = bundle(locale);
			for (String key : b.keySet()) {
				if (key.startsWith("quality.")) {
					String text = b.getString(key);
					assertFalse(key + ": a lone apostrophe", text.replace("''", "").contains("'"));
					assertEquals(key + ": bold is closed", text.split("<b>", -1).length, text.split("</b>", -1).length);
				}
			}
			for (String name : REPORTS) {
				for (String unit : new String[] { "month", "week", "day" }) {
					JSONObject report = report(name);
					if (!report.isNull("dates")) {
						JSONObject dates = report.getJSONObject("dates").put("unit", unit);
						for (Object p : dates.getJSONArray("periods")) {
							((JSONObject) p).put("period", ((JSONObject) p).getString("period") + ("month".equals(unit) ? "" : "-15"));
						}
					}
					for (int uses = 1; uses < 3; uses++) {
						QualityWords say = words(report.put("test_uses", uses), locale);
						String text = say.status() + QualityExport.markdown(say, "tables");
						assertFalse(name + " " + unit + "\n" + text, text.matches("(?s).*(\\{\\d|null|<b>|\\.month|\\.week|\\.day|  \\w).*".replace("|  \\w", "")));
					}
				}
			}
		}
	}

	@Test
	public void portugueseHasItsOwnNumbersAndMonths() throws Exception {
		QualityWords say = words(report("by-month"), PT);
		assertEquals("Nos meses seguintes, prevê 2 de 3 colunas melhor que as frequências gerais", say.headline());
		assertEquals("janeiro a abril de 2024 · 240 linhas de Report em 119 dias", plain(say.strip().get(0)));
		assertEquals("−0,59  (−0,80 a −0,36)", say.gain(tested(say, "Report.ImageTypeReport")));
		assertEquals("Ganho (faixa de 98,3%)", say.gainHead());
	}

	// ---- the export

	@Test
	public void theExportHasTheNumbersOfThePage() throws Exception {
		JSONObject report = report("flights");
		QualityWords say = words(report);
		String md = QualityExport.markdown(say, "flights"), html = QualityExport.html(say, "flights", Locale.US);
		assertTrue(md, md.startsWith("# On later months, it predicts 4 of 5 columns better than their overall frequencies\n\nMEBN Learning, flights\n"));
		assertTrue(html, html.contains("<h1>On later months, it predicts 4 of 5 columns better than their overall frequencies</h1>"));
		for (Column c : say.results.columns) {
			assertTrue(c.name, md.contains("| " + QualityWords.markdown(say.name(c.name)) + " | " + say.label(c) + " | " + say.gain(c) + " | " + say.testedOn(c) + " | " + say.random(c) + " |"));
			assertTrue(c.name, html.contains("<td>" + say.name(c.name) + "</td><td>" + say.label(c) + "</td><td>" + say.gain(c) + "</td><td>" + say.testedOn(c) + "</td><td>" + say.random(c) + "</td>"));
		}
		for (Column c : say.pickColumns()) {
			for (int i = 0; i < c.picks.size(); i++) {
				assertTrue(c.name, html.contains("<td>" + String.join("</td><td>", say.pickCells(c, i)) + "</td>"));
			}
		}
		List<String> shown = new ArrayList<String>(say.message().text);
		shown.addAll(say.notes());
		for (List<Card> row : say.cards(true)) {
			for (Card c : row) {
				shown.addAll(c.text);
			}
		}
		for (String text : shown) {
			assertTrue(text, md.contains(QualityWords.markdown(text)));
			assertTrue(text, html.contains("<p>" + QualityWords.html(text) + "</p>"));
		}
		assertTrue("every untested column", md.contains("wind\\_speed, precip, pressure and visib**"));
	}

	/** A user's names and values can look like HTML, Markdown or a pattern; they are shown as they are. */
	@Test
	public void namesAreShownAsTheyAre() throws Exception {
		JSONObject report = report("many-regions");
		column(report, "Region.Weather").put("column", "Region.<i>a|b*{0}'s");
		column(report, "Region.TerrainType").getJSONArray("picks").getJSONObject(0).put("value", "<b>x</b>");
		QualityWords say = words(report);
		String md = QualityExport.markdown(say, "a<b"), html = QualityExport.html(say, "a<b", Locale.US);
		assertTrue(plain(say.message()).startsWith("Don't rely on this model to predict <i>a|b*{0}'s. It found"));
		assertTrue(md, md.contains("| \\<i\\>a\\|b\\*{0}'s | No better |"));
		assertFalse(html, html.contains("<i>"));
		assertTrue(html, html.contains("<td>&lt;b&gt;x&lt;/b&gt;</td>"));
		assertTrue(html, html.contains("MEBN Learning, a&lt;b"));
	}

	@Test
	public void theKindOfFileDecidesItsEnding() {
		File dir = new File("d");
		assertEquals(new File(dir, "a.html"), QualitySaver.named(new File(dir, "a"), false));
		assertEquals(new File(dir, "a.md"), QualitySaver.named(new File(dir, "a.html"), true));
		assertEquals(new File(dir, "v1.2.md"), QualitySaver.named(new File(dir, "v1.2"), true));
		assertEquals(new File(dir, "a.HTM"), QualitySaver.named(new File(dir, "a.HTM"), false));
		assertTrue(PageExport.isMarkdown(new File("A.MD")));
		assertFalse(PageExport.isMarkdown(new File("a.html")));
	}

	/** A file is only replaced on <i>Replace</i>; Enter alone cancels. */
	@Test
	public void replacingAFileIsNotTheDefault() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				JOptionPane question = QualitySaver.replace(bundle(Locale.US), Locale.US, "<b>a.md");
				assertEquals(Arrays.<Object>asList("Replace", "Cancel"), Arrays.asList(question.getOptions()));
				assertEquals("Cancel", question.getInitialValue());
				assertEquals("<b>a.md exists already. Replace it?", ((JLabel) question.getMessage()).getText());
				assertNull("a name isn't HTML", ((JLabel) question.getMessage()).getClientProperty("html"));
				assertEquals(Arrays.<Object>asList("Substituir", "Cancelar"), Arrays.asList(QualitySaver.replace(bundle(PT), PT, "a").getOptions()));
				return null;
			}
		});
	}

	// ---- the page in its window

	private static <T> T onSwing(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	/** Runs a check with the window of a finished run open on its Quality page. */
	private void open(final String reportJson, final Check check) throws Exception {
		final File dir = tmp.newFolder();
		Files.write(new File(dir, "report.json").toPath(), reportJson.getBytes(StandardCharsets.UTF_8));
		final ProgramLocator locator = new ProgramLocator(prefs, tmp.newFolder().getPath(), false);
		final LearningWindow w = onSwing(new Callable<LearningWindow>() {
			public LearningWindow call() {
				return new LearningWindow(bundle(Locale.US), new NoHost(), locator, new RunFolders(new File(dir, "runs.jsonl")));
			}
		});
		final String reading = bundle(Locale.US).getString("readingRuns");
		for (long end = System.currentTimeMillis() + 20000; reading.equals(onSwing(new Callable<String>() {
			public String call() {
				return ((JLabel) Ui.named(w, "startStatus")).getText();
			}
		})); Thread.sleep(5)) { // its start page needs the settings, which go with the test
			assertTrue("the runs were read", System.currentTimeMillis() < end);
		}
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				RunModel m = new RunModel(LearningPaths.OWN_DATA, "my tables");
				m.replay(Arrays.asList(ProgressEvent.parse("{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}")));
				w.open(m, new RunFolder(dir));
				assertEquals("own.quality", w.getStep().getId());
				paint(w, 1200);
				check.on(w, dir);
				return null;
			}
		});
	}

	private interface Check {
		void on(LearningWindow w, File dir) throws Exception;
	}

	static class NoHost implements WindowHost {
		public File openMTheory() {
			return null;
		}

		public void checkLearner(File mtheory) {
		}

		public void showCheck(RunFolder folder, String name) {
		}

		public void openLearned(File ubf, String name) {
		}

		public void browse(String url) {
		}

		public void openFolder(File dir) {
		}
	}

	/** Lays out until no text changes its height any more, as a window on the screen does by itself. */
	private static BufferedImage paint(LearningWindow w, int width) {
		w.setSize(width, 1000);
		for (int i = 0; i < 5; i++) {
			invalidate(w);
			layOut(w);
		}
		BufferedImage image = new BufferedImage(width, 1000, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		w.printAll(g);
		g.dispose();
		return image;
	}

	private static void invalidate(Container c) {
		for (Component x : c.getComponents()) {
			if (x instanceof Container) {
				invalidate((Container) x);
			}
		}
		c.invalidate();
	}

	private static void layOut(Container c) {
		c.doLayout();
		for (Component x : c.getComponents()) {
			if (x instanceof Container) {
				layOut((Container) x);
			}
		}
	}

	private static String said(LearningWindow w, String name) {
		return Ui.named(w, name).getAccessibleContext().getAccessibleName();
	}

	private static String status(LearningWindow w) {
		return ((JLabel) Ui.named(w, "status")).getText();
	}

	private static void click(LearningWindow w, String name) {
		((AbstractButton) Ui.named(w, name)).doClick(0);
	}

	private static List<String> texts(Container c) {
		List<String> all = new ArrayList<String>();
		for (Component x : c.getComponents()) {
			if (x instanceof JLabel) {
				all.add(x.getAccessibleContext().getAccessibleName());
			}
			if (x instanceof Container) {
				all.addAll(texts((Container) x));
			}
		}
		return all;
	}

	@Test
	public void theWindowShowsTheTableAndAnswersPicks() throws Exception {
		open(resource("flights.json"), new Check() {
			public void on(LearningWindow w, File dir) {
				assertEquals("On later months, it predicts 4 of 5 columns better than their overall frequencies", said(w, "qualityHeadline"));
				JTable table = (JTable) Ui.named(w, "qualityTable");
				assertEquals("only tested columns", 5, table.getRowCount());
				assertEquals("carrier", table.getValueAt(0, 0));
				assertEquals("1.12  (1.07 to 1.16)", table.getValueAt(0, 2));
				Component first = table.prepareRenderer(table.getCellRenderer(0, 0), 0, 0);
				assertEquals("carrier, better, gain 1.12, from 1.07 to 1.16", first.getAccessibleContext().getAccessibleName());
				assertEquals("Of the 190 rows it ranked highest, 181 had B6. Picking 190 at random finds about 35.", said(w, "pickAnswer"));
				assertFalse(Ui.named(w, "pickLimit").isVisible());
				((JComboBox<?>) Ui.named(w, "pickColumn")).setSelectedItem("distance");
				((JComboBox<?>) Ui.named(w, "pickValue")).setSelectedIndex(2);
				assertEquals("Of the 190 rows it ranked highest, 190 had over 1,076. Picking 190 at random finds about 64.", said(w, "pickAnswer"));
				assertTrue(Ui.named(w, "pickLimit").isVisible());
				((JComboBox<?>) Ui.named(w, "pickColumn")).setSelectedItem("carrier");
				assertEquals("another column starts at its first value", "B6", ((JComboBox<?>) Ui.named(w, "pickValue")).getSelectedItem());
				((JComboBox<?>) Ui.named(w, "pickColumn")).setSelectedItem("distance");
				((JComboBox<?>) Ui.named(w, "pickValue")).setSelectedIndex(2);
				assertEquals("in line with the names", 0, ((AbstractButton) Ui.named(w, "moreUntested")).getInsets().left);
				assertEquals("the keyboard goes on to the next control", "pickColumn", ((QualityPage) Ui.named(w, "qualityPage")).afterTheList().getName());
				click(w, "moreUntested");
				assertNull("the whole list is open", Ui.named(w, "moreUntested"));
				assertTrue(texts((Container) Ui.named(w, "qualityCards")).toString().contains("pressure and visib"));
				assertEquals("the answer is still there", "over 1,076", ((JComboBox<?>) Ui.named(w, "pickValue")).getSelectedItem());
				Object before = UIManager.get("Panel.background");
				try {
					UIManager.put("Panel.background", new Color(0x1E1E1E));
					SwingUtilities.updateComponentTreeUI(w);
					assertEquals("a new theme keeps the choice", "over 1,076", ((JComboBox<?>) Ui.named(w, "pickValue")).getSelectedItem());
					assertNull("and the open list", Ui.named(w, "moreUntested"));
					assertEquals(Ui.palette().nodeFill(), Ui.named(w, "qualityTable").getBackground());
				} finally {
					UIManager.put("Panel.background", before);
				}
				assertEquals("The test months were used once.", status(w));
				click(w, "main");
				assertEquals("own.review", w.getStep().getId());
			}
		});
	}

	/** Texts wrap at the page's width, and nothing is cut off, in a wide window and in a narrow one. */
	@Test
	public void textsWrapAndKeepTheirHeight() throws Exception {
		open(resource("flights.json"), new Check() {
			public void on(LearningWindow w, File dir) {
				paint(w, 1500);
				int wide = whole((Container) Ui.named(w, "qualityPage"));
				paint(w, 900);
				int narrow = whole((Container) Ui.named(w, "qualityPage"));
				assertTrue("a narrow page is higher: " + narrow + ", not " + wide, narrow > wide);
			}

			private int whole(Container c) {
				int sum = 0;
				for (Component x : c.getComponents()) {
					if (x instanceof JLabel && x.isVisible() && x.getWidth() > 0 && ((JLabel) x).getText() != null && ((JLabel) x).getText().startsWith("<html>")) {
						assertTrue(((JLabel) x).getText() + ": " + x.getHeight() + " of " + x.getPreferredSize().height, x.getHeight() >= x.getPreferredSize().height);
						sum += x.getHeight();
					}
					sum += x instanceof Container ? whole((Container) x) : 0;
				}
				return sum;
			}
		});
	}

	/** The range is drawn on its side of the zero line in the label's colour. */
	@Test
	public void theChartHasTheColoursOfTheLabels() throws Exception {
		open(resource("by-month.json"), new Check() {
			public void on(LearningWindow w, File dir) {
				JTable table = (JTable) Ui.named(w, "qualityTable");
				int better = middle(table, 0, Ui.palette().accent()), worse = middle(table, 2, Ui.palette().warning());
				assertTrue("better is to the right of worse", better > worse);
				assertEquals(Label.WORSE, words(new JSONObject(read(dir))).results.tested().get(2).label);
			}

			private String read(File dir) {
				try {
					return new String(Files.readAllBytes(new File(dir, "report.json").toPath()), StandardCharsets.UTF_8);
				} catch (IOException e) {
					throw new AssertionError(e);
				}
			}

			private int middle(JTable table, int row, Color colour) {
				Component cell = table.prepareRenderer(table.getCellRenderer(row, 4), row, 4);
				cell.setSize(300, 34);
				BufferedImage image = new BufferedImage(300, 34, BufferedImage.TYPE_INT_RGB);
				cell.paint(image.getGraphics());
				long sum = 0, n = 0;
				for (int x = 0; x < 300; x++) {
					if (image.getRGB(x, 17) == colour.getRGB()) {
						sum += x;
						n++;
					}
				}
				assertTrue("row " + row + " is drawn", n > 10);
				return (int) (sum / n);
			}
		});
	}

	@Test
	public void nothingBetterLeadsBackToColumns() throws Exception {
		open(resource("shuffled.json"), new Check() {
			public void on(LearningWindow w, File dir) {
				assertEquals("Back to Columns", ((AbstractButton) Ui.named(w, "main")).getText());
				assertNotNull(Ui.named(w, "review"));
				click(w, "main");
				assertEquals("own.columns", w.getStep().getId());
			}
		});
	}

	@Test
	public void anotherRunStartsWithItsOwnPicks() throws Exception {
		open(report("flights").toString(), new Check() {
			public void on(LearningWindow w, File dir) {
				click(w, "moreUntested");
				((JComboBox<?>) Ui.named(w, "pickColumn")).setSelectedIndex(1);
				RunModel next = new RunModel(LearningPaths.OWN_DATA, "other tables");
				next.replay(Arrays.asList(ProgressEvent.parse("{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}")));
				w.open(next, new RunFolder(dir));
				assertEquals(0, ((JComboBox<?>) Ui.named(w, "pickColumn")).getSelectedIndex());
				assertNotNull("the list of untested columns is short again", Ui.named(w, "moreUntested"));
			}
		});
	}

	@Test
	public void theLinkThatWaitsIsAboveTheTable() throws Exception {
		JSONObject report = report("by-month");
		report.getJSONObject("check").put("links_proposed", new JSONArray().put(json("{'link': 'Object.Location', 'references': 'Region', 'not_learned': []}")));
		open(report.toString(), new Check() {
			public void on(LearningWindow w, File dir) {
				List<String> texts = texts((Container) Ui.named(w, "qualityPage"));
				int waits = -1, learned = -1;
				for (int i = 0; i < texts.size(); i++) {
					waits = texts.get(i).contains("One link waits for your decision") ? i : waits;
					learned = texts.get(i).contains("January to April 2024") && learned < 0 ? i : learned;
				}
				assertTrue(texts.toString(), waits >= 0 && waits < learned);
				assertNotNull(Ui.named(w, "qualityWaiting"));
			}
		});
	}

	@Test
	public void aUsedTestIsAWarning() throws Exception {
		open(report("by-month").put("test_uses", 2).toString(), new Check() {
			public void on(LearningWindow w, File dir) {
				assertTrue(status(w).endsWith("the score is no longer independent."));
				assertEquals(Ui.palette().warning(), Ui.named(w, "status").getForeground());
			}
		});
	}

	@Test
	public void theExportIsSavedOrSaysWhyNot() throws Exception {
		open(resource("many-regions.json"), new Check() {
			public void on(LearningWindow w, final File dir) throws Exception {
				final File[] to = { new File(dir, "q.md") };
				final List<String> proposed = new ArrayList<String>();
				w.saver = new QualitySaver() {
					public File ask(Component over, ResourceBundle words, File file) {
						proposed.add(file.getName());
						return to[0];
					}
				};
				click(w, "export");
				assertEquals("my tables, quality.html", proposed.get(0));
				assertEquals("Saved in " + to[0], status(w));
				assertEquals(QualityExport.markdown(words(report("many-regions")), "my tables"), new String(Files.readAllBytes(to[0].toPath()), StandardCharsets.UTF_8));
				to[0] = new File(new File(dir, "missing"), "q.html");
				click(w, "export");
				assertTrue(status(w), status(w).startsWith(to[0] + " couldn't be written"));
				assertEquals(Ui.palette().warning(), Ui.named(w, "status").getForeground());
				to[0] = null;
				String before = status(w);
				click(w, "export");
				assertEquals("nothing chosen, nothing said", before, status(w));
			}
		});
	}

	@Test
	public void aReportThatCannotBeReadSaysSo() throws Exception {
		for (final String broken : new String[] { "{", "{}", "{\"format\": \"mebn-learning/own-data-report/2\"}", report("by-month").put("level", "high").toString() }) {
			open(broken, new Check() {
				public void on(LearningWindow w, File dir) {
					String said = texts((Container) Ui.named(w, "qualityUnreadable")).toString();
					assertTrue(said, said.contains("The report of this run can't be read. It may have been made with another version of mebn-learning"));
					assertNull("nothing to export", Ui.named(w, "export"));
				}
			});
		}
		try {
			new HeldOutResults(json("{'format': 'other'}"));
			throw new AssertionError("another format was read");
		} catch (JSONException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("other"));
		}
	}
}
