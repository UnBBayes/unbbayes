package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.WebServerApplication;
import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.homework.HomeworkCopies;
import unbbayes.web.limits.Limits;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpLog;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.Ownership;

/**
 * Giving a network as homework (#3892) over real HTTP, and that nothing of it answers while it is off. Each later part of
 * homework adds its answers to {@link #nothingOfHomeworkAnswersWhileItIsOff}. Needs Docker, for PostgreSQL.
 */
class HomeworkTest {

	private static final SignInServer OFF = SignInServer.get();
	private static ConfigurableApplicationContext on;
	private static String base;

	@BeforeAll
	static void startWithHomework() {
		on = SpringApplication.run(new Class<?>[] { WebServerApplication.class },
				OFF.arguments("--spring.profiles.active=postgres", "--unbbayes.web.homework.enabled=true",
						// one test browser starts a whole set of copies within a minute
						"--unbbayes.web.limits.guest.create-per-minute=60"));
		base = "http://localhost:" + on.getEnvironment().getRequiredProperty("local.server.port");
	}

	@AfterAll
	static void stop() {
		on.close();
	}

	private static TestBrowser signedIn(String name) throws Exception {
		OFF.provider.deny = false;
		OFF.provider.person = new Person("homework-" + UUID.randomUUID(), name, null, null);
		TestBrowser browser = new TestBrowser(base);
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		return browser;
	}

	private static String network(TestBrowser browser) throws Exception {
		HttpResponse<String> made = browser.script("POST", "/api/networks", "{\"name\":\"Asia\"}");
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("id");
	}

	private static void edit(TestBrowser browser, String id, JSONArray actions) throws Exception {
		HttpResponse<String> done = browser.script("POST", "/api/v1/networks/" + id + "/actions/batch",
				new JSONObject().put("actions", actions).toString());
		assertEquals(200, done.statusCode(), done.body());
	}

	/** An edit of a guest's network: the API's paths don't know guests, and the editor edits over its connection. */
	private static void addNode(String id, String name) {
		NetworkService networks = on.getBean(NetworkService.class);
		OpResult done = networks.submit(id, new Op("test", UUID.randomUUID().toString(), networks.version(id), "add_node",
				node(name).getJSONObject("args"))).join();
		assertTrue(done.isAccepted(), done.message());
	}

	private static JSONObject call(String action, JSONObject args) {
		return new JSONObject().put("action", action).put("args", args);
	}

	private static JSONObject node(String name) {
		return call("add_node", new JSONObject().put("name", name).put("states", new JSONArray().put("yes").put("no")));
	}

	private static String day(int fromToday) {
		return LocalDate.now(ZoneOffset.UTC).plusDays(fromToday).toString();
	}

	private static JSONObject words(String network) {
		return new JSONObject().put("network", network).put("title", "Week 3").put("task", "Try evidence.")
				.put("teacher", "Prof. Lima").put("due", day(14)).put("timeZone", "UTC");
	}

	private static HttpResponse<String> give(TestBrowser browser, JSONObject words) throws Exception {
		return browser.script("POST", "/api/homework", words.toString());
	}

	private static JSONArray lists(TestBrowser browser) throws Exception {
		HttpResponse<String> response = browser.send("GET", "/api/homework", null);
		assertEquals(200, response.statusCode(), response.body());
		assertEquals("no-store", response.headers().firstValue("cache-control").orElse(""));
		return new JSONArray(response.body());
	}

	private static String code(HttpResponse<String> response) {
		return response.statusCode() + " " + new JSONObject(response.body()).optString("code");
	}

	private static int kept() {
		return on.getBean(JdbcTemplate.class).queryForObject("SELECT count(*) FROM homework", Integer.class);
	}

