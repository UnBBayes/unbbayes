package unbbayes.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;

/**
 * The UnBBayes Assistant's conversation engine (issue #488; sections 4 and 9 of the LLM plan).
 * GUI-free: the editor's panel (issue #489) shows its {@link Turn}s and calls
 * {@link #apply()} or {@link #reject()}.
 * <p>
 * How a turn works:
 * <ol>
 * <li>The user's message goes to the model with the tools: the read-only actions
 * ({@link #READ_TOOLS}), the edit actions ({@link #EDIT_TOOLS}) and {@code search_docs}.</li>
 * <li>Read-only calls and docs searches run at once, and their results go back to the model,
 * up to {@link #MAX_ROUNDS} times.</li>
 * <li>Edit calls do not run. They become a {@link Proposal} the user sees. {@link #apply()}
 * runs them as one undo step (all or nothing) and tells the model what happened;
 * {@link #reject()} tells the model the user said no. Nothing in the network changes
 * without the user's click.</li>
 * <li>The answer's decimals are checked against the numbers the tools and the user gave
 * ({@link NumberCheck}); unsupported ones are listed in {@link Turn#getUnsupportedNumbers()}
 * so the panel can flag them.</li>
 * </ol>
 * Not thread-safe: the panel calls it from one background thread at a time.
 */
public class Assistant {

	/** Actions the model may run at once: they never change the network or the evidence. */
	public static final Set<String> READ_TOOLS = Collections.unmodifiableSet(new LinkedHashSet<String>(
			Arrays.asList("describe_network", "get_cpt", "query", "d_separated", "expected_utilities")));
	/** Actions the model may only propose; the user applies them. */
	public static final Set<String> EDIT_TOOLS = Collections.unmodifiableSet(new LinkedHashSet<String>(Arrays
			.asList("add_node", "remove_node", "rename_node", "set_states", "add_edge", "remove_edge", "set_cpt")));
	/** The docs search tool's name. */
	public static final String SEARCH_DOCS = "search_docs";
	/** Most model calls for one user message, so a confused model cannot loop forever. */
	public static final int MAX_ROUNDS = 6;
	/** Docs sections returned per search. */
	static final int DOCS_HITS = 3;

	/** One tool call the assistant ran or proposed, for the panel's "what I did" list. */
	public static final class Step {
		private final String tool;
		private final JSONObject arguments;
		private final boolean ok;
		private final String summary;

		Step(String tool, JSONObject arguments, boolean ok, String summary) {
			this.tool = tool;
			this.arguments = arguments;
			this.ok = ok;
			this.summary = summary;
		}

		public String getTool() {
			return tool;
		}

		public JSONObject getArguments() {
			return arguments;
		}

		public boolean isOk() {
			return ok;
		}

		/** The result's one-line summary, or the error. */
		public String getSummary() {
			return summary;
		}
	}

	/** Edits the model proposes; nothing has changed yet. */
	public static final class Proposal {
		private final List<ChatClient.ToolCall> calls;

		Proposal(List<ChatClient.ToolCall> calls) {
			this.calls = Collections.unmodifiableList(new ArrayList<ChatClient.ToolCall>(calls));
		}

		/** The proposed calls, in order. */
		public List<ChatClient.ToolCall> getCalls() {
			return calls;
		}

		/** One line per call, e.g. {@code add_edge {"from":"Flu","to":"Fever"}}, for the panel. */
		public List<String> describe() {
			List<String> ret = new ArrayList<String>();
			for (ChatClient.ToolCall call : calls) {
				ret.add(call.getName() + " " + call.getArguments());
			}
			return ret;
		}

		/** The calls in the core's {@code batch} form. */
		JSONArray toBatch() {
			JSONArray ret = new JSONArray();
			for (ChatClient.ToolCall call : calls) {
				ret.put(new JSONObject().put("action", call.getName()).put("args", call.getArguments()));
			}
			return ret;
		}
	}

