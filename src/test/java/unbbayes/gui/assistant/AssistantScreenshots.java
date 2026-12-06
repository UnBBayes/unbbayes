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
		// the real posteriors the scripted reply quotes: before and after an abnormal X-ray
		JSONObject query = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L"))
				.put("evidence", new JSONObject().put("X", "yes"))).getData();
		double lung = query.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
		JSONObject prior = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L")))
				.getData();
		double before = prior.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
		boolean pt = "pt".equals(locale.getLanguage());
		Locale numbers = pt ? new Locale("pt", "BR") : Locale.ROOT;

		ScriptedTransport model = new ScriptedTransport();
		model.ollamaModels = java.util.Collections.emptyList(); // Ollama runs but has no model, as on the Mac
		model.calls(null, "query", "{'targets': ['L']}", "query", "{'targets': ['L'], 'evidence': {'X': 'yes'}}");
		model.text(pt
				? String.format(numbers, "Com o raio X anormal, a chance de câncer de pulmão sobe de %.1f%% para **%.1f%%**.%n%n"
						+ "| Câncer de pulmão | Antes | Raio X anormal |%n|---|---:|---:|%n| yes | %.1f%% | %.1f%% |%n"
						+ "| no | %.1f%% | %.1f%% |%n%nO raio X também é positivo na tuberculose, então o aumento é "
						+ "grande mas não decisivo.", before * 100, lung * 100, before * 100, lung * 100,
						(1 - before) * 100, (1 - lung) * 100)
				: String.format(numbers, "With an abnormal X-ray, lung cancer rises from %.1f%% to **%.1f%%**.%n%n"
						+ "| Lung cancer | Before | X-ray abnormal |%n|---|---:|---:|%n| yes | %.1f%% | %.1f%% |%n"
						+ "| no | %.1f%% | %.1f%% |%n%nThe X-ray is also positive with tuberculosis, so the rise is "
						+ "large but not conclusive.", before * 100, lung * 100, before * 100, lung * 100,
						(1 - before) * 100, (1 - lung) * 100));
		// the edit runs at once (issue #702), then the model says what it did
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'bronchitis', 'to': 'Fever'}");
		model.text(pt ? "Pronto. A tabela de Fever começa uniforme; me diga P(Fever | B) e eu preencho."
				: "Done. Fever's table starts uniform; tell me P(Fever | B) and I'll fill it in.");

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
			frame[0].setSize(460, 720);
			frame[0].validate();
		});
		if (chat) {
			ask(panel[0], pt ? "Se o raio X for anormal, qual a chance de câncer de pulmão?"
					: "If the X-ray is abnormal, how likely is lung cancer?");
			ask(panel[0], pt ? "Adicione um sintoma de febre causado por bronquite." : "Add a fever symptom caused by bronchitis.");
		}
		SwingUtilities.invokeAndWait(() -> {
			frame[0].validate();
			frame[0].setSize(460, 720);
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
