package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import unbbayes.web.network.NetworkService;

/** A page whose connection went silent takes over its own place, and small messages say that a connection works (#3809). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.trust-proxy=true", "unbbayes.web.limits.connections-per-address=3",
				"unbbayes.web.limits.connections=5", "unbbayes.web.ws-ping-ms=200" })
class EditingHangsTest {
	private static final String SCHOOL = "203.0.113.1";
	private static final String HOME = "203.0.113.2";

	@Autowired
	private Environment environment;
	@Autowired
	private NetworkService service;
	@Autowired
	private EditingHandler handler;
	private final List<WebSocket> sockets = new ArrayList<>();

	@AfterEach
	void leave() throws Exception {
		sockets.forEach(WebSocket::abort);
		waitForOpen(0);
	}

	private static String page(int n) {
		return "00000000-0000-4000-8000-00000000000" + n;
	}

	private EditingHandlerTest.Client join(String address, String id, String page) throws Exception {
		EditingHandlerTest.Client client = new EditingHandlerTest.Client();
		client.socket = HttpClient.newHttpClient().newWebSocketBuilder().header("X-Forwarded-For", address)
				.buildAsync(URI.create("ws://localhost:" + environment.getRequiredProperty("local.server.port") + "/ws/networks/" + id
						+ "?author=ana" + (page == null ? "" : "&page=" + page)), client)
				.get(30, TimeUnit.SECONDS);
		sockets.add(client.socket);
		return client;
	}

	private static int code(EditingHandlerTest.Client client) throws Exception {
		return client.closed.get(30, TimeUnit.SECONDS);
	}

	private int open() {
		return ((Set<?>) ReflectionTestUtils.getField(handler, "sockets")).size();
	}

	private void waitForOpen(int count) throws Exception {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
		while (open() != count) {
			assertTrue(System.nanoTime() < end, open() + " open, not " + count);
			Thread.sleep(20);
		}
	}

	private static JSONObject newNetwork(String clientOpId) {
		return new JSONObject().put("type", "op").put("clientOpId", clientOpId).put("baseVersion", 0).put("action", "new_network")
				.put("args", new JSONObject().put("name", clientOpId));
	}

	@Test
	void aFullClassComesBackIntoItsOwnPlacesAndNobodyElseGetsOne() throws Exception {
		String id = service.create();
		List<EditingHandlerTest.Client> before = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			before.add(join(SCHOOL, id, page(i)));
			before.get(i).next("ready");
		}
		assertEquals(EditingHandler.TOO_MANY_HERE, code(join(SCHOOL, id, page(3))), "one more waits");
		for (int i = 0; i < 3; i++) { // the old connections are still open: nothing told the server that they are dead
			join(SCHOOL, id, page(i)).next("ready");
			assertEquals(1000, code(before.get(i)));
			assertEquals(EditingHandler.TOO_MANY_HERE, code(join(SCHOOL, id, page(3))));
		}
		waitForOpen(3);
	}

	@Test
	void aPlaceIsOnlyForTheSamePageAndNetwork() throws Exception {
		String id = service.create();
		EditingHandlerTest.Client original = join(SCHOOL, id, page(1));
		original.next("ready");
		join(SCHOOL, id, page(2)).next("ready"); // a duplicated tab has an id of its own
		join(SCHOOL, service.create(), page(1)).next("ready");
		assertFalse(original.closed.isDone());
		assertEquals(EditingHandler.TOO_MANY_HERE, code(join(SCHOOL, id, null)));
		assertEquals(EditingHandler.TOO_MANY_HERE, code(join(SCHOOL, id, "short")), "that is no page's id");
	}

	/** Its place counts for the new address, which has a limit too. */
	@Test
	void aPageCanComeBackFromAnotherAddressWithRoom() throws Exception {
		String id = service.create();
		EditingHandlerTest.Client moved = join(SCHOOL, id, page(1));
		moved.next("ready");
		join(SCHOOL, id, page(2)).next("ready");
		join(SCHOOL, id, page(3)).next("ready");
		join(HOME, id, page(1)).next("ready");
		assertEquals(1000, code(moved));
		EditingHandlerTest.Client next = join(SCHOOL, id, page(4));
		next.next("ready"); // the place at school is free
		assertEquals(EditingHandler.TOO_MANY_HERE, code(join(SCHOOL, id, page(1))), "the school is full");
		waitForOpen(4);
	}

	@Test
	void anEditOnTheOldConnectionIsNotMade() throws Exception {
		String id = service.create();
		join(SCHOOL, id, page(1)).next("ready");
		WebSocketSession old = (WebSocketSession) ((Set<?>) ReflectionTestUtils.getField(handler, "sockets")).iterator().next();
		EditingHandlerTest.Client now = join(SCHOOL, id, page(1));
		now.next("ready");
		handler.handleMessage(old, new TextMessage(newNetwork("late").toString())); // it was still on its way
		now.send(newNetwork("again"));
		assertEquals(1, now.next("accepted").getLong("version"));
		assertEquals("again", service.opsAfter(id, 0).get(0).clientOpId());
		assertEquals(1, service.version(id));
	}

	@Test
	void theFirstMessageSaysThatItWorksAndMoreFollowOnlyForAPageWithAnId() throws Exception {
		String id = service.create();
		EditingHandlerTest.Client page = join(SCHOOL, id, page(1));
		EditingHandlerTest.Client older = join(SCHOOL, id, null);
		assertEquals("alive", page.inbox.poll(20, TimeUnit.SECONDS).getString("type"));
		assertTrue(page.next("ready").getBoolean("alive"));
		assertFalse(older.next("ready").has("alive"));
		for (int i = 0; i < 3; i++) {
			page.next("alive");
		}
		assertTrue(older.seen.stream().noneMatch(m -> "alive".equals(m.getString("type"))));
		assertTrue(older.inbox.stream().noneMatch(m -> "alive".equals(m.getString("type"))));
	}

	/** The timer that also asks the database hangs with it. */
	@Test
	void theSmallMessagesGoOnWhileTheDatabaseHangs() throws Exception {
		String id = service.create();
		EditingHandlerTest.Client page = join(SCHOOL, id, page(1));
		page.next("ready");
		CountDownLatch back = new CountDownLatch(1);
		((ExecutorService) ReflectionTestUtils.getField(handler, "scheduler")).submit(() -> back.await(30, TimeUnit.SECONDS));
		try {
			page.inbox.clear();
			for (int i = 0; i < 6; i++) { // longer than the three rounds after which a silent client is closed
				page.next("alive");
			}
			assertFalse(page.closed.isDone());
		} finally {
			back.countDown();
		}
	}
}
