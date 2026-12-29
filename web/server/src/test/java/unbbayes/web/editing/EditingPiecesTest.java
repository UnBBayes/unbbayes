package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;

/** Long messages in pieces, over a real connection (#3809). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.beliefs-debounce-ms=20", "unbbayes.web.ws-buffer-size-limit=40000",
				"unbbayes.web.ws-confirm-limit-ms=2000", "unbbayes.web.ws-ping-ms=300",
				"unbbayes.web.limits.edits-per-second=1", "unbbayes.web.limits.edit-burst=5" })
class EditingPiecesTest {

	@Autowired
	private Environment environment;
	@Autowired
	private NetworkService service;
	private final List<Page> pages = new ArrayList<>();

	/** A page that takes pieces and confirms them, unless told not to. Pongs go back by themselves, as in a browser. */
	private static final class Page implements WebSocket.Listener {
		final LinkedBlockingQueue<JSONObject> inbox = new LinkedBlockingQueue<>();
		final CompletableFuture<Integer> closed = new CompletableFuture<>();
		private final StringBuilder frames = new StringBuilder();
		private final StringBuilder whole = new StringBuilder();
		private final boolean confirms;
		/** How long it takes to read a piece. */
		volatile long millisPerPiece;
		volatile int pieces;
		WebSocket socket;

		Page(boolean confirms) {
			this.confirms = confirms;
		}

		@Override
		public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
			frames.append(data);
			CompletionStage<?> ret = null;
			if (last) {
				String text = frames.toString();
				frames.setLength(0);
				if (text.charAt(0) == Outbox.MORE || text.charAt(0) == Outbox.LAST) {
					pieces++;
					whole.append(text, 1, text.length());
					try {
						Thread.sleep(millisPerPiece);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					if (confirms) {
						ret = webSocket.sendText("{\"type\":\"piece\"}", true);
					}
					if (text.charAt(0) == Outbox.LAST) {
						inbox.add(new JSONObject(whole.toString()));
						whole.setLength(0);
					}
				} else {
					inbox.add(new JSONObject(text));
				}
			}
			if (ret == null) {
				webSocket.request(1);
				return null;
			}
			return ret.thenRun(() -> webSocket.request(1));
		}

		@Override
		public CompletionStage<?> onClose(WebSocket webSocket, int code, String reason) {
			closed.complete(code);
			return null;
		}

		JSONObject next(String type) throws InterruptedException {
			while (true) {
				JSONObject message = inbox.poll(20, TimeUnit.SECONDS);
				assertTrue(message != null, "no " + type);
				if (type.equals(message.getString("type"))) {
					return message;
				}
			}
		}
	}

	@AfterEach
	void leave() {
		pages.forEach(page -> page.socket.abort());
	}

	private Page join(String id, long since, boolean confirms) throws Exception {
		return join(id, since, confirms, 0);
	}

	private Page join(String id, long since, boolean confirms, long millisPerPiece) throws Exception {
		Page page = new Page(confirms);
		page.millisPerPiece = millisPerPiece;
		page.socket = HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(URI.create("ws://localhost:"
				+ environment.getRequiredProperty("local.server.port") + "/ws/networks/" + id + "?pieces=1&since=" + since), page)
				.get(30, TimeUnit.SECONDS);
		pages.add(page);
		return page;
	}

	private void edit(String id, String action, JSONObject args) throws Exception {
		assertTrue(service.submit(id, new Op("setup", "s" + System.nanoTime(), service.version(id), action, args))
				.get(30, TimeUnit.SECONDS).isAccepted());
	}

	private void addNode(String id, String name, int description) throws Exception {
		edit(id, "add_node", new JSONObject().put("name", name).put("states", new JSONArray().put("y").put("n"))
				.put("description", "ç€😀".repeat(description)));
	}

	/** A network of about 1.6 MB, so 25 pieces: more than the page may leave unconfirmed. */
	private String large() throws Exception {
		String id = service.create();
		edit(id, "new_network", new JSONObject().put("name", "Large"));
		for (int i = 0; i < 9; i++) {
			addNode(id, "N" + i, 20_000);
		}
		return id;
	}

	@Test
	void aLargeNetworkArrivesInPiecesAndTheirConfirmationsAreNotEdits() throws Exception {
		String id = large();
		Page page = join(id, 0, true);
		JSONObject state = page.next("state");
		assertEquals(9, state.getJSONArray("nodes").length());
		assertEquals("ç€😀".repeat(20_000), state.getJSONArray("nodes").getJSONObject(4).getString("description"));
		assertTrue(page.pieces > 2 * Outbox.UNDER_WAY, "only " + page.pieces + " pieces");
		page.next("ready");
		// more confirmations than edits are allowed in that time, and yet the next edit goes through
		page.socket.sendText(new JSONObject().put("type", "op").put("clientOpId", "mine").put("action", "move_node")
				.put("args", new JSONObject().put("name", "N1").put("x", 1).put("y", 2)).toString(), true).join();
		assertEquals("mine", page.next("accepted").getString("clientOpId"));
		assertFalse(page.closed.isDone());
	}

	/** Loading takes longer than the 2 seconds in which one piece must be confirmed, and somebody else goes on editing. */
	@Test
	void aSlowPageOpensAtTheFirstAttemptAndHasTheEditsMadeMeanwhile() throws Exception {
		String id = large();
		long start = service.version(id);
		Page page = join(id, 0, true, 150);
		for (int i = 0; i < 5; i++) {
			Thread.sleep(200);
			edit(id, "move_node", new JSONObject().put("name", "N1").put("x", i).put("y", 7));
		}
		assertTrue(page.inbox.isEmpty(), "it was still loading");
		assertEquals(start, page.next("state").getLong("version"));
		assertEquals(start, page.next("ready").getLong("version"));
		for (int i = 1; i <= 5; i++) {
			assertEquals(start + i, page.next("op").getLong("version"));
		}
		assertFalse(page.closed.isDone());
	}

	/** The text of the network is shared by everybody at one version, so an edit must make a new one. */
	@Test
	void whoeverOpensItAfterAnEditSeesTheEdit() throws Exception {
		String id = large();
		String first = join(id, 0, true).next("state").toString();
		assertEquals(first, join(id, 0, true).next("state").toString());
		Page loading = join(id, 0, true, 200); // it keeps the text of the network as it is before the edit
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (loading.pieces == 0 && System.nanoTime() < deadline) {
			Thread.sleep(5);
		}
		edit(id, "move_node", new JSONObject().put("name", "N1").put("x", 123).put("y", 7));
		JSONObject later = join(id, 0, true).next("state");
		assertEquals(service.version(id), later.getLong("version"));
		assertEquals(123, later.getJSONArray("nodes").getJSONObject(1).getInt("x"));
		assertTrue(loading.inbox.isEmpty(), "it was still loading");
	}

	@Test
	void aPageThatAnswersPingsButConfirmsNothingIsDisconnected() throws Exception {
		String id = large();
		Page page = join(id, 0, false);
		assertEquals(4500, page.closed.get(20, TimeUnit.SECONDS));
		assertEquals(Outbox.UNDER_WAY, page.pieces);
	}

	/** Otherwise a slow page would be sent the same edits again and again, and disconnected each time. */
	@Test
	void whoeverMissedTooManyEditsGetsTheNetworkInstead() throws Exception {
		String id = service.create();
		edit(id, "new_network", new JSONObject().put("name", "Busy"));
		addNode(id, "Rain", 1);
		long seen = service.version(id);
		addNode(id, "Few", 100);
		Page few = join(id, seen, true);
		assertEquals(seen + 1, few.next("op").getLong("version"));
		for (int i = 0; i < 5; i++) {
			addNode(id, "Many" + i, 2_000); // 40,000 characters in all, and 20,000 are allowed here
		}
		Page many = join(id, seen, true);
		assertEquals("state", many.inbox.poll(20, TimeUnit.SECONDS).getString("type"));
		assertEquals(service.version(id), many.next("ready").getLong("version"));
	}
}
