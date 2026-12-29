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
import java.util.regex.Pattern;

import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.StepUndo;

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
 * <li>Edit calls run at once (issue #702): the edits of one model reply run as one undo step,
 * all or nothing, and become a {@link Change} the panel shows with an Undo button. The model
 * gets the result (or the error, and may try again). When the user undoes or redoes a change,
 * by the card or by Edit &gt; Undo, the model is told with their next message.</li>
 * <li>With {@code askFirst} (the "Ask before changing my network" setting), edit calls do not
 * run. They become a {@link Proposal} the user sees. {@link #apply()} runs them as one undo
 * step and tells the model what happened; {@link #reject()} tells the model the user said no.</li>
 * <li>The answer's decimals are checked against the numbers the tools and the user gave
 * ({@link NumberCheck}); unsupported ones are listed in {@link Turn#getUnsupportedNumbers()}
 * so the panel can flag them.</li>
 * </ol>
 * Pacing (issue #723): {@link #stop()} ends a turn after the tool that is running, and with
 * {@link #setStepByStep step by step} on, a turn pauses after each model reply that changed the
 * network or showed evidence, until {@link #next()}.
 * <p>
 * Not thread-safe: the panel calls it from one background thread at a time. Only {@link #stop()}
 * may be called from another thread.
 */
public class Assistant {

	/**
	 * Actions the assistant never offers the model, whatever {@link Action#isReadOnly()} says
	 * (#862). Every other action is offered: read-only ones as {@link #READ_TOOLS}, the rest as
	 * {@link #EDIT_TOOLS}, so a new action reaches the assistant without editing a list here.
	 * <ul>
	 * <li>{@code new_network}, {@code create_network}, {@code open_network}: the assistant works on
	 * the network open in the user's window; replacing it would also drop the window's undo
	 * history.</li>
	 * <li>{@code save_network}: saving is the user's (File &gt; Save); the model has no file to
	 * name.</li>
	 * <li>{@code set_evidence}, {@code clear_evidence}: evidence goes through
	 * {@code show_in_window}, which shows it in the user's window; what-ifs go through
	 * {@code query}'s own evidence.</li>
	 * <li>{@code compile}: {@code query} compiles when needed; one tool fewer for small models.</li>
	 * <li>{@code undo}, {@code redo}: the user undoes a change from its card or with Edit &gt; Undo,
	 * and the model is told.</li>
	 * <li>{@code batch}: the edits of one model reply already run as one undo step.</li>
	 * </ul>
	 */
	public static final Set<String> NOT_OFFERED = Collections.unmodifiableSet(new LinkedHashSet<String>(
			Arrays.asList("new_network", "create_network", "open_network", "save_network", "set_evidence",
					"clear_evidence", "compile", "undo", "redo", "batch")));
	/**
	 * Actions of the standard registry the model may run at once: the read-only ones
	 * ({@link Action#isReadOnly()}) not in {@link #NOT_OFFERED}. An assistant built on another
	 * registry derives its own the same way.
	 */
	public static final Set<String> READ_TOOLS = readTools(ActionRegistry.standard());
	/**
	 * Actions of the standard registry that change the network, run at once as a {@link Change}
	 * or proposed with askFirst: those that are not read-only and not in {@link #NOT_OFFERED}.
	 */
	public static final Set<String> EDIT_TOOLS = editTools(ActionRegistry.standard());
	/** The docs search tool's name. */
	public static final String SEARCH_DOCS = "search_docs";
	/**
	 * The tool that opens an empty network in a new editor window and moves the conversation
	 * there (#1274). Offered only when the host can open one ({@link #setWindowOpener}): the
	 * desktop editor, not MCP, the web editor or a plain session.
	 */
	public static final String NEW_WINDOW = "new_network_window";
	/** What {@link #NEW_WINDOW} does, for the model (#1274). */
	static final String NEW_WINDOW_DESCRIPTION = "Opens an empty network in a new window and makes it the one you "
			+ "work on; the network that was open stays as it was, with its undo history. Use it when the user asks "
			+ "for a new network, or to start over with a different one; never build a new network inside the open "
			+ "one.";

	/**
	 * Opens an empty network in a new window, for {@link #NEW_WINDOW} (#1274). The desktop panel
	 * implements it with the editor's File &gt; New; tests with a new
	 * {@link SessionWorkspace}.
	 */
	public interface WindowOpener {
		/**
		 * Opens the window and selects it. Called on the assistant's thread: an implementation
		 * that touches Swing must hand the work to the event thread and wait for it.
		 *
		 * @return the new network's workspace, or null if no window could be opened
		 */
		Workspace open();
	}
	/**
	 * Most model calls for one user message, so a confused model cannot loop forever. Some local
	 * models make one edit per reply despite the prompt, and a "more complex network" took 22
	 * edits with qwen3.5:9b and ran out at 24 before showing it (#711), hence 40.
	 */
	public static final int MAX_ROUNDS = 40;
	/**
	 * Sent when {@link #MAX_ROUNDS} is reached. The model answers without tools, so it must not
	 * work out probabilities itself (a model that builds one edit per reply ran out mid-build
	 * and then computed posteriors by hand, which the number check flagged; #711).
	 */
	static final String LIMIT_NOTE = "(UnBBayes: the tool limit for this message was reached. Say briefly what "
			+ "you did and what is left, and that the user can say \"continue\". Do not state any probability or "
			+ "number that a tool did not give you.)";
	/**
	 * Sent once per message when the model answers in text alone with numbers no tool gave it
	 * (#711). A local model asked for "a more complex network" wrote the whole network and its
	 * probabilities as text in one reply: nothing happened in the window and every number was
	 * flagged. The note sends it back to the tools; {@code %s} is the list of numbers.
	 */
	static final String TOOLS_NOTE = "(UnBBayes: your reply was not shown to the user. It states numbers that no "
			+ "tool returned: %s. Do not answer in text alone: do the work in the user's window with the tools, "
			+ "one step at a time. Build or change the network with the edit tools (put table values in with "
			+ "set_cpt, not in your text), show results with show_in_window, and quote only numbers the tools "
			+ "return. If no tool can answer, say so briefly without those numbers.)";
	/**
	 * Sent once per message when the network is empty, nothing was built or shown (reads such as
	 * describe_network may have run), and the model answered in text (#719): in the hands-on
	 * evaluation, qwen3.5:9b answered "build a small network with me" with a description of a
	 * network it never built, or with "the user will ask me to proceed".
	 */
	static final String NO_TOOLS_NOTE = "(UnBBayes: your reply was not shown to the user. The network is empty "
			+ "and nothing happened in the user's window. If the user wants a network, build it now with the "
			+ "edit tools, explaining each step as you go, without waiting to be asked, then show it working "
			+ "with show_in_window. If they asked a question rather than for a network, give the same answer "
			+ "again.)";
	/**
	 * Sent once per message when an answer names tools or shows JSON (#1728): in Rommel's alpha 2
	 * test the assistant told him to call {@code show_in_window({...})}, {@code junction_tree} and
	 * {@code evidence_impact}. {@code %s} lists what was found. If the next answer still has one,
	 * {@link ToolMentions#rewrite} puts plain words in its place and the turn records it.
	 */
	static final String NAMES_NOTE = "(UnBBayes: your reply was not shown to the user. It names tools or shows "
			+ "JSON (%s), which the user cannot use. Do the action yourself with the tools and say in plain "
			+ "words what happened; if it is the user's to do, name the place in UnBBayes in bold, as rule 8 "
			+ "says. Then give your answer again without tool names, JSON or argument names.)";
	/** Shorter text answers than this on an empty network are let through: a greeting or a redirect. */
	static final int NO_TOOLS_MIN_LENGTH = 160;
	/**
	 * Sent once per message when a text-only reply ends by saying what the model will do next
	 * (#857). In the evaluation on main, all four of qwen3.5:9b's failures in one run were
	 * replies like "Now I'll add the next node, Bronchitis:" with no tool call, so the turn
	 * ended halfway. See {@link #announcesNextStep(String)}.
	 */
	static final String PROMISE_NOTE = "(UnBBayes: your reply was not shown to the user. It ends by saying "
			+ "what you will do next, but you made no tool call, so nothing happened. Do that step now with the "
			+ "tools. If the work is already done, say so plainly instead.)";
	/** How much of the end of a reply {@link #announcesNextStep(String)} looks at, in characters. */
	static final int PROMISE_TAIL = 400;
	/**
	 * Words near the end of a reply that mean it hands over to the user (an offer, a question or a
	 * request such as "please tell me how likely..."), so a promise before them is not a step left
	 * undone. English and Portuguese, lower case.
	 */
	private static final Pattern HANDS_OVER = Pattern.compile(
			"let me know|would you like|do you want|if you(?:'d| would)? like|if you want|shall i|should i"
					+ "|want me to|tell me|please|quer que|gostaria|se quiser|se preferir|me avise|me diga|diga-me"
					+ "|por favor|informe|posso\\b");
	/**
	 * A promise of a next step: "I'll", "let me", "now I", "next, I", "I need to", "let's", and
	 * in Portuguese "vou" (as in "agora vou"), "vamos", "preciso".
	 */
	private static final Pattern PROMISE = Pattern.compile(
			"\\b(?:i'll|i will|i'm going to|i am going to|let me|let's|i need to|now i|next,? i|then i"
					+ "|first,? i|vou|vamos|preciso)\\b");
	/**
	 * Sent when a build stops with tables still to fill in (#3069), whatever the reply says: a
	 * question, a promise or numbers in the text. {@code %s} lists the nodes. The source rule is
	 * repeated so that being sent back never makes a guess look like data (#735).
	 */
	static final String BUILD_NOTE = "(UnBBayes: your reply was not shown to the user, because the network does "
			+ "not work yet. The user asked for a working network and left the numbers to you, so don't ask. "
			+ "These nodes still have no table: %s. If a node or an arrow is missing, add it first. Then call "
			+ "set_cpt for each of these nodes: use the user's numbers where they gave any, and otherwise your own "
			+ "estimates with source \"llm\", never another source for a number you chose. Then call "
			+ "show_in_window.)";
	/** Sent when Ollama could not read a tool call in the middle of a build, even after a retry (#3069). */
	static final String MALFORMED_NOTE = "(UnBBayes: your last tool call could not be read, so nothing of it ran. "
			+ "Go on with the build, with one simple tool call per reply.)";
	/** Sent when every table is in but the network could not be compiled (#3069); {@code %s} is the error. */
	static final String NOT_SHOWN_NOTE = "(UnBBayes: your reply was not shown to the user. Every table is filled "
			+ "in, but the network could not be compiled: %s. Fix it with the edit tools, then call "
			+ "show_in_window.)";
	/** Sent once after UnBBayes itself finished a build (#3069); {@code %s} is what the window shows. */
	static final String FINISHED_NOTE = "(UnBBayes: your reply was not shown to the user. Every table is filled "
			+ "in, and the network is now arranged, compiled and shown in the user's window: %s. Now give the "
			+ "answer in the four parts of rule 5, quoting only the numbers in the tables and in this result.)";
	/** What {@link Workspace#SHOW} does, for the model. */
	static final String SHOW_DESCRIPTION = "Works in the user's window, so they watch it happen: compiles the "
			+ "network if needed (the window switches to run mode with probability bars), removes the evidence in "
			+ "'clear' (or all of it with 'clear_all'), enters 'evidence', propagates, and returns the evidence and "
			+ "the posteriors now shown. Evidence already set stays unless cleared. Use it to answer any question "
			+ "about probabilities given evidence, one step at a time.";
	/** Docs sections returned per search. */
	static final int DOCS_HITS = 3;
	/**
	 * Sent by {@link #next()} when the user clicks Next after a step-by-step pause (issue #723).
	 * The conversation then goes on as if it had not paused.
	 */
	static final String NEXT_NOTE = "(UnBBayes: the user clicked Next. Go on with the next step.)";
	/** Put before the user's next message after they stopped a turn (issue #723). */
	static final String STOPPED_NOTE = "(UnBBayes: the user clicked Stop, so you stopped after the last tool "
			+ "result above. Do not go on with that work unless they ask.)";
	/** The result of a tool call that did not run because the user clicked Stop (issue #723). */
	static final String NOT_RUN = "{\"ok\":false,\"error\":{\"code\":\"stopped\",\"message\":"
			+ "\"Not run: the user clicked Stop.\"}}";

	/** One tool call the assistant ran or proposed, for the panel's "what I did" list. */
	public static final class Step {
		private final String tool;
		private final JSONObject arguments;
		private final boolean ok;
		private final String summary;
		private final JSONObject data;

		Step(String tool, JSONObject arguments, boolean ok, String summary) {
			this(tool, arguments, ok, summary, null);
		}

		/**
		 * @param data the tool result's data, for the panel to draw (#919: a suggested table);
		 *             null when the step failed or has nothing to draw
		 */
		Step(String tool, JSONObject arguments, boolean ok, String summary, JSONObject data) {
			this.tool = tool;
			this.arguments = arguments;
			this.ok = ok;
			this.summary = summary;
			this.data = data;
		}

		/** The result's data when the step succeeded (a suggested table, for example), or null. */
		public JSONObject getData() {
			return data;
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

	/**
	 * Edits that ran at once, as one undo step (issue #702). The panel shows them as a card with
	 * Undo and Redo, which work on exactly this step of the editor's history.
	 */
	public static final class Change {
		private final int id;
		private final List<ChatClient.ToolCall> calls;
		private final ActionResult result;
		private final UndoableEdit step;
		private final String note;
		/**
		 * Where the change ran. The conversation may move to a new window after it (#1274), and
		 * its card must still undo it in the window it changed.
		 */
		private Workspace workspace;
		/** Whether the model was last told this change is undone. */
		private boolean reportedUndone;

		Change(int id, List<ChatClient.ToolCall> calls, ActionResult result, UndoableEdit step, String note) {
			this.id = id;
			this.note = note == null ? "" : note;
			this.calls = Collections.unmodifiableList(new ArrayList<ChatClient.ToolCall>(calls));
			this.result = result;
			this.step = step;
		}

		/**
		 * What the model wrote in the reply that made this change, usually why and how (issue
		 * #711: a step of a live tutorial); empty if it wrote nothing. Shown before the card.
		 */
		public String getNote() {
			return note;
		}

		/** A number unique in this conversation, for the panel's links. */
		public int getId() {
			return id;
		}

		/** The edit calls, in order. */
		public List<ChatClient.ToolCall> getCalls() {
			return calls;
		}

		/**
		 * What each call did, in order: the {@code data} of each action's result in the batch
		 * (real node names, after the core resolved labels); empty objects if unknown.
		 */
		public List<JSONObject> getResults() {
			List<JSONObject> ret = new ArrayList<JSONObject>();
			JSONArray results = result.getData() == null ? null : result.getData().optJSONArray("results");
			for (int i = 0; i < calls.size(); i++) {
				JSONObject one = results == null ? null : results.optJSONObject(i);
				JSONObject data = one == null ? null : one.optJSONObject("data");
				ret.add(data == null ? new JSONObject() : data);
			}
			return ret;
		}

		/**
		 * True if the card can undo or redo the change now: it recorded a step and the editor's
		 * history still holds it (it drops an undone step once something else is done).
		 */
		public boolean isUndoable() {
			return !StepUndo.isGone(step);
		}

		/**
		 * True if the change is undone, by the card or by Edit &gt; Undo, including one the
		 * history has since dropped.
		 */
		public boolean isUndone() {
			return StepUndo.isUndone(step);
		}

		UndoableEdit getStep() {
			return step;
		}

		/** The workspace the change ran in; null for one made outside {@link Assistant}. */
		Workspace getWorkspace() {
			return workspace;
		}
	}

	/**
	 * Evidence the assistant showed in the user's window with {@link Workspace#SHOW} (issue
	 * #711): what it set and cleared, and the posteriors after propagating. The panel draws it
	 * as a card with a Clear link.
	 */
	public static final class Shown {
		private final int id;
		private final JSONObject data;

		Shown(int id, JSONObject data) {
			this.id = id;
			this.data = data == null ? new JSONObject() : data;
		}

		/** A number unique in this conversation, for the panel's links. */
		public int getId() {
			return id;
		}

		/** The evidence in the window after this step: node name to state, or to an object as in {@link unbbayes.actions.Finding}. */
		public JSONObject getEvidence() {
			JSONObject ret = data.optJSONObject("evidence");
			return ret == null ? new JSONObject() : ret;
		}

		/** @return the unit of a number with evidence, as it was in this step; null if it had none (#3775) */
		public String getUnit(String node) {
			JSONObject units = data.optJSONObject("units");
			return units == null ? null : units.optString(node, null);
		}

		/** The nodes whose evidence this step removed. */
		public List<String> getCleared() {
			List<String> ret = new ArrayList<String>();
			JSONArray cleared = data.optJSONArray("cleared");
			for (int i = 0; cleared != null && i < cleared.length(); i++) {
				ret.add(cleared.getString(i));
			}
			return ret;
		}

		/** The posteriors after propagating, as the workspace returned them. */
		public JSONArray getPosteriors() {
			JSONArray ret = data.optJSONArray("posteriors");
			return ret == null ? new JSONArray() : ret;
		}
	}

	/**
	 * Hears each part of a turn as it happens, so the panel can show a walkthrough step by step
	 * instead of all at the end (issue #711). Called on the thread that runs {@link #ask}.
	 */
	public interface Listener {
		/** Text the model wrote with tool calls: what it is about to do, or why. */
		default void note(String text) {
		}

		/** A tool that ran (or failed). */
		default void step(Step step) {
		}

		/** Edits that ran, as one undoable change. */
		default void change(Change change) {
		}

		/** Evidence shown in the window. */
		default void shown(Shown shown) {
		}

		/**
		 * The text of the reply the model is writing now, so far (issue #723; only when the
		 * client streams, see {@link ChatClient#setStreaming}). It is a draft: its numbers are not
		 * checked yet, and a reply that gets sent back to the tools is never shown. Called with ""
		 * when the reply is complete, before {@link #note} or the end of the turn; the panel then
		 * drops the draft.
		 */
		default void draft(String text) {
		}
	}

	/** What the panel shows after a message, an apply or a reject. */
	public static final class Turn {
		private final String text;
		private final List<Step> steps;
		private final Proposal proposal;
		private final List<Change> changes;
		private final List<String> unsupportedNumbers;
		private final List<String> sources;
		private final List<Shown> shown;
		private final List<String> notes;
		private final boolean stopped;
		private final boolean paused;

		Turn(String text, List<Step> steps, Proposal proposal, List<Change> changes, List<String> unsupportedNumbers,
				List<String> sources) {
			this(text, steps, proposal, changes, unsupportedNumbers, sources, new ArrayList<Shown>(),
					new ArrayList<String>());
		}

		Turn(String text, List<Step> steps, Proposal proposal, List<Change> changes, List<String> unsupportedNumbers,
				List<String> sources, List<Shown> shown, List<String> notes) {
			this(text, steps, proposal, changes, unsupportedNumbers, sources, shown, notes, false, false);
		}

		Turn(String text, List<Step> steps, Proposal proposal, List<Change> changes, List<String> unsupportedNumbers,
				List<String> sources, List<Shown> shown, List<String> notes, boolean stopped, boolean paused) {
			this.stopped = stopped;
			this.paused = paused;
			this.shown = Collections.unmodifiableList(shown);
			this.notes = Collections.unmodifiableList(notes);
			this.text = text;
			this.steps = Collections.unmodifiableList(steps);
			this.proposal = proposal;
			this.changes = Collections.unmodifiableList(changes);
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

		/** Edits that ran in this turn, one per model reply that made any; empty if none. */
		public List<Change> getChanges() {
			return changes;
		}

		/** Decimals in the answer that no tool or user message produced; empty if none. */
		public List<String> getUnsupportedNumbers() {
			return unsupportedNumbers;
		}

		/** Docs pages the docs search returned in this turn, to link under the answer. */
		public List<String> getSources() {
			return sources;
		}

		/** Evidence shown in the window in this turn, in order. */
		public List<Shown> getShown() {
			return shown;
		}

		/** Set by the assistant after construction; see {@link #getRewritten()}. */
		List<JSONObject> rewritten = Collections.emptyList();

		/**
		 * The answer and notes of this turn that named tools or showed JSON even after one send-back,
		 * so UnBBayes put plain words in their place (#1728): each is {@code {"event":
		 * "answer_rewritten", "found": [...], "original": ..., "shown": ...}}. Empty if none.
		 */
		public List<JSONObject> getRewritten() {
			return Collections.unmodifiableList(rewritten);
		}

		/** What the model wrote with its tool calls in this turn, in order (see {@link Listener#note}). */
		public List<String> getNotes() {
			return notes;
		}

		/**
		 * True if the turn ended because the user clicked Stop (issue #723). The changes made
		 * before it stay, each with its Undo.
		 */
		public boolean isStopped() {
			return stopped;
		}

		/**
		 * True if the turn paused after a step, in step-by-step mode (issue #723): {@link #next()}
		 * goes on. The user may also type a message instead.
		 */
		public boolean isPaused() {
			return paused;
		}
	}

	private final ChatClient client;
	/**
	 * Where the tools run now; {@link #NEW_WINDOW} moves it to a new window (#1274). Volatile
	 * (#1368): the turn's worker thread moves it, and the Swing thread reads it for the cards'
	 * undo and redo and for clearing what was shown.
	 */
	private volatile Workspace workspace;
	/** Opens a new window for {@link #NEW_WINDOW}; null when the host cannot (the tool is then not offered). */
	private WindowOpener windowOpener;
	/** The running lesson's context, appended to the instructions (#914); null when none. */
	private String lessonContext;
	private final ActionRegistry registry;
	/** The read and edit tools of {@link #registry}, which may hold more than the standard actions. */
	private final Set<String> readTools;
	private final Set<String> editTools;
	private final DocsSearch docs;
	private final Locale locale;
	private final List<JSONObject> messages = new ArrayList<JSONObject>();
	/** Text of every tool result and user message so far, for the number check; docs search results are left out (#1726). */
	private final List<String> knownText = new ArrayList<String>();
	private final boolean askFirst;
	/** Every change made in this conversation, to tell the model about undos. */
	private final List<Change> changes = new ArrayList<Change>();
	/** Evidence steps shown in this conversation, numbered for the panel's links. */
	private int shownCount;
	/** The current turn's shown evidence and notes; reset by {@link #run}. */
	/** Every docs section found in this conversation, by address, to tell which ones an answer used (#1727). */
	private final java.util.Map<String, DocsSearch.Hit> docsHits = new java.util.HashMap<String, DocsSearch.Hit>();
	private List<Shown> turnShown = new ArrayList<Shown>();
	private List<String> turnNotes = new ArrayList<String>();
	/** Set when the user cleared the evidence from a card; told to the model with the next message. */
	private boolean clearedByUser;
	private Listener listener = new Listener() {
	};
	/** The undo step name of a change, as the Edit menu shows it. */
	private String stepName;
	private Proposal pending;
	/** Tool calls of the pending reply that ran at once: their results wait for the proposal's. */
	private final List<JSONObject> pendingResults = new ArrayList<JSONObject>();
	/** Set by {@link #stop()}, from the Swing thread; cleared when the turn ends. */
	private volatile boolean stopRequested;
	/** True while {@link #run} runs, so a Stop that comes after the turn ended is ignored. */
	private volatile boolean running;
	/** Set when a turn was stopped; told to the model with the next message. */
	private boolean stoppedByUser;
	/** Pause after each step that changed the network or showed evidence (issue #723). */
	private boolean stepByStep;
	/**
	 * The user's last message, as typed: the tool names it names are not sent back or rewritten
	 * in the answer to it ({@link #checkedToolNames}, #1872). Kept through Next and Apply, which
	 * go on answering it.
	 */
	private String asked;
	/** The running turn's build (#3069), or null if it is not one that must end with a working network. */
	private BuildProgress build;
	/** Whether the user's last message asks for a whole network and leaves the numbers to the assistant. */
	private boolean buildAsked;
	/** The answers and notes {@link #plainWords} rewrote in the running turn (#1728). */
	private List<JSONObject> turnRewritten = new ArrayList<JSONObject>();

	/**
	 * @param client    the model
	 * @param workspace where tools run
	 * @param registry  the actions, for their descriptions and schemas
	 * @param docs      the docs search; null to leave out {@code search_docs}
	 * @param locale    the user's language, for the answer
	 */
	public Assistant(ChatClient client, Workspace workspace, ActionRegistry registry, DocsSearch docs, Locale locale) {
		this(client, workspace, registry, docs, locale, true);
	}

	/**
	 * @param client    the model
	 * @param workspace where tools run
	 * @param registry  the actions, for their descriptions and schemas
	 * @param docs      the docs search; null to leave out {@code search_docs}
	 * @param locale    the user's language, for the answer
	 * @param askFirst  true to propose edits for the user to apply; false to run them at once,
	 *                  as undoable {@link Change}s (issue #702)
	 */
	public Assistant(ChatClient client, Workspace workspace, ActionRegistry registry, DocsSearch docs, Locale locale,
			boolean askFirst) {
		this.askFirst = askFirst;
		this.client = client;
		this.workspace = workspace;
		this.registry = registry;
		this.readTools = readTools(registry);
		this.editTools = editTools(registry);
		this.docs = docs;
		this.locale = locale == null ? Locale.ENGLISH : locale;
		messages.add(new JSONObject().put("role", "system").put("content", systemPrompt(this.locale, askFirst, false)));
	}

	/**
	 * The read tools of {@code registry}: its read-only actions not in {@link #NOT_OFFERED}, in
	 * registration order.
	 */
	public static Set<String> readTools(ActionRegistry registry) {
		return tools(registry, true);
	}

	/**
	 * The edit tools of {@code registry}: its actions that are not read-only and not in
	 * {@link #NOT_OFFERED}, in registration order.
	 */
	public static Set<String> editTools(ActionRegistry registry) {
		return tools(registry, false);
	}

	private static Set<String> tools(ActionRegistry registry, boolean readOnly) {
		Set<String> ret = new LinkedHashSet<String>();
		for (Action action : registry.getActions()) {
			if (action.isReadOnly() == readOnly && !NOT_OFFERED.contains(action.getName())) {
				ret.add(action.getName());
			}
		}
		return Collections.unmodifiableSet(ret);
	}

	/**
	 * Adds a lesson's context to the instructions (#914), replacing any earlier one; null removes
	 * it. The panel calls it when a lesson starts, moves to the next step or ends, so the model
	 * knows what the user is doing without deciding when a step is done.
	 *
	 * @param context {@link LessonRun#context(Locale)}, or null when no lesson runs
	 */
	public void setLesson(String context) {
		lessonContext = context;
		updateInstructions();
	}

	/**
	 * Lets the model open an empty network in a new window with {@link #NEW_WINDOW} (#1274). The
	 * desktop panel sets it; without one, the tool is not offered and the instructions send the
	 * user to File &gt; New instead.
	 *
	 * @param opener opens the window; null to stop offering the tool
	 */
	public void setWindowOpener(WindowOpener opener) {
		this.windowOpener = opener;
		updateInstructions();
	}

	/** Rewrites the instructions (the first message) from the settings and the lesson, if any. */
	private void updateInstructions() {
		String base = systemPrompt(locale, askFirst, windowOpener != null, stepByStep);
		messages.get(0).put("content", lessonContext == null ? base : base + "\n" + lessonContext);
	}

	/** Hears each part of a turn as it happens; null for none. */
	public void setListener(Listener listener) {
		this.listener = listener == null ? new Listener() {
		} : listener;
	}

	/** The undo step name of each change (the Edit menu shows "Undo " and this); null for the core's default. */
	public void setStepName(String stepName) {
		this.stepName = stepName;
	}

	/**
	 * Asks the running turn to stop (issue #723): the tool that is running finishes, the rest of
	 * the reply's tools do not run (the model is told so), and no more model calls are made. A
	 * request to the model, streamed or not, is dropped within {@link ChatClient#CANCEL_POLL_MS}
	 * ms (issue #913). Changes already made stay. Safe to call from any
	 * thread; does nothing if no turn is running.
	 */
	public void stop() {
		if (running) {
			stopRequested = true;
		}
	}

	/** True if {@link #stop()} was called and the running turn has not ended yet. */
	public boolean isStopping() {
		return stopRequested;
	}

	/**
	 * Pauses each turn after a model reply that changed the network or showed evidence (issue
	 * #723), so a walkthrough or a build goes at the user's speed: the turn ends with
	 * {@link Turn#isPaused()}, and {@link #next()} goes on. Off by default. The pauses have no
	 * effect with askFirst, where every change waits for the user anyway. It also rewrites the
	 * instructions so that a build asks for each table's numbers instead of writing its own
	 * estimates (#1725).
	 */
	public void setStepByStep(boolean stepByStep) {
		if (this.stepByStep != stepByStep) {
			this.stepByStep = stepByStep;
			// #1725: step by step also means the build asks for the numbers, so the rules follow
			updateInstructions();
		}
	}

	/** True if turns pause after each step; see {@link #setStepByStep}. */
	public boolean isStepByStep() {
		return stepByStep;
	}

	/**
	 * Goes on after a step-by-step pause: tells the model the user clicked Next
	 * ({@link #NEXT_NOTE}) and runs the next step.
	 *
	 * @throws IllegalStateException if a proposal is waiting
	 */
	public Turn next() throws ChatClient.ChatException {
		if (pending != null) {
			throw new IllegalStateException("a proposal is waiting: apply or reject it first");
		}
		begin();
		messages.add(new JSONObject().put("role", "user").put("content", undoNotes() + NEXT_NOTE));
		return run(new ArrayList<Step>(), new LinkedHashSet<String>());
	}

	/** True if edits are proposed for the user to apply instead of running at once. */
	public boolean isAskFirst() {
		return askFirst;
	}

	/** The system prompt when edits are proposed (askFirst). */
	static String systemPrompt(Locale locale) {
		return systemPrompt(locale, true);
	}

	/** The system prompt without {@link #NEW_WINDOW}. */
	static String systemPrompt(Locale locale, boolean askFirst) {
		return systemPrompt(locale, askFirst, false);
	}

	/**
	 * The system prompt: a tutor that takes its numbers from UnBBayes.
	 *
	 * @param newWindow true if {@link #NEW_WINDOW} is offered (#1274)
	 */
	static String systemPrompt(Locale locale, boolean askFirst, boolean newWindow) {
		return systemPrompt(locale, askFirst, newWindow, false);
	}

	/**
	 * The system prompt: a tutor that takes its numbers from UnBBayes.
	 *
	 * @param newWindow  true if {@link #NEW_WINDOW} is offered (#1274)
	 * @param stepByStep true if the panel's "Step by step" setting is on: every build asks for the
	 *                   table numbers (#1725)
	 */
	static String systemPrompt(Locale locale, boolean askFirst, boolean newWindow, boolean stepByStep) {
		return "You are the UnBBayes Assistant, a hands-on helper inside UnBBayes, a tool for Bayesian networks "
				+ "and influence diagrams. You work in the user's editor window, where they watch you: you build and "
				+ "fix their network, fill in tables, and show how evidence changes beliefs, explaining each step as "
				+ "you go. You are not a general chatbot: for anything unrelated to UnBBayes or the user's network, "
				+ "say in one sentence that you help with UnBBayes.\n"
				+ "Rules:\n"
				+ "1. Every probability, expected utility or other number about the network must come from a "
				+ "tool result. Never compute or guess one yourself. If a tool fails, say so. Before saying a "
				+ "probability went up or down, call query for its value with no evidence and compare with that; a "
				+ "table entry (get_cpt) is not the prior.\n"
				+ "2. Show, don't tell. To answer a question about probabilities given evidence (\"if the X-ray is "
				+ "abnormal, how likely is cancer?\"), call show_in_window with that evidence: the window compiles "
				+ "and its bars move. Go one step at a time: say in a sentence what you are about to do, call the "
				+ "tool, then explain what changed using the posteriors it returned. To compare cases, show one, "
				+ "explain, then change or clear the evidence and show the next. For a probability with no "
				+ "evidence, call query; it leaves the window alone, as do describe_network, get_cpt, "
				+ "d_separated and expected_utilities. When the user asks why a probability changed, call "
				+ "evidence_impact on the target: name the finding with the biggest difference and the path it "
				+ "acts along, quoting only its numbers.\n"
				+ "3. When the user is learning, use their network as the example, and give a hint before giving "
				+ "away an answer to an exercise.\n"
				+ "4. Tables loaded with the network are set. Ask the user for numbers only for the tables "
				+ "describe_network lists in defaultTables. Write only numbers the user gave or agreed to, except "
				+ "in a build (rule 5), where you write your own estimates with source \"llm\"; to offer your own "
				+ "otherwise, run them through suggest_cpt and ask. To fill in a table of the user's own model, ask one "
				+ "plain question at a time (\"Out of 100 days with rain, on how many is the grass wet?\"), write "
				+ "each answer at once with set_cpt (rows with partial: true), then ask about the next row. For a "
				+ "node with 3 or more parents, first offer a shortcut: noisy-OR (one number per parent, the chance "
				+ "of the effect with only that cause, plus a leak for none of them; set_cpt_noisy_or), or a usual "
				+ "row plus the exceptions. A quantity with a value, such as a temperature or a price, can be a "
				+ "number: set_distribution with a type, once the user agreed to its average and spread.\n"
				+ (askFirst
						? "5. To change the network, call the edit tools (add_node, add_edge, set_cpt, ...). They are "
								+ "not run at once: the user sees them as a proposal and applies or rejects it. Propose "
								+ "everything one change needs together, and say in one sentence what it does. "
						: "5. To change the network, call the edit tools (add_node, add_edge, set_cpt, ...). They run "
								+ "at once, in the user's editor: the edits of one reply are one step the user can undo, "
								+ "so put all of one step's edits in the same reply. Say in one sentence what you "
								+ "changed. Change only what the user asked for; never remove nodes or overwrite tables "
								+ "they did not ask to change. If an edit fails, nothing changed: fix it and try again. "
								+ "An edit takes the window back to edit mode. ")
				+ "When the user names a new node, use exactly that name. "
				// #1274: with only edit tools, models "started fresh" by editing the open network
				+ "If the user asks to open, load or start a new network, or to start over with a different one, "
				+ "never edit the open network to do it: "
				+ (newWindow ? "call " + NEW_WINDOW + ", then build in the new window. "
						: "tell them to use File > New and to ask you again there. ")
				+ "For a file, tell them to use File > Open. "
				// #1274: added nodes landed on top of existing cards
				+ "When you add a node to a network that has nodes, give it x and y clear of the others "
				+ "(describe_network gives each node's x and y), at least 150 pixels from any of them.\n"
				+ "If the network is empty and the user wants one built, build it in a few steps they can "
				+ "follow: first the nodes with their states, then the edges, without stopping to ask unless "
				+ "the user asked you to wait between steps. Once the edges are in, call layout_network once: "
				// #1729: moving nodes one at a time with move_node gave uneven layouts
				+ "it puts causes above their effects with no node on top of another, so don't place nodes one "
				+ "by one with move_node. It moves every node, so call it again only on a network you built, "
				// #2046: a second call would wipe a layout the user arranged by hand
				+ "after adding several nodes; never on one the user arranged by hand. Before each step, explain "
				+ "in plain words why, and how they would do the same by hand in UnBBayes. Then the tables: "
				+ buildTables(stepByStep)
				+ "6. For questions about using UnBBayes (menus, file formats, plug-ins), call search_docs "
				+ "and cite the pages you used.\n"
				// #720: one place, so the sessions editing the other rules don't collide
				+ "To check or fix the user's network, call check_network, explain each problem it lists in plain "
				+ "words, then fix them in the window with the edit tools, one problem at a time.\n"
				+ "7. Be brief. Answer in the user's language (their interface language is "
				+ locale.getDisplayLanguage(Locale.ENGLISH) + ").\n"
				// #1728: the user can't call tools, so they never read their names
				+ "8. The user cannot call tools: never write a tool name, JSON, an argument name or \"call\", "
				+ "\"invoke\" or \"run the tool\" in your answer. If you can do the action, do it with the tool, "
				+ "then say in plain words what happened (\"I compiled the network; the bars show the "
				+ "beliefs\"). If it is the user's to do, name the place in UnBBayes in bold, with these labels:\n"
				+ ToolMentions.uiPaths(locale)
				+ "For an action with none of these, say what it does in plain words.";
	}

	/**
	 * How a build fills in its tables (#1725, Rommel's decision of 2026-12-14). A build request
	 * wants a working network: the model writes its own estimates, marked {@code source "llm"}
	 * (#735), shows the result in the window, and only then lists what it guessed and offers
	 * changes, in the Product designer's four-part shape. A step-by-step request wants to decide
	 * each number, so it keeps the ask-first flow of #919, one table at a time.
	 *
	 * @param stepByStep true if the user turned on "Step by step", which makes every build ask
	 * @return the end of rule 5's build paragraph, after "Then the tables: "
	 */
	static String buildTables(boolean stepByStep) {
		return "two kinds of request need different flows. A build (\"build\", \"create\", \"make\", \"a "
				+ "network for\", \"from scratch\") wants a working network. A step-by-step request (\"step by "
				+ "step\", \"walk me through\", \"teach me\", \"explain as you go\", \"let me choose the "
				+ "numbers\") wants to decide each number. If it is not clear, it is a build. "
				+ (stepByStep ? "The user turned on Step by step, so treat every build as a step-by-step request. " : "")
				+ "In a build, never ask before the first working network: in one reply, call set_cpt for every "
				+ "table with your realistic estimates (from what the user said and what the nodes mean) and "
				+ "source \"llm\", then call show_in_window with no evidence, so the window compiles and shows "
				+ "the bars. Only then answer, in four parts: one line on what you built (its name, how many "
				+ "nodes, that it is compiled, and that the bars are the beliefs with no evidence); the heading "
				+ "\"What I filled in (my estimates, not data; change any of them):\" with one bullet per node, "
				+ "causes first, giving its table in words, in percentages, with the network's state names (for a "
				+ "table with more than 4 rows, give the highest and lowest and say \"open the node to see all N "
				+ "rows\", with N its number of rows); a line "
				+ "starting \"Try it:\" with one thing to click in the window; and, as the last line and the only "
				+ "question, whether to change any numbers, add a node, or go through the tables step by step. "
				+ "Never ask the user to accept numbers in a build. If a table or the compile still fails after "
				+ "one retry, say first what failed, in plain words, then what was done, then one fix you can try. "
				+ "In a step-by-step request the numbers are the user's call: ask about one table at a time, "
				+ "with your suggestion run through suggest_cpt and named in the question (\"Rain given Cloudy: I'd "
				+ "suggest 80% yes if Cloudy, 20% if not. Use these, or tell me yours?\"). Write the agreed numbers "
				+ "with set_cpt, then go to the next table; when all are in, show it working with show_in_window. "
				+ "If the user says to stop or to let them do the tables during a build, switch to this from the "
				+ "next table. Once the network works and the user asks for a change (\"make Rain less likely\"), "
				+ "change only that, call show_in_window again, and answer with one line per changed table, old "
				+ "to new.\n";
	}

	/** The tool definitions sent to the model, in the chat-completions form. */
	JSONArray tools() {
		JSONArray ret = new JSONArray();
		for (Action action : registry.getActions()) {
			boolean read = readTools.contains(action.getName());
			if (!read && !editTools.contains(action.getName())) {
				continue;
			}
			boolean table = "set_cpt".equals(action.getName()) || "suggest_cpt".equals(action.getName());
			String description = action.getDescription()
					+ (table ? " In this program, a node with parents takes 'rows' only: rows without names are refused." : "")
					+ (read ? ""
					: askFirst ? " (Proposed to the user, who applies or rejects it.)"
							: " (Runs at once; the user can undo it.)");
			JSONObject schema = action.getInputSchema();
			if (table) {
				schema = new JSONObject(schema.toString()); // the same as in the workspace's session (#4387)
				schema.getJSONObject("properties").getJSONObject("probabilities").put("description",
						"Only for a node without parents: one number per state. For a node with parents, give 'rows'");
			}
			ret.put(function(action.getName(), description, schema));
		}
		ret.put(function(Workspace.SHOW, SHOW_DESCRIPTION, new JSONObject().put("type", "object")
				.put("properties", new JSONObject()
						.put("evidence", new JSONObject().put("type", "object").put("description",
								"Node name to the observed state, e.g. {\"WetGrass\": \"yes\"}, or to {\"not\": \"yes\"} for a state "
										+ "that is ruled out. For a number, "
										+ "{\"value\": 85} or {\"range\": [80, 92]}, with null for an end that is open"))
						.put("clear", new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "string"))
								.put("description", "Nodes whose evidence to remove first"))
						.put("clear_all", new JSONObject().put("type", "boolean").put("description",
								"Remove all evidence first, back to the priors"))
						.put("targets", new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "string"))
								.put("description", "Nodes to report; all when omitted")))));
		if (windowOpener != null) {
			ret.put(function(NEW_WINDOW, NEW_WINDOW_DESCRIPTION,
					new JSONObject().put("type", "object").put("properties", new JSONObject())));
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
		begin();
		asked = text;
		// #3069: step by step, a lesson or askFirst leave the pace and the numbers to the user
		buildAsked = !askFirst && !stepByStep && lessonContext == null && BuildProgress.isRequest(text);
		try {
			knownText.add(text);
			List<Step> steps = new ArrayList<Step>();
			Set<String> sources = new LinkedHashSet<String>();
			// a Stop clicked during the docs search is kept: the loop stops before asking the model
			// no docs search for a question about the network, or for a request to build or edit (#1727)
			String content = docs != null && !mentionsNetwork(text) && !isBuildOrEdit(text)
					? withDocs(text, steps, sources)
					: text;
			content = undoNotes() + content;
			messages.add(new JSONObject().put("role", "user").put("content", content));
			return run(steps, sources);
		} finally {
			end();
		}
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
		// not added to knownText: a number on a docs page says nothing about the user's network (#1726)
		steps.add(new Step(SEARCH_DOCS, new JSONObject().put("query", question), true,
				hits.size() + " docs sections for \"" + question + "\""));
		return question + "\n\n" + DOCS_NOTE + results;
	}

	/**
	 * Tells the model which of its changes the user undid or redid since their last message (by
	 * the card or by Edit &gt; Undo), so it does not build on a change that is gone.
	 *
	 * @return notes to put before the user's message; empty if nothing changed
	 */
	String undoNotes() {
		StringBuilder ret = new StringBuilder();
		if (stoppedByUser) {
			stoppedByUser = false;
			ret.append(STOPPED_NOTE).append("\n");
		}
		if (clearedByUser) {
			clearedByUser = false;
			ret.append("(UnBBayes: the user cleared the evidence in the window; it is back at the priors.)\n");
		}
		for (Change change : changes) {
			boolean undone = change.isUndone();
			if (undone != change.reportedUndone) {
				change.reportedUndone = undone;
				ret.append("(UnBBayes: the user ").append(undone ? "undid" : "redid").append(" your change ")
						.append(describe(change.getCalls())).append(undone ? "; it is no longer in the network." : "; it is back in the network.")
						.append(")\n");
			}
		}
		return ret.length() == 0 ? "" : ret.append("\n").toString();
	}

	/** The calls in a compact form for the model, e.g. {@code add_node {"name":"Fever"}, add_edge {...}}. */
	private static String describe(List<ChatClient.ToolCall> calls) {
		StringBuilder ret = new StringBuilder();
		for (ChatClient.ToolCall call : calls) {
			ret.append(ret.length() == 0 ? "" : ", ").append(call.getName()).append(' ').append(call.getArguments());
		}
		return ret.toString();
	}

	/**
	 * Undoes a change, if it is the last step of the editor's history (other edits made after it
	 * must be undone first, with Edit &gt; Undo). The model hears of it with the next message.
	 *
	 * @return true if the change is now undone
	 */
	/**
	 * Clears all evidence in the window, from a shown card's Clear link (issue #711). The model
	 * hears of it with the next message.
	 *
	 * @return true if it worked
	 */
	public boolean clearShown() {
		ActionResult result = workspace.show(new JSONObject().put("clear_all", true));
		if (result.isOk()) {
			clearedByUser = true;
		}
		return result.isOk();
	}

	public boolean undo(Change change) {
		return where(change).undo(change.getStep());
	}

	/**
	 * Redoes an undone change, if it is the next step the history would redo.
	 *
	 * @return true if the change is back
	 */
	public boolean redo(Change change) {
		return where(change).redo(change.getStep());
	}

	/**
	 * True if the workspace {@code change} ran in allows changes now (#1368). After
	 * {@link #NEW_WINDOW} that is the old window, not the current one, so a refused undo or
	 * redo on an old card is explained by the window it would change.
	 */
	public boolean isEditable(Change change) {
		return where(change).isEditable();
	}

	/** The workspace a change ran in, which may not be the current one (#1274). */
	private Workspace where(Change change) {
		return change.getWorkspace() != null ? change.getWorkspace() : workspace;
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
		begin();
		ActionResult result;
		try {
			result = workspace.apply(proposal.toBatch(), null);
		} catch (RuntimeException e) {
			end();
			throw e;
		}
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
		begin();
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
		changes.clear();
		pending = null;
		pendingResults.clear();
		stoppedByUser = false;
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

	/**
	 * The model loop: run tools until an answer, a proposal, a step-by-step pause or a stop. The
	 * stop request is cleared when it ends, however it ends.
	 */
	private Turn run(List<Step> steps, Set<String> sources) throws ChatClient.ChatException {
		running = true;
		try {
			return loop(steps, sources);
		} finally {
			end();
		}
	}

	/**
	 * Starts a turn: from here {@link #stop()} is heard, even before the model loop (during the
	 * docs search or an applied proposal). A stop left over from the end of the last turn, when
	 * Stop was clicked just as it ended, is dropped so it can't stop this one.
	 */
	private void begin() {
		stopRequested = false;
		running = true;
	}

	/** Ends a turn, however it ends: later stops are ignored until the next {@link #begin()}. */
	private void end() {
		running = false;
		stopRequested = false;
	}

	private Turn loop(List<Step> steps, Set<String> sources) throws ChatClient.ChatException {
		JSONArray tools = tools();
		List<Change> made = new ArrayList<Change>();
		turnShown = new ArrayList<Shown>();
		turnNotes = new ArrayList<String>();
		turnRewritten = new ArrayList<JSONObject>();
		build = buildAsked && networkIsEmpty() ? new BuildProgress() : null;
		boolean sentBack = false;
		for (int round = 0; round < MAX_ROUNDS; round++) {
			if (stopRequested) {
				return stopped(steps, made, sources);
			}
			ChatClient.Reply reply;
			try {
				reply = client.complete(messages, tools, progress());
			} catch (ChatClient.CancelledException e) {
				// stopped while the reply was being written: it is dropped, as if never asked
				listener.draft("");
				return stopped(steps, made, sources);
			} catch (ChatClient.ChatException e) {
				if (build == null || !client.isMalformedToolCall(e)) {
					throw e;
				}
				listener.draft("");
				if (round < MAX_ROUNDS - 1 && build.tryAgain()) {
					messages.add(new JSONObject().put("role", "user").put("content", MALFORMED_NOTE));
					continue;
				}
				return finish(unfinished(phrase("The model wrote a step that Ollama could not read, several times. "
						+ "Ask again, or try a larger model.",
						"O modelo escreveu várias vezes um passo que o Ollama não conseguiu ler. "
								+ "Peça de novo ou tente um modelo maior."), made),
						steps, null, made, sources);
			}
			listener.draft("");
			messages.add(reply.getMessage());
			String note = reply.getText() == null ? "" : reply.getText().trim();
			if (!reply.getToolCalls().isEmpty() && !note.isEmpty()) {
				// #1728: a note comes with its tool calls, so it can't be sent back; plain words instead
				note = plainWords(note);
				turnNotes.add(note);
				listener.note(note);
			}
			if (stopRequested) {
				// the reply came after Stop: none of its tools run, but each call needs a result
				for (ChatClient.ToolCall call : reply.getToolCalls()) {
					messages.add(toolMessage(call, NOT_RUN));
				}
				if (reply.getToolCalls().isEmpty()) {
					// an answer, the turn's end anyway: show it, checked as usual, not sent back
					return finish(reply.getText(), steps, null, made, sources);
				}
				return stopped(steps, made, sources);
			}
			if (reply.getToolCalls().isEmpty()) {
				String back = build == null || round >= MAX_ROUNDS - 1 ? null : goOnBuilding(made);
				if (back != null) {
					messages.add(new JSONObject().put("role", "user").put("content", back));
					continue;
				}
				List<String> guessed = NumberCheck.unsupported(reply.getText(), knownText);
				if (!sentBack && !guessed.isEmpty() && round < MAX_ROUNDS - 1) {
					// a text-only answer with made-up numbers: once per message, back to the tools
					sentBack = true;
					messages.add(new JSONObject().put("role", "user")
							.put("content", String.format(TOOLS_NOTE, String.join(", ", guessed))));
					continue;
				}
				List<String> named = ToolMentions.find(reply.getText(), checkedToolNames());
				if (!sentBack && !named.isEmpty() && round < MAX_ROUNDS - 1) {
					// told the user to call a tool (#1728): once per message, back to do it or name the UI
					sentBack = true;
					messages.add(new JSONObject().put("role", "user")
							.put("content", String.format(NAMES_NOTE, String.join(", ", named))));
					continue;
				}
				if (!sentBack && round < MAX_ROUNDS - 1 && made.isEmpty() && turnShown.isEmpty()
						&& reply.getText() != null && reply.getText().trim().length() >= NO_TOOLS_MIN_LENGTH
						&& networkIsEmpty()) {
					// described a network instead of building it: once per message, back to the tools
					sentBack = true;
					messages.add(new JSONObject().put("role", "user").put("content", NO_TOOLS_NOTE));
					continue;
				}
				if (round < MAX_ROUNDS - 1 && announcesNextStep(reply.getText())
						&& (!sentBack || (build != null && build.tryAgain()))) {
					// said what it would do next, then stopped (#857): once per message, back to the
					// tools; in a build, as often as its tries allow (#3069)
					sentBack = true;
					messages.add(new JSONObject().put("role", "user").put("content", PROMISE_NOTE));
					continue;
				}
				return finish(unfinished(reply.getText(), made), steps, null, made, sources);
			}
			if (!askFirst) {
				int before = made.size() + turnShown.size();
				messages.addAll(runAll(reply.getText(), reply.getToolCalls(), steps, sources, made));
				if (stepByStep && !stopRequested && made.size() + turnShown.size() > before) {
					// a step the user can see: wait for Next (the tool results are already in)
					return finish("", steps, null, made, sources, false, true);
				}
				continue;
			}
			List<ChatClient.ToolCall> edits = new ArrayList<ChatClient.ToolCall>();
			List<JSONObject> results = new ArrayList<JSONObject>();
			for (ChatClient.ToolCall call : reply.getToolCalls()) {
				if (editTools.contains(call.getName())) {
					edits.add(call);
				} else {
					results.add(stopRequested ? toolMessage(call, NOT_RUN) : runTool(call, steps, sources));
				}
			}
			if (!edits.isEmpty() && stopRequested) {
				// stopped while the reads ran: no proposal; the edits get "not run" results
				messages.addAll(results);
				for (ChatClient.ToolCall call : edits) {
					messages.add(toolMessage(call, NOT_RUN));
				}
				return stopped(steps, made, sources);
			}
			if (!edits.isEmpty()) {
				// the API needs a result for every call before the next request: the ones that
				// ran wait here, the edits get theirs when the user decides
				pending = new Proposal(edits);
				pendingResults.addAll(results);
				return finish(reply.getText(), steps, pending, made, sources);
			}
			messages.addAll(results);
		}
		if (stopRequested) {
			return stopped(steps, made, sources);
		}
		// too many rounds: ask the model to answer with what it has, without tools
		messages.add(new JSONObject().put("role", "user").put("content",
				LIMIT_NOTE));
		ChatClient.Reply reply;
		try {
			reply = client.complete(messages, null, progress());
		} catch (ChatClient.CancelledException e) {
			// Stop while the last answer was asked for (issue #913)
			listener.draft("");
			return stopped(steps, made, sources);
		}
		listener.draft("");
		messages.add(reply.getMessage());
		return finish(unfinished(reply.getText(), made), steps, null, made, sources);
	}

	/**
	 * Called when the model stops during a build (#3069): the code, not the model, decides whether
	 * the build is done. If only the layout or the window is left, it does them here.
	 *
	 * @return the note that sends the model back, or null to go on with the reply: the network
	 *         works, it has no nodes yet, or the tries are used up
	 */
	private String goOnBuilding(List<Change> made) {
		JSONObject network = described();
		if (network == null || network.optJSONArray("nodes") == null || network.getJSONArray("nodes").length() == 0) {
			return null; // nothing built: perhaps the model has to ask what the network is about
		}
		List<String> missing = build.missing(network);
		if (!missing.isEmpty()) {
			return build.tryAgain() ? String.format(BUILD_NOTE, String.join(", ", missing)) : null;
		}
		if (build.isShown()) {
			return null;
		}
		ActionResult result = showBuild(made);
		if (!result.isOk()) {
			return build.tryAgain() ? String.format(NOT_SHOWN_NOTE, summary(result)) : null;
		}
		return build.askForAnswer() ? String.format(FINISHED_NOTE, result.toJSON()) : null;
	}

	/** Arranges, compiles and shows a build whose tables are all in. */
	private ActionResult showBuild(List<Change> made) {
		arrange(made);
		ActionResult result = workspace.show(new JSONObject());
		if (result.isOk()) {
			shown(result);
		}
		return result;
	}

	/** Arranges a build's network in layers if the model has not (#1729, #3069), as a change the user can undo. */
	private void arrange(List<Change> made) {
		if (!build.needsLayout(described())) {
			return;
		}
		List<ChatClient.ToolCall> calls = Collections.singletonList(
				new ChatClient.ToolCall("unbbayes_layout", "layout_network", new JSONObject()));
		ActionResult result = workspace.apply(new Proposal(calls).toBatch(), stepName);
		if (result.isOk()) {
			build.edited(calls);
			if (workspace.lastApplied() != null) { // null when every node was already in its place
				changed(calls, result, null, made);
			}
		}
	}

	/**
	 * {@code text}, and what a build still lacks when it ends without a working network (#3069), so
	 * the user is never left to find out. The names come from the network, not from the model.
	 */
	private String unfinished(String text, List<Change> made) {
		JSONObject network = build == null ? null : described();
		if (network == null || network.optJSONArray("nodes") == null || network.getJSONArray("nodes").length() == 0) {
			return text;
		}
		List<String> missing = build.missing(network);
		String left;
		if (!missing.isEmpty()) {
			left = phrase("The network isn't finished. These nodes still need their tables: ",
					"A rede não está pronta. Estes nós ainda precisam das tabelas: ") + String.join(", ", missing) + ".";
		} else if (!build.isShown() && !showBuild(made).isOk()) { // the last rounds may end before it was shown
			left = phrase("The tables are filled in, but the network isn't compiled.",
					"As tabelas estão preenchidas, mas a rede não está compilada.");
		} else {
			return text;
		}
		return text == null || text.trim().isEmpty() ? left : text.trim() + "\n\n" + left;
	}

	private String phrase(String english, String portuguese) {
		return "pt".equals(locale.getLanguage()) ? portuguese : english;
	}

	/**
	 * Runs one reply's tool calls at once (live mode): reads and docs searches one by one, and
	 * all its edits together as one undo step, all or nothing. A change that worked is added to
	 * {@code made}; one that failed is a failed step, and the model gets the error.
	 *
	 * @param text what the model wrote with the calls; kept as the change's note
	 * @return the tool messages, in the order of the calls
	 */
	private List<JSONObject> runAll(String text, List<ChatClient.ToolCall> calls, List<Step> steps, Set<String> sources,
			List<Change> made) {
		List<ChatClient.ToolCall> edits = new ArrayList<ChatClient.ToolCall>();
		for (ChatClient.ToolCall call : calls) {
			if (editTools.contains(call.getName())) {
				edits.add(call);
			}
		}
		String editOutcome = null;
		if (!edits.isEmpty()) {
			JSONArray batch = new Proposal(edits).toBatch();
			ActionResult result = workspace.apply(batch, stepName);
			if (result.isOk()) {
				if (build != null) {
					build.edited(edits);
				}
				changed(edits, result, text, made);
				editOutcome = "Done (with the other edits of this reply, as one step the user can undo): "
						+ result.toJSON();
			} else {
				addStep(steps, new Step("batch", new JSONObject().put("actions", batch), false, summary(result)));
				editOutcome = "Failed, so none of this reply's edits changed the network: " + result.toJSON();
			}
			knownText.add(editOutcome);
		}
		List<JSONObject> ret = new ArrayList<JSONObject>();
		for (ChatClient.ToolCall call : calls) {
			if (build != null && !stopRequested && Workspace.SHOW.equals(call.getName())) {
				arrange(made); // before showing: an edit takes the window out of run mode
			}
			ret.add(editTools.contains(call.getName()) ? toolMessage(call, editOutcome)
					: stopRequested ? toolMessage(call, NOT_RUN) : runTool(call, steps, sources));
		}
		return ret;
	}

	/** Records a change that worked, and shows it to the user. */
	private void changed(List<ChatClient.ToolCall> edits, ActionResult result, String text, List<Change> made) {
		Change change = new Change(changes.size() + 1, edits, result, workspace.lastApplied(), text);
		change.workspace = workspace;
		changes.add(change);
		made.add(change);
		listener.change(change);
	}

	/** Records what the window now shows, for the user and the number check. */
	private void shown(ActionResult result) {
		knownText.add(result.toJSON().toString());
		// the card is the record of it; no separate "ran" line
		Shown shown = new Shown(++shownCount, result.getData());
		turnShown.add(shown);
		listener.shown(shown);
		if (build != null) {
			build.shown();
		}
	}

	/** Runs a read-only tool or a docs search; anything else is refused with an error result. */
	private JSONObject runTool(ChatClient.ToolCall call, List<Step> steps, Set<String> sources) {
		String content;
		boolean ok;
		String summary;
		JSONObject data = null;
		if (SEARCH_DOCS.equals(call.getName()) && docs != null) {
			String query = call.getArguments().optString("query", "");
			try {
				return docsResult(call, docs.search(query, DOCS_HITS, locale), steps, sources);
			} catch (IOException e) {
				content = error("docs_unavailable", "The docs could not be searched: " + e.getMessage());
				ok = false;
				summary = e.getMessage();
			}
		} else if (NEW_WINDOW.equals(call.getName()) && windowOpener != null) {
			Workspace opened = windowOpener.open();
			if (opened != null) {
				// from now on every tool runs in the new window; the old one keeps its network and history
				workspace = opened;
				if (build != null) {
					build.newWindow();
				} else if (buildAsked) {
					build = new BuildProgress();
				}
				content = new JSONObject().put("ok", true).put("summary", "A new, empty network is open in its own "
						+ "window, and your tools now work on it. The network that was open is unchanged.").toString();
				ok = true;
				summary = "opened a new network window";
			} else {
				content = error("not_opened", "No new window could be opened. Ask the user to use File > New.");
				ok = false;
				summary = "no window opened";
			}
		} else if (Workspace.SHOW.equals(call.getName())) {
			ActionResult result = workspace.show(call.getArguments());
			content = result.toJSON().toString();
			if (result.isOk()) {
				shown(result);
				return toolMessage(call, content);
			}
			ok = false;
			summary = summary(result);
		} else if (readTools.contains(call.getName())) {
			ActionResult result = workspace.read(call.getName(), call.getArguments());
			content = result.toJSON().toString();
			ok = result.isOk();
			summary = summary(result);
			data = ok ? result.getData() : null;
		} else {
			content = error("unknown_tool", "There is no tool named " + call.getName() + " here.");
			ok = false;
			summary = "no such tool";
		}
		addStep(steps, new Step(call.getName(), call.getArguments(), ok, summary, data));
		knownText.add(content);
		return toolMessage(call, content);
	}

	/** The tool message for a docs search the model asked for, recorded as a step. */
	private JSONObject docsResult(ChatClient.ToolCall call, List<DocsSearch.Hit> found, List<Step> steps,
			Set<String> sources) {
		JSONArray hits = docsResults(found, sources);
		String content = new JSONObject().put("ok", true).put("results", hits).toString();
		String query = call.getArguments().optString("query", "");
		addStep(steps, new Step(call.getName(), call.getArguments(), true, hits.length() + " docs sections for \"" + query + "\""));
		// not added to knownText, as in withDocs: docs numbers are no support for numbers about the network (#1726)
		return toolMessage(call, content);
	}

	/**
	 * The hits as JSON (title, url, text); their pages become the answer's sources if the answer
	 * uses them ({@link #usedSources}).
	 */
	private JSONArray docsResults(List<DocsSearch.Hit> found, Set<String> sources) {
		JSONArray hits = new JSONArray();
		for (DocsSearch.Hit hit : found) {
			hits.put(new JSONObject().put("title", hit.getTitle()).put("url", hit.getUrl()).put("text", hit.getText()));
			sources.add(hit.getUrl());
			docsHits.put(hit.getUrl(), hit);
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

	/**
	 * What the model sees of a reply being written, for {@link Listener#draft} and for Stop: a
	 * streamed reply is cut off when the user clicks Stop.
	 */
	private ChatClient.Progress progress() {
		return new ChatClient.Progress() {
			public void text(String soFar) {
				listener.draft(soFar);
			}

			public boolean isCancelled() {
				return stopRequested;
			}
		};
	}

	/** Ends a turn the user stopped, with no answer; the model hears of it with the next message. */
	private Turn stopped(List<Step> steps, List<Change> made, Set<String> sources) {
		stoppedByUser = true;
		return finish("", steps, null, made, sources, true, false);
	}

	private Turn finish(String text, List<Step> steps, Proposal proposal, List<Change> made, Set<String> sources) {
		return finish(text, steps, proposal, made, sources, false, false);
	}

	private Turn finish(String text, List<Step> steps, Proposal proposal, List<Change> made, Set<String> sources,
			boolean stopped, boolean paused) {
		text = plainWords(text);
		List<String> unsupported = new ArrayList<String>();
		for (String note : turnNotes) {
			// the notes are shown too, so their numbers are checked like the answer's
			unsupported.addAll(NumberCheck.unsupported(note, knownText));
		}
		unsupported.addAll(NumberCheck.unsupported(text, knownText));
		Turn ret = new Turn(text, steps, proposal, made, new ArrayList<String>(new LinkedHashSet<String>(unsupported)),
				usedSources(text, sources), turnShown, turnNotes, stopped, paused);
		ret.rewritten = turnRewritten;
		turnRewritten = new ArrayList<JSONObject>();
		return ret;
	}

	/**
	 * The sources {@code text} used: a docs page found this turn counts only if the answer used it
	 * ({@link DocsSearch#usedBy}); any other source is kept. #1727 found answers listing every page
	 * the search returned, SourceForge requests among them.
	 */
	private List<String> usedSources(String text, Set<String> sources) {
		List<String> ret = new ArrayList<String>();
		for (String source : sources) {
			DocsSearch.Hit hit = docsHits.get(source);
			if (hit == null || DocsSearch.usedBy(text, hit)) {
				ret.add(source);
			}
		}
		return ret;
	}

	/** A question about using UnBBayes, which the docs may answer, rather than a request (#1727). */
	private static final Pattern QUESTION = Pattern.compile("^\\W*(?:how|what|why|where|when|which|who|is|are|does|do|"
			+ "can i|could i|should|como|o que|por que|porque|onde|quando|qual|quais|existe|é possível)\\b",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
	/** Verbs of a request to build or change the network, in English and Portuguese (#1727). */
	private static final Pattern BUILD_OR_EDIT = Pattern.compile("\\b(?:build|create|make|add|remove|delete|rename|"
			+ "connect|draw|fill|set|change|start over|crie|criar|construa|construir|monte|montar|faça|fazer|adicione|"
			+ "adicionar|acrescente|remova|remover|apague|apagar|exclua|renomeie|conecte|ligue|preencha|preencher|mude|"
			+ "mudar|altere|alterar|defina)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

	/**
	 * True if {@code text} asks to build or change the network ("Build a network from scratch",
	 * "add a node Rain", "crie uma rede"), not how to: such a request skips the docs search
	 * (#1727: "build a network from scratch" got SourceForge requests pasted in). A question
	 * ("How do I add a node?") still searches.
	 */
	static boolean isBuildOrEdit(String text) {
		return text != null && !QUESTION.matcher(text.trim()).find() && BUILD_OR_EDIT.matcher(text).find();
	}

	/**
	 * The last resort of #1728: {@code text} with every tool name and JSON object put into plain
	 * words ({@link ToolMentions#rewrite}). Each rewrite is recorded for the turn as
	 * {@code answer_rewritten}, with what was found and the original text, so a saved
	 * conversation (#1724) shows it.
	 *
	 * @param text an answer or a note, may be null
	 * @return the text to show
	 */
	private String plainWords(String text) {
		Set<String> checked = checkedToolNames();
		List<String> named = ToolMentions.find(text, checked);
		if (named.isEmpty()) {
			return text;
		}
		String ret = ToolMentions.rewrite(text, checked, locale); // the phrases in the user's language (#1878)
		turnRewritten.add(new JSONObject().put("event", "answer_rewritten").put("found", new JSONArray(named))
				.put("original", text).put("shown", ret));
		return ret;
	}

	/**
	 * The tool names an answer must not show (#1728): every one ({@link #toolNames}) except those
	 * the user's message asked about ({@link ToolMentions#asked}, #1872). A question about the MCP
	 * server's tools gets an answer that names them, not one sent back and rewritten.
	 */
	private Set<String> checkedToolNames() {
		Set<String> ret = toolNames();
		ret.removeAll(ToolMentions.asked(asked, ret));
		return ret;
	}

	/** Every tool name the model can call: the registry's actions and the window's own tools. */
	private Set<String> toolNames() {
		Set<String> ret = new LinkedHashSet<String>();
		for (Action action : registry.getActions()) {
			ret.add(action.getName());
		}
		ret.add(Workspace.SHOW);
		ret.add(NEW_WINDOW);
		return ret;
	}

	/**
	 * True if the workspace's network has no nodes. Asked of the workspace directly, so the
	 * conversation and the known numbers do not change; false if it cannot tell.
	 */
	/**
	 * Whether a reply ends by announcing a step it did not take (#857): it ends with a colon
	 * ("Now I'll add the next node, Bronchitis:"), or its last {@value #PROMISE_TAIL} characters
	 * promise one ("I'll set the evidence, then ... evidence_impact"). A reply that ends with a
	 * question, or hands over to the user near its end ("let me know", "would you like", "se
	 * quiser"), is not one: the user has the next move.
	 *
	 * @param text the reply's text, may be null
	 * @return true when the reply promises a next step and should go back to the tools
	 */
	static boolean announcesNextStep(String text) {
		if (text == null) {
			return false;
		}
		String t = text.trim();
		if (t.isEmpty() || t.endsWith("?")) {
			return false;
		}
		String tail = t.substring(Math.max(0, t.length() - PROMISE_TAIL)).toLowerCase(Locale.ROOT)
				.replace('\u2019', '\''); // a curly apostrophe, as in "I\u2019ll"
		if (HANDS_OVER.matcher(tail).find()) {
			return false;
		}
		return t.endsWith(":") || PROMISE.matcher(tail).find();
	}

	private boolean networkIsEmpty() {
		JSONObject network = described();
		return network != null && network.optJSONArray("nodes") != null && network.getJSONArray("nodes").length() == 0;
	}

	/** What describe_network says of the workspace's network, or null if it cannot tell. */
	private JSONObject described() {
		try {
			ActionResult r = workspace.read("describe_network", new JSONObject());
			return r.isOk() ? r.getData() : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Records a step and tells the listener. */
	private void addStep(List<Step> steps, Step step) {
		steps.add(step);
		listener.step(step);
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
