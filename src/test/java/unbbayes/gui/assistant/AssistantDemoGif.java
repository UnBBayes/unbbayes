package unbbayes.gui.assistant;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.NetworkSession;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.Provider;
import unbbayes.gui.Theme;

/**
 * Makes the animated GIF of the assistant for the alpha 1 news post (issue #1025): four short
 * chapters, each frame painted from the real main window with {@code printAll} (no screen
 * capture), with a caption band on top.
 * <ol>
 * <li>Build: the user asks for a small network; the assistant adds nodes and arrows in the
 * window, suggests tables, and writes them when the user agrees.</li>
 * <li>Explain: it enters findings on asia and propagates, then says which finding moved lung
 * cancer most and selects the path on the canvas.</li>
 * <li>Elicit: it fills an 8-row table from four numbers with noisy-OR.</li>
 * <li>Lessons: a lesson checks the user's work and gives a hint.</li>
 * </ol>
 * The model's replies are scripted, as in {@link AssistantScreenshots}; every number in them is
 * computed by UnBBayes from the same actions. Needs a display: run with the window-placement agent
 * so nothing appears on the main screen.
 * <p>
 * {@code mvn -o test-compile}, then run this class with the test classpath and an output folder.
 * Writes {@code assistant-demo-light.gif} and {@code assistant-demo-dark.gif}.
 */
public class AssistantDemoGif {

	/** Output scale over the window's own size: 1360 x 820 becomes about 1700 x 1000. */
	/** Multiplies every frame's display time, so readers have time for each caption (1.75 after Rommel's review). */
	static final double PACE = 1.75;

	static final double SCALE = 1.25;
	/** Height of the caption band, in output pixels. */
	static final int BAND = 84;

	/** One frame of the GIF: the picture and how long it stays, in hundredths of a second. */
	static final class Frame {
		final BufferedImage image;
		final int centis;

		Frame(BufferedImage image, int centis) {
			this.image = image;
			this.centis = centis;
		}
	}

