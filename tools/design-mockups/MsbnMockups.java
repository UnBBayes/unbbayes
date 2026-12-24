import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of MSBN 2.0, multiply sectioned Bayesian networks (#2216). Never shipped.
 *
 * <p>The model is the plug-in's own example, the folder examples/msbn/starTrek: its five subnetworks, the nodes they
 * share and their tables are read from the .net files, and docs/tutorials/msbn.md checks them. The probabilities were
 * calculated by MSBN 1.2.0 on UnBBayes 4.50.0: before any evidence, with Zone8_ZoneEShips observed as C2 (HarmPotential
 * goes from 8.12% to 57.45%), and with DistanceTimeslice21_DistFromOwn also observed as OutOfRange (36.33%). Which
 * subnetworks are waiting follows the path the plug-in walks in SingleAgentMSBN.shiftAttention. Without
 * DistanceTimeslice18 the plug-in really refuses to compile.</p>
 */
public final class MsbnMockups {
	static final String SHIP = "StarShip0", ZONE = "Zone8", D21 = "DistanceTimeslice21", D18 = "DistanceTimeslice18", D15 = "DistanceTimeslice15";
	static final String[] PARTS = { D21, D18, D15, SHIP, ZONE };
	static final String SHIPS2 = "Zone8|ZoneEShips|C2", FAR = "DistanceTimeslice21|DistFromOwn|OutOfRange";

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-map", MsbnMockups::map);
			s.put("02-subnetwork", MsbnMockups::edit);
			s.put("03-evidence", MsbnMockups::zone);
			s.put("04-starship", MsbnMockups::ship);
			s.put("05-route", MsbnMockups::route);
			s.put("06-not-linked", MsbnMockups::broken);
			s.put("07-starship-pt", MsbnMockups::ship);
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

	static JComponent app(JComponent page, String status) {
		return PlugInKit.app(false, "starTrek", page, status, "100%");
	}

	static final int NOW = 1, DONE = 2, WAITS = 3;

	static String word(int state) {
		return state == NOW ? t("calculated now", "calculada agora") : state == DONE ? t("up to date", "atualizada") : state == WAITS ? t("waiting", "aguardando") : null;
	}

	/** Calculated now: a full dot; up to date: a check; waiting: an empty dot. */
	static Icon mark(int state) {
		return DesignKit.icon(14, 14, g -> {
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setColor(state == NOW ? DesignKit.p.accent() : DesignKit.p.mutedText());
			if (state == DONE) {
				g.draw(new Line2D.Double(2.5, 7.5, 5.5, 10.5));
				g.draw(new Line2D.Double(5.5, 10.5, 11.5, 3.5));
			} else if (state == NOW) {
				g.fill(new Ellipse2D.Double(2, 2, 10, 10));
			} else {
				g.draw(new Ellipse2D.Double(2.5, 2.5, 9, 9));
			}
		});
	}

	// ---- the list ----

	static JComponent list(String open, String sel, String[] parts, String[] nodes) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Subnetworks", "Sub-redes")), DesignKit.push(), DesignKit.link(t("Add…", "Adicionar…"))), g(8), DesignKit.search(t("Find a node", "Buscar um nó")), g(8), line(0, 2, wholeIcon(), t("All subnetworks", "Todas as sub-redes"), null, sel == null)));
		for (String s : parts) {
			c.add(line(12, s.equals(open) ? 2 : 1, DesignKit.glyph(PART), s, null, s.equals(sel)));
			if (s.equals(open)) {
				for (String n : nodes) {
					String[] q = n.split("_"); // the subnetwork's own name is not repeated
					c.add(DesignKit.item(12, DesignKit.glyph(q[0].equals(s) ? CH : IN), q[1], null, n.equals(sel)));
				}
			}
		}
		return CoreMockups.top(DesignKit.all(c));
	}

	/** The state of each subnetwork, in the order of PARTS. */
	static JComponent beliefList(String sel, int[] state, String... seen) {
		List<JComponent> c = new ArrayList<>(List.of(evidence(seen)));
		c.addAll(List.of(DesignKit.section(t("Subnetworks", "Sub-redes")), g(8), DesignKit.search(t("Find a node", "Buscar um nó")), g(8), line(0, 2, wholeIcon(), t("All subnetworks", "Todas as sub-redes"), null, sel == null)));
		for (int i = 0; i < PARTS.length; i++) {
			c.add(line(12, 1, mark(state[i]), PARTS[i], null, PARTS[i].equals(sel)));
		}
		c.addAll(List.of(g(16), DesignKit.strong(t("What the marks mean", "O que as marcas dizem")), g(6)));
		String[][] m = { { "calculated now: has all the evidence", "calculada agora: tem tudo" }, { "up to date", "atualizada" }, { "waiting: new evidence not in yet", "aguardando: falta evidência nova" } };
		for (int i = 0; i < 3; i++) {
			JLabel l = DesignKit.caption(t(m[i][0], m[i][1]));
			l.setIcon(mark(i + 1));
			l.setIconTextGap(8);
			c.add(DesignKit.pad(l, 3, 0, 3, 0));
		}
		return CoreMockups.top(DesignKit.all(c));
	}

	// ---- the map ----

	/** What each pair of neighbours shares: the names are cut in two lines at the underscore. */
	static final Object[][] LINKS = { { D21, D18, new String[] { "DistanceTimeslice21_DistFromOwn" } }, { D18, D15, new String[] { "DistanceTimeslice18_DistFromOwn" } }, { D15, SHIP, new String[] { "DistanceTimeslice15_", "DistFromOwn" } }, { ZONE, SHIP, new String[] { "Zone8_ZoneEShips", "Zone8_ZoneFShips" } } };

	static final int[] SIZE = { 2, 2, 2, 7, 6 };

	static Sheet whole(String line, int when, int[] state, String without, String... seen) {
		Sheet s = new Sheet(null, t("All subnetworks", "Todas as sub-redes"), line);
		for (int i = 0; i < PARTS.length; i++) {
			if (PARTS[i].equals(without)) {
				continue;
			}
			int shared = i == 3 ? 3 : i == 0 ? 1 : 2;
			Box b = place(PARTS[i], t(SIZE[i] + " nodes, " + shared + " shared", SIZE[i] + " nós, " + shared + (shared > 1 ? " compartilhados" : " compartilhado")));
			b.rows = rows(PARTS[i], when, seen);
			if (state != null) {
				b.badge = word(state[i]);
				b.now = state[i] == NOW;
			}
			s.boxes.add(b);
		}
		for (Object[] l : LINKS) {
			if (!l[0].equals(without) && !l[1].equals(without)) {
				s.ties.add(new Tie((String) l[0], (String) l[1], false, false, false, (String[]) l[2]));
			}
		}
		return s;
	}

	static Object[] shares() {
		return new Object[] { DesignKit.icon(30, 14, g -> {
			g.setColor(DesignKit.p.arc());
			g.setStroke(new BasicStroke(1.4f));
			g.draw(new Line2D.Double(0, 7, 30, 7));
			g.setColor(DesignKit.panel());
			g.fill(new Rectangle2D.Double(8, 2, 14, 10));
			g.setColor(DesignKit.p.arc());
			g.draw(new Rectangle2D.Double(8, 2, 14, 10));
		}), t("the nodes that two subnetworks share", "os nós que duas sub-redes compartilham") };
	}

	static JComponent node(DesignKit.Kind k, String name) {
		return DesignKit.item(-8, DesignKit.glyph(k), name, null, false);
	}

	static JComponent map() {
		Sheet s = whole(t("5 subnetworks, 14 nodes · linked by the nodes they share", "5 sub-redes, 14 nós · ligadas pelos nós que compartilham"), -1, null, null).legend(shares());
		s.ties.remove(3);
		s.ties.add(new Tie(ZONE, SHIP, false, true, false, "Zone8_ZoneEShips", "Zone8_ZoneFShips"));
		JComponent right = CoreMockups.inspector(PART, t("Link", "Ligação"), DesignKit.strong(t("Zone8 and StarShip0 share 2 nodes", "Zone8 e StarShip0 compartilham 2 nós")), g(6), node(CH, "Zone8_ZoneEShips"), node(CH, "Zone8_ZoneFShips"), g(8),
				say(t("A node with the same name in two subnetworks is one node. What you learn on one side reaches the other through it.", "Um nó com o mesmo nome em duas sub-redes é um só nó. O que você descobre de um lado chega ao outro por ele.")), g(8), quiet(t("Their tables are in Zone8.", "As tabelas deles estão em Zone8.")), g(20),
				DesignKit.strong(t("Can it be calculated?", "Dá para calcular?")), g(4), say(t("✓ Yes. Every subnetwork can be reached from every other, in one way only.", "✓ Sim. De cada sub-rede se chega a todas as outras, por um só caminho.")), g(6), quiet(t("UnBBayes finds these links by itself. The technical name is a hypertree.", "O UnBBayes encontra essas ligações sozinho. O nome técnico é hiperárvore.")), g(20),
				DesignKit.strong(t("On disk", "No disco")), g(4), quiet(t("The folder starTrek, with one .net file for each subnetwork.", "A pasta starTrek, com um arquivo .net para cada sub-rede.")));
		return app(PlugInKit.document(bar(false, seeBeliefs()), list(null, null, PARTS, null), s, right), t("5 subnetworks, 4 links", "5 sub-redes, 4 ligações"));
	}

	// ---- one subnetwork ----

	static final String[] SHIP_NODES = { "DistanceTimeslice15_DistFromOwn", "Zone8_ZoneEShips", "Zone8_ZoneFShips", "StarShip0_CloakMode", "StarShip0_HarmPotential", "StarShip0_OperatorSpecies", "StarShip0_StarshipClass" };

	static Sheet arcs(Sheet s, boolean harm) {
		s.tie("Zone8_ZoneEShips", "StarShip0_OperatorSpecies", !harm).tie("Zone8_ZoneFShips", "StarShip0_OperatorSpecies", false).tie("StarShip0_OperatorSpecies", "StarShip0_StarshipClass", false).tie("StarShip0_OperatorSpecies", "StarShip0_CloakMode", false).tie("StarShip0_StarshipClass", "StarShip0_CloakMode", false);
		return s.tie("StarShip0_StarshipClass", "StarShip0_HarmPotential", harm).tie("DistanceTimeslice15_DistFromOwn", "StarShip0_HarmPotential", harm);
	}

	static JComponent edit() {
		Sheet s = new Sheet(t("All subnetworks", "Todas as sub-redes"), SHIP, t("Subnetwork · 7 nodes, 3 shared with its neighbours", "Sub-rede · 7 nós, 3 compartilhados com as vizinhas"));
		String z = t("shared with Zone8", "compartilhado com Zone8");
		s.pill(SHIP_NODES[0], IN, t("shared with DistanceTimeslice15", "compartilhado com DistanceTimeslice15"), 158, 150, false).pill(SHIP_NODES[1], IN, z, 408, 150, true).pill(SHIP_NODES[2], IN, z, 618, 150, false).pill(SHIP_NODES[5], CH, null, 540, 275, false).pill(SHIP_NODES[6], CH, null, 350, 385, false).pill(SHIP_NODES[4], CH, null, 180, 510, false).pill(SHIP_NODES[3], CH, null, 550, 510, false);
		arcs(s, false).legend(new Object[] { DesignKit.glyph(IN), t("Shared: its table is in the other one", "Compartilhado: a tabela está na outra") }, new Object[] { DesignKit.glyph(CH), t("Only in this subnetwork", "Só nesta sub-rede") });
		JComponent right = CoreMockups.inspector(IN, t("Shared node", "Nó compartilhado"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("Zone8_ZoneEShips", ""), g(6), quiet(t("Rename it here and it is renamed in Zone8 too, so the two stay linked.", "Se você mudar o nome aqui, ele muda também em Zone8, e as duas continuam ligadas.")), g(18),
				CoreMockups.head(t("Shared with", "Compartilhado com"), t("Open", "Abrir")), g(4), node(PART, ZONE), g(14), DesignKit.strong(t("States", "Estados")), g(6), DesignKit.row(5, DesignKit.chip("C0"), DesignKit.chip("C1"), DesignKit.chip("C2"), DesignKit.chip("C3"), DesignKit.push()), g(5), DesignKit.row(5, DesignKit.chip("MoreThan3"), DesignKit.push()), g(18),
				DesignKit.strong(t("Probability table", "Tabela de probabilidades")), g(4), say(t("It is in <b>Zone8</b>, where this node depends on Zone8_ZoneNature.", "Está em <b>Zone8</b>, onde este nó depende de Zone8_ZoneNature.")), g(8), left(DesignKit.button(t("Edit it in Zone8", "Editar em Zone8"))), g(18), CoreMockups.head(t("Appearance", "Aparência"), t("Colour and size…", "Cor e tamanho…")));
		return app(PlugInKit.document(bar(false, seeBeliefs()), list(SHIP, SHIP_NODES[1], PARTS, SHIP_NODES), tooled(CoreMockups.modelTools(), s), right), t("StarShip0: 7 nodes, 7 arcs", "StarShip0: 7 nós, 7 arcos"));
	}

	// ---- beliefs ----

	static JComponent head(int state) {
		JLabel l = DesignKit.strong(state == NOW ? t("Calculated now", "Calculada agora") : t("Waiting", "Aguardando"));
		l.setIcon(mark(state));
		l.setIconTextGap(7);
		return l;
	}

	static JComponent updateAll() {
		return left(DesignKit.button(t("Update all", "Atualizar todas")));
	}

	static JComponent zone() {
		Sheet s = new Sheet(t("All subnetworks", "Todas as sub-redes"), ZONE, t("Subnetwork · 6 nodes, 2 shared with StarShip0", "Sub-rede · 6 nós, 2 compartilhados com StarShip0"));
		String n = t("shared", "compartilhado");
		s.card(var("Zone8_CloakMode"), "Zone8_CloakMode", 1, 16, 130, null, false, false).card(var("Zone8_ZoneMDPrev"), "Zone8_ZoneMDPrev", 1, 226, 130, null, false, false).card(var("Zone8_ZoneNature"), "Zone8_ZoneNature", 1, 462, 130, null, false, false)
				.card(var("Zone8_ZoneMD"), "Zone8_ZoneMD", 1, 20, 400, null, false, false).card(var("Zone8_ZoneFShips"), "Zone8_ZoneFShips", 1, 222, 400, n, false, false).card(var("Zone8_ZoneEShips"), "Zone8_ZoneEShips", 1, 472, 400, n, true, false);
		s.tie("Zone8_CloakMode", "Zone8_ZoneMD", false).tie("Zone8_ZoneMDPrev", "Zone8_ZoneMD", false).tie("Zone8_ZoneNature", "Zone8_ZoneMD", false).tie("Zone8_ZoneNature", "Zone8_ZoneFShips", false).tie("Zone8_ZoneNature", "Zone8_ZoneEShips", false);
		JComponent right = CoreMockups.inspector(PART, ZONE, head(NOW), g(4), say(t("Because you opened it. UnBBayes calculates the subnetwork you are looking at, so a large network stays fast.", "Porque você a abriu. O UnBBayes calcula a sub-rede que você está vendo, e assim uma rede grande continua rápida.")), g(18), DesignKit.strong(t("What the evidence changed here", "O que a evidência mudou aqui")), g(4), DesignKit.caption("Zone8_ZoneNature"), g(8), changed(var("Zone8_ZoneNature"), 0, 1), g(18),
				head(WAITS), g(4), say(t("The 4 others don't know yet that <b>Zone8_ZoneEShips</b> is <b>C2</b>. Open one, and UnBBayes tells it on the way.", "As outras 4 ainda não sabem que <b>Zone8_ZoneEShips</b> é <b>C2</b>. Abra uma, e o UnBBayes avisa no caminho.")), g(10), updateAll(), g(18), DesignKit.strong(t("Next to it", "Ao lado dela")), g(4), node(PART, SHIP), quiet(t("Shares Zone8_ZoneEShips and Zone8_ZoneFShips.", "Compartilha Zone8_ZoneEShips e Zone8_ZoneFShips.")));
		return app(PlugInKit.document(bar(true, clear()), beliefList(ZONE, new int[] { WAITS, WAITS, WAITS, WAITS, NOW }, SHIPS2), s, right), t("Zone8_ZoneEShips observed as C2. Zone8 is calculated; 4 subnetworks are waiting.", "Zone8_ZoneEShips observado como C2. Zone8 está calculada; 4 sub-redes aguardam."));
	}

	static JComponent ship() {
		Sheet s = new Sheet(t("All subnetworks", "Todas as sub-redes"), SHIP, t("Subnetwork · 7 nodes, 3 shared with its neighbours", "Sub-rede · 7 nós, 3 compartilhados com as vizinhas"));
		String n = t("shared", "comum");
		s.card(var(SHIP_NODES[0]), SHIP_NODES[0], 1, 12, 92, null, false, false).card(var(SHIP_NODES[1]), SHIP_NODES[1], 1, 278, 92, n, true, false).card(var(SHIP_NODES[2]), SHIP_NODES[2], 1, 520, 92, n, false, false)
				.card(var(SHIP_NODES[6]), SHIP_NODES[6], 1, 236, 296, null, false, false).card(var(SHIP_NODES[5]), SHIP_NODES[5], 1, 492, 296, null, false, false).card(var(SHIP_NODES[4]), SHIP_NODES[4], 1, 50, 506, null, false, true).card(var(SHIP_NODES[3]), SHIP_NODES[3], 1, 420, 506, null, false, false);
		arcs(s, true);
		JComponent right = CoreMockups.inspector(PART, SHIP, head(NOW), g(4), say(t("Because you opened it. On the way, Zone8 passed on what it knows about the 2 nodes they share:", "Porque você a abriu. No caminho, Zone8 passou o que sabe sobre os 2 nós que elas compartilham:")), g(4), node(CH, SHIP_NODES[1]), node(CH, SHIP_NODES[2]), g(14),
				DesignKit.strong(t("What the evidence changed here", "O que a evidência mudou aqui")), g(4), DesignKit.caption(SHIP_NODES[4]), g(8), changed(var(SHIP_NODES[4]), 0, 1), g(8), say(t("Two enemy ships in Zone8 raised <b>True</b> from 8.1% to 57.4%.", "Duas naves inimigas em Zone8 aumentaram <b>True</b> de 8,1% para 57,4%.")), g(16),
				head(WAITS), g(4), say(t("The 3 distances were not on the way. They get the news when you open them.", "As 3 distâncias não estavam no caminho. Elas recebem a novidade quando você as abrir.")), g(10), updateAll());
		return app(PlugInKit.document(bar(true, clear()), beliefList(SHIP, new int[] { WAITS, WAITS, WAITS, NOW, DONE }, SHIPS2), s, right), t("Showing StarShip0, with the evidence of the other subnetworks.", "Mostrando StarShip0, com as evidências das outras sub-redes."));
	}

	/** One stop on the way: its number, its name and what it passes on. */
	static JComponent stop(int i, String name, String passes) {
		JLabel n = DesignKit.strong(name);
		n.setIcon(DesignKit.icon(20, 20, g -> {
			g.setColor(DesignKit.p.accent());
			g.setStroke(new BasicStroke(1.5f));
			g.draw(new Ellipse2D.Double(1, 1, 18, 18));
			CoreMockups.centre(g, "" + i, DesignKit.font(Font.BOLD, 11.5f), DesignKit.p.accent(), 10, 14);
		}));
		n.setIconTextGap(8);
		return passes == null ? DesignKit.row(0, n, DesignKit.push()) : DesignKit.column(n, DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("passes on ", "passa ") + passes)), 2, 28, 8, 0));
	}

	static JComponent route() {
		int[] state = { DONE, DONE, DONE, NOW, WAITS };
		Sheet s = whole(t("Each box shows its most likely states · double-click one to open it", "Cada caixa mostra os estados mais prováveis · clique duas vezes para abrir"), 2, state, null, "Zone8_ZoneEShips", "DistanceTimeslice21_DistFromOwn").legend(shares(), new Object[] { DesignKit.icon(30, 12, g -> DesignKit.arrow(g, 1, 6, 28, 6, DesignKit.p.accent(), new BasicStroke(2.4f))), t("the way of the new evidence", "o caminho da nova evidência") });
		for (int i = 0; i < 3; i++) {
			Tie q = s.ties.get(i);
			s.ties.set(i, new Tie(q.from, q.to, true, true, false, q.label));
		}
		JComponent right = CoreMockups.inspector(PART, t("How the news travelled", "Como a novidade viajou"), say(t("At moment 21 the ship was <b>OutOfRange</b>. You opened StarShip0, so UnBBayes took that along:", "No momento 21 a nave estava <b>OutOfRange</b>. Você abriu StarShip0, e o UnBBayes levou isso no caminho:")), g(12), stop(1, D21, t("where the ship was at 21", "onde a nave estava em 21")), stop(2, D18, t("where it was at 18", "onde ela estava em 18")), stop(3, D15, t("where it is now, at 15", "onde ela está agora, em 15")), stop(4, SHIP, null), g(18),
				DesignKit.strong(t("What it changed", "O que mudou")), g(4), DesignKit.caption(SHIP_NODES[4]), g(8), changed(var(SHIP_NODES[4]), 1, 2), g(8), say(t("A ship that was far is probably still far. <b>True</b> fell from 57.4% to 36.3%.", "Uma nave que estava longe provavelmente continua longe. <b>True</b> caiu de 57,4% para 36,3%.")), g(16), head(WAITS), g(4), say(t("Zone8 was not on the way.", "Zone8 não estava no caminho.")), g(8), updateAll());
		return app(PlugInKit.document(bar(true, clear()), beliefList(null, state, SHIPS2, FAR), s, right), t("StarShip0 is calculated. Zone8 is waiting.", "StarShip0 está calculada. Zone8 aguarda."));
	}

	// ---- when they don't link ----

	static JComponent broken() {
		String[] left = { D21, D15, SHIP, ZONE };
		Sheet s = whole(t("4 subnetworks, in 2 groups that share no node", "4 sub-redes, em 2 grupos sem nó em comum"), -1, null, D18).legend(shares());
		s.boxes.get(0).open = true;
		s.boxes.get(0).badge = t("not linked", "não ligada");
		s.boxes.set(0, isolated(s.boxes.get(0)));
		JComponent canvas = CoreStatesMockups.banner(t("DistanceTimeslice21 shares no node with the others, so beliefs can't be calculated yet.", "DistanceTimeslice21 não compartilha nenhum nó com as outras. Ainda não dá para calcular."), s);
		JComponent right = CoreMockups.inspector(PART, D21, DesignKit.strong(t("Why it is not linked", "Por que não está ligada")), g(4), say(t("Two subnetworks are linked when a node has the same name in both. These names are only here:", "Duas sub-redes se ligam quando um nó tem o mesmo nome nas duas. Estes nomes só existem aqui:")), g(4), DesignKit.item(-8, DesignKit.glyph(CH), "DistanceTimeslice21_DistFromOwn", null, false), DesignKit.item(-8, DesignKit.glyph(CH), "DistanceTimeslice21_DistFromOwnPrev", null, false), g(18),
				DesignKit.strong(t("Ways to fix it", "Como resolver")), g(8), say(t("A subnetwork between them is missing:", "Falta uma sub-rede entre elas:")), g(5), DesignKit.row(0, DesignKit.button(t("Add from a file…", "Adicionar de um arquivo…")), DesignKit.push()), g(12), say(t("The same thing has two names:", "A mesma coisa tem dois nomes:")), g(5), DesignKit.row(0, DesignKit.button(t("Make two nodes one…", "Unir dois nós…")), DesignKit.push()), g(12),
				say(t("It doesn't belong to this model:", "Ela não faz parte deste modelo:")), g(5), DesignKit.row(0, DesignKit.button(t("Remove DistanceTimeslice21", "Remover DistanceTimeslice21")), DesignKit.push()));
		return app(PlugInKit.document(bar(false, CoreMockups.disabled(seeBeliefs())), list(null, D21, left, null), canvas, right), t("4 subnetworks, 2 links", "4 sub-redes, 2 ligações"));
	}

	static Box isolated(Box b) {
		Box c = new Box(b.id, t("2 nodes, none shared", "2 nós, nenhum compartilhado"), b.x, b.y, b.w);
		c.rows = b.rows;
		c.open = true;
		c.badge = b.badge;
		return c;
	}
}
