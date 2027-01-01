package unbbayes.learning.api;

import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import org.apache.commons.csv.CSVRecord;

import unbbayes.learning.LearnedFromFileNote;
import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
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

	private ClueScores(LearningData data, String predicted, List<String> chosen) {
		this.data = data;
		this.predicted = predicted;
		scores = areScores(data, predicted);
		for (String name : chosen) {
			data.getStates(name); // refuses a name that isn't there
			if (!name.equals(predicted)) {
				clues.add(name);
			}
		}
		// each state is read as a number once, not once in every row: a large file is read again at each tick on a page
		int[] columns = new int[clues.size()];
		boolean[][] bad = new boolean[columns.length][];
		for (int c = 0; c < columns.length; c++) {
			columns[c] = data.indexOf(clues.get(c));
			List<String> states = data.getStates(clues.get(c));
			bad[c] = new boolean[states.size()];
			for (int s = 0; s < bad[c].length; s++) {
				bad[c][s] = Double.isNaN(score(states.get(s)));
			}
		}
		// by row, as a person reads the file, so the ones kept are the first
		for (int row = 0; row < data.getRowCount(); row++) {
			for (int c = 0; c < columns.length; c++) {
				int state = data.state(row, columns[c]);
				if (state < 0 || bad[c][state]) {
					badCellCount++;
					if (badCells.size() < MOST_BAD_CELLS) {
						badCells.add(new Cell(row, clues.get(c), state < 0 ? "" : data.getStates(clues.get(c)).get(state)));
					}
				}
			}
		}
	}

	/**
	 * What {@link #areScores()} answers, without reading the cells: this is asked of any file, and from a screen.
	 *
	 * @param data      the data of the file
	 * @param predicted the column that says what to predict; the others are the clues
	 * @return whether the clues are scores: more than half of each clue's cases are numbers from 0 to 1, and at least
	 *         one is neither 0 nor 1
	 * @throws IllegalArgumentException if there is no such column
	 */
	public static boolean areScores(LearningData data, String predicted) {
		return areScores(data, predicted, data.getNames());
	}

	/** As {@link #areScores(LearningData, String)}, judging only these columns as clues. */
	public static boolean areScores(LearningData data, String predicted, List<String> clues) {
		data.getStates(predicted); // refuses a name that isn't there
		boolean any = false;
		boolean between = false; // columns of only 0 and 1 are states, not scores
		for (String name : clues) {
			if (name.equals(predicted)) {
				continue;
			}
			any = true;
			if (!isMostlyScores(data, name)) {
				return false;
			}
			between |= hasScoreBetween(data, name);
		}
		return any && between;
	}

	/** @return whether most of a column's cells are numbers from 0 to 1, so it can be a clue read as a score */
	public static boolean holdsScores(LearningData data, String column) {
		return isMostlyScores(data, column);
	}

	/** @return whether a column by itself looks like scores, so it isn't what a person would predict */
	public static boolean isScoreColumn(LearningData data, String column) {
		return isMostlyScores(data, column) && hasScoreBetween(data, column);
	}

	private static boolean isMostlyScores(LearningData data, String column) {
		List<String> states = data.getStates(column);
		long[] cases = data.getStateCounts(column);
		long good = 0;
		for (int s = 0; s < cases.length; s++) {
			good += Double.isNaN(score(states.get(s))) ? 0 : cases[s];
		}
		return 2 * good > data.getCaseCount();
	}

	private static boolean hasScoreBetween(LearningData data, String column) {
		return data.getStates(column).stream().mapToDouble(ClueScores::score).anyMatch(s -> s > 0 && s < 1);
	}

	/**
	 * @param data      the data of the file
	 * @param predicted the column that says what to predict; the others are the clues
	 * @throws IllegalArgumentException if there is no such column
	 */
	public static ClueScores of(LearningData data, String predicted) {
		List<String> others = new ArrayList<String>(data.getNames());
		others.remove(predicted);
		return new ClueScores(data, predicted, others);
	}

	/** As {@link #of(LearningData, String)}, with only these columns as clues, in this order. */
	public static ClueScores of(LearningData data, String predicted, List<String> clues) {
		return new ClueScores(data, predicted, clues);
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

	/** @return what {@link #areScores(LearningData, String)} answers */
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

	/** A trained network, and how many rows it was not trained with. */
	public static final class Trained {
		private final ProbabilisticNetwork network;
		private final long rowsLeftOut;

		private Trained(ProbabilisticNetwork network, long rowsLeftOut) {
			this.network = network;
			this.rowsLeftOut = rowsLeftOut;
		}

		public ProbabilisticNetwork getNetwork() {
			return network;
		}

		/** @return how many cases have no value in the column to predict, so they teach nothing */
		public long getRowsLeftOut() {
			return rowsLeftOut;
		}
	}

	/**
	 * The network of {@link #createNetwork()}, trained by Virtual Evidence Learning with the data as they were read:
	 * any separator the reader takes, rows counted as often as they occur, and columns whose names differ only in
	 * capitals kept apart. A clue's cell that isn't a number from 0 to 1 is left out, and the rest of its row is used.
	 *
	 * @throws IllegalStateException if no row has a value in the column to predict, or there are more cases than
	 *                               {@link Integer#MAX_VALUE}
	 */
	public Trained train() {
		ProbabilisticNetwork network = createNetwork();
		List<String> columns = new ArrayList<String>();
		columns.add(predicted);
		columns.addAll(clues);
		// the trainer finds a column's node by name without regard to capitals: numbers can't be mistaken
		// a stand-in that a column is named, even in other capitals, would take that column's place in the network
		String prefix = "c";
		while (startsAny(columns, prefix)) {
			prefix += "_";
		}
		List<String> stand = new ArrayList<String>();
		for (int i = 0; i < columns.size(); i++) {
			stand.add(prefix + i);
		}
		List<Node> nodes = new ArrayList<Node>();
		for (String column : columns) {
			nodes.add(network.getNode(column));
		}
		for (int i = 0; i < nodes.size(); i++) {
			nodes.get(i).setName(stand.get(i));
		}
		StringBuilder text = new StringBuilder(String.join(",", stand)).append('\n');
		// one line for each row, however many cases it stands for
		final List<Integer> weights = new ArrayList<Integer>();
		long leftOut = 0, used = 0;
		for (int row = 0; row < data.getRowCount(); row++) {
			if (!data.getValue(row, predicted).isPresent()) {
				leftOut += data.getCount(row);
				continue;
			}
			for (int i = 0; i < columns.size(); i++) {
				text.append(i == 0 ? "\"" : ",\"").append(data.getValue(row, columns.get(i)).orElse("").replace("\"", "\"\""))
						.append('"');
			}
			text.append('\n');
			weights.add(data.getCount(row));
			used += data.getCount(row);
		}
		if (used == 0) {
			throw new IllegalStateException("No row has a value in the column to predict, " + predicted);
		}
		if (used > Integer.MAX_VALUE) {
			throw new IllegalStateException("Too many cases to train with: " + used);
		}
		CSVLikelihoodEvidenceParameterLearning trainer = new CSVLikelihoodEvidenceParameterLearning() {
			private final Iterator<Integer> next = weights.iterator();

			@Override
			protected int getRecordWeight(CSVRecord record) {
				return next.next(); // the rows are read in their order
			}

			@Override
			protected void skipCell(CSVRecord record, int column, ProbabilisticNode node, Exception cause) {
				// getBadCells() has them, with the columns' own names and the rows' own numbers
			}
		};
		trainer.setNet(network);
		// in the charset that the trainer reads with
		trainer.setData(new ByteArrayInputStream(text.toString().getBytes(Charset.defaultCharset())));
		trainer.run();
		for (int i = 0; i < nodes.size(); i++) {
			nodes.get(i).setName(columns.get(i));
		}
		// what the trainer noted has the numbers; the network must name the columns of the file
		network.removeProperty(LearnedFromFileNote.PROPERTY);
		LearnedFromFileNote.write(network, columns);
		return new Trained(network, leftOut);
	}

	private static boolean startsAny(List<String> names, String prefix) {
		for (String name : names) {
			if (name.regionMatches(true, 0, prefix, 0, prefix.length())) {
				return true;
			}
		}
		return false;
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
