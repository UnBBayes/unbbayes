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

	/**
	 * @param typed what the user sees
	 * @param used what the network has
	 */
	MarkedLines(Node node, CaseLines typed, CaseLines used) {
		this.node = node;
		this.typed = typed;
		this.used = used;
	}

	Node getNode() {
		return node;
	}

	/** @return whether the user would be asked the same as with the other ones */
	boolean isSameAs(MarkedLines other) {
		return node == other.node && typed.equals(other.typed) && used.equals(other.used);
	}

	/**
	 * Says how many lines are left out only if the network has all others just as they are typed: while something is marked, nothing
	 * else that the user changes reaches the network either.
	 * @return what a file gets for this node, in a few words
	 */
	String getWhatIsSaved() {
		CaseLines left = typed.withoutWhatIsGone();
		if (left != typed && left.equals(used)) {
			// the last line can't be left out, so it can have starting numbers instead of the user's
			int own = typed.isText() ? 0 : used.getLineCount() - (used.endsLike(typed) ? 0 : 1);
			return own == 0 ? GraphPane.text("savedStarting", node.getName())
					: GraphPane.text("savedWithout", node.getName(), typed.getLineCount() - own, typed.getLineCount());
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
