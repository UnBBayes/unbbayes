package unbbayes.prs.mebn.ssbn;

import java.util.ResourceBundle;

import unbbayes.actions.CompileCost;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.util.Debug;

/**
 * The cell budgets an SSBN must fit before its tables are built (#2592).
 *
 * <p>A node's table holds its states times the states of each ground parent. In {@code or.ubf}, {@code OR(x)} reads
 * {@code Parent(y)} for every entity, so 30 entities give {@code OR__a} 30 two-state parents: 2^31 cells, more than a Java
 * array holds. Much smaller tables already fail: filling a table costs a few microseconds a cell, and the LPD compiler
 * needs far more memory than the table itself. Measured on {@code or.ubf} with a 2 GB heap (the module's test heap), by
 * the number of ground parents of {@code OR__a}:</p>
 *
 * <table>
 * <caption>Answering OR(a) by the size of OR__a's table</caption>
 * <tr><th>parents</th><th>cells</th><th>result</th></tr>
 * <tr><td>16</td><td>131,072</td><td>answers in 0.5 s</td></tr>
 * <tr><td>18</td><td>524,288</td><td>answers in 1.6 s</td></tr>
 * <tr><td>20</td><td>2,097,152</td><td>answers in 6.7 s</td></tr>
 * <tr><td>21</td><td>4,194,304</td><td>out of memory after 12 s</td></tr>
 * <tr><td>22</td><td>8,388,608</td><td>out of memory after 22 s</td></tr>
 * <tr><td>24</td><td>33,554,432</td><td>out of memory after 91 s</td></tr>
 * </table>
 *
 * <p>So the default family budget, {@value #DEFAULT_MAX_TABLE_CELLS} cells (2^20), keeps a table that answers in seconds,
 * half the size of the largest one that answered, and refuses, at once and with the node's name, one that would run
 * out of memory after seconds or minutes. The junction tree
 * budget, {@value #DEFAULT_MAX_JUNCTION_TREE_CELLS} cells in all cliques, is about 400 MB of tables (4 bytes a cell),
 * estimated with the core's {@link CompileCost} before the tree is built. Both can be set with a system property, or on
 * the {@link unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator}; 0 or less turns a check off.</p>
 */
public final class SSBNTableBudget {

	/** System property with the largest number of cells one node's table may have. */
	public static final String MAX_TABLE_CELLS_PROPERTY = "unbbayes.mebn.maxTableCells";

	/** System property with the largest number of cells the junction tree may have in all cliques. */
	public static final String MAX_JUNCTION_TREE_CELLS_PROPERTY = "unbbayes.mebn.maxJunctionTreeCells";

	/** The default of {@link #MAX_TABLE_CELLS_PROPERTY}, from the measurements above. */
	public static final long DEFAULT_MAX_TABLE_CELLS = 1048576L;

	/** The default of {@link #MAX_JUNCTION_TREE_CELLS_PROPERTY}: about 400 MB of tables. */
	public static final long DEFAULT_MAX_JUNCTION_TREE_CELLS = 100000000L;

	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());

	private SSBNTableBudget() {
	}

	/** @return the family budget: {@link #MAX_TABLE_CELLS_PROPERTY}, or {@link #DEFAULT_MAX_TABLE_CELLS} */
	public static long defaultMaxTableCells() {
		return Long.getLong(MAX_TABLE_CELLS_PROPERTY, DEFAULT_MAX_TABLE_CELLS);
	}

	/** @return the junction tree budget: {@link #MAX_JUNCTION_TREE_CELLS_PROPERTY}, or {@link #DEFAULT_MAX_JUNCTION_TREE_CELLS} */
	public static long defaultMaxJunctionTreeCells() {
		return Long.getLong(MAX_JUNCTION_TREE_CELLS_PROPERTY, DEFAULT_MAX_JUNCTION_TREE_CELLS);
	}

	/**
	 * Refuses the SSBN if a node's table, its states times the states of each of its ground parents, has more cells than
	 * the budget. Runs on the simple nodes, after the structure (and pruning) step and before any table is allocated.
	 *
	 * @param ssbn   the SSBN after the structure step
	 * @param budget the budget; 0 or less for none
	 * @throws SSBNTableTooLargeException naming the first node over the budget, its ground parents and the budget
	 */
	public static void checkTables(SSBN ssbn, long budget) throws SSBNTableTooLargeException {
		if (budget <= 0 || ssbn == null || ssbn.getSimpleSsbnNodeList() == null) {
			return;
		}
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			long cells = states(node);
			for (SimpleSSBNNode parent : node.getParents()) {
				cells = saturatedProduct(cells, states(parent));
			}
			if (cells > budget) {
				int parents = node.getParents().size();
				String message = java.text.MessageFormat.format(RESOURCE.getString("TableOverBudget"), name(node),
						String.valueOf(parents), cells == Long.MAX_VALUE ? "> " + Long.MAX_VALUE : String.valueOf(cells),
						String.valueOf(budget), MAX_TABLE_CELLS_PROPERTY);
				throw new SSBNTableTooLargeException(message, name(node), parents, cells, budget);
			}
		}
	}

	/**
	 * Refuses the SSBN if the core's estimate of its junction tree ({@link CompileCost}) passes the budget, before the tree
	 * and its tables are built. Skipped, with a debug line, on a core without {@link CompileCost} (before 4.49.0).
	 *
	 * @param net    the SSBN's network, with its tables
	 * @param budget the budget; 0 or less for none
	 * @throws SSBNTableTooLargeException naming the largest clique, the estimate and the budget
	 */
	public static void checkJunctionTree(ProbabilisticNetwork net, long budget) throws SSBNTableTooLargeException {
		if (budget <= 0 || net == null) {
			return;
		}
		CompileCost cost;
		try {
			cost = CompileCost.of(net, budget);
		} catch (NoClassDefFoundError e) {
			Debug.println(SSBNTableBudget.class, "This core has no CompileCost: the junction tree budget is not checked", e);
			return;
		}
		if (cost.isOverLimit()) {
			String clique = String.join(", ", cost.getLargestClique());
			String message = java.text.MessageFormat.format(RESOURCE.getString("JunctionTreeOverBudget"),
					String.valueOf(budget), clique, String.valueOf(cost.getLargestCells()), MAX_JUNCTION_TREE_CELLS_PROPERTY);
			throw new SSBNTableTooLargeException(message, clique, -1, cost.getCells(), budget);
		}
	}

	/** @return the node as the SSBN's network will name it, OR__a, or its description if that cannot be worked out */
	private static String name(SimpleSSBNNode node) {
		try {
			StringBuilder name = new StringBuilder(node.getResidentNode().getName()).append("__");
			for (int i = 0; i < node.getEntityArray().length; i++) {
				name.append(i > 0 ? "_" : "").append(node.getEntityArray()[i].getInstanceName());
			}
			return name.toString();
		} catch (RuntimeException e) {
			return node.toString();
		}
	}

	/** @return the number of states the node's table gives it: its resident node's states, entity states included */
	private static long states(SimpleSSBNNode node) {
		return Math.max(1, node.getResidentNode().getPossibleValueListIncludingEntityInstances().size());
	}

	/** @return a times b, or {@link Long#MAX_VALUE} when that does not fit in a long (a and b are at least 1) */
	private static long saturatedProduct(long a, long b) {
		return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
	}
}
