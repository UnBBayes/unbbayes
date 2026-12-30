package unbbayes.gui.table;

import unbbayes.prs.id.UtilityNode;
import unbbayes.gui.WindowStyle;
import java.text.MessageFormat;
import java.util.Locale;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import unbbayes.actions.NumericNodes;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The cells of a node's table in the window: the names of its states in the first column, then its numbers.
 * <p>
 * If the node's table is calculated from a distribution, the numbers can't be edited, and if the node is a number, its states
 * can't either (issue #3483). Another table over the same node, such as one for likelihoods, isn't limited.
 */
public class CptTableModel extends DefaultTableModel {

	private static final long serialVersionUID = 1L;

	private final transient PotentialTable table;

	private final int firstCell;

	/** @param table what the cells show */
	public CptTableModel(PotentialTable table) {
		this(table, 0);
	}

	/**
	 * @param table     what the cells show
	 * @param firstCell the index in {@code table} of the first value shown, for a table with pages
	 */
	public CptTableModel(PotentialTable table, int firstCell) {
		this.table = table;
		this.firstCell = firstCell;
	}

	/**
	 * The whole number of a cell. Its text has four decimals only, so what copies, edits or calculates uses this (issue #4426).
	 *
	 * @return the number, or null if the cell has none, such as a state's name
	 */
	public Float numberAt(int row, int column) {
		if (table == null || table.getVariablesSize() == 0 || row < 0 || column < 1) {
			return null;
		}
		int cell = firstCell + (column - 1) * table.getVariableAt(0).getStatesSize() + row;
		return row < table.getVariableAt(0).getStatesSize() && cell < table.tableSize() ? table.getValue(cell) : null;
	}

	/** @return the whole number of a view's cell as text, or the cell's own text if it has no number */
	static Object exactText(JTable view, int row, int column) {
		if (view.getModel() instanceof CptTableModel) {
			Float number = ((CptTableModel) view.getModel()).numberAt(view.convertRowIndexToModel(row), view.convertColumnIndexToModel(column));
			if (number != null) {
				return TableNumber.exact(number, Locale.getDefault());
			}
		}
		return view.getValueAt(row, column);
	}

	@Override
	public boolean isCellEditable(int row, int column) {
		return refusal(column) == null && !(column == 0 && isValueLabel());
	}

	/** @return whether the first column of this table says <i>Value</i>, as a utility's does in the new window (#2987) */
	boolean isValueLabel() {
		return table != null && table.getVariablesSize() > 0 && table.getVariableAt(0) instanceof UtilityNode
				&& WindowStyle.current() == WindowStyle.NEW;
	}

	/** @return why the cells of this column can't be edited, in the user's language, or null if they can */
	public String refusal(int column) {
		INode owner = table == null || table.getVariablesSize() == 0 ? null : table.getVariableAt(0);
		if (!(owner instanceof ProbabilisticNode) || ((ProbabilisticNode) owner).getProbabilityFunction() != table) {
			return null;
		}
		return column == 0 ? statesRefusal((Node) owner) : tableRefusal((Node) owner);
	}

	/** @return why the node's table can't be edited, or null if it can */
	public static String tableRefusal(Node node) {
		return NumericNodes.isCalculated(node) ? text("tableIsCalculated", node) : null;
	}

	/** @return why the node's states can't be added, removed or renamed, or null if they can */
	public static String statesRefusal(Node node) {
		return NumericNodes.isNumber(node) ? text("statesAreSteps", node) : null;
	}

	private static String text(String key, Node node) {
		return MessageFormat.format(resource(key), node.getName());
	}

	static String resource(String key) {
		return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName(),
				Locale.getDefault(), CptTableModel.class.getClassLoader()).getString(key);
	}
}
