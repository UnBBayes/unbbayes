package unbbayes.io.mebn.prowl2.owlapi;

import java.util.ListResourceBundle;

/** The texts of {@link ReadingWarningsResources} in Portuguese. */
public class ReadingWarningsResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{ReadingWarnings.NO_PARENT, "O tipo {0} foi lido sem o tipo acima dele, {1}."},
			{ReadingWarnings.SAME_TYPE, "O arquivo faz destes tipos um só, por exemplo ao pôr cada um abaixo do outro: {0}. Eles foram lidos como tipos separados, sem as ligações entre eles, e uma cópia salva pode ficar sem essas ligações. Guarde o arquivo original."},
			{ReadingWarnings.DECISION_NODES, "Este modelo tem nós de decisão ou de utilidade: {0}. Eles foram lidos como nós comuns, então não confie nas respostas. Para usar as decisões, instale o plug-in MEDG e abra o arquivo com PR-OWL 2 Decision."},
			{ReadingWarnings.SEVERAL_NAMES, "Na ontologia, estes nomes são o mesmo indivíduo: {0}. Cada nome foi lido como uma entidade própria, e uma observação pode valer para um só deles, então as respostas sobre eles podem ser diferentes. Para evitar isso, use na ontologia um só nome para cada indivíduo."},
			{ReadingWarnings.FACTS_NOT_USED, "As perguntas podem deixar de fora fatos sobre {0}. Um fato n\u00e3o \u00e9 usado se s\u00f3 decorre de uma regra da ontologia: uma classe definida por uma condi\u00e7\u00e3o, duas classes equivalentes, uma propriedade abaixo de outra, uma propriedade transitiva ou uma cadeia de propriedades. Se uma pergunta precisa de um fato assim, declare-o na ontologia."},
			{"note.FactsNotUsed", "As perguntas podem deixar de fora fatos sobre {0}: os que s\u00f3 decorrem de uma regra da ontologia. Se uma pergunta precisa de um fato assim, declare-o na ontologia."},
			{ReadingWarnings.INCOMPLETE_CONDITION, "Falta no arquivo uma parte da condição {0} em {1}: {2}. Escreva essa parte de novo antes de fazer uma pergunta."},
			{ReadingWarnings.UBF_INCOMPLETE, "{0} está incompleto: termina antes do fim. O resto do modelo vem de {1}.\nPodem faltar o lugar dos nós no desenho, as cores deles e a ordem de entidades como passos de tempo.\nSe você tem outra cópia de {0}, abra essa cópia. Se salvar este modelo por cima, o que falta fica perdido."},
			{ReadingWarnings.ORDER_INCOMPLETE, "Estas entidades de {0} não têm lugar na ordem: {1}.\nO arquivo está danificado, ou uma versão anterior do UnBBayes deixou essas entidades de fora. Elas estão no modelo, depois das outras.\nPonha todas as entidades de {0} na ordem certa e salve o modelo. Até lá, uma pergunta que precise da ordem não pode ser respondida."},
			{ReadingWarnings.STATE_LOST, "O estado {0} do nó {1} não pôde ser lido. {1} foi aberto sem ele, e por isso a tabela pode não corresponder aos estados. Não salve o modelo por cima do arquivo original."},
			{"noteHeading", "Faltando no arquivo"},
			{"noteHeading.look", "A conferir"},
			{"noteDetails", "Detalhes"},
			{"knowledgeBaseThisOntology", "Base: esta ontologia"},
			{"knowledgeBaseSaveQuestion", "Substituir {0}?\nAs evid\u00eancias v\u00e3o para a ontologia do modelo, que est\u00e1 neste arquivo.\nA vers\u00e3o atual do arquivo n\u00e3o \u00e9 guardada."},
			{"noteOrder", "Pôr em ordem"},
			{"note.TypeWithoutParent", "{0} foi lido sem o tipo acima dele."},
			{"note.TypesReadWithoutTheirLinks", "{0} foram lidos como tipos separados. Não salve o modelo por cima do arquivo original."},
			{"note.DecisionNodesReadAsOrdinary", "{0} foram lidos como nós comuns, então não confie nas respostas. O plug-in MEDG sabe lê-los."},
			{"note.UbfIncomplete", "O arquivo .ubf termina cedo demais. Os lugares e as cores dos nós e a ordem dos passos de tempo podem estar faltando. O resto vem de {1}. Se você tiver outra cópia de {0}, abra essa. Não salve o modelo por cima do arquivo original."},
			{"note.IndividualWithSeveralNames", "A ontologia diz que {0}, mas cada nome foi lido como uma entidade própria. Uma observação pode valer para um só deles."},
			{"note.UbfOrderIncomplete", "{1} não têm lugar na ordem."},
			{"note.StateLost", "Não foi possível ler o estado {0} de {1}, então a tabela dele pode não servir. Não salve o modelo por cima do arquivo original."},
			{"noteOrder.one", "Pôr em ordem"},
			{"note.UbfOrderIncomplete.one", "{1} não tem lugar na ordem."},
			{"note.DecisionNodesReadAsOrdinary.one", "{0} foi lido como nó comum, então não confie nas respostas. O plug-in MEDG sabe lê-lo."},
			{ReadingWarnings.NAMES_MORE, "{0} e mais {1}"},
			{OtherFormatException.IS_RL, "{0} não foi aberto. É um modelo PR-OWL 2 RL, não um PR-OWL 2 comum.\nAbra-o de novo e escolha \"UnBBayes File with PR-OWL 2 RL\".\nSe o UnBBayes não oferecer esse formato, instale o plug-in PR-OWL 2 RL."},
			{Conditions.NOT_SAVED, "O modelo não foi salvo, porque um arquivo PR-OWL 2 perderia uma parte destas condições:{0}"},
			{Conditions.OLD_FILE, "O arquivo antigo está como estava."},
			{Conditions.REPAIR, "Complete essas condições ou escreva-as de outra forma, e salve de novo."},
			{Conditions.KEPT_BY_UBF, "Para guardá-las como estão, salve o modelo com a extensão .ubf e, se o UnBBayes perguntar, escolha \"UnBBayes File\"."},
			{Conditions.LINE, "\u2022 {0} em {1}: {2}"},
			{Conditions.MORE, "\u2022 e mais {0}"},
			{Conditions.NOT_CHECKED, "O modelo não foi salvo, porque o UnBBayes não conseguiu ler de volta as condições do que escreveria: {0}."},
			{FormulaCheck.DELETED_NODE, "O modelo não foi salvo, porque uma fórmula cita algo que foi excluído. MFrag: {0}. Nó de contexto: {1}. Excluído: {2}. Mude a fórmula ou exclua o nó de contexto, e salve de novo. Os arquivos salvos antes continuam como estavam."},
			{KeepOldFile.NOT_REPLACED, "O modelo não foi salvo: {0} está em uso por outro programa ou não pode ser substituído. Feche-o no outro programa e salve de novo. Os arquivos antigos continuam como estavam."},
			{KeepOldFile.NOT_WRITTEN, "O modelo não foi salvo: {0} não pôde ser gravado. O sistema informa: {1}. Resolva isso e salve de novo, ou salve em outro lugar. Os arquivos antigos continuam como estavam."},
			{KeepOldFile.NOT_WRITTEN_NO_REASON, "O modelo não foi salvo: {0} não pôde ser gravado. Libere espaço ou verifique o disco e salve de novo, ou salve em outro lugar. Os arquivos antigos continuam como estavam."},
			{KeepOldFile.KEPT, "O modelo não foi salvo, e o arquivo antigo {0} não pôde ser recolocado no lugar. Ele está a salvo aqui: {1}. Copie-o de lá."},
		};
	}
}
