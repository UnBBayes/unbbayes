package unbbayes.controller.mebn.resources;

import java.util.ArrayList;

import unbbayes.controller.resources.ControllerResources;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.controller. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/13/2010
 */
public class Resources extends ControllerResources {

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
		{"engineBusy", "The MEBN engine is busy with {0}. Try again when it has finished."},
		/* {0} is the model's name */
		{"engineHolderQuery", "a query on {0}"},
		{"engineHolderKnowledgeBase", "the knowledge base of {0}"},
		{"engineHolderHeadless", "a question from a script or a plug-in"},

		/* No answer for the findings (#3185); the core's network window says the same */
		{"impossibleFindings", "These findings can't all be true: together they have probability 0 in this model. Remove or change one of them."},
		{"tooImprobableFindings", "These findings are so improbable together that UnBBayes can't compute an answer. Remove or change some of them."},
		{"numbersWithoutFindings", "Until then, the other nodes show their probabilities without any findings."},
		{"statusWithoutFindings", "No answer for these findings. The numbers shown don't include them."},

		/* Exceptions MEBN */
		{"withoutMFrag", "No MFrag found"}, 
		
	};
}
