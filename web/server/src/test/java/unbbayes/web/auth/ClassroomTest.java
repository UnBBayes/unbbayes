package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import unbbayes.web.WebServerApplication;
import unbbayes.web.editing.EditingHandler;

/**
 * A class behind one address (#3592): everybody gets a working editor, whether they are guests, came by a share link or
 * have accounts, and neither one person nor one address can take the whole server. Needs Docker, for PostgreSQL.
 */
class ClassroomTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final HttpClient HTTP = HttpClient.newHttpClient();
	private static final int CLASS = 30;
	private static final int PER_PERSON = 10;
	private static final int PER_ADDRESS = 35;
	private static final int PING_MILLIS = 1000;

	/** The same database served with a quick heartbeat and room for one class. */
	private static ConfigurableApplicationContext school;
	private static String base;

	private final List<TestSocket> sockets = new ArrayList<>();

	@BeforeAll
	static void open() {
		school = new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres")
				.run(SERVER.arguments("--unbbayes.web.limits.connections-per-address=" + PER_ADDRESS,
						"--unbbayes.web.ws-ping-ms=" + PING_MILLIS));
		base = "http://localhost:" + school.getEnvironment().getRequiredProperty("local.server.port");
	}

	@AfterAll
	static void close() {
		school.close();
	}

	@AfterEach
	void leave() {
		sockets.forEach(socket -> socket.ws.abort());
	}

	/** Opens an editor from this address, whatever address made the network. */
	private TestSocket edit(TestBrowser browser, String address, String id) {
		browser.headers.put("X-Forwarded-For", address);
		TestSocket socket = ShareLinkTest.open(browser, base, id);
		sockets.add(socket);
		return socket;
	}

	/** Opens an editor as soon as there is room, and fails if there is none in 20 seconds. */
	private TestSocket editWhenFree(TestBrowser browser, String address, String id) throws Exception {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
		while (true) {
			TestSocket socket = edit(browser, address, id);
			while (!socket.closed.isDone() && System.nanoTime() < end) {
				JSONObject message = socket.messages.poll(50, TimeUnit.MILLISECONDS);
				if (message != null && "ready".equals(message.getString("type"))) {
					return socket;
				}
			}
			assertTrue(System.nanoTime() < end, "still no room");
			Thread.sleep(100);
		}
	}

	private static int code(TestSocket socket) throws Exception {
		return socket.closed.get(20, TimeUnit.SECONDS);
	}

	@Test
	void everyGuestOfAClassEditsAtTheSameTimeAndTheAddressHasALimit() throws Exception {
		String address = "203.0.113.1";
		List<TestSocket> theirs = new ArrayList<>();
		TestBrowser guest = null;
		String id = null;
		for (int i = 0; i < CLASS; i++) {
			guest = ShareLinkTest.visitor();
			id = ShareLinkTest.create(guest);
			TestSocket socket = edit(guest, address, id);
			socket.next("ready");
			theirs.add(socket);
		}
		// nine edits each at once are 270 from one address
		for (TestSocket socket : theirs) {
			for (int i = 0; i < 9; i++) {
				socket.op("add_node", "{\"name\":\"N" + i + "\",\"states\":[\"x\",\"y\"]}");
			}
		}
		for (TestSocket socket : theirs) {
			for (int i = 0; i < 9; i++) {
				assertEquals("accepted", socket.next(m -> m.has("clientOpId") && !"op".equals(m.getString("type"))).getString("type"));
			}
		}

		for (int i = CLASS; i < PER_ADDRESS; i++) {
			edit(guest, address, id).next("ready");
		}
		TestBrowser ana = ShareLinkTest.signedIn("Ana");
		String anas = ShareLinkTest.create(ana);
		assertEquals(EditingHandler.TOO_MANY_HERE, code(edit(ana, address, anas)), "an account counts for the address too");
		edit(ana, "203.0.113.2", anas).next("ready");
		theirs.getFirst().ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
		editWhenFree(ana, address, anas);
	}

	@Test
	void aClassThatOpensOneShareLinkIsCountedByPersonNotByLink() throws Exception {
		String address = "203.0.113.3";
		TestBrowser teacher = ShareLinkTest.signedIn("Teacher");
		String id = ShareLinkTest.create(teacher);
		JSONObject link = ShareLinkTest.share(teacher, id, "editor", null);
		TestBrowser student = null;
		for (int i = 0; i < PER_PERSON + 1; i++) {
			student = ShareLinkTest.visitor();
			assertEquals(200, ShareLinkTest.redeem(student, link).statusCode());
			assertEquals("editor", edit(student, address, id).next("ready").getJSONObject("shared").getString("role"));
		}
		for (int i = 1; i < PER_PERSON; i++) {
			edit(student, address, id).next("ready");
		}
		assertEquals(EditingHandler.TOO_MANY_OF_YOURS, code(edit(student, address, id)));
	}

	/** What a class does first. Two networks each are the 60 an address may make in a row; then 10 a minute. */
	@Test
	void everyGuestOfAClassMakesANetworkAtTheSameTime() throws Exception {
		String address = "203.0.113.5";
		TestBrowser guest = null;
		for (int i = 0; i < CLASS; i++) {
			guest = ShareLinkTest.visitor();
			guest.headers.put("X-Forwarded-For", address);
			ShareLinkTest.create(guest);
			ShareLinkTest.create(guest);
		}
		// one more fits every 6 seconds, so a slow run may have let some in
		HttpResponse<String> last = null;
		for (int i = 0; i < 10 && (last == null || last.statusCode() != 429); i++) {
			TestBrowser late = ShareLinkTest.visitor();
			late.headers.put("X-Forwarded-For", address);
			last = late.script("POST", "/api/networks", "{}");
		}
		assertEquals(429, last.statusCode(), last.body());
		assertTrue(last.body().contains("from this address"), last.body());
		int wait = Integer.parseInt(last.headers().firstValue("retry-after").orElseThrow());
		assertTrue(wait >= 1 && wait <= 6, "10 a minute, got " + wait);

		// an account has its own rate, also from there
		TestBrowser ana = ShareLinkTest.signedIn("Ana");
		ana.headers.put("X-Forwarded-For", address);
		ShareLinkTest.create(ana);
	}

	@Test
	void aClassWithAccountsEditsFromOneAddress() throws Exception {
		for (int i = 0; i < CLASS; i++) {
			TestBrowser student = ShareLinkTest.signedIn("Student " + i);
			TestSocket socket = edit(student, "203.0.113.4", ShareLinkTest.create(student));
			socket.next("ready");
			socket.op("add_node", "{\"name\":\"Rain\",\"states\":[\"x\",\"y\"]}");
			socket.next("accepted");
		}
	}

	@Test
	void anAccountHasItsPlacesWhereverItIs() throws Exception {
		TestBrowser ana = ShareLinkTest.signedIn("Ana");
		String id = ShareLinkTest.create(ana);
		for (int i = 0; i < PER_PERSON; i++) {
			edit(ana, "203.0.113." + (10 + i), id).next("ready");
		}
		assertEquals(EditingHandler.TOO_MANY_OF_YOURS, code(edit(ana, "203.0.113.30", id)));
	}

	/** A browser that went away without a goodbye: it reads nothing, so it answers no ping. */
	private static final class Gone implements WebSocket.Listener {
		@Override
		public void onOpen(WebSocket socket) {
			// asks for no message
		}
	}

	@Test
	void whoGoesWithoutAGoodbyeFreesTheirPlaceAndWhoIsOnlyQuietKeepsIt() throws Exception {
		TestBrowser ana = ShareLinkTest.signedIn("Ana");
		String id = ShareLinkTest.create(ana);
		String address = "203.0.113.40";
		TestSocket quiet = edit(ana, address, id);
		quiet.next("ready");
		String cookies = ana.cookies.entrySet().stream().map(Map.Entry::toString).collect(Collectors.joining("; "));
		List<WebSocket> gone = new ArrayList<>();
		for (int i = 1; i < PER_PERSON; i++) {
			gone.add(HTTP.newWebSocketBuilder().header("Origin", "http://localhost").header("X-Forwarded-For", address)
					.header("Cookie", cookies).buildAsync(URI.create(base.replace("http", "ws") + "/ws/networks/" + id), new Gone())
					.join());
		}
		assertEquals(EditingHandler.TOO_MANY_OF_YOURS, code(edit(ana, address, id)));
		editWhenFree(ana, address, id);
		// longer than a silent client may stay
		Thread.sleep(4 * PING_MILLIS);
		assertFalse(quiet.closed.isDone(), "a browser answers the pings by itself");
		quiet.op("add_node", "{\"name\":\"Rain\",\"states\":[\"x\",\"y\"]}");
		quiet.next("accepted");
		gone.forEach(WebSocket::abort);
	}
}
