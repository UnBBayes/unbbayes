package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of the evaluation harness (issue #661) with scripted model replies, so CI checks the
 * grading and the runner without a real model.
 */
public class EvalHarnessTest {

	private final FakeTransport model = new FakeTransport();
	private final EvalRunner runner = new EvalRunner(AssistantSettings.of(Provider.OLLAMA, null), model, null);

	private static JSONObject task(String id) throws Exception {
		JSONArray tasks = EvalRunner.tasks();
		for (int i = 0; i < tasks.length(); i++) {
			if (tasks.getJSONObject(i).getString("id").equals(id)) {
				return tasks.getJSONObject(i);
			}
		}
		throw new AssertionError("no task " + id);
	}

	/** The task file parses, ids are unique, and every kind has at least 4 tasks. */
	@Test
	public void taskFileIsWellFormed() throws Exception {
		JSONArray tasks = EvalRunner.tasks();
		assertTrue(tasks.length() >= 20);
		java.util.Set<String> ids = new HashSet<String>();
		java.util.Map<String, Integer> kinds = new java.util.HashMap<String, Integer>();
		for (int i = 0; i < tasks.length(); i++) {
			JSONObject t = tasks.getJSONObject(i);
			assertTrue("duplicate id " + t.getString("id"), ids.add(t.getString("id")));
			assertTrue(t.has("question") && t.has("network") && t.has("expect"));
			Integer n = kinds.get(t.getString("kind"));
			kinds.put(t.getString("kind"), n == null ? 1 : n + 1);
		}
		for (String kind : Arrays.asList("number", "dsep", "docs", "edit")) {
			assertTrue(kind + ": " + kinds, kinds.get(kind) != null && kinds.get(kind) >= 4);
		}
	}

	/** Every expected value can be computed: the networks, nodes and states exist. */
	@Test
	public void expectedValuesAreComputable() throws Exception {
		JSONArray tasks = EvalRunner.tasks();
		for (int i = 0; i < tasks.length(); i++) {
			JSONObject t = tasks.getJSONObject(i);
			if ("number".equals(t.getString("kind"))) {
				double p = runner.truth(t.getString("network"), t.getJSONObject("expect"));
				assertTrue(t.getString("id") + ": " + p, p > 0 && p < 1);
			} else if ("dsep".equals(t.getString("kind"))) {
				runner.dSeparated(t.getString("network"), t.getJSONObject("expect"));
			}
		}
	}

	/** The known d-separation answers on asia, as a check on the task file. */
	@Test
	public void dsepTruthOnAsia() throws Exception {
		assertTrue(runner.dSeparated("examples/bn/net/asia.net", task("dsep-1").getJSONObject("expect")));
		assertFalse(runner.dSeparated("examples/bn/net/asia.net", task("dsep-2").getJSONObject("expect")));
		assertFalse(runner.dSeparated("examples/bn/net/asia.net", task("dsep-3").getJSONObject("expect")));
		assertTrue(runner.dSeparated("examples/bn/net/asia.net", task("dsep-4").getJSONObject("expect")));
	}

	@Test
	public void statesProbabilityAcceptsDecimalsAndPercents() {
		assertTrue(EvalGrader.statesProbability("P = 0.4887", 0.488711));
		assertTrue(EvalGrader.statesProbability("about 49%", 0.488711));
		assertTrue(EvalGrader.statesProbability("about 48.9 %", 0.488711));
		assertTrue(EvalGrader.statesProbability("0,49", 0.488711));
		assertFalse(EvalGrader.statesProbability("about 0.6", 0.488711));
		assertFalse(EvalGrader.statesProbability("no numbers", 0.488711));
	}

	@Test
	public void verdicts() {
		assertEquals(Boolean.TRUE, EvalGrader.verdict("A and S are independent."));
		assertEquals(Boolean.TRUE, EvalGrader.verdict("They are d-separated."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("They are not independent given E."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Given E they become dependent."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("They are not d-separated."));
		assertNull(EvalGrader.verdict("It depends on the network."));
		// a leading yes/no decides, even when the explanation later names the contrasting case (Haiku 5.5)
		assertEquals(Boolean.TRUE, EvalGrader.verdict("**Yes.** Given S they are independent. Without S they are dependent."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("No. Once E is observed, A and S become dependent."));
		// otherwise the first verdict word decides
		assertEquals(Boolean.TRUE, EvalGrader.verdict("Given S, L and B are independent; without S they are dependent."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("They are not independent: the path is open, so not d-separated."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Knowing E makes them dependent, though they were independent before."));
		// "yes" only counts at the start
		assertEquals(Boolean.FALSE, EvalGrader.verdict("They are dependent, yes."));
	}

	@Test
	public void sameSetsIgnoresOrderAndTextLists() {
		JSONObject expect = new JSONObject("{\"x\":[\"A\"],\"y\":[\"S\"],\"z\":[]}");
		assertTrue(EvalGrader.sameSets(new JSONObject("{\"x\":[\"S\"],\"y\":[\"A\"]}"), expect));
		assertTrue(EvalGrader.sameSets(new JSONObject("{\"x\":\"A\",\"y\":\"['S']\",\"z\":\"[]\"}"), expect));
		assertFalse(EvalGrader.sameSets(new JSONObject("{\"x\":[\"A\",\"S\"]}"), expect));
	}

	/** A model that queries and states the number passes; one that guesses fails. */
	@Test
	public void numberTaskPassesAndFails() throws Exception {
		model.calls(null, "query", "{'targets': ['L'], 'evidence': {'X': 'yes'}}")
				.text("With a positive X-ray, P(L = yes | X = yes) = 0.4887.");
		EvalRunner.Result pass = runner.run(task("num-1"));
		assertNull(pass.failure, pass.failure);
		assertEquals(Arrays.asList("query"), pass.tools);

		model.text("It is about 0.6.");
		EvalRunner.Result fail = runner.run(task("num-1"));
		assertTrue(fail.failure, fail.failure.startsWith("unsupported numbers"));
	}

	/** A d-separation answer with the right call and verdict passes; a wrong verdict fails. */
	@Test
	public void dsepTask() throws Exception {
		model.calls(null, "d_separated", "{'x': ['A'], 'y': ['S']}").text("A and S are independent.");
		assertNull(runner.run(task("dsep-1")).failure);
		model.calls(null, "d_separated", "{'x': ['A'], 'y': ['S']}").text("They are dependent.");
		assertTrue(runner.run(task("dsep-1")).failure.startsWith("verdict"));
	}

	/** An edit task applies the proposal and checks the network. */
	@Test
	public void editTask() throws Exception {
		model.calls("I'll add it.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'B', 'to': 'Fever'}").text("Added.");
		EvalRunner.Result r = runner.run(task("edit-1"));
		assertNull(r.failure, r.failure);

		model.calls("I'll add it.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		r = runner.run(task("edit-1"));
		assertTrue(r.failure, r.failure.contains("missing arc B->Fever"));
	}

	/** A model that adds the node, then proposes the edge after the user applies, passes too. */
	@Test
	public void editTaskAppliesFollowUpProposals() throws Exception {
		model.calls("First the node.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls("Now the edge.", "add_edge", "{'from': 'B', 'to': 'Fever'}").text("Done.");
		EvalRunner.Result r = runner.run(task("edit-1"));
		assertNull(r.failure, r.failure);
		assertEquals(2, r.tools.size());
	}

	/** Keys come from the environment first, then from the provider's line in the keys file. */
	@Test
	public void keysFromEnvironmentOrFile() throws Exception {
		java.io.File file = java.io.File.createTempFile("eval-keys", ".properties");
		try {
			java.nio.file.Files.write(file.toPath(), "gemini=g-123\nopenai = \n".getBytes("UTF-8"));
			assertEquals("env", EvalRunner.key(Provider.GEMINI, "env", file));
			assertEquals("g-123", EvalRunner.key(Provider.GEMINI, null, file));
			assertNull(EvalRunner.key(Provider.OPENAI, null, file));
			assertNull(EvalRunner.key(Provider.ANTHROPIC, "", file));
			assertNull(EvalRunner.key(Provider.GEMINI, null, new java.io.File(file.getPath() + ".missing")));
		} finally {
			file.delete();
		}
	}

	/** The report has the totals per kind and a row per task. */
	@Test
	public void report() {
		List<EvalRunner.Result> results = Arrays.asList(
				new EvalRunner.Result("num-1", "number", null, 2000, Arrays.asList("query")),
				new EvalRunner.Result("dsep-1", "dsep", "verdict false | x", 4000, Arrays.<String>asList()));
		String text = EvalRunner.report("OLLAMA m", results);
		assertTrue(text, text.contains("| number | 1 / 1 |"));
		assertTrue(text, text.contains("| **all** | **1 / 2** |"));
		assertTrue(text, text.contains("fail: verdict false \\| x"));
		assertTrue(text, text.contains("Median time per task: 3 s"));
	}

	/** Only a provider's 429 counts as rate limited, so only those tasks are run again. */
	@Test
	public void rateLimitedTasksAreRecognised() {
		assertTrue(EvalRunner.rateLimited(new EvalRunner.Result("num-6", "number",
				"error: generativelanguage.googleapis.com: too many requests (a rate or free-tier limit)", 0,
				Arrays.<String>asList())));
		assertFalse(EvalRunner.rateLimited(new EvalRunner.Result("num-6", "number",
				"error: generativelanguage.googleapis.com: the key was refused", 0, Arrays.<String>asList())));
		assertFalse(EvalRunner.rateLimited(new EvalRunner.Result("num-1", "number", null, 0, Arrays.<String>asList())));
	}

	/** Several runs: the range per kind and in all, and the tasks that did not pass every time. */
	@Test
	public void summaryOfSeveralRuns() {
		List<EvalRunner.Result> first = Arrays.asList(
				new EvalRunner.Result("num-1", "number", null, 1000, Arrays.<String>asList()),
				new EvalRunner.Result("dsep-1", "dsep", "verdict false", 1000, Arrays.<String>asList()));
		List<EvalRunner.Result> second = Arrays.asList(
				new EvalRunner.Result("num-1", "number", null, 1000, Arrays.<String>asList()),
				new EvalRunner.Result("dsep-1", "dsep", null, 1000, Arrays.<String>asList()));
		String text = EvalRunner.summary("OLLAMA m", Arrays.asList(first, second));
		assertTrue(text, text.contains("### OLLAMA m, 2 runs"));
		assertTrue(text, text.contains("| number | 1 / 1 |"));
		assertTrue(text, text.contains("| dsep | 0-1 / 1 |"));
		assertTrue(text, text.contains("| **all** | **1-2 / 2** |"));
		assertTrue(text, text.contains("did not pass every run: dsep-1 1/2."));
	}
}
