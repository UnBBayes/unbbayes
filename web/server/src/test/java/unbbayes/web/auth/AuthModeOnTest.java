package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import unbbayes.web.WebServerApplication;

/**
 * {@code unbbayes.web.auth.mode=on} (#1351): the server starts only with a provider and a database; sessions
 * live in the database ({@code SignInTest}); a cookie-authenticated state change needs the CSRF token the server
 * hands out in the {@code __Host-XSRF-TOKEN} cookie, and a bearer request does not; the headers are Spring Security's
 * except that cache headers are left to the responses. Needs Docker, like the PostgreSQL store tests.
 */
class AuthModeOnTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final ConfigurableApplicationContext context = SERVER.context;
	private static final String base = SERVER.base;
	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpRequest.Builder post(String cookie, String csrfHeader, String authorization) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + "/api/v1/networks"))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"N\"}"));
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		if (csrfHeader != null) {
			request.header("X-XSRF-TOKEN", csrfHeader);
		}
		if (authorization != null) {
			request.header("Authorization", authorization);
		}
		return request;
	}

	@Test
	void theServerHandsOutACsrfCookieAndSecurityHeaders() throws Exception {
		HttpResponse<String> info = send(HttpRequest.newBuilder(URI.create(base + "/api/info")).GET());
		assertEquals(200, info.statusCode());
		assertTrue(!info.body().contains("privacyNotice"), "no address set, so nothing to link: " + info.body()); // (#3558)
		assertEquals("DENY", info.headers().firstValue("x-frame-options").orElse(""));
		assertEquals("nosniff", info.headers().firstValue("x-content-type-options").orElse(""));
		// no blanket no-store: the responses' own cache headers stay (static assets, gallery, ETags)
		assertTrue(info.headers().firstValue("pragma").isEmpty(), info.headers().map().toString());
		Optional<String> token = info.headers().allValues("set-cookie").stream()
				.filter(c -> c.startsWith("__Host-XSRF-TOKEN=")).findFirst();
		assertTrue(token.isPresent(), "CSRF cookie: " + info.headers().map());
		// the editor reads it, so it is not HttpOnly
		assertTrue(!token.get().toLowerCase().contains("httponly"), token.get());
		// what the __Host- prefix requires, whatever the scheme of this request: Secure, Path=/ and no Domain
		assertTrue(token.get().contains("Secure") && token.get().contains("Path=/") && !token.get().contains("Domain"),
				token.get());
	}

	@Test
	void aStateChangeWithACookieNeedsTheCsrfToken() throws Exception {
		// 401 below: past the CSRF check, and then refused because nobody is signed in (#1349); in the editor's own API the
		// matching token would make this a guest (GuestTest)
		// no cookie of ours: nothing for another site's page to ride on
		assertEquals(401, send(post(null, null, null)).statusCode());
		// a session cookie and no token: refused
		assertEquals(403, send(post("__Host-ubb_session=abc", null, null)).statusCode());
		// the token in the cookie and the header agree: allowed
		assertEquals(401, send(post("__Host-ubb_session=abc; __Host-XSRF-TOKEN=tok123", "tok123", null)).statusCode());
		// they disagree: refused
		assertEquals(403, send(post("__Host-ubb_session=abc; __Host-XSRF-TOKEN=tok123", "other", null)).statusCode());
		// a token planted by a sibling site, which can only set a cookie without the __Host- prefix: refused
		assertEquals(403, send(post("__Host-ubb_session=abc; XSRF-TOKEN=tok123", "tok123", null)).statusCode());
		// a bearer token ignores the cookie and needs no CSRF token (what it authenticates is #1349's)
		assertEquals(401, send(post("__Host-ubb_session=abc", null, "Bearer t")).statusCode());
	}

	@Test
	void startingWithAHalfConfiguredProviderFails() {
		Throwable failure = assertThrows(Exception.class,
				() -> new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres")
						.run(SERVER.arguments("--unbbayes.web.auth.oidc.mock.client-id=",
								"--unbbayes.web.auth.oidc.mock.client-secret=")));
		Throwable cause = failure;
		while (cause.getCause() != null) {
			cause = cause.getCause();
		}
		assertTrue(cause.getMessage().contains("needs both client-id and client-secret"), cause.getMessage());
	}
}
