package unbbayes.io;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;

/**
 * The counts of a network's nodes, such as those of learning, which a {@code .net} file has instead of probabilities (#4250).
 * A file names those nodes in {@value #ATTRIBUTE}. The network keeps the counts beside the table, as a property with the name
 * {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} and the node's name; the table has the probabilities.
 */
final class CountTables {

	/** The attribute of the {@code net} block with the names of the nodes whose tables are counts, separated by commas. */
	static final String ATTRIBUTE = "UnBBayes_Count_Tables";

	/** The network's property with the nodes that the file named in {@link #ATTRIBUTE}, as a list. */
	private static final String NAMED_IN_FILE = "UnBBayes_Count_Tables_Of_File";

	/**
	 * How far a probability may be from the one of its counts, as a part of it, and still be the same number. The sum of a column may
	 * be this far from 1 for each of its states, because floats were added up.
	 */
	private static final double ROUNDING = 4 * Math.ulp(1f);

	/** How far from 1 a sum has to be to be one of counts, and not of rounded probabilities. */
	private static final double NOT_ROUNDING = .01;

	private CountTables() {
	}

	/** @return the names in the attribute's text, none of them empty */
	static List<String> names(String text) {
		List<String> names = new ArrayList<String>();
		for (String name : text == null ? new String[0] : text.split(",")) {
			if (!name.trim().isEmpty()) {
				names.add(name.trim());
			}
		}
		return names;
	}

	/** Keeps a copy of the node's table, which has counts, in the network. */
	static void keep(SingleEntityNetwork net, ProbabilisticNode node, boolean isNamedInFile) {
		keep(net, node, (PotentialTable) node.getProbabilityFunction().clone(), isNamedInFile);
	}

	/** Keeps these counts for the node. */
	static void keep(SingleEntityNetwork net, ProbabilisticNode node, PotentialTable counts, boolean isNamedInFile) {
		net.addProperty(key(node), counts);
		if (isNamedInFile) {
			List<Node> named = new ArrayList<Node>(namedInFile(net));
			named.add(node);
			net.addProperty(NAMED_IN_FILE, named);
		}
	}

	/** @return whether these counts are the ones that the node's probabilities are the shares of: a file or a learner said so */
	static boolean isNamed(Node node, SingleEntityNetwork net) {
		return namedInFile(net).stream().anyMatch(each -> each == node);
	}

	/** @return whether the counts have the size and the variables of the node's table: a state or a parent may have come since */
	static boolean fits(PotentialTable counts, Node node) {
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		return counts.tableSize() == table.tableSize() && haveSameVariables(counts, table);
	}

	/**
	 * Gives a copy of a network the counts of the original (#2991), for formats that don't keep them.
	 * @param copy has nodes with the same names, states and parents; a node whose table is made in another way is left out
	 */
	static void copy(SingleEntityNetwork original, SingleEntityNetwork copy) {
		List<Node> named = namedInFile(original);
		for (Node node : original.getNodes()) {
			PotentialTable counts = of(node, original);
			Node there = copy.getNode(node.getName());
			if (counts == null || !(there instanceof ProbabilisticNode)) {
				continue;
			}
			PotentialTable copied = (PotentialTable) ((ProbabilisticNode) there).getProbabilityFunction().clone();
			if (copied.tableSize() != counts.tableSize() || !haveSameVariables(counts, copied)) {
				continue;
			}
			for (int i = 0; i < counts.tableSize(); i++) {
				copied.setValue(i, counts.getValue(i));
			}
			copy.addProperty(key(there), copied);
			if (named.stream().anyMatch(each -> each == node)) {
				List<Node> namedThere = new ArrayList<Node>(namedInFile(copy));
				namedThere.add(there);
				copy.addProperty(NAMED_IN_FILE, namedThere);
			}
		}
	}

	/** @return the counts of the node, also if it was renamed since they were read; null if there are none, or its table is calculated (#2803) */
	static PotentialTable of(Node node, SingleEntityNetwork net) {
		if (isCalculated(node)) {
			return null;
		}
		Object counts = net.getProperty(key(node));
		if (counts instanceof PotentialTable && !isOfAnother((PotentialTable) counts, node, net)) {
			return (PotentialTable) counts;
		}
		for (Map.Entry<String, Object> property : net.getProperties().entrySet()) {
			if (property.getKey().startsWith(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX)
					&& property.getValue() instanceof PotentialTable) {
				PotentialTable table = (PotentialTable) property.getValue();
				if (table.variableCount() > 0 && table.getVariableAt(0) == node) {
					return table;
				}
			}
		}
		return null;
	}

	/**
	 * @return the counts of the node if its table still has their probabilities; null if there are none, if the user changed the
	 * table, if learning added something to each count before it divided them, or if they are only a copy of probabilities, which
	 * {@link CountCompatibleNetIO} makes for files without the attribute
	 */
	static PotentialTable ofUnchangedTable(Node node, SingleEntityNetwork net) {
		PotentialTable counts = node instanceof ProbabilisticNode ? of(node, net) : null;
		if (counts == null) {
			return null;
		}
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		int states = node.getStatesSize();
		if (states == 0 || counts.tableSize() != table.tableSize() || !haveSameVariables(counts, table)) {
			return null;
		}
		boolean isOfCounts = false;
		for (Node named : namedInFile(net)) {
			isOfCounts |= named == node;
		}
		for (int first = 0; first < table.tableSize(); first += states) {
			double sum = 0;
			double sumInTable = 0; // rounding made the whole column this much larger or smaller
			for (int state = 0; state < states; state++) {
				sum += counts.getValue(first + state);
				sumInTable += table.getValue(first + state);
			}
			if (!(Math.abs(sumInTable - 1) <= states * ROUNDING)) {
				return null;
			}
			for (int state = 0; state < states; state++) {
				double probability = sum == 0 ? 1d / states : counts.getValue(first + state) / sum;
				double inTable = table.getValue(first + state) / sumInTable;
				// so a 0 is only the same as a 0: a rare event must not become an impossible one
				if (!(Math.abs(probability - inTable) <= ROUNDING * Math.min(probability, inTable))) {
					return null;
				}
			}
			isOfCounts |= Math.abs(sum - 1) > NOT_ROUNDING;
		}
		return isOfCounts ? counts : null;
	}

	static boolean isCalculated(Node node) {
		return node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null;
	}

	/** @return whether these are the counts of another node of the network, which had this node's name before */
	private static boolean isOfAnother(PotentialTable counts, Node node, SingleEntityNetwork net) {
		if (counts.variableCount() == 0 || counts.getVariableAt(0) == node) {
			return false;
		}
		for (Node other : net.getNodes()) {
			if (other == counts.getVariableAt(0)) {
				return true;
			}
		}
		return false; // from a copy of the network, for example
	}

	private static boolean haveSameVariables(PotentialTable counts, PotentialTable table) {
		if (counts.variableCount() != table.variableCount()) {
			return false;
		}
		for (int i = 0; i < table.variableCount(); i++) {
			if (counts.getVariableAt(i) != table.getVariableAt(i)
					&& !counts.getVariableAt(i).getName().equals(table.getVariableAt(i).getName())) {
				return false;
			}
		}
		return true;
	}

	@SuppressWarnings("unchecked")
	private static List<Node> namedInFile(SingleEntityNetwork net) {
		Object named = net.getProperty(NAMED_IN_FILE);
		return named instanceof List ? (List<Node>) named : new ArrayList<Node>();
	}

	private static String key(Node node) {
		return CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName();
	}
}
