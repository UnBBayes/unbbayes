package unbbayes.learning.gui.page;

import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

import com.formdev.flatlaf.util.UIScale;

/**
 * Where the picture of <i>What you already know</i> puts things: a box for each variable, an arrow for each pair that a
 * line is about, and the word on each arrow. An arrow goes around the boxes that are not its ends, and a word covers no
 * box and no other word. A line about <i>every other variable</i> has one arrow, to a box of its own.
 */
class KnownLayout {

	/** A box of the picture: a variable, or the others that one line speaks of. */
	static final class Box {
		/** What the box reads */
		final String text;
		final boolean others;
		final Rectangle at = new Rectangle();

		private Box(String text, boolean others) {
			this.text = text;
			this.others = others;
		}
	}

	/** Everything that the lines say from one box to another. */
	static final class Arrow {
		final Box from, to;
		final Set<KnownLines.Kind> kinds = new LinkedHashSet<KnownLines.Kind>();
		boolean wrong;
		/** The word on an arrow that no line says, such as a share of resamples */
		String text;
		/** From the border of the first box to the border of the second, with the bends */
		List<Point2D> path;
		/** Where its word goes; null where there is no free place for it */
		Rectangle label;

		private Arrow(Box from, Box to) {
			this.from = from;
			this.to = to;
		}
	}

	final List<Box> boxes = new ArrayList<Box>();
	final List<Arrow> arrows = new ArrayList<Arrow>();
	private final ResourceBundle words;
	/** How far down the lowest box or arrow reaches */
	int height;

	/**
	 * @param wrong   the lines that can't hold, whose arrows are marked
	 * @param measure how wide a text is, as the boxes write it
	 * @param width   what the picture has from left to right
	 */
	KnownLayout(ResourceBundle words, List<String> names, List<KnownLines.Line> lines, Set<KnownLines.Line> wrong,
			ToIntFunction<String> measure, int width) {
		this.words = words;
		Map<String, Box> variables = new LinkedHashMap<String, Box>();
		for (String name : names) {
			variables.put(name, new Box(name, false));
		}
		boxes.addAll(variables.values());
		Map<List<Box>, Arrow> between = new LinkedHashMap<List<Box>, Arrow>();
		for (KnownLines.Line line : lines) {
			if (line.first == null || line.second == null) {
				continue;
			}
			Box from = side(line, line.first, false, variables);
			Box to = side(line, line.second, true, variables);
			if (from != null && to != null && from != to) {
				Arrow arrow = between.computeIfAbsent(Arrays.asList(from, to), ends -> new Arrow(from, to));
				arrow.kinds.add(line.kind);
				arrow.wrong |= wrong.contains(line);
			}
		}
		arrows.addAll(between.values());
		place(measure, width);
		route();
		label(measure);
	}

	/**
	 * The arcs of a learned network, laid out in the same way, each with its word.
	 *
	 * @param arcs the two names of each arc
	 * @param said the word on each arc
	 */
	KnownLayout(List<String> names, List<String[]> arcs, List<String> said, ToIntFunction<String> measure, int width) {
		words = null;
		Map<String, Box> variables = new LinkedHashMap<String, Box>();
		for (String name : names) {
			variables.put(name, new Box(name, false));
		}
		boxes.addAll(variables.values());
		for (int i = 0; i < arcs.size(); i++) {
			Arrow arrow = new Arrow(variables.get(arcs.get(i)[0]), variables.get(arcs.get(i)[1]));
			arrow.text = said.get(i);
			arrows.add(arrow);
		}
		place(measure, width);
		route();
		label(measure);
	}

	private Box side(KnownLines.Line line, String value, boolean isSecond, Map<String, Box> variables) {
		if (!KnownLines.EVERY_OTHER.equals(value)) {
			return variables.get(value);
		}
		boolean none = isSecond && line.kind == KnownLines.Kind.CANT;
		Box others = new Box(words.getString(none ? "anyOther" : "everyOther"), true);
		boxes.add(others);
		return others;
	}

