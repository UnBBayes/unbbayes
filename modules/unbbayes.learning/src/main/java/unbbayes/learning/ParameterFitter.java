package unbbayes.learning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;

/**
 * Learns the probability tables of a network whose structure is fixed, from data, from aggregate
 * counts, or both, with a Dirichlet prior (issue #737). It needs no GUI.
 * <p>
 * This is the parameter half of "hybrid" model building: the structure comes from an expert or a
 * language model, the numbers from data, and the expert's numbers, if any, act as a prior worth a
 * given number of cases. With few cases the result stays close to the prior; as cases grow the data
 * win.
 *
 * <h2>Prior</h2>
 * Each table column (one configuration of the parents) gets a Dirichlet prior with parameters
 * {@code alpha[k]}, and the fitted probability of state {@code k} is
 * {@code (n[k] + alpha[k]) / (n + sum(alpha))}, where {@code n[k]} are the (expected) counts.
 * <ul>
 * <li>By default {@code alpha[k] = 1}: add-one smoothing, as Tools &gt; Learning does.</li>
 * <li>{@link #setUniformPrior(double)} sets another number of pseudo-cases per cell; 0 gives the
 * maximum-likelihood estimate (a column with no cases is then uniform).</li>
 * <li>{@link #setPrior(ProbabilisticNetwork, double)} takes the prior from a network's tables:
 * {@code alpha[k] = weight * P_prior(k | parents)}, so the prior counts as {@code weight} cases in
 * every column. The prior network may be the network being fitted (its current numbers are read
 * before any is changed). States are matched by name, in any order. A node whose prior node is
 * missing, has other state names or other parents gets a uniform prior of the same weight; the
 * report says so.</li>
 * </ul>
 *
 * <h2>Data and missing values</h2>
 * Rows give a state name per column; {@code null}, {@code ""} and {@code "?"} mark a missing value.
 * Columns are matched to nodes by name; extra columns are ignored, and nodes without a column keep
 * their table. Each row may carry a count (it stands for that many cases), which is how aggregate
 * counts ({@code GROUP BY} results) are given. Rows where every variable of a family is known are
 * counted directly. When some rows have missing values, the expected counts come from the EM
 * algorithm: each iteration propagates every distinct incomplete row as evidence through the
 * network with its current tables (junction tree) and adds each family's posterior, until no
 * probability changes by more than {@link #getTolerance()}. A parent without a column is then
 * treated as always missing, so a child of a hidden variable can be fitted too (the hidden
 * variable's own table is not). EM starts from the complete rows where a table column has some,
 * and from the network's current numbers elsewhere. So give the children of a hidden variable
 * starting tables that tell its states apart, even roughly: EM then finds the right solution. An
 * all-equal start (a uniform table) is moved apart by a small fixed amount so that EM can leave
 * it, but EM then ends in whichever local optimum is nearest, which may have the hidden states
 * swapped and fit poorly.
 * <p>
 * Example:
 *
 * <pre>
 * ParameterFitter fitter = new ParameterFitter(net);
 * fitter.setPrior(net, 20); // the network's current numbers, worth 20 cases per column
 * ParameterFitter.Report report = fitter.fit(new String[] { "Smoker", "Cancer" }, rows, null);
 * </pre>
 *
 * The fitted tables replace the old ones. If the network was compiled, compile it again before
 * querying it (as after any edit of a table).
 */
public class ParameterFitter {

	/** Default {@link #getTolerance()}. */
	public static final double DEFAULT_TOLERANCE = 1e-5;

	/** Default {@link #getMaxIterations()}. */
	public static final int DEFAULT_MAX_ITERATIONS = 200;

	/** Seed of the small perturbation that breaks a symmetric EM start (see {@code Family.startEm}). */
	private static final long SYMMETRY_SEED = 737L;

	/** Values that mark a missing value in a row. */
	private static final List<String> MISSING = Arrays.asList("", "?");

