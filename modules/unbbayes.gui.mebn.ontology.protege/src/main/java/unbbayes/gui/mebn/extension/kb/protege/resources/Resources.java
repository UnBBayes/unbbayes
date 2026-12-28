package unbbayes.gui.mebn.extension.kb.protege.resources;

import java.util.ListResourceBundle;

/** The words of the options of PR-OWL 2 Prot&eacute;g&eacute;'s knowledge bases (#2217). */
public class Resources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"currentReasoner", "Reasoner in use"},
			{"currentReasonerTip", "To change it, choose another one below."},
			{"nullReasoner", "No reasoner"},
			{"otherReasoner", "Choose another reasoner"},
			{"noReasoner", "No OWL 2 reasoner was found."},
			{"separateFile", "Keep the facts in a separate ontology file"},
			{"separateFileTip", "Loading and saving the facts asks for a file. Otherwise they are in the model's own ontology."},
			{"noKnowledgeBase", "The OWL 2 knowledge base couldn't be created."},
		};
	}
}
