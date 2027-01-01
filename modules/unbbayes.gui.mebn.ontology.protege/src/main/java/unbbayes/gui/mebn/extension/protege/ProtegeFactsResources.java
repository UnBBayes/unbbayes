package unbbayes.gui.mebn.extension.protege;

import java.util.ListResourceBundle;

/** What the Knowledge base button and the question before saving say, for {@link ProtegeFacts}. */
public class ProtegeFactsResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"knowledgeBaseThisOntology", "Knowledge base: this ontology"},
			{"knowledgeBaseSaveQuestion", "Replace {0}?\nThe evidence goes into the model's ontology, which is in this file.\nThe file as it is now isn't kept."},
		};
	}
}
