package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.resources.Resources;

/** The page <i>Review</i> (#3022), on four runs of the learning program: a factory, towns, and vehicles in 400 and in 60 regions. */
public class ReviewPageTest {

	private static final Locale PT = new Locale("pt", "BR");
	private static final String[] FILES = { "report.json", "events.jsonl", "learned/theory.json", "check/data/labels.json", "check/data/groups.json" };

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Locale before;
	private final List<String> asked = new ArrayList<String>();
	private boolean canLearn = true, again = true;

	@Before
	public void setUp() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.US);
	}

	@After
	public void tearDown() {
		Locale.setDefault(before);
	}

	// ---- the picture

	@Test
	public void arcsKeepClearOfTitlesCardsAndEachOthersSigns() throws Exception {
		for (String name : new String[] { "factory", "town", "vehicle-400", "vehicle-60" }) {
			ReviewModel model = new ReviewModel(run(name));
			List<ModelPicture.Arc> arcs = new ArrayList<ModelPicture.Arc>();
			for (ReviewModel.Joined a : model.arcs) {
				arcs.add(new ModelPicture.Arc(a.parent, a.child, words(name, Locale.US).sign(a), !a.helps()));
			}
			keepsClear(name, model.columns, arcs);
		}
	}

	@Test
	public void arcsKeepClearInModelsOfEveryShape() throws Exception {
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(seed);
			List<String> columns = new ArrayList<String>();
			int size = 2 + random.nextInt(28), tables = 1 + random.nextInt(6);
			for (int i = 0; i < size; i++) {
				columns.add("Table" + random.nextInt(tables) + "." + (random.nextInt(9) == 0 ? "A column with a very long name " : "C") + i);
			}
			List<ModelPicture.Arc> arcs = new ArrayList<ModelPicture.Arc>();
			for (int child = 1; child < size; child++) {
				for (int k = random.nextInt(4); k > 0; k--) {
					arcs.add(new ModelPicture.Arc(columns.get(random.nextInt(child)), columns.get(child), random.nextBoolean() ? "1.00 ✓" : "0.97 ?  ≥1", random.nextBoolean()));
				}
			}
			keepsClear("seed " + seed, columns, arcs);
		}
	}

	/** A scaled display draws a text a little wider than it is measured, and a name that just fitted was cut: "Regi…" (#3024). */
	@Test
	public void aTablesNameHasRoomToSpare() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				for (String table : new String[] { "Region", "Object_TimeStep", "Report_TimeStep_x" }) {
					ModelPicture p = new ModelPicture(Arrays.asList(table + ".A"), new ArrayList<ModelPicture.Arc>(), null);
					int measured = p.getFontMetrics(p.getFont()).stringWidth(table);
					assertTrue(table + ": " + p.titleRoom(table) + " for " + measured, p.titleRoom(table) >= measured + 7);
				}
				return null;
			}
		});
	}

	/** The names are measured 4 pixels narrower than they are drawn, as on a scaled display. Nothing of a name may be missing in the picture then. */
	@Test
	public void theWholeNameOfATableIsDrawn() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				for (String table : new String[] { "Region", "Weather" }) { // shorter than their cards, so the frame stays as wide
					List<String> columns = Arrays.asList(table + ".A");
					BufferedImage usual = drawn(new ModelPicture(columns, new ArrayList<ModelPicture.Arc>(), null)), scaled = drawn(new ModelPicture(columns, new ArrayList<ModelPicture.Arc>(), null) {
						private static final long serialVersionUID = 1L;

						@Override
						public FontMetrics getFontMetrics(Font font) {
							final FontMetrics drawn = super.getFontMetrics(font);
							return new FontMetrics(font) {
								private static final long serialVersionUID = 1L;

								@Override
								public int stringWidth(String s) {
									return drawn.stringWidth(s) - 4;
								}
							};
						}
					});
					assertArrayEquals(table, usual.getRGB(0, 0, usual.getWidth(), usual.getHeight(), null, 0, usual.getWidth()),
							scaled.getRGB(0, 0, usual.getWidth(), usual.getHeight(), null, 0, usual.getWidth()));
				}
				return null;
			}
		});
	}

	private static BufferedImage drawn(ModelPicture p) {
		p.setSize(400, 200);
		BufferedImage image = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		p.paint(g);
		g.dispose();
		return image;
	}

	static void keepsClear(final String what, final List<String> columns, final List<ModelPicture.Arc> arcs) throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				ModelPicture p = new ModelPicture(columns, arcs, null);
				assertEquals(what, columns.size(), p.cards().size());
				Rectangle2D all = new Rectangle2D.Double(0, 0, p.getPreferredSize().width, p.getPreferredSize().height);
				for (int i = 0; i < arcs.size(); i++) {
					String arc = what + ": " + arcs.get(i).parent + " to " + arcs.get(i).child;
					List<Line2D> pieces = ModelPicture.pieces(p.wayOf(i));
					Rectangle2D bounds = p.wayOf(i).getBounds2D(); // a level arc has no height, and nothing contains a rectangle without one
					assertTrue(arc + " is in the picture", all.contains(bounds.getMinX(), bounds.getMinY()) && all.contains(bounds.getMaxX(), bounds.getMaxY()));
					boolean signed = !arcs.get(i).label.isEmpty();
					assertTrue(arc + " has its sign in the picture", !signed || all.contains(p.signOf(i)));
					for (Map.Entry<String, Rectangle2D> t : p.titles().entrySet()) {
						assertFalse(arc + " crosses the title " + t.getKey(), crosses(pieces, t.getValue()));
					}
					for (Map.Entry<String, Rectangle2D> c : p.cards().entrySet()) {
						assertFalse(arc + " crosses " + c.getKey(), crosses(pieces, inside(c.getValue())));
					}
					assertTrue(arc + " has its sign on it", !signed || crosses(pieces, p.signOf(i)));
				}
				return null;
			}
		});
	}

	/** An arc may touch the edge of a card: it starts and ends there. */
	private static Rectangle2D inside(Rectangle2D r) {
		return new Rectangle2D.Double(r.getX() + 1, r.getY() + 1, r.getWidth() - 2, r.getHeight() - 2);
	}

	private static boolean crosses(List<Line2D> pieces, Rectangle2D r) {
		for (Line2D piece : pieces) {
			if (piece.intersects(r)) {
				return true;
			}
		}
		return false;
	}

	/** The same for a check of the learner, which has arcs without a sign, arcs from a column to itself, and arcs of circles. */
	@Test
	public void arcsOfACheckKeepClearToo() throws Exception {
		ModelPicture.Look[] looks = ModelPicture.Look.values();
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(seed);
			List<String> columns = new ArrayList<String>();
			int size = 1 + random.nextInt(20), tables = 1 + random.nextInt(6);
			for (int i = 0; i < size; i++) {
				columns.add("Table" + random.nextInt(tables) + ".C" + i);
			}
			List<ModelPicture.Arc> arcs = new ArrayList<ModelPicture.Arc>();
			for (int k = random.nextInt(2 * size); k >= 0; k--) {
				ModelPicture.Look look = looks[random.nextInt(looks.length)];
				arcs.add(new ModelPicture.Arc(columns.get(random.nextInt(size)), columns.get(random.nextInt(size)), look == ModelPicture.Look.PLAIN ? "" : "≈", look));
			}
			keepsClear("seed " + seed, columns, arcs);
		}
	}

	@Test
	public void theSignsOfTheRealModelsDontCoverEachOther() throws Exception {
		for (final String name : new String[] { "factory", "town", "vehicle-400", "vehicle-60" }) {
			final ReviewWords say = words(name, Locale.US);
			onSwing(new Callable<Void>() {
				public Void call() {
					ReviewPage page = page(say, new ReviewPage.Open());
					ModelPicture p = (ModelPicture) Ui.named(page, "reviewPicture");
					for (int i = 0; i < say.model.arcs.size(); i++) {
						for (int k = 0; k < i; k++) {
							assertFalse(name + ": the signs of " + i + " and " + k, p.signOf(i).intersects(p.signOf(k)));
						}
					}
					return null;
				}
			});
		}
	}

	/** Also where the sign is long, as in Portuguese: 14 to the edge of each table, and 10 more to its columns. */
	@Test
	public void anArcIsSeenOnBothSidesOfItsSign() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				for (String[] ends : new String[][] { { "House.Paint", "Town.Style" }, { "Town.Style", "House.Paint" } }) {
					for (String sign : new String[] { "1.00 ✓", "1,00 ✓  + comum" }) {
						ModelPicture p = new ModelPicture(Arrays.asList("House.Paint", "Town.Climate", "Town.Style"),
								Arrays.asList(new ModelPicture.Arc(ends[0], ends[1], sign, ModelPicture.Look.PLAIN), new ModelPicture.Arc("Town.Climate", "Town.Style", "1,00 ✓", ModelPicture.Look.PLAIN)), null);
						Rectangle2D parent = p.cards().get(ends[0]), child = p.cards().get(ends[1]), at = p.signOf(0);
						Rectangle2D left = parent.getX() < child.getX() ? parent : child, right = left == parent ? child : parent;
						assertTrue(sign + ", left: " + (at.getX() - left.getMaxX()), at.getX() - left.getMaxX() >= 23.5);
						assertTrue(sign + ", right: " + (right.getX() - at.getMaxX()), right.getX() - at.getMaxX() >= 23.5);
					}
				}
				return null;
			}
		});
	}

	@Test
	public void aClickOnAnArcOrItsSignShowsIt() throws Exception {
		final ReviewWords say = words("factory", Locale.US);
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage page = page(say, new ReviewPage.Open());
				assertEquals("Type → Temperature", text(page, "arcTitle"));
				ModelPicture p = (ModelPicture) Ui.named(page, "reviewPicture");
				p.setSize(p.getPreferredSize());
				Rectangle2D sign = p.signOf(2);
				Point at = new Point((int) sign.getCenterX(), (int) sign.getCenterY());
				assertEquals(2, p.arcAt(at));
				p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, 0, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
				assertEquals("Temperature → Stopped", text(page, "arcTitle"));
				assertEquals("nothing is there", -1, p.arcAt(new Point(1, 1)));
				return null;
			}
		});
	}

	// ---- what an arc says

	@Test
	public void anArcOverManyRowsSaysWhatItLooksAt() throws Exception {
		final ReviewWords say = words("factory", Locale.US);
		ReviewModel.Joined arc = arc(say, "Reading.Temperature", "Machine.Stopped");
		assertEquals("1.00 ✓  ≥1", say.sign(arc));
		assertEquals(Arrays.asList("✓ helps, beyond the column's other arcs     ? not clear that it adds anything", "≥1 looks at many rows, and asks whether at least one has a value"),
				say.legend());
		assertEquals("Whether <b>at least one</b> Reading linked to this Machine has a Temperature <b>over 71.6</b>.", PageWords.html(say.looksAt(arc.ways.get(0))));
		assertEquals("Temperature to Stopped, whether at least one Reading linked to this Machine has a Temperature over 71.6, support 1.00, helps on hidden rows", say.spoken(arc));
		assertEquals("4 arcs learned.", say.status());
		String panel = panelOf(say, arc);
		has(panel, "What it looks at", "Support in your data: 1.00", "Given the column order you chose. It shows dependence, not cause.", "On hidden rows: it helps",
				"Its own gain is 0.14 (0.08 to 0.20). Found in 20 of 20 random halves of Machine.", "Another column could sometimes take this arc's place.",
				"Stopped, with a Temperature over 71.6 in", "at least one|29%|71%|313|none|91%|9%|87", "Machine rows with no Reading count as “none”.", "Remove this arc",
				"Temperature gives the answer away…");
		assertFalse("one parent: the table is all there", panel.contains("All "));
	}

	@Test
	public void aPathThroughAnotherTableAndACategory() throws Exception {
		ReviewWords say = words("vehicle-400", Locale.US);
		ReviewModel.Joined arc = arc(say, "Region.TerrainType", "Object.ObjectType");
		assertEquals("Whether <b>at least one</b> Region linked to this Object through Report has <b>Road</b> as its TerrainType.", PageWords.html(say.looksAt(arc.ways.get(0))));
		assertEquals("ObjectType, with Road as the TerrainType in", say.tableTitle(arc.ways.get(0)));
		assertEquals("by the Report rows that name this row in ReportedObject, then ReportedRegion", say.path(Arrays.asList("~Report.ReportedObject", "Report.ReportedRegion")));
		assertEquals("ObjectType, com TerrainType Road em", words("vehicle-400", new Locale("pt", "BR")).tableTitle(arc.ways.get(0)));
	}

	@Test
	public void manySupportButNotClearThatItHelps() throws Exception {
		ReviewWords say = words("vehicle-60", Locale.US);
		ReviewModel.Joined arc = arc(say, "Object.ObjectType", "Report_TimeStep.MTI");
		assertEquals("0.97 ?", say.sign(arc));
		has(panelOf(say, arc), "By Report, then ReportedObject", "Support in your data: 0.97", "Not clear that it helps on hidden rows",
				"Its own gain is 0.02 (−0.27 to 0.30). That is from only 10 separate groups. High support alone isn't enough. Found in 8 of 20 random halves of Region.",
				"⚠ 1 of 3 rows has under 20 cases. Treat it with caution.", "10 ⚠");
		assertEquals("5 arcs learned. There are too few separate groups to tell which of them help.", say.status());
	}

	@Test
	public void anUntestedArcSaysSo() throws Exception {
		File dir = copy("factory");
		JSONObject report = json(dir, "report.json");
		for (Object a : report.getJSONArray("arcs")) {
			if (((JSONObject) a).getString("child").equals("Alarm.Kind")) {
				((JSONObject) a).put("tested", false).put("helps", false).put("own_gain", JSONObject.NULL);
			}
		}
		write(dir, "report.json", report);
		ReviewWords say = words(dir, Locale.US);
		ReviewModel.Joined arc = arc(say, "Reading.Temperature", "Alarm.Kind");
		assertEquals("1.00 ?", say.sign(arc));
		assertEquals("✓ helps, beyond the column's other arcs     ? not clear that it adds anything, or not tested", say.legend().get(0));
		has(panelOf(say, arc), "Not tested on hidden rows", "No model of the test had this arc: only the model of all rows does. Found in 20 of 20 random halves");
		assertFalse(panelOf(say, arc).contains("Another column could"));
	}

	@Test
	public void aRunBeforeTheSupportWasReportedShowsTheRest() throws Exception {
		File dir = copy("factory");
		JSONObject report = json(dir, "report.json");
		for (Object a : report.getJSONArray("arcs")) {
			((JSONObject) a).remove("support");
			((JSONObject) a).remove("same_rows");
		}
		write(dir, "report.json", report);
		ReviewWords say = words(dir, Locale.US);
		assertEquals("– ✓", say.sign(say.model.arcs.get(0)));
		has(panelOf(say, say.model.arcs.get(0)), "This run doesn't say how much support its arcs have", "On hidden rows: it helps");
	}

	@Test
	public void arcsThatSayTheSameThing() throws Exception {
		File dir = copy("factory");
		JSONObject report = json(dir, "report.json");
		write(dir, "report.json", report.put("same_information", new JSONArray().put("Reading.Temperature")));
		ReviewWords say = words(dir, Locale.US);
		assertEquals("The arcs from Load and Type to Temperature say much the same thing: together they help, and either one may be enough.",
				say.together(arc(say, "Machine.Type", "Reading.Temperature")));
		assertNull(say.together(arc(say, "Reading.Temperature", "Alarm.Kind")));
		write(dir, "report.json", report.put("same_information", new JSONArray()).put("only_together", new JSONArray().put("Reading.Temperature")));
		say = words(dir, Locale.US);
		assertEquals("The arcs from Load and Type to Temperature help together, but it isn't clear how much each one adds.",
				say.together(arc(say, "Reading.Load", "Reading.Temperature")));
	}

	// ---- paths

	@Test
	public void ofTwoPathsThatFitEquallyTheUserPicksOne() throws Exception {
		final ReviewWords say = words("vehicle-400", Locale.US);
		final ReviewPage.Open open = new ReviewPage.Open();
		open.arc = say.model.arcs.indexOf(arc(say, "Region.TerrainType", "Report.GISReport"));
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage page = page(say, open);
				has(texts(Ui.named(page, "arcPanel")), "Two paths fit equally well", "TerrainType by ReportedRegion", "TerrainType by ReportedObject, then Location",
						"They lead every row to the same rows, so the data can't choose. Pick the one that makes sense.");
				AbstractButton first = (AbstractButton) Ui.named(page, "path0"), second = (AbstractButton) Ui.named(page, "path1"), use = (AbstractButton) Ui.named(page, "usePath");
				assertTrue(first.isSelected());
				assertFalse("the model has it already", use.isEnabled());
				second.doClick(0);
				assertTrue(use.isEnabled());
				use.doClick(0);
				first.doClick(0);
				assertFalse(use.isEnabled());
				return null;
			}
		});
		again = false;
		String panel = panelOf(say, say.model.arcs.get(open.arc));
		has(panel, "• TerrainType by ReportedRegion|• TerrainType by ReportedObject, then Location|They lead every row to the same rows, so the data can't choose.|GISReport for each");
		assertEquals(Arrays.asList("use Region.TerrainType to Report.GISReport [Report.ReportedObject, Object.Location]"), asked);
	}

	@Test
	public void theSameColumnThroughTwoLinksIsOneArcWithTheWeakerSign() throws Exception {
		File dir = copy("vehicle-400");
		JSONObject report = json(dir, "report.json"), theory = json(dir, "learned/theory.json");
		JSONObject other = null;
		for (Object a : report.getJSONArray("arcs")) {
			if (((JSONObject) a).getString("child").equals("Report.GISReport")) {
				other = new JSONObject(a.toString()).put("links", new JSONArray().put("Report.ReportedObject").put("Object.Location")).put("support", .41).put("helps", false)
						.put("same_rows", new JSONArray());
				((JSONObject) a).put("same_rows", new JSONArray());
			}
		}
		report.getJSONArray("arcs").put(other);
		JSONObject map = theory.getJSONObject("families").getJSONObject("Report.GISReport").getJSONObject("map");
		map.getJSONArray("features").put(new JSONObject(map.getJSONArray("features").getJSONObject(0).toString()).put("path",
				new JSONArray().put(new JSONObject().put("fk", "Report.ReportedObject").put("fwd", true)).put(new JSONObject().put("fk", "Object.Location").put("fwd", true))));
		JSONArray rows = new JSONArray();
		for (Object row : map.getJSONArray("rows")) {
			for (int i = 0; i < 3; i++) {
				rows.put(new JSONObject(row.toString()));
			}
		}
		map.put("rows", rows);
		write(dir, "report.json", report);
		write(dir, "learned/theory.json", theory);
		ReviewWords say = words(dir, Locale.US);
		assertEquals("one arc for both", 6, say.model.arcs.size());
		ReviewModel.Joined arc = arc(say, "Region.TerrainType", "Report.GISReport");
		assertEquals("0.41 ?", say.sign(arc));
		String panel = panelOf(say, arc);
		has(panel, "By ReportedRegion", "By ReportedObject, then Location", "Support in your data: 1.00", "Support in your data: 0.41", "GISReport for each TerrainType (by ReportedRegion)",
				"When TerrainType (by ReportedObject, then Location) is");
		assertEquals("one for each path", 3, panel.split("Remove this path").length);
	}

	// ---- the table

	@Test
	public void theTableOfTwoParentsStartsWhereMostCasesAre() throws Exception {
		final ReviewWords say = words("factory", Locale.US);
		final ReviewPage.Open open = new ReviewPage.Open();
		open.arc = say.model.arcs.indexOf(arc(say, "Machine.Type", "Reading.Temperature"));
		final ReviewModel.Table table = say.model.tableOf("Reading.Temperature");
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage page = page(say, open);
				String panel = texts(Ui.named(page, "arcPanel"));
				has(panel, "Temperature for each Type", "Temperature also depends on Load, so choose one:", "When Load is", "≤62.33|≤71.6|>71.6|Cases", "All 9 rows…");
				int load = 1 - table.parents.indexOf(say.model.arcs.get(open.arc).ways.get(0));
				JComboBox<?> list = (JComboBox<?>) Ui.named(page, "when" + load);
				long[] cases = new long[3];
				for (ReviewModel.Row r : table.rows) {
					cases[r.of[load]] += r.cases;
				}
				for (long c : cases) {
					assertTrue(cases[list.getSelectedIndex()] >= c);
				}
				String first = texts(Ui.named(page, "arcTable"));
				list.setSelectedIndex((list.getSelectedIndex() + 1) % 3);
				String second = texts(Ui.named(page, "arcTable"));
				assertFalse(first.equals(second));
				int[] chosen = new int[2];
				chosen[load] = list.getSelectedIndex();
				for (ReviewModel.Row r : table.rowsOf(1 - load, chosen)) {
					has(second, say.percent(r.parts[0]) + "|" + say.percent(r.parts[1]) + "|" + say.percent(r.parts[2]) + "|" + say.cases(r));
				}
				((AbstractButton) Ui.named(page, "allRows")).doClick(0);
				return null;
			}
		});
		assertEquals(Arrays.asList("all rows Reading.Temperature"), asked);
	}

	@Test
	public void whatIsPossibleIsNeverShownAsNoneOrAll() throws Exception {
		ReviewWords say = words("factory", Locale.US);
		assertEquals(Arrays.asList("0%", "<1%", "1%", "50%", "99%", ">99%", "100%"),
				Arrays.asList(say.percent(0), say.percent(.0049), say.percent(.006), say.percent(.5), say.percent(.9949), say.percent(.999), say.percent(1)));
	}

	/** The program names the parents' values of each line; the page works them out from the line's place. */
	@Test
	public void everyLineIsForTheValuesThatTheProgramNames() throws Exception {
		int lines = 0;
		for (String name : new String[] { "factory", "town", "vehicle-400", "vehicle-60" }) {
			File dir = copy(name);
			ReviewModel model = new ReviewModel(new RunFolder(dir));
			JSONObject families = json(dir, "learned/theory.json").getJSONObject("families");
			for (String column : model.columns) {
				ReviewModel.Table table = model.tableOf(column);
				JSONArray rows = families.getJSONObject(column).getJSONObject("map").getJSONArray("rows");
				for (int r = 0; r < rows.length() && !table.parents.isEmpty(); r++) {
					String[] parts = rows.getJSONObject(r).getString("label").split(", ");
					assertEquals(table.parents.size(), parts.length);
					for (ReviewModel.Way w : table.parents) {
						int of = table.rows.get(r).of[w.place];
						assertTrue(parts[w.place], parts[w.place].contains(w.facts.parent));
						assertTrue(parts[w.place], w.mostCommon && of == noRow(model, w) ? parts[w.place].startsWith("no ") && parts[w.place].endsWith(" instance") : w.atLeastOne ? parts[w.place].startsWith(of == 0 ? "no " : "some ") && parts[w.place].endsWith(" = " + w.state) : parts[w.place].endsWith(" = " + of));
					}
					lines++;
				}
			}
		}
		assertTrue("lines were compared: " + lines, lines > 30);
	}

	@Test
	public void allRowsAreSortedSearchedAndCopied() throws Exception {
		File dir = copy("factory");
		JSONObject theory = json(dir, "learned/theory.json");
		JSONArray lines = theory.getJSONObject("families").getJSONObject("Reading.Temperature").getJSONObject("map").getJSONArray("rows");
		lines.getJSONObject(0).put("cases", 1200);
		lines.getJSONObject(1).put("cases", 9).put("low", true);
		write(dir, "learned/theory.json", theory);
		final ReviewWords say = words(dir, Locale.US);
		final String[] copied = { null };
		onSwing(new Callable<Void>() {
			public Void call() {
				RowsPanel rows = new RowsPanel(say, "Reading.Temperature", new LearningWindow.Clip() {
					public void put(String text) {
						copied[0] = text;
					}
				});
				JTable t = rows.table;
				assertEquals(9, t.getRowCount());
				int cases = t.getColumnCount() - 1;
				assertEquals("Cases", t.getColumnName(cases));
				t.getRowSorter().toggleSortOrder(cases);
				List<Long> sorted = new ArrayList<Long>();
				for (int i = 0; i < 9; i++) {
					sorted.add(Long.valueOf(t.getValueAt(i, cases).toString().replaceAll("\\D", "")));
				}
				List<Long> right = new ArrayList<Long>(sorted);
				Collections.sort(right);
				assertEquals("as numbers, not as text", right, sorted);
				rows.search.setText("press");
				assertEquals(3, t.getRowCount());
				assertEquals("3 of 9 rows", text(rows, "rowsShown"));
				rows.copy.doClick(0);
				assertEquals("Copied.", text(rows, "rowsShown"));
				rows.search.setText("press nowhere");
				assertEquals(0, t.getRowCount());
				return null;
			}
		});
		String[] text = copied[0].split("\n");
		assertEquals("the heads, and what the search left", 4, text.length);
		assertTrue(text[0], text[0].contains("62.3333 to 71.6") && text[0].endsWith("\tCases"));
		assertTrue(text[1], text[1].contains("Press"));
	}

	// ---- the list

	@Test
	public void theListHasTheWeakestArcFirstAndSpeaksInSentences() throws Exception {
		final ReviewWords say = words("vehicle-60", Locale.US);
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage page = page(say, new ReviewPage.Open());
				((AbstractButton) Ui.named(page, "asList")).doClick(0);
				assertNull(Ui.named(page, "reviewPicture"));
				JTable list = (JTable) Ui.named(page, "reviewList");
				List<String> first = new ArrayList<String>();
				for (int c = 0; c < 4; c++) {
					first.add(String.valueOf(list.getValueAt(0, c)));
				}
				assertEquals(Arrays.asList("TerrainType → ImageTypeReport", "0.89", "? Not clear", "1 of 20"), first);
				Component cell = list.prepareRenderer(list.getCellRenderer(0, 0), 0, 0);
				assertEquals("TerrainType to ImageTypeReport, support 0.89, not clear that it helps on hidden rows", cell.getAccessibleContext().getAccessibleName());
				list.setRowSelectionInterval(1, 1);
				assertEquals("ObjectType → MTI", text(page, "arcTitle"));
				((AbstractButton) Ui.named(page, "asPicture")).doClick(0);
				assertNotNull(Ui.named(page, "reviewPicture"));
				assertEquals("the same arc is still chosen", "ObjectType → MTI", text(page, "arcTitle"));
				return null;
			}
		});
	}

	/** With the keyboard, Java selects the other button of a group without a click: the button <i>List</i> was on, over the picture (#2852). */
	@Test
	public void theArrowKeysChangeBetweenThePictureAndTheList() throws Exception {
		final ReviewWords say = words("vehicle-60", Locale.US);
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage page = page(say, new ReviewPage.Open());
				((AbstractButton) Ui.named(page, "asList")).setSelected(true);
				assertNotNull(Ui.named(page, "reviewList"));
				assertNull(Ui.named(page, "reviewPicture"));
				((AbstractButton) Ui.named(page, "asPicture")).setSelected(true);
				assertNotNull(Ui.named(page, "reviewPicture"));
				return null;
			}
		});
	}

	@Test
	public void aModelWithManyArcsOpensOnTheListToo() throws Exception {
		final ReviewWords say = words("factory", Locale.US);
		while (say.model.arcs.size() < ReviewPage.PICTURE_ARCS) {
			say.model.arcs.add(say.model.arcs.get(0));
		}
		onSwing(new Callable<Void>() {
			public Void call() {
				assertNotNull(Ui.named(page(say, new ReviewPage.Open()), "reviewPicture"));
				say.model.arcs.add(say.model.arcs.get(0));
				assertNotNull(Ui.named(page(say, new ReviewPage.Open()), "reviewList"));
				return null;
			}
		});
	}

	/** Only the longest heads of a table are cut, and the cut ones leave no room unused. */
	@Test
	public void theShortHeadsOfATableKeepTheirWidth() {
		assertEquals("all fit", Integer.MAX_VALUE, ReviewPage.mostFor(new int[] { 50, 90, 60 }, 200));
		assertEquals(80, ReviewPage.mostFor(new int[] { 50, 120, 60, 90 }, 270)); // 50 + 80 + 60 + 80
		assertEquals("never narrower than a percentage", 43, ReviewPage.mostFor(new int[] { 90, 90 }, 60));
	}

	@Test
	public void anArcThatIsNotClearComesBeforeOneThatHelps() throws Exception {
		File dir = copy("factory");
		JSONObject report = json(dir, "report.json");
		for (Object a : report.getJSONArray("arcs")) {
			boolean kind = ((JSONObject) a).getString("child").equals("Alarm.Kind");
			((JSONObject) a).put("helps", !kind).put("support", kind ? 1 : .6);
		}
		write(dir, "report.json", report);
		ReviewWords say = words(dir, Locale.US);
		assertEquals("Alarm.Kind", say.model.arcs.get(say.weakestFirst().get(0)).child);
	}

	/** From the reviews of #3577 and #3272: an old Java part isn't a missing one, and a saved model leaves the mapping behind. */
	@Test
	public void theWordsNameAnOldJavaPartAndTheMapping() {
		ResourceBundle en = new unbbayes.learning.mebn.gui.resources.Resources(), pt = new unbbayes.learning.mebn.gui.resources.Resources_pt();
		for (String key : new String[] { "why.java-side-missing", "reason.java-side-missing" }) {
			assertTrue(en.getString(key), en.getString(key).contains("missing or too old"));
			assertTrue(pt.getString(key), pt.getString(key).contains("falta ou é antiga demais"));
		}
		assertTrue(en.getString("review.save.stays").contains("mapping.json"));
		assertTrue(pt.getString("review.save.stays").contains("mapping.json"));
	}

	@Test
	public void aLargeModelOpensOnTheListAndOneWithoutArcsSaysSo() throws Exception {
		File dir = copy("factory");
		JSONObject theory = json(dir, "learned/theory.json"), labels = json(dir, "check/data/labels.json");
		JSONObject lonely = new JSONObject().put("arcs", new JSONArray()).put("map", new JSONObject().put("features", new JSONArray()).put("rows",
				new JSONArray().put(new JSONObject().put("label", "").put("cases", 400).put("low", false).put("probabilities", new JSONArray().put(.5).put(.5)))));
		for (int i = 0; theory.getJSONObject("families").length() <= ReviewPage.PICTURE; i++) {
			theory.getJSONObject("families").put("Machine.More" + i, lonely);
			theory.getJSONObject("schema").getJSONArray("order").put("Machine.More" + i);
			labels.put("Machine.More" + i, new JSONArray().put("a").put("b"));
		}
		write(dir, "learned/theory.json", theory);
		write(dir, "check/data/labels.json", labels);
		final ReviewWords large = words(dir, Locale.US);
		for (String c : large.model.columns) {
			theory.getJSONObject("families").put(c, lonely);
			labels.put(c, new JSONArray().put("a").put("b"));
		}
		write(dir, "learned/theory.json", theory);
		write(dir, "check/data/labels.json", labels);
		write(dir, "report.json", json(dir, "report.json").put("arcs", new JSONArray()));
		assertTrue(new File(dir, "check/data/groups.json").delete());
		final ReviewWords none = words(dir, Locale.US);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertNotNull(Ui.named(page(large, new ReviewPage.Open()), "reviewList"));
				ReviewPage page = page(none, new ReviewPage.Open());
				assertEquals("It found no arcs. Every column stands alone.", text(page, "reviewLine"));
				assertNotNull(Ui.named(page, "reviewPicture"));
				assertNull(Ui.named(page, "arcPanel"));
				assertEquals("0 arcs learned.", none.status());
				return null;
			}
		});
	}

	// ---- learning again

	@Test
	public void anArcOrAColumnIsLeftOutWhenNothingIsBeingLearned() throws Exception {
		final ReviewWords say = words("factory", Locale.US);
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage page = page(say, new ReviewPage.Open());
				((AbstractButton) Ui.named(page, "remove")).doClick(0);
				((AbstractButton) Ui.named(page, "givesAway")).doClick(0);
				canLearn = false;
				page = page(say, new ReviewPage.Open());
				assertFalse(Ui.named(page, "remove").isEnabled());
				assertFalse(Ui.named(page, "givesAway").isEnabled());
				again = false;
				page = page(say, new ReviewPage.Open());
				assertNull("its tables are gone", Ui.named(page, "remove"));
				assertNull(Ui.named(page, "givesAway"));
				return null;
			}
		});
		assertEquals(Arrays.asList("remove Machine.Type to Reading.Temperature [Reading.Machine]", "leave out Machine.Type"), asked);
	}

	// ---- in Portuguese

	@Test
	public void everythingIsSaidInPortugueseToo() throws Exception {
		for (String name : new String[] { "factory", "town", "vehicle-400", "vehicle-60" }) {
			ReviewWords say = words(name, PT);
			for (ReviewModel.Joined arc : say.model.arcs) {
				String all = panelOf(say, arc) + say.spoken(arc) + say.sign(arc);
				has(all, "Apoio nos seus dados: ", "nas linhas escondidas", "Outra coluna às vezes poderia ficar no lugar deste arco.");
				for (String english : new String[] { "Support", "hidden", "least", "Cases", " the ", "{", "}", "''" }) {
					assertFalse(english + " in " + all, all.contains(english));
				}
			}
		}
		ReviewWords say = words("factory", PT);
		assertEquals("Se <b>ao menos uma</b> linha de Reading ligada a esta linha de Machine tem Temperature <b>acima de 71,6</b>.",
				PageWords.html(say.looksAt(arc(say, "Reading.Temperature", "Machine.Stopped").ways.get(0))));
		assertEquals("4 arcos aprendidos.", say.status());
	}

	// ---- the most common value of many rows (#3684)

	@Test
	public void anArcMayReadTheMostCommonValue() throws Exception {
		final ReviewWords say = words("town", Locale.US);
		ReviewModel.Joined arc = arc(say, "House.Paint", "Town.Style"), others = arc(say, "House.Paint", "House.Door");
		assertEquals("1.00 ✓  most", say.sign(arc));
		assertEquals("1.00 ✓  ≥1", say.sign(arc(say, "Visit.Season", "Town.Festival")));
		assertEquals("<b>most</b> looks at many rows, and takes their most common value", PageWords.html(say.legend().get(2)));
		assertEquals("The <b>most common</b> Paint of the House rows linked to this Town.", PageWords.html(say.looksAt(arc.ways.get(0))));
		assertEquals("The <b>most common</b> Paint of the other House rows with the same town.", PageWords.html(say.looksAt(others.ways.get(0))));
		assertEquals("Paint to Style, the most common Paint of the House rows linked to this Town, support 1.00, helps on hidden rows", say.spoken(arc));
		String panel = panelOf(say, arc);
		has(panel, "What it looks at", "Style for each most common Paint", "Style also depends on Climate, so choose one:", "When Climate is", "|blue|", "|red|", "|white|", "|no House|",
				"If several values are equally common, the first of them in this table counts.", "All 8 rows…");
		assertTrue("in the table's order, and no row last", panel.indexOf("|blue|") < panel.indexOf("|red|") && panel.lastIndexOf("|white|") < panel.indexOf("|no House|"));
		assertFalse(panel.contains("count as “none”"));
		has(panelOf(say, arc(say, "Town.Climate", "Town.Style")), "Style also depends on most common Paint, so choose one:", "When the most common Paint is");
	}

	/** Before, a name had 92 pixels at most, also with room left beside it. One that is still cut has a tooltip. */
	@Test
	public void aLongNameInTheTableTakesTheRoomThatIsLeft() throws Exception {
		File dir = copy("town");
		JSONObject labels = json(dir, "check/data/labels.json");
		labels.getJSONArray("House.Paint").put(1, "red as an old brick");
		write(dir, "check/data/labels.json", labels);
		final ReviewWords say = words(dir, new Locale("pt", "BR"));
		final ReviewModel.Joined arc = arc(say, "House.Paint", "Town.Style");
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage.Open open = new ReviewPage.Open();
				open.arc = say.model.arcs.indexOf(arc);
				Container panel = (Container) Ui.named(page(say, open), "arcPanel");
				JLabel red = label(panel, "red as an old brick"), none = label(panel, "sem House");
				assertTrue(red.getPreferredSize().width + " pixels", red.getPreferredSize().width > 92);
				assertEquals("the whole text is the tooltip", "nenhuma linha de House", plain(none.getToolTipText()));
				Container table = red.getParent().getParent();
				assertTrue("the table fits in the panel: " + table.getPreferredSize().width, table.getPreferredSize().width <= ReviewPage.PANEL - 46);
				return null;
			}
		});
	}

	private static JLabel label(Container in, String text) {
		for (Component c : in.getComponents()) {
			JLabel found = c instanceof JLabel && text.equals(plain(((JLabel) c).getText())) ? (JLabel) c : c instanceof Container ? label((Container) c, text) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void theMostCommonValueMayBeReadThroughAnotherTable() throws Exception {
		File dir = copy("vehicle-400");
		JSONObject theory = json(dir, "learned/theory.json");
		JSONObject map = theory.getJSONObject("families").getJSONObject("Object.ObjectType").getJSONObject("map");
		JSONArray features = map.getJSONArray("features"), rows = map.getJSONArray("rows");
		assertEquals("Region.TerrainType alone", 1, features.length());
		features.getJSONObject(0).put("agg", new JSONArray(Arrays.asList("MODE")));
		while (rows.length() < 4) { // a line for each of the 3 values, and one for no Region
			rows.put(new JSONObject(rows.getJSONObject(0).toString()));
		}
		write(dir, "learned/theory.json", theory);
		ReviewWords english = words(dir, Locale.US), portuguese = words(dir, new Locale("pt", "BR"));
		assertEquals("The <b>most common</b> TerrainType of the Region rows linked to this Object through Report.",
				PageWords.html(english.looksAt(arc(english, "Region.TerrainType", "Object.ObjectType").ways.get(0))));
		assertEquals("O valor <b>mais comum</b> de TerrainType nas linhas de Region ligadas a esta linha de Object por Report.",
				PageWords.html(portuguese.looksAt(arc(portuguese, "Region.TerrainType", "Object.ObjectType").ways.get(0))));
	}

	@Test
	public void allRowsOfAMostCommonValueHaveTheTablesOrder() throws Exception {
		final ReviewWords say = words("town", Locale.US);
		onSwing(new Callable<Void>() {
			public Void call() {
				JTable t = new RowsPanel(say, "Town.Style", null).table;
				int paint = t.getColumnName(0).equals("most common Paint") ? 0 : 1;
				assertEquals("most common Paint", t.getColumnName(paint));
				List<String> values = new ArrayList<String>();
				for (int i = 0; i < 4; i++) {
					values.add(t.getValueAt(i, paint).toString());
				}
				assertEquals(Arrays.asList("blue", "red", "white", "no House"), values);
				assertEquals(8, t.getRowCount());
				return null;
			}
		});
	}

	@Test
	public void theLineBelowThePictureNamesTheLinksWithTooManyRows() throws Exception {
		final ReviewWords say = words("town", Locale.US);
		assertEquals(Arrays.asList("Season to Climate, Style and Festival, over Visit.town: one row of Town has up to 12 linked rows of Visit. With 4 values, at most 8 fit."), say.notTriedLinks());
		onSwing(new Callable<Void>() {
			public Void call() {
				ReviewPage.Open open = new ReviewPage.Open();
				ReviewPage page = page(say, open);
				AbstractButton line = (AbstractButton) Ui.named(page, "notTried");
				assertEquals("The most common value wasn't tried on every link. Show where", line.getText());
				assertFalse(Ui.named(page, "notTriedLinks").isVisible());
				line.doClick(0);
				assertTrue(Ui.named(page, "notTriedLinks").isVisible());
				has(texts(Ui.named(page, "notTriedLinks")), "It needs a table with a place for every linked row", "• Season to Climate, Style and Festival, over Visit.town");
				assertTrue("it stays open when the page is made again", Ui.named(page(say, open), "notTriedLinks").isVisible());
				line.doClick(0);
				assertFalse(Ui.named(page, "notTriedLinks").isVisible());
				return null;
			}
		});
		for (String off : new String[] { "factory", "vehicle-60" }) { // learned without it
			assertNull(words(off, Locale.US).notTried());
			assertFalse(words(off, Locale.US).legend().toString().contains("most common"));
		}
		File two = copy("town");
		JSONObject report = json(two, "report.json");
		JSONArray large = report.getJSONObject("most_common").getJSONArray("too_large");
		large.put(new JSONObject(large.getJSONObject(0).toString()).put("links", new JSONArray(Arrays.asList("Town.county", "~Town.county"))).put("grouped", true).put("states", 3).put("rows_that_fit", 11));
		write(two, "report.json", report);
		assertEquals("The most common value wasn't tried on every link. Show where", words(two, Locale.US).notTried());
		assertEquals("Season to Climate, over Town.county: one row of Town has up to 12 linked rows of Visit. With 3 groups, at most 11 fit.", words(two, Locale.US).notTriedLinks().get(1));
	}

	// ---- in the window

	@Test
	public void theWindowOpensSavesAndGoesOn() throws Exception {
		final File dir = copy("factory");
		write(dir, "learned/learned.owl", "the ontology");
		write(dir, "learned/learned.ubf", "% header\nVersion=0.04\nPrOwl=\"learned.owl\"\n\nMTheory=learned\n");
		final File saved = new File(tmp.newFolder("mine"), "Fábrica 1.ubf");
		final List<String> said = new ArrayList<String>();
		final Preferences prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
		final WindowHost host = new QualityPageTest.NoHost() {
			@Override
			public void openLearned(File ubf, String name) {
				said.add("open " + ubf.getName());
			}
		};
		try {
			final LearningWindow w = onSwing(new Callable<LearningWindow>() {
				public LearningWindow call() {
					return new LearningWindow(ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH), host, new ProgramLocator(prefs, tmp.getRoot().getPath(), false),
							new RunFolders(new File(tmp.getRoot(), "runs")));
				}
			});
			AskPageTest.settle(w);
			onSwing(new Callable<Void>() {
				public Void call() throws Exception {
					w.modelSaver = new ModelSaver() {
						public Choice ask(Component over, ResourceBundle words, File proposed, SaveDataPanel data) {
							said.add("propose " + proposed.getName());
							return new Choice(saved, false);
						}
					};
					w.rowsWindow = new LearningWindow.RowsWindow() {
						public void show(RowsPanel rows, String title) {
							said.add(title);
						}
					};
					RunFolder folder = new RunFolder(dir);
					RunModel m = new RunModel(LearningPaths.OWN_DATA, "my tables");
					m.replay(folder.readEvents());
					w.open(m, folder);
					w.show(m.getPath().steps().get(4));
					assertNotNull(Ui.named(w, "reviewPage"));
					assertEquals("4 arcs learned.", text(w, "status"));
					((AbstractButton) Ui.named(w, "allRows")).doClick(0);
					((AbstractButton) Ui.named(w, "edit")).doClick(0);
					((AbstractButton) Ui.named(w, "save")).doClick(0);
					assertEquals("Saved as " + saved, text(w, "status"));
					assertEquals("Ask a question", ((AbstractButton) Ui.named(w, "main")).getText());
					((AbstractButton) Ui.named(w, "main")).doClick(0);
					assertEquals("own.ask", w.getStep().getId());
					write(dir, "learned/theory.json", "{}");
					w.show(m.getPath().steps().get(4));
					has(texts(Ui.named(w, "reviewUnreadable")), "This run's model can't be shown.");
					w.close();
					return null;
				}
			});
		} finally {
			prefs.removeNode();
		}
		assertEquals(Arrays.asList("Temperature: all 9 rows", "open learned.ubf", "propose my tables.ubf"), said);
		assertArrayEquals("nothing half written is left", new String[] { "Fábrica 1.ubf", "F_brica 1.owl" }, sorted(saved.getParentFile().list()));
		assertEquals("% header\nVersion=0.04\nPrOwl=\"F_brica 1.owl\"\n\nMTheory=learned\n", read(saved));
		assertEquals("the ontology", read(new File(saved.getParentFile(), "F_brica 1.owl")));
	}

	/** Somebody who only gets the file learns nowhere else that an older plug-in opens it, but can't answer (#3684). */
	@Test
	public void theWindowSaysWhichPluginOpensTheModel() throws Exception {
		assertEquals("On another computer, this model needs the MEBN plug-in 1.25.0 or later.", words("town", Locale.US).opensWith());
		assertEquals("Em outro computador, este modelo precisa do plug-in MEBN 1.25.0 ou mais novo.", words("town", new Locale("pt", "BR")).opensWith());
		assertNull(words("factory", Locale.US).opensWith());
		for (final String run : new String[] { "town", "factory" }) {
			final File dir = copy(run);
			final Preferences prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
			try {
				final LearningWindow w = onSwing(new Callable<LearningWindow>() {
					public LearningWindow call() {
						return new LearningWindow(ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH), new QualityPageTest.NoHost(),
								new ProgramLocator(prefs, tmp.getRoot().getPath(), false), new RunFolders(new File(tmp.getRoot(), "runs")));
					}
				});
				AskPageTest.settle(w);
				onSwing(new Callable<Void>() {
					public Void call() throws Exception {
						RunFolder folder = new RunFolder(dir);
						RunModel m = new RunModel(LearningPaths.OWN_DATA, run);
						m.replay(folder.readEvents());
						w.open(m, folder);
						w.show(m.getPath().steps().get(4));
						Component needs = Ui.named(w, "opensWith"), save = Ui.named(w, "save");
						if (run.equals("town")) {
							assertEquals("On another computer, this model needs the MEBN plug-in 1.25.0 or later.", plain(((JLabel) needs).getText()));
							assertSame("above the buttons", save.getParent().getParent(), needs.getParent());
						} else {
							assertNotNull(save);
							assertNull(needs);
						}
						w.close();
						return null;
					}
				});
			} finally {
				prefs.removeNode();
			}
		}
	}

	/** On a small screen, the sentence about the plug-in pushed <i>Ask a question</i> out of the window (#3994, found on Windows with 0.4.0's packages). */
	@Test
	public void theButtonsStayInsideASmallWindow() throws Exception {
		for (final Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			for (final String run : new String[] { "town", "factory", "vehicle-60", "numbers" }) { // the third has a long status, and the last a long line about the MEBN editor
				final File dir = run.equals("numbers") ? withNumbers() : copy(run);
				final Preferences prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
				try {
					final LearningWindow w = onSwing(new Callable<LearningWindow>() {
						public LearningWindow call() {
							return new LearningWindow(ResourceBundle.getBundle(Resources.class.getName(), language), new QualityPageTest.NoHost(),
									new ProgramLocator(prefs, tmp.getRoot().getPath(), false), new RunFolders(new File(tmp.getRoot(), "runs")));
						}
					});
					AskPageTest.settle(w);
					onSwing(new Callable<Void>() {
						public Void call() throws Exception {
							RunFolder folder = new RunFolder(dir);
							RunModel m = new RunModel(LearningPaths.OWN_DATA, run);
							m.replay(folder.readEvents());
							w.open(m, folder);
							for (int step = 2; step <= 4; step++) { // Learn, Quality and Review
								w.show(m.getPath().steps().get(step));
								SmallWindow.check(w, language + ", " + run + ", " + w.getStep().getId());
							}
							assertEquals(run.equals("town") || run.equals("numbers"), Ui.named(w, "opensWith") != null);
							for (String more : new String[] { "asList", "notTried" }) {
								if (Ui.named(w, more) != null) {
									((javax.swing.AbstractButton) Ui.named(w, more)).doClick(0);
									SmallWindow.check(w, language + ", " + run + ", " + more);
								}
							}
							w.close();
							return null;
						}
					});
				} finally {
					prefs.removeNode();
				}
			}
		}
	}

	/** From the review of #3749: a model whose second file can't be written leaves the old model as it was, not half of each. */
	@Test
	public void aModelThatCannotBeSavedLeavesTheOldOne() throws Exception {
		File dir = tmp.newFolder("old");
		File owl = new File(dir, "m.owl"), ubf = new File(dir, "m.ubf");
		write(dir, "m.owl", "old ontology");
		write(dir, "m.ubf", "old model");
		try {
			ModelSaver.put(new File[] { owl, ubf }, new byte[][] { { 1, 2 }, null }); // the second one can't be written
			fail("it was saved");
		} catch (NullPointerException e) {
			// as a full disk would stop it
		}
		assertEquals("old ontology", read(owl));
		assertEquals("old model", read(ubf));
		assertArrayEquals("nothing half written is left", new String[] { "m.ubf", "m.owl" }, sorted(dir.list()));
	}

	/** From the review of #3749: an .owl on its own, perhaps another model's, isn't replaced without a question either. */
	@Test
	public void bothFilesOfAModelAreAskedAbout() throws Exception {
		File dir = tmp.newFolder("there"), ubf = new File(dir, "Fábrica.ubf"), owl = new File(dir, "F_brica.owl");
		SaveDataWords say = new SaveDataWords(ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH), Locale.US);
		assertNull(ModelSaver.replaces(say, ubf, false));
		assertTrue(owl.createNewFile());
		assertEquals("F_brica.owl exists already. Replace it?", ModelSaver.replaces(say, ubf, false));
		assertTrue(ubf.createNewFile());
		assertEquals("Fábrica.ubf and F_brica.owl exist already. Replace them?", ModelSaver.replaces(say, ubf, false));
	}

	private static String[] sorted(String[] names) {
		for (int i = 0; i < names.length; i++) { // a Mac can give the accent as a letter of its own
			names[i] = java.text.Normalizer.normalize(names[i], java.text.Normalizer.Form.NFC);
		}
		Arrays.sort(names, Collections.reverseOrder());
		return names;
	}

	/** @return the factory as mebn-learning 0.5.0 writes it: Load and Temperature are numbers in the model (#3398) */
	private File withNumbers() throws Exception {
		File dir = copy("factory");
		JSONObject groups = json(dir, "check/data/groups.json"), attributes = new JSONObject();
		groups.getJSONObject("Reading.Load").put("smallest", 5.0).put("largest", 100.0);
		groups.getJSONObject("Reading.Temperature").put("smallest", 32.0).put("largest", 99.7);
		write(dir, "check/data/groups.json", groups);
		for (String c : new String[] { "Load", "Temperature" }) {
			attributes.put("Reading." + c, new JSONObject().put("written", "Reading__" + c).put("number", new JSONObject().put("group", "Reading__" + c + "_group").put("whole", false)));
		}
		attributes.put("Machine.Type", new JSONObject().put("written", "Machine__Type"));
		write(dir, "learned/mapping.json", new JSONObject().put("attributes", attributes));
		return dir;
	}

	/** #3400: the card, the list and the line above the buttons say what a number is in the model. */
	@Test
	public void aNumberSaysWhatItWasLearnedFrom() throws Exception {
		File dir = withNumbers();
		ReviewWords say = words(dir, Locale.US), diga = words(dir, PT);
		assertEquals("learned from 32 to 99.7", say.learnedFrom("Reading.Temperature"));
		assertEquals("aprendido de 32 a 99,7", diga.learnedFrom("Reading.Temperature"));
		assertNull(say.learnedFrom("Machine.Type"));
		assertEquals(2, say.cardLines().size());
		has(say.spoken(arc(say, "Reading.Load", "Reading.Temperature")), "Load to Temperature, Load learned from 5 to 100, Temperature learned from 32 to 99.7, support 1.00");
		assertEquals("In the MEBN editor, each number has a second node with its groups, such as Reading__Load_group. It needs the MEBN plug-in 1.26.0 or later.", say.opensWith());
		assertEquals("No editor MEBN, cada número tem um segundo nó com os grupos, como Reading__Load_group. É preciso o plug-in MEBN 1.26.0 ou mais novo.", diga.opensWith());
		assertEquals("the tables stay as they are", words("factory", Locale.US).heads("Reading.Temperature"), say.heads("Reading.Temperature"));
	}

	/** A run of 0.4.0 has only groups in its model, and one of 0.5.0 too where an empty cell is a state. */
	@Test
	public void aModelWithGroupsAloneSaysNothingOfNumbers() throws Exception {
		ReviewWords old = words("factory", Locale.US);
		assertTrue(old.cardLines().isEmpty());
		assertNull(old.opensWith());
		File dir = withNumbers();
		JSONObject mapping = json(dir, "learned/mapping.json");
		mapping.getJSONObject("attributes").getJSONObject("Reading.Load").remove("number");
		write(dir, "learned/mapping.json", mapping);
		ReviewWords say = words(dir, Locale.US);
		assertNull(say.learnedFrom("Reading.Load"));
		assertEquals("learned from 32 to 99.7", say.learnedFrom("Reading.Temperature"));
		has(say.opensWith(), "such as Reading__Temperature_group.");
	}

	/** The second line has room in its card, and nothing else moves onto it. */
	@Test
	public void cardsWithASecondLineKeepClear() throws Exception {
		final ReviewWords say = words(withNumbers(), PT);
		onSwing(new Callable<Void>() {
			public Void call() {
				List<ModelPicture.Arc> arcs = new ArrayList<ModelPicture.Arc>();
				for (ReviewModel.Joined a : say.model.arcs) {
					arcs.add(new ModelPicture.Arc(a.parent, a.child, say.sign(a), !a.helps()));
				}
				ModelPicture p = new ModelPicture(say.model.columns, say.cardLines(), arcs, null);
				for (Map.Entry<String, String> line : say.cardLines().entrySet()) {
					Rectangle2D card = p.cards().get(line.getKey());
					assertTrue(line.getValue(), card.getWidth() - 12 >= p.getFontMetrics(Ui.font(Font.PLAIN, Ui.CAPTION)).stringWidth(line.getValue()));
				}
				List<Rectangle2D> taken = new ArrayList<Rectangle2D>(p.cards().values());
				taken.addAll(p.titles().values());
				for (int i = 0; i < taken.size(); i++) {
					for (int k = 0; k < i; k++) {
						assertFalse(taken.get(i) + " and " + taken.get(k), taken.get(i).intersects(taken.get(k)));
					}
					for (int a = 0; a < arcs.size(); a++) {
						assertFalse("a sign on a card or a title", p.signOf(a).intersects(taken.get(i)));
					}
				}
				Rectangle2D load = p.cards().get("Reading.Load");
				p.setSize(p.getPreferredSize());
				assertEquals("Reading.Load, aprendido de 5 a 100",
						plain(p.getToolTipText(new MouseEvent(p, MouseEvent.MOUSE_MOVED, 0, 0, (int) load.getCenterX(), (int) load.getCenterY(), 0, false))));
				return null;
			}
		});
	}

	/** The page names a group as the report does. A run of an older program has the exact cuts only (#4392). */
	@Test
	public void groupsHaveTheRoundedLimits() throws Exception {
		File dir = copy("factory");
		JSONObject groups = json(dir, "check/data/groups.json");
		groups.getJSONObject("Reading.Load").put("cuts", new JSONArray("[50.71234, 65.98765]"));
		write(dir, "check/data/groups.json", groups);
		assertEquals(Arrays.asList(50.71234, 65.98765), new ReviewModel(new RunFolder(dir)).states("Reading.Load").limits);
		groups.getJSONObject("Reading.Load").put("limits", new JSONArray("[50.7124, 65.9877]"));
		write(dir, "check/data/groups.json", groups);
		assertEquals(Arrays.asList(50.7124, 65.9877), new ReviewModel(new RunFolder(dir)).states("Reading.Load").limits);
	}

	// ---- help

	/** The place of <i>no row</i> among the values of a parent, after its states. */
	private static int noRow(ReviewModel model, ReviewModel.Way w) {
		return model.states(w.facts.parent).names.size();
	}

	private RunFolder run(String name) throws Exception {
		return new RunFolder(copy(name));
	}

	private File copy(String name) throws Exception {
		return copy(name, tmp.getRoot());
	}

	static File copy(String name, File root) throws Exception {
		File dir = new File(root, name + "-" + UUID.randomUUID());
		for (String file : FILES) {
			InputStream in = ReviewPageTest.class.getResourceAsStream("/review/" + name + "/" + file);
			if (in == null) {
				assertEquals("only the factory has groups of numbers", "check/data/groups.json", file);
				continue;
			}
			File to = new File(dir, file);
			to.getParentFile().mkdirs();
			Files.copy(in, to.toPath());
			in.close();
		}
		return dir;
	}

	private static JSONObject json(File dir, String name) throws IOException {
		return new JSONObject(read(new File(dir, name)));
	}

	private static String read(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	private static void write(File dir, String name, Object text) throws IOException {
		Files.write(new File(dir, name).toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
	}

	private ReviewWords words(String name, Locale locale) throws Exception {
		return words(copy(name), locale);
	}

	private static ReviewWords words(File dir, Locale locale) throws Exception {
		return new ReviewWords(ResourceBundle.getBundle(Resources.class.getName(), locale.equals(Locale.US) ? Locale.ENGLISH : locale), locale, new ReviewModel(new RunFolder(dir)));
	}

	private static ReviewModel.Joined arc(ReviewWords say, String parent, String child) {
		for (ReviewModel.Joined a : say.model.arcs) {
			if (a.parent.equals(parent) && a.child.equals(child)) {
				return a;
			}
		}
		throw new AssertionError("no arc from " + parent + " to " + child);
	}

	private ReviewPage page(ReviewWords say, ReviewPage.Open open) {
		ReviewPage page = new ReviewPage(say, open, new ReviewPage.Actions() {
			public boolean isAgain() {
				return again;
			}

			public boolean canLearn() {
				return canLearn;
			}

			public void remove(ReviewModel.Way way) {
				asked.add("remove " + name(way, way.facts.links));
			}

			public void use(ReviewModel.Way way, List<String> links) {
				asked.add("use " + name(way, links));
			}

			private String name(ReviewModel.Way way, List<String> links) {
				return way.facts.parent + " to " + way.facts.child + " " + links;
			}

			public void leaveOut(String column) {
				asked.add("leave out " + column);
			}

			public void allRows(ReviewWords say, String column) {
				asked.add("all rows " + column);
			}
		});
		page.setSize(1000, 690);
		BufferedImage image = new BufferedImage(1000, 690, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		for (int i = 0; i < 3; i++) {
			layOut(page);
		}
		page.printAll(g);
		g.dispose();
		return page;
	}

	private static void layOut(Container c) {
		c.doLayout();
		for (Component x : c.getComponents()) {
			if (x instanceof Container) {
				layOut((Container) x);
			}
		}
	}

	private String panelOf(final ReviewWords say, final ReviewModel.Joined arc) throws Exception {
		return onSwing(new Callable<String>() {
			public String call() {
				ReviewPage.Open open = new ReviewPage.Open();
				open.arc = say.model.arcs.indexOf(arc);
				return texts(Ui.named(page(say, open), "arcPanel"));
			}
		});
	}

	private static String text(Container in, String name) {
		return plain(((JLabel) Ui.named(in, name)).getText());
	}

	private static String plain(String text) {
		return text == null ? "" : text.replaceAll("<[a-zA-Z/][^>]*>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replace("&nbsp;", " ");
	}

	/** All that a part of the page says, with a line between two labels. */
	private static String texts(Component c) {
		StringBuilder all = new StringBuilder();
		collect(c, all);
		return all.toString();
	}

	private static void collect(Component c, StringBuilder all) {
		String text = c instanceof JLabel ? ((JLabel) c).getText() : c instanceof AbstractButton && !(c.getParent() instanceof JComboBox) ? ((AbstractButton) c).getText() : null;
		if (text != null && !text.trim().isEmpty()) {
			all.append(all.length() == 0 ? "" : "|").append(plain(text));
		}
		if (c instanceof JComponent && !(c instanceof JComboBox)) {
			for (Component x : ((JComponent) c).getComponents()) {
				collect(x, all);
			}
		}
	}

	private static void has(String all, String... parts) {
		for (String part : parts) {
			assertTrue("“" + part + "” in: " + all, all.contains(part));
		}
	}

	private static <T> T onSwing(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}
}
