package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.network.NetworkService;

/**
 * A guest in the editor (#1348, login ADR docs/design/web-login.md §4) over real HTTP and WebSockets: what they may do,
 * and that everything signing in unlocks is refused by the server. Needs Docker, for PostgreSQL.
 */
class GuestTest {

	private static final SignInServer SERVER = SignInServer.get();
	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);

	private static String code(HttpResponse<String> response) {
		return response.statusCode() + " " + new JSONObject(response.body()).optString("code");
	}

	private static void assertMet(String limit, HttpResponse<String> response) {
		assertEquals("401 login_required", code(response));
		assertEquals(limit, new JSONObject(response.body()).getJSONObject("details").getString("guestLimit"));
		assertTrue(response.headers().firstValue("www-authenticate").isEmpty(), "a limit, not a challenge");
	}

	/** A browser that has opened the editor, and so has the CSRF cookie. */
	private static TestBrowser visitor() throws Exception {
		TestBrowser browser = new TestBrowser();
		browser.account();
		return browser;
	}

	private static HttpResponse<String> create(TestBrowser browser) throws Exception {
		return browser.script("POST", "/api/networks", "{\"name\":\"Mine\"}");
	}

	private static String made(HttpResponse<String> response) {
		assertEquals(201, response.statusCode(), response.body());
		return new JSONObject(response.body()).getString("id");
	}

	private static HttpResponse<String> importFile(TestBrowser browser, String net) throws Exception {
		browser.headers.put("X-XSRF-TOKEN", browser.cookies.get(SecurityConfig.CSRF_COOKIE));
		try {
			return browser.send("POST", "/api/networks/import", "--b\r\nContent-Disposition: form-data; name=\"file\"; "
					+ "filename=\"a.net\"\r\nContent-Type: application/octet-stream\r\n\r\n" + net + "\r\n--b--\r\n",
					"multipart/form-data; boundary=b");
		} finally {
			browser.headers.remove("X-XSRF-TOKEN");
		}
	}

	private static String net(int nodes) {
		StringBuilder net = new StringBuilder("net\n{\n}\n");
		for (int i = 0; i < nodes; i++) {
			net.append("node N" + i + "\n{\n states = (\"a\" \"b\");\n}\n");
		}
		for (int i = 0; i < nodes; i++) {
			net.append("potential (N" + i + ")\n{\n data = (0.5 0.5);\n}\n");
		}
		return net.toString();
	}

	@Test
	void lookingAroundMakesNoGuest() throws Exception {
		TestBrowser browser = visitor();
		browser.send("GET", "/api/networks", null);
		assertFalse(browser.cookies.containsKey(GuestCookies.NAME));
	}

	@Test
	void aVisitorsNetworkIsTheirBrowsersAlone() throws Exception {
		TestBrowser guest = visitor();
		String id = made(create(guest));
		String cookie = guest.cookies.get(GuestCookies.NAME);
		assertTrue(networks.ownership(id).orElseThrow().ownerGuest().matches("[0-9a-f]{64}"));
		String at = "/api/networks/" + id;
		assertEquals(200, guest.send("GET", at, null).statusCode());
		assertEquals(id, new JSONArray(guest.send("GET", "/api/networks", null).body()).getJSONObject(0).getString("id"));
		assertEquals(200, guest.script("PATCH", at, "{\"name\":\"Renamed\"}").statusCode());
		assertEquals(cookie, guest.cookies.get(GuestCookies.NAME), "renewed, not replaced");

		TestBrowser other = visitor();
		made(create(other));
		assertEquals("404 unknown_network", code(other.send("GET", at, null)));
		assertEquals("404 unknown_network", code(visitor().send("GET", at, null)));
		assertFalse(other.send("GET", "/api/networks", null).body().contains(id));

		assertEquals(204, guest.script("DELETE", at, null).statusCode());
		assertEquals(200, guest.script("POST", at + "/restore", "{}").statusCode());
	}

	/** The whole way of "Sign in to keep them": the guest's editor stays open, and the network moves to the account. */
	@Test
	void afterSigningInAGuestKeepsTheirNetworks() throws Exception {
		TestBrowser browser = visitor();
		String kept = made(create(browser));
		String left = made(create(browser));
		String legacy = networks.create();
		String token = networks.issueOwnerToken(legacy);
		String others = networks.create();
		networks.issueOwnerToken(others);
		String owned = new JSONObject().put("owned", new JSONObject().put(legacy, token).put(others, "wrong")).toString();
		assertEquals("401 login_required", code(browser.script("POST", "/api/account/claimable", owned)));

		SERVER.provider.deny = false;
		SERVER.provider.person = new Person("guest-" + UUID.randomUUID(), "Ana", null, null);
		browser.signIn("mock", "/");
		HttpResponse<String> claimable = browser.script("POST", "/api/account/claimable", owned);
		assertEquals(200, claimable.statusCode(), claimable.body());
		assertEquals("no-store", claimable.headers().firstValue("cache-control").orElse(""));
		JSONObject offer = new JSONObject(claimable.body());
		JSONArray guests = offer.getJSONArray("guest");
		assertEquals(Set.of(kept, left), Set.of(guests.getJSONObject(0).getString("id"), guests.getJSONObject(1).getString("id")));
		assertEquals("Mine", guests.getJSONObject(0).getString("name"));
		assertEquals("[\"" + legacy + "\"]", offer.getJSONArray("owned").toString());

		String claim = "/api/networks/" + kept + "/claim";
		assertEquals("404 unknown_network", code(browser.send("GET", "/api/networks/" + kept, null)), "not before it is claimed");
		assertEquals(403, browser.send("POST", claim, null).statusCode(), "not without the CSRF token");
		assertEquals("404 unknown_network", code(browser.script("POST", "/api/v1/networks/" + kept + "/claim", "{}")), "no guests in the public API");
		assertEquals(200, browser.script("POST", claim, "{}").statusCode());
		assertEquals(200, browser.script("POST", claim, "{}").statusCode(), "again does nothing");
		assertEquals(200, browser.send("GET", "/api/networks/" + kept, null).statusCode());
		assertTrue(networks.ownership(kept).orElseThrow().ownerUser() != null);
		assertTrue(networks.ownership(left).orElseThrow().ownerGuest() != null, "each one on its own");
		assertEquals(1, new JSONObject(browser.script("POST", "/api/account/claimable", "{}").body()).getJSONArray("guest").length());

		// somebody else, signed in without this browser's cookie
		SERVER.provider.deny = false;
		SERVER.provider.person = new Person("other-" + UUID.randomUUID(), "Bia", null, null);
		TestBrowser stranger = visitor();
		stranger.signIn("mock", "/");
		assertEquals("404 unknown_network", code(stranger.script("POST", "/api/networks/" + left + "/claim", "{}")));
		JSONObject many = new JSONObject();
		for (int i = 0; i <= 100; i++) {
			many.put("n" + i, "t");
		}
		assertEquals("400 too_many_networks", code(stranger.script("POST", "/api/account/claimable", new JSONObject().put("owned", many).toString())));
	}

	@Test
	void twoFirstNetworksAtOnceBelongToOneGuest() throws Exception {
		TestBrowser guest = visitor();
		String first = made(create(guest));
		// the second request left before the first answer, with its cookie, was back
		guest.cookies.remove(GuestCookies.NAME);
		String second = made(create(guest));
		assertEquals(200, guest.send("GET", "/api/networks/" + first, null).statusCode());
		assertEquals(200, guest.send("GET", "/api/networks/" + second, null).statusCode());
		assertEquals(2, guest.account().getJSONObject("guest").getInt("networksUsed"));
	}

	@Test
	void anAccountHasAnEditRateOfItsOwnAndGuestsShareTheirAddresss() throws Exception {
		SERVER.provider.deny = false;
		TestBrowser[] people = { new TestBrowser(), new TestBrowser() };
		people[1].headers.putAll(people[0].headers); // a classroom: one address
		WebSocket[] sockets = new WebSocket[2];
		List<LinkedBlockingQueue<JSONObject>> messages = List.of(new LinkedBlockingQueue<>(), new LinkedBlockingQueue<>());
		for (int i = 0; i < 2; i++) {
			SERVER.provider.person = new Person("rate-" + UUID.randomUUID(), "Ana", null, null);
			people[i].signIn("mock", "/");
			sockets[i] = open(people[i], made(create(people[i])), messages.get(i));
			next(messages.get(i), "ready");
		}
		move(sockets[0], 200); // 50 at once, then 20 a second
		assertTrue(next(messages.get(0), "busy").getJSONObject("error").getString("message").contains("this account"));
		move(sockets[1], 40);
		for (int i = 0; i < 40; i++) {
			JSONObject answer;
			do {
				answer = messages.get(1).poll(20, TimeUnit.SECONDS);
				assertTrue(answer != null, "no answer to edit " + i);
			} while (!answer.has("clientOpId"));
			assertEquals("rejected", answer.getString("type"), "the other account's edits don't count: " + answer);
		}

		// guests with 20 each are under their own rate, and 25 of them over the 300 of their address (#3592)
		TestBrowser first = visitor();
		LinkedBlockingQueue<JSONObject> all = new LinkedBlockingQueue<>();
		List<WebSocket> guests = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			TestBrowser guest = visitor();
			String id = made(create(guest)); // from an address of its own: creating has a limit per address too
			guest.headers.putAll(first.headers);
			guests.add(open(guest, id, all));
			next(all, "ready");
		}
		guests.forEach(socket -> move(socket, 20));
		assertTrue(next(all, "busy").getJSONObject("error").getString("message").contains("this address"));
		for (WebSocket socket : sockets) {
			socket.abort();
		}
		guests.forEach(WebSocket::abort);
	}

	/** Sends so many edits, which change nothing: there is no such node. */
	private static void move(WebSocket socket, int times) {
		for (int i = 0; i < times; i++) {
			send(socket, "move_node", "{\"name\":\"Nobody\",\"x\":" + i + ",\"y\":1}");
		}
	}

	@Test
	void theLimitsAreTheServersToKeep() throws Exception {
		TestBrowser guest = visitor();
		assertMet("nodes", importFile(guest, net(51)));
		assertMet("import", importFile(guest, net(1) + "%" + "x".repeat(256 * 1024)));
		assertEquals(0, guest.account().getJSONObject("guest").getInt("networksUsed"));
		String id = made(importFile(guest, net(50)));

		LinkedBlockingQueue<JSONObject> messages = new LinkedBlockingQueue<>();
		WebSocket socket = open(guest, id, messages);
		JSONObject ready = next(messages, "ready");
		assertTrue(ready.getBoolean("guest"), ready.toString());
		send(socket, "add_node", "{\"name\":\"OneMore\",\"states\":[\"a\",\"b\"]}");
		JSONObject error = next(messages, "rejected").getJSONObject("error");
		assertEquals("login_required", error.getString("code"));
		assertEquals("nodes", error.getString("guestLimit"));
		// 20 edits at once, then 5 a second
		for (int i = 0; i < 40; i++) {
			send(socket, "move_node", "{\"name\":\"N0\",\"x\":" + i + ",\"y\":1}");
		}
		JSONObject busy = next(messages, "busy");
		assertEquals("rate_limited", busy.getJSONObject("error").getString("code"));
		assertTrue(busy.getLong("retryAfterMs") > 0);
		socket.abort();
	}

	@Test
	void aGuestHasThreeNetworks() throws Exception {
		TestBrowser guest = visitor();
		JSONObject before = guest.account().getJSONObject("guest");
		assertEquals(0, before.getInt("networksUsed"));
		assertEquals(7, before.getInt("keptDays"));
		assertTrue(before.getJSONObject("limits").similar(new JSONObject("{networks: 3, nodes: 50, compileCells: 1000000, "
				+ "importBytes: 262144}")), before.toString());
		assertEquals(200, before.getJSONObject("signedInLimits").getInt("networks"));
		assertEquals(networks.maxNodes(), before.getJSONObject("signedInLimits").getInt("nodes"));
		for (int i = 0; i < 3; i++) {
			made(create(guest));
		}
		assertMet("networks", create(guest));
		assertEquals(3, guest.account().getJSONObject("guest").getInt("networksUsed"));

		// signing in lifts it
		SERVER.provider.deny = false;
		SERVER.provider.person = new Person("guest-" + UUID.randomUUID(), "Ana", null, null);
		guest.signIn("mock", "/");
		assertFalse(guest.account().has("guest"));
		made(create(guest));
	}

	@Test
	void thePublicApiAndScriptsNeedAnAccount() throws Exception {
		TestBrowser guest = visitor();
		String id = made(create(guest));
		assertEquals("401 login_required", code(guest.script("POST", "/api/v1/networks", "{}")));
		assertEquals("404 unknown_network", code(guest.send("GET", "/api/v1/networks/" + id, null)));
		assertFalse(guest.send("GET", "/api/v1/networks", null).body().contains(id));
		// a script has no cookies to come back with, so it gets no network that nobody could open
		HttpResponse<String> script = new TestBrowser().send("POST", "/api/networks", "{}", "application/json");
		assertEquals("401 login_required", code(script));
		assertTrue(script.headers().allValues("set-cookie").stream().noneMatch(c -> c.startsWith(GuestCookies.NAME)));
		// and a guest's cookie alone, as another site's page could send it, changes nothing
		assertEquals(403, guest.send("POST", "/api/networks", "{}", "application/json").statusCode());
	}

	private static WebSocket open(TestBrowser browser, String id, LinkedBlockingQueue<JSONObject> messages) {
		StringBuilder text = new StringBuilder();
		return HttpClient.newHttpClient().newWebSocketBuilder().header("Origin", "http://localhost")
				.header("X-Forwarded-For", browser.headers.get("X-Forwarded-For"))
				.header("Cookie", browser.cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
						.collect(Collectors.joining("; ")))
				.buildAsync(URI.create(SERVER.base.replace("http", "ws") + "/ws/networks/" + id), new WebSocket.Listener() {
					@Override
					public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
						text.append(data);
						if (last) {
							messages.add(new JSONObject(text.toString()));
							text.setLength(0);
						}
						socket.request(1);
						return null;
					}
				}).join();
	}

	private static JSONObject next(LinkedBlockingQueue<JSONObject> messages, String type) throws Exception {
		for (;;) {
			JSONObject message = messages.poll(20, TimeUnit.SECONDS);
			assertTrue(message != null, "no " + type + " message");
			if (type.equals(message.getString("type"))) {
				return message;
			}
		}
	}

	private static void send(WebSocket socket, String action, String args) {
		socket.sendText(new JSONObject().put("type", "op").put("clientOpId", UUID.randomUUID().toString())
				.put("baseVersion", 0).put("action", action).put("args", new JSONObject(args)).toString(), true).join();
	}
}
