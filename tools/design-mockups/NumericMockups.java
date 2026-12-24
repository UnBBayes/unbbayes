import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.*;

import unbbayes.gui.Theme;

/**
 * Numeric nodes in the Core 5.0 window, and the junction tree's tab (#2804, #1768). Never shipped.
 *
 * Where the numbers come from: UnBBayes can't calculate numeric nodes yet, so this class does it for the example by adding
 * up over a fine grid of Load (0.1) and Temperature (0.1). The junction tree of asia.net is the one UnBBayes makes.
 */
public final class NumericMockups {
	static final int W = 1280, H = 800;
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	public static void main(String[] a) throws Exception {
		CoreMockups.nets = new File("examples/bn/net");
		String only = a.length > 1 ? a[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			MebnLearningMockups.p = DesignKit.p;
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("01-distribution", () -> distribution(false));
			s.put("02-limits", NumericMockups::limits);
			s.put("03-formula", NumericMockups::formula);
			s.put("04-accuracy", NumericMockups::accuracy);
			s.put("05-beliefs", NumericMockups::beliefs);
			s.put("06-value", NumericMockups::value);
			s.put("07-between", () -> between(false));
			s.put("08-junction-tree", NumericMockups::junctionTree);
			s.put("09-beliefs-pt", NumericMockups::beliefs);
			s.put("10-first", NumericMockups::first);
			s.put("11-replace", NumericMockups::replace);
			s.put("12-several", NumericMockups::several);
			s.put("13-all-cases", NumericMockups::allCases);
			s.put("14-three-states", NumericMockups::threeStates);
			s.put("15-wrong-formula", () -> distribution(true));
			s.put("16-outside", () -> between(true));
			s.put("17-too-large", NumericMockups::tooLarge);
			s.put("18-large-network", NumericMockups::large);
			s.put("20-today-distribution", () -> todayDistribution(false));
			s.put("21-today-beliefs", () -> todayBeliefs(false));
			s.put("22-today-between", () -> todayBeliefs(true));
			s.put("23-shares", NumericMockups::shares);
			s.put("24-today-limits", NumericMockups::todayLimits);
			s.put("25-today-wrong", () -> todayDistribution(true));
			s.put("26-today-accuracy", NumericMockups::todayAccuracy);
			s.put("27-today-too-large", NumericMockups::todayTooLarge);
			s.put("28-today-all-cases", NumericMockups::todayAllCases);
			s.put("29-one-step", NumericMockups::oneStep);
			s.put("30-whole-numbers", NumericMockups::whole);
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), W, H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	// ---- the example: Faulty? and Load change the Temperature, which switches the Alarm on and can stop the machine ----

	static final int LN = 1000, TN = 2000;
	static final double STEP = .1;

	static double normal(double x, double m, double s) {
		double z = (x - m) / s;
		return Math.exp(-z * z / 2) / s;
	}

	/** What is known: from == to is a value; from < to is a range; null is nothing. */
	record Answer(double faulty, double alarm, double stops, double[] load, double[] temp, double[] seen) {
	}

	static Answer calculate(double[] seen) {
		return calculate(seen, .1, 60);
	}

	/** @param pf how often this machine is faulty; @param ml the average of its load before the range is kept */
	static Answer calculate(double[] seen, double pf, double ml) {
		double[] load = new double[LN], temp = new double[TN];
		double all = 0, faulty = 0, alarm = 0, stops = 0, pl = 0;
		for (int i = 0; i < LN; i++) {
			pl += normal((i + .5) * STEP, ml, 15);
		}
		for (int f = 0; f < 2; f++) {
			for (int i = 0; i < LN; i++) {
				double l = (i + .5) * STEP, w = (f == 0 ? pf : 1 - pf) * normal(l, ml, 15) / pl, m = f == 0 ? 95 : 40 + .5 * l, sd = f == 0 ? 10 : 5;
				if (seen != null && seen[0] == seen[1]) {
					double d = w * normal(seen[0], m, sd);
					all += d;
					load[i] += d;
					faulty += f == 0 ? d : 0;
					alarm += seen[0] >= 90 ? d : 0;
					stops += d * stop(seen[0]);
					continue;
				}
				for (int j = seen == null ? 0 : (int) Math.round(seen[0] / STEP); j < (seen == null ? TN : (int) Math.round(seen[1] / STEP)); j++) {
					double x = (j + .5) * STEP, d = w * normal(x, m, sd) * STEP / Math.sqrt(2 * Math.PI);
					all += d;
					load[i] += d;
					temp[j] += d;
					faulty += f == 0 ? d : 0;
					alarm += x >= 90 ? d : 0;
					stops += d * stop(x);
				}
			}
		}
		for (int i = 0; i < LN; i++) {
			load[i] /= all;
		}
		for (int j = 0; j < TN; j++) {
			temp[j] /= all;
		}
		System.out.printf("wrote seen %s: faulty %.4f alarm %.4f stops %.4f load %.2f temperature %.2f (%.1f to %.1f)%n", Arrays.toString(seen), faulty / all, alarm / all, stops / all, mean(load), mean(temp), quantile(temp, .05), quantile(temp, .95));
		return new Answer(faulty / all, alarm / all, stops / all, load, temp, seen);
	}

	static double stop(double x) {
		return 1 / (1 + Math.exp(19 - .2 * x));
	}

	static double mean(double[] p) {
		double m = 0;
		for (int i = 0; i < p.length; i++) {
			m += p[i] * (i + .5) * STEP;
		}
		return m;
	}

	static double quantile(double[] p, double q) {
		double c = 0;
		for (int i = 0; i < p.length; i++) {
			c += p[i];
			if (c >= q) {
				return (i + 1) * STEP;
			}
		}
		return p.length * STEP;
	}

	static Answer before;

	static Answer before() {
		return before == null ? before = calculate(null) : before;
	}

	static String one(double v) {
		return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.ENGLISH, "%.1f", v);
	}

	// ---- words ----

	static String faulty() {
		return t("Faulty?", "Defeito?");
	}

	static String load() {
		return t("Load", "Carga");
	}

	static String temperature() {
		return t("Temperature", "Temperatura");
	}

	static String alarm() {
		return t("Alarm", "Alarme");
	}

	static String room() {
		return t("Room", "Ambiente");
	}

	static String speed() {
		return t("Speed", "Velocidade");
	}

	static String flow() {
		return t("Cooling", "Refrigeração");
	}

	static String stops() {
		return t("Stops this week?", "A máquina para esta semana?");
	}

	static String on() {
		return t("on", "ligado");
	}

	static String off() {
		return t("off", "desligado");
	}

	/** The quiet sign of an answer that is close and not exact. An exact answer has no sign. */
	static final String CLOSE = "≈";

	static final String KW = " kW";

	// ---- drawing a distribution ----

