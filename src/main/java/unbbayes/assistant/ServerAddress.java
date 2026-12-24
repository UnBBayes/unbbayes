package unbbayes.assistant;

/**
 * Which computer a model server's address names, and whether it is this one (issue #3475). This is the only
 * place that decides it, for what the screens promise about the user's data and for unloading models.
 */
public final class ServerAddress {

	private ServerAddress() {
	}

	/**
	 * The computer in an address, as typed and without the port, e.g. {@code lab-server}.
	 *
	 * @param url the address; may be null or half typed
	 * @return null if no computer can be found in it
	 */
	public static String host(String url) {
		try {
			// not java.net.URI: it finds no host in a name with an underscore, such as lab_server
			String host = new java.net.URL(url == null ? "" : url.trim()).getHost();
			return host == null || host.isEmpty() || host.matches(".*\\s.*") ? null : host;
		} catch (java.net.MalformedURLException e) {
			return null;
		}
	}

	/**
	 * The server in an address, to tell whether two addresses are the same one: the computer and the port, with
	 * one name for this computer.
	 *
	 * @return null if no computer can be found in it
	 */
	public static String server(String url) {
		String host = host(url);
		if (host == null) {
			return null;
		}
		try {
			java.net.URL parsed = new java.net.URL(url.trim());
			return (isThisComputer(url) ? "localhost" : host.toLowerCase(java.util.Locale.ROOT)) + ":"
					+ (parsed.getPort() < 0 ? parsed.getDefaultPort() : parsed.getPort());
		} catch (java.net.MalformedURLException e) {
			return null;
		}
	}

	/**
	 * True only for {@code localhost}, 127.x.x.x and {@code [::1]}. This computer's own name or number in the
	 * local network gives false: from here it can't be told from another computer's.
	 */
	public static boolean isThisComputer(String url) {
		String host = host(url);
		return host != null && ("localhost".equalsIgnoreCase(host) || host.matches("127(\\.\\d{1,3}){3}")
				|| "[::1]".equals(host));
	}
}
