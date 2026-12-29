package unbbayes.assistant;

import java.util.List;
import java.util.ArrayList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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
 * The assistant's live edits (issue #702): edits run at once as one undo step per model reply,
 * the model hears the outcome, and it is told when the user undoes or redoes a change.
 */
public class AssistantLiveEditsTest {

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
		session.getUndoManager().discardAllEdits();
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
		assistant.setStepName("Assistant change");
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

	/** The last user message the model saw. */
	private String lastUserMessage() {
		JSONArray messages = model.lastMessages();
		for (int i = messages.length() - 1; i >= 0; i--) {
			if ("user".equals(messages.getJSONObject(i).getString("role"))) {
				return messages.getJSONObject(i).getString("content");
			}
		}
		throw new AssertionError("no user message");
	}

	@Test
	public void editsRunAtOnceAsOneUndoStep() throws Exception {
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'disease', 'to': 'Fever'}").text("Added Fever, caused by Disease.");
		Assistant.Turn turn = assistant.ask("Add a fever symptom.");

		assertNull("no proposal in live mode", turn.getProposal());
		assertEquals("Added Fever, caused by Disease.", turn.getText());
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertEquals(1, turn.getChanges().size());
		Assistant.Change change = turn.getChanges().get(0);
		assertEquals(2, change.getCalls().size());
		assertTrue(change.isUndoable());
		assertFalse(change.isUndone());
		// the results carry the real names: "disease" was resolved to Disease
		assertEquals("Disease", change.getResults().get(1).getString("from"));
		// both calls told the model it worked
		assertTrue(toolMessage("call_0_1").getString("content").startsWith("Done"));
		assertTrue(toolMessage("call_0_2").getString("content").startsWith("Done"));
		// one step, with the given name, in the session's history
		assertEquals("Assistant change", session.getUndoName());

