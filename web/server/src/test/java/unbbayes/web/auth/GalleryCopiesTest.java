package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpLog;
import unbbayes.web.network.Ownership;

/** Copies of gallery models (#1339) over real HTTP, as guests and accounts make them. Needs Docker, for PostgreSQL. */
class GalleryCopiesTest {

	private static final SignInServer SERVER = SignInServer.get();
	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);
	private final OpLog log = SERVER.context.getBean(OpLog.class);

	/** A browser that has opened the editor, behind its own address so that the tests don't share a creation rate. */
	private static TestBrowser visitor() throws Exception {
		TestBrowser browser = new TestBrowser();
		browser.headers.put("X-Forwarded-For", "10." + (int) (Math.random() * 250) + "." + (int) (Math.random() * 250) + ".7");
		browser.account();
		return browser;
	}

	private static HttpResponse<String> copy(TestBrowser browser, String body) throws Exception {
		return browser.script("POST", "/api/networks", body);
	}

	private static String id(HttpResponse<String> response, int status) {
		assertEquals(status, response.statusCode(), response.body());
		return new JSONObject(response.body()).getString("id");
	}

	private static JSONArray copies(TestBrowser browser, String from) throws Exception {
		HttpResponse<String> response = browser.send("GET", "/api/networks?scope=mine&from=" + from, null);
		assertEquals(200, response.statusCode(), response.body());
		assertEquals("no-store", response.headers().firstValue("cache-control").orElse(""));
		return new JSONArray(response.body());
	}

	@Test
	void clickingTwiceMakesOneCopyAndAnEditedOneIsKeptApart() throws Exception {
		TestBrowser guest = visitor();
		String first = id(copy(guest, "{\"from\":\"asia@1\"}"), 201);
		assertEquals(first, id(copy(guest, "{\"from\":\"asia@1\"}"), 200));
		JSONObject read = new JSONObject(guest.send("GET", "/api/networks/" + first, null).body());
		assertEquals("asia@1", read.getString("from"));
		assertEquals(1, read.getLong("version"));
		assertEquals("Asia (chest clinic)", read.getJSONObject("data").getString("name"));
		assertEquals("asia@1", copies(guest, "asia").getJSONObject(0).getString("from"));
		assertTrue(copies(guest, "asia").getJSONObject(0).getBoolean("untouched"));
		assertEquals(0, copies(guest, "alarm").length());

		// reuse=false makes another one
		assertNotEquals(first, id(copy(guest, "{\"from\":\"asia@1\",\"reuse\":false}"), 201));

		// an edit is a change: the next click makes a new copy
		TestBrowser editor = visitor();
		String edited = id(copy(editor, "{\"from\":\"asia@1\"}"), 201);
		assertEquals(200, editor.script("PATCH", "/api/networks/" + edited, "{\"name\":\"Mine\"}").statusCode());
		assertNotEquals(edited, id(copy(editor, "{\"from\":\"asia@1\"}"), 201));
		assertEquals(2, copies(editor, "*").length());
	}

	/** A shared cache may keep these answers, so none may carry anybody's cookie. */
	@Test
	void theGallerysPublicAnswersSetNoCookie() throws Exception {
		TestBrowser guest = visitor();
		id(copy(guest, "{\"from\":\"asia@1\"}"), 201);
		// this guest's other calls do renew the cookie
		assertTrue(guest.send("GET", "/api/networks?scope=mine&from=*", null).headers().firstValue("set-cookie").isPresent());
		TestBrowser member = visitor();
		SERVER.provider.deny = false;
		SERVER.provider.person = new MockProvider.Person("gallery-" + UUID.randomUUID(), "Cora", null, null);
		member.signIn("mock", "/");
		assertTrue(member.account().getBoolean("signedIn"));
		for (TestBrowser browser : List.of(guest, member)) {
			for (String path : List.of("/api/gallery", "/api/gallery/asia@1", "/api/gallery/asia@1/actions/query",
					"/api/v1/gallery/asia@1", "/g/asia")) {
				HttpResponse<String> response = browser.send("GET", path, null);
				assertTrue(response.statusCode() < 400, path + " " + response.statusCode());
				assertEquals(List.of(), response.headers().allValues("set-cookie"), path);
			}
		}
		String kept = id(copy(member, "{\"from\":\"asia@1\"}"), 201);
		assertEquals(kept, id(copy(member, "{\"from\":\"asia@1\"}"), 200));
	}

	@Test
	void nobodyGetsSomebodyElsesCopyAndADeletedOneIsNotReused() throws Exception {
		TestBrowser one = visitor();
		TestBrowser two = visitor();
		String mine = id(copy(one, "{\"from\":\"asia@1\"}"), 201);
		String theirs = id(copy(two, "{\"from\":\"asia@1\"}"), 201);
		assertNotEquals(mine, theirs);
		assertEquals(404, two.send("GET", "/api/networks/" + mine, null).statusCode());
		assertEquals(0, copies(visitor(), "asia").length());
		assertEquals(204, one.script("DELETE", "/api/networks/" + mine, null).statusCode());
		assertNotEquals(mine, id(copy(one, "{\"from\":\"asia@1\"}"), 201));
	}

	@Test
	void theStartingEvidenceIsPartOfTheCopysFirstVersion() throws Exception {
		TestBrowser guest = visitor();
		String id = id(copy(guest, "{\"from\":\"base-rate@1\"}"), 201);
		JSONObject read = new JSONObject(guest.send("GET", "/api/networks/" + id, null).body());
		assertEquals(1, read.getLong("version"));
		assertTrue(read.getJSONObject("data").get("evidence").toString().contains("positive"), read.toString());
	}

	@Test
	void twoRequestsAtOnceMakeOneCopyAndARetryAtTheLimitGetsIt() throws Exception {
		TestBrowser guest = visitor();
		id(copy(guest, "{\"from\":\"sprinkler@1\"}"), 201); // the guest exists from here on
		List<CompletableFuture<HttpResponse<String>>> both = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			both.add(CompletableFuture.supplyAsync(() -> {
				try {
					TestBrowser same = new TestBrowser();
					same.cookies.putAll(guest.cookies);
					same.headers.putAll(guest.headers);
					return copy(same, "{\"from\":\"asia@1\"}");
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			}));
		}
		String a = new JSONObject(both.get(0).join().body()).getString("id");
		assertEquals(a, new JSONObject(both.get(1).join().body()).getString("id"));
		assertEquals(1, copies(guest, "asia").length());

		id(copy(guest, "{\"from\":\"oil@1\"}"), 201);
		assertEquals(401, copy(guest, "{\"from\":\"child@1\"}").statusCode()); // a guest keeps 3
		assertEquals(a, id(copy(guest, "{\"from\":\"asia@1\"}"), 200));
	}

	@Test
	void aLargerModelNeedsAnAccountAndLeavesNothingBehind() throws Exception {
		TestBrowser guest = visitor();
		id(copy(guest, "{\"from\":\"asia@1\"}"), 201);
		HttpResponse<String> refused = copy(guest, "{\"from\":\"win95pts@1\"}");
		assertEquals(401, refused.statusCode(), refused.body());
		assertEquals(1, copies(guest, "*").length());
	}

	@Test
	void aCopyHandedBackStartsTheGuestsDaysAgain() throws Exception {
		TestBrowser guest = visitor();
		String id = id(copy(guest, "{\"from\":\"asia@1\"}"), 201);
		JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);
		Instant cutoff = Instant.now().minus(Duration.ofDays(7));
		jdbc.update("UPDATE op SET created_at = now() - interval '8 days' WHERE network_id = ?", id);
		assertTrue(log.unchangedSince(Ownership.State.GUEST, cutoff).contains(id));
		assertEquals(id, id(copy(guest, "{\"from\":\"asia@1\"}"), 200));
		assertTrue(!log.unchangedSince(Ownership.State.GUEST, cutoff).contains(id));
	}

	@Test
	void aSharedCopyIsNotReused() throws Exception {
		TestBrowser guest = visitor();
		String id = id(copy(guest, "{\"from\":\"asia@1\"}"), 201);
		JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);
		UUID user = UUID.randomUUID();
		jdbc.update("INSERT INTO users (id, display_name, created_at, last_seen_at) VALUES (?, 'x', now(), now())", user);
		jdbc.update("INSERT INTO share_links (id, network_id, token_hash, role, created_by, created_at) "
				+ "VALUES (?, ?, ?, 'viewer', ?, now())", UUID.randomUUID(), id, UUID.randomUUID().toString(), user);
		assertNotEquals(id, id(copy(guest, "{\"from\":\"asia@1\"}"), 201));
	}

	@Test
	void theApiWithoutAnAccountMakesNoCopy() throws Exception {
		TestBrowser nobody = new TestBrowser();
		HttpResponse<String> response = nobody.script("POST", "/api/v1/networks", "{\"from\":\"asia@1\"}");
		assertEquals(401, response.statusCode(), response.body());
	}

	/** A class behind one address (#1303): everyone gets a copy of their own. */
	@Test
	void thirtyGuestsBehindOneAddressEachGetACopy() throws Exception {
		List<String> ids = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			TestBrowser learner = new TestBrowser();
			learner.headers.put("X-Forwarded-For", "192.0.2.50");
			learner.account();
			ids.add(id(copy(learner, "{\"from\":\"asia@1\"}"), 201));
		}
		assertEquals(30, ids.stream().distinct().count());
		assertEquals(30, ids.stream().map(networks::fromGallery).filter(from -> from.isPresent()).count());
	}
}