	/** Puts the boxes that arrows join in rows, each below those that point to it, and the others below them. */
	private void place(ToIntFunction<String> measure, int width) {
		Set<Box> joined = new HashSet<Box>();
		for (Arrow arrow : arrows) {
			joined.add(arrow.from);
			joined.add(arrow.to);
		}
		Map<Box, Integer> depths = new LinkedHashMap<Box, Integer>();
		Map<Integer, List<Box>> rows = new TreeMap<Integer, List<Box>>();
		for (Box box : boxes) {
			int depth = joined.contains(box) ? depth(box, depths, new HashSet<Box>()) : boxes.size();
			rows.computeIfAbsent(depth, d -> new ArrayList<Box>()).add(box);
		}
		int gap = UIScale.scale(48), tall = UIScale.scale(36), y = UIScale.scale(16);
		for (List<Box> row : rows.values()) {
			List<Box> line = new ArrayList<Box>();
			int used = 0;
			for (Box box : row) {
				int wide = Math.max(UIScale.scale(90), measure.applyAsInt(box.text) + UIScale.scale(24));
				wide = box.others ? wide : Math.min(UIScale.scale(180), wide);
				if (!line.isEmpty() && used + gap + wide > width) {
					centre(line, width - used);
					line.clear();
					used = 0;
					y += tall + gap;
				}
				box.at.setBounds(line.isEmpty() ? 0 : used + gap, y, wide, tall);
				line.add(box);
				used = box.at.x + wide;
			}
			centre(line, width - used);
			y += tall + gap + UIScale.scale(24);
			height = line.get(0).at.y + tall;
		}
	}

	private static void centre(List<Box> line, int spare) {
		for (Box box : line) {
			box.at.x += Math.max(0, spare / 2);
		}
	}

	/** The longest way down to the box; an arrow that closes a circle doesn't count. */
	private int depth(Box box, Map<Box, Integer> depths, Set<Box> above) {
		Integer known = depths.get(box);
		if (known != null) {
			return known;
		}
		above.add(box);
		int depth = 0;
		for (Arrow arrow : arrows) {
			if (arrow.to == box && !above.contains(arrow.from)) {
				depth = Math.max(depth, 1 + depth(arrow.from, depths, above));
			}
		}
		above.remove(box);
		depths.put(box, depth);
		return depth;
	}

	private void route() {
		for (Arrow arrow : arrows) {
			Point2D start = new Point2D.Double(arrow.from.at.getCenterX(), arrow.from.at.getCenterY());
			Point2D end = new Point2D.Double(arrow.to.at.getCenterX(), arrow.to.at.getCenterY());
			// two arrows between the same pair go side by side
			if (arrows.stream().anyMatch(back -> back.from == arrow.to && back.to == arrow.from)) {
				double length = Math.max(1, start.distance(end));
				double dx = -(end.getY() - start.getY()) / length * UIScale.scale(9);
				double dy = (end.getX() - start.getX()) / length * UIScale.scale(9);
				start.setLocation(start.getX() + dx, start.getY() + dy);
				end.setLocation(end.getX() + dx, end.getY() + dy);
			}
			List<Point2D> path = new ArrayList<Point2D>();
			path.add(start);
			around(start, end, arrow, path, 8);
			path.set(0, border(arrow.from.at, path.get(0), path.get(1)));
			int last = path.size() - 1;
			path.set(last, border(arrow.to.at, path.get(last), path.get(last - 1)));
			arrow.path = path;
		}
	}

	/** Adds the way from a point to another to the path, bending by the corners of the first box that is in the way. */
	private void around(Point2D from, Point2D to, Arrow arrow, List<Point2D> path, int bends) {
		Box first = null;
		for (Box box : boxes) {
			if (box != arrow.from && box != arrow.to && box.at.intersectsLine(new Line2D.Double(from, to))
					&& (first == null || from.distance(box.at.x, box.at.y) < from.distance(first.at.x, first.at.y))) {
				first = box;
			}
		}
		List<Point2D> best = null;
		if (first != null && bends > 0) {
			Rectangle wide = new Rectangle(first.at);
			wide.grow(UIScale.scale(12), UIScale.scale(10));
			Point2D[] corners = { new Point2D.Double(wide.getMinX(), wide.getMinY()),
					new Point2D.Double(wide.getMaxX(), wide.getMinY()), new Point2D.Double(wide.getMaxX(), wide.getMaxY()),
					new Point2D.Double(wide.getMinX(), wide.getMaxY()) };
			double shortest = Double.MAX_VALUE;
			// one corner, or two that share a side, in either order
			for (int i = 0; i < 4; i++) {
				for (int j : new int[] { i, (i + 1) % 4, (i + 3) % 4 }) {
					List<Point2D> way = new ArrayList<Point2D>(Arrays.asList(from, corners[i]));
					if (j != i) {
						way.add(corners[j]);
					}
					way.add(to);
					double length = 0;
					boolean clear = true;
					for (int leg = 1; leg < way.size(); leg++) {
						length += way.get(leg - 1).distance(way.get(leg));
						clear &= !first.at.intersectsLine(new Line2D.Double(way.get(leg - 1), way.get(leg)));
					}
					if (clear && length < shortest) {
						shortest = length;
						best = way;
					}
				}
			}
		}
		if (best == null) {
			path.add(to);
			return;
		}
		for (int leg = 1; leg < best.size(); leg++) {
			around(best.get(leg - 1), best.get(leg), arrow, path, bends - 1);
		}
	}

