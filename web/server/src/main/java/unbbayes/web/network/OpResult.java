package unbbayes.web.network;

import org.json.JSONObject;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionResult;

/**
 * What the service answers to an {@link Op}.
 *
 * @param status     accepted, rejected, or busy (the network's queue is full; try again)
 * @param networkId  the network
 * @param version    for an accepted edit, the version it got; otherwise the network's current
 *                   version (-1 when the network is unknown or could not be loaded)
 * @param clientOpId the op's client id, as sent
 * @param logged     true if the op is in the op log (an accepted edit)
 * @param duplicate  true if this is the stored answer to an earlier op with the same author
 *                   and client op id, which was not applied again
 * @param result     the action's result ({@link ActionResult#toJSON()}); null when the action
 *                   did not run
 * @param code       for a rejected or busy op, a stable code: an {@link ActionException} code
 *                   or one of {@link NetworkService}'s; null when accepted
 * @param message    for a rejected or busy op, what went wrong
 * @param hint       for a rejected op, how to fix it; may be null
 * @param guestLimit for an op refused because the network is a guest's, the limit it met (#1348); else null
 */
public record OpResult(Status status, String networkId, long version, String clientOpId, boolean logged,
		boolean duplicate, JSONObject result, String code, String message, String hint,
		GuestLimit guestLimit) {

	/** An answer that has nothing to do with a guest's limits. */
	public OpResult(Status status, String networkId, long version, String clientOpId, boolean logged, boolean duplicate,
			JSONObject result, String code, String message, String hint) {
		this(status, networkId, version, clientOpId, logged, duplicate, result, code, message, hint, null);
	}

	/** The three answers of the design's sequence diagram, plus busy. */
	public enum Status {
		ACCEPTED, REJECTED, BUSY
	}

	static OpResult accepted(String networkId, long version, String clientOpId, boolean logged, JSONObject result) {
		return new OpResult(Status.ACCEPTED, networkId, version, clientOpId, logged, false, result, null, null, null);
	}

	static OpResult rejected(String networkId, long version, String clientOpId, String code, String message,
			String hint) {
		return new OpResult(Status.REJECTED, networkId, version, clientOpId, false, false, null, code, message, hint);
	}

	/** A rejection by the action layer: its error's code, message and hint, and its result. */
	static OpResult rejected(String networkId, long version, String clientOpId, ActionResult result) {
		ActionException error = result.getError();
		return new OpResult(Status.REJECTED, networkId, version, clientOpId, false, false, result.toJSON(),
				error.getCode(), error.getMessage(), error.getHint());
	}

	/** A rejection that signing in lifts (#1348). */
	static OpResult rejected(String networkId, long version, String clientOpId, LimitExceededException limit) {
		return new OpResult(Status.REJECTED, networkId, version, clientOpId, false, false, null, limit.getCode(),
				limit.getMessage(), limit.getHint(), limit.getGuestLimit());
	}

	static OpResult busy(String networkId, String clientOpId, String message) {
		return new OpResult(Status.BUSY, networkId, -1, clientOpId, false, false, null, NetworkService.BUSY, message,
				"Send the op again in a moment.");
	}

	/** This answer, marked as the stored answer to a resend. */
	OpResult asDuplicate() {
		return new OpResult(status, networkId, version, clientOpId, logged, true, result, code, message, hint, guestLimit);
	}

	public boolean isAccepted() {
		return status == Status.ACCEPTED;
	}

	/** The wire form: {@code {status, networkId, version, clientOpId, logged, duplicate, result?, error?}}. */
	public JSONObject toJSON() {
		JSONObject ret = new JSONObject();
		ret.put("status", status.name().toLowerCase());
		ret.put("networkId", networkId);
		ret.put("version", version);
		ret.put("clientOpId", clientOpId == null ? JSONObject.NULL : clientOpId);
		ret.put("logged", logged);
		ret.put("duplicate", duplicate);
		if (result != null) {
			ret.put("result", result);
		}
		if (code != null) {
			ret.put("error", error());
		}
		return ret;
	}

	/** The error a client gets: {@code {code, message, hint, guestLimit?}}. */
	public JSONObject error() {
		return new JSONObject().put("code", code).put("message", message)
				.put("hint", hint == null ? JSONObject.NULL : hint)
				.put("guestLimit", guestLimit == null ? null : guestLimit.wire());
	}
}
