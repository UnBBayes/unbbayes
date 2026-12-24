import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.*;

import unbbayes.gui.Theme;

/**
 * What the plug-in mockups share (#1768): a tab of the Core 5.0 window, a graph of pills and belief cards, side-panel
 * rows and a before/after bar. Never shipped. Compile it with DesignKit, the Core mockups and MebnLearningMockups.
 */
final class PlugInKit {
	static final int W = 1280, H = 844;

	private PlugInKit() {
	}

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	/** Paints every picture whose name contains the filter. Arguments: output folder, optional filter. */
	static void run(String[] a, java.util.function.Consumer<Map<String, Supplier<JComponent>>> screens) throws Exception {
		String only = a.length > 1 ? a[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			MebnLearningMockups.p = DesignKit.p;
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			screens.accept(s);
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), W, H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	/** The Core window with a plug-in's page in its last tab. */
	static JComponent app(boolean undo, String tab, JComponent page, String status, String zoom) {
		CoreMockups.undo = undo;
		return CoreMockups.app(1, page, status, zoom, t("Start", "Início"), tab + " ");
	}

	/** Guided steps, as in MEBN Learning, in a tab. */
	static JComponent steps(String tab, String title, String source, String[][] names, String[][] lines, int on, JComponent page, String status, JComponent... buttons) {
		return app(false, tab, (JComponent) CoreFamilyMockups.frame(MebnLearningMockups.workspace(tab, title, source, names, lines, on, page, status, buttons)).getContentPane(), null, null);
	}

	/** A plug-in document: a bar with the views and actions, a list, the centre and the panel of the selected thing. */
	static JComponent document(JComponent bar, JComponent side, JComponent centre, JComponent right) {
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(bar, 8, 12, 8, 12));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		if (side != null) {
			x.add(DesignKit.fixed(CoreMockups.framed(side, 0, 1), 252), BorderLayout.WEST);
		}
		x.add(centre);
		if (right != null) {
			x.add(DesignKit.fixed(CoreMockups.framed(right, 1, 0), 300), BorderLayout.EAST);
		}
		return x;
	}

	static Graph still(Graph g) {
		g.zoom.setVisible(false);
		return g;
	}

	/** Text that wraps at a width in pixels of the picture. */
	static JLabel say(String html, int px) {
		return DesignKit.wrapped(html, (int) (px / 1.34), 12.5f, DesignKit.p.text());
	}

	static JLabel quiet(String html, int px) {
		return DesignKit.wrapped(html, (int) (px / 1.34), 12f, DesignKit.p.mutedText());
	}

	/** The text column of the right panel. */
	static final int TEXT = 262;

