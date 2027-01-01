package unbbayes.gui.mebn.extension.kb;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

import unbbayes.util.extension.PluginTexts;

/** The MEBN 2.0 editor names this plug-in's knowledge base by where the facts are (#5022). */
public class Prowl2KnowledgeBaseNameTest {

	private String name(Locale locale) {
		return PluginTexts.text(getClass().getClassLoader(), "unbbayes.prs.mebn.ontology.prowl2.textmode", "PROWL2Reasoner",
				PluginTexts.NAME, null, locale);
	}

	@Test
	public void theKnowledgeBaseIsNamedByWhereTheFactsAre() {
		assertEquals("In the ontology (PR-OWL 2)", name(Locale.ENGLISH));
		assertEquals("Na ontologia (PR-OWL 2)", name(new Locale("pt", "BR")));
	}
}
