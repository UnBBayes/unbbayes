package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Pacing (issue #723): Stop ends a turn after the current tool, keeping the changes made; step
 * by step pauses after each change or evidence shown until Next; a streamed reply is shown as a
 * draft and cut off by Stop.
 */
public class AssistantPacingTest {

	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private final FakeTransport model = new FakeTransport();
	private Assistant assistant;

	@Before
	public void setUp() {
		run("new_network", "{'name': 'DiseaseTest'}");
		run("add_node", "{'name': 'Disease', 'states': ['yes', 'no']}");
		session.getUndoManager().discardAllEdits();
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
	}

	private void run(String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(result.toString(), result.isOk());
	}

	/** Clicks Stop when the first change is made, as the user watching the window would. */
	private void stopOnFirstChange() {
		assistant.setListener(new Assistant.Listener() {
			public void change(Assistant.Change change) {
				assistant.stop();
			}
		});
	}

	/** The tool message answering {@code id} in the last request. */
	private String toolResult(String id) {
		JSONArray messages = model.lastMessages();
		for (int i = 0; i < messages.length(); i++) {
			JSONObject m = messages.getJSONObject(i);
			if ("tool".equals(m.getString("role")) && id.equals(m.getString("tool_call_id"))) {
				return m.getString("content");
			}
		}
		throw new AssertionError("no tool result for " + id + " in " + messages);
	}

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
	public void stopEndsTheTurnAfterTheCurrentToolAndKeepsTheChange() throws Exception {
		stopOnFirstChange();
		// a second reply would fail the test: the fake has none queued
		model.calls("First the nodes.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		Assistant.Turn turn = assistant.ask("Build a symptom.");

		assertTrue(turn.isStopped());
		assertFalse(turn.isPaused());
		assertEquals("one model call: none after Stop", 1, model.requests.size());
		assertNotNull("the change stays", session.getNetwork().getNode("Fever"));
		assertEquals(1, turn.getChanges().size());
		assertTrue("with its Undo", turn.getChanges().get(0).isUndoable());
		assertFalse("the stop is over", assistant.isStopping());

		// the model hears of it with the next message, once
		model.text("Stopped as you asked.").text("Hello.");
		assistant.ask("Why did you stop?");
		assertTrue(lastUserMessage(), lastUserMessage().startsWith(Assistant.STOPPED_NOTE));
		assistant.ask("Hi.");
		assertFalse(lastUserMessage(), lastUserMessage().contains("clicked Stop"));
	}

	@Test
	public void toolsAfterStopDoNotRunButAreAnswered() throws Exception {
		stopOnFirstChange();
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "query",
				"{'targets': ['Disease']}", "show_in_window", "{'evidence': {'Disease': 'yes'}}");
		Assistant.Turn turn = assistant.ask("Add fever and show it.");
		assertTrue(turn.isStopped());
		assertTrue("nothing shown", turn.getShown().isEmpty());

		// every call has a result, as the API requires before the next request
		model.text("OK.");
		assistant.ask("Go on.");
		assertTrue(toolResult("call_0_1"), toolResult("call_0_1").startsWith("Done"));
		assertEquals(Assistant.NOT_RUN, toolResult("call_0_2"));
		assertEquals(Assistant.NOT_RUN, toolResult("call_0_3"));
	}

	@Test
	public void aReplyThatArrivesAfterStopRunsNoTools() throws Exception {
		// Stop clicked while the model was writing (not streamed): its calls get "not run"
		assistant.setListener(new Assistant.Listener() {
			public void note(String text) {
				assistant.stop();
			}
		});
		model.calls("Now the edge.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		Assistant.Turn turn = assistant.ask("Add fever.");
		assertTrue(turn.isStopped());
		assertNull(session.getNetwork().getNode("Fever"));
		assertTrue(turn.getChanges().isEmpty());
	}

	/**
	 * A Stop clicked while an applied proposal runs, before the model loop starts, is kept: the
	 * change stays and the model is not asked again (review of #767).
	 */
	@Test
	public void stopBeforeTheLoopStartsIsKept() throws Exception {
		final SessionWorkspace inner = new SessionWorkspace(session, registry);
		final Assistant[] holder = new Assistant[1];
		Workspace stopping = new Workspace() {
			public ActionResult read(String action, JSONObject args) {
				return inner.read(action, args);
			}

			public ActionResult apply(JSONArray calls, String stepName) {
				holder[0].stop(); // the user clicks Stop while the edit runs
				return inner.apply(calls, stepName);
			}

			public javax.swing.undo.UndoableEdit lastApplied() {
				return inner.lastApplied();
			}

			public boolean undo(javax.swing.undo.UndoableEdit step) {
				return inner.undo(step);
			}

			public boolean redo(javax.swing.undo.UndoableEdit step) {
				return inner.redo(step);
			}

			public ActionResult show(JSONObject args) {
				return inner.show(args);
			}
		};
		holder[0] = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model), stopping,
				registry, null, Locale.ENGLISH, true);
		model.calls("I'll add Fever.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		assertNotNull(holder[0].ask("Add Fever.").getProposal());
		int before = model.requests.size();
		Assistant.Turn turn = holder[0].apply();
		assertTrue(turn.isStopped());
		assertNotNull("the change stays", session.getNetwork().getNode("Fever"));
		assertEquals("the model was not asked again", before, model.requests.size());
		assertFalse(holder[0].isStopping());
	}

	@Test
	public void stopWhenIdleDoesNothing() throws Exception {
		assistant.stop();
		assertFalse(assistant.isStopping());
		model.text("Hello.");
		Assistant.Turn turn = assistant.ask("Hi.");
		assertFalse(turn.isStopped());
		assertEquals("Hello.", turn.getText());
	}

	@Test
	public void stepByStepPausesAfterEachChangeUntilNext() throws Exception {
		assistant.setStepByStep(true);
		model.calls("Step 1: the node.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls("Step 2: the edge.", "add_edge", "{'from': 'Disease', 'to': 'Fever'}")
				.calls(null, "show_in_window", "{'evidence': {'Fever': 'yes'}}").text("That is the network.");

		Assistant.Turn turn = assistant.ask("Build it with me.");
		assertTrue(turn.isPaused());
		assertFalse(turn.isStopped());
		assertEquals("", turn.getText());
		assertEquals(1, model.requests.size());
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertTrue("not yet", session.getNetwork().getNode("Fever").getParents().isEmpty());

		turn = assistant.next();
		assertTrue(turn.isPaused());
		assertEquals(Assistant.NEXT_NOTE, lastUserMessage());
		assertEquals(1, session.getNetwork().getNode("Fever").getParents().size());

		turn = assistant.next();
		assertTrue("evidence shown is a step too", turn.isPaused());
		assertEquals(1, turn.getShown().size());

		turn = assistant.next();
		assertFalse(turn.isPaused());
		assertEquals("That is the network.", turn.getText());
		assertEquals(4, model.requests.size());
	}

	@Test
	public void stepByStepDoesNotPauseOnReads() throws Exception {
		assistant.setStepByStep(true);
		model.calls(null, "query", "{'targets': ['Disease']}").text("Done.");
		Assistant.Turn turn = assistant.ask("What is P(Disease)?");
		assertFalse(turn.isPaused());
		assertEquals("Done.", turn.getText());
	}

	@Test
	public void stepByStepIsOffByDefault() throws Exception {
		assertFalse(assistant.isStepByStep());
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		Assistant.Turn turn = assistant.ask("Add fever.");
		assertFalse(turn.isPaused());
		assertEquals("Added.", turn.getText());
	}

	/** A streamed reply, as server-sent events in the body. */
	private static String sse(String... chunks) {
		StringBuilder ret = new StringBuilder();
		for (String chunk : chunks) {
			ret.append("data: ").append(chunk.replace('\'', '"')).append("\n\n");
		}
		return ret.append("data: [DONE]\n\n").toString();
	}

	@Test
	public void streamedTextGoesToTheListenerAsADraft() throws Exception {
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model);
		client.setStreaming(true);
		assistant = new Assistant(client, new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH,
				false);
		final List<String> drafts = new ArrayList<String>();
		assistant.setListener(new Assistant.Listener() {
			public void draft(String text) {
				drafts.add(text);
			}
		});
		model.reply(200, sse("{'choices': [{'delta': {'role': 'assistant', 'content': 'Hel'}}]}",
				"{'choices': [{'delta': {'content': 'lo.'}}]}"));
		Assistant.Turn turn = assistant.ask("Hi.");
		assertEquals("Hello.", turn.getText());
		assertEquals("[Hel, Hello., ]", drafts.toString());
		assertTrue(model.requests.get(0).json().getBoolean("stream"));
	}

	@Test
	public void stopCutsAStreamedReplyOff() throws Exception {
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model);
		client.setStreaming(true);
		assistant = new Assistant(client, new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH,
				false);
		assistant.setListener(new Assistant.Listener() {
			public void draft(String text) {
				if (!text.isEmpty()) {
					assistant.stop();
				}
			}
		});
		model.reply(200, sse("{'choices': [{'delta': {'content': 'I will add'}}]}",
				"{'choices': [{'delta': {'tool_calls': [{'index': 0, 'id': 'a', 'function': {'name': 'add_node', "
						+ "'arguments': '{\\\\'name\\\\': \\\\'Fever\\\\', \\\\'states\\\\': [\\\\'yes\\\\', \\\\'no\\\\']}'}}]}}]}"));
		Assistant.Turn turn = assistant.ask("Add fever.");
		assertTrue(turn.isStopped());
		assertNull(session.getNetwork().getNode("Fever"));
		// the cut-off reply is dropped: the history ends with the user's message
		List<JSONObject> messages = assistant.getMessages();
		assertEquals("user", messages.get(messages.size() - 1).getString("role"));
	}

	/**
	 * Stop while a request that is not streamed waits for a slow model (issue #913): the turn
	 * ends as stopped within about a second, the request is aborted, and the history ends with the
	 * user's message.
	 */
	@Test(timeout = 10000)
	public void stopCancelsAWaitingRequestThatIsNotStreamed() throws Exception {
		final HangingTransport slow = new HangingTransport(false);
		final Assistant waiting = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), slow),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
		final long[] clicked = { 0 };
		Thread user = new Thread(() -> {
			try {
				slow.sent.await();
				Thread.sleep(100);
			} catch (InterruptedException e) {
				return;
			}
			clicked[0] = System.currentTimeMillis();
			waiting.stop();
		});
		user.start();
		Assistant.Turn turn = waiting.ask("Add fever.");
		long took = System.currentTimeMillis() - clicked[0];
		user.join();
		assertTrue(turn.isStopped());
		assertTrue("Stop took " + took + " ms", took < 1000);
		assertTrue(slow.aborted.await(1, java.util.concurrent.TimeUnit.SECONDS));
		List<JSONObject> messages = waiting.getMessages();
		assertEquals("user", messages.get(messages.size() - 1).getString("role"));
		assertFalse(waiting.isStopping());
	}
}