	private final ProbabilisticNetwork net;
	private ProbabilisticNetwork priorNet;
	private double priorWeight;
	private double uniformPseudoCounts = 1;
	private double tolerance = DEFAULT_TOLERANCE;
	private int maxIterations = DEFAULT_MAX_ITERATIONS;

	/**
	 * @param net the network to fit; its structure and states stay as they are.
	 */
	public ParameterFitter(ProbabilisticNetwork net) {
		if (net == null) {
			throw new IllegalArgumentException("No network to fit");
		}
		this.net = net;
	}

	/**
	 * Uses a network's tables as the prior.
	 *
	 * @param prior the network whose tables give the prior; it may be the network being fitted.
	 * @param weight how many cases the prior is worth in every column; 0 or more.
	 * @return this object, to chain calls.
	 */
	public ParameterFitter setPrior(ProbabilisticNetwork prior, double weight) {
		if (prior == null) {
			throw new IllegalArgumentException("No prior network; use setUniformPrior for a uniform prior");
		}
		checkNonNegative(weight, "prior weight");
		this.priorNet = prior;
		this.priorWeight = weight;
		return this;
	}

	/**
	 * Uses a uniform prior: {@code pseudoCounts} cases in every cell (1, the default, is add-one
	 * smoothing; 0 is maximum likelihood).
	 *
	 * @return this object, to chain calls.
	 */
	public ParameterFitter setUniformPrior(double pseudoCounts) {
		checkNonNegative(pseudoCounts, "pseudo-counts");
		this.priorNet = null;
		this.uniformPseudoCounts = pseudoCounts;
		return this;
	}

	/** @return the EM convergence threshold on any probability. */
	public double getTolerance() {
		return tolerance;
	}

	/** @param tolerance the EM convergence threshold on any probability; above 0. */
	public void setTolerance(double tolerance) {
		if (!(tolerance > 0)) {
			throw new IllegalArgumentException("The tolerance must be above 0");
		}
		this.tolerance = tolerance;
	}

	/** @return the most EM iterations a fit runs. */
	public int getMaxIterations() {
		return maxIterations;
	}

	/** @param maxIterations the most EM iterations a fit runs; at least 1. */
	public void setMaxIterations(int maxIterations) {
		if (maxIterations < 1) {
			throw new IllegalArgumentException("At least one iteration");
		}
		this.maxIterations = maxIterations;
	}

	// ------------------------------------------------------------------ counts

	/**
	 * Sets a node's table from counts (issue #737), with the prior. The counts are in the order of
	 * the table's cells, the order of {@code getProbabilityFunction().getValues()}: the node's own
	 * state changes fastest, then its first parent's, and so on.
	 *
	 * @param nodeName the node.
	 * @param counts one count per cell, 0 or more.
	 * @throws IllegalArgumentException for an unknown node, a decision or utility node, a wrong
	 *         number of counts, or a negative count.
	 */
	public void fitFromCounts(String nodeName, double[] counts) {
		ProbabilisticNode node = fittableNode(nodeName);
		PotentialTable table = node.getProbabilityFunction();
		if (counts == null || counts.length != table.tableSize()) {
			throw new IllegalArgumentException(nodeName + " has " + table.tableSize() + " cells; "
					+ (counts == null ? "no" : String.valueOf(counts.length)) + " counts given");
		}
		for (double count : counts) {
			checkNonNegative(count, "count");
		}
		Family family = new Family(node, null);
		family.alpha = alpha(node, new LinkedHashMap<String, String>());
		family.complete = counts.clone();
		family.setTable(family.complete);
	}

	/**
	 * Counts of a node's table, with one parent configuration per row (issue #737): the same
	 * order as {@link #fitFromCounts(String, double[])}, given as {@code counts[column][state]},
	 * where {@code column} enumerates the parents' states with the first parent fastest.
	 *
	 * @see #fitFromCounts(String, double[])
	 */
	public void fitFromCounts(String nodeName, double[][] counts) {
		int states = fittableNode(nodeName).getStatesSize();
		double[] flat = new double[counts.length * states];
		for (int column = 0; column < counts.length; column++) {
			if (counts[column].length != states) {
				throw new IllegalArgumentException(nodeName + " has " + states + " states; column " + column
						+ " has " + counts[column].length + " counts");
			}
			System.arraycopy(counts[column], 0, flat, column * states, states);
		}
		fitFromCounts(nodeName, flat);
	}

