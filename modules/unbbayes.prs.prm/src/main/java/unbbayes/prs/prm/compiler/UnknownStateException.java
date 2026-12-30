package unbbayes.prs.prm.compiler;

/** An observed value is not one of its attribute's states, so there are no numbers to show (#4667). */
public class UnknownStateException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	/**
	 * @param message : what to tell the user, one line for each such value
	 */
	public UnknownStateException(String message) {
		super(message);
	}
}
