package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import unbbayes.web.WebServerApplication;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpRecord;
import unbbayes.web.network.Ownership;

/**
 * Networks owned by accounts (#1349, login ADR docs/design/web-login.md §5) over real HTTP and WebSockets, with people
 * signed in through the mock provider. Needs Docker, for PostgreSQL.
 */
class NetworkAccessTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final AtomicInteger NEXT = new AtomicInteger(1);

	private final HttpClient http = HttpClient.newHttpClient();
	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);

	/** A browser, or with no sign-in a script: it keeps cookies and echoes the CSRF token. */
	private final class Browser {
		/** The server it talks to; its cookies are good on any server with the same database. */
		String base = SERVER.base;
		final Map<String, String> cookies = new LinkedHashMap<>();
		final String address = "203.0.113." + NEXT.getAndIncrement();

		HttpResponse<String> send(String method, String path, String type, String body, String... headers) throws Exception {
			HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path)).method(method,
					body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
					.header("X-Forwarded-For", address);
			if (body != null) {
				request.header("Content-Type", type);
			}
			if (!cookies.isEmpty()) {
				request.header("Cookie", cookieHeader());
				request.header("X-XSRF-TOKEN", cookies.getOrDefault(SecurityConfig.CSRF_COOKIE, ""));
			}
			if (headers.length > 0) {
				request.headers(headers);
			}
			HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
			for (String cookie : response.headers().allValues("set-cookie")) {
				String value = cookie.substring(cookie.indexOf('=') + 1).split(";", 2)[0];
				cookies.put(cookie.substring(0, cookie.indexOf('=')), value);
			}
			return response;
		}

		HttpResponse<String> json(String method, String path, String body, String... headers) throws Exception {
			return send(method, path, "application/json", body, headers);
		}

		String cookieHeader() {
			return cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; "));
		}

		/** Signs a new person in; returns their account's id. */
		String signIn() throws Exception {
			String subject = "access-" + UUID.randomUUID();
			SERVER.provider.deny = false;
			SERVER.provider.person = new Person(subject, "Ana", null, null);
			json("GET", "/api/account", null);
			HttpResponse<String> start = send("POST", "/auth/login/mock", "application/x-www-form-urlencoded",
					"_csrf=" + URLEncoder.encode(cookies.get(SecurityConfig.CSRF_COOKIE), StandardCharsets.UTF_8) + "&returnTo=%2F");
			String back = http.send(HttpRequest.newBuilder(URI.create(start.headers().firstValue("location").orElseThrow()))
					.build(), HttpResponse.BodyHandlers.ofString()).headers().firstValue("location").orElseThrow();
			assertEquals(302, json("GET", back.substring(SignInServer.BASE_URL.length()), null).statusCode());
			assertTrue(new JSONObject(json("GET", "/api/account", null).body()).getBoolean("signedIn"));
			return SERVER.context.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
					.queryForObject("select user_id::text from identities where subject = ?", String.class, subject);
		}

		String create() throws Exception {
			HttpResponse<String> made = json("POST", "/api/v1/networks", "{\"name\":\"Mine\"}");
			assertEquals(201, made.statusCode(), made.body());
			JSONObject body = new JSONObject(made.body());
			assertTrue(body.isNull("ownerToken"), "an account needs no owner token: " + body);
			return body.getString("id");
		}

		TestSocket open(String id) {
			// with sign-in on the author is ignored, even a reserved one
			return open(id, "admin");
		}

		TestSocket open(String id, String author) {
			TestSocket socket = new TestSocket();
			WebSocket.Builder builder = http.newWebSocketBuilder().header("Origin", "http://localhost")
					.header("X-Forwarded-For", address);
			if (!cookies.isEmpty()) {
				builder.header("Cookie", cookieHeader());
			}
			socket.ws = builder.buildAsync(URI.create(base.replace("http", "ws") + "/ws/networks/" + id
					+ "?author=" + author), socket).join();
			return socket;
		}
	}

	private static String code(HttpResponse<String> response) {
		return response.statusCode() + " " + new JSONObject(response.body()).optString("code");
	}

	/** A network from before accounts, with a network in it. */
	private String legacy() throws Exception {
		String id = networks.create();
		assertTrue(networks.submit(id, new Op("web-1", "first", 0, "new_network", new JSONObject().put("name", "Old")))
				.get(20, TimeUnit.SECONDS).isAccepted());
		return id;
	}

	private OpRecord last(String id) {
		List<OpRecord> ops = networks.opsAfter(id, 0);
		return ops.get(ops.size() - 1);
	}

	/** Asks every route on one network, and expects the answer for an id nobody has. */
	private void assertHiddenOnEveryRoute(String id, List<Browser> callers) throws Exception {
		String missing = UUID.randomUUID().toString();
		int routes = 0;
		var mappings = SERVER.context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class)
				.getHandlerMethods().keySet();
		for (var mapping : mappings) {
			for (String pattern : mapping.getPatternValues()) {
				if (!pattern.contains("/networks/{id}")) {
					continue;
				}
				for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
					String path = pattern.replace("{action}", "describe_network").replace("{link}", UUID.randomUUID().toString())
							.replace("{member}", UUID.randomUUID().toString()) + (method == RequestMethod.GET
							&& pattern.contains("{action}") ? "?args=%7B%7D" : "");
					String body = method == RequestMethod.GET || method == RequestMethod.DELETE ? null : "{}";
					for (Browser caller : callers) {
						HttpResponse<String> hidden = caller.json(method.name(), path.replace("{id}", id), body);
						HttpResponse<String> none = caller.json(method.name(), path.replace("{id}", missing), body);
						assertEquals("404 unknown_network", code(hidden), method + " " + path);
						assertEquals(none.statusCode(), hidden.statusCode(), method + " " + path);
						assertEquals(none.body().replace(missing, "X"), hidden.body().replace(id, "X"), method + " " + path);
					}
					routes++;
				}
			}
		}
		// GET, PATCH, DELETE, query, export and restore under both paths, and v1's two action routes
		assertTrue(routes >= 14, "only " + routes + " routes found");
	}

	/**
	 * Every route on one network that this server has, found from Spring's own table, so that a new one cannot forget
	 * the check: a stranger gets 404 unknown_network, in the same words as for an id nobody has.
	 */
	@Test
	void everyRouteOnANetworkHidesItFromStrangers() throws Exception {
		Browser owner = new Browser();
		owner.signIn();
		String id = owner.create();
		Browser stranger = new Browser();
		stranger.signIn();
		assertHiddenOnEveryRoute(id, List.of(stranger, new Browser()));
		assertEquals(200, owner.json("GET", "/api/v1/networks/" + id, null).statusCode(), "still there");
	}

	@Test
	void anOwnerEditsRenamesDeletesAndRestoresWithNoToken() throws Exception {
		Browser owner = new Browser();
		String user = owner.signIn();
		String id = owner.create();
		assertEquals(Ownership.ofUser(UUID.fromString(user)), networks.ownership(id).orElseThrow());
		String at = "/api/v1/networks/" + id;
		assertEquals(200, owner.json("POST", at + "/actions/add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}").statusCode());
		assertEquals("user:" + user, last(id).author());
		assertEquals(200, owner.json("PATCH", at, "{\"name\":\"New name\"}").statusCode());
		assertEquals("user:" + user, last(id).author());
		assertEquals(204, owner.json("DELETE", at, null).statusCode());
		assertEquals("410 deleted_network", code(owner.json("GET", at, null)));
		// a stranger does not learn that it was ever there
		assertEquals("404 unknown_network", code(new Browser().json("GET", at, null)));
		assertEquals(200, owner.json("POST", at + "/restore", "{}").statusCode());
		assertEquals(200, owner.json("GET", at, null).statusCode());
	}

	/** A conditional read must not answer 304 to a stranger who guesses the ETag. */
	@Test
	void aStrangerCannotProbeWithAnETag() throws Exception {
		Browser owner = new Browser();
		owner.signIn();
		String at = "/api/v1/networks/" + owner.create();
		String tag = owner.json("GET", at, null).headers().firstValue("etag").orElseThrow();
		assertEquals(304, owner.json("GET", at, null, "If-None-Match", tag).statusCode());
		assertEquals(404, new Browser().json("GET", at, null, "If-None-Match", tag).statusCode());
	}

	@Test
	void theListHasTheCallersOwnNetworksAndNobodyElses() throws Exception {
		Browser ana = new Browser();
		ana.signIn();
		String mine = ana.create();
		Browser bia = new Browser();
		bia.signIn();
		String hers = bia.create();
		networks.create(); // a legacy one, which is not for listing either
		for (String path : new String[] { "/api/networks", "/api/v1/networks" }) {
			HttpResponse<String> list = ana.json("GET", path, null);
			JSONArray entries = new JSONArray(list.body());
			assertEquals(1, entries.length(), list.body());
			assertEquals(mine, entries.getJSONObject(0).getString("id"));
			assertFalse(list.body().contains(hers));
			assertTrue(list.headers().firstValue("cache-control").orElse("").contains("private"));
			assertTrue(list.headers().allValues("vary").toString().contains("Cookie"));
			assertEquals("[]", new Browser().json("GET", path, null).body());
		}
	}

	@Test
	void creatingAndImportingNeedAnAccount() throws Exception {
		long before = networks.networkCount();
		HttpResponse<String> refused = new Browser().json("POST", "/api/v1/networks", "{\"name\":\"N\"}");
		assertEquals("401 login_required", code(refused));
		assertTrue(refused.headers().firstValue("www-authenticate").isEmpty(), "a limit, not a challenge");
		String file = "--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.net\"\r\n"
				+ "Content-Type: text/plain\r\n\r\nnet {}\nnode A { states = (\"x\" \"y\"); }\npotential (A) { data = (0.5 0.5); }\r\n--b--\r\n";
		assertEquals("401 login_required",
				code(new Browser().send("POST", "/api/networks/import", "multipart/form-data; boundary=b", file)));
		assertEquals(before, networks.networkCount());

		Browser owner = new Browser();
		String user = owner.signIn();
		HttpResponse<String> made = owner.send("POST", "/api/networks/import", "multipart/form-data; boundary=b", file);
		assertEquals(201, made.statusCode(), made.body());
		String id = new JSONObject(made.body()).getString("id");
		assertEquals(Ownership.ofUser(UUID.fromString(user)), networks.ownership(id).orElseThrow());
		assertEquals("user:" + user, last(id).author());
	}

	/** Networks from before sign-in was turned on keep working by their link; only their maker renames or deletes them. */
	@Test
	void aLegacyNetworkStillOpensByItsLink() throws Exception {
		String id = legacy();
		String token = networks.issueOwnerToken(id);
		String at = "/api/v1/networks/" + id;
		Browser anyone = new Browser();
		assertEquals(200, anyone.json("POST", at + "/actions/add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}").statusCode());
		assertEquals("rest", last(id).author());
		assertEquals(200, anyone.json("GET", at, null).statusCode());
		assertEquals("403 not_owner", code(anyone.json("PATCH", at, "{\"name\":\"Taken\"}")));
		assertEquals("403 not_owner", code(anyone.json("POST", at + "/actions/batch",
				"{\"actions\":[{\"action\":\"rename_network\",\"args\":{\"name\":\"Taken\"}}]}")));
		assertEquals("403 not_owner", code(anyone.json("DELETE", at, null)));
		assertEquals(200, anyone.json("PATCH", at, "{\"name\":\"Ours\"}", "X-Owner-Token", token).statusCode());
		assertEquals(204, anyone.json("DELETE", at, null, "X-Owner-Token", token).statusCode());
	}

	/** Claiming moves a network from "anyone with the link" to its owner, also for those who have it open. */
	@Test
	void claimingALegacyNetworkMakesItPrivateForEveryone() throws Exception {
		String id = legacy();
		String token = networks.issueOwnerToken(id);
		String at = "/api/v1/networks/" + id;
		Browser owner = new Browser();
		owner.signIn();
		Browser stranger = new Browser();
		stranger.signIn();
		TestSocket mine = owner.open(id);
		TestSocket theirs = stranger.open(id);
		TestSocket nobodys = new Browser().open(id);
		for (TestSocket socket : List.of(mine, theirs, nobodys)) {
			socket.next("ready");
		}
		assertEquals("403 not_owner", code(stranger.json("POST", at + "/claim", null)));
		assertEquals("401 login_required", code(new Browser().json("POST", at + "/claim", null, "X-Owner-Token", token)));
		assertEquals(200, stranger.json("GET", at, null).statusCode(), "nothing changed yet");

		HttpResponse<String> claimed = owner.json("POST", at + "/claim", null, "X-Owner-Token", token);
		assertEquals(200, claimed.statusCode(), claimed.body());
		assertEquals(id, new JSONObject(claimed.body()).getString("id"));

		assertEquals(4403, theirs.closed.get(20, TimeUnit.SECONDS));
		assertEquals(4401, nobodys.closed.get(20, TimeUnit.SECONDS));
		mine.op("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
		mine.next("accepted");
		assertEquals("404 unknown_network", code(stranger.json("GET", at, null)));
		assertEquals("404 unknown_network", code(new Browser().json("DELETE", at, null, "X-Owner-Token", token)));
		assertTrue(owner.json("GET", "/api/networks", null).body().contains(id));
		mine.ws.abort();
	}

	@Test
	void aSocketOpensOnlyForSomeoneWithAccess() throws Exception {
		Browser owner = new Browser();
		String user = owner.signIn();
		String id = owner.create();
		String missing = UUID.randomUUID().toString();
		Browser stranger = new Browser();
		stranger.signIn();
		for (String hidden : new String[] { id, missing }) {
			assertEquals(4403, stranger.open(hidden).closed.get(20, TimeUnit.SECONDS));
			assertEquals(4401, new Browser().open(hidden).closed.get(20, TimeUnit.SECONDS));
		}
		TestSocket socket = owner.open(id);
		socket.next("ready");
		socket.op("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
		socket.next("accepted");
		assertEquals("user:" + user, last(id).author(), "the server names the author, not the client");
		socket.ws.abort();
	}

	/** What a caller may do is asked again for every op, not only on connecting. */
	@Test
	void aSocketWhoseCallerLosesAccessIsClosedAtTheNextOp() throws Exception {
		Browser owner = new Browser();
		owner.signIn();
		String id = owner.create();
		String other = new Browser().signIn();
		TestSocket socket = owner.open(id);
		socket.next("ready");
		SERVER.context.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
				.update("update network set owner_user_id = ?::uuid where id = ?", other, id);
		long version = networks.version(id);
		socket.op("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
		assertEquals(4403, socket.closed.get(20, TimeUnit.SECONDS));
		assertEquals(version, networks.version(id));
	}

	@Test
	void renamingALegacyNetworkOverASocketIsRefusedAndTheSocketStaysOpen() throws Exception {
		String id = legacy();
		TestSocket socket = new Browser().open(id);
		socket.next("ready");
		socket.op("rename_network", "{\"name\":\"Taken\"}");
		assertEquals("not_owner", socket.next("rejected").getJSONObject("error").getString("code"));
		socket.op("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
		socket.next("accepted");
		assertEquals("anonymous", last(id).author());
		socket.ws.abort();
	}

	/** The editor renames over its WebSocket, so the browser that made the network sends its owner token there (#2972). */
	@Test
	void theOwnerTokensHolderRenamesALegacyNetworkOverASocket() throws Exception {
		String id = legacy();
		String token = networks.issueOwnerToken(id);
		TestSocket other = new Browser().open(id);
		assertTrue(other.next("ready").getBoolean("renameNeedsToken"));
		TestSocket maker = new Browser().open(id);
		assertTrue(maker.next("ready").getBoolean("renameNeedsToken"), "the server cannot know yet who holds the token");
		maker.op("rename_network", "{\"name\":\"Wrong\"}", "not-the-token");
		assertEquals("not_owner", maker.next("rejected").getJSONObject("error").getString("code"));
		maker.op("rename_network", "{\"name\":\"Garden\"}", token);
		maker.next("accepted");
		maker.op("batch", "{\"actions\":[{\"action\":\"rename_network\",\"args\":{\"name\":\"Garden 2\"}}]}", token);
		maker.next("accepted");
		// having sent it once gives this connection nothing
		maker.op("rename_network", "{\"name\":\"Garden 3\"}");
		assertEquals("not_owner", maker.next("rejected").getJSONObject("error").getString("code"));
		// nobody else sees the token, and the log does not keep it
		assertFalse(other.next("op").toString().contains(token));
		assertFalse(networks.opsAfter(id, 0).toString().contains(token));

		Browser ana = new Browser();
		ana.signIn();
		TestSocket own = ana.open(ana.create());
		assertFalse(own.next("ready").has("renameNeedsToken"));
		own.op("rename_network", "{\"name\":\"Mine too\"}");
		own.next("accepted");
		for (TestSocket socket : List.of(other, maker, own)) {
			socket.ws.abort();
		}
	}

	/** Found in the review of #2957: new_network over a socket renamed and emptied a legacy network. */
	@Test
	void nobodyReplacesANetworkOverASocketNotEvenItsOwner() throws Exception {
		Browser ana = new Browser();
		ana.signIn();
		String created = "{\"name\":\"Taken\",\"nodes\":[{\"name\":\"B\",\"states\":[\"x\",\"y\"],\"probabilities\":[0.5,0.5]}]}";
		String[][] makers = { { "new_network", "{\"name\":\"Taken\"}" }, { "create_network", created },
				{ "batch", "{\"actions\":[{\"action\":\"new_network\",\"args\":{\"name\":\"Taken\"}}]}" } };
		String old = legacy();
		String own = ana.create();
		for (TestSocket socket : List.of(new Browser().open(old), ana.open(own))) {
			socket.next("ready");
			socket.op("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
			socket.next("accepted");
			for (String[] maker : makers) {
				socket.op(maker[0], maker[1]);
				assertEquals("not_allowed", socket.next("rejected").getJSONObject("error").getString("code"), maker[0]);
			}
			// still open, and node A is still there to edit
			socket.op("remove_node", "{\"name\":\"A\"}");
			socket.next("accepted");
			socket.ws.abort();
		}
	}

	/**
	 * An operator turns sign-in off, for example because it has a fault (#2968): a second server on the same database,
	 * with {@code auth.mode=off} and every network listed.
	 */
	@Test
	void turningSignInOffOpensNothingThatWasMadeWithItOn() throws Exception {
		Browser owner = new Browser();
		owner.signIn();
		String own = owner.create();
		String guests = networks.create(null, Ownership.ofGuest("0123456789abcdef"));
		String agents = networks.create(null, Ownership.TOKEN_ONLY);
		assertTrue(networks.submit(agents, new Op("admin", "first", 0, "new_network", new JSONObject().put("name", "Agent's")))
				.get(20, TimeUnit.SECONDS).isAccepted());
		String agentsToken = networks.issueOwnerToken(agents);
		String old = legacy();
		String made;
		try (ConfigurableApplicationContext off = new SpringApplicationBuilder(WebServerApplication.class)
				.profiles("postgres").run(SERVER.arguments("--unbbayes.web.auth.mode=off", "--unbbayes.web.list-networks=all",
						"--unbbayes.web.mcp.token=mcp-test", "--unbbayes.web.admin-token=admin-test"))) {
			String base = "http://localhost:" + off.getEnvironment().getRequiredProperty("local.server.port");
			Browser anyone = new Browser();
			anyone.base = base;
			owner.base = base; // the session cookie means nothing here
			for (String id : List.of(own, guests)) {
				assertHiddenOnEveryRoute(id, List.of(anyone, owner));
			}
			for (String id : List.of(own, guests, agents, UUID.randomUUID().toString())) {
				assertEquals(4404, anyone.open(id).closed.get(20, TimeUnit.SECONDS));
			}

			// the agent's: its owner token reads it and no more
			assertEquals("400 not_allowed", code(anyone.json("POST", "/api/v1/share-links/redeem", "{\"token\":\"x\"}")));
			assertEquals("400 not_allowed", code(anyone.json("POST", "/api/v1/networks/" + old + "/share-links", "{}")));

			String path = "/api/v1/networks/" + agents;
			assertEquals("404 unknown_network", code(anyone.json("GET", path, null)));
			assertEquals(200, anyone.json("GET", path, null, "X-Owner-Token", agentsToken).statusCode());
			assertEquals("403 forbidden_role",
					code(anyone.json("PATCH", path, "{\"name\":\"Taken\"}", "X-Owner-Token", agentsToken)));

			// a legacy network is as before: anyone with the id renames it, by REST and over a socket
			assertEquals(200, anyone.json("PATCH", "/api/v1/networks/" + old, "{\"name\":\"Older\"}").statusCode());
			TestSocket socket = anyone.open(old, "web-1");
			socket.next("ready");
			socket.op("rename_network", "{\"name\":\"Oldest\"}");
			socket.next("accepted");
			socket.ws.abort();
			made = new JSONObject(anyone.json("POST", "/api/v1/networks", "{\"name\":\"New\"}").body()).getString("id");

			// no list shows what was made with sign-in on
			String listed = anyone.json("GET", "/api/v1/networks?limit=200", null).body();
			String resources = mcp(base, "resources/list", new JSONObject()).toString();
			for (String list : List.of(listed, resources)) {
				assertTrue(list.contains(old) && list.contains(made), list);
				for (String id : List.of(own, guests, agents)) {
					assertFalse(list.contains(id), list);
				}
			}

			// the operator's token works as with sign-in on: MCP edits, REST deletes and restores
			JSONObject edited = mcp(base, "tools/call", new JSONObject().put("name", "add_node").put("arguments",
					new JSONObject().put("network", own).put("name", "A").put("states", new JSONArray(List.of("x", "y")))));
			assertFalse(edited.getJSONObject("result").optBoolean("isError"), edited.toString());
			assertEquals(204, anyone.json("DELETE", "/api/v1/networks/" + own, null, "X-Owner-Token", "admin-test").statusCode());
			assertHiddenOnEveryRoute(own, List.of(anyone));
			assertEquals(200, anyone.json("POST", "/api/v1/networks/" + own + "/restore", null, "X-Owner-Token", "admin-test").statusCode());
		}
		// sign-in is on again: nothing was converted
		owner.base = SERVER.base;
		assertEquals(200, owner.json("GET", "/api/v1/networks/" + own, null).statusCode());
		assertTrue(owner.json("GET", "/api/v1/networks", null).body().contains(own));
		assertEquals("404 unknown_network", code(new Browser().json("GET", "/api/v1/networks/" + own, null)));
		assertEquals(Ownership.LEGACY, networks.ownership(made).orElseThrow());
	}

	/**
	 * The end of the grace period for networks from before accounts, on a second server that has a date for it, whose
	 * clock then passes that date.
	 */
	@Test
	void afterTheGracePeriodALegacyNetworkIsItsTokenHoldersToClaimUntilThePurge() throws Exception {
		Instant end = Instant.now().plus(Duration.ofDays(80)).truncatedTo(ChronoUnit.SECONDS);
		try (ConfigurableApplicationContext grace = new SpringApplicationBuilder(WebServerApplication.class)
				.profiles("postgres").run(SERVER.arguments("--unbbayes.web.auth.legacy-grace-end=" + end,
						"--unbbayes.web.grace-check-ms=200", "--unbbayes.web.auth.privacy-notice=https://uni.example/privacy",
						"--unbbayes.web.auth.terms-of-use=https://uni.example/terms"))) {
			String base = "http://localhost:" + grace.getEnvironment().getRequiredProperty("local.server.port");
			Browser owner = new Browser();
			owner.signIn();
			owner.base = base;
			Browser anyone = new Browser();
			anyone.base = base;
			String id = legacy();
			String token = networks.issueOwnerToken(id);
			String unclaimed = legacy();
			String own = owner.create();

			// during it: open by the link, and every answer says until when, a refusal and the older paths included
			for (HttpResponse<String> answer : List.of(anyone.json("GET", "/api/v1/networks/" + id, null),
					anyone.json("GET", "/api/networks/" + id + "/export", null),
					anyone.json("POST", "/api/v1/networks/" + id + "/actions/add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}"),
					anyone.json("PATCH", "/api/v1/networks/" + id, "{\"name\":\"Taken\"}"))) {
				assertEquals(answer.request().method().equals("PATCH") ? 403 : 200, answer.statusCode(), answer.body());
				assertEquals("@" + end.minus(Duration.ofDays(90)).getEpochSecond(),
						answer.headers().firstValue("deprecation").orElseThrow());
				String sunset = answer.headers().firstValue("sunset").orElseThrow();
				assertEquals(29, sunset.length(), "an HTTP date has a fixed length: " + sunset);
				assertEquals(end, Instant.from(DateTimeFormatter.RFC_1123_DATE_TIME.parse(sunset)));
				assertTrue(answer.headers().firstValue("link").orElseThrow().contains("rel=\"deprecation\""));
			}
			for (HttpResponse<String> other : List.of(owner.json("GET", "/api/v1/networks/" + own, null),
					owner.json("GET", "/api/v1/networks", null), anyone.json("GET", "/api/v1/networks/" + own, null))) {
				assertTrue(other.headers().firstValue("sunset").isEmpty(), other.uri().toString());
				assertTrue(other.headers().firstValue("deprecation").isEmpty(), other.uri().toString());
			}
			TestSocket theirs = anyone.open(id);
			TestSocket signedIn = owner.open(id);
			TestSocket mine = owner.open(own);
			for (TestSocket socket : List.of(theirs, signedIn)) {
				JSONObject ready = socket.next("ready");
				assertTrue(ready.getBoolean("legacy"));
				assertEquals(end.toString(), ready.getString("linkEnds"), "the editor shows this date");
			}
			JSONObject ready = mine.next("ready");
			assertFalse(ready.has("legacy"));
			assertFalse(ready.has("linkEnds"));
			// and for a network that opens no more, to whoever still has its owner token: 7 days as for a guest's (kept-for)
			JSONObject info = new JSONObject(anyone.json("GET", "/api/info", null).body());
			JSONObject dates = info.getJSONObject("legacyLinks");
			assertEquals(end.toString(), dates.getString("end"));
			assertEquals(end.plus(Duration.ofDays(7)).toString(), dates.getString("claimBy"));
			// the operator's own notice, which the footer and the cookie bar link (#3558)
			assertEquals("https://uni.example/privacy", info.getString("privacyNotice"));
			assertEquals("https://uni.example/terms", info.getString("termsOfUse"));

			grace.getBean(Authorizer.class).setClock(() -> end);
			// nobody edits, so only the server's own regular check can close them
			assertEquals(4401, theirs.closed.get(20, TimeUnit.SECONDS));
			assertEquals(4403, signedIn.closed.get(20, TimeUnit.SECONDS));
			mine.op("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
			mine.next("accepted");
			mine.ws.abort();
			assertHiddenOnEveryRoute(id, List.of(anyone, owner));
			assertEquals(4401, anyone.open(id).closed.get(20, TimeUnit.SECONDS));

			String at = "/api/v1/networks/" + id;
			HttpResponse<String> read = anyone.json("GET", at, null, "X-Owner-Token", token);
			assertEquals(200, read.statusCode(), read.body());
			assertTrue(read.headers().firstValue("sunset").isEmpty(), "that is past");

			// the clean-up, long after: both are deleted, and only the token still brings one back
			var jdbc = grace.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
			for (String old : List.of(id, unclaimed)) {
				jdbc.update("update op set created_at = now() - interval '30 days' where network_id = ?", old);
			}
			grace.getBean(NetworkService.class).expireLegacyNetworks(Instant.now().minus(Duration.ofDays(20)));
			assertTrue(networks.isDeleted(id) && networks.isDeleted(unclaimed));
			assertHiddenOnEveryRoute(id, List.of(anyone, owner));
			assertEquals("401 login_required", code(anyone.json("POST", at + "/claim", null, "X-Owner-Token", token)));
			for (Browser holder : List.of(anyone, owner)) {
				for (HttpResponse<String> answer : List.of(holder.json("GET", at, null, "X-Owner-Token", token),
						holder.json("POST", at + "/restore", null, "X-Owner-Token", token),
						holder.json("DELETE", at, null, "X-Owner-Token", token))) {
					assertEquals("410 deleted_network", code(answer), answer.request().method());
					assertTrue(new JSONObject(answer.body()).getString("hint").contains("claim"), answer.body());
				}
			}
			HttpResponse<String> claimed = owner.json("POST", at + "/claim", null, "X-Owner-Token", token);
			assertEquals(200, claimed.statusCode(), claimed.body());
			assertTrue(claimed.body().contains("\"A\""), "with what was in it: " + claimed.body());
			assertEquals(200, owner.json("GET", at, null).statusCode());
			assertTrue(owner.json("GET", "/api/v1/networks", null).body().contains(id));
		}
	}

	private JSONObject mcp(String base, String method, JSONObject params) throws Exception {
		JSONObject call = new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", params);
		HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + "/mcp"))
				.header("Authorization", "Bearer mcp-test").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(call.toString())).build(), HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode(), response.body());
		return new JSONObject(response.body());
	}
}
