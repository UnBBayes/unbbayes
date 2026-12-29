package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.text.JTextComponent;

import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.Test;

import unbbayes.learning.mebn.gui.resources.Resources_pt;

/** The page <i>Columns</i>, <i>Learning settings…</i>, the question before a long run, and the run that <b>Learn</b> starts (#3019, #3030). */
public class ColumnsPageTest extends OwnTablesCase {

	/** Opens tables that are fine, and goes on to Columns. */
	private void columns(String name, String mode) throws Exception {
		open(name, mode);
		read();
		click("main");
		assertEquals("own.columns", step());
	}

	private void select(String column) throws Exception {
		on(() -> {
			list().setRowSelectionInterval(row(column), row(column));
			return null;
		});
		assertEquals(column, text("inspected"));
	}

	private JTable list() {
		return (JTable) Ui.named(w, "columns");
	}

	private int row(String column) {
		for (int i = 0; i < list().getRowCount(); i++) {
			if (column.equals(list().getValueAt(i, 1))) {
				return i;
			}
		}
		throw new AssertionError(column);
	}

	/** Presses a key as the list does when it has the keyboard. */
	private void press(int key, int modifiers) throws Exception {
		on(() -> {
			Object name = list().getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key, modifiers));
			assertNotNull("the list knows the key", name);
			list().getActionMap().get(name).actionPerformed(null);
			return null;
		});
		read();
	}

	private void tick(String column) throws Exception {
		select(column);
		press(KeyEvent.VK_SPACE, 0);
	}

	private List<String> names() throws Exception {
		return on(() -> {
			String[] names = new String[list().getRowCount()];
			for (int i = 0; i < names.length; i++) {
				names[i] = list().getValueAt(i, 0) + " " + list().getValueAt(i, 1);
			}
			return Arrays.asList(names);
		});
	}

	private void type(String field, String value) throws Exception {
		on(() -> {
			((JTextComponent) Ui.named(w, field)).setText(value);
			return null;
		});
	}

	/** @return what the list of steps says about one */
	private String said(int step) throws Exception {
		return on(() -> w.getModel().saidOf(w.getModel().getPath().steps().get(step)));
	}

	private RunModel model() throws Exception {
		return on(w::getModel);
	}

	private void ended() throws Exception {
		until(() -> w.getModel().getRun() == StepState.DONE);
	}

	/** @return the command line of the run that is open */
	private String command() throws Exception {
		return on(() -> w.getModel().getLines().get(0));
	}

	@Test
	public void eachColumnSaysHowItIsLearnedOrWhyNot() throws Exception {
		columns("columns", "tables");
		assertEquals(Arrays.asList("1 | Maker | Plane | Category | 2 | 0 | true", "2 | Size | Plane | Category | 3 | 1 | true", "3 | From | Flight | Category | 6 | 0 | true",
				"4 | Crew | Flight | Category | 4 | 0 | true", "5 | Delay | Flight | Number | 3 | 0 | true", "\u2013 | Code | Flight | Left out | \u2013 | 0 | false",
				"\u2013 | Fleet | Flight | Left out | \u2013 | 0 | false", "\u2013 | Day | Flight | Date | \u2013 | 0 | false"), rows("columns"));
		assertEquals("5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		assertEquals("5 to learn", said(1));
		assertHas("Order matters: put causes above outcomes.", "Leave a column out if it gives the answer away", "\u2022 At most two parents for each column");
		select("From");
		assertEquals("Keeps ATL, BOS, LAX, MCO and ORD. The 4 other values, in 30 rows, become \u201cother\u201d.", text("note"));
		assertEquals("These become \u201cother\u201d: DEN, JFK, SEA, SFO", text("merged"));
		assertEquals("Maker, Size", text("canDependOn"));
		on(() -> {
			JTable t = list();
			t.setSize(t.getPreferredSize());
			t.doLayout();
			Rectangle cell = t.getCellRect(row("From"), 2, true);
			String tip = t.getToolTipText(new MouseEvent(t, MouseEvent.MOUSE_MOVED, 0, 0, cell.x + 5, cell.y + 5, 0, false));
			assertTrue(tip, tip.contains("DEN, JFK, SEA, SFO"));
			assertTrue("room for what the row says", t.getRowHeight(row("From")) > t.getRowHeight(row("Maker")));
			return null;
		});
		select("Crew");
		assertEquals("Few different numbers, so each is a state.", text("note"));
		select("Delay");
		assertNull("the bars say the groups", text("note"));
		on(() -> {
			assertEquals("and the list", "Delay. 3 groups: up to 15.1667, 15.1667 to 30.0834, over 30.0834.",
					list().prepareRenderer(list().getCellRenderer(row("Delay"), 1), row("Delay"), 1).getAccessibleContext().getAccessibleName());
			return null;
		});
		assertEquals("Flight \u00b7 180 rows \u00b7 0.25 to 45", text("inspectedLine"));
		assertEquals("You can give the model any number", text("anyNumber"));
		assertEquals("It finds the number's group and answers for that group. The first and the last group have no end.", text("anyNumberText"));
		assertEquals("up to 15.1667", text("state0"));
		assertHas("33.3%");
		select("Size");
		assertHas("Plane \u00b7 12 rows", "66.7%", "missing", "8.3%");
		assertNull("few numbers are categories", text("anyNumber"));
		select("Code");
		assertEquals("Looks like an identifier: every row has a different value.", text("note"));
		select("Fleet");
		assertEquals("Only one value.", text("note"));
		assertNull("nothing about its parents", text("canDependOn"));
		assertHas("Leave a column out if it gives the answer away");
	}

	@Test
	public void aColumnIsLeftOutAndTakenInAgain() throws Exception {
		columns("columns", "tables");
		tick("Maker");
		assertEquals(Arrays.asList("\u2013 Maker", "1 Size", "2 From", "3 Crew", "4 Delay", "\u2013 Code", "\u2013 Fleet", "\u2013 Day"), names());
		assertEquals("4 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		assertEquals("You left it out.", text("note"));
		assertEquals("4 to learn", said(1));
		assertEquals("the page stays", "own.columns", step());
		assertEquals("leave-out", saved().getJSONArray("columns").getJSONObject(0).getString("treat"));
		tick("Maker");
		assertEquals("as usual again", 0, saved().getJSONArray("columns").length());
		assertEquals("1 Maker", names().get(0));
		tick("Code");
		assertEquals("one that usually isn't learned is a category then", "category", saved().getJSONArray("columns").getJSONObject(0).getString("treat"));
		assertTrue(names().toString(), names().contains("6 Code"));
		select("Fleet");
		press(KeyEvent.VK_SPACE, 0);
		assertEquals("one value can't be learned, and the program isn't asked", 1, saved().getJSONArray("columns").length());
		assertNull(text("refused"));
		on(() -> { // a click
			JTable t = list();
			t.setSize(t.getPreferredSize());
			t.doLayout();
			Rectangle cell = t.getCellRect(row("Code"), 6, true);
			t.dispatchEvent(new MouseEvent(t, MouseEvent.MOUSE_CLICKED, 0, 0, cell.x + 15, cell.y + 15, 1, false, MouseEvent.BUTTON1));
			return null;
		});
		until(() -> Ui.named(w, "status") != null && ((JLabel) Ui.named(w, "status")).getText().endsWith("."));
		assertTrue(names().toString(), names().contains("\u2013 Code"));
	}

	@Test
	public void withFewerThanTwoColumnsThereIsNothingToLearn() throws Exception {
		columns("columns", "tables");
		for (String c : new String[] { "Maker", "Delay", "Size" }) {
			assertTrue(canClick("main"));
			tick(c);
		}
		assertEquals("2 columns to learn, from 1 table. Takes at least 4 minutes.", text("status"));
		tick("From");
		assertEquals("Tick at least two columns.", text("status"));
		assertFalse(canClick("main"));
		assertEquals("the page stays", "own.columns", step());
	}

	@Test
	public void aTreatmentThatDoesNotFitIsRefusedInWords() throws Exception {
		columns("columns", "tables");
		select("From");
		pick("treatAs", "Number");
		assertEquals("It can't be a number: \u201cDEN\u201d isn't one.", text("refused"));
		assertEquals("nothing changed", "Category", on(() -> ((JComboBox<?>) Ui.named(w, "treatAs")).getSelectedItem()));
		assertFalse("and nothing is kept", saved().has("columns"));
		select("Fleet");
		pick("treatAs", "Category");
		assertEquals("It has only one value, so there is nothing to learn.", text("refused"));
		assertTrue(canClick("main"));
		select("Delay");
		assertNull("it is about the other column", text("refused"));
		pick("treatAs", "Category");
		assertEquals("Category", on(() -> list().getValueAt(row("Delay"), 3)));
		select("From");
		assertNull("the next change takes it away", text("refused"));
	}

	@Test
	public void theOrderIsTheUsersAndTheKeyboardIsEnough() throws Exception {
		columns("columns", "tables");
		select("Crew");
		press(KeyEvent.VK_UP, InputEvent.ALT_MASK);
		press(KeyEvent.VK_UP, InputEvent.ALT_MASK);
		press(KeyEvent.VK_UP, InputEvent.ALT_MASK);
		press(KeyEvent.VK_UP, InputEvent.ALT_MASK); // it is the first one already
		assertEquals(Arrays.asList("1 Crew", "2 Maker", "3 Size", "4 From", "5 Delay"), names().subList(0, 5));
		assertEquals("the row goes along", "Crew", text("inspected"));
		assertEquals("Nothing: it is the first column.", text("canDependOn"));
		press(KeyEvent.VK_DOWN, InputEvent.ALT_MASK);
		assertEquals("2 Crew", names().get(1));
		assertEquals("Maker", text("canDependOn"));
		assertEquals("own.columns", step());
		List<String> order = TablesCheck.strings(saved().getJSONArray("order"));
		assertEquals("those that aren't on the page are before the first one of their table", Arrays.asList("Plane.id", "Plane.Maker", "Flight.id", "Flight.Plane", "Flight.Crew", "Plane.Size"),
				order.subList(0, 6));
		assertTrue("every column has a place, also one that isn't learned now", order.containsAll(Arrays.asList("Flight.Code", "Flight.Day", "Flight.Plane")));
		tick("Maker");
		assertEquals("what is left out keeps its place", Arrays.asList("\u2013 Maker", "1 Crew", "2 Size"), names().subList(0, 3));
		drag("Delay", "Maker");
		assertEquals(Arrays.asList("1 Delay", "\u2013 Maker", "2 Crew"), names().subList(0, 3));
		click("back");
		assertEquals("the choices about the columns don't close the page", true, canClick("step.own.columns"));
	}

	private void drag(String from, String to) throws Exception {
		on(() -> {
			JTable t = list();
			t.setSize(t.getPreferredSize());
			t.doLayout();
			Rectangle a = t.getCellRect(row(from), 0, true), b = t.getCellRect(row(to), 0, true);
			t.setRowSelectionInterval(row(from), row(from));
			for (Object listener : t.getMouseListeners()) {
				if (listener.getClass().getName().contains("ColumnsPage")) { // Swing's own one needs a screen
					java.awt.event.MouseAdapter mouse = (java.awt.event.MouseAdapter) listener;
					mouse.mousePressed(new MouseEvent(t, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, a.x + 12, a.y + 12, 1, false, MouseEvent.BUTTON1));
					mouse.mouseDragged(new MouseEvent(t, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, b.x + 12, b.y + 12, 1, false, MouseEvent.BUTTON1));
					mouse.mouseReleased(new MouseEvent(t, MouseEvent.MOUSE_RELEASED, 0, 0, b.x + 12, b.y + 12, 1, false, MouseEvent.BUTTON1));
				}
			}
			return null;
		});
		read();
	}

	@Test
	public void theSettingsAreKeptAndTheLimitFollowsThem() throws Exception {
		columns("columns", "tables");
		click("learningSettings");
		assertHas("Learning settings", "2 \u00b7 takes at least 4 minutes", "3 \u00b7 takes at least 1 hour 20 minutes", "3 can predict better, but makes bigger tables.");
		assertEquals("the time stands beside each choice", " ", text("status"));
		assertTrue(picked("parents2"));
		type("seed", "x");
		assertFalse("not a number", canClick("main"));
		type("seed", "7");
		type("fewestCases", "30");
		click("parents3");
		click("cancelSettings");
		assertHas("\u2022 At most two parents for each column");
		assertFalse("Cancel keeps nothing", new File(place(), "my-settings.json").exists());
		click("learningSettings");
		type("seed", "7");
		type("fewestCases", "30");
		click("parents3");
		click("main");
		assertHas("\u2022 At most three parents for each column");
		assertEquals("5 columns to learn, from 2 tables. Takes at least 1 hour 20 minutes.", text("status"));
		columns("columns", "tables"); // opened again
		click("learningSettings");
		assertTrue(picked("parents3"));
		assertEquals("30", on(() -> ((JTextComponent) Ui.named(w, "fewestCases")).getText()));
		on(() -> { // Esc
			ColumnsCard card = (ColumnsCard) Ui.named(w, "settingsCard");
			card.getActionMap().get(card.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0))).actionPerformed(null);
			return null;
		});
		assertNull(on(() -> Ui.named(w, "settingsCard")));
	}

	/** #3684: the box is ticked, and the times beside the numbers of parents are for what it says. */
	@Test
	public void theMostCommonValueIsTriedUnlessTheUserTurnsItOff() throws Exception {
		columns("columns", "tables");
		assertFalse(page().contains("Without the most common value"));
		click("learningSettings");
		assertHas("Also try the most common value of linked rows", "2 \u00b7 takes at least 4 minutes");
		assertTrue(picked("mostCommon") && canClick("mostCommon"));
		assertEquals("For example, the most common Paint of the houses in a town. Only on links with few enough rows.", tip("mostCommon"));
		click("mostCommon");
		until(() -> texts(w, new StringBuilder()).toString().contains("2 \u00b7 takes at least 2 minutes"));
		click("cancelSettings");
		assertEquals("as before", "5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		assertFalse("Cancel keeps nothing", new File(place(), "my-settings.json").exists());
		click("learningSettings");
		assertTrue(picked("mostCommon"));
		click("mostCommon");
		click("main");
		assertEquals("5 columns to learn, from 2 tables. Takes at least 2 minutes.", text("status"));
		assertHas("\u2022 Without the most common value of linked rows");
		columns("columns", "tables"); // opened again
		assertHas("\u2022 Without the most common value of linked rows");
		click("learningSettings");
		assertFalse(picked("mostCommon"));
		click("cancelSettings");
		click("main");
		ended();
		assertTrue(command(), command().contains("--max-parents 2 --no-most-common --"));
	}

	@Test
	public void withoutALinkForTheMostCommonValueTheBoxSaysSo() throws Exception {
		columns("columns", "tables-no-links");
		click("learningSettings");
		assertFalse(picked("mostCommon") || canClick("mostCommon"));
		assertEquals("No link in your data can use it.", tip("mostCommon"));
		click("parents3");
		click("main");
		assertTrue("what the user wants stays, for tables that have such a link", settings().isMostCommon());
		assertFalse(page().contains("Without the most common value"));
	}

	/** #3399: BDeu1 is the usual prior, and CELL1 is a choice with the Research lead's warning beside it. */
	@Test
	public void thePriorIsBDeu1UntilTheUserChoosesCell1() throws Exception {
		columns("columns", "tables");
		assertFalse(page().contains("CELL1"));
		click("learningSettings");
		assertHas("Prior", "BDeu1 (usual)", "CELL1", "Often accepts a link with fewer rows.", "Several rows for each person? BDeu1 is safer.");
		assertTrue(picked("priorBDeu1") && !picked("priorCell1"));
		click("priorCell1");
		assertTrue("one of the two, and the other choice stays", picked("priorCell1") && !picked("priorBDeu1") && picked("parents2"));
		click("cancelSettings");
		assertFalse("Cancel keeps nothing", new File(place(), "my-settings.json").exists());
		click("main");
		ended();
		assertFalse("a program that doesn't know the option still learns: " + command(), command().contains("--prior"));
		columns("columns", "tables");
		click("learningSettings");
		click("priorCell1");
		click("main");
		assertHas("\u2022 Prior: CELL1");
		assertEquals("the time doesn't depend on it", "5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		columns("columns", "tables"); // opened again
		assertHas("\u2022 Prior: CELL1");
		click("learningSettings");
		assertTrue(picked("priorCell1"));
		click("cancelSettings");
		click("main");
		ended();
		assertTrue(command(), command().contains("--min-support 20 --prior CELL1 --go-ahead"));
	}

	/** A screen reader says what the two buttons choose between, and the warning with CELL1. */
	@Test
	public void thePriorsAreNamedForAScreenReader() throws Exception {
		columns("columns", "tables");
		click("learningSettings");
		assertEquals("Prior: BDeu1 (usual)", on(() -> Ui.named(w, "priorBDeu1").getAccessibleContext().getAccessibleName()));
		assertEquals("Prior: CELL1", on(() -> Ui.named(w, "priorCell1").getAccessibleContext().getAccessibleName()));
		assertEquals("Often accepts a link with fewer rows. Several rows for each person? BDeu1 is safer.", on(() -> Ui.named(w, "priorCell1").getAccessibleContext().getAccessibleDescription()));
		assertTrue(on(() -> Ui.named(w, "priorCell1").isFocusable()));
	}

	/** Settings that were saved before there was the choice (#3684) are for the next run, which has it. A finished run's own settings say how it was learned. */
	@Test
	public void settingsFromBeforeTheChoice() throws Exception {
		columns("columns", "tables");
		click("learningSettings");
		click("parents3");
		click("main");
		File file = new File(place(), "my-settings.json");
		JSONObject saved = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
		assertTrue(saved.getBoolean("most_common"));
		saved.remove("most_common");
		Files.write(file.toPath(), saved.toString().getBytes(StandardCharsets.UTF_8));
		assertFalse(LearnSettings.fromJson(saved).isMostCommon());
		columns("columns", "tables");
		click("learningSettings");
		assertTrue(picked("mostCommon") && picked("parents3"));
	}

	private LearnSettings settings() throws Exception {
		return LearnSettings.fromJson(new JSONObject(new String(Files.readAllBytes(new File(place(), "my-settings.json").toPath()), StandardCharsets.UTF_8)));
	}

	private String tip(final String name) throws Exception {
		return on(() -> ((JComponent) Ui.named(w, name)).getToolTipText());
	}

	@Test
	public void withSeveralDatesTheUserPicksOne() throws Exception {
		columns("dates", "tables");
		assertEquals("Choose which dates to test on.", text("status"));
		assertFalse(canClick("main"));
		pick("date", "Sale.Day, from 2024-01-01 to 2024-12-05");
		assertEquals("2 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		click("learningSettings");
		assertHas("Test on the last", "of 12");
		assertEquals((Object) 4, on(() -> ((JSpinner) Ui.named(w, "testPeriods")).getValue()));
		pick("period", "weeks");
		assertHas("of 19");
		on(() -> {
			((JSpinner) Ui.named(w, "testPeriods")).setValue(3);
			return null;
		});
		click("main");
		click("main"); // Learn
		ended();
		assertTrue(command(), command().contains("--max-parents 2 --most-common --date Sale.Day --period week --test-periods 3 --seed 0 --min-support 20 --go-ahead"));
		columns("dates", "tables");
		assertHas("The latest dates are the test, and learning sees none of their rows.");
		pick("date", "None: test on random rows");
		assertHas("The test rows are picked at random. The dates aren't used.");
		assertEquals("random rows have no periods", Arrays.asList("--max-parents", "2", "--most-common", "--date", "none"),
				LearnSettings.fromJson(new JSONObject(new String(Files.readAllBytes(new File(place(), "my-settings.json").toPath()), StandardCharsets.UTF_8))).plan());
	}

	@Test
	public void learnStartsARunBesideTheTables() throws Exception {
		columns("columns", "tables");
		tick("Maker");
		click("main");
		ended();
		File dir = new File(tmp.getRoot(), "columns-learned");
		assertTrue(new File(dir, "learned/learned.ubf").isFile());
		assertTrue(command(), command().contains("learn-data " + new File(tmp.getRoot(), "columns").getAbsolutePath() + " " + dir.getAbsolutePath() + " --choices "));
		assertEquals("own.quality", step());
		assertEquals("4 to learn", said(1));
		assertEquals("2 tables, 192 rows", said(0));
		File first = choicesOf(0);
		String asked = new String(Files.readAllBytes(first.toPath()), StandardCharsets.UTF_8);
		assertTrue(asked, asked.contains("\"Maker\""));
		assertFalse("the choices aren't in the run folder, which is made to be shared", first.getPath().startsWith(dir.getPath()));
		click("step.own.columns");
		tick("Maker");
		assertEquals("the run keeps what it was started with", asked, new String(Files.readAllBytes(first.toPath()), StandardCharsets.UTF_8));
		click("main");
		until(() -> new File(tmp.getRoot(), "columns-learned-2/learned/learned.ubf").isFile());
		ended();
		assertEquals("a new run in a new folder", (Object) 2, on(() -> new RunFolders(new File(tmp.getRoot(), "runs.jsonl")).list().size()));
		on(() -> {
			w.showStart();
			return null;
		});
		until(() -> now() == null);
		RunFolders.Run old = on(() -> new RunFolders(new File(tmp.getRoot(), "runs.jsonl")).list().get(1));
		reopen(old);
		click("step.own.columns");
		until(() -> Ui.named(w, "columns") != null);
		read();
		assertEquals("the first run's own choices", "\u2013 Maker", names().get(0));
		assertFalse("which aren't the user's last ones", saved().getJSONArray("columns").length() > 0);
	}

	private File choicesOf(int run) throws Exception {
		return on(() -> ((OwnDataRequest) new RunFolders(new File(tmp.getRoot(), "runs.jsonl")).list().get(run).getRequest()).getChoices());
	}

	private void reopen(RunFolders.Run run) throws Exception {
		on(() -> {
			java.lang.reflect.Method open = LearningWindow.class.getDeclaredMethod("open", RunModel.class, RunFolder.class, LearnRun.class);
			open.setAccessible(true);
			java.lang.reflect.Method made = LearningWindow.class.getDeclaredMethod("learnRun", RunModel.class, RunRequest.class);
			made.setAccessible(true);
			RunModel model = run.toModel();
			open.invoke(w, model, new RunFolder(run.getDir()), made.invoke(w, model, run.getRequest()));
			return null;
		});
	}

	@Test
	public void aRunWhoseTablesAreGoneSaysSo() throws Exception {
		columns("columns", "tables");
		click("main");
		ended();
		on(() -> {
			w.showStart();
			return null;
		});
		File source = new File(tmp.getRoot(), "columns");
		assertTrue(source.renameTo(new File(tmp.getRoot(), "moved")));
		reopen(on(() -> new RunFolders(new File(tmp.getRoot(), "runs.jsonl")).list().get(0)));
		click("step.own.columns");
		assertHas("These tables aren't there any more: " + source.getPath());
	}

	@Test
	public void aLongRunAsksFirst() throws Exception {
		columns("columns", "tables");
		click("learningSettings");
		click("parents3");
		click("main");
		click("main");
		assertEquals("This will take at least 1 hour 20 minutes", text("cardTitle"));
		assertEquals("That is with 3 parents for each column. With 2, it takes at least 4 minutes.", text("line0"));
		assertEquals("You can keep using UnBBayes while it runs, and stop it at any time.", text("line1"));
		click("backToColumns");
		assertEquals("nothing has started", StepState.AVAILABLE, model().getRun());
		assertFalse(new File(tmp.getRoot(), "columns-learned").exists());
		click("main");
		click("useTwo");
		ended();
		assertTrue(command(), command().contains("--max-parents 2"));
		click("step.own.columns");
		assertHas("\u2022 At most two parents for each column");
		click("learningSettings");
		click("parents3");
		click("main");
		click("main");
		assertHas("Learn with 3");
		click("main");
		ended();
		assertTrue(command(), command().contains("--max-parents 3"));
	}

	@Test
	public void twoParentsCanBeLongToo() throws Exception {
		columns("columns", "tables-long");
		click("main");
		assertEquals("This will take at least 25 minutes", text("cardTitle"));
		assertEquals("Learning fewer columns takes less time.", text("line0"));
		assertHas("Learn anyway");
		assertNull("there is no smaller number", on(() -> Ui.named(w, "useTwo")));
		click("backToColumns");
		click("learningSettings");
		click("parents3");
		click("main");
		click("main");
		click("useTwo");
		assertEquals("it asks again with the new numbers", "This will take at least 25 minutes", text("cardTitle"));
		assertEquals(StepState.AVAILABLE, model().getRun());
		click("main");
		ended();
	}

	@Test
	public void aRunThatNeedsMuchMemoryAsksFirst() throws Exception {
		columns("columns", "tables-large");
		assertEquals("5 columns to learn, from 2 tables. Time not known.", text("status"));
		click("learningSettings");
		click("parents3");
		click("main");
		click("main");
		assertEquals("This needs about 12 GB of memory", text("cardTitle"));
		assertEquals("That is with 3 parents for each column.", text("line0"));
		assertEquals("This computer has 16 GB. Other programs may become slow, or learning may stop.", text("line1"));
	}

	/** The program answered, but not with a time. */
	@Test
	public void withoutATimeNobodyHasAgreed() throws Exception {
		columns("columns", "tables-large");
		click("main");
		ended();
		assertFalse(command(), command().contains("--go-ahead"));
	}

	/** Asked with 3 parents that need too much memory, the program times nothing, for 2 parents either (#3784). */
	private void askedWithThree(String mode) throws Exception {
		columns("columns", mode);
		click("learningSettings");
		click("parents3");
		click("main");
		tick("Maker"); // so the program is asked with 3
		assertEquals("4 columns to learn, from 2 tables. Time not known.", text("status"));
	}

	@Test
	public void useTwoParentsWorksOutTheirTimeFirst() throws Exception {
		askedWithThree("tables-larger");
		click("main");
		assertEquals("This needs about 12 GB of memory", text("cardTitle"));
		on(() -> {
			((AbstractButton) Ui.named(w, "useTwo")).doClick(0);
			assertEquals("Working out the time\u2026", ((JLabel) Ui.named(w, "status")).getText());
			assertEquals("it waits", StepState.AVAILABLE, w.getModel().getRun());
			return null;
		});
		ended();
		assertTrue("the time was known: " + command(), command().contains("--max-parents 2") && command().contains("--go-ahead"));
	}

	@Test
	public void useTwoParentsAsksWhenTheyTakeLongToo() throws Exception {
		askedWithThree("tables-larger-long");
		click("main");
		click("useTwo");
		until(() -> Ui.named(w, "cardTitle") != null);
		assertEquals("This will take at least 25 minutes", text("cardTitle"));
		assertEquals("nothing has started", StepState.AVAILABLE, model().getRun());
	}

	@Test
	public void twoParentsInTheSettingsWorkOutTheirTime() throws Exception {
		askedWithThree("tables-larger-long");
		click("learningSettings");
		click("parents2");
		click("main");
		assertEquals("4 columns to learn, from 2 tables. Takes at least 25 minutes.", text("status"));
		click("main");
		assertEquals("This will take at least 25 minutes", text("cardTitle"));
		assertEquals("nothing has started", StepState.AVAILABLE, model().getRun());
	}

	/** The answer for 3 parents comes after the change to 2. */
	@Test
	public void twoParentsWhileTheTimeOfThreeIsWorkedOut() throws Exception {
		columns("columns", "tables-larger-long");
		on(() -> {
			for (String parents : new String[] { "parents3", "parents2" }) {
				((AbstractButton) Ui.named(w, "learningSettings")).doClick(0);
				((AbstractButton) Ui.named(w, parents)).doClick(0);
				((JComboBox<?>) Ui.named(w, "period")).setSelectedItem("weeks"); // other than before, so the program is asked with 3
				((AbstractButton) Ui.named(w, "main")).doClick(0);
				assertEquals("5 columns to learn, from 2 tables. Working out the time\u2026", ((JLabel) Ui.named(w, "status")).getText());
			}
			return null;
		});
		read();
		assertEquals("5 columns to learn, from 2 tables. Takes at least 25 minutes.", text("status"));
	}

	@Test
	public void learnCanBePressedBeforeTheTimeIsKnown() throws Exception {
		open("columns", "tables-slow");
		read();
		on(() -> {
			((AbstractButton) Ui.named(w, "main")).doClick(0);
			assertEquals("5 columns to learn, from 2 tables. Working out the time\u2026", ((JLabel) Ui.named(w, "status")).getText());
			assertTrue(Ui.named(w, "main").isEnabled());
			((AbstractButton) Ui.named(w, "main")).doClick(0);
			assertFalse("once is enough", Ui.named(w, "main").isEnabled());
			assertEquals("it waits", StepState.AVAILABLE, w.getModel().getRun());
			return null;
		});
		ended();
	}

	@Test
	public void aTimeThatIsNotKnownStopsNothing() throws Exception {
		columns("columns", "tables-untimed");
		assertEquals("5 columns to learn, from 2 tables. Time not known.", text("status"));
		click("main");
		ended();
		assertFalse("nobody was asked: " + command(), command().contains("--go-ahead"));
	}

	@Test
	public void aRunOverTheLimitsThatNobodyWasAskedAboutIsRefusedInWords() throws Exception {
		columns("columns", "tables-over");
		click("main");
		until(() -> w.getModel().getRun() == StepState.FAILED);
		assertHas("Learning would take too long, or too much memory", "Open Columns, leave some columns out or use 2 parents, then learn again.");
		assertFalse("it would be refused again", canClick("main"));
		assertTrue("Back to Columns", canClick("back"));
	}

	/** The program refuses periods without dates, and the settings have no place to change them then. */
	@Test
	public void thePeriodsGoWithTheirDates() throws Exception {
		columns("columns", "tables");
		weeks(3);
		select("Day");
		pick("treatAs", "Category");
		assertEquals("6 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		pick("treatAs", "Date");
		click("main");
		ended();
		assertTrue("they come back with the dates: " + command(), command().contains("--date Flight.Day --period week --test-periods 3"));
		click("step.own.columns");
		select("Day");
		pick("treatAs", "Category");
		click("main");
		ended();
		assertFalse(command(), command().contains("--period") || command().contains("--date"));
	}

	@Test
	public void tooManyPeriodsAreNotSent() throws Exception {
		columns("columns", "tables");
		File settings = new File(place(), "my-settings.json");
		for (int n : new int[] { 35, 36 }) { // of 36 weeks
			Files.write(settings.toPath(), LearnSettings.USUAL.withDate("Flight.Day").withPeriods("week", n).toJson().toString().getBytes(StandardCharsets.UTF_8));
			columns("columns", "tables");
			click("main");
			ended();
			assertEquals(command(), n == 35, command().contains("--period week --test-periods 35"));
			assertEquals(command(), n == 35, command().contains("--period"));
		}
		Files.write(settings.toPath(), LearnSettings.USUAL.withPeriods("week", 3).toJson().toString().getBytes(StandardCharsets.UTF_8));
		columns("columns", "tables");
		click("main");
		ended();
		assertFalse("nor those of no date: " + command(), command().contains("--period"));
	}

	/** An unticked box stays unticked whatever else changes (#3684). */
	@Test
	public void theOtherSettingsKeepTheMostCommonValue() {
		for (boolean tried : new boolean[] { true, false }) {
			LearnSettings s = LearnSettings.USUAL.withMostCommon(tried), day = s.withDate("Sale.Day");
			for (LearnSettings changed : new LearnSettings[] { day, day.withDate("Shop.Opened"), day.withDate(null), day.withPeriods("week", 3), s.withParents(3), s.withCasesAndSeed(5, 7) }) {
				assertEquals(changed.toJson().toString(), tried, changed.isMostCommon());
			}
		}
	}

	/** Nor does the prior change with them, and a run that names none was learned with BDeu1 (#3399). */
	@Test
	public void theOtherSettingsKeepThePrior() {
		for (String prior : new String[] { LearnSettings.BDEU1, LearnSettings.CELL1 }) {
			LearnSettings s = LearnSettings.USUAL.withPrior(prior), day = s.withDate("Sale.Day");
			for (LearnSettings changed : new LearnSettings[] { day, day.withDate("Shop.Opened"), day.withDate(null), day.withPeriods("week", 3), s.withParents(3), s.withCasesAndSeed(5, 7),
					s.withMostCommon(false), LearnSettings.fromJson(s.toJson()) }) {
				assertEquals(changed.toJson().toString(), prior, changed.getPrior());
			}
		}
		assertFalse(LearnSettings.USUAL.equals(LearnSettings.USUAL.withPrior(LearnSettings.CELL1)));
		for (String saved : new String[] { "{}", "{'prior': 'EB'}", "{'prior': 'BDeu1'}" }) {
			assertEquals(saved, LearnSettings.BDEU1, LearnSettings.fromJson(new JSONObject(saved)).getPrior());
		}
	}

	@Test
	public void anotherDateHasOtherPeriods() throws Exception {
		columns("dates", "tables");
		pick("date", "Sale.Day, from 2024-01-01 to 2024-12-05");
		weeks(3);
		pick("date", "Sale.Day, from 2024-01-01 to 2024-12-05"); // the same
		pick("date", "Shop.Opened, from 2010-03-01 to 2015-03-01");
		click("learningSettings");
		type("seed", "7");
		click("main");
		click("main");
		ended();
		assertTrue(command(), command().contains("--date Shop.Opened --seed 7 --min-support 20"));
	}

	/** The second change comes before the program has looked at the first. */
	@Test
	public void twoChangesInQuickSuccessionBothHold() throws Exception {
		columns("columns", "tables");
		on(() -> {
			for (String c : new String[] { "Maker", "Delay" }) {
				list().setRowSelectionInterval(row(c), row(c));
				list().getActionMap().get(list().getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0))).actionPerformed(null);
			}
			return null;
		});
		read();
		assertEquals("3 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		assertEquals(2, saved().getJSONArray("columns").length());
	}

	/** While the user goes on changing things, the program isn't started for each change. The other tests are without this pause. */
	@Test
	public void changesInQuickSuccessionStartTheProgramOnce() throws Exception {
		assertTrue("the user is given time", TimeCheck.USUAL_PAUSE_MILLIS >= 200);
		TimeCheck.pauseMillis = 1000; // longer than usual, so that a slow computer changes nothing
		File asked = new File(tmp.getRoot(), "asked.txt");
		List<String> program = new ArrayList<String>(LearnMTheoryTest.fake("tables"));
		program.add(1, "-Dfake.asked=" + asked);
		CountDownLatch answered = new CountDownLatch(1);
		TimeCheck time = on(() -> new TimeCheck(new File(tmp.getRoot(), "columns"), program, answered::countDown));
		JSONObject choices = new JSONObject("{'v': 1, 'choices': []}");
		for (int parents : new int[] { 2, 3, 2 }) {
			on(() -> {
				time.ask(choices, LearnSettings.USUAL.withParents(parents));
				return null;
			});
			Thread.sleep(200); // enough for a program to start
		}
		assertTrue("it answers", answered.await(45, TimeUnit.SECONDS));
		List<String> lines = Files.readAllLines(asked.toPath(), StandardCharsets.UTF_8);
		assertEquals("only the last one: " + lines, 1, lines.size());
		assertTrue(lines.get(0), lines.get(0).contains("--max-parents 2"));
	}

	/** <i>Learning settings…</i>: test on the last weeks. */
	private void weeks(int n) throws Exception {
		click("learningSettings");
		pick("period", "weeks");
		on(() -> {
			((JSpinner) Ui.named(w, "testPeriods")).setValue(n);
			return null;
		});
		click("main");
	}

	/** A program that asks for the time and quits as UnBBayes does: nobody closes the page. */
	public static final class Quits {
		public static void main(String[] args) throws Exception {
			TimeCheck.pauseMillis = 0;
			TimeCheck time = new TimeCheck(new File(args[0]), LearnMTheoryTest.fake("tables-wait"), () -> System.out.println("answered"));
			time.ask(new JSONObject("{'v': 1, 'choices': []}"), LearnSettings.USUAL);
			File temp = new File(System.getProperty("java.io.tmpdir"));
			while (temp.list((dir, name) -> name.startsWith("mebn-learning-choices")).length == 0) {
				Thread.sleep(10);
			}
			Thread.sleep(Long.parseLong(args[1]));
			System.out.println("there");
			System.exit(0);
		}
	}

	/** The program would go on for minutes, and its file has the names of the user's columns. */
	@Test
	public void quittingStopsTheProgramThatWorksOutTheTime() throws Exception {
		File temp = tmp.newFolder("temp"), source = tmp.newFolder("mine");
		for (String after : new String[] { "0", "1000" }) {
			Process p = new ProcessBuilder(FakeMebnLearning.java(), "-Djava.awt.headless=true", "-Djava.io.tmpdir=" + temp, "-cp", System.getProperty("java.class.path"), Quits.class.getName(), source.getPath(), after)
					.redirectErrorStream(true).start();
			p.getOutputStream().close();
			java.util.Scanner said = new java.util.Scanner(p.getInputStream(), "UTF-8").useDelimiter("\\A");
			String all = said.hasNext() ? said.next() : "";
			assertEquals(all, 0, p.waitFor());
			assertTrue(all, all.contains("there") && !all.contains("answered"));
			assertEquals("after " + after, 0, temp.list((dir, name) -> name.startsWith("mebn-learning-choices")).length);
		}
	}

	@Test
	public void theTimeIsRoundedDownAsTheProgramDoes() throws Exception {
		ColumnWords say = new ColumnWords(new DataWords(words, Locale.ENGLISH), Locale.ENGLISH), diga = new ColumnWords(new DataWords(new Resources_pt(), new Locale("pt")), new Locale("pt", "BR"));
		assertEquals("less than a minute", say.time(59.9));
		assertEquals("at least 1 minute", say.time(60));
		assertEquals("at least 10 minutes", say.time(659));
		assertEquals("at least 10 minutes", say.time(899));
		assertEquals("at least 1 hour 20 minutes", say.time(4999));
		assertEquals("at least 2 hours", say.time(7300));
		assertEquals("pelo menos 1 hora e 20 minutos", diga.time(4999));
		assertEquals("12 GB", say.memory(12.2e9));
		assertEquals("300 MB", say.memory(3e8));
	}

	/** The words of owndata.group_names, with its own test's numbers. */
	@Test
	public void groupsAreNamedAsTheProgramNamesThem() throws Exception {
		ColumnWords say = new ColumnWords(new DataWords(words, Locale.ENGLISH), Locale.ENGLISH), diga = new ColumnWords(new DataWords(new Resources_pt(), new Locale("pt")), new Locale("pt", "BR"));
		assertEquals("3 groups: up to 1, 1 to 2, over 2, and \u201cmissing\u201d.", say.note(number("[1.0, 2.0]").put("states", new org.json.JSONArray("[{\"state\": \"missing\", \"is\": \"missing\"}]"))));
		assertEquals("3 groups: up to 1,500,000, 1,500,000 to 2,000,000.5, over 2,000,000.5.", say.note(number("[1500000.0, 2000000.5]")));
		assertEquals("3 groups: up to 1999, 1999 to 2005, over 2005.", say.note(number("[1999.0, 2005.0]").put("years", true)));
		assertEquals("3 groups: up to 0.1234567, 0.1234567 to 0.1234568, over 0.1234568.", say.note(number("[0.1234567, 0.1234568]")));
		assertEquals("the limits of the report, where the program says them", "2 groups: up to 86.8414, over 86.8414.",
				say.note(number("[86.84132]").put("limits", new org.json.JSONArray("[86.8414]"))));
		assertEquals("a long quantile is rounded", "2 groups: up to 71.0007, over 71.0007.", say.note(number("[71.00065333333333]")));
		assertEquals("2 grupos: até 28,67, acima de 28,67.", diga.note(number("[28.67]")));
		assertEquals("1 group: any number.", say.note(number("[]")));
	}

	/** #3400: what the model has for a column of numbers, as TheoryExporter decides it. */
	@Test
	public void aColumnIsANumberInTheModelUnlessAnEmptyCellIsAState() throws Exception {
		ColumnWords say = new ColumnWords(new DataWords(words, Locale.ENGLISH), Locale.ENGLISH), diga = new ColumnWords(new DataWords(new Resources_pt(), new Locale("pt")), new Locale("pt", "BR"));
		JSONObject load = number("[1500.5]").put("edges", new org.json.JSONArray("[1500.6]")).put("smallest", 5).put("largest", 12000.75);
		assertTrue(ColumnWords.isNumberInModel(load));
		assertNull(say.staysCategory(load));
		assertEquals("5 to 12,000.75", say.range(load));
		assertEquals("5 a 12.000,75", diga.range(load));
		assertEquals("years have no comma", "1999 to 2005", say.range(number("[2001]").put("smallest", 1999.0).put("largest", 2005.0).put("years", true)));
		assertEquals("all digits", "0.1 to 71.00065333333333", say.range(number("[1]").put("smallest", 0.1).put("largest", 71.00065333333333)));

		JSONObject empty = new JSONObject(load.toString()).put("states", new org.json.JSONArray("[{\"state\": \"missing\", \"is\": \"missing\"}]"));
		assertTrue(!ColumnWords.isNumberInModel(empty));
		assertEquals("It stays a category in the model, because \u201cmissing\u201d is one of its values.", say.staysCategory(empty));
		assertEquals("its range is still said", "5 to 12,000.75", say.range(empty));
		assertTrue("a limit without end", !ColumnWords.isNumberInModel(new JSONObject(load.toString()).put("edges", new org.json.JSONArray("[null]"))));

		JSONObject old = number("[1500.5]"); // the check of 0.4.0
		assertTrue(!ColumnWords.isNumberInModel(old));
		assertNull(say.staysCategory(old));
		assertNull(say.range(old));
		assertNull("left out", say.range(new JSONObject(load.toString()).put("learn", false)));
	}

	private static JSONObject number(String cuts) {
		return new JSONObject("{\"learn\": true, \"reason\": \"numbers\", \"cuts\": " + cuts + "}");
	}

	/** <i>Decide…</i> goes through every table with a link that waits (reviewer on #3614). */
	@Test
	public void decideGoesOnToTheNextTable() throws Exception {
		open("waiting");
		click("decideLinks");
		assertHas("Keys of Repair");
		click("main");
		until(() -> Ui.named(w, "keysOf") != null && "Visit".equals(((JComboBox<?>) Ui.named(w, "keysOf")).getSelectedItem()));
		assertHas("Keys of Visit");
		click("cancelKeys");
		click("main"); // its link still waits, so its column is far from every other one
		select("Kind");
		assertEquals("Nothing: no column above it is close enough.", text("canDependOn"));
	}

	/** Every page is painted in both languages; a missing word would throw. */
	@Test
	public void thePageIsPainted() throws Exception {
		columns("columns", "tables");
		for (String part : new String[] { null, "learningSettings" }) {
			if (part != null) {
				click(part);
			}
			on(() -> {
				w.setSize(1100, 800);
				layOut(w);
				BufferedImage image = new BufferedImage(1100, 800, BufferedImage.TYPE_INT_RGB);
				w.paint(image.getGraphics());
				return null;
			});
		}
		JSONObject recorded;
		try (InputStream in = OwnTablesCase.class.getResourceAsStream("check-data.json")) {
			recorded = new JSONObject(new JSONTokener(in));
		}
		ColumnWords diga = new ColumnWords(new DataWords(new Resources_pt(), new Locale("pt")), new Locale("pt", "BR"));
		StringBuilder all = new StringBuilder();
		for (JSONObject c : TablesCheck.objects(recorded.getJSONObject("columns").getJSONArray("answers").getJSONObject(0).getJSONObject("check").getJSONArray("columns"))) {
			if (!Arrays.asList("key", "link").contains(c.getString("reason"))) {
				all.append(diga.kind(c)).append(": ").append(diga.note(c)).append('\n');
			}
		}
		assertTrue(all.toString(), all.toString().contains("Categoria: Mantém ATL, BOS, LAX, MCO e ORD. Os outros 4 valores, em 30 linhas, viram \u201cother\u201d."));
		assertEquals("Não pode ser um número: \u201cnew\u201d não é.", diga.refused("choices: Machine.Age can't be a number: 'new' isn't one"));
		assertEquals("Machine.Age", ColumnWords.refusedColumn("choices: Machine.Age can't be a number: 'new' isn't one"));
		assertEquals(Collections.emptyList(), diga.states(new JSONObject()));
	}

	private static void layOut(java.awt.Container c) {
		c.doLayout();
		for (Component child : c.getComponents()) {
			if (child instanceof java.awt.Container) {
				layOut((java.awt.Container) child);
			}
		}
	}
}
