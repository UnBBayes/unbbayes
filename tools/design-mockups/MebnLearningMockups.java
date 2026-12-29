import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.*;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.Theme;

/**
 * Design mockups of MEBN Learning 0.3.0 ({@code docs/design/mebn-learning-0.3.md}, #2578), on {@link DesignKit}. Never
 * shipped. They use the palette UnBBayes 4.x has today, not the colours proposed for 5.0.
 *
 * <p>The numbers are from real runs of {@code mebn-learning} on tables sampled from the repository's
 * {@code examples/mebn/VehicleIdentification} (seed 7; 60 regions, 400 objects, 400 reports, 2 time steps; the weak screens: 10 regions, 60 objects, 60 reports; the dated screen: the first 60 reports, with an added date; the screen with no gain: the first 120 reports, every column shuffled). The own-data
 * screens treat those tables as if a user had brought them. The problem screen uses a copy with 15 keys and 25 values
 * spoiled by hand. Illustrative: the running and failed screens' state, and the dates in the runs list.</p>
 *
 * <pre>
 * export JAVA_TOOL_OPTIONS="-javaagent:.../window-placement.jar -Dapple.awt.UIElement=true"
 * javac -d out -cp unbbayes.jar:lib/* DesignKit.java MebnLearningMockups.java
 * java -Dunbbayes.theme=light -cp out:unbbayes.jar:lib/* MebnLearningMockups docs/assets/design/mebn-learning-0.3/light [screen]
 * </pre>
 */
public class MebnLearningMockups {

