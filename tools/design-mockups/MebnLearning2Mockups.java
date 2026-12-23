import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.Theme;

/**
 * Design mockups of the MEBN Learning 2.0 workspace ({@code docs/design/mebn-learning-2.md}, #2578). Never shipped:
 * a static picture generator, like {@code tools/docs-screenshots}, that builds each screen from real Swing
 * components on core's FlatLaf theme and {@link CanvasPalette}, then paints it with {@code printAll} (no screen
 * capture). The data are those of a real run of {@code mebn-learning e2e} on the repository's
 * {@code examples/mebn/VehicleIdentification} with seed 1 (its report.json, mapping.json and cost.json). Illustrative,
 * not from that run: the failed export, the moment shown while learning, and the runs list's other rows and times.
 *
 * <p>Run (the window-placement agent keeps any window off the main screen; none is shown anyway):
 * <pre>
 * export JAVA_TOOL_OPTIONS="-javaagent:.../window-placement.jar -Dapple.awt.UIElement=true"
 * javac -d out -cp unbbayes.jar:lib/* MebnLearning2Mockups.java
 * java -Dunbbayes.theme=light -Duser.language=en -cp out:unbbayes.jar:lib/* MebnLearning2Mockups docs/assets/design/mebn-learning-2/light
 * java -Dunbbayes.theme=dark -cp out:unbbayes.jar:lib/* MebnLearning2Mockups - contrast
 * </pre>
 */
public class MebnLearning2Mockups {

	/** Pixel density of the pictures, as tools/docs-screenshots. */
	static final double SCALE = 2;
	/** Size of the UnBBayes desktop the workspace sits in. */
	static final int W = 1280, H = 800;
	static boolean pt;
	static CanvasPalette p;

