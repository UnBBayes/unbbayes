package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Tests the {@link Assistant} loop (issue #488) with a scripted model and a real network: the
 * disease-test example, P(Disease = yes | Test = positive) = 0.009 / 0.0585 = 0.153846.
 */
public class AssistantTest {

	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private final FakeTransport model = new FakeTransport();
	private Assistant assistant;

	@Before
	public void setUp() {
		run("new_network", "{'name': 'DiseaseTest'}");
		run("add_node", "{'name': 'Disease', 'states': ['yes', 'no']}");
		run("add_node", "{'name': 'Test', 'states': ['positive', 'negative']}");
		run("add_edge", "{'from': 'Disease', 'to': 'Test'}");
		run("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99]}");
		run("set_cpt", "{'node': 'Test', 'rows': [{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
		session.getUndoManager().discardAllEdits();
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH);
	}

	private void run(String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(result.toString(), result.isOk());
	}

	/** The tool message answering {@code id} in the last request. */
	private JSONObject toolMessage(String id) {
		JSONArray messages = model.lastMessages();
		for (int i = 0; i < messages.length(); i++) {
			JSONObject m = messages.getJSONObject(i);
			if ("tool".equals(m.getString("role")) && id.equals(m.getString("tool_call_id"))) {
				return m;
			}
		}
		throw new AssertionError("no tool result for " + id + " in " + messages);
	}

	@Test
	public void offersReadAndEditToolsButNotFileOrHistoryOnes() {
		Set<String> names = Assistant.names(assistant.tools());
		assertTrue(names.containsAll(Assistant.READ_TOOLS));
		assertTrue(names.containsAll(Assistant.EDIT_TOOLS));
		for (String hidden : new String[] { "new_network", "open_network", "save_network", "undo", "redo", "batch",
				"set_evidence", "clear_evidence", "compile", Assistant.SEARCH_DOCS }) {
			assertFalse(hidden, names.contains(hidden));
		}
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs", model), Locale.ENGLISH);
		assertTrue(Assistant.names(withDocs.tools()).contains(Assistant.SEARCH_DOCS));
	}

	@Test
	public void answersFromAQueryResult() throws Exception {
		model.calls(null, "query", "{'targets': ['Disease'], 'evidence': {'Test': 'positive'}}")
				.text("P(Disease = yes | Test = positive) is about 0.1538 (15.4%).");
		Assistant.Turn turn = assistant.ask("If the test is positive, how likely is the disease?");

		assertEquals("P(Disease = yes | Test = positive) is about 0.1538 (15.4%).", turn.getText());
		assertNull(turn.getProposal());
		assertEquals(Collections.emptyList(), turn.getUnsupportedNumbers());
		assertEquals(1, turn.getSteps().size());
		assertEquals("query", turn.getSteps().get(0).getTool());
		assertTrue(turn.getSteps().get(0).isOk());
		// the model saw the real posterior
		JSONObject result = new JSONObject(toolMessage("call_0_1").getString("content"));
		double yes = result.getJSONObject("data").getJSONArray("posteriors").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0);
		assertEquals(0.009 / 0.0585, yes, 1e-6); // tables are floats
		// a what-if query leaves no evidence behind
		assertTrue(session.getEvidence().isEmpty());
		// the first request had the system prompt and the tools
		JSONObject first = model.requests.get(0).json();
		assertEquals("system", first.getJSONArray("messages").getJSONObject(0).getString("role"));
		assertTrue(first.getJSONArray("tools").length() > 5);
	}

	/**
	 * check_network (#720) is a read tool: it runs at once, even when edits are proposed, never
	 * changes the network, and the prompt says when to call it.
	 */
	@Test
	public void checksTheNetworkAtOnce() throws Exception {
		assertTrue(Assistant.READ_TOOLS.contains("check_network"));
		assertTrue(Assistant.systemPrompt(Locale.ENGLISH).contains("call check_network"));
		run("add_node", "{'name': 'Noise', 'states': ['yes', 'no']}");
		model.calls(null, "check_network", "{}").text("Noise is not connected to anything.");
		Assistant.Turn turn = assistant.ask("Check my network.");

		assertNull(turn.getProposal());
		assertEquals(1, turn.getSteps().size());
		assertEquals("check_network", turn.getSteps().get(0).getTool());
		assertTrue(turn.getSteps().get(0).isOk());
		JSONObject result = new JSONObject(toolMessage("call_0_1").getString("content"));
		assertEquals("isolated_node", result.getJSONObject("data").getJSONArray("problems").getJSONObject(0)
				.getString("kind"));
		assertNotNull(session.getNetwork().getNode("Noise"));
	}

	@Test
	public void flagsANumberNoToolProduced() throws Exception {
		// sent back once (#711), then the second guess is shown and flagged
		model.text("It is about 0.9.").text("It is about 0.9, since the test is 90% accurate.");
		Assistant.Turn turn = assistant.ask("If the test is positive, how likely is the disease?");
		// 90% is not in any tool result or user message yet: both are flagged
		assertEquals(java.util.Arrays.asList("0.9", "90%"), turn.getUnsupportedNumbers());
	}

	@Test
	public void editsWaitForTheUserAndApplyAsOneUndoStep() throws Exception {
		model.calls("I'll add a Fever node caused by Disease.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}",
				"add_edge", "{'from': 'Disease', 'to': 'Fever'}");
		Assistant.Turn turn = assistant.ask("Add a fever symptom.");

		assertNotNull(turn.getProposal());
		assertEquals(2, turn.getProposal().getCalls().size());
		assertTrue(turn.getProposal().describe().get(1).startsWith("add_edge "));
		assertEquals("I'll add a Fever node caused by Disease.", turn.getText());
		assertNull("nothing changes before the user applies", session.getNetwork().getNode("Fever"));
		assertFalse(session.getUndoManager().canUndo());
		try {
			assistant.ask("and another thing");
			fail("a waiting proposal must be answered first");
		} catch (IllegalStateException expected) {
		}

		model.text("Done: Fever now depends on Disease. Its table is uniform; give me P(Fever | Disease).");
		Assistant.Turn after = assistant.apply();
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertEquals("Disease", session.getNetwork().getNode("Fever").getParentNodes().get(0).getName());
		assertNull(assistant.getPending());
		assertEquals("batch", after.getSteps().get(0).getTool());
		assertTrue(after.getSteps().get(0).isOk());
		// one undo step takes both edits back
		assertTrue(session.getUndoManager().canUndo());
		session.getUndoManager().undo();
		assertNull(session.getNetwork().getNode("Fever"));
		assertFalse(session.getUndoManager().canUndo());
		// both calls got a result saying they were applied
		assertTrue(toolMessage("call_0_1").getString("content").startsWith("Applied by the user"));
		assertTrue(toolMessage("call_0_2").getString("content").startsWith("Applied by the user"));
	}

	@Test
	public void rejectedEditsChangeNothing() throws Exception {
		model.calls(null, "remove_node", "{'name': 'Test'}").text("OK, I left the network as it is.");
		assistant.ask("Simplify the network.");
		Assistant.Turn turn = assistant.reject("keep the test");

		assertEquals("OK, I left the network as it is.", turn.getText());
		assertNotNull(session.getNetwork().getNode("Test"));
		String content = toolMessage("call_0_1").getString("content");
		assertTrue(content, content.contains("rejected") && content.contains("keep the test"));
		try {
			assistant.reject(null);
			fail();
		} catch (IllegalStateException expected) {
		}
	}

	@Test
	public void aFailedApplyChangesNothingAndTheModelIsTold() throws Exception {
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'Cough', 'to': 'Fever'}").text("That failed: there is no Cough node.");
		assistant.ask("Add fever, caused by cough.");
		Assistant.Turn turn = assistant.apply();

		assertFalse(turn.getSteps().get(0).isOk());
		assertNull("all or nothing", session.getNetwork().getNode("Fever"));
		assertTrue(toolMessage("call_0_2").getString("content").contains("failed, so nothing changed"));
	}

	@Test
	public void readsInTheSameReplyAsEditsAreAnsweredInOrder() throws Exception {
		model.calls(null, "describe_network", "{}", "set_cpt", "{'node': 'Disease', 'probabilities': [0.02, 0.98]}")
				.text("Prior updated.");
		Assistant.Turn turn = assistant.ask("Make the prior 2%.");
		assertEquals(1, turn.getSteps().size()); // describe ran, set_cpt waits
		assistant.apply();

		JSONArray messages = model.lastMessages();
		// ... assistant(tool_calls), tool(call_0_1 describe), tool(call_0_2 set_cpt)
		int n = messages.length();
		assertEquals("call_0_1", messages.getJSONObject(n - 2).getString("tool_call_id"));
		assertEquals("call_0_2", messages.getJSONObject(n - 1).getString("tool_call_id"));
		assertEquals(0.02, ((unbbayes.prs.bn.ProbabilisticNode) session.getNetwork().getNode("Disease"))
				.getProbabilityFunction().getValue(0), 1e-6);
	}

	@Test
	public void unknownToolsAndFailuresGoBackToTheModel() throws Exception {
		model.calls(null, "save_network", "{'path': '/tmp/x.net'}", "get_cpt", "{'node': 'Nope'}").text("Sorry.");
		Assistant.Turn turn = assistant.ask("Save it.");
		assertEquals(2, turn.getSteps().size());
		assertFalse(turn.getSteps().get(0).isOk());
		assertFalse(turn.getSteps().get(1).isOk());
		assertTrue(toolMessage("call_0_1").getString("content").contains("unknown_tool"));
		assertTrue(toolMessage("call_0_2").getString("content").contains("unknown_node"));
	}

	/**
	 * A text-only answer with numbers no tool gave is not shown: the model is sent back to the
	 * tools once, with the numbers named (#711, a local model wrote a whole network as text).
	 */
	@Test
	public void aTextOnlyAnswerWithGuessedNumbersGoesBackToTheTools() throws Exception {
		model.text("Rain has P = 0.22 and the sprinkler 0.18.")
				.calls(null, "describe_network", "{}")
				.text("Done in your window.");
		Assistant.Turn turn = assistant.ask("Build me a more complex network.");
		assertEquals("Done in your window.", turn.getText());
		assertTrue(turn.getUnsupportedNumbers().isEmpty());
		assertEquals(3, model.requests.size());
		org.json.JSONArray second = model.requests.get(1).json().getJSONArray("messages");
		String note = second.getJSONObject(second.length() - 1).getString("content");
		assertTrue(note, note.startsWith("(UnBBayes: your reply was not shown"));
		assertTrue(note, note.contains("0.22, 0.18"));
		assertTrue("tools are still offered", model.requests.get(1).json().has("tools"));
	}

	/** Only once per message: a second guess is shown, with its numbers flagged. */
	@Test
	public void theModelIsSentBackOnlyOnce() throws Exception {
		model.text("It is 0.22.").text("Still 0.22.");
		Assistant.Turn turn = assistant.ask("How likely is rain?");
		assertEquals("Still 0.22.", turn.getText());
		assertEquals(java.util.Arrays.asList("0.22"), turn.getUnsupportedNumbers());
		assertEquals(2, model.requests.size());
	}

	/** An answer without numbers, or with numbers a tool gave, is shown at once. */
	@Test
	public void aPlainAnswerIsNotSentBack() throws Exception {
		model.text("Arrows point from cause to effect.");
		assertEquals("Arrows point from cause to effect.", assistant.ask("Why that direction?").getText());
		assertEquals(1, model.requests.size());
	}

	/**
	 * A text-only reply that ends by saying what it will do next goes back to the tools once
	 * (#857): qwen3.5:9b stopped after "Now I'll add the next node, Bronchitis:".
	 */
	@Test
	public void anAnnouncedStepGoesBackToTheTools() throws Exception {
		model.text("Added node Asia. Now I'll add the next node, Bronchitis:")
				.calls(null, "describe_network", "{}")
				.text("Done: the network is in your window.");
		assertEquals("Done: the network is in your window.", assistant.ask("Build a network with me.").getText());
		assertEquals(3, model.requests.size());
		JSONArray second = model.requests.get(1).json().getJSONArray("messages");
		assertEquals(Assistant.PROMISE_NOTE, second.getJSONObject(second.length() - 1).getString("content"));
		assertTrue("tools are still offered", model.requests.get(1).json().has("tools"));
	}

	/** Only once per message: a second promise is shown as it is. */
	@Test
	public void anAnnouncedStepIsSentBackOnlyOnce() throws Exception {
		model.text("I'll set the evidence next.").text("Then I'll set the evidence.");
		assertEquals("Then I'll set the evidence.", assistant.ask("Explain the result.").getText());
		assertEquals(2, model.requests.size());
	}

	/** The replies qwen3.5:9b stopped on in the evaluation, and Portuguese forms, are promises. */
	@Test
	public void whatCountsAsAnAnnouncedStep() {
		assertTrue(Assistant.announcesNextStep("Added node Asia (TB risk). Now I'll add the next node, Bronchitis:"));
		assertTrue(Assistant.announcesNextStep("The network is already built. I'll set the evidence: Asia = yes. "
				+ "Then I'll query T, and finally show which finding moved it most with evidence_impact."));
		assertTrue(Assistant.announcesNextStep("First, let me get the prior of B, then the posterior given S=yes."));
		assertTrue(Assistant.announcesNextStep("So I need to: 1. Add the node Cough 2. Add edges from B and L"));
		assertTrue(Assistant.announcesNextStep("I\u2019ll add Cough now.")); // a curly apostrophe
		assertTrue(Assistant.announcesNextStep("Agora vou adicionar o nó Tosse."));
		assertTrue(Assistant.announcesNextStep("Os nós estão prontos. Em seguida:"));
		assertFalse(Assistant.announcesNextStep(null));
		assertFalse(Assistant.announcesNextStep("  "));
		assertFalse(Assistant.announcesNextStep("Arrows point from cause to effect."));
		assertFalse(Assistant.announcesNextStep("Done. P(T = yes) is now shown in your window."));
		assertFalse(Assistant.announcesNextStep("Should I add Cough next?"));
		assertFalse(Assistant.announcesNextStep("I added Cough. Let me know if you want the table filled in."));
		assertFalse(Assistant.announcesNextStep("I'll need one number from you. Please tell me how likely Fever is "
				+ "when Flu is yes:"));
		assertFalse(Assistant.announcesNextStep("Pronto. Se quiser, vou preencher a tabela de Tosse."));
		assertFalse(Assistant.announcesNextStep("A probabilidade agora é a que aparece na janela."));
	}

	/**
	 * On an empty network, a long text answer with no tools is a network described, not built:
	 * it goes back to the tools once (#719). A short reply is let through.
	 */
	@Test
	public void anEmptyNetworkDescribedNotBuiltGoesBackToTheTools() throws Exception {
		NetworkSession empty = new NetworkSession(new unbbayes.prs.bn.ProbabilisticNetwork("NewBN"),
				new javax.swing.undo.UndoManager(), null);
		FakeTransport m = new FakeTransport();
		Assistant a = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), m),
				new SessionWorkspace(empty, registry), registry, null, Locale.ENGLISH, false);
		StringBuilder essay = new StringBuilder("Here is a small network: Disease causes Symptom.");
		while (essay.length() < Assistant.NO_TOOLS_MIN_LENGTH) {
			essay.append(" It shows how a cause raises the chance of its effect.");
		}
		// a read first, as qwen3.5:9b did ("the user will ask me to proceed"): still sent back
		m.calls(null, "describe_network", "{}").text(essay.toString()).calls(null, "add_node", "{'name': 'Disease', 'states': ['yes', 'no']}").text("Built.");
		assertEquals("Built.", a.ask("Build a small network with me.").getText());
		JSONArray second = m.requests.get(2).json().getJSONArray("messages");
		assertEquals(Assistant.NO_TOOLS_NOTE, second.getJSONObject(second.length() - 1).getString("content"));

		m.text("Hi! I help with UnBBayes.");
		assertEquals("Hi! I help with UnBBayes.", a.ask("Hello").getText()); // short: shown
	}

	/** On a network that has nodes, a text answer without tools is shown (an explanation). */
	@Test
	public void aTextAnswerOnALoadedNetworkIsShown() throws Exception {
		StringBuilder essay = new StringBuilder("Arrows point from cause to effect.");
		while (essay.length() < Assistant.NO_TOOLS_MIN_LENGTH) {
			essay.append(" That is the usual way to draw them.");
		}
		model.text(essay.toString());
		assertEquals(essay.toString(), assistant.ask("Why that direction?").getText());
		assertEquals(1, model.requests.size());
	}

	@Test
	public void stopsAfterMaxRounds() throws Exception {
		for (int i = 0; i < Assistant.MAX_ROUNDS; i++) {
			model.calls(null, "describe_network", "{}");
		}
		model.text("Here is what I found.");
		Assistant.Turn turn = assistant.ask("Tell me everything.");
		assertEquals("Here is what I found.", turn.getText());
		assertEquals(Assistant.MAX_ROUNDS, turn.getSteps().size());
		assertEquals(Assistant.MAX_ROUNDS + 1, model.requests.size());
		assertFalse("the last call has no tools", model.requests.get(Assistant.MAX_ROUNDS).json().has("tools"));
		// and it is told not to work numbers out without tools (#711)
		org.json.JSONArray last = model.requests.get(Assistant.MAX_ROUNDS).json().getJSONArray("messages");
		assertEquals(Assistant.LIMIT_NOTE, last.getJSONObject(last.length() - 1).getString("content"));
	}

	/**
	 * A question that names no node is about UnBBayes itself: the docs are searched before the
	 * model is asked, and the results reach it with the question (#661: small models
	 * answered such questions from memory).
	 */
	@Test
	public void docsAreSearchedFirstForQuestionsAboutUnBBayes() throws Exception {
		model.reply(200, DocsSearchTest.INDEX);
		model.text("See the learning page.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("How do I learn a network from data?");
		assertEquals("https://example.org/docs/plugins/learning/", turn.getSources().get(0));
		assertEquals(Assistant.SEARCH_DOCS, turn.getSteps().get(0).getTool());
		assertTrue(turn.getSteps().get(0).isOk());
		// the model got the sections with the question, as plain text every provider accepts
		JSONArray sent = model.lastMessages();
		String question = sent.getJSONObject(sent.length() - 1).getString("content");
		assertTrue(question, question.startsWith("How do I learn a network from data?\n\n" + Assistant.DOCS_NOTE));
		assertTrue(question, question.contains("plugins/learning/"));
		assertFalse(sent.toString(), sent.toString().contains("tool_calls"));
		assertEquals(2, model.requests.size()); // the index, then one model call
	}

	/** A question about the network (it names node Test) goes to the model, which may still search. */
	@Test
	public void questionsAboutTheNetworkAreNotSearchedFirst() throws Exception {
		model.calls(null, "search_docs", "{'query': 'learning plug-in'}");
		model.reply(200, DocsSearchTest.INDEX);
		model.text("See the learning page.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("Could I learn the Test table from data?");
		assertEquals(Collections.singletonList("https://example.org/docs/plugins/learning/"),
				turn.getSources().subList(0, 1));
		assertTrue(turn.getSteps().get(0).isOk());
	}

	/**
	 * A number on a docs page is no support for a number about the network (#1726): the docs
	 * search found 0.35 in the learning page, and the answer's 0.35 is still flagged.
	 */
	@Test
	public void docsNumbersDoNotSupportAnswers() throws Exception {
		model.reply(200, DocsSearchTest.INDEX.replace("(K2, B&amp;B)", "(K2, B&amp;B, threshold 0.35)"));
		model.text("Your prior is 0.35.");
		model.text("Your prior is 0.35.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("How do I learn a network from data?");
		// the docs did reach the model
		assertTrue(model.lastMessages().toString(), model.lastMessages().toString().contains("threshold 0.35"));
		assertEquals(Collections.singletonList("0.35"), turn.getUnsupportedNumbers());
	}

	/** The same for a docs search the model asks for itself (#1726). */
	@Test
	public void docsNumbersFromASearchCallDoNotSupportAnswers() throws Exception {
		model.calls(null, "search_docs", "{'query': 'learning plug-in'}");
		model.reply(200, DocsSearchTest.INDEX.replace("(K2, B&amp;B)", "(K2, B&amp;B, threshold 0.35)"));
		model.text("The Test prior is 0.35.");
		model.text("The Test prior is 0.35.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("Could I learn the Test table from data?");
		assertEquals(Collections.singletonList("0.35"), turn.getUnsupportedNumbers());
	}

	/** Rule 1 asks for a query before saying a probability went up or down (#1726). */
	@Test
	public void promptAsksForThePriorBeforeAShift() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false, false, false);
		assertTrue(prompt, prompt.contains("Before saying a probability went up or down, call query"));
		assertTrue(prompt, prompt.contains("a table entry (get_cpt) is not the prior"));
	}

	/** The prompt keeps layout_network off a layout the user arranged by hand (#2046). */
	@Test
	public void promptKeepsTheLayoutOffHandMadeLayouts() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false, false, false);
		assertTrue(prompt, prompt.contains("call layout_network once"));
		assertTrue(prompt, prompt.contains("never on one the user arranged by hand"));
		assertFalse(prompt, prompt.contains("Call it again after adding several nodes later"));
	}

	/** A request to build or edit skips the docs search; a question about how to still searches (#1727). */
	@Test
	public void buildRequestsSkipTheDocsSearch() throws Exception {
		model.text("Done.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("Build a network from scratch about learning from data");
		assertTrue(turn.getSteps().isEmpty());
		assertTrue(turn.getSources().isEmpty());
		assertEquals(1, model.requests.size()); // the model only: the index was never fetched
		assertTrue(Assistant.isBuildOrEdit("add a node Rain"));
		assertTrue(Assistant.isBuildOrEdit("Please create a network for my garden"));
		assertTrue(Assistant.isBuildOrEdit("crie uma rede do zero"));
		assertFalse(Assistant.isBuildOrEdit("How do I add a node?"));
		assertFalse(Assistant.isBuildOrEdit("Como faço para adicionar um nó?"));
		assertFalse(Assistant.isBuildOrEdit("What is a joint probability?"));
	}

	/** Sources list only the docs pages the answer used (#1727). */
	@Test
	public void sourcesAreOnlyThePagesUsed() throws Exception {
		model.reply(200, DocsSearchTest.INDEX);
		model.text("Open the learning page and pick K2.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("Learning a network from data with likelihood evidence?");
		// both sections were found and sent, but only the learning page was used
		assertTrue(model.lastMessages().toString(), model.lastMessages().toString().contains("user/evidence/"));
		assertEquals(Collections.singletonList("https://example.org/docs/plugins/learning/"), turn.getSources());
	}

	/** If the docs cannot be reached (offline), the question goes to the model unchanged. */
	@Test
	public void unreachableDocsAreSkipped() throws Exception {
		model.reply(503, "");
		model.text("I could not check the docs.");
		Assistant withDocs = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry,
				new DocsSearch("https://example.org/docs/", model), Locale.ENGLISH);
		Assistant.Turn turn = withDocs.ask("How do I learn a network from data?");
		assertTrue(turn.getSteps().isEmpty());
		assertEquals("I could not check the docs.", turn.getText());
	}

	/** Names, descriptions and one-letter names; "A" at the start of a question is an article. */
	@Test
	public void mentionsOfTheNetwork() {
		run("add_node", "{'name': 'S', 'description': 'Smoker?', 'states': ['yes', 'no']}");
		run("add_node", "{'name': 'L', 'description': 'Has lung cancer', 'states': ['yes', 'no']}");
		assertTrue(assistant.mentionsNetwork("What is P(Disease | positive)?"));
		assertTrue(assistant.mentionsNetwork("how likely is lung cancer for a smoker?"));
		assertTrue(assistant.mentionsNetwork("Are A and S independent?"));
		assertTrue(assistant.mentionsNetwork("Add an edge to (L)."));
		assertFalse(assistant.mentionsNetwork("What is a noisy-MAX node?"));
		assertFalse(assistant.mentionsNetwork("A noisy-MAX node: what is it?"));
		assertFalse(assistant.mentionsNetwork("Which file formats can UnBBayes open?"));
	}

	/** The system prompt asks to keep a name the user gives (#661: Haiku named "Cough" as "C"). */
	@Test
	public void promptKeepsTheUsersNames() {
		assertTrue(Assistant.systemPrompt(Locale.ENGLISH).contains("When the user names a new node, use exactly that name."));
	}

	/**
	 * The system prompt asks for the user's numbers one question at a time and offers noisy-OR for
	 * many parents (#721), and the noisy-OR action is one of the edit tools.
	 */
	@Test
	public void promptElicitsTablesOneQuestionAtATime() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt, prompt.contains("ask one plain question at a time"));
		assertTrue(prompt, prompt.contains("3 or more parents"));
		assertTrue(prompt, prompt.contains("set_cpt_noisy_or"));
		assertTrue(Assistant.EDIT_TOOLS.contains("set_cpt_noisy_or"));
	}

	/**
	 * In a step-by-step build, the prompt asks for the table numbers with a suggestion run through
	 * suggest_cpt, a read tool (#919), instead of filling in illustrative numbers. (A plain build
	 * writes its estimates with source llm instead: #1725, AssistantBuildFlowTest.)
	 */
	@Test
	public void promptSuggestsTableNumbersAndAsks() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt, prompt.contains("with your suggestion run through suggest_cpt"));
		assertTrue(prompt, prompt.contains("Use these, or tell me yours?"));
		assertFalse(prompt, prompt.contains("illustrative"));
		assertTrue(Assistant.READ_TOOLS.contains("suggest_cpt"));
	}

	/**
	 * A suggestion's numbers come from a tool, so a reply that repeats them isn't flagged or sent
	 * back, and the network is unchanged until set_cpt (#919).
	 */
	@Test
	public void suggestedNumbersAreToolOutputAndChangeNothing() throws Exception {
		NetworkSession session = new NetworkSession(new unbbayes.prs.bn.ProbabilisticNetwork("NewBN"),
				new javax.swing.undo.UndoManager(), null);
		registry.run(session, "add_node", new JSONObject().put("name", "Rain").put("states", new JSONArray().put("yes").put("no")));
		FakeTransport m = new FakeTransport();
		Assistant a = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), m),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
		m.calls(null, "suggest_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}")
				.text("I suggest 0.2 for rain. Shall I use it, or would you give me your own?");
		Assistant.Turn turn = a.ask("Fill in Rain with me.");
		assertTrue(turn.getUnsupportedNumbers().toString(), turn.getUnsupportedNumbers().isEmpty());
		assertTrue(turn.getChanges().isEmpty());
		assertEquals(2, m.requests.size()); // not sent back
		assertTrue(session.hasDefaultTable((unbbayes.prs.bn.ProbabilisticNode) session.getNetwork().getNode("Rain")));
	}

	@Test
	public void resetForgetsTheConversationAndSystemPromptFollowsTheLanguage() throws Exception {
		model.calls(null, "remove_node", "{'name': 'Test'}");
		assistant.ask("Remove the test.");
		assistant.reset();
		assertNull(assistant.getPending());
		assertEquals(1, assistant.getMessages().size());
		assertTrue(Assistant.systemPrompt(new Locale("pt", "BR")).contains("Portuguese"));
		// issue #664: query for probabilities; ask only for tables listed as defaults
		String prompt = Assistant.systemPrompt(Locale.ENGLISH);
		assertTrue(prompt, prompt.contains("call query"));
		// issue #711: hands-on, evidence questions are shown in the window
		assertTrue(prompt, prompt.contains("call show_in_window"));
		assertTrue(prompt, prompt.contains("not a general chatbot"));
		assertTrue(prompt, prompt.contains("defaultTables"));
	}
}
