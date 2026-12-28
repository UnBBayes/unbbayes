package unbbayes.web.rest;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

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
	/** An {@code If-Match} version that is no longer the network's (REST v1, #1464). */
	public static final String STALE_VERSION = NetworkService.STALE_VERSION;
	/** An Idempotency-Key reused for a different call (#1465). */
	public static final String IDEMPOTENCY_KEY_REUSED = NetworkService.IDEMPOTENCY_KEY_REUSED;
	/** A GET whose URL (its {@code args}) is longer than the server reads; use the POST form (#1464). */
	public static final String URI_TOO_LONG = "uri_too_long";
	/** No share link that works has this id or this token (#1349): revoked, over, or never made. */
	public static final String UNKNOWN_LINK = "unknown_link";
	/** This network has no such member (#1349). */
	public static final String UNKNOWN_MEMBER = "unknown_member";
	/** An access token that is wrong, expired or revoked (#1352). */
	public static final String UNAUTHENTICATED = "unauthenticated";
	/** A batch with more calls than the server runs at once (#1464). */
	public static final String BATCH_TOO_LONG = "batch_too_long";
	/** A read's {@code args} not in canonical form, so it could not share a cache entry (#1464). */
	public static final String NON_CANONICAL_ARGS = "non_canonical_args";

	/** Seconds a 503 asks a client to wait when nothing better is known (ADR #1315 section 3). */
	public static final long BUSY_RETRY_SECONDS = 1;

	/**
	 * Every code the REST API answers with: the action layer's, the network service's and these. The
	 * OpenAPI document publishes it as the enum of {@code ApiError.code}; ErrorCodesDocTest checks the
	 * ADR's status table against {@link #status(String)} for each of them.
	 */
	public static final Set<String> CODES = Collections.unmodifiableSet(new TreeSet<>(List.of(
			ActionException.INVALID_ARGUMENTS, ActionException.UNKNOWN_ACTION, ActionException.NO_NETWORK,
			ActionException.UNKNOWN_NODE, ActionException.UNKNOWN_STATE, ActionException.DUPLICATE_NAME,
			ActionException.ARC_EXISTS, ActionException.UNKNOWN_ARC, ActionException.WOULD_CREATE_CYCLE,
			ActionException.UNSUPPORTED_NODE, ActionException.INVALID_TABLE, ActionException.INVALID_EVIDENCE,
			ActionException.IMPOSSIBLE_EVIDENCE, ActionException.COMPILE_FAILED, ActionException.TOO_LARGE,
			ActionException.IO_ERROR, ActionException.UNSUPPORTED_FORMAT, ActionException.PATH_NOT_ALLOWED,
			ActionException.NOTHING_TO_UNDO, ActionException.UNKNOWN_DATA, ActionException.INTERNAL,
			// the bounds action's refusals (#2589, #2838): 422, like impossible_evidence
			ActionException.BOUNDS_REFUSED, ActionException.BOUNDS_FINDING_NOT_HARD, ActionException.BOUNDS_FINDING_STALE,
			NetworkService.BUSY, NetworkService.UNKNOWN_NETWORK, NetworkService.INVALID_OP, NetworkService.NOT_ALLOWED,
			NetworkService.NOT_COMMITTED, NetworkService.LOAD_FAILED, NetworkService.CLOSED,
			NetworkService.NETWORK_LIMIT, NetworkService.RATE_LIMITED, NetworkService.DELETES_DISABLED,
			NetworkService.DELETED_NETWORK, NetworkService.NOT_OWNER, NetworkService.EXAMPLE_COPY,
			NetworkService.NOT_DELETED, NetworkService.OP_LIMIT, NetworkService.STORAGE_LIMIT,
			NetworkService.LOGIN_REQUIRED, NetworkService.FORBIDDEN_ROLE,
			TIMEOUT, STALE_VERSION, IDEMPOTENCY_KEY_REUSED, URI_TOO_LONG, BATCH_TOO_LONG, NON_CANONICAL_ARGS, UNKNOWN_LINK,
			UNKNOWN_MEMBER, UNAUTHENTICATED)));

	private ErrorCodes() {
	}

	/**
	 * Whether a code is about the network or the server (unknown, deleted, busy, a limit) rather than an
	 * action's own failure, so the error names no action (#1464).
	 */
	public static boolean isAboutTheNetwork(String code) {
		return code == null || Set.of(UNKNOWN_NETWORK, BUSY, TIMEOUT, NetworkService.CLOSED, NetworkService.NOT_COMMITTED,
				NetworkService.LOAD_FAILED, NetworkService.DELETED_NETWORK, NetworkService.RATE_LIMITED,
				NetworkService.NETWORK_LIMIT, NetworkService.STORAGE_LIMIT, NetworkService.OP_LIMIT).contains(code);
	}

	/** The status for an error code; 400 for a code it does not know, since most are bad requests. */
	public static HttpStatus status(String code) {
		if (code == null) {
			return HttpStatus.INTERNAL_SERVER_ERROR;
		}
		switch (code) {
		case UNKNOWN_NETWORK:
		case UNKNOWN_LINK:
		case UNKNOWN_MEMBER:
			return HttpStatus.NOT_FOUND;
		case BUSY:
		case NetworkService.CLOSED:
		case NetworkService.NOT_COMMITTED:
			return HttpStatus.SERVICE_UNAVAILABLE;
		case TIMEOUT:
			return HttpStatus.GATEWAY_TIMEOUT;
		case STALE_VERSION:
			return HttpStatus.PRECONDITION_FAILED;
		case URI_TOO_LONG:
			return HttpStatus.URI_TOO_LONG;
		case NetworkService.NETWORK_LIMIT:
		case NetworkService.STORAGE_LIMIT:
		case NetworkService.OP_LIMIT:
			return HttpStatus.INSUFFICIENT_STORAGE;
		case NetworkService.RATE_LIMITED:
			return HttpStatus.TOO_MANY_REQUESTS;
		case UNAUTHENTICATED:
			// with WWW-Authenticate: Bearer, see CallerFilter
			return HttpStatus.UNAUTHORIZED;
		case NetworkService.LOGIN_REQUIRED:
			// no WWW-Authenticate: it is a limit that signing in lifts, not a challenge (login ADR section 4)
			return HttpStatus.UNAUTHORIZED;
		case NetworkService.FORBIDDEN_ROLE:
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
		case IDEMPOTENCY_KEY_REUSED:
		case ActionException.IMPOSSIBLE_EVIDENCE:
		case ActionException.COMPILE_FAILED:
		// the request is well formed, but the network's findings or ranges cannot give bounds (#2838)
		case ActionException.BOUNDS_REFUSED:
		case ActionException.BOUNDS_FINDING_NOT_HARD:
		case ActionException.BOUNDS_FINDING_STALE:
			return HttpStatus.UNPROCESSABLE_CONTENT;
		case ActionException.INTERNAL:
		case NetworkService.LOAD_FAILED:
			return HttpStatus.INTERNAL_SERVER_ERROR;
		default:
			return HttpStatus.BAD_REQUEST;
		}
	}
}