	static final int W = 1200, H = 760, RAIL = 196;
	static CanvasPalette p;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	public static void main(String[] a) throws Exception {
		String only = a.length > 1 ? a[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			p = DesignKit.p;
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("01-start", () -> frame("MEBN Learning", start(false)));
			s.put("02-start-missing", () -> frame("MEBN Learning", start(true)));
			s.put("03-data", () -> own(0, dataPage(), t("6 tables, 2,462 rows. Nothing to fix.", "6 tabelas, 2.462 linhas. Nada a corrigir."), DesignKit.button(t("Back", "Voltar")), DesignKit.primary(t("Continue to Columns", "Continuar para Colunas"))));
			s.put("04-data-problems", () -> own(0, problemsPage(), t("3 things to check in Report.", "3 pontos a verificar em Report."), DesignKit.button(t("Back", "Voltar")), DesignKit.primary(t("Continue to Columns", "Continuar para Colunas"))));
			s.put("05-columns", () -> own(1, columnsPage(), t("7 columns to learn, from 5 tables.", "7 colunas a aprender, de 5 tabelas."), DesignKit.button(t("Back", "Voltar")), DesignKit.primary(t("Learn", "Aprender"))));
			s.put("06-learn", () -> own(2, learnPage(false), t("Testing on rows it has not seen…", "Testando em linhas que ele não viu…"), DesignKit.button(t("Cancel", "Cancelar"))));
			s.put("07-learn-failed", () -> own(2, learnPage(true), t("Stopped at Write the MTheory.", "Parou em Gravar a MTheory."), DesignKit.button(t("Back to Columns", "Voltar para Colunas")), DesignKit.primary(t("Run again", "Executar de novo"))));
			s.put("08-quality", () -> quality(false));
			s.put("09-quality-weak", () -> quality(true));
			s.put("10-review", () -> review(false));
			s.put("11-review-weak", () -> review(true));
			s.put("17-keys", () -> own(0, keysPage(), t("Object_TimeStep: 800 rows, 800 different keys.", "Object_TimeStep: 800 linhas, 800 chaves diferentes."), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Use this key", "Usar esta chave"))));
			s.put("18-quality-dates", () -> named("vehicle-tables-by-month", 2222, 3, datesPage(), t("The test months were used once.", "Os meses de teste foram usados uma vez."), DesignKit.button(t("Export report…", "Exportar relatório…")), DesignKit.primary(t("Review the model", "Revisar o modelo"))));
			s.put("19-quality-none", () -> named("vehicle-tables-shuffled", 782, 3, nonePage(), t("0 arcs learned.", "0 arcos aprendidos."), DesignKit.button(t("Export report…", "Exportar relatório…")), DesignKit.button(t("Review the model", "Revisar o modelo")), DesignKit.primary(t("Back to Columns", "Voltar para Colunas"))));
			s.put("12-query", () -> own(5, queryPage(), t("Calculated exactly from the learned model.", "Calculada exatamente a partir do modelo aprendido."), DesignKit.button(t("Copy answer", "Copiar resposta")), DesignKit.primary(t("Ask", "Perguntar"))));
			s.put("13-check-setup", () -> check(0, checkSetup(), t("Ready.", "Pronto."), DesignKit.button(t("Back", "Voltar")), DesignKit.primary(t("Draw data and learn", "Gerar dados e aprender"))));
			s.put("14-check-review", () -> check(2, reviewPage(false), t("Compared with VehicleIdentification.ubf.", "Comparado com VehicleIdentification.ubf."), DesignKit.button(t("Open in the MEBN editor", "Abrir no editor MEBN")), DesignKit.primary(t("Ask both models", "Perguntar aos dois modelos"))));
			s.put("15-check-query", () -> check(3, checkQuery(), t("Both calculated exactly, each from its own model.", "As duas calculadas exatamente, cada uma do seu modelo."), DesignKit.button(t("Copy answers", "Copiar respostas")), DesignKit.primary(t("Ask both models", "Perguntar aos dois modelos"))));
			s.put("16-check-compare", () -> check(4, comparePage(), t("One run, seed 7.", "Uma execução, semente 7."), DesignKit.button(t("Export report…", "Exportar relatório…")), DesignKit.primary(t("Learn again…", "Aprender de novo…"))));
			s.put("21-time", MebnLearningMockups::timeDialogs);
			s.put("22-many-rows", () -> shop(4, shopReview(true), t("4 arcs learned.", "4 arcos aprendidos."), DesignKit.button(t("Save as…", "Salvar como…")), DesignKit.button(t("Open in the MEBN editor", "Abrir no editor MEBN")), DesignKit.primary(t("Ask a question", "Fazer uma pergunta"))));
			s.put("23-two-parents", () -> shop(4, shopReview(false), t("4 arcs learned.", "4 arcos aprendidos."), DesignKit.button(t("Save as…", "Salvar como…")), DesignKit.button(t("Open in the MEBN editor", "Abrir no editor MEBN")), DesignKit.primary(t("Ask a question", "Fazer uma pergunta"))));
			s.put("24-add-link", () -> shop(0, addLink(), t("Alarm: 783 rows, 783 different keys.", "Alarm: 783 linhas, 783 chaves diferentes."), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.button(t("Read the tables again", "Ler as tabelas de novo"))));
			s.put("25-ask-number", () -> shop(5, shopAsk(), t("Calculated exactly from the learned model.", "Calculada exatamente a partir do modelo aprendido."), DesignKit.button(t("Copy answer", "Copiar resposta")), DesignKit.primary(t("Ask", "Perguntar"))));
			s.put("20-layout-b", () -> frame(t("MEBN Learning: vehicle-tables", "Aprendizado MEBN: vehicle-tables"), layoutB()));
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), W, k.equals("21-time") ? 372 : H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	/** The weak screens show the same tables drawn small: 10 regions, 60 objects, 60 reports. */
	static boolean weak;

	static JComponent quality(boolean w) {
		weak = w;
		JComponent x = own(3, qualityPage(), t("Your tables have no dates, so the hidden rows were picked at random.", "Suas tabelas não têm datas, então as linhas escondidas foram sorteadas."), DesignKit.button(t("Export report…", "Exportar relatório…")), DesignKit.primary(t("Review the model", "Revisar o modelo")));
		weak = false;
		return x;
	}

	static JComponent review(boolean w) {
		weak = w;
		JComponent x = own(4, reviewPage(true), w ? t("5 arcs learned. Too few regions to tell which of them help.", "5 arcos aprendidos. Poucas regiões para dizer quais ajudam.") : t("6 arcs learned.", "6 arcos aprendidos."), DesignKit.button(t("Save as…", "Salvar como…")), DesignKit.button(t("Open in the MEBN editor", "Abrir no editor MEBN")), DesignKit.primary(t("Ask a question", "Fazer uma pergunta")));
		weak = false;
		return x;
	}

	// ---- small parts that keep to today's palette ----

	/** The neutral line for rings and bars: arc(), which already has 3:1 on the canvas in both themes. */
	static Color neutral() {
		return p.arc();
	}

	static JComponent frame(String title, JComponent content) {
		JInternalFrame f = new JInternalFrame(title, true, true, true, true);
		// the shipped window gets UnBBayes' icon from MDIDesktopPane; a mockup has no desktop pane to do it
		f.setFrameIcon(DesignKit.icon(16, 16, g -> {
			g.setColor(p.accent());
			g.setStroke(new BasicStroke(1.4f));
			g.draw(new Line2D.Double(4, 4, 8, 12));
			g.draw(new Line2D.Double(12, 4, 8, 12));
			for (double[] c : new double[][] { { 4, 4 }, { 12, 4 }, { 8, 12 } }) {
				g.fill(new Ellipse2D.Double(c[0] - 2.7, c[1] - 2.7, 5.4, 5.4));
			}
		}));
		f.setContentPane(content);
		f.setVisible(true);
		JDesktopPane desk = new JDesktopPane() {
			@Override
			public void doLayout() {
				f.setBounds(0, 0, getWidth(), getHeight());
			}
		};
		desk.add(f);
		try {
			f.setSelected(true);
		} catch (java.beans.PropertyVetoException e) {
			throw new IllegalStateException(e);
		}
		return desk;
	}

	static JPanel card(JComponent... parts) {
		JPanel x = new DesignKit.Rounded(p.nodeFill(), p.nodeBorder(), 10);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.column(parts), BorderLayout.NORTH);
		return DesignKit.pad(x, 14, 16, 14, 16);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	static JLabel wrap(String html, int w) {
		return DesignKit.wrapped(html, w, DesignKit.BODY, p.text());
	}

	static JLabel small(String html, int w) {
		return DesignKit.wrapped(html, w, 12f, p.mutedText());
	}

	/** A picture that takes the space it is given. */
	static JComponent draw(int w, int h, DesignKit.Draw d) {
		JComponent x = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				d.on(g);
				g.dispose();
			}
		};
		return DesignKit.pref(x, w, h);
	}

	static JComponent grid(int cols, int gap, JComponent... parts) {
		JPanel x = DesignKit.panel(new GridLayout(0, cols, gap, gap));
		for (JComponent c : parts) {
			x.add(c);
		}
		return x;
	}

	static JComponent radio(String s, boolean on) {
		JRadioButton r = new JRadioButton(s, on);
		r.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		r.setOpaque(false);
		r.setFocusable(false);
		return r;
	}

	static JCheckBox tick(String s, boolean on) {
		JCheckBox r = new JCheckBox(s, on);
		r.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		r.setOpaque(false);
		r.setFocusable(false);
		return r;
	}

	/** A table drawn as rows of labels: widths in pixels, the last column takes the rest. A cell is a String or a component. */
	static JComponent table(int[] w, int rowH, int selected, Object[] head, Object[]... rows) {
		JPanel x = DesignKit.panel((LayoutManager) null);
		x.setLayout(new BoxLayout(x, BoxLayout.Y_AXIS));
		for (int i = -1; i < rows.length; i++) {
			Object[] r = i < 0 ? head : rows[i];
			JPanel line = new JPanel(null) {
				@Override
				public void doLayout() {
					int at = 10;
					for (int k = 0; k < getComponentCount(); k++) {
						int cw = k < w.length ? w[k] : getWidth() - at - 6;
						getComponent(k).setBounds(at, 0, cw - 6, getHeight() - 1);
						at += cw;
					}
				}
			};
			line.setBackground(i < 0 ? p.tableHeader() : i == selected ? p.selectionFill() : p.nodeFill());
			for (Object c : r) {
				line.add(c instanceof JComponent ? (JComponent) c
						: DesignKit.text((String) c, i < 0 ? Font.BOLD : Font.PLAIN, i < 0 ? 12f : DesignKit.BODY, p.text()));
			}
			int h = i < 0 ? 28 : rowH;
			line.setPreferredSize(new Dimension(100, h));
			line.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
			line.setAlignmentX(0);
			x.add(DesignKit.edge(line, 0, 0, 1, 0));
		}
		JPanel box = DesignKit.panel(new BorderLayout());
		box.add(x);
		box.setBorder(BorderFactory.createLineBorder(p.nodeBorder()));
		return DesignKit.wide(box);
	}

	// ---- the workspace ----

	static final String[][] OWN = { { "Data", "Dados" }, { "Columns", "Colunas" }, { "Learn", "Aprender" }, { "Quality", "Qualidade" }, { "Review", "Revisar" }, { "Ask", "Perguntar" } };
	static final String[][] OWN_LINE = { { "6 tables, 2,462 rows", "6 tabelas, 2.462 linhas" }, { "7 to learn", "7 a aprender" },
			{ "Arcs and probabilities", "Arcos e probabilidades" }, { "How well it predicts", "Quão bem ele prevê" },
			{ "What it learned, and why", "O que e por quê" }, { "Ask the learned model", "Pergunte ao modelo" } };
	static final String[][] CHECK = { { "Set up", "Preparar" }, { "Learn", "Aprender" }, { "Review", "Revisar" }, { "Ask", "Perguntar" }, { "Compare", "Comparar" } };
	static final String[][] CHECK_LINE = { { "Model, population, seed", "Modelo, dados, semente" }, { "Draw data, then learn", "Gerar dados e aprender" },
			{ "What came back", "O que foi recuperado" }, { "Same question to both", "Mesma pergunta aos dois" }, { "How close it got", "Quão perto chegou" } };

	/** A page of the own-data path on another set of tables. */
	static JComponent named(String src, int rows, int step, JComponent page, String status, JComponent... buttons) {
		String[][] lines = OWN_LINE.clone();
		lines[0] = new String[] { "6 tables, " + String.format(Locale.US, "%,d", rows) + " rows", "6 tabelas, " + String.format(new Locale("pt", "BR"), "%,d", rows) + " linhas" };
		return workspace(t("MEBN Learning: ", "Aprendizado MEBN: ") + src, t("Learn from your data", "Aprender dos seus dados"), src, OWN, lines, step, page, status, buttons);
	}

	static JComponent own(int step, JComponent page, String status, JComponent... buttons) {
		String[][] lines = OWN_LINE.clone();
		if (weak) {
			lines[0] = new String[] { "6 tables, 372 rows", "6 tabelas, 372 linhas" };
		}
		String src = weak ? "vehicle-tables-small" : "vehicle-tables";
		return workspace(t("MEBN Learning: ", "Aprendizado MEBN: ") + src, t("Learn from your data", "Aprender dos seus dados"), src, OWN, lines, step, page, status, buttons);
	}

	static JComponent check(int step, JComponent page, String status, JComponent... buttons) {
		return workspace(t("MEBN Learning: VehicleIdentification", "Aprendizado MEBN: VehicleIdentification"), t("Check the learner", "Testar o aprendiz"), "VehicleIdentification.ubf", CHECK, CHECK_LINE, step, page, status, buttons);
	}

	static JComponent workspace(String title, String path, String source, String[][] steps, String[][] lines, int step, JComponent page, String status, JComponent... buttons) {
		JPanel all = DesignKit.filled(new BorderLayout(), p.canvas());
		JPanel head = DesignKit.filled(new BorderLayout(), p.nodeFill());
		head.add(DesignKit.row(10, DesignKit.button(t("Start page", "Página inicial")), DesignKit.text(path, Font.BOLD, DesignKit.TITLE, p.text()),
				DesignKit.caption(source), DesignKit.push(), DesignKit.button(t("Help", "Ajuda"))));
		all.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		DesignKit.pad(head, 9, 12, 9, 12);
		all.add(rail(steps, lines, step), BorderLayout.WEST);
		JPanel body = DesignKit.panel(new BorderLayout());
		body.add(page);
		all.add(DesignKit.pad(body, 16, 18, 14, 18));
		List<JComponent> b = new ArrayList<>(List.of(DesignKit.text(status + " ", Font.PLAIN, 12.5f, p.mutedText()), DesignKit.push()));
		b.addAll(Arrays.asList(buttons));
		JPanel foot = DesignKit.filled(new BorderLayout(), p.nodeFill());
		foot.add(DesignKit.row(8, b.toArray(new JComponent[0])));
		DesignKit.edge(foot, 1, 0, 0, 0);
		all.add(DesignKit.pad(foot, 9, 14, 9, 14), BorderLayout.SOUTH);
		return frame(title, all);
	}

	static JComponent rail(String[][] steps, String[][] lines, int on) {
		JComponent x = draw(RAIL, 10, g -> {
			for (int i = 0; i < steps.length; i++) {
				int y = 14 + i * 58;
				if (i == on) {
					g.setColor(p.selectionFill());
					g.fill(new RoundRectangle2D.Double(8, y, RAIL - 17, 50, 14, 14));
				}
				if (i < steps.length - 1) {
					g.setColor(p.divider());
					g.fill(new Rectangle2D.Double(29, y + 38, 2, 32));
				}
				Shape c = new Ellipse2D.Double(18, y + 13, 24, 24);
				boolean done = i < on;
				g.setColor(done ? p.accent() : p.nodeFill());
				g.fill(c);
				g.setColor(i <= on ? p.accent() : p.mutedText());
				g.setStroke(new BasicStroke(i == on ? 2.2f : 1.4f));
				g.draw(c);
				if (done) {
					g.setColor(p.nodeFill());
					g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
					g.draw(new Line2D.Double(25, y + 25.5, 28.5, y + 29));
					g.draw(new Line2D.Double(28.5, y + 29, 35.5, y + 21));
				} else {
					g.setFont(DesignKit.font(Font.BOLD, 12f));
					String n = "" + (i + 1);
					g.drawString(n, 30 - g.getFontMetrics().stringWidth(n) / 2f, y + 29.5f);
				}
				g.setFont(DesignKit.font(i == on ? Font.BOLD : Font.PLAIN, 13.5f));
				g.setColor(i <= on ? p.text() : p.mutedText());
				g.drawString(t(steps[i][0], steps[i][1]), 52, y + 22);
				g.setFont(DesignKit.font(Font.PLAIN, 11f));
				g.setColor(p.mutedText());
				g.drawString(t(lines[i][0], lines[i][1]), 52, y + 38);
			}
		});
		JPanel r = DesignKit.filled(new BorderLayout(), p.nodeFill());
		r.add(x);
		return DesignKit.edge(r, 0, 0, 0, 1);
	}

	static JComponent page(String title, String sub, JComponent content) {
		JPanel x = DesignKit.panel(new BorderLayout(0, 12));
		x.add(DesignKit.column(DesignKit.text(title, Font.BOLD, DesignKit.TITLE, p.text()), g(3), DesignKit.text(sub, Font.PLAIN, DesignKit.BODY, p.mutedText())), BorderLayout.NORTH);
		x.add(content);
		return x;
	}

	static JComponent beside(JComponent main, JComponent side, int w) {
		JPanel x = DesignKit.panel(new BorderLayout(14, 0));
		x.add(main);
		JPanel s = DesignKit.panel(new BorderLayout());
		s.add(side);
		s.setPreferredSize(new Dimension(w, 10));
		x.add(s, BorderLayout.EAST);
		return x;
	}

	static JComponent stack(JComponent top, JComponent rest) {
		JPanel x = DesignKit.panel(new BorderLayout(0, 12));
		x.add(top, BorderLayout.NORTH);
		x.add(rest);
		return x;
	}

	// ---- 1 start ----

	static JComponent start(boolean missing) {
		JComponent own = card(DesignKit.text(t("Learn from your own data", "Aprender dos seus dados"), Font.BOLD, 20f, p.text()), g(6),
				wrap(t("Turn tables into an MTheory: which columns depend on which, and with what probabilities. Then check how well it predicts, and ask it questions.",
						"Transforme tabelas em uma MTheory: quais colunas dependem de quais, e com que probabilidades. Depois veja quão bem ela prevê e faça perguntas."), 470),
				g(10), draw(700, 142, g -> {
					g.scale(1.12, 1.12);
					tablesToModel(g);
				}), g(14),
				DesignKit.row(8, off(missing, missing ? DesignKit.button(t("Choose a folder of tables…", "Escolher uma pasta de tabelas…")) : DesignKit.primary(t("Choose a folder of tables…", "Escolher uma pasta de tabelas…"))), off(missing, DesignKit.button(t("Choose an SQLite file…", "Escolher um arquivo SQLite…"))), missing ? DesignKit.caption(t("After you install it", "Depois de instalar")) : DesignKit.link(t("Try example tables", "Usar tabelas de exemplo"))),
				g(9), small(t("CSV files, one table per file, with keys that link them. You don't need an MTheory to start.", "Arquivos CSV, uma tabela por arquivo, com chaves que as ligam. Você não precisa de uma MTheory para começar."), 480));
		JComponent check = card(DesignKit.text(t("Check the learner", "Testar o aprendiz"), Font.BOLD, 16f, p.text()), g(6),
				wrap(t("Already have an MTheory? UnBBayes draws data from it, learns it back, and shows what the learner recovers and what it misses.",
						"Já tem uma MTheory? O UnBBayes gera dados a partir dela, aprende de volta e mostra o que o aprendiz recupera e o que perde."), 255),
				g(14), DesignKit.row(8, off(missing, DesignKit.button(t("Choose an MTheory…", "Escolher uma MTheory…"))), DesignKit.caption(missing ? t("After you install it", "Depois de instalar") : "")), g(9), small(t("For testing the method, not your data.", "Para testar o método, não os seus dados."), 250));
		JPanel top = DesignKit.panel(new BorderLayout(14, 0));
		top.add(own);
		check.setPreferredSize(new Dimension(390, 10));
		top.add(check, BorderLayout.EAST);
		String[] head = { t("Recent", "Recentes"), t("Learned from", "Aprendido de"), t("Result", "Resultado"), t("When", "Quando"), "" };
		JComponent runs = DesignKit.column(table(new int[] { 210, 290, 370, 150 }, 42, -1, head,
				new Object[] { "vehicle-tables", t("Your data: 6 tables, 2,462 rows", "Seus dados: 6 tabelas, 2.462 linhas"), t("Predicts 6 of 7 columns better than frequencies", "Prevê 6 de 7 colunas melhor que as frequências"), t("Today, 11:52", "Hoje, 11:52"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { "VehicleIdentification", t("Check: 400 objects, seed 7", "Teste: 400 objetos, semente 7"), t("4 of 6 arcs recovered", "4 de 6 arcos recuperados"), t("Today, 11:40", "Hoje, 11:40"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { "VehicleIdentification", t("Check: 60 objects, seed 7", "Teste: 60 objetos, semente 7"), t("2 of 6 arcs recovered", "2 de 6 arcos recuperados"), t("Today, 11:38", "Hoje, 11:38"), DesignKit.link(t("Open", "Abrir")) }));
		JPanel mid = DesignKit.panel(new BorderLayout(0, 14));
		mid.add(top, BorderLayout.NORTH);
		JPanel r = DesignKit.panel(new BorderLayout());
		r.add(runs, BorderLayout.NORTH);
		mid.add(r);
		JPanel x = DesignKit.filled(new BorderLayout(0, 14), p.canvas());
		JComponent title = DesignKit.column(DesignKit.text(t("What do you want to learn from?", "De onde você quer aprender?"), Font.BOLD, 22f, p.text()));
		x.add(missing ? DesignKit.column(title, g(12), installCard()) : title, BorderLayout.NORTH);
		x.add(mid);
		return DesignKit.pad(x, 20, 24, 16, 24);
	}

	static JButton off(boolean off, JButton b) {
		b.setEnabled(!off);
		return b;
	}

	static JComponent installCard() {
		JPanel c = new DesignKit.Rounded(p.warningFill(), p.warning(), 10);
		c.setLayout(new BorderLayout());
		JTextField f = DesignKit.field("uv tool install https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.0/mebn_learning-0.3.0-py3-none-any.whl", "");
		f.setFont(DesignKit.mono(11f));
		c.add(DesignKit.column(DesignKit.section(t("One thing to install first", "Uma instalação antes de começar")), g(3),
				DesignKit.body(t("The learning itself runs in a small separate program, mebn-learning. UnBBayes can install it for you, from the UnBBayes release on GitHub. The program's own libraries come from PyPI.",
						"O aprendizado roda em outro programa, o mebn-learning. O UnBBayes pode instalá-lo, da versão publicada no GitHub. As bibliotecas dele vêm do PyPI.")), g(8),
				DesignKit.row(8, DesignKit.primary(t("Install", "Instalar")), DesignKit.button(t("I have it: choose the program…", "Já tenho: escolher o programa…")), DesignKit.link(t("How to install", "Como instalar"))), g(9),
				DesignKit.row(8, DesignKit.caption(t("Or in a terminal:", "Ou em um terminal:")), DesignKit.fixed(f, 774), DesignKit.button(t("Copy", "Copiar")), DesignKit.button(t("Check again", "Verificar de novo")))));
		return DesignKit.wide(DesignKit.pad(c, 11, 14, 12, 14));
	}

	static void tablesToModel(Graphics2D g) {
		String[] names = { "Region", "Object", "Report" };
		for (int i = 0; i < 3; i++) {
			double x = 4 + i * 88, y = 14 + (i % 2) * 18;
			g.setColor(p.canvas());
			g.fill(new Rectangle2D.Double(x, y, 74, 74));
			g.setColor(p.tableHeader());
			g.fill(new Rectangle2D.Double(x, y, 74, 20));
			g.setColor(p.mutedText());
			g.setStroke(new BasicStroke(1f));
			g.draw(new Rectangle2D.Double(x, y, 74, 74));
			for (int r = 1; r < 4; r++) {
				g.setColor(p.divider());
				g.draw(new Line2D.Double(x + 1, y + 20 + r * 13.5, x + 73, y + 20 + r * 13.5));
			}
			g.setColor(p.text());
			g.setFont(DesignKit.font(Font.BOLD, 11.5f));
			g.drawString(names[i], (float) x + 7, (float) y + 14);
		}
		DesignKit.arrow(g, 282, 59, 338, 59, p.accent(), new BasicStroke(2.4f));
		Rectangle2D a = new Rectangle2D.Double(360, 40, 108, 34), b = new Rectangle2D.Double(508, 6, 108, 34), c = new Rectangle2D.Double(508, 78, 108, 34);
		link(g, a, b, neutral(), new BasicStroke(1.6f));
		link(g, a, c, neutral(), new BasicStroke(1.6f));
		node(g, a, "TerrainType", null, false);
		node(g, b, "GISReport", null, false);
		node(g, c, "ObjectType", null, false);
	}

	static void link(Graphics2D g, Rectangle2D a, Rectangle2D b, Color c, Stroke s) {
		double[] u = DesignKit.leave(a, b.getCenterX(), b.getCenterY()), v = DesignKit.leave(b, a.getCenterX(), a.getCenterY());
		DesignKit.arrow(g, u[0], u[1], v[0], v[1], c, s);
	}

	/** Core's node card as it is today. */
	static void node(Graphics2D g, Rectangle2D r, String name, String sub, boolean sel) {
		RoundRectangle2D c = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 14, 14);
		g.setColor(p.nodeFill());
		g.fill(c);
		Shape clip = g.getClip();
		g.clip(c);
		g.setColor(p.badge(NodeStyle.Kind.CHANCE));
		g.fill(new Rectangle2D.Double(r.getX(), r.getY(), 4, r.getHeight()));
		g.setClip(clip);
		g.setColor(sel ? p.accent() : p.mutedText());
		g.setStroke(new BasicStroke(sel ? 2.4f : 1f));
		g.draw(c);
		g.setColor(p.text());
		g.setFont(DesignKit.font(Font.BOLD, 12.5f));
		FontMetrics m = g.getFontMetrics();
		float y = (float) (r.getCenterY() + 4.5 - (sub == null ? 0 : 7));
		g.drawString(name, (float) (r.getCenterX() + 2 - m.stringWidth(name) / 2.0), y);
		if (sub != null) {
			g.setFont(DesignKit.font(Font.PLAIN, 11f));
			g.setColor(p.mutedText());
			g.drawString(sub, (float) (r.getCenterX() + 2 - g.getFontMetrics().stringWidth(sub) / 2.0), y + 14);
		}
	}

	// ---- 2 data ----

	static JComponent source() {
		JPanel c = new DesignKit.Rounded(p.nodeFill(), p.nodeBorder(), 10);
		c.setLayout(new BorderLayout());
		c.add(DesignKit.row(10, DesignKit.strong(t("Folder", "Pasta")), DesignKit.body("vehicle-tables"), DesignKit.caption(t("6 CSV files · keys read from database.json", "6 arquivos CSV · chaves lidas de database.json")), DesignKit.push(),
				DesignKit.button(t("Edit keys…", "Editar chaves…")), DesignKit.button(t("Choose another…", "Escolher outra…"))));
		return DesignKit.pad(c, 8, 14, 8, 10);
	}

	static JComponent dataPage() {
		String[] head = { t("Table", "Tabela"), t("Rows", "Linhas"), t("Columns to learn", "Colunas a aprender"), t("Points to", "Aponta para") };
		JComponent tbl = table(new int[] { 150, 70, 200 }, 29, 2, head, new Object[] { "Region", "60", "TerrainType, Weather", "–" }, new Object[] { "Object", "400", "ObjectType", "Region" },
				new Object[] { "Report", "400", "GISReport, ImageTypeReport", "Object, Region" }, new Object[] { "Object_TimeStep", "800", "Speed", "Object, TimeStep" },
				new Object[] { "Report_TimeStep", "800", "MTI", "Report, TimeStep" }, new Object[] { "TimeStep", "2", t("none", "nenhuma"), "–" });
		JPanel map = new DesignKit.Rounded(p.nodeFill(), p.nodeBorder(), 10);
		map.setLayout(new BorderLayout());
		map.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("How the tables link", "Como as tabelas se ligam")), DesignKit.push(), DesignKit.caption(t("An arrow points from a key to the row it names", "A seta vai da chave à linha que ela nomeia"))), 10, 14, 0, 14), BorderLayout.NORTH);
		map.add(draw(600, 200, MebnLearningMockups::tableMap));
		JComponent insp = card(DesignKit.section("Report"), g(2), DesignKit.caption(t("400 rows · key: id", "400 linhas · chave: id")), g(12), DesignKit.strong("ReportedObject → Object"), g(2),
				small(t("One report for each object.", "Um relatório para cada objeto."), 192), g(9), DesignKit.strong("ReportedRegion → Region"), g(2),
				small(t("6.7 reports for each region on average, 13 at most.", "6,7 relatórios por região em média, 13 no máximo."), 192), g(14), DesignKit.strong(t("First rows", "Primeiras linhas")), g(5),
				table(new int[] { 40, 80 }, 24, -1, new String[] { "id", "GISReport", "ImageType…" }, new Object[] { "p1", "Road", "Wheeled" }, new Object[] { "p2", "Road", "Wheeled" }), g(14),
				DesignKit.note(t("<b>TimeStep links 400 rows each.</b> The learner may still find an arc across that link. Ask may not be able to use it for a row with more than about 12 linked rows whose values aren't known.",
						"<b>TimeStep liga 400 linhas cada.</b> O aprendiz ainda pode achar um arco por essa ligação. Perguntar talvez não consiga usá-lo quando mais de umas 12 linhas ligadas não têm valor conhecido."), 178, false));
		return page(t("Your tables", "Suas tabelas"), t("Check that every table is here and that the links between them are right.", "Confira se todas as tabelas estão aqui e se as ligações estão certas."), stack(source(), beside(stack(tbl, map), insp, 292)));
	}

