package unbbayes.web.rest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * REST API v1 (ADR #1315, docs/design/rest-v1.md, rollout item 1, #1463): the versioned contract's switch
 * and its OpenAPI document.
 * <ul>
 * <li>{@code unbbayes.web.api.v1.enabled} (default {@code true}): self-hosted and CI servers serve
 * {@code /api/v1}; the public instance has it on only together with sign-in (§7, #3696). Off, every
 * {@code /api/v1/...} path answers 404 {@code not_found}, as if it did not exist, and so does its document
 * (the v1 group is not registered, {@code /v3/api-docs/v1} answers 404, and the default document leaves
 * the v1 paths out). The switch is enforced twice, so no spelling of a path gets around it: a filter on
 * the decoded, normalised path the servlet container routes on ({@link #routedPath}), and an interceptor
 * on the handler pattern Spring MVC actually matched.</li>
 * <li>The OpenAPI document of the {@code /api/v1} paths only, served at {@code /api/v1/openapi.json}
 * and checked in at {@code web/server/api/openapi-v1.json} (OpenApiV1DocumentTest keeps them equal; CI
 * runs oasdiff on the checked-in file). Its keys are sorted and its server is the relative {@code /}, so
 * the same code always gives the same bytes.</li>
 * </ul>
 * The 1.0 guards apply to v1 unchanged: the limits filter covers every {@code /api/} path (#1263), and
 * list-networks (#1332) and allow-delete (#1261) live in the network service, behind both paths.
 */
@Configuration
public class ApiV1 {

	/** The name of the personal access token in the document. */
	private static final String TOKEN = "accessToken";

	/** The path prefix of the versioned contract. */
	public static final String PREFIX = "/api/v1";

	/** The springdoc group, and so {@code /v3/api-docs/v1}. */
	static final String GROUP = "v1";

	/** springdoc's own URL for the v1 group's document. */
	static final String GROUP_DOCS = "/v3/api-docs/" + GROUP;

	/**
	 * The path a request is routed on: the servlet path and path info, which the container has already
	 * decoded ({@code %2e}), stripped of path parameters ({@code ;x=1}) and normalised ({@code //},
	 * {@code /./}, {@code /../}). Unlike {@code getRequestURI()}, no spelling of a v1 path differs here.
	 */
	public static String routedPath(HttpServletRequest request) {
		String servletPath = request.getServletPath();
		String pathInfo = request.getPathInfo();
		String path = (servletPath == null ? "" : servletPath) + (pathInfo == null ? "" : pathInfo);
		return path.isEmpty() ? "/" : path;
	}

	/** Whether a request is for REST v1 or its document, by its routed path. */
	public static boolean isV1(HttpServletRequest request) {
		String path = routedPath(request);
		return under(path, PREFIX) || under(path, GROUP_DOCS);
	}

	private static boolean under(String path, String prefix) {
		return path.equals(prefix) || path.startsWith(prefix + "/") || path.startsWith(prefix + ".");
	}

	@Bean
	@ConditionalOnProperty(name = "unbbayes.web.api.v1.enabled", havingValue = "true", matchIfMissing = true)
	GroupedOpenApi apiV1Group() {
		return GroupedOpenApi.builder().group(GROUP).pathsToMatch(PREFIX + "/**")
				.addOpenApiCustomizer(stableServers()).addOpenApiCustomizer(describe())
				.addOpenApiCustomizer(errorCodes()).build();
	}

	/**
	 * The contract's name and version. The version is the API's major version, not the server's
	 * release, so a release that leaves the API as it is leaves the document unchanged.
	 */
	static OpenApiCustomizer describe() {
		return openApi -> openApi.info(new Info().title("UnBBayes REST API").version("1")
				.description("The public, versioned contract of the UnBBayes web service (ADR #1315). "
						+ "Breaking changes go to /api/v2; see docs/design/rest-v1.md."))
				// either nothing or a token (#1352)
				.addSecurityItem(new SecurityRequirement()).addSecurityItem(new SecurityRequirement().addList(TOKEN))
				.schemaRequirement(TOKEN, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")
						.description("On a server with sign-in, a personal access token, ubb_pat_..., made on the account "
								+ "page. Its scope is read, or write, which includes read; for anything else it answers 403 "
								+ "forbidden_role. One that is wrong, expired or revoked answers 401 unauthenticated, and never "
								+ "as if it were not there. A server without sign-in ignores it."));
	}

	/**
	 * Publishes the error code registry, {@link ErrorCodes#CODES}, as the enum of {@code ApiError.code}
	 * (ADR #1315 section 3, #1464): a removed code is then a breaking change oasdiff catches.
	 */
	@SuppressWarnings("unchecked")
	static OpenApiCustomizer errorCodes() {
		return openApi -> {
			if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
				return;
			}
			io.swagger.v3.oas.models.media.Schema<?> error = openApi.getComponents().getSchemas().get("ApiError");
			if (error != null && error.getProperties() != null && error.getProperties().get("code") != null) {
				((io.swagger.v3.oas.models.media.Schema<String>) error.getProperties().get("code"))
						.setEnum(new java.util.ArrayList<>(ErrorCodes.CODES));
			}
		};
	}

	/** A relative server, not the host and port this server happens to run on, so the document is stable. */
	static OpenApiCustomizer stableServers() {
		return openApi -> openApi.setServers(List.of(new Server().url("/").description("This server")));
	}

	@Bean
	FilterRegistrationBean<Switch> apiV1Switch(@Value("${unbbayes.web.api.v1.enabled:true}") boolean enabled) {
		FilterRegistrationBean<Switch> registration = new FilterRegistrationBean<>(new Switch(enabled));
		// before every other filter, so nothing else sees a v1 request when v1 is off
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
		return registration;
	}

	/** With v1 off, the default document (/v3/api-docs) leaves the v1 paths out too. */
	@Bean
	@ConditionalOnProperty(name = "unbbayes.web.api.v1.enabled", havingValue = "false")
	OpenApiCustomizer hideV1WhenOff() {
		return openApi -> {
			if (openApi.getPaths() != null) {
				openApi.getPaths().keySet().removeIf(path -> under(path, PREFIX));
			}
		};
	}

	/**
	 * The second lock: whatever the filter let through, a request Spring MVC matched to a v1 handler
	 * pattern is refused while v1 is off.
	 */
	@Bean
	WebMvcConfigurer apiV1Interceptor(@Value("${unbbayes.web.api.v1.enabled:true}") boolean enabled) {
		return new WebMvcConfigurer() {
			@Override
			public void addInterceptors(InterceptorRegistry registry) {
				if (!enabled) {
					registry.addInterceptor(new HandlerInterceptor() {
						@Override
						public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
								throws IOException {
							Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
							if (pattern != null && under(pattern.toString(), PREFIX)) {
								notFound(response);
								return false;
							}
							return true;
						}
					}).order(Ordered.HIGHEST_PRECEDENCE);
				}
			}
		};
	}

	/** The answer for a v1 path while v1 is off. */
	static void notFound(HttpServletResponse response) throws IOException {
		response.setStatus(HttpServletResponse.SC_NOT_FOUND);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write("{\"code\":\"not_found\",\"message\":\"REST API v1 is off on this server\","
				+ "\"hint\":\"The unversioned /api/networks serves the web editor; v1 needs unbbayes.web.api.v1.enabled=true.\"}");
	}

	/** Answers 404 for every /api/v1 path when v1 is off. */
	static final class Switch extends OncePerRequestFilter {
		private final boolean enabled;

		Switch(boolean enabled) {
			this.enabled = enabled;
		}

		@Override
		protected boolean shouldNotFilter(HttpServletRequest request) {
			return enabled || !isV1(request);
		}

		@Override
		protected boolean shouldNotFilterErrorDispatch() {
			// an error page for a v1 path must not show what the path would have answered
			return false;
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws IOException, ServletException {
			notFound(response);
		}
	}

	/** {@code /api/v1/openapi.json}: the v1 group's document, which springdoc serves at /v3/api-docs/v1. */
	@Controller
	static class Document {
		@GetMapping(PREFIX + "/openapi.json")
		String openApi() {
			return "forward:/v3/api-docs/" + GROUP;
		}
	}
}
