package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JLabel;
import javax.swing.JTable;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.learning.mebn.gui.CheckReview.Drawn;
import unbbayes.learning.mebn.gui.CheckReviewWords.Part;
import unbbayes.learning.mebn.gui.CompareResults.Result;
import unbbayes.learning.mebn.gui.ModelPicture.Look;

/** The page <i>Review</i> of a check of the learner (#3024), with the report and the mapping that the program wrote for the vehicle model with 400 objects. */
public class CheckReviewPageTest {

	private static File resource(String name) throws Exception {
		return new File(CheckReviewPageTest.class.getResource("/compare/" + name).toURI());
	}

	private static JSONObject report() throws Exception {
		return new JSONObject(new String(Files.readAllBytes(resource("vehicle-400.json").toPath()), StandardCharsets.UTF_8));
	}

	private static CheckReviewWords words(JSONObject report, Locale locale) throws Exception {
		return new CheckReviewWords(ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources", locale), locale, new CompareResults(report),
				CheckReview.tables(resource("vehicle-400-mapping.json")), "Vehicle");
	}

	private static CheckReviewWords words(JSONObject report) throws Exception {
		return words(report, Locale.US);
	}

	/** A report with only these arcs, each as parent, child and status. */
	private static JSONObject only(String... arcs) throws Exception {
		JSONObject report = report();
		JSONArray all = new JSONArray();
		for (String arc : arcs) {
			String[] a = arc.split(" ");
			all.put(new JSONObject().put("parent", a[0]).put("child", a[1]).put("status", a[2]).put("path", "steps:1"));
		}
		report.getJSONObject("structure").put("arcs", all).put("unstated_arcs", new JSONArray());
		report.getJSONObject("structure").getJSONObject("repair_effort").put("unstated_arcs", 0);
		return report;
	}

	private static List<String> parts(CheckReviewWords say, String key) {
		List<String> all = new ArrayList<String>();
		for (Part p : say.parts(key)) {
			for (String[] line : p.lines) {
				all.add(p.title + ": " + line[0] + (line[1].isEmpty() ? "" : " | " + line[1]));
			}
		}
		return all;
	}

	private static String texts(Component c) {
		StringBuilder all = new StringBuilder();
		if (c instanceof JLabel && ((JLabel) c).getText() != null) {
			all.append(((JLabel) c).getText().replaceAll("<[^>]*>", "").replace('\u00A0', ' ')).append('\n');
		}
		if (c instanceof Container) {
			for (Component part : ((Container) c).getComponents()) {
				all.append(texts(part));
			}
		}
		return all.toString().replace("&#39;", "'");
	}

	// ---- the model

	@Test
	public void theTitleAndTheLegendCountTheResults() throws Exception {
		CheckReviewWords say = words(report());
		assertEquals("It recovered 4 of the 6 arcs it can express", say.title());
		assertEquals("The learned model, marked with what differs from the original.", say.line());
		assertEquals("[Recovered 4, By another path 1, Missed 1, Added 1, Not learnable 2]", say.legend().values().toString());
		assertEquals("It recovered the only arc it can express", words(only("Weather Speed in_both")).title());
		assertEquals("Everything that the learner can express is as in the original.", words(only("Weather Speed in_both")).line());
		assertEquals("It did not recover the only arc it can express", words(only("Weather Speed missing")).title());
		assertEquals("The original has no arc that the learner can express", words(only("Weather Speed added")).title());
	}

	@Test
	public void parentsComeBeforeTheirChildren() throws Exception {
		assertEquals(Arrays.asList("Region.TerrainType", "Region.Weather", "Object.ObjectType", "Object_TimeStep.Speed", "Report.GISReport", "Report.ImageTypeReport", "Report_TimeStep.MTI"),
				words(report()).model.attributes);
		List<String> turned = words(only("Weather TerrainType added")).model.attributes;
		assertEquals("also within a table", turned.indexOf("Region.TerrainType") - 1, turned.indexOf("Region.Weather"));
		assertEquals("a circle doesn't stop it", 7, words(only("Weather Speed added", "Speed Weather missing", "Speed MTI added", "MTI Weather missing")).model.attributes.size());
	}

