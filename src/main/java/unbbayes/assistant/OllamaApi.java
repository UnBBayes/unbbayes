package unbbayes.assistant;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Ollama's own chat address, {@code /api/chat}, in the terms of the OpenAI-style one that
 * {@link ChatClient} speaks (issue #3154). The own address is worth the translation because only
 * there a request can say how much context it needs ({@code options.num_ctx}): the OpenAI-style one
 * ignores it, and on a computer with little graphics memory Ollama then reads 4,096 tokens and
 * drops the rest of the request without a word.
 * <p>
 * An adapter, both ways: {@link #request} turns a request around, and {@link Lines} turns each
 * streamed line into the chunk the {@link ChatClient.StreamReader} already reads. The conversation
 * is kept in the OpenAI form throughout, so a user can change to another service in the middle.
 */
final class OllamaApi {

	/** Ollama's texts for a model that doesn't fit in memory (its {@code llm/status.go}, v0.40.25). */
	private static final Pattern OUT_OF_MEMORY = Pattern.compile("out of memory|out of device memory|malloc failed"
			+ "|failed to allocate|allocation failed|not enough memory|insufficient memory|out_of_device_memory"
			+ "|erroroutofmemory|failed to reserve graph|signal: killed|unable to load full model|more system memory",
			Pattern.CASE_INSENSITIVE);

	/** {@code request (7376 tokens) exceeds the available context size (4096 tokens), try increasing it}. */
	private static final Pattern TOO_LONG = Pattern
			.compile("request \\((\\d+) tokens\\) exceeds the available context size \\((\\d+) tokens\\)");

	private OllamaApi() {
	}

	/** The server's address without the {@code /v1} of the OpenAI-style one. */
	static String root(String baseUrl) {
		return baseUrl.replaceAll("/v1/?$", "");
	}

	/**
	 * The context a model is loaded with, from the answer of {@code /api/ps}.
	 *
	 * @return the tokens; 0 if the model isn't loaded or the answer doesn't say; -1 if this is not
	 *         an answer of Ollama's, so its own chat address can't be expected either
	 */
	static int loadedContext(Transport.Response response, String model) {
		JSONArray models = null;
		try {
			models = response.getStatus() != 200 ? null : new JSONObject(response.getBody()).optJSONArray("models");
		} catch (JSONException e) {
			// not JSON: not Ollama
		}
		if (models == null) {
			return -1;
		}
		int ret = 0;
		for (Object each : models) {
			if (!(each instanceof JSONObject)) {
				return -1; // another server's list
			}
			if (isNamed((JSONObject) each, model)) {
				ret = ((JSONObject) each).optInt("context_length", 0);
			}
		}
		return ret;
	}

	/** True if an entry of {@code /api/ps} is the model, whose name Ollama gives with its tag. */
	static boolean isNamed(JSONObject loaded, String model) {
		String name = loaded.optString("name", "");
		return name.equals(model) || name.equals(model + ":latest");
	}

	/**
	 * True if the answer of {@code /api/ps} says that part of the model is outside graphics memory,
	 * where it is many times slower.
	 */
	static boolean isPartlyOutsideGraphicsMemory(Transport.Response response, String model) {
		if (loadedContext(response, model) < 0) {
			return false;
		}
		for (Object each : new JSONObject(response.getBody()).getJSONArray("models")) {
			JSONObject loaded = (JSONObject) each;
			if (isNamed(loaded, model)) {
				return loaded.has("size_vram") && loaded.getLong("size_vram") < loaded.optLong("size", 0);
			}
		}
		return false;
	}

	/**
	 * The {@code think} value for a reasoning effort. Some models know levels (gpt-oss) and others
	 * only on and off (qwen3), for which any level means on, as at the OpenAI-style address.
	 *
	 * @param effort "none", "low", "medium" or "high"
	 * @param show   the model's {@code /api/show} answer; may be null, then a level stays a level
	 */
	static Object think(String effort, Transport.Response show) {
		if ("none".equals(effort)) {
			return false;
		}
		JSONObject thinking = null;
		try {
			thinking = show == null || show.getStatus() != 200 ? null
					: new JSONObject(show.getBody()).optJSONObject("thinking");
		} catch (JSONException e) {
			// no description of its thinking
		}
		JSONArray values = thinking == null ? null : thinking.optJSONArray("values");
		if (values == null || values.length() == 0) {
			return effort;
		}
		for (Object value : values) {
			if (value instanceof String) {
				return effort;
			}
		}
		return true;
	}

	/**
	 * A chat request in Ollama's form.
	 *
	 * @param openAi  the request in the OpenAI form; not changed
	 * @param context the tokens of context to ask for
	 * @param think   see {@link #think}; null for the model's default
	 */
	static JSONObject request(JSONObject openAi, int context, Object think) {
		JSONArray messages = new JSONArray();
		for (Object each : openAi.getJSONArray("messages")) {
			messages.put(message((JSONObject) each));
		}
		JSONObject ret = new JSONObject().put("model", openAi.get("model")).put("messages", messages)
				.put("stream", openAi.optBoolean("stream", false))
				.put("options", new JSONObject().put("num_ctx", context))
				// refuse a request that is too long instead of cutting it; not documented for this
				// address, so ChatClient still compares the token count
				.put("truncate", false);
		if (openAi.has("tools")) {
			ret.put("tools", openAi.get("tools"));
		}
		if (think != null) {
			ret.put("think", think);
		}
		return ret;
	}

	/** One template action, such as {@code {{- if and $.Tools $last }}}. */
	private static final java.util.regex.Pattern ACTION = java.util.regex.Pattern.compile("\\{\\{.*?\\}\\}",
			java.util.regex.Pattern.DOTALL);

	/** The variable {@code $last}, and not another one such as {@code $lastUserIdx}. */
	private static final java.util.regex.Pattern LAST = java.util.regex.Pattern.compile("\\$last\\b");

	/**
	 * Whether a model's template shows the tools only while the last message is the user's, as those of Llama 3 do
	 * (#3470): {@code if and $.Tools $last}, or the same with the count of the messages left written out.
	 *
	 * @param show Ollama's answer to {@code /api/show}
	 */
	static boolean showsToolsOnlyToTheUser(Transport.Response show) {
		String template;
		try {
			template = show.getStatus() != 200 ? "" : new JSONObject(show.getBody()).optString("template", "");
		} catch (JSONException e) {
			return false;
		}
		java.util.regex.Matcher action = ACTION.matcher(template);
		while (action.find()) {
			String text = action.group();
			if (text.contains(".Tools") && (LAST.matcher(text).find() || text.contains("len (slice"))) {
				return true;
			}
		}
		return false;
	}

	/** One message: Ollama wants a tool call's arguments as an object, and a result's tool as {@code tool_name}. */
	private static JSONObject message(JSONObject message) {
		JSONObject ret = new JSONObject().put("role", message.getString("role")).put("content",
				message.optString("content", ""));
		if (message.has("tool_call_id")) {
			ret.put("tool_call_id", message.get("tool_call_id"));
		}
		if (message.has("name")) {
			ret.put("tool_name", message.get("name"));
		}
		JSONArray calls = message.optJSONArray("tool_calls");
		if (calls != null) {
			JSONArray translated = new JSONArray();
			for (Object each : calls) {
				JSONObject call = (JSONObject) each;
				JSONObject function = call.getJSONObject("function");
				Object arguments = function.opt("arguments");
				if (!(arguments instanceof JSONObject)) {
					String text = arguments == null ? "" : arguments.toString().trim();
					arguments = text.isEmpty() ? new JSONObject() : new JSONObject(text);
				}
				translated.put(new JSONObject().put("id", call.optString("id", "")).put("function",
						new JSONObject().put("name", function.getString("name")).put("arguments", arguments)));
			}
			ret.put("tool_calls", translated);
		}
		return ret;
	}

	/** True if the server has no such address, unlike Ollama's 404 for a model it doesn't have. */
	static boolean isNoSuchAddress(Transport.Response response) {
		return (response.getStatus() == 404 || response.getStatus() == 405)
				&& (response.getBody() == null || !response.getBody().contains("model"));
	}

	/** True if an error of Ollama's says that the model doesn't fit in memory. */
	static boolean isOutOfMemory(String error) {
		return error != null && OUT_OF_MEMORY.matcher(error).find();
	}

	/** The tokens of a request that Ollama refused as too long and of the context, or null for another error. */
	static int[] tooLong(String error) {
		Matcher matcher = TOO_LONG.matcher(error == null ? "" : error);
		return matcher.find() ? new int[] { Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)) } : null;
	}

	/**
	 * Hands the lines of an {@code /api/chat} answer, one JSON object each, to the reader of
	 * OpenAI-style chunks. Works for an answer that isn't streamed too: that is one line.
	 */
	static final class Lines implements Transport.Lines {
		private final Transport.Lines chunks;
		/** Tool calls so far: Ollama sends each whole, and the reader tells them apart by number. */
		private int calls;

		Lines(Transport.Lines chunks) {
			this.chunks = chunks;
		}

		public void line(String line) throws IOException {
			JSONObject answer;
			try {
				answer = new JSONObject(line);
			} catch (JSONException e) {
				chunks.line(""); // a blank line; the reader still checks for Stop
				return;
			}
			if (answer.has("error")) {
				chunks.line("data: " + new JSONObject().put("error", answer.get("error")));
				return;
			}
			JSONObject message = answer.optJSONObject("message");
			JSONObject delta = new JSONObject();
			if (message != null) {
				delta.put("content", message.optString("content", "")).put("reasoning", message.optString("thinking", ""));
				JSONArray whole = message.optJSONArray("tool_calls");
				JSONArray pieces = new JSONArray();
				for (int i = 0; whole != null && i < whole.length(); i++) {
					JSONObject call = whole.getJSONObject(i);
					JSONObject function = call.getJSONObject("function");
					JSONObject arguments = function.optJSONObject("arguments");
					String id = call.optString("id", "");
					pieces.put(new JSONObject().put("index", calls).put("id", id.isEmpty() ? "call_" + calls : id)
							.put("function", new JSONObject().put("name", function.getString("name")).put("arguments",
									arguments == null ? "{}" : arguments.toString()))); // a string, as kept in the history
					calls++;
				}
				delta.put("tool_calls", pieces);
			}
			JSONObject choice = new JSONObject().put("delta", delta);
			JSONObject chunk = new JSONObject().put("choices", new JSONArray().put(choice));
			if (answer.optBoolean("done", false)) {
				choice.put("finish_reason", "stop");
				chunk.put("usage", new JSONObject().put("prompt_tokens", answer.optInt("prompt_eval_count", 0)));
			}
			chunks.line("data: " + chunk);
		}
	}
}
