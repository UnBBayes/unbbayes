package unbbayes.prs.mebn.ssbn.resources;

import java.util.*;

/**
 * @author Shou Matsumoto
 * @author Laecio Lima dos Santos
 * 
 * @version 1.0
 * @since September, 11, 2007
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
	{	{"ArgumentTypeMismatch","O nó residente não estava esperando por esse tipo de argumento. Verifique se você a inseriu na ordem correta."}, 
		{"PossibleValueMismatch","Houve incompatibilidade com o valor esperado para o nó."},
		{"CycleFound","Um ciclo foi encontrado ao gerar SSBN."},
		{"UnknownException","Ocorreu um erro desconhecido. Sugerimos que armazene seu projeto e feche o programa"},
		{"NoNetworkDefined","Nenhuma rede probabilística foi definida. Crie primeiro essa rede."},
		{"DefaultNetworkName","RedeCriadaAutomaticamente"},
		{"IncompatibleNetworks","Nós pais e filhos estão em redes diferentes"},
		{"TooManyNodes", "A pergunta precisa de mais de {0} n\u00F3s, e por isso foi interrompida. Para permitir mais, aumente \"{1}\" nas op\u00E7\u00F5es da janela, nas configura\u00E7\u00F5es do algoritmo."},
		{"RecursiveLimit","Limite de recursividade atingida"}, 
		{"OrdVariableProblemLimit","Esta implementação permite que apenas uma var. ordinária seja de busca"}, 
		{"ContextNodeSearchDontFound","Nó de contexto de busca não encontrado"}, 
		{"MoreThanOneOrdereableVariable","Foram encontradas mais de uma variável ordinárea ordenável para o nó residente recursivo. Esta implementação trata apenas o caso trivial de uma variável recursiva."},
		{"MoreThanOneContextNodeFather", "Um nó não pode ter dois nós de contexto pais!"},
		{"NoContextNodeFather", "Context node necessário para a busca não encontrado!"},
		{"RVNotRecursive","O nó residente não é recursivo pois não possui variáveis ordinárias ordenáveis. Ciclo Encontrado"}, 		
		{"StepsWithoutOrder","Os passos de {0} não têm ordem, então não dá para saber qual vem antes de outro. Estes não têm nenhum antes deles: {1}. Só o primeiro passo pode não ter."},
		{"StepsSavedWithoutOrder","Os passos de {0} não tinham ordem. No arquivo eles estão como {1}. Confira se essa é a ordem certa."},
		{"InvalidContextNodeFormula","Formula do nó de contexto inválida"},
		{"FindingNotHaveParent","Um finding não pode ter um pai"},
		{"IncompleteInformation","Não foi possível encontrar entidades que validassem os nós de contexto"},
		{"InternalError","Erro interno"},
		{"InconsistencyError","Inconsistência encontrada"},
		{"TwoContextFathersError", "Um nó não pode ter dois nós de contexto pais!"}, 
		{"OnlyOneFreeVariableRestriction", "O nó de contexto de busca pode ter apenas uma variavel livre!"},
		{"NotNodeInSSBN", "Não há nós na SSBN"},
		{"MaxNodeLimit", "Número máximo de nós criados na geração de SSBN"},
				
		//ImplementationRestrictionException
		{"OnlyOneOVInstanceForOV", "Deve haver apenas uma instância para cada variável ordinária."},
		{"MoreThanOneContextNodeSearh", "Mais de um nó de contexto de busca foi achado para a var. ordinária. Esta implementação trata apenas o caso de apenas um nó"},
		{"MoreThanOneValueForOVSearchFormula","Mais do que um valor para variável ordinária utilizada em uma fórmula de busca. "}, 
		
		//SSBNWarning
		{"OVProblem", "Entidades para as variáveis ordinarias não pode ser determinadas"}, 
		{"contextInputNodeProblem", "Avaliação dos nós de contexto falhou porque não foram encontrados todas as entidades que preenchem as variáveis ordinárias"}, 
		{"OVProblemResidentChild", "Falta instância de entidade para avaliar o nó residente filho"}, 
		{"contextNodeFailure", "Os nós de contexto de uma instância de MFrag não puderam ser avaliados; ela usa a distribuição padrão."}, 
		{"unknownVariableInTable", "Uma tabela de probabilidade usa uma variável que a MFrag dela não tem, talvez porque a variável foi renomeada.\nA resposta pode não considerar todas as evidências. Corrija o nome na tabela e pergunte de novo."},
		{"tableWarnings", "Algumas condições das tabelas citam algo que não existe no momento. A resposta foi calculada sem isso.\nSe você não esperava isso, confira os nomes."},
		{"missedNumbers", "{0} não ficou com os seus números. Você deu: {1}. Na resposta: {2}."},
		{"missedNumbersWhy", "Você deu probabilidades para vários nós. Cada um recebeu os seus números separadamente e, juntos, eles alteram uns aos outros. Um nó fica com os seus números quando só ele tem probabilidades dadas por você."},
		{"unknownLink", "Ninguém sabe {2}, então todos os valores possíveis contaram."},
		{"unknownLinks", "Ninguém sabe {0} para {1} entidades ({2}), então todos os valores possíveis contaram."},
		{"unknownLinkWithoutTable", "{0} não tem tabela, então cada valor possível conta com a mesma chance. Isso é uma suposição."},
		{"unknownLinkAdvice", "Se você souber mais, informe como evidência."},
		{"linkLeftOut", "O MEBN deixou algo de fora, porque ninguém sabe {2}."},
		{"linksLeftOut", "O MEBN deixou {1} entidades de fora ({2}), porque ninguém sabe {0} para elas."},
		{"bayesBall", "O Bayes-Ball Algorithm pode deixar uma evidência de fora, então esta resposta pode estar errada."},
		{"bayesBallAdvice", "Escolha o Algoritmo Padrão em Opções para MEBN."},
		{"findingsNotChecked", "As evidências não foram conferidas em conjunto: a conferência era grande demais, ou este algoritmo não a faz."},
		{"findingsNotCheckedAdvice", "Evidências das quais esta pergunta não depende podem se contradizer."},
		{"linkLeftOutAdvice", "A resposta pode estar errada."},
		{"tableOfNode", "Tabela de {0} em {1}"},
		
		//ImpossibleNumbersException (#3482)
		{"impossibleNumbers", "{0} não pode ser {1}, por causa das outras evidências, mas você deu {2} a esse estado. Mude esse número para 0 ou remova uma observação."},
		
		//MFragContextFailException
		{"EmptyTree", "Novos valores para as variáveis ordinárias do nó de contexto são inconsistentes com os anteriores. Arvore de avaliação vazia."},
		
		//SSBNTableTooLargeException (#2592)
		{"TableOverBudget", "A tabela do nó {0} da SSBN teria {2} células ({1} pais instanciados), mais que o limite de {3} células (o padrão é o heap, aqui {5} MB, dividido por 2048 bytes por célula, e no mínimo 1048576), por isso a SSBN não foi construída. Consulte com menos entidades ou com evidências que reduzam os pais, ou aumente o limite com -D{4}=<células> (0 o desliga)."},
		{"JunctionTreeOverBudget", "A árvore de junção desta SSBN precisaria de mais de {0} células de tabela (seu maior clique, {1}, sozinho tem {2}), por isso não foi compilada (o heap é de {4} MB). Consulte com menos entidades, ou aumente o limite com -D{3}=<células> (0 o desliga)."},
		
		//Other
		{"_", "End"}, 
		{"NoCountingChain"," Também não há uma cadeia de tabelas menores para ele: {0}."},
		{"ChainNodeDescription","Nó auxiliar de {0}: depois de {1} das suas {2} instâncias, qual linha do seu script vale até aqui. Ele substitui as setas diretas dos pais de {0}."},
		{"InstanceNodeDescription","Nó auxiliar de {0}: quais condições do seu script a instância {1} de {2} satisfaz. Ele substitui as setas diretas dos pais de {0}."},
		{"NoChain.ContextParent","um nó de contexto indeciso é um dos seus pais"},
		{"NoChain.DefaultDistribution","ele usa a distribuição padrão"},
		{"NoChain.VirtualNode","a opção que limita o número de pais já o divide"},
		{"NoChain.TwoNamings","o pai {0} é pai com mais de um conjunto de variáveis"},
		{"NoChain.Compiler","outro compilador preenche a sua tabela"},
		{"NoChain.NotNormalized","o seu compilador está configurado para não fazer as probabilidades de uma coluna somarem 1"},
		{"NoChain.ExactMatch","o seu compilador está configurado para ler um pai só quando ele tem exatamente as variáveis da condição"},
		{"NoChain.Lpd2","o script está em LPD 2, que ainda não tem cadeias"},
		{"NoChain.Script","o seu script não pode ser lido"},
		{"NoChain.TableOverBudget","uma tabela da cadeia teria {0} células"},
		{"IncompleteConditions","Neste modelo, faltam partes de condições. Cada uma aparece como \"\u2026\".\nUma versão anterior do UnBBayes pode ter deixado essas partes fora do arquivo."},
		{"IncompleteConditionLine","\u2022 {0} em {1}: {2}"},
		{"IncompleteConditionsMore","\u2022 e mais {0}"},
		{"IncompleteConditionsRepair","Escreva o que falta e salve o modelo. Até lá, uma pergunta que precise de uma dessas condições não pode ser respondida."},
		{"IncompleteConditionInQuestion","Esta pergunta não pode ser respondida, porque falta uma parte da condição {0} em {1}: {2}. Escreva o que falta e pergunte de novo."},
		{"IncompleteConditionsTitle","Condições incompletas"},
		{"NumbersNotAnswered","Esta pergunta não pode ser respondida desta forma, porque estes nós são números: {0}. Só a forma usual de montar a rede, o algoritmo de Laskey com árvore de junção, conhece números."},
		{"DecisionNotAnswered","{0} é uma decisão ou uma utilidade, e este algoritmo não responde a perguntas sobre ela. Escolha SSID generator nas opções de MEBN, aba Algoritmos de SSBN, e pergunte pela decisão: a resposta traz as utilidades esperadas."},
		{"NumbersWithoutType","Esta pergunta não pode ser respondida, porque o modelo não diz se estes números são inteiros ou reais: {0}. Escolha um tipo para cada um."},
		{"NumberWithoutTable","{0} não pode ser calculado. Ele não tem tabela, e um número sem limites não pode ter a mesma probabilidade em toda parte. Escreva uma tabela para ele ou dê limites a ele."},
		{"NumberTableTooLarge","{0} não pode ser calculado. Sua tabela teria {1} células, e o limite é {2} (propriedade de sistema {3}). O que ajuda: uma evidência para um dos pais, ou uma tabela que leia menos pais."},
		{"TooManySteps","{0} não pode ser calculado. Ele teria {1} passos, e o limite é {2} (propriedade de sistema {3}). O que ajuda: dar 32 passos a {4}."},
		{"TooManyLinks","{0} não pode ser calculado: há mais de {2} combinações dos vínculos que ninguém observou ({1}). Uma evidência em um deles ajuda."},
		{"LinkNeedsLaskey","{0} não pode ser calculado com este método: {1} é desconhecido. Escolha o método de Laskey ou informe {1} como evidência."},
		{"SearchHelperNone", "n\u00e3o conta"},
		{"SearchHelperDescription", "Diz se {0} conta para {1} e, se conta, o seu estado."},
		{"SearchHelperTogether", "Diz se {0} conta para {1} e, se conta, os valores dos pais que pertencem a {0}."},
		{"LinkCycle","{0} é desconhecido, e {1} dependeria de si mesmo por meio dele. O MEBN não consegue calcular isso. Informe {0} como evidência."},
		{"LinkAndUncertainCondition","{0} não pode ser calculado: ninguém observou o vínculo {1}, nem aquilo de que a condição {2} precisa. O MEBN não consegue combinar os dois. Informe um deles como evidência ou desligue a opção de condições incertas."},
		{"InLinkCase","Se {0}: {1}"},
		{"LinkTableTooLarge","{0} não pode ser calculado. Ninguém observou {1}, então sua tabela precisa dos pais de todas as entidades que isso pode ser. Ela teria {2} células, e o limite é {3} (propriedade de sistema {4}). O que mais ajuda: uma evidência em {1}."},
		{"ValuesTableTooLarge","{0} não pode ser calculado. Sua fórmula usa os valores de números que ninguém observou ({1}): {2}. Sua tabela teria {3} células, e o limite é {4} (propriedade de sistema {5}). O que ajuda: observar um deles."},
		{"RangesTableTooLarge","{0} não pode ser calculado. Ele compara números que ninguém observou ({1}), e sua tabela teria {2} células. O limite é {3} (propriedade de sistema {4})."},
		{"ObserveSomeNumbers","O que ajuda: observar alguns desses números. Cada um deixa a tabela com no máximo metade do tamanho."},
		{"ObserveOtherParents","A maior parte do tamanho vem dos outros pais. O que ajuda: observar alguns deles ou usar uma tabela que precise de menos pais."},
		{"GiveFewerSteps","Ou dê {1} passos a {0}."},
		{"UncertainFindingWithNumbers","Esta pergunta não pode ser respondida. A evidência de {0} dá probabilidades, e isso não é possível em uma rede com um número. O que ajuda: um nó para a leitura, com uma tabela que diga com que frequência ela erra."},
		{"NumberRefused","{0} não pode ser calculado. {1}"},
		{"UsesTheValue","{0} usa o valor de {1}"},
		{"ObservedNumberStays","{0} vem das evidências do modelo. Para mudar, mude a evidência e pergunte de novo."},
		{"SavedWithObservedNumbers","Este arquivo só está certo com estes números observados inseridos:{1}{0}.{1}Sem qualquer um deles, as respostas dele estão erradas."},
		{"AndMore","{0} e mais {1}"},
		{"AnyOtherValue","outro valor"},
		{"OrLess","{0} ou menos"},
		{"OrMore","{0} ou mais"},
		{"FromTo","{0} a {1}"},
		{"AboveTo","mais de {0} a {1}"},
		{"Above","mais de {0}"},
		{"ByLimits","{0}, por limites"},
		{"CloseNotExact","\u2248 Próximo, não exato: {0} usa o valor de {1} em uma fórmula. O UnBBayes o calcula em {2} passos."},
		{"FarOff","! Pode estar longe do certo: a maior parte da resposta está em um só passo, de {0}. Dê mais passos de cálculo a {1}."},
		{"ObserveInModel","Para observar este número, adicione uma evidência ao modelo e pergunte de novo."},
		{"IncompleteConditionCut","(e mais)"},
	};
}
