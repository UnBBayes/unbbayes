package unbbayes.actions;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.undo.UndoableEdit;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.DistributionText;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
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

	/** @return the children whose distribution names this node; in the network window their lines are marked when it changes */
	public static List<Node> usersOf(Node node) {
		List<Node> users = new ArrayList<Node>();
		for (Node child : node.getChildren()) {
			if (NumericNodes.uses(child, node)) {
				users.add(child);
			}
		}
		return users;
	}

	/** @return whether the node is a number whose steps are written with a chance for each, so that their number can't be chosen */
	public static boolean hasShares(Node node) {
		return NumericNodes.isNumber(node) && DistributionText.hasBins(NumericNodes.part(node).getDistribution());
	}

	/** @return whether the node is a number whose number of steps can be chosen: no other node has a column for each */
	public static boolean canChangeSteps(Node node) {
		return NumericNodes.isNumber(node) && !hasShares(node) && node.getChildren().stream().noneMatch(child -> depends(child, node));
	}

	/** @return with how many steps this number's table and those below it are within the limit; each has the same size for every step */
	public static int getMostStepsThatFit(Node number) {
		double now = number.getStatesSize();
		double largest = ((ProbabilisticNode) number).getProbabilityFunction().tableSize() / now;
		for (Node child : number.getChildren()) {
			if (child instanceof ProbabilisticNode) {
				largest = Math.max(largest, ((ProbabilisticNode) child).getProbabilityFunction().tableSize() / now);
			}
		}
		return (int) Math.floor(NumericTables.getMaxCells() / largest);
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
		int step = step(table, variable);
		int block = step * parent.getStatesSize();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			if (table.getValue(cell) != table.getValue(cell - cell % block + cell % step)) { // the same with the first state
				return true;
			}
		}
		return false;
	}

	/** @return how many cells lie between a state of this variable and the next one */
	static int step(PotentialTable table, int variable) {
		int step = 1;
		for (int i = 0; i < variable; i++) {
			step *= table.getVariableAt(i).getStatesSize();
		}
		return step;
	}

	/**
	 * The tables of the children that were filled in by hand, averaged over the states of this parent alone: what the other
	 * parents do in them stays. Taking the states away one by one would average over some of the others too (#4015).
	 */
	private static Map<ProbabilisticNode, double[]> averages(Node parent) {
		Map<ProbabilisticNode, double[]> averages = new IdentityHashMap<ProbabilisticNode, double[]>();
		for (Node child : parent.getChildren()) {
			PotentialTable table = child instanceof ProbabilisticNode && !NumericNodes.isCalculated(child)
					? ((ProbabilisticNode) child).getProbabilityFunction() : null;
			int variable = table == null ? -1 : table.getVariableIndex(parent);
			if (variable < 0) {
				continue;
			}
			int states = parent.getStatesSize();
			int step = step(table, variable);
			double[] average = new double[table.tableSize() / states];
			for (int cell = 0; cell < table.tableSize(); cell++) {
				average[withoutParent(cell, step, states)] += table.getValue(cell);
			}
			for (int i = 0; i < average.length; i++) {
				average[i] /= states;
			}
			averages.put((ProbabilisticNode) child, average);
		}
		return averages;
	}

	/** Writes the averages for each state that the parent has now. */
	private static void write(Map<ProbabilisticNode, double[]> averages, Node parent) {
		averages.forEach((child, average) -> {
			PotentialTable table = child.getProbabilityFunction();
			int step = step(table, table.requireVariableIndex(parent));
			for (int cell = 0; cell < table.tableSize(); cell++) {
				table.setValue(cell, (float) average[withoutParent(cell, step, parent.getStatesSize())]);
			}
		});
	}

	/** @return the place of the cell in a table without the parent */
	private static int withoutParent(int cell, int step, int states) {
		return cell / (step * states) * step + cell % step;
	}

	/**
	 * @param below the distributions below that name the node; they get another one that doesn't
	 * @param name the step's name in the Edit menu
	 * @param refresh run after each undo and redo; may be null
	 * @return the step, already done
	 * @throws NumericModelException if the tables can't be calculated; then nothing has changed
	 */
	public static UndoableEdit toNumber(Network network, ProbabilisticNode node, NumericPart part, Map<ProbabilisticNode, NumericPart> below,
			String name, Runnable refresh) {
		Map<ProbabilisticNode, NumericPart> parts = new IdentityHashMap<ProbabilisticNode, NumericPart>(below);
		parts.put(node, part);
		NodeEdit.State before = NodeEdit.capture(network, node);
		Map<ProbabilisticNode, double[]> averages = averages(node);
		while (node.getStatesSize() > 1) {
			node.removeLastState();
		}
		write(averages, node);
		UndoableEdit states = NodeEdit.between(before, name, null, refresh);
		if (states == null) { // it had one state only
			return NumericEdit.change(network, parts, name, refresh);
		}
		return NumericNodes.follow(network, states, parts, refresh);
	}

	/** As {@link #toNumber}, the other way round. The table says that the first state is certain, as in a new node. */
	public static UndoableEdit toStates(Network network, ProbabilisticNode node, List<String> states, Map<ProbabilisticNode, NumericPart> below,
			String name, Runnable refresh) {
		Map<ProbabilisticNode, NumericPart> none = new LinkedHashMap<ProbabilisticNode, NumericPart>(below);
		none.put(node, null);
		UndoableEdit ordinary = NumericEdit.change(network, none, name, refresh);
		NodeEdit.State before = NodeEdit.capture(network, node);
		Map<ProbabilisticNode, double[]> averages = averages(node);
		while (node.getStatesSize() > 1) {
			node.removeLastState();
		}
		node.setStateAt(states.get(0), 0);
		for (String state : states.subList(1, states.size())) {
			node.appendState(state);
		}
		write(averages, node);
		PotentialTable table = node.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, cell % states.size() == 0 ? 1 : 0);
		}
		UndoableEdit edit = NumericNodes.together(name, Arrays.asList(ordinary, NodeEdit.between(before, name, null, refresh)));
		return NumericNodes.follow(network, edit, Collections.<ProbabilisticNode, NumericPart>emptyMap(), refresh);
	}
}
