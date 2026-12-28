package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/** The safety limits seen from outside (#1263): the network cap answers 507, creating too fast 429. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.limits.networks=3", "unbbayes.web.limits.create-per-minute=4",
				"unbbayes.web.limits.address.create-burst=4" })
class SafetyLimitsRestTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> create() throws Exception {
		return create("/api/networks");
	}

	private HttpResponse<String> create(String path) throws Exception {
		URI uri = URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path);
		return http.send(HttpRequest.newBuilder(uri).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{}")).build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void theNetworkCapAnswers507ThenTheCreateRateAnswers429WithRetryAfter() throws Exception {
		for (int i = 0; i < 3; i++) {
			assertEquals(201, create().statusCode());
		}
		HttpResponse<String> full = create();
		assertEquals(507, full.statusCode(), full.body());
		assertEquals("network_limit", new JSONObject(full.body()).getString("code"));
		// the fourth try used the last create token of four; the fifth is too fast
		HttpResponse<String> fast = create();
		assertEquals(429, fast.statusCode(), fast.body());
		assertNotNull(fast.headers().firstValue("Retry-After").orElse(null));
		assertTrue(Long.parseLong(fast.headers().firstValue("Retry-After").get()) >= 1);
		// the limit is in the service, not on the URL's spelling: a path parameter reaches the same
		// controller, so the same limit
		HttpResponse<String> matrix = create("/api/networks;x=1");
		assertEquals(429, matrix.statusCode(), matrix.body());
		assertEquals("rate_limited", new JSONObject(matrix.body()).getString("code"));
		// a trailing slash matches no endpoint at all, so it cannot create past the limit either
		HttpResponse<String> slash = create("/api/networks/");
		assertTrue(slash.statusCode() == 429 || slash.statusCode() == 404, slash.statusCode() + " " + slash.body());
	}
}
