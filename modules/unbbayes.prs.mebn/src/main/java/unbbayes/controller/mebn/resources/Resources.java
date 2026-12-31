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

		/* A second finding for the same entities (#3873); the new editor says the same */
		{"findingAlready", "{0} already has the value {1}. Remove it first."},
		{"findingAlreadyAlone", "It already has the value {0}. Remove it first."},
		{"findingUncertain", "{0} already has uncertain evidence. Remove it first."},
		{"findingUncertainAlone", "It already has uncertain evidence. Remove it first."},
		{"findingUncertainValue", "uncertain evidence"},
		/* {0} is a node with its entities, {1} the value that counts, {2} the other one */
		{"findingLeftOut", "{0} has more than one value. This one counts: {1}. This one was left out: {2}."},
		{"findingsLeftOutMore", "... and {0} more."},
		{"findingsTwoValuesNotLoaded", "{0}: the file has two values for it, so it wasn''t loaded."},
		{"findingsLineNotLoaded", "Line {0}: {1} wasn''t loaded."},
		{"findingsStopMakingSense", "{0} couldn''t be read: it stops making sense at line {1}. Nothing was loaded."},
		{"loadedButLeftOut", "The file was loaded, but not all of its findings."},
		{"nameCantBeAsked", "{0}: loaded, but a question that reaches it fails. Give it another name."},
		{"nameNotLoaded", "{0}: the knowledge base can''t store this name, so it and its findings weren''t loaded."},
		{"sharedEntityName", "{0} is the name of an entity of {1} and of one of {2}. Two entities can''t have instances with the same name: rename one of them."},
		{"variableNotLoaded", "Line {0}, {1}: a name that starts with ? is a variable, so the line wasn''t loaded."},

		/* Exceptions MEBN */
		{"withoutMFrag", "No MFrag found"}, 
		
	};
}