	// ------------------------------------------------------------------ data

	/**
	 * Fits every node that has a column, from rows of state names.
	 *
	 * @param columns the column names, matched to node names.
	 * @param rows one array of state names per row, in the order of {@code columns}; null,
	 *        {@code ""} and {@code "?"} are missing values.
	 * @param counts how many cases each row stands for (aggregate counts), or null for one each.
	 * @return what was fitted and how.
	 * @throws IllegalArgumentException for a row of the wrong length, a state a node does not
	 *         have, a column named twice, or a negative count.
	 */
	public Report fit(String[] columns, List<String[]> rows, int[] counts) {
		int[] columnNode = new int[columns.length];
		List<Node> nodes = net.getNodes();
		Map<String, Integer> seen = new HashMap<String, Integer>();
		for (int c = 0; c < columns.length; c++) {
			if (seen.put(columns[c], c) != null) {
				throw new IllegalArgumentException("Column " + columns[c] + " is given twice");
			}
			Node node = net.getNode(columns[c]);
			// only chance nodes take data; other columns are ignored
			boolean chance = node instanceof ProbabilisticNode && !(node instanceof DecisionNode);
			columnNode[c] = chance ? nodes.indexOf(node) : -1;
		}
		int[][] data = new int[rows.size()][nodes.size()];
		for (int r = 0; r < rows.size(); r++) {
			String[] row = rows.get(r);
			if (row.length != columns.length) {
				throw new IllegalArgumentException("Row " + (r + 1) + " has " + row.length + " values for "
						+ columns.length + " columns");
			}
			Arrays.fill(data[r], -1);
			for (int c = 0; c < columns.length; c++) {
				if (columnNode[c] < 0 || row[c] == null || MISSING.contains(row[c].trim())) {
					continue;
				}
				Node node = nodes.get(columnNode[c]);
				int state = stateIndex(node, row[c].trim());
				if (state < 0) {
					throw new IllegalArgumentException("Row " + (r + 1) + ": " + node.getName() + " has no state "
							+ row[c]);
				}
				data[r][columnNode[c]] = state;
			}
		}
		boolean[] hasColumn = new boolean[nodes.size()];
		List<String> ignored = new ArrayList<String>();
		for (int c = 0; c < columns.length; c++) {
			if (columnNode[c] >= 0) {
				hasColumn[columnNode[c]] = true;
			} else {
				ignored.add(columns[c]);
			}
		}
		return fit(data, hasColumn, weights(counts, rows.size()), ignored);
	}

	/**
	 * Fits every node that has a column, from a matrix of state indexes, as
	 * {@link TextModeConstructionController} reads a data file
	 * ({@code getVariablesList()}, {@code getMatrix()}, {@code getRepeatingRows()}). States are
	 * matched by name, so the columns' states may be in another order than the nodes'.
	 *
	 * @param columns the variables of the data, giving their names and states; for example the
	 *        {@code LearningNode}s of the data file. A {@link LearningNode}'s values are in matrix
	 *        column {@link LearningNode#getPos()}, and one that does not take part
	 *        ({@code getParticipa()} false) or holds the repetition counts is skipped; any other
	 *        node's values are in the column of its index in this list.
	 * @param matrix one row per case, one state index of the column's variable per column; -1 is a
	 *        missing value.
	 * @param counts how many cases each row stands for, or null for one each (with
	 *        {@code TextModeConstructionController}: {@code getRepeatingRows()} if
	 *        {@code isCompacted()}, else null).
	 * @return what was fitted and how.
	 */
	public Report fit(List<? extends INode> columns, int[][] matrix, int[] counts) {
		List<INode> used = new ArrayList<INode>();
		List<Integer> positions = new ArrayList<Integer>();
		for (int c = 0; c < columns.size(); c++) {
			INode column = columns.get(c);
			if (column instanceof LearningNode) {
				LearningNode variable = (LearningNode) column;
				if (variable.getParticipa() && !variable.getRep()) {
					used.add(variable);
					positions.add(variable.getPos());
				}
			} else {
				used.add(column);
				positions.add(c);
			}
		}
		String[] names = new String[used.size()];
		for (int c = 0; c < names.length; c++) {
			names[c] = used.get(c).getName();
		}
		List<String[]> rows = new ArrayList<String[]>(matrix.length);
		for (int[] line : matrix) {
			String[] row = new String[names.length];
			for (int c = 0; c < names.length; c++) {
				int state = line[positions.get(c)];
				row[c] = state < 0 ? null : used.get(c).getStateAt(state);
			}
			rows.add(row);
		}
		return fit(names, rows, counts);
	}

