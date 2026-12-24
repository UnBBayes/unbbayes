import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of the five small plug-ins inside Core 5.0's window: MPE and LPE (#2214), sampling (#2220), Noisy-MAX (#2221),
 * the incremental junction tree (#2222) and SBN (#2219). Never shipped.
 *
 * <p>Where the numbers come from, all calculated with the plug-ins of 4.51.0 on UnBBayes 4.50.0:</p>
 * <ul>
 * <li>MPE and LPE: asia.net with X = yes, as in docs/tutorials/most-probable-explanation.md. The beliefs are Core's junction
 * tree, run here. 23.5% is the plug-in's 0.0259334 divided by P(X = yes) = 0.1102901; the least likely one is 0.0000000735
 * divided by the same. For only some nodes, 27.7% is the sum of the joint probabilities, added up outside the plug-in,
 * which gives another number for this question today.</li>
 * <li>Sampling: asia.net with X = yes, Gibbs with 4 chains and seed 417, the seed of docs/tutorials/approximate-inference.md:
 * at most 1,000,000 samples, and at most 1,000. Each ± is twice GibbsSampling.getStandardError. The cases are the first ones
 * of the tutorial's samples.txt.</li>
 * <li>Noisy-MAX: Fever.net with the numbers of docs/tutorials/noisy-max.md. The average has the weight 2 for malaria, a
 * number chosen for the picture, and the table is what WeightedAverageCPTConverter gives.</li>
 * <li>SBN: intruder.net, the counts and opinions of docs/tutorials/sbn.md; the beliefs with Alarm = on are one run of
 * Monte-Carlo SBN with 20,000 random tables and seed 1. The window can set neither today.</li>
 * </ul>
 * <p>The times and the names of the saved files are not shown or are the tutorials' own.</p>
 */
public final class SmallPluginMockups {
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;
	/** The text column of Core's right panel. */
	static final int TEXT = 248;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		CoreMockups.nets = new File(System.getProperty("nets", "examples/bn/net"));
		PlugInKit.run(a, s -> {
			s.put("01-mpe-most", () -> combination(0));
			s.put("02-mpe-least", () -> combination(1));
			s.put("03-mpe-some", () -> combination(2));
			s.put("04-sampling-beliefs", () -> sampled(true));
			s.put("05-sampling-warning", () -> sampled(false));
			s.put("06-sampling-cases", SmallPluginMockups::cases);
			s.put("07-noisy-causes", () -> noisy(false));
			s.put("08-noisy-average", () -> noisy(true));
			s.put("09-incremental-options", SmallPluginMockups::options);
			s.put("10-sbn-counts", SmallPluginMockups::counts);
			s.put("11-sbn-beliefs", SmallPluginMockups::uncertain);
			s.put("12-mpe-most-pt", () -> combination(0));
		});
	}

	// ---- shared ----

	static String num(double v, int decimals) {
		return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%." + decimals + "f", v);
	}

	/** As short as it can be, like the table editor: 0.9, 0.988. */
	static String cell(double v) {
		String s = num(v, 3);
		return s.replaceAll("0+$", "").replaceAll("[.,]$", "");
	}

	static JLabel say(String s) {
		return PlugInKit.say(s, TEXT);
	}

	static JLabel quiet(String s) {
		return PlugInKit.quiet(s, TEXT);
	}

	static JComponent left(JComponent... c) {
		JComponent[] x = Arrays.copyOf(c, c.length + 1);
		x[c.length] = DesignKit.push();
		return DesignKit.row(8, x);
	}

	/** A name on the left, what stands on the right in bold. */
	static JComponent pair(Icon i, String name, String value) {
		JLabel l = DesignKit.body(name);
		if (i != null) {
			l.setIcon(i);
			l.setIconTextGap(8);
		}
		return DesignKit.pad(DesignKit.row(0, l, DesignKit.push(), DesignKit.strong(value)), 3, 0, 3, 0);
	}

	static JComponent rule() {
		JPanel l = DesignKit.filled(new BorderLayout(), DesignKit.p.divider());
		l.setPreferredSize(new Dimension(10, 1));
		l.setMaximumSize(new Dimension(2000, 1));
		return l;
	}

	/** A panel about the whole network: Core's right panel without a node's picture in its title. */
	static JComponent panel(String title, JComponent... parts) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(8, DesignKit.section(title), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), g(12)));
		c.addAll(List.of(parts));
		return DesignKit.pad(CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0]))), 12, 14, 12, 14);
	}

	/** One line above the canvas that says what the cards show. */
	static JComponent told(JComponent canvas, JComponent... line) {
		JPanel n = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		n.add(DesignKit.row(10, line));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.pad(DesignKit.edge(n, 0, 0, 1, 0), 7, 14, 7, 12), BorderLayout.NORTH);
		x.add(canvas);
		return x;
	}

	static JComponent window(String file, int mode, JComponent side, JComponent centre, JComponent right, String status) {
		return CoreMockups.app(1, CoreMockups.document(mode, null, side, centre, right), status, "100%", t("Start", "Início"), file);
	}

	static JComponent beliefSide(List<PlugInKit.Node> nodes, String sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("" + nodes.stream().filter(n -> n.seen >= 0).count())), g(6)));
		for (PlugInKit.Node n : nodes) {
			if (n.seen >= 0) {
				c.add(DesignKit.item(0, CoreMockups.seenIcon(), n.label, n.rows[n.seen][0] + "   ×", false));
			}
		}
		c.addAll(List.of(g(18), DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), g(8)));
		for (PlugInKit.Node n : nodes) {
			if (n.seen < 0) {
				Object[] b = n.rows[0];
				for (Object[] r : n.rows) {
					b = (Double) r[1] > (Double) b[1] && !r[0].equals(unknown()) ? r : b;
				}
				c.add(DesignKit.item(0, DesignKit.glyph(CH), n.label, "  " + b[0] + "  " + DesignKit.percent((Double) b[1]), n.id.equals(sel)));
			}
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	// ---- asia ----

	static final double[] ROW = { .115, .365, .615, .865 };

	/** The cards of asia.net with these probabilities of yes, X observed. */
	static List<PlugInKit.Node> asia(Map<String, Double> yes, String sel) {
		List<PlugInKit.Node> l = new ArrayList<>();
		for (CoreMockups.N n : CoreMockups.ASIA) {
			double v = yes.get(n.id());
			PlugInKit.Node q = new PlugInKit.Node(n.id(), n.label(), CH, n.x(), ROW[(int) n.y()]).rows(new Object[] { CoreMockups.yes(), v }, new Object[] { CoreMockups.no(), DesignKit.rest(v) });
			q.seen = n.id().equals("X") ? 0 : -1;
			q.sel = n.id().equals(sel);
			l.add(q);
		}
		return l;
	}

	static List<PlugInKit.Arc> asiaArcs(String sel) {
		List<PlugInKit.Arc> l = new ArrayList<>();
		for (String a : CoreMockups.ARCS) {
			l.add(new PlugInKit.Arc(a.substring(0, 1), a.substring(1), PlugInKit.Look.PLAIN, null, sel != null && a.contains(sel)));
		}
		return l;
	}

	static Map<String, Double> exact() {
		Map<String, Double> m = new HashMap<>();
		CoreStatesMockups.asia("X", "yes").forEach(n -> m.put(n.id(), n.now()));
		return m;
	}

	// ---- the most likely combination ----

	/** Cards with a ring around the state that belongs to the combination. */
	static class Ringed extends PlugInKit.Graph {
		final Map<String, Integer> ring;

		Ringed(List<PlugInKit.Node> n, List<PlugInKit.Arc> a, Map<String, Integer> ring) {
			super(n, a);
			this.ring = ring;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = DesignKit.aa(g0);
			for (PlugInKit.Node n : nodes) {
				if (ring.containsKey(n.id)) {
					Rectangle2D r = box(n);
					ring(g, r.getX() + 5, r.getY() + 33 + ring.get(n.id) * 19, r.getWidth() - 10, 19);
				}
			}
		}
	}

	static void ring(Graphics2D g, double x, double y, double w, double h) {
		g.setColor(DesignKit.p.text());
		g.setStroke(new BasicStroke(1.7f));
		g.draw(new RoundRectangle2D.Double(x, y, w, h, 9, 9));
	}

	static Icon ringIcon() {
		return DesignKit.icon(26, 14, g -> ring(g, 1, 1.5, 23, 11));
	}

	static final List<String> ORDER = List.of("A", "S", "T", "L", "B", "E", "D");

	/** 0 the most likely, 1 the least likely, 2 the most likely for some nodes only. */
	static JComponent combination(int kind) {
		Map<String, Integer> pick = kind == 0 ? Map.of("A", 1, "S", 0, "T", 1, "L", 0, "B", 0, "E", 0, "D", 0) : kind == 1 ? Map.of("A", 0, "S", 1, "T", 0, "L", 0, "B", 0, "E", 0, "D", 1) : Map.of("T", 1, "L", 0, "B", 0);
		String sel = kind == 0 ? "L" : null;
		Map<String, Double> now = exact();
		List<PlugInKit.Node> nodes = asia(now, sel);
		if (kind == 2) {
			nodes.forEach(n -> n.faint = n.seen < 0 && !pick.containsKey(n.id));
		}
		List<JComponent> c = new ArrayList<>();
		c.add(left(DesignKit.segments(kind == 1 ? 1 : 0, t("Most likely", "Mais provável"), t("Least likely", "Menos provável"))));
		c.add(g(14));
		c.add(left(DesignKit.text(kind == 0 ? DesignKit.percent(.2351386) : kind == 1 ? t("1 in 1.5 million", "1 em 1,5 milhão") : DesignKit.percent(.2769874), Font.BOLD, 23f, DesignKit.p.text())));
		c.add(g(4));
		c.add(say(kind == 0 ? t("How likely this whole combination is, given your observation. All the others together: 76.5%.", "Probabilidade desta combinação inteira, dada a sua observação. Todas as outras juntas: 76,5%.")
				: kind == 1 ? t("The least likely combination that can still happen, given your observation. It helps to find strange cases.", "A combinação menos provável que ainda pode acontecer, dada a sua observação. Ajuda a achar casos estranhos.")
						: t("How likely these three states are together. The nodes you left out can be anything.", "Probabilidade destes três estados juntos. Os nós que você deixou de fora podem ser qualquer coisa.")));
		c.add(g(14));
		if (kind == 2) {
			c.add(DesignKit.row(12, DesignKit.strong(t("3 of 8 nodes", "3 de 8 nós")), DesignKit.push(), DesignKit.link(t("All", "Todos")), DesignKit.link(t("None", "Nenhum"))));
			c.add(g(4));
			List<String> eight = new ArrayList<>(ORDER);
			eight.add("X");
			for (String id : eight) {
				boolean on = pick.containsKey(id), seen = id.equals("X");
				JCheckBox b = new JCheckBox(CoreMockups.node(id).label(), on);
				b.setOpaque(false);
				b.setFont(DesignKit.font(Font.PLAIN, 13f));
				c.add(DesignKit.pad(DesignKit.row(0, b, DesignKit.push(), on ? DesignKit.strong(pick.get(id) == 0 ? CoreMockups.yes() : CoreMockups.no()) : DesignKit.caption(seen ? t("observed: yes", "observado: sim") : "")), 1, 0, 1, 0));
			}
			c.addAll(List.of(g(12), rule(), g(10), CoreMockups.box(t("Forget what I observed about", "Esquecer o que observei sobre"), false), DesignKit.pad(left(DesignKit.body(t("the nodes I left out", "os nós que deixei de fora"))), 0, 24, 0, 0)));
		} else {
			c.add(CoreMockups.head(t("All nodes", "Todos os nós"), t("Choose nodes…", "Escolher nós…")));
			c.add(g(4));
			for (String id : ORDER) {
				CoreMockups.N n = CoreMockups.node(id);
				c.add(pair(null, n.label(), pick.get(id) == 0 ? CoreMockups.yes() : CoreMockups.no()));
				if (kind == 0 && id.equals("L")) {
					c.add(DesignKit.pad(left(DesignKit.caption(t("on its own: no, 51.1%", "sozinho: não, 51,1%"))), 0, 0, 3, 0));
				}
			}
			c.add(g(14));
			if (kind == 0) {
				c.add(DesignKit.note(t("<b>Why “yes” for lung cancer?</b> On its own, “no” is a little more likely. But “yes” fits better together with the other states here.",
						"<b>Por que “sim” para câncer?</b> Sozinho, “não” é um pouco mais provável. Mas “sim” combina melhor com os outros estados."), 172, false));
				c.addAll(List.of(g(14), DesignKit.strong(t("If lung cancer were “no”", "Se câncer fosse “não”")), g(4), say(t("The best combination would be 59% as likely as this one.", "A melhor combinação teria 59% da probabilidade desta."))));
			} else {
				c.add(DesignKit.note(t("Impossible combinations are left out, such as tuberculosis with <b>Tuberculosis or cancer</b> = “no”.", "Combinações impossíveis ficam de fora, como tuberculose com <b>Tuberculose ou câncer</b> = “não”."), 172, false));
			}
		}
		c.addAll(List.of(g(16), left(DesignKit.button(t("Copy as text", "Copiar como texto")))));
		JComponent legend = DesignKit.body(kind == 1 ? t("in the least likely combination", "na combinação menos provável") : kind == 0 ? t("in the most likely combination", "na combinação mais provável") : t("in the most likely combination of the 3 nodes you chose", "na combinação mais provável dos 3 nós que você escolheu"));
		JComponent centre = told(new Ringed(nodes, asiaArcs(sel), pick), new JLabel(ringIcon()), legend, DesignKit.push(), DesignKit.caption(t("The bars are each node's own beliefs", "As barras são as crenças de cada nó")));
		return window("asia.net", 1, beliefSide(nodes, sel), centre, panel(t("Combination of states", "Combinação de estados"), c.toArray(new JComponent[0])),
				kind == 0 ? t("Most likely combination of all nodes (MPE)", "Combinação mais provável de todos os nós (MPE)") : kind == 1 ? t("Least likely combination of all nodes (LPE)", "Combinação menos provável de todos os nós (LPE)") : t("Most likely combination of 3 nodes (MAP)", "Combinação mais provável de 3 nós (MAP)"));
	}

	// ---- sampling ----

	static final String[] SAMPLED = { "A", "S", "T", "L", "B", "E", "D" };
	static final double[][] GOOD = { { .01309, .0001 }, { .68753, .0023 }, { .09056, .0013 }, { .48696, .0032 }, { .50668, .0013 }, { .57497, .0049 }, { .63966, .0030 } },
			BAD = { { .01406, .0014 }, { .66810, .0280 }, { .09923, .0193 }, { .48425, .0368 }, { .52083, .0157 }, { .56944, .0588 }, { .65000, .0373 } };

	static String margin(double se) {
		double m = Math.max(.1, 200 * se);
		return "± " + num(m, 1);
	}

	static JComponent field(String name, String value, String hint) {
		return DesignKit.row(8, DesignKit.body(name), DesignKit.push(), DesignKit.fixed(DesignKit.field(value, hint), 104));
	}

	static JComponent sampled(boolean good) {
		double[][] v = good ? GOOD : BAD;
		Map<String, Double> m = new HashMap<>(Map.of("X", 1d));
		for (int i = 0; i < v.length; i++) {
			m.put(SAMPLED[i], v[i][0]);
		}
		String sel = "L";
		List<PlugInKit.Node> nodes = asia(m, sel);
		for (int i = 0; i < v.length; i++) {
			for (PlugInKit.Node n : nodes) {
				if (n.id.equals(SAMPLED[i])) {
					n.mark = margin(v[i][1]);
				}
			}
		}
		PlugInKit.Graph canvas = new PlugInKit.Graph(nodes, asiaArcs(sel));
		canvas.cardW = good ? 184 : 204;
		if (!good) {
			nodes.forEach(n -> n.faint = n.seen < 0);
		}
		JComponent centre = good ? told(canvas, DesignKit.strong("≈"), DesignKit.body(t("Approximate, by sampling (Gibbs). The 4 runs agree.", "Aproximado, por amostragem (Gibbs). As 4 execuções concordam.")), DesignKit.push(), DesignKit.caption(t("± usually within this many points", "± em geral, dentro desta margem")))
				: CoreStatesMockups.banner(t("These numbers may be wrong: too few samples, and the 4 runs don't agree yet.", "Estes números podem estar errados: poucas amostras, e as 4 execuções não concordam."), canvas);
		List<JComponent> c = new ArrayList<>();
		if (good) {
			c.addAll(List.of(DesignKit.strong(t("Has lung cancer", "Tem câncer de pulmão")), g(6), pair(null, CoreMockups.yes(), DesignKit.percent(.48696) + "  " + margin(.0032)), pair(null, CoreMockups.no(), DesignKit.percent(.51304) + "  " + margin(.0032)), g(6),
					say(t("The exact number is usually within 0.6 points of this one.", "O número exato costuma estar a até 0,6 ponto deste.")), g(20), rule(), g(16)));
			c.addAll(List.of(DesignKit.strong(t("How sure is the whole answer?", "Quão certa é a resposta toda?")), g(6), pair(null, t("Samples used", "Amostras usadas"), t("236,544", "236.544")), pair(null, t("At most", "No máximo"), t("1,000,000", "1.000.000")),
					pair(null, t("Separate runs (chains)", "Execuções (cadeias)"), "4"), pair(null, t("Do they agree? (R-hat)", "Concordam? (R-hat)"), t("yes, 1.00", "sim, 1,00")), pair(null, t("Least sure node", "Nó menos certo"), margin(.0049)), g(6),
					say(t("It stopped by itself when the runs agreed and every number was sure enough.", "Parou sozinho quando as execuções concordaram e todos os números ficaram certos o bastante.")), g(16), left(DesignKit.button(t("Change the settings…", "Mudar as opções…"))), g(20), rule(), g(16)));
			c.addAll(List.of(DesignKit.strong(t("This network is small", "Esta rede é pequena")), g(4), say(t("The junction tree gives the exact answer.", "A árvore de junção dá a resposta exata.")), g(8), left(DesignKit.button(t("Use exact answers", "Usar respostas exatas")))));
		} else {
			c.addAll(List.of(DesignKit.strong(t("What to do", "O que fazer")), g(4), say(t("Let it use more samples. It stops by itself when the answer is sure enough.", "Permita mais amostras. Ele para sozinho quando a resposta fica certa o bastante.")), g(12), field(t("Samples, at most", "Amostras, no máximo"), t("1,000,000", "1.000.000"), ""), g(8),
					field(t("Separate runs", "Execuções"), "4", ""), g(8), field(t("Seed", "Semente"), "", t("random", "aleatória")), g(4), quiet(t("With the same seed, you get the same numbers again.", "Com a mesma semente, os números se repetem.")), g(12), left(DesignKit.primary(t("Calculate again", "Calcular de novo"))), g(20), rule(), g(16)));
			c.addAll(List.of(DesignKit.strong(t("Why this warning", "Por que este aviso")), g(6), pair(null, t("Samples used", "Amostras usadas"), t("980 of 1,000", "980 de 1.000")), pair(null, t("Do they agree? (R-hat)", "Concordam? (R-hat)"), t("no, 1.08", "não, 1,08")), left(DesignKit.caption(t("should be 1.05 or less", "deveria ser 1,05 ou menos"))), g(12)));
			c.add(DesignKit.strong(t("Least sure nodes", "Nós menos certos")));
			c.add(g(4));
			for (int i : new int[] { 5, 6, 3, 1 }) {
				c.add(pair(null, CoreMockups.node(SAMPLED[i]).label(), margin(v[i][1])));
			}
		}
		return window("asia.net", 1, beliefSide(nodes, sel), centre, panel(t("Approximate answer", "Resposta aproximada"), c.toArray(new JComponent[0])),
				good ? t("Gibbs sampling · 236,544 samples", "Amostragem de Gibbs · 236.544 amostras") : t("Gibbs sampling · 980 samples · not reliable", "Amostragem de Gibbs · 980 amostras · não confiável"));
	}

	/** A dialog of Core's Options kind over a window that is not in use. */
	static JComponent dialog(JComponent back, String title, JComponent body, int w, int h, JComponent... foot) {
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.row(0, DesignKit.text(title, Font.BOLD, 16f, DesignKit.p.text()), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 14, 20, 12, 18), BorderLayout.NORTH);
		d.add(body);
		d.add(DesignKit.pad(DesignKit.row(8, foot), 12, 22, 16, 20), BorderLayout.SOUTH);
		JPanel shade = new JPanel(new GridBagLayout()) {
			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(DesignKit.alpha(Color.BLACK, 90));
				g.fillRect(0, 0, getWidth(), getHeight());
			}
		};
		shade.setOpaque(false);
		shade.add(DesignKit.pref(d, w, h));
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

	static JComponent form(String name, JComponent... c) {
		JComponent[] x = new JComponent[c.length + 1];
		x[0] = DesignKit.fixed(DesignKit.body(name), 130);
		System.arraycopy(c, 0, x, 1, c.length);
		return DesignKit.row(8, x);
	}

	/** The first cases of the tutorial's samples.txt; the columns are A S B L T E X D. */
	static final int[][] CASES = { { 1, 1, 1, 1, 1, 1, 1, 1 }, { 0, 0, 0, 1, 1, 1, 1, 0 }, { 1, 0, 1, 1, 1, 1, 1, 1 }, { 1, 0, 0, 1, 1, 1, 1, 0 }, { 1, 1, 1, 1, 1, 1, 1, 1 } };

	static JComponent cases() {
		JComponent back = CoreMockups.app(1, CoreMockups.document(0, null, CoreMockups.nodesSide("D"), CoreMockups.modelCanvas("D", null), CoreMockups.nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%", t("Start", "Início"), "asia.net");
		JComponent table = DesignKit.pref(DesignKit.wide(MebnLearningMockups.draw(592, 6 * 27 + 1, g -> {
			String[] h = { "A", "S", "B", "L", "T", "E", "X", "D" };
			double w = 592 / 8d;
			g.setColor(DesignKit.p.tableHeader());
			g.fill(new Rectangle2D.Double(0, 0, 592, 27));
			for (int r = 0; r < 6; r++) {
				for (int k = 0; k < 8; k++) {
					CoreMockups.centre(g, r == 0 ? h[k] : CASES[r - 1][k] == 0 ? CoreMockups.yes() : CoreMockups.no(), DesignKit.font(r == 0 ? Font.BOLD : Font.PLAIN, 12.5f), DesignKit.p.text(), k * w + w / 2, r * 27 + 18);
				}
			}
			g.setColor(DesignKit.p.nodeBorder());
			for (int r = 0; r <= 6; r++) {
				g.fill(new Rectangle2D.Double(0, r * 27, 592, 1));
			}
			for (int k = 0; k <= 8; k++) {
				g.fill(new Rectangle2D.Double(Math.min(591, k * w), 0, 1, 6 * 27));
			}
		})), 592, 6 * 27 + 1);
		JComponent how = DesignKit.fixed(DesignKit.combo(t("From causes to effects (logic sampling)", "Das causas para os efeitos (amostragem lógica)")), 330);
		JComponent body = DesignKit.column(PlugInKit.say(t("Each case is one made-up patient, drawn from the probabilities of this network. Use them to test it, or to learn from them.", "Cada caso é um paciente inventado, sorteado com as probabilidades desta rede. Use-os para testá-la ou para aprender com eles."), 590), g(16),
				form(t("How many cases", "Quantos casos"), DesignKit.fixed(DesignKit.field(t("10,000", "10.000"), ""), 110), DesignKit.push()), g(10), form(t("How to draw them", "Como sortear"), how, DesignKit.push()), g(10),
				form(t("Seed", "Semente"), DesignKit.fixed(DesignKit.field("417", ""), 110), DesignKit.caption(t("Empty: different cases each time", "Vazio: casos diferentes a cada vez")), DesignKit.push()), g(10),
				form(t("Save in", "Salvar em"), DesignKit.field("samples.txt", ""), DesignKit.button(t("Choose…", "Escolher…"))), g(18), CoreMockups.head(t("The first cases", "Os primeiros casos"), null), g(6), table);
		JPanel q = DesignKit.panel(new BorderLayout());
		q.add(body, BorderLayout.NORTH);
		return dialog(back, t("Make sample cases", "Gerar casos de amostra"), DesignKit.pad(q, 4, 22, 0, 22), 636, 510, DesignKit.caption(t("One line for each case, one column for each node", "Uma linha por caso, uma coluna por nó")), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Make 10,000 cases", "Gerar 10.000 casos")));
	}

	// ---- Noisy-MAX ----

	static final String[][] FEVER = { { "Cold", "Has a cold", "Está resfriado" }, { "Flu", "Has flu", "Está gripado" }, { "Malaria", "Has malaria", "Tem malária" }, { "Fever", "Has fever", "Tem febre" } };

	static String fever(int i) {
		return t(FEVER[i][1], FEVER[i][2]);
	}

	static JComponent smallNodes(String[] names, String[] ids, int sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), g(8)));
		for (int i = 0; i < names.length; i++) {
			c.add(DesignKit.item(0, DesignKit.glyph(CH), names[i], ids[i], i == sel));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	/** Core's table editor with a plug-in's tabs on the title line. */
	static JComponent editor(String title, int tab, String[] tabs, JComponent[] actions, JComponent body, JComponent foot) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		List<JComponent> h = new ArrayList<>(List.of(DesignKit.section(title), DesignKit.segments(tab, tabs), DesignKit.push()));
		h.addAll(Arrays.asList(actions));
		h.add(DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		x.add(DesignKit.pad(DesignKit.row(12, h.toArray(new JComponent[0])), 8, 14, 8, 14), BorderLayout.NORTH);
		x.add(body);
		x.add(DesignKit.pad(foot, 8, 14, 10, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	/** The columns no-no-no to yes-yes-yes over Cold, Flu, Malaria. */
	static final double[] MAX = { 0, .9, .8, .98, .4, .94, .88, .988 }, AVERAGE = { 0, .45, .2, .65, .1, .55, .3, .75 };

	static JComponent filled(double[] yes, boolean typed) {
		return new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				double nw = 102, cw = (getWidth() - nw - 1) / 8d, rh = 26, w = nw + 8 * cw;
				g.setColor(DesignKit.p.tableHeader());
				g.fill(new Rectangle2D.Double(0, 0, w, 3 * rh));
				g.fill(new Rectangle2D.Double(0, 0, nw, 5 * rh));
				for (int r = 0; r < 5; r++) {
					g.setFont(DesignKit.font(Font.BOLD, 12f));
					g.setColor(DesignKit.p.text());
					g.drawString(r < 3 ? fever(r) : r == 3 ? CoreMockups.no() : CoreMockups.yes(), 9f, (float) (r * rh + 17.5));
					int span = r == 0 ? 4 : r == 1 ? 2 : 1;
					for (int c = 0; c < 8; c += span) {
						String s = r < 3 ? ((c / span) % 2 == 0 ? CoreMockups.no() : CoreMockups.yes()) : cell(r == 3 ? 1 - yes[c] : yes[c]);
						CoreMockups.centre(g, s, DesignKit.font(typed && r == 4 && (c == 1 || c == 2 || c == 4) ? Font.BOLD : Font.PLAIN, 12f), DesignKit.p.text(), nw + (c + span / 2d) * cw, r * rh + 17.5);
					}
				}
				g.setColor(DesignKit.p.nodeBorder());
				for (int r = 0; r <= 5; r++) {
					g.fill(new Rectangle2D.Double(0, r * rh, w, 1));
				}
				for (int c = 0; c <= 8; c++) {
					double top = c % 4 == 0 ? 0 : c % 2 == 0 ? rh : 2 * rh;
					g.fill(new Rectangle2D.Double(nw + c * cw, top, 1, 5 * rh - top));
				}
				g.fill(new Rectangle2D.Double(0, 0, 1, 5 * rh));
			}
		};
	}

	static JComponent noisy(boolean average) {
		int[] order = { 0, 1, 2 };
		double[] typed = { .4, .8, .9 };
		List<PlugInKit.Node> nodes = new ArrayList<>();
		List<PlugInKit.Arc> arcs = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			PlugInKit.Node n = new PlugInKit.Node(FEVER[i][0], fever(i), CH, i == 3 ? average ? .88 : .5 : .16 + i * (average ? .27 : .34), i == 3 ? average ? .52 : .74 : average ? .15 : .22).sub(CoreMockups.no() + " · " + CoreMockups.yes());
			n.sel = i == 3;
			nodes.add(n);
			if (i < 3) {
				arcs.add(new PlugInKit.Arc(FEVER[i][0], "Fever", PlugInKit.Look.PLAIN, null, true));
			}
		}
		List<JComponent> in = new ArrayList<>();
		in.add(DesignKit.row(0, DesignKit.strong(t("Cause", "Causa")), DesignKit.push(), DesignKit.fixed(DesignKit.strong(t("Fever", "Febre")), 60), DesignKit.fixed(DesignKit.strong(average ? t("Weight", "Peso") : ""), average ? 58 : 1)));
		in.add(g(4));
		for (int i : order) {
			JTextField f = DesignKit.fixed(DesignKit.field(cell(typed[i]), ""), 54);
			List<JComponent> r = new ArrayList<>(List.of(DesignKit.body(fever(i)), DesignKit.push(), f));
			if (average) {
				r.add(DesignKit.fixed(DesignKit.field(i == 2 ? "2" : "1", ""), 48));
			}
			in.add(DesignKit.pad(DesignKit.row(6, r.toArray(new JComponent[0])), 2, 0, 2, 0));
		}
		JPanel left = DesignKit.panel(new BorderLayout());
		left.add(DesignKit.column(in.toArray(new JComponent[0])), BorderLayout.NORTH);
		JPanel right = DesignKit.panel(new BorderLayout(0, 7));
		right.add(DesignKit.row(0, DesignKit.strong(t("The table this gives", "A tabela que isso dá")), DesignKit.push(), DesignKit.caption(t("in bold: the numbers you typed", "em negrito: os números que você digitou"))), BorderLayout.NORTH);
		if (average) {
			right.add(DesignKit.row(0, DesignKit.strong(t("The table this gives", "A tabela que isso dá")), DesignKit.push(), DesignKit.caption(t("malaria counts twice as much", "malária conta o dobro"))), BorderLayout.NORTH);
		}
		right.add(filled(average ? AVERAGE : MAX, !average));
		JPanel two = DesignKit.panel(new BorderLayout(20, 0));
		two.add(DesignKit.fixed(left, 214), BorderLayout.WEST);
		two.add(right);
		String[] ways = ways();
		JComponent how = DesignKit.row(10, DesignKit.body(t("How do the causes combine?", "Como as causas se combinam?")), DesignKit.fixed(DesignKit.combo(average ? ways[4] : ways[0]), DesignKit.pt ? 360 : 330), DesignKit.push());
		JPanel body = DesignKit.panel(new BorderLayout(0, 12));
		body.add(how, BorderLayout.NORTH);
		body.add(two);
		JComponent foot = DesignKit.row(10, PlugInKit.quiet(average ? t("The fever with several causes is the average of their numbers. A cause that is absent counts as 0.", "Com várias causas, a febre é a média dos números. Causa ausente conta como 0.") : t("Type how often each cause gives a fever when it is the only one. With none of them, there is no fever.", "Digite com que frequência cada causa dá febre quando é a única. Sem nenhuma, não há febre."), 400), DesignKit.push(), DesignKit.caption(t("You can undo it", "Dá para desfazer")), DesignKit.primary(t("Apply to the table", "Aplicar à tabela")));
		JComponent ed = editor(t("Table of ", "Tabela de ") + fever(3), 1, new String[] { t("Table", "Tabela"), t("One number for each cause", "Um número por causa") }, new JComponent[0], DesignKit.pref(DesignKit.pad(body, 4, 14, 0, 14), 100, 208), foot);
		JPanel centre = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		centre.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		centre.add(new PlugInKit.Graph(nodes, arcs));
		centre.add(ed, BorderLayout.SOUTH);
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field(fever(3), ""), g(10), DesignKit.caption(t("Short name, for formulas and files", "Nome curto, para fórmulas e arquivos")), g(3), DesignKit.field("Fever", ""), g(18), CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), g(8),
				DesignKit.row(6, DesignKit.chip(CoreMockups.no()), DesignKit.chip(CoreMockups.yes()), DesignKit.push()), g(18), CoreMockups.head(t("Depends on", "Depende de"), null), g(4)));
		for (int i = 0; i < 3; i++) {
			c.add(DesignKit.item(-8, DesignKit.glyph(CH), fever(i), null, false));
		}
		c.addAll(List.of(g(18), CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), g(4), DesignKit.caption(t("2 states × 8 cases, from 3 numbers", "2 estados × 8 casos, de 3 números")), g(8), left(DesignKit.button(t("Edit table", "Editar tabela")))));
		JComponent w = window("Fever.net", 0, smallNodes(new String[] { fever(0), fever(1), fever(2), fever(3) }, new String[] { "Cold", "Flu", "Malaria", "Fever" }, 3), centre, CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), c.toArray(new JComponent[0])), t("4 nodes · 3 arcs", "4 nós · 3 arcos"));
		if (!average) {
			return w;
		}
		String[] e = new String[12];
		for (int i = 0; i < 6; i++) {
			e[2 * i] = (i == 4 ? "✓" : "") + ways[i];
			e[2 * i + 1] = "";
		}
		JComponent list = CoreLargeMockups.popup(380, e);
		return CoreLargeMockups.over(w, list, 448, 341, DesignKit.panel(new BorderLayout()), 0, 0);
	}

	static String[] ways() {
		return new String[] { t("Any one is enough (Noisy-MAX, noisy-OR)", "Uma já basta (Noisy-MAX, noisy-OR)"), t("All are needed (Noisy-MIN)", "Todas são necessárias (Noisy-MIN)"), t("An odd number of them (Noisy-XOR)", "Um número ímpar delas (Noisy-XOR)"),
				t("They add up, state by state (Noisy-ADD)", "Elas se somam, estado a estado (Noisy-ADD)"), t("The average of them (Noisy average)", "A média delas (Noisy average)"), t("Some work against it (Noisy OR+/OR−)", "Algumas agem contra (Noisy OR+/OR−)") };
	}

	// ---- the options, with every plug-in's method ----

	static JComponent under(String s) {
		return DesignKit.pad(left(DesignKit.caption(s)), 0, 25, 0, 0);
	}

	static JComponent options() {
		JComponent back = CoreLargeMockups.model();
		JComponent list = DesignKit.column(DesignKit.item(0, null, t("Calculation", "Cálculo"), null, true), DesignKit.item(0, null, t("Tables", "Tabelas"), null, false), DesignKit.item(0, null, t("Nodes and names", "Nós e nomes"), null, false), DesignKit.item(0, null, t("Log", "Registro"), null, false));
		JComponent page = DesignKit.column(DesignKit.section(t("How should beliefs be calculated?", "Como calcular as crenças?")), g(10), CoreMockups.algorithm(t("Junction tree", "Árvore de junção"), t("Exact. The right choice for most networks.", "Exato. A escolha certa para a maioria das redes."), true), g(2),
				CoreMockups.algorithm(t("Likelihood weighting", "Ponderação por verossimilhança"), t("Approximate, for networks too large for exact answers. From a plug-in.", "Aproximado, para redes grandes demais para respostas exatas. De um plug-in."), false), g(2),
				CoreMockups.algorithm("Gibbs", t("Approximate, by sampling. Says how sure it is. From a plug-in.", "Aproximado, por amostragem. Diz o quanto está certo. De um plug-in."), false), g(2),
				CoreMockups.algorithm(t("Beliefs with uncertainty (Monte-Carlo SBN)", "Crenças com incerteza (Monte-Carlo SBN)"), t("For tables made from counts. This network has none. From a plug-in.", "Para tabelas feitas de contagens. Esta rede não tem. De um plug-in."), false), g(8),
				DesignKit.pad(left(DesignKit.link(t("Others, for experts…", "Outros, para especialistas…"))), 0, 12, 0, 0), g(18), DesignKit.section(t("Junction tree settings", "Opções da árvore de junção")), g(8),
				CoreMockups.box(t("Reuse the last calculation after a small change (incremental)", "Reaproveitar o último cálculo após uma pequena mudança (incremental)"), true), under(t("For networks with more than 100 nodes. The answers stay the same.", "Para redes com mais de 100 nós. As respostas não mudam.")), g(6),
				CoreMockups.box(t("Split Noisy-MAX tables into smaller ones (ICI)", "Dividir as tabelas Noisy-MAX em menores (ICI)"), false), under(t("For nodes with many causes. The answers stay the same.", "Para nós com muitas causas. As respostas não mudam.")), g(6),
				CoreMockups.box(t("Allow target probabilities as evidence (soft evidence)", "Permitir probabilidades-alvo como evidência (soft evidence)"), false), g(6), CoreMockups.box(t("Show the junction tree after compiling", "Mostrar a árvore de junção ao compilar"), false));
		JPanel body = DesignKit.panel(new BorderLayout());
		JPanel l = DesignKit.panel(new BorderLayout());
		l.add(list, BorderLayout.NORTH);
		body.add(DesignKit.fixed(DesignKit.pad(l, 4, 12, 4, 8), 170), BorderLayout.WEST);
		JPanel q = DesignKit.panel(new BorderLayout());
		q.add(page, BorderLayout.NORTH);
		body.add(DesignKit.pad(q, 4, 14, 4, 20));
		return dialog(back, t("Options", "Opções"), body, 720, 580, DesignKit.link(t("Restore defaults", "Restaurar padrões")), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK"));
	}

	// ---- SBN ----

	static String unknown() {
		return t("not known", "não se sabe");
	}

	static String intruder() {
		return t("Intruder", "Intruso");
	}

	static String alarm() {
		return t("Alarm", "Alarme");
	}

	static String dog() {
		return t("Dog", "Cachorro");
	}

	/** The part the counts don't settle: stripes, so that it never looks like a state. */
	static void stripes(Graphics2D g, double x, double y, double w, double h) {
		Shape s = new RoundRectangle2D.Double(x, y, w, h, Math.min(6, h), Math.min(6, h)), old = g.getClip();
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.clip(s);
		g.setColor(DesignKit.outline());
		g.setStroke(new BasicStroke(1.5f));
		for (double i = x - h; i < x + w; i += 5) {
			g.draw(new Line2D.Double(i, y + h, i + h, y));
		}
		g.setClip(old);
		g.setStroke(new BasicStroke(1f));
		g.draw(s);
	}

	/** Belief in two states, then the part that is not known. */
	static void parts(Graphics2D g, double x, double y, double w, double h, double a, double b, boolean first) {
		g.setColor(DesignKit.bar(first));
		g.fill(new Rectangle2D.Double(x, y, w * a, h));
		g.setColor(DesignKit.bar(!first));
		g.fill(new Rectangle2D.Double(x + w * a, y, w * b, h));
		stripes(g, x + w * (a + b), y, w * (1 - a - b), h);
	}

	static JComponent counts() {
		String[] rows = { t("off", "desligado"), t("on", "tocou"), unknown() };
		String[][] count = { { "6", "1", "" }, { "1", "2", "" } };
		double[][] op = { { .6667, .1111, .2222 }, { .2, .4, .4 } };
		JComponent grid = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				double nw = 118, cw = (getWidth() - nw - 1) / 2d, nights = 76, rh = 29, w = nw + 2 * cw;
				g.setColor(DesignKit.p.tableHeader());
				g.fill(new Rectangle2D.Double(0, 0, w, 2 * rh));
				g.fill(new Rectangle2D.Double(0, 0, nw, 5 * rh));
				g.setFont(DesignKit.font(Font.BOLD, 13f));
				g.setColor(DesignKit.p.text());
				g.drawString(intruder(), 11f, 19.5f);
				for (int r = 0; r < 3; r++) {
					g.setColor(r == 2 ? DesignKit.p.mutedText() : DesignKit.p.text());
					g.drawString(rows[r], 11f, (float) ((r + 2) * rh + 19.5));
				}
				for (int k = 0; k < 2; k++) {
					double x = nw + k * cw;
					CoreMockups.centre(g, k == 0 ? t("absent (7 nights)", "ausente (7 noites)") : t("present (3 nights)", "presente (3 noites)"), DesignKit.font(Font.PLAIN, 13f), DesignKit.p.text(), x + cw / 2, 19.5);
					CoreMockups.centre(g, t("Nights", "Noites"), DesignKit.font(Font.BOLD, 12.5f), DesignKit.p.text(), x + nights / 2, rh + 19.5);
					g.setFont(DesignKit.font(Font.BOLD, 12.5f));
					g.drawString(t("Opinion", "Opinião"), (float) (x + nights + 12), (float) (rh + 19.5));
					for (int r = 0; r < 3; r++) {
						double y = (r + 2) * rh;
						CoreMockups.centre(g, count[k][r], DesignKit.font(Font.PLAIN, 13f), DesignKit.p.text(), x + nights / 2, y + 19.5);
						g.setFont(DesignKit.font(Font.PLAIN, 13f));
						g.setColor(r == 2 ? DesignKit.p.mutedText() : DesignKit.p.text());
						g.drawString(num(op[k][r], 4), (float) (x + nights + 12), (float) y + 19.5f);
						double bx = x + nights + 70, bw = cw - nights - 82;
						g.setColor(DesignKit.p.divider());
						g.fill(new RoundRectangle2D.Double(bx, y + 11, bw, 8, 6, 6));
						if (r == 2) {
							stripes(g, bx, y + 10, bw * op[k][r], 10);
						} else {
							g.setColor(DesignKit.bar(r == k));
							g.fill(new RoundRectangle2D.Double(bx, y + 11, bw * op[k][r], 8, 6, 6));
						}
					}
				}
				g.setColor(DesignKit.p.nodeBorder());
				for (int r = 0; r <= 5; r++) {
					g.fill(new Rectangle2D.Double(0, r * rh, w, 1));
				}
				g.fill(new Rectangle2D.Double(0, 0, 1, 5 * rh));
				for (int k = 0; k < 2; k++) {
					g.fill(new Rectangle2D.Double(nw + k * cw, 0, 1, 5 * rh));
					g.fill(new Rectangle2D.Double(nw + k * cw + nights, rh, 1, 4 * rh));
				}
				g.fill(new Rectangle2D.Double(w, 0, 1, 5 * rh));
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2f));
				g.draw(new Rectangle2D.Double(nw + cw, 3 * rh, nights, rh));
			}
		};
		JComponent ed = editor(t("Table of ", "Tabela de ") + alarm(), 1, new String[] { t("Table", "Tabela"), t("Counts and uncertainty", "Contagens e incerteza") }, new JComponent[] { DesignKit.link(t("Type opinions instead…", "Digitar opiniões…")) }, DesignKit.pref(DesignKit.pad(wrap(grid), 4, 14, 0, 14), 100, 5 * 29 + 6),
				DesignKit.row(0, PlugInKit.quiet(t("Type how often you saw each state. Fewer nights leave more “not known”: 3 nights with an intruder settle less than 7 without.", "Digite quantas vezes viu cada estado. Menos noites deixam mais em “não se sabe”: 3 noites com intruso resolvem menos que 7 sem."), 700)));
		String two = t("absent · present", "ausente · presente");
		List<PlugInKit.Node> nodes = List.of(new PlugInKit.Node("I", intruder(), CH, .5, .22).sub(two), new PlugInKit.Node("A", alarm(), CH, .27, .72).sub(rows[0] + " · " + rows[1]).sel(), new PlugInKit.Node("D", dog(), CH, .73, .72).sub(t("quiet · barks", "quieto · late")));
		JPanel centre = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		centre.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		centre.add(new PlugInKit.Graph(nodes, List.of(new PlugInKit.Arc("I", "A", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("I", "D"))));
		centre.add(ed, BorderLayout.SOUTH);
		JComponent right = CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field(alarm(), ""), g(18), CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), g(8), DesignKit.row(6, DesignKit.chip(rows[0]), DesignKit.chip(rows[1]), DesignKit.push()), g(18), CoreMockups.head(t("Depends on", "Depende de"), null), g(4),
				DesignKit.item(-8, DesignKit.glyph(CH), intruder(), null, false), g(18), CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), g(4), say(t("Made from counts: 10 nights.", "Feita de contagens: 10 noites.")), g(8), left(DesignKit.button(t("Edit table", "Editar tabela"))), g(20),
				DesignKit.note(t("<b>An opinion</b> is a belief in each state, plus the part that your counts are too few to settle (<b>uncertainty</b>).", "<b>Uma opinião</b> é uma crença em cada estado, mais a parte que suas contagens são poucas para resolver (<b>incerteza</b>)."), 172, false));
		return window("intruder.net", 0, smallNodes(new String[] { intruder(), alarm(), dog() }, new String[] { "Intruder", "Alarm", "Dog" }, 1), centre, right, t("3 nodes · 2 arcs · tables made from counts", "3 nós · 2 arcos · tabelas feitas de contagens"));
	}

	static JComponent wrap(JComponent c) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(c);
		return x;
	}

	/** Belief cards whose last line is the part that is not known. */
	static class Opinions extends PlugInKit.Graph {
		Opinions(List<PlugInKit.Node> n, List<PlugInKit.Arc> a) {
			super(n, a);
			cardW = 216;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = DesignKit.aa(g0);
			for (PlugInKit.Node n : nodes) {
				if (n.seen >= 0) {
					continue;
				}
				Rectangle2D r = box(n);
				double bw = Math.max(40, r.getWidth() * .3), bx = r.getMaxX() - bw - 12;
				int best = (Double) n.rows[0][1] > (Double) n.rows[1][1] ? 0 : 1;
				for (int i = 0; i < 3; i++) {
					double v = (Double) n.rows[i][1], y = r.getY() + 33 + i * 19;
					g.setColor(DesignKit.panel());
					g.fill(new Rectangle2D.Double(bx - 1, y + 5, bw + 2, 11));
					g.setColor(DesignKit.p.divider());
					g.fill(new RoundRectangle2D.Double(bx, y + 7, bw, 6, 6, 6));
					if (i == 2) {
						stripes(g, bx, y + 5.5, bw * v, 9);
					} else {
						g.setColor(DesignKit.bar(i == best));
						g.fill(new RoundRectangle2D.Double(bx, y + 7, bw * v, 6, 6, 6));
					}
				}
			}
		}
	}

	static JComponent uncertain() {
		double absent = .20715, present = .35744, unknown = .43540;
		List<PlugInKit.Node> nodes = List.of(
				new PlugInKit.Node("I", intruder(), CH, .5, .24).rows(new Object[] { t("absent", "ausente"), absent }, new Object[] { t("present", "presente"), present }, new Object[] { unknown(), unknown }).sel(),
				new PlugInKit.Node("A", alarm(), CH, .27, .66).rows(new Object[] { t("off", "desligado"), 0. }, new Object[] { t("on", "tocou"), 1. }).seen(1),
				new PlugInKit.Node("D", dog(), CH, .73, .66).rows(new Object[] { t("quiet", "quieto"), .28415 }, new Object[] { t("barks", "late"), .49018 }, new Object[] { unknown(), .22567 }));
		JComponent bar = DesignKit.wide(MebnLearningMockups.draw(TEXT, 62, g -> {
			parts(g, 0, 0, TEXT, 20, absent, present, false);
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			double a = TEXT * absent, b = TEXT * (absent + present);
			g.setColor(DesignKit.p.text());
			g.drawString(t("absent", "ausente"), 0f, 35f);
			g.drawString(DesignKit.percent(absent), 0f, 50f);
			g.setFont(DesignKit.font(Font.BOLD, 12f));
			g.drawString(t("present", "presente"), (float) a + 6, 35f);
			g.drawString(DesignKit.percent(present), (float) a + 6, 50f);
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(unknown(), (float) b + 4, 35f);
			g.drawString(DesignKit.percent(unknown), (float) b + 4, 50f);
		}));
		JComponent right = CoreMockups.inspector(intruder(), DesignKit.strong(t("Is there an intruder?", "Há um intruso?")), g(8), bar, g(10),
				say(t("Between <b>35.7%</b> and <b>79.3%</b>. The alarm went off on only 3 of the 10 nights, so 43.5% stays open.", "Entre <b>35,7%</b> e <b>79,3%</b>. O alarme tocou em só 3 das 10 noites, então 43,5% fica em aberto.")), g(10),
				say(t("A network without counts would say 66.7%, and not how little is behind it.", "Uma rede sem contagens diria 66,7%, sem dizer quão pouco há por trás.")), g(8), quiet(t("More nights make the striped part smaller.", "Mais noites diminuem a parte listrada.")), g(20), DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), g(6),
				CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is absent", "Está ausente"), false), CoreMockups.radio(t("It is present", "Está presente"), false), g(20), CoreMockups.head(t("How it was calculated", "Como foi calculado"), t("Change…", "Mudar…")), g(6),
				pair(null, t("Random tables tried", "Tabelas sorteadas"), t("20,000", "20.000")), pair(null, t("Seed", "Semente"), "1"));
		JLabel key = DesignKit.body(t("Striped: not known, because the counts are few", "Listrado: não se sabe, porque as contagens são poucas"));
		key.setIcon(DesignKit.icon(30, 12, g -> stripes(g, 1, 1, 27, 10)));
		key.setIconTextGap(8);
		return window("intruder.net", 1, beliefSide(nodes, "I"), told(new Opinions(nodes, List.of(new PlugInKit.Arc("I", "A", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("I", "D", PlugInKit.Look.PLAIN, null, true))), key, DesignKit.push()), right,
				t("Alarm observed as on · beliefs with uncertainty (Monte-Carlo SBN)", "Alarme observado como tocou · crenças com incerteza (Monte-Carlo SBN)"));
	}
}
