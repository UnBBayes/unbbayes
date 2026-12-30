package unbbayes.prs.mebn.ssbn;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.actions.CompileCost;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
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
 * <p>So the default family budget is the heap divided by {@value #HEAP_BYTES_PER_CELL} bytes a cell, and never less than
 * {@value #DEFAULT_MAX_TABLE_CELLS} cells (2^20): on the 2 GB heap above that is 2^20 cells, half the size of the largest
 * table that answered, and a table over it is refused at once, with the node's name, instead of running out of memory after
 * seconds or minutes. A larger heap (the GUI's default is a quarter of the machine's memory) keeps the same margin, so a
 * table that answers today is not refused. The junction tree
 * budget, {@value #DEFAULT_MAX_JUNCTION_TREE_CELLS} cells in all cliques, is about 400 MB of tables (4 bytes a cell),
 * estimated with the core's {@link CompileCost} before the tree is built. Both can be set with a system property, or on
 * the {@link unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator}; 0 or less turns a check off.</p>
 */
public final class SSBNTableBudget {

	/** System property with the largest number of cells one node's table may have. */
	public static final String MAX_TABLE_CELLS_PROPERTY = "unbbayes.mebn.maxTableCells";

	/** System property with the largest number of cells the junction tree may have in all cliques. */
	public static final String MAX_JUNCTION_TREE_CELLS_PROPERTY = "unbbayes.mebn.maxJunctionTreeCells";

	/** The smallest default of {@link #MAX_TABLE_CELLS_PROPERTY}, whatever the heap: 2^20 cells. */
	public static final long DEFAULT_MAX_TABLE_CELLS = 1048576L;

	/**
	 * Heap bytes a table cell is given by the default family budget: the 2 GB heap of the measurements above over its 2^20
	 * cells. The largest table that answered there, 2^21 cells, used about 1 KB of heap a cell while it was built.
	 */
	public static final long HEAP_BYTES_PER_CELL = 2048L;

	/** The default of {@link #MAX_JUNCTION_TREE_CELLS_PROPERTY}: about 400 MB of tables. */
	public static final long DEFAULT_MAX_JUNCTION_TREE_CELLS = 100000000L;

	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());

	private SSBNTableBudget() {
	}

	/**
	 * @return the family budget: {@link #MAX_TABLE_CELLS_PROPERTY}, or else {@link #heapTableCells(long)} of this JVM's
	 *         heap ({@link Runtime#maxMemory()})
	 */
	public static long defaultMaxTableCells() {
		Long set = Long.getLong(MAX_TABLE_CELLS_PROPERTY);
		return set != null ? set.longValue() : heapTableCells(Runtime.getRuntime().maxMemory());
	}

	/**
	 * The default family budget for a heap: {@code max(}{@value #DEFAULT_MAX_TABLE_CELLS}{@code , maxMemory / }
	 * {@value #HEAP_BYTES_PER_CELL}{@code )}. A heap with no limit ({@link Long#MAX_VALUE}) or an unknown one (0 or less) gets
	 * {@value #DEFAULT_MAX_TABLE_CELLS}.
	 *
	 * @param maxMemory the heap in bytes, as {@link Runtime#maxMemory()} gives it
	 * @return the budget in cells
	 */
	public static long heapTableCells(long maxMemory) {
		if (maxMemory <= 0 || maxMemory == Long.MAX_VALUE) {
			return DEFAULT_MAX_TABLE_CELLS;
		}
		return Math.max(DEFAULT_MAX_TABLE_CELLS, maxMemory / HEAP_BYTES_PER_CELL);
	}

	/** @return this JVM's heap in MB, for the messages, or "?" when it has no limit */
	static String heapMegabytes() {
		long max = Runtime.getRuntime().maxMemory();
		return max == Long.MAX_VALUE ? "?" : String.valueOf(max / (1024L * 1024L));
	}

	/** @return the junction tree budget: {@link #MAX_JUNCTION_TREE_CELLS_PROPERTY}, or {@link #DEFAULT_MAX_JUNCTION_TREE_CELLS} */
	public static long defaultMaxJunctionTreeCells() {
		return Long.getLong(MAX_JUNCTION_TREE_CELLS_PROPERTY, DEFAULT_MAX_JUNCTION_TREE_CELLS);
	}

	/**
	 * Refuses the SSBN if a node's table, its states times the states of each of its ground parents, has more cells than
	 * the budget. The ground parents include the node's context parents (#2705): an undecided context that names an entity
	 * of a type ({@link SimpleSSBNNode#getContextParents()}) becomes a multiplexor parent with one state per possible
	 * entity. Runs on the simple nodes, after the structure (and pruning) step and before any table is allocated.
	 *
	 * @param ssbn   the SSBN after the structure step
	 * @param budget the budget; 0 or less for none
	 * @throws SSBNTableTooLargeException naming the first node over the budget, its ground parents and the budget
	 */
	public static void checkTables(SSBN ssbn, long budget) throws SSBNTableTooLargeException {
		checkTables(ssbn, budget, null);
	}

	/**
	 * As {@link #checkTables(SSBN, long)}, for an SSBN that may use chains (#2593): a node with a chain is not refused, since its full
	 * table is never built and the tables of its chain are within the budget. The message of a refused node also says why it has no
	 * chain.
	 *
	 * @param ssbn   the SSBN after the structure step
	 * @param budget the budget; 0 or less for none
	 * @param chains the chains of the SSBN, found with the same budget; null for none
	 * @throws SSBNTableTooLargeException naming the first node over the budget without a chain, its ground parents and the budget
	 */
	public static void checkTables(SSBN ssbn, long budget, CountingChains chains) throws SSBNTableTooLargeException {
		if (ssbn != null && ssbn.getSimpleSsbnNodeList() != null) {
			for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
				if (NumberNetwork.usesNumbers(node)) {
					NumberNetwork.checkSize(node, budget);
				}
			}
		}
		if (budget <= 0 || ssbn == null || ssbn.getSimpleSsbnNodeList() == null) {
			return;
		}
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			long cells = cells(node);
			if (NumberNetwork.usesNumbers(node)) {
				continue; // see above
			}
			if (cells > budget && (chains == null || chains.getChain(node) == null)) {
				List<SimpleContextNodeFatherSSBNNode> contextParents = node.getContextParents();
				int parents = node.getParents().size() + (contextParents == null ? 0 : contextParents.size());
				String message = java.text.MessageFormat.format(RESOURCE.getString("TableOverBudget"), name(node),
						String.valueOf(parents), cells == Long.MAX_VALUE ? "> " + Long.MAX_VALUE : String.valueOf(cells),
						String.valueOf(budget), MAX_TABLE_CELLS_PROPERTY, heapMegabytes());
				if (chains != null && chains.getReason(node) != null) {
					message += noChain(chains.getReason(node));
				}
				throw new SSBNTableTooLargeException(message, name(node), parents, cells, budget);
			}
		}
	}

	/**
	 * As {@link #checkJunctionTree}, before any table is filled: on a network with the SSBN's nodes, states and arcs, and no tables. The
	 * arcs into a node whose table is not its states times its parents' (a chain, a search, a number) are left out, so the estimate is never
	 * too high; {@link #checkJunctionTree} still sees the finished network.
	 *
	 * @param ssbn   the SSBN after the structure step
	 * @param chains the chains of the SSBN; null for none
	 * @param budget the budget; 0 or less for none
	 */
	static void checkJunctionTreeToBe(SSBN ssbn, CountingChains chains, long budget) throws SSBNTableTooLargeException {
		if (budget <= 0 || ssbn == null || ssbn.getSimpleSsbnNodeList() == null) {
			return;
		}
		ProbabilisticNetwork net = new ProbabilisticNetwork("size");
		Map<Object, ProbabilisticNode> nodes = new IdentityHashMap<Object, ProbabilisticNode>();
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			nodes.put(node, emptyNode(net, name(node), states(node)));
		}
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			if (node.getSearch() != null || NumberNetwork.usesNumbers(node) || chains != null && chains.getChain(node) != null) {
				continue;
			}
			ProbabilisticNode child = nodes.get(node);
			for (SimpleSSBNNode parent : node.getParents()) {
				if (nodes.containsKey(parent)) {
					child.getParents().add(nodes.get(parent));
				}
			}
			if (node.getContextParents() != null) {
				for (SimpleContextNodeFatherSSBNNode context : node.getContextParents()) {
					if (!nodes.containsKey(context)) {
						nodes.put(context, emptyNode(net, "context" + nodes.size(), states(context)));
					}
					child.getParents().add(nodes.get(context));
				}
			}
		}
		checkJunctionTree(net, budget);
	}

	/** @return a node of the network, with a number of states and no table */
	private static ProbabilisticNode emptyNode(ProbabilisticNetwork net, String name, long states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (long i = 0; i < states; i++) {
			node.appendState(String.valueOf(i));
		}
		net.addNode(node);
		return node;
	}

	/** @return the sentence that says why a refused node has no chain (#2593), after a space */
	static String noChain(String reason) {
		return java.text.MessageFormat.format(RESOURCE.getString("NoCountingChain"), reason);
	}

	/** @return the cells of a node's full table, with its context parents; {@link Long#MAX_VALUE} when they don't fit in a long */
	static long cells(SimpleSSBNNode node) {
		if (node.getSearch() != null) {
			return node.isWithoutInfluence() ? states(node) : node.getSearch().cells(node);
		}
		long cells = states(node);
		for (SimpleSSBNNode parent : node.getParents()) {
			cells = saturatedProduct(cells, states(parent));
		}
		if (node.getContextParents() != null) {
			for (SimpleContextNodeFatherSSBNNode context : node.getContextParents()) {
				cells = saturatedProduct(cells, states(context));
			}
		}
		return cells;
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
					String.valueOf(budget), clique, String.valueOf(cost.getLargestCells()), MAX_JUNCTION_TREE_CELLS_PROPERTY,
					heapMegabytes());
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

	/** A context parent's states: its possible entities, each once, as the multiplexor node gets them (#2705). */
	private static long states(SimpleContextNodeFatherSSBNNode context) {
		java.util.Collection<String> values = context.getPossibleValues();
		return values == null ? 1 : Math.max(1, new java.util.HashSet<String>(values).size());
	}

	/** @return a times b, or {@link Long#MAX_VALUE} when that does not fit in a long (a and b are at least 1) */
	private static long saturatedProduct(long a, long b) {
		return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
	}
}
