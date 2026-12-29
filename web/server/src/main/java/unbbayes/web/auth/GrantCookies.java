package unbbayes.web.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Who has opened a share link (login ADR docs/design/web-login.md §5, #1349), as the hash the link's grants are stored
 * under. There are two kinds of holder:
 * <ul>
 * <li>a browser nobody is signed in to, by the cookie {@code __Host-ubb_grant}: 256 random bits that its scripts cannot
 *     read. One cookie serves every link the browser opens, and lasts until the last of them ends;</li>
 * <li>a sign-in, by its session: signing out ends what its links opened, with nothing to clean up in the browser.</li>
 * </ul>
 * After signing in, a browser still has what it opened before: its cookie counts too.
 */
public final class GrantCookies {

	static final String NAME = SecurityConfig.COOKIE_PREFIX + "grant";

	private GrantCookies() {
	}

	/** Every holder a request stands for; empty for a browser that never opened a link and is not signed in. */
	static Set<String> holders(HttpServletRequest request, boolean signedIn) {
		Set<String> ret = new LinkedHashSet<>();
		cookie(request).map(Secrets::hash).ifPresent(ret::add);
		HttpSession session = signedIn ? request.getSession(false) : null;
		if (session != null) {
			ret.add(ofSession(session));
		}
		return ret;
	}

	/**
	 * The holder that a link opened by this request is granted to.
	 *
	 * @param value the cookie to send with {@link #send}; null for a sign-in, which needs none
	 */
	public record Holder(String hash, String value) {
	}

	/** This request's holder: its sign-in, else its cookie, else a new one. */
	public static Holder holderOf(Caller caller, HttpServletRequest request) {
		HttpSession session = caller.kind() == Caller.Kind.USER ? request.getSession(false) : null;
		if (session != null) {
			return new Holder(ofSession(session), null);
		}
		String value = cookie(request).orElseGet(Secrets::random);
		return new Holder(Secrets.hash(value), value);
	}

	/** Gives the browser its cookie until {@code ends}, when the last link it opened ends. */
	public static void send(HttpServletResponse response, Holder holder, Instant ends) {
		if (holder.value() != null) {
			Duration left = Duration.between(Instant.now(), ends);
			response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, holder.value()).httpOnly(true).secure(true)
					.path("/").sameSite("Lax").maxAge(left.isNegative() ? Duration.ZERO : left).build().toString());
		}
	}

	private static String ofSession(HttpSession session) {
		return Secrets.hash("session:" + session.getId());
	}

	private static Optional<String> cookie(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies(); // none for a request with a bearer token (BearerRequests)
		return cookies == null ? Optional.empty() : Arrays.stream(cookies).filter(c -> NAME.equals(c.getName()))
				.map(Cookie::getValue).filter(Secrets::isWellFormed).findFirst();
	}
}
