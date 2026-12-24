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
import org.json.JSONTokener;

/**
 * A small client for OpenAI-compatible chat-completions APIs with tool calls (issue #488).
 * Ollama, Gemini, GitHub Models, OpenAI and Anthropic all offer one, so this one class covers
 * every provider of {@link Provider} (section 9.1 of the LLM plan).
 * <p>
 * Messages are JSON objects in the API's form ({@code role}, {@code content},
 * {@code tool_calls}, {@code tool_call_id}). The client sends nothing on its own: only
 * {@link #complete} and {@link #detectOllamaModels} make requests, when the assistant asks.
 * <p>
 * With {@link #setStreaming streaming} on (issue #723), replies are requested with
 * {@code "stream": true} and read as server-sent events: the text goes to a {@link Progress} as
 * it is written, tool calls are put together from their pieces, and the result is the same
 * {@link Reply} as without streaming. After an error 400 to 422 the request is sent again without
 * streaming; if that works, the server refused streaming and this client stops asking it to.
 * A stream must end with {@code [DONE]} or a {@code finish_reason}; one that closes before is
 * an error, not a shorter answer (issue #913). A request with a {@link Progress} can be
 * cancelled while it waits, streamed or not.
 * <p>
 * Ollama is asked at its own address, {@code /api/chat}, because only there a request can set the
 * context it needs (issue #3154): see {@link OllamaApi} for the translation and {@link #plan} for
 * how much is asked for.
 */
public class ChatClient {

	/** A server-sent event's data line, to tell a stream read whole from a JSON reply. */
	private static final java.util.regex.Pattern EVENT_LINE = java.util.regex.Pattern.compile("(?m)^data:");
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

	/**
	 * Hears a reply as it is written, when streaming (issue #723). {@link #text} is called on a
	 * worker thread (issue #913), so a listener that updates Swing must hand over to the event
	 * thread; {@link #isCancelled} is called from both threads.
	 */
	public interface Progress {
		/** The reply's text so far (not its reasoning, not its tool calls). */
		void text(String soFar);

		/**
		 * True to stop: the request is dropped and {@link CancelledException} thrown. Checked for
		 * each streamed line and every {@value ChatClient#CANCEL_POLL_MS} ms while waiting (issue #913).
		 */
		boolean isCancelled();
	}

	/** Thrown by {@link #complete} when its {@link Progress} cancelled the request (streamed or not). */
	public static class CancelledException extends ChatException {
		private static final long serialVersionUID = 1L;

		public CancelledException() {
			super("cancelled", 0, null);
		}
	}

	/** Stops reading a stream when the progress is cancelled; never leaves {@link #complete}. */
	private static final class StreamCancelled extends IOException {
		private static final long serialVersionUID = 1L;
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

	/**
	 * The model's server read only part of the request, because its context is too small (#3154).
	 * Ollama then drops the start, with the instructions and most tools, and answers as usual: the
	 * reply is worth nothing, and nothing else would tell the user why.
	 */
	public static class CutRequestException extends ChatException {
		private static final long serialVersionUID = 1L;
		private final int read;
		private final int sent;

		CutRequestException(int read, int sent) {
			super("The model read only " + read + " of about " + sent + " tokens of the request, because its context "
					+ "length is too small. Set it to " + needed(sent) + " tokens or more in Ollama's settings, "
					+ "and ask again. If it happens again, start a new conversation or choose another model.", 200, null);
			this.read = read;
			this.sent = sent;
		}

		/** The tokens the model read. */
		public int getRead() {
			return read;
		}

		/** About how many tokens were sent. */
		public int getSent() {
			return sent;
		}

		/** The context length to set: {@link #CONTEXT_NEEDED}, or more for a conversation that outgrew it. */
		public int getNeeded() {
			return needed(sent);
		}

		private static int needed(int sent) {
			int ret = CONTEXT_NEEDED;
			while (ret < sent + sent / 2) { // room for the answer and the next steps
				ret *= 2;
			}
			return ret;
		}
	}

	/**
	 * The model is too large for the computer that Ollama runs on, with the context the assistant needs (#3154): Ollama
	 * could not load it, or it doesn't fit in graphics memory and the answer took too long. Ollama's
	 * own message is about buffers, or there is none; this one says what to do.
	 */
	public static class ModelTooLargeException extends ChatException {
		private static final long serialVersionUID = 1L;
		private final String model;
		private final int context;
		private final String computer;

