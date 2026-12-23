package unbbayes.web.auth;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import unbbayes.web.limits.ClientAddress;
import unbbayes.web.limits.RateLimiter;

/**
 * Guards the start of a sign-in, {@code POST /auth/login/<provider>}, before Spring Security sends the browser to
 * the provider (login ADR docs/design/web-login.md §1). The CSRF check has already run. Only a POST starts one: a
 * link on another site could otherwise sign its visitor into the attacker's account. The page to come back to
 * ({@code returnTo}) is checked and kept in the session here, never read from the callback.
 *
 * <p>Each start may store a session, so starts are limited per client, and a session made only for a sign-in ends
 * after ten idle minutes instead of 14 days.
 */
class SignInStartFilter extends OncePerRequestFilter {

	/** The start's path, followed by the provider's id. */
	static final String START = "/auth/login/";
	/** The form field with the page to come back to. */
	static final String RETURN_TO = "returnTo";
	/** The session attribute with the checked return path. */
	private static final String RETURN_ATTRIBUTE = "ubb.returnTo";

	private static final Duration SIGN_IN_TIME = Duration.ofMinutes(10);

	private final SignInProviders providers;
	private final boolean trustProxy;
	/** Ten starts at once from one address, then one every six seconds. */
	private final RateLimiter starts = new RateLimiter(1 / 6.0, 10);

	SignInStartFilter(SignInProviders providers, boolean trustProxy) {
		this.providers = providers;
		this.trustProxy = trustProxy;
	}

	/** True for a request that Spring Security may turn into a redirect to a provider. */
	static boolean isStart(HttpServletRequest request) {
		return HttpMethod.POST.matches(request.getMethod()) && request.getServletPath().startsWith(START);
	}

	/** Takes the return path out of the session; the start page if there is none. */
	static ReturnPath takeReturnPath(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return ReturnPath.HOME;
		}
		String text = (String) session.getAttribute(RETURN_ATTRIBUTE);
		session.removeAttribute(RETURN_ATTRIBUTE);
		return ReturnPath.parse(text);
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getServletPath().startsWith(START);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (!isStart(request)) {
			response.setHeader(HttpHeaders.ALLOW, "POST");
			response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
			return;
		}
		if (!providers.has(request.getServletPath().substring(START.length()))) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		long wait = starts.tryAcquire(
				ClientAddress.of(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustProxy));
		if (wait > 0) {
			response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf((wait + 999) / 1000));
			response.sendError(429);
			return;
		}
		HttpSession session = request.getSession(true);
		if (SignedInSession.of(request, Instant.now()) == null) {
			// of() may have ended an old session, so ask again
			session = request.getSession(true);
			session.setMaxInactiveInterval((int) SIGN_IN_TIME.toSeconds());
		}
		session.setAttribute(RETURN_ATTRIBUTE, ReturnPath.parse(request.getParameter(RETURN_TO)).asText());
		chain.doFilter(request, response);
	}
}
