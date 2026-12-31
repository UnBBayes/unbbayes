package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.util.ListResourceBundle;

/** What {@link ConditionNotAnsweredException} and {@link OntologyObservations} say. {0}: context node, {1}: MFrag, {2}: condition, {3}: the values, the variable or the error. */
public class ConditionResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"NOT_SUPPORTED", "The question was not answered, because this knowledge base cannot check the condition {2} (context node {0}, MFrag {1}). It can check a yes-or-no node, a comparison with = between a variable, a state or an entity and one other variable or node, and \u00AC in front of these. Write the condition with these, for example as several context nodes, or use another knowledge base."},
			{"NO_ENTITY", "The question was not answered, because the type of the variable {3} in the condition {2} has no entity in this model (context node {0}, MFrag {1}). Choose another type for the variable."},
			{"NOT_KNOWN_DIFFERENT", "The question was not answered, because the ontology does not say whether {3} are different, and the condition {2} needs it (context node {0}, MFrag {1}). Declare them as different individuals in the ontology."},
			{"AND_MORE", "and {0} more"},
			{"STILL_COUNTS", "Removed observations are back in the model, because the ontology still states them: {0}. They are in a file that it imports, or they follow from other facts. Ask or save again to go on with them, or change the ontology."},
			{"STILL_STATED_OF_REMOVED", "The ontology still states removed observations with entities that are no longer in the model: {0}. They are in a file that it imports, or they follow from other facts, so they may still count. Ask or save again to go on, or change the ontology."},
			{"OLD_VALUE_STILL_STATED", "The ontology still states the old values of changed observations: {0}. They are in a file that it imports, or they follow from other facts. Change the ontology, or go back to the old values."},
			{"INDIVIDUAL_IMPORTED", "An imported ontology states {0}, so it can''t be renamed or deleted here. Change it in that ontology, or undo the change."},
			{"INDIVIDUAL_NAME_TAKEN", "The ontology already has something called {0}. Choose another name."},
			{"QUERY_FAILED", "The question was not answered, because the condition {2} could not be checked (context node {0}, MFrag {1}): {3}"},
		};
	}
}
