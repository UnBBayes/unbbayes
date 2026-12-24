package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.id.DecisionNode;

/**
 * Tells whether findings are too improbable to compute with in a network with decisions, where the engine works in float only. If they
 * are so under one option of an open decision, the numbers of that option are lost, and its expected utility reads 0. The total of the
 * network, which the engine checks, can look normal all the same.
 */
final class OptionWeights {

	/** ln(1e-20), the limit of the engine for the total of all findings: above it, cells that a float loses don't count */
	private static final double LEAST = -20 * Math.log(10);

	/** With more combinations of open decisions and what is known when they are made, nothing is computed: they count as lost. */
	private static final int MOST_COMBINATIONS = 1000;

	private final ProbabilisticNetwork network;
	private final Map<Node, double[]> logTables;
	/** the decisions that aren't made, and what will be known when they are */
	private final Set<Node> open = new LinkedHashSet<Node>();

	private OptionWeights(ProbabilisticNetwork network, Map<Node, double[]> logTables) {
		this.network = network;
		this.logTables = logTables;
		for (Node node : network.getNodes()) {
			if (node instanceof DecisionNode && !isFixed(node)) {
				for (INode parent : node.getParentNodes()) {
					if (!isFixed((Node) parent)) {
						open.add((Node) parent);
					}
				}
				open.add(node);
			}
		}
	}

	/**
	 * @param network has its findings
	 * @param logTables the exact logarithms of some of its tables
	 * @return whether the findings are possible under some option, but so improbable that numbers may be lost; false without decisions
	 */
	static boolean areLost(ProbabilisticNetwork network, Map<Node, double[]> logTables) {
		OptionWeights weights = new OptionWeights(network, logTables);
		return network.getNodes().stream().anyMatch(DecisionNode.class::isInstance) && !weights.isSafe() && weights.isOneLost();
	}

	private static boolean isFixed(Node node) {
		TreeVariable variable = (TreeVariable) node;
		return variable.hasEvidence() && !variable.hasLikelihood() && variable.getVectorFinding() == null && !variable.isNegativeFinding();
	}

	/** @return what the finding of a node multiplies each of its states with; null if it has none */
	private static double[] finding(Node node) {
		TreeVariable variable = (TreeVariable) node;
		float[] vector = variable.hasLikelihood() ? variable.getLikelihood() : variable.getVectorFinding();
		if (vector == null && !variable.hasEvidence()) {
			return null;
		}
		double[] result = new double[node.getStatesSize()];
		for (int i = 0; i < result.length; i++) {
			result[i] = vector != null ? vector[i] : (i == variable.getEvidence()) != variable.isNegativeFinding() ? 1 : 0;
		}
		return result;
	}