	/** Adds the numbers of the fine grid up in ranges of the given width, for a calm curve. */
	static void curve(Graphics2D g, Rectangle2D r, double[] p, double lo, double hi, double top, Color line, boolean fill) {
		Path2D c = new Path2D.Double();
		int n = 120;
		c.moveTo(r.getX(), r.getMaxY());
		for (int i = 0; i <= n; i++) {
			c.lineTo(r.getX() + r.getWidth() * i / n, r.getMaxY() - r.getHeight() * Math.min(1, at(p, lo + (hi - lo) * i / n) / top));
		}
		c.lineTo(r.getMaxX(), r.getMaxY());
		if (fill) {
			g.setColor(DesignKit.alpha(line, DesignKit.p.isDarkPalette() ? 80 : 50));
			g.fill(c);
		}
		g.setColor(line);
		g.setStroke(fill ? new BasicStroke(1.8f) : new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] { 4f, 3f }, 0f));
		g.draw(c);
	}

	static double at(double[] p, double x) {
		int k = (int) (x / STEP), n = 0;
		double s = 0;
		for (int i = Math.max(0, k - 4); i <= Math.min(p.length - 1, k + 4); i++, n++) {
			s += p[i];
		}
		return n == 0 ? 0 : s / n;
	}

	static double top(double[] p) {
		double m = 0;
		for (int i = 0; i < p.length; i += 5) {
			m = Math.max(m, at(p, i * STEP));
		}
		return m * 1.06;
	}

	static void words(Graphics2D g, String s, double x, double y, int style, float size, Color c, int align) {
		g.setFont(DesignKit.font(style, size));
		g.setColor(c);
		double w = g.getFontMetrics().stringWidth(s);
		g.drawString(s, (float) (align < 0 ? x : align == 0 ? x - w / 2 : x - w), (float) y);
	}

	/** One numeric node on the canvas: which part of its range the card shows, and what is known about it. */
	record Num(double[] p, double lo, double hi, String unit, double[] seen, String label) {
	}

	static class Net extends PlugInKit.Graph {
		final Map<String, Num> numbers;

		Net(List<PlugInKit.Node> n, List<PlugInKit.Arc> a, Map<String, Num> numbers) {
			super(n, a);
			this.numbers = numbers;
		}

		@Override
		Rectangle2D box(PlugInKit.Node n) {
			Rectangle2D r = super.box(n);
			double w = r.getWidth(), h = r.getHeight();
			if (n.rows == null) {
				if (!numbers.containsKey(n.id)) {
					return r;
				}
				w += 56;
			} else if (numbers.containsKey(n.id)) {
				w = 226;
				h = 116;
			} else {
				w = Math.max(196, DesignKit.width(DesignKit.font(Font.BOLD, 12.5f), n.label) + 110);
			}
			return new Rectangle2D.Double(Math.max(12, Math.min(getWidth() - w - 12, getWidth() * n.x - w / 2)), Math.max(12, Math.min(getHeight() - h - 12, getHeight() * n.y - h / 2)), w, h);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = DesignKit.aa(g0);
			for (PlugInKit.Node n : nodes) {
				Num v = numbers.get(n.id);
				if (v != null && n.rows != null) {
					numberCard(g, n, v, box(n));
				} else if (v != null) {
					bell(g, box(n).getX() + 12, box(n).getCenterY() + 7, 22, 14, n.sel ? DesignKit.p.accent() : CH.line());
				}
			}
		}
	}

	/** The sign of a numeric node: a small bell curve. */
	static void bell(Graphics2D g, double x, double y, double w, double h, Color c) {
		Path2D b = new Path2D.Double();
		for (int i = 0; i <= 24; i++) {
			double z = (i - 12) / 4.2, yy = y - h * Math.exp(-z * z / 2);
			if (i == 0) {
				b.moveTo(x, yy);
			} else {
				b.lineTo(x + w * i / 24, yy);
			}
		}
		g.setColor(c);
		g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(b);
	}

	static Icon bellIcon() {
		return DesignKit.icon(20, 16, g -> bell(g, 1, 13, 18, 11, CH.line()));
	}

	static void numberCard(Graphics2D g, PlugInKit.Node n, Num v, Rectangle2D r) {
		double x = r.getX(), y = r.getY(), w = r.getWidth(), h = r.getHeight();
		Color ev = DesignKit.p.evidence();
		RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, h, 14, 14);
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(v.seen != null ? ev : n.sel ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(v.seen != null || n.sel ? 2.2f : 1.3f));
		g.draw(s);
		words(g, n.label, x + 12, y + 20, Font.BOLD, 12.5f, DesignKit.p.text(), -1);
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(x + 1, y + 30, w - 2, 1));
		Rectangle2D plot = new Rectangle2D.Double(x + 12, y + 37, w - 24, 42);
		boolean point = v.seen != null && v.seen[0] == v.seen[1];
		if (v.seen != null) {
			CoreMockups.check(g, x + w - 16, y + 16);
			double[] prior = was != null ? was : before().temp;
			curve(g, plot, prior, v.lo, v.hi, top(prior), DesignKit.p.mutedText(), false);
			double a = plot.getX() + plot.getWidth() * (v.seen[0] - v.lo) / (v.hi - v.lo), b = plot.getX() + plot.getWidth() * (v.seen[1] - v.lo) / (v.hi - v.lo);
			g.setColor(point ? ev : DesignKit.alpha(ev, 70));
			g.fill(new Rectangle2D.Double(point ? a - 1.5 : a, plot.getY(), point ? 3 : b - a, plot.getHeight()));
		} else if (v.p == null && bars != null) {
			bars(g, plot, false);
			words(g, v.label, x + w - 12, y + 20, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
			words(g, t("average ", "média ") + one(barMean()), x + w / 2, y + 101, Font.BOLD, 12f, DesignKit.p.text(), 0);
			words(g, "0", plot.getX(), y + 101, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, "" + (bars.length - 1), plot.getMaxX(), y + 101, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
			return;
		} else if (v.p == null) {
			flatSteps(g, plot);
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(plot.getX(), plot.getMaxY(), plot.getWidth(), 1));
			words(g, "5" + t(" to ", " a ") + "10" + ": " + DesignKit.percent(.4), x + w / 2, y + 101, Font.BOLD, 12f, DesignKit.p.text(), 0);
			words(g, "0", plot.getX(), y + 101, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, "20", plot.getMaxX(), y + 101, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
			return;
		} else {
			words(g, v.label, x + w - 12, y + 20, v.label != null && v.label.startsWith("!") ? Font.BOLD : Font.PLAIN, 11f, v.label != null && v.label.startsWith("!") ? DesignKit.p.warning() : DesignKit.p.mutedText(), 1);
			curve(g, plot, v.p, v.lo, v.hi, top(v.p), DesignKit.p.accent(), true);
			double m = plot.getX() + plot.getWidth() * (mean(v.p) - v.lo) / (v.hi - v.lo);
			g.setColor(DesignKit.p.text());
			g.fill(new Rectangle2D.Double(m - 1, plot.getMaxY() - 8, 2, 11));
		}
		g.setColor(DesignKit.outline());
		g.fill(new Rectangle2D.Double(plot.getX(), plot.getMaxY(), plot.getWidth(), 1));
		String said = point ? "" + (int) v.seen[0] + v.unit : v.seen != null ? t("from ", "de ") + (int) v.seen[0] + t(" to ", " a ") + (int) v.seen[1] + v.unit : t("average ", "média ") + one(mean(v.p)) + v.unit;
		words(g, said, x + w / 2, y + 101, Font.BOLD, 12f, DesignKit.p.text(), 0);
		words(g, "" + (int) v.lo, plot.getX(), y + 101, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
		words(g, "" + (int) v.hi, plot.getMaxX(), y + 101, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
	}

	static final String C = " °C";

	static List<PlugInKit.Arc> arcs(String sel) {
		List<PlugInKit.Arc> l = new ArrayList<>();
		for (String[] e : new String[][] { { "F", "T" }, { "L", "T" }, { "T", "A" }, { "T", "S" } }) {
			l.add(new PlugInKit.Arc(e[0], e[1], PlugInKit.Look.PLAIN, null, e[1].equals(sel)));
		}
		return l;
	}

	static JComponent model(String sel, JComponent below) {
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("F", faulty(), CH, .28, .16).sub(CoreMockups.yes() + " · " + CoreMockups.no()), new PlugInKit.Node("L", load(), CH, .72, .16).sub(t("0 to 100 kW", "0 a 100 kW")), new PlugInKit.Node("T", temperature(), CH, .5, .5).sub(t("0 to 200 °C", "0 a 200 °C")),
				new PlugInKit.Node("A", alarm(), CH, .28, .82).sub(on() + " · " + off()), new PlugInKit.Node("S", stops(), CH, .68, .82).sub(CoreMockups.yes() + " · " + CoreMockups.no()));
		n.stream().filter(x -> x.id.equals(sel)).forEach(PlugInKit.Node::sel);
		Num any = new Num(null, 0, 0, "", null, "");
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		x.add(new Net(n, arcs(sel), Map.of("L", any, "T", any)));
		x.add(below, BorderLayout.SOUTH);
		return x;
	}

	/** The observed node stands under Evidence, so not in the list of nodes. */
	static String observed;

	static JComponent side(String sel, String... right) {
		return CoreMockups.top(nodes(sel, right));
	}

	static JComponent nodes(String sel, String... right) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		String[][] n = { { "F", faulty() }, { "L", load() }, { "T", temperature() }, { "A", alarm() }, { "S", stops() } };
		for (int i = 0; i < n.length; i++) {
			if (n[i][0].equals(observed)) {
				continue;
			}
			c.add(DesignKit.item(0, i == 1 || i == 2 ? bellIcon() : DesignKit.glyph(CH), n[i][1], right.length > 0 ? right[i] : null, n[i][0].equals(sel)));
		}
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	static JComponent app(int mode, JComponent side, JComponent centre, JComponent right, String status) {
		JComponent page = CoreMockups.document(mode, null, side, centre, right);
		return AssistantMockups.window(mode == 1 && CoreMockups.undo && status.contains(t("observed", "observada")), new String[] { t("Start", "Início"), t("machine.net", "máquina.net") }, 1, page, status, null);
	}

	/** What stands under the network, where the table of a node with states is. */
	static JComponent panel(String title, JComponent ok, JComponent body, JComponent... actions) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		List<JComponent> h = new ArrayList<>(List.of(DesignKit.section(title), ok, DesignKit.push()));
		h.addAll(Arrays.asList(actions));
		h.add(DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		x.add(DesignKit.pad(DesignKit.row(12, h.toArray(new JComponent[0])), 9, 14, 7, 14), BorderLayout.NORTH);
		x.add(DesignKit.pad(body, 0, 14, 12, 14));
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	static JComponent small(String s, int w) {
		return DesignKit.fixed(DesignKit.field(s, ""), w);
	}

	static JComponent pick(int w, String... s) {
		return DesignKit.fixed(DesignKit.combo(s), w);
	}

	static JComponent label(String s, int w) {
		return DesignKit.fixed(DesignKit.caption(s), w);
	}

	static JComponent depends(String... names) {
		List<JComponent> c = new ArrayList<>(List.of(CoreMockups.head(t("Depends on", "Depende de"), null), DesignKit.gap(4)));
		for (String s : names) {
			c.add(DesignKit.item(-8, List.of(load(), temperature(), room(), speed(), flow()).contains(s) ? bellIcon() : DesignKit.glyph(CH), s, null, false));
		}
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	/** As CoreMockups.inspector, with the curve of a numeric node in the title. */
	static JComponent inspector(String title, JComponent... parts) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(8, new JLabel(bellIcon()), DesignKit.section(title), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), DesignKit.gap(12)));
		c.addAll(List.of(parts));
		return DesignKit.pad(CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0]))), 12, 14, 12, 14);
	}

	static JComponent named(String name, String brief) {
		return DesignKit.column(DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(name, ""), DesignKit.gap(8), DesignKit.caption(t("Short name, for formulas and files", "Nome curto, para fórmulas e arquivos")), DesignKit.gap(3), DesignKit.field(brief, ""));
	}

	static JComponent look() {
		return CoreMockups.head(t("Appearance", "Aparência"), t("Colour and size…", "Cor e tamanho…"));
	}

	static JComponent values(int on) {
		return DesignKit.column(DesignKit.strong(t("Its values are", "Seus valores são")), DesignKit.gap(6), DesignKit.row(0, DesignKit.segments(on, t("States", "Estados"), t("A number", "Um número")), DesignKit.push()));
	}

	static JComponent numberInspector(boolean open) {
		return numberInspector(temperature(), t("Temp", "Temp"), "0", "200", "°C", open, t("Normal, in 2 cases", "Normal, em 2 casos"), faulty(), load());
	}

	static JComponent numberInspector(String name, String brief, String lo, String hi, String unit, boolean open, String shape, String... parents) {
		List<JComponent> c = new ArrayList<>(List.of(named(name, brief), DesignKit.gap(14), values(1), DesignKit.gap(10), DesignKit.row(8, label(t("Lowest", "Mínimo"), 72), label(t("Highest", "Máximo"), 72), label(t("Unit", "Unidade"), 72), DesignKit.push()), DesignKit.gap(3), DesignKit.row(8, small(lo, 72), small(hi, 72), small(unit, 72), DesignKit.push()), DesignKit.gap(5),
				DesignKit.caption(t("Leave one empty if there is no limit.", "Deixe vazio se não houver limite.")), DesignKit.gap(5), CoreMockups.box(t("Whole numbers only", "Só números inteiros"), false), DesignKit.gap(12)));
		if (parents.length > 0) {
			c.addAll(List.of(depends(parents), DesignKit.gap(12)));
		}
		c.addAll(List.of(CoreMockups.head(t("Distribution", "Distribuição"), null), DesignKit.gap(3), DesignKit.caption(shape), DesignKit.gap(7), DesignKit.row(0, DesignKit.button(t("Edit distribution", "Editar distribuição")), DesignKit.push()), DesignKit.gap(14),
				CoreMockups.head(t("Accuracy", "Precisão"), open ? t("Done", "Pronto") : t("Change…", "Mudar…")), DesignKit.gap(3), DesignKit.caption(t("32 calculation steps", "32 passos de cálculo")), DesignKit.gap(12), look()));
		return inspector(t("Chance node", "Nó de probabilidade"), c.toArray(new JComponent[0]));
	}

	// ---- 1: the distribution ----

	static final int WHEN = 150, SHAPE = 88, AVG = 128, SD = 48;

	static JLabel mute(String s) {
		return DesignKit.text(s, Font.PLAIN, 12.5f, DesignKit.p.mutedText());
	}

	static JLabel warn(String s) {
		return DesignKit.text(s, Font.BOLD, 12.5f, DesignKit.p.warning());
	}

	static JComponent grip(boolean on) {
		return DesignKit.fixed(on ? new JLabel(CoreMockups.grip()) : new JLabel(), 10);
	}

	/** One line of a distribution. The last one, "Otherwise", has no grip and no ×: it always stays last. */
	static JComponent line(int w, String when, String avg, String sd, boolean wrong) {
		boolean last = when.equals(t("Otherwise", "Senão"));
		JComponent f = small(avg, AVG);
		if (wrong) {
			((JComponent) (f instanceof JTextField ? f : f.getComponent(0))).putClientProperty("JComponent.outline", DesignKit.p.warning());
		}
		return DesignKit.row(8, grip(!last), last ? DesignKit.fixed(DesignKit.body(when), w) : pick(w, when), pick(SHAPE, "Normal"), f, small(sd, SD), last ? DesignKit.gap(1) : DesignKit.text("×", Font.PLAIN, 16f, DesignKit.p.mutedText()), DesignKit.push());
	}

	static JComponent heads(int w) {
		return DesignKit.row(8, grip(false), label(t("When", "Quando"), w), label(t("Shape", "Forma"), SHAPE), label(t("Average", "Média"), AVG), label(t("Std. dev.", "Desvio"), SD + 14), DesignKit.push());
	}

	static double[] bell(double m, double sd) {
		double[] f = new double[TN];
		for (int i = 0; i < TN; i++) {
			f[i] = normal((i + .5) * STEP, m, sd);
		}
		return f;
	}

	static JComponent twoCurves() {
		return DesignKit.fixed(MebnLearningMockups.draw(230, 166, g -> {
			Rectangle2D r = new Rectangle2D.Double(4, 30, 222, 78);
			curve(g, r, bell(95, 10), 40, 130, .21, CH.line(), true);
			curve(g, r, bell(70, 5), 40, 130, .21, DesignKit.p.accent(), true);
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(4, 108, 222, 1));
			words(g, t("otherwise", "senão"), 4 + 222 * 30 / 90d, 24, Font.PLAIN, 11.5f, DesignKit.p.text(), 0);
			words(g, faulty() + " = " + CoreMockups.yes(), 4 + 222 * 60 / 90d, 62, Font.PLAIN, 11.5f, DesignKit.p.text(), 0);
			for (int v : new int[] { 40, 70, 95, 130 }) {
				words(g, "" + v, 4 + 222 * (v - 40) / 90d, 123, Font.PLAIN, 11f, DesignKit.p.mutedText(), v == 40 ? -1 : v == 130 ? 1 : 0);
			}
			words(g, t("when Load is 60 kW", "quando a Carga é 60 kW"), 115, 143, Font.PLAIN, 11.5f, DesignKit.p.mutedText(), 0);
			words(g, t("The picture shows only 40 to 130 °C.", "A figura mostra só de 40 a 130 °C."), 115, 160, Font.PLAIN, 11.5f, DesignKit.p.mutedText(), 0);
		}), 230);
	}

	static JComponent caseLines(boolean wrong) {
		return DesignKit.column(heads(WHEN), DesignKit.gap(4), line(WHEN, faulty() + " = " + CoreMockups.yes(), "95", "10", false), DesignKit.gap(7), line(WHEN, t("Otherwise", "Senão"), wrong ? "40 + 0.5 * Laod" : "40 + 0.5 * " + load(), "5", wrong), DesignKit.gap(9));
	}

	static JComponent distribution(boolean wrong) {
		String bad = "Laod";
		JComponent rows = DesignKit.column(caseLines(wrong), DesignKit.row(16, DesignKit.link(t("Add a case", "Adicionar um caso")), DesignKit.push()), DesignKit.gap(9),
				wrong ? PlugInKit.say(t("<b>Laod</b> isn't a node that Temperature depends on. A formula can use Load.", "<b>Laod</b> não é um nó de que Temperatura depende. Uma fórmula pode usar Carga."), 460) : PlugInKit.quiet(t("The first line that matches is used. Drag a line to move it.", "Vale a primeira linha que combina. Arraste uma linha para movê-la."), 460), DesignKit.gap(4),
				wrong ? PlugInKit.quiet(t("Your text stays here. Beliefs waits until the formula is right.", "Seu texto fica aqui. As crenças esperam até a fórmula estar certa."), 460)
						: PlugInKit.quiet(t("Std. dev. 10: about 2 in 3 values fall between 85 and 105.", "Desvio 10: cerca de 2 em cada 3 valores ficam entre 85 e 105."), 460));
		JComponent ok = wrong ? DesignKit.fixed(warn(t("! A name in the formula isn't known", "! Um nome na fórmula é desconhecido")), 250) : mute(t("✓ Kept between 0 and 200 °C", "✓ Mantida entre 0 e 200 °C"));
		return app(0, side("T"), model("T", panel(t("Distribution of ", "Distribuição de ") + temperature(), ok, DesignKit.row(12, rows, twoCurves()), wrong ? new JComponent[] { DesignKit.button(t("Use Load", "Usar Carga")), DesignKit.link(t("As text", "Como texto")) } : new JComponent[] { DesignKit.link(t("As text", "Como texto")) })), numberInspector(false), t("5 nodes · 4 arcs", "5 nós · 4 arcos"));
	}

	// ---- 10 and 11: the first number, and from states to a number ----

	static JComponent canvasOf(List<PlugInKit.Node> n, List<PlugInKit.Arc> a, Set<String> numeric, JComponent below) {
		Map<String, Num> m = new HashMap<>();
		numeric.forEach(k -> m.put(k, new Num(null, 0, 0, "", null, "")));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		x.add(new Net(n, a, m));
		if (below != null) {
			x.add(below, BorderLayout.SOUTH);
		}
		return x;
	}

	static JComponent listOf(List<PlugInKit.Node> n, Set<String> numeric) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (PlugInKit.Node x : n) {
			c.add(DesignKit.item(0, numeric.contains(x.id) ? bellIcon() : DesignKit.glyph(CH), x.label, null, x.sel));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static JComponent window(String tab, JComponent side, JComponent centre, JComponent right, String status) {
		return AssistantMockups.window(false, new String[] { t("Start", "Início"), tab }, 1, CoreMockups.document(0, null, side, centre, right), status, null);
	}

	static JComponent oneCurve(double m, double sd, double hi, String unit) {
		return DesignKit.fixed(MebnLearningMockups.draw(230, 118, g -> {
			curve(g, new Rectangle2D.Double(4, 8, 222, 82), bell(m, sd), 0, hi, normal(m, m, sd) * 1.06, DesignKit.p.accent(), true);
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(4, 90, 222, 1));
			words(g, "0", 4, 106, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, "" + (int) m, 4 + 222 * m / hi, 106, Font.BOLD, 11f, DesignKit.p.text(), 0);
			words(g, (int) hi + unit, 226, 106, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
		}), 230);
	}

	static JComponent first() {
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("F", faulty(), CH, .28, .36).sub(CoreMockups.yes() + " · " + CoreMockups.no()), new PlugInKit.Node("L", load(), CH, .7, .36).sub(t("0 to 100", "0 a 100")).sel());
		JComponent rows = DesignKit.column(DesignKit.row(8, label(t("Shape", "Forma"), 110), label(t("Average", "Média"), 96), label(t("Std. dev.", "Desvio"), 96), DesignKit.push()), DesignKit.gap(4), DesignKit.row(8, pick(110, "Normal"), small("50", 96), small("20", 96), DesignKit.push()), DesignKit.gap(12),
				PlugInKit.say(t("The most common value is 50, and about 2 in 3 values fall between 30 and 70.", "O valor mais comum é 50, e cerca de 2 em cada 3 valores ficam entre 30 e 70."), 440), DesignKit.gap(6),
				PlugInKit.quiet(t("These are starting numbers. They follow the lowest and the highest until you type your own.", "Estes são números iniciais. Eles acompanham o mínimo e o máximo até você digitar os seus."), 440));
		return window(t("• New network", "• Nova rede"), listOf(n, Set.of("L")), canvasOf(n, List.of(), Set.of("L"), panel(t("Distribution of ", "Distribuição de ") + load(), mute(t("✓ Kept between 0 and 100", "✓ Mantida entre 0 e 100")), DesignKit.row(14, rows, oneCurve(50, 20, 100, "")), DesignKit.link(t("As text", "Como texto")))),
				numberInspector(load(), load(), "0", "100", "", false, t("Normal", "Normal")), t("2 nodes · 0 arcs", "2 nós · 0 arcos"));
	}

	static JComponent replace() {
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.column(DesignKit.text(t("Make Faulty? a number?", "Transformar Defeito? em número?"), Font.BOLD, 17f, DesignKit.p.text()), DesignKit.gap(10), PlugInKit.say(t("This takes away:", "Isto remove:"), 470), DesignKit.gap(6),
				PlugInKit.say(t("•  its states, yes and no", "•  os estados, sim e não"), 470), DesignKit.gap(4), PlugInKit.say(t("•  the numbers you typed for them", "•  os números que você digitou para eles"), 470), DesignKit.gap(4), PlugInKit.say(t("In Temperature, the line <b>Faulty? = yes</b> stays, but it needs a new condition.", "Em Temperatura, a linha <b>Defeito? = sim</b> fica, mas precisa de uma nova condição."), 470), DesignKit.gap(10),
				PlugInKit.quiet(t("Undo brings everything back.", "Desfazer traz tudo de volta."), 470), DesignKit.gap(16), DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Make it a number", "Transformar em número")), DesignKit.primary(t("Keep the states", "Manter os estados")))), 20, 24, 18, 24));
		JComponent back = app(0, side("F"), model("F", DesignKit.gap(1)), stateInspector(faulty(), CoreMockups.yes(), CoreMockups.no(), t("2 states, all add up to 1", "2 estados, todos somam 1"), false), t("5 nodes · 4 arcs", "5 nós · 4 arcos"));
		return CoreStatesMockups.modal(back, d);
	}

	// ---- 12 to 14: several nodes above ----

	static String type() {
		return t("Type", "Tipo");
	}

	static String age() {
		return t("Age", "Idade");
	}

	static String[] types() {
		return new String[] { t("press", "prensa"), t("saw", "serra"), t("lathe", "torno"), t("drill", "furadeira") };
	}

	static String[] ages() {
		return new String[] { t("new", "nova"), t("used", "usada"), t("old", "velha") };
	}

	static List<PlugInKit.Node> workshop(boolean above) {
		List<PlugInKit.Node> n = new ArrayList<>(List.of(new PlugInKit.Node("Y", type(), CH, .2, .2).sub(t("4 states", "4 estados")), new PlugInKit.Node("G", age(), CH, .5, .2).sub(t("3 states", "3 estados")), new PlugInKit.Node("L", load(), CH, .8, .2).sub(t("0 to 100 kW", "0 a 100 kW")), new PlugInKit.Node("T", temperature(), CH, .5, .74).sub(t("0 to 200 °C", "0 a 200 °C"))));
		n.get(3).sel();
		return n;
	}

	static final Set<String> NUMERIC = Set.of("L", "T", "R", "V", "W");

	static JComponent several() {
		int w = 236;
		String and = t(" and ", " e ");
		String press = type() + " = " + types()[0], old = age() + " = " + ages()[2];
		JComponent rows = DesignKit.column(DesignKit.row(8, heads(w), label(t("Used for", "Vale para"), 90)), DesignKit.gap(4), covers(line(w, press + and + old, "90", "10", false), "1"), DesignKit.gap(6), covers(line(w, press, "50 + 0.5 * " + load(), "8", false), "2"), DesignKit.gap(6), covers(line(w, old, "45 + 0.5 * " + load(), "8", false), "3"), DesignKit.gap(6), covers(line(w, t("Otherwise", "Senão"), "40 + 0.5 * " + load(), "5", false), "6"), DesignKit.gap(10),
				DesignKit.row(20, DesignKit.link(t("Add a case", "Adicionar um caso")), DesignKit.link(t("Show all 12 cases", "Mostrar os 12 casos")), DesignKit.push()), DesignKit.gap(8),
				PlugInKit.quiet(t("The first line that matches is used, so an old press uses line 1 and not line 2 or 3. Drag a line to move it.", "Vale a primeira linha que combina: uma prensa velha usa a linha 1, e não a 2 ou a 3. Arraste uma linha para movê-la."), 690));
		List<PlugInKit.Node> n = workshop(true);
		return window(t("workshop.net", "oficina.net"), listOf(n, NUMERIC), canvasOf(n, List.of(new PlugInKit.Arc("Y", "T", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("G", "T", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("L", "T", PlugInKit.Look.PLAIN, null, true)), NUMERIC,
				panel(t("Distribution of ", "Distribuição de ") + temperature(), mute(t("✓ All 12 cases have a line", "✓ Os 12 casos têm uma linha")), rows, DesignKit.link(t("As text", "Como texto")))), numberInspector(temperature(), "Temp", "0", "200", "°C", false, t("Normal, in 4 lines for 12 cases", "Normal, 4 linhas para 12 casos"), type(), age(), load()), t("4 nodes · 3 arcs", "4 nós · 3 arcos"));
	}

	static JComponent covers(JComponent line, String n) {
		return DesignKit.row(8, line, DesignKit.fixed(DesignKit.caption(n + t(n.equals("1") ? " case" : " cases", n.equals("1") ? " caso" : " casos")), 90));
	}

	static JComponent casesPage(boolean today) {
		List<JComponent> l = new ArrayList<>();
		int a = 150, b = 150, c = 116, d = 190, e = 80;
		l.add(DesignKit.row(12, DesignKit.fixed(DesignKit.strong(type()), a), DesignKit.fixed(DesignKit.strong(age()), b), DesignKit.fixed(DesignKit.strong(t("Shape", "Forma")), c), DesignKit.fixed(DesignKit.strong(t("Average", "Média")), d), DesignKit.fixed(DesignKit.strong(t("Std. dev.", "Desvio")), e), DesignKit.strong(t("When Load is 60 kW", "Quando a Carga é 60 kW")), DesignKit.push()));
		l.add(DesignKit.gap(5));
		l.add(DesignKit.row(12, pick(a, t("All", "Todos")), pick(b, t("All", "Todas")), DesignKit.fixed(DesignKit.gap(1), c), DesignKit.fixed(DesignKit.gap(1), d), DesignKit.fixed(DesignKit.gap(1), e), DesignKit.push()));
		l.add(DesignKit.gap(10));
		for (int i = 0; i < 12; i++) {
			int y = i / 3, g = i % 3;
			boolean press = y == 0, old = g == 2;
			int base = press && old ? 90 : press ? 50 : old ? 45 : 40, sd = press && old ? 10 : press || old ? 8 : 5;
			double m = press && old ? 90 : base + 30;
			JComponent name = g == 0 ? DesignKit.body(types()[y]) : DesignKit.text(types()[y], Font.PLAIN, 13f, DesignKit.p.mutedText());
			JComponent plot = DesignKit.pref(MebnLearningMockups.draw(300, 32, q -> {
				curve(q, new Rectangle2D.Double(0, 2, 296, 27), bell(m, sd), 40, 130, .21, DesignKit.p.accent(), true);
				q.setColor(DesignKit.outline());
				q.fill(new Rectangle2D.Double(0, 29, 296, 1));
			}), 300, 32);
			l.add(DesignKit.row(12, DesignKit.fixed(name, a), DesignKit.fixed(DesignKit.body(ages()[g]), b), pick(c, "Normal"), small(press && old ? "90" : base + " + 0.5 * " + load(), d), small("" + sd, e), plot, DesignKit.push()));
			l.add(DesignKit.gap(i % 3 == 2 ? 11 : 4));
		}
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(DesignKit.row(12, today ? DesignKit.gap(1) : DesignKit.button(t("‹ Back to the network", "‹ Voltar à rede")), DesignKit.section(t("Distribution of ", "Distribuição de ") + temperature()), mute(t("12 cases, all filled in", "12 casos, todos preenchidos")), DesignKit.push(), DesignKit.button(t("Join equal cases into lines", "Juntar casos iguais em linhas"))), 8, 12, 8, 12));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		x.add(DesignKit.pad(PlugInKit.north(DesignKit.column(l.toArray(new JComponent[0]))), 14, 20, 0, 16));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Select several lines to change them together. Copy and paste work with a spreadsheet. The curves show 40 to 130 °C.", "Selecione várias linhas para mudá-las juntas. Copiar e colar funcionam com uma planilha. As curvas mostram de 40 a 130 °C."))), 6, 20, 10, 16), BorderLayout.SOUTH);
		return x;
	}

	static JComponent allCases() {
		return AssistantMockups.window(false, new String[] { t("Start", "Início"), t("workshop.net", "oficina.net") }, 1, casesPage(false), t("4 nodes · 3 arcs", "4 nós · 3 arcos"), null);
	}

	/** A row of a fixed width: a row itself takes all the room it gets. */
	static JComponent cell(JComponent row, int w) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(row);
		return DesignKit.fixed(x, w);
	}

	static JComponent chances(String when, JComponent temp, String... v) {
		List<JComponent> c = new ArrayList<>(List.of(when == null ? grip(false) : grip(!when.equals(t("Otherwise", "Senão"))), when == null || when.equals(t("Otherwise", "Senão")) ? DesignKit.fixed(DesignKit.body(when == null ? "" : when), 176) : pick(176, when), cell(temp, 178)));
		for (String s : v) {
			c.add(small(s, 72));
		}
		c.add(DesignKit.push());
		return DesignKit.row(8, c.toArray(new JComponent[0]));
	}

	static JComponent threeStates() {
		String test = t("Test mode?", "Em teste?"), warning = t("warning", "aviso"), siren = t("siren", "sirene");
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("M", test, CH, .28, .22).sub(CoreMockups.yes() + " · " + CoreMockups.no()), new PlugInKit.Node("T", temperature(), CH, .72, .22).sub(t("0 to 200 °C", "0 a 200 °C")), new PlugInKit.Node("A", alarm(), CH, .5, .74).sub(off() + " · " + warning + " · " + siren).sel());
		JComponent rows = DesignKit.column(ways(0), DesignKit.gap(5), mute(t("The chances change at a value of Temperature.", "As chances mudam em um valor da Temperatura.")), DesignKit.gap(9),
				DesignKit.row(8, grip(false), label(t("When", "Quando"), 176), label(temperature(), 178), label(off(), 72), label(warning, 72), label(siren, 72), DesignKit.push()), DesignKit.gap(3), chances(test + " = " + CoreMockups.yes(), DesignKit.body(t("any value", "qualquer valor")), "100%", "0%", "0%"), DesignKit.gap(5),
				chances(t("Otherwise", "Senão"), DesignKit.row(6, DesignKit.body(t("below", "abaixo de")), small("80", 52), DesignKit.body("°C"), DesignKit.push()), "100%", "0%", "0%"), DesignKit.gap(5), chances(null, DesignKit.row(6, DesignKit.body(t("80 to", "80 a")), small("90", 52), DesignKit.body("°C"), DesignKit.push()), "5%", "95%", "0%"), DesignKit.gap(5),
				chances(null, DesignKit.body(t("from 90 °C up", "de 90 °C para cima")), "0%", "2%", "98%"), DesignKit.gap(8), DesignKit.row(20, DesignKit.link(t("Add a limit", "Adicionar um limite")), DesignKit.link(t("Add a case", "Adicionar um caso")), DesignKit.push()));
		return window(t("• alarm test.net", "• teste do alarme.net"), listOf(n, NUMERIC), canvasOf(n, List.of(new PlugInKit.Arc("M", "A", PlugInKit.Look.PLAIN, null, true), new PlugInKit.Arc("T", "A", PlugInKit.Look.PLAIN, null, true)), NUMERIC, panel(t("Table of ", "Tabela de ") + alarm(), mute(t("✓ Every line adds up to 100%", "✓ Todas as linhas somam 100%")), rows, DesignKit.link(t("As text", "Como texto")))),
				CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), named(alarm(), alarm()), DesignKit.gap(14), values(0), DesignKit.gap(10), DesignKit.row(6, DesignKit.chip(off()), DesignKit.chip(warning), DesignKit.chip(siren), DesignKit.push(), DesignKit.link(t("Edit…", "Editar…"))), DesignKit.gap(16), depends(test, temperature()), DesignKit.gap(16), CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4),
						PlugInKit.quiet(t("By limits, at 80 and 90 °C", "Por limites, em 80 e 90 °C"), 236), DesignKit.gap(8), DesignKit.row(0, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), DesignKit.gap(16), look()), t("3 nodes · 2 arcs", "3 nós · 2 arcos"));
	}

	// ---- 17: a table that is too large ----

	static JComponent tooLarge() {
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("L", load(), CH, .13, .2).sub("0–100 kW"), new PlugInKit.Node("V", speed(), CH, .36, .2).sub("0–3000 rpm"), new PlugInKit.Node("R", room(), CH, .61, .2).sub("0–50 °C"), new PlugInKit.Node("W", flow(), CH, .87, .2).sub("0–20 l/min"), new PlugInKit.Node("T", temperature(), CH, .5, .62).sub(t("0 to 200 °C", "0 a 200 °C")).sel());
		List<PlugInKit.Arc> a = new ArrayList<>();
		for (String q : new String[] { "L", "V", "R", "W" }) {
			a.add(new PlugInKit.Arc(q, "T", PlugInKit.Look.PLAIN, null, true));
		}
		JComponent canvas = CoreStatesMockups.banner(t("Temperature is too large to calculate: 33.6 million numbers. The limit is 4.2 million.", "Temperatura é grande demais para calcular: 33,6 milhões de números. O limite é 4,2 milhões."), canvasOf(n, a, NUMERIC, null));
		JComponent right = inspector(t("Chance node", "Nó de probabilidade"), named(temperature(), "Temp"), DesignKit.gap(14), values(1), DesignKit.gap(14), depends(load(), speed(), room(), flow()), DesignKit.gap(14), CoreMockups.head(t("Accuracy", "Precisão"), t("Change…", "Mudar…")), DesignKit.gap(5),
				PlugInKit.say(t("UnBBayes calculates each of these 5 nodes in 32 steps: 32 × 32 × 32 × 32 × 32 numbers.", "O UnBBayes calcula cada um destes 5 nós em 32 passos: 32 × 32 × 32 × 32 × 32 números."), 250), DesignKit.gap(12), DesignKit.strong(t("Two ways out", "Duas saídas")), DesignKit.gap(6), DesignKit.row(0, DesignKit.button(t("Use 16 steps for these 5", "Usar 16 passos nestes 5")), DesignKit.push()), DesignKit.gap(4),
				PlugInKit.quiet(t("1 million numbers. The answers get less close.", "1 milhão de números. As respostas ficam menos próximas."), 250), DesignKit.gap(10), PlugInKit.say(t("Or let Temperature depend on fewer nodes.", "Ou faça Temperatura depender de menos nós."), 250), DesignKit.gap(12), look());
		return window(t("• workshop.net", "• oficina.net"), listOf(n, NUMERIC), canvas, right, t("5 nodes · 4 arcs · one node is too large to calculate", "5 nós · 4 arcos · um nó é grande demais para calcular"));
	}

	// ---- 2 and 3: a node with states that depends on a number ----

	static JComponent stateInspector(String name, String a, String b, String how, boolean depends) {
		List<JComponent> c = new ArrayList<>(List.of(named(name, name.equals(stops()) ? t("Stops", "Para") : name.replace("?", "")), DesignKit.gap(14), values(0), DesignKit.gap(10), DesignKit.row(6, DesignKit.chip(a), DesignKit.chip(b), DesignKit.push(), DesignKit.link(t("Edit…", "Editar…"))), DesignKit.gap(16)));
		if (depends) {
			c.addAll(List.of(depends(temperature()), DesignKit.gap(16)));
		}
		c.addAll(List.of(CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4), PlugInKit.quiet(how, 236), DesignKit.gap(8), DesignKit.row(0, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), DesignKit.gap(16), look()));
		return CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), c.toArray(new JComponent[0]));
	}

	static JComponent ways(int on) {
		return DesignKit.row(0, DesignKit.segments(on, t("By limits", "Por limites"), t("By a curve", "Por uma curva"), t("My own table", "Minha própria tabela")), DesignKit.push());
	}

	static JComponent limitsBody() {
		JComponent rows = DesignKit.column(ways(0), DesignKit.gap(5), mute(t("The chances change at a value of Temperature.", "As chances mudam em um valor da Temperatura.")), DesignKit.gap(10), DesignKit.row(8, label(temperature(), 210), label(on(), 72), label(off(), 72), DesignKit.push()), DesignKit.gap(3),
				DesignKit.row(8, cell(DesignKit.row(6, DesignKit.body(t("below", "abaixo de")), small("90", 56), DesignKit.body("°C"), DesignKit.push()), 210), small("0%", 72), small("100%", 72), DesignKit.push()), DesignKit.gap(6), DesignKit.row(8, DesignKit.fixed(DesignKit.body(t("from 90 °C up", "de 90 °C para cima")), 210), small("100%", 72), small("0%", 72), DesignKit.push()), DesignKit.gap(9),
				DesignKit.row(0, DesignKit.link(t("Add a limit", "Adicionar um limite")), DesignKit.push()));
		JComponent plot = DesignKit.fixed(MebnLearningMockups.draw(230, 126, g -> {
			Rectangle2D r = new Rectangle2D.Double(4, 26, 222, 70);
			double x = 4 + 222 * 50 / 90d;
			g.setColor(DesignKit.alpha(DesignKit.p.accent(), DesignKit.p.isDarkPalette() ? 60 : 30));
			g.fill(new Rectangle2D.Double(x, 8, 226 - x, 88));
			curve(g, r, before().temp, 40, 130, top(before().temp), DesignKit.p.mutedText(), true);
			g.setColor(DesignKit.p.accent());
			g.fill(new Rectangle2D.Double(x - 1, 8, 2, 92));
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(4, 96, 222, 1));
			words(g, off(), x - 8, 20, Font.BOLD, 11.5f, DesignKit.p.text(), 1);
			words(g, on(), x + 8, 20, Font.BOLD, 11.5f, DesignKit.p.text(), -1);
			words(g, "40", 4, 112, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, "90", x, 112, Font.BOLD, 11f, DesignKit.p.text(), 0);
			words(g, "130 °C", 226, 112, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
		}), 230);
		return DesignKit.row(14, rows, plot);
	}

	static JComponent limits() {
		return app(0, side("A"), model("A", panel(t("Table of ", "Tabela de ") + alarm(), mute(t("✓ Every line adds up to 100%", "✓ Todas as linhas somam 100%")), limitsBody(), DesignKit.link(t("As text", "Como texto")))),
				stateInspector(alarm(), on(), off(), t("By limits: on from 90 °C up", "Por limites: ligado a partir de 90 °C"), true), t("5 nodes · 4 arcs", "5 nós · 4 arcos"));
	}

	static JComponent formula() {
		String yes = CoreMockups.yes();
		JComponent rows = DesignKit.column(ways(1), DesignKit.gap(5), mute(t("The chance grows little by little with Temperature.", "A chance cresce aos poucos com a Temperatura.")), DesignKit.gap(10), DesignKit.row(8, cell(DesignKit.row(6, DesignKit.body(t("Chance of", "Chance de")), pick(66, yes), DesignKit.body(t("is 50% at", "é 50% em")), DesignKit.push()), 226), small("95", 56), DesignKit.body("°C"), DesignKit.push()), DesignKit.gap(8), DesignKit.row(8, DesignKit.fixed(DesignKit.body(t("and 90% at", "e 90% em")), 226), small("106", 56), DesignKit.body("°C"), DesignKit.push()), DesignKit.gap(10),
				PlugInKit.quiet(t("As text: categorical(softmax([0.2 * Temp - 19, 0]))", "Como texto: categorical(softmax([0.2 * Temp - 19, 0]))"), 430));
		JComponent plot = DesignKit.fixed(MebnLearningMockups.draw(230, 126, g -> {
			Path2D c = new Path2D.Double();
			for (int i = 0; i <= 100; i++) {
				double v = 60 + 70 * i / 100d, x = 30 + 196 * i / 100d, y = 96 - 84 * stop(v);
				if (i == 0) {
					c.moveTo(x, y);
				} else {
					c.lineTo(x, y);
				}
			}
			g.setColor(DesignKit.p.divider());
			g.fill(new Rectangle2D.Double(30, 12, 196, 1));
			g.fill(new Rectangle2D.Double(30, 54, 196, 1));
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(30, 96, 196, 1));
			g.setColor(DesignKit.p.accent());
			g.setStroke(new BasicStroke(2f));
			g.draw(c);
			for (double v : new double[] { 95, 106 }) {
				double x = 30 + 196 * (v - 60) / 70, y = 96 - 84 * stop(v);
				g.setColor(DesignKit.p.accent());
				g.fill(new Ellipse2D.Double(x - 4.5, y - 4.5, 9, 9));
				words(g, "" + (int) v, x, 112, Font.BOLD, 11f, DesignKit.p.text(), 0);
			}
			words(g, "100%", 26, 16, Font.PLAIN, 10.5f, DesignKit.p.mutedText(), 1);
			words(g, "50%", 26, 58, Font.PLAIN, 10.5f, DesignKit.p.mutedText(), 1);
			words(g, "60", 30, 112, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, "130 °C", 226, 112, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
		}), 230);
		return app(0, side("S"), model("S", panel(t("Table of ", "Tabela de ") + stops(), mute(""), DesignKit.row(14, rows, plot), DesignKit.link(t("As text", "Como texto")))),
				stateInspector(stops(), yes, CoreMockups.no(), t("By a curve: 50% at 95 °C, 90% at 106 °C", "Por uma curva: 50% em 95 °C, 90% em 106 °C"), true), t("5 nodes · 4 arcs", "5 nós · 4 arcos"));
	}

	// ---- 4: the calculation steps ----

	/** Where one step ends and the next begins: Alarm's limit, two of the user's, and automatic ones up to 32 steps, at equal probability. */
	static List<double[]> edges() {
		List<double[]> e = new ArrayList<>(List.of(new double[] { 80, 1 }, new double[] { 90, 2 }, new double[] { 100, 1 }));
		for (int i = 1; i <= 28; i++) {
			e.add(new double[] { quantile(before().temp, i / 29d), 0 });
		}
		return e;
	}

	static JComponent stepsBody() {
		JComponent plot = DesignKit.pref(MebnLearningMockups.draw(700, 122, g -> {
			double w = 700;
			Rectangle2D r = new Rectangle2D.Double(0, 20, w, 78);
			curve(g, r, before().temp, 40, 130, top(before().temp), DesignKit.p.mutedText(), true);
			for (double[] e : edges()) {
				double x = w * (e[0] - 40) / 90;
				g.setColor(e[1] == 0 ? DesignKit.alpha(DesignKit.p.mutedText(), 120) : e[1] == 1 ? DesignKit.p.accent() : CH.line());
				g.fill(new Rectangle2D.Double(x - (e[1] == 0 ? .5 : 1.25), e[1] == 0 ? 62 : 16, e[1] == 0 ? 1 : 2.5, e[1] == 0 ? 36 : 82));
				if (e[1] > 0) {
					words(g, (int) e[0] + (e[1] == 2 ? " · " + alarm() : t(" · yours", " · seu")), x, 11, Font.BOLD, 11.5f, DesignKit.p.text(), 0);
				}
			}
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(0, 98, w, 1));
			for (int v = 40; v <= 130; v += 30) {
				words(g, v + (v == 130 ? " °C" : ""), w * (v - 40) / 90, 114, Font.PLAIN, 11f, DesignKit.p.mutedText(), v == 40 ? -1 : v == 130 ? 1 : 0);
			}
		}), 700, 122);
		JComponent body = DesignKit.column(DesignKit.wide(plot), DesignKit.gap(8), DesignKit.row(8, DesignKit.body(t("Steps", "Passos")), small("32", 48), DesignKit.gap(1), DesignKit.body(t("A step always ends at", "Um passo sempre termina em")), DesignKit.chip("80  ×"), DesignKit.chip(t("90 · for Alarm", "90 · para Alarme")), DesignKit.chip("100  ×"), small("", 48), DesignKit.button(t("Add", "Adicionar")), DesignKit.push()), DesignKit.gap(8),
				PlugInKit.quiet(t("UnBBayes calculates with numbers in steps, like a ruler. More steps are closer and take longer. 90 can't be removed while Alarm changes there.", "O UnBBayes calcula com números em passos, como em uma régua. Mais passos são mais próximos e demoram mais. 90 não pode ser removido enquanto o Alarme muda ali."), 690));
		return body;
	}

	static JComponent accuracy() {
		JComponent body = stepsBody();
		return app(0, side("T"), model("T", panel(t("Accuracy of ", "Precisão de ") + temperature(), mute(t("2,048 numbers to calculate", "2.048 números para calcular")), body)), numberInspector(true), t("5 nodes · 4 arcs", "5 nós · 4 arcos"));
	}

	// ---- 5 to 7: beliefs ----

	static JComponent canvas(Answer a, String sel, String... label) {
		PlugInKit.Node f = new PlugInKit.Node("F", faulty(), CH, .25, .14).rows(new Object[] { CoreMockups.yes(), a.faulty }, new Object[] { CoreMockups.no(), 1 - a.faulty }), l = new PlugInKit.Node("L", load(), CH, .74, .14).rows(new Object[] { "", 0d }), x = new PlugInKit.Node("T", temperature(), CH, .5, .5).rows(new Object[] { "", 0d }),
				al = new PlugInKit.Node("A", alarm(), CH, .25, .85).rows(new Object[] { on(), a.alarm }, new Object[] { off(), 1 - a.alarm }), s = new PlugInKit.Node("S", stops(), CH, .74, .85).rows(new Object[] { CoreMockups.yes(), a.stops }, new Object[] { CoreMockups.no(), 1 - a.stops });
		List<PlugInKit.Node> n = List.of(f, l, x, al, s);
		n.stream().filter(q -> q.id.equals(sel)).forEach(PlugInKit.Node::sel);
		f.mark = label[0];
		al.mark = label[3];
		s.mark = label[4];
		return new Net(n, arcs(null), Map.of("L", new Num(a.load, 0, 100, KW, null, label[1]), "T", new Num(a.temp, 40, 130, C, a.seen, label[2])));
	}

	static String[] likely(Answer a) {
		boolean point = a.seen != null && a.seen[0] == a.seen[1];
		String f = a.seen == null ? "" : CLOSE + " ", c = point ? "" : CLOSE + " ";
		return new String[] { CoreMockups.no() + "  " + f + DesignKit.percent(1 - a.faulty), CLOSE + " " + one(mean(a.load)) + KW, CLOSE + " " + one(mean(a.temp)) + C, off() + "  " + c + DesignKit.percent(1 - a.alarm), CoreMockups.no() + "  " + c + DesignKit.percent(1 - a.stops) };
	}

	/** The distribution in the panel: now in blue, before the evidence as a dashed line. */
	static JComponent big(double[] now, double[] was, double lo, double hi, String unit) {
		return DesignKit.wide(MebnLearningMockups.draw(254, 112, g -> {
			Rectangle2D r = new Rectangle2D.Double(0, 4, 254, 84);
			double top = Math.max(top(now), was == null ? 0 : top(was));
			curve(g, r, now, lo, hi, top, DesignKit.p.accent(), true);
			if (was != null) {
				curve(g, r, was, lo, hi, top, DesignKit.p.text(), false);
			}
			double m = 254 * (mean(now) - lo) / (hi - lo);
			g.setColor(DesignKit.p.text());
			g.fill(new Rectangle2D.Double(m - 1, 78, 2, 14));
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(0, 88, 254, 1));
			words(g, "" + (int) lo, 0, 105, Font.PLAIN, 11f, DesignKit.p.mutedText(), -1);
			words(g, (int) hi + unit, 254, 105, Font.PLAIN, 11f, DesignKit.p.mutedText(), 1);
		}));
	}

	static JComponent know(int on, String from, String to) {
		return know(on, from, to, "°C");
	}

	static JComponent know(int on, String from, String to, String unit) {
		return DesignKit.column(DesignKit.strong(t("What do you know about it?", "O que você já sabe?")), DesignKit.gap(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), on == 0), DesignKit.gap(4), DesignKit.row(4, tight(t("It is", "É"), on == 1), small(on == 1 ? from : "", 56), DesignKit.body(unit), DesignKit.push()), DesignKit.gap(4),
				DesignKit.row(4, tight(t("From", "De"), on == 2), small(on == 2 ? from : "", 52), DesignKit.body(t("to", "a")), small(on == 2 ? to : "", 52), DesignKit.body(unit), DesignKit.push()));
	}

	/** Why the numbers have the sign ≈. */
	static JComponent close(String why) {
		return DesignKit.column(CoreMockups.head(t("≈ Close, not exact", "≈ Próximo, não exato"), t("Accuracy…", "Precisão…")), DesignKit.gap(3), PlugInKit.quiet(why, 250));
	}

	static JComponent above(String... names) {
		List<JComponent> c = new ArrayList<>(List.of(CoreMockups.head(t("Depends on", "Depende de"), t("Edit in Model", "Editar no Modelo")), DesignKit.gap(3)));
		for (int i = 0; i < names.length; i += 2) {
			c.add(DesignKit.item(-8, names[i].startsWith(load()) ? bellIcon() : DesignKit.glyph(CH), names[i], names[i + 1], false));
		}
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	static JComponent chanceOf(double v) {
		return DesignKit.row(6, DesignKit.body(t("Chance of", "Chance de")), small("90", 44), DesignKit.body(t("°C or more", "°C ou mais")), DesignKit.push(), DesignKit.strong(DesignKit.percent(v)));
	}

	static JComponent expect(Answer a, int px) {
		return PlugInKit.say(t("The average is <b>" + one(mean(a.temp)) + " °C</b>. In 9 of 10 cases it is between " + Math.round(quantile(a.temp, .05)) + " and " + Math.round(quantile(a.temp, .95)) + " °C.", "A média é <b>" + one(mean(a.temp)) + " °C</b>. Em 9 de cada 10 casos, fica entre " + Math.round(quantile(a.temp, .05)) + " e " + Math.round(quantile(a.temp, .95)) + " °C."), px);
	}

	static JComponent zoomed() {
		return DesignKit.caption(t("The curve shows only 40 to 130 °C.", "A curva mostra só de 40 a 130 °C."));
	}

	static JComponent tight(String s, boolean on) {
		JRadioButton b = new JRadioButton(s, on);
		b.setOpaque(false);
		b.setFont(DesignKit.font(Font.PLAIN, 13f));
		return b;
	}

	static JComponent beliefs() {
		Answer a = before();
		String[] l = likely(a);
		JComponent right = inspector(temperature(), CoreMockups.head(t("What to expect", "O que esperar"), null), DesignKit.gap(6), big(a.temp, null, 40, 130, C), DesignKit.gap(2), zoomed(), DesignKit.gap(8), expect(a, 250), DesignKit.gap(10), chanceOf(a.alarm), DesignKit.gap(16),
				know(0, "", ""), DesignKit.gap(16), above(faulty(), l[0], load(), l[1]), DesignKit.gap(16), close(t("Temperature uses the value of Load in a formula. UnBBayes calculates it in 32 steps.", "Temperatura usa o valor da Carga em uma fórmula. O UnBBayes calcula em 32 passos.")));
		return app(1, side("T", l), canvas(a, "T", null, CLOSE, CLOSE, CLOSE, CLOSE), right, t("Junction tree · 0.01 s · ≈ is close, not exact", "Árvore de junção · 0,01 s · ≈ é próximo, não exato"));
	}

	static JComponent seenList(String what) {
		return DesignKit.column(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("1")), DesignKit.gap(6), DesignKit.item(0, CoreMockups.seenIcon(), temperature(), what + "  ×", false), DesignKit.gap(14));
	}

	static JComponent value() {
		Answer a = calculate(new double[] { 88, 88 });
		observed = "T";
		JComponent list = nodes("L", likely(a));
		observed = null;
		JComponent right = inspector(load(), CoreMockups.head(t("What the evidence changed", "O que as evidências mudaram"), null), DesignKit.gap(8), big(a.load, before().load, 0, 100, KW), DesignKit.gap(4), DesignKit.caption(t("- - -  before any evidence", "- - -  antes das evidências")), DesignKit.gap(10),
				PlugInKit.say(t("This observation raised the average load from " + one(mean(before().load)) + " to <b>" + one(mean(a.load)) + " kW</b>.", "Esta observação aumentou a carga média de " + one(mean(before().load)) + " para <b>" + one(mean(a.load)) + " kW</b>."), 250), DesignKit.gap(16),
				know(0, "", "", "kW"), DesignKit.gap(16), close(t("UnBBayes calculates Load in 32 steps.", "O UnBBayes calcula a Carga em 32 passos.")));
		return app(1, CoreMockups.top(DesignKit.column(seenList("88" + C), list)), canvas(a, "L", CLOSE, CLOSE, null, null, null), right, t("Temperature observed: 88 °C · junction tree · ≈ is close, not exact", "Temperatura observada: 88 °C · árvore de junção · ≈ é próximo, não exato"));
	}

	/** @param outside the user typed a value outside the lowest and the highest, so nothing was observed */
	static JComponent between(boolean outside) {
		Answer a = outside ? before() : calculate(new double[] { 80, 92 });
		String[] l = likely(a);
		if (outside) {
			JComponent know = DesignKit.column(DesignKit.strong(t("What do you know about it?", "O que você já sabe?")), DesignKit.gap(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), false), DesignKit.gap(4), DesignKit.row(4, tight(t("It is", "É"), true), wrong("250", 56), DesignKit.body("°C"), DesignKit.push()), DesignKit.gap(8),
					DesignKit.note(t("<b>This isn't used.</b> Temperature goes from 0 to 200 °C.", "<b>Isto não é usado.</b> Temperatura vai de 0 a 200 °C."), 172, true), DesignKit.gap(6), DesignKit.row(0, DesignKit.link(t("Change the highest value", "Mudar o valor máximo")), DesignKit.push()), DesignKit.gap(8),
					DesignKit.row(4, tight(t("From", "De"), false), small("", 52), DesignKit.body(t("to", "a")), small("", 52), DesignKit.body("°C"), DesignKit.push()));
			JComponent right = inspector(temperature(), CoreMockups.head(t("What to expect", "O que esperar"), null), DesignKit.gap(6), big(a.temp, null, 40, 130, C), DesignKit.gap(2), zoomed(), DesignKit.gap(8), expect(a, 250), DesignKit.gap(10), chanceOf(a.alarm), DesignKit.gap(16), know);
			return app(1, side("T", l), canvas(a, "T", null, CLOSE, CLOSE, CLOSE, CLOSE), right, t("Nothing observed yet: 250 is above the highest value of Temperature, 200 °C", "Nada observado ainda: 250 está acima do valor máximo de Temperatura, 200 °C"));
		}
		observed = "T";
		JComponent list = nodes(null, l);
		observed = null;
		JComponent right = inspector(temperature(), CoreMockups.head(t("What the evidence changed", "O que as evidências mudaram"), null), DesignKit.gap(6), big(a.temp, before().temp, 40, 130, C), DesignKit.gap(3), DesignKit.caption(t("- - -  before any evidence", "- - -  antes das evidências")), DesignKit.gap(8),
				PlugInKit.say(t("Between 80 and 92 °C, the average is now <b>" + one(mean(a.temp)) + " °C</b>. It was " + one(mean(before().temp)) + " °C.", "Entre 80 e 92 °C, a média agora é <b>" + one(mean(a.temp)) + " °C</b>. Era " + one(mean(before().temp)) + " °C."), 250), DesignKit.gap(10), chanceOf(a.alarm), DesignKit.gap(16),
				know(2, "80", "92"), DesignKit.gap(16), above(faulty(), l[0], load(), l[1]), DesignKit.gap(16), close(t("For this answer, a calculation step also ends at 80 and at 92. Your network didn't change.", "Para esta resposta, um passo de cálculo também termina em 80 e em 92. Sua rede não mudou.")));
		return app(1, CoreMockups.top(DesignKit.column(seenList("80" + t(" to ", " a ") + "92" + C), list)), canvas(a, "T", CLOSE, CLOSE, null, CLOSE, CLOSE), right, t("Temperature observed: 80 to 92 °C · junction tree · ≈ is close, not exact", "Temperatura observada: 80 a 92 °C · árvore de junção · ≈ é próximo, não exato"));
	}

	static JComponent wrong(String s, int w) {
		JComponent f = small(s, w);
		((JComponent) (f instanceof JTextField ? f : f.getComponent(0))).putClientProperty("JComponent.outline", DesignKit.p.warning());
		return f;
	}

	// ---- 18: four machines, as Core draws a larger network: small boxes and one open card ----

	static final double[][] MACHINES = { { .1, 60 }, { .1, 75 }, { .2, 50 }, { .05, 40 } };

	static JComponent large() {
		List<PlugInKit.Node> n = new ArrayList<>();
		List<PlugInKit.Arc> arcs = new ArrayList<>();
		Map<String, Num> numbers = new HashMap<>();
		double[] col = { .125, .37, .66, .865 };
		double run = 1;
		List<String[]> list = new ArrayList<>();
		for (int k = 0; k < 4; k++) {
			boolean open = k == 1;
			Answer a = calculate(open ? new double[] { 90, 200 } : null, MACHINES[k][0], MACHINES[k][1]);
			run *= 1 - a.stops;
			String i = " " + (k + 1), c = open ? t("on", "ligado") : a.alarm > .5 ? on() : off();
			double d = open ? .09 : .055;
			n.add(new PlugInKit.Node("F" + k, t("Fault", "Defeito") + i, CH, col[k] - d, .1).sub(best(a.faulty, open)));
			n.add(new PlugInKit.Node("L" + k, load() + i, CH, col[k] + d, open ? .1 : .23).sub(CLOSE + " " + one(mean(a.load)) + KW));
			PlugInKit.Node x = new PlugInKit.Node("T" + k, t("Temp.", "Temp.") + i, CH, col[k], .41);
			n.add(open ? x.rows(new Object[] { "", 0d }).sel() : x.sub(CLOSE + " " + one(mean(a.temp)) + C));
			if (open) {
				numbers.put("T1", new Num(a.temp, 40, 130, C, null, CLOSE));
			}
			n.add(new PlugInKit.Node("A" + k, alarm() + i, CH, col[k] - d, .62).sub(open ? "✓ " + c : c + " " + CLOSE + " " + DesignKit.percent(Math.max(a.alarm, 1 - a.alarm))));
			n.add(new PlugInKit.Node("S" + k, t("Stops", "Para") + i, CH, col[k] + d, .74).sub(best(a.stops, true)));
			for (String[] e : new String[][] { { "F", "T" }, { "L", "T" }, { "T", "A" }, { "T", "S" } }) {
				arcs.add(new PlugInKit.Arc(e[0] + k, e[1] + k, PlugInKit.Look.PLAIN, null, false));
			}
			arcs.add(new PlugInKit.Arc("S" + k, "E"));
			list.add(new String[] { temperature() + i, CLOSE + " " + one(mean(a.temp)) + C });
			if (open) {
				openAnswer = a;
			}
		}
		n.add(new PlugInKit.Node("E", t("Production stops?", "A produção para?"), CH, .5, .91).sub(best(1 - run, true)));
		System.out.printf("wrote large: production stops %.4f%n", 1 - run);
		List<JComponent> l = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("1")), DesignKit.gap(6), DesignKit.item(0, CoreMockups.seenIcon(), alarm() + " 2", on() + "  ×", false), DesignKit.gap(14), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		l.add(DesignKit.item(0, DesignKit.glyph(CH), t("Production stops?", "A produção para?"), best(1 - run, true), false));
		for (int k = 0; k < 4; k++) {
			for (int q = 0; q < n.size(); q++) {
				PlugInKit.Node x = n.get(q);
				if (x.id.endsWith("" + k) && !x.id.equals("A1")) {
					l.add(DesignKit.item(0, x.id.startsWith("L") || x.id.startsWith("T") ? bellIcon() : DesignKit.glyph(CH), x.label, x.sub == null ? list.get(k)[1] : x.sub, x.sel));
				}
			}
		}
		Answer a = openAnswer;
		JComponent right = inspector(t("Temp. 2", "Temp. 2"), CoreMockups.head(t("What to expect", "O que esperar"), null), DesignKit.gap(6), big(a.temp, null, 40, 130, C), DesignKit.gap(2), zoomed(), DesignKit.gap(8), expect(a, 250), DesignKit.gap(16), know(0, "", ""), DesignKit.gap(16), above(t("Fault", "Defeito") + " 2", best(a.faulty, true), load() + " 2", CLOSE + " " + one(mean(a.load)) + KW), DesignKit.gap(16), close(t("UnBBayes calculates each number in 32 steps.", "O UnBBayes calcula cada número em 32 passos.")));
		JComponent page = CoreMockups.document(1, null, CoreMockups.top(DesignKit.column(l.toArray(new JComponent[0]))), new Net(n, arcs, numbers), right);
		return AssistantMockups.window(false, new String[] { t("Start", "Início"), t("workshop floor.net", "chão de fábrica.net") }, 1, page, t("Alarm 2 observed: on · 21 nodes, 8 of them numbers · ≈ is close, not exact", "Alarme 2 observado: ligado · 21 nós, 8 deles números · ≈ é próximo, não exato"), null);
	}

	static Answer openAnswer;

	static String best(double yes, boolean close) {
		return (yes > .5 ? CoreMockups.yes() : CoreMockups.no()) + (close ? " " + CLOSE + " " : " ") + DesignKit.percent(Math.max(yes, 1 - yes));
	}

	// ---- 20 to 22: the same in the window of UnBBayes 4.x ----

	static JComponent todayWindow(JComponent inner) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.pad(DesignKit.row(0, AssistantMockups.icons("file-plus", "folder-open", "save", null, "sun", "moon", "monitor", null, "layers-2", "rows-2", "columns-2", null, "circle-question-mark"), DesignKit.push()), 10, 14, 10, 14), BorderLayout.NORTH);
		x.add(DesignKit.pad(DesignKit.edge(inner, 1, 1, 1, 1), 0, 4, 4, 4));
		return x;
	}

	static JComponent todayTitle(JComponent... below) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.pad(DesignKit.row(6, DesignKit.body(t("machine [machine.net]", "máquina [máquina.net]")), DesignKit.push(), DesignKit.body("–   □   ×")), 6, 12, 4, 12)));
		c.addAll(List.of(below));
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	static JComponent status(String s) {
		return DesignKit.edge(DesignKit.pad(DesignKit.row(0, DesignKit.body(s), DesignKit.push(), DesignKit.body("100%")), 4, 10, 5, 10), 1, 0, 0, 0);
	}

	static List<PlugInKit.Node> plain(String sel) {
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("F", faulty(), CH, .3, .14), new PlugInKit.Node("L", load(), CH, .7, .14), new PlugInKit.Node("T", temperature(), CH, .5, .5), new PlugInKit.Node("A", alarm(), CH, .3, .86), new PlugInKit.Node("S", stops(), CH, .7, .86));
		n.stream().filter(x -> x.id.equals(sel)).forEach(PlugInKit.Node::sel);
		return n;
	}

	static final String[] EDIT = { "printer", "scan-eye", "image-down", "table-print", "table-preview", "table-save", null, "mouse-pointer-2", "bn-node-probabilistic", "bn-node-decision", "bn-node-utility", "bn-edge", "trash-2", null, "bn-compile", "gauge", null, "settings", "list-tree", null, "search", "funnel", "expand" };

	/** The editor of 4.x: the name, the tabs of the node with a line that says how it is, their content, and the network. */
	static JComponent todayEditor(String brief, String name, int values, int tab, JComponent[] ok, JComponent body, Net net) {
		JComponent head = DesignKit.row(10, DesignKit.body(t("Name:", "Nome:")), DesignKit.fixed(DesignKit.field(brief, ""), 200), DesignKit.bar(), DesignKit.body(t("Values:", "Valores:")), DesignKit.segments(values, t("States", "Estados"), t("A number", "Um número")), DesignKit.bar(), DesignKit.body(t("Description:", "Descrição:")), DesignKit.fixed(DesignKit.field(name, ""), 380), DesignKit.push());
		List<JComponent> l = new ArrayList<>(List.of(cell(values == 1 ? DesignKit.tabs(tab, t("Distribution", "Distribuição"), t("Accuracy", "Precisão")) : DesignKit.tabs(0, t("Table", "Tabela")), values == 1 ? 210 : 90)));
		l.addAll(Arrays.asList(ok));
		l.add(DesignKit.push());
		JComponent tabs = DesignKit.column(DesignKit.pad(DesignKit.row(12, l.toArray(new JComponent[0])), 0, 10, 0, 14), DesignKit.pad(body, 8, 14, 10, 14));
		JPanel inner = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		inner.add(DesignKit.edge(todayTitle(DesignKit.pad(DesignKit.row(0, AssistantMockups.icons(EDIT), DesignKit.push()), 5, 12, 8, 12), DesignKit.pad(head, 2, 12, 6, 12), tabs), 0, 0, 1, 0), BorderLayout.NORTH);
		inner.add(PlugInKit.still(net));
		inner.add(status(t("Ready", "Pronto")), BorderLayout.SOUTH);
		return todayWindow(inner);
	}

	static Net todayNet(String sel) {
		Num any = new Num(null, 0, 0, "", null, "");
		return new Net(plain(sel), arcs(sel), Map.of("L", any, "T", any));
	}

	static JComponent todayRange() {
		return DesignKit.column(DesignKit.row(8, label(t("Lowest", "Mínimo"), 64), label(t("Highest", "Máximo"), 64), label(t("Unit", "Unidade"), 64), DesignKit.push()), DesignKit.gap(3), DesignKit.row(8, small("0", 64), small("200", 64), small("°C", 64), DesignKit.push()), DesignKit.gap(8), CoreMockups.box(t("Whole numbers only", "Só números inteiros"), false));
	}

	static JComponent todayDistribution(boolean wrong) {
		JComponent rows = DesignKit.column(caseLines(wrong), DesignKit.row(20, DesignKit.link(t("Add a case", "Adicionar um caso")), DesignKit.link(t("As text", "Como texto")), DesignKit.push()), DesignKit.gap(9),
				wrong ? PlugInKit.say(t("<b>Laod</b> isn't a node that Temperature depends on. A formula can use Load.", "<b>Laod</b> não é um nó de que Temperatura depende. Uma fórmula pode usar Carga."), 480) : PlugInKit.quiet(t("The first line that matches is used. Drag a line to move it.", "Vale a primeira linha que combina. Arraste uma linha para movê-la."), 480), DesignKit.gap(4),
				wrong ? PlugInKit.quiet(t("Your text stays here. Compiling waits until the formula is right.", "Seu texto fica aqui. A compilação espera até a fórmula estar certa."), 480) : PlugInKit.quiet(t("Std. dev. 10: about 2 in 3 values fall between 85 and 105.", "Desvio 10: cerca de 2 em cada 3 valores ficam entre 85 e 105."), 480));
		return todayEditor("Temp", temperature(), 1, 0, wrong ? new JComponent[] { DesignKit.fixed(warn(t("! A name in the formula isn't known", "! Um nome na fórmula é desconhecido")), 262), DesignKit.button(t("Use Load", "Usar Carga")) } : new JComponent[] { mute(t("✓ Kept between 0 and 200 °C", "✓ Mantida entre 0 e 200 °C")) },
				DesignKit.row(24, DesignKit.fixed(todayRange(), 240), DesignKit.fixed(rows, 520), twoCurves(), DesignKit.push()), todayNet("T"));
	}

	static JComponent todayLimits() {
		return todayEditor(alarm(), alarm(), 0, 0, new JComponent[] { mute(t("✓ Every line adds up to 100%", "✓ Todas as linhas somam 100%")), DesignKit.link(t("As text", "Como texto")) }, DesignKit.row(24, cell(limitsBody(), 760), DesignKit.push()), todayNet("A"));
	}

	static JComponent todayAccuracy() {
		return todayEditor("Temp", temperature(), 1, 1, new JComponent[] { mute(t("2,048 numbers to calculate", "2.048 números para calcular")) }, DesignKit.row(0, cell(stepsBody(), 760), DesignKit.push()), todayNet("T"));
	}

	static JComponent todayTooLarge() {
		List<PlugInKit.Node> n = List.of(new PlugInKit.Node("L", load(), CH, .2, .2), new PlugInKit.Node("V", speed(), CH, .4, .2), new PlugInKit.Node("R", room(), CH, .6, .2), new PlugInKit.Node("W", flow(), CH, .8, .2), new PlugInKit.Node("T", temperature(), CH, .5, .72).sel());
		List<PlugInKit.Arc> a = new ArrayList<>();
		Map<String, Num> m = new HashMap<>();
		for (PlugInKit.Node x : n) {
			m.put(x.id, new Num(null, 0, 0, "", null, ""));
			if (!x.id.equals("T")) {
				a.add(new PlugInKit.Arc(x.id, "T", PlugInKit.Look.PLAIN, null, true));
			}
		}
		JComponent body = DesignKit.column(PlugInKit.say(t("UnBBayes calculates each of these 5 nodes in 32 steps: 32 × 32 × 32 × 32 × 32 = 33.6 million numbers. The limit is 4.2 million.", "O UnBBayes calcula cada um destes 5 nós em 32 passos: 32 × 32 × 32 × 32 × 32 = 33,6 milhões de números. O limite é 4,2 milhões."), 700), DesignKit.gap(12),
				DesignKit.row(12, DesignKit.button(t("Use 16 steps for these 5", "Usar 16 passos nestes 5")), DesignKit.caption(t("1 million numbers. The answers get less close.", "1 milhão de números. As respostas ficam menos próximas.")), DesignKit.push()), DesignKit.gap(12), PlugInKit.say(t("Or let Temperature depend on fewer nodes. You can save the network as it is.", "Ou faça Temperatura depender de menos nós. Você pode salvar a rede como está."), 700));
		return todayEditor("Temp", temperature(), 1, 1, new JComponent[] { DesignKit.fixed(warn(t("! Temperature is too large to calculate", "! Temperatura é grande demais para calcular")), 320) }, DesignKit.row(0, cell(body, 760), DesignKit.push()), new Net(n, a, m));
	}

	static JComponent todayAllCases() {
		JPanel inner = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		inner.add(DesignKit.pad(DesignKit.row(6, DesignKit.body(temperature() + t(" [workshop.net]", " [oficina.net]")), DesignKit.push(), DesignKit.body("–   □   ×")), 6, 12, 4, 12), BorderLayout.NORTH);
		inner.add(casesPage(true));
		return todayWindow(inner);
	}

	// ---- 23: a number whose chances the user filled in by steps, so nothing is known inside a step ----

	/** Ends of the steps, and the chance of each. The curve is replaced by flat steps where this is set. */
	static double[][] flat;

	static final double[][] AGE = { { 0, 5, 10, 20 }, { .3, .4, .3 } };

	static void flatSteps(Graphics2D g, Rectangle2D r) {
		double[] e = flat[0], p = flat[1];
		double top = 0, w = e[e.length - 1] - e[0];
		for (int i = 0; i < p.length; i++) {
			top = Math.max(top, p[i] / (e[i + 1] - e[i]));
		}
		for (int i = 0; i < p.length; i++) {
			double x = r.getX() + r.getWidth() * (e[i] - e[0]) / w, h = r.getHeight() * p[i] / (e[i + 1] - e[i]) / top, b = r.getWidth() * (e[i + 1] - e[i]) / w;
			Rectangle2D s = new Rectangle2D.Double(x, r.getMaxY() - h, b, h);
			g.setColor(DesignKit.alpha(DesignKit.p.accent(), DesignKit.p.isDarkPalette() ? 80 : 50));
			g.fill(s);
			g.setColor(DesignKit.p.accent());
			g.setStroke(new BasicStroke(1.5f));
			g.draw(s);
		}
	}

	static JComponent shares() {
		String age = t("Machine age", "Idade"), years = t(" years", " anos");
		double bad = .3 * .02 + .4 * .08 + .3 * .2;
		System.out.printf("wrote shares: faulty %.4f%n", bad);
		flat = AGE;
		PlugInKit.Node a = new PlugInKit.Node("G", age, CH, .5, .25).rows(new Object[] { "", 0d }).sel(), f = new PlugInKit.Node("F", faulty(), CH, .5, .7).rows(new Object[] { CoreMockups.yes(), bad }, new Object[] { CoreMockups.no(), 1 - bad });
		Net net = new Net(List.of(a, f), List.of(new PlugInKit.Arc("G", "F")), Map.of("G", new Num(null, 0, 20, years, null, "")));
		String most = "5" + t(" to ", " a ") + "10" + years;
		JComponent list = CoreMockups.top(DesignKit.column(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8), DesignKit.item(0, bellIcon(), age, t("5 to 10, ", "5 a 10, ") + DesignKit.percent(.4), true), DesignKit.item(0, DesignKit.glyph(CH), faulty(), best(bad, false), false)));
		JComponent plot = DesignKit.wide(MebnLearningMockups.draw(254, 112, g -> {
			flatSteps(g, new Rectangle2D.Double(1, 6, 252, 82));
			for (double v : AGE[0]) {
				words(g, (int) v + (v == 20 ? years : ""), 252 * v / 20 + (v == 0 ? 0 : v == 20 ? 2 : 0), 105, Font.PLAIN, 11f, DesignKit.p.mutedText(), v == 0 ? -1 : v == 20 ? 1 : 0);
			}
		}));
		JRadioButton is = new JRadioButton(t("It is", "É"));
		is.setOpaque(false);
		is.setEnabled(false);
		is.setFont(DesignKit.font(Font.PLAIN, 13f));
		JComponent know = DesignKit.column(DesignKit.strong(t("What do you know about it?", "O que você já sabe?")), DesignKit.gap(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), DesignKit.gap(4), DesignKit.row(6, tight(t("From", "De"), false), pick(60, "0"), DesignKit.body(t("to", "a")), pick(60, "5"), DesignKit.body(years.trim()), DesignKit.push()), DesignKit.gap(4), DesignKit.row(4, is, DesignKit.push()),
				DesignKit.pad(PlugInKit.quiet(t("One exact value can't be used, because nothing is known inside a step.", "Um valor exato não pode ser usado, porque nada se sabe dentro de um passo."), 225), 0, 22, 0, 0));
		JComponent right = inspector(age, CoreMockups.head(t("What to expect", "O que esperar"), null), DesignKit.gap(6), plot, DesignKit.gap(6), PlugInKit.say(t("Most likely <b>5 to 10 years</b>: 40.0%.", "O mais provável é <b>5 a 10 anos</b>: 40,0%."), 250), DesignKit.gap(4), PlugInKit.quiet(t("There is no average, because you filled in the chance of each step and nothing inside it.", "Não há média, porque você preencheu a chance de cada passo e nada dentro dele."), 250), DesignKit.gap(10),
				DesignKit.row(6, DesignKit.body(t("Chance of", "Chance de")), pick(56, "10"), DesignKit.body(t("or more", "ou mais")), DesignKit.push(), DesignKit.strong(DesignKit.percent(.3))), DesignKit.gap(16), know);
		JComponent page = CoreMockups.document(1, null, list, net, right);
		return AssistantMockups.window(false, new String[] { t("Start", "Início"), t("machine age.net", "idade da máquina.net") }, 1, page, t("Junction tree · 0.01 s", "Árvore de junção · 0,01 s"), null);
	}

	static JComponent treeNode(Icon i, String name, boolean on, String... rows) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.item(-6, i, name, null, on), DesignKit.gap(1)));
		for (int k = 0; k < rows.length; k += 2) {
			c.addAll(List.of(DesignKit.pad(DesignKit.row(6, DesignKit.body(rows[k]), DesignKit.push(), DesignKit.body(rows[k + 1])), 0, 26, 0, 8), DesignKit.gap(2)));
		}
		c.add(DesignKit.gap(6));
		return DesignKit.column(c.toArray(new JComponent[0]));
	}

	static String[] numbers(double[] p, String unit) {
		return new String[] { t("average", "média"), CLOSE + " " + one(mean(p)) + unit, t("9 of 10 cases", "9 de 10 casos"), CLOSE + " " + Math.round(quantile(p, .05)) + t(" to ", " a ") + Math.round(quantile(p, .95)) + unit };
	}

	/** In 4.x a small window beside the network has what the right panel of 5.0 has. It opens with a double-click on the node. */
	static JComponent todayBeliefs(boolean range) {
		Answer a = range ? calculate(new double[] { 80, 92 }) : before();
		String ab = CLOSE + " " + DesignKit.percent(a.alarm), nab = CLOSE + " " + DesignKit.percent(1 - a.alarm), sb = CLOSE + " " + DesignKit.percent(a.stops), nsb = CLOSE + " " + DesignKit.percent(1 - a.stops), q = range ? CLOSE + " " : "";
		JComponent tree = DesignKit.column(treeNode(DesignKit.glyph(CH), faulty(), false, CoreMockups.yes(), q + DesignKit.percent(a.faulty), CoreMockups.no(), q + DesignKit.percent(1 - a.faulty)), treeNode(bellIcon(), load(), false, numbers(a.load, KW)), range ? treeNode(CoreMockups.seenIcon(), temperature(), true, t("observed", "observada"), "80" + t(" to ", " a ") + "92" + C, t("average", "média"), CLOSE + " " + one(mean(a.temp)) + C) : treeNode(bellIcon(), temperature(), true, numbers(a.temp, C)),
				treeNode(DesignKit.glyph(CH), alarm(), false, on(), ab, off(), nab), treeNode(DesignKit.glyph(CH), stops(), false, CoreMockups.yes(), sb, CoreMockups.no(), nsb));
		JPanel pop = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		pop.setLayout(new BorderLayout());
		List<JComponent> in = new ArrayList<>(List.of(DesignKit.row(8, new JLabel(bellIcon()), DesignKit.section(temperature()), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), DesignKit.gap(10), big(a.temp, range ? before().temp : null, 40, 130, C), DesignKit.gap(3), range ? DesignKit.caption(t("- - -  before any evidence", "- - -  antes das evidências")) : zoomed(), DesignKit.gap(8),
				range ? PlugInKit.say(t("Between 80 and 92 °C, the average is now <b>" + one(mean(a.temp)) + " °C</b>. It was " + one(mean(before().temp)) + " °C.", "Entre 80 e 92 °C, a média agora é <b>" + one(mean(a.temp)) + " °C</b>. Era " + one(mean(before().temp)) + " °C."), 250) : expect(a, 250), DesignKit.gap(10), chanceOf(a.alarm), DesignKit.gap(14), know(range ? 2 : 0, "80", "92"), DesignKit.gap(14),
				range ? close(t("For this answer, a calculation step also ends at 80 and at 92. Your network didn't change.", "Para esta resposta, um passo de cálculo também termina em 80 e em 92. Sua rede não mudou.")) : close(t("Temperature uses the value of Load in a formula. UnBBayes calculates it in 32 steps.", "Temperatura usa o valor da Carga em uma fórmula. O UnBBayes calcula em 32 passos."))));
		pop.add(DesignKit.pad(PlugInKit.north(DesignKit.column(in.toArray(new JComponent[0]))), 12, 16, 14, 16));
		Net net = (Net) canvas(a, "T", q.isEmpty() ? null : CLOSE, CLOSE, range ? null : CLOSE, CLOSE, CLOSE);
		JPanel canvas = new JPanel(null) {
			@Override
			public void doLayout() {
				int h = Math.min(getHeight() - 28, pop.getPreferredSize().height + 6);
				net.setBounds(0, 0, getWidth() - 312, getHeight());
				pop.setBounds(getWidth() - 306, 14, 292, h);
			}

			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				DesignKit.grid(DesignKit.aa(g), getWidth(), getHeight());
			}
		};
		canvas.setBackground(DesignKit.p.canvas());
		canvas.add(pop);
		canvas.add(PlugInKit.still(net));
		JPanel inner = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		inner.add(DesignKit.edge(todayTitle(DesignKit.pad(DesignKit.row(0, AssistantMockups.icons("printer", "scan-eye", "image-down", null, "list-chevrons-down-up", "list-chevrons-up-down", "bn-propagate", null, "square-pen", "info", "bn-reset-evidence", "bn-remove-evidence", "funnel"), DesignKit.push()), 5, 12, 8, 12)), 0, 0, 1, 0), BorderLayout.NORTH);
		inner.add(DesignKit.edge(DesignKit.fixed(DesignKit.pad(PlugInKit.north(tree), 10, 10, 10, 6), 262), 0, 0, 0, 1), BorderLayout.WEST);
		inner.add(canvas);
		inner.add(status(t("Total Time: 0.01 seconds · ≈ is close, not exact", "Tempo total: 0,01 segundos · ≈ é próximo, não exato")), BorderLayout.SOUTH);
		return todayWindow(inner);
	}

	// ---- 8: the junction tree of asia.net, as UnBBayes builds it ----

	static JComponent junctionTree() {
		String[][] nodes = { { "S", "L", "B" }, { "L", "E", "B" }, { "T", "L", "E" }, { "E", "X" }, { "E", "B", "D" }, { "A", "T" } };
		double[][] at = { { .5, .13 }, { .5, .45 }, { .17, .45 }, { .83, .45 }, { .5, .8 }, { .17, .8 } };
		int[][] links = { { 0, 1 }, { 1, 2 }, { 1, 3 }, { 1, 4 }, { 2, 5 } };
		String[][] shared = { { "L", "B" }, { "L", "E" }, { "E" }, { "E", "B" }, { "T" } };
		JComponent c = new JComponent() {
			Rectangle2D box(int i) {
				double w = 0, h = 20 + nodes[i].length * 18;
				for (String s : nodes[i]) {
					w = Math.max(w, DesignKit.width(DesignKit.font(Font.PLAIN, 12.5f), CoreMockups.node(s).label()));
				}
				w += 32;
				return new Rectangle2D.Double(getWidth() * at[i][0] - w / 2, getHeight() * at[i][1] - h / 2, w, h);
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				for (int k = 0; k < links.length; k++) {
					Rectangle2D a = box(links[k][0]), b = box(links[k][1]);
					double[] s = DesignKit.leave(a, b.getCenterX(), b.getCenterY()), e = DesignKit.leave(b, a.getCenterX(), a.getCenterY());
					boolean on = links[k][0] == 1 && links[k][1] == 4;
					g.setColor(on ? DesignKit.p.accent() : DesignKit.p.arc());
					g.setStroke(new BasicStroke(on ? 2.2f : 1.5f));
					g.draw(new Line2D.Double(s[0], s[1], e[0], e[1]));
					PlugInKit.chip(g, "" + shared[k].length, (s[0] + e[0]) / 2, (s[1] + e[1]) / 2, on);
				}
				for (int i = 0; i < nodes.length; i++) {
					Rectangle2D r = box(i);
					RoundRectangle2D q = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 14, 14);
					if (i == 4) {
						PlugInKit.halo(g, q);
					}
					g.setColor(DesignKit.panel());
					g.fill(q);
					g.setColor(i == 4 ? DesignKit.p.accent() : DesignKit.outline());
					g.setStroke(new BasicStroke(i == 4 ? 2.2f : 1.3f));
					g.draw(q);
					for (int j = 0; j < nodes[i].length; j++) {
						words(g, CoreMockups.node(nodes[i][j]).label(), r.getCenterX(), r.getY() + 23 + j * 18, Font.PLAIN, 12.5f, DesignKit.p.text(), 0);
					}
				}
			}
		};
		List<JComponent> l = new ArrayList<>(List.of(DesignKit.section(t("Groups", "Grupos")), DesignKit.gap(8), DesignKit.search(t("Filter by node", "Filtrar por nó")), DesignKit.gap(8)));
		int[] order = { 0, 1, 2, 4, 3, 5 };
		for (int i : order) {
			String s = CoreMockups.node(new String[] { "S", "L", "T", "X", "D", "A" }[i]).label();
			l.add(DesignKit.item(0, DesignKit.glyph(CH), s + (nodes[i].length > 1 ? " +" + (nodes[i].length - 1) : ""), t(nodes[i].length == 3 ? "8 numbers" : "4 numbers", nodes[i].length == 3 ? "8 números" : "4 números"), i == 4));
		}
		List<JComponent> in = new ArrayList<>(List.of(PlugInKit.quiet(t("3 nodes, 8 numbers", "3 nós, 8 números"), 236), DesignKit.gap(14), DesignKit.strong(t("Its nodes", "Seus nós")), DesignKit.gap(4)));
		for (String s : nodes[4]) {
			in.add(DesignKit.item(-8, DesignKit.glyph(CH), CoreMockups.node(s).label(), null, false));
		}
		in.addAll(List.of(DesignKit.gap(16), DesignKit.strong(t("Shares with its neighbour", "Compartilha com o vizinho")), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(CH), CoreMockups.node("E").label(), null, false), DesignKit.item(-8, DesignKit.glyph(CH), CoreMockups.node("B").label(), null, false), DesignKit.gap(14), DesignKit.row(0, DesignKit.link(t("Show its nodes in the network", "Mostrar seus nós na rede")), DesignKit.push())));
		JPanel page = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(DesignKit.row(10, DesignKit.section(t("How asia.net is calculated", "Como asia.net é calculada")), DesignKit.body(t("6 groups. The largest has 8 numbers, so it is fast.", "6 grupos. O maior tem 8 números, então é rápido.")), DesignKit.push(), DesignKit.button(t("Calculation log", "Registro do cálculo"))), 8, 12, 8, 12));
		page.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		page.add(DesignKit.fixed(CoreMockups.framed(CoreMockups.top(DesignKit.column(l.toArray(new JComponent[0]))), 0, 1), 252), BorderLayout.WEST);
		page.add(c);
		page.add(DesignKit.fixed(CoreMockups.framed(CoreMockups.inspector(t("Group of Dyspnoea?", "Grupo de Dispneia?"), in.toArray(new JComponent[0])), 1, 0), 284), BorderLayout.EAST);
		return AssistantMockups.window(false, new String[] { t("Start", "Início"), "asia.net", t("Junction tree   ", "Árvore de junção   ") }, 2, page, t("Junction tree · 6 cliques, 5 separators, 40 numbers", "Árvore de junção · 6 cliques, 5 separadores, 40 números"), null);
	}

	// ---- 29: evidence that falls in one wide step ----

	/** The curve before any evidence of an observed node, when it isn't the machine's Temperature. */
	static double[] was;

	static double[] bell(double m, double sd, double from) {
		double[] p = new double[TN];
		double sum = 0;
		for (int i = 0; i < TN; i++) {
			double x = (i + .5) * STEP;
			p[i] = x < from ? 0 : normal(x, m, sd);
			sum += p[i];
		}
		for (int i = 0; i < TN; i++) {
			p[i] /= sum;
		}
		return p;
	}

	/** Temperature is normal (80, 15) in 32 steps, and a reading of it, with standard deviation 2, shows 130. The last step is 107.9 to 200. */
	static JComponent oneStep() {
		double[] now = bell(80, 15, 107.94), before = bell(80, 15, 0);
		was = bell(80, Math.sqrt(229), 0);
		String reading = t("Reading", "Leitura");
		System.out.printf("wrote one step: average %.1f, 9 of 10 %.1f to %.1f%n", mean(now), quantile(now, .05), quantile(now, .95));
		PlugInKit.Node a = new PlugInKit.Node("T", temperature(), CH, .5, .25).rows(new Object[] { "", 0d }).sel(), f = new PlugInKit.Node("R", reading, CH, .5, .7).rows(new Object[] { "", 0d });
		Net net = new Net(List.of(a, f), List.of(new PlugInKit.Arc("T", "R")), Map.of("T", new Num(now, 30, 130, C, null, t("! one wide step", "! um passo largo")), "R", new Num(null, 30, 130, C, new double[] { 130, 130 }, "")));
		JComponent list = CoreMockups.top(DesignKit.column(CoreMockups.head(t("Evidence", "Evidências"), "1"), DesignKit.gap(6), DesignKit.row(8, new JLabel(DesignKit.icon(18, 18, g -> CoreMockups.check(g, 9, 9))), DesignKit.body(reading), DesignKit.push(), DesignKit.caption("130 °C  ×")), DesignKit.gap(14),
				DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8), DesignKit.item(0, bellIcon(), temperature(), "! " + one(mean(now)) + C, true)));
		JComponent right = inspector(temperature(), CoreMockups.head(t("What the evidence changed", "O que as evidências mudaram"), null), DesignKit.gap(8), big(now, before, 30, 130, C), DesignKit.gap(4), DesignKit.caption(t("- - -  before any evidence", "- - -  antes das evidências")), DesignKit.gap(12),
				warn(t("! This can be far off ", "! Pode estar longe do certo ")), DesignKit.gap(4), PlugInKit.say(t("Nearly all of the answer is in one step, <b>108 to 200 °C</b>. With more steps there it gets closer.", "Quase toda a resposta está em um só passo, <b>de 108 a 200 °C</b>. Com mais passos ali, ela fica mais próxima."), 250), DesignKit.gap(8), DesignKit.row(0, DesignKit.primary(t("Add steps there", "Acrescentar passos ali")), DesignKit.push()), DesignKit.gap(14),
				PlugInKit.say(t("The average is now " + one(mean(now)) + " °C. It was " + one(mean(before)) + " °C.", "A média agora é " + one(mean(now)) + " °C. Era " + one(mean(before)) + " °C."), 250), DesignKit.gap(16), know(0, "", ""));
		JComponent page = CoreMockups.document(1, null, list, net, right);
		JComponent w = AssistantMockups.window(false, new String[] { t("Start", "Início"), t("reading.net", "leitura.net") }, 1, page, t("Reading observed: 130 °C · junction tree · ≈ is close, not exact", "Leitura observada: 130 °C · árvore de junção · ≈ é próximo, não exato"), null);
		return w;
	}

	// ---- 30: whole numbers have one bar each ----

	static double[] bars;

	static double barMean() {
		double m = 0;
		for (int i = 0; i < bars.length; i++) {
			m += i * bars[i];
		}
		return m;
	}

	static void bars(Graphics2D g, Rectangle2D r, boolean numbers) {
		double top = Arrays.stream(bars).max().getAsDouble(), w = r.getWidth() / bars.length;
		for (int i = 0; i < bars.length; i++) {
			double h = Math.max(1, r.getHeight() * bars[i] / top);
			g.setColor(DesignKit.p.accent());
			g.fill(new Rectangle2D.Double(r.getX() + w * i + w * .18, r.getMaxY() - h, w * .64, h));
			if (numbers) {
				words(g, "" + i, r.getX() + w * (i + .5), r.getMaxY() + 16, Font.PLAIN, 11f, DesignKit.p.mutedText(), 0);
			}
		}
	}

	/** Faulty: uniform from 2 to 8 stops; not faulty: uniform from 0 to 3. */
	static JComponent whole() {
		bars = new double[9];
		for (int i = 0; i < 9; i++) {
			bars[i] = (i <= 3 ? .9 / 4 : 0) + (i >= 2 ? .1 / 7 : 0);
		}
		int lo = 0, hi = 0;
		double c = bars[0], five = 0;
		while (c < .05) {
			c += bars[++lo];
		}
		for (hi = lo; c < .95; ) {
			c += bars[++hi];
		}
		for (int i = 5; i < 9; i++) {
			five += bars[i];
		}
		System.out.printf("wrote whole: average %.3f, 9 of 10 %d to %d, 5 or more %.4f%n", barMean(), lo, hi, five);
		String name = t("Stops this month", "Paradas no mês");
		PlugInKit.Node f = new PlugInKit.Node("F", faulty(), CH, .5, .25).rows(new Object[] { CoreMockups.yes(), .1 }, new Object[] { CoreMockups.no(), .9 }), a = new PlugInKit.Node("N", name, CH, .5, .7).rows(new Object[] { "", 0d }).sel();
		Net net = new Net(List.of(f, a), List.of(new PlugInKit.Arc("F", "N")), Map.of("N", new Num(null, 0, 8, "", null, CLOSE)));
		JComponent list = CoreMockups.top(DesignKit.column(DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8), DesignKit.item(0, DesignKit.glyph(CH), faulty(), best(.1, false), false), DesignKit.item(0, bellIcon(), name, CLOSE + " " + one(barMean()), true)));
		JComponent plot = DesignKit.wide(MebnLearningMockups.draw(254, 112, g -> {
			bars(g, new Rectangle2D.Double(0, 6, 254, 82), true);
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(0, 88, 254, 1));
		}));
		JComponent right = inspector(name, CoreMockups.head(t("What to expect", "O que esperar"), null), DesignKit.gap(6), plot, DesignKit.gap(8), PlugInKit.say(t("The average is <b>" + one(barMean()) + "</b>. In 9 of 10 cases it is between " + lo + " and " + hi + ".", "A média é <b>" + one(barMean()) + "</b>. Em 9 de cada 10 casos, fica entre " + lo + " e " + hi + "."), 250), DesignKit.gap(10),
				DesignKit.row(6, DesignKit.body(t("Chance of", "Chance de")), small("5", 40), DesignKit.body(t("or more", "ou mais")), DesignKit.push(), DesignKit.strong(DesignKit.percent(five))), DesignKit.gap(16), know(0, "", "", ""), DesignKit.gap(16), close(t("In this version, every average of a number has this sign.", "Nesta versão, toda média de um número tem este sinal.")));
		JComponent page = CoreMockups.document(1, null, list, net, right);
		return AssistantMockups.window(false, new String[] { t("Start", "Início"), t("stops.net", "paradas.net") }, 1, page, t("Junction tree · 0.01 s · ≈ is close, not exact", "Árvore de junção · 0,01 s · ≈ é próximo, não exato"), null);
	}
}
