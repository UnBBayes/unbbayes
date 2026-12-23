package unbbayes.assistant;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;

/**
 * The no-tools baseline arm of the assistant evaluation (issue #1060; LLM plan section 6, "same
 * model, no tools"). Test scope only, like {@link EvalRunner}.
 * <p>
 * The same model gets the same question, and the network itself as text (its {@code .net} file),
 * but no UnBBayes tools: it can only read the tables and reason or compute by hand. Its answer is
 * graded on the answer alone, with the same rules and the same truth as the tools arm:
 * <ul>
 * <li>{@code number}: the answer states the probability UnBBayes computes, within rounding
 * ({@link EvalGrader#statesProbability});</li>
 * <li>{@code dsep}: its yes/no verdict matches UnBBayes's d-separation ({@link EvalGrader#verdict});</li>
 * <li>{@code explain}: it names the finding UnBBayes finds moved the target most
 * ({@link EvalGrader#biggestNamed}).</li>
 * </ul>
 * The tools arm must also call the right tool and state no unsupported number; here there is no
 * tool to call, so only the answer counts. That makes the baseline's pass rate an upper bound on
 * what the model gets right on its own, and the gap to the tools arm a conservative measure of what
 * UnBBayes adds ("grounded numbers" as a measure, not a claim).
 * <p>
 * The other kinds (build, edit, show, fix, elicit, scope, docs) change the network or the window,
 * or read the docs: without tools there is nothing to grade, so they are skipped, not failed.
 */
final class NoToolsBaseline {

	/** The task kinds whose answer can be graded without tools. */
	static final Set<String> KINDS = Collections.unmodifiableSet(new LinkedHashSet<String>(
			Arrays.asList("number", "dsep", "explain")));

	/**
	 * The system prompt. It says plainly that there are no tools, gives the network, and asks for
	 * the same answer shape the tools arm is graded on (a probability, a yes/no first, a finding).
	 */
	static final String SYSTEM = "You answer questions about a Bayesian network. You have no tools and cannot run "
			+ "inference software: work from the network below (Hugin .net format: nodes, their states, and each node's "
			+ "probability table given its parents). Reason or compute by hand. Give probabilities as numbers. For a "
			+ "yes/no question, start the answer with Yes or No.\n\nThe network:\n\n";

	private final EvalRunner runner;
	private final AssistantSettings settings;
	private final Transport transport;

	/**
	 * @param runner    supplies the truth (query, d_separated, evidence_impact on a fresh copy)
	 * @param settings  the model to evaluate, the same as the tools arm's
	 * @param transport how to reach it
	 */
	NoToolsBaseline(EvalRunner runner, AssistantSettings settings, Transport transport) {
		this.runner = runner;
		this.settings = settings;
		this.transport = transport;
	}

	/** True if this arm grades tasks of {@code kind}. */
	static boolean grades(String kind) {
		return KINDS.contains(kind);
	}

	/** The conversation sent for {@code task}: the system prompt with the network, then the question. */
	static List<JSONObject> messages(String networkText, String question) {
		List<JSONObject> messages = new ArrayList<JSONObject>();
		messages.add(new JSONObject().put("role", "system").put("content", SYSTEM + networkText));
		messages.add(new JSONObject().put("role", "user").put("content", question));
		return messages;
	}

	/**
	 * Runs one task without tools and grades the answer; a failure to reach the model counts as a
	 * failed task, as in the tools arm.
	 *
	 * @return the result, or null if this arm does not grade the task's kind
	 */
	EvalRunner.Result run(JSONObject task) {
		String kind = task.getString("kind");
		if (!grades(kind)) {
			return null;
		}
		String id = task.getString("id");
		JSONObject expect = task.getJSONObject("expect");
		String network = task.getString("network");
		long start = System.currentTimeMillis();
		String answer = "";
		String failure;
		try {
			String text = new String(Files.readAllBytes(new File(network).toPath()), StandardCharsets.UTF_8);
			ChatClient client = new ChatClient(settings, transport);
			// Streamed: without tools a model reasons by hand for minutes, and a plain request hits the
			// client's 120 s read limit before the answer comes (the first live run, 2026-12-14: 16 of 18
			// number and explain tasks timed out). A stream keeps the connection busy while it thinks,
			// so the baseline is graded on its answers, not on a time limit the tools arm never meets.
			client.setStreaming(true);
			// null tools: the request carries no tool definitions at all
			ChatClient.Reply reply = client.complete(messages(text, task.getString("question")), null);
			answer = reply.getText() == null ? "" : reply.getText();
			failure = grade(kind, answer, network, expect);
		} catch (Exception e) {
			failure = "error: " + e.getMessage();
		}
		return new EvalRunner.Result(id, kind, failure, System.currentTimeMillis() - start,
				new ArrayList<String>(Collections.singletonList("no tools")), answer);
	}

