package unbbayes.prs.mebn.ssbn.exception;

import unbbayes.prs.mebn.exception.MEBNException;

/**
 * An SSBN was refused before its tables were built, because one table, or the junction tree, would pass the cell budget of
 * {@link unbbayes.prs.mebn.ssbn.SSBNTableBudget} (#2592). Without the budget a node with 30 two-state ground parents asks for
 * 2^31 cells, more than a Java array holds, and much smaller tables run out of memory after minutes. The message names the
 * node (or the largest clique), its size and the budget; the getters give the same values to callers.
 */
public class SSBNTableTooLargeException extends MEBNException {

	private static final long serialVersionUID = 1L;

	private final String what;
	private final int groundParents;
	private final long cells;
	private final long budget;

	/**
	 * @param message       the message to show
	 * @param what          the SSBN node, or the nodes of the largest clique
	 * @param groundParents the node's ground parents, or -1 for the junction tree check
	 * @param cells         the cells the table or the junction tree would need (Long.MAX_VALUE if that overflows a long)
	 * @param budget        the budget it passed
	 */
	public SSBNTableTooLargeException(String message, String what, int groundParents, long cells, long budget) {
		super(message);
		this.what = what;
		this.groundParents = groundParents;
		this.cells = cells;
		this.budget = budget;
	}

	/** @return the SSBN node, or the nodes of the largest clique */
	public String getWhat() {
		return what;
	}

	/** @return the node's ground parents, or -1 when the junction tree passed its budget */
	public int getGroundParents() {
		return groundParents;
	}

	/** @return the cells needed (Long.MAX_VALUE when that does not fit in a long) */
	public long getCells() {
		return cells;
	}

	/** @return the budget that was passed */
	public long getBudget() {
		return budget;
	}
}
