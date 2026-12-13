package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * REST v1's read path (ADR #1315 section 5, #1466): network ETags and 304, result ETags and 304 on the
 * GET form of read-only actions, the 308 to canonical arguments, 414 for long URLs, and the refusals.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "unbbayes.web.limits.create-per-minute=1000")
class ReadPathRestTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private String base() {
		return "http://localhost:" + environment.getRequiredProperty("local.server.port");
	}

	private HttpResponse<String> get(String path, String... headers) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base() + path)).GET();
		for (int i = 0; i < headers.length; i += 2) {
			builder.header(headers[i], headers[i + 1]);
		}
		return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path, String json) throws Exception {
		return http.send(HttpRequest.newBuilder(URI.create(base() + path)).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private String network() throws Exception {
		return new JSONObject(post("/api/v1/networks", "{\"name\":\"Reads\"}").body()).getString("id");
	}

	static String args(String json) {
		return "?args=" + URLEncoder.encode(json, StandardCharsets.UTF_8).replace("+", "%20");
	}

	@Test
	void aNetworkRevalidatesWithItsVersion() throws Exception {
		String id = network();
		HttpResponse<String> first = get("/api/v1/networks/" + id);
		String etag = first.headers().firstValue("ETag").orElseThrow();
		// "<version>.<engine tag>": a server upgrade never answers 304 with stale bytes (review of #1644)
		assertTrue(etag.matches("\"" + new JSONObject(first.body()).getLong("version") + "\\.[0-9a-f]{8}\""), etag);
		// and the same tag works as If-Match on an edit
		assertEquals(200, http.send(HttpRequest.newBuilder(URI.create(base() + "/api/v1/networks/" + id + "/actions/rename_network"))
				.header("Content-Type", "application/json").header("If-Match", etag)
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Renamed\"}")).build(), HttpResponse.BodyHandlers.ofString())
				.statusCode());
		etag = get("/api/v1/networks/" + id).headers().firstValue("ETag").orElseThrow();
		assertTrue(first.headers().firstValue("Cache-Control").orElse("").contains("no-cache"));
		assertEquals(304, get("/api/v1/networks/" + id, "If-None-Match", etag).statusCode());

		post("/api/v1/networks/" + id + "/actions/add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}");
		HttpResponse<String> moved = get("/api/v1/networks/" + id, "If-None-Match", etag);
		assertEquals(200, moved.statusCode());
		assertNotEquals(etag, moved.headers().firstValue("ETag").orElseThrow());
	}

	@Test
	void aReadOnlyActionHasACacheableGetForm() throws Exception {
		String id = network();
		String path = "/api/v1/networks/" + id + "/actions/describe_network" + args("{}");
		HttpResponse<String> first = get(path);
		assertEquals(200, first.statusCode(), first.body());
		String etag = first.headers().firstValue("ETag").orElseThrow();
		assertTrue(etag.startsWith("\"r"), etag);
		assertEquals("private, no-cache", first.headers().firstValue("Cache-Control").orElse(null).replace("no-cache, private", "private, no-cache"));
		assertEquals(304, get(path, "If-None-Match", etag).statusCode());

		post("/api/v1/networks/" + id + "/actions/add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}");
		HttpResponse<String> after = get(path, "If-None-Match", etag);
		assertEquals(200, after.statusCode(), "a new version is a new result");
		assertNotEquals(etag, after.headers().firstValue("ETag").orElseThrow());
		assertEquals(1, new JSONObject(after.body()).getJSONObject("data").getJSONArray("nodes").length());

		HttpResponse<String> before = get("/api/v1/networks/" + id + "/actions/describe_network" + args("{}") + "&version=1");
		assertEquals(0, new JSONObject(before.body()).getJSONObject("data").getJSONArray("nodes").length());
	}

	@Test
	void argumentsRedirectToTheirCanonicalForm() throws Exception {
		String id = network();
		String path = "/api/v1/networks/" + id + "/actions/describe_network";
		HttpResponse<String> redirect = get(path + args("{ \"b\": 1.50, \"a\": [ ] }"));
		assertEquals(308, redirect.statusCode(), redirect.body());
		assertEquals(path + args("{\"a\":[],\"b\":1.5}"), redirect.headers().firstValue("Location").orElse(null));
		assertEquals(308, get(path).statusCode(), "no args is {}");

		HttpResponse<String> big = get(path + args("{\"n\":9007199254740993}"));
		assertEquals(400, big.statusCode(), big.body());
		assertEquals("non_canonical_args", new JSONObject(big.body()).getString("code"));
		assertEquals("invalid_arguments", new JSONObject(get(path + args("{'a':1}")).body()).getString("code"));
		assertEquals("not_allowed", new JSONObject(get("/api/v1/networks/" + id + "/actions/add_node" + args("{}")).body())
				.getString("code"));
		assertEquals(404, get("/api/v1/networks/no-such-network/actions/describe_network" + args("{}")).statusCode());
	}

	/**
	 * The 308's Location comes from the matched path variables, never the request's own text (review of
	 * #1644): odd spellings of the path never give a protocol-relative or off-origin Location.
	 */
	@Test
	void theRedirectNeverLeavesThisOrigin() throws Exception {
		String id = network();
		String canonical = "/api/v1/networks/" + id + "/actions/describe_network" + args("{\"a\":1}");
		String odd = args("{ \"a\" : 1 }");
		String[] paths = { "//api/v1/networks/" + id + "/actions/describe_network" + odd,
				"//evil.example/api/v1/networks/" + id + "/actions/describe_network" + odd,
				"/api/v1;x=1/networks/" + id + "/actions/describe_network" + odd,
				"/api/v1/networks/" + id + ";x=1/actions/describe_network" + odd,
				"/api//v1/networks/" + id + "/actions/describe_network" + odd,
				"/api/v1/networks/" + id + "/actions%2Fdescribe_network" + odd,
				"/api/v1/networks/" + id + "/actions/describe_network" + odd };
		for (String path : paths) {
			HttpResponse<String> response = get(path);
			// a path the API does not route may get the editor's page (200) or an error; only a redirect matters
			if (response.statusCode() == 308) {
				assertEquals(canonical, response.headers().firstValue("Location").orElse(null), path);
			}
			response.headers().firstValue("Location").ifPresent(location -> assertTrue(
					location.startsWith("/") && !location.startsWith("//") && !location.contains("evil"), path + " -> " + location));
		}
	}

	@Test
	void aUrlOver8KiBIs414NotTomcats400() throws Exception {
		String id = network();
		String json = "{\"pad\":\"" + "x".repeat(9000) + "\"}";
		HttpResponse<String> response = get("/api/v1/networks/" + id + "/actions/describe_network" + args(json));
		assertEquals(414, response.statusCode(), response.body());
		assertEquals("uri_too_long", new JSONObject(response.body()).getString("code"));
	}
}
