package unbbayes.web.network;

/**
 * A safety limit was reached (issue #1263): too many networks, too much stored. The REST layer
 * answers it with the status of its {@link #getCode() code} and a body of code, message and hint.
 */
public class LimitExceededException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final String code;
	private final String hint;

	public LimitExceededException(String code, String message, String hint) {
		super(message);
		this.code = code;
		this.hint = hint;
	}

	/** One of {@link NetworkService#NETWORK_LIMIT} and {@link NetworkService#STORAGE_LIMIT}. */
	public String getCode() {
		return code;
	}

	/** What to do about it. */
	public String getHint() {
		return hint;
	}
}
