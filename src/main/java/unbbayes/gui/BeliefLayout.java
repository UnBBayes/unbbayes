package unbbayes.gui;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.id.UtilityNode;

/**
 * Where the cards of a {@link BeliefCanvas} stand, and the way of the arcs between them. There are two ways, and in neither does a card
 * cover another one.
 * <p>
 * <b>As drawn.</b> The cards stand where the network has its nodes, all moved apart by the same factor, because a card is larger than a
 * node. The arcs are straight. See {@link #of} for when this isn't used (#2989, <i>Where the cards stand</i> in
 * <code>docs/design/core-5.md</code>).
 * <p>
 * <b>In rows.</b> Causes are above effects, each node just above the first thing it affects. A row that would be too wide becomes
 * several, so that a node with many parents can still be read. An arc that passes a row goes through a gap between its
 * cards, so that it never seems to come from a card that it only passes. A gap that many arcs go through is wider.
 */
final class BeliefLayout {

	/** An arc. In rows, it is drawn down to the top of the child's card. */
	static final class Arc {
		final Node parent, child;
		final Path2D path;
		final double tipX, tipY;
		/** A place that the arrowhead points away from. */
		final double fromX, fromY;
		final boolean straight;

		Arc(Node parent, Node child, Path2D path, double tipX, double tipY) {
			this(parent, child, path, tipX, tipY, tipX, tipY - 20, false);
		}

		private Arc(Node parent, Node child, Path2D path, double tipX, double tipY, double fromX, double fromY, boolean straight) {
			this.parent = parent;
			this.child = child;
			this.path = path;
			this.tipX = tipX;
			this.tipY = tipY;
			this.fromX = fromX;
			this.fromY = fromY;
			this.straight = straight;
		}

		/**
		 * @param from the parent's card as it is now, which can be lower than its room
		 * @param to   the child's card as it is now
		 * @return the straight line between the middles of the cards, as far as it is outside of them
		 */
		static Arc straight(Node parent, Node child, Rectangle from, Rectangle to) {
			double x = from.getCenterX(), y = from.getCenterY(), dx = to.getCenterX() - x, dy = to.getCenterY() - y;
			double length = Math.hypot(dx, dy);
			double start = partInside(from, dx, dy);
			// a utility is a diamond: the line goes on to its outline, not only to its box
			double end = 1 - (child instanceof UtilityNode && length > 0
					? Math.min(1, 1 / (Math.abs(dx) / (to.width / 2.0) + Math.abs(dy) / (to.height / 2.0))) : partInside(to, dx, dy));
			double tipX = x + dx * end, tipY = y + dy * end;
			Path2D path = new Path2D.Double();
			path.moveTo(x + dx * start, y + dy * start);
			double line = Math.max(start, end - (length == 0 ? 0 : 7 / length)); // it ends inside the arrowhead
			path.lineTo(x + dx * line, y + dy * line);
			return new Arc(parent, child, path, tipX, tipY, x, y, true);
		}

		/** @return which part of a line from the middle of the card, so far to the side and so far down, is on the card */
		private static double partInside(Rectangle card, double dx, double dy) {
			return Math.min(1, Math.min(dx == 0 ? 1 : card.width / 2.0 / Math.abs(dx), dy == 0 ? 1 : card.height / 2.0 / Math.abs(dy)));
		}
	}

	static final int MARGIN = 24;
	private static final int BESIDE = 24;
	private static final int BELOW = 64;
	private static final int FEWEST_IN_A_ROW = 4;
	private static final int SWEEPS = 4;
	/** Arcs that go through the same gap keep this distance. */
	private static final int APART = 4;
	/** So much of a gap stays free beside its arcs. */
	private static final int BESIDE_ARCS = 8;
	/** How often the gaps can get wider for their arcs. A wider gap moves the cards, and then an arc can take another gap. */
	private static final int TRIES = 8;

	/** What stays free between two cards that were moved apart. */
	static final int BETWEEN_CARDS = 12;
	/** Moved apart by more than this, the network isn't what was drawn any more. */
	private static final double MOST_APART = 3;
	/** What the choice counts with, whatever the size of the window is, so that the cards never jump when it changes. */
	private static final Dimension WINDOW = new Dimension(900, 600);
	/** Below this zoom, a card can't be read. */
	private static final double READABLE = 0.4;