	/** What the panel shows after a message, an apply or a reject. */
	public static final class Turn {
		private final String text;
		private final List<Step> steps;
		private final Proposal proposal;
		private final List<String> unsupportedNumbers;
		private final List<String> sources;

		Turn(String text, List<Step> steps, Proposal proposal, List<String> unsupportedNumbers, List<String> sources) {
			this.text = text;
			this.steps = Collections.unmodifiableList(steps);
			this.proposal = proposal;
			this.unsupportedNumbers = Collections.unmodifiableList(unsupportedNumbers);
			this.sources = Collections.unmodifiableList(sources);
		}

		/** The model's answer; may be empty if it only proposed edits. */
		public String getText() {
			return text;
		}

		/** The tools run (or refused) in this turn, in order. */
		public List<Step> getSteps() {
			return steps;
		}

		/** Edits waiting for the user, or null. */
		public Proposal getProposal() {
			return proposal;
		}

		/** Decimals in the answer that no tool or user message produced; empty if none. */
		public List<String> getUnsupportedNumbers() {
			return unsupportedNumbers;
		}

		/** Docs pages the docs search returned in this turn, to link under the answer. */
		public List<String> getSources() {
			return sources;
		}
	}

	private final ChatClient client;
	private final Workspace workspace;
	private final ActionRegistry registry;
	private final DocsSearch docs;
	private final Locale locale;
	private final List<JSONObject> messages = new ArrayList<JSONObject>();
	/** Text of every tool result and user message so far, for the number check. */
	private final List<String> knownText = new ArrayList<String>();
	private Proposal pending;
	/** Tool calls of the pending reply that ran at once: their results wait for the proposal's. */
	private final List<JSONObject> pendingResults = new ArrayList<JSONObject>();

	/**
	 * @param client    the model
	 * @param workspace where tools run
	 * @param registry  the actions, for their descriptions and schemas
	 * @param docs      the docs search; null to leave out {@code search_docs}
	 * @param locale    the user's language, for the answer
	 */
	public Assistant(ChatClient client, Workspace workspace, ActionRegistry registry, DocsSearch docs, Locale locale) {
		this.client = client;
		this.workspace = workspace;
		this.registry = registry;
		this.docs = docs;
		this.locale = locale == null ? Locale.ENGLISH : locale;
		messages.add(new JSONObject().put("role", "system").put("content", systemPrompt(this.locale)));
	}

	/** The system prompt: a tutor that takes its numbers from UnBBayes. */
	static String systemPrompt(Locale locale) {
		return "You are the UnBBayes Assistant, a tutor inside UnBBayes, a tool for Bayesian networks and "
				+ "influence diagrams. You help the user understand and build the network open in the editor.\n"
				+ "Rules:\n"
				+ "1. Every probability, expected utility or other number about the network must come from a "
				+ "tool result (describe_network, get_cpt, query, d_separated, expected_utilities). Never "
				+ "compute or guess one yourself. For any probability, call query: it computes exact values "
				+ "from the tables already in the network. If a tool fails, say so.\n"
				+ "2. When the user is learning, explain the idea with their network as the example, and "
				+ "give a hint before giving away an answer to an exercise.\n"
				+ "3. Tables loaded with the network are set. Ask the user for numbers only for the tables "
				+ "describe_network lists in defaultTables, never invent them.\n"
				+ "4. To change the network, call the edit tools (add_node, add_edge, set_cpt, ...). They are "
				+ "not run at once: the user sees them as a proposal and applies or rejects it. Propose "
				+ "everything one change needs together, and say in one sentence what it does. When the user "
				+ "names a new node, use exactly that name.\n"
				+ "5. For questions about UnBBayes itself (menus, file formats, plug-ins), call search_docs "
				+ "and cite the pages you used.\n"
				+ "6. Be brief. Answer in the user's language (their interface language is "
				+ locale.getDisplayLanguage(Locale.ENGLISH) + ").";
	}

