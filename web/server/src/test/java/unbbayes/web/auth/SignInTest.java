package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.auth.MockProvider.Person;

/**
 * Signing in and out over HTTP (#1347, login ADR docs/design/web-login.md §1 and §2), against a mock OpenID Connect
 * provider and a mock GitHub. Needs Docker, for PostgreSQL.
 */
@ExtendWith(OutputCaptureExtension.class)
class SignInTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final MockProvider PROVIDER = SERVER.provider;
	private static final AtomicInteger NEXT = new AtomicInteger(1);
	private static final String NETWORK = "0f8fad5b-d9cb-469f-a165-70867728950e";

	private final HttpClient http = HttpClient.newHttpClient();
	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);

	/** A browser: it keeps cookies, comes from an address of its own, and echoes the CSRF cookie in its forms. */
	private final class Browser {
		final Map<String, String> cookies = new LinkedHashMap<>();
		final Map<String, String> headers = new LinkedHashMap<>(
				Map.of("X-Forwarded-For", "198.51.100." + NEXT.getAndIncrement()));

		HttpResponse<String> send(String method, String path, String body) throws Exception {
			HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(SERVER.base + path)).method(method,
					body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
			headers.forEach(request::header);
			if (body != null) {
				request.header("Content-Type", "application/x-www-form-urlencoded");
			}
			if (!cookies.isEmpty()) {
				request.header("Cookie", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
						.collect(Collectors.joining("; ")));
			}
			HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
			for (String cookie : response.headers().allValues("set-cookie")) {
				String name = cookie.substring(0, cookie.indexOf('='));
				String value = cookie.substring(cookie.indexOf('=') + 1).split(";", 2)[0];
				if (value.isEmpty() || cookie.contains("Max-Age=0")) {
					cookies.remove(name);
				} else {
					cookies.put(name, value);
				}
			}
			return response;
		}

		JSONObject account() throws Exception {
			HttpResponse<String> response = send("GET", "/api/account", null);
			assertEquals(200, response.statusCode(), response.body());
			assertEquals("no-store", response.headers().firstValue("cache-control").orElse(""));
			return new JSONObject(response.body());
		}

		/** Opens the page, as a first visit does, and submits the sign-in form. */
		HttpResponse<String> start(String provider, String returnTo) throws Exception {
			account();
			return send("POST", "/auth/login/" + provider,
					"_csrf=" + cookies.get(SecurityConfig.CSRF_COOKIE) + "&returnTo=" + enc(returnTo));
		}

		/** The whole sign-in; returns where the browser ends up. */
		String signIn(String provider, String returnTo) throws Exception {
			return callback(atProvider(start(provider, returnTo)));
		}

		/** Follows the provider's redirect back here. */
		String callback(String address) throws Exception {
			assertTrue(address.startsWith(SignInServer.BASE_URL + "/auth/callback/"), address);
			HttpResponse<String> back = send("GET", address.substring(SignInServer.BASE_URL.length()), null);
			assertEquals(302, back.statusCode(), back.body());
			return back.headers().firstValue("location").orElseThrow();
		}

		String session() {
			return cookies.get(SessionConfig.COOKIE_NAME);
		}
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	/** What the provider does with the redirect: the address it sends the browser back to. */
	private String atProvider(HttpResponse<String> start) throws Exception {
		assertEquals(302, start.statusCode(), start.body());
		HttpResponse<String> response = http.send(
				HttpRequest.newBuilder(URI.create(start.headers().firstValue("location").orElseThrow())).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(302, response.statusCode(), response.body());
		return response.headers().firstValue("location").orElseThrow();
	}

	private static Map<String, String> query(HttpResponse<String> redirect) {
		return MockProvider.form(URI.create(redirect.headers().firstValue("location").orElseThrow()).getRawQuery());
	}

	private int users() {
		return jdbc.queryForObject("select count(*) from users", Integer.class);
	}

	@BeforeEach
	void aNewPerson() {
		PROVIDER.deny = false;
		PROVIDER.person = new Person("sub-" + NEXT.getAndIncrement(), "Ana", null, null);
	}

	@Test
	void signingInMakesASessionAndSigningOutEndsIt(CapturedOutput output) throws Exception {
		Browser browser = new Browser();
		JSONObject before = browser.account();
		assertFalse(before.getBoolean("signedIn"));
		assertTrue(new JSONArray("[{'id':'github','name':'GitHub'},{'id':'mock','name':'Mock ID'}]")
				.similar(before.getJSONArray("providers")), before.toString());

		String callback = atProvider(browser.start("mock", "/?network=" + NETWORK));
		String waiting = browser.session();
		assertEquals("https://web.test/?network=" + NETWORK + "&signin=done&provider=mock", browser.callback(callback));
		assertNotEquals(waiting, browser.session(), "a new session at sign-in");
		JSONObject account = browser.account();
		assertTrue(account.getBoolean("signedIn"));
		assertEquals("Ana", account.getString("displayName"));
		assertEquals("mock", account.getString("provider"));

		// the session is in the database, found by its account, and holds nothing of the provider's
		String user = jdbc.queryForObject("select user_id::text from identities where subject = ?", String.class,
				PROVIDER.person.subject());
		String kept = String.join(" ", jdbc.queryForList("select encode(a.attribute_bytes, 'escape') from"
				+ " spring_session s join spring_session_attributes a on a.session_primary_id = s.primary_id"
				+ " where s.principal_name = ?", String.class, user));
		assertTrue(kept.contains("Ana"), kept);
		assertFalse(kept.contains(MockProvider.ACCESS_TOKEN) || kept.contains("oauth2"), kept);
		assertFalse(output.getAll().contains(MockProvider.CLIENT_SECRET) || output.getAll().contains(MockProvider.ACCESS_TOKEN));

		String signedIn = browser.session();
		// signing out is a state change: not without the token
		assertEquals(403, browser.send("POST", "/auth/logout", "").statusCode());
		assertEquals(204, browser.send("POST", "/auth/logout", "_csrf=" + browser.cookies.get(SecurityConfig.CSRF_COOKIE))
				.statusCode());
		assertFalse(browser.account().getBoolean("signedIn"));
		// the old cookie is worth nothing, wherever it was copied to
		browser.cookies.put(SessionConfig.COOKIE_NAME, signedIn);
		assertFalse(browser.account().getBoolean("signedIn"));
	}

	/** Session fixation: an id planted in the victim's browser, or read from it, before the sign-in is worth nothing. */
	@Test
	void theSessionIdFromBeforeTheSignInIsNotSignedIn() throws Exception {
		Browser victim = new Browser();
		String callback = atProvider(victim.start("mock", "/"));
		Browser attacker = new Browser();
		attacker.cookies.put(SessionConfig.COOKIE_NAME, victim.session());
		victim.callback(callback);
		assertTrue(victim.account().getBoolean("signedIn"));
		assertFalse(attacker.account().getBoolean("signedIn"));
	}

	@Test
	void theSessionCookieIsForThisHostOnly() throws Exception {
		Browser browser = new Browser();
		String cookie = browser.start("mock", "/").headers().allValues("set-cookie").stream()
				.filter(c -> c.startsWith(SessionConfig.COOKIE_NAME)).findFirst().orElseThrow();
		for (String attribute : new String[] { "Secure", "HttpOnly", "SameSite=Lax", "Path=/",
				// it outlives the browser's window, for the session's 90 days at most
				"Max-Age=" + 90 * 24 * 60 * 60 }) {
			assertTrue(cookie.contains(attribute), cookie);
		}
		assertFalse(cookie.contains("Domain"), cookie);
	}

	@Test
	void theSamePersonComesBackToTheSameAccount() throws Exception {
		Instant earlier = Instant.now().minus(Duration.ofHours(3)).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
		String subject = PROVIDER.person.subject();
		PROVIDER.person = new Person(subject, "Ana", null, earlier);
		int users = users();
		Browser browser = new Browser();
		browser.signIn("mock", "/");
		assertEquals(users + 1, users());
		// the provider's own time: it had checked her three hours before
		assertEquals(earlier, Instant.parse(browser.account().getString("authenticatedAt")));

		PROVIDER.person = new Person(subject, "Another name", null, null);
		browser.signIn("mock", "/");
		assertEquals(users + 1, users(), "no second account");
		assertEquals("Ana", browser.account().getString("displayName"), "her name here is hers to change");
		assertTrue(Instant.parse(browser.account().getString("authenticatedAt")).isAfter(earlier),
				"a fresh sign-in refreshes the time");
	}

	@Test
	void gitHubSignsInByItsNumericIdAndFallsBackToTheLogin() throws Exception {
		int id = 1_000_000 + NEXT.getAndIncrement();
		PROVIDER.person = new Person("" + id, null, "octo-ana", null);
		Browser browser = new Browser();
		assertEquals("https://web.test/?signin=done&provider=github", browser.signIn("github", "/"));
		assertEquals("octo-ana", browser.account().getString("displayName"));
		assertEquals(1, jdbc.queryForObject("select count(*) from identities where provider = 'github' and subject = ?",
				Integer.class, "" + id));
	}

	@Test
	void aDeniedSignInComesBackToThePageWithoutAnAccount() throws Exception {
		PROVIDER.deny = true;
		int users = users();
		Browser browser = new Browser();
		assertEquals("https://web.test/?network=" + NETWORK + "&signin=failed&provider=mock",
				browser.signIn("mock", "/?network=" + NETWORK));
		assertFalse(browser.account().getBoolean("signedIn"));
		assertEquals(users, users());
	}

	@Test
	void aDeletedAccountIsSignedOutAndCannotSignIn() throws Exception {
		Browser browser = new Browser();
		browser.signIn("mock", "/");
		jdbc.update("update users set deleted_at = now() where id = (select user_id from identities where subject = ?)",
				PROVIDER.person.subject());
		assertFalse(browser.account().getBoolean("signedIn"));
		assertEquals("https://web.test/?signin=failed&provider=mock", new Browser().signIn("mock", "/"));
	}

	@Test
	void aForgedSignInIsRefusedEvenForAVisitorWithNoCookieYet() throws Exception {
		assertEquals(403, new Browser().send("POST", "/auth/login/mock", "returnTo=/").statusCode());
		// nor however the path is spelled, nor with a bearer token, which exempts API calls only
		assertEquals(403, new Browser().send("POST", "/%61uth/login/mock", "returnTo=/").statusCode());
		Browser bearer = new Browser();
		bearer.headers.put("Authorization", "Bearer x");
		assertEquals(403, bearer.send("POST", "/auth/login/mock", "returnTo=/").statusCode());
		// a link or an image cannot start one
		HttpResponse<String> link = new Browser().send("GET", "/auth/login/mock", null);
		assertEquals(405, link.statusCode());
		assertEquals("POST", link.headers().firstValue("allow").orElse(""));
	}

	@Test
	void anUnknownProviderIsNotFound() throws Exception {
		assertEquals(404, new Browser().start("nope", "/").statusCode());
	}

	/** An attacker who sends a victim the end of the attacker's own sign-in signs nobody in. */
	@Test
	void aCallbackFromAnotherBrowserSignsNobodyIn() throws Exception {
		String callback = atProvider(new Browser().start("mock", "/"));
		Browser victim = new Browser();
		assertEquals("https://web.test/?signin=failed&provider=mock", victim.callback(callback));
		assertFalse(victim.account().getBoolean("signedIn"));
	}

	@Test
	void theRequestAsksForPkceANonceAndNoEmail() throws Exception {
		Map<String, String> oidc = query(new Browser().start("mock", "/"));
		assertEquals("S256", oidc.get("code_challenge_method"));
		assertTrue(oidc.containsKey("nonce") && oidc.containsKey("state"), oidc.toString());
		assertEquals("openid profile", oidc.get("scope"));
		Map<String, String> gitHub = query(new Browser().start("github", "/"));
		assertEquals("S256", gitHub.get("code_challenge_method"));
		assertEquals("read:user", gitHub.get("scope"));
	}

	@Test
	void forwardedHeadersDoNotSteerTheRedirect() throws Exception {
		Browser browser = new Browser();
		browser.headers.putAll(Map.of("X-Forwarded-Host", "evil.example", "X-Forwarded-Port", "666", "Forwarded",
				"host=evil.example;proto=http", "X-Forwarded-Prefix", "/evil"));
		assertEquals("https://web.test/auth/callback/mock", query(browser.start("mock", "/")).get("redirect_uri"));
		assertEquals("https://web.test/?signin=done&provider=mock", browser.signIn("mock", "//evil.example"));
	}

	@Test
	void aBearerTokenNeverFallsBackToTheSession() throws Exception {
		Browser browser = new Browser();
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		for (String wrong : new String[] { "Bearer wrong", "bearer wrong", "Bearer", "Bearer " }) {
			browser.headers.put("Authorization", wrong);
			assertFalse(new JSONObject(browser.send("GET", "/api/account", null).body()).getBoolean("signedIn"), wrong);
		}
	}

	/** Another site under the same domain can set a plain cookie here, but not a {@code __Host-} one. */
	@Test
	void aPlantedCsrfCookieIsWorthNothingWithARealSession() throws Exception {
		Browser browser = new Browser();
		browser.signIn("mock", "/");
		browser.cookies.remove(SecurityConfig.CSRF_COOKIE);
		browser.cookies.put("XSRF-TOKEN", "planted");
		browser.headers.put("X-XSRF-TOKEN", "planted");
		assertEquals(403, browser.send("POST", "/auth/logout", "_csrf=planted").statusCode());
		assertEquals(403, browser.send("POST", "/api/networks", "{}").statusCode());
		assertTrue(browser.account().getBoolean("signedIn"));
	}

	/** A page of another site can never read an answer made with this browser's cookies or with a token. */
	@Test
	void noOtherSiteMaySendCredentials() throws Exception {
		for (String origin : new String[] { "https://evil.example", "http://localhost" }) {
			for (String path : new String[] { "/api/account", "/api/networks", "/auth/logout" }) {
				HttpRequest preflight = HttpRequest.newBuilder(URI.create(SERVER.base + path))
						.method("OPTIONS", HttpRequest.BodyPublishers.noBody()).header("Origin", origin)
						.header("Access-Control-Request-Method", "POST")
						.header("Access-Control-Request-Headers", "authorization").build();
				HttpRequest simple = HttpRequest.newBuilder(URI.create(SERVER.base + path)).header("Origin", origin).build();
				for (HttpRequest request : new HttpRequest[] { preflight, simple }) {
					var headers = http.send(request, HttpResponse.BodyHandlers.ofString()).headers();
					assertTrue(headers.firstValue("access-control-allow-credentials").isEmpty(), origin + path);
					assertTrue(headers.firstValue("access-control-allow-headers").isEmpty(), origin + path);
				}
			}
		}
	}

	@Test
	void startsAreLimitedPerClientWhateverTheClientWritesInTheHeader() throws Exception {
		Browser browser = new Browser();
		String address = browser.headers.get("X-Forwarded-For");
		HttpResponse<String> last = null;
		for (int i = 0; i < 12 && (last == null || last.statusCode() == 302); i++) {
			// the proxy appends the real address; the entry before it is the client's, a new one every time
			browser.headers.put("X-Forwarded-For", "6.6.6." + i + ", " + address);
			last = browser.start("mock", "/");
		}
		assertEquals(429, last.statusCode());
		assertTrue(last.headers().firstValue("retry-after").isPresent());
	}

	@Test
	void aReadDoesNotWriteTheSessionEveryTime() throws Exception {
		Browser browser = new Browser();
		browser.signIn("mock", "/");
		String sql = "select max(last_access_time) from spring_session where principal_name ="
				+ " (select user_id::text from identities where subject = ?)";
		Long before = jdbc.queryForObject(sql, Long.class, PROVIDER.person.subject());
		Thread.sleep(20);
		browser.account();
		assertEquals(before, jdbc.queryForObject(sql, Long.class, PROVIDER.person.subject()));
	}

	@Test
	void theEditorLearnsThatThisServerHasSignIn() throws Exception {
		assertTrue(new JSONObject(new Browser().send("GET", "/api/info", null).body()).getBoolean("signIn"));
	}
}
