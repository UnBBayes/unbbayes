package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.learning.AlgorithmController;
import unbbayes.learning.StructureConstraints;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * The two shapes of a classifier whose clues may depend on each other. In both, what is predicted is a parent of every
 * clue.
 */
public final class ClassifierShape {

	private ClassifierShape() {
	}

	/**
	 * <i>As the data say</i> (BAN): what to give a {@link LearningRequest} as knowledge, so that the chosen method finds
	 * the arcs between the clues.
	 */
	public static StructureConstraints asTheDataSay(String predicted, List<String> clues) {
		StructureConstraints knowledge = new StructureConstraints();
		for (String clue : clues) {
			knowledge.require(predicted, clue).forbid(clue, predicted);
		}
		return knowledge;
	}

	/**
	 * Makes a request learn exactly the shape of <i>Each on at most one other</i> (TAN): an arc from what is predicted
	 * to each clue, the arcs of {@link #tree(LearningData, String, List)} and no other.
	 *
	 * @param request : a request for what is predicted and the clues
	 * @return the same request
	 * @throws IllegalStateException as {@link #tree(LearningData, String, List)} does
	 */
	public static LearningRequest.Builder onAtMostOneOther(LearningRequest.Builder request, String predicted) {
		LearningRequest asked = request.build();
		List<String> clues = new ArrayList<String>(asked.getVariables());
		clues.remove(predicted);
		Map<String, String> parents = tree(asked.getData(), predicted, clues);
		StructureConstraints knowledge = asTheDataSay(predicted, clues);
		for (String from : clues) {
			for (String to : clues) {
				if (from.equals(parents.get(to))) {
					knowledge.require(from, to);
				} else if (!from.equals(to)) {
					knowledge.forbid(from, to);
				}
			}
		}
		// K2 goes through the variables in an order, which has to put each one after what it depends on
		Set<String> order = new LinkedHashSet<String>();
		order.add(predicted);
		while (order.size() <= clues.size()) {
			for (String clue : clues) {
				if (!parents.containsKey(clue) || order.contains(parents.get(clue))) {
					order.add(clue);
				}
			}
		}
		return request.method(LearningMethod.K2).knowledge(knowledge).order(new ArrayList<String>(order))
				.resamples(0);
	}

	/**
	 * @return how many rows have a value of what is predicted and miss one of a clue: {@link #tree} doesn't use them
	 */
	public static int rowsNotForTree(LearningData data, String predicted, List<String> clues) {
		int of = data.indexOf(predicted), left = 0;
		int[] columns = new int[clues.size()];
		for (int c = 0; c < columns.length; c++) {
			columns[c] = data.indexOf(clues.get(c));
		}
		for (int r = 0; r < data.getRowCount(); r++) {
			for (int c = 0; data.state(r, of) >= 0 && c < columns.length; c++) {
				if (data.state(r, columns[c]) < 0) {
					left++;
					break;
				}
			}
		}
		return left;
	}

	/**
	 * <i>Each on at most one other</i> (TAN): the tree that joins the clues that tell most about each other once what is
	 * predicted is known. A row with no value in one of these columns is left out of the choice.
	 *
	 * @return for each clue that depends on another one, that other one; the arcs from what is predicted are not listed
	 * @throws IllegalStateException if no row has a value in every one of the columns, the columns have so many values
	 *                               that a table of the old code would pass
	 *                               {@link LearningRequest#MOST_CELLS} cells, or there are more cases than an
	 *                               {@code int} holds
	 */
	public static Map<String, String> tree(LearningData data, String predicted, List<String> clues) {
		Map<String, String> parents = new LinkedHashMap<String, String>();
		if (clues.size() < 2) {
			return parents;
		}
		List<String> names = new ArrayList<String>();
		names.add(predicted);
		names.addAll(clues);
		List<Node> nodes = new ArrayList<Node>();
		int[] columns = new int[names.size()];
		for (int c = 0; c < columns.length; c++) {
			columns[c] = data.indexOf(names.get(c));
			LearningNode node = new LearningNode(names.get(c), c);
			node.setParticipa(true);
			node.removeStates();
			for (String state : data.getStates(names.get(c))) {
				node.appendState(state);
			}
			nodes.add(node);
		}
		// the old code fills a table for each pair of clues, and for what is predicted with each clue, and counts in int
		int most = 1, second = 1;
		for (String clue : clues) {
			int states = data.getStates(clue).size();
			if (states > most) {
				second = most;
				most = states;
			} else {
				second = Math.max(second, states);
			}
		}
		int classes = data.getStates(predicted).size();
		long cells = (long) classes * most * Math.max(second, classes);
		if (cells > LearningRequest.MOST_CELLS) {
			throw new IllegalStateException("The columns have too many values to be compared: a table of them has "
					+ cells + " cells, and the most is " + LearningRequest.MOST_CELLS);
		}
		List<int[]> rows = new ArrayList<int[]>();
		List<Integer> counts = new ArrayList<Integer>();
		for (int r = 0; r < data.getRowCount(); r++) {
			int[] row = new int[columns.length];
			boolean complete = true;
			for (int c = 0; c < columns.length; c++) {
				row[c] = data.state(r, columns[c]);
				complete &= row[c] >= 0;
			}
			if (complete) {
				rows.add(row);
				counts.add(data.getCount(r));
			}
		}
		if (rows.isEmpty()) {
			throw new IllegalStateException("No row has a value in every column of " + names);
		}
		long cases = 0;
		for (int count : counts) {
			cases += count;
		}
		// a smoothed count adds up to the cells of a table to the cases
		if (cases > Integer.MAX_VALUE - cells) {
			throw new IllegalStateException("Too many cases to compare the clues with: " + cases);
		}
		int[] repeats = new int[counts.size()];
		for (int r = 0; r < repeats.length; r++) {
			repeats[r] = counts.get(r);
		}
		new AlgorithmController(new ArrayList<Node>(nodes), rows.toArray(new int[0][]), repeats, rows.size(),
				new String[] { AlgorithmController.PARADIGMS.TreeAugmented.name(), "", "", "" }, data.hasCounts(), 0); // 0: the column of what is predicted
		for (Node node : nodes.subList(1, nodes.size())) {
			for (Node parent : node.getParents()) {
				if (parent != nodes.get(0)) {
					parents.put(node.getName(), parent.getName());
				}
			}
		}
		return parents;
	}
}
