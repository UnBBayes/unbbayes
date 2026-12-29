import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JPanel;

/**
 * The states of the Core 5.0 windows that need a picture before they are built (#1768): an empty network, a table that
 * doesn't add up, evidence that contradicts itself, beliefs that are out of date, uncertain evidence for many states,
 * two networks side by side, quitting with work open, a small window, and the keyboard.
 */
public class CoreStatesMockups {

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static void add(Map<String, Supplier<JComponent>> s) {
		s.put("18-empty", CoreStatesMockups::empty);
		s.put("19-table-error", () -> CoreMockups.app(1, CoreMockups.document(0, null, CoreMockups.nodesSide("D"), CoreMockups.modelCanvas("D", CoreMockups.tablePanel(2)), CoreMockups.nodeInspector(2)),
				t("Pasted 8 numbers into the table of Dyspnoea?", "8 números colados na tabela de Dispneia?"), "100%"));
		s.put("20-contradiction", CoreStatesMockups::contradiction);
		s.put("21-out-of-date", CoreStatesMockups::outOfDate);
		s.put("22-uncertain-many", CoreStatesMockups::uncertainMany);
		s.put("23-side-by-side", CoreStatesMockups::sideBySide);
		s.put("24-quit", CoreStatesMockups::quit);
		s.put("25-small", CoreStatesMockups::small);
		s.put("26-keyboard", CoreStatesMockups::keyboard);
		s.put("29-not-compiled", CoreStatesMockups::notCompiled);
		s.put("30-absorption", CoreStatesMockups::absorption);
	}

	// ---- asia with any evidence ----

	/** The nodes of asia with the beliefs that UnBBayes calculates for these observations. */
	static List<CoreMockups.N> asia(String... seen) {
		CoreLargeMockups.Model m = new CoreLargeMockups.Model("asia.net", seen);
		List<String> ids = Arrays.asList(seen);
		List<CoreMockups.N> l = new ArrayList<>();
		for (CoreMockups.N n : CoreMockups.ASIA) {
			l.add(new CoreMockups.N(n.id(), n.en(), n.pt(), n.x(), n.y(), n.prior(), m.now.get(n.id())[0], ids.contains(n.id())));
		}
		return l;
	}

	static class Cards extends CoreMockups.Beliefs {
		final List<CoreMockups.N> nodes;
		/** A node with uncertain evidence, or null; how strongly to draw the cards; the node with the keyboard, or null. */
		String unsure, focus;
		float strength = 1;