	private Report fit(int[][] data, boolean[] hasColumn, double[] weights, List<String> ignoredColumns) {
		List<Node> nodes = net.getNodes();
		Report report = new Report();
		report.ignoredColumns.addAll(ignoredColumns);
		for (double weight : weights) {
			report.cases += weight;
		}
		report.rows = data.length;

		// the families to fit, with their priors read before any table changes
		List<Family> families = new ArrayList<Family>();
		for (int i = 0; i < nodes.size(); i++) {
			if (!hasColumn[i]) {
				continue; // only chance nodes get a column
			}
			Family family = new Family((ProbabilisticNode) nodes.get(i), nodes);
			family.alpha = alpha(family.node, report.priorNotes);
			families.add(family);
		}

		// complete rows are counted once; distinct incomplete rows are kept for EM
		Map<String, Pattern> incomplete = new LinkedHashMap<String, Pattern>();
		for (int r = 0; r < data.length; r++) {
			boolean anyIncomplete = false;
			for (Family family : families) {
				if (!family.countIfComplete(data[r], weights[r])) {
					anyIncomplete = true;
				}
			}
			if (anyIncomplete) {
				report.rowsWithMissingValues++;
				String key = Arrays.toString(data[r]);
				Pattern pattern = incomplete.get(key);
				if (pattern == null) {
					pattern = new Pattern(data[r]);
					incomplete.put(key, pattern);
				}
				pattern.weight += weights[r];
			}
		}

		// a column with no value in any row that counts says no more about its variable than no column (#4639)
		boolean[] observed = new boolean[hasColumn.length];
		for (int r = 0; r < data.length; r++) {
			for (int i = 0; i < observed.length; i++) {
				observed[i] |= hasColumn[i] && data[r][i] >= 0 && weights[r] > 0;
			}
		}

		boolean em = !incomplete.isEmpty() && !families.isEmpty();
		for (Family family : families) {
			if (em) {
				// EM starts from the complete rows where they say something, and from the current
				// table elsewhere (hidden parents, columns without complete rows)
				family.startEm(observed);
			} else {
				family.setTable(family.complete);
			}
			report.fitted.add(family.node.getName());
		}
		if (em) {
			runEm(families, new ArrayList<Pattern>(incomplete.values()), report);
		}
		for (Family family : families) {
			// the counts the final table was made from (#803)
			report.counts.put(family.node.getName(), (em ? family.expected : family.complete).clone());
		}
		return report;
	}

