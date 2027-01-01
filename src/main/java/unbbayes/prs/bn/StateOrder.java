package unbbayes.prs.bn;

import java.util.List;
import java.util.Map;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericPart;

/**
 * Changes the order of a node's states (#2986). Every number stays with its state: in the node's own table, in the tables of
 * its children and in the counts that a network keeps for learning. An <i>order</i> says for each new place which old place
 * its state had: {@code {2, 0, 1}} puts the third state first.
 */
public final class StateOrder {

	private StateOrder() {
	}

	/**
	 * A continuous child keeps one distribution for each state of its discrete parent, and a formula such as
	 * {@code categorical([0.7, 0.3])} gives the node's probabilities, both by the state's place. Nothing here moves those.
	 *
	 * @return whether the node's states can be moved
	 */
	public static boolean canMove(Node node) {
		return !hasContinuousChild(node) && !hasProbabilitiesByPlace(node);
	}

	/** @return whether a continuous node depends on this one */
	public static boolean hasContinuousChild(Node node) {
		for (Node child : node.getChildren()) {
			if (child.getType() == Node.CONTINUOUS_NODE_TYPE) {
				return true;
			}
		}
		return false;
	}

	/** @return whether a formula of the node lists its probabilities in the order of the states */
	private static boolean hasProbabilitiesByPlace(Node node) {
		NumericPart part = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
		// a formula is only written this way: "categorical(" can stand nowhere else in its text
		return part != null && !part.isNumeric() && part.getDistribution().toString().contains("categorical(");
	}

	/** @return the order that takes the state at {@code from} to {@code to}, and moves the ones between by one */
	public static int[] moving(int size, int from, int to) {
		int[] order = new int[size];
		for (int i = 0; i < size; i++) {
			order[i] = i;
		}
		int step = from < to ? 1 : -1;
		for (int i = from; i != to; i += step) {
			order[i] = i + step;
		}
		order[to] = from;
		return order;
	}

	/**
	 * @param network the network of the node, for its count tables; may be null
	 * @param order see above
	 */
	public static void apply(Network network, TreeVariable node, int[] order) {
		node.reorderStates(order);
		if (network == null) {
			return;
		}
		for (Map.Entry<String, Object> property : network.getProperties().entrySet()) {
			if (property.getKey().startsWith(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX)
					&& property.getValue() instanceof PotentialTable) {
				PotentialTable counts = (PotentialTable) property.getValue();
				if (network instanceof SingleEntityNetwork) {
					CountCompatibleNetIO.moveCounts((SingleEntityNetwork) network, counts, () -> permute(counts, node, order));
				} else {
					permute(counts, node, order);
				}
			}
		}
	}

	/** Moves the numbers along the node's dimension of the table; a table without the node, or of another size, stays. */
	static void permute(PotentialTable table, INode node, int[] order) {
		int step = 1; // so many cells lie between a state of this node and the next one
		for (int i = 0; i < table.variableCount(); i++) {
			INode variable = table.getVariableAt(i);
			// counts can be of a copy of the network: the node is then known by its name
			if (variable == node || variable.getName().equals(node.getName())) {
				if (variable.getStatesSize() != order.length || table.tableSize() % (step * order.length) != 0) {
					return;
				}
				float[] old = new float[table.tableSize()];
				for (int cell = 0; cell < old.length; cell++) {
					old[cell] = table.getValue(cell);
				}
				for (int cell = 0; cell < old.length; cell++) {
					int state = cell / step % order.length;
					table.setValue(cell, old[cell + (order[state] - state) * step]);
				}
				return;
			}
			step *= variable.getStatesSize();
		}
	}
}
