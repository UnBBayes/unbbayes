package unbbayes.prs.mebn.exception;

import unbbayes.prs.mebn.RandomVariableFinding;

/** A node has one value for the same entities, so a second one is refused (#3873). The message is for the user. */
public class SecondFindingException extends IllegalArgumentException {

	private static final long serialVersionUID = 1L;

	private final transient RandomVariableFinding first;

	/**
	 * @param message what to say to the user
	 * @param first   the finding that the node has, which stays
	 */
	public SecondFindingException(String message, RandomVariableFinding first) {
		super(message);
		this.first = first;
	}

	/** @return the finding that the node has */
	public RandomVariableFinding getFirst() {
		return first;
	}
}
