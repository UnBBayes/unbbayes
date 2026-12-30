package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.AskProgram.Asker;
import unbbayes.learning.mebn.gui.AskProgram.Reply;
import unbbayes.learning.mebn.gui.resources.Resources;

/** <i>Also save the data</i> in the dialog of <i>Save as…</i> (#4121). */
public class SaveDataTest {

	private static final Locale PT = new Locale("pt", "BR");

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	/** Keeps the questions, for the test to answer. */
	private static final class Program implements DataProgram {
		final List<String> asked = new ArrayList<String>();
		Asker asker;

		public Runnable facts(Asker asker) {
			return ask("facts", asker);
		}

		public Runnable write(String name, String model, Asker asker) {
			return ask("write " + name + " for " + model, asker);
		}

		private Runnable ask(final String what, Asker asker) {
			asked.add(what);
			this.asker = asker;
			return new Runnable() {
				public void run() {
					asked.add("cancel " + what);
				}
			};
		}
	}

	private static JSONObject facts(Object... tables) {
		JSONArray all = new JSONArray();
		int rows = 0;
		for (int i = 0; i < tables.length; i += 2) {
			all.put(new JSONObject().put("table", tables[i]).put("rows", tables[i + 1]));
			rows += (Integer) tables[i + 1];
		}
		return new JSONObject().put("rows", rows).put("slow_rows", 3000).put("max_rows", 10000).put("tables", all).put("columns", 5).put("table_first", new JSONArray())
				.put("numbered", JSONObject.NULL).put("signs", 0).put("needs_newer", false);
	}

	@Before
	public void theClassicEditor() {
		editor(false);
	}

	private static void editor(final boolean isNew) {
		SaveDataWords.newEditor = new Callable<Boolean>() {
			public Boolean call() {
				return isNew;
			}
		};
	}

	@Test
	public void namesTheCommandOfTheEditorThatOpensTheModel() {
		JSONObject facts = facts("Town", 2);
		editor(true);
		assertEquals("In the MEBN editor, open the model. Then choose Knowledge base \u203a Load evidence\u2026", words(Locale.US).open(facts));
		assertEquals("No editor MEBN, abra o modelo. Depois escolha Base de conhecimento \u203a Carregar evid\u00eancias\u2026", words(PT).open(facts));
		SaveDataWords.newEditorChosen(); // the real question has an answer without the plug-ins too
	}

	private static SaveDataWords words(Locale locale) {
		return new SaveDataWords(ResourceBundle.getBundle(Resources.class.getName(), locale), locale);
	}

