package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * The reads-per-second / read-burst bucket (ADR #1315 section 5, #1466): reads that reach the network
 * spend it and answer 429 with Retry-After once it is empty; a 304 and a memo hit are free.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.limits.reads-per-second=1", "unbbayes.web.limits.read-burst=2" })
class ReadLimitRestTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> get(String path, String... headers) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(
				URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path)).GET();
		for (int i = 0; i < headers.length; i += 2) {
			builder.header(headers[i], headers[i + 1]);
		}
		return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void cachedReadsAreFreeAndOthersSpendTheBucket() throws Exception {
		String id = create();
		String path = "/api/v1/networks/" + id + "/actions/";
		HttpResponse<String> first = get(path + "describe_network" + ReadPathRestTest.args("{}"));
		assertEquals(200, first.statusCode(), first.body());
		String etag = first.headers().firstValue("ETag").orElseThrow();
		for (int i = 0; i < 5; i++) {
			assertEquals(304, get(path + "describe_network" + ReadPathRestTest.args("{}"), "If-None-Match", etag).statusCode());
			assertEquals(200, get(path + "describe_network" + ReadPathRestTest.args("{}")).statusCode(), "a memo hit");
		}
		assertEquals(200, get(path + "check_network" + ReadPathRestTest.args("{}")).statusCode(), "the second token");
		HttpResponse<String> limited = get(path + "junction_tree" + ReadPathRestTest.args("{}"));
		assertEquals(429, limited.statusCode(), limited.body());
		assertEquals("rate_limited", new JSONObject(limited.body()).getString("code"));
		assertTrue(limited.headers().firstValue("Retry-After").isPresent());
	}

	/** Opening and exporting take from the same bucket, on both paths; a 304 stays free (#3778). */
	@Test
	void openingAndExportingSpendTheBucket() throws Exception {
		String id = create();
		Thread.sleep(2100); // the other test leaves the bucket empty; it refills at 1 a second
		HttpResponse<String> open = get("/api/v1/networks/" + id);
		assertEquals(200, open.statusCode(), open.body());
		String etag = open.headers().firstValue("ETag").orElseThrow();
		assertEquals(200, get("/api/networks/" + id + "/export").statusCode(), "the second token");
		for (String path : new String[] { "/api/v1/networks/" + id, "/api/networks/" + id,
				"/api/v1/networks/" + id + "/export", "/api/networks/" + id + "/export" }) {
			HttpResponse<String> limited = get(path);
			assertEquals(429, limited.statusCode(), path + ": " + limited.body());
			assertEquals("rate_limited", new JSONObject(limited.body()).getString("code"));
			assertTrue(limited.headers().firstValue("Retry-After").isPresent(), path);
		}
		assertEquals(304, get("/api/v1/networks/" + id, "If-None-Match", etag).statusCode());
	}

	private String create() throws Exception {
		return new JSONObject(http.send(HttpRequest.newBuilder(URI.create("http://localhost:"
				+ environment.getRequiredProperty("local.server.port") + "/api/v1/networks"))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
				HttpResponse.BodyHandlers.ofString()).body()).getString("id");
	}
}
