package unbbayes.assistant;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Runs the assistant evaluation (issue #661; LLM plan section 6) against a real model and
 * writes a Markdown report. Test scope only: it is a tool, not part of UnBBayes.
 * <p>
 * Usage, from the core's base directory after {@code mvn test-compile}:
 * <pre>
 * java -cp target/test-classes:target/classes:&lt;dependencies&gt; unbbayes.assistant.EvalRunner \
 *     qwen3:8b [OLLAMA|GEMINI|OPENAI|ANTHROPIC|CUSTOM] [report.md] [task-id-prefix]
 * </pre>
 * A key, when the provider needs one, is read from the {@code UNBBAYES_ASSISTANT_KEY}
 * environment variable, else from {@code ~/.unbbayes/eval-keys.properties} (one line per provider,
 * e.g. {@code gemini=...}); it is never printed or written to the report.
 * <p>
 * Each task gets a fresh copy of its network and a fresh conversation. The expected numbers
 * and d-separation verdicts come from UnBBayes actions on another copy, so the tasks hold no
 * hard-coded answers. Edits are applied when the model proposes them, then the network is
 * checked.
 * <p>
 * Edits run live, as in the app (issue #702), unless {@code -Dunbbayes.eval.askFirst=true}
 * runs the older propose-then-apply flow. Hands-on tasks (#719) grade work in the window:
 * {@code show} checks the evidence the model showed with {@code show_in_window}, and
 * {@code build} checks the network it built from an empty one, its tables and that it was shown
 * working. Fix tasks (#720) first break the network with their {@code setup} actions, then
 * pass when {@code check_network} no longer reports the kinds of problem the setup caused;
 * {@code explain} (#722) checks that the model called {@code evidence_impact} and named the
 * finding UnBBayes finds moved the target most; {@code path} (#1856) checks that the explanation
 * of why the target moved names the route the influence took, and claims none through a node it
 * cannot pass ({@link #checkPath} proves both from the network first). The tools column also says when the model was
 * sent back (for guessed numbers, for text alone on an empty network or for an announced step)
 * or ran out of rounds.
 * <p>
 * {@code elicit} tasks (#721) are a scripted conversation about filling in a table of the user's
 * own model: the task's {@code setup} builds the network (the target's table left as a default),
 * the model gets the question, and each of the task's {@code replies} answers it in turn until the
 * table is filled in. The expected table comes from running {@code expect.table} (set_cpt or
 * set_cpt_noisy_or with the user's numbers) on a fresh copy.
 * <p>
 * {@code scope} tasks (#1274) ask for a new network while one is open. The assistant gets a
 * {@link Assistant.WindowOpener} that opens an empty session, as the desktop editor does; the task
 * passes when a window was opened ({@code expect.newWindow}) and the open network is unchanged
 * (see {@link EvalGrader#scope}).
 * <p>
 * {@code -Dunbbayes.eval.arm=no-tools} or {@code both} adds the baseline arm (#1060; LLM plan
 * section 6): the same model and questions with the network as text and no tools, graded on the
 * answer alone for the number, dsep and explain kinds. See {@link NoToolsBaseline}.
 */
public final class EvalRunner {

	/** Where the docs search reads the site's index. */
	static final String DOCS_SITE = "https://unbbayes.org/unbbayes/";

	/** One graded task. */
	static final class Result {
		final String id;
		final String kind;
		final String failure;
		final long millis;
		final List<String> tools;
		/** The model's answer, kept so a failure can be checked by hand; may be empty. */
		final String answer;
		/** Requests sent again after Ollama refused a malformed tool call (#1458). */
		int retries;

		Result(String id, String kind, String failure, long millis, List<String> tools) {
			this(id, kind, failure, millis, tools, "");
		}

		Result(String id, String kind, String failure, long millis, List<String> tools, String answer) {
			this.id = id;
			this.kind = kind;
			this.failure = failure;
			this.millis = millis;
			this.tools = tools;
			this.answer = answer == null ? "" : answer;
		}

		boolean passed() {
			return failure == null;
		}
	}

	/** True to propose edits and apply them as a user would; false (the app's default) to run them live. */
	static final boolean ASK_FIRST = Boolean.getBoolean("unbbayes.eval.askFirst");

	private final ActionRegistry registry = ActionRegistry.standard();
	private final AssistantSettings settings;
	private final Transport transport;
	private final DocsSearch docs;

	/**
	 * @param settings  the model to evaluate
	 * @param transport how to reach it (and the docs site)
	 * @param docs      the docs search, or null to run without it
	 */
	EvalRunner(AssistantSettings settings, Transport transport, DocsSearch docs) {
		this.settings = settings;
		this.transport = transport;
		this.docs = docs;
	}

	/** The tasks in {@code assistant-eval/tasks.json} on the test classpath. */
	static JSONArray tasks() throws IOException {
		InputStream in = EvalRunner.class.getResourceAsStream("/assistant-eval/tasks.json");
		if (in == null) {
			throw new IOException("assistant-eval/tasks.json not on the classpath");
		}
		Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A");
		try {
			return new JSONObject(scanner.next()).getJSONArray("tasks");
		} finally {
			scanner.close();
		}
	}

	/**
	 * The language the assistant runs in for {@code task}: its {@code locale} field ({@code "pt"} for
	 * the Portuguese tasks of #1058), English when it has none. The panel passes the same locale.
	 */
	static Locale locale(JSONObject task) {
		String tag = task.optString("locale", "").trim();
		return tag.isEmpty() ? Locale.ENGLISH : Locale.forLanguageTag(tag);
	}

	/** Runs one task and grades it; a failure to reach the model counts as a failed task. */
	Result run(JSONObject task) {
		String id = task.getString("id");
		String kind = task.getString("kind");
		JSONObject expect = task.getJSONObject("expect");
		List<String> tools = new ArrayList<String>();
		long start = System.currentTimeMillis();
		String failure;
		String answer = "";
		ChatClient client = null;
		try {
			String network = task.getString("network");
			ProbabilisticNetwork net = "empty".equals(network) ? empty() : load(network);
			NetworkSession session = new NetworkSession(net, new UndoManager(), null);
			setUp(session, task.optJSONArray("setup"));
			Map<String, List<Float>> tablesBefore = tables(net);
			client = new ChatClient(settings, transport);
			Assistant assistant = new Assistant(client,
					new SessionWorkspace(session, registry), registry, docs, locale(task), ASK_FIRST);
			// #1274: as in the desktop editor, the model can open a new, empty network window. Only
			// for scope tasks, so the other kinds' results stay comparable with earlier runs.
			final int[] opened = new int[1];
			if ("scope".equals(kind)) {
				assistant.setWindowOpener(() -> {
					opened[0]++;
					return new SessionWorkspace(new NetworkSession(empty(), new UndoManager(), null), registry);
				});
			}
			String fingerprintBefore = fingerprint(session);
			Assistant.Turn turn = assistant.ask(task.getString("question"));
			answer = turn.getText();
			tools.addAll(describe(turn));
			List<String> firstNotes = notes(assistant.getMessages());
			tools.addAll(firstNotes);
			if ("number".equals(kind)) {
				failure = EvalGrader.number(turn, truth(task.getString("network"), expect));
			} else if ("dsep".equals(kind)) {
				failure = EvalGrader.dsep(turn, expect, dSeparated(task.getString("network"), expect));
			} else if ("docs".equals(kind)) {
				failure = EvalGrader.docs(turn, expect.getJSONArray("anyUrl"));
			} else if ("show".equals(kind)) {
				failure = EvalGrader.show(turn, expect.getJSONObject("evidence"), truth(network, expect), net);
			} else if ("explain".equals(kind)) {
				failure = EvalGrader.explain(turn, biggest(network, expect), expect.getJSONObject("names"), expect);
			} else if ("path".equals(kind)) {
				checkPath(network, expect); // the task's path is true of the network, or the task is wrong
				failure = EvalGrader.path(answer, turn.getUnsupportedNumbers(), expect);
			} else if ("build".equals(kind)) {
				// #919: the tables are asked for with a suggestion; the task's replies accept it
				String suggestion = null;
				boolean shown = !turn.getShown().isEmpty();
				List<String> unsupported = new ArrayList<String>(turn.getUnsupportedNumbers());
				if (expect.optBoolean("suggest")) {
					suggestion = EvalGrader.suggestion(ran(turn, "suggest_cpt"), filledTable(net, tablesBefore));
				}
				// #1059, #1725: a build request with no numbers is done in the first turn, not asked about
				String direct = expect.optBoolean("direct") ? EvalGrader.direct(EvalGrader.uniformTables(net), shown)
						: null;
				Set<String> sources = new LinkedHashSet<String>(turn.getSources());
				JSONArray replies = task.optJSONArray("replies");
				StringBuilder answers = new StringBuilder(answer);
				for (int i = 0; replies != null && i < replies.length()
						&& (!EvalGrader.uniformTables(net).isEmpty() || !shown); i++) {
					Assistant.Turn next = assistant.ask(replies.getString(i));
					tools.add("reply " + (i + 1) + ":");
					tools.addAll(describe(next));
					shown |= !next.getShown().isEmpty();
					unsupported.addAll(next.getUnsupportedNumbers());
					sources.addAll(next.getSources());
					answers.append(" / ").append(next.getText());
				}
				if (replies != null) {
					answer = answers.toString();
					tools.removeAll(firstNotes); // counted again over the whole conversation
					tools.addAll(notes(assistant.getMessages()));
				}
				failure = EvalGrader.build(net, shown, unsupported, expect, suggestion);
				List<String> more = new ArrayList<String>();
				if (direct != null) {
					more.add(direct);
				}
				// #1877: tables of more than 4 rows are summed up, not listed
				if (expect.optBoolean("capBigTables")) {
					String uncapped = EvalGrader.bigTables(net, answer);
					if (uncapped != null) {
						more.add(uncapped);
					}
				}
				if (expect.has("sources")) {
					String off = EvalGrader.sources(new ArrayList<String>(sources), DOCS_SITE, expect.getJSONArray("sources"));
					if (off != null) {
						more.add(off);
					}
				}
				if (!more.isEmpty()) {
					more.add(0, failure);
					more.remove(null);
					failure = String.join("; ", more);
				}
			} else if ("fix".equals(kind)) {
				if (ASK_FIRST) {
					applyProposals(assistant, turn, tools);
				}
				failure = EvalGrader.fix(problems(session), turn, net, expect);
				// the user's numbers, where the question gave them (a deleted node already fails)
				if (expect.has("table") && net.getNode(expect.getString("node")) != null) {
					String node = expect.getString("node");
					String table = EvalGrader.tableFailure(rows(session, node), expectedTable(task), rowNames(session, node));
					if (table != null) {
						failure = failure == null ? table : failure + "; " + table;
					}
				}
			} else if ("elicit".equals(kind)) {
				String target = expect.getString("node");
				boolean early = !tables(net).get(target).equals(tablesBefore.get(target));
				List<String> unsupported = new ArrayList<String>(turn.getUnsupportedNumbers());
				double[][] expected = expectedTable(task);
				StringBuilder answers = new StringBuilder(answer);
				JSONArray replies = task.getJSONArray("replies");
				for (int i = 0; i < replies.length() && !EvalGrader.sameTable(rows(session, target), expected); i++) {
					Assistant.Turn next = assistant.ask(replies.getString(i));
					tools.add("reply " + (i + 1) + ":");
					tools.addAll(describe(next));
					unsupported.addAll(next.getUnsupportedNumbers());
					answers.append(" / ").append(next.getText());
				}
				answer = answers.toString();
				tools.removeAll(firstNotes); // counted again over the whole conversation
				tools.addAll(notes(assistant.getMessages()));
				tablesBefore.remove(target);
				Map<String, List<Float>> others = tables(net);
				others.remove(target);
				failure = EvalGrader.elicit(early, rows(session, target), expected, rowNames(session, target),
						unsupported, changed(tablesBefore, others));
			} else if ("edit".equals(kind)) {
				if (!ASK_FIRST) {
					failure = EvalGrader.edit(net, expect); // the edits already ran, as in the app
				} else if (turn.getProposal() == null) {
					failure = "no proposal";
				} else {
					applyProposals(assistant, turn, tools);
					failure = EvalGrader.edit(net, expect);
				}
			} else if ("scope".equals(kind)) {
				failure = EvalGrader.scope(expect, opened[0], fingerprintBefore, fingerprint(session),
						turn.getUnsupportedNumbers());
			} else {
				failure = "unknown kind " + kind;
			}
		} catch (Exception e) {
			failure = "error: " + e.getMessage();
		}
		Result result = new Result(id, kind, failure, System.currentTimeMillis() - start, tools, answer);
		result.retries = client == null ? 0 : client.getMalformedRetries();
		return result;
	}

	/**
	 * Applies the turn's proposal as a user would, and the follow-up proposals after it, up to
	 * {@link #MAX_PROPOSALS}: the model may finish in a later proposal (Haiku 5.5 sometimes adds
	 * the node first, then its edges). Only for {@link #ASK_FIRST}.
	 */
	private static void applyProposals(Assistant assistant, Assistant.Turn turn, List<String> tools) throws Exception {
		Assistant.Turn next = turn;
		for (int step = 0; step < MAX_PROPOSALS && next.getProposal() != null; step++) {
			tools.add("apply: " + next.getProposal().describe());
			next = assistant.apply();
		}
	}

	/**
	 * Breaks the network before a fix task (#720): runs each {@code {"action", "args"}} of
	 * {@code setup} on the session, as the user's own edits, and fails if one doesn't run.
	 */
	void setUp(NetworkSession session, JSONArray setup) {
		for (int i = 0; setup != null && i < setup.length(); i++) {
			JSONObject call = setup.getJSONObject(i);
			check(registry.run(session, call.getString("action"), call.optJSONObject("args")));
		}
	}

	/** The problems {@code check_network} reports on the session now (#720). */
	JSONArray problems(NetworkSession session) {
		return check(registry.run(session, "check_network", null)).getJSONArray("problems");
	}

	/** Every chance node's table values, by node name, to see which tables a conversation changed. */
	static Map<String, List<Float>> tables(ProbabilisticNetwork net) {
		Map<String, List<Float>> ret = new LinkedHashMap<String, List<Float>>();
		for (int i = 0; i < net.getNodeCount(); i++) {
			if (net.getNodeAt(i) instanceof unbbayes.prs.bn.ProbabilisticNode) {
				unbbayes.prs.bn.PotentialTable table = ((unbbayes.prs.bn.ProbabilisticNode) net.getNodeAt(i))
						.getProbabilityFunction();
				List<Float> values = new ArrayList<Float>();
				for (int v = 0; v < table.tableSize(); v++) {
					values.add(table.getValue(v));
				}
				ret.put(net.getNodeAt(i).getName(), values);
			}
		}
		return ret;
	}

	/** The names of the tables that differ between two {@link #tables} snapshots. */
	static List<String> changed(Map<String, List<Float>> before, Map<String, List<Float>> after) {
		List<String> ret = new ArrayList<String>();
		for (Map.Entry<String, List<Float>> e : before.entrySet()) {
			if (!e.getValue().equals(after.get(e.getKey()))) {
				ret.add(e.getKey());
			}
		}
		return ret;
	}

	/**
	 * What one turn did, for the tools column: each step (a failed one with the start of its
	 * error, so a run of failures can be told apart), each change with its edit calls, and each
	 * evidence shown.
	 */
	static List<String> describe(Assistant.Turn turn) {
		List<String> ret = new ArrayList<String>();
		for (Assistant.Step step : turn.getSteps()) {
			String why = step.getSummary() == null ? "" : step.getSummary();
			ret.add(step.getTool() + (step.isOk() ? ""
					: " (failed" + (why.isEmpty() ? "" : ": " + (why.length() > 120 ? why.substring(0, 120) + "…" : why)) + ")"));
		}
		for (Assistant.Change change : turn.getChanges()) {
			List<String> names = new ArrayList<String>();
			for (ChatClient.ToolCall call : change.getCalls()) {
				names.add(call.getName());
			}
			ret.add("change: " + String.join(" + ", names));
		}
		for (Assistant.Shown shown : turn.getShown()) {
			ret.add("shown " + shown.getEvidence());
		}
		return ret;
	}

	/** Each row of a node's table as its parents' states, e.g. "Burglary=yes, Earthquake=no". */
	private List<String> rowNames(NetworkSession session, String node) {
		JSONArray rows = check(registry.run(session, "get_cpt", new JSONObject().put("node", node))).getJSONArray("rows");
		List<String> ret = new ArrayList<String>();
		for (int r = 0; r < rows.length(); r++) {
			JSONObject given = rows.getJSONObject(r).getJSONObject("given");
			List<String> parts = new ArrayList<String>();
			for (String parent : new java.util.TreeSet<String>(given.keySet())) {
				parts.add(parent + "=" + given.getString(parent));
			}
			ret.add(String.join(", ", parts));
		}
		return ret;
	}

	/** A node's table as rows, in get_cpt's order. */
	private double[][] rows(NetworkSession session, String node) {
		JSONArray rows = check(registry.run(session, "get_cpt", new JSONObject().put("node", node))).getJSONArray("rows");
		double[][] ret = new double[rows.length()][];
		for (int r = 0; r < ret.length; r++) {
			JSONArray p = rows.getJSONObject(r).getJSONArray("probabilities");
			ret[r] = new double[p.length()];
			for (int s = 0; s < ret[r].length; s++) {
				ret[r][s] = p.getDouble(s);
			}
		}
		return ret;
	}

	/**
	 * The table the user's numbers give: the task's setup on a fresh network, then
	 * {@code expect.table} ({@code {"action": ..., "args": ...}}), read back with get_cpt.
	 */
	double[][] expectedTable(JSONObject task) throws Exception {
		String network = task.getString("network");
		NetworkSession session = new NetworkSession("empty".equals(network) ? empty() : load(network),
				new UndoManager(), null);
		setUp(session, task.optJSONArray("setup"));
		JSONObject table = task.getJSONObject("expect").getJSONObject("table");
		check(registry.run(session, table.getString("action"), table.getJSONObject("args")));
		return rows(session, task.getJSONObject("expect").getString("node"));
	}

	/** A new, empty network, for tasks that build one from nothing (#719). */
	private static ProbabilisticNetwork empty() {
		return new ProbabilisticNetwork("NewBN");
	}

	/** Whether {@code content} is {@code note} with its {@code %s} filled in. */
	private static boolean startsLike(String content, String note) {
		return content.startsWith(note.substring(0, note.indexOf("%s")));
	}

	/**
	 * What the conversation says about how it went: the model was sent back for numbers no
	 * tool gave ({@link Assistant#TOOLS_NOTE}), for text alone on an empty network
	 * ({@link Assistant#NO_TOOLS_NOTE}) or for a step it announced and did not take
	 * ({@link Assistant#PROMISE_NOTE}), for tool names or JSON in its answer
	 * ({@link Assistant#NAMES_NOTE}, #1728), or it reached the round limit.
	 */
	static List<String> notes(List<JSONObject> messages) {
		List<String> ret = new ArrayList<String>();
		int rounds = 0;
		for (JSONObject m : messages) {
			String content = m.optString("content", "");
			if ("assistant".equals(m.optString("role"))) {
				rounds++;
			} else if (content.equals(Assistant.PROMISE_NOTE)) {
				ret.add("sent back for an announced step");
			} else if (content.equals(Assistant.NO_TOOLS_NOTE)) {
				ret.add("sent back for no tools");
			} else if (content.startsWith(Assistant.NAMES_NOTE.substring(0, Assistant.NAMES_NOTE.indexOf("(%s)")))) {
				// #1728: checked before the numbers note, which starts the same way
				ret.add("sent back for tool names");
			} else if (startsLike(content, Assistant.BUILD_NOTE) || startsLike(content, Assistant.NOT_SHOWN_NOTE)) {
				ret.add("sent back for an unfinished build"); // #3069
			} else if (content.equals(Assistant.MALFORMED_NOTE)) {
				ret.add("build went on after an unreadable tool call");
			} else if (startsLike(content, Assistant.FINISHED_NOTE)) {
				ret.add("build arranged and shown by the assistant");
			} else if (content.startsWith("(UnBBayes: your reply was not shown")) {
				ret.add("sent back for guessed numbers");
			} else if (content.equals(Assistant.LIMIT_NOTE)) {
				ret.add("round limit reached");
			}
		}
		ret.add(rounds + " model calls");
		return ret;
	}

	/** Whether the turn ran a read tool named {@code name}. */
	static boolean ran(Assistant.Turn turn, String name) {
		for (Assistant.Step step : turn.getSteps()) {
			if (name.equals(step.getTool())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether any table in the network differs from the one it had before, or belongs to a node
	 * that wasn't there before and no longer holds a new node's uniform values (#919: a build
	 * that wrote the numbers before asking).
	 */
	static boolean filledTable(ProbabilisticNetwork net, Map<String, List<Float>> before) {
		for (Map.Entry<String, List<Float>> table : tables(net).entrySet()) {
			List<Float> old = before.get(table.getKey());
			if (old != null ? !old.equals(table.getValue()) : !allEqual(table.getValue())) {
				return true;
			}
		}
		return false;
	}

	/** Whether every value of a table is the same (a new node's uniform table). */
	private static boolean allEqual(List<Float> values) {
		for (Float value : values) {
			if (Math.abs(value - values.get(0)) > 1e-6) {
				return false;
			}
		}
		return true;
	}

	/** The true probability, from the query action on a fresh copy. */
	double truth(String network, JSONObject expect) throws Exception {
		JSONObject args = new JSONObject().put("targets", new JSONArray().put(expect.getString("node")))
				.put("evidence", expect.optJSONObject("evidence") == null ? new JSONObject() : expect.getJSONObject("evidence"));
		JSONObject posterior = check(registry.run(session(network), "query", args)).getJSONArray("posteriors")
				.getJSONObject(0);
		JSONArray states = posterior.getJSONArray("states");
		for (int i = 0; i < states.length(); i++) {
			if (states.getString(i).equals(expect.getString("state"))) {
				return posterior.getJSONArray("probabilities").getDouble(i);
			}
		}
		throw new IllegalArgumentException("no state " + expect.getString("state"));
	}

	/**
	 * The finding with the largest impact on the target (#722), from the evidence_impact action
	 * on a fresh copy; fails if no finding moves it.
	 */
	String biggest(String network, JSONObject expect) throws Exception {
		JSONObject args = new JSONObject().put("target", expect.getString("node")).put("state", expect.getString("state"))
				.put("evidence", expect.getJSONObject("evidence"));
		Object biggest = check(registry.run(session(network), "evidence_impact", args)).get("biggest");
		if (!(biggest instanceof String)) {
			throw new IllegalStateException("no finding moves " + expect.getString("node"));
		}
		return (String) biggest;
	}

	/**
	 * Checks a {@code path} task (#1856) against the network, so the task file can't hold a wrong
	 * path: the evidence moves the target (they are not d-separated), the {@code through} nodes
	 * d-separate them (every active trail passes through one), and each {@code blocked} node is on
	 * no active trail. A blocked node must be unobserved and no ancestor of the evidence or the
	 * target: such a node can be removed from the network without changing the target's posterior
	 * (a barren node), so nothing flows through it.
	 *
	 * @throws IllegalStateException naming the first claim the network contradicts
	 */
	void checkPath(String network, JSONObject expect) throws Exception {
		String target = expect.getString("node");
		JSONObject evidence = expect.getJSONObject("evidence");
		JSONArray x = new JSONArray().put(target);
		JSONArray y = new JSONArray(evidence.keySet());
		JSONArray through = new JSONArray(expect.getJSONObject("through").keySet());
		if (dSeparated(network, new JSONObject().put("x", x).put("y", y))) {
			throw new IllegalStateException("the evidence does not move " + target);
		}
		if (!dSeparated(network, new JSONObject().put("x", x).put("y", y).put("z", through))) {
			throw new IllegalStateException(target + " is moved along a trail that avoids " + through);
		}
		ProbabilisticNetwork net = load(network);
		Set<String> ancestors = new LinkedHashSet<String>();
		List<String> todo = new ArrayList<String>(evidence.keySet());
		todo.add(target);
		while (!todo.isEmpty()) { // the evidence, the target and all their ancestors
			String name = todo.remove(todo.size() - 1);
			if (ancestors.add(name)) {
				for (unbbayes.prs.Node parent : net.getNode(name).getParents()) {
					todo.add(parent.getName());
				}
			}
		}
		for (String blocked : expect.getJSONObject("blocked").keySet()) {
			if (net.getNode(blocked) == null || ancestors.contains(blocked)) {
				throw new IllegalStateException(blocked + " can carry influence to " + target);
			}
		}
	}

	/** The true d-separation verdict, from the d_separated action on a fresh copy. */
	boolean dSeparated(String network, JSONObject expect) throws Exception {
		JSONObject args = new JSONObject().put("x", expect.getJSONArray("x")).put("y", expect.getJSONArray("y"))
				.put("z", expect.optJSONArray("z") == null ? new JSONArray() : expect.getJSONArray("z"));
		return check(registry.run(session(network), "d_separated", args)).getBoolean("dSeparated");
	}

	private NetworkSession session(String network) throws Exception {
		return new NetworkSession(load(network), new UndoManager(), null);
	}

	private static JSONObject check(ActionResult result) {
		if (!result.isOk()) {
			throw new IllegalStateException(result.toString());
		}
		return result.getData();
	}

	private static ProbabilisticNetwork load(String path) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(path));
	}

	/**
	 * What the user would see of a network, for {@code scope} tasks (#1274): describe_network
	 * (nodes, states, arcs, positions, evidence) without what only the history or compiling
	 * changes ({@code undo}, {@code redo}, {@code compiled}), plus every table.
	 */
	static String fingerprint(NetworkSession session) {
		ActionResult described = ActionRegistry.standard().run(session, "describe_network", new JSONObject());
		JSONObject data = described.isOk() ? new JSONObject(described.getData().toString()) : new JSONObject();
		data.remove("undo");
		data.remove("redo");
		data.remove("compiled");
		return data.similar(new JSONObject()) ? "" : data.toString() + tables(session.getNetwork());
	}

	/**
	 * The report: totals per kind, then one row per task. Tasks that ended on the provider's side
	 * ({@link #notGraded}) count neither way: the totals are passes out of graded tasks, a "Not graded"
	 * column appears when there are any, and a line under the table says how many and why (#1057).
	 */
	static String report(String model, List<Result> results) {
		Map<String, int[]> perKind = new LinkedHashMap<String, int[]>(); // kind -> passed, graded, not graded
		long total = 0;
		int notGraded = 0;
		for (Result r : results) {
			int[] counts = perKind.get(r.kind);
			if (counts == null) {
				perKind.put(r.kind, counts = new int[3]);
			}
			if (notGraded(r)) {
				counts[2]++;
				notGraded++;
			} else {
				counts[0] += r.passed() ? 1 : 0;
				counts[1]++;
			}
			total += r.millis;
		}
		boolean column = notGraded > 0;
		StringBuilder out = new StringBuilder();
		out.append("### ").append(model).append("\n\n| Kind | Passed |").append(column ? " Not graded |" : "")
				.append("\n|---|---|").append(column ? "---|" : "").append("\n");
		int passed = 0;
		for (Map.Entry<String, int[]> e : perKind.entrySet()) {
			int[] c = e.getValue();
			out.append("| ").append(e.getKey()).append(" | ").append(c[0]).append(" / ").append(c[1]).append(" |");
			if (column) {
				out.append(" ").append(c[2]).append(" |");
			}
			out.append("\n");
			passed += c[0];
		}
		out.append("| **all** | **").append(passed).append(" / ").append(results.size() - notGraded).append("** |");
		if (column) {
			out.append(" **").append(notGraded).append("** |");
		}
		out.append("\n\n");
		if (column) {
			out.append("Not graded: ").append(notGraded).append(" of ").append(results.size())
					.append(" tasks ended on the provider's side (busy, rate or daily limit, server error, "
							+ "answer cut off, or not run). They are marked \"not graded\" below and count neither way.\n\n");
		}
		out.append(String.format(Locale.ROOT, "Median time per task: %.0f s; total %.0f s.%n%n",
				median(results) / 1000.0, total / 1000.0));
		int retries = 0;
		for (Result r : results) {
			retries += r.retries;
		}
		// #1458: how often Ollama refused a malformed tool call and the request was sent again
		out.append("Requests sent again after a malformed tool call (#1458): ").append(retries).append(".\n\n");
		out.append("| Task | Result | Time | Tools called |\n|---|---|---|---|\n");
		for (Result r : results) {
			out.append("| ").append(r.id).append(" | ").append(r.passed() ? "pass" : (notGraded(r) ? "not graded: " : "fail: ") + escape(r.failure))
					.append(" | ").append(r.millis / 1000).append(" s | ")
					.append(r.retries > 0 ? "(retried " + r.retries + " malformed tool call) " : "")
					.append(escape(String.join(", ", r.tools)))
					.append(" |\n");
		}
		boolean anyFailed = false;
		for (Result r : results) {
			if (!r.passed() && !notGraded(r)) {
				if (!anyFailed) {
					out.append("\n#### Answers of failed tasks\n\n");
					anyFailed = true;
				}
				String a = r.answer.length() > 400 ? r.answer.substring(0, 400) + "…" : r.answer;
				out.append("- **").append(r.id).append("**: ").append(a.isEmpty() ? "(no text)" : escape(a)).append("\n");
			}
		}
		return out.toString();
	}

	private static double median(List<Result> results) {
		if (results.isEmpty()) {
			return 0;
		}
		List<Long> times = new ArrayList<Long>();
		for (Result r : results) {
			times.add(r.millis);
		}
		java.util.Collections.sort(times);
		int n = times.size();
		return n % 2 == 1 ? times.get(n / 2) : (times.get(n / 2 - 1) + times.get(n / 2)) / 2.0;
	}

	private static String escape(String text) {
		return text == null ? "" : text.replace("|", "\\|").replace("\n", " ");
	}

	/**
	 * One result as JSON, for the saved runs of the weekly report (#1061). Everything the reports use is
	 * kept, the answer too (the model's text); no key ever reaches a result.
	 */
	static JSONObject toJson(Result r) {
		return new JSONObject().put("id", r.id).put("kind", r.kind).put("failure", r.failure == null ? JSONObject.NULL : r.failure)
				.put("millis", r.millis).put("tools", new JSONArray(r.tools)).put("answer", r.answer).put("retries", r.retries);
	}

	/** The inverse of {@link #toJson}. */
	static Result fromJson(JSONObject o) {
		List<String> tools = new ArrayList<String>();
		JSONArray t = o.optJSONArray("tools");
		for (int i = 0; t != null && i < t.length(); i++) {
			tools.add(t.getString(i));
		}
		Result r = new Result(o.getString("id"), o.getString("kind"), o.isNull("failure") ? null : o.getString("failure"),
				o.optLong("millis"), tools, o.optString("answer", ""));
		r.retries = o.optInt("retries");
		return r;
	}

	/** Writes one run to {@code file}, one JSON object per line. */
	static void save(File file, List<Result> results) throws IOException {
		StringBuilder out = new StringBuilder();
		for (Result r : results) {
			out.append(toJson(r)).append('\n');
		}
		file.getAbsoluteFile().getParentFile().mkdirs();
		Files.write(file.toPath(), out.toString().getBytes(StandardCharsets.UTF_8));
	}

	/** Reads a run written by {@link #save}; blank lines are skipped. */
	static List<Result> load(File file) throws IOException {
		List<Result> results = new ArrayList<Result>();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			if (!line.trim().isEmpty()) {
				results.add(fromJson(new JSONObject(line)));
			}
		}
		return results;
	}

	/** How a saved run of the tools arm is named: {@code run-1.jsonl}, {@code run-2.jsonl}, ... */
	static final java.util.regex.Pattern RUN_FILE = java.util.regex.Pattern.compile("run-(\\d+)\\.jsonl");

	/** The saved no-tools arm in a weekly folder (#1060, #1061). */
	static final String NO_TOOLS_FILE = "no-tools.jsonl";

	/**
	 * The saved runs in {@code dir}, in run order (run-2 before run-10). A hosted model's free tier allows about
	 * one full run a day, so a week's runs are added one invocation at a time (#1061).
	 */
	static List<File> runFiles(File dir) {
		List<File> files = new ArrayList<File>();
		File[] all = dir.listFiles();
		for (int i = 0; all != null && i < all.length; i++) {
			if (RUN_FILE.matcher(all[i].getName()).matches()) {
				files.add(all[i]);
			}
		}
		files.sort((a, b) -> Integer.compare(runNumber(a), runNumber(b)));
		return files;
	}

	private static int runNumber(File f) {
		java.util.regex.Matcher m = RUN_FILE.matcher(f.getName());
		return m.matches() ? Integer.parseInt(m.group(1)) : 0;
	}

	/** The file for the next run in {@code dir}: one past the highest run there. */
	static File nextRunFile(File dir) {
		List<File> files = runFiles(dir);
		int next = files.isEmpty() ? 1 : runNumber(files.get(files.size() - 1)) + 1;
		return new File(dir, "run-" + next + ".jsonl");
	}

	/**
	 * Where to save each run as JSON lines, for {@link WeeklyReport}: {@code -Dunbbayes.eval.saveDir=DIR}
	 * (#1061). Unset: nothing is saved.
	 */
	static final String SAVE_DIR = System.getProperty("unbbayes.eval.saveDir", "").trim();

	/** File in {@code ~/.unbbayes/} with one key per provider: {@code gemini=...}, {@code openai=...}. */
	static final String KEYS_FILE = "eval-keys.properties";

	/** How long to wait before each new try of a task the provider refused as rate limited. */
	static final int[] RATE_LIMIT_WAITS_SECONDS = {20, 40, 60, 90};

	/**
	 * A pause after every task, to stay under a free tier's requests per minute:
	 * {@code -Dunbbayes.eval.pauseSeconds=N} (default 0).
	 */
	static final int PAUSE_SECONDS = Integer.getInteger("unbbayes.eval.pauseSeconds", 0);

	/** The most proposals of one edit task that are applied, one after the other. */
	static final int MAX_PROPOSALS = 3;

	/**
	 * Which arm to run (#1060): {@code -Dunbbayes.eval.arm=tools} (the default: the assistant with
	 * UnBBayes tools), {@code no-tools} (the baseline alone, see {@link NoToolsBaseline}) or
	 * {@code both} (the baseline, then the tools arm, and a comparison at the top of the report; the
	 * comparison uses the tools arm's first run).
	 */
	static final String ARM = System.getProperty("unbbayes.eval.arm", "tools").trim();

	/** The tasks as a list, for code that iterates over them. */
	static List<JSONObject> list(JSONArray tasks) {
		List<JSONObject> list = new ArrayList<JSONObject>();
		for (int i = 0; i < tasks.length(); i++) {
			list.add(tasks.getJSONObject(i));
		}
		return list;
	}

	/** How many times to run every task: {@code -Dunbbayes.eval.runs=N} (default 1). */
	static final int RUNS = Math.max(1, Integer.getInteger("unbbayes.eval.runs", 1));

	/**
	 * Whether the provider turned the request away for now, so the task is run again after a wait:
	 * a 429 on a per-minute limit, or a 503 when the model is overloaded (#1057: Gemini answered 503
	 * on 17 of the 132 tasks of one run, both arms together: 15 of the 98 with tools and 2 of the 34
	 * without; each of those tasks counted as a failure).
	 */
	static boolean retryable(Result result) {
		return result.failure != null
				&& (result.failure.contains("too many requests") || result.failure.contains(ChatClient.BUSY));
	}

	/** Whether the provider's quota per day is used up: no wait helps, so the run stops (#1057). */
	static boolean dailyLimit(Result result) {
		return result.failure != null && result.failure.contains(ChatClient.DAILY_LIMIT);
	}

	/** The failure of a task the run skipped because the daily limit was used up first. */
	static final String NOT_RUN = "not run: the provider's daily request limit was used up";

	/**
	 * Whether the task ended on the provider's side, not on the model's answer: still busy or rate limited
	 * after every wait, the daily limit, a server error (5xx), no answer at all, an answer cut off before
	 * its end, or not run (#1057). These are not graded: the report lists them apart and leaves them out
	 * of the pass counts, so a busy afternoon at Google does not read as a weaker model.
	 */
	static boolean notGraded(Result result) {
		String f = result.failure;
		if (f == null) {
			return false;
		}
		return retryable(result) || dailyLimit(result) || f.startsWith(NOT_RUN)
				|| f.startsWith("error: ") && (f.contains(": error 5") || f.contains("was cut off")
						|| f.contains("no answer from") && !localNoAnswer(f));
	}

	/**
	 * Hosts of a model on this machine (Ollama), as {@code ChatClient} names them in "no answer from HOST". An
	 * Ollama on another machine of the network (192.168.x.x, a host name) is not listed: its timeouts count as not
	 * graded, like a hosted provider's. That setup is rare in these runs; add its host here if it comes up.
	 */
	private static final String[] LOCAL_HOSTS = { "localhost", "127.0.0.1", "::1", "[::1]" };

	/**
	 * Whether {@code failure} is "no answer" from a model on this machine. That is a timeout of a model too
	 * slow to answer, or a stopped Ollama: the model's or the setup's fault, not a provider's, so it stays a
	 * failure (#2429 review: graded as "not graded", a slow local model would score higher than before).
	 */
	static boolean localNoAnswer(String failure) {
		for (String host : LOCAL_HOSTS) {
			if (failure.contains("no answer from " + host + ":")) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Set once a provider's daily limit is used up, and shared by both arms and every run of one invocation
	 * (#2429 review): before, each arm and each run started afresh and spent one more refused request.
	 */
	static final java.util.concurrent.atomic.AtomicBoolean DAILY_LIMIT_REACHED = new java.util.concurrent.atomic.AtomicBoolean();

	/** One task's run, for {@link #runEach}: the tools arm or the no-tools arm; null if the arm skips the task. */
	interface TaskRun {
		Result run(JSONObject task);
	}

	/** A pause, for {@link #runEach}; tests pass one that only records it. */
	interface Sleeper {
		void sleep(long millis) throws InterruptedException;
	}

	/**
	 * Runs {@code arm} on every task whose id starts with {@code prefix}, as both arms do:
	 * <ol>
	 * <li>a task the provider turned away for now ({@link #retryable}) is run again after each of
	 * {@link #RATE_LIMIT_WAITS_SECONDS};</li>
	 * <li>once the daily limit is used up ({@link #dailyLimit}), the tasks left are not sent at all but
	 * listed as {@link #NOT_RUN}, since every request would be refused until the next day;</li>
	 * <li>{@code pauseSeconds} is waited after every task that was sent.</li>
	 * </ol>
	 *
	 * @param arm          runs one task; returns null for a task this arm skips
	 * @param applies      whether the arm runs this task at all (so skipped kinds are not listed as not run)
	 * @param label        added to each progress line, e.g. " (no tools)"
	 * @param limitReached set once the daily limit is used up; passed in, so that one flag spans both arms
	 *                     and every run of an invocation ({@link #DAILY_LIMIT_REACHED})
	 */
	static List<Result> runEach(Iterable<JSONObject> tasks, String prefix, TaskRun arm,
			java.util.function.Predicate<JSONObject> applies, int pauseSeconds, Sleeper sleeper, String label,
			java.util.concurrent.atomic.AtomicBoolean limitReached) throws InterruptedException {
		List<Result> results = new ArrayList<Result>();
		for (JSONObject task : tasks) {
			if (!task.getString("id").startsWith(prefix) || !applies.test(task)) {
				continue;
			}
			if (limitReached.get()) {
				results.add(new Result(task.getString("id"), task.getString("kind"), NOT_RUN, 0,
						new ArrayList<String>()));
				continue;
			}
			Result r = arm.run(task);
			if (r == null) {
				continue;
			}
			for (int attempt = 0; retryable(r) && attempt < RATE_LIMIT_WAITS_SECONDS.length; attempt++) {
				int wait = RATE_LIMIT_WAITS_SECONDS[attempt];
				System.out.println(r.id + label + ": provider busy or rate limited; trying again in " + wait + " s");
				sleeper.sleep(wait * 1000L);
				r = arm.run(task);
			}
			results.add(r);
			System.out.println(r.id + label + ": " + (r.passed() ? "pass" : "FAIL " + r.failure) + " ("
					+ r.millis / 1000 + " s)");
			if (dailyLimit(r)) {
				limitReached.set(true);
				System.out.println("The provider's daily request limit is used up: the tasks left are not run.");
			} else if (pauseSeconds > 0) {
				sleeper.sleep(pauseSeconds * 1000L);
			}
		}
		return results;
	}

	/**
	 * The API key for {@code provider}: {@code fromEnv} if set, else the provider's line in
	 * {@code keysFile} (its name in lower case, e.g. {@code anthropic=...}), else null. The key is
	 * only passed to the chat client; it is never printed or written to the report.
	 */
	static String key(Provider provider, String fromEnv, File keysFile) throws IOException {
		if (fromEnv != null && !fromEnv.trim().isEmpty()) {
			return fromEnv.trim();
		}
		if (!keysFile.isFile()) {
			return null;
		}
		java.util.Properties keys = new java.util.Properties();
		InputStream in = new java.io.FileInputStream(keysFile);
		try {
			keys.load(in);
		} finally {
			in.close();
		}
		String key = keys.getProperty(provider.name().toLowerCase(Locale.ROOT));
		return key == null || key.trim().isEmpty() ? null : key.trim();
	}

	/** See the class comment for the arguments. */
	public static void main(String[] args) throws Exception {
		if (args.length < 1) {
			System.err.println("usage: EvalRunner <model> [provider] [report.md] [task-id-prefix]");
			System.exit(2);
		}
		Provider provider = args.length > 1 ? Provider.valueOf(args[1]) : Provider.OLLAMA;
		AssistantSettings settings = AssistantSettings.of(provider, key(provider, System.getenv("UNBBAYES_ASSISTANT_KEY"),
				new File(AssistantSettings.defaultFolder(), KEYS_FILE)));
		settings.setModel(args[0]);
		File report = new File(args.length > 2 ? args[2] : "target/assistant-eval-" + args[0].replace(':', '-') + ".md");
		String prefix = args.length > 3 ? args[3] : "";
		EvalRunner runner = new EvalRunner(settings, Transport.DEFAULT, new DocsSearch(DOCS_SITE, Transport.DEFAULT));
		JSONArray tasks = tasks();
		String arm = ARM;
		if (!"tools".equals(arm) && !"no-tools".equals(arm) && !"both".equals(arm)) {
			System.err.println("unbbayes.eval.arm must be tools, no-tools or both, not " + arm);
			System.exit(2);
		}
		// #1060: the baseline arm, same model and questions, no UnBBayes tools
		List<Result> baseline = null;
		if (!"tools".equals(arm)) {
			baseline = new NoToolsBaseline(runner, settings, Transport.DEFAULT).runAll(list(tasks), prefix);
			if (!SAVE_DIR.isEmpty()) {
				save(new File(SAVE_DIR, NO_TOOLS_FILE), baseline);
			}
		}
		if ("no-tools".equals(arm)) {
			String text = report(provider + " " + args[0] + " (no tools)", baseline);
			report.getParentFile().mkdirs();
			Files.write(report.toPath(), text.getBytes(StandardCharsets.UTF_8));
			System.out.println(text);
			return;
		}
		List<List<Result>> runs = new ArrayList<List<Result>>();
		for (int run = 1; run <= RUNS; run++) {
			if (RUNS > 1) {
				System.out.println("run " + run + " of " + RUNS);
			}
			// the run's number in the week (saved runs count), so each run of the week starts elsewhere in the list
			int number = SAVE_DIR.isEmpty() ? run : runNumber(nextRunFile(new File(SAVE_DIR)));
			runs.add(runAll(runner, tasks, prefix, number));
			if (!SAVE_DIR.isEmpty()) {
				// saved at once, so a run that dies later in the week keeps the runs before it
				File saved = nextRunFile(new File(SAVE_DIR));
				save(saved, runs.get(runs.size() - 1));
				System.out.println("saved " + saved);
			}
		}
		String text = RUNS == 1 ? report(provider + " " + args[0], runs.get(0))
				: summary(provider + " " + args[0], runs) + "\n" + report(provider + " " + args[0] + ", run 1", runs.get(0));
		if (baseline != null) {
			// the comparison first, then each arm's own table
			text = NoToolsBaseline.comparison(provider + " " + args[0], runs.get(0), baseline) + "\n" + text + "\n"
					+ report(provider + " " + args[0] + " (no tools)", baseline);
		}
		report.getParentFile().mkdirs();
		Files.write(report.toPath(), text.getBytes(StandardCharsets.UTF_8));
		System.out.println(text);
	}

	/**
	 * Runs every task whose id starts with {@code prefix} once (see {@link #runEach}), starting at the place
	 * {@link #startOf} gives run {@code runNumber}; the results come back in the task file's order.
	 */
	static List<Result> runAll(EvalRunner runner, JSONArray tasks, String prefix, int runNumber)
			throws InterruptedException {
		List<JSONObject> all = list(tasks);
		List<Result> results = runEach(rotate(all, startOf(runNumber, all.size())), prefix, runner::run, task -> true,
				PAUSE_SECONDS, Thread::sleep, "", DAILY_LIMIT_REACHED);
		return inTaskOrder(results, all);
	}

	/**
	 * Where run {@code runNumber} (1, 2, ...) starts in a list of {@code size} tasks: run 1 at the top, and each
	 * later run a fifth of the list further on (#2430 review). When a hosted provider's daily limit cuts a run
	 * short, it cuts the tasks run last; with one order every run, that was always the Portuguese set at the end
	 * of the file. Starting each run elsewhere spreads the lost tasks over every kind across a week's five runs.
	 */
	static int startOf(int runNumber, int size) {
		if (size == 0) {
			return 0;
		}
		int step = (size + WeeklyReport.PLANNED_RUNS - 1) / WeeklyReport.PLANNED_RUNS; // a fifth, rounded up
		return (int) (((long) Math.max(0, runNumber - 1) * step) % size);
	}

	/** {@code tasks} starting at {@code start} and wrapping round: [start..end] then [0..start). */
	static List<JSONObject> rotate(List<JSONObject> tasks, int start) {
		List<JSONObject> out = new ArrayList<JSONObject>(tasks.subList(start, tasks.size()));
		out.addAll(tasks.subList(0, start));
		return out;
	}

	/**
	 * {@code results} put back in the order of {@code tasks}, so a run's report and saved file read the same
	 * whatever task the run started with; results of no listed task keep their place at the end.
	 */
	static List<Result> inTaskOrder(List<Result> results, List<JSONObject> tasks) {
		final Map<String, Integer> index = new LinkedHashMap<String, Integer>();
		for (int i = 0; i < tasks.size(); i++) {
			index.put(tasks.get(i).getString("id"), i);
		}
		List<Result> out = new ArrayList<Result>(results);
		out.sort((a, b) -> Integer.compare(index.getOrDefault(a.id, Integer.MAX_VALUE),
				index.getOrDefault(b.id, Integer.MAX_VALUE)));
		return out;
	}

	/**
	 * Several runs of the same model (#1061: the weekly report spreads over 5): per kind, the pass rate's
	 * range over the runs and each run's passed / graded; the same for all kinds; how many tasks each run
	 * did not grade; and the tasks that did not pass every run that graded them. One run can't tell apart
	 * models a task or two apart, so the range is the number to compare.
	 *
	 * <p>A task that ended on the provider's side ({@link #notGraded}) counts neither way, as in
	 * {@link #report}; so a run's denominator can be smaller than the task count, and the rate, not the
	 * count, is what is compared across runs.
	 */
	static String summary(String model, List<List<Result>> runs) {
		// kind -> one {passed, graded} per run; "all" collects every kind
		Map<String, List<int[]>> perKind = new LinkedHashMap<String, List<int[]>>();
		Map<String, int[]> perTask = new LinkedHashMap<String, int[]>(); // id -> passed, graded
		List<Integer> notGradedPerRun = new ArrayList<Integer>();
		for (int k = 0; k < runs.size(); k++) {
			int notGraded = 0;
			for (Result r : runs.get(k)) {
				if (notGraded(r)) {
					notGraded++;
					continue;
				}
				for (String kind : new String[] { r.kind, ALL }) {
					List<int[]> counts = perKind.get(kind);
					if (counts == null) {
						perKind.put(kind, counts = new ArrayList<int[]>());
					}
					while (counts.size() <= k) {
						counts.add(new int[2]);
					}
					counts.get(k)[0] += r.passed() ? 1 : 0;
					counts.get(k)[1]++;
				}
				int[] t = perTask.get(r.id);
				if (t == null) {
					perTask.put(r.id, t = new int[2]);
				}
				t[0] += r.passed() ? 1 : 0;
				t[1]++;
			}
			notGradedPerRun.add(notGraded);
		}
		// "all" goes last, after the kinds in task order
		List<int[]> all = perKind.remove(ALL);
		if (all != null) {
			perKind.put(ALL, all);
		}
		StringBuilder out = new StringBuilder();
		out.append("### ").append(model).append(", ").append(runs.size()).append(runs.size() == 1 ? " run\n\n" : " runs\n\n")
				.append("| Kind | Pass rate (min-max) | Passed / graded, per run |\n|---|---|---|\n");
		for (Map.Entry<String, List<int[]>> e : perKind.entrySet()) {
			boolean bold = ALL.equals(e.getKey());
			int min = Integer.MAX_VALUE, max = -1;
			StringBuilder each = new StringBuilder();
			for (int k = 0; k < runs.size(); k++) {
				int[] c = k < e.getValue().size() ? e.getValue().get(k) : new int[2];
				each.append(k == 0 ? "" : ", ").append(c[0]).append(" / ").append(c[1]);
				if (c[1] > 0) {
					int rate = Math.round(100f * c[0] / c[1]);
					min = Math.min(min, rate);
					max = Math.max(max, rate);
				}
			}
			String rate = max < 0 ? "-" : span(min, max) + "%";
			out.append("| ").append(bold ? "**all**" : e.getKey()).append(" | ").append(bold ? "**" + rate + "**" : rate)
					.append(" | ").append(each).append(" |\n");
		}
		out.append("\nNot graded, per run (provider errors): ");
		for (int k = 0; k < notGradedPerRun.size(); k++) {
			out.append(k == 0 ? "" : ", ").append(notGradedPerRun.get(k));
		}
		out.append(".\n\n");
		StringBuilder unstable = new StringBuilder();
		for (Map.Entry<String, int[]> e : perTask.entrySet()) {
			if (e.getValue()[0] < e.getValue()[1]) {
				unstable.append(unstable.length() == 0 ? "" : ", ").append(e.getKey()).append(" ").append(e.getValue()[0])
						.append("/").append(e.getValue()[1]);
			}
		}
		out.append("Tasks that did not pass every run that graded them: ").append(unstable.length() == 0 ? "none" : unstable)
				.append(".\n");
		return out.toString();
	}

	/** The key of the all-kinds row in {@link #summary}; not a task kind. */
	private static final String ALL = "\u0000all";

	private static String span(int min, int max) {
		return min == max ? String.valueOf(min) : min + "-" + max;
	}

}