	/** EM over the distinct incomplete rows; the tables already hold the start (see {@link Family#startEm(boolean[])}). */
	private void runEm(List<Family> families, List<Pattern> patterns, Report report) {
		List<Node> nodes = net.getNodes();
		double change = Double.POSITIVE_INFINITY;
		int iteration = 0;
		while (change > tolerance && iteration < maxIterations) {
			iteration++;
			for (Family family : families) {
				family.expected = family.complete.clone();
			}
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			for (Family family : families) {
				family.findClique(net);
			}
			double impossible = 0;
			for (Pattern pattern : patterns) {
				algorithm.reset();
				for (int i = 0; i < nodes.size(); i++) {
					if (pattern.states[i] >= 0) {
						((ProbabilisticNode) nodes.get(i)).addFinding(pattern.states[i]);
					}
				}
				boolean possible;
				try {
					algorithm.propagate();
					possible = true;
				} catch (RuntimeException e) {
					possible = false;
				}
				// read every family's posterior first, so an impossible pattern adds nothing at all
				List<double[]> posteriors = new ArrayList<double[]>(families.size());
				for (Family family : families) {
					double[] posterior = null;
					if (possible && !family.isComplete(pattern.states)) {
						posterior = family.posterior();
						possible = posterior != null;
					}
					posteriors.add(posterior);
				}
				if (!possible) {
					impossible += pattern.weight;
					continue;
				}
				for (int f = 0; f < families.size(); f++) {
					if (posteriors.get(f) != null) {
						families.get(f).add(posteriors.get(f), pattern.weight);
					}
				}
			}
			algorithm.reset();
			change = 0;
			for (Family family : families) {
				change = Math.max(change, family.setTable(family.expected));
			}
			report.casesWithImpossibleEvidence = impossible;
		}
		report.emIterations = iteration;
		report.emConverged = change <= tolerance;
		// leave the network compiled with its new tables
		new JunctionTreeAlgorithm(net).run();
	}

	// ------------------------------------------------------------------ prior

	/**
	 * @return the Dirichlet parameters of the node's cells, in the order of its table.
	 */
	private double[] alpha(ProbabilisticNode node, Map<String, String> notes) {
		PotentialTable table = node.getProbabilityFunction();
		double[] alpha = new double[table.tableSize()];
		int states = node.getStatesSize();
		if (priorNet == null) {
			Arrays.fill(alpha, uniformPseudoCounts);
			return alpha;
		}
		String problem = null;
		Node priorNode = priorNet.getNode(node.getName());
		PotentialTable priorTable = null;
		int[] variableMap = null;
		int[][] stateMap = null;
		if (!(priorNode instanceof ProbabilisticNode)) {
			problem = "no such node in the prior network";
		} else {
			priorTable = ((ProbabilisticNode) priorNode).getProbabilityFunction();
			if (priorTable.getVariablesSize() != table.getVariablesSize()) {
				problem = "other parents in the prior network";
			} else {
				variableMap = new int[table.getVariablesSize()];
				stateMap = new int[table.getVariablesSize()][];
				for (int v = 0; v < table.getVariablesSize() && problem == null; v++) {
					INode variable = table.getVariableAt(v);
					variableMap[v] = -1;
					for (int p = 0; p < priorTable.getVariablesSize(); p++) {
						if (priorTable.getVariableAt(p).getName().equals(variable.getName())) {
							variableMap[v] = p;
						}
					}
					if (variableMap[v] < 0) {
						problem = "other parents in the prior network";
					} else {
						stateMap[v] = mapStates(variable, priorTable.getVariableAt(variableMap[v]));
						if (stateMap[v] == null) {
							problem = "other states of " + variable.getName() + " in the prior network";
						}
					}
				}
			}
		}
		if (problem != null) {
			notes.put(node.getName(), "uniform prior: " + problem);
			Arrays.fill(alpha, priorWeight / states);
			return alpha;
		}
		int[] coord = new int[table.getVariablesSize()];
		int[] priorCoord = new int[coord.length];
		for (int cell = 0; cell < alpha.length; cell++) {
			coord = table.getMultidimensionalCoord(cell, coord);
			for (int v = 0; v < coord.length; v++) {
				priorCoord[variableMap[v]] = stateMap[v][coord[v]];
			}
			alpha[cell] = priorWeight * priorTable.getValue(priorCoord);
		}
		// a prior column that is not a distribution would change the weight: rescale it
		for (int start = 0; start < alpha.length; start += states) {
			double sum = 0;
			for (int k = 0; k < states; k++) {
				sum += alpha[start + k];
			}
			for (int k = 0; k < states; k++) {
				alpha[start + k] = sum > 0 ? alpha[start + k] * priorWeight / sum : priorWeight / states;
			}
		}
		return alpha;
	}

