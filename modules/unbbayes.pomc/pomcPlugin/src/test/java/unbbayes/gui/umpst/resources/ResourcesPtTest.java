package unbbayes.gui.umpst.resources;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

/**
 * The UMP-ST forms have Portuguese texts (#2308): every key of {@link Resources} has an entry in
 * {@link Resources_pt}, so nothing falls back to English under the Portuguese locale.
 */
public class ResourcesPtTest {

	/**
	 * Keys that may stay without a Portuguese entry, each with its reason. Empty: every form text is translated.
	 * Add a key here only with a comment saying why it must stay English.
	 */
	private static final Set<String> NOT_TRANSLATED = new HashSet<String>();

	private static Map<String, Object> entries(Object[][] contents) {
		Map<String, Object> map = new LinkedHashMap<String, Object>();
		for (Object[] pair : contents) {
			map.put((String) pair[0], pair[1]);
		}
		return map;
	}

	/** Every English key has a Portuguese entry (the check that fails if a new form text is added in English only). */
	@Test
	public void everyEnglishKeyHasAPortugueseEntry() {
		Map<String, Object> pt = entries(Resources_pt.contents);
		Set<String> missing = new TreeSet<String>();
		for (String key : entries(Resources.contents).keySet()) {
			if (!pt.containsKey(key) && !NOT_TRANSLATED.contains(key)) {
				missing.add(key);
			}
		}
		assertTrue("keys of Resources.java with no Resources_pt.java entry: " + missing, missing.isEmpty());
	}

	/** The Portuguese bundle has no keys the English one lacks (a typo in a key would never be shown). */
	@Test
	public void portugueseHasNoUnknownKeys() {
		Set<String> unknown = new TreeSet<String>(entries(Resources_pt.contents).keySet());
		unknown.removeAll(entries(Resources.contents).keySet());
		assertTrue("Resources_pt.java keys that Resources.java does not have: " + unknown, unknown.isEmpty());
	}

	/** Loaded for pt-BR, the forms' titles from #570 are in Portuguese, read as UTF-8 text. */
	@Test
	public void formTitlesArePortuguese() {
		ResourceBundle pt = ResourceBundle.getBundle(Resources.class.getName(), new Locale("pt", "BR"));
		assertEquals("Detalhes do objetivo", pt.getString("ttGoalDetails"));
		assertEquals("Detalhes da hipótese", pt.getString("ttHypothesisDetails"));
		assertEquals("Detalhes da entidade", pt.getString("ttEntityDetails"));
		assertEquals("Salvar", pt.getString("btnSave"));
		ResourceBundle en = ResourceBundle.getBundle(Resources.class.getName(), Locale.ROOT);
		assertNotEquals(en.getString("ttEntityDetails"), pt.getString("ttEntityDetails"));
	}

	/** Within the File menu and on the menu bar, Portuguese mnemonics don't collide. */
	@Test
	public void menuMnemonicsAreDistinct() {
		Map<String, Object> pt = entries(Resources_pt.contents);
		String[][] groups = { { "mnFileMnemonic", "mnHelpMnemonic" },
				{ "mnNewFileMnemonic", "mnOpenMnemonic", "mnSaveMnemonic", "mnSaveAsMnemonic" },
				{ "mnHelpContentsMnemonic", "mnAboutMnemonic" } };
		for (String[] group : groups) {
			Set<Object> seen = new HashSet<Object>();
			for (String key : group) {
				String mnemonic = (String) pt.get(key);
				assertEquals(key + " is one letter", 1, mnemonic.length());
				assertTrue(key + " repeats a mnemonic of its menu", seen.add(mnemonic.toUpperCase(Locale.ROOT)));
			}
		}
	}
}
