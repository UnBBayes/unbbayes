package unbbayes.web.auth;

import java.util.Set;

/**
 * Who is making a request: the one seam for identity and limits (design docs/design/web-login.md §2).
 * A {@code CallerFilter} resolves it once per HTTP request and {@code CallerHandshakeInterceptor} once per
 * WebSocket handshake. With {@code auth.mode=off} every caller is {@link Kind#ANONYMOUS} with today's limits.
 * Later rollout items (#1347, #1349) add the other kinds' resolution; they only exist here so the code that
 * receives a caller does not change then.
 *
 * @param kind        what sort of caller this is
 * @param principalId a stable id: empty for an anonymous caller
 * @param displayName a name to show, may be empty
 * @param clientKey   what the rate limits are keyed on (the client's address today)
 * @param scopes      what a personal token allows; empty for everything else
 * @param holders     who the caller is to the share links they opened, see {@link GrantCookies}: besides their kind, since
 *                    a guest and an account can open somebody else's link too
 */
public record Caller(Kind kind, String principalId, String displayName, String clientKey, Set<String> scopes,
		Set<String> holders) {

	/** A caller who has opened no share link. */
	public Caller(Kind kind, String principalId, String displayName, String clientKey, Set<String> scopes) {
		this(kind, principalId, displayName, clientKey, scopes, Set.of());
	}

	/** The kinds of caller. */
	public enum Kind {
		/** Nobody is identified: all of {@code auth.mode=off}. */
		ANONYMOUS,
		/** A visitor with a guest cookie (login on only). */
		GUEST,
		/** A signed-in account. */
		USER,
		/** Someone on a network that a share link opened for them, by the grant's id; see {@code Authorizer.on}. */
		LINK,
		/** The operator's admin token. */
		ADMIN
	}

	/** The anonymous caller of {@code clientKey}. */
	public static Caller anonymous(String clientKey) {
		return new Caller(Kind.ANONYMOUS, "", "", clientKey, Set.of());
	}

	/** The same caller, with the share links they opened. */
	Caller withHolders(Set<String> opened) {
		return new Caller(kind, principalId, displayName, clientKey, scopes, opened);
	}
}
