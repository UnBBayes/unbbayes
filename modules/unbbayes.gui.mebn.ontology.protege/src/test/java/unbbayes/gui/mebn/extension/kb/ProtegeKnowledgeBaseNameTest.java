package unbbayes.gui.mebn.extension.kb;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

import unbbayes.util.extension.PluginTexts;

/** The MEBN 2.0 editor names this plug-in's knowledge base by where the facts are (#5022). */
public class ProtegeKnowledgeBaseNameTest {

	private String name(Locale locale) {
		return PluginTexts.text(getClass().getClassLoader(), "unbbayes.gui.mebn.ontology.protege", "Protege41Reasoners4PROWL2",
				PluginTexts.NAME, null, locale);
	}

	@Test
	public void theKnowledgeBaseIsNamedByWhereTheFactsAre() {
		assertEquals("In the ontology, with Prot\u00e9g\u00e9's reasoner", name(Locale.ENGLISH));
		assertEquals("Na ontologia, com o raciocinador do Prot\u00e9g\u00e9", name(new Locale("pt", "BR")));
	}
}
