package unbbayes.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import unbbayes.actions.NumericNodes;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericType;

/** What may stand under a node's name in <i>Model</i> (#4514), see {@link unbbayes.draw.UCanvas#setSecondLines}. */
final class ModelNodeLines {

	private ModelNodeLines() {
	}

	/**
	 * @return a number's scale; a utility node nothing; any other node all of its states, and their number for where they don't
	 *         fit on one line
	 */
	static List<String> of(Node node) {
		if (NumericNodes.isNumber(node)) {
			return scale(((ProbabilisticNode) node).getNumericPart().getType());
		}
		int count = node.getStatesSize();
		if (node.getType() == Node.UTILITY_NODE_TYPE || count == 0) {
			return Collections.emptyList();
		}
		List<String> states = new ArrayList<String>(count);
		for (int i = 0; i < count; i++) {
			states.add(node.getStateAt(i));
		}
		return Arrays.asList(String.join(" \u00b7 ", states), NumberTexts.word(
				node.getType() == Node.DECISION_NODE_TYPE ? "modelNodeOptions" : "modelNodeStates", count));
	}

	/** The scale in words, such as <i>0 to 200 °C</i>; nothing for a number without ends. */
	private static List<String> scale(NumericType type) {
		boolean low = !Double.isInfinite(type.getLow());
		boolean high = !Double.isInfinite(type.getHigh());
		if (!low && !high) {
			return Collections.emptyList();
		}
		String unit = type.getUnit() == null ? "" : " " + type.getUnit();
		return Collections.singletonList(!high ? NumberTexts.word("numberOrMore", NumberTexts.written(type.getLow()) + unit)
				: !low ? NumberTexts.word("numberOrLess", NumberTexts.written(type.getHigh()) + unit)
						: NumberTexts.word("numberFromTo", NumberTexts.written(type.getLow()), NumberTexts.written(type.getHigh()) + unit));
	}
}
