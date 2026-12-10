package unbbayes.web.rest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.actions.ActionException;
import unbbayes.web.limits.ClientAddress;
import unbbayes.web.limits.Limits;
import unbbayes.web.limits.RateLimiter;
import unbbayes.web.network.NetworkService;

/**
 * The REST API's limits that do not belong to one network (issue #1263): how many networks one
 * client may create or import per minute (429 with {@code Retry-After}), and the size of a JSON
 * body (413). An upload keeps its own, larger limit ({@code spring.servlet.multipart.max-file-size}).
 * Every refusal has the API's {@code {code, message, hint}} body.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LimitsFilter extends OncePerRequestFilter {

	private final Limits limits;
	private final RateLimiter creations;

	public LimitsFilter(Limits limits) {
		this.limits = limits;
		// createPerMinute at once, then that many a minute
		this.creations = new RateLimiter(limits.createPerMinute() / 60.0, limits.createPerMinute());
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		boolean upload = request.getContentType() != null && request.getContentType().toLowerCase().startsWith("multipart/");
		if (!upload && request.getContentLengthLong() > limits.bodyBytes()) {
			refuse(response, 413, ActionException.TOO_LARGE,
					"the request body is " + request.getContentLengthLong() + " bytes, the most this server reads is "
							+ limits.bodyBytes(),
					"Send a smaller request; to add a large network, import it as a file.");
			return;
		}
		String path = request.getRequestURI();
		if ("POST".equals(request.getMethod()) && (path.equals("/api/networks") || path.equals("/api/networks/import"))) {
			String client = ClientAddress.of(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"),
					limits.trustProxy());
			long wait = creations.tryAcquire(client);
			if (wait > 0) {
				response.setHeader("Retry-After", Long.toString((wait + 999) / 1000));
				refuse(response, 429, NetworkService.RATE_LIMITED,
						"too many networks created or imported from this address (the limit is "
								+ limits.createPerMinute() + " a minute)",
						"Try again in " + ((wait + 999) / 1000) + " s.");
				return;
			}
		}
		chain.doFilter(upload ? request : new Bounded(request, limits.bodyBytes()), response);
	}

	private static void refuse(HttpServletResponse response, int status, String code, String message, String hint)
			throws IOException {
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(new JSONObject().put("code", code).put("message", message)
				.put("hint", hint == null ? JSONObject.NULL : hint).toString());
	}

	/** A request whose body is cut off, with an error, after {@code max} bytes: for a body with no Content-Length. */
	private static final class Bounded extends HttpServletRequestWrapper {
		private final long max;

		Bounded(HttpServletRequest request, long max) {
			super(request);
			this.max = max;
		}

		@Override
		public ServletInputStream getInputStream() throws IOException {
			ServletInputStream in = super.getInputStream();
			return new ServletInputStream() {
				private long read;

				@Override
				public int read() throws IOException {
					int b = in.read();
					count(b < 0 ? 0 : 1);
					return b;
				}

				@Override
				public int read(byte[] buffer, int offset, int length) throws IOException {
					int n = in.read(buffer, offset, length);
					count(Math.max(n, 0));
					return n;
				}

				private void count(int n) {
					read += n;
					if (read > max) {
						throw new MaxUploadSizeExceededException(max);
					}
				}

				@Override
				public boolean isFinished() {
					return in.isFinished();
				}

				@Override
				public boolean isReady() {
					return in.isReady();
				}

				@Override
				public void setReadListener(ReadListener listener) {
					in.setReadListener(listener);
				}
			};
		}
	}
}
