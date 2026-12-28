package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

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
	private static final AtomicInteger NEXT = TestBrowser.NEXT;
	private static final String NETWORK = "0f8fad5b-d9cb-469f-a165-70867728950e";

	private final HttpClient http = HttpClient.newHttpClient();
	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);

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
		TestBrowser browser = new TestBrowser();
		JSONObject before = browser.account();
		assertFalse(before.getBoolean("signedIn"));
		assertTrue(new JSONArray("[{'id':'github','name':'GitHub'},{'id':'mock','name':'Mock ID'}]")
				.similar(before.getJSONArray("providers")), before.toString());

		String callback = TestBrowser.atProvider(browser.start("mock", "/?network=" + NETWORK));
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
		TestBrowser victim = new TestBrowser();
		String callback = TestBrowser.atProvider(victim.start("mock", "/"));
		TestBrowser attacker = new TestBrowser();
		attacker.cookies.put(SessionConfig.COOKIE_NAME, victim.session());
		victim.callback(callback);
		assertTrue(victim.account().getBoolean("signedIn"));
		assertFalse(attacker.account().getBoolean("signedIn"));
	}

	@Test
	void theSessionCookieIsForThisHostOnly() throws Exception {
		TestBrowser browser = new TestBrowser();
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
		TestBrowser browser = new TestBrowser();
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
		TestBrowser browser = new TestBrowser();
		assertEquals("https://web.test/?signin=done&provider=github", browser.signIn("github", "/"));
		assertEquals("octo-ana", browser.account().getString("displayName"));
		assertEquals(1, jdbc.queryForObject("select count(*) from identities where provider = 'github' and subject = ?",
				Integer.class, "" + id));
	}

	@Test
	void aDeniedSignInComesBackToThePageWithoutAnAccount() throws Exception {
		PROVIDER.deny = true;
		int users = users();
		TestBrowser browser = new TestBrowser();
		assertEquals("https://web.test/?network=" + NETWORK + "&signin=failed&provider=mock",
				browser.signIn("mock", "/?network=" + NETWORK));
		assertFalse(browser.account().getBoolean("signedIn"));
		assertEquals(users, users());
	}

	@Test
	void aDeletedAccountIsSignedOutAndCannotSignIn() throws Exception {
		TestBrowser browser = new TestBrowser();
		browser.signIn("mock", "/");
		jdbc.update("update users set deleted_at = now() where id = (select user_id from identities where subject = ?)",
				PROVIDER.person.subject());
		assertFalse(browser.account().getBoolean("signedIn"));
		assertEquals("https://web.test/?signin=failed&provider=mock", new TestBrowser().signIn("mock", "/"));
	}

	@Test
	void aForgedSignInIsRefusedEvenForAVisitorWithNoCookieYet() throws Exception {
		assertEquals(403, new TestBrowser().send("POST", "/auth/login/mock", "returnTo=/").statusCode());
		// nor however the path is spelled, nor with a bearer token, which exempts API calls only
		assertEquals(403, new TestBrowser().send("POST", "/%61uth/login/mock", "returnTo=/").statusCode());
		TestBrowser bearer = new TestBrowser();
		bearer.headers.put("Authorization", "Bearer x");
		assertEquals(403, bearer.send("POST", "/auth/login/mock", "returnTo=/").statusCode());
		// a link or an image cannot start one
		HttpResponse<String> link = new TestBrowser().send("GET", "/auth/login/mock", null);
		assertEquals(405, link.statusCode());
		assertEquals("POST", link.headers().firstValue("allow").orElse(""));
	}

	@Test
	void anUnknownProviderIsNotFound() throws Exception {
		assertEquals(404, new TestBrowser().start("nope", "/").statusCode());
	}

	/** An attacker who sends a victim the end of the attacker's own sign-in signs nobody in. */
	@Test
	void aCallbackFromAnotherBrowserSignsNobodyIn() throws Exception {
		String callback = TestBrowser.atProvider(new TestBrowser().start("mock", "/"));
		TestBrowser victim = new TestBrowser();
		assertEquals("https://web.test/?signin=failed&provider=mock", victim.callback(callback));
		assertFalse(victim.account().getBoolean("signedIn"));
	}

	@Test
	void theRequestAsksForPkceANonceAndNoEmail() throws Exception {
		Map<String, String> oidc = query(new TestBrowser().start("mock", "/"));
		assertEquals("S256", oidc.get("code_challenge_method"));
		assertTrue(oidc.containsKey("nonce") && oidc.containsKey("state"), oidc.toString());
		assertEquals("openid profile", oidc.get("scope"));
		Map<String, String> gitHub = query(new TestBrowser().start("github", "/"));
		assertEquals("S256", gitHub.get("code_challenge_method"));
		assertEquals("read:user", gitHub.get("scope"));
	}

	@Test
	void forwardedHeadersDoNotSteerTheRedirect() throws Exception {
		TestBrowser browser = new TestBrowser();
		browser.headers.putAll(Map.of("X-Forwarded-Host", "evil.example", "X-Forwarded-Port", "666", "Forwarded",
				"host=evil.example;proto=http", "X-Forwarded-Prefix", "/evil"));
		assertEquals("https://web.test/auth/callback/mock", query(browser.start("mock", "/")).get("redirect_uri"));
		assertEquals("https://web.test/?signin=done&provider=mock", browser.signIn("mock", "//evil.example"));
	}

	@Test
	void aBearerTokenNeverFallsBackToTheSession() throws Exception {
		TestBrowser browser = new TestBrowser();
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
		TestBrowser browser = new TestBrowser();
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
		TestBrowser browser = new TestBrowser();
		String address = browser.headers.get("X-Forwarded-For");
		// two classes at once (#3592)
		for (int i = 0; i < 60; i++) {
			// the proxy appends the real address; the entry before it is the client's, a new one every time
			browser.headers.put("X-Forwarded-For", "6.6.6." + i + ", " + address);
			assertEquals(302, browser.start("mock", "/").statusCode(), "start " + i);
		}
		// one more fits every 6 seconds, so a slow run may have let some in
		HttpResponse<String> last = browser.start("mock", "/");
		for (int i = 0; i < 10 && last.statusCode() == 302; i++) {
			last = browser.start("mock", "/");
		}
		assertEquals(429, last.statusCode());
		int wait = Integer.parseInt(last.headers().firstValue("retry-after").orElseThrow());
		assertTrue(wait >= 1 && wait <= 6, "10 a minute, got " + wait);

		// the sign-in button is a form: a browser goes back to its page, which says why
		browser.headers.put("Accept", "text/html,application/xhtml+xml");
		HttpResponse<String> page = browser.send("POST", "/auth/login/mock",
				"returnTo=/account&_csrf=" + browser.cookies.get(SecurityConfig.CSRF_COOKIE));
		assertEquals(302, page.statusCode());
		assertEquals(SignInServer.BASE_URL + "/account?signin=busy", page.headers().firstValue("location").orElseThrow());
	}

	@Test
	void aFormWithoutItsTokenSendsABrowserBackToItsPageAndStartsNothing() throws Exception {
		TestBrowser browser = new TestBrowser();
		browser.headers.put("Accept", "text/html");
		for (String path : new String[] { "/auth/login/mock", "/account/link/mock" }) {
			HttpResponse<String> back = browser.send("POST", path, "returnTo=/account");
			assertEquals(302, back.statusCode());
			assertEquals(SignInServer.BASE_URL + "/account?signin=expired", back.headers().firstValue("location").orElseThrow());
			assertTrue(back.headers().allValues("set-cookie").stream().noneMatch(c -> c.startsWith("__Host-ubb_")));
		}
		assertEquals(SignInServer.BASE_URL + "/?signin=expired", browser.send("POST", "/auth/login/mock",
				"returnTo=https://evil.test/").headers().firstValue("location").orElseThrow());
		// only a form's own address redirects
		assertEquals(403, browser.send("POST", "/auth/logout", "").statusCode());
	}

	@Test
	void aReadDoesNotWriteTheSessionEveryTime() throws Exception {
		TestBrowser browser = new TestBrowser();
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
		assertTrue(new JSONObject(new TestBrowser().send("GET", "/api/info", null).body()).getBoolean("signIn"));
	}
}
