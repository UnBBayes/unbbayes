package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JSpinner;

import org.json.JSONObject;
import org.junit.Test;

/**
 * <i>Set up</i> of a check of the learner (#3024), headless. {@link FakeMebnLearning} plays back what the real {@code describe} said about the vehicle
 * model with several populations.
 */
public class SetupPageTest extends OwnTablesCase {

	private File file(String name) throws Exception {
		File f = new File(tmp.getRoot(), name);
		assertTrue(f.exists() || f.createNewFile());
		return f;
	}

	/** Opens a model on the start page. */
	private void check(String model, String mode) throws Exception {
		file(model);
		answer(new File(tmp.getRoot(), model));
		on(() -> {
			w.fake = LearnMTheoryTest.fake(mode);
			return null;
		});
		click("chooseMTheory");
	}

	/** What the user chooses the next times. */
	private void answer(File chosen) throws Exception {
		on(() -> {
			((StartPage) startPage()).asker = (over, title, proposed, filter, extensions) -> chosen;
			return null;
		});
	}

	private void population(String name) throws Exception {
		answer(file(name));
		click("changePopulation");
	}

	@Override
	void read() throws Exception {
		until(() -> Ui.named(w, "status") == null || !((JLabel) Ui.named(w, "status")).getText().endsWith("\u2026"));
	}

	private void type(String seed) throws Exception {
		on(() -> {
			((JFormattedTextField) Ui.named(w, "seed")).setText(seed);
			return null;
		});
	}

	/** The run folder as a screen reader has it. */
	private String folder() throws Exception {
		return on(() -> Ui.named(w, "folder").getAccessibleContext().getAccessibleName());
	}

	private File root(String name) {
		return new File(tmp.getRoot(), name);
	}

	@Test
	public void itSaysWhatThereIsToLearnBeforeAnythingIsDrawn() throws Exception {
		file("VehicleIdentification.population.json"); // beside the model, so it is proposed
		check("VehicleIdentification.ubf", "ok");
		assertEquals("check.setup", step());
		assertEquals("VehicleIdentification.ubf", text("model"));
		assertEquals("7 attributes to learn, 8 arcs between them.", text("toLearn"));
		assertEquals("The learner can express 6 of the 8 arcs.", text("learnable"));
		assertHas("From VehicleIdentification.population.json.", "Which 2 can't it express, and why?");
		assertTrue(canClick("main"));
		assertNull("only when asked", text("reasons"));
		click("whyNot");
		assertEquals("Speed\u00A0\u2192\u00A0MTI: more than one chain of links leads from one to the other at once.Speed\u00A0\u2192\u00A0Speed: it depends on itself, for example at the step before.",
				text("reasons").replace("\n", ""));
		population("p60.json");
		assertHas("Region", "Object", "60 + 120", "TimeStep", "Ready.", "From p60.json.");
		assertTrue("the list stays open", text("reasons").startsWith("Speed"));
		assertNull(text("notGiven"));
		assertTrue(canClick("main"));
	}

