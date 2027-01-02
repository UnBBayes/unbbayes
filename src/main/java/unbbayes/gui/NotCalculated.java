package unbbayes.gui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import unbbayes.actions.CaseLines;
import unbbayes.actions.NumericNodes;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericModelException.Reason;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.TableTooLargeException;

/**
 * Says to the user why a change was taken back: the table of a number, or of a node below it, couldn't be calculated from
 * its distribution (#4095). The engine's own message is for developers.
 */
final class NotCalculated {

	private NotCalculated() {
	}

	/**
	 * @param nodes the nodes of the network, also those that the change added
	 * @return what is wrong, in one line, and for some reasons a second line about what to do
	 */
	static String text(NumericModelException e, List<Node> nodes) {
		if (e instanceof TableTooLargeException) {
			return tooLarge((TableTooLargeException) e);
		}
		if (e instanceof NumericNodes.SameStateNamesException) {
			NumericNodes.SameStateNamesException same = (NumericNodes.SameStateNamesException) e;
			return GraphPane.text("statesWithOneName", same.getNode(), same.getUser());
		}
		String node = nodeOf(e, nodes);
		return e.getReason() == null || node.isEmpty() ? GraphPane.text("tableNotCalculated", node)
				: because(e.getReason(), node, e.getAbout());
	}

	private static String tooLarge(TableTooLargeException size) {
		NumberFormat format = NumberFormat.getInstance();
		format.setMaximumFractionDigits(1);
		String cells = format.format(size.getCells() / 1e6);
		String limit = format.format(size.getLimit() / 1e6);
		// the same number twice would say nothing
		return size.getLimit() < 1000000 || cells.equals(limit)
				? GraphPane.text("tableTooLarge", size.getNodeName(), format.format(size.getCells()), format.format(size.getLimit()))
				: GraphPane.text("tableTooLargeMillions", size.getNodeName(), cells, limit);
	}

	private static String because(Reason reason, String node, List<?> about) {
		switch (reason) {
		case VALUE_IN_BINS:
			return lines(GraphPane.text("notCalculated.VALUE_IN_BINS", about.get(0), node), onlyEnds(node, about.get(0)));
		case LIMIT_IN_BIN:
			return lines(GraphPane.text("notCalculated.LIMIT_IN_BIN", about.get(0), node, number(about.get(1))),
					onlyEnds(node, about.get(0)));
		case BINS_SUM:
			return lines(GraphPane.text("notCalculated.BINS_SUM", node), GraphPane.text("notCalculated.BINS_SUM.WAY", number(about.get(0))));
		case BINS_OUTSIDE:
			return lines(GraphPane.text("notCalculated.BINS_OUTSIDE", node), GraphPane.text("notCalculated.BINS_OUTSIDE.WAY"));
		case FAR_AWAY:
			double low = (Double) about.get(0);
			double high = (Double) about.get(1);
			String key = Double.isInfinite(low) ? "notCalculated.FAR_AWAY.BELOW" : Double.isInfinite(high) ? "notCalculated.FAR_AWAY.ABOVE"
					: "notCalculated.FAR_AWAY";
			return lines(GraphPane.text(key, node, number(low), number(high)), GraphPane.text("notCalculated.FAR_AWAY.WAY"));
		case TOO_WIDE:
			return lines(GraphPane.text("notCalculated.TOO_WIDE", node), GraphPane.text("notCalculated.TOO_WIDE.WAY"));
		case DEVIATION:
			return lines(GraphPane.text("notCalculated.DEVIATION", node), GraphPane.text("notCalculated.DEVIATION.WAY", number(about.get(0), 3)));
		case ONE_VALUE:
			boolean whole = ((NumericType) about.get(1)).isWhole(); // normal gives real numbers, so a whole number can't use it
			return lines(GraphPane.text("notCalculated.ONE_VALUE", node), whole ? GraphPane.text("notCalculated.ONE_VALUE.WHOLE")
					: GraphPane.text("notCalculated.ONE_VALUE.WAY", about.get(0)));
		default:
			throw new IllegalStateException(reason.name());
		}
	}

	private static String onlyEnds(String node, Object user) {
		return GraphPane.text("notCalculated.ONLY_ENDS", node, user);
	}

	private static String lines(String wrong, String way) {
		return wrong + "\n" + way;
	}

	/** What the user typed, or a sum of it: as typed, without the noise of binary fractions such as 0.30000000000000004. */
	private static String number(Object value) {
		return number(value, 12);
	}

	/** @param digits for a calculated number, where a few are enough to find the mistake; whole numbers keep theirs */
	private static String number(Object value, int digits) {
		double number = (Double) value;
		boolean whole = number == Math.rint(number);
		return CaseLines.write(whole || Double.isInfinite(number) ? number : new BigDecimal(number).round(new MathContext(digits)).doubleValue(),
				Locale.getDefault());
	}

	/** @return the node whose table couldn't be calculated, or an empty text */
	static String nodeOf(NumericModelException e, List<Node> nodes) {
		if (e instanceof TableTooLargeException) {
			return ((TableTooLargeException) e).getNodeName();
		}
		String name = "";
		for (Node node : nodes) { // the engine's message begins with the node's name
			if (e.getMessage() != null && e.getMessage().startsWith(node.getName() + ":")) {
				name = node.getName();
			}
		}
		return name;
	}
}
