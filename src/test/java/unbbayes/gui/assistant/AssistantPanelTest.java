package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.SwingUtilities;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.assistant.AssistantSettings;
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

					public boolean isEditable() {
						return true;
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

	@Test
	public void setupSavesSettingsAndThenChats() throws Exception {
		File settings = folder.newFolder();
		model.ollamaModels = Arrays.asList("llama3.2:latest");
		AssistantPanel panel = panel(settings);
		assertTrue("no settings yet: the setup screen", panel.getConversationHtml().isEmpty());

		// with a running Ollama that has a model, Ollama and its model are the default
		SwingUtilities.invokeAndWait(() -> panel.saveSetupForTest());
		AssistantSettings saved = AssistantSettings.load(settings);
		assertEquals(Provider.OLLAMA, saved.getProvider());
		assertEquals("llama3.2:latest", saved.getModel());
		assertNull(saved.getApiKey());
		assertTrue(panel.getConversationHtml().contains("I take every number from UnBBayes"));
	}

	@Test
	public void withoutOllamaGeminiIsTheDefaultAndNeedsAKey() throws Exception {
		File settings = folder.newFolder();
		model.ollamaModels = null;
		AssistantPanel panel = panel(settings);
		SwingUtilities.invokeAndWait(() -> panel.saveSetupForTest());
		assertFalse("no key: not saved", new File(settings, AssistantSettings.FILE_NAME).exists());
		assertEquals(Provider.GEMINI, panel.selectedProviderForTest());
	}

	@Test
	public void answersAndProposalsGoThroughTheEngine() throws Exception {
		File settings = folder.newFolder();
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		run("new_network", "{'name': 'Flu'}");
		run("add_node", "{'name': 'Flu', 'states': ['yes', 'no']}");
		run("set_cpt", "{'node': 'Flu', 'probabilities': [0.1, 0.9]}");
		AssistantPanel panel = panel(settings);

		model.calls(null, "query", "{'targets': ['Flu']}").text("P(Flu = yes) is **0.1**; I made up 0.37.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("How likely is flu?"));
		assertTrue(html, html.contains("<b>0.1</b>"));
		assertTrue(html, html.contains("Ran query"));
		assertTrue(html, html.contains("Not from UnBBayes: 0.37"));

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

	@Test
	public void markdownIsEscapedFirst() {
		assertEquals("<b>bold</b> &lt;script&gt; <code>x</code><br>&bull; item<br>",
				AssistantPanel.markdown("**bold** <script> `x`\n- item"));
		assertEquals(Collections.singletonList("a"), Collections.singletonList(AssistantPanel.escape("a")));
	}
}
