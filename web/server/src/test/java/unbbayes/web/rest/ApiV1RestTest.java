package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;

/**
 * REST API v1 (ADR #1315, #1463): the network API under /api/v1, with the guards the 1.0 API has on a
 * server without login. Run here as the public instance's settings would be if v1 were on:
 * allow-delete=false (#1261) and list-networks=gallery (#1332); the limits filter (#1263) covers every
 * /api/ path, and SafetyLimitsRestTest checks it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.allow-delete=false", "unbbayes.web.list-networks=gallery" })
class ApiV1RestTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(
				URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path));
	}

	private HttpResponse<String> send(HttpRequest request) throws Exception {
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> create(String base, String name) throws Exception {
		return send(request(base).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(new JSONObject().put("name", name).toString())).build());
	}

	@Test
	void aV1CallGetsAV1LocationAndTheNetworkReadsUnderBothPaths() throws Exception {
		HttpResponse<String> created = create("/api/v1/networks", "Versioned");
		assertEquals(201, created.statusCode(), created.body());
		String id = new JSONObject(created.body()).getString("id");
		assertEquals("/api/v1/networks/" + id, created.headers().firstValue("Location").orElse(null));
		assertEquals(200, send(request("/api/v1/networks/" + id).GET().build()).statusCode());
		assertEquals(200, send(request("/api/networks/" + id).GET().build()).statusCode());
	}

	@Test
	void theUnversionedApiStaysAsItWas() throws Exception {
		HttpResponse<String> created = create("/api/networks", "Unversioned");
		assertEquals(201, created.statusCode(), created.body());
		String id = new JSONObject(created.body()).getString("id");
		assertEquals("/api/networks/" + id, created.headers().firstValue("Location").orElse(null));
	}

	@Test
	void v1KeepsTheDeleteGuard() throws Exception {
		String id = new JSONObject(create("/api/v1/networks", "Kept").body()).getString("id");
		HttpResponse<String> refused = send(request("/api/v1/networks/" + id).DELETE().build());
		assertEquals(403, refused.statusCode(), refused.body());
		assertEquals("deletes_disabled", new JSONObject(refused.body()).getString("code"));
		assertEquals(200, send(request("/api/v1/networks/" + id).GET().build()).statusCode());
	}

	@Test
	void v1KeepsTheListGuard() throws Exception {
		String id = new JSONObject(create("/api/v1/networks", "Unlisted").body()).getString("id");
		HttpResponse<String> list = send(request("/api/v1/networks").GET().build());
		assertEquals(200, list.statusCode(), list.body());
		assertFalse(list.body().contains(id), "a network outside the gallery is not listed: " + list.body());
		assertEquals(list.body(), send(request("/api/networks").GET().build()).body(), "the same list on both paths");
	}

	@Test
	void infoListsTheVersionsAndOnlyTheActionsTheServerRuns() throws Exception {
		JSONObject info = new JSONObject(send(request("/api/info").GET().build()).body());
		assertEquals(List.of("v1"), info.getJSONObject("api").getJSONArray("versions").toList());
		JSONArray actions = info.getJSONArray("actions");
		assertTrue(actions.length() > 20, actions.toString());
		for (String refused : NetworkService.REFUSED) {
			assertFalse(actions.toList().contains(refused), refused + " is refused, so not advertised: " + actions);
		}
		assertTrue(actions.toList().contains("describe_network"), actions.toString());
	}
}
