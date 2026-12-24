package unbbayes.io.mebn.prowl2.owlapi;

import java.util.ListResourceBundle;

/** The texts of {@link ReadingWarningsResources} in Portuguese. */
public class ReadingWarningsResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{ReadingWarnings.NO_PARENT, "O tipo {0} foi lido sem o tipo acima dele, {1}."},
			{ReadingWarnings.DECISION_NODES, "Este modelo tem nós de decisão ou de utilidade: {0}. Eles foram lidos como nós comuns, então não confie nas respostas. Para usar as decisões, instale o plug-in MEDG e abra o arquivo com PR-OWL 2 Decision."},
		};
	}
}
