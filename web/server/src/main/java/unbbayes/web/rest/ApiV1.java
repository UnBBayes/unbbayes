package unbbayes.web.rest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.filter.OncePerRequestFilter;

import io.swagger.v3.oas.models.info.Info;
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
 * {@code /api/v1}; the public instance turns it off until Web 1.2.0 brings login (§7). Off, every
 * {@code /api/v1/...} path answers 404 {@code not_found}, as if it did not exist.</li>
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

	/** The path prefix of the versioned contract. */
	public static final String PREFIX = "/api/v1";

	/** The springdoc group, and so {@code /v3/api-docs/v1}. */
	static final String GROUP = "v1";

	@Bean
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
		return openApi -> openApi.setInfo(new Info().title("UnBBayes REST API").version("1")
				.description("The public, versioned contract of the UnBBayes web service (ADR #1315). "
						+ "Breaking changes go to /api/v2; see docs/design/rest-v1.md."));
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
	OncePerRequestFilter apiV1Switch(@Value("${unbbayes.web.api.v1.enabled:true}") boolean enabled) {
		return new Switch(enabled);
	}

	/** Answers 404 for every /api/v1 path when v1 is off. */
	static final class Switch extends OncePerRequestFilter {
		private final boolean enabled;

		Switch(boolean enabled) {
			this.enabled = enabled;
		}

		@Override
		protected boolean shouldNotFilter(HttpServletRequest request) {
			String path = request.getRequestURI();
			return enabled || !(path.equals(PREFIX) || path.startsWith(PREFIX + "/"));
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws IOException, ServletException {
			response.setStatus(HttpServletResponse.SC_NOT_FOUND);
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.setCharacterEncoding(StandardCharsets.UTF_8.name());
			response.getWriter().write("{\"code\":\"not_found\",\"message\":\"REST API v1 is off on this server\","
					+ "\"hint\":\"The unversioned /api/networks serves the web editor; v1 needs unbbayes.web.api.v1.enabled=true.\"}");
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
