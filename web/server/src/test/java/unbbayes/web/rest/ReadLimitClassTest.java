package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * The default read-burst has room for a class of 30 behind one address that opens and exports a network
 * at once (#3778). The slow refill keeps the clock from making room that the burst doesn't have.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "unbbayes.web.limits.reads-per-second=1")
class ReadLimitClassTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	@Test
	void aClassOfThirtyOpensAndExportsAtOnce() throws Exception {
		String base = "http://localhost:" + environment.getRequiredProperty("local.server.port") + "/api/v1/networks";
		String id = new JSONObject(http.send(HttpRequest.newBuilder(URI.create(base))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
				HttpResponse.BodyHandlers.ofString()).body()).getString("id");
		List<CompletableFuture<HttpResponse<String>>> calls = new ArrayList<>();
		for (int student = 0; student < 30; student++) {
			for (String path : new String[] { "/" + id, "/" + id + "/export" }) {
				calls.add(http.sendAsync(HttpRequest.newBuilder(URI.create(base + path)).build(),
						HttpResponse.BodyHandlers.ofString()));
			}
		}
		for (CompletableFuture<HttpResponse<String>> call : calls) {
			HttpResponse<String> response = call.get();
			assertEquals(200, response.statusCode(), response.uri() + ": " + response.body());
		}
	}
}
