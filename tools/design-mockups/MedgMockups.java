import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of MEDG, multi-entity decision graphs, on the MEBN editor 2.0 in the Core 5.0 window (#2218, #1039). Never
 * shipped.
 *
 * <p>Everything is the plug-in's example fisher.ubf with fisher.plm (6 entities, 14 observations), asked with MEDG 0.1.1,
 * MEBN 1.23.1 and Core 4.50.0: AllowableCatchVolume(NORTHSEA, YEAR2015) builds 19 nodes and 20 arcs. The beliefs with
 * decisions taken come from the same graph with High observed for 2012 to 2015 (and Low or Medium for 2015). Two things are
 * left out on purpose, because today's numbers are not right there: beliefs after an open decision (the calculation counts
 * every option as equally likely) and the expected values of 2016 while its survey and the decision of 2015 are open (415.5,
 * above the 400 that the model can give). New here: the view by time step, choosing the algorithm from the question, and the table of what
 * each option leads to.</p>
 */
public final class MedgMockups {
	static final DesignKit.Kind R = DesignKit.Kind.RESIDENT, I = DesignKit.Kind.INPUT, C = DesignKit.Kind.CONTEXT, V = DesignKit.Kind.VARIABLE, E = DesignKit.Kind.ENTITY, D = DesignKit.Kind.DECISION, U = DesignKit.Kind.UTILITY;
	static final String FILE = "fisher.ubf", CATCH = "AllowableCatchVolume", ACTUAL = "ActualFishVolume", SURVEY = "ObservedFishVolume";
	static final int PX = 186;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-decision-node", MedgMockups::decisionNode);
			s.put("02-more-nodes", MedgMockups::moreNodes);
			s.put("03-utility", MedgMockups::utility);
			s.put("04-options", MedgMockups::options);
			s.put("05-ask", MedgMockups::ask);
			s.put("06-answer", () -> answer(false));
			s.put("07-decided", () -> answer(true));
			s.put("08-by-year", MedgMockups::byYear);
			s.put("09-answer-pt", () -> answer(false));
		});
	}

	// ---- the model ----

	static MebnEditor2Mockups.Doc doc(boolean facts) {
		return new MebnEditor2Mockups.Doc(FILE, facts ? t("Knowledge base: 14 observations", "Base: 14 observações") : t("Knowledge base: empty", "Base: vazia"),
				new String[] { "MTheory", t("OWL 2 entities", "Entidades OWL 2"), t("Imports", "Importações"), t("Properties to nodes", "Propriedades para nós") }, null);
	}

	static JComponent editor(boolean facts, JComponent side, JComponent centre, JComponent right, String status) {
		CoreMockups.undo = false;
		return CoreMockups.app(1, (JComponent) CoreFamilyMockups.frame(MebnEditor2Mockups.editor(doc(facts), 0, side, centre, right, status)).getContentPane(), null, null, t("Start", "Início"), FILE + " ");
	}

	static MebnEditor2Mockups.N n(String id, DesignKit.Kind k, String name, String sub, int x, int y) {
		return new MebnEditor2Mockups.N(id, k, name, sub, x, y);
	}

	static JComponent fisher(String sel) {
		String before = t("from this MFrag, one step earlier", "desta MFrag, um passo antes"), states = "High · Low · Medium";
		return MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("MEBN", "FisherMFrag", t("2 residents · 1 decision · 1 utility · 2 inputs · 2 context nodes · 3 variables", "2 residentes · 1 decisão · 1 utilidade · 2 entradas · 2 nós de contexto · 3 variáveis"),
				List.of(n("a", V, "isA(tPrev, TimeStep)", null, 175, 118), n("b", V, "isA(t, TimeStep)", null, 370, 118), n("c", V, "isA(sea, Sea)", null, 540, 118), n("d", C, "tPrev = Previous(t)", null, 250, 180), n("e", C, "¬ IsFirstTimeStep(t)", null, 465, 180), n("f", I, ACTUAL + "(sea, tPrev)", before, 180, 265),
						n("g", I, CATCH + "(sea, tPrev)", before, 520, 265), n("h", R, ACTUAL + "(sea, t)", states, 180, 365), n("i", R, SURVEY + "(sea, t)", states, 520, 365), n("j", D, CATCH + "(sea, t)", states, 180, 490), n("k", U, "UtilitySea(sea, t)", null, 520, 490)),
				new String[][] { { "f", "h" }, { "g", "h" }, { "h", "i" }, { "i", "j" }, { "j", "k" } }, sel));
	}

	static JComponent tree(String sel) {
		return MebnEditor2Mockups.side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), g(8), DesignKit.item(0, null, "MEBN", "2 MFrags", false), MebnEditor2Mockups.fold("FisherMFrag", true, false), DesignKit.item(24, DesignKit.glyph(R), ACTUAL + "(sea, t)", null, false),
				DesignKit.item(24, DesignKit.glyph(R), "ObservedFishVolume(s…", null, false), DesignKit.item(24, DesignKit.glyph(D), "AllowableCatchVolum…", null, sel.equals("j")), DesignKit.item(24, DesignKit.glyph(U), "UtilitySea(sea, t)", null, sel.equals("k")), DesignKit.item(24, DesignKit.glyph(I), "ActualFishVolume(sea…", null, false),
				DesignKit.item(24, DesignKit.glyph(I), "AllowableCatchVolu…", null, false), DesignKit.item(24, DesignKit.glyph(C), "tPrev = Previous(t)", null, false), DesignKit.item(24, DesignKit.glyph(C), "¬ IsFirstTimeStep(t)", null, false), MebnEditor2Mockups.fold("ReferenceMFrag", false, false)));
	}

	static JLabel say(String html) {
		return DesignKit.wrapped(html, PX, 12.5f, DesignKit.p.text());
	}

	static JLabel quiet(String html) {
		return DesignKit.wrapped(html, PX, 12f, DesignKit.p.mutedText());
	}

	static JComponent left(JComponent c) {
		return DesignKit.row(0, c, DesignKit.push());
	}

	static String opened() {
		return t("Opened as PR-OWL 2 Decision.", "Aberto como PR-OWL 2 Decision.");
	}

	static JComponent decisionInspector() {
		return MebnEditor2Mockups.inspector(D, t("Decision node", "Nó de decisão"), quiet(t("A choice that you make. It has options, not probabilities.", "Uma escolha sua. Tem opções, não probabilidades.")), g(14), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field(CATCH, ""), g(16), MebnEditor2Mockups.head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), g(6),
				MebnEditor2Mockups.pair("sea", "Sea"), g(3), MebnEditor2Mockups.pair("t", "TimeStep"), g(16), MebnEditor2Mockups.head(t("Options", "Opções"), t("Edit…", "Editar…")), g(6), DesignKit.row(6, DesignKit.chip("High"), DesignKit.chip("Low"), DesignKit.chip("Medium"), DesignKit.push()), g(18),
				MebnEditor2Mockups.head(t("Known when deciding", "Conhecido ao decidir"), null), g(4), DesignKit.item(-8, DesignKit.glyph(R), SURVEY + "(sea, t)", null, false), g(14), MebnEditor2Mockups.head(t("Leads to", "Leva a"), null), g(4), DesignKit.item(-8, DesignKit.glyph(U), "UtilitySea(sea, t)", null, false),
				DesignKit.item(-8, DesignKit.glyph(R), ACTUAL + "(sea, t)", null, false), g(2), quiet(t("One time step later.", "Um passo de tempo depois.")), g(16), MebnEditor2Mockups.head(t("Description", "Descrição"), null), g(6), DesignKit.field("", t("What does this node mean?", "O que este nó significa?")));
	}

	static JComponent decisionNode() {
		return editor(false, tree("j"), fisher("j"), decisionInspector(), opened());
	}

	// ---- 2: the menu with the plug-in's nodes ----

	static JComponent choice(DesignKit.Kind k, String name, String what, boolean on) {
		JPanel x = new DesignKit.Rounded(on ? DesignKit.p.selectionFill() : null, null, 6);
		x.setLayout(new BorderLayout(10, 0));
		x.add(new JLabel(DesignKit.glyph(k)), BorderLayout.WEST);
		x.add(DesignKit.column(DesignKit.strong(name), g(1), DesignKit.caption(what)));
		return DesignKit.wide(DesignKit.pad(x, 6, 10, 6, 10));
	}

	static JComponent moreNodes() {
		JComponent base = editor(false, tree(""), fisher(null), MebnEditor2Mockups.inspector(DesignKit.Kind.MFRAG, "MFrag", DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("FisherMFrag", ""), g(16), MebnEditor2Mockups.head(t("Defined here", "Definidos aqui"), null), g(4), DesignKit.item(-8, DesignKit.glyph(R), ACTUAL + "(sea, t)", null, false),
				DesignKit.item(-8, DesignKit.glyph(R), SURVEY + "(sea, t)", null, false), DesignKit.item(-8, DesignKit.glyph(D), CATCH + "(sea, t)", null, false), DesignKit.item(-8, DesignKit.glyph(U), "UtilitySea(sea, t)", null, false), g(16), MebnEditor2Mockups.head(t("Description", "Descrição"), null), g(6),
				DesignKit.field("", t("What is this MFrag about?", "De que trata esta MFrag?"))), opened());
		JPanel m = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		m.setLayout(new BorderLayout());
		m.add(DesignKit.column(choice(D, t("Decision", "Decisão"), t("A choice that you make", "Uma escolha sua"), true), choice(U, t("Utility", "Utilidade"), t("How good an outcome is, as a number", "Quão bom é um resultado, em número"), false), MebnEditor2Mockups.line(),
				choice(DesignKit.Kind.MFRAG, t("Identity", "Identidade"), t("From MEBN", "Do MEBN"), false)));
		DesignKit.pad(m, 6, 5, 6, 5);
		return MebnEditor2Mockups.over(base, m, DesignKit.pt ? 868 : 822, 210, 270, 154, false);
	}

	// ---- 3: a utility node and its values ----

	static JComponent valueRow(String option, String value, boolean top) {
		return DesignKit.row(8, top ? DesignKit.strong(option) : DesignKit.body(option), DesignKit.push(), top ? DesignKit.strong(value) : DesignKit.body(value));
	}

	static JComponent utility() {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("MEBN", "FisherMFrag", "", List.of(n("i", R, SURVEY + "(sea, t)", "High · Low · Medium", 180, 105), n("j", D, CATCH + "(sea, t)", "High · Low · Medium", 180, 225), n("k", U, "UtilitySea(sea, t)", null, 540, 225)), new String[][] { { "i", "j" }, { "j", "k" } }, "k")));
		JPanel d = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		DesignKit.edge(d, 1, 0, 0, 0);
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("Values of UtilitySea(sea, t)", "Valores de UtilitySea(sea, t)")), DesignKit.text(t("✓ No problems", "✓ Sem problemas"), Font.PLAIN, 12.5f, C.line()), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Apply", "Aplicar"))), 8, 14, 8, 14), BorderLayout.NORTH);
		String[] lines = { "if all sea have (" + CATCH + " = High) [", "  utility = 100", "] else if all sea have (" + CATCH + " = Medium) [", "  utility = 1", "] else [", "  utility = 0", "]" };
		d.add(new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				g.setColor(DesignKit.p.canvas());
				g.fillRect(0, 0, getWidth(), getHeight());
				Font f = DesignKit.mono(12f);
				for (int i = 0; i < lines.length; i++) {
					int y = 26 + i * 22, px = 42;
					g.setFont(f);
					g.setColor(DesignKit.p.mutedText());
					g.drawString("" + (i + 1), 18, y);
					for (String w : lines[i].split("(?<=\\W)|(?=\\W)")) {
						boolean key = w.matches("if|all|have|else");
						g.setColor(key ? D.line() : w.matches("High|Medium") ? R.line() : w.equals(CATCH) ? V.line() : DesignKit.p.text());
						g.setFont(key ? f.deriveFont(Font.BOLD) : f);
						g.drawString(w, px, y);
						px += g.getFontMetrics().stringWidth(w);
					}
				}
				g.dispose();
			}
		});
		JComponent insert = DesignKit.column(DesignKit.tabs(0, t("Insert", "Inserir"), t("Check", "Verificação")), g(8), DesignKit.caption(t("Parents", "Pais")), DesignKit.item(-6, DesignKit.glyph(D), CATCH, null, false), g(8), DesignKit.caption(t("The value", "O valor")), g(4), left(DesignKit.chip("utility")), g(10),
				DesignKit.caption(t("Conditions", "Condições")), g(4), DesignKit.row(4, DesignKit.chip("if any"), DesignKit.chip("if all"), DesignKit.chip("else"), DesignKit.push()));
		d.add(DesignKit.pad(DesignKit.width(insert, 216), 4, 12, 10, 12), BorderLayout.EAST);
		x.add(DesignKit.pref(d, 1, 272), BorderLayout.SOUTH);
		JComponent ins = MebnEditor2Mockups.inspector(U, t("Utility node", "Nó de utilidade"), quiet(t("How good each outcome is, as a number. A higher number is better.", "Quão bom é cada resultado, em número. Quanto maior, melhor.")), g(14), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("UtilitySea", ""), g(16),
				MebnEditor2Mockups.head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), g(6), MebnEditor2Mockups.pair("sea", "Sea"), g(3), MebnEditor2Mockups.pair("t", "TimeStep"), g(18), MebnEditor2Mockups.head(t("Depends on", "Depende de"), null), g(4), DesignKit.item(-8, DesignKit.glyph(D), CATCH + "(sea, t)", null, false), g(16),
				DesignKit.strong(t("What it says, for one sea", "O que ele diz, para um mar")), g(8), valueRow("High", "100", true), g(4), valueRow("Medium", "1", false), g(4), valueRow("Low", "0", false), g(10), quiet(t("Only this decision changes it. ActualFishVolume doesn't.", "Só esta decisão o altera. ActualFishVolume não altera.")));
		return editor(false, tree("k"), x, ins, t("UtilitySea(sea, t): the values have no problems.", "UtilitySea(sea, t): os valores não têm problemas."));
	}

	// ---- 4: options ----

	static JComponent options() {
		JComponent base = editor(false, tree("j"), fisher("j"), decisionInspector(), opened());
		JComponent second = CoreMockups.box(t("Only between copies of the same decision node", "Só entre cópias do mesmo nó de decisão"), true);
		for (Component c : second.getComponents()) {
			c.setEnabled(false);
		}
		JComponent content = DesignKit.column(DesignKit.tabs(1, t("Knowledge base", "Base de conhecimento"), t("SSBN algorithm", "Algoritmo de SSBN"), t("Miscellaneous", "Diversos")), g(16), DesignKit.section(t("How should questions be answered?", "Como as perguntas devem ser respondidas?")), g(8),
				CoreMockups.algorithm(t("Choose from the question", "Escolher pela pergunta"), t("A decision graph when the question is about a decision, the default algorithm otherwise.", "Um grafo de decisão quando a pergunta é sobre uma decisão, o algoritmo padrão nos outros casos."), true), g(2),
				CoreMockups.algorithm(t("Default algorithm", "Algoritmo padrão"), t("Builds the network from the evidence, then calculates the answer exactly.", "Constrói a rede a partir das evidências e calcula a resposta exatamente."), false), g(2),
				CoreMockups.algorithm(t("Bayes-Ball algorithm", "Algoritmo Bayes-Ball"), t("The same, but leaves out nodes that can't change the answer.", "O mesmo, mas deixa de fora nós que não mudam a resposta."), false), g(2),
				CoreMockups.algorithm(t("Grounded Gibbs sampling", "Amostragem de Gibbs"), t("An approximate answer, by sampling.", "Uma resposta aproximada, por amostragem."), false), g(2),
				CoreMockups.algorithm(t("Decision graph (SSID generator)", "Grafo de decisão (gerador de SSID)"), t("Works out the best choice of each decision. From the MEDG plug-in.", "Calcula a melhor escolha de cada decisão. Do plug-in MEDG."), false), g(18),
				DesignKit.section(t("Settings for decision graphs", "Configurações dos grafos de decisão")), g(6), CoreMockups.box(t("Connect decisions that the model leaves without an order", "Conectar decisões que o modelo deixa sem ordem"), false),
				DesignKit.pad(DesignKit.caption(t("The best choice needs to know which decision comes first. This adds the missing arcs.", "A melhor escolha precisa saber qual decisão vem primeiro. Isto adiciona os arcos que faltam.")), 0, 24, 0, 0), g(6), DesignKit.pad(second, 0, 24, 0, 0),
				DesignKit.pad(DesignKit.caption(t("Such as " + CATCH + " of 2014 and of 2015. Applies when the box above is ticked.", "Como " + CATCH + " de 2014 e de 2015. Vale quando a caixa acima está marcada.")), 0, 48, 0, 0));
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.row(0, DesignKit.text(t("MEBN options", "Opções de MEBN"), Font.BOLD, 16f, DesignKit.p.text()), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 14, 20, 8, 18), BorderLayout.NORTH);
		d.add(DesignKit.pad(PlugInKit.north(content), 4, 20, 4, 20));
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK")), 12, 22, 16, 20), BorderLayout.SOUTH);
		return MebnEditor2Mockups.over(base, d, (PlugInKit.W - 620) / 2, 140, 620, 570, true);
	}

	// ---- 5: ask ----

	static JComponent ask() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), g(6), DesignKit.search(t("Filter 5 nodes", "Filtrar 5 nós")), g(6)));
		c.addAll(List.of(DesignKit.item(0, DesignKit.glyph(R), ACTUAL + "(sea, t)", null, false), DesignKit.item(0, DesignKit.glyph(D), CATCH + "(sea, t)", null, true), DesignKit.item(0, DesignKit.glyph(R), "IsFirstTimeStep(t)", null, false), DesignKit.item(0, DesignKit.glyph(R), SURVEY + "(sea, t)", null, false), DesignKit.item(0, DesignKit.glyph(R), "Previous(t)", null, false)));
		c.addAll(List.of(g(16), DesignKit.strong(t("For which entities?", "Para quais entidades?")), g(8), DesignKit.caption("sea · Sea"), g(3), DesignKit.combo("NORTHSEA"), g(10), DesignKit.caption("t · TimeStep"), g(3), DesignKit.combo("YEAR2015"), g(16),
				DesignKit.note(t("<b>This is a decision.</b> The answer is a decision graph: what each option is worth, and the best choice.", "<b>Isto é uma decisão.</b> A resposta é um grafo de decisão: quanto vale cada opção, e a melhor escolha."), 172, false), g(12), DesignKit.caption(t("Uses the 14 observations in the knowledge base.", "Usa as 14 observações da base.")), g(12),
				DesignKit.row(8, DesignKit.primary(t("Ask", "Perguntar")), DesignKit.push())));
		return editor(true, tree("j"), fisher("j"), MebnEditor2Mockups.inspector(null, t("Ask a question", "Fazer uma pergunta"), c.toArray(new JComponent[0])), t("Knowledge base loaded: 6 entities, 14 observations.", "Base de conhecimento carregada: 6 entidades, 14 observações."));
	}

	// ---- 6 to 8: the decision graph ----

	/** A card with the node's name on one line and its entities on the next, so that neither is cut. */
	record Card(String name, String year, DesignKit.Kind kind, double cx, double cy, Object[][] rows, int seen, boolean sel) {
		Rectangle2D box() {
			double w = kind == U ? 250 : 232, h = kind == U ? 84 : rows == null ? 76 : 50 + rows.length * 19;
			return new Rectangle2D.Double(cx - w / 2, cy - h / 2, w, h);
		}
	}

	static void draw(Graphics2D g, Card c) {
		Rectangle2D b = c.box();
		double x = b.getX(), y = b.getY(), w = b.getWidth();
		String who = "NORTHSEA, YEAR" + c.year;
		if (c.kind == U) {
			Shape s = DesignKit.shape(U, x, y, w, b.getHeight());
			g.setColor(U.fill());
			g.fill(s);
			g.setColor(U.line());
			g.setStroke(new BasicStroke(1.4f));
			g.draw(s);
			CoreMockups.centre(g, c.name, DesignKit.font(Font.BOLD, 12.5f), DesignKit.p.text(), c.cx, c.cy - 2);
			CoreMockups.centre(g, who, DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), c.cx, c.cy + 14);
			return;
		}
		boolean de = c.kind == D;
		Color ev = DesignKit.p.evidence();
		RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, b.getHeight(), de ? 4 : 14, de ? 4 : 14);
		if (c.sel) {
			PlugInKit.halo(g, s);
		}
		g.setColor(DesignKit.panel());
		g.fill(s);
		if (c.seen >= 0) {
			g.setColor(DesignKit.alpha(ev, DesignKit.p.isDarkPalette() ? 46 : 28));
			g.fill(new Rectangle2D.Double(x + 1, y + 46 + c.seen * 19, w - 2, 19));
		}
		g.setColor(c.seen >= 0 ? ev : c.sel ? DesignKit.p.accent() : de ? D.line() : DesignKit.outline());
		g.setStroke(new BasicStroke(c.seen >= 0 || c.sel ? 2.2f : 1.4f));
		g.draw(s);
		g.setFont(DesignKit.font(Font.BOLD, 12.5f));
		g.setColor(DesignKit.p.text());
		g.drawString(c.name, (float) x + 12, (float) y + 19);
		g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
		g.setColor(DesignKit.p.mutedText());
		g.drawString(who, (float) x + 12, (float) y + 35);
		if (de && c.seen < 0) {
			String v = t("expected value", "valor esperado");
			g.drawString(v, (float) (x + w - 12 - g.getFontMetrics().stringWidth(v)), (float) y + 35);
		}
		if (c.seen >= 0) {
			CoreMockups.check(g, x + w - 16, y + 16);
		}
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(x + 1, y + 43, w - 2, 1));
		if (c.rows == null) {
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(t("Decide YEAR2012 first", "Decida YEAR2012 primeiro"), (float) x + 12, (float) y + 63);
			return;
		}
		double top = DesignKit.largest(c.rows), bw = 66;
		for (int i = 0; i < c.rows.length; i++) {
			double by = y + 46 + i * 19, v = (Double) c.rows[i][1];
			boolean most = v == top;
			g.setFont(DesignKit.font(c.seen == i || de && c.seen < 0 && most ? Font.BOLD : Font.PLAIN, 12f));
			g.setColor(c.seen >= 0 && c.seen != i ? DesignKit.p.mutedText() : DesignKit.p.text());
			g.drawString((String) c.rows[i][0], (float) x + 12, (float) by + 14);
			if (de) {
				String q = c.seen < 0 ? CoreMockups.value(v) : c.seen == i ? t("your decision", "sua decisão") : "—";
				g.drawString(q, (float) (x + w - 12 - g.getFontMetrics().stringWidth(q)), (float) by + 14);
				if (c.seen < 0 && most) {
					g.setFont(DesignKit.font(Font.BOLD, 11f));
					g.setColor(DesignKit.p.accent());
					g.drawString(t("best choice", "melhor escolha"), (float) x + 72, (float) by + 14);
				}
				continue;
			}
			String q = DesignKit.percent(v);
			g.drawString(q, (float) (x + w - bw - 22 - g.getFontMetrics().stringWidth(q)), (float) by + 14);
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, bw, 6, 6, 6));
			if (v > .0005) {
				g.setColor(c.seen >= 0 ? ev : DesignKit.bar(most));
				g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, Math.max(3, bw * v), 6, 6, 6));
			}
		}
	}

	static Object[][] hlm(double h, double l, double m) {
		return new Object[][] { { "High", h }, { "Low", l }, { "Medium", m } };
	}

	/** The seven nodes around the decision of 2015. */
	static JComponent around(boolean decided) {
		double l = 190, r = 548;
		Object[][] worth = hlm(400, 300, 301);
		int hi = decided ? 0 : -1;
		List<Card> c = List.of(new Card(ACTUAL, "2014", R, l, 74, decided ? hlm(.008838043, .81548554, .1756764) : null, -1, false), new Card(CATCH, "2014", D, r, 74, worth, hi, false), new Card(ACTUAL, "2015", R, l, 236, decided ? hlm(2.7110575E-5, .99994576, 2.7110575E-5) : null, -1, false),
				new Card(SURVEY, "2015", R, r, 236, hlm(0, 1, 0), 1, false), new Card(CATCH, "2015", D, r, 398, worth, hi, !decided), new Card(ACTUAL, "2016", R, l, 540, decided ? hlm(1.3555289E-6, .9999973, 1.3555289E-6) : null, -1, decided), new Card("UtilitySea", "2015", U, r, 540, null, -1, false));
		int[][] arcs = { { 0, 2 }, { 1, 2 }, { 2, 3 }, { 3, 4 }, { 4, 6 }, { 4, 5 }, { 2, 5 } };
		JPanel x = new JPanel(null) {
			final JComponent zoom = CoreMockups.zoom();
			{
				add(zoom);
			}

			@Override
			public void doLayout() {
				Dimension d = zoom.getPreferredSize();
				zoom.setBounds(getWidth() - d.width - 16, getHeight() - d.height - 14, d.width, d.height);
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				for (int[] a : arcs) {
					Rectangle2D f = c.get(a[0]).box(), h = c.get(a[1]).box();
					double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), e = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
					boolean on = c.get(a[0]).sel || c.get(a[1]).sel;
					DesignKit.arrow(g, s[0], s[1], e[0], e[1], on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 1.9f : 1.5f));
				}
				c.forEach(k -> draw(g, k));
				g.dispose();
			}
		};
		return shown(0, t("7 of 19 nodes", "7 de 19 nós"), x);
	}

	/** The canvas with the choice of what it shows above it. */
	static JComponent shown(int on, String count, JComponent canvas) {
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(8, DesignKit.body(t("Show", "Mostrar")), DesignKit.segments(on, t("Around the decision", "Em volta da decisão"), t("By time step", "Por passo de tempo")), DesignKit.caption(count), DesignKit.push(), DesignKit.button(t("Save as picture…", "Salvar como imagem…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 6, 14, 6, 14);
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(tools, BorderLayout.NORTH);
		x.add(canvas);
		return x;
	}

	static JComponent graphSide(boolean decided, String sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption(decided ? "7" : "3")), g(6)));
		if (decided) {
			c.addAll(List.of(DesignKit.caption(t("Your decisions", "Suas decisões")), g(2)));
			for (int y = 2012; y < 2016; y++) {
				c.add(MebnEditor2Mockups.seen("YEAR" + y, "High", true));
			}
			c.add(g(8));
		}
		c.addAll(List.of(DesignKit.caption(t("From the knowledge base", "Da base de conhecimento")), g(2), DesignKit.caption(SURVEY), g(2), MebnEditor2Mockups.seen("YEAR2013", "High", false), MebnEditor2Mockups.seen("YEAR2014", "Medium", false), MebnEditor2Mockups.seen("YEAR2015", "Low", false), g(16), DesignKit.section(t("Decisions", "Decisões")), g(6), DesignKit.caption(CATCH), g(2)));
		for (int y = 2012; y < 2017; y++) {
			c.add(DesignKit.item(0, DesignKit.glyph(D), "YEAR" + y, decided && y < 2016 ? "High ✓" : y == 2012 ? t("any choice", "qualquer uma") : y == 2016 && !decided ? "High" : "High  " + CoreMockups.value(400), sel.equals("" + y)));
		}
		c.addAll(List.of(g(16), DesignKit.section(t("Nodes", "Nós")), g(6), DesignKit.search(t("Filter 19 nodes", "Filtrar 19 nós")), g(6), DesignKit.item(0, DesignKit.glyph(R), ACTUAL, t("5 years", "5 anos"), sel.equals("fish")), DesignKit.item(0, DesignKit.glyph(R), SURVEY, t("4 years", "4 anos"), false), DesignKit.item(0, DesignKit.glyph(U), "UtilitySea", t("5 years", "5 anos"), false)));
		return CoreMockups.top(DesignKit.all(c));
	}

	/** The graph opens as a network of its own, as the MEBN editor 2.0's page says. */
	static JComponent network(boolean decided, String sel, JComponent centre, JComponent right, String status) {
		JComponent doc = CoreMockups.document(1, null, graphSide(decided, sel), centre, right);
		CoreMockups.undo = decided;
		return CoreMockups.app(2, doc, status, null, t("Start", "Início"), FILE, CATCH + "(NORTHSEA, YEAR2015) ");
	}

	static JComponent answer(boolean decided) {
		String status = t("Decision graph built from 14 observations: 19 nodes, 20 arcs.", "Grafo de decisão construído com 14 observações: 19 nós, 20 arcos.");
		if (decided) {
			JComponent table = MebnLearningMockups.table(new int[] { 112 }, 30, 0, new String[] { t("YEAR2015", "YEAR2015"), t("Low in YEAR2016", "Low em YEAR2016") }, new Object[] { "High ✓", DesignKit.percent(.9999973) }, new Object[] { "Medium", DesignKit.percent(.99997145) }, new Object[] { "Low", DesignKit.percent(.9) });
			return network(true, "fish", around(true), CoreMockups.inspector(R, ACTUAL, DesignKit.caption("NORTHSEA, YEAR2016"), g(14), DesignKit.strong(t("What your decisions lead to", "A que suas decisões levam")), g(4),
					say(t("It will be <b>Low</b>, almost for certain.", "Será <b>Low</b>, quase com certeza.")), g(18), DesignKit.strong(t("And with another choice in YEAR2015?", "E com outra escolha em YEAR2015?")), g(8), table, g(8),
					say(t("With <b>Low</b> in YEAR2015, High and Medium get 5.0% each.", "Com <b>Low</b> em YEAR2015, High e Medium ficam com 5,0% cada.")), g(18), DesignKit.note(t("<b>The best choice doesn't count this.</b> UtilitySea depends only on AllowableCatchVolume.", "<b>A melhor escolha não conta isto.</b> UtilitySea depende só de AllowableCatchVolume."), 172, false), g(8),
					left(DesignKit.link(t("Open UtilitySea in the model", "Abrir UtilitySea no modelo")))), t("4 decisions taken. The expected value is 400.0.", "4 decisões tomadas. O valor esperado é 400,0."));
		}
		return network(false, "2015", around(false), CoreMockups.inspector(D, CATCH, DesignKit.caption("NORTHSEA, YEAR2015"), g(14), DesignKit.strong(t("Best choice: High", "Melhor escolha: High")), g(4),
				say(t("Expected value <b>400.0</b> with High, <b>301.0</b> with Medium and <b>300.0</b> with Low. High is worth 99.0 more than Medium.", "Valor esperado de <b>400,0</b> com High, <b>301,0</b> com Medium e <b>300,0</b> com Low. High vale 99,0 a mais que Medium.")), g(6),
				quiet(t("Counts all the years, with the best choice in each of the others.", "Conta todos os anos, com a melhor escolha em cada um dos outros.")), g(18), DesignKit.strong(t("What did you decide?", "O que você decidiu?")), g(4), CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio("High", false), CoreMockups.radio("Low", false), CoreMockups.radio("Medium", false), g(16),
				DesignKit.strong(t("Known when deciding", "Conhecido ao decidir")), g(4), DesignKit.item(-8, DesignKit.glyph(R), SURVEY, "Low ✓", false), g(14), DesignKit.strong(t("Leads to", "Leva a")), g(4), DesignKit.item(-8, DesignKit.glyph(U), "UtilitySea", "2015", false), DesignKit.item(-8, DesignKit.glyph(R), ACTUAL, "2016", false)), status);
	}

	/** All 19 nodes, one column for each year and one row for each node of the model. */
	static JComponent byYear() {
		String[][] fish = { { "High", "56.6" }, { "Low", "62.9" }, { "Low", "81.5" }, { "Low", ">99.9" }, { "Low", ">99.9" } }, survey = { null, { "High", null }, { "Medium", null }, { "Low", null }, { "Low", "90.0" } };
		JComponent canvas = new JComponent() {
			final double gap = 22, w = 98, h = 56, left = 132;
			final int[] at = { 60, 186, 312, 438 };

			double x(int year) {
				return left + year * (w + gap);
			}

			void cell(Graphics2D g, DesignKit.Kind k, int year, int row, String value, String line, boolean seen, boolean sel) {
				Shape s = DesignKit.shape(k, x(year), at[row], w, h);
				if (sel) {
					PlugInKit.halo(g, s);
				}
				g.setColor(k == U ? U.fill() : DesignKit.panel());
				g.fill(s);
				if (seen) {
					g.setColor(DesignKit.alpha(DesignKit.p.evidence(), DesignKit.p.isDarkPalette() ? 46 : 28));
					g.fill(s);
				}
				g.setColor(seen ? DesignKit.p.evidence() : sel ? DesignKit.p.accent() : k == R ? DesignKit.outline() : k.line());
				g.setStroke(new BasicStroke(seen || sel ? 2.1f : 1.3f));
				g.draw(s);
				double c = x(year) + w / 2;
				CoreMockups.centre(g, value, DesignKit.font(Font.BOLD, 13f), DesignKit.p.text(), c, at[row] + (line == null ? 33 : 26));
				if (line != null) {
					CoreMockups.centre(g, line, DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), c, at[row] + 43);
				}
				if (seen) {
					CoreMockups.check(g, x(year) + w - 14, at[row] + 14);
				}
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				DesignKit.Kind[] kind = { R, R, D, U };
				for (int y = 0; y < 5; y++) {
					CoreMockups.centre(g, "YEAR" + (2012 + y), DesignKit.font(Font.BOLD, 12.5f), DesignKit.p.mutedText(), x(y) + w / 2, 30);
				}
				Color arc = DesignKit.p.arc();
				BasicStroke line = new BasicStroke(1.5f);
				for (int y = 0; y < 5; y++) {
					double c = x(y) + w / 2;
					if (y > 0) {
						DesignKit.arrow(g, x(y - 1) + w, at[0] + 18, x(y), at[0] + 18, arc, line);
						// last year's catch, up the gap between two years, to this year's fish
						double turn = x(y) - gap / 2;
						Path2D q = new Path2D.Double();
						q.moveTo(x(y - 1) + w, at[2] + h / 2);
						q.lineTo(turn - 5, at[2] + h / 2);
						q.quadTo(turn, at[2] + h / 2, turn, at[2] + h / 2 - 5);
						q.lineTo(turn, at[0] + 43);
						q.quadTo(turn, at[0] + 38, turn + 5, at[0] + 38);
						q.lineTo(x(y) - 6, at[0] + 38);
						g.setColor(arc);
						g.setStroke(line);
						g.draw(q);
						DesignKit.head(g, x(y), at[0] + 38, 0, arc);
						DesignKit.arrow(g, c, at[0] + h, c, at[1], arc, line);
						DesignKit.arrow(g, c, at[1] + h, c, at[2], arc, line);
						DesignKit.arrow(g, c, at[2] + h, c, at[3], arc, line);
					}
				}
				for (int r = 0; r < 4; r++) { // the row's name, broken where a capital starts a word
					String[] word = r == 0 ? new String[] { "Actual", "FishVolume" } : r == 1 ? new String[] { "Observed", "FishVolume" } : r == 2 ? new String[] { "Allowable", "CatchVolume" } : new String[] { "UtilitySea" };
					DesignKit.glyph(kind[r]).paintIcon(null, g, 14, at[r] + (word.length == 1 ? 21 : 13));
					g.setFont(DesignKit.font(Font.BOLD, 12.5f));
					g.setColor(DesignKit.p.text());
					for (int k = 0; k < word.length; k++) {
						g.drawString(word[k], 38f, at[r] + (word.length == 1 ? 32f : 24f + k * 16));
					}
				}
				for (int y = 0; y < 5; y++) {
					cell(g, R, y, 0, fish[y][0], number(fish[y][1]), false, false);
					if (survey[y] != null) {
						cell(g, R, y, 1, survey[y][0], survey[y][1] == null ? t("observed", "observado") : number(survey[y][1]), survey[y][1] == null, false);
					}
					cell(g, D, y, 2, "High", y < 4 ? t("your decision", "sua decisão") : t("best choice", "melhor escolha"), y < 4, y == 0);
					cell(g, U, y, 3, y == 0 ? "0" : "100", null, false, false);
				}
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.setColor(DesignKit.p.mutedText());
				g.drawString(t("Each card shows the most likely state. The values add up to 400.", "Cada cartão mostra o estado mais provável. Os valores somam 400."), (float) left, getHeight() - 20f);
				g.dispose();
			}
		};
		JComponent ins = CoreMockups.inspector(D, CATCH, DesignKit.caption("NORTHSEA, YEAR2012"), g(14), DesignKit.strong(t("Every option is worth the same", "Todas as opções valem o mesmo")), g(4), say(t("Before you decided, High, Low and Medium were all worth <b>400.0</b>.", "Antes da sua decisão, High, Low e Medium valiam <b>400,0</b>.")), g(18),
				DesignKit.strong(t("Why", "Por quê")), g(4), say(t("Nothing in this graph gives this decision a value. YEAR2012 is the first time step, and FisherMFrag has the condition <b>¬&nbsp;IsFirstTimeStep(t)</b>, so UtilitySea is not connected to it.", "Nada neste grafo dá um valor a esta decisão. YEAR2012 é o primeiro passo de tempo, e a FisherMFrag tem a condição <b>¬&nbsp;IsFirstTimeStep(t)</b>, então UtilitySea não está conectado a ela.")), g(8),
				left(DesignKit.link(t("Open FisherMFrag", "Abrir a FisherMFrag"))), g(18), DesignKit.strong(t("What did you decide?", "O que você decidiu?")), g(4), CoreMockups.radio(t("Nothing yet", "Nada ainda"), false), CoreMockups.radio("High", true), CoreMockups.radio("Low", false), CoreMockups.radio("Medium", false), g(16), DesignKit.strong(t("Leads to", "Leva a")), g(4),
				DesignKit.item(-8, DesignKit.glyph(R), ACTUAL, "2013", false));
		return network(true, "2012", shown(1, t("19 of 19 nodes", "19 de 19 nós"), canvas), ins, t("4 decisions taken. The expected value is 400.0.", "4 decisões tomadas. O valor esperado é 400,0."));
	}

	static String number(String s) {
		return (DesignKit.pt ? s.replace('.', ',') : s) + "%";
	}
}
