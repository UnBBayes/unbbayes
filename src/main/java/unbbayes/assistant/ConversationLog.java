package unbbayes.assistant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/**
 * What happened in one assistant conversation, kept so the user can save it (#1724): each message
 * the user sent, each answer with the tool calls behind it, each error, and the network as it was
 * before the first message. The panel fills it as the conversation goes; {@link ConversationExport}
 * writes it out. Nothing here leaves the user's machine on its own.
 */
public class ConversationLog {

	/** What an entry is. */
	public enum Kind {
		/** A message the user sent. */
		USER,
		/** The assistant's answer, with its tool calls. */
		ANSWER,
		/** A turn that failed (the model could not be reached, for example). */
		ERROR
	}

	/** One message, answer or error, with the time it was recorded. */
	public static final class Entry {
		private final Kind kind;
		private final long time;
		private final String text;
		private final List<JSONObject> toolCalls;
		private final List<String> sources;
		private final List<String> unsupportedNumbers;
		private final List<String> notes;
		/** What UnBBayes rewrote in the answer (#1728); see {@link Assistant.Turn#getRewritten()}. */
		private List<JSONObject> events = Collections.emptyList();

		Entry(Kind kind, long time, String text, List<JSONObject> toolCalls, List<String> sources,
				List<String> unsupportedNumbers, List<String> notes) {
			this.kind = kind;
			this.time = time;
			this.text = text == null ? "" : text;
			this.toolCalls = copy(toolCalls);
			this.sources = copy(sources);
			this.unsupportedNumbers = copy(unsupportedNumbers);
			this.notes = copy(notes);
		}

		private static <T> List<T> copy(List<T> list) {
			return list == null ? Collections.<T>emptyList() : Collections.unmodifiableList(new ArrayList<T>(list));
		}

		public Kind getKind() {
			return kind;
		}

		/** When it was recorded, in milliseconds since the epoch. */
		public long getTime() {
			return time;
		}

		public String getText() {
			return text;
		}

		/**
		 * The tool calls of an answer; empty for other kinds. Each is
		 * {@code {"tool", "arguments", "ok", "result" or "error", "data"?}}: first the reads and the
		 * calls that failed, in order, then the edits that changed the network, then the evidence
		 * shown in the window (the turn keeps these apart).
		 */
		public List<JSONObject> getToolCalls() {
			return toolCalls;
		}

		/** The doc pages the answer drew on. */
		public List<String> getSources() {
			return sources;
		}

		/** Numbers in the answer that no tool returned (the number check, #711). */
		public List<String> getUnsupportedNumbers() {
			return unsupportedNumbers;
		}

		/**
		 * Events of the answer: {@code answer_rewritten} when UnBBayes put plain words in place of
		 * tool names or JSON (#1728). Empty if none.
		 */
		public List<JSONObject> getEvents() {
			return events;
		}

		/** The assistant's own notes on the turn (a stop, a pause, a note to the user). */
		public List<String> getNotes() {
			return notes;
		}
	}

	/** The clock, replaceable in tests so the times are fixed. */
	interface Clock {
		long now();
	}

	private final List<Entry> entries = new ArrayList<Entry>();
	private final Clock clock;
	/** The network before the first message, as .net text; null until set or if there was none. */
	private String networkBefore;
	private boolean networkBeforeSet;

	public ConversationLog() {
		this(System::currentTimeMillis);
	}

	ConversationLog(Clock clock) {
		this.clock = clock;
	}

	/** Records a message the user sent. */
	public synchronized void user(String text) {
		entries.add(new Entry(Kind.USER, clock.now(), text, null, null, null, null));
	}

	/** Records the assistant's answer and the tool calls behind it. */
	public synchronized void answer(Assistant.Turn turn) {
		Entry entry = new Entry(Kind.ANSWER, clock.now(), turn.getText(), toolCalls(turn), turn.getSources(),
				turn.getUnsupportedNumbers(), turn.getNotes());
		entry.events = Entry.copy(turn.getRewritten());
		entries.add(entry);
	}

	/**
	 * Every tool call of a turn with its result or error (#1724). A turn keeps them in three
	 * lists: {@link Assistant.Step}s (reads, suggestions and failed calls), {@link Assistant.Change}s
	 * (edits that ran, one undo step each) and {@link Assistant.Shown} (evidence shown in the
	 * user's window). The proposal of an ask-first turn has not run, so it is not here; its calls
	 * appear with the turn that applies it.
	 */
	static List<JSONObject> toolCalls(Assistant.Turn turn) {
		List<JSONObject> ret = new ArrayList<JSONObject>();
		for (Assistant.Step step : turn.getSteps()) {
			JSONObject call = call(step.getTool(), step.getArguments(), step.isOk(), step.getSummary());
			if (step.getData() != null) {
				call.put("data", new JSONObject(step.getData().toString()));
			}
			ret.add(call);
		}
		for (Assistant.Change change : turn.getChanges()) {
			List<JSONObject> results = change.getResults();
			for (int i = 0; i < change.getCalls().size(); i++) {
				ChatClient.ToolCall c = change.getCalls().get(i);
				JSONObject call = call(c.getName(), c.getArguments(), true, "changed the network (change "
						+ change.getId() + ")");
				if (i < results.size() && results.get(i).length() > 0) {
					call.put("data", new JSONObject(results.get(i).toString()));
				}
				ret.add(call);
			}
		}
		for (Assistant.Shown shown : turn.getShown()) {
			JSONObject arguments = new JSONObject().put("evidence", shown.getEvidence());
			if (!shown.getCleared().isEmpty()) {
				arguments.put("clear", shown.getCleared());
			}
			ret.add(call(Workspace.SHOW, arguments, true, "shown in the window").put("data",
					new JSONObject().put("posteriors", shown.getPosteriors())));
		}
		return ret;
	}

	private static JSONObject call(String tool, JSONObject arguments, boolean ok, String summary) {
		return new JSONObject().put("tool", tool)
				.put("arguments", arguments == null ? new JSONObject() : new JSONObject(arguments.toString()))
				.put("ok", ok).put(ok ? "result" : "error", summary == null ? "" : summary);
	}

	/** Records a turn that failed, with why. */
	public synchronized void error(String message) {
		entries.add(new Entry(Kind.ERROR, clock.now(), message, null, null, null, null));
	}

	/**
	 * Keeps the network as it was before the first message; later calls are ignored, so the
	 * panel can call it before every message.
	 *
	 * @param netText the network as .net text, or null if there is none
	 */
	public synchronized void networkBefore(String netText) {
		if (!networkBeforeSet) {
			networkBefore = netText;
			networkBeforeSet = true;
		}
	}

	/** The network before the first message, as .net text, or null. */
	public synchronized String getNetworkBefore() {
		return networkBefore;
	}

	/** A copy of the entries, in order. */
	public synchronized List<Entry> getEntries() {
		return new ArrayList<Entry>(entries);
	}

	/** True if the user has sent nothing yet. */
	public synchronized boolean isEmpty() {
		return entries.isEmpty();
	}

	/** Forgets everything, for a new conversation. */
	public synchronized void clear() {
		entries.clear();
		networkBefore = null;
		networkBeforeSet = false;
	}
}
