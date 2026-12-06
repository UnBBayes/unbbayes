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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * The jar serves the editor (#782): its files, index.html for its routes, and never the editor for
 * the service's own paths. The editor here is a stand-in in src/test/resources/static.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClientResourcesTest {

	private static final String INDEX_MARKER = "unbbayes-test-client";

	@Autowired
	private Environment environment;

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

	@Test
	void filesAreServedAndMissingFilesAreNotFound() throws Exception {
		HttpResponse<String> asset = get("/assets/app.js");
		assertEquals(200, asset.statusCode());
		assertTrue(asset.body().contains("unbbayes-test-asset"));
		assertEquals(404, get("/assets/missing.js").statusCode());
		assertEquals(404, get("/favicon.ico").statusCode());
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
