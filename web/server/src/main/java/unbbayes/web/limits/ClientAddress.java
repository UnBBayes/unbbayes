package unbbayes.web.limits;

/**
 * Who "a client" is for the limits (issue #1263): the remote address of the connection; behind a
 * proxy, when {@code unbbayes.web.trust-proxy} is true, the first address of {@code X-Forwarded-For}
 * (the proxy puts the client it saw first). Without {@code trust-proxy} the header is ignored, so a
 * client cannot pick its own address.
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
			String first = forwardedFor.split(",", 2)[0].trim();
			if (!first.isEmpty()) {
				return first;
			}
		}
		return remote == null || remote.isBlank() ? "unknown" : remote;
	}
}
