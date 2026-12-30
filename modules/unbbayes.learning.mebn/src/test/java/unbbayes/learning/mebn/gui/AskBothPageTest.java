package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.learning.mebn.gui.AskProgram.Reply;

/**
 * <i>Ask</i> of a check of the learner (#3024), headless: the page and the window with the report of a real run of the vehicle model with 400 objects. A fake
 * answers in place of {@code mebn-learning ask-both}.
 */
public class AskBothPageTest extends OwnTablesCase {

	/** Remembers what it is asked, and answers when the test says so. */
	private static final class Fake implements AskBothProgram {
		final List<String> asked = new ArrayList<String>();
		private AskProgram.Asker asker;
		int cancelled;

		public Runnable askBoth(String node, String thing, AskProgram.Asker asker) {
			asked.add(node + " of " + thing);
			this.asker = asker;
			return () -> {
				cancelled++;
				this.asker = null;
			};
		}
	}

	private final Fake program = new Fake();

	private static JSONObject answers(double... original) {
		JSONArray one = new JSONArray(), other = new JSONArray();
		for (int i = 0; i < 3; i++) {
			one.put(original[i]);
			other.put(original[(i + 1) % 3]);
		}
		return new JSONObject().put("states", new JSONArray(Arrays.asList("NonVehicle", "Tracked", "Wheeled"))).put("original", one).put("learned", other).put("tv", .4);
	}

	private static JSONObject failed(String... side) {
		JSONObject errors = new JSONObject();
		for (int i = 0; i < side.length; i += 2) {
			errors.put(side[i], new JSONObject().put("code", side[i + 1]).put("message", "in the program's words"));
		}
		return new JSONObject().put("error", errors);
	}

	private static JSONObject written(JSONObject alone, JSONObject known, int values) {
		JSONArray all = new JSONArray();
		for (int i = 1; i <= values; i++) {
			all.put(new JSONObject().put("node", "GISReport").put("arguments", new JSONArray().put("p" + i)).put("state", "Road"));
		}
		return new JSONObject().put("links_known", alone).put("values", all).put("values_known", known == null ? JSONObject.NULL : known);
	}

	private void says(JSONObject written) throws Exception {
		reply(new Reply(written, null));
	}

	private void reply(Reply reply) throws Exception {
		on(() -> {
			AskProgram.Asker a = program.asker;
			program.asker = null;
			a.answered(reply);
			return null;
		});
	}

	/** A finished check, with things o1 to o12, those of the report (o195, p195), and the regions r1 and r2; the population gives the weather of r1. */
	private File check() throws Exception {
		File ubf = new File(tmp.getRoot(), "VehicleIdentification.ubf"), population = new File(tmp.getRoot(), "p60.json");
		assertTrue(ubf.createNewFile() && population.createNewFile());
		on(() -> {
			w.bothAsker = program;
			w.fake = LearnMTheoryTest.fake("events");
			((StartPage) startPage()).asker = (over, title, proposed, filter, extensions) -> ubf;
			return null;
		});
		click("chooseMTheory");
		on(() -> {
			((StartPage) startPage()).asker = (over, title, proposed, filter, extensions) -> population;
			return null;
		});
		click("changePopulation");
		click("main");
		until(() -> w.getModel().getRun() == StepState.DONE);
		File dir = new File(tmp.getRoot(), "VehicleIdentification-learned-seed1");
		JSONObject mapping = json(new File(dir, "mapping.json")), entities = new JSONObject();
		for (int i = 1; i <= 12; i++) {
			entities.put("o" + i, new JSONArray().put("Object").put(i - 1));
		}
		for (String r : new String[] { "r2", "r1" }) {
			entities.put(r, new JSONArray().put("Region").put(r.charAt(1) - '1'));
		}
		entities.put("o195", new JSONArray().put("Object").put(194)).put("p1", new JSONArray().put("Report").put(0)).put("p195", new JSONArray().put("Report").put(194));
		write(new File(dir, "mapping.json"), mapping.put("entities", entities));
		write(new File(dir, "queries.json"), new JSONObject().put("queries", new JSONArray()).put("links",
				new JSONArray("[{\"node\": \"Weather\", \"arguments\": [\"r2\"], \"state\": \"Clear\"}, {\"node\": \"GISReport\", \"arguments\": [\"p1\"], \"state\": \"Road\"}, {\"node\": \"GISReport\", \"arguments\": [\"p195\"], \"state\": \"Road\"}, {\"node\": \"Location\", \"arguments\": [\"o1\"], \"state\": \"r1\"}]")));
		return dir;
	}