	/**
	 * @return for each state of {@code variable}, the index of the state with the same name in
	 *         {@code prior}; null if the prior lacks a state name or has another number of states.
	 */
	private static int[] mapStates(INode variable, INode prior) {
		if (variable.getStatesSize() != prior.getStatesSize()) {
			return null;
		}
		int[] map = new int[variable.getStatesSize()];
		for (int s = 0; s < map.length; s++) {
			map[s] = stateIndex(prior, variable.getStateAt(s));
			if (map[s] < 0) {
				// never guess by position: a renamed or reordered state would silently swap numbers
				return null;
			}
		}
		return map;
	}

	// ------------------------------------------------------------------ helpers

	private ProbabilisticNode fittableNode(String nodeName) {
		Node node = net.getNode(nodeName);
		if (node == null) {
			throw new IllegalArgumentException("No node is named " + nodeName);
		}
		if (!(node instanceof ProbabilisticNode) || node instanceof DecisionNode) {
			throw new IllegalArgumentException(nodeName + " is not a chance node");
		}
		return (ProbabilisticNode) node;
	}

	private static int stateIndex(INode node, String state) {
		for (int s = 0; s < node.getStatesSize(); s++) {
			if (node.getStateAt(s).equals(state)) {
				return s;
			}
		}
		return -1;
	}

	private static double[] weights(int[] counts, int rows) {
		double[] weights = new double[rows];
		if (counts == null) {
			Arrays.fill(weights, 1);
			return weights;
		}
		if (counts.length != rows) {
			throw new IllegalArgumentException(counts.length + " counts for " + rows + " rows");
		}
		for (int r = 0; r < rows; r++) {
			checkNonNegative(counts[r], "count");
			weights[r] = counts[r];
		}
		return weights;
	}

	private static void checkNonNegative(double value, String what) {
		if (!(value >= 0) || Double.isInfinite(value)) {
			throw new IllegalArgumentException("The " + what + " must be 0 or more, not " + value);
		}
	}

	/** A distinct incomplete row and the cases it stands for. */
	private static class Pattern {
		final int[] states;
		double weight;

		Pattern(int[] states) {
			this.states = states;
		}
	}

	/** A node and its parents: their counts, prior and table. */
	private static class Family {
		final ProbabilisticNode node;
		final PotentialTable table;
		/** Index in the network's node list of each table variable (the node first). */
		final int[] nodeIndex;
		double[] alpha;
		double[] complete;
		double[] expected;
		/** A clique of the current junction tree that holds the whole family. */
		Clique clique;

		Family(ProbabilisticNode node, List<Node> nodes) {
			this.node = node;
			this.table = node.getProbabilityFunction();
			this.complete = new double[table.tableSize()];
			this.nodeIndex = new int[table.getVariablesSize()];
			if (nodes != null) {
				for (int v = 0; v < nodeIndex.length; v++) {
					nodeIndex[v] = nodes.indexOf(table.getVariableAt(v));
				}
			}
		}

		boolean isComplete(int[] row) {
			for (int index : nodeIndex) {
				if (index < 0 || row[index] < 0) {
					return false;
				}
			}
			return true;
		}

		/** Counts the row if the family is known in it; returns whether it was. */
		boolean countIfComplete(int[] row, double weight) {
			if (!isComplete(row)) {
				return false;
			}
			int[] coord = new int[nodeIndex.length];
			for (int v = 0; v < coord.length; v++) {
				coord[v] = row[nodeIndex[v]];
			}
			complete[table.getLinearCoord(coord)] += weight;
			return true;
		}

		/**
		 * Finds a clique of the network's junction tree that holds the whole family; there is one,
		 * since compiling moralizes the network.
		 */
		void findClique(ProbabilisticNetwork net) {
			clique = null;
			for (Clique candidate : net.getJunctionTree().getCliques()) {
				boolean all = true;
				for (int v = 0; v < table.getVariablesSize() && all; v++) {
					all = candidate.getNodesList().contains(table.getVariableAt(v));
				}
				if (all && (clique == null || candidate.getProbabilityFunction().tableSize() < clique
						.getProbabilityFunction().tableSize())) {
					clique = candidate;
				}
			}
			if (clique == null) {
				throw new IllegalStateException("No clique holds the family of " + node.getName());
			}
		}

