package unbbayes.io.mebn;

import unbbayes.io.mebn.exceptions.IOMebnException;

/**
 * A model can't be saved because of the formula of a context node: it names something that was deleted (#3242), or PR-OWL has no way
 * to write a part of it (#3545). The message is for the user.
 */
class ConditionNotSavedException extends IOMebnException {

	private static final long serialVersionUID = 1L;

	ConditionNotSavedException(String message) {
		super(message);
	}
}
