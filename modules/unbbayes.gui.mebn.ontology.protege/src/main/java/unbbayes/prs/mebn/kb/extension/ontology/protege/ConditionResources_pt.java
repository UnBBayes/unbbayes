package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ListResourceBundle;

/** {@link ConditionResources} in Portuguese. */
public class ConditionResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"NOT_SUPPORTED", "A pergunta não foi respondida, porque esta base de conhecimento não consegue verificar a condição {2} (nó de contexto {0}, MFrag {1}). Ela verifica um nó de sim ou não, uma comparação com = entre uma variável, um estado ou uma entidade e outra variável ou outro nó, e \u00AC antes disso. Escreva a condição dessa forma, por exemplo em vários nós de contexto, ou use outra base de conhecimento."},
			{"NO_ENTITY", "A pergunta n\u00E3o foi respondida, porque o tipo da vari\u00E1vel {3} na condi\u00E7\u00E3o {2} n\u00E3o tem uma entidade neste modelo (n\u00F3 de contexto {0}, MFrag {1}). Escolha outro tipo para a vari\u00E1vel."},
			{"NOT_KNOWN_DIFFERENT", "A pergunta não foi respondida, porque a ontologia não diz se {3} são diferentes, e a condição {2} precisa disso (nó de contexto {0}, MFrag {1}). Declare-os como indivíduos diferentes na ontologia."},
			{"QUERY_FAILED", "A pergunta não foi respondida, porque não foi possível verificar a condição {2} (nó de contexto {0}, MFrag {1}): {3}"},
			{"AND_MORE", "e mais {0}"},
			{"STILL_COUNTS", "Observa\u00e7\u00f5es removidas voltaram ao modelo, porque a ontologia ainda as declara: {0}. Elas est\u00e3o em um arquivo que ela importa ou decorrem de outros fatos. Pergunte ou salve de novo para continuar com elas, ou altere a ontologia."},
			{"STILL_STATED_OF_REMOVED", "A ontologia ainda declara observa\u00e7\u00f5es removidas com entidades que n\u00e3o est\u00e3o mais no modelo: {0}. Elas est\u00e3o em um arquivo que ela importa ou decorrem de outros fatos, e por isso ainda podem contar. Pergunte ou salve de novo para continuar, ou altere a ontologia."},
			{"OLD_VALUE_STILL_STATED", "A ontologia ainda declara os valores antigos de observa\u00e7\u00f5es que foram mudadas: {0}. Eles est\u00e3o em um arquivo que ela importa ou decorrem de outros fatos. Altere a ontologia ou volte aos valores antigos."},
			{"INDIVIDUAL_IMPORTED", "Uma ontologia importada declara {0}, e por isso n\u00e3o d\u00e1 para renomear ou excluir aqui. Mude nessa ontologia, ou desfa\u00e7a a altera\u00e7\u00e3o."},
			{"INDIVIDUAL_NAME_TAKEN", "A ontologia j\u00e1 tem algo chamado {0}. Escolha outro nome."},
		};
	}
}