		/**
		 * The family's posterior given the propagated evidence, read from a clique that holds the
		 * family and normalized; null if the evidence was impossible.
		 */
		double[] posterior() {
			PotentialTable cliqueTable = clique.getProbabilityFunction();
			int[] position = new int[nodeIndex.length];
			for (int v = 0; v < position.length; v++) {
				position[v] = cliqueTable.getVariableIndex((Node) table.getVariableAt(v));
			}
			double[] posterior = new double[table.tableSize()];
			int[] cliqueCoord = new int[cliqueTable.getVariablesSize()];
			int[] coord = new int[position.length];
			double total = 0;
			for (int cell = 0; cell < cliqueTable.tableSize(); cell++) {
				double value = cliqueTable.getValue(cell);
				if (value == 0) {
					continue;
				}
				cliqueCoord = cliqueTable.getMultidimensionalCoord(cell, cliqueCoord);
				for (int v = 0; v < position.length; v++) {
					coord[v] = cliqueCoord[position[v]];
				}
				posterior[table.getLinearCoord(coord)] += value;
				total += value;
			}
			if (!(total > 0) || Double.isNaN(total)) {
				return null;
			}
			for (int cell = 0; cell < posterior.length; cell++) {
				posterior[cell] /= total;
			}
			return posterior;
		}

		/** Adds {@code weight} times a posterior to the expected counts. */
		void add(double[] posterior, double weight) {
			for (int cell = 0; cell < posterior.length; cell++) {
				expected[cell] += weight * posterior[cell];
			}
		}

		/**
		 * Sets the table EM starts from. A column with complete rows gets their estimate; a
		 * column without (always so when a family member has no value, i.e. a hidden parent)
		 * keeps the network's current numbers, so EM can tell the hidden parent's states apart, or
		 * starts even where those are all zeros. If
		 * the family has a hidden member and all its current columns are equal (a uniform table,
		 * say), EM could not break that symmetry, so the columns are moved apart by a small
		 * deterministic amount.
		 */
		void startEm(boolean[] observed) {
			int states = node.getStatesSize();
			float[] current = table.getValues().clone();
			setTable(complete);
			for (int start = 0; start < complete.length; start += states) {
				double cases = 0;
				for (int k = 0; k < states; k++) {
					cases += complete[start + k];
				}
				if (cases == 0) {
					double kept = 0;
					for (int k = 0; k < states; k++) {
						kept += current[start + k];
					}
					// a column of zeros is no table yet, as in a newly learned network: it starts even (#4639)
					for (int k = 0; k < states; k++) {
						table.setValue(start + k, kept == 0 ? 1f / states : current[start + k]);
					}
				}
			}
			boolean hidden = false;
			for (int index : nodeIndex) {
				hidden |= index < 0 || !observed[index];
			}
			if (hidden && complete.length > states && columnsAreEqual(table.getValues(), states)) {
				Random random = new Random(SYMMETRY_SEED + node.getName().hashCode());
				for (int start = 0; start < complete.length; start += states) {
					double sum = 0;
					double[] column = new double[states];
					for (int k = 0; k < states; k++) {
						column[k] = table.getValue(start + k) * (0.5 + random.nextDouble()) + 1e-3;
						sum += column[k];
					}
					for (int k = 0; k < states; k++) {
						table.setValue(start + k, (float) (column[k] / sum));
					}
				}
			}
		}

		private static boolean columnsAreEqual(float[] values, int states) {
			for (int start = states; start < values.length; start += states) {
				for (int k = 0; k < states; k++) {
					if (Math.abs(values[start + k] - values[k]) > 1e-6) {
						return false;
					}
				}
			}
			return true;
		}