	@Test
	public void withoutAPopulationItAsksForOne() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		assertTrue(text("populationNone").startsWith("Choose a population file"));
		assertEquals("Choose a population file to go on.", text("status"));
		assertFalse(canClick("main"));
	}

	@Test
	public void itSaysWhatThePopulationLeavesOut() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		population("no-links.json");
		assertEquals("This population doesn't give Location, ReportedObject and ReportedRegion. Their values are drawn like those of attributes, so they link nothing.", text("notGiven"));
		assertEquals("The learner can express 1 of the 8 arcs.", text("learnable"));
		assertTrue(canClick("main"));
		population("one-link-missing.json");
		assertEquals("This population gives Location for only 59 of 60. The run may stop because of that.", text("partlyGiven"));
		assertTrue("it may also go well", canClick("main"));
		population("no-objects.json");
		assertEquals("ReportedObject can't be drawn: its values are of the type Object, and there are none in this population.", text("noValues"));
		assertEquals("This population can't be used.", text("status"));
		assertFalse("the sampler always stops there", canClick("main"));
		population("nothing.json");
		assertEquals("With this population there is nothing to learn.", text("status"));
		assertFalse(canClick("main"));
	}

	@Test
	public void itSaysWhichFileCantBeRead() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		population("wrong-type.json");
		assertEquals("wrong-type.json: the model has no entity type 'Planet'; it has Object, Region, Report, TimeStep", text("populationProblemWords"));
		assertEquals("our words first, in the window's language", "This file can't be used as a population for this model.", text("populationProblem"));
		assertEquals("This population can't be used.", text("status"));
		assertEquals("From wrong-type.json.", text("populationFile"));
		assertNull("asking again changes nothing", on(() -> Ui.named(w, "tryAgain")));
		assertEquals("the model is fine", "7 attributes to learn, 8 arcs between them.", text("toLearn"));
		assertFalse(canClick("main"));
		answer(file("Broken.ubf"));
		click("changeModel");
		assertEquals("This model can't be used.", text("modelProblem"));
		assertEquals("This model can't be used.", text("status"));
		assertTrue(text("modelProblemWords").startsWith("Broken.ubf: no PrOwl"));
		assertEquals("MEBN Learning: Broken", on(() -> w.getTitle()));
		assertNull(text("toLearn"));
		assertFalse(canClick("main"));
	}

	/** The program can fail for reasons of its own: that doesn't make the model bad, and it can be asked again. */
	@Test
	public void aFailureWithoutAReasonDoesntBlameTheModel() throws Exception {
		File fails = file("describe-fails");
		check("VehicleIdentification.ubf", "ok");
		assertEquals("The model couldn't be read just now.", text("modelProblem"));
		assertEquals("The model couldn't be read just now.", text("status"));
		assertEquals("mebn-learning ended with code 1.MemoryError", text("modelProblemWords").replace("\n", ""));
		assertFalse(canClick("main"));
		click("tryAgain");
		assertEquals("still", "The model couldn't be read just now.", text("modelProblem"));
		assertTrue(fails.delete());
		click("tryAgain");
		assertNull(text("modelProblem"));
		assertEquals("7 attributes to learn, 8 arcs between them.", text("toLearn"));
		assertEquals("Choose a population file to go on.", text("status"));
	}

	@Test
	public void aSeedHasAFolderOfItsOwn() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		population("p60.json");
		assertEquals(root("VehicleIdentification-learned-seed1").getPath(), folder());
		type("1234");
		on(() -> {
			((JSpinner) Ui.named(w, "seedSpinner")).commitEdit();
			return null;
		});
		assertEquals("a name has no commas", "1234", on(() -> ((JFormattedTextField) Ui.named(w, "seed")).getText()));
		assertEquals(root("VehicleIdentification-learned-seed1234").getPath(), folder());
		click("newSeed");
		assertEquals(root("VehicleIdentification-learned-seed" + on(() -> ((JSpinner) Ui.named(w, "seedSpinner")).getValue())).getPath(), folder());
		File full = tmp.newFolder("full");
		assertTrue(new File(full, "mine.txt").createNewFile());
		answer(full);
		type("5");
		on(() -> {
			((JSpinner) Ui.named(w, "seedSpinner")).commitEdit();
			return null;
		});
		click("changeFolder");
		assertEquals("a run never goes among other files", new File(full, "VehicleIdentification-learned-seed5").getPath(), folder());
		File empty = tmp.newFolder("empty");
		answer(empty);
		click("changeFolder");
		assertEquals(empty.getPath(), folder());
		assertTrue(canClick("main"));
		assertTrue(new File(empty, "came-later.txt").createNewFile());
		click("main");
		assertEquals("nothing started", "check.setup", step());
		assertTrue(text("status").startsWith("The run folder already holds files"));
		answer(file("a-file"));
		click("changeFolder");
		assertEquals("The run folder is a file.", text("status"));
	}

	/** Swing's pages break lines only at spaces and hyphens, so a long path was cut at the card's edge. */
	@Test
	public void aLongPathIsShownInFull() throws Exception {
		String path = "/data/with a space/" + "deep/deep/deep/deep/deep/deep/deep/deep/deep/" + "a_name_that_is_longer_than_one_line_of_the_card_can_be_at_this_width/run";
		String html = on(() -> {
			JLabel l = Ui.flowing("", java.awt.Font.PLAIN, Ui.BODY, java.awt.Color.BLACK);
			Ui.path(l, path);
			l.setBounds(0, 0, 220, 400);
			for (String line : l.getText().replaceAll("</?(html|body)>|</div>", "").split("<div>")) {
				assertTrue(line, l.getFontMetrics(l.getFont()).stringWidth(line) <= 220);
			}
			return l.getText();
		});
		assertEquals(path, html.replaceAll("<[^>]*>", ""));
		assertTrue(html, html.split("<div>").length > 3);
		assertTrue("a line ends after a folder, not in its name: " + html, html.contains("deep/</div><div>") && !html.matches(".*(d|de|dee|deep)</div>.*"));
	}

	@Test
	public void itDrawsAndLearnsWithWhatIsOnThePage() throws Exception {
		check("VehicleIdentification.ubf", "events");
		population("p60.json");
		type("no number");
		click("main");
		assertEquals("The seed must be a whole number.", text("status"));
		type("42"); // not committed: Ctrl+Enter doesn't leave the field
		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null);
			return null;
		});
		until(() -> w.getModel().getRun() == StepState.DONE);
		File dir = root("VehicleIdentification-learned-seed42");
		assertTrue(new File(dir, "original.ubf").isFile());
		assertEquals("check.compare", step());

		click("step.check.setup"); // what it was, ready for the next one
		assertEquals("42", on(() -> ((JFormattedTextField) Ui.named(w, "seed")).getText()));
		assertHas("From p60.json.", "7 attributes to learn, 8 arcs between them.", "Draw data and learn");
		assertEquals(root("VehicleIdentification-learned-seed42-2").getPath(), folder());

		List<RunFolders.Run> runs = new RunFolders(root("runs.jsonl")).list();
		assertEquals(1, runs.size());
		JSONObject inputs = runs.get(0).getRequest().toJson();
		assertEquals(42, inputs.getInt("seed"));
		assertEquals(root("p60.json").getPath(), inputs.getString("population"));
	}

	@Test
	public void afterTheRunCompareSaysHowCloseItCame() throws Exception {
		check("VehicleIdentification.ubf", "events");
		population("p60.json");
		click("main");
		until(() -> w.getModel().getRun() == StepState.DONE);
		assertEquals("4 of 6 arcs recovered, 3 differences", text("compareHeadline"));
		assertEquals("One run, seed 7.", text("status"));
		File dir = root("VehicleIdentification-learned-seed1"), to = new File(dir, "c.md");
		List<String> proposed = new ArrayList<String>();
		on(() -> {
			w.saver = (over, words, file) -> {
				proposed.add(file.getName());
				return to;
			};
			return null;
		});
		click("export");
		assertEquals("VehicleIdentification, comparison.html", proposed.get(0));
		assertEquals("Saved in " + to, text("status"));
		String md = new String(java.nio.file.Files.readAllBytes(to.toPath()), "UTF-8");
		assertTrue(md, md.startsWith("# 4 of 6 arcs recovered, 3 differences\n\nMEBN Learning, VehicleIdentification."));
		on(() -> {
			w.updateUI(); // a new theme builds the page again
			return null;
		});
		assertEquals("4 of 6 arcs recovered, 3 differences", text("compareHeadline"));
		click("main");
		assertEquals("Learn again goes to Set up", "check.setup", step());
		assertHas("From p60.json.");

		java.nio.file.Files.write(new File(dir, "report.json").toPath(), "{}".getBytes("UTF-8"));
		click("step.check.compare");
		assertHas("The report of this run can't be read. It may have been made with another version of mebn-learning");
		assertFalse("nothing to export", canClick("export"));
		assertTrue(canClick("openBoth"));
		assertTrue(canClick("main"));
	}

	@Test
	public void reviewShowsWhatCameBackAndLeadsToAsk() throws Exception {
		check("VehicleIdentification.ubf", "events");
		population("p60.json");
		click("main");
		until(() -> w.getModel().getRun() == StepState.DONE);
		click("step.check.review");
		assertEquals("It recovered 4 of the 6 arcs it can express", text("checkReviewTitle"));
		assertEquals("Compared with VehicleIdentification.", text("status"));
		assertEquals("the first one with the most differences", "ObjectType", text("attributeTitle"));
		click("asList");
		on(() -> {
			((javax.swing.JTable) Ui.named(w, "checkReviewList")).setRowSelectionInterval(6, 6);
			w.updateUI(); // a new theme builds the page again
			return null;
		});
		assertEquals("MTI", text("attributeTitle"));
		assertNotNull("still the list", on(() -> Ui.named(w, "checkReviewList")));
		click("edit");
		assertEquals("openLearned " + new File(root("VehicleIdentification-learned-seed1"), "learned/learned.ubf"), askedHost.get(askedHost.size() - 1));
		click("main");
		assertEquals("check.ask", step());

		File dir = root("VehicleIdentification-learned-seed1");
		assertTrue(new File(dir, "mapping.json").delete());
		click("step.check.review");
		assertEquals("only the groups are gone", "It recovered 4 of the 6 arcs it can express", text("checkReviewTitle"));
		java.nio.file.Files.write(new File(dir, "report.json").toPath(), "{}".getBytes("UTF-8"));
		click("step.check.compare");
		click("step.check.review");
		assertHas("The report of this run can't be read. It may have been made with another version of mebn-learning");
		assertTrue("the model can still be opened", canClick("edit"));
		assertTrue(canClick("main"));
	}

	@Test
	public void whileTheProgramReadsNothingCanStart() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		on(() -> {
			w.fake = LearnMTheoryTest.fake("describe-wait");
			return null;
		});
		answer(file("Other.ubf"));
		on(() -> {
			((javax.swing.AbstractButton) Ui.named(w, "changeModel")).doClick(0);
			assertEquals("Reading the model\u2026", ((JLabel) Ui.named(w, "status")).getText());
			assertFalse(Ui.named(w, "main").isEnabled());
			((javax.swing.AbstractButton) Ui.named(w, "startPage")).doClick(0);
			return null;
		});
		assertNull(on(() -> w.getStep()));
		until(() -> !isAsking()); // its program is stopped: by itself it would wait for ten minutes
	}

	private static boolean isAsking() {
		for (Thread t : Thread.getAllStackTraces().keySet()) {
			if (t.getName().equals("mebn-learning describe")) {
				return true;
			}
		}
		return false;
	}

	/** Chooses a population whose answer waits until the file that is returned is deleted. */
	private File heldPopulation(String name) throws Exception {
		File held = file(name + ".held");
		answer(file(name));
		on(() -> {
			((javax.swing.AbstractButton) Ui.named(w, "changePopulation")).doClick(0);
			return null;
		});
		return held;
	}

	/** The answer about the population before says nothing about this one. */
	@Test
	public void theAnswerBeforeStartsNothing() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		population("p60.json");
		assertTrue(canClick("main"));
		File held = heldPopulation("no-links.json");
		assertFalse(canClick("main"));
		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null);
			return null;
		});
		assertEquals("check.setup", step());
		assertTrue(held.delete());
		read();
		assertTrue(canClick("main"));
		assertEquals("The learner can express 1 of the 8 arcs.", text("learnable"));
	}

	@Test
	public void aLateAnswerDoesntReplaceANewerOne() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		File held = heldPopulation("no-links.json");
		population("p60.json");
		assertEquals("Ready.", text("status"));
		assertTrue(held.delete());
		until(() -> !isAsking());
		on(() -> null); // what it would have shown is shown by now
		assertEquals("Ready.", text("status"));
		assertEquals("The learner can express 6 of the 8 arcs.", text("learnable"));
		assertNull(text("populationProblem"));
		assertTrue(canClick("main"));
	}

	/** A number's own format reads as far as it can: 1,234 started a run with the seed 1. */
	@Test
	public void aSeedIsTakenWholeOrNotAtAll() throws Exception {
		check("VehicleIdentification.ubf", "ok");
		population("p60.json");
		assertEquals("leaving the field keeps what was typed: the seed before must not come back unseen", JFormattedTextField.COMMIT,
				(int) on(() -> ((JFormattedTextField) Ui.named(w, "seed")).getFocusLostBehavior()));
		for (String typed : new String[] { "1,234", "12abc", "1.5", "2027-01", "-3", "", "99999999999999999999" }) {
			type(typed);
			click("main");
			assertEquals(typed, "The seed must be a whole number.", text("status"));
			assertEquals(typed, "check.setup", step());
			assertEquals("it stays as typed", typed, on(() -> ((JFormattedTextField) Ui.named(w, "seed")).getText()));
			assertEquals(typed, root("VehicleIdentification-learned-seed1").getPath(), folder());
		}
		type(" 1234 ");
		on(() -> {
			((JSpinner) Ui.named(w, "seedSpinner")).commitEdit();
			return null;
		});
		assertEquals(root("VehicleIdentification-learned-seed1234").getPath(), folder());
		type("12abc");
		click("newSeed");
		assertTrue("another seed takes its place", on(() -> ((JFormattedTextField) Ui.named(w, "seed")).getText()).matches("[0-9]+"));
	}

	@Test
	public void aFolderThatCantBeWrittenInIsRefused() throws Exception {
		File closed = tmp.newFolder("closed");
		assertTrue(closed.setWritable(false));
		org.junit.Assume.assumeFalse("root and Windows write there all the same", closed.canWrite());
		try {
			check("VehicleIdentification.ubf", "ok");
			population("p60.json");
			answer(closed);
			click("changeFolder");
			assertEquals("Nothing can be written in the run folder. Choose another one.", text("status"));
			assertFalse(canClick("main"));
			answer(new File(closed, "new/deeper"));
			click("changeFolder");
			assertEquals("nor can a new folder be made there", "Nothing can be written in the run folder. Choose another one.", text("status"));
			assertEquals(new File(System.getProperty("user.home")), E2eRequest.defaultOutDir(new File(closed, "Model.ubf"), "1").getParentFile());
		} finally {
			closed.setWritable(true);
		}
	}

	/** Two checks of one model that start right after each other: the first has written nothing yet. */
	@Test
	public void aRunThatIsGoingKeepsItsFolder() throws Exception {
		File dir = root("Model-learned-seed1");
		java.lang.reflect.Field f = LearnRun.class.getDeclaredField("GOING");
		f.setAccessible(true);
		@SuppressWarnings("unchecked")
		java.util.Map<File, LearnRun> going = (java.util.Map<File, LearnRun>) f.get(null);
		going.put(dir.getAbsoluteFile(), new LearnRun(null, null, null, null, null));
		try {
			assertEquals(root("Model-learned-seed1-2"), E2eRequest.defaultOutDir(root("Model.ubf"), "1"));
		} finally {
			going.remove(dir.getAbsoluteFile());
		}
	}

	// ---- what more data buys

	private static void write(File to, String text) throws Exception {
		java.nio.file.Files.write(to.toPath(), text.getBytes("UTF-8"));
	}

	/** Writes the two files of a model. */
	private void model(String name, String ubf, String owl) throws Exception {
		write(root(name + ".ubf"), "[File]\nPrOwl=\"" + name + ".owl\"\n" + ubf);
		write(root(name + ".owl"), owl);
	}

	/** A finished run on such a model, the newest of the list. Its report has the first arcs of the real one as recovered, and the others as missed. */
	private File earlier(String name, String ubf, String owl, long seed, int objects, int recovered) throws Exception {
		File dir = tmp.newFolder(name);
		write(new File(dir, "original.ubf"), "[File]\nPrOwl=\"original.owl\"\n" + ubf);
		write(new File(dir, "original.owl"), owl);
		write(new File(dir, "run.json"), new JSONObject().put("seed", seed).put("population", new JSONObject().put("sha256", "p" + objects)).put("learner", new JSONObject().put("max_parents", 2))
				.put("sizes", new JSONObject().put("Region", 60).put("Object", objects).put("Report", objects).put("TimeStep", 2).put("Object_TimeStep", 2 * objects)).toString());
		JSONObject report = new JSONObject(new org.json.JSONTokener(getClass().getResourceAsStream("/compare/vehicle-400.json")));
		org.json.JSONArray arcs = new org.json.JSONArray();
		for (int i = 0; i < 6; i++) {
			arcs.put(new JSONObject().put("parent", "P" + i).put("child", "C").put("path", "steps:1").put("status", i < recovered ? "in_both" : "missing"));
		}
		report.getJSONObject("structure").put("arcs", arcs);
		report.getJSONObject("summary").getJSONObject("parameters").put("tv_mean", 1.0 / objects);
		write(new File(dir, "report.json"), report.toString());
		things(dir, "Region", "Object", "Report", "TimeStep");
		new RunFolders(root("runs.jsonl")).add(LearningPaths.CHECK, dir, "V", null);
		return dir;
	}

	/** The mapping of a run names each thing of its population with its type. */
	private void things(File run, String... types) throws Exception {
		JSONObject entities = new JSONObject();
		for (String type : types) {
			entities.put(type.toLowerCase() + 1, new org.json.JSONArray().put(type).put(0)).put(type.toLowerCase() + 2, new org.json.JSONArray().put(type).put(1));
		}
		write(new File(run, "mapping.json"), new JSONObject().put("entities", entities).toString());
	}

	private void change(File json, String key, Object value) throws Exception {
		write(json, new JSONObject(new String(java.nio.file.Files.readAllBytes(json.toPath()), "UTF-8")).put(key, value).toString());
	}

	/** @return the cells of the card, or null without a card */
	private List<String> moreData() throws Exception {
		until(() -> {
			java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("setup");
			f.setAccessible(true);
			return ((CheckSetup) f.get(w)).getEarlier() != null;
		});
		return on(() -> {
			java.awt.Container table = (java.awt.Container) Ui.named(w, "moreData");
			if (table == null) {
				return null;
			}
			List<String> cells = new ArrayList<String>();
			for (java.awt.Component line : table.getComponents()) {
				StringBuilder row = new StringBuilder();
				for (java.awt.Component c : ((java.awt.Container) line).getComponents()) {
					row.append(c instanceof JLabel ? (row.length() == 0 ? "" : " | ") + ((JLabel) c).getText() : "");
				}
				cells.add(row.toString());
			}
			return cells;
		});
	}

	@Test
	public void earlierRunsShowWhatMoreDataBuys() throws Exception {
		model("V", "a", "owl");
		earlier("r400", "a", "owl", 7, 400, 4);
		check("V.ubf", "ok");
		assertNull("one run has nothing to be compared with", moreData());
		earlier("r60", "a", "owl", 7, 60, 2);
		click("startPage");
		check("V.ubf", "ok");
		assertEquals("[Object | Arcs recovered | Probabilities, 60 | 2 of 6 | 2% away, 400 | 4 of 6 | under 1% away]", moreData().toString());
		assertEquals("On this model, with seed 7:", text("moreDataLine"));
		assertHas("What more data buys", "From your earlier runs.");
		String tips = on(() -> {
			java.awt.Container least = (java.awt.Container) ((java.awt.Container) Ui.named(w, "moreData")).getComponent(1);
			return ((JLabel) least.getComponent(0)).getToolTipText() + " " + ((JLabel) least.getComponent(4)).getToolTipText();
		});
		assertTrue(tips, plain(tips).startsWith("Object 60, Region 60, Report 60, TimeStep 2 Average over "));
		assertTrue(tips, tips.contains("How much probability would have to move"));
	}

	@Test
	public void runsWithSeveralSeedsSayWhich() throws Exception {
		model("V", "a", "owl");
		earlier("one", "a", "owl", 7, 400, 4);
		earlier("again", "a", "owl", 7, 400, 4);
		check("V.ubf", "ok");
		assertNull("the same again has the same result", moreData());
		earlier("other", "a", "owl", 1234, 400, 5);
		click("startPage");
		check("V.ubf", "ok");
		assertEquals("Object | Seed | Arcs recovered | Probabilities", moreData().get(0));
		assertEquals("On this model:", text("moreDataLine"));
		assertTrue(moreData().get(1), moreData().get(1).startsWith("400 | 7 | 4 of 6 | "));
		assertTrue(moreData().get(2), moreData().get(2).startsWith("400 | 1234 | 5 of 6 | "));
		assertEquals(3, moreData().size());
	}

	@Test
	public void theThingThatTellsTheRunsApartIsNamed() throws Exception {
		model("V", "a", "owl");
		for (int regions : new int[] { 60, 10 }) {
			File dir = earlier("r" + regions, "a", "owl", 7, 400, 4);
			change(new File(dir, "run.json"), "population", new JSONObject().put("sha256", "p" + regions));
			change(new File(dir, "run.json"), "sizes", new JSONObject().put("Actor", regions / 10).put("Object", 400).put("Region", regions));
			things(dir, "Actor", "Object", "Region");
		}
		check("V.ubf", "ok");
		assertEquals("Region | Arcs recovered | Probabilities", moreData().get(0));
		assertTrue(moreData().get(1), moreData().get(1).startsWith("10 | "));
	}

	@Test
	public void onlyRunsThatCanBeComparedCount() throws Exception {
		model("V", "a", "owl");
		earlier("old", "a", "owl", 7, 90, 3);
		File other = earlier("deeper", "a", "owl", 7, 100, 3);
		change(new File(other, "run.json"), "learner", new JSONObject().put("max_parents", 3));
		earlier("ubfChanged", "b", "owl", 7, 110, 3);
		earlier("owlChanged", "a", "OWL", 7, 120, 3);
		File broken = earlier("broken", "a", "owl", 7, 130, 3);
		write(new File(broken, "report.json"), "{}");
		assertTrue(new File(earlier("stopped", "a", "owl", 7, 140, 3), "report.json").delete());
		assertTrue(new File(earlier("noOriginal", "a", "owl", 7, 150, 3), "original.owl").delete());
		File old = earlier("without", "a", "owl", 7, 160, 3); // the report of mebn-learning 0.2.0 has no averages
		JSONObject report = new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(old, "report.json").toPath()), "UTF-8"));
		report.remove("summary");
		write(new File(old, "report.json"), report.toString());
		check("V.ubf", "ok");
		assertEquals("[Object | Arcs recovered | Probabilities, 90 | 3 of 6 | 1% away, 160 | 3 of 6 | \u2013]", moreData().toString());
	}

	/** The sizes are those of a real run of the procurement model. */
	@Test
	public void relationsAreNoThings() throws Exception {
		model("V", "a", "owl");
		for (int more : new int[] { 0, 1 }) {
			File dir = earlier("r" + more, "a", "owl", 7, 400, 4);
			change(new File(dir, "run.json"), "population", new JSONObject().put("sha256", "p" + more));
			change(new File(dir, "run.json"), "sizes", new JSONObject().put("Enterprise", 3).put("Person", 4 + more).put("Public_Agency", 2).put("Public", 1).put("Person_Enterprise", 12 + 3 * more)
					.put("isMemberOfCommittee", 40 + more).put("livesAtSameAddress", 2));
			things(dir, "Enterprise", "Person", "Public_Agency", "Public");
		}
		check("V.ubf", "ok");
		assertEquals("[Person | Arcs recovered | Probabilities, 4 | 4 of 6 | under 1% away, 5 | 4 of 6 | under 1% away]", moreData().toString());
		String tip = on(() -> ((JLabel) ((java.awt.Container) ((java.awt.Container) Ui.named(w, "moreData")).getComponent(1)).getComponent(0)).getToolTipText());
		assertEquals("a thing may have a _ in its name", "Enterprise 3, Person 4, Public 1, Public_Agency 2", plain(tip).trim());
	}

	@Test
	public void aModelMayHaveAnAccentInItsName() throws Exception {
		String name = "Identifica\u00E7\u00E3o";
		model(name, "a", "owl");
		earlier("r400", "a", "owl", 7, 400, 4);
		earlier("r60", "a", "owl", 7, 60, 2);
		check(name + ".ubf", "ok");
		assertEquals(3, moreData().size());
	}

	@Test
	public void aRunThatEndedMeanwhileIsThere() throws Exception {
		model("V", "a", "owl");
		earlier("r400", "a", "owl", 7, 400, 4);
		check("V.ubf", "ok");
		assertNull(moreData());
		earlier("r60", "a", "owl", 7, 60, 2);
		click("step.check.setup");
		until(() -> Ui.named(w, "moreData") != null);
		assertEquals(3, moreData().size());
	}

	@Test
	public void aRunThatEndsWhileSetUpIsOpenIsThere() throws Exception {
		model("VehicleIdentification", "a", "owl");
		earlier("r400", "a", "owl", 7, 400, 4);
		check("VehicleIdentification.ubf", "events");
		population("p60.json");
		File held = file("VehicleIdentification-learned-seed1.held");
		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null); // click() would wait for the end of the run
			return null;
		});
		until(() -> w.getModel().getRun() == StepState.RUNNING);
		assertNotNull("what becomes of the run when the tab closes", on(() -> Ui.named(w, "closingTab")));
		assertNotNull("and when UnBBayes quits", on(() -> Ui.named(w, "closingQuit")));
		click("step.check.setup");
		assertNull("it is still going", moreData());
		assertTrue(held.delete());
		until(() -> w.getModel().getRun() == StepState.DONE);
		assertEquals("check.setup", step());
		until(() -> Ui.named(w, "moreData") != null);
		assertEquals(3, moreData().size());
		assertTrue(moreData().get(1), moreData().get(1).startsWith("60 | "));
	}

	@Test
	public void aRunThatEndsWhileAnotherOneIsSetUpIsThere() throws Exception {
		model("VehicleIdentification", "a", "owl");
		earlier("r400", "a", "owl", 7, 400, 4);
		check("VehicleIdentification.ubf", "events");
		population("p60.json");
		File held = file("VehicleIdentification-learned-seed1.held");
		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null); // click() would wait for the end of the run
			return null;
		});
		until(() -> w.getModel().getRun() == StepState.RUNNING);
		RunModel going = w.getModel();
		click("startPage");
		check("VehicleIdentification.ubf", "events");
		assertNull("it is still going", moreData());
		assertTrue(held.delete());
		until(() -> going.getRun() == StepState.DONE);
		until(() -> Ui.named(w, "moreData") != null);
		assertEquals(3, moreData().size());
	}
}
