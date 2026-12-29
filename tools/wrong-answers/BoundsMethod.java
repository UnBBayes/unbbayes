import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.Node;
import unbbayes.prs.bn.BoundsRefusedException;
import unbbayes.prs.bn.BoundsResult;
import unbbayes.prs.bn.PosteriorBounds;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.RowRanges;

/**
 * The lowest and highest probabilities from ranges of table rows ({@code PosteriorBounds}, #2587). For each node without a finding,
 * what is shown is its lower numbers, then its upper ones. The right numbers are the extremes over every corner of every range, each
 * added up by {@link RandomCase}. The ranges follow from the numbers of the row, so a changed table has other ranges.
 * <p>
 * {@code outer}: no corner is tried one by one, and the bounds must only contain the right ones.
 */
final class BoundsMethod extends UnBBayesMethod {

	/** As many combinations of corners as are added up here, for one network. */
	private static final int MOST = 1500;

	private final boolean isOuter;
	private final Map<Integer, Integer> findings = new LinkedHashMap<>();

	/** A range may give a state a probability where the table has 0. Then findings that the table excludes are possible. */
	private final boolean opensZeros;

	BoundsMethod(boolean isOuter, boolean opensZeros) {
		super("bounds" + (isOuter ? "-outer" : "") + (opensZeros ? "-over-zeros" : ""));
		this.isOuter = isOuter;
		this.opensZeros = opensZeros;
	}

	/** A ranged row: its corners, and its ends as they are given to UnBBayes. */
	private static final class Row {
		int node;
		int column;
		boolean isFirstOnly;
		double[] low;
		double[] high;
		final List<double[]> corners = new ArrayList<>();
	}

	private List<Row> ranged(RandomCase of) {
		List<Row> ret = new ArrayList<>();
		long combinations = 1;
		for (int node = 0; node < of.states.length; node++) {
			int k = of.states[node];
			for (int column = 0; column < of.tables[node].length; column += k) {
				float[] point = Arrays.copyOfRange(of.tables[node], column, column + k);
				Random random = new Random(Arrays.hashCode(point) * 31L + node * 1009L + column);
				int rows = 0;
				for (float[] table : of.tables) {
					rows += table.length / 2;
				}
				if (random.nextInt(Math.max(1, rows / 5)) != 0) {
					continue;
				}
				Row row = new Row();
				row.node = node;
				row.column = column;
				row.isFirstOnly = random.nextInt(3) == 0;
				if (!opensZeros && point[0] == 1) {
					row.isFirstOnly = false; // the other states would share the rest, where the table has 0
				}
				int shape = random.nextInt(6); // 0 a point of the table's own, 1 a range beside the table's numbers, else around them
				double width = shape == 0 ? 0 : random.nextInt(4) == 0 ? 1 : 0.3 * random.nextDouble();
				double[] middle = new double[k];
				double sum = 0;
				for (int s = 0; s < k; s++) {
					middle[s] = shape == 1 && (opensZeros || point[s] > 0) ? random.nextDouble() : point[s];
					sum += middle[s];
				}
				int ends = row.isFirstOnly ? 1 : k;
				row.low = new double[ends];
				row.high = new double[ends];
				for (int s = 0; s < ends; s++) {
					double m = middle[s] / sum;
					row.low[s] = Math.max(0, m - width * random.nextDouble());
					row.high[s] = Math.min(1, m + width * random.nextDouble());
					if (point[s] == 0 && !opensZeros) {
						row.low[s] = row.high[s] = 0;
					}
				}
				corners(row, point);
				if (row.corners.isEmpty() || combinations * row.corners.size() > MOST) {
					continue;
				}
				combinations *= row.corners.size();
				ret.add(row);
			}
		}
		return ret;
	}

