package unbbayes.actions.resources;

import java.util.ListResourceBundle;

/**
 * Names of the undo steps that actions record, as the Edit menu shows them ("Undo Add Node")
 * (issue #486).
 */
public class ActionResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return contents;
	}

	private static final Object[][] contents = {
		{"addNodeEdit", "Add Node"},
		{"removeNodeEdit", "Delete Node"},
		{"renameNodeEdit", "Rename Node"},
		{"setStatesEdit", "Edit States"},
		{"addEdgeEdit", "Add Arc"},
		{"removeEdgeEdit", "Delete Arc"},
		{"moveNodeEdit", "Move Node"},
		{"layoutNetworkEdit", "Arrange Network"},
		{"explanationEdit", "Node Explanation"},
		{"hierarchyEdit", "Hierarchy"},
		{"nodeColorEdit", "Node Color"},
		{"networkNameEdit", "Network Name"},
		{"setTableEdit", "Edit Table"},
		{"batchEdit", "Assistant"},
		{"createNetworkEdit", "Create Network"},
	};
}
