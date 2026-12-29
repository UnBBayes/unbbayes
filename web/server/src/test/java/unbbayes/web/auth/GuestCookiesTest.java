package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.Cookie;
import unbbayes.web.limits.AccountLimits;

/** The guest cookie (#1348): who gets one, what is in it, how long it lasts, and when that starts again. */
class GuestCookiesTest {

	private static final Caller VISITOR = Caller.anonymous("203.0.113.9");

	private static AuthProperties mode(String mode) {
		return new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", mode));
	}

	private static GuestCookies cookies(String mode, int days) {
		return new GuestCookies(mode(mode), Duration.ofDays(days), AccountLimits.DEFAULTS, Duration.ofDays(7));
	}

	private final GuestCookies guests = cookies("on", 90);

	/** The editor's request: it repeats its CSRF cookie in the header. */
	private static MockHttpServletRequest editor(String path, Cookie... more) {
		return editor("tok", path, more);
	}

	private static MockHttpServletRequest editor(String token, String path, Cookie... more) {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
		request.setServletPath(path);
		Cookie[] all = java.util.Arrays.copyOf(more, more.length + 1);
		all[more.length] = new Cookie(SecurityConfig.CSRF_COOKIE, token);
		request.setCookies(all);
		request.addHeader(SecurityConfig.CSRF_HEADER, token);
		return request;
	}

	/** Makes a guest; returns their cookie. */
	private Cookie guest() {
		MockHttpServletResponse response = new MockHttpServletResponse();
		guests.orNewGuest(VISITOR, editor("/api/networks"), response);
		return new Cookie(GuestCookies.NAME, response.getCookie(GuestCookies.NAME).getValue());
	}

	@Test
	void aVisitorsFirstNetworkMakesThemAGuest() {
		MockHttpServletRequest request = editor("/api/networks");
		MockHttpServletResponse response = new MockHttpServletResponse();
		Caller guest = guests.orNewGuest(VISITOR, request, response);
		assertEquals(Caller.Kind.GUEST, guest.kind());
		assertEquals("203.0.113.9", guest.clientKey());
		assertEquals(guest, request.getAttribute(CallerFilter.ATTRIBUTE), "for the rest of this request");
		String header = response.getHeader("Set-Cookie");
		assertTrue(header.startsWith("__Host-ubb_guest="), header);
		for (String part : new String[] { "; Path=/;", "; Max-Age=" + 90 * 86400 + ";", "; Secure", "; HttpOnly", "; SameSite=Lax" }) {
			assertTrue((header + ";").contains(part), header);
		}
		String value = response.getCookie(GuestCookies.NAME).getValue();
		assertEquals(43, value.length(), "256 bits");
		assertTrue(guest.principalId().matches("[0-9a-f]{64}"), "a hash of it, never the value: " + guest.principalId());

		// the browser comes back as the same guest
		MockHttpServletRequest next = editor("/api/networks", new Cookie(GuestCookies.NAME, value));
		assertEquals(guest.principalId(), guests.principal(next).orElseThrow());
		assertEquals(guest, guests.orNewGuest(guest, next, new MockHttpServletResponse()));
	}

	/** The guest that a request without a guest cookie makes. */
	private String newGuest(String token) {
		return guests.orNewGuest(VISITOR, editor(token, "/api/networks"), new MockHttpServletResponse()).principalId();
	}

	@Test
	void requestsOfOneBrowserAtOnceMakeOneGuest() {
		long[] now = { 0 };
		guests.nanos = () -> now[0];
		String guest = newGuest("tok");
		now[0] = GuestCookies.NEW_FOR.toNanos();
		assertEquals(guest, newGuest("tok"));
		assertNotEquals(guest, newGuest("another browser"));
		now[0]++;
		assertNotEquals(guest, newGuest("tok"), "the browser no longer has the cookie: someone new");
	}

