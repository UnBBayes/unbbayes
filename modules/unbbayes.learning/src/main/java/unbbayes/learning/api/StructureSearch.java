package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.learning.AlgorithmController;
import unbbayes.learning.BootstrapStructureRunner;
import unbbayes.learning.CancelFlag;
import unbbayes.learning.ClassOrientation;
import unbbayes.learning.LearningBudget;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.constraint.PCStable;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/** Gives a request to the learners of today, {@link AlgorithmController} and {@link BootstrapStructureRunner}. */
final class StructureSearch {

	private final LearningRequest request;
	private final CancelFlag cancel;
	private final LearningBudget budget;
	/** The variables in the order in which the learner gets them; each one's position is its column in the matrix. */
	private final List<Node> nodes = new ArrayList<Node>();
	private final int[][] matrix;
	private final int[] counts;

	StructureSearch(LearningRequest request, CancelFlag cancel, LearningBudget budget) {
		this.request = request;
		this.cancel = cancel;
		this.budget = budget;
		LearningData data = request.getData();
		List<String> names = request.getMethod() == LearningMethod.K2 ? request.orderToUse() : request.getVariables();
		matrix = new int[data.getRowCount()][names.size()];
		counts = new int[matrix.length];
		for (int c = 0; c < names.size(); c++) {
			LearningNode node = new LearningNode(names.get(c), c);
			node.setParticipa(true);
			node.removeStates();
			for (String state : data.getStates(names.get(c))) {
				node.appendState(state);
			}
			node.setNumMaxParents(request.getMostParents(names.get(c)));
			nodes.add(node);
			int column = data.indexOf(names.get(c));
			for (int r = 0; r < matrix.length; r++) {
				matrix[r][c] = data.state(r, column);
			}
		}
		for (int r = 0; r < counts.length; r++) {
			counts[r] = data.getCount(r);
		}
	}

	List<LearnedArc> findArcs() {
		LearningMethod method = request.getMethod();
		String[] pamp = { method.paradigm(), method.algorithm(), metric(), parameter() };
		boolean compacted = request.getData().hasCounts();
		if (method.isAveraged()) {
			BootstrapStructureRunner runner = new BootstrapStructureRunner(request.getResamples(),
					request.getShareToKeep(), request.getSeed());
			BootstrapStructureRunner.applyTo(runner.learn(BootstrapStructureRunner.baseLearner(pamp, nodes),
					BootstrapStructureRunner.dataset(nodes, matrix, counts, matrix.length, compacted), cancel, null), nodes);
		} else {
			StructureConstraints facts = request.knowledge();
			if (method == LearningMethod.K2) {
				// the variables are already in an order that fits the tiers, and K2 would change it for them
				facts = facts.copy().setOrder(Collections.<String>emptyList());
			}
			new AlgorithmController(nodes, matrix, counts, matrix.length, pamp, compacted, facts, budget);
			ClassOrientation.orientMutualParents(nodes);
		}
		return arcs();
	}

	private String metric() {
		LearningScore score = request.getScore();
		return score == LearningScore.BDEU ? score.metric() + ":" + request.getEquivalentRows() : score.metric();
	}

	/** The method's settings as today's learners read them; only those that somebody set, so that the rest stays theirs. */
	private String parameter() {
		switch (request.getMethod()) {
		case K2:
			return Double.toString(Math.log10(request.getLeastGain())); // K2 takes the exponent
		case PC_STABLE:
			return request.getSignificance() + (request.isLimitSparseTests() ? "" : ", rows=0");
		case B:
			return "";
		default:
			List<String> options = new ArrayList<String>();
			option(options, LearningSetting.MOST_STEPS, "maxMoves", request.getMostSteps().orElse(0));
			option(options, LearningSetting.TURNING, "turning", request.isTurning() ? 1 : 0);
			option(options, LearningSetting.TABU_LENGTH, "tabu", request.getTabuLength());
			option(options, LearningSetting.STEPS_WITHOUT_GAIN, "maxNoImprovement", request.getStepsWithoutGain());
			option(options, LearningSetting.SIGNIFICANCE, "alpha", request.getSignificance());
			option(options, LearningSetting.MOST_CONDITIONS, "maxCond", request.getMostConditions().orElse(-1));
			if (request.getMethod().getSettings().contains(LearningSetting.RESTARTS) && request.getRestarts() > 0) {
				options.add("restarts=" + request.getRestarts());
				options.add("perturb=" + request.getChangesAtRestart());
				options.add("seed=" + request.getSeed());
			}
			return String.join(",", options);
		}
	}

