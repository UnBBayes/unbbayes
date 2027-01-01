package unbbayes.gui.mebn.plugin.ontology.resources;

import java.util.ListResourceBundle;

/** The English words of the tabs of a model in an ontology in the MEBN 2.0 editor. */
public class Resources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
				{"owlProperties", "OWL properties"},
				{"filterProperties", "Filter {0} properties"},
				{"filterOneProperty", "Filter 1 property"},
				{"dragProperty", "Drag one or more to the MFrag to make a node for each."},
				{"showProwlItself", "Show PR-OWL''s own ({0})"},
				{"hasNode", "has a node"},
				{"objectProperty", "Object property"},
				{"dataProperty", "Data property"},
				{"otherProperty", "Another kind of property"},
				// after a drop
				{"nodeAdded", "1 node added to {0}."},
				{"nodesAdded", "{0} nodes added to {1}."},
				{"oneWasnt", "1 wasn't."},
				{"othersWerent", "{0} weren''t."},
				{"oneNotAdded", "{0} wasn''t added."},
				{"noneAdded", "None of the {0} nodes was added."},
				{"someAdded", "{0} of the {1} nodes was added."},
				{"severalAdded", "{0} of the {1} nodes were added."},
				{"nameInMFrag", "{0} wasn''t: there is already a node with this name, in {1}."},
				{"nameInMFragAlone", "There is already a node with this name, in {0}."},
				{"otherReason", "{0} wasn''t. Details: {1}"},
				{"otherReasonAlone", "Details: {0}"},
				{"moreProblems", "And {0} more weren''t."},
				// the table
				{"nodesTitle", "Which property holds the facts of each node?"},
				{"nodesHint", "The facts of a property become observations of the node linked to it."},
				{"node", "Node"},
				{"owlProperty", "OWL property"},
				{"arguments", "Its arguments in the property"},
				{"isSubject", "{0} is the subject"},
				{"isObject", "{0} is the object"},
				{"argumentProperty", "{0}: {1}"},
				{"useSuggestion", "Use it"},
				{"matchArguments", "Match the arguments\u2026"},
				{"suggestion", "Suggested: {0} is the subject"},
				{"suggestionExample", "For example, in the ontology: {0} has {1}"},
				{"factsNotRead", "Facts of this shape aren\u0027t read yet: no argument is the subject."},
				{"notSaid", "Not said"},
				{"noArguments", "No arguments yet"},
				{"none", "None"},
				{"chooseProperty", "Choose a property\u2026"},
				{"matchArguments", "Match the arguments\u2026"},
				{"change", "Change\u2026"},
				{"noProperty", "None"},
				{"selectProperty", "Select one or more to make a node for each."},
				{"makeNode", "Make a node from a property\u2026"},
				{"inWhichMFrag", "In which MFrag?"},
				{"removeLink", "Remove the link"},
				{"removeLinkQuestion", "Remove the link between {0} and the property {1}? How its arguments fit is removed too. This can''t be undone."},
				{"cancel", "Cancel"},
				// Imports
				{"importsTitle", "Imported ontologies"},
				{"importsHint", "This model can use what is in the ontologies it imports."},
				{"importFile", "Import a file\u2026"},
				{"importAddress", "Import from an address\u2026"},
				{"importAddressQuestion", "Address of the ontology, such as http://example.org/vehicles.owl:"},
				{"removeImport", "Remove the import"},
				{"removeImportQuestion", "Remove the import of {0}? This model can''t use what is in it any more. To get it back, import it again."},
				{"notAnAddress", "{0} isn''t an address."},
				{"importFailed", "{0} wasn''t imported. It couldn''t be read as an ontology. Details: {1}"},
				{"importElsewhere", "{0} wasn''t imported. Put the file in the model''s folder, {1}, and import it from there. Otherwise the saved model can''t be opened again."},
				{"importNotSavedYet", "{0} wasn''t imported. Save the model first, put the file in the same folder, and import it from there. Otherwise the saved model can''t be opened again."},
				{"importWithoutAddress", "{0} wasn''t imported. The ontology in it has no address (IRI), so the model can''t refer to it."},
				{"oneNode", "1 node"},
				{"manyNodes", "{0} nodes"},
				{"nodesCount", "{0}."},
				{"nodesToLookAt", "{0}, {1} to look at."},
		};
	}
}