	private static <T> T onSwing(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	/** What the panel shows below the tick, a line each. */
	private static List<String> lines(Container panel) {
		List<String> all = new ArrayList<String>();
		for (Component c : panel.getComponents()) {
			if (c instanceof JLabel) {
				all.add(((JLabel) c).getText().replaceAll("<[^>]*>", ""));
			} else if (c instanceof Container) {
				all.addAll(lines((Container) c));
			}
		}
		return all;
	}

	private static AbstractButton tick(SaveDataPanel panel) {
		return (AbstractButton) Ui.named(panel, "alsoSaveData");
	}

	@Test
	public void theTickIsOffAndThenSaysWhatTheFileGets() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				Program program = new Program();
				SaveDataPanel panel = new SaveDataPanel(words(Locale.US), program, false);
				final int[] changes = new int[1];
				panel.onChange(new Runnable() {
					public void run() {
						changes[0]++;
					}
				});
				panel.named("factory-tables.ubf");
				assertFalse("the rows can be about people", tick(panel).isSelected());
				assertEquals(Arrays.asList(), lines(panel));
				assertFalse("the model can be saved at once", panel.isWaiting());
				tick(panel).doClick(0);
				assertEquals(Arrays.asList("Counting the rows…"), lines(panel));
				assertTrue(panel.isWaiting());
				program.asker.answered(new Reply(facts("Machine", 400, "Reading", 2210, "Alarm", 383), null));
				assertFalse(panel.isWaiting());
				assertTrue(panel.isWanted());
				assertEquals(2, changes[0]);
				List<String> said = Arrays.asList("factory-tables.plm gets 2,993 rows: 400 of Machine, 2,210 of Reading and 383 of Alarm, with their keys and the 5 columns you learned.",
						"These are your rows. Look through the file before you share it.", "In the MEBN editor, open the model, then the data with Load Knowledge Base.");
				assertEquals(said, lines(panel));
				assertEquals(String.join(" ", said), tick(panel).getAccessibleContext().getAccessibleDescription());
				panel.named("B/x"); // while it is typed
				assertTrue(lines(panel).get(0).startsWith("x.plm gets"));
				tick(panel).doClick(0);
				assertEquals(Arrays.asList(), lines(panel));
				panel.close();
				assertEquals("nothing is left to cancel", Arrays.asList("facts"), program.asked);
				return null;
			}
		});
	}

	@Test
	public void itSaysWhatThereIsToKnowAboutTheRows() {
		JSONObject f = facts("Region", 4, "Town", 200, "House", 5000, "Room", 3000, "Lamp", 1);
		f.put("columns", 1).put("needs_newer", true).put("numbered", new JSONObject().put("rows", 5).put("example", "Town A7 (2)")).put("signs", 1);
		f.getJSONArray("table_first").put(new JSONObject().put("why", "same").put("tables", new JSONArray(Arrays.asList("Town", "House"))).put("example", "Town 7"))
				.put(new JSONObject().put("why", "unusable").put("tables", new JSONArray(Arrays.asList("Lamp"))).put("example", "Lamp type"));
		assertEquals("m.plm gets 8,205 rows: 5,000 of House, 3,000 of Room, 200 of Town and 5 of 2 other tables, with their keys and the column you learned.",
				words(Locale.US).gets(f, "m.plm", false));
		assertEquals("m.plm recebe 8.205 linhas: 4 de Region, 200 de Town, 5.000 de House, 3.000 de Room e 1 de Lamp, com as chaves e a coluna que você aprendeu.",
				words(PT).gets(f, "m.plm", true));
		assertEquals(Arrays.asList("With this many rows, a question in the MEBN editor can take a minute, or several with many columns.",
				"So that no two names are the same, all rows of Town and House get the table in front, such as Town 7. "
						+ "So that the MEBN editor can use them, all rows of Lamp get the table in front, such as Lamp type. Also, 5 get a number, such as Town A7 (2). In 1 name, # or ? becomes _.",
				"In Ask, some linked rows were left out. The MEBN editor uses them all, so its answer can differ."), words(Locale.US).more(f, true));
		assertEquals("Para que não haja nomes iguais, todas as linhas de Town e House recebem a tabela na frente, como Town 7. Para que o editor MEBN possa usá-las, todas as linhas de Lamp "
				+ "recebem a tabela na frente, como Lamp type. Além disso, 5 recebem um número, como Town A7 (2). Em 1 nome, # ou ? vira _.", words(PT).more(f, true).get(1));
		assertEquals("In the MEBN editor, open the model, then the data with Load Knowledge Base. It needs the MEBN plug-in 1.26.0 or later.", words(Locale.US).open(f));
		JSONObject capitals = facts("Town", 2).put("numbered", new JSONObject().put("rows", 1).put("example", "A7 (2)"));
		assertEquals(Arrays.asList("So that no two names are the same, 1 row gets a number: A7 (2)."), words(Locale.US).more(capitals, false));
		assertEquals(Arrays.asList(), words(Locale.US).more(facts("Town", 2999), false));
	}

	@Test
	public void itSaysWhyTheDataCannotBeSaved() throws Exception {
		final Object[][] cases = { { new Reply(facts("Flight", 13000, "Plane", 862), null),
				"These tables have 13,862 rows. With more than 10,000, the MEBN editor can take minutes for each question, or not answer at all. "
						+ "Ask on the next page here: it works with larger tables too. Or learn from fewer rows." },
				{ Reply.NO_PROGRAM, "mebn-learning wasn't found, so the data can't be saved. The start page says how to install it." },
				{ new Reply(null, "argument command: invalid choice: 'save-data' (choose from 'ask')"), "This mebn-learning is too old to save the data. The start page says how to update it." },
				{ new Reply(null, "it has subclasses"), "The data can't be saved. mebn-learning says: it has subclasses" } };
		onSwing(new Callable<Void>() {
			public Void call() {
				for (Object[] c : cases) {
					Program program = new Program();
					SaveDataPanel panel = new SaveDataPanel(words(Locale.US), program, false);
					tick(panel).doClick(0);
					program.asker.answered((Reply) c[0]);
					assertEquals(Arrays.asList(c[1]), lines(panel));
					assertEquals("a screen reader reads why", c[1], tick(panel).getAccessibleContext().getAccessibleDescription());
					assertFalse(tick(panel).isEnabled());
					assertFalse("the model alone can be saved", panel.isWanted() || panel.isWaiting());
				}
				SaveDataPanel gone = new SaveDataPanel(words(PT), null, false);
				assertEquals(Arrays.asList("As tabelas desta execução não existem mais, então não é possível salvar os dados."), lines(gone));
				assertFalse(tick(gone).isEnabled());
				Program limit = new Program(), closed = new Program();
				SaveDataPanel fits = new SaveDataPanel(words(Locale.US), limit, false);
				limit.asker.answered(new Reply(facts("Flight", 10000), null));
				assertTrue("the limit itself is fine", tick(fits).isEnabled());
				new SaveDataPanel(words(Locale.US), closed, false).close();
				assertEquals(Arrays.asList("facts", "cancel facts"), closed.asked);
				return null;
			}
		});
	}

	/** The file dialog tells only which file was picked, not what is typed. */
	@Test
	public void theNameOfTheDataFollowsTheTypedOne() throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				Program program = new Program();
				SaveDataPanel panel = new SaveDataPanel(words(Locale.US), program, false);
				program.asker.answered(new Reply(facts("Town", 2), null));
				tick(panel).doClick(0);
				JFileChooser chooser = new JFileChooser(tmp.getRoot());
				ModelSaver.follow(chooser, "first.ubf", panel);
				assertTrue(lines(panel).get(0).startsWith("first.plm gets 2 rows"));
				ModelSaver.field(chooser).setText("Fábrica 1");
				assertTrue(lines(panel).get(0).startsWith("Fábrica 1.plm gets"));
				return null;
			}
		});
	}

	@Test
	public void everyFileThatIsThereIsAskedAbout() throws Exception {
		File ubf = new File(tmp.getRoot(), "m.ubf");
		assertTrue(new File(tmp.getRoot(), "m.plm").createNewFile());
		assertNull("the old data isn't touched, and there is no old model", ModelSaver.replaces(words(Locale.US), ubf, false));
		assertEquals("m.plm exists already. Replace it?", ModelSaver.replaces(words(Locale.US), ubf, true));
		assertTrue(ubf.createNewFile() && new File(tmp.getRoot(), "m.owl").createNewFile());
		assertEquals("m.ubf, m.owl and m.plm exist already. Replace them?", ModelSaver.replaces(words(Locale.US), ubf, true));
		assertEquals("m.ubf e m.owl já existem. Substituir? m.plm continua como está, e pode não combinar com o novo modelo.", ModelSaver.replaces(words(PT), ubf, false));
	}

	/** On Windows, a file that another program has open can't be replaced. */
	@Test
	public void filesThatWereReplacedAlreadyGetTheirContentBack() throws Exception {
		File dir = tmp.newFolder("open"), owl = new File(dir, "m.owl"), ubf = new File(dir, "m.ubf"), plm = new File(dir, "m.plm");
		Files.write(owl.toPath(), "old".getBytes(StandardCharsets.UTF_8));
		assertTrue(plm.mkdir() && new File(plm, "keep").createNewFile()); // nothing takes the place of a folder with a file in it
		try {
			ModelSaver.put(new File[] { owl, ubf, plm }, new byte[][] { { 1 }, { 2 }, { 3 } });
			fail("it was saved");
		} catch (IOException e) {
			// as it should be
		}
		assertEquals("old", new String(Files.readAllBytes(owl.toPath()), StandardCharsets.UTF_8));
		String[] left = dir.list();
		Arrays.sort(left);
		assertArrayEquals("nothing new and nothing half written is left", new String[] { "m.owl", "m.plm" }, left);
	}

	@Test
	public void theWindowSavesTheRowsBesideTheModel() throws Exception {
		final File dir = ReviewPageTest.copy("factory", tmp.getRoot()), mine = tmp.newFolder("mine"), ubf = new File(mine, "factory.ubf");
		Files.write(new File(dir, "learned/learned.owl").toPath(), "the ontology".getBytes(StandardCharsets.UTF_8));
		Files.write(new File(dir, "learned/learned.ubf").toPath(), "PrOwl=\"learned.owl\"\n".getBytes(StandardCharsets.UTF_8));
		final Program program = new Program();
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
					w.dataProgram = program;
					w.modelSaver = new ModelSaver() {
						public Choice ask(Component over, ResourceBundle words, File proposed, SaveDataPanel data) {
							tick(data).doClick(0);
							program.asker.answered(new Reply(facts("Town", 2), null));
							return new Choice(ubf, data.isWanted());
						}
					};
					RunFolder folder = new RunFolder(dir);
					RunModel m = new RunModel(LearningPaths.OWN_DATA, "my tables");
					m.replay(folder.readEvents());
					w.open(m, folder);
					w.show(m.getPath().steps().get(4));
					AbstractButton save = (AbstractButton) Ui.named(w, "save");
					JLabel status = (JLabel) Ui.named(w, "status");
					save.doClick(0);
					assertEquals("Saving the data…", status.getText());
					assertFalse("one at a time", save.isEnabled());
					program.asker.answered(new Reply(null, "no memory"));
					assertEquals("Nothing was changed. The data can't be saved. mebn-learning says: no memory", status.getText());
					assertEquals("all files or none", 0, mine.list().length);
					save.doClick(0);
					program.asker.answered(new Reply(null, null, "the rows".getBytes(StandardCharsets.UTF_8)));
					assertEquals("Saved as " + ubf + ", with the data in factory.plm.", status.getText());
					assertTrue(save.isEnabled());
					w.close();
					return null;
				}
			});
		} finally {
			prefs.removeNode();
		}
		assertEquals(Arrays.asList("facts", "write factory.plm for factory.ubf", "facts", "write factory.plm for factory.ubf"), program.asked);
		String[] saved = mine.list();
		Arrays.sort(saved);
		assertArrayEquals(new String[] { "factory.owl", "factory.plm", "factory.ubf" }, saved);
		assertEquals("the rows", new String(Files.readAllBytes(new File(mine, "factory.plm").toPath()), StandardCharsets.UTF_8));
	}
}
