package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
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
 * Tool names and JSON stay out of what the user reads (issue #1728, the Product designer's spec
 * on the issue). The three answers from Rommel's alpha 2 session are the test cases: each final
 * answer has no tool name and no "{".
 */
public class ToolMentionsTest {

	/** The three answers seen in Rommel's alpha 2 test (#1728), in the model's words. */
	static final String[] ALPHA2 = {
			"To see the result, call `show_in_window({\"evidence\": {\"Cloudy\": \"yes\"}})` and watch the bars.",
			"The bars don't show because the network isn't compiled. Use junction_tree to compile it.",
			"To find out why Rain rose, run evidence_impact on Rain with the evidence you set.", };

	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private final FakeTransport model = new FakeTransport();
	private Assistant assistant;
	private Collection<String> tools;

	@Before
	public void setUp() {
		run("new_network", "{'name': 'Weather'}");
		run("add_node", "{'name': 'Cloudy', 'states': ['yes', 'no']}");
		run("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		run("add_edge", "{'from': 'Cloudy', 'to': 'Rain'}");
		assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new SessionWorkspace(session, registry), registry, null, Locale.ENGLISH, false);
		tools = new java.util.ArrayList<String>();
		for (unbbayes.actions.Action action : registry.getActions()) {
			tools.add(action.getName());
		}
		tools.add(unbbayes.assistant.Workspace.SHOW);
	}

	private ActionResult run(String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(result.toString(), result.isOk());
		return result;
	}

	/** No tool name of {@code tools} and no brace in {@code text}. */
	private void assertPlain(String text) {
		assertEquals(text, Collections.emptyList(), ToolMentions.find(text, tools));
		assertFalse(text, text.contains("{"));
	}

	@Test
	public void theAlpha2AnswersAreFound() {
		assertEquals(Arrays.asList("show_in_window", "JSON"), ToolMentions.find(ALPHA2[0], tools));
		assertTrue(ToolMentions.find(ALPHA2[1], tools).contains("junction_tree"));
		assertTrue(ToolMentions.find(ALPHA2[2], tools).contains("evidence_impact"));
	}

	/** A plain word that is also a tool name is a mention only as code or a call. */
	@Test
	public void plainWordsAreNotMentions() {
		assertPlain("Your query is a good one: the probability of Rain is in the window.");
		assertEquals(Arrays.asList("query"), ToolMentions.find("Use `query` for that.", tools));
		assertEquals(Arrays.asList("query"), ToolMentions.find("Try query(Rain).", tools));
	}

	/** The last resort leaves plain words: no tool name, no JSON, nothing doubled. */
	@Test
	public void theAlpha2AnswersAreRewrittenIntoPlainWords() {
		for (String answer : ALPHA2) {
			String rewritten = ToolMentions.rewrite(answer, tools);
			assertPlain(rewritten);
			assertFalse(rewritten, rewritten.contains("  "));
		}
		assertEquals("To see the result, showing it in the window and watch the bars.",
				ToolMentions.rewrite(ALPHA2[0], tools));
		assertEquals("Here is the table:.", ToolMentions.rewrite("Here is the table: {\"Rain\": [0.2, 0.8]}.", tools));
		String clean = "I compiled the network; the bars show the beliefs.";
		assertEquals(clean, ToolMentions.rewrite(clean, tools));
	}

	/**
	 * The UI paths come from the desktop's own bundles, in English and Portuguese: every key
	 * exists in both, and the prompt's table has the label in the user's language.
	 */
	@Test
	public void uiPathsUseTheDesktopsLabels() {
		Locale pt = new Locale("pt", "BR");
		for (String[] row : ToolMentions.UI) {
			if (row[1] != null) {
				String en = ToolMentions.label(row[1], Locale.ENGLISH);
				assertFalse(row[1], en.isEmpty());
				assertNotEquals(row[1] + " is translated", en, ToolMentions.label(row[1], pt));
			}
		}
		assertTrue(ToolMentions.uiPaths(Locale.ENGLISH),
				ToolMentions.uiPaths(Locale.ENGLISH).contains("**Compile Bayesian Network**"));
		assertTrue(ToolMentions.uiPaths(pt), ToolMentions.uiPaths(pt).contains("**Compilar árvore de junção**"));
		String prompt = Assistant.systemPrompt(Locale.ENGLISH, false);
		assertTrue(prompt, prompt.contains("8. The user cannot call tools"));
		assertTrue(prompt, prompt.contains(ToolMentions.uiPaths(Locale.ENGLISH)));
	}

