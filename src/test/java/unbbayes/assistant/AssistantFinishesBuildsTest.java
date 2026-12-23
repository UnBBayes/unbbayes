package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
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
 * The assistant, not the model, decides when a build is done (#3069). With qwen3.5:9b, 7 of 10
 * runs of the tutorial's request stopped before the network worked, in four ways: a question
 * about the numbers, a promise with no tool call, numbers only in the text, and a tool call that
 * Ollama could not read. Each is scripted here.
 */
public class AssistantFinishesBuildsTest {

	private static final String ASK = "Build me a network for why the grass is wet: rain or the sprinkler.";
	private static final String MALFORMED = "{\"error\": {\"message\": \"XML syntax error on line 12: "
			+ "element <function> closed by </parameter>\"}}";
	private static final String[] NODES = { "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}", "add_node",
			"{'name': 'WetGrass', 'states': ['yes', 'no']}", "add_edge", "{'from': 'Rain', 'to': 'WetGrass'}" };
	private static final String RAIN = "{'node': 'Rain', 'probabilities': [0.2, 0.8], 'source': 'llm'}";
	private static final String WET = "{'node': 'WetGrass', 'probabilities': [[0.9, 0.1], [0.1, 0.9]], 'source': 'llm'}";

	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private final FakeTransport model = new FakeTransport();
	private Assistant assistant;

	@Before
	public void setUp() {
		run("new_network", "{'name': 'Sprinkler'}");
		assistant = assistant(Locale.ENGLISH);
	}

	private Assistant assistant(Locale locale) {
		return new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry, null, locale, false);
	}

	private JSONObject run(String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(result.toString(), result.isOk());
		return result.getData();
	}

	/** The last message sent to the model: a note, when it was sent back. */
	private String lastSent() {
		JSONArray sent = model.lastMessages();
		return sent.getJSONObject(sent.length() - 1).optString("content");
	}

	private void assertWorks(Assistant.Turn turn) {
		assertTrue("compiled", session.isCompiled());
		assertEquals("[]", run("describe_network", "{}").getJSONArray("defaultTables").toString());
		assertEquals(1, turn.getShown().size());
		List<Assistant.Change> changes = turn.getChanges();
		assertEquals("arranged, as its own step", "layout_network",
				changes.get(changes.size() - 1).getCalls().get(0).getName());
	}

	/** Ending 1: it suggests numbers and asks. The note names the tables and keeps the source honest. */
	@Test
	public void aQuestionAboutTheNumbersIsSentBack() throws Exception {
		model.calls(null, NODES).text("I suggest these for Rain and WetGrass. Shall I use them?")
				.calls(null, "set_cpt", RAIN, "set_cpt", WET, "show_in_window", "{}").text("Built. Anything to change?");
		Assistant.Turn turn = assistant.ask(ASK);
		assertWorks(turn);
		assertEquals("Built. Anything to change?", turn.getText());
		String note = model.requests.get(2).json().getJSONArray("messages").toString();
		assertTrue(note, note.contains("still have no table: Rain, WetGrass"));
		assertTrue(Assistant.BUILD_NOTE.contains("never another source for a number you chose"));
	}

	/** Ending 2: every table is in, and it only announces a step. The assistant arranges and shows it. */
	@Test
	public void aPromiseAfterTheTablesIsFinishedByTheAssistant() throws Exception {
		model.calls(null, NODES).calls(null, "set_cpt", RAIN, "set_cpt", WET)
				.text("Let me get the current table structure first.").text("Built. Anything to change?");
		Assistant.Turn turn = assistant.ask(ASK);
		assertWorks(turn);
		assertEquals("Built. Anything to change?", turn.getText());
		assertTrue(lastSent(), lastSent().contains("arranged, compiled and shown") && lastSent().contains("posteriors"));
	}

	/** Ending 3: numbers only in the text, more than once: each time it is sent back with what is left. */
	@Test
	public void numbersInTheTextAreSentBackUntilTheTablesAreIn() throws Exception {
		model.calls(null, NODES).text("Rain is 20%, WetGrass 90% with rain.").calls(null, "set_cpt", RAIN)
				.text("WetGrass: 90% with rain, 10% without.").calls(null, "set_cpt", WET).text("Done!")
				.text("Built. Anything to change?");
		assertWorks(assistant.ask(ASK));
		String sent = model.requests.get(4).json().getJSONArray("messages").toString();
		assertTrue(sent, sent.contains("still have no table: WetGrass."));
	}

	/** Ending 4: Ollama can't read the call, nor the retry. The build goes on from where it was. */
	@Test
	public void aToolCallThatCannotBeReadDoesNotEndTheBuild() throws Exception {
		model.calls(null, NODES).reply(500, MALFORMED).reply(500, MALFORMED)
				.calls(null, "set_cpt", RAIN, "set_cpt", WET, "show_in_window", "{}").text("Built. Anything to change?");
		assertWorks(assistant.ask(ASK));
		String sent = model.requests.get(3).json().getJSONArray("messages").toString();
		assertTrue(sent, sent.contains("could not be read"));
	}

	/** When it never can be read, the turn ends in plain words, with the tables that are missing. */
	@Test
	public void unreadableToTheEndSaysWhatIsMissing() throws Exception {
		model.calls(null, NODES);
		for (int i = 0; i < 2 * (BuildProgress.MAX_TRIES + 1); i++) {
			model.reply(500, MALFORMED);
		}
		String text = assistant.ask(ASK).getText();
		assertTrue(text, text.startsWith("The model wrote a step that Ollama could not read"));
		assertTrue(text, text.endsWith("These nodes still need their tables: Rain, WetGrass."));
	}

	/** The tries are limited, and then the answer names the missing tables, in the user's language. */
	@Test
	public void afterTheLastTryTheAnswerNamesTheMissingTables() throws Exception {
		assistant = assistant(new Locale("pt", "BR"));
		model.calls(null, NODES);
		for (int i = 0; i <= BuildProgress.MAX_TRIES; i++) {
			model.text("Posso usar esses valores?");
		}
		Assistant.Turn turn = assistant.ask("Monte uma rede para o porquê de a grama estar molhada: chuva ou o irrigador.");
		assertEquals("Posso usar esses valores?\n\nA rede não está pronta. Estes nós ainda precisam das tabelas: "
				+ "Rain, WetGrass.", turn.getText());
		assertEquals(BuildProgress.MAX_TRIES + 2, model.requests.size());
	}

	/** Stop works between the tries: no more requests, and no layout or window by the assistant. */
	@Test
	public void stopEndsTheTries() throws Exception {
		final Assistant[] holder = new Assistant[1];
		Transport stopping = (method, url, headers, body, timeout) -> {
			if (model.requests.size() == 2) {
				holder[0].stop();
			}
			return model.send(method, url, headers, body, timeout);
		};
		holder[0] = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), stopping),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
		model.calls(null, NODES).text("Shall I use these?").text("Shall I?").text("never sent");
		assertTrue(holder[0].ask(ASK).getShown().isEmpty());
		assertEquals(3, model.requests.size());
	}

	/** A table set to equal numbers on purpose is filled in, also where the window lists it as a default. */
	@Test
	public void equalNumbersSetOnPurposeCount() {
		BuildProgress build = new BuildProgress();
		JSONObject window = new JSONObject("{\"defaultTables\": [\"Coin\", \"Win\"]}");
		assertEquals(Arrays.asList("Coin", "Win"), build.missing(window));
		build.edited(call("set_cpt", "{'node': 'coin', 'probabilities': [0.5, 0.5]}"));
		build.edited(call("set_cpt", "{'node': 'Win', 'partial': true, 'rows': []}"));
		assertEquals(Arrays.asList("Win"), build.missing(window));
		build.edited(call("add_edge", "{'from': 'Day', 'to': 'Coin'}")); // its table was made again
		assertEquals(Arrays.asList("Coin", "Win"), build.missing(window));
	}

	private static List<ChatClient.ToolCall> call(String tool, String args) {
		return Arrays.asList(new ChatClient.ToolCall("1", tool, new JSONObject(args.replace('\'', '"'))));
	}

	/** A user who wants a say in the numbers still gets asked: the question ends the turn. */
	@Test
	public void aUserWhoWantsToGiveTheNumbersIsAsked() throws Exception {
		model.calls(null, NODES).text("How often does it rain?");
		assertEquals("How often does it rain?",
				assistant.ask("Build me a network for wet grass. I'll give you the numbers.").getText());
		assertFalse(session.isCompiled());
	}

	/** Step by step and lessons keep their own pace. */
	@Test
	public void lessonsAreLeftAlone() throws Exception {
		assistant.setLesson("LESSON");
		model.calls(null, NODES).text("How often does it rain?");
		assertEquals("How often does it rain?", assistant.ask(ASK).getText());
	}

	/** With nothing built yet, a question about the topic is fair. */
	@Test
	public void aQuestionBeforeAnyNodeIsShown() throws Exception {
		model.text("What is it about?");
		assertEquals("What is it about?", assistant.ask("Build me a network.").getText());
		assertNull(assistant.getPending());
	}

	/** A build that did it all is not touched: the layout is added before the window, with no extra request. */
	@Test
	public void aCompleteBuildCostsNoExtraRequest() throws Exception {
		model.calls(null, NODES).calls(null, "layout_network", "{}")
				.calls(null, "set_cpt", RAIN, "set_cpt", WET, "show_in_window", "{}").text("Built.");
		assertEquals("Built.", assistant.ask(ASK).getText());
		assertEquals(4, model.requests.size());
		assertTrue(session.isCompiled());
	}

	@Test
	public void requestsThatLeaveTheNumbersToTheAssistant() {
		for (String yes : new String[] { ASK, "Create a network about flight delays",
				"Can you build a network for a car that won't start?",
				"Build me a network from scratch about flights. I don't have any numbers, so use your best judgment.",
				"I need a Bayesian network for flu, fever and cough",
				"Monte uma rede para o porquê de a grama estar molhada: chuva ou o irrigador.",
				"Crie uma rede do zero sobre atrasos de voo", "Abra uma rede nova e monte uma sobre gripe" }) {
			assertTrue(yes, BuildProgress.isRequest(yes));
		}
		for (String no : new String[] { null, "Hello", "How do I build a network?", "Now open a new network with Moon.", "Add a node Rain to the network",
				"Build this with me, step by step: Rain causes WetGrass.", "Teach me to build a small network",
				"Build a network for wet grass, but ask me for the numbers", "Build a network. I\u2019ll give you the numbers.",
				"Build a network and let me check the tables before you compile", "Build a network with my own numbers",
				"Build just the structure of a network for flu", "Build a network without numbers",
				"Create a moderate network for me, like a live tutorial: explain each step as you build it",
				"Como monto uma rede?", "Monte uma rede passo a passo", "Monte uma rede comigo sobre gripe",
				"Monte uma rede; eu quero dar os números", "Monte só a estrutura de uma rede", "Crie um nó Chuva na rede" }) {
			assertFalse(no, BuildProgress.isRequest(no));
		}
	}
}
