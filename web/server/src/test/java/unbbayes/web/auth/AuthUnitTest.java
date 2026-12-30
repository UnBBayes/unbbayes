package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.MapSessionRepository;

import unbbayes.web.limits.AccountLimits;

/** The pieces of the security baseline that need no server (#1351). */
class AuthUnitTest {

	/** The settings from {@code name=value} pairs, names relative to {@code unbbayes.web.auth.} unless they have a dot path of their own. */
	private static AuthProperties settings(String... pairs) {
		MockEnvironment env = new MockEnvironment();
		for (String pair : pairs) {
			int at = pair.indexOf('=');
			env.setProperty(pair.substring(0, at), pair.substring(at + 1));
		}
		return new AuthProperties(env);
	}

	private static AuthProperties props(String mode, String google, String github, String origins, String address,
			String db) {
		return settings("unbbayes.web.auth.mode=" + mode, "unbbayes.web.auth.google.client-id=" + google,
				"unbbayes.web.auth.google.client-secret=" + (google.isEmpty() ? "" : "s"),
				"unbbayes.web.auth.github.client-id=" + github,
				"unbbayes.web.auth.github.client-secret=" + (github.isEmpty() ? "" : "s"),
				"unbbayes.web.auth.base-url=https://web.example", "unbbayes.web.allowed-origins=" + origins,
				"server.address=" + address, "spring.datasource.url=" + db);
	}

	private static final String[] GOOD = { "unbbayes.web.auth.mode=on", "server.address=127.0.0.1",
			"spring.datasource.url=jdbc:postgresql://x/y", "unbbayes.web.auth.base-url=https://web.example/",
			"unbbayes.web.auth.google.client-id=id", "unbbayes.web.auth.google.client-secret= s3cret\n" };

	private static AuthProperties good(String... more) {
		return settings(java.util.stream.Stream.concat(java.util.Arrays.stream(GOOD), java.util.Arrays.stream(more))
				.toArray(String[]::new));
	}

	@Test
	void aProviderIsConfigurationOnly() {
		AuthProperties auth = good("unbbayes.web.auth.oidc.campus.issuer-uri=https://id.example",
				"unbbayes.web.auth.oidc.campus.client-id=c", "unbbayes.web.auth.oidc.campus.client-secret=t",
				"unbbayes.web.auth.oidc.campus.name=Campus");
		auth.validate();
		assertEquals(java.util.List.of("google", "campus"),
				auth.providers().stream().map(AuthProperties.Provider::id).toList());
		assertEquals("Campus", auth.providers().get(1).name());
		// a secret store's trailing newline is not part of the secret, and the secret never prints
		assertEquals("s3cret", auth.providers().get(0).clientSecret());
		assertFalse(auth.providers().toString().contains("s3cret"));
		// Google first, then by name, whatever order they were written in
		assertEquals(java.util.List.of("Google", "Campus", "Lab"), good("unbbayes.web.auth.oidc.a.issuer-uri=https://id.example",
				"unbbayes.web.auth.oidc.a.client-id=c", "unbbayes.web.auth.oidc.a.client-secret=t",
				"unbbayes.web.auth.oidc.a.name=Lab", "unbbayes.web.auth.oidc.b.issuer-uri=https://id.example",
				"unbbayes.web.auth.oidc.b.client-id=c", "unbbayes.web.auth.oidc.b.client-secret=t",
				"unbbayes.web.auth.oidc.b.name=Campus").providers().stream().map(AuthProperties.Provider::name).toList());
		assertEquals("https://web.example", auth.baseUrl());
	}

