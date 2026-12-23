package unbbayes.learning;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Greedy hill-climbing structure search (issue #377). Starting from the variables' current parents
 * (normally none), each step applies the single arc change that most improves the score: adding,
 * deleting or reversing one arc, keeping the graph acyclic and every variable within
 * {@link LearningNode#getNumMaxParents()}. It stops when no change improves the score.
 * <p>
 * Unlike {@link K2}, it needs no variable order; unlike {@link B}, it can also delete and reverse
 * arcs. The score is any decomposable metric of {@link ScoringToolkit}, through
 * {@link #getG(LearningNode, ArrayList)}, so only the families an operation touches are rescored.
 * Like K2 and B, it records the result in each variable's parent list.
 * <p>
 * With {@link StructureConstraints} (issue #737) the search starts from the required arcs, never
 * deletes or reverses them, never adds a forbidden arc or one against the order, and drops forbidden
 * arcs from its start. Required arcs do not count against the parent limit.
 *
 * @deprecated since Learning 1.15.0 (#889): {@link AlgorithmController} runs every hill-climbing search
 *             through {@link LocalSearchToolkit} ({@code unbbayes.learning.search.HillClimbingSearch}), which
 *             learns the same networks on every score (HillClimbingParityTest) and adds restarts, perturbation
 *             and candidate parents. This class stays for code that calls it directly, and is removed in 2.0.0.
 */
@Deprecated
public class HillClimbing extends ScoringToolkit {

	/** Safety limit on the number of arc changes. */
	public static final int MAX_STEPS = 10000;

	/** Smallest score gain that counts as an improvement, against floating-point noise. */
	private static final double MIN_GAIN = 1e-9;

	private final List<Node> variablesVector;
	private final double[] familyScore;
	private final StructureConstraints constraints;
	private int steps;

	/**
	 * Runs the search.
	 *
	 * @param variables the variables; their parent lists hold the start and receive the result.
	 * @param dataBase the data, one row per case.
	 * @param vector how many times each row repeats, if compacted.
	 * @param caseNumber number of cases.
	 * @param metric a {@link AlgorithmController.METRICS} name, e.g. "MDL" or "BDEU:10".
	 * @param param not used (K2 uses it as its threshold); may be null.
	 * @param compacted whether {@code vector} holds row counts.
	 */
	public HillClimbing(List<Node> variables, int[][] dataBase, int[] vector, long caseNumber,
			String metric, String param, boolean compacted) {
		this(variables, dataBase, vector, caseNumber, metric, param, compacted, null);
	}

	/**
	 * Runs the search under background knowledge (issue #737).
	 *
	 * @param variables the variables; their parent lists hold the start and receive the result.
	 * @param dataBase the data, one row per case.
	 * @param vector how many times each row repeats, if compacted.
	 * @param caseNumber number of cases.
	 * @param metric a {@link AlgorithmController.METRICS} name, e.g. "MDL" or "BDEU:10".
	 * @param param not used; may be null.
	 * @param compacted whether {@code vector} holds row counts.
	 * @param constraints required and forbidden arcs and an order; null or empty for none.
	 * @throws IllegalArgumentException if the constraints name unknown variables, contradict
	 *         themselves or require a cycle (see {@link StructureConstraints#check}).
	 */
	public HillClimbing(List<Node> variables, int[][] dataBase, int[] vector, long caseNumber,
			String metric, String param, boolean compacted, StructureConstraints constraints) {
		this(variables, dataBase, vector, caseNumber, metric, param, compacted, constraints, null);
	}

	/**
	 * Runs the search under background knowledge, and stops when cancelled (issue #1687).
	 * <p>
	 * The search checks for a cancel before every score, so it stops within one score, not one step. It
	 * is cancelled by {@link CancelFlag#cancel()} or by interrupting the thread that runs it. A
	 * cancelled search gives no network: every variable's parent list goes back to what it held when
	 * this constructor was called, and the constructor throws.
	 *
	 * @param variables the variables; their parent lists hold the start and receive the result.
	 * @param dataBase the data, one row per case.
	 * @param vector how many times each row repeats, if compacted.
	 * @param caseNumber number of cases.
	 * @param metric a {@link AlgorithmController.METRICS} name, e.g. "MDL" or "BDEU:10".
	 * @param param not used; may be null.
	 * @param compacted whether {@code vector} holds row counts.
	 * @param constraints required and forbidden arcs and an order; null or empty for none.
	 * @param cancelFlag the switch that stops the search; null for none (an interrupt still stops it).
	 * @throws IllegalArgumentException if the constraints name unknown variables, contradict
	 *         themselves or require a cycle (see {@link StructureConstraints#check}).
	 * @throws LearningCancelledException if the search was cancelled; the parent lists are as they were.
	 */
	public HillClimbing(List<Node> variables, int[][] dataBase, int[] vector, long caseNumber,
			String metric, String param, boolean compacted, StructureConstraints constraints,
			CancelFlag cancelFlag) {
		setCancelFlag(cancelFlag);
		// the parent lists the search will change, to put back if it is cancelled
		List<List<Node>> start = new ArrayList<List<Node>>();
		for (Node variable : variables) {
			start.add(new ArrayList<Node>(variable.getParents()));
		}
		this.constraints = constraints == null || constraints.isEmpty() ? null : constraints;
		this.variablesVector = variables;
		this.dataBase = dataBase;
		this.vector = vector;
		this.caseNumber = caseNumber;
		this.compacted = compacted;
		familyScore = new double[variables.size()];
		try {
			if (this.constraints != null) {
				applyToStart(variables, this.constraints);
			}
			setMetric(metric);
			for (int i = 0; i < variables.size(); i++) {
				familyScore[i] = score(i, parentsOf(i));
			}
			search();
		} catch (LearningCancelledException cancelled) {
			for (int i = 0; i < variables.size(); i++) {
				List<Node> parents = variables.get(i).getParents();
				parents.clear();
				parents.addAll(start.get(i));
			}
			throw cancelled;
		}
	}

	/** @return how many arc changes the search applied. */
	public int getSteps() {
		return steps;
	}

	/** @return the total score of the learned network (sum of the family scores). */
	public double getScore() {
		double total = 0;
		for (double s : familyScore) {
			total += s;
		}
		return total;
	}

	/**
	 * Checks the constraints, drops forbidden start arcs and adds the required ones to the start.
	 */
	private static void applyToStart(List<Node> variables, StructureConstraints constraints) {
		List<String> names = new ArrayList<String>();
		Map<String, Node> byName = new HashMap<String, Node>();
		for (Node variable : variables) {
			names.add(variable.getName());
			byName.put(variable.getName(), variable);
		}
		constraints.check(names);
		for (Node child : variables) {
			for (Node parent : new ArrayList<Node>(child.getParents())) {
				if (!constraints.isRequired(parent.getName(), child.getName())
						&& !constraints.isAllowed(parent.getName(), child.getName())) {
					child.getParents().remove(parent);
				}
			}
		}
		for (String[] arc : constraints.getRequiredArcs()) {
			Node parent = byName.get(arc[0]);
			Node child = byName.get(arc[1]);
			if (!child.getParents().contains(parent)) {
				child.getParents().add(parent);
			}
		}
		// the start may have had other arcs that close a cycle with the required ones
		if (hasCycle(variables)) {
			throw new IllegalArgumentException(
					"The start structure and the required arcs together make a cycle");
		}
	}

	private static boolean hasCycle(List<Node> variables) {
		for (Node variable : variables) {
			for (Node parent : variable.getParents()) {
				if (reachesThroughParents(parent, variable, null)) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return whether the search may add the arc from -> to. */
	private boolean mayAdd(int from, int to) {
		return constraints == null
				|| constraints.isAllowed(variablesVector.get(from).getName(), variablesVector.get(to).getName());
	}

	/** @return whether the search may delete the arc from -> to. */
	private boolean mayDelete(int from, int to) {
		return constraints == null
				|| !constraints.isRequired(variablesVector.get(from).getName(), variablesVector.get(to).getName());
	}

	/**
	 * @return how many of the variable's parents count against its limit: required parents do not.
	 */
	private int limitedParents(int i) {
		if (constraints == null) {
			return parentsOf(i).size();
		}
		int count = 0;
		String child = variablesVector.get(i).getName();
		for (Node parent : parentsOf(i)) {
			if (!constraints.isRequired(parent.getName(), child)) {
				count++;
			}
		}
		return count;
	}

	private LearningNode variable(int i) {
		return (LearningNode) variablesVector.get(i);
	}

	private ArrayList<Node> parentsOf(int i) {
		return variable(i).getParents();
	}

	private double score(int i, ArrayList<Node> parents) {
		return getG(variable(i), parents);
	}

	/**
	 * The rule of {@code LocalSearch}: the first move must gain more than MIN_GAIN, and a later one must
	 * beat the best by more than MIN_GAIN, so floating-point noise cannot break a near-tie (#883).
	 */
	private static boolean better(double gain, double bestGain, char bestOperation) {
		return bestOperation == 0 ? gain > bestGain : unbbayes.learning.search.LocalSearch.clearlyBetter(gain, bestGain);
	}

	private void search() {
		int n = variablesVector.size();
		while (steps < MAX_STEPS) {
			double bestGain = MIN_GAIN;
			int bestFrom = -1;
			int bestTo = -1;
			char bestOperation = 0;
			double bestToScore = 0;
			double bestFromScore = 0;
			for (int from = 0; from < n; from++) {
				for (int to = 0; to < n; to++) {
					if (from == to) {
						continue;
					}
					ArrayList<Node> toParents = parentsOf(to);
					Node fromNode = variablesVector.get(from);
					if (toParents.contains(fromNode)) {
						if (!mayDelete(from, to)) {
							continue; // a required arc is neither deleted nor reversed
						}
						// delete from -> to
						ArrayList<Node> without = new ArrayList<Node>(toParents);
						without.remove(fromNode);
						double toScore = score(to, without);
						double gain = toScore - familyScore[to];
						if (better(gain, bestGain, bestOperation)) {
							bestGain = gain;
							bestOperation = 'd';
							bestFrom = from;
							bestTo = to;
							bestToScore = toScore;
						}
						// reverse from -> to into to -> from
						if (limitedParents(from) < variable(from).getNumMaxParents() && mayAdd(to, from)
								&& !hasPathAvoidingArc(from, to)) {
							ArrayList<Node> fromParents = new ArrayList<Node>(parentsOf(from));
							fromParents.add(variablesVector.get(to));
							double fromScore = score(from, fromParents);
							gain = (toScore - familyScore[to]) + (fromScore - familyScore[from]);
							if (better(gain, bestGain, bestOperation)) {
								bestGain = gain;
								bestOperation = 'r';
								bestFrom = from;
								bestTo = to;
								bestToScore = toScore;
								bestFromScore = fromScore;
							}
						}
					} else if (limitedParents(to) < variable(to).getNumMaxParents() && mayAdd(from, to)
							&& !isAncestor(to, from)) {
						// add from -> to; a path to ~> from would close a cycle
						ArrayList<Node> with = new ArrayList<Node>(toParents);
						with.add(fromNode);
						double toScore = score(to, with);
						double gain = toScore - familyScore[to];
						if (better(gain, bestGain, bestOperation)) {
							bestGain = gain;
							bestOperation = 'a';
							bestFrom = from;
							bestTo = to;
							bestToScore = toScore;
						}
					}
				}
			}
			if (bestOperation == 0) {
				return;
			}
			Node fromNode = variablesVector.get(bestFrom);
			Node toNode = variablesVector.get(bestTo);
			if (bestOperation == 'a') {
				parentsOf(bestTo).add(fromNode);
			} else {
				parentsOf(bestTo).remove(fromNode);
				if (bestOperation == 'r') {
					parentsOf(bestFrom).add(toNode);
					familyScore[bestFrom] = bestFromScore;
				}
			}
			familyScore[bestTo] = bestToScore;
			steps++;
		}
	}

	/** @return whether there is a directed path from {@code ancestor} to {@code descendant}. */
	private boolean isAncestor(int ancestor, int descendant) {
		return reachesThroughParents(variablesVector.get(descendant), variablesVector.get(ancestor), null);
	}

	/**
	 * @return whether there is a directed path from {@code from} to {@code to} other than the arc
	 * from -> to itself; reversing that arc would then close a cycle.
	 */
	private boolean hasPathAvoidingArc(int from, int to) {
		Node fromNode = variablesVector.get(from);
		Node toNode = variablesVector.get(to);
		Set<Node> visited = new HashSet<Node>();
		visited.add(toNode);
		for (Node parent : toNode.getParents()) {
			if (parent != fromNode && reachesThroughParents(parent, fromNode, visited)) {
				return true;
			}
		}
		return false;
	}

	/** Walks up the parent lists from {@code start}; true if it meets {@code target}. */
	private static boolean reachesThroughParents(Node start, Node target, Set<Node> visited) {
		if (visited == null) {
			visited = new HashSet<Node>();
		}
		List<Node> stack = new ArrayList<Node>();
		stack.add(start);
		while (!stack.isEmpty()) {
			Node node = stack.remove(stack.size() - 1);
			if (node == target) {
				return true;
			}
			if (visited.add(node)) {
				stack.addAll(node.getParents());
			}
		}
		return false;
	}
}