		/** @param url the address of the server */
		ModelTooLargeException(String model, int context, String url, int status) {
			super(model + " is too large for " + (ServerAddress.isThisComputer(url) ? "this computer" : ServerAddress.host(url))
					+ ": there isn't enough free memory for it with the " + context
					+ " tokens of context the assistant needs. Close other programs, or choose a smaller model.", status,
					null);
			this.model = model;
			this.context = context;
			this.computer = ServerAddress.isThisComputer(url) ? null : ServerAddress.host(url);
		}

		/** The computer that the model is too large for, as in the address; null for this one (#3475). */
		public String getComputer() {
			return computer;
		}

		/** The model's name. */
		public String getModel() {
			return model;
		}

		/** The tokens of context it was asked to load with. */
		public int getContext() {
			return context;
		}
	}

	/**
	 * Ollama did not finish loading the model within {@link #CHAT_TIMEOUT_MS} (#3154): a large model,
	 * a slow disk or an Ollama busy with another program, which can't be told apart from here.
	 */
	public static class SlowLoadException extends ChatException {
		private static final long serialVersionUID = 1L;
		private final String model;

		SlowLoadException(String model) {
			super("Ollama took more than " + CHAT_TIMEOUT_MS / 1000 + " seconds to load " + model
					+ ". Try again, or choose a smaller model.", 0, null);
			this.model = model;
		}

		/** The model's name. */
		public String getModel() {
			return model;
		}
	}

	/** The context length to ask for (#3154): one build of a small network used up to 22,422 tokens. */
	public static final int CONTEXT_NEEDED = 32768;

	/**
	 * Characters per token of the assistant's requests, for {@link CutRequestException#getSent()}:
	 * 4.5 with qwen3:8b and 3.8 with qwen3.5:9b (33,069 characters, #3154).
	 */
	private static final int CHARS_PER_TOKEN = 4;

	/**
	 * More characters per token than this, and the request was cut (#3154). A whole request has about
	 * 4. Ollama cuts to half the context, so a cut one has at least twice that: 8 when it just
	 * missed an 8,192-token context, 16 in a 4,096-token one.
	 */
	private static final int CUT_CHARS_PER_TOKEN = 7;

	private final AssistantSettings settings;
	private final Transport transport;
	/** Ask for streamed replies; off until {@link #setStreaming}, or after the server refused it. */
	private volatile boolean streaming;
	/** How to ask Ollama, decided once per model (#3154); null before the first request, or to decide again. */
	private Plan plan;
	private final LoadedModels loadedModels;
	/** The model this conversation told {@link #loadedModels} about, or null. */
	private String started;

	/** How to ask Ollama for one model: at which address, with how much context, thinking or not. */
	private static final class Plan {
		private final String model;
		/** Tokens of context to ask for; 0 to use the OpenAI-style address, as for every other service. */
		private final int context;
		private final Object think;

		Plan(String model, int context, Object think) {
			this.model = model;
			this.context = context;
			this.think = think;
		}
	}

	/**
	 * @param settings  the provider, URL, model and key
	 * @param transport how to send requests; {@link Transport#DEFAULT} outside tests
	 */
	public ChatClient(AssistantSettings settings, Transport transport) {
		this(settings, transport, LoadedModels.SHARED);
	}

	/** For tests: with its own record of the loaded models. */
	ChatClient(AssistantSettings settings, Transport transport, LoadedModels loadedModels) {
		this.settings = settings;
		this.transport = transport;
		this.loadedModels = loadedModels;
	}

	/**
	 * The conversation ended. If it was the last one with a local model that UnBBayes made Ollama
	 * load, Ollama is asked to unload it, which frees the memory of all its conversations (issue
	 * #3203). Returns at once, and does nothing the second time. Not to be called while {@code complete} runs: its
	 * next request would count as a new conversation.
	 */
	public void end() {
		if (started != null) {
			loadedModels.ended(OllamaApi.root(settings.getBaseUrl()), started);
			started = null;
			plan = null;
		}
	}

	/**
	 * Asks for replies as server-sent events, so their text can be shown as it is written (issue
	 * #723). Off by default.
	 */
	public void setStreaming(boolean streaming) {
		this.streaming = streaming;
	}

	/** True if replies are asked for as streams; see {@link #setStreaming}. */
	public boolean isStreaming() {
		return streaming;
	}

	/**
	 * Asks the model for the next message, without hearing it as it is written.
	 *
	 * @see #complete(List, JSONArray, Progress)
	 */
	public Reply complete(List<JSONObject> messages, JSONArray tools) throws ChatException {
		return complete(messages, tools, null);
	}

