import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of OOBN 2.0, object-oriented Bayesian networks (#2209). Never shipped.
 *
 * <p>The model is the plug-in's own example, StarTrek/HarmPotentialST4T3.oobn: its classes, inputs, outputs, links,
 * states and tables are read from the .oobn files, and docs/tutorials/oobn.md checks them. The probabilities were
 * calculated by OOBN 1.4.0 and MSBN 1.2.0 on UnBBayes 4.50.0: before any evidence, and with ZoneEShips of Zone8
 * observed as C2 (HarmPotential goes from 8.12% to 57.45%, as in the tutorial). The refused link is a real rule of the
 * plug-in (an input and the output that feeds it need the same states). Illustrative: the moment while the model is
 * being built, without Zone8, and the wrong link itself.</p>
 */
public final class OobnMockups {
	static final String TOP = "HarmPotentialST4T3", FILE = "HarmPotentialST4T3.oobn", SEEN = "Zone8|ZoneEShips|C2";
	static final String[] INSTANCES = { "StarShip0", "Zone8", "DistanceTimeslice21", "DistanceTimeslice18", "DistanceTimeslice15" };

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-empty", OobnMockups::empty);
			s.put("02-class", () -> starShip(false));
			s.put("03-table", () -> starShip(true));
			s.put("04-instances", OobnMockups::instances);
			s.put("05-add-instance", OobnMockups::adding);
			s.put("06-wrong-link", OobnMockups::wrongLink);
			s.put("07-beliefs", () -> whole(0));
			s.put("08-instance", OobnMockups::zone);
			s.put("09-starship", OobnMockups::ship);
			s.put("10-more", OobnMockups::more);
			s.put("11-starship-pt", OobnMockups::ship);
		});
	}

	// ==== parts: the same code in OobnMockups and MsbnMockups, so that each class compiles alone ====

	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT, IN = DesignKit.Kind.INPUT, PART = DesignKit.Kind.MFRAG;

	/** The width of the canvas between the list and the panel. Positions on it are in pixels. */
	static final int CW = 728;

	static final String[] DIST = { "Phaser2Range", "Phaser1Range", "TorpedoRange", "OutOfRange", "PulseCanonRange", "Absurd" }, SHIPS = { "C0", "C1", "C2", "C3", "MoreThan3" }, YES = { "True", "False", "Absurd" }, LEVEL = { "High", "Low", "Medium" };

	/** A node of the Star Trek model: its part, its name there, its states, and its beliefs before any evidence, with two enemy ships, and with the ship also out of range at moment 21. */
	record Var(String part, String name, String[] states, double[]... p) {
		double[] at(int when) {
			return p[Math.min(when, p.length - 1)];
		}

		String full() {
			return part + "_" + name;
		}
	}

	static final double[] C2 = { 0, 0, 1, 0, 0 };
	static final List<Var> VARS = List.of(
			new Var("Zone8", "CloakMode", YES, new double[] { .5, .5, 0 }), new Var("Zone8", "ZoneEShips", SHIPS, new double[] { .9215, .032, .0241, .01395, .00845 }, C2), new Var("Zone8", "ZoneFShips", SHIPS, new double[] { .9085, .03825, .028275, .01665, .008325 }, new double[] { .621701, .151805, .113732, .075174, .037587 }),
			new Var("Zone8", "ZoneMD", LEVEL, new double[] { .1595, .691, .1495 }, new double[] { .364689, .372324, .262988 }), new Var("Zone8", "ZoneMDPrev", LEVEL, new double[] { 1 / 3d, 1 / 3d, 1 / 3d }),
			new Var("Zone8", "ZoneNature", new String[] { "DeepSpace", "BlackHoleBoundary", "PlanetarySystem" }, new double[] { .8, .05, .15 }, new double[] { .232365, .020747, .746888 }),
			new Var("StarShip0", "CloakMode", YES, new double[] { .031312, .968688, 0 }, new double[] { .240451, .759549, 0 }), new Var("StarShip0", "HarmPotential", YES, new double[] { .081237, .918763, 0 }, new double[] { .574484, .425516, 0 }, new double[] { .363288, .636712, 0 }),
			new Var("StarShip0", "OperatorSpecies", new String[] { "Romulan", "Friend", "Cardassian", "Klingon", "Absurd", "Unknown" }, new double[] { .027226, .03939, .028988, .030094, .860692, .013609 }, new double[] { .245867, .106319, .376239, .157214, .001879, .112481 }),
			new Var("StarShip0", "StarshipClass", new String[] { "Absurd", "WarBird", "Frigate", "Freighter", "Cruiser", "Explorer" }, new double[] { .860692, .040754, .020834, .019303, .031124, .027293 }, new double[] { .001879, .359199, .183008, .133248, .159375, .16329 }),
			new Var("DistanceTimeslice21", "DistFromOwn", DIST, new double[] { .208333, .218333, .21, .191667, .171667, 0 }, new double[] { .208333, .218333, .21, .191667, .171667, 0 }, new double[] { 0, 0, 0, 1, 0, 0 }),
			new Var("DistanceTimeslice21", "DistFromOwnPrev", DIST, new double[] { 1 / 6d, 1 / 6d, 1 / 6d, 1 / 6d, 1 / 6d, 1 / 6d }, new double[] { 1 / 6d, 1 / 6d, 1 / 6d, 1 / 6d, 1 / 6d, 1 / 6d }, new double[] { .052174, .026087, .217391, .521739, .008696, .173913 }),
			new Var("DistanceTimeslice18", "DistFromOwn", DIST, new double[] { .217167, .221867, .215733, .188267, .156967, 0 }, new double[] { .217167, .221867, .215733, .188267, .156967, 0 }, new double[] { .05, .04, .3, .6, .01, 0 }),
			new Var("DistanceTimeslice15", "DistFromOwn", DIST, new double[] { .221377, .220609, .218874, .188149, .150991, 0 }, new double[] { .221377, .220609, .218874, .188149, .150991, 0 }, new double[] { .136, .077, .3157, .4393, .032, 0 }));

	static Var var(String full) {
		return VARS.stream().filter(v -> v.full().equals(full)).findFirst().orElseThrow(() -> new IllegalArgumentException(full));
	}

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	static JComponent say(String html) {
		return PlugInKit.say(html, PlugInKit.TEXT);
	}

	static JComponent quiet(String html) {
		return PlugInKit.quiet(html, PlugInKit.TEXT);
	}

	static JComponent left(JComponent... c) {
		JComponent[] all = Arrays.copyOf(c, c.length + 1);
		all[c.length] = DesignKit.push();
		return DesignKit.row(8, all);
	}

	/** A box on the map: an instance or a subnetwork. Inputs sit on its top edge and outputs on its bottom edge. */
	static class Box {
		final String id, sub;
		final double x, y, w;
		String badge;
		String[] in = {}, out = {};
		Object[][] rows = {};
		boolean sel, now, open;

		Box(String id, String sub, double x, double y, double w) {
			this.id = id;
			this.sub = sub;
			this.x = x;
			this.y = y;
			this.w = w;
		}

		double h() {
			return in.length + out.length > 0 ? 76 : 48 + rows.length * 21 + 6;
		}

		Rectangle2D r() {
			return new Rectangle2D.Double(x, y, w, h());
		}

		/** An input or an output of this box. */
		Rectangle2D port(boolean input, String name) {
			String[] all = input ? in : out;
			double total = -10, at = 0;
			for (String s : all) {
				if (s.equals(name)) {
					at = total + 10;
				}
				total += pill(s) + 10;
			}
			return new Rectangle2D.Double(x + (w - total) / 2 + at, (input ? y : y + h()) - 14, pill(name), 28);
		}

		static double pill(String s) {
			return DesignKit.width(DesignKit.font(Font.BOLD, 12f), s) + 26;
		}
	}

	/** A line between two things: a box, "box&gt;input", "box&lt;output", a pill or a card. */
	record Tie(String from, String to, boolean arrow, boolean sel, boolean dashed, String... label) {
	}

	static class Sheet extends JPanel {
		final List<Box> boxes = new ArrayList<>();
		final Map<String, Object[]> things = new LinkedHashMap<>();
		final List<Tie> ties = new ArrayList<>();
		final JComponent zoom = CoreMockups.zoom();
		final String path, title, line;
		Object[][] legend = {};

		Sheet(String path, String title, String line) {
			super(null);
			this.path = path;
			this.title = title;
			this.line = line;
			add(zoom);
		}

		Sheet legend(Object[]... l) {
			legend = l;
			return this;
		}

		Sheet tie(String a, String b, boolean sel) {
			ties.add(new Tie(a, b, true, sel, false));
			return this;
		}

		/** A node to edit. */
		Sheet pill(String id, DesignKit.Kind k, String sub, double x, double y, boolean sel) {
			PlugInKit.Node n = new PlugInKit.Node(id, id, k, 0, 0).sub(sub);
			n.sel = sel;
			double w = Math.max(100, Math.max(DesignKit.width(DesignKit.font(Font.BOLD, 13f), id), sub == null ? 0 : DesignKit.width(DesignKit.font(Font.PLAIN, 11.5f), sub)) + (k == IN ? 46 : 34)), h = 44;
			things.put(id, new Object[] { new Rectangle2D.Double(x - w / 2, y - h / 2, w, h), n });
			return this;
		}

		/** A belief card with its top left corner at x, y. The note says whose node it is. */
		Sheet card(Var v, String name, int when, double x, double y, String note, boolean seen, boolean sel) {
			PlugInKit.Node n = new PlugInKit.Node(name, name, CH, 0, 0);
			double[] p = v.at(when);
			n.rows = new Object[p.length][];
			double w = DesignKit.width(DesignKit.font(Font.BOLD, 12.5f), name) + 24 + (note == null ? 0 : DesignKit.width(DesignKit.font(Font.PLAIN, 11f), note) + 12) + (seen ? 20 : 0);
			for (int i = 0; i < p.length; i++) {
				n.rows[i] = new Object[] { v.states[i], p[i] };
				w = Math.max(w, DesignKit.width(DesignKit.font(Font.BOLD, 12f), v.states[i]) + 128);
				if (seen && p[i] == 1) {
					n.seen = i;
				}
			}
			n.mark = note;
			n.sel = sel;
			things.put(name, new Object[] { new Rectangle2D.Double(x, y, w, 38 + p.length * 19), n });
			return this;
		}

		Rectangle2D rect(String s) {
			for (Box b : boxes) {
				if (b.id.equals(s)) {
					return b.r();
				}
				for (boolean in : new boolean[] { true, false }) {
					String q = b.id + (in ? ">" : "<");
					if (s.startsWith(q)) {
						return b.port(in, s.substring(q.length()));
					}
				}
			}
			return (Rectangle2D) things.get(s)[0];
		}

		@Override
		public void doLayout() {
			Dimension d = zoom.getPreferredSize();
			zoom.setBounds(getWidth() - d.width - 16, getHeight() - d.height - 14, d.width, d.height);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			g.setFont(DesignKit.font(Font.PLAIN, 12.5f));
			g.setColor(DesignKit.p.accent());
			double y = 24;
			if (path != null) {
				g.drawString(path + "  ›", 16f, (float) y);
				y += 23;
			} else {
				y += 6;
			}
			g.setFont(DesignKit.font(Font.BOLD, 17f));
			g.setColor(DesignKit.p.text());
			g.drawString(title, 16f, (float) y);
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(line, 16f, (float) y + 18);
			for (Tie a : ties) {
				if (!a.sel) {
					tie(g, a);
				}
			}
			for (Tie a : ties) {
				if (a.sel) {
					tie(g, a);
				}
			}
			for (Box b : boxes) {
				box(g, b);
			}
			for (Object[] o : things.values()) {
				PlugInKit.Node n = (PlugInKit.Node) o[1];
				if (n.rows == null) {
					PlugInKit.pill(g, n, (Rectangle2D) o[0]);
				} else {
					belief(g, n, (Rectangle2D) o[0]);
				}
			}
			double x = 16;
			for (Object[] l : legend) {
				Icon i = (Icon) l[0];
				double by = getHeight() - 22;
				i.paintIcon(this, g, (int) x, (int) by - 4 - i.getIconHeight() / 2);
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.setColor(DesignKit.p.mutedText());
				g.drawString((String) l[1], (float) x + i.getIconWidth() + 7, (float) by);
				x += i.getIconWidth() + 25 + g.getFontMetrics().stringWidth((String) l[1]);
			}
		}

		void tie(Graphics2D g, Tie a) {
			Rectangle2D f = rect(a.from), h = rect(a.to);
			double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), e = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
			if (a.label.length > 0) { // boxes: a straight line from side to side, through the names
				boolean flat = f.getMaxX() < h.getX() || h.getMaxX() < f.getX();
				if (flat) {
					double my = (Math.max(f.getY(), h.getY()) + Math.min(f.getMaxY(), h.getMaxY())) / 2;
					s = new double[] { f.getMaxX() < h.getX() ? f.getMaxX() : f.getX(), my };
					e = new double[] { f.getMaxX() < h.getX() ? h.getX() : h.getMaxX(), my };
				} else {
					double mx = (Math.max(f.getX(), h.getX()) + Math.min(f.getMaxX(), h.getMaxX())) / 2;
					s = new double[] { mx, f.getMaxY() < h.getY() ? f.getMaxY() : f.getY() };
					e = new double[] { mx, f.getMaxY() < h.getY() ? h.getY() : h.getMaxY() };
				}
			}
			Color c = a.sel ? DesignKit.p.accent() : DesignKit.p.arc();
			float w = a.sel ? 2.4f : 1.5f;
			Stroke st = a.dashed ? new BasicStroke(w, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] { 7f, 5f }, 0f) : new BasicStroke(w);
			if (a.arrow) {
				DesignKit.arrow(g, s[0], s[1], e[0], e[1], c, st);
			} else {
				g.setColor(c);
				g.setStroke(st);
				g.draw(new Line2D.Double(s[0], s[1], e[0], e[1]));
			}
			if (a.label.length > 0) {
				Font q = DesignKit.font(Font.PLAIN, 12f);
				double tw = 0, th = a.label.length * 17 + 8;
				for (String l : a.label) {
					tw = Math.max(tw, DesignKit.width(q, l) + 18);
				}
				double mx = (s[0] + e[0]) / 2, my = (s[1] + e[1]) / 2 - (a.arrow ? 3 : 0);
				Rectangle2D r = new Rectangle2D.Double(mx - tw / 2, my - th / 2, tw, th);
				g.setColor(DesignKit.panel());
				g.fill(r);
				g.setColor(c);
				g.setStroke(new BasicStroke(a.sel ? 1.8f : 1.2f));
				g.draw(r);
				for (int i = 0; i < a.label.length; i++) {
					CoreMockups.centre(g, a.label[i], q, DesignKit.p.text(), mx, my - th / 2 + 16.5 + i * 17);
				}
			}
		}
	}

	static void box(Graphics2D g, Box b) {
		RoundRectangle2D s = new RoundRectangle2D.Double(b.x, b.y, b.w, b.h(), 14, 14);
		if (b.sel) {
			PlugInKit.halo(g, s);
		}
		g.setColor(DesignKit.panel());
		g.fill(s);
		g.setColor(b.sel || b.now ? DesignKit.p.accent() : b.open ? DesignKit.p.warning() : DesignKit.outline());
		g.setStroke(b.open ? new BasicStroke(1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] { 7f, 5f }, 0f) : new BasicStroke(b.sel || b.now ? 2.2f : 1.4f));
		g.draw(s);
		if (b.in.length + b.out.length > 0) {
			CoreMockups.centre(g, b.id, DesignKit.font(Font.BOLD, 13.5f), DesignKit.p.text(), b.x + b.w / 2, b.y + 35);
			CoreMockups.centre(g, b.sub, DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), b.x + b.w / 2, b.y + 51);
			for (String n : b.in) {
				port(g, IN, n, b.port(true, n));
			}
			for (String n : b.out) {
				port(g, CH, n, b.port(false, n));
			}
			return;
		}
		g.setFont(DesignKit.font(Font.BOLD, 13f));
		g.setColor(DesignKit.p.text());
		g.drawString(b.id, (float) b.x + 12, (float) b.y + 19);
		g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
		g.setColor(DesignKit.p.mutedText());
		g.drawString(b.sub, (float) b.x + 12, (float) b.y + 34);
		if (b.badge != null) {
			g.setFont(DesignKit.font(b.now ? Font.BOLD : Font.PLAIN, 11.5f));
			g.setColor(b.now ? DesignKit.p.accent() : b.open ? DesignKit.p.warning() : DesignKit.p.mutedText());
			g.drawString(b.badge, (float) (b.x + b.w - 12 - g.getFontMetrics().stringWidth(b.badge)), (float) b.y + (b.now || b.open ? 19 : 34));
		}
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(b.x + 1, b.y + 42, b.w - 2, 1));
		for (int i = 0; i < b.rows.length; i++) { // name, state or words, probability or null, observed
			Object[] r = b.rows[i];
			double y = b.y + 48 + i * 21;
			boolean seen = r.length > 3 && (Boolean) r[3];
			if (seen) {
				g.setColor(DesignKit.alpha(DesignKit.p.evidence(), DesignKit.p.isDarkPalette() ? 46 : 28));
				g.fill(new Rectangle2D.Double(b.x + 1, y, b.w - 2, 21));
				CoreMockups.check(g, b.x + 12 + DesignKit.width(DesignKit.font(Font.PLAIN, 12.5f), (String) r[0]) + 13, y + 10.5);
			}
			g.setFont(DesignKit.font(Font.PLAIN, 12.5f));
			g.setColor(DesignKit.p.text());
			g.drawString((String) r[0], (float) b.x + 12, (float) y + 15);
			double end = b.x + b.w - 12;
			if (r[2] != null) {
				g.setFont(DesignKit.font(Font.BOLD, 12f));
				String q = DesignKit.percent((Double) r[2]);
				g.drawString(q, (float) (end - g.getFontMetrics().stringWidth(q)), (float) y + 15);
				end -= 47;
			}
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString((String) r[1], (float) (end - g.getFontMetrics().stringWidth((String) r[1])), (float) y + 15);
		}
	}

	static void port(Graphics2D g, DesignKit.Kind k, String name, Rectangle2D r) {
		Shape s = DesignKit.shape(k, r.getX(), r.getY(), r.getWidth(), r.getHeight());
		g.setColor(k.fill());
		g.fill(s);
		g.setColor(k.line());
		g.setStroke(new BasicStroke(1.4f));
		g.draw(s);
		CoreMockups.centre(g, name, DesignKit.font(Font.BOLD, 12f), DesignKit.p.text(), r.getCenterX(), r.getCenterY() + 4.3);
	}

	/** Core 5.0's belief card with a narrower bar, because some names here are long. */
	static void belief(Graphics2D g, PlugInKit.Node n, Rectangle2D r) {
		double x = r.getX(), y = r.getY(), w = r.getWidth(), h = r.getHeight();
		Color ev = DesignKit.p.evidence();
		RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, h, 14, 14);
		if (n.sel) {
			PlugInKit.halo(g, s);
		}
		g.setColor(DesignKit.panel());
		g.fill(s);
		if (n.seen >= 0) {
			g.setColor(DesignKit.alpha(ev, DesignKit.p.isDarkPalette() ? 46 : 28));
			g.fill(new Rectangle2D.Double(x + 1, y + 33 + n.seen * 19, w - 2, 19));
		}
		g.setColor(n.seen >= 0 ? ev : n.sel ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(n.seen >= 0 || n.sel ? 2.2f : 1.3f));
		g.draw(s);
		g.setFont(DesignKit.font(Font.BOLD, 12.5f));
		g.setColor(DesignKit.p.text());
		g.drawString(n.label, (float) x + 12, (float) y + 20);
		if (n.seen >= 0) {
			CoreMockups.check(g, x + w - 16, y + 16);
		}
		if (n.mark != null) {
			g.setFont(DesignKit.font(Font.PLAIN, 11f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(n.mark, (float) (x + w - (n.seen >= 0 ? 30 : 12) - g.getFontMetrics().stringWidth(n.mark)), (float) y + 20);
		}
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(x + 1, y + 30, w - 2, 1));
		double names = 0, top = DesignKit.largest(n.rows);
		for (Object[] q : n.rows) {
			names = Math.max(names, DesignKit.width(DesignKit.font(Font.BOLD, 12f), (String) q[0]));
		}
		double bx = x + 12 + names + 60, bw = x + w - 12 - bx;
		for (int i = 0; i < n.rows.length; i++) {
			double by = y + 33 + i * 19, v = (Double) n.rows[i][1];
			g.setFont(DesignKit.font(n.seen == i ? Font.BOLD : Font.PLAIN, 12f));
			g.setColor(n.seen >= 0 && n.seen != i ? DesignKit.p.mutedText() : DesignKit.p.text());
			g.drawString((String) n.rows[i][0], (float) x + 12, (float) by + 14);
			String q = DesignKit.percent(v);
			g.drawString(q, (float) (bx - 8 - g.getFontMetrics().stringWidth(q)), (float) by + 14);
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(bx, by + 7, bw, 6, 6, 6));
			if (v > .0005) {
				g.setColor(n.seen >= 0 ? ev : DesignKit.bar(v == top));
				g.fill(new RoundRectangle2D.Double(bx, by + 7, Math.max(3, bw * v), 6, 6, 6));
			}
		}
	}

	/** The rows of a box: each node once, in the part that has its table, with its most likely state. when is -1 while editing. */
	static Object[][] rows(String part, int when, String... seen) {
		List<Object[]> r = new ArrayList<>();
		for (Var v : VARS) {
			if (v.part.equals(part)) {
				if (when < 0) {
					r.add(new Object[] { v.name, v.states.length + t(" states", " estados"), null });
					continue;
				}
				double[] p = v.at(when);
				int best = 0, same = 0;
				for (int i = 0; i < p.length; i++) {
					best = p[i] > p[best] ? i : best;
				}
				for (double q : p) {
					same += q == p[best] ? 1 : 0;
				}
				r.add(new Object[] { v.name, same > 1 ? t(same + " tied at", same + " iguais, com") : v.states[best], p[best], List.of(seen).contains(v.full()) });
			}
		}
		return r.toArray(new Object[0][]);
	}

	/** The five parts where every map puts them: the three moments on the left, the zone and the ship on the right. */
	static final Object[][] PLACE = { { "DistanceTimeslice21", 16, 92, 276 }, { "DistanceTimeslice18", 16, 280, 276 }, { "DistanceTimeslice15", 16, 451, 276 }, { "Zone8", 456, 92, 257 }, { "StarShip0", 456, 420, 257 } };

	static Box place(String id, String sub) {
		for (Object[] p : PLACE) {
			if (p[0].equals(id)) {
				return new Box(id, sub, (Integer) p[1], (Integer) p[2], (Integer) p[3]);
			}
		}
		throw new IllegalArgumentException(id);
	}

	/** One line of the list on the left: an arrow that opens it, a picture and a name. arrow is 0 for none, 1 closed, 2 open. */
	static JComponent line(int indent, int arrow, Icon i, String name, String count, boolean sel) {
		return DesignKit.item(indent, DesignKit.icon(16 + i.getIconWidth(), 14, g -> {
			g.setColor(DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (arrow == 2) {
				g.draw(new Line2D.Double(1, 5, 4.5, 8.5));
				g.draw(new Line2D.Double(4.5, 8.5, 8, 5));
			} else if (arrow == 1) {
				g.draw(new Line2D.Double(3, 3.5, 6.5, 7));
				g.draw(new Line2D.Double(6.5, 7, 3, 10.5));
			}
			i.paintIcon(null, g, 14, (14 - i.getIconHeight()) / 2);
		}), name, count, sel);
	}

	/** Three small boxes joined by lines: the whole made of its parts. */
	static Icon wholeIcon() {
		return DesignKit.icon(18, 14, g -> {
			g.setStroke(new BasicStroke(1.4f));
			g.setColor(PART.line());
			g.draw(new Line2D.Double(4, 4, 14, 4));
			g.draw(new Line2D.Double(14, 4, 9, 11));
			for (double[] q : new double[][] { { 1, 1 }, { 11, 1 }, { 6, 8 } }) {
				Shape s = new RoundRectangle2D.Double(q[0], q[1], 6, 5, 2, 2);
				g.setColor(PART.fill());
				g.fill(s);
				g.setColor(PART.line());
				g.draw(s);
			}
		});
	}

	static JComponent bar(boolean beliefs, JComponent... actions) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.segments(beliefs ? 1 : 0, t("Model", "Modelo"), t("Beliefs", "Crenças")), DesignKit.push(), DesignKit.menu(t("More", "Mais"))));
		c.addAll(List.of(actions));
		return DesignKit.row(8, c.toArray(new JComponent[0]));
	}

	static JComponent clear() {
		return DesignKit.button(t("Clear evidence", "Limpar evidências"));
	}

	static JComponent seeBeliefs() {
		return DesignKit.primary(t("See beliefs", "Ver crenças"));
	}

	/** A canvas under its tools. */
	static JComponent tooled(JComponent tools, JComponent canvas) {
		JPanel bar = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		bar.add(tools);
		DesignKit.pad(DesignKit.edge(bar, 0, 0, 1, 0), 5, 8, 5, 8);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(bar, BorderLayout.NORTH);
		x.add(canvas);
		return x;
	}

	/** Each state of a node before and after. */
	static JComponent changed(Var v, int before, int now) {
		Object[][] r = new Object[v.states.length][];
		for (int i = 0; i < r.length; i++) {
			r[i] = new Object[] { v.states[i], v.at(before)[i], v.at(now)[i] };
		}
		return DesignKit.column(PlugInKit.change(r), g(2), DesignKit.caption(t("The mark is where it was before.", "A marca é onde estava antes.")));
	}

	static JComponent evidence(String... seen) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("" + seen.length)), g(4)));
		if (seen.length == 0) {
			c.add(PlugInKit.quiet(t("Click a state on a card to say what you observed.", "Clique em um estado de um cartão para dizer o que observou."), 220));
		}
		for (String s : seen) { // "part|name|state"
			String[] q = s.split("\\|");
			c.add(DesignKit.item(0, CoreMockups.seenIcon(), q[1], q[2] + "   ×", false));
			c.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("in ", "em ") + q[0])), 0, 34, 5, 0));
		}
		c.add(g(16));
		return DesignKit.all(c);
	}

	// ==== parts: end ====

	static String classOf(String instance) {
		return instance.equals("Zone8") ? "Zone" : instance.equals("StarShip0") ? "StarShip" : "DistanceTimeslice";
	}

	static JComponent app(JComponent page, String status) {
		return PlugInKit.app(false, FILE, page, status, "100%");
	}

	/** An instance: a class's box with an input on its top edge and an output on its bottom edge. */
	static Icon instanceIcon() {
		return DesignKit.icon(18, 14, g -> {
			g.setStroke(new BasicStroke(1.4f));
			Shape s = new RoundRectangle2D.Double(1, 2.5, 16, 9, 4, 4);
			g.setColor(PART.fill());
			g.fill(s);
			g.setColor(PART.line());
			g.draw(s);
			for (int i = 0; i < 2; i++) {
				Shape q = new Rectangle2D.Double(i == 0 ? 4 : 9.5, i == 0 ? .5 : 9.5, 5, 4);
				DesignKit.Kind k = i == 0 ? IN : CH;
				g.setColor(k.fill());
				g.fill(q);
				g.setColor(k.line());
				g.draw(q);
			}
		});
	}

	// ---- the list ----

	/** The classes. The open one shows what is in it: its nodes, or its instances. */
	static JComponent classes(String open, String sel, String... made) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section("Classes"), DesignKit.push(), DesignKit.link(t("Add…", "Adicionar…"))), g(8), DesignKit.search(t("Filter classes and nodes", "Filtrar classes e nós")), g(8)));
		String in = t("input", "entrada"), out = t("output", "saída");
		String[][] nodes = { { "Starship_DistFromOwn", in }, { "StarShip_ZoneEShips", in }, { "StarShip_ZoneFShips", in }, { "CloakMode", out }, { "HarmPotential", out }, { "OperatorSpecies", out }, { "StarshipClass", out } };
		for (String s : new String[] { "StarShip", "Zone", "DistanceTimeslice", TOP }) {
			boolean o = s.equals(open);
			c.add(line(0, o ? 2 : 1, DesignKit.glyph(PART), s, null, s.equals(sel)));
			if (o && s.equals("StarShip")) {
				for (String[] n : nodes) {
					c.add(DesignKit.item(18, DesignKit.glyph(n[1].equals(in) ? IN : CH), n[0], null, n[0].equals(sel)));
				}
			} else if (o) {
				for (String n : made) {
					c.add(DesignKit.item(18, instanceIcon(), n, null, n.equals(sel)));
				}
			}
		}
		return CoreMockups.top(DesignKit.all(c));
	}

	/** The result: the whole and the instances in it. */
	static JComponent instanceList(String sel, String... seen) {
		List<JComponent> c = new ArrayList<>(List.of(evidence(seen), DesignKit.section(t("Instances", "Instâncias")), g(8), DesignKit.search(t("Find a node", "Buscar um nó")), g(8), line(0, 2, wholeIcon(), TOP, null, sel.equals(TOP))));
		for (String s : INSTANCES) {
			c.add(line(12, 1, instanceIcon(), s, null, s.equals(sel)));
		}
		return CoreMockups.top(DesignKit.all(c));
	}

	static JComponent tools(boolean instance) {
		return DesignKit.row(0, DesignKit.tool(DesignKit.arrowIcon(), t("Select", "Seleção"), !instance), DesignKit.bar(), DesignKit.tool(DesignKit.glyph(CH), t("Node", "Nó"), false), DesignKit.tool(instanceIcon(), t("Instance of a class", "Instância de uma classe"), instance),
				DesignKit.tool(DesignKit.edgeIcon(), t("Arc", "Arco"), false), DesignKit.push(), DesignKit.tool(DesignKit.trashIcon(), t("Delete", "Excluir"), false));
	}

	static Object[] key(Icon i, String en, String pt) {
		return new Object[] { i, t(en, pt) };
	}

	// ---- nothing yet ----

	static JComponent empty() {
		JComponent picture = MebnLearningMockups.draw(560, 176, g -> {
			CoreMockups.centre(g, t("one class", "uma classe"), DesignKit.font(Font.PLAIN, 12f), DesignKit.p.mutedText(), 104, 12);
			CoreMockups.centre(g, t("its instances, linked", "suas instâncias, ligadas"), DesignKit.font(Font.PLAIN, 12f), DesignKit.p.mutedText(), 426, 12);
			Box c = new Box("DistanceTimeslice", t("the class", "a classe"), 14, 52, 180);
			c.in = new String[] { "DistFromOwnPrev" };
			c.out = new String[] { "DistFromOwn" };
			box(g, c);
			DesignKit.arrow(g, 210, 90, 262, 90, DesignKit.p.accent(), new BasicStroke(2.4f));
			String[] m = { "21", "18", "15" };
			for (int i = 0; i < 3; i++) {
				double x = 282 + i * 34, y = 26 + i * 52;
				RoundRectangle2D r = new RoundRectangle2D.Double(x, y, 178, 32, 10, 10);
				g.setColor(DesignKit.panel());
				g.fill(r);
				g.setColor(DesignKit.outline());
				g.setStroke(new BasicStroke(1.4f));
				g.draw(r);
				CoreMockups.centre(g, "DistanceTimeslice" + m[i], DesignKit.font(Font.BOLD, 12.5f), DesignKit.p.text(), x + 89, y + 20.5);
				if (i < 2) {
					DesignKit.arrow(g, x + 106, y + 33, x + 106, y + 51, DesignKit.p.arc(), new BasicStroke(1.5f));
				}
			}
		});
		JPanel hint = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		hint.setLayout(new BorderLayout());
		hint.add(DesignKit.pad(DesignKit.column(DesignKit.text(t("Draw a part once, use it many times ", "Desenhe uma parte uma vez, use muitas vezes "), Font.BOLD, 17f, DesignKit.p.text()), g(8),
				PlugInKit.say(t("A <b>class</b> is a small network, such as the distance to a ship at one moment. An <b>instance</b> is one use of it. Link an output of one instance to an input of the next, and UnBBayes builds the big network.",
						"Uma <b>classe</b> é uma rede pequena, como a distância até uma nave em um momento. Uma <b>instância</b> é um uso dela. Ligue uma saída de uma instância a uma entrada da próxima, e o UnBBayes monta a rede grande."), 560),
				g(16), picture, g(16), DesignKit.row(8, DesignKit.primary(t("Add a class", "Adicionar uma classe")), DesignKit.button(t("Open class files…", "Abrir arquivos de classe…")), DesignKit.button(t("Open the Star Trek example", "Abrir o exemplo Star Trek")), DesignKit.push())), 22, 26, 22, 26));
		JPanel c = new JPanel(new GridBagLayout()) {
			@Override
			protected void paintComponent(Graphics g0) {
				DesignKit.grid(DesignKit.aa(g0), getWidth(), getHeight());
			}
		};
		c.add(hint);
		JComponent side = CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section("Classes"), DesignKit.push(), DesignKit.link(t("Add…", "Adicionar…"))), g(8), PlugInKit.quiet(t("No classes yet.", "Nenhuma classe ainda."), 220)));
		return PlugInKit.app(false, t("• New OOBN", "• Nova OOBN"), PlugInKit.document(bar(false, CoreMockups.disabled(seeBeliefs())), side, tooled(CoreMockups.disabled(tools(false)), c), null), t("0 classes", "0 classes"), "100%");
	}

	// ---- one class ----

	static JComponent starShip(boolean table) {
		String in = t("input", "entrada"), out = t("output", "saída");
		double k = table ? .62 : 1, top = table ? 108 : 136;
		java.util.function.DoubleUnaryOperator y = v -> top + v * k;
		Sheet s = new Sheet(null, "StarShip", t("Class · 3 inputs, 4 outputs · used once, as StarShip0", "Classe · 3 entradas, 4 saídas · usada uma vez, como StarShip0"));
		s.pill("Starship_DistFromOwn", IN, in, 130, y.applyAsDouble(130), false).pill("StarShip_ZoneEShips", IN, in, 420, y.applyAsDouble(0), false).pill("StarShip_ZoneFShips", IN, in, 620, y.applyAsDouble(0), false).pill("OperatorSpecies", CH, out, 520, y.applyAsDouble(130), false)
				.pill("StarshipClass", CH, out, 330, y.applyAsDouble(255), false).pill("HarmPotential", CH, out, 180, y.applyAsDouble(385), true).pill("CloakMode", CH, out, 540, y.applyAsDouble(385), false);
		s.tie("StarShip_ZoneEShips", "OperatorSpecies", false).tie("StarShip_ZoneFShips", "OperatorSpecies", false).tie("OperatorSpecies", "StarshipClass", false).tie("OperatorSpecies", "CloakMode", false).tie("StarshipClass", "CloakMode", false).tie("StarshipClass", "HarmPotential", true).tie("Starship_DistFromOwn", "HarmPotential", true);
		s.legend(key(DesignKit.glyph(IN), "Input: comes from another instance", "Entrada: vem de outra instância"), key(DesignKit.glyph(CH), "Output: others can use it", "Saída: outras podem usar"));
		JComponent centre = tooled(tools(false), s);
		if (table) {
			s.zoom.setVisible(false);
			JPanel x = DesignKit.panel(new BorderLayout());
			x.add(centre);
			x.add(harmTable(), BorderLayout.SOUTH);
			centre = x;
		}
		JComponent right = CoreMockups.inspector(t("Node", "Nó"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("HarmPotential", ""), g(10), DesignKit.caption(t("Description", "Descrição")), g(3), DesignKit.field("HarmPotential", ""), g(18), DesignKit.strong(t("Who can see it?", "Quem pode vê-lo?")), g(4),
				CoreMockups.radio(t("Output: other instances can use it", "Saída: outras instâncias podem usar"), true), CoreMockups.radio(t("Input: it comes from another instance", "Entrada: vem de outra instância"), false), CoreMockups.radio(t("Private: only this class", "Privado: só esta classe"), false), g(16),
				CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), g(6), DesignKit.row(6, DesignKit.chip("True"), DesignKit.chip("False"), DesignKit.chip("Absurd"), DesignKit.push()), g(16), DesignKit.strong(t("Depends on", "Depende de")), g(4), DesignKit.item(-8, DesignKit.glyph(CH), "StarshipClass", null, false), DesignKit.item(-8, DesignKit.glyph(IN), "Starship_DistFromOwn", null, false), g(14),
				DesignKit.strong(t("Probability table", "Tabela de probabilidades")), g(4), DesignKit.caption(t("3 states × 36 cases, all add up to 1", "3 estados × 36 casos, todos somam 1")), g(8), left(DesignKit.button(table ? t("Close table", "Fechar tabela") : t("Edit table", "Editar tabela"))), g(16), CoreMockups.head(t("Appearance", "Aparência"), t("Colour and size…", "Cor e tamanho…")));
		return app(PlugInKit.document(bar(false, seeBeliefs()), classes("StarShip", "HarmPotential"), centre, right), t("Class StarShip: 7 nodes, 7 arcs", "Classe StarShip: 7 nós, 7 arcos"));
	}

	/** HarmPotential given StarshipClass = Frigate, from StarShip.oobn: one row for each state. */
	static final double[][] FRIGATE = { { .4, 1, .1, 0, 1, 0 }, { .6, 0, .9, 1, 0, 1 }, { 0, 0, 0, 0, 0, 0 } };

	static JComponent harmTable() {
		int[] w = { 142, 94, 94, 94, 92, 112, 76 };
		String[] head = { "Starship_DistFromOwn", "Phaser2Range", "Phaser1Range", "TorpedoRange", "OutOfRange", "PulseCanonRange", "Absurd" };
		Object[][] r = new Object[3][];
		for (int i = 0; i < 3; i++) {
			r[i] = new Object[7];
			r[i][0] = DesignKit.strong(YES[i]);
			for (int k = 0; k < 6; k++) {
				r[i][k + 1] = String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, FRIGATE[i][k] % 1 == 0 ? "%.0f" : "%.1f", FRIGATE[i][k]);
			}
		}
		JComponent x = DesignKit.column(DesignKit.row(12, DesignKit.section(t("Table of ", "Tabela de ") + "HarmPotential"), DesignKit.text(t("✓ Every column adds up to 1", "✓ Todas as colunas somam 1"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), g(10),
				DesignKit.row(10, DesignKit.caption("StarshipClass"), DesignKit.segments(2, "Absurd", "WarBird", "Frigate", "Freighter", "Cruiser", "Explorer"), DesignKit.push(), DesignKit.link(t("All 36", "Todos os 36"))), g(10), MebnLearningMockups.table(w, 28, -1, head, r), g(8),
				DesignKit.caption(t("Type a number to fill in the rest of the column. Fill has Make uniform. Paste works from a spreadsheet.", "Digite um número para completar o resto da coluna. Preencher tem Tornar uniforme. Você pode colar de uma planilha.")));
		JPanel p = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		p.add(x);
		return DesignKit.pad(DesignKit.edge(p, 1, 0, 0, 0), 10, 14, 12, 14);
	}

	// ---- the class made of instances ----

	static Sheet map(boolean zone, String sel) {
		Sheet s = new Sheet(null, TOP, zone ? t("Class · made of 5 instances of 3 other classes", "Classe · feita de 5 instâncias de 3 outras classes") : t("Class · made of 4 instances of 2 other classes", "Classe · feita de 4 instâncias de 2 outras classes"));
		for (int i = 0; i < 3; i++) {
			Box d = new Box("DistanceTimeslice" + (21 - i * 3), t("class ", "classe ") + "DistanceTimeslice", 16, 98 + i * 128, 170);
			d.in = new String[] { "DistFromOwnPrev" };
			d.out = new String[] { "DistFromOwn" };
			s.boxes.add(d);
			if (i > 0) {
				s.tie("DistanceTimeslice" + (24 - i * 3) + "<DistFromOwn", "DistanceTimeslice" + (21 - i * 3) + ">DistFromOwnPrev", false);
			}
		}
		if (zone) {
			Box z = new Box("Zone8", t("class ", "classe ") + "Zone", 270, 226, 436);
			z.in = new String[] { "ZoneMDPrev", "CloakMode" };
			z.out = new String[] { "ZoneNature", "ZoneMD", "ZoneEShips", "ZoneFShips" };
			s.boxes.add(z);
			s.tie("Zone8<ZoneEShips", "StarShip0>StarShip_ZoneEShips", "StarShip0".equals(sel)).tie("Zone8<ZoneFShips", "StarShip0>StarShip_ZoneFShips", "StarShip0".equals(sel));
		}
		Box h = new Box("StarShip0", t("class ", "classe ") + "StarShip", 180, 498, 532);
		h.in = new String[] { "Starship_DistFromOwn", "StarShip_ZoneEShips", "StarShip_ZoneFShips" };
		h.out = new String[] { "CloakMode", "HarmPotential", "OperatorSpecies", "StarshipClass" };
		s.boxes.add(h);
		s.tie("DistanceTimeslice15<DistFromOwn", "StarShip0>Starship_DistFromOwn", "StarShip0".equals(sel));
		for (Box b : s.boxes) {
			b.sel = b.id.equals(sel);
		}
		return s;
	}

	static JComponent from(String input, String en, String pt) {
		return DesignKit.column(DesignKit.item(-8, DesignKit.glyph(IN), input, null, false), DesignKit.pad(DesignKit.row(0, DesignKit.caption(t(en, pt))), 0, 26, 7, 0));
	}

	static JComponent instances() {
		JComponent right = CoreMockups.inspector(PART, t("Instance", "Instância"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("StarShip0", ""), g(12), CoreMockups.head(t("Class: ", "Classe: ") + "StarShip", t("Open", "Abrir")), g(4), quiet(t("Change the class and every instance of it changes.", "Mude a classe e todas as instâncias dela mudam.")), g(18),
				DesignKit.strong(t("Where its inputs come from", "De onde vêm suas entradas")), g(4), from("Starship_DistFromOwn", "DistFromOwn of DistanceTimeslice15", "DistFromOwn de DistanceTimeslice15"), from("StarShip_ZoneEShips", "ZoneEShips of Zone8", "ZoneEShips de Zone8"), from("StarShip_ZoneFShips", "ZoneFShips of Zone8", "ZoneFShips de Zone8"), g(10),
				DesignKit.strong(t("Its outputs", "Suas saídas")), g(4), quiet(t("CloakMode, HarmPotential, OperatorSpecies and StarshipClass. No other instance uses them yet.", "CloakMode, HarmPotential, OperatorSpecies e StarshipClass. Nenhuma outra instância os usa ainda.")), g(18), left(DesignKit.button(t("Delete instance", "Excluir instância"))));
		return app(PlugInKit.document(bar(false, seeBeliefs()), classes(TOP, "StarShip0", INSTANCES), tooled(tools(false), map(true, "StarShip0")), right), t("5 instances, 5 links. 3 inputs are not linked and use their class's own table.", "5 instâncias, 5 ligações. 3 entradas não estão ligadas e usam a tabela da própria classe."));
	}

	static JComponent choice(Icon i, String name, String what, boolean on) {
		JComponent x = DesignKit.pad(DesignKit.row(10, new JLabel(i), DesignKit.column(DesignKit.body(name), DesignKit.caption(what)), DesignKit.push()), 6, 12, 6, 12);
		return on ? DesignKit.wide(x) : DesignKit.wide(CoreMockups.disabled(x));
	}

	static JComponent popup(JComponent... c) {
		JPanel m = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		m.setLayout(new BorderLayout());
		m.add(DesignKit.column(c), BorderLayout.NORTH);
		return DesignKit.pad(m, 6, 2, 6, 2);
	}

	static JComponent rule() {
		JComponent x = DesignKit.panel(new BorderLayout());
		return DesignKit.wide(DesignKit.pref(DesignKit.edge((JPanel) x, 1, 0, 0, 0), 10, 1));
	}

	static JComponent adding() {
		JComponent right = CoreMockups.inspector(PART, t("Class", "Classe"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field(TOP, ""), g(18), DesignKit.strong(t("Inputs not linked yet", "Entradas ainda não ligadas")), g(6), from("StarShip_ZoneEShips", "of StarShip0", "de StarShip0"), from("StarShip_ZoneFShips", "of StarShip0", "de StarShip0"), from("DistFromOwnPrev", "of DistanceTimeslice21", "de DistanceTimeslice21"),
				g(4), quiet(t("Until you link an input, it uses the table it has in its own class.", "Enquanto você não liga uma entrada, ela usa a tabela que tem na própria classe.")), g(18), DesignKit.strong(t("To link", "Para ligar")), g(4), quiet(t("Drag from an output to an input. Outputs are on the bottom edge of a box, inputs on the top edge.", "Arraste de uma saída até uma entrada. As saídas ficam na borda de baixo da caixa, e as entradas na de cima.")));
		String[] made = { "StarShip0", "DistanceTimeslice21", "DistanceTimeslice18", "DistanceTimeslice15" };
		JComponent base = app(PlugInKit.document(bar(false, seeBeliefs()), classes(TOP, TOP, made), tooled(tools(true), map(false, null)), right), t("Choose a class, then click where the instance goes.", "Escolha uma classe e clique onde a instância vai ficar."));
		JComponent menu = popup(choice(DesignKit.glyph(PART), "StarShip", t("3 inputs, 4 outputs", "3 entradas, 4 saídas"), true), choice(DesignKit.glyph(PART), "Zone", t("2 inputs, 4 outputs", "2 entradas, 4 saídas"), true), choice(DesignKit.glyph(PART), "DistanceTimeslice", t("1 input, 1 output", "1 entrada, 1 saída"), true),
				choice(DesignKit.glyph(PART), TOP, t("A class can't contain itself", "Uma classe não pode conter a si mesma"), false), g(4), rule(), g(4), DesignKit.pad(DesignKit.row(0, DesignKit.link(t("From a class file…", "De um arquivo de classe…")), DesignKit.push()), 5, 12, 5, 12));
		return MebnEditor2Mockups.over(base, menu, 408, 186, 286, 236, false);
	}

	static JComponent chips(String... s) {
		JComponent[] c = new JComponent[s.length + 1];
		for (int i = 0; i < s.length; i++) {
			c[i] = DesignKit.chip(s[i]);
		}
		c[s.length] = DesignKit.push();
		return DesignKit.row(5, c);
	}

	static JComponent wrongLink() {
		Sheet s = map(true, null);
		s.ties.add(new Tie("DistanceTimeslice21<DistFromOwn", "Zone8>ZoneMDPrev", true, true, true));
		JPanel why = new DesignKit.Rounded(DesignKit.p.warningFill(), DesignKit.p.warning(), 8);
		why.setLayout(new BorderLayout());
		why.add(PlugInKit.say(t("<b>These two can't be linked.</b> An input becomes the output that feeds it, so both need the same states.", "<b>Estes dois não podem ser ligados.</b> Uma entrada passa a ser a saída que a alimenta, então os dois precisam dos mesmos estados."), 236));
		JComponent right = CoreMockups.inspector(IN, t("Link", "Ligação"), DesignKit.wide(DesignKit.pad(why, 9, 11, 9, 11)), g(16), DesignKit.strong(t("From DistFromOwn", "De DistFromOwn")), g(3), DesignKit.caption(t("output of DistanceTimeslice21, 6 states", "saída de DistanceTimeslice21, 6 estados")), g(7), chips("Phaser2Range", "Phaser1Range"), g(5), chips("TorpedoRange", "OutOfRange"), g(5), chips("PulseCanonRange", "Absurd"), g(16),
				DesignKit.strong(t("To ZoneMDPrev", "Para ZoneMDPrev")), g(3), DesignKit.caption(t("input of Zone8, 3 states", "entrada de Zone8, 3 estados")), g(7), chips("High", "Low", "Medium"), g(18), DesignKit.strong(t("What fits here", "O que serve aqui")), g(4), say(t("<b>ZoneMD</b> of another instance of <b>Zone</b>: it has the states High, Low and Medium.", "<b>ZoneMD</b> de outra instância de <b>Zone</b>: ele tem os estados High, Low e Medium.")), g(8),
				left(DesignKit.button(t("Add a Zone and link it", "Adicionar uma Zone e ligar"))), g(6), left(DesignKit.button(t("Remove this link", "Remover esta ligação"))));
		return app(PlugInKit.document(bar(false, seeBeliefs()), classes(TOP, TOP, INSTANCES), tooled(tools(false), s), right), t("The link was not made.", "A ligação não foi feita."));
	}

	// ---- the result ----

	static Sheet result(int when) {
		Sheet s = new Sheet(null, TOP, t("The compiled network · 5 instances, 14 nodes · each box shows its most likely states", "A rede compilada · 5 instâncias, 14 nós · cada caixa mostra os estados mais prováveis"));
		for (String i : INSTANCES) {
			Box b = place(i, t("class ", "classe ") + classOf(i));
			b.rows = when > 0 ? rows(i, when, "Zone8_ZoneEShips") : rows(i, 0);
			s.boxes.add(b);
		}
		s.ties.add(new Tie("DistanceTimeslice21", "DistanceTimeslice18", true, false, false, "DistFromOwn"));
		s.ties.add(new Tie("DistanceTimeslice18", "DistanceTimeslice15", true, false, false, "DistFromOwn"));
		s.ties.add(new Tie("DistanceTimeslice15", "StarShip0", true, false, false, "DistFromOwn"));
		s.ties.add(new Tie("Zone8", "StarShip0", true, false, false, "ZoneEShips", "ZoneFShips"));
		s.legend(new Object[] { DesignKit.icon(30, 12, g -> DesignKit.arrow(g, 1, 6, 28, 6, DesignKit.p.arc(), new BasicStroke(1.5f))), t("an output that feeds the next instance", "uma saída que alimenta a próxima instância") });
		return s;
	}

	static JComponent whole(int when) {
		String[] seen = when > 0 ? new String[] { SEEN } : new String[0];
		JComponent right = CoreMockups.inspector(PART, TOP, DesignKit.strong(t("What you are seeing", "O que você está vendo")), g(4), say(t("UnBBayes made one network from the 5 instances and calculated all of it.", "O UnBBayes fez uma única rede com as 5 instâncias e calculou tudo.")), g(10),
				say(t("A linked input is not repeated: <b>StarShip_ZoneEShips</b> in StarShip0 <i>is</i> <b>ZoneEShips</b> in Zone8.", "Uma entrada ligada não é repetida: <b>StarShip_ZoneEShips</b> em StarShip0 <i>é</i> <b>ZoneEShips</b> em Zone8.")), g(20), DesignKit.strong(t("Look inside", "Olhar por dentro")), g(4),
				say(t("Double-click a box to see its cards and add evidence. The name above the canvas brings you back here.", "Clique duas vezes em uma caixa para ver seus cartões e adicionar evidências. O nome acima da rede traz você de volta.")), g(20), CoreMockups.head(t("Made from", "Feita de"), t("Edit in Model", "Editar no Modelo")), g(4),
				line(-22, 0, DesignKit.glyph(PART), "StarShip", t("1 instance", "1 instância"), false), line(-22, 0, DesignKit.glyph(PART), "Zone", t("1 instance", "1 instância"), false), line(-22, 0, DesignKit.glyph(PART), "DistanceTimeslice", t("3 instances", "3 instâncias"), false));
		return app(PlugInKit.document(bar(true, clear()), instanceList(TOP, seen), result(when), right), when > 0 ? t("ZoneEShips of Zone8 observed as C2", "ZoneEShips de Zone8 observado como C2") : t("Everything is calculated. No evidence yet.", "Tudo calculado. Nenhuma evidência ainda."));
	}

	static Var v(String instance, String name) {
		return var(instance + "_" + name);
	}

	static JComponent zone() {
		Sheet s = new Sheet(TOP, "Zone8", t("Instance of the class Zone · 6 nodes", "Instância da classe Zone · 6 nós"));
		String to = t("to StarShip0", "vai para StarShip0"), z = "Zone8";
		s.card(v(z, "CloakMode"), "CloakMode", 1, 20, 130, null, false, false).card(v(z, "ZoneMDPrev"), "ZoneMDPrev", 1, 228, 130, null, false, false).card(v(z, "ZoneNature"), "ZoneNature", 1, 458, 130, null, false, true)
				.card(v(z, "ZoneMD"), "ZoneMD", 1, 40, 400, null, false, false).card(v(z, "ZoneFShips"), "ZoneFShips", 1, 252, 400, to, false, false).card(v(z, "ZoneEShips"), "ZoneEShips", 1, 494, 400, to, true, false);
		s.tie("CloakMode", "ZoneMD", false).tie("ZoneMDPrev", "ZoneMD", false).tie("ZoneNature", "ZoneMD", true).tie("ZoneNature", "ZoneFShips", true).tie("ZoneNature", "ZoneEShips", true);
		JComponent right = CoreMockups.inspector("ZoneNature", DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), g(8), changed(v(z, "ZoneNature"), 0, 1), g(8), say(t("Two enemy ships raised <b>PlanetarySystem</b> from 15.0% to 74.7%.", "Duas naves inimigas aumentaram <b>PlanetarySystem</b> de 15,0% para 74,7%.")), g(20), DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), g(4),
				CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is ", "É ") + "DeepSpace", false), CoreMockups.radio(t("It is ", "É ") + "BlackHoleBoundary", false), CoreMockups.radio(t("It is ", "É ") + "PlanetarySystem", false), CoreMockups.radio(t("Uncertain evidence…", "Evidência incerta…"), false), g(18), CoreMockups.head(t("Class: ", "Classe: ") + "Zone", t("Edit in Model", "Editar no Modelo")));
		return app(PlugInKit.document(bar(true, clear()), instanceList(z, SEEN), s, right), t("ZoneEShips of Zone8 observed as C2. All 5 instances are up to date.", "ZoneEShips de Zone8 observado como C2. As 5 instâncias estão atualizadas."));
	}

	static JComponent ship() {
		Sheet s = new Sheet(TOP, "StarShip0", t("Instance of the class StarShip · 4 nodes of its own, 3 from other instances", "Instância da classe StarShip · 4 nós próprios, 3 de outras instâncias"));
		String h = "StarShip0", z = t("of Zone8", "de Zone8");
		s.card(v("DistanceTimeslice15", "DistFromOwn"), "Starship_DistFromOwn", 1, 14, 92, null, false, false).card(v("Zone8", "ZoneEShips"), "StarShip_ZoneEShips", 1, 260, 92, z, true, false).card(v("Zone8", "ZoneFShips"), "StarShip_ZoneFShips", 1, 505, 92, z, false, false)
				.card(v(h, "StarshipClass"), "StarshipClass", 1, 240, 296, null, false, false).card(v(h, "OperatorSpecies"), "OperatorSpecies", 1, 500, 296, null, false, false).card(v(h, "HarmPotential"), "HarmPotential", 1, 60, 506, null, false, true).card(v(h, "CloakMode"), "CloakMode", 1, 420, 506, null, false, false);
		s.tie("StarShip_ZoneEShips", "OperatorSpecies", false).tie("StarShip_ZoneFShips", "OperatorSpecies", false).tie("OperatorSpecies", "StarshipClass", false).tie("OperatorSpecies", "CloakMode", false).tie("StarshipClass", "CloakMode", false).tie("StarshipClass", "HarmPotential", true).tie("Starship_DistFromOwn", "HarmPotential", true);
		JComponent right = CoreMockups.inspector("HarmPotential", DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), g(8), changed(v(h, "HarmPotential"), 0, 1), g(8), say(t("Two enemy ships raised <b>True</b> from 8.1% to 57.4%.", "Duas naves inimigas aumentaram <b>True</b> de 8,1% para 57,4%.")), g(20), DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), g(4),
				CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is ", "É ") + "True", false), CoreMockups.radio(t("It is ", "É ") + "False", false), CoreMockups.radio(t("It is ", "É ") + "Absurd", false), CoreMockups.radio(t("Uncertain evidence…", "Evidência incerta…"), false), g(18), DesignKit.strong(t("Where the evidence is", "Onde está a evidência")), g(4),
				say(t("<b>StarShip_ZoneEShips</b> is ZoneEShips of Zone8. You observed it there.", "<b>StarShip_ZoneEShips</b> é ZoneEShips de Zone8. Você o observou lá.")), g(6), left(DesignKit.link(t("Open Zone8", "Abrir Zone8"))));
		return app(PlugInKit.document(bar(true, clear()), instanceList(h, SEEN), s, right), t("ZoneEShips of Zone8 observed as C2. All 5 instances are up to date.", "ZoneEShips de Zone8 observado como C2. As 5 instâncias estão atualizadas."));
	}

	static JComponent more() {
		JComponent m = popup(choice(wholeIcon(), t("Open as a sectioned network (MSBN)", "Abrir como rede seccionada (MSBN)"), t("A copy with one subnetwork for each instance", "Uma cópia com uma sub-rede por instância"), true), g(4), rule(), g(4), choice(DesignKit.icon(18, 14, g -> { }), t("Save as picture…", "Salvar como imagem…"), t("What is on the canvas now", "O que está na tela agora"), true),
				choice(DesignKit.icon(18, 14, g -> { }), t("Print…", "Imprimir…"), t("The network, or its tables", "A rede ou suas tabelas"), true), choice(DesignKit.icon(18, 14, g -> { }), t("Calculation log", "Registro do cálculo"), t("The steps of the last calculation", "Os passos do último cálculo"), true), choice(DesignKit.icon(18, 14, g -> { }), t("Options…", "Opções…"), t("Calculation, tables, names and colours", "Cálculo, tabelas, nomes e cores"), true));
		return MebnEditor2Mockups.over(whole(1), m, 846, 134, 318, 246, false);
	}
}