	@Test
	void aFloodOfNewGuestsIsNotRemembered() {
		guests.nanos = () -> 0;
		String first = newGuest("tok");
		for (int i = 0; i < 10_000; i++) {
			newGuest("flood" + i);
		}
		assertNotEquals(first, newGuest("tok"));
	}

	@Test
	void nobodyElseGetsACookie() {
		MockHttpServletRequest script = new MockHttpServletRequest("POST", "/api/networks");
		MockHttpServletRequest wrong = editor("/api/networks");
		wrong.removeHeader(SecurityConfig.CSRF_HEADER);
		wrong.addHeader(SecurityConfig.CSRF_HEADER, "other");
		MockHttpServletRequest empty = new MockHttpServletRequest("POST", "/api/networks");
		empty.setCookies(new Cookie(SecurityConfig.CSRF_COOKIE, ""));
		empty.addHeader(SecurityConfig.CSRF_HEADER, "");
		for (MockHttpServletRequest request : new MockHttpServletRequest[] { script, wrong, empty }) {
			MockHttpServletResponse response = new MockHttpServletResponse();
			assertEquals(VISITOR, guests.orNewGuest(VISITOR, request, response));
			assertNull(response.getHeader("Set-Cookie"));
		}
		// with sign-in off there are no guests
		MockHttpServletResponse response = new MockHttpServletResponse();
		assertEquals(VISITOR, cookies("off", 90).orNewGuest(VISITOR, editor("/api/networks"), response));
		assertNull(response.getHeader("Set-Cookie"));
		assertTrue(cookies("off", 90).principal(editor("/api/networks", guest())).isEmpty());
	}

	@Test
	void aValueNotMadeHereIsNobody() {
		for (String value : new String[] { "", "x", "a".repeat(42), "a".repeat(44), "a".repeat(42) + "!" }) {
			assertTrue(guests.principal(editor("/api/networks", new Cookie(GuestCookies.NAME, value))).isEmpty(), value);
		}
	}

	/** What the filter makes of a request, and the cookie it sends. */
	private String[] filtered(String path, Cookie cookie) throws Exception {
		MockHttpServletRequest request = editor(path, cookie);
		MockHttpServletResponse response = new MockHttpServletResponse();
		new CallerFilter(false, mode("on"), guests,
				new org.springframework.beans.factory.support.StaticListableBeanFactory().getBeanProvider(ApiTokens.class)).doFilter(request, response, new MockFilterChain());
		return new String[] { ((Caller) request.getAttribute(CallerFilter.ATTRIBUTE)).kind().name(),
				response.getHeader("Set-Cookie") };
	}

	@Test
	void everyUseOfTheEditorStartsItsLifetimeAgain() throws Exception {
		Cookie cookie = guest();
		for (String path : new String[] { "/api/account", "/api/networks", "/ws/networks/x" }) {
			String[] seen = filtered(path, cookie);
			assertEquals("GUEST", seen[0], path);
			assertTrue(seen[1].startsWith(GuestCookies.NAME + "=" + cookie.getValue() + ";"), "the same value: " + seen[1]);
			assertTrue(seen[1].contains("Max-Age=" + 90 * 86400), seen[1]);
		}
		// a file may be kept by a cache for everybody
		assertNull(filtered("/assets/index.js", cookie)[1]);
		// the public API has no guests
		String[] v1 = filtered("/api/v1/networks", cookie);
		assertEquals("ANONYMOUS", v1[0]);
		assertNull(v1[1]);
	}

	@Test
	void itMustOutliveTheNetworksItOpens() {
		// 7 days after the last edit, and 7 more in which the network can be restored
		assertDoesNotThrow(() -> cookies("on", 15).check());
		String message = assertThrows(IllegalStateException.class, () -> cookies("on", 14).check()).getMessage();
		assertTrue(message.contains("guest-cookie-lifetime"), message);
		assertDoesNotThrow(() -> cookies("off", 1).check(), "unused with sign-in off");
	}
}
