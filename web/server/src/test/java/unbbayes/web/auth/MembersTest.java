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
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Members (#1349, login ADR docs/design/web-login.md §5) over real HTTP and WebSockets: joining by a share link, "Shared with
 * me", and what the owner can do about it. Needs Docker, for PostgreSQL.
 */
class MembersTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final String NODE = "{\"name\":\"%s\",\"states\":[\"x\",\"y\"]}";

	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);

	private static String members(String id) {
		return "/api/v1/networks/" + id + "/members";
	}

	/** Opens a new link and joins; gives the role of the answer. */
	private static String join(TestBrowser owner, TestBrowser who, String id, String role) throws Exception {
		assertEquals(200, redeem(who, share(owner, id, role, null)).statusCode());
		HttpResponse<String> joined = who.script("POST", members(id), null);
		assertEquals(200, joined.statusCode(), joined.body());
		return new JSONObject(joined.body()).getString("role");
	}

	private static void revokeAll(TestBrowser owner, String id) throws Exception {
		String links = "/api/networks/" + id + "/share-links";
		for (Object link : new JSONArray(owner.send("GET", links, null).body())) {
			assertEquals(204, owner.script("DELETE", links + "/" + ((JSONObject) link).getString("id"), null).statusCode());
		}
	}

	private static JSONObject onlyMember(TestBrowser owner, String id) throws Exception {
		JSONArray list = new JSONArray(owner.send("GET", members(id), null).body());
		assertEquals(1, list.length(), list.toString());
		return list.getJSONObject(0);
	}

	/** The ids a list has, each with its role if it has one. */
	private static List<String> listed(TestBrowser who, String query) throws Exception {
		JSONArray list = new JSONArray(who.send("GET", "/api/v1/networks" + query, null).body());
		return IntStream.range(0, list.length()).mapToObj(list::getJSONObject)
				.map(n -> n.getString("id") + (n.has("role") ? " " + n.getString("role") : "")).toList();
	}

	@Test
	void whoeverJoinsKeepsTheNetworkWithoutTheLinkUntilTheyAreRemoved() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		String id = create(owner);
		String at = "/api/networks/" + id;
		assertEquals("404 unknown_network", code(bia.script("POST", members(id), null)), "the address alone lets nobody join");
		JSONObject link = share(owner, id, "viewer", null);
		redeem(bia, link);
		assertEquals("[]", owner.send("GET", members(id), null).body(), "opening a link is not joining");
		TestSocket before = open(bia, SERVER.base, id);
		assertFalse(before.next("ready").getJSONObject("shared").getBoolean("member"));

		assertEquals("viewer", new JSONObject(bia.script("POST", members(id), null).body()).getString("role"));
		assertEquals(200, bia.script("POST", members(id), null).statusCode(), "twice is harmless");
		JSONObject member = onlyMember(owner, id);
		assertEquals("Bia", member.getString("displayName"));
		assertEquals("viewer", member.getString("role"));
		assertEquals("[\"mock\"]", member.getJSONArray("providers").toString());

		revokeAll(owner, id);
		assertEquals(200, bia.send("GET", at, null).statusCode());
		HttpResponse<String> refused = bia.script("POST", "/api/v1/networks/" + id + "/actions/add_node", NODE.formatted("A"));
		assertEquals("403 forbidden_role", code(refused));
		assertTrue(refused.body().contains("its owner lets you view this network"), refused.body());
		// the editor she had open stays open
		before.op("add_node", NODE.formatted("A"));
		assertEquals("forbidden_role", before.next("rejected").getJSONObject("error").getString("code"));
		TestSocket socket = open(bia, SERVER.base, id);
		JSONObject shared = socket.next("ready").getJSONObject("shared");
		assertTrue(shared.getBoolean("member"));
		assertEquals("Ana [\"mock\"]", shared.getString("by") + " " + shared.getJSONArray("byProviders"));

		String one = members(id) + "/" + member.getString("id");
		assertEquals(204, owner.script("DELETE", one, null).statusCode());
		assertEquals(4403, socket.closed.get(20, TimeUnit.SECONDS));
		assertEquals(4403, before.closed.get(20, TimeUnit.SECONDS));
		assertEquals("404 unknown_network", code(bia.send("GET", at, null)));
		assertEquals("404 unknown_network", code(bia.script("POST", members(id), null)));
		assertEquals("404 unknown_member", code(owner.script("DELETE", one, null)));
		assertEquals("404 unknown_member", code(owner.script("DELETE", members(id) + "/nonsense", null)));
	}

	@Test
	void theOwnerChangesARoleAndTheOpenEditorStartsAgainWithIt() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		String id = create(owner);
		assertEquals("viewer", join(owner, bia, id, "viewer"));
		assertEquals("editor", join(owner, bia, id, "editor"), "a link for editors makes a viewer an editor");
		assertEquals("editor", join(owner, bia, id, "viewer"), "and a link for viewers takes nothing away");
		revokeAll(owner, id);
		TestSocket socket = open(bia, SERVER.base, id);
		assertEquals("editor", socket.next("ready").getJSONObject("shared").getString("role"));
		socket.op("add_node", NODE.formatted("A"));
		socket.next("accepted");

		String one = members(id) + "/" + onlyMember(owner, id).getString("id");
		for (String bad : List.of("{}", "{\"role\":\"owner\"}")) {
			assertEquals("400 invalid_arguments", code(owner.script("PATCH", one, bad)));
		}
		HttpResponse<String> changed = owner.script("PATCH", one, "{\"role\":\"viewer\"}");
		assertEquals(200, changed.statusCode(), changed.body());
		assertEquals("viewer", new JSONObject(changed.body()).getString("role"));
		assertEquals(1013, socket.closed.get(20, TimeUnit.SECONDS), "it connects again, and is told the new role");
		TestSocket again = open(bia, SERVER.base, id);
		assertEquals("viewer", again.next("ready").getJSONObject("shared").getString("role"));
		assertEquals("404 unknown_member", code(owner.script("PATCH", members(id) + "/" + UUID.randomUUID(), "{\"role\":\"viewer\"}")));
		again.ws.abort();
	}

	@Test
	void sharedWithMeListsWhatIJoinedWithMyRole() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		String hers = create(bia);
		String first = create(owner);
		String second = create(owner);
		join(owner, bia, first, "viewer");
		join(owner, bia, second, "editor");
		redeem(bia, share(owner, create(owner), "viewer", null)); // opened only

		assertEquals(List.of(second + " editor", first + " viewer"), listed(bia, "?scope=shared"));
		JSONArray shared = new JSONArray(bia.send("GET", "/api/networks?scope=shared", null).body());
		assertEquals("Ana", shared.getJSONObject(0).getString("by"));
		assertEquals(1, shared.getJSONObject(0).getJSONArray("byProviders").length());
		JSONObject own = new JSONArray(bia.send("GET", "/api/networks?scope=mine", null).body()).getJSONObject(0);
		assertFalse(own.has("by") || own.has("byProviders"), "one's own say nothing of an owner");
		assertEquals(List.of(hers), listed(bia, "?scope=mine"));
		assertEquals(List.of(second + " editor", first + " viewer", hers), listed(bia, ""));
		assertEquals(List.of(second + " editor"), listed(bia, "?limit=1"));
		assertEquals(3, listed(owner, "").size(), "the owner's are not shared with them");
		assertEquals(List.of(), listed(owner, "?scope=shared"));
		assertEquals("400 invalid_arguments", code(bia.send("GET", "/api/v1/networks?scope=all", null)));
		TestBrowser guest = visitor();
		String guests = create(guest);
		// a guest is one in the editor's own API only (#1348)
		assertTrue(guest.send("GET", "/api/networks", null).body().contains(guests));
		assertEquals("[]", guest.send("GET", "/api/networks?scope=shared", null).body());

		assertEquals(204, owner.script("DELETE", "/api/networks/" + first, null).statusCode());
		assertEquals(List.of(second + " editor"), listed(bia, "?scope=shared"), "a deleted network is in no list");
		assertEquals(200, owner.script("POST", "/api/networks/" + first + "/restore", null).statusCode());
		assertEquals(2, listed(bia, "?scope=shared").size(), "restoring it brings its members back");
	}

	/** The deleted networks in who's lists: the first one's id, once its dates are found right. Empty if there are none. */
	private static String deleted(TestBrowser who, String query) throws Exception {
		JSONArray list = new JSONArray(who.send("GET", "/api/networks" + query, null).body());
		List<JSONObject> deleted = IntStream.range(0, list.length()).mapToObj(list::getJSONObject).filter(n -> n.has("deletedAt")).toList();
		if (deleted.isEmpty()) {
			return "";
		}
		assertTrue(list.getJSONObject(list.length() - 1).has("deletedAt"), "after the others");
		JSONObject last = deleted.get(0);
		assertEquals(Instant.parse(last.getString("deletedAt")).plus(Duration.ofDays(7)), Instant.parse(last.getString("restorableUntil")));
		return last.getString("id");
	}

	@Test
	void onlyTheOwnerFindsADeletedNetworkInTheirListAndRestoresItFromThere() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		TestBrowser guest = visitor();
		for (TestBrowser who : List.of(owner, guest)) {
			String id = create(who);
			create(who);
			if (who == owner) {
				join(owner, bia, id, "editor");
			}
			String at = "/api/networks/" + id;
			assertEquals("", deleted(who, "?deleted=true"));
			assertEquals(204, who.script("DELETE", at, null).statusCode());
			assertEquals(id, deleted(who, "?deleted=true"));
			assertEquals(id, deleted(who, "?deleted=true&scope=mine&limit=1"), "the live ones don't take its place");
			assertEquals("", deleted(who, ""), "only when asked for: whoever lists networks to open them can't open it");
			assertEquals("", deleted(who, "?deleted=true&scope=shared"));
			for (TestBrowser other : List.of(bia, visitor(), signedIn("Caio"))) {
				assertEquals("", deleted(other, "?deleted=true"));
			}
			assertEquals(200, who.script("POST", at + "/restore", null).statusCode());
			assertEquals("", deleted(who, "?deleted=true"));
		}
	}

	@Test
	void onlyTheOwnerSeesAndChangesTheMembersAndOnlyAnAccountJoins() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		String id = create(owner);
		join(owner, bia, id, "editor");
		String one = members(id) + "/" + onlyMember(owner, id).getString("id");
		for (HttpResponse<String> refused : List.of(bia.send("GET", members(id), null), bia.script("DELETE", one, null),
				bia.script("PATCH", one, "{\"role\":\"viewer\"}"), bia.script("POST", "/api/networks/" + id + "/share-links", "{}"))) {
			assertEquals("403 forbidden_role", code(refused));
		}
		assertEquals("404 unknown_network", code(signedIn("Cai").send("GET", members(id), null)));
		assertEquals("400 not_allowed", code(owner.script("POST", members(id), null)), "it is hers already");
		TestBrowser guest = visitor();
		redeem(guest, share(owner, id, "editor", null));
		assertEquals("401 login_required", code(guest.script("POST", members(id), null)));
		// another network's member cannot be removed through one's own
		String hers = create(bia);
		assertEquals("404 unknown_member", code(bia.script("DELETE", members(hers) + one.substring(one.lastIndexOf('/')), null)));
		// nor can another site's page make this browser join
		assertEquals(403, bia.send("POST", members(id), "", "application/json").statusCode());
	}

	/** An edit holds the network's row, and a join has to wait for it: a revoke in that time must not be missed. */
	@Test
	void nobodyBecomesAMemberAfterTheRevokeHasReturned() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		String id = create(owner);
		JSONObject link = share(owner, id, "editor", null);
		redeem(bia, link);
		try (Connection edit = jdbc.getDataSource().getConnection()) {
			edit.setAutoCommit(false);
			try (PreparedStatement hold = edit.prepareStatement("SELECT 1 FROM network WHERE id = ? FOR UPDATE")) {
				hold.setString(1, id);
				hold.executeQuery();
				CompletableFuture<HttpResponse<String>> join = later(() -> bia.script("POST", members(id), null));
				awaitWaiting(1, join);
				CompletableFuture<String> atRevoke = later(() -> {
					assertEquals(204, owner.script("DELETE", "/api/networks/" + id + "/share-links/" + link.getString("id"), null).statusCode());
					return owner.send("GET", members(id), null).body();
				});
				awaitWaiting(2, atRevoke);
				edit.rollback();
				HttpResponse<String> joined = join.get(20, TimeUnit.SECONDS);
				assertEquals(200, joined.statusCode(), joined.body());
				assertEquals(atRevoke.get(20, TimeUnit.SECONDS), owner.send("GET", members(id), null).body(),
						"the members the owner saw after the revoke are all there are");
				assertEquals("Bia", onlyMember(owner, id).getString("displayName"));
			} finally {
				edit.rollback();
			}
		}
	}

	private static <T> CompletableFuture<T> later(Callable<T> call) {
		CompletableFuture<T> ret = new CompletableFuture<>();
		Thread.ofVirtual().start(() -> {
			try {
				ret.complete(call.call());
			} catch (Throwable e) {
				ret.completeExceptionally(e);
			}
		});
		return ret;
	}

	/** Waits until so many statements wait for a lock, or this one is through without. */
	private void awaitWaiting(int count, CompletableFuture<?> or) throws Exception {
		for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20); System.nanoTime() < end && !or.isDone(); Thread.sleep(20)) {
			if (jdbc.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database()"
					+ " AND wait_event_type = 'Lock'", Integer.class) >= count) {
				return;
			}
		}
		assertTrue(or.isDone(), "nothing waits, and nothing is through");
	}

	@Test
	void aNetworkHasTwoHundredMembersAtMost() throws Exception {
		TestBrowser owner = signedIn("Ana");
		TestBrowser bia = signedIn("Bia");
		String id = create(owner);
		join(owner, bia, id, "viewer");
		String prefix = "m-" + UUID.randomUUID();
		jdbc.update("INSERT INTO users (id, display_name, created_at, last_seen_at) SELECT gen_random_uuid(), ? || n, now(), now()"
				+ " FROM generate_series(1, 199) n", prefix);
		jdbc.update("INSERT INTO network_members SELECT ?, id, 'viewer', NULL, now() FROM users WHERE starts_with(display_name, ?)", id,
				prefix);
		TestBrowser cai = signedIn("Cai");
		redeem(cai, share(owner, id, "viewer", null));
		assertEquals("400 not_allowed", code(cai.script("POST", members(id), null)));
		assertEquals(200, cai.send("GET", "/api/networks/" + id, null).statusCode(), "the link still opens it");
		assertEquals("editor", join(owner, bia, id, "editor"), "who is a member already can still become an editor");
	}
}
