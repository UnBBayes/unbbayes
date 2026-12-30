package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;

/**
 * Puts the nodes of an MFrag in centred rows, from the top: variables, context nodes, input nodes, resident nodes (#2878). A
 * resident node goes below its lowest resident parent, so that every arc points down. An arc that skips a row gets room to
 * pass between that row's nodes. The same nodes and arcs always get the same places.
 */
final class NodeRows {

	/** The rows by kind; residents take this one and those below it. */
	static final int VARIABLES = 0, CONTEXT = 1, INPUTS = 2, RESIDENTS = 3;

	/** The free space at the edges of the canvas. */
	static final int MARGIN = 24;
	private static final int BETWEEN = 24, BELOW = 32, BELOW_WITH_ARCS = 40, SWEEPS = 4;
	/** How far an arc stays from a node it passes, and how many rounds are tried to get there. */
	private static final int BESIDE_ARC = 8, ROUNDS = 400;

	private final List<Dimension> sizes;
	private final int[] row;
	private final List<int[]> arcs;
	/** Whether the inputs took more than one row. */
	private boolean inputsGoOn;

	/** The least width that a row may take. */
	private static final int LEAST_ROW = 600;

	/** More than half of the nodes have the same place as another one: nobody has placed them. */
	static boolean isUnplaced(List<? extends Node> nodes) {
		Map<Object, Integer> at = new HashMap<>();
		for (Node node : nodes) {
			at.merge(Arrays.asList(node.getPosition().x, node.getPosition().y), 1, Integer::sum);
		}
		int shared = 0;
		for (int same : at.values()) {
			shared += same > 1 ? same : 0;
		}
		return 2 * shared > nodes.size();
	}

	/** The row of a node's kind. A plug-in's decision or utility node goes with the residents, another type where its arcs allow. */
	private static int rowOf(Node node) {
		switch (node instanceof IMEBNPluginNode ? Part.OTHER : Part.of(node)) { // a plug-in's class can extend a resident's
		case VARIABLE:
			return VARIABLES;
		case CONTEXT:
			return CONTEXT;
		case INPUT:
			return INPUTS;
		case OTHER:
			if (node.getType() == Node.DECISION_NODE_TYPE || node.getType() == Node.UTILITY_NODE_TYPE
					|| !node.getParents().isEmpty()) {
				return RESIDENTS;
			}
			return node.getChildren().isEmpty() ? CONTEXT : INPUTS;
		default:
			return RESIDENTS;
		}
	}

	/** @return the places in rows of an MFrag's nodes, in their order. @param width the room there is, or 0 */
	static List<Rectangle> of(List<? extends Node> nodes, List<Dimension> sizes, int width) {
		int[] kinds = new int[nodes.size()];
		Map<Node, Integer> index = new IdentityHashMap<>();
		for (Node node : nodes) {
			kinds[index.size()] = rowOf(node);
			index.put(node, index.size());
		}
		List<int[]> arcs = new ArrayList<>();
		for (Node node : nodes) {
			for (Node child : node.getChildren()) {
				if (index.containsKey(child)) {
					arcs.add(new int[] {index.get(node), index.get(child)});
				}
			}
		}
		return arrange(sizes, kinds, arcs, Math.max(LEAST_ROW, width));
	}

	private NodeRows(List<Dimension> sizes, int[] kinds, List<int[]> arcs) {
		this.sizes = sizes;
		this.arcs = arcs;
		row = kinds.clone();
		// as many rounds as there are nodes reach the end of the longest path, also if a model has a cycle
		for (int round = 0; round < row.length; round++) {
			for (int[] arc : arcs) {
				if (arc[0] != arc[1] && kinds[arc[1]] >= RESIDENTS && row[arc[1]] <= row[arc[0]]) {
					row[arc[1]] = Math.min(row[arc[0]] + 1, RESIDENTS + row.length);
				}
			}
		}
	}

	/**
	 * @param sizes each node's size, in the MFrag's order
	 * @param kinds each node's row by its kind
	 * @param arcs  pairs of places in that order, parent and child
	 * @param width how wide a row of variables, context or input nodes can be before it goes on in another one
	 * @return each node's place
	 */
	static List<Rectangle> arrange(List<Dimension> sizes, int[] kinds, List<int[]> arcs, int width) {
		NodeRows rows = new NodeRows(sizes, kinds, arcs);
		List<Rectangle> places = rows.places(width, width);
		if (rows.inputsGoOn) {
			// arcs need so much room beside a second row of inputs that one long row can be narrower
			List<Rectangle> inOne = rows.places(width, Integer.MAX_VALUE);
			return rightEnd(inOne) <= rightEnd(places) ? inOne : places;
		}
		return places;
	}

