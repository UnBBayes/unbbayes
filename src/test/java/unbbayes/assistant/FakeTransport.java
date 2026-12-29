package unbbayes.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A scripted {@link Transport} for tests: it answers with the responses queued by
 * {@link #reply} and records every request, so no test needs the network.
 */
class FakeTransport implements Transport {

	/** A recorded request. */
	static final class Request {
		final String method;
		final String url;
		final Map<String, String> headers;
		final String body;

		Request(String method, String url, Map<String, String> headers, String body) {
			this.method = method;
			this.url = url;
			this.headers = headers;
			this.body = body;
		}

		JSONObject json() {
			return new JSONObject(body);
		}
	}

	/** True to script the answers of Ollama's own addresses too, from {@code /api/ps} on (#3154). */
	boolean ollama;

	final List<Request> requests = new ArrayList<Request>();
	private final LinkedList<Object> replies = new LinkedList<Object>();

	/** Queues a response. */
	FakeTransport reply(int status, String body) {
		replies.add(new Response(status, body));
		return this;
	}

	/** Queues a failure to connect. */
	FakeTransport fail(String message) {
		replies.add(new IOException(message));
		return this;
	}

	/** Queues a request that gets no answer within the time limit. */
	FakeTransport timeout() {
		replies.add(new java.net.SocketTimeoutException("Read timed out"));
		return this;
	}

	/** Queues a chat reply with text only. */
	FakeTransport text(String content) {
		JSONObject message = new JSONObject().put("role", "assistant").put("content", content);
		return reply(200, chat(message));
	}

	/**
	 * Queues a chat reply with tool calls; each call is {name, arguments-as-JSON-text}, and the
	 * ids are call_1, call_2, ... in order.
	 */
	FakeTransport calls(String content, String... nameThenArgs) {
		JSONArray calls = new JSONArray();
		for (int i = 0; i < nameThenArgs.length; i += 2) {
			calls.put(new JSONObject().put("id", "call_" + (requests.size() + replies.size()) + "_" + (i / 2 + 1))
					.put("type", "function").put("function", new JSONObject().put("name", nameThenArgs[i])
							.put("arguments", nameThenArgs[i + 1].replace('\'', '"'))));
		}
		JSONObject message = new JSONObject().put("role", "assistant").put("tool_calls", calls);
		message.put("content", content == null ? JSONObject.NULL : content);
		return reply(200, chat(message));
	}

	private static String chat(JSONObject message) {
		return new JSONObject()
				.put("choices", new JSONArray().put(new JSONObject().put("index", 0).put("message", message)))
				.toString();
	}

	/** The last request's messages. */
	JSONArray lastMessages() {
		return requests.get(requests.size() - 1).json().getJSONArray("messages");
	}

	public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
			throws IOException {
		if (url.endsWith("/api/ps") && !ollama) {
			return new Response(404, "404 page not found"); // the OpenAI-style address is used, and the test's script fits
		}
		requests.add(new Request(method, url, headers, body));
		if (replies.isEmpty()) {
			throw new AssertionError("unexpected request " + method + " " + url);
		}
		Object next = replies.removeFirst();
		if (next instanceof IOException) {
			throw (IOException) next;
		}
		return (Response) next;
	}
}
