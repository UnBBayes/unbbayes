package unbbayes.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/** An observed node as it was before an edit, to tell which of its states the edit only renamed (#3814). */
final class ObservedNode {

	final Node node;
	private final List<String> states;
	private final boolean number;
	/** The numbers of the node's table and of its children's. */
	private final Map<Node, float[]> tables;

	ObservedNode(Node node) {
		this.node = node;
		states = states(node);
		number = isNumber(node);
		tables = tables(node);
	}

	/**
	 * Where it isn't certain that the edit only renamed states, it says nothing: a wrong observation is worse than a lost one,
	 * because nobody is told.
	 * @return the new names of the renamed states by their old ones
	 */
	Map<String, String> getRenamedStates() {
		List<String> now = states(node);
		if (now.size() != states.size() || now.equals(states) || number || isNumber(node)) {
			return Collections.emptyMap(); // a number's states are worked out again, not renamed
		}
		Map<String, String> renamed = new HashMap<String, String>();
		for (int i = 0; i < now.size(); i++) {
			if (!now.get(i).equals(states.get(i))) {
				if (states.contains(now.get(i))) {
					return Collections.emptyMap(); // another state had this name, so they may have changed places
				}
				renamed.put(states.get(i), now.get(i));
			}
		}
		return hasOtherNumbers() ? Collections.<String, String>emptyMap() : renamed;
	}

	/** A child that came or went doesn't count: the engine adds one for uncertain evidence, and takes it away again. */
	private boolean hasOtherNumbers() {
		for (Map.Entry<Node, float[]> each : tables(node).entrySet()) {
			float[] before = tables.get(each.getKey());
			if (before != null && !Arrays.equals(before, each.getValue())) {
				return true;
			}
		}
		return false;
	}

	private static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	private static boolean isNumber(Node node) {
		return node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null
				&& ((ProbabilisticNode) node).getNumericPart().isNumeric();
	}

	private static Map<Node, float[]> tables(Node node) {
		Map<Node, float[]> tables = new IdentityHashMap<Node, float[]>();
		addTable(tables, node);
		for (INode child : node.getChildNodes()) {
			addTable(tables, (Node) child);
		}
		return tables;
	}

	private static void addTable(Map<Node, float[]> tables, Node node) {
		if (node instanceof IRandomVariable && ((IRandomVariable) node).getProbabilityFunction() instanceof PotentialTable) {
			PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
			float[] values = new float[table.tableSize()];
			for (int i = 0; i < values.length; i++) {
				values[i] = table.getValue(i);
			}
			tables.put(node, values);
		}
	}
}
