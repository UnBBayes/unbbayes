package unbbayes.prs.bn;

/**
 * Thrown when a potential table (for example the table of a clique of the junction tree) would hold more cells than
 * a Java array can, that is, more than {@link Integer#MAX_VALUE} (2^31 - 1).
 * <p>
 * Before issue #2194 this case overflowed the <code>int</code> product of the state counts and surfaced as a
 * {@link NegativeArraySizeException}. The exception now names the size, so a caller can record a refusal and a user
 * can act on the message (use a smaller network, or approximate inference).
 * It is a {@link RuntimeException}, so existing method signatures do not change.
 *
 * @see PotentialTable#addVariable(unbbayes.prs.INode)
 */
public class TableTooLargeException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	/** The cell count the table would have needed. At most {@link Long#MAX_VALUE}. */
	private final long cells;

	/**
	 * @param cells the number of cells the table would need (more than {@link Integer#MAX_VALUE})
	 */
	public TableTooLargeException(long cells) {
		super("clique of " + cells + " cells exceeds the 2^31 table limit (" + Integer.MAX_VALUE
				+ " cells): the network is too large for exact inference");
		this.cells = cells;
	}

	/** @return the number of cells the table would have needed */
	public long getCells() {
		return cells;
	}
}
