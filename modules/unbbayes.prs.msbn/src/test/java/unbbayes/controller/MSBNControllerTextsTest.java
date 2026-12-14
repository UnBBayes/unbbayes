package unbbayes.controller;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.After;
import org.junit.Test;

import unbbayes.util.ResourceController;

/**
 * The MSBN window's "shift attention" question and compile error title follow the interface's
 * language (#514). They were hard-coded in English, next to Swing's translated Yes/No/Cancel.
 */
public class MSBNControllerTextsTest {

	private final Locale original = ResourceController.newInstance().getDefaultLocale();

	@After
	public void restoreLocale() {
		ResourceController.newInstance().setDefaultLocale(original);
	}

	@Test
	public void englishTextsStayAsTheyWere() {
		ResourceController.newInstance().setDefaultLocale(Locale.ENGLISH);
		assertEquals("Shift Attention?", MSBNController.text("shiftAttentionQuestion"));
		assertEquals("Compilation error", MSBNController.text("compilationErrorTitle"));
	}

	@Test
	public void portugueseTexts() {
		ResourceController.newInstance().setDefaultLocale(new Locale("pt", "BR"));
		assertEquals("Mudar a atenção para esta seção?", MSBNController.text("shiftAttentionQuestion"));
		assertEquals("Erro de compilação", MSBNController.text("compilationErrorTitle"));
	}

	/** MSBN has no Japanese bundle: the texts fall back to English instead of failing. */
	@Test
	public void aLanguageWithoutTranslationFallsBackToEnglish() {
		// ResourceBundle tries the JVM's default locale before the base bundle; pin it, so the
		// test does not depend on the machine's language.
		Locale jvmDefault = Locale.getDefault();
		try {
			Locale.setDefault(Locale.ENGLISH);
			ResourceController.newInstance().setDefaultLocale(Locale.JAPANESE);
			assertEquals("Shift Attention?", MSBNController.text("shiftAttentionQuestion"));
		} finally {
			Locale.setDefault(jvmDefault);
		}
	}
}
