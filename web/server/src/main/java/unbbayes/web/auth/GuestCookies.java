package unbbayes.web.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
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
 * each network the guest makes (the value stays in memory for a minute, {@link #NEW_FOR}). There is one only with sign-in on.
 *
 * <p>A visitor gets it with their first network, not by looking around. It lasts longer than a guest's network can, from
 * the last time it was used, so nobody loses a network that still exists.
 */
@Component
public class GuestCookies {

	static final String NAME = SecurityConfig.COOKIE_PREFIX + "guest";

	/** 32 bytes in base64url without padding; anything else was not made here. */
	private static final Pattern VALUE = Pattern.compile("[A-Za-z0-9_-]{43}");

	/** How long requests with the same CSRF token get the same new guest: far longer than an answer takes to arrive. */
	static final Duration NEW_FOR = Duration.ofMinutes(1);
	/** New guests remembered at most, so that a flood of made-up tokens cannot fill the memory. */
	private static final int NEW_AT_MOST = 10_000;

	/** A guest just made: the cookie's value, and when, in nanoseconds. */
	private record NewGuest(String value, long since) {
	}

	/** The guests of the last minute, oldest first, by the hash of the CSRF token they came with. */
	private final Map<String, NewGuest> justMade = new LinkedHashMap<>();
	/** The clock, which tests set. */
	LongSupplier nanos = System::nanoTime;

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
	 *
	 * <p>A browser that sends two requests before the first answer is back (a double click, two tabs) becomes one guest:
	 * with two, it would keep the later cookie and lose the other's network. It is known by its CSRF token.
	 */
	public Caller orNewGuest(Caller caller, HttpServletRequest request, HttpServletResponse response) {
		if (!enabled || caller.kind() != Caller.Kind.ANONYMOUS || !repeatsCsrfToken(request)) {
			return caller;
		}
		String value = newGuest(hash(request.getHeader(SecurityConfig.CSRF_HEADER)));
		send(response, value);
		Caller guest = guest(hash(value), caller.clientKey());
		request.setAttribute(CallerFilter.ATTRIBUTE, guest);
		return guest;
	}

	private String newGuest(String browser) {
		synchronized (justMade) {
			long now = nanos.getAsLong();
			Iterator<NewGuest> oldest = justMade.values().iterator();
			while (oldest.hasNext() && (now - oldest.next().since() > NEW_FOR.toNanos() || justMade.size() >= NEW_AT_MOST)) {
				oldest.remove();
			}
			return justMade.computeIfAbsent(browser, b -> {
				byte[] bits = new byte[32];
				random.nextBytes(bits);
				return new NewGuest(Base64.getUrlEncoder().withoutPadding().encodeToString(bits), now);
			}).value();
		}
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
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
