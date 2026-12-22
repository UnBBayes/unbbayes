package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

/**
 * The "Conflito de extens\u00e3o de E/S" dialog's message was missing a word, "compat\u00edvel esta extens\u00e3o" (#2368).
 */
public class IoConflictMessagePtTest {

	private static String message(Locale locale) {
		return ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", locale).getString("IOConflictMessage");
	}

	@Test
	public void portugueseMessageIsGrammatical() {
		String pt = message(new Locale("pt", "BR"));
		assertTrue(pt, pt.contains("compat\u00edvel com esta extens\u00e3o de arquivo"));
		assertFalse(pt, pt.contains("Favor,"));
		assertEquals("Mais de um componente de E/S \u00e9 compat\u00edvel com esta extens\u00e3o de arquivo. Selecione o desejado.", pt);
	}

	@Test
	public void englishMessageIsUnchanged() {
		assertEquals("More than one I/O component can handle this file extension. Please, choose one.",
				message(Locale.ENGLISH));
	}
}
