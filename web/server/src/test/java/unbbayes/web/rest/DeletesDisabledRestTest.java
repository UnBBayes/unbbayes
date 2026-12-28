package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
 * {@code unbbayes.web.allow-delete=with-sign-in} (#3434) while sign-in is off, as the public server runs (#1261): DELETE
 * answers 403 {@code deletes_disabled}, the network stays, and /api/info tells the start page to
 * hide Delete.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.allow-delete=with-sign-in")
class DeletesDisabledRestTest {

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

	@Test
	void deleteIsRefusedAndTheNetworkStays() throws Exception {
		HttpResponse<String> created = send(request("/api/networks").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Kept\"}")).build());
		String id = new JSONObject(created.body()).getString("id");

		HttpResponse<String> refused = send(request("/api/networks/" + id).DELETE().build());
		assertEquals(403, refused.statusCode(), refused.body());
		assertEquals("deletes_disabled", new JSONObject(refused.body()).getString("code"));
		assertEquals(200, send(request("/api/networks/" + id).GET().build()).statusCode());
		assertFalse(new JSONObject(send(request("/api/info").GET().build()).body()).getBoolean("deleteAllowed"));
	}

	@Test
	void infoCountsTheStoredNetworksAndNamesTheLimit() throws Exception {
		long before = new JSONObject(send(request("/api/info").GET().build()).body()).getLong("networkCount");
		send(request("/api/networks").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Counted\"}")).build());
		JSONObject info = new JSONObject(send(request("/api/info").GET().build()).body());
		assertEquals(before + 1, info.getLong("networkCount"));
		assertEquals(200, info.getLong("networkLimit"));
	}
}
