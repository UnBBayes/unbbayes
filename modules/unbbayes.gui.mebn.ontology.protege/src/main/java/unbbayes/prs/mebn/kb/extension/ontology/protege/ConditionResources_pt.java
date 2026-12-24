package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ListResourceBundle;

/** {@link ConditionResources} in Portuguese. */
public class ConditionResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"NOT_SUPPORTED", "A pergunta não foi respondida, porque esta base de conhecimento não consegue verificar a condição {2} (nó de contexto {0}, MFrag {1}). Ela verifica um nó de sim ou não, uma comparação com = entre uma variável, um estado ou uma entidade e outra variável ou outro nó, e \u00AC antes disso. Escreva a condição dessa forma, por exemplo em vários nós de contexto, ou use outra base de conhecimento."},
			{"NOT_KNOWN_DIFFERENT", "A pergunta não foi respondida, porque a ontologia não diz se {3} são diferentes, e a condição {2} precisa disso (nó de contexto {0}, MFrag {1}). Declare-os como indivíduos diferentes na ontologia."},
			{"QUERY_FAILED", "A pergunta não foi respondida, porque não foi possível verificar a condição {2} (nó de contexto {0}, MFrag {1}): {3}"},
		};
	}
}
