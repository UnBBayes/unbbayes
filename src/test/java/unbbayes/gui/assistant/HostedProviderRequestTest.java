package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.assistant.Assistant;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.ChatClient;
import unbbayes.assistant.DocsSearch;
import unbbayes.assistant.Provider;
import unbbayes.assistant.Workspace;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * What leaves the computer with a hosted provider (#1062). The user page "Use a hosted model"
 * ({@code docs/user-guide/assistant-hosted.md}) promises what is sent, when and to whom; each test here
 * holds one of those promises, on a real editor window with a scripted model. If one fails, the page
 * needs the same change as the code.
 */
public class HostedProviderRequestTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Not a real key: only to see where it goes. */
	private static final String KEY = "test-key-not-real";
	private static final String DOCS = "https://docs.example/unbbayes/";

	/** One request, as the transport gets it. */
	private static final class Sent {
		final String method;
		final String url;
		final Map<String, String> headers;
		final String body;

		Sent(String method, String url, Map<String, String> headers, String body) {
			this.method = method;
			this.url = url;
			this.headers = headers;
			this.body = body;
		}
	}

	private final List<Sent> sent = new ArrayList<Sent>();
	private final ScriptedTransport model = new ScriptedTransport() {
		@Override
		public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
				throws IOException {
			sent.add(new Sent(method, url, headers, body));
			return super.send(method, url, headers, body, timeoutMs);
		}
	};
	private File file;
	private Assistant assistant;
	private NetworkWindow window;

	@Before
	public void setUp() throws Exception {
		file = new File(getClass().getResource("/ChestClinic2.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		SwingUtilities.invokeAndWait(() -> window = new NetworkWindow(net));
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.GEMINI, KEY), model);
		client.setStreaming(true); // as the panel does
		assistant = new Assistant(client, new EditorWorkspace(window, ActionRegistry.standard()),
				ActionRegistry.standard(), new DocsSearch(DOCS, model), Locale.ENGLISH);
	}

	private List<Sent> chats() {
		List<Sent> ret = new ArrayList<Sent>();
		for (Sent s : sent) {
			if (s.url.endsWith("/chat/completions")) {
				ret.add(s);
			}
		}
		return ret;
	}

	/**
	 * No model service hears from the panel before the user chooses it, saves a key and sends a
	 * message (also #2906). Until then the only request asks Ollama, on this computer, which models
	 * it has. The question names nodes, so it needs no docs search.
	 */
	@Test
	public void nothingIsSentBeforeTheFirstMessage() throws Exception {
		String question = "Is Smoker a cause of Bronchitis?";
		model.ollamaModels = null; // Ollama isn't running
		File settings = folder.newFolder();
		AssistantPanel[] made = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(this::target, settings, model, Locale.ENGLISH));
		AssistantPanel panel = made[0];
		assertNull("nothing is chosen", panel.selectedProviderForTest());
		SwingUtilities.invokeAndWait(() -> panel.sendForTest(question)); // the chat is hidden: force it
		settle(panel);
		assertOnlyOllamaWasAsked();

		SwingUtilities.invokeAndWait(() -> {
			panel.selectProviderForTest(Provider.GEMINI);
			panel.keyFieldForTest().setText(KEY);
			panel.saveSetupForTest();
		});
		settle(panel);
		assertEquals("the key is saved", KEY, AssistantSettings.load(settings).getApiKey());
		assertOnlyOllamaWasAsked();

		model.text("Yes.");
		int before = sent.size();
		SwingUtilities.invokeAndWait(() -> panel.sendForTest(question));
		settle(panel);
		assertEquals("the message", before + 1, sent.size());
		assertEquals("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", sent.get(before).url);
	}

	private AssistantPanel.Target target() {
		return new AssistantPanel.Target() {
			public Object getKey() {
				return window;
			}

			public String getName() {
				return "ChestClinic2";
			}

			public Workspace getWorkspace() {
				return new EditorWorkspace(window, ActionRegistry.standard());
			}
		};
	}

	private void assertOnlyOllamaWasAsked() {
		assertFalse("the panel uses this transport", sent.isEmpty());
		for (Sent request : sent) {
			assertTrue(request.url, request.url.startsWith("http://localhost:11434/"));
			assertEquals("GET", request.method);
			assertNull(request.body);
		}
	}

	/** Waits for the panel's background call and the Swing thread to finish. */
	private static void settle(AssistantPanel panel) throws Exception {
		boolean[] busy = { true };
		for (int i = 0; i < 1000 && busy[0]; i++) {
			SwingUtilities.invokeAndWait(() -> busy[0] = panel.isBusy());
			if (busy[0]) {
				Thread.sleep(10);
			}
		}
		assertFalse("the assistant did not finish", busy[0]);
		SwingUtilities.invokeAndWait(() -> {
			// what the call queued has run
		});
	}

	@Test
	public void aMessageGoesOnlyToTheProviderWithTheKeyInAHeader() throws Exception {
		model.text("Hello.");
		assistant.ask("Is Smoker a cause of Bronchitis?"); // names nodes: no docs search
		assertEquals(1, sent.size());
		Sent request = sent.get(0);
		assertEquals("POST", request.method);
		assertEquals("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", request.url);
		assertEquals("only the key's header is added", 1, request.headers.size());
		assertEquals("Bearer " + KEY, request.headers.get("Authorization"));
		assertFalse("the key is not in the body", request.body.contains(KEY));
		assertEquals(new HashSet<String>(Arrays.asList("model", "messages", "tools", "stream")),
				new JSONObject(request.body).keySet());
	}

	@Test
	public void theNetworkIsSentWhenTheModelReadsItAndWithoutItsPath() throws Exception {
		model.calls("I'll look.", "describe_network", "{}", "get_cpt", "{'node': 'Bronchitis'}").text("Done.");
		assistant.ask("Is Smoker a cause of Bronchitis?");
		assertEquals(2, chats().size());
		JSONArray first = new JSONObject(chats().get(0).body).getJSONArray("messages");
		assertEquals("the instructions and the question", 2, first.length());
		assertFalse("no node the user didn't name", first.toString().contains("Dyspnoea"));

		String second = new JSONObject(chats().get(1).body).getJSONArray("messages").toString();
		assertTrue("the whole network's structure", second.contains("Dyspnoea"));
		assertTrue("the table it asked for", second.contains("get_cpt"));
		assertTrue("the question again, with each request", second.contains("Is Smoker a cause of Bronchitis?"));
		for (Sent request : chats()) {
			assertFalse("the file's folder", request.body.contains(file.getParent()));
			assertFalse("the file's name", request.body.contains(file.getName()));
			assertFalse("the home folder", request.body.contains(System.getProperty("user.home")));
		}
	}

	@Test
	public void theDocsSearchSendsNeitherTheQuestionNorTheKey() throws Exception {
		model.text("Use the File menu.");
		assistant.ask("How do I save my work?");
		assertEquals(2, sent.size());
		Sent docs = sent.get(0);
		assertEquals("GET", docs.method);
		assertEquals("the same address for every question", DOCS + "search/search_index.json", docs.url);
		assertTrue(docs.headers.isEmpty());
		assertNull(docs.body);
	}
}
