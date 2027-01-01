package unbbayes.prs.mebn.kb;

import unbbayes.prs.mebn.ContextNode;

/**
 * An exception of a knowledge base that says more than its message, for a window that can show it in parts and with a link (#5024).
 * All words are in the language of the program.
 */
public interface ExplainedProblem {

	/** @return what is wrong, in one sentence */
	String getHeadline();

	/** @return what follows the headline */
	String getExplanation();

	/** @return the context node whose condition is the problem, or null */
	default ContextNode getCondition() {
		return null;
	}

	/** @return what the user can do about it, or null */
	default String getHelp() {
		return null;
	}

	/** @return the words of a link to the options of the knowledge base, or null if they don't help */
	default String getOptionsLink() {
		return null;
	}

	/** @return the name of the field of those options that the link goes to, or null */
	default String getOptionsField() {
		return null;
	}
}
