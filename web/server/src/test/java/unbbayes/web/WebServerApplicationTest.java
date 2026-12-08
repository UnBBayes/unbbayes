package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/** The service starts on a real port, is healthy, and runs on the core's action layer (#715). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebServerApplicationTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> get(String path) throws Exception {
		String port = environment.getRequiredProperty("local.server.port");
		return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void healthIsUp() throws Exception {
		HttpResponse<String> response = get("/actuator/health");
		assertEquals(200, response.statusCode());
		assertEquals("UP", new JSONObject(response.body()).getString("status"));
	}

	@Test
	void infoListsTheActionLayerAndBuffersAreOff() throws Exception {
		HttpResponse<String> response = get("/api/info");
		assertEquals(200, response.statusCode());
		JSONObject info = new JSONObject(response.body());
		JSONArray actions = info.getJSONArray("actions");
		assertTrue(actions.toList().contains("query"), actions.toString());
		assertTrue(actions.toList().contains("set_evidence"), actions.toString());
		assertTrue(info.getBoolean("staticBuffersOff"));
		// the versions come from META-INF/build-info.properties (#973)
		assertEquals(WebVersionTest.pomVersion(), info.getString("version"));
		assertTrue(info.getString("coreVersion").startsWith("4."), info.toString());
	}
}
