package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;

/**
 * The learned model as a picture (#3022): the columns grouped by table, and an arc from each parent to its child, in the colours of Core's canvas. It only
 * shows; {@link ReviewPage} has the same arcs in a list, for the keyboard and a screen reader.
 * <p>
 * The tables are in layers from left to right. An arc runs only in the channels between two layers, or through a free lane when it passes a layer. So it
 * can't cross the title of a group or a column that isn't its own, whatever the model is. In a check of the learner, an arc between two neighbours in a table
 * goes straight from one to the other, and one from a column to itself is a loop below it, so that they leave the channel to the others. The layout depends only on the columns, their order and the arcs.
 */
class ModelPicture extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What happens when the user clicks an arc. */
	interface Picked {
		void arc(int number);
	}

	/** What happens when the user clicks a column. */
	interface CardPicked {
		void card(String column);
	}

	/** How an arc is drawn. The first two are those of a run on own data, the others what became of an arc in a check of the learner. */
	enum Look {
		PLAIN, DASHED, OTHER_PATH, MISSED, ADDED, NOT_LEARNABLE;

		Color color() {
			CanvasPalette p = Ui.palette();
			return this == MISSED ? p.warning() : this == ADDED ? p.accent() : this == OTHER_PATH || this == NOT_LEARNABLE ? p.mutedText() : p.arc();
		}

		/** @return whether it says how an arc differs from the original */
		boolean ofCheck() {
			return ordinal() > DASHED.ordinal();
		}

		BasicStroke stroke(boolean chosen) {
			float width = chosen ? 2.8f : this == ADDED ? 3f : 1.7f;
			float[] parts = this == DASHED || this == MISSED ? new float[] { 7, 5 } : this == NOT_LEARNABLE ? new float[] { 2, 4 } : null;
			return parts == null ? new BasicStroke(width) : new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, parts, 0);
		}
	}

	/** An arc to draw. */
	static final class Arc {
		final String parent, child, label;
		final Look look;
		private final Path2D way = new Path2D.Double();
		/** The middle of the last channel it goes through: where its sign goes, if there is room. */
		private double signAt;
		private Rectangle2D sign;
		/** Whether it stays in its table: straight down or up to the next column, or a loop below its own. */
		private boolean within;

		Arc(String parent, String child, String label, boolean dashed) {
			this(parent, child, label, dashed ? Look.DASHED : Look.PLAIN);
		}

		/** @param parent and child: {@code Table.Column}; @param label its sign, or an empty text for an arc without one */
		Arc(String parent, String child, String label, Look look) {
			this.parent = parent;
			this.child = child;
			this.label = label;
			this.look = look;
		}
	}

	/** A table's columns, or a free lane for the arcs of one column that pass this layer. */
	private static final class Group {
		final String table;
		final int layer;
		/** The height of a column's card. */
		final int card;
		final List<String> columns = new ArrayList<String>();
		final Set<Group> beside = new LinkedHashSet<Group>();
		final Rectangle2D box = new Rectangle2D.Double();
		/** The columns with a loop below them, and those with a straight arc to or from the next one; and the room that these need. */
		final Set<String> loops = new LinkedHashSet<String>();
		final Map<String, Integer> straight = new HashMap<String, Integer>();

		Group(String table, int layer, int card) {
			this.card = card;
			this.table = table;
			this.layer = layer;
		}

		double height() {
			return table == null ? LANE : TITLE + down(columns.size() - 1) + card + (loops.contains(columns.get(columns.size() - 1)) ? LOOP - 6 : 0) + PAD;
		}

		/** @return how far a column is below the first one */
		double down(int column) {
			double y = 0;
			for (String above : columns.subList(0, column)) {
				y += card + Math.max(straight.containsKey(above) ? straight.get(above) : BETWEEN, loops.contains(above) ? LOOP : 0);
			}
			return y;
		}
	}

	private static final int EDGE = 12, PAD = 10, TITLE = 30, CARD = 36, CARD_OF_TWO = 44, BETWEEN = 14, DOWN = 22, LANE = 20, MIN = 84, MAX = 168, SIGN = 20, APART = 4, LOOP = 40;

	private final Map<String, Group> groups = new LinkedHashMap<String, Group>();
	private final Map<String, Rectangle2D> cards = new LinkedHashMap<String, Rectangle2D>();
	private final Map<String, Rectangle2D> titles = new LinkedHashMap<String, Rectangle2D>();
	private final List<Arc> arcs;
	/** The second line of some cards, by their column. */
	private final Map<String, String> lines;
	/** The height of every card: more when one has a second line. */
	private final int card;
	private final List<List<Group>> layers = new ArrayList<List<Group>>();
	private Dimension size = new Dimension();
	/** Whether these are the arcs of a check: their signs have one letter, and lines of several kinds run side by side. */
	private boolean check;
	private int selected = -1;
	/** The column with the outline, or null. */
	private String chosenCard;
	private transient CardPicked cardPicked;

	/** @param columns the learned columns as {@code Table.Column}, in their order */
	ModelPicture(List<String> columns, List<Arc> arcs, final Picked picked) {
		this(columns, Collections.<String, String>emptyMap(), arcs, picked);
	}

	/** @param lines a second line for the cards of some columns */
	ModelPicture(List<String> columns, Map<String, String> lines, List<Arc> arcs, final Picked picked) {
		super(null);
		this.lines = lines;
		card = lines.isEmpty() ? CARD : CARD_OF_TWO;
		this.arcs = arcs;
		setOpaque(true);
		setBackground(Ui.palette().canvas());
		setFont(Ui.font(Font.BOLD, Ui.SMALL));
		layOut(columns);
		setPreferredSize(size);
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				String card = cardPicked == null ? null : cardAt(e.getPoint());
				if (card != null) {
					cardPicked.card(card);
					return;
				}
				int arc = arcAt(e.getPoint());
				if (arc >= 0) {
					picked.arc(arc);
				}
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				setCursor(java.awt.Cursor.getPredefinedCursor(cardPicked != null && cardAt(e.getPoint()) != null || arcAt(e.getPoint()) >= 0 ? java.awt.Cursor.HAND_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
		setToolTipText("");
	}

	/** Lets the user click a column, too. */
	void onCard(CardPicked picked) {
		cardPicked = picked;
	}

	void selectCard(String column) {
		chosenCard = column;
		repaint();
		Rectangle2D r = cards.get(column);
		Point2D by = moved();
		scrollRectToVisible(new java.awt.Rectangle((int) (r.getX() + by.getX()) - 30, (int) (r.getY() + by.getY()) - 30, (int) r.getWidth() + 60, (int) r.getHeight() + 60));
	}

	void select(int arc) {
		selected = arc;
		repaint();
		if (arc >= 0) {
			Rectangle2D s = arcs.get(arc).sign;
			Point2D by = moved();
			scrollRectToVisible(new java.awt.Rectangle((int) (s.getX() + by.getX()) - 30, (int) (s.getY() + by.getY()) - 30, (int) s.getWidth() + 60, (int) s.getHeight() + 60));
		}
	}

	// ---- what is where

	Shape wayOf(int arc) {
		return arcs.get(arc).way;
	}

	Rectangle2D signOf(int arc) {
		return arcs.get(arc).sign;
	}

	Map<String, Rectangle2D> cards() {
		return Collections.unmodifiableMap(cards);
	}

	Map<String, Rectangle2D> titles() {
		return Collections.unmodifiableMap(titles);
	}

	/** The picture is in the middle when there is more room than it needs. */
	private Point2D moved() {
		return new Point2D.Double(Math.max(0, (getWidth() - size.width) / 2), Math.max(0, (getHeight() - size.height) / 2));
	}

	/** @return the arc whose sign or line is at a point of this component, or -1 */
	int arcAt(Point p) {
		double x = p.x - moved().getX(), y = p.y - moved().getY();
		for (int i = 0; i < arcs.size(); i++) {
			if (arcs.get(i).sign.contains(x, y)) {
				return i;
			}
		}
		int near = -1;
		double least = 6;
		for (int i = 0; i < arcs.size(); i++) {
			for (Line2D piece : pieces(arcs.get(i).way)) {
				double away = piece.ptSegDist(x, y);
				if (away < least) {
					least = away;
					near = i;
				}
			}
		}
		return near;
	}

	/** @return a curve as straight pieces */
	static List<Line2D> pieces(Shape way) {
		List<Line2D> all = new ArrayList<Line2D>();
		double[] at = new double[6];
		double x = 0, y = 0;
		for (PathIterator i = way.getPathIterator(null, .3); !i.isDone(); i.next()) {
			if (i.currentSegment(at) != PathIterator.SEG_MOVETO) {
				all.add(new Line2D.Double(x, y, at[0], at[1]));
			}
			x = at[0];
			y = at[1];
		}
		return all;
	}

	private String cardAt(Point p) {
		Point2D by = moved();
		for (Map.Entry<String, Rectangle2D> c : cards.entrySet()) {
			if (c.getValue().contains(p.x - by.getX(), p.y - by.getY())) {
				return c.getKey();
			}
		}
		return null;
	}

	@Override
	public String getToolTipText(MouseEvent e) {
		String card = cardAt(e.getPoint());
		return card == null ? null : Ui.escaped(lines.containsKey(card) ? card + ", " + lines.get(card) : card);
	}

	// ---- layout

	private void layOut(List<String> columns) {
		int widest = 0;
		for (Arc a : arcs) {
			widest = Math.max(widest, a.label.length());
		}
		check = widest < 2;
		layers(columns);
		if (check) {
			keepWithin();
		}
		List<List<Group>> ways = lanes();
		sort();
		double[] channel = new double[layers.size()], signs = new double[layers.size()];
		for (Arc a : arcs) {
			int from = groupOf(a.parent).layer, to = groupOf(a.child).layer;
			for (int c = Math.min(from, to); !a.within && (c < Math.max(from, to) || c == from && from == to); c++) {
				channel[c]++;
			}
			if (!check && from != to) { // where draw() puts its sign: beside the child
				int c = from < to ? to - 1 : to;
				signs[c] = Math.max(signs[c], signWidth(a) + 2 * 14); // the line and the arrow are seen on both sides of it
			}
		}
		int least = check ? 32 : 74, each = check ? 4 : 6; // a sign of one letter needs less room
		double x = EDGE, high = 0;
		for (List<Group> layer : layers) {
			high = Math.max(high, heightOf(layer));
		}
		for (int i = 0; i < layers.size(); i++) {
			double y = EDGE + (high - heightOf(layers.get(i))) / 2, width = widthOf(layers.get(i));
			for (Group g : layers.get(i)) {
				g.box.setRect(x, y, width + 2 * PAD, g.height());
				y += g.height() + DOWN;
				if (g.table == null) {
					continue;
				}
				titles.put(g.table, new Rectangle2D.Double(x + PAD, g.box.getY() + 7, Math.min(width, getFontMetrics(getFont()).stringWidth(g.table) + 1), 17));
				for (int c = 0; c < g.columns.size(); c++) {
					cards.put(g.columns.get(c), new Rectangle2D.Double(x + PAD, g.box.getY() + TITLE + g.down(c), width, card));
				}
			}
			boolean last = i == layers.size() - 1;
			channel[i] = channel[i] == 0 ? last ? 0 : 50 : Math.max(signs[i], least + each * Math.min(channel[i], 18));
			x += width + 2 * PAD + channel[i];
		}
		size = new Dimension((int) Math.ceil(x) + EDGE, (int) Math.ceil(high) + 2 * EDGE);
		draw(ways, channel);
		placeSigns();
	}

	private double signWidth(Arc a) {
		return a.label.isEmpty() ? 0 : getFontMetrics(getFont()).stringWidth(a.label) + 14;
	}

	/** As wide as the longest name needs, but no wider than {@link #MAX}: then the name is cut, and its tooltip has it all. */
	private double widthOf(List<Group> layer) {
		double width = MIN;
		for (Group g : layer) {
			width = Math.max(width, g.table == null ? 0 : getFontMetrics(getFont()).stringWidth(g.table) + 1);
			for (String c : g.columns) {
				width = Math.max(width, getFontMetrics(getFont()).stringWidth(alone(c)) + 20);
				width = Math.max(width, lines.containsKey(c) ? getFontMetrics(secondFont()).stringWidth(lines.get(c)) + 20 : 0);
			}
		}
		return Math.min(MAX, width);
	}

	private static Font secondFont() {
		return Ui.font(Font.PLAIN, Ui.CAPTION);
	}

	/** Each table is one layer to the right of every earlier table that an arc joins it to. */
	private void layers(List<String> columns) {
		List<String> tables = new ArrayList<String>();
		for (String c : columns) {
			if (!tables.contains(HeldOutResults.tableOf(c))) {
				tables.add(HeldOutResults.tableOf(c));
			}
		}
		for (String t : tables) {
			int layer = 0;
			for (Arc a : arcs) {
				String parent = HeldOutResults.tableOf(a.parent), child = HeldOutResults.tableOf(a.child);
				String other = parent.equals(t) ? child : child.equals(t) ? parent : t;
				if (groups.containsKey(other)) {
					layer = Math.max(layer, groups.get(other).layer + 1);
				}
			}
			Group g = new Group(t, layer, card);
			groups.put(t, g);
			while (layers.size() <= layer) {
				layers.add(new ArrayList<Group>());
			}
			layers.get(layer).add(g);
		}
		for (String c : columns) {
			groupOf(c).columns.add(c);
		}
	}

	/** Finds the arcs that stay in their table. A second one at the same place goes through the channel. */
	private void keepWithin() {
		for (Arc a : arcs) {
			Group g = groupOf(a.parent);
			int parent = g.columns.indexOf(a.parent), child = g.columns.indexOf(a.child);
			if (parent == child) {
				a.within = g.loops.add(a.parent);
			} else if (child >= 0 && Math.abs(parent - child) == 1) {
				String upper = g.columns.get(Math.min(parent, child));
				a.within = !g.straight.containsKey(upper);
				if (a.within) {
					g.straight.put(upper, a.label.isEmpty() ? 30 : SIGN + 2 * 14); // its line is seen above and below the sign, and all of the arrow
				}
			}
		}
	}

	private Group groupOf(String column) {
		return groups.get(HeldOutResults.tableOf(column));
	}

	/** @return for each arc the groups it goes from, through and to. The arcs of one column share a lane, unless a check has different results for them */
	private List<List<Group>> lanes() {
		Map<String, Group> lanes = new HashMap<String, Group>();
		List<List<Group>> ways = new ArrayList<List<Group>>();
		for (Arc a : arcs) {
			Group from = groupOf(a.parent), to = groupOf(a.child);
			List<Group> way = new ArrayList<Group>();
			way.add(from);
			int step = from.layer < to.layer ? 1 : -1;
			for (int layer = from.layer + step; from != to && layer != to.layer; layer += step) {
				String key = layer + " " + (a.look.ofCheck() ? a.look : "") + " " + a.parent;
				if (!lanes.containsKey(key)) {
					lanes.put(key, new Group(null, layer, card));
					layers.get(layer).add(lanes.get(key));
				}
				way.add(lanes.get(key));
			}
			way.add(to);
			for (int i = 1; i < way.size() && from != to; i++) {
				way.get(i - 1).beside.add(way.get(i));
				way.get(i).beside.add(way.get(i - 1));
			}
			ways.add(way);
		}
		return ways;
	}

	private static double heightOf(List<Group> layer) {
		double sum = -DOWN;
		for (Group g : layer) {
			sum += g.height() + DOWN;
		}
		return sum;
	}

	/** Puts each group near the ones that arcs join it to, a few times from left to right and back. */
	private void sort() {
		for (int sweep = 0; sweep < 8; sweep++) {
			for (int i = 1; i < layers.size(); i++) {
				int layer = sweep % 2 == 0 ? i : layers.size() - 1 - i;
				final Map<Group, Double> middle = middles(layers.get(sweep % 2 == 0 ? layer - 1 : layer + 1));
				final Map<Group, Double> own = middles(layers.get(layer)), wanted = new HashMap<Group, Double>();
				for (Group g : layers.get(layer)) {
					double sum = 0;
					int n = 0;
					for (Group other : g.beside) {
						if (middle.containsKey(other)) {
							sum += middle.get(other);
							n++;
						}
					}
					wanted.put(g, n == 0 ? own.get(g) : Double.valueOf(sum / n));
				}
				Collections.sort(layers.get(layer), new Comparator<Group>() {
					public int compare(Group a, Group b) {
						return Double.compare(wanted.get(a), wanted.get(b));
					}
				});
			}
		}
	}

	private static Map<Group, Double> middles(List<Group> layer) {
		Map<Group, Double> middles = new HashMap<Group, Double>();
		double y = -heightOf(layer) / 2;
		for (Group g : layer) {
			middles.put(g, y + g.height() / 2);
			y += g.height() + DOWN;
		}
		return middles;
	}

	// ---- the arcs

	/** One end of an arc at the left or right side of a card. */
	private static final class End {
		final int arc;
		final boolean start;
		/** The height of what is at the other side of the channel. */
		final double towards;

		End(int arc, boolean start, double towards) {
			this.arc = arc;
			this.start = start;
			this.towards = towards;
		}
	}

	private void draw(List<List<Group>> ways, double[] channel) {
		Map<String, List<End>> sides = new LinkedHashMap<String, List<End>>();
		for (int i = 0; i < arcs.size(); i++) {
			Arc a = arcs.get(i);
			List<Group> way = ways.get(i);
			int n = way.size();
			boolean right = way.get(0).layer <= way.get(n - 1).layer; // also within one table
			boolean own = way.get(0) == way.get(n - 1);
			if (a.within) {
				continue;
			}
			end(sides, a.parent, right, new End(i, true, n > 2 ? way.get(1).box.getCenterY() : cards.get(a.child).getCenterY()));
			end(sides, a.child, own || !right, new End(i, false, n > 2 ? way.get(n - 2).box.getCenterY() : cards.get(a.parent).getCenterY()));
		}
		double[] from = new double[arcs.size()], to = new double[arcs.size()];
		for (Map.Entry<String, List<End>> side : sides.entrySet()) {
			List<End> ends = side.getValue();
			Collections.sort(ends, new Comparator<End>() {
				public int compare(End a, End b) {
					return Double.compare(a.towards, b.towards);
				}
			});
			Rectangle2D card = cards.get(side.getKey().substring(1));
			for (int k = 0; k < ends.size(); k++) {
				(ends.get(k).start ? from : to)[ends.get(k).arc] = card.getY() + card.getHeight() * (k + 1) / (ends.size() + 1);
			}
		}
		for (int i = 0; i < arcs.size(); i++) {
			Arc a = arcs.get(i);
			List<Group> way = ways.get(i);
			Rectangle2D parent = cards.get(a.parent), child = cards.get(a.child);
			boolean own = way.get(0) == way.get(way.size() - 1), right = way.get(0).layer <= way.get(way.size() - 1).layer;
			if (a.within && parent == child) {
				double x = parent.getX() + parent.getWidth() * 3 / 4, y = parent.getMaxY();
				a.way.moveTo(x - 17, y);
				a.way.curveTo(x - 17, y + 30, x + 17, y + 30, x + 17, y);
				continue;
			}
			if (a.within) {
				boolean down = parent.getY() < child.getY();
				double x = parent.getX() + parent.getWidth() / (way.get(0).loops.contains(down ? a.parent : a.child) ? 4 : 2); // beside a loop
				a.way.moveTo(x, down ? parent.getMaxY() : parent.getY());
				a.way.lineTo(x, down ? child.getY() : child.getMaxY());
				continue;
			}
			double x = right ? parent.getMaxX() : parent.getX(), y = from[i];
			a.way.moveTo(x, y);
			if (own) { // out into the channel and back
				double out = Math.min(channel[way.get(0).layer] - 4, 40 + .42 * Math.abs(to[i] - y));
				a.way.curveTo(x + out, y, x + out, to[i], x, to[i]);
				a.signAt = x + out;
				continue;
			}
			for (Group g : way.subList(1, way.size())) {
				boolean last = g.table != null;
				Rectangle2D place = last ? child : g.box;
				double in = right ? place.getX() : place.getMaxX(), next = last ? to[i] : place.getCenterY(), bend = (x + in) / 2;
				a.way.curveTo(bend, y, bend, next, in, next);
				a.signAt = bend;
				x = in;
				y = next;
				if (!last) {
					x = right ? place.getMaxX() : place.getX();
					a.way.lineTo(x, y);
				}
			}
		}
	}

	private static void end(Map<String, List<End>> sides, String column, boolean right, End end) {
		String key = (right ? ">" : "<") + column;
		if (!sides.containsKey(key)) {
			sides.put(key, new ArrayList<End>());
		}
		sides.get(key).add(end);
	}

	/** Puts each arc's sign on its line, in a channel, where it covers no other sign, card or title, and in a check no other arc's line; when there is no such place, where it covers least. */
	private void placeSigns() {
		List<Rectangle2D> taken = new ArrayList<Rectangle2D>(cards.values());
		taken.addAll(titles.values());
		Map<Arc, List<Line2D>> lines = new LinkedHashMap<Arc, List<Line2D>>();
		for (Arc a : arcs) {
			lines.put(a, check ? pieces(a.way) : Collections.<Line2D>emptyList());
		}
		for (Arc a : arcs) {
			final Arc arc = a;
			List<Line2D> pieces = pieces(a.way);
			double whole = 0;
			for (Line2D p : pieces) {
				whole += length(p);
			}
			boolean none = a.label.isEmpty();
			double wide = signWidth(a), high = none ? 0 : SIGN, least = Double.MAX_VALUE;
			List<Point2D> places = new ArrayList<Point2D>();
			for (int k = 2; k <= 98; k++) {
				places.add(at(pieces, whole * (a.within ? 50 : k) / 100));
			}
			Collections.sort(places, new Comparator<Point2D>() {
				public int compare(Point2D p, Point2D q) {
					return Double.compare(Math.abs(p.getX() - arc.signAt), Math.abs(q.getX() - arc.signAt));
				}
			});
			for (Point2D p : places) {
				if (least == 0) {
					break;
				}
				Rectangle2D r = new Rectangle2D.Double(p.getX() - wide / 2, p.getY() - high / 2, wide, high);
				double covers = 0;
				for (Rectangle2D t : taken) {
					Rectangle2D both = r.createIntersection(t);
					covers += both.isEmpty() ? 0 : both.getWidth() * both.getHeight();
				}
				covers *= 1000; // a line that is covered is better than a name
				for (Map.Entry<Arc, List<Line2D>> other : lines.entrySet()) {
					covers += none || other.getKey() == a ? 0 : inside(other.getValue(), r);
				}
				if (covers < least) {
					least = covers;
					a.sign = r;
				}
			}
			if (!none) {
				double apart = check ? APART : 0;
				taken.add(new Rectangle2D.Double(a.sign.getX() - apart, a.sign.getY() - apart, wide + 2 * apart, high + 2 * apart));
			}
		}
	}

	/** @return about how much of a line is under a sign, or so near that it seems to end there */
	private static double inside(List<Line2D> line, Rectangle2D sign) {
		Rectangle2D near = new Rectangle2D.Double(sign.getX() - 1.5, sign.getY() - 1.5, sign.getWidth() + 3, sign.getHeight() + 3);
		double sum = 0;
		for (Line2D p : line) {
			int parts = (int) Math.ceil(length(p));
			for (int k = 0; k < parts; k++) {
				double at = (k + .5) / parts;
				sum += near.contains(p.getX1() + (p.getX2() - p.getX1()) * at, p.getY1() + (p.getY2() - p.getY1()) * at) ? 1 : 0;
			}
		}
		return sum;
	}

	private static double length(Line2D p) {
		return p.getP1().distance(p.getP2());
	}

	private static Point2D at(List<Line2D> pieces, double along) {
		double left = along;
		for (Line2D p : pieces) {
			double here = length(p);
			if (left <= here && here > 0) {
				double k = left / here;
				return new Point2D.Double(p.getX1() + (p.getX2() - p.getX1()) * k, p.getY1() + (p.getY2() - p.getY1()) * k);
			}
			left -= here;
		}
		return pieces.get(pieces.size() - 1).getP2();
	}

	private static String alone(String column) {
		return column.substring(column.indexOf('.') + 1);
	}

	// ---- painting

	@Override
	protected void paintComponent(Graphics g0) {
		super.paintComponent(g0);
		Graphics2D g = Ui.smooth(g0);
		CanvasPalette p = Ui.palette();
		g.setColor(p.grid());
		java.awt.Rectangle seen = g.getClipBounds() == null ? new java.awt.Rectangle(getSize()) : g.getClipBounds();
		for (int x = seen.x / 24 * 24; x < seen.x + seen.width; x += 24) {
			for (int y = seen.y / 24 * 24; y < seen.y + seen.height; y += 24) {
				g.fillRect(x, y, 1, 1);
			}
		}
		g.translate(moved().getX(), moved().getY());
		for (Group group : groups.values()) {
			RoundRectangle2D box = new RoundRectangle2D.Double(group.box.getX(), group.box.getY(), group.box.getWidth(), group.box.getHeight(), 16, 16);
			g.setColor(new java.awt.Color(p.nodeFill().getRed(), p.nodeFill().getGreen(), p.nodeFill().getBlue(), 170));
			g.fill(box);
			g.setColor(p.nodeBorder());
			g.setStroke(new BasicStroke(1f));
			g.draw(box);
		}
		g.setFont(getFont());
		for (Map.Entry<String, Rectangle2D> t : titles.entrySet()) {
			g.setColor(p.mutedText());
			g.drawString(fit(t.getKey(), g.getFontMetrics(), titleRoom(t.getKey())), (float) t.getValue().getX(), (float) t.getValue().getY() + 13);
		}
		for (int i = 0; i < arcs.size(); i++) {
			if (i != selected) {
				line(g, arcs.get(i), false);
			}
		}
		if (selected >= 0) {
			line(g, arcs.get(selected), true);
		}
		for (Map.Entry<String, Rectangle2D> c : cards.entrySet()) {
			card(g, c.getValue(), alone(c.getKey()), lines.get(c.getKey()), c.getKey().equals(chosenCard));
		}
		for (int i = 0; i < arcs.size(); i++) {
			if (i != selected) {
				sign(g, arcs.get(i), false);
			}
		}
		if (selected >= 0) {
			sign(g, arcs.get(selected), true);
		}
		g.dispose();
	}

	/** What a table's name may take of its frame. More than its own width: a scaled display draws a text a little wider than it is measured here. */
	double titleRoom(String table) {
		return groups.get(table).box.getWidth() - PAD - 2;
	}

	/** A node card of Core's canvas, with the colour of a chance node at its left. */
	private static void card(Graphics2D g, Rectangle2D r, String name, String second, boolean chosen) {
		CanvasPalette p = Ui.palette();
		RoundRectangle2D card = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 14, 14);
		g.setColor(p.nodeFill());
		g.fill(card);
		Shape clip = g.getClip();
		g.clip(card);
		g.setColor(p.badge(NodeStyle.Kind.CHANCE));
		g.fill(new Rectangle2D.Double(r.getX(), r.getY(), 4, r.getHeight()));
		g.setClip(clip);
		g.setColor(chosen ? p.accent() : p.mutedText());
		g.setStroke(new BasicStroke(chosen ? 2.5f : 1f));
		g.draw(card);
		g.setColor(p.text());
		String said = fit(name, g.getFontMetrics(), r.getWidth() - 16);
		g.drawString(said, (float) (r.getCenterX() + 2 - g.getFontMetrics().stringWidth(said) / 2.0), (float) r.getCenterY() + (second == null ? 4.5f : -2.5f));
		if (second != null) {
			Font first = g.getFont();
			g.setFont(secondFont());
			g.setColor(p.mutedText());
			String cut = fit(second, g.getFontMetrics(), r.getWidth() - 12);
			g.drawString(cut, (float) (r.getCenterX() + 2 - g.getFontMetrics().stringWidth(cut) / 2.0), (float) r.getCenterY() + 13);
			g.setFont(first);
		}
	}

	private static void line(Graphics2D g, Arc a, boolean chosen) {
		g.setColor(chosen ? Ui.palette().accent() : a.look.color());
		g.setStroke(a.look.stroke(chosen));
		g.draw(a.way);
		List<Line2D> pieces = pieces(a.way);
		Point2D tip = pieces.get(pieces.size() - 1).getP2(), before = pieces.get(pieces.size() - 1).getP1();
		double back = (a.within ? before.getY() < tip.getY() : before.getX() < tip.getX()) ? -10 : 10;
		Path2D head = new Path2D.Double(); // an arc through a channel arrives level
		head.moveTo(tip.getX(), tip.getY());
		head.lineTo(tip.getX() + (a.within ? -4.5 : back), tip.getY() + (a.within ? back : -4.5));
		head.lineTo(tip.getX() + (a.within ? 4.5 : back), tip.getY() + (a.within ? back : 4.5));
		head.closePath();
		g.fill(head);
	}

	private static void sign(Graphics2D g, Arc a, boolean chosen) {
		if (a.label.isEmpty()) {
			return;
		}
		CanvasPalette p = Ui.palette();
		Shape pill = new RoundRectangle2D.Double(a.sign.getX(), a.sign.getY(), a.sign.getWidth(), a.sign.getHeight(), SIGN, SIGN);
		g.setColor(p.nodeFill());
		g.fill(pill);
		g.setColor(chosen ? p.accent() : a.look.color());
		g.setStroke(new BasicStroke(chosen ? 2f : 1.4f));
		g.draw(pill);
		g.setColor(p.text());
		g.drawString(a.label, (float) a.sign.getX() + 7, (float) a.sign.getY() + 14.5f);
	}

	/** @return a short piece of such an arc with its sign and its name, for a legend */
	static JComponent sample(final Look look, final String mark, String name) {
		final int wide = 48;
		JLabel l = new JLabel(name) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				Graphics2D g = Ui.smooth(g0);
				double y = getHeight() / 2.0;
				g.setColor(look.color());
				g.setStroke(look.stroke(false));
				g.draw(new Line2D.Double(0, y, wide, y));
				g.setFont(Ui.font(Font.BOLD, Ui.SMALL));
				Arc a = new Arc("", "", mark, look);
				double w = g.getFontMetrics().stringWidth(mark) + 14;
				a.sign = new Rectangle2D.Double((wide - w) / 2, y - SIGN / 2.0, w, SIGN);
				sign(g, a, false);
				g.dispose();
			}
		};
		l.setFont(Ui.font(Font.PLAIN, Ui.SMALL));
		l.setForeground(Ui.palette().text());
		l.setBorder(BorderFactory.createEmptyBorder(5, wide + 7, 5, 0));
		return l;
	}

	/** Cuts a name that is too long for its place. */
	private static String fit(String s, java.awt.FontMetrics m, double width) {
		String t = s;
		for (int n = s.length(); n > 1 && m.stringWidth(t) > width; n--) {
			t = s.substring(0, n - 1) + "\u2026";
		}
		return t;
	}
}
