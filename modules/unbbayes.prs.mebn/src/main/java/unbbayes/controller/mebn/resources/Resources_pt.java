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

		/* Exceptions MEBN */
		{"withoutMFrag", "Nenhuma MFrag encontrada"}, 
		
	};

}
