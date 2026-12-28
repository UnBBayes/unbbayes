package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;

/**
 * A layered layout of a network, causes above effects (issue #1729), for {@code layout_network}.
 * It only computes positions; the action moves the nodes and records the undo step.
 * <p>
 * The steps, as in the Sugiyama method that the web editor's ELK layout also uses (#790):
 * <ol>
 * <li><b>Layers.</b> A node with no parent is on layer 0; any other node is one layer below its
 * lowest parent: {@code layer(n) = 1 + max(layer(p))} over its parents {@code p} (the longest
 * path from a root). So every arc points down.</li>
 * <li><b>Order in a layer.</b> First by name, so the same network always gives the same layout.
 * Then a few sweeps by barycentre: going down, each node moves to the mean position of its
 * parents; going up, to the mean position of its children. This removes most arc crossings.</li>
 * <li><b>Coordinates.</b> Each layer is a row, centred on the widest one. Every node gets a box as
 * large as it is ever painted: its edit-mode size or its compiled belief card
 * ({@link NodeCardSize#width(int)} by {@link NodeCardSize#height(int)}, the canvas's own formula), whichever is larger,
 * with {@link #NODE_SPACING} between boxes in a row and {@link #LAYER_SPACING} between rows, so no
 * two nodes overlap before or after the network compiles (issue #2046).</li>
 * </ol>
 * Positions are top-left corners, as {@link Node#getPosition()} is on the editor canvas
 * ({@code GraphPane.createNode} puts the shape's corner there) and as {@code move_node} sets it.
 * The compiled card keeps that corner and grows right and down, so the box starts there too.
 */
final class LayeredLayout {

	/** Space between boxes in a row, and between rows, in pixels (as the web editor's layout). */
	static final double NODE_SPACING = 40;
	static final double LAYER_SPACING = 60;
	/** The top-left corner of the layout, in pixels. */
	static final double MARGIN = 40;
	/** How many down-and-up barycentre sweeps to run. */
	private static final int SWEEPS = 4;

	private LayeredLayout() {
	}

	/**
	 * The new top-left corner of every node, in the order given.
	 *
	 * @param nodes the network's nodes; arcs to nodes not in the list are ignored
	 * @return each node's top-left corner, {x, y}
	 */
	static Map<Node, double[]> positions(List<Node> nodes) {
		Map<Node, Integer> layer = layers(nodes);
		List<List<Node>> rows = new ArrayList<List<Node>>();
		for (Node node : sortedByName(nodes)) {
			int at = layer.get(node);
			while (rows.size() <= at) {
				rows.add(new ArrayList<Node>());
			}
			rows.get(at).add(node);
		}
		order(rows, layer);
		return coordinates(rows, nodes);
	}

	/**
	 * Each node's layer: 0 for a node without parents, else one more than its lowest parent's.
	 * Nodes left on a cycle (a Bayesian network has none) go one layer below all the others.
	 */
	static Map<Node, Integer> layers(List<Node> nodes) {
		Map<Node, Integer> ret = new IdentityHashMap<Node, Integer>();
		Map<Node, Boolean> known = new IdentityHashMap<Node, Boolean>();
		for (Node node : nodes) {
			known.put(node, Boolean.TRUE);
		}
		// Kahn's algorithm: a node is placed once every parent of it in the list has been
		Map<Node, Integer> waiting = new IdentityHashMap<Node, Integer>();
		List<Node> ready = new ArrayList<Node>();
		for (Node node : sortedByName(nodes)) {
			int count = 0;
			for (Node parent : node.getParents()) {
				if (known.containsKey(parent) && parent != node) {
					count++;
				}
			}
			waiting.put(node, count);
			if (count == 0) {
				ready.add(node);
				ret.put(node, 0);
			}
		}
		int deepest = 0;
		for (int i = 0; i < ready.size(); i++) {
			Node node = ready.get(i);
			for (Node child : node.getChildren()) {
				if (!known.containsKey(child) || child == node || waiting.get(child) == 0) {
					continue;
				}
				int below = ret.get(node) + 1;
				Integer now = ret.get(child);
				ret.put(child, now == null ? below : Math.max(now, below));
				deepest = Math.max(deepest, ret.get(child));
				int left = waiting.get(child) - 1;
				waiting.put(child, left);
				if (left == 0) {
					ready.add(child);
				}
			}
		}
		for (Node node : nodes) {
			if (waiting.get(node) > 0) {
				ret.put(node, deepest + 1); // on a cycle: never ready
			}
		}
		return ret;
	}

