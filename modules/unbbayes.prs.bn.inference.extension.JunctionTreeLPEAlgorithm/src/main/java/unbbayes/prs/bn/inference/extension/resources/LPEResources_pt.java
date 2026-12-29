package unbbayes.prs.bn.inference.extension.resources;

import java.util.ListResourceBundle;

/**
 * User-visible texts of the least/most probable explanation plug-in, Portuguese (issue #534).
 * The plug-in owns its texts, as the other plug-ins do (for example {@code MCResources} of the sampling plug-in),
 * so it works with any core version.
 */
public class LPEResources_pt extends ListResourceBundle {

	/** @return pairs of a key and its text */
	@Override
	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{"lpeAlgorithmName", "Árvore de Junção - LPE"},
		{"lpeAlgorithmDescription", "Explicação Menos Provável com Árvore de Junção"},
		{"lpeComplementAlgorithmName", "Árvore de Junção - LPE, Compl"},
		{"lpeComplementAlgorithmDescription", "Explicação Menos Provável com Árvore de Junção usando a MPE com valor complementar"},
		{"mapAlgorithmName", "Máximo a Posteriori"},
		{"mapTooLarge", "O Máximo a Posteriori sobre estes nós é grande demais para calcular. Selecione mais nós ou todos."},
		{"mapAlgorithmDescription", "Explicação Mais Provável com Árvore de Junção"},
		{"entropyArcExplanationName", "Explicação de arco baseada em entropia ({0})"},
		{"bayesFactorArcExplanationName", "Explicação de arco por fator de Bayes ({0})"},
		{"bayesFactorUncertainFinding", "O fator de Bayes não pode ser calculado com uma evidência incerta ({0}). Insira um estado, ou escolha outro algoritmo."},
		{"mapSelectNodes", "Selecione os nós a considerar:"},
		{"mapIgnoreEvidence", "Ignorar a evidência nos nós não selecionados."},
		{"lpeLabel", "LPE"},
		{"absorptionJunctionTreeName", "Árvore de Junção com absorção"},
		{"absorptionJunctionTreeDescription", "Ao propagar, a evidência passa a fazer parte da rede: uma evidência posterior pode afastar um nó das novas probabilidades informadas antes."},
		{"absorptionTableTooLarge", "O UnBBayes não consegue absorver esta evidência: a tabela de {0} ficaria grande demais, com {1} pais. Nada foi alterado. Escolha o algoritmo Árvore de Junção, que não altera as tabelas."},
		{"markovNetAlgorithmName", "Rede de Markov (alfa)"}
	};
}
