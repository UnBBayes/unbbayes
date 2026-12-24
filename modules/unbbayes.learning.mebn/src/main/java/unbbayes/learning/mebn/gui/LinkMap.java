package unbbayes.learning.mebn.gui;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JPanel;

import unbbayes.draw.CanvasPalette;

/**
 * The picture of the user's tables and the links between them (#3019). Tables that others point at are on the left, and each link goes left from a key
 * to the table it names; one that passes a column of tables gets a place of its own there, so that no arrow runs through a table. The list beside it
 * says the same to a screen reader and the keyboard. The layout only depends on the tables and their order.
 */
final class LinkMap extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What happens when the user clicks a table. */
	interface Picked {
		void table(String name);
	}

	static final int HEIGHT = 36, DOWN = 26, ACROSS = 50, MIN = 84, MAX = 150, EDGE = 4;

	/** A link between two tables, and whether it is used. */
	private static final class Arrow {
		final String from, to;
		boolean used;
		/** The places it passes, from the table it starts at. */
		final List<Point2D> by = new ArrayList<Point2D>();

		Arrow(String from, String to) {
			this.from = from;
			this.to = to;
		}
	}

	private final Map<String, Rectangle2D> places = new LinkedHashMap<String, Rectangle2D>();
	private final Map<String, Arrow> arrows = new LinkedHashMap<String, Arrow>();
	private String selected;

	LinkMap(List<String> tables, final Picked picked) {
		super(null);
		setOpaque(false);
		for (String t : tables) {
			places.put(t, null);
		}
		setFont(Ui.font(Font.BOLD, Ui.SMALL));
		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				String table = at(e.getPoint());
				if (table != null) {
					picked.table(table);
				}
			}
		});
	}

	/** Two links between the same two tables are one arrow. A link of a table to itself isn't drawn. */
	void add(String from, String to, boolean used) {
		if (from.equals(to) || !places.containsKey(from) || !places.containsKey(to)) {
			return;
		}
		Arrow a = arrows.get(from + '\n' + to);
		if (a == null) {
			a = new Arrow(from, to);
			arrows.put(from + '\n' + to, a);
		}
		a.used |= used;
	}

	void select(String table) {
		selected = table;
		repaint();
	}

	/** @return the table drawn at a point, or null */
	String at(Point p) {
		for (Map.Entry<String, Rectangle2D> e : places.entrySet()) {
			if (e.getValue() != null && e.getValue().contains(p)) {
				return e.getKey();
			}
		}
		return null;
	}

	Rectangle2D placeOf(String table) {
		return places.get(table);
	}

	/** @return the places that the arrow between two tables passes, or null when there is none */
	List<Point2D> pathOf(String from, String to) {
		Arrow a = arrows.get(from + '\n' + to);
		return a == null ? null : a.by;
	}

	/** Gives every table its place. Called once, when all the links are in. */
	void layOut() {
		Map<String, Integer> column = new HashMap<String, Integer>();
		for (String t : places.keySet()) {
			columnOf(t, column, new LinkedHashSet<String>());
		}
		List<List<String>> columns = new ArrayList<List<String>>();
		for (String t : places.keySet()) {
			while (columns.size() <= column.get(t)) {
				columns.add(new ArrayList<String>());
			}
			columns.get(column.get(t)).add(t);
		}
		// what is beside each table or place: the ones that an arrow joins it to
		Map<String, Set<String>> beside = new HashMap<String, Set<String>>();
		Map<Arrow, List<String>> passes = new LinkedHashMap<Arrow, List<String>>();
		for (Arrow a : arrows.values()) {
			List<String> way = new ArrayList<String>();
			way.add(a.from);
			int from = column.get(a.from), to = column.get(a.to), step = from > to ? -1 : 1;
			for (int c = from + step; from != to && c != to; c += step) {
				String place = "\n" + a.from + "\n" + a.to + "\n" + c; // no table is called that
				columns.get(c).add(place);
				way.add(place);
			}
			way.add(a.to);
			passes.put(a, way);
			for (int i = 1; i < way.size(); i++) {
				join(beside, way.get(i - 1), way.get(i));
				join(beside, way.get(i), way.get(i - 1));
			}
		}
		for (int sweep = 0; sweep < 6; sweep++) {
			for (int i = 1; i < columns.size(); i++) {
				int c = sweep % 2 == 0 ? i : columns.size() - 1 - i;
				sort(columns.get(c), columns.get(sweep % 2 == 0 ? c - 1 : c + 1), beside);
			}
		}
		int most = 0, width = MIN;
		for (List<String> c : columns) {
			most = Math.max(most, c.size());
		}
		for (String t : places.keySet()) {
			width = Math.max(width, Math.min(MAX, getFontMetrics(getFont()).stringWidth(t) + 14));
		}
		Map<String, Point2D> middle = new HashMap<String, Point2D>();
		for (int c = 0; c < columns.size(); c++) {
			double y = EDGE + (most - columns.get(c).size()) * (HEIGHT + DOWN) / 2.0;
			for (String s : columns.get(c)) {
				Rectangle2D r = new Rectangle2D.Double(EDGE + c * (width + ACROSS), y, width, HEIGHT);
				middle.put(s, new Point2D.Double(r.getCenterX(), r.getCenterY()));
				if (places.containsKey(s)) {
					places.put(s, r);
				}
				y += HEIGHT + DOWN;
			}
		}
		for (Map.Entry<Arrow, List<String>> e : passes.entrySet()) {
			for (String s : e.getValue()) {
				e.getKey().by.add(middle.get(s));
			}
		}
		setPreferredSize(new Dimension(2 * EDGE + columns.size() * (width + ACROSS) - (columns.isEmpty() ? 0 : ACROSS), 2 * EDGE + most * (HEIGHT + DOWN) - (most > 0 ? DOWN : 0)));
	}

	/** One further to the right than every table it points at. Tables that point at each other in a ring count from where the ring was entered. */
	private int columnOf(String table, Map<String, Integer> column, Set<String> above) {
		if (column.containsKey(table)) {
			return column.get(table);
		}
		above.add(table);
		int most = 0;
		for (Arrow a : arrows.values()) {
			if (a.from.equals(table) && !above.contains(a.to)) {
				most = Math.max(most, columnOf(a.to, column, above) + 1);
			}
		}
		above.remove(table);
		column.put(table, most);
		return most;
	}

	private static void join(Map<String, Set<String>> beside, String a, String b) {
		if (!beside.containsKey(a)) {
			beside.put(a, new LinkedHashSet<String>());
		}
		beside.get(a).add(b);
	}

	private static void sort(List<String> column, List<String> next, Map<String, Set<String>> beside) {
		final Map<String, Double> mean = new HashMap<String, Double>();
		for (int i = 0; i < column.size(); i++) {
			double sum = 0;
			int n = 0;
			for (String s : beside.containsKey(column.get(i)) ? beside.get(column.get(i)) : Collections.<String>emptySet()) {
				int at = next.indexOf(s);
				if (at >= 0) {
					sum += (at + .5) / next.size();
					n++;
				}
			}
			mean.put(column.get(i), n == 0 ? (i + .5) / column.size() : sum / n);
		}
		Collections.sort(column, new Comparator<String>() {
			public int compare(String a, String b) {
				return Double.compare(mean.get(a), mean.get(b));
			}
		});
	}

	@Override
	protected void paintComponent(Graphics g0) {
		Graphics2D g = Ui.smooth(g0);
		CanvasPalette p = Ui.palette();
		for (Arrow a : arrows.values()) {
			draw(g, a);
		}
		g.setFont(getFont());
		for (Map.Entry<String, Rectangle2D> e : places.entrySet()) {
			boolean open = e.getKey().equals(selected);
			Rectangle2D r = e.getValue();
			g.setColor(open ? p.selectionFill() : p.canvas());
			g.fill(r);
			g.setColor(open ? p.accent() : p.mutedText());
			g.setStroke(Ui.line(open ? 2.2f : 1f));
			g.draw(r);
			g.setColor(p.text());
			String name = fit(e.getKey(), g, r.getWidth() - 12);
			g.drawString(name, (float) (r.getCenterX() - g.getFontMetrics().stringWidth(name) / 2.0), (float) r.getCenterY() + 4);
		}
		g.dispose();
	}

	private void draw(Graphics2D g, Arrow a) {
		Rectangle2D from = places.get(a.from), to = places.get(a.to);
		List<Point2D> by = a.by;
		Point2D end = by.get(by.size() - 1), before = by.get(by.size() - 2), second = by.get(1);
		Point2D start = side(from, second), tip = side(to, before);
		g.setColor(Ui.palette().mutedText());
		java.awt.Stroke line = a.used ? Ui.line(1.5f) : new java.awt.BasicStroke(1.5f, java.awt.BasicStroke.CAP_BUTT, java.awt.BasicStroke.JOIN_ROUND, 1, new float[] { 5, 4 }, 0);
		if (by.size() == 2) {
			Ui.arrow(g, start.getX(), start.getY(), tip.getX(), tip.getY(), Ui.palette().mutedText(), line);
			return;
		}
		g.setStroke(line);
		Path2D way = new Path2D.Double();
		way.moveTo(start.getX(), start.getY());
		double half = from.getWidth() / 2;
		Point2D at = start;
		for (int i = 1; i < by.size() - 1; i++) { // straight through the free place, bent on the way to it
			Point2D m = by.get(i);
			double in = m.getX() + (m.getX() < at.getX() ? half : -half), out = m.getX() - (m.getX() < at.getX() ? half : -half), bend = (at.getX() + in) / 2;
			way.curveTo(bend, at.getY(), bend, m.getY(), in, m.getY());
			way.lineTo(out, m.getY());
			at = new Point2D.Double(out, m.getY());
		}
		double near = tip.getX() + (tip.getX() < at.getX() ? 14 : -14), bend = (at.getX() + near) / 2; // the last bit is straight, for the arrow's head
		way.curveTo(bend, at.getY(), bend, tip.getY(), near, tip.getY());
		g.draw(way);
		Ui.arrow(g, near, tip.getY(), tip.getX(), tip.getY(), Ui.palette().mutedText(), line);
	}

	/** Where an arrow touches a table: the middle of the side that looks at the other end, or, in the same column, its top or bottom. */
	private static Point2D side(Rectangle2D r, Point2D other) {
		if (Math.abs(other.getX() - r.getCenterX()) < 1) {
			return new Point2D.Double(r.getCenterX(), other.getY() < r.getCenterY() ? r.getMinY() : r.getMaxY());
		}
		return new Point2D.Double(other.getX() < r.getCenterX() ? r.getMinX() : r.getMaxX(), r.getCenterY());
	}

	private static String fit(String s, Graphics2D g, double width) {
		String t = s;
		for (int n = s.length(); n > 1 && g.getFontMetrics().stringWidth(t) > width; n--) {
			t = s.substring(0, n - 1) + "\u2026";
		}
		return t;
	}
}
