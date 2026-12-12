package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.AbstractButton;
import javax.swing.JTextArea;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import tuffy.util.Config;
import tuffy.util.UIMan;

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
