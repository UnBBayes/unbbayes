package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.KeyStroke;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.learning.mebn.gui.resources.Resources;

/**
 * A column that is part of a key or a link of several columns can be learned (#3315). The weather is found by airport, day and hour, and the staff by airport
 * and hour, so an airport and an hour are in two keys with the same values.
 */
public class KeyColumnsTest extends OwnTablesCase {

	private static final List<String> AT_FIRST = Arrays.asList("\u2013 Weather.Airport", "\u2013 Weather.Day", "\u2013 Weather.Hour", "1 Weather.Wind", "\u2013 Staff.Airport",
			"\u2013 Staff.Hour", "2 Staff.People", "3 Flight.Late");

	private void columns() throws Exception {
		columns("hours");
	}

	private void columns(String tables) throws Exception {
		open(tables);
		click("main");
		assertEquals("own.columns", step());
	}

	private JTable list() {
		return (JTable) Ui.named(w, "columns");
	}

	/** @return each row's place and its name */
	private List<String> names() throws Exception {
		return on(() -> {
			List<String> names = new ArrayList<String>();
			for (int i = 0; i < list().getRowCount(); i++) {
				names.add(list().getValueAt(i, 0) + " " + list().getValueAt(i, 2) + "." + list().getValueAt(i, 1));
			}
			return names;
		});
	}

	private int row(String name) throws Exception {
		List<String> names = names();
		for (int i = 0; i < names.size(); i++) {
			if (names.get(i).endsWith(" " + name)) {
				return i;
			}
		}
		throw new AssertionError(name + " in " + names);
	}

	private void select(String name) throws Exception {
		int row = row(name);
		on(() -> {
			list().setRowSelectionInterval(row, row);
			return null;
		});
	}