	/**
	 * Asks the model for the next message.
	 *
	 * @param messages the conversation so far, the system message first
	 * @param tools    tool definitions in the API's form ({@code {"type": "function", ...}}); may
	 *                 be empty
	 * @param progress hears the text as it is written and may cancel, when streaming; may be null
	 * @throws CancelledException if the progress cancelled the request
	 * @throws ChatException      if the request fails or the reply cannot be read
	 */
	public Reply complete(List<JSONObject> messages, JSONArray tools, Progress progress) throws ChatException {
		try {
			return completeOnce(messages, tools, progress);
		} catch (CancelledException e) {
			throw e;
		} catch (ChatException e) {
			if (!isMalformedToolCall(e)) {
				throw e;
			}
			// #1458: Ollama couldn't parse the model's tool call. The conversation is fine, and the
			// same request is sampled again, so it usually comes back well-formed. Once only: if it
			// fails again, the turn ends with that error, as before.
			malformedRetries++;
			try {
				return completeOnce(messages, tools, progress);
			} catch (CancelledException again) {
				throw again;
			} catch (ChatException again) {
				if (!isMalformedToolCall(again)) {
					throw again;
				}
				// #3069: say what happened before the parser's own words
				throw new ChatException("The model wrote a step that Ollama could not read, twice. Send your message "
						+ "again, or try a larger model. (" + again.getMessage() + ")", again.getStatus(), again);
			}
		}
	}

	/**
	 * The texts Ollama puts in its error when its parser can't read a model's tool call (#1458):
	 * {@code XML syntax error on line 12: element <function> closed by </parameter>} for models
	 * that write XML-style calls (qwen3.5), {@code error parsing tool call} for JSON-style ones.
	 */
	static final java.util.regex.Pattern MALFORMED_TOOL_CALL = java.util.regex.Pattern
			.compile("XML syntax error|closed by </parameter>|error parsing tool call");

	/** How many requests were sent again after a malformed tool call (#1458), for the evaluation report. */
	private int malformedRetries;

	/**
	 * The number of times {@link #complete} sent a request again because Ollama refused the
	 * model's malformed tool call (#1458). The evaluation report shows it, so later runs tell how
	 * often it happens.
	 */
	public int getMalformedRetries() {
		return malformedRetries;
	}

	/**
	 * True for Ollama's refusal of a tool call it couldn't parse, which one retry usually fixes
	 * (#1458): an error 500, or an error inside a streamed answer, whose text matches
	 * {@link #MALFORMED_TOOL_CALL}. Every other failure (another 500, 4xx, a timeout, another
	 * provider) is not retried: a retry would only double the wait.
	 */
	boolean isMalformedToolCall(ChatException e) {
		if (settings.getProvider() != Provider.OLLAMA || e.getMessage() == null) {
			return false;
		}
		boolean refused = e.getStatus() == 500 || (e.getStatus() >= 200 && e.getStatus() < 300);
		return refused && MALFORMED_TOOL_CALL.matcher(e.getMessage()).find();
	}

	/** One attempt: streamed if streaming is on, falling back to a plain request once (#767). */
	private Reply completeOnce(List<JSONObject> messages, JSONArray tools, Progress progress) throws ChatException {
		if (streaming) {
			try {
				return send(messages, tools, progress, true);
			} catch (CancelledException | CutRequestException e) {
				throw e; // a request that is too long is as long without streaming (#3154)
			} catch (ChatException e) {
				if (e.getStatus() < 400 || e.getStatus() > 422 || e.getStatus() == 401 || e.getStatus() == 403
						|| e.getStatus() == 404) {
					throw e;
				}
				// a bad request: perhaps no streaming with tools here. Ask again without; only if that
				// works was streaming the cause, so only then stop streaming for this chat. A 400 for
				// another reason (a context too long) fails again, and streaming stays on (review of #767).
				Reply plain = send(messages, tools, progress, false);
				streaming = false;
				return plain;
			}
		}
		return send(messages, tools, progress, false);
	}

