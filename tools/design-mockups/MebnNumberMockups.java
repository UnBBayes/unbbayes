import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Numbers in the MEBN editor 2.0 ({@code docs/design/mebn-editor-2.md}, #4151): the screens 23 to 29 of {@link MebnEditor2Mockups}, which paints
 * them. Never shipped. The model and the readings are the repository's {@code examples/mebn/ServerRoom}. The answers are what MEBN 1.26.0
 * with UnBBayes 4.53.0 gives, with Reading(S3) = 29.3 added; {@link #STEPS} repeats its calculation for the curve and for the chance of 30 °C or
 * more, which it doesn't print. Illustrative: the three states that Temperature has in {@link #question}, the own end 25 of a step, and the script
 * and the five sensors of {@link #tooLarge}; its numbers are those of the engine's message for them.
 */
final class MebnNumberMockups {

	private static final DesignKit.Kind R = DesignKit.Kind.RESIDENT, I = DesignKit.Kind.INPUT, C = DesignKit.Kind.CONTEXT, V = DesignKit.Kind.VARIABLE;

	private MebnNumberMockups() {
	}

	private static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	/** Every number on the screen is written as the language writes it. */
	private static String n(String number) {
		return DesignKit.pt ? number.replace('.', ',') : number;
	}

	private static MebnEditor2Mockups.Doc doc(int observations) {
		return new MebnEditor2Mockups.Doc("ServerRoom — ServerRoom.ubf", t("Knowledge base: ", "Base: ") + observations + t(" observations", " observações"), null, null);
	}

	private static String loaded(int observations) {
		return t("Knowledge base loaded: 7 entities, " + observations + " observations.", "Base de conhecimento carregada: 7 entidades, " + observations + " observações.");
	}

	// ---- the model ----

	private static JComponent node(String name, boolean number, String selected) {
		return DesignKit.item(24, number ? MebnEditor2Mockups.bellIcon() : DesignKit.glyph(R), name, null, name.equals(selected));
	}

	/** The side bar with all nodes that the example defines. */
	private static JComponent model(String selected, boolean temperatureIsNumber) {
		return MebnEditor2Mockups.side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "ServerRoom", "4 MFrags", false),
				MebnEditor2Mockups.fold("Location_MFrag", false, false), MebnEditor2Mockups.fold("Room_MFrag", true, false), node("Cooling(r)", false, selected), node("Temperature(r)", temperatureIsNumber, selected),
				MebnEditor2Mockups.fold("Reading_MFrag", true, false), node("Reading(s)", true, selected), DesignKit.item(24, DesignKit.glyph(I), "Temperature(r)", null, false), DesignKit.item(24, DesignKit.glyph(C), "r = Location(s)", null, false),
				MebnEditor2Mockups.fold("Alarm_MFrag", true, false), node("Alarm(r)", false, selected), DesignKit.item(24, DesignKit.glyph(I), "Reading(s)", null, false), DesignKit.item(24, DesignKit.glyph(C), "r = Location(s)", null, false)));
	}

	private static String range() {
		return t("-50 to 150 °C", "-50 a 150 °C");
	}

	private static JComponent reading() {
		return MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("ServerRoom", "Reading_MFrag", t("1 resident · 1 input · 1 context node · 2 variables", "1 residente · 1 entrada · 1 nó de contexto · 2 variáveis"),
				List.of(new MebnEditor2Mockups.N("s", V, "isA(s, Sensor)", null, 250, 135), new MebnEditor2Mockups.N("r", V, "isA(r, Room)", null, 460, 135), new MebnEditor2Mockups.N("c", C, "r = Location(s)", null, 355, 215),
						new MebnEditor2Mockups.N("t", I, "Temperature(r)", t("from Room_MFrag", "de Room_MFrag"), 355, 320), new MebnEditor2Mockups.N("Reading", R, "Reading(s)", range(), 355, 440)),
				new String[][] { { "t", "Reading" } }, "Reading"));
	}

	private static JComponent wrong(JComponent field) {
		field.putClientProperty("JComponent.outline", DesignKit.p.warning());
		return field;
	}

	private static JComponent small(String value, int w) {
		return DesignKit.fixed(DesignKit.field(value, ""), w);
	}

	private static JComponent radio(String name, boolean on) {
		JRadioButton b = new JRadioButton(name, on);
		b.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		return b;
	}

	private static JComponent quiet(String text) {
		return DesignKit.wrapped(text, 186, DesignKit.CAPTION, DesignKit.p.mutedText());
	}

	private static JComponent problem(String text) {
		return DesignKit.wrapped(text, 186, 12.5f, DesignKit.p.warning());
	}

	private static JComponent inspector(boolean number, String title, JComponent... parts) {
		JComponent x = MebnEditor2Mockups.inspector(R, title, parts);
		if (number) {
			sign(x);
		}
		return x;
	}

	/** Puts Core's curve sign in the title of an inspector. */
	private static boolean sign(Container c) {
		for (Component each : c.getComponents()) {
			if (each instanceof JLabel && ((JLabel) each).getIcon() != null) {
				((JLabel) each).setIcon(MebnEditor2Mockups.bellIcon());
				return true;
			}
			if (each instanceof Container && sign((Container) each)) {
				return true;
			}
		}
		return false;
	}

	/** 23: what kind of values a node has, with the fields of a number. The highest value was typed wrongly. */
	static JComponent values() {
		JCheckBox whole = new JCheckBox(t("Whole numbers only", "Só números inteiros"));
		whole.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		JComponent page = inspector(true, t("Values", "Valores"), DesignKit.row(6, DesignKit.link("‹ Reading(s)"), DesignKit.push()), DesignKit.gap(12), DesignKit.strong(t("Values", "Valores")), DesignKit.gap(6),
				radio(t("A list of states", "Uma lista de estados"), false), radio(t("True or false", "Verdadeiro ou falso"), false), radio(t("Entities of a type", "Entidades de um tipo"), false), radio(t("A number", "Um número"), true), DesignKit.gap(14),
				DesignKit.row(8, DesignKit.fixed(DesignKit.caption(t("Lowest", "Mínimo")), 72), DesignKit.fixed(DesignKit.caption(t("Highest", "Máximo")), 72), DesignKit.fixed(DesignKit.caption(t("Unit", "Unidade")), 72), DesignKit.push()), DesignKit.gap(3),
				DesignKit.row(8, small("-50", 72), wrong(small("15o", 72)), small("°C", 72), DesignKit.push()), DesignKit.gap(5), problem(t("Type a number. Until then the highest value stays 150.", "Digite um número. Até lá, o máximo continua 150.")), DesignKit.gap(8),
				quiet(t("Leave one empty if there is no limit.", "Deixe vazio se não houver limite.")), DesignKit.gap(8), DesignKit.row(0, whole, DesignKit.push()));
		return MebnEditor2Mockups.editor(doc(7), 0, model("Reading(s)", true), reading(), page, loaded(7));
	}

	/** 24: what a node with states loses when it becomes a number. */
	static JComponent question() {
		JComponent canvas = MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("ServerRoom", "Room_MFrag", t("2 residents · 1 variable", "2 residentes · 1 variável"),
				List.of(new MebnEditor2Mockups.N("r", V, "isA(r, Room)", null, 355, 135), new MebnEditor2Mockups.N("c", R, "Cooling(r)", "works · broken", 355, 240), new MebnEditor2Mockups.N("t", R, "Temperature(r)", "cold · normal · hot", 355, 390)),
				new String[][] { { "c", "t" } }, "t"));
		JComponent page = inspector(false, t("Values", "Valores"), DesignKit.row(6, DesignKit.link("‹ Temperature(r)"), DesignKit.push()), DesignKit.gap(12), DesignKit.strong(t("Values", "Valores")), DesignKit.gap(6),
				radio(t("A list of states", "Uma lista de estados"), true), radio(t("True or false", "Verdadeiro ou falso"), false), radio(t("Entities of a type", "Entidades de um tipo"), false), radio(t("A number", "Um número"), false));
		JComponent base = MebnEditor2Mockups.editor(doc(6), 0, model("Temperature(r)", false), canvas, page, loaded(6));
		JPanel dlg = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		dlg.setBorder(BorderFactory.createLineBorder(DesignKit.outline()));
		dlg.add(DesignKit.pad(DesignKit.column(DesignKit.section(t("Make Temperature a number?", "Transformar Temperature em número?")), DesignKit.gap(10), line(t("Its 3 states go away: cold, normal, hot.", "Os 3 estados são apagados: cold, normal, hot.")),
				line(t("Its table goes away: a script with 2 cases.", "A tabela é apagada: um script com 2 casos.")), line(t("1 observation goes away too: Temperature(R1) = hot.", "1 observação também é apagada: Temperature(R1) = hot.")),
				line(t("These tables may use its states and need a look: Reading.", "Estas tabelas podem usar os estados e precisam ser conferidas: Reading.")), DesignKit.gap(4), DesignKit.strong(t("Undo brings everything back.", "Desfazer traz tudo de volta."))), 16, 18, 10, 18));
		dlg.add(DesignKit.pad(DesignKit.edge(DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Make it a number", "Transformar em número")), DesignKit.primary(t("Keep the states", "Manter os estados"))), 1, 0, 0, 0), 12, 18, 14, 18), BorderLayout.SOUTH);
		return MebnEditor2Mockups.over(base, dlg, (MebnEditor2Mockups.W - 500) / 2, (MebnEditor2Mockups.H - 232) / 2, 500, 232, true);
	}

	private static JComponent line(String text) {
		return DesignKit.pad(DesignKit.body(text), 0, 0, 7, 0);
	}

	/** 25: the steps in which a number is calculated, and the values where one always ends. */
	static JComponent accuracy() {
		JComponent page = inspector(true, t("Accuracy", "Precisão"), DesignKit.row(6, DesignKit.link("‹ Reading(s)"), DesignKit.push()), DesignKit.gap(12), DesignKit.caption(t("Steps", "Passos")), DesignKit.gap(3), DesignKit.row(8, small("32", 72), DesignKit.body(t("the usual number", "o número usual")), DesignKit.push()), DesignKit.gap(6),
				quiet(t("UnBBayes calculates with numbers in steps, like a ruler. With more steps, the answers are closer and take longer. When an answer needs more steps, it says so.", "O UnBBayes calcula números em passos, como em uma régua. Com mais passos, a resposta fica mais próxima e demora mais. Quando uma resposta precisa de mais passos, ela avisa.")), DesignKit.gap(16),
				DesignKit.strong(t("A step always ends at", "Um passo sempre termina em")), DesignKit.gap(6), end("25 °C", null), DesignKit.gap(4), end("30 °C", t("for Alarm(r)", "para Alarm(r)")), DesignKit.gap(8),
				DesignKit.row(8, small("", 72), DesignKit.body("°C"), DesignKit.button(t("Add", "Adicionar")), DesignKit.push()), DesignKit.gap(6), quiet(t("30 stays while the table of Alarm(r) compares with it.", "30 fica enquanto a tabela de Alarm(r) comparar com ele.")), DesignKit.gap(16),
				quiet(t("The other steps are chosen when you ask a question, where the values are likely. A number that was observed needs no steps.", "Os outros passos são escolhidos quando você pergunta, onde os valores são prováveis. Um número observado não precisa de passos.")));
		return MebnEditor2Mockups.editor(doc(7), 0, model("Reading(s)", true), reading(), page, loaded(7));
	}

	/** @param why the node that needs this end; null for one that the user added, which can be removed */
	private static JComponent end(String value, String why) {
		DesignKit.Rounded x = new DesignKit.Rounded(DesignKit.p.canvas(), DesignKit.p.nodeBorder(), 8);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.row(8, DesignKit.strong(value), DesignKit.push(), why == null ? DesignKit.link(t("Remove", "Remover")) : DesignKit.caption(why)));
		return DesignKit.wide(DesignKit.pad(x, 6, 10, 6, 10));
	}

	/** 26: a measured value goes in with its unit beside the field. */
	static JComponent finding() {
		JComponent side = MebnEditor2Mockups.side(3, DesignKit.column(DesignKit.search(t("Filter evidence", "Filtrar evidências")), DesignKit.gap(8), DesignKit.item(0, DesignKit.glyph(R), "Alarm(r)", "", false), DesignKit.item(0, DesignKit.glyph(R), "Cooling(r)", "", false),
				DesignKit.item(0, DesignKit.glyph(R), "Location(s)", "5", false), DesignKit.item(0, MebnEditor2Mockups.bellIcon(), "Reading(s)", "2", true), DesignKit.item(0, MebnEditor2Mockups.bellIcon(), "Temperature(r)", "", false)));
		JComponent page = inspector(true, "Reading(s)", MebnEditor2Mockups.head(t("Evidence", "Evidências"), null), DesignKit.gap(6), MebnEditor2Mockups.known("S1", n("28.4 °C")), DesignKit.gap(4), MebnEditor2Mockups.known("S2", n("27.1 °C")), DesignKit.gap(20),
				MebnEditor2Mockups.head(t("Add an observation", "Adicionar observação"), null), DesignKit.gap(8), DesignKit.caption("s · Sensor"), DesignKit.gap(3), DesignKit.combo("S3"), DesignKit.gap(10), DesignKit.caption(t("Value", "Valor")), DesignKit.gap(3),
				DesignKit.row(8, small(n("29.3"), 96), DesignKit.body("°C"), DesignKit.push()), DesignKit.gap(5), quiet(t("From -50 to 150 °C.", "De -50 a 150 °C.")), DesignKit.gap(12), DesignKit.row(8, DesignKit.primary(t("Add", "Adicionar")), DesignKit.push()));
		return MebnEditor2Mockups.editor(doc(7), 0, side, reading(), page, loaded(7));
	}

	// ---- the answer ----

	/** Broken and working cooling before any evidence: probability, average and standard deviation of the temperature. */
	private static final double[][] CASES = { { .1, 30, 3 }, { .9, 22, 2 } };

	/** What the engine calculates: 64 steps with the same probability before evidence, and three readings that see the average of each step. */
	private static final double[][] STEPS = steps(28.4, 27.1, 29.3);

	private static double below(double x, double[] c) {
		double z = (x - c[1]) / c[2], k = 1 / (1 + .2316419 * Math.abs(z));
		double tail = Math.exp(-z * z / 2) / Math.sqrt(2 * Math.PI) * k * (.319381530 + k * (-.356563782 + k * (1.781477937 + k * (-1.821255978 + k * 1.330274429))));
		return z > 0 ? 1 - tail : tail;
	}

	/** @return for each step: its two ends, and the belief in it together with each case */
	private static double[][] steps(double... seen) {
		double[] ends = new double[65];
		ends[0] = 5;
		ends[64] = 50;
		for (int i = 1; i < 64; i++) {
			double lo = 5, hi = 50;
			for (int k = 0; k < 60; k++) {
				double mid = (lo + hi) / 2, p = CASES[0][0] * below(mid, CASES[0]) + CASES[1][0] * below(mid, CASES[1]);
				if (p < i / 64.) {
					lo = mid;
				} else {
					hi = mid;
				}
			}
			ends[i] = lo;
		}
		double[][] out = new double[64][];
		double all = 0;
		for (int i = 0; i < 64; i++) {
			double weight = 0, sum = 0;
			for (int k = 0; k < 200; k++) {
				double x = ends[i] + (ends[i + 1] - ends[i]) * (k + .5) / 200, p = density(x, CASES[0]) + density(x, CASES[1]);
				weight += p;
				sum += p * x;
			}
			double fit = 1;
			for (double y : seen) {
				fit *= Math.exp(-Math.pow((y - sum / weight) / 2, 2) / 2);
			}
			out[i] = new double[] { ends[i], ends[i + 1], fit * CASES[0][0] * (below(ends[i + 1], CASES[0]) - below(ends[i], CASES[0])), fit * CASES[1][0] * (below(ends[i + 1], CASES[1]) - below(ends[i], CASES[1])) };
			all += out[i][2] + out[i][3];
		}
		for (double[] s : out) {
			s[2] /= all;
			s[3] /= all;
		}
		return out;
	}

	private static double density(double x, double[] c) {
		return c[0] / c[2] * Math.exp(-Math.pow((x - c[1]) / c[2], 2) / 2);
	}

	/** @return the height of the curve at x, without the jumps at the ends of the steps, as Core draws it */
	private static double height(double x) {
		double y = 0;
		for (int k = 0; k < 2; k++) {
			double fit = 1;
			for (double r : new double[] { 28.4, 27.1, 29.3 }) {
				fit *= Math.exp(-Math.pow((r - x) / 2, 2) / 2);
			}
			y += fit * density(x, CASES[k]);
		}
		return y;
	}

	/** The curve of Temperature(R1) from 22 to 34 °C, with a mark at its average. */
	private static void curve(Graphics2D g, Rectangle2D r) {
		double lo = 22, hi = 34, top = 0;
		for (double x = lo; x < hi; x += .05) {
			top = Math.max(top, height(x));
		}
		Path2D c = new Path2D.Double();
		c.moveTo(r.getX(), r.getMaxY());
		for (int i = 0; i <= 160; i++) {
			c.lineTo(r.getX() + r.getWidth() * i / 160, r.getMaxY() - r.getHeight() * height(lo + (hi - lo) * i / 160) / top);
		}
		c.lineTo(r.getMaxX(), r.getMaxY());
		g.setColor(DesignKit.alpha(DesignKit.p.accent(), DesignKit.p.isDarkPalette() ? 80 : 50));
		g.fill(c);
		g.setColor(DesignKit.p.accent());
		g.setStroke(new BasicStroke(1.8f));
		g.draw(c);
		g.setColor(DesignKit.outline());
		g.fill(new Rectangle2D.Double(r.getX(), r.getMaxY(), r.getWidth(), 1));
		g.setColor(DesignKit.p.text());
		g.fill(new Rectangle2D.Double(r.getX() + r.getWidth() * (28.01 - lo) / (hi - lo) - 1, r.getMaxY() - 9, 2, 13));
	}

	/** @param align -1 starts at x, 0 is centred on it, 1 ends there */
	private static void words(Graphics2D g, String s, double x, double y, int style, float size, Color c, int align) {
		g.setFont(DesignKit.font(style, size));
		g.setColor(c);
		g.drawString(s, (float) (x - (align + 1) * g.getFontMetrics().stringWidth(s) / 2.), (float) y);
	}

	private static void card(Graphics2D g, Rectangle2D r, String name, Color line, float width) {
		g.setColor(DesignKit.p.shadow());
		g.fill(new RoundRectangle2D.Double(r.getX() + 1, r.getY() + 3, r.getWidth(), r.getHeight(), 16, 16));
		RoundRectangle2D s = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 16, 16);
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(line);
		g.setStroke(new BasicStroke(width));
		g.draw(s);
		words(g, name, r.getX() + 12, r.getY() + 20, Font.BOLD, 12.5f, DesignKit.p.text(), -1);
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(r.getX() + 1, r.getY() + 30, r.getWidth() - 2, 1));
	}

	private static void tick(Graphics2D g, double x, double y) {
		g.setColor(DesignKit.p.evidence());
		g.fill(new Ellipse2D.Double(x - 6.5, y - 6.5, 13, 13));
		g.setColor(DesignKit.panel());
		g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		Path2D p = new Path2D.Double();
		p.moveTo(x - 3, y + .2);
		p.lineTo(x - .8, y + 2.4);
		p.lineTo(x + 3.2, y - 2.2);
		g.draw(p);
	}

	/** 27: what three readings say about the temperature of a room. */
	static JComponent beliefs() {
		double broken = 0, from30 = 0, average = 0;
		for (double[] s : STEPS) {
			broken += s[2];
			for (int k = 0; k < 2; k++) {
				double all = below(s[1], CASES[k]) - below(s[0], CASES[k]);
				if (s[1] > 30 && all > 0) {
					from30 += s[2 + k] * (below(s[1], CASES[k]) - below(Math.max(30, s[0]), CASES[k])) / all;
				}
				average += s[2 + k] * (s[0] + s[1]) / 2;
			}
		}
		// the engine's own answer: 0.727295 and 28.0095
		if (Math.abs(broken - .727295) > 2e-4 || Math.abs(average - 28.0095) > .02) {
			throw new IllegalStateException("not the engine's answer: " + broken + ", " + average);
		}
		double cooling = broken;
		JComponent net = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				double mid = getWidth() / 2.;
				Rectangle2D cool = new Rectangle2D.Double(mid - 105, 50, 210, 76), temp = new Rectangle2D.Double(mid - 125, 200, 250, 128);
				DesignKit.arrow(g, mid, cool.getMaxY(), mid, temp.getY(), DesignKit.p.arc(), new BasicStroke(1.7f));
				String[][] seen = { { "Reading(S1)", "28.4 °C" }, { "Reading(S2)", "27.1 °C" }, { "Reading(S3)", "29.3 °C" } };
				for (int i = 0; i < 3; i++) {
					Rectangle2D r = new Rectangle2D.Double(mid - 303 + i * 211, 420, 184, 62);
					double[] s = DesignKit.leave(temp, r.getCenterX(), r.getCenterY()), d = DesignKit.leave(r, temp.getCenterX(), temp.getCenterY());
					DesignKit.arrow(g, s[0], s[1], d[0], d[1], DesignKit.p.arc(), new BasicStroke(1.7f));
					card(g, r, seen[i][0], DesignKit.p.evidence(), 2.2f);
					tick(g, r.getMaxX() - 17, r.getY() + 15.5);
					words(g, t("observed", "observado"), r.getX() + 12, r.getY() + 50, Font.PLAIN, 12f, DesignKit.p.mutedText(), -1);
					words(g, n(seen[i][1]), r.getMaxX() - 12, r.getY() + 50, Font.BOLD, 13f, DesignKit.p.text(), 1);
				}
				DesignKit.beliefCard(g, cool.getX(), cool.getY(), cool.getWidth(), "Cooling(R1)", new Object[][] { { "works", 1 - cooling }, { "broken", cooling } }, false, false);
				words(g, "≈", cool.getMaxX() - 12, cool.getY() + 20, Font.PLAIN, 12f, DesignKit.p.mutedText(), 1);
				card(g, temp, "Temperature(R1)", DesignKit.p.accent(), 2.4f);
				words(g, "≈", temp.getMaxX() - 12, temp.getY() + 20, Font.PLAIN, 12f, DesignKit.p.mutedText(), 1);
				Rectangle2D plot = new Rectangle2D.Double(temp.getX() + 12, temp.getY() + 40, temp.getWidth() - 24, 58);
				curve(g, plot);
				words(g, "22", plot.getX(), temp.getMaxY() - 11, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
				words(g, "34", plot.getMaxX(), temp.getMaxY() - 11, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
				words(g, t("average ", "média ") + n("28.0 °C"), mid, temp.getMaxY() - 11, Font.BOLD, 12f, DesignKit.p.text(), 0);
				MebnEditor2Mockups.zoom(g, getWidth() - 20, getHeight() - 16);
				g.dispose();
			}
		};
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(8, DesignKit.body(t("Show", "Mostrar")), DesignKit.fixed(DesignKit.combo(t("All nodes", "Todos os nós")), 210), DesignKit.caption(t("5 nodes", "5 nós")), DesignKit.push(), DesignKit.button(t("Save network…", "Salvar rede…")),
				DesignKit.button(t("Save as picture…", "Salvar como imagem…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 7, 14, 7, 14);
		JPanel centre = DesignKit.panel(new BorderLayout());
		centre.add(tools, BorderLayout.NORTH);
		centre.add(net);

		JPanel left = DesignKit.panel(new BorderLayout());
		String coolingNow = "broken ≈ " + DesignKit.percent(cooling);
		left.add(DesignKit.pad(DesignKit.column(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("3")), DesignKit.gap(8), DesignKit.caption(t("From the knowledge base", "Da base de conhecimento")), DesignKit.gap(2),
				MebnEditor2Mockups.seen("Reading(S1)", n("28.4 °C"), false), MebnEditor2Mockups.seen("Reading(S2)", n("27.1 °C"), false), MebnEditor2Mockups.seen("Reading(S3)", n("29.3 °C"), false), DesignKit.gap(18), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8),
				DesignKit.search(t("Filter 5 nodes", "Filtrar 5 nós")), DesignKit.gap(6), DesignKit.item(-4, null, "Cooling(R1)", coolingNow, false), DesignKit.item(-4, MebnEditor2Mockups.bellIcon(), "Temperature(R1)", n("≈ 28.0 °C"), true)), 14, 12, 10, 12));

		JComponent big = DesignKit.wide(MebnLearningMockups.draw(254, 112, g -> {
			curve(g, new Rectangle2D.Double(0, 4, 254, 84));
			words(g, "22", 0, 105, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, "34 °C", 254, 105, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
		}));
		JComponent answer = inspector(true, t("Answer", "Resposta"), DesignKit.section("Temperature(R1)"), DesignKit.gap(8), big, DesignKit.gap(4), quiet(t("The curve shows only 22 to 34 °C.", "A curva mostra só de 22 a 34 °C.")), DesignKit.gap(8),
				DesignKit.wrapped(t("The average is <b>28.0 °C</b>. In 9 of 10 cases it is between 26 and 30 °C.", "A média é <b>28,0 °C</b>. Em 9 de cada 10 casos, fica entre 26 e 30 °C."), 190, DesignKit.BODY, DesignKit.p.text()), DesignKit.gap(10),
				DesignKit.row(6, DesignKit.body(t("Chance of", "Chance de")), small("30", 44), DesignKit.body(t("°C or more", "°C ou mais")), DesignKit.push(), DesignKit.strong(DesignKit.percent(from30))), DesignKit.gap(14),
				DesignKit.row(8, DesignKit.button(t("Ask again…", "Perguntar de novo…")), DesignKit.button(t("Copy", "Copiar")), DesignKit.push()), DesignKit.gap(16),
				MebnEditor2Mockups.head(t("What do you know about it?", "O que você já sabe?"), null), DesignKit.gap(3), DesignKit.row(0, DesignKit.link(t("Add an observation…", "Adicionar observação…")), DesignKit.push()), DesignKit.gap(16),
				MebnEditor2Mockups.head(t("Depends on", "Depende de"), t("Open its MFrag", "Abrir a MFrag")), DesignKit.gap(4), DesignKit.item(-8, null, "Cooling(R1)", coolingNow, false), DesignKit.gap(12),
				MebnEditor2Mockups.head(t("≈ Close, not exact", "≈ Próximo, não exato"), t("Accuracy…", "Precisão…")), DesignKit.gap(3),
				quiet(t("Reading(S2) uses the value of Temperature(R1) in a formula. UnBBayes calculates it in 64 steps.", "Reading(S2) usa o valor de Temperature(R1) em uma fórmula. O UnBBayes o calcula em 64 passos.")));
		return MebnEditor2Mockups.editor(doc(8), 2, left, centre, answer, t("Built from 8 observations: 5 nodes, 4 arcs.", "Construída com 8 observações: 5 nós, 4 arcos."));
	}

	// ---- a question that doesn't fit ----

	private static JComponent alarm(boolean docked) {
		return MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("ServerRoom", "Alarm_MFrag", docked ? "" : t("1 resident · 1 input · 1 context node · 2 variables", "1 residente · 1 entrada · 1 nó de contexto · 2 variáveis"),
				docked ? List.of(new MebnEditor2Mockups.N("c", C, "r = Location(s)", null, 560, 125), new MebnEditor2Mockups.N("s", I, "Reading(s)", t("from Reading_MFrag", "de Reading_MFrag"), 330, 125), new MebnEditor2Mockups.N("a", R, "Alarm(r)", "true · false", 330, 225))
						: List.of(new MebnEditor2Mockups.N("s", V, "isA(s, Sensor)", null, 250, 135), new MebnEditor2Mockups.N("r", V, "isA(r, Room)", null, 460, 135), new MebnEditor2Mockups.N("c", C, "r = Location(s)", null, 355, 215),
								new MebnEditor2Mockups.N("i", I, "Reading(s)", t("from Reading_MFrag", "de Reading_MFrag"), 355, 320), new MebnEditor2Mockups.N("a", R, "Alarm(r)", "true · false", 355, 440)),
				new String[][] { { docked ? "s" : "i", "a" } }, "a"));
	}

	/** 28: the table of a question is too large, and fewer steps are enough. */
	static JComponent tooLarge() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), DesignKit.gap(6), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(6)));
		for (String s : new String[] { "Alarm(r)", "Cooling(r)", "Location(s)", "Reading(s)", "Temperature(r)" }) {
			c.add(DesignKit.item(0, s.startsWith("R") || s.startsWith("T") ? MebnEditor2Mockups.bellIcon() : DesignKit.glyph(R), s, null, s.startsWith("Alarm")));
		}
		String cells = String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%,d", 2L << 25), limit = String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%,d", 1L << 22);
		c.addAll(List.of(DesignKit.gap(16), DesignKit.strong(t("For which entities?", "Para quais entidades?")), DesignKit.gap(8), DesignKit.caption("r · Room"), DesignKit.gap(3), DesignKit.combo("R1"), DesignKit.gap(14),
				DesignKit.note(t("<b>The table of Alarm(R1) would have " + cells + " numbers, and the limit is " + limit + ".</b> Its formula uses 5 numbers that nobody observed: Reading(S1), Reading(S2), Reading(S3), Reading(S4), Reading(S5).",
						"<b>A tabela de Alarm(R1) teria " + cells + " números, e o limite é " + limit + ".</b> Sua fórmula usa 5 números que ninguém observou: Reading(S1), Reading(S2), Reading(S3), Reading(S4), Reading(S5)."), 178, true),
				DesignKit.gap(10), DesignKit.wrapped(t("What helps: observe one of them, or give Reading 16 steps in place of 32. With fewer steps, the answer is less close. Undo brings the 32 back.", "O que ajuda: observar um deles, ou dar 16 passos a Reading no lugar de 32. Com menos passos, a resposta fica menos próxima. Desfazer traz os 32 de volta."), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(10),
				DesignKit.row(8, DesignKit.primary(t("Use 16 steps and ask", "Usar 16 passos e perguntar")), DesignKit.push()), DesignKit.gap(10), DesignKit.row(0, DesignKit.link(t("Add an observation…", "Adicionar observação…")), DesignKit.push()), DesignKit.gap(8), DesignKit.row(0, DesignKit.link(t("Show details", "Mostrar detalhes")), DesignKit.push())));
		return MebnEditor2Mockups.editor(doc(5), 0, model("Alarm(r)", true), alarm(false), MebnEditor2Mockups.inspector(null, t("Ask a question", "Fazer uma pergunta"), c.toArray(new JComponent[0])), loaded(5));
	}

	// ---- a table with limits ----

	/** 29: the chances of a node with states change at a value that is made of several numbers. */
	static JComponent limits() {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(alarm(true));
		JPanel d = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		DesignKit.edge(d, 1, 0, 0, 0);
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("Table of Alarm(r)", "Tabela de Alarm(r)")), DesignKit.gap(1), DesignKit.text(t("✓ Every line adds up to 100%", "✓ Cada linha soma 100%"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(), DesignKit.link(t("As text", "Como texto")), DesignKit.gap(1),
				DesignKit.text("✕", Font.PLAIN, 13f, DesignKit.p.mutedText())), 12, 14, 8, 14), BorderLayout.NORTH);
		int w = 236;
		JComponent rows = DesignKit.column(DesignKit.row(0, DesignKit.segments(0, t("By limits", "Por limites"), t("My own table", "Minha própria tabela")), DesignKit.push()), DesignKit.gap(10),
				DesignKit.row(8, DesignKit.body(t("The chances change at a value of", "As chances mudam em um valor de")), DesignKit.fixed(DesignKit.combo(t("the highest", "o maior")), DesignKit.pt ? 108 : 120), DesignKit.fixed(DesignKit.combo("Reading(s)"), 128), DesignKit.push()), DesignKit.gap(12),
				DesignKit.row(8, DesignKit.fixed(DesignKit.caption(t("The highest Reading(s)", "O maior Reading(s)")), w), DesignKit.fixed(DesignKit.caption("true"), 76), DesignKit.fixed(DesignKit.caption("false"), 76), DesignKit.push()), DesignKit.gap(3),
				DesignKit.row(8, NumericMockups.cell(DesignKit.row(6, DesignKit.body(t("below", "abaixo de")), small("30", 56), DesignKit.body("°C"), DesignKit.push()), w), small("0%", 76), small("100%", 76), DesignKit.push()), DesignKit.gap(6),
				DesignKit.row(8, DesignKit.fixed(DesignKit.body(t("from 30 °C up", "de 30 °C para cima")), w), small("100%", 76), small("0%", 76), DesignKit.push()), DesignKit.gap(6),
				DesignKit.row(8, DesignKit.fixed(DesignKit.body(t("when there is no Sensor", "quando não há Sensor")), w), small("0%", 76), small("100%", 76), DesignKit.push()), DesignKit.gap(10), DesignKit.row(0, DesignKit.link(t("Add a limit", "Adicionar um limite")), DesignKit.push()));
		d.add(DesignKit.pad(rows, 4, 14, 10, 14));
		x.add(DesignKit.pref(d, 1, 304), BorderLayout.SOUTH);
		JComponent page = inspector(false, t("Resident node", "Nó residente"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field("Alarm", ""), DesignKit.gap(16), MebnEditor2Mockups.head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), DesignKit.gap(6),
				MebnEditor2Mockups.pair("r", "Room"), DesignKit.gap(16), MebnEditor2Mockups.head(t("Values", "Valores"), t("Edit…", "Editar…")), DesignKit.gap(6), DesignKit.row(6, DesignKit.chip("true"), DesignKit.chip("false"), DesignKit.push()), DesignKit.gap(16),
				MebnEditor2Mockups.head(t("Depends on", "Depende de"), null), DesignKit.gap(4), DesignKit.item(-8, MebnEditor2Mockups.bellIcon(), "Reading(s)", null, false), DesignKit.gap(12), MebnEditor2Mockups.head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4),
				DesignKit.text(t("By limits: true from 30 °C up", "Por limites: true de 30 °C para cima"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.gap(8), DesignKit.row(8, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), DesignKit.gap(16), MebnEditor2Mockups.appearance());
		return MebnEditor2Mockups.editor(doc(7), 0, model("Alarm(r)", true), x, page, t("Alarm(r): the table has no problems.", "Alarm(r): a tabela não tem problemas."));
	}
}
