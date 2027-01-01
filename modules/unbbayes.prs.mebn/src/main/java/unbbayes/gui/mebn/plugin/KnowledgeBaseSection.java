package unbbayes.gui.mebn.plugin;

import unbbayes.prs.mebn.RandomVariableFinding;
import java.util.Collections;
import java.util.Collection;
import java.util.List;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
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

	/**
	 * The knowledge base that a model is opened with, such as one that reads the facts of the model's own ontology. Asked once,
	 * when the editor has read the model; the editor then fills it, and what the user chooses in the options afterwards
	 * stays. A plug-in answers only for a model that its own reader opened.
	 *
	 * @return a new knowledge base, not yet filled; null to leave MEBN's own, as for a model without facts
	 * @throws Exception if there should be one and it can't be made: the model then opens with MEBN's own, and its page says so
	 */
	default KnowledgeBase getKnowledgeBaseFor(MultiEntityBayesianNetwork model) throws Exception {
		return null;
	}

	/**
	 * Asked after the model is saved, as only the plug-in knows what went into the model's own file.
	 *
	 * @return those of these observations that the model's file states now; none for a knowledge base that Save never writes
	 */
	default Collection<RandomVariableFinding> inModelFile(MultiEntityBayesianNetwork model,
			Collection<RandomVariableFinding> observations) {
		return Collections.emptyList();
	}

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

	/**
	 * @param usual the editor's own words for the command, in the user's language
	 * @return the name of the menu's item that loads evidence, such as without "&#8230;" where it reads no file
	 */
	default String getLoadName(KnowledgeBase knowledgeBase, String usual) {
		return usual;
	}

	/** @return the tooltip of the item that loads evidence; null for none */
	default String getLoadTooltip(KnowledgeBase knowledgeBase) {
		return null;
	}

	/**
	 * @param usual the editor's own words for the command, in the user's language
	 * @return the name of the menu's item that saves evidence, such as one that says that the model is saved with it
	 */
	default String getSaveName(KnowledgeBase knowledgeBase, String usual) {
		return usual;
	}

	/** @return the tooltip of the item that saves evidence; null for none */
	default String getSaveTooltip(KnowledgeBase knowledgeBase) {
		return null;
	}

	/**
	 * @return what to ask before evidence is saved in a knowledge base that has no file to choose, such as when that writes over
	 *         a file at once; null to ask nothing
	 */
	default String getSaveQuestion(KnowledgeBase knowledgeBase) {
		return null;
	}
}
