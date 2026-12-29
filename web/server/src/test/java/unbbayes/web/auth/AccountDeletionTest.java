package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static unbbayes.web.auth.ShareLinkTest.code;
import static unbbayes.web.auth.ShareLinkTest.create;
import static unbbayes.web.auth.ShareLinkTest.open;
import static unbbayes.web.auth.ShareLinkTest.redeem;
import static unbbayes.web.auth.ShareLinkTest.share;
import static unbbayes.web.auth.ShareLinkTest.visitor;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.transaction.PlatformTransactionManager;

import unbbayes.web.access.NetworkMembers;
import unbbayes.web.access.ShareLinks;
import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Ownership;

/**
 * Deleting an account and the purge of deleted ones (#3824, login ADR docs/design/web-login.md §7), over real HTTP and
 * WebSockets. Needs Docker, for PostgreSQL: a database made for the tests, never another one.
 */
@ExtendWith(OutputCaptureExtension.class)
class AccountDeletionTest {

	private static final SignInServer SERVER = SignInServer.get();

	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);
	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);
	private final AccountDeletion deletion = SERVER.context.getBean(AccountDeletion.class);

	private static Person person(String name) {
		return new Person("deletion-" + UUID.randomUUID(), name, null, null);
	}

	private static TestBrowser signIn(Person person) throws Exception {
		SERVER.provider.deny = false;
		SERVER.provider.person = person;
		TestBrowser browser = new TestBrowser();
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		return browser;
	}

	private UUID userOf(Person person) {
		return jdbc.queryForObject("SELECT user_id FROM identities WHERE subject = ?", UUID.class, person.subject());
	}

	private static void deleteAccount(TestBrowser browser) throws Exception {
		HttpResponse<String> answer = browser.script("DELETE", "/api/account", null);
		assertEquals(204, answer.statusCode(), answer.body());
	}

	private static int status(TestBrowser browser, String method, String path) throws Exception {
		return ("GET".equals(method) ? browser.send(method, path, null) : browser.script(method, path, null)).statusCode();
	}

	private static String token(TestBrowser browser) throws Exception {
		HttpResponse<String> made = browser.script("POST", "/api/account/tokens",
				"{\"name\":\"script\",\"scopes\":[\"read\",\"write\"],\"expiresInDays\":30}");
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("token");
	}

	private long rows(String table, String column, UUID user) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Long.class,
				"principal_name".equals(column) ? user.toString() : user);
	}

	/** Nothing names the person or lets them in; only the row with the id and times is left. */
	private void assertCleared(UUID user) {
		assertEquals(0, rows("identities", "user_id", user));
		assertEquals(0, rows("api_tokens", "user_id", user));
		assertEquals(0, rows("share_links", "created_by", user));
		assertEquals(0, rows("network_members", "user_id", user));
		assertEquals(0, rows("spring_session", "principal_name", user));
		assertEquals("", jdbc.queryForObject("SELECT display_name FROM users WHERE id = ? AND deleted_at IS NOT NULL",
				String.class, user));
		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM network WHERE owner_user_id = ?"
				+ " AND (deleted_at IS NULL OR owner_hash IS NOT NULL)", Long.class, user));
	}

	@Test
	void theSamePersonGetsANewEmptyAccountAtOnce() throws Exception {
		Person ana = person("Ana");
		TestBrowser laptop = signIn(ana);
		TestBrowser phone = signIn(ana);
		UUID old = userOf(ana);
		String id = create(laptop);
		token(laptop);
		share(laptop, id, "viewer", null);
		deleteAccount(laptop);

		assertCleared(old);
		assertEquals(null, laptop.session(), "its cookie is taken back");
		assertFalse(laptop.account().getBoolean("signedIn"));
		assertFalse(phone.account().getBoolean("signedIn"));
		assertEquals(401, laptop.script("DELETE", "/api/account", null).statusCode());

		// the switch of the purge is off in this server, as by default
		TestBrowser again = signIn(ana);
		assertNotEquals(old, userOf(ana));
		assertEquals("Ana", again.account().getString("displayName"));
		assertEquals(0, new JSONArray(again.send("GET", "/api/networks?deleted=true", null).body()).length());
		assertNotEquals(200, status(again, "GET", "/api/v1/networks/" + id));
		assertNotEquals(200, status(again, "POST", "/api/v1/networks/" + id + "/restore"));
	}

	@Test
	void itNeedsARecentSignInAndTheCsrfToken() throws Exception {
		Person ana = person("Ana");
		TestBrowser browser = signIn(ana);
		assertEquals(403, browser.send("DELETE", "/api/account", null).statusCode(), "no CSRF token");
		assertEquals(401, visitor().script("DELETE", "/api/account", null).statusCode());
		assertEquals(401, visitor().send("GET", "/api/account/deletion", null).statusCode());
		UUID user = userOf(ana);
		AccountTest.age(SERVER.context.getBean(JdbcIndexedSessionRepository.class), browser, Duration.ofMinutes(11));
		assertEquals("403 recent_sign_in_required", code(browser.script("DELETE", "/api/account", null)));
		assertEquals("403 recent_sign_in_required", code(browser.send("GET", "/api/account/deletion", null)));
		assertEquals(1, rows("identities", "user_id", user));
		assertTrue(browser.account().getBoolean("signedIn"));
	}

	@Test
	void thePreviewCountsTheNetworksAndNamesTheSharedOnes() throws Exception {
		TestBrowser ana = signIn(person("Ana"));
		JSONObject none = new JSONObject(ana.send("GET", "/api/account/deletion", null).body());
		assertEquals(0, none.getInt("networks"));
		assertTrue(none.getJSONArray("shared").isEmpty());
		assertFalse(none.getBoolean("deletedBefore"));
		create(ana);
		String joined = named(ana, "Joined");
		String linked = named(ana, "Linked");
		String revoked = named(ana, "Revoked");
		String expired = named(ana, "Expired");
		TestBrowser bia = signIn(person("Bia"));
		redeem(bia, share(ana, joined, "editor", null));
		assertEquals(200, status(bia, "POST", "/api/v1/networks/" + joined + "/members"));
		jdbc.update("UPDATE share_links SET revoked_at = now() WHERE network_id = ?", joined); // a member stays without it
		share(ana, linked, "viewer", null);
		share(ana, revoked, "viewer", null);
		jdbc.update("UPDATE share_links SET revoked_at = now() WHERE network_id = ?", revoked);
		share(ana, expired, "viewer", Instant.now().plus(Duration.ofDays(1)));
		jdbc.update("UPDATE share_links SET expires_at = now() - interval '1 hour' WHERE network_id = ?", expired);
		String deleted = named(ana, "Deleted");
		share(ana, deleted, "viewer", null);
		assertTrue(networks.deleteAsOwner(deleted, null));

		JSONObject preview = new JSONObject(ana.send("GET", "/api/account/deletion", null).body());
		assertEquals(5, preview.getInt("networks"));
		assertEquals(List.of("Joined", "Linked"), preview.getJSONArray("shared").toList().stream().map(String::valueOf).sorted()
				.toList());
		assertTrue(preview.getBoolean("deletedBefore"));

		// somebody who joined and then deleted their account is nobody the network is shared with
		deleteAccount(bia);
		preview = new JSONObject(ana.send("GET", "/api/account/deletion", null).body());
		assertEquals(List.of("Linked"), preview.getJSONArray("shared").toList());
	}

	private static String named(TestBrowser browser, String name) throws Exception {
		HttpResponse<String> made = browser.script("POST", "/api/networks", new JSONObject().put("name", name).toString());
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("id");
	}

	@Test
	void editorsAreClosedAndSaidWhy() throws Exception {
		TestBrowser ana = signIn(person("Ana"));
		TestBrowser bia = signIn(person("Bia"));
		String anas = create(ana);
		String bias = create(bia);
		redeem(bia, share(ana, anas, "viewer", null));
		redeem(ana, share(bia, bias, "editor", null));
		TestSocket own = open(ana, SERVER.base, anas);
		TestSocket watching = open(bia, SERVER.base, anas);
		TestSocket atBias = open(ana, SERVER.base, bias);
		TestSocket biasOwn = open(bia, SERVER.base, bias);
		for (TestSocket socket : List.of(own, watching, atBias, biasOwn)) {
			socket.next("ready");
		}
		deleteAccount(ana);
		assertEquals(4410, watching.closed.get(20, TimeUnit.SECONDS));
		assertTrue(List.of(4410, 4401).contains(own.closed.get(20, TimeUnit.SECONDS)));
		assertEquals(4401, atBias.closed.get(20, TimeUnit.SECONDS));
		assertEquals("account deleted", atBias.reason);
		biasOwn.op("describe_network", "{}");
		biasOwn.next("accepted");
	}

	@Test
	void nobodyOpensOrRestoresItsNetworksAfterwards() throws Exception {
		Person person = person("Ana");
		TestBrowser ana = signIn(person);
		UUID user = userOf(person);
		String live = create(ana);
		String deletedBefore = create(ana);
		List<String> keys = List.of(networks.issueOwnerToken(live), networks.issueOwnerToken(deletedBefore));
		String pat = token(ana);
		TestBrowser member = signIn(person("Bia"));
		TestBrowser byLink = visitor();
		for (String id : List.of(live, deletedBefore)) {
			JSONObject link = share(ana, id, "editor", null);
			assertEquals(200, redeem(member, link).statusCode());
			assertEquals(200, status(member, "POST", "/api/v1/networks/" + id + "/members"));
			assertEquals(200, redeem(byLink, link).statusCode());
			assertEquals(200, status(byLink, "GET", "/api/v1/networks/" + id));
		}
		assertTrue(networks.deleteAsOwner(deletedBefore, null));
		TestBrowser script = new TestBrowser();
		script.headers.put("Authorization", "Bearer " + pat);
		assertEquals(200, status(script, "GET", "/api/v1/networks/" + live));
		assertEquals(204, ana.script("DELETE", "/api/account", new JSONObject().put("delete", List.of(live)).toString())
				.statusCode());

		assertEquals(401, status(script, "GET", "/api/v1/networks/" + live));
		List<String> ids = List.of(live, deletedBefore);
		for (int i = 0; i < ids.size(); i++) {
			String path = "/api/v1/networks/" + ids.get(i);
			TestBrowser withKey = visitor();
			withKey.headers.put("X-Owner-Token", keys.get(i));
			TestBrowser signedInWithKey = signIn(person("Caio"));
			signedInWithKey.headers.put("X-Owner-Token", keys.get(i));
			for (TestBrowser who : List.of(member, byLink, withKey, signedInWithKey, ana)) {
				assertNotEquals(200, status(who, "GET", path));
				for (String way : List.of("/restore", "/claim", "/members")) {
					int answer = status(who, "POST", path + way);
					// whoever had joined is told the role they had, as for any deleted network; it opens nothing
					assertTrue(answer >= 400 || who == member && way.equals("/members"), way + " answered " + answer);
				}
				assertNotEquals(200, status(who, "GET", path), "after trying every way");
			}
			assertTrue(networks.isDeleted(ids.get(i)));
		}
		assertCleared(user); // with the owner keys
	}

	@Test
	void ifAStepFailsNothingIsDeletedAndNobodyIsSignedOut() throws Exception {
		Person person = person("Ana");
		TestBrowser ana = signIn(person);
		UUID user = userOf(person);
		String id = create(ana);
		String pat = token(ana);
		TestSocket socket = open(ana, SERVER.base, id);
		socket.next("ready");
		// the last step, the networks, fails in the database, for this account only
		jdbc.execute("CREATE FUNCTION refuse_3824() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'no'; END $$");
		jdbc.execute("CREATE TRIGGER refuse_3824 BEFORE UPDATE ON network FOR EACH ROW WHEN (OLD.owner_user_id = '" + user
				+ "') EXECUTE FUNCTION refuse_3824()");
		try {
			assertTrue(ana.script("DELETE", "/api/account", null).statusCode() >= 500);
		} finally {
			jdbc.execute("DROP TRIGGER refuse_3824 ON network");
			jdbc.execute("DROP FUNCTION refuse_3824()");
		}
		assertEquals("Ana", ana.account().getString("displayName"));
		assertTrue(networks.exists(id));
		TestBrowser script = new TestBrowser();
		script.headers.put("Authorization", "Bearer " + pat);
		assertEquals(200, status(script, "GET", "/api/v1/networks/" + id));
		socket.op("describe_network", "{}");
		socket.next("accepted");
		assertFalse(socket.closed.isDone());
		deleteAccount(ana); // and now it works
		assertCleared(user);
	}

	/** Requests that were let in before the delete and finish after it. */
	@Test
	void theCleanUpTakesWhatARequestAlreadyOnItsWayLeft() throws Exception {
		Person person = person("Ana");
		TestBrowser ana = signIn(person);
		UUID user = userOf(person);
		String restored = create(ana);
		deleteAccount(ana);
		String made = networks.create(null, Ownership.ofUser(user));
		String claimed = networks.create();
		assertTrue(networks.claim(claimed, networks.ownership(claimed).orElseThrow(), user, false));
		assertTrue(networks.restoreAsOwner(restored));
		assertTrue(deletion.clearLeftovers(Instant.now()) >= 3);
		for (String id : List.of(made, claimed, restored)) {
			assertTrue(networks.isDeleted(id));
		}
		assertCleared(user);

		// an account marked as deleted that still has everything, a session made at the last moment included
		Person late = person("Bia");
		TestBrowser bia = signIn(late);
		UUID lateUser = userOf(late);
		share(bia, create(bia), "viewer", null);
		token(bia);
		jdbc.update("UPDATE users SET deleted_at = now(), display_name = '' WHERE id = ?", lateUser);
		TestBrowser other = signIn(person("Caio"));
		String others = create(other);
		deletion.clearLeftovers(Instant.now());
		assertCleared(lateUser);
		assertTrue(networks.exists(others), "accounts that are not deleted keep everything");
		assertTrue(other.account().getBoolean("signedIn"));
	}

	@Test
	void itWorksWhereNetworksMayNotBeDeleted() throws Exception {
		Person person = person("Ana");
		TestBrowser ana = signIn(person);
		UUID user = userOf(person);
		String id = create(ana);
		networks.setAllowDelete(false);
		try {
			assertEquals(403, status(ana, "DELETE", "/api/v1/networks/" + id));
			deleteAccount(ana);
		} finally {
			networks.setAllowDelete(true);
		}
		assertTrue(networks.isDeleted(id));
		assertCleared(user);
	}

	@Test
	void otherPeoplesNetworksKeepTheEditsWithoutTheName() throws Exception {
		String name = "Zulmira " + UUID.randomUUID().toString().substring(0, 8);
		Person person = person(name);
		TestBrowser zulmira = signIn(person);
		UUID user = userOf(person);
		TestBrowser owner = signIn(person("Bia"));
		String id = create(owner);
		redeem(zulmira, share(owner, id, "editor", null));
		assertEquals(200, status(zulmira, "POST", "/api/v1/networks/" + id + "/members"));
		TestSocket socket = open(zulmira, SERVER.base, id);
		socket.next("ready");
		socket.op("add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}");
		socket.next("accepted");
		deleteAccount(zulmira);

		assertEquals(200, status(owner, "GET", "/api/v1/networks/" + id));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM op WHERE network_id = ? AND author = ?", Long.class, id,
				"user:" + user), "the edit stays, under the random id");
		assertEquals(0, new JSONArray(owner.send("GET", "/api/v1/networks/" + id + "/members", null).body()).length());
		// every column of every table that holds text: the name, and the provider's id for the person
		for (var column : jdbc.queryForList("SELECT table_name AS t, column_name AS c FROM information_schema.columns"
				+ " WHERE table_schema = 'public' AND data_type IN ('text', 'character varying')")) {
			for (String wanted : List.of(name, person.subject())) {
				assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM \"" + column.get("t") + "\" WHERE position(? IN \""
						+ column.get("c") + "\") > 0", Long.class, wanted), column + " holds " + wanted);
			}
		}
		assertCleared(user); // with the membership
	}

	/** Signs in somebody who joins a network by a link with this role. */
	private static TestBrowser join(TestBrowser owner, Person person, String id, String role) throws Exception {
		TestBrowser browser = signIn(person);
		redeem(browser, share(owner, id, role, null));
		assertEquals(200, status(browser, "POST", "/api/v1/networks/" + id + "/members"));
		return browser;
	}

	private static HttpResponse<String> deleteHandingOver(TestBrowser browser, String network, UUID to) throws Exception {
		return browser.script("DELETE", "/api/account",
				new JSONObject().put("handOver", new JSONObject().put(network, to.toString())).toString());
	}

	private UUID ownerOf(String network) {
		return jdbc.queryForObject("SELECT owner_user_id FROM network WHERE id = ? AND deleted_at IS NULL", UUID.class, network);
	}

	@Test
	void aHandedOverNetworkStaysWithItsNewOwnerAndItsLinks() throws Exception {
		Person ana = person("Ana");
		Person ben = person("Ben");
		Person vera = person("Vera");
		TestBrowser owner = signIn(ana);
		String kept = create(owner);
		String deleted = create(owner);
		TestBrowser editor = join(owner, ben, kept, "editor");
		join(owner, vera, kept, "viewer");
		JSONObject link = share(owner, kept, "viewer", null);
		assertEquals(200, owner.script("PUT", "/api/networks/" + kept + "/editing", "{\"onlyOwner\":true}").statusCode());

		JSONObject preview = new JSONObject(owner.send("GET", "/api/account/deletion", null).body());
		assertEquals(2, preview.getInt("networks"));
		JSONArray handOver = preview.getJSONArray("handOver");
		assertEquals(1, handOver.length(), "only the shared one asks for a choice");
		assertEquals(kept, handOver.getJSONObject(0).getString("id"));
		JSONArray editors = handOver.getJSONObject(0).getJSONArray("editors");
		assertEquals(1, editors.length(), "a viewer can't take it over");
		assertEquals("Ben", editors.getJSONObject(0).getString("name"));
		assertTrue(editors.getJSONObject(0).has("joined"));

		TestSocket socket = open(editor, SERVER.base, kept);
		assertEquals("viewer", socket.next("ready").getJSONObject("shared").getString("role"), "only the owner edits");
		HttpResponse<String> answer = deleteHandingOver(owner, kept, userOf(ben));
		assertEquals(204, answer.statusCode(), answer.body());

		// the new owner's open editor connects again, to hear that the network is theirs now
		assertEquals(1013, socket.closed.get(20, TimeUnit.SECONDS));
		assertEquals(userOf(ben), ownerOf(kept));
		assertNotEquals(200, status(editor, "GET", "/api/v1/networks/" + deleted));
		assertEquals(1, new JSONArray(editor.send("GET", "/api/v1/networks/" + kept + "/members", null).body()).length(),
				"Vera stays; Ben owns it now");
		TestBrowser someone = visitor();
		assertEquals(200, redeem(someone, link).statusCode(), "the link still works");
		TestSocket again = open(editor, SERVER.base, kept);
		assertFalse(again.next("ready").has("shared"), "it is the owner's now");
		again.op("add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}");
		again.next("accepted");

		// the new owner is told until they close it, in the list and on opening
		assertTrue(listed(editor, kept).getBoolean("given"));
		assertTrue(open(editor, SERVER.base, kept).next("ready").getBoolean("given"));
		assertEquals("404 unknown_network", code(someoneElse().script("DELETE", "/api/networks/" + kept + "/given", null)));
		assertTrue(listed(editor, kept).has("given"), "not another's to close");
		assertEquals(204, editor.script("DELETE", "/api/networks/" + kept + "/given", null).statusCode());
		assertFalse(listed(editor, kept).has("given"));
		assertFalse(open(editor, SERVER.base, kept).next("ready").has("given"));
		assertEquals("404 unknown_network", code(visitor().script("DELETE", "/api/networks/" + kept + "/given", null)));
	}

	private static TestBrowser someoneElse() throws Exception {
		return signIn(person("Dee"));
	}

	private static JSONObject listed(TestBrowser browser, String id) throws Exception {
		JSONArray all = new JSONArray(browser.send("GET", "/api/networks", null).body());
		for (int i = 0; i < all.length(); i++) {
			if (all.getJSONObject(i).getString("id").equals(id)) {
				return all.getJSONObject(i);
			}
		}
		throw new AssertionError("not listed: " + all);
	}

	@Test
	void nothingIsDeletedIfANetworkCantBeHandedOver() throws Exception {
		Person ana = person("Ana");
		Person vera = person("Vera");
		TestBrowser owner = signIn(ana);
		String first = create(owner);
		join(owner, vera, first, "viewer");
		UUID user = userOf(ana);
		Person cy = person("Cy");
		TestBrowser stranger = signIn(cy);
		String theirs = create(stranger);

		assertEquals("409 not_an_editor", code(deleteHandingOver(owner, first, userOf(vera))), "a viewer");
		assertEquals("409 not_an_editor", code(deleteHandingOver(owner, first, userOf(cy))), "no member");
		assertEquals("409 not_an_editor", code(deleteHandingOver(owner, first, UUID.randomUUID())), "nobody");
		assertEquals("409 not_an_editor", code(deleteHandingOver(owner, theirs, userOf(vera))), "another's network");

		assertEquals(user, ownerOf(first));
		assertEquals(1, rows("identities", "user_id", user));
		assertTrue(owner.account().getBoolean("signedIn"));
	}

	@Test
	void aNetworkThatSomebodyCanEditIsNeverDeletedWithoutAChoice() throws Exception {
		Person ana = person("Ana");
		TestBrowser owner = signIn(ana);
		String id = create(owner);
		join(owner, person("Ben"), id, "editor");
		UUID user = userOf(ana);
		assertEquals(200, owner.script("PUT", "/api/networks/" + id + "/editing", "{\"onlyOwner\":true}").statusCode());

		// no body at all, as from a page before 1.4.0, and one that says nothing about it
		assertEquals("409 choice_missing", code(owner.script("DELETE", "/api/account", null)));
		assertEquals("409 choice_missing", code(owner.script("DELETE", "/api/account", "{\"handOver\":{}}")));
		assertEquals(id, new JSONObject(owner.script("DELETE", "/api/account", null).body()).getString("network"));
		assertEquals(user, ownerOf(id));
		assertTrue(owner.account().getBoolean("signedIn"));

		assertEquals(204, owner.script("DELETE", "/api/account", new JSONObject().put("delete", List.of(id)).toString())
				.statusCode());
		assertCleared(user);
	}

	@Test
	void aNetworkThatNobodyCouldEditWhenThePageAskedIsKeptOnceSomebodyCan() throws Exception {
		Person ana = person("Ana");
		TestBrowser owner = signIn(ana);
		String id = create(owner);
		join(owner, person("Ben"), id, "viewer");
		UUID user = userOf(ana);
		// the page leaves such a network out of the request; meanwhile Cal got Can edit
		join(owner, person("Cal"), id, "editor");

		assertEquals("409 choice_missing", code(owner.script("DELETE", "/api/account", "{\"handOver\":{},\"delete\":[]}")));
		assertEquals(user, ownerOf(id));
	}

	@Test
	void aNetworkThatNobodyCanEditIsDeletedWithoutBeingNamed() throws Exception {
		Person ana = person("Ana");
		TestBrowser owner = signIn(ana);
		join(owner, person("Ben"), create(owner), "viewer");
		UUID user = userOf(ana);

		assertEquals(204, owner.script("DELETE", "/api/account", "{\"handOver\":{},\"delete\":[]}").statusCode());
		assertCleared(user);
	}

	@Test
	void somebodyWithAsManyNetworksAsAnAccountKeepsCantTakeAnother() throws Exception {
		Person ana = person("Ana");
		Person ben = person("Ben");
		TestBrowser owner = signIn(ana);
		String id = create(owner);
		join(owner, ben, id, "editor");
		int most = SERVER.context.getBean(AccountLimits.class).userNetworks();
		for (int i = 0; i < most; i++) {
			jdbc.update("INSERT INTO network (id, state, owner_user_id) VALUES (?, 'private', ?)", UUID.randomUUID().toString(),
					userOf(ben));
		}

		assertEquals("409 recipient_full", code(deleteHandingOver(owner, id, userOf(ben))));
		assertEquals(userOf(ana), ownerOf(id));
	}

	/** Another one than the server's, with these settings; it uses the same database, made for the tests. */
	private AccountDeletion with(String purge, String retention) {
		return new AccountDeletion(jdbc, SERVER.context.getBean(PlatformTransactionManager.class), networks,
				SERVER.context.getBean(ShareLinks.class), SERVER.context.getBean(NetworkMembers.class),
				SERVER.context.getBean(AccountLimits.class), purge, Duration.parse(retention));
	}

	private UUID deletedDaysAgo(int days) {
		UUID id = UUID.randomUUID();
		Timestamp at = Timestamp.from(Instant.now().minus(Duration.ofDays(days)));
		jdbc.update("INSERT INTO users (id, display_name, created_at, last_seen_at, deleted_at) VALUES (?, '', ?, ?, ?)", id, at, at,
				at);
		return id;
	}

	@Test
	void thePurgeRemovesAccountsOnlyWithTheSwitchAtDeleteAndOnlyWhenDue(CapturedOutput output) {
		UUID due = deletedDaysAgo(100);
		UUID notYet = deletedDaysAgo(80);
		UUID owner = deletedDaysAgo(100);
		String network = networks.create(null, Ownership.ofUser(owner));
		assertTrue(networks.deleteAsOwner(network, null));
		Instant now = Instant.now();

		assertEquals(0, with("off", "P90D").purge(now));
		assertEquals(0, deletion.purge(now.plus(Duration.ofDays(1000))), "off by default");
		int before = output.getAll().length();
		assertEquals(0, with("list", "P90D").purge(now));
		String said = output.getAll().substring(before);
		assertTrue(said.contains("deleted accounts would be removed") && !said.contains(due.toString()), said);
		for (UUID id : List.of(due, notYet, owner)) {
			assertEquals(1, rows("users", "id", id));
		}

		assertTrue(with("delete", "P90D").purge(now) >= 1);
		assertEquals(0, rows("users", "id", due));
		assertEquals(1, rows("users", "id", notYet));
		assertEquals(1, rows("users", "id", owner), "its network is not purged yet");
		jdbc.update("DELETE FROM network WHERE id = ?", network);
		assertEquals(1, with("delete", "P90D").purge(now));
		assertEquals(0, rows("users", "id", owner));
	}

	@Test
	void aServerThatDoesNotPurgeSaysSoAndAWrongSettingStopsIt(CapturedOutput output) {
		int before = output.getAll().length();
		with("Delete", "P7D").warnUnlessPurging();
		assertEquals("", output.getAll().substring(before));
		with("list", "P7D").warnUnlessPurging();
		assertTrue(output.getAll().substring(before).contains("unbbayes.web.account.purge is list"));
		assertThrows(IllegalArgumentException.class, () -> with("yes", "P7D"));
		assertThrows(IllegalArgumentException.class, () -> with("off", "-P1D"));
	}
}