	static void tableMap(Graphics2D g) {
		Object[][] b = { { "Region", 40, 26 }, { "Object", 250, 26 }, { "Object_TimeStep", 460, 26 }, { "Report", 120, 122 }, { "Report_TimeStep", 300, 122 }, { "TimeStep", 480, 122 } };
		Map<String, Rectangle2D> r = new HashMap<>();
		for (Object[] o : b) {
			r.put((String) o[0], new Rectangle2D.Double((Integer) o[1], (Integer) o[2], 128, 36));
		}
		for (String[] e : new String[][] { { "Object", "Region" }, { "Object_TimeStep", "Object" }, { "Object_TimeStep", "TimeStep" }, { "Report", "Object" }, { "Report", "Region" }, { "Report_TimeStep", "Report" }, { "Report_TimeStep", "TimeStep" } }) {
			link(g, r.get(e[0]), r.get(e[1]), neutral(), new BasicStroke(1.5f));
		}
		r.forEach((n, q) -> {
			boolean sel = n.equals("Report");
			g.setColor(sel ? p.selectionFill() : p.canvas());
			g.fill(q);
			g.setColor(sel ? p.accent() : p.mutedText());
			g.setStroke(new BasicStroke(sel ? 2.2f : 1f));
			g.draw(q);
			g.setColor(p.text());
			g.setFont(DesignKit.font(Font.BOLD, 12f));
			g.drawString(n, (float) (q.getCenterX() - g.getFontMetrics().stringWidth(n) / 2.0), (float) q.getCenterY() + 4);
		});
	}

	static JComponent problemsPage() {
		JComponent a = problem(t("12 reports have no region", "12 relatórios não têm região"), t("ReportedRegion is empty in 12 of 400 rows. A link needs a target in every row.", "ReportedRegion está vazia em 12 de 400 linhas. Uma ligação precisa de um destino em cada linha."),
				radio(t("Leave those 12 reports out", "Deixar esses 12 relatórios de fora"), true), radio(t("Keep them, and don't use this link at all", "Mantê-los e não usar esta ligação"), false));
		JComponent b = problem(t("3 reports name an object that isn't there", "3 relatórios nomeiam um objeto que não existe"), t("ReportedObject says o999 in 3 rows, and Object has no row o999.", "ReportedObject diz o999 em 3 linhas, e Object não tem a linha o999."),
				radio(t("Leave those 3 reports out", "Deixar esses 3 relatórios de fora"), true), radio(t("Keep them, and don't use this link at all", "Mantê-los e não usar esta ligação"), false));
		JComponent c = problem(t("25 reports have no ImageTypeReport", "25 relatórios não têm ImageTypeReport"), t("A gap can mean something, so the learner treats it as a state of its own.", "Uma lacuna pode ter significado, então o aprendiz a trata como um estado próprio."),
				radio(t("Learn “missing” as a fourth state", "Aprender “missing” como um quarto estado"), true), radio(t("Don't learn this column", "Não aprender esta coluna"), false));
		JComponent rows = DesignKit.column(a, g(12), b, g(12), c);
		JComponent insp = card(DesignKit.section(t("With these choices", "Com estas escolhas")), g(10), table(new int[] { 130, 50 }, 23, -1, new String[] { t("Table", "Tabela"), t("Kept", "Fica"), t("Left out", "Fora") },
				new Object[] { "Region", "60", "0" }, new Object[] { "Object", "400", "0" }, new Object[] { "Report", "385", "15" }, new Object[] { "Object_TimeStep", "800", "0" }, new Object[] { "Report_TimeStep", "770", "30" }), g(12),
				small(t("The 30 rows of Report_TimeStep belong to the 15 reports left out.", "As 30 linhas de Report_TimeStep são dos 15 relatórios deixados de fora."), 192), g(12),
				DesignKit.section(t("Who is left out", "Quem fica de fora")), g(5), table(new int[] { 124, 62 }, 21, -1, new String[] { "ImageTypeReport", t("Left out", "Fora"), t("Kept", "Fica") }, new Object[] { "Tracked", "47%", "41%" }, new Object[] { "Wheeled", "40%", "36%" }, new Object[] { "NonVehicle", "7%", "17%" }, new Object[] { "missing", "7%", "6%" }), g(4),
				small(t("Much like the rows kept.", "Parecidos com os que ficam."), 192), g(8),
				DesignKit.link(t("Show the 15 rows", "Mostrar as 15 linhas")), g(8), DesignKit.link(t("Read the tables again", "Ler as tabelas de novo")), g(10), small(t("Your files are never changed.", "Seus arquivos nunca são alterados."), 192));
		JPanel left = DesignKit.panel(new BorderLayout());
		left.add(rows, BorderLayout.NORTH);
		return page(t("Your tables", "Suas tabelas"), t("Three things in Report need a decision. The usual choice is already picked.", "Três pontos em Report precisam de uma decisão. A escolha usual já está marcada."), stack(source(), beside(left, insp, 292)));
	}

	static JComponent problem(String title, String text, JComponent... choices) {
		JLabel l = DesignKit.section(title);
		l.setIcon(warnIcon());
		l.setIconTextGap(8);
		List<JComponent> c = new ArrayList<>(List.of(l, g(4), DesignKit.pad(DesignKit.row(0, DesignKit.body(text)), 0, 26, 0, 0), g(6)));
		for (JComponent r : choices) {
			c.add(DesignKit.pad(DesignKit.row(0, r), 2, 22, 2, 0));
		}
		return DesignKit.wide(card(c.toArray(new JComponent[0])));
	}

	static Icon warnIcon() {
		return DesignKit.icon(18, 16, g -> {
			Path2D s = new Path2D.Double();
			s.moveTo(9, 1.5);
			s.lineTo(17, 15);
			s.lineTo(1, 15);
			s.closePath();
			g.setColor(p.warning());
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(s);
			g.draw(new Line2D.Double(9, 6, 9, 10));
			g.fill(new Ellipse2D.Double(8.1, 11.7, 1.8, 1.8));
		});
	}

	// ---- 3 columns ----

	static JComponent columnsPage() {
		String[] head = { t("Order", "Ordem"), t("Column", "Coluna"), t("Table", "Tabela"), t("Kind", "Tipo"), t("States", "Estados"), t("Missing", "Faltando"), t("Learn", "Aprender") };
		String[][] c = { { "TerrainType", "Region", "3" }, { "Weather", "Region", "2" }, { "ObjectType", "Object", "3" }, { "GISReport", "Report", "3" }, { "ImageTypeReport", "Report", "3" }, { "Speed", "Object_TimeStep", "5" }, { "MTI", "Report_TimeStep", "4" } };
		Object[][] rows = new Object[7][];
		for (int i = 0; i < 7; i++) {
			JLabel o = DesignKit.body("" + (i + 1));
			o.setIcon(DesignKit.icon(12, 14, g -> {
				g.setColor(p.mutedText());
				for (int k = 0; k < 6; k++) {
					g.fill(new Ellipse2D.Double(1 + (k % 2) * 5, 1.5 + (k / 2) * 4.5, 2.2, 2.2));
				}
			}));
			o.setIconTextGap(8);
			rows[i] = new Object[] { o, DesignKit.strong(c[i][0]), c[i][1], t("Category", "Categoria"), c[i][2], "0", tick("", true) };
		}
		JComponent tbl = table(new int[] { 62, 142, 132, 86, 68, 74 }, 36, 5, head, rows);
		JComponent rule = DesignKit.note(t("<b>Order matters: put causes above outcomes.</b> An arc can only go from a column to one below it. The learner doesn't work out the order, so check it. Drag a row, or use Alt+Up and Alt+Down.",
				"<b>A ordem importa: causas acima, resultados abaixo.</b> Um arco só vai de uma coluna para outra abaixo dela. O aprendiz não descobre a ordem, então confira. Arraste uma linha ou use Alt+↑ e Alt+↓."), 480, false);
		JComponent limits = card(DesignKit.section(t("What the learner can and can't find", "O que o aprendiz consegue e não consegue achar")), g(6),
				grid(2, 14, small(t("• At most two parents for each column<br>• Parents up to two links away", "• No máximo dois pais por coluna<br>• Pais a até duas ligações"), 230),
						small(t("• No arc from a column to itself, or to its previous time step<br>• Rows that share a parent count as separate evidence, so support can be too high", "• Nenhum arco de uma coluna para si mesma ou para o passo anterior<br>• Linhas com o mesmo pai contam como evidências separadas: o apoio pode ser alto demais"), 212)));
		JPanel left = DesignKit.panel(new BorderLayout());
		left.add(DesignKit.column(rule, g(12), tbl, g(12), DesignKit.wide(limits)), BorderLayout.NORTH);
		JComponent insp = card(DesignKit.section("Speed"), g(2), DesignKit.caption(t("Object_TimeStep · 800 values", "Object_TimeStep · 800 valores")), g(12),
				draw(230, 122, g -> bars(g, 230, new Object[][] { { "Slow", 378 / 800.0 }, { "Medium", 294 / 800.0 }, { "Stationary", 52 / 800.0 }, { "Fast", 49 / 800.0 }, { "VeryFast", 27 / 800.0 } }, 78)), g(10),
				DesignKit.strong(t("Treat as", "Tratar como")), g(4), DesignKit.combo(t("Category", "Categoria")), g(12), DesignKit.strong(t("It can depend on", "Pode depender de")), g(3),
				small("TerrainType, Weather, ObjectType, GISReport, ImageTypeReport", 192), g(12),
				DesignKit.note(t("<b>Leave a column out</b> if it gives the answer away, such as a value filled in after the outcome, or if it is about something sensitive.",
						"<b>Deixe uma coluna de fora</b> se ela entrega a resposta, como um valor preenchido depois do resultado, ou se trata de algo sensível."), 178, false), g(12),
				DesignKit.button(t("Learning settings…", "Configurações do aprendizado…")));
		return page(t("Columns to learn", "Colunas a aprender"), t("Choose what to learn, and put the columns in order.", "Escolha o que aprender e ponha as colunas em ordem."), beside(left, insp, 292));
	}

