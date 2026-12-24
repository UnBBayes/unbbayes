package unbbayes.gui.mebn.editor.extension;

import javax.swing.JComponent;

/**
 * A tab that a plug-in adds to the MEBN 2.0 editor: above it (extension point <code>EditorTab</code>), where the tab
 * takes the place of the whole editor while it is chosen, or in its side bar (<code>EditorSideBarTab</code>). The class
 * needs a public constructor without parameters; each editor makes its own object.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface EditorPanel {

	/**
	 * Makes the tab's content, once for each editor, the first time the user chooses the tab.
	 *
	 * @param context the editor the tab is in
	 */
	JComponent create(EditorContext context);
}
