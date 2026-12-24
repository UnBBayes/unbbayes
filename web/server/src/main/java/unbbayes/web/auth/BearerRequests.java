package unbbayes.web.auth;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.session.web.http.SessionRepositoryFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * A request with {@code Authorization: Bearer} is judged by that token alone (login ADR docs/design/web-login.md
 * §2): this filter hides its cookies before the session is looked up, so a wrong token can never fall back to the
 * browser's session. That is what makes it safe to ask such a request for no CSRF token.
 */
@Component
@ConditionalOnSignIn
@Order(SessionRepositoryFilter.DEFAULT_ORDER - 10)
class BearerRequests extends OncePerRequestFilter {

	private static final String SCHEME = "Bearer";

	/** True if the request presents a bearer token, whatever it is worth. */
	static boolean isBearer(HttpServletRequest request) {
		String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
		return authorization != null && authorization.regionMatches(true, 0, SCHEME, 0, SCHEME.length())
				&& (authorization.length() == SCHEME.length() || authorization.charAt(SCHEME.length()) == ' ');
	}

	/** The token a {@link #isBearer} request presents; empty if there is nothing after the scheme. */
	static String token(HttpServletRequest request) {
		return request.getHeader(HttpHeaders.AUTHORIZATION).substring(SCHEME.length()).strip();
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		chain.doFilter(isBearer(request) ? new WithoutCookies(request) : request, response);
	}

	private static final class WithoutCookies extends HttpServletRequestWrapper {
		WithoutCookies(HttpServletRequest request) {
			super(request);
		}

		@Override
		public Cookie[] getCookies() {
			return null;
		}

		@Override
		public String getHeader(String name) {
			return HttpHeaders.COOKIE.equalsIgnoreCase(name) ? null : super.getHeader(name);
		}

		@Override
		public Enumeration<String> getHeaders(String name) {
			return HttpHeaders.COOKIE.equalsIgnoreCase(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
		}

		@Override
		public Enumeration<String> getHeaderNames() {
			List<String> names = Collections.list(super.getHeaderNames());
			names.removeIf(HttpHeaders.COOKIE::equalsIgnoreCase);
			return Collections.enumeration(names);
		}
	}
}
