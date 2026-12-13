package unbbayes.web.rest;

import org.springframework.http.HttpStatus;

/** An error answer: an HTTP status and its {@link ApiError} body. */
public class ApiException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final HttpStatus status;
	private transient ApiError error;
	/** Seconds for a {@code Retry-After} header; 0 for none. */
	private long retryAfterSeconds;

	public ApiException(HttpStatus status, String code, String message, String hint) {
		super(code + ": " + message);
		this.status = status;
		this.error = new ApiError(code, message, hint);
	}

	/** An error from the action layer or the network service, with the status its code maps to. */
	public static ApiException of(String code, String message, String hint) {
		return new ApiException(ErrorCodes.status(code), code, message, hint);
	}

	/**
	 * Adds a {@code Retry-After} of this many seconds (a 429, #1263), and the same number as
	 * {@code details.retryAfterSeconds} (#1464). 0 or less adds nothing.
	 */
	public ApiException retryAfter(long seconds) {
		if (seconds > 0) {
			this.retryAfterSeconds = seconds;
			this.error = error.withDetail("retryAfterSeconds", seconds);
		}
		return this;
	}

	/** Adds one fact to the body's {@code details} (#1465). */
	public ApiException detail(String key, Object value) {
		this.error = error.withDetail(key, value);
		return this;
	}

	/** Names the action that failed, in the body's {@code action} field (#1464). */
	public ApiException action(String name) {
		if (name != null && error.action() == null) {
			this.error = error.withAction(name);
		}
		return this;
	}

	public long getRetryAfterSeconds() {
		return retryAfterSeconds;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public ApiError getError() {
		return error;
	}
}
