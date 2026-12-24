package unbbayes.gui.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.assistant.Transport;

/**
 * A scripted model for the panel's tests and screenshots (issue #489): Ollama's model list,
 * then chat replies in order. No network. A reply can be streamed in pieces ({@link #streamed}),
 * and the model can be held at a point ({@link #holdAt}) so a test can click Stop or look at a
 * draft while the assistant works (issue #723).
 */
class ScriptedTransport implements Transport {

	/** Models Ollama reports; null means Ollama is not running. */
	List<String> ollamaModels;
	/** The one of {@link #ollamaModels} that runs on Ollama's servers; null for none (#3479). */
	String cloudModel;
	final LinkedList<JSONObject> replies = new LinkedList<JSONObject>();
	final List<String> urls = java.util.Collections.synchronizedList(new ArrayList<String>()); // the panel asks for the models on a thread
	/** The body of each chat request, in order. */
	final List<String> bodies = new ArrayList<String>();
	/** Chat requests answered so far. */
	int chats;
	/** Hold before this chat request's reply (0 for the first), or after its first piece if streamed; -1: never. */
	private int holdAt = -1;
	/** Counted down when the model reaches the hold; the test counts down {@link #release} to go on. */
	final CountDownLatch reached = new CountDownLatch(1);
	final CountDownLatch release = new CountDownLatch(1);

	/** Holds the model at chat request {@code n} (0 for the first) until {@link #release}. */
	ScriptedTransport holdAt(int n) {
		holdAt = n;
		return this;
	}

	/** Waits until the model is held. */
	void awaitHold() throws InterruptedException {
		if (!reached.await(10, TimeUnit.SECONDS)) {
			throw new AssertionError("the model was not reached");
		}
	}

	/** A text reply streamed as server-sent events, one piece per event. */
	ScriptedTransport streamed(String... pieces) {
		JSONArray events = new JSONArray();
		for (String piece : pieces) {
			events.put(new JSONObject().put("choices",
					new JSONArray().put(new JSONObject().put("delta", new JSONObject().put("content", piece)))));
		}
		replies.add(new JSONObject().put("events", events));
		return this;
	}

	private void hold() throws IOException {
		reached.countDown();
		try {
			release.await(10, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			throw new IOException(e);
		}
	}

	@Override
	public Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Lines lines) throws IOException {
		if (url.endsWith("/chat/completions") && !replies.isEmpty() && replies.getFirst().has("events")) {
			urls.add(url);
			bodies.add(body);
			int n = chats++;
			JSONArray events = replies.removeFirst().getJSONArray("events");
			for (int i = 0; i < events.length(); i++) {
				lines.line("data: " + events.getJSONObject(i));
				lines.line("");
				if (i == 0 && n == holdAt) {
					hold();
				}
			}
			lines.line("data: [DONE]");
			return new Response(200, null);
		}
		return send(method, url, headers, body, timeoutMs);
	}

	ScriptedTransport text(String content) {
		replies.add(new JSONObject().put("role", "assistant").put("content", content));
		return this;
	}

	/** A reply with tool calls: name, arguments (single quotes), name, arguments, ... */
	ScriptedTransport calls(String content, String... nameThenArgs) {
		JSONArray calls = new JSONArray();
		for (int i = 0; i < nameThenArgs.length; i += 2) {
			calls.put(new JSONObject().put("id", "c" + replies.size() + "_" + i).put("type", "function")
					.put("function", new JSONObject().put("name", nameThenArgs[i]).put("arguments",
							nameThenArgs[i + 1].replace('\'', '"'))));
		}
		replies.add(new JSONObject().put("role", "assistant").put("content", content == null ? "" : content)
				.put("tool_calls", calls));
		return this;
	}

	public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
			throws IOException {
		if (url.endsWith("/api/ps")) {
			return new Response(404, "404 page not found"); // ChatClient then uses the OpenAI-style address (#3154)
		}
		urls.add(url);
		if (url.endsWith("/chat/completions")) {
			bodies.add(body);
		}
		if (url.endsWith("/api/tags")) {
			if (ollamaModels == null) {
				throw new IOException("Connection refused");
			}
			JSONArray models = new JSONArray();
			for (String m : ollamaModels) {
				JSONObject model = new JSONObject().put("name", m);
				models.put(m.equals(cloudModel) ? model.put("remote_model", "big").put("remote_host", "https://ollama.com:443")
						: model);
			}
			return new Response(200, new JSONObject().put("models", models).toString());
		}
		if (url.endsWith("/search/search_index.json")) {
			return new Response(200, "{\"docs\": []}");
		}
		if (replies.isEmpty()) {
			throw new IOException("no scripted reply left");
		}
		if (chats++ == holdAt) {
			hold();
		}
		return new Response(200, new JSONObject()
				.put("choices", new JSONArray().put(new JSONObject().put("message", replies.removeFirst()))).toString());
	}
}
