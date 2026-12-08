package unbbayes.web.rest;

import org.springframework.http.HttpStatus;

/** An error answer: an HTTP status and its {@link ApiError} body. */
public class ApiException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final HttpStatus status;
	private final transient ApiError error;

	public ApiException(HttpStatus status, String code, String message, String hint) {
		super(code + ": " + message);
		this.status = status;
		this.error = new ApiError(code, message, hint);
	}

	/** An error from the action layer or the network service, with the status its code maps to. */
	public static ApiException of(String code, String message, String hint) {
		return new ApiException(ErrorCodes.status(code), code, message, hint);
	}

	public HttpStatus getStatus() {
		return status;
	}

	public ApiError getError() {
		return error;
	}
}
