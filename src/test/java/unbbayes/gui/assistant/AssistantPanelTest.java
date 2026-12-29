package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.SwingUtilities;

import java.util.prefs.Preferences;

import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.assistant.Assistant;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.ChatClient;
import unbbayes.assistant.Provider;
import unbbayes.assistant.SessionWorkspace;
import unbbayes.assistant.Workspace;

/** Tests the assistant panel (issue #489) with a scripted model; runs headless. */
public class AssistantPanelTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final ScriptedTransport model = new ScriptedTransport();
	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private Preferences savedPreferences;
	private Preferences testPreferences;

	/** Each test gets its own preferences, so the user's "Step by step" choice does not leak in. */
	@Before
	public void ownPreferences() {
		savedPreferences = AssistantWindow.preferences;
		testPreferences = Preferences.userRoot().node("unbbayes-test/assistant-panel-" + System.nanoTime());
		AssistantWindow.preferences = testPreferences;
	}

	@After
	public void restorePreferences() throws Exception {
		AssistantWindow.preferences = savedPreferences;
		testPreferences.removeNode();
	}

	/** A target on a plain session, always editable. */
	private AssistantPanel.Targets sessionTarget() {
		final SessionWorkspace workspace = new SessionWorkspace(session, registry);
		return new AssistantPanel.Targets() {
			public AssistantPanel.Target current() {
				return new AssistantPanel.Target() {
					public Object getKey() {
						return session;
					}

					public String getName() {
						return "Flu";
					}

					public Workspace getWorkspace() {
						return workspace;
					}
				};
			}
		};
	}

	private void run(String action, String args) {
		ActionResult r = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(r.toString(), r.isOk());
	}

	/** Waits for the panel's background call and the Swing thread to finish. */
	private static void settle(AssistantPanel panel) throws Exception {
		for (int i = 0; i < 500; i++) {
			final boolean[] busy = new boolean[1];
			SwingUtilities.invokeAndWait(() -> busy[0] = panel.isBusy());
			if (!busy[0]) {
				SwingUtilities.invokeAndWait(() -> {
				});
				return;
			}
			Thread.sleep(10);
		}
		throw new AssertionError("the assistant did not finish");
	}

	private AssistantPanel panel(File settings) throws Exception {
		final AssistantPanel[] ret = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> ret[0] = new AssistantPanel(sessionTarget(), settings, model, Locale.ENGLISH));
		return ret[0];
	}

	@Test
	public void bundlesHaveTheSameKeys() {
		ResourceBundle en = ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources", Locale.ENGLISH);
		ResourceBundle pt = ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources",
				new Locale("pt"));
		assertEquals(keys(en), keys(pt));
		assertEquals("Aplicar", pt.getString("apply"));
		for (Provider p : Provider.values()) {
			assertNotNull(en.getString("provider." + p.name()));
		}
	}

	private static Set<String> keys(ResourceBundle bundle) {
		Set<String> ret = new HashSet<String>();
		for (Enumeration<String> e = bundle.getKeys(); e.hasMoreElements();) {
			ret.add(e.nextElement());
		}
		return ret;
	}

	/** With only llama3.2, no service is chosen, and the note says which model to get. It can still be typed (#3470). */
	@Test
	public void aModelThatIsTooWeakIsNotChosenForTheUser() throws Exception {
		model.ollamaModels = Arrays.asList("llama3.2:latest");
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			File settings = folder.newFolder();
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, model, locale));
			AssistantPanel panel = made[0];
			assertNull(panel.selectedProviderForTest());
			SwingUtilities.invokeAndWait(() -> {
				for (int i = 0; i < 2; i++) { // before and after choosing Ollama
					String shown = panel.setupTextsForTest();
					assertTrue(shown, shown.contains(locale == Locale.ENGLISH
							? "Ollama is running with: llama3.2:latest. The assistant needs a larger model. In a terminal: ollama pull qwen3.5:9b"
							: "O Ollama está rodando com: llama3.2:latest. O assistente precisa de um modelo maior. Num terminal: ollama pull qwen3.5:9b"));
					panel.selectProviderForTest(Provider.OLLAMA);
				}
				panel.saveSetupForTest();
				assertFalse("no model: not saved", new File(settings, AssistantSettings.FILE_NAME).exists());
				panel.modelFieldForTest().setText("llama3.2");
				panel.saveSetupForTest();
			});
			settle(panel);
			assertEquals("llama3.2", AssistantSettings.load(settings).getModel());
		}
	}

	@Test
	public void setupSavesSettingsAndThenChats() throws Exception {
		File settings = folder.newFolder();
		model.ollamaModels = Arrays.asList("llama3.2:latest", "qwen3.5:9b");
		AssistantPanel panel = panel(settings);
		assertTrue("no settings yet: the setup screen", panel.getConversationHtml().isEmpty());

		// with a running Ollama that has models, Ollama and the best of them are the default (#711)
		SwingUtilities.invokeAndWait(() -> panel.saveSetupForTest());
		AssistantSettings saved = AssistantSettings.load(settings);
		assertEquals(Provider.OLLAMA, saved.getProvider());
		assertEquals("qwen3.5:9b", saved.getModel());
		assertNull(saved.getApiKey());
		assertTrue(panel.getConversationHtml().contains("UnBBayes calculates the probabilities."));
	}

	/**
	 * The first message says which numbers are the assistant's own (#3613). It used to say that every number
	 * comes from UnBBayes, which isn't true of the tables that the assistant fills in.
	 */
	@Test
	public void theFirstMessageSaysThatTableNumbersAreEstimates() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			boolean english = locale == Locale.ENGLISH;
			ResourceBundle text = ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources", locale);
			for (String key : new String[] { "welcome", "welcomeAskFirst" }) {
				String message = text.getString(key);
				assertTrue(message, message.contains(english ? "The numbers I put into tables are my own estimates"
						: "Os números que eu ponho nas tabelas são estimativas minhas"));
				assertFalse(message, message.contains(english ? "very number comes from" : "odos os números vêm"));
			}
		}
	}

	/** Without Ollama no service is chosen for the user, and nothing can be saved or sent (#2906). */
	@Test
	public void withoutOllamaNothingIsSelectedUntilTheUserChooses() throws Exception {
		File settings = folder.newFolder();
		for (java.util.List<String> models : Arrays.asList(null, java.util.Collections.<String>emptyList())) {
			model.ollamaModels = models;
			AssistantPanel panel = panel(settings);
			assertNull(panel.selectedProviderForTest());
			assertFalse(panel.geminiNotesForTest().isVisible());
			assertFalse(panel.keyFieldForTest().isEnabled());
			assertTrue(panel.setupTextsForTest().contains("UnBBayes never chooses a cloud service for you."));
			String texts = panel.setupTextsForTest();
			assertTrue(texts, texts.contains(models == null ? "Ollama is not running on this computer."
					: "Ollama is running but has no model yet."));
			assertTrue(texts, texts.contains("Ollama can run it on this computer, and then your network and questions stay here."));

			SwingUtilities.invokeAndWait(() -> panel.saveSetupForTest());
			assertFalse("nothing chosen: not saved", new File(settings, AssistantSettings.FILE_NAME).exists());
			assertTrue("still the setup screen", panel.getConversationHtml().isEmpty());
			assertTrue(panel.setupTextsForTest().startsWith("Choose a service"));
		}
	}

	/** With Other, the note names the address in the field as it is typed, and never says "null" (#3353). */
	@Test
	public void theCloudNoteFollowsTheTypedAddress() throws Exception {
		model.ollamaModels = Arrays.asList("qwen3:8b");
		AssistantPanel panel = panel(folder.newFolder());
		SwingUtilities.invokeAndWait(() -> {
			panel.selectProviderForTest(Provider.CUSTOM);
			assertTrue(panel.setupTextsForTest(), panel.setupTextsForTest().contains("are sent to the address you type."));
			for (String partial : new String[] { "h", "https:", "https://", "my address" }) {
				panel.urlFieldForTest().setText(partial);
				assertFalse(partial, panel.setupTextsForTest().contains("null"));
				assertTrue(partial, panel.setupTextsForTest().contains("the address you type"));
			}
			panel.urlFieldForTest().setText("https://models.example.org/v1");
			assertTrue(panel.setupTextsForTest(), panel.setupTextsForTest().contains("are sent to models.example.org."));
			panel.selectProviderForTest(Provider.OLLAMA);
			assertTrue(panel.setupTextsForTest(), panel.setupTextsForTest().contains("Runs on this computer"));
		});
	}

	/** With Ollama at another address, no text says that the network stays on this computer (#3475). */
	@Test
	public void ollamaElsewhereIsNotThisComputer() throws Exception {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			boolean en = locale == Locale.ENGLISH;
			String here = en ? "this computer" : "neste computador";
			model.ollamaModels = Arrays.asList("qwen3.5:9b");
			File settings = folder.newFolder();
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, model, locale));
			AssistantPanel panel = made[0];
			settle(panel);
			SwingUtilities.invokeAndWait(() -> {
				panel.selectProviderForTest(Provider.OLLAMA);
				for (String address : new String[] { "http://localhost:11434/v1", "http://127.0.0.1:11434/v1", "http://[::1]:11434/v1" }) {
					panel.urlFieldForTest().setText(address);
					String shown = panel.setupTextsForTest();
					assertTrue(shown, shown.contains(en ? "Runs on this computer: your network and questions stay here."
							: "Roda neste computador: a sua rede e as suas perguntas ficam aqui."));
					assertTrue("its models", shown.contains("qwen3.5:9b"));
				}
				for (String partial : new String[] { "", "http", "http://", "localhost:11434" }) {
					panel.urlFieldForTest().setText(partial);
					String shown = panel.setupTextsForTest();
					assertTrue(shown, shown.contains(en ? "Runs at the address you type: " : "Roda no endereço que você digitar: "));
					assertFalse(shown, shown.contains(here));
				}
				panel.urlFieldForTest().setText("http://lab-server:11434/v1");
				String shown = panel.setupTextsForTest().replace("&#39;", "'");
				assertTrue(shown, shown.contains(en
						? "Runs on lab-server: your questions and the network's names and numbers are sent there."
						: "Roda em lab-server: as suas perguntas e os nomes e números da rede são enviados para lá."));
				assertFalse(shown, shown.contains(here));
				assertFalse("this computer's models say nothing about that one", shown.contains("qwen3.5:9b"));
				panel.saveSetupForTest();
			});
			settle(panel);
			assertEquals("qwen3.5:9b · " + (en ? "on lab-server" : "em lab-server"), panel.modelLabelForTest().getText());
			assertEquals(en ? "Ollama on lab-server" : "Ollama em lab-server", panel.modelLabelForTest().getToolTipText());
			SwingUtilities.invokeAndWait(() -> {
				panel.showSetup();
				assertTrue("saved, it shows again", panel.setupTextsForTest().contains("lab-server"));
				assertFalse(panel.setupTextsForTest().contains(here));
			});
			assertFalse(panel.text("provider.OLLAMA"), panel.text("provider.OLLAMA").contains(here));
		}
	}

	/** The line in the chat for this computer, a long name, and a saved address with no computer in it (#3475). */
	@Test
	public void theChatSaysWhereOllamaRuns() throws Exception {
		model.ollamaModels = Arrays.asList("qwen3:8b");
		String[][] cases = { { "http://localhost:11434/v1", "on this computer", "Ollama on this computer" },
				{ "http://a-very-long-name-of-a-computer.lab.example.org:11434/v1", "on a-very-long-na…b.example.org",
						"Ollama on a-very-long-name-of-a-computer.lab.example.org" },
				{ "lab-server:11434", "at the address you saved", "qwen3:8b · at the address you saved" } };
		for (String[] each : cases) {
			File settings = folder.newFolder();
			AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, null);
			saved.setBaseUrl(each[0]);
			saved.save(settings);
			AssistantPanel panel = panel(settings);
			assertEquals("qwen3:8b · " + each[1], panel.modelLabelForTest().getText());
			assertEquals(each[2], panel.modelLabelForTest().getToolTipText());
		}
	}

	/** One of Ollama's cloud models has the address of this computer, and still nothing says that it runs here (#3479). */
	@Test
	public void aModelOnOllamasServersIsNotThisComputer() throws Exception {
		model.cloudModel = "gpt-oss:120b-cloud";
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			boolean en = locale == Locale.ENGLISH;
			model.ollamaModels = Arrays.asList(model.cloudModel);
			File settings = folder.newFolder();
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, model, locale));
			AssistantPanel panel = made[0];
			assertNull("never picked for the user", panel.selectedProviderForTest());
			SwingUtilities.invokeAndWait(() -> {
				panel.selectProviderForTest(Provider.OLLAMA);
				assertEquals("", panel.modelFieldForTest().getText());
				assertFalse("no model, no promise", panel.setupTextsForTest().contains(en ? "Runs on" : "Roda n"));
				String only = panel.setupTextsForTest().replace("&#39;", "'");
				assertTrue(only, only.contains(en
						? "Ollama is running, but its models run on Ollama's servers: gpt-oss:120b-cloud. For one on this computer, in a terminal: ollama pull qwen3.5:9b"
						: "O Ollama está rodando, mas os modelos dele rodam nos servidores da Ollama: gpt-oss:120b-cloud. Para ter um neste computador, num terminal: ollama pull qwen3.5:9b"));
				for (String address : new String[] { "http://localhost:11434/v1", "http://127.0.0.1:11434" }) {
					panel.urlFieldForTest().setText(address);
					panel.modelFieldForTest().setText("gpt-oss:120b-clou"); // half typed
					String shown = panel.setupTextsForTest().replace("&#39;", "'");
					assertTrue(shown, shown.contains(en
							? "UnBBayes can't tell where this model runs, because it isn't in Ollama's list. It may be on Ollama's servers."
							: "O UnBBayes não sabe onde este modelo roda, porque ele não está na lista do Ollama. Pode ser nos servidores da Ollama."));
					panel.modelFieldForTest().setText("gpt-oss:120b-cloud");
					shown = panel.setupTextsForTest().replace("&#39;", "'");
					assertTrue(shown, shown.contains(en
							? "This model runs on Ollama's servers: your questions and the network's names and numbers are sent there."
							: "Este modelo roda nos servidores da Ollama: as suas perguntas e os nomes e números da rede são enviados para lá."));
					assertFalse(shown, shown.contains(en ? "stay here" : "ficam aqui"));
				}
				panel.saveSetupForTest();
			});
			settle(panel);
			assertEquals("gpt-oss:120b-cloud · " + (en ? "on Ollama's servers" : "nos servidores da Ollama"),
					panel.modelLabelForTest().getText());
			assertEquals("all of it, because the line can be cut", panel.modelLabelForTest().getText(),
					panel.modelLabelForTest().getToolTipText());
		}
		model.ollamaModels = Arrays.asList(model.cloudModel, "mistral:7b");
		AssistantPanel panel = panel(folder.newFolder());
		assertEquals("the one on this computer", "mistral:7b", panel.modelFieldForTest().getText());
	}

	/** The chat asks the saved Ollama, also on another computer, and says so if it can't tell (#3479). */
	@Test
	public void theChatAsksOllamaWhereItsModelRuns() throws Exception {
		model.cloudModel = "gpt-oss:120b-cloud";
		String[][] cases = { { "http://lab-server:11434/v1", "gpt-oss:120b-cloud", "on Ollama's servers" },
				{ "http://lab-server:11434/v1", "qwen3:8b", "on lab-server" },
				{ "http://localhost:11434/v1", "qwen3:8b", "on this computer" },
				{ "http://localhost:11434/v1", "qwen3.5:397b-cloud", "not known where it runs" }, };
		for (String[] each : cases) {
			model.ollamaModels = Arrays.asList(model.cloudModel, "qwen3:8b");
			File settings = folder.newFolder();
			AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, null);
			saved.setBaseUrl(each[0]);
			saved.setModel(each[1]);
			saved.save(settings);
			assertEquals(each[1] + " · " + each[2], panel(settings).modelLabelForTest().getText());
		}
		// Ollama isn't running yet, and is after the first question
		model.ollamaModels = null;
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		AssistantPanel panel = panel(settings);
		assertEquals("qwen3:8b · not known where it runs", panel.modelLabelForTest().getText());
		model.ollamaModels = Arrays.asList("qwen3:8b");
		model.text("Hello.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Hi"));
		settle(panel);
		assertEquals("qwen3:8b · on this computer", panel.modelLabelForTest().getText());
	}

	/** In a narrow window the model's name is cut, never the place, and the tooltip has the whole line (#3475). */
	@Test
	public void aNarrowWindowCutsTheModelsNameAndNotThePlace() throws Exception {
		model.cloudModel = "a-model-with-a-rather-long-name:120b-instruct-cloud";
		model.ollamaModels = Arrays.asList(model.cloudModel);
		File settings = folder.newFolder();
		AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, null);
		saved.setModel(model.cloudModel);
		saved.save(settings);
		AssistantPanel panel = panel(settings);
		javax.swing.JLabel line = panel.modelLabelForTest();
		String all = model.cloudModel + " · on Ollama's servers";
		SwingUtilities.invokeAndWait(() -> {
			for (int width : new int[] { 1200, 300, 1200 }) {
				panel.fitModelLineForTest(width);
				if (width == 1200) {
					assertEquals(all, line.getText());
				} else {
					assertTrue(line.getText(), line.getText().matches("a-model.*… · on Ollama's servers"));
					assertTrue(line.getPreferredSize().width <= width);
					assertEquals(all, line.getToolTipText());
				}
				assertEquals("a screen reader gets all of it", all, line.getAccessibleContext().getAccessibleName());
			}
		});
	}

	/** Both of Google's rules show whenever Gemini is selected, before a key can be saved (#2906). */
	@Test
	public void geminiShowsGooglesRulesBeforeAKeyIsSaved() throws Exception {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			boolean pt = "pt".equals(locale.getLanguage());
			File settings = folder.newFolder();
			model.ollamaModels = null;
			final AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, model, locale));
			AssistantPanel panel = made[0];
			final java.util.List<String> opened = new java.util.ArrayList<String>();
			panel.setOpenerForTest(new AssistantPanel.Opener() {
				public void open(File folder) {
				}

				public void browse(java.net.URI uri) {
					opened.add(uri.toString());
				}
			}, file -> {
			});
			StringBuilder notes = new StringBuilder();
			SwingUtilities.invokeAndWait(() -> {
				panel.selectProviderForTest(Provider.GEMINI);
				for (java.awt.Component c : panel.geminiNotesForTest().getComponents()) {
					if (c instanceof javax.swing.JLabel) {
						notes.append(((javax.swing.JLabel) c).getText().replace("&#39;", "'"));
					} else if (c instanceof javax.swing.JButton) {
						((javax.swing.JButton) c).doClick();
					}
				}
			});
			assertTrue(panel.geminiNotesForTest().isVisible());
			assertTrue(notes.toString(), notes.toString().contains(pt ? "você precisa de uma chave paga" : "you need a paid key"));
			assertTrue(notes.toString(), notes.toString().contains(pt ? "não use uma rede com dados confidenciais" : "don't use a network with private data"));
			assertEquals(Arrays.asList(AssistantPanel.GEMINI_TERMS, unbbayes.util.DocsLinks.hostedModel(locale).toString()),
					opened);

			SwingUtilities.invokeAndWait(() -> panel.saveSetupForTest());
			assertFalse("no key: not saved", new File(settings, AssistantSettings.FILE_NAME).exists());
			SwingUtilities.invokeAndWait(() -> {
				panel.selectProviderForTest(Provider.OPENAI);
				assertFalse("only for Gemini", panel.geminiNotesForTest().isVisible());
				panel.selectProviderForTest(Provider.GEMINI);
				panel.keyFieldForTest().setText("made-up");
				panel.saveSetupForTest();
			});
			assertTrue("seen on the setup screen", AssistantSettings.load(settings).isGeminiNotesSeen());
			assertFalse(panel.getConversationHtml(), panel.getConversationHtml().contains(AssistantPanel.GEMINI_TERMS));
		}
	}

	/** A Gemini key saved before the notes existed is kept; the notes show until a message is sent (#2906). */
	@Test
	public void aSavedGeminiKeyKeepsWorkingAndShowsTheRulesOnce() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.GEMINI, "made-up").save(settings);
		assertTrue(panel(settings).getConversationHtml().contains(AssistantPanel.GEMINI_TERMS));
		AssistantPanel panel = panel(settings);
		assertTrue("nothing sent yet: still there", panel.getConversationHtml().contains(AssistantPanel.GEMINI_TERMS));

		run("new_network", "{'name': 'Flu'}");
		model.text("Hello.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Hi"));
		settle(panel);
		AssistantSettings after = AssistantSettings.load(settings);
		assertEquals(Provider.GEMINI, after.getProvider());
		assertEquals("made-up", after.getApiKey());
		assertTrue(after.isGeminiNotesSeen());
		assertFalse("once", panel(settings).getConversationHtml().contains(AssistantPanel.GEMINI_TERMS));
	}

	/** A service that redirects elsewhere: the error names the address, in the user's language (#2940). */
	@Test
	public void aRedirectElsewhereIsSaidWithItsAddress() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		unbbayes.assistant.Transport redirecting = (method, url, headers, body, timeoutMs) -> {
			throw new unbbayes.assistant.Transport.RedirectException("https://elsewhere.example");
		};
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			File settings = folder.newFolder();
			AssistantSettings.of(Provider.OPENAI, "made-up").save(settings);
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, redirecting, locale));
			SwingUtilities.invokeAndWait(() -> made[0].sendForTest("Hi"));
			settle(made[0]);
			String shown = made[0].visibleConversationTextForTest().replaceAll("\\s+", " ");
			assertTrue(shown, shown.contains(locale == Locale.ENGLISH
					? "passes requests on to https://elsewhere.example. Nothing was sent there."
					: "repassa os pedidos para https://elsewhere.example. Nada foi enviado para lá."));
		}
	}

	/** Ollama read only part of the request: the panel says so and what to set, in the user's language (#3154). */
	@Test
	public void aCutRequestIsSaidWithWhatToSet() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		// the model calls a tool in the cut reply: it must not run
		unbbayes.assistant.Transport cut = (method, url, headers, body, timeoutMs) -> new unbbayes.assistant.Transport.Response(200,
				"{\"choices\": [{\"message\": {\"role\": \"assistant\", \"content\": \"\", \"tool_calls\": [{\"id\": \"1\", \"type\": "
						+ "\"function\", \"function\": {\"name\": \"add_node\", \"arguments\": \"{\\\"name\\\": \\\"X\\\", \\\"states\\\": "
						+ "[\\\"a\\\", \\\"b\\\"]}\"}}]}}], \"usage\": {\"prompt_tokens\": 2050}}");
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			File settings = folder.newFolder();
			AssistantSettings.of(Provider.OLLAMA, null).save(settings);
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, cut, locale));
			SwingUtilities.invokeAndWait(() -> made[0].sendForTest("Hi"));
			settle(made[0]);
			String shown = made[0].visibleConversationTextForTest().replaceAll("\\s+", " ");
			assertTrue(shown, shown.contains(locale == Locale.ENGLISH ? "Ollama read only part of the request (2,050 of about "
					: "o Ollama leu só parte do pedido (2.050 de cerca de "));
			assertTrue(shown, shown.contains(locale == Locale.ENGLISH
					? "In Ollama's settings, set the context length to 32,768 tokens or more" : "em 32.768 tokens ou mais"));
		}
		assertEquals("the call in the cut reply did not run", 0, session.getNetwork().getNodeCount());
	}

	/** A model that doesn't fit in memory with the context asked for (#3154) says what to do, not Ollama's buffers. */
	@Test
	public void aModelTooLargeForTheMemoryIsSaid() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		unbbayes.assistant.Transport full = (method, url, headers, body, timeoutMs) -> url.endsWith("/api/chat")
				? new unbbayes.assistant.Transport.Response(500, "{\"error\": \"ggml: failed to allocate buffer\"}")
				: new unbbayes.assistant.Transport.Response(200, "{\"models\": []}");
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			File settings = folder.newFolder();
			AssistantSettings.of(Provider.OLLAMA, null).save(settings);
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, full, locale));
			SwingUtilities.invokeAndWait(() -> made[0].sendForTest("Hi"));
			settle(made[0]);
			String shown = made[0].visibleConversationTextForTest().replaceAll("\\s+", " ");
			assertTrue(shown, shown.contains(locale == Locale.ENGLISH ? "qwen3:8b is too large for this computer: there isn't enough free memory for it with the 32,768 tokens"
					: "o qwen3:8b é grande demais para este computador: não há memória livre suficiente para ele com os 32.768 tokens"));
			assertFalse(shown, shown.contains("buffer"));

			File elsewhere = folder.newFolder(); // on another computer, it's that one's memory (#3475)
			AssistantSettings there = AssistantSettings.of(Provider.OLLAMA, null);
			there.setBaseUrl("http://lab-server:11434/v1");
			there.save(elsewhere);
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), elsewhere, full, locale));
			SwingUtilities.invokeAndWait(() -> made[0].sendForTest("Hi"));
			settle(made[0]);
			shown = made[0].visibleConversationTextForTest().replaceAll("\\s+", " ");
			assertTrue(shown, shown.contains(locale == Locale.ENGLISH
					? "qwen3:8b is too large for lab-server: there isn't enough free memory there for it with the 32,768 tokens"
					: "o qwen3:8b é grande demais para lab-server: não há memória livre suficiente lá para ele com os 32.768 tokens"));
		}
	}

	/** A model that takes too long to load (#3154) is not called too large: the cause can't be told. */
	@Test
	public void aModelSlowToLoadIsSaid() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		unbbayes.assistant.Transport slow = (method, url, headers, body, timeoutMs) -> {
			if (url.endsWith("/api/generate")) {
				throw new java.net.SocketTimeoutException("Read timed out");
			}
			return new unbbayes.assistant.Transport.Response(200, "{\"models\": []}");
		};
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			File settings = folder.newFolder();
			AssistantSettings.of(Provider.OLLAMA, null).save(settings);
			AssistantPanel[] made = new AssistantPanel[1];
			SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, slow, locale));
			SwingUtilities.invokeAndWait(() -> made[0].sendForTest("Hi"));
			settle(made[0]);
			String shown = made[0].visibleConversationTextForTest().replaceAll("\\s+", " ");
			assertTrue(shown, shown.contains(locale == Locale.ENGLISH ? "Ollama took more than 120 seconds to load qwen3:8b."
					: "o Ollama levou mais de 120 segundos para carregar o qwen3:8b."));
		}
	}

	/** A new conversation unloads the local model that the old one made Ollama load, to free its memory (#3203). */
	@Test
	public void aNewConversationUnloadsTheModel() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		java.util.concurrent.CountDownLatch unloaded = new java.util.concurrent.CountDownLatch(1);
		boolean[] loaded = new boolean[1];
		unbbayes.assistant.Transport ollama = (method, url, headers, body, timeoutMs) -> {
			if (url.endsWith("/api/generate")) {
				loaded[0] = !body.contains("keep_alive");
				if (!loaded[0]) {
					unloaded.countDown();
				}
			}
			String answer = url.endsWith("/api/ps") ? "{\"models\": [" + (loaded[0] ? "{\"name\": \"only-here:1b\", \"context_length\": 32768, "
					+ "\"expires_at\": \"" + java.time.OffsetDateTime.now().plusMinutes(5) + "\"}" : "") + "]}"
					: "{\"message\": {\"role\": \"assistant\", \"content\": \"Hi.\"}, \"done\": true}";
			return new unbbayes.assistant.Transport.Response(200, answer);
		};
		File settings = folder.newFolder();
		AssistantSettings chosen = AssistantSettings.of(Provider.OLLAMA, null);
		chosen.setModel("only-here:1b"); // other tests leave conversations with the default model open
		chosen.save(settings);
		AssistantPanel[] made = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(sessionTarget(), settings, ollama, Locale.ENGLISH));
		SwingUtilities.invokeAndWait(() -> made[0].sendForTest("Hi"));
		settle(made[0]);
		assertTrue("loaded while the conversation goes on", loaded[0]);
		SwingUtilities.invokeAndWait(() -> made[0].newChat());
		assertTrue("not unloaded", unloaded.await(10, java.util.concurrent.TimeUnit.SECONDS));
	}

	/** Settings that can't be saved say so, not that the conversation can't (#2930). */
	@Test
	public void aFailureToSaveTheSettingsNamesTheSettings() throws Exception {
		File notAFolder = folder.newFile();
		AssistantPanel panel = panel(notAFolder);
		SwingUtilities.invokeAndWait(() -> {
			panel.selectProviderForTest(Provider.GEMINI);
			panel.keyFieldForTest().setText("made-up");
			panel.saveSetupForTest();
		});
		assertTrue(panel.setupTextsForTest(), panel.setupTextsForTest().contains("Could not save the settings"));
	}

	/** "Free key" is out of Gemini's name, in both languages (#2906). */
	@Test
	public void geminisNameDoesNotPromiseAFreeKey() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			assertEquals("Google Gemini", ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources", locale)
					.getString("provider.GEMINI"));
		}
		assertEquals("Google Gemini", Provider.GEMINI.getLabel());
	}

	/** A network with one node, Flu, and a panel set up for Ollama; {@code askFirst} as given. */
	private AssistantPanel fluPanel(boolean askFirst) throws Exception {
		File settings = folder.newFolder();
		AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, null);
		saved.setAskFirst(askFirst);
		saved.save(settings);
		run("new_network", "{'name': 'Flu'}");
		run("add_node", "{'name': 'Flu', 'states': ['yes', 'no']}");
		run("set_cpt", "{'node': 'Flu', 'probabilities': [0.1, 0.9]}");
		session.getUndoManager().discardAllEdits();
		return panel(settings);
	}

	@Test
	public void answersShowStepsMarkdownAndFlags() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "query", "{'targets': ['Flu']}").text("I made up 0.37.") // sent back once (#711)
				.text("P(Flu = yes) is **0.1**; I made up 0.37.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("How likely is flu?"));
		assertTrue(html, html.contains("<b>0.1</b>"));
		assertTrue(html, html.contains("Ran query"));
		assertTrue(html, html.contains("Not from UnBBayes: 0.37"));
	}

	/**
	 * A suggested table (suggest_cpt, #919) is drawn as a table the user can read, marked as not
	 * set yet, instead of a "Ran" line; the network doesn't change.
	 */
	@Test
	public void aSuggestedTableIsShownAsATable() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "suggest_cpt", "{'node': 'Flu', 'probabilities': [0.125, 0.875]}")
				.text("Shall I use these, or would you give me your own?");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Help me fill in Flu."));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Suggested numbers for Flu, not set yet"));
		assertTrue(html, html.contains("12.5%"));
		assertTrue(html, html.contains("87.5%"));
		assertTrue(html, html.contains("<table class='md'"));
		assertFalse(html, html.contains("Ran suggest_cpt"));
		assertFalse(html, html.contains("Changed your network"));
	}

	/** Live mode (the default): the change happens at once and shows as a card with Undo (#702). */
	@Test
	public void changesHappenAtOnceWithAnUndoLink() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'flu', 'to': 'Fever'}").text("Fever added.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Add fever."));
		settle(panel);
		assertFalse("no Apply step", panel.isProposalShown());
		assertNotNull(session.getNetwork().getNode("Fever"));
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Changed your network"));
		assertTrue(html, html.contains("Added node Fever (yes, no)"));
		assertTrue("real names in the card", html.contains("Linked Flu \u2192 Fever"));
		assertTrue(html, html.contains("href='" + AssistantPanel.LINK + "undo/1'"));
		assertEquals("Assistant change", session.getUndoName());

		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "undo/1"));
		assertNull(session.getNetwork().getNode("Fever"));
		html = panel.getConversationHtml();
		assertTrue(html, html.contains("Change undone"));
		assertTrue(html, html.contains("href='" + AssistantPanel.LINK + "redo/1'"));

		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "redo/1"));
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertTrue(panel.getConversationHtml().contains("Changed your network"));
	}

	/** An edit of the user's after the change: the link refuses and says why. */
	@Test
	public void undoLinkRefusesAfterTheUsersEdit() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Add fever."));
		settle(panel);
		run("add_node", "{'name': 'Cough', 'states': ['yes', 'no']}");
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "undo/1"));
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertNotNull(session.getNetwork().getNode("Cough"));
		assertTrue(panel.getStatusForTest().contains("Edit > Undo"));
	}

	/** Removals are drawn as a red card, so a deleted node is hard to miss. */
	@Test
	public void removalsGetTheRedCard() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "remove_node", "{'name': 'Flu'}").text("Removed.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Remove flu."));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("data-kind='removed'"));
		assertTrue(html, html.contains("Removed node Flu"));
	}

	/** "Ask before changing my network": proposals wait for Apply, in plain words. */
	@Test
	public void askFirstKeepsApplyAndReject() throws Exception {
		AssistantPanel panel = fluPanel(true);
		assertTrue(panel.getConversationHtml().contains("after you click Apply"));
		model.calls("I'll add Fever.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'Flu', 'to': 'Fever'}").text("Fever added.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Add fever."));
		settle(panel);
		assertTrue(panel.isProposalShown());
		assertNull("not before Apply", session.getNetwork().getNode("Fever"));

		SwingUtilities.invokeAndWait(() -> panel.decideForTest(true));
		settle(panel);
		assertFalse(panel.isProposalShown());
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertTrue(panel.getConversationHtml().contains("Applied as one step"));
		assertTrue(panel.getConversationHtml().contains("Fever added."));
	}

	/** The setup screen's box is saved, and other saved settings survive a save. */
	@Test
	public void setupSavesAskFirstAndKeepsReasoning() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, null);
		saved.setReasoningEffort("none");
		saved.save(settings);
		model.ollamaModels = Arrays.asList("qwen3:8b");
		AssistantPanel panel = panel(settings);
		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			panel.askFirstBoxForTest().setSelected(true);
			panel.saveSetupForTest();
		});
		AssistantSettings after = AssistantSettings.load(settings);
		assertTrue(after.isAskFirst());
		assertEquals("none", after.getReasoningEffort());
	}

	/**
	 * The setup screen's thinking control (#698): it shows the saved setting, "Off" saves
	 * reasoning_effort none, and the model's default saves nothing.
	 */
	@Test
	public void setupChoosesTheModelsThinking() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		model.ollamaModels = Arrays.asList("qwen3:8b");
		AssistantPanel panel = panel(settings);
		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			assertEquals("the model's default when nothing is saved", "", panel.thinkingBoxForTest().getSelectedItem());
			assertEquals("Model's default", panel.thinkingLabel(""));
			assertEquals("Off (fastest)", panel.thinkingLabel("none"));
			panel.thinkingBoxForTest().setSelectedItem("none");
			panel.saveSetupForTest();
		});
		assertEquals("none", AssistantSettings.load(settings).getReasoningEffort());

		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			assertEquals("none", panel.thinkingBoxForTest().getSelectedItem());
			panel.thinkingBoxForTest().setSelectedItem("");
			panel.saveSetupForTest();
		});
		assertNull("back to the model's default", AssistantSettings.load(settings).getReasoningEffort());
	}

	/** A level the box doesn't list, written in the settings file, is shown and kept (#698). */
	@Test
	public void setupKeepsAThinkingLevelItDoesNotList() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, null);
		saved.setReasoningEffort("minimal");
		saved.save(settings);
		model.ollamaModels = Arrays.asList("qwen3:8b");
		AssistantPanel panel = panel(settings);
		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			assertEquals("minimal", panel.thinkingBoxForTest().getSelectedItem());
			assertEquals("minimal", panel.thinkingLabel("minimal"));
			panel.saveSetupForTest();
		});
		assertEquals("minimal", AssistantSettings.load(settings).getReasoningEffort());
	}

	/**
	 * Starter suggestions (#1855) are real buttons: each has the push-button role, the question
	 * as its accessible name, is in the tab order, and its accessible click action sends the
	 * question. They hide once a question is sent and come back with a new chat. Before #1855
	 * they were links inside the conversation's text pane, with no role a screen reader could use.
	 */
	@Test
	public void starterSuggestionsAreAccessibleButtons() throws Exception {
		AssistantPanel panel = fluPanel(false);
		assertFalse(panel.getConversationHtml().contains(AssistantPanel.LINK + "ask/"));
		List<JButton> starters = panel.starterButtonsForTest();
		assertEquals(3, starters.size());
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(panel.startersShownForTest());
			for (JButton b : starters) {
				javax.accessibility.AccessibleContext ac = b.getAccessibleContext();
				assertEquals(javax.accessibility.AccessibleRole.PUSH_BUTTON, ac.getAccessibleRole());
				assertFalse(ac.getAccessibleName(), ac.getAccessibleName().contains("<"));
				assertTrue(b.isFocusable());
				// Space presses it from the keyboard, as any Swing button
				assertNotNull(b.getInputMap().get(javax.swing.KeyStroke.getKeyStroke("pressed SPACE")));
				assertEquals(1, ac.getAccessibleAction().getAccessibleActionCount());
			}
			assertEquals("Show me how evidence changes the probabilities in this network.",
					starters.get(0).getAccessibleContext().getAccessibleName());
		});
		model.text("About 49%.").text("About 49%."); // the guess is sent back once (#711)
		SwingUtilities.invokeAndWait(() -> starters.get(0).getAccessibleContext().getAccessibleAction().doAccessibleAction(0));
		settle(panel);
		assertTrue(panel.getConversationHtml().contains("Show me how evidence changes the probabilities in this network."));
		assertTrue(panel.getConversationHtml().contains("About 49%."));
		SwingUtilities.invokeAndWait(() -> assertFalse(panel.startersShownForTest()));
		SwingUtilities.invokeAndWait(() -> {
			panel.newChat();
			assertTrue(panel.startersShownForTest());
		});
	}

	/**
	 * #2164: the welcome puts the focus in the message box, the starters have no tooltip (it
	 * would repeat their label to a screen reader) and come before the box in the Tab order, so
	 * Shift-Tab from the box reaches them.
	 */
	@Test
	public void startersLeaveTheFocusInTheMessageBox() throws Exception {
		AssistantPanel panel = fluPanel(false);
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(panel.startersShownForTest());
			assertSame(panel.inputForTest(), panel.focusAskedForTest());
			for (JButton b : panel.starterButtonsForTest()) {
				assertNull(b.getToolTipText());
				assertTrue(b + " comes before the message box", precedes(b, panel.inputForTest()));
			}
		});
	}

	/**
	 * #2164: the starters take the input's look through FlatLaf style keys, the same in light and
	 * dark: the panel surface, a 1 px border, the focus colour on hover and focus.
	 */
	@Test
	public void startersHaveTheSameStyleInBothThemes() throws Exception {
		javax.swing.LookAndFeel before = javax.swing.UIManager.getLookAndFeel();
		try {
			for (javax.swing.LookAndFeel laf : new javax.swing.LookAndFeel[] { new com.formdev.flatlaf.FlatLightLaf(),
					new com.formdev.flatlaf.FlatDarkLaf() }) {
				SwingUtilities.invokeAndWait(() -> {
					try {
						javax.swing.UIManager.setLookAndFeel(laf);
					} catch (javax.swing.UnsupportedLookAndFeelException e) {
						throw new AssertionError(e);
					}
				});
				AssistantPanel panel = fluPanel(false);
				SwingUtilities.invokeAndWait(() -> {
					JButton b = panel.starterButtonsForTest().get(0);
					assertTrue(b.getUI() instanceof com.formdev.flatlaf.ui.FlatButtonUI);
					assertEquals(AssistantPanel.STARTER_STYLE, b.getClientProperty("FlatLaf.style"));
					assertEquals(laf.getName(), javax.swing.UIManager.getColor("Panel.background"), b.getBackground());
					com.formdev.flatlaf.ui.FlatButtonUI ui = (com.formdev.flatlaf.ui.FlatButtonUI) b.getUI();
					java.util.Map<String, Class<?>> keys = ui.getStyleableInfos(b);
					for (String key : new String[] { "borderWidth", "hoverBorderColor", "focusedBorderColor",
							"borderColor", "hoverBackground" }) {
						assertTrue(key + " is a style key of FlatLaf's button", keys.containsKey(key));
					}
					assertEquals(javax.swing.UIManager.getColor("Component.focusColor"),
							ui.getStyleableValue(b, "focusedBorderColor"));
				});
			}
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				try {
					javax.swing.UIManager.setLookAndFeel(before);
				} catch (javax.swing.UnsupportedLookAndFeelException e) {
					throw new AssertionError(e);
				}
			});
		}
	}

	/**
	 * #2164: when the starter strip's width changes, it is laid out again, so a starter that now
	 * wraps to more lines gets their height. Its parent asks its preferred size before giving it
	 * the new width, so without the second layout the starters keep the old width's heights and
	 * their last lines are cut off (the narrow docked panel in the designer's review).
	 */
	@Test
	public void startersAreLaidOutAgainWhenTheirWidthChanges() throws Exception {
		AssistantPanel panel = fluPanel(false);
		JPanel strip = panel.startersPanelForTest();
		JPanel parent = new JPanel(new java.awt.BorderLayout()); // stands for the south panel
		SwingUtilities.invokeAndWait(() -> {
			strip.getParent().remove(strip);
			parent.add(strip, java.awt.BorderLayout.NORTH);
			parent.setSize(900, 400);
			layOut(parent);
		});
		SwingUtilities.invokeAndWait(() -> { }); // its resize event
		int before = panel.starterRelayoutsForTest();
		SwingUtilities.invokeAndWait(() -> {
			parent.setSize(900, 500); // taller only: nothing to wrap again
			layOut(parent);
		});
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(before, panel.starterRelayoutsForTest());
		SwingUtilities.invokeAndWait(() -> {
			parent.setSize(280, 500); // the dock narrows: one pass, at the old width's heights
			layOut(parent);
			JButton first = panel.starterButtonsForTest().get(0);
			assertTrue("the first pass cuts the wrapped text off", first.getHeight() < first.getPreferredSize().height);
		});
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("a new width asks for another layout", before + 1, panel.starterRelayoutsForTest());
		SwingUtilities.invokeAndWait(() -> {
			layOut(parent); // the layout it asked for (revalidate, which needs a window here)
			for (JButton b : panel.starterButtonsForTest()) {
				assertEquals(280, b.getWidth());
				assertTrue(b.getHeight() + " < " + b.getPreferredSize().height,
						b.getHeight() >= b.getPreferredSize().height);
			}
		});
	}

	/**
	 * A picture of a turn starts at its question (#2237): after two turns with long answers,
	 * the conversation scrolls so the second question is at the top, past the first turn and
	 * short of the end.
	 */
	@Test
	public void scrollsToTheStartOfTheLastTurn() throws Exception {
		AssistantPanel panel = fluPanel(false);
		StringBuilder longReply = new StringBuilder();
		for (int i = 0; i < 40; i++) {
			longReply.append("Line ").append(i).append(" of a long answer.\n\n");
		}
		model.text(longReply.toString()).text(longReply.toString());
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("First question?"));
		settle(panel);
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Second question?"));
		settle(panel);
		SwingUtilities.invokeAndWait(() -> {
			panel.setSize(420, 600);
			layOut(panel);
			int y = panel.scrollToLastQuestion();
			javax.swing.JScrollBar bar = panel.conversationScrollForTest().getVerticalScrollBar();
			assertTrue("past the first turn: " + y, y > 0);
			assertTrue("short of the end: " + y + " < " + (bar.getMaximum() - bar.getVisibleAmount()),
					y < bar.getMaximum() - bar.getVisibleAmount());
			String shown = panel.visibleConversationTextForTest();
			assertTrue(shown, shown.startsWith("Second question?"));
			// the whole bubble shows: its text sits the padding and gap below the top edge
			assertEquals(AssistantPanel.QUESTION_TOP, panel.questionTextTopForTest("Second question?") - y);
		});
	}

	/** With no question yet, the conversation scrolls to its start. */
	@Test
	public void scrollsToTheStartWithNoQuestion() throws Exception {
		AssistantPanel panel = fluPanel(false);
		SwingUtilities.invokeAndWait(() -> {
			panel.setSize(420, 600);
			layOut(panel);
			assertEquals(0, panel.scrollToLastQuestion());
		});
	}

	/** Settings can't be saved while a turn runs: that would end its conversation under it (#3203). */
	@Test
	public void settingsAreNotSavedWhileAnAnswerRuns() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.holdAt(0).text("P(Flu = yes) is **0.1**.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		model.awaitHold();
		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			panel.saveSetupForTest();
			assertTrue(panel.setupTextsForTest(), panel.setupTextsForTest().startsWith("The assistant is still working."));
		});
		model.release.countDown();
		settle(panel);
		model.text("Still the same conversation.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("And now?"));
		settle(panel);
		assertTrue("the conversation goes on", model.bodies.get(model.bodies.size() - 1).contains("How likely is flu?"));
		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			panel.saveSetupForTest();
			assertFalse(panel.setupTextsForTest(), panel.setupTextsForTest().startsWith("The assistant is still"));
		});
	}

	/**
	 * Save waits for the answer (#1876): while a turn runs, the header button and the menu item
	 * are off and the button says why; when it ends, both are on again.
	 */
	@Test
	public void saveIsOffWhileAnAnswerRuns() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.holdAt(0).text("P(Flu = yes) is **0.1**.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		model.awaitHold();
		SwingUtilities.invokeAndWait(() -> {
			assertFalse(panel.saveButtonForTest().isEnabled());
			assertFalse(panel.saveItemForTest().isEnabled());
			assertEquals("Save is available when the answer is finished", panel.saveButtonForTest().getToolTipText());
		});
		model.release.countDown();
		settle(panel);
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(panel.saveButtonForTest().isEnabled());
			assertTrue(panel.saveItemForTest().isEnabled());
			assertEquals("Save this conversation to share it with the UnBBayes team",
					panel.saveButtonForTest().getToolTipText());
		});
	}

	/**
	 * Report to the team (#1876) opens the conversations folder before the browser, so the
	 * files can be dragged into the issue form.
	 */
	@Test
	public void reportOpensTheFolderBeforeTheBrowser() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.text("P(Flu = yes) is **0.1**.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		settle(panel);
		File folder = this.folder.newFolder("conversations");
		unbbayes.assistant.ConversationExport.Saved saved = panel.saveConversationTo(folder,
				new unbbayes.assistant.ConversationExport.Parts());
		List<String> calls = new ArrayList<>();
		List<File> notices = new ArrayList<>();
		panel.setOpenerForTest(new AssistantPanel.Opener() {
			public void open(File f) {
				calls.add("open " + f.getName());
			}

			public void browse(java.net.URI uri) {
				calls.add("browse " + uri.getHost());
			}
		}, notices::add);
		panel.report(folder, saved);
		assertEquals(Arrays.asList("open conversations", "browse github.com"), calls);
		assertTrue(notices.isEmpty());
	}

	/**
	 * When the folder can't be opened (no file manager), the report says where the files are
	 * instead of failing silently (#1876), and still opens the issue form.
	 */
	@Test
	public void aFolderThatWontOpenShowsItsPath() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.text("P(Flu = yes) is **0.1**.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		settle(panel);
		File folder = this.folder.newFolder("conversations");
		unbbayes.assistant.ConversationExport.Saved saved = panel.saveConversationTo(folder,
				new unbbayes.assistant.ConversationExport.Parts());
		List<String> calls = new ArrayList<>();
		List<File> notices = new ArrayList<>();
		panel.setOpenerForTest(new AssistantPanel.Opener() {
			public void open(File f) throws Exception {
				throw new java.io.IOException("no file manager");
			}

			public void browse(java.net.URI uri) {
				calls.add("browse");
			}
		}, notices::add);
		panel.report(folder, saved);
		assertEquals(Arrays.asList(folder), notices);
		assertEquals(Arrays.asList("browse"), calls);
	}

	/**
	 * Step by step also means "ask for the numbers" (#1725, #1877), so its tooltip says both,
	 * in a sentence with no stray quote marks.
	 */
	@Test
	public void stepByStepTooltipSaysItAsksForTheNumbers() throws Exception {
		AssistantPanel panel = fluPanel(false);
		assertEquals("Pause after each change until you click Next, and ask you for each table's numbers "
				+ "instead of filling them in", panel.stepBoxForTest().getToolTipText());
	}

	/**
	 * One layout pass over {@code c} and its descendants, top down. {@code validate()} does nothing
	 * without a native window, so the headless tests lay out by hand.
	 */
	private static void layOut(java.awt.Component c) {
		if (c instanceof java.awt.Container) {
			java.awt.Container container = (java.awt.Container) c;
			container.invalidate();
			container.doLayout();
			for (java.awt.Component child : container.getComponents()) {
				layOut(child);
			}
		}
	}

	/** True if {@code a} comes before {@code b} in a depth-first walk of their common window. */
	private static boolean precedes(java.awt.Component a, java.awt.Component b) {
		java.awt.Container root = SwingUtilities.getAncestorOfClass(AssistantPanel.class, a) instanceof java.awt.Container
				? (java.awt.Container) SwingUtilities.getAncestorOfClass(AssistantPanel.class, a)
				: null;
		List<java.awt.Component> order = new java.util.ArrayList<java.awt.Component>();
		walk(root, order);
		return order.indexOf(a) >= 0 && order.indexOf(a) < order.indexOf(b);
	}

	private static void walk(java.awt.Component c, List<java.awt.Component> into) {
		into.add(c);
		if (c instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) c).getComponents()) {
				walk(child, into);
			}
		}
	}

	/** A long starter wraps to a narrow panel instead of being cut off (#1855). */
	@Test
	public void starterButtonsWrapInANarrowPanel() throws Exception {
		AssistantPanel panel = fluPanel(false);
		SwingUtilities.invokeAndWait(() -> {
			JButton first = panel.starterButtonsForTest().get(0);
			java.awt.Dimension natural = first.getPreferredSize();
			JPanel holder = new JPanel(null);
			holder.setSize(natural.width / 2, 400);
			java.awt.Container old = first.getParent();
			int at = java.util.Arrays.asList(old.getComponents()).indexOf(first);
			holder.add(first);
			java.awt.Dimension narrow = first.getPreferredSize();
			assertEquals(natural.width / 2, narrow.width);
			assertTrue(narrow + " vs " + natural, narrow.height > natural.height);
			old.add(first, at);
		});
	}

	/**
	 * Lessons (#914): the list links each lesson; a lesson opens a new network, posts its first
	 * step and shows the lesson bar; Check says what is missing until the network has it, then
	 * posts the next step; the model is told about the lesson; End hides the bar.
	 */
	@Test
	public void aLessonRunsFromTheLessonBar() throws Exception {
		EmptyEditor editor = new EmptyEditor(true);
		AssistantPanel panel = emptyPanel(editor);
		SwingUtilities.invokeAndWait(() -> panel.showLessons());
		String html = panel.getConversationHtml();
		for (unbbayes.assistant.Lesson lesson : unbbayes.assistant.Lesson.all()) {
			assertTrue(lesson.getId(), html.contains(AssistantPanel.LINK + "lesson/" + lesson.getId()));
		}
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "lesson/build-it"));
		assertTrue("the lesson starts with a new network", editor.created);
		assertTrue(panel.getConversationHtml().contains("Step 1 of 6"));
		assertTrue(panel.getConversationHtml().contains("<b>Rain</b>"));
		assertEquals(0, panel.getLessonForTest().getIndex());

		SwingUtilities.invokeAndWait(() -> panel.checkLesson());
		assertTrue(panel.getConversationHtml().contains("There is no node Rain yet."));
		assertEquals("not done: the step stays", 0, panel.getLessonForTest().getIndex());

		SwingUtilities.invokeAndWait(() -> panel.lessonHint());
		assertTrue(panel.getConversationHtml().contains("C1 or similar"));

		run("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		SwingUtilities.invokeAndWait(() -> panel.checkLesson());
		assertEquals(1, panel.getLessonForTest().getIndex());
		assertTrue(panel.getConversationHtml().contains("Step 2 of 6"));

		// a question during the lesson: the model hears which step the user is on
		model.text("Click the node tool, then below Rain.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How do I add it?"));
		settle(panel);
		JSONObject request = new JSONObject(model.bodies.get(model.bodies.size() - 1));
		String system = request.getJSONArray("messages").getJSONObject(0).getString("content");
		assertTrue(system, system.contains("A lesson is in progress") && system.contains("step 2 of 6"));

		SwingUtilities.invokeAndWait(() -> panel.endLesson());
		assertEquals(null, panel.getLessonForTest());
	}

	/** A lesson whose network cannot be opened says so and doesn't start. */
	@Test
	public void aLessonThatCannotOpenItsNetworkDoesNotStart() throws Exception {
		AssistantPanel panel = emptyPanel(new EmptyEditor(false));
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "lesson/first-network"));
		assertEquals(null, panel.getLessonForTest());
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "lesson/no-such-lesson"));
		assertEquals(null, panel.getLessonForTest());
	}

	/**
	 * An editor with one network open whose {@link AssistantPanel.Targets#create()} opens a
	 * second window and selects it, as File &gt; New does (#1274).
	 */
	private final class TwoWindows implements AssistantPanel.Targets {
		final NetworkSession second = new NetworkSession();
		final AssistantPanel.Target first;
		AssistantPanel.Target selected;
		int created;

		/** The first window is the test's session, editable. */
		TwoWindows() {
			this(new SessionWorkspace(session, registry));
		}

		/** The first window is {@code firstWorkspace} on the test's session (#1368: one in run mode). */
		TwoWindows(final Workspace firstWorkspace) {
			first = new AssistantPanel.Target() {
				public Object getKey() {
					return session;
				}

				public String getName() {
					return "Flu";
				}

				public Workspace getWorkspace() {
					return firstWorkspace;
				}
			};
			selected = first;
		}

		public AssistantPanel.Target current() {
			return selected;
		}

		public boolean canCreate() {
			return true;
		}

		public AssistantPanel.Target create() {
			ActionResult r = registry.run(second, "new_network", new JSONObject().put("name", "Untitled"));
			assertTrue(r.toString(), r.isOk());
			second.getUndoManager().discardAllEdits();
			final SessionWorkspace workspace = new SessionWorkspace(second, registry);
			created++;
			selected = new AssistantPanel.Target() {
				public Object getKey() {
					return second;
				}

				public String getName() {
					return "Untitled";
				}

				public Workspace getWorkspace() {
					return workspace;
				}
			};
			return selected;
		}
	}

	/**
	 * "Open a new network" (#1274): the model opens a window, builds there, and the open network
	 * is unchanged; the next message stays in the same conversation, in the new window.
	 */
	@Test
	public void aNewNetworkOpensAWindowAndLeavesTheOpenOneAlone() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		run("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		session.getUndoManager().discardAllEdits();
		TwoWindows editor = new TwoWindows();
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final AssistantPanel[] made = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(editor, settings, model, Locale.ENGLISH));
		AssistantPanel panel = made[0];

		model.calls("A new network first.", "new_network_window", "{}")
				.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Rain is there.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Open a new network and build one with me."));
		settle(panel);

		assertEquals(1, editor.created);
		assertNotNull(editor.second.getNetwork().getNode("Rain"));
		assertNull("the open network is unchanged", session.getNetwork().getNode("Rain"));
		assertEquals(1, session.getNetwork().getNodeCount());
		assertFalse(session.getUndoManager().canUndo());
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Opened a new network, Untitled, in its own window."));

		// the next message: same conversation, no "Now working on", edits in the new window
		model.calls(null, "add_node", "{'name': 'Grass', 'states': ['wet', 'dry']}").text("Grass too.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Add Grass."));
		settle(panel);
		assertNotNull(editor.second.getNetwork().getNode("Grass"));
		assertFalse(panel.getConversationHtml().contains("Now working on"));
		assertTrue("the first message is still in the conversation",
				panel.getConversationHtml().contains("Open a new network and build one with me."));
	}

	/**
	 * #1368: after the conversation moved to a new window, Undo on a card from the old window is
	 * explained by the old window. Here the old window is in run mode (not editable, undo refused)
	 * and the new one is editable: the status says to switch to edit mode, not that the network
	 * changed. Before the fix the panel asked the current (new) window and said the latter.
	 */
	@Test
	public void anOldCardsRefusedUndoIsExplainedByItsOwnWindow() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		session.getUndoManager().discardAllEdits();
		final boolean[] runMode = { false };
		Workspace firstWindow = new SessionWorkspace(session, registry) {
			@Override
			public boolean isEditable() {
				return !runMode[0];
			}

			@Override
			public boolean undo(javax.swing.undo.UndoableEdit step) {
				return !runMode[0] && super.undo(step); // a window in run mode refuses edits
			}
		};
		TwoWindows editor = new TwoWindows(firstWindow);
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final AssistantPanel[] made = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(editor, settings, model, Locale.ENGLISH));
		AssistantPanel panel = made[0];

		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls("Now a new one.", "new_network_window", "{}")
				.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Done.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Add Fever, then start a new network with Rain."));
		settle(panel);
		assertEquals(1, editor.created);
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertNotNull(editor.second.getNetwork().getNode("Rain"));

		runMode[0] = true; // the user compiles the old window
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "undo/1"));
		assertEquals("Switch to edit mode to apply changes.", panel.getStatusForTest());
		assertNotNull("the refused undo left Fever", session.getNetwork().getNode("Fever"));

		runMode[0] = false; // back in edit mode, the same card undoes in the old window
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "undo/1"));
		assertNull(session.getNetwork().getNode("Fever"));
		assertNotNull("the new window is untouched", editor.second.getNetwork().getNode("Rain"));
	}

	/**
	 * #1368: when opening the new window throws on the Swing thread, the opener answers null (the
	 * tool then reports not_opened) and logs the cause instead of dropping it.
	 */
	@Test
	public void aFailedNewWindowIsLogged() throws Exception {
		final IllegalStateException boom = new IllegalStateException("no window today");
		AssistantPanel.Targets failing = new AssistantPanel.Targets() {
			public AssistantPanel.Target current() {
				return sessionTarget().current();
			}

			public boolean canCreate() {
				return true;
			}

			public AssistantPanel.Target create() {
				throw boom;
			}
		};
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final AssistantPanel[] made = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(failing, settings, model, Locale.ENGLISH));
		final java.util.List<java.util.logging.LogRecord> logged = new java.util.ArrayList<java.util.logging.LogRecord>();
		java.util.logging.Handler handler = new java.util.logging.Handler() {
			public void publish(java.util.logging.LogRecord record) {
				logged.add(record);
			}

			public void flush() {
			}

			public void close() {
			}
		};
		boolean parentHandlers = AssistantPanel.LOG.getUseParentHandlers();
		AssistantPanel.LOG.setUseParentHandlers(false); // keep the expected warning out of the build log
		AssistantPanel.LOG.addHandler(handler);
		try {
			// off the Swing thread, as a turn calls it
			assertNull(made[0].windowOpener().open());
		} finally {
			AssistantPanel.LOG.removeHandler(handler);
			AssistantPanel.LOG.setUseParentHandlers(parentHandlers);
		}
		assertEquals(1, logged.size());
		assertEquals(java.util.logging.Level.WARNING, logged.get(0).getLevel());
		assertSame(boom, logged.get(0).getThrown());
	}

	/** A host where no network is open until {@link AssistantPanel.Targets#create()} starts one (#711). */
	private final class EmptyEditor implements AssistantPanel.Targets {
		boolean created;
		int opened;
		final boolean canCreate;

		EmptyEditor(boolean canCreate) {
			this.canCreate = canCreate;
		}

		public AssistantPanel.Target current() {
			return created ? sessionTarget().current() : null;
		}

		public boolean canCreate() {
			return canCreate;
		}

		public AssistantPanel.Target create() {
			if (!canCreate) {
				return null;
			}
			run("new_network", "{'name': 'Untitled'}");
			session.getUndoManager().discardAllEdits();
			created = true;
			return current();
		}

		public boolean open() {
			opened++;
			return true;
		}
	}

	private AssistantPanel emptyPanel(final EmptyEditor editor) throws Exception {
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final AssistantPanel[] ret = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> ret[0] = new AssistantPanel(editor, settings, model, Locale.ENGLISH));
		return ret[0];
	}

	/** Nothing open: the assistant starts a new network and builds in it (#711). */
	@Test
	public void withNothingOpenItStartsANetworkAndBuilds() throws Exception {
		EmptyEditor editor = new EmptyEditor(true);
		AssistantPanel panel = emptyPanel(editor);
		model.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Rain added.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Build me a small network."));
		settle(panel);
		assertTrue(editor.created);
		assertNotNull(session.getNetwork().getNode("Rain"));
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("No network was open, so I started a new one, Flu."));
		assertTrue("offers a file instead", html.contains("href='" + AssistantPanel.LINK + "open'"));
		assertFalse("no 'Now working on' for the first network", html.contains("Now working on"));
		assertTrue(html, html.contains("Added node Rain (yes, no)"));
	}

	/** A host that cannot create one: the note links to New network and Open a file. */
	@Test
	public void withNothingOpenTheNoteOffersNewAndOpen() throws Exception {
		EmptyEditor editor = new EmptyEditor(false);
		AssistantPanel panel = emptyPanel(editor);
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Hello"));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("href='" + AssistantPanel.LINK + "new'"));
		assertTrue(html, html.contains("href='" + AssistantPanel.LINK + "open'"));
		assertFalse("nothing was sent to the model", html.contains("Hello"));
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "open"));
		assertEquals(1, editor.opened);
	}

	/** The New network link starts one without sending anything. */
	@Test
	public void newNetworkLinkStartsOne() throws Exception {
		EmptyEditor editor = new EmptyEditor(true);
		AssistantPanel panel = emptyPanel(editor);
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "new"));
		assertTrue(editor.created);
		assertEquals("New network ready. Ask me to build it.", panel.getStatusForTest());
	}

	/** The message box is 3 lines when short and grows to 10, then scrolls (#711). */
	@Test
	public void messageBoxGrowsWithItsText() throws Exception {
		final int[] heights = new int[3];
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JTextArea area = new javax.swing.JTextArea();
			area.setLineWrap(true);
			area.setBorder(javax.swing.BorderFactory.createEmptyBorder());
			AssistantPanel.GrowingScroll scroll = new AssistantPanel.GrowingScroll(area);
			scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder());
			scroll.setSize(300, 100);
			scroll.doLayout();
			scroll.getViewport().doLayout();
			int line = area.getFontMetrics(area.getFont()).getHeight();
			heights[0] = scroll.getPreferredSize().height / line;
			area.setText("one\ntwo\nthree\nfour\nfive");
			area.setSize(300, area.getHeight());
			heights[1] = scroll.getPreferredSize().height / line;
			StringBuilder many = new StringBuilder();
			for (int i = 0; i < 30; i++) {
				many.append("line ").append(i).append('\n');
			}
			area.setText(many.toString());
			area.setSize(300, area.getHeight());
			heights[2] = scroll.getPreferredSize().height / line;
		});
		assertEquals("empty: the minimum", AssistantPanel.MIN_INPUT_ROWS, heights[0]);
		assertEquals("five lines", 5, heights[1]);
		assertEquals("capped", AssistantPanel.MAX_INPUT_ROWS, heights[2]);
	}

	/**
	 * A walkthrough (#711): the note, the blue evidence card and the answer appear in order; the
	 * card's Clear link takes the evidence out.
	 */
	@Test
	public void evidenceShowsAsACardWithClear() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls("Let's say we know it is flu.", "show_in_window", "{'evidence': {'Flu': 'yes'}}")
				.text("Now Flu is certain.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Show me flu."));
		settle(panel);
		String html = panel.getConversationHtml();
		int note = html.indexOf("Let's say we know it is flu.");
		int card = html.indexOf("Shown in your window");
		int answer = html.indexOf("Now Flu is certain.");
		assertTrue(html, note >= 0 && card > note && answer > card);
		assertTrue(html, html.contains("Flu = yes"));
		assertTrue(html, html.contains("data-kind='shown'"));
		assertTrue(html, html.contains("href='" + AssistantPanel.LINK + "clear/1'"));
		assertTrue(session.getEvidence().containsKey("Flu"));
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "clear/1"));
		assertTrue(session.getEvidence().isEmpty());
		assertEquals("Evidence cleared; the window shows the priors.", panel.getStatusForTest());
	}

	/** How often {@code what} is in the conversation. */
	private static int count(AssistantPanel panel, String what) {
		return panel.getConversationHtml().split(java.util.regex.Pattern.quote(what), -1).length - 1;
	}

	private AssistantPanel panel(AssistantPanel.Targets targets, boolean askFirst) throws Exception {
		File settings = folder.newFolder();
		AssistantSettings chosen = AssistantSettings.of(Provider.OLLAMA, null);
		chosen.setAskFirst(askFirst);
		chosen.save(settings);
		AssistantPanel[] made = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new AssistantPanel(targets, settings, model, Locale.ENGLISH));
		return made[0];
	}

	private void say(AssistantPanel panel, String message) throws Exception {
		SwingUtilities.invokeAndWait(() -> panel.sendForTest(message));
		settle(panel);
	}

	/** After a switch of network, Undo on the first card can't take a change of the second network (#3352). */
	@Test
	public void anOldCardsUndoIsOffAfterASwitchOfNetwork() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		TwoWindows editor = new TwoWindows();
		AssistantPanel panel = panel(editor, false);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Fever is there.");
		say(panel, "Add fever.");
		assertEquals(1, count(panel, AssistantPanel.LINK + "undo/1"));

		editor.create(); // the user opens another network
		model.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Rain is there.");
		say(panel, "Add rain.");
		assertEquals("only the new card has Undo", 1, count(panel, AssistantPanel.LINK + "undo/1"));
		assertEquals("the old one says why not", 1, count(panel, "so it has no Undo"));
		assertTrue(panel.getConversationHtml().indexOf("so it has no Undo") < panel.getConversationHtml()
				.indexOf(AssistantPanel.LINK + "undo/1"));

		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "undo/1"));
		assertNull("the new card undoes its own change", editor.second.getNetwork().getNode("Rain"));
		assertNotNull("the other network is as it was", session.getNetwork().getNode("Fever"));
	}

	/** Clear on an evidence card from another network leaves the evidence of the one open now (#3352). */
	@Test
	public void anOldEvidenceCardsClearIsOffAfterASwitchOfNetwork() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		run("add_node", "{'name': 'Flu', 'states': ['yes', 'no']}");
		run("add_node", "{'name': 'Cough', 'states': ['yes', 'no']}");
		TwoWindows editor = new TwoWindows();
		AssistantPanel panel = panel(editor, false);
		model.calls(null, "show_in_window", "{'evidence': {'Flu': 'yes'}}").text("Flu is certain.");
		say(panel, "Show me flu.");
		assertEquals(1, count(panel, AssistantPanel.LINK + "clear/1"));

		// the assistant itself moves to a new window, in the same conversation
		model.calls(null, "new_network_window", "{}")
				.calls(null, "add_node", "{'name': 'Rain', 'states': ['yes', 'no']}").text("Rain is there.");
		say(panel, "Open a new network with rain.");
		registry.run(editor.second, "set_evidence", new JSONObject("{\"evidence\": {\"Rain\": \"yes\"}}"));
		assertTrue(editor.second.getEvidence().containsKey("Rain"));
		assertEquals(0, count(panel, AssistantPanel.LINK + "clear/"));
		assertEquals(1, count(panel, "so it has no Clear"));
		String html = panel.getConversationHtml();
		assertTrue("the sentence stands below the bars", html.contains("Cough = yes")
				&& html.indexOf("Cough = yes") < html.indexOf("so it has no Clear"));
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "clear/1"));
		assertTrue("the new network's evidence stays", editor.second.getEvidence().containsKey("Rain"));
		assertTrue(session.getEvidence().containsKey("Flu"));
	}

	/** Settings › Save and start: a waiting proposal goes away and says so, and the message box works (#3352). */
	@Test
	public void saveAndStartTakesAWaitingProposalAway() throws Exception {
		AssistantPanel panel = fluPanel(true);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		say(panel, "Add fever.");
		assertTrue(panel.isProposalShown());

		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			panel.saveSetupForTest();
		});
		assertFalse(panel.isProposalShown());
		assertEquals(1, count(panel, "because a new conversation started"));
		assertNull("it was not made", session.getNetwork().getNode("Fever"));

		model.text("Hello.");
		say(panel, "Hi");
		assertEquals("the message box works again", 1, count(panel, "Hello."));
	}

	/** Settings › Save and start: Undo on the cards from before is off, and they say why (#3352). */
	@Test
	public void saveAndStartTurnsOldUndoOff() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}").text("Added.");
		say(panel, "Add fever.");
		SwingUtilities.invokeAndWait(() -> {
			panel.showSetup();
			panel.saveSetupForTest();
		});
		assertEquals(0, count(panel, AssistantPanel.LINK + "undo/"));
		assertEquals(1, count(panel, "so it has no Undo"));
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "undo/1"));
		assertNotNull(session.getNetwork().getNode("Fever"));
	}

	/** A lesson started while a proposal waits: the proposal goes away, and the lesson goes on (#3352). */
	@Test
	public void aLessonTakesAWaitingProposalAway() throws Exception {
		run("new_network", "{'name': 'Flu'}");
		TwoWindows editor = new TwoWindows();
		AssistantPanel panel = panel(editor, true);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		say(panel, "Add fever.");
		assertTrue(panel.isProposalShown());

		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "lesson/build-it"));
		assertFalse(panel.isProposalShown());
		assertEquals(1, count(panel, "because a new conversation started"));
		assertNotNull(panel.getLessonForTest());
		assertNull(session.getNetwork().getNode("Fever"));
		assertEquals(0, editor.second.getNetwork().getNodeCount());
		model.text("Hello.");
		say(panel, "Hi");
		assertEquals(1, count(panel, "Hello."));
	}

	/**
	 * A show with a target draws its probability as a bar with UnBBayes's number (issue #718);
	 * the evidence node itself gets no bar.
	 */
	@Test
	public void shownCardDrawsTargetsAsBars() throws Exception {
		AssistantPanel panel = fluPanel(false);
		run("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		run("add_edge", "{'from': 'Flu', 'to': 'Fever'}");
		run("set_cpt", "{'node': 'Fever', 'probabilities': [[0.8, 0.2], [0.1, 0.9]]}");
		model.calls(null, "show_in_window", "{'evidence': {'Flu': 'yes'}, 'targets': ['Fever']}").text("There.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Show me flu."));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("class='bars'"));
		assertTrue(html, html.contains("Fever = yes"));
		assertTrue(html, html.contains("80.0%"));
		assertTrue(html, html.contains("<td width='80%'"));
		assertFalse("no bar for the evidence", html.contains("Flu = yes</td>"));
	}

	/** A card says "is not" for a state that is ruled out, and shows what was observed of a number (#3775). */
	@Test
	public void shownCardSaysNotAndNumbers() throws Exception {
		AssistantPanel panel = fluPanel(false);
		run("add_node", "{'name': 'Heat', 'states': ['low', 'high']}");
		run("set_distribution", "{'node': 'Heat', 'distribution': 'uniform(0, 100)', 'type': 'Real[0..100]', 'unit': '°C'}");
		model.calls(null, "show_in_window", "{'evidence': {'Flu': {'not': 'yes'}, 'Heat': {'value': 85}}}").text("There.")
				.calls(null, "show_in_window", "{'evidence': {'Heat': {'range': [80, null]}}}").text("There.")
				.calls(null, "show_in_window", "{'evidence': {'Heat': {'range': [80, 92]}}}").text("There.")
				.calls(null, "show_in_window", "{'evidence': {'Heat': {'range': [null, null]}}}").text("There.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Show me no flu."));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Flu is not &quot;yes&quot;") || html.contains("Flu is not \"yes\""));
		assertTrue(html, html.contains("Heat = 85 °C"));
		for (String words : new String[] { "Heat: 80 °C or more", "Heat: 80 to 92 °C", "Heat: any value" }) {
			SwingUtilities.invokeAndWait(() -> panel.sendForTest("And now?"));
			settle(panel);
			html = panel.getConversationHtml();
			assertTrue(html, html.contains(words));
		}
	}

	/** Uncertain evidence is in words on the card, and not in the form that the model gets (#4361). */
	@Test
	public void shownCardSaysUncertainEvidence() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls(null, "show_in_window", "{'evidence': {'Flu': {'likelihood': [0.9, 0.2]}}}").text("There.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Show me."));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Flu: uncertain evidence"));
		assertFalse(html, html.contains("likelihood"));
	}

	/**
	 * The same walkthrough on a real editor window (its show compiles on the Swing thread): the
	 * card still comes before the answer.
	 */
	@Test
	public void evidenceCardOrderInTheEditor() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final unbbayes.prs.bn.ProbabilisticNetwork net = (unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO()
				.load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		final unbbayes.gui.NetworkWindow[] window = new unbbayes.gui.NetworkWindow[1];
		SwingUtilities.invokeAndWait(() -> window[0] = new unbbayes.gui.NetworkWindow(net));
		final AssistantPanel.Target target = AssistantWindow.target(new EditorWorkspace(window[0], registry));
		final AssistantPanel[] panel = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new AssistantPanel(() -> target, settings, model, Locale.ENGLISH));
		String node = net.getNodes().get(0).getName();
		String state = net.getNodes().get(0).getStateAt(0);
		model.calls("First the finding.", "query", "{'targets': ['" + node + "']}", "show_in_window",
				"{'evidence': {'" + node + "': '" + state + "'}}")
				.text("The answer.");
		SwingUtilities.invokeAndWait(() -> panel[0].sendForTest("Show me."));
		settle(panel[0]);
		String html = panel[0].getConversationHtml();
		int card = html.indexOf("Shown in your window");
		int answer = html.indexOf("The answer.");
		assertTrue(html, card >= 0 && answer > card);
	}

	/** "Not this state" and uncertain evidence on the same node are both on the card (#4361). */
	@Test
	public void shownCardSaysNotAndUncertainEvidence() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final unbbayes.prs.bn.ProbabilisticNetwork net = (unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO()
				.load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		final unbbayes.gui.NetworkWindow[] window = new unbbayes.gui.NetworkWindow[1];
		SwingUtilities.invokeAndWait(() -> window[0] = new unbbayes.gui.NetworkWindow(net));
		EditorWorkspace workspace = new EditorWorkspace(window[0], registry);
		assertTrue(workspace.show(new JSONObject()).isOk());
		SwingUtilities.invokeAndWait(() -> {
			unbbayes.prs.bn.TreeVariable smoker = (unbbayes.prs.bn.TreeVariable) net.getNode("Smoker");
			smoker.addLikeliHood(new float[] { .9f, .5f, .1f });
			window[0].getController().propagate();
			smoker.addFinding(0, true);
			window[0].getController().propagate();
		});
		final AssistantPanel.Target target = AssistantWindow.target(workspace);
		final AssistantPanel[] panel = new AssistantPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new AssistantPanel(() -> target, settings, model, Locale.ENGLISH));
		model.calls(null, "show_in_window", "{'evidence': {'Dyspnoea': 'no'}}").text("There.");
		SwingUtilities.invokeAndWait(() -> panel[0].sendForTest("Show me."));
		settle(panel[0]);
		String html = panel[0].getConversationHtml().replace("&quot;", "\"");
		assertTrue(html, html.contains("Smoker is not \"" + net.getNode("Smoker").getStateAt(0) + "\", and uncertain evidence"));
	}

	/**
	 * #930: the answer comes after the cards its turn posted, even when another SwingWorker's
	 * completion is pending. A SwingWorker's {@code done()} is delivered through Swing's shared,
	 * timer-driven submit queue, not straight through {@code invokeLater}. If another worker's
	 * batch is already waiting on the Swing thread, {@code done()} joins it and runs before the
	 * "Shown in your window" card posted earlier. CI hit this (run 48021245041). Here it is made
	 * certain: the Swing thread is held while another worker finishes and the turn runs.
	 */
	@Test
	public void answerComesAfterTheCardsWhenAnotherWorkerIsPending() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls("First the finding.", "show_in_window", "{'evidence': {'Flu': 'yes'}}").text("The answer.")
				.holdAt(0);
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Show me."));
		assertTrue("the model was asked", model.reached.await(10, java.util.concurrent.TimeUnit.SECONDS));

		// hold the Swing thread, then let another worker finish: its done() batch waits behind the hold
		final java.util.concurrent.CountDownLatch edtFree = new java.util.concurrent.CountDownLatch(1);
		SwingUtilities.invokeLater(() -> {
			try {
				edtFree.await(10, java.util.concurrent.TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		new javax.swing.SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() {
				return null;
			}
		}.execute();
		Thread.sleep(300); // the other worker's batch timer fires and queues behind the hold

		// the turn runs while the Swing thread is held: the card is posted, then the turn ends
		model.release.countDown();
		for (int i = 0; i < 500 && model.bodies.size() < 2; i++) {
			Thread.sleep(10);
		}
		Thread.sleep(300); // the turn's end is handed to the Swing thread
		edtFree.countDown();
		settle(panel);

		String html = panel.getConversationHtml();
		int card = html.indexOf("Shown in your window");
		int answer = html.indexOf("The answer.");
		assertTrue(html, card >= 0 && answer > card);
	}

	/** The header's Dock/Float button follows the host; the close button shows only when docked. */
	@Test
	public void dockButtonFollowsTheHost() throws Exception {
		AssistantPanel panel = fluPanel(false);
		final boolean[] docked = { false };
		final int[] closed = { 0 };
		SwingUtilities.invokeAndWait(() -> {
			assertFalse("no host, no button", panel.dockButtonForTest().isVisible());
			panel.setDock(new AssistantPanel.Dock() {
				public boolean isDocked() {
					return docked[0];
				}

				public void toggle() {
					docked[0] = !docked[0];
				}

				public void close() {
					closed[0]++;
				}
			});
			assertEquals("Dock", panel.dockButtonForTest().getText());
			assertFalse(panel.closeButtonForTest().isVisible());
			panel.dockButtonForTest().doClick();
			assertTrue(docked[0]);
			assertEquals("Float", panel.dockButtonForTest().getText());
			assertTrue(panel.closeButtonForTest().isVisible());
			panel.closeButtonForTest().doClick();
		});
		assertEquals(1, closed[0]);
	}

	@Test
	public void markdownEscapesHtmlAndKeepsTheBasics() {
		assertEquals("<p><b>bold</b> &lt;script&gt; <code>x</code></p>\n<ul>\n<li>item</li>\n</ul>",
				AssistantPanel.markdown("**bold** <script> `x`\n\n- item"));
		assertEquals("<p>a<br>b</p>", AssistantPanel.markdown("a\nb"));
		assertEquals(Collections.singletonList("a"), Collections.singletonList(AssistantPanel.escape("a")));
	}

	/** Tables become HTML tables Swing can draw (no thead/tbody, which its HTML 3.2 view ignores). */
	@Test
	public void markdownTables() {
		String html = AssistantPanel.markdown("| Lung cancer | Before |\n|---|---:|\n| yes | 5.5% |");
		assertTrue(html, html.startsWith("<table class='md' width='100%' cellspacing='0' cellpadding='5'"));
		assertTrue(html, html.contains("<th>Lung cancer</th>"));
		assertTrue(html, html.contains("<td align='right'>5.5%</td>"));
		assertFalse(html, html.contains("thead"));
		assertFalse(html, html.contains("tbody"));
	}

	/**
	 * Tables (issue #718): a shaded header row, then striped rows; a cell holding only a number
	 * is aligned right even when the Markdown didn't say so.
	 */
	@Test
	public void markdownTablesAreStripedWithNumbersRight() {
		String html = AssistantPanel.markdown("| Disease | Before |\n|---|---|\n| Lung cancer | 5.5% |\n"
				+ "| Tuberculosis | 0.0104 |\n| Bronchitis | 45% |");
		java.util.List<String> colours = new java.util.ArrayList<String>();
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("<tr bgcolor='([^']+)'>").matcher(html);
		while (m.find()) {
			colours.add(m.group(1));
		}
		assertEquals(html, 4, colours.size());
		assertFalse("header differs from rows", colours.get(0).equals(colours.get(1)));
		assertFalse("stripes alternate", colours.get(1).equals(colours.get(2)));
		assertEquals("and come back", colours.get(1), colours.get(3));
		assertTrue(html, html.contains("<td align='right'>5.5%</td>"));
		assertTrue(html, html.contains("<td align='right'>0.0104</td>"));
		assertTrue(html, html.contains("<td>Lung cancer</td>"));
	}

	/** Fenced code becomes a shaded box with its language above it; the code stays escaped. */
	@Test
	public void markdownCodeBlocks() {
		String html = AssistantPanel.markdown("```java\nint x = a < b ? 1 : 2;\n```");
		assertTrue(html, html.startsWith("<table class='code' width='100%'"));
		assertTrue(html, html.contains("<div class='lang'>java</div>"));
		assertTrue(html, html.contains("<pre>int x = a &lt; b ? 1 : 2;\n</pre>"));
		String plain = AssistantPanel.markdown("```\nplain\n```");
		assertTrue(plain, plain.contains("<pre>plain\n</pre>"));
		assertFalse(plain, plain.contains("class='lang'"));
	}

	/** Undo and Clear are framed like small buttons, and a flagged number sits in a tinted box. */
	@Test
	public void pillsAndFlagBox() {
		String pill = AssistantPanel.pill(AssistantPanel.LINK + "undo/3", "Undo", java.awt.Color.WHITE);
		assertTrue(pill, pill.startsWith("<table class='pill'"));
		assertTrue(pill, pill.contains("<a href='" + AssistantPanel.LINK + "undo/3'>Undo</a>"));
		String flag = AssistantPanel.flagBox("Not from UnBBayes: 0.37 <b>");
		assertTrue(flag, flag.startsWith("<table class='flag' width='100%'"));
		assertTrue(flag, flag.contains("0.37 &lt;b&gt;"));
	}

	@Test
	public void mixMovesBetweenColours() {
		java.awt.Color to = new java.awt.Color(100, 200, 250);
		assertEquals(new java.awt.Color(50, 100, 125), AssistantPanel.mix(java.awt.Color.BLACK, to, 0.5));
		assertEquals(to, AssistantPanel.mix(java.awt.Color.BLACK, to, 1));
		assertEquals(to, AssistantPanel.mix(null, to, 0.3));
	}

	// ---------------------------------------------------------------------------------------
	// pacing (issue #723)

	/** Stop, clicked while the model works: the turn ends, the change made stays, the panel says so. */
	@Test
	public void stopEndsTheTurnAndKeepsTheChanges() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.calls("First, the symptom.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls("Now the link.", "add_edge", "{'from': 'Flu', 'to': 'Fever'}").text("Done.").holdAt(1);
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Build a symptom."));
		model.awaitHold();
		final JButton button = panel.sendButtonForTest();
		SwingUtilities.invokeAndWait(() -> {
			assertTrue("the send button is Stop while busy", button.isEnabled());
			assertEquals("Stop", button.getAccessibleContext().getAccessibleName());
			button.doClick();
			assertEquals("Stopping after the current step...", panel.getStatusForTest());
			assertFalse("one click", button.isEnabled());
		});
		model.release.countDown();
		settle(panel);

		assertNotNull("the change stays", session.getNetwork().getNode("Fever"));
		assertTrue("the next reply's edit did not run", session.getNetwork().getNode("Fever").getParents().isEmpty());
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Stopped. The changes made so far stay"));
		assertTrue("with its Undo", html.contains("href='" + AssistantPanel.LINK + "undo/1'"));
		assertFalse("no answer", html.contains("Done."));
		SwingUtilities.invokeAndWait(() -> {
			assertEquals("Send", button.getAccessibleContext().getAccessibleName());
			assertTrue(button.isEnabled());
		});
	}

	/** Step by step: a build pauses after its first change until Next. */
	@Test
	public void stepByStepPausesAfterEachChangeUntilNext() throws Exception {
		AssistantPanel panel = fluPanel(false);
		SwingUtilities.invokeAndWait(() -> {
			assertFalse("off by default", panel.stepBoxForTest().isSelected());
			panel.stepBoxForTest().doClick();
		});
		assertTrue("remembered", AssistantWindow.preferences.getBoolean(AssistantPanel.STEP_BY_STEP_KEY, false));
		model.calls("First, the symptom.", "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls("Now the link.", "add_edge", "{'from': 'Flu', 'to': 'Fever'}").text("Done.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Build a symptom."));
		settle(panel);

		assertTrue(panel.isNextShown());
		assertNotNull(session.getNetwork().getNode("Fever"));
		assertTrue("paused before the link", session.getNetwork().getNode("Fever").getParents().isEmpty());
		assertEquals("one model call so far", 1, model.chats);
		assertTrue(panel.getConversationHtml().contains("First, the symptom."));

		SwingUtilities.invokeAndWait(() -> panel.next());
		settle(panel);
		assertTrue("paused after the link", panel.isNextShown());
		assertEquals(1, session.getNetwork().getNode("Fever").getParents().size());

		SwingUtilities.invokeAndWait(() -> panel.next());
		settle(panel);
		assertFalse(panel.isNextShown());
		assertTrue(panel.getConversationHtml().contains("Done."));
	}

	/**
	 * A paused step whose note has a flagged number (or the turn's sources) still shows Next, so
	 * the walkthrough doesn't stall (review of #767).
	 */
	@Test
	public void pausedStepWithAFlagStillShowsNext() throws Exception {
		AssistantPanel panel = fluPanel(false);
		SwingUtilities.invokeAndWait(() -> panel.stepBoxForTest().doClick());
		model.calls("First, the symptom; about 0.37 of patients get it.", "add_node",
				"{'name': 'Fever', 'states': ['yes', 'no']}").text("Done.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Build a symptom."));
		settle(panel);
		assertTrue(panel.getConversationHtml(), panel.getConversationHtml().contains("0.37"));
		assertTrue("Next despite the flag", panel.isNextShown());
	}

	/** The box's state is read back from the preferences in a new panel. */
	@Test
	public void stepByStepIsRemembered() throws Exception {
		AssistantWindow.preferences.putBoolean(AssistantPanel.STEP_BY_STEP_KEY, true);
		AssistantPanel panel = fluPanel(false);
		assertTrue(panel.stepBoxForTest().isSelected());
	}

	/** A streamed reply shows as a grey draft while it is written, then as the answer. */
	@Test
	public void streamedTextShowsAsADraft() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.streamed("Flu is ", "a node with two states.").holdAt(0);
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("What is Flu?"));
		model.awaitHold();
		String draft = null;
		for (int i = 0; i < 500 && draft == null; i++) {
			final String[] seen = new String[1];
			SwingUtilities.invokeAndWait(() -> seen[0] = panel.getDraftForTest());
			draft = seen[0];
			Thread.sleep(5);
		}
		assertEquals("Flu is ", draft);
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(panel.getConversationHtml(), panel.getConversationHtml().contains("<div class='draft'>"));
			assertEquals("Writing...", panel.getStatusForTest());
		});
		model.release.countDown();
		settle(panel);
		String html = panel.getConversationHtml();
		assertFalse(html, html.contains("class='draft'"));
		assertTrue(html, html.contains("Flu is a node with two states."));
	}

	/** Stop while a reply is streamed: it is cut off and not shown. */
	@Test
	public void stopCutsAStreamedReplyOff() throws Exception {
		AssistantPanel panel = fluPanel(false);
		model.streamed("I will now ", "explain everything.").holdAt(0);
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Explain."));
		model.awaitHold();
		SwingUtilities.invokeAndWait(() -> panel.sendButtonForTest().doClick());
		model.release.countDown();
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("Stopped."));
		assertFalse(html, html.contains("explain everything"));
		assertFalse(html, html.contains("class='draft'"));
	}
	/** A panel in {@code locale}, for the card texts (#1570). */
	private AssistantPanel panel(Locale locale) throws Exception {
		final AssistantPanel[] ret = new AssistantPanel[1];
		final File settings = folder.newFolder();
		SwingUtilities.invokeAndWait(() -> ret[0] = new AssistantPanel(sessionTarget(), settings, model, locale));
		return ret[0];
	}

	/** The card text of {@code tool} called with {@code args} (single quotes for double). */
	private static String card(AssistantPanel panel, String tool, String args) {
		return panel.describe(new ChatClient.ToolCall("1", tool, new JSONObject(args.replace('\'', '"'))), null);
	}

	/**
	 * Every edit tool the model is offered has a card in plain words of its own, in English and
	 * Portuguese: not the fallback and not the raw arguments. Since #862 a new action reaches the
	 * model without a change here, so this fails until it gets its text (#1570).
	 */
	@Test
	public void everyOfferedEditToolHasACardInPlainWords() throws Exception {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			AssistantPanel panel = panel(locale);
			for (String tool : Assistant.EDIT_TOOLS) {
				String text = card(panel, tool, "{'name': 'L', 'node': 'L', 'from': 'S', 'to': 'L'}");
				// the fallback names the tool, and raw arguments have braces: neither may show
				assertFalse(locale + " " + tool + ": " + text, text.contains("{") || text.contains(tool));
			}
		}
	}

	/** The new tools' cards say what changed, with the arguments that matter (#1570). */
	@Test
	public void theNewToolsCardsSayWhatChanged() throws Exception {
		AssistantPanel panel = panel(Locale.ENGLISH);
		assertEquals("Coloured node L #FF0000", card(panel, "set_node_color", "{'name': 'L', 'color': '#FF0000'}"));
		assertEquals("Gave node L its default colour", card(panel, "set_node_color", "{'name': 'L'}"));
		assertEquals("Renamed the network to Chest clinic", card(panel, "rename_network", "{'name': 'Chest clinic'}"));
		assertEquals("Made E an explanation node", card(panel, "set_explanation", "{'name': 'E', 'explanation': true}"));
		assertEquals("Made E a plain node", card(panel, "set_explanation", "{'name': 'E', 'explanation': false}"));
		assertEquals("Arranged the nodes in folders",
				card(panel, "set_hierarchy", "{'hierarchy': [{'folder': 'Causes', 'items': ['S', 'A']}]}"));
		assertEquals("Removed the node folders", card(panel, "set_hierarchy", "{'hierarchy': []}"));
		assertEquals("Filled in the table of L from counts", card(panel, "set_cpt_from_counts", "{'node': 'L', 'counts': []}"));
		assertEquals("Gave T the distribution normal(60, 5)",
				card(panel, "set_distribution", "{'node': 'T', 'type': 'Real', 'distribution': 'normal(60, 5)'}"));
		AssistantPanel pt = panel(new Locale("pt", "BR"));
		assertEquals("Cor do nó L mudada para #FF0000", card(pt, "set_node_color", "{'name': 'L', 'color': '#FF0000'}"));
		assertEquals("Tabela de L preenchida a partir de contagens", card(pt, "set_cpt_from_counts", "{'node': 'L'}"));
	}

	/**
	 * A tool with no text of its own, such as an action added later, still reads in plain words:
	 * its name and node, never the raw arguments (#1570).
	 */
	@Test
	public void aToolWithNoTextOfItsOwnNeverShowsItsRawArguments() throws Exception {
		AssistantPanel panel = panel(Locale.ENGLISH);
		assertEquals("Ran future_tool on L", card(panel, "future_tool", "{'node': 'L', 'x': 1}"));
		assertEquals("Ran future_tool", card(panel, "future_tool", "{'x': 1}"));
		assertEquals("future_tool executado em L", card(panel(new Locale("pt", "BR")), "future_tool", "{'name': 'L'}"));
	}

	/**
	 * Save conversation (#1724), in process: a short conversation with a tool call that works
	 * and one that fails, saved. The JSON parses and has the model and every tool call; the
	 * networks before and after reopen in UnBBayes; the key from the settings is in no file.
	 */
	@Test
	public void aConversationIsSavedWithoutTheKey() throws Exception {
		String key = "sk-TEST-0123456789abcdef";
		File settings = folder.newFolder();
		AssistantSettings saved = AssistantSettings.of(Provider.OLLAMA, key);
		saved.setModel("qwen3.5:9b");
		saved.save(settings);
		run("new_network", "{'name': 'Flu'}");
		run("add_node", "{'name': 'Flu', 'states': ['yes', 'no']}");
		session.getUndoManager().discardAllEdits();
		AssistantPanel panel = panel(settings);
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}")
				.calls(null, "add_edge", "{'from': 'Flu', 'to': 'Nope'}")
				.text("Fever added; Nope does not exist.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("Add fever and link it."));
		settle(panel);

		File out = folder.newFolder();
		final unbbayes.assistant.ConversationExport.Saved[] files = new unbbayes.assistant.ConversationExport.Saved[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				files[0] = panel.saveConversationTo(out, new unbbayes.assistant.ConversationExport.Parts());
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
		});
		assertEquals(4, files[0].files().size());
		JSONObject json = new JSONObject(new String(java.nio.file.Files.readAllBytes(files[0].json.toPath()), "UTF-8"));
		assertEquals("qwen3.5:9b", json.getJSONObject("assistant").getString("model"));
		assertTrue(json.getJSONObject("assistant").has("unbbayesVersion"));
		org.json.JSONArray entries = json.getJSONArray("entries");
		assertEquals("Add fever and link it.", entries.getJSONObject(0).getString("text"));
		org.json.JSONArray calls = entries.getJSONObject(1).getJSONArray("toolCalls");
		assertEquals(entries.toString(2), 2, calls.length());
		// the failed call is a step, the edit that ran a change: the log keeps steps first
		JSONObject failed = calls.getJSONObject(0);
		JSONObject added = calls.getJSONObject(1);
		assertFalse(failed.getBoolean("ok"));
		assertTrue(failed.getString("error"), failed.getString("error").contains("Nope"));
		assertEquals("add_node", added.getString("tool"));
		assertTrue(added.getBoolean("ok"));
		assertEquals("Fever", added.getJSONObject("arguments").getString("name"));

		unbbayes.prs.bn.ProbabilisticNetwork before = (unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO()
				.load(files[0].before);
		unbbayes.prs.bn.ProbabilisticNetwork after = (unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO()
				.load(files[0].after);
		assertNotNull(before.getNode("Flu"));
		assertNull(before.getNode("Fever"));
		assertNotNull(after.getNode("Fever"));

		for (File f : files[0].files()) {
			String text = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8");
			assertFalse(f.getName(), text.contains(key));
			assertFalse(f.getName(), text.contains(System.getProperty("user.home") + File.separator));
		}
		String url = panel.reportUrl(files[0]);
		assertTrue(url, url.startsWith("https://github.com/UnBBayes/unbbayes/issues/new?labels=project%3Aassistant&"));
		assertTrue(url, url.contains(files[0].json.getName()));
		assertFalse("the report names files, not their folder", url.contains(java.net.URLEncoder.encode(out.getPath(), "UTF-8")));
	}
}
