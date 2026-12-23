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
 * 4.50.0 gives for asia.net, with no evidence and with X, D and A observed as yes.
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
			s.put("04-beliefs", () -> app(1, document(1, null, beliefSide("L"), new Beliefs("L"), evidenceInspector()), t("Junction tree · updated in 0.02 s", "Árvore de junção · atualizado em 0,02 s"), "100%"));
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), W, H, new File(a[0], k + ".png"));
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
		JMenuBar bar = new JMenuBar();
		for (String s : new String[] { t("File", "Arquivo"), t("Edit", "Editar"), t("View", "Exibir"), t("Window", "Janela"), "Plugins", t("Help", "Ajuda") }) {
			bar.add(new JMenu(s));
		}
		JComponent tools = DesignKit.row(2, act("file-plus", t("New", "Novo"), true), act("folder-open", t("Open…", "Abrir…"), true), act("save", t("Save", "Salvar"), tab > 0), DesignKit.bar(),
				act("undo-2", t("Undo", "Desfazer"), false), redo(), DesignKit.push(), act("search", t("Search commands…", "Buscar comandos…"), true), DesignKit.bar(), act("sun", "", true), act("circle-question-mark", "", true));
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.edge(bar, 0, 0, 1, 0), BorderLayout.NORTH);
		head.add(DesignKit.pad(tools, 4, 6, 4, 6));
		head.add(docTabs(tab, t("Start", "Início"), "asia.net", "oil-wildcatter.net"), BorderLayout.SOUTH);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(head, BorderLayout.NORTH);
		x.add(content);
		x.add(DesignKit.status(status, zoom), BorderLayout.SOUTH);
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
		JPanel grid = DesignKit.panel(new GridLayout(2, 3, 14, 14));
		grid.add(example("asia.net", t("Chest clinic", "Clínica torácica"), t("Is it cancer, tuberculosis or bronchitis?", "É câncer, tuberculose ou bronquite?")));
		grid.add(example("oil-wildcatter.net", t("Oil wildcatter", "Prospecção de petróleo"), t("Pay for a test before drilling?", "Pagar por um teste antes de perfurar?")));
		grid.add(example("car_buyer.net", t("Car buyer", "Compra de carro"), t("Which tests are worth their price?", "Quais testes valem o preço?")));
		grid.add(example("alarm.net", "Alarm", t("Watching over a patient in surgery", "Acompanhar um paciente em cirurgia")));
		grid.add(example("mildew3.net", t("Mildew", "Míldio"), t("When to treat a field of wheat", "Quando tratar um campo de trigo")));
		grid.add(example("Pathfinder.net", "Pathfinder", t("A large network for a diagnosis", "Uma rede grande para um diagnóstico")));
		JPanel right = DesignKit.panel(new BorderLayout(0, 12));
		right.add(DesignKit.row(0, DesignKit.section(t("Try an example", "Experimente um exemplo")), DesignKit.push(), DesignKit.link(t("All examples…", "Todos os exemplos…"))), BorderLayout.NORTH);
		right.add(grid);
		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.NORTH;
		c.weighty = 1;
		c.insets = new Insets(36, 0, 0, 44);
		page.add(DesignKit.fixed(left, 300), c);
		c.insets = new Insets(36, 0, 0, 0);
		page.add(DesignKit.pref(right, 780, 540), c);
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
		x.add(m);
		x.add(DesignKit.column(DesignKit.row(0, DesignKit.strong(name), DesignKit.push(), DesignKit.caption(m.at.size() + t(" nodes", " nós"))), DesignKit.gap(3), DesignKit.caption(question)), BorderLayout.SOUTH);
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

	static JComponent document(int mode, String note, JComponent side, JComponent centre, JComponent right) {
		JComponent r = DesignKit.row(8, DesignKit.segments(mode, t("Model", "Modelo"), t("Beliefs", "Crenças")), DesignKit.push(), DesignKit.menu(t("More", "Mais")),
				mode == 0 ? DesignKit.primary(t("Compile", "Compilar")) : DesignKit.button(t("Clear evidence", "Limpar evidências")));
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
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (N n : ASIA) {
			c.add(DesignKit.item(0, DesignKit.glyph(CH), n.label(), n.id, n.id.equals(sel)));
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

		void arcs(Graphics2D g) {
			for (String a : ARCS) {
				Rectangle2D f = box(node(a.substring(0, 1))), h = box(node(a.substring(1)));
				double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), e = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
				DesignKit.arrow(g, s[0], s[1], e[0], e[1], DesignKit.p.arc(), new BasicStroke(1.4f));
			}
		}
	}

	static JComponent modelCanvas(String sel, JComponent table) {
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
				arcs(g);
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
		x.add(modelTools(), BorderLayout.NORTH);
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
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(8, glyphLabel(), DesignKit.section(title), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), DesignKit.gap(14)));
		c.addAll(List.of(parts));
		return DesignKit.pad(top(DesignKit.column(c.toArray(new JComponent[0]))), 12, 14, 12, 14);
	}

	static JLabel glyphLabel() {
		return new JLabel(DesignKit.glyph(CH));
	}

	static JComponent head(String title, String link) {
		return link == null ? DesignKit.row(0, DesignKit.strong(title), DesignKit.push()) : DesignKit.row(0, DesignKit.strong(title), DesignKit.push(), DesignKit.link(link));
	}

	static JComponent nodeInspector() {
		return inspector(t("Chance node", "Nó de probabilidade"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(node("D").label(), ""), DesignKit.gap(10), DesignKit.caption(t("Short name, for formulas and files", "Nome curto, para fórmulas e arquivos")), DesignKit.gap(3),
				DesignKit.field("D", ""), DesignKit.gap(18), head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6), DesignKit.row(6, DesignKit.chip(yes()), DesignKit.chip(no()), DesignKit.push()), DesignKit.gap(18),
				head(t("Depends on", "Depende de"), null), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(CH), node("B").label(), null, false), DesignKit.item(-8, DesignKit.glyph(CH), node("E").label(), null, false), DesignKit.gap(16),
				head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4), DesignKit.caption(t("2 states × 4 cases, all add up to 1", "2 estados × 4 casos, todos somam 1")), DesignKit.gap(8), DesignKit.row(0, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), DesignKit.gap(18),
				head(t("Appearance", "Aparência"), t("Colour and size…", "Cor e tamanho…")));
	}

	// ---- the table ----

	static JComponent tablePanel() {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		JLabel ok = DesignKit.text(t("✓ Every column adds up to 1", "✓ Todas as colunas somam 1"), Font.PLAIN, 12.5f, DesignKit.p.mutedText());
		JComponent head = DesignKit.row(12, DesignKit.section(t("Table of ", "Tabela de ") + node("D").label()), ok, DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		x.add(DesignKit.pad(head, 9, 14, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pref(new Cpt(), 100, 158));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Type a number to fill in the rest of the column. Paste works from a spreadsheet.", "Digite um número para completar o resto da coluna. Você pode colar de uma planilha."))), 6, 14, 10, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	/** The table: parents as header rows, this node's states as rows, one column for each case. */
	static class Cpt extends JComponent {
		final double[] v = { .9, .8, .7, .1 };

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
					String s = r == 2 && c > 0 ? num(v[c - 1]) : r == 3 && c > 0 ? num(1 - v[c - 1]) : cells[r][c];
					if (s == null) {
						continue;
					}
					boolean value = c > 0 && (r == 2 || r == 3);
					Font f = DesignKit.font(c == 0 && r < 4 ? Font.BOLD : Font.PLAIN, r == 4 ? 12f : 13f);
					Color k = r == 4 ? DesignKit.p.mutedText() : DesignKit.p.text();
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
			g.draw(new Rectangle2D.Double(x0 + nw + cw, 2 * rh, cw, rh));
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
			arcs(g);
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
				double by = y + 33 + i * 20, v = i == 0 ? n.now : 1 - n.now;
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
				double y = i * 32, v = i == 0 ? n.now : 1 - n.now, b = i == 0 ? n.prior : 1 - n.prior;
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
}