	/** An answer that names a tool is sent back once; a clean second answer is shown as it is. */
	@Test
	public void anAnswerWithAToolNameIsSentBackOnce() throws Exception {
		model.text(ALPHA2[1]).text("I compiled the network; the bars now show the beliefs.");
		Assistant.Turn turn = assistant.ask("Why are there no bars?");
		assertEquals("I compiled the network; the bars now show the beliefs.", turn.getText());
		assertEquals(2, model.requests.size());
		String note = model.lastMessages().getJSONObject(model.lastMessages().length() - 1).getString("content");
		assertTrue(note, note.startsWith("(UnBBayes: your reply was not shown to the user. It names tools"));
		assertTrue(note, note.contains("junction_tree"));
		assertTrue(turn.getRewritten().isEmpty());
	}

	/**
	 * Each of the three alpha 2 answers, given twice: the second is rewritten, recorded as
	 * answer_rewritten, and saved with the conversation (#1724).
	 */
	@Test
	public void anAnswerThatStillNamesToolsIsRewrittenAndLogged() throws Exception {
		for (String answer : ALPHA2) {
			model.text(answer).text(answer);
			Assistant.Turn turn = assistant.ask("Show me.");
			assertPlain(turn.getText());
			assertEquals(1, turn.getRewritten().size());
			JSONObject event = turn.getRewritten().get(0);
			assertEquals("answer_rewritten", event.getString("event"));
			assertEquals(answer, event.getString("original"));
			assertEquals(turn.getText(), event.getString("shown"));
		}
		ConversationLog log = new ConversationLog();
		log.user("Show me.");
		model.text(ALPHA2[0]).text(ALPHA2[0]);
		log.answer(assistant.ask("Show me."));
		File folder = Files.createTempDirectory("tool-mentions").toFile();
		AssistantSettings settings = AssistantSettings.of(Provider.OLLAMA, null);
		ConversationExport.Saved saved = new ConversationExport(log,
				ConversationExport.Info.of(settings, false, "test", Locale.ENGLISH), new ConversationExport.Parts(),
				null, null, settings).save(folder, "t");
		JSONObject json = new JSONObject(new String(Files.readAllBytes(saved.json.toPath()), "UTF-8"));
		JSONArray events = json.getJSONArray("entries").getJSONObject(1).getJSONArray("events");
		assertEquals("answer_rewritten", events.getJSONObject(0).getString("event"));
		String md = new String(Files.readAllBytes(saved.markdown.toPath()), "UTF-8");
		assertTrue(md, md.contains("**Rewritten by UnBBayes** (it named show_in_window, JSON)"));
	}

	/** A note that comes with tool calls can't be sent back, so it is put into plain words at once. */
	@Test
	public void aNoteWithToolCallsIsShownInPlainWords() throws Exception {
		model.calls("I'll call show_in_window now.", "show_in_window", "{}").text("The bars show the beliefs.");
		Assistant.Turn turn = assistant.ask("Show it.");
		List<String> notes = turn.getNotes();
		assertEquals(1, notes.size());
		assertPlain(notes.get(0));
		assertEquals(1, turn.getRewritten().size());
	}
	/**
	 * #1872: a question that names a tool gets an answer naming it, not sent back and not
	 * rewritten; the other tool names are still checked. Fails without {@code ToolMentions.asked}:
	 * the answer is sent back and the second one rewritten to "setting the evidence".
	 */
	@Test
	public void aQuestionNamingAToolGetsItsNameBack() throws Exception {
		String answer = "The `set_evidence` tool sets a finding on a node, for example X = yes.";
		model.text(answer);
		Assistant.Turn turn = assistant.ask("What does set_evidence do?");
		assertEquals(answer, turn.getText());
		assertEquals(1, model.requests.size());
		assertTrue(turn.getRewritten().isEmpty());
		// a tool the question did not name is still sent back
		model.text(ALPHA2[1]).text("I compiled the network.");
		assistant.ask("What does set_evidence do to the bars?");
		assertEquals(3, model.requests.size());
	}