	static JComponent north(JComponent c) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(c, BorderLayout.NORTH);
		return x;
	}

	// ---- a graph ----

	/** A node: centre as a fraction of the canvas; rows are {state, probability}; seen is the observed state or -1. */
	static class Node {
		final String id, label;
		final DesignKit.Kind kind;
		final double x, y;
		String sub, mark;
		Object[][] rows;
		int seen = -1;
		boolean sel, faint;

		Node(String id, String label, DesignKit.Kind kind, double x, double y) {
			this.id = id;
			this.label = label;
			this.kind = kind;
			this.x = x;
			this.y = y;
		}

		Node sub(String s) {
			sub = s;
			return this;
		}

		Node rows(Object[]... r) {
			rows = r;
			return this;
		}

		Node seen(int i) {
			seen = i;
			return this;
		}

		Node sel() {
			sel = true;
			return this;
		}

		Node faint() {
			faint = true;
			return this;
		}
	}

	enum Look {
		PLAIN, DASHED, ADDED, GONE
	}

	record Arc(String from, String to, Look look, String label, boolean sel) {
		Arc(String from, String to) {
			this(from, to, Look.PLAIN, null, false);
		}
	}

	static class Graph extends JPanel {
		final List<Node> nodes;
		final List<Arc> arcs;
		final JComponent zoom = CoreMockups.zoom();
		double cardW = 168;
		/** Drawn over the grid and under the arcs, for regions that group nodes. */
		DesignKit.Draw under;

		Graph(List<Node> nodes, List<Arc> arcs) {
			super(null);
			this.nodes = nodes;
			this.arcs = arcs;
			add(zoom);
		}

		@Override
		public void doLayout() {
			Dimension d = zoom.getPreferredSize();
			zoom.setBounds(getWidth() - d.width - 16, getHeight() - d.height - 14, d.width, d.height);
		}

		Node node(String id) {
			return nodes.stream().filter(n -> n.id.equals(id)).findFirst().orElseThrow(() -> new IllegalArgumentException(id));
		}

		Rectangle2D box(Node n) {
			double w, h;
			if (n.rows != null) {
				w = Math.max(cardW, DesignKit.width(DesignKit.font(Font.BOLD, 12.5f), n.label) + 56);
				for (Object[] r : n.rows) { // the state, its number and the bar side by side
					double text = DesignKit.width(DesignKit.font(Font.BOLD, 12f), (String) r[0]) + 100;
					w = Math.max(w, Math.max(text / .7, text + 40));
				}
				h = 38 + n.rows.length * 19;
			} else {
				w = Math.max(92, DesignKit.width(DesignKit.font(Font.BOLD, 13f), n.label) + 34);
				h = n.sub == null ? 34 : 44;
				if (n.sub != null) {
					w = Math.max(w, DesignKit.width(DesignKit.font(Font.PLAIN, 11.5f), n.sub) + 34);
				}
				if (n.kind == DesignKit.Kind.UTILITY) {
					w += 44;
					h += 18;
				}
			}
			// a node never leaves the canvas
			double x = Math.max(12, Math.min(getWidth() - w - 12, getWidth() * n.x - w / 2)), y = Math.max(12, Math.min(getHeight() - h - 12, getHeight() * n.y - h / 2));
			return new Rectangle2D.Double(x, y, w, h);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			if (under != null) {
				under.on(g);
			}
			List<Arc> order = new ArrayList<>(arcs);
			order.sort(Comparator.comparing(Arc::sel));
			List<Object[]> chips = new ArrayList<>();
			for (Arc a : order) {
				Rectangle2D f = box(node(a.from)), h = box(node(a.to));
				double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), e = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
				Color c = a.look == Look.GONE ? DesignKit.alpha(DesignKit.p.mutedText(), 150) : a.sel || a.look == Look.ADDED ? DesignKit.p.accent() : DesignKit.p.arc();
				float w = a.sel ? 2.4f : a.look == Look.ADDED ? 2.2f : 1.5f;
				DesignKit.arrow(g, s[0], s[1], e[0], e[1], c, a.look == Look.DASHED ? new BasicStroke(w, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] { 7f, 5f }, 0f) : new BasicStroke(w));
				String l = a.label != null ? a.label : a.look == Look.ADDED ? "+" : a.look == Look.GONE ? "×" : null;
				if (l != null) {
					chips.add(new Object[] { l, (s[0] + e[0]) / 2, (s[1] + e[1]) / 2, a.sel || a.look == Look.ADDED });
				}
			}
			for (Object[] c : chips) {
				chip(g, (String) c[0], (Double) c[1], (Double) c[2], (Boolean) c[3]);
			}
			for (Node n : nodes) {
				Graphics2D q = (Graphics2D) g.create();
				if (n.faint) {
					q.setComposite(AlphaComposite.SrcOver.derive(.55f));
				}
				if (n.rows != null) {
					card(q, n, box(n));
				} else {
					pill(q, n, box(n));
				}
				q.dispose();
			}
		}
	}

	static void chip(Graphics2D g, String s, double x, double y, boolean on) {
		g.setFont(DesignKit.font(Font.BOLD, 11.5f));
		double w = g.getFontMetrics().stringWidth(s) + 14, h = 19;
		Shape r = new RoundRectangle2D.Double(x - w / 2, y - h / 2, w, h, h, h);
		g.setColor(DesignKit.panel());
		g.fill(r);
		g.setColor(on ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(1.3f));
		g.draw(r);
		CoreMockups.centre(g, s, DesignKit.font(Font.BOLD, 11.5f), DesignKit.p.text(), x, y + 4);
	}

	static void halo(Graphics2D g, Shape s) {
		g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
		g.setStroke(new BasicStroke(7f));
		g.draw(s);
	}

	static void pill(Graphics2D g, Node n, Rectangle2D r) {
		Shape s = DesignKit.shape(n.kind, r.getX(), r.getY(), r.getWidth(), r.getHeight());
		if (n.sel) {
			halo(g, s);
		}
		g.setColor(n.kind.fill());
		g.fill(s);
		g.setColor(n.sel ? DesignKit.p.accent() : n.kind.line());
		g.setStroke(new BasicStroke(n.sel ? 2.2f : 1.4f));
		g.draw(s);
		double c = r.getCenterY();
		CoreMockups.centre(g, n.label, DesignKit.font(Font.BOLD, 13f), DesignKit.p.text(), r.getCenterX(), n.sub == null ? c + 4.5 : c - 3);
		if (n.sub != null) {
			CoreMockups.centre(g, n.sub, DesignKit.font(Font.PLAIN, 11.5f), DesignKit.p.mutedText(), r.getCenterX(), c + 12);
		}
	}

	/** Core 5.0's belief card: observed is green with a check, the most likely state is blue. */
	static void card(Graphics2D g, Node n, Rectangle2D r) {
		double x = r.getX(), y = r.getY(), w = r.getWidth(), h = r.getHeight();
		Color ev = DesignKit.p.evidence();
		RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, h, 14, 14);
		if (n.sel) {
			halo(g, s);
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
		if (n.mark != null) {
			g.setFont(DesignKit.font(Font.PLAIN, 11f));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(n.mark, (float) (x + w - 12 - g.getFontMetrics().stringWidth(n.mark)), (float) y + 20);
		}
		if (n.seen >= 0) {
			CoreMockups.check(g, x + w - 16, y + 16);
		}
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(x + 1, y + 30, w - 2, 1));
		double bw = Math.max(40, w * .3), top = DesignKit.largest(n.rows);
		for (int i = 0; i < n.rows.length; i++) {
			double by = y + 33 + i * 19, v = (Double) n.rows[i][1];
			g.setFont(DesignKit.font(n.seen == i ? Font.BOLD : Font.PLAIN, 12f));
			g.setColor(n.seen >= 0 && n.seen != i ? DesignKit.p.mutedText() : DesignKit.p.text());
			g.drawString((String) n.rows[i][0], (float) x + 12, (float) by + 14);
			String q = DesignKit.percent(v);
			g.drawString(q, (float) (x + w - bw - 22 - g.getFontMetrics().stringWidth(q)), (float) by + 14);
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, bw, 6, 6, 6));
			if (v > .0005) {
				g.setColor(n.seen >= 0 ? ev : DesignKit.bar(v == top));
				g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, Math.max(3, bw * v), 6, 6, 6));
			}
		}
	}

	/** Each state now, with a line where it was before: rows are {state, before, now}. */
	static JComponent change(Object[]... rows) {
		JComponent c = MebnLearningMockups.draw(250, rows.length * 32, g -> {
			double w = 262, top = 0;
			for (Object[] r : rows) {
				top = Math.max(top, (Double) r[2]);
			}
			for (int i = 0; i < rows.length; i++) {
				double y = i * 32, b = (Double) rows[i][1], v = (Double) rows[i][2];
				g.setFont(DesignKit.font(v == top ? Font.BOLD : Font.PLAIN, 13f));
				g.setColor(DesignKit.p.text());
				g.drawString((String) rows[i][0], 0f, (float) y + 12);
				String s = DesignKit.percent(v);
				g.drawString(s, (float) (w - g.getFontMetrics().stringWidth(s)), (float) y + 12);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(0, y + 18, w, 7, 7, 7));
				g.setColor(DesignKit.bar(v == top));
				g.fill(new RoundRectangle2D.Double(0, y + 18, w * v, 7, 7, 7));
				g.setColor(DesignKit.p.text());
				g.fill(new Rectangle2D.Double(Math.max(0, w * b - 1), y + 15, 2, 13));
			}
		});
		return DesignKit.wide(c);
	}

	/** A canvas with a line of words above it and a legend below it. */
	static JComponent board(JComponent canvas, JComponent above, JComponent below) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.setBorder(BorderFactory.createLineBorder(DesignKit.p.nodeBorder()));
		x.add(canvas);
		if (above != null) {
			x.add(strip(above, 0, 1), BorderLayout.NORTH);
		}
		if (below != null) {
			x.add(strip(below, 1, 0), BorderLayout.SOUTH);
		}
		return x;
	}

	static JComponent strip(JComponent c, int top, int bottom) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(c);
		return DesignKit.pad(DesignKit.edge(x, top, 0, bottom, 0), 7, 12, 7, 12);
	}

	/** The picture of an arc for a legend. */
	static JComponent arcKey(Look look, String word) {
		JLabel l = DesignKit.caption(word);
		l.setIcon(DesignKit.icon(30, 12, g -> DesignKit.arrow(g, 1, 6, 28, 6, look == Look.ADDED ? DesignKit.p.accent() : DesignKit.p.arc(),
				look == Look.DASHED ? new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] { 5f, 4f }, 0f) : new BasicStroke(look == Look.ADDED ? 2.2f : 1.5f))));
		l.setIconTextGap(6);
		return l;
	}
}
