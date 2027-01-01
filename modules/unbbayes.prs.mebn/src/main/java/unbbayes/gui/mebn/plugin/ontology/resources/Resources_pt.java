package unbbayes.gui.mebn.plugin.ontology.resources;

import java.util.ListResourceBundle;

/** The Portuguese words of the tabs of a model in an ontology in the MEBN 2.0 editor. */
public class Resources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
				{"owlProperties", "Propriedades OWL"},
				{"filterProperties", "Filtrar {0} propriedades"},
				{"filterOneProperty", "Filtrar 1 propriedade"},
				{"dragProperty", "Arraste uma ou mais para a MFrag para criar um n\u00f3 para cada uma."},
				{"showProwlItself", "Mostrar as do PR-OWL ({0})"},
				{"hasNode", "tem n\u00f3"},
				{"objectProperty", "Propriedade de objeto"},
				{"dataProperty", "Propriedade de dados"},
				{"otherProperty", "Outro tipo de propriedade"},
				// after a drop
				{"nodeAdded", "1 n\u00f3 adicionado a {0}."},
				{"nodesAdded", "{0} n\u00f3s adicionados a {1}."},
				{"oneWasnt", "1 n\u00e3o foi."},
				{"othersWerent", "{0} n\u00e3o foram."},
				{"oneNotAdded", "{0} n\u00e3o foi adicionado."},
				{"noneAdded", "Nenhum dos {0} n\u00f3s foi adicionado."},
				{"someAdded", "{0} dos {1} n\u00f3s foi adicionado."},
				{"severalAdded", "{0} dos {1} n\u00f3s foram adicionados."},
				{"nameInMFrag", "{0} n\u00e3o: j\u00e1 existe um n\u00f3 com esse nome, em {1}."},
				{"nameInMFragAlone", "J\u00e1 existe um n\u00f3 com esse nome, em {0}."},
				{"otherReason", "{0} n\u00e3o. Detalhes: {1}"},
				{"otherReasonAlone", "Detalhes: {0}"},
				{"moreProblems", "E outros {0} tamb\u00e9m n\u00e3o."},
				// the table
				{"nodesTitle", "Que propriedade cont\u00e9m os fatos de cada n\u00f3?"},
				{"nodesHint", "Os fatos de uma propriedade viram observa\u00e7\u00f5es do n\u00f3 ligado a ela."},
				{"node", "N\u00f3"},
				{"owlProperty", "Propriedade OWL"},
				{"arguments", "Seus argumentos na propriedade"},
				{"isSubject", "{0} \u00e9 o sujeito"},
				{"isObject", "{0} \u00e9 o objeto"},
				{"argumentProperty", "{0}: {1}"},
				{"useSuggestion", "Usar"},
				{"matchArguments", "Relacionar os argumentos\u2026"},
				{"suggestion", "Sugest\u00e3o: {0} \u00e9 o sujeito"},
				{"suggestionExample", "Por exemplo, na ontologia: {0} tem {1}"},
				{"factsNotRead", "Fatos neste formato ainda n\u00e3o s\u00e3o lidos: nenhum argumento \u00e9 o sujeito."},
				{"notSaid", "N\u00e3o informado"},
				{"noArguments", "Ainda sem argumentos"},
				{"none", "Nenhuma"},
				{"chooseProperty", "Escolher uma propriedade\u2026"},
				{"matchArguments", "Associar os argumentos\u2026"},
				{"change", "Mudar\u2026"},
				{"noProperty", "Nenhuma"},
				{"selectProperty", "Selecione uma ou mais para criar um n\u00f3 para cada."},
				{"makeNode", "Criar um n\u00f3 a partir de uma propriedade\u2026"},
				{"inWhichMFrag", "Em qual MFrag?"},
				{"removeLink", "Remover a liga\u00e7\u00e3o"},
				{"removeLinkQuestion", "Remover a liga\u00e7\u00e3o entre {0} e a propriedade {1}? A associa\u00e7\u00e3o dos argumentos tamb\u00e9m ser\u00e1 removida. N\u00e3o d\u00e1 para desfazer."},
				{"cancel", "Cancelar"},
				// Imports
				{"importsTitle", "Ontologias importadas"},
				{"importsHint", "Este modelo pode usar o que est\u00e1 nas ontologias que ele importa."},
				{"importFile", "Importar um arquivo\u2026"},
				{"importAddress", "Importar de um endere\u00e7o\u2026"},
				{"importAddressQuestion", "Endere\u00e7o da ontologia, como http://example.org/veiculos.owl:"},
				{"removeImport", "Remover a importa\u00e7\u00e3o"},
				{"removeImportQuestion", "Remover a importa\u00e7\u00e3o de {0}? Este modelo n\u00e3o poder\u00e1 mais usar o que est\u00e1 nela. Para t\u00ea-la de volta, importe-a de novo."},
				{"notAnAddress", "{0} n\u00e3o \u00e9 um endere\u00e7o."},
				{"importFailed", "{0} n\u00e3o foi importada. N\u00e3o foi poss\u00edvel ler como ontologia. Detalhes: {1}"},
				{"importElsewhere", "{0} n\u00e3o foi importada. Coloque o arquivo na pasta do modelo, {1}, e importe-o de l\u00e1. Sen\u00e3o, n\u00e3o ser\u00e1 poss\u00edvel abrir de novo o modelo salvo."},
				{"importNotSavedYet", "{0} n\u00e3o foi importada. Salve o modelo primeiro, coloque o arquivo na mesma pasta e importe-o de l\u00e1. Sen\u00e3o, n\u00e3o ser\u00e1 poss\u00edvel abrir de novo o modelo salvo."},
				{"importWithoutAddress", "{0} n\u00e3o foi importada. A ontologia n\u00e3o tem endere\u00e7o (IRI), e por isso o modelo n\u00e3o pode cit\u00e1-la."},
				{"oneNode", "1 n\u00f3"},
				{"manyNodes", "{0} n\u00f3s"},
				{"nodesCount", "{0}."},
				{"nodesToLookAt", "{0}, {1} a conferir."},
		};
	}
}
