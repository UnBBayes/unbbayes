package unbbayes.prs.mebn.simulation.sampling.resources;

import java.util.ListResourceBundle;

/** Textos em português do plug-in de amostragem de Gibbs para MEBN (issue #556). */
public class Resources_pt extends ListResourceBundle {

	/** @return os pares de chave e texto */
	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "gibbsUnreliable", "A amostragem de Gibbs não convergiu: estas probabilidades podem estar erradas.\n"
				+ "Use o Algoritmo Padrão (Opções para MEBN > Algoritmos de SSBN) para probabilidades exatas." },
		{ "gibbsUnreliableDetails", "Cadeias: {0}; maior R-hat: {1} (confiável até 1,05); maior erro padrão: {2} pontos percentuais (confiável até 2)." },
	};
}
