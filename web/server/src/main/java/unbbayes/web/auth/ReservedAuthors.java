package unbbayes.web.auth;

import java.util.Locale;

/**
 * Author names only the server may set (design docs/design/web-login.md §2): the prefixes {@code user:},
 * {@code guest:} and {@code link:}, the REST layer's {@code rest} (also as {@code rest:...}), and the names
 * {@code admin}, {@code mcp-agent} (the MCP endpoint's) and {@code anonymous} (whoever sends no name). A client that could pick one of them could forge an author, and with it the idempotent replay
 * key {@code (network, author, clientOpId)} of another principal. With {@code auth.mode=off} the editing
 * handler refuses a client-supplied author that is reserved; with sign-in on the author is always the
 * server's own, and the client's is ignored.
 */
public final class ReservedAuthors {

	private ReservedAuthors() {
	}

	/**
	 * @param author a client-supplied author, may be null
	 * @return true if it is one of the reserved names (compared without regard to case or surrounding space)
	 */
	public static boolean isReserved(String author) {
		if (author == null) {
			return false;
		}
		String a = author.trim().toLowerCase(Locale.ROOT);
		return a.startsWith("user:") || a.startsWith("guest:") || a.startsWith("link:")
				|| a.equals("rest") || a.startsWith("rest:") || a.equals("admin")
				|| a.equals("mcp-agent") || a.equals("anonymous");
	}
}
