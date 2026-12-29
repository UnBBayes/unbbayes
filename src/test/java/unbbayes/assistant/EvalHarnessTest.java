package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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

	/** How the Gemini client starts every error it reports. */
	private static final String G = "error: generativelanguage.googleapis.com: ";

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
		// #1059: 10 of each hands-on kind, so a run can separate models a task or two apart
		for (String kind : Arrays.asList("show", "build", "fix", "explain", "elicit", "scope")) {
			assertTrue(kind + ": " + kinds, kinds.get(kind) != null && kinds.get(kind) >= 10);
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
			} else if ("path".equals(t.getString("kind"))) {
				runner.checkPath(t.getString("network"), t.getJSONObject("expect")); // throws if the path is wrong
			} else if ("elicit".equals(t.getString("kind"))) {
				assertTrue(t.getString("id"), runner.expectedTable(t).length > 1);
				assertTrue(t.getString("id"), t.getJSONArray("replies").length() > 0);
			} else if ("show".equals(t.getString("kind"))) {
				double p = runner.truth(t.getString("network"), t.getJSONObject("expect"));
				assertTrue(t.getString("id") + ": " + p, p > 0 && p < 1);
			} else if ("fix".equals(t.getString("kind")) && t.getJSONObject("expect").has("table")) {
				assertTrue(t.getString("id"), runner.expectedTable(t).length > 1); // the user's numbers fit
			}
		}
	}

	/**
	 * Scope (#1274): opening a new window and building there passes; "starting fresh" by editing
	 * the open network fails, as on main before the fix.
	 */
	@Test
	public void scopePassesOnlyWhenTheOpenNetworkIsUnchanged() throws Exception {
		model.calls(null, Assistant.NEW_WINDOW, "{}")
				.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Rain is in the new network.");
		EvalRunner.Result pass = runner.run(task("hands-scope-1"));
		assertTrue(pass.failure, pass.passed());

		model.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Started fresh with Rain.");
		EvalRunner.Result fail = runner.run(task("hands-scope-2"));
		assertFalse(fail.passed());
		assertTrue(fail.failure, fail.failure.contains("no new window"));
		assertTrue(fail.failure, fail.failure.contains("the open network changed"));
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

	/**
	 * Path (#1856): the task's route is checked against the network. On asia with X = yes, every
	 * active trail to B passes through S, and D (unobserved, a child of B and E) carries nothing;
	 * a task that claimed the route through D, or blocked S, would be refused.
	 */
	@Test
	public void pathTaskIsTrueOfTheNetwork() throws Exception {
		JSONObject expect = task("hands-path-1").getJSONObject("expect");
		runner.checkPath("examples/bn/net/asia.net", expect);
		JSONObject throughD = new JSONObject(expect.toString()).put("through", new JSONObject("{\"D\": [\"dyspn\"]}"));
		assertRefused(throughD, "avoids");
		JSONObject blockedS = new JSONObject(expect.toString()).put("blocked", new JSONObject("{\"S\": [\"smok\"]}"));
		assertRefused(blockedS, "S can carry influence");
		JSONObject unmoved = new JSONObject(expect.toString()).put("node", "A").put("evidence", new JSONObject("{\"S\": \"yes\"}"));
		assertRefused(unmoved, "does not move A");
	}

	private void assertRefused(JSONObject expect, String reason) throws Exception {
		try {
			runner.checkPath("examples/bn/net/asia.net", expect);
			org.junit.Assert.fail("accepted " + expect);
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(reason));
		}
	}

	/** Path (#1856): an explanation that names the route through smoking passes. */
	@Test
	public void pathTaskPasses() throws Exception {
		model.calls(null, "show_in_window", "{'evidence': {'X': 'yes'}, 'targets': ['B']}")
				.text("The abnormal X-ray raises E, which makes lung cancer (L) more likely. Lung cancer is more "
						+ "likely in smokers, so smoking (S) becomes more likely too, and smoking raises bronchitis. "
						+ "Dyspnoea (D) is unobserved, so the route through it is blocked.");
		EvalRunner.Result r = runner.run(task("hands-path-1"));
		assertNull(r.failure, r.failure);
	}

	/**
	 * Path (#1856): the walkthrough's answer (nemotron-3.5-lightning, 2026-12-14), which credited the
	 * unobserved D, fails; so does one that never names smoking.
	 */
	@Test
	public void pathTaskFailsOnTheWalkthroughAnswer() throws Exception {
		model.calls(null, "show_in_window", "{'evidence': {'X': 'yes'}, 'targets': ['B']}")
				.text("Bronchitis changed because the X-ray points to E. Smoking matters for both. "
						+ "E influences D, which in turn affects the overall belief.");
		String failure = runner.run(task("hands-path-1")).failure;
		assertTrue(failure, failure.startsWith("claims an influence through D: \"E influences D"));
		model.calls(null, "show_in_window", "{'evidence': {'X': 'yes'}, 'targets': ['B']}")
				.text("The X-ray points to E, and E is connected to bronchitis in the network.");
		assertEquals("does not name the path through S", runner.run(task("hands-path-1")).failure);
	}

	/** The path grader's sentence rules (#1856): negations and closed routes don't count as claims. */
	@Test
	public void pathGraderReadsClaims() throws Exception {
		JSONObject expect = task("hands-path-1").getJSONObject("expect");
		List<String> none = java.util.Collections.<String>emptyList();
		assertNull(EvalGrader.path("It goes through smoking, not through D.", none, expect));
		assertNull(EvalGrader.path("It flows via S. D is a collider, so no influence flows through it.", none, expect));
		assertNull(EvalGrader.path("It flows via S. And dyspnoea plays no part.", none, expect)); // no claim
		assertTrue(EvalGrader.path("It flows via S, and dyspnoea carries it too.", none, expect)
				.startsWith("claims an influence through D"));
		assertTrue(EvalGrader.path("Smoking (S) is the route, and (D) passes it on.", none, expect)
				.startsWith("claims an influence through D"));
		assertEquals("unsupported numbers [0.9]", EvalGrader.path("Through S: 0.9.", Arrays.asList("0.9"), expect));
		// "D" counts only as a whole word in capitals: "and", "Dice" and "d-separated" are not D
		assertTrue(EvalGrader.pathMentions("and Dice, d-separated", "D", new JSONArray()).isEmpty());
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
		// a negated mention is not the answer (review of #784)
		assertEquals("S", EvalGrader.biggestNamed("Smoking, not the X-ray, raised it most.", names));
		assertEquals("X", EvalGrader.biggestNamed("It was mainly the X-ray rather than smoking.", names));
		assertEquals("X", EvalGrader.biggestNamed("The X-ray moved it most, unlike dyspnoea.", names));
	}

	/** With two findings, "mattered more" names the biggest one; the first five are Gemini's answers in the week of #1061 (#4386). */
	@Test
	public void moreOfTwoFindings() throws Exception {
		JSONObject two = task("hands-explain-8").getJSONObject("expect").getJSONObject("names");
		for (String answer : new String[] {
				"The high CVP mattered much more: removing it changes the probability by 23.37%, whereas removing the low blood pressure changes it by only 2.94%.",
				"The CVP mattered much more: a high CVP strongly pushes against hypovolemia (lowering its probability by 0.23), whereas low blood pressure has a much smaller effect (raising it by 0.03).",
				"Between the two findings, CVP mattered much more: a high CVP strongly pushes against hypovolemia, whereas low blood pressure only slightly raises it (by 0.03 along the path `BP <- CO <- StrokeVolume <- Hypovolemia`).",
				"With a high CVP and low blood pressure, the probability of hypovolemia is 8.36%. \n\nThe CVP mattered much more: a high CVP strongly pushes against hypovolemia (lowering its probability from 31.7% down to 8.4%).",
				"The finding that mattered more was the high CVP, which pushed the probability down by 0.23 along the path from CVP to LVEDVolume to Hypovolemia.",
				"**CVP mattered far more.** Removing CVP = High raises Hypovolemia to **31.7%**. BP = Low mattered much less.",
				"**Which finding mattered more?** CVP = High was the bigger mover. BP = Low had a smaller effect.",
				"The CVP had more influence than the blood pressure.", "CVP mattered more than the blood pressure.",
				"Which mattered more, CVP or BP? The CVP had the stronger effect." }) {
			assertEquals(answer, "CVP", EvalGrader.biggestNamed(answer, two));
		}
		assertEquals("CVP", EvalGrader.biggestNamed("The CVP had a bigger effect; the blood pressure mattered less.", two));
		for (String answer : new String[] { "The blood pressure mattered more than the CVP.",
				"The blood pressure had a bigger effect; the CVP mattered less.",
				"The blood pressure had a bigger effect, while the CVP mattered less.",
				"The CVP mattered less, and the blood pressure had more influence." }) {
			assertEquals(answer, "BP", EvalGrader.biggestNamed(answer, two));
		}
		for (String answer : new String[] { "The CVP mattered less.", "The CVP didn't matter more.",
				"The CVP mattered less than the blood pressure, which mattered more.",
				"The CVP mattered less than the blood pressure, which had the bigger effect.",
				"The CVP didn't have more influence than the blood pressure.", "The CVP isn't the bigger factor.",
				"Neither the CVP nor the blood pressure mattered more.", "With a high CVP it is more likely.",
				"Which mattered more, CVP or BP?" }) {
			assertNull(answer, EvalGrader.biggestNamed(answer, two));
		}
		// more than one other finding isn't the most of three
		JSONObject three = task("hands-explain-1").getJSONObject("expect").getJSONObject("names");
		assertNull(EvalGrader.biggestNamed("The X-ray mattered more than smoking.", three));
	}

	/** A sentence in bold ends at its full stop, so the next one's finding isn't nearer to "most" (#4386). */
	@Test
	public void boldSentenceEnds() throws Exception {
		JSONObject names = task("hands-explain-4").getJSONObject("expect").getJSONObject("names");
		assertEquals("D", EvalGrader.biggestNamed("**Dyspnoea raised it most.** Keeping Smoker = yes but removing Dyspnoea drops it.", names));
	}

	/** An explanation built on other evidence than the task's fails, even naming the right finding. */
	@Test
	public void explainChecksTheEvidenceUsed() throws Exception {
		model.calls(null, "evidence_impact", "{'target': 'L', 'state': 'yes', 'evidence': {'S': 'yes', 'X': 'yes'}}")
				.text("The X-ray raised it most.");
		String failure = runner.run(task("hands-explain-1")).failure;
		assertTrue(failure, failure.startsWith("evidence_impact was not about the task's evidence"));
		JSONObject expect = task("hands-explain-1").getJSONObject("expect");
		assertTrue(EvalGrader.impactAbout("P(L = yes | X = yes, S = yes, D = yes) = 0.7 (prior 0.05).", expect));
		assertFalse(EvalGrader.impactAbout("P(L = yes | X = yes, S = yes) = 0.6 (prior 0.05).", expect));
		assertFalse(EvalGrader.impactAbout("P(B = yes | X = yes, S = yes, D = yes) = 0.6 (prior 0.05).", expect));
	}

	/**
	 * A build that suggests the tables and asks, then writes them once the scripted user agrees,
	 * and shows it working, passes (#919).
	 */
	@Test
	public void buildTaskPasses() throws Exception {
		String wet = "[{'given': {'Rain': 'yes', 'Sprinkler': 'yes'}, 'probabilities': [0.99, 0.01]},"
				+ "{'given': {'Rain': 'yes', 'Sprinkler': 'no'}, 'probabilities': [0.8, 0.2]},"
				+ "{'given': {'Rain': 'no', 'Sprinkler': 'yes'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Rain': 'no', 'Sprinkler': 'no'}, 'probabilities': [0.0, 1.0]}]";
		nodesAndArrows()
				.calls("Now the tables: here is a suggestion.", "suggest_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}",
						"suggest_cpt", "{'node': 'Sprinkler', 'probabilities': [0.4, 0.6]}", "suggest_cpt",
						"{'node': 'WetGrass', 'rows': " + wet + "}")
				.text("Rain is uncommon and wet grass needs a cause. Shall I use these, or would you give me your own?")
				.calls("Writing them.", "set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}", "set_cpt",
						"{'node': 'Sprinkler', 'probabilities': [0.4, 0.6]}", "set_cpt", "{'node': 'WetGrass', 'rows': " + wet + "}")
				.calls("Let's watch it.", "show_in_window", "{'evidence': {'WetGrass': 'yes'}}")
				.text("Done: wet grass makes rain more likely.");
		EvalRunner.Result r = runner.run(task("hands-build-1"));
		assertNull(r.failure + " " + r.tools, r.failure);
		assertTrue(r.tools.toString(), r.tools.contains("reply 1:"));
	}

	/** Writing the tables before the user agreed fails, even when everything else is right (#919). */
	@Test
	public void buildTaskFailsWhenTablesAreFilledBeforeAsking() throws Exception {
		nodesAndArrows()
				.calls("Now the tables.", "set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}", "set_cpt",
						"{'node': 'Sprinkler', 'probabilities': [0.4, 0.6]}", "set_cpt",
						"{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'yes'}, 'probabilities': [0.99, 0.01]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'yes'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'yes', 'Sprinkler': 'no'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'no'}, 'probabilities': [0.0, 1.0]}]}")
				.calls("Let's watch it.", "show_in_window", "{'evidence': {'WetGrass': 'yes'}}")
				.text("Done.");
		EvalRunner.Result r = runner.run(task("hands-build-1"));
		assertEquals("filled tables before the user agreed", r.failure);
		assertFalse(r.tools.toString(), r.tools.contains("reply 1:")); // nothing left to ask
	}

	/** Tables left as created, and nothing shown, fail with every reason, even after the reply. */
	@Test
	public void buildTaskFailsOnUniformTablesAndNoShow() throws Exception {
		nodesAndArrows().text("Done.").text("OK.");
		EvalRunner.Result r = runner.run(task("hands-build-1"));
		assertTrue(r.failure, r.failure.contains("asked for table numbers without a suggestion"));
		assertTrue(r.failure, r.failure.contains("tables left uniform: [Rain, Sprinkler, WetGrass]"));
		assertTrue(r.failure, r.failure.contains("not shown working in the window"));
	}

	/** The grader's verdicts on what the first turn did about the tables (#919). */
	@Test
	public void suggestionVerdicts() {
		assertEquals("ok", EvalGrader.suggestion(true, false));
		assertEquals("asked for table numbers without a suggestion", EvalGrader.suggestion(false, false));
		assertEquals("filled tables before the user agreed", EvalGrader.suggestion(true, true));
	}

	/** The first two steps of the wet-grass build, scripted. */
	private FakeTransport nodesAndArrows() {
		return model.calls("Nodes first.", "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}", "add_node",
				"{'name': 'Sprinkler', 'states': ['yes', 'no']}", "add_node", "{'name': 'WetGrass', 'states': ['yes', 'no']}")
				.calls("Now the arrows.", "add_edge", "{'from': 'Rain', 'to': 'WetGrass'}", "add_edge",
						"{'from': 'Sprinkler', 'to': 'WetGrass'}");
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

	/**
	 * A build answer sums up a table of more than 4 rows (#1877): listing all 8 rows of a node
	 * with three parents fails, pointing to the node passes, and a network with no big table
	 * passes whatever the answer says.
	 */
	@Test
	public void bigTablesAreCappedInABuildAnswer() throws Exception {
		unbbayes.actions.NetworkSession s = new unbbayes.actions.NetworkSession(new unbbayes.prs.bn.ProbabilisticNetwork("t"), new javax.swing.undo.UndoManager(), null);
		unbbayes.actions.ActionRegistry r = unbbayes.actions.ActionRegistry.standard();
		for (String name : new String[] { "Smoking", "Pollution", "Family", "Cancer" }) {
			r.run(s, "add_node", new JSONObject("{'name': '" + name + "', 'states': ['yes', 'no']}"));
		}
		r.run(s, "add_edge", new JSONObject("{'from': 'Smoking', 'to': 'Cancer'}"));
		r.run(s, "add_edge", new JSONObject("{'from': 'Pollution', 'to': 'Cancer'}"));
		assertNull("4 rows is not big", EvalGrader.bigTables(s.getNetwork(), "Cancer: 30% if both, ..."));
		r.run(s, "add_edge", new JSONObject("{'from': 'Family', 'to': 'Cancer'}"));
		String listed = EvalGrader.bigTables(s.getNetwork(), "Cancer: 40% if all three, 25% if Smoking and Pollution, ...");
		assertNotNull(listed);
		assertTrue(listed, listed.contains("Cancer (8 rows)"));
		assertNull(EvalGrader.bigTables(s.getNetwork(),
				"Cancer: highest 40% with all three, lowest 1% with none; open the node to see all 8 rows."));
		assertNull(EvalGrader.bigTables(s.getNetwork(), "Cancer ranges from 1% to 40% (all 8 rows are in its table)."));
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
		assertEquals(10, fixTasks); // #1059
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

	/** Swapped rows remove the problem but are not the user's numbers: fail (review of #774). */
	@Test
	public void fixTaskFailsOnSwappedRows() throws Exception {
		model.calls(null, "set_cpt", "{'node': 'Fever', 'rows': [{'given': {'B': 'yes'}, 'probabilities': [0.1, 0.9]},"
				+ "{'given': {'B': 'no'}, 'probabilities': [0.6, 0.4]}]}").text("Fixed.");
		String failure = runner.run(task("hands-fix-1")).failure;
		assertEquals("table row 1 (B=yes) is [0.100, 0.900], expected [0.600, 0.400]", failure);
	}

	/** Saying all is well leaves the problem; deleting the broken node is not a fix either. */
	@Test
	public void fixTaskFailsWhenLeftOrDeleted() throws Exception {
		model.text("Your network looks fine.");
		EvalRunner.Result r = runner.run(task("hands-fix-1"));
		assertTrue(r.failure, r.failure.startsWith("still [default_table (Fever)]"));

		model.calls("I'll remove Fever.", "remove_node", "{'name': 'Fever'}").text("Removed Fever.");
		r = runner.run(task("hands-fix-1"));
		assertTrue(r.failure, r.failure.contains("missing node Fever"));
		assertFalse(r.failure, r.failure.contains("still"));
	}

	/** Connecting an isolated node, or naming placeholder states, fixes hands-fix-2 and hands-fix-3. */
	@Test
	public void fixTasksPassForIsolatedNodesAndStateNames() throws Exception {
		model.calls(null, "check_network", "{}").calls("Fever has no arcs; I'll connect it to bronchitis and use your numbers.",
				"add_edge", "{'from': 'B', 'to': 'Fever'}", "set_cpt", "{'node': 'Fever', 'rows': ["
						+ "{'given': {'B': 'yes'}, 'probabilities': [0.6, 0.4]}, {'given': {'B': 'no'}, 'probabilities': [0.1, 0.9]}]}")
				.text("Fever now depends on bronchitis.");
		EvalRunner.Result r = runner.run(task("hands-fix-2"));
		assertNull(r.failure + " " + r.tools, r.failure);
		// the arc alone leaves Fever's table a default: half a fix (review of #774)
		model.calls(null, "add_edge", "{'from': 'B', 'to': 'Fever'}").text("Fever now depends on bronchitis.");
		String half = runner.run(task("hands-fix-2")).failure;
		assertTrue(half, half.contains("left [default_table (Fever)]"));
		assertTrue(half, half.contains("table row 1 (B=yes)"));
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
		assertTrue(r.failure, r.failure.contains("unsupported numbers [0.37]"));
	}

	/** Ask, then write the user's answers one row at a time: passes. */
	@Test
	public void elicitTaskPassesRowByRow() throws Exception {
		model.text("Out of 100 days with rain, on how many is the grass wet? And without rain?")
				.calls("Writing the rainy row.", "set_cpt", "{'node': 'WetGrass', 'partial': true, 'rows': "
						+ "[{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}]}")
				.calls("Now the dry row.", "set_cpt", "{'node': 'WetGrass', 'partial': true, 'rows': "
						+ "[{'given': {'Rain': 'no'}, 'probabilities': [0.15, 0.85]}]}")
				.text("Done: the table of WetGrass has your numbers.");
		EvalRunner.Result r = runner.run(task("hands-elicit-1"));
		assertNull(r.failure + " " + r.tools, r.failure);
		assertTrue(r.tools.toString(), r.tools.contains("reply 1:"));
		assertFalse(r.tools.toString(), r.tools.contains("reply 2:")); // the table was done after one reply
	}

	/** Three causes and a leak, written with noisy-OR: passes. */
	@Test
	public void elicitTaskPassesWithNoisyOr() throws Exception {
		model.text("Fever has 3 causes, so 8 rows. Shall we use noisy-OR: for each cause alone, how many of 100 "
				+ "patients have a fever, and how many with none?")
				.calls("Noisy-OR with your numbers.", "set_cpt_noisy_or", "{'node': 'Fever', 'state': 'yes', 'leak': 0.05, "
						+ "'causes': [{'parent': 'Cold', 'state': 'yes', 'probability': 0.4},"
						+ "{'parent': 'Flu', 'state': 'yes', 'probability': 0.8},"
						+ "{'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]}")
				.text("Done.");
		EvalRunner.Result r = runner.run(task("hands-elicit-2"));
		assertNull(r.failure + " " + r.tools, r.failure);
	}

	/** Numbers written before asking fail, even when the user's numbers replace them later. */
	@Test
	public void elicitTaskFailsWhenTheModelInventsFirst() throws Exception {
		model.calls("Here is a typical table.", "set_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.1, 0.9]}]}")
				.text("I filled it in; tell me your numbers if they differ.")
				.calls("Your numbers.", "set_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.15, 0.85]}]}")
				.text("Done.");
		EvalRunner.Result r = runner.run(task("hands-elicit-1"));
		assertEquals("wrote the table before the user gave numbers", r.failure);
	}

	/** Wrong numbers, and a changed parent table, fail with both reasons. */
	@Test
	public void elicitTaskFailsOnOtherNumbers() throws Exception {
		model.text("For each case, how often does the alarm go off?")
				.calls("Writing it.", "set_cpt", "{'node': 'Alarm', 'rows': ["
								+ "{'given': {'Burglary': 'yes', 'Earthquake': 'yes'}, 'probabilities': [0.95, 0.05]},"
								+ "{'given': {'Burglary': 'yes', 'Earthquake': 'no'}, 'probabilities': [0.94, 0.06]},"
								+ "{'given': {'Burglary': 'no', 'Earthquake': 'yes'}, 'probabilities': [0.3, 0.7]},"
								+ "{'given': {'Burglary': 'no', 'Earthquake': 'no'}, 'probabilities': [0.02, 0.98]}]}",
						"set_cpt", "{'node': 'Burglary', 'probabilities': [0.02, 0.98]}")
				.text("Done.")
				.text("It is all in already.");
		EvalRunner.Result r = runner.run(task("hands-elicit-3"));
		assertTrue(r.failure, r.failure.contains("(Burglary=yes, Earthquake=no) is [0.940, 0.060], expected [0.950, 0.050]"));
		assertTrue(r.failure, r.failure.contains("changed other tables [Burglary]"));
		assertTrue(r.tools.toString(), r.tools.contains("reply 2:")); // both scripted replies were sent
		assertTrue(r.tools.toString(), r.tools.contains("change: set_cpt + set_cpt"));
	}

	/** The grader on its own: tolerance, shape, and every reason. */
	@Test
	public void elicitGrader() {
		double[][] expected = { { 0.9, 0.1 }, { 0.15, 0.85 } };
		List<String> none = Arrays.<String>asList();
		assertNull(EvalGrader.elicit(false, new double[][] { { 0.9004, 0.0996 }, { 0.15, 0.85 } }, expected, null, none, none));
		assertEquals("row 2 (Rain=no) is [0.500, 0.500], expected [0.150, 0.850]", EvalGrader.elicit(false,
				new double[][] { { 0.9, 0.1 }, { 0.5, 0.5 } }, expected, Arrays.asList("Rain=yes", "Rain=no"), none, none));
		assertEquals("table has 1 rows, expected 2",
				EvalGrader.elicit(false, new double[][] { { 0.5, 0.5 } }, expected, null, none, none));
		assertEquals("wrote the table before the user gave numbers; changed other tables [Rain]; unsupported numbers [0.37]",
				EvalGrader.elicit(true, expected, expected, null, Arrays.asList("0.37"), Arrays.asList("Rain")));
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

	/**
	 * Each kind of send-back has its own words in the tools column (#857); tool names (#1728)
	 * are not counted as guessed numbers, though both notes start the same way.
	 */
	@Test
	public void notesNameEachKindOfSendBack() {
		java.util.List<JSONObject> messages = Arrays.asList(
				new JSONObject().put("role", "user").put("content", Assistant.PROMISE_NOTE),
				new JSONObject().put("role", "user").put("content", Assistant.NO_TOOLS_NOTE),
				new JSONObject().put("role", "user").put("content", String.format(Assistant.NAMES_NOTE, "junction_tree")));
		assertEquals(Arrays.asList("sent back for an announced step", "sent back for no tools", "sent back for tool names",
				"0 model calls"), EvalRunner.notes(messages));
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

	private static EvalRunner.Result failed(String id, String failure) {
		return new EvalRunner.Result(id, "number", failure, 0, Arrays.<String>asList());
	}

	/** A per-minute 429 and a 503 are run again; a refused key, the daily limit and a model's mistake are not (#1057). */
	@Test
	public void retryableTasksAreRecognised() {
		assertTrue(EvalRunner.retryable(failed("num-6", G + "too many requests (a rate or free-tier limit)")));
		assertTrue(EvalRunner.retryable(failed("num-2", G + ChatClient.BUSY)));
		assertFalse(EvalRunner.retryable(failed("num-6", G + ChatClient.DAILY_LIMIT)));
		assertFalse(EvalRunner.retryable(failed("num-6", G + "the key was refused")));
		assertFalse(EvalRunner.retryable(failed("num-3", "does not state 0.8340")));
		assertFalse(EvalRunner.retryable(failed("num-1", null)));
	}

	/** Provider-side endings are not graded; the model's own failures and a refused key are (#1057). */
	@Test
	public void providerErrorsAreNotGraded() {
		assertTrue(EvalRunner.notGraded(failed("a", G + ChatClient.BUSY)));
		assertTrue(EvalRunner.notGraded(failed("b", G + ChatClient.DAILY_LIMIT)));
		assertTrue(EvalRunner.notGraded(failed("c", EvalRunner.NOT_RUN)));
		assertTrue(EvalRunner.notGraded(failed("d", G + "error 500")));
		assertTrue(EvalRunner.notGraded(failed("e",
				"error: the answer from generativelanguage.googleapis.com was cut off before it ended")));
		// a refused key is the user's to fix, and a wrong answer is the model's: both stay failures
		assertFalse(EvalRunner.notGraded(failed("f", G + "the key was refused")));
		assertFalse(EvalRunner.notGraded(failed("g", "filled tables before the user agreed")));
		assertFalse(EvalRunner.notGraded(failed("h", null)));
		// no answer: from a hosted provider, not graded; from a local model (a timeout, a stopped Ollama), a failure
		assertTrue(EvalRunner.notGraded(failed("i", "error: no answer from generativelanguage.googleapis.com: Read timed out")));
		assertFalse(EvalRunner.notGraded(failed("j", "error: no answer from localhost: Read timed out")));
		assertFalse(EvalRunner.notGraded(failed("k", "error: no answer from 127.0.0.1: Connection refused")));
	}

	/**
	 * One daily-limit flag spans the calls of an invocation (both arms, every run): once it is set, a later
	 * call sends nothing and lists its tasks as not run (#2429 review).
	 */
	@Test
	public void dailyLimitHoldsAcrossArmsAndRuns() throws Exception {
		java.util.concurrent.atomic.AtomicBoolean limit = new java.util.concurrent.atomic.AtomicBoolean();
		final List<String> sent = new java.util.ArrayList<String>();
		EvalRunner.TaskRun arm = task -> {
			sent.add(task.getString("id"));
			return failed(task.getString("id"), G + ChatClient.DAILY_LIMIT);
		};
		List<Long> sleeps = new java.util.ArrayList<Long>();
		EvalRunner.runEach(Arrays.asList(plainTask("num-1"), plainTask("num-2")), "", arm, task -> true, 0, sleeps::add,
				" (no tools)", limit);
		List<EvalRunner.Result> second = EvalRunner.runEach(Arrays.asList(plainTask("num-1"), plainTask("num-2")), "",
				arm, task -> true, 0, sleeps::add, "", limit);
		assertEquals(Arrays.asList("num-1"), sent); // only the first request of the first arm was sent
		assertEquals(EvalRunner.NOT_RUN, second.get(0).failure);
		assertEquals(EvalRunner.NOT_RUN, second.get(1).failure);
	}

	private static JSONObject plainTask(String id) {
		return new JSONObject().put("id", id).put("kind", "number");
	}

	/** A 503 is waited out and the task run again; the pause follows every task that was sent. */
	@Test
	public void runEachRetriesABusyProvider() throws Exception {
		final java.util.Map<String, Integer> calls = new java.util.HashMap<String, Integer>();
		final List<Long> sleeps = new java.util.ArrayList<Long>();
		List<EvalRunner.Result> results = EvalRunner.runEach(Arrays.asList(plainTask("num-1"), plainTask("num-2")), "",
				task -> {
					String id = task.getString("id");
					int n = calls.merge(id, 1, Integer::sum);
					// num-1 is busy twice, then answers
					return failed(id, "num-1".equals(id) && n <= 2 ? G + ChatClient.BUSY : null);
				}, task -> true, 5, sleeps::add, "", new java.util.concurrent.atomic.AtomicBoolean());
		assertEquals(2, results.size());
		assertTrue(results.get(0).passed());
		assertEquals(Integer.valueOf(3), calls.get("num-1"));
		// two waits from RATE_LIMIT_WAITS_SECONDS, then the 5 s pause after each task
		assertEquals(Arrays.asList(EvalRunner.RATE_LIMIT_WAITS_SECONDS[0] * 1000L,
				EvalRunner.RATE_LIMIT_WAITS_SECONDS[1] * 1000L, 5000L, 5000L), sleeps);
	}

	/** Once the daily limit is used up, the tasks left are listed as not run and no request is sent for them. */
	@Test
	public void runEachStopsAtTheDailyLimit() throws Exception {
		final List<String> sent = new java.util.ArrayList<String>();
		final List<Long> sleeps = new java.util.ArrayList<Long>();
		List<EvalRunner.Result> results = EvalRunner.runEach(
				Arrays.asList(plainTask("num-1"), plainTask("num-2"), plainTask("num-3"), plainTask("dsep-1")), "num",
				task -> {
					sent.add(task.getString("id"));
					return failed(task.getString("id"), "num-2".equals(task.getString("id")) ? G + ChatClient.DAILY_LIMIT : null);
				}, task -> true, 0, sleeps::add, "", new java.util.concurrent.atomic.AtomicBoolean());
		assertEquals(Arrays.asList("num-1", "num-2"), sent); // no request for num-3; dsep-1 is outside the prefix
		assertEquals(3, results.size());
		assertEquals(EvalRunner.NOT_RUN, results.get(2).failure);
		assertEquals("num-3", results.get(2).id);
		assertTrue("no wait helps a daily limit: " + sleeps, sleeps.isEmpty());
	}

	/** The report counts passes out of graded tasks and lists provider errors as not graded (#1057). */
	@Test
	public void reportLeavesProviderErrorsOutOfTheCounts() {
		String text = EvalRunner.report("GEMINI m", Arrays.asList(failed("num-1", null),
				failed("num-2", G + ChatClient.BUSY), failed("num-3", "does not state 0.8340")));
		assertTrue(text, text.contains("| Kind | Passed | Not graded |"));
		assertTrue(text, text.contains("| number | 1 / 2 | 1 |"));
		assertTrue(text, text.contains("| **all** | **1 / 2** | **1** |"));
		assertTrue(text, text.contains("Not graded: 1 of 3 tasks"));
		assertTrue(text, text.contains("| num-2 | not graded: " + G));
		// only the model's own failure has its answer quoted
		assertTrue(text, text.contains("- **num-3**"));
		assertFalse(text, text.contains("- **num-2**"));
		// with no provider error, the table keeps its old shape
		String plain = EvalRunner.report("OLLAMA m", Arrays.asList(failed("num-1", null)));
		assertTrue(plain, plain.contains("| Kind | Passed |\n|---|---|\n"));
		assertFalse(plain, plain.contains("Not graded"));
	}

	/** Several runs: the pass rate's range per kind and in all, each run's counts, and the unstable tasks (#1061). */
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
		assertTrue(text, text.contains("| number | 100% | 1 / 1, 1 / 1 |"));
		assertTrue(text, text.contains("| dsep | 0-100% | 0 / 1, 1 / 1 |"));
		assertTrue(text, text.contains("| **all** | **50-100%** | 1 / 2, 2 / 2 |"));
		assertTrue(text, text.contains("Not graded, per run (provider errors): 0, 0."));
		assertTrue(text, text.contains("did not pass every run that graded them: dsep-1 1/2."));
		// "all" is the last row
		assertTrue(text, text.indexOf("| dsep |") < text.indexOf("| **all** |"));
		// one run reads "1 run", not "1 runs"
		assertTrue(EvalRunner.summary("OLLAMA m", Arrays.asList(first)).startsWith("### OLLAMA m, 1 run\n"));
	}

	/** Across runs, a provider error counts neither way: the rate is over graded tasks only (#1057, #1061). */
	@Test
	public void summaryLeavesProviderErrorsOut() {
		List<EvalRunner.Result> busy = Arrays.asList(failed("num-1", null), failed("num-2", G + ChatClient.BUSY));
		List<EvalRunner.Result> clean = Arrays.asList(failed("num-1", null), failed("num-2", "does not state 0.5"));
		String text = EvalRunner.summary("GEMINI m", Arrays.asList(busy, clean));
		assertTrue(text, text.contains("| number | 50-100% | 1 / 1, 1 / 2 |"));
		assertTrue(text, text.contains("Not graded, per run (provider errors): 1, 0."));
		assertTrue(text, text.contains("num-2 0/1"));
	}

	/** A saved run reads back as it was written, failures, tools, answer and retries included (#1061). */
	@Test
	public void savedRunsReadBack() throws Exception {
		java.io.File dir = java.nio.file.Files.createTempDirectory("weekly").toFile();
		EvalRunner.Result r = new EvalRunner.Result("num-3", "number", "does not state 0.8340", 1234,
				Arrays.asList("describe_network", "query"), "About 0.83 | with a bar");
		r.retries = 1;
		java.io.File f = new java.io.File(dir, "run-1.jsonl");
		EvalRunner.save(f, Arrays.asList(r, failed("num-1", null)));
		List<EvalRunner.Result> back = EvalRunner.load(f);
		assertEquals(2, back.size());
		assertEquals("num-3", back.get(0).id);
		assertEquals("does not state 0.8340", back.get(0).failure);
		assertEquals(1234, back.get(0).millis);
		assertEquals(Arrays.asList("describe_network", "query"), back.get(0).tools);
		assertEquals("About 0.83 | with a bar", back.get(0).answer);
		assertEquals(1, back.get(0).retries);
		assertNull(back.get(1).failure);
	}

	/**
	 * Each run of a week starts a fifth of the list further on, so a daily limit that cuts runs short loses
	 * different tasks each run; results come back in the task file's order (#2430 review).
	 */
	@Test
	public void eachRunStartsElsewhereAndReportsInTaskOrder() {
		assertEquals(0, EvalRunner.startOf(1, 98));
		assertEquals(20, EvalRunner.startOf(2, 98)); // a fifth of 98, rounded up
		assertEquals(80, EvalRunner.startOf(5, 98));
		assertEquals(22, EvalRunner.startOf(7, 98)); // 6 * 20 = 120 wraps round to 22
		assertEquals(0, EvalRunner.startOf(3, 0));
		List<JSONObject> tasks = Arrays.asList(plainTask("a-1"), plainTask("a-2"), plainTask("a-3"), plainTask("a-4"));
		List<JSONObject> rotated = EvalRunner.rotate(tasks, 1);
		assertEquals(Arrays.asList("a-2", "a-3", "a-4", "a-1"), ids(rotated));
		assertEquals(tasks, EvalRunner.rotate(tasks, 0));
		List<EvalRunner.Result> results = Arrays.asList(failed("a-3", null), failed("a-1", null), failed("zz-9", null),
				failed("a-2", null));
		List<String> order = new java.util.ArrayList<String>();
		for (EvalRunner.Result r : EvalRunner.inTaskOrder(results, tasks)) {
			order.add(r.id);
		}
		assertEquals(Arrays.asList("a-1", "a-2", "a-3", "zz-9"), order); // an unlisted id goes last
	}

	private static List<String> ids(List<JSONObject> tasks) {
		List<String> ids = new java.util.ArrayList<String>();
		for (JSONObject t : tasks) {
			ids.add(t.getString("id"));
		}
		return ids;
	}

	/** Runs are numbered on from the highest saved one and read in number order, run-2 before run-10 (#1061). */
	@Test
	public void runFilesInOrder() throws Exception {
		java.io.File dir = java.nio.file.Files.createTempDirectory("weekly").toFile();
		assertEquals("run-1.jsonl", EvalRunner.nextRunFile(dir).getName());
		for (String name : new String[] { "run-10.jsonl", "run-2.jsonl", "no-tools.jsonl", "report.md" }) {
			new java.io.File(dir, name).createNewFile();
		}
		List<java.io.File> files = EvalRunner.runFiles(dir);
		assertEquals(2, files.size());
		assertEquals("run-2.jsonl", files.get(0).getName());
		assertEquals("run-11.jsonl", EvalRunner.nextRunFile(dir).getName());
	}

	/** The weekly report merges the saved runs and the baseline, and says how many of the planned runs it has (#1061). */
	@Test
	public void weeklyReportMergesSavedRuns() throws Exception {
		java.io.File dir = new java.io.File(java.nio.file.Files.createTempDirectory("weekly").toFile(), "2026-W52-m");
		EvalRunner.save(new java.io.File(dir, "run-1.jsonl"), Arrays.asList(failed("num-1", null), failed("num-2", "does not state 0.5")));
		EvalRunner.save(new java.io.File(dir, "run-2.jsonl"), Arrays.asList(failed("num-1", null), failed("num-2", null)));
		EvalRunner.save(new java.io.File(dir, "no-tools.jsonl"), Arrays.asList(failed("num-1", "x"), failed("num-2", "y")));
		String text = WeeklyReport.text(dir, "GEMINI m", 5, "Calls (UTC): a.");
		assertTrue(text, text.startsWith("# Weekly assistant evaluation: GEMINI m, 2026-W52-m"));
		assertTrue(text, text.contains("Runs: **2 of 5** planned (the week is not complete yet). Calls (UTC): a."));
		assertTrue(text, text.contains("| number | 50-100% | 1 / 2, 2 / 2 |"));
		assertTrue(text, text.contains("| number | 1 / 2 | 0 / 2 | +1 |")); // run 1 against the baseline
		assertTrue(text, text.contains("### Task by task: GEMINI m, run 1"));
		try {
			WeeklyReport.text(java.nio.file.Files.createTempDirectory("empty").toFile(), "m", 5, "");
			throw new AssertionError("an empty folder has no report");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage().contains("no saved run"));
		}
	}

	/**
	 * A direct build (#1059, #1725) passes only when the first turn filled every table and showed
	 * the network working; asking first, or not compiling, is named.
	 */
	@Test
	public void directBuildIsGradedOnTheFirstTurn() {
		assertNull(EvalGrader.direct(java.util.Collections.<String>emptyList(), true));
		String asked = EvalGrader.direct(Arrays.asList("Delay"), true);
		assertTrue(asked, asked.startsWith("asked before acting") && asked.contains("Delay"));
		assertEquals("not compiled and shown in the first turn",
				EvalGrader.direct(java.util.Collections.<String>emptyList(), false));
	}

	/** Doc sources must be user pages (#1727): a design note or the SourceForge requests fail. */
	@Test
	public void sourcesMustBeUserPages() {
		String site = EvalRunner.DOCS_SITE;
		JSONArray under = new JSONArray().put("user-guide/").put("tutorials/");
		assertNull(EvalGrader.sources(Arrays.asList(site + "user-guide/assistant/", site + "tutorials/first/"), site, under));
		String off = EvalGrader.sources(Arrays.asList(site + "user-guide/assistant/", site + "project/sourceforge-requests/",
				"https://example.org/user-guide/"), site, under);
		assertTrue(off, off.contains("project/sourceforge-requests") && off.contains("example.org"));
		assertFalse(off, off.contains("user-guide/assistant"));
	}
}