	/** Grades {@code answer} against the truth UnBBayes computes; null when it passes. */
	String grade(String kind, String answer, String network, JSONObject expect) throws Exception {
		if ("number".equals(kind)) {
			double truth = runner.truth(network, expect);
			return EvalGrader.statesProbability(answer, truth) ? null
					: "does not state " + String.format(Locale.ROOT, "%.4f", truth);
		}
		if ("dsep".equals(kind)) {
			boolean truth = runner.dSeparated(network, expect);
			Boolean verdict = EvalGrader.verdict(answer);
			if (verdict == null) {
				return "no clear verdict in the answer";
			}
			return verdict.booleanValue() == truth ? null : "verdict " + verdict + ", true answer " + truth;
		}
		if ("explain".equals(kind)) {
			String biggest = runner.biggest(network, expect);
			String named = EvalGrader.biggestNamed(answer, expect.getJSONObject("names"));
			if (named == null) {
				return "does not say which finding moved it most (expected " + biggest + ")";
			}
			return named.equals(biggest) ? null : "names " + named + " as the biggest mover, UnBBayes says " + biggest;
		}
		throw new IllegalArgumentException("no-tools arm does not grade " + kind);
	}

	/**
	 * The two arms side by side, per kind this arm grades: passes with tools, passes without, and
	 * the difference. Tasks of other kinds are left out of both columns, so the counts compare the
	 * same tasks.
	 *
	 * @param withTools the tools arm's results (all kinds)
	 * @param noTools   this arm's results
	 */
	static String comparison(String model, List<EvalRunner.Result> withTools, List<EvalRunner.Result> noTools) {
		// #1057: a task counts only when both arms graded it, so a provider error in either arm (a 503, the
		// daily limit) leaves the task out of both columns instead of scoring against one of them
		Map<String, EvalRunner.Result> tools = new LinkedHashMap<String, EvalRunner.Result>();
		for (EvalRunner.Result r : withTools) {
			tools.put(r.id, r);
		}
		Map<String, int[]> perKind = new LinkedHashMap<String, int[]>(); // kind -> with, without, tasks
		int notGraded = 0, missing = 0;
		for (EvalRunner.Result r : noTools) {
			EvalRunner.Result t = tools.get(r.id);
			if (t == null) {
				missing++; // e.g. the tools arm ran a narrower task prefix
				continue;
			}
			if (EvalRunner.notGraded(r) || EvalRunner.notGraded(t)) {
				notGraded++;
				continue;
			}
			int[] c = perKind.get(r.kind);
			if (c == null) {
				perKind.put(r.kind, c = new int[3]);
			}
			c[0] += t.passed() ? 1 : 0;
			c[1] += r.passed() ? 1 : 0;
			c[2]++;
		}
		StringBuilder out = new StringBuilder();
		out.append("### ").append(model).append(": with UnBBayes tools vs no tools (#1060)\n\n");
		out.append("| Kind | With tools | No tools | Difference |\n|---|---|---|---|\n");
		int with = 0, without = 0, tasks = 0;
		for (Map.Entry<String, int[]> e : perKind.entrySet()) {
			int[] c = e.getValue();
			out.append("| ").append(e.getKey()).append(" | ").append(c[0]).append(" / ").append(c[2]).append(" | ")
					.append(c[1]).append(" / ").append(c[2]).append(" | ").append(signed(c[0] - c[1])).append(" |\n");
			with += c[0];
			without += c[1];
			tasks += c[2];
		}
		out.append("| **all** | **").append(with).append(" / ").append(tasks).append("** | **").append(without)
				.append(" / ").append(tasks).append("** | **").append(signed(with - without)).append("** |\n\n");
		out.append("The no-tools arm gets the network as text and is graded on its answer only; the tools arm must also "
				+ "call the right tool and state no unsupported number. Other kinds need tools and are left out.\n");
		if (notGraded > 0) {
			out.append("\nLeft out of both columns: ").append(notGraded)
					.append(notGraded == 1 ? " task that was" : " tasks that were").append(" not graded in one arm or both (a provider error, see each arm's table).\n");
		}
		if (missing > 0) {
			out.append("\nLeft out of both columns: ").append(missing)
					.append(missing == 1 ? " task" : " tasks").append(" the no-tools arm ran and the tools arm did not.\n");
		}
		return out.toString();
	}

	private static String signed(int n) {
		return n > 0 ? "+" + n : String.valueOf(n);
	}

	/**
	 * Runs this arm on every task whose id starts with {@code prefix}, skipping the kinds it does not grade;
	 * waits, retries and the daily limit work as in the tools arm ({@link EvalRunner#runEach}).
	 */
	List<EvalRunner.Result> runAll(Iterable<JSONObject> tasks, String prefix) throws InterruptedException {
		return EvalRunner.runEach(tasks, prefix, this::run, task -> grades(task.getString("kind")),
				EvalRunner.PAUSE_SECONDS, Thread::sleep, " (no tools)", EvalRunner.DAILY_LIMIT_REACHED);
	}
}