	private static void corners(Row row, float[] point) {
		int k = point.length;
		if (row.isFirstOnly) {
			// the other states keep their proportions, or share the rest if the table gives them nothing
			double rest = 0;
			for (int s = 1; s < k; s++) {
				rest += point[s];
			}
			for (double first : new double[] { row.low[0], row.high[0] }) {
				double[] corner = new double[k];
				corner[0] = first;
				for (int s = 1; s < k; s++) {
					corner[s] = rest > 0 ? (1 - first) * point[s] / rest : (1 - first) / (k - 1);
				}
				add(row.corners, corner);
			}
			return;
		}
		// every state but one at one of its ends, and the last one takes what is left
		for (int free = 0; free < k; free++) {
			for (int bits = 0; bits < 1 << (k - 1); bits++) {
				double[] corner = new double[k];
				double sum = 0;
				for (int s = 0, b = 0; s < k; s++) {
					if (s != free) {
						corner[s] = (bits >> b++ & 1) == 1 ? row.high[s] : row.low[s];
						sum += corner[s];
					}
				}
				corner[free] = 1 - sum;
				if (corner[free] >= row.low[free] - 1e-12 && corner[free] <= row.high[free] + 1e-12) {
					corner[free] = Math.max(0, corner[free]);
					add(row.corners, corner);
				}
			}
		}
	}

