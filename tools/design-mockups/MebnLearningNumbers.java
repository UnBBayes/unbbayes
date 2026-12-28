import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.function.Supplier;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

import unbbayes.gui.Theme;

/**
 * Design mockups for MEBN Learning 0.5.0 (#3400, #4121): a column of numbers becomes a number, and the data is saved with the model. Never shipped.
 * The tables are those of {@code factory.py}, and the answer to the changed Load is calculated by the same script. The large tables are the same with 4,000
 * machines. Built and run like {@link MebnLearningMockups}.
 */
public class MebnLearningNumbers extends MebnLearningMockups {

	public static void main(String[] a) throws Exception {
		String only = a.length > 1 ? a[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			p = DesignKit.p;
			SUB.put("Load", t("learned from 5 to 100", "aprendido de 5 a 100"));
			SUB.put("Temperature", t("learned from 32 to 99.7", "aprendido de 32 a 99,7"));
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("27-number-columns", () -> shop(1, columns(), t("5 columns to learn, from 3 tables. Takes less than a minute.", "5 colunas a aprender, de 3 tabelas. Leva menos de um minuto."), DesignKit.button(t("Back to Data", "Voltar para Dados")), DesignKit.primary(t("Learn", "Aprender"))));
			s.put("28-number-review", () -> over(reviewed()));
			s.put("29-number-ask", () -> shop(5, ask(), t("Calculated exactly from the learned model.", "Calculada exatamente a partir do modelo aprendido."), DesignKit.button(t("Copy answer", "Copiar resposta")), DesignKit.primary(t("Ask", "Perguntar"))));
			s.put("30-save-data", () -> center(save()));
			s.put("31-save-part", () -> center(part(true)));
			s.put("32-save-rows", () -> center(part(false)));
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), W, k.startsWith("30") ? 610 : k.startsWith("31") ? 520 : k.startsWith("32") ? 600 : H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	static JComponent center(JComponent d) {
		JPanel x = DesignKit.filled(new GridBagLayout(), p.canvas());
		x.add(d);
		return x;
	}

	static String low() {
		return t("up to 62.33", "até 62,33");
	}

	static String mid() {
		return t("62.33 to 71.6", "62,33 a 71,6");
	}

	static String high() {
		return t("over 71.6", "acima de 71,6");
	}

	// ---- Columns ----

	static JComponent columns() {
		String number = t("Number", "Número"), category = t("Category", "Categoria");
		Object[][] rows = { col("1", "Type", "Machine", category, "3", null), col("2", "Load", "Reading", number, "3", t("3 groups: up to 50.7, 50.7 to 65.97, over 65.97.", "3 grupos: até 50,7; 50,7 a 65,97; acima de 65,97.")),
				col("3", "Temperature", "Reading", number, "3", t("3 groups: up to 62.33, 62.33 to 71.6, over 71.6.", "3 grupos: até 62,33; 62,33 a 71,6; acima de 71,6.")), col("4", "Stopped", "Machine", category, "2", null), col("5", "Kind", "Alarm", category, "3", null) };
		JComponent tbl = table(new int[] { 48, 264, 68, 72, 58, 54 }, 46, 2, new String[] { t("Order", "Ordem"), t("Column", "Coluna"), t("Table", "Tabela"), t("Kind", "Tipo"), t("States", "Estados"), t("Missing", "Vazios"), t("Learn", "Aprender") }, rows);
		JComponent rule = DesignKit.note(t("<b>Order matters: put causes above outcomes.</b> An arc can only go from a column to one below it. The learner doesn't work out the order, so check it. Drag a row, or use Alt+Up and Alt+Down.",
				"<b>A ordem importa: causas acima, resultados abaixo.</b> Um arco só vai de uma coluna para outra abaixo dela. O aprendiz não descobre a ordem, então confira. Arraste uma linha ou use Alt+↑ e Alt+↓."), 480, false);
		JPanel left = DesignKit.panel(new BorderLayout());
		left.add(DesignKit.column(rule, g(12), tbl), BorderLayout.NORTH);
		JComponent side = card(DesignKit.section("Temperature"), g(2), DesignKit.caption(t("Reading · 2,210 rows · 32 to 99.7", "Reading · 2.210 linhas · 32 a 99,7  ")), g(12),
				draw(230, 74, g -> bars(g, 230, new Object[][] { { low(), 737 / 2210.0 }, { mid(), 743 / 2210.0 }, { high(), 730 / 2210.0 } }, 88)), g(10),
				DesignKit.strong(t("You can give the model any number", "O modelo aceita qualquer número")), g(3),
				small(t("It finds the number's group and answers for that group. The first and the last group have no end.", "Ele acha o grupo do número e responde por esse grupo. O primeiro e o último grupo não têm fim."), 192), g(12),
				DesignKit.strong(t("Treat as", "Tratar como")), g(4), DesignKit.combo(number), g(12), DesignKit.strong(t("It can depend on", "Pode depender de")), g(3), small("Type, Load", 192), g(12),
				DesignKit.note(t("<b>Leave a column out</b> if it gives the answer away, such as a value filled in after the outcome, or if it is about something sensitive.",
						"<b>Deixe uma coluna de fora</b> se ela entrega a resposta, como um valor preenchido depois do resultado, ou se trata de algo sensível."), 178, false), g(12),
				DesignKit.button(t("Learning settings…", "Configurações do aprendizado…")));
		return page(t("Columns to learn", "Colunas a aprender"), t("Choose what to learn, and put the columns in order.", "Escolha o que aprender e ponha as colunas em ordem."), beside(left, side, 292));
	}

	static Object[] col(String n, String name, String table, String kind, String states, String more) {
		JComponent c = more == null ? DesignKit.strong(name) : DesignKit.column(g(5), DesignKit.strong(name), DesignKit.caption(more + "  "));
		return new Object[] { n, c, table, kind, states, "0", tick("", true) };
	}

	// ---- Review ----

	static JComponent reviewed() {
		return shop(4, shopReview(false), t("4 arcs learned.", "4 arcos aprendidos."), DesignKit.button(t("Save as…", "Salvar como…")), DesignKit.button(t("Open in the MEBN editor", "Abrir no editor MEBN")), DesignKit.primary(t("Ask a question", "Fazer uma pergunta")));
	}

	/** The line above the buttons, which the published window has since 0.4.0. */
	static JComponent over(JComponent window) {
		JLayeredPane x = new JLayeredPane() {
			@Override
			public void doLayout() {
				for (Component c : getComponents()) {
					c.setBounds(c == window ? new Rectangle(0, 0, getWidth(), getHeight()) : new Rectangle(20, 712, 470, 34));
				}
			}
		};
		JPanel line = DesignKit.filled(new BorderLayout(), p.nodeFill());
		line.add(DesignKit.column(DesignKit.caption(t("In the MEBN editor, each number has a second node with its groups, such as", "No editor MEBN, cada número tem um segundo nó com os grupos, como")), DesignKit.caption(t("Temperature_group. It needs the MEBN plug-in 1.26.0 or later.", "Temperature_group. É preciso o plug-in MEBN 1.26.0 ou mais novo."))));
		x.add(window, Integer.valueOf(0));
		x.add(line, Integer.valueOf(1));
		return x;
	}

	// ---- Ask ----

	static JComponent ask() {
		String load = t("120 · over 65.97, instead of 46.1", "120 · acima de 65,97, em vez de 46,1");
		JComponent form = card(DesignKit.section(t("What do you want to know?", "O que você quer saber?")), g(8), DesignKit.row(8, DesignKit.fixed(DesignKit.combo("Temperature"), 150), DesignKit.body(t("of this row of Reading:", "desta linha de Reading:")), DesignKit.push()), g(8),
				DesignKit.row(8, DesignKit.body("Machine"), DesignKit.fixed(DesignKit.field("m3", ""), 110), DesignKit.body("Day"), DesignKit.fixed(DesignKit.field("d3", ""), 80), DesignKit.push()), g(4), small(t("2,210 rows. Type a part of a key to find one.", "2.210 linhas. Digite parte de uma chave para achar uma."), 290), g(10),
				DesignKit.section(t("What is known", "O que se sabe")), g(2), small(t("Taken from your tables. Untick a value to leave it out, or change it to try “what if”. For a number, the model knows only its group.", "Vem das suas tabelas. Desmarque um valor para ignorá-lo, ou mude-o para testar um “e se”. De um número, o modelo só conhece o grupo."), 290), g(8),
				table(new int[] { 144, 212 }, 29, 0, new String[] { t("Column", "Coluna"), t("Value", "Valor"), t("Use", "Usar") }, new Object[] { "Load (m3, d3)", DesignKit.text(load, Font.PLAIN, 12f, p.text()), tick("", true) }, known("Type (m3)", "Press", true), known("Stopped (m3)", "yes", true), known("Kind (a4)", "Heat", true),
						known("Temperature (m3, d1)", c("66.7") + " · " + mid(), true), known("Temperature (m3, d2)", c("54.2") + " · " + low(), true), known("Temperature (m3, d4)", c("69.5") + " · " + mid(), true)), g(8),
				info(t("120 is more than any Load the model learned from (5 to 100). It counts as over 65.97.", "120 é mais do que qualquer Load com que o modelo aprendeu (5 a 100). Conta como acima de 65,97.")), g(8),
				DesignKit.link(t("Use my tables again", "Usar minhas tabelas de novo")), g(8),
				small(t("Temperature of m3, d3 is 80.4 in your tables. It isn't used, or the answer would be given away.", "Temperature de m3, d3 é 80,4 nas suas tabelas. Não é usado, senão entregaria a resposta."), 290));
		Object[][] now = { { high(), .9953 }, { mid(), .0047 }, { low(), .0000043 } }, before = { { high(), .3237 }, { mid(), .3367 }, { low(), .3397 } };
		JComponent ans = DesignKit.wide(card(DesignKit.section(t("Temperature of m3, d3", "Temperature de m3, d3")), g(8), DesignKit.text(t("over 71.6: 99.5%", "acima de 71,6: 99,5%"), Font.BOLD, 26f, p.text()), g(14), draw(420, 76, g -> bars(g, 430, now, 100)), g(4),
				small(t("With the 7 values ticked on the left. The model learned 3 groups, so it can't say which number.", "Com os 7 valores marcados à esquerda. O modelo aprendeu 3 grupos, então não diz qual número."), 330)));
		JComponent base = DesignKit.wide(card(DesignKit.section(t("Before any of them", "Antes de qualquer um deles")), g(10), draw(420, 76, g -> bars(g, 430, before, 100)), g(4), small(t("Knowing only which rows are linked to it.", "Sabendo só quais linhas estão ligadas a ela."), 380)));
		JComponent sure = DesignKit.wide(card(DesignKit.section(t("How far to trust it", "Até onde confiar")), g(6), wrap(t("In Quality, Temperature is <b>better</b> than its frequencies.<br>This row was used for learning, so this answer <b>isn't a test</b>.",
				"Em Qualidade, Temperature é <b>melhor</b> que suas frequências.<br>Esta linha foi usada para aprender, então esta resposta <b>não é um teste</b>."), 380), g(8), DesignKit.strong(t("Cases behind it", "Casos por trás")), g(3),
				wrap(t("Temperature, when Type is Press and Load is over 65.97: 303<br>None of them has a Load over 100.", "Temperature, quando Type é Press e Load é acima de 65,97: 303<br>Nenhum deles tem Load acima de 100."), 380)));
		JPanel r = DesignKit.panel(new BorderLayout());
		r.add(DesignKit.column(ans, g(12), base, g(12), sure), BorderLayout.NORTH);
		return page(t("Ask the learned model", "Pergunte ao modelo aprendido"), t("Pick a row and a column. The answer uses only the rows linked to it.", "Escolha uma linha e uma coluna. A resposta usa só as linhas ligadas a ela."), beside(form, r, 500));
	}

	/** Information, not a warning: a circle with an i in the accent colour, and the text in the usual colour. */
	static JComponent info(String s) {
		JLabel i = new JLabel(DesignKit.icon(16, 16, g -> {
			g.setColor(p.accent());
			g.setStroke(new BasicStroke(1.5f));
			g.draw(new Ellipse2D.Double(1.5, 1.5, 13, 13));
			g.fill(new Ellipse2D.Double(7, 4, 2, 2));
			g.fill(new Rectangle2D.Double(7.2, 7, 1.7, 5));
		}));
		i.setVerticalAlignment(SwingConstants.TOP);
		return DesignKit.row(8, i, wrap(s, 300), DesignKit.push());
	}

	// ---- Save as… ----

	static JComponent save() {
		File here = new File(System.getProperty("mock.folder"));
		JFileChooser f = new JFileChooser(here);
		f.setDialogType(JFileChooser.SAVE_DIALOG);
		f.setAcceptAllFileFilterUsed(false);
		f.setFileFilter(new FileNameExtensionFilter(t("MEBN model (*.ubf)", "Modelo MEBN (*.ubf)"), "ubf"));
		f.setSelectedFile(new File(here, "factory-tables.ubf"));
		f.setControlButtonsAreShown(false);
		f.setBorder(null);
		clear(f);
		JComponent data = DesignKit.column(tick(t("Also save the data", "Salvar também os dados"), true), g(2),
				DesignKit.pad(DesignKit.column(wrap(t("factory-tables.plm gets 3,393 rows: 400 of Machine, 2,210 of Reading and 783 of Alarm, with their keys and the 5 columns you learned.",
						"factory-tables.plm recebe 3.393 linhas: 400 de Machine, 2.210 de Reading e 783 de Alarm, com as chaves e as 5 colunas que você aprendeu."), 410), g(6),
						warn(t("<b>These are your rows.</b> Look through the file before you share it.", "<b>São as suas linhas.</b> Olhe o arquivo antes de compartilhá-lo.")), g(6),
						small(t("In the MEBN editor, open the model, then the data with Load Knowledge Base.", "No editor MEBN, abra o modelo e depois os dados, com Carregar Base de Conhecimento."), 440)), 0, 24, 0, 0),
				g(12), small(t("Support and cases stay with this run. So does mapping.json, which some questions on the command line need.", "O apoio e os casos ficam nesta execução. O mapping.json também, de que algumas perguntas na linha de comando precisam."), 400));
		JPanel all = DesignKit.panel(new BorderLayout(0, 12));
		all.add(DesignKit.pref(f, 580, 260));
		all.add(data, BorderLayout.SOUTH);
		return dialog(t("Save the learned model", "Salvar o modelo aprendido"), 640, all, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Save", "Salvar")));
	}

	/** The file list on the dialog's own background. */
	static void clear(Container c) {
		for (Component x : c.getComponents()) {
			if (x instanceof JPanel) {
				((JPanel) x).setOpaque(false);
				clear((JPanel) x);
			}
		}
		((JComponent) c).setOpaque(false);
	}

	static JComponent warn(String s) {
		JLabel i = new JLabel(warnIcon());
		i.setVerticalAlignment(SwingConstants.TOP);
		return DesignKit.row(8, i, wrap(s, 330), DesignKit.push());
	}

	/** {@code first} = the first rows of a table; else rows chosen one by one, with links that the part cuts. */
	static JComponent part(boolean first) {
		JComponent rows = DesignKit.pad(DesignKit.column(
				DesignKit.row(8, DesignKit.body(t("Choose rows of", "Escolher linhas de")), DesignKit.fixed(DesignKit.combo("Reading"), 130), DesignKit.push()), g(8),
				DesignKit.row(8, radio(t("the first", "as primeiras"), false), DesignKit.fixed(DesignKit.field(t("6,500", "6.500"), ""), 70), DesignKit.body(t("rows", "linhas")), DesignKit.push()), g(6),
				DesignKit.row(8, radio(t("only these rows:", "só estas linhas:"), true), DesignKit.body("m3, d3"), DesignKit.link("✕"), DesignKit.body("  m7, d2"), DesignKit.link("✕"), DesignKit.push()), g(6),
				DesignKit.pad(DesignKit.row(8, DesignKit.body("Machine"), DesignKit.fixed(DesignKit.field("", ""), 76), DesignKit.body("Day"), DesignKit.fixed(DesignKit.field("", ""), 60), DesignKit.button(t("Add", "Acrescentar")), DesignKit.push()), 0, 26, 0, 0), g(12),
				wrap(t("<b>factory-tables.plm gets 6 rows:</b> 2 of Reading, the 2 of Machine that they point to, and the 2 of Alarm that belong to them.", "<b>factory-tables.plm recebe 6 linhas:</b>&nbsp;&nbsp;2 de Reading, as 2 de Machine para as quais elas apontam, e as 2 de Alarm que pertencem a elas."), 360), g(6),
				warn(t("<b>10 linked rows of Reading aren't in this part.</b> Answers about Type and Stopped can differ, and through them others too.", "<b>10 linhas ligadas de Reading não estão nesta parte.</b>&nbsp;&nbsp;As respostas sobre Type e Stopped podem mudar e, por meio delas, outras também.")), g(8),
				DesignKit.pad(wrap(t("With the 2 rows of Machine chosen instead, nothing is missing. The file then gets 22 rows.", "Escolhendo as 2 linhas de Machine, não falta nada. O arquivo recebe então 22 linhas."), 330), 0, 26, 0, 0), g(6),
				DesignKit.pad(DesignKit.row(0, DesignKit.button(t("Choose these 2 of Machine", "Escolher estas 2 de Machine")), DesignKit.push()), 0, 26, 0, 0)), 0, 26, 0, 0);
		JComponent chosen = !first ? rows : DesignKit.pad(DesignKit.column(
				DesignKit.row(8, DesignKit.body(t("Choose rows of", "Escolher linhas de")), DesignKit.fixed(DesignKit.combo("Machine"), 130), DesignKit.push()), g(8),
				DesignKit.row(8, radio(t("the first", "as primeiras"), true), DesignKit.fixed(DesignKit.field(t("1,100", "1.100"), ""), 70), DesignKit.body(t("rows", "linhas")), DesignKit.push()), g(6),
				DesignKit.row(8, radio(t("only these rows…", "só estas linhas…"), false), DesignKit.push()), g(10),
				wrap(t("<b>factory-tables.plm gets 9,308 rows:</b> 1,100 of Machine, and the 6,085 of Reading and 2,123 of Alarm that belong to them.", "<b>factory-tables.plm recebe 9.308 linhas:</b>&nbsp;&nbsp;1.100 de Machine, e as 6.085 de Reading e 2.123 de Alarm que pertencem a elas."), 360), g(4),
				DesignKit.body(t("✓  Answers about these rows stay the same.", "✓  As respostas sobre estas linhas continuam iguais."))), 0, 26, 0, 0);
		return dialog(t("That is a lot of data for the MEBN editor", "São muitos dados para o editor MEBN"), 560, DesignKit.column(
				wrap(t("Your tables have 33,568 rows. With more than 10,000, the MEBN editor can take many minutes to open them, or run out of memory.", "Suas tabelas têm 33.568 linhas. Com mais de 10.000, o editor MEBN pode levar muitos minutos para abri-las, ou ficar sem memória."), 385), g(14),
				radio(t("Save a part of the rows", "Salvar uma parte das linhas"), true), g(8), chosen, g(14), radio(t("Save all 33,568 rows", "Salvar as 33.568 linhas"), false)),
				DesignKit.button(t("Back", "Voltar")), DesignKit.primary(t("Save", "Salvar")));
	}
}
