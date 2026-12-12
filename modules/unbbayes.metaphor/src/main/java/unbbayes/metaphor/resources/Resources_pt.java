package unbbayes.metaphor.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes medical metaphor package. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 01/29/2010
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
		{"frameTitle","Metáfora Médica"},
		{"tabEvidenceEntry","Entrada de evidências"},
		{"tabReport","Laudo"},
		{"tabWhyNot","Por que não?"},
		{"currentVariable","Características da Variável Atual"},
		{"evidences","Evidências"},
		{"statusTitle","Status"},
		{"welcome","Bem-vindo"},
		{"fileOpened","Arquivo aberto com sucesso"},
		{"fileFilter","Redes (*.net) ou XML-BIF (*.xml)"},
		{"openTip","Abrir uma rede"},
		{"saveTip","Salvar a rede"},
		{"diagnosticTip","Mostrar o laudo do diagnóstico"},
		{"likelyList","Prováveis Diagnósticos:"},
		{"unlikelyList","Diagnósticos Não Prováveis:"},
		{"diagnosisDescription","Descrição do Diagnóstico:"},
		{"triggerPhrase","(Frase Trigger)"},
		{"essentialPhrase","(Frase Essencial)"},
		{"complementaryPhrase","(Frase Complementar)"},
		{"exclusionPhrase","(Frase Excludente)"},
		{"saveFile","Armazenar Metáfora"},
		{"supportedFileDescription","Metáfora Médica (.net, .xml)"},
		{"moduleName","Metáfora Médica"},
		{"propagationError","Não foi possível propagar os achados: {0}"},
	};
}