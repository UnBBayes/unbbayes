package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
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
		assertEquals("This population doesn't give Location, ReportedObject and ReportedRegion. They are drawn like attributes, so they link nothing.", text("notGiven"));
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
			((javax.swing.AbstractButton) Ui.named(w, "startPage")).doClick(0); // its program is stopped
			return null;
		});
		assertNull(on(() -> w.getStep()));
	}
}