	final Map<Node, Rectangle> boxes = new IdentityHashMap<Node, Rectangle>();
	final List<Arc> arcs = new ArrayList<Arc>();
	final Dimension size;

	private final Map<Node, List<Node>> parents = new IdentityHashMap<Node, List<Node>>();
	private final Map<Node, List<Node>> children = new IdentityHashMap<Node, List<Node>>();
	private final List<List<Node>> rows = new ArrayList<List<Node>>();
	/** The width of each row's gaps: before its first card, between its cards, and after its last one. */
	private final List<int[]> gaps = new ArrayList<int[]>();
	/** By how much the cards were moved apart; 0 when they stand in rows. */
	final double factor;

	/**
	 * Decides how the cards stand. They stand as drawn, moved apart by the smallest factor that leaves them free of each other, unless
	 * <ul>
	 * <li>the factor is more than 3, or
	 * <li>it would make a network too small to read that could be read as it is drawn, and that can be read in rows.
	 * </ul>
	 *
	 * @param nodes   the nodes, in the order they have when nothing else decides
	 * @param parents a node's parents; one that isn't among the nodes is left out
	 * @param sizes   the largest size that a node's card can have, so that evidence never moves a card
	 * @param middles where the middle of each node is in the drawing
	 */
	static BeliefLayout of(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents,
			Function<Node, Dimension> sizes, Function<Node, ? extends Point2D> middles) {
		double factor = getFactor(new ArrayList<Node>(nodes), sizes, middles);
		if (factor > MOST_APART) {
			return new BeliefLayout(nodes, parents, sizes);
		}
		BeliefLayout apart = new BeliefLayout(nodes, parents, sizes, middles, factor);
		if (factor > 1 && getFit(apart.size) < READABLE
				&& getFit(new BeliefLayout(nodes, parents, sizes, middles, 1).size) >= READABLE) {
			BeliefLayout inRows = new BeliefLayout(nodes, parents, sizes);
			if (getFit(inRows.size) >= READABLE) {
				return inRows;
			}
		}
		return apart;
	}

	/** @return the smallest factor, from 1 on, that leaves room between any two cards; infinite if two nodes have the same place */
	private static double getFactor(List<Node> nodes, Function<Node, Dimension> sizes, Function<Node, ? extends Point2D> middles) {
		double factor = 1;
		for (int i = 0; i < nodes.size(); i++) {
			Dimension size = sizes.apply(nodes.get(i));
			Point2D middle = middles.apply(nodes.get(i));
			for (int j = 0; j < i; j++) {
				Dimension other = sizes.apply(nodes.get(j));
				Point2D otherMiddle = middles.apply(nodes.get(j));
				// they are free of each other as soon as they are beside each other, or one is above the other
				double beside = ((size.width + other.width) / 2.0 + BETWEEN_CARDS) / Math.abs(middle.getX() - otherMiddle.getX());
				double above = ((size.height + other.height) / 2.0 + BETWEEN_CARDS) / Math.abs(middle.getY() - otherMiddle.getY());
				factor = Math.max(factor, Math.min(beside, above));
			}
		}
		return factor;
	}

	/** @return the zoom that shows all of it, at most 1 */
	private static double getFit(Dimension size) {
		return Math.min(1, Math.min((double) WINDOW.width / size.width, (double) WINDOW.height / size.height));
	}

	/** As drawn, moved apart. */
	private BeliefLayout(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents,
			Function<Node, Dimension> sizes, Function<Node, ? extends Point2D> middles, double factor) {
		this.factor = factor;
		join(nodes, parents);
		double left = Double.MAX_VALUE, top = Double.MAX_VALUE;
		for (Node node : nodes) {
			left = Math.min(left, middles.apply(node).getX() * factor - sizes.apply(node).width / 2.0);
			top = Math.min(top, middles.apply(node).getY() * factor - sizes.apply(node).height / 2.0);
		}
		Dimension all = new Dimension(2 * MARGIN, 2 * MARGIN);
		for (Node node : nodes) {
			Dimension card = sizes.apply(node);
			Point2D middle = middles.apply(node);
			Rectangle box = new Rectangle((int) Math.round(middle.getX() * factor - card.width / 2.0 - left) + MARGIN,
					(int) Math.round(middle.getY() * factor - card.height / 2.0 - top) + MARGIN, card.width, card.height);
			boxes.put(node, box);
			all.width = Math.max(all.width, box.x + box.width + MARGIN);
			all.height = Math.max(all.height, box.y + box.height + MARGIN);
		}
		size = all;
		for (Node child : nodes) {
			for (Node parent : this.parents.get(child)) {
				arcs.add(Arc.straight(parent, child, boxes.get(parent), boxes.get(child)));
			}
		}
	}

