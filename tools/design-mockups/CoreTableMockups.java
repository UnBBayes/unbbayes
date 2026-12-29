import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * Core 5.0, parts 4 and 5: the table under the network for each kind of node, what it says about a number that it can't
 * use, and the first look at <i>Beliefs</i>. The numbers are those of oil-wildcatter.net and asia.net.
 */
class CoreTableMockups {
	private CoreTableMockups() {
	}

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static void add(Map<String, Supplier<JComponent>> s) {
		s.put("31-fill", CoreTableMockups::fill);
		s.put("32-not-a-number", CoreTableMockups::notANumber);
		s.put("33-utility-table", CoreTableMockups::utility);
		s.put("34-decision-options", CoreTableMockups::decision);
		s.put("35-no-evidence", CoreTableMockups::noEvidence);
		s.put("36-compiling", CoreTableMockups::compiling);
	}

	static final DesignKit.Kind CH = CoreMockups.CH, DE = CoreMockups.DE, UT = CoreMockups.UT;

	static CoreMockups.O oil(String id) {
		return CoreMockups.oil().stream().filter(o -> o.id().equals(id)).findFirst().orElseThrow();
	}

	/** oil-wildcatter.net in Model. */
	static class OilModel extends JComponent {
		final String sel;

		OilModel(String sel) {
			this.sel = sel;
		}

		Rectangle2D at(CoreMockups.O o) {
			double h = o.kind() == UT ? 62 : 44, w = Math.max(116, DesignKit.width(DesignKit.font(Font.BOLD, 13f), o.label()) + (o.kind() == UT ? 74 : 32)), step = (getHeight() - 48 - 62) / 2d;
			return new Rectangle2D.Double(getWidth() * o.x() - w / 2, 24 + o.y() * step + (62 - h) / 2, w, h);
		}

