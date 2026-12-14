package unbbayes.web.rest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import unbbayes.actions.ActionException;

/** Turns every error of the REST API into an {@link ApiError} body with a matching status. */
@RestControllerAdvice(basePackageClasses = RestErrorHandler.class)
public class RestErrorHandler {

	private static final Logger LOG = LoggerFactory.getLogger(RestErrorHandler.class);

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ApiError> api(ApiException e) {
		// a 503 (busy, closed, not_committed) always says when to try again (ADR #1315 section 3, #1464)
		if (e.getStatus() == HttpStatus.SERVICE_UNAVAILABLE && e.getRetryAfterSeconds() <= 0) {
			e.retryAfter(ErrorCodes.BUSY_RETRY_SECONDS);
		}
		ResponseEntity.BodyBuilder answer = ResponseEntity.status(e.getStatus());
		if (e.getRetryAfterSeconds() > 0) {
			answer.header("Retry-After", Long.toString(e.getRetryAfterSeconds()));
		}
		return answer.body(e.getError());
	}

	@ExceptionHandler({ MissingServletRequestParameterException.class, MissingServletRequestPartException.class,
			MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class })
	public ResponseEntity<ApiError> badRequest(Exception e) {
		// a body with no Content-Length that grew past the limit (LimitsFilter, #1263)
		for (Throwable cause = e; cause != null; cause = cause.getCause()) {
			if (cause instanceof MaxUploadSizeExceededException tooLarge) {
				return tooLarge(tooLarge);
			}
		}
		return ResponseEntity.badRequest()
				.body(new ApiError(ActionException.INVALID_ARGUMENTS, e.getMessage(), null));
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiError> tooLarge(MaxUploadSizeExceededException e) {
		return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(new ApiError(ActionException.TOO_LARGE,
				"the file is larger than this server accepts", "Upload a smaller network."));
	}

	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<ApiError> internal(RuntimeException e) {
		LOG.error("REST request failed", e);
		return ResponseEntity.internalServerError()
				.body(new ApiError(ActionException.INTERNAL, "the server could not answer", null));
	}
}
