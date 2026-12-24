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
		{"ExpectedButFound","{0} era esperado, mas foi encontrado {1} em {2}."},
		{"LineAndColumn","linha {0}, coluna {1}"},
		{"EndOfScript","o fim do script"},
		{"NonNumericOperand","O operando de {0} em {1} não é um número: um texto entre aspas, ou um nome que não é um estado nem uma variável declarada antes."},
		{"ExpectedButFoundAt","Linha {0}, coluna {1}: {2} era esperado, mas foi encontrado {3}."},
		{"MissingElse","Linha {0}, coluna {1}: este \"if\" não tem \"else\". Todo \"if\" precisa de um \"else\" final, para quando nenhuma condição vale."},
		{"AName","um nome"},
		{"AValue","um número, um nome ou uma função"},
		{"AnyOrAll","'any' ou 'all'"},
		{"IfOrBlock","'if' ou '['"},
		{"BlockOrIf","'[' ou 'if'"},
		{"CommaOrBracket","',' ou ']'"},
		{"NameWithoutSpace","um nome logo após o separador, sem espaço,"},
		{"MissingElseInCase","Linha {0}, coluna {1}: este \"case\" não tem \"else\". O último caso precisa ser \"else -> …\", para quando nenhuma condição vale."},
		{"DistributionInFormula","Linha {0}, coluna {1}: ''{2}'' é uma distribuição aqui, porque tem uma lista ou um argumento com nome. Uma distribuição não pode ser parte de uma fórmula nem o valor de um \"let\"."},
		{"ANameInQuotes","um nome (uma palavra-chave precisa de crases para ser um nome)"},
		{"ADistribution","uma distribuição ou um valor"},
		{"AComparison","uma comparação, como '=' ou '<'"},
		{"ALimit","um número ou 'inf'"},
		{"Or","ou"},
		{"UnknownParent","Linha {0}, coluna {1}: ''{2}'' não é pai de ''{3}'' nem uma variável da sua MFrag.{4}"},
		{"UnknownState","Linha {0}, coluna {1}: ''{2}'' não é um valor de ''{3}'', nem um pai, nem uma variável.{4}"},
		{"WrongArguments","Linha {0}, coluna {1}: ''{2}'' não tem os argumentos de um pai. A MFrag tem: {3}."},
		{"NoArguments","Linha {0}, coluna {1}: ''{2}'' não recebe argumentos."},
		{"UndeclaredValue","Linha {0}, coluna {1}: ''{2}'' ainda não tem valor. Deve ser um estado ou uma variável que recebeu um valor antes deste ponto.{3}"},
		{"NotANumber","Linha {0}, coluna {1}: é preciso um número aqui, mas {2} é um texto."},
		{"StateBeforeIf","Linha {0}, coluna {1}: ''{2}'' é um estado. Antes de um \"if\" interno, só variáveis podem receber um valor."},
		{"UnknownFunction","Linha {0}, coluna {1}: não existe a função ''{2}''."},
		{"UnusedVariable","Linha {0}, coluna {1}: ''{2}'' não é um estado de ''{3}'', então é uma variável, e nada a usa. Os estados são: {4}."},
		{"UnknownVariable","Linha {0}, coluna {1}: ''{2}'' não é uma variável da MFrag, então não corresponde a nenhum pai que tenha argumentos. As variáveis são: {3}."},
		{"DidYouMean"," Você quis dizer ''{0}''?"},
		{"ValuesAre"," Os valores são: {0}."},
		{"NoChain.Empty","o script está vazio"},
		{"NoChain.ParentIdOfChain","o identificador do pai {0} é o nome de um nó da cadeia"},
		{"NoChain.SameId","dois pais têm o identificador {0}"},
		{"NoChain.NoIf","o script não tem if"},
		{"NoChain.StateBeforeIf","o estado {0} recebe um valor antes de um if"},
		{"NoChain.UnknownForm","forma desconhecida: {0}"},
		{"NoChain.NeitherAnyNorAll","nem any nem all: {0}"},
		{"NoChain.VariableTwice","a variável {0} está escrita duas vezes em uma condição"},
		{"NoChain.DifferentVariables","as condições são sobre variáveis diferentes: {0} e {1}"},
		{"NoChain.ManyConditions","mais de {0} condições diferentes"},
		{"NoChain.ValueTwice","{0} recebe um valor duas vezes"},
		{"NoChain.ManyCounts","uma linha com mais de {0} combinações de contagens: {1}"},
		{"NoChain.Negative","uma probabilidade negativa: {0}"},
		{"NoChain.RowUnderOne","uma linha cujas probabilidades somam menos de 1, que o compilador recusa: {0}"},
		{"NoChain.NotANumber","não é um número: {0}"},
		{"NoChain.UnknownValue","um valor que não é conhecido antes de ser usado: {0}"},
		{"NoChain.UnknownOperator","operador desconhecido: {0}"},
		{"NoChain.Function","a função {0}"},
		{"NoChain.UnknownExpression","expressão desconhecida: {0}"},
		{"NoChain.SameParent","dois pais se chamam {0}"},
		{"NoChain.NoInstance","o pai {0} não pertence a nenhuma instância"},
		{"NoChain.OtherVariables","o pai {0} é sobre {1}, não sobre {2}"},
		{"NoChain.OnlyCase","duas instâncias só diferem em maiúsculas e minúsculas, e o compilador as toma por uma: {0}"},
		{"NoChain.TwoParents","uma instância tem dois pais {0}: {1}"},
		{"NoChain.MissingParent","a instância {0} não tem o pai {1}"},
		{"NoChain.NotEqual","nem = nem um estado: {0}"},
		{"NoChain.NotAParent","não é um pai do nó: {0}"},
		{"NoChain.NotAState","não é uma comparação com um estado: {0}"},
		{"NoChain.OtherArguments","um pai com outros argumentos que não as variáveis da condição: {0}"},
		{"NoChain.UnknownCondition","condição desconhecida: {0}"},
		{"NoChain.ManyStates","os pais de uma instância têm {0} combinações de estados"},
		{"NoChain.UnknownState","não é um estado de {0}: {1}"},
		{"NoChain.TooMuchWork","trabalho demais: {0} instâncias diferentes e pelo menos {1} estados"},
		{"NoChain.ManyCombinations","as condições têm mais de {0} combinações de valores e contagens"},
		{"NoChain.TooLarge","a própria cadeia é grande demais: mais de {0} células depois de {1} instâncias"},
		{"NoChain.NotSmaller","a cadeia não é menor que a tabela: {0} células contra {1}"},
		{"NoChain.ChainCells","a própria cadeia é grande demais: {0} células"},
	};
}