	/**
	 * Decides how to ask Ollama (#3154), once per conversation and model, because another context
	 * makes it load the model again:
	 * <ul>
	 * <li>The context is what the model is loaded with, or {@link #CONTEXT_NEEDED} if that is more.
	 * It is always sent: a request without it goes back to Ollama's default, even when the model is
	 * loaded with more.</li>
	 * <li>A model that isn't loaded is loaded first, without a context. Ollama then uses the user's
	 * setting, and tries a smaller context if memory is short, which it doesn't do when asked for
	 * one.</li>
	 * <li>A server that doesn't answer as Ollama does is asked at the OpenAI-style address.</li>
	 * </ul>
	 */
	private Plan plan(Progress progress) throws ChatException {
		String model = settings.getModel();
		if (plan != null && plan.model.equals(model)) {
			return plan;
		}
		loadedModels.settle();
		Transport.Response ps;
		try {
			ps = ollama("GET", "/api/ps", null, progress);
		} catch (CancelledException e) {
			throw e;
		} catch (ChatException e) {
			return new Plan(model, 0, null); // no answer: the chat request says why, and the next one asks again
		}
		int context = OllamaApi.loadedContext(ps, model);
		boolean ours = context == 0;
		if (ours) {
			try {
				ollama("POST", "/api/generate", new JSONObject().put("model", model).put("stream", false).toString(),
						progress);
			} catch (ChatException e) {
				throw isTimeout(e) ? new SlowLoadException(model) : e;
			}
			// a refusal is not said here: the chat request says that a model isn't there, and one that
			// doesn't fit with the user's own larger context may still fit with the one it asks for
			ps = ollama("GET", "/api/ps", null, progress);
			context = Math.max(0, OllamaApi.loadedContext(ps, model));
		}
		if (context < 0) {
			plan = new Plan(model, 0, null);
			return plan;
		}
		if (!model.equals(started)) {
			end(); // another model in the settings
			loadedModels.started(transport, OllamaApi.root(settings.getBaseUrl()), model, ours ? ps : null);
			started = model;
		}
		String effort = settings.getReasoningEffort();
		Transport.Response show = effort == null || "none".equals(effort) ? null
				: ollama("POST", "/api/show", new JSONObject().put("model", model).toString(), progress);
		plan = new Plan(model, Math.max(context, CONTEXT_NEEDED), effort == null ? null : OllamaApi.think(effort, show));
		return plan;
	}

	/**
	 * After a model no longer loads with the larger context it had before, such as the user's own
	 * setting: plans one more try with {@link #CONTEXT_NEEDED}, and never with less.
	 */
	private boolean canAskForLess(ChatException error, Plan asked) {
		if (!(error instanceof ModelTooLargeException) || asked.context <= CONTEXT_NEEDED) {
			return false;
		}
		plan = new Plan(asked.model, CONTEXT_NEEDED, asked.think);
		return true;
	}

	private static boolean isTimeout(ChatException e) {
		return e.getCause() instanceof java.net.SocketTimeoutException;
	}

	/**
	 * Why Ollama gave no answer in time, as far as it says: the model is partly outside graphics
	 * memory, or it was still loading with the context asked for. Else the time limit as it came.
	 */
	private ChatException timeout(ChatException error, Plan asked, Progress progress) throws CancelledException {
		Transport.Response ps;
		try {
			ps = ollama("GET", "/api/ps", null, progress);
		} catch (CancelledException e) {
			throw e;
		} catch (ChatException e) {
			return error;
		}
		if (OllamaApi.isPartlyOutsideGraphicsMemory(ps, asked.model)) {
			plan = null; // the user may free memory: look again next time
			return new ModelTooLargeException(asked.model, asked.context, settings.getBaseUrl(), 0);
		}
		return OllamaApi.loadedContext(ps, asked.model) == 0 ? new SlowLoadException(asked.model) : error;
	}

	/** A request to Ollama that isn't a chat. */
	private Transport.Response ollama(String method, String path, String body, Progress progress) throws ChatException {
		return request(method, OllamaApi.root(settings.getBaseUrl()) + path, body, null, progress);
	}

	/** The error to show for a refusal of Ollama's that has a clearer one here (#3154), or null. */
	private ChatException ollamaError(String error, int status, Plan asked) {
		if (settings.getProvider() != Provider.OLLAMA) {
			return null;
		}
		int[] tooLong = OllamaApi.tooLong(error);
		if (tooLong != null) {
			return new CutRequestException(tooLong[1], tooLong[0]);
		}
		return OllamaApi.isOutOfMemory(error)
				? new ModelTooLargeException(settings.getModel(), Math.max(asked.context, CONTEXT_NEEDED),
						settings.getBaseUrl(), status) : null;
	}

