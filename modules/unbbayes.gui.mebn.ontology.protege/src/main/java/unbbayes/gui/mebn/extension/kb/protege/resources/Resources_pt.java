package unbbayes.gui.mebn.extension.kb.protege.resources;

import java.util.ListResourceBundle;

/** The Portuguese words of the options of PR-OWL 2 Prot&eacute;g&eacute;'s knowledge bases (#2217). */
public class Resources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"noOntology", "Este modelo ainda n\u00e3o est\u00e1 em uma ontologia, ent\u00e3o n\u00e3o h\u00e1 raciocinador para escolher."},
			{"nullReasoner", "Nenhum"},
			{"reasoner", "Raciocinador"},
			{"separateFile", "Guardar os fatos em um arquivo de ontologia separado"},
			{"separateFileTip", "Carregar e salvar os fatos pede um arquivo. Do contr\u00e1rio, eles ficam na ontologia do pr\u00f3prio modelo."},
			{"noKnowledgeBase", "N\u00e3o foi poss\u00edvel criar a base de conhecimento OWL 2."},
		};
	}
}
