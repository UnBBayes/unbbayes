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
		{"NameNeedsQuotes","Linha {0}, coluna {1}: o nome ''{2}'' precisa de crases: {3}. Sem elas, um nome só tem as letras de a a z, dígitos e \"_\"."},
		{"UnusedLet","Linha {0}, coluna {1}: nada usa ''{2}''."},
		{"DuplicateLet","Linha {0}, coluna {1}: ''{2}'' já está definido aqui."},
		{"DuplicateState","Linha {0}, coluna {1}: ''{2}'' aparece duas vezes nesta linha da tabela."},
		{"DuplicateVariable","Linha {0}, coluna {1}: a variável ''{2}'' aparece duas vezes aqui."},
		{"UnknownStateOf","Linha {0}, coluna {1}: ''{2}'' não é um estado de ''{3}''.{4}"},
		{"UnknownValueOf","Linha {0}, coluna {1}: ''{2}'' não é um valor de ''{3}''.{4}"},
		{"UndeclaredName","Linha {0}, coluna {1}: ''{2}'' não tem valor aqui. Defina-o antes com \"let\".{4}"},
		{"UnknownParentOrFunction","Linha {0}, coluna {1}: ''{2}'' não é um pai de ''{3}'' nem uma função.{4}"},
		{"ParentsAre"," Os pais são: {0}."},
		{"VariablesAre"," As variáveis são: {0}."},
		{"TypesAre"," Os tipos são: {0}."},
		{"ParentIsWritten"," Este pai se escreve {0}."},
		{"ParentNeedsArguments","Linha {0}, coluna {1}: o pai ''{2}'' precisa dos seus argumentos: {3}."},
		{"WrongParentArguments","Linha {0}, coluna {1}: ''{2}'' não tem os argumentos deste pai. Escreva {3}."},
		{"WrittenAs","Linha {0}, coluna {1}: ''{2}'' se escreve {3}."},
		{"WrongListSize","Linha {0}, coluna {1}: esta lista tem {2} números, mas ''{3}'' tem {4} estados: {5}."},
		{"UnknownInstance","Linha {0}, coluna {1}: não há uma variável ''{2}'' aqui.{4}"},
		{"EntityAsArgument","Linha {0}, coluna {1}: ''{2}'' é uma entidade, e os argumentos de um pai são variáveis. Para perguntar sobre uma entidade, compare uma variável com ela em um conjunto: any '{' x where x = {2} : … '}'."},
		{"VariableOutsideSet","Linha {0}, coluna {1}: ''{2}'' pode representar várias entidades aqui. Use-a em um conjunto que comece com ela: any '{' {2} : … '}'."},
		{"VariableOutsideFor","Linha {0}, coluna {1}: ''{2}'' pode representar várias entidades aqui. Declare-a no começo desta causa: for {2} : …"},
		{"LetAsArgument","Linha {0}, coluna {1}: ''{2}'' é o valor que um \"let\" define, e os argumentos de um pai são variáveis. Dê outro nome ao \"let\"."},
		{"UnknownSetVariable","Linha {0}, coluna {1}: ''{2}'' não é uma variável do MFrag. Uma variável nova precisa do seu tipo: {2} in Tipo.{4}"},
		{"UnknownType","Linha {0}, coluna {1}: o modelo não tem o tipo ''{2}''.{3}"},
		{"AggregateNeedsValue","Linha {0}, coluna {1}: ''{2}'' precisa de um valor depois de \":\"."},
		{"ANumberIsNeeded","Linha {0}, coluna {1}: um número é necessário aqui, mas ''{2}'' é {3}."},
		{"ANumberType","um número"},
		{"AnEntityType","uma entidade do tipo {0}"},
		{"AStateType","um dos estados {0}"},
		{"DifferentTypes","Linha {0}, coluna {1}: ''{2}'' é {3}, mas ''{4}'' é {5}; por isso não podem ser comparados."},
		{"OrderNeedsNumbers","Linha {0}, coluna {1}: ''{2}'' compara números, e cada lado aqui é {3}. Use \"=\" ou \"!=\"."},
		{"StateNeedsQuotes","Linha {0}, coluna {1}: {2} é um número aqui. O estado com esse nome se escreve {3}."},
		{"NotBoolean","Linha {0}, coluna {1}: ''{2}'' não é verdadeiro nem falso. Compare-o com um dos seus valores: {2} = {3}."},
		{"NotADistribution","Linha {0}, coluna {1}: isto não é uma distribuição para ''{2}''. Dê um dos seus estados, ou uma linha com um número para cada um. Os estados são: {3}."},
		{"NotANumericDistribution","Linha {0}, coluna {1}: isto não é uma distribuição de números para ''{2}'', como normal(mean: 0, sd: 1)."},
		{"NoisyOrNeedsBoolean","Linha {0}, coluna {1}: \"noisy_or\" é para um nó com os estados true e false, e ''{2}'' tem outros. Use \"noisy_max\"."},
		{"NotDetermined","Linha {0}, coluna {1}: depois de \"=\", cada caso precisa dar um estado de ''{2}'', não uma distribuição."},
		{"NotDeterminedNumber","Linha {0}, coluna {1}: depois de \"=\", cada caso precisa dar um número ou uma fórmula para ''{2}'', não uma distribuição."},
		{"DistributionAsNumber","Linha {0}, coluna {1}: ''{2}'' é uma distribuição, e um número é necessário aqui."},
		{"EffectIsARow","Linha {0}, coluna {1}: \"noisy_max\" precisa de uma linha aqui, com um número para cada estado."},
		{"EffectIsAProbability","Linha {0}, coluna {1}: \"noisy_or\" precisa de uma probabilidade aqui, não de uma linha."},
		{"WrongSum","Linha {0}, coluna {1}: os números somam {2}, não 1."},
		{"SumTooLarge","Linha {0}, coluna {1}: os números já conhecidos somam {2}, mais que 1."},
		{"SumTooSmall","Linha {0}, coluna {1}: os números somam {2}, não 1. Acrescente \"rest\" para dar o que falta aos outros estados, ou escreva \"normalize\" antes da linha."},
		{"NothingToNormalize","Linha {0}, coluna {1}: todos os números desta linha são 0, então ela não pode ser normalizada."},
		{"NotAProbability","Linha {0}, coluna {1}: {2} não é uma probabilidade. Precisa estar entre 0 e 1."},
		{"Negative","Linha {0}, coluna {1}: {2} é negativo."},
		{"NotPositive","Linha {0}, coluna {1}: um desvio padrão precisa ser maior que 0, e {2} não é."},
		{"WrongLimits","Linha {0}, coluna {1}: o limite inferior, {2}, precisa ser menor que o superior, {3}."},
		{"WrongBin","Linha {0}, coluna {1}: a faixa {2} precisa começar onde a anterior termina, e terminar depois do seu começo."},
		{"DivisionByZero","Linha {0}, coluna {1}: isto divide por 0."},
		{"ShadowedFunction","Linha {0}, coluna {1}: ''{2}'' é um pai aqui, embora uma função tenha o mesmo nome."},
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
		{"UnmatchedParent","Linha {0}, coluna {1}: ''{2}'' precisa de ''{3}'' depois de \"{4}\". Sem isso, esta comparação é sempre falsa."},
		{"UnmatchedParentOneOf","Linha {0}, coluna {1}: ''{2}'' precisa de uma destas variáveis depois de \"{4}\": {3}. Sem nenhuma, esta comparação é sempre falsa."},
		{"DidYouMean"," Você quis dizer ''{0}''?"},
		{"ValuesAre"," Os valores são: {0}."},
	};
}