	/** @return the English or the Portuguese text, by -Duser.language */
	static String t(String en, String ptText) {
		return pt ? ptText : en;
	}

	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		pt = "pt".equals(Locale.getDefault().getLanguage());
		String only = args.length > 1 ? args[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			p = CanvasPalette.current();
			if ("contrast".equals(only)) {
				contrast();
				return;
			}
			Map<String, JComponent> screens = new LinkedHashMap<>();
			screens.put("01-setup", workspace(Step.SETUP, setupPage(false), setupActions(true), t("Ready to learn.", "Pronto para aprender."), true));
			screens.put("02-setup-missing", workspace(Step.SETUP, setupPage(true), setupActions(false),
					t("Install mebn-learning to learn.", "Instale o mebn-learning para aprender."), false));
			screens.put("03-learn", workspace(Step.LEARN, learnPage(false), runActions(false), t("Learning… 9.7 s", "Aprendendo… 9,7 s"), true));
			screens.put("04-learn-failed", workspace(Step.LEARN, learnPage(true), runActions(true),
					t("The run stopped at Export.", "A execução parou em Exportar."), true));
			screens.put("05-review", workspace(Step.REVIEW, reviewPage(), reviewActions(), t("Learned in 15 s. 1 of 6 arcs recovered.", "Aprendido em 15 s. 1 de 6 arcos recuperados."), true));
			screens.put("06-query", workspace(Step.QUERY, queryPage(), queryActions(), t("Asked both models in 2.5 s.", "Perguntado aos dois modelos em 2,5 s."), true));
			screens.put("07-compare", workspace(Step.COMPARE, comparePage(), compareActions(), t("Comparison of run 3.", "Comparação da execução 3."), true));
			screens.put("08-report", workspace(Step.COMPARE, reportPage(), reportActions(), t("Report of run 3.", "Relatório da execução 3."), true));
			screens.put("09-runs", runsWindow());
			for (Map.Entry<String, JComponent> e : screens.entrySet()) {
				if (only != null && !e.getKey().contains(only)) {
					continue;
				}
				paint(e.getValue(), new File(out, e.getKey() + ".png"));
			}
		});
		System.exit(0);
	}

	/** Prints the WCAG contrast of every text and line role pair the screens use: text needs 4.5, lines 3.0. */
	static void contrast() {
		Object[][] pairs = { { "text on card", p.text(), p.nodeFill(), 4.5 }, { "muted on card", p.mutedText(), p.nodeFill(), 4.5 },
				{ "text on canvas", p.text(), p.canvas(), 4.5 }, { "muted on canvas", p.mutedText(), p.canvas(), 4.5 },
				{ "text on warning card", p.text(), p.warningFill(), 4.5 }, { "accent on card (links)", p.accent(), p.nodeFill(), 4.5 },
				{ "warning on card (status)", p.warning(), p.nodeFill(), 4.5 }, { "arc on canvas", p.arc(), p.canvas(), 3.0 },
				{ "added on canvas", p.accent(), p.canvas(), 3.0 }, { "missing on canvas", p.warning(), p.canvas(), 3.0 },
				{ "node border on canvas", p.nodeBorder(), p.canvas(), 3.0 }, { "node badge on canvas", p.badge(NodeStyle.Kind.CHANCE), p.canvas(), 3.0 } };
		for (Object[] q : pairs) {
			double c = CanvasPalette.contrast((Color) q[1], (Color) q[2]);
			System.out.printf(Locale.US, "%-26s %5.2f  needs %.1f  %s%n", q[0], c, (Double) q[3], c >= (Double) q[3] ? "ok" : "LOW");
		}
	}

	/** Lays the component out in a frame that is never shown, and paints it with printAll. */
	static void paint(JComponent c, File file) {
		JFrame f = new JFrame();
		f.setContentPane(c);
		c.setPreferredSize(new Dimension(W, H));
		f.pack();
		f.validate();
		JRootPane root = f.getRootPane();
		BufferedImage image = new BufferedImage((int) (root.getWidth() * SCALE), (int) (root.getHeight() * SCALE),
				BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(SCALE, SCALE);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		root.printAll(g);
		g.dispose();
		file.getParentFile().mkdirs();
		try {
			ImageIO.write(image, "png", file);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		System.out.println("wrote " + file);
		f.dispose();
	}

	// ------------------------------------------------------------------ the workspace window

	enum Step {
		SETUP, LEARN, REVIEW, QUERY, COMPARE
	}

	/** The UnBBayes desktop with one maximised workspace window: header, step rail, page, action bar. */
	static JComponent workspace(Step step, JComponent page, JComponent actions, String status, boolean programOk) {
		JInternalFrame frame = new JInternalFrame(t("MEBN Learning — VehicleIdentification · run 3", "Aprendizado MEBN — VehicleIdentification · execução 3"), true, true, true, true);
		JPanel content = new JPanel(new BorderLayout());
		content.add(header(step, programOk), BorderLayout.NORTH);
		content.add(new StepRail(step, step == Step.LEARN && status.contains("Export") || status.contains("Exportar")), BorderLayout.WEST);
		JPanel center = new JPanel(new BorderLayout());
		center.setBorder(BorderFactory.createEmptyBorder(20, 24, 12, 24));
		center.add(page, BorderLayout.CENTER);
		content.add(center, BorderLayout.CENTER);
		JPanel bar = new JPanel(new BorderLayout());
		bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, p.divider()),
				BorderFactory.createEmptyBorder(10, 16, 10, 16)));
		JLabel st = new JLabel(status);
		st.setForeground(p.mutedText());
		bar.add(st, BorderLayout.WEST);
		bar.add(actions, BorderLayout.EAST);
		content.add(bar, BorderLayout.SOUTH);
		frame.setContentPane(content);
		for (Component b : allButtons(actions)) {
			if (Boolean.TRUE.equals(((JButton) b).getClientProperty("primary"))) {
				frame.getRootPane().setDefaultButton((JButton) b);
			}
		}
		return desktop(frame);
	}

	static JComponent desktop(JInternalFrame frame) {
		JDesktopPane desk = new JDesktopPane();
		desk.setPreferredSize(new Dimension(W, H));
		frame.setBounds(0, 0, W, H);
		frame.setVisible(true);
		desk.add(frame);
		JPanel wrap = new JPanel(new BorderLayout());
		wrap.add(desk);
		return wrap;
	}

	static List<Component> allButtons(Component c) {
		List<Component> ret = new ArrayList<>();
		if (c instanceof JButton) {
			ret.add(c);
		}
		if (c instanceof java.awt.Container) {
			for (Component k : ((java.awt.Container) c).getComponents()) {
				ret.addAll(allButtons(k));
			}
		}
		return ret;
	}

	static JComponent header(Step step, boolean programOk) {
		JPanel h = new JPanel(new BorderLayout());
		h.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, p.divider()),
				BorderFactory.createEmptyBorder(12, 20, 12, 16)));
		JPanel left = new JPanel();
		left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
		left.setOpaque(false);
		JLabel title = new JLabel(t("Learn an MTheory from data", "Aprender uma MTheory a partir de dados"));
		title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
		JLabel sub = new JLabel(t("VehicleIdentification · seed 1 · run 3", "VehicleIdentification · semente 1 · execução 3"));
		sub.setForeground(p.mutedText());
		left.add(title);
		left.add(Box.createVerticalStrut(2));
		left.add(sub);
		h.add(left, BorderLayout.WEST);
		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
		right.setOpaque(false);
		if (step.ordinal() >= Step.REVIEW.ordinal()) {
			right.add(new Chip(t("Development data", "Dados de desenvolvimento"), p.mutedText(), null));
		}
		right.add(programOk ? new Chip("mebn-learning 0.2.0", p.accent(), "●")
				: new Chip(t("mebn-learning not found", "mebn-learning não encontrado"), p.warning(), "!"));
		right.add(quiet(t("Runs…", "Execuções…")));
		h.add(right, BorderLayout.EAST);
		return h;
	}

	/** The five steps, with done, current, failed and locked states. */
	static class StepRail extends JComponent {
		final Step current;
		final boolean failed;

		StepRail(Step current, boolean failed) {
			this.current = current;
			this.failed = failed;
			setPreferredSize(new Dimension(210, 400));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			g.setColor(p.isDarkPalette() ? p.canvas() : mix(p.canvas(), p.divider(), 0.25));
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(p.divider());
			g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
			String[][] steps = { { t("Set up", "Preparar"), t("Model, population, seed", "Modelo, população, semente") },
					{ t("Learn", "Aprender"), t("Sample, learn, export", "Amostrar, aprender, exportar") },
					{ t("Review", "Revisar"), t("The learned MTheory", "A MTheory aprendida") },
					{ t("Query", "Consultar"), t("Ask both models", "Pergunte aos dois modelos") },
					{ t("Compare", "Comparar"), t("Scorecard and report", "Placar e relatório") } };
			Font f = getFont() != null ? getFont() : UIManager.getFont("Label.font");
			int y = 28;
			for (int i = 0; i < steps.length; i++) {
				// done: before the current step; available: after it, once a run has results; locked: no results yet
				boolean here = i == current.ordinal();
				boolean done = i < current.ordinal();
				boolean bad = here && failed;
				boolean locked = i > current.ordinal() && (current.ordinal() < Step.REVIEW.ordinal() || failed);
				boolean available = i > current.ordinal() && !locked;
				int cx = 30, cy = y + 10;
				if (i < steps.length - 1) {
					g.setColor(done ? p.accent() : p.divider());
					g.setStroke(new BasicStroke(2f));
					g.drawLine(cx, cy + 13, cx, cy + 50);
				}
				if (here) {
					g.setColor(mix(p.canvas(), p.accent(), 0.12));
					g.fill(new RoundRectangle2D.Double(10, y - 8, getWidth() - 20, 46, 10, 10));
				}
				Color ring = bad ? p.warning() : (done || here || available) ? p.accent() : p.mutedText();
				g.setColor(done ? ring : (here ? mix(p.canvas(), ring, 0.15) : p.canvas()));
				if (available) {
					g.setColor(p.canvas());
				}
				g.fillOval(cx - 11, cy - 11, 22, 22);
				g.setColor(ring);
				g.setStroke(new BasicStroke(2f));
				g.drawOval(cx - 11, cy - 11, 22, 22);
				g.setFont(f.deriveFont(Font.BOLD, 12f));
				String mark = done ? "✓" : bad ? "!" : String.valueOf(i + 1);
				g.setColor(done ? p.textOn(ring) : ring);
				centre(g, mark, cx, cy);
				g.setFont(f.deriveFont(here ? Font.BOLD : Font.PLAIN, 14f));
				g.setColor(locked ? p.mutedText() : p.text());
				g.drawString(steps[i][0], 52, y + 8);
				g.setFont(f.deriveFont(12f));
				g.setColor(p.mutedText());
				g.drawString(locked ? t("After Learn", "Depois de Aprender") : steps[i][1], 52, y + 26);
				y += 64;
			}
		}
	}

	// ------------------------------------------------------------------ pages

	static JComponent setupPage(boolean missing) {
		JPanel page = column();
		page.add(pageTitle(t("Set up the run", "Preparar a execução"),
				t("UnBBayes samples data from the original MTheory, learns an MTheory back from the data, and compares the two.",
						"O UnBBayes amostra dados da MTheory original, aprende uma MTheory de volta a partir dos dados e compara as duas.")));
		if (missing) {
			Card warn = new Card(p.warningFill(), p.warning()) {
				@Override
				public Dimension getMaximumSize() {
					return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
				}
			};
			warn.setLayout(new BorderLayout(12, 6));
			JLabel w1 = new JLabel(t("UnBBayes needs the mebn-learning program to learn. Install it once:",
					"O UnBBayes precisa do programa mebn-learning para aprender. Instale uma vez:"));
			w1.setFont(w1.getFont().deriveFont(Font.BOLD));
			warn.add(w1, BorderLayout.NORTH);
			JTextField cmd = new JTextField("uv tool install \"git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning\"");
			cmd.setEditable(false);
			cmd.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
			warn.add(cmd, BorderLayout.CENTER);
			JPanel b = row(quiet(t("Copy", "Copiar")), quiet(t("Choose the program…", "Escolher o programa…")), link(t("How to install", "Como instalar")));
			warn.add(b, BorderLayout.SOUTH);
			page.add(warn);
			page.add(Box.createVerticalStrut(14));
		}
		JPanel grid = new JPanel(new GridLayout(1, 2, 16, 0));
		grid.setOpaque(false);
		grid.setAlignmentX(0);
		grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
		// the original MTheory
		Card model = new Card();
		model.setLayout(new BorderLayout(0, 8));
		model.add(cardTitle(t("Original MTheory", "MTheory original"), t("Change…", "Trocar…")), BorderLayout.NORTH);
		JPanel mBody = new JPanel(new BorderLayout(14, 0));
		mBody.setOpaque(false);
		mBody.add(new MiniOverview(), BorderLayout.WEST);
		JPanel mText = column();
		mText.add(bold("VehicleIdentification", 15f));
		mText.add(muted("VehicleIdentification.ubf · examples/mebn"));
		mText.add(Box.createVerticalStrut(8));
		mText.add(new JLabel(t("6 MFrags · 10 resident nodes", "6 MFrags · 10 nós residentes")));
		mText.add(new JLabel(t("7 attributes are learned; 3 relations are given", "7 atributos são aprendidos; 3 relações são dadas")));
		mBody.add(mText, BorderLayout.CENTER);
		model.add(mBody, BorderLayout.CENTER);
		grid.add(model);
		// the population
		Card pop = new Card();
		pop.setLayout(new BorderLayout(0, 8));
		pop.add(cardTitle(t("Population", "População"), t("Choose file…", "Escolher arquivo…")), BorderLayout.NORTH);
		JTable tbl = table(new String[] { t("Entity type", "Tipo de entidade"), t("Individuals", "Indivíduos") },
				new Object[][] { { "Region", "2" }, { "Object", "3" }, { "Report", "3" }, { "TimeStep", "2" } }, 1);
		JPanel tWrap = new JPanel(new BorderLayout());
		tWrap.setOpaque(false);
		tWrap.add(tbl.getTableHeader(), BorderLayout.NORTH);
		tWrap.add(tbl, BorderLayout.CENTER);
		pop.add(tWrap, BorderLayout.CENTER);
		pop.add(muted(t("From VehicleIdentification.population.json, with the given relations.",
				"De VehicleIdentification.population.json, com as relações dadas.")), BorderLayout.SOUTH);
		grid.add(pop);
		page.add(grid);
		page.add(Box.createVerticalStrut(16));
		// seed and learner
		Card opts = new Card() {
			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		opts.setLayout(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.WEST;
		c.insets = new Insets(4, 0, 4, 12);
		c.gridx = 0;
		c.gridy = 0;
		opts.add(new JLabel(t("Seed", "Semente")), c);
		c.gridx = 1;
		JSpinner seed = new JSpinner(new SpinnerNumberModel(1, 0, 1_000_000, 1));
		seed.setPreferredSize(new Dimension(90, seed.getPreferredSize().height));
		opts.add(seed, c);
		c.gridx = 2;
		opts.add(quiet(t("Randomize", "Sortear")), c);
		c.gridx = 3;
		c.weightx = 1;
		opts.add(muted(t("The same seed gives the same data and the same result.", "A mesma semente dá os mesmos dados e o mesmo resultado.")), c);
		c.weightx = 0;
		c.gridx = 0;
		c.gridy = 1;
		opts.add(new JLabel(t("Learner", "Aprendiz")), c);
		c.gridx = 1;
		c.gridwidth = 3;
		opts.add(row(new JLabel(t("Up to 2 parents · aggregators VALUE, ANY · up to 10 questions",
				"Até 2 pais · agregadores VALUE, ANY · até 10 perguntas")), link(t("Settings…", "Configurações…"))), c);
		c.gridwidth = 1;
		c.gridx = 0;
		c.gridy = 2;
		opts.add(new JLabel(t("Run folder", "Pasta da execução")), c);
		c.gridx = 1;
		c.gridwidth = 3;
		opts.add(row(new JLabel("~/UnBBayes/MEBN runs/VehicleIdentification/run-3"), link(t("Change…", "Trocar…"))), c);
		page.add(opts);
		page.add(Box.createVerticalGlue());
		return page;
	}

	static JComponent setupActions(boolean ok) {
		JButton learn = primary(t("Learn MTheory", "Aprender MTheory"));
		learn.setEnabled(ok);
		return row(quiet(t("Close", "Fechar")), learn);
	}

	static JComponent learnPage(boolean failed) {
		JPanel page = column();
		page.add(pageTitle(failed ? t("The run stopped", "A execução parou") : t("Learning", "Aprendendo"),
				failed ? t("Steps 1–3 finished; their files are in the run folder.", "Os passos 1–3 terminaram; os arquivos estão na pasta da execução.")
						: t("Each step writes its files into the run folder as it goes.", "Cada passo grava os seus arquivos na pasta da execução.")));
		Card c = new Card();
		c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
		c.add(phase(Phase.DONE, t("Sample data from the original", "Amostrar dados da original"),
				t("25 of 34 ground nodes sampled (1 world)", "25 de 34 nós instanciados amostrados (1 mundo)"), "1.3 s"));
		c.add(phase(Phase.DONE, t("Read the data", "Ler os dados"), t("6 tables, 4 entity types", "6 tabelas, 4 tipos de entidade"), "0.0 s"));
		c.add(phase(Phase.DONE, t("Learn the structure and the tables", "Aprender a estrutura e as tabelas"),
				t("7 attributes, 2 arcs found", "7 atributos, 2 arcos encontrados"), "0.0 s"));
		if (failed) {
			c.add(phase(Phase.FAILED, t("Export to UnBBayes", "Exportar para o UnBBayes"),
					t("The Java side could not write learned.ubf.", "O lado Java não conseguiu gravar learned.ubf."), "0.9 s"));
			c.add(phase(Phase.WAITING, t("Compare with the original", "Comparar com a original"), t("Not run", "Não executado"), ""));
		} else {
			c.add(phase(Phase.DONE, t("Export to UnBBayes", "Exportar para o UnBBayes"), "learned.ubf", "0.9 s"));
			c.add(phase(Phase.RUNNING, t("Compare with the original", "Comparar com a original"),
					t("Question 3 of 5 on both models: ObjectType(o1)", "Pergunta 3 de 5 nos dois modelos: ObjectType(o1)"), "7.4 s"));
		}
		page.add(c);
		page.add(Box.createVerticalStrut(14));
		if (failed) {
			Card err = new Card(p.warningFill(), p.warning()) {
				@Override
				public Dimension getMaximumSize() {
					return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
				}
			};
			err.setLayout(new BorderLayout(0, 8));
			err.add(bold(t("Export failed (exit code 4)", "A exportação falhou (código de saída 4)"), 14f), BorderLayout.NORTH);
			JPanel why = column();
			why.add(new JLabel(t("The last lines of logs/export.log say why:", "As últimas linhas de logs/export.log dizem por quê:")));
			why.add(Box.createVerticalStrut(6));
			JLabel log = new JLabel(t("‹ the log's last 5 lines, as the program wrote them ›", "‹ as 5 últimas linhas do log, como o programa as escreveu ›"));
			log.setFont(new Font(Font.MONOSPACED, Font.ITALIC, 12));
			log.setForeground(p.mutedText());
			why.add(log);
			why.add(Box.createVerticalStrut(6));
			why.add(new JLabel(t("Exit code 4: a step failed. Steps 1–3 are kept; run again after fixing the cause.",
					"Código de saída 4: um passo falhou. Os passos 1–3 ficam guardados; execute de novo depois de corrigir a causa.")));
			err.add(why, BorderLayout.CENTER);
			err.add(row(quiet(t("Open log", "Abrir log")), quiet(t("Copy error", "Copiar erro")), link(t("What the exit codes mean", "O que os códigos de saída significam"))),
					BorderLayout.SOUTH);
			page.add(err);
		} else {
			page.add(row(link(t("▸ Show details (the program's output)", "▸ Mostrar detalhes (a saída do programa)"))));
		}
		page.add(Box.createVerticalGlue());
		return page;
	}

	static JComponent runActions(boolean failed) {
		return failed ? row(quiet(t("Back to setup", "Voltar à preparação")), primary(t("Run again", "Executar de novo")))
				: row(quiet(t("Cancel run", "Cancelar execução")));
	}

	enum Phase {
		DONE, RUNNING, FAILED, WAITING
	}

	static JComponent phase(Phase state, String title, String detail, String time) {
		JPanel r = new JPanel(new BorderLayout(12, 0));
		r.setOpaque(false);
		r.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
		r.add(new PhaseIcon(state), BorderLayout.WEST);
		JPanel text = column();
		JLabel t1 = bold(title, 14f);
		if (state == Phase.WAITING) {
			t1.setForeground(p.mutedText());
		}
		text.add(t1);
		text.add(muted(detail));
		if (state == Phase.RUNNING) {
			JProgressBar bar = new JProgressBar(0, 10);
			bar.setValue(5);
			bar.setAlignmentX(0);
			bar.setMaximumSize(new Dimension(420, 6));
			text.add(Box.createVerticalStrut(6));
			text.add(bar);
		}
		r.add(text, BorderLayout.CENTER);
		JLabel tm = muted(time);
		r.add(tm, BorderLayout.EAST);
		r.setAlignmentX(0);
		r.setMaximumSize(new Dimension(Integer.MAX_VALUE, state == Phase.RUNNING ? 70 : 56));
		return r;
	}

	static class PhaseIcon extends JComponent {
		final Phase s;

		PhaseIcon(Phase s) {
			this.s = s;
			setPreferredSize(new Dimension(26, 26));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			Color c = s == Phase.FAILED ? p.warning() : s == Phase.WAITING ? p.mutedText() : p.accent();
			g.setStroke(new BasicStroke(2f));
			if (s == Phase.DONE || s == Phase.FAILED) {
				g.setColor(c);
				g.fillOval(2, 2, 22, 22);
				g.setColor(p.textOn(c));
				g.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD, 12f));
				centre(g, s == Phase.DONE ? "✓" : "✕", 13, 13);
			} else if (s == Phase.RUNNING) {
				g.setColor(mix(p.canvas(), c, 0.25));
				g.drawOval(3, 3, 20, 20);
				g.setColor(c);
				g.drawArc(3, 3, 20, 20, 90, -250);
			} else {
				g.setColor(c);
				g.drawOval(3, 3, 20, 20);
			}
		}
	}

	static JComponent reviewPage() {
		JPanel page = new JPanel(new BorderLayout(16, 0));
		page.setOpaque(false);
		JPanel left = new JPanel(new BorderLayout(0, 8));
		left.setOpaque(false);
		JPanel tools = new JPanel(new BorderLayout());
		tools.setOpaque(false);
		JPanel seg = row(toggle(t("Overview", "Visão geral"), true), toggle("MFrags", false));
		tools.add(seg, BorderLayout.WEST);
		JCheckBox diff = new JCheckBox(t("Show differences from the original", "Mostrar diferenças com a original"), true);
		tools.add(row(diff, quiet(t("Open in the MEBN editor", "Abrir no editor MEBN"))), BorderLayout.EAST);
		left.add(tools, BorderLayout.NORTH);
		DiffCanvas canvas = new DiffCanvas(DiffCanvas.Mode.DIFF, 1.0, "TerrainType");
		Card cc = new Card(p.canvas(), p.divider());
		cc.setLayout(new BorderLayout());
		cc.add(canvas);
		left.add(cc, BorderLayout.CENTER);
		left.add(new Legend(), BorderLayout.SOUTH);
		page.add(left, BorderLayout.CENTER);
		page.add(inspector(), BorderLayout.EAST);
		return page;
	}

	static JComponent inspector() {
		Card c = new Card();
		c.setPreferredSize(new Dimension(270, 400));
		c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
		c.add(bold("TerrainType(r)", 15f));
		c.add(muted("TerrainType_MFrag"));
		c.add(Box.createVerticalStrut(12));
		c.add(section(t("Parents", "Pais")));
		c.add(new JLabel(t("Original: none · Learned: none", "Original: nenhum · Aprendida: nenhum")));
		c.add(Box.createVerticalStrut(8));
		c.add(section(t("Children", "Filhos")));
		c.add(new JLabel(t("<html>In both: —<br>Missing: GISReport, ObjectType, Speed<br>Added: Weather</html>",
				"<html>Nas duas: —<br>Faltando: GISReport, ObjectType, Speed<br>Adicionado: Weather</html>")));
		c.add(Box.createVerticalStrut(8));
		c.add(section(t("States", "Estados")));
		c.add(new JLabel(t("<html>Road, VeryRough<br><i>OffRoad: not in the data</i></html>", "<html>Road, VeryRough<br><i>OffRoad: não aparece nos dados</i></html>")));
		c.add(Box.createVerticalStrut(8));
		c.add(section(t("Table", "Tabela")));
		c.add(new JLabel(t("<html>Differs from the original by<br><b>0.30</b> (mean total variation)</html>",
				"<html>Difere da original em<br><b>0,30</b> (variação total média)</html>")));
		c.add(Box.createVerticalGlue());
		c.add(row(link(t("Ask about it", "Perguntar sobre ele"))));
		return c;
	}

	static JComponent reviewActions() {
		return row(quiet(t("Learn again…", "Aprender de novo…")), primary(t("Next: Query", "Próximo: Consultar")));
	}

	static JComponent queryPage() {
		JPanel page = new JPanel(new BorderLayout(16, 0));
		page.setOpaque(false);
		Card qs = new Card();
		qs.setPreferredSize(new Dimension(250, 400));
		qs.setLayout(new BoxLayout(qs, BoxLayout.Y_AXIS));
		qs.add(section(t("The report's questions", "As perguntas do relatório")));
		String[][] list = { { "GISReport(p1)", "0.21" }, { "ImageTypeReport(p1)", "0.37" }, { "ObjectType(o1)", "0.23" }, { "TerrainType(r1)", "0.30" },
				{ "Weather(r1)", "0.25" } };
		for (String[] q : list) {
			JPanel r = new JPanel(new BorderLayout());
			r.setOpaque(q[0].startsWith("ObjectType"));
			r.setBackground(p.selectionFill());
			r.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
			r.add(new JLabel(q[0]), BorderLayout.WEST);
			r.add(muted(t("differs ", "difere ") + (pt ? q[1].replace('.', ',') : q[1])), BorderLayout.EAST);
			r.setAlignmentX(0);
			r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
			qs.add(r);
		}
		qs.add(Box.createVerticalStrut(12));
		qs.add(muted(t("“differs” is the total variation", "“difere” é a variação total")));
		qs.add(muted(t("between the two answers.", "entre as duas respostas.")));
		qs.add(Box.createVerticalGlue());
		qs.add(row(link(t("+ New question…", "+ Nova pergunta…"))));
		page.add(qs, BorderLayout.WEST);
		JPanel right = new JPanel(new BorderLayout(0, 12));
		right.setOpaque(false);
		Card ask = new Card();
		ask.setLayout(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.WEST;
		c.insets = new Insets(4, 0, 4, 10);
		ask.add(new JLabel(t("Ask", "Perguntar")), c);
		c.gridx = 1;
		JComboBox<String> node = new JComboBox<>(new String[] { "ObjectType" });
		ask.add(node, c);
		c.gridx = 2;
		ask.add(new JLabel(t("of", "de")), c);
		c.gridx = 3;
		ask.add(new JComboBox<>(new String[] { "o1" }), c);
		c.gridx = 4;
		c.weightx = 1;
		ask.add(new JLabel(""), c);
		c.weightx = 0;
		c.gridx = 0;
		c.gridy = 1;
		ask.add(new JLabel(t("Given", "Dado")), c);
		c.gridx = 1;
		c.gridwidth = 4;
		ask.add(row(muted(t("no findings", "nenhum achado")), link(t("+ Add a finding…", "+ Adicionar um achado…"))), c);
		right.add(ask, BorderLayout.NORTH);
		Card res = new Card();
		res.setLayout(new BorderLayout(0, 10));
		res.add(row(bold(t("ObjectType(o1), on both models", "ObjectType(o1), nos dois modelos"), 15f)), BorderLayout.NORTH);
		res.add(new PairedBars(new String[] { "NonVehicle", "Tracked", "Wheeled" }, new double[] { 0.10, 0.45, 0.45 },
				new double[] { 0.333, 0.333, 0.333 }), BorderLayout.CENTER);
		res.add(muted(t("Differs by 0.23 (total variation). Both answers are exact (junction tree on each SSBN).",
				"Difere em 0,23 (variação total). As duas respostas são exatas (árvore de junção em cada SSBN).")), BorderLayout.SOUTH);
		right.add(res, BorderLayout.CENTER);
		page.add(right, BorderLayout.CENTER);
		return page;
	}

	static JComponent queryActions() {
		return row(quiet(t("Copy answers", "Copiar respostas")), primary(t("Ask both models", "Perguntar aos dois modelos")));
	}

	static JComponent comparePage() {
		JPanel page = new JPanel(new BorderLayout(0, 14));
		page.setOpaque(false);
		JPanel top = column();
		Card caution = new Card(p.warningFill(), p.warning());
		caution.setLayout(new BorderLayout());
		caution.add(new JLabel(t("<html><b>Small sample.</b> 25 values from 1 world: expect large differences. Learn again with a bigger population to see the learner at work.</html>",
				"<html><b>Amostra pequena.</b> 25 valores de 1 mundo: espere grandes diferenças. Aprenda de novo com uma população maior para ver o aprendiz em ação.</html>")));
		top.add(caution);
		top.add(Box.createVerticalStrut(12));
		JPanel tiles = new JPanel(new GridLayout(1, 4, 12, 0));
		tiles.setOpaque(false);
		tiles.setAlignmentX(0);
		tiles.add(new Tile(t("Arcs recovered", "Arcos recuperados"), t("1 of 6", "1 de 6"), t("+1 added · 2 more can't be learned", "+1 adicionado · 2 não aprendíveis"), 1 / 6.0));
		tiles.add(new Tile(t("Repair effort", "Esforço de reparo"), "6", t("edits to reach the original", "edições até a original"), -1));
		tiles.add(new Tile(t("Tables differ by", "As tabelas diferem em"), pt ? "0,39" : "0.39", t("mean total variation, 5 attributes", "variação total média, 5 atributos"), -1));
		tiles.add(new Tile(t("Answers differ by", "As respostas diferem em"), pt ? "0,27" : "0.27", t("mean total variation, 5 questions", "variação total média, 5 perguntas"), -1));
		top.add(tiles);
		page.add(top, BorderLayout.NORTH);
		JPanel pair = new JPanel(new GridLayout(1, 2, 14, 0));
		pair.setOpaque(false);
		pair.add(titled(t("Original", "Original"), new DiffCanvas(DiffCanvas.Mode.ORIGINAL, 0.66, "ObjectType")));
		pair.add(titled(t("Learned", "Aprendida"), new DiffCanvas(DiffCanvas.Mode.LEARNED, 0.66, "ObjectType")));
		page.add(pair, BorderLayout.CENTER);
		page.add(muted(t("Selecting a node selects it in both. Held-out log-loss and decision lift appear here when the report has them.",
				"Selecionar um nó o seleciona nas duas. Log-loss em dados separados e ganho de decisão aparecem aqui quando o relatório os tiver.")),
				BorderLayout.SOUTH);
		return page;
	}

	static JComponent compareActions() {
		return row(quiet(t("Learn again…", "Aprender de novo…")), primary(t("Open the report", "Abrir o relatório")));
	}

	static JComponent reportPage() {
		JPanel doc = column();
		doc.add(pageTitle(t("Comparison report: learned against original", "Relatório de comparação: aprendida contra original"),
				t("In short: the learner recovered 1 of the 6 arcs it can express and added 1; its answers differ from the original's by 0.27 on average.",
						"Em resumo: o aprendiz recuperou 1 dos 6 arcos que consegue expressar e adicionou 1; as respostas diferem das da original em 0,27 em média.")));
		doc.add(section(t("Structure", "Estrutura")));
		JTable arcs = table(new String[] { t("Parent → child", "Pai → filho"), t("Path in the original", "Caminho na original"), t("Status", "Situação") },
				new Object[][] { { "ObjectType → Speed", t("1 step", "1 passo"), t("✓ in both", "✓ nas duas") },
						{ "TerrainType → Weather", t("—", "—"), t("+ added", "+ adicionado") },
						{ "TerrainType → GISReport", t("1 step", "1 passo"), t("− missing", "− faltando") },
						{ "ObjectType → ImageTypeReport", t("1 step", "1 passo"), t("− missing", "− faltando") },
						{ "Weather → ImageTypeReport", t("2 steps", "2 passos"), t("− missing", "− faltando") },
						{ "TerrainType → ObjectType", t("1 step", "1 passo"), t("− missing", "− faltando") },
						{ "TerrainType → Speed", t("2 steps", "2 passos"), t("− missing", "− faltando") },
						{ "Speed → MTI", "—", t("∅ can't be learned: tied along 2 chains", "∅ não pode ser aprendido: ligado por 2 cadeias") },
						{ "Speed → Speed", "—", t("∅ can't be learned: on its own instances", "∅ não pode ser aprendido: nas próprias instâncias") } }, -1);
		doc.add(tableBlock(arcs));
		doc.add(Box.createVerticalStrut(14));
		doc.add(section(t("Answers", "Respostas")));
		JTable qs = table(new String[] { t("Question", "Pergunta"), t("Differs by", "Difere em"), t("Original", "Original"), t("Learned", "Aprendida") },
				new Object[][] { { "ImageTypeReport(p1)", num("0.37"), "NonVehicle 70%", "NonVehicle 33%" }, { "TerrainType(r1)", num("0.30"), "Road 50%", "Road 50%" },
						{ "Weather(r1)", num("0.25"), "Clear 75%", "Clear 50%" }, { "ObjectType(o1)", num("0.23"), "Tracked 45%", "Tracked 33%" },
						{ "GISReport(p1)", num("0.21"), "Road 45%", "Road 63%" } }, 1);
		doc.add(tableBlock(qs));
		doc.add(Box.createVerticalStrut(10));
		doc.add(muted(t("Tables (parameters) · Repair effort · Details: seed 1, run.json sha256 a868997d…, inputs — below, in the full report.",
				"Tabelas (parâmetros) · Esforço de reparo · Detalhes: semente 1, run.json sha256 a868997d…, entradas — abaixo, no relatório completo.")));
		JScrollPane sp = new JScrollPane(doc);
		sp.setBorder(BorderFactory.createLineBorder(p.divider()));
		doc.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
		return sp;
	}

	static String num(String s) {
		return pt ? s.replace('.', ',') : s;
	}

	static JComponent reportActions() {
		return row(quiet(t("Open run folder", "Abrir pasta da execução")), quiet(t("Export Markdown…", "Exportar Markdown…")),
				primary(t("Export HTML…", "Exportar HTML…")));
	}

	static JComponent runsWindow() {
		JInternalFrame frame = new JInternalFrame(t("MEBN Learning — runs", "Aprendizado MEBN — execuções"), true, true, true, true);
		JPanel c = new JPanel(new BorderLayout(0, 12));
		c.setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 24));
		c.add(pageTitle(t("Runs", "Execuções"), t("Every run keeps its own folder; open one to see its comparison.",
				"Cada execução guarda a sua pasta; abra uma para ver a comparação.")), BorderLayout.NORTH);
		JTable runs = table(new String[] { t("Run", "Execução"), "MTheory", t("Seed", "Semente"), t("Finished", "Concluída"), t("Arcs recovered", "Arcos recuperados"),
				t("Answers differ by", "Respostas diferem em"), t("Status", "Situação") },
				new Object[][] { { "run-3", "VehicleIdentification", "1", t("today 10:42", "hoje 10:42"), t("1 of 6", "1 de 6"), num("0.27"), t("✓ done", "✓ concluída") },
						{ "run-2", "VehicleIdentification", "7", t("today 10:31", "hoje 10:31"), "—", "—", t("■ cancelled", "■ cancelada") },
						{ "run-1", "VehicleIdentification", "1", t("today 10:20", "hoje 10:20"), "—", "—", t("! stopped at Export", "! parou em Exportar") } }, -1);
		runs.setRowSelectionInterval(0, 0);
		c.add(tableBlock(runs), BorderLayout.CENTER);
		JPanel bar = new JPanel(new BorderLayout());
		bar.add(muted("~/UnBBayes/MEBN runs"), BorderLayout.WEST);
		bar.add(row(quiet(t("Show in folder", "Mostrar na pasta")), quiet(t("New run…", "Nova execução…")), primary(t("Open", "Abrir"))), BorderLayout.EAST);
		c.add(bar, BorderLayout.SOUTH);
		frame.setContentPane(c);
		for (Component b : allButtons(bar)) {
			if (Boolean.TRUE.equals(((JButton) b).getClientProperty("primary"))) {
				frame.getRootPane().setDefaultButton((JButton) b);
			}
		}
		return desktop(frame);
	}

	// ------------------------------------------------------------------ the dependency overview

	/** The MTheory's residents grouped by MFrag, with the arcs of the original, the learned model, or both. */
	static class DiffCanvas extends JComponent {
		enum Mode {
			ORIGINAL, LEARNED, DIFF
		}

		final Mode mode;
		final double zoom;
		final String selected;
		static final String[][] NODES = { { "TerrainType", "r", "40", "70" }, { "GISReport", "p", "290", "70" }, { "Weather", "r", "40", "330" },
				{ "ObjectType", "o", "290", "220" }, { "MTI", "p, t", "560", "70" }, { "Speed", "o, t", "560", "200" },
				{ "ImageTypeReport", "p", "560", "350" } };
		static final String[][] FRAMES = { { "TerrainType_MFrag", "TerrainType", "GISReport" }, { "Region_MFrag", "Weather" },
				{ "Object_MFrag", "ObjectType" }, { "Speed_MFrag", "MTI", "Speed" }, { "ImageTypeReport_MFrag", "ImageTypeReport" } };
		/** parent, child, status. */
		static final String[][] ARCS = { { "TerrainType", "GISReport", "missing" }, { "ObjectType", "ImageTypeReport", "missing" },
				{ "Weather", "ImageTypeReport", "missing" }, { "TerrainType", "ObjectType", "missing" }, { "ObjectType", "Speed", "in_both" },
				{ "TerrainType", "Speed", "missing" }, { "TerrainType", "Weather", "added" },
				{ "Speed", "MTI", "unstated" }, { "Speed", "Speed", "unstated" } };
		static final int NW = 170, NH = 46;

		DiffCanvas(Mode mode, double zoom, String selected) {
			this.mode = mode;
			this.zoom = zoom;
			this.selected = selected;
			setPreferredSize(new Dimension((int) (780 * zoom), (int) (430 * zoom)));
		}

		Rectangle box(String name) {
			for (String[] n : NODES) {
				if (n[0].equals(name)) {
					return new Rectangle(Integer.parseInt(n[2]), Integer.parseInt(n[3]), NW, NH);
				}
			}
			return null;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			g.setColor(p.canvas());
			g.fillRect(0, 0, getWidth(), getHeight());
			double fit = Math.min(getWidth() / 780.0, getHeight() / 430.0);
			g.translate(Math.max(0, (getWidth() - 780 * fit) / 2), 4);
			g.scale(fit, fit);
			Font f = UIManager.getFont("Label.font");
			// MFrag frames
			for (String[] fr : FRAMES) {
				Rectangle r = null;
				for (int i = 1; i < fr.length; i++) {
					r = r == null ? box(fr[i]) : r.union(box(fr[i]));
				}
				r = new Rectangle(r.x - 14, r.y - 30, r.width + 28, r.height + 44);
				g.setColor(mix(p.canvas(), p.divider(), 0.35));
				g.fill(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 12, 12));
				g.setColor(p.divider());
				g.setStroke(new BasicStroke(1f));
				g.draw(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 12, 12));
				g.setFont(f.deriveFont(11f));
				g.setColor(p.mutedText());
				g.drawString(fr[0], r.x + 10, r.y + 18);
			}
			// arcs
			for (String[] a : ARCS) {
				boolean inOriginal = !a[2].equals("added");
				boolean inLearned = a[2].equals("added") || a[2].equals("in_both"); // "unstated": the learner's language has no such arc
				if (mode == Mode.ORIGINAL && !inOriginal || mode == Mode.LEARNED && !inLearned) {
					continue;
				}
				Rectangle from = box(a[0]), to = box(a[1]);
				if (a[0].equals(a[1])) { // on its own earlier instance: a loop at the card's right edge
					boolean plain = mode == Mode.ORIGINAL;
					g.setColor(plain ? p.arc() : p.mutedText());
					g.setStroke(plain ? new BasicStroke(1.6f) : dotted());
					int rx = from.x + from.width;
					g.draw(new java.awt.geom.CubicCurve2D.Double(rx + 2, from.y + 12, rx + 38, from.y + 2, rx + 38, from.y + 44, rx + 4, from.y + 34));
					arrow(g, rx + 22, from.y + 38, rx + 3, from.y + 34, plain ? p.arc() : p.mutedText());
					continue;
				}
				double[] s = edge(from, to), e = edge(to, from);
				Color col = p.arc();
				Stroke st = new BasicStroke(1.6f);
				String glyph = null;
				if (mode == Mode.DIFF) {
					if (a[2].equals("added")) {
						col = p.accent();
						st = new BasicStroke(2.6f);
						glyph = "+";
					} else if (a[2].equals("missing")) {
						col = p.warning();
						st = new BasicStroke(1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] { 7f, 5f }, 0f);
						glyph = "−";
					} else if (a[2].equals("unstated")) {
						col = p.mutedText();
						st = dotted();
						glyph = "∅";
					}
				}
				g.setColor(col);
				g.setStroke(st);
				g.draw(new Line2D.Double(s[0], s[1], e[0], e[1]));
				arrow(g, s[0], s[1], e[0], e[1], col);
				if (glyph != null) {
					double mx = (s[0] + e[0]) / 2, my = (s[1] + e[1]) / 2;
					g.setColor(p.canvas());
					g.fillOval((int) mx - 10, (int) my - 10, 20, 20);
					g.setColor(col);
					g.setStroke(new BasicStroke(1.6f));
					g.drawOval((int) mx - 10, (int) my - 10, 20, 20);
					g.setFont(f.deriveFont(Font.BOLD, 14f));
					centre(g, glyph, (int) mx, (int) my);
				}
			}
			// residents: rounded rectangles with the chance badge, as mebn-editor-2.md
			for (String[] n : NODES) {
				Rectangle r = box(n[0]);
				boolean sel = n[0].equals(selected);
				g.setColor(p.shadow());
				g.fill(new RoundRectangle2D.Double(r.x + 1, r.y + 2, r.width, r.height, 12, 12));
				g.setColor(p.nodeFill());
				g.fill(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 12, 12));
				g.setColor(p.badge(NodeStyle.Kind.CHANCE));
				g.fill(new RoundRectangle2D.Double(r.x, r.y, 5, r.height, 4, 4));
				g.setColor(sel ? p.accent() : p.nodeBorder());
				g.setStroke(new BasicStroke(sel ? 2.2f : 1f));
				g.draw(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 12, 12));
				g.setFont(f.deriveFont(Font.BOLD, 13f));
				g.setColor(p.text());
				g.drawString(n[0], r.x + 14, r.y + 20);
				g.setFont(f.deriveFont(11.5f));
				g.setColor(p.mutedText());
				g.drawString("(" + n[1] + ")", r.x + 14, r.y + 37);
			}
		}

		static Stroke dotted() {
			return new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[] { 1f, 5f }, 0f);
		}

		/** Where the line from a's centre to b's centre leaves a's rectangle. */
		static double[] edge(Rectangle a, Rectangle b) {
			double ax = a.getCenterX(), ay = a.getCenterY(), dx = b.getCenterX() - ax, dy = b.getCenterY() - ay;
			double tx = dx == 0 ? Double.MAX_VALUE : (a.width / 2.0 + 3) / Math.abs(dx);
			double ty = dy == 0 ? Double.MAX_VALUE : (a.height / 2.0 + 3) / Math.abs(dy);
			double tt = Math.min(tx, ty);
			return new double[] { ax + dx * tt, ay + dy * tt };
		}

		static void arrow(Graphics2D g, double x1, double y1, double x2, double y2, Color c) {
			double ang = Math.atan2(y2 - y1, x2 - x1);
			Polygon head = new Polygon();
			head.addPoint((int) x2, (int) y2);
			head.addPoint((int) (x2 - 11 * Math.cos(ang - 0.4)), (int) (y2 - 11 * Math.sin(ang - 0.4)));
			head.addPoint((int) (x2 - 11 * Math.cos(ang + 0.4)), (int) (y2 - 11 * Math.sin(ang + 0.4)));
			g.setColor(c);
			g.fill(head);
		}
	}

	static class Legend extends JPanel {
		Legend() {
			super(new FlowLayout(FlowLayout.LEFT, 18, 2));
			setOpaque(false);
			setPreferredSize(new Dimension(700, 50));
			add(item("in", t("In both", "Nas duas")));
			add(item("add", t("Added by the learner", "Adicionado pelo aprendiz")));
			add(item("miss", t("Missing (in the original only)", "Faltando (só na original)")));
			add(item("un", t("Can't be learned", "Não pode ser aprendido")));
			add(muted(t("Arcs: 1 in both · 1 added · 5 missing · 0 reversed · 2 can't be learned", "Arcos: 1 nas duas · 1 adicionado · 5 faltando · 0 invertidos · 2 não podem ser aprendidos")));
		}

		JComponent item(String kind, String text) {
			JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
			r.setOpaque(false);
			r.add(new JComponent() {
				{
					setPreferredSize(new Dimension(46, 18));
				}

				@Override
				protected void paintComponent(Graphics g0) {
					Graphics2D g = aa(g0);
					Color c = kind.equals("add") ? p.accent() : kind.equals("miss") ? p.warning() : kind.equals("un") ? p.mutedText() : p.arc();
					g.setColor(c);
					g.setStroke(kind.equals("un") ? DiffCanvas.dotted() : kind.equals("miss") ? new BasicStroke(1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] { 6f, 4f }, 0f)
							: new BasicStroke(kind.equals("add") ? 2.6f : 1.6f));
					g.drawLine(2, 9, 44, 9);
					if (!kind.equals("in")) {
						g.setColor(UIManager.getColor("Panel.background"));
						g.fillOval(15, 1, 16, 16);
						g.setColor(c);
						g.setStroke(new BasicStroke(1.4f));
						g.drawOval(15, 1, 16, 16);
						g.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD, 12f));
						centre(g, kind.equals("add") ? "+" : kind.equals("un") ? "∅" : "−", 23, 9);
					}
				}
			});
			r.add(new JLabel(text));
			return r;
		}
	}

	/** The original's overview, small, for the setup card. */
	static class MiniOverview extends JComponent {
		MiniOverview() {
			setPreferredSize(new Dimension(150, 92));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			g.setClip(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
			new DiffCanvas(DiffCanvas.Mode.ORIGINAL, 1, null) {
				{
					setSize(MiniOverview.this.getSize());
				}
			}.paintComponent(g);
			g.setClip(null);
			g.setColor(p.divider());
			g.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
		}
	}

	// ------------------------------------------------------------------ small parts

	static class PairedBars extends JComponent {
		final String[] states;
		final double[] a, b;

		PairedBars(String[] states, double[] a, double[] b) {
			this.states = states;
			this.a = a;
			this.b = b;
			setPreferredSize(new Dimension(500, states.length * 62));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			Font f = UIManager.getFont("Label.font");
			int y = 6, barX = 260, barW = Math.max(120, getWidth() - barX - 70);
			for (int i = 0; i < states.length; i++) {
				g.setFont(f.deriveFont(Font.BOLD, 13f));
				g.setColor(p.text());
				g.drawString(states[i], 4, y + 16);
				row(g, f, t("Original", "Original"), a[i], y, barX, barW, p.arc());
				row(g, f, t("Learned", "Aprendida"), b[i], y + 22, barX, barW, p.accent());
				y += 62;
				g.setColor(p.divider());
				g.drawLine(0, y - 10, getWidth(), y - 10);
			}
		}

		void row(Graphics2D g, Font f, String who, double v, int y, int x, int w, Color c) {
			g.setFont(f.deriveFont(12f));
			g.setColor(p.mutedText());
			g.drawString(who, x - 80, y + 16);
			g.setColor(mix(p.canvas(), p.divider(), 0.6));
			g.fill(new RoundRectangle2D.Double(x, y + 6, w, 12, 6, 6));
			g.setColor(c);
			g.fill(new RoundRectangle2D.Double(x, y + 6, Math.max(3, w * v), 12, 6, 6));
			g.setColor(p.text());
			String s = String.format(pt ? new Locale("pt", "BR") : Locale.US, "%.1f%%", v * 100);
			g.drawString(s, x + w + 10, y + 16);
		}
	}

	static class Tile extends Card {
		Tile(String title, String value, String caption, double fraction) {
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			add(muted(title));
			JLabel v = new JLabel(value);
			v.setFont(v.getFont().deriveFont(Font.BOLD, 26f));
			add(v);
			if (fraction >= 0) {
				add(new JComponent() {
					{
						setPreferredSize(new Dimension(150, 10));
						setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
						setAlignmentX(0);
					}

					@Override
					protected void paintComponent(Graphics g0) {
						Graphics2D g = aa(g0);
						g.setColor(mix(p.canvas(), p.divider(), 0.6));
						g.fill(new RoundRectangle2D.Double(0, 2, getWidth(), 6, 6, 6));
						g.setColor(p.accent());
						g.fill(new RoundRectangle2D.Double(0, 2, getWidth() * fraction, 6, 6, 6));
					}
				});
			}
			add(Box.createVerticalStrut(4));
			add(muted(caption));
			add(Box.createVerticalStrut(4));
			add(link(t("Details", "Detalhes")));
		}
	}

	static class Chip extends JComponent {
		final String text, icon;
		final Color color;

		Chip(String text, Color color, String icon) {
			this.text = text;
			this.color = color;
			this.icon = icon;
			FontMetrics fm = getFontMetrics(UIManager.getFont("Label.font").deriveFont(12f));
			setPreferredSize(new Dimension(fm.stringWidth(text) + (icon != null ? 34 : 20), 24));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			g.setColor(mix(UIManager.getColor("Panel.background"), color, 0.14));
			g.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight()));
			g.setColor(mix(UIManager.getColor("Panel.background"), color, 0.6));
			g.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight()));
			g.setFont(UIManager.getFont("Label.font").deriveFont(12f));
			int x = 10;
			if (icon != null) {
				g.setColor(color);
				g.setFont(g.getFont().deriveFont(Font.BOLD));
				g.drawString(icon, x, 16);
				x += 14;
				g.setFont(g.getFont().deriveFont(Font.PLAIN));
			}
			g.setColor(UIManager.getColor("Label.foreground"));
			g.drawString(text, x, 16);
		}
	}

	static class Card extends JPanel {
		final Color fill, line;

		Card() {
			this(null, null);
		}

		Card(Color fill, Color line) {
			this.fill = fill;
			this.line = line;
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
			setAlignmentX(0);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			g.setColor(fill != null ? fill : p.nodeFill());
			g.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
			g.setColor(line != null ? line : p.divider());
			g.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
		}
	}

	static JComponent titled(String title, JComponent body) {
		Card c = new Card(p.canvas(), p.divider());
		c.setLayout(new BorderLayout(0, 6));
		c.add(bold(title, 13f), BorderLayout.NORTH);
		c.add(body, BorderLayout.CENTER);
		return c;
	}

	static JTable table(String[] cols, Object[][] rows, int rightAligned) {
		JTable tbl = new JTable(new DefaultTableModel(rows, cols));
		tbl.setRowHeight(26);
		tbl.setShowVerticalLines(false);
		tbl.setGridColor(p.divider());
		tbl.setFillsViewportHeight(true);
		DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
			@Override
			public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int row, int col) {
				super.getTableCellRendererComponent(t, v, s, false, row, col);
				String text = String.valueOf(v);
				setHorizontalAlignment(col == rightAligned ? SwingConstants.RIGHT : SwingConstants.LEFT);
				setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
				if (!s) {
					setForeground(text.startsWith("−") || text.startsWith("!") ? p.warning() : text.startsWith("+") || text.startsWith("✓") ? p.accent() : p.text());
				}
				return this;
			}
		};
		for (int i = 0; i < cols.length; i++) {
			tbl.getColumnModel().getColumn(i).setCellRenderer(r);
		}
		tbl.getTableHeader().setFont(tbl.getTableHeader().getFont().deriveFont(Font.BOLD));
		return tbl;
	}

	static JComponent tableBlock(JTable tbl) {
		JPanel wrap = new JPanel(new BorderLayout());
		wrap.setAlignmentX(0);
		wrap.setBorder(BorderFactory.createLineBorder(p.divider()));
		wrap.add(tbl.getTableHeader(), BorderLayout.NORTH);
		wrap.add(tbl, BorderLayout.CENTER);
		wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, tbl.getRowHeight() * tbl.getRowCount() + 30));
		return wrap;
	}

	static JPanel column() {
		JPanel c = new JPanel();
		c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
		c.setOpaque(false);
		c.setAlignmentX(0);
		return c;
	}

	static JPanel row(JComponent... parts) {
		JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		r.setOpaque(false);
		r.setAlignmentX(0);
		for (JComponent c : parts) {
			r.add(c);
		}
		return r;
	}

	static JComponent pageTitle(String title, String sub) {
		JPanel c = column();
		c.add(bold(title, 20f));
		c.add(Box.createVerticalStrut(4));
		c.add(muted(sub));
		c.add(Box.createVerticalStrut(16));
		return c;
	}

	static JComponent cardTitle(String title, String action) {
		JPanel r = new JPanel(new BorderLayout());
		r.setOpaque(false);
		r.add(bold(title, 14f), BorderLayout.WEST);
		r.add(link(action), BorderLayout.EAST);
		return r;
	}

	static JLabel section(String s) {
		JLabel l = new JLabel(s.toUpperCase(pt ? new Locale("pt") : Locale.ENGLISH));
		l.setFont(l.getFont().deriveFont(Font.BOLD, 11f));
		l.setForeground(p.mutedText());
		l.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
		l.setAlignmentX(0);
		return l;
	}

	static JLabel bold(String s, float size) {
		JLabel l = new JLabel(s);
		l.setFont(l.getFont().deriveFont(Font.BOLD, size));
		l.setAlignmentX(0);
		return l;
	}

	static JLabel muted(String s) {
		JLabel l = new JLabel(s);
		l.setForeground(p.mutedText());
		l.setAlignmentX(0);
		return l;
	}

	static JLabel link(String s) {
		JLabel l = new JLabel(s);
		l.setForeground(p.accent());
		l.setAlignmentX(0);
		return l;
	}

	static JButton primary(String s) {
		JButton b = new JButton(s);
		b.putClientProperty("primary", Boolean.TRUE);
		return b;
	}

	static JButton quiet(String s) {
		return new JButton(s);
	}

	static JToggleButton toggle(String s, boolean on) {
		JToggleButton b = new JToggleButton(s, on);
		b.putClientProperty("JButton.buttonType", "segmented");
		return b;
	}

	static Graphics2D aa(Graphics g0) {
		Graphics2D g = (Graphics2D) g0;
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		return g;
	}

	static void centre(Graphics2D g, String s, int cx, int cy) {
		FontMetrics fm = g.getFontMetrics();
		g.drawString(s, cx - fm.stringWidth(s) / 2, cy + (fm.getAscent() - fm.getDescent()) / 2);
	}

	static Color mix(Color a, Color b, double t) {
		return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
				(int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
	}
}
