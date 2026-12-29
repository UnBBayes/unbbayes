package unbbayes.web.rest;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.web.access.Authorizer;

/**
 * Announces the end of the grace period (#1349) on every answer about a network from before accounts, as the REST API
 * record promises (docs/design/rest-v1.md §4): {@code Deprecation} (RFC 9745), {@code Sunset} (RFC 8594) with the moment
 * its link stops working, and a {@code Link} to what to do. Nothing is sent while no date is set, or after it.
 */
@Component
class LegacyHeaders implements WebMvcConfigurer, HandlerInterceptor {

	/** How long the grace period lasts (login ADR §3), so when it began follows from its end. */
	private static final Duration GRACE = Duration.ofDays(90);

	/** What someone who has such a network can do; the page is docs/developer/web-limits.md. */
	static final String NOTE = "<https://unbbayes.org/unbbayes/developer/web-limits/#networks-made-before-accounts>; "
			+ "rel=\"deprecation\"; type=\"text/html\"";

	/** RFC_1123_DATE_TIME writes a one-digit day, which an HTTP date may not have. */
	private static final DateTimeFormatter HTTP_DATE = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.ENGLISH);

	private final Authorizer authorizer;

	LegacyHeaders(Authorizer authorizer) {
		this.authorizer = authorizer;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(this).addPathPatterns("/api/networks/*", "/api/networks/*/**", "/api/v1/networks/*",
				"/api/v1/networks/*/**").excludePathPatterns("/api/networks/*/claim", "/api/v1/networks/*/claim");
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		// before the handler runs, so that a refusal carries them too
		if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables
				&& variables.get("id") instanceof String id) {
			authorizer.linkEnds(id).ifPresent(end -> announce(response, end));
		}
		return true;
	}

	private static void announce(HttpServletResponse response, Instant end) {
		response.setHeader("Deprecation", "@" + end.minus(GRACE).getEpochSecond());
		response.setHeader("Sunset", HTTP_DATE.format(end.atOffset(ZoneOffset.UTC)));
		response.addHeader("Link", NOTE);
	}
}