	private static int rightEnd(List<Rectangle> places) {
		int right = 0;
		for (Rectangle place : places) {
			right = Math.max(right, place.x + place.width);
		}
		return right;
	}

	private List<Rectangle> places(int width, int widthOfInputs) {
		TreeMap<Integer, List<Integer>> rows = new TreeMap<>();
		for (int i = 0; i < row.length; i++) {
			rows.computeIfAbsent(row[i], r -> new ArrayList<>()).add(i);
		}
		uncross(rows);
		List<List<Integer>> lines = new ArrayList<>();
		for (List<Integer> nodes : rows.values()) {
			List<Integer> line = new ArrayList<>();
			for (int node : nodes) {
				line.add(node);
				if (line.size() > 1 && row[node] < RESIDENTS && widthOf(line) + 2 * MARGIN > (row[node] == INPUTS ? widthOfInputs : width)) {
					inputsGoOn |= row[node] == INPUTS;
					line.remove(line.size() - 1);
					lines.add(line);
					line = new ArrayList<>(Arrays.asList(node));
				}
			}
			lines.add(line);
		}
		int widest = 0;
		for (List<Integer> line : lines) {
			widest = Math.max(widest, widthOf(line));
		}
		Rectangle[] places = new Rectangle[row.length];
		int y = MARGIN;
		for (List<Integer> line : lines) {
			int x = MARGIN + (widest - widthOf(line)) / 2, high = 0;
			for (int node : line) {
				Dimension size = sizes.get(node);
				places[node] = new Rectangle(x, y, size.width, size.height);
				x += size.width + BETWEEN;
				high = Math.max(high, size.height);
			}
			y += high + (row[line.get(0)] < INPUTS ? BELOW : BELOW_WITH_ARCS);
		}
		return Arrays.asList(clear(places, lines));
	}

	/**
	 * Moves nodes sideways until no arc runs behind one. In each round every node and arc that are too close share the move: the
	 * node goes one way and the arc's two ends the other, which also makes the rows wider when they have to be. When some arcs
	 * can't be freed, the round that left the fewest counts.
	 */
	private Rectangle[] clear(Rectangle[] places, List<List<Integer>> lines) {
		double[] x = new double[places.length]; // the middle of each node
		for (int i = 0; i < x.length; i++) {
			x[i] = places[i].getCenterX();
		}
		Rectangle[] best = places;
		int fewest = hidden(places);
		for (int round = 0; round < ROUNDS && fewest > 0; round++) {
			for (int[] arc : arcs) {
				for (int node = 0; node < x.length; node++) {
					if (passes(arc, node, places)) {
						part(arc, node, x, places);
					}
				}
			}
			for (List<Integer> line : lines) {
				for (int i = 1; i < line.size(); i++) {
					int left = line.get(i - 1), right = line.get(i);
					double missing = (places[left].width + places[right].width) / 2.0 + BETWEEN - (x[right] - x[left]);
					if (missing > 0) {
						x[left] -= missing / 2;
						x[right] += missing / 2;
					}
				}
			}
			Rectangle[] now = whole(x, places, lines);
			int hidden = hidden(now);
			if (hidden < fewest) {
				fewest = hidden;
				best = now;
			}
		}
		return best;
	}

	/** @return whether the arc goes through the height of a node that isn't one of its ends, so that it can run behind the node */
	private static boolean passes(int[] arc, int node, Rectangle[] places) {
		return node != arc[0] && node != arc[1] && places[arc[0]].getMaxY() <= places[arc[1]].y
				&& places[arc[0]].getCenterY() < places[node].getMaxY() && places[node].y < places[arc[1]].getCenterY();
	}

	/** Moves an arc and a node apart, if they are too close: by the least that does it, shared by the node and the arc's ends. */
	private static void part(int[] arc, int node, double[] x, Rectangle[] places) {
		Rectangle place = places[node];
		double from = places[arc[0]].getCenterY(), to = places[arc[1]].getCenterY();
		double top = Math.max(0, (place.y - from) / (to - from)), bottom = Math.min(1, (place.getMaxY() - from) / (to - from));
		double across = x[arc[1]] - x[arc[0]];
		// the node goes to the side where its middle is
		int side = x[node] >= x[arc[0]] + across * (top + bottom) / 2 ? 1 : -1;
		double at = across * side > 0 ? bottom : top; // where the arc is nearest
		double missing = place.width / 2.0 + BESIDE_ARC + 1 - side * (x[node] - x[arc[0]] - across * at);
		if (missing > 0) {
			double share = side * missing / (1 + (1 - at) * (1 - at) + at * at);
			x[node] += share;
			x[arc[0]] -= share * (1 - at);
			x[arc[1]] -= share * at;
		}
	}

