import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.*;

import unbbayes.gui.SvgIcons;
import unbbayes.gui.Theme;

/**
 * The Assistant in the Core 5.0 window (#1768). Never shipped.
 *
 * Where the numbers come from: the beliefs of asia.net are calculated here by UnBBayes. The wet-grass network and the
 * fever table are the ones of today's Assistant pictures (AssistantScreenshots); their beliefs and the eight noisy-OR
 * numbers were calculated by UnBBayes. The conversations are written by hand: no model answered them.
 */
public final class AssistantMockups {
	static final int W = 1440, H = 900, COL = 348, IN = 316;
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	public static void main(String[] a) throws Exception {
		CoreMockups.nets = new File("examples/bn/net");
		String only = a.length > 1 ? a[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			MebnLearningMockups.p = DesignKit.p;
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("01-open", AssistantMockups::open);
			s.put("02-working", AssistantMockups::working);
			s.put("03-built", AssistantMockups::built);
			s.put("04-changes", AssistantMockups::changes);
			s.put("05-table", AssistantMockups::table);
			s.put("06-evidence", AssistantMockups::evidence);
			s.put("07-why", AssistantMockups::why);
			s.put("08-ask-first", AssistantMockups::askFirst);
			s.put("09-check", AssistantMockups::check);
			s.put("10-setup", () -> setup(0));
			s.put("11-setup-key", AssistantMockups::setupKey);
			s.put("12-lesson", AssistantMockups::lesson);
			s.put("13-no-answer", AssistantMockups::noAnswer);
			s.put("14-save", AssistantMockups::save);
			s.put("15-older-undo", AssistantMockups::olderUndo);
			s.put("16-small", AssistantMockups::small);
			s.put("17-web", AssistantMockups::web);
			s.put("18-built-pt", AssistantMockups::built);
			s.put("19-learn-file", AssistantMockups::learnFile);
			s.put("20-learn-result", AssistantMockups::learnResult);
			s.put("21-learn-table", AssistantMockups::learnTable);
			s.put("22-setup-missing", () -> setup(1));
			s.put("23-setup-stopped", () -> setup(2));
			s.put("24-stopped", AssistantMockups::stopped);
			s.put("25-long", AssistantMockups::longTalk);
			s.put("26-large", AssistantMockups::large);
			s.put("27-mebn", AssistantMockups::mebn);
			s.put("28-1280", AssistantMockups::built);
			s.put("29-wide", AssistantMockups::changes);
			s.put("30-learn-online", AssistantMockups::learnOnline);
			s.put("31-learn-suggest", AssistantMockups::learnSuggest);
			s.put("32-today-file", () -> today(0));
			s.put("33-today-ready", () -> today(1));
			s.put("34-today-result", () -> today(2));
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					wide = k.contains("wide");
					online = k.contains("online") || k.contains("today");
					DesignKit.paint(v.get(), k.contains("small") ? W / 2 : k.contains("1280") ? 1280 : wide ? 1680 : W, k.contains("small") ? 560 : H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	// ---- the Assistant's own colour and sign: always together, so nothing depends on the colour alone ----

	static Color own() {
		return DesignKit.Kind.VARIABLE.line();
	}

	static Color ownFill() {
		return DesignKit.Kind.VARIABLE.fill();
	}

	/** A star with four points and a small one beside it. */
	static void spark(Graphics2D g, double x, double y, double r, Color c) {
		g.setColor(c);
		g.fill(star(x, y, r));
	}

	static Shape star(double x, double y, double r) {
		Path2D p = new Path2D.Double();
		double k = r * .26;
		p.moveTo(x, y - r);
		p.quadTo(x + k * .6, y - k * .6, x + r, y);
		p.quadTo(x + k * .6, y + k * .6, x, y + r);
		p.quadTo(x - k * .6, y + k * .6, x - r, y);
		p.quadTo(x - k * .6, y - k * .6, x, y - r);
		return p;
	}

	static Icon sparkIcon() {
		return DesignKit.icon(18, 16, g -> {
			spark(g, 8, 8.5, 7, own());
			spark(g, 15, 3.2, 3, own());
		});
	}

	static void badge(Graphics2D g, double x, double y) {
		g.setColor(own());
		g.fill(new Ellipse2D.Double(x - 9, y - 9, 18, 18));
		spark(g, x, y, 6.5, DesignKit.panel());
	}

	// ---- the window ----

	static JComponent window(boolean undo, String[] tabs, int tab, JComponent page, String status, JComponent assistant) {
		JMenuBar bar = new JMenuBar();
		for (String s : new String[] { t("File", "Arquivo"), t("Edit", "Editar"), t("View", "Exibir"), t("Window", "Janela"), "Plugins", t("Help", "Ajuda") }) {
			bar.add(new JMenu(s));
		}
		JComponent tools = DesignKit.row(2, CoreMockups.act("file-plus", t("New", "Novo"), true), CoreMockups.act("folder-open", t("Open…", "Abrir…"), true), CoreMockups.act("save", t("Save", "Salvar"), true), DesignKit.bar(),
				CoreMockups.act("undo-2", t("Undo", "Desfazer"), undo), CoreMockups.redo(), DesignKit.push(), CoreMockups.act("search", t("Search commands…", "Buscar comandos…"), true), DesignKit.bar(), CoreMockups.act("sun", "", true), CoreMockups.act("circle-question-mark", "", true),
				DesignKit.bar(), DesignKit.tool(sparkIcon(), t("Assistant", "Assistente"), assistant != null));
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.edge(bar, 0, 0, 1, 0), BorderLayout.NORTH);
		head.add(DesignKit.edge(DesignKit.pad(DesignKit.filled(new BorderLayout(), DesignKit.panel()), 0, 0, 0, 0), 0, 0, 0, 0));
		head.add(DesignKit.pad(tools, 4, 6, 4, 10));
		JPanel doc = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		doc.add(CoreMockups.docTabs(tab, tabs), BorderLayout.NORTH);
		doc.add(page);
		if (status != null) {
			doc.add(DesignKit.status(status, status.startsWith("135") ? "17%" : "100%"), BorderLayout.SOUTH);
		}
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		x.add(doc);
		if (assistant != null) {
			x.add(DesignKit.fixed(assistant, COL), BorderLayout.EAST);
		}
		return x;
	}

	/** Whether the window is wide enough for the details beside the Assistant: the network always keeps 640 px. */
	static boolean wide;

	/** Core's page, with the strip of the Assistant between its bar and the canvas. */
	static JComponent page(int mode, JComponent side, JComponent strip, JComponent centre, JComponent right) {
		JPanel c = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		if (strip != null) {
			c.add(strip, BorderLayout.NORTH);
		}
		c.add(centre);
		List<JComponent> bar = new ArrayList<>(List.of(DesignKit.segments(mode, t("Model", "Modelo"), t("Beliefs", "Crenças")), DesignKit.push()));
		if (!wide) {
			bar.add(DesignKit.button(t("Details", "Detalhes")));
		}
		bar.addAll(List.of(DesignKit.menu(t("More", "Mais")), mode == 0 ? DesignKit.primary(t("See beliefs", "Ver crenças")) : DesignKit.button(t("Clear evidence", "Limpar evidências"))));
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(DesignKit.row(8, bar.toArray(new JComponent[0])), 8, 12, 8, 12));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		x.add(DesignKit.fixed(CoreMockups.framed(side, 0, 1), 252), BorderLayout.WEST);
		x.add(c);
		if (wide && right != null) {
			x.add(DesignKit.fixed(CoreMockups.framed(right, 1, 0), 284), BorderLayout.EAST);
		}
		return x;
	}

	/** Only takes the marks off the screen. It never accepts a number or a change, so it isn't the main button. */
	static JComponent hide() {
		return DesignKit.button(t("Hide marks", "Ocultar marcas"));
	}

	/** The latest card points at the network; the line above the network has its Undo. */
	static JComponent show() {
		return DesignKit.link(t("Show", "Mostrar"));
	}

	/** What the Assistant is doing, or did, in this tab: a line above the canvas. */
	static JComponent strip(String text, JComponent... actions) {
		JPanel n = DesignKit.filled(new BorderLayout(), ownFill());
		JLabel l = DesignKit.body("<html>" + text + "</html>");
		l.setIcon(sparkIcon());
		l.setIconTextGap(8);
		List<JComponent> c = new ArrayList<>(List.of(l, DesignKit.push()));
		c.addAll(Arrays.asList(actions));
		n.add(DesignKit.row(8, c.toArray(new JComponent[0])));
		return DesignKit.pad(DesignKit.edge(n, 0, 0, 1, 0), 6, 12, 6, 10);
	}

	// ---- the panel ----

	static final String LOCAL = "qwen3.5:9b";

	/** Whether the panel names its model. The web's picture doesn't: where its model runs is still to be decided (#1076). */
	static boolean named = true;

	static final String GEMINI = "gemini-3.5-flash-lite";

	/** Whether the model runs at Google, so what it sees leaves the computer. */
	static boolean online;

	static JComponent icon(String name) {
		Icon i = SvgIcons.lucide(name);
		return new JLabel(i == null ? SvgIcons.unbbayes(name) : i); // UnBBayes has drawn a few of its own
	}

	/** @param foot what stands above the message box, or null; @param way how it changes the network */
	static JComponent assistant(JComponent talk, JComponent foot, String typed, boolean busy, String way) {
		JComponent head = DesignKit.row(8, new JLabel(sparkIcon()), DesignKit.section(t("Assistant", "Assistente")), DesignKit.push(), icon("square-pen"), DesignKit.text("⋯", Font.BOLD, 16f, DesignKit.p.mutedText()), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		JLabel model = DesignKit.caption(online ? GEMINI + " · Google" : LOCAL + t(" · on this computer", " · neste computador"));
		model.setIcon(DesignKit.chevron());
		model.setHorizontalTextPosition(SwingConstants.LEADING);
		JComponent top = named ? DesignKit.column(head, DesignKit.gap(3), model) : DesignKit.column(head);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.pad(DesignKit.edge(top, 0, 0, 1, 0), 10, 16, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pad(PlugInKit.north(talk), 14, 16, 8, 16));
		List<JComponent> low = new ArrayList<>();
		if (foot != null) {
			low.addAll(List.of(DesignKit.wide(foot), DesignKit.gap(8)));
		}
		low.addAll(List.of(DesignKit.wide(message(typed, busy)), DesignKit.gap(7), DesignKit.row(6, menuText(way), DesignKit.push())));
		x.add(DesignKit.pad(DesignKit.column(low.toArray(new JComponent[0])), 8, 14, 12, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 0, 1, 0, 0);
	}

	static JComponent assistant(JComponent talk) {
		return assistant(talk, null, null, false, atOnce());
	}

	static String atOnce() {
		return t("Changes my network at once", "Muda minha rede na hora");
	}

	static JLabel menuText(String s) {
		JLabel l = DesignKit.text(s, Font.PLAIN, 12f, DesignKit.p.text());
		l.setIcon(DesignKit.chevron());
		l.setHorizontalTextPosition(SwingConstants.LEADING);
		l.setIconTextGap(6);
		return l;
	}

	static JComponent message(String typed, boolean busy) {
		DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		b.setLayout(new BorderLayout());
		b.add(DesignKit.text(typed == null ? t("Ask, or say what to do…", "Pergunte ou diga o que fazer…") : typed, Font.PLAIN, 13f, typed == null ? DesignKit.p.mutedText() : DesignKit.p.text()));
		b.add(new JLabel(DesignKit.icon(28, 28, g -> {
			Color blue = DesignKit.p.isDarkPalette() ? new Color(0x2563EB) : DesignKit.p.accent();
			g.setColor(blue);
			g.fill(new Ellipse2D.Double(1, 1, 26, 26));
			g.setColor(Color.WHITE);
			if (busy) {
				g.fill(new RoundRectangle2D.Double(9.5, 9.5, 9, 9, 2, 2));
			} else {
				g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.draw(new Line2D.Double(14, 20, 14, 8.5));
				g.draw(new Line2D.Double(14, 8.5, 9.5, 13));
				g.draw(new Line2D.Double(14, 8.5, 18.5, 13));
			}
		})), BorderLayout.EAST);
		return DesignKit.pad(b, 7, 12, 7, 7);
	}

	static JComponent talk(JComponent... parts) {
		List<JComponent> c = new ArrayList<>();
		for (JComponent p : parts) {
			if (!c.isEmpty()) {
				c.add(DesignKit.gap(12));
			}
			c.add(p);
		}
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	static JComponent me(String s) {
		DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.p.selectionFill(), null, 9);
		b.setLayout(new BorderLayout());
		int one = DesignKit.width(DesignKit.font(Font.PLAIN, 12.5f), s);
		b.add(one < 230 ? DesignKit.text(s, Font.PLAIN, 12.5f, DesignKit.p.text()) : PlugInKit.say(s, 236));
		DesignKit.pad(b, 7, 11, 7, 11);
		b.setMaximumSize(b.getPreferredSize());
		return DesignKit.row(0, DesignKit.push(), b);
	}

	static JComponent it(String html) {
		return PlugInKit.say(html, IN - 6);
	}

	/** One thing it did: what, in words, with what takes it back. */
	static JComponent card(String title, JComponent action, JComponent... rows) {
		DesignKit.Rounded b = new DesignKit.Rounded(ownFill(), own(), 9);
		b.setLayout(new BorderLayout());
		JLabel l = DesignKit.strong(title);
		l.setIcon(sparkIcon());
		l.setIconTextGap(6);
		List<JComponent> c = new ArrayList<>(List.of(action == null ? DesignKit.row(0, l, DesignKit.push()) : DesignKit.row(6, l, DesignKit.push(), action)));
		for (JComponent r : rows) {
			c.add(DesignKit.gap(5));
			c.add(r);
		}
		b.add(DesignKit.column(c.toArray(new JComponent[0])));
		return DesignKit.wide(DesignKit.pad(b, 9, 11, 10, 11));
	}

	static JComponent line(String sign, String s, String right) {
		JLabel k = DesignKit.text(sign, Font.BOLD, 12.5f, own());
		k = DesignKit.fixed(k, 14);
		JLabel l = DesignKit.text("<html>" + s + "</html>", Font.PLAIN, 12.5f, DesignKit.p.text());
		return right == null ? DesignKit.row(4, k, l, DesignKit.push()) : DesignKit.row(4, k, l, DesignKit.push(), DesignKit.text(right, Font.PLAIN, 12.5f, DesignKit.p.text()));
	}

	static JComponent undo() {
		return DesignKit.link(t("Undo", "Desfazer"));
	}

	/** A thing to press that is a whole sentence. */
	static JComponent offer(String title, String line) {
		DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		b.setLayout(new BorderLayout());
		b.add(DesignKit.column(DesignKit.strong(title), DesignKit.gap(2), PlugInKit.quiet(line, IN - 44)));
		return DesignKit.wide(DesignKit.pad(b, 9, 12, 10, 12));
	}

	// ---- the canvas ----

	/** Marks what the Assistant changed, and draws what it proposes with dashes. */
	static class Net extends PlugInKit.Graph {
		final Set<String> marks = new HashSet<>(), ghosts = new HashSet<>(), wrong = new HashSet<>();

		Net(List<PlugInKit.Node> nodes, List<PlugInKit.Arc> arcs) {
			super(nodes, arcs);
			cardW = 152;
		}

		/** Cards as narrow as their words allow, so three stand side by side in both languages. */
		@Override
		Rectangle2D box(PlugInKit.Node n) {
			Rectangle2D r = super.box(n);
			if (n.rows == null || n.rows[0][0].equals(on()) || CLINIC_IDS.contains(n.id)) {
				return r;
			}
			double w = Math.max(150, DesignKit.width(DesignKit.font(Font.BOLD, 12.5f), n.label) + (n.seen >= 0 ? 48 : 30));
			return new Rectangle2D.Double(Math.max(12, Math.min(getWidth() - w - 12, getWidth() * n.x - w / 2)), r.getY(), w, r.getHeight());
		}

		Net wrong(String... ids) {
			wrong.addAll(List.of(ids));
			return this;
		}

		Net mark(String... ids) {
			marks.addAll(List.of(ids));
			return this;
		}

		Net ghost(String... ids) {
			ghosts.addAll(List.of(ids));
			return this;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = DesignKit.aa(g0);
			for (PlugInKit.Node n : nodes) {
				if (marks.contains(n.id) || ghosts.contains(n.id)) {
					sign(g, box(n), ghosts.contains(n.id));
				}
				if (wrong.contains(n.id)) {
					Rectangle2D r = box(n);
					g.setColor(DesignKit.p.warning());
					g.fill(new Ellipse2D.Double(r.getX() - 8, r.getY() - 8, 18, 18));
					CoreMockups.centre(g, "!", DesignKit.font(Font.BOLD, 13f), DesignKit.panel(), r.getX() + 1, r.getY() + 5.5);
				}
			}
			g.dispose();
		}
	}

	static void sign(Graphics2D g, Rectangle2D r, boolean ghost) {
		g.setColor(own());
		g.setStroke(ghost ? new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] { 6f, 4f }, 0f) : new BasicStroke(1.8f));
		g.draw(new RoundRectangle2D.Double(r.getX() - 5, r.getY() - 5, r.getWidth() + 10, r.getHeight() + 10, 22, 22));
		badge(g, r.getX() - 1, r.getY() - 1);
	}

	/** The longest Portuguese names stand side by side without touching. */
	static double at(CoreMockups.N n) {
		return switch (n.id()) {
		case "T" -> .155;
		case "L" -> .5;
		case "B" -> .85;
		default -> .06 + n.x() * .87;
		};
	}

	/** asia.net with pills, as in Model. */
	static List<PlugInKit.Node> asiaModel(String sel) {
		List<PlugInKit.Node> l = new ArrayList<>();
		for (CoreMockups.N n : CoreMockups.ASIA) {
			PlugInKit.Node k = new PlugInKit.Node(n.id(), n.label(), CH, at(n), .11 + n.y() * .235).sub(CoreMockups.yes() + " · " + CoreMockups.no());
			l.add(n.id().equals(sel) ? k.sel() : k);
		}
		return l;
	}

	static List<PlugInKit.Arc> asiaArcs(String... on) {
		List<PlugInKit.Arc> l = new ArrayList<>();
		for (String s : CoreMockups.ARCS) {
			l.add(new PlugInKit.Arc(s.substring(0, 1), s.substring(1), PlugInKit.Look.PLAIN, null, List.of(on).contains(s)));
		}
		return l;
	}

	static List<PlugInKit.Node> asiaBeliefs(List<CoreMockups.N> now, String sel) {
		List<PlugInKit.Node> l = new ArrayList<>();
		for (CoreMockups.N n : now) {
			PlugInKit.Node k = new PlugInKit.Node(n.id(), n.label(), CH, at(n), .1 + n.y() * .245).rows(new Object[] { CoreMockups.yes(), n.now() }, new Object[] { CoreMockups.no(), 1 - n.now() });
			k = n.seen() ? k.seen(0) : k;
			l.add(n.id().equals(sel) ? k.sel() : k);
		}
		return l;
	}

	// ---- the wet-grass network of today's pictures ----

	static String rain() {
		return t("Rain", "Chuva");
	}

	static String sprinkler() {
		return t("Sprinkler", "Irrigador");
	}

	static String wet() {
		return t("Wet grass", "Grama molhada");
	}

	static String on() {
		return t("on", "ligado");
	}

	static String off() {
		return t("off", "desligado");
	}

	static List<PlugInKit.Node> grass(boolean beliefs, String sel) {
		String y = CoreMockups.yes(), n = CoreMockups.no();
		PlugInKit.Node r = new PlugInKit.Node("R", rain(), CH, .3, .27), s = new PlugInKit.Node("S", sprinkler(), CH, .72, .27), w = new PlugInKit.Node("W", wet(), CH, .51, .66);
		if (beliefs) {
			r.rows(new Object[] { y, .2 }, new Object[] { n, .8 });
			s.rows(new Object[] { on(), .3 }, new Object[] { off(), .7 });
			w.rows(new Object[] { y, .40540004 }, new Object[] { n, .5946 });
		} else {
			r.sub(y + " · " + n);
			s.sub(on() + " · " + off());
			w.sub(y + " · " + n);
		}
		List<PlugInKit.Node> l = List.of(r, s, w);
		l.stream().filter(k -> k.id.equals(sel)).forEach(PlugInKit.Node::sel);
		return l;
	}

	static final PlugInKit.Arc RW = new PlugInKit.Arc("R", "W"), SW = new PlugInKit.Arc("S", "W");

	static JComponent grassSide(String sel, boolean beliefs, String... more) {
		List<JComponent> c = new ArrayList<>();
		if (beliefs) {
			c.addAll(List.of(DesignKit.section(t("Evidence", "Evidências")), DesignKit.gap(8), PlugInKit.quiet(t("None yet. Click a state on the network to observe it.", "Nenhuma ainda. Clique em um estado na rede para observá-lo."), 220), DesignKit.gap(18)));
		}
		c.addAll(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		String[][] q = { { "R", rain(), CoreMockups.no() + "  " + DesignKit.percent(.8) }, { "S", sprinkler(), off() + "  " + DesignKit.percent(.7) }, { "W", wet(), CoreMockups.no() + "  " + DesignKit.percent(.5946) } };
		for (String[] r : q) {
			c.add(DesignKit.item(0, DesignKit.glyph(CH), r[1], beliefs ? r[2] : null, r[0].equals(sel)));
		}
		for (String m : more) {
			c.add(DesignKit.item(0, DesignKit.glyph(CH), m, null, false));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static JComponent nothing() {
		return CoreMockups.top(DesignKit.column(PlugInKit.quiet(t("Click a node to see its details here.", "Clique em um nó para ver os detalhes dele aqui."), 236)));
	}

	static JComponent modelPart(JComponent canvas, JComponent table) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		x.add(canvas);
		if (table != null) {
			x.add(table, BorderLayout.SOUTH);
		}
		return x;
	}

	static JComponent nodePanel(String name, String[] states, String[] parents, String tableLine) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(name, ""), DesignKit.gap(18), CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6)));
		List<JComponent> chips = new ArrayList<>();
		for (String s : states) {
			chips.add(DesignKit.chip(s));
		}
		chips.add(DesignKit.push());
		c.addAll(List.of(DesignKit.row(6, chips.toArray(new JComponent[0])), DesignKit.gap(18), CoreMockups.head(t("Depends on", "Depende de"), null), DesignKit.gap(4)));
		if (parents.length == 0) {
			c.add(DesignKit.caption(t("No other node", "Nenhum outro nó")));
		}
		for (String s : parents) {
			c.add(DesignKit.item(-8, DesignKit.glyph(CH), s, null, false));
		}
		c.addAll(List.of(DesignKit.gap(16), CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4), DesignKit.caption(tableLine)));
		return CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), c.toArray(new JComponent[0]));
	}

	// ---- a table with what the Assistant filled in ----

	/** Parents as header rows, first parent first. A sign in the cell, not only a colour, says where a number comes from. */
	static class Table extends JComponent {
		final String[][] head;
		final String[] states;
		final double[] yes;
		final Set<Integer> mine;
		final double name = 128;
		String sign = "≈";
		int[] cases;

		Table(String[][] head, String[] states, double[] yes, Integer... mine) {
			this.head = head;
			this.states = states;
			this.yes = yes;
			this.mine = Set.of(mine);
			fit();
		}

		Table sign(String s) {
			sign = s;
			return this;
		}

		Table cases(int... n) {
			cases = n;
			fit();
			return this;
		}

		void fit() {
			setPreferredSize(new Dimension(100, (head.length + 3 + (cases == null ? 0 : 1)) * 27 + 2));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			int n = yes.length, h = head.length, rows = h + 3 + (cases == null ? 0 : 1);
			double x0 = 14, cw = (getWidth() - 28 - name) / n, rh = 27, w = name + n * cw;
			g.setColor(DesignKit.p.tableHeader());
			g.fill(new Rectangle2D.Double(x0, 0, w, h * rh));
			g.fill(new Rectangle2D.Double(x0, 0, name, rows * rh));
			g.setColor(ownFill());
			for (int c : mine) {
				g.fill(new Rectangle2D.Double(x0 + name + c * cw, h * rh, cw, 2 * rh));
			}
			for (int r = 0; r < rows; r++) {
				boolean low = r >= h + 2;
				g.setFont(DesignKit.font(low ? Font.PLAIN : Font.BOLD, 13f));
				g.setColor(low ? DesignKit.p.mutedText() : DesignKit.p.text());
				g.drawString(r < h ? head[r][0] : r < h + 2 ? states[r - h] : r == h + 2 ? "Total" : t("Cases in the data", "Casos nos dados"), (float) x0 + 12, (float) (r * rh + 18));
				int span = r < h ? n / (1 << (r + 1)) : 1;
				for (int c = 0; c < n; c += span) {
					String s = r < h ? head[r][1 + c / span % 2] : r == h + 2 ? "1" : r == h + 3 ? "" + cases[c] : (mine.contains(c) ? sign + " " : "") + num(r == h ? yes[c] : 1 - yes[c]);
					CoreMockups.centre(g, s, DesignKit.font(r == h + 3 && cases[c] < 10 ? Font.BOLD : Font.PLAIN, 13f), low && !(r == h + 3 && cases[c] < 10) ? DesignKit.p.mutedText() : DesignKit.p.text(), x0 + name + c * cw + span * cw / 2, r * rh + 18);
				}
			}
			g.setStroke(new BasicStroke(1f));
			g.setColor(DesignKit.p.nodeBorder());
			for (int r = 0; r <= rows; r++) {
				g.draw(new Line2D.Double(x0, r * rh + .5, x0 + w, r * rh + .5));
			}
			g.draw(new Line2D.Double(x0, 0, x0, rows * rh));
			for (int c = 0; c <= n; c++) {
				int from = h;
				for (int r = h - 1; r >= 0; r--) {
					if (c % (n / (1 << (r + 1))) == 0) {
						from = r;
					}
				}
				g.draw(new Line2D.Double(x0 + name + c * cw, from * rh, x0 + name + c * cw, rows * rh));
			}
		}

		static String num(double d) {
			String s = String.format(Locale.US, "%.4f", d).replaceAll("0+$", "").replaceAll("\\.$", "");
			return DesignKit.pt ? s.replace('.', ',') : s;
		}
	}

	static JComponent tablePanel(String name, Table table, String who, JComponent... actions) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		JLabel l = DesignKit.text(who, Font.PLAIN, 12.5f, DesignKit.p.text());
		l.setIcon(sparkIcon());
		l.setIconTextGap(6);
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Table of ", "Tabela de ") + name), l, DesignKit.push()));
		c.addAll(List.of(actions));
		c.addAll(List.of(DesignKit.menu(t("Fill", "Preencher")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())));
		x.add(DesignKit.pad(DesignKit.row(10, c.toArray(new JComponent[0])), 9, 14, 9, 14), BorderLayout.NORTH);
		x.add(table);
		x.add(DesignKit.gap(12), BorderLayout.SOUTH);
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	// ---- the screens ----

	static JComponent open() {
		JComponent talk = talk(DesignKit.section(t("What shall we do in asia.net?", "O que vamos fazer em asia.net?")),
				PlugInKit.quiet(t("I work in your network, where you can watch, and you can undo each change. UnBBayes calculates the results. When I choose a number for a table, I mark it ≈.", "Eu trabalho na sua rede, você acompanha e pode desfazer cada mudança. O UnBBayes calcula os resultados. Quando eu escolho um número para uma tabela, marco com ≈."), IN - 6),
				offer(t("Show me what evidence changes", "Mostre o que uma evidência muda"), t("I observe something and we watch the beliefs move", "Eu observo algo e vemos as crenças mudarem")),
				offer(t("Check this network and fix it", "Confira esta rede e corrija"), t("Empty tables, missing arcs, states without names", "Tabelas vazias, arcos que faltam, estados sem nome")),
				offer(t("Build a new network with me", "Monte uma rede nova comigo"), t("It opens in its own tab. asia.net stays as it is", "Ela abre em outra aba. A asia.net fica como está")),
				offer(t("Learn a network from my data", "Aprenda uma rede com meus dados"), t("From a file with one case per line", "De um arquivo com um caso por linha")),
				DesignKit.row(0, DesignKit.link(t("Take a lesson…", "Fazer uma lição…")), DesignKit.push()));
		return window(false, new String[] { t("Start", "Início"), "asia.net" }, 1, page(0, CoreMockups.nodesSide("D"), null, modelPart(new Net(asiaModel("D"), asiaArcs("ED", "BD")), null), CoreMockups.nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), assistant(talk));
	}

	static String[] grassTabs(boolean saved) {
		return new String[] { t("Start", "Início"), "asia.net", t("Wet grass", "Grama molhada") + (saved ? "" : " •") };
	}

	static JComponent ask() {
		return me(t("Build me a network for why the grass is wet: rain or the sprinkler.", "Monte uma rede sobre por que a grama está molhada: chuva ou irrigador."));
	}

	static JComponent step(int state, String s) {
		JLabel l = DesignKit.text(s, state == 1 ? Font.BOLD : Font.PLAIN, 12.5f, state == 2 ? DesignKit.p.mutedText() : DesignKit.p.text());
		l.setIcon(DesignKit.icon(16, 16, g -> {
			g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (state == 0) {
				g.setColor(own());
				Path2D p = new Path2D.Double();
				p.moveTo(3, 8.5);
				p.lineTo(6.5, 12);
				p.lineTo(13, 4.5);
				g.draw(p);
			} else {
				g.setColor(state == 1 ? own() : DesignKit.outline());
				g.draw(new Ellipse2D.Double(3, 3, 10, 10));
				if (state == 1) {
					g.fill(new Ellipse2D.Double(5.5, 5.5, 5, 5));
				}
			}
		}));
		l.setIconTextGap(7);
		return DesignKit.row(0, l, DesignKit.push());
	}

	static JComponent working() {
		JComponent talk = talk(ask(), it(t("Both rain and the sprinkler can wet the grass, so each gets an arc to it.", "Tanto a chuva quanto o irrigador podem molhar a grama, então cada um tem um arco até ela.")),
				card(t("Building in your window", "Montando na sua janela"), null, step(0, t("3 nodes", "3 nós")), step(1, t("2 arcs", "2 arcos")), step(2, t("3 tables", "3 tabelas")), step(2, t("See beliefs", "Ver crenças"))));
		Net net = new Net(grass(false, null), List.of(new PlugInKit.Arc("R", "W", PlugInKit.Look.ADDED, null, false), new PlugInKit.Arc("S", "W", PlugInKit.Look.ADDED, null, false))).mark("R", "S", "W");
		return window(true, grassTabs(false), 2, page(0, grassSide(null, false), strip(t("<b>Adding the arcs</b> · part 2 of 4", "<b>Criando os arcos</b> · parte 2 de 4"), DesignKit.caption("Esc"), DesignKit.button(t("Stop", "Parar"))), modelPart(net, null), null),
				t("3 nodes · 2 arcs", "3 nós · 2 arcos"), assistant(talk, null, t("You can already write your next message", "Você já pode escrever a próxima mensagem"), false, atOnce()));
	}

	static JComponent built() {
		JComponent talk = talk(ask(),
				card(t("Built in your window", "Montada na sua janela"), show(), line("+", t("3 nodes and 2 arcs", "3 nós e 2 arcos"), null), line("+", t("3 tables", "3 tabelas"), null)),
				chosen(),
				it(t("With my example numbers, the grass is wet <b>40.5%</b> of the time.", "Com os meus números de exemplo, a grama está molhada <b>40,5%</b> das vezes.")),
				it(t("<b>Try it:</b> on the network, click <b>yes</b> in Wet grass and watch Rain and Sprinkler change.", "<b>Experimente:</b> na rede, clique em <b>sim</b> em Grama molhada e veja Chuva e Irrigador mudarem.")));
		Net net = new Net(grass(true, null), List.of(RW, SW)).mark("R", "S", "W");
		return window(true, grassTabs(false), 2, page(1, grassSide(null, true), strip(t("<b>8 changes</b> by the Assistant", "<b>8 mudanças</b> do Assistente"), DesignKit.button(t("Look at each", "Ver uma a uma")), DesignKit.button(t("Undo all", "Desfazer tudo")), hide()), net, null),
				t("Junction tree · updated in 0.01 s", "Árvore de junção · atualizado em 0,01 s"), assistant(talk));
	}

	static JComponent chosen() {
		String y = CoreMockups.yes();
		return card(t("I chose these example numbers", "Escolhi estes números de exemplo"), null, line("≈", rain() + " = " + y, "20%"), line("≈", sprinkler() + " = " + on(), "30%"), line("≈", t("Wet, with both", "Molhada, com os dois"), "99%"), line("≈", t("Wet, only rain", "Molhada, só chuva"), "90%"), line("≈", t("Wet, only the sprinkler", "Molhada, só irrigador"), "80%"), line("≈", t("Wet, with neither", "Molhada, sem nenhum"), "5%"), DesignKit.gap(2),
				DesignKit.row(10, DesignKit.button(t("Use these numbers", "Usar estes números")), DesignKit.link(t("Review them", "Revisar")), DesignKit.push()));
	}

	static JComponent changes() {
		JComponent talk = talk(ask(), card(t("8 changes", "8 mudanças"), null, row("+", t("Node ", "Nó ") + rain(), false), row("+", t("Node ", "Nó ") + sprinkler(), false), row("+", t("Node ", "Nó ") + wet(), false), row("+", t("Arc ", "Arco ") + rain() + " → " + wet(), false), row("+", t("Arc ", "Arco ") + sprinkler() + " → " + wet(), false), row("≈", t("Table of ", "Tabela de ") + rain(), false),
				row("≈", t("Table of ", "Tabela de ") + sprinkler(), false), row("≈", t("Table of ", "Tabela de ") + wet(), true)),
				it(t("<b>≈</b> means that I chose the number. It stays, in the table and in the details, until you type your own or click <b>Use these numbers</b>.", "<b>≈</b> quer dizer que eu escolhi o número. Ele fica, na tabela e nos detalhes, até você digitar o seu ou clicar em <b>Usar estes números</b>.")));
		Net net = new Net(grass(false, "W"), List.of(new PlugInKit.Arc("R", "W", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("S", "W", PlugInKit.Look.PLAIN, null, true))).mark("W");
		String y = CoreMockups.yes(), n = CoreMockups.no();
		Table tab = new Table(new String[][] { { rain(), y, n }, { sprinkler(), on(), off() } }, new String[] { y, n }, new double[] { .99, .9, .8, .05 }, 0, 1, 2, 3);
		return window(true, grassTabs(false), 2, page(0, grassSide("W", false), strip(t("<b>Change 8 of 8:</b> table of Wet grass", "<b>Mudança 8 de 8:</b> tabela de Grama molhada"), DesignKit.button("‹"), DesignKit.button("›"), DesignKit.button(t("Undo this one", "Desfazer esta")), hide()), modelPart(net, tablePanel(wet(), tab, t("≈ chosen by the Assistant", "≈ escolhidos pelo Assistente"))),
				nodePanel(wet(), new String[] { y, n }, new String[] { rain(), sprinkler() }, t("≈ 4 numbers chosen by the Assistant", "≈ 4 números escolhidos pelo Assistente"))), t("3 nodes · 2 arcs", "3 nós · 2 arcos"), assistant(talk));
	}

	static JComponent row(String sign, String s, boolean on) {
		DesignKit.Rounded b = new DesignKit.Rounded(on ? DesignKit.panel() : null, on ? own() : null, 6);
		b.setLayout(new BorderLayout());
		b.add(line(sign, on ? "<b>" + s + "</b>" : s, null));
		return DesignKit.wide(DesignKit.pad(b, 3, 6, 3, 6));
	}

	static JComponent table() {
		String fever = t("Fever", "Febre"), cold = t("Cold", "Resfriado"), flu = t("Flu", "Gripe"), mal = t("Malaria", "Malária"), y = CoreMockups.yes(), n = CoreMockups.no(), s = y + " · " + n;
		JComponent talk = talk(me(t("Help me fill in the table of Fever.", "Me ajude a preencher a tabela de Febre.")),
				it(t("Three causes make 8 cases. If each cause acts on its own, four numbers are enough. Out of 100 people with only that cause, how many have a fever?", "Três causas dão 8 casos. Se cada causa age sozinha, quatro números bastam. De 100 pessoas só com aquela causa, quantas têm febre?")),
				me(t("Only a cold 40, only flu 80, only malaria 90. With none, 5.", "Só resfriado 40, só gripe 80, só malária 90. Sem nenhuma, 5.")),
				card(t("Filled in Fever", "Preenchi Febre"), show(), line("✓", t("From your 4 numbers, by noisy-OR", "Com seus 4 números, por noisy-OR"), null), line("+", t("The other 4 cases are calculated", "Os outros 4 casos são calculados"), null)),
				it(t("With flu and malaria together, <b>97.9%</b> have a fever. Does that sound right?", "Com gripe e malária juntas, <b>97,9%</b> têm febre. Faz sentido para você?")));
		Net net = new Net(List.of(new PlugInKit.Node("M", mal, CH, .2, .2).sub(s), new PlugInKit.Node("G", flu, CH, .5, .2).sub(s), new PlugInKit.Node("C", cold, CH, .8, .2).sub(s), new PlugInKit.Node("F", fever, CH, .5, .74).sub(s).sel()),
				List.of(new PlugInKit.Arc("M", "F", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("G", "F", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("C", "F", PlugInKit.Look.PLAIN, null, true))).mark("F");
		Table tab = new Table(new String[][] { { mal, y, n }, { flu, y, n }, { cold, y, n } }, new String[] { y, n }, new double[] { .9867, .9789, .9368, .9, .8737, .8, .4, .05 }, 0, 1, 2, 4).sign("=");
		List<JComponent> side = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (String k : new String[] { cold, flu, mal, fever }) {
			side.add(DesignKit.item(0, DesignKit.glyph(CH), k, null, k.equals(fever)));
		}
		return window(true, new String[] { t("Start", "Início"), t("Fever", "Febre") + " •" }, 1, page(0, CoreMockups.top(DesignKit.column(side.toArray(new JComponent[0]))), strip(t("The Assistant filled in <b>the table of Fever</b>", "O Assistente preencheu <b>a tabela de Febre</b>"), DesignKit.button(t("Undo", "Desfazer")), hide()),
				modelPart(net, tablePanel(fever, tab, t("= calculated from your 4 numbers", "= calculados com seus 4 números"))), nodePanel(fever, new String[] { y, n }, new String[] { mal, flu, cold }, t("2 states × 8 cases, all add up to 1", "2 estados × 8 casos, todos somam 1"))), t("4 nodes · 3 arcs", "4 nós · 3 arcos"), assistant(talk));
	}

	static CoreMockups.N of(List<CoreMockups.N> l, String id) {
		return l.stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
	}

	static JComponent believed(List<CoreMockups.N> now, String id, String sentence) {
		CoreMockups.N n = of(now, id);
		return CoreMockups.inspector(n.label(), DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), DesignKit.gap(8), new CoreMockups.Change(n), DesignKit.gap(8), PlugInKit.say(sentence, 246), DesignKit.gap(22),
				DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), DesignKit.gap(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is ", "É ") + CoreMockups.yes(), false), CoreMockups.radio(t("It is ", "É ") + CoreMockups.no(), false), CoreMockups.radio(t("Uncertain evidence…", "Evidência incerta…"), false));
	}

	static JComponent evidence() {
		List<CoreMockups.N> now = CoreStatesMockups.asia("X", "yes");
		CoreMockups.N l = of(now, "L"), k = of(now, "T");
		String a = DesignKit.percent(l.prior()), b = DesignKit.percent(l.now());
		JComponent talk = talk(me(t("If the X-ray is abnormal, how likely is lung cancer? Show me.", "Se o raio X for anormal, qual a chance de câncer de pulmão? Me mostre.")),
				card(t("Set in your window", "Definido na sua janela"), show(), line("✓", CoreMockups.node("X").label() + " = <b>" + CoreMockups.yes() + "</b>", null)),
				it(t("Lung cancer goes from " + a + " to <b>" + b + "</b>. Tuberculosis goes up too, from " + DesignKit.percent(k.prior()) + " to " + DesignKit.percent(k.now()) + ", because it also shows on an X-ray.", "Câncer de pulmão vai de " + a + " para <b>" + b + "</b>. Tuberculose também sobe, de " + DesignKit.percent(k.prior()) + " para " + DesignKit.percent(k.now()) + ", porque ela também aparece no raio X.")),
				DesignKit.row(8, DesignKit.button(t("Why did it go up?", "Por que subiu?")), DesignKit.push()));
		Net net = new Net(asiaBeliefs(now, null), asiaArcs()).mark("X");
		return window(true, new String[] { t("Start", "Início"), "asia.net" }, 1, page(1, CoreStatesMockups.side(now, null), strip(t("The Assistant set <b>Positive X-ray? = yes</b>", "O Assistente definiu <b>Raio X positivo? = sim</b>"), DesignKit.button(t("Undo", "Desfazer")), hide()), net,
				believed(now, "L", t("This observation raised <b>yes</b> from " + a + " to " + b + ".", "Esta observação aumentou <b>sim</b> de " + a + " para " + b + "."))), t("1 observation · junction tree", "1 observação · árvore de junção"), assistant(talk));
	}

	/** The way an observation takes: numbered steps on thick arcs, and the rest of the network pale. */
	static Net path(List<CoreMockups.N> now) {
		List<PlugInKit.Node> n = asiaBeliefs(now, null);
		n.stream().filter(k -> !Set.of("X", "E", "L").contains(k.id)).forEach(PlugInKit.Node::faint);
		List<PlugInKit.Arc> a = new ArrayList<>();
		for (PlugInKit.Arc x : asiaArcs("EX", "LE")) {
			a.add(x.sel() ? new PlugInKit.Arc(x.from(), x.to(), PlugInKit.Look.PLAIN, x.to().equals("X") ? "1" : "2", true) : x);
		}
		return new Net(n, a);
	}

	static JComponent why() {
		List<CoreMockups.N> now = CoreStatesMockups.asia("X", "yes", "D", "yes"), noX = CoreStatesMockups.asia("D", "yes"), noD = CoreStatesMockups.asia("X", "yes");
		String both = DesignKit.percent(of(now, "L").now()), x = DesignKit.percent(of(noX, "L").now()), d = DesignKit.percent(of(noD, "L").now()), prior = DesignKit.percent(CoreMockups.node("L").prior());
		JComponent talk = talk(me(t("Why did lung cancer go up so much?", "Por que o câncer de pulmão subiu tanto?")), it(t("Mostly because of the <b>X-ray</b>. Lung cancer is <b>" + both + "</b> now. Without one of the observations it would be:", "Principalmente por causa do <b>raio X</b>. Câncer de pulmão está em <b>" + both + "</b> agora. Sem uma das observações, seria:")),
				card(t("What each observation does", "O que cada observação faz"), null, line("", t("Without Positive X-ray?", "Sem Raio X positivo?"), x), line("", t("Without Dyspnoea?", "Sem Dispneia?"), d), line("", t("With nothing observed", "Sem nada observado"), prior)),
				it(t("An abnormal X-ray points to <i>Tuberculosis or cancer</i>, and through it to lung cancer. Follow <b>1</b> and <b>2</b> on your network.", "Um raio X anormal aponta para <i>Tuberculose ou câncer</i> e, por ele, para câncer de pulmão. Siga <b>1</b> e <b>2</b> na sua rede.")),
				DesignKit.caption(t("Nothing in your network changed.", "Nada mudou na sua rede.")));
		return window(true, new String[] { t("Start", "Início"), "asia.net" }, 1, page(1, CoreStatesMockups.side(now, null), strip(t("<b>How the X-ray reaches lung cancer:</b> steps 1 and 2", "<b>Como o raio X chega ao câncer:</b> passos 1 e 2"), DesignKit.button(t("Hide", "Ocultar"))), path(now),
				believed(now, "L", t("The 2 observations raised <b>yes</b> from " + prior + " to " + both + ".", "As 2 observações aumentaram <b>sim</b> de " + prior + " para " + both + "."))), t("Dyspnoea? observed as yes · junction tree", "Dispneia? observada como sim · árvore de junção"), assistant(talk));
	}

	static JComponent askFirst() {
		String fever = t("Fever", "Febre"), b = CoreMockups.node("B").label();
		List<PlugInKit.Node> nodes = new ArrayList<>(asiaModel("B"));
		nodes.add(new PlugInKit.Node("F", fever, CH, .9, .815).sub(CoreMockups.yes() + " · " + CoreMockups.no()));
		List<PlugInKit.Arc> arcs = new ArrayList<>(asiaArcs());
		arcs.add(new PlugInKit.Arc("B", "F", PlugInKit.Look.DASHED, "+", true));
		JComponent talk = talk(me(t("Add a fever symptom caused by bronchitis.", "Acrescente o sintoma febre, causado por bronquite.")),
				it(t("I would add one node and one arc. They are drawn with dashes on your network. Nothing has changed yet.", "Eu acrescentaria um nó e um arco. Eles estão tracejados na sua rede. Nada mudou ainda.")),
				card(t("Shall I do this?", "Posso fazer isto?"), null, tick("+", t("Node ", "Nó ") + fever), tick("+", t("Arc ", "Arco ") + b + " → " + fever), DesignKit.gap(3), DesignKit.row(8, DesignKit.primary(t("Do it", "Fazer")), DesignKit.button(t("Don't", "Não fazer")), DesignKit.push())),
				PlugInKit.quiet(t("Or tell me what to do differently. Then I need two numbers for its table: how often there is a fever with and without bronchitis.", "Ou me diga o que fazer diferente. Depois preciso de dois números para a tabela: com que frequência há febre com e sem bronquite."), IN - 6));
		return window(false, new String[] { t("Start", "Início"), "asia.net" }, 1, page(0, CoreMockups.nodesSide("B"), strip(t("<b>Not done yet:</b> 1 node and 1 arc", "<b>Ainda não feito:</b> 1 nó e 1 arco"), DesignKit.button(t("Show", "Mostrar"))), modelPart(new Net(nodes, arcs).ghost("F"), null),
				nodePanel(b, new String[] { CoreMockups.yes(), CoreMockups.no() }, new String[] { CoreMockups.node("S").label() }, t("2 states × 2 cases, all add up to 1", "2 estados × 2 casos, todos somam 1"))), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), assistant(talk, null, null, false, t("Asks me before it changes anything", "Pergunta antes de mudar algo")));
	}

	static JComponent tick(String sign, String s) {
		JCheckBox b = new JCheckBox("<html>" + s + "</html>", true);
		b.setOpaque(false);
		b.setFont(DesignKit.font(Font.PLAIN, 12.5f));
		return DesignKit.row(0, b, DesignKit.push());
	}

	// ---- checking, set-up, lessons and what can go wrong ----

	static JComponent problem(String title, String line, JComponent... actions) {
		DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		b.setLayout(new BorderLayout());
		JLabel l = DesignKit.strong(title);
		l.setIcon(DesignKit.icon(16, 16, g -> {
			g.setColor(DesignKit.p.warning());
			g.fill(new Ellipse2D.Double(1, 1, 14, 14));
			CoreMockups.centre(g, "!", DesignKit.font(Font.BOLD, 11f), DesignKit.panel(), 8, 12);
		}));
		l.setIconTextGap(6);
		List<JComponent> a = new ArrayList<>(List.of(actions));
		a.add(DesignKit.push());
		b.add(DesignKit.column(DesignKit.row(0, l, DesignKit.push()), DesignKit.gap(3), PlugInKit.say(line, IN - 40), DesignKit.gap(6), DesignKit.row(14, a.toArray(new JComponent[0]))));
		return DesignKit.wide(DesignKit.pad(b, 8, 11, 9, 11));
	}

	static JComponent check() {
		String fever = t("Fever", "Febre"), cold = t("Cold", "Resfriado"), flu = t("Flu", "Gripe"), mal = t("Malaria", "Malária"), head = t("Headache", "Dor de cabeça"), y = CoreMockups.yes(), n = CoreMockups.no(), s = y + " · " + n;
		JComponent talk = talk(me(t("Check my network and fix it.", "Confira minha rede e corrija.")), it(t("<b>4 things to fix.</b> The network can be calculated, but it doesn't say what you mean yet.", "<b>4 coisas para corrigir.</b> A rede pode ser calculada, mas ainda não diz o que você quer.")),
				problem(fever, t("Its table was never filled in, so malaria and flu change nothing.", "A tabela nunca foi preenchida, então malária e gripe não mudam nada."), DesignKit.link(t("Ask me for the numbers", "Perguntar os números"))),
				problem(head, t("Its states are <i>State0</i> and <i>State1</i>, and it has no arcs.", "Os estados são <i>State0</i> e <i>State1</i>, e ela não tem arcos."), DesignKit.link(t("Name them yes and no", "Chamar de sim e não")), DesignKit.link(t("Add an arc from ", "Criar arco de ") + fever)),
				problem(cold, t("It has no arcs, so it says nothing about the rest.", "Não tem arcos, então não diz nada sobre o resto."), DesignKit.link(t("Add an arc to ", "Criar arco até ") + fever)),
				card(t("Shall I fix these 4?", "Posso corrigir as 4?"), null, PlugInKit.say(t("I will ask you for the numbers. I remove nothing.", "Vou perguntar os números. Não removo nada."), IN - 28), DesignKit.gap(2), DesignKit.row(8, DesignKit.primary(t("Fix them", "Corrigir")), DesignKit.button(t("One at a time", "Uma a uma")), DesignKit.push())));
		Net net = new Net(List.of(new PlugInKit.Node("M", mal, CH, .3, .22).sub(s), new PlugInKit.Node("G", flu, CH, .62, .22).sub(s), new PlugInKit.Node("F", fever, CH, .46, .62).sub(s).sel(), new PlugInKit.Node("C", cold, CH, .87, .4).sub(s), new PlugInKit.Node("H", head, CH, .14, .62).sub("State0 · State1")),
				List.of(new PlugInKit.Arc("M", "F", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("G", "F", PlugInKit.Look.PLAIN, null, true))).wrong("F", "C", "H");
		List<JComponent> side = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (String k : new String[] { cold, flu, mal, fever, head }) {
			side.add(DesignKit.item(0, DesignKit.glyph(CH), k, k.equals(flu) || k.equals(mal) ? null : "!", k.equals(fever)));
		}
		return window(false, new String[] { t("Start", "Início"), t("Fever", "Febre") }, 1, page(0, CoreMockups.top(DesignKit.column(side.toArray(new JComponent[0]))), strip(t("<b>4 things to fix</b>, in 3 nodes", "<b>4 coisas para corrigir</b>, em 3 nós"), DesignKit.button("‹"), DesignKit.button("›"), DesignKit.button(t("Hide", "Ocultar"))), modelPart(net, null),
				nodePanel(fever, new String[] { y, n }, new String[] { mal, flu }, t("Not filled in: every case is 50% and 50%", "Não preenchida: todos os casos são 50% e 50%"))), t("5 nodes · 2 arcs", "5 nós · 2 arcos"), assistant(talk));
	}

	/** The set-up in the Assistant's place: the network stays in view, and the × works. */
	static JComponent column(String title, JComponent talk, JComponent... buttons) {
		JComponent head = DesignKit.row(8, new JLabel(sparkIcon()), DesignKit.section(title), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.pad(DesignKit.edge(DesignKit.column(head), 0, 0, 1, 0), 10, 16, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pad(PlugInKit.north(talk), 14, 16, 8, 16));
		List<JComponent> b = new ArrayList<>(List.of(DesignKit.push()));
		b.addAll(List.of(buttons));
		x.add(DesignKit.pad(DesignKit.row(8, b.toArray(new JComponent[0])), 8, 14, 14, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 0, 1, 0, 0);
	}

	static JComponent choice(boolean on, String title, String line, JComponent... more) {
		DesignKit.Rounded b = new DesignKit.Rounded(on ? DesignKit.p.selectionFill() : DesignKit.panel(), on ? DesignKit.p.accent() : DesignKit.outline(), 9);
		b.setLayout(new BorderLayout());
		JRadioButton k = new JRadioButton(title, on);
		k.setOpaque(false);
		k.setFont(DesignKit.font(Font.BOLD, 13f));
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, k, DesignKit.push()), DesignKit.gap(3), DesignKit.pad(DesignKit.row(0, PlugInKit.say(line, IN - 58), DesignKit.push()), 0, 22, 0, 0)));
		for (JComponent m : more) {
			c.add(DesignKit.gap(7));
			c.add(DesignKit.pad(DesignKit.row(0, m, DesignKit.push()), 0, 22, 0, 0));
		}
		b.add(DesignKit.column(c.toArray(new JComponent[0])));
		return DesignKit.wide(DesignKit.pad(b, 8, 9, 10, 9));
	}

	static JComponent behind(JComponent assistant) {
		return window(false, new String[] { t("Start", "Início"), "asia.net" }, 1, page(0, CoreMockups.nodesSide("D"), null, modelPart(new Net(asiaModel("D"), asiaArcs("ED", "BD")), null), CoreMockups.nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), assistant);
	}

	/** @param state 0 before the download, 1 without Ollama, 2 when the download stopped */
	static JComponent setup(int state) {
		JComponent progress = MebnLearningMockups.draw(236, 8, g -> {
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(0, 0, 236, 7, 7, 7));
			g.setColor(DesignKit.p.accent());
			g.fill(new RoundRectangle2D.Double(0, 0, 236 * .3, 7, 7, 7));
		});
		JComponent more = DesignKit.link(t("More: model, address, thinking", "Mais: modelo, endereço, raciocínio"));
		JComponent[] in = state == 0 ? new JComponent[] { PlugInKit.quiet(t("The model, qwen3.5:9b, is a download of about 7 GB. It uses 8 GB of memory, and much more in a long conversation.", "O modelo, qwen3.5:9b, é um download de uns 7 GB. Ele usa 8 GB de memória, e muito mais em uma conversa longa."), IN - 58), DesignKit.button(t("Download", "Baixar")), more }
				: state == 1 ? new JComponent[] { PlugInKit.say(t("<b>Ollama isn't on this computer yet.</b> It is a free program that runs the model.", "<b>O Ollama ainda não está neste computador.</b> É um programa grátis que roda o modelo."), IN - 58), DesignKit.row(8, DesignKit.button(t("Get Ollama…", "Obter o Ollama…")), DesignKit.button(t("Check again", "Conferir de novo"))), more }
						: new JComponent[] { PlugInKit.say(t("<b>The download stopped</b> at 2.1 of 7 GB, because the connection was lost.", "<b>O download parou</b> em 2,1 de 7 GB, porque a conexão caiu."), IN - 58), DesignKit.fixed(progress, 236), DesignKit.row(12, DesignKit.button(t("Continue", "Continuar")), DesignKit.link(t("Cancel the download", "Cancelar o download"))), more };
		JComponent talk = talk(it(t("The Assistant needs a language model. Where should it run?", "O Assistente precisa de um modelo de linguagem. Onde ele deve rodar?")),
				choice(true, t("On this computer, with Ollama", "Neste computador, com Ollama"), t("Free. Your network and questions stay here.", "Grátis. Sua rede e suas perguntas ficam aqui."), in),
				choice(false, "Google Gemini", t("With your own key. Your questions and the network go to Google. With a free key, Google may use them to improve its products, and people may read them.", "Com sua própria chave. Suas perguntas e a rede vão para o Google. Com uma chave grátis, o Google pode usá-las para melhorar seus produtos, e pessoas podem lê-las.")),
				choice(false, t("OpenAI or Anthropic", "OpenAI ou Anthropic"), t("With your own paid key. Your questions and the network go to the one you choose.", "Com sua própria chave paga. Suas perguntas e a rede vão para a que você escolher.")),
				choice(false, t("Another service", "Outro serviço"), t("Your questions and the network go to the address you type.", "Suas perguntas e a rede vão para o endereço que você digitar.")),
				PlugInKit.quiet(t("Nothing is sent before your first message.", "Nada é enviado antes da sua primeira mensagem."), IN - 26));
		return behind(column(t("Set up the Assistant", "Configurar o Assistente"), talk, DesignKit.caption(state == 1 ? t("Ollama is missing", "Falta o Ollama") : t("Download it first", "Baixe primeiro")), DesignKit.button(t("Not now", "Agora não")), CoreMockups.disabled(DesignKit.primary(t("Start", "Começar")))));
	}

	static JComponent setupKey() {
		JComponent talk = talk(DesignKit.section("Google Gemini"),
				DesignKit.note(t("<b>In the European Economic Area, Switzerland or the United Kingdom, you need a paid key.</b> Google's terms allow only the paid service there.", "<b>No Espaço Econômico Europeu, na Suíça ou no Reino Unido, você precisa de uma chave paga.</b> Os termos do Google só permitem o serviço pago nesses lugares."), 212, false),
				DesignKit.note(t("<b>On the free tier, don't use a network with private data.</b> Google may use what is sent to improve its products, and people may read it.", "<b>No nível gratuito, não use uma rede com dados privados.</b> O Google pode usar o que é enviado para melhorar seus produtos, e pessoas podem ler."), 212, false),
				DesignKit.row(18, DesignKit.link(t("Google's terms", "Termos do Google")), DesignKit.link(t("What is sent", "O que é enviado")), DesignKit.push()),
				DesignKit.column(CoreMockups.head(t("Your key", "Sua chave"), t("Get a key", "Obter uma chave")), DesignKit.gap(5), DesignKit.field("", t("Paste it here", "Cole aqui")), DesignKit.gap(5), PlugInKit.quiet(t("Saved only on this computer, readable by you only.", "Salva só neste computador, e só você pode ler."), IN - 6)),
				DesignKit.column(DesignKit.strong(t("Model", "Modelo")), DesignKit.gap(5), DesignKit.combo("gemini-3.5-flash-lite")),
				DesignKit.row(0, DesignKit.link(t("More: address, thinking", "Mais: endereço, raciocínio")), DesignKit.push()));
		return behind(column(t("Set up the Assistant", "Configurar o Assistente"), talk, DesignKit.caption(t("Paste your key first", "Cole sua chave primeiro")), DesignKit.button(t("Back", "Voltar")), CoreMockups.disabled(DesignKit.primary(t("Start", "Começar")))));
	}

	static JComponent lesson() {
		JComponent talk = talk(DesignKit.section(t("Your first network", "Sua primeira rede")), it(t("<b>Step 2 of 6.</b> Calculate what to believe about each node: click <b>See beliefs</b>, at the top of the network.", "<b>Passo 2 de 6.</b> Calcule no que acreditar sobre cada nó: clique em <b>Ver crenças</b>, acima da rede.")),
				PlugInKit.quiet(t("Not yet: the network is still in Model.", "Ainda não: a rede ainda está em Modelo."), IN - 6), me(t("Why do I have to do this?", "Por que preciso fazer isto?")),
				it(t("A network is only a drawing with tables until it is calculated. After that, every node shows how likely each state is, and it can react to what you observe.", "Uma rede é só um desenho com tabelas até ser calculada. Depois disso, cada nó mostra a chance de cada estado e reage ao que você observa.")));
		DesignKit.Rounded b = new DesignKit.Rounded(ownFill(), own(), 9);
		b.setLayout(new BorderLayout());
		b.add(DesignKit.column(DesignKit.row(6, DesignKit.strong(t("Step 2 of 6", "Passo 2 de 6")), DesignKit.push(), DesignKit.link(t("End the lesson", "Encerrar a lição"))), DesignKit.gap(4), PlugInKit.say(t("Click <b>See beliefs</b>, above the network.", "Clique em <b>Ver crenças</b>, acima da rede."), IN - 28), DesignKit.gap(7), DesignKit.row(8, DesignKit.primary(t("Check", "Conferir")), DesignKit.button(t("Hint", "Dica")), DesignKit.push())));
		DesignKit.pad(b, 8, 11, 9, 11);
		return behind(assistant(talk, b, null, false, atOnce()));
	}

	static JComponent noAnswer() {
		DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.p.warningFill(), DesignKit.p.warning(), 9);
		b.setLayout(new BorderLayout());
		b.add(DesignKit.column(PlugInKit.say(t("<b>Ollama isn't answering.</b> It may have been closed. Nothing in your network changed. <b>Try again</b> sends the message above.", "<b>O Ollama não está respondendo.</b> Ele pode ter sido fechado. Nada mudou na sua rede. <b>Tentar de novo</b> envia a mensagem acima."), IN - 28), DesignKit.gap(8), DesignKit.row(8, DesignKit.button(t("Try again", "Tentar de novo")), DesignKit.button(t("Use another model…", "Usar outro modelo…")), DesignKit.push())));
		DesignKit.pad(b, 9, 11, 10, 11);
		return behind(assistant(talk(me(t("Add a fever symptom.", "Acrescente o sintoma febre.")), DesignKit.wide(b), DesignKit.row(0, DesignKit.link(t("Details", "Detalhes")), DesignKit.push())), null, null, false, atOnce()));
	}

	static JComponent save() {
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.column(DesignKit.text(t("Save this conversation", "Salvar esta conversa"), Font.BOLD, 17f, DesignKit.p.text()), DesignKit.gap(8),
				PlugInKit.say(t("One file to read (.md) and one for tools (.json). Nothing is sent. They can hold your network and your questions, so read them before you share.", "Um arquivo para ler (.md) e um para ferramentas (.json). Nada é enviado. Eles podem conter sua rede e suas perguntas, então leia antes de compartilhar."), 470), DesignKit.gap(14),
				DesignKit.strong(t("Also save", "Salvar também")), DesignKit.gap(4), CoreMockups.box(t("The network before and after (.net)", "A rede antes e depois (.net)"), true), CoreMockups.box(t("The help pages each answer used", "As páginas de ajuda que cada resposta usou"), true), CoreMockups.box(t("The Assistant's instructions to the model", "As instruções do Assistente para o modelo"), false), DesignKit.gap(12),
				CoreMockups.head(t("Folder", "Pasta"), t("Change…", "Alterar…")), DesignKit.gap(4), DesignKit.body("~/.unbbayes/conversations"), DesignKit.gap(18),
				DesignKit.row(8, DesignKit.link(t("Report to the team…", "Relatar à equipe…")), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Save", "Salvar")))), 20, 24, 18, 24));
		return CoreStatesMockups.modal(evidence(), d);
	}

	/** Two cards from before: one that nothing depends on, and one that the user built on. */
	static JComponent olderUndo() {
		String y = CoreMockups.yes(), n = CoreMockups.no(), ice = t("Slippery", "Escorregadia");
		DesignKit.Rounded q = new DesignKit.Rounded(DesignKit.panel(), own(), 8);
		q.setLayout(new BorderLayout());
		q.add(DesignKit.column(PlugInKit.say(t("You built on this node. Undoing it also removes <b>2 changes of yours</b>:", "Você usou este nó depois. Desfazer também remove <b>2 mudanças suas</b>:"), IN - 56), DesignKit.gap(4), line("−", t("Arc ", "Arco ") + wet() + " → " + ice, null), line("−", t("Your table of ", "Sua tabela de ") + ice, null), DesignKit.gap(7), DesignKit.row(8, DesignKit.button(t("Undo all 3", "Desfazer as 3")), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.push())));
		DesignKit.pad(q, 8, 10, 9, 10);
		JComponent talk = talk(me(t("Set the sprinkler to 30%.", "Coloque o irrigador em 30%.")), card(t("Filled in Sprinkler", "Preenchi Irrigador"), DesignKit.link(t("Redo", "Refazer")), line("✓", t("Undone. What you changed later stays.", "Desfeito. O que você mudou depois fica."), null)),
				me(t("Add a node for slippery grass.", "Acrescente um nó para grama escorregadia.")), card(t("Added ", "Acrescentei ") + ice, undo(), DesignKit.wide(q)));
		List<PlugInKit.Node> nodes = new ArrayList<>(grass(false, null));
		nodes.add(new PlugInKit.Node("I", ice, CH, .8, .82).sub(y + " · " + n));
		Net net = new Net(nodes, List.of(RW, SW, new PlugInKit.Arc("W", "I"))).ghost("I");
		return window(true, grassTabs(false), 2, page(0, grassSide(null, false, ice), strip(t("<b>Undo?</b> 1 change of the Assistant and 2 of yours", "<b>Desfazer?</b> 1 mudança do Assistente e 2 suas"), DesignKit.button(t("Show", "Mostrar"))), modelPart(net, null), null), t("4 nodes · 3 arcs", "4 nós · 3 arcos"), assistant(talk));
	}

	/** A narrow window: the Assistant goes under the network, with its last change and the message box. */
	static JComponent small() {
		List<CoreMockups.N> now = CoreStatesMockups.asia("X", "yes");
		JMenuBar bar = new JMenuBar();
		for (String s : new String[] { t("File", "Arquivo"), t("Edit", "Editar"), t("View", "Exibir"), t("Window", "Janela"), "Plugins", t("Help", "Ajuda") }) {
			bar.add(new JMenu(s));
		}
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.edge(bar, 0, 0, 1, 0), BorderLayout.NORTH);
		head.add(DesignKit.pad(DesignKit.row(2, CoreMockups.act("file-plus", "", true), CoreMockups.act("folder-open", "", true), CoreMockups.act("save", "", true), DesignKit.bar(), CoreMockups.act("undo-2", "", true), DesignKit.push(), DesignKit.button(t("List", "Lista")), DesignKit.segments(1, t("Model", "Modelo"), t("Beliefs", "Crenças")),
				DesignKit.button(t("Details", "Detalhes")), DesignKit.menu(t("More", "Mais")), DesignKit.bar(), DesignKit.tool(sparkIcon(), "", true)), 3, 6, 3, 8));
		head.add(CoreMockups.docTabs(1, t("Start", "Início"), "asia.net"), BorderLayout.SOUTH);
		Net net = new Net(asiaBeliefs(now, null), asiaArcs()) {
			@Override
			Rectangle2D box(PlugInKit.Node n) {
				Rectangle2D r = super.box(n);
				double row = CoreMockups.node(n.id).y();
				return new Rectangle2D.Double(r.getX(), 14 + (row - 1) * 100, r.getWidth(), r.getHeight());
			}
		};
		net.mark("X");
		JComponent foot = DesignKit.row(12, menuText(atOnce()), DesignKit.push(), DesignKit.caption(LOCAL + t(" · on this computer", " · neste computador")));
		JComponent last = DesignKit.row(10, new JLabel(sparkIcon()), DesignKit.body(t("<html>Set <b>Positive X-ray? = yes</b>. Lung cancer: 5.5% → <b>48.9%</b></html>", "<html>Defini <b>Raio X positivo? = sim</b>. Câncer: 5,5% → <b>48,9%</b></html>")), DesignKit.push(), undo(), DesignKit.link(t("Hide marks", "Ocultar marcas")), DesignKit.button(t("Conversation", "Conversa")));
		JPanel low = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		low.add(DesignKit.column(last, DesignKit.gap(7), DesignKit.wide(message(null, false)), DesignKit.gap(6), foot));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(head, BorderLayout.NORTH);
		x.add(net);
		x.add(DesignKit.pad(DesignKit.edge(low, 1, 0, 0, 0), 8, 12, 10, 12), BorderLayout.SOUTH);
		return x;
	}

	/** The same panel in the web editor. Its shell is the one of web-editor-ux.md, simplified. */
	static JComponent web() {
		List<CoreMockups.N> now = CoreStatesMockups.asia("X", "yes");
		JLabel logo = new JLabel(DesignKit.icon(24, 24, g -> {
			g.setColor(DesignKit.p.evidence());
			g.fill(new RoundRectangle2D.Double(1, 1, 22, 22, 8, 8));
			CoreMockups.centre(g, "U", DesignKit.font(Font.BOLD, 13f), DesignKit.panel(), 12, 17);
		}));
		JComponent bar = DesignKit.row(10, logo, DesignKit.caption(t("Networks /", "Redes /")), DesignKit.section("Chest-clinic"), DesignKit.chip(t("Saved", "Salva")), DesignKit.push(), CoreMockups.act("undo-2", "", true), CoreMockups.act("moon", "", true), CoreMockups.act("circle-question-mark", "", true), DesignKit.tool(sparkIcon(), t("Assistant", "Assistente"), true), DesignKit.primary(t("Share", "Compartilhar")));
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(bar);
		JPanel centre = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		centre.add(strip(t("The Assistant set <b>Positive X-ray? = yes</b>", "O Assistente definiu <b>Raio X positivo? = sim</b>"), DesignKit.button(t("Undo", "Desfazer")), hide()), BorderLayout.NORTH);
		centre.add(new Net(asiaBeliefs(now, null), asiaArcs()).mark("X"));
		String a = DesignKit.percent(of(now, "L").prior()), b = DesignKit.percent(of(now, "L").now());
		JComponent talk = talk(me(t("If the X-ray is abnormal, how likely is lung cancer? Show me.", "Se o raio X for anormal, qual a chance de câncer de pulmão? Me mostre.")), card(t("Set in your network", "Definido na sua rede"), show(), line("✓", CoreMockups.node("X").label() + " = <b>" + CoreMockups.yes() + "</b>", null)),
				it(t("Lung cancer goes from " + a + " to <b>" + b + "</b>.", "Câncer de pulmão vai de " + a + " para <b>" + b + "</b>.")), DesignKit.row(8, DesignKit.button(t("Why did it go up?", "Por que subiu?")), DesignKit.push()));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.pad(DesignKit.edge(head, 0, 0, 1, 0), 8, 14, 8, 14), BorderLayout.NORTH);
		x.add(DesignKit.fixed(CoreMockups.framed(CoreStatesMockups.side(now, null), 0, 1), 252), BorderLayout.WEST);
		x.add(centre);
		named = false;
		x.add(DesignKit.fixed(assistant(talk), COL), BorderLayout.EAST);
		named = true;
		x.add(DesignKit.status(t("Connected · 8 nodes · 8 arcs", "Conectado · 8 nós · 8 arcos"), "100%"), BorderLayout.SOUTH);
		return x;
	}

	// ---- learning from a data file: Chest_Clinic.txt, 1,000 cases. UnBBayes learned the arcs and the tables (GES, BIC) ----

	static final String[][] CLINIC = { { "Asia", "No_Visit", "Visit" }, { "Tuberculose", "Absent", "Present" }, { "Fumante", "Smoker", "NonSmoker" }, { "Cance", "Absent", "Present" }, { "TbOrca", "False", "True" }, { "XRay", "Normal", "Abnormal" }, { "Bronquite", "Present", "Absent" }, { "Dispneia", "Present", "Absent" } };
	static final Set<String> CLINIC_IDS = new HashSet<>();
	static {
		for (String[] c : CLINIC) {
			CLINIC_IDS.add(c[0]);
		}
	}
	static final double[] FIRST = { .98902, .99301, .48703, .94024, .93470, .87788, .43924, .41666 };
	static final double[][] PLACE = { { .13, .13 }, { .13, .42 }, { .62, .13 }, { .45, .42 }, { .25, .68 }, { .25, .9 }, { .84, .42 }, { .66, .72 } };
	static final String[] LEARNED = { "Fumante>Cance", "Tuberculose>TbOrca", "Cance>TbOrca", "TbOrca>XRay", "Fumante>Bronquite", "Cance>Dispneia", "Bronquite>Dispneia" };

	static Net clinic(boolean beliefs, String sel) {
		List<PlugInKit.Node> n = new ArrayList<>();
		for (int i = 0; i < CLINIC.length; i++) {
			String[] c = CLINIC[i];
			PlugInKit.Node k = new PlugInKit.Node(c[0], c[0], CH, PLACE[i][0], PLACE[i][1]);
			k = beliefs ? k.rows(new Object[] { c[1], FIRST[i] }, new Object[] { c[2], 1 - FIRST[i] }) : k.sub(c[1] + " · " + c[2]);
			n.add(c[0].equals(sel) ? k.sel() : k);
		}
		List<PlugInKit.Arc> a = new ArrayList<>();
		for (String s : LEARNED) {
			String[] e = s.split(">");
			a.add(new PlugInKit.Arc(e[0], e[1], PlugInKit.Look.PLAIN, null, e[1].equals(sel)));
		}
		return new Net(n, a);
	}

	static JComponent clinicSide(String sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (String[] k : CLINIC) {
			c.add(DesignKit.item(0, DesignKit.glyph(CH), k[0], null, k[0].equals(sel)));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static String[] clinicTabs() {
		return new String[] { t("Start", "Início"), "asia.net", t("Learned network •", "Rede aprendida •") };
	}

	static JComponent learnFile() {
		JComponent talk = talk(me(t("Learn a network from my data.", "Aprenda uma rede com meus dados.")),
				card("Chest_Clinic.txt", DesignKit.link(t("Another file…", "Outro arquivo…")), line("✓", t("1,000 cases, 8 columns", "1.000 casos, 8 colunas"), null), line("✓", t("Nothing is missing", "Não falta nada"), null)),
				it(t("Data shows what goes together, not what causes what. <b>What do you already know?</b> For example, what causes what.", "Os dados mostram o que anda junto, não o que causa o quê. <b>O que você já sabe?</b> Por exemplo, o que causa o quê.")),
				me(t("Smoking causes cancer.", "Fumar causa câncer.")),
				card(t("Ready to learn", "Pronto para aprender"), null, line("→", "Fumante → Cance" + t(", from you", ", de você"), null), line("+", t("The other arcs and all tables, from the data", "Os outros arcos e as tabelas, dos dados"), null), DesignKit.gap(2), DesignKit.row(8, DesignKit.primary(t("Learn", "Aprender")), DesignKit.button(t("Add something", "Acrescentar algo")), DesignKit.push())),
				PlugInKit.quiet(t("It opens in its own tab. The cases stay on this computer: the model sees only the names of the columns, their values, and how many cases there are and are missing.", "Ela abre em outra aba. Os casos ficam neste computador: o modelo só vê os nomes das colunas, seus valores, e quantos casos há e quantos faltam."), IN - 6));
		return behind(assistant(talk));
	}

	/** What an online model would get: every column, with its values. A column can be left out. */
	static JComponent[] sent() {
		List<JComponent> c = new ArrayList<>();
		for (String[] k : CLINIC) {
			c.add(tick("", "<b>" + k[0] + "</b>: " + k[1] + ", " + k[2]));
		}
		return c.toArray(new JComponent[0]);
	}

	static String sentTitle() {
		return t("Send this to Google?", "Enviar isto ao Google?");
	}

	static String sentText() {
		return t("Gemini would get what is below, and that there are 1,000 cases with nothing missing. Later it also sees the network you learn, with its probabilities. The cases and the name of the file are never sent.", "O Gemini receberia o que está abaixo, e que há 1.000 casos sem nada faltando. Depois ele também vê a rede aprendida, com suas probabilidades. Os casos e o nome do arquivo nunca são enviados.");
	}

	static JComponent learnOnline() {
		List<JComponent> c = new ArrayList<>(List.of(PlugInKit.say(sentText(), IN - 28)));
		c.add(DesignKit.column(sent()));
		c.add(PlugInKit.quiet(t("Untick a column to leave it out of the network too.", "Desmarque uma coluna para deixá-la fora da rede também."), IN - 28));
		c.add(DesignKit.row(8, DesignKit.primary(t("Send", "Enviar")), DesignKit.button(t("Don't send", "Não enviar")), DesignKit.push()));
		return behind(assistant(talk(me(t("Learn a network from my data.", "Aprenda uma rede com meus dados.")),
				card("Chest_Clinic.txt", DesignKit.link(t("Another file…", "Outro arquivo…")), line("✓", t("1,000 cases, 8 columns", "1.000 casos, 8 colunas"), null), line("✓", t("Nothing is missing", "Não falta nada"), null)),
				card(sentTitle(), null, c.toArray(new JComponent[0])),
				PlugInKit.quiet(t("Nothing from the file was sent yet. If you don't send it, you can learn in the Learning window, which uses no model. If you then ask me about that network, I ask you first again.", "Nada do arquivo foi enviado ainda. Se não enviar, você pode aprender na janela Aprendizagem, que não usa modelo. Se depois você me perguntar sobre essa rede, eu pergunto de novo antes."), IN - 6))));
	}

	/** An arc that the Assistant suggests: not ticked, because it counts only when the user agrees. */
	static JComponent suggest(String arc, String why, boolean on, int px) {
		JCheckBox b = new JCheckBox(arc + "  ", on);
		b.setOpaque(false);
		b.setFont(DesignKit.font(Font.BOLD, 12.5f));
		return DesignKit.column(DesignKit.row(0, b, DesignKit.push()), DesignKit.pad(DesignKit.row(0, PlugInKit.quiet(why, px), DesignKit.push()), 0, 23, 2, 0));
	}

	static JComponent[] suggestions(int px) {
		return new JComponent[] { DesignKit.strong(t("From you", "De você")), suggest("Fumante → Cance", t("must be there", "tem que existir"), true, px),
				DesignKit.strong(t("My suggestions: tick what you agree with", "Minhas sugestões: marque se concordar")),
				suggest("Asia → Tuberculose", t("must be there: it is more common in some places", "tem que existir: é mais comum em alguns lugares"), false, px),
				suggest("XRay → Cance", t("can't be there: a picture doesn't cause a disease", "não pode existir: uma imagem não causa doença"), false, px) };
	}

	static JComponent learnSuggest() {
		List<JComponent> c = new ArrayList<>(List.of(suggestions(IN - 60)));
		c.add(DesignKit.row(8, DesignKit.primary(t("Learn", "Aprender")), DesignKit.button(t("Add something", "Acrescentar algo")), DesignKit.push()));
		return behind(assistant(talk(me(t("Smoking causes cancer. What else could I say?", "Fumar causa câncer. O que mais posso dizer?")),
				it(t("Two more links look clear to me. They come from general knowledge, not from your data, so they count only if you tick them.", "Mais duas ligações me parecem claras. Elas vêm de conhecimento geral, não dos seus dados, então só contam se você marcar.")),
				card(t("Ready to learn", "Pronto para aprender"), null, c.toArray(new JComponent[0])),
				PlugInKit.quiet(t("The other arcs and all tables come from the data. The Learning window has every setting, and shows how often each arc came back.", "Os outros arcos e as tabelas vêm dos dados. A janela Aprendizagem tem todos os ajustes e mostra quantas vezes cada arco se repetiu."), IN - 6),
				DesignKit.row(0, DesignKit.link(t("Go on in Learning…", "Continuar em Aprendizagem…")), DesignKit.push()))));
	}

	// ---- the same in the window of UnBBayes 4.x, because this release comes before Core 5.0 ----

	/** A flat box in the conversation, as today's cards are. */
	static JComponent flat(Color hue, String title, String action, String... lines) {
		Color bg = DesignKit.p.canvas(), fg = DesignKit.p.text();
		Color ink = blend(fg, hue, .55);
		JPanel b = DesignKit.filled(new BorderLayout(), blend(bg, hue, .14));
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.text(title, Font.BOLD, 13f, ink), DesignKit.push(), action == null ? DesignKit.push() : DesignKit.link(action)), DesignKit.gap(5)));
		for (String s : lines) {
			c.add(DesignKit.row(0, DesignKit.text(s, Font.PLAIN, 12.5f, ink), DesignKit.push()));
			c.add(DesignKit.gap(2));
		}
		b.add(DesignKit.column(c.toArray(new JComponent[0])));
		return DesignKit.wide(DesignKit.pad(b, 8, 10, 8, 10));
	}

	static Color blend(Color a, Color b, double w) {
		return new Color((int) (a.getRed() * (1 - w) + b.getRed() * w), (int) (a.getGreen() * (1 - w) + b.getGreen() * w), (int) (a.getBlue() * (1 - w) + b.getBlue() * w));
	}

	static final Color GREEN = new Color(0x2E9D5B), BLUE = new Color(0x2F6FD6);

	static JComponent icons(String... names) {
		List<JComponent> c = new ArrayList<>();
		for (String s : names) {
			c.add(s == null ? DesignKit.bar() : s.equals("✦") ? new JLabel(sparkIcon()) : icon(s));
		}
		return DesignKit.row(13, c.toArray(new JComponent[0]));
	}

	/** @param step 0 what would be sent, 1 ready to learn, 2 the result */
	static JComponent today(int step) {
		int px = 396;
		JComponent ask = me(t("Learn a network from my data.", "Aprenda uma rede com meus dados."));
		JComponent read = flat(BLUE, "Chest_Clinic.txt", step == 0 ? t("Another file…", "Outro arquivo…") : null, t("1,000 cases, 8 columns, nothing missing", "1.000 casos, 8 colunas, nada faltando"));
		JComponent talk = step == 0 ? talk(ask, read, PlugInKit.say(t("I need your answer below before I go on. Nothing from the file was sent yet.", "Preciso da sua resposta abaixo antes de continuar. Nada do arquivo foi enviado ainda."), px))
				: step == 1 ? talk(ask, read, PlugInKit.say(t("Data shows what goes together, not what causes what. <b>What do you already know?</b>", "Os dados mostram o que anda junto, não o que causa o quê. <b>O que você já sabe?</b>"), px), me(t("Smoking causes cancer.", "Fumar causa câncer.")),
						PlugInKit.say(t("Two more links look clear to me. They come from general knowledge, not from your data, so they count only if you tick them.", "Mais duas ligações me parecem claras. Elas vêm de conhecimento geral, não dos seus dados, então só contam se você marcar."), px))
						: talk(flat(GREEN, "✦ " + t("Learned from Chest_Clinic.txt", "Aprendi com Chest_Clinic.txt"), t("Show", "Mostrar"), t("+ 8 nodes and 7 arcs", "+ 8 nós e 7 arcos"), t("+ 8 tables, from 1,000 cases", "+ 8 tabelas, de 1.000 casos"), t("In a new window. asia.net didn't change.", "Em uma janela nova. asia.net não mudou.")),
								PlugInKit.say(t("<b>Three things to check:</b>", "<b>Três coisas para conferir:</b>"), px),
								PlugInKit.say(t("<b>Asia</b> has no arcs. Only 10 of the 1,000 cases had a visit, too few to show a link.", "<b>Asia</b> não tem arcos. Só 10 dos 1.000 casos tinham visita, poucos para mostrar uma ligação."), px),
								PlugInKit.say(t("<b>Fumante → Cance</b> is there because you said so. The data can't confirm its direction.", "<b>Fumante → Cance</b> existe porque você disse. Os dados não confirmam a direção."), px),
								PlugInKit.say(t("<b>TbOrca</b>: no case had both diseases, so that column is 0.5 and 0.5. If you know better, type your own numbers.", "<b>TbOrca</b>: nenhum caso tinha as duas doenças, então essa coluna é 0,5 e 0,5. Se você sabe melhor, digite os seus números."), px));
		List<JComponent> below = new ArrayList<>();
		if (step < 2) {
			List<JComponent> in = new ArrayList<>(List.of(DesignKit.strong(step == 0 ? sentTitle() : t("Ready to learn", "Pronto para aprender")), DesignKit.gap(5)));
			if (step == 0) {
				in.addAll(List.of(PlugInKit.say(sentText(), px - 24), DesignKit.gap(5)));
			}
			for (JComponent c : step == 0 ? sent() : suggestions(px - 60)) {
				in.addAll(List.of(DesignKit.row(0, c, DesignKit.push()), DesignKit.gap(3)));
			}
			in.addAll(List.of(DesignKit.gap(5), step == 0 ? DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Don't send", "Não enviar")), DesignKit.primary(t("Send", "Enviar"))) : DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Not now", "Agora não")), DesignKit.primary(t("Learn", "Aprender")))));
			DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.p.canvas(), DesignKit.p.accent(), 12);
			b.setLayout(new BorderLayout());
			b.add(DesignKit.column(in.toArray(new JComponent[0])));
			below.addAll(List.of(DesignKit.wide(DesignKit.pad(b, 9, 12, 10, 12)), DesignKit.gap(8)));
		}
		JCheckBox by = new JCheckBox(t("Step by step", "Passo a passo"));
		by.setOpaque(false);
		below.addAll(List.of(DesignKit.wide(message(null, false)), DesignKit.gap(5), DesignKit.row(0, DesignKit.push(), by)));
		JComponent head = DesignKit.row(10, DesignKit.caption(GEMINI), DesignKit.push(), DesignKit.body(t("New chat", "Nova conversa")), icon("save"), DesignKit.body("⋯"), DesignKit.body("×"));
		JPanel panel = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		panel.add(DesignKit.pad(head, 12, 14, 10, 14), BorderLayout.NORTH);
		panel.add(DesignKit.pad(PlugInKit.north(talk), 6, 14, 6, 14));
		panel.add(DesignKit.pad(DesignKit.column(below.toArray(new JComponent[0])), 4, 12, 10, 12), BorderLayout.SOUTH);

		boolean done = step == 2;
		JComponent tools = done ? icons("printer", "scan-eye", "image-down", null, "list-chevrons-down-up", "list-chevrons-up-down", null, "square-pen", "info", "funnel") : icons("printer", "scan-eye", "image-down", null, "mouse-pointer-2", "trash-2", null, "settings", "search", "funnel");
		JPanel inner = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		inner.add(DesignKit.edge(DesignKit.column(DesignKit.pad(DesignKit.row(6, DesignKit.body(done ? t("Learned network *", "Rede aprendida *") : "asia"), DesignKit.push()), 6, 12, 4, 12), DesignKit.pad(DesignKit.row(0, tools, DesignKit.push()), 5, 12, 8, 12)), 0, 0, 1, 0), BorderLayout.NORTH);
		inner.add(PlugInKit.still(done ? clinic(true, null) : new Net(asiaModel("D"), asiaArcs("ED", "BD"))));
		if (done) {
			List<JComponent> tree = new ArrayList<>();
			for (int i = 0; i < CLINIC.length; i++) {
				tree.addAll(List.of(DesignKit.row(6, new JLabel(DesignKit.glyph(CH)), DesignKit.strong(CLINIC[i][0]), DesignKit.push()), DesignKit.gap(3)));
				for (int k = 0; k < 2; k++) {
					double v = k == 0 ? FIRST[i] : 1 - FIRST[i];
					tree.addAll(List.of(DesignKit.pad(DesignKit.row(6, DesignKit.body(CLINIC[i][k + 1]), DesignKit.push(), DesignKit.body(DesignKit.percent(v))), 0, 22, 0, 8), DesignKit.gap(3)));
				}
				tree.add(DesignKit.gap(5));
			}
			inner.add(DesignKit.edge(DesignKit.fixed(DesignKit.pad(PlugInKit.north(DesignKit.column(tree.toArray(new JComponent[0]))), 10, 10, 10, 6), 200), 0, 0, 0, 1), BorderLayout.WEST);
		}
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.pad(DesignKit.row(0, icons("file-plus", "folder-open", "save", null, "sun", "moon", "monitor", null, "layers-2", "rows-2", "columns-2", null, "circle-question-mark", "✦"), DesignKit.push()), 10, 14, 10, 14), BorderLayout.NORTH);
		x.add(DesignKit.pad(DesignKit.edge(inner, 1, 1, 1, 1), 0, 4, 4, 0));
		x.add(DesignKit.fixed(panel, 440), BorderLayout.EAST);
		return x;
	}

	static JComponent learnResult() {
		JComponent talk = talk(card(t("Learned from Chest_Clinic.txt", "Aprendi com Chest_Clinic.txt"), show(), line("+", t("8 nodes and 7 arcs", "8 nós e 7 arcos"), null), line("+", t("8 tables, from 1,000 cases", "8 tabelas, de 1.000 casos"), null)),
				it(t("<b>Three things to check:</b>", "<b>Três coisas para conferir:</b>")),
				problem("Asia", t("No arcs. Only 10 of the 1,000 cases had a visit, too few to show a link.", "Sem arcos. Só 10 dos 1.000 casos tinham visita, poucos para mostrar uma ligação."), DesignKit.link(t("Add an arc to ", "Criar arco até ") + "Tuberculose")),
				problem("Fumante → Cance", t("It is there because you said so. The data can't confirm its direction.", "Ele existe porque você disse. Os dados não confirmam a direção.")),
				problem("TbOrca", t("No case had both diseases, so that column is 0.5 and 0.5.", "Nenhum caso tinha as duas doenças, então essa coluna é 0,5 e 0,5."), DesignKit.link(t("Open its table", "Abrir a tabela"))));
		return window(true, clinicTabs(), 2, page(1, clinicSide(null), strip(t("<b>Learned from 1,000 cases:</b> 23 changes", "<b>Aprendida de 1.000 casos:</b> 23 mudanças"), DesignKit.button(t("Look at each", "Ver uma a uma")), DesignKit.button(t("Undo all", "Desfazer tudo")), hide()), clinic(true, null).mark("Asia", "Tuberculose", "Fumante", "Cance", "TbOrca", "XRay", "Bronquite", "Dispneia"), null),
				t("8 nodes · 7 arcs · junction tree", "8 nós · 7 arcos · árvore de junção"), assistant(talk));
	}

	static JComponent learnTable() {
		JComponent talk = talk(me(t("Where do these numbers come from?", "De onde vêm estes números?")),
				it(t("From counting. In 936 cases there was neither disease, and TbOrca was False in all of them. UnBBayes adds one case to each cell, so nothing is impossible just because it wasn't seen. That gives 0.9989.", "Da contagem. Em 936 casos não havia nenhuma das doenças, e TbOrca era False em todos. O UnBBayes soma um caso a cada célula, para nada ser impossível só por não ter sido visto. Isso dá 0,9989.")),
				it(t("<b>Two columns are weak:</b> one has 6 cases, and one has none. If you know better, type your own number.", "<b>Duas colunas são fracas:</b> uma tem 6 casos, e outra não tem nenhum. Se você sabe melhor, digite o seu número.")), DesignKit.caption(t("Nothing in your network changed.", "Nada mudou na sua rede.")));
		Table tab = new Table(new String[][] { { "Cance", "Absent", "Present" }, { "Tuberculose", "Absent", "Present" } }, new String[] { "False", "True" }, new double[] { .9989, .1250, .0167, .5 }).cases(936, 6, 58, 0);
		return window(true, clinicTabs(), 2, page(0, clinicSide("TbOrca"), null, modelPart(clinic(false, "TbOrca"), tablePanel("TbOrca", tab, t("From 1,000 cases in Chest_Clinic.txt", "De 1.000 casos em Chest_Clinic.txt"))), null), t("8 nodes · 7 arcs", "8 nós · 7 arcos"), assistant(talk));
	}

	// ---- hard moments ----

	static JComponent stopped() {
		JComponent talk = talk(ask(), card(t("Stopped by you", "Parado por você"), show(), step(0, t("3 nodes", "3 nós")), step(0, t("2 arcs", "2 arcos")), step(2, t("3 tables: not filled in", "3 tabelas: não preenchidas")), step(2, t("See beliefs: not done", "Ver crenças: não feito"))),
				it(t("What was finished is in your network. Without its tables, it can't say anything useful yet.", "O que terminou está na sua rede. Sem as tabelas, ela ainda não diz nada útil.")));
		return window(true, grassTabs(false), 2, page(0, grassSide(null, false), strip(t("<b>Stopped</b> after part 2 of 4", "<b>Parou</b> depois da parte 2 de 4"), DesignKit.button(t("Go on", "Continuar")), DesignKit.button(t("Undo all 5", "Desfazer as 5")), hide()), modelPart(new Net(grass(false, null), List.of(RW, SW)).mark("R", "S", "W"), null), null), t("3 nodes · 2 arcs", "3 nós · 2 arcos"), assistant(talk));
	}

	/** An answer from before, in one line. */
	static JComponent past(String title, JComponent action) {
		DesignKit.Rounded b = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		b.setLayout(new BorderLayout());
		b.add(DesignKit.row(6, DesignKit.body(title), DesignKit.push(), action));
		return DesignKit.wide(DesignKit.pad(b, 6, 11, 6, 11));
	}

	static JComponent longTalk() {
		JComponent talk = talk(ask(), past(t("Built the network · 8 changes", "Montei a rede · 8 mudanças"), undo()), me(t("What is a parent?", "O que é um pai?")), it(t("A node with an arc into another one. Rain is a parent of Wet grass.", "Um nó com um arco até outro. Chuva é pai de Grama molhada.")), me(t("Set rain to 20%.", "Coloque a chuva em 20%.")), past(t("Filled in Rain", "Preenchi Chuva"), undo()), me(t("And the sprinkler to 30%.", "E o irrigador em 30%.")),
				card(t("Filled in Sprinkler", "Preenchi Irrigador"), DesignKit.caption(t("marked on the network", "marcado na rede")), line("✓", t("30% on, your number", "30% ligado, seu número"), null)));
		return window(true, grassTabs(false), 2, page(0, grassSide(null, false), strip(t("The Assistant filled in <b>the table of Sprinkler</b>", "O Assistente preencheu <b>a tabela de Irrigador</b>"), DesignKit.button(t("Undo", "Desfazer")), hide()), modelPart(new Net(grass(false, null), List.of(RW, SW)).mark("S"), null), null), t("3 nodes · 2 arcs", "3 nós · 2 arcos"), assistant(talk));
	}

	/** Pathfinder: the nodes that have a state with a name like Absent__0__ are the ones to rename. */
	static JComponent large() {
		CoreLargeMockups.Model m = CoreLargeMockups.plain();
		List<String> ids = new ArrayList<>();
		int states = 0;
		String sample = "";
		for (unbbayes.prs.Node n : m.net.getNodes()) {
			int k = 0;
			for (int i = 0; i < n.getStatesSize(); i++) {
				if (n.getStateAt(i).contains("__")) {
					k++;
					sample = n.getStateAt(i);
				}
			}
			if (k > 0) {
				ids.add(n.getName());
				states += k;
			}
		}
		System.out.println("wrote large: " + ids.size() + " nodes, " + states + " states, such as " + sample);
		String sel = ids.get(1);
		CoreLargeMockups.Far far = new CoreLargeMockups.Far(m, sel, false) {
			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				Graphics2D g = DesignKit.aa(g0);
				double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
				for (unbbayes.prs.Node n : m.net.getNodes()) {
					x0 = Math.min(x0, n.getPosition().x);
					x1 = Math.max(x1, n.getPosition().x);
					y0 = Math.min(y0, n.getPosition().y);
					y1 = Math.max(y1, n.getPosition().y);
				}
				for (unbbayes.prs.Node n : m.net.getNodes()) {
					if (ids.contains(n.getName()) && !n.getName().equals(sel)) {
						double x = 40 + (n.getPosition().x - x0) / (x1 - x0) * (getWidth() - 80), y = 34 + (n.getPosition().y - y0) / (y1 - y0) * (getHeight() - 110);
						g.setColor(own());
						g.fill(DesignKit.shape(CH, x - 7, y - 4.5, 14, 9));
					}
				}
			}
		};
		List<JComponent> c = new ArrayList<>();
		for (String s : ids.subList(0, 6)) {
			c.add(row("✎", s, s.equals(sel)));
		}
		c.add(DesignKit.row(0, DesignKit.link(t("Show all ", "Mostrar todos os ") + ids.size()), DesignKit.push()));
		JComponent talk = talk(me(t("Give states like Absent__0__ readable names.", "Dê nomes legíveis a estados como Absent__0__.")), card(t(states + " states, in " + ids.size() + " nodes", states + " estados, em " + ids.size() + " nós"), null, c.toArray(new JComponent[0])), it(t("Absent__0__ is now “Absent (0)”, and so on. No number changed.", "Absent__0__ agora é “Absent (0)”, e assim por diante. Nenhum número mudou.")));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		x.add(far);
		return window(true, new String[] { t("Start", "Início"), "Pathfinder.net •" }, 1, page(0, CoreLargeMockups.nodeList(m, sel, 21), strip(t("<b>Node 2 of " + ids.size() + "</b>", "<b>Nó 2 de " + ids.size() + "</b>"), DesignKit.button("‹"), DesignKit.button("›"), DesignKit.button(t("Undo this one", "Desfazer este")), DesignKit.button(t("Undo all", "Desfazer tudo")), hide()), x, null), CoreLargeMockups.size(), assistant(talk));
	}

	static JComponent mebn() {
		JComponent talk = talk(me(t("Add a node for the speed of a starship.", "Acrescente um nó para a velocidade de uma nave.")),
				it(t("I can't change a MEBN theory yet, so nothing changed. I can answer questions about it here.", "Ainda não consigo mudar uma teoria MEBN, então nada mudou. Posso responder perguntas sobre ela aqui.")),
				card(t("Try it in a new network?", "Tentar em uma rede nova?"), null, PlugInKit.say(t("I would start a Bayesian network about starship speed, in its own tab. This theory stays as it is.", "Eu começaria uma rede bayesiana sobre a velocidade da nave, em outra aba. Esta teoria fica como está."), IN - 28), DesignKit.gap(2), DesignKit.row(8, DesignKit.primary(t("Start one", "Começar")), DesignKit.button(t("No, thanks", "Não, obrigado")), DesignKit.push())));
		return window(false, new String[] { t("Start", "Início"), "StarTrek.ubf" }, 1, (JComponent) CoreFamilyMockups.frame(MebnEditor2Mockups.editor(MebnEditor2Mockups.star(), 0, MebnEditor2Mockups.modelTab(), MebnEditor2Mockups.canvas(MebnEditor2Mockups.dangerToSelf("DangerToSelf")), null, MebnEditor2Mockups.kbLoaded())).getContentPane(), null, assistant(talk));
	}
}
