package unbbayes.web.auth;

/**
 * Whether the server has sign-in ({@code unbbayes.web.auth.mode}, design docs/design/web-login.md §8).
 * {@link #OFF} is the default and is today's behaviour exactly; {@link #ON} turns on sessions, CSRF and
 * the checks that need a configured sign-in provider.
 */
public enum AuthMode {
	/** No sign-in: every request is allowed, no session or CSRF cookie is set, headers are unchanged. */
	OFF,
	/** Sign-in on: JDBC sessions, CSRF for cookie-authenticated state changes, fail-closed start-up checks. */
	ON;

	/**
	 * @param value the property's text; empty or null means {@link #OFF}
	 * @throws IllegalArgumentException for anything but {@code off} or {@code on} (any case): a typo must not
	 *         silently leave the server open
	 */
	public static AuthMode parse(String value) {
		if (value == null || value.isBlank()) {
			return OFF;
		}
		return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
			case "off" -> OFF;
			case "on" -> ON;
			default -> throw new IllegalArgumentException(
					"unbbayes.web.auth.mode must be off or on, not \"" + value + "\"");
		};
	}
}
