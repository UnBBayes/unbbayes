package unbbayes.gui.mebn.extension.kb.protege.resources;

import java.util.ListResourceBundle;

/** The words of the options of PR-OWL 2 Prot&eacute;g&eacute;'s knowledge bases (#2217). */
public class Resources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"noOntology", "This model isn't in an ontology yet, so there is no reasoner to choose."},
			{"nullReasoner", "None"},
			{"reasoner", "Reasoner"},
			{"separateFile", "Keep the facts in a separate ontology file"},
			{"separateFileTip", "Loading and saving the facts asks for a file. Otherwise they are in the model's own ontology."},
			{"noKnowledgeBase", "The OWL 2 knowledge base couldn't be created."},
		};
	}
}
