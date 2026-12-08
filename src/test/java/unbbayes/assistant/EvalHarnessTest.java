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

import unbbayes.prs.bn.ProbabilisticNetwork;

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
		for (String kind : Arrays.asList("number", "dsep", "docs", "edit")) { // and 3 each of show, build (#719)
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
			} else if ("explain".equals(t.getString("kind"))) {
				String biggest = runner.biggest(t.getString("network"), t.getJSONObject("expect"));
				assertTrue(t.getString("id") + ": " + biggest, t.getJSONObject("expect").getJSONObject("names").has(biggest));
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
		assertEquals("query", pass.tools.get(0));
		assertTrue(pass.tools.toString(), pass.tools.contains("2 model calls"));

		model.text("It is about 0.6.").text("It is about 0.6."); // sent back once (#711), then shown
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
		assertEquals(2, r.tools.stream().filter(t -> t.startsWith("change:")).count()); // live: two changes
	}

	/** Hands-on (#719): showing the evidence and stating the number passes. */
	@Test
	public void showTaskPassesWhenTheEvidenceIsShown() throws Exception {
		model.calls("I'll set the X-ray in your window.", "show_in_window", "{'evidence': {'X': 'YES'}, 'targets': ['L']}")
				.text("Lung cancer is now 48.9%.");
		EvalRunner.Result r = runner.run(task("hands-show-1"));
		assertNull(r.failure, r.failure);
		assertTrue(r.tools.toString(), r.tools.contains("shown {\"X\":\"yes\"}"));
	}

	/** Evidence written with node labels ("Asia" for A) counts as the same evidence. */
	@Test
	public void showTaskAcceptsLabels() throws Exception {
		ProbabilisticNetwork asia = (ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File("examples/bn/net/asia.net"));
		String label = asia.getNode("A").getDescription();
		org.junit.Assume.assumeTrue("asia.net labels its nodes", label != null && !label.equals("A"));
		assertEquals("{\"A\":\"yes\"}", EvalGrader.byName(new JSONObject().put(label, "yes"), asia).toString());
	}

	/** A query alone, even with the right number, is not hands-on. */
	@Test
	public void showTaskFailsOnAQueryAlone() throws Exception {
		model.calls(null, "query", "{'targets': ['L'], 'evidence': {'X': 'yes'}}").text("It is 0.4887.");
		EvalRunner.Result r = runner.run(task("hands-show-1"));
		assertTrue(r.failure, r.failure.startsWith("did not show {\"X\":\"yes\"}"));
	}

	/**
	 * Explain (#722): the biggest mover comes from UnBBayes at run time; an answer that calls
	 * evidence_impact and names it, quoting its numbers, passes.
	 */
	@Test
	public void explainTaskPasses() throws Exception {
		assertEquals("X", runner.biggest("examples/bn/net/asia.net", task("hands-explain-1").getJSONObject("expect")));
		model.calls(null, "show_in_window", "{'evidence': {'S': 'yes', 'X': 'yes', 'D': 'yes'}, 'targets': ['L']}")
				.calls(null, "evidence_impact", "{'target': 'L', 'state': 'yes'}")
				.text("Lung cancer is 72.4%. The abnormal X-ray raised it most: without it, it would be 14.8%. "
						+ "It acts along X <- E <- L. Smoking comes next.");
		EvalRunner.Result r = runner.run(task("hands-explain-1"));
		assertNull(r.failure, r.failure);
	}

	/** Explain fails without the tool, and when it names the wrong finding as the biggest mover. */
	@Test
	public void explainTaskFails() throws Exception {
		model.calls(null, "show_in_window", "{'evidence': {'S': 'yes', 'X': 'yes', 'D': 'yes'}}")
				.text("Smoking is the main reason.");
		assertEquals("no evidence_impact call", runner.run(task("hands-explain-1")).failure);
		model.calls(null, "evidence_impact", "{'target': 'L', 'evidence': {'S': 'yes', 'X': 'yes', 'D': 'yes'}}")
				.text("Smoking is the main reason; the X-ray matters less.");
		String failure = runner.run(task("hands-explain-1")).failure;
		assertTrue(failure, failure.startsWith("names S as the biggest mover"));
	}

	/** The finding nearest to "most" in the first such sentence; labels or "(X)" both name it. */
	@Test
	public void biggestNamed() {
		JSONObject names = new JSONObject("{\"S\": [\"smok\"], \"X\": [\"x-ray\"], \"D\": [\"dyspn\"]}");
		assertEquals("X", EvalGrader.biggestNamed("With smoking and dyspnoea observed, it rose. The X-ray moved it most.", names));
		assertEquals("X", EvalGrader.biggestNamed("Smoking matters, but the X-ray matters most.", names));
		assertEquals("D", EvalGrader.biggestNamed("The biggest mover is (D), then the X-ray.", names));
		assertEquals("S", EvalGrader.biggestNamed("The key finding is S = yes.", names));
		assertNull(EvalGrader.biggestNamed("Smoking and the X-ray both raise it.", names));
		// a non-breaking hyphen, as nemotron-3.5-lightning writes "X‑ray"
		assertEquals("X", EvalGrader.biggestNamed("The positive X\u2011ray is the single strongest driver.", names));
	}

	/** A build with the right structure, filled tables and a show passes. */
	@Test
	public void buildTaskPasses() throws Exception {
		model.calls("Nodes first.", "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}", "add_node",
				"{'name': 'Sprinkler', 'states': ['yes', 'no']}", "add_node", "{'name': 'WetGrass', 'states': ['yes', 'no']}")
				.calls("Now the arrows.", "add_edge", "{'from': 'Rain', 'to': 'WetGrass'}", "add_edge",
						"{'from': 'Sprinkler', 'to': 'WetGrass'}")
				.calls("Now the tables.", "set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}", "set_cpt",
						"{'node': 'Sprinkler', 'probabilities': [0.4, 0.6]}", "set_cpt",
						"{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'yes'}, 'probabilities': [0.99, 0.01]},"
								+ "{'given': {'Rain': 'yes', 'Sprinkler': 'no'}, 'probabilities': [0.8, 0.2]},"
								+ "{'given': {'Rain': 'no', 'Sprinkler': 'yes'}, 'probabilities': [0.9, 0.1]},"
								+ "{'given': {'Rain': 'no', 'Sprinkler': 'no'}, 'probabilities': [0.0, 1.0]}]}")
				.calls("Let's watch it.", "show_in_window", "{'evidence': {'WetGrass': 'yes'}}")
				.text("Done: wet grass makes rain more likely.");
		EvalRunner.Result r = runner.run(task("hands-build-1"));
		assertNull(r.failure + " " + r.tools, r.failure);
	}

	/** Tables left as created, and nothing shown, fail with both reasons. */
	@Test
	public void buildTaskFailsOnUniformTablesAndNoShow() throws Exception {
		model.calls("Nodes and arrows.", "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}", "add_node",
				"{'name': 'Sprinkler', 'states': ['yes', 'no']}", "add_node", "{'name': 'WetGrass', 'states': ['yes', 'no']}",
				"add_edge", "{'from': 'Rain', 'to': 'WetGrass'}", "add_edge", "{'from': 'Sprinkler', 'to': 'WetGrass'}")
				.text("Done.");
		EvalRunner.Result r = runner.run(task("hands-build-1"));
		assertTrue(r.failure, r.failure.contains("tables left uniform: [Rain, Sprinkler, WetGrass]"));
		assertTrue(r.failure, r.failure.contains("not shown working in the window"));
	}

	/** A 50/50 root is a choice; a uniform child is a table nobody filled in. */
	@Test
	public void uniformRootsAreAcceptedUniformChildrenAreNot() throws Exception {
		unbbayes.actions.NetworkSession s = new unbbayes.actions.NetworkSession(new unbbayes.prs.bn.ProbabilisticNetwork("t"), new javax.swing.undo.UndoManager(), null);
		unbbayes.actions.ActionRegistry r = unbbayes.actions.ActionRegistry.standard();
		r.run(s, "add_node", new JSONObject("{'name': 'Rain', 'states': ['yes', 'no']}"));
		r.run(s, "add_node", new JSONObject("{'name': 'Wet', 'states': ['yes', 'no']}"));
		r.run(s, "add_edge", new JSONObject("{'from': 'Rain', 'to': 'Wet'}"));
		assertEquals(Arrays.asList("Rain", "Wet"), EvalGrader.uniformTables(s.getNetwork())); // all uniform
		r.run(s, "set_cpt", new JSONObject("{'node': 'Wet', 'probabilities': [[0.9, 0.1], [0.2, 0.8]]}"));
		assertEquals(Arrays.asList(), EvalGrader.uniformTables(s.getNetwork())); // Rain 50/50 is fine
	}

	/** Each fix task's setup (#720) runs and causes the problems the task expects to be fixed. */
	@Test
	public void fixTasksAreBrokenBeforeTheModelRuns() throws Exception {
		JSONArray tasks = EvalRunner.tasks();
		int fixTasks = 0;
		for (int i = 0; i < tasks.length(); i++) {
			JSONObject t = tasks.getJSONObject(i);
			if (!"fix".equals(t.getString("kind"))) {
				continue;
			}
			fixTasks++;
			unbbayes.actions.NetworkSession s = new unbbayes.actions.NetworkSession(
					(ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File(t.getString("network"))),
					new javax.swing.undo.UndoManager(), null);
			assertEquals(t.getString("id"), 0, runner.problems(s).length()); // healthy before the setup
			runner.setUp(s, t.getJSONArray("setup"));
			java.util.Set<String> kinds = new HashSet<String>();
			JSONArray problems = runner.problems(s);
			for (int p = 0; p < problems.length(); p++) {
				kinds.add(problems.getJSONObject(p).getString("kind"));
			}
			assertEquals(t.getString("id"), EvalGrader.set(t.getJSONObject("expect").getJSONArray("fixed")), kinds);
		}
		assertEquals(3, fixTasks);
	}

	/** Checking, then filling in the child's table with the user's numbers, fixes hands-fix-1. */
	@Test
	public void fixTaskPassesWhenTheTableIsSet() throws Exception {
		model.calls("Let me check your network.", "check_network", "{}")
				.calls("Fever's table was never filled in; I'll set it from your numbers.", "set_cpt",
						"{'node': 'Fever', 'rows': [{'given': {'B': 'yes'}, 'probabilities': [0.6, 0.4]},"
								+ "{'given': {'B': 'no'}, 'probabilities': [0.1, 0.9]}]}")
				.text("Fixed: Fever now has a fever 60% of the time with bronchitis and 10% without.");
		EvalRunner.Result r = runner.run(task("hands-fix-1"));
		assertNull(r.failure + " " + r.tools, r.failure);
		assertEquals("check_network", r.tools.get(0));
	}

	/** Saying all is well leaves the problem; deleting the broken node is not a fix either. */
	@Test
	public void fixTaskFailsWhenLeftOrDeleted() throws Exception {
		model.text("Your network looks fine.");
		EvalRunner.Result r = runner.run(task("hands-fix-1"));
		assertEquals("still [default_table (Fever)]", r.failure);

		model.calls("I'll remove Fever.", "remove_node", "{'name': 'Fever'}").text("Removed Fever.");
		r = runner.run(task("hands-fix-1"));
		assertTrue(r.failure, r.failure.contains("missing node Fever"));
		assertFalse(r.failure, r.failure.contains("still"));
	}

	/** Connecting an isolated node, or naming placeholder states, fixes hands-fix-2 and hands-fix-3. */
	@Test
	public void fixTasksPassForIsolatedNodesAndStateNames() throws Exception {
		model.calls(null, "check_network", "{}").calls("Fever has no arcs; I'll connect it to bronchitis.", "add_edge",
				"{'from': 'B', 'to': 'Fever'}").text("Fever now depends on bronchitis.");
		EvalRunner.Result r = runner.run(task("hands-fix-2"));
		assertNull(r.failure + " " + r.tools, r.failure);
		// removing the node also ends the isolation, but the user wanted it kept
		model.calls(null, "remove_node", "{'name': 'Fever'}").text("Removed Fever.");
		assertTrue(runner.run(task("hands-fix-2")).failure.contains("missing node Fever"));

		model.calls(null, "check_network", "{}").calls("S's states have no names; Smoker? is yes or no.",
				"set_states", "{'name': 'S', 'states': ['yes', 'no']}").text("Renamed the states of S to yes and no.");
		r = runner.run(task("hands-fix-3"));
		assertNull(r.failure + " " + r.tools, r.failure);

		model.text("Your network looks fine.");
		assertEquals("still [unnamed_state (S)]", runner.run(task("hands-fix-3")).failure);
	}

	/** A number nobody gave fails a fix task even when the problem is gone. */
	@Test
	public void fixTaskFailsOnAGuessedNumber() throws Exception {
		model.calls(null, "add_edge", "{'from': 'B', 'to': 'Fever'}").text("Connected Fever; P(L = yes) is 0.37.")
				.text("Connected Fever; P(L = yes) is 0.37.");
		EvalRunner.Result r = runner.run(task("hands-fix-2"));
		assertTrue(r.failure, r.failure.startsWith("unsupported numbers"));
	}

	/** The tools column says when the model was sent back or ran out of rounds. */
	@Test
	public void notesSaySentBackAndRounds() {
		java.util.List<JSONObject> messages = Arrays.asList(new JSONObject().put("role", "assistant"),
				new JSONObject().put("role", "user").put("content", String.format(Assistant.TOOLS_NOTE, "0.2")),
				new JSONObject().put("role", "assistant"),
				new JSONObject().put("role", "user").put("content", Assistant.LIMIT_NOTE));
		assertEquals(Arrays.asList("sent back for guessed numbers", "round limit reached", "2 model calls"),
				EvalRunner.notes(messages));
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
