package unbbayes.gui.mebn.plugin;

import javax.swing.JComponent;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * A tab that a plug-in adds to the MEBN 2.0 editor: above it (extension point <code>EditorTab</code>), where the tab
 * takes the place of the whole editor while it is chosen, or in its side bar (<code>EditorSideBarTab</code>). The class
 * needs a public constructor without parameters; each editor makes its own object.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface EditorPanel {

	/**
	 * Says whether the tab is of use for a model, such as only for one that is stored in an ontology. The editor asks when it
	 * opens the model and when the user reloads the plug-ins; a tab that isn't for the model isn't
	 * there. If this throws, the tab isn't there either.
	 *
	 * @param model the model that the editor shows
	 * @return true, unless the tab says otherwise
	 */
	default boolean isFor(MultiEntityBayesianNetwork model) {
		return true;
	}

	/**
	 * Makes the tab's content, once for each editor, the first time the user chooses the tab.
	 *
	 * @param context the editor the tab is in
	 */
	JComponent create(EditorContext context);
}
