package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.learning.mebn.gui.CompareWords.Card;

/**
 * The page <i>Compare</i> (#3024). {@code compare/vehicle-400.json} is the report that the program wrote for the vehicle model with 400 objects; the cases
 * that such a run doesn't have are changes of it.
 */
public class ComparePageTest {

	private static JSONObject report() throws Exception {
		File f = new File(ComparePageTest.class.getResource("/compare/vehicle-400.json").toURI());
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	private static CompareWords words(JSONObject report, Locale locale) {
		return new CompareWords(ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources", locale), locale, new CompareResults(report), "Vehicle.ubf");
	}

	private static CompareWords words(JSONObject report) {
		return words(report, Locale.US);
	}

	private static JSONObject arc(String parent, String child, String status, String path) {
		return new JSONObject().put("parent", parent).put("child", child).put("status", status).put("path", path);
	}

	private static List<String> values(CompareWords say) {
		List<String> all = new ArrayList<String>();
		for (Card c : say.cards()) {
			all.add(c.value + " | " + c.text);
		}
		return all;
	}

	private static List<String> plain(List<String> notes) {
		List<String> all = new ArrayList<String>();
		for (String n : notes) {
			all.add(PageWords.plain(n));
		}
		return all;
	}

	@Test
	public void theTitleCountsEveryDifferenceAndTheLineNamesThem() throws Exception {
		CompareWords say = words(report());
		assertEquals("4 of 6 arcs recovered, 3 differences", say.headline());
		assertEquals("Against the original: 1 arc by another path, 1 missed, 1 added.", say.line());
		assertEquals(Arrays.asList("4 of 6 | With the same parent and the same path", "4% away | Average over 5 attributes; 7% for the worst",
				"3% apart | Average over 5 questions; 5% for the worst", "3 changes | Building it all yourself would take 6"), values(say));
		assertEquals("One run, seed 7.", say.status());
	}

	@Test
	public void everyArcSaysWhatBecameOfIt() throws Exception {
		CompareWords say = words(report());
		assertEquals(Arrays.asList(Arrays.asList("TerrainType → GISReport", "Recovered", "Same parent, same path"),
				Arrays.asList("ObjectType → ImageTypeReport", "Recovered", "Same parent, same path"), Arrays.asList("ObjectType → Speed", "Recovered", "Same parent, same path"),
				Arrays.asList("TerrainType → Speed", "Recovered", "Same parent, same path"),
				Arrays.asList("TerrainType → ObjectType", "≈ By another path", "Same parent, found through 2 links instead of 1"),
				Arrays.asList("Weather → ImageTypeReport", "– Missed", "Not found in 400 values of ImageTypeReport"),
				Arrays.asList("ObjectType → MTI", "+ Added", "In the original, MTI depends on Speed, not on this")), say.arcRows());
		JSONObject missed = report();
		missed.getJSONObject("structure").put("arcs", new JSONArray().put(arc("TerrainType", "Speed", "missing", "steps:2")));
		assertEquals("Speed isn't compared, but it was drawn", "Not found in 800 values of Speed", words(missed).arcRows().get(0).get(2));
		assertEquals(Arrays.asList("The original has 2 more arcs that the learner can't express, so they are not counted as missed."
				+ " Speed\u00A0→\u00A0Speed: it depends on itself, for example at the step before."
				+ " Speed\u00A0→\u00A0MTI: more than one chain of links leads from one to the other at once."), plain(say.arcNotes()));
	}

	@Test
	public void theProbabilitiesStartWithTheFarthest() throws Exception {
		CompareWords say = words(report());
		List<String> all = new ArrayList<String>();
		for (CompareResults.Attribute a : say.compared()) {
			all.add(a.name + " " + say.percent(a.mean, 1));
		}
		assertEquals(Arrays.asList("ImageTypeReport 7.2%", "Weather 5.3%", "TerrainType 3.6%", "GISReport 3.1%", "ObjectType 1.0%"), all);
		assertEquals(Arrays.asList(
				"MTI and Speed are not in this list: the comparison skips attributes that belong to several things at once, such as an object and a time step."),
				say.probabilityNotes());
	}

	private static String added(JSONObject report, String child) {
		for (List<String> row : words(report).arcRows()) {
			if (row.get(0).endsWith("→ " + child) && row.get(1).equals("+ Added")) {
				return row.get(2);
			}
		}
		return null;
	}

	/** An added arc never says that the learned model lacks the parents beside it, nor that nothing leads to an attribute with a condition. */
	@Test
	public void anAddedArcSaysOnlyWhatTheReportKnowsOfTheOriginal() throws Exception {
		JSONObject r = report(), structure = r.getJSONObject("structure");
		structure.getJSONArray("arcs").put(arc("Weather", "Speed", "added", "steps:2")).put(arc("GISReport", "Weather", "added", "steps:1"));
		assertEquals("beside recovered parents", "In the original, Speed depends on ObjectType, Speed and TerrainType, not on this", added(r, "Speed"));
		assertEquals("In the original, Weather depends on nothing", added(r, "Weather"));
		for (String condition : new String[] { "missing", "in_both" }) {
			structure.put("gates", new JSONObject().put("missing", new JSONArray()).put("added", new JSONArray()).put("in_both", new JSONArray()));
			structure.getJSONObject("gates").put(condition, new JSONArray().put("Weather"));
			assertEquals(condition, "Only in the learned model", added(r, "Weather"));
		}
		structure.getJSONArray("unstated_arcs").getJSONObject(0).put("parent", JSONObject.NULL);
		assertEquals("one parent has no name", "Only in the learned model", added(r, "Speed"));
	}

	@Test
	public void theNotesHaveReasonsOfALaterProgramAndAttributesOfOneModel() throws Exception {
		JSONObject r = report();
		r.getJSONObject("structure").getJSONArray("unstated_arcs").getJSONObject(0).put("code", "from-a-later-version").put("reason", "a reason of its own");
		r.getJSONObject("unmapped").put("original", new JSONArray().put("Colour")).put("learned", new JSONArray().put("Size"));
		CompareWords say = words(r);
		assertTrue(plain(say.arcNotes()).toString(), plain(say.arcNotes()).get(0).contains(": a reason of its own"));
		assertTrue(say.probabilityNotes().contains("Only in the original: Colour."));
		assertTrue(say.probabilityNotes().contains("Only in the learned model: Size."));
	}

	/** What the vehicle model doesn't have: reversed arcs, conditions, arcs added to others, relations as attributes. */
	@Test
	public void theOtherResults() throws Exception {
		JSONObject report = report(), structure = report.getJSONObject("structure");
		structure.put("arcs", new JSONArray().put(arc("A", "B", "reversed", "steps:1")).put(arc("C", "B", "added", "steps:1")).put(arc("D", "E", "added", "steps:1"))
				.put(arc("A", "B", "added", "steps:2")).put(arc("F", "G", "other_path", "f0>").put("learned_path", "<f1")).put(arc("H", "I", "missing", "steps:0")));
		structure.getJSONObject("gates").put("missing", new JSONArray().put("B")).put("added", new JSONArray().put("E"));
		structure.put("not_given", new JSONArray().put("Location").put("Owner"));
		CompareWords say = words(report);
		assertEquals("0 of 3 arcs recovered, 8 differences", say.headline());
		assertEquals("Against the original: 1 arc by another path, 1 missed, 1 reversed, 3 added, 2 other conditions.", say.line());
		assertEquals(Arrays.asList(Arrays.asList("F → G", "≈ By another path", "Same parent, reached another way"), Arrays.asList("H → I", "– Missed", "Only in the original"),
				Arrays.asList("A → B", "⇄ Reversed", "The learned model has B → A"), Arrays.asList("C → B", "+ Added", "In the original, B depends on A, not on this"),
				Arrays.asList("D → E", "+ Added", "In the original, E depends on nothing"), Arrays.asList("A → B", "+ Added", "The original has this parent only by another path"),
				Arrays.asList("The condition of B", "– Missed", "Only in the original"), Arrays.asList("The condition of E", "+ Added", "Only in the learned model")), say.arcRows());
		assertEquals("This population doesn't give Location and Owner. Their values are drawn like those of attributes, so they link nothing.", say.arcNotes().get(1));
	}

	@Test
	public void nothingDiffers() throws Exception {
		JSONObject report = report(), structure = report.getJSONObject("structure");
		structure.put("arcs", new JSONArray().put(arc("A", "B", "in_both", "steps:1"))).put("unstated_arcs", new JSONArray());
		structure.put("repair_effort", new JSONObject().put("distance", 0).put("reference_size", 1).put("unstated_arcs", 0));
		CompareWords say = words(report);
		assertEquals("1 of 1 arc recovered, no differences", say.headline());
		assertEquals("Everything that the learner can express is as in the original.", say.line());
		assertEquals("Nothing | Building it all yourself would take 1", values(say).get(3));
		assertTrue(say.arcNotes().isEmpty());
		structure.put("arcs", new JSONArray().put(arc("A", "B", "added", "steps:1")));
		assertEquals("No arcs to recover, 1 difference", words(report).headline());
		assertEquals("Against the original: 1 arc added.", words(report).line());
		assertEquals("– | The original has none that the learner can express", values(words(report)).get(0));
	}

	/** What the program couldn't compare is said, never left out or shown as no distance. */
	@Test
	public void whatWasntComparedSaysWhy() throws Exception {
		JSONObject report = report(), parameters = report.getJSONObject("parameters"), queries = report.getJSONObject("queries");
		parameters.put("GISReport", new JSONObject().put("ground_nodes", 0).put("no_learned_node", true));
		parameters.put("Weather", new JSONObject().put("ground_nodes", 0).put("tv_mean", JSONObject.NULL));
		parameters.getJSONObject("ObjectType").put("kl_infinite", 3).put("tv_mean", 0.0001);
		report.getJSONObject("unmapped").put("learned", new JSONArray().put("A11_v1"));
		JSONObject error = new JSONObject().put("error", new JSONObject().put("code", "too-large"));
		queries.getJSONObject("q001").put("original", error).remove("tv");
		queries.getJSONObject("q002").put("learned", error).remove("tv");
		queries.getJSONObject("q003").put("learned", error).put("original", error).remove("tv");
		queries.getJSONObject("q004").put("state_mismatch", new JSONObject()).remove("tv");
		CompareWords say = words(report);
		List<String> notes = say.probabilityNotes();
		assertEquals("GISReport is not in this list: the learned model doesn't have it.", notes.get(1));
		assertEquals("Weather is not in this list: no value was drawn.", notes.get(2));
		assertEquals("For ObjectType, the learned model rules out something that can happen in the original.", notes.get(3));
		assertEquals("Only in the learned model: A11_v1.", notes.get(4));
		assertEquals("a small distance isn't none", "under 0.1%", say.percent(say.compared().get(2).mean, 1));
		assertEquals("0.0%", say.percent(0, 1));
		List<String> why = new ArrayList<String>();
		for (CompareResults.Question q : say.results.questions) {
			why.add(q.apart == null ? say.noAnswer(q) : say.percent(q.apart, 1));
		}
		assertEquals(Arrays.asList("The original gave no answer: too-large", "The learned model gave no answer: too-large",
				"Neither gave an answer: too-large for the original, too-large for the learned model", "The two models don't have the same values"), why.subList(1, 5));
		assertEquals("those without an answer are last", "5.3%", why.get(0));
	}

	@Test
	public void aRunWithoutQuestionsAndAnOldReport() throws Exception {
		JSONObject report = report();
		report.put("queries", new JSONObject()).put("queries_not_run", "no Java side (java wasn't found)");
		report.getJSONObject("summary").put("queries", new JSONObject().put("questions", 0).put("not_compared", 0).put("tv_mean", JSONObject.NULL).put("tv_worst", JSONObject.NULL));
		assertEquals("– | The questions weren't asked", values(words(report)).get(2));
		assertEquals(Arrays.asList("The questions weren't asked. mebn-learning says: no Java side (java wasn't found)"), words(report).answerNotes());

		report = report(); // as mebn-learning 0.2.0 wrote it
		report.remove("summary");
		report.getJSONObject("structure").remove("unstated_arcs");
		report.getJSONObject("structure").remove("not_given");
		CompareWords say = words(report);
		assertEquals("– | An older program made this run and didn't work it out", values(say).get(1));
		assertEquals("– | An older program made this run and didn't work it out", values(say).get(2));
		assertEquals("MTI could have other parents that this report doesn't name", "Only in the learned model", say.arcRows().get(6).get(2));
		assertEquals(Arrays.asList("The original has 2 more arcs that the learner can't express, so they are not counted as missed."), say.arcNotes());
	}

	@Test
	public void anotherFileIsRefused() throws Exception {
		for (JSONObject wrong : new JSONObject[] { new JSONObject(), report().put("schema", "mebn-learning/own-data-report/1") }) {
			try {
				new CompareResults(wrong);
			} catch (JSONException e) {
				continue;
			}
			throw new AssertionError("it was read");
		}
		JSONObject later = report();
		later.getJSONObject("structure").getJSONArray("arcs").getJSONObject(0).put("status", "half");
		try {
			new CompareResults(later);
		} catch (JSONException e) {
			assertEquals("unknown status half", e.getMessage());
			return;
		}
		throw new AssertionError("an arc would be missing from the page");
	}

	@Test
	public void inPortuguese() throws Exception {
		CompareWords say = words(report(), new Locale("pt"));
		assertEquals("4 de 6 arcos recuperados, 3 diferenças", say.headline());
		assertEquals("Em relação ao original: 1 arco por outro caminho, 1 perdido, 1 a mais.", say.line());
		assertEquals("4% de distância | Média de 5 atributos; 7% no pior", values(say).get(1));
		assertEquals("7,2%", say.percent(say.compared().get(0).mean, 1));
	}

	@Test
	public void theExportHasEverythingOnThePage() throws Exception {
		JSONObject report = report();
		report.getJSONObject("structure").getJSONArray("arcs").put(arc("a<b", "x|y", "added", "steps:1"));
		CompareWords say = words(report);
		String md = PageExport.markdown(say), html = PageExport.html(say, Locale.US);
		assertTrue(md, md.startsWith("# 4 of 6 arcs recovered, 4 differences\n\nMEBN Learning, Vehicle.ubf. One run, seed 7.\n\nAgainst the original:"));
		assertTrue(md.contains("total variation distance"));
		assertTrue(md, md.contains("| a\\<b → x\\|y | + Added |"));
		assertTrue(md.contains("| ImageTypeReport | 7.2% | "));
		assertTrue(md.contains("| GISReport(0:p195) | 0.7% |"));
		assertTrue(html.contains("<td>a&lt;b → x|y</td><td>+ Added</td>"));
		for (List<String> row : say.arcRows()) {
			for (String cell : row) {
				assertTrue(cell, html.contains("<td>" + PageWords.html(cell) + "</td>"));
			}
		}
		for (List<String> notes : Arrays.asList(say.arcNotes(), say.probabilityNotes())) {
			for (String note : notes) {
				assertTrue(note, html.contains("<p>" + PageWords.html(note) + "</p>"));
			}
		}
	}

	@Test
	public void thePageShowsNamesAsTheyAreAndExplainsTheDistance() throws Exception {
		JSONObject report = report();
		report.getJSONObject("structure").getJSONArray("arcs").put(arc("<html><b>x", "y", "added", "steps:1"));
		ComparePage page = new ComparePage(words(report));
		JTable arcs = (JTable) Ui.named(page, "compareArcs"), probabilities = (JTable) Ui.named(page, "compareProbabilities"), answers = (JTable) Ui.named(page, "compareAnswers");
		assertEquals(8, arcs.getRowCount());
		JLabel cell = (JLabel) arcs.prepareRenderer(arcs.getCellRenderer(7, 0), 7, 0);
		assertEquals("<html><b>x → y", cell.getText());
		assertNull("it isn't read as HTML", cell.getClientProperty("html"));
		JLabel bar = (JLabel) probabilities.prepareRenderer(probabilities.getCellRenderer(0, 2), 0, 2);
		assertTrue(bar.getAccessibleContext().getAccessibleName(), bar.getAccessibleContext().getAccessibleName().matches("[0-9.]+% at worst, over 400 values"));
		assertEquals(5, answers.getRowCount());
		String tip = "How much probability would have to move to make the two equal";
		List<String> tips = new ArrayList<String>();
		tips((Container) Ui.named(page, "compareCards"), tips);
		assertEquals(Arrays.asList(tip, tip, tip, tip), tips);
		for (JTable t : new JTable[] { probabilities, answers }) {
			Component head = t.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(t, "Away", false, false, -1, 1);
			assertEquals(tip, ((JComponent) head).getToolTipText());
			assertFalse(t.isCellEditable(0, 0));
		}
	}

	@Test
	public void theAnswersStartWithTheFarthestAndTheBarsBelowTheOthers() throws Exception {
		CompareWords say = words(report());
		List<String> all = new ArrayList<String>();
		for (CompareResults.Question q : say.results.questions) {
			all.add(CompareWords.question(q) + " " + say.percent(q.apart, 1));
		}
		assertEquals(Arrays.asList("Weather(0:r1) 5.3%", "TerrainType(0:r1) 3.6%", "ObjectType(0:o195) 2.9%", "ImageTypeReport(0:p195) 2.4%", "GISReport(0:p195) 0.7%"), all);
		ComparePage page = new ComparePage(say);
		JTable probabilities = (JTable) Ui.named(page, "compareProbabilities"), answers = (JTable) Ui.named(page, "compareAnswers");
		for (JTable t : new JTable[] { probabilities, answers }) {
			t.setSize(700, 200);
			t.doLayout();
		}
		assertEquals(probabilities.getCellRect(0, 2, true).x, answers.getCellRect(0, 2, true).x);
		assertTrue(answers.getCellRect(0, 2, true).x < 400);
	}

	/** Bars of the same length mean the same distance in both lists, also when one is longer than usual. */
	@Test
	public void bothListsHaveOneScale() throws Exception {
		for (boolean attribute : new boolean[] { true, false }) { // which list has the longest bar
			JSONObject report = report();
			report.getJSONObject("parameters").getJSONObject("Weather").put("tv_mean", attribute ? 0.5 : 0.25);
			report.getJSONObject("queries").getJSONObject("q001").put("tv", attribute ? 0.25 : 0.5);
			ComparePage page = new ComparePage(words(report));
			int weather = bar((JTable) Ui.named(page, "compareProbabilities"), 0), answer = bar((JTable) Ui.named(page, "compareAnswers"), 0);
			int all = attribute ? weather : answer, half = attribute ? answer : weather;
			assertTrue(all + " " + half, all > 380 && all <= 400 && Math.abs(all / 2 - half) < 3);
		}
	}

	/** @return how many dots of the row's middle line the bar has, in a cell of 416 dots */
	private static int bar(JTable t, int row) {
		JLabel cell = (JLabel) t.prepareRenderer(t.getCellRenderer(row, 2), row, 2);
		cell.setSize(426, 28);
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(426, 28, java.awt.image.BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		cell.paint(g);
		g.dispose();
		int dots = 0;
		for (int x = 0; x < 426; x++) {
			dots += image.getRGB(x, 14) == Ui.palette().arc().getRGB() ? 1 : 0;
		}
		return dots;
	}

	private static void tips(Container in, List<String> tips) {
		for (Component c : in.getComponents()) {
			if (c instanceof JComponent && ((JComponent) c).getToolTipText() != null) {
				tips.add(((JComponent) c).getToolTipText());
			}
			if (c instanceof Container) {
				tips((Container) c, tips);
			}
		}
	}
}