	/** Where the way from the point inside the box to the next one leaves the box. */
	private static Point2D border(Rectangle box, Point2D inside, Point2D next) {
		double low = 0, high = 1;
		for (int i = 0; i < 20; i++) {
			double middle = (low + high) / 2;
			if (box.contains(inside.getX() + (next.getX() - inside.getX()) * middle,
					inside.getY() + (next.getY() - inside.getY()) * middle)) {
				low = middle;
			} else {
				high = middle;
			}
		}
		return new Point2D.Double(inside.getX() + (next.getX() - inside.getX()) * high,
				inside.getY() + (next.getY() - inside.getY()) * high);
	}

	/** The word on an arrow, such as <i>must</i>. */
	String said(Arrow arrow) {
		if (arrow.text != null) {
			return arrow.text;
		}
		StringBuilder said = new StringBuilder();
		for (KnownLines.Kind kind : arrow.kinds) {
			said.append(said.length() == 0 ? "" : ", ").append(words.getString("arc." + kind.name()));
		}
		return said.toString();
	}

	private void label(ToIntFunction<String> measure) {
		List<Rectangle> taken = new ArrayList<Rectangle>();
		for (Box box : boxes) {
			taken.add(box.at);
		}
		for (Arrow arrow : arrows) {
			int wide = measure.applyAsInt(said(arrow)) + UIScale.scale(14), tall = UIScale.scale(18);
			// of two arrows between the same pair, each word goes outward, clear of the other arrow
			boolean both = arrows.stream().anyMatch(back -> back.from == arrow.to && back.to == arrow.from);
			Point2D start = arrow.path.get(0), end = arrow.path.get(arrow.path.size() - 1);
			double length = Math.max(1, start.distance(end));
			double nx = -(end.getY() - start.getY()) / length, ny = (end.getX() - start.getX()) / length;
			// only as far as the word's box needs: further, a slanted arrow's word lands on another arrow
			double aside = both ? wide / 2.0 * Math.abs(nx) + tall / 2.0 * Math.abs(ny) + UIScale.scale(3) : 0;
			double dx = nx * aside, dy = ny * aside;
			for (double along : new double[] { 0.5, 0.35, 0.65, 0.25, 0.75, 0.15, 0.85 }) {
				Point2D middle = along(arrow.path, along);
				Rectangle place = new Rectangle((int) (middle.getX() + dx - wide / 2.0),
						(int) (middle.getY() + dy - tall / 2.0), wide, tall);
				if (taken.stream().noneMatch(place::intersects) && !crossed(place, arrow)) {
					arrow.label = place;
					taken.add(place);
					break;
				}
			}
		}
	}

	/** Whether an arrow other than this one runs through the place, where its word would be read as that arrow's. */
	private boolean crossed(Rectangle place, Arrow own) {
		for (Arrow other : arrows) {
			for (int i = 1; other != own && i < other.path.size(); i++) {
				if (place.intersectsLine(new Line2D.Double(other.path.get(i - 1), other.path.get(i)))) {
					return true;
				}
			}
		}
		return false;
	}

	private static Point2D along(List<Point2D> path, double share) {
		double length = 0;
		for (int i = 1; i < path.size(); i++) {
			length += path.get(i - 1).distance(path.get(i));
		}
		double left = length * share;
		int i = 1;
		while (i < path.size() - 1 && left > path.get(i - 1).distance(path.get(i))) {
			left -= path.get(i - 1).distance(path.get(i));
			i++;
		}
		Point2D a = path.get(i - 1), b = path.get(i);
		double part = left / Math.max(1, a.distance(b));
		return new Point2D.Double(a.getX() + (b.getX() - a.getX()) * part, a.getY() + (b.getY() - a.getY()) * part);
	}
}
