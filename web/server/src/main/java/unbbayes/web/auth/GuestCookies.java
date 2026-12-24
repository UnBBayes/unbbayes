package unbbayes.web.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.web.limits.AccountLimits;

/**
 * The guest cookie, {@code __Host-ubb_guest} (login ADR docs/design/web-login.md §2, #1348): 256 random bits that tell
 * one browser's networks from another's. The browser's script cannot read it, and the server keeps only its SHA-256, on
 * each network the guest makes. There is one only with sign-in on.
 *
 * <p>A visitor gets it with their first network, not by looking around. It lasts longer than a guest's network can, from
 * the last time it was used, so nobody loses a network that still exists.
 */
@Component
public class GuestCookies {

	static final String NAME = SecurityConfig.COOKIE_PREFIX + "guest";

	/** 32 bytes in base64url without padding; anything else was not made here. */
	private static final Pattern VALUE = Pattern.compile("[A-Za-z0-9_-]{43}");

	private final boolean enabled;
	private final Duration lifetime;
	private final Duration networksLast;
	private final SecureRandom random = new SecureRandom();

	/**
	 * @param lifetime  how long the browser keeps the cookie after its last use
	 * @param limits    says how long a guest's network is kept after its last edit
	 * @param retention how long it can still be restored after that
	 */
	public GuestCookies(AuthProperties auth, @Value("${unbbayes.web.auth.guest-cookie-lifetime:P90D}") Duration lifetime,
			AccountLimits limits, @Value("${unbbayes.web.delete.retention:P7D}") Duration retention) {
		this.enabled = auth.enabled();
		this.lifetime = lifetime;
		this.networksLast = limits.guest().keptFor().plus(retention);
	}

	/** Refuses to start with a cookie that a network could outlive: its guest could then never open it again. */
	@PostConstruct
	void check() {
		if (enabled && lifetime.compareTo(networksLast) <= 0) {
			throw new IllegalStateException("unbbayes.web.auth.guest-cookie-lifetime (" + lifetime + ") must be longer than a "
					+ "guest's network lasts: unbbayes.web.limits.guest.kept-for plus unbbayes.web.delete.retention, "
					+ networksLast + ".");
		}
	}

	/** The guest a request's cookie names: the SHA-256 of its value, in hex. Empty with sign-in off. */
	public Optional<String> principal(HttpServletRequest request) {
		return value(request).map(GuestCookies::hash);
	}

	private Optional<String> value(HttpServletRequest request) {
		return enabled ? cookie(request, NAME).filter(v -> VALUE.matcher(v).matches()) : Optional.empty();
	}

	/** Starts the cookie's lifetime again, for a guest who is using the editor. */
	void renew(HttpServletRequest request, HttpServletResponse response) {
		value(request).ifPresent(v -> send(response, v));
	}

	/**
	 * Who is about to make a network: the caller, or for a visitor of the editor nobody has identified, a new guest, whose
	 * cookie goes with the response. The editor is told from a script by the CSRF token it repeats from its cookie; a
	 * script without cookies could not come back to its network, so it stays anonymous and is refused (ADR §3).
	 */
	public Caller orNewGuest(Caller caller, HttpServletRequest request, HttpServletResponse response) {
		if (!enabled || caller.kind() != Caller.Kind.ANONYMOUS || !repeatsCsrfToken(request)) {
			return caller;
		}
		byte[] bits = new byte[32];
		random.nextBytes(bits);
		String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bits);
		send(response, value);
		Caller guest = guest(hash(value), caller.clientKey());
		request.setAttribute(CallerFilter.ATTRIBUTE, guest);
		return guest;
	}

	static Caller guest(String principal, String clientKey) {
		return new Caller(Caller.Kind.GUEST, principal, "", clientKey, Set.of());
	}

	private static boolean repeatsCsrfToken(HttpServletRequest request) {
		String header = request.getHeader(SecurityConfig.CSRF_HEADER);
		return header != null && !header.isEmpty() && cookie(request, SecurityConfig.CSRF_COOKIE).filter(header::equals).isPresent();
	}

	private static Optional<String> cookie(HttpServletRequest request, String name) {
		Cookie[] cookies = request.getCookies(); // none for a request with a bearer token (BearerRequests)
		return cookies == null ? Optional.empty()
				: Arrays.stream(cookies).filter(c -> name.equals(c.getName())).map(Cookie::getValue).findFirst();
	}

	private void send(HttpServletResponse response, String value) {
		response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, value).httpOnly(true).secure(true)
				.path("/").sameSite("Lax").maxAge(lifetime).build().toString());
	}

	private static String hash(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
