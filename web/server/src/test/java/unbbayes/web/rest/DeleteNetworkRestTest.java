package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/** {@code DELETE /api/networks/{id}} (#1261): 204, then the network is gone; 404 for an unknown id. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DeleteNetworkRestTest {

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
	void deleteRemovesTheNetworkAndAnswers404Afterwards() throws Exception {
		HttpResponse<String> created = send(request("/api/networks").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Doomed\"}")).build());
		assertEquals(201, created.statusCode(), created.body());
		JSONObject made = new JSONObject(created.body());
		String id = made.getString("id");
		String token = made.getString("ownerToken");

		// without the owner token, or with a wrong one: 403, and nothing is deleted (#1283)
		HttpResponse<String> anonymous = send(request("/api/networks/" + id).DELETE().build());
		assertEquals(403, anonymous.statusCode());
		assertEquals("not_owner", new JSONObject(anonymous.body()).getString("code"));
		assertEquals(403, send(request("/api/networks/" + id).header("X-Owner-Token", "wrong").DELETE().build()).statusCode());
		assertEquals(200, send(request("/api/networks/" + id).GET().build()).statusCode());

		HttpResponse<String> deleted = send(request("/api/networks/" + id).header("X-Owner-Token", token).DELETE().build());
		assertEquals(204, deleted.statusCode(), deleted.body());
		HttpResponse<String> gone = send(request("/api/networks/" + id).GET().build());
		assertEquals(410, gone.statusCode(), gone.body());
		assertEquals("deleted_network", new JSONObject(gone.body()).getString("code"));
		assertEquals(false, send(request("/api/networks").GET().build()).body().contains(id));

		// restore needs the token too, and brings it back
		assertEquals(403, send(request("/api/networks/" + id + "/restore").POST(HttpRequest.BodyPublishers.noBody()).build())
				.statusCode());
		HttpResponse<String> restored = send(request("/api/networks/" + id + "/restore").header("X-Owner-Token", token)
				.POST(HttpRequest.BodyPublishers.noBody()).build());
		assertEquals(200, restored.statusCode(), restored.body());
		assertEquals(200, send(request("/api/networks/" + id).GET().build()).statusCode());
		assertEquals(true, send(request("/api/networks").GET().build()).body().contains(id));
		assertEquals(409, send(request("/api/networks/" + id + "/restore").header("X-Owner-Token", token)
				.POST(HttpRequest.BodyPublishers.noBody()).build()).statusCode());

		assertEquals(404, send(request("/api/networks/no-such-network").header("X-Owner-Token", token).DELETE().build())
				.statusCode());
		assertEquals(true, new JSONObject(send(request("/api/info").GET().build()).body()).getBoolean("deleteAllowed"));
	}
}
