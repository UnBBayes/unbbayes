import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/**
 * Mockups for UnBMiner, the data mining plug-in (module data-mining, issue #2208), on Core 5.0's window. Run: plug.sh UnbMinerMockups data-mining
 * <p>
 * The data are the plug-in's own examples weather.nominal.arff and weather.arff (14 days each). Everything about them was read from or calculated by data mining 1.3.0's own classes: the
 * tree (C4.5 and ID3 learn the same one), the gains of the four columns, the 73 rules of CNM left at 7% and 60% with their percentages, the beliefs of naive Bayes, the error curve of one
 * run of the neural network (it starts at random, so another run differs a little), the ranges of the numbers, and how many days each method gets right when it predicts each day from the
 * other 13 (the plug-in's Folds class with 14 folds; the neural network gave 8 of 14 in all 20 runs). zoo3.arff and zoo4.arff on the last screen are examples of the plug-in too; that screen
 * is a set-up and shows no result. Illustrative: the times and names of saved models in the recent list.
 */
public class UnbMinerMockups {
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;
	static final String FILE = "weather.nominal.arff";
	static final String[][] STEPS = { { "Data", "Dados" }, { "Variables", "Variáveis" }, { "Learn", "Aprender" }, { "Review", "Revisar" } };

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-start", UnbMinerMockups::start);
			s.put("02-data", UnbMinerMockups::data);
			s.put("03-variables", UnbMinerMockups::variables);
			s.put("04-numbers", UnbMinerMockups::numbers);
			s.put("05-learn", UnbMinerMockups::learn);
			s.put("06-tree", UnbMinerMockups::treePage);
			s.put("07-try-pt", UnbMinerMockups::tryPage);
			s.put("08-network", UnbMinerMockups::neural);
			s.put("09-rules", UnbMinerMockups::rules);
			s.put("10-naive-bayes", UnbMinerMockups::naive);
			s.put("11-compare", UnbMinerMockups::compare);
			s.put("12-many", UnbMinerMockups::many);
		});
	}

	// ---- the window ----

	static JComponent own(int step, String file, JComponent page, String status, JComponent... b) {
		String[][] lines = { { "14 rows, 5 columns", "14 linhas, 5 colunas" }, { "What to predict", "O que prever" }, { "Which methods", "Quais métodos" }, { "What each one learned", "O que cada um aprendeu" } };
		return PlugInKit.steps("UnBMiner: weather", t("Predict a column", "Prever uma coluna"), file, STEPS, lines, step, page, status, b);
	}

	static JButton next(String s) {
		return DesignKit.primary(s);
	}

	static JButton back() {
		return DesignKit.button(t("Back", "Voltar"));
	}

	static JComponent page(String title, String sub, JComponent c) {
		return MebnLearningMockups.page(title, sub, c);
	}

	static JComponent beside(JComponent l, JComponent r, int w) {
		return MebnLearningMockups.beside(l, r, w);
	}

	static JComponent card(JComponent... parts) {
		return MebnLearningMockups.card(parts);
	}

	static JComponent fact(String a, String b) {
		return DesignKit.row(8, DesignKit.caption(a), DesignKit.push(), DesignKit.body(b));
	}

	// ---- 1 start ----

	static JComponent start() {
		JComponent grid = MebnLearningMockups.grid(2, 14,
				task(t("Predict a column", "Prever uma coluna"), t("From a table with one case per row. UnBMiner learns how the other columns tell you the answer.", "De uma tabela com um caso por linha. O UnBMiner aprende como as outras colunas dizem a resposta."), UnbMinerMockups::tableToTree,
						DesignKit.primary(t("Choose a data file…", "Escolher um arquivo de dados…")), t("Try the example", "Experimentar o exemplo")),
				task(t("Use or test a saved model", "Usar ou testar um modelo salvo"), t("Ask it about one case, or see how many rows of a new file it gets right.", "Pergunte sobre um caso, ou veja quantas linhas de um arquivo novo ele acerta."), UnbMinerMockups::modelToAnswer,
						DesignKit.button(t("Choose a model…", "Escolher um modelo…")), null),
				task(t("Prepare a data file", "Preparar um arquivo de dados"), t("Group numbers into ranges, take a sample, or split the rows into learning and testing. Saved as a new file.", "Agrupe números em faixas, tire uma amostra ou separe as linhas em aprendizado e teste. Salvo como um arquivo novo."), UnbMinerMockups::tableToTables,
						DesignKit.button(t("Choose a data file…", "Escolher um arquivo de dados…")), null),
				task(t("Compare methods on many files", "Comparar métodos em vários arquivos"), t("Several files and several methods in one run, with one table of results.", "Vários arquivos e vários métodos de uma vez, com uma só tabela de resultados."), UnbMinerMockups::manyToOne,
						DesignKit.button(t("Set up a comparison…", "Montar uma comparação…")), null));
		JComponent recent = MebnLearningMockups.table(new int[] { 260, 330, 300, 170 }, 34, -1, new String[] { t("Recent", "Recentes"), t("Learned from", "Aprendido de"), t("Predicts", "Prevê"), t("When", "Quando"), "" },
				new Object[] { "weather", t("14 rows, 5 columns", "14 linhas, 5 colunas"), "play", t("Today, 11:52", "Hoje, 11:52"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { "zoo3", t("101 rows, 17 columns", "101 linhas, 17 colunas"), "type", t("Yesterday, 16:05", "Ontem, 16:05"), DesignKit.link(t("Open", "Abrir")) });
		JPanel x = DesignKit.filled(new BorderLayout(0, 16), DesignKit.p.canvas());
		x.add(DesignKit.text(t("What do you want to do?", "O que você quer fazer?"), Font.BOLD, 22f, DesignKit.p.text()), BorderLayout.NORTH);
		x.add(grid);
		x.add(recent, BorderLayout.SOUTH);
		return PlugInKit.app(false, "UnBMiner", DesignKit.pad(x, 22, 34, 22, 34), t("Ready.", "Pronto."), null);
	}

	static JComponent task(String title, String line, DesignKit.Draw d, JButton b, String link) {
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		x.setLayout(new BorderLayout(0, 8));
		x.add(DesignKit.column(DesignKit.text(title + " ", Font.BOLD, 16f, DesignKit.p.text()), g(5), PlugInKit.say(line, 500)), BorderLayout.NORTH);
		x.add(MebnLearningMockups.draw(400, 90, d));
		x.add(link == null ? DesignKit.row(12, b, DesignKit.push()) : DesignKit.row(12, b, DesignKit.link(link), DesignKit.push()), BorderLayout.SOUTH);
		return DesignKit.pad(x, 14, 18, 14, 18);
	}

	/** A small table; the last column can be marked as the answer. */
	static void sheet(Graphics2D g, double x, double y, int cols, int rows, boolean answer) {
		double w = cols * 26, h = rows * 13;
		g.setColor(DesignKit.p.canvas());
		g.fill(new Rectangle2D.Double(x, y, w, h));
		g.setColor(DesignKit.p.tableHeader());
		g.fill(new Rectangle2D.Double(x, y, w, 13));
		if (answer) {
			g.setColor(DesignKit.p.selectionFill());
			g.fill(new Rectangle2D.Double(x + w - 26, y, 26, h));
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

	static void go(Graphics2D g, double x) {
		DesignKit.arrow(g, x, 45, x + 46, 45, DesignKit.p.accent(), new BasicStroke(2.4f));
	}

	static void smallTree(Graphics2D g, double x) {
		g.setColor(DesignKit.p.arc());
		g.setStroke(new BasicStroke(1.4f));
		for (double[] l : new double[][] { { 66, 16, 26, 46 }, { 66, 16, 106, 46 }, { 26, 46, 6, 76 }, { 26, 46, 46, 76 } }) {
			g.draw(new Line2D.Double(x + l[0], l[1], x + l[2], l[3]));
		}
		box(g, x + 66, 16, false);
		box(g, x + 26, 46, false);
		box(g, x + 106, 46, true);
		box(g, x + 6, 76, true);
		box(g, x + 46, 76, true);
	}

	static void box(Graphics2D g, double x, double y, boolean leaf) {
		Shape s = new RoundRectangle2D.Double(x - 15, y - 9, 30, 18, leaf ? 18 : 6, leaf ? 18 : 6);
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(leaf ? DesignKit.p.selectionFill() : DesignKit.panel());
		g.fill(s);
		g.setColor(leaf ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(1.4f));
		g.draw(s);
	}

	static void tableToTree(Graphics2D g) {
		sheet(g, 4, 12, 4, 5, true);
		go(g, 128);
		smallTree(g, 206);
	}

	static void modelToAnswer(Graphics2D g) {
		smallTree(g, 18);
		go(g, 162);
		Shape s = new RoundRectangle2D.Double(226, 28, 104, 34, 34, 34);
		g.setColor(DesignKit.p.selectionFill());
		g.fill(s);
		g.setColor(DesignKit.p.accent());
		g.draw(s);
		CoreMockups.centre(g, t("the answer", "a resposta"), DesignKit.font(Font.BOLD, 12f), DesignKit.p.text(), 278, 49);
	}

	static void tableToTables(Graphics2D g) {
		sheet(g, 4, 12, 4, 5, false);
		go(g, 128);
		sheet(g, 196, 4, 4, 4, false);
		sheet(g, 196, 66, 4, 2, false);
	}

	static void manyToOne(Graphics2D g) {
		for (int i = 0; i < 3; i++) {
			sheet(g, 4 + i * 16, 4 + i * 15, 3, 4, true);
		}
		go(g, 136);
		sheet(g, 204, 12, 5, 5, false);
	}

	// ---- 2 data ----

	static final String[] NAMES = { "outlook", "temperature", "humidity", "windy", "play" };
	static final String[][] ROWS = { { "sunny", "hot", "high", "FALSE", "no" }, { "sunny", "hot", "high", "TRUE", "no" }, { "overcast", "hot", "high", "FALSE", "yes" }, { "rainy", "mild", "high", "FALSE", "yes" },
			{ "rainy", "cool", "normal", "FALSE", "yes" }, { "rainy", "cool", "normal", "TRUE", "no" }, { "overcast", "cool", "normal", "TRUE", "yes" }, { "sunny", "mild", "high", "FALSE", "no" }, { "sunny", "cool", "normal", "FALSE", "yes" },
			{ "rainy", "mild", "normal", "FALSE", "yes" }, { "sunny", "mild", "normal", "TRUE", "yes" }, { "overcast", "mild", "high", "TRUE", "yes" }, { "overcast", "hot", "normal", "FALSE", "yes" }, { "rainy", "mild", "high", "TRUE", "no" } };

	static JComponent source(String file) {
		return card(DesignKit.row(12, DesignKit.strong(t("File", "Arquivo")), DesignKit.body(file), DesignKit.caption(t("14 rows · 5 columns", "14 linhas · 5 colunas")), DesignKit.push(), DesignKit.button(t("Choose another…", "Escolher outro…"))));
	}

	static JComponent data() {
		JComponent left = DesignKit.column(source(FILE), g(12), MebnLearningMockups.table(new int[] { 148, 148, 148, 148 }, 28, -1, NAMES, (Object[][]) ROWS));
		JComponent side = card(DesignKit.section(t("Reading the file", "Leitura do arquivo")), g(8), fact(t("Rows", "Linhas"), "14"), g(4), fact(t("Columns", "Colunas"), "5"), g(4), fact(t("Missing values", "Valores faltando"), t("none", "nenhum")), g(14),
				MebnLearningMockups.tick(t("One column counts repeated rows", "Uma coluna conta linhas repetidas"), false), g(2), PlugInKit.quiet(t("Tick it if the file has each different row only once, and how many times it occurs.", "Marque se o arquivo tem cada linha diferente só uma vez, e quantas vezes ela ocorre."), PlugInKit.TEXT), g(18),
				DesignKit.section(t("Change the rows first", "Mudar as linhas antes")), g(6), PlugInKit.quiet(t("Your file stays as it is.", "Seu arquivo fica como está."), PlugInKit.TEXT), g(8), DesignKit.wide(DesignKit.button(t("Take a sample…", "Tirar uma amostra…"))), g(6), DesignKit.wide(DesignKit.button(t("Split into learning and testing…", "Separar em aprendizado e teste…"))), g(6),
				DesignKit.wide(DesignKit.button(t("Save as another file…", "Salvar como outro arquivo…"))));
		return own(0, FILE, page(t("Your data", "Seus dados"), t("One row is one day. Check that the columns look right.", "Cada linha é um dia. Confira se as colunas estão certas."), beside(PlugInKit.north(left), PlugInKit.north(side), 300)), t("All 14 rows are shown.", "Todas as 14 linhas aparecem."),
				next(t("Continue to Variables", "Continuar para Variáveis")));
	}

	// ---- 3 variables ----

	static final Object[][] COUNTS = { { "outlook", "sunny", 5, "overcast", 4, "rainy", 5 }, { "temperature", "hot", 4, "mild", 6, "cool", 4 }, { "humidity", "high", 7, "normal", 7 }, { "windy", "TRUE", 6, "FALSE", 8 }, { "play", "yes", 9, "no", 5 } };

	/** One bar per variable, cut into its states, each with its name and its number of rows. */
	static JComponent split(Object[] r) {
		return MebnLearningMockups.draw(348, 48, g -> {
			double x = 0, w = 340;
			g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
			for (int i = 1; i < r.length; i += 2) {
				double k = w * (Integer) r[i + 1] / 14;
				g.setColor(DesignKit.p.canvas());
				Shape s = new RoundRectangle2D.Double(x, 14, k - 4, 24, 8, 8);
				g.fill(s);
				g.setColor(DesignKit.outline());
				g.draw(s);
				CoreMockups.centre(g, r[i] + "  " + r[i + 1], g.getFont(), DesignKit.p.text(), x + k / 2 - 2, 30);
				x += k;
			}
		});
	}

	static JComponent small(JComponent c, int w) {
		JPanel x = DesignKit.panel(new GridBagLayout());
		GridBagConstraints k = new GridBagConstraints();
		k.weightx = 1;
		k.fill = GridBagConstraints.HORIZONTAL;
		x.add(c, k);
		return x;
	}

	static JComponent predict() {
		return card(DesignKit.row(12, DesignKit.section(t("What do you want to predict?", "O que você quer prever?")), DesignKit.fixed(DesignKit.combo("play"), 190), DesignKit.push()));
	}

	static JComponent variables() {
		Object[][] r = new Object[5][];
		for (int i = 0; i < 5; i++) {
			r[i] = new Object[] { MebnLearningMockups.tick("", true), DesignKit.strong((String) COUNTS[i][0]), small(DesignKit.combo(t("Category", "Categoria"), t("Number", "Número"), t("Number that goes round (cyclic)", "Número que dá a volta (cíclico)")), 100), split(COUNTS[i]), i == 4 ? DesignKit.strong(t("To predict", "A prever")) : t("Clue", "Pista") };
		}
		JComponent left = DesignKit.column(predict(), g(12), MebnLearningMockups.table(new int[] { 34, 108, 126, 356 }, 54, 4, new String[] { "", t("Variable", "Variável"), t("Kind", "Tipo"), t("Values and their rows", "Valores e suas linhas"), t("Used as", "Usada") }, r), g(10),
				DesignKit.caption(t("Untick a variable to leave it out.", "Desmarque uma variável para deixá-la de fora.")));
		JComponent side = card(DesignKit.section("play"), g(10), MebnLearningMockups.draw(262, 50, g -> MebnLearningMockups.bars(g, 262, new Object[][] { { "yes", 9 / 14d }, { "no", 5 / 14d } }, 40)), g(10),
				PlugInKit.say(t("<b>Always answering “yes” is right on 9 of the 14 days.</b>", "<b>Responder sempre “yes” acerta 9 dos 14 dias.</b>"), PlugInKit.TEXT), g(6),
				PlugInKit.say(t("A method is useful only if it does better than that on days it has not seen.", "Um método só é útil se acertar mais do que isso em dias que ele não viu."), PlugInKit.TEXT));
		return own(1, FILE, page(t("Variables", "Variáveis"), t("Choose what to predict. The others are the clues.", "Escolha o que prever. As outras são as pistas."), beside(PlugInKit.north(left), PlugInKit.north(side), 300)), t("4 clues, 1 variable to predict", "4 pistas, 1 variável a prever"), back(),
				next(t("Continue to Learn", "Continuar para Aprender")));
	}

	// ---- 4 numbers ----

	static JComponent warn(String s) {
		JLabel l = DesignKit.body(s);
		l.setIcon(MebnLearningMockups.warnIcon());
		l.setIconTextGap(8);
		return l;
	}

	static JComponent ranges(String name, String from, Object[][] r, double[] cut, double lo, double hi, double[] dots) {
		return MebnLearningMockups.draw(640, 106, g -> {
			double w = 620, x0 = 8;
			g.setFont(DesignKit.font(Font.BOLD, 13f));
			g.setColor(DesignKit.p.text());
			g.drawString(name, 8, 15);
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(from, 108, 15);
			for (int i = 0; i < r.length; i++) {
				double a = x0 + (cut[i] - lo) / (hi - lo) * w, b = x0 + (cut[i + 1] - lo) / (hi - lo) * w;
				Shape s = new RoundRectangle2D.Double(a + 1, 26, b - a - 3, 40, 10, 10);
				g.setColor(i % 2 == 0 ? DesignKit.p.selectionFill() : DesignKit.p.canvas());
				g.fill(s);
				g.setColor(DesignKit.outline());
				g.draw(s);
				CoreMockups.centre(g, (String) r[i][0], DesignKit.font(Font.BOLD, 12f), DesignKit.p.text(), (a + b) / 2, 43);
				CoreMockups.centre(g, r[i][1] + " " + t("days", "dias"), DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), (a + b) / 2, 58);
			}
			Map<Double, Integer> seen = new HashMap<>();
			for (double d : dots) {
				int k = seen.merge(d, 1, Integer::sum) - 1;
				g.setColor(DesignKit.p.text());
				g.fill(new Ellipse2D.Double(x0 + (d - lo) / (hi - lo) * w - 3, 73 + k * 9, 6, 6));
			}
		});
	}

	static String num(String s) {
		return DesignKit.pt ? s.replace('.', ',') : s;
	}

	static JComponent numbers() {
		String to = t(" to ", " a ");
		JComponent left = DesignKit.column(
				card(warn(t("<html><b>ID3 and rules (CNM) read only categories.</b> Two of your clues are numbers.</html>", "<html><b>ID3 e regras (CNM) leem só categorias.</b> Duas de suas pistas são números.</html>")), g(8),
						CoreMockups.algorithm(t("Group the numbers into ranges, for those two methods", "Agrupar os números em faixas, para esses dois métodos"), t("The other methods still read the numbers as they are.", "Os outros métodos continuam lendo os números como estão."), true), g(2),
						CoreMockups.algorithm(t("Group them for every method", "Agrupar para todos os métodos"), t("All of them learn from the same ranges.", "Todos aprendem com as mesmas faixas."), false), g(2),
						CoreMockups.algorithm(t("Keep the numbers", "Manter os números"), t("ID3 and rules (CNM) are left out.", "ID3 e regras (CNM) ficam de fora."), false)),
				g(12), card(DesignKit.row(10, DesignKit.strong(t("Ranges", "Faixas")), DesignKit.fixed(DesignKit.combo("3"), 70), DesignKit.body(t("each with", "cada uma com")), DesignKit.fixed(DesignKit.combo(t("the same width", "a mesma largura"), t("the same number of rows", "o mesmo número de linhas"), t("what best separates the answers", "o que melhor separa as respostas")), 230), DesignKit.push()), g(14),
						ranges("temperature", t("64 to 85", "64 a 85"), new Object[][] { { "64" + to + "71", 5 }, { "71" + to + "78", 5 }, { "78" + to + "85", 4 } }, new double[] { 64, 71, 78, 85 }, 64, 85, new double[] { 64, 65, 68, 69, 70, 71, 72, 72, 75, 75, 80, 81, 83, 85 }), g(8),
						ranges("humidity", t("65 to 96", "65 a 96"), new Object[][] { { "65" + to + num("75.3"), 5 }, { num("75.3") + to + num("85.7"), 3 }, { num("85.7") + to + "96", 6 } }, new double[] { 65, 75.33, 85.67, 96 }, 65, 96, new double[] { 65, 70, 70, 70, 75, 80, 80, 85, 86, 90, 90, 91, 95, 96 }), g(2),
						DesignKit.caption(t("Each dot is one day.", "Cada ponto é um dia."))));
		JComponent side = card(DesignKit.section(t("Which methods read what", "O que cada método lê")), g(10), MebnLearningMockups.table(new int[] { 142 }, 32, -1, new String[] { t("Method", "Método"), t("Numbers", "Números") }, new Object[] { "C4.5", t("as they are", "como estão") }, new Object[] { "ID3", DesignKit.strong(t("in ranges", "em faixas")) },
				new Object[] { t("Rules (CNM)", "Regras (CNM)"), DesignKit.strong(t("in ranges", "em faixas")) }, new Object[] { t("Neural network", "Rede neural"), t("as they are", "como estão") }, new Object[] { "Naive Bayes", t("as they are", "como estão") }), g(12),
				PlugInKit.quiet(t("Your file does not change. You can save the ranges as a new file.", "Seu arquivo não muda. Você pode salvar as faixas como um arquivo novo."), 250), g(8), DesignKit.wide(DesignKit.button(t("Save with ranges…", "Salvar com as faixas…"))));
		return own(1, "weather.arff", page(t("Variables: the numbers", "Variáveis: os números"), t("This file has the temperature and the humidity as numbers.", "Este arquivo tem a temperatura e a umidade como números."), beside(PlugInKit.north(left), PlugInKit.north(side), 300)), t("2 of the 4 clues are numbers", "2 das 4 pistas são números"), back(),
				next(t("Continue to Learn", "Continuar para Aprender")));
	}

	// ---- 5 learn ----

	static JComponent method(String name, String tech, String line, boolean on, boolean sel) {
		JPanel x = new DesignKit.Rounded(sel ? DesignKit.p.selectionFill() : DesignKit.panel(), sel ? DesignKit.p.accent() : DesignKit.p.nodeBorder(), 9);
		x.setLayout(new BorderLayout(6, 0));
		x.add(MebnLearningMockups.tick("", on), BorderLayout.WEST);
		x.add(DesignKit.column(DesignKit.row(8, DesignKit.strong(name), DesignKit.caption(tech), DesignKit.push()), g(2), DesignKit.text(line + "  ", Font.PLAIN, 12.5f, DesignKit.p.text())));
		x.add(sel ? DesignKit.strong(t("Settings shown", "Opções ao lado")) : DesignKit.link(t("Settings", "Opções")), BorderLayout.EAST);
		return DesignKit.wide(DesignKit.pad(x, 9, 10, 9, 14));
	}

	static JComponent setting(String a, JComponent c) {
		return DesignKit.row(8, DesignKit.body(a), DesignKit.push(), c);
	}

	static JComponent value(String v) {
		return DesignKit.fixed(DesignKit.field(v, ""), 74);
	}

	static JComponent learn() {
		JComponent left = DesignKit.column(method(t("Decision tree", "Árvore de decisão"), "C4.5", t("One question after another. The easiest to read. Can cut weak branches.", "Uma pergunta depois da outra. A mais fácil de ler. Pode cortar galhos fracos."), true, false), g(8),
				method(t("Decision tree, basic", "Árvore de decisão, básica"), "ID3", t("The older version: categories only, never cuts a branch.", "A versão mais antiga: só categorias, nunca corta um galho."), true, false), g(8),
				method(t("Rules", "Regras"), t("CNM, combinatorial neural model", "CNM, modelo neural combinatório"), t("Short “if this, then that” sentences, each with how often it is right.", "Frases curtas “se isto, então aquilo”, cada uma com quanto acerta."), true, false), g(8),
				method(t("Neural network", "Rede neural"), t("backpropagation", "retropropagação"), t("Can catch mixed patterns, but does not show its reasons.", "Pode captar padrões misturados, mas não mostra suas razões."), true, true), g(8),
				method(t("Bayesian network", "Rede bayesiana"), "naive Bayes", t("Weighs each clue on its own. Gives a probability for each answer.", "Pesa cada pista por si. Dá uma probabilidade para cada resposta."), true, false), g(8),
				DesignKit.row(6, DesignKit.caption(t("Arcs between the clues, or the best network for all the columns?", "Arcos entre as pistas, ou a melhor rede para todas as colunas?")), DesignKit.link(t("Open these data in Learning", "Abrir estes dados no Aprendizado")), DesignKit.push()), g(12),
				card(MebnLearningMockups.tick(t("Test each method on days it has not seen", "Testar cada método em dias que ele não viu"), true), g(3), PlugInKit.say(t("With 14 days, each day is predicted from the other 13. Larger files are cut into 10 parts.", "Com 14 dias, cada dia é previsto a partir dos outros 13. Arquivos maiores são cortados em 10 partes."), 620), g(6),
						DesignKit.row(6, DesignKit.link(t("Test on another file instead…", "Testar em outro arquivo…")), DesignKit.push())));
		JComponent side = card(DesignKit.section(t("Neural network: settings", "Rede neural: opções")), g(4), PlugInKit.quiet(t("The usual values are filled in.", "Os valores de costume já estão preenchidos."), PlugInKit.TEXT), g(10),
				setting(t("Hidden units", "Unidades ocultas"), DesignKit.fixed(DesignKit.combo(t("Automatic (3)", "Automático (3)")), 150)), g(6), setting(t("Passes over the data, at most", "Passadas, no máximo"), value("400")), g(6), setting(t("Size of each step (learning rate)", "Tamanho do passo (taxa)"), value(num("0.3"))), g(6),
				setting(t("Keep direction (momentum)", "Manter o rumo (momento)"), value(num("0.2"))), g(6), setting(t("Response curve", "Curva de resposta"), DesignKit.fixed(DesignKit.combo(t("Sigmoid", "Sigmoide"), t("Tanh", "Tanh")), 116)), g(6), setting(t("Steepness of the curve", "Inclinação da curva"), value("1")), g(10),
				MebnLearningMockups.tick(t("Make the steps smaller as it learns", "Diminuir os passos ao aprender"), false), MebnLearningMockups.tick(t("Stop when the error hardly changes", "Parar quando o erro quase não muda"), false), g(12),
				DesignKit.strong(t("Numbers", "Números")), g(4), PlugInKit.quiet(t("This file has none. When it does, they are put on the same scale before learning.", "Este arquivo não tem. Quando tem, eles são postos na mesma escala antes de aprender."), PlugInKit.TEXT), g(12), DesignKit.link(t("Back to the usual values", "Voltar aos valores de costume")));
		return own(2, FILE, page(t("How do you want to learn?", "Como você quer aprender?"), t("Pick one method, or several and compare them.", "Escolha um método, ou vários e compare."), beside(PlugInKit.north(left), PlugInKit.north(side), 312)), t("5 methods chosen", "5 métodos escolhidos"), back(),
				next(t("Learn and compare", "Aprender e comparar")));
	}

	// ---- 6 and 7 the tree ----

	/** What Review shows: one view per method, then all together. */
	static JComponent views(int on) {
		return DesignKit.row(10, DesignKit.segments(on, t("Compare", "Comparar"), t("Tree", "Árvore"), t("Rules", "Regras"), t("Neural network", "Rede neural"), "Naive Bayes"), DesignKit.push());
	}

	static JComponent review(int on, String title, String sub, JComponent centre, JComponent side, int w, String status, JComponent... b) {
		JPanel x = DesignKit.panel(new BorderLayout(0, 12));
		x.add(views(on), BorderLayout.NORTH);
		x.add(beside(centre, PlugInKit.north(side), w));
		return own(3, FILE, page(title, sub, x), status, b);
	}

	static void question(Graphics2D g, double x, double y, String name, boolean on) {
		Shape s = new RoundRectangle2D.Double(x - 62, y - 19, 124, 38, 12, 12);
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(on ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(on ? 2.6f : 1.4f));
		g.draw(s);
		CoreMockups.centre(g, name + "?", DesignKit.font(Font.BOLD, 14f), DesignKit.p.text(), x, y + 5);
	}

	static void leaf(Graphics2D g, double x, double y, String name, int days, boolean on) {
		Shape s = new RoundRectangle2D.Double(x - 48, y - 24, 96, 48, 48, 48);
		g.setColor(on ? DesignKit.p.selectionFill() : DesignKit.p.canvas());
		g.fill(s);
		g.setColor(on ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(on ? 2.6f : 1.4f));
		g.draw(s);
		CoreMockups.centre(g, name, DesignKit.font(Font.BOLD, 14f), DesignKit.p.text(), x, y - 2);
		CoreMockups.centre(g, days + " " + t("days", "dias"), DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), x, y + 14);
	}

	static void branch(Graphics2D g, double x1, double y1, double x2, double y2, String word, boolean on) {
		DesignKit.arrow(g, x1, y1, x2, y2, on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 3f : 1.5f));
		Font f = DesignKit.font(on ? Font.BOLD : Font.PLAIN, 12.5f);
		double mx = (x1 + x2) / 2, my = (y1 + y2) / 2, w = DesignKit.width(f, word) + 14;
		Shape s = new RoundRectangle2D.Double(mx - w / 2, my - 11, w, 22, 22, 22);
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(on ? DesignKit.p.accent() : DesignKit.p.nodeBorder());
		g.setStroke(new BasicStroke(1.2f));
		g.draw(s);
		CoreMockups.centre(g, word, f, DesignKit.p.text(), mx, my + 4.5);
	}

	/** The tree of the 14 days; way = the path of sunny, high humidity. */
	static JComponent tree(boolean way) {
		JPanel x = new JPanel(null) {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				int w = getWidth(), h = getHeight();
				DesignKit.grid(g, w, h);
				double top = h * .13, mid = h * .5, low = h * .85, a = w * .22, b = w * .5, c = w * .78, d = w * .115;
				branch(g, b - 40, top + 19, a, mid - 19, "sunny", way);
				branch(g, b, top + 19, b, mid - 24, "overcast", false);
				branch(g, b + 40, top + 19, c, mid - 19, "rainy", false);
				branch(g, a - 14, mid + 19, a - d + 8, low - 24, "high", way);
				branch(g, a + 14, mid + 19, a + d - 8, low - 24, "normal", false);
				branch(g, c - 14, mid + 19, c - d + 8, low - 24, "TRUE", false);
				branch(g, c + 14, mid + 19, c + d - 8, low - 24, "FALSE", false);
				question(g, b, top, "outlook", way);
				question(g, a, mid, "humidity", way);
				question(g, c, mid, "windy", false);
				leaf(g, b, mid, "yes", 4, false);
				leaf(g, a - d, low, "no", 3, way);
				leaf(g, a + d, low, "yes", 2, false);
				leaf(g, c - d, low, "no", 2, false);
				leaf(g, c + d, low, "yes", 3, false);
				g.dispose();
			}
		};
		return DesignKit.pref(x, 640, 430);
	}

	static JComponent boxed(JComponent c) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(c);
		x.setBorder(BorderFactory.createLineBorder(DesignKit.p.nodeBorder()));
		return x;
	}

	static JComponent gains() {
		Object[][] r = { { "outlook", .247 }, { "humidity", .152 }, { "windy", .048 }, { "temperature", .029 } };
		return MebnLearningMockups.draw(PlugInKit.TEXT, 100, g -> {
			for (int i = 0; i < 4; i++) {
				double v = (Double) r[i][1], y = i * 25;
				g.setFont(DesignKit.font(i == 0 ? Font.BOLD : Font.PLAIN, 12.5f));
				g.setColor(DesignKit.p.text());
				g.drawString((String) r[i][0], 0, (float) y + 15);
				g.drawString(num(String.format(Locale.US, "%.3f", v)), 90, (float) y + 15);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(134, y + 6, 126, 9, 8, 8));
				g.setColor(DesignKit.bar(i == 0));
				g.fill(new RoundRectangle2D.Double(134, y + 6, 126 * v / .247, 9, 8, 8));
			}
		});
	}

	static JComponent treePage() {
		JComponent side = card(DesignKit.section(t("Why “outlook” comes first", "Por que “outlook” vem primeiro")), g(6), PlugInKit.say(t("It says the most about “play” when you may ask only one question.", "É a que mais diz sobre “play” quando só se pode fazer uma pergunta."), PlugInKit.TEXT), g(10), gains(), g(2),
				DesignKit.caption(t("Uncertainty removed, in bits (information gain)", "Incerteza retirada, em bits (ganho)")), g(16), DesignKit.section(t("Not used", "Não usada")), g(5), PlugInKit.say(t("“temperature”: the other three already separate all 14 days.", "“temperature”: as outras três já separam todos os 14 dias."), PlugInKit.TEXT), g(16),
				DesignKit.section(t("The two trees agree", "As duas árvores concordam")), g(5), PlugInKit.say(t("C4.5 and ID3 learned this same tree.", "C4.5 e ID3 aprenderam esta mesma árvore."), PlugInKit.TEXT), g(14), DesignKit.wide(DesignKit.button(t("Try a day…", "Experimentar um dia…"))), g(6),
				DesignKit.wide(DesignKit.button(t("Save as picture…", "Salvar como imagem…"))), g(6), DesignKit.wide(DesignKit.button(t("Print…", "Imprimir…"))));
		return review(1, t("The tree it learned", "A árvore aprendida"), t("Start at the top and answer one question at a time. The round ends are the answers.", "Comece no alto e responda uma pergunta por vez. As pontas redondas são as respostas."),
				boxed(tree(false)), side, 300, t("3 questions, 5 answers, from 14 days", "3 perguntas, 5 respostas, de 14 dias"), back(), next(t("Save the model…", "Salvar o modelo…")));
	}

	static JComponent tryPage() {
		String[][] q = { { "outlook", "sunny" }, { "temperature", "cool" }, { "humidity", "high" }, { "windy", "TRUE" } };
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Try a day", "Experimentar um dia")), g(8)));
		for (String[] r : q) {
			c.add(DesignKit.row(8, DesignKit.body(r[0]), DesignKit.push(), DesignKit.fixed(DesignKit.combo(r[1], t("not known", "não sei")), 140)));
			c.add(g(6));
		}
		c.addAll(List.of(g(8), DesignKit.section(t("The tree says “no”", "A árvore diz “no”")), g(5),
				PlugInKit.say(t("All 3 sunny days with high humidity in your data were “no”.", "Todos os 3 dias “sunny” com umidade “high” em seus dados foram “no”."), PlugInKit.TEXT), g(6),
				PlugInKit.say(t("On this path “temperature” and “windy” are not asked.", "Neste caminho, “temperature” e “windy” não são perguntadas."), PlugInKit.TEXT), g(14), DesignKit.section(t("What the others say", "O que os outros dizem")), g(8),
				MebnLearningMockups.table(new int[] { 150 }, 28, -1, new String[] { t("Method", "Método"), "play" }, new Object[] { t("Rules (CNM)", "Regras (CNM)"), "no" }, new Object[] { t("Neural network", "Rede neural"), "no" }, new Object[] { "Naive Bayes", "no  " + DesignKit.percent(.735) }), g(12),
				DesignKit.wide(DesignKit.button(t("Answer a whole file…", "Responder um arquivo inteiro…")))));
		return review(1, t("Try a day on the tree", "Experimentar um dia na árvore"), t("Change a clue, and the path and the answer follow at once.", "Mude uma pista: o caminho e a resposta acompanham na hora."), boxed(tree(true)), card(c.toArray(new JComponent[0])), 300,
				t("A day that is not in the file", "Um dia que não está no arquivo"), back(), next(t("Save the model…", "Salvar o modelo…")));
	}

	// ---- 8 neural network ----

	/** One run: pass, mean squared error. */
	static final double[][] CURVE = { { 0, .2648 }, { 5, .2240 }, { 10, .1978 }, { 15, .1672 }, { 20, .1355 }, { 25, .1071 }, { 30, .0852 }, { 35, .0689 }, { 40, .0563 }, { 45, .0464 }, { 50, .0387 }, { 55, .0327 }, { 60, .0279 }, { 65, .0239 }, { 70, .0206 }, { 75, .0179 },
			{ 80, .0156 }, { 85, .0138 }, { 90, .0122 }, { 95, .0109 }, { 100, .0099 }, { 120, .0069 }, { 140, .0053 }, { 160, .0042 }, { 180, .0035 }, { 200, .0029 }, { 220, .0025 }, { 240, .0022 }, { 260, .0020 }, { 280, .0018 }, { 300, .0016 }, { 320, .0015 }, { 340, .0014 },
			{ 360, .0013 }, { 380, .0012 } };

	static JComponent curve() {
		JPanel x = new JPanel(null) {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				g.setColor(DesignKit.panel());
				g.fillRect(0, 0, getWidth(), getHeight());
				double l = 58, r = getWidth() - 24, t = 48, b = getHeight() - 50;
				g.setFont(DesignKit.font(Font.BOLD, 13f));
				g.setColor(DesignKit.p.text());
				g.drawString(t("Error on the days it learned from (mean squared error)", "Erro nos dias com que aprendeu (erro quadrático médio)"), 16, 26);
				g.setStroke(new BasicStroke(1f));
				for (int i = 0; i <= 6; i++) {
					double y = b - (b - t) * i / 6;
					g.setColor(DesignKit.p.divider());
					g.draw(new Line2D.Double(l, y, r, y));
					String s = num(String.format(Locale.US, "%.2f", i * .05));
					g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
					g.setColor(DesignKit.p.mutedText());
					g.drawString(s, (float) l - 8 - g.getFontMetrics().stringWidth(s), (float) y + 4);
				}
				for (int i = 0; i <= 4; i++) {
					CoreMockups.centre(g, "" + i * 100, DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), l + (r - l) * i / 4, b + 18);
				}
				CoreMockups.centre(g, t("Passes over the data", "Passadas pelos dados"), DesignKit.font(Font.PLAIN, 12f), DesignKit.p.text(), (l + r) / 2, b + 38);
				Path2D c = new Path2D.Double();
				for (int i = 0; i < CURVE.length; i++) {
					double px = l + (r - l) * CURVE[i][0] / 400, py = b - (b - t) * CURVE[i][1] / .3;
					if (i == 0) {
						c.moveTo(px, py);
					} else {
						c.lineTo(px, py);
					}
				}
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.draw(c);
				double px = l + (r - l) / 4, py = b - (b - t) * .0099 / .3;
				g.setColor(DesignKit.panel());
				g.fill(new Ellipse2D.Double(px - 5, py - 5, 10, 10));
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2.2f));
				g.draw(new Ellipse2D.Double(px - 5, py - 5, 10, 10));
				g.setFont(DesignKit.font(Font.BOLD, 12.5f));
				g.setColor(DesignKit.p.text());
				g.drawString(num("0.0099") + t(" after 100 passes", " depois de 100 passadas"), (float) px + 6, (float) py - 14);
				g.dispose();
			}

			private String t(String en, String pt) {
				return UnbMinerMockups.t(en, pt);
			}
		};
		x.setBorder(BorderFactory.createLineBorder(DesignKit.p.nodeBorder()));
		return DesignKit.pref(x, 600, 400);
	}

	static JComponent neural() {
		JComponent side = DesignKit.column(card(DesignKit.section(t("It learned these days by heart", "Ela decorou estes dias")), g(8), fact(t("On the 14 days it learned from", "Nos 14 dias com que aprendeu"), t("14 right", "14 certos")), g(4), fact(t("On days it had not seen", "Em dias que não tinha visto"), t("8 right", "8 certos")), g(10),
				PlugInKit.say(t("A small error here does <b>not</b> mean good predictions. Always answering “yes” is right on 9.", "Um erro pequeno aqui <b>não</b> quer dizer boas previsões. Responder sempre “yes” acerta 9."), PlugInKit.TEXT), g(12), DesignKit.wide(DesignKit.button(t("Compare with the others", "Comparar com os outros")))), g(12),
				card(DesignKit.section(t("How it learned", "Como aprendeu")), g(8), fact(t("Hidden units", "Unidades ocultas"), "3"), g(4), fact(t("Passes", "Passadas"), "400"), g(4), fact(t("Learning rate", "Taxa de aprendizado"), num("0.3")), g(4), fact(t("Momentum", "Momento"), num("0.2")), g(4), fact(t("Response curve", "Curva de resposta"), t("Sigmoid", "Sigmoide")), g(10),
						PlugInKit.quiet(t("It starts from random numbers, so learning again gives a slightly different curve.", "Ela começa de números ao acaso, então aprender de novo dá uma curva um pouco diferente."), PlugInKit.TEXT), g(10), DesignKit.row(8, DesignKit.button(t("Learn again", "Aprender de novo")), DesignKit.button(t("Change…", "Mudar…")), DesignKit.push())));
		JComponent centre = DesignKit.panel(new BorderLayout(0, 8));
		centre.add(curve());
		centre.add(DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Save as picture…", "Salvar como imagem…")), DesignKit.button(t("Print…", "Imprimir…"))), BorderLayout.SOUTH);
		return review(3, t("The neural network", "A rede neural"), t("How the error went down while it learned.", "Como o erro diminuiu enquanto ela aprendia."), centre, side, 300, t("Learned from 14 days", "Aprendeu com 14 dias"), back(), next(t("Save the model…", "Salvar o modelo…")));
	}

	// ---- 9 rules ----

	/** Conditions, answer, right in percent, days where it applies and is right. */
	static final Object[][] RULES = { { "windy = FALSE", "yes", .75, 6 }, { "humidity = normal", "yes", 6 / 7d, 6 }, { "temperature = mild", "yes", 4 / 6d, 4 }, { "humidity = normal, windy = FALSE", "yes", 1d, 4 }, { "outlook = overcast", "yes", 1d, 4 }, { "outlook = rainy", "yes", .6, 3 },
			{ "outlook = sunny", "no", .6, 3 }, { "temperature = cool", "yes", .75, 3 }, { "outlook = rainy, windy = FALSE", "yes", 1d, 3 }, { "outlook = sunny, humidity = high", "no", 1d, 3 } };

	static JComponent right(double v) {
		return MebnLearningMockups.draw(190, 30, g -> {
			g.setFont(DesignKit.font(Font.PLAIN, 13f));
			g.setColor(DesignKit.p.text());
			String s = Math.round(v * 100) + "%";
			g.drawString(s, 40 - g.getFontMetrics().stringWidth(s), 20);
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(50, 11, 104, 8, 8, 8));
			g.setColor(DesignKit.outline());
			g.fill(new RoundRectangle2D.Double(50, 11, 104 * v, 8, 8, 8));
		});
	}

	static JComponent rules() {
		Object[][] r = new Object[RULES.length][];
		for (int i = 0; i < r.length; i++) {
			r[i] = new Object[] { RULES[i][0], DesignKit.strong("play = " + RULES[i][1]), right((Double) RULES[i][2]), RULES[i][3] + t(" of 14", " de 14") };
		}
		JPanel centre = DesignKit.panel(new BorderLayout(0, 8));
		centre.add(DesignKit.row(8, DesignKit.fixed(DesignKit.search(t("Find a rule", "Procurar uma regra")), 210), DesignKit.body(t("Answer", "Resposta")), DesignKit.fixed(DesignKit.combo(t("any", "qualquer"), "yes", "no"), 110), DesignKit.push(), DesignKit.button(t("Print…", "Imprimir…"))), BorderLayout.NORTH);
		centre.add(PlugInKit.north(DesignKit.column(MebnLearningMockups.table(new int[] { 286, 120, 172 }, 34, 9, new String[] { t("If", "Se"), t("Then", "Então"), t("Right (confidence)", "Acerto (confiança)"), t("Seen on (support)", "Visto em (suporte)") }, r), g(8), DesignKit.caption(t("The 10 most frequent of 73 rules. Scroll for more.", "As 10 mais frequentes de 73 regras. Role para ver mais.")))));
		JComponent side = DesignKit.column(card(DesignKit.section(t("The rule you chose", "A regra escolhida")), g(6), PlugInKit.say(t("When “outlook” is <b>sunny</b> and “humidity” is <b>high</b>, “play” was <b>no</b> on 3 of 3 days.", "Quando “outlook” é <b>sunny</b> e “humidity” é <b>high</b>, “play” foi <b>no</b> em 3 de 3 dias."), PlugInKit.TEXT), g(6),
				PlugInKit.quiet(t("3 days are few. The next one may be different.", "3 dias são poucos. O próximo pode ser diferente."), PlugInKit.TEXT)), g(12),
				card(DesignKit.section(t("Which rules to keep", "Quais regras manter")), g(8), setting(t("Clues in a rule, at most", "Pistas por regra, no máximo"), value("3")), g(6), setting(t("Seen on at least", "Vista em pelo menos"), value("7%")), g(6), setting(t("Right at least", "Certa em pelo menos"), value("60%")), g(10),
						PlugInKit.say(t("<b>73 of 89 rules</b> pass. The others are kept aside, and come back if you lower these numbers.", "<b>73 de 89 regras</b> passam. As outras ficam guardadas, e voltam se você baixar estes números."), PlugInKit.TEXT), g(12), DesignKit.wide(DesignKit.button(t("Try a day…", "Experimentar um dia…")))));
		return review(2, t("The rules it found", "As regras encontradas"), t("Each rule stands on its own. The strongest rule that fits a day gives the answer.", "Cada regra vale por si. A regra mais forte que se aplica a um dia dá a resposta."), centre, side, 300, t("73 rules", "73 regras"), back(), next(t("Save the model…", "Salvar o modelo…")));
	}

	// ---- 10 naive Bayes ----

	static JComponent naive() {
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("p", "play", CH, .5, .17).rows(new Object[] { "yes", .265 }, new Object[] { "no", .735 }).sel(), new PlugInKit.Node("o", "outlook", CH, .16, .55).rows(new Object[] { "sunny", 1d }, new Object[] { "overcast", 0d }, new Object[] { "rainy", 0d }).seen(0),
				new PlugInKit.Node("t", "temperature", CH, .34, .84).rows(new Object[] { "hot", 0d }, new Object[] { "mild", 0d }, new Object[] { "cool", 1d }).seen(2), new PlugInKit.Node("h", "humidity", CH, .64, .84).rows(new Object[] { "high", 1d }, new Object[] { "normal", 0d }).seen(0),
				new PlugInKit.Node("w", "windy", CH, .84, .55).rows(new Object[] { "TRUE", 1d }, new Object[] { "FALSE", 0d }).seen(0));
		PlugInKit.Graph gr = new PlugInKit.Graph(n, List.of(new PlugInKit.Arc("p", "o"), new PlugInKit.Arc("p", "t"), new PlugInKit.Arc("p", "h"), new PlugInKit.Arc("p", "w")));
		gr.cardW = 152;
		JComponent side = DesignKit.column(card(DesignKit.section(t("play for this day", "play para este dia")), g(8), MebnLearningMockups.draw(262, 50, g -> MebnLearningMockups.bars(g, 262, new Object[][] { { "yes", .265 }, { "no", .735 } }, 40)), g(6),
				PlugInKit.say(t("With no clue, “yes” has 62.5%.", "Sem nenhuma pista, “yes” tem 62,5%."), PlugInKit.TEXT)), g(12),
				card(DesignKit.section(t("It is a normal network", "É uma rede comum")), g(6), PlugInKit.say(t("Here each clue depends only on “play”. Click a state to observe it, as in any network.", "Aqui cada pista depende só de “play”. Clique em um estado para observá-lo, como em qualquer rede."), PlugInKit.TEXT), g(10), DesignKit.wide(DesignKit.button(t("Open in its own tab", "Abrir em uma aba própria")))), g(12),
				card(DesignKit.section(t("Let the clues depend on each other", "Deixar as pistas dependerem entre si")), g(6), PlugInKit.say(t("Learning can add arcs between the clues (TAN, BAN), with these same data.", "O Aprendizado pode pôr arcos entre as pistas (TAN, BAN), com estes mesmos dados."), PlugInKit.TEXT), g(10), DesignKit.wide(DesignKit.button(t("Continue in Learning", "Continuar no Aprendizado")))));
		return review(4, t("The naive Bayes network", "A rede naive Bayes"), t("One day observed: sunny, cool, high humidity, windy.", "Um dia observado: sunny, cool, umidade high, windy TRUE."), boxed(gr), side, 300, t("5 nodes · 4 arcs · 4 observed", "5 nós · 4 arcos · 4 observados"), back(),
				next(t("Save the network…", "Salvar a rede…")));
	}

	// ---- 11 compare ----

	static JComponent score(int n, boolean best) {
		return MebnLearningMockups.draw(300, 40, g -> {
			g.setFont(DesignKit.font(best ? Font.BOLD : Font.PLAIN, 13f));
			g.setColor(DesignKit.p.text());
			g.drawString("" + n, n > 9 ? 0 : 8, 25);
			for (int i = 0; i < 14; i++) {
				Shape s = new RoundRectangle2D.Double(26 + i * 15, 14, 12, 12, 4, 4);
				g.setColor(i < n ? best ? DesignKit.p.accent() : DesignKit.outline() : DesignKit.p.canvas());
				g.fill(s);
				g.setColor(i < n && best ? DesignKit.p.accent() : DesignKit.outline());
				g.draw(s);
			}
		});
	}

	static JComponent matrix(int[][] m) {
		return MebnLearningMockups.draw(PlugInKit.TEXT, 142, g -> {
			String[] s = { "yes", "no" };
			CoreMockups.centre(g, t("It said", "Ele disse"), DesignKit.font(Font.PLAIN, 12f), DesignKit.p.mutedText(), 176, 11);
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(t("It was", "Era"), 0, 32);
			for (int i = 0; i < 2; i++) {
				CoreMockups.centre(g, s[i], DesignKit.font(Font.BOLD, 13f), DesignKit.p.text(), 132 + i * 88, 32);
				g.setFont(DesignKit.font(Font.BOLD, 13f));
				g.drawString(s[i], 0, 66 + i * 50);
				for (int k = 0; k < 2; k++) {
					Shape c = new RoundRectangle2D.Double(90 + k * 88, 40 + i * 50, 84, 46, 10, 10);
					g.setColor(i == k ? DesignKit.p.selectionFill() : DesignKit.p.canvas());
					g.fill(c);
					g.setColor(DesignKit.outline());
					g.setStroke(new BasicStroke(1f));
					g.draw(c);
					CoreMockups.centre(g, "" + m[i][k], DesignKit.font(Font.BOLD, 15f), DesignKit.p.text(), 132 + k * 88, 60 + i * 50);
					CoreMockups.centre(g, i == k ? t("right", "certo") : t("wrong", "errado"), DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), 132 + k * 88, 76 + i * 50);
				}
			}
		});
	}

	static JComponent compare() {
		Object[][] m = { { t("Decision tree", "Árvore de decisão"), "C4.5", 11, 14 }, { t("Decision tree, basic", "Árvore de decisão, básica"), "ID3", 11, 14 }, { t("Rules", "Regras"), "CNM", 10, 10 }, { t("Neural network", "Rede neural"), t("backpropagation", "retropropagação"), 8, 14 }, { t("Bayesian network", "Rede bayesiana"), "naive Bayes", 7, 13 } };
		Object[][] r = new Object[6][];
		for (int i = 0; i < 5; i++) {
			r[i] = new Object[] { DesignKit.pad(DesignKit.column(DesignKit.strong((String) m[i][0]), DesignKit.caption((String) m[i][1])), 6, 0, 0, 0), score((Integer) m[i][2], i < 2), m[i][3] + t(" of 14", " de 14"), DesignKit.link(t("See it", "Ver")) };
		}
		r[5] = new Object[] { DesignKit.pad(DesignKit.column(DesignKit.strong(t("Always “yes”", "Sempre “yes”")), DesignKit.caption(t("no method, to compare", "sem método, para comparar"))), 6, 0, 0, 0), score(9, false), t("9 of 14", "9 de 14"), "" };
		JComponent left = DesignKit.column(MebnLearningMockups.table(new int[] { 208, 268, 150 }, 48, 0, new String[] { t("Method", "Método"), t("Right on days it had not seen", "Certos em dias que não viu"), t("On its own days", "Nos próprios dias"), "" }, r), g(12),
				DesignKit.note(t("<b>14 days are too few to pick a winner.</b> 11 against 9 is a difference of two days. Test again when you have more rows.", "<b>14 dias são poucos para escolher um vencedor.</b> 11 contra 9 é uma diferença de dois dias. Teste de novo quando tiver mais linhas."), 540, true));
		JComponent side = card(DesignKit.section(t("Decision tree: where it goes wrong", "Árvore de decisão: onde ela erra")), g(3), DesignKit.caption(t("On days it had not seen", "Em dias que não tinha visto")), g(12), matrix(new int[][] { { 8, 1 }, { 2, 3 } }), g(8),
				PlugInKit.say(t("Of the 9 days that were “yes” it found 8. Of the 5 that were “no” it found 3.", "Dos 9 dias que foram “yes”, ela achou 8. Dos 5 que foram “no”, achou 3."), PlugInKit.TEXT), g(12), DesignKit.wide(DesignKit.button(t("Show the 3 wrong days", "Mostrar os 3 dias errados"))), g(6),
				DesignKit.wide(DesignKit.button(t("Rates and limits…", "Taxas e limites…"))), g(6), DesignKit.wide(DesignKit.menu(t("How it answers: most likely", "Como responde: mais provável"))), g(6), DesignKit.wide(DesignKit.button(t("Test on another file…", "Testar em outro arquivo…"))));
		return review(0, t("Which method predicts best?", "Qual método prevê melhor?"), t("Each day was predicted by a model that learned from the other 13.", "Cada dia foi previsto por um modelo que aprendeu com os outros 13."), PlugInKit.north(left), side, 300, t("5 methods, 14 days", "5 métodos, 14 dias"), back(), DesignKit.button(t("Save the results…", "Salvar os resultados…")),
				next(t("Save the tree…", "Salvar a árvore…")));
	}

	// ---- 12 many files ----

	static JComponent many() {
		JComponent files = card(DesignKit.row(8, DesignKit.section(t("1  Files", "1  Arquivos")), DesignKit.push(), DesignKit.button(t("Add files…", "Adicionar arquivos…"))), g(10),
				MebnLearningMockups.table(new int[] { 34, 330, 130, 180, 250 }, 38, -1, new String[] { "", t("File", "Arquivo"), t("Rows", "Linhas"), t("Predict", "Prever"), t("Column that counts rows", "Coluna que conta linhas"), "" }, file("weather.nominal.arff", "14", "play"), file("zoo3.arff", "101", "type"), file("zoo4.arff", "101", "catsize")));
		JComponent prep = card(DesignKit.section(t("2  Rare answers", "2  Respostas raras")), g(4), PlugInKit.quiet(t("Balance the rows before learning. Each choice is tried.", "Equilibre as linhas antes de aprender. Cada escolha é testada."), 320), g(8), MebnLearningMockups.tick(t("Leave the rows as they are", "Deixar as linhas como estão"), true),
				MebnLearningMockups.tick(t("Repeat rare rows (oversampling)", "Repetir linhas raras (oversampling)"), true), MebnLearningMockups.tick(t("Make new rare rows (SMOTE)", "Criar linhas raras novas (SMOTE)"), false), MebnLearningMockups.tick(t("Take a simple sample", "Tirar uma amostra simples"), false), g(6), DesignKit.link(t("4 more, by groups of similar rows", "Mais 4, por grupos de linhas parecidas")));
		JComponent meth = card(DesignKit.section(t("3  Methods", "3  Métodos")), g(4), PlugInKit.quiet(t("Each file is learned with each of them.", "Cada arquivo é aprendido com cada um deles."), 320), g(8), MebnLearningMockups.tick(t("Decision tree (C4.5)", "Árvore de decisão (C4.5)"), true), MebnLearningMockups.tick(t("Bayesian network (naive Bayes)", "Rede bayesiana (naive Bayes)"), true), g(6),
				PlugInKit.quiet(t("The other methods can't run here yet.", "Os outros métodos ainda não rodam aqui."), 320));
		JComponent meas = card(DesignKit.section(t("4  What to report", "4  O que informar")), g(4), PlugInKit.quiet(t("One table for all files.", "Uma tabela para todos os arquivos."), 320), g(8), MebnLearningMockups.tick(t("How well it ranks the cases (AUC)", "Quão bem ordena os casos (AUC)"), true), MebnLearningMockups.tick(t("Points of the ROC curve", "Pontos da curva ROC"), false), g(6), DesignKit.link(t("Settings of the test…", "Opções do teste…")));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.p.nodeFill());
		head.add(DesignKit.row(10, DesignKit.button(t("Start page", "Página inicial")), DesignKit.text(t("Compare methods on many files", "Comparar métodos em vários arquivos"), Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), DesignKit.push(), DesignKit.button(t("Open a set-up…", "Abrir uma montagem…")), DesignKit.button(t("Save this set-up…", "Salvar esta montagem…")), DesignKit.button(t("Help", "Ajuda"))));
		DesignKit.edge(head, 0, 0, 1, 0);
		x.add(DesignKit.pad(head, 9, 12, 9, 12), BorderLayout.NORTH);
		JPanel three = DesignKit.panel(new GridLayout(1, 3, 14, 0));
		three.add(prep);
		three.add(meth);
		three.add(meas);
		JComponent body = DesignKit.column(files, g(14), three, g(14), card(DesignKit.section(t("Results", "Resultados")), g(6), PlugInKit.say(t("Nothing has run yet. This set-up is 3 files × 2 ways to balance × 2 methods, <b>12 combinations</b> in all.", "Nada rodou ainda. Esta montagem tem 3 arquivos × 2 formas de equilibrar × 2 métodos, <b>12 combinações</b> no total."), 900)));
		x.add(DesignKit.pad(PlugInKit.north(body), 18, 34, 14, 34));
		JPanel foot = DesignKit.filled(new BorderLayout(), DesignKit.p.nodeFill());
		foot.add(DesignKit.row(8, DesignKit.text(t("You can keep working in the other tabs while it runs. ", "Você pode continuar nas outras abas enquanto isso roda. "), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(), next(t("Run the comparison", "Rodar a comparação"))));
		DesignKit.edge(foot, 1, 0, 0, 0);
		x.add(DesignKit.pad(foot, 9, 14, 9, 14), BorderLayout.SOUTH);
		return PlugInKit.app(false, t("UnBMiner: comparison", "UnBMiner: comparação"), x, t("Ready.", "Pronto."), null);
	}

	static Object[] file(String f, String rows, String predict) {
		return new Object[] { MebnLearningMockups.tick("", true), DesignKit.strong(f), rows, small(DesignKit.combo(predict), 100), t("none", "nenhuma"), DesignKit.link(t("Remove", "Remover")) };
	}
}