	@Test
	void nothingOfHomeworkAnswersWhileItIsOff() throws Exception {
		OFF.provider.deny = false;
		OFF.provider.person = new Person("homework-" + UUID.randomUUID(), "Off", null, null);
		TestBrowser teacher = new TestBrowser();
		teacher.signIn("mock", "/");
		String network = network(teacher);
		String one = "/" + UUID.randomUUID();
		for (String[] ask : List.of(new String[] { "POST", "", words(network).toString() }, new String[] { "GET", "", null },
				new String[] { "PATCH", one, "{\"title\":\"x\"}" }, new String[] { "DELETE", one, null })) {
			HttpResponse<String> answer = teacher.script(ask[0], "/api/homework" + ask[1], ask[2]);
			HttpResponse<String> nothing = teacher.script(ask[0], "/api/nothing-x" + ask[1], ask[2]);
			assertEquals(nothing.statusCode(), answer.statusCode(), ask[0] + " " + answer.body());
			assertFalse(answer.body().contains("Week 3"));
		}
		for (String path : List.of("/open", "/start")) {
			HttpResponse<String> answer = teacher.script("POST", "/api/homework" + path, "{\"code\":\"x\",\"name\":\"Carla\"}");
			assertEquals(teacher.script("POST", "/api/nothing-x" + path, "{}").statusCode(), answer.statusCode(), answer.body());
		}
		assertFalse(teacher.send("GET", "/v3/api-docs", null).body().contains("homework"));
	}

	@Test
	void theOwnerGivesANetworkAsItIsThenAndChangesAndDeletesTheList() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String network = network(teacher);
		edit(teacher, network, new JSONArray().put(node("Before")));
		HttpResponse<String> made = give(teacher, words(network));
		assertEquals(201, made.statusCode(), made.body());
		JSONObject homework = new JSONObject(made.body());
		assertTrue(homework.getString("code").length() > 20);
		assertEquals("Prof. Lima", homework.getString("teacher"));
		assertEquals(day(15) + "T00:00:00Z", homework.getString("endsAt"), "the end of the last day");

		edit(teacher, network, new JSONArray().put(node("After")));
		assertEquals(204, teacher.script("DELETE", "/api/networks/" + network, null).statusCode());
		String content = new String(on.getBean(JdbcTemplate.class).queryForObject("SELECT content FROM homework WHERE code = ?",
				byte[].class, homework.getString("code")));
		assertTrue(content.contains("Before") && !content.contains("After"), content);

		String at = "/api/homework/" + homework.getString("id");
		HttpResponse<String> changed = teacher.script("PATCH", at, "{\"title\":\"Week 4\"}");
		assertEquals(200, changed.statusCode(), changed.body());
		assertEquals("Week 4", lists(teacher).getJSONObject(0).getString("title"));
		assertEquals("Try evidence.", lists(teacher).getJSONObject(0).getString("task"), "what is left out stays");
		assertEquals("400 invalid_arguments", code(teacher.script("PATCH", at, "{\"due\":\"" + day(52) + "\"}")));
		assertEquals("400 invalid_arguments", code(teacher.script("PATCH", at, "{\"due\":\"" + day(-2) + "\"}")));
		assertEquals(200, teacher.script("PATCH", at, "{\"due\":\"" + day(50) + "\"}").statusCode());

