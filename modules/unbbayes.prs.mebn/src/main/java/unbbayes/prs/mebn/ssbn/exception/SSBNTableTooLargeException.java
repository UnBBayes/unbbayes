package unbbayes.prs.mebn.ssbn.exception;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.mebn.ResidentNode;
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
	private transient List<String> unobserved = Collections.emptyList();
	private transient ResidentNode toObserve;
	private transient List<String> toObserveEntities;
	private transient ResidentNode toNarrow;
	private transient int fewerSteps;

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

	/**
	 * Says which numbers nobody observed, the first of which an observation could give.
	 *
	 * @param names    the numbers as a question is written, <code>Reading(S1)</code>
	 * @param first    the node of the first of them
	 * @param entities its entities
	 */
	public void setUnobserved(List<String> names, ResidentNode first, List<String> entities) {
		unobserved = new ArrayList<String>(names);
		toObserve = first;
		toObserveEntities = new ArrayList<String>(entities);
	}

	/** Says that this many steps of this number are enough for the table. */
	public void setFewerSteps(ResidentNode node, int steps) {
		toNarrow = node;
		fewerSteps = steps;
	}

	/** @return the numbers in the table that nobody observed; empty if it has none */
	public List<String> getUnobserved() {
		return unobserved == null ? Collections.<String>emptyList() : unobserved;
	}

	/** @return the node of the first of them; null if there is none */
	public ResidentNode getNodeToObserve() {
		return toObserve;
	}

	/** @return the entities of the first of them; null if there is none */
	public List<String> getEntitiesToObserve() {
		return toObserveEntities;
	}

	/** @return the number that can be given fewer steps; null if no one number would do */
	public ResidentNode getNodeToNarrow() {
		return toNarrow;
	}

	/** @return steps that are enough for {@link #getNodeToNarrow()} */
	public int getFewerSteps() {
		return fewerSteps;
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
