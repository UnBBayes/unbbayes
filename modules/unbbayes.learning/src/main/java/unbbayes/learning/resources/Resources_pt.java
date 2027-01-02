package unbbayes.learning.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.learning package. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/12/2010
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
	{	
		{"supportedFileDescription","Dados para aprendizagem (.txt)"},
		{"outputNotSupported","Operações de saída não são oferecidos por este componente."},
		{"dataSetLoadError","Não foi possível ler o conjunto de dados {0}:\n{1}"},
		{"learningErrorTitle","Aprendizagem: não foi possível aprender"},
		{"learningError","Não foi possível aprender a rede:\n{0}"},
		{"dataSetLoadErrorTitle","Aprendizagem: erro no conjunto de dados"},
		{"k2OrderWarningTitle","O K2 precisa de uma ordem das variáveis"},
		{"k2OrderWarning","O K2 vai usar a ordem das colunas do arquivo, que você não alterou.\nNo benchmark, o K2 com uma ordem aleatória das variáveis aprendeu uma rede pior que uma rede sem arcos\nem quatro de cinco redes. Usar o algoritmo recomendado (GES com BIC) ou definir a ordem\ncom Subir e Descer antes?"},
		{"k2UseRecommended","Usar GES com BIC"},
		{"k2KeepK2","Rodar o K2 assim mesmo"},
		{"k2SetOrder","Definir a ordem"},
		{"dataSetNoVariables","A primeira linha não tem nomes de variáveis."},
		{"dataSetLineError","Linha {0}: {1}"},
		// the Learning windows (#492)
		{"learningWindowTitle","UnBBayes - Aprendizagem"},
		{"ok","OK"},
		{"yes","Sim"},
		{"no","Não"},
		{"apply","Aplicar"},
		{"cancel","Cancelar"},
		{"continue","Continuar"},
		{"add","Adicionar"},
		{"remove","Remover"},
		{"up","Subir"},
		{"down","Descer"},
		{"errorTitle","Erro"},
		{"chooseVariablesLabel","Marque as variáveis a incluir na rede bayesiana"},
		{"chooseClassVariableLabel","Escolha a variável de classe"},
		{"classVariableAlwaysUsed","A vari\u00e1vel de classe \u00e9 sempre usada"},
		{"chooseClassVariableError","Escolha a variável a ser predita."},
		{"compactFileQuestion","Este é um arquivo compactado (uma coluna conta quantas vezes cada linha ocorre)?"},
		{"compactChooseLabel","Selecione a coluna com as frequências"},
		{"nameLabel","Nome"},
		{"maxParentsLabel","Máximo de pais:"},
		{"statesLabel","Estados"},
		{"parentsLabel","Pais"},
		{"childrenLabel","Filhos"},
		{"relations","Relações"},
		{"variableOrderLabel","Ordem das variáveis"},
		{"paradigmLabel","Paradigma:"},
		{"algorithmLabel","Algoritmo:"},
		{"metricLabel","Métrica:"},
		{"parameterLabel","Parâmetro:"},
		{"progressVariableLabel","Variável: "},
		// média sobre reamostras bootstrap na janela do algoritmo (#1863)
		{"bootstrapCheck","Média sobre reamostras bootstrap"},
		{"bootstrapTooltip","<html>Só Tabu e HillClimbing: aprende a estrutura em cada reamostra dos dados e mantém<br>os arcos encontrados em mais que a fração do limiar delas. Leva cerca de reamostras \u00d7 uma execução.</html>"},
		{"pcBoundLabel","PC-stable: {0} linhas por grau de liberdade"},
		{"pcNoBoundLabel","PC-stable: sem limite para testes esparsos"},
		{"pcNoLimitCheck","Sem limite (pode ser lento)"},
		{"pcNoLimitTooltip","<html>Só PC-stable e PC-stable-DAG: testa cada par por menos linhas que o teste tenha.<br>Em dados largos ou esparsos isso pode levar horas; com o limite leva segundos, mas pode perder arcos com poucos dados.</html>"},
		{"bootstrapResamplesLabel","Reamostras:"},
		{"bootstrapThresholdLabel","Limiar de força do arco:"},
		{"bootstrapSeedLabel","Semente:"},
		{"bootstrapProgress","Reamostra {0} de {1}"},
		{"bootstrapCancel","Cancelar execução"},
		{"bootstrapResamplesError","O número de reamostras deve ser um inteiro maior ou igual a 1, como 50."},
		{"bootstrapThresholdError","O limiar de força do arco deve ser um número de 0 até 1 (sem incluir o 1), como 0,5."},
		{"bootstrapSeedError","A semente deve ser um número inteiro, como 1."},
		{"bootstrapCaseLimitError","A média bootstrap não pode usar estes dados: as contagens somam {0} casos, e o máximo é {1}."},
		{"bootstrapCompleteDataError","A média bootstrap precisa de dados completos:\n{0}\nDesmarque-a para aprender com dados faltantes."},
		{"bootstrapFailed","A média bootstrap falhou:\n{0}"},
		// o passo da estrutura: arcos que um DAG da classe aprendida pode apontar para qualquer lado (#1906)
		{"reversibleArcTooltip","<html>Os dados não dizem para que lado este arco aponta: a classe aprendida o deixa sem direção.<br>Clique nele para invertê-lo. Não aponte dois desses arcos para um mesmo nó a partir de dois nós não ligados.</html>"},
		{"classLeftWarning","Os arcos que você inverteu dão uma rede fora da classe de equivalência aprendida:\nela tem uma estrutura em v (dois arcos para um mesmo nó vindos de dois nós não ligados) que a classe não tem, ou perde uma que ela tem.\nAs probabilidades são aprendidas mesmo assim, mas os dados se ajustam pior a esta rede.\nOs arcos tracejados podem ser invertidos sem sair da classe desde que dois deles não apontem para um mesmo nó a partir de dois nós não ligados."},
		// o assistente de aprendizagem de parâmetros por verossimilhança (#1668)
		{"likelihoodParameterLearningName","Aprendizagem de parâmetros por verossimilhança"},
		{"openNetworkToTrain","Abrir rede para treinar"},
		{"openTrainingData","Abrir dados de treinamento"},
		{"classStatesWithoutRecords","Nenhum registro tem estes estados da classe: {0}.\nNeles, todos os estados de uma pista têm a mesma probabilidade."},
		{"clueIsNoChildOfClass","A rede precisa de um arco da classe {1} para {0}; sem ele, não há tabela a aprender para {0}. Nada foi alterado."},
		{"skippedCellsMessage","{0} célula(s) dos dados de treinamento foram ignoradas:\n"},
		{"skippedCellsAndMore","... e mais {0}."},
		{"guessedStatesTitle","Qual estado \u00e9 o verdadeiro?"},
		{"guessedStatesMessage","Os n\u00fameros do arquivo s\u00e3o a chance de uma pista ser verdadeira. Nenhum estado destas pistas quer dizer claramente verdadeiro, ent\u00e3o os n\u00fameros v\u00e3o contar para o estado mostrado. Se esse n\u00e3o for o estado certo, escolha Cancelar e mude o nome do estado certo para \"true\".\n{0}"},
		{"guessedStatesContinue","Continuar"},
		{"guessedStatesCancel","Cancelar"},
		{"skippedCell","linha {0}, coluna {1}{2}: \"{3}\": {4}"},
		{"cellIsEmpty","a c\u00e9lula est\u00e1 vazia"},
		{"cellIsNoNumber","n\u00e3o \u00e9 um n\u00famero"},
		{"cellOutOfRange","n\u00e3o \u00e9 um n\u00famero de 0 a 1"},
		{"skippedCellsTitle","Dados de treinamento"},
	};

}
