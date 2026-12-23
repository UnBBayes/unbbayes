package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import unbbayes.web.WebServerApplication;

/**
 * {@code unbbayes.web.auth.mode=on} (#1351): the server starts only with a provider and a database; sessions
 * live in the database tables Flyway made; a cookie-authenticated state change needs the CSRF token the server
 * hands out in the {@code XSRF-TOKEN} cookie, and a bearer request does not; the headers are Spring Security's
 * except that cache headers are left to the responses. Needs Docker, like the PostgreSQL store tests.
 */
class AuthModeOnTest {

	private static PostgreSQLContainer db;
	private static ConfigurableApplicationContext context;
	private static String base;
	private final HttpClient http = HttpClient.newHttpClient();

	private static String[] arguments(boolean withProvider) {
		return new String[] { "--server.port=0", "--spring.datasource.url=" + db.getJdbcUrl(),
				"--spring.datasource.username=" + db.getUsername(), "--spring.datasource.password=" + db.getPassword(),
				"--unbbayes.web.auth.mode=on", "--unbbayes.web.auth.google.client-id=" + (withProvider ? "test-id" : ""),
				"--unbbayes.web.allowed-origins=http://localhost" };
	}

	@BeforeAll
	static void start() {
		db = new PostgreSQLContainer("postgres:17-alpine");
		db.start();
		context = new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres").run(arguments(true));
		base = "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
	}

	@AfterAll
	static void stop() {
		if (context != null) {
			context.close();
		}
		if (db != null) {
			db.stop();
		}
	}

	private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpRequest.Builder post(String cookie, String csrfHeader, String authorization) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + "/api/networks"))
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
		assertEquals("DENY", info.headers().firstValue("x-frame-options").orElse(""));
		assertEquals("nosniff", info.headers().firstValue("x-content-type-options").orElse(""));
		// no blanket no-store: the responses' own cache headers stay (static assets, gallery, ETags)
		assertTrue(info.headers().firstValue("pragma").isEmpty(), info.headers().map().toString());
		Optional<String> token = info.headers().allValues("set-cookie").stream()
				.filter(c -> c.startsWith("XSRF-TOKEN=")).findFirst();
		assertTrue(token.isPresent(), "XSRF-TOKEN cookie: " + info.headers().map());
		// the editor reads it, so it is not HttpOnly
		assertTrue(!token.get().toLowerCase().contains("httponly"), token.get());
	}

	@Test
	void aStateChangeWithACookieNeedsTheCsrfToken() throws Exception {
		// no cookie of ours: nothing for another site's page to ride on
		assertEquals(201, send(post(null, null, null)).statusCode());
		// a session cookie and no token: refused
		assertEquals(403, send(post("__Host-ubb_session=abc", null, null)).statusCode());
		// the token in the cookie and the header agree: allowed
		assertEquals(201, send(post("__Host-ubb_session=abc; XSRF-TOKEN=tok123", "tok123", null)).statusCode());
		// they disagree: refused
		assertEquals(403, send(post("__Host-ubb_session=abc; XSRF-TOKEN=tok123", "other", null)).statusCode());
		// a bearer token ignores the cookie and needs no CSRF token (what it authenticates is #1349's)
		assertTrue(send(post("__Host-ubb_session=abc", null, "Bearer t")).statusCode() != 403);
	}

	@Test
	void sessionsLiveInTheDatabase() {
		JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
		assertEquals(0, jdbc.queryForObject("select count(*) from spring_session", Integer.class));
		assertEquals(0, jdbc.queryForObject("select count(*) from spring_session_attributes", Integer.class));
	}

	@Test
	void startingWithoutAProviderFails() {
		Throwable failure = assertThrows(Exception.class,
				() -> new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres").run(arguments(false)));
		Throwable cause = failure;
		while (cause.getCause() != null) {
			cause = cause.getCause();
		}
		assertTrue(cause.getMessage().contains("sign-in provider"), cause.getMessage());
	}
}