	/** Barycentre sweeps: down by parents, then up by children, {@link #SWEEPS} times. */
	private static void order(List<List<Node>> rows, Map<Node, Integer> layer) {
		for (int sweep = 0; sweep < SWEEPS; sweep++) {
			for (int i = 1; i < rows.size(); i++) {
				sortByMean(rows.get(i), rows, layer, true);
			}
			for (int i = rows.size() - 2; i >= 0; i--) {
				sortByMean(rows.get(i), rows, layer, false);
			}
		}
	}

	/**
	 * Sorts {@code row} by the mean relative position of each node's parents (or children) in
	 * their own rows. A node with none keeps its place; the sort is stable, so ties keep the
	 * order they had.
	 */
	private static void sortByMean(List<Node> row, List<List<Node>> rows, Map<Node, Integer> layer,
			boolean byParents) {
		final Map<Node, Double> key = new IdentityHashMap<Node, Double>();
		for (int i = 0; i < row.size(); i++) {
			Node node = row.get(i);
			double sum = 0;
			int count = 0;
			for (Node other : byParents ? node.getParents() : node.getChildren()) {
				Integer at = layer.get(other);
				if (at == null || other == node) {
					continue;
				}
				List<Node> its = rows.get(at);
				// the middle of its slot, as a share of its row's width, so rows of any length compare
				sum += (its.indexOf(other) + 0.5) / its.size();
				count++;
			}
			key.put(node, count == 0 ? (i + 0.5) / row.size() : sum / count);
		}
		Collections.sort(row, new Comparator<Node>() {
			@Override
			public int compare(Node a, Node b) {
				return Double.compare(key.get(a), key.get(b));
			}
		});
	}

	/**
	 * Rows to top-left corners: each row centred on the widest, rows stacked from the top margin,
	 * each row as tall as its tallest box, so a tall card pushes the next row down.
	 */
	private static Map<Node, double[]> coordinates(List<List<Node>> rows, List<Node> nodes) {
		double widest = 0;
		for (List<Node> row : rows) {
			widest = Math.max(widest, rowWidth(row));
		}
		Map<Node, double[]> placed = new IdentityHashMap<Node, double[]>();
		double top = MARGIN;
		for (List<Node> row : rows) {
			double height = 0;
			for (Node node : row) {
				height = Math.max(height, boxHeight(node));
			}
			double left = MARGIN + (widest - rowWidth(row)) / 2;
			for (Node node : row) {
				double width = boxWidth(node);
				placed.put(node, new double[] { left, top });
				left += width + NODE_SPACING;
			}
			top += height + LAYER_SPACING;
		}
		// in the caller's order, so the moves (and their inverse) are listed predictably
		Map<Node, double[]> ret = new LinkedHashMap<Node, double[]>();
		for (Node node : nodes) {
			ret.put(node, placed.get(node));
		}
		return ret;
	}

	private static double rowWidth(List<Node> row) {
		double ret = 0;
		for (Node node : row) {
			ret += boxWidth(node);
		}
		return ret + NODE_SPACING * Math.max(0, row.size() - 1);
	}

	/**
	 * The width a node takes on the canvas: its edit-mode width, or its compiled card's, whichever
	 * is larger. The card is never narrower than the node, so that is the card's width.
	 */
	static double boxWidth(Node node) {
		return Math.max(node.getWidth(), NodeCardSize.width(node.getWidth()));
	}

	/**
	 * The height a node takes on the canvas: its edit-mode height, or the height of its compiled
	 * card with one row per state, whichever is larger. The card of a number has a picture instead of rows.
	 */
	static double boxHeight(Node node) {
		return Math.max(node.getHeight(), NumericNodes.isNumber(node) ? NodeCardSize.NUMBER_HEIGHT : NodeCardSize.height(node.getStatesSize()));
	}

	private static List<Node> sortedByName(List<Node> nodes) {
		List<Node> ret = new ArrayList<Node>(nodes);
		Collections.sort(ret, new Comparator<Node>() {
			@Override
			public int compare(Node a, Node b) {
				return String.valueOf(a.getName()).compareTo(String.valueOf(b.getName()));
			}
		});
		return ret;
	}
}
