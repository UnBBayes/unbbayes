package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.assistant.Assistant;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.ChatClient;
import unbbayes.assistant.Provider;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * A build the model leaves half done is finished in the real editor window (#3069), which goes
 * back to edit mode at every edit and tells default tables by their values.
 */
public class EditorFinishesBuildsTest {

	/**
	 * The model sets a fair coin (equal numbers, on purpose) and stops with a promise. The coin
	 * counts as filled in, and the window ends arranged, in run mode, with the bars.
	 */
	@Test
	public void theWindowEndsCompiledAndAFairCoinCounts() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("Coin");
		NetworkWindow[] window = new NetworkWindow[1];
		SwingUtilities.invokeAndWait(() -> window[0] = new NetworkWindow(net));
		ScriptedTransport model = new ScriptedTransport();
		Assistant assistant = new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), model),
				new EditorWorkspace(window[0], ActionRegistry.standard()), ActionRegistry.standard(), null,
				Locale.ENGLISH, false);
		model.calls(null, "add_node", "{'name': 'Coin', 'states': ['heads', 'tails']}", "add_node",
				"{'name': 'Win', 'states': ['yes', 'no']}", "add_edge", "{'from': 'Coin', 'to': 'Win'}");
		model.calls(null, "set_cpt", "{'node': 'Coin', 'probabilities': [0.5, 0.5], 'source': 'llm'}", "set_cpt",
				"{'node': 'Win', 'rows': [{'given': {'Coin': 'heads'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Coin': 'tails'}, 'probabilities': [0.1, 0.9]}], 'source': 'llm'}");
		model.text("Now I'll show it.");
		model.text("Built.");

		Assistant.Turn turn = assistant.ask("Build me a network about winning a coin toss.");

		assertEquals("Built.", turn.getText());
		assertEquals(1, turn.getShown().size());
		SwingUtilities.invokeAndWait(() -> assertTrue("run mode", window[0].isCompiled()));
		assertTrue("cause above effect",
				net.getNode("Coin").getPosition().getY() < net.getNode("Win").getPosition().getY());
	}
}
