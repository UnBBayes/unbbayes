package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

import javax.swing.JComponent;
import javax.swing.JTable;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Learning again from the page <i>Review</i>, without an arc, with another path or without a column, and how the page <i>Columns</i> shows it (#3022). */
public class LearnAgainTest extends OwnTablesCase {

	private static final String[] ORDER = { "Plane.Maker", "Flight.Crew", "Flight.Delay", "Plane.Size", "Flight.From" };
	/** The recorded run of the factory, as one that learned from the tables {@code columns}. */
	private static final String[] NAMES = { "Machine.Type", "Plane.Maker", "Machine.Stopped", "Plane.Size", "Reading.Temperature", "Flight.Delay", "Reading.Load", "Flight.Crew",
			"Reading.Machine", "Flight.Plane", "Alarm.Machine+Day", "Flight.Plane", "Alarm.Kind", "Flight.From" };
	/** From a flight to its plane, to that plane's flights and back: the same plane. */
	private static final JSONArray ROUND = new JSONArray(Arrays.asList("Flight.Plane", "~Flight.Plane", "Flight.Plane"));

	private File run, choices;

	/** Opens the page Review of a run that learned from these tables. @param same the paths that lead to the same rows as the first arc's */
	private void review(String mode, JSONArray... same) throws Exception {
		open("columns", mode);
		run = new File(tmp.getRoot(), "run");
		for (String name : new String[] { "report.json", "events.jsonl", "learned/theory.json", "check/data/labels.json", "check/data/groups.json" }) {
			InputStream in = LearnAgainTest.class.getResourceAsStream("/review/factory/" + name);
			Scanner all = new Scanner(in, "UTF-8").useDelimiter("\\A");
			String text = all.next();
			all.close();
			for (int i = 0; i < NAMES.length; i += 2) {
				text = text.replace(NAMES[i], NAMES[i + 1]);
			}
			if ("report.json".equals(name)) {
				JSONObject report = new JSONObject(text);
				report.getJSONArray("arcs").getJSONObject(0).put("same_rows", new JSONArray(Arrays.asList(same)));
				text = report.toString();
			}
			File to = new File(run, name);
			to.getParentFile().mkdirs();
			Files.write(to.toPath(), text.getBytes(StandardCharsets.UTF_8));
		}
		choices = new File(tmp.getRoot(), "run-choices.json");
		Files.write(choices.toPath(), new JSONObject().put("v", 1).put("choices", new JSONArray()).put("order", new JSONArray(ORDER)).toString().getBytes(StandardCharsets.UTF_8));
		reopen();
	}

	/** The tables have no stated key any more, so the way on is the page Data. */
	@Test
	public void whatMustBeDecidedFirstOpensData() throws Exception {
		review("tables");
		File other = tmp.newFolder("nokeys");
		open(new OwnDataRequest(other, choices, LearnSettings.USUAL, true, run), false);
		on(() -> {
			w.show(w.getModel().getPath().steps().get(4));
			return null;
		});
		click("remove");
		timed();
		assertEquals("The tables have changed since this run, and something must be decided first.", text("againTime"));
		assertEquals("Open Data", on(() -> ((javax.swing.AbstractButton) Ui.named(w, "main")).getText()));
		click("main");
		assertEquals("own.data", step());
		assertEquals("Machine and Reading need a key before you can go on.", text("dataLine"));
		assertNull("the question is over", text("cardTitle"));
	}

	private void reopen() throws Exception {
		reopen(LearnSettings.USUAL);
	}

	private void reopen(LearnSettings settings) throws Exception {
		final OwnDataRequest request = new OwnDataRequest(new File(tmp.getRoot(), "columns"), choices, settings, true, run);
		open(request, false);
		on(() -> {
			w.show(w.getModel().getPath().steps().get(4));
			return null;
		});
		assertEquals("own.review", step());
	}

	/** @return the run, opened in the window */
	private LearnRun open(OwnDataRequest request, boolean start) throws Exception {
		return on(() -> {
			java.lang.reflect.Method made = LearningWindow.class.getDeclaredMethod("learnRun", RunModel.class, RunRequest.class);
			made.setAccessible(true);
			java.lang.reflect.Method open = LearningWindow.class.getDeclaredMethod("open", RunModel.class, RunFolder.class, LearnRun.class);
			open.setAccessible(true);
			RunModel model = new RunModel(LearningPaths.OWN_DATA, "columns");
			LearnRun made1 = (LearnRun) made.invoke(w, model, request);
			if (start) {
				made1.start();
			} else {
				model.replay(new RunFolder(request.getOutDir()).readEvents());
			}
			open.invoke(w, model, new RunFolder(request.getOutDir()), made1);
			return made1;
		});
	}

	/** Waits until the card says how long it takes, or why it can't be done. */
	private void timed() throws Exception {
		until(() -> !plain(((javax.swing.JLabel) Ui.named(w, "againTime")).getText()).endsWith("\u2026"));
	}

	private void ended() throws Exception {
		until(() -> w.getModel().getRun() == StepState.DONE && w.getStep().getId().equals("own.quality"));
	}

	/** @return the choices that the run that is open was started with */
	private JSONObject sent() throws Exception {
		String command = on(() -> w.getModel().getLines().get(0));
		String file = command.substring(command.indexOf("--choices ") + "--choices ".length()).split(" --")[0];
		return new JSONObject(new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8));
	}

	private static String arcs(JSONObject choices) {
		List<String> all = new ArrayList<String>();
		for (JSONObject a : TablesCheck.objects(choices.optJSONArray("arcs"))) {
			all.add(a.getString("choice") + " " + a.getString("parent") + " to " + a.getString("child") + " over " + TablesCheck.strings(a.getJSONArray("links")));
		}
		return all.toString();
	}

	private void toColumns() throws Exception {
		click("step.own.columns");
		until(() -> Ui.named(w, "columns") != null);
		read();
	}

	/** Ticks a column on the page Columns, or takes its tick away. */
	private void tick(String column) throws Exception {
		on(() -> {
			JTable t = (JTable) Ui.named(w, "columns");
			for (int i = 0; i < t.getRowCount(); i++) {
				if (column.equals(t.getValueAt(i, 1))) {
					t.setRowSelectionInterval(i, i);
				}
			}
			t.getActionMap().get("tick").actionPerformed(null);
			return null;
		});
		read();
	}

	@Test
	public void anArcIsRemovedAndEverythingIsLearnedAgain() throws Exception {
		review("tables");
		byte[] before = Files.readAllBytes(new File(run, "report.json").toPath());
		assertEquals("Maker \u2192 Delay", text("arcTitle"));
		click("remove");
		timed();
		assertEquals("Remove Maker \u2192 Delay and learn again?", text("cardTitle"));
		assertEquals("Delay is learned without this arc. Another arc may take its place.", text("line0"));
		assertHas("Everything is learned and tested again, as a new run. The run you are looking at stays as it is, and you can open it from the start page.",
				"The same rows are tested once more, so the new score is no longer independent.");
		assertEquals("Takes at least 4 minutes.", text("againTime"));
		click("backToReview");
		assertEquals("Maker \u2192 Delay", text("arcTitle"));
		toColumns();
		assertNull("nothing was changed", text("arc0"));
		assertEquals("the time without the change", "5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		assertFalse("nor were the user's last choices", new File(place(), "my-choices.json").exists());
		click("step.own.review");
		click("remove");
		timed();
		click("main");
		ended();
		assertEquals("[remove Plane.Maker to Flight.Delay over [Flight.Plane]]", arcs(sent()));
		assertEquals("with the run's own choices", Arrays.asList(ORDER), TablesCheck.strings(sent().getJSONArray("order")).subList(0, ORDER.length));
		assertTrue("in a new folder", new File(tmp.getRoot(), "columns-learned/learned/learned.ubf").isFile());
		assertTrue("the first run stays as it was", Arrays.equals(before, Files.readAllBytes(new File(run, "report.json").toPath())));
		toColumns();
		assertHas("Changes to the arcs");
		assertEquals("Maker \u2192 Delay by Plane: removed", text("arc0"));
		assertEquals("You made these on Review. They count each time you learn.", text("arcsLine"));
		assertNull(text("arcWaits0"));
		click("undoArc0");
		assertNull(text("arc0"));
		assertEquals("[]", arcs(saved()));
		click("main");
		ended();
		assertEquals("[]", arcs(sent()));
	}

	@Test
	public void goingToAnotherStepForgetsTheQuestion() throws Exception {
		review("tables");
		click("remove");
		timed();
		toColumns();
		assertNull(text("arc0"));
		assertEquals("5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		click("step.own.review");
		assertNull(text("cardTitle"));
		click("remove");
		on(() -> {
			w.updateUI(); // the theme changed
			return null;
		});
		assertNull(text("cardTitle"));
		assertEquals("Maker \u2192 Delay", text("arcTitle"));
	}

	@Test
	public void anotherPathIsUsed() throws Exception {
		review("tables", ROUND);
		assertFalse("it goes that way already", canClick("usePath"));
		click("path1");
		click("usePath");
		timed();
		assertEquals("Learn again with this path?", text("cardTitle"));
		assertEquals("Maker \u2192 Delay then goes by Plane, then the Flight rows that name this row in Plane, then Plane.", text("line0"));
		click("main");
		ended();
		assertEquals("[use Plane.Maker to Flight.Delay over [Flight.Plane, ~Flight.Plane, Flight.Plane]]", arcs(sent()));
		toColumns();
		assertEquals("Maker \u2192 Delay by Plane, then the Flight rows that name this row in Plane, then Plane: this path is used", text("arc0"));
	}

	/** The program refuses two choices about paths to the same rows. */
	@Test
	public void aLaterChoiceReplacesTheOneAboutTheSameRows() throws Exception {
		review("tables", ROUND);
		click("remove");
		timed();
		assertEquals("Delay is learned without this arc, on any path that leads to the same rows. Another arc may take its place.", text("line0"));
		click("backToReview");
		toColumns();
		List<String> path = Arrays.asList("Flight.Plane"), round = TablesCheck.strings(ROUND);
		on(() -> {
			tables().choose(TablesCheck.arc("Flight.Delay", "Plane.Maker", round, Arrays.asList(path), TablesCheck.USE));
			tables().choose(TablesCheck.arc("Flight.Delay", "Flight.Crew", new ArrayList<String>(), new ArrayList<List<String>>(), TablesCheck.REMOVE));
			tables().choose(TablesCheck.arc("Flight.Delay", "Plane.Maker", path, Arrays.asList(round), TablesCheck.REMOVE));
			return null;
		});
		assertEquals("[remove Flight.Crew to Flight.Delay over [], remove Plane.Maker to Flight.Delay over [Flight.Plane]]", arcs(saved()));
		assertEquals("Crew \u2192 Delay within the same row: removed", text("arc0"));
	}

	@Test
	public void aColumnThatGivesTheAnswerAwayIsLeftOut() throws Exception {
		review("tables");
		click("givesAway");
		timed();
		assertEquals("Leave Maker out and learn again?", text("cardTitle"));
		assertHas("The model then has no Maker, so nothing is predicted from it. You can take it in again on Columns.");
		click("main");
		ended();
		JSONObject left = sent().getJSONArray("columns").getJSONObject(0);
		assertEquals("Maker leave-out", left.getString("column") + " " + left.getString("treat"));
		toColumns();
		assertEquals("4 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
	}

	/** The program would refuse the whole run: "Plane.Maker isn't learned", "there is no path". */
	@Test
	public void aChoiceThatHasNothingToHoldOnToWaits() throws Exception {
		review("tables");
		click("remove");
		timed();
		click("main");
		ended();
		toColumns();
		tick("Maker");
		assertEquals("Not used now. Maker isn't learned.", text("arcWaits0"));
		click("main");
		ended();
		assertEquals("it isn't sent", "[]", arcs(sent()));
		toColumns();
		tick("Maker");
		assertNull("and it is back with its column", text("arcWaits0"));
		on(() -> {
			tables().order(Arrays.asList("Flight.Delay", "Plane.Maker", "Flight.Crew", "Plane.Size", "Flight.From"), null);
			return null;
		});
		assertEquals("Not used now. Maker comes after Delay in the order.", text("arcWaits0"));
		assertEquals("[]", arcs(on(() -> tables().toLearn())));
		assertEquals("[remove Plane.Maker to Flight.Delay over [Flight.Plane]]", arcs(saved()));
	}

	/** The question about a column asks for the time without the arcs of that column, as the run does. */
	@Test
	public void theArcsOfAColumnThatIsLeftOutAreNotSent() throws Exception {
		review("tables");
		toColumns();
		on(() -> {
			TablesCheck t = tables();
			t.choose(TablesCheck.arc("Flight.Delay", "Plane.Maker", Arrays.asList("Flight.Plane"), new ArrayList<List<String>>(), TablesCheck.REMOVE));
			for (String name : new String[] { "Plane.Maker", "Flight.Delay" }) {
				String[] at = name.split("\\.");
				assertEquals(name, "[]", arcs(t.toLearn(t.withoutColumn(new JSONObject().put("table", at[0]).put("column", at[1])))));
			}
			assertEquals("another column", 1, t.toLearn(t.withoutColumn(new JSONObject().put("table", "Plane").put("column", "Size"))).getJSONArray("arcs").length());
			return null;
		});
	}

	/** Back is pressed while the program still looks at the tables without the column. */
	@Test
	public void goingBackWhileTheProgramLooksChangesNothing() throws Exception {
		review("tables");
		click("givesAway");
		timed();
		on(() -> {
			((javax.swing.AbstractButton) Ui.named(w, "main")).doClick(0);
			assertTrue("the program is looking", tables().isTrying());
			((javax.swing.AbstractButton) Ui.named(w, "backToReview")).doClick(0);
			assertFalse("nobody waits for its answer", tables().isTrying());
			return null;
		});
		toColumns();
		assertEquals("5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		assertFalse("nothing has started", new File(tmp.getRoot(), "columns-learned").exists());
	}

	@Test
	public void aLinkOrTheOtherPathCanBeGone() throws Exception {
		review("tables");
		toColumns();
		List<String> gone = Arrays.asList("Flight.Route");
		on(() -> {
			tables().choose(TablesCheck.arc("Flight.Delay", "Plane.Maker", gone, new ArrayList<List<String>>(), TablesCheck.REMOVE));
			return null;
		});
		assertEquals("Not used now. Flight.Route isn't a link any more.", text("arcWaits0"));
		on(() -> {
			tables().forget(tables().arcs().get(0));
			tables().choose(TablesCheck.arc("Flight.Delay", "Plane.Maker", Arrays.asList("Flight.Plane"), Arrays.asList(gone), TablesCheck.USE));
			return null;
		});
		assertEquals("Not used now. Only one path is left, so there is nothing to choose.", text("arcWaits0"));
		assertEquals("[]", arcs(on(() -> tables().toLearn())));
	}

	private TablesCheck tables() throws Exception {
		java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("tables");
		f.setAccessible(true);
		return (TablesCheck) f.get(w);
	}

	/** The tables are the same, and only the choices about the arcs are others (#3784). */
	@Test
	public void theTimeIsWorkedOutAgainForAnotherArc() throws Exception {
		review("tables");
		toColumns();
		assertEquals("5 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
		click("step.own.review");
		on(() -> {
			((javax.swing.AbstractButton) Ui.named(w, "remove")).doClick(0);
			assertEquals("that was the time with the arc", "Working out the time\u2026", plain(((javax.swing.JLabel) Ui.named(w, "againTime")).getText()));
			return null;
		});
		timed();
		assertEquals("Takes at least 4 minutes.", text("againTime"));
	}

	@Test
	public void aLongRunStillAsks() throws Exception {
		review("tables-long");
		click("remove");
		timed();
		assertEquals("Takes at least 25 minutes.", text("againTime"));
		on(() -> {
			((javax.swing.AbstractButton) Ui.named(w, "main")).doClick(0);
			assertNotNull("the time is known, so it isn't worked out twice", Ui.named(w, "backToColumns"));
			return null;
		});
		assertEquals("own.columns", step());
		assertEquals("This will take at least 25 minutes", text("cardTitle"));
		assertFalse("nothing has started", new File(tmp.getRoot(), "columns-learned").exists());
		click("backToColumns");
		assertEquals("Maker \u2192 Delay by Plane: removed", text("arc0"));
		click("main");
		click("main");
		ended();
		assertEquals("[remove Plane.Maker to Flight.Delay over [Flight.Plane]]", arcs(sent()));
	}

	/** The run without the arc is compared with this one, so it keeps the prior, whatever the user chose for other tables (#3399, the reviewer on #4322). */
	@Test
	public void removingAnArcKeepsTheRunsPrior() throws Exception {
		review("tables");
		for (String prior : new String[] { LearnSettings.CELL1, LearnSettings.BDEU1 }) {
			reopen(LearnSettings.USUAL.withPrior(prior));
			click("remove");
			timed();
			click("main");
			ended();
			String command = on(() -> w.getModel().getLines().get(0));
			assertEquals(command, prior.equals(LearnSettings.CELL1), command.contains("--prior CELL1"));
			assertEquals("[remove Plane.Maker to Flight.Delay over [Flight.Plane]]", arcs(sent()));
		}
	}

	@Test
	public void whatWasChangedOnColumnsIsSaid() throws Exception {
		review("tables");
		toColumns();
		tick("Maker");
		click("step.own.review");
		click("remove");
		timed();
		assertHas("The new run also has what you changed on Data and Columns since this one.");
		assertEquals("there is no such arc now", "Maker isn't learned.", text("againTime"));
		assertFalse(canClick("main"));
		click("backToReview");
		toColumns();
		assertEquals("the time is asked for again, without the change", "4 columns to learn, from 2 tables. Takes at least 4 minutes.", text("status"));
	}

	@Test
	public void tablesThatCannotBeReadSaySo() throws Exception {
		review("tables");
		on(() -> {
			w.fake = LearnMTheoryTest.fake("fail");
			return null;
		});
		click("remove");
		timed();
		assertEquals("The tables couldn't be checked: mebn-learning gave no reason.", text("againTime"));
		assertFalse(canClick("main"));
		click("backToReview");
		assertTrue(new File(tmp.getRoot(), "columns").renameTo(new File(tmp.getRoot(), "moved")));
		reopen();
		assertNull("there is nothing to learn from", on(() -> Ui.named(w, "remove")));
		assertNull(on(() -> Ui.named(w, "givesAway")));
		assertNotNull(text("arcTitle"));
	}

	/** A reason can take more lines than the time, and the buttons stay in the card. */
	@Test
	public void theCardGrowsWithItsText() throws Exception {
		String[] time = { "Takes less than a minute." };
		on(() -> {
			DataWords say = new DataWords(words, java.util.Locale.US);
			ColumnsCard.Again card = new ColumnsCard.Again(say, new ColumnWords(say, java.util.Locale.US), "Learn again?", new ArrayList<String>(), "Back", new ColumnsCard.Again.Actions() {
				public String problem() {
					return null;
				}

				public String time() {
					return time[0];
				}

				public boolean canLearn() {
					return true;
				}

				public void learn() {
				}

				public boolean mustDecide() {
					return false;
				}

				public void openData() {
				}

				public void back() {
				}
			});
			card.addNotify(); // as in a window: Swing keeps the sizes of what was never laid out
			card.setSize(900, 600);
			card.validate();
			int before = card.getPreferredSize().height;
			time[0] = "A reason that is much longer than the time, so that it takes a second line on the card, and then one more line after that.";
			card.refresh();
			assertTrue(card.getPreferredSize().height > before + 10);
			return null;
		});
	}

	@Test
	public void oneRunAtATimeLearnsFromTheTables() throws Exception {
		review("tables");
		on(() -> {
			w.fake = LearnMTheoryTest.fake("own-test-wait");
			return null;
		});
		LearnRun other = open(new OwnDataRequest(new File(tmp.getRoot(), "columns"), choices, LearnSettings.USUAL, true, new File(tmp.getRoot(), "other")), true);
		until(() -> other.getModel().getLines().contains("ready"));
		reopen();
		assertFalse(canClick("remove"));
		assertFalse(canClick("givesAway"));
		assertEquals("A run on the same tables is going on. Wait until it ends.", on(() -> ((JComponent) Ui.named(w, "remove")).getToolTipText()));
		on(() -> {
			other.cancel();
			return null;
		});
		until(() -> Ui.named(w, "remove").isEnabled());
	}
}
