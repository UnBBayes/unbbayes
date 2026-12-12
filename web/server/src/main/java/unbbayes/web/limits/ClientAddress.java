package unbbayes.web.limits;

/**
 * Who "a client" is for the limits (issue #1263): the remote address of the connection; behind a
 * proxy, when {@code unbbayes.web.trust-proxy} is true, the LAST address of {@code X-Forwarded-For}.
 * A proxy appends the address it saw to whatever the client sent, so only the rightmost entry comes
 * from the trusted proxy; the entries to its left are the client's own text and could be forged to
 * get a fresh rate-limit bucket on every request. This assumes exactly one trusted proxy in front
 * (Cloud Run's front end, or one reverse proxy). Without {@code trust-proxy} the header is ignored,
 * so a client cannot pick its own address.
 */
public final class ClientAddress {

	private ClientAddress() {
	}

	/**
	 * @param remote       the connection's remote address; may be null
	 * @param forwardedFor the {@code X-Forwarded-For} header's value, or null
	 * @param trustProxy   whether to use the header
	 * @return the client's address, or {@code "unknown"} if there is none
	 */
	public static String of(String remote, String forwardedFor, boolean trustProxy) {
		if (trustProxy && forwardedFor != null) {
			// the rightmost entry was added by the trusted proxy; anything to its left the client wrote
			String last = forwardedFor.substring(forwardedFor.lastIndexOf(',') + 1).trim();
			if (!last.isEmpty()) {
				return last;
			}
		}
		return remote == null || remote.isBlank() ? "unknown" : remote;
	}
}
