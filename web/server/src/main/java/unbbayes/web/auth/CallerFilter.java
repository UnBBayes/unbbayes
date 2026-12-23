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

/**
 * Resolves the {@link Caller} once per HTTP request and keeps it in the request attribute {@link #ATTRIBUTE}
 * (design docs/design/web-login.md §2). A browser whose session holds a sign-in is that {@link Caller.Kind#USER};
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

	public CallerFilter(@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy, AuthProperties auth) {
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
		}
		request.setAttribute(ATTRIBUTE, caller);
		chain.doFilter(request, response);
	}
}
