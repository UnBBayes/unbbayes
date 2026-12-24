import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of the new Markov logic networks window (#2211). Never shipped.
 *
 * <p>Everything is the plug-in's own example, samples/smoke: the program, the 8 pieces of evidence and the question are
 * its files. The answers of one run (70% and 30%) are those of today's picture in docs/tutorials/mln.md. The ten runs are
 * the ones recorded in mln-smoke-infer-runs.txt with PostgreSQL 17.12; their averages are taken here. The exact
 * probabilities are the tutorial's, calculated by its test over the 1,024 possible situations; the plug-in itself can't
 * do that today. 1.65 is e to the power of 0.5, the weight. The counts of the other examples are the lines of their
 * files. Illustrative: the running state and the misspelled predicate.</p>
 */
public final class MlnMockups {
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT, EV = DesignKit.Kind.ENTITY;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-start", MlnMockups::start);
			s.put("02-program", () -> program(false));
			s.put("03-mistake", () -> program(true));
			s.put("04-evidence", MlnMockups::evidence);
			s.put("05-question", MlnMockups::question);
			s.put("06-no-database", MlnMockups::noDatabase);
			s.put("07-connect", MlnMockups::connect);
			s.put("08-running", MlnMockups::running);
			s.put("09-answers", () -> answers(ONE));
			s.put("10-ten-runs", () -> answers(TEN));
			s.put("11-exact", () -> answers(EXACT));
			s.put("12-answers-pt", () -> answers(ONE));
		});
	}

	// ---- start ----

	static JComponent start() {
		JComponent open = DesignKit.wide(MebnLearningMockups.card(DesignKit.section(t("Open a project", "Abrir um projeto")), g(6),
				PlugInKit.say(t("Choose the program, a .mln file. The evidence and the question next to it, evidence.db and query.db, are opened with it.", "Escolha o programa, um arquivo .mln. As evidências e a pergunta ao lado dele, evidence.db e query.db, são abertas junto."), 480), g(16),
				DesignKit.row(8, DesignKit.primary(t("Open a program…", "Abrir um programa…")), DesignKit.button(t("New project", "Novo projeto")), DesignKit.push())));
		JComponent db = DesignKit.wide(MebnLearningMockups.card(DesignKit.row(8, new JLabel(MebnLearningMockups.warnIcon()), DesignKit.section(t("No database yet", "Ainda sem banco de dados")), DesignKit.push()), g(6),
				PlugInKit.say(t("You can write and check a project now. To get answers, UnBBayes needs a PostgreSQL database. Setting it up takes about 15 minutes, once.", "Você já pode escrever e conferir um projeto. Para obter respostas, o UnBBayes precisa de um banco PostgreSQL. Preparar um leva uns 15 minutos, uma vez só."), 480), g(16),
				DesignKit.row(8, DesignKit.button(t("Set it up…", "Preparar…")), DesignKit.button(t("I have one…", "Já tenho um…")), DesignKit.push())));
		Object[][] r = { { "smoke", t("Do the friends of smokers smoke?", "Os amigos de fumantes fumam?"), 3, 3, 8 }, { "class", t("Which subject is each paper about?", "De que assunto trata cada artigo?"), 4, 15, 82684 }, { "cse", t("Who advises whom in a department?", "Quem orienta quem em um departamento?"), 22, 94, 731 }, { "ie", t("Which citations name the same paper?", "Quais citações são do mesmo artigo?"), 21, 1021, 255532 } };
		Object[][] rows = new Object[r.length][];
		for (int i = 0; i < r.length; i++) {
			rows[i] = new Object[] { DesignKit.strong((String) r[i][0]), r[i][1], count(r[i][2]), count(r[i][3]), count(r[i][4]), DesignKit.link(t("Open", "Abrir")) };
		}
		JComponent ex = MebnLearningMockups.table(new int[] { 130, 400, 150, 130, 170 }, 36, -1, new String[] { t("Example", "Exemplo"), t("What it asks", "O que ele pergunta"), t("Predicates", "Predicados"), t("Rules", "Regras"), t("Evidence", "Evidências"), "" }, rows);
		JComponent how = MebnLearningMockups.grid(3, 14, tell("1", t("Write rules", "Escreva regras"), t("If someone is a friend of a smoker, then they smoke. Weight 0.4: more likely, not certain.", "Se alguém é amigo de um fumante, então fuma. Peso 0,4: mais provável, não certo.")), tell("2", t("Say what you know", "Diga o que você sabe"), t("Anna smokes. Edward smokes. Both are friends of Frank.", "Anna fuma. Edward fuma. Os dois são amigos de Frank.")),
				tell("3", t("Ask", "Pergunte"), t("Does Frank smoke? The answer is a probability, not a yes or no.", "Frank fuma? A resposta é uma probabilidade, não um sim ou não.")));
		JPanel x = DesignKit.filled(new BorderLayout(0, 18), DesignKit.p.canvas());
		x.add(DesignKit.column(DesignKit.text(t("Rules with exceptions", "Regras com exceções"), Font.BOLD, 22f, DesignKit.p.text()), g(6),
				PlugInKit.say(t("A Markov logic network (MLN) is a list of rules with weights, such as “friends of smokers smoke”. Add what you know about some people, and ask about the others.",
						"Uma rede lógica de Markov (MLN) é uma lista de regras com pesos, como “amigos de fumantes fumam”. Diga o que você sabe de algumas pessoas e pergunte sobre as outras."), 1000)), BorderLayout.NORTH);
		x.add(PlugInKit.north(DesignKit.column(DesignKit.wide(how), g(18), DesignKit.wide(MebnLearningMockups.grid(2, 14, open, db)), g(26), DesignKit.section(t("Or try an example", "Ou experimente um exemplo")), g(10), ex, g(8), DesignKit.caption(t("smoke is the one in the tutorial, and the only small one.", "smoke é o do tutorial, e o único pequeno.")))));
		return PlugInKit.app(false, "MLN", DesignKit.pad(x, 22, 34, 22, 34), t("Ready.", "Pronto."), null);
	}

	static JComponent tell(String n, String title, String line) {
		return DesignKit.wide(DesignKit.column(DesignKit.strong(n + "  " + title), g(4), PlugInKit.say(line, 320)));
	}

	static String count(Object n) {
		return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%,d", (Integer) n);
	}

	// ---- the document ----

	static final int READY = 0, NONE = 1, NOT_NEEDED = 2;

	static JComponent doc(int view, int db, JComponent last, JComponent side, JComponent centre, JComponent right, String status) {
		JComponent bar = DesignKit.row(8, DesignKit.segments(view, t("Program", "Programa"), t("Evidence", "Evidências"), t("Question", "Pergunta"), t("Answers", "Respostas")), DesignKit.push(),
				DesignKit.menu(db == READY ? t("Database: ready", "Banco de dados: pronto") : db == NONE ? t("! Database: not found", "! Banco de dados: não encontrado") : t("Database: not needed", "Banco de dados: não precisa")), DesignKit.menu(t("More", "Mais")), last);
		return PlugInKit.app(true, "smoke", PlugInKit.document(bar, side, centre, right), status, null);
	}

	static JComponent ask() {
		return DesignKit.primary(t("Ask", "Perguntar"));
	}

	static JComponent predicates(String sel, String friends, String smokes, String cancer) {
		return CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section(t("Predicates", "Predicados")), DesignKit.push(), DesignKit.link(t("Add…", "Adicionar…"))), g(4), PlugInKit.quiet(t("What can be true or false.", "O que pode ser verdadeiro ou falso."), 215), g(8), DesignKit.search(t("Filter", "Filtrar")), g(8),
				DesignKit.item(0, DesignKit.glyph(EV), "Friends(person, person)", friends, "Friends".equals(sel)), DesignKit.item(0, DesignKit.glyph(CH), "Smokes(person)", smokes, "Smokes".equals(sel)), DesignKit.item(0, DesignKit.glyph(CH), "Cancer(person)", cancer, "Cancer".equals(sel)), g(18),
				key(EV, t("evidence only: what you don't write is false", "só evidência: o que você não escreve é falso")), g(8), key(CH, t("you can ask about it", "você pode perguntar sobre ele"))));
	}

	static JComponent key(DesignKit.Kind k, String s) {
		JComponent words = PlugInKit.quiet(s, 180);
		return DesignKit.row(8, new JLabel(DesignKit.glyph(k)), words, DesignKit.push());
	}

	// ---- the program ----

	static final String[] CODE = { "// Evidence", "*Friends(person, person)", "// Some evidence, some query", "Smokes(person)", "// Query", "Cancer(person)", "", "// Rules", "", "//0.5 Smokes(x) <=> Cancer(x)", "0.5  !Smokes(a1) v Cancer(a1)", "", "// Friends(x, y) => (Smokes(x) <=> Smokes(y))",
			"0.4  !Friends(a1,a2) v !Smokes(a1) v Smokes(a2)", "0.4  !Friends(a1,a2) v !Smokes(a2) v Smokes(a1)" };

	/** The text of the program, with line numbers, one line marked and maybe a wrong word underlined. */
	static JComponent code(String[] lines, int on, String wrong) {
		return MebnLearningMockups.draw(400, lines.length * 20 + 16, g -> {
			g.setColor(DesignKit.panel());
			g.fill(new Rectangle2D.Double(0, 0, 3000, 3000));
			g.setColor(DesignKit.p.canvas());
			g.fill(new Rectangle2D.Double(0, 0, 44, 3000));
			for (int i = 0; i < lines.length; i++) {
				double y = 8 + i * 20;
				if (i == on) {
					g.setColor(wrong == null ? DesignKit.p.selectionFill() : DesignKit.p.warningFill());
					g.fill(new Rectangle2D.Double(0, y, 3000, 20));
				}
				g.setFont(DesignKit.mono(12f));
				g.setColor(DesignKit.p.mutedText());
				String n = "" + (i + 1);
				g.drawString(n, 34 - g.getFontMetrics().stringWidth(n), (float) y + 14.5f);
				g.setFont(DesignKit.mono(12.5f));
				g.setColor(lines[i].startsWith("//") ? DesignKit.p.mutedText() : DesignKit.p.text());
				g.drawString(lines[i], 56, (float) y + 14.5f);
				if (i == on && wrong != null) {
					double x = 56 + g.getFontMetrics().stringWidth(lines[i].substring(0, lines[i].indexOf(wrong))), w = g.getFontMetrics().stringWidth(wrong);
					g.setColor(DesignKit.p.warning());
					g.setStroke(new BasicStroke(1.6f));
					Path2D q = new Path2D.Double();
					q.moveTo(x, y + 18);
					for (int k = 1; k * 3 <= w; k++) {
						q.lineTo(x + k * 3, y + (k % 2 == 0 ? 18 : 16));
					}
					g.draw(q);
					g.setFont(DesignKit.font(Font.BOLD, 13f));
					g.drawString("!", 6, (float) y + 14.5f);
				}
			}
		});
	}

	static JComponent rule(String s) {
		return DesignKit.wrapped(s, 300, 13f, DesignKit.p.text());
	}

	static JComponent mono(String s) {
		return MebnLearningMockups.draw(DesignKit.width(DesignKit.mono(12f), s) + 6, 17, g -> {
			g.setFont(DesignKit.mono(12f));
			g.setColor(DesignKit.p.text());
			g.drawString(s, 0, 13);
		});
	}

	static JComponent program(boolean bad) {
		String half = t("0.5", "0,5"), four = t("0.4", "0,4"), said = "<b>", end = "</b>";
		String when = t("If ", "Se "), then = t(" then ", " então "), and = t(" and ", " e ");
		String[] lines = CODE.clone();
		if (bad) {
			lines[10] = "0.5  !Smokes(a1) v Canser(a1)";
		}
		JComponent table = MebnLearningMockups.table(new int[] { 70, 390 }, 36, 0, new String[] { t("Weight", "Peso"), t("Rule", "Regra"), t("In plain words", "Em palavras") },
				new Object[] { DesignKit.strong(half), rule(when + "Smokes(a1)" + then + said + (bad ? "Canser" : "Cancer") + "(a1)" + end), bad ? problem(t("Canser isn't declared", "Canser não foi declarado")) : t("Smoking causes cancer", "Fumar causa câncer") },
				new Object[] { DesignKit.strong(four), rule(when + "Friends(a1, a2)" + and + "Smokes(a1)" + then + said + "Smokes(a2)" + end), t("A smoker's friend smokes", "O amigo de um fumante fuma") },
				new Object[] { DesignKit.strong(four), rule(when + "Friends(a1, a2)" + and + "Smokes(a2)" + then + said + "Smokes(a1)" + end), t("And the other way round", "E vice-versa") });
		JPanel text = DesignKit.panel(new BorderLayout());
		text.add(PlugInKit.strip(DesignKit.row(10, DesignKit.strong(t("The same program as text", "O mesmo programa em texto")), DesignKit.caption("prog.mln"), DesignKit.push(), DesignKit.caption(t("Edit here or in the table above", "Edite aqui ou na tabela acima"))), 0, 1), BorderLayout.NORTH);
		text.add(code(lines, 10, bad ? "Canser" : null));
		text.setBorder(BorderFactory.createLineBorder(DesignKit.p.nodeBorder()));
		JPanel body = DesignKit.panel(new BorderLayout(0, 14));
		body.add(table, BorderLayout.NORTH);
		body.add(text);
		JPanel c = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		c.add(PlugInKit.strip(DesignKit.row(8, DesignKit.button(t("Add a rule", "Adicionar uma regra")), DesignKit.button(t("Delete the rule", "Excluir a regra")), DesignKit.push(), DesignKit.fixed(DesignKit.search(t("Find in the rules", "Buscar nas regras")), 190)), 0, 1), BorderLayout.NORTH);
		c.add(DesignKit.pad(body, 14, 16, 14, 16));
		JComponent right = bad
				? CoreMockups.inspector(CH, t("Rule 1", "Regra 1"), DesignKit.note(t("<b>Line 11: “Canser” isn't a predicate of this program.</b> Did you mean “Cancer”?", "<b>Linha 11: “Canser” não é um predicado deste programa.</b> Você quis dizer “Cancer”?"), 178, true), g(12), DesignKit.row(0, DesignKit.button(t("Change it to Cancer", "Trocar por Cancer")), DesignKit.push()), g(8),
						DesignKit.row(0, DesignKit.button(t("Declare Canser(person)", "Declarar Canser(person)")), DesignKit.push()), g(18), PlugInKit.quiet(t("You can ask again when it is fixed.", "Você pode perguntar de novo quando isto for corrigido."), PlugInKit.TEXT))
				: CoreMockups.inspector(CH, t("Rule 1", "Regra 1"), DesignKit.caption(t("In plain words, a note for you", "Em palavras, uma nota para você")), g(3), DesignKit.field(t("Smoking causes cancer", "Fumar causa câncer"), ""), g(14), DesignKit.caption(t("Weight", "Peso")), g(3), DesignKit.row(0, DesignKit.fixed(DesignKit.field(half, ""), 90), DesignKit.push()), g(12),
						PlugInKit.say(t("Each person who breaks this rule makes a situation 1.65 times less likely.", "Cada pessoa que quebra esta regra torna uma situação 1,65 vez menos provável."), PlugInKit.TEXT), g(8), PlugInKit.quiet(t("A larger weight makes a stronger rule. Weight 0 says nothing.", "Um peso maior faz uma regra mais forte. Peso 0 não diz nada."), PlugInKit.TEXT), g(12), CoreMockups.box(t("Always true, no exceptions", "Sempre vale, sem exceções"), false), g(20),
						DesignKit.strong(t("As it is written", "Como está escrita")), g(6), DesignKit.row(0, mono("!Smokes(a1) v Cancer(a1)"), DesignKit.push()), g(6), PlugInKit.quiet(t("! means “not” and v means “or”. a1 stands for any person.", "! quer dizer “não” e v quer dizer “ou”. a1 é uma pessoa qualquer."), PlugInKit.TEXT), g(20),
						DesignKit.strong(t("Don't know the weights?", "Não sabe os pesos?")), g(6), DesignKit.row(0, DesignKit.link(t("Learn them from data…", "Aprender dos dados…")), DesignKit.push()));
		return doc(0, READY, bad ? CoreMockups.disabled(DesignKit.button(t("Ask", "Perguntar"))) : ask(), predicates(null, null, null, null), c, right, bad ? t("1 thing to fix before you can ask", "1 coisa a corrigir antes de perguntar") : t("3 predicates, 3 rules. Nothing to fix.", "3 predicados, 3 regras. Nada a corrigir."));
	}

	static JComponent problem(String s) {
		JLabel l = DesignKit.body(s);
		l.setIcon(MebnLearningMockups.warnIcon());
		l.setIconTextGap(6);
		return l;
	}

	// ---- the evidence ----

	static final String[] PEOPLE = { "Anna", "Bob", "Edward", "Frank", "Gary", "Helen" };

	static JComponent evidence() {
		String yes = t("true", "verdadeiro"), no = t("false", "falso");
		JComponent f = MebnLearningMockups.table(new int[] { 90, 120 }, 30, -1, new String[] { t("Person", "Pessoa"), t("is a friend of", "é amigo de"), t("True?", "Verdadeiro?") }, new Object[] { "Anna", "Bob", yes }, new Object[] { "Anna", "Edward", yes }, new Object[] { "Anna", "Frank", yes }, new Object[] { "Edward", "Frank", yes }, new Object[] { "Gary", "Helen", yes }, new Object[] { "Gary", "Frank", DesignKit.strong(no) });
		JComponent s = MebnLearningMockups.table(new int[] { 210 }, 30, -1, new String[] { t("Person", "Pessoa"), t("Smokes?", "Fuma?") }, new Object[] { "Anna", t("yes", "sim") }, new Object[] { "Edward", t("yes", "sim") });
		JComponent left = DesignKit.column(DesignKit.section("Friends(person, person)"), g(8), f, g(22), DesignKit.section("Smokes(person)"), g(8), s, g(10), PlugInKit.quiet(t("Bob, Frank, Gary and Helen aren't here, so you can ask about them.", "Bob, Frank, Gary e Helen não estão aqui, então você pode perguntar sobre eles."), 310));
		double[][] at = { { .2, .22 }, { .2, .72 }, { .62, .14 }, { .55, .5 }, { .84, .72 }, { .84, .34 } };
		List<PlugInKit.Node> n = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			boolean smokes = i == 0 || i == 2;
			n.add(new PlugInKit.Node(PEOPLE[i], PEOPLE[i], CH, at[i][0], at[i][1]).sub(smokes ? t("smokes", "fuma") : t("not known", "não se sabe")));
			if (smokes) {
				n.get(i).sub = "✓ " + n.get(i).sub;
			}
		}
		String not = t("not friends", "não são amigos");
		PlugInKit.Graph net = new PlugInKit.Graph(n, List.of(new PlugInKit.Arc("Anna", "Bob"), new PlugInKit.Arc("Anna", "Edward"), new PlugInKit.Arc("Anna", "Frank"), new PlugInKit.Arc("Edward", "Frank"), new PlugInKit.Arc("Gary", "Helen"), new PlugInKit.Arc("Gary", "Frank", PlugInKit.Look.DASHED, not, false)));
		JComponent board = PlugInKit.board(net, DesignKit.row(8, DesignKit.strong(t("The same evidence as a picture", "As mesmas evidências em uma figura")), DesignKit.push(), DesignKit.caption(t("Lines", "Linhas")), DesignKit.fixed(DesignKit.combo("Friends"), 110), DesignKit.caption(t("Marks", "Marcas")), DesignKit.fixed(DesignKit.combo("Smokes"), 110)),
				DesignKit.row(18, PlugInKit.arcKey(PlugInKit.Look.PLAIN, t("is a friend of", "é amigo de")), PlugInKit.arcKey(PlugInKit.Look.DASHED, t("written as false", "escrito como falso")), DesignKit.push()));
		JPanel body = DesignKit.panel(new BorderLayout(16, 0));
		body.add(DesignKit.fixed(PlugInKit.north(left), 330), BorderLayout.WEST);
		body.add(board);
		JPanel c = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		c.add(PlugInKit.strip(DesignKit.row(8, DesignKit.button(t("Add evidence", "Adicionar evidência")), DesignKit.button(t("Delete", "Excluir")), DesignKit.button(t("Edit as text", "Editar como texto")), DesignKit.push(), DesignKit.fixed(DesignKit.search(t("Find a name", "Buscar um nome")), 190)), 0, 1), BorderLayout.NORTH);
		c.add(DesignKit.pad(body, 14, 16, 14, 16));
		return doc(1, READY, ask(), predicates("Friends", "6", "2", "0"), c, null, t("evidence.db: 8 pieces of evidence about 6 people", "evidence.db: 8 evidências sobre 6 pessoas"));
	}

	// ---- the question ----

	static JComponent asks(boolean on, String name, String line, boolean can) {
		JCheckBox b = MebnLearningMockups.tick("", on);
		b.setEnabled(can);
		JPanel x = new DesignKit.Rounded(on ? DesignKit.p.selectionFill() : null, null, 8);
		x.setLayout(new BorderLayout(4, 0));
		x.add(can ? b : DesignKit.pad(DesignKit.text("–", Font.PLAIN, 15f, DesignKit.p.mutedText()), 0, 6, 0, 8), BorderLayout.WEST);
		x.add(DesignKit.column(can ? DesignKit.strong(name) : DesignKit.text(name, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), g(1), DesignKit.caption(line)));
		return DesignKit.wide(DesignKit.pad(x, 7, 8, 7, 8));
	}

	static JComponent number(String label, String value) {
		return DesignKit.row(8, DesignKit.body(label), DesignKit.push(), DesignKit.fixed(DesignKit.field(value, ""), 70));
	}

	static JComponent question() {
		JComponent what = MebnLearningMockups.card(DesignKit.section(t("About what?", "Sobre o quê?")), g(8), asks(true, "Smokes(person)", t("Not known for 4 people: Bob, Frank, Gary and Helen", "Não se sabe de 4 pessoas: Bob, Frank, Gary e Helen"), true), g(3), asks(false, "Cancer(person)", t("Not known for all 6 people", "Não se sabe de nenhuma das 6 pessoas"), true), g(3),
				asks(false, "Friends(person, person)", t("Evidence only, so there is nothing to ask", "Só evidência, então não há o que perguntar"), false), g(14), DesignKit.caption(t("Or only about some, separated by commas", "Ou só sobre alguns, separados por vírgulas")), g(3), DesignKit.field("", t("For example Smokes(Bob)", "Por exemplo Smokes(Bob)")));
		JComponent kind = MebnLearningMockups.card(DesignKit.section(t("What kind of answer?", "Que tipo de resposta?")), g(8), CoreMockups.algorithm(t("Both", "As duas"), t("The probabilities and the most likely situation. (Dual)", "As probabilidades e a situação mais provável. (Dual)"), true), g(3),
				CoreMockups.algorithm(t("How likely each one is", "Quão provável é cada um"), t("A probability for each person. (Marginal)", "Uma probabilidade para cada pessoa. (Marginal)"), false), g(3), CoreMockups.algorithm(t("The most likely situation", "A situação mais provável"), t("Who smokes and who doesn't, all at once. (MAP)  ", "Quem fuma e quem não fuma, tudo de uma vez. (MAP)  "), false));
		JComponent how = MebnLearningMockups.card(DesignKit.section(t("How to calculate it?", "Como calcular?")), g(8), CoreMockups.algorithm(t("Estimate it, with the database", "Estimar, com o banco de dados"), t("For questions of any size. (Tuffy)", "Para perguntas de qualquer tamanho. (Tuffy)"), true), g(3),
				CoreMockups.algorithm(t("Calculate it exactly", "Calcular exatamente"), t("No database. Possible here: 1,024 situations.", "Sem banco. Dá aqui: 1.024 situações."), false), g(18), DesignKit.strong(t("For the estimate", "Para a estimativa")), g(8), number(t("Samples", "Amostras"), "20"), g(4), PlugInKit.quiet(t("More samples take longer and vary less from run to run.", "Mais amostras demoram mais e variam menos de uma vez para outra."), 330), g(12),
				number(t("Searches for the best situation", "Buscas pela melhor situação"), "100"), g(6), number(t("Steps in each search", "Passos em cada busca"), "100"), g(12), CoreMockups.box(t("Include people no rule reaches", "Incluir pessoas que nenhuma regra alcança"), false), g(12), DesignKit.row(0, DesignKit.link(t("Restore defaults", "Restaurar padrões")), DesignKit.push()));
		JPanel page = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		page.add(DesignKit.pad(MebnLearningMockups.page(t("What do you want to know?", "O que você quer saber?"), t("The question comes from query.db. Change it here and save it with the project.", "A pergunta vem de query.db. Mude aqui e salve com o projeto."), MebnLearningMockups.beside(PlugInKit.north(DesignKit.column(what, g(14), kind)), PlugInKit.north(how), 420)), 20, 34, 18, 34));
		return doc(2, READY, ask(), null, page, null, t("Smokes(person), for 4 people", "Smokes(person), para 4 pessoas"));
	}

	// ---- the database ----

	static JComponent step(String n, String title, String... cmd) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(8, DesignKit.strong(n + "  " + title), DesignKit.push(), DesignKit.button(t("Copy", "Copiar"))), g(6)));
		JPanel box = new DesignKit.Rounded(DesignKit.p.canvas(), DesignKit.p.nodeBorder(), 6);
		List<JComponent> l = new ArrayList<>();
		for (String s : cmd) {
			l.add(mono(s));
			l.add(g(2));
		}
		box.setLayout(new BorderLayout());
		box.add(DesignKit.all(l));
		c.add(DesignKit.wide(DesignKit.pad(box, 8, 12, 7, 12)));
		return DesignKit.all(c);
	}

	static JComponent check(int state, String title, String line) {
		return MebnLearningMockups.phase(state, title, line, "");
	}

	static JComponent noDatabase() {
		JComponent steps = MebnLearningMockups.card(DesignKit.row(10, DesignKit.section(t("Set one up on this computer", "Preparar um neste computador")), DesignKit.push(), DesignKit.fixed(DesignKit.combo(t("Mac, with Homebrew", "Mac, com Homebrew")), 190)), g(4), PlugInKit.quiet(t("Copy each step into a terminal. You do this once.", "Copie cada passo para um terminal. Você faz isto uma vez só."), 600), g(12),
				step("1", t("Install PostgreSQL", "Instalar o PostgreSQL"), "brew install postgresql@17", "export PATH=\"$(brew --prefix postgresql@17)/bin:$PATH\"", "export LC_ALL=en_US.UTF-8"), g(12),
				step("2", t("Create a database folder and start it", "Criar uma pasta para o banco e iniciá-lo"), "initdb -D ~/tuffy-db --auth-local=peer --auth-host=scram-sha-256", "pg_ctl -D ~/tuffy-db -l ~/tuffy-db/server.log start"), g(12),
				step("3", t("Create its user, with a password you choose", "Criar o usuário, com uma senha que você escolhe"), "psql -d postgres \\", "  -c \"CREATE ROLE tuffer LOGIN SUPERUSER PASSWORD 'choose-a-password'\" \\", "  -c \"CREATE DATABASE tuffydb OWNER tuffer\""), g(14),
				DesignKit.row(8, DesignKit.primary(t("Done. Type the password…", "Pronto. Digitar a senha…")), DesignKit.button(t("Check again", "Verificar de novo")), DesignKit.push()));
		JComponent found = MebnLearningMockups.card(DesignKit.section(t("What UnBBayes found", "O que o UnBBayes encontrou")), g(8), check(3, t("No server answers", "Nenhum servidor responde"), "localhost:5432"), check(0, t("The user and password", "O usuário e a senha"), t("tuffer, not tried yet", "tuffer, ainda não testado")), check(0, t("The database", "O banco de dados"), t("tuffydb, not tried yet", "tuffydb, ainda não testado")), g(12), DesignKit.row(0, DesignKit.button(t("Use another server…", "Usar outro servidor…")), DesignKit.push()));
		JComponent why = MebnLearningMockups.card(DesignKit.section(t("Why a database?", "Por que um banco de dados?")), g(6), PlugInKit.say(t("Tuffy, the program that estimates the answers, keeps its work in PostgreSQL. Your files stay where they are.", "O Tuffy, o programa que estima as respostas, guarda o trabalho dele no PostgreSQL. Seus arquivos ficam onde estão."), 285), g(16),
				DesignKit.strong(t("Without one", "Sem um banco")), g(6), PlugInKit.say(t("You can still write the program and the evidence. A question as small as this one can also be calculated exactly.", "Você ainda pode escrever o programa e as evidências. Uma pergunta pequena como esta também pode ser calculada exatamente."), 285), g(12), DesignKit.row(0, DesignKit.button(t("Calculate it exactly", "Calcular exatamente")), DesignKit.push()));
		JPanel page = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		page.add(DesignKit.pad(MebnLearningMockups.page(t("To estimate answers, UnBBayes needs a database", "Para estimar respostas, o UnBBayes precisa de um banco de dados"), t("It looked for one when you opened the project, and found none.", "Ele procurou um quando você abriu o projeto e não encontrou."), MebnLearningMockups.beside(PlugInKit.north(steps), PlugInKit.north(DesignKit.column(found, g(14), why)), 340)), 18, 34, 14, 34));
		return doc(2, NONE, CoreMockups.disabled(DesignKit.button(t("Ask", "Perguntar"))), null, page, null, t("No database. Your project is open and can be edited.", "Sem banco de dados. Seu projeto está aberto e pode ser editado."));
	}

	static JComponent labelled(String label, JComponent c) {
		return DesignKit.column(DesignKit.caption(label), g(3), c);
	}

	static JComponent connect() {
		JPasswordField pw = new JPasswordField("choose-a-pass");
		pw.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		pw.setFocusable(false);
		DesignKit.wide(pw);
		JComponent c = DesignKit.column(DesignKit.row(10, labelled(t("Server", "Servidor"), DesignKit.field("localhost", "")), DesignKit.fixed(labelled(t("Port", "Porta"), DesignKit.field("5432", "")), 100)), g(12), labelled(t("Database", "Banco de dados"), DesignKit.field("tuffydb", "")), g(12),
				DesignKit.row(10, labelled(t("User", "Usuário"), DesignKit.field("tuffer", "")), labelled(t("Password", "Senha"), pw)), g(16), PlugInKit.say(t("✓ Connected. The server is PostgreSQL 17, and this user can do what Tuffy needs.", "✓ Conectado. O servidor é PostgreSQL 17, e este usuário pode fazer o que o Tuffy precisa."), 480), g(16),
				CoreMockups.box(t("Remember the password on this computer", "Lembrar a senha neste computador"), false), DesignKit.pad(PlugInKit.quiet(t("It would be written as plain text in your home folder, in .unbbayes/mln.properties. It is never saved with the project.", "Ela seria gravada como texto simples na sua pasta pessoal, em .unbbayes/mln.properties. Nunca é salva com o projeto."), 440), 2, 26, 0, 0));
		return CoreStatesMockups.modal(question(), MebnLearningMockups.dialog(t("Database for the answers", "Banco de dados para as respostas"), 540, c, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.button(t("Check again", "Verificar de novo")), DesignKit.primary(t("Use this database", "Usar este banco"))));
	}

	// ---- running and the answers ----

	static JComponent known() {
		return CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("8")), g(6), seen("Smokes(Anna)", ""), seen("Smokes(Edward)", ""), DesignKit.pad(DesignKit.row(0, DesignKit.link(t("Show all 8", "Mostrar todas as 8")), DesignKit.push()), 4, 8, 0, 0), g(18), DesignKit.section(t("Asked", "Perguntado")), g(6), DesignKit.item(0, DesignKit.glyph(CH), "Smokes(person)", t("4 people", "4 pessoas"), false), g(18),
				DesignKit.section(t("Rules used", "Regras usadas")), g(6), DesignKit.item(0, null, t("Smoking causes cancer", "Fumar causa câncer"), t("0.5", "0,5"), false), DesignKit.item(0, null, t("A smoker's friend smokes", "O amigo do fumante fuma"), t("0.4", "0,4"), false), DesignKit.item(0, null, t("And the other way round", "E vice-versa"), t("0.4", "0,4"), false)));
	}

	static JComponent seen(String s, String v) {
		return DesignKit.item(0, CoreMockups.seenIcon(), s, v, false);
	}

	static JComponent running() {
		JComponent c = MebnLearningMockups.card(MebnLearningMockups.phase(2, t("Connect to the database", "Conectar ao banco de dados"), "localhost:5432", ""), MebnLearningMockups.phase(2, t("Load the program and the evidence", "Carregar o programa e as evidências"), t("3 rules, 8 pieces of evidence", "3 regras, 8 evidências"), ""), MebnLearningMockups.phase(2, t("Find the most likely situation", "Encontrar a situação mais provável"), t("Done", "Feito"), ""),
				MebnLearningMockups.phase(1, t("Estimate the probabilities", "Estimar as probabilidades"), t("Sample 12 of 20", "Amostra 12 de 20"), ""), g(12), MebnLearningMockups.draw(500, 10, g -> {
					g.setColor(DesignKit.p.divider());
					g.fill(new RoundRectangle2D.Double(0, 0, 640, 8, 8, 8));
					g.setColor(DesignKit.p.accent());
					g.fill(new RoundRectangle2D.Double(0, 0, 640 * .6, 8, 8, 8));
				}), g(14), DesignKit.row(10, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.push()));
		JLabel d = DesignKit.strong(t("Details", "Detalhes"));
		d.setIcon(DesignKit.chevron());
		JPanel page = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		page.add(DesignKit.pad(MebnLearningMockups.page(t("Looking for answers…", "Procurando respostas…"), t("You can keep working in the other tabs.", "Você pode continuar trabalhando nas outras abas."), PlugInKit.north(DesignKit.column(DesignKit.wide(c), g(16), DesignKit.row(0, d, DesignKit.push()), g(6),
				PlugInKit.quiet(t("What Tuffy writes while it runs. Copy it if something goes wrong.", "O que o Tuffy escreve enquanto trabalha. Copie se algo der errado."), 700)))), 20, 24, 18, 24));
		return doc(3, READY, CoreMockups.disabled(DesignKit.button(t("Ask", "Perguntar"))), known(), page, CoreMockups.inspector(CH, t("While you wait", "Enquanto isso"), PlugInKit.say(t("UnBBayes imagines many possible situations, each one more or less likely by your rules, and counts how often each person smokes.", "O UnBBayes imagina muitas situações possíveis, cada uma mais ou menos provável pelas suas regras, e conta com que frequência cada pessoa fuma."), PlugInKit.TEXT), g(12),
				PlugInKit.quiet(t("With 20 samples, the numbers change from one run to the next.", "Com 20 amostras, os números mudam de uma vez para outra."), PlugInKit.TEXT)), t("Running: 20 samples", "Executando: 20 amostras"));
	}

	static final int ONE = 0, TEN = 1, EXACT = 2;
	/** Smokes(Frank) and Smokes(Bob) in the ten recorded runs. */
	static final double[] FRANK = { .75, .70, .55, .70, .60, .40, .45, .40, .65, .85 }, BOB = { .60, .45, .30, .65, .55, .45, .60, .30, .35, .45 };

	/** One probability as a number and a bar; above one half it is blue; with several runs, the bar is their average and a line joins the lowest and the highest. */
	static JComponent bar(double[] v) {
		double mean = Arrays.stream(v).average().orElse(0), lo = Arrays.stream(v).min().orElse(0), hi = Arrays.stream(v).max().orElse(0);
		return MebnLearningMockups.draw(300, 40, g -> {
			g.setFont(DesignKit.font(Font.BOLD, 13f));
			g.setColor(DesignKit.p.text());
			String s = DesignKit.percent(mean);
			g.drawString(s, 48 - g.getFontMetrics().stringWidth(s), 25);
			double x = 60, w = 230;
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(x, 15, w, 10, 9, 9));
			g.setColor(DesignKit.bar(mean > .5));
			g.fill(new RoundRectangle2D.Double(x, 15, w * mean, 10, 9, 9));
			if (v.length > 1) {
				g.setColor(DesignKit.p.text());
				g.setStroke(new BasicStroke(1.8f));
				g.draw(new Line2D.Double(x + w * lo, 20, x + w * hi, 20));
				g.draw(new Line2D.Double(x + w * lo, 14, x + w * lo, 26));
				g.draw(new Line2D.Double(x + w * hi, 14, x + w * hi, 26));
			}
		});
	}

	static JComponent detail(String name, String value) {
		JLabel n = DesignKit.text(name, Font.PLAIN, 12.5f, DesignKit.p.mutedText());
		return DesignKit.pad(DesignKit.row(8, DesignKit.fixed(n, 110), DesignKit.text(value + "   ", Font.PLAIN, 12.5f, DesignKit.p.text()), DesignKit.push()), 3, 0, 3, 0);
	}

	static JComponent muted(String s) {
		return DesignKit.text(s, Font.ITALIC, 12.5f, DesignKit.p.mutedText());
	}

	static JComponent sure(String s) {
		JLabel l = DesignKit.body(s);
		l.setIcon(CoreMockups.seenIcon());
		l.setIconTextGap(8);
		return l;
	}

	static JComponent answers(int mode) {
		String yes = t("smokes", "fuma"), no = t("doesn't smoke", "não fuma"), none = t("no estimate", "sem estimativa");
		boolean ten = mode == TEN, exact = mode == EXACT;
		String of = t(" of 10", " de 10");
		double[] f = ten ? FRANK : new double[] { exact ? .6413 : .7 }, b = ten ? BOB : new double[] { exact ? .5451 : .3 }, r = { .4348 };
		Object low = exact ? bar(r) : muted(none), low2 = exact ? bar(r) : muted(none);
		String[] head = ten ? new String[] { t("Question", "Pergunta"), t("Average, lowest and highest", "Média, menor e maior"), t("Range", "Faixa"), t("In the most likely", "Na mais provável") } : new String[] { t("Question", "Pergunta"), t("Probability  ↓", "Probabilidade  ↓"), t("In the most likely situation", "Na situação mais provável") };
		Object[][] rows = ten
				? new Object[][] { { DesignKit.strong("Smokes(Frank)"), bar(f), t("40% to 85%", "40% a 85%"), "10" + of }, { DesignKit.strong("Smokes(Bob)"), bar(b), t("30% to 65%", "30% a 65%"), "9" + of }, { "Smokes(Gary)", low, "–", "0" + of }, { "Smokes(Helen)", low2, "–", "0" + of } }
				: new Object[][] { { DesignKit.strong("Smokes(Frank)"), bar(f), yes }, { DesignKit.strong("Smokes(Bob)"), bar(b), yes }, { exact ? DesignKit.strong("Smokes(Gary)") : "Smokes(Gary)", low, no }, { exact ? DesignKit.strong("Smokes(Helen)") : "Smokes(Helen)", low2, no } };
		int[] w = ten ? new int[] { 140, 310, 100 } : new int[] { 160, 320 };
		JComponent table = MebnLearningMockups.table(w, 42, exact ? 0 : 1, head, rows);
		JComponent given = MebnLearningMockups.table(new int[] { 160, 320 }, 34, -1, new String[] { t("Already known", "Já se sabia"), "", "" }, new Object[] { "Smokes(Anna)", sure(t("true, from the evidence", "verdadeiro, das evidências")), yes }, new Object[] { "Smokes(Edward)", sure(t("true, from the evidence", "verdadeiro, das evidências")), yes });
		JComponent why = exact ? PlugInKit.quiet(t("Every person has an answer, and it is the same each time you ask.", "Todas as pessoas têm uma resposta, e ela é a mesma sempre que você pergunta."), 690)
				: PlugInKit.quiet(t("No estimate for Gary and Helen: they have no friend who smokes, so no rule gives Tuffy a reason to look at them.", "Sem estimativa para Gary e Helen: eles não têm amigo que fuma, então nenhuma regra dá ao Tuffy um motivo para olhar para eles."), 660);
		JPanel c = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		c.add(PlugInKit.strip(DesignKit.row(8, DesignKit.fixed(DesignKit.search(t("Find a name", "Buscar um nome")), 170), DesignKit.push(), DesignKit.button(t("Copy", "Copiar")), DesignKit.button(t("Save as CSV…", "Salvar como CSV…"))), 0, 1), BorderLayout.NORTH);
		JLabel log = DesignKit.strong(t("Details of the run", "Detalhes da execução"));
		log.setIcon(DesignKit.chevron());
		List<JComponent> body = new ArrayList<>(List.of(DesignKit.text(ten ? t("Who smokes? Ten runs together", "Quem fuma? Dez vezes juntas") : t("Who smokes?", "Quem fuma?"), Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), g(10), table, g(8), why, g(22), given));
		if (!exact) {
			body.addAll(List.of(g(18), DesignKit.row(0, log, DesignKit.push()), g(8), detail(t("Asked", "Perguntado"), t("Smokes(person): the probabilities and the most likely situation", "Smokes(person): as probabilidades e a situação mais provável")), detail(t("Settings", "Configuração"), (ten ? t("10 runs, ", "10 execuções, ") : "") + t("20 samples, 100 searches of 100 steps", "20 amostras, 100 buscas de 100 passos")),
					detail(t("Database", "Banco de dados"), "localhost:5432, tuffydb"), g(8), DesignKit.row(0, DesignKit.link(t("Copy what Tuffy wrote", "Copiar o que o Tuffy escreveu")), DesignKit.push())));
		}
		c.add(DesignKit.pad(PlugInKit.north(DesignKit.all(body)), 14, 16, 14, 16));
		JComponent right;
		if (mode == ONE) {
			right = CoreMockups.inspector(CH, "Smokes(Bob)", DesignKit.note(t("<b>The two answers disagree.</b> Bob smokes in the most likely situation, but his estimate is only 30%.", "<b>As duas respostas discordam.</b> Bob fuma na situação mais provável, mas a estimativa dele é só 30%."), 178, true), g(10),
					PlugInKit.say(t("This estimate comes from only 20 samples, so another run can give a very different number.", "Esta estimativa vem de só 20 amostras, então outra execução pode dar um número bem diferente."), PlugInKit.TEXT), g(12), DesignKit.row(0, DesignKit.button(t("Ask 10 times and compare", "Perguntar 10 vezes e comparar")), DesignKit.push()), g(6), DesignKit.row(0, DesignKit.button(t("Calculate it exactly", "Calcular exatamente")), DesignKit.push()), g(22),
					DesignKit.strong(t("What it depends on", "Do que depende")), g(4), seen("Friends(Anna, Bob)", null), seen("Smokes(Anna)", null), g(4), PlugInKit.quiet(t("A smoker's friend smokes, with weight 0.4.", "O amigo de um fumante fuma, com peso 0,4."), PlugInKit.TEXT));
		} else if (ten) {
			right = CoreMockups.inspector(CH, "Smokes(Bob)", DesignKit.strong(t("The ten runs", "As dez execuções")), g(8), MebnLearningMockups.draw(262, 96, g -> dots(g)), g(10), PlugInKit.say(t("The estimates go from 30% to 65%. One run alone can't tell you whether Bob is more likely to smoke than not.", "As estimativas vão de 30% a 65%. Uma execução sozinha não diz se é mais provável que Bob fume ou não."), PlugInKit.TEXT), g(12),
					PlugInKit.quiet(t("The average is steadier, but Tuffy's estimates stay a little off even with many samples.", "A média é mais firme, mas as estimativas do Tuffy ficam um pouco erradas mesmo com muitas amostras."), PlugInKit.TEXT), g(14), DesignKit.row(0, DesignKit.button(t("Calculate it exactly", "Calcular exatamente")), DesignKit.push()));
		} else {
			right = CoreMockups.inspector(CH, "Smokes(Frank)", DesignKit.strong(t("Why Frank comes first", "Por que Frank vem primeiro")), g(6), PlugInKit.say(t("Two people who smoke are friends of his. Bob has one such friend. Gary and Helen have none.", "Duas pessoas que fumam são amigas dele. Bob tem uma. Gary e Helen não têm nenhuma."), PlugInKit.TEXT), g(6), seen("Friends(Anna, Frank)", null), seen("Friends(Edward, Frank)", null), g(18),
					DesignKit.strong(t("How it was calculated", "Como foi calculado")), g(6), PlugInKit.say(t("10 things aren't known: whether 4 people smoke, and whether 6 have cancer. That makes 1,024 possible situations. UnBBayes weighed them all.", "10 coisas não se sabem: se 4 pessoas fumam e se 6 têm câncer. São 1.024 situações possíveis. O UnBBayes pesou todas."), PlugInKit.TEXT), g(18),
					DesignKit.strong(t("Why less than half for Gary?", "Por que menos da metade para Gary?")), g(6), PlugInKit.say(t("Smoking goes with cancer in your rules. Someone who smokes and has no cancer breaks one, so smoking is a little less likely.", "Nas suas regras, fumar vem com câncer. Quem fuma e não tem câncer quebra uma delas, então fumar é um pouco menos provável."), PlugInKit.TEXT));
		}
		return doc(3, exact ? NOT_NEEDED : READY, DesignKit.primary(t("Ask again", "Perguntar de novo")), known(), c, right, ten ? t("10 runs with 20 samples each", "10 execuções com 20 amostras cada") : exact ? t("Exact, over 1,024 situations", "Exato, em 1.024 situações") : t("One run with 20 samples", "Uma execução com 20 amostras"));
	}

	/** Bob's ten estimates, one dot each, on a line from 0% to 100%; the longer mark is their average. */
	static void dots(Graphics2D g) {
		double w = 250, x0 = 6;
		g.setColor(DesignKit.outline());
		g.setStroke(new BasicStroke(1.2f));
		g.draw(new Line2D.Double(x0, 66, x0 + w, 66));
		for (int i = 0; i <= 2; i++) {
			double x = x0 + w * i / 2;
			g.draw(new Line2D.Double(x, 62, x, 70));
			String s = i * 50 + "%";
			g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
			double sw = g.getFontMetrics().stringWidth(s);
			g.drawString(s, (float) (i == 0 ? x0 : i == 1 ? x - sw / 2 : x - sw), 86f);
		}
		Map<Double, Integer> n = new HashMap<>();
		for (double v : BOB) {
			int k = n.merge(v, 1, Integer::sum);
			g.setColor(DesignKit.p.accent());
			g.fill(new Ellipse2D.Double(x0 + w * v - 5, 66 - 6 - k * 13, 10, 10));
		}
	}
}
