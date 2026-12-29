package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static unbbayes.web.auth.ShareLinkTest.code;
import static unbbayes.web.auth.ShareLinkTest.create;
import static unbbayes.web.auth.ShareLinkTest.redeem;
import static unbbayes.web.auth.ShareLinkTest.share;
import static unbbayes.web.auth.ShareLinkTest.signedIn;
import static unbbayes.web.auth.ShareLinkTest.visitor;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.network.NetworkService;

/**
 * Class mode (#3888) over real HTTP and WebSockets: the owner switches editing off for everybody else, and back. Needs Docker,
 * for PostgreSQL.
 */
class ClassModeTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final String NODE = "{\"name\":\"%s\",\"states\":[\"x\",\"y\"]}";
	/** A class of today, with the server's own limit of 60 editors for one address. */
	private static final int CLASS = 40;

	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);
	private final List<TestSocket> sockets = new ArrayList<>();
	private int nodes;

	@AfterEach
	void leave() {
		sockets.forEach(socket -> socket.ws.abort());
	}

	private TestSocket open(TestBrowser who, String id) {
		TestSocket socket = ShareLinkTest.open(who, SERVER.base, id);
		sockets.add(socket);
		return socket;
	}

	private static HttpResponse<String> onlyOwner(TestBrowser who, String id, Object on) throws Exception {
		return who.script("PUT", "/api/v1/networks/" + id + "/editing", "{\"onlyOwner\":" + on + "}");
	}

	private static void switchTo(TestBrowser owner, String id, boolean on) throws Exception {
		HttpResponse<String> done = onlyOwner(owner, id, on);
		assertEquals(200, done.statusCode(), done.body());
		assertEquals(on, new JSONObject(done.body()).getBoolean("onlyOwner"));
	}

	private static TestBrowser linked(TestBrowser who, JSONObject link) throws Exception {
		assertEquals(200, redeem(who, link).statusCode());
		return who;
	}

	private static TestBrowser script(TestBrowser of) throws Exception {
		HttpResponse<String> made = of.script("POST", "/api/account/tokens",
				"{\"name\":\"Laptop\",\"expiresInDays\":30,\"scopes\":[\"read\",\"write\"]}");
		assertEquals(201, made.statusCode(), made.body());
		TestBrowser ret = new TestBrowser();
		ret.headers.put("Authorization", "Bearer " + new JSONObject(made.body()).getString("token"));
		return ret;
	}

	/** Adds a node over the WebSocket; the code of the refusal, or "accepted". */
	private String edit(TestSocket socket) throws Exception {
		socket.op("add_node", NODE.formatted("N" + nodes++));
		JSONObject answer = socket.next(m -> List.of("accepted", "rejected").contains(m.getString("type")));
		return answer.has("error") && !answer.isNull("error") ? answer.getJSONObject("error").getString("code") : answer.getString("type");
	}

	/** Adds a node over REST. */
	private String edit(TestBrowser who, String id) throws Exception {
		HttpResponse<String> done = who.script("POST", "/api/v1/networks/" + id + "/actions/add_node", NODE.formatted("N" + nodes++));
		return done.statusCode() == 200 ? "accepted" : code(done);
	}

	private static String said(JSONObject editing) {
		return editing.getBoolean("onlyOwnerEdits") + " " + editing.optString("role", "owner");
	}

	@Test
	void everybodyElseOnlyWatchesAndThenHasWhatTheyHadBefore() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		String at = "/api/v1/networks/" + id;
		JSONObject toView = share(owner, id, "viewer", null);
		JSONObject toEdit = share(owner, id, "editor", null);
		TestBrowser guest = visitor();
		create(guest);
		TestBrowser member = linked(signedIn("Bia"), toEdit);
		assertEquals(200, member.script("POST", at + "/members", null).statusCode());
		TestBrowser viewer = linked(visitor(), toView);
		Map<String, TestBrowser> editors = new LinkedHashMap<>();
		editors.put("a visitor with a link", linked(visitor(), toEdit));
		editors.put("a guest with a link", linked(guest, toEdit));
		editors.put("a member", member);
		TestBrowser membersScript = script(member);
		TestBrowser ownersScript = script(owner);
		List<TestSocket> owners = List.of(open(owner, id), open(owner, id));
		for (TestSocket window : owners) {
			assertFalse(window.next("ready").has("onlyOwnerEdits"));
		}
		TestSocket watching = open(viewer, id);
		watching.next("ready");
		Map<String, TestSocket> editing = new LinkedHashMap<>();
		for (Map.Entry<String, TestBrowser> who : editors.entrySet()) {
			TestSocket socket = open(who.getValue(), id);
			assertEquals("editor", socket.next("ready").getJSONObject("shared").getString("role"));
			assertEquals("accepted", edit(socket), who.getKey());
			editing.put(who.getKey(), socket);
		}

		for (int round = 0; round < 2; round++) {
			switchTo(owner, id, true);
			for (TestSocket window : owners) {
				assertEquals("true owner", said(window.next("editing")), "both of the owner's windows");
			}
			assertEquals("accepted", edit(owners.getFirst()));
			assertEquals("accepted", edit(ownersScript, id), "the owner's script too");
			for (Map.Entry<String, TestSocket> who : editing.entrySet()) {
				assertEquals("true viewer", said(who.getValue().next("editing")), who.getKey());
				assertEquals("forbidden_role", edit(who.getValue()), who.getKey());
				TestBrowser browser = editors.get(who.getKey());
				assertEquals("403 forbidden_role", edit(browser, id), who.getKey());
				assertEquals(200, browser.send("GET", at, null).statusCode(), who.getKey() + " still sees it");
				assertEquals("403 forbidden_role", code(browser.send("GET", at + "?version=1", null)), "the current version only");
				JSONObject comes = open(browser, id).next("ready");
				assertEquals("viewer true", comes.getJSONObject("shared").getString("role") + " " + comes.getBoolean("onlyOwnerEdits"));
			}
			assertEquals("403 forbidden_role", edit(membersScript, id));
			assertTrue(membersScript.script("POST", at + "/actions/add_node", NODE.formatted("Z")).body().contains("switched editing off"));
			assertEquals(200, owner.send("GET", at + "?version=1", null).statusCode());
			assertTrue(open(owner, id).next("ready").getBoolean("onlyOwnerEdits"), "a new window of the owner knows");
			assertFalse(open(viewer, id).next("ready").has("onlyOwnerEdits"), "nothing changes for whoever may only view");
			// changing who has access closes only the editors it concerns
			networks.accessChanged(id);

			switchTo(owner, id, false);
			for (TestSocket window : owners) {
				assertEquals("false owner", said(window.next("editing")));
			}
			for (Map.Entry<String, TestSocket> who : editing.entrySet()) {
				assertEquals("false editor", said(who.getValue().next("editing")), who.getKey());
				assertEquals("accepted", edit(who.getValue()), who.getKey());
				assertEquals("accepted", edit(editors.get(who.getKey()), id), who.getKey());
				assertEquals(200, editors.get(who.getKey()).send("GET", at + "?version=1", null).statusCode(), "earlier versions are back");
			}
			assertEquals("accepted", edit(membersScript, id));
			// a socket's messages come in order, so everything before the refusal is what the viewer was told in this round
			watching.op("add_node", NODE.formatted("V"));
			assertEquals("forbidden_role", watching.next(m -> {
				assertNotEquals("editing", m.getString("type"), "a viewer isn't told");
				return "rejected".equals(m.getString("type"));
			}).getJSONObject("error").getString("code"), "a viewer's link gives no more than before");
		}
		sockets.forEach(socket -> assertFalse(socket.closed.isDone(), "nobody was disconnected"));
	}

	@Test
	void aClassBehindOneAddressStaysConnected() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		JSONObject link = share(owner, id, "editor", null);
		List<TestSocket> pupils = new ArrayList<>();
		for (int i = 0; i < CLASS; i++) {
			TestBrowser pupil = linked(visitor(), link);
			pupil.headers.put("X-Forwarded-For", "203.0.113.38");
			TestSocket socket = open(pupil, id);
			socket.next("ready");
			pupils.add(socket);
		}
		for (boolean on : List.of(true, false)) {
			switchTo(owner, id, on);
			for (TestSocket pupil : pupils) {
				assertEquals(on, pupil.next("editing").getBoolean("onlyOwnerEdits"));
			}
		}
		for (TestSocket pupil : pupils) {
			assertEquals("accepted", edit(pupil));
			assertFalse(pupil.closed.isDone());
		}
	}

	/** The switch lasts: over unloading the network, the owner's absence, and a delete that is undone. */
	@Test
	void itStaysOnUntilTheOwnerSwitchesItOffAndAnotherNetworkStartsWithoutIt() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		TestBrowser pupil = linked(visitor(), share(owner, id, "editor", null));
		assertEquals("accepted", edit(pupil, id));
		switchTo(owner, id, true);
		networks.close(id);
		assertEquals("403 forbidden_role", edit(pupil, id));
		assertEquals("accepted", edit(owner, id));
		JSONObject listed = new JSONArray(owner.send("GET", "/api/networks", null).body()).getJSONObject(0);
		assertTrue(listed.getBoolean("onlyOwnerEdits"), listed.toString());

		assertEquals(204, owner.script("DELETE", "/api/networks/" + id, null).statusCode());
		assertEquals("410 deleted_network", code(onlyOwner(owner, id, false)));
		assertEquals(200, owner.script("POST", "/api/networks/" + id + "/restore", null).statusCode());
		assertEquals("403 forbidden_role", edit(pupil, id));

		String other = create(owner);
		assertFalse(open(owner, other).next("ready").has("onlyOwnerEdits"));
		JSONArray both = new JSONArray(owner.send("GET", "/api/networks", null).body());
		assertEquals(1, both.toList().stream().filter(n -> ((Map<?, ?>) n).containsKey("onlyOwnerEdits")).count());
	}

	@Test
	void onlyTheOwnerSwitchesItAndOnlyInTheirBrowser() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		assertEquals("404 unknown_network", code(onlyOwner(signedIn("Eva"), id, true)));
		JSONObject link = share(owner, id, "editor", null);
		assertEquals("403 forbidden_role", code(onlyOwner(linked(signedIn("Bia"), link), id, true)));
		assertEquals("401 login_required", code(onlyOwner(linked(visitor(), link), id, true)));
		assertEquals("403 forbidden_role", code(onlyOwner(script(owner), id, true)), "no access token, as for sharing");
		assertTrue(onlyOwner(script(owner), id, true).body().contains("no access token can switch who may edit"));
		assertEquals("400 invalid_arguments", code(onlyOwner(owner, id, null)));
		assertFalse(networks.isOnlyOwnerEdits(id));
		TestBrowser guest = visitor();
		assertEquals("401 login_required", code(guest.script("PUT", "/api/networks/" + create(guest) + "/editing",
				"{\"onlyOwner\":true}")), "a guest's network can't be shared");
	}

	/** Roles can change while it is on, and count when it is off. */
	@Test
	void aRoleChangedMeanwhileCountsAfterwards() throws Exception {
		TestBrowser owner = signedIn("Ana");
		String id = create(owner);
		TestBrowser bia = linked(signedIn("Bia"), share(owner, id, "viewer", null));
		String members = "/api/v1/networks/" + id + "/members";
		assertEquals(200, bia.script("POST", members, null).statusCode());
		TestSocket before = open(bia, id);
		before.next("ready");
		switchTo(owner, id, true);
		String one = members + "/" + new JSONArray(owner.send("GET", members, null).body()).getJSONObject(0).getString("id");
		assertEquals(200, owner.script("PATCH", one, "{\"role\":\"editor\"}").statusCode());
		assertEquals(1013, before.closed.get(20, java.util.concurrent.TimeUnit.SECONDS), "a new role connects again, as always");
		TestSocket now = open(bia, id);
		assertEquals("viewer", now.next("ready").getJSONObject("shared").getString("role"));
		assertEquals("forbidden_role", edit(now));
		switchTo(owner, id, false);
		assertEquals("false editor", said(now.next("editing")));
		assertEquals("accepted", edit(now));
	}
}
