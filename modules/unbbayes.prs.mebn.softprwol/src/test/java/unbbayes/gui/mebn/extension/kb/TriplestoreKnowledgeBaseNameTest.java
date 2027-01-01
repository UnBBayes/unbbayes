package unbbayes.gui.mebn.extension.kb;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

import unbbayes.util.extension.PluginTexts;

/** The MEBN 2.0 editor names this plug-in's knowledge base by where the facts are (#5022). */
public class TriplestoreKnowledgeBaseNameTest {

	private String name(Locale locale) {
		return PluginTexts.text(getClass().getClassLoader(), "unbbayes.gui.mebn.prowl2rl", "TriplestorePROWL2RL",
				PluginTexts.NAME, null, locale);
	}

	@Test
	public void theKnowledgeBaseIsNamedByWhereTheFactsAre() {
		assertEquals("In a triplestore (PR-OWL 2 RL)", name(Locale.ENGLISH));
		assertEquals("Em um triplestore (PR-OWL 2 RL)", name(new Locale("pt", "BR")));
	}
}
