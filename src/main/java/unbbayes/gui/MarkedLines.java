package unbbayes.gui;

import java.math.BigDecimal;

import unbbayes.actions.CaseLines;
import unbbayes.prs.Node;

/**
 * Lines or a text of one node that still need correcting, and what the network and a file have instead (issue #4031). See "When
 * something is wrong" in docs/design/numeric-nodes.md.
 */
final class MarkedLines {

	private final Node node;
	private final CaseLines typed;
	private final CaseLines used;
	/** whether something above went away, so that the network leaves lines out */
	private final boolean gone;

	/**
	 * @param typed what the user sees
	 * @param used what the network has
	 * @param gone whether the lines were right until something above them went away
	 */
	MarkedLines(Node node, CaseLines typed, CaseLines used, boolean gone) {
		this.node = node;
		this.typed = typed;
		this.used = used;
		this.gone = gone;
	}

	Node getNode() {
		return node;
	}

	/** @return whether the user would be asked the same as with the other ones */
	boolean isSameAs(MarkedLines other) {
		return node == other.node && typed.equals(other.typed) && used.equals(other.used);
	}

	/** @return what a file gets for this node, in a few words */
	String getWhatIsSaved() {
		if (gone && (typed.isText() || used.isText())) {
			return GraphPane.text("savedStarting", node.getName());
		}
		if (gone) {
			// the last line can't be left out, so it has starting numbers instead of the user's
			int own = used.getLineCount() - (used.endsLike(typed) ? 0 : 1);
			int without = typed.getLineCount() - own;
			if (own == 0) {
				return GraphPane.text("savedStarting", node.getName());
			} else if (without > 0) {
				return GraphPane.text("savedWithout", node.getName(), without, typed.getLineCount());
			}
		}
		if (isFilledUp()) {
			return GraphPane.text("savedFilledUp", node.getName(), used.getOwnStates().get(used.getOwnStates().size() - 1));
		}
		return GraphPane.text("savedLast", node.getName());
	}

	/** Whether the network has the typed chances, and gives what is missing to 100 % to the last state, as after removing a state. */
	private boolean isFilledUp() {
		if (used.getOwnStates() == null || typed.isText() || used.isText() || !used.getOwnStates().equals(typed.getOwnStates())
				|| used.getLineCount() != typed.getLineCount()) {
			return false;
		}
		int last = used.getOwnStates().size() - 1;
		for (int line = 0; line < used.getLineCount(); line++) {
			if (!used.getWhen(line).equals(typed.getWhen(line))) {
				return false;
			}
			for (int state = 0; state <= last; state++) {
				BigDecimal wanted = chance(typed.getChance(line, state));
				BigDecimal has = chance(used.getChance(line, state));
				if (wanted == null || has == null || (state < last ? has.compareTo(wanted) != 0 : has.compareTo(wanted) < 0)) {
					return false;
				}
			}
		}
		return true;
	}

	private static BigDecimal chance(String typed) {
		try {
			return new BigDecimal(typed.trim().replace(',', '.'));
		} catch (NumberFormatException e) {
			return null; // it is what needs correcting
		}
	}
}
