package unbbayes.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A small client for OpenAI-compatible chat-completions APIs with tool calls (issue #488).
 * Ollama, Gemini, GitHub Models, OpenAI and Anthropic all offer one, so this one class covers
 * every provider of {@link Provider} (section 9.1 of the LLM plan).
 * <p>
 * Messages are JSON objects in the API's form ({@code role}, {@code content},
 * {@code tool_calls}, {@code tool_call_id}). The client sends nothing on its own: only
 * {@link #complete} and {@link #detectOllamaModels} make requests, when the assistant asks.
 */
public class ChatClient {

	/** Time limit of a chat request; local models on a laptop can be slow. */
	public static final int CHAT_TIMEOUT_MS = 120000;
	/** Time limit of the Ollama check, short so the setup screen opens at once. */
	public static final int DETECT_TIMEOUT_MS = 800;

	/** One tool call in a reply: an id, the tool's name and its parsed arguments. */
	public static final class ToolCall {
		private final String id;
		private final String name;
		private final JSONObject arguments;

		public ToolCall(String id, String name, JSONObject arguments) {
			this.id = id;
			this.name = name;
			this.arguments = arguments;
		}

		public String getId() {
			return id;
		}

		public String getName() {
			return name;
		}

		public JSONObject getArguments() {
			return arguments;
		}
	}

	/** A reply: the assistant message to keep in the history, its text and its tool calls. */
	public static final class Reply {
		private final JSONObject message;
		private final String text;
		private final List<ToolCall> toolCalls;

		Reply(JSONObject message, String text, List<ToolCall> toolCalls) {
			this.message = message;
			this.text = text;
			this.toolCalls = toolCalls;
		}

		/** The message as the API returned it, to append to the conversation. */
		public JSONObject getMessage() {
			return message;
		}

		/** The text; empty if the model only called tools. */
		public String getText() {
			return text;
		}

		/** The tool calls; empty if none. */
		public List<ToolCall> getToolCalls() {
			return toolCalls;
		}
	}

	/** A failure the user should see: no answer, a refused key, a rate limit. */
	public static class ChatException extends Exception {
		private static final long serialVersionUID = 1L;
		private final int status;

		public ChatException(String message, int status, Throwable cause) {
			super(message, cause);
			this.status = status;
		}

		/** The HTTP status; 0 if there was no answer. */
		public int getStatus() {
			return status;
		}
	}

	private final AssistantSettings settings;
	private final Transport transport;

	/**
	 * @param settings  the provider, URL, model and key
	 * @param transport how to send requests; {@link Transport#DEFAULT} outside tests
	 */
	public ChatClient(AssistantSettings settings, Transport transport) {
		this.settings = settings;
		this.transport = transport;
	}

	/**
	 * Asks the model for the next message.
	 *
	 * @param messages the conversation so far, the system message first
	 * @param tools    tool definitions in the API's form ({@code {"type": "function", ...}}); may
	 *                 be empty
	 * @throws ChatException if the request fails or the reply cannot be read
	 */
	public Reply complete(List<JSONObject> messages, JSONArray tools) throws ChatException {
		JSONObject request = new JSONObject().put("model", settings.getModel()).put("messages", new JSONArray(messages));
		if (tools != null && tools.length() > 0) {
			request.put("tools", tools);
		}
		if (settings.getReasoningEffort() != null) {
			// OpenAI's field; Ollama reads "none" as: don't think (qwen3, gpt-oss, ...)
			request.put("reasoning_effort", settings.getReasoningEffort());
		}
		Transport.Response response;
		try {
			response = transport.send("POST", url("/chat/completions"), headers(), request.toString(), CHAT_TIMEOUT_MS);
		} catch (IOException e) {
			throw new ChatException("no answer from " + host() + ": " + e.getMessage(), 0, e);
		}
		if (response.getStatus() >= 400) {
			throw new ChatException(describeError(response), response.getStatus(), null);
		}
		try {
			JSONObject message = new JSONObject(response.getBody()).getJSONArray("choices").getJSONObject(0)
					.getJSONObject("message");
			// keep only what the API accepts back in the history
			JSONObject kept = new JSONObject().put("role", "assistant");
			String text = message.isNull("content") ? "" : message.optString("content", "");
			JSONArray rawCalls = message.optJSONArray("tool_calls");
			if (text.trim().isEmpty() && (rawCalls == null || rawCalls.length() == 0)) {
				text = reasoningAnswer(message);
			}
			kept.put("content", text);
			List<ToolCall> calls = new ArrayList<ToolCall>();
			if (rawCalls != null && rawCalls.length() > 0) {
				kept.put("tool_calls", rawCalls);
				for (int i = 0; i < rawCalls.length(); i++) {
					JSONObject call = rawCalls.getJSONObject(i);
					JSONObject function = call.getJSONObject("function");
					Object rawArgs = function.opt("arguments");
					JSONObject args;
					// the arguments come as a JSON string (OpenAI) or as an object (some servers)
					if (rawArgs instanceof JSONObject) {
						args = (JSONObject) rawArgs;
					} else if (rawArgs instanceof String && !((String) rawArgs).trim().isEmpty()) {
						args = new JSONObject((String) rawArgs);
					} else {
						args = new JSONObject();
					}
					String id = call.optString("id", "call_" + i);
					calls.add(new ToolCall(id, function.getString("name"), args));
				}
			}
			return new Reply(kept, text, Collections.unmodifiableList(calls));
		} catch (JSONException e) {
			throw new ChatException("could not read the reply of " + host() + ": " + e.getMessage(), response.getStatus(), e);
		}
	}

	/**
	 * The answer of a thinking model that wrote it in its reasoning and left the content empty.
	 * qwen3.5 on Ollama does this with thinking on: after a tool result it ends its turn with the
	 * whole answer in {@code reasoning} (issue #698; the evaluation saw empty answers on 11 of 24
	 * tasks). Ollama and OpenRouter call the field {@code reasoning}; DeepSeek and vLLM call it
	 * {@code reasoning_content}. Used only when the reply has no content and no tool calls, so
	 * an ordinary answer never shows the model's thinking.
	 *
	 * @return the reasoning, trimmed, or "" if there is none
	 */
	static String reasoningAnswer(JSONObject message) {
		for (String field : new String[] { "reasoning", "reasoning_content" }) {
			Object value = message.opt(field);
			if (value instanceof String && !((String) value).trim().isEmpty()) {
				return ((String) value).trim();
			}
		}
		return "";
	}

	/**
	 * The models of a running Ollama, or null if Ollama does not answer at {@code baseUrl}
	 * (e.g. {@code http://localhost:11434}). An empty list means Ollama runs but has no model
	 * yet ({@code ollama pull qwen3.5:9b}).
	 */
	public static List<String> detectOllamaModels(Transport transport, String baseUrl) {
		try {
			String root = baseUrl.replaceAll("/v1/?$", "");
			Transport.Response response = transport.send("GET", root + "/api/tags",
					Collections.<String, String>emptyMap(), null, DETECT_TIMEOUT_MS);
			if (response.getStatus() != 200) {
				return null;
			}
			JSONArray models = new JSONObject(response.getBody()).optJSONArray("models");
			List<String> ret = new ArrayList<String>();
			for (int i = 0; models != null && i < models.length(); i++) {
				ret.add(models.getJSONObject(i).getString("name"));
			}
			return ret;
		} catch (IOException | JSONException e) {
			return null;
		}
	}

	private String url(String path) {
		String base = settings.getBaseUrl();
		return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + path;
	}

	private Map<String, String> headers() {
		Map<String, String> ret = new LinkedHashMap<String, String>();
		if (settings.getApiKey() != null && !settings.getApiKey().trim().isEmpty()) {
			ret.put("Authorization", "Bearer " + settings.getApiKey().trim());
		}
		return ret;
	}

	private String host() {
		try {
			return new java.net.URL(settings.getBaseUrl()).getHost();
		} catch (java.net.MalformedURLException e) {
			return settings.getBaseUrl();
		}
	}

	/** A sentence for the user; never includes the key. */
	private String describeError(Transport.Response response) {
		String detail = "";
		try {
			JSONObject body = new JSONObject(response.getBody());
			Object error = body.opt("error");
			if (error instanceof JSONObject) {
				detail = ((JSONObject) error).optString("message", "");
			} else if (error instanceof String) {
				detail = (String) error;
			}
		} catch (JSONException e) {
			// not JSON: no detail
		}
		String what;
		switch (response.getStatus()) {
		case 401:
		case 403:
			what = "the key was refused";
			break;
		case 404:
			what = "the model or address was not found";
			break;
		case 429:
			what = "too many requests (a rate or free-tier limit)";
			break;
		default:
			what = "error " + response.getStatus();
		}
		return host() + ": " + what + (detail.isEmpty() ? "" : " (" + detail + ")");
	}
}
