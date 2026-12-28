package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.WebServerApplication;
import unbbayes.web.access.ShareLinks;
import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.network.NetworkService;

/**
 * Share links (#1349, login ADR docs/design/web-login.md §5) over real HTTP and WebSockets: what a link opens, for whom,
 * and that it is over at once when it ends or is revoked. Needs Docker, for PostgreSQL.
 */
class ShareLinkTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final HttpClient HTTP = HttpClient.newHttpClient();
	private static final String NODE = "{\"name\":\"%s\",\"states\":[\"x\",\"y\"]}";

	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);
	private final ShareLinks links = SERVER.context.getBean(ShareLinks.class);
	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);

	@AfterEach
	void resetClock() {
		links.setClock(InstantSource.system());
	}

	static String code(HttpResponse<String> response) {
		return response.statusCode() + " " + new JSONObject(response.body()).optString("code");
	}

	static TestBrowser visitor() throws Exception {
		TestBrowser browser = new TestBrowser();
		browser.account();
		return browser;
	}

	static TestBrowser signedIn(String name) throws Exception {
		SERVER.provider.deny = false;
		SERVER.provider.person = new Person("share-" + UUID.randomUUID(), name, null, null);
		TestBrowser browser = new TestBrowser();
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		return browser;
	}

	static String create(TestBrowser browser) throws Exception {
		HttpResponse<String> made = browser.script("POST", "/api/networks", "{\"name\":\"Asia\"}");
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("id");
	}

	static JSONObject share(TestBrowser owner, String id, String role, Instant ends) throws Exception {
		HttpResponse<String> made = owner.script("POST", "/api/networks/" + id + "/share-links",
				new JSONObject().put("role", role).put("expiresAt", ends == null ? null : ends.toString()).toString());
		assertEquals(201, made.statusCode(), made.body());
		assertEquals("no-store", made.headers().firstValue("cache-control").orElse(""));
		return new JSONObject(made.body());
	}

	static HttpResponse<String> redeem(TestBrowser browser, JSONObject link) throws Exception {
		return browser.script("POST", "/api/v1/share-links/redeem",
				new JSONObject().put("token", link.getString("token")).toString());
	}

	/** The seconds the grant cookie of an answer lasts. */
	private static long cookieLasts(HttpResponse<String> response) {
		String cookie = response.headers().allValues("set-cookie").stream().filter(c -> c.startsWith(GrantCookies.NAME + "="))
				.findFirst().orElseThrow();
		assertTrue(cookie.contains("HttpOnly") && cookie.contains("Secure") && cookie.contains("SameSite=Lax"), cookie);
		return Long.parseLong(cookie.replaceAll(".*Max-Age=(\\d+).*", "$1"));
	}

	static TestSocket open(TestBrowser browser, String base, String id) {
		TestSocket socket = new TestSocket();
		WebSocket.Builder builder = HTTP.newWebSocketBuilder().header("Origin", "http://localhost")
				.header("X-Forwarded-For", browser.headers.get("X-Forwarded-For")).header("Cookie", browser.cookies.entrySet()
						.stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; ")));
		socket.ws = builder.buildAsync(URI.create(base.replace("http", "ws") + "/ws/networks/" + id), socket).join();
		return socket;
	}

	private String lastAuthor(String id) {
		return networks.opsAfter(id, 0).getLast().author();
	}

	@Test
	void aViewersLinkOpensTheNetworkForAnyoneUntilItIsRevoked() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		String at = "/api/networks/" + id;
		JSONObject link = share(owner, id, "viewer", null);
		TestBrowser reader = visitor();
		assertEquals("404 unknown_network", code(reader.send("GET", at, null)), "the address alone opens nothing");

		HttpResponse<String> redeemed = redeem(reader, link);
		assertEquals(200, redeemed.statusCode(), redeemed.body());
		assertEquals(id, new JSONObject(redeemed.body()).getString("networkId"));
		assertEquals("viewer", new JSONObject(redeemed.body()).getString("role"));
		assertEquals(200, reader.send("GET", at, null).statusCode());
		assertEquals(200, reader.send("GET", at + "/export", null).statusCode());
		assertEquals("404 unknown_network", code(visitor().send("GET", at, null)), "only the browser that opened the link");
		String other = create(owner);
		assertEquals("404 unknown_network", code(reader.send("GET", "/api/networks/" + other, null)), "and only its network");

		// reading is all: and signing in would not change that, so nobody is told to
		for (HttpResponse<String> refused : List.of(
				reader.script("POST", "/api/v1/networks/" + id + "/actions/add_node", NODE.formatted("A")),
				reader.script("PATCH", at, "{\"name\":\"Taken\"}"), reader.script("DELETE", at, null))) {
			assertEquals("403 forbidden_role", code(refused));
		}
		TestSocket socket = open(reader, SERVER.base, id);
		JSONObject ready = socket.next("ready");
		assertEquals("viewer", ready.getJSONObject("shared").getString("role"));
		// a link may be passed on to anyone: the owner's name is for people with an account only (#3434)
		assertEquals(Set.of("role", "member"), ready.getJSONObject("shared").keySet());
		TestBrowser guest = visitor();
		create(guest);
		redeem(guest, link);
		TestSocket guests = open(guest, SERVER.base, id);
		assertEquals(Set.of("role", "member"), guests.next("ready").getJSONObject("shared").keySet());
		guests.ws.abort();
		TestBrowser bia = signedIn("Bia");
		redeem(bia, link);
		TestSocket bias = open(bia, SERVER.base, id);
		JSONObject shared = bias.next("ready").getJSONObject("shared");
		assertEquals("Ana", shared.getString("by"));
		assertEquals("[\"mock\"]", shared.getJSONArray("byProviders").toString(), "anyone can choose the name Ana");
		bias.ws.abort();
		assertTrue(ready.getBoolean("renameNeedsToken"));
		socket.op("add_node", NODE.formatted("A"));
		assertEquals("forbidden_role", socket.next("rejected").getJSONObject("error").getString("code"));
		TestSocket own = open(owner, SERVER.base, id);
		assertFalse(own.next("ready").has("shared"));

		String links = at + "/share-links";
		HttpResponse<String> listed = owner.send("GET", links, null);
		assertEquals(link.getString("id"), new JSONArray(listed.body()).getJSONObject(0).getString("id"));
		assertFalse(listed.body().contains("token"), "shown once: " + listed.body());
		assertEquals(204, owner.script("DELETE", links + "/" + link.getString("id"), null).statusCode());

		// nobody edited: the server closes the editor by itself
		assertEquals(4403, socket.closed.get(20, TimeUnit.SECONDS));
		assertEquals("404 unknown_network", code(reader.send("GET", at, null)));
		assertEquals("404 unknown_link", code(redeem(reader, link)));
		assertEquals("404 unknown_link", code(owner.script("DELETE", links + "/" + link.getString("id"), null)));
		assertEquals("404 unknown_link", code(owner.script("DELETE", links + "/nonsense", null)));
		assertEquals("[]", owner.send("GET", links, null).body());
		own.op("add_node", NODE.formatted("A"));
		own.next("accepted");
		own.ws.abort();
	}

	/** Without a limit, one address could add a grant with every request (#1349). */
	@Test
	void aLinkIsOpenInAThousandBrowsersAtMost() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		JSONObject link = share(owner, id, "viewer", null);
		TestBrowser reader = visitor();
		assertEquals(200, redeem(reader, link).statusCode());
		String more = "INSERT INTO link_grants (id, share_link_id, holder_hash, created_at, expires_at) SELECT gen_random_uuid(),"
				+ " ?::uuid, ?::text || n, now(), now() + ?::interval FROM generate_series(1, ?) n";
		jdbc.update(more, link.getString("id"), "over", "-1 minute", 1000);
		jdbc.update(more, link.getString("id"), "open", "1 day", 998);
		assertEquals(200, redeem(visitor(), link).statusCode(), "the last place; grants that are over take none");

		HttpResponse<String> full = redeem(visitor(), link);
		assertEquals("400 not_allowed", code(full));
		assertTrue(full.body().contains("Ask the network's owner for a new link."), full.body());
		assertTrue(full.headers().allValues("set-cookie").stream().noneMatch(c -> c.startsWith(GrantCookies.NAME)), "no cookie");
		assertEquals(200, redeem(reader, link).statusCode(), "who has it open can open it again");
		assertEquals(200, reader.send("GET", "/api/networks/" + id, null).statusCode());
		assertEquals(200, redeem(visitor(), share(owner, id, "viewer", null)).statusCode(), "a new link has its own places");
	}

	/** A guest too: on somebody else's network they are the link's holder, with neither their name nor their limits. */
	@Test
	void anEditorsLinkLetsAVisitorAndAGuestEditUnderTheLinksName() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		JSONObject link = share(owner, id, "editor", null);
		TestBrowser guest = visitor();
		String guests = create(guest);
		int node = 0;
		for (TestBrowser browser : List.of(visitor(), guest)) {
			assertEquals(200, redeem(browser, link).statusCode());
			TestSocket socket = open(browser, SERVER.base, id);
			JSONObject ready = socket.next("ready");
			assertEquals("editor", ready.getJSONObject("shared").getString("role"));
			assertFalse(ready.has("guest"));
			socket.op("add_node", NODE.formatted("N" + node++));
			socket.next("accepted");
			String author = lastAuthor(id);
			assertTrue(author.matches("link:[0-9a-f-]{36}"), author);
			assertEquals(200, browser.script("POST", "/api/v1/networks/" + id + "/actions/add_node", NODE.formatted("N" + node++))
					.statusCode());
			assertEquals(author, lastAuthor(id), "the same holder over REST");
			socket.op("rename_network", "{\"name\":\"Taken\"}");
			assertEquals("forbidden_role", socket.next("rejected").getJSONObject("error").getString("code"));
			// opening the link again is the same holder still
			assertEquals(200, redeem(browser, link).statusCode());
			socket.op("add_node", NODE.formatted("N" + node++));
			socket.next("accepted");
			assertEquals(author, lastAuthor(id));
			socket.ws.abort();
		}
		assertEquals(200, guest.send("GET", "/api/networks/" + guests, null).statusCode(), "still a guest on their own");
	}

	/** #1349: "a grant cookie from a share link expires together with that link". */
	@Test
	void theCookieEndsWithTheLinkAndSoDoesTheAccess() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		String longer = create(owner);
		// whole microseconds, as PostgreSQL keeps them: it rounds what Linux's clock adds, to either side
		Instant end = Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.MICROS);
		JSONObject hour = share(owner, id, "viewer", end);
		assertEquals(end, Instant.parse(hour.getString("expiresAt")));
		TestBrowser reader = visitor();
		long lasts = cookieLasts(redeem(reader, hour));
		assertTrue(lasts > 3500 && lasts <= 3600, "" + lasts);

		// one cookie for every link: it stays until the last of them ends, and each link ends by itself
		long ninetyDays = Duration.ofDays(90).toSeconds();
		assertTrue(cookieLasts(redeem(reader, share(owner, longer, "viewer", null))) > ninetyDays - 100);
		assertTrue(cookieLasts(redeem(reader, hour)) > ninetyDays - 100);
		assertEquals(200, reader.send("GET", "/api/networks/" + id, null).statusCode());

		links.setClock(() -> end); // the browser still sends the cookie
		assertEquals("404 unknown_network", code(reader.send("GET", "/api/networks/" + id, null)));
		assertEquals("404 unknown_link", code(redeem(reader, hour)));
		assertEquals(200, reader.send("GET", "/api/networks/" + longer, null).statusCode());

		links.setClock(() -> Instant.now().plus(Duration.ofDays(91)));
		assertEquals("404 unknown_network", code(reader.send("GET", "/api/networks/" + longer, null)));
	}

	/** On a server that looks often: an open editor whose link ends is closed though nobody edits. */
	@Test
	void anOpenEditorIsClosedWhenItsLinkEnds() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		try (ConfigurableApplicationContext quick = new SpringApplicationBuilder(WebServerApplication.class)
				.profiles("postgres").run(SERVER.arguments("--unbbayes.web.grace-check-ms=200"))) {
			String base = "http://localhost:" + quick.getEnvironment().getRequiredProperty("local.server.port");
			TestBrowser reader = visitor();
			redeem(reader, share(owner, id, "viewer", Instant.now().plusSeconds(4)));
			TestBrowser again = visitor();
			redeem(again, share(owner, id, "viewer", Instant.now().plusSeconds(4)));
			TestSocket ending = open(reader, base, id);
			TestSocket staying = open(again, base, id);
			ending.next("ready");
			staying.next("ready");
			redeem(again, share(owner, id, "viewer", null)); // another link keeps this one in
			assertEquals(4403, ending.closed.get(20, TimeUnit.SECONDS));
			staying.op("describe_network", "{}");
			staying.next("accepted");
			staying.ws.abort();
		}
	}

	@Test
	void aSignedInPersonHasTheLinkUntilTheySignOut() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		String at = "/api/networks/" + id;
		JSONObject link = share(owner, id, "editor", null);
		TestBrowser bia = signedIn("Bia");
		assertEquals(200, redeem(bia, link).statusCode());
		assertFalse(bia.cookies.containsKey(GrantCookies.NAME), "her session has it, not her browser");
		assertEquals(200, bia.script("POST", "/api/v1/networks/" + id + "/actions/add_node", NODE.formatted("A")).statusCode());
		assertTrue(lastAuthor(id).startsWith("user:"), "she is who she is");
		assertFalse(bia.send("GET", "/api/networks", null).body().contains(id), "shared with her, not hers");
		assertEquals(204, bia.script("POST", "/auth/logout", null).statusCode());
		assertEquals("404 unknown_network", code(bia.send("GET", at, null)));

		// the other way round: what a browser opened before signing in stays open
		TestBrowser caio = visitor();
		assertEquals(200, redeem(caio, link).statusCode());
		SERVER.provider.person = new Person("share-" + UUID.randomUUID(), "Caio", null, null);
		caio.signIn("mock", "/");
		assertEquals(200, caio.send("GET", at, null).statusCode());
	}

	@Test
	void onlyTheOwnerSharesAndOnlyWithinTheRules() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		String at = "/api/networks/" + id + "/share-links";
		String viewer = "{\"role\":\"viewer\"}";
		JSONObject link = share(owner, id, "editor", null);
		TestBrowser holder = visitor();
		redeem(holder, link);
		TestBrowser bia = signedIn("Bia");
		assertEquals("404 unknown_network", code(bia.script("POST", at, viewer)));
		redeem(bia, link);
		for (HttpResponse<String> refused : List.of(bia.script("POST", at, viewer), bia.send("GET", at, null),
				bia.script("DELETE", at + "/" + link.getString("id"), null))) {
			assertEquals("403 forbidden_role", code(refused));
		}
		assertEquals("401 login_required", code(holder.script("POST", at, viewer)));
		TestBrowser guest = visitor();
		assertEquals("401 login_required", code(guest.script("POST", "/api/networks/" + create(guest) + "/share-links", viewer)));

		for (String bad : List.of("{}", "{\"role\":\"owner\"}", "{\"role\":\"viewer\",\"expiresAt\":\"tomorrow\"}",
				"{\"role\":\"viewer\",\"expiresAt\":\"2020-01-01T00:00:00Z\"}",
				"{\"role\":\"viewer\",\"expiresAt\":\"+294277-01-01T00:00:00Z\"}")) { // later than the database can store
			assertEquals("400 invalid_arguments", code(owner.script("POST", at, bad)), bad);
		}
		for (String token : List.of("null", "\"\"", "\"short\"", "\"" + Secrets.random() + "\"")) {
			assertEquals("404 unknown_link", code(holder.script("POST", "/api/share-links/redeem", "{\"token\":" + token + "}")));
		}
		// another network's link cannot be revoked through one's own
		String hers = create(bia);
		assertEquals("404 unknown_link",
				code(bia.script("DELETE", "/api/networks/" + hers + "/share-links/" + link.getString("id"), null)));
		for (int made = 1; made < 20; made++) {
			share(owner, id, "viewer", null);
		}
		assertEquals("400 not_allowed", code(owner.script("POST", at, viewer)));

		assertEquals(204, owner.script("DELETE", "/api/networks/" + id, null).statusCode());
		assertEquals("410 deleted_network", code(owner.script("POST", at, viewer)));
		assertEquals("410 deleted_network", code(holder.send("GET", "/api/networks/" + id, null)));
	}

	/** A page of another site cannot make this browser share a network. */
	@Test
	void sharingNeedsTheCsrfToken() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		assertEquals(403, owner.send("POST", "/api/networks/" + id + "/share-links", "{\"role\":\"editor\"}", "application/json")
				.statusCode());
		assertEquals("[]", owner.send("GET", "/api/networks/" + id + "/share-links", null).body());
	}

	@Test
	void theDatabaseHoldsNoSecretAndForgetsWhatIsOver() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		JSONObject link = share(owner, id, "viewer", null);
		TestBrowser reader = visitor();
		redeem(reader, link);
		String rows = jdbc.queryForList("select l::text || g::text from share_links l join link_grants g on g.share_link_id = l.id"
				+ " where l.network_id = ?", String.class, id).toString();
		assertTrue(rows.contains(Secrets.hash(link.getString("token"))), rows);
		assertFalse(rows.contains(link.getString("token")) || rows.contains(reader.cookies.get(GrantCookies.NAME)), rows);

		owner.script("DELETE", "/api/networks/" + id + "/share-links/" + link.getString("id"), null);
		String count = "select count(*) from share_links where network_id = '" + id + "'";
		links.purge();
		assertEquals(1, jdbc.queryForObject(count, Integer.class), "kept for a while");
		links.setClock(() -> Instant.now().plus(Duration.ofDays(31)));
		links.purge();
		assertEquals(0, jdbc.queryForObject(count, Integer.class));
	}
}
