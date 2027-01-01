package unbbayes.gui.mebn.extension.protege;

import java.util.ListResourceBundle;

/** What the Knowledge base button and the question before saving say, for {@link ProtegeFacts}, in Portuguese. */
public class ProtegeFactsResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"knowledgeBaseThisOntology", "Base: esta ontologia"},
			{"knowledgeBaseSaveQuestion", "Substituir {0}?\nAs evid\u00eancias v\u00e3o para a ontologia do modelo, que est\u00e1 neste arquivo.\nA vers\u00e3o atual do arquivo n\u00e3o \u00e9 guardada."},
		};
	}
}
