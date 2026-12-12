package unbbayes.web.network;

/** The op log refused a write, or could not be reached. */
public class OpLogException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public OpLogException(String message) {
		super(message);
	}

	public OpLogException(String message, Throwable cause) {
		super(message, cause);
	}
}
