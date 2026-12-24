package unbbayes.web.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.session.FindByIndexNameSessionRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * What a signed-in browser's session holds: four plain values and nothing from the provider (no token, no profile).
 *
 * @param userId          the account
 * @param displayName     its name; {@link AccountSessions#rename} keeps it current
 * @param provider        the id of the provider it signed in with
 * @param authenticatedAt when the provider last checked who this is; the gallery's step-up reads it (ADR §5a)
 */
record SignedInSession(UUID userId, String displayName, String provider, Instant authenticatedAt) {

	/** A session ends this long after sign-in, however much it is used. */
	static final Duration ABSOLUTE_LIFETIME = Duration.ofDays(90);

	/** Changing how an account is opened needs a sign-in at most this long ago. */
	static final Duration RECENT = Duration.ofMinutes(10);

	private static final String USER = "ubb.user";
	static final String NAME = "ubb.name";
	private static final String PROVIDER = "ubb.provider";
	private static final String AUTHENTICATED_AT = "ubb.authenticatedAt";
	static final String CREATED_AT = "ubb.createdAt";

	/** Writes this sign-in into a session made for it. */
	void store(HttpSession session, Instant now) {
		session.setAttribute(USER, userId.toString());
		session.setAttribute(NAME, displayName);
		session.setAttribute(PROVIDER, provider);
		session.setAttribute(AUTHENTICATED_AT, authenticatedAt.toEpochMilli());
		session.setAttribute(CREATED_AT, now.toEpochMilli());
		// Spring Session keeps this one in a column, so "sign out everywhere" can find an account's sessions
		session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, userId.toString());
	}

	/** Whether a stored session holds a sign-in that is not past {@link #ABSOLUTE_LIFETIME}. */
	static boolean holds(org.springframework.session.Session session, Instant now) {
		return session.getAttribute(USER) != null && session.getAttribute(CREATED_AT) instanceof Long createdAt
				&& now.isBefore(Instant.ofEpochMilli(createdAt).plus(ABSOLUTE_LIFETIME));
	}

	/**
	 * True if this browser signed in at most {@link #RECENT} ago. It counts from when the session was made, not from
	 * {@link #authenticatedAt}: the provider's own time may be hours old right after a sign-in, and the person would be
	 * asked again and again.
	 */
	static boolean isRecent(HttpServletRequest request, Instant now) {
		HttpSession session = request.getSession(false);
		return session != null && session.getAttribute(CREATED_AT) instanceof Long at
				&& !now.isAfter(Instant.ofEpochMilli(at).plus(RECENT));
	}

	/**
	 * The sign-in a request's session holds. A session past {@link #ABSOLUTE_LIFETIME} is ended here.
	 *
	 * @return null if the request has no session, or its session has no sign-in
	 */
	static SignedInSession of(HttpServletRequest request, Instant now) {
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(USER) instanceof String user)) {
			return null;
		}
		Instant createdAt = Instant.ofEpochMilli((Long) session.getAttribute(CREATED_AT));
		if (!now.isBefore(createdAt.plus(ABSOLUTE_LIFETIME))) {
			session.invalidate();
			return null;
		}
		return new SignedInSession(UUID.fromString(user), (String) session.getAttribute(NAME),
				(String) session.getAttribute(PROVIDER),
				Instant.ofEpochMilli((Long) session.getAttribute(AUTHENTICATED_AT)));
	}
}
