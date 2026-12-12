package unbbayes.evaluation.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;

/**
 * #74: every text of the evaluation dialog ({@link EvaluationPane}, its controller, and the
 * message of {@link unbbayes.controller.NetworkController} when the network cannot be evaluated)
 * comes from {@link GuiResources}, in English and in Portuguese.
 */
public class EvaluationI18nTest {

	/** Sources of the dialog whose texts must come from the bundles. */
	private static final String[] SOURCES = {
		"src/main/java/unbbayes/evaluation/gui",
		"src/main/java/unbbayes/evaluation/controller",
		"src/main/java/unbbayes/controller/NetworkController.java",
	};

	/** A key read from a bundle: resource.getString("key") or guiResource.getString("key"). */
	private static final Pattern KEY = Pattern.compile("[rR]esource\\.getString\\(\\s*\"([^\"]+)\"");

	/** Placeholders of a MessageFormat pattern, such as {0}. */
	private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\d+\\}");

	/**
	 * Every key the dialog reads exists in the English bundle and in the Portuguese one itself
	 * (not only by falling back to English), is not empty, and has the same placeholders in
	 * both. The keys are collected from the sources, so a new text cannot skip the check.
	 */
	@Test
	public void testEveryKeyUsedExistsInBothLanguages() throws IOException {
		Map<String, String> en = contents(new GuiResources().getContents());
		Map<String, String> pt = contents(new GuiResources_pt().getContents());

		TreeSet<String> keys = new TreeSet<String>();
		for (Path file : sourceFiles()) {
			if (file.endsWith("NetworkController.java")) {
				// It reads many other keys from other bundles; only the evaluation ones are ours.
				keys.addAll(keysIn(file).stream().filter(k -> k.startsWith("evaluation"))
						.collect(Collectors.toList()));
			} else {
				keys.addAll(keysIn(file));
			}
		}
		assertTrue("keys found: " + keys, keys.size() >= 25);
		assertTrue(keys.contains("evaluationNotProbabilisticNetwork"));

		List<String> problems = new ArrayList<String>();
		for (String key : keys) {
			if (!en.containsKey(key) || en.get(key).trim().isEmpty()) {
				problems.add(key + " missing in English");
			}
			if (!pt.containsKey(key) || pt.get(key).trim().isEmpty()) {
				problems.add(key + " missing in Portuguese");
			}
			if (en.containsKey(key) && pt.containsKey(key)
					&& !placeholders(en.get(key)).equals(placeholders(pt.get(key)))) {
				problems.add(key + " has different placeholders");
			}
		}
		assertEquals(new ArrayList<String>(), problems);
	}

	/**
	 * No text is hard-coded in the dialog any more: no string literal is shown in a label,
	 * button, frame title, error message or validation message.
	 */
	@Test
	public void testNoHardCodedText() throws IOException {
		Pattern literal = Pattern.compile(
				"new J(Label|Button|Frame)\\(\\s*\"" // component texts
				+ "|showMessageDialog\\([^;]*\"" // message and title of a dialog
				+ "|errorMsg\\.append\\(\\s*\"" // validation messages
				+ "|columnNames\\s*=\\s*\\{\\s*\"|columnToolTips\\s*=\\s*\\{\\s*\""); // table headers
		List<String> found = new ArrayList<String>();
		for (Path file : sourceFiles()) {
			if (file.endsWith("NetworkController.java")) {
				continue; // other dialogs of it are out of scope; its evaluation message is checked above
			}
			String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
			// Drop comments and the keys of the bundle, so only shown literals are left.
			source = source.replaceAll("//[^\n]*", "").replaceAll("getString\\(\\s*\"[^\"]*\"\\s*\\)", "getString(KEY)");
			Matcher m = literal.matcher(source);
			while (m.find()) {
				found.add(file.getFileName() + ": " + m.group());
			}
		}
		assertEquals(new ArrayList<String>(), found);
	}

	/** The dialog built with the Portuguese bundle shows Portuguese texts, and English ones otherwise. */
	@Test
	public void testPaneIsTranslated() {
		ResourceBundle pt = new GuiResources_pt();
		List<String> ptTexts = texts(new EvaluationPane(pt));
		assertTrue(ptTexts.toString(), ptTexts.contains("Tamanho da amostra:"));
		assertTrue(ptTexts.toString(), ptTexts.contains("Executar"));
		assertTrue(ptTexts.toString(), ptTexts.contains("Probabilidade de classificação correta:"));
		assertTrue(ptTexts.toString(), ptTexts.contains("Nó"));
		assertTrue(ptTexts.toString(), ptTexts.contains("Condição"));
		assertTrue(ptTexts.toString(), ptTexts.contains("Custo marginal"));
		assertFalse(ptTexts.toString(), ptTexts.contains("Sample Size:"));

		List<String> enTexts = texts(new EvaluationPane(new GuiResources()));
		assertTrue(enTexts.toString(), enTexts.contains("Sample Size:"));
		assertTrue(enTexts.toString(), enTexts.contains("Condition"));
		assertTrue(enTexts.toString(), enTexts.contains("Marginal Cost"));
		assertNotEquals(enTexts, ptTexts);
	}

	/** @return the label and button texts and the table column names in the component tree. */
	static List<String> texts(Component component) {
		List<String> texts = new ArrayList<String>();
		if (component instanceof JLabel) {
			texts.add(((JLabel) component).getText());
		} else if (component instanceof AbstractButton) {
			texts.add(((AbstractButton) component).getText());
		} else if (component instanceof JTable) {
			JTable table = (JTable) component;
			for (int i = 0; i < table.getColumnCount(); i++) {
				texts.add(table.getColumnName(i));
			}
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				texts.addAll(texts(child));
			}
		}
		return texts;
	}

	private static List<Path> sourceFiles() throws IOException {
		List<Path> files = new ArrayList<Path>();
		for (String source : SOURCES) {
			Path path = Paths.get(source);
			if (Files.isDirectory(path)) {
				try (Stream<Path> stream = Files.list(path)) {
					files.addAll(stream.filter(p -> p.toString().endsWith(".java")).sorted()
							.collect(Collectors.toList()));
				}
			} else {
				files.add(path);
			}
		}
		assertTrue(files.toString(), files.size() >= 4);
		return files;
	}

	private static List<String> keysIn(Path file) throws IOException {
		String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
		List<String> keys = new ArrayList<String>();
		Matcher m = KEY.matcher(source);
		while (m.find()) {
			keys.add(m.group(1));
		}
		return keys;
	}

	private static Map<String, String> contents(Object[][] contents) {
		Map<String, String> map = new HashMap<String, String>();
		for (Object[] pair : contents) {
			map.put((String) pair[0], String.valueOf(pair[1]));
		}
		return map;
	}

	private static List<String> placeholders(String text) {
		List<String> found = new ArrayList<String>();
		Matcher m = PLACEHOLDER.matcher(text);
		while (m.find()) {
			found.add(m.group());
		}
		found.sort(null);
		return found;
	}
}
