package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * The Learning windows read their texts from the EN/PT bundles and are owned by the UnBBayes window (#492).
 * Before the fix they hard-coded English ("Check the fields to include on the believe network", "Ordenation"), a few
 * Portuguese texts in every language ("Escolha a variável de Classe"), and each was owned by a {@code new Frame()}.
 *
 * <p>The test reads the windows' sources, so it guards every text a later change might add, not only today's.
 */
public class LearningWindowTextsTest {

	/** The windows of Tools &gt; Learning and TAN/BAN. */
	private static final String[] WINDOWS = { "ChooseVariablesWindow", "CompactFileWindow", "CompactChooseWindow",
			"OrdenationWindow", "OptionsWindow", "RelationsWindow" };

	/** A text given straight to a label, a button, a dialog or a message box: what a user reads. */
	private static final Pattern HARD_CODED = Pattern.compile(
			"new\\s+(JLabel|JButton|JCheckBox|JRadioButton)\\s*\\(\\s*\"([^\"]+)\"|super\\([^;]*?\"([^\"]+)\"|"
					+ "showMessageDialog\\([^;]*?\"([^\"]+)\"");

	private static final Pattern KEY_USE = Pattern.compile("LearningWindows\\.text\\(\"([A-Za-z0-9]+)\"\\)");

	private static String source(String window) throws IOException {
		// surefire runs in the module's folder
		File file = new File("src/main/java/unbbayes/learning/" + window + ".java");
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	private static Set<String> keys(ListResourceBundle bundle) {
		return new TreeSet<String>(Collections.list(bundle.getKeys()));
	}

	@Test
	public void noWindowHardCodesAText() throws IOException {
		List<String> found = new ArrayList<String>();
		for (String window : WINDOWS) {
			// a bundle lookup is the fix, not a hard-coded text: take the lookups out before looking
			Matcher m = HARD_CODED.matcher(KEY_USE.matcher(source(window)).replaceAll("BUNDLE"));
			while (m.find()) {
				String text = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : m.group(4);
				if (!text.trim().isEmpty()) {
					found.add(window + ": \"" + text + "\"");
				}
			}
		}
		assertEquals("texts not from the bundles", Collections.emptyList(), found);
	}

	@Test
	public void noWindowIsOwnedByANewFrame() throws IOException {
		for (String window : WINDOWS) {
			assertFalse(window + " is owned by a new Frame()", source(window).contains("new Frame()"));
		}
	}

	@Test
	public void everyKeyTheWindowsUseIsInBothBundles() throws IOException {
		Set<String> en = keys(new unbbayes.learning.resources.Resources());
		Set<String> pt = keys(new unbbayes.learning.resources.Resources_pt());
		Set<String> used = new TreeSet<String>();
		for (String window : WINDOWS) {
			Matcher m = KEY_USE.matcher(source(window));
			while (m.find()) {
				used.add(m.group(1));
			}
		}
		assertFalse("the windows use the bundles", used.isEmpty());
		for (String key : used) {
			assertTrue("EN lacks " + key, en.contains(key));
			assertTrue("PT lacks " + key, pt.contains(key));
		}
		assertTrue(en.contains("learningWindowTitle"));
	}

	@Test
	public void theBundlesHaveTheSameKeys() {
		assertEquals(keys(new unbbayes.learning.resources.Resources()),
				keys(new unbbayes.learning.resources.Resources_pt()));
	}

	/** The issue's wording bugs: "believe network" and "Ordenation" are gone; PT is Portuguese. */
	@Test
	public void theWordingIsFixed() {
		unbbayes.learning.resources.Resources en = new unbbayes.learning.resources.Resources();
		assertEquals("Check the variables to include in the belief network", en.getString("chooseVariablesLabel"));
		assertEquals("Variable order", en.getString("variableOrderLabel"));
		assertEquals("Choose the class variable", en.getString("chooseClassVariableLabel"));
		unbbayes.learning.resources.Resources_pt pt = new unbbayes.learning.resources.Resources_pt();
		assertEquals("Ordem das variáveis", pt.getString("variableOrderLabel"));
		assertEquals("Escolha a variável de classe", pt.getString("chooseClassVariableLabel"));
	}

	/**
	 * The frequency window's texts that #1857 found in Learning 1.14.12, all fixed with #492 (Learning 1.15.0):
	 * the title read "UnbBayes", the prompt "the field that contain the frequencies", and Cancel was "Cancelar"
	 * in English. The window reads its title and buttons from the bundles ({@link #noWindowHardCodesAText}).
	 */
	@Test
	public void theFrequencyWindowReadsWell() {
		unbbayes.learning.resources.Resources en = new unbbayes.learning.resources.Resources();
		assertEquals("UnBBayes - Learning", en.getString("learningWindowTitle"));
		assertEquals("Select the column that has the frequencies", en.getString("compactChooseLabel"));
		assertEquals("Cancel", en.getString("cancel"));
		unbbayes.learning.resources.Resources_pt pt = new unbbayes.learning.resources.Resources_pt();
		assertEquals("UnBBayes - Aprendizagem", pt.getString("learningWindowTitle"));
		assertEquals("Selecione a coluna com as frequências", pt.getString("compactChooseLabel"));
		assertEquals("Cancelar", pt.getString("cancel"));
	}
}