	/** The tool definitions sent to the model, in the chat-completions form. */
	JSONArray tools() {
		JSONArray ret = new JSONArray();
		for (Action action : registry.getActions()) {
			boolean read = READ_TOOLS.contains(action.getName());
			if (!read && !EDIT_TOOLS.contains(action.getName())) {
				continue;
			}
			String description = action.getDescription()
					+ (read ? "" : " (Proposed to the user, who applies or rejects it.)");
			ret.put(function(action.getName(), description, action.getInputSchema()));
		}
		if (docs != null) {
			ret.put(function(SEARCH_DOCS,
					"Searches the UnBBayes documentation and returns the best sections with their addresses.",
					new JSONObject().put("type", "object")
							.put("properties", new JSONObject().put("query",
									new JSONObject().put("type", "string").put("description", "What to look for")))
							.put("required", new JSONArray().put("query"))));
		}
		return ret;
	}

	private static JSONObject function(String name, String description, JSONObject parameters) {
		return new JSONObject().put("type", "function").put("function",
				new JSONObject().put("name", name).put("description", description).put("parameters", parameters));
	}

	/** The pending proposal, or null. */
	public Proposal getPending() {
		return pending;
	}

	/**
	 * Sends a user message and runs the model until it answers or proposes edits.
	 *
	 * @throws IllegalStateException if a proposal is waiting; apply or reject it first
	 * @throws ChatClient.ChatException if the model cannot be reached
	 */
	public Turn ask(String text) throws ChatClient.ChatException {
		if (pending != null) {
			throw new IllegalStateException("a proposal is waiting: apply or reject it first");
		}
		knownText.add(text);
		List<Step> steps = new ArrayList<Step>();
		Set<String> sources = new LinkedHashSet<String>();
		String content = docs != null && !mentionsNetwork(text) ? withDocs(text, steps, sources) : text;
		messages.add(new JSONObject().put("role", "user").put("content", content));
		return run(steps, sources);
	}

	/**
	 * Searches the docs for a question about UnBBayes itself before the model sees it, and adds
	 * the results to the user's message. The evaluation of #661 found small models answering such
	 * questions from memory, wrongly, instead of searching. (A made-up search_docs call in the
	 * history would be simpler, but Gemini refuses tool calls it did not make, with a 400.)
	 * Nothing is added if the search fails (e.g. offline) or finds nothing.
	 *
	 * @return the text to send: the question, then the docs found for it
	 */
	private String withDocs(String question, List<Step> steps, Set<String> sources) {
		List<DocsSearch.Hit> hits;
		try {
			hits = docs.search(question, DOCS_HITS, locale);
		} catch (IOException e) {
			return question;
		}
		if (hits.isEmpty()) {
			return question;
		}
		JSONArray results = docsResults(hits, sources);
		knownText.add(results.toString());
		steps.add(new Step(SEARCH_DOCS, new JSONObject().put("query", question), true,
				hits.size() + " docs sections for \"" + question + "\""));
		return question + "\n\n" + DOCS_NOTE + results;
	}

	/** Introduces the docs added to a question by {@link #withDocs}. */
	static final String DOCS_NOTE = "(UnBBayes searched its documentation for this question. Use these "
			+ "sections, cite the pages you use, and call search_docs if they don't answer it.)\n";