	private Reply send(List<JSONObject> messages, JSONArray tools, final Progress progress, boolean stream)
			throws ChatException {
		JSONObject request = new JSONObject().put("model", settings.getModel()).put("messages", new JSONArray(messages));
		if (tools != null && tools.length() > 0) {
			request.put("tools", tools);
		}
		if (settings.getReasoningEffort() != null) {
			// OpenAI's field; Ollama reads "none" as: don't think (qwen3, gpt-oss, ...)
			request.put("reasoning_effort", settings.getReasoningEffort());
		}
		if (stream) {
			request.put("stream", true);
			if (settings.getProvider().isLocal()) {
				request.put("stream_options", new JSONObject().put("include_usage", true)); // see checkWhole
			}
		}
		final Plan asked = settings.getProvider() == Provider.OLLAMA ? plan(progress) : new Plan(settings.getModel(), 0, null);
		final boolean own = asked.context > 0;
		final StreamReader events = new StreamReader(progress);
		final Transport.Lines lines = own ? new OllamaApi.Lines(events) : events;
		Transport.Response response;
		if (own) {
			loadedModels.using(OllamaApi.root(settings.getBaseUrl()), asked.model);
		}
		try {
			response = request("POST", own ? OllamaApi.root(settings.getBaseUrl()) + "/api/chat" : url("/chat/completions"),
					(own ? OllamaApi.request(request, asked.context, asked.think) : request).toString(),
					stream ? lines : null, progress);
		} catch (ChatException e) {
			throw own && isTimeout(e) ? timeout(e, asked, progress) : e;
		} finally {
			if (own) {
				loadedModels.used(OllamaApi.root(settings.getBaseUrl()), asked.model);
			}
		}
		if (own && OllamaApi.isNoSuchAddress(response)) {
			plan = new Plan(settings.getModel(), 0, null); // an Ollama from before /api/chat
			return send(messages, tools, progress, stream);
		}
		if (response.getStatus() >= 400) {
			ChatException clearer = ollamaError(response.getBody(), response.getStatus(), asked);
			if (canAskForLess(clearer, asked)) {
				return send(messages, tools, progress, stream);
			}
			if (clearer != null) {
				plan = null; // the user may change the setting, or free memory: look again next time
				throw clearer;
			}
			throw new ChatException(describeError(response), response.getStatus(), null);
		}
		try {
			JSONObject message;
			JSONObject usage;
			String body = response.getBody();
			if (own || body == null || (!body.trim().startsWith("{") && EVENT_LINE.matcher(body).find())) {
				// streamed: the lines went to the reader as they came, or all at once in the body
				if (body != null) {
					try {
						for (String line : body.split("\r?\n")) {
							lines.line(line);
						}
					} catch (IOException e) {
						throw new CancelledException(); // only a cancel throws here
					}
				}
				if (events.error != null) {
					ChatException clearer = ollamaError(events.error, response.getStatus(), asked);
					if (canAskForLess(clearer, asked)) {
						return send(messages, tools, progress, stream);
					}
					if (clearer != null) {
						plan = null;
						throw clearer;
					}
					throw new ChatException(host() + ": " + events.error, response.getStatus(), null);
				}
				if (!events.isComplete()) {
					// the connection closed mid-answer, without [DONE] or a finish_reason (issue #913):
					// the text may be half an answer, a tool call may have half its arguments
					throw new ChatException("the answer from " + host() + " was cut off before it ended",
							response.getStatus(), null);
				}
				message = events.message();
				usage = events.usage;
			} else {
				JSONObject answer = new JSONObject(body);
				message = answer.getJSONArray("choices").getJSONObject(0).getJSONObject("message");
				usage = answer.optJSONObject("usage");
			}
			checkWhole(messages, tools, usage, progress);
			return reply(message);
		} catch (JSONException e) {
			throw new ChatException("could not read the reply of " + host() + ": " + e.getMessage(), response.getStatus(), e);
		}
	}