	@Test
	public void withoutTheMappingOnlyTheGroupsAreMissing() throws Exception {
		assertTrue(CheckReview.tables(new File("no such file")).isEmpty());
		assertTrue("another file", CheckReview.tables(resource("vehicle-400.json")).isEmpty());
		CheckReview m = new CheckReview(new CompareResults(report()), Collections.<String, String>emptyMap(), "Attributes");
		assertEquals(7, m.attributes.size());
		assertEquals("Attributes.TerrainType", m.attributes.get(0));
		assertEquals(9, m.arcs.size());
	}

	@Test
	public void eachResultHasTheLineOfTheDesign() throws Exception {
		Map<Result, Look> looks = new HashMap<Result, Look>();
		for (Result r : Result.values()) {
			looks.put(r, CheckReviewPage.look(r));
		}
		assertEquals(Look.PLAIN, looks.get(Result.RECOVERED));
		assertEquals(Look.OTHER_PATH, looks.get(Result.OTHER_PATH));
		assertEquals(Look.MISSED, looks.get(Result.MISSED));
		assertEquals(Look.ADDED, looks.get(Result.ADDED));
		assertEquals(Look.ADDED, looks.get(Result.REVERSED));
		assertEquals(Look.NOT_LEARNABLE, CheckReviewPage.look(null));
		assertNull(Look.OTHER_PATH.stroke(false).getDashArray());
		assertNotNull(Look.MISSED.stroke(false).getDashArray());
		assertTrue("dots are shorter than dashes", Look.NOT_LEARNABLE.stroke(false).getDashArray()[0] < Look.MISSED.stroke(false).getDashArray()[0]);
		assertTrue(Look.ADDED.stroke(false).getLineWidth() > Look.PLAIN.stroke(false).getLineWidth());
		assertEquals(Ui.palette().warning(), Look.MISSED.color());
		assertEquals(Ui.palette().accent(), Look.ADDED.color());
		assertEquals(Ui.palette().mutedText(), Look.OTHER_PATH.color());
		assertEquals(Ui.palette().mutedText(), Look.NOT_LEARNABLE.color());
		assertEquals(Ui.palette().arc(), Look.PLAIN.color());
	}

	// ---- what an attribute says

	@Test
	public void anAttributeSaysWhatBecameOfItsArcs() throws Exception {
		CheckReviewWords say = words(report());
		assertEquals(Arrays.asList("Recovered: ObjectType", "– Missed: Weather | Not found in 400 values of ImageTypeReport"), parts(say, "Report.ImageTypeReport"));
		assertEquals(Arrays.asList("+ Added: ObjectType | In the original, MTI depends on Speed, not on this", "∅ Not learnable: Speed"), parts(say, "Report_TimeStep.MTI"));
		assertEquals(Arrays.asList("Recovered: ObjectType", "Recovered: TerrainType", "∅ Not learnable: Itself"), parts(say, "Object_TimeStep.Speed"));
		assertTrue(parts(say, "Region.Weather").isEmpty());
		assertEquals("It depends on nothing, as in the original.", say.noArcs("Region.Weather"));
		assertEquals(Arrays.asList("ImageTypeReport", "7.2%", "Recovered: ObjectType; – Missed: Weather"), say.cells("Report.ImageTypeReport"));
		assertEquals(Arrays.asList("MTI", "–", "+ Added: ObjectType; ∅ Not learnable: Speed"), say.cells("Report_TimeStep.MTI"));
		assertEquals("It depends on nothing, as in the original.", say.cells("Region.Weather").get(2));
	}

	/** A reversed arc is drawn as in the learned model, and both of its ends say so. */
	@Test
	public void aReversedArc() throws Exception {
		CheckReviewWords say = words(only("TerrainType Speed reversed"));
		Drawn a = say.model.arcs.get(0);
		assertEquals("Object_TimeStep.Speed", a.from);
		assertEquals("Region.TerrainType", a.to);
		assertEquals(Arrays.asList("⇄ Reversed: Speed | The original has TerrainType → Speed"), parts(say, "Region.TerrainType"));
		assertEquals(Arrays.asList("⇄ Reversed: TerrainType | The learned model has Speed → TerrainType"), parts(say, "Object_TimeStep.Speed"));
	}

