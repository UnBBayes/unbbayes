import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of Learning 2.0 for docs/design/learning-2.md (#1153). Never shipped.
 *
 * <p>English pictures have the English example, Chest_Clinic_en.txt, which is still to be made; the file of today has
 * Portuguese names. The numbers are what Learning 1.17.0 gives for its own example, Chest_Clinic.txt (1,000 rows): the arcs and the
 * probabilities are those of docs/tutorials/learning.md and incremental-learning.md, and the share of resamples is
 * BootstrapArcStrength with GES and BIC, or MMHC and BIC, 200 resamples, seed 1. The gaps are the ones in
 * contact-lenses_missing.txt. Illustrative: the running screen's state and the times in the list of recent work.</p>
 */
public final class LearningMockups {
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;
	static final String[][] STEPS = { { "Data", "Dados" }, { "Variables", "Variáveis" }, { "Learn", "Aprender" }, { "Review", "Revisar" } };
	static final String[][] UPDATE = { { "Data", "Dados" }, { "Review", "Revisar" } };

	/** The English example has the same rows and columns as the Portuguese one. Only the names in its first line differ. */
	static final String[][] ENGLISH = { { "Tuberculose", "Tuberculosis" }, { "Fumante", "Smoking" }, { "Cance", "Cancer" }, { "TbOrca", "TbOrCa" }, { "Bronquite", "Bronchitis" }, { "Dispneia", "Dyspnoea" } };

	/** The example in the language of the window, without its ending. */
	static String example() {
		return DesignKit.t("Chest_Clinic_en", "Chest_Clinic");
	}

	/** A learning tab has nothing to save: the learned network is saved from its own tab. */
	static JComponent unsaved(java.util.function.Supplier<JComponent> tab) {
		CoreMockups.save = false;
		try {
			return tab.get();
		} finally {
			CoreMockups.save = true;
		}
	}

	static String t(String en, String pt) {
		return DesignKit.t(english(en), pt);
	}

	static String english(String s) {
		for (String[] e : ENGLISH) {
			s = s.replaceAll("\\b" + e[0] + "\\b", e[1]);
		}
		return s;
	}

	/** A name of the example, or a text with names, in the language of the window. */
	static String v(String s) {
		return t(s, s);
	}

	static String[] names() {
		return Arrays.stream(NAMES).map(LearningMockups::v).toArray(String[]::new);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-start", () -> unsaved(LearningMockups::start));
			s.put("02-data", () -> own(0, data(), t("1,000 rows, 8 variables. Nothing to fix.", "1.000 linhas, 8 variáveis. Nada a corrigir."), next(t("Continue to Variables", "Continuar para Variáveis"))));
			s.put("03-gaps", () -> unsaved(() -> PlugInKit.steps(t("Learning: contact-lenses_missing", "Aprendizagem: contact-lenses_missing"), t("Learn a network", "Aprender uma rede"), "contact-lenses_missing.txt", STEPS, lines(t("24 rows, 5 variables", "24 linhas, 5 variáveis")), 0, gaps(),
					t("12 values are missing, in 5 columns.", "12 valores estão faltando, em 5 colunas."), next(t("Continue to Variables", "Continuar para Variáveis")))));
			s.put("04-variables", () -> own(1, variables(), t("8 of 8 variables will be learned.", "8 de 8 variáveis serão aprendidas."), next(t("Continue to Learn", "Continuar para Aprender"))));
			s.put("05-learn", () -> own(2, learn(0), t("Ready to learn from 1,000 rows.", "Pronto para aprender com 1.000 linhas."), next(t("Learn the network", "Aprender a rede"))));
			s.put("06-known", () -> own(2, known(), t("1 arc required, 2 rules about order.", "1 arco exigido, 2 regras de ordem."), next(t("Learn the network", "Aprender a rede"))));
			s.put("07-order", () -> own(2, learn(2), t("K2 needs an order. Yours is the order of the file.", "O K2 precisa de uma ordem. A sua é a ordem do arquivo."), next(t("Learn the network", "Aprender a rede"))));
			s.put("08-running", () -> own(2, running(), t("You can keep working in the other tabs.", "Você pode continuar trabalhando nas outras abas."), DesignKit.button(t("Cancel", "Cancelar"))));
			s.put("09-review", () -> own(3, review(0), t("7 arcs learned with GES and BIC.", "7 arcos aprendidos com GES e BIC."), DesignKit.primary(t("Open the network", "Abrir a rede"))));
			s.put("10-direction", () -> own(3, review(1), t("2 arcs have a direction the data can't tell.", "Os dados não dizem a direção de 2 arcos."), DesignKit.primary(t("Open the network", "Abrir a rede"))));
			s.put("11-conflict", () -> own(3, review(2), t("You changed 2 directions.", "Você mudou 2 direções."), DesignKit.primary(t("Open the network", "Abrir a rede"))));
			s.put("12-compare", () -> own(3, compare(), t("Both learned from the same 1,000 rows.", "As duas aprendidas das mesmas 1.000 linhas."), DesignKit.button(t("Save the comparison…", "Salvar a comparação…")), DesignKit.button(t("Keep B", "Ficar com B")), DesignKit.primary(t("Keep A", "Ficar com A"))));
			s.put("13-learned", LearningMockups::learned);
			s.put("14-update", () -> update(0, updateData(), t("500 new rows, the same 8 columns.", "500 linhas novas, as mesmas 8 colunas."), DesignKit.primary(t("Update the network", "Atualizar a rede"))));
			s.put("15-update-review", () -> update(1, updateReview(), t("2 arcs added, none removed.", "2 arcos adicionados, nenhum removido."), DesignKit.button(t("Back", "Voltar")), DesignKit.button(t("Discard", "Descartar")), DesignKit.primary(t("Save as…", "Salvar como…"))));
			s.put("19-more-settings", () -> own(2, learn(4), t("Ready to learn from 1,000 rows.", "Pronto para aprender com 1.000 linhas."), next(t("Learn the network", "Aprender a rede"))));
			s.put("18-from-settings", () -> fromFile(fromSettings(), t("Ready to learn from 1,012 rows.", "Pronto para aprender com 1.012 linhas."), next(t("Learn the network", "Aprender a rede"))));
			s.put("16-classifier", () -> unsaved(() -> PlugInKit.steps(t("Learning: contact-lenses", "Aprendizagem: contact-lenses"), t("Learn a classifier", "Aprender um classificador"), "contact-lenses.txt", STEPS, lines(t("24 rows, 5 variables", "24 linhas, 5 variáveis")), 1, classifier(), t("4 clues, 1 variable to predict.", "4 pistas, 1 variável a prever."), DesignKit.button(t("Back", "Voltar")), DesignKit.primary(t("Continue to Learn", "Continuar para Aprender")))));
			s.put("17-review-pt", () -> { // the page shows it as the Portuguese window, so it is that in every run; the last one, because the language stays
				DesignKit.pt = true;
				return own(3, review(0), "7 arcos aprendidos com GES e BIC.", DesignKit.primary("Abrir a rede"));
			});
		});
	}

	static JButton next(String s) {
		return DesignKit.primary(s);
	}

	static String[][] lines(String data) {
		return new String[][] { { data, data }, { "What to learn", "O que aprender" }, { "How, and what you know", "Como, e o que você sabe" }, { "The arcs it found", "Os arcos encontrados" } };
	}

	static JComponent own(int step, JComponent page, String status, JComponent... b) {
		JComponent[] all = b;
		if (step > 0 && !((JButton) b[0]).getText().equals(t("Cancel", "Cancelar"))) {
			all = new JComponent[b.length + 1];
			all[0] = DesignKit.button(t("Back", "Voltar"));
			System.arraycopy(b, 0, all, 1, b.length);
		}
		JComponent[] buttons = all;
		return unsaved(() -> PlugInKit.steps(t("Learning: ", "Aprendizagem: ") + example(), t("Learn a network", "Aprender uma rede"), example() + ".txt", STEPS, lines(t("1,000 rows, 8 variables", "1.000 linhas, 8 variáveis")), step, page, status, buttons));
	}

	/** Step 3 with the 1,012 rows of picture 18. */
	static JComponent fromFile(JComponent page, String status, JButton next) {
		return unsaved(() -> PlugInKit.steps(t("Learning: ", "Aprendizagem: ") + example(), t("Learn a network", "Aprender uma rede"), example() + ".txt", STEPS, lines(t("1,012 rows, 8 variables", "1.012 linhas, 8 variáveis")), 2, page, status, DesignKit.button(t("Back", "Voltar")), next));
	}

	static JComponent update(int step, JComponent page, String status, JComponent... b) {
		return unsaved(() -> PlugInKit.steps(t("Learning: clinic.net", "Aprendizagem: clinic.net"), t("Update a network with new data", "Atualizar uma rede com dados novos"), "clinic.net", UPDATE, new String[][] { { "500 new rows", "500 linhas novas" }, { "What changed", "O que mudou" } }, step, page, status, b));
	}

	static JComponent page(String title, String sub, JComponent c) {
		return MebnLearningMockups.page(title, sub, c);
	}

	// ---- start ----

	static JComponent start() {
		JComponent grid = MebnLearningMockups.grid(2, 14,
				task(t("Learn a network", "Aprender uma rede"), t("From a table with one case per row. UnBBayes finds which columns depend on which, and their probabilities.", "De uma tabela com um caso por linha. O UnBBayes descobre quais colunas dependem de quais, e suas probabilidades."),
						LearningMockups::tableToNet, DesignKit.primary(t("Choose a data file…", "Escolher um arquivo de dados…")), t("Try the example", "Experimentar o exemplo")),
				task(t("Update a network with new data", "Atualizar uma rede com dados novos"), t("You have a network and new rows arrived. UnBBayes changes only the arcs the new rows disagree with.", "Você tem uma rede e chegaram linhas novas. O UnBBayes muda só os arcos de que as linhas novas discordam."),
						g -> netPlus(g, true), DesignKit.button(t("Choose a network…", "Escolher uma rede…")), null),
				task(t("Fill in the tables of a network", "Preencher as tabelas de uma rede"), t("The arcs are yours and stay as they are. Only the probabilities are learned.", "Os arcos são seus e ficam como estão. Só as probabilidades são aprendidas."),
						g -> netPlus(g, false), DesignKit.button(t("Choose a network…", "Escolher uma rede…")), null),
				task(t("Learn a classifier", "Aprender um classificador"), t("Predict one column from the others. The clues can be states or scores.", "Preveja uma coluna a partir das outras. As pistas podem ser estados ou notas."),
						LearningMockups::star, DesignKit.button(t("Choose a data file…", "Escolher um arquivo de dados…")), null));
		JComponent recent = MebnLearningMockups.table(new int[] { 260, 330, 300, 170 }, 34, -1, new String[] { t("Recent", "Recentes"), t("Learned from", "Aprendido de"), t("Result", "Resultado"), t("When", "Quando"), "" },
				new Object[] { example(), t("1,000 rows, 8 variables", "1.000 linhas, 8 variáveis"), t("7 arcs", "7 arcos"), t("Today, 11:52", "Hoje, 11:52"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { "clinic.net", t("500 new rows", "500 linhas novas"), t("2 arcs added", "2 arcos adicionados"), t("Today, 11:40", "Hoje, 11:40"), DesignKit.link(t("Open", "Abrir")) });
		JPanel x = DesignKit.filled(new BorderLayout(0, 16), DesignKit.p.canvas());
		x.add(DesignKit.text(t("What do you want to learn?", "O que você quer aprender?"), Font.BOLD, 22f, DesignKit.p.text()), BorderLayout.NORTH);
		x.add(grid);
		x.add(recent, BorderLayout.SOUTH);
		return PlugInKit.app(false, t("Learning", "Aprendizagem"), DesignKit.pad(x, 22, 34, 22, 34), t("Ready.", "Pronto."), null);
	}

	static JComponent task(String title, String line, DesignKit.Draw d, JButton b, String link) {
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		x.setLayout(new BorderLayout(0, 8));
		x.add(DesignKit.column(DesignKit.text(title + " ", Font.BOLD, 16f, DesignKit.p.text()), g(5), PlugInKit.say(line, 500)), BorderLayout.NORTH);
		x.add(MebnLearningMockups.draw(400, 90, d));
		x.add(link == null ? DesignKit.row(12, b, DesignKit.push()) : DesignKit.row(12, b, DesignKit.link(link), DesignKit.push()), BorderLayout.SOUTH);
		return DesignKit.pad(x, 14, 18, 14, 18);
	}

	static void sheet(Graphics2D g, double x, double y, int cols, int rows, int accent) {
		double w = cols * 26, h = rows * 13;
		g.setColor(DesignKit.p.canvas());
		g.fill(new Rectangle2D.Double(x, y, w, h));
		g.setColor(DesignKit.p.tableHeader());
		g.fill(new Rectangle2D.Double(x, y, w, 13));
		if (accent > 0) {
			g.setColor(DesignKit.p.selectionFill());
			g.fill(new Rectangle2D.Double(x, y + h - accent * 13, w, accent * 13));
		}
		g.setColor(DesignKit.outline());
		g.setStroke(new BasicStroke(1f));
		for (int i = 0; i <= cols; i++) {
			g.draw(new Line2D.Double(x + i * 26, y, x + i * 26, y + h));
		}
		for (int i = 0; i <= rows; i++) {
			g.draw(new Line2D.Double(x, y + i * 13, x + w, y + i * 13));
		}
	}

	static void blob(Graphics2D g, double x, double y, DesignKit.Kind k) {
		Shape s = DesignKit.shape(k, x - 21, y - 11, 42, 22);
		g.setColor(k.fill());
		g.fill(s);
		g.setColor(k.line());
		g.setStroke(new BasicStroke(1.5f));
		g.draw(s);
	}

	static void tie(Graphics2D g, double x1, double y1, double x2, double y2, boolean on) {
		Rectangle2D a = new Rectangle2D.Double(x1 - 21, y1 - 11, 42, 22), b = new Rectangle2D.Double(x2 - 21, y2 - 11, 42, 22);
		double[] s = DesignKit.leave(a, x2, y2), e = DesignKit.leave(b, x1, y1);
		DesignKit.arrow(g, s[0], s[1], e[0], e[1], on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 2.2f : 1.4f));
	}

	static void go(Graphics2D g, double x) {
		DesignKit.arrow(g, x, 45, x + 46, 45, DesignKit.p.accent(), new BasicStroke(2.4f));
	}

	static void tableToNet(Graphics2D g) {
		sheet(g, 4, 12, 4, 5, 0);
		go(g, 128);
		tie(g, 260, 18, 224, 70, false);
		tie(g, 260, 18, 310, 70, false);
		tie(g, 224, 70, 310, 70, false);
		blob(g, 260, 18, CH);
		blob(g, 224, 70, CH);
		blob(g, 310, 70, CH);
	}

	static void netPlus(Graphics2D g, boolean arcs) {
		for (int k = 0; k < 2; k++) {
			double x = k * 276;
			tie(g, x + 60, 18, x + 25, 70, false);
			if (k == 0 && !arcs || k == 1) {
				tie(g, x + 60, 18, x + 110, 70, k == 1 && arcs);
			}
			blob(g, x + 60, 18, CH);
			blob(g, x + 25, 70, CH);
			blob(g, x + 110, 70, CH);
		}
		sheet(g, 146, 26, 2, 3, arcs ? 2 : 0);
		go(g, 206);
		if (!arcs) {
			for (double[] c : new double[][] { { 336, 18 }, { 301, 70 }, { 386, 70 } }) {
				g.setColor(DesignKit.p.accent());
				g.fill(new RoundRectangle2D.Double(c[0] - 12, c[1] - 4, 18, 3, 3, 3));
				g.fill(new RoundRectangle2D.Double(c[0] - 12, c[1] + 2, 9, 3, 3, 3));
			}
		}
	}

	static void star(Graphics2D g) {
		sheet(g, 4, 12, 4, 5, 0);
		g.setColor(DesignKit.alpha(DesignKit.p.accent(), 70));
		g.fill(new Rectangle2D.Double(82, 12, 26, 65));
		go(g, 128);
		for (int i = 0; i < 4; i++) {
			tie(g, 290, 18, 212 + i * 52, 70, false);
			blob(g, 212 + i * 52, 70, CH);
		}
		Shape s = DesignKit.shape(CH, 269, 7, 42, 22);
		g.setColor(DesignKit.p.selectionFill());
		g.fill(s);
		g.setColor(DesignKit.p.accent());
		g.setStroke(new BasicStroke(2f));
		g.draw(s);
	}

	// ---- data ----

	/** The first rows of Chest_Clinic.txt. */
	static final String[][] ROWS = { "No_Visit Absent Smoker Absent False Normal Present Present".split(" "), "No_Visit Absent Smoker Absent False Normal Absent Absent".split(" "), "No_Visit Absent Smoker Absent False Normal Absent Absent".split(" "), "No_Visit Absent NonSmoker Absent False Normal Absent Present".split(" "), "No_Visit Absent Smoker Absent False Normal Absent Absent".split(" "), "No_Visit Absent Smoker Absent False Normal Absent Absent".split(" "), "No_Visit Absent NonSmoker Absent False Normal Present Present".split(" "), "No_Visit Absent Smoker Present True Abnormal Present Present".split(" "), "No_Visit Absent NonSmoker Absent False Normal Absent Absent".split(" "), "No_Visit Absent NonSmoker Absent False Normal Absent Absent".split(" "), "No_Visit Absent Smoker Absent False Normal Absent Present".split(" "), "No_Visit Absent Smoker Absent False Normal Present Present".split(" ") };
	static final String[] NAMES = { "Asia", "Tuberculose", "Fumante", "Cance", "TbOrca", "XRay", "Bronquite", "Dispneia" };

	static JComponent source(String file, String line) {
		return DesignKit.wide(MebnLearningMockups.card(DesignKit.row(12, DesignKit.strong(t("File", "Arquivo")), DesignKit.body(file), DesignKit.caption(line), DesignKit.push(), DesignKit.button(t("Choose another…", "Escolher outro…")))));
	}

	static JComponent grid(int col, String[] head, String[][] rows, String gap) {
		int[] w = new int[head.length];
		Arrays.fill(w, col);
		Object[][] r = new Object[rows.length][];
		for (int i = 0; i < rows.length; i++) {
			r[i] = new Object[head.length];
			for (int k = 0; k < head.length; k++) {
				r[i][k] = rows[i][k].equals("?") ? hole(gap) : rows[i][k];
			}
		}
		return MebnLearningMockups.table(w, 32, -1, head, r);
	}

	static JComponent hole(String s) {
		JPanel x = DesignKit.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.weightx = 1;
		c.anchor = GridBagConstraints.WEST;
		JPanel r = new DesignKit.Rounded(DesignKit.p.warningFill(), DesignKit.p.warning(), 8);
		r.setLayout(new BorderLayout());
		r.add(DesignKit.text(s, Font.PLAIN, 12f, DesignKit.p.text()));
		x.add(DesignKit.pad(r, 2, 8, 2, 8), c);
		return x;
	}

	static JComponent reading(String counted) {
		return MebnLearningMockups.card(DesignKit.section(t("How it was read", "Como foi lido")), g(10), DesignKit.caption(t("Columns are separated by", "As colunas são separadas por")), g(3), DesignKit.combo(t("Spaces or tabs", "Espaços ou tabulações")), g(10),
				CoreMockups.box(t("The first row has the names", "A primeira linha tem os nomes"), true), g(4), CoreMockups.box(t("One column counts repeated rows", "Uma coluna conta linhas repetidas"), false), g(12), DesignKit.caption(t("Other values that mean “missing”", "Outros valores que significam “faltando”")), g(3), DesignKit.field("", ""), g(4), PlugInKit.quiet(counted, 235));
	}

	static JComponent data() {
		JComponent table = DesignKit.column(source(example() + ".txt", t("1,000 rows, 8 columns", "1.000 linhas, 8 colunas")), g(12), grid(94, names(), ROWS, ""), g(8), DesignKit.caption(t("The first 12 of 1,000 rows", "As primeiras 12 de 1.000 linhas")));
		return page(t("Your data", "Seus dados"), t("Check that the columns came out right.", "Confira se as colunas saíram certas."), MebnLearningMockups.beside(PlugInKit.north(table), PlugInKit.north(reading(t("? and an empty cell count already. Add codes such as -99, with commas between them.", "? e uma célula vazia já contam. Acrescente códigos como -99, separados por vírgulas."))), 280));
	}

	static JComponent gaps() {
		String[][] r = { "young myope ? reduced ?".split(" "), "young myope no normal soft".split(" "), "young ? yes reduced none".split(" "), "young myope yes normal hard".split(" "), "young hypermetrope no reduced none".split(" "), "? hypermetrope no normal soft".split(" "), "young hypermetrope ? reduced none".split(" "), "young hypermetrope yes normal hard".split(" "), "? myope no reduced none".split(" "), "pre-presbyopic myope no normal soft".split(" "), "pre-presbyopic myope yes reduced none".split(" "), "pre-presbyopic ? yes normal hard".split(" ") };
		JComponent table = DesignKit.column(source("contact-lenses_missing.txt", t("24 rows, 5 columns", "24 linhas, 5 colunas")), g(12), grid(150, new String[] { "age", "spectacle", "astigmatism", "tear", "contact" }, r, t("missing", "faltando")), g(8), DesignKit.caption(t("The first 12 of 24 rows", "As primeiras 12 de 24 linhas")));
		JComponent by = MebnLearningMockups.table(new int[] { 150 }, 26, -1, new String[] { t("Column", "Coluna"), t("Missing", "Faltando") }, new Object[] { "age", GAPS[0] }, new Object[] { "spectacle", GAPS[1] }, new Object[] { "astigmatism", GAPS[2] }, new Object[] { "tear", GAPS[3] }, new Object[] { "contact", GAPS[4] });
		JComponent side = DesignKit.column(MebnLearningMockups.card(DesignKit.section(t("Missing values", "Valores faltando")), g(8), by, g(12), DesignKit.caption(t("Other values that mean “missing”", "Outros valores que significam “faltando”")), g(3), DesignKit.field("", ""), g(4), PlugInKit.quiet(t("? and an empty cell count already. Add codes such as -99, with commas between them.", "? e uma célula vazia já contam. Acrescente códigos como -99, separados por vírgulas."), 235), g(12),
				PlugInKit.say(t("The recommended method still uses every row. How often each arc comes back can't be checked: that needs complete rows.", "O método recomendado ainda usa todas as linhas. Não dá para conferir quantas vezes cada arco se repete: para isso, as linhas precisam estar completas."), 235)));
		return page(t("Your data", "Seus dados"), t("Some values are missing. Check that they really are.", "Alguns valores estão faltando. Confira se faltam mesmo."), MebnLearningMockups.beside(PlugInKit.north(table), PlugInKit.north(side), 280));
	}

	/** Missing values in each column of contact-lenses_missing.txt. */
	static final String[] GAPS = { "4", "3", "2", "1", "2" };

	// ---- variables ----

	/** State, count, state, count: the 1,000 rows of Chest_Clinic.txt. */
	static final Object[][] COUNTS = { { "Asia", "No_Visit", 990, "Visit", 10 }, { "Tuberculose", "Absent", 994, "Present", 6 }, { "Fumante", "Smoker", 487, "NonSmoker", 513 }, { "Cance", "Absent", 942, "Present", 58 },
			{ "TbOrca", "False", 936, "True", 64 }, { "XRay", "Normal", 879, "Abnormal", 121 }, { "Bronquite", "Present", 439, "Absent", 561 }, { "Dispneia", "Present", 415, "Absent", 585 } };

	static JComponent variables() {
		Object[][] r = new Object[COUNTS.length][];
		for (int i = 0; i < r.length; i++) {
			Object[] c = COUNTS[i];
			int a = (Integer) c[2], b = (Integer) c[4];
			r[i] = new Object[] { MebnLearningMockups.tick("", true), DesignKit.strong(v((String) c[0])), DesignKit.row(12, part(most(a >= b), c[1]), part(most(b > a), c[3]), DesignKit.push()), MebnLearningMockups.draw(150, 20, g -> split(g, a / 1000d)),
					Math.min(a, b) < 30 ? warn(t("Only " + Math.min(a, b) + " rows with ", "Só " + Math.min(a, b) + " linhas com ") + (a < b ? c[1] : c[3])) : "" };
		}
		JComponent table = DesignKit.column(DesignKit.row(12, DesignKit.link(t("Select all", "Marcar todas")), DesignKit.link(t("Select none", "Desmarcar todas")), DesignKit.push()), g(8),
				MebnLearningMockups.table(new int[] { 34, 130, 210, 176 }, 38, 0, new String[] { "", t("Variable", "Variável"), t("States", "Estados"), t("Share of rows", "Parte das linhas"), t("Worth knowing", "Vale saber") }, r));
		JComponent side = MebnLearningMockups.card(DesignKit.section("Asia"), g(10), MebnLearningMockups.draw(230, 50, g -> MebnLearningMockups.bars(g, 236, new Object[][] { { "No_Visit", .99 }, { "Visit", .01 } }, 70)), g(8), PlugInKit.say(t("10 of the 1,000 rows say <b>Visit</b>. With so few, an arc here can be missed even if it is real.", "10 das 1.000 linhas dizem <b>Visit</b>. Com tão poucas, um arco aqui pode não ser encontrado mesmo que exista."), 235), g(10),
				PlugInKit.quiet(t("If you know of one, add it in the next step.", "Se você conhece um, adicione-o no próximo passo."), 235));
		return page(t("Which columns should the network have?", "Quais colunas a rede deve ter?"), t("Each one becomes a node, and its values become the states.", "Cada uma vira um nó, e seus valores viram os estados."), MebnLearningMockups.beside(PlugInKit.north(table), PlugInKit.north(side), 280));
	}

	static void split(Graphics2D g, double a) {
		double w = 150, y = 15;
		g.setColor(most(a >= .5));
		g.fill(new RoundRectangle2D.Double(0, y, w * a - 1, 8, 4, 4));
		g.setColor(most(a < .5));
		g.fill(new RoundRectangle2D.Double(w * a + 1, y, Math.max(2, w * (1 - a) - 1), 8, 4, 4));
	}

	/** The most common state has the accent colour, as in the panel. */
	static Color most(boolean yes) {
		return yes ? DesignKit.p.accent() : DesignKit.p.arc();
	}

	/** A state with the colour of its part of the bar. */
	static JComponent part(Color c, Object state) {
		JLabel l = DesignKit.body((String) state);
		l.setIcon(DesignKit.icon(10, 10, g -> {
			g.setColor(c);
			g.fill(new RoundRectangle2D.Double(0, 0, 10, 10, 3, 3));
		}));
		l.setIconTextGap(5);
		return l;
	}

	static JComponent warn(String s) {
		JLabel l = DesignKit.body(s);
		l.setIcon(MebnLearningMockups.warnIcon());
		l.setIconTextGap(6);
		return l;
	}

	// ---- learn ----

	static JComponent methods(int on) {
		String[][] m = { { t("Find the arcs from the data", "Encontrar os arcos a partir dos dados"), t("Recommended. Needs no order. The best single method in our tests. (GES)", "Recomendado. Não precisa de ordem. O melhor método individual nos nossos testes. (GES)") },
				{ t("Keep only the arcs that keep coming back", "Manter só os arcos que se repetem"), t("Learns 50 times from resampled rows and keeps what most runs agree on. Slower. (Tabu, averaged)", "Aprende 50 vezes com linhas reamostradas e mantém o que a maioria repete. Mais lento. (Tabu, média)") },
				{ t("I know the order of the variables", "Eu sei a ordem das variáveis"), t("Each variable can only depend on the ones before it. (K2)", "Cada variável só pode depender das anteriores. (K2)") },
				{ t("Test for independence", "Testar independência"), t("Leaves an arc out unless a test finds it. Needs many rows. (PC-stable)", "Deixa um arco de fora a menos que um teste o encontre. Precisa de muitas linhas. (PC-stable)") } };
		List<JComponent> c = new ArrayList<>();
		for (int i = 0; i < m.length; i++) {
			c.add(CoreMockups.algorithm(m[i][0], m[i][1], i == on));
			c.add(g(on == 2 ? 1 : 4)); // with the order, the page has one card more
		}
		c.add(DesignKit.pad(DesignKit.row(0, DesignKit.link(t("4 more methods: MMHC, Tabu, Hill climbing, B", "Mais 4 métodos: MMHC, Tabu, Subida de encosta, B")), DesignKit.push()), 6, 14, 2, 0));
		return MebnLearningMockups.card(DesignKit.section(t("Method", "Método")), g(8), DesignKit.all(c));
	}

	/** @param on the method that is chosen; 4 is the first one, with <i>More settings</i> open */
	static JComponent learn(int on) {
		JComponent left = DesignKit.column(methods(on % 4), g(on == 2 ? 8 : 12), on == 2 ? DesignKit.column(order(), g(8), settings(false)) : settings(on == 4));
		return page(t("How should it learn?", "Como aprender?"), on == 2 ? t("This method needs you to put the variables in order first.", "Este método precisa que você ponha as variáveis em ordem antes.")
				: t("The recommended choices are already set. You can press Learn the network now.", "As escolhas recomendadas já estão feitas. Você já pode clicar em Aprender a rede."), MebnLearningMockups.beside(PlugInKit.north(left), PlugInKit.north(knows()), 330));
	}

	/** Step 3 after a settings file was opened beside other data: its choices are made, and a note says what differs. */
	static JComponent fromSettings() {
		JComponent note = DesignKit.note(t("<b>These aren't the rows that the settings were saved with,</b> so the network can be another one.", "<b>Estas não são as linhas com que os ajustes foram salvos,</b> então a rede pode ser outra."), 700, true);
		JComponent changes = MebnLearningMockups.card(DesignKit.section(t("Your changes in Review", "Suas mudanças em Revisar")), g(6), PlugInKit.quiet(t("They are made again after learning. You can still change them.", "Elas são feitas de novo depois do aprendizado. Você ainda pode mudá-las."), 285), g(14),
				fact(t("Directions you chose", "Direções que você escolheu"), "2"), g(8), fact(t("Arcs you added", "Arcos que você adicionou"), t("none", "nenhum")), g(8), fact(t("Arcs you removed", "Arcos que você removeu"), "1"));
		return page(t("How should it learn?", "Como aprender?"), t("The choices come from Chest_Clinic_en.learning-settings.", "As escolhas vêm de Chest_Clinic.learning-settings."),
				MebnLearningMockups.beside(PlugInKit.north(DesignKit.column(note, g(12), methods(0), g(12), settings(false))), PlugInKit.north(DesignKit.column(knows(), g(12), changes)), 330));
	}

	/** One of the settings under <i>More settings</i>. */
	static JComponent setting(String name, String value, String line) {
		return DesignKit.row(10, DesignKit.fixed(DesignKit.body(name), 230), DesignKit.fixed(DesignKit.field(value, ""), 90), DesignKit.caption(line), DesignKit.push());
	}

	static JComponent settings(boolean more) {
		JComponent rest = !more ? g(0) : DesignKit.column(g(12), setting(t("Most parents for one variable", "Máximo de pais por variável"), "10", t("more parents need many more rows", "mais pais precisam de muito mais linhas")), g(6), setting(t("Most steps", "Máximo de passos"), "", t("empty: until nothing gets better", "vazio: até nada mais melhorar")), g(6),
				setting(t("Resamples", "Reamostras"), "200", t("for how often each arc comes back", "para quantas vezes cada arco se repete")), g(6), setting(t("Seed", "Semente"), "1", t("the same seed gives the same result", "a mesma semente dá o mesmo resultado")), g(8), CoreMockups.box(t("Also try turning arcs", "Tentar também inverter arcos"), true));
		return DesignKit.wide(MebnLearningMockups.card(DesignKit.row(10, DesignKit.section(t("Score", "Pontuação")), DesignKit.fixed(DesignKit.combo("BIC"), 110), DesignKit.caption(t("rewards fit, and charges for every extra number in a table", "premia o ajuste, e cobra por cada número a mais em uma tabela")), DesignKit.push(), DesignKit.link(more ? t("Fewer settings", "Menos ajustes") : t("More settings", "Mais ajustes"))), g(10),
				CoreMockups.box(t("Check how often each arc comes back", "Conferir quantas vezes cada arco se repete"), true), DesignKit.pad(DesignKit.row(0, PlugInKit.quiet(t("Learns again from 200 resamples of your rows, and counts how often each pair of columns was connected.", "Aprende de novo com 200 reamostras das suas linhas e conta quantas vezes cada par de colunas ficou ligado."), 620), DesignKit.push()), 2, 26, 0, 0), rest));
	}

	static JComponent order() {
		List<JComponent> chips = new ArrayList<>();
		for (int i = 0; i < NAMES.length; i++) {
			chips.add(i == 1 ? picked("2  " + v(NAMES[i])) : DesignKit.chip((i + 1) + "  " + v(NAMES[i])));
		}
		chips.add(DesignKit.push());
		return DesignKit.wide(MebnLearningMockups.card(DesignKit.row(8, DesignKit.section(t("Order: causes first", "Ordem: causas primeiro")), DesignKit.push(), DesignKit.button(t("Move earlier", "Mover para antes")), DesignKit.button(t("Move later", "Mover para depois"))), g(10), DesignKit.row(6, chips.toArray(new JComponent[0])), g(12),
				DesignKit.note(t("<b>You haven't set this order.</b> It is the order of the columns in the file. A wrong order can give a wrong network, with no sign of it.", "<b>Você não definiu esta ordem.</b> É a ordem das colunas do arquivo. Uma ordem errada pode dar uma rede errada, sem nenhum aviso."), 480, true), g(8),
				DesignKit.row(8, DesignKit.button(t("Use the recommended method", "Usar o método recomendado")), DesignKit.button(t("This order is right", "Esta ordem está certa")), DesignKit.push())));
	}

	/** The chip that the two buttons move. */
	static JComponent picked(String s) {
		JPanel x = new DesignKit.Rounded(DesignKit.p.selectionFill(), DesignKit.p.accent(), 11);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.text(s, Font.BOLD, 12f, DesignKit.p.text()));
		DesignKit.pad(x, 3, 9, 3, 9);
		x.setMaximumSize(x.getPreferredSize());
		return x;
	}

	static JComponent knows() {
		return MebnLearningMockups.card(DesignKit.section(t("What you already know", "O que você já sabe")), g(6), PlugInKit.quiet(t("Optional. The learner obeys it, whatever the data say.", "Opcional. O aprendizado obedece, digam o que disserem os dados."), 285), g(14),
				fact(t("Arcs that must be there", "Arcos que precisam existir"), t("none", "nenhum")), g(8), fact(t("Arcs that can't be there", "Arcos que não podem existir"), t("none", "nenhum")), g(8), fact(t("What comes before what", "O que vem antes do quê"), t("nothing", "nada")), g(14),
				DesignKit.row(0, DesignKit.button(t("Add what you know…", "Adicionar o que você sabe…")), DesignKit.push()));
	}

	static JComponent fact(String a, String b) {
		return DesignKit.row(8, DesignKit.body(a), DesignKit.push(), DesignKit.text(b, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()));
	}

	static JComponent rule(String a, String how, String b) {
		return DesignKit.row(8, DesignKit.fixed(DesignKit.combo(v(a)), 180), DesignKit.fixed(DesignKit.combo(how), 200), DesignKit.fixed(DesignKit.combo(v(b)), 180), DesignKit.push(), DesignKit.text("×  ", Font.PLAIN, 18f, DesignKit.p.mutedText()));
	}

	static JComponent known() {
		String every = t("every other variable", "todas as outras");
		JComponent rules = MebnLearningMockups.card(DesignKit.section(t("What you already know", "O que você já sabe")), g(12), rule("Asia", t("must point to", "precisa apontar para"), "Tuberculose"), g(8), rule("Fumante", t("comes before", "vem antes de"), "Cance"), g(8), rule("Fumante", t("comes before", "vem antes de"), "Bronquite"), g(12),
				DesignKit.row(8, DesignKit.button(t("Add a line", "Adicionar uma linha")), DesignKit.push()));
		JComponent map = PlugInKit.board(DesignKit.pref(new PlugInKit.Graph(nodes(false), List.of(new PlugInKit.Arc(v("Asia"), v("Tuberculose"), PlugInKit.Look.ADDED, t("must", "precisa"), false), new PlugInKit.Arc(v("Fumante"), v("Cance"), PlugInKit.Look.DASHED, t("before", "antes"), false), new PlugInKit.Arc(v("Fumante"), v("Bronquite"), PlugInKit.Look.DASHED, t("before", "antes"), false))), 400, 330), null,
				DesignKit.row(18, PlugInKit.arcKey(PlugInKit.Look.ADDED, t("will be in the network", "estará na rede")), PlugInKit.arcKey(PlugInKit.Look.DASHED, t("an arc here can only point this way", "um arco aqui só pode apontar assim")), DesignKit.push()));
		JPanel x = DesignKit.panel(new BorderLayout(0, 12));
		x.add(rules, BorderLayout.NORTH);
		x.add(map);
		return page(t("What do you already know?", "O que você já sabe?"), t("The learner obeys these lines, whatever the data say. You can also draw them on the picture.", "O aprendizado obedece a estas linhas, digam o que disserem os dados. Você também pode desenhá-las na figura."), x);
	}

	static JComponent running() {
		JComponent c = MebnLearningMockups.card(MebnLearningMockups.phase(2, t("Read the data", "Ler os dados"), t("1,000 rows, 8 variables", "1.000 linhas, 8 variáveis"), "0.1 s"), MebnLearningMockups.phase(2, t("Find the arcs", "Encontrar os arcos"), t("7 arcs", "7 arcos"), "0.1 s"),
				MebnLearningMockups.phase(1, t("How often each arc came back", "Quantas vezes cada arco se repetiu"), t("Resample 120 of 200", "Reamostra 120 de 200"), "0.8 s"), MebnLearningMockups.phase(0, t("Learn the probabilities", "Aprender as probabilidades"), "", ""), g(12),
				MebnLearningMockups.draw(500, 10, g -> {
					g.setColor(DesignKit.p.divider());
					g.fill(new RoundRectangle2D.Double(0, 0, 560, 8, 8, 8));
					g.setColor(DesignKit.p.accent());
					g.fill(new RoundRectangle2D.Double(0, 0, 560 * .6, 8, 8, 8));
				}), g(14), DesignKit.row(10, DesignKit.button(t("Look at the arcs now", "Ver os arcos agora")), DesignKit.button(t("Stop here and use the 120", "Parar aqui e usar as 120")), DesignKit.push()), g(10),
				PlugInKit.quiet(t("Looking at the arcs doesn't stop the check. Stop here keeps the arcs and the 120 resamples that are done. Cancel keeps only your choices.", "Ver os arcos não interrompe a conferência. Parar aqui mantém os arcos e as 120 reamostras já feitas. Cancelar mantém só as suas escolhas."), 500));
		JPanel x = DesignKit.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		x.add(DesignKit.pref(c, 600, c.getPreferredSize().height));
		return page(t("Learning…", "Aprendendo…"), t("The result opens by itself.", "O resultado abre sozinho."), x);
	}

	// ---- review ----

	static final double[][] AT = { { .13, .1 }, { .13, .37 }, { .62, .1 }, { .48, .37 }, { .28, .64 }, { .28, .9 }, { .85, .37 }, { .62, .9 } };

	static List<PlugInKit.Node> nodes(boolean lift) {
		List<PlugInKit.Node> n = new ArrayList<>();
		for (int i = 0; i < NAMES.length; i++) {
			n.add(new PlugInKit.Node(v(NAMES[i]), v(NAMES[i]), CH, AT[i][0], AT[i][1]));
		}
		return n;
	}

	static PlugInKit.Arc arc(String a, String b, String l, boolean dashed, boolean sel) {
		return new PlugInKit.Arc(v(a), v(b), dashed ? PlugInKit.Look.DASHED : PlugInKit.Look.PLAIN, l, sel);
	}

	/** Mode 0: an unsure arc; 1: an arc whose direction is open; 2: directions that no longer fit. */
	static JComponent review(int mode) {
		boolean c = mode == 2;
		String you = t("you", "você");
		List<PlugInKit.Arc> arcs = List.of(arc("Cance", "TbOrca", "100%", false, false), arc("Tuberculose", "TbOrca", ">99%", false, false), arc("TbOrca", "XRay", ">99%", false, false), arc("Bronquite", "Dispneia", "100%", false, false), arc("Cance", "Dispneia", "51%", false, mode == 0),
				c ? arc("Cance", "Fumante", "73% · " + you, false, true) : arc("Cance", "Fumante", "73%", true, false), c ? arc("Bronquite", "Fumante", "100% · " + you, false, true) : arc("Fumante", "Bronquite", "100%", true, mode == 1));
		JComponent legend = DesignKit.row(18, DesignKit.caption(t("73%   Share of resamples: connected in 73% of 200 resamples", "73%   Parcela das reamostras: ligados em 73% de 200 reamostras")), c ? g(1) : PlugInKit.arcKey(PlugInKit.Look.DASHED, t("the data can't tell the direction; click to choose", "os dados não dizem a direção; clique para escolher")), DesignKit.push());
		JComponent above = c ? null : DesignKit.row(6, DesignKit.tool(DesignKit.arrowIcon(), t("Select", "Seleção"), true), DesignKit.tool(DesignKit.edgeIcon(), t("Arc", "Arco"), false), DesignKit.push(), DesignKit.caption(t("Leave out arcs", "Deixar arcos de fora")), DesignKit.fixed(DesignKit.combo(t("None", "Nenhum")), 118));
		JComponent board = PlugInKit.board(new PlugInKit.Graph(nodes(false), arcs), above, legend);
		if (c) {
			JPanel x = DesignKit.panel(new BorderLayout(0, 10));
			x.add(DesignKit.note(t("<b>These two directions no longer fit the data equally well.</b> With both arcs pointing at Fumante, the network says something new: that Cance and Bronquite change it together.", "<b>Estas duas direções não se ajustam mais tão bem aos dados.</b> Com os dois arcos apontando para Fumante, a rede diz algo novo: que Cance e Bronquite o mudam juntos."), 520, true), BorderLayout.NORTH);
			x.add(board);
			board = x;
		}
		return page(t("What it learned", "O que foi aprendido"), t("An arc means the two go together in your data. It doesn't mean that one causes the other.", "Um arco quer dizer que os dois andam juntos nos seus dados. Não quer dizer que um causa o outro."), MebnLearningMockups.beside(board, PlugInKit.north(mode == 0 ? unsure() : mode == 1 ? direction() : conflict()), 300));
	}

	static JComponent unsure() {
		JComponent rows = MebnLearningMockups.table(new int[] { 168 }, 28, 0, new String[] { t("Connected", "Ligados"), t("Resamples", "Reamostras") }, new Object[] { t("Cance and Dispneia", "Cance e Dispneia"), "51%" }, new Object[] { t("TbOrca and Dispneia", "TbOrca e Dispneia"), "48%" });
		return MebnLearningMockups.card(DesignKit.section(v("Cance → Dispneia")), g(10), DesignKit.strong(t("Two arcs compete here", "Dois arcos competem aqui")), g(6), rows, g(10),
				PlugInKit.say(t("<b>TbOrca</b> and <b>Cance</b> differ in only 6 of the 1,000 rows. The data can hardly tell which one goes with <b>Dispneia</b>.", "<b>TbOrca</b> e <b>Cance</b> só diferem em 6 das 1.000 linhas. Os dados mal distinguem qual anda junto com <b>Dispneia</b>."), 256), g(14),
				DesignKit.row(0, DesignKit.button(t("Use TbOrca → Dispneia", "Usar TbOrca → Dispneia")), DesignKit.push()), g(6), DesignKit.row(0, DesignKit.button(t("Turn this arc", "Inverter este arco")), DesignKit.push()), g(6), DesignKit.row(0, DesignKit.button(t("Remove this arc", "Remover este arco")), DesignKit.push()), g(16),
				DesignKit.strong(t("Left out", "Ficaram de fora")), g(6), out(t("TbOrca and Fumante", "TbOrca e Fumante"), "15%"), g(4), out(t("XRay and Fumante", "XRay e Fumante"), "13%"), g(4), out(t("Dispneia and Asia", "Dispneia e Asia"), "9%"));
	}

	/** A pair that was connected in some resamples and has no arc: its share, and the way to add the arc. */
	static JComponent out(String pair, String share) {
		return DesignKit.row(12, DesignKit.body(pair), DesignKit.push(), DesignKit.text(share, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), DesignKit.link(t("Add", "Adicionar")));
	}

	static JComponent direction() {
		return MebnLearningMockups.card(DesignKit.section(t("Fumante and Bronquite", "Fumante e Bronquite")), g(10), PlugInKit.say(t("Connected in <b>all 200</b> resamples.", "Ligados em <b>todas as 200</b> reamostras."), 256), g(16), DesignKit.strong(t("Which way should it point?", "Para que lado apontar?")), g(6),
				CoreMockups.radio(v("Fumante → Bronquite"), false), CoreMockups.radio(v("Bronquite → Fumante"), false), g(8), PlugInKit.say(t("The data fit both equally well. If you know which one comes first, let it point to the other.", "Os dados se ajustam igualmente às duas. Se você sabe qual vem primeiro, faça-a apontar para a outra."), 256), g(18),
				DesignKit.strong(t("Open directions", "Direções em aberto")), g(6), fact(v("Fumante, Bronquite"), t("either way", "qualquer lado")), g(4), fact(v("Cance, Fumante"), t("either way", "qualquer lado")), g(12), PlugInKit.quiet(t("If you leave them, the network keeps the directions that are drawn. What it calculates hardly changes.", "Se você deixar assim, a rede fica com as direções desenhadas. O que ela calcula quase não muda."), 256));
	}

	static JComponent conflict() {
		return MebnLearningMockups.card(DesignKit.section(t("Your two choices", "Suas duas escolhas")), g(10), fact(v("Cance → Fumante"), t("you", "você")), g(4), fact(v("Bronquite → Fumante"), t("you", "você")), g(14), PlugInKit.say(t("Any other combination fits. For example, <b>Fumante → Cance</b> and <b>Fumante → Bronquite</b>.", "Qualquer outra combinação se ajusta. Por exemplo, <b>Fumante → Cance</b> e <b>Fumante → Bronquite</b>."), 256), g(14),
				DesignKit.row(0, DesignKit.button(t("Point both away from Fumante", "Apontar os dois para fora de Fumante")), DesignKit.push()), g(6), DesignKit.row(0, DesignKit.button(t("Keep my choices", "Manter minhas escolhas")), DesignKit.push()));
	}

	// ---- compare ----

	static JComponent half(String title, String line, List<PlugInKit.Arc> arcs) {
		JPanel x = DesignKit.panel(new BorderLayout(0, 6));
		x.add(DesignKit.row(8, DesignKit.strong(title), DesignKit.caption(line), DesignKit.push()), BorderLayout.NORTH);
		x.add(PlugInKit.board(PlugInKit.still(new PlugInKit.Graph(nodes(false), arcs)), null, null));
		return x;
	}

	static JComponent compare() {
		List<PlugInKit.Arc> both = List.of(arc("Cance", "TbOrca", null, false, false), arc("Tuberculose", "TbOrca", null, false, false), arc("TbOrca", "XRay", null, false, false), arc("Bronquite", "Dispneia", null, false, false), arc("Fumante", "Bronquite", null, false, false));
		List<PlugInKit.Arc> a = new ArrayList<>(both);
		a.add(arc("Cance", "Dispneia", t("only here", "só aqui"), false, true));
		a.add(arc("Cance", "Fumante", t("only here", "só aqui"), false, true));
		JPanel x = DesignKit.panel(new BorderLayout(0, 12));
		x.add(MebnLearningMockups.grid(2, 14, half("A", t("GES, BIC · 7 arcs", "GES, BIC · 7 arcos"), a), half("B", t("MMHC, BIC · 5 arcs", "MMHC, BIC · 5 arcos"), both)));
		x.add(MebnLearningMockups.table(new int[] { 300, 250, 250 }, 30, -1, new String[] { t("Where they differ", "Onde diferem"), t("A: connected in", "A: ligados em"), t("B: connected in", "B: ligados em"), "" },
				new Object[] { t("Cance and Fumante", "Cance e Fumante"), t("73% of resamples", "73% das reamostras"), t("38% of resamples", "38% das reamostras"), "" }, new Object[] { t("Cance and Dispneia", "Cance e Dispneia"), t("51% of resamples", "51% das reamostras"), t("14% of resamples", "14% das reamostras"), "" }), BorderLayout.SOUTH);
		return page(t("5 arcs in both, 2 only in A", "5 arcos nas duas, 2 só em A"), t("Each network is what its method found in all the rows. The resamples say how often each arc came back.", "Cada rede é o que o método encontrou em todas as linhas. As reamostras dizem quantas vezes cada arco se repetiu."), x);
	}

	// ---- the learned network ----

	static JComponent learned() {
		Object[][] v = { { "No_Visit", .989, "Visit", .011 }, { "Absent", .9519, "Present", .0481 }, { "Smoker", .628, "NonSmoker", .372 }, { "Absent", .5383, "Present", .4617 }, { "False", .485, "True", .515 }, { "Normal", 0d, "Abnormal", 1d }, { "Present", .4798, "Absent", .5202 }, { "Present", .582, "Absent", .418 } };
		List<PlugInKit.Node> n = nodes(false);
		List<JComponent> side = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("1")), g(6), DesignKit.item(0, CoreMockups.seenIcon(), "XRay", "Abnormal   ×", false), g(18), DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), g(8)));
		for (int i = 0; i < n.size(); i++) {
			PlugInKit.Node q = n.get(i);
			double a = (Double) v[i][1], b = (Double) v[i][3];
			q.rows(new Object[] { v[i][0], a }, new Object[] { v[i][2], b });
			if (q.id.equals("XRay")) {
				q.seen(1);
			} else {
				side.add(DesignKit.item(0, DesignKit.glyph(CH), q.id, (a > b ? v[i][0] : v[i][2]) + "  " + DesignKit.percent(Math.max(a, b)), q.id.equals(v("Cance"))));
			}
			if (q.id.equals(v("Cance"))) {
				q.sel();
			}
		}
		PlugInKit.Graph net = new PlugInKit.Graph(n, List.of(arc("Cance", "TbOrca", null, false, true), arc("Tuberculose", "TbOrca", null, false, false), arc("TbOrca", "XRay", null, false, false), arc("Bronquite", "Dispneia", null, false, false), arc("Cance", "Dispneia", null, false, true), arc("Cance", "Fumante", null, false, true), arc("Fumante", "Bronquite", null, false, false)));
		JComponent right = CoreMockups.inspector(v("Cance"), DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), g(8), PlugInKit.change(new Object[] { "Absent", .9411, .5383 }, new Object[] { "Present", .0589, .4617 }), g(8),
				PlugInKit.say(t("The observation raised <b>Present</b> from 5.9% to 46.2%.", "A observação aumentou <b>Present</b> de 5,9% para 46,2%."), PlugInKit.TEXT), g(22), DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), g(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is ", "É ") + "Absent", false), CoreMockups.radio(t("It is ", "É ") + "Present", false), CoreMockups.radio(t("Uncertain evidence…", "Evidência incerta…"), false), g(22),
				CoreMockups.head(t("Learned from", "Aprendido de"), t("Learn again…", "Aprender de novo…")), g(6), PlugInKit.quiet(t("Chest_Clinic_en.txt, 1,000 rows, with GES and BIC. 58 of the rows say <b>Present</b>.", "Chest_Clinic.txt, 1.000 linhas, com GES e BIC. 58 das linhas dizem <b>Present</b>."), PlugInKit.TEXT), g(6),
				DesignKit.row(0, DesignKit.link(t("Save the settings…", "Salvar os ajustes…")), DesignKit.push()));
		JComponent bar = DesignKit.row(8, DesignKit.segments(1, t("Model", "Modelo"), t("Beliefs", "Crenças")), DesignKit.push(), DesignKit.menu(t("More", "Mais")), DesignKit.button(t("Clear evidence", "Limpar evidências")));
		return PlugInKit.app(true, example() + " learned", PlugInKit.document(bar, CoreMockups.top(DesignKit.all(side)), net, right), t("XRay observed as Abnormal", "XRay observado como Abnormal"), "100%");
	}

	// ---- update ----

	static JComponent updateData() {
		JComponent files = DesignKit.column(DesignKit.wide(MebnLearningMockups.card(DesignKit.row(12, DesignKit.fixed(DesignKit.strong(t("Network", "Rede")), 90), DesignKit.body("clinic.net"), DesignKit.caption(t("8 nodes · 7 arcs", "8 nós · 7 arcos")), DesignKit.push(), DesignKit.button(t("Choose another…", "Escolher outra…"))))), g(10),
				DesignKit.wide(MebnLearningMockups.card(DesignKit.row(12, DesignKit.fixed(DesignKit.strong(t("New data", "Dados novos")), 90), DesignKit.body(DesignKit.t("Chest_Clinic_new_cases_en.txt", "Chest_Clinic_new_cases.txt")), DesignKit.caption(t("500 rows · 8 columns", "500 linhas · 8 colunas")), DesignKit.push(), DesignKit.button(t("Choose another…", "Escolher outros…"))))), g(16));
		JComponent m = MebnLearningMockups.table(new int[] { 160, 220, 220 }, 32, -1, new String[] { t("Column", "Coluna"), t("In the network", "Na rede"), t("In the new rows", "Nas linhas novas"), "" }, same("Asia", "No_Visit, Visit"), same("Tuberculose", "Absent, Present"), same("Fumante", "Smoker, NonSmoker"), same("Cance", "Absent, Present"), same("TbOrca", "False, True"), same("XRay", "Normal, Abnormal"), same("Bronquite", "Present, Absent"), same("Dispneia", "Present, Absent"));
		JComponent side = MebnLearningMockups.card(DesignKit.section(t("How it decides", "Como decide")), g(8), PlugInKit.say(t("UnBBayes kept the counts of the data this network was learned from. Where the new rows look the same, the arcs stay. Where they don't, it looks for better ones.", "O UnBBayes guardou as contagens dos dados com que esta rede foi aprendida. Onde as linhas novas são parecidas, os arcos ficam. Onde não são, procura outros melhores."), 255), g(12),
				fact(t("Counts saved", "Contagens salvas"), t("today, 11:40", "hoje, 11:40")), g(4), DesignKit.row(0, DesignKit.link(t("Use other counts…", "Usar outras contagens…")), DesignKit.push()), g(16), DesignKit.note(t("The new tables will come from the 500 new rows only.", "As novas tabelas virão só das 500 linhas novas."), 178, true));
		return page(t("Your network and the new rows", "Sua rede e as linhas novas"), t("The columns must match the nodes. Here they all do.", "As colunas precisam corresponder aos nós. Aqui todas correspondem."), MebnLearningMockups.beside(PlugInKit.north(DesignKit.column(files, m)), PlugInKit.north(side), 300));
	}

	static Object[] same(String n, String s) {
		return new Object[] { DesignKit.strong(v(n)), s, s, t("✓ the same", "✓ iguais") };
	}

	static JComponent updateReview() {
		List<PlugInKit.Arc> arcs = List.of(arc("Cance", "TbOrca", null, false, false), arc("Tuberculose", "TbOrca", null, false, false), arc("TbOrca", "XRay", null, false, false), arc("Bronquite", "Dispneia", null, false, false), arc("Cance", "Dispneia", null, false, false), arc("Fumante", "Cance", null, false, false), arc("Fumante", "Bronquite", null, false, false),
				new PlugInKit.Arc(v("Tuberculose"), "Asia", PlugInKit.Look.ADDED, "+", false), new PlugInKit.Arc(v("Dispneia"), v("Tuberculose"), PlugInKit.Look.ADDED, "+", false));
		JComponent board = PlugInKit.board(new PlugInKit.Graph(nodes(false), arcs), null, DesignKit.row(18, PlugInKit.arcKey(PlugInKit.Look.ADDED, t("+ added", "+ adicionado")), PlugInKit.arcKey(PlugInKit.Look.PLAIN, t("kept", "mantido")), DesignKit.push()));
		double[][] v = { { .011, .5137 }, { .007, .1366 }, { .487, .4761 }, { .0598, .0496 }, { .0653, .1728 }, { .1221, .2209 }, { .4392, .4563 }, { .4167, .4823 } };
		String[] st = { "Visit", "Present", "Smoker", "Present", "True", "Abnormal", "Present", "Present" };
		Object[][] r = new Object[8][];
		for (int i = 0; i < 8; i++) {
			boolean big = Math.abs(v[i][1] - v[i][0]) > .05;
			r[i] = new Object[] { v(NAMES[i]) + " = " + st[i], DesignKit.percent(v[i][0]), big ? DesignKit.strong(DesignKit.percent(v[i][1])) : DesignKit.percent(v[i][1]) };
		}
		JComponent side = MebnLearningMockups.card(DesignKit.section(t("What changed", "O que mudou")), g(8), MebnLearningMockups.table(new int[] { 172, 64 }, 28, -1, new String[] { t("Belief", "Crença"), t("Before", "Antes"), t("Now", "Agora") }, r), g(12),
				PlugInKit.say(t("<b>Asia</b> changed most: Visit went from 1.1% to 51.4%.", "<b>Asia</b> mudou mais: Visit foi de 1,1% para 51,4%."), 280), g(14), DesignKit.strong(t("The two new arcs", "Os dois arcos novos")), g(6), turn(v("Tuberculose → Asia")), g(4), turn(v("Dispneia → Tuberculose")));
		return page(t("2 arcs added, 7 kept", "2 arcos adicionados, 7 mantidos"), t("Nothing is saved yet. Save as… writes a new file and opens it in its own tab. Your clinic.net stays as it is.", "Nada foi salvo ainda. Salvar como… grava um arquivo novo e o abre em uma aba própria. Seu clinic.net fica como está."), MebnLearningMockups.beside(board, PlugInKit.north(side), 330));
	}

	static JComponent turn(String arc) {
		return DesignKit.row(10, DesignKit.body(arc), DesignKit.push(), DesignKit.link(t("Turn", "Inverter")), DesignKit.link(t("Remove", "Remover")));
	}

	// ---- classifier ----

	static JComponent classifier() {
		String[][] v = { { "age", "young, pre-presbyopic, presbyopic" }, { "spectacle", "myope, hypermetrope" }, { "astigmatism", "no, yes" }, { "tear", "reduced, normal" }, { "contact", "none, soft, hard" } };
		Object[][] r = new Object[5][];
		for (int i = 0; i < 5; i++) {
			JCheckBox box = MebnLearningMockups.tick("", true);
			box.setEnabled(i < 4);
			r[i] = new Object[] { box, DesignKit.strong(v[i][0]), v[i][1], i == 4 ? DesignKit.strong(t("To predict", "A prever")) : t("Clue", "Pista") };
		}
		JComponent left = DesignKit.column(MebnLearningMockups.card(DesignKit.row(12, DesignKit.section(t("What do you want to predict?", "O que você quer prever?")), DesignKit.fixed(DesignKit.combo("contact"), 190), DesignKit.push())), g(12), MebnLearningMockups.table(new int[] { 34, 160, 320 }, 34, 4, new String[] { "", t("Variable", "Variável"), t("States", "Estados"), t("Used as", "Usada como") }, r), g(16),
				MebnLearningMockups.card(DesignKit.section(t("Can the clues depend on each other?", "As pistas podem depender umas das outras?")), g(6), CoreMockups.algorithm(t("Each on at most one other", "Cada uma de no máximo uma outra"), t("A good place to start. (TAN)", "Um bom começo. (TAN)"), true), g(3), CoreMockups.algorithm(t("As the data say", "Como os dados disserem"), t("Finds the arcs between the clues with the method you choose next. (BAN)", "Encontra os arcos entre as pistas com o método que você escolher a seguir. (BAN)"), false)));
		JComponent side = PlugInKit.board(DesignKit.pref(new PlugInKit.Graph(List.of(new PlugInKit.Node("c", "contact", CH, .5, .12).sel(), new PlugInKit.Node("a", "age", CH, .24, .42), new PlugInKit.Node("s", "spectacle", CH, .76, .42), new PlugInKit.Node("m", "astigmatism", CH, .36, .64), new PlugInKit.Node("t", "tear", CH, .64, .8)),
				List.of(arc("c", "a", null, false, false), arc("c", "s", null, false, false), arc("c", "m", null, false, false), arc("c", "t", null, false, false))), 300, 340), DesignKit.strong(t("The shape it will have", "A forma que ela terá")), DesignKit.caption(t("The arcs between the clues are learned.", "Os arcos entre as pistas são aprendidos.")));
		return page(t("What do you want to predict?", "O que você quer prever?"), t("The network is built around one variable, and the others are its clues.", "A rede é montada em torno de uma variável, e as outras são as pistas."), MebnLearningMockups.beside(PlugInKit.north(left), PlugInKit.north(side), 320));
	}
}
