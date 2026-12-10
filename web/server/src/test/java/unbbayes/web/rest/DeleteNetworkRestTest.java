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
		String id = new JSONObject(created.body()).getString("id");

		HttpResponse<String> deleted = send(request("/api/networks/" + id).DELETE().build());
		assertEquals(204, deleted.statusCode(), deleted.body());
		assertEquals(404, send(request("/api/networks/" + id).GET().build()).statusCode());
		HttpResponse<String> again = send(request("/api/networks/" + id).DELETE().build());
		assertEquals(404, again.statusCode());
		assertEquals("unknown_network", new JSONObject(again.body()).getString("code"));
		assertEquals(false, send(request("/api/networks").GET().build()).body().contains(id));
		assertEquals(true, new JSONObject(send(request("/api/info").GET().build()).body()).getBoolean("deleteAllowed"));
	}
}
