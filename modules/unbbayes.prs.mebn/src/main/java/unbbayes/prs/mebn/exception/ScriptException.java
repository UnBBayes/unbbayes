package unbbayes.prs.mebn.exception;

/** The script of a node gives no table; the message says where and why, in the user's language. */
public class ScriptException extends MEBNException {

	private static final long serialVersionUID = 1L;

	public ScriptException(String message) {
		super(message);
	}
}
