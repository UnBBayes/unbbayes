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
		model.calls(null, "query", "{'targets': ['Flu']}").text("P(Flu = yes) is **0.1**; I made up 0.37.");
		SwingUtilities.invokeAndWait(() -> panel.sendForTest("How likely is flu?"));
		settle(panel);
		String html = panel.getConversationHtml();
		assertTrue(html, html.contains("How likely is flu?"));
		assertTrue(html, html.contains("<b>0.1</b>"));
		assertTrue(html, html.contains("Ran query"));
		assertTrue(html, html.contains("Not from UnBBayes: 0.37"));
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

	/** Example questions on the welcome screen send themselves. */
	@Test
	public void exampleQuestionsSend() throws Exception {
		AssistantPanel panel = fluPanel(false);
		assertTrue(panel.getConversationHtml().contains(AssistantPanel.LINK + "ask/1"));
		model.text("About 49%.");
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "ask/1"));
		settle(panel);
		assertTrue(panel.getConversationHtml().contains("How likely is lung cancer if the X-ray is abnormal?"));
		assertTrue(panel.getConversationHtml().contains("About 49%."));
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
		assertTrue(html, html.startsWith("<table class='md' cellspacing='0' cellpadding='3'>"));
		assertTrue(html, html.contains("<th>Lung cancer</th>"));
		assertTrue(html, html.contains("<td align='right'>5.5%</td>"));
		assertFalse(html, html.contains("thead"));
		assertFalse(html, html.contains("tbody"));
	}

	@Test
	public void mixMovesBetweenColours() {
		java.awt.Color to = new java.awt.Color(100, 200, 250);
		assertEquals(new java.awt.Color(50, 100, 125), AssistantPanel.mix(java.awt.Color.BLACK, to, 0.5));
		assertEquals(to, AssistantPanel.mix(java.awt.Color.BLACK, to, 1));
		assertEquals(to, AssistantPanel.mix(null, to, 0.3));
	}
}
