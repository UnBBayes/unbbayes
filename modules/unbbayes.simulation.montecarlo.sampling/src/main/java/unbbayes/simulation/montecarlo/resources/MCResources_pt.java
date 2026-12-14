package unbbayes.simulation.montecarlo.resources;

import java.util.ListResourceBundle;

/**
 * Resources for the monte carlo package.
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 */

public class MCResources_pt extends ListResourceBundle {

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
		{"netFileFilter","Net (.net), XMLBIF (.xml)"},
		{"textFileFilter","Text (.txt)"},
		
		{"mcTitle", "Simulação Monte Carlo"},
		{"sampleSizeLbl", "Número de casos:"}, // no space before the colon (#552)
		{"ok", "OK"},
		
		{"success", "Sucesso"},
		{"error", "Erro"},
		{"loadNetException", "Erro ao carregar rede"},
		{"sampleSizeException", "O número de casos deve ser um inteiro positivo"},
		{"saveException", "Erro ao salvar arquivo com amostragem dos estados"},
		{"saveSuccess", "Arquivo com amostragem dos estados salvo com sucesso"},

		{"selectFile", "Você deve selecionar um arquivo para amostragem "},
		{"openFile", "Abrir arquivo de rede para amostragem"},
		
	};
}