package unbbayes.prs.mebn.prowl2.kb.extension.owlapi.resources;

import java.util.ListResourceBundle;

/** The Portuguese words of the options of PR-OWL 2's knowledge base (#2217). */
public class Resources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"separateFile", "Guardar os fatos em um arquivo de ontologia separado"},
			{"separateFileTip", "Carregar e salvar os fatos pede um arquivo. Do contr\u00e1rio, eles ficam na ontologia do pr\u00f3prio modelo."},
			{"rdfType", "Permitir que os n\u00f3s usem rdf:type, o tipo de um indiv\u00edduo"},
			{"rdfTypeTip", "rdf:type passa a aparecer na lista de propriedades OWL, e um n\u00f3 ligado a ela tem como fatos os tipos dos indiv\u00edduos."},
			{"reasoner", "As perguntas usam os fatos que a ontologia declara, com os membros das classes abaixo e os valores das propriedades inversas. Elas n\u00e3o usam o que s\u00f3 decorre de uma classe definida por uma condi\u00e7\u00e3o ou equivalente a outra, de uma propriedade abaixo de outra, de uma propriedade transitiva, de uma cadeia de propriedades, do dom\u00ednio ou do contradom\u00ednio (range) de uma propriedade ou de dois nomes de um indiv\u00edduo. Se uma pergunta precisa de um fato assim, declare-o na ontologia."},
			{"noKnowledgeBase", "N\u00e3o foi poss\u00edvel criar a base de conhecimento OWL 2."},
		};
	}
}