		static double[] edge(CoreMockups.O o, Rectangle2D r, Rectangle2D to) {
			if (o.kind() != UT) {
				return DesignKit.leave(r, to.getCenterX(), to.getCenterY());
			}
			double dx = to.getCenterX() - r.getCenterX(), dy = to.getCenterY() - r.getCenterY(), k = 1 / (Math.abs(dx) / (r.getWidth() / 2) + Math.abs(dy) / (r.getHeight() / 2));
			return new double[] { r.getCenterX() + dx * k, r.getCenterY() + dy * k };
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			for (String[] a : CoreMockups.OIL_ARCS) {
				Rectangle2D f = at(oil(a[0])), h = at(oil(a[1]));
				double[] p = edge(oil(a[0]), f, h), e = edge(oil(a[1]), h, f);
				boolean on = a[0].equals(sel) || a[1].equals(sel);
				DesignKit.arrow(g, p[0], p[1], e[0], e[1], on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 1.8f : 1.4f));
			}
			for (CoreMockups.O o : CoreMockups.oil()) {
				Rectangle2D r = at(o);
				Shape s = DesignKit.shape(o.kind(), r.getX(), r.getY(), r.getWidth(), r.getHeight());
				boolean on = o.id().equals(sel);
				if (on) {
					g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
					g.setStroke(new BasicStroke(7f));
					g.draw(s);
				}
				g.setColor(o.kind().fill());
				g.fill(s);
				g.setColor(on ? DesignKit.p.accent() : o.kind().line());
				g.setStroke(new BasicStroke(on ? 2.2f : 1.4f));
				g.draw(s);
				boolean two = o.kind() != UT;
				CoreMockups.centre(g, o.label(), DesignKit.font(Font.BOLD, two ? 13f : 12f), DesignKit.p.text(), r.getCenterX(), r.getCenterY() + (two ? -3 : 4));
				if (two) {
					CoreMockups.centre(g, states(o.id()), DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), r.getCenterX(), r.getCenterY() + 12);
				}
			}
		}
	}

	static String[] of(String id) {
		return id.equals("Oil") ? new String[] { t("dry", "seco"), t("wet", "molhado"), t("soaking", "encharcado") } : id.equals("Seismic") ? new String[] { t("closed", "fechada"), t("open", "aberta"), t("diffuse", "difusa") }
				: new String[] { CoreMockups.yes(), CoreMockups.no() };
	}

	static String states(String id) {
		return String.join(" · ", of(id));
	}

	/** Up to four decimals, in the language's own format. */
	static String num(double v) {
		String s = String.format(Locale.US, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
		return (DesignKit.pt ? s.replace('.', ',') : s).replace('-', '−');
	}

	/** A table: a header row for each parent, a row for each state, a column for each case. */
	static class Grid extends JComponent {
		static final double RH = 29, NW = 178;
		final String[] parents, rows;
		final double[][] v;
		/** The selected cell; a column that doesn't add up, or -1; whether there is a row of totals. */
		final int row, column, bad;
		final boolean total;

		Grid(String[] parents, String[] rows, double[][] v, int row, int column, int bad, boolean total) {
			this.parents = parents;
			this.rows = rows;
			this.v = v;
			this.row = row;
			this.column = column;
			this.bad = bad;
			this.total = total;
		}

		int high() {
			return (int) ((parents.length + rows.length + (total ? 1 : 0)) * RH) + 2;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			int n = v[0].length, top = parents.length, all = top + rows.length;
			double x0 = 14, cw = Math.min(150, (getWidth() - 28 - NW) / n), right = x0 + NW + n * cw;
			g.setColor(DesignKit.p.tableHeader());
			g.fill(new Rectangle2D.Double(x0, 0, NW + n * cw, top * RH));
			g.fill(new Rectangle2D.Double(x0, 0, NW, all * RH));
			g.setStroke(new BasicStroke(1f));
			int span = n;
			for (int r = 0; r < top; r++) {
				String[] s = of(parents[r]);
				span /= s.length;
				name(g, oil(parents[r]).label(), r, DesignKit.p.text(), Font.BOLD);
				for (int c = 0; c < n; c += span) {
					CoreMockups.centre(g, s[c / span % s.length], DesignKit.font(Font.PLAIN, 13f), DesignKit.p.text(), x0 + NW + (c + span / 2d) * cw, r * RH + 19.5);
					g.setColor(DesignKit.p.nodeBorder());
					g.draw(new Line2D.Double(x0 + NW + c * cw, r * RH, x0 + NW + c * cw, all * RH));
				}
			}
			for (int r = 0; r < rows.length; r++) {
				name(g, rows[r], top + r, DesignKit.p.text(), Font.BOLD);
				for (int c = 0; c < n; c++) {
					CoreMockups.centre(g, num(v[r][c]), DesignKit.font(Font.PLAIN, 13f), DesignKit.p.text(), x0 + NW + (c + .5) * cw, (top + r) * RH + 19.5);
				}
			}
			if (total) {
				name(g, "Total", all, DesignKit.p.mutedText(), Font.PLAIN);
				for (int c = 0; c < n; c++) {
					double sum = 0;
					for (double[] q : v) {
						sum += q[c];
					}
					CoreMockups.centre(g, num(sum), DesignKit.font(c == bad ? Font.BOLD : Font.PLAIN, 12f), c == bad ? DesignKit.p.warning() : DesignKit.p.mutedText(), x0 + NW + (c + .5) * cw, all * RH + 19.5);
				}
			}
			g.setColor(DesignKit.p.nodeBorder());
			g.setStroke(new BasicStroke(1f));
			for (int r = 0; r <= all; r++) {
				g.draw(new Line2D.Double(x0, r * RH + .5, right, r * RH + .5));
			}
			g.draw(new Line2D.Double(x0, 0, x0, all * RH));
			g.draw(new Line2D.Double(right, 0, right, all * RH));
			g.setStroke(new BasicStroke(2f));
			if (bad >= 0) {
				g.setColor(DesignKit.p.warning());
				g.draw(new Rectangle2D.Double(x0 + NW + bad * cw, top * RH, cw, rows.length * RH));
			}
			if (row >= 0) {
				g.setColor(DesignKit.p.accent());
				g.draw(new Rectangle2D.Double(x0 + NW + column * cw, (top + row) * RH, cw, RH));
			}
		}

		static void name(Graphics2D g, String s, int r, Color c, int style) {
			g.setFont(DesignKit.font(style, style == Font.BOLD ? 13f : 12f));
			g.setColor(c);
			g.drawString(s, 26f, (float) (r * RH + 19.5));
		}
	}

	/** The area under the network: a title line, what it holds, and one line of help. */
	static JComponent area(JComponent title, JComponent body, int high, String help) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.pad(title, 9, 14, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pref(body, 100, high));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(help)), 8, 14, 10, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	static JComponent close() {
		return DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText());
	}

	static JComponent model(String sel, JComponent table, JComponent right) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (CoreMockups.O o : CoreMockups.oil()) {
			c.add(DesignKit.item(0, DesignKit.glyph(o.kind()), o.label(), o.id().equals(o.en()) ? null : o.id(), o.id().equals(sel)));
		}
		JPanel centre = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		centre.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		centre.add(new OilModel(sel));
		centre.add(table, BorderLayout.SOUTH);
		return CoreMockups.app(2, CoreMockups.document(0, null, CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0]))), centre, right), t("6 nodes · 7 arcs", "6 nós · 7 arcos"), "100%");
	}

	/** The panel of a node in Model. */
	static JComponent panel(String id, String kind, String table, String line, boolean warning, String... parents) {
		CoreMockups.O o = oil(id);
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(o.label(), ""), DesignKit.gap(10), DesignKit.caption(t("Short name, for formulas and files", "Nome curto, para fórmulas e arquivos")), DesignKit.gap(3), DesignKit.field(id, ""), DesignKit.gap(18)));
		if (o.kind() != UT) {
			List<JComponent> chips = new ArrayList<>();
			for (String s : of(id)) {
				chips.add(DesignKit.chip(s));
			}
			chips.add(DesignKit.push());
			c.addAll(List.of(CoreMockups.head(o.kind() == DE ? t("Options", "Opções") : t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6), DesignKit.row(6, chips.toArray(new JComponent[0])), DesignKit.gap(18)));
		}
		c.addAll(List.of(CoreMockups.head(o.kind() == DE ? t("Known when deciding", "Conhecido ao decidir") : t("Depends on", "Depende de"), null), DesignKit.gap(4)));
		for (String s : parents) {
			c.add(DesignKit.item(-8, DesignKit.glyph(oil(s).kind()), oil(s).label(), null, false));
		}
		if (table != null) {
			c.addAll(List.of(DesignKit.gap(16), CoreMockups.head(table, null), DesignKit.gap(4), warning ? DesignKit.text(line, Font.PLAIN, 11.5f, DesignKit.p.warning()) : DesignKit.caption(line), DesignKit.gap(8), DesignKit.row(0, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push())));
		}
		c.addAll(List.of(DesignKit.gap(18), CoreMockups.head(t("Appearance", "Aparência"), t("Colour and size…", "Cor e tamanho…"))));
		return CoreMockups.inspector(o.kind(), kind, c.toArray(new JComponent[0]));
	}

	/** A button whose menu is open: outlined and tinted, like the chosen tool. */
	static JComponent pressed(javax.swing.JButton b) {
		b.putClientProperty("FlatLaf.style", "background: #" + hex(over(DesignKit.p.selectionFill(), DesignKit.panel())) + "; borderColor: #" + hex(DesignKit.p.accent()) + "; borderWidth: 2");
		return b;
	}

	/** A see-through colour on a solid one, as one solid colour. */
	private static java.awt.Color over(java.awt.Color c, java.awt.Color under) {
		double a = c.getAlpha() / 255d;
		return new java.awt.Color((int) (c.getRed() * a + under.getRed() * (1 - a)), (int) (c.getGreen() * a + under.getGreen() * (1 - a)), (int) (c.getBlue() * a + under.getBlue() * (1 - a)));
	}

	private static String hex(java.awt.Color c) {
		return String.format("%06x", c.getRGB() & 0xffffff);
	}

	/** 31: a column that isn't finished, and the open menu Fill. */
	static JComponent fill() {
		double u = 1 / 3d;
		Grid g = new Grid(new String[] { "Oil", "Test" }, of("Seismic"), new double[][] { { .1, u, .3, u, .5, u }, { .3, u, 0, u, .4, u }, { .6, u, 0, u, .1, u } }, 0, 2, 2, true);
		JComponent title = DesignKit.row(12, DesignKit.section(t("Table of Seismic structure", "Tabela de Estrutura sísmica")), DesignKit.text(t("! Column 3 adds up to 0.3  ", "! A coluna 3 soma 0,3  "), Font.BOLD, 12.5f, DesignKit.p.warning()), DesignKit.link(t("Make it add up to 1", "Fazer somar 1")), DesignKit.push(), pressed(DesignKit.menu(t("Fill", "Preencher"))), close());
		JComponent back = model("Seismic", area(title, g, g.high(), t("Paste works from a spreadsheet.", "Você pode colar de uma planilha.")), panel("Seismic", t("Chance node", "Nó de probabilidade"), t("Probability table", "Tabela de probabilidades"), t("! Column 3 adds up to 0.3  ", "! A coluna 3 soma 0,3  "), true, "Oil", "Test"));
		JComponent menu = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		menu.setLayout(new BorderLayout());
		menu.add(DesignKit.column(DesignKit.pad(DesignKit.caption(t("In the whole table", "Na tabela inteira")), 4, 14, 4, 14), choice(t("Make every column add up to 1", "Fazer cada coluna somar 1"), t("Divides each column by its total.", "Divide cada coluna pelo seu total.")),
				choice(t("Share what is left among the zeros", "Dividir o que falta entre os zeros"), t("Column 3 becomes 0.3, 0.35, 0.35.", "A coluna 3 fica 0,3, 0,35, 0,35.")), choice(t("Same probability for every state", "Mesma probabilidade para todos os estados"), t("Replaces all numbers with 0.3333.", "Troca todos os números por 0,3333."))));
		DesignKit.pad(menu, 6, 0, 8, 0);
		menu.setSize(300, menu.getPreferredSize().height);
		return CoreLargeMockups.over(back, menu, CoreMockups.W - 284 - 340, 354, new JPanel(null), 0, 0);
	}

	static JComponent choice(String name, String line) {
		return DesignKit.pad(DesignKit.column(DesignKit.body(name), DesignKit.gap(2), DesignKit.caption(line)), 6, 14, 6, 14);
	}

	/** 32: what was typed isn't a number. */
	static JComponent notANumber() {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.pad(DesignKit.row(12, DesignKit.section(t("Table of ", "Tabela de ") + CoreMockups.node("D").label()), DesignKit.text(t("! “0.8o” isn't a number. The cell keeps 0.8.   ", "! “0,8o” não é um número. A célula continua com 0,8.   "), Font.BOLD, 12.5f, DesignKit.p.warning()), DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")), close()), 9, 14, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pref(new CoreMockups.Cpt(), 100, 158));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Type a number to fill in the rest of the column. Paste works from a spreadsheet.", "Digite um número para completar o resto da coluna. Você pode colar de uma planilha."))), 6, 14, 10, 14), BorderLayout.SOUTH);
		return CoreMockups.app(1, CoreMockups.document(0, null, CoreMockups.nodesSide("D"), CoreMockups.modelCanvas("D", DesignKit.edge(x, 1, 0, 0, 0)), CoreMockups.nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%");
	}

	/** 33: a utility has values, not probabilities. */
	static JComponent utility() {
		Grid g = new Grid(new String[] { "Drill", "Oil" }, new String[] { t("Value", "Valor") }, new double[][] { { -70, 50, 200, 0, 0, 0 } }, 0, 0, -1, false);
		JComponent title = DesignKit.row(12, DesignKit.section(t("Values of Payoff of drilling", "Valores de Ganho com a perfuração")), DesignKit.push(), close());
		return model("Payoff", area(title, g, g.high() + 4, t("Any number. More is better, so a cost is a number below zero. Paste works from a spreadsheet.", "Qualquer número. Quanto maior, melhor: um custo é um número abaixo de zero. Você pode colar de uma planilha.")),
				panel("Payoff", t("Utility node", "Nó de utilidade"), t("Values", "Valores"), t("6 cases, from −70 to 200", "6 casos, de −70 a 200"), false, "Drill", "Oil"));
	}

	/** 34: a decision has options, and no numbers. */
	static JComponent decision() {
		JComponent list = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				for (int i = 0; i < 2; i++) {
					g.setColor(DesignKit.p.nodeBorder());
					g.setStroke(new BasicStroke(1f));
					g.draw(new Rectangle2D.Double(14, i * Grid.RH + 1, 240, Grid.RH));
					Grid.name(g, of("Drill")[i], i, DesignKit.p.text(), Font.PLAIN);
				}
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2f));
				g.draw(new Rectangle2D.Double(14, 1, 240, Grid.RH));
			}
		};
		JComponent title = DesignKit.row(12, DesignKit.section(t("Options of Drill?", "Opções de Perfurar?")), DesignKit.push(), close());
		return model("Drill", area(title, list, 62, t("A decision has no probabilities: you decide. Beliefs shows which option is best.", "Uma decisão não tem probabilidades: quem decide é você. Crenças mostra qual opção é a melhor.")),
				panel("Drill", t("Decision node", "Nó de decisão"), null, null, false, "Seismic", "Test"));
	}

	/** 35: Beliefs as it opens, before anything was observed and with no node selected. */
	static JComponent noEvidence() {
		List<CoreMockups.N> n = CoreStatesMockups.asia();
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("0")), DesignKit.gap(6),
				DesignKit.wrapped(t("Click a state on the canvas to say what you observed.", "Clique em um estado na rede para dizer o que observou."), 165, 12f, DesignKit.p.mutedText()), DesignKit.gap(18), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (CoreMockups.N x : n) {
			c.add(DesignKit.item(0, DesignKit.glyph(CH), x.label(), "  " + (x.now() >= .5 ? CoreMockups.yes() : CoreMockups.no()) + "  " + DesignKit.percent(Math.max(x.now(), 1 - x.now())), false));
		}
		JComponent right = DesignKit.pad(CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section("Chest Clinic"), DesignKit.push(), close()), DesignKit.gap(6), DesignKit.caption(t("8 nodes · 8 arcs", "8 nós · 8 arcos")), DesignKit.gap(18), DesignKit.strong(t("How probable each state is", "A probabilidade de cada estado")), DesignKit.gap(4),
				DesignKit.wrapped(t("Nothing is observed yet. Observe something, and every number here changes to fit it.", "Nada foi observado ainda. Observe algo, e todos os números mudam de acordo."), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(18), DesignKit.wrapped(t("Click a node's name to see more about it.", "Clique no nome de um nó para saber mais sobre ele."), 186, 11.5f, DesignKit.p.mutedText()))), 12, 14, 12, 14);
		return CoreMockups.app(1, CoreMockups.noEvidence(CoreMockups.document(1, "none", CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0]))), new CoreStatesMockups.Cards("", n), right)), t("Junction tree · updated in 0.02 s", "Árvore de junção · atualizado em 0,02 s"), "100%");
	}

	/** 36: a compile of more than one second. Model stays until the beliefs are there. */
	static JComponent compiling() {
		JPanel box = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		box.setLayout(new BorderLayout());
		JComponent bar = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), 6, 6, 6));
				g.setColor(DesignKit.p.accent());
				g.fill(new RoundRectangle2D.Double(getWidth() * .3, 0, getWidth() * .3, 6, 6, 6));
			}
		};
		box.add(DesignKit.pad(DesignKit.column(DesignKit.text(t("Compiling…", "Compilando…"), Font.BOLD, 15f, DesignKit.p.text()), DesignKit.gap(10), DesignKit.pref(bar, 250, 8), DesignKit.gap(8), DesignKit.caption(t("8 seconds so far. Beliefs opens when it's done.", "8 segundos até agora. Crenças abre quando terminar."))), 18, 22, 18, 22));
		JComponent under = CoreMockups.modelCanvas("", null);
		JPanel faded = new JPanel(new BorderLayout()) {
			@Override
			public void paint(Graphics g) {
				Graphics2D q = (Graphics2D) g.create();
				q.setColor(DesignKit.p.canvas());
				q.fillRect(0, 0, getWidth(), getHeight());
				q.setComposite(AlphaComposite.SrcOver.derive(.45f));
				super.paint(q);
				q.dispose();
			}
		};
		faded.add(under);
		JPanel shade = new JPanel(new GridBagLayout());
		shade.setOpaque(false);
		shade.add(box);
		JPanel x = new JPanel(null) {
			@Override
			public boolean isOptimizedDrawingEnabled() {
				return false;
			}

			@Override
			public void doLayout() {
				shade.setBounds(0, 0, getWidth(), getHeight());
				faded.setBounds(0, 0, getWidth(), getHeight());
			}
		};
		x.add(shade);
		x.add(faded);
		JComponent net = DesignKit.pad(CoreMockups.top(DesignKit.column(DesignKit.section("Chest Clinic"), DesignKit.gap(6), DesignKit.caption(t("8 nodes · 8 arcs", "8 nós · 8 arcos")))), 12, 14, 12, 14);
		return CoreMockups.app(1, CoreMockups.document(0, "compiling", CoreMockups.nodesSide(""), x, net), t("Compiling…", "Compilando…"), "100%");
	}
}
