package unbbayes.io.mebn.prowl2.owlapi;

import java.util.ListResourceBundle;

/** The texts of {@link ReadingWarnings}. In a {@link java.text.MessageFormat}, '' is one apostrophe. */
public class ReadingWarningsResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{ReadingWarnings.NO_PARENT, "The type {0} was read without the type above it, {1}."},
			{ReadingWarnings.SAME_TYPE, "The file makes these types one and the same, for example by putting each below the other: {0}. They were read as separate types, without the links between them, and a saved copy can lack these links. Keep the original file."},
			{ReadingWarnings.DECISION_NODES, "This model has decision or utility nodes: {0}. They were read as ordinary nodes, so don''t trust the answers. To use the decisions, install the MEDG plug-in and open the file with PR-OWL 2 Decision."},
			{ReadingWarnings.SEVERAL_NAMES, "In the ontology, these names are the same individual: {0}. Each name was read as an entity of its own, and an observation may count for only one of them, so the answers about them can differ. To avoid this, use one name for each individual in the ontology."},
			{ReadingWarnings.FACTS_NOT_USED, "Questions can miss facts about {0}. A fact isn''t used if it only follows from a rule in the ontology: a class defined by a condition, two equivalent classes, a property below another, a transitive property or a chain of properties. If a question needs such a fact, state it in the ontology."},
			{"note.FactsNotUsed", "Questions can miss facts about {0}: those that only follow from a rule in the ontology. If a question needs such a fact, state it in the ontology."},
			{ReadingWarnings.INCOMPLETE_CONDITION, "A part of the condition {0} in {1} is missing in the file: {2}. Enter it again before you ask a question."},
			{ReadingWarnings.UBF_INCOMPLETE, "{0} is incomplete: it ends too early. The rest of the model comes from {1}.\nWhere nodes are drawn, their colors, and the order of entities such as time steps may be missing.\nIf you have another copy of {0}, open that one. If you save this model over it, what is missing stays lost."},
			{ReadingWarnings.ORDER_INCOMPLETE, "These entities of {0} have no place in the order: {1}.\nThe file is damaged, or an earlier version of UnBBayes left them out. They are in the model, after the others.\nPut all of {0} in the right order and save the model. Until then, a question that needs the order can''t be answered."},
			{ReadingWarnings.STATE_LOST, "The state {0} of the node {1} could not be read. {1} is open without it, so its table may not fit its states. Don''t save the model over the original file."},
			{"noteHeading", "Missing in the file"},
			{"noteHeading.look", "To look at"},
			{"noteDetails", "Details"},
			{"knowledgeBaseThisOntology", "Knowledge base: this ontology"},
			{"knowledgeBaseSaveQuestion", "Replace {0}?\nThe evidence goes into the model's ontology, which is in this file.\nThe file as it is now isn't kept."},
			{"noteOrder", "Put them in order"},
			{"note.TypeWithoutParent", "{0} was read without the type above it."},
			{"note.TypesReadWithoutTheirLinks", "{0} were read as separate types. Don''t save the model over the original file."},
			{"note.DecisionNodesReadAsOrdinary", "{0} were read as ordinary nodes, so don''t trust the answers. The MEDG plug-in reads them."},
			{"note.UbfIncomplete", "The .ubf file ends too early. The places and colors of nodes and the order of time steps may be missing. The rest comes from {1}. If you have another copy of {0}, open that one. Don''t save the model over the original file."},
			{"note.IndividualWithSeveralNames", "The ontology says {0}, but each name was read as an entity of its own. An observation may count for only one of them."},
			{"note.UbfOrderIncomplete", "{1} have no place in the order."},
			{"note.StateLost", "The state {0} of {1} couldn''t be read, so its table may not fit. Don''t save the model over the original file."},
			{"noteOrder.one", "Put it in order"},
			{"note.UbfOrderIncomplete.one", "{1} has no place in the order."},
			{"note.DecisionNodesReadAsOrdinary.one", "{0} was read as an ordinary node, so don''t trust the answers. The MEDG plug-in reads it."},
			{ReadingWarnings.NAMES_MORE, "{0} and {1} more"},
			{OtherFormatException.IS_RL, "{0} wasn''t opened. It is a PR-OWL 2 RL model, not an ordinary PR-OWL 2 one.\nOpen it again and choose \"UnBBayes File with PR-OWL 2 RL\".\nIf UnBBayes doesn''t offer that format, install the PR-OWL 2 RL plug-in."},
			{Conditions.NOT_SAVED, "The model was not saved, because a PR-OWL 2 file would lose a part of these conditions:{0}"},
			{Conditions.OLD_FILE, "The old file is as it was."},
			{Conditions.REPAIR, "Complete these conditions or write them another way, and save again."},
			{Conditions.KEPT_BY_UBF, "To keep them as they are, save the model with the extension .ubf and, if UnBBayes asks, choose \"UnBBayes File\"."},
			{Conditions.LINE, "\u2022 {0} in {1}: {2}"},
			{Conditions.MORE, "\u2022 and {0} more"},
			{Conditions.NOT_CHECKED, "The model was not saved, because UnBBayes could not read its conditions back from what it would write: {0}."},
			{FormulaCheck.DELETED_NODE, "The model was not saved, because a formula names something that was deleted. MFrag: {0}. Context node: {1}. Deleted: {2}. Change the formula or delete the context node, and save again. The files saved before are as they were."},
			{KeepOldFile.NOT_REPLACED, "The model was not saved: {0} is in use by another program or cannot be replaced. Close it there and save again. The old files are as they were."},
			{KeepOldFile.NOT_WRITTEN, "The model was not saved: {0} could not be written. The system says: {1}. Fix this and save again, or save somewhere else. The old files are as they were."},
			{KeepOldFile.NOT_WRITTEN_NO_REASON, "The model was not saved: {0} could not be written. Free some space or check the drive, and save again, or save somewhere else. The old files are as they were."},
			{KeepOldFile.KEPT, "The model was not saved, and the old file {0} could not be put back in its place. It is safe here: {1}. Copy it from there."},
		};
	}
}
