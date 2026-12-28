package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;

/** With sign-in off nobody can be told apart: an address has its limit, and so has the whole server (#3592). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.trust-proxy=true", "unbbayes.web.limits.connections-per-client=1",
				"unbbayes.web.limits.connections-per-address=2", "unbbayes.web.limits.connections=3" })
class NoRoomWithoutSignInTest {
	private static final String SCHOOL = "203.0.113.1";
	private static final String HOME = "203.0.113.2";
	private static final String CAFE = "203.0.113.3";

	@Autowired
	private Environment environment;
	@Autowired
	private NetworkService service;
	private final List<WebSocket> sockets = new ArrayList<>();

	@AfterEach
	void leave() {
		sockets.forEach(WebSocket::abort);
	}

	private EditingHandlerTest.Client join(String address, String id) throws Exception {
		EditingHandlerTest.Client client = new EditingHandlerTest.Client();
		client.socket = HttpClient.newHttpClient().newWebSocketBuilder().header("X-Forwarded-For", address)
				.buildAsync(URI.create("ws://localhost:" + environment.getRequiredProperty("local.server.port") + "/ws/networks/" + id), client)
				.get(30, TimeUnit.SECONDS);
		sockets.add(client.socket);
		return client;
	}

	private static int code(EditingHandlerTest.Client client) throws Exception {
		return client.closed.get(30, TimeUnit.SECONDS);
	}

	/** Tries until there is room, as the page does: the server hears of a closed editor a moment later. */
	private void joinWhenFree(String address, String id) throws Exception {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
		while (true) {
			EditingHandlerTest.Client client = join(address, id);
			while (!client.closed.isDone() && System.nanoTime() < end) {
				JSONObject message = client.inbox.poll(50, TimeUnit.MILLISECONDS);
				if (message != null && "ready".equals(message.getString("type"))) {
					return;
				}
			}
			assertTrue(System.nanoTime() < end, "still no room");
		}
	}

	@Test
	void anAddressAndTheServerHaveTheirLimitsAndAClosedEditorMakesRoom() throws Exception {
		String id = service.create();
		EditingHandlerTest.Client first = join(SCHOOL, id);
		first.next("ready");
		join(SCHOOL, id).next("ready"); // more than one for each person, since nobody is known
		assertEquals(EditingHandler.TOO_MANY_HERE, code(join(SCHOOL, id)));
		first.socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
		joinWhenFree(SCHOOL, id);

		EditingHandlerTest.Client third = join(HOME, id);
		third.next("ready");
		assertEquals(EditingHandler.SERVER_FULL, code(join(CAFE, id)));
		third.socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
		joinWhenFree(CAFE, id);
	}
}
