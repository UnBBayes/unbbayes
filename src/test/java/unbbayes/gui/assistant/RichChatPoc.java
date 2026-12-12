package unbbayes.gui.assistant;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.TreeSet;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.NetworkSession;
import unbbayes.assistant.Assistant;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.ChatClient;
import unbbayes.assistant.DocsSearch;
import unbbayes.assistant.Provider;
import unbbayes.assistant.SessionWorkspace;
import unbbayes.assistant.Workspace;
import unbbayes.gui.Theme;
import unbbayes.util.DocsLinks;

/**
 * Throwaway proof of concept for issue #718: is a richer chat view worth it? Not for merging.
 * <p>
 * Renders one scripted conversation two ways, side by side: on the left the real
 * {@link AssistantPanel} (Swing's HTML 3.2 viewer), on the right a candidate view built from
 * Swing components (rounded panels, a {@link JTable} for Markdown tables, real buttons, a code
 * block with Copy, small probability bars on the shown-evidence card). Both sides run the same
 * {@link Assistant} on asia.net with the same scripted model, so every card, step and flag on the
 * right comes from the real assistant, not from hand-made data. Undo, Redo and Clear on the right
 * call the assistant as the panel does.
 * <p>
 * Writes light and dark screenshots (English) and one Portuguese one, painted with
 * {@code printAll} (never a screen capture), and prints how long each view took to build.
 * Run after {@code mvn -o test-compile} with the test classpath:
 * {@code java -cp target/test-classes:target/classes:$(cat cp.txt) unbbayes.gui.assistant.RichChatPoc docs/assets/poc-718}.
 * Set {@code JAVA_TOOL_OPTIONS} to the window-placement agent first (see dev-display/README.md):
 * the frames are only made displayable, never shown, but the rule holds for every GUI run.
 */
public class RichChatPoc {

	/** Width of each view, as the docked assistant is about this wide. */
	static final int WIDTH = 460;
	static final int HEIGHT = 1180;

	public static void main(String[] args) throws Exception {
		File out = new File(args.length > 0 ? args[0] : "target/poc-718");
		out.mkdirs();
		int status = 0;
		try {
			shootAll(out);
		} catch (Throwable e) {
			e.printStackTrace();
			status = 1;
		}
		System.exit(status); // the frames are never shown, but they keep the JVM alive
	}

