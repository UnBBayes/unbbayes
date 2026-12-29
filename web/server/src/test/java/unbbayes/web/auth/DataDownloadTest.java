package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static unbbayes.web.auth.ShareLinkTest.create;
import static unbbayes.web.auth.ShareLinkTest.redeem;
import static unbbayes.web.auth.ShareLinkTest.share;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.Ownership;

/** <i>Download my data</i> (#3825). */
class DataDownloadTest {

	private static final SignInServer SERVER = SignInServer.get();

	private static TestBrowser signIn(String name) throws Exception {
		SERVER.provider.deny = false;
		SERVER.provider.person = new MockProvider.Person("download-" + UUID.randomUUID(), name, null, null);
		TestBrowser browser = new TestBrowser();
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		return browser;
	}

	private static Map<String, String> download(TestBrowser browser) throws Exception {
		HttpResponse<byte[]> answer = browser.file("/api/account/data");
		assertEquals(200, answer.statusCode(), new String(answer.body(), StandardCharsets.UTF_8));
		assertEquals("application/zip", answer.headers().firstValue("content-type").orElseThrow());
		assertTrue(answer.headers().firstValue("content-disposition").orElseThrow().contains("unbbayes-my-data.zip"));
		assertTrue(answer.headers().firstValue("cache-control").orElseThrow().contains("no-store"));
		Map<String, String> files = new LinkedHashMap<>();
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(answer.body()))) {
			for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
				files.put(e.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
			}
		}
		return files;
	}

	@Test
	void theFileHasTheAccountAndEachOfItsNetworks() throws Exception {
		TestBrowser ana = signIn("Ana");
		String first = create(ana);
		String second = create(ana);
		HttpResponse<String> token = ana.script("POST", "/api/account/tokens",
				"{\"name\":\"script\",\"scopes\":[\"read\"],\"expiresInDays\":30}");
		assertEquals(201, token.statusCode(), token.body());
		JSONObject link = share(ana, first, "editor", null);
		TestBrowser ben = signIn("Ben");
		assertEquals(200, redeem(ben, link).statusCode());
		assertEquals(200, ben.script("POST", "/api/networks/" + first + "/members", null).statusCode());

		Map<String, String> files = download(ana);
		JSONObject data = new JSONObject(files.get("data.json"));
		assertEquals("Ana", data.getJSONObject("account").getString("displayName"));
		assertEquals("mock", data.getJSONArray("signInMethods").getJSONObject(0).getString("provider"));
		assertEquals("script", data.getJSONArray("apiTokens").getJSONObject(0).getString("name"));
		JSONArray networks = data.getJSONArray("networks");
		assertEquals(2, networks.length());
		for (int i = 0; i < 2; i++) {
			JSONObject network = networks.getJSONObject(i);
			assertTrue(files.get(network.getString("file")).contains("net"), "a network file");
			if (network.getString("id").equals(first)) {
				assertEquals("Ben", network.getJSONArray("people").getJSONObject(0).getString("name"));
				assertEquals("editor", network.getJSONArray("shareLinks").getJSONObject(0).getString("role"));
			}
		}
		assertEquals(4, files.size(), "data, edits, and two networks of the same name in two files");
		String all = files.get("data.json");
		assertFalse(all.contains(link.getString("token")), "no link secret");
		assertFalse(all.contains(new JSONObject(token.body()).getString("token")), "no token secret");

		JSONObject bens = new JSONObject(download(ben).get("data.json"));
		assertEquals(0, bens.getJSONArray("networks").length());
		JSONObject shared = bens.getJSONArray("sharedWithMe").getJSONObject(0);
		assertEquals(first, shared.getString("id"));
		assertEquals("editor", shared.getString("role"));
		assertTrue(second.length() > 0);
	}

	@Test
	void theEvidenceTheServerKeepsIsInTheData() throws Exception {
		TestBrowser ana = signIn("Ana");
		String id = create(ana);
		NetworkService networks = SERVER.context.getBean(NetworkService.class);
		assertEquals(OpResult.Status.ACCEPTED, networks.submit(id, new Op("test", UUID.randomUUID().toString(),
				networks.version(id), "add_node", new JSONObject().put("name", "Rain").put("states", new JSONArray().put("true").put("false")))).get().status());
		assertEquals(OpResult.Status.ACCEPTED, networks.submit(id, new Op("test", UUID.randomUUID().toString(),
				networks.version(id), "set_evidence", new JSONObject().put("evidence", new JSONObject().put("Rain", "true")))).get()
				.status());
		JSONObject network = new JSONObject(download(ana).get("data.json")).getJSONArray("networks").getJSONObject(0);
		assertTrue(network.getJSONObject("evidence").has("Rain"), network.toString());
		assertFalse(network.has("tableSources"), "no table has a source yet");
		assertEquals("Rain", network.getJSONArray("defaultTables").getString(0));
		assertEquals(OpResult.Status.ACCEPTED, networks.submit(id, new Op("test", UUID.randomUUID().toString(),
				networks.version(id), "set_cpt", new JSONObject().put("node", "Rain").put("probabilities",
						new JSONArray().put(new JSONArray().put(0.2).put(0.8))).put("source", "literature")
						.put("reference", "Weather Almanac, 2026"))).get().status());
		JSONObject sourced = new JSONObject(download(ana).get("data.json")).getJSONArray("networks").getJSONObject(0);
		assertTrue(sourced.getJSONObject("tableSources").getJSONObject("Rain").toString().contains("Weather Almanac, 2026"),
				sourced.toString());
	}

	@Test
	void theDownloadClosesTheNetworksItOpened() throws Exception {
		TestBrowser ana = signIn("Ana");
		NetworkService networks = SERVER.context.getBean(NetworkService.class);
		List<String> ids = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			ids.add(create(ana));
			networks.close(ids.get(i));
		}
		String inUse = create(ana);
		assertTrue(networks.isOpen(inUse));
		// one that can't be loaded: the download goes on, and does not leave it half open
		SERVER.context.getBean(JdbcTemplate.class).update("UPDATE op SET action = 'nonsense' WHERE network_id = ?", ids.get(3));
		SERVER.context.getBean(JdbcTemplate.class).update("DELETE FROM snapshot WHERE network_id = ?", ids.get(3));

		JSONArray listed = new JSONObject(download(ana).get("data.json")).getJSONArray("networks");

		assertEquals(9, listed.length());
		for (String id : ids) {
			assertFalse(networks.isOpen(id), id);
		}
		assertTrue(networks.isOpen(inUse), "it was open before");
	}

	@Test
	void aDeletedNetworkIsListedWithoutAFile() throws Exception {
		TestBrowser ana = signIn("Ana");
		String id = create(ana);
		SERVER.context.getBean(JdbcTemplate.class).update("UPDATE network SET deleted_at = now() WHERE id = ?", id);
		Map<String, String> files = download(ana);
		JSONObject data = new JSONObject(files.get("data.json"));
		assertEquals(0, data.getJSONArray("networks").length());
		assertEquals(id, data.getJSONArray("deletedNetworks").getJSONObject(0).getString("id"));
		assertEquals(Set.of("data.json", "edits.json"), files.keySet());
	}

	@Test
	void itHasTheirOwnEditsAndSignInsAndNobodyElses() throws Exception {
		TestBrowser ana = signIn("Ana");
		String id = create(ana);
		TestBrowser ben = signIn("Ben");
		assertEquals(200, redeem(ben, share(ana, id, "editor", null)).statusCode());
		assertEquals(200, ben.script("POST", "/api/networks/" + id + "/members", null).statusCode());
		edit(ana, id, "Rain");
		edit(ben, id, "Sun");

		JSONObject data = new JSONObject(download(ben).get("data.json"));
		assertEquals("edits.json", data.getString("yourEdits"));
		JSONArray edits = new JSONArray(download(ben).get("edits.json"));
		assertEquals(1, edits.length(), edits.toString());
		assertEquals(id, edits.getJSONObject(0).getString("networkId"));
		JSONArray own = edits.getJSONObject(0).getJSONArray("edits");
		assertEquals(1, own.length(), own.toString());
		assertEquals("add_node", own.getJSONObject(0).getString("action"));
		assertEquals("Sun", own.getJSONObject(0).getJSONObject("args").getString("name"));
		assertTrue(own.getJSONObject(0).has("time"));
		assertFalse(edits.toString().contains("Rain"), "Ana's edit");
		assertEquals(1, data.getJSONArray("signedInSessions").length());
		assertTrue(data.getJSONArray("signedInSessions").getJSONObject(0).has("lastUsed"));
		assertFalse(data.toString().contains(ben.session()), "no session id");
		assertTrue(data.getJSONArray("sharedWithMe").getJSONObject(0).has("joined"));
	}

	private static void edit(TestBrowser browser, String id, String node) throws Exception {
		TestSocket socket = ShareLinkTest.open(browser, SERVER.base, id);
		socket.next("ready");
		socket.op("add_node", new JSONObject().put("name", node).put("states", new JSONArray().put("yes").put("no")).toString());
		socket.next("accepted");
	}

	@Test
	void anEditWithLargeArgumentsIsWhole() throws Exception {
		TestBrowser ana = signIn("Ana");
		String bens = create(signIn("Ben"));
		String file = "x".repeat(100_000);
		UUID author = userId(ana);
		insert(author, bens, 1000, new JSONObject().put("content", file));
		insert(author, bens, 1001, new JSONObject().put("name", "after"));

		JSONArray own = new JSONArray(download(ana).get("edits.json")).getJSONObject(0).getJSONArray("edits");

		assertEquals(file, own.getJSONObject(0).getJSONObject("args").getString("content"));
		assertEquals("after", own.getJSONObject(1).getJSONObject("args").getString("name"));
		SERVER.context.getBean(JdbcTemplate.class).update("DELETE FROM op WHERE network_id = ? AND version >= 1000", bens);
	}

	@Test
	void theMemoryForADownloadDoesNotGrowWithTheEdits() throws Exception {
		TestBrowser ana = signIn("Ana");
		String bens = create(signIn("Ben"));
		Random random = new Random(1);
		byte[] bytes = new byte[768 * 1024]; // 1 MB as text, which compresses badly
		UUID author = userId(ana); // once: it is read from a download, which grows with each edit
		for (int i = 0; i < 64; i++) {
			random.nextBytes(bytes);
			insert(author, bens, 1000 + i, new JSONObject().put("content", Base64.getEncoder().encodeToString(bytes)));
		}
		long before = used();
		long[] written = new long[1];
		long[] most = new long[1];
		OutputStream sink = new OutputStream() {
			private long next;

			@Override
			public void write(int b) {
				write(new byte[1], 0, 1);
			}

			@Override
			public void write(byte[] b, int off, int len) {
				written[0] += len;
				if (written[0] >= next) {
					next += 4 << 20;
					most[0] = Math.max(most[0], used() - before);
				}
			}
		};

		SERVER.context.getBean(DataDownload.class).write(author, sink);
		SERVER.context.getBean(JdbcTemplate.class).update("DELETE FROM op WHERE network_id = ? AND version >= 1000", bens);

		assertTrue(written[0] > 40 << 20, "the edits are in it: " + written[0]);
		assertTrue(most[0] < 32 << 20, "heap used on the way: " + most[0]);
	}

	/** The heap in use once what nothing holds is gone. */
	private static long used() {
		System.gc();
		return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
	}

	private static UUID userId(TestBrowser browser) throws Exception {
		return UUID.fromString(new JSONObject(download(browser).get("data.json")).getJSONObject("account").getString("id"));
	}

	private static void insert(UUID author, String network, long version, JSONObject args) throws Exception {
		SERVER.context.getBean(JdbcTemplate.class).update("INSERT INTO op (network_id, version, author, client_op_id,"
				+ " base_version, action, args, created_at) VALUES (?, ?, ?, ?, 0, 'import', ?, now())", network, version,
				Ownership.authorOf(author), UUID.randomUUID().toString(), args.toString());
	}

	@Test
	void oneIsMadeAtATimeAndOnlyForWhoIsSignedIn() throws Exception {
		assertEquals(401, new TestBrowser().file("/api/account/data").statusCode());
		TestBrowser ana = signIn("Ana");
		DataDownload download = SERVER.context.getBean(DataDownload.class);
		assertTrue(download.start());
		try {
			HttpResponse<byte[]> busy = ana.file("/api/account/data");
			assertEquals(429, busy.statusCode());
			assertTrue(busy.headers().firstValue("retry-after").isPresent());
		} finally {
			download.finished();
		}
		download(ana);
	}
}
