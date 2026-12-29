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
	private static final String WET = "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.1, 0.9]}], 'source': 'llm'}";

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

	/**
	 * The conversation of the review of #3103: "don't invent" keeps the question, and nothing is
	 * filled in behind the user's back.
	 */
	@Test
	public void aUserWhoForbidsInventedNumbersIsAsked() throws Exception {
		model.calls(null, NODES).text("How common is flu?");
		assertEquals("How common is flu?",
				assistant.ask("Build a network for flu, but don't invent any probabilities.").getText());
		assertEquals(2, model.requests.size());
		assertEquals(2, run("describe_network", "{}").getJSONArray("defaultTables").length());
	}

	/** The conversation of its second review: "you choose" was about the nodes. */
	@Test
	public void choosingTheNodesDoesNotHandOverTheNumbers() throws Exception {
		model.calls(null, NODES).text("How common is flu?");
		assertEquals("How common is flu?",
				assistant.ask("Build a network for flu. You choose the nodes and I provide the probabilities.").getText());
		assertEquals(2, run("describe_network", "{}").getJSONArray("defaultTables").length());
	}

	/** The conversations of its third review: other words for numbers, none at hand, and a limit. */
	@Test
	public void numbersThatComeFromElsewhereAreAskedFor() throws Exception {
		for (String ask : new String[] { "Build a network for flu. The prevalence is in the paper.",
				"Build a network for flu. I don't have the numbers, my colleague does.",
				"Build a network for flu. You choose the numbers that are missing from the paper." }) {
			setUp();
			int before = model.requests.size();
			model.calls(null, NODES).text("How common is flu?");
			assertEquals(ask, "How common is flu?", assistant.ask(ask).getText());
			assertEquals(ask, 2, model.requests.size() - before);
			assertEquals(ask, 2, run("describe_network", "{}").getJSONArray("defaultTables").length());
		}
	}

	/** At the round limit, a build with all its tables is still arranged and shown, without the model. */
	@Test
	public void aBuildWithAllItsTablesIsShownAtTheRoundLimit() throws Exception {
		model.calls(null, NODES).calls(null, "set_cpt", RAIN, "set_cpt", WET);
		for (int i = 2; i < Assistant.MAX_ROUNDS; i++) {
			model.calls(null, "describe_network", "{}");
		}
		model.text("I ran out of steps.");
		Assistant.Turn turn = assistant.ask(ASK);
		assertWorks(turn);
		assertEquals("I ran out of steps.", turn.getText());
	}

	@Test
	public void requestsThatLeaveTheNumbersToTheAssistant() {
		assertRequests(true, ASK, "Create a network about flight delays", "Build me a network", "Make a network for flu.",
				"Can you build a network for a car that won't start?", "I want to build a network for flu",
				"I need a Bayesian network for flu, fever and cough", "I'd like a network about credit risk",
				"Build a network for whether I'm late: oversleeping or traffic. Then show me it working.",
				"Build me a network from scratch about whether my flight will be delayed: bad weather and a late incoming "
						+ "plane both cause delays. I don't have any numbers, so use your best judgment.",
				"Build a network for flu; you choose the numbers", "Build a network for flu and use your best guess for the tables",
				"Build a network about data breaches", "Build me a network from scratch for lung cancer risk: Smoking, Pollution "
						+ "and a family history of cancer all raise the chance of LungCancer, each with states yes and no. I don't "
						+ "have any numbers, so use your best judgment.", // the evaluation's hands-build-11 (#2271)
				"Monte uma rede sobre câncer: fumar aumenta a chance de câncer",
				"Build a network for flu; a vaccine lowers the chance of flu", "Monte uma rede sobre gripe; a vacina reduz a chance de gripe",
				"Build a network for flu.\nYou choose the numbers\nThank you",
				"Build a network for flu with your estimates for the tables",
				"Monte uma rede sobre gripe usando suas próprias estimativas", "Build a network for flu. I have no data, so estimate the probabilities.",
				"Build a network for flu with your own estimates",
				"Monte uma rede para o porquê de a grama estar molhada: chuva ou o irrigador.",
				"Crie uma rede do zero sobre atrasos de voo", "Abra uma rede nova e monte uma sobre gripe",
				"Quero uma rede sobre gripe e febre", "Crie uma rede sobre gripe. Não tenho números, use suas estimativas.",
				"Monte uma rede sobre gripe e você escolhe os números");
	}

	/** In all of these the user keeps the numbers or the pace, wants to learn, or wants less than a network. */
	@Test
	public void requestsThatKeepSomethingForTheUser() {
		assertRequests(false, null, "Hello", "How do I build a network?", "Now open a new network with Moon.",
				"Como monto uma rede?");
		// gives or guards the numbers (the first ones from the review of #3103)
		assertRequests(false, "Build a network for flu. What numbers do you need from me?",
				"Build a network for flu, but don't invent any probabilities.",
				"Build a network for flu. I have the numbers for each table.", "Crie uma rede sobre gripe, mas não invente números.",
				"Build a network for flu and ask for the probabilities", "Build a network for flu, asking me about each table",
				"Build a network for flu but don't make up numbers", "Build a network for flu and don't guess the numbers",
				"Build a network for flu. I'm going to give you the probabilities", "Build a network for flu. I will send the probabilities next",
				"Build a network for flu using my probabilities", "Build a network for flu. Use only the numbers I give you",
				"Build a network for flu. Wait for my approval on the numbers", "Build a network for flu; show me the numbers so I can approve them",
				"Monte uma rede sobre gripe. Eu tenho os números", "Monte uma rede sobre gripe. Eu te dou os números",
				"Monte uma rede sobre gripe. Vou te passar as probabilidades", "Monte uma rede sobre gripe perguntando cada tabela",
				"Build a network. I\u2019ll give you the numbers.", "Build a network with my own numbers",
				"Build a network and let me check the tables before you compile", "Monte uma rede; eu quero dar os números",
				"Build a network for flu, but don't make anything up", "Monte uma rede sobre gripe sem inventar nada",
				"Build a network where 30% of days are rainy", "Build a network for flu. P(flu) is 0.1",
				"Build a network for flu; flu hits 1 in 10 people", "Build a network for flu; my doctor will send the rates", "Build a network for flu. What do you need from me?",
				"I don't have the numbers yet. Build a network for flu and ask me for each one.");
		// "you choose" something else, "your" numbers not handed over, not yet (second review of #3103)
		assertRequests(false, "Build a network for flu. You choose the nodes and I provide the probabilities.",
				"Build a network for flu. You choose the nodes, the probabilities are mine",
				"Build a network for flu. You pick the variables and I provide the probabilities",
				"Build a network for flu. You decide the structure, the numbers come from our study",
				"Monte uma rede sobre gripe. Você escolhe os nós, as probabilidades são minhas",
				"Monte uma rede sobre gripe. Você define a estrutura e eu passo os números",
				"Build a network for flu. You choose the structure and leave the tables empty",
				"Build a network for flu. You choose the nodes. No numbers yet.",
				"Build a network for flu. Show me your estimates before setting them",
				"Build a network for flu. Your numbers are usually wrong, so take mine",
				"Build a network for flu. I don't have the numbers yet, they arrive tomorrow",
				"Build a network for flu. I don't have the numbers here, my colleague does",
				"Monte uma rede sobre gripe. Não tenho os números ainda, chegam amanhã", "Build a network for flu from my data",
				"Build a network for flu. I have data", "Monte uma rede sobre gripe. Tenho os dados",
				"Build a network for flu. You choose the numbers for rain, I have the others",
				"Build a network for flu. Show me your estimates");
		// handed over in part, or for something else
		assertRequests(false, "Build a network for flu; you pick the states, and the table for Fever comes from a paper",
				"Build a network for flu using your numbers only where I say so",
				"Build a network for flu. Use your judgment for the nodes; the tables are in my spreadsheet",
				"Build a network for flu. Use your judgment for the structure. The probabilities will follow.",
				"Build a network for flu. I don't have the numbers at the moment", "Build a network for flu. I don't have all the numbers",
				"Build a network for flu. I don't have the numbers for Fever, only for Cough",
				"Monte uma rede sobre gripe. Use seu critério para os nós; os números virão depois",
				"Monte uma rede sobre gripe. Não tenho todos os números",
				"Monte uma rede sobre gripe, use suas estimativas só para a febre");
		// other words for numbers, numbers someone else has, open-ended limits (third review of #3103)
		assertRequests(false, "Build a network for flu; the likelihoods are in my spreadsheet",
				"Build a network for flu; the chance of flu is one in ten", "Build a network for flu; flu hits 1/20 of us",
				"Build a network for flu and tell me how common each cause is", "Build a network for flu; 1 of 10 people get it",
				"Monte uma rede sobre gripe; a prevalência está no artigo", "Monte uma rede sobre gripe; uma em dez pessoas pega",
				"Monte uma rede sobre gripe. Não tenho os números, a Ana vai mandar", "Build a network for flu. I don't have any numbers.",
				"Build a network for flu. You choose the numbers unless I say otherwise",
				"Build a network for flu. You choose the numbers once I agree",
				"Build a network for flu and tell me when you set the probabilities",
				"Build a network for flu. You choose the numbers, except for Fever",
				"Monte uma rede sobre gripe. Você escolhe os números que faltam no artigo");
		// "the chance of" alone is a number, and so is a cause with an amount
		assertRequests(false, "Build a network for flu. The chance of flu is in the paper.",
				"Monte uma rede sobre gripe. A chance de gripe está no artigo.",
				"Build a network for lung cancer: smoking raises the chance of cancer by half",
				"Build a network for flu; crowds raise the chance of flu to one in ten",
				"Build a network for flu; crowds raise the chance of flu, and the numbers are in the paper",
				"Build a network for flu; crowds double the chance of flu",
				"Monte uma rede sobre gripe; multidões aumentam a chance de gripe em 20 pontos");
		// their own pace
		assertRequests(false, "Build this with me, step by step: Rain causes WetGrass.", "Build a network for flu, one table at a time",
				"Build a network for flu and go through the tables one by one", "Monte uma rede sobre gripe, uma tabela de cada vez",
				"Monte uma rede passo a passo", "Monte uma rede comigo sobre gripe");
		// to learn
		assertRequests(false, "Teach me to build a small network", "Show me how to build a network", "I want to learn to build a network",
				"I want to build a network, can you guide me?", "Explain how to build a Bayesian network", "Me ensina a montar uma rede",
				"Me mostra como montar uma rede", "Quero aprender a montar uma rede", "Explique como montar uma rede",
				"Create a moderate network for me, like a live tutorial: explain each step as you build it");
		// no tables, or only parts
		assertRequests(false, "Build a network for flu. We'll fill in the tables later", "Build a network for flu with just nodes and arrows",
				"Monte uma rede sobre gripe e deixe as tabelas vazias", "Build just the structure of a network for flu",
				"Build a network without numbers", "Monte só a estrutura de uma rede", "Add a node Rain to the network",
				"Add nodes Rain and Snow to the network", "Add two new nodes to the network", "Crie um nó Chuva na rede");
	}

	private static void assertRequests(boolean expected, String... texts) {
		for (String text : texts) {
			assertEquals(text, expected, BuildProgress.isRequest(text));
		}
	}
}
