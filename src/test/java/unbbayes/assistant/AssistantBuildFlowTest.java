package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * The two ways a build fills in its tables (issue #1725, Rommel's decision of 2026-12-14, the
 * Product designer's spec on the issue).
 * <ul>
 * <li>A <b>build</b> request wants a working network: the model writes its own estimates,
 * marked {@code source "llm"} (#735), compiles and shows the result in the window, and only then
 * says what it guessed and offers changes. No "accept?" comes before the first working
 * network.</li>
 * <li>A <b>step-by-step</b> request, or any build with the panel's "Step by step" setting on,
 * keeps the ask-first flow of #919: one table at a time, with a suggestion.</li>
 * </ul>
 * The model is scripted ({@link FakeTransport}), so these tests check what the prompt asks for
 * and that the assistant carries a build turn through to a compiled, shown network; how well a
 * real model follows the prompt is measured by the evaluation tasks.
 */
public class AssistantBuildFlowTest {

	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private final FakeTransport model = new FakeTransport();
	private Assistant assistant;

	@Before
	public void setUp() {
		run("new_network", "{'name': 'Sprinkler'}");
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
	}

	private ActionResult run(String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(result.toString(), result.isOk());
		return result;
	}

	/** The system message the model sees now. */
	private String instructions() {
		return assistant.getMessages().get(0).getString("content");
	}

	/**
	 * The build paragraph tells the two kinds of request apart and gives each its flow: a build
	 * writes estimates with source llm and shows them before any question, in the four-part answer;
	 * a step-by-step request asks about one table at a time with a suggestion.
	 */
	@Test
	public void promptSeparatesBuildFromStepByStep() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt, prompt.contains("never ask before the first working network"));
		assertTrue(prompt, prompt.contains("source \"llm\", then call show_in_window with no evidence"));
		assertTrue(prompt, prompt.contains("\"What I filled in (my estimates, not data; change any of them):\""));
		assertTrue(prompt, prompt.contains("\"Try it:\""));
		assertTrue(prompt, prompt.contains("as the last line and the only question"));
		assertTrue(prompt, prompt.contains("Never ask the user to accept numbers in a build"));
		assertTrue(prompt, prompt.contains("If it is not clear, it is a build"));
		// the step-by-step flow (#919) is still there, one table at a time
		assertTrue(prompt, prompt.contains("ask about one table at a time"));
		assertTrue(prompt, prompt.contains("suggest_cpt"));
		// the old rule that made every build ask (#1725's cause) is gone
		assertFalse(prompt, prompt.contains("ask the user to accept them or give their own"));
		// rule 4 allows the build's own estimates, and only those
		assertTrue(prompt, prompt.contains("except in a build (rule 5), where you write your own estimates"));
	}

	/**
	 * A build answer keeps big tables short (#1877): for a table with more than 4 rows it gives
	 * the highest and lowest and points to the node for the rest.
	 */
	@Test
	public void promptCapsBigTablesInABuildAnswer() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt, prompt.contains("for a table with more than 4 rows, give the highest and lowest"));
		assertTrue(prompt, prompt.contains("\"open the node to see all N rows\""));
	}

	/** The "Step by step" setting makes every build ask, and the instructions follow the setting. */
	@Test
	public void stepByStepSettingMakesEveryBuildAsk() {
		String sentence = "The user turned on Step by step, so treat every build as a step-by-step request.";
		assertFalse(instructions().contains(sentence));
		assertTrue(Assistant.systemPrompt(Locale.ENGLISH, false, false, true).contains(sentence));

		assistant.setStepByStep(true);
		assertTrue(instructions(), instructions().contains(sentence));
		assistant.setStepByStep(false);
		assertFalse(instructions(), instructions().contains(sentence));
	}

	/**
	 * A build turn as the prompt asks for it: nodes and edges, then every table with source llm
	 * and show_in_window in one reply, then the answer. The window ends compiled with no default
	 * table left, every row is marked llm, and the answer's percentages count as known numbers
	 * (they are the tables', not invented).
	 */
	@Test
	public void aBuildTurnEndsCompiledWithEveryTableMarkedLlm() throws Exception {
		model.calls("First the nodes and the edge.", "add_node", "{'name': 'Rain', 'states': ['yes', 'no'], 'x': 200, 'y': 80}",
				"add_node", "{'name': 'WetGrass', 'states': ['yes', 'no'], 'x': 200, 'y': 230}", "add_edge",
				"{'from': 'Rain', 'to': 'WetGrass'}")
				.calls("Now my estimates for the tables, then the result.", "set_cpt",
						"{'node': 'Rain', 'probabilities': [0.2, 0.8], 'source': 'llm'}", "set_cpt",
						"{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.1, 0.9]}], 'source': 'llm'}",
						"show_in_window", "{}")
				.text("I built \"Sprinkler\" with 2 nodes and compiled it. The bars in the window are the beliefs "
						+ "with no evidence.\n\nWhat I filled in (my estimates, not data; change any of them):\n"
						+ "- Rain: 20% yes\n- WetGrass: 90% yes if Rain, 10% if not\n\n"
						+ "Try it: click Rain = yes and watch WetGrass move.\n\n"
						+ "Want me to change any of these numbers, add a node, or go through the tables step by step?");
		Assistant.Turn turn = assistant.ask("Build me a network for whether the grass is wet from rain.");

		assertTrue("compiled, in run mode", session.isCompiled());
		assertEquals(1, turn.getShown().size());
		JSONObject described = run("describe_network", "{}").getData();
		assertEquals("no table left uniform", 0, described.getJSONArray("defaultTables").length());
		JSONArray nodes = described.getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject provenance = nodes.getJSONObject(i).getJSONObject("provenance");
			assertEquals(nodes.getJSONObject(i).toString(), 1, provenance.length());
			assertTrue(nodes.getJSONObject(i).toString(), provenance.has("llm"));
		}
		assertTrue(turn.getUnsupportedNumbers().toString(), turn.getUnsupportedNumbers().isEmpty());
		String text = turn.getText();
		assertTrue("one question, the last line", text.trim().endsWith("?") && text.indexOf('?') == text.lastIndexOf('?'));
		assertFalse(text, text.toLowerCase(Locale.ROOT).contains("accept"));
	}
}
