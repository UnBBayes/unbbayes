package unbbayes.web;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.resource.PathResourceResolver;

import unbbayes.web.auth.AuthProperties;

/**
 * Serves the editor (web/client, built into the jar's {@code static/} by {@code -Pclient}; issue
 * #782). Its files are served as they are; any other path without a file extension is a route of
 * the editor, such as {@code /networks/abc}, and gets {@code index.html}. The service's own paths
 * never fall back: an unknown {@code /api/...} stays a 404.
 * <p>
 * The resource chain's cache is off: with the fallback, every made-up route would resolve to
 * index.html and add an entry to that unbounded cache. {@code index.html} is sent with
 * {@code Cache-Control: no-store}, so a browser never keeps one that points to assets another jar
 * had; the hashed files under {@code assets/} may be cached.
 */
@Configuration
public class ClientResources implements WebMvcConfigurer {

	/** Path prefixes of the service, without the leading slash: never answered with the editor. */
	static final List<String> SERVICE_PATHS = List.of("api", "ws", "actuator", "v3", "swagger-ui");

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		// resourceChain(false): no CachingResourceResolver, whose cache would grow with every route asked for
		registry.addResourceHandler("/**").addResourceLocations("classpath:/static/").resourceChain(false)
				.addResolver(new EditorRoutes());
	}

	/**
	 * {@code Cache-Control: no-store} on whatever answers an editor route, which is index.html.
	 * {@code no-cache} is not enough: the file is dated as the jar's entry, so after a return to an
	 * older release the server would answer the browser's "has it changed since" with 304, and the
	 * browser would keep a start page that names files the older jar does not have.
	 */
	@Bean
	public FilterRegistrationBean<OncePerRequestFilter> indexIsNotStored() {
		OncePerRequestFilter filter = new OncePerRequestFilter() {
			@Override
			protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
					throws ServletException, IOException {
				String path = request.getRequestURI().substring(request.getContextPath().length());
				String relative = path.startsWith("/") ? path.substring(1) : path;
				if (isEditorRoute(relative) || relative.equals("index.html")) {
					response.setHeader("Cache-Control", isServerPage(path) ? "no-cache" : "no-store");
				}
				chain.doFilter(request, response);
			}
		};
		FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(filter);
		registration.addUrlPatterns("/*");
		return registration;
	}

	/**
	 * True for the pages the server writes itself, which look like editor routes: the privacy notice
	 * and the terms. They name no file of the editor, so a browser may keep them and ask again.
	 */
	private static boolean isServerPage(String path) {
		for (String page : List.of(AuthProperties.OWN_NOTICE, AuthProperties.OWN_TERMS)) {
			if (path.equals(page) || path.equals(page + "/")) {
				return true;
			}
		}
		return false;
	}

	/** True if {@code path} (no leading slash) may be a route of the editor. */
	static boolean isEditorRoute(String path) {
		for (String prefix : SERVICE_PATHS) {
			if (path.equals(prefix) || path.startsWith(prefix + "/")) {
				return false;
			}
		}
		String last = path.substring(path.lastIndexOf('/') + 1);
		return !last.contains(".");
	}

	/** Files first; an editor route without a file gets index.html. */
	static final class EditorRoutes extends PathResourceResolver {
		@Override
		protected Resource getResource(String resourcePath, Resource location) throws IOException {
			Resource file = super.getResource(resourcePath, location);
			if (file != null) {
				return file;
			}
			if (!isEditorRoute(resourcePath)) {
				return null;
			}
			Resource index = location.createRelative("index.html");
			return index.exists() && index.isReadable() ? index : null;
		}
	}
}
