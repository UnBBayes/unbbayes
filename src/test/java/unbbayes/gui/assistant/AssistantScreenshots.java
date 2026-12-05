package unbbayes.gui.assistant;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.Provider;
import unbbayes.assistant.SessionWorkspace;
import unbbayes.assistant.Workspace;
import unbbayes.gui.Theme;

/**
 * Makes the assistant panel's screenshots for the docs and the pull request (issue #489):
 * setup and chat, light and dark, English and Portuguese. Needs a display. The model's replies
 * are scripted; every number in them comes from a real UnBBayes query on asia.net.
 * <p>
 * {@code mvn -o test-compile} then run this class with the test classpath and an output
 * folder as its argument.
 */
public class AssistantScreenshots {

	public static void main(String[] args) throws Exception {
		File out = new File(args.length > 0 ? args[0] : "target/assistant-screenshots");
		out.mkdirs();
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			String suffix = theme == Theme.DARK ? "dark" : "light";
			shoot(theme, Locale.ENGLISH, false, new File(out, "assistant-setup-" + suffix + ".png"));
			shoot(theme, Locale.ENGLISH, true, new File(out, "assistant-chat-" + suffix + ".png"));
		}
		shoot(Theme.LIGHT, new Locale("pt", "BR"), true, new File(out, "assistant-chat-pt-light.png"));
		System.out.println("Screenshots in " + out.getAbsolutePath());
		System.exit(0);
	}

	private static void shoot(Theme theme, Locale locale, boolean chat, File file) throws Exception {
		final ActionRegistry registry = ActionRegistry.standard();
		final NetworkSession session = new NetworkSession();
		ActionResult opened = registry.run(session, "open_network",
				new JSONObject().put("path", new File("examples/bn/net/asia.net").getAbsolutePath()));
		if (!opened.isOk()) {
			throw new IllegalStateException(opened.toString());
		}
		// the real posterior the scripted reply quotes
		JSONObject query = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L"))
				.put("evidence", new JSONObject().put("X", "yes"))).getData();
		double lung = query.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
		boolean pt = "pt".equals(locale.getLanguage());

		ScriptedTransport model = new ScriptedTransport();
		model.ollamaModels = java.util.Collections.emptyList(); // Ollama runs but has no model, so setup shows the Gemini path
		model.calls(null, "query", "{'targets': ['L'], 'evidence': {'X': 'yes'}}");
		model.text(pt
				? String.format(new Locale("pt", "BR"), "Com o raio X anormal, P(L = yes | X = yes) = **%.4f** (cerca de %.1f%%)."
						+ "%nO raio X é positivo também na tuberculose, então "
						+ "o aumento é grande mas não decisivo. Quer ver o efeito de saber que a pessoa fuma?",
						lung, lung * 100)
				: String.format(Locale.ROOT, "With an abnormal X-ray, P(L = yes | X = yes) = **%.4f** (about %.1f%%)."
						+ "%nThe X-ray is also positive with tuberculosis, so "
						+ "the rise is large but not conclusive. Want to see what knowing the person smokes adds?",
						lung, lung * 100));
		model.calls(pt ? "Vou adicionar o nó Fever (febre) com Bronchitis (B) como causa. A tabela fica uniforme "
				+ "até você me dar P(Fever | B)." : "I'll add a Fever node with Bronchitis (B) as its cause. Its "
				+ "table stays uniform until you give me P(Fever | B).",
				"add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge", "{'from': 'B', 'to': 'Fever'}");

		// a throwaway home, so the setup screen shows ~/.unbbayes as it does for a user
		File home = Files.createTempDirectory("assistant-shots").toFile();
		System.setProperty("user.home", home.getPath());
		File settings = new File(home, ".unbbayes");
		if (chat) {
			AssistantSettings ollama = AssistantSettings.of(Provider.OLLAMA, null);
			ollama.save(settings);
		}
		final AssistantPanel[] panel = new AssistantPanel[1];
		final JFrame[] frame = new JFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			theme.apply();
			panel[0] = new AssistantPanel(() -> new AssistantPanel.Target() {
				public Object getKey() {
					return session;
				}

				public String getName() {
					return "asia";
				}

				public Workspace getWorkspace() {
					return new SessionWorkspace(session, registry);
				}

				public boolean isEditable() {
					return true;
				}
			}, settings, model, locale);
			frame[0] = new JFrame();
			frame[0].setContentPane(panel[0]);
			frame[0].pack(); // displayable, not shown
			frame[0].setSize(460, 640);
			frame[0].validate();
		});
		if (chat) {
			ask(panel[0], pt ? "Se o raio X for anormal, qual a chance de câncer de pulmão?"
					: "If the X-ray is abnormal, how likely is lung cancer?");
			ask(panel[0], pt ? "Adicione um sintoma de febre causado por bronquite." : "Add a fever symptom caused by bronchitis.");
		}
		SwingUtilities.invokeAndWait(() -> {
			frame[0].validate();
			frame[0].setSize(460, 640);
			frame[0].validate();
			panel[0].scrollToEnd();
			frame[0].validate();
			BufferedImage image = new BufferedImage(panel[0].getWidth() * 2, panel[0].getHeight() * 2,
					BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			panel[0].printAll(g);
			g.dispose();
			try {
				ImageIO.write(image, "png", file);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			frame[0].dispose();
		});
	}

	private static void ask(AssistantPanel panel, String question) throws Exception {
		SwingUtilities.invokeAndWait(() -> panel.sendForTest(question));
		for (int i = 0; i < 500; i++) {
			final boolean[] busy = new boolean[1];
			SwingUtilities.invokeAndWait(() -> busy[0] = panel.isBusy());
			if (!busy[0]) {
				break;
			}
			Thread.sleep(10);
		}
		SwingUtilities.invokeAndWait(() -> {
		});
		Thread.sleep(200); // the caret scroll runs after the text is set
		SwingUtilities.invokeAndWait(panel::scrollToEnd);
	}
}
