package unbbayes.gui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import unbbayes.actions.CaseLines;
import unbbayes.actions.NumericNodes;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;

/**
 * Short names for the steps of a number, for headings where the names of its states have too many digits: <i>46 to 51</i> and not
 * <i>46.17643821..50.81402175</i> (issue #2804).
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class StepNames {

	/** a value with this many digits or fewer is short already, so it stays as it is */
	private static final int SHORT = 4;

	private StepNames() {
	}

	/** @return the name of each state for a heading; for a node that isn't a number, its own names */
	public static List<String> of(Node node) {
		BinEdges edges = NumericNodes.isNumber(node) ? ((ProbabilisticNode) node).getNumericPart().getEdges() : null;
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			names.add(edges == null || edges.getBinCount() != node.getStatesSize() ? node.getStateAt(i) : name(edges, i));
		}
		return names;
	}

	private static String name(BinEdges edges, int step) {
		if (edges.getType().isWhole()) { // both ends count
			double first = edges.getEdge(step);
			double last = edges.getEdge(step + 1) - 1;
			return Double.isInfinite(first) || Double.isInfinite(last) ? between(first, write(first), last, write(last + 1))
					: first >= last ? write(first) : between(first, write(first), last, write(last));
		}
		return between(edges.getEdge(step), rounded(edges, step), edges.getEdge(step + 1), rounded(edges, step + 1));
	}

	private static String between(double low, String from, double high, String to) {
		return Double.isInfinite(low) ? Double.isInfinite(high) ? DistributionPanel.word("limitsAny") : DistributionPanel.word("limitsBelow") + " " + to
				: Double.isInfinite(high) ? GraphPane.text("limitsFrom", from) : GraphPane.text("limitsTo", from) + " " + to;
	}

	/**
	 * @return the end with as few digits as tell it from the ends beside it: less than a tenth of a step away from where it is. An end
	 *         that somebody typed, as a limit or for the scale, stays as it is; so does one with no other end beside it, because there is
	 *         no step to measure with.
	 */
	private static String rounded(BinEdges edges, int end) {
		double value = edges.getEdge(end);
		if (edges.getOrigin(end) != BinEdges.Origin.AUTOMATIC
				|| new BigDecimal(String.valueOf(value)).stripTrailingZeros().precision() <= SHORT) {
			return write(value);
		}
		double step = Math.min(end == 0 ? Double.POSITIVE_INFINITY : value - edges.getEdge(end - 1),
				end == edges.getBinCount() ? Double.POSITIVE_INFINITY : edges.getEdge(end + 1) - value);
		if (Double.isInfinite(step)) {
			return write(value);
		}
		BigDecimal exact = new BigDecimal(value);
		for (int places = 0; places < 17; places++) {
			BigDecimal round = exact.setScale(places, RoundingMode.HALF_EVEN);
			if (Math.abs(round.doubleValue() - value) < step / 10) {
				return write(round.doubleValue());
			}
		}
		return write(value);
	}

	private static String write(double value) {
		return CaseLines.write(value, Locale.getDefault());
	}
}
