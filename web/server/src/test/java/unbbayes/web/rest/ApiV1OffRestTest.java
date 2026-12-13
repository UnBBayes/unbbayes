package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * {@code unbbayes.web.api.v1.enabled=false}, as the public instance runs until Web 1.2.0 (ADR #1315 §7,
 * #1463): every /api/v1 path answers 404 not_found, however it is spelled, its document included (also at
 * springdoc's /v3/api-docs/v1), /api/info lists no version,
 * and the editor's unversioned API keeps working.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.api.v1.enabled=false")
class ApiV1OffRestTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private String base() {
		return "http://localhost:" + environment.getRequiredProperty("local.server.port");
	}

	private HttpResponse<String> get(String path) throws Exception {
		return http.send(HttpRequest.newBuilder(URI.create(base() + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void v1PathsAreNotFound() throws Exception {
		for (String path : new String[] { "/api/v1/networks", "/api/v1/networks/abc", "/api/v1/openapi.json", "/api/v1" }) {
			HttpResponse<String> response = get(path);
			assertEquals(404, response.statusCode(), path + ": " + response.body());
			assertEquals("not_found", new JSONObject(response.body()).getString("code"), path);
		}
	}

	@Test
	void v1sDocumentIsNotServedAnywhere() throws Exception {
		HttpResponse<String> group = get("/v3/api-docs/v1");
		assertEquals(404, group.statusCode(), group.body());
		HttpResponse<String> all = get("/v3/api-docs");
		assertEquals(200, all.statusCode(), all.body());
		assertFalse(all.body().contains("/api/v1"), "the default document leaves the v1 paths out");
		assertTrue(all.body().contains("/api/networks"), "the editor's API is still documented");
	}

	/**
	 * No spelling of a v1 path gets around the switch (review of #1633): path parameters, doubled
	 * slashes, encoded dots and slashes, dot segments and an encoded letter all answer 404 (or the
	 * container's 400 for an encoded slash), never a v1 answer, and a create through them makes nothing.
	 */
	@Test
	void noSpellingOfAV1PathGetsAroundTheSwitch() throws Exception {
		String[] paths = { "/api/v1;x=1/networks", "/api;x=1/v1/networks", "/api/v1/networks;x=1", "//api/v1/networks",
				"/api//v1/networks", "/api/v1//networks", "/api/%2e/v1/networks", "/api/v1/%2e/networks",
				"/api/x/%2e%2e/v1/networks", "/api/v1/../v1/networks", "/api%2Fv1/networks", "/api/v1%2Fnetworks",
				"/%61pi/v1/networks", "/api/%761/networks", "/api/v1/openapi.json;x=1", "/v3/api-docs/v1;x=1",
				"/v3/api-docs//v1", "/v3/api-docs/%761" };
		for (String path : paths) {
			HttpResponse<String> read = get(path);
			assertTrue(read.statusCode() == 404 || read.statusCode() == 400, path + " answered " + read.statusCode() + ": " + read.body());
			assertFalse(read.body().contains("\"networks\"") || read.body().contains("\"openapi\""), path + " leaked: " + read.body());
			HttpResponse<String> create = http.send(HttpRequest.newBuilder(URI.create(base() + path))
					.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Bypass\"}"))
					.build(), HttpResponse.BodyHandlers.ofString());
			assertTrue(create.statusCode() == 404 || create.statusCode() == 400, "POST " + path + " answered " + create.statusCode());
		}
		assertFalse(get("/api/networks").body().contains("Bypass"), "no network was created through a v1 spelling");
	}

	@Test
	void theEditorsApiAndInfoStillWork() throws Exception {
		assertEquals(200, get("/api/networks").statusCode());
		JSONObject info = new JSONObject(get("/api/info").body());
		assertTrue(info.getJSONObject("api").getJSONArray("versions").isEmpty(), info.toString());
	}
}
