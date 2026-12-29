package unbbayes.simulation.sampling.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the Gibbs sampling plug-in, in Portuguese (issue #550).
 */
public class GibbsResources_pt extends ListResourceBundle {

	/** @return the texts */
	@Override
	protected Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "gibbsUnreliableTitle", "Amostragem de Gibbs" },
		{ "gibbsUnreliable", "A amostragem de Gibbs não convergiu: estas probabilidades podem estar erradas.\n"
				+ "Maior R-hat: {0} (confiável até {2}); maior erro padrão: {1} pontos percentuais "
				+ "(confiável até {3}).\n"
				+ "Aumente o tamanho da amostra em Opções Globais ou use a árvore de junção." },
		{ "gibbsDependentEvidence", "A amostragem de Gibbs não consegue considerar a evidência incerta em {0}, porque ela depende de "
				+ "outros nós.\nUse a ponderação pela verossimilhança ou a árvore de junção." },
		{ "chainsLabel", "Cadeias (1: sem verificação, pode errar se uma tabela tiver zeros):" },
	};
}
