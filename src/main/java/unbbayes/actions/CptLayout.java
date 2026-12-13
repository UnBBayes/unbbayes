package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.UtilityNode;

/**
 * How a chance node's table is read and written as rows (issue #486): one row per
 * configuration of the parents, one probability per state of the node in each row. A utility
 * node's table (#908) has the same rows with one value each, the utility, which may be any
 * finite number.
 * <p>
 * The table stores the node first and then its parents, the first variable varying fastest.
 * The parents are listed here in the reverse of the table's order, so that the <em>last</em>
 * listed parent varies fastest from row to row. That is the order of Hugin .net and Netica
 * files, and the one the MCP prototype's {@code get_cpt} uses (#186).
 */
final class CptLayout {

	/** Rows that sum to within this of 1 are accepted (tables hold floats). */
	static final double SUM_TOLERANCE = 1e-4;

	/**
	 * How far below 0 a stored value may be and still count as 0: float rounding noise that
	 * other tools write, such as -1.1920929E-7 in Pathfinder.net, which the desktop app compiles
	 * (#714). set_cpt still refuses any negative number it is given.
	 */
	static final double NEGATIVE_TOLERANCE = 1e-6;

	private final Node node;
	private final PotentialTable table;
	private final List<Node> parents;
	private final int rows;

