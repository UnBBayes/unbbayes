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
		};
	}
}
