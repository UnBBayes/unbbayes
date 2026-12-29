package unbbayes.gui.mebn.plugin.ontology;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ListResourceBundle;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.mebn.plugin.ontology.resources.Resources;
import unbbayes.gui.mebn.plugin.ontology.resources.Resources_pt;

/** The words of the tabs are whole sentences in both languages, with the values in them (#2217). */
public class TextsTest {

	private Locale locale;

	@Before
	public void keepLocale() {
		locale = Locale.getDefault();
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	/** In a MessageFormat a single apostrophe hides the values after it, and is lost itself; without values, two of them are shown. */
	@Test
	public void valuesAndApostrophesAreShown() {
		check(Locale.ENGLISH, new Resources());
		check(new Locale("pt"), new Resources_pt());
	}

	private static void check(Locale language, ListResourceBundle bundle) {
		Locale.setDefault(language);
		assertFalse(bundle.keySet().isEmpty());
		for (String key : bundle.keySet()) {
			String pattern = bundle.getString(key);
			if (pattern.contains("{0}")) {
				String shown = Texts.get(key, "<0>", "<1>", "<2>", "<3>");
				assertEquals(language + " " + key, pattern.replace("''", "'").replaceAll("\\{(\\d)\\}", "<$1>"), shown);
				assertFalse(language + " " + key + ": " + pattern, pattern.replace("''", "").contains("'"));
			} else {
				assertEquals(key, pattern, Texts.get(key));
				assertFalse(language + " " + key + ": " + pattern, pattern.contains("''"));
			}
		}
	}

	@Test
	public void aRefusedImportInPortuguese() {
		Locale.setDefault(new Locale("pt"));
		String words = new ImportRefusedException(ImportRefusedException.Reason.OTHER_FOLDER, "/models").getWords("cars.owl");
		assertEquals("cars.owl n\u00e3o foi importada. Coloque o arquivo na pasta do modelo, /models, e importe-o de l\u00e1. "
				+ "Sen\u00e3o, n\u00e3o ser\u00e1 poss\u00edvel abrir de novo o modelo salvo.", words);
		assertTrue(Texts.get("importFailed", "cars.owl", "why").endsWith("Detalhes: why"));
	}
}
