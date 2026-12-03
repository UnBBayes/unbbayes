package unbbayes.prs.mebn.compiler.resources;

import java.util.ListResourceBundle;

/**
 * @author Laecio Lima dos Santos
 * @version 1.0
 * @since 12/04/2006
 */

public class Resources_pt extends ListResourceBundle {

    /**
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * The resources
	 */
	static final Object[][] contents =
	{	{"NoDefaultDistributionDeclared","Uma distribuicao default deve ser declarada (uma clausula else)."}, 
		{"InvalidConditionantFound","Um condicionante invalido foi encontrado na declaracao da tabela."},
		{"InvalidProbabilityRange","A distribuicao de probabilidades e invalida (a soma deve ser 1)."},
		{"SomeStateUndeclared","Todos os estados deste no deve ter uma probabilidade associada."},
		{"UnexpectedTokenFound","Um termo inesperado foi encontrado."},
		{"TableUndeclared","A tabela não está declarada."},
		{"FatalError","Erro Fatal: O compilador do pseudocódigo da CPT foi mal implementada."},
		{"SSBNInstanceFailure","O gerador de SSBN falhou na instanciação de nós."},
		{"NonUserDefinedVariablesFoundBeforeIfClause","Somente atribuições a variáveis definidas pelo usuário (ao invés de atribuições aos estados dos nós) são permitidos antes de cláusulas \"if\" aninhadas."},
		{"NonDeclaredVarStateAssignment","Variáveis ou estados só devem ser usados no lado direito das atribuições após serem propriamente declaradas/inicializadas."},
		{"PrematureEndScript","Fim de script inesperado."},
		{"NonNumericProbAssignment","Número (probabilidade) esperado em atribuições de valores aos estados do nó."},
		{"CyclicCellDependency","Falha ao tratar dependência entre células da tabela. Isto pode ser dependência cíclica."},
		{"InvalidArgument","Argumento ou número de argumentos inválido."},
	};
}