	/**
	 * True if the question names a node of the open network, by name or by description ("lung
	 * cancer", "B", "(S)"): then it is about the network, and the docs are not searched first.
	 * A one-letter name counts only as a capital letter on its own, not at the start of the
	 * question ("A patient ..." does not name node A).
	 */
	boolean mentionsNetwork(String question) {
		ActionResult described = workspace.read("describe_network", new JSONObject());
		if (!described.isOk() || described.getData() == null) {
			return false;
		}
		JSONArray nodes = described.getData().optJSONArray("nodes");
		if (nodes == null) {
			return false;
		}
		String text = " " + normalizedText(question) + " ";
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject node = nodes.getJSONObject(i);
			String name = node.optString("name", "");
			if (name.length() == 1) {
				if (java.util.regex.Pattern.compile("(?<!^)(?<![\\p{L}\\p{N}])" + java.util.regex.Pattern.quote(name)
						+ "(?![\\p{L}\\p{N}])").matcher(question.trim()).find()) {
					return true;
				}
			} else if (!name.isEmpty() && text.contains(" " + normalizedText(name) + " ")) {
				return true;
			}
			String description = normalizedText(node.optString("description", ""));
			if (!description.isEmpty() && text.contains(" " + description + " ")) {
				return true;
			}
			// the description's last word, if it says something ("bronchitis", "cancer", not "ray")
			String[] words = description.split(" ");
			String last = words[words.length - 1];
			if (last.length() >= 5 && text.contains(" " + last + " ")) {
				return true;
			}
		}
		return false;
	}

	/** Lower case, letters and digits, single spaces: how {@link #mentionsNetwork} compares text. */
	static String normalizedText(String text) {
		return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
	}

	/**
	 * Applies the pending proposal as one undo step, tells the model the outcome, and lets it
	 * continue (e.g. to query the changed network).
	 *
	 * @throws IllegalStateException if nothing is pending
	 */
	public Turn apply() throws ChatClient.ChatException {
		Proposal proposal = takePending();
		ActionResult result = workspace.apply(proposal.toBatch(), null);
		List<Step> steps = new ArrayList<Step>();
		steps.add(new Step("batch", new JSONObject().put("actions", proposal.toBatch()), result.isOk(),
				summary(result)));
		String outcome = result.isOk() ? "Applied by the user: " + result.toJSON()
				: "The user applied this, but it failed, so nothing changed: " + result.toJSON();
		answerProposal(proposal, outcome);
		return run(steps, new LinkedHashSet<String>());
	}

	/**
	 * Rejects the pending proposal; the model is told the user said no and answers.
	 *
	 * @param reason what the user said, or null
	 */
	public Turn reject(String reason) throws ChatClient.ChatException {
		Proposal proposal = takePending();
		answerProposal(proposal, "The user rejected this change; nothing was changed."
				+ (reason == null || reason.trim().isEmpty() ? "" : " They said: " + reason));
		if (reason != null) {
			knownText.add(reason);
		}
		return run(new ArrayList<Step>(), new LinkedHashSet<String>());
	}

	/** Forgets the conversation (the network is unchanged). */
	public void reset() {
		JSONObject system = messages.get(0);
		messages.clear();
		messages.add(system);
		knownText.clear();
		pending = null;
		pendingResults.clear();
	}

	/** The conversation so far, the system message first; for tests and a transcript export. */
	public List<JSONObject> getMessages() {
		return Collections.unmodifiableList(messages);
	}

	private Proposal takePending() {
		if (pending == null) {
			throw new IllegalStateException("no proposal is waiting");
		}
		Proposal ret = pending;
		pending = null;
		return ret;
	}

	/** Gives every proposed call its tool result, after the results of the calls that ran. */
	private void answerProposal(Proposal proposal, String outcome) {
		messages.addAll(pendingResults);
		pendingResults.clear();
		for (ChatClient.ToolCall call : proposal.getCalls()) {
			messages.add(toolMessage(call, outcome));
		}
		knownText.add(outcome);
	}

	/** The model loop: run read-only tools until an answer or a proposal. */
	private Turn run(List<Step> steps, Set<String> sources) throws ChatClient.ChatException {
		JSONArray tools = tools();
		for (int round = 0; round < MAX_ROUNDS; round++) {
			ChatClient.Reply reply = client.complete(messages, tools);
			messages.add(reply.getMessage());
			if (reply.getToolCalls().isEmpty()) {
				return finish(reply.getText(), steps, null, sources);
			}
			List<ChatClient.ToolCall> edits = new ArrayList<ChatClient.ToolCall>();
			List<JSONObject> results = new ArrayList<JSONObject>();
			for (ChatClient.ToolCall call : reply.getToolCalls()) {
				if (EDIT_TOOLS.contains(call.getName())) {
					edits.add(call);
				} else {
					results.add(runTool(call, steps, sources));
				}
			}
			if (!edits.isEmpty()) {
				// the API needs a result for every call before the next request: the ones that
				// ran wait here, the edits get theirs when the user decides
				pending = new Proposal(edits);
				pendingResults.addAll(results);
				return finish(reply.getText(), steps, pending, sources);
			}
			messages.addAll(results);
		}
		// too many rounds: ask the model to answer with what it has, without tools
		messages.add(new JSONObject().put("role", "user").put("content",
				"(UnBBayes: the tool limit for this message was reached. Answer now with what you have.)"));
		ChatClient.Reply reply = client.complete(messages, null);
		messages.add(reply.getMessage());
		return finish(reply.getText(), steps, null, sources);
	}

	/** Runs a read-only tool or a docs search; anything else is refused with an error result. */
	private JSONObject runTool(ChatClient.ToolCall call, List<Step> steps, Set<String> sources) {
		String content;
		boolean ok;
		String summary;
		if (SEARCH_DOCS.equals(call.getName()) && docs != null) {
			String query = call.getArguments().optString("query", "");
			try {
				return docsResult(call, docs.search(query, DOCS_HITS, locale), steps, sources);
			} catch (IOException e) {
				content = error("docs_unavailable", "The docs could not be searched: " + e.getMessage());
				ok = false;
				summary = e.getMessage();
			}
		} else if (READ_TOOLS.contains(call.getName())) {
			ActionResult result = workspace.read(call.getName(), call.getArguments());
			content = result.toJSON().toString();
			ok = result.isOk();
			summary = summary(result);
		} else {
			content = error("unknown_tool", "There is no tool named " + call.getName() + " here.");
			ok = false;
			summary = "no such tool";
		}
		steps.add(new Step(call.getName(), call.getArguments(), ok, summary));
		knownText.add(content);
		return toolMessage(call, content);
	}

	/** The tool message for a docs search the model asked for, recorded as a step. */
	private JSONObject docsResult(ChatClient.ToolCall call, List<DocsSearch.Hit> found, List<Step> steps,
			Set<String> sources) {
		JSONArray hits = docsResults(found, sources);
		String content = new JSONObject().put("ok", true).put("results", hits).toString();
		String query = call.getArguments().optString("query", "");
		steps.add(new Step(call.getName(), call.getArguments(), true, hits.length() + " docs sections for \"" + query + "\""));
		knownText.add(content);
		return toolMessage(call, content);
	}

	/** The hits as JSON (title, url, text); their pages become the answer's sources. */
	private static JSONArray docsResults(List<DocsSearch.Hit> found, Set<String> sources) {
		JSONArray hits = new JSONArray();
		for (DocsSearch.Hit hit : found) {
			hits.put(new JSONObject().put("title", hit.getTitle()).put("url", hit.getUrl()).put("text", hit.getText()));
			sources.add(hit.getUrl());
		}
		return hits;
	}

	private static String error(String code, String message) {
		return new JSONObject().put("ok", false)
				.put("error", new JSONObject().put("code", code).put("message", message)).toString();
	}

	private static String summary(ActionResult result) {
		return result.isOk() ? result.getSummary() : result.getError().getMessage();
	}

	private static JSONObject toolMessage(ChatClient.ToolCall call, String content) {
		return new JSONObject().put("role", "tool").put("tool_call_id", call.getId()).put("name", call.getName())
				.put("content", content);
	}

	private Turn finish(String text, List<Step> steps, Proposal proposal, Set<String> sources) {
		List<String> unsupported = NumberCheck.unsupported(text, knownText);
		return new Turn(text, steps, proposal, new ArrayList<String>(new LinkedHashSet<String>(unsupported)),
				new ArrayList<String>(sources));
	}

	/** For tests: whether a tool name is offered. */
	static Set<String> names(JSONArray tools) {
		Set<String> ret = new HashSet<String>();
		for (int i = 0; i < tools.length(); i++) {
			ret.add(tools.getJSONObject(i).getJSONObject("function").getString("name"));
		}
		return ret;
	}
}