	/**
	 * In rows.
	 *
	 * @param nodes   the nodes, in the order they have when nothing else decides
	 * @param parents a node's parents; one that isn't among the nodes is left out
	 * @param sizes   how large a node's card is
	 */
	BeliefLayout(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents,
			Function<Node, Dimension> sizes) {
		factor = 0;
		join(nodes, parents);
		makeRows(new ArrayList<Node>(nodes));
		for (List<Node> row : rows) {
			int[] widths = new int[row.size() + 1];
			Arrays.fill(widths, BESIDE);
			gaps.add(widths);
		}
		Dimension all = place(sizes);
		for (int i = 0; drawArcs() && i < TRIES; i++) {
			all = place(sizes);
		}
		size = all;
	}

	/** @return whether the same cards stand at the same places, with the same arcs between them */
	boolean isLike(BeliefLayout other) {
		if (boxes.size() != other.boxes.size() || arcs.size() != other.arcs.size()) {
			return false;
		}
		for (Map.Entry<Node, Rectangle> box : boxes.entrySet()) {
			if (!box.getValue().equals(other.boxes.get(box.getKey()))) {
				return false;
			}
		}
		for (Map.Entry<Node, List<Node>> each : parents.entrySet()) { // both have the same nodes; lists compare nodes with equals, which is by name
			List<Node> others = other.parents.get(each.getKey());
			if (each.getValue().size() != others.size()) {
				return false;
			}
			for (Node parent : each.getValue()) {
				if (others.stream().noneMatch(o -> o == parent)) {
					return false;
				}
			}
		}
		return true;
	}

	private void join(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents) {
		for (Node node : nodes) {
			this.parents.put(node, new ArrayList<Node>());
			children.put(node, new ArrayList<Node>());
		}
		for (Node child : nodes) {
			for (INode parent : parents.apply(child)) {
				if (parent != child && children.containsKey(parent)) {
					this.parents.get(child).add((Node) parent);
					children.get(parent).add(child);
				}
			}
		}
	}

	private void makeRows(List<Node> nodes) {
		// a parent before its children; what is on a cycle, which no Bayesian network has, comes last
		List<Node> ordered = new ArrayList<Node>();
		Map<Node, Integer> waiting = new IdentityHashMap<Node, Integer>();
		for (Node node : nodes) {
			waiting.put(node, parents.get(node).size());
			if (parents.get(node).isEmpty()) {
				ordered.add(node);
			}
		}
		for (int i = 0; i < ordered.size(); i++) {
			for (Node child : children.get(ordered.get(i))) {
				if (waiting.merge(child, -1, Integer::sum) == 0) {
					ordered.add(child);
				}
			}
		}
		Map<Node, Integer> layer = new IdentityHashMap<Node, Integer>();
		int last = 0;
		for (Node node : ordered) {
			int at = 0;
			for (Node parent : parents.get(node)) {
				at = Math.max(at, layer.get(parent) + 1);
			}
			layer.put(node, at);
			last = Math.max(last, at);
		}
		for (int i = ordered.size() - 1; i >= 0; i--) { // down to just above the first child
			int first = Integer.MAX_VALUE;
			for (Node child : children.get(ordered.get(i))) {
				first = Math.min(first, layer.getOrDefault(child, Integer.MAX_VALUE));
			}
			if (first != Integer.MAX_VALUE) {
				layer.put(ordered.get(i), first - 1);
			}
		}
		List<List<Node>> layers = new ArrayList<List<Node>>();
		for (Node node : nodes) {
			int at = layer.getOrDefault(node, last + 1);
			while (layers.size() <= at) {
				layers.add(new ArrayList<Node>());
			}
			layers.get(at).add(node);
		}
		for (int sweep = 0; sweep < SWEEPS; sweep++) {
			for (int i = 1; i < layers.size(); i++) {
				sortByNeighbours(layers.get(i), parents, layers);
			}
			for (int i = layers.size() - 2; i >= 0; i--) {
				sortByNeighbours(layers.get(i), children, layers);
			}
		}
		int most = Math.max(FEWEST_IN_A_ROW, (int) Math.ceil(Math.sqrt(nodes.size())));
		for (List<Node> each : layers) {
			int parts = (each.size() + most - 1) / most;
			for (int part = 0, from = 0; part < parts; part++) { // rows of nearly the same length
				int to = (int) ((long) each.size() * (part + 1) / parts);
				rows.add(each.subList(from, to));
				from = to;
			}
		}
	}