	/**
	 * Throws if a model on this computer read only part of the request (#3154), going by the token
	 * count in its answer. An answer without one says nothing, and neither does a hosted model:
	 * those refuse a request that is too long. A model that isn't shown the tools after a tool's result
	 * reads a shorter request then, which is not a cut one (#3470).
	 */
	private void checkWhole(List<JSONObject> messages, JSONArray tools, JSONObject usage, Progress progress)
			throws ChatException {
		int read = usage == null ? 0 : usage.optInt("prompt_tokens", 0);
		if (!settings.getProvider().isLocal() || read <= 0) {
			return;
		}
		int toolChars = tools == null ? 0 : tools.toString().length();
		int chars = toolChars;
		for (JSONObject message : messages) {
			// not the reasoning: a model's template leaves out that of earlier replies
			chars += message.optString("content", "").length();
			JSONArray calls = message.optJSONArray("tool_calls");
			chars += calls == null ? 0 : calls.toString().length();
		}
		if (chars / read >= CUT_CHARS_PER_TOKEN && toolChars > 0 && leavesToolsOut(messages, progress)) {
			chars -= toolChars;
		}
		if (chars / read >= CUT_CHARS_PER_TOKEN) {
			plan = null; // the user is told to change the context: look again next time
			throw new CutRequestException(read, chars / CHARS_PER_TOKEN);
		}
	}

	/**
	 * Whether the model wasn't shown the tools with these messages, going by its template (#3470). Asked only
	 * when a request looks cut, so it costs nothing otherwise. If Ollama doesn't say, the tools count.
	 */
	private boolean leavesToolsOut(List<JSONObject> messages, Progress progress) throws ChatException {
		if (settings.getProvider() != Provider.OLLAMA || messages.isEmpty()
				|| "user".equals(messages.get(messages.size() - 1).optString("role"))) {
			return false;
		}
		try {
			return OllamaApi.showsToolsOnlyToTheUser(ollama("POST", "/api/show",
					new JSONObject().put("model", settings.getModel()).toString(), progress));
		} catch (CancelledException e) {
			throw e;
		} catch (ChatException e) {
			return false;
		}
	}

	/** How often a request waiting for its answer checks for Stop (issue #913). */
	static final long CANCEL_POLL_MS = 50;