	private static PotentialTable table(Node node) {
		return (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
	}

	private double[] logTable(Node node) {
		double[] logs = logTables.get(node);
		if (logs == null) {
			logs = new double[table(node).tableSize()];
			for (int i = 0; i < logs.length; i++) {
				logs[i] = Math.log(table(node).getValue(i));
			}
		}
		return logs;
	}

	/**
	 * Enough for most findings, without computing anything: no option can have less than the product of what each finding has in the
	 * row where it is least probable. It says nothing if a finding is impossible in some row.
	 */
	private boolean isSafe() {
		double least = 0;
		for (Node node : network.getNodes()) {
			double[] finding = node instanceof ProbabilisticNode ? finding(node) : null;
			if (finding == null) {
				continue;
			}
			double[] logs = logTable(node);
			double leastRow = Double.POSITIVE_INFINITY;
			for (int start = 0; start < logs.length; start += finding.length) {
				double row = Double.NEGATIVE_INFINITY;
				for (int i = 0; i < finding.length; i++) {
					row = Expression.logOfSum(row, logs[start + i] + Math.log(finding[i]));
				}
				leastRow = Math.min(leastRow, row);
			}
			least += leastRow;
		}
		return least >= LEAST;
	}

	/**
	 * Computes how probable the findings are for each combination of the open decisions and what is known then. It does so in a network
	 * of chance nodes only, where the engine has a second pass with logarithms. What is known then can be nearly impossible by itself,
	 * whatever the findings are. Losing that is no harm, as it adds nothing that counts to an expected utility. The findings of an
	 * option as a whole must not be lost, though.
	 */
	private boolean isOneLost() {
		long combinations = 1;
		for (Node node : open) {
			combinations *= node.getStatesSize();
			if (combinations > MOST_COMBINATIONS) {
				return true;
			}
		}
		Map<Node, Node> twins = new IdentityHashMap<Node, Node>();
		ProbabilisticNetwork chances = chances(twins);
		Map<Node, double[]> twinLogs = new IdentityHashMap<Node, double[]>();
		logTables.forEach((node, logs) -> twinLogs.put(twins.get(node), logs));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(chances);
		algorithm.run();

		List<Node> nodes = new ArrayList<Node>(open);
		int[] state = new int[nodes.size()];
		Map<List<Integer>, Double> options = new HashMap<List<Integer>, Double>();
		for (long i = 0; i < combinations; i++) {
			if (isAllowed(nodes, state)) {
				double weight = weight(algorithm, chances, twins, twinLogs, nodes, state, true);
				if (Double.isNaN(weight)) {
					return true;
				}
				if (weight > Double.NEGATIVE_INFINITY) {
					if (weight < LEAST && !(weight(algorithm, chances, twins, twinLogs, nodes, state, false) < LEAST)) {
						return true;
					}
					options.merge(options(nodes, state), weight, Expression::logOfSum);
				}
			}
			for (int j = 0; j < state.length && ++state[j] == nodes.get(j).getStatesSize(); j++) {
				state[j] = 0;
			}
		}
		return options.values().stream().anyMatch(weight -> weight < LEAST);
	}

	/** @return the options in a combination, without what is known when the decisions are made */
	private static List<Integer> options(List<Node> nodes, int[] state) {
		List<Integer> options = new ArrayList<Integer>();
		for (int i = 0; i < state.length; i++) {
			if (nodes.get(i) instanceof DecisionNode) {
				options.add(state[i]);
			}
		}
		return options;
	}

	/** @return the logarithm of the probability of a combination, together with the findings or without them; NaN if it isn't known */
	private double weight(JunctionTreeAlgorithm algorithm, ProbabilisticNetwork chances, Map<Node, Node> twins,
			Map<Node, double[]> twinLogs, List<Node> nodes, int[] state, boolean withFindings) {
		algorithm.reset();
		((JunctionTree) chances.getJunctionTree()).setLogTables(twinLogs);
		enter(twins, nodes, state, withFindings);
		algorithm.propagate();
		return chances.getJunctionTree().getLogN();
	}

	/** @return whether the findings on the open nodes themselves, such as a range, leave these states */
	private static boolean isAllowed(List<Node> nodes, int[] state) {
		for (int i = 0; i < state.length; i++) {
			double[] finding = finding(nodes.get(i));
			if (finding != null && !(finding[state[i]] > 0)) {
				return false;
			}
		}
		return true;
	}

	private void enter(Map<Node, Node> twins, List<Node> nodes, int[] state, boolean withFindings) {
		for (Node node : twins.keySet()) {
			TreeVariable twin = (TreeVariable) twins.get(node);
			double[] finding = finding(node);
			if (open.contains(node)) {
				twin.addFinding(state[nodes.indexOf(node)]);
			} else if (isFixed(node) && (withFindings || node instanceof DecisionNode)) {
				twin.addFinding(((TreeVariable) node).getEvidence());
			} else if (finding != null && withFindings) {
				float[] vector = new float[finding.length];
				for (int i = 0; i < vector.length; i++) {
					vector[i] = (float) finding[i];
				}
				twin.addLikeliHood(vector);
			}
		}
	}

	/** The network without its utilities. A decision becomes a node without parents, whose options are equally probable. */
	private ProbabilisticNetwork chances(Map<Node, Node> twins) {
		ProbabilisticNetwork result = new ProbabilisticNetwork(network.getName());
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable) {
				ProbabilisticNode twin = new ProbabilisticNode();
				twin.setName(node.getName());
				NumericTables.states(node).forEach(twin::appendState);
				twin.getProbabilityFunction().addVariable(twin);
				result.addNode(twin);
				twins.put(node, twin);
			}
		}
		twins.forEach((node, twin) -> {
			PotentialTable cells = table(twin);
			if (node instanceof DecisionNode) {
				for (int i = 0; i < cells.tableSize(); i++) {
					cells.setValue(i, 1f / cells.tableSize());
				}
				return;
			}
			for (int i = 1; i < table(node).getVariablesSize(); i++) {
				try {
					result.addEdge(new Edge(twins.get(table(node).getVariableAt(i)), twin));
				} catch (InvalidParentException e) {
					throw new IllegalStateException(e); // the network has this arc, so its copy can too
				}
			}
			for (int i = 0; i < cells.tableSize(); i++) {
				cells.setValue(i, table(node).getValue(i));
			}
		});
		return result;
	}
}