	/** Moves each node to the mean place of its neighbours, which removes most crossings. Equal ones keep their order. */
	private static void sortByNeighbours(List<Node> row, Map<Node, List<Node>> neighbours, List<List<Node>> layers) {
		Map<Node, Double> place = new IdentityHashMap<Node, Double>();
		for (List<Node> layer : layers) {
			for (int i = 0; i < layer.size(); i++) {
				place.put(layer.get(i), (i + 0.5) / layer.size());
			}
		}
		Map<Node, Double> key = new IdentityHashMap<Node, Double>();
		for (Node node : row) {
			double sum = 0;
			for (Node other : neighbours.get(node)) {
				sum += place.get(other);
			}
			int count = neighbours.get(node).size();
			key.put(node, count == 0 ? place.get(node) : sum / count);
		}
		Collections.sort(row, Comparator.comparing(key::get));
	}

	private Dimension place(Function<Node, Dimension> sizes) {
		int widest = 0;
		int top = MARGIN;
		int[] ends = new int[rows.size()];
		for (int row = 0; row < rows.size(); row++) {
			int[] widths = gaps.get(row);
			int left = Math.max(MARGIN, widths[0]), height = 0;
			for (int i = 0; i < rows.get(row).size(); i++) {
				Node node = rows.get(row).get(i);
				Dimension size = sizes.apply(node);
				boxes.put(node, new Rectangle(left, top, size.width, size.height));
				left += size.width + (i + 1 < rows.get(row).size() ? widths[i + 1] : Math.max(MARGIN, widths[i + 1]));
				height = Math.max(height, size.height);
			}
			ends[row] = left;
			widest = Math.max(widest, left);
			top += height + BELOW;
		}
		for (int row = 0; row < rows.size(); row++) {
			for (Node node : rows.get(row)) {
				boxes.get(node).x += (widest - ends[row]) / 2;
			}
		}
		return new Dimension(Math.max(widest, 2 * MARGIN), Math.max(top - BELOW + MARGIN, 2 * MARGIN));
	}

	/** An arc on its way down: how far it has come. */
	private static final class Route {
		private final Node parent, child;
		private final int childRow;
		private final double tipX;
		private final Path2D path = new Path2D.Double();
		private double x, y;

		Route(Node parent, Node child, int childRow, double tipX, Rectangle start) {
			this.parent = parent;
			this.child = child;
			this.childRow = childRow;
			this.tipX = tipX;
			x = start.getCenterX();
			y = start.getMaxY();
			path.moveTo(x, y);
		}
	}

