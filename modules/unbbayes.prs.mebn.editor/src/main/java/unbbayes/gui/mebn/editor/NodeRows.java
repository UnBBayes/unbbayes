package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/**
 * Puts the nodes of an MFrag in centred rows, from the top: variables, context nodes, input nodes, resident nodes (#2878). A
 * resident node goes below its lowest resident parent, so that every arc points down.
 */
final class NodeRows {

	/** The rows by kind; residents take this one and those below it. */
	static final int VARIABLES = 0, CONTEXT = 1, INPUTS = 2, RESIDENTS = 3;

	private static final int BETWEEN = 24, BELOW = 32, BELOW_WITH_ARCS = 40, MARGIN = 40, SWEEPS = 4;

	private final List<Dimension> sizes;
	private final int[] row;
	private final List<int[]> arcs;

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
		return new NodeRows(sizes, kinds, arcs).places(width);
	}

	private List<Rectangle> places(int width) {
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
				if (line.size() > 1 && row[node] < RESIDENTS && widthOf(line) + 2 * MARGIN > width) {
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
		return Arrays.asList(places);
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
