package unbbayes.learning.api;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/**
 * An arc that could have been learned instead of another one, see {@link ReviewModel#getCompeting(LearnedArc)}.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class CompetingArc {

	private static final double NEARLY_THE_SAME = 0.95;

	private final String from;
	private final String to;
	private final double strength;
	private final long different;
	private final long compared;

	CompetingArc(String from, String to, double strength, long different, long compared) {
		this.from = from;
		this.to = to;
		this.strength = strength;
		this.different = different;
		this.compared = compared;
	}

	/** @param instead the starting variable of the arc that was learned */
	static CompetingArc of(String from, String to, double strength, LearningData data, String instead) {
		List<String> states = data.getStates(from), others = data.getStates(instead);
		boolean sameNames = new HashSet<String>(states).equals(new HashSet<String>(others));
		int size = Math.max(states.size(), others.size());
		long[][] together = new long[size][size];
		long compared = 0;
		for (int row = 0; row < data.getRowCount(); row++) {
			Optional<String> one = data.getValue(row, from), other = data.getValue(row, instead);
			if (one.isPresent() && other.isPresent()) {
				int at = (sameNames ? others : states).indexOf(one.get());
				together[at][others.indexOf(other.get())] += data.getCount(row);
				compared += data.getCount(row);
			}
		}
		long same = 0;
		if (sameNames) {
			for (int state = 0; state < size; state++) {
				same += together[state][state];
			}
		} else {
			same = mostInPairs(together);
		}
		return new CompetingArc(from, to, strength, compared - same, compared);
	}

	/**
	 * Pairs each row of a square table with its own column, so that the cells of the pairs add up to as much as possible
	 * (the Hungarian method).
	 *
	 * @return that sum
	 */
	static long mostInPairs(long[][] table) {
		int n = table.length;
		long[] ofRow = new long[n + 1], ofColumn = new long[n + 1];
		int[] rowOf = new int[n + 1], way = new int[n + 1]; // row and column 0 are only a start
		for (int row = 1; row <= n; row++) {
			rowOf[0] = row;
			int column = 0;
			long[] least = new long[n + 1];
			Arrays.fill(least, Long.MAX_VALUE);
			boolean[] used = new boolean[n + 1];
			do {
				used[column] = true;
				int at = rowOf[column], next = 0;
				long step = Long.MAX_VALUE;
				for (int j = 1; j <= n; j++) {
					if (!used[j]) {
						long cost = -table[at - 1][j - 1] - ofRow[at] - ofColumn[j];
						if (cost < least[j]) {
							least[j] = cost;
							way[j] = column;
						}
						if (least[j] < step) {
							step = least[j];
							next = j;
						}
					}
				}
				for (int j = 0; j <= n; j++) {
					if (used[j]) {
						ofRow[rowOf[j]] += step;
						ofColumn[j] -= step;
					} else {
						least[j] -= step;
					}
				}
				column = next;
			} while (rowOf[column] != 0);
			do {
				rowOf[column] = rowOf[way[column]];
				column = way[column];
			} while (column != 0);
		}
		long sum = 0;
		for (int j = 1; j <= n; j++) {
			sum += table[rowOf[j] - 1][j - 1];
		}
		return sum;
	}

	/** @return the variable that was left out as a parent */
	public String getFrom() {
		return from;
	}

	/** @return the variable that both arcs point to */
	public String getTo() {
		return to;
	}

	/** @return the share of the resamples that connected the two, in either direction, from 0 to 1 */
	public double getStrength() {
		return strength;
	}

	/**
	 * @return in how many cases the columns of the two starting variables differ. If their states have other names, such as
	 *         True and False in one and Present and Absent in the other, each state is first paired with one of the other
	 *         column, so that as few cases as possible differ
	 */
	public long getDifferentCases() {
		return different;
	}

	/** @return the number of cases where both starting variables have a value */
	public long getComparedCases() {
		return compared;
	}

	/** @return whether the two starting variables agree in at least 95% of those cases */
	public boolean isNearlyTheSame() {
		return compared > 0 && compared - different >= NEARLY_THE_SAME * compared;
	}

	@Override
	public String toString() {
		return from + " -> " + to + " (" + strength + "), different in " + different + " of " + compared;
	}
}