	/**
	 * @throws ActionException {@link ActionException#UNSUPPORTED_NODE} if the node is not a
	 *                         chance node with a table in the expected form
	 */
	CptLayout(Node node) throws ActionException {
		if (!(node instanceof ProbabilisticNode) && !(node instanceof UtilityNode)) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE, node.getName() + " is a "
					+ NetworkSession.typeOf(node) + " node, which has no table",
					"A decision node's options are its states; chance and utility nodes have tables.");
		}
		PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
		if (table == null || table.getVariablesSize() == 0 || table.getVariableAt(0) != node) {
			throw new ActionException(ActionException.INTERNAL,
					"the table of " + node.getName() + " is not in the expected form");
		}
		this.node = node;
		this.table = table;
		List<Node> listed = new ArrayList<Node>();
		int rows = 1;
		for (int v = table.getVariablesSize() - 1; v >= 1; v--) {
			INode parent = table.getVariableAt(v);
			listed.add((Node) parent);
			rows *= parent.getStatesSize();
		}
		this.parents = Collections.unmodifiableList(listed);
		this.rows = rows;
	}

	/** True for a utility node's table: one utility per row, any finite number (#908). */
	boolean isUtility() {
		return node instanceof UtilityNode;
	}

	/** The node whose table this is. */
	Node getNode() {
		return node;
	}

	/** The table. */
	PotentialTable getTable() {
		return table;
	}

	/** The parents, in the order rows are listed (the last one varies fastest). */
	List<Node> getParents() {
		return parents;
	}

	/** The number of rows: the product of the parents' state counts (1 with no parents). */
	int getRowCount() {
		return rows;
	}

	/** The number of values per row: the node's state count. */
	int getStateCount() {
		return node.getStatesSize();
	}

	/** The table coordinate of {@code state} in {@code row}. */
	private int[] coord(int row, int state) {
		int[] coord = new int[table.getVariablesSize()];
		coord[0] = state;
		// table variable 1 is the last listed parent and varies fastest
		for (int v = 1; v < coord.length; v++) {
			int size = table.getVariableAt(v).getStatesSize();
			coord[v] = row % size;
			row /= size;
		}
		return coord;
	}

	/** One value. */
	float get(int row, int state) {
		return table.getValue(coord(row, state));
	}

	/** Writes one value. */
	void set(int row, int state, float value) {
		table.setValue(coord(row, state), value);
	}

	/** The sum of one row. */
	double rowSum(int row) {
		double sum = 0;
		for (int s = 0; s < getStateCount(); s++) {
			sum += get(row, s);
		}
		return sum;
	}

	/**
	 * True if every value is &gt;= 0 (within {@link #NEGATIVE_TOLERANCE}) and every row sums to 1
	 * (within {@link #SUM_TOLERANCE}).
	 */
	boolean isValid() {
		return firstInvalidRow() < 0;
	}

	/** The first row with a negative value or a sum other than 1; -1 if none. */
	int firstInvalidRow() {
		for (int r = 0; r < rows; r++) {
			if (isUtility()) {
				if (!isUtilityValue(get(r, 0))) {
					return r;
				}
				continue;
			}
			for (int s = 0; s < getStateCount(); s++) {
				if (!isProbability(get(r, s))) {
					return r;
				}
			}
			if (Math.abs(rowSum(r) - 1) > SUM_TOLERANCE) {
				return r;
			}
		}
		return -1;
	}

	/** True if the value can be a utility: any finite number. */
	static boolean isUtilityValue(double value) {
		return !Double.isNaN(value) && !Double.isInfinite(value);
	}

	/** True if the value can stand in a distribution: a number not below -{@link #NEGATIVE_TOLERANCE}. */
	static boolean isProbability(float value) {
		return value >= -NEGATIVE_TOLERANCE && !Float.isInfinite(value);
	}

	/**
	 * What is wrong with a row {@link #firstInvalidRow()} returned: the first value that is not a
	 * probability, with its state, or else the row's sum, unrounded.
	 */
	String describeProblem(int row) {
		if (isUtility()) {
			return "the utility is " + get(row, 0);
		}
		for (int s = 0; s < getStateCount(); s++) {
			float value = get(row, s);
			if (!isProbability(value)) {
				return "P(" + node.getStateAt(s) + ") is " + value;
			}
		}
		return "it sums to " + rowSum(row);
	}

	/**
	 * Makes every row a distribution again: a row that sums to 0 (or has bad values) becomes
	 * uniform, any other row is divided by its sum. Used after a state or an arc changed the
	 * table's size.
	 *
	 * @return the number of rows changed
	 */
	int repairRows() {
		int changed = 0;
		for (int r = 0; r < rows; r++) {
			if (isUtility()) { // utilities need no sum: only a value that isn't a number becomes 0
				if (!isUtilityValue(get(r, 0))) {
					set(r, 0, 0f);
					changed++;
				}
				continue;
			}
			double sum = 0;
			boolean bad = false;
			for (int s = 0; s < getStateCount(); s++) {
				float value = get(r, s);
				bad |= !isProbability(value);
				sum += value;
			}
			if (!bad && Math.abs(sum - 1) <= SUM_TOLERANCE) {
				continue;
			}
			changed++;
			for (int s = 0; s < getStateCount(); s++) {
				set(r, s, bad || sum <= 0 ? 1f / getStateCount() : (float) (get(r, s) / sum));
			}
		}
		return changed;
	}

	/**
	 * True if this is a probability table (not a utility one) in which every row is the uniform
	 * distribution, within {@link #SUM_TOLERANCE}. That is what {@code add_node} and a resize leave
	 * behind, so a file saved with such a table looks the same as one nobody has filled in (#1522).
	 */
	boolean isAllUniform() {
		if (isUtility() || getStateCount() < 2) {
			return false;
		}
		double uniform = 1.0 / getStateCount();
		for (int r = 0; r < rows; r++) {
			for (int s = 0; s < getStateCount(); s++) {
				if (Math.abs(get(r, s) - uniform) > SUM_TOLERANCE) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * True if every row still holds what {@link #setUniform} writes: the uniform distribution, or 0 in
	 * a utility table. Used to check that a "default table" mark read from a file still fits (#1522):
	 * the file may have been edited since, and a table somebody changed is not a default any more.
	 */
	boolean looksLikeDefault() {
		if (getStateCount() < 1) {
			return false;
		}
		double expected = isUtility() ? 0 : 1.0 / getStateCount();
		for (int r = 0; r < rows; r++) {
			for (int s = 0; s < getStateCount(); s++) {
				if (Math.abs(get(r, s) - expected) > SUM_TOLERANCE) {
					return false;
				}
			}
		}
		return true;
	}

	/** Sets every row to the uniform distribution; a utility table to 0 everywhere. */
	void setUniform() {
		for (int r = 0; r < rows; r++) {
			for (int s = 0; s < getStateCount(); s++) {
				set(r, s, isUtility() ? 0f : 1f / getStateCount());
			}
		}
	}

	/** The parent states of {@code row}: {@code {"Parent": "state", ...}}, in listed order. */
	JSONObject configuration(int row) {
		JSONObject ret = new JSONObject();
		for (int i = parents.size() - 1, r = row; i >= 0; i--) {
			Node parent = parents.get(i);
			ret.put(parent.getName(), parent.getStateAt(r % parent.getStatesSize()));
			r /= parent.getStatesSize();
		}
		return ret;
	}

	/** "Flu=yes, Season=winter", or "no parents" for a node without parents. */
	String describeRow(int row) {
		if (parents.isEmpty()) {
			return "the only row";
		}
		StringBuilder ret = new StringBuilder("the row given ");
		JSONObject configuration = configuration(row);
		for (int i = 0; i < parents.size(); i++) {
			if (i > 0) {
				ret.append(", ");
			}
			String name = parents.get(i).getName();
			ret.append(name).append('=').append(configuration.getString(name));
		}
		return ret.toString();
	}

	/**
	 * The row index of a configuration of the parents.
	 *
	 * @param given parent name to state name; must name every parent exactly
	 * @throws ActionException if a parent is missing, unknown, or a state is unknown
	 */
	int rowOf(Map<String, String> given) throws ActionException {
		if (given.size() != parents.size()) {
			throw new ActionException(ActionException.INVALID_TABLE,
					"a row of " + node.getName() + " names " + given.keySet() + "; it must name exactly its parents "
							+ NetworkSession.names(parents));
		}
		int row = 0;
		// the last listed parent varies fastest, so it is the least significant digit
		for (Node parent : parents) {
			String state = given.get(parent.getName());
			if (state == null) {
				throw new ActionException(ActionException.INVALID_TABLE,
						"a row of " + node.getName() + " does not give the state of its parent " + parent.getName());
			}
			row = row * parent.getStatesSize() + NetworkSession.stateIndex(parent, state);
		}
		return row;
	}
}
