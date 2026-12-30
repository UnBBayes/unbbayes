package unbbayes.web.auth;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where to come back to after sign-in (login ADR docs/design/web-login.md §1): a page of this server, and at most
 * the network that was open there. It is parsed into its parts, and the redirect is built from the parts and
 * {@code unbbayes.web.auth.base-url}, never from the text that came in. Coming back to a network gives no access to
 * it.
 *
 * @param path      a plain path starting with one slash
 * @param networkId the open network's id, or null
 */
record ReturnPath(String path, String networkId) {

	/** The start page, used for anything that is not a valid return path. */
	static final ReturnPath HOME = new ReturnPath("/", null);

	/**
	 * The path, then optionally {@code ?network=} and an id as the server makes them (a lower-case UUID). Only a
	 * gallery model's page ({@code /g/<id>@<version>}, #1339) may have an {@code @}, and {@code ?copy=1}: it asks to open a copy.
	 */
	private static final Pattern SHAPE = Pattern.compile("(/g/[a-z0-9][a-z0-9-]{0,39}@[1-9][0-9]{0,5}(?:\\?copy=1)?|/[A-Za-z0-9/_-]*)"
			+ "(?:\\?network=([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}))?");

	/**
	 * @param text what the page sent, may be null
	 * @return its parts, or {@link #HOME} for anything else: another site, {@code //host} (which a browser reads as
	 *         another site), a second parameter, a fragment or an encoded character
	 */
	static ReturnPath parse(String text) {
		if (text == null || text.contains("//")) {
			return HOME;
		}
		// matches(), not find(): "$" would also match before a final line break
		Matcher m = SHAPE.matcher(text);
		return m.matches() ? new ReturnPath(m.group(1), m.group(2)) : HOME;
	}

	/** This path as text that {@link #parse} reads back, for the session. */
	String asText() {
		return networkId == null ? path : path + "?network=" + networkId;
	}

	/**
	 * The address to send the browser to.
	 *
	 * @param baseUrl  {@code unbbayes.web.auth.base-url}
	 * @param outcome  what the editor should say, in the {@code signin} parameter
	 * @param provider the provider's id, one this server knows, or null
	 */
	String url(String baseUrl, String outcome, String provider) {
		return baseUrl + path + (path.indexOf('?') < 0 ? "?" : "&") + (networkId == null ? "" : "network=" + networkId + "&") + "signin=" + outcome
				+ (provider == null ? "" : "&provider=" + provider);
	}
}
