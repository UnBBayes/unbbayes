package unbbayes.prs.mebn.compiler.chain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The nodes that replace the one large table of a ground node (#2593): helper nodes that read the parents one instance at a time and
 * remember which arm of the script the instances so far lead to, and the node itself, whose only parent is the last of them. Summing the
 * helper nodes out gives the large table back.
 */
public final class CountingChain {

	/** the nodes, each after its parents; the last one is the node of the script */
	public final List<Node> nodes;

	CountingChain(List<Node> nodes) {
		this.nodes = Collections.unmodifiableList(new ArrayList<Node>(nodes));
	}

	/** @return the node of the script, the last of {@link #nodes} */
	public Node getChild() {
		return nodes.get(nodes.size() - 1);
	}

	/** What a node of the chain is for. */
	public enum Role {
		/** which of the arms' conditions one instance makes true, for an instance with several parents */
		INSTANCE,
		/** what the instances so far lead to */
		CHAIN,
		/** the node of the script */
		CHILD
	}

	/** One node with its table. */
	public static final class Node {
		/** what the node is for */
		public final Role role;
		/** unique in the chain: {@code instance1}, {@code chain1}, …, {@code child}. The caller renames them for its network. */
		public final String id;
		/** the states, in the order of the table */
		public final List<String> states;
		/** the parents, in the order of the table: the id of a {@link ChainInput.Parent} or of an earlier node of the chain */
		public final List<String> parents;
		private final double[] table;

		Node(Role role, String id, List<String> states, List<String> parents, double[] table) {
			this.role = role;
			this.id = id;
			this.states = Collections.unmodifiableList(new ArrayList<String>(states));
			this.parents = Collections.unmodifiableList(new ArrayList<String>(parents));
			this.table = table;
		}

		/**
		 * @return a copy of the table, in the order of {@code PotentialTable}: the node's own state changes fastest, then the state of the
		 *         first parent, and so on
		 */
		public double[] getTable() {
			return table.clone();
		}

		/** @return the number of cells of the table */
		public int getTableSize() {
			return table.length;
		}
	}
}