	/** #1872: a question about the MCP server may be answered with every tool's name. */
	@Test
	public void aQuestionAboutTheMcpServerGetsToolNames() throws Exception {
		String answer = "The UnBBayes MCP server has `open_network`, `set_evidence`, `query` and `d_separated`.";
		model.text(answer);
		Assistant.Turn turn = assistant.ask("Which tools does the UnBBayes MCP server have?");
		assertEquals(answer, turn.getText());
		assertEquals(1, model.requests.size());
		assertTrue(turn.getRewritten().isEmpty());
	}

	/** {@code asked}: names as whole words, all of them for the MCP server or action layer, none for null. */
	@Test
	public void askedReadsTheQuestion() {
		List<String> tools = Arrays.asList("set_evidence", "query", "show_in_window");
		assertEquals(Collections.singleton("set_evidence"), ToolMentions.asked("Is set_evidence undoable?", tools));
		assertTrue(ToolMentions.asked("Is reset_evidence_all a tool?", tools).isEmpty());
		assertEquals(3, ToolMentions.asked("Quais ações a camada de ações tem?", tools).size());
		assertEquals(3, ToolMentions.asked("what does the action layer expose", tools).size());
		assertTrue(ToolMentions.asked("Why are there no bars?", tools).isEmpty());
		assertTrue(ToolMentions.asked(null, tools).isEmpty());
	}

	/** The Table tab is named with the desktop's own label, so the Portuguese prompt says Tabela (#1872). */
	@Test
	public void theTableTabUsesTheDesktopsLabel() {
		assertTrue(ToolMentions.uiPaths(Locale.ENGLISH).contains("in the **Table** tab"));
		String pt = ToolMentions.uiPaths(new Locale("pt", "BR"));
		assertTrue(pt, pt.contains("**Tabela**"));
		assertFalse(pt, pt.contains("**Table**"));
	}

	/**
	 * Under the Portuguese locale the whole UI sentence is Portuguese, not English around a
	 * Portuguese label (#1878), and every tool has its sentence in both languages.
	 */
	@Test
	public void uiPathsArePortugueseUnderThePortugueseLocale() {
		Locale pt = new Locale("pt", "BR");
		String paths = ToolMentions.uiPaths(pt);
		assertTrue(paths, paths.contains("- show_in_window: clique em **Compilar árvore de junção** na barra de ferramentas"));
		assertTrue(paths, paths.contains("selecione o nó para ver a tabela na aba **Tabela** e edite-a lá"));
		for (String english : new String[] { "click", "in the toolbar", "select the node", "then drag", "double-click" }) {
			assertFalse(english + " in " + paths, paths.contains(english));
		}
		java.util.ResourceBundle en = java.util.ResourceBundle.getBundle(ToolMentions.TEXT_BUNDLE, Locale.ENGLISH);
		java.util.ResourceBundle ptBundle = java.util.ResourceBundle.getBundle(ToolMentions.TEXT_BUNDLE, pt);
		for (String[] row : ToolMentions.UI) {
			assertNotEquals(row[0], en.getString("toolUi." + row[0]), ptBundle.getString("toolUi." + row[0]));
		}
		for (String tool : ToolMentions.PHRASED) {
			assertNotEquals(tool, en.getString("toolPhrase." + tool), ptBundle.getString("toolPhrase." + tool));
		}
	}

