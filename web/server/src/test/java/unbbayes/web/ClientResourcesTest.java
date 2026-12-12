package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;
import org.springframework.web.servlet.resource.CachingResourceResolver;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

/**
 * The jar serves the editor (#782): its files, index.html for its routes, and never the editor for
 * the service's own paths. The editor here is a stand-in in src/test/resources/static.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClientResourcesTest {

	private static final String INDEX_MARKER = "unbbayes-test-client";

	@Autowired
	private Environment environment;

	@Autowired
	@Qualifier("resourceHandlerMapping")
	private HandlerMapping resourceHandlerMapping;

	@Autowired(required = false)
	private CacheManager cacheManager;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> get(String path) throws Exception {
		String port = environment.getRequiredProperty("local.server.port");
		return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
	}

	private void assertIndex(String path) throws Exception {
		HttpResponse<String> response = get(path);
		assertEquals(200, response.statusCode(), path);
		assertTrue(response.body().contains(INDEX_MARKER), path + ": " + response.body());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("text/html"), path);
	}

	@Test
	void theRootAndEditorRoutesGetIndexHtml() throws Exception {
		assertIndex("/");
		assertIndex("/index.html");
		assertIndex("/networks/abc");
		assertIndex("/networks/abc/cpt/Rain");
	}

	/**
	 * Made-up routes must not pile up in memory (Uber TL, #783): the resource chain's cache is off,
	 * so the handler has no caching resolver and Spring's resource cache never fills.
	 */
	@Test
	void madeUpRoutesAreNotCached() throws Exception {
		for (int i = 0; i < 50; i++) {
			assertIndex("/made-up-route-" + i);
		}
		ResourceHttpRequestHandler handler = (ResourceHttpRequestHandler) ((SimpleUrlHandlerMapping) resourceHandlerMapping)
				.getUrlMap().get("/**");
		assertTrue(handler.getResourceResolvers().stream().anyMatch(r -> r instanceof ClientResources.EditorRoutes),
				handler.getResourceResolvers().toString());
		assertFalse(handler.getResourceResolvers().stream().anyMatch(r -> r instanceof CachingResourceResolver),
				handler.getResourceResolvers().toString());
		Cache cache = cacheManager == null ? null : cacheManager.getCache("spring-resource-chain-cache");
		assertTrue(cache == null || ((ConcurrentMapCache) cache).getNativeCache().isEmpty());
	}

	@Test
	void indexHtmlAlwaysRevalidatesAndAssetsDoNot() throws Exception {
		for (String path : new String[] { "/", "/index.html", "/networks/abc" }) {
			assertEquals("no-cache", get(path).headers().firstValue("Cache-Control").orElse(null), path);
		}
		assertFalse("no-cache".equals(get("/assets/app.js").headers().firstValue("Cache-Control").orElse(null)));
		assertFalse("no-cache".equals(get("/api/info").headers().firstValue("Cache-Control").orElse(null)));
	}

	@Test
	void filesAreServedAndMissingFilesAreNotFound() throws Exception {
		HttpResponse<String> asset = get("/assets/app.js");
		assertEquals(200, asset.statusCode());
		assertTrue(asset.body().contains("unbbayes-test-asset"));
		assertEquals(404, get("/assets/missing.js").statusCode());
		// a root file nobody ships: the real client (bundled by -Pclient, as the release build does)
		// has favicon.ico since #952, so that name is served there and can't stand for "missing"
		assertEquals(404, get("/no-such-file.ico").statusCode());
	}

	@Test
	void theServicePathsNeverFallBackToTheEditor() throws Exception {
		for (String path : new String[] { "/api/nope", "/api", "/actuator/nope", "/ws/nope", "/v3/nope" }) {
			HttpResponse<String> response = get(path);
			assertEquals(404, response.statusCode(), path);
			assertFalse(response.body().contains(INDEX_MARKER), path);
		}
		assertEquals(200, get("/api/info").statusCode());
		assertEquals(200, get("/actuator/health").statusCode());
	}

	@Test
	void editorRoutesAreToldApartFromServicePathsAndFiles() {
		assertTrue(ClientResources.isEditorRoute(""));
		assertTrue(ClientResources.isEditorRoute("networks/abc"));
		assertTrue(ClientResources.isEditorRoute("apiary"));
		assertFalse(ClientResources.isEditorRoute("api"));
		assertFalse(ClientResources.isEditorRoute("api/networks"));
		assertFalse(ClientResources.isEditorRoute("swagger-ui/index"));
		assertFalse(ClientResources.isEditorRoute("assets/app.js"));
	}
}