		assertTrue(assistant.undo(change));
		assertTrue(change.isUndone());
		assertNull(session.getNetwork().getNode("Fever"));
		assertTrue(assistant.redo(change));
		assertNotNull(session.getNetwork().getNode("Fever"));
	}

	/**
	 * Building step by step (#711): what the model writes with each reply's edits is kept as that
	 * change's note, and a number in a note that UnBBayes never produced is flagged like one in
	 * the answer.
	 */
	@Test
	public void eachChangeKeepsTheTextWrittenWithIt() throws Exception {
		model.calls("Step 1: the node.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls("Step 2: the arrow, about 0.37 strong.", "add_edge", "{'from': 'Disease', 'to': 'Fever'}")
				.text("Done.");
		Assistant.Turn turn = assistant.ask("Build it step by step.");
		assertEquals(2, turn.getChanges().size());
		assertEquals("Step 1: the node.", turn.getChanges().get(0).getNote());
		assertEquals("Step 2: the arrow, about 0.37 strong.", turn.getChanges().get(1).getNote());
		assertEquals("Done.", turn.getText());
		assertTrue(turn.getUnsupportedNumbers().toString(), turn.getUnsupportedNumbers().contains("0.37"));
	}

	/**
	 * Hands-on (#711): show_in_window enters the evidence in the user's network and is reported
	 * as it happens, in order, after the note that announced it; its numbers count as known.
	 */
	@Test
	public void showInWindowIsStreamedAndItsNumbersAreKnown() throws Exception {
		final List<String> order = new ArrayList<String>();
		assistant.setListener(new Assistant.Listener() {
			public void note(String text) {
				order.add("note:" + text);
			}

			public void shown(Assistant.Shown shown) {
				order.add("shown:" + shown.getEvidence());
			}
		});
		ActionResult expected = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("Disease"))
				.put("evidence", new JSONObject().put("Test", "positive")));
		double p = expected.getData().getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
		model.calls("First, a positive test.", "show_in_window", "{'evidence': {'Test': 'positive'}}")
				.text(String.format(java.util.Locale.ROOT, "Disease rose to %.3f.", p));
		Assistant.Turn turn = assistant.ask("Walk me through a positive test.");
		assertEquals("[note:First, a positive test., shown:{\"Test\":\"positive\"}]", order.toString());
		assertEquals(1, turn.getShown().size());
		assertTrue("the evidence stays in the network", session.getEvidence().containsKey("Test"));
		assertTrue(turn.getUnsupportedNumbers().toString(), turn.getUnsupportedNumbers().isEmpty());
		assertEquals("no 'ran' line for a shown step", 0, turn.getSteps().size());

		// Clear from the card; the model hears of it next time
		assertTrue(assistant.clearShown());
		assertTrue(session.getEvidence().isEmpty());
		model.text("OK.");
		assistant.ask("And now?");
		assertTrue(lastUserMessage(), lastUserMessage().contains("the user cleared the evidence"));
	}

	/** A failing edit changes nothing; the model gets the error and can fix it in the same turn. */
	@Test
	public void aFailedEditChangesNothingAndTheModelCanRetry() throws Exception {
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'Nope', 'to': 'Fever'}")
				.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
						"{'from': 'Disease', 'to': 'Fever'}")
				.text("Fixed: Fever now depends on Disease.");
		Assistant.Turn turn = assistant.ask("Add fever.");

		assertEquals(1, turn.getChanges().size());
		assertFalse(turn.getSteps().get(0).isOk());
		assertEquals("batch", turn.getSteps().get(0).getTool());
		assertEquals(1, session.getNetwork().getNode("Fever").getParentNodes().size());
		assertTrue("one step only", session.getUndoManager().canUndo());
		session.getUndoManager().undo();
		assertNull(session.getNetwork().getNode("Fever"));
		assertFalse(session.getUndoManager().canUndo());
	}

	/** Undo by the card or by Edit > Undo: the next message tells the model, once. */
	@Test
	public void theModelHearsOfUndoAndRedo() throws Exception {
		model.calls(null, "remove_node", "{'name': 'Test'}").text("Removed Test.");
		Assistant.Turn turn = assistant.ask("Remove the test.");
		assertNull(session.getNetwork().getNode("Test"));

		session.getUndoManager().undo(); // the user's Edit > Undo, not the card
		assertTrue(turn.getChanges().get(0).isUndone());
		model.text("OK, Test is back.");
		assistant.ask("Hmm.");
		String said = lastUserMessage();
		assertTrue(said, said.startsWith("(UnBBayes: the user undid your change remove_node"));
		assertTrue(said, said.endsWith("Hmm."));

		model.text("Still no change.");
		assistant.ask("And now?");
		assertEquals("told once", "And now?", lastUserMessage());

		assertTrue(assistant.redo(turn.getChanges().get(0)));
		model.text("Test is gone again.");
		assistant.ask("Again?");
		assertTrue(lastUserMessage().startsWith("(UnBBayes: the user redid your change"));
	}

	/** The card's undo refuses when the user edited after the change, and leaves both edits. */
	@Test
	public void undoRefusesWhenTheUserEditedAfter() throws Exception {
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		Assistant.Change change = assistant.ask("Add fever.").getChanges().get(0);
		run("add_node", "{'name': 'Cough', 'states': ['yes', 'no']}");

		assertFalse(assistant.undo(change));
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertNotNull(session.getNetwork().getNode("Cough"));
		assertFalse(change.isUndone());
	}

	/** Undone, then the user edits: the history drops the change; it stays undone, with no link. */
	@Test
	public void anUndoneChangeTheHistoryDroppedStaysUndone() throws Exception {
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		Assistant.Change change = assistant.ask("Add fever.").getChanges().get(0);
		assertTrue(assistant.undo(change));
		run("add_node", "{'name': 'Cough', 'states': ['yes', 'no']}");
		assertTrue(change.isUndone());
		assertFalse(change.isUndoable());
		assertFalse(assistant.redo(change));
	}

	@Test
	public void promptAndToolsSayEditsRunAtOnce() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt.contains("They run at once"));
		assertFalse(prompt.contains("applies or rejects"));
		assertTrue(Assistant.systemPrompt(Locale.ENGLISH, true).contains("applies or rejects"));
		JSONArray tools = assistant.tools();
		for (int i = 0; i < tools.length(); i++) {
			JSONObject f = tools.getJSONObject(i).getJSONObject("function");
			if (Assistant.EDIT_TOOLS.contains(f.getString("name"))) {
				assertTrue(f.getString("description").endsWith("(Runs at once; the user can undo it.)"));
			}
		}
		assertFalse(assistant.isAskFirst());
	}

	/** Reads and edits in one reply: the tool messages keep the order of the calls. */
	@Test
	public void resultsKeepTheOrderOfTheCalls() throws Exception {
		model.calls(null, "describe_network", "{}", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}",
				"get_cpt", "{'node': 'Disease'}").text("Done.");
		assistant.ask("Look and add fever.");
		JSONArray messages = model.lastMessages();
		int n = messages.length();
		assertEquals("call_0_1", messages.getJSONObject(n - 3).getString("tool_call_id"));
		assertEquals("call_0_2", messages.getJSONObject(n - 2).getString("tool_call_id"));
		assertEquals("call_0_3", messages.getJSONObject(n - 1).getString("tool_call_id"));
	}

	/** Rows without names are refused, as Gemini sent them with their order wrong; the network stays, and the model can send names (#4387). */
	@Test
	public void rowsWithoutNamesAreRefused() throws Exception {
		assertTrue(registry.run(session, "add_node", new JSONObject().put("name", "Cause").put("states", new JSONArray().put("yes").put("no"))).isOk());
		assertTrue(registry.run(session, "add_node", new JSONObject().put("name", "Fatigue").put("states", new JSONArray().put("yes").put("no"))).isOk());
		String unnamed = "{'node': 'Fatigue', 'probabilities': [[0.2, 0.8], [0.7, 0.3]]}";
		model.calls(null, "add_edge", "{'from': 'Cause', 'to': 'Fatigue'}", "set_cpt", unnamed)
				.calls(null, "suggest_cpt", "{'node': 'Fatigue', 'probabilities': [0.2, 0.8]}")
				.calls(null, "add_edge", "{'from': 'Cause', 'to': 'Fatigue'}")
				.calls(null, "suggest_cpt", unnamed)
				.calls(null, "set_cpt", "{'node': 'Fatigue', 'rows': [{'given': {'Cause': 'no'}, 'probabilities': [0.2, 0.8]}, "
						+ "{'given': {'Cause': 'yes'}, 'probabilities': [0.7, 0.3]}]}")
				.text("Done.");
		Assistant.Turn turn = assistant.ask("Fatigue: 70% with the cause, 20% without it.");
		assertFalse(turn.getSteps().get(0).isOk()); // the arc of the same reply isn't added either
		String refusal = turn.getSteps().get(0).getSummary();
		assertTrue(refusal, refusal.contains("which row of Fatigue is which"));
		assertTrue(model.lastMessages().toString(), model.lastMessages().toString().contains("Give 'rows' instead"));
		assertTrue("the parent's name is in the refusal of another word for it", registry.run(session, "set_cpt", new JSONObject(
				"{\"node\": \"Fatigue\", \"rows\": [{\"given\": {\"The cause\": \"yes\"}, \"probabilities\": [0.7, 0.3]}]}"))
				.toJSON().toString().contains("as in 'given':"));
		assertTrue("one row needs no name", turn.getSteps().get(1).isOk());
		assertFalse("a suggestion needs names too", turn.getSteps().get(2).isOk());
		JSONObject first = registry.run(session, "get_cpt", new JSONObject().put("node", "Fatigue")).getData().getJSONArray("rows").getJSONObject(0);
		assertEquals("yes", first.getJSONObject("given").getString("Cause"));
		assertEquals(0.7, first.getJSONArray("probabilities").getDouble(0), 1e-6);
		// code that knows the order may leave the names out, and equal rows can't be in the wrong order
		assertTrue(registry.run(session, "set_cpt", new JSONObject(unnamed.replace('\'', '"'))).isOk());
		assertTrue(new SessionWorkspace(session, registry).read("suggest_cpt",
				new JSONObject("{\"node\": \"Fatigue\", \"probabilities\": [[0.5, 0.5], [0.5, 0.5]]}")).isOk());
	}

	/** create_network builds in a session of its own, which must keep the rule about row names (#4387). */
	@Test
	public void createNetworkNeedsRowNamesToo() {
		String nodes = "{'name': 'N', 'nodes': [{'name': 'A', 'states': ['yes', 'no'], 'cpt': [0.2, 0.8]}, "
				+ "{'name': 'B', 'states': ['yes', 'no'], 'parents': ['A'], 'cpt': [[0.2, 0.8], [0.7, 0.3]]}]}";
		JSONObject args = new JSONObject(nodes.replace('\'', '"'));
		session.setNamedRowsOnly(true);
		ActionResult refused = registry.run(session, "create_network", args);
		assertTrue(refused.toJSON().toString(), refused.toJSON().toString().contains("which row of B is which"));
		session.setNamedRowsOnly(false);
		ActionResult built = registry.run(session, "create_network", args);
		assertTrue(built.toJSON().toString(), built.isOk());
	}
}