	private static void add(List<double[]> corners, double[] corner) {
		for (double[] other : corners) {
			boolean isSame = true;
			for (int s = 0; s < corner.length; s++) {
				isSame &= Math.abs(corner[s] - other[s]) <= 1e-9;
			}
			if (isSame) {
				return;
			}
		}
		corners.add(corner);
	}

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		RandomCase.Answer ret = new RandomCase.Answer();
		ret.total = now.answer(evidence).total;
		if (ret.total == 0) {
			return ret;
		}
		List<Row> rows = ranged(now);
		int n = now.states.length;
		double[][] lowest = new double[n][];
		double[][] highest = new double[n][];
		for (int i = 0; i < n; i++) {
			lowest[i] = new double[now.states[i]];
			highest[i] = new double[now.states[i]];
			Arrays.fill(lowest[i], 1);
		}
		RandomCase corner = now.copy();
		int[] pick = new int[rows.size()];
		boolean isMore = true;
		boolean isAlwaysPossible = true;
		while (isMore) {
			for (int i = 0; i < rows.size(); i++) {
				Row row = rows.get(i);
				for (int s = 0; s < now.states[row.node]; s++) {
					corner.tables[row.node][row.column + s] = (float) row.corners.get(pick[i])[s];
				}
			}
			RandomCase.Answer answer = corner.answer(evidence);
			isAlwaysPossible &= answer.total > 0;
			for (int i = 0; answer.total > 0 && i < n; i++) {
				for (int s = 0; s < now.states[i]; s++) {
					lowest[i][s] = Math.min(lowest[i][s], answer.probabilities[i][s]);
					highest[i][s] = Math.max(highest[i][s], answer.probabilities[i][s]);
				}
			}
			isMore = false;
			for (int i = 0; i < pick.length; i++) {
				if (++pick[i] < rows.get(i).corners.size()) {
					isMore = true;
					break;
				}
				pick[i] = 0;
			}
		}
		ret.probabilities = new double[n][];
		for (int i = 0; i < n; i++) {
			ret.probabilities[i] = new double[2 * now.states[i]];
			for (int s = 0; s < now.states[i]; s++) {
				boolean isAsked = evidence[i] == null && isAlwaysPossible;
				ret.probabilities[i][s] = isAsked ? lowest[i][s] : NOT_JUDGED;
				ret.probabilities[i][now.states[i] + s] = isAsked ? highest[i][s] : NOT_JUDGED;
			}
		}
		return ret;
	}

	@Override
	public boolean takes(Kind kind) {
		return kind == Kind.STATE;
	}

	@Override
	public boolean has(Situation situation) {
		return situation != Situation.EARLY && situation != Situation.NOT && situation != Situation.UNCERTAIN && situation != Situation.NEW_PROBABILITIES
				&& !(opensZeros && situation == Situation.CONTRADICTION);
	}

	@Override
	protected void compile() {
		findings.clear();
	}

	@Override
	protected void compileAgain() {
		findings.clear();
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) {
		findings.put(node, state);
	}

	@Override
	public void takeBack(int node) {
		findings.remove(node);
	}

	@Override
	public void clear() {
		findings.clear();
	}

	private RowRanges ranges() {
		RowRanges.Builder builder = RowRanges.builder();
		for (Row row : ranged(of)) {
			// UnBBayes's own number of the row, found by the states of the parents
			PotentialTable table = node(row.node).getProbabilityFunction();
			int[] states = new int[table.variableCount() - 1];
			int rest = row.column / of.states[row.node];
			for (int parent : of.parents[row.node]) {
				states[table.indexOfVariable(variable(parent)) - 1] = rest % of.states[parent];
				rest /= of.states[parent];
			}
			int number = RowRanges.rowOf(node(row.node), states);
			if (row.isFirstOnly) {
				builder.firstState(node(row.node), number, row.low[0], row.high[0]);
			} else {
				builder.perState(node(row.node), number, row.low, row.high);
			}
		}
		return builder.build();
	}

	@Override
	public Shown calculate(long samples) throws Refused {
		Map<ProbabilisticNode, Integer> evidence = new LinkedHashMap<>();
		findings.forEach((node, state) -> evidence.put(node(node), state));
		RowRanges ranges = ranges();
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[2 * of.states[i]];
			Arrays.fill(ret[i], LEFT_OUT); // a node with a finding is not asked about
			if (findings.containsKey(i)) {
				continue;
			}
			try {
				BoundsResult bounds = isOuter ? PosteriorBounds.compute(network, node(i), evidence, ranges, 1) : PosteriorBounds.compute(network, node(i), evidence, ranges);
				for (int s = 0; s < of.states[i]; s++) {
					ret[i][s] = bounds.getLower(s);
					ret[i][of.states[i] + s] = bounds.getUpper(s);
				}
			} catch (BoundsRefusedException e) {
				if (e.getReason() != BoundsRefusedException.Reason.EVIDENCE_PROBABILITY_ZERO) {
					throw e;
				}
				// refused findings: right if they are impossible here, or with some corner (then nothing is judged)
				RandomCase.Evidence[] entered = entered();
				RandomCase.Answer right = right(of, entered);
				if (right.total == 0) {
					throw new Refused(e);
				}
				if (right.probabilities[i][0] != NOT_JUDGED) {
					System.out.println("bounds: refused although every corner allows the findings, N" + i);
				}
			}
		}
		if (isOuter) {
			// a bound that contains the right one counts as right
			RandomCase.Answer right = right(of, entered());
			for (int i = 0; right.probabilities != null && i < ret.length; i++) {
				for (int s = 0; s < of.states[i] && ret[i][s] != LEFT_OUT; s++) {
					if (ret[i][s] <= right.probabilities[i][s] + 1e-5) {
						ret[i][s] = right.probabilities[i][s];
					}
					if (ret[i][of.states[i] + s] >= right.probabilities[i][of.states[i] + s] - 1e-5) {
						ret[i][of.states[i] + s] = right.probabilities[i][of.states[i] + s];
					}
				}
			}
		}
		return new Shown(ret, null, 0);
	}

	private RandomCase.Evidence[] entered() {
		RandomCase.Evidence[] ret = new RandomCase.Evidence[of.states.length];
		findings.forEach((node, state) -> {
			double[] numbers = new double[of.states[node]];
			numbers[state] = 1;
			ret[node] = new RandomCase.Evidence(numbers, false);
		});
		return ret;
	}

	@Override
	public String describe() {
		StringBuilder ret = new StringBuilder();
		for (Row row : ranged(of)) {
			ret.append("range N").append(row.node).append(" column ").append(row.column).append(row.isFirstOnly ? " first state " : " ")
					.append(Arrays.toString(row.low)).append(' ').append(Arrays.toString(row.high)).append('\n');
		}
		return ret.toString();
	}

	@Override
	public void saveAndOpen() throws Exception {
		super.saveAndOpen();
		findings.clear();
	}
}