	private static void shootAll(File out) throws Exception {
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			String suffix = theme == Theme.DARK ? "dark" : "light";
			shoot(theme, Locale.ENGLISH, new File(out, "side-by-side-" + suffix + ".png"));
		}
		shoot(Theme.LIGHT, new Locale("pt", "BR"), new File(out, "side-by-side-pt-light.png"));
		System.out.println("Screenshots in " + out.getAbsolutePath());
	}

	// ------------------------------------------------------------------------------------
	// the scripted conversation

	/** The two questions the user asks. */
	static String[] questions(boolean pt) {
		return pt ? new String[] { "Adicione um sintoma de febre causado por bronquite. E como faço isso em Java?",
				"Se o raio X for anormal, qual a chance de câncer de pulmão? Mostre na minha janela." }
				: new String[] { "Add a fever symptom caused by bronchitis. And how would I do that in Java?",
						"If the X-ray is abnormal, how likely is lung cancer? Show me in my window." };
	}

	/**
	 * The model's replies: an edit (a change card with Undo) and a code block, then evidence shown
	 * in the window (a shown card) and a Markdown table. Every number in the table is UnBBayes's;
	 * the "7.5%" is not, so the assistant flags it, as it would flag a model's guess.
	 */
	static ScriptedTransport script(boolean pt) throws Exception {
		ActionRegistry registry = ActionRegistry.standard();
		NetworkSession session = open(registry);
		JSONObject prior = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L").put("T")))
				.getData();
		JSONObject after = registry.run(session, "query", new JSONObject().put("targets", new JSONArray().put("L").put("T"))
				.put("evidence", new JSONObject().put("X", "yes"))).getData();
		double l0 = yes(prior, 0), t0 = yes(prior, 1), l1 = yes(after, 0), t1 = yes(after, 1);
		Locale numbers = pt ? new Locale("pt", "BR") : Locale.ROOT;

		ScriptedTransport model = new ScriptedTransport();
		model.ollamaModels = Collections.emptyList();
		model.calls(null, "add_node", "{'name': 'Fever', 'states': ['yes', 'no']}", "add_edge",
				"{'from': 'bronchitis', 'to': 'Fever'}");
		model.text(pt ? "Pronto. A tabela de **Fever** começa uniforme; me diga P(Fever | B) e eu preencho.\n\n"
				+ "Em Java, com as ações do núcleo:\n\n```java\nActionRegistry actions = ActionRegistry.standard();\n"
				+ "actions.run(session, \"add_node\", new JSONObject()\n    .put(\"name\", \"Fever\")\n"
				+ "    .put(\"states\", new JSONArray().put(\"yes\").put(\"no\")));\n"
				+ "actions.run(session, \"add_edge\", new JSONObject()\n    .put(\"from\", \"B\").put(\"to\", \"Fever\"));\n```"
				: "Done. **Fever**'s table starts uniform; tell me P(Fever | B) and I'll fill it in.\n\n"
						+ "In Java, with the core's actions:\n\n```java\nActionRegistry actions = ActionRegistry.standard();\n"
						+ "actions.run(session, \"add_node\", new JSONObject()\n    .put(\"name\", \"Fever\")\n"
						+ "    .put(\"states\", new JSONArray().put(\"yes\").put(\"no\")));\n"
						+ "actions.run(session, \"add_edge\", new JSONObject()\n    .put(\"from\", \"B\").put(\"to\", \"Fever\"));\n```");
		model.calls(pt ? "Vou marcar o raio X como anormal na sua janela e propagar."
				: "I'll mark the X-ray as abnormal in your window and propagate.", "query", "{'targets': ['L', 'T']}",
				"show_in_window", "{'evidence': {'X': 'yes'}, 'targets': ['L', 'T']}");
		// the assistant sends an answer with a guessed number back to the tools once; the model
		// repeats it, so it reaches the user flagged
		String answer = pt ? String.format(numbers, "Com o raio X anormal, câncer de pulmão sobe de %.1f%% para **%.1f%%**.%n%n"
				+ "| Doença | Antes | Raio X anormal |%n|---|---:|---:|%n| Câncer de pulmão | %.1f%% | %.1f%% |%n"
				+ "| Tuberculose | %.1f%% | %.1f%% |%n%nEntre fumantes costuma-se citar uns 7,5%%; pergunte se quiser "
				+ "que eu confira com a rede.", l0 * 100, l1 * 100, l0 * 100, l1 * 100, t0 * 100, t1 * 100)
				: String.format(numbers, "With an abnormal X-ray, lung cancer rises from %.1f%% to **%.1f%%**.%n%n"
						+ "| Disease | Before | X-ray abnormal |%n|---|---:|---:|%n| Lung cancer | %.1f%% | %.1f%% |%n"
						+ "| Tuberculosis | %.1f%% | %.1f%% |%n%nFor smokers people often quote about 7.5%%; ask and "
						+ "I'll check that with the network.", l0 * 100, l1 * 100, l0 * 100, l1 * 100, t0 * 100,
						t1 * 100);
		model.text(answer).text(answer);
		return model;
	}

	private static double yes(JSONObject query, int i) {
		return query.getJSONArray("posteriors").getJSONObject(i).getJSONArray("probabilities").getDouble(0);
	}

	static NetworkSession open(ActionRegistry registry) {
		NetworkSession session = new NetworkSession();
		if (!registry.run(session, "open_network",
				new JSONObject().put("path", new File("examples/bn/net/asia.net").getAbsolutePath())).isOk()) {
			throw new IllegalStateException("examples/bn/net/asia.net did not open");
		}
		return session;
	}

	// ------------------------------------------------------------------------------------
	// screenshots

	private static void shoot(Theme theme, Locale locale, File file) throws Exception {
		boolean pt = "pt".equals(locale.getLanguage());
		File home = Files.createTempDirectory("poc-718").toFile();
		System.setProperty("user.home", home.getPath());
		final File settings = new File(home, ".unbbayes");
		AssistantSettings.of(Provider.OLLAMA, null).save(settings);

		// left: the real panel
		final ActionRegistry leftRegistry = ActionRegistry.standard();
		final NetworkSession leftSession = open(leftRegistry);
		final ScriptedTransport leftModel = script(pt);
		final AssistantPanel[] panel = new AssistantPanel[1];
		final RichChatView[] rich = new RichChatView[1];
		final JFrame[] frame = new JFrame[1];
		final long[] times = new long[2];
		SwingUtilities.invokeAndWait(() -> {
			theme.apply();
			long start = System.nanoTime();
			panel[0] = new AssistantPanel(() -> target(leftSession, leftRegistry), settings, leftModel, locale);
			times[0] = System.nanoTime() - start;
			start = System.nanoTime();
			rich[0] = new RichChatView(locale, panel[0]);
			times[1] = System.nanoTime() - start;
			frame[0] = new JFrame();
			JPanel both = new JPanel(new GridLayout(1, 2, 12, 0));
			both.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
			both.add(titled(pt ? "Hoje: JEditorPane (HTML 3.2)" : "Today: JEditorPane (HTML 3.2)", panel[0]));
			both.add(titled(pt ? "Candidato: componentes Swing" : "Candidate: Swing components", rich[0]));
			frame[0].setContentPane(both);
			frame[0].pack(); // displayable, never shown
			frame[0].setSize(WIDTH * 2 + 28, HEIGHT);
			frame[0].validate();
		});

		// right: the same assistant and script, heard through its listener
		ActionRegistry rightRegistry = ActionRegistry.standard();
		final NetworkSession rightSession = open(rightRegistry);
		AssistantSettings ollama = AssistantSettings.of(Provider.OLLAMA, null);
		ollama.setModel("qwen3.5:9b");
		ScriptedTransport rightModel = script(pt);
		Assistant assistant = new Assistant(new ChatClient(ollama, rightModel),
				new SessionWorkspace(rightSession, rightRegistry), rightRegistry,
				new DocsSearch(DocsLinks.base(), rightModel), locale, ollama.isAskFirst());
		assistant.setStepName(panel[0].text("stepName"));
		rich[0].setAssistant(assistant);
		assistant.setListener(rich[0].listener());

		long leftTurns = 0, rightTurns = 0;
		for (String question : questions(pt)) {
			long start = System.nanoTime();
			ask(panel[0], question);
			leftTurns += System.nanoTime() - start;
			final String q = question;
			SwingUtilities.invokeAndWait(() -> rich[0].user(q));
			start = System.nanoTime();
			final Assistant.Turn turn = assistant.ask(question);
			SwingUtilities.invokeAndWait(() -> rich[0].end(turn));
			rightTurns += System.nanoTime() - start;
		}
		// the cost of redrawing the whole conversation once, as each view does after a part arrives
		final long[] redraw = new long[2];
		SwingUtilities.invokeAndWait(() -> {
			long start = System.nanoTime();
			for (int i = 0; i < 20; i++) {
				panel[0].render();
				frame[0].validate();
			}
			redraw[0] = (System.nanoTime() - start) / 20;
			start = System.nanoTime();
			for (int i = 0; i < 20; i++) {
				rich[0].rebuild();
				frame[0].validate();
			}
			redraw[1] = (System.nanoTime() - start) / 20;
		});
		System.out.printf(Locale.ROOT, "%s %s: build left %.1f ms, right %.1f ms; two turns left %.0f ms (incl. panel "
				+ "polling), right %.0f ms; full redraw left %.2f ms, right %.2f ms%n", theme, locale, times[0] / 1e6,
				times[1] / 1e6, leftTurns / 1e6, rightTurns / 1e6, redraw[0] / 1e6, redraw[1] / 1e6);

		Thread.sleep(200);
		SwingUtilities.invokeAndWait(() -> {
			frame[0].validate();
			panel[0].scrollToEnd();
			rich[0].scrollToEnd();
			frame[0].validate();
			Container content = frame[0].getContentPane();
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
		});
		if (theme == Theme.LIGHT && !pt) {
			// the candidate's Undo is a real button: click it in the program and paint the result
			SwingUtilities.invokeAndWait(() -> {
				JButton undo = find(rich[0], rich[0].text.getString("undo"));
				if (undo == null) {
					throw new IllegalStateException("no Undo button");
				}
				undo.doClick();
				frame[0].validate();
				rich[0].scrollToEnd();
				frame[0].validate();
				BufferedImage image = new BufferedImage(rich[0].getWidth() * 2, rich[0].getHeight() * 2,
						BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(2, 2);
				g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				rich[0].printAll(g);
				g.dispose();
				try {
					ImageIO.write(image, "png", new File(file.getParentFile(), "candidate-after-undo-light.png"));
				} catch (java.io.IOException e) {
					throw new RuntimeException(e);
				}
				System.out.println("after Undo, Fever in the network: "
						+ (rightSession.getNetwork().getNode("Fever") != null));
			});
		}
		SwingUtilities.invokeAndWait(frame[0]::dispose);
	}

	/** The first button in {@code c} with this text. */
	private static JButton find(Container c, String text) {
		for (Component child : c.getComponents()) {
			if (child instanceof JButton && text.equals(((JButton) child).getText())) {
				return (JButton) child;
			}
			if (child instanceof Container) {
				JButton ret = find((Container) child, text);
				if (ret != null) {
					return ret;
				}
			}
		}
		return null;
	}

	private static AssistantPanel.Target target(final NetworkSession session, final ActionRegistry registry) {
		return new AssistantPanel.Target() {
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
		};
	}

	private static JComponent titled(String title, JComponent view) {
		JPanel ret = new JPanel(new BorderLayout(0, 6));
		JLabel label = new JLabel(title);
		label.setFont(label.getFont().deriveFont(Font.BOLD));
		ret.add(label, BorderLayout.NORTH);
		ret.add(view);
		return ret;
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
		Thread.sleep(100);
	}

	// ------------------------------------------------------------------------------------
	// the candidate view

	/**
	 * The candidate: the conversation as Swing components. Each part is a component in one
	 * column; Markdown is walked with commonmark (already a dependency) into text panes, tables,
	 * lists and code blocks instead of into HTML. Colours come from the look and feel, as the
	 * panel's CSS does, so it follows the light and dark themes.
	 */
	static final class RichChatView extends JPanel {
		private static final long serialVersionUID = 1L;
		private static final Parser MARKDOWN = Parser.builder()
				.extensions(Collections.singletonList(TablesExtension.create())).build();

		final ResourceBundle text;
		private final Locale locale;
		/** Used only for its plain-words descriptions of tool calls, so both views say the same. */
		private final AssistantPanel words;
		private final Column column = new Column();
		private final JScrollPane scroll;
		/** The parts in order: user text, notes, steps, changes, shown evidence and turns. */
		private final List<Object> parts = new ArrayList<Object>();
		private Assistant assistant;

		RichChatView(Locale locale, AssistantPanel words) {
			super(new BorderLayout());
			this.locale = locale;
			this.words = words;
			this.text = ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources", locale);
			column.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 10));
			scroll = new JScrollPane(column);
			scroll.setBorder(BorderFactory.createMatteBorder(1, 1, 1, 1, line()));
			scroll.getVerticalScrollBar().setUnitIncrement(16);
			add(scroll);
		}

		void setAssistant(Assistant assistant) {
			this.assistant = assistant;
		}

		/** Hears the assistant's parts as they happen, as the panel's own listener does. */
		Assistant.Listener listener() {
			return new Assistant.Listener() {
				public void note(String s) {
					add(new Note(s));
				}

				public void step(Assistant.Step step) {
					add(step);
				}

				public void change(Assistant.Change change) {
					add(change);
				}

				public void shown(Assistant.Shown shown) {
					add(shown);
				}

				private void add(final Object part) {
					SwingUtilities.invokeLater(() -> {
						parts.add(part);
						rebuild();
					});
				}
			};
		}

		void user(String s) {
			parts.add(new User(s));
			rebuild();
		}

		void end(Assistant.Turn turn) {
			parts.add(turn);
			rebuild();
		}

		void scrollToEnd() {
			column.validate();
			scroll.validate();
			scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
		}

		/** Builds every part's component again (a theme change or an Undo redraws this way). */
		void rebuild() {
			column.removeAll();
			for (Object part : parts) {
				column.add(component(part));
			}
			column.revalidate();
			column.repaint();
		}

		private Component component(Object part) {
			if (part instanceof User) {
				return userBubble(((User) part).text);
			}
			if (part instanceof Note) {
				return markdown(((Note) part).text);
			}
			if (part instanceof Assistant.Step) {
				Assistant.Step step = (Assistant.Step) part;
				JTextPane line = textPane(); // wraps, and can be selected and copied
				SimpleAttributeSet a = plain();
				StyleConstants.setForeground(a, muted());
				StyleConstants.setFontSize(a, plainSize() - 1);
				append(line, (step.isOk() ? "✓ " : "✗ ") + format(step.isOk() ? "ran" : "failed", step.getTool())
						+ " · " + step.getSummary(), a);
				return spaced(line, 4);
			}
			if (part instanceof Assistant.Change) {
				return changeCard((Assistant.Change) part);
			}
			if (part instanceof Assistant.Shown) {
				return shownCard((Assistant.Shown) part);
			}
			Assistant.Turn turn = (Assistant.Turn) part;
			Column ret = new Column();
			if (!turn.getText().trim().isEmpty()) {
				ret.add(markdown(turn.getText()));
			}
			if (!turn.getUnsupportedNumbers().isEmpty()) {
				ret.add(flag(format("unsupportedNumbers", String.join(", ", turn.getUnsupportedNumbers()))));
			}
			return ret;
		}

		// --- user bubble

		private Component userBubble(String s) {
			JTextPane body = textPane();
			append(body, s, plain());
			Rounded bubble = new Rounded(mix(background(), accent(), 0.16), null, 14);
			bubble.setLayout(new BorderLayout());
			bubble.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
			bubble.add(body);
			// as wide as its longest line, at most 82% of the column, on the right
			FontMetrics fm = body.getFontMetrics(body.getFont());
			int natural = 0;
			for (String line : s.split("\n")) {
				natural = Math.max(natural, fm.stringWidth(line));
			}
			final int naturalWidth = natural + 24 + 4;
			JPanel row = new JPanel(new LayoutManager() {
				public void addLayoutComponent(String name, Component comp) {
				}

				public void removeLayoutComponent(Component comp) {
				}

				public Dimension preferredLayoutSize(Container parent) {
					int w = Math.max(parent.getWidth(), 100);
					int bw = Math.min(naturalWidth, (int) (w * 0.82));
					bubble.setSize(bw, Short.MAX_VALUE);
					return new Dimension(w, bubble.getPreferredSize().height + 10);
				}

				public Dimension minimumLayoutSize(Container parent) {
					return preferredLayoutSize(parent);
				}

				public void layoutContainer(Container parent) {
					int w = parent.getWidth();
					int bw = Math.min(naturalWidth, (int) (w * 0.82));
					bubble.setSize(bw, Short.MAX_VALUE);
					bubble.setBounds(w - bw, 0, bw, bubble.getPreferredSize().height);
				}
			});
			row.setOpaque(false);
			row.add(bubble);
			return row;
		}

		// --- cards

		private Component changeCard(final Assistant.Change change) {
			boolean undone = change.isUndone();
			boolean removes = false;
			List<String> lines = new ArrayList<String>();
			for (int i = 0; i < change.getCalls().size(); i++) {
				ChatClient.ToolCall call = change.getCalls().get(i);
				boolean removal = call.getName().startsWith("remove_");
				removes |= removal;
				lines.add((removal ? "− " : "+ ") + words.describe(call, change.getResults().get(i)));
			}
			Color hue = undone ? muted() : removes ? new Color(0xd0, 0x3e, 0x3e) : new Color(0x2e, 0x9d, 0x5b);
			JButton action = null;
			if (change.isUndoable()) {
				final String key = undone ? "redo" : "undo";
				action = button(text.getString(key), () -> {
					boolean ok = "undo".equals(key) ? assistant.undo(change) : assistant.redo(change);
					if (ok) {
						rebuild();
					}
				});
			}
			return card(hue, undone ? 0.06 : 0.12, (undone ? "↶ " : "✦ ")
					+ text.getString(undone ? "changeUndone" : "changed"), lines, action, null);
		}

		private Component shownCard(final Assistant.Shown shown) {
			List<String> lines = new ArrayList<String>();
			JSONObject evidence = shown.getEvidence();
			for (String node : new TreeSet<String>(evidence.keySet())) {
				lines.add("● " + format("evidenceLine", node, evidence.getString(node)));
			}
			for (String node : shown.getCleared()) {
				lines.add("○ " + format("clearedLine", node));
			}
			JButton clear = evidence.length() == 0 ? null : button(text.getString("clearEvidence"), () -> {
				assistant.clearShown();
				rebuild();
			});
			return card(new Color(0x2f, 0x6f, 0xd6), 0.12, "◉ " + text.getString("shown"), lines, clear,
					bars(shown.getPosteriors()));
		}

		/** A rounded, tinted card with a coloured stripe on the left, a title, lines and an optional button. */
		private Component card(Color hue, double tint, String title, List<String> lines, JButton action,
				Component extra) {
			Color fg = mix(foreground(), hue, 0.55);
			Rounded card = new Rounded(mix(background(), hue, tint), hue, 10);
			card.setLayout(new BorderLayout(0, 4));
			card.setBorder(BorderFactory.createEmptyBorder(8, 14, 10, 10));
			JPanel head = new JPanel(new BorderLayout());
			head.setOpaque(false);
			JLabel label = new JLabel(title);
			label.setFont(label.getFont().deriveFont(Font.BOLD));
			label.setForeground(fg);
			head.add(label, BorderLayout.WEST);
			if (action != null) {
				head.add(action, BorderLayout.EAST);
			}
			card.add(head, BorderLayout.NORTH);
			Column body = new Column();
			for (String line : lines) {
				JLabel l = new JLabel(line);
				l.setFont(small());
				l.setForeground(fg);
				body.add(l);
			}
			if (extra != null) {
				body.add(extra);
			}
			card.add(body);
			return spaced(card, 10);
		}

		/** Small probability bars for the posteriors a shown card carries: the numbers are UnBBayes's. */
		private Component bars(JSONArray posteriors) {
			Column ret = new Column();
			ret.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
			for (int i = 0; i < posteriors.length(); i++) {
				JSONObject p = posteriors.getJSONObject(i);
				JSONArray states = p.optJSONArray("states");
				JSONArray probs = p.optJSONArray("probabilities");
				String node = p.optString("node", p.optString("name", "?"));
				for (int s = 0; probs != null && s < probs.length(); s++) {
					String state = states == null ? String.valueOf(s) : states.optString(s);
					if (!"yes".equals(state) && s > 0) {
						continue; // one bar per node is enough for a chat card
					}
					ret.add(new Bar(node + " = " + state, probs.getDouble(s)));
				}
			}
			return ret;
		}

		private Component flag(String s) {
			Color red = error();
			Rounded chip = new Rounded(mix(background(), red, 0.12), null, 10);
			chip.setLayout(new BorderLayout(8, 0));
			chip.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
			JLabel icon = new JLabel("⚠");
			icon.setForeground(red);
			icon.setVerticalAlignment(SwingConstants.TOP);
			chip.add(icon, BorderLayout.WEST);
			JTextPane body = textPane();
			SimpleAttributeSet a = plain();
			StyleConstants.setForeground(a, mix(foreground(), red, 0.6));
			append(body, s, a);
			chip.add(body);
			return spaced(chip, 10);
		}

		// --- Markdown into components

		private Component markdown(String s) {
			Column ret = new Column();
			Node doc = MARKDOWN.parse(s == null ? "" : s);
			for (Node block = doc.getFirstChild(); block != null; block = block.getNext()) {
				ret.add(block(block, 0));
			}
			return spaced(ret, 6);
		}

		private Component block(Node block, int depth) {
			if (block instanceof Paragraph || block instanceof Heading) {
				JTextPane pane = textPane();
				SimpleAttributeSet base = plain();
				if (block instanceof Heading) {
					StyleConstants.setBold(base, true);
					StyleConstants.setFontSize(base, StyleConstants.getFontSize(base) + 1);
				}
				inline(pane, block, base);
				return spaced(pane, 6);
			}
			if (block instanceof TableBlock) {
				return spaced(table((TableBlock) block), 8);
			}
			if (block instanceof FencedCodeBlock) {
				FencedCodeBlock code = (FencedCodeBlock) block;
				return spaced(code(code.getLiteral(), code.getInfo()), 8);
			}
			if (block instanceof IndentedCodeBlock) {
				return spaced(code(((IndentedCodeBlock) block).getLiteral(), ""), 8);
			}
			if (block instanceof BulletList || block instanceof OrderedList) {
				Column list = new Column();
				int n = block instanceof OrderedList ? ((OrderedList) block).getStartNumber() : 0;
				for (Node item = block.getFirstChild(); item != null; item = item.getNext()) {
					JPanel row = new JPanel(new BorderLayout(6, 0));
					row.setOpaque(false);
					JLabel bullet = new JLabel(block instanceof OrderedList ? (n++) + "." : "•");
					bullet.setVerticalAlignment(SwingConstants.TOP);
					bullet.setForeground(muted());
					row.add(bullet, BorderLayout.WEST);
					Column body = new Column();
					for (Node child = item.getFirstChild(); child != null; child = child.getNext()) {
						body.add(block(child, depth + 1));
					}
					row.add(body);
					list.add(row);
				}
				list.setBorder(BorderFactory.createEmptyBorder(0, 6, 4, 0));
				return list;
			}
			// anything else (quotes, rules, HTML): its text, plainly
			JTextPane pane = textPane();
			inline(pane, block, plain());
			return pane;
		}

		/** Inline Markdown into a styled document: bold, italics, code, links. */
		private void inline(JTextPane pane, Node parent, SimpleAttributeSet style) {
			for (Node n = parent.getFirstChild(); n != null; n = n.getNext()) {
				if (n instanceof Text) {
					append(pane, ((Text) n).getLiteral(), style);
				} else if (n instanceof SoftLineBreak) {
					append(pane, " ", style);
				} else if (n instanceof HardLineBreak) {
					append(pane, "\n", style);
				} else if (n instanceof Code) {
					SimpleAttributeSet a = new SimpleAttributeSet(style);
					StyleConstants.setFontFamily(a, Font.MONOSPACED);
					StyleConstants.setBackground(a, mix(background(), foreground(), 0.08));
					append(pane, ((Code) n).getLiteral(), a);
				} else if (n instanceof StrongEmphasis) {
					SimpleAttributeSet a = new SimpleAttributeSet(style);
					StyleConstants.setBold(a, true);
					inline(pane, n, a);
				} else if (n instanceof Emphasis) {
					SimpleAttributeSet a = new SimpleAttributeSet(style);
					StyleConstants.setItalic(a, true);
					inline(pane, n, a);
				} else if (n instanceof Link) {
					SimpleAttributeSet a = new SimpleAttributeSet(style);
					StyleConstants.setForeground(a, link());
					StyleConstants.setUnderline(a, true);
					a.addAttribute("href", ((Link) n).getDestination());
					inline(pane, n, a);
				} else {
					inline(pane, n, style);
				}
			}
		}

		/** A Markdown table as a JTable: aligned columns, a header, row selection and Ctrl/Cmd+C as tab-separated text. */
		private Component table(TableBlock block) {
			List<String> header = new ArrayList<String>();
			List<List<String>> rows = new ArrayList<List<String>>();
			List<TableCell.Alignment> align = new ArrayList<TableCell.Alignment>();
			for (Node section = block.getFirstChild(); section != null; section = section.getNext()) {
				for (Node row = section.getFirstChild(); row != null; row = row.getNext()) {
					if (!(row instanceof TableRow)) {
						continue;
					}
					List<String> cells = new ArrayList<String>();
					for (Node cell = row.getFirstChild(); cell != null; cell = cell.getNext()) {
						cells.add(plainText(cell));
						if (section instanceof TableHead) {
							align.add(((TableCell) cell).getAlignment());
						}
					}
					if (section instanceof TableHead) {
						header = cells;
					} else {
						rows.add(cells);
					}
				}
			}
			Object[][] data = new Object[rows.size()][header.size()];
			for (int r = 0; r < rows.size(); r++) {
				for (int c = 0; c < header.size(); c++) {
					data[r][c] = c < rows.get(r).size() ? rows.get(r).get(c) : "";
				}
			}
			final JTable table = new JTable(new DefaultTableModel(data, header.toArray()) {
				private static final long serialVersionUID = 1L;

				@Override
				public boolean isCellEditable(int row, int column) {
					return false;
				}
			});
			table.setShowVerticalLines(false);
			table.setShowHorizontalLines(true);
			table.setGridColor(mix(background(), foreground(), 0.10));
			table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 8);
			table.setIntercellSpacing(new Dimension(0, 1));
			table.setFillsViewportHeight(false);
			final List<TableCell.Alignment> alignment = align;
			DefaultTableCellRenderer cells = new DefaultTableCellRenderer() {
				private static final long serialVersionUID = 1L;

				@Override
				public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
						int row, int column) {
					JLabel l = (JLabel) super.getTableCellRendererComponent(t, value, selected, false, row, column);
					TableCell.Alignment a = column < alignment.size() ? alignment.get(column) : null;
					l.setHorizontalAlignment(a == TableCell.Alignment.RIGHT ? SwingConstants.RIGHT
							: a == TableCell.Alignment.CENTER ? SwingConstants.CENTER : SwingConstants.LEFT);
					l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
					if (!selected) {
						l.setBackground(row % 2 == 1 ? mix(background(), foreground(), 0.035) : background());
					}
					return l;
				}
			};
			table.setDefaultRenderer(Object.class, cells);
			DefaultTableCellRenderer head = new DefaultTableCellRenderer() {
				private static final long serialVersionUID = 1L;

				@Override
				public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
						int row, int column) {
					JLabel l = (JLabel) super.getTableCellRendererComponent(t, value, false, false, row, column);
					l.setFont(l.getFont().deriveFont(Font.BOLD));
					l.setBackground(mix(background(), foreground(), 0.07));
					TableCell.Alignment a = column < alignment.size() ? alignment.get(column) : null;
					l.setHorizontalAlignment(a == TableCell.Alignment.RIGHT ? SwingConstants.RIGHT : SwingConstants.LEFT);
					l.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
					return l;
				}
			};
			table.getTableHeader().setDefaultRenderer(head);
			table.getTableHeader().setReorderingAllowed(false);
			table.getAccessibleContext().setAccessibleName(header.isEmpty() ? "table" : String.join(", ", header));
			Rounded frame = new Rounded(background(), null, 10) {
				private static final long serialVersionUID = 1L;

				@Override
				public Dimension getPreferredSize() {
					return new Dimension(super.getPreferredSize().width, table.getTableHeader().getPreferredSize().height
							+ table.getRowHeight() * table.getRowCount() + 4);
				}
			};
			frame.setOutline(line());
			frame.setLayout(new BorderLayout());
			frame.setBorder(BorderFactory.createEmptyBorder(1, 1, 2, 1));
			frame.add(table.getTableHeader(), BorderLayout.NORTH);
			frame.add(table);
			return frame;
		}

		/** A code block: monospaced, not wrapped (scrolls sideways), with its language and a Copy button. */
		private Component code(final String literal, String info) {
			final String code = literal.endsWith("\n") ? literal.substring(0, literal.length() - 1) : literal;
			Rounded box = new Rounded(mix(background(), foreground(), 0.06), null, 10);
			box.setOutline(line());
			box.setLayout(new BorderLayout());
			JPanel head = new JPanel(new BorderLayout());
			head.setOpaque(false);
			head.setBorder(BorderFactory.createEmptyBorder(4, 10, 0, 6));
			JLabel lang = new JLabel(info == null || info.isEmpty() ? "code" : info);
			lang.setFont(small());
			lang.setForeground(muted());
			head.add(lang, BorderLayout.WEST);
			final JButton copy = button(locale.getLanguage().equals("pt") ? "Copiar" : "Copy", null);
			copy.addActionListener(e -> {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code), null);
				copy.setText(locale.getLanguage().equals("pt") ? "Copiado" : "Copied");
			});
			head.add(copy, BorderLayout.EAST);
			box.add(head, BorderLayout.NORTH);
			JTextArea area = new JTextArea(code);
			area.setEditable(false);
			area.setOpaque(false);
			area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, plainSize() - 1));
			area.setForeground(foreground());
			area.setBorder(BorderFactory.createEmptyBorder(2, 10, 8, 10));
			area.getAccessibleContext().setAccessibleName(lang.getText());
			JScrollPane sideways = new JScrollPane(area, JScrollPane.VERTICAL_SCROLLBAR_NEVER,
					JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
			sideways.setBorder(null);
			sideways.setOpaque(false);
			sideways.getViewport().setOpaque(false);
			box.add(sideways);
			return box;
		}

		// --- small pieces

		private JTextPane textPane() {
			final JTextPane pane = new JTextPane();
			pane.setEditable(false); // still selectable and copyable
			pane.setOpaque(false);
			pane.setBorder(null);
			pane.setMargin(new Insets(0, 0, 0, 0));
			pane.setForeground(foreground());
			pane.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					int pos = pane.viewToModel(e.getPoint());
					AttributeSet a = ((StyledDocument) pane.getDocument()).getCharacterElement(pos).getAttributes();
					Object href = a.getAttribute("href");
					if (href != null) {
						System.out.println("open " + href); // the panel's browse() in a real version
					}
				}
			});
			pane.addMouseMotionListener(new MouseAdapter() {
				@Override
				public void mouseMoved(MouseEvent e) {
					int pos = pane.viewToModel(e.getPoint());
					Object href = ((StyledDocument) pane.getDocument()).getCharacterElement(pos).getAttributes()
							.getAttribute("href");
					pane.setCursor(href != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
				}
			});
			return pane;
		}

		private static void append(JTextPane pane, String s, AttributeSet a) {
			StyledDocument doc = pane.getStyledDocument();
			try {
				doc.insertString(doc.getLength(), s, a);
			} catch (BadLocationException e) {
				throw new IllegalStateException(e);
			}
		}

		private SimpleAttributeSet plain() {
			SimpleAttributeSet a = new SimpleAttributeSet();
			Font f = UIManager.getFont("Label.font");
			StyleConstants.setFontFamily(a, f == null ? Font.SANS_SERIF : f.getFamily());
			StyleConstants.setFontSize(a, plainSize());
			StyleConstants.setForeground(a, foreground());
			StyleConstants.setLineSpacing(a, 0.15f);
			return a;
		}

		private static int plainSize() {
			Font f = UIManager.getFont("Label.font");
			return f == null ? 13 : f.getSize();
		}

		private static Font small() {
			Font f = UIManager.getFont("Label.font");
			return f == null ? new Font(Font.SANS_SERIF, Font.PLAIN, 12) : f.deriveFont((float) f.getSize() - 1);
		}

		private JButton button(String label, final Runnable action) {
			JButton b = new JButton(label);
			b.putClientProperty("JButton.buttonType", "roundRect");
			b.setFont(small());
			b.setMargin(new Insets(1, 8, 1, 8));
			b.setFocusable(true);
			b.getAccessibleContext().setAccessibleName(label);
			if (action != null) {
				b.addActionListener(e -> action.run());
			}
			return b;
		}

		private static String plainText(Node node) {
			StringBuilder ret = new StringBuilder();
			for (Node n = node.getFirstChild(); n != null; n = n.getNext()) {
				if (n instanceof Text) {
					ret.append(((Text) n).getLiteral());
				} else if (n instanceof Code) {
					ret.append(((Code) n).getLiteral());
				} else {
					ret.append(plainText(n));
				}
			}
			return ret.toString();
		}

		private String format(String key, Object... args) {
			return new java.text.MessageFormat(text.getString(key), locale).format(args);
		}

		private static Component spaced(Component c, int below) {
			JPanel ret = new JPanel(new BorderLayout());
			ret.setOpaque(false);
			ret.setBorder(BorderFactory.createEmptyBorder(0, 0, below, 0));
			ret.add(c);
			return ret;
		}

		static Color background() {
			Color c = UIManager.getColor("Panel.background");
			return c != null ? c : Color.WHITE;
		}

		static Color foreground() {
			Color c = UIManager.getColor("Label.foreground");
			return c != null ? c : Color.BLACK;
		}

		static Color muted() {
			Color c = UIManager.getColor("Label.disabledForeground");
			return c != null ? c : Color.GRAY;
		}

		static Color line() {
			Color c = UIManager.getColor("Component.borderColor");
			return c != null ? c : Color.GRAY;
		}

		static Color link() {
			Color c = UIManager.getColor("Component.linkColor");
			return c != null ? c : new Color(0x29, 0x62, 0xff);
		}

		static Color accent() {
			Color c = UIManager.getColor("Component.accentColor");
			return c != null ? c : link();
		}

		static Color error() {
			Color c = UIManager.getColor("Component.error.focusedBorderColor");
			return c != null ? c : new Color(0xb0, 0x00, 0x20);
		}

		static Color mix(Color a, Color b, double t) {
			return AssistantPanel.mix(a, b, t);
		}
	}

	/** User text, a model's note and their kinds, as parts of the conversation. */
	private static final class User {
		final String text;

		User(String text) {
			this.text = text;
		}
	}

	private static final class Note {
		final String text;

		Note(String text) {
			this.text = text;
		}
	}

	/**
	 * A column of components, each as wide as the column and as tall as it wants at that width,
	 * so wrapped text panes get the right height. Tracks the viewport's width when scrolled.
	 */
	static final class Column extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		Column() {
			setOpaque(false);
			setLayout(new LayoutManager() {
				public void addLayoutComponent(String name, Component comp) {
				}

				public void removeLayoutComponent(Component comp) {
				}

				public Dimension preferredLayoutSize(Container parent) {
					Insets in = parent.getInsets();
					int w = Math.max(parent.getWidth() - in.left - in.right, 50);
					int h = 0;
					for (Component c : parent.getComponents()) {
						h += height(c, w);
					}
					return new Dimension(w + in.left + in.right, h + in.top + in.bottom);
				}

				public Dimension minimumLayoutSize(Container parent) {
					return new Dimension(0, 0);
				}

				public void layoutContainer(Container parent) {
					Insets in = parent.getInsets();
					int w = parent.getWidth() - in.left - in.right;
					int y = in.top;
					for (Component c : parent.getComponents()) {
						int h = height(c, w);
						c.setBounds(in.left, y, w, h);
						y += h;
					}
				}
			});
		}

		/** The height {@code c} wants at width {@code w}: sized first, as text panes wrap to their width. */
		static int height(Component c, int w) {
			// Swing asks for a preferred height before it sets the width a text pane wraps to, so
			// a wrapped pane deep in a card reports the height of its old width (one line, when
			// new). Lay the subtree out twice: the first pass gives every pane its width, the
			// second measures with it. This is the fiddly part of a component-built chat view.
			for (int pass = 0; pass < 2; pass++) {
				c.setSize(w, Short.MAX_VALUE);
				layoutTree(c);
			}
			return c.getPreferredSize().height;
		}

		private static void layoutTree(Component c) {
			if (c instanceof Container) {
				Container container = (Container) c;
				container.doLayout();
				for (Component child : container.getComponents()) {
					layoutTree(child);
				}
			}
		}

		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return 16;
		}

		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	/** A panel painted as a rounded rectangle, with an optional stripe on the left and outline. */
	static class Rounded extends JPanel {
		private static final long serialVersionUID = 1L;
		private final Color fill;
		private final Color stripe;
		private final int arc;
		private Color outline;

		Rounded(Color fill, Color stripe, int arc) {
			this.fill = fill;
			this.stripe = stripe;
			this.arc = arc;
			setOpaque(false);
		}

		void setOutline(Color outline) {
			this.outline = outline;
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(fill);
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
			if (stripe != null) {
				g2.setClip(0, 0, 4, getHeight());
				g2.setColor(stripe);
				g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
				g2.setClip(null);
			}
			if (outline != null) {
				g2.setColor(outline);
				g2.setStroke(new BasicStroke(1f));
				g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
			}
			g2.dispose();
		}

		@Override
		protected void paintChildren(Graphics g) {
			// keep children inside the rounded corners (a table's header, for one)
			Graphics2D g2 = (Graphics2D) g.create();
			g2.clip(new java.awt.geom.RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, arc, arc));
			super.paintChildren(g2);
			g2.dispose();
		}
	}

	/** One probability as a labelled bar, the way the network window draws its monitors. */
	static final class Bar extends JPanel {
		private static final long serialVersionUID = 1L;
		private final String label;
		private final double value;

		Bar(String label, double value) {
			this.label = label;
			this.value = value;
			setFont(RichChatView.small());
			getAccessibleContext().setAccessibleName(String.format(Locale.ROOT, "%s %.1f%%", label, value * 100));
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(100, getFontMetrics(getFont()).getHeight() + 4);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			FontMetrics fm = g2.getFontMetrics();
			int labelW = Math.min(getWidth() / 2, 150);
			int pctW = fm.stringWidth("100.0%") + 6;
			int barX = labelW, barW = Math.max(getWidth() - labelW - pctW, 10);
			int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
			g2.setColor(RichChatView.mix(RichChatView.foreground(), new Color(0x2f, 0x6f, 0xd6), 0.55));
			g2.drawString(label, 0, y);
			g2.setColor(RichChatView.mix(RichChatView.background(), RichChatView.foreground(), 0.10));
			g2.fillRoundRect(barX, 4, barW, getHeight() - 8, 6, 6);
			g2.setColor(new Color(0x2f, 0x6f, 0xd6));
			g2.fillRoundRect(barX, 4, (int) Math.max(2, barW * value), getHeight() - 8, 6, 6);
			g2.setColor(RichChatView.foreground());
			String pct = String.format(Locale.ROOT, "%.1f%%", value * 100);
			g2.drawString(pct, getWidth() - fm.stringWidth(pct), y);
			g2.dispose();
		}
	}

}
