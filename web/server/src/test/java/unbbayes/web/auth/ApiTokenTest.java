package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.network.NetworkService;

/**
 * Personal access tokens (#1352, login ADR docs/design/web-login.md §6) over real HTTP: who can make one, what each scope
 * opens in REST v1, and that one that is wrong, expired or revoked opens nothing. Needs Docker, for PostgreSQL.
 */
class ApiTokenTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final String TOKENS = "/api/account/tokens";
	private static final String NETWORKS = "/api/v1/networks";
	private static final String NODE = "{\"name\":\"%s\",\"states\":[\"x\",\"y\"]}";

	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);
	private final ApiTokens tokens = SERVER.context.getBean(ApiTokens.class);
	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);

	@AfterEach
	void resetClock() {
		tokens.setClock(Instant::now);
	}

	private static String code(HttpResponse<String> response) {
		return response.statusCode() + " " + new JSONObject(response.body()).optString("code");
	}

	private static TestBrowser signedIn() throws Exception {
		SERVER.provider.deny = false;
		SERVER.provider.person = new Person("token-" + UUID.randomUUID(), "Ana", null, null);
		TestBrowser browser = new TestBrowser();
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		return browser;
	}

	private static String wanted(String name, int days, String... scopes) {
		return new JSONObject().put("name", name).put("expiresInDays", days).put("scopes", new JSONArray(scopes)).toString();
	}

	private static JSONObject make(TestBrowser owner, int days, String... scopes) throws Exception {
		HttpResponse<String> made = owner.script("POST", TOKENS, wanted("Laptop", days, scopes));
		assertEquals(201, made.statusCode(), made.body());
		assertEquals("no-store", made.headers().firstValue("cache-control").orElse(""));
		return new JSONObject(made.body());
	}

	/** A script with this token, from an address of its own, and with no cookies. */
	private static TestBrowser script(String token) {
		TestBrowser script = new TestBrowser();
		script.headers.put("Authorization", "Bearer " + token);
		return script;
	}

	private static HttpResponse<String> json(TestBrowser script, String method, String path, String body) throws Exception {
		return script.send(method, path, body, "application/json");
	}

	private static String create(TestBrowser script) throws Exception {
		HttpResponse<String> made = json(script, "POST", NETWORKS, "{\"name\":\"Asia\"}");
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("id");
	}

	@Test
	void aWriteTokenMakesChangesAndDeletesItsAccountsNetworks() throws Exception {
		TestBrowser owner = signedIn();
		TestBrowser script = script(make(owner, 90, "write").getString("token"));
		HttpResponse<String> made = json(script, "POST", NETWORKS, "{\"name\":\"Asia\"}");
		assertEquals(201, made.statusCode(), made.body());
		assertTrue(new JSONObject(made.body()).isNull("ownerToken"), "the account owns it");
		String id = new JSONObject(made.body()).getString("id");
		String at = NETWORKS + "/" + id;

		assertEquals(200, json(script, "POST", at + "/actions/add_node", NODE.formatted("A")).statusCode());
		assertTrue(networks.opsAfter(id, 0).getLast().author().startsWith("user:"), "logged as the account");
		assertEquals(200, json(script, "POST", at + "/actions/batch",
				"{\"actions\":[{\"action\":\"add_node\",\"args\":" + NODE.formatted("B") + "}]}").statusCode());
		assertEquals(200, json(script, "PATCH", at, "{\"name\":\"Garden\"}").statusCode());
		assertEquals(204, script.send("DELETE", at, null).statusCode());
		assertEquals(200, script.send("POST", at + "/restore", null).statusCode());
		// write includes read, and the person sees the same network in the browser
		assertEquals(200, script.send("GET", at, null).statusCode());
		assertEquals("Garden", new JSONArray(owner.send("GET", "/api/networks", null).body()).getJSONObject(0).getString("name"));
		assertTrue(script.cookies.keySet().stream().noneMatch(c -> c.startsWith(SecurityConfig.COOKIE_PREFIX)),
				"no session: " + script.cookies.keySet());
	}

	@Test
	void aReadTokenReadsAndNothingElse() throws Exception {
		TestBrowser owner = signedIn();
		String id = create(script(make(owner, 90, "write").getString("token")));
		String at = NETWORKS + "/" + id;
		networks.submit(id, new unbbayes.web.network.Op("t", UUID.randomUUID().toString(), 1, "add_node",
				new JSONObject(NODE.formatted("Smoker")))).join();
		TestBrowser script = script(make(owner, 90, "read").getString("token"));
		for (String path : List.of("", "/export", "/actions/describe_network?args=%7B%7D")) {
			HttpResponse<String> read = script.send("GET", at + path, null);
			assertEquals(200, read.statusCode(), path + " " + read.body());
		}
		assertEquals(200, json(script, "POST", at + "/query", "{}").statusCode());
		assertEquals(200, json(script, "POST", at + "/actions/describe_network", "{}").statusCode());
		assertEquals(200, script.send("GET", "/api/v1/actions", null).statusCode());
		HttpResponse<String> list = script.send("GET", NETWORKS, null);
		assertEquals(id, new JSONArray(list.body()).getJSONObject(0).getString("id"));
		assertTrue(list.headers().firstValue("cache-control").orElse("").contains("private"));

		long version = networks.version(id);
		for (HttpResponse<String> refused : List.of(json(script, "POST", NETWORKS, "{}"),
				json(script, "POST", at + "/actions/add_node", NODE.formatted("A")),
				json(script, "POST", at + "/actions/batch", "{\"actions\":[]}"), json(script, "PATCH", at, "{\"name\":\"B\"}"),
				script.send("DELETE", at, null), script.send("POST", at + "/restore", null))) {
			assertEquals("403 forbidden_role", code(refused));
			assertTrue(refused.body().contains("insufficient_scope"), refused.body());
		}
		assertEquals(version, networks.version(id));
	}

	@Test
	void anMcpTokenOpensNothingInTheRestApi() throws Exception {
		TestBrowser owner = signedIn();
		String id = create(script(make(owner, 90, "write").getString("token")));
		TestBrowser script = script(make(owner, 90, "mcp").getString("token"));
		for (String path : List.of(NETWORKS, NETWORKS + "/" + id, "/api/v1/actions")) {
			assertEquals("403 forbidden_role", code(script.send("GET", path, null)), path);
		}
	}

	@Test
	void noTokenOpensAnotherAccountsNetworkOrSharesOrClaims() throws Exception {
		TestBrowser ana = signedIn();
		TestBrowser script = script(make(ana, 90, "read", "write", "mcp").getString("token"));
		String others = create(script(make(signedIn(), 90, "write").getString("token")));
		assertEquals("404 unknown_network", code(script.send("GET", NETWORKS + "/" + others, null)));
		assertEquals("404 unknown_network", code(script.send("DELETE", NETWORKS + "/" + others, null)));

		String own = create(script);
		assertEquals("403 forbidden_role", code(script.send("GET", NETWORKS + "/" + own + "/share-links", null)));
		assertEquals("403 forbidden_role",
				code(json(script, "POST", NETWORKS + "/" + own + "/share-links", "{\"role\":\"editor\"}")));
		HttpResponse<String> link = ana.script("POST", NETWORKS + "/" + own + "/share-links", "{\"role\":\"viewer\"}");
		assertEquals("403 forbidden_role", code(json(script, "POST", "/api/v1/share-links/redeem",
				new JSONObject().put("token", new JSONObject(link.body()).getString("token")).toString())));
		String legacy = networks.create();
		script.headers.put("X-Owner-Token", networks.issueOwnerToken(legacy));
		assertEquals("403 forbidden_role", code(script.send("POST", NETWORKS + "/" + legacy + "/claim", null)));
	}

	@Test
	void aTokenThatDoesNotWorkIsRefusedAndNeverAnsweredAsTheBrowsersSession() throws Exception {
		TestBrowser owner = signedIn();
		JSONObject made = make(owner, 30, "read");
		String text = made.getString("token");
		assertEquals(200, script(text).send("GET", NETWORKS, null).statusCode());
		String wrongSecret = text.substring(0, text.length() - 43) + Secrets.random();
		for (String wrong : List.of("", "x", "ubb_pat_", wrongSecret, text + "A", text.toUpperCase())) {
			// from the signed-in browser itself: its cookies must not answer for the token
			owner.headers.put("Authorization", "Bearer " + wrong);
			HttpResponse<String> refused = owner.send("GET", NETWORKS, null);
			assertEquals("401 unauthenticated", code(refused), wrong);
			assertEquals("Bearer", refused.headers().firstValue("www-authenticate").orElse(""));
			assertFalse(refused.body().contains("ubb_pat"), "no echo");
		}
		owner.headers.remove("Authorization");

		Instant end = Instant.parse(made.getString("expiresAt"));
		assertEquals(Duration.ofDays(30), Duration.between(Instant.parse(made.getString("createdAt")), end));
		tokens.setClock(() -> end.minusSeconds(1));
		assertEquals(200, script(text).send("GET", NETWORKS, null).statusCode());
		tokens.setClock(() -> end);
		assertEquals("401 unauthenticated", code(script(text).send("GET", NETWORKS, null)), "expired");
		tokens.setClock(Instant::now);

		assertEquals(204, owner.script("DELETE", TOKENS + "/" + made.getString("id"), null).statusCode());
		assertEquals("401 unauthenticated", code(script(text).send("GET", NETWORKS, null)), "revoked");
		assertEquals("404 unknown_token", code(owner.script("DELETE", TOKENS + "/" + made.getString("id"), null)));
		assertEquals(0, new JSONArray(owner.send("GET", TOKENS, null).body()).length());
	}

	@Test
	void aDeletedAccountsTokenIsOver() throws Exception {
		String text = make(signedIn(), 30, "read").getString("token");
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = (SELECT user_id FROM api_tokens WHERE id = ?)",
				text.split("_")[2]);
		assertEquals("401 unauthenticated", code(script(text).send("GET", NETWORKS, null)));
	}

	/** Without a token the API makes nothing, and lists nobody's networks. */
	@Test
	void withNoTokenTheApiOnlyReads() throws Exception {
		create(script(make(signedIn(), 90, "write").getString("token")));
		TestBrowser nobody = new TestBrowser();
		assertEquals("[]", nobody.send("GET", NETWORKS, null).body());
		HttpResponse<String> refused = json(nobody, "POST", NETWORKS, "{}");
		assertEquals("401 login_required", code(refused));
		assertTrue(refused.headers().firstValue("www-authenticate").isEmpty(), "a limit, not a challenge");
	}

	/** What is left of an account's rate is the same for its scripts and its editors, over any network and from any address (#3696). */
	@Test
	void aScriptSharesTheRateOfItsAccountsBrowsers() throws Exception {
		TestBrowser owner = signedIn();
		String text = make(owner, 90, "write").getString("token");
		String id = create(script(text));
		String at = NETWORKS + "/" + id;
		assertEquals(200, json(script(text), "POST", at + "/actions/add_node", NODE.formatted("A")).statusCode());
		TestSocket editor = ShareLinkTest.open(owner, SERVER.base, id);
		editor.next("ready");

		HttpResponse<String> refused = untilRefused(() -> json(script(text), "POST", at + "/query", "{}"));
		assertEquals("429 rate_limited", code(refused));
		assertEquals("1", refused.headers().firstValue("retry-after").orElse(""));
		assertTrue(refused.body().contains("this account"), refused.body());
		// the editor is told to wait too: a burst of its own would let these through
		for (int i = 0; i < 40; i++) {
			editor.op("move_node", "{\"name\":\"A\",\"x\":" + i + ",\"y\":1}");
		}
		assertEquals("rate_limited", editor.next("busy").getJSONObject("error").getString("code"));
		editor.ws.abort();

		// each kind of call takes from it
		for (Callable<HttpResponse<String>> call : List.<Callable<HttpResponse<String>>>of(
				() -> json(script(text), "POST", at + "/actions/move_node", "{\"name\":\"A\",\"x\":1,\"y\":1}"),
				() -> json(script(text), "POST", at + "/actions/describe_network", "{}"),
				() -> json(script(text), "PATCH", at, "{\"name\":\"B\"}"))) {
			assertEquals("429 rate_limited", code(untilRefused(call)));
		}
		// and nobody else pays for it
		TestBrowser other = script(make(signedIn(), 90, "write").getString("token"));
		assertEquals(200, json(other, "POST", NETWORKS + "/" + create(other) + "/actions/describe_network", "{}").statusCode());
	}

	/** Reads with GET have a rate of their own, per account too. */
	@Test
	void readsAreCountedForTheAccountAndNotForItsAddress() throws Exception {
		String text = make(signedIn(), 90, "write").getString("token");
		String id = create(script(text));
		AtomicInteger n = new AtomicInteger();
		// an unknown node each time, so that no answer is remembered
		HttpResponse<String> refused = untilRefused(() -> script(text).send("GET", NETWORKS + "/" + id
				+ "/actions/query?args=%7B%22targets%22%3A%5B%22N" + n.incrementAndGet() + "%22%5D%7D", null));
		assertEquals("429 rate_limited", code(refused));
		assertTrue(refused.body().contains("this account"), refused.body());
	}

	/** Sends the same call until the answer is 429; well over a burst, although some of it comes back meanwhile. */
	private static HttpResponse<String> untilRefused(Callable<HttpResponse<String>> call) throws Exception {
		HttpResponse<String> last = null;
		for (int i = 0; i < 400; i++) {
			last = call.call();
			if (last.statusCode() == 429) {
				return last;
			}
		}
		throw new AssertionError("never refused: " + last.statusCode() + " " + last.body());
	}

	@Test
	void onlyTheSignedInBrowserManagesTokens() throws Exception {
		TestBrowser owner = signedIn();
		JSONObject made = make(owner, 90, "read", "write", "mcp");
		TestBrowser script = script(made.getString("token"));
		TestBrowser visitor = new TestBrowser();
		visitor.account();
		for (TestBrowser other : List.of(script, visitor)) {
			assertEquals("401 login_required", code(other.send("GET", TOKENS, null)));
			assertEquals("401 login_required", code(other.script("POST", TOKENS, wanted("x", 30, "read"))));
			assertEquals("401 login_required", code(other.script("DELETE", TOKENS + "/" + made.getString("id"), null)));
		}
		// a page elsewhere cannot make one with the browser's cookies
		assertEquals(403, json(owner, "POST", TOKENS, wanted("x", 30, "read")).statusCode());
		assertEquals("404 unknown_token", code(signedIn().script("DELETE", TOKENS + "/" + made.getString("id"), null)));
		assertEquals(200, script.send("GET", NETWORKS, null).statusCode(), "nobody else revoked it");
	}

	@Test
	void theListSaysWhatEachTokenIsButNotTheTokenItself() throws Exception {
		TestBrowser owner = signedIn();
		JSONObject made = make(owner, 365, "write", "read");
		HttpResponse<String> answer = owner.send("GET", TOKENS, null);
		assertEquals("no-store", answer.headers().firstValue("cache-control").orElse(""));
		JSONObject listed = new JSONArray(answer.body()).getJSONObject(0);
		assertEquals("Laptop", listed.getString("name"));
		assertEquals("[\"read\",\"write\"]", listed.getJSONArray("scopes").toString());
		assertTrue(listed.isNull("lastUsedAt"));
		assertFalse(listed.has("token"));
		String secret = made.getString("token").substring(made.getString("token").length() - 43);
		Map<String, Object> row = jdbc.queryForMap("SELECT * FROM api_tokens WHERE id = ?", made.getString("id"));
		assertFalse(row.toString().contains(secret), "only a hash is stored");
		assertEquals(Secrets.hash(secret), row.get("secret_hash"));

		// the time of use is kept to the hour
		TestBrowser script = script(made.getString("token"));
		Instant start = Instant.parse(made.getString("createdAt"));
		String[] seen = new String[3];
		Duration[] after = { Duration.ofMinutes(1), Duration.ofMinutes(60), Duration.ofMinutes(61) };
		for (int i = 0; i < 3; i++) {
			Instant now = start.plus(after[i]);
			tokens.setClock(() -> now);
			script.send("GET", NETWORKS, null);
			seen[i] = new JSONArray(owner.send("GET", TOKENS, null).body()).getJSONObject(0).getString("lastUsedAt");
		}
		assertEquals(start.plus(after[0]).toString(), seen[0]);
		assertEquals(seen[0], seen[1], "less than an hour later");
		assertEquals(start.plus(after[2]).toString(), seen[2]);
	}

	@Test
	void aTokenNeedsANameAScopeAndAnEnd() throws Exception {
		TestBrowser owner = signedIn();
		assertEquals("400 invalid_name", code(owner.script("POST", TOKENS, wanted("  ", 30, "read"))));
		assertEquals("400 invalid_name", code(owner.script("POST", TOKENS, wanted("a".repeat(41), 30, "read"))));
		assertEquals("400 invalid_scopes", code(owner.script("POST", TOKENS, wanted("x", 30))));
		assertEquals("400 invalid_scopes", code(owner.script("POST", TOKENS, wanted("x", 30, "read", "admin"))));
		assertEquals("400 invalid_expiry", code(owner.script("POST", TOKENS, wanted("x", 366, "read"))));
		assertEquals("400 invalid_expiry", code(owner.script("POST", TOKENS, wanted("x", 0, "read"))));
		assertEquals("400 invalid_expiry", code(owner.script("POST", TOKENS, "{\"name\":\"x\",\"scopes\":[\"read\"]}")));
		assertEquals(0, new JSONArray(owner.send("GET", TOKENS, null).body()).length());
		for (int i = 0; i < ApiTokens.MOST; i++) {
			make(owner, 30, "read");
		}
		assertEquals("409 too_many_tokens", code(owner.script("POST", TOKENS, wanted("x", 30, "read"))));
	}

	@Test
	void tokensThatAreOverAreForgottenAMonthLater() throws Exception {
		TestBrowser owner = signedIn();
		JSONObject expired = make(owner, 1, "read");
		JSONObject revoked = make(owner, 365, "read");
		JSONObject works = make(owner, 365, "read");
		owner.script("DELETE", TOKENS + "/" + revoked.getString("id"), null);
		Instant later = Instant.now().plus(ApiTokens.KEEP_ENDED).plusSeconds(60);
		tokens.setClock(() -> later);
		tokens.purge();
		assertEquals(0, count(revoked));
		assertEquals(1, count(expired), "over for a day less");
		tokens.setClock(() -> later.plus(Duration.ofDays(1)));
		tokens.purge();
		assertEquals(0, count(expired));
		assertEquals(1, count(works));
	}

	private int count(JSONObject token) {
		return jdbc.queryForObject("SELECT count(*) FROM api_tokens WHERE id = ?", Integer.class, token.getString("id"));
	}
}
