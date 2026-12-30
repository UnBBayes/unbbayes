package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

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
				OFF.arguments("--spring.profiles.active=postgres", "--unbbayes.web.homework.enabled=true"));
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
}
