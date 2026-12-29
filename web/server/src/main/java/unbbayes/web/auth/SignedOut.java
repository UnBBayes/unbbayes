package unbbayes.web.auth;

import java.util.UUID;

/**
 * Published as a Spring event after a sign-out has deleted the session, so that whatever outlives a request, such
 * as an open editing socket, can end too (login ADR docs/design/web-login.md §2). A session that merely expires
 * publishes nothing.
 *
 * @param userId    the account
 * @param sessionId the session that ended, or null for every session of the account. It was a credential: never log
 *                  it or send it to a browser
 * @param accountDeleted whether the account itself was deleted (#3824), so that signing in again brings nothing back
 */
public record SignedOut(UUID userId, String sessionId, boolean accountDeleted) {

	/** A sign-out from an account that stays. */
	public SignedOut(UUID userId, String sessionId) {
		this(userId, sessionId, false);
	}

	/** Without the session id, so a log line never carries it. */
	@Override
	public String toString() {
		return "SignedOut[" + userId + (sessionId == null ? ", every session]" : ", one session]");
	}
}
