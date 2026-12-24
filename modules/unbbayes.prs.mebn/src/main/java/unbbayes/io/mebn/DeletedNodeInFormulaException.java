package unbbayes.io.mebn;

import unbbayes.io.mebn.exceptions.IOMebnException;

/** A model can't be saved because the formula of a context node names something that was deleted. The message is for the user. */
class DeletedNodeInFormulaException extends IOMebnException {

	private static final long serialVersionUID = 1L;

	DeletedNodeInFormulaException(String message) {
		super(message);
	}
}
