package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** The pieces of the security baseline that need no server (#1351). */
class AuthUnitTest {

	private static AuthProperties props(String mode, String google, String github, String origins, String address,
			String db) {
		return new AuthProperties(mode, google, github, origins.isEmpty() ? new String[0] : origins.split(","),
				address, db);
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
	}

	@Test
	void reservedAuthorsAreRecognised() {
		for (String reserved : new String[] { "admin", " Admin ", "rest", "rest:x", "user:1", "GUEST:ab", "link:3" }) {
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
}
