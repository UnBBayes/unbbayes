package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.WebSocket;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.json.JSONObject;

/** An editing socket for the sign-in tests: it keeps what it receives and the code it was closed with. */
final class TestSocket implements WebSocket.Listener {
	final LinkedBlockingQueue<JSONObject> messages = new LinkedBlockingQueue<>();
	final CompletableFuture<Integer> closed = new CompletableFuture<>();
	/** Why it was closed; read it after {@link #closed}. */
	volatile String reason;
	private final StringBuilder text = new StringBuilder();
	WebSocket ws;

	@Override
	public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
		text.append(data);
		if (last) {
			messages.add(new JSONObject(text.toString()));
			text.setLength(0);
		}
		socket.request(1);
		return null;
	}

	@Override
	public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
		this.reason = reason;
		closed.complete(code);
		return null;
	}

	JSONObject next(String type) throws Exception {
		return next(type, message -> type.equals(message.getString("type")));
	}

	JSONObject next(Predicate<JSONObject> wanted) throws Exception {
		return next("such", wanted);
	}

	private JSONObject next(String name, Predicate<JSONObject> wanted) throws Exception {
		for (;;) {
			JSONObject message = messages.poll(20, TimeUnit.SECONDS);
			assertTrue(message != null, "no " + name + " message");
			if (wanted.test(message)) {
				return message;
			}
		}
	}

	void op(String action, String args) {
		op(action, args, null);
	}

	/** Sends an op with the network's owner token, as the editor does for a rename (#2972). */
	void op(String action, String args, String ownerToken) {
		ws.sendText(new JSONObject().put("type", "op").put("clientOpId", UUID.randomUUID().toString())
				.put("baseVersion", 0).put("action", action).put("args", new JSONObject(args))
				.put("ownerToken", ownerToken).toString(), true).join();
	}
}
