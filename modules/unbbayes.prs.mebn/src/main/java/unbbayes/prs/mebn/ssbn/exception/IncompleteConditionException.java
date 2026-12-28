package unbbayes.prs.mebn.ssbn.exception;

/**
 * A question needs a condition (formula of a context node) in which something is missing, so it has no answer (#3545). The message
 * is for the user: it names the MFrag and the context node.
 */
public class IncompleteConditionException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	public IncompleteConditionException(String message) {
		super(message);
	}
}
