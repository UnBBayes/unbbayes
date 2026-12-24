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
 * Guards the start of a sign-in, {@code POST /auth/login/<provider>}, and of linking another provider to the
 * signed-in account, {@code POST /account/link/<provider>}, before Spring Security sends the browser to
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
	/** The path that starts linking, followed by the provider's id. */
	static final String LINK = "/account/link/";
	/** The form field with the page to come back to. */
	static final String RETURN_TO = "returnTo";
	/** The session attribute with the checked return path. */
	private static final String RETURN_ATTRIBUTE = "ubb.returnTo";

	private static final Duration SIGN_IN_TIME = Duration.ofMinutes(10);

	private final SignInProviders providers;
	private final boolean trustProxy;
	private final String baseUrl;
	/** Per address: a class at once (#3592), then so many a minute. */
	private final RateLimiter starts;

	SignInStartFilter(SignInProviders providers, boolean trustProxy, String baseUrl, int startsPerMinute, int startBurst) {
		if (startsPerMinute < 1) {
			throw new IllegalArgumentException("unbbayes.web.limits.sign-ins-per-minute must be at least 1");
		}
		if (startBurst < 1) {
			throw new IllegalArgumentException("unbbayes.web.limits.address.sign-in-burst must be at least 1");
		}
		this.starts = new RateLimiter(startsPerMinute / 60.0, startBurst);
		this.providers = providers;
		this.trustProxy = trustProxy;
		this.baseUrl = baseUrl;
	}

	/** True for a request that Spring Security may turn into a redirect to a provider. */
	static boolean isStart(HttpServletRequest request) {
		return HttpMethod.POST.matches(request.getMethod()) && provider(request) != null;
	}

	/** True for a start that links a provider instead of signing in. */
	static boolean isLink(HttpServletRequest request) {
		return request.getServletPath().startsWith(LINK);
	}

	/**
	 * Refuses a start. The editor's sign-in button is a form, so its answer replaces the page: a browser is sent back to
	 * the page it was on, which says why, and any other client gets the plain status. Nothing changes here, so it is
	 * safe for a request that failed the CSRF check.
	 */
	static void refuse(HttpServletRequest request, HttpServletResponse response, String baseUrl, String outcome,
			int status) throws IOException {
		String accept = request.getHeader(HttpHeaders.ACCEPT);
		if (accept != null && accept.contains("text/html")) {
			response.sendRedirect(ReturnPath.parse(request.getParameter(RETURN_TO)).url(baseUrl, outcome, null));
		} else {
			response.sendError(status);
		}
	}

	/** The provider's id in a start's path, or null for any other path. */
	static String provider(HttpServletRequest request) {
		String path = request.getServletPath();
		return path.startsWith(START) ? path.substring(START.length())
				: path.startsWith(LINK) ? path.substring(LINK.length()) : null;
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
		return provider(request) == null;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (!isStart(request)) {
			response.setHeader(HttpHeaders.ALLOW, "POST");
			response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
			return;
		}
		if (!providers.has(provider(request))) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		long wait = starts.tryAcquire(
				ClientAddress.of(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustProxy));
		if (wait > 0) {
			response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf((wait + 999) / 1000));
			refuse(request, response, baseUrl, SignInOutcome.BUSY, 429);
			return;
		}
		ReturnPath back = ReturnPath.parse(request.getParameter(RETURN_TO));
		SignedInSession signedIn = SignedInSession.of(request, Instant.now());
		if (isLink(request) && signedIn == null) {
			// signed out in another tab: back to the page, which says so
			response.sendRedirect(back.url(baseUrl, SignInOutcome.LINK_FAILED, provider(request)));
			return;
		}
		if (isLink(request) && !SignedInSession.isRecent(request, Instant.now())) {
			// a stolen session must not be able to add a way in of its own, which would outlive every sign-out
			response.sendRedirect(back.url(baseUrl, SignInOutcome.SIGN_IN_AGAIN, provider(request)));
			return;
		}
		HttpSession session = request.getSession(true);
		if (signedIn == null) {
			session.setMaxInactiveInterval((int) SIGN_IN_TIME.toSeconds());
		}
		session.setAttribute(RETURN_ATTRIBUTE, back.asText());
		chain.doFilter(request, response);
	}
}
