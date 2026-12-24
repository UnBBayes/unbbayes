package unbbayes.web.auth;

import java.io.IOException;
import java.time.Instant;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.web.limits.ClientAddress;
import unbbayes.web.rest.ApiV1;

/**
 * Resolves the {@link Caller} once per HTTP request and keeps it in the request attribute {@link #ATTRIBUTE}
 * (design docs/design/web-login.md §2). A browser whose session holds a sign-in is that {@link Caller.Kind#USER}; one
 * with a guest cookie is that {@link Caller.Kind#GUEST}, and using the editor renews the cookie (#1348). The
 * public API ({@link ApiV1}) is for accounts and tokens only (design §4), so to it a guest is nobody. Whoever they are,
 * the caller also has the share links this browser opened ({@link GrantCookies}, #1349);
 * everyone else, and everyone with {@code auth.mode=off}, is anonymous. Limits are keyed on the client's address
 * either way. It runs after Spring Security's chain, and so after the session is available.
 */
@Component
@Order(CallerFilter.AFTER_SECURITY)
public class CallerFilter extends OncePerRequestFilter {

	/** The request attribute holding the resolved {@link Caller}. */
	public static final String ATTRIBUTE = Caller.class.getName();

	/** Spring Security's chain is at -100. */
	static final int AFTER_SECURITY = -90;

	private final boolean trustProxy;
	private final AuthProperties auth;
	private final GuestCookies guests;

	public CallerFilter(@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy, AuthProperties auth,
			GuestCookies guests) {
		this.guests = guests;
		this.trustProxy = trustProxy;
		this.auth = auth;
	}

	/** An anonymous caller, keyed on the client's address (the last X-Forwarded-For with trust-proxy). */
	public static Caller resolve(String remoteAddress, String forwardedFor, boolean trustProxy) {
		return Caller.anonymous(ClientAddress.of(remoteAddress, forwardedFor, trustProxy));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Caller caller = resolve(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustProxy);
		SignedInSession signedIn = auth.enabled() ? SignedInSession.of(request, Instant.now()) : null;
		if (signedIn != null) {
			caller = new Caller(Caller.Kind.USER, signedIn.userId().toString(), signedIn.displayName(),
					caller.clientKey(), Set.of());
		} else {
			String guest = ApiV1.isV1(request) ? null : guests.principal(request).orElse(null);
			if (guest != null) {
				caller = GuestCookies.guest(guest, caller.clientKey());
				// a call or a connection of the editor's; not its files, which caches may share
				if (request.getServletPath().startsWith("/api/") || request.getServletPath().startsWith("/ws/")) {
					guests.renew(request, response);
				}
			}
		}
		if (auth.enabled()) {
			caller = caller.withHolders(GrantCookies.holders(request, signedIn != null));
		}
		request.setAttribute(ATTRIBUTE, caller);
		chain.doFilter(request, response);
	}
}