	/** @return the places in whole pixels, from the left margin, with room between the nodes of each line */
	private static Rectangle[] whole(double[] x, Rectangle[] places, List<List<Integer>> lines) {
		Rectangle[] whole = new Rectangle[places.length];
		int first = Integer.MAX_VALUE;
		for (List<Integer> line : lines) {
			int least = Integer.MIN_VALUE;
			for (int node : line) {
				whole[node] = new Rectangle(places[node]);
				whole[node].x = Math.max(least, (int) Math.round(x[node] - places[node].width / 2.0));
				least = whole[node].x + whole[node].width + BETWEEN;
				first = Math.min(first, whole[node].x);
			}
		}
		for (Rectangle place : whole) {
			place.x += MARGIN - first;
		}
		return whole;
	}

	/** @return how many times an arc runs behind a node, or too close to it */
	private int hidden(Rectangle[] places) {
		int count = 0;
		for (int[] arc : arcs) {
			Rectangle from = places[arc[0]], to = places[arc[1]];
			for (int node = 0; node < places.length; node++) {
				Rectangle near = new Rectangle(places[node]);
				near.grow(BESIDE_ARC - 1, 0);
				if (passes(arc, node, places)
						&& near.intersectsLine(from.getCenterX(), from.getCenterY(), to.getCenterX(), to.getCenterY())) {
					count++;
				}
			}
		}
		return count;
	}

	private int widthOf(List<Integer> line) {
		int width = -BETWEEN;
		for (int node : line) {
			width += sizes.get(node).width + BETWEEN;
		}
		return width;
	}

	/** Orders the inputs and the residents by where their parents and children are, and keeps the order with the fewest crossings. */
	private void uncross(TreeMap<Integer, List<Integer>> rows) {
		double[] at = new double[row.length];
		number(rows, at);
		TreeMap<Integer, List<Integer>> best = copy(rows);
		int fewest = crossings(at);
		for (int sweep = 0; sweep < 2 * SWEEPS && fewest > 0; sweep++) {
			boolean down = sweep % 2 == 0;
			for (int r : down ? rows.keySet() : rows.descendingKeySet()) {
				if (r >= INPUTS) {
					double[] mean = new double[row.length];
					for (int node : rows.get(r)) {
						mean[node] = meanOf(node, down, at);
					}
					rows.get(r).sort(Comparator.comparingDouble(node -> mean[node]));
					number(rows, at);
				}
			}
			int now = crossings(at);
			if (now < fewest) {
				fewest = now;
				best = copy(rows);
			}
		}
		rows.putAll(best);
	}

	private double meanOf(int node, boolean ofParents, double[] at) {
		double sum = 0;
		int count = 0;
		for (int[] arc : arcs) {
			if (arc[ofParents ? 1 : 0] == node) {
				sum += at[arc[ofParents ? 0 : 1]];
				count++;
			}
		}
		return count == 0 ? at[node] : sum / count;
	}

	/** Gives each node its place in its row, from 0 to 1, so that rows of different lengths compare. */
	private static void number(TreeMap<Integer, List<Integer>> rows, double[] at) {
		for (List<Integer> nodes : rows.values()) {
			for (int i = 0; i < nodes.size(); i++) {
				at[nodes.get(i)] = (i + 0.5) / nodes.size();
			}
		}
	}

	private int crossings(double[] at) {
		int count = 0;
		for (int i = 0; i < arcs.size(); i++) {
			for (int k = i + 1; k < arcs.size(); k++) {
				int[] one = arcs.get(i), two = arcs.get(k);
				if (row[one[0]] == row[two[0]] && row[one[1]] == row[two[1]]
						&& (at[one[0]] - at[two[0]]) * (at[one[1]] - at[two[1]]) < 0) {
					count++;
				}
			}
		}
		return count;
	}

	private static TreeMap<Integer, List<Integer>> copy(TreeMap<Integer, List<Integer>> rows) {
		TreeMap<Integer, List<Integer>> copy = new TreeMap<>();
		rows.forEach((r, nodes) -> copy.put(r, new ArrayList<>(nodes)));
		return copy;
	}
}
