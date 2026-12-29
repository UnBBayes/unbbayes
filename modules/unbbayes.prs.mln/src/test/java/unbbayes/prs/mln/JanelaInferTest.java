package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.AbstractButton;
import javax.swing.JTextArea;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import tuffy.parse.CommandOptions;
import tuffy.util.Config;
import tuffy.util.UIMan;
import unbbayes.util.ApplicationDirectory;

/**
 * Issue #657: Infer in the MLN window (Dual, the default) shows the MAP answer and the marginals of the last run,
 * once each; Tuffy's schema name doesn't grow from run to run; its answer files don't land in the working folder.
 * <p>
 * <b>Needs a PostgreSQL server, so it is skipped without one</b>, like {@link SmokeInferenceTest}. The window
 * reads its settings from {@code ~/.unbbayes/mln.properties}; the test points {@code user.home} at a temporary
 * folder with a copy of the test's settings.
 */
public class JanelaInferTest {

	private String savedUserHome;
	private File userHome;

	/** Copies the test's settings to the per-user file of a temporary home folder. */
	@Before
	public void setUp() throws IOException {
		DatabaseConfiguration settings = SmokeInferenceTest.reachableServer();
		userHome = Files.createTempDirectory("mln-user").toFile();
		File userFile = new File(new File(userHome, ".unbbayes"), DatabaseConfiguration.USER_CONFIGURATION_FILE_NAME);
		userFile.getParentFile().mkdirs();
		Files.copy(new File(settings.getConfigFileName()).toPath(), userFile.toPath());
		savedUserHome = System.getProperty("user.home");
		System.setProperty("user.home", userHome.getAbsolutePath());
		UIMan.setSilent(true);
	}

	/** Puts user.home back. */
	@After
	public void tearDown() {
		if (savedUserHome != null) {
			System.setProperty("user.home", savedUserHome);
		}
	}

	/** Two clicks on Infer: the tab shows the second run only, with one MAP answer and one list of marginals. */
	@Test
	public void inferTwiceShowsTheLastAnswerOnce() throws Exception {
		Janela window = new Janela();
		set(window, "MLNFile", new File(SmokeInferenceTest.SAMPLES, "prog.mln").getPath());
		set(window, "EvdFile", new File(SmokeInferenceTest.SAMPLES, "evidence.db").getPath());
		set(window, "QryFile", new File(SmokeInferenceTest.SAMPLES, "query.db").getPath());
		AbstractButton infer = (AbstractButton) get(window, "inferButton");
		JTextArea answer = (JTextArea) get(window, "jTAInfer");
		infer.setEnabled(true); // as the three Load buttons do

		infer.doClick();
		String schema = Config.db_schema;
		infer.doClick();

		String text = answer.getText();
		assertEquals(text, 1, count(text, "MAP Inference:"));
		assertEquals(text, 1, count(text, "Marginal:"));
		assertEquals("the schema name doesn't grow", schema, Config.db_schema);
		// Tuffy's answer files go to the temporary folder, not the working folder
		assertFalse(new File("out.txt.map").exists());
		assertFalse(new File("out.txt.marginal").exists());
	}

