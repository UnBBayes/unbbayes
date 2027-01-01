package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.GraphLayoutUtil;

/**
 * A file of <i>scores</i>: one column says what to predict, and each other column, a clue, holds the chance from 0 to 1
 * that the clue is true in that row. This makes the network of clues from the file's header, which
 * <i>Virtual Evidence Learning</i> can then train (#3138).
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class ClueScores {

	/** The states of each clue's node; the first is the one a score is the chance of. */
	public static final String TRUE = "true", FALSE = "false";

	/** How many bad cells are kept to be shown; a file of states has one in every cell. */
	public static final int MOST_BAD_CELLS = 500;

	/** A cell of a clue that isn't a number from 0 to 1, and is left out of the learning. */
	public static final class Cell {
		private final int row;
		private final String clue;
		private final String text;

		private Cell(int row, String clue, String text) {
			this.row = row;
			this.clue = clue;
			this.text = text;
		}

		/** @return the row of the data, from 0 */
		public int getRow() {
			return row;
		}

		/** @return the column of the clue */
		public String getClue() {
			return clue;
		}

		/** @return what the cell says; empty where the value is missing */
		public String getText() {
			return text;
		}

		@Override
		public String toString() {
			return "row " + (row + 1) + ", " + clue + ": \"" + text + "\"";
		}
	}

	private final LearningData data;
	private final String predicted;
	private final List<String> clues = new ArrayList<String>();
	private final List<Cell> badCells = new ArrayList<Cell>();
	private final boolean scores;
	private long badCellCount;

	private ClueScores(LearningData data, String predicted) {
		this.data = data;
		this.predicted = predicted;
		data.getStates(predicted); // refuses a name that isn't there
		boolean mostly = true;
		boolean between = false; // columns of only 0 and 1 are states, not scores
		for (String name : data.getNames()) {
			if (!name.equals(predicted)) {
				clues.add(name);
			}
		}
		int[] good = new int[clues.size()];
		// by row, as a person reads the file, so the ones kept are the first
		for (int row = 0; row < data.getRowCount(); row++) {
			for (int c = 0; c < good.length; c++) {
				String name = clues.get(c);
				String text = data.getValue(row, name).orElse("");
				double score = score(text);
				if (Double.isNaN(score)) {
					badCellCount++;
					if (badCells.size() < MOST_BAD_CELLS) {
						badCells.add(new Cell(row, name, text));
					}
				} else {
					good[c]++;
					between |= score > 0 && score < 1;
				}
			}
		}
		for (int count : good) {
			mostly &= 2 * count > data.getRowCount();
		}
		scores = !clues.isEmpty() && mostly && between;
	}

	/**
	 * @param data      the data of the file
	 * @param predicted the column that says what to predict; the others are the clues
	 * @throws IllegalArgumentException if there is no such column
	 */
	public static ClueScores of(LearningData data, String predicted) {
		return new ClueScores(data, predicted);
	}

	/** @return the number from 0 to 1 that a cell holds, or NaN */
	private static double score(String text) {
		try {
			// as Virtual Evidence Learning reads it, so both leave out the same cells
			float score = Float.parseFloat(text);
			return score >= 0 && score <= 1 ? score : Double.NaN;
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	/**
	 * @return whether the clues are scores: more than half of each clue's cells are numbers from 0 to 1, and at least
	 *         one is neither 0 nor 1
	 */
	public boolean areScores() {
		return scores;
	}

	/** @return the names of the clues, in the order of the columns */
	public List<String> getClues() {
		return Collections.unmodifiableList(clues);
	}

	/** @return how many cells of the clues aren't numbers from 0 to 1 */
	public long getBadCellCount() {
		return badCellCount;
	}

	/** @return the first {@link #MOST_BAD_CELLS} of those cells, by row */
	public List<Cell> getBadCells() {
		return Collections.unmodifiableList(badCells);
	}

	/**
	 * @return a network with an arc from what is predicted to each clue. Every table is even: nothing is learned yet
	 */
	public ProbabilisticNetwork createNetwork() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("learned net");
		ProbabilisticNode target = node(predicted, data.getStates(predicted));
		network.addNode(target);
		for (String clue : clues) {
			ProbabilisticNode node = node(clue, java.util.Arrays.asList(TRUE, FALSE));
			network.addNode(node);
			try {
				network.addEdge(new Edge(target, node));
			} catch (InvalidParentException e) {
				throw new IllegalStateException(e); // a star has no circle
			}
			even(node);
		}
		even(target);
		new GraphLayoutUtil(network).doLayout();
		return network;
	}

	private static ProbabilisticNode node(String name, List<String> states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static void even(ProbabilisticNode node) {
		PotentialTable table = node.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, 1f / node.getStatesSize());
		}
	}
}
