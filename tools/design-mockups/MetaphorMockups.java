import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/**
 * Mockups for Metaphor, the diagnosis front ends (Medical Metaphor and AFIN; module metaphor, issue #2210), on Core 5.0's window. Run: plug.sh MetaphorMockups metaphor
 * <p>
 * The networks are the examples of the tutorial: Cardio7Final4.net (31 observations, 8 diagnoses, written in Portuguese) and asia.net. Every percentage was calculated by Metaphor 1.3.0's own
 * tree and Core 4.50.0's junction tree for the observations on the screen; the two "only" bars of the Why page are the same network asked with one observation at a time. The names, the groups
 * and the Portuguese sentences are the network's own, shortened where the picture says so; the page's words are translated, the network's are not. asia.net really refuses the two observations of the last English screen.
 */
public class MetaphorMockups {
	static final String HEART = "Cardio7Final4.net";
	static final String DOWN = "Síndrome de Down", ECG = "ECG com padrão de hemibloqueio anterior esquerdo", DSAV = "Defeito do Septo Atrioventricular", EP = "Estenose Pulmonar";

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-start", MetaphorMockups::start);
			s.put("02-observe", () -> observe(false));
			s.put("03-one", () -> observe(true));
			s.put("04-why", MetaphorMockups::why);
			s.put("05-report", MetaphorMockups::report);
			s.put("06-any-network", () -> asia(false));
			s.put("07-impossible", () -> asia(true));
			s.put("08-why-pt", MetaphorMockups::why);
		});
	}

	// ---- start ----

	static JComponent start() {
		JComponent how = MebnLearningMockups.card(DesignKit.section(t("How it works", "Como funciona")), g(10), MebnLearningMockups.draw(1130, 172, MetaphorMockups::story));
		JPanel open = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		open.setLayout(new BorderLayout());
		open.add(DesignKit.column(DesignKit.section(t("Use a diagnosis network", "Usar uma rede de diagnóstico")), g(5),
				PlugInKit.say(t("Any Bayesian network works. If it says which variables are observations and which are diagnoses, they are sorted for you.", "Qualquer rede bayesiana serve. Se ela diz quais variáveis são observações e quais são diagnósticos, elas já vêm separadas."), 1000), g(14),
				DesignKit.row(10, DesignKit.primary(t("Choose a network…", "Escolher uma rede…")), DesignKit.button(t("Use the network in another tab…", "Usar a rede de outra aba…")), DesignKit.push())));
		DesignKit.pad(open, 16, 18, 16, 18);
		JComponent ex = MebnLearningMockups.table(new int[] { 260, 420, 300 }, 38, -1, new String[] { t("Example", "Exemplo"), t("About", "Sobre"), t("What is in it", "O que há nela"), "" },
				new Object[] { "Cardio7Final4", t("Heart conditions present at birth (in Portuguese)", "Doenças do coração presentes ao nascer"), t("31 observations, 8 diagnoses", "31 observações, 8 diagnósticos"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { "asia", t("Lung conditions, the textbook example (in English)", "Doenças do pulmão, o exemplo dos livros (em inglês)"), t("8 variables, not sorted", "8 variáveis, não separadas"), DesignKit.link(t("Open", "Abrir")) });
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.column(DesignKit.text(t("Say what was observed, and see what the network finds likely", "Diga o que foi observado e veja o que a rede acha provável"), Font.BOLD, 22f, DesignKit.p.text()), g(16), DesignKit.wide(open), g(16), ex, g(16), DesignKit.wide(how), g(14),
				DesignKit.caption(t("The numbers come from the network you open. They do not replace a doctor.", "Os números vêm da rede que você abrir. Eles não substituem um médico."))), BorderLayout.NORTH);
		return PlugInKit.app(false, t("Diagnosis", "Diagnóstico"), DesignKit.pad(x, 22, 34, 22, 34), t("Ready.", "Pronto."), null);
	}

	static void story(Graphics2D g) {
		String[] w = { t("1  Say what was observed", "1  Diga o que foi observado"), t("2  See what is likely", "2  Veja o que é provável"), t("3  Ask why", "3  Pergunte por quê") };
		for (int i = 0; i < 3; i++) {
			double x = 6 + i * 390;
			g.setFont(DesignKit.font(Font.BOLD, 13f));
			g.setColor(DesignKit.p.text());
			g.drawString(w[i], (float) x, 16);
			Shape s = new RoundRectangle2D.Double(x, 30, 300, 128, 14, 14);
			g.setColor(DesignKit.p.canvas());
			g.fill(s);
			g.setColor(DesignKit.p.nodeBorder());
			g.setStroke(new BasicStroke(1.2f));
			g.draw(s);
			if (i < 2) {
				DesignKit.arrow(g, x + 318, 94, x + 372, 94, DesignKit.p.accent(), new BasicStroke(2.4f));
			}
		}
		for (int i = 0; i < 3; i++) {
			line(g, 24, 56 + i * 32, 104);
			for (int k = 0; k < 3; k++) {
				boolean on = i == 1 ? k == 0 : k == 2;
				Shape c = new RoundRectangle2D.Double(158 + k * 44, 47 + i * 32, 38, 20, 10, 10);
				g.setColor(on && k == 0 ? DesignKit.alpha(DesignKit.p.evidence(), 60) : DesignKit.panel());
				g.fill(c);
				g.setColor(on && k == 0 ? DesignKit.p.evidence() : DesignKit.p.nodeBorder());
				g.draw(c);
				if (on && k == 0) {
					CoreMockups.check(g, 177, 89);
				}
			}
			line(g, 414, 56 + i * 32, 90);
			bar(g, 528, 53 + i * 32, 150, new double[] { .82, .3, .06 }[i], i == 0);
		}
		CoreMockups.check(g, 812, 62);
		line(g, 828, 58, 100);
		CoreMockups.check(g, 812, 126);
		line(g, 828, 122, 76);
		Shape s = new RoundRectangle2D.Double(998, 74, 72, 40, 12, 12);
		DesignKit.arrow(g, 940, 64, 996, 86, DesignKit.p.arc(), new BasicStroke(1.6f));
		DesignKit.arrow(g, 916, 124, 996, 102, DesignKit.p.arc(), new BasicStroke(1.6f));
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(DesignKit.p.accent());
		g.setStroke(new BasicStroke(2f));
		g.draw(s);
		line(g, 1012, 90, 44);
	}

	static void line(Graphics2D g, double x, double y, double w) {
		g.setColor(DesignKit.outline());
		g.fill(new RoundRectangle2D.Double(x, y, w, 7, 7, 7));
	}

	static void bar(Graphics2D g, double x, double y, double w, double v, boolean top) {
		g.setColor(DesignKit.p.divider());
		g.fill(new RoundRectangle2D.Double(x, y, w, 9, 9, 9));
		g.setColor(DesignKit.bar(top));
		if (v > .0005) {
			g.fill(new RoundRectangle2D.Double(x, y, Math.max(5, w * v), 9, 9, 9));
		}
	}

	// ---- the pieces ----

	static JComponent bar(int on, String file, String line) {
		return DesignKit.row(10, DesignKit.text(file, Font.BOLD, 15f, DesignKit.p.text()), DesignKit.caption(line), DesignKit.gap(1), DesignKit.segments(on, t("Observe", "Observar"), t("Why", "Por quê"), t("Report", "Relatório")), DesignKit.push(), DesignKit.button(t("Clear all", "Limpar tudo")), DesignKit.button(t("Show the network", "Mostrar a rede")),
				DesignKit.button(t("Open another…", "Abrir outra…")));
	}

	/** One observation: its name and its states, with "not known" last. on = the state chosen, or the number of states. */
	static JComponent row(String name, int on, String... states) {
		JPanel x = DesignKit.panel(new BorderLayout(10, 0));
		String[] s = Arrays.copyOf(states, states.length + 1);
		s[states.length] = t("Not known", "Não sei");
		int[] w = new int[s.length];
		int total = 0;
		for (int i = 0; i < s.length; i++) {
			w[i] = i < states.length ? 66 : 84;
			total += w[i] + 5;
		}
		JLabel l = DesignKit.text(name, on < states.length ? Font.BOLD : Font.PLAIN, DesignKit.BODY, DesignKit.p.text());
		x.add(l);
		x.add(MebnLearningMockups.draw(total, 30, g -> {
			double at = 0;
			for (int i = 0; i < s.length; i++) {
				boolean sel = i == on, seen = sel && i < states.length;
				Shape c = new RoundRectangle2D.Double(at + 1, 3, w[i], 24, 12, 12);
				g.setColor(seen ? DesignKit.alpha(DesignKit.p.evidence(), DesignKit.p.isDarkPalette() ? 60 : 34) : sel ? DesignKit.p.tableHeader() : DesignKit.panel());
				g.fill(c);
				g.setColor(seen ? DesignKit.p.evidence() : sel ? DesignKit.outline() : DesignKit.p.nodeBorder());
				g.setStroke(new BasicStroke(seen ? 2f : 1f));
				g.draw(c);
				if (seen) {
					CoreMockups.check(g, at + 14, 15);
				}
				CoreMockups.centre(g, s[i], DesignKit.font(sel ? Font.BOLD : Font.PLAIN, 12f), sel ? DesignKit.p.text() : DesignKit.p.mutedText(), at + w[i] / 2d + (seen ? 8 : 1), 19.5);
				at += w[i] + 5;
			}
		}), BorderLayout.EAST);
		return DesignKit.wide(DesignKit.pad(DesignKit.edge(x, 0, 0, 1, 0), 2, 12, 2, 8));
	}

	static JComponent group(String a, String b, String count) {
		return DesignKit.wide(DesignKit.pad(DesignKit.row(6, DesignKit.caption(a + " ›"), DesignKit.strong(b), DesignKit.push(), DesignKit.caption(count)), 12, 12, 5, 12));
	}

	static JComponent list(JComponent... c) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.column(c), BorderLayout.NORTH);
		return x;
	}

	static final String[] XRAY = { "Raio X mostrando erosão dos arcos costais", "RX com cardiomegalia", "RX com dilatação do tronco pulmonar", "RX com cardiomegalia e sinais de aumento do VE", "RX com hiperfluxo pulmonar", "Coração em bota ao RX" };
	static final String[] HEARTBEAT = { ECG, "ECG com hipertrofia ventricular esquerda", "ECG com sinais de bloqueio do ramo direito", "ECG mostrando crescimento biventricular", "ECG mostrando crescimento VD", "ECG com crescimento VE" };
	static final String[] SOUNDS = { "Estalido meso-sistólico", "Sopro sistólico", "Rolar diastólico de fluxo em área de VE", "Sopro holossistólico em faixa", "Sopro contínuo em região intra-clavicular esquerda", "Estalido sistólico", "Sopro sistólico de ejeção rude em área aórtica", "Sopro sistólico de ejeção rude em área pulmonar",
			"Rolar diastólico de fluxo em área de VD" };

	static String of(int a, int b) {
		return a + t(" of ", " de ") + b;
	}

	/** Groups of the network, with how many are observed, and what was observed so far. */
	static JComponent side(int seen, String sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Observed", "Observado")), DesignKit.push(), DesignKit.caption(of(seen, 31))), g(6)));
		if (seen == 0) {
			c.add(PlugInKit.quiet(t("Nothing yet. What you leave as “Not known” does not count for or against anything.", "Nada ainda. O que fica como “Não sei” não conta a favor nem contra nada."), 214));
		}
		if (seen > 0) {
			c.add(said(DOWN, "Sim"));
		}
		if (seen > 1) {
			c.add(g(4));
			c.add(said(ECG, "Sim"));
		}
		c.addAll(List.of(g(18), DesignKit.section(t("Groups", "Grupos")), g(8), DesignKit.search(t("Find an observation", "Procurar observação")), g(8)));
		Object[][] r = { { 0, "Exames Complementares", null }, { 1, "Raio X", 6 }, { 1, "ECG", 6 }, { 0, "História Clinica", null }, { 1, "Outras Doenças Associadas", 1 }, { 1, "Sintomas", 2 }, { 0, "Exame Físico", null }, { 1, "Ausculta", 11 }, { 1, "Sinais", 5 } };
		for (Object[] o : r) {
			int k = "Outras Doenças Associadas".equals(o[1]) && seen > 0 || "ECG".equals(o[1]) && seen > 1 ? 1 : 0;
			c.add(DesignKit.item(14 * (Integer) o[0], null, (String) o[1], o[2] == null ? null : k + "/" + o[2], o[1].equals(sel)));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static JComponent said(String name, String state) {
		JPanel x = DesignKit.panel(new BorderLayout(8, 0));
		x.add(new JLabel(CoreMockups.seenIcon()), BorderLayout.WEST);
		x.add(DesignKit.column(name.length() > 26 ? PlugInKit.say(name, 176) : DesignKit.body(name), DesignKit.caption(state)));
		x.add(DesignKit.text("×", Font.PLAIN, 17f, DesignKit.p.mutedText()), BorderLayout.EAST);
		return DesignKit.wide(DesignKit.pad(x, 3, 0, 3, 2));
	}

	/** The ranked list: name, probability of being present, what it was before, or null. */
	static JComponent ranking(String sel, Object[]... rows) {
		double top = DesignKit.largest(rows);
		List<JComponent> c = new ArrayList<>();
		for (Object[] r : rows) {
			double v = (Double) r[1];
			boolean first = v >= top - .0002;
			JPanel x = new DesignKit.Rounded(r[0].equals(sel) ? DesignKit.p.selectionFill() : null, null, 8);
			x.setLayout(new BorderLayout());
			x.add(DesignKit.column(DesignKit.row(6, DesignKit.text((String) r[0], first ? Font.BOLD : Font.PLAIN, DesignKit.BODY, DesignKit.p.text()), DesignKit.push(), DesignKit.text(DesignKit.percent(v), first ? Font.BOLD : Font.PLAIN, DesignKit.BODY, DesignKit.p.text())), g(4),
					MebnLearningMockups.draw(256, 11, g -> bar(g, 0, 1, 256, v, first))));
			if (r.length > 2 && r[2] != null) {
				x.add(DesignKit.pad(DesignKit.caption((String) r[2]), 3, 0, 0, 0), BorderLayout.SOUTH);
			}
			c.add(DesignKit.wide(DesignKit.pad(x, 6, 7, 6, 7)));
		}
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	static JComponent right(JComponent... c) {
		return DesignKit.pad(CoreMockups.top(DesignKit.column(c)), 14, 12, 12, 12);
	}

	static JComponent source() {
		return PlugInKit.quiet(t("This is what the example network says. It is not medical advice.", "Isto é o que diz a rede de exemplo. Não é uma orientação médica."), PlugInKit.TEXT);
	}

	static JComponent diagnoses(int seen, String sel, JComponent... more) {
		double[] d = { .0001, .3001, .95 };
		List<Object[]> r = new ArrayList<>();
		Object[] sept = { DSAV, d[seen], seen == 0 ? null : seen == 1 ? t("was <0.1% before this observation", "era <0,1% antes desta observação") : t("was 30.0% before the ECG", "era 30,0% antes do ECG") };
		if (seen > 0) {
			r.add(sept);
		}
		r.add(new Object[] { EP, .3 });
		r.add(new Object[] { "Coarctação da Aorta", .0003 });
		r.add(new Object[] { "Tetralogia de Fallot", .0002 });
		if (seen == 0) {
			r.add(sept);
		}
		for (String s : new String[] { "Comunicação Interatrial", "Comunicação Interventricular", "Persistência do Canal Arterial", "Estenose Aórtica" }) {
			r.add(new Object[] { s, .0001 });
		}
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Diagnoses", "Diagnósticos")), g(2), DesignKit.caption(t("How likely each one is, on its own", "Quão provável é cada um, por si")), g(8), ranking(sel, r.toArray(new Object[0][])), g(12)));
		c.addAll(List.of(more));
		c.addAll(List.of(g(10), source()));
		return right(c.toArray(new JComponent[0]));
	}

	// ---- observe ----

	static JComponent observe(boolean one) {
		List<JComponent> c = new ArrayList<>();
		if (one) {
			c.add(group("História Clinica", "Outras Doenças Associadas", of(1, 1)));
			c.add(row(DOWN, 0, "Sim", "Não"));
			c.add(group("História Clinica", "Sintomas", of(0, 2)));
			c.add(row("Crises de Cianose", 2, "Sim", "Não"));
			c.add(row("Lipotímias", 2, "Sim", "Não"));
			c.add(group("Exame Físico", "Ausculta", of(0, 11)));
			for (String s : SOUNDS) {
				c.add(row(s, 2, "Sim", "Não"));
			}
			c.add(row("B2 com desdobramento fixo", 2, "Sim", "Não"));
			c.add(row("Sopro sistólico de ejeção tipo fluxo aumentado", 2, "Sim", "Não"));
		} else {
			c.add(group("Exames Complementares", "Raio X", of(0, 6)));
			for (String s : XRAY) {
				c.add(row(s, 2, "Sim", "Não"));
			}
			c.add(group("Exames Complementares", "ECG", of(0, 6)));
			for (String s : HEARTBEAT) {
				c.add(row(s, 2, "Sim", "Não"));
			}
			c.add(group("História Clinica", "Outras Doenças Associadas", of(0, 1)));
			c.add(row(DOWN, 2, "Sim", "Não"));
		}
		JComponent r = one ? diagnoses(1, DSAV, DesignKit.wide(DesignKit.button(t("Why this one?", "Por que este?"))), g(12), PlugInKit.say(t("“Estenose Pulmonar” starts at 30% in this network, before anything is observed.", "“Estenose Pulmonar” começa em 30% nesta rede, antes de qualquer observação."), PlugInKit.TEXT))
				: diagnoses(0, null, PlugInKit.say(t("<b>Nothing is observed yet.</b> These are the numbers the network starts from.", "<b>Nada foi observado ainda.</b> Estes são os números de partida da rede."), PlugInKit.TEXT));
		return PlugInKit.app(one, t("Diagnosis: ", "Diagnóstico: ") + "Cardio7Final4", PlugInKit.document(bar(0, HEART, t("31 observations, 8 diagnoses", "31 observações, 8 diagnósticos")), side(one ? 1 : 0, one ? "Outras Doenças Associadas" : "Raio X"), list(c.toArray(new JComponent[0])), r),
				one ? t("1 observed. The diagnoses were updated.", "1 observado. Os diagnósticos foram atualizados.") : t("Nothing observed.", "Nada observado."), null);
	}

	// ---- why ----

	static JComponent effect() {
		Object[][] r = { { t("Nothing observed", "Nada observado"), .0001, false }, { t("Only ", "Só ") + "“" + DOWN + ": Sim”", .3001, false }, { t("Only ", "Só ") + "“" + ECG + ": Sim”", .8, false }, { t("Both, as now", "As duas, como agora"), .95, true } };
		return MebnLearningMockups.draw(640, 112, g -> {
			for (int i = 0; i < 4; i++) {
				double y = i * 28, v = (Double) r[i][1];
				boolean now = (Boolean) r[i][2];
				g.setFont(DesignKit.font(now ? Font.BOLD : Font.PLAIN, 12.5f));
				g.setColor(DesignKit.p.text());
				g.drawString((String) r[i][0], 0, (float) y + 17);
				String s = DesignKit.percent(v);
				g.drawString(s, 452 - g.getFontMetrics().stringWidth(s), (float) y + 17);
				bar(g, 464, y + 8, 176, v, now);
			}
		});
	}

	static JComponent said(String name, String tag, String text, boolean seen) {
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), seen ? DesignKit.p.evidence() : DesignKit.p.nodeBorder(), 9);
		x.setLayout(new BorderLayout());
		JLabel n = DesignKit.strong(name);
		if (seen) {
			n.setIcon(CoreMockups.seenIcon());
			n.setIconTextGap(7);
		}
		x.add(DesignKit.column(DesignKit.row(10, n, DesignKit.push(), DesignKit.chip(tag)), g(4), PlugInKit.say(text, 640)));
		return DesignKit.wide(DesignKit.pad(x, 9, 12, 10, 12));
	}

	static JComponent why() {
		JComponent c = DesignKit.column(DesignKit.text(t("Why “", "Por que “") + DSAV + "”?", Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), g(3), DesignKit.row(12, DesignKit.body(t("The network gives it 95.0%, with your 2 observations.", "A rede dá 95,0%, com suas 2 observações.")), DesignKit.link(t("About this diagnosis", "Sobre este diagnóstico")), DesignKit.push()), g(14),
				DesignKit.section(t("What each observation did", "O que cada observação fez")), g(5), effect(), g(12), DesignKit.section(t("What the network's author wrote about them", "O que o autor da rede escreveu sobre elas")), g(7),
				said(ECG, t("Expected", "Esperado"), "“Freqüentemente há intervalo PR prolongado e o ritmo é sinusal. 50% dos pacientes apresentam crescimento de átrio direito, crescimento de átrio esquerdo, ou ambos.” " + t("(shortened)", "(resumido)"), true), g(8),
				said(DOWN, t("Supports", "Apoia"), "“Cerca de 40% dos pacientes com Sindrome de Down tem doença cardíaca congênita e destes, aproximadamente 40% tem DSAV, geralmente na forma completa.”", true), g(14),
				DesignKit.row(12, DesignKit.section(t("Not observed yet", "Ainda não observado")), DesignKit.link(t("Show 1 more, which speaks against", "Mostrar mais 1, que fala contra")), DesignKit.push()), g(7),
				said("RX com cardiomegalia", t("First sign", "Primeiro sinal"), "“DSAV parcial: Pode ocorrer cardiomegalia, DSAV completo: Cardiomegalia está sempre presente, Artéria pulmonar é proeminente.”", false));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(c, BorderLayout.NORTH);
		return PlugInKit.app(true, t("Diagnosis: ", "Diagnóstico: ") + "Cardio7Final4",
				PlugInKit.document(bar(1, HEART, t("31 observations, 8 diagnoses", "31 observações, 8 diagnósticos")), side(2, null), DesignKit.pad(x, 14, 18, 10, 18), diagnoses(2, DSAV, PlugInKit.say(t("Choose another diagnosis to see why it is likely or not.", "Escolha outro diagnóstico para ver por que ele é provável ou não."), PlugInKit.TEXT))),
				t("2 observed. The network's own sentences are in Portuguese.", "2 observados. As frases da rede são mostradas como o autor as escreveu."), null);
	}

	// ---- report ----

	static JComponent report() {
		JPanel paper = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 3);
		paper.setLayout(new BorderLayout());
		Object[][] r = { { DSAV, .3001 }, { EP, .3 }, { "Coarctação da Aorta", .0003 }, { "Tetralogia de Fallot", .0002 } };
		paper.add(DesignKit.column(DesignKit.text(t("What the network says", "O que a rede diz"), Font.BOLD, 20f, DesignKit.p.text()), g(3), DesignKit.caption(t("Network: Cardio7Final4.net", "Rede: Cardio7Final4.net")), g(16), DesignKit.section(t("Observed", "Observado")), g(6),
				DesignKit.row(8, new JLabel(CoreMockups.seenIcon()), DesignKit.body(DOWN + ":  Sim"), DesignKit.push()), g(4), DesignKit.caption(t("30 other observations are not known.", "Outras 30 observações não são conhecidas.")), g(16), DesignKit.section(t("Diagnoses", "Diagnósticos")), g(4),
				MebnLearningMockups.draw(560, 112, g -> {
					for (int i = 0; i < 4; i++) {
						double y = i * 26, v = (Double) r[i][1];
						g.setFont(DesignKit.font(i < 2 ? Font.BOLD : Font.PLAIN, 13f));
						g.setColor(DesignKit.p.text());
						g.drawString((String) r[i][0], 0, (float) y + 17);
						String s = DesignKit.percent(v);
						g.drawString(s, 330 - g.getFontMetrics().stringWidth(s), (float) y + 17);
						bar(g, 346, y + 8, 200, v, i < 2);
					}
				}), DesignKit.caption(t("4 others below 0.1%.", "Outros 4 abaixo de 0,1%.")), g(16), DesignKit.section(DSAV), g(6),
				PlugInKit.say("“Acomete de 4 a 5% dos pacientes com doença cardíaca congênita. Cerca de 40% dos pacientes com Síndrome de Down têm doença cardíaca congênita e destes, aproximadamente 40% tem DSAV, geralmente na forma completa.<br><br>Classifica-se em parcial e completo.<br><br>a) DSAV Parcial: O anel da valva AV esquerda e direita são separados. […] Os sintomas comumente decorrem da associação com insuficiência da valva AV esquerda ou múltiplos defeitos cardíacos associados […]<br><br>"
						+ "b) DSAV Completo: Defeito septal com componentes interatrial e interventricular; a valva atrioventricular é comum, geralmente regurgitante. […]” " + t("(shortened)", "(resumido)"), 580), g(16),
				DesignKit.caption(t("Calculated from a Bayesian network. This is not medical advice.", "Calculado a partir de uma rede bayesiana. Não é uma orientação médica."))), BorderLayout.NORTH);
		DesignKit.pad(paper, 26, 32, 26, 32);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(paper);
		JComponent opt = right(DesignKit.section(t("What goes in", "O que entra")), g(10), MebnLearningMockups.tick(t("What was observed", "O que foi observado"), true), g(2), MebnLearningMockups.tick(t("The diagnoses, most likely first", "Os diagnósticos, do mais provável"), true), g(2), MebnLearningMockups.tick(t("About the most likely one", "Sobre o mais provável"), true), g(2),
				MebnLearningMockups.tick(t("Why: what each observation did", "Por quê: o que cada observação fez"), false), g(2), MebnLearningMockups.tick(t("What was not observed", "O que não foi observado"), false), g(18), DesignKit.wide(DesignKit.primary(t("Copy", "Copiar"))), g(8), DesignKit.wide(DesignKit.button(t("Save…", "Salvar…"))), g(8),
				DesignKit.wide(DesignKit.button(t("Print…", "Imprimir…"))), g(18), DesignKit.section(t("Come back to this case later", "Voltar a este caso depois")), g(5), PlugInKit.say(t("Save what you observed, without the network. The network file is never changed.", "Salve o que você observou, sem a rede. O arquivo da rede nunca é mudado."), PlugInKit.TEXT), g(8),
				DesignKit.wide(DesignKit.button(t("Save the observations…", "Salvar as observações…"))));
		return PlugInKit.app(true, t("Diagnosis: ", "Diagnóstico: ") + "Cardio7Final4", PlugInKit.document(bar(2, HEART, t("31 observations, 8 diagnoses", "31 observações, 8 diagnósticos")), side(1, null), DesignKit.pad(x, 18, 30, 18, 30), opt), t("1 observed.", "1 observado."), null);
	}

	// ---- any network ----

	static JComponent asia(boolean bad) {
		String[] n = { "Positive X-ray?", "Has bronchitis", "Dyspnoea?", "Visit to Asia?", "Smoker?", "Has lung cancer", "Has tuberculosis", "Tuberculosis or cancer" };
		int[] on = bad ? new int[] { 2, 2, 2, 2, 2, 0, 2, 1 } : new int[] { 0, 2, 0, 2, 2, 2, 2, 2 };
		List<JComponent> c = new ArrayList<>();
		if (bad) {
			JPanel w = new DesignKit.Rounded(DesignKit.p.warningFill(), DesignKit.p.warning(), 9);
			w.setLayout(new BorderLayout());
			JLabel l = DesignKit.strong(t("This does not fit what you observed before", "Isto não combina com o que você já observou"));
			l.setIcon(MebnLearningMockups.warnIcon());
			l.setIconTextGap(8);
			w.add(DesignKit.column(l, g(5), PlugInKit.say(t("In this network, “Tuberculosis or cancer: <b>no</b>” is impossible when “Has lung cancer: <b>yes</b>”. One of them must change.", "Nesta rede, “Tuberculosis or cancer: <b>no</b>” é impossível quando “Has lung cancer: <b>yes</b>”. Uma das duas precisa mudar."), 620), g(10),
					DesignKit.row(8, DesignKit.primary(t("Clear the last one", "Limpar a última")), DesignKit.button(t("Clear “Has lung cancer”", "Limpar “Has lung cancer”")), DesignKit.push())));
			c.add(DesignKit.pad(DesignKit.column(DesignKit.wide(DesignKit.pad(w, 12, 14, 12, 14))), 12, 12, 6, 12));
		}
		c.add(DesignKit.wide(DesignKit.pad(DesignKit.row(6, DesignKit.strong(t("All variables", "Todas as variáveis")), DesignKit.push(), DesignKit.caption(of(2, 8))), 12, 12, 5, 12)));
		for (int i = 0; i < 8; i++) {
			c.add(row(n[i], on[i], "yes", "no"));
		}
		if (!bad) {
			c.add(DesignKit.pad(DesignKit.column(PlugInKit.quiet(t("The names and the states are the network's own.", "Os nomes e os estados são os da própria rede."), 600)), 12, 12, 4, 12));
		}
		JComponent s = CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section(t("Observed", "Observado")), DesignKit.push(), DesignKit.caption(of(2, 8))), g(6), said(bad ? n[5] : n[0], "yes"), g(4), said(bad ? n[7] : n[2], bad ? "no" : "yes"), g(18), DesignKit.section(t("What do you want to know?", "O que você quer saber?")), g(8),
				MebnLearningMockups.radio(t("Everything not observed", "Tudo o que não foi observado"), true), g(3), MebnLearningMockups.radio(t("Only the ones I choose…", "Só as que eu escolher…"), false), g(8),
				PlugInKit.quiet(t("This network does not say which variables are diagnoses, so all of them are listed.", "Esta rede não diz quais variáveis são diagnósticos, então todas aparecem."), 214)));
		JComponent r = bad ? right(DesignKit.section(t("How likely is “yes”", "Quão provável é “yes”")), g(10), PlugInKit.say(t("<b>No numbers yet.</b> The network can't answer until the two observations fit together.", "<b>Ainda sem números.</b> A rede só responde quando as duas observações combinarem."), PlugInKit.TEXT), g(10),
				PlugInKit.quiet(t("It may also be a gap in the network: a case its author did not think of.", "Também pode ser uma falha da rede: um caso em que o autor não pensou."), PlugInKit.TEXT), g(12), DesignKit.wide(DesignKit.button(t("Look at the network…", "Ver a rede…"))))
				: right(DesignKit.section(t("How likely is “yes”", "Quão provável é “yes”")), g(2), DesignKit.caption(t("With 2 observations", "Com 2 observações")), g(8),
						ranking(null, new Object[] { "Smoker?", .7856, t("was 50.0% with nothing observed", "era 50,0% sem nada observado") }, new Object[] { "Tuberculosis or cancer", .7287, t("was 6.5%", "era 6,5%") }, new Object[] { "Has bronchitis", .6819, t("was 45.0%", "era 45,0%") }, new Object[] { "Has lung cancer", .6213, t("was 5.5%", "era 5,5%") },
								new Object[] { "Has tuberculosis", .1139, t("was 1.0%", "era 1,0%") }, new Object[] { "Visit to Asia?", .014, t("was 1.0%", "era 1,0%") }), g(12), source());
		return PlugInKit.app(true, t("Diagnosis: ", "Diagnóstico: ") + "asia", PlugInKit.document(bar(0, "asia.net", t("8 variables", "8 variáveis")), s, list(c.toArray(new JComponent[0])), r), bad ? t("2 observations that can't both be true.", "2 observações que não podem ser verdadeiras juntas.") : t("2 observed.", "2 observados."), null);
	}
}
