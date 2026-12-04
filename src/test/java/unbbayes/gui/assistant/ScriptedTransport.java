package unbbayes.gui.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.assistant.Transport;

/**
 * A scripted model for the panel's tests and screenshots (issue #489): Ollama's model list,
 * then chat replies in order. No network.
 */
class ScriptedTransport implements Transport {

	/** Models Ollama reports; null means Ollama is not running. */
	List<String> ollamaModels;
	final LinkedList<JSONObject> replies = new LinkedList<JSONObject>();
	final List<String> urls = new ArrayList<String>();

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
		urls.add(url);
		if (url.endsWith("/api/tags")) {
			if (ollamaModels == null) {
				throw new IOException("Connection refused");
			}
			JSONArray models = new JSONArray();
			for (String m : ollamaModels) {
				models.put(new JSONObject().put("name", m));
			}
			return new Response(200, new JSONObject().put("models", models).toString());
		}
		if (url.endsWith("/search/search_index.json")) {
			return new Response(200, "{\"docs\": []}");
		}
		if (replies.isEmpty()) {
			throw new IOException("no scripted reply left");
		}
		return new Response(200, new JSONObject()
				.put("choices", new JSONArray().put(new JSONObject().put("message", replies.removeFirst()))).toString());
	}
}
