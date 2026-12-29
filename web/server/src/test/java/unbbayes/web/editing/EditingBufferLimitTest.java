package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;

/** A state larger than the outbound limit still reaches a joining client (#765, Uber TL review on #770). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.beliefs-debounce-ms=20", "unbbayes.web.ws-buffer-size-limit=4096",
				"unbbayes.web.ws-max-message-size=50000" })
class EditingBufferLimitTest {

	@Autowired
	private Environment environment;
	@Autowired
	private NetworkService service;

	private void edit(String id, String action, JSONObject args) throws Exception {
		assertTrue(service.submit(id, new Op("setup", "s" + System.nanoTime(), service.version(id), action, args))
				.get(30, TimeUnit.SECONDS).isAccepted());
	}

	private EditingHandlerTest.Client join(String id) throws Exception {
		EditingHandlerTest.Client client = new EditingHandlerTest.Client();
		client.socket = HttpClient.newHttpClient().newWebSocketBuilder()
				.buildAsync(URI.create("ws://localhost:" + environment.getRequiredProperty("local.server.port")
						+ "/ws/networks/" + id), client)
				.get(30, TimeUnit.SECONDS);
		return client;
	}

	@Test
	void aStateBiggerThanTheLimitIsDeliveredAndLiveOpsFollow() throws Exception {
		String id = service.create();
		edit(id, "new_network", new JSONObject().put("name", "Large"));
		for (int i = 0; i < 20; i++) {
			edit(id, "add_node", new JSONObject().put("name", "N" + i).put("states", new org.json.JSONArray().put("y").put("n"))
					.put("description", "d".repeat(500)));
		}

		EditingHandlerTest.Client client = join(id);
		try {
			JSONObject state = client.next("state");
			assertTrue(state.toString().length() > 4096, "the state should be bigger than the limit");
			assertEquals(20, state.getJSONArray("nodes").length());
			assertEquals(21, client.next("ready").getLong("version"));

			edit(id, "add_node", new JSONObject().put("name", "Late").put("states", new org.json.JSONArray().put("y").put("n")));
			assertEquals(22, client.next("op").getLong("version"));
			assertFalse(client.closed.isDone(), "the client was disconnected");
		} finally {
			client.socket.abort();
		}
	}

	/** A connection keeps room for 8 KB only, so a longer message comes in pieces (#3592). */
	@Test
	void aLongMessageArrivesWholeAndOneOverTheLimitClosesTheConnection() throws Exception {
		String id = service.create();
		edit(id, "new_network", new JSONObject().put("name", "Long"));
		EditingHandlerTest.Client client = join(id);
		try {
			assertEquals(50000, client.next("ready").getInt("maxMessage"), "the page must know the limit (#3670)");
			String description = "ação ".repeat(8_000); // 40 000 characters, 56 000 bytes
			JSONObject add = new JSONObject().put("type", "op").put("clientOpId", "long").put("baseVersion", 1).put("action", "add_node")
					.put("args", new JSONObject().put("name", "Rain").put("states", new org.json.JSONArray().put("y").put("n"))
							.put("description", description));
			client.send(add);
			assertEquals("long", client.next("accepted").getString("clientOpId"));
			EditingHandlerTest.Client other = join(id);
			assertEquals(description, other.next("state").getJSONArray("nodes").getJSONObject(0).getString("description"));
			other.socket.abort();
			// the next one starts afresh
			client.send(new JSONObject().put("type", "op").put("clientOpId", "short").put("baseVersion", 2).put("action", "move_node")
					.put("args", new JSONObject().put("name", "Rain").put("x", 1).put("y", 2)));
			assertEquals("short", client.next("accepted").getString("clientOpId"));

			client.send(new JSONObject().put("type", "op").put("action", "x".repeat(60_000)));
			assertEquals(1009, client.closed.get(30, TimeUnit.SECONDS));
		} finally {
			client.socket.abort();
		}
	}
}
