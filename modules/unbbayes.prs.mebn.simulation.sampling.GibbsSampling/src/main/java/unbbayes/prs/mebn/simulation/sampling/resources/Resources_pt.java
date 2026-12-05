package unbbayes.prs.mebn.simulation.sampling.resources;

import java.util.ListResourceBundle;

/** Textos em português do plug-in de amostragem de Gibbs para MEBN (issue #556). */
public class Resources_pt extends ListResourceBundle {

	/** @return os pares de chave e texto */
	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "gibbsUnreliable", "A amostragem de Gibbs não conseguiu estimar estas probabilidades com confiança.\n"
				+ "Use o Algoritmo Padrão (Opções para MEBN > Algoritmos de SSBN) para probabilidades exatas." },
		{ "gibbsUnreliableDetails", "Cadeias: {0}; cadeias efetivas: {1}; maior erro padrão: {2} pontos percentuais." },
	};
}
