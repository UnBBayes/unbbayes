package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static unbbayes.web.auth.ShareLinkTest.code;
import static unbbayes.web.auth.ShareLinkTest.create;
import static unbbayes.web.auth.ShareLinkTest.open;
import static unbbayes.web.auth.ShareLinkTest.redeem;
import static unbbayes.web.auth.ShareLinkTest.share;
import static unbbayes.web.auth.ShareLinkTest.signedIn;
import static unbbayes.web.auth.ShareLinkTest.visitor;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;

/**
 * Who may read what a network was before (#3885), over real HTTP and WebSockets: its owner and the people who may edit it.
 * Everybody else who may open it gets the network as it is now. Needs Docker, for PostgreSQL.
 */
class EarlierVersionsTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final String NODE = "{\"name\":\"%s\",\"states\":[\"x\",\"y\"]}";
	/** The version that still has the node {@code Removed}. */
	private static final long BEFORE = 2;

	/** A network that had a node, {@code Removed}, which its owner took out again. */
	private static String network(TestBrowser owner) throws Exception {
		String id = create(owner);
		edit(owner, id, "add_node", NODE.formatted("Removed"));
		edit(owner, id, "remove_node", "{\"name\":\"Removed\"}");
		edit(owner, id, "add_node", NODE.formatted("Kept"));
		return id;
	}

	private static void edit(TestBrowser who, String id, String action, String args) throws Exception {
		HttpResponse<String> done = who.script("POST", "/api/v1/networks/" + id + "/actions/" + action, args);
		assertEquals(200, done.statusCode(), done.body());
	}

	/** Every request that takes a version, by a name for messages; no version asks for the current one. */
	private static Map<String, HttpResponse<String>> ask(TestBrowser who, String id, Long version) throws Exception {
		Map<String, HttpResponse<String>> ret = new LinkedHashMap<>();
		String at = version == null ? "" : "?version=" + version;
		// a token works on /api/v1 only
		for (String api : who.headers.containsKey("Authorization") ? List.of("/api/v1/networks/") : List.of("/api/v1/networks/", "/api/networks/")) {
			ret.put("GET " + api, who.send("GET", api + id + at, null));
			ret.put("query " + api, who.script("POST", api + id + "/query" + at, "{}"));
		}
		String action = "/api/v1/networks/" + id + "/actions/describe_network";
		ret.put("GET action", who.send("GET", action + "?args=%7B%7D" + at.replace('?', '&'), null));
		ret.put("POST action", who.script("POST", action + at, "{}"));
		return ret;
	}

	private static void refused(TestBrowser who, String id, long version, String expected) throws Exception {
		ask(who, id, version).forEach((way, answer) -> {
			assertEquals(expected, code(answer), way + " at version " + version);
			assertFalse(answer.body().contains("Removed"), way);
		});
	}

	private static void reads(TestBrowser who, String id, Long version, boolean removed) throws Exception {
		ask(who, id, version).forEach((way, answer) -> {
			assertEquals(200, answer.statusCode(), way + " at version " + version + ": " + answer.body());
			assertEquals(removed, answer.body().contains("Removed"), way);
		});
	}

	/** What a socket gets up to {@code ready}. */
	private static List<JSONObject> greeting(TestSocket socket) throws Exception {
		List<JSONObject> ret = new ArrayList<>();
		do {
			JSONObject message = socket.messages.poll(20, TimeUnit.SECONDS);
			assertTrue(message != null, "nothing after " + ret);
			ret.add(message);
		} while (!"ready".equals(ret.getLast().getString("type")));
		return ret;
	}

	private static List<String> types(List<JSONObject> messages) {
		return messages.stream().map(m -> m.getString("type")).toList();
	}

	private static long current(TestBrowser owner, String id) throws Exception {
		return new JSONObject(owner.send("GET", "/api/networks/" + id, null).body()).getLong("version");
	}

	private static TestBrowser linked(TestBrowser owner, String id, String role, TestBrowser who) throws Exception {
		assertEquals(200, redeem(who, share(owner, id, role, null)).statusCode());
		return who;
	}

	private static TestBrowser member(TestBrowser owner, String id, String role) throws Exception {
		TestBrowser who = linked(owner, id, role, signedIn("Bia"));
		assertEquals(200, who.script("POST", "/api/v1/networks/" + id + "/members", null).statusCode());
		String links = "/api/networks/" + id + "/share-links";
		for (Object link : new org.json.JSONArray(owner.send("GET", links, null).body())) {
			assertEquals(204, owner.script("DELETE", links + "/" + ((JSONObject) link).getString("id"), null).statusCode());
		}
		return who;
	}

	/** A script with a token that may only read. */
	private static TestBrowser script(TestBrowser owner) throws Exception {
		HttpResponse<String> made = owner.script("POST", "/api/account/tokens",
				"{\"name\":\"Laptop\",\"expiresInDays\":30,\"scopes\":[\"read\"]}");
		assertEquals(201, made.statusCode(), made.body());
		TestBrowser ret = new TestBrowser();
		ret.headers.put("Authorization", "Bearer " + new JSONObject(made.body()).getString("token"));
		return ret;
	}

	@Test
	void theOwnerAndPeopleWhoMayEditReadEarlierVersions() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = network(owner);
		for (TestBrowser who : List.of(owner, script(owner), member(owner, id, "editor"), linked(owner, id, "editor", visitor()))) {
			reads(who, id, BEFORE, true);
			reads(who, id, null, false);
			if (!who.headers.containsKey("Authorization")) { // the editor's socket takes no token
				TestSocket socket = open(who, SERVER.base, id + "?since=1");
				assertEquals(List.of("op", "op", "op", "ready"), types(greeting(socket)), "only what it missed");
				socket.ws.abort();
			}
		}
	}

	@Test
	void whoeverMayOnlyViewGetsTheNetworkAsItIsNow() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = network(owner);
		long now = current(owner, id);
		reads(owner, id, BEFORE, true); // so the server remembers these results
		String action = "/api/v1/networks/" + id + "/actions/describe_network?args=%7B%7D&version=" + BEFORE;
		String etag = owner.send("GET", action, null).headers().firstValue("etag").orElseThrow();

		TestBrowser member = member(owner, id, "viewer");
		for (TestBrowser who : List.of(member, script(member), linked(owner, id, "viewer", visitor()))) {
			for (long version = 0; version < now; version++) {
				refused(who, id, version, "403 forbidden_role");
			}
			reads(who, id, now, false);
			reads(who, id, null, false);
			who.headers.put("If-None-Match", etag);
			assertEquals("403 forbidden_role", code(who.send("GET", action, null)), "not even that it is unchanged");
			who.headers.remove("If-None-Match");
			if (who.headers.containsKey("Authorization")) {
				continue;
			}
			// a page that comes back asks for what it missed, and gets the whole network instead; nothing if it missed nothing
			for (long since : new long[] { 1, BEFORE, now }) {
				TestSocket socket = open(who, SERVER.base, id + "?since=" + since);
				List<JSONObject> got = greeting(socket);
				assertEquals(since == now ? List.of("ready") : List.of("state", "ready"), types(got), "since " + since);
				assertFalse(got.toString().contains("Removed"), got.toString());
				assertEquals(since != now, got.toString().contains("Kept"), got.toString());
				if (since == now) { // edits made while they are there arrive as before
					edit(owner, id, "add_node", NODE.formatted("Live"));
					assertEquals("add_node", socket.next("op").getString("action"));
					edit(owner, id, "remove_node", "{\"name\":\"Live\"}");
				}
				socket.ws.abort();
			}
			now = current(owner, id);
			// a version that is still to come is refused, as for everybody
			TestSocket later = open(who, SERVER.base, id + "?since=" + (now + 5));
			assertEquals(4400, later.closed.get(20, TimeUnit.SECONDS));
			assertEquals(0, later.messages.size(), later.messages.toString());
		}
	}

	@Test
	void whoeverMayNotOpenItLearnsNothing() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = network(owner);
		reads(owner, id, BEFORE, true);
		for (TestBrowser who : List.of(visitor(), signedIn("Caio"))) {
			refused(who, id, BEFORE, "404 unknown_network");
			refused(who, id, current(owner, id), "404 unknown_network");
			TestSocket socket = open(who, SERVER.base, id + "?since=1");
			socket.closed.get(20, TimeUnit.SECONDS);
			assertEquals(0, socket.messages.size(), socket.messages.toString());
		}
	}

	/** Anyone may edit a network from before accounts until somebody claims it, so anyone may read all of it too. */
	@Test
	void aNetworkFromBeforeAccountsStaysAsItIs() throws Exception {
		NetworkService networks = SERVER.context.getBean(NetworkService.class);
		String id = networks.create();
		for (String[] op : new String[][] { { "new_network", "{\"name\":\"Old\"}" }, { "add_node", NODE.formatted("Removed") },
				{ "remove_node", "{\"name\":\"Removed\"}" } }) {
			assertTrue(networks.submit(id, new Op("web-1", op[0], networks.version(id), op[0], new JSONObject(op[1])))
					.get(20, TimeUnit.SECONDS).isAccepted());
		}
		TestBrowser anyone = visitor();
		reads(anyone, id, BEFORE, true);
		TestSocket socket = open(anyone, SERVER.base, id + "?since=1");
		assertEquals(List.of("op", "op", "ready"), types(greeting(socket)));
		socket.ws.abort();
	}
}
