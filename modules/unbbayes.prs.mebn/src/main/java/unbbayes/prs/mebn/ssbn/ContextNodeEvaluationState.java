package unbbayes.prs.mebn.ssbn;

/**
 * Possible states of a context node in terms of its evaluation by a
 * knowledge/instance base.
 * 
 * @author Laecio Santos
 * 
 * @version 20210625 : included {@link #EVALUATION_UNKNOWN}
 * @author Shou Matsumoto
 *
 * @see IMFragContextNodeAvaliator
 */
public enum ContextNodeEvaluationState {

	/** Evaluation OK - Context node evaluated true with all the arguments filled */
	EVALUATION_OK,

	/**
	 * Evaluation fail - Context node evaluated false with all the arguments filled
	 */
	EVALUATION_FAIL,

	/**
	 * Evaluation search - Context node result in a list of ord. variables that fill
	 * the argument
	 */
	EVALUATION_SEARCH,

	/** Not evaluated yet- Context node not evaluated yet. */
	NOT_EVALUATED_YET,

	/**
	 * Evaluation was OK, but it was neither resolved to true nor false. (this is
	 * possible when we don't assume failure as negation in open-world assumption)
	 */
	EVALUATION_UNKNOWN
}
