package unbbayes.gui.mebn.extension.kb.protege.resources;

import java.util.ListResourceBundle;

/** The Portuguese words of the options of PR-OWL 2 Prot&eacute;g&eacute;'s knowledge bases (#2217). */
public class Resources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"currentReasoner", "Raciocinador em uso"},
			{"currentReasonerTip", "Para trocar, escolha outro abaixo."},
			{"nullReasoner", "Nenhum raciocinador"},
			{"otherReasoner", "Escolher outro raciocinador"},
			{"noReasoner", "Nenhum raciocinador OWL 2 foi encontrado."},
			{"separateFile", "Guardar os fatos em um arquivo de ontologia separado"},
			{"separateFileTip", "Carregar e salvar os fatos pede um arquivo. Do contr\u00e1rio, eles ficam na ontologia do pr\u00f3prio modelo."},
			{"noKnowledgeBase", "N\u00e3o foi poss\u00edvel criar a base de conhecimento OWL 2."},
		};
	}
}
