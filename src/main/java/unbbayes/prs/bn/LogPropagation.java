package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Repeats a propagation of the junction tree with the logarithm of each cell, in double (#2923).
 * <p>
 * {@link JunctionTree} works in float. When findings contradict each other, a state can lose so many digits on the way
 * that it is wrong, or 0, although later findings make it the likely one. The logarithms don't run out of range. This
 * pass is several times slower and needs about twice the memory of the tables while it runs, so the tree only asks for
 * it when it may change the answer: see {@link JunctionTree#finishPropagation(SingleEntityNetwork, boolean)}.
 * <p>
 * It starts from the compiled tables, enters each finding once, sends the messages to the root and back, and writes the
 * normalized numbers into the tree's tables.
 */
final class LogPropagation {

	/** Only for tests: runs when everything is computed and nothing is written, for example to act as if memory ran out. */
	static Runnable beforeWriting;

	private final JunctionTree tree;
	/** The logarithms of the cells: one array for each clique, by its position in the tree's list. */
	private final double[][] cells;
	/** The logarithms of the separators' cells: for each clique, those of the separator to its parent. */
	private final double[][] separatorCells;
	/** The logarithm of the probability of the findings. */
	private double total;

	private LogPropagation(JunctionTree tree) {
		this.tree = tree;
		this.cells = new double[tree.getCliques().size()][];
		this.separatorCells = new double[cells.length][];
	}

	/**
	 * @param network : has the findings.
	 * @param tree : its junction tree. Its tables are replaced, unless this returns NaN.
	 * @param fromNodes : true to start from the tables of the nodes, because the compiled ones had lost digits already.
	 * @param logTables : the exact logarithms of some nodes' tables, used instead of them if fromNodes is true; may be null.
	 * @return the natural logarithm of the probability of all findings: negative infinity if they can't all be true, and
	 *         NaN if a finding or a node's table fits in no clique, so that there is no answer.
	 */
	static double run(SingleEntityNetwork network, JunctionTree tree, boolean fromNodes, Map<Node, double[]> logTables) {
		LogPropagation pass = new LogPropagation(tree);
		if (!pass.fill(network, fromNodes, logTables)) {
			return Double.NaN;
		}
		Clique root = tree.getCliques().get(0);
		// for each separator, what its last message was; in the order of the visits
		double[][] sent = new double[pass.cells.length][];
		pass.collect(root, sent, fromNodes);
		if (Double.isNaN(pass.total)) {
			return Double.NaN;
		}
		pass.distribute(root, sent);
		if (beforeWriting != null) {
			beforeWriting.run();
		}
		pass.write();
		return pass.total;
	}

	/** Reads the tables and enters the findings. False if something fits in no clique. */
	private boolean fill(SingleEntityNetwork network, boolean fromNodes, Map<Node, double[]> logTables) {
		List<Clique> cliques = tree.getCliques();
		for (int k = 0; k < cells.length; k++) {
			PotentialTable table = cliques.get(k).getProbabilityFunction();
			cells[k] = new double[table.tableSize()];
			for (int i = 0; !fromNodes && i < cells[k].length; i++) {
				cells[k][i] = log(table.getCopiedValue(i));
			}
		}
		for (Node node : network.getNodesCopy()) {
			if (!(node instanceof TreeVariable)) {
				continue;
			}
			PotentialTable own = fromNodes && node instanceof ProbabilisticNode
					? ((ProbabilisticNode) node).getProbabilityFunction() : null;
			double[] finding = finding((TreeVariable) node);
			if (own == null && finding == null) {
				continue;
			}
			List<INode> needed = new ArrayList<INode>(variables(own));
			if (!needed.contains(node)) {
				needed.add(node);
			}
			int k = 0;
			while (k < cells.length && !cliques.get(k).getNodesList().containsAll(needed)) {
				k++;
			}
			if (k == cells.length) {
				return false;
			}
			PotentialTable table = cliques.get(k).getProbabilityFunction();
			if (own != null) {
				double[] logs = logTables == null ? null : logTables.get(node);
				if (logs == null) {
					logs = new double[own.tableSize()];
					for (int i = 0; i < logs.length; i++) {
						logs[i] = log(own.getValue(i));
					}
				}
				multiply(cells[k], logs, positions(table, variables(own)));
			}
			if (finding != null) {
				multiply(cells[k], finding, positions(table, Arrays.<INode>asList(node)));
			}
		}
		return true;
	}

	/** The logarithms of the finding of a node, one for each state; null if it has none. */
	private static double[] finding(TreeVariable node) {
		if (!node.hasEvidence()) {
			return null;
		}
		double[] logs = new double[node.getStatesSize()];
		float[] vector = node.getVectorFinding();
		for (int i = 0; i < logs.length; i++) {
			if (vector != null) {
				logs[i] = log(vector[i]);
			} else {
				logs[i] = (i == node.getEvidence()) != node.isNegativeFinding() ? 0 : Double.NEGATIVE_INFINITY;
			}
		}
		return logs;
	}

	private void collect(Clique clique, double[][] sent, boolean fromNodes) {
		int k = tree.getCliques().indexOf(clique);
		PotentialTable table = clique.getProbabilityFunction();
		for (Clique child : clique.getChildren()) {
			collect(child, sent, fromNodes);
			PotentialTable separator = separator(clique, child);
			if (separator == null) {
				continue;	// nothing in common: only the total of the child counts
			}
			int c = tree.getCliques().indexOf(child);
			double[] message = sum(cells[c], positions(child.getProbabilityFunction(), variables(separator)), separator.tableSize());
			sent[c] = message.clone();
			for (int i = 0; !fromNodes && i < message.length; i++) {
				message[i] = divide(message[i], log(separator.getCopiedValue(i)));
			}
			multiply(cells[k], message, positions(table, variables(separator)));
		}
		double sum = sum(cells[k], null, 1)[0];
		total += sum;
		for (int i = 0; i < cells[k].length; i++) {
			cells[k][i] = divide(cells[k][i], sum);
		}
	}

	private void distribute(Clique clique, double[][] sent) {
		int k = tree.getCliques().indexOf(clique);
		PotentialTable table = clique.getProbabilityFunction();
		for (Clique child : clique.getChildren()) {
			PotentialTable separator = separator(clique, child);
			if (separator != null) {
				int c = tree.getCliques().indexOf(child);
				double[] message = sum(cells[k], positions(table, variables(separator)), separator.tableSize());
				separatorCells[c] = message.clone();
				for (int i = 0; i < message.length; i++) {
					message[i] = divide(message[i], sent[c][i]);
				}
				multiply(cells[c], message, positions(child.getProbabilityFunction(), variables(separator)));
			}
			distribute(child, sent);
		}
	}

	/** Writes all tables at the end, and needs no large memory for it. So a pass that fails leaves every table as it was. */
	private void write() {
		for (int k = 0; k < cells.length; k++) {
			Clique clique = tree.getCliques().get(k);
			write(cells[k], clique.getProbabilityFunction());
			if (separatorCells[k] != null) {
				write(separatorCells[k], separator(clique.getParent(), clique));
			}
		}
	}

	private static void write(double[] logs, PotentialTable table) {
		for (int i = 0; i < logs.length; i++) {
			table.setValue(i, (float) Math.exp(logs[i]));
		}
	}

	/** The table of the separator of two cliques, or null if they have no node in common. */
	private PotentialTable separator(Clique clique, Clique child) {
		Separator separator = tree.getSeparator(clique, child);
		PotentialTable table = separator == null ? null : separator.getProbabilityFunction();
		return table == null || table.variableCount() == 0 || table.tableSize() <= 0 ? null : table;
	}

	/** The logarithm of a cell. A file can have a probability just below 0, from rounding (Pathfinder.net does): that is 0. */
	private static double log(float cell) {
		return Math.log(Math.max(0, cell));
	}

	/** 0 divided by 0 is 0, as in the propagation in float: a state that is ruled out stays ruled out. */
	private static double divide(double log, double byLog) {
		return log == Double.NEGATIVE_INFINITY || byLog == Double.NEGATIVE_INFINITY ? Double.NEGATIVE_INFINITY : log - byLog;
	}

	private static void multiply(double[] logs, double[] factor, int[] position) {
		for (int i = 0; i < logs.length; i++) {
			logs[i] += factor[position[i]];
		}
	}

	/** Adds the numbers whose logarithms are given, into one sum for each position (null: all into one). */
	private static double[] sum(double[] logs, int[] position, int size) {
		double[] largest = new double[size];
		Arrays.fill(largest, Double.NEGATIVE_INFINITY);
		for (int i = 0; i < logs.length; i++) {
			int p = position == null ? 0 : position[i];
			largest[p] = Math.max(largest[p], logs[i]);
		}
		double[] sums = new double[size];
		for (int i = 0; i < logs.length; i++) {
			int p = position == null ? 0 : position[i];
			if (logs[i] != Double.NEGATIVE_INFINITY) {
				sums[p] += Math.exp(logs[i] - largest[p]);
			}
		}
		for (int p = 0; p < size; p++) {
			sums[p] = largest[p] == Double.NEGATIVE_INFINITY ? largest[p] : largest[p] + Math.log(sums[p]);
		}
		return sums;
	}

	/** The variables of a table, in its order; none for null. */
	static List<INode> variables(PotentialTable table) {
		List<INode> variables = new ArrayList<INode>();
		for (int i = 0; table != null && i < table.variableCount(); i++) {
			variables.add(table.getVariableAt(i));
		}
		return variables;
	}

	/**
	 * For each cell of a table: the position of its states in a smaller table over some of its variables, given in the
	 * order of the smaller table. The first variable of a table changes fastest.
	 */
	static int[] positions(PotentialTable cells, List<INode> variables) {
		int count = cells.variableCount();
		int[] step = new int[count]; // how far one more state of this variable moves in the smaller table
		int size = 1;
		for (INode variable : variables) {
			step[cells.requireVariableIndex((Node) variable)] = size;
			size *= variable.getStatesSize();
		}
		int[] ret = new int[cells.tableSize()];
		int[] state = new int[count];
		int position = 0;
		for (int i = 0; i < ret.length; i++) {
			ret[i] = position;
			for (int v = 0; v < count; v++) {
				position += step[v];
				if (++state[v] < cells.getVariableAt(v).getStatesSize()) {
					break;
				}
				position -= step[v] * state[v];
				state[v] = 0;
			}
		}
		return ret;
	}
}
