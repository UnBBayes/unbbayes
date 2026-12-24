package unbbayes.gui.mebn.editor.extension;

import javax.swing.JComponent;

import unbbayes.prs.Node;

/**
 * What the inspector of the MEBN 2.0 editor shows, under the name, for a type of node (extension point
 * <code>EditorInspectorPanel</code>, whose <code>nodeClass</code> says which type). The class needs a public constructor
 * without parameters.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface InspectorPanel {

	/**
	 * Makes the panel for a node, each time one is selected. The panel stays while the node is selected, also when the
	 * model changes: use a {@link EditorContextListener} to bring it up to date, and take it away when the panel goes
	 * ({@link JComponent#removeNotify()}).
	 */
	JComponent create(EditorContext context, Node node);
}
