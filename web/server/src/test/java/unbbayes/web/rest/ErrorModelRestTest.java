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
import org.springframework.http.ResponseEntity;

/**
 * The v1 error model (ADR #1315 section 3, #1464): a failed action names itself in {@code action}; an
 * error about the network does not; {@code details} is left out when empty; a 429 and a 503 carry
 * {@code Retry-After} and the same number in {@code details.retryAfterSeconds}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.limits.create-per-minute=1", "unbbayes.web.limits.address.create-burst=1" })
class ErrorModelRestTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(
				URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path));
	}

	private HttpResponse<String> post(String path, String json) throws Exception {
		return http.send(request(path).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void aFailedActionNamesItselfAndANetworkErrorDoesNot() throws Exception {
		HttpResponse<String> created = post("/api/v1/networks", "{\"name\":\"Errors\"}");
		assertEquals(201, created.statusCode(), created.body());
		String id = new JSONObject(created.body()).getString("id");

		HttpResponse<String> failed = post("/api/v1/networks/" + id + "/query", "{\"targets\":[\"Nope\"]}");
		assertEquals(400, failed.statusCode(), failed.body());
		JSONObject error = new JSONObject(failed.body());
		assertEquals("unknown_node", error.getString("code"));
		assertEquals("query", error.getString("action"));
		assertFalse(error.has("details"), "no details for this code: " + error);

		HttpResponse<String> unknown = post("/api/v1/networks/no-such-network/query", "{\"targets\":[\"A\"]}");
		assertEquals(404, unknown.statusCode(), unknown.body());
		assertFalse(new JSONObject(unknown.body()).has("action"), unknown.body());

		// the second create in the minute: 429 with Retry-After, and the same number in details
		HttpResponse<String> limited = post("/api/v1/networks", "{\"name\":\"Second\"}");
		assertEquals(429, limited.statusCode(), limited.body());
		JSONObject body = new JSONObject(limited.body());
		assertEquals("rate_limited", body.getString("code"));
		long seconds = body.getJSONObject("details").getLong("retryAfterSeconds");
		assertTrue(seconds >= 1 && seconds <= 60, limited.body());
		assertEquals(Long.toString(seconds), limited.headers().firstValue("Retry-After").orElse(null));
	}

	@Test
	void aBusyAnswerSaysWhenToTryAgain() {
		ResponseEntity<ApiError> busy = new RestErrorHandler()
				.api(ApiException.of(ErrorCodes.BUSY, "network n is busy", "Try again in a moment."));
		assertEquals(503, busy.getStatusCode().value());
		assertEquals("1", busy.getHeaders().getFirst("Retry-After"));
		assertEquals(1L, busy.getBody().details().get("retryAfterSeconds"));
	}
}