	private void option(List<String> options, LearningSetting setting, String name, Number value) {
		if (request.isSet(setting) && request.getMethod().getSettings().contains(setting)) {
			options.add(name + "=" + value);
		}
	}

	private List<LearnedArc> arcs() {
		StructureConstraints facts = request.knowledge();
		Pdag learned = ClassOrientation.graphOf(nodes);
		boolean directionsChosen = request.getMethod() == LearningMethod.K2
				|| request.getMethod() != LearningMethod.PC_STABLE && !request.getScore().ratesBothDirectionsEqually();
		Pdag sure = directionsChosen ? learned : sureDirections(learned, facts);
		Map<String, Node> byName = new HashMap<String, Node>();
		for (Node node : nodes) {
			byName.put(node.getName(), node);
		}
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		for (String to : request.getVariables()) {
			for (Node parent : byName.get(to).getParents()) {
				String from = parent.getName();
				if (!facts.isAllowed(from, to)) {
					throw new IllegalStateException("The search gave the arc " + from + " -> " + to + ", which is forbidden");
				}
				arcs.add(new LearnedArc(from, to, sure.isUndirected(from, to), facts.isRequired(from, to)));
			}
		}
		for (String[] arc : facts.getRequiredArcs()) {
			if (!learned.isDirected(arc[0], arc[1])) {
				throw new IllegalStateException("The search left out the arc " + arc[0] + " -> " + arc[1] + ", which is required");
			}
		}
		return arcs;
	}

	/**
	 * The directions that the data and the facts fix (Meek 1995): the network's equivalence class, then the facts, then all
	 * four of Meek's rules. {@link PCStable#applyMeekRules} has the first three. The fourth is needed only with facts.
	 *
	 * @param network a network that obeys the facts
	 * @return the same connections; those that could point either way are undirected
	 */
	static Pdag sureDirections(Pdag network, StructureConstraints facts) {
		Pdag sure = network.toCpdag();
		if (facts.isEmpty()) {
			return sure;
		}
		List<String> names = sure.getNames();
		for (String from : names) {
			for (String to : names) {
				if (!from.equals(to) && sure.isUndirected(from, to)
						&& (facts.isRequired(from, to) || !facts.isAllowed(to, from))) {
					sure.addDirected(from, to);
				}
			}
		}
		applyAllRules(sure);
		return sure;
	}

	/** Gives a direction to each connection where the sure ones leave only one (Meek's four rules). */
	static void applyAllRules(Pdag graph) {
		do {
			PCStable.applyMeekRules(graph);
		} while (applyFourthRule(graph));
	}

	/** a - b becomes a -> b if there are c and d with a - c -> d -> b, a joined to d, and b not joined to c. */
	private static boolean applyFourthRule(Pdag graph) {
		int n = graph.size();
		for (int a = 0; a < n; a++) {
			for (int b = 0; b < n; b++) {
				if (a == b || !graph.isUndirected(a, b)) {
					continue;
				}
				for (int c = 0; c < n; c++) {
					if (c == a || c == b || !graph.isUndirected(a, c) || graph.isAdjacent(b, c)) {
						continue;
					}
					for (int d = 0; d < n; d++) {
						if (d != a && d != b && d != c && graph.isAdjacent(a, d) && graph.isDirected(c, d)
								&& graph.isDirected(d, b) && !graph.hasDirectedPath(b, a)) {
							graph.addDirected(a, b);
							return true;
						}
					}
				}
			}
		}
		return false;
	}
}
