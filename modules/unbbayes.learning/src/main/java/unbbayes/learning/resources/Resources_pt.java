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
		{"dataSetLoadErrorTitle","Aprendizagem: erro no conjunto de dados"},
		{"dataSetNoVariables","A primeira linha não tem nomes de variáveis."},
		{"dataSetLineError","Linha {0}: {1}"},
	};

}
