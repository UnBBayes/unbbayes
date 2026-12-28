package unbbayes.web.editing;

import org.springframework.stereotype.Component;

import unbbayes.web.auth.Caller;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.limits.Limits;
import unbbayes.web.limits.RateLimiter;

/**
 * How fast one person, and one address, may work on networks (#1263, #1348, #3592). There is one for the server, asked by the
 * editor's WebSocket and by REST, so that a script with an API token shares the rate of its account's browsers (#3696).
 */
@Component
public class EditRates {

	/**
	 * It came too soon.
	 *
	 * @param waitMillis how long to wait, at least 1
	 * @param from       whose limit it is, for a message: "this account"
	 * @param perSecond  that limit
	 */
	public record TooFast(long waitMillis, String from, int perSecond) {
	}

	private final Limits limits;
	private final AccountLimits accounts;
	/** Per person, except a guest: a token bucket for each account, and each browser with a share link. */
	private final RateLimiter edits;
	/** Per address (#3592), for everybody there without an account together: a new cookie is a new person. */
	private final RateLimiter addressEdits;
	/** Per guest (#1348), besides those of their address: a new cookie is a new guest. */
	private final RateLimiter guestEdits;

	public EditRates(Limits limits, AccountLimits accounts) {
		this.limits = limits;
		this.accounts = accounts;
		this.edits = new RateLimiter(limits.editsPerSecond(), limits.editBurst());
		this.addressEdits = new RateLimiter(limits.addressEditsPerSecond(), limits.addressEditBurst());
		this.guestEdits = new RateLimiter(accounts.guest().editsPerSecond(), accounts.guest().editBurst());
	}

	/** {@link #take(Caller.Kind, String, String)} for a request, whose caller has not become a link's holder. */
	public TooFast take(Caller caller, String address) {
		return take(caller.kind(), OpenEditors.personOf(caller), address);
	}

	/**
	 * Takes one edit from what this person may make, and, without an account, from what everybody at their address may make
	 * together. An account has its rate for itself, wherever it is.
	 *
	 * @param kind   who they are on this network: a guest is the link's holder on a shared one, with its rate
	 * @param person from {@link OpenEditors#personOf}, null for a visitor with nothing of their own
	 * @return null if the edit may go ahead
	 */
	TooFast take(Caller.Kind kind, String person, String address) {
		boolean user = kind == Caller.Kind.USER;
		boolean guest = kind == Caller.Kind.GUEST;
		if (person != null) {
			long wait = (guest ? guestEdits : edits).tryAcquire(person);
			if (wait > 0) {
				return new TooFast(wait, user ? "this account" : "this browser",
						guest ? accounts.guest().editsPerSecond() : limits.editsPerSecond());
			}
		}
		long wait = user ? 0 : addressEdits.tryAcquire(address);
		return wait > 0 ? new TooFast(wait, "this address", limits.addressEditsPerSecond()) : null;
	}
}
