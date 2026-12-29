package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/** The WebSocket editing protocol with real clients (#755). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		// a long send limit: a stuck client must be cut off by its queue size, not by a timeout
		properties = { "unbbayes.web.beliefs-debounce-ms=20", "unbbayes.web.ws-send-time-limit-ms=120000",
				"unbbayes.web.limits.edits-per-second=100000", "unbbayes.web.limits.edit-burst=100000" })
class EditingHandlerTest {

	@Autowired
	private Environment environment;
	@Autowired
	private NetworkService service;

	private final List<Client> clients = new ArrayList<>();

	@AfterEach
	void closeClients() {
		for (Client client : clients) {
			client.socket.abort();
		}
	}

	/** A WebSocket client that keeps every message it gets, in order. */
	static final class Client implements WebSocket.Listener {
		final LinkedBlockingQueue<JSONObject> inbox = new LinkedBlockingQueue<>();
		/** Every message taken from the inbox so far. */
		final List<JSONObject> seen = new ArrayList<>();
		final CompletableFuture<Integer> closed = new CompletableFuture<>();
		private final StringBuilder partial = new StringBuilder();
		WebSocket socket;

		@Override
		public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
			partial.append(data);
			if (last) {
				inbox.add(new JSONObject(partial.toString()));
				partial.setLength(0);
			}
			webSocket.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
			closed.complete(statusCode);
			return null;
		}

		void send(JSONObject message) {
			socket.sendText(message.toString(), true).join();
		}

		/** The next message of this type, skipping (but keeping in {@link #seen}) the others. */
		JSONObject next(String type) throws InterruptedException {
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
			while (System.nanoTime() < deadline) {
				JSONObject message = inbox.poll(100, TimeUnit.MILLISECONDS);
				if (message != null) {
					seen.add(message);
					if (type.equals(message.getString("type"))) {
						return message;
					}
				}
			}
			throw new AssertionError("no " + type + " message; got " + seen);
		}

		/** The next beliefs computed for {@code version} or later. */
		JSONObject beliefsAt(long version) throws InterruptedException {
			while (true) {
				JSONObject beliefs = next("beliefs");
				if (beliefs.getLong("version") >= version) {
					return beliefs;
				}
			}
		}

		/** The versions of the op messages taken so far. */
		List<Long> opVersions() {
			List<Long> ret = new ArrayList<>();
			for (JSONObject message : seen) {
				if ("op".equals(message.getString("type"))) {
					ret.add(message.getLong("version"));
				}
			}
			return ret;
		}
	}

	private Client connect(String networkId, String query) throws Exception {
		String port = environment.getRequiredProperty("local.server.port");
		Client client = new Client();
		client.socket = HttpClient.newHttpClient().newWebSocketBuilder()
				.buildAsync(URI.create("ws://localhost:" + port + "/ws/networks/" + networkId
						+ (query == null ? "" : "?" + query)), client)
				.get(30, TimeUnit.SECONDS);
		clients.add(client);
		return client;
	}

	private static JSONObject op(String clientOpId, long baseVersion, String action, String args) {
		return new JSONObject().put("type", "op").put("clientOpId", clientOpId).put("baseVersion", baseVersion)
				.put("action", action).put("args", new JSONObject(args));
	}

	private void edit(String networkId, String action, String args) throws Exception {
		assertTrue(service.submit(networkId, new Op("setup", "setup-" + System.nanoTime(),
				service.version(networkId), action, new JSONObject(args))).get(30, TimeUnit.SECONDS).isAccepted());
	}

	private static double probability(JSONObject beliefs, String node, int state) {
		JSONArray posteriors = beliefs.getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			if (posteriors.getJSONObject(i).getString("node").equals(node)) {
				return posteriors.getJSONObject(i).getJSONArray("probabilities").getDouble(state);
			}
		}
		throw new AssertionError("no " + node + " in " + beliefs);
	}

	/** With no sign-in a client may not pick an author name the server uses itself (login ADR §2, #1351). */
	@Test
	void aReservedAuthorNameIsRefused() throws Exception {
		String id = service.create();
		for (String author : new String[] { "admin", "rest", "user:7", "guest:ab", "link:9", "ADMIN" }) {
			Client refused = connect(id, "author=" + author);
			assertEquals(EditingHandler.BAD_REQUEST, refused.closed.get(30, TimeUnit.SECONDS).intValue(), author);
		}
		// an ordinary name still connects
		Client ana = connect(id, "author=ana");
		ana.next("state");
	}

	@Test
	void eachClientGetsTheOtherClientsAcceptedOpsAndVersionedBeliefs() throws Exception {
		String id = service.create();
		Client ana = connect(id, "author=ana");
		Client bob = connect(id, "author=bob");
		JSONObject empty = ana.next("state");
		assertEquals(0, empty.getLong("version"));
		assertTrue(empty.isNull("name"));
		assertEquals(0, ana.next("ready").getLong("version"));
		assertEquals(0, bob.next("ready").getLong("version"));
		// no network yet: beliefs come with an error
		assertTrue(ana.next("beliefs").has("error"));

		ana.send(op("a1", 0, "new_network", "{\"name\":\"Garden\"}"));
		JSONObject accepted = ana.next("accepted");
		assertEquals("a1", accepted.getString("clientOpId"));
		assertEquals(1, accepted.getLong("version"));
		JSONObject seenByBob = bob.next("op");
		assertEquals(1, seenByBob.getLong("version"));
		assertEquals("ana", seenByBob.getString("author"));
		assertEquals("new_network", seenByBob.getString("action"));
		assertEquals("Garden", seenByBob.getJSONObject("args").getString("name"));

		ana.send(op("a2", 1, "add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}"));
		assertEquals(2, ana.next("accepted").getLong("version"));
		ana.send(op("a3", 2, "add_edge", "{\"from\":\"Rain\",\"to\":\"Nowhere\"}"));
		JSONObject rejected = ana.next("rejected");
		assertEquals("unknown_node", rejected.getJSONObject("error").getString("code"));
		assertEquals(2, rejected.getLong("version"));

		bob.send(op("b1", 2, "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.3,0.7]}"));
		assertEquals(3, bob.next("accepted").getLong("version"));
		assertEquals(3, ana.next("op").getLong("version"));

		JSONObject beliefs = ana.beliefsAt(3);
		assertEquals(3, beliefs.getLong("version"));
		assertEquals(0.3, probability(beliefs, "Rain", 0), 1e-4);
		assertEquals(0.3, probability(bob.beliefsAt(3), "Rain", 0), 1e-4);

		// each saw only the other's accepted ops, never its own nor the rejected one
		assertEquals(List.of(3L), ana.opVersions());
		assertEquals(List.of(1L, 2L), bob.opVersions());
	}

	@Test
	void aReconnectingClientGetsTheOpsItMissedAndOpsFromOtherApis() throws Exception {
		String id = service.create();
		edit(id, "new_network", "{\"name\":\"Garden\"}");
		edit(id, "add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}");
		edit(id, "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.2,0.8]}");

		Client client = connect(id, "since=1&author=carla");
		JSONObject ready = client.next("ready");
		assertEquals(3, ready.getLong("version"));
		assertEquals(List.of(2L, 3L), client.opVersions());
		JSONObject beliefs = client.next("beliefs");
		assertEquals(3, beliefs.getLong("version"));
		assertEquals(0.2, probability(beliefs, "Rain", 0), 1e-4);

		// an op from another API (REST, MCP) reaches the client too
		edit(id, "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.6,0.4]}");
		JSONObject op = client.next("op");
		assertEquals(4, op.getLong("version"));
		assertEquals("setup", op.getString("author"));
		assertEquals(0.6, probability(client.beliefsAt(4), "Rain", 0), 1e-4);
	}

	@Test
	void aClientJoiningDuringEditsGetsTheStateThenEveryLaterOpOnce() throws Exception {
		String id = service.create();
		edit(id, "new_network", "{\"name\":\"Busy\"}");
		int edits = 120;
		CompletableFuture<Void> writer = CompletableFuture.runAsync(() -> {
			try {
				for (int i = 0; i < edits; i++) {
					edit(id, "add_node", "{\"name\":\"N" + i + "\",\"states\":[\"y\",\"n\"]}");
				}
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		Thread.sleep(5);
		Client client = connect(id, "since=0");
		// a client starting from scratch gets the state, then every later op once, with no gap
		JSONObject state = client.next("state");
		long stateVersion = state.getLong("version");
		assertEquals(stateVersion - 1, state.getJSONArray("nodes").length());
		assertEquals(stateVersion, client.next("ready").getLong("version"));
		writer.get(60, TimeUnit.SECONDS);
		long last = edits + 1;
		while (stateVersion < last
				&& (client.opVersions().isEmpty() || client.opVersions().get(client.opVersions().size() - 1) < last)) {
			client.next("op");
		}
		List<Long> expected = new ArrayList<>();
		for (long v = stateVersion + 1; v <= last; v++) {
			expected.add(v);
		}
		assertEquals(expected, client.opVersions());
	}

	@Test
	void aResentOpIsAnsweredAgainButNotBroadcastAgain() throws Exception {
		String id = service.create();
		Client ana = connect(id, "author=ana");
		Client bob = connect(id, "author=bob");
		ana.next("ready");
		bob.next("ready");

		ana.send(op("a1", 0, "new_network", "{\"name\":\"Garden\"}"));
		assertFalse(ana.next("accepted").getBoolean("duplicate"));
		ana.send(op("a1", 0, "new_network", "{\"name\":\"Garden\"}"));
		JSONObject again = ana.next("accepted");
		assertTrue(again.getBoolean("duplicate"));
		assertEquals(1, again.getLong("version"));

		ana.send(op("a2", 1, "add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}"));
		ana.next("accepted");
		bob.next("op");
		assertEquals(2, bob.next("op").getLong("version"));
		assertEquals(List.of(1L, 2L), bob.opVersions());
	}

	private static List<Object> logged(Client client, String... ids) throws Exception {
		client.send(new JSONObject().put("type", "logged").put("clientOpId", "q1").put("ids", new JSONArray(List.of(ids))));
		JSONObject answer = client.next("accepted");
		assertEquals("q1", answer.getString("clientOpId"));
		assertFalse(answer.getBoolean("logged"), "a question is no edit");
		return answer.getJSONObject("result").getJSONObject("data").getJSONArray("logged").toList();
	}

	/**
	 * A guest's edit had no answer when the page was left, and the browser makes it again after signing in (#3809). The first
	 * copy can come before or after the second: in both orders it is in the log once, with the first author.
	 */
	@Test
	void theSameEditUnderTwoAuthorsIsLoggedOnceInBothOrders() throws Exception {
		String id = service.create();
		edit(id, "new_network", "{\"name\":\"Garden\"}");
		Client before = connect(id, "author=before");
		Client after = connect(id, "author=after");
		before.next("ready");
		after.next("ready");
		// the numbers as each side writes them, which is not always the same text
		String rain = "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"],\"x\":10,\"y\":20}";
		String same = "{\"y\":20.0,\"states\":[\"yes\",\"no\"],\"x\":10.0,\"name\":\"Rain\"}";
		String wet = "{\"name\":\"Wet\",\"states\":[\"yes\",\"no\"]}";
		for (Client[] order : new Client[][] { { before, after }, { after, before } }) {
			boolean first = order[0] == before;
			String op = first ? "k1" : "k2";
			order[0].send(op(op, 1, "add_node", first ? rain : wet));
			long version = order[0].next("accepted").getLong("version");
			order[1].send(op(op, 1, "add_node", first ? same : wet));
			JSONObject again = order[1].next("accepted");
			assertTrue(again.getBoolean("duplicate"));
			assertEquals(version, again.getLong("version"));
			assertEquals(version, service.version(id));
			assertEquals(first ? "before" : "after", service.opsAfter(id, version - 1).get(0).author());
		}
	}

	/** Everybody sees the ids of a network's edits, so another edit with a known id is an edit of its own (#3809). */
	@Test
	void anotherEditWithAKnownIdIsMade() throws Exception {
		String id = service.create();
		edit(id, "new_network", "{\"name\":\"Garden\"}");
		Client ana = connect(id, "author=ana");
		Client bob = connect(id, "author=bob");
		ana.send(op("k1", 1, "add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}"));
		assertEquals(2, ana.next("accepted").getLong("version"));
		bob.send(op("k1", 1, "add_node", "{\"name\":\"Wet\",\"states\":[\"yes\",\"no\"]}"));
		JSONObject made = bob.next("accepted");
		assertFalse(made.getBoolean("duplicate"));
		assertEquals(3, made.getLong("version"));
	}

	/** The page asks which edits that it kept are there, before it makes the others (#3809). */
	@Test
	void saysWhichEditsAreLoggedWhoeverMadeThemAndAfterThoseSentBefore() throws Exception {
		String id = service.create();
		edit(id, "new_network", "{\"name\":\"Garden\"}");
		Client ana = connect(id, "author=ana");
		assertTrue(ana.next("ready").getBoolean("logged"));
		ana.send(op("k1", 1, "add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}"));
		ana.next("accepted");
		ana.send(op("k2", 2, "remove_node", "{\"name\":\"Rain\"}"));
		ana.next("accepted");
		Client bob = connect(id, "author=bob");
		// sent in one go: the edit is ahead of the question, so it counts
		bob.send(op("k3", 3, "add_node", "{\"name\":\"Wet\",\"states\":[\"yes\",\"no\"]}"));
		bob.send(new JSONObject().put("type", "logged").put("clientOpId", "q0").put("ids", new JSONArray(List.of("k3"))));
		assertEquals("k3", bob.next("accepted").getString("clientOpId"));
		assertEquals(List.of("k3"), bob.next("accepted").getJSONObject("result").getJSONObject("data").getJSONArray("logged").toList());
		assertEquals(List.of("k1", "k2"), logged(bob, "k2", "no-such-edit", "k1"), "also when the node is gone again");
		assertEquals(List.of(), logged(bob, "no-such-edit"));
		assertEquals(4, service.version(id), "asking changes nothing");
		bob.send(new JSONObject().put("type", "logged").put("clientOpId", "q2"));
		assertEquals("invalid_message", bob.next("error").getString("code"));
	}

	/** A client that connects and never reads. */
	static final class Stuck implements WebSocket.Listener {
		@Override
		public void onOpen(WebSocket webSocket) {
			// no request(): the client never takes a message, so the socket fills up
		}
	}

	@Test
	void aClientThatStopsReadingDoesNotHoldUpEditing() throws Exception {
		String id = service.create();
		String port = environment.getRequiredProperty("local.server.port");
		WebSocket stuck = HttpClient.newHttpClient().newWebSocketBuilder()
				.buildAsync(URI.create("ws://localhost:" + port + "/ws/networks/" + id), new Stuck())
				.get(30, TimeUnit.SECONDS);
		try {
			Client ana = connect(id, "author=ana");
			ana.next("ready");
			ana.send(op("a0", 0, "new_network", "{\"name\":\"Big\"}"));
			ana.next("accepted");
			// about 6 MB of broadcasts for the stuck client, far more than socket buffers hold
			String description = "x".repeat(40_000);
			long start = System.nanoTime();
			for (int i = 1; i <= 150; i++) {
				ana.send(op("a" + i, i, "add_node", new JSONObject().put("name", "N" + i)
						.put("states", new JSONArray().put("y").put("n")).put("description", description).toString()));
				JSONObject accepted = ana.next("accepted");
				assertEquals(i + 1, accepted.getLong("version"));
			}
			assertTrue(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(15), "editing was held up");
		} finally {
			stuck.abort();
		}
	}

	@Test
	void badMessagesGetAnErrorAndUnknownNetworksAreClosed() throws Exception {
		String id = service.create();
		Client client = connect(id, null);
		client.next("ready");
		client.socket.sendText("not json", true).join();
		assertEquals("invalid_message", client.next("error").getString("code"));
		client.send(new JSONObject().put("type", "dance"));
		assertEquals("invalid_message", client.next("error").getString("code"));
		// an op without a client op id is rejected by the service
		client.send(new JSONObject().put("type", "op").put("action", "new_network")
				.put("args", new JSONObject().put("name", "X")));
		assertEquals("invalid_op", client.next("rejected").getJSONObject("error").getString("code"));

		// args that are not an object are refused, not dropped
		client.send(new JSONObject().put("type", "op").put("clientOpId", "s1").put("action", "new_network")
				.put("args", "{\"name\":\"X\"}"));
		assertEquals("invalid_op", client.next("rejected").getJSONObject("error").getString("code"));

		Client ahead = connect(id, "since=99");
		assertEquals(EditingHandler.BAD_REQUEST, ahead.closed.get(30, TimeUnit.SECONDS).intValue());

		Client lost = connect("no-such-network", null);
		Integer code = lost.closed.get(30, TimeUnit.SECONDS);
		assertNotNull(code);
		assertEquals(EditingHandler.UNKNOWN_NETWORK, code.intValue());
	}

	@Test
	void deletingANetworkClosesItsEditorsWithDeletedAndItStaysGone() throws Exception {
		String id = service.create();
		Client ana = connect(id, "author=ana");
		ana.next("ready");
		ana.send(op("d1", 0, "new_network", "{\"name\":\"Doomed\"}"));
		ana.next("accepted");
		assertTrue(service.delete(id));
		// the editor is told why, so it shows "This network was deleted" instead of reconnecting
		assertEquals(EditingHandler.DELETED, ana.closed.get(30, TimeUnit.SECONDS).intValue());
		// and reconnecting is told it was deleted (#1283), so it can offer Restore
		Client again = connect(id, "author=ana");
		assertEquals(EditingHandler.DELETED, again.closed.get(30, TimeUnit.SECONDS).intValue());
		assertFalse(service.delete(id));
	}
}
