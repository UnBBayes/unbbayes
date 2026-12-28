package unbbayes.prs.bn.numeric;

/** A table that would have more cells than {@link NumericTables#getMaxCells()}. */
public class TableTooLargeException extends NumericModelException {

	private static final long serialVersionUID = 1L;

	private final String nodeName;
	private final double cells;
	private final int limit;

	TableTooLargeException(String nodeName, String why, double cells, int limit) {
		super(nodeName + ": " + why);
		this.nodeName = nodeName;
		this.cells = cells;
		this.limit = limit;
	}

	/** @return the node whose table it is */
	public String getNodeName() {
		return nodeName;
	}

	/** @return how many cells it would have; a double, because that can be more than a long holds */
	public double getCells() {
		return cells;
	}

	/** @return how many it may have */
	public int getLimit() {
		return limit;
	}
}
