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
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.web.limits.ClientAddress;

/**
 * Resolves the {@link Caller} once per HTTP request and keeps it in the request attribute {@link #ATTRIBUTE}
 * (design docs/design/web-login.md §2). Until accounts exist (#1347) every caller is anonymous, keyed on the
 * client's address the way the limits already are; the seam is here so the code that receives a caller does
 * not change when sign-in resolves the other kinds.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class CallerFilter extends OncePerRequestFilter {

	/** The request attribute holding the resolved {@link Caller}. */
	public static final String ATTRIBUTE = Caller.class.getName();

	private final boolean trustProxy;

	public CallerFilter(@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy) {
		this.trustProxy = trustProxy;
	}

	/** The caller of a request: anonymous, keyed on the client's address (the last X-Forwarded-For with trust-proxy). */
	public static Caller resolve(String remoteAddress, String forwardedFor, boolean trustProxy) {
		return Caller.anonymous(ClientAddress.of(remoteAddress, forwardedFor, trustProxy));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		request.setAttribute(ATTRIBUTE,
				resolve(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustProxy));
		chain.doFilter(request, response);
	}
}