	private static JSONObject json(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	private static void write(File f, JSONObject o) throws Exception {
		Files.write(f.toPath(), o.toString().getBytes(StandardCharsets.UTF_8));
	}

	private JTable questions() {
		return (JTable) Ui.named(w, "askBothQuestions");
	}

	/** @return the rows of the list, the chosen one in brackets */
	private String list() throws Exception {
		return on(() -> {
			List<String> rows = new ArrayList<String>();
			for (int i = 0; i < questions().getRowCount(); i++) {
				String row = questions().getValueAt(i, 0) + " " + questions().getValueAt(i, 1);
				rows.add(questions().getSelectedRow() == i ? "[" + row + "]" : row);
			}
			return String.join(", ", rows);
		});
	}

	private void choose(int row) throws Exception {
		on(() -> {
			questions().setRowSelectionInterval(row, row);
			return null;
		});
	}

	/** @return the texts of a card, one after another */
	private String card(String name) throws Exception {
		return on(() -> Ui.named(w, name) == null ? null : texts((java.awt.Container) Ui.named(w, name), new StringBuilder()).toString().trim().replace("\n", " | "));
	}

	private void type(String text) throws Exception {
		on(() -> {
			((JTextField) Ui.named(w, "askBothThing")).setText(text);
			return null;
		});
	}

	private List<String> matches() throws Exception {
		return on(() -> {
			JList<?> list = (JList<?>) Ui.named(w, "askBothMatches");
			List<String> names = new ArrayList<String>();
			for (int i = 0; i < list.getModel().getSize(); i++) {
				names.add((String) list.getModel().getElementAt(i));
			}
			return names;
		});
	}

	private void press(String name, int key) throws Exception {
		on(() -> {
			JComponent c = (JComponent) Ui.named(w, name);
			if (c instanceof JTextField && key == KeyEvent.VK_ENTER) {
				((JTextField) c).postActionEvent();
			} else {
				c.getActionMap().get(c.getInputMap().get(KeyStroke.getKeyStroke(key, 0))).actionPerformed(null);
			}
			return null;
		});
	}

	@Test
	public void everyPageOfACheckFitsASmallWindow() throws Exception {
		check();
		on(() -> {
			for (Step step : w.getModel().getPath().steps()) {
				w.show(step);
				SmallWindow.check(w, "check, " + step.getId());
			}
			javax.swing.JComponent ask = (javax.swing.JComponent) Ui.named(w, "step.check.ask");
			java.awt.event.MouseEvent over = new java.awt.event.MouseEvent(ask, java.awt.event.MouseEvent.MOUSE_MOVED, 0, 0, 1, 1, 0, false);
			for (int width : new int[] { 1099, 1100 }) {
				w.setSize(width, 660);
				w.doLayout();
				String tip = ask.getToolTipText(over);
				assertEquals("below 1,100 the pointer names a step that shows its number alone", width < 1100, tip != null);
				if (tip != null) { // what is displayed: a tag too many leaves it empty
					javax.swing.text.Document shown = ((javax.swing.text.View) new javax.swing.JLabel(tip).getClientProperty("html")).getDocument();
					String displayed = shown.getText(0, shown.getLength());
					assertTrue(displayed, displayed.contains("Ask"));
				}
			}
			return null;
		});
	}

	@Test
	public void itShowsTheAnswersOfTheReportAndAsksWithEvidence() throws Exception {
		check();
		click("step.check.ask");
		assertEquals("the farthest apart first", "[Weather (r1) 5%], TerrainType (r1) 4%, ObjectType (o195) 3%, ImageTypeReport (p195) 2%, GISReport (p195) 1%", list());
		assertHas("Ask both models the same question", "Close answers matter more than identical arcs.");
		choose(2);
		assertEquals("ObjectType (o195) | Nothing observed: only what is linked to it is known. | NonVehicle | Original | 10.0% | Learned | 9.8% | Tracked | Original | 45.0% | Learned | 47.9% | Wheeled | Original | 45.0% | Learned | 42.3% | The answers are 3% apart.",
				card("askBothAlone"));
		assertTrue(card("askBothKnown"), card("askBothKnown").startsWith("The same question, with evidence | Choose Ask both models."));
		assertEquals("Both calculated exactly, each from its own model.", text("status"));
		assertEquals("a screen reader hears each number with what it is about", 1, on(() -> spoken(w, "Tracked, Learned, 47.9%")).intValue());

		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null);
			return null;
		});
		assertEquals(Arrays.asList("ObjectType of o195"), program.asked);
		assertFalse(canClick("main"));
		assertTrue(on(() -> Ui.named(w, "cancel").isVisible()));
		assertEquals("Working it out\u2026 0 s", text("status"));
		assertTrue(card("askBothKnown").endsWith("The answers will be here."));
		says(written(answers(.2, .3, .5), answers(.1, .2, .7), 8));
		assertEquals("The same question, with evidence | GISReport (p1) = Road \u00B7 GISReport (p2) = Road \u00B7 GISReport (p3) = Road \u00B7 GISReport (p4) = Road \u00B7 GISReport (p5) = Road \u00B7 GISReport (p6) = Road and 2 more"
				+ " | NonVehicle | Original | 10.0% | Learned | 20.0% | Tracked | Original | 20.0% | Learned | 70.0% | Wheeled | Original | 70.0% | Learned | 10.0% | The answers are 40% apart.", card("askBothKnown"));
		assertTrue(on(() -> ((JLabel) Ui.named(w, "askBothValues")).getToolTipText()).contains("GISReport (p8) = Road"));
		assertFalse("asking again gives the same", canClick("main"));
		assertFalse(on(() -> Ui.named(w, "cancel").isVisible()));
		assertEquals("the program's answer now", "Weather (r1) 5%, TerrainType (r1) 4%, [ObjectType (o195) 40%], ImageTypeReport (p195) 2%, GISReport (p195) 1%", list());

		choose(0);
		assertTrue(canClick("main"));
		click("step.check.compare");
		click("step.check.ask");
		assertEquals("the page is built again and shows the same", "[Weather (r1) 5%], TerrainType (r1) 4%, ObjectType (o195) 40%, ImageTypeReport (p195) 2%, GISReport (p195) 1%", list());
	}

	private static int spoken(java.awt.Component c, String name) {
		int n = c instanceof JLabel && name.equals(c.getAccessibleContext().getAccessibleName()) ? 1 : 0;
		if (c instanceof java.awt.Container) {
			for (java.awt.Component part : ((java.awt.Container) c).getComponents()) {
				n += spoken(part, name);
			}
		}
		return n;
	}

	@Test
	public void aNewQuestion() throws Exception {
		check();
		click("step.check.ask");
		assertFalse(on(() -> Ui.named(w, "askBothForm").isVisible()));
		click("newQuestion");
		assertFalse("the fields are in its place", on(() -> Ui.named(w, "newQuestion").isVisible()));
		assertEquals("neither about several things nor about what the population gives", "[ImageTypeReport, ObjectType, TerrainType, Weather]", on(() -> {
			List<Object> all = new ArrayList<Object>();
			JComboBox<?> c = (JComboBox<?>) Ui.named(w, "askBothAttribute");
			for (int i = 0; i < c.getItemCount(); i++) {
				all.add(c.getItemAt(i));
			}
			return all.toString();
		}));
		press("askBothThing", KeyEvent.VK_ESCAPE);
		assertFalse(on(() -> Ui.named(w, "askBothForm").isVisible()));
		click("newQuestion");
		click("closeQuestion");
		assertFalse(on(() -> Ui.named(w, "askBothForm").isVisible()));
		click("newQuestion");
		pick("askBothAttribute", "Weather");
		assertEquals("r2's is given", Arrays.asList("r1"), matches());
		assertEquals("1 matches. Choose it, or press Enter.", text("askBothFound"));
		pick("askBothAttribute", "ObjectType");
		assertEquals("in the population's order", Arrays.asList("o1", "o2", "o3", "o4", "o5", "o6"), matches());
		assertEquals("13 match. Type a part of the name to find yours.", text("askBothFound"));
		type("2");
		assertEquals(Arrays.asList("o2", "o12"), matches());
		press("askBothThing", KeyEvent.VK_ENTER);
		assertTrue("which of the two?", on(() -> Ui.named(w, "askBothForm").isVisible()));
		type("x");
		assertEquals("None has \u201Cx\u201D in its name.", text("askBothFound"));
		type("o1");
		assertEquals(Arrays.asList("o1", "o10", "o11", "o12", "o195"), matches());
		type("o195");
		press("askBothThing", KeyEvent.VK_ENTER);
		assertTrue("it was there", list().contains("[ObjectType (o195) 3%]"));
		assertFalse(on(() -> Ui.named(w, "askBothForm").isVisible()));

		click("newQuestion");
		type("o1");
		press("askBothThing", KeyEvent.VK_ENTER);
		assertTrue("the whole name decides", list().endsWith(", [ObjectType (o1) \u2013]"));

		click("newQuestion");
		type("o1");
		press("askBothThing", KeyEvent.VK_DOWN);
		on(() -> {
			((JList<?>) Ui.named(w, "askBothMatches")).setSelectedIndex(3);
			return null;
		});
		press("askBothMatches", KeyEvent.VK_ENTER);
		assertTrue(list(), list().endsWith(", [ObjectType (o12) \u2013]"));
		assertEquals("ObjectType (o12) | Nothing observed: only what is linked to it is known.", card("askBothAlone"));
		assertFalse("nothing to copy", canClick("copyAnswers"));
		assertEquals("", text("status").trim());
		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null);
			return null;
		});
		says(written(answers(.2, .3, .5), null, 0));
		assertEquals(Arrays.asList("ObjectType of o12"), program.asked);
		assertTrue(list(), list().endsWith(", [ObjectType (o12) 40%]"));
		assertEquals("The same question, with evidence | This run drew no other value near it.", card("askBothKnown"));
	}

	@Test
	public void aModelWithoutAnAnswerSaysWhy() throws Exception {
		check();
		click("step.check.ask");
		choose(2);
		on(() -> {
			w.getActionMap().get("mainButton").actionPerformed(null);
			return null;
		});
		says(written(answers(.2, .3, .5), failed("learned", "TIMEOUT"), 1));
		assertTrue(card("askBothKnown"), card("askBothKnown").endsWith("The learned model gave no answer. The question is too large to answer exactly. mebn-learning says: in the program's words"));
		assertEquals("only one of the two was calculated", "", text("status").trim());
		assertTrue(canClick("copyAnswers"));
	}

	@Test
	public void eachWayToFailHasItsWords() throws Exception {
		check();
		JSONObject report = json(new File(tmp.getRoot(), "VehicleIdentification-learned-seed1/report.json")), mapping = json(new File(tmp.getRoot(), "VehicleIdentification-learned-seed1/mapping.json"));
		on(() -> {
			AskBothModel m = new AskBothModel(report, mapping, new JSONArray(), program);
			m.setListener(new AskModel.Listener() {
				public void changed() {
				}

				public void tick() {
				}
			});
			AskBothWords say = new AskBothWords(ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources"), Locale.US, m, "V");
			m.ask();
			reading(failed("original", "NOT_CHECKED"));
			assertEquals("The original gave no answer. The answer couldn't be checked, so it isn't shown. mebn-learning says: in the program's words", PageWords.plain(say.none(m.getChosen().getAlone())));
			assertFalse(say.canCopy());
			m.choose(m.getQuestions().get(1));
			m.ask();
			reading(failed("original", "OTHER", "learned", "TIMEOUT"));
			assertEquals("Neither model gave an answer.\nOriginal: mebn-learning says: in the program's words\nLearned: The question is too large to answer exactly. mebn-learning says: in the program's words",
					PageWords.plain(say.none(m.getChosen().getAlone())));
			assertEquals("\u2013", say.cells(m.getChosen()).get(1));
			m.choose(m.getQuestions().get(2));
			m.ask();
			reading(failed("original", "NOT_CHECKED", "learned", "NOT_CHECKED"));
			assertEquals("the reason of both, once", "Neither model gave an answer. The answer couldn't be checked, so it isn't shown. mebn-learning says: in the program's words", PageWords.plain(say.none(m.getChosen().getAlone())));
			m.choose(m.getQuestions().get(3));
			m.ask();
			program.asker.answered(Reply.NO_PROGRAM);
			assertEquals("mebn-learning wasn't found, so there is no answer. The start page says how to install it.", PageWords.plain(say.failed(m.getChosen())));
			return null;
		});
	}

	/** On a computer that is less busy, another try can work (the review of #3965). */
	@Test
	public void aModelThatRanOutOfTimeCanBeAskedAgain() throws Exception {
		check();
		click("step.check.ask");
		choose(2);
		click("main");
		says(written(answers(.2, .3, .5), failed("learned", "TIMEOUT"), 1));
		assertTrue(canClick("main"));
		click("main");
		assertTrue(card("askBothKnown").endsWith("The answers will be here."));
		says(written(failed("original", "TIMEOUT"), answers(.1, .2, .7), 1));
		assertTrue(canClick("main"));
		click("main");
		says(written(answers(.2, .3, .5), failed("learned", "CELL_CAP_EXCEEDED"), 1));
		assertFalse("a question that is too large stays so", canClick("main"));
		assertEquals(3, program.asked.size());
	}

	@Test
	public void anotherCheckHasItsOwnQuestions() throws Exception {
		File first = check(), second = new File(tmp.getRoot(), "another");
		click("step.check.ask");
		choose(2);
		click("main");
		says(written(answers(.2, .3, .5), answers(.1, .2, .7), 1));
		assertTrue(second.mkdir());
		for (File f : first.listFiles()) {
			if (f.isFile()) {
				Files.copy(f.toPath(), new File(second, f.getName()).toPath());
			}
		}
		JSONObject report = json(new File(second, "report.json")), asked = report.getJSONObject("queries");
		for (String id : new ArrayList<String>(asked.keySet())) {
			if (!asked.getJSONObject(id).getJSONObject("question").getString("node").equals("ObjectType")) {
				asked.remove(id);
			}
		}
		write(new File(second, "report.json"), report);
		on(() -> {
			w.open(w.getModel(), new RunFolder(second));
			return null;
		});
		click("step.check.ask");
		assertEquals("[ObjectType (o195) 3%]", list());
		assertTrue(card("askBothKnown"), card("askBothKnown").contains("Choose Ask both models."));
	}

	@Test
	public void theReportsAnswersAreReadWithTheirGaps() throws Exception {
		File dir = check();
		JSONObject report = json(new File(dir, "report.json")), asked = report.getJSONObject("queries");
		for (String id : asked.keySet()) {
			JSONObject row = asked.getJSONObject(id), learned = row.getJSONObject("learned");
			String node = row.getJSONObject("question").getString("node");
			if (node.equals("ObjectType")) { // Wheeled was never drawn, so the learned model doesn't have it
				assertEquals(3, learned.getJSONArray("states").length());
				learned.getJSONArray("states").remove(2);
				learned.getJSONArray("marginals").remove(2);
			} else if (node.equals("TerrainType")) {
				row.put("tv", JSONObject.NULL);
			} else if (node.equals("ImageTypeReport")) {
				row.put("original", failed("x", "NOT_CHECKED").getJSONObject("error").getJSONObject("x").put("message", "one")).put("learned", new JSONObject().put("error", new JSONObject().put("code", "OTHER").put("message", "two")));
				row.put("original", new JSONObject().put("error", row.getJSONObject("original")));
			}
		}
		write(new File(dir, "report.json"), report);
		click("step.check.ask");
		assertEquals("those without two answers come last", "[Weather (r1) 5%], ObjectType (o195) 3%, GISReport (p195) 1%, ImageTypeReport (p195) \u2013, TerrainType (r1) \u2013", list());
		choose(1);
		assertTrue(card("askBothAlone"), card("askBothAlone").contains("Wheeled | Original | 45.0% | Learned | 0.0%"));
		choose(3);
		assertTrue(card("askBothAlone"), card("askBothAlone").endsWith("Original: The answer couldn't be checked, so it isn't shown. mebn-learning says: one Learned: mebn-learning says: two"));
		assertEquals("a screen reader hears spaces between them", 1,
				on(() -> spoken(w, "Neither model gave an answer. Original: The answer couldn't be checked, so it isn't shown. mebn-learning says: one Learned: mebn-learning says: two")).intValue());
		choose(4);
		assertEquals("TerrainType (r1) | Nothing observed: only what is linked to it is known.", card("askBothAlone"));
	}

	@Test
	public void aFailureStaysWithItsQuestion() throws Exception {
		check();
		click("step.check.ask");
		choose(2);
		click("main");
		choose(0);
		reply(new Reply(null, "no memory left"));
		assertNull(card("askBothFailed"));
		choose(2);
		assertTrue(card("askBothFailed"), card("askBothFailed").contains("no memory left"));
	}

	/** #4178: two answers can be there and one of them wrong, because MEBN left links out. The page says it under them, and so does the copied text. */
	@Test
	public void anAnswerThatCanBeWrongSaysSo() throws Exception {
		check();
		click("step.check.ask");
		choose(2);
		click("main");
		says(written(answers(.1, .2, .7).put("left_out", new JSONObject().put("original", "MEBN left 30 entities out.")), answers(.1, .2, .7), 1));
		assertTrue(card("askBothAlone"), card("askBothAlone").contains("Original: MEBN left 30 entities out."));
		assertFalse(card("askBothKnown"), card("askBothKnown").contains("MEBN left"));
		on(() -> {
			AskBothModel m = new AskBothModel(json(new File(tmp.getRoot(), "VehicleIdentification-learned-seed1/report.json")),
					json(new File(tmp.getRoot(), "VehicleIdentification-learned-seed1/mapping.json")), new JSONArray(), program);
			m.setListener(new AskModel.Listener() {
				public void changed() {
				}

				public void tick() {
				}
			});
			m.ask();
			reading(answers(.1, .2, .7).put("left_out", new JSONObject().put("learned", "MEBN left 2 entities out.")));
			String text = new AskBothWords(ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources"), Locale.US, m, "V").copy();
			assertTrue(text, text.contains("Learned: MEBN left 2 entities out."));
			return null;
		});
	}

	private void reading(JSONObject alone) {
		assertTrue(SwingUtilities.isEventDispatchThread());
		program.asker.answered(new Reply(written(alone, null, 0), null));
	}

	@Test
	public void whenTheProgramFailsItCanBeAskedAgain() throws Exception {
		check();
		click("step.check.ask");
		choose(2);
		click("main");
		reply(new Reply(null, "no memory left"));
		assertTrue(card("askBothFailed"), card("askBothFailed").contains("no memory left"));
		assertTrue("the report's answers stay", card("askBothAlone").contains("The answers are 3% apart."));
		click("main");
		assertNull("another try", card("askBothFailed"));
		says(new JSONObject().put("another", "format"));
		assertNotNull(card("askBothFailed"));
		assertTrue(canClick("main"));
	}

	@Test
	public void cancelAndLeavingStopTheProgram() throws Exception {
		check();
		click("step.check.ask");
		click("main");
		click("cancel");
		assertEquals(1, program.cancelled);
		assertTrue(canClick("main"));
		assertEquals("Both calculated exactly, each from its own model.", text("status"));
		click("main");
		choose(1);
		assertFalse("one at a time", canClick("main"));
		click("step.check.review");
		assertEquals("another page of the same run doesn't stop it", 1, program.cancelled);
		says(written(answers(.2, .3, .5), null, 0));
		click("step.check.ask");
		assertTrue(list(), list().startsWith("Weather (r1) 40%"));
		click("main");
		on(() -> {
			((javax.swing.AbstractButton) Ui.named(w, "startPage")).doClick(0);
			return null;
		});
		assertEquals(2, program.cancelled);
	}

	@Test
	public void theAnswersAreCopiedAsText() throws Exception {
		check();
		List<String> copied = new ArrayList<String>();
		on(() -> {
			w.clip = copied::add;
			return null;
		});
		click("step.check.ask");
		choose(2);
		click("main");
		says(written(answers(.2, .3, .5), answers(.1, .2, .7), 1));
		click("copyAnswers");
		assertEquals("Copied.", text("status"));
		assertEquals("ObjectType (o195)\nNothing observed: only what is linked to it is known.\n- NonVehicle: original 20.0%, learned 30.0%\n- Tracked: original 30.0%, learned 50.0%\n- Wheeled: original 50.0%, learned 20.0%\nThe answers are 40% apart.\n\n"
				+ "The same question, with evidence\nGISReport (p1) = Road\n- NonVehicle: original 10.0%, learned 20.0%\n- Tracked: original 20.0%, learned 70.0%\n- Wheeled: original 70.0%, learned 10.0%\nThe answers are 40% apart.\n\n"
				+ "Both calculated exactly, each from its own model. MEBN Learning, VehicleIdentification.", copied.get(0));
		on(() -> {
			w.clip = text -> {
				throw new IllegalStateException("another program has it");
			};
			return null;
		});
		click("copyAnswers");
		assertEquals("The answers couldn't be copied.", text("status"));
	}

	@Test
	public void reviewLeadsToAQuestionAboutWhatIsChosenThere() throws Exception {
		check();
		click("step.check.review");
		assertEquals("ObjectType", text("attributeTitle"));
		assertEquals("Ask both models", on(() -> ((javax.swing.AbstractButton) Ui.named(w, "main")).getText()));
		click("askAboutIt");
		assertEquals("check.ask", step());
		assertTrue(list(), list().contains("[ObjectType (o195) 3%]"));
		click("step.check.review");
		click("main");
		assertEquals("check.ask", step());
		assertEquals("Compare", on(() -> ((javax.swing.AbstractButton) Ui.named(w, "toCompare")).getText()));
		click("toCompare");
		assertEquals("check.compare", step());
	}

	@Test
	public void withoutAQuestionAboutItTheFieldsOpen() throws Exception {
		File report = new File(check(), "report.json");
		JSONObject all = json(report), asked = all.getJSONObject("queries");
		for (String id : new ArrayList<String>(asked.keySet())) {
			asked.remove(id);
		}
		write(report, all);
		click("step.check.ask");
		assertEquals("Choose New question\u2026 to ask one.", card("askBothNothing"));
		assertFalse(canClick("main"));
		click("step.check.review");
		click("askAboutIt");
		assertTrue(on(() -> Ui.named(w, "askBothForm").isVisible()));
		assertEquals("ObjectType", on(() -> ((JComboBox<?>) Ui.named(w, "askBothAttribute")).getSelectedItem()));
	}

	@Test
	public void anOldCheckSaysWhyItCantBeAsked() throws Exception {
		File dir = check();
		write(new File(dir, "queries.json"), new JSONObject().put("queries", new JSONArray()));
		click("step.check.review");
		assertNull(on(() -> Ui.named(w, "askAboutIt")));
		click("step.check.ask");
		assertTrue(card("askBothUnreadable"), card("askBothUnreadable").startsWith("These two models can't be asked. The check was made with mebn-learning 0.2.0"));
		assertTrue("on to Compare", canClick("main"));
		write(new File(dir, "queries.json"), new JSONObject().put("links", new JSONArray()));
		write(new File(dir, "report.json"), new JSONObject());
		click("step.check.compare");
		click("step.check.ask");
		assertTrue(card("askBothUnreadable"), card("askBothUnreadable").startsWith("The report of this run can't be read."));
	}

	@Test
	public void theCommandHasTheQuestion() throws Exception {
		File dir = tmp.newFolder("run");
		LearnRun run = new LearnRun(null, null, null, null, null);
		run.fake = LearnMTheoryTest.fake("asks");
		AskCommand command = new AskCommand(new RunFolder(dir), null, run, new File(tmp.getRoot(), "questions"));
		Reply[] said = new Reply[1];
		on(() -> command.askBoth("ObjectType", "o1", reply -> said[0] = reply));
		until(() -> said[0] != null);
		assertNull(said[0].error, said[0].error);
		List<String> args = AskTables.strings(said[0].written.getJSONArray("arguments"));
		assertEquals(Arrays.asList("ask-both", dir.getPath(), "--node", "ObjectType", "--entity", "o1"), args.subList(0, 6));
		assertEquals(Arrays.asList("--out", new File(said[0].written.getString("folder"), "out.json").getPath()), args.subList(args.size() - 2, args.size()));
		assertFalse(new File(said[0].written.getString("folder")).exists());
	}
}