		assertEquals(204, teacher.script("DELETE", at, null).statusCode());
		assertEquals(0, lists(teacher).length());
		assertEquals(404, teacher.script("DELETE", at, null).statusCode());
	}

	@Test
	void onlyTheOwnerGivesANetworkAndSeesItsHomework() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String network = network(teacher);
		String id = new JSONObject(give(teacher, words(network)).body()).getString("id");

		TestBrowser other = signedIn("Bia");
		assertEquals("404 unknown_network", code(give(other, words(network))), "as for a network that isn't there");
		assertEquals(0, lists(other).length());
		assertEquals("404 unknown_network", code(other.script("PATCH", "/api/homework/" + id, "{\"title\":\"Mine\"}")));
		assertEquals("404 unknown_network", code(other.script("DELETE", "/api/homework/" + id, null)));
		assertEquals("404 unknown_network", code(other.script("DELETE", "/api/homework/nonsense", null)));

		String link = new JSONObject(teacher.script("POST", "/api/networks/" + network + "/share-links",
				"{\"role\":\"editor\"}").body()).getString("token");
		assertEquals(200, other.script("POST", "/api/share-links/redeem", "{\"token\":\"" + link + "\"}").statusCode());
		assertEquals("403 forbidden_role", code(give(other, words(network))), "an editor is not the owner");

		TestBrowser guest = new TestBrowser(base);
		guest.account();
		assertEquals("401 login_required", code(give(guest, words(network(guest)))));
		assertEquals("401 login_required", code(guest.send("GET", "/api/homework", null)));

		HttpResponse<String> token = teacher.script("POST", "/api/account/tokens",
				"{\"name\":\"t\",\"scopes\":[\"read\",\"write\"],\"expiresInDays\":1}");
		assertEquals(201, token.statusCode(), token.body());
		TestBrowser script = new TestBrowser(base);
		script.headers.put("Authorization", "Bearer " + new JSONObject(token.body()).getString("token"));
		assertEquals("401 login_required", code(script.send("GET", "/api/homework", null)), "tokens are not read here");
		assertEquals(1, lists(teacher).length());
	}

	@Test
	void whatCanBeGivenHasLimits() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String network = network(teacher);
		for (String[] wrong : new String[][] { { "title", " " }, { "title", "x".repeat(81) }, { "task", "x".repeat(1001) },
				{ "teacher", "" }, { "due", "soon" }, { "due", day(51) }, { "due", day(-2) }, { "timeZone", "Mars/Base" } }) {
			assertEquals("400 invalid_arguments", code(give(teacher, words(network).put(wrong[0], wrong[1]))),
					wrong[0] + " " + wrong[1]);
		}

		JSONArray nodes = new JSONArray();
		for (int i = 0; i < 41; i++) {
			nodes.put(node("n" + i));
		}
		String big = network(teacher);
		edit(teacher, big, nodes);
		assertEquals("413 too_large", code(give(teacher, words(big))), "41 nodes");

		JSONArray wide = new JSONArray();
		for (int i = 0; i < 21; i++) {
			wide.put(node("p" + i));
		}
		for (int i = 1; i < 21; i++) {
			wide.put(call("add_edge", new JSONObject().put("from", "p" + i).put("to", "p0")));
		}
		String heavy = network(teacher);
		edit(teacher, heavy, wide);
		assertEquals("413 too_large", code(give(teacher, words(heavy))), "two million cells");

		for (int i = 0; i < 10; i++) {
			assertEquals(201, give(teacher, words(network)).statusCode());
		}
		assertEquals("400 not_allowed", code(give(teacher, words(network))), "the eleventh");
		assertEquals("400 not_allowed", code(give(teacher, words(heavy))), "said before the network is looked at");
		assertEquals(10, lists(teacher).length());
	}

	@Test
	void deletingTheAccountDeletesItsHomework() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		assertEquals(201, give(teacher, words(network(teacher))).statusCode());
		int before = kept();
		assertEquals(204, teacher.script("DELETE", "/api/account", null).statusCode());
		assertEquals(before - 1, kept());
	}

	private static String linkOf(TestBrowser teacher, String network) throws Exception {
		HttpResponse<String> made = give(teacher, words(network));
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("code");
	}

	private static TestBrowser guest() throws Exception {
		TestBrowser guest = new TestBrowser(base);
		guest.account();
		return guest;
	}

	private static JSONObject open(TestBrowser browser, String link) throws Exception {
		HttpResponse<String> answer = browser.script("POST", "/api/homework/open", new JSONObject().put("code", link).toString());
		assertEquals(200, answer.statusCode(), answer.body());
		return new JSONObject(answer.body());
	}

	private static HttpResponse<String> start(TestBrowser browser, String link, String name) throws Exception {
		return browser.script("POST", "/api/homework/start", new JSONObject().put("code", link).put("name", name).toString());
	}

	private static String copy(TestBrowser browser, String link, String name) throws Exception {
		HttpResponse<String> made = start(browser, link, name);
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("network");
	}

	private static String table(TestBrowser browser, String network) throws Exception {
		HttpResponse<String> answer = browser.script("POST", "/api/v1/networks/" + network + "/actions/get_cpt",
				"{\"node\":\"Rain\"}");
		assertEquals(200, answer.statusCode(), answer.body());
		return new JSONObject(answer.body()).getJSONObject("data").toString();
	}

	@Test
	void whoeverHasTheLinkGetsACopyOfTheirOwn() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String network = network(teacher);
		edit(teacher, network, new JSONArray().put(node("Rain")).put(call("set_cpt", new JSONObject().put("node", "Rain")
				.put("rows", new JSONArray().put(new JSONObject().put("given", new JSONObject())
						.put("probabilities", new JSONArray().put(0.2).put(0.8))))
				.put("source", "literature").put("reference", "Lima 2026"))));
		String link = linkOf(teacher, network);

		TestBrowser student = guest();
		assertEquals("open", open(student, link).getString("state"));
		assertEquals("Prof. Lima", open(student, link).getString("teacher"));
		assertEquals(0, open(student, link).getJSONArray("mine").length());
		assertEquals("400 invalid_arguments", code(start(student, link, "  ")));
		assertEquals("400 invalid_arguments", code(start(student, link, "x".repeat(41))));
		assertEquals("404 unknown_network", code(start(student, "nonsense", "Carla")));

		String copy = copy(student, link, " Carla ");
		assertEquals("Carla", open(student, link).getJSONArray("mine").getJSONObject(0).getString("name"));
		assertEquals(200, student.send("GET", "/api/networks/" + copy, null).statusCode());
		assertEquals(404, guest().send("GET", "/api/networks/" + copy, null).statusCode());
		addNode(copy, "Mine");

		// copies don't count towards a guest's three networks
		for (int i = 0; i < 3; i++) {
			network(student);
		}
		assertEquals(401, student.script("POST", "/api/networks", "{\"name\":\"Fourth\"}").statusCode());
		for (int i = 0; i < 4; i++) {
			copy(student, link, "Carla " + i);
		}
		assertEquals("full_here", open(student, link).getString("state"));
		assertEquals("400 not_allowed", code(start(student, link, "Sixth")));

		TestBrowser signed = signedIn("Bia");
		String own = copy(signed, link, "Bia");
		assertEquals(200, signed.send("GET", "/api/networks/" + own, null).statusCode());
		assertEquals(1, open(signed, link).getJSONArray("mine").length());
		String table = table(signed, own);
		assertTrue(table.contains("Lima 2026"), table);
		on.getBean(NetworkService.class).close(own); // read again from the log
		assertEquals(table, table(signed, own), "the sources are still there");
	}

	@Test
	void theCopiesOfARunningHomeworkAreKeptAndTheNamesGoWithTheList() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		String id = lists(teacher).getJSONObject(0).getString("id");
		TestBrowser student = guest();
		String copy = copy(student, link, "Carla");
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		OpLog log = on.getBean(OpLog.class);
		Instant later = Instant.now().plus(Duration.ofDays(1)); // by then nothing was edited since
		assertFalse(log.unchangedSince(Ownership.State.GUEST, later).contains(copy));

		HomeworkCopies copies = on.getBean(HomeworkCopies.class);
		copies.setClock(InstantSource.fixed(Instant.now().plus(Duration.ofDays(20))));
		try {
			assertEquals("ended", open(student, link).getString("state"));
			assertEquals("400 not_allowed", code(start(student, link, "Late")));
		} finally {
			copies.setClock(InstantSource.system());
		}

		assertEquals(204, teacher.script("DELETE", "/api/homework/" + id, null).statusCode());
		assertEquals("404 unknown_network", code(start(student, link, "Carla")));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM homework_copy WHERE network_id = ? AND homework_id IS NULL "
				+ "AND student_name IS NULL AND keep_until < now() + interval '31 days'", Integer.class, copy));
		assertEquals(200, student.send("GET", "/api/networks/" + copy, null).statusCode(), "the copy stays");
		jdbc.update("UPDATE homework_copy SET keep_until = now() - interval '1 second' WHERE network_id = ?", copy);
		assertTrue(log.unchangedSince(Ownership.State.GUEST, later).contains(copy), "then it is a guest's network like any");
	}

	@Test
	void homeworkTakesAtMostItsShare() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		TestBrowser student = guest();
		String copy = copy(student, link, "Carla");
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		OpLog log = on.getBean(OpLog.class);
		List<String> others = new ArrayList<>();
		for (int i = 0; i < on.getBean(Limits.class).networks() / 2; i++) {
			String id = UUID.randomUUID().toString();
			log.create(id, Ownership.ofGuest("someone"));
			jdbc.update("INSERT INTO homework_copy (network_id, started_at, keep_until) VALUES (?, now(), now())", id);
			others.add(id);
		}
		try {
			HttpResponse<String> refused = start(guest(), link, "Davi");
			assertTrue(refused.body().contains("There is no room for another copy right now."), refused.body());
			addNode(copy, "Still"); // the copies there are open and take edits
			network(teacher); // and other networks are still made
		} finally {
			others.forEach(id -> {
				jdbc.update("DELETE FROM homework_copy WHERE network_id = ?", id);
				log.delete(id);
			});
		}
	}

	@Test
	void aCopyOfAGalleryModelKeepsItsSourceAndIsNotTheStudentsOwnCopy() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		HttpResponse<String> model = teacher.script("POST", "/api/networks", "{\"from\":\"asia@1\"}");
		assertEquals(201, model.statusCode(), model.body());
		String link = linkOf(teacher, new JSONObject(model.body()).getString("id"));

		TestBrowser student = signedIn("Bia");
		String copy = copy(student, link, "Bia");
		assertEquals("asia@1",
				new JSONObject(student.send("GET", "/api/networks/" + copy, null).body()).getString("from"));
		HttpResponse<String> own = student.script("POST", "/api/networks", "{\"from\":\"asia@1\"}");
		assertEquals(201, own.statusCode(), "opening the model makes another network: " + own.body());
		assertNotEquals(copy, new JSONObject(own.body()).getString("id"));
	}

	@Test
	void aCopyThatChangesHandsIsNoLongerHomework() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		TestBrowser student = signedIn("Bia");
		String copy = copy(student, link, "Bia");
		signedIn("Caio Entrega");
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		UUID to = jdbc.queryForObject("SELECT id FROM users WHERE display_name = 'Caio Entrega'", UUID.class);
		jdbc.update("INSERT INTO network_members (network_id, user_id, role, added_at) VALUES (?, ?, 'editor', now())", copy,
				to);

		HttpResponse<String> gone = student.script("DELETE", "/api/account",
				new JSONObject().put("handOver", new JSONObject().put(copy, to.toString())).toString());

		assertEquals(204, gone.statusCode(), gone.body());
		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM homework_copy WHERE network_id = ?", Integer.class, copy));
	}

	@Test
	void anAccountsCopyWhoseListIsGoneTakesNoShare() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		OpLog log = on.getBean(OpLog.class);
		signedIn("Dora Mantem");
		UUID dora = jdbc.queryForObject("SELECT id FROM users WHERE display_name = 'Dora Mantem'", UUID.class);
		List<String> kept = new ArrayList<>();
		for (int i = 0; i < on.getBean(Limits.class).networks() / 2; i++) {
			String id = UUID.randomUUID().toString();
			log.create(id, Ownership.ofUser(dora));
			jdbc.update("INSERT INTO homework_copy (network_id, started_at, keep_until) VALUES (?, now(), now())", id);
			kept.add(id);
		}
		try {
			copy(guest(), link, "Davi");
		} finally {
			kept.forEach(id -> {
				jdbc.update("DELETE FROM homework_copy WHERE network_id = ?", id);
				log.delete(id);
			});
		}
	}

	@Test
	void aChangedLastDayMovesHowLongACopyIsKept() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		String id = lists(teacher).getJSONObject(0).getString("id");
		copy(guest(), link, "Edu");
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		String days = "SELECT max(keep_until - h.ends_at) = interval '30 days' FROM homework_copy c "
				+ "JOIN homework h ON h.id = c.homework_id WHERE h.id = ?::uuid";
		assertTrue(jdbc.queryForObject(days, Boolean.class, id));
		assertEquals(200, teacher.script("PATCH", "/api/homework/" + id, "{\"due\":\"" + day(50) + "\"}").statusCode());
		assertTrue(jdbc.queryForObject(days, Boolean.class, id));
	}

	@Test
	void theTypedNameIsNotInTheCopysLog() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		for (TestBrowser student : List.of(guest(), signedIn("Fabi Aluna"))) {
			String copy = copy(student, link, "Zuleica");

			assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM op WHERE network_id = ? AND position('Zuleica' IN "
					+ "author || client_op_id || coalesce(args::text, '') || coalesce(result::text, '')) > 0", Integer.class, copy));
			assertTrue(jdbc.queryForObject("SELECT author FROM op WHERE network_id = ?", String.class, copy)
					.matches("(user|guest):.+"));
		}
	}

	/** A condition for switching homework on (Uber TL on #3892): trouble is answered with the switch, not a rollback. */
	@Test
	void copiesStillOpenTakeEditsAndAreKeptWithTheSwitchOff() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		TestBrowser student = guest();
		String copy = copy(student, link, "Gil");

		TestBrowser later = new TestBrowser(); // the same browser, at the server with the switch off and the same database
		later.cookies.putAll(student.cookies);

		assertEquals(200, later.send("GET", "/api/networks/" + copy, null).statusCode());
		TestSocket socket = ShareLinkTest.open(later,
				"http://localhost:" + OFF.context.getEnvironment().getRequiredProperty("local.server.port"), copy);
		socket.next("ready");
		socket.op("add_node", node("Later").getJSONObject("args").toString());
		socket.next("accepted"); // and it takes the student's edits
		socket.ws.abort();
		assertFalse(OFF.context.getBean(OpLog.class)
				.unchangedSince(Ownership.State.GUEST, Instant.now().plus(Duration.ofDays(8))).contains(copy),
				"the 7-day rule leaves it");
	}

	@Test
	void theTeacherMayAnalyseACopyAsItIsNowAndNothingElse() throws Exception {
		TestBrowser teacher = signedIn("Olga Professora");
		String link = linkOf(teacher, network(teacher));
		TestBrowser student = guest();
		String copy = copy(student, link, "Nina");
		addNode(copy, "Work");
		String actions = "/api/v1/networks/" + copy + "/actions/";

		HttpResponse<String> asked = teacher.script("POST", actions + "query", "{}");
		assertEquals(200, asked.statusCode(), asked.body());
		assertEquals(200, teacher.send("GET", actions + "query?args=%7B%7D", null).statusCode());
		assertEquals("404 unknown_network", code(teacher.script("POST", actions + "query?version=0", "{}")),
				"past states are not for looking");
		assertEquals("404 unknown_network", code(teacher.script("POST", actions + "add_node",
				node("Hers").getJSONObject("args").toString())));
		assertEquals("404 unknown_network", code(signedIn("Paulo Outro").script("POST", actions + "query", "{}")));
	}

	@Test
	void theTeacherSeesACopyAsItIsNowAndCanDoNothingElseWithIt() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		String list = lists(teacher).getJSONObject(0).getString("id");
		TestBrowser student = guest();
		String copy = copy(student, link, "Hugo");
		addNode(copy, "Mine");
		String at = "/api/networks/" + copy;

		HttpResponse<String> seen = teacher.send("GET", at, null);
		assertEquals(200, seen.statusCode(), seen.body());
		assertTrue(seen.body().contains("Mine"), "as it is now");

		// no export, no earlier version, no change, no delete
		assertEquals("404 unknown_network", code(teacher.send("GET", at + "/export?format=net", null)));
		assertEquals("404 unknown_network", code(teacher.send("GET", at + "?version=1", null)));
		assertEquals("404 unknown_network", code(teacher.script("PATCH", at, "{\"name\":\"Ours\"}")));
		assertEquals("404 unknown_network", code(teacher.script("DELETE", at, null)));
		// nobody else
		assertEquals("404 unknown_network", code(signedIn("Iva").send("GET", at, null)));
		assertEquals("404 unknown_network", code(guest().send("GET", at, null)));

		assertEquals(204, teacher.script("DELETE", "/api/homework/" + list, null).statusCode());
		assertEquals("404 unknown_network", code(teacher.send("GET", at, null)), "the right ends with the list");
		assertEquals(200, student.send("GET", at, null).statusCode());
	}

	@Test
	void theTeacherWatchesACopyLiveAndIsToldNothingAboutTheStudent() throws Exception {
		TestBrowser teacher = signedIn("Ana");
		String link = linkOf(teacher, network(teacher));
		String list = lists(teacher).getJSONObject(0).getString("id");
		TestBrowser student = guest();
		String copy = copy(student, link, "Ines");

		TestSocket watching = ShareLinkTest.open(teacher, base, copy);
		JSONObject ready = watching.next("ready");
		assertTrue(ready.getBoolean("teacher"));
		assertEquals("viewer", ready.getJSONObject("shared").getString("role"));
		assertFalse(ready.getJSONObject("shared").has("by"), ready.toString());
		assertFalse(ready.has("guest"), "not whether the student has an account");

		TestSocket own = ShareLinkTest.open(student, base, copy);
		own.next("ready");
		own.op("add_node", node("Live").getJSONObject("args").toString());
		own.next("accepted");
		JSONObject seen = watching.next("op");
		assertEquals("student", seen.getString("author"), seen.toString());

		watching.op("query", "{}");
		watching.next("accepted");
		addNode(copy, "Later");
		watching.next("op");
		// past edits would carry the real author: a teacher who comes back gets the network as it is now
		TestSocket back = ShareLinkTest.open(teacher, base, copy + "?since=1");
		JSONObject first = back.next(message -> !"beliefs".equals(message.getString("type")));
		assertEquals("state", first.getString("type"), first.toString());
		JSONObject second = back.next(message -> !"beliefs".equals(message.getString("type")));
		assertEquals("ready", second.getString("type"), second.toString());

		watching.op("add_node", node("Hers").getJSONObject("args").toString());
		JSONObject refused = watching.next("rejected");
		assertEquals("forbidden_role", refused.getJSONObject("error").getString("code"), refused.toString());

		assertEquals(204, teacher.script("DELETE", "/api/homework/" + list, null).statusCode());
		assertEquals(4403, watching.closed.get(20, TimeUnit.SECONDS), "the right ends with the list, at once");
		assertFalse(own.closed.isDone());
	}

	@Test
	void theTeachersRightIsNotTheirTokensAndEndsWithAHandOverAndWithTheirAccount() throws Exception {
		TestBrowser teacher = signedIn("Jonas Professor");
		String link = linkOf(teacher, network(teacher));
		JdbcTemplate jdbc = on.getBean(JdbcTemplate.class);
		TestBrowser student = signedIn("Lia Aluna");
		String first = copy(student, link, "Lia");
		String second = copy(student, link, "Lia");
		String at = "/api/networks/" + first;
		assertEquals(200, teacher.send("GET", at, null).statusCode());

		HttpResponse<String> made = teacher.script("POST", "/api/account/tokens",
				"{\"name\":\"mine\",\"expiresInDays\":1,\"scopes\":[\"read\"]}");
		assertEquals(201, made.statusCode(), made.body());
		TestBrowser script = new TestBrowser(base);
		script.headers.put("Authorization", "Bearer " + new JSONObject(made.body()).getString("token"));
		assertEquals("404 unknown_network", code(script.send("GET", "/api/v1/networks/" + first, null)));

		signedIn("Mara Nova");
		UUID to = jdbc.queryForObject("SELECT id FROM users WHERE display_name = 'Mara Nova'", UUID.class);
		jdbc.update("INSERT INTO network_members (network_id, user_id, role, added_at) VALUES (?, ?, 'editor', now())", first,
				to);
		HttpResponse<String> gone = student.script("DELETE", "/api/account", new JSONObject()
				.put("handOver", new JSONObject().put(first, to.toString())).put("delete", new JSONArray()).toString());
		assertEquals(204, gone.statusCode(), gone.body());
		assertEquals("404 unknown_network", code(teacher.send("GET", at, null)), "handed over, so no longer homework");

		assertEquals(204, teacher.script("DELETE", "/api/account", "{}").statusCode());
		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM homework_copy c JOIN homework h ON h.id = c.homework_id "
				+ "WHERE c.network_id = ?", Integer.class, second));
	}
}
