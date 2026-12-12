package unbbayes.web.rest;

import org.springframework.http.HttpStatus;

import unbbayes.actions.ActionException;
import unbbayes.web.network.NetworkService;

/** Maps the codes of the action layer and the network service to HTTP statuses. */
public final class ErrorCodes {

	/** The network service has no network with this id. */
	public static final String UNKNOWN_NETWORK = NetworkService.UNKNOWN_NETWORK;
	/** The network's queue is full; try again shortly. */
	public static final String BUSY = NetworkService.BUSY;
	/** The network service took too long to answer. */
	public static final String TIMEOUT = "timeout";

	private ErrorCodes() {
	}

	/** The status for an error code; 400 for a code it does not know, since most are bad requests. */
	public static HttpStatus status(String code) {
		if (code == null) {
			return HttpStatus.INTERNAL_SERVER_ERROR;
		}
		switch (code) {
		case UNKNOWN_NETWORK:
			return HttpStatus.NOT_FOUND;
		case BUSY:
		case NetworkService.CLOSED:
		case NetworkService.NOT_COMMITTED:
			return HttpStatus.SERVICE_UNAVAILABLE;
		case TIMEOUT:
			return HttpStatus.GATEWAY_TIMEOUT;
		case NetworkService.NETWORK_LIMIT:
		case NetworkService.STORAGE_LIMIT:
		case NetworkService.OP_LIMIT:
			return HttpStatus.INSUFFICIENT_STORAGE;
		case NetworkService.RATE_LIMITED:
			return HttpStatus.TOO_MANY_REQUESTS;
		case NetworkService.DELETES_DISABLED:
		case NetworkService.NOT_OWNER:
		case NetworkService.EXAMPLE_COPY:
			return HttpStatus.FORBIDDEN;
		case NetworkService.DELETED_NETWORK:
			return HttpStatus.GONE;
		case NetworkService.NOT_DELETED:
			return HttpStatus.CONFLICT;
		case ActionException.TOO_LARGE:
			return HttpStatus.CONTENT_TOO_LARGE;
		case ActionException.NO_NETWORK:
			return HttpStatus.CONFLICT;
		case ActionException.IMPOSSIBLE_EVIDENCE:
		case ActionException.COMPILE_FAILED:
			return HttpStatus.UNPROCESSABLE_CONTENT;
		case ActionException.INTERNAL:
		case NetworkService.LOAD_FAILED:
			return HttpStatus.INTERNAL_SERVER_ERROR;
		default:
			return HttpStatus.BAD_REQUEST;
		}
	}
}
