package unbbayes.util.resources;

import java.util.*;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.util. Localization = portuguese.</p>
 * @author Rommel Novaes Carvalho
 * @author Michael Onishi
 * @version 1.0
 * @since 02/05/2002
 */

public class UtilResources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array �
	 *	um par de objetos. O primeiro elemento do par � uma String chave, e o
	 *	segundo � o valor associado a essa chave.
	 *
	 * @return O conte�do dos recursos
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * Os recursos
	 */
	static final Object[][] contents =
	{	{"IllegalCapacityException","Capacidade Ilegal: "},
		{"IllegalAccessException","Erro na rotina clone. Sem acesso"},
		{"InstantiationException","Erro na rotina clone. Instanciação"},
		
		// algoritmos de inferencia
		{"junctionTreeAlgorithmName" , "Árvore de Junção"},
		// MessageFormat: {0} o algoritmo, {1} um nó, {2} o nome da árvore de junção
		{"distributionRefused" , "\"{0}\" não consegue calcular esta rede, porque a tabela de {1} vem de uma distribuição. Só \"{2}\" consegue fazer isso."},
		{"distributionRefusedNoName" , "O algoritmo escolhido não consegue calcular esta rede, porque a tabela de {1} vem de uma distribuição. Só \"{2}\" consegue fazer isso."},
		{"likelihoodWeightingAlgorithmName" , "Ponderação pela verossimilhança"}, // was just "Likelihood" (#552)
		{"gibbsAlgorithmName" , "Gibbs"},
		{"gaussianMixtureAlgorithmName" , "Gaussian Mixture"},
		{"junctionTreeAlgorithmDescription" , "Compila a rede usando árvores de junção (padrão)"},
		{"likelihoodWeightingAlgorithmDescription" , "Compila a rede usando pesos"},
		{"gibbsAlgorithmDescription" , "Compila a rede usando algoritmo Gibbs"},
		{"gaussianMixtureAlgorithmDescription" , "Compila a rede usando algoritmo Gaussian Mixture"},
		
	};
}