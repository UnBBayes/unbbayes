package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.undo.UndoableEdit;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.undo.NodeEdit;

/**
 * Makes a node with states a number, and a number a node with states, each as one step that can be undone (#2804).
 * <p>
 * A child whose table was filled in by hand has a column for each state. Those columns don't fit the new states, so each gets
 * their average: the child no longer depends on this node, until somebody says how.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it.
 */
public final class NumberOrStates {

	private NumberOrStates() {
	}

	/** @return the children whose distribution names this node; it can't change while they do */
	public static List<Node> usersOf(Node node) {
		List<Node> users = new ArrayList<Node>();
		for (Node child : node.getChildren()) {
			if (NumericNodes.uses(child, node)) {
				users.add(child);
			}
		}
		return users;
	}

	/** @return whether the child's table has numbers that differ from one state of this parent to another */
	public static boolean depends(Node child, Node parent) {
		if (!(child instanceof ProbabilisticNode) || NumericNodes.isCalculated(child)) {
			return false;
		}
		PotentialTable table = ((ProbabilisticNode) child).getProbabilityFunction();
		int variable = table.getVariableIndex(parent);
		if (variable < 0) {
			return false;
		}
		int step = 1;
		for (int i = 0; i < variable; i++) {
			step *= table.getVariableAt(i).getStatesSize();
		}
		int block = step * parent.getStatesSize();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			if (table.getValue(cell) != table.getValue(cell - cell % block + cell % step)) { // the same with the first state
				return true;
			}
		}
		return false;
	}

	/**
	 * @param name the step's name in the Edit menu
	 * @param refresh run after each undo and redo; may be null
	 * @return the step, already done
	 * @throws NumericModelException if the tables can't be calculated; then nothing has changed
	 */
	public static UndoableEdit toNumber(Network network, ProbabilisticNode node, NumericPart part, String name, Runnable refresh) {
		NodeEdit.State before = NodeEdit.capture(network, node);
		while (node.getStatesSize() > 1) { // the tables of the children get the average of the states that go away
			node.removeLastState();
		}
		UndoableEdit states = NodeEdit.between(before, name, null, refresh);
		if (states == null) { // it had one state only
			return NumericEdit.change(network, Collections.singletonMap(node, part), name, refresh);
		}
		return NumericNodes.follow(network, states, Collections.singletonMap(node, part), refresh);
	}

	/** As {@link #toNumber}, the other way round. The table says that the first state is certain, as in a new node. */
	public static UndoableEdit toStates(Network network, ProbabilisticNode node, List<String> states, String name, Runnable refresh) {
		Map<ProbabilisticNode, NumericPart> none = new HashMap<ProbabilisticNode, NumericPart>();
		none.put(node, null);
		UndoableEdit ordinary = NumericEdit.change(network, none, name, refresh);
		NodeEdit.State before = NodeEdit.capture(network, node);
		while (node.getStatesSize() > 1) {
			node.removeLastState();
		}
		node.setStateAt(states.get(0), 0);
		for (String state : states.subList(1, states.size())) {
			node.appendState(state);
		}
		PotentialTable table = node.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, cell % states.size() == 0 ? 1 : 0);
		}
		UndoableEdit edit = NumericNodes.together(name, Arrays.asList(ordinary, NodeEdit.between(before, name, null, refresh)));
		return NumericNodes.follow(network, edit, Collections.<ProbabilisticNode, NumericPart>emptyMap(), refresh);
	}
}