	private void press(int key, int modifiers) throws Exception {
		on(() -> {
			Object name = list().getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key, modifiers));
			assertNotNull("the list knows the key", name);
			list().getActionMap().get(name).actionPerformed(null);
			return null;
		});
		read();
	}

	private void tick(String name) throws Exception {
		select(name);
		press(KeyEvent.VK_SPACE, 0);
	}

	private String note(String name) throws Exception {
		select(name);
		return text("note");
	}

	/** @return the ticks that are kept, as {@code Weather.Hour as number} */
	private List<String> kept() throws Exception {
		List<String> kept = new ArrayList<String>();
		for (JSONObject c : TablesCheck.objects(saved().optJSONArray("columns"))) {
			kept.add(TablesCheck.nameOf(c) + " as " + c.getString("treat"));
		}
		return kept;
	}

	/** Keeps choices as an earlier UnBBayes left them, and opens the tables with them. */
	private void openWith(JSONObject choices) throws Exception {
		open("hours");
		Files.write(new File(place(), "my-choices.json").toPath(), choices.toString().getBytes(StandardCharsets.UTF_8));
		columns();
	}

	private static JSONObject order(String... names) {
		return new JSONObject().put("v", 1).put("choices", new JSONArray()).put("order", new JSONArray(Arrays.asList(names)));
	}

	@Test
	public void itIsListedOnceUntickedAndSaysWhatItIs() throws Exception {
		columns();
		assertEquals(AT_FIRST, names());
		assertEquals("Part of the key. Flight.Hour points here. Tick it to learn it as a number.", note("Weather.Hour"));
		assertEquals("Part of the key. Flight.Day points here. Tick it to learn it as a category.", note("Weather.Day"));
		assertEquals("Learned here, it can explain columns of Weather and Flight.", text("explains"));
		assertEquals("Left out", on(() -> list().getValueAt(0, 3)));
		select("Weather.Wind");
		assertNull("as any other column", text("explains"));
		assertEquals("3 columns to learn, from 3 tables. Takes at least 4 minutes.", text("status"));
	}

	@Test
	public void aTickLearnsItAsUsualAndGoesWithoutATrace() throws Exception {
		columns();
		tick("Weather.Hour");
		assertEquals("a number, not a category", Arrays.asList("Weather.Hour as number"), kept());
		assertEquals("it has its place at the top, before what it can explain", "1 Weather.Hour", names().get(2));
		assertEquals("Learned here, it can explain columns of Weather and Flight.", text("explains"));
		assertEquals("4 columns to learn, from 3 tables. Takes at least 4 minutes.", text("status"));
		tick("Weather.Hour");
		assertEquals("nothing is ticked, as at first", Collections.emptyList(), kept());
		assertEquals(AT_FIRST, names());
	}

	@Test
	public void ofTwoWithTheSameValuesTheTickMoves() throws Exception {
		columns();
		tick("Weather.Hour");
		assertEquals("The same values as Weather.Hour, which is learned. Tick it to learn it here instead.", note("Staff.Hour"));
		assertEquals("another part of the key is as before", "Part of the key. Flight.Airport points here. Tick it to learn it as a category.", note("Staff.Airport"));
		tick("Staff.Hour");
		assertEquals("Staff.Hour is learned instead of Weather.Hour.", text("status"));
		assertEquals(Arrays.asList("Staff.Hour as number"), kept());
		assertTrue(names().toString(), names().contains("\u2013 Weather.Hour") && names().contains("2 Staff.Hour"));
		assertNull("nothing is refused", text("refused"));
		tick("Weather.Hour");
		assertEquals("Weather.Hour is learned instead of Staff.Hour.", text("status"));
		tick("Weather.Airport");
		assertEquals("only until the next change", "5 columns to learn, from 3 tables. Takes at least 4 minutes.", text("status"));
		assertEquals(Arrays.asList("Weather.Hour as number", "Weather.Airport as category"), kept());
	}

	@Test
	public void treatAsMovesTheTickToo() throws Exception {
		columns();
		tick("Staff.Hour");
		select("Weather.Hour");
		pick("treatAs", "Category");
		assertEquals(Arrays.asList("Weather.Hour as category"), kept());
		assertEquals("Weather.Hour is learned instead of Staff.Hour.", text("status"));
		pick("treatAs", "Leave out");
		assertEquals(Collections.emptyList(), kept());
	}

	/** The window of 0.3.0 kept every column in the order, and those that weren't on the page at the end. */
	@Test
	public void anOrderFromBeforeHasThemBeforeTheirTable() throws Exception {
		openWith(order("Flight.Late", "Staff.People", "Weather.Wind", "Weather.Airport", "Weather.Day", "Weather.Hour", "Staff.Airport", "Staff.Hour", "Flight.id", "Flight.Airport",
				"Flight.Day", "Flight.Hour"));
		assertEquals(Arrays.asList("1 Flight.Late", "\u2013 Staff.Airport", "\u2013 Staff.Hour", "2 Staff.People", "\u2013 Weather.Airport", "\u2013 Weather.Day", "\u2013 Weather.Hour",
				"3 Weather.Wind"), names());
		assertEquals("looking changes nothing", 0, saved().optInt("order_v"));
		tick("Weather.Hour");
		assertEquals("it is learned where it was shown", Arrays.asList("3 Weather.Hour", "4 Weather.Wind"), names().subList(6, 8));
		assertEquals(2, saved().getInt("order_v"));
	}

	@Test
	public void anOrderInDatabaseJsonNeedNotNameThem() throws Exception {
		columns("hours-order");
		List<String> shown = Arrays.asList("1 Flight.Late", "\u2013 Staff.Airport", "\u2013 Staff.Hour", "2 Staff.People", "\u2013 Weather.Airport", "\u2013 Weather.Day",
				"\u2013 Weather.Hour", "3 Weather.Wind");
		assertEquals(shown, names());
		tick("Weather.Hour");
		assertEquals("it is learned where it was shown", Arrays.asList("3 Weather.Hour", "4 Weather.Wind"), names().subList(6, 8));
		tick("Weather.Hour");
		assertEquals(shown, names());
	}

	@Test
	public void whatTheUserMovedToTheEndStaysThere() throws Exception {
		columns();
		select("Weather.Hour");
		for (int i = 0; i < 5; i++) {
			press(KeyEvent.VK_DOWN, InputEvent.ALT_MASK);
		}
		List<String> moved = names();
		assertEquals("\u2013 Weather.Hour", moved.get(7));
		assertEquals(2, saved().getInt("order_v"));
		columns();
		assertEquals("also when the tables are opened again", moved, names());
		tick("Weather.Hour");
		assertEquals("4 Weather.Hour", names().get(7));
	}

	/** Without its link, a column is just what it was; with the links again, only one of the two hours can stay. */
	@Test
	public void otherLinksKeepTheTicksThatStillFit() throws Exception {
		columns();
		tick("Weather.Hour");
		TablesCheck tables = tables();
		readWith(tables, Collections.<JSONObject>emptyList());
		assertEquals("nothing points at it, and it is still learned", Arrays.asList("Weather.Hour as number"), kept());
		assertEquals("The hour of the staff is another one now", "Part of the key. Tick it to learn it as a number.", note("Staff.Hour"));
		assertEquals("Part of a link that isn't used. Tick it to learn it as a number.", note("Flight.Hour"));
		tick("Staff.Hour");
		assertEquals(Arrays.asList("Weather.Hour as number", "Staff.Hour as number"), kept());
		readWith(tables, Arrays.asList(link("Weather", "Airport", "Day", "Hour"), link("Staff", "Airport", "Hour")));
		assertEquals("the first one in the order", Arrays.asList("Weather.Hour as number"), kept());
		assertTrue("the answer is that to what was asked", tables.getReading().learned().size() == 4);
	}

	@Test
	public void aTickOfAColumnThatFindsARowNowIsTakenAway() throws Exception {
		columns();
		TablesCheck tables = tables();
		readWith(tables, Collections.singletonList(link("Staff", "Airport", "Hour")));
		assertEquals("Part of a link that isn't used. Tick it to learn it as a category.", note("Flight.Day"));
		tick("Flight.Day");
		assertEquals(Arrays.asList("Flight.Day as category"), kept());
		readWith(tables, Arrays.asList(link("Weather", "Airport", "Day", "Hour"), link("Staff", "Airport", "Hour")));
		assertEquals("it is learned with the weather, if at all", Collections.emptyList(), kept());
		assertFalse(names().toString().contains("Flight.Day"));
	}

	/** After a row was moved, too, a column that comes to the page stands before what it can explain. */
	@Test
	public void aColumnOfALinkGivenUpLaterStandsBeforeItsTable() throws Exception {
		columns();
		select("Weather.Wind");
		press(KeyEvent.VK_UP, InputEvent.ALT_MASK);
		assertEquals("1 Weather.Wind", names().get(2));
		TablesCheck tables = tables();
		readWith(tables, Collections.singletonList(link("Staff", "Airport", "Hour")));
		assertEquals("what was moved stays there", "1 Weather.Wind", names().get(2));
		int day = row("Flight.Day");
		assertEquals(Arrays.asList("\u2013 Flight.Day", "3 Flight.Late"), names().subList(day, day + 2));
		tick("Flight.Day");
		assertEquals(Arrays.asList("3 Flight.Day", "4 Flight.Late"), names().subList(day, day + 2));
		List<String> order = TablesCheck.strings(saved().getJSONArray("order"));
		assertTrue("the program gets it so", order.indexOf("Flight.Day") < order.indexOf("Flight.Late"));
	}

	@Test
	public void useThisKeyKeepsATickOfItsOwnTable() throws Exception {
		columns();
		tick("Weather.Hour");
		readWith(tables(), "Weather", Arrays.asList("Airport", "Day", "Hour"), Collections.<JSONObject>emptyList());
		assertEquals(Arrays.asList("Weather.Hour as number"), kept());
		assertEquals("1 Weather.Hour", names().get(2));
	}

	@Test
	public void aDateAndAColumnWithOneValueCantBeTicked() throws Exception {
		columns("hours-dates");
		for (String name : new String[] { "Weather.Airport", "Weather.Day" }) {
			assertFalse(name, canTick(name));
			tick(name);
			assertEquals(name, Collections.emptyList(), kept());
			assertNull("the program isn't asked", text("refused"));
		}
		assertTrue(canTick("Weather.Hour"));
	}

	private boolean canTick(String name) throws Exception {
		int row = row(name), box = 6;
		return on(() -> list().prepareRenderer(list().getCellRenderer(row, box), row, box).isEnabled());
	}

	/** The line about a tick that moved is only about the last change. */
	@Test
	public void aMovedRowOrARefusedChangeEndsTheLineAboutTheTick() throws Exception {
		columns();
		tick("Weather.Hour");
		tick("Staff.Hour");
		String line = "Staff.Hour is learned instead of Weather.Hour.", count = "4 columns to learn, from 3 tables. Takes at least 4 minutes.";
		assertEquals(line, text("status"));
		select("Weather.Wind");
		press(KeyEvent.VK_UP, InputEvent.ALT_MASK);
		assertEquals("a row was moved", count, text("status"));
		tick("Weather.Hour");
		tick("Staff.Hour");
		assertEquals(line, text("status"));
		select("Weather.Wind");
		pick("treatAs", "Number");
		assertNotNull("the program refused it", text("refused"));
		assertEquals(count, text("status"));
	}

	/** A run is out of date only when something it learned from is another. */
	@Test
	public void movingWhatIsntLearnedChangesNoRun() throws Exception {
		columns();
		tick("Weather.Hour");
		TablesCheck tables = tables();
		File choices = tmp.newFile("run-choices.json"), out = tmp.newFolder("run", "check").getParentFile();
		Files.copy(new File(place(), "my-choices.json").toPath(), choices.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		Files.write(new File(out, "check/check.json").toPath(), tables.getReading().getCheck().toString().getBytes(StandardCharsets.UTF_8));
		OwnDataRequest run = new OwnDataRequest(tables.getSource(), choices, tables.getSettings(), true, out);
		assertTrue(on(() -> tables.isAsIn(run)));
		select("Weather.Airport");
		for (int i = 0; i < 5; i++) {
			press(KeyEvent.VK_DOWN, InputEvent.ALT_MASK);
		}
		assertTrue("Airport isn't learned", on(() -> tables.isAsIn(run)));
		select("Weather.Hour");
		for (int i = 0; i < 4; i++) {
			press(KeyEvent.VK_DOWN, InputEvent.ALT_MASK);
		}
		assertFalse("the hour is, and it is after the wind now", on(() -> tables.isAsIn(run)));
	}

	private TablesCheck tables() throws Exception {
		return on(() -> {
			java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("tables");
			f.setAccessible(true);
			return (TablesCheck) f.get(w);
		});
	}

	private static JSONObject link(String to, String... columns) {
		return new JSONObject().put("columns", new JSONArray(Arrays.asList(columns))).put("references", to);
	}

	/** Gives the flights these links, as <i>Use this key</i> does, and goes back to Columns. */
	private void readWith(TablesCheck tables, List<JSONObject> links) throws Exception {
		readWith(tables, "Flight", Arrays.asList("id"), links);
	}

	private void readWith(TablesCheck tables, String table, List<String> key, List<JSONObject> links) throws Exception {
		click("step.own.data");
		on(() -> {
			JSONObject asked = tables.withKey(table, key, links);
			tables.tryOut(asked, found -> {
				assertTrue("it answers what was asked", found.isOf(asked));
				tables.use(found);
			});
			return null;
		});
		until(() -> !TablesCheck.objects(saved().getJSONArray("choices")).isEmpty() && links.toString().equals(linksOf(saved()).toString()));
		read();
		click("main");
		assertEquals("own.columns", step());
	}

	private static List<JSONObject> linksOf(JSONObject choices) {
		return TablesCheck.objects(choices.getJSONArray("choices").getJSONObject(0).getJSONArray("links"));
	}


	/** The pages up to <i>Columns</i>, with the texts about a column of a link, keep all buttons inside a small window (#3994). */
	@Test
	public void theButtonsStayInsideASmallWindow() throws Exception {
		AskPageTest.settle(w);
		small("Start");
		open("hours");
		small("Data");
		click("editKeys");
		small("Edit keys");
		click("main");
		assertEquals("own.data", step());
		click("main");
		assertEquals("own.columns", step());
		tick("Weather.Hour");
		small("Columns, a ticked column of a link");
		select("Staff.Hour");
		small("Columns, another with the same values");
		click("learningSettings");
		small("Learning settings");
	}

	@Test
	public void andInPortuguese() throws Exception {
		AskPageTest.settle(w);
		on(() -> {
			w.close();
			return null;
		});
		words = ResourceBundle.getBundle(Resources.class.getName(), new Locale("pt", "BR"));
		w = window(new File(tmp.getRoot(), "bin"));
		theButtonsStayInsideASmallWindow();
	}

	private void small(String page) throws Exception {
		on(() -> {
			SmallWindow.check(w, words.getLocale() + ", " + page);
			return null;
		});
	}
}