	@Test
	public void conditionsCountAsDifferences() throws Exception {
		JSONObject report = only("TerrainType Speed in_both");
		report.getJSONObject("structure").put("gates",
				new JSONObject().put("missing", new JSONArray().put("Weather")).put("added", new JSONArray().put("GISReport")).put("in_both", new JSONArray().put("TerrainType")));
		CheckReviewWords say = words(report);
		assertEquals(Arrays.asList("– Missed: Its condition | Only in the original"), parts(say, "Region.Weather"));
		assertEquals(Arrays.asList("+ Added: Its condition | Only in the learned model"), parts(say, "Report.GISReport"));
		assertEquals("Region.Weather", say.model.first());
		assertEquals("it has a condition", "No arc leads to it.", say.noArcs("Region.TerrainType"));
	}

	@Test
	public void anArcWithoutANamedParentIsOnlyInTheWords() throws Exception {
		JSONObject report = report();
		report.getJSONObject("structure").getJSONArray("unstated_arcs").getJSONObject(0).put("parent", JSONObject.NULL);
		CheckReviewWords say = words(report);
		assertEquals(8, say.model.arcs.size());
		assertEquals("Not learnable 2", say.legend().get(null));
		assertEquals("No arc leads to it.", say.noArcs("Region.Weather"));
	}

	@Test
	public void theProbabilitiesOrWhyTheyWerentCompared() throws Exception {
		JSONObject report = report(), all = report.getJSONObject("parameters");
		CheckReviewWords say = words(report);
		assertTrue(say.probabilities("Report.ImageTypeReport"), say.probabilities("Report.ImageTypeReport").matches("7% away from the original on average, over 400 values; [0-9]+% at worst\\."));
		assertEquals("Not compared: it belongs to several things at once, such as an object and a time step.", say.probabilities("Object_TimeStep.Speed"));
		all.getJSONObject("Weather").put("ground_nodes", 1).put("kl_infinite", 1);
		all.getJSONObject("GISReport").put("tv_mean", JSONObject.NULL).put("no_learned_node", true);
		all.getJSONObject("ObjectType").put("tv_mean", JSONObject.NULL);
		all.remove("TerrainType");
		report.getJSONObject("unmapped").put("learned", new JSONArray().put("TerrainType"));
		say = words(report);
		assertEquals("5% away from the original, for 1 value. The learned model rules out something that can happen in the original.", say.probabilities("Region.Weather"));
		assertEquals("Not compared: the learned model doesn't have it.", say.probabilities("Report.GISReport"));
		assertEquals("Not compared: no value was drawn.", say.probabilities("Object.ObjectType"));
		assertEquals("Not compared: the original doesn't have it.", say.probabilities("Region.TerrainType"));
	}

	@Test
	public void inPortuguese() throws Exception {
		CheckReviewWords say = words(report(), new Locale("pt"));
		assertEquals("Ele recuperou 4 dos 6 arcos que consegue expressar", say.title());
		assertEquals("[Recuperado 4, Por outro caminho 1, Perdido 1, A mais 1, Não aprendível 2]", say.legend().values().toString());
		assertEquals(Arrays.asList("+ A mais: ObjectType | No original, MTI depende de Speed, e não deste pai", "∅ Não aprendível: Speed"), parts(say, "Report_TimeStep.MTI"));
	}

	// ---- the page

