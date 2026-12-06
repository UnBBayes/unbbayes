package unbbayes.web;

import java.io.IOException;
import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the editor (web/client, built into the jar's {@code static/} by {@code -Pclient}; issue
 * #782). Its files are served as they are; any other path without a file extension is a route of
 * the editor, such as {@code /networks/abc}, and gets {@code index.html}. The service's own paths
 * never fall back: an unknown {@code /api/...} stays a 404.
 */
@Configuration
public class ClientResources implements WebMvcConfigurer {

	/** Path prefixes of the service, without the leading slash: never answered with the editor. */
	static final List<String> SERVICE_PATHS = List.of("api", "ws", "actuator", "v3", "swagger-ui");

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler("/**").addResourceLocations("classpath:/static/").resourceChain(true)
				.addResolver(new EditorRoutes());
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
