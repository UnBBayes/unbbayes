package unbbayes.web.network;

/**
 * A safety limit was reached (issue #1263): too many networks, too much stored, creating too fast. The REST layer
 * answers it with the status of its {@link #getCode() code} and a body of code, message and hint.
 */
public class LimitExceededException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final String code;
	private final String hint;
	private final long retryAfterMs;
	private final GuestLimit guestLimit;

	public LimitExceededException(String code, String message, String hint) {
		this(code, message, hint, 0);
	}

	/** @param retryAfterMs how long until trying again can work; 0 when waiting does not help */
	public LimitExceededException(String code, String message, String hint, long retryAfterMs) {
		this(code, message, hint, retryAfterMs, null);
	}

	private LimitExceededException(String code, String message, String hint, long retryAfterMs, GuestLimit guestLimit) {
		super(message);
		this.code = code;
		this.hint = hint;
		this.retryAfterMs = retryAfterMs;
		this.guestLimit = guestLimit;
	}

	/** A guest's limit, which signing in lifts (#1348). */
	static LimitExceededException forGuest(GuestLimit limit, String message, String hint) {
		return new LimitExceededException(NetworkService.LOGIN_REQUIRED, message, hint, 0, limit);
	}

	/** The guest limit that was reached (#1348); null for anything else. */
	public GuestLimit getGuestLimit() {
		return guestLimit;
	}

	/** How long until trying again can work, in ms; 0 when waiting does not help. */
	public long getRetryAfterMs() {
		return retryAfterMs;
	}

	/** One of {@link NetworkService#NETWORK_LIMIT}, {@link NetworkService#STORAGE_LIMIT} and {@link NetworkService#RATE_LIMITED}. */
	public String getCode() {
		return code;
	}

	/** What to do about it. */
	public String getHint() {
		return hint;
	}
}