	/**
	 * Sends the request. Without a progress it is sent on this thread. With one, it is sent on a
	 * worker thread while this thread checks {@link Progress#isCancelled()} every
	 * {@value #CANCEL_POLL_MS} ms (issue #913): on Stop the request is aborted (the default
	 * transport closes the connection) and {@link CancelledException} thrown at once, so Stop
	 * works on a request that is not streamed, or a stream whose first line has not come yet.
	 *
	 * @param method   the HTTP method
	 * @param url      the full address
	 * @param body     the JSON request; null for none
	 * @param lines    receives the answer's lines as they come; null for an answer read whole
	 * @param progress may cancel; null for a request that can't be cancelled
	 * @throws CancelledException if the progress cancelled the request
	 * @throws ChatException      if there was no answer
	 */
	private Transport.Response request(final String method, final String url, final String body,
			final Transport.Lines lines, Progress progress) throws ChatException {
		final Map<String, String> headers = headers();
		final Transport.Abort abort = new Transport.Abort();
		java.util.concurrent.Callable<Transport.Response> call = () -> lines != null
				? transport.stream(method, url, headers, body, CHAT_TIMEOUT_MS, lines, abort)
				: transport.send(method, url, headers, body, CHAT_TIMEOUT_MS, abort);
		try {
			if (progress == null) {
				return call.call();
			}
			if (progress.isCancelled()) {
				throw new CancelledException();
			}
			java.util.concurrent.FutureTask<Transport.Response> task = new java.util.concurrent.FutureTask<Transport.Response>(call);
			Thread worker = new Thread(task, "UnBBayes assistant request");
			worker.setDaemon(true); // never keeps UnBBayes from quitting
			worker.start();
			while (true) {
				try {
					return task.get(CANCEL_POLL_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
				} catch (java.util.concurrent.TimeoutException e) {
					if (progress.isCancelled()) {
						abort.abort();
						task.cancel(true);
						throw new CancelledException();
					}
				} catch (InterruptedException e) {
					abort.abort();
					task.cancel(true);
					Thread.currentThread().interrupt();
					throw new CancelledException();
				} catch (java.util.concurrent.ExecutionException e) {
					throw e.getCause() instanceof Exception ? (Exception) e.getCause() : new IOException(e.getCause());
				}
			}
		} catch (StreamCancelled e) {
			throw new CancelledException();
		} catch (ChatException e) {
			throw e;
		} catch (IOException e) {
			throw new ChatException("no answer from " + host() + ": " + e.getMessage(), 0, e);
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new ChatException("no answer from " + host() + ": " + e, 0, e);
		}
	}

	/** The reply in a message as the API returns it (or as {@link StreamReader} puts it together). */
	private static Reply reply(JSONObject message) {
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
	}

	/**
	 * Puts a streamed reply together from its server-sent events (issue #723): lines
	 * {@code data: {chunk}}, each chunk with a {@code choices[0].delta} that adds text, reasoning,
	 * or pieces of tool calls (by {@code index}; the arguments come as pieces of a JSON string),
	 * then {@code data: [DONE]}. The text so far goes to the progress after each piece.
	 */
	static final class StreamReader implements Transport.Lines {
		private final Progress progress;
		private final StringBuilder text = new StringBuilder();
		private final StringBuilder reasoning = new StringBuilder();
		/** The tool calls by index: id, name, and arguments (a string so far, or an object). */
		private final List<JSONObject> calls = new ArrayList<JSONObject>();
		private final List<StringBuilder> arguments = new ArrayList<StringBuilder>();
		/**
		 * The call each server index now stands for. Usually the same number, but a server that
		 * numbers calls per chunk may send a second whole call with index 0 and a new id.
		 */
		private final java.util.Map<Integer, Integer> slots = new java.util.HashMap<Integer, Integer>();
		/** An error the server sent in the stream, or null. */
		String error;
		/** The token counts, in the last chunk when asked for; or null. */
		private JSONObject usage;
		/** True once the stream sent {@code data: [DONE]}. */
		private boolean done;
		/** True once a chunk gave a {@code finish_reason} (Ollama may close without [DONE]). */
		private boolean finished;

		StreamReader(Progress progress) {
			this.progress = progress;
		}

		public void line(String line) throws IOException {
			if (progress != null && progress.isCancelled()) {
				throw new StreamCancelled();
			}
			if (!line.startsWith("data:")) {
				return; // blank lines, comments, "event:" fields
			}
			String data = line.substring(5).trim();
			if ("[DONE]".equals(data)) {
				done = true;
				return;
			}
			if (data.isEmpty()) {
				return;
			}
			JSONObject chunk;
			try {
				chunk = new JSONObject(data);
			} catch (JSONException e) {
				return; // not a chunk we can read; the rest may be
			}
			Object err = chunk.opt("error");
			if (err instanceof JSONObject) {
				error = ((JSONObject) err).optString("message", err.toString());
				return;
			} else if (err instanceof String) {
				error = (String) err;
				return;
			}
			if (chunk.optJSONObject("usage") != null) {
				usage = chunk.getJSONObject("usage");
			}
			JSONArray choices = chunk.optJSONArray("choices");
			JSONObject choice = choices == null ? null : choices.optJSONObject(0);
			if (choice != null && !choice.isNull("finish_reason") && !choice.optString("finish_reason", "").isEmpty()) {
				finished = true;
			}
			JSONObject delta = choice == null ? null
					: choice.optJSONObject("delta") != null ? choice.optJSONObject("delta") : choice.optJSONObject("message");
			if (delta == null) {
				return;
			}
			for (String field : new String[] { "reasoning", "reasoning_content" }) {
				Object value = delta.opt(field);
				if (value instanceof String) {
					reasoning.append((String) value);
				}
			}
			JSONArray pieces = delta.optJSONArray("tool_calls");
			for (int i = 0; pieces != null && i < pieces.length(); i++) {
				addCall(pieces.getJSONObject(i));
			}
			Object content = delta.opt("content");
			if (content instanceof String && !((String) content).isEmpty()) {
				text.append((String) content);
				if (progress != null) {
					progress.text(text.toString());
				}
			}
		}

		/** Adds a piece of a tool call: a new call, or more of one already started. */
		private void addCall(JSONObject piece) {
			String id = piece.optString("id", "");
			int index;
			if (piece.has("index")) {
				int server = piece.getInt("index");
				Integer slot = slots.get(server);
				if (slot == null || (!id.isEmpty() && !id.equals(calls.get(slot).optString("id", id)))) {
					// a new call: the first at this index, or one with another id than the call there
					slot = slot == null && (server >= calls.size() || !calls.get(server).has("id")) ? server : calls.size();
					slots.put(server, slot);
				}
				index = slot;
			} else if (!id.isEmpty() && !hasId(id)) {
				index = calls.size(); // a server that sends whole calls without an index
			} else {
				index = Math.max(0, calls.size() - 1);
			}
			while (calls.size() <= index) {
				calls.add(new JSONObject().put("type", "function").put("function", new JSONObject()));
				arguments.add(new StringBuilder());
			}
			JSONObject call = calls.get(index);
			if (!id.isEmpty()) {
				call.put("id", id);
			}
			JSONObject function = piece.optJSONObject("function");
			if (function == null) {
				return;
			}
			String name = function.optString("name", "");
			if (!name.isEmpty()) {
				call.getJSONObject("function").put("name", name);
			}
			Object args = function.opt("arguments");
			if (args instanceof JSONObject) {
				call.getJSONObject("function").put("arguments", args);
			} else if (args instanceof String) {
				arguments.get(index).append((String) args);
			}
		}

		private boolean hasId(String id) {
			for (JSONObject call : calls) {
				if (id.equals(call.optString("id", ""))) {
					return true;
				}
			}
			return false;
		}

		/**
		 * True if the stream said it ended, with {@code [DONE]} or a {@code finish_reason}
		 * (issue #913). A stream that closed without either was cut off: its reply may be half an
		 * answer or a tool call with half its arguments.
		 */
		boolean isComplete() {
			return done || finished;
		}

		/** The reply as a non-streamed API would have returned it. */
		JSONObject message() {
			JSONObject ret = new JSONObject().put("role", "assistant").put("content", text.toString());
			if (reasoning.length() > 0) {
				ret.put("reasoning", reasoning.toString());
			}
			JSONArray toolCalls = new JSONArray();
			for (int i = 0; i < calls.size(); i++) {
				JSONObject call = calls.get(i);
				JSONObject function = call.getJSONObject("function");
				if (!function.has("name")) {
					continue; // pieces of nothing
				}
				if (!call.has("id")) {
					call.put("id", "call_" + i);
				}
				if (!function.has("arguments")) {
					function.put("arguments", arguments.get(i).toString());
				}
				toolCalls.put(call);
			}
			if (toolCalls.length() > 0) {
				ret.put("tool_calls", toolCalls);
			}
			return ret;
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
			String root = OllamaApi.root(baseUrl);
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

	/**
	 * Words in a 429's body that mean a quota per day, not per minute, is used up (#1057). Gemini's
	 * free tier allows 500 requests a day per model and names the quota
	 * {@code GenerateRequestsPerDayPerProjectPerModel-FreeTier}; waiting a minute does not help then.
	 */
	private static final String[] PER_DAY = {"PerDay", "per day"};

	/**
	 * A sentence for the user; never includes the key. The provider's own message, when its body has
	 * one, follows in brackets: only its first line, because Gemini's runs on with links and quota
	 * names.
	 *
	 * <p>The body is read in both shapes seen so far: {@code {"error": ...}} (OpenAI, Ollama) and
	 * {@code [{"error": ...}]}, the array Gemini's OpenAI-compatible route answers with (#1057).
	 * Before that, every Gemini error lost its message.
	 */
	String describeError(Transport.Response response) {
		String body = response.getBody() == null ? "" : response.getBody();
		String detail = "";
		try {
			Object parsed = new JSONTokener(body).nextValue();
			if (parsed instanceof JSONArray && ((JSONArray) parsed).length() > 0) {
				parsed = ((JSONArray) parsed).opt(0); // Gemini: [{"error": {...}}]
			}
			Object error = parsed instanceof JSONObject ? ((JSONObject) parsed).opt("error") : null;
			if (error instanceof JSONObject) {
				detail = ((JSONObject) error).optString("message", "");
			} else if (error instanceof String) {
				detail = (String) error;
			}
		} catch (JSONException e) {
			// not JSON: no detail
		}
		int newline = detail.indexOf('\n');
		detail = (newline >= 0 ? detail.substring(0, newline) : detail).trim();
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
			what = mentionsAny(body, PER_DAY) ? DAILY_LIMIT : "too many requests (a rate or free-tier limit)";
			break;
		case 503:
			// Gemini answers 503 when the model is overloaded; it passes within seconds or minutes
			what = BUSY;
			break;
		default:
			what = "error " + response.getStatus();
		}
		return host() + ": " + what + (detail.isEmpty() ? "" : " (" + detail + ")");
	}

	/** The words of {@link #describeError} for a 429 on a daily quota: try again tomorrow, not in a minute. */
	static final String DAILY_LIMIT = "the daily request limit is used up (it resets the next day)";

	/** The words of {@link #describeError} for a 503: the provider is overloaded for now. */
	static final String BUSY = "the service is busy (try again in a minute)";

	private static boolean mentionsAny(String text, String[] words) {
		for (String w : words) {
			if (text.contains(w)) {
				return true;
			}
		}
		return false;
	}
}