	/** The last-resort rewrite uses Portuguese phrases for a Portuguese user (#1878). */
	@Test
	public void theRewriteIsPortugueseUnderThePortugueseLocale() {
		Locale pt = new Locale("pt", "BR");
		String out = ToolMentions.rewrite("A rede está pronta: veja `show_in_window` e `query`.", tools, pt);
		assertEquals("A rede está pronta: veja a rede na janela e as probabilidades.", out);
		assertFalse(out, out.contains("showing"));
		// noun phrases in Portuguese: a gerund would not fit where the tool name stood
		assertFalse(out, out.contains("mostrando"));
		assertEquals("Vou usar a tabela.", ToolMentions.rewrite("Vou usar `get_cpt`.", tools, pt));
	}

	/**
	 * A tool name where a verb should be ("you should call show_in_window") is not spliced into
	 * "you should showing it in the window": that sentence is cut, the rest stays (#1878).
	 */
	@Test
	public void aToolNameWhereAVerbShouldBeCutsTheSentence() {
		String answer = "The network is built. You should call show_in_window to see the bars. Then try evidence.";
		assertEquals("The network is built. Then try evidence.", ToolMentions.rewrite(answer, tools));
		assertEquals("A rede está pronta. Depois teste uma evidência.", ToolMentions.rewrite(
				"A rede está pronta. Você deve chamar `show_in_window` para ver as barras. Depois teste uma evidência.",
				tools, new Locale("pt", "BR")));
		// a mention that is not in a verb's place is still rewritten, not cut
		assertEquals("I compiled it by showing it in the window.",
				ToolMentions.rewrite("I compiled it by `show_in_window`.", tools));
	}

	/**
	 * A Portuguese preposition before an inserted phrase contracts with its article (#1878):
	 * de, em, por and a, a capital one keeps its capital, "em uma" stays, and the model's own
	 * "de a" elsewhere is not touched.
	 */
	@Test
	public void portuguesePrepositionsContractBeforeAnInsertedPhrase() {
		Locale pt = new Locale("pt", "BR");
		assertEquals("Depois da compilação da rede, veja.", ToolMentions.rewrite("Depois de `compile`, veja.", tools, pt));
		assertEquals("Pense na rede na janela.", ToolMentions.rewrite("Pense em `show_in_window`.", tools, pt));
		assertEquals("Comece pelo preenchimento da tabela.", ToolMentions.rewrite("Comece por `set_cpt`.", tools, pt));
		assertEquals("Volte à tabela.", ToolMentions.rewrite("Volte a `get_cpt`.", tools, pt));
		assertEquals("Volte ao impacto das evidências.", ToolMentions.rewrite("Volte a `evidence_impact`.", tools, pt));
		assertEquals("Da compilação da rede vem tudo.", ToolMentions.rewrite("De `compile` vem tudo.", tools, pt));
		// the model's own text is left alone, and "em uma" is not a contraction
		assertEquals("Gosto de a ver assim, em uma tabela sugerida.",
				ToolMentions.rewrite("Gosto de a ver assim, em `suggest_cpt`.", tools, pt));
	}

	/** A "." inside a number does not end a sentence, so a cut leaves no fragment ("5 is high.") (#1878). */
	@Test
	public void aCutKeepsNumbersWhole() {
		assertEquals("The prior is 0.5 here. Then try evidence.", ToolMentions.rewrite(
				"The prior is 0.5 here. With 0.5 you should call show_in_window to see it. Then try evidence.", tools));
		// contractions are for Portuguese only: English keeps "a" and "de" as they are
		assertEquals("Try a a suggested table.", ToolMentions.rewrite("Try a `suggest_cpt`.", tools));
		// "to" alone no longer cuts: the mention is rewritten in place
		assertEquals("Go to the probabilities.", ToolMentions.rewrite("Go to `query`.", tools));
	}
}