	/** @return whether a gap got wider for its arcs, so that the cards have to be placed again */
	private boolean drawArcs() {
		boolean wider = false;
		arcs.clear();
		List<Route> routes = new ArrayList<Route>();
		Map<Node, Integer> rowOf = new IdentityHashMap<Node, Integer>();
		for (int row = 0; row < rows.size(); row++) {
			for (Node node : rows.get(row)) {
				rowOf.put(node, row);
			}
		}
		for (int to = 0; to < rows.size(); to++) {
			for (Node child : rows.get(to)) {
				List<Node> from = new ArrayList<Node>(parents.get(child));
				from.sort(Comparator.comparing(parent -> boxes.get(parent).getCenterX()));
				Rectangle box = boxes.get(child);
				double apart = Math.min(16, (box.width - 32.0) / Math.max(1, from.size()));
				for (int i = 0; i < from.size(); i++) {
					double tip = box.getCenterX() + (i - (from.size() - 1) / 2.0) * apart;
					routes.add(new Route(from.get(i), child, to, tip, boxes.get(from.get(i))));
				}
			}
		}
		for (Route route : routes) { // straight down to the end of its own row, so that it can't turn behind a taller card beside its own
			for (Node beside : rows.get(rowOf.get(route.parent))) {
				route.y = Math.max(route.y, boxes.get(beside).getMaxY());
			}
			if (route.y > boxes.get(route.parent).getMaxY()) {
				route.path.lineTo(route.x, route.y);
			}
		}
		for (int row = 1; row < rows.size() - 1; row++) {
			List<Route> passing = new ArrayList<Route>();
			for (Route route : routes) {
				if (rowOf.get(route.parent) < row && row < route.childRow) {
					passing.add(route);
				}
			}
			wider |= pass(rows.get(row), gaps.get(row), passing);
		}
		for (Route route : routes) {
			double tipY = boxes.get(route.child).y;
			curve(route.path, route.x, route.y, route.tipX, tipY - 7); // the line ends inside the arrowhead
			arcs.add(new Arc(route.parent, route.child, route.path, route.tipX, tipY));
		}
		return wider;
	}

	/**
	 * Leads arcs through the gaps of a row. In a gap, they stand from left to right as they come in, so that they don't cross there.
	 *
	 * @param widths the widths of the gaps; one that is too narrow for its arcs gets wider for the next time
	 * @return whether one got wider
	 */
	private boolean pass(List<Node> row, int[] widths, List<Route> passing) {
		boolean wider = false;
		double top = boxes.get(row.get(0)).y, bottom = top;
		for (Node node : row) {
			bottom = Math.max(bottom, boxes.get(node).getMaxY());
		}
		Map<Integer, List<Route>> used = new HashMap<Integer, List<Route>>();
		for (Route route : passing) {
			double tipY = boxes.get(route.child).y;
			double wanted = route.x + (route.tipX - route.x) * (top - route.y) / Math.max(1, tipY - route.y);
			used.computeIfAbsent(nearestGap(row, widths, wanted), gap -> new ArrayList<Route>()).add(route);
		}
		for (Map.Entry<Integer, List<Route>> gap : used.entrySet()) {
			List<Route> through = gap.getValue();
			through.sort(Comparator.<Route>comparingDouble(route -> route.x).thenComparingDouble(route -> route.tipX));
			int width = widths[gap.getKey()], needed = (through.size() - 1) * APART + BESIDE_ARCS;
			double middle = middleOfGap(row, widths, gap.getKey());
			double apart = Math.min(APART, (width - (double) BESIDE_ARCS) / Math.max(1, through.size() - 1));
			if (needed > width) {
				widths[gap.getKey()] = needed;
				wider = true;
			}
			for (int i = 0; i < through.size(); i++) {
				Route route = through.get(i);
				double x = middle + (i - (through.size() - 1) / 2.0) * apart;
				curve(route.path, route.x, route.y, x, top);
				route.path.lineTo(x, bottom);
				route.x = x;
				route.y = bottom;
			}
		}
		return wider;
	}

	private static void curve(Path2D path, double x, double y, double toX, double toY) {
		double middle = (y + toY) / 2;
		path.curveTo(x, middle, toX, middle, toX, toY);
	}

	/** @return which gap between two cards of a row, or space beside it, has its middle nearest to x: 0 is before the first card */
	private int nearestGap(List<Node> row, int[] widths, double x) {
		int best = 0;
		for (int i = 1; i <= row.size(); i++) {
			if (Math.abs(middleOfGap(row, widths, i) - x) < Math.abs(middleOfGap(row, widths, best) - x)) {
				best = i;
			}
		}
		return best;
	}

	private double middleOfGap(List<Node> row, int[] widths, int gap) {
		return gap == 0 ? boxes.get(row.get(0)).x - widths[0] / 2 : boxes.get(row.get(gap - 1)).getMaxX() + widths[gap] / 2;
	}
}