		/**
		 * Sets the table to the posterior mean given these counts; returns the largest change of
		 * any probability.
		 */
		double setTable(double[] counts) {
			int states = node.getStatesSize();
			double change = 0;
			for (int start = 0; start < counts.length; start += states) {
				double sum = 0;
				for (int k = 0; k < states; k++) {
					sum += counts[start + k] + alpha[start + k];
				}
				for (int k = 0; k < states; k++) {
					double p = sum > 0 ? (counts[start + k] + alpha[start + k]) / sum : 1.0 / states;
					change = Math.max(change, Math.abs(p - table.getValue(start + k)));
					table.setValue(start + k, (float) p);
				}
			}
			return change;
		}
	}

	/** What a fit did. */
	public static class Report {
		private final List<String> fitted = new ArrayList<String>();
		private final Map<String, String> priorNotes = new LinkedHashMap<String, String>();
		private final List<String> ignoredColumns = new ArrayList<String>();
		private int rows;
		private double cases;
		private int rowsWithMissingValues;
		private int emIterations;
		private boolean emConverged = true;
		private double casesWithImpossibleEvidence;
		private final Map<String, double[]> counts = new HashMap<String, double[]>();

		/** @return the nodes whose tables were fitted. */
		public List<String> getFitted() {
			return Collections.unmodifiableList(fitted);
		}

		/** @return nodes whose prior is not the one asked for (uniform instead), and why. */
		public Map<String, String> getPriorNotes() {
			return Collections.unmodifiableMap(priorNotes);
		}

		/** @return columns that match no chance node. */
		public List<String> getIgnoredColumns() {
			return Collections.unmodifiableList(ignoredColumns);
		}

		/** @return the number of rows. */
		public int getRows() {
			return rows;
		}

		/** @return the number of cases: the rows weighted by their counts. */
		public double getCases() {
			return cases;
		}

		/** @return the rows with a missing value in a fitted family. */
		public int getRowsWithMissingValues() {
			return rowsWithMissingValues;
		}

		/** @return the EM iterations run; 0 when no row had a missing value. */
		public int getEmIterations() {
			return emIterations;
		}

		/** @return false if EM stopped at the iteration limit before converging. */
		public boolean isEmConverged() {
			return emConverged;
		}

		/**
		 * The counts a fitted table was made from, without the prior (issue #803): the counts of the
		 * rows where the family is known plus, when EM ran, the expected counts of the other rows from
		 * its last iteration. They are in the order of the table's cells (see
		 * {@link ParameterFitter#fitFromCounts(String, double[])}). Each table is the posterior mean
		 * of its counts and the prior, so these are the numbers to save as a network's count tables.
		 *
		 * @param nodeName a fitted node (see {@link #getFitted()}).
		 * @return a copy of its counts, or null if the node was not fitted.
		 */
		public double[] getCounts(String nodeName) {
			double[] values = counts.get(nodeName);
			return values == null ? null : values.clone();
		}

		/** @return cases whose known values the network gives probability 0; EM skipped them. */
		public double getCasesWithImpossibleEvidence() {
			return casesWithImpossibleEvidence;
		}

		@Override
		public String toString() {
			StringBuilder text = new StringBuilder("Fitted ").append(fitted.size()).append(" tables from ")
					.append(rows).append(" rows");
			if (cases != rows) {
				text.append(" (").append(cases).append(" cases)");
			}
			if (rowsWithMissingValues > 0) {
				text.append("; ").append(rowsWithMissingValues).append(" rows with missing values, EM ")
						.append(emConverged ? "converged in " : "stopped after ").append(emIterations)
						.append(" iterations");
			}
			if (casesWithImpossibleEvidence > 0) {
				text.append("; ").append(casesWithImpossibleEvidence).append(" cases skipped as impossible");
			}
			if (!priorNotes.isEmpty()) {
				text.append("; ").append(priorNotes);
			}
			if (!ignoredColumns.isEmpty()) {
				text.append("; ignored columns ").append(ignoredColumns);
			}
			return text.toString();
		}
	}
}