	/** How long it will take: beside Most parents in the settings, and the question before a long run. The times are made up. */
	static JComponent timeDialogs() {
		JComponent settings = dialog(t("Learning settings", "Configurações do aprendizado"), 520, DesignKit.column(
				DesignKit.section(t("Most parents for each column", "Máximo de pais por coluna")), g(6),
				radio(t("2 · takes at least 4 minutes", "2 · leva pelo menos 4 minutos"), false), g(2),
				radio(t("3 · takes at least 1 hour 20 minutes", "3 · leva pelo menos 1 hora e 20 minutos"), true),
				DesignKit.pad(DesignKit.column(small(t("3 can predict better, but makes bigger tables.", "3 pode prever melhor, mas cria tabelas maiores."), 430)), 0, 24, 0, 0), g(14),
				grid(2, 16, DesignKit.column(DesignKit.caption(t("Warn below this many cases", "Avisar abaixo deste número de casos")), g(3), DesignKit.field("20", "")), DesignKit.column(DesignKit.caption(t("Seed", "Semente")), g(3), DesignKit.field("7", "")))),
				DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK"));
		JComponent ask = dialog(t("This will take at least 1 hour 20 minutes", "Isto vai levar pelo menos 1 hora e 20 minutos"), 520, DesignKit.column(
				wrap(t("That is with 3 parents for each column. With 2, it takes at least 4 minutes.", "Isso é com 3 pais por coluna. Com 2, leva pelo menos 4 minutos."), 400), g(8),
				wrap(t("You can keep using UnBBayes while it runs, and stop it at any time.", "Você pode continuar usando o UnBBayes enquanto isso, e parar quando quiser."), 400)),
				DesignKit.button(t("Back to Columns", "Voltar para Colunas")), DesignKit.button(t("Use 2 parents", "Usar 2 pais")), DesignKit.primary(t("Learn with 3", "Aprender com 3")));
		JPanel x = DesignKit.filled(new GridBagLayout(), p.canvas());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(0, 20, 0, 20);
		c.anchor = GridBagConstraints.NORTH;
		x.add(settings, c);
		x.add(ask, c);
		return x;
	}

	static JComponent dialog(String title, int w, JComponent content, JComponent... buttons) {
		JPanel d = new DesignKit.Rounded(p.nodeFill(), p.arc(), 10);
		d.setLayout(new BorderLayout(0, 18));
		d.add(DesignKit.text(title, Font.BOLD, 16f, p.text()), BorderLayout.NORTH);
		d.add(content);
		JComponent[] row = new JComponent[buttons.length + 1];
		row[0] = DesignKit.push();
		System.arraycopy(buttons, 0, row, 1, buttons.length);
		d.add(DesignKit.row(8, row), BorderLayout.SOUTH);
		DesignKit.pad(d, 18, 22, 16, 22);
		return DesignKit.pref(d, w, d.getPreferredSize().height);
	}

	/** Name, percentage and bar on one line; the accent only for the most likely state. */
	static void bars(Graphics2D g, int w, Object[][] rows, int nameW) {
		double top = DesignKit.largest(rows), bx = nameW + 50, bw = w - bx - 2;
		for (int i = 0; i < rows.length; i++) {
			double y = i * 24, v = (Double) rows[i][1];
			g.setFont(DesignKit.font(v == top ? Font.BOLD : Font.PLAIN, 12.5f));
			g.setColor(p.text());
			g.drawString((String) rows[i][0], 0, (float) y + 15);
			String n = DesignKit.percent(v);
			g.drawString(n, (float) bx - 8 - g.getFontMetrics().stringWidth(n), (float) y + 15);
			g.setColor(p.divider());
			g.fill(new RoundRectangle2D.Double(bx, y + 6, bw, 9, 8, 8));
			g.setColor(v == top ? p.accent() : neutral());
			if (v > .0005) {
				g.fill(new RoundRectangle2D.Double(bx, y + 6, Math.max(4, bw * v), 9, 8, 8));
			}
		}
	}

	// ---- 4 learn ----

	static JComponent learnPage(boolean failed) {
		JComponent steps = card(phase(2, t("Read the tables", "Ler as tabelas"), t("6 tables, 2,462 rows, 7 columns to learn", "6 tabelas, 2.462 linhas, 7 colunas a aprender"), "0.01 s"),
				phase(2, t("Learn the arcs and the tables", "Aprender os arcos e as tabelas"), t("6 arcs found", "6 arcos encontrados"), "0.01 s"),
				phase(failed ? 3 : 2, t("Write the MTheory", "Gravar a MTheory"), failed ? t("Java was not found", "Java não foi encontrado") : "learned.ubf", failed ? "" : "1.5 s"),
				phase(failed ? 0 : 1, t("Test on rows it has not seen", "Testar em linhas que ele não viu"), failed ? t("Not run", "Não executado") : t("Round 3 of 5: learn on four fifths of the objects, predict the rest", "Rodada 3 de 5: aprende com quatro quintos dos objetos e prevê o resto"), ""));
		JComponent below;
		if (failed) {
			JPanel c = new DesignKit.Rounded(p.warningFill(), p.warning(), 10);
			c.setLayout(new BorderLayout());
			c.add(DesignKit.column(DesignKit.section(t("UnBBayes couldn't start Java to write the MTheory", "O UnBBayes não conseguiu iniciar o Java para gravar a MTheory")), g(4),
					DesignKit.body(t("What it learned is kept. Choose the Java program and run again: only this step and the next one will run.", "O que ele aprendeu foi guardado. Escolha o programa Java e execute de novo: só este passo e o próximo serão executados.")), g(10),
					DesignKit.row(8, DesignKit.button(t("Choose Java…", "Escolher o Java…")), DesignKit.button(t("Copy error", "Copiar erro")), DesignKit.button(t("Open run folder", "Abrir pasta da execução")))), BorderLayout.NORTH);
			below = DesignKit.wide(DesignKit.pad(c, 12, 16, 14, 16));
		} else {
			below = DesignKit.wide(card(DesignKit.section(t("While you wait", "Enquanto isso")), g(4),
					wrap(t("The learner hides a fifth of the objects, learns from the rest, and predicts the hidden ones. It does this five times, so every value is tested once. Quality shows the result.",
							"O aprendiz esconde um quinto dos objetos, aprende com o resto e prevê os escondidos. Faz isso cinco vezes, então cada valor é testado uma vez. Qualidade mostra o resultado."), 700)));
		}
		String log = failed ? "$ mebn-learning learn-data vehicle-tables --out run-3 --progress json\nread    6 types, 7 templates, 2462 rows\nlearn   6 arcs; theory.json, report.md\nexport  there is no 'java' at /bin/java\nfailed  step=export exit=2 reason=java-not-found"
				: "$ mebn-learning learn-data vehicle-tables --out run-2 --progress json\nread    6 types, 7 templates, 2462 rows\nlearn   6 arcs; theory.json, report.md\nexport  learned.ubf, learned.owl\ntest    split 1 of 5 done\ntest    split 2 of 5 done\ntest    split 3 of 5";
		JTextArea out = new JTextArea(log);
		out.setFont(DesignKit.mono(12f));
		out.setBackground(p.nodeFill());
		out.setForeground(p.text());
		JPanel det = DesignKit.panel(new BorderLayout(0, 6));
		JLabel dl = DesignKit.strong(t("Details", "Detalhes"));
		dl.setIcon(DesignKit.chevron());
		det.add(DesignKit.row(0, dl), BorderLayout.NORTH);
		out.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(p.nodeBorder()), BorderFactory.createEmptyBorder(10, 12, 10, 12)));
		det.add(out);
		return page(failed ? t("Learning stopped", "O aprendizado parou") : t("Learning from your tables", "Aprendendo das suas tabelas"), failed ? t("Three of four steps were reached. Nothing was lost.", "Três de quatro passos foram alcançados. Nada foi perdido.") : t("You can keep using UnBBayes while this runs.", "Você pode continuar usando o UnBBayes enquanto isso."),
				stack(DesignKit.column(DesignKit.wide(steps), g(12), below), det));
	}

	/** state: 0 waiting, 1 running, 2 done, 3 failed. */
	static JComponent phase(int state, String title, String detail, String time) {
		JLabel i = new JLabel(DesignKit.icon(24, 24, g -> {
			Shape c = new Ellipse2D.Double(2, 2, 20, 20);
			g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (state == 2) {
				g.setColor(p.accent());
				g.fill(c);
				g.setColor(p.nodeFill());
				g.draw(new Line2D.Double(7.5, 12.5, 10.7, 15.7));
				g.draw(new Line2D.Double(10.7, 15.7, 16.5, 8.7));
			} else if (state == 3) {
				g.setColor(p.warning());
				g.draw(c);
				g.draw(new Line2D.Double(8.5, 8.5, 15.5, 15.5));
				g.draw(new Line2D.Double(15.5, 8.5, 8.5, 15.5));
			} else {
				g.setColor(p.divider());
				g.draw(c);
				if (state == 1) {
					g.setColor(p.accent());
					g.setStroke(new BasicStroke(3f));
					g.draw(new Arc2D.Double(2, 2, 20, 20, 90, -200, Arc2D.OPEN));
				}
			}
		}));
		JComponent r = DesignKit.row(12, i, DesignKit.column(DesignKit.text(title, state == 1 || state == 3 ? Font.BOLD : Font.PLAIN, 13.5f, state == 0 ? p.mutedText() : p.text()),
				DesignKit.text(detail, Font.PLAIN, 12f, state == 3 ? p.warning() : p.mutedText())), DesignKit.push(), DesignKit.caption(time));
		return DesignKit.pad(r, 6, 0, 6, 0);
	}

	// ---- 5 quality ----

	/**
	 * Column, gain over the overall frequencies given everything else known about the row, its range, and the rows it was tested on.
	 * Hidden regions with all their rows, five rounds; the range is 100% - 5% / 7 columns.
	 */
	static final Object[][] LOSS = { { "TerrainType", 1.106, .995, 1.221, 60 }, { "GISReport", .624, .485, .753, 400 }, { "ObjectType", .566, .388, .717, 400 }, { "Speed", .522, .419, .621, 800 },
			{ "ImageTypeReport", .311, .167, .448, 400 }, { "MTI", .170, .119, .221, 800 }, { "Weather", 0d, 0d, 0d, 60 } };
	static final Object[][] LOSS_WEAK = { { "TerrainType", 1.264, 1.135, 1.35, 10 }, { "GISReport", .481, .044, .839, 60 }, { "Speed", .188, -.108, .502, 120 }, { "ObjectType", .122, -.488, .585, 60 },
			{ "MTI", .025, -.268, .3, 120 }, { "ImageTypeReport", -.283, -.699, .269, 60 }, { "Weather", 0d, 0d, 0d, 10 } };

	static String num(double v, int d) {
		return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%." + d + "f", v);
	}

	static String signed(double v) {
		return (v < 0 ? "−" : "") + num(Math.abs(v), 2);
	}

	/** One row of the chart: the gain as a dot on its range. Coloured only when the range is on one side and there is enough data. */
	static JComponent gain(Object[] r, boolean enough, double x0, double sc) {
		return draw(280, 30, g -> {
			double y = 17, m = (Double) r[1], a = (Double) r[2], b = (Double) r[3];
			g.setColor(p.mutedText());
			g.setStroke(new BasicStroke(1f));
			g.draw(new Line2D.Double(x0, 0, x0, 36));
			if (m == 0) {
				g.setStroke(new BasicStroke(1.8f));
				g.draw(new Ellipse2D.Double(x0 - 5, y - 5, 10, 10));
				return;
			}
			g.setColor(!enough ? p.mutedText() : a > 0 ? p.accent() : b < 0 ? p.warning() : p.mutedText());
			g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Line2D.Double(x0 + a * sc, y, x0 + b * sc, y));
			g.fill(new Ellipse2D.Double(x0 + m * sc - 5, y - 5, 10, 10));
		});
	}

	static String verdict(Object[] r, boolean enough) {
		return (Double) r[1] == 0 ? t("No better", "Não é melhor") : enough && (Double) r[2] > 0 ? t("Better", "Melhor") : enough && (Double) r[3] < 0 ? t("Worse", "Pior") : t("Not clear", "Incerto");
	}

	static String range(Object[] r) {
		return (Double) r[1] == 0 ? t("none", "nenhum") : signed((Double) r[1]) + "  (" + signed((Double) r[2]) + t(" to ", " a ") + signed((Double) r[3]) + ")";
	}

	/**
	 * Tables with a date, two reports a day: learned on January to April, tested once on May and June (120 reports, 60 days). Gain given
	 * everything else known, its 99% range, then the gain on random days. The image report's codes Tracked and Wheeled are swapped from May on: a
	 * made-up change, fixed before the run.
	 */
	static final Object[][] LATER = { { "ObjectType", .573, .242, .800, .516 }, { "GISReport", .569, .359, .753, .588 }, { "Speed", .511, .342, .647, .509 }, { "MTI", .170, .072, .261, .174 },
			{ "ImageTypeReport", -.589, -.813, -.341, .147 } };

	static JComponent datesPage() {
		JComponent strip = draw(956, 64, g -> {
			double[] w = { 4, 2 };
			String[] what = { t("Learn", "Aprender"), t("Test, once", "Testar, uma vez") }, when = { t("January to April · 240 reports on 120 days", "janeiro a abril · 240 relatórios em 120 dias"), t("May and June · 120 reports on 60 days", "maio e junho · 120 relatórios em 60 dias") };
			double x = 1, unit = 948 / 6d;
			for (int i = 0; i < 2; i++) {
				Shape b = new RoundRectangle2D.Double(x, 1, w[i] * unit, 60, 10, 10);
				g.setColor(i == 1 ? p.selectionFill() : p.nodeFill());
				g.fill(b);
				g.setColor(i == 1 ? p.accent() : p.arc());
				g.setStroke(new BasicStroke(i == 1 ? 1.8f : 1f));
				g.draw(b);
				g.setColor(p.text());
				g.setFont(DesignKit.font(Font.BOLD, 13f));
				g.drawString(what[i], (float) x + 12, 26);
				g.setColor(p.mutedText());
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.drawString(when[i], (float) x + 12, 46);
				x += w[i] * unit + 6;
			}
		});
		Object[][] rows = new Object[LATER.length][];
		for (int i = 0; i < rows.length; i++) {
			Object[] r = LATER[i];
			String word = verdict(r, true);
			rows[i] = new Object[] { DesignKit.strong((String) r[0]), (Double) r[3] < 0 ? DesignKit.text(word, Font.BOLD, DesignKit.BODY, p.warning()) : word, range(r), gain(r, true, 170, 170), DesignKit.text(num((Double) r[4], 2), Font.PLAIN, DesignKit.BODY, p.mutedText()) };
		}
		JComponent tbl = table(new int[] { 146, 132, 176, 330 }, 34, -1, new String[] { t("Column", "Coluna"), t("Later months", "Meses seguintes"), t("Gain (99% range)", "Ganho (faixa de 99%)"), t("Further right is better", "Mais à direita é melhor"), t("Random days", "Dias sorteados") }, rows);
		JComponent say = DesignKit.note(t("<b>On these months, ImageTypeReport did worse than its overall frequencies.</b> On random days it looked useful (0.15). Find out what changed after April before you use it.",
				"<b>Nestes meses, ImageTypeReport foi pior que suas frequências gerais.</b> Nos dias sorteados parecia útil (0,15). Descubra o que mudou depois de abril antes de usá-la."), 640, true);
		JComponent random = card(DesignKit.section(t("Why two tests?", "Por que dois testes?")), g(6),
				wrap(t("<b>Trust the later months.</b> Random days have similar days around them that the model has already seen, so they can look better than real use.", "<b>Confie nos meses seguintes.</b> Os dias sorteados têm por perto dias parecidos que o modelo já viu, então podem parecer melhores que o uso real."), 200));
		JComponent change = card(DesignKit.section(t("What can make this happen?", "O que pode causar isto?")), g(6),
				wrap(t("The data may have changed: a new device, a new code for the same thing, or other people filling it in.", "Os dados podem ter mudado: um aparelho novo, um código novo para a mesma coisa ou outras pessoas preenchendo."), 200));
		JComponent not = card(DesignKit.section(t("Not tested on later months", "Sem teste nos meses seguintes")), g(6),
				wrap(t("<b>TerrainType and Weather.</b> Regions have no date. We assume these values were known from the start.", "<b>TerrainType e Weather.</b> As regiões não têm data. Supomos que estes valores já eram conhecidos desde o início."), 200));
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(DesignKit.column(DesignKit.wide(strip), g(10), tbl, g(10), say, g(12), DesignKit.wide((JComponent) grid(3, 12, random, change, not)), g(12),
				small(t("The model you save is learned again on all your months, with the same choices. The scores above come from before that.", "O modelo que você salva é aprendido de novo com todos os meses, com as mesmas escolhas. As notas acima são de antes disso."), 700), g(4),
				small(t("To test one value, the model may read the other rows of the same months.", "Para testar um valor, o modelo pode ler as outras linhas dos mesmos meses."), 700)), BorderLayout.NORTH);
		return page(t("On later months, it predicts 4 of 5 columns better than their overall frequencies", "Nos meses seguintes, prevê 4 de 5 colunas melhor que as frequências gerais"),
				t("Each column given everything else that is known about the row. Learned on the first four months, tested once on the last two.", "Cada coluna, dado tudo o mais que se sabe sobre a linha. Aprendeu nos quatro primeiros meses; um só teste nos dois últimos."), x);
	}

	/** The same tables with every column shuffled: there is nothing to find, and the learner finds nothing. */
	static JComponent nonePage() {
		String[] names = { "TerrainType", "Weather", "ObjectType", "GISReport", "ImageTypeReport", "Speed", "MTI" };
		Object[][] rows = new Object[7][];
		for (int i = 0; i < 7; i++) {
			rows[i] = new Object[] { DesignKit.strong(names[i]), t("No better", "Não é melhor"), t("none", "nenhum"), gain(new Object[] { null, 0d, 0d, 0d }, false, 100, 300) };
		}
		JComponent tbl = table(new int[] { 146, 96, 166 }, 32, -1, new String[] { t("Column", "Coluna"), t("Prediction", "Previsão"), t("Gain (range)", "Ganho (faixa)"), t("Gain over the overall frequencies: further right is better", "Ganho sobre as frequências gerais: mais à direita é melhor") }, rows);
		JComponent say = DesignKit.note(t("<b>This is a result, not an error.</b> In these tables, the learner found no column that helps predict another. The model can only repeat how often each value occurs.",
				"<b>Isto é um resultado, não um erro.</b> Nestas tabelas, o aprendiz não achou nenhuma coluna que ajude a prever outra. O modelo só repete a frequência de cada valor."), 640, false);
		JComponent a = card(DesignKit.section(t("Check the order", "Confira a ordem")), g(6), wrap(t("A column can only depend on the ones above it. If an outcome is above its cause, move it down.", "Uma coluna só pode depender das que estão acima. Se um resultado está acima da causa, mova-o para baixo."), 200));
		JComponent b = card(DesignKit.section(t("Check the links", "Confira as ligações")), g(6), wrap(t("Rows in the wrong place look like chance. Look at a few linked rows in Data.", "Linhas ligadas errado parecem acaso. Veja algumas linhas ligadas em Dados."), 200));
		JComponent c = card(DesignKit.section(t("Add rows or columns", "Inclua linhas ou colunas")), g(6), wrap(t("With few rows, only strong patterns show. What drives the outcome may also not be in these tables.", "Com poucas linhas, só padrões fortes aparecem. A causa também pode não estar nestas tabelas."), 200));
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(DesignKit.column(tbl, g(10), say, g(12), DesignKit.wide((JComponent) grid(3, 12, a, b, c))), BorderLayout.NORTH);
		return page(t("It doesn't predict any column better than its overall frequencies", "Não prevê nenhuma coluna melhor que as frequências gerais"),
				t("Measured on rows it had not seen, in five rounds.", "Medido em linhas que ele não viu, em cinco rodadas."), x);
	}

	/** Edit keys…: which columns name a row, and which columns point at another table. */
	static JComponent keysPage() {
		JComponent key = table(new int[] { 170, 130, 150 }, 34, -1, new String[] { t("Part of the key", "Faz parte da chave"), t("Values", "Valores"), t("Example", "Exemplo") },
				new Object[] { tick("Object", true), t("400 different", "400 diferentes"), "o1" }, new Object[] { tick("TimeStep", true), t("2 different", "2 diferentes"), "T0" }, new Object[] { tick("Speed", false), t("5 different", "5 diferentes"), "Slow" });
		JComponent links = table(new int[] { 170, 200 }, 34, -1, new String[] { t("Column", "Coluna"), t("Points at", "Aponta para"), t("Rows that match", "Linhas que batem") },
				new Object[] { "Object", DesignKit.fixed(DesignKit.combo("Object · id"), 180), t("800 of 800", "800 de 800") }, new Object[] { "TimeStep", DesignKit.fixed(DesignKit.combo("TimeStep · id"), 180), t("800 of 800", "800 de 800") });
		JComponent main = DesignKit.column(card(DesignKit.section(t("What names one row?", "O que identifica uma linha?")), g(3), small(t("Tick every column that is needed to tell two rows apart.", "Marque todas as colunas necessárias para distinguir duas linhas."), 440), g(8), key, g(10),
				DesignKit.body(t("✓  Object and TimeStep together name all 800 rows.", "✓  Object e TimeStep juntos identificam as 800 linhas."))), g(12),
				card(DesignKit.section(t("Where do its links go?", "Para onde vão as ligações?")), g(8), links, g(10), DesignKit.row(8, DesignKit.button(t("Add a link…", "Incluir ligação…")))));
		JComponent side = card(DesignKit.section(t("Why two columns?", "Por que duas colunas?")), g(6), wrap(t("Each object appears once for each time step. <b>Object alone names only 400 of the 800 rows.</b>", "Cada objeto aparece uma vez em cada passo. <b>Object sozinho identifica só 400 das 800 linhas.</b>"), 166), g(14),
				DesignKit.section(t("Links to such a table", "Ligações para tabelas assim")), g(6), wrap(t("A link needs one column for each part of the key. For example, a flight finds its weather by airport, day and hour.", "Uma ligação precisa de uma coluna para cada parte da chave. Por exemplo, um voo acha o clima por aeroporto, dia e hora."), 166), g(14),
				small(t("Saved with this run. Your files are never changed.", "Salvo nesta execução. Seus arquivos nunca são alterados."), 150));
		return page(t("Keys of Object_TimeStep", "Chaves de Object_TimeStep"), t("Keys tell the learner which rows belong together.", "As chaves dizem ao aprendiz quais linhas pertencem juntas."), beside(main, side, 240));
	}

	static JComponent qualityPage() {
		boolean w = weak;
		Object[][] rows = new Object[7][];
		for (int i = 0; i < 7; i++) {
			Object[] r = (w ? LOSS_WEAK : LOSS)[i];
			int n = (Integer) r[4], u = w ? 10 : 60;
			rows[i] = new Object[] { DesignKit.strong((String) r[0]), verdict(r, !w), range(r), n == u ? t(u + " regions", u + " regiões") : t(n + " rows, " + u + " regions", n + " linhas, " + u + " regiões"), gain(r, !w, w ? 150 : 40, w ? 145 : 270) };
		}
		JComponent tbl = table(new int[] { 136, 92, 166, 150 }, 34, -1, new String[] { t("Column", "Coluna"), t("Prediction", "Previsão"), t("Gain (99.3% range)", "Ganho (faixa de 99,3%)"), t("Tested on", "Testado em"), t("Further right is better", "Mais à direita é melhor") }, rows);
		JComponent say = DesignKit.note(w ? t("<b>Too few separate regions for a firm answer.</b> You have 10, and it takes 30. The ranges are here to show how much is still open.",
				"<b>Poucas regiões diferentes para uma resposta firme.</b> Você tem 10, e são necessárias 30. As faixas mostram quanto ainda está em aberto.")
				: t("<b>Don't rely on this model to predict Weather.</b> It found nothing that goes with Weather, so it can only repeat how often each value occurs.",
				"<b>Não confie neste modelo para prever Weather.</b> Ele não achou nada ligado a Weather, então só repete a frequência de cada valor."), 640, true);
		JComponent pick = card(DesignKit.section(t("Would it help you pick?", "Ajudaria a escolher?")), g(6),
				DesignKit.row(6, DesignKit.fixed(DesignKit.combo("ImageTypeReport"), 210)), g(5), DesignKit.row(6, DesignKit.body("="), DesignKit.fixed(DesignKit.combo("NonVehicle"), 194)), g(8),
				wrap(w ? t("<b>Too few to tell.</b> Of the 6 reports it ranked highest, 2 were NonVehicle. Picking 6 at random finds about 1.", "<b>Poucos para dizer.</b> Dos 6 relatórios que ele pôs no topo, 2 eram NonVehicle. Escolher 6 ao acaso acha cerca de 1.")
						: t("Of the 40 reports it ranked highest, <b>33 were NonVehicle</b>. Picking 40 at random finds about 7.", "Dos 40 relatórios que ele pôs no topo, <b>33 eram NonVehicle</b>. Escolher 40 ao acaso acha uns 7."), 200));
		JComponent stable = card(DesignKit.section(t("Would it learn this again?", "Aprenderia isto de novo?")), g(6),
				wrap(w ? t("<b>Not all of it.</b> In 20 random halves of your regions, TerrainType → GISReport was found 19 times, but ObjectType → MTI only 8 and TerrainType → ImageTypeReport once.", "<b>Nem tudo.</b> Em 20 metades sorteadas das regiões, TerrainType → GISReport foi achado 19 vezes, mas ObjectType → MTI só 8 e TerrainType → ImageTypeReport uma.")
						: t("<b>5 of the 6 arcs were found in all 20 random halves of your regions.</b> TerrainType → Speed was found in 14.", "<b>5 dos 6 arcos foram achados em todas as 20 metades sorteadas das regiões.</b> TerrainType → Speed, em 14."), 200), g(4),
				w ? g(0) : wrap(t("With the column order reversed, 3 of the 6 still join the same two columns.", "Com a ordem das colunas invertida, 3 dos 6 ainda unem as mesmas colunas."), 200));
		JComponent rival = card(DesignKit.section(t("Is it better than a simple rule?", "É melhor que uma regra simples?")), g(6),
				wrap(w ? t("<b>Not clear.</b> A simpler method, which looks at one linked row at a time, does about as well. No difference is large enough to tell.", "<b>Incerto.</b> Um método mais simples, que olha uma linha ligada por vez, vai quase tão bem. Nenhuma diferença é grande o bastante.")
						: t("<b>About the same.</b> A simpler method, which looks at one linked row at a time, predicts just as well from the same parents: no column differs by more than 0.01.", "<b>Quase igual.</b> Um método mais simples, que olha uma linha ligada por vez, prevê tão bem quanto a partir dos mesmos pais: nenhuma coluna difere mais de 0,01."), 200));
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(DesignKit.column(tbl, g(10), say, g(12), DesignKit.wide((JComponent) grid(3, 12, pick, rival, stable))), BorderLayout.NORTH);
		return page(w ? t("There isn't enough data to say how well it predicts", "Não há dados suficientes para dizer quão bem ele prevê") : t("It predicts 6 of your 7 columns better than their overall frequencies", "Prevê 6 das suas 7 colunas melhor que as frequências gerais"),
				t("Each column given everything else that is known about the row, on rows it had not seen. Gain is the drop in log-loss: confident mistakes cost most.", "Cada coluna, dado tudo o mais que se sabe sobre a linha, em linhas que ele não viu. Ganho é a queda no log-loss: erros confiantes custam mais."), x);
	}

	// ---- 6 review ----

	static final Object[][] BOX = { { "Region", 14, 160, 182, 146 }, { "Object", 250, 262, 182, 96 }, { "Report", 464, 26, 182, 160 }, { "Report_TimeStep", 464, 344, 182, 96 }, { "Object_TimeStep", 190, 412, 182, 96 } };
	static final Object[][] NODE = { { "Weather", 28, 192 }, { "TerrainType", 28, 250 }, { "ObjectType", 264, 294 }, { "GISReport", 478, 58 }, { "ImageTypeReport", 478, 130 }, { "MTI", 478, 358 }, { "Speed", 204, 426 } };

	static JComponent canvas(boolean own) {
		// parent, child, support or status, label place along the arc
		Object[][] arcs = own && weak ? new Object[][] { { "TerrainType", "GISReport", "1.00 ?", .45 }, { "TerrainType", "ObjectType", "0.78 ?", .5 }, { "TerrainType", "ImageTypeReport", "0.89 ?", .55 }, { "ObjectType", "Speed", "1.00 ?", .5 }, { "ObjectType", "MTI", "0.97 ?", .5 } }
				: own ? new Object[][] { { "TerrainType", "GISReport", "1.00 ✓", .45 }, { "TerrainType", "ObjectType", "0.99 ✓", .5 }, { "TerrainType", "Speed", "1.00 ✓", .55 }, { "ObjectType", "ImageTypeReport", "1.00 ✓", .3 }, { "ObjectType", "Speed", "1.00 ✓", .5 }, { "ObjectType", "MTI", "1.00 ✓", .5 } }
				: new Object[][] { { "TerrainType", "GISReport", "", .5 }, { "TerrainType", "Speed", "", .5 }, { "ObjectType", "ImageTypeReport", "", .5 }, { "ObjectType", "Speed", "", .5 }, { "TerrainType", "ObjectType", "≈", .5 }, { "ObjectType", "MTI", "+", .5 },
						{ "Weather", "ImageTypeReport", "–", .4 }, { "Speed", "MTI", "∅", .5 }, { "Speed", "Speed", "∅", .5 } };
		return picture(BOX, NODE, arcs, own ? weak ? "ObjectType>MTI" : "TerrainType>GISReport" : null, own);
	}

	/** The second line of a node, by its name; only the pictures with numbers have some. */
	static final Map<String, String> SUB = new HashMap<>();

	/** A model: groups, nodes and arcs (parent, child, label, where the label goes). {@code chosen} is "parent>child". */
	static JComponent picture(Object[][] boxes, Object[][] nodes, Object[][] arcs, String chosen, boolean own) {
		Map<String, Rectangle2D> r = new LinkedHashMap<>();
		for (Object[] n : nodes) {
			r.put((String) n[0], new Rectangle2D.Double((Integer) n[1], (Integer) n[2], 154, 42));
		}
		return draw(680, 540, g -> {
			DesignKit.grid(g, 2000, 2000);
			for (Object[] b : boxes) {
				RoundRectangle2D f = new RoundRectangle2D.Double((Integer) b[1], (Integer) b[2], (Integer) b[3], (Integer) b[4], 16, 16);
				g.setColor(DesignKit.alpha(p.nodeFill(), 170));
				g.fill(f);
				g.setColor(p.nodeBorder());
				g.setStroke(new BasicStroke(1f));
				g.draw(f);
			}
			List<Object[]> labels = new ArrayList<>();
			for (Object[] e : arcs) {
				Rectangle2D a = r.get(e[0]), b = r.get(e[1]);
				String s = (String) e[2];
				boolean sel = (e[0] + ">" + e[1]).equals(chosen), unsure = s.endsWith("?");
				Color c = sel || s.equals("+") ? p.accent() : s.equals("–") ? p.warning() : s.equals("≈") || s.equals("∅") ? p.mutedText() : neutral();
				float w = sel || s.equals("+") ? 2.8f : 1.7f;
				Stroke st = s.equals("–") || unsure ? new BasicStroke(w, 0, 0, 10, new float[] { 7, 5 }, 0) : s.equals("∅") ? new BasicStroke(1.9f, BasicStroke.CAP_ROUND, 0, 10, new float[] { 1, 5 }, 0) : new BasicStroke(w);
				if (a == b) {
					g.setColor(c);
					g.setStroke(st);
					g.draw(new CubicCurve2D.Double(a.getX(), a.getCenterY() - 8, a.getX() - 46, a.getCenterY() - 30, a.getX() - 46, a.getCenterY() + 30, a.getX() - 7, a.getCenterY() + 10));
					DesignKit.head(g, a.getX(), a.getCenterY() + 8, -.3, c);
					labels.add(new Object[] { a.getX() - 34, a.getCenterY(), s, c });
					continue;
				}
				double[] u = DesignKit.leave(a, b.getCenterX(), b.getCenterY()), v = DesignKit.leave(b, a.getCenterX(), a.getCenterY());
				DesignKit.arrow(g, u[0], u[1], v[0], v[1], c, st);
				for (Object[] q : boxes) { // the rule: no arc crosses a group's title
					Rectangle2D title = title(q);
					if (title.intersectsLine(u[0], u[1], v[0], v[1])) {
						System.out.println("Exception: arc " + e[0] + "->" + e[1] + " crosses the title " + q[0]);
					}
				}
				if (!s.isEmpty()) {
					double k = (Double) e[3];
					labels.add(new Object[] { u[0] + (v[0] - u[0]) * k, u[1] + (v[1] - u[1]) * k, s, c });
				}
			}
			for (Object[] b : boxes) {
				g.setColor(p.mutedText());
				g.setFont(DesignKit.font(Font.BOLD, 11.5f));
				Rectangle2D q = title(b);
				g.drawString((String) b[0], (float) q.getX(), (float) q.getY() + 12);
			}
			r.forEach((n, q) -> node(g, q, n, SUB.get(n), own ? false : n.equals("ImageTypeReport")));
			for (Object[] l : labels) {
				String s = own ? (DesignKit.pt ? ((String) l[2]).replace('.', ',') : (String) l[2]) : (String) l[2];
				g.setFont(DesignKit.font(Font.BOLD, own ? 11.5f : 13f));
				double w = Math.max(20, g.getFontMetrics().stringWidth(s) + 12), x = (Double) l[0] - w / 2, y = (Double) l[1] - 10;
				Shape k = new RoundRectangle2D.Double(x, y, w, 20, 20, 20);
				g.setColor(p.nodeFill());
				g.fill(k);
				g.setColor((Color) l[3]);
				g.setStroke(new BasicStroke(1.4f));
				g.draw(k);
				g.setColor(p.text());
				g.drawString(s, (float) (x + w / 2 - g.getFontMetrics().stringWidth(s) / 2.0), (float) y + 14.5f);
			}
		});
	}

	/** Where a group's title goes: above its nodes, or below them for the two groups whose arcs arrive from above. */
	static Rectangle2D title(Object[] b) {
		return new Rectangle2D.Double((Integer) b[1] + 14, (Integer) b[2] + ((((String) b[0]).endsWith("TimeStep") || b[0].equals("Alarm")) ? 70 : 8), DesignKit.width(DesignKit.font(Font.BOLD, 11.5f), (String) b[0]), 16);
	}

	static JComponent reviewPage(boolean own) {
		JPanel c = DesignKit.panel(new BorderLayout());
		c.add(canvas(own));
		c.setBorder(BorderFactory.createLineBorder(p.nodeBorder()));
		if (own) {
			JPanel l = DesignKit.filled(new FlowLayout(FlowLayout.LEFT, 10, 6), p.nodeFill());
			l.add(DesignKit.text(t("✓ helps, beyond the column's other arcs", "✓ ajuda, além dos outros arcos da coluna"), Font.PLAIN, 12f, p.text()));
			l.add(DesignKit.text(t("?  not clear that it adds anything", "?  não está claro se acrescenta algo"), Font.PLAIN, 12f, p.text()));
			c.add(DesignKit.edge(l, 1, 0, 0, 0), BorderLayout.SOUTH);
		}
		if (!own) {
			JPanel l = DesignKit.filled(new FlowLayout(FlowLayout.LEFT, DesignKit.pt ? 5 : 8, 6), p.nodeFill());
			for (String[] k : new String[][] { { "", t("Recovered 4", "Recuperados 4") }, { "≈", t("Other path 1", "Outro caminho 1") }, { "–", t("Missed 1", "Perdidos 1") }, { "+", t("Added 1", "A mais 1") }, { "∅", t("Not learnable 2", "Fora do alcance 2") } }) {
				JLabel x = DesignKit.text(k[1], Font.PLAIN, 12f, p.text());
				x.setIcon(DesignKit.icon(38, 16, g -> {
					Color q = k[0].equals("+") ? p.accent() : k[0].equals("–") ? p.warning() : k[0].isEmpty() ? neutral() : p.mutedText();
					g.setColor(q);
					g.setStroke(k[0].equals("–") ? new BasicStroke(1.8f, 0, 0, 10, new float[] { 6, 4 }, 0) : k[0].equals("∅") ? new BasicStroke(1.9f, 1, 0, 10, new float[] { 1, 5 }, 0) : new BasicStroke(k[0].equals("+") ? 2.8f : 1.7f));
					g.draw(new Line2D.Double(0, 8, 37, 8));
					if (!k[0].isEmpty()) {
						Shape e = new Ellipse2D.Double(11, 0.5, 15, 15);
						g.setColor(p.nodeFill());
						g.fill(e);
						g.setColor(q);
						g.setStroke(new BasicStroke(1.2f));
						g.draw(e);
						g.setColor(p.text());
						g.setFont(DesignKit.font(Font.BOLD, 11f));
						g.drawString(k[0], 18.5f - g.getFontMetrics().stringWidth(k[0]) / 2f, 12f);
					}
				}));
				x.setIconTextGap(6);
				l.add(x);
			}
			c.add(DesignKit.edge(l, 1, 0, 0, 0), BorderLayout.SOUTH);
		}
		JComponent insp = own && weak ? card(DesignKit.section("ObjectType → MTI"), g(10), DesignKit.strong(t("Support in your data: 0.97", "Apoio nos seus dados: 0,97")), g(2),
				small(t("Given the column order you chose. It shows dependence, not cause.", "Dada a ordem de colunas que você escolheu. Mostra dependência, não causa."), 192), g(12),
				DesignKit.note(t("<b>Not clear that it helps on hidden rows.</b> Its own gain is 0.03 (−0.27 to 0.30), from only 10 regions. High support alone isn't enough.", "<b>Não está claro se ajuda nas linhas escondidas.</b> Seu próprio ganho é 0,03 (−0,27 a 0,30), com só 10 regiões. Só o apoio alto não basta."), 178, true), g(12),
				DesignKit.strong(t("Found in 8 of 20 random halves", "Achado em 8 de 20 metades")), g(2), small(t("Halves of your regions.", "Metades das suas regiões."), 192), g(12),
				DesignKit.strong(t("MTI for each object type", "MTI para cada tipo de objeto")), g(5),
				table(new int[] { 90, 84 }, 26, -1, new String[] { "", t("Most often", "Mais comum"), t("Cases", "Casos") }, new Object[] { "NonVehicle", "Slow", "10 ⚠" }, new Object[] { "Tracked", "Slow", "66" }, new Object[] { "Wheeled", "Medium", "44" }), g(4),
				small(t("⚠ Under 20 cases: treat with caution.", "⚠ Menos de 20 casos: use com cautela."), 192), g(12), DesignKit.row(8, DesignKit.button(t("Remove this arc", "Remover este arco"))))
				: own ? card(DesignKit.section("TerrainType → GISReport"), g(10), DesignKit.strong(t("Support in your data: 1.00", "Apoio nos seus dados: 1,00")), g(2),
				small(t("Given the column order you chose. It shows dependence, not cause.", "Dada a ordem de colunas que você escolheu. Mostra dependência, não causa."), 192), g(8),
				DesignKit.strong(t("On hidden rows: it helps", "Nas linhas escondidas: ajuda")), g(2), small(t("Its own gain is 0.62 (0.49 to 0.75). Found in 20 of 20 random halves of your regions.", "Seu próprio ganho é 0,62 (0,49 a 0,75). Achado em 20 de 20 metades sorteadas das regiões."), 192), g(10),
				DesignKit.strong(t("Two paths fit equally well", "Dois caminhos servem igualmente")), g(2), radio(t("Terrain of the reported region", "Terreno da região relatada"), true), radio(t("Terrain where the object is", "Terreno onde o objeto está"), false),
				small(t("They agree in every row, so the data can't choose. Pick the one that makes sense.", "Coincidem em todas as linhas, então os dados não decidem. Escolha o que faz sentido."), 192), g(12),
				DesignKit.strong(t("GISReport for each terrain", "GISReport para cada terreno")), g(5),
				table(new int[] { 74, 36, 40, 44 }, 26, -1, new String[] { "", "Off", "Road", "Rough", t("Cases", "Casos") }, new Object[] { "OffRoad", pc(87), pc(4), pc(9), "138" }, new Object[] { "Road", pc(8), pc(90), pc(2), "174" }, new Object[] { "VeryRough", pc(11), pc(6), pc(83), "88" }), g(12),
				DesignKit.row(8, DesignKit.button(t("Remove this arc", "Remover este arco"))), g(6), DesignKit.link(t("TerrainType gives the answer away…", "TerrainType entrega a resposta…")))
				: card(DesignKit.section("ImageTypeReport"), g(10), DesignKit.strong(t("Recovered", "Recuperado")), g(2), DesignKit.body("ObjectType"), g(10), DesignKit.strong(t("Missed", "Perdido")), g(2), DesignKit.body("Weather"), g(2),
						small(t("In the original, cloudy weather makes the image report less reliable. The learner did not find it in 400 reports.", "Na original, o tempo nublado torna o relatório de imagem menos confiável. O aprendiz não achou isso em 400 relatórios."), 192), g(12),
						DesignKit.strong(t("Probabilities", "Probabilidades")), g(2), small(t("7% away from the original on average, over 400 reports; 16% at worst.", "A 7% da original em média, em 400 relatórios; 16% no pior caso."), 192), g(14), DesignKit.button(t("Ask about it", "Perguntar sobre ele")), g(18),
						DesignKit.section(t("Can't be learned", "Não dá para aprender")), g(4), small(t("The original has 2 arcs the learner has no way to express: Speed on its own previous time step, and MTI on Speed. They are not counted as missed.", "A original tem 2 arcos que o aprendiz não consegue expressar: Speed em seu passo anterior e MTI em Speed. Eles não contam como perdidos."), 192));
		return page(own ? t("What it learned", "O que ele aprendeu") : t("It recovered 4 of the 6 arcs it can express", "Recuperou 4 dos 6 arcos que consegue expressar"),
				own ? t("Each arc shows its support in your data, from 0 to 1, and whether it helps on hidden rows.", "Cada arco mostra o apoio nos seus dados, de 0 a 1, e se ajuda nas linhas escondidas.") : t("The learned model, marked with what differs from the original.", "O modelo aprendido, com as diferenças em relação à original."), beside(c, insp, 292));
	}

	// ---- 22 to 25: many rows, two parents, a link of two columns, numbers ----

	/** Made-up tables: 400 machines, 2,210 readings with a key of two columns, 783 alarms. The numbers come from the learner. */
	static JComponent shop(int step, JComponent page, String status, JComponent... buttons) {
		String[][] lines = OWN_LINE.clone();
		lines[0] = new String[] { "3 tables, 3,393 rows", "3 tabelas, 3.393 linhas" };
		lines[1] = new String[] { "5 to learn", "5 a aprender" };
		return workspace(t("MEBN Learning: ", "Aprendizado MEBN: ") + "factory-tables", t("Learn from your data", "Aprender dos seus dados"), "factory-tables", OWN, lines, step, page, status, buttons);
	}

	static String c(String number) {
		return DesignKit.pt ? number.replace('.', ',') : number;
	}

	static JComponent shopReview(boolean many) {
		Object[][] boxes = { { "Machine", 14, 40, 182, 346 }, { "Reading", 344, 110, 182, 190 }, { "Alarm", 446, 390, 182, 96 } };
		Object[][] nodes = { { "Type", 28, 72 }, { "Stopped", 28, 330 }, { "Load", 358, 142 }, { "Temperature", 358, 244 }, { "Kind", 460, 404 } };
		Object[][] arcs = { { "Type", "Temperature", "1.00 ✓", .45 }, { "Load", "Temperature", "1.00 ✓", .45 }, { "Temperature", "Stopped", "1.00 ✓  ≥1", .5 }, { "Temperature", "Kind", "1.00 ✓", .45 } };
		JPanel c = DesignKit.panel(new BorderLayout());
		c.add(picture(boxes, nodes, arcs, many ? "Temperature>Stopped" : "Load>Temperature", true));
		c.setBorder(BorderFactory.createLineBorder(p.nodeBorder()));
		JPanel l = DesignKit.filled(new BorderLayout(), p.nodeFill());
		l.add(DesignKit.pad(DesignKit.column(DesignKit.row(12, DesignKit.text(t("✓ helps, beyond the column's other arcs", "✓ ajuda, além dos outros arcos da coluna   "), Font.PLAIN, 12f, p.text()), DesignKit.text(t("?  not clear that it adds anything", "?  não está claro se acrescenta algo   "), Font.PLAIN, 12f, p.text()), DesignKit.push()), g(4),
				DesignKit.text(t("≥1  looks at many rows, and asks whether at least one has a value     ", "≥1  olha muitas linhas e pergunta se ao menos uma tem um valor     "), Font.PLAIN, 12f, p.text())), 7, 12, 7, 12));
		c.add(DesignKit.edge(l, 1, 0, 0, 0), BorderLayout.SOUTH);
		JComponent support = DesignKit.column(DesignKit.strong(t("Support in your data: 1.00", "Apoio nos seus dados: 1,00")), g(2), small(t("Given the column order you chose. It shows dependence, not cause.", "Dada a ordem de colunas que você escolheu. Mostra dependência, não causa."), 192));
		JComponent insp = many
				? card(DesignKit.section("Temperature → Stopped"), g(10), DesignKit.strong(t("What it looks at", "O que ele olha")), g(2),
						wrap(t("Whether <b>at least one</b> Reading linked to this Machine has a Temperature <b>over 71.6</b>.", "Se <b>ao menos uma</b> linha de Reading ligada a esta Machine tem Temperature <b>acima de 71,6</b>."), 188), g(12), support, g(10),
						DesignKit.strong(t("On hidden rows: it helps", "Nas linhas escondidas: ajuda")), g(2), small(t("Its own gain is 0.14 (0.09 to 0.20). Found in 20 of 20 random halves of your machines.", "Seu próprio ganho é 0,14 (0,09 a 0,20). Achado em 20 de 20 metades sorteadas das máquinas."), 192), g(12),
						DesignKit.strong(t("Stopped, with a Temperature over 71.6 in", "Stopped, com mais de 71,6 em")), g(5),
						table(new int[] { 102, 44, 44 }, 26, -1, new String[] { "", "no", "yes", t("Cases", "Casos") }, new Object[] { t("at least one", "ao menos uma"), pc(29), pc(71), "313" }, new Object[] { t("none", "nenhuma"), pc(91), pc(9), "87" }), g(5),
						small(t("A machine with no readings counts as “none”.", "Uma máquina sem leituras conta como “nenhuma”."), 192), g(12), DesignKit.row(8, DesignKit.button(t("Remove this arc", "Remover este arco"))))
				: card(DesignKit.section("Load → Temperature"), g(10), support, g(10), DesignKit.strong(t("On hidden rows: it helps", "Nas linhas escondidas: ajuda")), g(2),
						small(t("Its own gain is 0.33 (0.29 to 0.37). Found in 20 of 20 random halves of your machines.", "Seu próprio ganho é 0,33 (0,29 a 0,37). Achado em 20 de 20 metades sorteadas das máquinas."), 192), g(14),
						DesignKit.strong(t("Temperature for each Load", "Temperature para cada Load")), g(2), small(t("Temperature also depends on Type, so choose one:", "Temperature também depende de Type, então escolha um:"), 192), g(6),
						DesignKit.row(8, DesignKit.body(t("When Type is", "Quando Type é")), DesignKit.fixed(DesignKit.combo("Press"), 110), DesignKit.push()), g(8),
						table(new int[] { 62, 45, 42, 42 }, 26, -1, new Object[] { "", small(c("≤62.33"), 60), small(c("≤71.6"), 60), small(c(">71.6"), 60), t("Cases", "Casos") }, new Object[] { c("≤ 50.7"), pc(39), pc(49), pc(13), "296" }, new Object[] { c("≤ 65.97"), pc(3), pc(44), pc(53), "321" },
								new Object[] { c("> 65.97"), pc(0), pc(8), pc(92), "303" }), g(8), DesignKit.link(t("All 9 rows…", "Todas as 9 linhas…")), g(14), DesignKit.row(8, DesignKit.button(t("Remove this arc", "Remover este arco"))));
		return page(t("What it learned", "O que ele aprendeu"), t("Each arc shows its support in your data, from 0 to 1, and whether it helps on hidden rows.", "Cada arco mostra o apoio nos seus dados, de 0 a 1, e se ajuda nas linhas escondidas."), beside(c, insp, 292));
	}

	static JComponent addLink() {
		JComponent key = table(new int[] { 170, 130, 150 }, 25, -1, new String[] { t("Part of the key", "Faz parte da chave"), t("Values", "Valores"), t("Example", "Exemplo") },
				new Object[] { tick("id", true), t("783 different", "783 diferentes"), "a1" }, new Object[] { tick("Machine", false), t("338 different", "338 diferentes"), "m1" }, new Object[] { tick("Day", false), t("8 different", "8 diferentes"), "d1" }, new Object[] { tick("Kind", false), t("3 different", "3 diferentes"), "Heat" });
		JComponent parts = table(new int[] { 210, 210 }, 34, -1, new String[] { t("Part of Reading's key", "Parte da chave de Reading"), t("Column of Alarm", "Coluna de Alarm"), t("Values found", "Valores achados") },
				new Object[] { "Machine", DesignKit.fixed(DesignKit.combo("Machine"), 190), t("338 of 338", "338 de 338") }, new Object[] { "Day", DesignKit.fixed(DesignKit.combo("Day"), 190), t("8 of 8", "8 de 8") });
		JComponent add = card(DesignKit.section(t("New link", "Nova ligação")), g(8), DesignKit.row(8, DesignKit.body(t("Each row of Alarm finds one row of", "Cada linha de Alarm acha uma linha de")), DesignKit.fixed(DesignKit.combo("Reading"), 170), DesignKit.push()), g(10), parts, g(10),
				DesignKit.body(t("✓  783 of 783 rows of Alarm find their row in Reading.", "✓  783 de 783 linhas de Alarm acham sua linha em Reading.")), g(8),
				DesignKit.note(t("The columns Machine and Day are used to find the row in Reading, so they aren't learned themselves. If one of them matters, add a copy of it to Alarm under another name, then read the tables again.",
						"As colunas Machine e Day servem para encontrar a linha em Reading, por isso elas não são aprendidas. Se uma delas importa, acrescente uma cópia dela a Alarm com outro nome e leia as tabelas de novo."), 440, false), g(10),
				DesignKit.row(8, DesignKit.primary(t("Add this link", "Incluir esta ligação")), DesignKit.button(t("Don't add", "Não incluir")), DesignKit.push()));
		JComponent main = DesignKit.column(card(DesignKit.section(t("What names one row?", "O que identifica uma linha?")), g(8), key, g(8), DesignKit.body(t("✓  id names all 783 rows.", "✓  id identifica as 783 linhas."))), g(12), add);
		JComponent side = card(DesignKit.section(t("Links of Alarm", "Ligações de Alarm")), g(6), wrap(t("None yet. Without a link, nothing in the other tables can explain an alarm.", "Nenhuma ainda. Sem ligação, nada nas outras tabelas pode explicar um alarme."), 166), g(14),
				DesignKit.section(t("Why two columns?", "Por que duas colunas?")), g(6), wrap(t("A Reading is named by Machine and Day together, so a link to it needs both.", "Uma linha de Reading é identificada por Machine e Day juntos, então a ligação precisa dos dois."), 166), g(14),
				small(t("Saved with this run. Your files are never changed.", "Salvo nesta execução. Seus arquivos nunca são alterados."), 150));
		return page(t("Keys of Alarm", "Chaves de Alarm"), t("Keys tell the learner which rows belong together.", "As chaves dizem ao aprendiz quais linhas pertencem juntas."), beside(main, side, 240));
	}

	static JComponent shopAsk() {
		String mid = t("62.33 to 71.6", "62,33 a 71,6"), low = t("up to 62.33", "até 62,33"), high = t("over 71.6", "acima de 71,6");
		JComponent form = card(DesignKit.section(t("What do you want to know?", "O que você quer saber?")), g(8), DesignKit.row(8, DesignKit.fixed(DesignKit.combo("Temperature"), 150), DesignKit.body(t("of this Reading:", "desta Reading:")), DesignKit.push()), g(8),
				DesignKit.row(8, DesignKit.body("Machine"), DesignKit.fixed(DesignKit.field("m3", ""), 110), DesignKit.body("Day"), DesignKit.fixed(DesignKit.field("d3", ""), 80), DesignKit.push()), g(4), small(t("2,210 rows. Type a part of a key to find one.", "2.210 linhas. Digite parte de uma chave para achar uma."), 290), g(14),
				DesignKit.section(t("What is known", "O que se sabe")), g(2), small(t("Taken from your tables. Untick a value to leave it out, or change it to try “what if”. For a number, the model knows only its group.", "Vem das suas tabelas. Desmarque um valor para ignorá-lo, ou mude-o para testar um “e se”. De um número, o modelo só conhece o grupo."), 290), g(8),
				table(new int[] { 166, 150 }, 30, -1, new String[] { t("Column", "Coluna"), t("Value", "Valor"), t("Use", "Usar") }, known("Load (m3, d3)", c("46.1") + " · " + t("up to 50.7", "até 50,7"), true), known("Type (m3)", "Press", true), known("Stopped (m3)", "yes", true), known("Kind (a4)", "Heat", true),
						known("Temperature (m3, d1)", c("66.7") + " · " + mid, true), known("Temperature (m3, d2)", c("54.2") + " · " + low, true), known("Temperature (m3, d4)", c("69.5") + " · " + mid, true)), g(10),
				small(t("Temperature of m3, d3 is 80.4 in your tables. It isn't used, or the answer would be given away.", "Temperature de m3, d3 é 80,4 nas suas tabelas. Não é usado, senão entregaria a resposta."), 290));
		Object[][] now = { { high, .7803 }, { mid, .1738 }, { low, .0459 } }, before = { { high, .3237 }, { mid, .3367 }, { low, .3397 } };
		JComponent ans = DesignKit.wide(card(DesignKit.section(t("Temperature of m3, d3", "Temperature de m3, d3")), g(8), DesignKit.text(t("over 71.6: 78.0%", "acima de 71,6: 78,0%"), Font.BOLD, 26f, p.text()), g(14), draw(420, 76, g -> bars(g, 430, now, 100)), g(4),
				small(t("With the 7 values ticked on the left. The model learned three groups, so it can't say which number.", "Com os 7 valores marcados à esquerda. O modelo aprendeu três grupos, então não diz qual número."), 330)));
		JComponent base = DesignKit.wide(card(DesignKit.section(t("Before any of them", "Antes de qualquer um deles")), g(10), draw(420, 76, g -> bars(g, 430, before, 100)), g(4), small(t("Knowing only which rows are linked to it.", "Sabendo só quais linhas estão ligadas a ela."), 380)));
		JComponent sure = DesignKit.wide(card(DesignKit.section(t("How far to trust it", "Até onde confiar")), g(6), wrap(t("In Quality, Temperature is <b>better</b> than its frequencies.<br>This row was used for learning, so this answer <b>isn't a test</b>.",
				"Em Qualidade, Temperature é <b>melhor</b> que suas frequências.<br>Esta linha foi usada para aprender, então esta resposta <b>não é um teste</b>."), 380), g(8), DesignKit.strong(t("Cases behind it", "Casos por trás")), g(3),
				wrap(t("Temperature, for a Press with a Load up to 50.7: 296<br>Stopped, with at least one Temperature over 71.6: 313", "Temperature, para uma Press com Load até 50,7: 296<br>Stopped, com ao menos uma Temperature acima de 71,6: 313"), 380)));
		JPanel r = DesignKit.panel(new BorderLayout());
		r.add(DesignKit.column(ans, g(12), base, g(12), sure), BorderLayout.NORTH);
		return page(t("Ask the learned model", "Pergunte ao modelo aprendido"), t("Pick a row and a column. The answer uses only the rows linked to it.", "Escolha uma linha e uma coluna. A resposta usa só as linhas ligadas a ela."), beside(form, r, 500));
	}

	static String pc(int v) {
		return v + "%";
	}

	// ---- 7 query ----

	static JComponent queryPage() {
		JComponent form = card(DesignKit.section(t("What do you want to know?", "O que você quer saber?")), g(8), DesignKit.row(8, DesignKit.fixed(DesignKit.combo("ObjectType"), 150), DesignKit.body(t("of", "de")), DesignKit.fixed(DesignKit.field("o195", ""), 110)), g(18),
				DesignKit.section(t("What is known", "O que se sabe")), g(2), small(t("Taken from your tables. Untick a value to leave it out, or change it to try “what if”.", "Vem das suas tabelas. Desmarque um valor para ignorá-lo, ou mude-o para testar um “e se”."), 290), g(8),
				table(new int[] { 184, 130 }, 32, -1, new String[] { t("Column", "Coluna"), t("Value", "Valor"), t("Use", "Usar") }, known("TerrainType (r1)", "VeryRough", true), known("Weather (r1)", "Clear", true), known("GISReport (p195)", "VeryRough", true),
						known("ImageTypeReport (p195)", "Tracked", true), known("Speed (o195, T0)", "Slow", false), known("Speed (o195, T1)", "Slow", false), known("MTI (p195, T0)", "Slow", false), known("MTI (p195, T1)", "Slow", false)), g(12),
				small(t("ObjectType of o195 is Tracked in your tables. It isn't used, or the answer would be given away.", "ObjectType de o195 é Tracked nas suas tabelas. Não é usado, senão entregaria a resposta."), 290));
		Object[][] now = { { "Tracked", .9728 }, { "Wheeled", .0185 }, { "NonVehicle", .0087 } }, before = { { "Tracked", .4788 }, { "Wheeled", .4234 }, { "NonVehicle", .0978 } };
		JComponent ans = DesignKit.wide(card(DesignKit.section(t("ObjectType of o195", "ObjectType de o195")), g(8), DesignKit.text(t("Tracked, 97.3%", "Tracked, 97,3%"), Font.BOLD, 26f, p.text()), g(14), draw(420, 76, g -> bars(g, 430, now, 90)), g(4),
				small(t("With the 4 values ticked on the left.", "Com os 4 valores marcados à esquerda."), 380)));
		JComponent base = DesignKit.wide(card(DesignKit.section(t("Before any of them", "Antes de qualquer um deles")), g(10), draw(420, 76, g -> bars(g, 430, before, 90)), g(4), small(t("Knowing only which region and report belong to o195.", "Sabendo só qual região e qual relatório são de o195."), 380)));
		JComponent sure = DesignKit.wide(card(DesignKit.section(t("How far to trust it", "Até onde confiar")), g(6), wrap(t("In Quality, ObjectType is <b>better</b> than its frequencies: gain 0.57.<br>Row o195 was used for learning, so this answer <b>isn't a test</b>.",
				"Em Qualidade, ObjectType é <b>melhor</b> que suas frequências: ganho 0,57.<br>A linha o195 foi usada para aprender, então esta resposta <b>não é um teste</b>."), 380), g(8), DesignKit.strong(t("Cases behind it", "Casos por trás")), g(3),
				wrap(t("ObjectType, when the region isn't Road: 226<br>ImageTypeReport, for a Tracked object: 200<br>GISReport, where the terrain is VeryRough: 88", "ObjectType, quando a região não é Road: 226<br>ImageTypeReport, para um objeto Tracked: 200<br>GISReport, onde o terreno é VeryRough: 88"), 380)));
		JPanel r = DesignKit.panel(new BorderLayout());
		r.add(DesignKit.column(ans, g(12), base, g(12), sure), BorderLayout.NORTH);
		return page(t("Ask the learned model", "Pergunte ao modelo aprendido"), t("Pick a row and a column. The answer uses only the rows linked to it.", "Escolha uma linha e uma coluna. A resposta usa só as linhas ligadas a ela."), beside(form, r, 500));
	}

	static Object[] known(String c, String v, boolean on) {
		return new Object[] { c, v, tick("", on) };
	}

	// ---- check the learner ----

	static JComponent checkSetup() {
		JComponent model = card(DesignKit.section(t("The model to recover", "O modelo a recuperar")), g(6), DesignKit.row(10, DesignKit.strong("VehicleIdentification.ubf"), DesignKit.push(), DesignKit.button(t("Change…", "Trocar…"))), g(4),
				DesignKit.body(t("7 attributes to learn, 8 arcs between them.", "7 atributos a aprender, 8 arcos entre eles.")), g(2), DesignKit.body(t("The learner can express 6 of the 8 arcs.", "O aprendiz consegue expressar 6 dos 8 arcos.")), g(8), DesignKit.link(t("Which 2 can't it express, and why?", "Quais 2 não consegue, e por quê?")));
		JComponent pop = card(DesignKit.section(t("How much data to draw", "Quantos dados gerar")), g(8), table(new int[] { 170, 100 }, 32, -1, new String[] { t("Things", "Coisas"), t("How many", "Quantas"), t("Rows it gives", "Linhas geradas") }, new Object[] { "Region", "60", "60" }, new Object[] { "Object", "400", "400 + 800" }, new Object[] { "Report", "400", "400 + 800" }, new Object[] { "TimeStep", "2", "2" }), g(10),
				DesignKit.row(8, DesignKit.button(t("Choose a population file…", "Escolher um arquivo de população…"))), g(8), small(t("From p400.json. More things take longer and recover more.", "De p400.json. Mais coisas demoram mais e recuperam mais."), 300));
		JSpinner seed = new JSpinner(new SpinnerNumberModel(7, 0, 9999, 1));
		seed.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		JComponent run = card(DesignKit.section(t("Seed", "Semente")), g(6), DesignKit.row(8, DesignKit.fixed(seed, 90), DesignKit.button(t("New seed", "Nova semente"))), g(6), small(t("The same seed gives the same data and the same result.", "A mesma semente dá os mesmos dados e o mesmo resultado."), 300), g(14),
				DesignKit.section(t("Keep the run in", "Guardar a execução em")), g(4), DesignKit.body("UnBBayes/MEBN runs/VehicleIdentification/run-3"), g(6), DesignKit.row(0, DesignKit.button(t("Change…", "Trocar…"))));
		JComponent expect = card(DesignKit.section(t("What more data buys", "O que mais dados trazem")), g(6), wrap(t("On this model, with seed 7:", "Neste modelo, com semente 7:"), 300), g(8), table(new int[] { 110, 130 }, 32, -1, new String[] { t("Objects", "Objetos"), t("Arcs recovered", "Arcos recuperados"), t("Probabilities", "Probabilidades") },
				new Object[] { "60", t("2 of 6", "2 de 6"), t("13% away", "a 13%") }, new Object[] { "400", t("4 of 6", "4 de 6"), t("4% away", "a 4%") }), g(6), small(t("From your earlier runs.", "Das suas execuções anteriores."), 300));
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(grid(2, 14, DesignKit.column(DesignKit.wide(model), g(14), DesignKit.wide(pop)), DesignKit.column(DesignKit.wide(run), g(14), DesignKit.wide(expect))), BorderLayout.NORTH);
		return page(t("Check the learner on a model you know", "Testar o aprendiz em um modelo conhecido"), t("UnBBayes draws data from the model, hides the model, and learns from the data.", "O UnBBayes gera dados do modelo, esconde o modelo e aprende com os dados."), x);
	}

	/** Question, original and learned answers in the order NonVehicle/Tracked/Wheeled (or the terrain's), and their distance. */
	static JComponent checkQuery() {
		String[] q = { "ObjectType (o195)", "GISReport (p195)", "ImageTypeReport (p195)", "TerrainType (r1)", "Weather (r1)" };
		String[] d = { "3%", "1%", "2%", "4%", "5%" };
		Object[][] rows = new Object[5][];
		for (int i = 0; i < 5; i++) {
			rows[i] = new Object[] { q[i], DesignKit.pt ? d[i] : d[i] };
		}
		JComponent list = card(DesignKit.section(t("Questions", "Perguntas")), g(8), table(new int[] { 178 }, 34, 0, new String[] { t("Column", "Coluna"), t("Apart", "Diferença") }, rows), g(12), DesignKit.row(0, DesignKit.button(t("New question…", "Nova pergunta…"))));
		JComponent one = DesignKit.wide(card(DesignKit.section("ObjectType (o195)"), g(2), DesignKit.caption(t("Nothing observed: only which region and report belong to it.", "Nada observado: só qual região e relatório são dele.")), g(12),
				draw(540, 150, g -> pairs(g, 520, new Object[][] { { "NonVehicle", .100, .098 }, { "Tracked", .450, .479 }, { "Wheeled", .450, .423 } })), g(4), small(t("The answers are 3% apart.", "As respostas diferem em 3%."), 420)));
		JComponent two = DesignKit.wide(card(DesignKit.section(t("The same question, with evidence", "A mesma pergunta, com evidências")), g(2), DesignKit.caption("TerrainType (r1) = VeryRough · GISReport (p195) = VeryRough · ImageTypeReport (p195) = Tracked"), g(12),
				draw(540, 150, g -> pairs(g, 520, new Object[][] { { "NonVehicle", .0076, .0087 }, { "Tracked", .9771, .9728 }, { "Wheeled", .0153, .0185 } })), g(4), small(t("The answers are less than 1% apart.", "As respostas diferem em menos de 1%."), 420)));
		JPanel r = DesignKit.panel(new BorderLayout());
		r.add(DesignKit.column(one, g(12), two), BorderLayout.NORTH);
		return page(t("Ask both models the same question", "Faça a mesma pergunta aos dois modelos"), t("Close answers matter more than identical arcs.", "Respostas próximas importam mais que arcos idênticos."), beside(list, r, 610));
	}

	static void pairs(Graphics2D g, int w, Object[][] rows) {
		for (int i = 0; i < rows.length; i++) {
			double y = i * 50;
			g.setFont(DesignKit.font(Font.BOLD, 12.5f));
			g.setColor(p.text());
			g.drawString((String) rows[i][0], 0, (float) y + 25);
			for (int k = 0; k < 2; k++) {
				double v = (Double) rows[i][k + 1], by = y + 4 + k * 19;
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.setColor(p.text());
				g.drawString(k == 0 ? "Original" : t("Learned", "Aprendido"), 96, (float) by + 10);
				String n = DesignKit.percent(v);
				g.drawString(n, 212 - g.getFontMetrics().stringWidth(n), (float) by + 10);
				g.setColor(p.divider());
				g.fill(new RoundRectangle2D.Double(222, by, w - 222, 11, 8, 8));
				g.setColor(k == 0 ? neutral() : p.accent());
				g.fill(new RoundRectangle2D.Double(222, by, Math.max(4, (w - 222) * v), 11, 8, 8));
			}
		}
	}

	static JComponent tile(String title, String value, String text) {
		return card(DesignKit.text(title, Font.PLAIN, 12.5f, p.mutedText()), g(3), DesignKit.text(value, Font.BOLD, 24f, p.text()), g(3), small(text, 148));
	}

	static JComponent comparePage() {
		JComponent tiles = grid(4, 12, tile(t("Arcs recovered", "Arcos recuperados"), t("4 of 6", "4 de 6"), t("With the same parent and the same path", "Com o mesmo pai e o mesmo caminho")), tile(t("Probabilities", "Probabilidades"), t("4% away", "a 4%"), t("Average over 5 attributes; 7% for the worst", "Média de 5 atributos; 7% no pior")),
				tile(t("Answers", "Respostas"), t("3% apart", "3% de diferença"), t("Average over 5 questions; 5% for the worst", "Média de 5 perguntas; 5% na pior")), tile(t("Work to fix by hand", "Trabalho para corrigir"), t("3 changes", "3 mudanças"), t("Building all 6 arcs yourself would take 6", "Criar os 6 arcos você mesmo exigiria 6")));
		JComponent arcs = table(new int[] { 260, 170 }, 26, -1, new String[] { t("Arc", "Arco"), t("Result", "Resultado"), t("What it means", "O que significa") },
				new Object[] { "TerrainType → GISReport", t("Recovered", "Recuperado"), t("Same parent, same path", "Mesmo pai, mesmo caminho") }, new Object[] { "ObjectType → ImageTypeReport", t("Recovered", "Recuperado"), t("Same parent, same path", "Mesmo pai, mesmo caminho") }, new Object[] { "ObjectType → Speed", t("Recovered", "Recuperado"), t("Same parent, same path", "Mesmo pai, mesmo caminho") }, new Object[] { "TerrainType → Speed", t("Recovered", "Recuperado"), t("Same parent, same path", "Mesmo pai, mesmo caminho") },
				new Object[] { "TerrainType → ObjectType", t("≈ By another path", "≈ Por outro caminho"), t("Found through the object's report, not its location", "Achado pelo relatório do objeto, não pela localização") }, new Object[] { "Weather → ImageTypeReport", t("– Missed", "– Perdido"), t("Not found in 400 reports", "Não achado em 400 relatórios") }, new Object[] { "ObjectType → MTI", t("+ Added", "+ Adicionado"), t("In the original, MTI depends on Speed instead", "Na original, MTI depende de Speed") });
		JComponent tv = table(new int[] { 170, 80 }, 26, -1, new String[] { t("Probabilities of", "Probabilidades de"), t("Away", "Distância"), "" }, near("ImageTypeReport", .0719), near("Weather", .0533), near("TerrainType", .0355), near("GISReport", .0310), near("ObjectType", .0101));
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(DesignKit.column(DesignKit.wide(tiles), g(10), arcs, g(10), tv, g(6), small(t("Speed and MTI aren't in this list: the comparison skips columns that belong to two things, here an object or a report and a time step.", "Speed e MTI não estão na lista: a comparação pula colunas que pertencem a duas coisas, aqui um objeto ou relatório e um passo de tempo."), 700)), BorderLayout.NORTH);
		return page(t("4 of 6 arcs recovered, 3 differences", "4 de 6 arcos recuperados, 3 diferenças"), t("Against the original: 1 arc by another path, 1 missed, 1 added.", "Em relação à original: 1 arco por outro caminho, 1 perdido, 1 adicionado."), x);
	}

	static Object[] near(String n, double v) {
		return new Object[] { n, DesignKit.percent(v), draw(300, 28, g -> {
			g.setColor(neutral());
			g.fill(new RoundRectangle2D.Double(0, 9, v * 4000, 9, 8, 8));
		}) };
	}

	// ---- the other layout ----

	static JComponent layoutB() {
		JPanel all = DesignKit.filled(new BorderLayout(), p.canvas());
		JPanel head = DesignKit.filled(new BorderLayout(), p.nodeFill());
		head.add(DesignKit.row(8, DesignKit.body(t("Learn from", "Aprender de")), DesignKit.segments(0, t("My data", "Meus dados"), t("An MTheory", "Uma MTheory")), DesignKit.body("vehicle-tables"), DesignKit.push(), DesignKit.button(t("Save as…", "Salvar como…")), DesignKit.button(t("Open in the MEBN editor", "Abrir no editor MEBN")), DesignKit.primary(t("Learn again", "Aprender de novo"))));
		all.add(DesignKit.pad(DesignKit.edge(head, 0, 0, 1, 0), 8, 12, 8, 12), BorderLayout.NORTH);
		List<JComponent> l = new ArrayList<>(List.of(DesignKit.section(t("Tables and columns", "Tabelas e colunas")), g(3), small(t("Causes above outcomes", "Causas acima dos resultados"), 150), g(8)));
		for (String[] n : new String[][] { { "Region", "60" }, { null, "TerrainType" }, { null, "Weather" }, { "Object", "400" }, { null, "ObjectType" }, { "Report", "400" }, { null, "GISReport" }, { null, "ImageTypeReport" }, { "Object_TimeStep", "800" }, { null, "Speed" }, { "Report_TimeStep", "800" }, { null, "MTI" } }) {
			l.add(n[0] != null ? DesignKit.item(0, null, n[0], n[1], false) : DesignKit.pad(DesignKit.row(0, tick(n[1], true)), 2, 14, 2, 0));
		}
		l.add(g(10));
		l.add(DesignKit.button(t("Choose tables…", "Escolher tabelas…")));
		JPanel left = DesignKit.filled(new BorderLayout(), p.nodeFill());
		left.add(DesignKit.pad(DesignKit.all(l), 12, 12, 12, 10), BorderLayout.NORTH);
		left.setPreferredSize(new Dimension(206, 10));
		all.add(DesignKit.edge(left, 0, 0, 0, 1), BorderLayout.WEST);
		all.add(canvas(true));
		JComponent q = draw(250, 200, g -> {
			for (int i = 0; i < 7; i++) {
				double y = i * 28, v = (Double) LOSS[i][1];
				g.setFont(DesignKit.font(Font.PLAIN, 12.5f));
				g.setColor(p.text());
				g.drawString((String) LOSS[i][0], 0, (float) y + 15);
				if (v == 0) {
					g.setColor(p.mutedText());
					g.drawString(t("no better", "não é melhor"), 116, (float) y + 15);
				} else {
					g.setColor(neutral());
					g.fill(new RoundRectangle2D.Double(116, y + 6, v * 110, 9, 8, 8));
				}
			}
		});
		JPanel right = DesignKit.filled(new BorderLayout(), p.nodeFill());
		right.add(DesignKit.tabs(0, t("Quality", "Qualidade"), t("Arc", "Arco"), t("Ask", "Pergunta")), BorderLayout.NORTH);
		JPanel rb = DesignKit.panel(new BorderLayout());
		rb.add(DesignKit.column(wrap(t("<b>Predicts 6 of 7 columns better</b> than their overall frequencies, on rows it had not seen.", "<b>Prevê 6 de 7 colunas melhor</b> que as frequências gerais, em linhas que não viu."), 185), g(14), q, g(8), small(t("Longer is better.", "Mais longo é melhor."), 190), g(14),
				wrap(t("<b>5 of the 6 arcs</b> were found in all 20 random halves of your regions.", "<b>5 dos 6 arcos</b> foram achados em todas as 20 metades sorteadas das regiões."), 185)), BorderLayout.NORTH);
		right.add(DesignKit.pad(rb, 14, 14, 10, 12));
		right.setPreferredSize(new Dimension(282, 10));
		all.add(DesignKit.edge(right, 0, 1, 0, 0), BorderLayout.EAST);
		all.add(DesignKit.status(t("Learned from 2,462 rows.", "Aprendido de 2.462 linhas."), null), BorderLayout.SOUTH);
		return all;
	}
}
