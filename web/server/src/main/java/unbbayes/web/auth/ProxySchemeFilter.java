package unbbayes.web.auth;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Behind a proxy that ends TLS (Cloud Run), takes the browser's scheme from {@code X-Forwarded-Proto}, and nothing
 * else: with {@code unbbayes.web.trust-proxy} on, its last entry, which the trusted proxy wrote, if it is
 * {@code http} or {@code https}. The host and port in forwarded headers are never used.
 *
 * <p>Spring's own {@code server.forward-headers-strategy=framework} is not used on purpose: it takes the client's
 * address from the <em>first</em> entry of {@code X-Forwarded-For}, which the client writes, so anyone could pick
 * their own rate-limit key (#1263). The address stays with {@link unbbayes.web.limits.ClientAddress}.
 */
@Component
@ConditionalOnSignIn
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
class ProxySchemeFilter extends OncePerRequestFilter {

	private final boolean trustProxy;

	ProxySchemeFilter(@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy) {
		this.trustProxy = trustProxy;
	}

	/** The scheme the trusted proxy reports, or null if there is none to use. */
	static String forwardedScheme(String header, boolean trustProxy) {
		if (!trustProxy || header == null) {
			return null;
		}
		String last = header.substring(header.lastIndexOf(',') + 1).trim();
		return last.equals("https") || last.equals("http") ? last : null;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String scheme = forwardedScheme(request.getHeader("X-Forwarded-Proto"), trustProxy);
		chain.doFilter(scheme == null || scheme.equals(request.getScheme()) ? request : new WithScheme(request, scheme),
				response);
	}

	private static final class WithScheme extends HttpServletRequestWrapper {
		private final String scheme;

		WithScheme(HttpServletRequest request, String scheme) {
			super(request);
			this.scheme = scheme;
		}

		private static int defaultPort(String scheme) {
			return "https".equals(scheme) ? 443 : 80;
		}

		@Override
		public String getScheme() {
			return scheme;
		}

		@Override
		public boolean isSecure() {
			return "https".equals(scheme);
		}

		/** The port of the {@code Host} header; one that names none means the default port of the new scheme. */
		@Override
		public int getServerPort() {
			int port = super.getServerPort();
			return port == defaultPort(super.getScheme()) ? defaultPort(scheme) : port;
		}

		@Override
		public StringBuffer getRequestURL() {
			StringBuffer url = new StringBuffer(scheme).append("://").append(getServerName());
			if (getServerPort() != defaultPort(scheme)) {
				url.append(':').append(getServerPort());
			}
			return url.append(getRequestURI());
		}
	}
}
