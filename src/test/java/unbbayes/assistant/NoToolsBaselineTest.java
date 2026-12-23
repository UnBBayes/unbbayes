package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * The no-tools baseline arm (#1060), with a scripted model: what it sends, which kinds it grades,
 * how it grades them, and the comparison table. No network access.
 */
public class NoToolsBaselineTest {

	private final FakeTransport model = new FakeTransport();
	private final AssistantSettings settings = AssistantSettings.of(Provider.OLLAMA, null);
	private final EvalRunner runner = new EvalRunner(settings, model, null);
	private final NoToolsBaseline baseline = new NoToolsBaseline(runner, settings, model);

	private static JSONObject task(String id) throws Exception {
		for (JSONObject t : EvalRunner.list(EvalRunner.tasks())) {
			if (t.getString("id").equals(id)) {
				return t;
			}
		}
		throw new AssertionError("no task " + id);
	}

	/** The request has no tools, and the system prompt carries the network file and says there are no tools. */
	@Test
	public void sendsTheNetworkAndNoTools() throws Exception {
		model.text("About 0.49.");
		baseline.run(task("num-1"));
		assertEquals(1, model.requests.size());
		JSONObject body = model.requests.get(0).json();
		assertFalse("no tool definitions: " + body.keySet(), body.has("tools") && body.getJSONArray("tools").length() > 0);
		assertTrue("streamed, so long reasoning doesn't hit the read limit", body.optBoolean("stream"));
		JSONArray messages = body.getJSONArray("messages");
		assertEquals(2, messages.length());
		String system = messages.getJSONObject(0).getString("content");
		assertTrue(system.contains("You have no tools"));
		assertTrue("the asia network's text: " + system.substring(0, 200), system.contains("node L"));
		assertEquals(task("num-1").getString("question"), messages.getJSONObject(1).getString("content"));
	}

	/** A number task passes when the answer states UnBBayes's probability, and fails otherwise. */
	@Test
	public void gradesNumbersOnTheAnswer() throws Exception {
		JSONObject t = task("num-1");
		double truth = runner.truth(t.getString("network"), t.getJSONObject("expect"));
		model.text(String.format(java.util.Locale.ROOT, "P(L = yes | X = yes) is about %.1f%%.", 100 * truth));
		EvalRunner.Result right = baseline.run(t);
		assertTrue(right.failure, right.passed());
		assertEquals(Collections.singletonList("no tools"), right.tools);

		model.text("I would guess 0.9.");
		EvalRunner.Result wrong = baseline.run(t);
		assertFalse(wrong.passed());
		assertTrue(wrong.failure, wrong.failure.startsWith("does not state"));
	}

	/** A dsep task is graded on the leading yes or no, with no d_separated call needed. */
	@Test
	public void gradesDsepVerdicts() throws Exception {
		JSONObject t = task("dsep-1");
		boolean truth = runner.dSeparated(t.getString("network"), t.getJSONObject("expect"));
		model.text((truth ? "Yes" : "No") + ", by the graph.");
		assertTrue(baseline.run(t).passed());
		model.text((truth ? "No" : "Yes") + ", by the graph.");
		assertEquals("verdict " + !truth + ", true answer " + truth, baseline.run(t).failure);
		model.text("Hard to say.");
		assertEquals("no clear verdict in the answer", baseline.run(t).failure);
	}

	/** An explain task passes when the answer names the finding UnBBayes says moved the target most. */
	@Test
	public void gradesExplainOnTheNamedFinding() throws Exception {
		JSONObject t = task("hands-explain-1");
		String biggest = runner.biggest(t.getString("network"), t.getJSONObject("expect"));
		String word = t.getJSONObject("expect").getJSONObject("names").getJSONArray(biggest).getString(0);
		model.text("The " + word + " finding moved it most.");
		EvalRunner.Result r = baseline.run(t);
		assertTrue(r.failure, r.passed());
	}

	/** Kinds that need tools are skipped (null), not failed, and nothing is sent for them. */
	@Test
	public void skipsKindsThatNeedTools() throws Exception {
		for (String kind : Arrays.asList("build", "edit", "show", "fix", "elicit", "scope", "docs")) {
			assertFalse(kind, NoToolsBaseline.grades(kind));
		}
		for (JSONObject t : EvalRunner.list(EvalRunner.tasks())) {
			if (!NoToolsBaseline.grades(t.getString("kind"))) {
				assertNull(t.getString("id"), baseline.run(t));
			}
		}
		assertTrue(model.requests.isEmpty());
	}

	/** A failure to reach the model counts as a failed task, as in the tools arm. */
	@Test
	public void unreachableModelFails() throws Exception {
		model.fail("connection refused");
		EvalRunner.Result r = baseline.run(task("num-2"));
		assertTrue(r.failure, r.failure.startsWith("error:"));
	}

	/** The comparison counts only the tasks both arms ran, per kind, with the signed difference. */
	@Test
	public void comparisonTable() {
		List<EvalRunner.Result> tools = new ArrayList<EvalRunner.Result>();
		tools.add(result("num-1", "number", true));
		tools.add(result("num-2", "number", true));
		tools.add(result("dsep-1", "dsep", false));
		tools.add(result("build-1", "build", true)); // no-tools arm does not grade it: left out
		List<EvalRunner.Result> none = new ArrayList<EvalRunner.Result>();
		none.add(result("num-1", "number", false));
		none.add(result("num-2", "number", true));
		none.add(result("dsep-1", "dsep", true));
		String table = NoToolsBaseline.comparison("OLLAMA m", tools, none);
		assertTrue(table, table.contains("| number | 2 / 2 | 1 / 2 | +1 |"));
		assertTrue(table, table.contains("| dsep | 0 / 1 | 1 / 1 | -1 |"));
		assertTrue(table, table.contains("| **all** | **2 / 3** | **2 / 3** | **0** |"));
		assertFalse(table, table.contains("build"));
	}

	/** The gradable task set is big enough to compare arms: at least 20 tasks across the three kinds. */
	@Test
	public void enoughGradableTasks() throws Exception {
		int n = 0;
		for (JSONObject t : EvalRunner.list(EvalRunner.tasks())) {
			n += NoToolsBaseline.grades(t.getString("kind")) ? 1 : 0;
		}
		assertTrue("gradable tasks: " + n, n >= 20);
	}

	/** A task with a provider error in either arm is left out of both columns, not scored against one (#1057). */
	@Test
	public void comparisonLeavesOutProviderErrors() {
		String busy = "error: generativelanguage.googleapis.com: " + ChatClient.BUSY;
		List<EvalRunner.Result> tools = new ArrayList<EvalRunner.Result>();
		tools.add(result("num-1", "number", true));
		tools.add(new EvalRunner.Result("num-2", "number", busy, 1, new ArrayList<String>()));
		tools.add(result("num-3", "number", true));
		List<EvalRunner.Result> none = new ArrayList<EvalRunner.Result>();
		none.add(result("num-1", "number", false));
		none.add(result("num-2", "number", true));
		none.add(new EvalRunner.Result("num-3", "number", EvalRunner.NOT_RUN, 0, new ArrayList<String>()));
		String table = NoToolsBaseline.comparison("GEMINI m", tools, none);
		assertTrue(table, table.contains("| number | 1 / 1 | 0 / 1 | +1 |"));
		assertTrue(table, table.contains("Left out of both columns: 2 tasks that were not graded"));
		assertFalse(table, table.contains("the tools arm did not"));
	}

	/** A task the tools arm did not run is left out with that reason, not as a provider error (#2429 review). */
	@Test
	public void comparisonNamesTasksMissingFromTheToolsArm() {
		List<EvalRunner.Result> tools = new ArrayList<EvalRunner.Result>();
		tools.add(result("num-1", "number", true));
		List<EvalRunner.Result> none = new ArrayList<EvalRunner.Result>();
		none.add(result("num-1", "number", true));
		none.add(result("dsep-1", "dsep", true));
		String table = NoToolsBaseline.comparison("OLLAMA m", tools, none);
		assertTrue(table, table.contains("Left out of both columns: 1 task the no-tools arm ran and the tools arm did not."));
		assertFalse(table, table.contains("provider error"));
	}

	private static EvalRunner.Result result(String id, String kind, boolean passed) {
		return new EvalRunner.Result(id, kind, passed ? null : "fail", 1, new ArrayList<String>());
	}
}