	/** Save in the Parameters tab with the file that ships, and then Infer: it still answers, with and without parts (#3096). */
	@Test
	public void inferAnswersAfterSave() throws Exception {
		File plugin = new File(userHome, "plugins/unbbayes.prs.mln-9.9.9"); // a copy, because Save writes the file
		assertTrue(plugin.mkdirs());
		File shipped = new File("plugins/unbbayes.prs.mln");
		for (String name : new String[] {ParametersFile.NAME, DatabaseConfiguration.CONFIGURATION_FILE_NAME}) {
			Files.copy(new File(shipped, name).toPath(), new File(plugin, name).toPath());
		}
		String savedHome = System.getProperty(ApplicationDirectory.HOME_PROPERTY);
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, userHome.getAbsolutePath());
		try {
			final List<String> messages = new ArrayList<String>();
			Janela window = new Janela() {
				@Override
				void showError(String message, String title) {
					messages.add(message);
				}
			};
			assertTrue("the shipped parameters are there", window.parameterGuiMap.containsKey("-cw"));
			set(window, "MLNFile", new File(SmokeInferenceTest.SAMPLES, "prog.mln").getPath());
			set(window, "EvdFile", new File(SmokeInferenceTest.SAMPLES, "evidence.db").getPath());
			set(window, "QryFile", new File(SmokeInferenceTest.SAMPLES, "query.db").getPath());
			CommandOptions options = (CommandOptions) get(window, "options");
			AbstractButton save = (AbstractButton) get(window, "paramSaveButton");
			AbstractButton infer = (AbstractButton) get(window, "inferButton");
			save.setEnabled(true);
			infer.setEnabled(true);
			for (boolean parts : new boolean[] {true, false}) {
				save.doClick();
				options.disablePartition = !parts;
				infer.doClick();
				assertEquals(Collections.emptyList(), messages);
				assertEquals(parts, ((JTextArea) get(window, "jTAInfer")).getText().contains("Smokes")); // the other run shows no answer
			}
		} finally {
			if (savedHome == null) {
				System.clearProperty(ApplicationDirectory.HOME_PROPERTY);
			} else {
				System.setProperty(ApplicationDirectory.HOME_PROPERTY, savedHome);
			}
		}
	}

	/** Infer uses what the Parameters tab shows, also when no button of the tab was clicked (#4411). */
	@Test
	public void inferUsesTheTab() throws Exception {
		Janela window = new Janela();
		Parameter samples = new Parameter();
		samples.setLabel("-mcsatSamples");
		samples.setVariableType(Parameter.VariableType.Integer);
		samples.setDefaultValue("20");
		window.parameters.add(samples);
		window.parameterGuiMap.put("-mcsatSamples", new javax.swing.JTextField("321"));
		set(window, "MLNFile", new File(SmokeInferenceTest.SAMPLES, "prog.mln").getPath());
		set(window, "EvdFile", new File(SmokeInferenceTest.SAMPLES, "evidence.db").getPath());
		set(window, "QryFile", new File(SmokeInferenceTest.SAMPLES, "query.db").getPath());
		AbstractButton infer = (AbstractButton) get(window, "inferButton");
		infer.setEnabled(true);
		infer.doClick();
		assertEquals(321, ((CommandOptions) get(window, "options")).mcsatSamples);
	}

	/**
	 * A mistake in any of the three files, or a file that is gone, is a message that names the file and the line, in
	 * every kind of run; the next Infer works (#654). Tuffy ended the process: then this test's JVM would stop too.
	 */
	@Test
	public void aMistakeIsAMessage() throws Exception {
		final List<String> messages = new ArrayList<String>();
		Janela window = new Janela() {
			@Override
			void showError(String message, String title) {
				messages.add(message);
			}
		};
		CommandOptions options = (CommandOptions) get(window, "options");
		AbstractButton infer = (AbstractButton) get(window, "inferButton");
		JTextArea answer = (JTextArea) get(window, "jTAInfer");
		infer.setEnabled(true);
		String[] names = {"prog.mln", "evidence.db", "query.db"};
		String[] fields = {"MLNFile", "EvdFile", "QryFile"};
		String[] mistakes = {"1.0 !Smokes(a1) v Nothing(a1)", "Nobody(Anna)", "Nothing(x)"};
		for (boolean parts : new boolean[] {true, false}) {
			options.disablePartition = !parts;
			for (int wrong = 0; wrong < names.length; wrong++) {
				for (int i = 0; i < names.length; i++) {
					set(window, fields[i], new File(SmokeInferenceTest.SAMPLES, names[i]).getPath());
				}
				infer.doClick();
				assertEquals("a good run", Collections.emptyList(), messages);
				assertEquals(parts, answer.getText().contains("Smokes")); // the other run shows no answer
				File file = new File(userHome, names[wrong]);
				String text = new String(Files.readAllBytes(new File(SmokeInferenceTest.SAMPLES, names[wrong]).toPath()));
				Files.write(file.toPath(), (text + "\n" + mistakes[wrong] + "\n").getBytes());
				set(window, fields[wrong], file.getPath());
				infer.doClick();
				assertEquals(names[wrong], 1, messages.size());
				String message = messages.remove(0);
				assertTrue(message, message.contains("unknown predicate name - No") && message.contains("Line #"));
				assertEquals(message, parts, message.contains(names[wrong] + ": "));
				assertEquals("no answer of an earlier run", "", answer.getText());
				Files.delete(file.toPath());
				infer.doClick();
				assertEquals("the file is gone", 1, messages.size());
				assertTrue(messages.get(0), messages.remove(0).contains(names[wrong]));
			}
		}
	}

	private static int count(String text, String part) {
		Matcher m = Pattern.compile(Pattern.quote(part)).matcher(text);
		int n = 0;
		while (m.find()) {
			n++;
		}
		return n;
	}

	private static void set(Object target, String name, Object value) throws Exception {
		Field field = Janela.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

	private static Object get(Object target, String name) throws Exception {
		Field field = Janela.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(target);
	}
}
