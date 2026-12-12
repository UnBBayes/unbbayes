package unbbayes.assistant;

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
 * "Open a new network" (#1274): with a {@link Assistant.WindowOpener} the model gets
 * {@link Assistant#NEW_WINDOW}, which moves the conversation to a new, empty network and leaves
 * the open one untouched; without one, the tool is not offered and the instructions send the user
 * to File &gt; New.
 */
public class AssistantNewWindowTest {

	private final ActionRegistry registry = ActionRegistry.standard();
	/** The network that was open when the user asked: it must not change. */
	private final NetworkSession open = new NetworkSession();
	/** The network the opener creates, as the editor's File &gt; New would. */
	private final NetworkSession created = new NetworkSession();
	private final FakeTransport model = new FakeTransport();
	private Assistant assistant;
	private int opened;

	@Before
	public void setUp() {
		run(open, "new_network", "{'name': 'Sprinkler'}");
		run(open, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		open.getUndoManager().discardAllEdits();
		run(created, "new_network", "{'name': 'New_BN'}");
		created.getUndoManager().discardAllEdits();
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(open, registry), registry, null, Locale.ENGLISH, false);
	}

	private void run(NetworkSession session, String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(result.toString(), result.isOk());
	}

	/** Lets the assistant open {@link #created}, counting the windows opened. */
	private void allowNewWindow() {
		assistant.setWindowOpener(() -> {
			opened++;
			return new SessionWorkspace(created, registry);
		});
	}

	/** The tool names sent with the first request. */
	private static java.util.Set<String> toolsSent(FakeTransport model) {
		JSONArray tools = model.requests.get(0).json().getJSONArray("tools");
		return Assistant.names(tools);
	}

	/** The system prompt sent with the last request. */
	private String instructions() {
		return model.lastMessages().getJSONObject(0).getString("content");
	}

	@Test
	public void notOfferedWithoutAnOpener() throws Exception {
		model.text("Use File > New, then ask me again there.");
		assistant.ask("Open a new network.");
		assertFalse(toolsSent(model).contains(Assistant.NEW_WINDOW));
		// the fallback (#1274 B): never edit the open one; send the user to File > New
		assertTrue(instructions().contains("never edit the open network"));
		assertTrue(instructions().contains("File > New"));
		assertFalse(instructions().contains(Assistant.NEW_WINDOW));
	}

	@Test
	public void offeredWithAnOpener() throws Exception {
		allowNewWindow();
		model.text("Ok.");
		assistant.ask("Hi.");
		assertTrue(toolsSent(model).contains(Assistant.NEW_WINDOW));
		assertTrue(instructions().contains("call " + Assistant.NEW_WINDOW));
		assertTrue(instructions().contains("never edit the open network"));
	}

	/** The issue's case: the edits after the new window go there; the open network is unchanged. */
	@Test
	public void editsAfterTheNewWindowGoThereAndTheOpenNetworkIsUnchanged() throws Exception {
		allowNewWindow();
		model.calls("Opening a new network.", Assistant.NEW_WINDOW, "{}")
				.calls("Adding Grass.", "add_node", "{'name': 'Grass', 'states': ['wet', 'dry']}")
				.text("Grass is in the new network.");
		Assistant.Turn turn = assistant.ask("Open a new network and build a small one with me.");

		assertEquals(1, opened);
		assertNotNull(created.getNetwork().getNode("Grass"));
		// the open network: same nodes, nothing added, no history
		assertNull(open.getNetwork().getNode("Grass"));
		assertEquals(1, open.getNetwork().getNodeCount());
		assertFalse(open.getUndoManager().canUndo());
		// the model heard that it worked
		JSONArray messages = model.requests.get(1).json().getJSONArray("messages");
		JSONObject result = messages.getJSONObject(messages.length() - 1);
		assertEquals("tool", result.getString("role"));
		assertTrue(result.getString("content"), result.getString("content").contains("\"ok\":true"));
		// the panel lists it as a step, and the change card undoes it in the new window
		assertEquals(Assistant.NEW_WINDOW, turn.getSteps().get(0).getTool());
		assertTrue(assistant.undo(turn.getChanges().get(0)));
		assertNull(created.getNetwork().getNode("Grass"));
	}

	/** A change made before the switch is still undone in the window it changed. */
	@Test
	public void aChangeBeforeTheSwitchUndoesInItsOwnWindow() throws Exception {
		allowNewWindow();
		model.calls(null, "add_node", "{'name': 'Sun', 'states': ['yes', 'no']}").text("Added Sun.");
		Assistant.Change sun = assistant.ask("Add Sun here.").getChanges().get(0);
		model.calls(null, Assistant.NEW_WINDOW, "{}").text("A new network is open.");
		assistant.ask("Now open a new network.");

		assertTrue(assistant.undo(sun));
		assertNull(open.getNetwork().getNode("Sun"));
		assertTrue(assistant.redo(sun));
		assertNotNull(open.getNetwork().getNode("Sun"));
		assertEquals(0, created.getNetwork().getNodeCount());
	}

	/**
	 * #1368: a change asks the window it ran in whether it is editable, not the current one. The
	 * open window here is in run mode and the new one is not.
	 */
	@Test
	public void aChangeIsEditableByItsOwnWindow() throws Exception {
		final boolean[] runMode = { false };
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(open, registry) {
					@Override
					public boolean isEditable() {
						return !runMode[0];
					}
				}, registry, null, Locale.ENGLISH, false);
		allowNewWindow();
		model.calls(null, "add_node", "{'name': 'Sun', 'states': ['yes', 'no']}").text("Added Sun.");
		Assistant.Change sun = assistant.ask("Add Sun here.").getChanges().get(0);
		model.calls(null, Assistant.NEW_WINDOW, "{}")
				.calls(null, "add_node", "{'name': 'Moon', 'states': ['yes', 'no']}").text("Done.");
		Assistant.Change moon = assistant.ask("Now open a new network with Moon.").getChanges().get(0);

		assertTrue(assistant.isEditable(sun));
		runMode[0] = true;
		assertFalse("the old window is in run mode", assistant.isEditable(sun));
		assertTrue("the new window is not", assistant.isEditable(moon));
	}

	/** A workspace that doesn't say otherwise allows changes (the default, #1368). */
	@Test
	public void workspacesAreEditableByDefault() {
		assertTrue(new SessionWorkspace(open, registry).isEditable());
	}

	/** When no window opens, the model is told, and the tools stay on the open network. */
	@Test
	public void noWindowIsAnErrorAndNothingMoves() throws Exception {
		assistant.setWindowOpener(() -> null);
		model.calls(null, Assistant.NEW_WINDOW, "{}").text("Please use File > New.");
		Assistant.Turn turn = assistant.ask("Open a new network.");

		assertFalse(turn.getSteps().get(0).isOk());
		JSONArray messages = model.lastMessages();
		String content = messages.getJSONObject(messages.length() - 1).getString("content");
		assertTrue(content, content.contains("not_opened"));
		model.calls(null, "add_node", "{'name': 'Sun', 'states': ['yes', 'no']}").text("Added.");
		assistant.ask("Then add Sun.");
		assertNotNull(open.getNetwork().getNode("Sun"));
	}

	/** A lesson's context survives the opener being set, and the other way round. */
	@Test
	public void lessonAndOpenerShareTheInstructions() throws Exception {
		assistant.setLesson("LESSON CONTEXT");
		allowNewWindow();
		model.text("Ok.");
		assistant.ask("Hi.");
		assertTrue(instructions().endsWith("LESSON CONTEXT"));
		assertTrue(instructions().contains("call " + Assistant.NEW_WINDOW));
	}

	/** #1274 C: the instructions say to place new nodes clear of the existing ones. */
	@Test
	public void instructionsAskToPlaceNodesClearOfTheOthers() {
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt.contains("clear of the others"));
	}
}
