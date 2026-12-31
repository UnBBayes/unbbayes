package unbbayes.prs.bn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.prs.bn. Localization = portuguese.</p>
 * @author Rommel Novaes Carvalho
 * @author Michael Onishi
 * @version 1.0
 * @since 02/05/2002
 */

public class BnResources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array é
	 *	um par de objetos. O primeiro elemento do par é uma String chave, e o
	 *	segundo é o valor associado a essa chave.
	 *
	 * @return O conteúdo dos recursos
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * Os recursos
	 */
	static final Object[][] contents =
	{	{"CicleNetException","Rede com ciclo:"},
		{"DisconectedNetException","Rede desconexa"},
		{"TableSizeException","Tamanho das tabelas diferem"},
		{"OperatorException","Operador desconhecido"},
		{"moralizeLabel","Moralizados com os arcos:\n"},
		{"triangulateLabel","\nOrdem de Eliminação e Triangulação (ligações):\n"},
		{"EmptyNetException","A rede está vazia!"},		
		{"DecisionOrderException","Os arcos não dão uma ordem para todas as decisões. JunctionTreeAlgorithm.run() também calcula uma rede em que os arcos mostram que a ordem não faz diferença."},
		{"decisionOrderMissing","A ordem das decisões {0} e {1} pode fazer diferença aqui, e nenhum arco a define.\nSe você toma a decisão {0} primeiro, adicione um arco de {0} para {1}: assim, em {1} se sabe o que já se sabia em {0}.\nSe {1} vem primeiro, adicione-o de {1} para {0}.\nDepois disso, outras decisões ainda podem precisar de uma ordem."},
		{"variableName","Variável "},
		{"hasChildName"," contém filho(s)"},
		{"linkedName"," ligado a "},
		{"copyName","Cópia do "},
		// why compiling refuses a table (#4250)
		{"tablesRefusedOne","Rede não compilada: uma coluna não soma 1"},
		{"tablesRefusedMany","Rede não compilada: {0} colunas não somam 1"},
		{"tablesRefusedCorrect","Rede não compilada: uma tabela precisa de correção"},
		{"columnRefusedSum","Na tabela de {0}, a coluna {1} soma {2}."},
		{"columnRefusedZeros","Na tabela de {0}, a coluna {1} só tem zeros."},
		{"columnRefusedNegative","Na tabela de {0}, a coluna {1} tem um número negativo."},
		{"columnRefusedNotANumber","Na tabela de {0}, a coluna {1} tem uma célula sem número."},
		{"tableRefusedSum","A tabela de {0} soma {2}."},
		{"tableRefusedZeros","A tabela de {0} só tem zeros."},
		{"tableRefusedNegative","A tabela de {0} tem um número negativo."},
		{"tableRefusedNotANumber","A tabela de {0} tem uma célula sem número."},
		{"utilityName","Utilidade"},
		{"likelihoodOnDecision","A decisão {0} não pode ter uma verossimilhança. Escolha uma das opções dela ou exclua uma."},
		{"compileAfterRemoval","O n\u00F3 {0} tinha filhos e foi removido depois que a rede foi compilada. Compile a rede novamente."},
		{"impossibleEvidence","Estas evidências não podem ser todas verdadeiras: juntas, elas têm probabilidade 0 nesta rede. Remova ou mude uma delas."},
		{"tooImprobableEvidence","Estas evidências são tão improváveis juntas que o UnBBayes não consegue calcular uma resposta. Remova ou mude algumas delas."},
		{"secondOrderNoCounts","O n\u00f3 \"{0}\" tem uma coluna sem nenhuma contagem, e tamb\u00e9m n\u00e3o h\u00e1 contagem virtual, ent\u00e3o nada diz qu\u00e3o prov\u00e1veis s\u00e3o os seus estados. Use um valor maior que 0 em Prior virtual counts."},
		{"secondOrderNoSample","Nenhuma amostra das tabelas permite a evid\u00eancia, porque um estado nunca contado tem probabilidade 0. Use um valor maior que 0 em Prior virtual counts, ou remova a evid\u00eancia."},
		{"noFit","O UnBBayes não encontrou probabilidades que atendam a todos estes números: {0}."},
		{"noFitHint","Mude ou remova um deles."},
		{"noFitWithOthers","O UnBBayes não encontrou probabilidades que atendam a todos estes números junto com as outras evidências: {0}."},
		{"noFitWithOthersHint","Mude ou remova um deles, ou remova outra evidência."},
		{"andMore","e mais {0}"},
		{"and","e"},
		{"onlyJustFit","Os seus números estão no limite do que é possível juntos. A resposta fica próxima deles, mas não é exata: a diferença é de no máximo 0,1 ponto percentual."},
		{"impossibleNewProbability","{0} não pode ser {1}, por causa das outras evidências, mas você deu {2} a esse estado."},
		{"impossibleNewProbabilityHint","Mude esse número para 0 ou remova uma observação."},
		{"dependsAndOther","As novas probabilidades de {0} dependem de {1}, por isso o UnBBayes não consegue combiná-las com novas probabilidades de outro nó: {2}."},
		{"dependsAndOtherHint","Remova as de {0} ou as de {2}, ou dê a {0} probabilidades que não dependam de {1}."},
		{"dependsAndOthers","As novas probabilidades de {0} dependem de {1}, por isso o UnBBayes não consegue combiná-las com novas probabilidades de outros nós: {2}."},
		{"dependsAndOthersHint","Remova as de {0} ou as de todos os outros, ou dê a {0} probabilidades que não dependam de {1}."},
		{"numbersWithoutFindings","Até lá, os outros nós mostram suas probabilidades sem nenhuma evidência."},
		{"statusWithoutFindings","Sem resposta para estas evidências. Os números mostrados não as incluem."},
		{"utilitiesTooMany","Ainda não há valores esperados para {0}. Esta rede é grande demais para calculá-los enquanto {1} estiver em aberto, por isso decida {1} primeiro."},
		{"utilitiesMissing","Ainda não há valores esperados para {0}. Decida {1}, {2} ou {3}."},
		{"utilitiesMissingEnter","adicione uma evidência em {0}"},
		{"utilitiesMissingEnterAll","adicione evidências em tudo o que se sabe em {0}"},
		{"utilitiesMissingRemove","remova a evidência de {0}"},
		{"utilitiesMissingRemoveAll","remova as evidências que dependem de {0}"},
		{"noBestOption","Sem melhor opção para {0}: {1} desta decisão. Os números respondem a um \"e se\". Eles não dizem qual opção escolher."},
		{"noBestOptionOn","a evidência de {0} depende"},
		{"noBestOptionSome","parte das evidências depende"},
		{"twoNames","{0} e {1}"},
		{"InconsistencyUnderflowException","Encontrado erro numérico ou inconsistência."},
		{"mandatoryNodeName","O nome é obrigatório"},
		{"duplicateNodeName","Esse nome já existe"},
		
		// the algorithm's own, so that it loads no text of the window (#54)
		{"dummyState","EstadoFicticio"},
		{"expectedSize","Tamanho esperado: "},
		{"noCliqueForNodes","Nenhum clique foi encontrado para os seguintes nós: "},
		{"sizeOfLikelihoodException","O tamanho do vetor de likelihood deve ser suficiente para preencher o potencial de um dos estados no nó virtual. "},
		{"softEvidenceState","EvidenciaVirtual"},

		{"absurdStateName","absurdo"},
	};
}