	@Test
	public void aClickOnAnAttributeOrAnArcShowsTheAttribute() throws Exception {
		CheckReviewWords say = words(report());
		CheckReviewPage.Open open = new CheckReviewPage.Open();
		CheckReviewPage page = new CheckReviewPage(say, open);
		ModelPicture p = (ModelPicture) Ui.named(page, "checkReviewPicture");
		p.setSize(p.getPreferredSize());
		press(p, p.cards().get("Region.Weather"));
		assertEquals("Region.Weather", open.attribute);
		String panel = texts(Ui.named(page, "attributePanel"));
		assertTrue(panel, panel.startsWith("Weather\nIt depends on nothing, as in the original.\nProbabilities\n5% away"));
		assertTrue(panel, panel.contains("Can't be learned\nThe original has 2 more arcs that the learner can't express"));
		for (int i = 0; i < say.model.arcs.size(); i++) {
			if (say.model.arcs.get(i).arc != null && say.model.arcs.get(i).arc.result == Result.MISSED) {
				press(p, p.signOf(i));
			}
		}
		assertEquals("Report.ImageTypeReport", open.attribute);
		assertTrue(texts(Ui.named(page, "attributePanel")).startsWith("ImageTypeReport\nRecovered\nObjectType\n– Missed\nWeather\nNot found in 400 values of ImageTypeReport\n"));
	}

	private static void press(ModelPicture p, Rectangle2D at) {
		p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, 0, 0, (int) at.getCenterX(), (int) at.getCenterY(), 1, false, MouseEvent.BUTTON1));
	}

	@Test
	public void theListSaysTheSameForTheKeyboard() throws Exception {
		CheckReviewWords say = words(report());
		CheckReviewPage.Open open = new CheckReviewPage.Open();
		open.list = true;
		CheckReviewPage page = new CheckReviewPage(say, open);
		JTable list = (JTable) Ui.named(page, "checkReviewList");
		assertEquals("Object.ObjectType", open.attribute);
		assertEquals(2, list.getSelectedRow());
		for (int row = 0; row < list.getRowCount(); row++) {
			list.setRowSelectionInterval(row, row);
			assertEquals(say.model.attributes.get(row), open.attribute);
			assertTrue(texts(Ui.named(page, "attributePanel")).startsWith(list.getValueAt(row, 0) + "\n"));
			assertEquals(say.cells(open.attribute).get(2), list.getValueAt(row, 2));
			assertEquals("the chosen row has its colour", Ui.palette().selectionFill(), list.prepareRenderer(list.getCellRenderer(row, 0), row, 0).getBackground());
		}
		assertNull(Ui.named(page, "checkReviewPicture"));
	}

	@Test
	public void aModelWithoutAttributesHasOnlyTheTitle() throws Exception {
		JSONObject report = only();
		report.put("parameters", new JSONObject());
		CheckReviewWords say = new CheckReviewWords(ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources", Locale.US), Locale.US, new CompareResults(report),
				Collections.<String, String>emptyMap(), "Vehicle");
		CheckReviewPage page = new CheckReviewPage(say, new CheckReviewPage.Open());
		assertEquals("The original has no arc that the learner can express\nEverything that the learner can express is as in the original.\n", texts(page));
	}

	/** Two arcs of one attribute that pass the same table don't lie on each other when their results differ. */
	@Test
	public void arcsWithOtherResultsHaveLanesOfTheirOwn() throws Exception {
		List<String> columns = Arrays.asList("A.a", "B.b", "C.c", "C.d");
		for (Look second : new Look[] { Look.MISSED, Look.PLAIN }) {
			ModelPicture p = new ModelPicture(columns, Arrays.asList(new ModelPicture.Arc("A.a", "B.b", "", Look.PLAIN), new ModelPicture.Arc("B.b", "C.c", "", Look.PLAIN),
					new ModelPicture.Arc("A.a", "C.c", "", Look.PLAIN), new ModelPicture.Arc("A.a", "C.d", second == Look.PLAIN ? "" : "–", second)), null);
			double middle = p.cards().get("B.b").getCenterX();
			assertEquals(second.name(), second == Look.PLAIN, Math.abs(at(p, 2, middle) - at(p, 3, middle)) < 5);
		}
	}

	private static double at(ModelPicture p, int arc, double x) {
		for (Line2D piece : ModelPicture.pieces(p.wayOf(arc))) {
			if (Math.min(piece.getX1(), piece.getX2()) <= x && Math.max(piece.getX1(), piece.getX2()) >= x) {
				return piece.getY1();
			}
		}
		throw new AssertionError("it doesn't pass " + x);
	}
}
