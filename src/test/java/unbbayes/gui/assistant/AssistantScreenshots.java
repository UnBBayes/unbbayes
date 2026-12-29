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
 * <p>
 * Each conversation picture is scrolled so the question of the turn it shows is at the top
 * ({@link AssistantPanel#scrollToLastQuestion()}, #2237), and light and dark are painted at
 * the same size, so the two crops match.
 */
public class AssistantScreenshots {

	public static void main(String[] args) throws Exception {
		File out = new File(args.length > 0 ? args[0] : "target/assistant-screenshots");
		out.mkdirs();
		if (args.length > 1 && "welcome".equals(args[1])) {
			// only the welcome with its starter buttons (#1855), for a quick retake
			welcomeShots(out);
			System.exit(0);
		}
		if (args.length > 1 && "save".equals(args[1])) {
			// only Save conversation (#1724, #1876): the panel, the save dialog and the saved message
			for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
				save(theme, Locale.ENGLISH, out, theme == Theme.DARK ? "dark" : "light");
			}
			save(Theme.LIGHT, new Locale("pt", "BR"), out, "pt-light");
			System.exit(0);
		}
		if (args.length > 1 && "build".equals(args[1])) {
			// only the build scenario (#1725), for a quick retake
			for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
				build(theme, Locale.ENGLISH, new File(out, "assistant-build-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
			}
			build(Theme.LIGHT, new Locale("pt", "BR"), new File(out, "assistant-build-pt-light.png"));
			System.exit(0);
		}
		if (args.length > 1 && "where".equals(args[1])) {
			// only where Ollama's model runs (#3475, #3479, #3470): the set-up and the chat's line
			for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
				String name = "pt".equals(locale.getLanguage()) ? "pt-" : "";
				for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
					where(theme, locale, new File(out, "where-" + name + (theme == Theme.DARK ? "dark" : "light") + ".png"));
				}
			}
			System.exit(0);
		}
		if (args.length > 1 && "setup".equals(args[1])) {
			// only the setup screen (#2906): Gemini with its notes, and nothing chosen yet
			for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
				String suffix = theme == Theme.DARK ? "dark" : "light";
				for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
					String name = ("pt".equals(locale.getLanguage()) ? "pt-" : "") + suffix + ".png";
					shoot(theme, locale, false, new File(out, "assistant-setup-" + name));
					shoot(theme, locale, false, null, new File(out, "assistant-setup-none-" + name));
				}
			}
			System.exit(0);
		}
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			String suffix = theme == Theme.DARK ? "dark" : "light";
			shoot(theme, Locale.ENGLISH, false, new File(out, "assistant-setup-" + suffix + ".png"));
			shoot(theme, Locale.ENGLISH, true, new File(out, "assistant-chat-" + suffix + ".png"));
		}
		shoot(Theme.LIGHT, new Locale("pt", "BR"), true, new File(out, "assistant-chat-pt-light.png"));
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			docked(theme, Locale.ENGLISH, new File(out, "assistant-docked-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		docked(Theme.LIGHT, new Locale("pt", "BR"), new File(out, "assistant-docked-pt-light.png"));
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			walkthrough(theme, new File(out, "assistant-walkthrough-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			String suffix = theme == Theme.DARK ? "dark" : "light";
			pacing(theme, Locale.ENGLISH, false, new File(out, "assistant-step-by-step-" + suffix + ".png"));
			pacing(theme, Locale.ENGLISH, true, new File(out, "assistant-stop-" + suffix + ".png"));
		}
		pacing(Theme.LIGHT, new Locale("pt", "BR"), false, new File(out, "assistant-step-by-step-pt-light.png"));
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			explain(theme, new File(out, "assistant-explain-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			elicit(theme, new File(out, "assistant-elicit-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			build(theme, Locale.ENGLISH, new File(out, "assistant-build-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		build(Theme.LIGHT, new Locale("pt", "BR"), new File(out, "assistant-build-pt-light.png"));
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			lesson(theme, Locale.ENGLISH, new File(out, "assistant-lesson-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		lesson(Theme.LIGHT, new Locale("pt", "BR"), new File(out, "assistant-lesson-pt-light.png"));
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			save(theme, Locale.ENGLISH, out, theme == Theme.DARK ? "dark" : "light");
		}
		save(Theme.LIGHT, new Locale("pt", "BR"), out, "pt-light");
		welcomeShots(out);
		System.out.println("Screenshots in " + out.getAbsolutePath());
		System.exit(0);
	}

	/** The welcome, light, dark and Portuguese ({@code assistant-welcome-<suffix>.png}). */
	private static void welcomeShots(File out) throws Exception {
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			welcome(theme, Locale.ENGLISH, new File(out, "assistant-welcome-" + (theme == Theme.DARK ? "dark" : "light") + ".png"));
		}
		welcome(Theme.LIGHT, new Locale("pt", "BR"), new File(out, "assistant-welcome-pt-light.png"));
		narrowWelcome(Theme.LIGHT, new Locale("pt", "BR"), NARROW, new File(out, "assistant-welcome-pt-narrow.png"));
	}

	/** The narrowest docked width the Product designer asked to see (#2164), in pixels. */
	private static final int NARROW = 280;

	/**
	 * The assistant panel alone, painted at {@code width}: the starters wrap to it, the longest
	 * Portuguese one over several lines (#2164). It is moved into a window of that width, so it is
	 * laid out as a narrow dock is: the strip's resize event lays it out again at its new width.
	 */
	private static void narrowWelcome(Theme theme, Locale locale, int width, File file) throws Exception {
		Object[] opened = openAsia(theme, locale, scripted());
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		Thread.sleep(300);
		AssistantPanel panel = assistant.getPanel();
		int height = 640;
		JFrame narrow = new JFrame();
		SwingUtilities.invokeAndWait(() -> {
			// a window of its own at the narrow width: the docked split would size it back
			panel.getParent().remove(panel);
			narrow.getContentPane().add(panel);
			narrow.getContentPane().setPreferredSize(new java.awt.Dimension(width, height));
			narrow.pack();
			narrow.setVisible(true);
		});
		Thread.sleep(300); // the strip's resize event and the layout it asks for
		SwingUtilities.invokeAndWait(() -> {
			narrow.getContentPane().validate();
			BufferedImage image = new BufferedImage(width * 2, height * 2, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			panel.printAll(g);
			g.dispose();
			try {
				ImageIO.write(image, "png", file);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			narrow.dispose();
		});
		capture(frame, assistant, null);
	}

	/**
	 * A new conversation, docked next to asia.net: the welcome note and the starter suggestions,
	 * which are buttons above the message box (#1855). No question is asked.
	 */
	private static void welcome(Theme theme, Locale locale, File file) throws Exception {
		Object[] opened = openAsia(theme, locale, scripted());
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		Thread.sleep(300); // the docked panel's width settles, then the starters wrap to it
		SwingUtilities.invokeAndWait(() -> frame.getContentPane().validate());
		capture(frame, assistant, file);
		capture(frame, assistant, null);
	}

	private static void shoot(Theme theme, Locale locale, boolean chat, File file) throws Exception {
		shoot(theme, locale, chat, Provider.GEMINI, file);
	}

	/** A scripted model that Ollama lists as installed, so the chat says that it runs on this computer (#3479). */
	private static ScriptedTransport scripted() {
		ScriptedTransport ret = new ScriptedTransport();
		ret.ollamaModels = java.util.Arrays.asList("qwen3:8b", "qwen3.5:9b");
		return ret;
	}

	/** Side by side: what the set-up says for each place a model can run at, and the chat's line after saving it. */
	private static void where(Theme theme, Locale locale, File file) throws Exception {
		String cloud = "gpt-oss:120b-cloud";
		// address, model, and the models of this computer's Ollama
		String[][] cases = { { "http://localhost:11434/v1", "qwen3.5:9b", "qwen3.5:9b" },
				{ "http://lab-server:11434/v1", "qwen3.5:9b", "qwen3.5:9b" },
				{ "http://a-very-long-name-of-a-computer.lab.example.org:11434/v1", "qwen3.5:9b", "qwen3.5:9b" },
				{ "http://localhost:11434/v1", cloud, cloud }, { "http://localhost:11434/v1", "qwen3.5:397b-cloud", "qwen3.5:9b" },
				{ "http://", "qwen3.5:9b", "qwen3.5:9b" }, { "http://localhost:11434/v1", "", "llama3.2:latest" } };
		BufferedImage image = new BufferedImage(cases.length * 460, 700, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < cases.length; i++) {
			String[] each = cases[i];
			ScriptedTransport model = new ScriptedTransport();
			model.ollamaModels = java.util.Arrays.asList(each[2]);
			model.cloudModel = cloud;
			File settings = Files.createTempDirectory("assistant-shots").toFile();
			int x = i * 460;
			AssistantPanel[] panel = new AssistantPanel[1];
			JFrame[] frame = new JFrame[1];
			SwingUtilities.invokeAndWait(() -> {
				theme.apply();
				panel[0] = new AssistantPanel(() -> null, settings, model, locale);
				frame[0] = new JFrame();
				frame[0].setContentPane(panel[0]);
				frame[0].pack(); // displayable, not shown
				panel[0].selectProviderForTest(Provider.OLLAMA);
				panel[0].urlFieldForTest().setText(each[0]);
				panel[0].urlFieldForTest().setCaretPosition(0);
				panel[0].modelFieldForTest().setText(each[1]);
				paint(frame[0], panel[0], image, x, 0, 600);
				panel[0].saveSetupForTest();
			});
			panel[0].modelLabelForTest();
			SwingUtilities.invokeAndWait(() -> {
				paint(frame[0], panel[0], image, x, 610, 90);
				frame[0].dispose();
			});
		}
		ImageIO.write(image, "png", file);
	}

	/** Paints the top of the panel into the image. */
	private static void paint(JFrame frame, AssistantPanel panel, BufferedImage image, int x, int y, int height) {
		frame.setSize(450, 700);
		frame.validate();
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.translate(x, y);
		g.clipRect(0, 0, 450, height);
		panel.printAll(g);
		g.dispose();
	}

	/** @param chosen the service picked on the setup screen, or null for none (#2906); unused for the chat */
	private static void shoot(Theme theme, Locale locale, boolean chat, Provider chosen, File file) throws Exception {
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

		ScriptedTransport model = scripted();
		if (!chat) {
			model.ollamaModels = java.util.Collections.emptyList(); // Ollama runs but has no model, as on the Mac
		}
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

			}, settings, model, locale);
			frame[0] = new JFrame();
			if (!chat && chosen != null) {
				panel[0].selectProviderForTest(chosen);
			}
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
			panel[0].scrollToLastQuestion();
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

	/**
	 * The main window with the assistant docked on the right (issue #711): nothing is open, the
	 * user asks for a network to learn from, and the assistant starts one and builds it live, in
	 * explained steps; for the tables it suggests numbers and asks (#919), and writes them once
	 * the user agrees. A second question waits, typed over several lines, in the taller
	 * message box.
	 */
	private static void docked(Theme theme, Locale locale, File file) throws Exception {
		boolean pt = "pt".equals(locale.getLanguage());
		ScriptedTransport model = scripted();
		model.calls(pt ? "Vamos montar a rede do **gramado molhado**. Passo 1: os nós, cada um uma pergunta sim/não. "
				+ "Na mão: clique na ferramenta de nó e depois no fundo." : "Let's build the **wet grass** network. "
				+ "Step 1: the nodes, each a yes/no question. By hand: pick the node tool, then click the canvas.",
				"add_node", "{'name': 'Rain', 'states': ['yes', 'no'], 'x': 260, 'y': 90}",
				"add_node", "{'name': 'Sprinkler', 'states': ['on', 'off'], 'x': 110, 'y': 230}",
				"add_node", "{'name': 'WetGrass', 'states': ['yes', 'no'], 'x': 260, 'y': 370}");
		model.calls(pt ? "Passo 2: as setas vão da causa para o efeito." : "Step 2: arrows go from cause to effect.",
				"add_edge", "{'from': 'Rain', 'to': 'Sprinkler'}",
				"add_edge", "{'from': 'Rain', 'to': 'WetGrass'}",
				"add_edge", "{'from': 'Sprinkler', 'to': 'WetGrass'}");
		// #919: the numbers are the user's call, so it suggests them and asks
		model.calls(pt ? "Passo 3: as tabelas. Os números são decisão sua, então aqui vai uma sugestão."
				: "Step 3: the tables. The numbers are your call, so here is a suggestion.",
				"suggest_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}",
				"suggest_cpt", "{'node': 'Sprinkler', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.01, 0.99]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.4, 0.6]}]}",
				"suggest_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'on'}, 'probabilities': [0.99, 0.01]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'on'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'yes', 'Sprinkler': 'off'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'off'}, 'probabilities': [0.0, 1.0]}]}");
		model.text(pt ? "Chuva é incomum; quase ninguém rega quando chove; e a grama quase sempre fica molhada com "
				+ "chuva ou com o irrigador. Uso esses números, ou você me diz os seus?"
				: "Rain is uncommon, people rarely water when it rains, and the grass is almost always wet when "
						+ "either is on. Shall I use these numbers, or would you give me your own?");
		model.calls(pt ? "Combinado: escrevo os números nas tabelas." : "Agreed: I'll write them into the tables.",
				"set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}",
				"set_cpt", "{'node': 'Sprinkler', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.01, 0.99]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.4, 0.6]}]}",
				"set_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'on'}, 'probabilities': [0.99, 0.01]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'on'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'yes', 'Sprinkler': 'off'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'off'}, 'probabilities': [0.0, 1.0]}]}");
		model.text(pt ? "Pronto: **Rain** afeta **Sprinkler** e as duas molham a grama. Mude qualquer número no "
				+ "editor de tabelas. Quer perguntar algo à rede?"
				: "Done: **Rain** affects **Sprinkler** and both wet the grass. Change any number in the table "
						+ "editor. Want to ask the network something?");

		File home = Files.createTempDirectory("assistant-shots").toFile();
		System.setProperty("user.home", home.getPath());
		File settings = new File(home, ".unbbayes");
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);
		final Locale previous = Locale.getDefault();
		final unbbayes.gui.UnBBayesFrame[] frame = new unbbayes.gui.UnBBayesFrame[1];
		final AssistantWindow[] assistant = new AssistantWindow[1];
		SwingUtilities.invokeAndWait(() -> {
			theme.apply();
			Locale.setDefault(locale); // the main window's menus follow the default locale
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frame[0].setExtendedState(JFrame.NORMAL);
			frame[0].setSize(1360, 820);
			frame[0].validate();
			assistant[0] = new AssistantWindow(frame[0], settings, model, locale);
			assistant[0].place(true);
		});
		Thread.sleep(300); // the divider is placed after the layout
		ask(assistant[0].getPanel(), pt ? "Você pode criar uma rede média para mim e me ensinar a fazer isso? Explique como para uma criança de 5 anos."
				: "Can you create a moderate BN for me and help me understand how to do it? ELI5, like a live tutorial.");
		ask(assistant[0].getPanel(), pt ? "Pode usar esses." : "Yes, use those.");
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JInternalFrame window = frame[0].getSelectedWindow();
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				// leave it as it is
			}
			frame[0].setBounds(frame[0].getX(), frame[0].getY(), 1360, 820); // after the window agent moved it
			frame[0].validate();
			assistant[0].place(true); // the divider follows the new width
			assistant[0].getPanel().typeForTest(pt ? "E se a grama estiver molhada:\nqual a chance de ter chovido?\nMostre numa tabela."
					: "And if the grass is wet:\nhow likely is it that it rained?\nShow it in a table.");
			frame[0].validate();
		});
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(() -> {
			assistant[0].getPanel().scrollToLastQuestion();
			java.awt.Container content = frame[0].getContentPane();
			content.validate();
			BufferedImage image = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2,
					BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			content.printAll(g);
			g.dispose();
			try {
				ImageIO.write(image, "png", file);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			assistant[0].hide();
			for (javax.swing.JInternalFrame w : frame[0].getDesktop().getAllFrames()) {
				w.dispose();
			}
			frame[0].dispose();
			Locale.setDefault(previous);
		});
	}

	/**
	 * A walkthrough in the user's window (issue #711): asia is open, the user asks about an
	 * abnormal X-ray, and the assistant enters the evidence in the window, which compiles and
	 * shows its probability bars, with a blue card in the chat. The numbers are UnBBayes's.
	 */
	private static void walkthrough(Theme theme, File file) throws Exception {
		final ActionRegistry registry = ActionRegistry.standard();
		final NetworkSession session = new NetworkSession();
		registry.run(session, "open_network", new JSONObject().put("path", new File("examples/bn/net/asia.net").getAbsolutePath()));
		JSONObject prior = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L"))).getData();
		JSONObject after = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L").put("T"))
				.put("evidence", new JSONObject().put("X", "yes"))).getData();
		double l0 = prior.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
		double l1 = after.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
		double t1 = after.getJSONArray("posteriors").getJSONObject(1).getJSONArray("probabilities").getDouble(0);
		ScriptedTransport model = scripted();
		model.calls("I'll mark the X-ray as abnormal in your window and propagate, so you can watch the bars move.",
				"query", "{'targets': ['L', 'T']}", "show_in_window", "{'evidence': {'X': 'yes'}, 'targets': ['L', 'T']}");
		model.text(String.format(Locale.ROOT, "Lung cancer went from %.1f%% to **%.1f%%**, and tuberculosis to %.1f%%. "
				+ "The X-ray is positive with either disease, so both rise. Next, want to add that the patient smokes "
				+ "and see which explanation wins?", l0 * 100, l1 * 100, t1 * 100));

		File home = Files.createTempDirectory("assistant-shots").toFile();
		System.setProperty("user.home", home.getPath());
		File settings = new File(home, ".unbbayes");
		AssistantSettings ollama = AssistantSettings.of(Provider.OLLAMA, null);
		ollama.setModel("qwen3.5:9b");
		ollama.save(settings);
		final unbbayes.gui.UnBBayesFrame[] frame = new unbbayes.gui.UnBBayesFrame[1];
		final AssistantWindow[] assistant = new AssistantWindow[1];
		SwingUtilities.invokeAndWait(() -> {
			theme.apply();
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frame[0].setExtendedState(JFrame.NORMAL);
			try {
				unbbayes.gui.NetworkWindow window = new unbbayes.gui.NetworkWindow(
						(unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO().load(new File("examples/bn/net/asia.net")));
				frame[0].addWindow(window);
				window.setVisible(true);
				window.setSelected(true);
				window.setMaximum(true);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			assistant[0] = new AssistantWindow(frame[0], settings, model, Locale.ENGLISH);
		});
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(() -> {
			frame[0].setBounds(frame[0].getX(), frame[0].getY(), 1360, 820);
			frame[0].validate();
			assistant[0].place(true);
		});
		Thread.sleep(300);
		ask(assistant[0].getPanel(), "If the X-ray is abnormal, how likely is lung cancer? Show me.");
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(() -> {
			assistant[0].getPanel().scrollToLastQuestion();
			java.awt.Container content = frame[0].getContentPane();
			content.validate();
			BufferedImage image = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			content.printAll(g);
			g.dispose();
			try {
				ImageIO.write(image, "png", file);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			assistant[0].hide();
			for (javax.swing.JInternalFrame w : frame[0].getDesktop().getAllFrames()) {
				w.dispose();
			}
			frame[0].dispose();
		});
	}

	/**
	 * Filling in a table with the user's numbers (issue #721): Fever has three causes and a
	 * default table; the assistant offers noisy-OR and asks for one number per cause and a leak,
	 * the user answers, and set_cpt_noisy_or fills in all eight rows. The combined value it quotes
	 * is read from the table the action wrote.
	 */
	private static void elicit(Theme theme, File file) throws Exception {
		final ActionRegistry registry = ActionRegistry.standard();
		final NetworkSession built = new NetworkSession(new unbbayes.prs.bn.ProbabilisticNetwork("Fever"),
				new javax.swing.undo.UndoManager(), null);
		registry.run(built, "batch", new JSONObject("{'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'Cold', 'states': ['yes', 'no'], 'x': 90, 'y': 90}},"
				+ "{'action': 'add_node', 'args': {'name': 'Flu', 'states': ['yes', 'no'], 'x': 260, 'y': 90}},"
				+ "{'action': 'add_node', 'args': {'name': 'Malaria', 'states': ['yes', 'no'], 'x': 430, 'y': 90}},"
				+ "{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no'], 'x': 260, 'y': 250}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'Cold', 'probabilities': [0.3, 0.7]}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'Flu', 'probabilities': [0.1, 0.9]}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'Malaria', 'probabilities': [0.01, 0.99]}},"
				+ "{'action': 'add_edge', 'args': {'from': 'Cold', 'to': 'Fever'}},"
				+ "{'action': 'add_edge', 'args': {'from': 'Flu', 'to': 'Fever'}},"
				+ "{'action': 'add_edge', 'args': {'from': 'Malaria', 'to': 'Fever'}}]}"));
		String noisyOr = "{'node': 'Fever', 'state': 'yes', 'leak': 0.05, 'causes': ["
				+ "{'parent': 'Cold', 'state': 'yes', 'probability': 0.4},"
				+ "{'parent': 'Flu', 'state': 'yes', 'probability': 0.8},"
				+ "{'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]}";
		// the value to quote, from the action itself on a copy
		NetworkSession copy = new NetworkSession(new unbbayes.prs.bn.ProbabilisticNetwork("copy"), new javax.swing.undo.UndoManager(), null);
		registry.run(copy, "batch", new JSONObject().put("actions", new JSONArray()
				.put(new JSONObject("{'action': 'add_node', 'args': {'name': 'Cold', 'states': ['yes', 'no']}}"))
				.put(new JSONObject("{'action': 'add_node', 'args': {'name': 'Flu', 'states': ['yes', 'no']}}"))
				.put(new JSONObject("{'action': 'add_node', 'args': {'name': 'Malaria', 'states': ['yes', 'no']}}"))
				.put(new JSONObject("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(new JSONObject("{'action': 'add_edge', 'args': {'from': 'Cold', 'to': 'Fever'}}"))
				.put(new JSONObject("{'action': 'add_edge', 'args': {'from': 'Flu', 'to': 'Fever'}}"))
				.put(new JSONObject("{'action': 'add_edge', 'args': {'from': 'Malaria', 'to': 'Fever'}}"))
				.put(new JSONObject().put("action", "set_cpt_noisy_or").put("args", new JSONObject(noisyOr)))));
		JSONArray rows = registry.run(copy, "get_cpt", new JSONObject().put("node", "Fever")).getData().getJSONArray("rows");
		double fluAndMalaria = 0;
		for (int r = 0; r < rows.length(); r++) {
			JSONObject given = rows.getJSONObject(r).getJSONObject("given");
			if ("no".equals(given.getString("Cold")) && "yes".equals(given.getString("Flu"))
					&& "yes".equals(given.getString("Malaria"))) {
				fluAndMalaria = rows.getJSONObject(r).getJSONArray("probabilities").getDouble(0);
			}
		}
		ScriptedTransport model = scripted();
		model.text("Fever has three causes, so its table has 8 rows. Instead of 8 questions, shall we use "
				+ "**noisy-OR**? Each cause acts on its own, so I only need four numbers:\n\n"
				+ "1. Out of 100 patients with only a cold, how many have a fever?\n"
				+ "2. And with only flu?\n3. With only malaria?\n"
				+ "4. Out of 100 patients with none of them, how many still have a fever?");
		model.calls("Thanks. I'll fill in the table of Fever with noisy-OR from your four numbers.",
				"set_cpt_noisy_or", noisyOr);
		model.text(String.format(Locale.ROOT, "Done: all 8 rows of **Fever** come from your numbers. With only flu "
				+ "it says 80 in 100, as you said; with flu and malaria together, **%.1f%%**. Check any row in the "
				+ "table editor, and tell me if one should be different.", fluAndMalaria * 100));
		Object[] opened = open(theme, Locale.ENGLISH, model, built.getNetwork());
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		ask(assistant.getPanel(), "Help me fill in the table of Fever.");
		ask(assistant.getPanel(), "With only a cold, 40 of 100; only flu, 80; only malaria, 90. With none, 5 of 100.");
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(assistant.getPanel()::scrollToLastQuestion);
		Thread.sleep(200);
		capture(frame, assistant, file);
		capture(frame, assistant, null);
	}

	/**
	 * A build request (issue #1725): from an empty network, the assistant adds the nodes and
	 * edges, writes its own estimates for every table with source llm, and shows the result, so
	 * the window ends in run mode with bars before any question. The answer has the Product
	 * designer's four parts: what was built, "What I filled in", "Try it:" and one closing
	 * question. The percentages are the tables' own numbers.
	 */
	private static void build(Theme theme, Locale locale, File file) throws Exception {
		// PT replies for the PT tutorial's picture; the tool calls and numbers are the same in both languages
		boolean pt = "pt".equals(locale.getLanguage());
		ScriptedTransport model = scripted();
		model.calls(pt ? "Primeiro os três nós, as causas acima do efeito, e as duas setas."
				: "First the three nodes, causes above their effect, and the two arrows.",
				"add_node", "{'name': 'Rain', 'states': ['yes', 'no'], 'x': 120, 'y': 90}",
				"add_node", "{'name': 'Sprinkler', 'states': ['on', 'off'], 'x': 380, 'y': 90}",
				"add_node", "{'name': 'WetGrass', 'states': ['yes', 'no'], 'x': 250, 'y': 260}",
				"add_edge", "{'from': 'Rain', 'to': 'WetGrass'}",
				"add_edge", "{'from': 'Sprinkler', 'to': 'WetGrass'}");
		model.calls(pt ? "Agora minhas estimativas para as três tabelas, e depois o resultado na janela."
				: "Now my estimates for the three tables, then the result in the window.",
				"set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8], 'source': 'llm'}",
				"set_cpt", "{'node': 'Sprinkler', 'probabilities': [0.3, 0.7], 'source': 'llm'}",
				"set_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'on'}, 'probabilities': [0.99, 0.01]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'on'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'yes', 'Sprinkler': 'off'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'off'}, 'probabilities': [0.05, 0.95]}], "
						+ "'source': 'llm'}",
				"show_in_window", "{}");
		model.text(pt ? "Montei **Sprinkler** com 3 nós e compilei. As barras na janela são as crenças sem "
				+ "evidência.\n\n**O que preenchi** (estimativas minhas, não dados; mude qualquer uma):\n\n"
				+ "- Rain: 20% yes\n- Sprinkler: 30% on\n"
				+ "- WetGrass: 99% yes com Rain e Sprinkler on, 90% só com Rain, 80% só com o Sprinkler, "
				+ "5% sem nenhum dos dois\n\n"
				+ "Experimente: na árvore de evidências à esquerda, clique duas vezes em **yes** sob WetGrass, "
				+ "depois em **Propagar as evidências**, e veja Rain e Sprinkler mudarem.\n\n"
				+ "Quer que eu mude algum número, acrescente um nó ou passe pelas tabelas passo a passo?"
				: "I built **Sprinkler** with 3 nodes and compiled it. The bars in the window are the beliefs "
				+ "with no evidence.\n\n**What I filled in** (my estimates, not data; change any of them):\n\n"
				+ "- Rain: 20% yes\n- Sprinkler: 30% on\n"
				+ "- WetGrass: 99% yes if Rain and Sprinkler on, 90% if only Rain, 80% if only the Sprinkler, "
				+ "5% if neither\n\n"
				+ "Try it: in the evidence tree on the left, double-click **yes** under WetGrass, then click "
				+ "**Propagate evidence**, and watch Rain and Sprinkler move.\n\n"
				+ "Want me to change any of these numbers, add a node, or go through the tables step by step?");
		Object[] opened = open(theme, locale, model, new unbbayes.prs.bn.ProbabilisticNetwork("Sprinkler"));
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		ask(assistant.getPanel(), pt ? "Monte uma rede para o porquê de a grama estar molhada: chuva ou o irrigador."
				: "Build me a network for why the grass is wet: rain or the sprinkler.");
		Thread.sleep(300);
		capture(frame, assistant, file, false); // the answer, with the estimates that the guide points at (#3355)
		capture(frame, assistant, null);
	}

	/**
	 * Why a probability changed (issue #722): after a walkthrough of a smoker with an abnormal
	 * X-ray and dyspnoea, the user asks why lung cancer rose; the assistant calls
	 * evidence_impact, names the biggest mover and its path, and the path's nodes are selected
	 * on the canvas. The numbers are UnBBayes's, from the same action.
	 */
	private static void explain(Theme theme, File file) throws Exception {
		final ActionRegistry registry = ActionRegistry.standard();
		final NetworkSession session = new NetworkSession();
		registry.run(session, "open_network", new JSONObject().put("path", new File("examples/bn/net/asia.net").getAbsolutePath()));
		JSONObject evidence = new JSONObject().put("S", "yes").put("X", "yes").put("D", "yes");
		JSONObject impact = registry.run(session, "evidence_impact",
				new JSONObject().put("target", "L").put("state", "yes").put("evidence", evidence)).getData();
		JSONObject first = impact.getJSONArray("impacts").getJSONObject(0);
		JSONObject second = impact.getJSONArray("impacts").getJSONObject(1);
		ScriptedTransport model = scripted();
		model.calls("I'll enter the three findings in your window and propagate.",
				"show_in_window", "{'evidence': {'S': 'yes', 'X': 'yes', 'D': 'yes'}, 'targets': ['L']}");
		model.text(String.format(Locale.ROOT, "With all three findings, lung cancer is at **%.1f%%**.",
				impact.getDouble("with") * 100));
		model.calls(null, "evidence_impact", "{'target': 'L', 'state': 'yes'}");
		model.text(String.format(Locale.ROOT, "The **X-ray** moved it most: without it, lung cancer would be %.1f%%, "
				+ "so it adds %.1f points. It acts along **%s** (selected in your window): an abnormal X-ray "
				+ "points to tuberculosis-or-cancer, and through it to cancer. Smoking comes next (%.1f points), "
				+ "directly through S -> L.", first.getDouble("without") * 100, first.getDouble("absoluteDifference") * 100,
				first.getJSONArray("paths").getJSONObject(0).getString("text"), second.getDouble("absoluteDifference") * 100));
		Object[] opened = openAsia(theme, Locale.ENGLISH, model);
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		ask(assistant.getPanel(), "Show me a smoker with an abnormal X-ray and dyspnoea. How likely is lung cancer?");
		ask(assistant.getPanel(), "Why did it go up so much?");
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(assistant.getPanel()::scrollToLastQuestion);
		Thread.sleep(200);
		capture(frame, assistant, file);
		capture(frame, assistant, null);
	}

	/**
	 * Pacing (issue #723), on asia in the main window. With {@code stop} false: "Step by step" is
	 * on, the assistant added a Fever node and paused, and the Next button waits. With
	 * {@code stop} true: the assistant made that change and is writing its next step, shown grey
	 * as it streams in, and the send button is the Stop button.
	 */
	private static void pacing(Theme theme, Locale locale, boolean stop, File file) throws Exception {
		boolean pt = "pt".equals(locale.getLanguage());
		ScriptedTransport model = scripted();
		model.calls(pt ? "Primeiro, o sintoma: um nó Fever (febre) com os estados yes e no, embaixo de B (bronquite). "
				+ "À mão, você usaria a ferramenta de nó e clicaria no canvas."
				: "First, the symptom: a Fever node with states yes and no, under B (bronchitis). By hand, you would "
						+ "pick the node tool and click on the canvas.",
				"add_node", "{'name': 'Fever', 'states': ['yes', 'no'], 'x': 716, 'y': 278}");
		if (stop) {
			model.streamed("Next I'll link B to Fever, because bronchitis often causes a fever. By hand, you would "
					+ "pick the arrow tool and drag ", "from B to Fever.").holdAt(1);
		}
		java.util.prefs.Preferences saved = AssistantWindow.preferences;
		java.util.prefs.Preferences node = java.util.prefs.Preferences.userRoot()
				.node("unbbayes-test/assistant-shots-" + System.nanoTime());
		node.putBoolean(AssistantPanel.STEP_BY_STEP_KEY, !stop);
		AssistantWindow.preferences = node;
		try {
			Object[] opened = openAsia(theme, locale, model);
			unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
			AssistantWindow assistant = (AssistantWindow) opened[1];
			String question = pt ? "Acrescente febre como sintoma da bronquite, passo a passo."
					: "Add fever as a symptom of bronchitis, step by step.";
			if (stop) {
				SwingUtilities.invokeAndWait(() -> assistant.getPanel().sendForTest(question));
				model.awaitHold();
				Thread.sleep(400); // the draft's redraw
				SwingUtilities.invokeAndWait(assistant.getPanel()::scrollToLastQuestion);
				Thread.sleep(200);
				capture(frame, assistant, file);
				model.release.countDown();
				Thread.sleep(300);
				capture(frame, assistant, null);
			} else {
				ask(assistant.getPanel(), question);
				Thread.sleep(300);
				capture(frame, assistant, file);
			}
		} finally {
			AssistantWindow.preferences = saved;
			node.removeNode();
		}
	}

	/**
	 * A lesson (issue #914): "Your first network" started from the Lessons list opens asia, the
	 * user read step 1 and pressed Next, pressed Check on step 2 before compiling, and asked
	 * for the hint. The lesson bar is above the message box.
	 */
	private static void lesson(Theme theme, Locale locale, File file) throws Exception {
		Object[] opened = openAsia(theme, locale, scripted());
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		AssistantPanel panel = assistant.getPanel();
		SwingUtilities.invokeAndWait(() -> {
			for (javax.swing.JInternalFrame w : frame.getDesktop().getAllFrames()) {
				w.dispose(); // the lesson opens its own copy of asia
			}
			panel.showLessons();
			panel.clickLinkForTest(AssistantPanel.LINK + "lesson/first-network");
		});
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(() -> {
			try {
				frame.getDesktop().getSelectedFrame().setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
			panel.checkLesson(); // step 1 only asks to look: Next
			panel.checkLesson(); // step 2 before compiling: not yet
			panel.lessonHint();
		});
		Thread.sleep(300);
		// a lesson has no question: its newest step and hint are at the end
		SwingUtilities.invokeAndWait(panel::scrollToEnd);
		Thread.sleep(200);
		capture(frame, assistant, file, false);
		capture(frame, assistant, null);
	}

	/** Opens the main window with asia maximized and the assistant docked; returns {frame, assistant}. */
	private static Object[] openAsia(Theme theme, Locale locale, ScriptedTransport model) throws Exception {
		return open(theme, locale, model,
				(unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO().load(new File("examples/bn/net/asia.net")));
	}

	/** Opens the main window with {@code net} maximized and the assistant docked; returns {frame, assistant}. */
	private static Object[] open(Theme theme, Locale locale, ScriptedTransport model,
			unbbayes.prs.bn.ProbabilisticNetwork net) throws Exception {
		File home = Files.createTempDirectory("assistant-shots").toFile();
		System.setProperty("user.home", home.getPath());
		File settings = new File(home, ".unbbayes");
		AssistantSettings ollama = AssistantSettings.of(Provider.OLLAMA, null);
		ollama.setModel("qwen3.5:9b");
		ollama.save(settings);
		final unbbayes.gui.UnBBayesFrame[] frame = new unbbayes.gui.UnBBayesFrame[1];
		final AssistantWindow[] assistant = new AssistantWindow[1];
		SwingUtilities.invokeAndWait(() -> {
			theme.apply();
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frame[0].setExtendedState(JFrame.NORMAL);
			try {
				unbbayes.gui.NetworkWindow window = new unbbayes.gui.NetworkWindow(net);
				frame[0].addWindow(window);
				window.setVisible(true);
				window.setSelected(true);
				window.setMaximum(true);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			assistant[0] = new AssistantWindow(frame[0], settings, model, locale);
		});
		Thread.sleep(300);
		SwingUtilities.invokeAndWait(() -> {
			frame[0].setBounds(frame[0].getX(), frame[0].getY(), 1360, 820);
			frame[0].validate();
			assistant[0].place(true);
		});
		Thread.sleep(300);
		return new Object[] { frame[0], assistant[0] };
	}

	/**
	 * Paints the main window's content into {@code file} at twice the size (printAll, no screen
	 * capture); with a null file, closes the windows instead.
	 */
	/**
	 * Save conversation (#1724), on asia: the panel after one question, with Save in its
	 * header ({@code assistant-save-<suffix>.png}), and the save dialog's body, painted on its
	 * own ({@code assistant-save-dialog-<suffix>.png}).
	 */
	private static void save(Theme theme, Locale locale, File out, String suffix) throws Exception {
		ScriptedTransport model = scripted();
		model.calls(null, "query", "{'targets': ['L']}");
		model.text(locale.getLanguage().equals("pt") ? "P(L = yes) é **5,5%** antes de qualquer evidência."
				: "P(L = yes) is **5.5%** before any evidence.");
		Object[] opened = openAsia(theme, locale, model);
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		ask(assistant.getPanel(), locale.getLanguage().equals("pt") ? "Qual a chance de câncer de pulmão?"
				: "How likely is lung cancer?");
		capture(frame, assistant, new File(out, "assistant-save-" + suffix + ".png"));
		AssistantPanel panel = assistant.getPanel();
		// the whole dialogs, title and buttons included (#1876): the save form, then the message after saving
		dialog(panel.saveOptionPane(panel.saveFormForTest()), panel.text("saveTitle"),
				new File(out, "assistant-save-dialog-" + suffix + ".png"));
		dialog(panel.savedOptionPane(4, AssistantPanel.conversationsFolder()), panel.text("savedTitle"),
				new File(out, "assistant-saved-" + suffix + ".png"));
		capture(frame, assistant, null);
	}

	/**
	 * Paints a dialog with {@code pane} and its title into {@code file} at twice the size. FlatLaf
	 * draws the title bar itself (a decorated dialog), so printAll paints it; the dialog is packed
	 * but never shown, so nothing appears on any screen.
	 */
	private static void dialog(javax.swing.JOptionPane pane, String title, File file) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JDialog.setDefaultLookAndFeelDecorated(true);
			javax.swing.JDialog dialog;
			try {
				dialog = pane.createDialog(null, title);
			} finally {
				javax.swing.JDialog.setDefaultLookAndFeelDecorated(false);
			}
			dialog.pack();
			dialog.validate();
			javax.swing.JRootPane root = dialog.getRootPane();
			// macOS keeps its native title bar, which printAll can't paint: when FlatLaf did not
			// draw one, the title goes in a strip on top, in the theme's colours and font
			boolean drawn = root.getWindowDecorationStyle() != javax.swing.JRootPane.NONE;
			int bar = drawn ? 0 : 30;
			BufferedImage image = new BufferedImage(root.getWidth() * 2, (root.getHeight() + bar) * 2,
					BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			if (bar > 0) {
				java.awt.Color back = javax.swing.UIManager.getColor("TitlePane.background");
				g.setColor(back != null ? back : javax.swing.UIManager.getColor("Panel.background"));
				g.fillRect(0, 0, root.getWidth(), bar);
				g.setColor(javax.swing.UIManager.getColor("Component.borderColor"));
				g.drawLine(0, bar - 1, root.getWidth(), bar - 1);
				g.setColor(javax.swing.UIManager.getColor("Label.foreground"));
				java.awt.Font font = javax.swing.UIManager.getFont("Label.font").deriveFont(java.awt.Font.BOLD);
				g.setFont(font);
				java.awt.FontMetrics fm = g.getFontMetrics();
				g.drawString(title, (root.getWidth() - fm.stringWidth(title)) / 2, (bar + fm.getAscent() - fm.getDescent()) / 2);
				g.translate(0, bar);
			}
			root.printAll(g);
			g.dispose();
			dialog.dispose();
			try {
				ImageIO.write(image, "png", file);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
		});
	}

	/** Lays out a component and its children that is not in a window, so printAll draws them. */
	private static void layout(java.awt.Component c) {
		c.doLayout();
		if (c instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) c).getComponents()) {
				layout(child);
			}
		}
	}

	private static void capture(unbbayes.gui.UnBBayesFrame frame, AssistantWindow assistant, File file)
			throws Exception {
		capture(frame, assistant, file, true);
	}

	/**
	 * As {@link #capture(unbbayes.gui.UnBBayesFrame, AssistantWindow, File)}; {@code toQuestion}
	 * scrolls the conversation to the last question, otherwise to its end. The scroll runs after
	 * the frame is sized again, since a new width reflows the text and moves the question (#2237).
	 */
	private static void capture(unbbayes.gui.UnBBayesFrame frame, AssistantWindow assistant, File file,
			boolean toQuestion) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			if (file == null) {
				assistant.hide();
				for (javax.swing.JInternalFrame w : frame.getDesktop().getAllFrames()) {
					w.dispose();
				}
				frame.dispose();
				return;
			}
			// the window-placement agent may have resized the frame when it moved it: the size again
			frame.setBounds(frame.getX(), frame.getY(), 1360, 820);
			frame.validate();
			java.awt.Container content = frame.getContentPane();
			content.validate();
			if (toQuestion) {
				assistant.getPanel().scrollToLastQuestion();
			} else {
				assistant.getPanel().scrollToEnd();
			}
			content.validate();
			BufferedImage image = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			content.printAll(g);
			g.dispose();
			try {
				ImageIO.write(image, "png", file);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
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
		SwingUtilities.invokeAndWait(panel::scrollToLastQuestion);
	}
}
