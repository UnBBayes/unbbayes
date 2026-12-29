package unbbayes.gui.table;

import java.text.MessageFormat;
import java.util.Locale;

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

	/** @param table what the cells show */
	public CptTableModel(PotentialTable table) {
		this.table = table;
	}

	@Override
	public boolean isCellEditable(int row, int column) {
		return refusal(column) == null;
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