		Cards(String sel, List<CoreMockups.N> nodes) {
			super(sel);
			this.nodes = nodes;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			g.setComposite(AlphaComposite.SrcOver.derive(strength));
			arcs(g, sel);
			for (CoreMockups.N n : nodes) {
				Rectangle2D r = box(n);
				card(g, n.id().equals(unsure) ? shorter(g, n, r.getWidth() - 86) : n, r, n.id().equals(sel));
				if (n.id().equals(unsure)) {
					g.setColor(DesignKit.p.evidence());
					g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] { 6, 4 }, 0));
					g.draw(new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 16, 16));
					unsure(g, r.getMaxX() - 12, r.getY() + 20);
				}
				if (n.id().equals(focus)) {
					g.setColor(DesignKit.p.text());
					g.setStroke(new BasicStroke(2f));
					g.draw(new RoundRectangle2D.Double(r.getX() - 5, r.getY() - 5, r.getWidth() + 10, r.getHeight() + 10, 24, 24));
					g.draw(new RoundRectangle2D.Double(r.getX() + 5, r.getY() + 34, r.getWidth() - 10, 19, 6, 6));
				}
			}
		}
	}

	/** The node with its name cut in the middle, when the name is wider than w. */
	static CoreMockups.N shorter(Graphics2D g, CoreMockups.N n, double w) {
		String s = n.label();
		java.awt.FontMetrics f = g.getFontMetrics(DesignKit.font(Font.BOLD, 12.5f));
		for (int k = s.length() - 1; f.stringWidth(s) > w && k > 2; k--) {
			s = n.label().substring(0, (k + 1) / 2).strip() + "…" + n.label().substring(n.label().length() - k / 2).strip();
		}
		return new CoreMockups.N(n.id(), s, s, n.x(), n.y(), n.prior(), n.now(), n.seen());
	}

	/** Uncertain evidence says so in a word, never with the check mark. The sign for "close, not exact" isn't used here. */
	static void unsure(Graphics2D g, double right, double base) {
		String s = t("uncertain", "incerta");
		g.setColor(DesignKit.p.mutedText());
		g.setFont(DesignKit.font(Font.PLAIN, 11f));
		g.drawString(s, (float) (right - g.getFontMetrics().getStringBounds(s, g).getWidth()), (float) base);
	}

	/** An empty ring with a dashed outline, as on the card. */
	static Icon unsureIcon() {
		return DesignKit.icon(18, 14, g -> {
			g.setColor(DesignKit.p.evidence());
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] { 3.1f, 1.6f }, 0));
			g.draw(new java.awt.geom.Ellipse2D.Double(3, 1, 12, 12));
		});
	}

	static JComponent side(List<CoreMockups.N> nodes, String sel, String... notes) {
		long seen = nodes.stream().filter(CoreMockups.N::seen).count();
		boolean none = seen == notes.length; // then the title says it once, for all of them
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption(none ? t("not counted yet", "ainda não contadas") : String.valueOf(seen))), DesignKit.gap(6)));
		for (CoreMockups.N n : nodes) {
			if (n.seen()) {
				boolean late = Arrays.asList(notes).contains(n.id());
				c.add(DesignKit.item(0, late ? CoreMockups.waitingIcon() : CoreMockups.seenIcon(), n.label(), (late && !none ? t("not counted  ", "não contada  ") : "") + CoreMockups.yes() + "   ×", false));
			}
		}
		c.addAll(List.of(DesignKit.gap(18), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (CoreMockups.N n : nodes) {
			if (!n.seen()) {
				c.add(DesignKit.item(0, DesignKit.glyph(CoreMockups.CH), n.label(), "  " + (n.now() >= .5 ? CoreMockups.yes() : CoreMockups.no()) + "  " + DesignKit.percent(Math.max(n.now(), 1 - n.now())), n.id().equals(sel)));
			}
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	/** A line above the canvas: what is wrong, and the one thing to do about it. */
	/** 29: the network didn't compile, because of columns in two tables. */
	static JComponent notCompiled() {
		JComponent line = strip(DesignKit.body(t("Not compiled: 3 columns in 2 tables don't add up to 1", "Rede não compilada: 3 colunas em 2 tabelas não somam 1")), DesignKit.button(t("Make them add up to 1 and compile", "Fazer somar 1 e compilar")),
				DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		plain = true;
		JComponent page = CoreMockups.document(0, null, CoreMockups.nodesSide("D", List.of("X", "D")), CoreMockups.modelCanvas("D", CoreMockups.tablePanel(2), line), CoreMockups.nodeInspector(2));
		plain = false;
		return CoreMockups.app(1, page, t("The network wasn't compiled", "A rede não foi compilada"), "100%");
	}

	/** While it is on, See beliefs isn't the main button: pressing it again would end the same way. */
	static boolean plain;

	/** 30: an algorithm whose update changes the network for good. */
	static JComponent absorption() {
		List<CoreMockups.N> n = asia(), list = new ArrayList<>(n);
		for (int i = 0; i < n.size(); i++) {
			CoreMockups.N x = n.get(i);
			if (x.id().equals("A") || x.id().equals("X")) {
				list.set(i, new CoreMockups.N(x.id(), x.en(), x.pt(), x.x(), x.y(), x.prior(), 1, true));
			}
		}
		Cards c = new Cards("L", n);
		c.strength = .7f;
		JComponent right = CoreMockups.inspector(n.get(3).label(), DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), DesignKit.gap(8),
				DesignKit.wrapped(t("Nothing yet. These beliefs don't count your evidence.", "Nada ainda. Estas crenças não contam com as suas evidências."), 186, 12.5f, DesignKit.p.text()));
		JComponent text = DesignKit.wrapped(t("<b>These beliefs don't count your evidence yet.</b> With absorption, an update removes the 2 observed nodes and changes tables and arcs. Undo can't bring them back.",
				"<b>Estas crenças ainda não contam com as suas evidências.</b>&nbsp; Com absorção, a atualização remove os 2 nós observados e muda tabelas e arcos. Não dá para desfazer."), DesignKit.pt ? 300 : 330, DesignKit.BODY, DesignKit.p.text());
		JPanel centre = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		centre.add(strip(text, DesignKit.button(t("Update here", "Atualizar aqui")), DesignKit.primary(t("Update a copy", "Atualizar uma cópia"))), BorderLayout.NORTH);
		centre.add(c);
		return CoreMockups.app(1, CoreMockups.document(1, null, side(list, "L", "A", "X"), centre, right), t("Junction tree with absorption", "Árvore de junção com absorção"), "100%");
	}

	/** The line above a canvas, with its text already made. */
	static JComponent strip(JComponent text, JComponent... actions) {
		JPanel n = DesignKit.filled(new BorderLayout(), DesignKit.p.warningFill());
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.strong("!"), text, DesignKit.push()));
		c.addAll(Arrays.asList(actions));
		n.add(DesignKit.row(10, c.toArray(new JComponent[0])));
		return DesignKit.pad(DesignKit.edge(n, 0, 0, 1, 0), 5, 14, 5, 10);
	}

	static JComponent banner(String text, JComponent canvas, JComponent... actions) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(strip(DesignKit.body(text), actions), BorderLayout.NORTH);
		x.add(canvas);
		return x;
	}

	// ---- the states ----

	static JComponent empty() {
		JPanel hint = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		hint.setLayout(new BorderLayout());
		hint.add(DesignKit.pad(DesignKit.column(DesignKit.text(t("Add your first node", "Adicione o primeiro nó"), Font.BOLD, 16f, DesignKit.p.text()), DesignKit.gap(8),
				DesignKit.wrapped(t("A node is something you want to know, such as <b>Rain?</b> Choose <b>Chance</b> above, then click here. It starts with the states yes and no.",
						"Um nó é algo que você quer saber, como <b>Chuva?</b> Escolha <b>Probabilidade</b> acima e clique aqui. Ele começa com os estados sim e não."), 290, 13f, DesignKit.p.text()),
				DesignKit.gap(8), DesignKit.wrapped(t("Then draw an arc from a cause to its effect.", "Depois desenhe um arco da causa para o efeito."), 290, 13f, DesignKit.p.text()), DesignKit.gap(16),
				DesignKit.row(8, DesignKit.primary(t("Add a node", "Adicionar um nó")), DesignKit.button(t("Open example…", "Abrir exemplo…")), DesignKit.push())), 20, 22, 20, 22));
		JPanel c = new JPanel(new GridBagLayout()) {
			@Override
			protected void paintComponent(Graphics g0) {
				DesignKit.grid(DesignKit.aa(g0), getWidth(), getHeight());
			}
		};
		c.add(hint);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		x.add(c);
		JComponent side = CoreMockups.top(DesignKit.column(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.wrapped(t("No nodes yet.", "Nenhum nó ainda."), 170, 12.5f, DesignKit.p.mutedText())));
		JComponent net = CoreMockups.top(DesignKit.column(DesignKit.section(t("Network", "Rede")), DesignKit.gap(14), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(t("New network", "Nova rede"), ""), DesignKit.gap(12),
				DesignKit.caption(t("Notes", "Notas")), DesignKit.gap(3), DesignKit.field("", t("What is this network about?", "Do que trata esta rede?"))));
		return CoreMockups.app(1, CoreMockups.document(0, "empty", side, x, DesignKit.pad(net, 12, 14, 12, 14)), t("0 nodes", "0 nós"), "100%", t("Start", "Início"), t("• New network", "• Nova rede"));
	}

	static JComponent contradiction() {
		List<CoreMockups.N> n = asia("A", "yes", "X", "yes", "D", "yes", "L", "yes");
		Cards c = new Cards("E", n);
		CoreMockups.N e = n.get(5);
		JComponent right = CoreMockups.inspector(e.label(), DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), DesignKit.gap(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is ", "É ") + CoreMockups.yes(), false),
				CoreMockups.radio(t("It is ", "É ") + CoreMockups.no(), false), CoreMockups.radio(t("Uncertain evidence…", "Evidência incerta…"), false), DesignKit.gap(16),
				DesignKit.note(t("<b>“no” wasn't added.</b> With your 4 observations, its probability is exactly zero. Take one of them back, or check this node's table.", "<b>“não” não foi adicionado.</b> Com suas 4 observações, a probabilidade dele é exatamente zero. Desfaça uma delas ou confira a tabela deste nó."), 178, true), DesignKit.gap(18),
				CoreMockups.head(t("Depends on", "Depende de"), t("See its table", "Ver a tabela")), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(CoreMockups.CH), n.get(2).label(), null, false), DesignKit.item(-8, CoreMockups.seenIcon(), n.get(3).label(), CoreMockups.yes(), false));
		JComponent centre = banner(t("Tuberculosis or cancer = “no” can't be true together with what you observed. It wasn't added.", "Tuberculose ou câncer = “não” contradiz o que você observou. Não foi adicionado."), c, DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		return CoreMockups.app(1, CoreMockups.document(1, null, side(n, "E"), centre, right), t("Not added: Tuberculosis or cancer = no", "Não adicionado: Tuberculose ou câncer = não"), "100%");
	}

	static JComponent outOfDate() {
		List<CoreMockups.N> n = asia("A", "yes", "X", "yes");
		Cards c = new Cards("L", n);
		c.strength = .7f;
		List<CoreMockups.N> list = new ArrayList<>(n);
		CoreMockups.N d = n.get(7);
		list.set(7, new CoreMockups.N("D", d.en(), d.pt(), d.x(), d.y(), d.prior(), 1, true));
		CoreMockups.N l = n.get(3);
		JComponent right = CoreMockups.inspector(l.label(), DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), DesignKit.gap(8), DesignKit.wrapped(t("Out of date. <b>Update</b> counts Dyspnoea? = yes.", "Desatualizado. <b>Atualizar</b> conta Dispneia? = sim."), 186, 12.5f, DesignKit.p.text()));
		JComponent centre = banner(t("These beliefs are from before your last change.", "Estas crenças são de antes da sua última mudança."), c, DesignKit.caption("⌘↩"), DesignKit.primary(t("Update", "Atualizar")));
		return CoreMockups.app(1, CoreMockups.document(1, null, side(list, "L", "D"), centre, right), t("Update while I work is off", "Atualizar enquanto trabalho está desligado"), "100%");
	}

	static JComponent uncertainMany() {
		CoreLargeMockups.Model m = CoreLargeMockups.seen();
		String id = CoreLargeMockups.FAULT;
		double[] now = m.now.get(id), like = new double[now.length], after = new double[now.length];
		List<Integer> o = m.order(id);
		Arrays.fill(like, .2);
		double[] typed = { .1, .6, .6, .1, .2, .2 };
		for (int i = 0; i < typed.length; i++) {
			like[o.get(i)] = typed[i];
		}
		double sum = 0;
		for (int i = 0; i < now.length; i++) {
			sum += after[i] = now[i] * like[i];
		}
		for (int i = 0; i < now.length; i++) {
			after[i] /= sum;
		}
		JComponent grid = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				double w = getWidth() - 28 - 12, x0 = 14, rh = 28;
				double[] col = { x0, x0 + w * .34, x0 + w * .58, x0 + w * .72, x0 + w };
				g.setColor(DesignKit.p.tableHeader());
				g.fill(new Rectangle2D.Double(x0, 0, w, rh));
				String[] h = { t("State", "Estado"), t("How often I'd see it", "Frequência do sinal"), t("Now", "Agora"), t("After", "Depois") };
				g.setFont(DesignKit.font(Font.BOLD, 12.5f));
				g.setColor(DesignKit.p.text());
				for (int i = 0; i < 4; i++) {
					g.drawString(h[i], (float) col[i] + 10, 18.5f);
				}
				for (int r = 0; r < typed.length; r++) {
					int k = o.get(r);
					double y = rh * (r + 1);
					g.setFont(DesignKit.font(Font.PLAIN, 13f));
					g.setColor(DesignKit.p.text());
					g.drawString(m.states(id).get(k), (float) col[0] + 10, (float) y + 19);
					g.drawString(String.format("%.0f%%", like[k] * 100), (float) col[1] + 10, (float) y + 19);
					g.drawString(DesignKit.percent(now[k]), (float) col[2] + 10, (float) y + 19);
					g.setFont(DesignKit.font(Math.abs(after[k] - now[k]) > .01 ? Font.BOLD : Font.PLAIN, 13f));
					g.drawString(DesignKit.percent(after[k]), (float) col[3] + 10, (float) y + 19);
					double bx = col[3] + 72, bw = col[4] - bx - 10;
					g.setColor(DesignKit.p.divider());
					g.fill(new RoundRectangle2D.Double(bx, y + 11, bw, 7, 7, 7));
					g.setColor(DesignKit.bar(k == best(after)));
					g.fill(new RoundRectangle2D.Double(bx, y + 11, Math.max(3, bw * after[k]), 7, 7, 7));
					g.setColor(DesignKit.p.text());
					g.fill(new Rectangle2D.Double(bx + bw * now[k] - 1, y + 8, 2, 13));
				}
				g.setColor(DesignKit.p.nodeBorder());
				g.setStroke(new BasicStroke(1f));
				for (int r = 0; r <= typed.length + 1; r++) {
					g.draw(new java.awt.geom.Line2D.Double(x0, r * rh + .5, x0 + w, r * rh + .5));
				}
				for (double c : col) {
					g.draw(new java.awt.geom.Line2D.Double(c, 0, c, rh * (typed.length + 1)));
				}
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2f));
				g.draw(new Rectangle2D.Double(col[1], rh, col[2] - col[1], rh * typed.length));
				g.setColor(DesignKit.alpha(DesignKit.p.mutedText(), 110));
				g.fill(new RoundRectangle2D.Double(getWidth() - 18, rh, 6, 40, 6, 6));
			}
		};
		JPanel panel = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		panel.add(DesignKit.pad(DesignKit.row(12, DesignKit.section(t("Uncertain evidence about Fault", "Evidência incerta sobre Fault")), DesignKit.caption(t("77 states", "77 estados")), DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Apply", "Aplicar"))), 9, 14, 9, 14), BorderLayout.NORTH);
		panel.add(DesignKit.pref(grid, 100, 28 * 7 + 2));
		panel.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Paste a column from a spreadsheet, in this order. Only the ratios matter, so the column needn't add up to 100%.", "Cole uma coluna de uma planilha, nesta ordem. Só as razões importam, então a coluna não precisa somar 100%."))), 6, 14, 10, 14), BorderLayout.SOUTH);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JComponent canvas = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				CoreLargeMockups.card(g, m, id, new Rectangle2D.Double(getWidth() / 2d - 125, 40, 250, 158), 5, true);
			}
		};
		x.add(canvas);
		x.add(DesignKit.edge(panel, 1, 0, 0, 0), BorderLayout.SOUTH);
		int b = best(after), a = o.get(0);
		JComponent right = CoreMockups.inspector(id, DesignKit.strong(t("If you apply this", "Se você aplicar")), DesignKit.gap(8),
				DesignKit.wrapped("<b>" + m.states(id).get(b) + "</b>: " + DesignKit.percent(now[b]) + " → " + DesignKit.percent(after[b]), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(4),
				DesignKit.wrapped("<b>" + m.states(id).get(a) + "</b>: " + DesignKit.percent(now[a]) + " → " + DesignKit.percent(after[a]), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(14),
				DesignKit.wrapped(t("Other nodes change when you apply.", "Os outros nós mudam quando você aplicar."), 186, 11.5f, DesignKit.p.mutedText()), DesignKit.gap(20), DesignKit.strong(t("In the evidence list", "Na lista de evidências")), DesignKit.gap(4),
				DesignKit.item(-8, CoreMockups.seenIcon(), t("observed: certain", "observada: certa"), null, false), DesignKit.item(-8, unsureIcon(), t("uncertain", "incerta"), null, false));
		return CoreLargeMockups.app("Pathfinder.net", CoreMockups.document(1, null, CoreLargeMockups.beliefList(m, id, 16, null), x, right), t("Nothing changes until you apply.", "Nada muda até você aplicar."), "100%");
	}

	static int best(double[] v) {
		int b = 0;
		for (int i = 1; i < v.length; i++) {
			b = v[i] > v[b] ? i : b;
		}
		return b;
	}

	/** One tiled window: its own title, view switch and canvas; the two side panels are closed to buttons. */
	static JComponent half(String title, Cards c, String line, boolean on) {
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(DesignKit.edge(DesignKit.row(8, DesignKit.text(title, on ? Font.BOLD : Font.PLAIN, 12.5f, on ? DesignKit.p.text() : DesignKit.p.mutedText()), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 15f, DesignKit.p.mutedText())), 0, 0, 1, 0), 6, 12, 6, 12), BorderLayout.NORTH);
		head.add(DesignKit.pad(DesignKit.row(8, DesignKit.segments(1, t("Model", "Modelo"), t("Beliefs", "Crenças")), DesignKit.push(), DesignKit.button(t("List", "Lista")), DesignKit.button(t("Details", "Detalhes")), DesignKit.menu(t("More", "Mais"))), 7, 12, 7, 12));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		x.add(c);
		x.add(DesignKit.status(line, null), BorderLayout.SOUTH);
		return DesignKit.edge(x, 0, on ? 0 : 1, 0, 0);
	}

	static JComponent sideBySide() {
		CoreMockups.undo = true;
		Cards a = new Cards("L", CoreMockups.ASIA);
		// asia.net with A, X and D observed and the likelihood 0.8 : 0.2 on L, from UnBBayes 4.50.0
		Map<String, Double> with = Map.of("A", 1d, "X", 1d, "D", 1d, "S", .8238066, "T", .1964807, "L", .7617769, "B", .6311018, "E", .9201688);
		List<CoreMockups.N> l = new ArrayList<>();
		for (CoreMockups.N n : CoreMockups.ASIA) {
			l.add(new CoreMockups.N(n.id(), n.en(), n.pt(), n.x(), n.y(), n.prior(), with.get(n.id()), n.seen()));
		}
		Cards b = new Cards("L", l);
		b.unsure = "L";
		JPanel two = new JPanel(new GridLayout(1, 2));
		two.add(half("asia.net", a, t("3 observations", "3 observações"), true));
		two.add(half(t("asia (copy)", "asia (cópia)"), b, t("3 observations and 1 uncertain", "3 observações e 1 incerta"), false));
		return CoreMockups.app(1, two, null, null, t("Start", "Início"), "asia.net", t("asia (copy)", "asia (cópia)"));
	}

	static JComponent job(String name, String line, String box, boolean on) {
		JComponent b = box == null ? DesignKit.gap(1) : CoreMockups.box(box, on);
		return DesignKit.pad(DesignKit.column(DesignKit.strong(name), DesignKit.gap(2), DesignKit.body(line), DesignKit.gap(2), b), 8, 0, 8, 0);
	}

	static JComponent quit() {
		CoreMockups.undo = true;
		JComponent back = CoreMockups.app(1, CoreMockups.document(1, null, CoreMockups.beliefSide("L"), new CoreMockups.Beliefs("L"), CoreMockups.evidenceInspector()), "", "100%", t("Start", "Início"), "• asia.net", "• oil-wildcatter.net");
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.column(DesignKit.text(t("Quit UnBBayes?", "Sair do UnBBayes?"), Font.BOLD, 17f, DesignKit.p.text()), DesignKit.gap(10),
				job("asia.net", t("Has changes that aren't saved.", "Tem mudanças que não foram salvas."), t("Save it", "Salvar"), true),
				job("oil-wildcatter.net", t("Has changes that aren't saved.", "Tem mudanças que não foram salvas."), t("Save it", "Salvar"), true), DesignKit.gap(12),
				DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Keep working", "Continuar trabalhando")), DesignKit.primary(t("Save and quit", "Salvar e sair")))), 20, 24, 18, 24));
		return modal(back, d);
	}

	static JComponent modal(JComponent back, JComponent dialog) {
		JPanel shade = new JPanel(new GridBagLayout()) {
			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(new Color(0, 0, 0, 90));
				g.fillRect(0, 0, getWidth(), getHeight());
			}
		};
		shade.setOpaque(false);
		shade.add(DesignKit.pref(dialog, 540, dialog.getPreferredSize().height));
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

	/** Half the width and height, which is what a 1280 × 800 window has left with text at 200%. */
	static JComponent small() {
		CoreMockups.undo = true;
		JMenuBar bar = new JMenuBar();
		for (String s : new String[] { t("File", "Arquivo"), t("Edit", "Editar"), t("View", "Exibir"), t("Window", "Janela"), "Plugins", t("Help", "Ajuda") }) {
			bar.add(new JMenu(s));
		}
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.edge(bar, 0, 0, 1, 0), BorderLayout.NORTH);
		head.add(DesignKit.pad(DesignKit.row(2, CoreMockups.act("file-plus", "", true), CoreMockups.act("folder-open", "", true), CoreMockups.act("save", "", true), DesignKit.bar(), CoreMockups.act("undo-2", "", true), DesignKit.push(), DesignKit.button(t("List", "Lista")), DesignKit.segments(1, t("Model", "Modelo"), t("Beliefs", "Crenças")),
				DesignKit.button(t("Details", "Detalhes")), DesignKit.menu(t("More", "Mais"))), 3, 6, 3, 8));
		head.add(CoreMockups.docTabs(1, t("Start", "Início"), "asia.net", "oil-wildcatter.net"), BorderLayout.SOUTH);
		Cards c = new Cards("L", CoreMockups.ASIA) {
			@Override
			Rectangle2D box(CoreMockups.N n) {
				return new Rectangle2D.Double(Math.max(12, Math.min(620 - 202, 620 * n.x() - 95)), 14 + n.y() * 116, 190, 78);
			}

			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				Graphics2D g = DesignKit.aa(g0);
				g.setColor(DesignKit.alpha(DesignKit.p.mutedText(), 110));
				g.fill(new RoundRectangle2D.Double(getWidth() - 9, 6, 6, (getHeight() - 12) * .55, 6, 6));
			}
		};
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(head, BorderLayout.NORTH);
		x.add(c);
		x.add(DesignKit.status(t("Observed: Dyspnoea? = “yes”", "Observado: Dispneia? = “sim”"), "100%"), BorderLayout.SOUTH);
		return x;
	}

	static JComponent keyboard() {
		Cards c = new Cards("B", CoreMockups.ASIA);
		c.focus = "B";
		JPanel keys = DesignKit.filled(new BorderLayout(), DesignKit.p.selectionFill());
		keys.add(DesignKit.row(18, DesignKit.strong(t("Keys", "Teclas")), DesignKit.body(t("↑ ↓  state", "↑ ↓  estado")), DesignKit.body(t("Space  observe, or take back", "Espaço  observar ou desfazer")), DesignKit.body(t("arrows + ⌥  next node", "setas + ⌥  outro nó")), DesignKit.body(t("F6  next part", "F6  próxima parte")), DesignKit.push()));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(c);
		x.add(DesignKit.pad(keys, 7, 14, 7, 14), BorderLayout.SOUTH);
		CoreMockups.N n = CoreMockups.node("B");
		JComponent right = CoreMockups.inspector(n.label(), DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), DesignKit.gap(8), new CoreMockups.Change(n), DesignKit.gap(8),
				DesignKit.wrapped(t("The 3 observations raised <b>yes</b> from 45.0% to 62.9%.", "As 3 observações aumentaram <b>sim</b> de 45,0% para 62,9%."), 186, 12.5f, DesignKit.p.text()));
		return CoreMockups.app(1, CoreMockups.document(1, null, CoreMockups.beliefSide("B"), x, right), t("Has bronchitis: yes 62.9%. Press Space to observe it.", "Tem bronquite: sim 62,9%. Pressione Espaço para observar."), "100%");
	}
}
