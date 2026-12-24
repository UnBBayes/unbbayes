package unbbayes.gui;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.util.ArrayList;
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

/**
 * Where the cards of a {@link BeliefCanvas} stand, and the way of the arcs between them.
 * <p>
 * Causes are above effects, each node just above the first thing it affects. A row that would be too wide becomes
 * several, so that a node with many parents can still be read. An arc that passes a row goes through a gap between its
 * cards, so that it never seems to come from a card that it only passes.
 */
final class BeliefLayout {

	/** An arc, drawn down to the top of the child's card. */
	static final class Arc {
		final Node parent, child;
		final Path2D path;
		final double tipX, tipY;

		Arc(Node parent, Node child, Path2D path, double tipX, double tipY) {
			this.parent = parent;
			this.child = child;
			this.path = path;
			this.tipX = tipX;
			this.tipY = tipY;
		}
	}

	static final int MARGIN = 24;
	private static final int BESIDE = 24;
	private static final int BELOW = 64;
	private static final int FEWEST_IN_A_ROW = 4;
	private static final int SWEEPS = 4;
	/** Arcs that go through the same gap keep this distance, or less when they are many. */
	private static final int APART = 4;

	final Map<Node, Rectangle> boxes = new IdentityHashMap<Node, Rectangle>();
	final List<Arc> arcs = new ArrayList<Arc>();
	final Dimension size;

	private final Map<Node, List<Node>> parents = new IdentityHashMap<Node, List<Node>>();
	private final Map<Node, List<Node>> children = new IdentityHashMap<Node, List<Node>>();
	private final List<List<Node>> rows = new ArrayList<List<Node>>();

	/**
	 * @param nodes   the nodes, in the order they have when nothing else decides
	 * @param parents a node's parents; one that isn't among the nodes is left out
	 * @param sizes   how large a node's card is
	 */
	BeliefLayout(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents,
			Function<Node, Dimension> sizes) {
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
		makeRows(new ArrayList<Node>(nodes));
		size = place(sizes);
		drawArcs();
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
		for (List<Node> row : rows) {
			int left = MARGIN, height = 0;
			for (Node node : row) {
				Dimension size = sizes.apply(node);
				boxes.put(node, new Rectangle(left, top, size.width, size.height));
				left += size.width + BESIDE;
				height = Math.max(height, size.height);
			}
			widest = Math.max(widest, left - BESIDE + MARGIN);
			top += height + BELOW;
		}
		for (List<Node> row : rows) {
			Rectangle last = boxes.get(row.get(row.size() - 1));
			int shift = (widest - (last.x + last.width + MARGIN)) / 2;
			for (Node node : row) {
				boxes.get(node).x += shift;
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

	private void drawArcs() {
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
			pass(rows.get(row), passing);
		}
		for (Route route : routes) {
			double tipY = boxes.get(route.child).y;
			curve(route.path, route.x, route.y, route.tipX, tipY - 7); // the line ends inside the arrowhead
			arcs.add(new Arc(route.parent, route.child, route.path, route.tipX, tipY));
		}
	}

	/** Leads arcs through the gaps of a row. In a gap, they stand from left to right as they come in, so that they don't cross there. */
	private void pass(List<Node> row, List<Route> passing) {
		double top = boxes.get(row.get(0)).y, bottom = top;
		for (Node node : row) {
			bottom = Math.max(bottom, boxes.get(node).getMaxY());
		}
		Map<Integer, List<Route>> gaps = new HashMap<Integer, List<Route>>();
		for (Route route : passing) {
			double tipY = boxes.get(route.child).y;
			double wanted = route.x + (route.tipX - route.x) * (top - route.y) / Math.max(1, tipY - route.y);
			gaps.computeIfAbsent(nearestGap(row, wanted), gap -> new ArrayList<Route>()).add(route);
		}
		for (Map.Entry<Integer, List<Route>> gap : gaps.entrySet()) {
			List<Route> through = gap.getValue();
			through.sort(Comparator.<Route>comparingDouble(route -> route.x).thenComparingDouble(route -> route.tipX));
			double apart = Math.min(APART, (BESIDE - 8.0) / Math.max(1, through.size() - 1));
			for (int i = 0; i < through.size(); i++) {
				Route route = through.get(i);
				double x = gap.getKey() + (i - (through.size() - 1) / 2.0) * apart;
				curve(route.path, route.x, route.y, x, top);
				route.path.lineTo(x, bottom);
				route.x = x;
				route.y = bottom;
			}
		}
	}

	private static void curve(Path2D path, double x, double y, double toX, double toY) {
		double middle = (y + toY) / 2;
		path.curveTo(x, middle, toX, middle, toX, toY);
	}

	/** @return the middle of the gap between two cards of a row, or of the space beside it, that is nearest to x */
	private int nearestGap(List<Node> row, double x) {
		int best = boxes.get(row.get(0)).x - BESIDE / 2;
		for (Node node : row) {
			int gap = (int) boxes.get(node).getMaxX() + BESIDE / 2;
			if (Math.abs(gap - x) < Math.abs(best - x)) {
				best = gap;
			}
		}
		return best;
	}
}
