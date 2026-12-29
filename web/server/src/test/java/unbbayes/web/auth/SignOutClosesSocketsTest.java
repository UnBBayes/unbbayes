package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.network.NetworkService;

/** Signing out closes the editors that sign-in opened (#1349), over real HTTP and WebSockets. Needs Docker. */
class SignOutClosesSocketsTest {

	private static final SignInServer SERVER = SignInServer.get();

	private final HttpClient http = HttpClient.newHttpClient();
	private final NetworkService networks = SERVER.context.getBean(NetworkService.class);

	private static TestBrowser signIn(String subject) throws Exception {
		SERVER.provider.deny = false;
		SERVER.provider.person = new Person(subject, "Ana", null, null);
		TestBrowser browser = new TestBrowser();
		browser.signIn("mock", "/");
		assertTrue(browser.account().getBoolean("signedIn"));
		return browser;
	}

	private static String create(TestBrowser browser) throws Exception {
		var made = browser.script("POST", "/api/v1/networks", "{\"name\":\"Mine\"}");
		assertEquals(201, made.statusCode(), made.body());
		return new JSONObject(made.body()).getString("id");
	}

	private TestSocket open(TestBrowser browser, String id) throws Exception {
		TestSocket socket = new TestSocket();
		var builder = http.newWebSocketBuilder().header("Origin", "http://localhost");
		browser.headers.forEach(builder::header);
		if (!browser.cookies.isEmpty()) {
			builder.header("Cookie", browser.cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
					.collect(Collectors.joining("; ")));
		}
		socket.ws = builder.buildAsync(URI.create(SERVER.base.replace("http", "ws") + "/ws/networks/" + id), socket).join();
		socket.next("ready");
		return socket;
	}

	private static int closed(TestSocket socket) throws Exception {
		return socket.closed.get(20, TimeUnit.SECONDS);
	}

	/** The socket still answers, so it was not closed. */
	private static void assertStillOpen(TestSocket socket) throws Exception {
		socket.op("describe_network", "{}");
		socket.next("accepted");
		assertFalse(socket.closed.isDone());
	}

	@Test
	void signingOutClosesThisBrowsersEditorsAndNoOthers() throws Exception {
		String ana = "sockets-" + UUID.randomUUID();
		TestBrowser laptop = signIn(ana);
		TestBrowser phone = signIn(ana);
		TestBrowser bia = signIn("sockets-" + UUID.randomUUID());
		String id = create(laptop);
		String legacy = networks.create();
		TestSocket first = open(laptop, id);
		TestSocket second = open(laptop, legacy);
		TestSocket onPhone = open(phone, id);
		TestSocket others = open(bia, create(bia));
		TestSocket anonymous = open(new TestBrowser(), legacy);

		assertEquals(204, laptop.send("POST", "/auth/logout", "_csrf=" + laptop.cookies.get(SecurityConfig.CSRF_COOKIE))
				.statusCode());

		assertEquals(4401, closed(first));
		assertEquals(4401, closed(second), "also on a network that needs no sign-in");
		assertStillOpen(onPhone);
		assertStillOpen(others);
		assertFalse(anonymous.closed.isDone());

		TestSocket phoneToo = open(phone, legacy);
		assertEquals(204, phone.script("POST", "/api/account/sign-out-everywhere", null).statusCode());
		assertEquals(4401, closed(onPhone));
		assertEquals(4401, closed(phoneToo));
		assertStillOpen(others);
		others.ws.abort();
		anonymous.ws.abort();
	}

	/** A page's id is in an address, so somebody else may know it (#3809). */
	@Test
	void aPageIdTakesNoPlaceFromSomebodyElse() throws Exception {
		String page = "?page=" + UUID.randomUUID();
		String legacy = networks.create();
		TestBrowser ana = signIn("sockets-" + UUID.randomUUID());
		TestSocket first = open(ana, legacy + page);
		TestSocket others = open(signIn("sockets-" + UUID.randomUUID()), legacy + page);
		assertAnswers(first);
		TestSocket again = open(ana, legacy + page);
		assertEquals(1000, closed(first));
		assertAnswers(others);
		others.ws.abort();
		again.ws.abort();
	}

	/** As {@link #assertStillOpen}, also on a network with nothing in it. */
	private static void assertAnswers(TestSocket socket) throws Exception {
		socket.ws.sendText("{\"type\":\"logged\",\"clientOpId\":\"q\",\"ids\":[]}", true).join();
		socket.next("accepted");
		assertFalse(socket.closed.isDone());
	}

	@Test
	void signingOutEverywhereReachesTheOtherBrowsers() throws Exception {
		String ana = "sockets-" + UUID.randomUUID();
		TestBrowser laptop = signIn(ana);
		TestBrowser phone = signIn(ana);
		TestSocket onPhone = open(phone, create(phone));
		assertEquals(204, laptop.script("POST", "/api/account/sign-out-everywhere", null).statusCode());
		assertEquals(4401, closed(onPhone));
	}

	@Test
	void aSessionIsLiveUntilItIdlesOutOrGetsTooOld() throws Exception {
		LiveSessions live = SERVER.context.getBean(LiveSessions.class);
		JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);
		TestBrowser browser = signIn("sockets-" + UUID.randomUUID());
		String session = jdbc.queryForObject("select session_id from spring_session order by creation_time desc limit 1",
				String.class);
		assertTrue(live.isSignedIn(session));
		assertFalse(live.isSignedIn(UUID.randomUUID().toString()));
		jdbc.update("update spring_session set last_access_time = 0, expiry_time = 1 where session_id = ?", session);
		assertFalse(live.isSignedIn(session));
		assertFalse(browser.account().getBoolean("signedIn"));
	}
}
