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
			{ReadingWarnings.INCOMPLETE_CONDITION, "Falta no arquivo uma parte da condição {0} em {1}: {2}. Escreva essa parte de novo antes de fazer uma pergunta."},
			{Conditions.NOT_SAVED, "O modelo não foi salvo, porque um arquivo PR-OWL 2 perderia uma parte destas condições:{0}"},
			{Conditions.OLD_FILE, "O arquivo antigo está como estava."},
			{Conditions.REPAIR, "Complete essas condições ou escreva-as de outra forma, e salve de novo."},
			{Conditions.KEPT_BY_UBF, "Para guardá-las como estão, salve o modelo com a extensão .ubf e, se o UnBBayes perguntar, escolha \"UnBBayes File\"."},
			{Conditions.LINE, "\u2022 {0} em {1}: {2}"},
			{Conditions.MORE, "\u2022 e mais {0}"},
			{Conditions.NOT_CHECKED, "O modelo não foi salvo, porque o UnBBayes não conseguiu ler de volta as condições do que escreveria: {0}."},
		};
	}
}
