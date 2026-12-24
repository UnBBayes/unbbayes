package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import unbbayes.learning.AlgorithmController;
import unbbayes.learning.BootstrapStructureRunner;
import unbbayes.learning.CancelFlag;
import unbbayes.learning.ClassOrientation;
import unbbayes.learning.LearningBudget;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.LearningTask;
import unbbayes.learning.bench.StructureLearner;
import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.BootstrapArcStrength;
import unbbayes.learning.constraint.KnownDirections;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/** Gives a request to the learners of today, {@link AlgorithmController} and {@link BootstrapStructureRunner}. */
final class StructureSearch {

	private final LearningRequest request;
	private final CancelFlag cancel;
	private final CancelFlag stop;
	/** The variables in the order in which the learner gets them; each one's position is its column in the matrix. */
	private final List<String> names;
	private final int[][] matrix;
	private final int[] counts;

	/**
	 * @param cancel ends any search
	 * @param stop   ends the search of a resample
	 */
	StructureSearch(LearningRequest request, CancelFlag cancel, CancelFlag stop) {
		this.request = request;
		this.cancel = cancel;
		this.stop = stop;
		LearningData data = request.getData();
		names = request.getMethod() == LearningMethod.K2 ? request.orderToUse() : request.getVariables();
		matrix = new int[data.getRowCount()][names.size()];
		counts = new int[matrix.length];
		for (int c = 0; c < names.size(); c++) {
			int column = data.indexOf(names.get(c));
			for (int r = 0; r < matrix.length; r++) {
				matrix[r][c] = data.state(r, column);
			}
		}
		for (int r = 0; r < counts.length; r++) {
			counts[r] = data.getCount(r);
		}
	}

	private List<Node> variables() {
		List<Node> nodes = new ArrayList<Node>();
		for (String name : names) {
			LearningNode node = new LearningNode(name, nodes.size());
			node.setParticipa(true);
			node.removeStates();
			for (String state : request.getData().getStates(name)) {
				node.appendState(state);
			}
			node.setNumMaxParents(request.getMostParents(name));
			nodes.add(node);
		}
		return nodes;
	}

	/** Finds the arcs in all the rows. */
	List<LearnedArc> findArcs() {
		return arcs(search(matrix, counts, request.getData().hasCounts(), cancel));
	}

	private List<Node> search(int[][] rows, int[] repeats, boolean compacted, CancelFlag flag) {
		LearningMethod method = request.getMethod();
		String[] pamp = { method.paradigm(), method.algorithm(), metric(), parameter() };
		StructureConstraints facts = request.knowledge();
		if (method == LearningMethod.K2) {
			// the variables are already in an order that fits the tiers, and K2 would change it for them
			facts = facts.copy().setOrder(Collections.<String>emptyList());
		}
		List<Node> nodes = variables();
		new AlgorithmController(nodes, rows, repeats, rows.length, pamp, compacted, facts,
				LearningBudget.unlimited().withCancelFlag(flag));
		ClassOrientation.orientMutualParents(nodes);
		return nodes;
	}

	/** Learns from each resample as {@link #findArcs()} does from all the rows, and counts the connections. */
	ArcStrengths resample(BootstrapArcStrength.Progress progress) {
		return new BootstrapArcStrength(new ResampleSearch(),
				BootstrapStructureRunner.countedDataset(variables(), matrix, counts, matrix.length,
						request.getData().hasCounts()))
				.setReplicates(request.getResamples()).setSeed(request.getSeed()).setKnowledge(request.knowledge())
				.setCpdag(request.getMethod().isAveraged() || !choosesDirections())
				.setCancelFlag(cancel).setStopFlag(stop).setProgress(progress).run();
	}

	/** The arcs of an averaged method. */
	List<LearnedArc> average(ArcStrengths strengths) {
		List<Node> nodes = variables();
		BootstrapStructureRunner.applyTo(strengths.averagedNetwork(request.getShareToKeep(), request.knowledge()), nodes);
		return arcs(nodes);
	}

	private final class ResampleSearch implements StructureLearner {
		private boolean first = true;

		@Override
		public String getName() {
			return request.getMethod().toString();
		}

		@Override
		public Dag learn(LearningTask task) {
			// an averaged method has no arcs without its first resample
			CancelFlag flag = first && request.getMethod().isAveraged() ? cancel : stop;
			first = false;
			LearningBudget budget = LearningBudget.unlimited().withCancelFlag(flag);
			budget.checkCancelled();
			Dataset sample = task.getData();
			boolean counted = sample.getCounts() != null;
			int[] repeats = counted ? sample.getCounts() : new int[sample.size()];
			if (!counted) {
				Arrays.fill(repeats, 1);
			}
			List<Node> nodes = search(sample.getRows(), repeats, counted, flag);
			budget.checkCancelled(); // PC-stable and B don't look at it while they work
			Dag learned = new Dag(sample.getNames());
			for (Node node : nodes) {
				for (Node parent : node.getParents()) {
					learned.addArc(parent.getName(), node.getName());
				}
			}
			return learned;
		}
	}

	/** Whether the order or the score chooses each direction, and not the data. */
	private boolean choosesDirections() {
		return request.getMethod() == LearningMethod.K2
				|| request.getMethod() != LearningMethod.PC_STABLE && !request.getScore().ratesBothDirectionsEqually();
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

	private List<LearnedArc> arcs(List<Node> nodes) {
		StructureConstraints facts = request.knowledge();
		Pdag learned = ClassOrientation.graphOf(nodes);
		Pdag sure = choosesDirections() ? learned : KnownDirections.of(learned, facts);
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
				arcs.add(new LearnedArc(from, to, sure.isUndirected(from, to), facts.isRequired(from, to),
						OptionalDouble.empty()));
			}
		}
		for (String[] arc : facts.getRequiredArcs()) {
			if (!learned.isDirected(arc[0], arc[1])) {
				throw new IllegalStateException("The search left out the arc " + arc[0] + " -> " + arc[1] + ", which is required");
			}
		}
		return arcs;
	}
}
