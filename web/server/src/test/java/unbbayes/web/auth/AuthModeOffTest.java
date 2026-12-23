package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * With {@code unbbayes.web.auth.mode=off} (the default) adding Spring Security changed nothing (#1351, login ADR
 * rollout item 1): a state change needs no CSRF token, even one that carries a cookie named like ours; no
 * cookie is set; and none of the headers Spring Security adds by default appears, so the static assets, the
 * gallery and the REST v1 ETag responses are exactly as before.
 */
// its own application context (the create limit differs), so the networks it makes do not count against the
// per-minute creation limit that other tests share
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.limits.create-per-minute=1000")
class AuthModeOffTest {

	/** Headers Spring Security adds when its defaults are on; none may show up here. */
	private static final List<String> SECURITY_HEADERS = List.of("x-frame-options", "x-content-type-options",
			"x-xss-protection", "pragma", "expires", "strict-transport-security");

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

	private static void assertUntouched(HttpResponse<String> response) {
		for (String header : SECURITY_HEADERS) {
			assertTrue(response.headers().firstValue(header).isEmpty(),
					header + " on " + response.uri() + ": " + response.headers().map());
		}
		assertTrue(response.headers().allValues("set-cookie").isEmpty(), "cookie set: " + response.headers().map());
	}

	@Test
	void theModeIsOffByDefault() {
		assertEquals(AuthMode.OFF, AuthMode.parse(environment.getProperty("unbbayes.web.auth.mode")));
	}

	@Test
	void readsAddNoSecurityHeadersOrCookies() throws Exception {
		for (String path : new String[] { "/actuator/health", "/api/info", "/api/networks", "/v3/api-docs" }) {
			HttpResponse<String> response = send(request(path).GET().build());
			assertEquals(200, response.statusCode(), path);
			assertUntouched(response);
		}
	}

	@Test
	void aCachedReadKeepsItsOwnCacheHeaders() throws Exception {
		HttpResponse<String> created = send(request("/api/v1/networks").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Etag\"}")).build());
		assertEquals(201, created.statusCode(), created.body());
		String id = new JSONObject(created.body()).getString("id");
		HttpResponse<String> read = send(request("/api/v1/networks/" + id).GET().build());
		assertEquals(200, read.statusCode(), read.body());
		assertTrue(read.headers().firstValue("etag").isPresent(), "the ETag is still sent: " + read.headers().map());
		assertUntouched(read);
		// a conditional read still answers 304
		HttpResponse<String> again = send(request("/api/v1/networks/" + id)
				.header("If-None-Match", read.headers().firstValue("etag").get()).GET().build());
		assertEquals(304, again.statusCode());
	}

	@Test
	void aStateChangeNeedsNoCsrfToken() throws Exception {
		HttpResponse<String> created = send(request("/api/networks").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Open\"}")).build());
		assertEquals(201, created.statusCode(), created.body());
		assertUntouched(created);
		String id = new JSONObject(created.body()).getString("id");
		// even with a cookie named like ours, as a browser holding one from another server would send
		HttpResponse<String> withCookie = send(request("/api/networks").header("Content-Type", "application/json")
				.header("Cookie", "__Host-ubb_session=x").POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"B\"}"))
				.build());
		assertEquals(201, withCookie.statusCode(), withCookie.body());
		assertEquals(404, send(request("/api/networks/nope").DELETE().build()).statusCode());
		assertEquals(200, send(request("/api/networks/" + id).GET().build()).statusCode());
	}

	@Test
	void thereIsNoSignIn() throws Exception {
		assertTrue(!new JSONObject(send(request("/api/info").GET().build()).body()).has("signIn"));
		assertEquals(404, send(request("/api/account").GET().build()).statusCode());
	}
}