	public static void main(String[] args) throws Exception {
		File out = new File(args.length > 0 ? args[0] : "target/assistant-demo");
		out.mkdirs();
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			List<Frame> frames = new ArrayList<>();
			build(theme, frames);
			explain(theme, frames);
			elicit(theme, frames);
			lesson(theme, frames);
			File file = new File(out, "assistant-demo-" + (theme == Theme.DARK ? "dark" : "light") + ".gif");
			writeGif(frames, file);
			System.out.println(file.getAbsolutePath() + ": " + frames.size() + " frames, " + file.length() / 1024 + " KB");
		}
		System.exit(0);
	}

	/** Chapter 1: build the wet grass network from an empty window, step by step. */
	private static void build(Theme theme, List<Frame> frames) throws Exception {
		ScriptedTransport model = new ScriptedTransport();
		model.calls("Let's build the **wet grass** network. Step 1: the nodes, each a yes/no question. "
				+ "By hand: pick the node tool, then click the canvas.",
				"add_node", "{'name': 'Rain', 'states': ['yes', 'no'], 'x': 260, 'y': 90}",
				"add_node", "{'name': 'Sprinkler', 'states': ['on', 'off'], 'x': 110, 'y': 230}",
				"add_node", "{'name': 'WetGrass', 'states': ['yes', 'no'], 'x': 260, 'y': 370}");
		model.calls("Step 2: arrows go from cause to effect.",
				"add_edge", "{'from': 'Rain', 'to': 'Sprinkler'}",
				"add_edge", "{'from': 'Rain', 'to': 'WetGrass'}",
				"add_edge", "{'from': 'Sprinkler', 'to': 'WetGrass'}");
		model.calls("Step 3: the tables. The numbers are your call, so here is a suggestion.",
				"suggest_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}",
				"suggest_cpt", "{'node': 'Sprinkler', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.01, 0.99]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.4, 0.6]}]}",
				"suggest_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'on'}, 'probabilities': [0.99, 0.01]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'on'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'yes', 'Sprinkler': 'off'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'off'}, 'probabilities': [0.0, 1.0]}]}");
		model.text("Rain is uncommon, people rarely water when it rains, and the grass is almost always wet when "
				+ "either is on. Shall I use these numbers, or would you give me your own?");
		model.calls("Agreed: I'll write them into the tables.",
				"set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}",
				"set_cpt", "{'node': 'Sprinkler', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.01, 0.99]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.4, 0.6]}]}",
				"set_cpt", "{'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes', 'Sprinkler': 'on'}, 'probabilities': [0.99, 0.01]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'on'}, 'probabilities': [0.8, 0.2]}, "
						+ "{'given': {'Rain': 'yes', 'Sprinkler': 'off'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no', 'Sprinkler': 'off'}, 'probabilities': [0.0, 1.0]}]}");
		model.text("Done: **Rain** affects **Sprinkler** and both wet the grass. Change any number in the table "
				+ "editor. Want to ask the network something?");
		Object[] opened = open(theme, model, null);
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		String caption1 = "Ask in plain words: it builds the network in your window";
		typed(frame, assistant, "Can you build a small network with me and show me how, step by step?", "1", caption1,
				frames, 220);
		send(assistant, "Can you build a small network with me and show me how, step by step?");
		maximize(frame, assistant);
		frames.add(shot(frame, assistant, "1", "Nodes, then arrows, then tables: each step done for you, and explained", 420));
		typed(frame, assistant, "Yes, use those.", "1", "The numbers are your call: it suggests them and asks", frames, 220);
		send(assistant, "Yes, use those.");
		frames.add(shot(frame, assistant, "1", "With your yes, it writes the tables", 340));
		close(frame, assistant);
	}

	/** Chapter 2: findings entered in the window, then why lung cancer rose, with the path selected. */
	private static void explain(Theme theme, List<Frame> frames) throws Exception {
		final ActionRegistry registry = ActionRegistry.standard();
		final NetworkSession session = new NetworkSession();
		registry.run(session, "open_network", new JSONObject().put("path", new File("examples/bn/net/asia.net").getAbsolutePath()));
		JSONObject evidence = new JSONObject().put("S", "yes").put("X", "yes").put("D", "yes");
		JSONObject impact = registry.run(session, "evidence_impact",
				new JSONObject().put("target", "L").put("state", "yes").put("evidence", evidence)).getData();
		JSONObject first = impact.getJSONArray("impacts").getJSONObject(0);
		JSONObject second = impact.getJSONArray("impacts").getJSONObject(1);
		ScriptedTransport model = new ScriptedTransport();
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
		Object[] opened = open(theme, model,
				(unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO().load(new File("examples/bn/net/asia.net")));
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		String q1 = "Show me a smoker with an abnormal X-ray and dyspnoea. How likely is lung cancer?";
		typed(frame, assistant, q1, "2", "It works on your network: ask a question about it", frames, 220);
		send(assistant, q1);
		frames.add(shot(frame, assistant, "2", "It enters the findings and propagates: the numbers come from UnBBayes", 380));
		typed(frame, assistant, "Why did it go up so much?", "2", "Ask why", frames, 160);
		send(assistant, "Why did it go up so much?");
		frames.add(shot(frame, assistant, "2", "It names the finding that moved it most, and selects its path on the canvas", 460));
		close(frame, assistant);
	}

	/** Chapter 3: an 8-row table from four numbers, with noisy-OR. */
	private static void elicit(Theme theme, List<Frame> frames) throws Exception {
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
		// the value to quote, from the action itself on a copy of the network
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
		ScriptedTransport model = new ScriptedTransport();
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
		Object[] opened = open(theme, model, built.getNetwork());
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		typed(frame, assistant, "Help me fill in the table of Fever.", "3", "It helps you fill in tables", frames, 180);
		send(assistant, "Help me fill in the table of Fever.");
		frames.add(shot(frame, assistant, "3", "8 rows, but only 4 questions, in words you can answer", 380));
		String numbers = "With only a cold, 40 of 100; only flu, 80; only malaria, 90. With none, 5 of 100.";
		typed(frame, assistant, numbers, "3", "You answer with what you know", frames, 220);
		send(assistant, numbers);
		frames.add(shot(frame, assistant, "3", "It fills in all 8 rows from your numbers, and says how to check them", 400));
		close(frame, assistant);
	}

	/** Chapter 4: a lesson that checks the user's work and gives a hint. */
	private static void lesson(Theme theme, List<Frame> frames) throws Exception {
		Object[] opened = open(theme, new ScriptedTransport(),
				(unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO().load(new File("examples/bn/net/asia.net")));
		unbbayes.gui.UnBBayesFrame frame = (unbbayes.gui.UnBBayesFrame) opened[0];
		AssistantWindow assistant = (AssistantWindow) opened[1];
		AssistantPanel panel = assistant.getPanel();
		SwingUtilities.invokeAndWait(() -> {
			for (javax.swing.JInternalFrame w : frame.getDesktop().getAllFrames()) {
				w.dispose(); // the lesson opens its own copy of asia
			}
			panel.showLessons();
		});
		Thread.sleep(300);
		frames.add(shot(frame, assistant, "4", "Lessons: learn Bayesian networks on your own screen", 260));
		SwingUtilities.invokeAndWait(() -> panel.clickLinkForTest(AssistantPanel.LINK + "lesson/first-network"));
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
		frames.add(shot(frame, assistant, "4", "Each step checks what you did, with a hint when you need one", 420));
		close(frame, assistant);
	}

	// ---- window helpers ----

	/** Opens the main window, with {@code net} maximized if given, and the assistant docked; returns {frame, assistant}. */
	private static Object[] open(Theme theme, ScriptedTransport model, unbbayes.prs.bn.ProbabilisticNetwork net)
			throws Exception {
		File home = Files.createTempDirectory("assistant-demo").toFile();
		System.setProperty("user.home", home.getPath());
		File settings = new File(home, ".unbbayes");
		AssistantSettings ollama = AssistantSettings.of(Provider.OLLAMA, null);
		ollama.setModel("qwen3.5:9b");
		ollama.save(settings);
		final unbbayes.gui.UnBBayesFrame[] frame = new unbbayes.gui.UnBBayesFrame[1];
		final AssistantWindow[] assistant = new AssistantWindow[1];
		SwingUtilities.invokeAndWait(() -> {
			theme.apply();
			Locale.setDefault(Locale.ENGLISH);
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frame[0].setExtendedState(JFrame.NORMAL);
			if (net != null) {
				try {
					unbbayes.gui.NetworkWindow window = new unbbayes.gui.NetworkWindow(net);
					frame[0].addWindow(window);
					window.setVisible(true);
					window.setSelected(true);
					window.setMaximum(true);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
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
		return new Object[] { frame[0], assistant[0] };
	}

	/** Maximizes the selected network window (the one the assistant just made) and re-docks the panel. */
	private static void maximize(unbbayes.gui.UnBBayesFrame frame, AssistantWindow assistant) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JInternalFrame window = frame.getSelectedWindow();
			if (window != null) {
				try {
					window.setMaximum(true);
				} catch (java.beans.PropertyVetoException e) {
					// leave it as it is
				}
			}
			frame.setBounds(frame.getX(), frame.getY(), 1360, 820);
			frame.validate();
			assistant.place(true);
		});
		Thread.sleep(300);
	}

	/** Adds frames of {@code text} being typed into the message box: half, then all of it. */
	private static void typed(unbbayes.gui.UnBBayesFrame frame, AssistantWindow assistant, String text, String step,
			String caption, List<Frame> frames, int centis) throws Exception {
		int cut = text.lastIndexOf(' ', text.length() / 2);
		String half = cut > 0 ? text.substring(0, cut) : text;
		SwingUtilities.invokeAndWait(() -> assistant.getPanel().typeForTest(half));
		frames.add(shot(frame, assistant, step, caption, 60));
		SwingUtilities.invokeAndWait(() -> assistant.getPanel().typeForTest(text));
		frames.add(shot(frame, assistant, step, caption, centis));
	}

	/** Sends {@code question} and waits for the scripted model to finish. */
	private static void send(AssistantWindow assistant, String question) throws Exception {
		AssistantPanel panel = assistant.getPanel();
		SwingUtilities.invokeAndWait(() -> panel.sendForTest(question));
		for (int i = 0; i < 500; i++) {
			final boolean[] busy = new boolean[1];
			SwingUtilities.invokeAndWait(() -> busy[0] = panel.isBusy());
			if (!busy[0]) {
				break;
			}
			Thread.sleep(10);
		}
		Thread.sleep(300); // the caret scroll runs after the text is set
		SwingUtilities.invokeAndWait(panel::scrollToEnd);
		Thread.sleep(200);
	}

	/** Paints the main window's content at {@link #SCALE} under a caption band; returns it as a frame. */
	private static Frame shot(unbbayes.gui.UnBBayesFrame frame, AssistantWindow assistant, String step, String caption,
			int centis) throws Exception {
		final BufferedImage[] out = new BufferedImage[1];
		SwingUtilities.invokeAndWait(() -> {
			assistant.getPanel().scrollToEnd();
			// the window-placement agent may have resized the frame when it moved it: the size again
			frame.setBounds(frame.getX(), frame.getY(), 1360, 820);
			frame.validate();
			java.awt.Container content = frame.getContentPane();
			content.validate();
			int w = (int) Math.round(content.getWidth() * SCALE);
			int h = (int) Math.round(content.getHeight() * SCALE);
			BufferedImage image = new BufferedImage(w, h + BAND, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			band(g, w, step, caption, Theme.current() == Theme.DARK);
			g.translate(0, BAND);
			g.scale(SCALE, SCALE);
			content.printAll(g);
			g.dispose();
			out[0] = image;
		});
		return new Frame(out[0], centis);
	}

	/** Draws the caption band: a numbered chapter disc, then the caption. */
	static void band(Graphics2D g, int width, String step, String caption, boolean dark) {
		g.setColor(dark ? new Color(0x14, 0x1a, 0x2e) : new Color(0x12, 0x40, 0xe0));
		g.fillRect(0, 0, width, BAND);
		int d = 48;
		int x = 28;
		int y = (BAND - d) / 2;
		g.setColor(dark ? new Color(0x5b, 0x8c, 0xff) : Color.WHITE);
		g.fillOval(x, y, d, d);
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
		FontMetrics fm = g.getFontMetrics();
		g.setColor(dark ? new Color(0x0a, 0x0d, 0x18) : new Color(0x12, 0x40, 0xe0));
		g.drawString(step, x + (d - fm.stringWidth(step)) / 2, y + (d + fm.getAscent() - fm.getDescent()) / 2);
		g.setColor(Color.WHITE);
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
		fm = g.getFontMetrics();
		g.drawString(caption, x + d + 24, (BAND + fm.getAscent() - fm.getDescent()) / 2);
	}

	/** Closes the assistant and the main window. */
	private static void close(unbbayes.gui.UnBBayesFrame frame, AssistantWindow assistant) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			assistant.hide();
			for (javax.swing.JInternalFrame w : frame.getDesktop().getAllFrames()) {
				w.dispose();
			}
			frame.dispose();
		});
	}

	// ---- GIF writing ----

	/**
	 * Writes {@code frames} as an animated GIF that loops forever, using the JDK's GIF writer
	 * (it reduces each frame to 256 colours itself). Every frame must have the same size.
	 */
	static void writeGif(List<Frame> frames, File file) throws java.io.IOException {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
		ImageWriteParam param = writer.getDefaultWriteParam();
		file.delete();
		try (ImageOutputStream stream = ImageIO.createImageOutputStream(file)) {
			writer.setOutput(stream);
			writer.prepareWriteSequence(null);
			boolean first = true;
			for (Frame f : frames) {
				IIOMetadata meta = writer.getDefaultImageMetadata(
						ImageTypeSpecifier.createFromBufferedImageType(BufferedImage.TYPE_INT_RGB), param);
				String format = meta.getNativeMetadataFormatName();
				IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
				IIOMetadataNode control = child(root, "GraphicControlExtension");
				control.setAttribute("disposalMethod", "none");
				control.setAttribute("userInputFlag", "FALSE");
				control.setAttribute("transparentColorFlag", "FALSE");
				control.setAttribute("delayTime", Long.toString(Math.round(f.centis * PACE)));
				control.setAttribute("transparentColorIndex", "0");
				if (first) {
					// NETSCAPE2.0 application extension: loop count 0 = forever
					IIOMetadataNode apps = child(root, "ApplicationExtensions");
					IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
					app.setAttribute("applicationID", "NETSCAPE");
					app.setAttribute("authenticationCode", "2.0");
					app.setUserObject(new byte[] { 1, 0, 0 });
					apps.appendChild(app);
					first = false;
				}
				meta.setFromTree(format, root);
				writer.writeToSequence(new IIOImage(f.image, null, meta), param);
			}
			writer.endWriteSequence();
		} finally {
			writer.dispose();
		}
	}

	/** The child of {@code root} named {@code name}, made if missing. */
	private static IIOMetadataNode child(IIOMetadataNode root, String name) {
		for (int i = 0; i < root.getLength(); i++) {
			if (root.item(i).getNodeName().equalsIgnoreCase(name)) {
				return (IIOMetadataNode) root.item(i);
			}
		}
		IIOMetadataNode node = new IIOMetadataNode(name);
		root.appendChild(node);
		return node;
	}
}
