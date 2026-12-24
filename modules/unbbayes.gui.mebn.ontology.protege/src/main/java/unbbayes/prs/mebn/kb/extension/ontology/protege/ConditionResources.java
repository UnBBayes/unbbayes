package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ListResourceBundle;

/** What {@link ConditionNotAnsweredException} says. {0}: context node, {1}: MFrag, {2}: condition, {3}: the values or the error. */
public class ConditionResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"NOT_SUPPORTED", "The question was not answered, because this knowledge base cannot check the condition {2} (context node {0}, MFrag {1}). It can check a yes-or-no node, a comparison with = between a variable, a state or an entity and one other variable or node, and \u00AC in front of these. Write the condition with these, for example as several context nodes, or use another knowledge base."},
			{"NOT_KNOWN_DIFFERENT", "The question was not answered, because the ontology does not say whether {3} are different, and the condition {2} needs it (context node {0}, MFrag {1}). Declare them as different individuals in the ontology."},
			{"QUERY_FAILED", "The question was not answered, because the condition {2} could not be checked (context node {0}, MFrag {1}): {3}"},
		};
	}
}
