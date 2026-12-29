import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.*;
import javax.swing.*;

import unbbayes.draw.NodeStyle;
import unbbayes.gui.Theme;

/**
 * Pictures of Core 5.0's windows for docs/design/core-5.md (#1768). Never shipped. Real Swing components on
 * {@link DesignKit}, painted off screen. The networks are the ones in examples/bn; the probabilities are what UnBBayes
 * 4.50.0 gives for asia.net, with no evidence and with X, D and A observed as yes, and for oil-wildcatter.net (see
 * {@link #oil()}); {@link CoreLargeMockups} computes its own. The 80% and 20% of the uncertain evidence are made up.
 * Arguments: output folder, folder of the example networks, optional filter.
 */
public final class CoreMockups {
	static final int W = 1280, H = 800;
	static File nets;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	public static void main(String[] a) throws Exception {
		nets = new File(a[1]);
		String only = a.length > 2 ? a[2] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("01-start", () -> app(0, start(), t("Ready.", "Pronto."), null));
			s.put("02-model", () -> app(1, document(0, null, nodesSide("D"), modelCanvas("D", null), nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%"));
			s.put("03-table", () -> app(1, document(0, null, nodesSide("D"), modelCanvas("D", tablePanel()), nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%"));
			s.put("04-beliefs", () -> app(1, document(1, null, beliefSide("L"), new Beliefs("L"), evidenceInspector()), t("Observed: Dyspnoea? = “yes” · junction tree, 0.02 s", "Observado: Dispneia? = “sim” · árvore de junção, 0,02 s"), "100%"));
			s.put("05-decisions", () -> app(2, noEvidence(document(1, "none", oilSide(), new Oil(), decisionInspector())), t("Junction tree · updated in 0.01 s", "Árvore de junção · atualizado em 0,01 s"), "100%"));
			s.put("06-states", () -> app(1, document(0, null, nodesSide("X"), modelCanvas("X", null), statesInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%"));
			s.put("07-uncertain", () -> app(1, document(1, null, beliefSide("L"), new Beliefs("L"), uncertainInspector()), t("Observed: Dyspnoea? = “yes” · junction tree, 0.02 s", "Observado: Dispneia? = “sim” · árvore de junção, 0,02 s"), "100%"));
			s.put("08-options", CoreMockups::options);
			s.put("09-large-model", CoreLargeMockups::model);
			s.put("10-large-beliefs", CoreLargeMockups::farBeliefs);
			s.put("11-many-states", CoreLargeMockups::nearBeliefs);
			s.put("12-wide-table", CoreLargeMockups::docked);
			s.put("13-large-table", CoreLargeMockups::large);
			s.put("14-beliefs-menus", CoreLargeMockups::menus);
			s.put("15-model-menus", CoreLargeMockups::fileMenu);
			CoreStatesMockups.add(s);
			CoreTableMockups.add(s);
			s.put("27-bars-or-shape", CoreLargeMockups::nodeMenu);
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), k.contains("small") ? W / 2 : W, k.contains("small") ? H / 2 : H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	// ---- the network ----

	record N(String id, String en, String pt, double x, double y, double prior, double now, boolean seen) {
		String label() {
			return t(en, pt);
		}
	}

	static final List<N> ASIA = List.of(new N("A", "Visit to Asia?", "Visitou a Ásia?", .15, 0, .01, 1, true), new N("S", "Smoker?", "Fumante?", .66, 0, .5, .7020251, false),
			new N("T", "Has tuberculosis", "Tem tuberculose", .15, 1, .0104, .39171177, false), new N("L", "Has lung cancer", "Tem câncer de pulmão", .49, 1, .055, .4442705, false),
			new N("B", "Has bronchitis", "Tem bronquite", .84, 1, .45, .6288218, false), new N("E", "Tuberculosis or cancer", "Tuberculose ou câncer", .32, 2, .064828, .81376874, false),
			new N("X", "Positive X-ray?", "Raio X positivo?", .15, 3, .11029005, 1, true), new N("D", "Dyspnoea?", "Dispneia?", .58, 3, .43597063, 1, true));
	static final String[] ARCS = { "AT", "SL", "SB", "TE", "LE", "EX", "ED", "BD" };

	static N node(String id) {
		return ASIA.stream().filter(n -> n.id.equals(id)).findFirst().orElseThrow();
	}

	static String yes() {
		return t("yes", "sim");
	}

	static String no() {
		return t("no", "não");
	}

	// ---- the main window ----

	/** Menu bar, one tool bar with words, the open documents as tabs, the document and the status line. */
	static JComponent app(int tab, JComponent content, String status, String zoom) {
		return app(tab, content, status, zoom, t("Start", "Início"), "asia.net", "oil-wildcatter.net");
	}

	static JComponent app(int tab, JComponent content, String status, String zoom, String... open) {
		JMenuBar bar = new JMenuBar();
		for (String s : new String[] { t("File", "Arquivo"), t("Edit", "Editar"), t("View", "Exibir"), t("Window", "Janela"), "Plugins", t("Help", "Ajuda") }) {
			bar.add(new JMenu(s));
		}
		JComponent tools = DesignKit.row(2, act("file-plus", t("New", "Novo"), true), act("folder-open", t("Open…", "Abrir…"), true), act("save", t("Save", "Salvar"), tab > 0 && save), DesignKit.bar(),
				act("undo-2", t("Undo", "Desfazer"), undo), redo(), DesignKit.push(), act("search", t("Search commands…", "Buscar comandos…"), true), DesignKit.bar(), act("sun", "", true), act("circle-question-mark", "", true));
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.edge(bar, 0, 0, 1, 0), BorderLayout.NORTH);
		head.add(DesignKit.pad(tools, 4, 6, 4, 6));
		head.add(docTabs(tab, open), BorderLayout.SOUTH);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(head, BorderLayout.NORTH);
		x.add(content);
		if (status != null) { // a module brings its own status line
			x.add(DesignKit.status(status, zoom), BorderLayout.SOUTH);
		}
		return x;
	}

	static JComponent act(String icon, String word, boolean on) {
		JComponent c = DesignKit.tool(unbbayes.gui.SvgIcons.lucide(icon), word, false);
		return on ? c : disabled(c);
	}

	/** Undo's picture, mirrored. */
	static JComponent redo() {
		Icon u = unbbayes.gui.SvgIcons.lucide("undo-2");
		return disabled(DesignKit.tool(DesignKit.icon(u.getIconWidth(), u.getIconHeight(), g -> {
			g.translate(u.getIconWidth(), 0);
			g.scale(-1, 1);
			u.paintIcon(new JLabel(), g, 0, 0);
		}), t("Redo", "Refazer"), false));
	}

	static JComponent disabled(JComponent c) {
		JPanel x = new JPanel(new BorderLayout()) {
			@Override
			public void paint(Graphics g) {
				Graphics2D h = (Graphics2D) g.create();
				h.setComposite(AlphaComposite.SrcOver.derive(.42f));
				super.paint(h);
				h.dispose();
			}
		};
		x.setOpaque(false);
		x.add(c);
		x.setMaximumSize(x.getPreferredSize());
		return x;
	}

	/** The open documents. The selected one joins the page below it. */
	static JComponent docTabs(int on, String... names) {
		JPanel x = new JPanel() {
			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(DesignKit.p.canvas());
				g.fillRect(0, 0, getWidth(), getHeight());
				g.setColor(DesignKit.p.divider());
				g.fillRect(0, 0, getWidth(), 1);
				g.fillRect(0, getHeight() - 1, getWidth(), 1);
			}
		};
		x.setLayout(new BoxLayout(x, BoxLayout.X_AXIS));
		for (int i = 0; i < names.length; i++) {
			boolean sel = i == on;
			JPanel s = new JPanel(new BorderLayout(10, 0)) {
				@Override
				protected void paintComponent(Graphics g) {
					if (sel) {
						g.setColor(DesignKit.panel());
						g.fillRect(0, 0, getWidth(), getHeight());
						g.setColor(DesignKit.p.accent());
						g.fillRect(0, 0, getWidth(), 2);
					}
					g.setColor(DesignKit.p.divider());
					g.fillRect(getWidth() - 1, 0, 1, getHeight());
				}
			};
			s.setOpaque(false);
			s.add(DesignKit.text(names[i], sel ? Font.BOLD : Font.PLAIN, 12.5f, sel ? DesignKit.p.text() : DesignKit.p.mutedText()));
			if (i > 0) {
				s.add(DesignKit.text("×", Font.PLAIN, 14f, DesignKit.p.mutedText()), BorderLayout.EAST);
			}
			DesignKit.pad(s, 7, 14, 7, 12);
			s.setMaximumSize(s.getPreferredSize());
			x.add(s);
		}
		x.add(DesignKit.push());
		return x;
	}

	// ---- start page ----

	static JComponent start() {
		JPanel page = DesignKit.filled(new GridBagLayout(), DesignKit.p.canvas());
		JComponent left = DesignKit.column(DesignKit.section(t("Start", "Começar")), DesignKit.gap(12), big("file-plus", t("New Bayesian network", "Nova rede bayesiana"), t("Nodes for chance, decisions and utilities", "Nós de probabilidade, decisão e utilidade"), true),
				DesignKit.gap(8), big("folder-open", t("Open a file…", "Abrir um arquivo…"), t("Or drop it anywhere in this window", "Ou solte-o em qualquer lugar desta janela"), false), DesignKit.gap(8),
				big("puzzle", t("Other kinds of model…", "Outros tipos de modelo…"), t("From your plug-ins, such as MEBN", "Dos seus plug-ins, como MEBN"), false), DesignKit.gap(28), DesignKit.section(t("Recent", "Recentes")), DesignKit.gap(8),
				recent("asia.net", t("Today", "Hoje")), recent("oil-wildcatter.net", t("Today", "Hoje")), recent("alarm.net", t("Yesterday", "Ontem")), recent("car_buyer.net", "Dec 18", "18 dez"), DesignKit.gap(28), DesignKit.section(t("Learn", "Aprender")), DesignKit.gap(8),
				DesignKit.link(t("Your first network, in 10 minutes", "Sua primeira rede, em 10 minutos")), DesignKit.gap(6), DesignKit.link(t("What's new in this version", "O que há de novo nesta versão")));
		JPanel grid = DesignKit.panel(new GridLayout(1, 3, 14, 0)), below = DesignKit.panel(new GridLayout(1, 3, 14, 0));
		grid.add(example("asia.net", t("Chest clinic", "Clínica torácica"), t("Is it cancer, tuberculosis or bronchitis?", "É câncer, tuberculose ou bronquite?")));
		grid.add(example("oil-wildcatter.net", t("Oil wildcatter", "Prospecção de petróleo"), t("Pay for a test before drilling?", "Pagar por um teste antes de perfurar?")));
		grid.add(example("car_buyer.net", t("Car buyer", "Compra de carro"), t("Which tests are worth their price?", "Quais testes valem o preço?")));
		below.add(example("alarm.net", "Alarm", t("What is wrong with a patient under anaesthesia?", "O que há de errado com um paciente anestesiado?")));
		below.add(example("mildew3.net", t("Mildew", "Míldio"), t("Is it worth treating the crop against mildew?", "Vale a pena tratar a lavoura contra o míldio?")));
		below.add(example("Pathfinder.net", "Pathfinder", t("Which lymph-node disease explains the findings? A large network.", "Qual doença dos linfonodos explica os achados? Uma rede grande.")));
		JPanel right = DesignKit.panel(new BorderLayout(0, 12));
		right.add(DesignKit.row(0, DesignKit.section(t("Try an example", "Experimente um exemplo")), DesignKit.push(), DesignKit.link(t("All examples…", "Todos os exemplos…"))), BorderLayout.NORTH);
		right.add(DesignKit.column(grid, DesignKit.gap(14), below));
		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.NORTH;
		c.weighty = 1;
		c.insets = new Insets(36, 0, 0, 44);
		page.add(DesignKit.fixed(left, 300), c);
		c.insets = new Insets(36, 0, 0, 0);
		page.add(DesignKit.fixed(right, 780), c);
		return page;
	}

	static JComponent big(String icon, String title, String line, boolean main) {
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), main ? DesignKit.p.accent() : DesignKit.outline(), 9);
		x.setLayout(new BorderLayout(12, 0));
		x.add(new JLabel(unbbayes.gui.SvgIcons.lucide(icon)), BorderLayout.WEST);
		x.add(DesignKit.column(DesignKit.strong(title), DesignKit.gap(2), DesignKit.caption(line)));
		return DesignKit.wide(DesignKit.pad(x, 10, 14, 10, 14));
	}

	static JComponent recent(String file, String... when) {
		return DesignKit.item(-8, unbbayes.gui.SvgIcons.lucide("folder"), file, when.length > 1 ? t(when[0], when[1]) : when[0], false);
	}

	/** An example's card: the network itself, drawn small from its file, then its name and its question. */
	static JComponent example(String file, String name, String question) {
		Mini m = new Mini(new File(nets, file));
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		x.setLayout(new BorderLayout(0, 8));
		x.add(DesignKit.pref(m, 226, 185), BorderLayout.NORTH);
		x.add(DesignKit.column(DesignKit.row(0, DesignKit.strong(name), DesignKit.push(), DesignKit.caption(m.at.size() + t(" nodes", " nós"))), DesignKit.gap(3), DesignKit.wrapped(question, 172, DesignKit.CAPTION, DesignKit.p.mutedText())));
		return DesignKit.pad(x, 10, 12, 11, 12);
	}

	/** A network drawn from the positions, the kinds and the arcs in its .net file. */
	static class Mini extends JComponent {
		final Map<String, double[]> at = new LinkedHashMap<>();
		final Map<String, NodeStyle.Kind> kind = new HashMap<>();
		final List<String[]> arcs = new ArrayList<>();

		Mini(File f) {
			try {
				String s = Files.readString(f.toPath(), java.nio.charset.StandardCharsets.ISO_8859_1);
				Matcher m = Pattern.compile("(?m)^\\s*(?:discrete\\s+|continuous\\s+)?(node|decision|utility)\\s+(\\S+)\\s*\\{(.*?)\\n\\s*\\}", Pattern.DOTALL).matcher(s);
				while (m.find()) {
					Matcher q = Pattern.compile("position\\s*=\\s*\\(\\s*(-?[\\d.]+)\\s+(-?[\\d.]+)").matcher(m.group(3));
					if (q.find()) {
						at.put(m.group(2), new double[] { Double.parseDouble(q.group(1)), Double.parseDouble(q.group(2)) });
						kind.put(m.group(2), m.group(1).equals("node") ? NodeStyle.Kind.CHANCE : m.group(1).equals("decision") ? NodeStyle.Kind.DECISION : NodeStyle.Kind.UTILITY);
					}
				}
				m = Pattern.compile("potential\\s*\\(\\s*(\\S+)\\s*\\|([^)]*)\\)").matcher(s);
				while (m.find()) {
					for (String q : m.group(2).trim().split("\\s+")) {
						if (at.containsKey(q) && at.containsKey(m.group(1))) {
							arcs.add(new String[] { q, m.group(1) });
						}
					}
				}
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			g.setColor(DesignKit.p.canvas());
			g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
			double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
			for (double[] q : at.values()) {
				x0 = Math.min(x0, q[0]);
				x1 = Math.max(x1, q[0]);
				y0 = Math.min(y0, q[1]);
				y1 = Math.max(y1, q[1]);
			}
			double kx = (getWidth() - 44) / Math.max(1, x1 - x0), ky = (getHeight() - 32) / Math.max(1, y1 - y0);
			Map<String, double[]> z = new HashMap<>();
			for (var e : at.entrySet()) {
				z.put(e.getKey(), new double[] { 22 + (e.getValue()[0] - x0) * kx, 16 + (e.getValue()[1] - y0) * ky });
			}
			g.setColor(DesignKit.p.arc());
			g.setStroke(new BasicStroke(at.size() > 60 ? .4f : 1f));
			for (String[] r : arcs) {
				g.draw(new Line2D.Double(z.get(r[0])[0], z.get(r[0])[1], z.get(r[1])[0], z.get(r[1])[1]));
			}
			double w = at.size() > 60 ? 6 : at.size() > 20 ? 10 : 18, h = w * .6;
			for (var e : z.entrySet()) {
				NodeStyle.Kind k = kind.get(e.getKey());
				Shape s = DesignKit.shape(k == NodeStyle.Kind.DECISION ? DesignKit.Kind.DECISION : k == NodeStyle.Kind.UTILITY ? DesignKit.Kind.UTILITY : DesignKit.Kind.RESIDENT, e.getValue()[0] - w / 2, e.getValue()[1] - h / 2, w, h);
				g.setColor(DesignKit.panel());
				g.fill(s);
				g.setColor(DesignKit.p.badge(k));
				g.setStroke(new BasicStroke(at.size() > 60 ? .8f : 1.4f));
				g.draw(s);
			}
		}
	}

	// ---- a network window ----

	/** Observing is undoable: the last document asked for shows evidence. */
	static boolean undo;

	/** False in a tab that has nothing to save, such as a learning tab. */
	static boolean save = true;

	/** Nothing observed yet, so there is nothing to undo. */
	static JComponent noEvidence(JComponent c) {
		undo = false;
		return c;
	}

	static JComponent document(int mode, String note, JComponent side, JComponent centre, JComponent right) {
		undo = mode == 1;
		JComponent r = DesignKit.row(8, DesignKit.segments(mode, t("Model", "Modelo"), t("Beliefs", "Crenças")), DesignKit.push(), DesignKit.menu(t("More", "Mais")),
				note != null ? disabled(mode == 1 ? DesignKit.button(t("Clear evidence", "Limpar evidências")) : DesignKit.primary(t("See beliefs", "Ver crenças"))) : mode == 0 ? CoreStatesMockups.plain ? DesignKit.button(t("See beliefs", "Ver crenças")) : DesignKit.primary(t("See beliefs", "Ver crenças")) : DesignKit.button(t("Clear evidence", "Limpar evidências")));
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(r, 8, 12, 8, 12));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		x.add(DesignKit.fixed(framed(side, 0, 1), 252), BorderLayout.WEST);
		x.add(centre);
		x.add(DesignKit.fixed(framed(right, 1, 0), 284), BorderLayout.EAST);
		return x;
	}

	/** A side panel with a line on its inner edge. */
	static JComponent framed(JComponent c, int left, int right) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(c);
		return DesignKit.edge(x, 0, left, 0, right);
	}

	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;

	static JComponent top(JComponent c) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(c, BorderLayout.NORTH);
		return DesignKit.pad(x, 14, 12, 12, 12);
	}

	static JComponent nodesSide(String sel) {
		return nodesSide(sel, List.of());
	}

	/** @param wrong the nodes whose table keeps the network from compiling: "!" stands in the place of the short name */
	static JComponent nodesSide(String sel, List<String> wrong) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (N n : ASIA) {
			JComponent row = DesignKit.item(0, DesignKit.glyph(CH), n.label(), wrong.contains(n.id) ? null : n.id, n.id.equals(sel));
			if (wrong.contains(n.id)) {
				row.add(DesignKit.text("!", Font.BOLD, 13f, DesignKit.p.warning()), BorderLayout.EAST);
			}
			c.add(row);
		}
		return top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static JComponent beliefSide(String sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("3")), DesignKit.gap(6)));
		for (N n : ASIA) {
			if (n.seen) {
				c.add(DesignKit.item(0, seenIcon(), n.label(), yes() + "   ×", false));
			}
		}
		c.addAll(List.of(DesignKit.gap(18), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (N n : ASIA) {
			if (!n.seen) {
				c.add(DesignKit.item(0, DesignKit.glyph(CH), n.label(), "  " + (n.now >= .5 ? yes() : no()) + "  " + DesignKit.percent(Math.max(n.now, 1 - n.now)), n.id.equals(sel)));
			}
		}
		return top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static Icon seenIcon() {
		return DesignKit.icon(18, 14, g -> check(g, 9, 7));
	}

	/** Evidence that the beliefs don't count yet: the same circle, empty. */
	static Icon waitingIcon() {
		return DesignKit.icon(18, 14, g -> {
			g.setColor(DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.5f));
			g.draw(new Ellipse2D.Double(3.25, 1.25, 11.5, 11.5));
		});
	}

	static void check(Graphics2D g, double x, double y) {
		g.setColor(DesignKit.p.evidence());
		g.fill(new Ellipse2D.Double(x - 6.5, y - 6.5, 13, 13));
		g.setColor(DesignKit.panel());
		g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		Path2D p = new Path2D.Double();
		p.moveTo(x - 3, y + .2);
		p.lineTo(x - .8, y + 2.4);
		p.lineTo(x + 3.2, y - 2.2);
		g.draw(p);
	}

	static JComponent modelTools() {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.row(0, DesignKit.tool(DesignKit.arrowIcon(), t("Select", "Seleção"), true), DesignKit.bar(), DesignKit.tool(DesignKit.glyph(CH), t("Chance", "Probabilidade"), false),
				DesignKit.tool(DesignKit.glyph(DesignKit.Kind.DECISION), t("Decision", "Decisão"), false), DesignKit.tool(DesignKit.glyph(DesignKit.Kind.UTILITY), t("Utility", "Utilidade"), false),
				DesignKit.tool(DesignKit.edgeIcon(), t("Arc", "Arco"), false), DesignKit.push(), DesignKit.tool(DesignKit.trashIcon(), t("Delete", "Excluir"), false)));
		DesignKit.edge(x, 0, 0, 1, 0);
		return DesignKit.pad(x, 5, 8, 5, 8);
	}

	static JComponent zoom() {
		JPanel z = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 8);
		z.setLayout(new BorderLayout());
		z.add(DesignKit.row(14, DesignKit.body("−"), DesignKit.body("+"), DesignKit.body(t("Fit", "Ajustar"))));
		return DesignKit.pad(z, 5, 14, 5, 14);
	}

