package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
		assertTrue("lower case after the colon", say.cells("Object_TimeStep.Speed").get(2).endsWith("; \u2205 Not learnable: itself"));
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
		assertEquals("\u2013 Missed: its condition", say.cells("Region.Weather").get(2));
		assertEquals(Arrays.asList("+ Added: Its condition | Only in the learned model"), parts(say, "Report.GISReport"));
		assertEquals("Region.Weather", say.model.first());
		assertEquals("it has a condition", "No arc leads to it.", say.noArcs("Region.TerrainType"));
	}

	@Test
	public void anArcThatCantBeDrawnIsToldAtItsChild() throws Exception {
		JSONObject report = report();
		JSONArray cannot = report.getJSONObject("structure").getJSONArray("unstated_arcs");
		cannot.put(new JSONObject().put("parent", "sameAddress").put("child", "Weather").put("arc", "x").put("code", "parent-is-given").put("reason", "r")); // a relation, not an attribute
		cannot.put(new JSONObject().put("parent", JSONObject.NULL).put("child", "TerrainType").put("arc", "TerrainType(r) <- ?").put("code", "no-column").put("reason", "r"));
		report.getJSONObject("structure").getJSONObject("repair_effort").put("unstated_arcs", 4);
		CheckReviewWords say = words(report);
		assertEquals(Arrays.asList("\u2205 Not learnable: sameAddress"), parts(say, "Region.Weather"));
		assertEquals("\u2205 Not learnable: sameAddress", say.cells("Region.Weather").get(2));
		assertEquals(Arrays.asList("\u2205 Not learnable: TerrainType(r) <- ?"), parts(say, "Region.TerrainType"));
		assertEquals("\u2205 Not learnable: TerrainType(r) <- ?", say.cells("Region.TerrainType").get(2));
		assertEquals("the picture has two of the four", "Not learnable 2", say.legend().get(null));
		assertEquals("and this names the other two", "Not in the picture: 2 of these arcs. One end isn't an attribute to learn, or has no name.", say.notes().get(say.notes().size() - 1));
		assertEquals("as a whole", 1, words(report()).notes().size());
		report.getJSONObject("structure").put("not_given", new JSONArray().put("Owner"));
		assertTrue("right after these arcs", words(report).notes().get(1).startsWith("Not in the picture"));
		assertTrue(words(report).notes().get(2).startsWith("This population doesn't give Owner."));

		cannot.remove(1);
		cannot.remove(0);
		assertNull("none is drawn", words(report).legend().get(null));
	}

	@Test
	public void longNamesFitInThePanel() throws Exception {
		String name = "isOwnEnterpriseSuspendedForBiddingInProcurement";
		JSONObject report = only(name + " Weather missing");
		report.getJSONObject("structure").put("unstated_arcs", new JSONArray().put(new JSONObject().put("parent", name).put("child", "another_long_name_with_more_than_one_line").put("code", "no-column")));
		CheckReviewPage.Open open = new CheckReviewPage.Open();
		open.attribute = "Attributes." + name;
		CheckReviewPage page = new CheckReviewPage(words(report), open, null);
		List<JLabel> labels = new ArrayList<JLabel>();
		labels((java.awt.Container) Ui.named(page, "attributePanel"), labels);
		int longest = 0;
		for (JLabel l : labels) {
			javax.swing.text.View text = (javax.swing.text.View) l.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey);
			if (text != null) {
				assertTrue(l.getText(), text.getMinimumSpan(javax.swing.text.View.X_AXIS) <= 230);
				longest = Math.max(longest, l.getAccessibleContext().getAccessibleName().indexOf(name));
			}
		}
		assertTrue("a screen reader has the names whole", longest > 0);
		String two = "aNameThatFitsInALine", arc = "anotherNameThatFits";
		report.getJSONObject("structure").put("unstated_arcs", new JSONArray().put(new JSONObject().put("parent", two).put("child", arc).put("code", "no-column")));
		labels.clear();
		labels((java.awt.Container) Ui.named(new CheckReviewPage(words(report), open, null), "attributePanel"), labels);
		boolean whole = false;
		for (JLabel l : labels) {
			whole |= l.getText().contains(two + " \u2192 " + arc);
		}
		assertTrue("an arc ends its line at a space, not inside a name that fits", whole);
		page = new CheckReviewPage(words(report()), new CheckReviewPage.Open(), null);
		assertFalse("a short name stays as it is", ((JLabel) Ui.named(page, "attributeTitle")).getText().contains("<br>"));
	}

	private static void labels(java.awt.Container in, List<JLabel> all) {
		for (java.awt.Component c : in.getComponents()) {
			if (c instanceof JLabel) {
				all.add((JLabel) c);
			} else if (c instanceof java.awt.Container) {
				labels((java.awt.Container) c, all);
			}
		}
	}

	@Test
	public void anOlderReportDoesntSayWhichArcsCantBeLearned() throws Exception {
		JSONObject report = report();
		report.getJSONObject("structure").remove("unstated_arcs"); // the program of 0.2.0 has only their number
		CheckReviewWords say = words(report);
		assertEquals(2, say.model.results.notLearnableCount);
		assertEquals("one may lead to it in the original", "No arc leads to it.", say.noArcs("Region.Weather"));
	}

	@Test
	public void aLargeModelOpensAsAList() throws Exception {
		for (int size : new int[] { 24, 25 }) {
			String[] arcs = new String[size];
			for (int i = 0; i < size; i++) {
				arcs[i] = "TerrainType A" + i % 20 + " " + (i < 20 ? "in_both" : "missing");
			}
			CheckReviewPage page = new CheckReviewPage(words(only(arcs)), new CheckReviewPage.Open(), null);
			assertEquals(size + " arcs", size > 24, Ui.named(page, "checkReviewList") != null);
			assertEquals(size + " arcs", size <= 24, Ui.named(page, "checkReviewPicture") != null);
		}
	}


	@Test
	public void theProbabilitiesOrWhyTheyWerentCompared() throws Exception {
		JSONObject report = report(), all = report.getJSONObject("parameters");
		all.getJSONObject("ImageTypeReport").put("tv_max", .314);
		CheckReviewWords say = words(report);
		assertEquals("7% away from the original on average, over 400 values; 31% at worst.", say.probabilities("Report.ImageTypeReport"));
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
		assertEquals("Ele recuperou 4 dos 6 arcos que consegue representar", say.title());
		assertEquals("[Recuperado 4, Por outro caminho 1, Perdido 1, A mais 1, Não aprendível 2]", say.legend().values().toString());
		assertEquals(Arrays.asList("+ A mais: ObjectType | No original, MTI depende de Speed, e não deste pai", "∅ Não aprendível: Speed"), parts(say, "Report_TimeStep.MTI"));
	}

	// ---- the page

	@Test
	public void aClickOnAnAttributeOrAnArcShowsTheAttribute() throws Exception {
		CheckReviewWords say = words(report());
		CheckReviewPage.Open open = new CheckReviewPage.Open();
		CheckReviewPage page = new CheckReviewPage(say, open, null);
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
		CheckReviewPage page = new CheckReviewPage(say, open, null);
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
		CheckReviewPage page = new CheckReviewPage(say, new CheckReviewPage.Open(), null);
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

	@Test
	public void eachSignLiesOnlyOnItsOwnArc() throws Exception {
		for (Locale locale : new Locale[] { Locale.US, new Locale("pt") }) {
			CheckReviewPage page = new CheckReviewPage(words(report(), locale), new CheckReviewPage.Open(), null);
			ModelPicture p = (ModelPicture) Ui.named(page, "checkReviewPicture");
			CheckReview model = words(report()).model;
			for (int i = 0; i < model.arcs.size(); i++) {
				if (model.arcs.get(i).arc != null && model.arcs.get(i).arc.result == Result.RECOVERED) {
					continue; // it has none
				}
				java.awt.geom.Rectangle2D sign = p.signOf(i);
				for (int k = 0; k < model.arcs.size(); k++) {
					for (Line2D piece : ModelPicture.pieces(p.wayOf(k))) {
						assertTrue(model.arcs.get(i).to + " has its sign on " + model.arcs.get(k).to, k == i || !piece.intersects(sign));
					}
					boolean signed = model.arcs.get(k).arc == null || model.arcs.get(k).arc.result != Result.RECOVERED;
					assertTrue("4 pixels between two signs", k == i || !signed || between(sign, p.signOf(k)) >= 4);
				}
			}
		}
	}

	@Test
	public void signsOfArcsSideBySideAreApart() throws Exception {
		List<String> columns = new ArrayList<String>();
		List<ModelPicture.Arc> arcs = new ArrayList<ModelPicture.Arc>(Arrays.asList(new ModelPicture.Arc("A.0", "B.0", "+", Look.ADDED), new ModelPicture.Arc("B.0", "A.0", "\u2013", Look.MISSED)));
		for (String table : new String[] { "A", "B" }) {
			for (int i = 0; i < 9; i++) {
				columns.add(table + "." + i);
			}
		}
		for (int i = 1; i < 9; i++) { // they make the channel wide enough
			arcs.add(new ModelPicture.Arc("A." + i, "B." + i, "", Look.PLAIN));
		}
		ModelPicture p = new ModelPicture(columns, arcs, null);
		assertTrue("4 pixels: " + p.signOf(0) + " and " + p.signOf(1), p.signOf(1).getX() - p.signOf(0).getMaxX() >= 4 || p.signOf(0).getX() - p.signOf(1).getMaxX() >= 4);
	}

	/** The pixels between two signs, whose ends are round. */
	private static double between(java.awt.geom.Rectangle2D a, java.awt.geom.Rectangle2D b) {
		double aside = Math.abs(a.getCenterX() - b.getCenterX()) - (a.getWidth() + b.getWidth()) / 2 + a.getHeight();
		return Math.hypot(Math.max(0, aside), a.getCenterY() - b.getCenterY()) - a.getHeight();
	}

	@Test
	public void anArcBetweenNeighboursStaysOutOfTheChannel() throws Exception {
		List<String> columns = Arrays.asList("A.a", "A.b", "A.c");
		ModelPicture p = new ModelPicture(columns, Arrays.asList(new ModelPicture.Arc("A.a", "A.b", "+", Look.ADDED), new ModelPicture.Arc("A.c", "A.b", "", Look.PLAIN),
				new ModelPicture.Arc("A.b", "A.a", "\u2205", Look.NOT_LEARNABLE), new ModelPicture.Arc("A.a", "A.c", "", Look.PLAIN)), null);
		java.awt.geom.Rectangle2D a = p.cards().get("A.a"), b = p.cards().get("A.b"), c = p.cards().get("A.c");
		assertEquals("straight down", new java.awt.geom.Rectangle2D.Double(a.getCenterX(), a.getMaxY(), 0, b.getY() - a.getMaxY()), p.wayOf(0).getBounds2D());
		assertEquals("and straight up", new java.awt.geom.Rectangle2D.Double(a.getCenterX(), b.getMaxY(), 0, c.getY() - b.getMaxY()), p.wayOf(1).getBounds2D());
		assertEquals("its sign is in the middle", (a.getMaxY() + b.getY()) / 2, p.signOf(0).getCenterY(), .5);
		assertTrue("the line is seen above and below it", p.signOf(0).getY() - a.getMaxY() > 10 && b.getY() - p.signOf(0).getMaxY() > 10);
		assertTrue("a second one between the same two goes around", p.wayOf(2).getBounds2D().getMaxX() > a.getMaxX() + 20);
		assertTrue("and so does one past a card", p.wayOf(3).getBounds2D().getMaxX() > a.getMaxX() + 20);

		p.setSize(p.getPreferredSize());
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(p.getWidth(), p.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
		p.paint(image.getGraphics());
		int x = (int) a.getCenterX(), y = (int) b.getY() - 9, up = (int) b.getMaxY() + 8;
		for (int aside : new int[] { -2, 2 }) {
			assertEquals("an arrow that points down", Look.ADDED.color().getRGB(), image.getRGB(x + aside, y));
			assertEquals("and one that points up", Look.PLAIN.color().getRGB(), image.getRGB(x + aside, up));
		}

		p = new ModelPicture(columns, Arrays.asList(new ModelPicture.Arc("A.b", "A.b", "\u2205", Look.NOT_LEARNABLE), new ModelPicture.Arc("A.b", "A.c", "+", Look.ADDED),
				new ModelPicture.Arc("A.c", "A.c", "\u2205", Look.NOT_LEARNABLE), new ModelPicture.Arc("A.c", "A.c", "+", Look.ADDED)), null);
		b = p.cards().get("A.b");
		c = p.cards().get("A.c");
		assertTrue("a loop hangs below its column", p.wayOf(0).getBounds2D().getY() == b.getMaxY() && p.signOf(0).getMaxY() < c.getY() && p.signOf(0).getMaxX() < b.getMaxX());
		assertTrue("beside the straight arc", between(p.signOf(0), p.signOf(1)) >= 4);
		assertTrue("also below the last one", p.wayOf(2).getBounds2D().getY() == c.getMaxY() && p.signOf(2).getMaxY() < p.getPreferredSize().height - 20);
		assertTrue("a second loop goes through the channel", p.wayOf(3).getBounds2D().getMaxX() > c.getMaxX() + 20);

		ModelPicture none = new ModelPicture(columns, new ArrayList<ModelPicture.Arc>(), null);
		ModelPicture inside = new ModelPicture(columns, Arrays.asList(new ModelPicture.Arc("A.a", "A.b", "+", Look.ADDED), new ModelPicture.Arc("A.b", "A.b", "+", Look.ADDED)), null);
		assertEquals("they need no channel", none.getPreferredSize().width, inside.getPreferredSize().width);

		ModelPicture own = new ModelPicture(columns, Arrays.asList(new ModelPicture.Arc("A.a", "A.b", "Better", false)), null);
		assertTrue("the picture of the user's own data is as it was", own.wayOf(0).getBounds2D().getMaxX() > own.cards().get("A.a").getMaxX() + 20);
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
