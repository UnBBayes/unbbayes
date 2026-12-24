package unbbayes.controller.mebn.resources;

import java.util.ArrayList;

import unbbayes.controller.resources.ControllerResources_pt;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.controller. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/13/2010
 */
public class Resources_pt extends ControllerResources_pt {

	/** 
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		ArrayList<Object[]> list = new ArrayList<Object[]>();
		for (Object[] objects : super.getContents()) {
			list.add(objects);
		}
		for (Object[] objects2 : this.contents) {
			list.add(objects2);
		}
		return list.toArray(new Object[0][0]);
	}
 
	/**
	 * The particular resources for this class
	 */
	static final Object[][] contents =
	{	
		
		/* The engine's lock (#2959): {0} is one of the holders below, or a plug-in's name */
		{"engineBusy", "O motor MEBN est\u00e1 ocupado com {0}. Tente de novo quando terminar."},
		/* {0} is the model's name */
		{"engineHolderQuery", "uma pergunta sobre {0}"},
		{"engineHolderKnowledgeBase", "a base de conhecimento de {0}"},
		{"engineHolderHeadless", "uma pergunta de um script ou plug-in"},

		/* No answer for the findings (#3185); the core's network window says the same */
		{"impossibleFindings", "Estas evid\u00eancias n\u00e3o podem ser todas verdadeiras: juntas, elas t\u00eam probabilidade 0 neste modelo. Remova ou mude uma delas."},
		{"tooImprobableFindings", "Estas evid\u00eancias s\u00e3o t\u00e3o improv\u00e1veis juntas que o UnBBayes n\u00e3o consegue calcular uma resposta. Remova ou mude algumas delas."},
		{"numbersWithoutFindings", "At\u00e9 l\u00e1, os outros n\u00f3s mostram suas probabilidades sem nenhuma evid\u00eancia."},
		{"statusWithoutFindings", "Sem resposta para estas evid\u00eancias. Os n\u00fameros mostrados n\u00e3o as incluem."},

		/* Exceptions MEBN */
		{"withoutMFrag", "Nenhuma MFrag encontrada"}, 
		
	};

}
