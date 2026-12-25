package unbbayes.gui.mebn.plugin;

import java.util.List;

import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * What a plug-in's knowledge base says about itself in the MEBN 2.0 editor (extension point
 * <code>EditorKnowledgeBaseSection</code>): the words on the <i>Knowledge base</i> button, and lines at the top of its menu. For a
 * triplestore: whether it is connected, and the repository's address. It is read each time the button or the menu is
 * shown, so it must answer at once. The class needs a public constructor without parameters.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface KnowledgeBaseSection {

	/** @return whether this section is for the knowledge base that is in use */
	boolean isFor(KnowledgeBase knowledgeBase);

	/** @return the button's words, such as "Triplestore: connected" */
	String getTitle(KnowledgeBase knowledgeBase);

	/** @return the lines in the menu; empty for none */
	List<String> getDetails(KnowledgeBase knowledgeBase);

	/**
	 * @return whether the menu has what is loaded and the items that load and save evidence; false for a knowledge base that doesn't
	 *         support them, such as a triplestore, whose own tools do that. The item that clears what was added in the editor stays.
	 */
	default boolean canLoadAndSave(KnowledgeBase knowledgeBase) {
		return true;
	}
}