	/** Only a server with sign-in on and an address of its own has a notice to link (#3558). */
	@Test
	void thePrivacyNoticeIsTheOperatorsOwnAddress() {
		String setting = "unbbayes.web.auth.privacy-notice=";
		assertEquals(java.util.Optional.empty(), good().privacyNotice());
		assertEquals(java.util.Optional.empty(), good(setting + " ").privacyNotice());
		AuthProperties set = good(setting + " https://uni.example/privacy#web\n");
		set.validate();
		assertEquals(java.util.Optional.of("https://uni.example/privacy#web"), set.privacyNotice());
		assertEquals(java.util.Optional.empty(), good(setting + "https://uni.example/privacy", "unbbayes.web.auth.mode=off").privacyNotice());
		// the public copy's own page (#3830)
		good(setting + "/privacy").validate();
		assertEquals(java.util.Optional.of("/privacy"), good(setting + "/privacy").privacyNotice());
		for (String wrong : new String[] { "/other", "http://uni.example/privacy", "javascript:alert(1)", "uni.example/privacy", "https:///x y" }) {
			IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> good(setting + wrong).validate(), wrong);
			assertTrue(refusal.getMessage().contains("privacy-notice"), refusal.getMessage());
		}
	}

	/** The same for the terms of use (#3863), which don't need a notice. */
	@Test
	void theTermsOfUseAreTheOperatorsOwnAddress() {
		String setting = "unbbayes.web.auth.terms-of-use=";
		assertEquals(java.util.Optional.empty(), good(setting + " ").termsOfUse());
		assertEquals(java.util.Optional.of("https://uni.example/terms"), good(setting + "https://uni.example/terms").termsOfUse());
		assertEquals(java.util.Optional.empty(), good(setting + "/terms", "unbbayes.web.auth.mode=off").termsOfUse());
		good(setting + "/terms").validate();
		for (String wrong : new String[] { "/privacy", "http://uni.example/terms", "javascript:alert(1)" }) {
			IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> good(setting + wrong).validate(), wrong);
			assertTrue(refusal.getMessage().contains("terms-of-use"), refusal.getMessage());
		}
	}

	/** The names an operator gives the secrets as environment variables (web/README.md). */
	@Test
	void theSecretsCanComeFromEnvironmentVariables() {
		var env = new org.springframework.core.env.StandardEnvironment();
		env.getPropertySources().replace("systemEnvironment",
				new org.springframework.core.env.SystemEnvironmentPropertySource("systemEnvironment",
						java.util.Map.of("UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID", "g", "UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET",
								"gs", "UNBBAYES_WEB_AUTH_OIDC_CAMPUS_CLIENTID", "c", "UNBBAYES_WEB_AUTH_OIDC_CAMPUS_CLIENTSECRET",
								"cs", "UNBBAYES_WEB_AUTH_OIDC_CAMPUS_ISSUERURI", "https://id.example")));
		org.springframework.boot.context.properties.source.ConfigurationPropertySources.attach(env);
		assertEquals(java.util.List.of("g/gs", "c/cs"), new AuthProperties(env).providers().stream()
				.map(p -> p.clientId() + "/" + p.clientSecret()).toList());
	}

	@Test
	void aHalfConfiguredProviderStopsTheServer() {
		for (String[] bad : new String[][] { { "unbbayes.web.auth.google.client-secret=" },
				{ "unbbayes.web.auth.google.client-id=" }, { "unbbayes.web.auth.github.client-id=x" },
				{ "unbbayes.web.auth.oidc.campus.client-id=c", "unbbayes.web.auth.oidc.campus.client-secret=t" },
				{ "unbbayes.web.auth.oidc.campus.client-id=c", "unbbayes.web.auth.oidc.campus.client-secret=t",
						"unbbayes.web.auth.oidc.campus.issuer-uri=http://id.example" },
				{ "unbbayes.web.auth.oidc.google.client-id=c", "unbbayes.web.auth.oidc.google.client-secret=t",
						"unbbayes.web.auth.oidc.google.issuer-uri=https://id.example" } }) {
			assertThrows(IllegalStateException.class, () -> good(bad).validate(), String.join(" ", bad));
		}
	}

	@Test
	void theBaseUrlMustBeThisServersSecureAddress() {
		for (String bad : new String[] { "", "web.example", "http://web.example", "https://web.example/app",
				"https://web.example?x=1", "https://me@web.example", "javascript:alert(1)" }) {
			assertThrows(IllegalStateException.class, () -> good("unbbayes.web.auth.base-url=" + bad).validate(), bad);
		}
		good("unbbayes.web.auth.base-url=http://localhost:8080").validate();
	}

	@Test
	void theEndOfTheGracePeriodIsATimeOrNothing() {
		String name = "unbbayes.web.auth.legacy-grace-end=";
		assertEquals(java.util.Optional.empty(), good().legacyGraceEnd());
		for (String same : new String[] { "2030-01-31T00:00:00Z", " 2030-01-30T21:00:00-03:00\n" }) {
			good(name + same).validate();
			assertEquals(java.time.Instant.parse("2030-01-31T00:00:00Z"), good(name + same).legacyGraceEnd().orElseThrow());
		}
		for (String bad : new String[] { "2030-01-31", "2030-01-31T00:00:00", "P90D", "soon" }) {
			assertThrows(IllegalStateException.class, () -> good(name + bad).validate(), bad);
		}
		assertEquals(java.util.Optional.empty(), settings("unbbayes.web.auth.mode=off", name + "soon").legacyGraceEnd());
	}

	@Test
	void theReturnPathIsAPageOfThisServer() {
		String id = "0f8fad5b-d9cb-469f-a165-70867728950e";
		assertEquals("https://w/?network=" + id + "&signin=done&provider=github",
				ReturnPath.parse("/?network=" + id).url("https://w", "done", "github"));
		assertEquals("https://w/account/tokens?signin=failed",
				ReturnPath.parse("/account/tokens").url("https://w", "failed", null));
		assertEquals("/?network=" + id, ReturnPath.parse("/?network=" + id).asText());
		assertEquals("https://w/g/asia@1?signin=done", ReturnPath.parse("/g/asia@1").url("https://w", "done", null));
		assertEquals("https://w/g/asia@1?copy=1&signin=done", ReturnPath.parse("/g/asia@1?copy=1").url("https://w", "done", null));
		for (String bad : new String[] { null, "", "account", "https://evil.example", "//evil", "//1249763844", "/a//b",
				"/\\evil", "/%2Fevil", "/#x", "/?network=x", "/?network=" + id + "&a=1", "/?a=1", "/?network=" + id + "#x",
				"/account\n", "/?network=" + id + "\n", "/a:b", "/@evil", "/.evil", "/g/asia@0", "/g/asia@1/x", "/g/@1", "/g/asia@evil.example", "/g/asia@1?copy=2", "/g/asia?copy=1",
				"/a@1" }) {
			assertEquals(ReturnPath.HOME, ReturnPath.parse(bad), bad);
		}
	}

	@Test
	void onlyTheSchemeComesFromTheProxyAndOnlyWhenTrusted() {
		assertEquals("https", ProxySchemeFilter.forwardedScheme("https", true));
		// the last entry is the trusted proxy's; what comes before is the client's own text
		assertEquals("https", ProxySchemeFilter.forwardedScheme("http, https", true));
		assertEquals(null, ProxySchemeFilter.forwardedScheme("https", false));
		assertEquals(null, ProxySchemeFilter.forwardedScheme("javascript", true));
		assertEquals(null, ProxySchemeFilter.forwardedScheme(null, true));
	}

	@Test
	void theProxysSchemeMakesTheRequestSecureButNeverChangesItsHost() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/info");
		request.setServerName("web.example");
		request.addHeader("X-Forwarded-Proto", "https");
		request.addHeader("X-Forwarded-Host", "evil.example");
		request.addHeader("X-Forwarded-Port", "666");
		MockFilterChain chain = new MockFilterChain();
		new ProxySchemeFilter(true).doFilter(request, new MockHttpServletResponse(), chain);
		var seen = (jakarta.servlet.http.HttpServletRequest) chain.getRequest();
		assertTrue(seen.isSecure());
		assertEquals("https://web.example/api/info", seen.getRequestURL().toString());
	}

	@Test
	void aSessionEndsNinetyDaysAfterSignInHoweverMuchItIsUsed() {
		Instant start = Instant.parse("2026-01-01T00:00:00Z");
		MockHttpServletRequest request = new MockHttpServletRequest();
		SignedInSession signedIn = new SignedInSession(UUID.randomUUID(), "Ana", "google", start.minusSeconds(60));
		signedIn.store(request.getSession(true), start);
		assertEquals(signedIn, SignedInSession.of(request, start.plus(Duration.ofDays(90)).minusSeconds(1)));
		assertEquals(null, SignedInSession.of(request, start.plus(Duration.ofDays(90))));
		assertEquals(null, request.getSession(false), "the session is gone, not only ignored");
	}

	@Test
	void theCallerIsTheSessionsUserKeyedOnTheAddress() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/networks");
		request.addHeader("X-Forwarded-For", "6.6.6.6, 203.0.113.9");
		SignedInSession signedIn = new SignedInSession(UUID.randomUUID(), "Ana", "google", Instant.now());
		signedIn.store(request.getSession(true), Instant.now());
		new CallerFilter(true, good(), new GuestCookies(good(), Duration.ofDays(90), AccountLimits.DEFAULTS, Duration.ofDays(7)),
				new org.springframework.beans.factory.support.StaticListableBeanFactory().getBeanProvider(ApiTokens.class))
				.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
		Caller caller = (Caller) request.getAttribute(CallerFilter.ATTRIBUTE);
		assertEquals(Caller.Kind.USER, caller.kind());
		assertEquals(signedIn.userId().toString(), caller.principalId());
		// the forged first entry does not choose the rate-limit key
		assertEquals("203.0.113.9", caller.clientKey());
	}

	@Test
	void aSessionsLastAccessIsWrittenAtMostOnceAMinute() {
		var sessions = new ThrottledSessions<>(new MapSessionRepository(new ConcurrentHashMap<>()));
		var session = sessions.createSession();
		Instant start = session.getLastAccessedTime();
		session.setLastAccessedTime(start.plusSeconds(59));
		assertEquals(start, session.getLastAccessedTime());
		session.setLastAccessedTime(start.plusSeconds(60));
		assertEquals(start.plusSeconds(60), session.getLastAccessedTime());
	}

	@Test
	void aProvidersNameIsMadeSafeToShow() {
		assertEquals("Ana Lúcia", UserStore.cleanName("  Ana \n Lúcia "));
		// a right-to-left override would reorder the text around the name
		assertEquals("Ananimda", UserStore.cleanName("Ana\u202Enimda\u0007"));
		assertEquals("User", UserStore.cleanName("\u200B"));
		assertEquals("User", UserStore.cleanName(null));
		// counted as characters, so an emoji is never cut in half
		assertEquals("😀".repeat(40), UserStore.cleanName("😀".repeat(41)));
	}

	@Test
	void theModeParsesOffOnAndRefusesATypo() {
		assertEquals(AuthMode.OFF, AuthMode.parse(null));
		assertEquals(AuthMode.OFF, AuthMode.parse(" "));
		assertEquals(AuthMode.OFF, AuthMode.parse("off"));
		assertEquals(AuthMode.ON, AuthMode.parse(" ON "));
		// a typo must not leave the server open without saying so
		assertThrows(IllegalArgumentException.class, () -> AuthMode.parse("enabled"));
	}

	@Test
	void offNeverFailsTheStartUpCheck() {
		props("off", "", "", "", "", "").validate();
	}

	@Test
	void onFailsClosedWithoutAProvider() {
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> props("on", "", "", "https://x", "127.0.0.1", "jdbc:postgresql://x/y").validate());
		assertTrue(e.getMessage().contains("sign-in provider"), e.getMessage());
	}

	@Test
	void onFailsClosedWithoutADatabase() {
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> props("on", "id", "", "https://x", "127.0.0.1", "").validate());
		assertTrue(e.getMessage().contains("postgres"), e.getMessage());
	}

	@Test
	void onFailsClosedWithoutOriginsOffThisComputer() {
		String db = "jdbc:postgresql://x/y";
		assertThrows(IllegalStateException.class, () -> props("on", "id", "", "", "", db).validate());
		assertThrows(IllegalStateException.class, () -> props("on", "id", "", "", "10.0.0.5", db).validate());
		// on this computer the page's own origin is enough, and with an origin listed any host is fine
		props("on", "id", "", "", "127.0.0.1", db).validate();
		props("on", "", "gh", "https://web.example", "", db).validate();
	}

	private static MockHttpServletRequest req(String method, String cookie, String authorization) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/networks");
		request.setServletPath("/api/networks");
		if (cookie != null) {
			request.setCookies(new jakarta.servlet.http.Cookie(cookie, "v"));
		}
		if (authorization != null) {
			request.addHeader("Authorization", authorization);
		}
		return request;
	}

	@Test
	void csrfIsNeededOnlyForACookieAuthenticatedStateChange() {
		assertTrue(SecurityConfig.needsCsrf(req("POST", "__Host-ubb_session", null)));
		assertTrue(SecurityConfig.needsCsrf(req("DELETE", "__Host-ubb_guest", null)));
		assertTrue(SecurityConfig.needsCsrf(req("PUT", "__Host-ubb_session", "Basic abc")));
		// reads never
		assertFalse(SecurityConfig.needsCsrf(req("GET", "__Host-ubb_session", null)));
		assertFalse(SecurityConfig.needsCsrf(req("HEAD", "__Host-ubb_session", null)));
		assertFalse(SecurityConfig.needsCsrf(req("OPTIONS", "__Host-ubb_session", null)));
		// a bearer token wins over every cookie
		assertFalse(SecurityConfig.needsCsrf(req("POST", "__Host-ubb_session", "Bearer t")));
		assertFalse(SecurityConfig.needsCsrf(req("POST", "__Host-ubb_session", "bearer t")));
		// nothing of ours to ride on: no cookie, or a cookie that is not ours
		assertFalse(SecurityConfig.needsCsrf(req("POST", null, null)));
		assertFalse(SecurityConfig.needsCsrf(req("POST", "other", null)));
		// signing in always needs it: a visitor with no cookie yet is the one a forged sign-in targets
		for (String path : new String[] { "/auth/login/google", "/auth/logout", "/account/link/github", "/anything" }) {
			MockHttpServletRequest request = req("POST", null, "Bearer t");
			request.setServletPath(path);
			assertTrue(SecurityConfig.needsCsrf(request), path);
		}
	}

	@Test
	void reservedAuthorsAreRecognised() {
		for (String reserved : new String[] { "admin", " Admin ", "rest", "rest:x", "user:1", "GUEST:ab", "link:3", "mcp-agent",
				"Anonymous" }) {
			assertTrue(ReservedAuthors.isReserved(reserved), reserved);
		}
		for (String free : new String[] { null, "", "ana", "restaurant", "administrator", "users", "userx:1" }) {
			assertFalse(ReservedAuthors.isReserved(free), String.valueOf(free));
		}
	}

	@Test
	void everyCallerIsAnonymousKeyedOnTheClientAddress() {
		Caller direct = CallerFilter.resolve("10.1.1.1", "1.2.3.4, 5.6.7.8", false);
		assertEquals(Caller.Kind.ANONYMOUS, direct.kind());
		assertEquals("10.1.1.1", direct.clientKey());
		// behind a trusted proxy the last X-Forwarded-For entry, as the limits already use
		assertEquals("5.6.7.8", CallerFilter.resolve("10.1.1.1", "1.2.3.4, 5.6.7.8", true).clientKey());
		assertTrue(direct.scopes().isEmpty());
	}

	/** A sign-out must be able to find the sockets its session opened; an anonymous socket has no session to name. */
	@Test
	void aSignedInSocketKnowsItsSession() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ws/networks/x");
		var attributes = new java.util.HashMap<String, Object>();
		request.setAttribute(CallerFilter.ATTRIBUTE, Caller.anonymous("a"));
		new CallerHandshakeInterceptor().beforeHandshake(
				new org.springframework.http.server.ServletServerHttpRequest(request), null, null, attributes);
		assertFalse(attributes.containsKey(CallerHandshakeInterceptor.SESSION_ID));
		String id = request.getSession(true).getId();
		request.setAttribute(CallerFilter.ATTRIBUTE,
				new Caller(Caller.Kind.USER, UUID.randomUUID().toString(), "Ana", "a", java.util.Set.of()));
		new CallerHandshakeInterceptor().beforeHandshake(
				new org.springframework.http.server.ServletServerHttpRequest(request), null, null, attributes);
		assertEquals(id, attributes.get(CallerHandshakeInterceptor.SESSION_ID));
	}
}