	/** A canvas with the zoom control in its corner. */
	abstract static class Net extends JPanel {
		final JComponent zoom = zoom();

		Net() {
			super(null);
			add(zoom);
		}

		@Override
		public void doLayout() {
			Dimension d = zoom.getPreferredSize();
			zoom.setBounds(getWidth() - d.width - 16, getHeight() - d.height - 14, d.width, d.height);
		}

		abstract Rectangle2D box(N n);

		/** The arcs of the selected node are blue and drawn last, so they stay on top where arcs cross. */
		void arcs(Graphics2D g, String sel) {
			List<String> order = new ArrayList<>(List.of(ARCS));
			order.sort(Comparator.comparing(a -> sel != null && !sel.isEmpty() && a.contains(sel)));
			for (String a : order) {
				boolean on = sel != null && !sel.isEmpty() && a.contains(sel);
				Rectangle2D f = box(node(a.substring(0, 1))), h = box(node(a.substring(1)));
				double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), e = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
				DesignKit.arrow(g, s[0], s[1], e[0], e[1], on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 1.8f : 1.4f));
			}
		}
	}

	static JComponent modelCanvas(String sel, JComponent table) {
		return modelCanvas(sel, table, null);
	}

	/** @param line what stands above the canvas, below the tools; null for nothing */
	static JComponent modelCanvas(String sel, JComponent table, JComponent line) {
		Net c = new Net() {
			@Override
			Rectangle2D box(N n) {
				double w = Math.max(116, DesignKit.width(DesignKit.font(Font.BOLD, 13f), n.label()) + 32), h = 44, top = table == null ? 70 : 24, step = (getHeight() - 2 * top - h) / 3d;
				return new Rectangle2D.Double(getWidth() * n.x - w / 2, top + n.y * Math.min(step, 130), w, h);
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				arcs(g, sel);
				for (N n : ASIA) {
					Rectangle2D r = box(n);
					Shape s = DesignKit.shape(CH, r.getX(), r.getY(), r.getWidth(), r.getHeight());
					boolean on = n.id.equals(sel);
					if (on) {
						g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
						g.setStroke(new BasicStroke(7f));
						g.draw(s);
					}
					g.setColor(CH.fill());
					g.fill(s);
					g.setColor(on ? DesignKit.p.accent() : CH.line());
					g.setStroke(new BasicStroke(on ? 2.2f : 1.4f));
					g.draw(s);
					centre(g, n.label(), DesignKit.font(Font.BOLD, 13f), DesignKit.p.text(), r.getCenterX(), r.getY() + 19);
					centre(g, yes() + " · " + no(), DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), r.getCenterX(), r.getY() + 34);
				}
			}
		};
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(line == null ? modelTools() : DesignKit.column(modelTools(), line), BorderLayout.NORTH);
		x.add(c);
		if (table != null) {
			x.add(table, BorderLayout.SOUTH);
		}
		return x;
	}

	static void centre(Graphics2D g, String s, Font f, Color c, double x, double y) {
		g.setFont(f);
		g.setColor(c);
		g.drawString(s, (float) (x - g.getFontMetrics().getStringBounds(s, g).getWidth() / 2), (float) y);
	}

	static JComponent inspector(String title, JComponent... parts) {
		return inspector(CH, title, parts);
	}

	static JComponent inspector(DesignKit.Kind kind, String title, JComponent... parts) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(8, new JLabel(DesignKit.glyph(kind)), DesignKit.section(title), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), DesignKit.gap(14)));
		c.addAll(List.of(parts));
		return DesignKit.pad(top(DesignKit.column(c.toArray(new JComponent[0]))), 12, 14, 12, 14);
	}

	static JComponent head(String title, String link) {
		return link == null ? DesignKit.row(0, DesignKit.strong(title), DesignKit.push()) : DesignKit.row(0, DesignKit.strong(title), DesignKit.push(), DesignKit.link(link));
	}

	static JComponent nodeInspector() {
		return nodeInspector(-1);
	}

	static JComponent nodeInspector(int bad) {
		return inspector(t("Chance node", "Nó de probabilidade"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(node("D").label(), ""), DesignKit.gap(10), DesignKit.caption(t("Short name, for formulas and files", "Nome curto, para fórmulas e arquivos")), DesignKit.gap(3),
				DesignKit.field("D", ""), DesignKit.gap(18), head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6), DesignKit.row(6, DesignKit.chip(yes()), DesignKit.chip(no()), DesignKit.push()), DesignKit.gap(18),
				head(t("Depends on", "Depende de"), null), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(CH), node("B").label(), null, false), DesignKit.item(-8, DesignKit.glyph(CH), node("E").label(), null, false), DesignKit.gap(16),
				head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4), bad < 0 ? DesignKit.caption(t("2 states × 4 cases, all add up to 1", "2 estados × 4 casos, todos somam 1")) : DesignKit.text(t("! Column 3 adds up to 0.9", "! A coluna 3 soma 0,9") + "  ", Font.PLAIN, 11.5f, DesignKit.p.warning()), DesignKit.gap(8), DesignKit.row(0, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), DesignKit.gap(18),
				head(t("Appearance", "Aparência"), t("Colour and size…", "Cor e tamanho…")));
	}

	// ---- the table ----

	static JComponent tablePanel() {
		return tablePanel(-1);
	}

	/** @param bad a column that doesn't add up to 1, or -1 */
	static JComponent tablePanel(int bad) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		JLabel ok = bad < 0 ? DesignKit.text(t("✓ Every column adds up to 1", "✓ Todas as colunas somam 1"), Font.PLAIN, 12.5f, DesignKit.p.mutedText())
				: DesignKit.text(t("! Column " + (bad + 1) + " adds up to 0.9  ", "! A coluna " + (bad + 1) + " soma 0,9  "), Font.BOLD, 12.5f, DesignKit.p.warning());
		JComponent head = DesignKit.row(12, DesignKit.section(t("Table of ", "Tabela de ") + node("D").label()), ok, bad < 0 ? DesignKit.push() : DesignKit.link(t("Make it add up to 1", "Fazer somar 1")), DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		x.add(DesignKit.pad(head, 9, 14, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pref(new Cpt().bad(bad), 100, 158));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Type a number to fill in the rest of the column. Paste works from a spreadsheet.", "Digite um número para completar o resto da coluna. Você pode colar de uma planilha."))), 6, 14, 10, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	/** The table: parents as header rows, this node's states as rows, one column for each case. */
	static class Cpt extends JComponent {
		final double[] v = { .9, .8, .7, .1 };
		/** The column whose second number is wrong, or -1. */
		int bad = -1;

		Cpt bad(int column) {
			bad = column;
			return this;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			double x0 = 14, nw = 178, cw = (getWidth() - 28 - nw) / 4d, rh = 31;
			String[][] cells = { { node("B").label(), yes(), null, no(), null }, { node("E").label(), yes(), no(), yes(), no() }, { yes(), null, null, null, null }, { no(), null, null, null, null }, { t("Total", "Total"), "1", "1", "1", "1" } };
			g.setColor(DesignKit.p.tableHeader());
			g.fill(new Rectangle2D.Double(x0, 0, nw + 4 * cw, 2 * rh));
			g.fill(new Rectangle2D.Double(x0, 0, nw, 4 * rh));
			for (int r = 0; r < 5; r++) {
				for (int c = 0; c < 5; c++) {
					String s = r == 2 && c > 0 ? num(v[c - 1]) : r == 3 && c > 0 ? num(1 - v[c - 1] - (c - 1 == bad ? .1 : 0)) : r == 4 && c - 1 == bad && c > 0 ? num(.9) : cells[r][c];
					if (s == null) {
						continue;
					}
					boolean value = c > 0 && (r == 2 || r == 3);
					Font f = DesignKit.font(c == 0 && r < 4 ? Font.BOLD : Font.PLAIN, r == 4 ? 12f : 13f);
					Color k = r == 4 && c > 0 && c - 1 == bad ? DesignKit.p.warning() : r == 4 ? DesignKit.p.mutedText() : DesignKit.p.text();
					if (c == 0) {
						g.setFont(f);
						g.setColor(k);
						g.drawString(s, (float) x0 + 12, (float) (r * rh + (r == 4 ? 20 : 20.5)));
					} else {
						centre(g, s, f, k, x0 + nw + (c - 1) * cw + (r == 0 ? cw : cw / 2), r * rh + 20.5);
					}
				}
			}
			g.setColor(DesignKit.p.nodeBorder());
			g.setStroke(new BasicStroke(1f));
			for (int r = 0; r <= 4; r++) {
				g.draw(new Line2D.Double(x0, r * rh + .5, x0 + nw + 4 * cw, r * rh + .5));
			}
			for (int c = 0; c <= 4; c++) {
				g.draw(new Line2D.Double(x0 + nw + c * cw, c % 2 == 1 ? rh : 0, x0 + nw + c * cw, 4 * rh));
			}
			g.draw(new Line2D.Double(x0, 0, x0, 4 * rh));
			g.setColor(DesignKit.p.accent());
			g.setStroke(new BasicStroke(2f));
			if (bad < 0) {
				g.draw(new Rectangle2D.Double(x0 + nw + cw, 2 * rh, cw, rh));
			} else {
				g.setColor(DesignKit.p.warning());
				g.draw(new Rectangle2D.Double(x0 + nw + bad * cw, 2 * rh, cw, 2 * rh));
			}
		}

		static String num(double d) {
			return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%.1f", d);
		}
	}

	// ---- beliefs ----

	/** The compiled network: a card for each node. Bars show size, and the accent marks the most likely state. */
	static class Beliefs extends Net {
		final String sel;

		Beliefs(String sel) {
			this.sel = sel;
		}

		@Override
		Rectangle2D box(N n) {
			double w = 190, h = 78, top = 34, step = Math.min(150, (getHeight() - 2 * top - h) / 3d);
			double x = Math.max(12, Math.min(getWidth() - w - 12, getWidth() * n.x - w / 2));
			return new Rectangle2D.Double(x, top + n.y * step, w, h);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			arcs(g, sel);
			for (N n : ASIA) {
				Rectangle2D r = box(n);
				card(g, n, r, n.id.equals(sel));
			}
		}

		static void card(Graphics2D g, N n, Rectangle2D r, boolean on) {
			double x = r.getX(), y = r.getY(), w = r.getWidth();
			RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, r.getHeight(), 16, 16);
			if (on) {
				g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
				g.setStroke(new BasicStroke(7f));
				g.draw(s);
			}
			g.setColor(DesignKit.panel());
			g.fill(s);
			Color ev = DesignKit.p.evidence();
			if (n.seen) {
				Shape old = g.getClip();
				g.clip(s);
				g.setColor(DesignKit.alpha(ev, 28));
				g.fill(new Rectangle2D.Double(x, y + 33, w, 20));
				g.setClip(old);
			}
			g.setColor(on ? DesignKit.p.accent() : n.seen ? ev : DesignKit.outline());
			g.setStroke(new BasicStroke(on || n.seen ? 2.2f : 1.2f));
			g.draw(s);
			g.setColor(DesignKit.p.text());
			g.setFont(DesignKit.font(Font.BOLD, 12.5f));
			g.drawString(n.label(), (float) x + 12, (float) y + 20);
			if (n.seen) {
				check(g, x + w - 16, y + 16);
			}
			g.setColor(DesignKit.p.divider());
			g.fill(new Rectangle2D.Double(x + 1, y + 31, w - 2, 1));
			double bw = 66;
			for (int i = 0; i < 2; i++) {
				double by = y + 33 + i * 20, v = i == 0 ? n.now : DesignKit.rest(n.now);
				boolean most = v >= .5;
				g.setFont(DesignKit.font(n.seen && i == 0 ? Font.BOLD : Font.PLAIN, 12f));
				g.setColor(n.seen && i == 1 ? DesignKit.p.mutedText() : DesignKit.p.text());
				g.drawString(i == 0 ? yes() : no(), (float) x + 12, (float) by + 14);
				String q = DesignKit.percent(v);
				g.drawString(q, (float) (x + w - bw - 22 - g.getFontMetrics().getStringBounds(q, g).getWidth()), (float) by + 14);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, bw, 6, 6, 6));
				if (v > .0005) {
					g.setColor(n.seen ? ev : DesignKit.bar(most));
					g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, Math.max(3, bw * v), 6, 6, 6));
				}
			}
		}
	}

	static JComponent evidenceInspector() {
		N n = node("L");
		return inspector(n.label(), DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), DesignKit.gap(8), new Change(n), DesignKit.gap(8),
				DesignKit.wrapped(t("The 3 observations raised <b>yes</b> from 5.5% to 44.4%.", "As 3 observações aumentaram <b>sim</b> de 5,5% para 44,4%."), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(22),
				DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), DesignKit.gap(6), radio(t("Nothing yet", "Nada ainda"), true), radio(t("It is ", "É ") + yes(), false), radio(t("It is ", "É ") + no(), false), radio(t("Uncertain evidence…", "Evidência incerta…"), false), DesignKit.gap(10),
				DesignKit.wrapped(t("On the canvas, click a state to observe it, and click it again to take it back.", "Na rede, clique em um estado para observá-lo e clique de novo para desfazer."), 186, 11.5f, DesignKit.p.mutedText()), DesignKit.gap(22),
				head(t("Depends on", "Depende de"), t("Edit in Model", "Editar no Modelo")), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(CH), node("S").label(), yes() + "  " + DesignKit.percent(node("S").now), false));
	}

	static JComponent radio(String s, boolean on) {
		JRadioButton b = new JRadioButton(s, on);
		b.setOpaque(false);
		b.setFont(DesignKit.font(Font.PLAIN, 13f));
		return DesignKit.row(0, b, DesignKit.push());
	}

	/** Each state's probability now, with a line where it was before any evidence. */
	static class Change extends JComponent {
		final N n;

		Change(N n) {
			this.n = n;
			setPreferredSize(new Dimension(250, 86));
			setMaximumSize(new Dimension(1000, 86));
			setAlignmentX(0);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			double w = getWidth() - 2;
			for (int i = 0; i < 2; i++) {
				double y = i * 32, v = i == 0 ? n.now : DesignKit.rest(n.now), b = i == 0 ? n.prior : 1 - n.prior;
				g.setFont(DesignKit.font(v >= .5 ? Font.BOLD : Font.PLAIN, 13f));
				g.setColor(DesignKit.p.text());
				g.drawString(i == 0 ? yes() : no(), 0f, (float) y + 12);
				String s = DesignKit.percent(v);
				g.drawString(s, (float) (w - g.getFontMetrics().getStringBounds(s, g).getWidth()), (float) y + 12);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(0, y + 18, w, 7, 7, 7));
				g.setColor(DesignKit.bar(v >= .5));
				g.fill(new RoundRectangle2D.Double(0, y + 18, w * v, 7, 7, 7));
				g.setColor(DesignKit.p.text());
				g.fill(new Rectangle2D.Double(w * b - 1, y + 15, 2, 13));
			}
			g.fill(new Rectangle2D.Double(1, 71, 2, 11));
			g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(t("before any evidence", "antes das evidências"), 9f, 81f);
		}
	}

	// ---- decisions ----

	static final DesignKit.Kind DE = DesignKit.Kind.DECISION, UT = DesignKit.Kind.UTILITY;

	/**
	 * oil-wildcatter.net with nothing decided. The test's own numbers are final. What comes after it is shown as it is if
	 * she tests, the best choice: the results' probabilities with Test = yes, and Drill's best choice for each result (the
	 * numbers of Drill with Test = yes and that result). A row of Drill is a result, its expected value and the choice.
	 */
	record O(String id, String en, String pt, DesignKit.Kind kind, double x, double y, Object[][] rows) {
		String label() {
			return t(en, pt);
		}
	}

	static List<O> oil() {
		return List.of(new O("Oil", "Amount of oil", "Quantidade de petróleo", CH, .17, 0, new Object[][] { { t("dry", "seco"), .5 }, { t("wet", "molhado"), .3 }, { t("soaking", "encharcado"), .2 } }),
				new O("Test", "Seismic test?", "Teste sísmico?", DE, .52, 0, new Object[][] { { yes(), 22.5 }, { no(), 20. } }), new O("Cost", "Cost of the test", "Custo do teste", UT, .855, 0, null),
				new O("Seismic", "Seismic structure", "Estrutura sísmica", CH, .43, 1, new Object[][] { { t("closed", "fechada"), .24 }, { t("open", "aberta"), .35 }, { t("diffuse", "difusa"), .41 } }),
				new O("Drill", "Drill?", "Perfurar?", DE, .81, 1, new Object[][] { { t("closed", "fechada"), 77.5, yes() }, { t("open", "aberta"), 22.857, yes() }, { t("diffuse", "difusa"), -10., no() } }), new O("Payoff", "Payoff of drilling", "Ganho com a perfuração", UT, .17, 2, null));
	}

	static final String[][] OIL_ARCS = { { "Oil", "Seismic" }, { "Oil", "Payoff" }, { "Test", "Seismic" }, { "Test", "Cost" }, { "Test", "Drill" }, { "Seismic", "Drill" }, { "Drill", "Payoff" } };

	static String value(double v) {
		return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%.1f", v);
	}

	static class Oil extends Net {
		@Override
		Rectangle2D box(N n) {
			throw new UnsupportedOperationException();
		}

		Rectangle2D at(O o) {
			double w = o.kind == UT ? 176 : o.id.equals("Drill") ? DesignKit.pt ? 246 : 232 : DesignKit.pt ? 212 : 196, h = o.kind == UT ? 74 : 38 + o.rows.length * 20, step = (getHeight() - 250) / 2d;
			return new Rectangle2D.Double(getWidth() * o.x - w / 2, 50 + o.y * step + (o.kind == UT ? 4 : 0), w, h);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			Map<String, Rectangle2D> z = new HashMap<>();
			for (O o : oil()) {
				z.put(o.id, at(o));
			}
			for (String[] a : OIL_ARCS) {
				Rectangle2D f = z.get(a[0]), h = z.get(a[1]);
				double[] p = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), e = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
				if (a[1].equals("Payoff")) { // meet the diamond, not its box
					double dx = f.getCenterX() - h.getCenterX(), dy = f.getCenterY() - h.getCenterY(), k = 1 / (Math.abs(dx) / (h.getWidth() / 2) + Math.abs(dy) / (h.getHeight() / 2));
					e = new double[] { h.getCenterX() + dx * k, h.getCenterY() + dy * k };
				}
				boolean on = a[0].equals("Test") || a[1].equals("Test");
				DesignKit.arrow(g, p[0], p[1], e[0], e[1], on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 1.8f : 1.4f));
			}
			for (O o : oil()) {
				Rectangle2D r = z.get(o.id);
				if (o.kind == UT) {
					Shape s = DesignKit.shape(UT, r.getX(), r.getY(), r.getWidth(), r.getHeight());
					g.setColor(UT.fill());
					g.fill(s);
					g.setColor(UT.line());
					g.setStroke(new BasicStroke(1.4f));
					g.draw(s);
					centre(g, o.label(), DesignKit.font(Font.BOLD, 12f), DesignKit.p.text(), r.getCenterX(), r.getCenterY() + 4);
				} else {
					card(g, o, r, o.id.equals("Test"));
				}
			}
		}

		static void card(Graphics2D g, O o, Rectangle2D r, boolean on) {
			boolean de = o.kind == DE;
			double x = r.getX(), y = r.getY(), w = r.getWidth(), arc = de ? 4 : 16;
			RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, r.getHeight(), arc, arc);
			if (on) {
				g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
				g.setStroke(new BasicStroke(7f));
				g.draw(s);
			}
			g.setColor(DesignKit.panel());
			g.fill(s);
			g.setColor(on ? DesignKit.p.accent() : de ? DE.line() : DesignKit.outline());
			g.setStroke(new BasicStroke(on ? 2.2f : de ? 1.4f : 1.2f));
			g.draw(s);
			g.setColor(DesignKit.p.text());
			g.setFont(DesignKit.font(Font.BOLD, 12.5f));
			g.drawString(o.label(), (float) x + 12, (float) y + 20);
			boolean policy = o.rows[0].length > 2, after = o.id.equals("Seismic");
			if (de || after) {
				g.setFont(DesignKit.font(Font.PLAIN, 11f));
				g.setColor(DesignKit.p.mutedText());
				String q = policy ? t("best choice for each result", "melhor escolha por resultado") : after ? t("if you test", "se testar") : t("expected value", "valor esperado");
				g.drawString(q, (float) (x + w - 12 - g.getFontMetrics().getStringBounds(q, g).getWidth()), (float) y + 20);
			}
			g.setColor(DesignKit.p.divider());
			g.fill(new Rectangle2D.Double(x + 1, y + 31, w - 2, 1));
			double top = -1e9, bw = 66;
			for (Object[] q : o.rows) {
				top = Math.max(top, (Double) q[1]);
			}
			for (int i = 0; i < o.rows.length; i++) {
				double by = y + 33 + i * 20, v = (Double) o.rows[i][1];
				boolean most = v == top;
				g.setFont(DesignKit.font(de && most && !policy ? Font.BOLD : Font.PLAIN, 12f));
				g.setColor(DesignKit.p.text());
				g.drawString((String) o.rows[i][0], (float) x + 12, (float) by + 14);
				String q = de ? value(v) : DesignKit.percent(v);
				double right = de ? x + w - 12 : x + w - bw - 22;
				g.drawString(q, (float) (right - g.getFontMetrics().getStringBounds(q, g).getWidth()), (float) by + 14);
				if (policy) {
					g.setFont(DesignKit.font(Font.BOLD, 12f));
					g.drawString((String) o.rows[i][2], (float) x + 106, (float) by + 14);
					continue;
				}
				if (de) {
					if (most) {
						g.setFont(DesignKit.font(Font.BOLD, 11f));
						g.setColor(DesignKit.p.accent());
						g.drawString(t("best choice", "melhor escolha"), (float) x + 48, (float) by + 14);
					}
					continue;
				}
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, bw, 6, 6, 6));
				g.setColor(DesignKit.bar(most));
				g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, bw * v, 6, 6, 6));
			}
		}
	}

	static JComponent oilSide() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("0")), DesignKit.gap(6),
				DesignKit.wrapped(t("Click a state on the canvas to say what you observed or decided.", "Clique em um estado na rede para dizer o que observou ou decidiu."), 165, 12f, DesignKit.p.mutedText()), DesignKit.gap(18), DesignKit.section(t("Decisions", "Decisões")), DesignKit.gap(6)));
		for (O o : oil()) {
			if (o.kind == DE) {
				c.add(DesignKit.item(0, DesignKit.glyph(DE), o.label(), o.rows[0].length > 2 ? t("depends", "depende") : yes() + "  " + value((Double) o.rows[0][1]), o.id.equals("Test")));
			}
		}
		c.addAll(List.of(DesignKit.gap(18), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8), DesignKit.item(0, DesignKit.glyph(CH), t("Amount of oil", "Quant. de petróleo"), t("dry", "seco") + "  " + DesignKit.percent(.5), false),
				DesignKit.item(0, DesignKit.glyph(CH), t("Seismic struct…", "Estrut. sísm…"), t("diffuse", "difusa") + "  " + DesignKit.percent(.41), false), DesignKit.item(0, DesignKit.glyph(UT), t("Cost of the test", "Custo do teste"), null, false),
				DesignKit.item(0, DesignKit.glyph(UT), t("Payoff of drilling", "Ganho com a perfuração"), null, false)));
		return top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static JComponent decisionInspector() {
		return inspector(DE, t("Seismic test?", "Teste sísmico?"), DesignKit.strong(t("Best choice: yes", "Melhor escolha: sim")), DesignKit.gap(4),
				DesignKit.wrapped(t("Expected value <b>22.5</b> with the test and <b>20.0</b> without it. Testing first is worth 2.5 more.", "Valor esperado de <b>22,5</b> com o teste e <b>20,0</b> sem ele. Testar antes vale 2,5 a mais."), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(6),
				DesignKit.wrapped(t("Both assume the best choice in&nbsp;<b>Drill?</b> afterwards. The nodes that come later show what happens if you test.", "Os dois supõem a melhor escolha em <b>Perfurar?</b> depois. Os nós seguintes mostram o que acontece se testar."), 186, 11.5f, DesignKit.p.mutedText()), DesignKit.gap(22),
				DesignKit.strong(t("What did you decide?", "O que você decidiu?")), DesignKit.gap(6), radio(t("Nothing yet", "Nada ainda"), true), radio(yes(), false), radio(no(), false), DesignKit.gap(18), head(t("Known when deciding", "Conhecido ao decidir"), t("Edit in Model", "Editar no Modelo")), DesignKit.gap(6),
				DesignKit.caption(t("Nothing: this decision comes first.", "Nada: esta decisão vem primeiro.")), DesignKit.gap(18), DesignKit.strong(t("Leads to", "Leva a")), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(CH), t("Seismic structure", "Estrutura sísmica"), null, false),
				DesignKit.item(-8, DesignKit.glyph(DE), t("Drill?", "Perfurar?"), null, false), DesignKit.item(-8, DesignKit.glyph(UT), t("Cost of the test", "Custo do teste"), null, false));
	}

	// ---- states and appearance ----

	static Icon grip() {
		return DesignKit.icon(8, 14, g -> {
			g.setColor(DesignKit.p.mutedText());
			for (int i = 0; i < 6; i++) {
				g.fill(new Ellipse2D.Double(1 + (i % 2) * 4, 2 + (i / 2) * 4, 2, 2));
			}
		});
	}

	static JComponent stateRow(String s) {
		JPanel x = DesignKit.panel(new BorderLayout(8, 0));
		x.add(new JLabel(grip()), BorderLayout.WEST);
		x.add(DesignKit.field(s, ""));
		x.add(DesignKit.text("×", Font.PLAIN, 16f, DesignKit.p.mutedText()), BorderLayout.EAST);
		return DesignKit.wide(x);
	}

	static JComponent swatches() {
		Color[] c = { CH.fill(), new Color(0xDCEBFF), new Color(0xDDF5E3), new Color(0xFDE2E1), new Color(0xEDE4FF), new Color(0xE5E9EF) };
		return new JLabel(DesignKit.icon(200, 30, g -> {
			for (int i = 0; i < c.length; i++) {
				Shape s = new RoundRectangle2D.Double(3 + i * 33, 3, 24, 24, 8, 8);
				g.setColor(c[i]);
				g.fill(s);
				g.setColor(i == 0 ? DesignKit.p.accent() : DesignKit.outline());
				g.setStroke(new BasicStroke(i == 0 ? 2.4f : 1f));
				g.draw(s);
			}
		}));
	}

	static JComponent statesInspector() {
		JCheckBox fit = new JCheckBox(t("Size follows the name", "Tamanho segue o nome"), true);
		fit.setOpaque(false);
		fit.setFont(DesignKit.font(Font.PLAIN, 13f));
		return inspector(t("Chance node", "Nó de probabilidade"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(node("X").label(), ""), DesignKit.gap(18), head(t("States", "Estados"), t("Done", "Pronto")), DesignKit.gap(8), stateRow(yes()), DesignKit.gap(6), stateRow(no()), DesignKit.gap(10),
				DesignKit.row(0, DesignKit.button(t("Add a state", "Adicionar estado")), DesignKit.push()), DesignKit.gap(8), DesignKit.wrapped(t("Drag to change the order. The table follows.", "Arraste para mudar a ordem. A tabela acompanha."), 186, 11.5f, DesignKit.p.mutedText()), DesignKit.gap(20),
				head(t("Appearance", "Aparência"), t("Done", "Pronto")), DesignKit.gap(8), DesignKit.row(0, swatches(), DesignKit.push()), DesignKit.gap(4), DesignKit.row(0, DesignKit.link(t("Another colour…", "Outra cor…")), DesignKit.push()), DesignKit.gap(8), DesignKit.row(0, fit, DesignKit.push()), DesignKit.gap(18),
				head(t("Notes", "Notas"), t("Edit…", "Editar…")), DesignKit.gap(4), DesignKit.caption(t("What this node means, for other people", "O que este nó significa, para outras pessoas")));
	}

	// ---- uncertain evidence ----

	static JComponent likelihood(String s, int v) {
		JSlider x = new JSlider(0, 100, v);
		x.setOpaque(false);
		return DesignKit.column(DesignKit.row(0, DesignKit.body(t("If it is ", "Se for ") + s), DesignKit.push(), DesignKit.fixed(DesignKit.field(v + "%", ""), 58)), x);
	}

	static JComponent uncertainInspector() {
		return inspector(node("L").label(), DesignKit.strong(t("Uncertain evidence", "Evidência incerta")), DesignKit.gap(6), DesignKit.wrapped(t("You saw a sign that isn't conclusive. How often would you see it?", "Você viu um sinal que não é conclusivo. Com que frequência o veria?"), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(14),
				likelihood(yes(), 80), DesignKit.gap(12), likelihood(no(), 20), DesignKit.gap(12), DesignKit.wrapped(t("This sign is <b>4 times</b> as likely if it is yes. Only this ratio matters, so the two needn't add up to 100%.", "Este sinal é <b>4 vezes</b> mais provável se for sim. Só essa razão importa, então os dois não precisam somar 100%."), 186, 11.5f, DesignKit.p.mutedText()),
				DesignKit.gap(16), DesignKit.row(8, DesignKit.primary(t("Apply", "Aplicar")), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.push()));
	}

	// ---- options ----

	static JComponent algorithm(String name, String line, boolean on) {
		JRadioButton b = new JRadioButton("", on);
		b.setOpaque(false);
		JPanel x = new DesignKit.Rounded(on ? DesignKit.p.selectionFill() : null, null, 8);
		x.setLayout(new BorderLayout(4, 0));
		x.add(b, BorderLayout.WEST);
		x.add(DesignKit.column(DesignKit.strong(name), DesignKit.gap(1), DesignKit.caption(line)));
		return DesignKit.wide(DesignKit.pad(x, 7, 8, 7, 8));
	}

	static JComponent box(String s, boolean on) {
		JCheckBox b = new JCheckBox(s, on);
		b.setOpaque(false);
		b.setFont(DesignKit.font(Font.PLAIN, 13f));
		return DesignKit.row(0, b, DesignKit.push());
	}

	static JComponent options() {
		JComponent back = app(1, document(0, null, nodesSide("D"), modelCanvas("D", null), nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%");
		JComponent list = DesignKit.column(DesignKit.item(0, null, t("Calculation", "Cálculo"), null, true), DesignKit.item(0, null, t("Tables", "Tabelas"), null, false), DesignKit.item(0, null, t("Nodes and names", "Nós e nomes"), null, false), DesignKit.item(0, null, t("Log", "Registro"), null, false));
		JComponent page = DesignKit.column(DesignKit.section(t("How should beliefs be calculated?", "Como calcular as crenças?")), DesignKit.gap(10), algorithm(t("Junction tree", "Árvore de junção"), t("Exact. The right choice for most networks.", "Exato. A escolha certa para a maioria das redes."), true), DesignKit.gap(4),
				algorithm(t("Likelihood weighting", "Ponderação por verossimilhança"), t("Approximate, for networks too large for exact answers. From a plug-in.", "Aproximado, para redes grandes demais para respostas exatas. De um plug-in."), false), DesignKit.gap(4),
				algorithm("Gibbs", t("Approximate, by sampling. From a plug-in.", "Aproximado, por amostragem. De um plug-in."), false), DesignKit.gap(20), DesignKit.section(t("Junction tree settings", "Opções da árvore de junção")), DesignKit.gap(6),
				box(t("Allow target probabilities as evidence (soft evidence)", "Permitir probabilidades-alvo como evidência (soft evidence)"), false), DesignKit.gap(4), box(t("Show the junction tree after compiling", "Mostrar a árvore de junção ao compilar"), false));
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.row(0, DesignKit.text(t("Options", "Opções"), Font.BOLD, 16f, DesignKit.p.text()), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 14, 20, 12, 18), BorderLayout.NORTH);
		JPanel l = DesignKit.panel(new BorderLayout());
		l.add(list, BorderLayout.NORTH);
		d.add(DesignKit.fixed(DesignKit.pad(l, 4, 12, 4, 8), 170), BorderLayout.WEST);
		JPanel q = DesignKit.panel(new BorderLayout());
		q.add(page, BorderLayout.NORTH);
		d.add(DesignKit.pad(q, 4, 14, 4, 20));
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.link(t("Restore defaults", "Restaurar padrões")), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK")), 12, 22, 16, 20), BorderLayout.SOUTH);
		JPanel shade = new JPanel(new GridBagLayout()) {
			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(new Color(0, 0, 0, 90));
				g.fillRect(0, 0, getWidth(), getHeight());
			}
		};
		shade.setOpaque(false);
		shade.add(DesignKit.pref(d, 700, 470));
		JPanel x = new JPanel(null) {
			@Override
			public boolean isOptimizedDrawingEnabled() {
				return false;
			}

			@Override
			public void doLayout() {
				for (Component c : getComponents()) {
					c.setBounds(0, 0, getWidth(), getHeight());
				}
			}
		};
		x.add(shade);
		x.add(back);
		return x;
	}
}
