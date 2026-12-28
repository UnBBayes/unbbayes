import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.id.BestPlan;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.MissingUtilities;
import unbbayes.prs.id.UtilityNode;

/**
 * An influence diagram, calculated by the junction tree. N1 is a decision, and N4 too, if there is one. N1 is always made first. Three
 * utilities depend on two nodes each.
 * <p>
 * <b>Chance nodes:</b> an open decision counts as a node whose options are all equally probable.<br>
 * <b>The first open decision:</b> each option has the expected utility of the best plan that starts with it, given the findings. The later
 * decision knows the earlier one, and the chance nodes with an arc to either. The window shows this number, and so does {@link BestPlan}.<br>
 * <b>Not judged:</b> a later decision while the first one is open, an option that the findings rule out, and a decision that is made.
 */
final class DecisionMethod extends JunctionTreeMethod {

	private static final int[] DECISIONS = { 1, 4 };

	/** Set by {@link #right}: the first open decision has to wait for something that isn't entered, so there is an answer for each result. */
	private boolean isForEachResult;
	/** The nodes with "not this state". UnBBayes doesn't take them as known, even if only one state is left: it may give its message then. */
	private final Set<Integer> isNot = new HashSet<>();
	/** Set by {@link #right}: a finding depends on an open decision, so the best plan has no numbers. */
	private boolean isFindingBelowAny;
	/** Set by {@link #right}: the same for the later decision, and what is known by then isn't entered, so no option has a number. */
	private boolean isWithoutNumbers;

	DecisionMethod() {
		super("influence-diagram");
	}

	private static boolean isDecision(int node) {
		return node == DECISIONS[0] || node == DECISIONS[1];
	}

	@Override
	public boolean takes(Kind kind) {
		return kind != Kind.NEW_PROBABILITIES;
	}

	@Override
	public boolean has(Situation situation) {
		return super.has(situation) && situation != Situation.NEW_PROBABILITIES;
	}

	/** An option is chosen, never "not chosen" or uncertain. */
	@Override
	public boolean allows(RandomCase now, RandomCase.Evidence[] evidence) {
		for (int decision : DECISIONS) {
			if (decision < evidence.length && evidence[decision] != null && !isState(evidence[decision])) {
				return false;
			}
		}
		return true;
	}

	private static boolean isState(RandomCase.Evidence evidence) {
		return Arrays.stream(evidence.numbers).filter(n -> n > 0).count() == 1 && Arrays.stream(evidence.numbers).max().getAsDouble() == 1;
	}

	/** The case with an arc between the decisions, and the same number for every option. */
	@Override
	public RandomCase expected(RandomCase now) {
		RandomCase ret = now.copy();
		for (int decision : DECISIONS) {
			if (decision >= now.states.length) {
				continue;
			}
			if (decision == DECISIONS[1] && Arrays.stream(ret.parents[decision]).noneMatch(p -> p == DECISIONS[0])) {
				ret.parents[decision] = Arrays.copyOf(ret.parents[decision], ret.parents[decision].length + 1);
				ret.parents[decision][ret.parents[decision].length - 1] = DECISIONS[0];
			}
			int size = ret.states[decision];
			for (int parent : ret.parents[decision]) {
				size *= ret.states[parent];
			}
			ret.tables[decision] = new float[size];
			Arrays.fill(ret.tables[decision], 1f / ret.states[decision]);
		}
		return ret;
	}

	/** The two nodes on which each utility depends. */
	private static int[][] utilityParents(RandomCase now) {
		int nodes = now.states.length;
		int last = nodes == 5 ? 3 : nodes - 1;
		int second = nodes > 4 ? 4 : 2;
		return new int[][] { { 1, last }, { second, 0 }, { 1, second } };
	}

	/** The numbers of each utility: the first parent changes fastest. They follow from the tables, so they change with them. */
	private static float[][] utilities(RandomCase now) {
		Random numbers = new Random(Arrays.deepHashCode(now.tables));
		int[][] parents = utilityParents(now);
		float[][] ret = new float[parents.length][];
		for (int u = 0; u < ret.length; u++) {
			ret[u] = new float[now.states[parents[u][0]] * now.states[parents[u][1]]];
			for (int i = 0; i < ret[u].length; i++) {
				ret[u][i] = 2 * numbers.nextFloat() - 1;
			}
		}
		return ret;
	}

	// ---- the right answer, without UnBBayes ----

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		RandomCase full = expected(now);
		RandomCase.Answer ret = full.answer(evidence);
		if (ret.probabilities == null) {
			return ret;
		}
		int first = -1;
		int later = -1;
		for (int decision : DECISIONS) {
			if (decision < now.states.length) {
				Arrays.fill(ret.probabilities[decision], NOT_JUDGED);
				if (evidence[decision] == null) {
					later = first < 0 ? -1 : decision;
					first = first < 0 ? decision : first;
				}
			}
		}
		isForEachResult = first >= 0 && !isAllKnown(full, evidence, first);
		isFindingBelowAny = first >= 0 && isFindingBelow(full, evidence, first) || later >= 0 && isFindingBelow(full, evidence, later);
		isWithoutNumbers = later >= 0 && isFindingBelow(full, evidence, later) && !isAllKnown(full, evidence, later);
		ret.probabilities = Arrays.copyOf(ret.probabilities, ret.probabilities.length + 1);
		double[] plan = first < 0 ? new double[0] : bestPlan(full, utilities(now), evidence, ret.joint, first, later);
		ret.probabilities[now.states.length] = plan;
		if (first >= 0) {
			ret.probabilities[first] = plan;
		}
		return ret;
	}

	/** @return the chance nodes that are known when this decision is made: those with an arc to it or to an earlier one */
	private static List<Integer> known(RandomCase full, int until) {
		List<Integer> ret = new ArrayList<>();
		for (int decision : DECISIONS) {
			for (int parent : decision <= until && decision < full.states.length ? full.parents[decision] : new int[0]) {
				if (!isDecision(parent) && !ret.contains(parent)) {
					ret.add(parent);
				}
			}
		}
		return ret;
	}

	/** @return whether UnBBayes has to give numbers that depend on what is known at this decision */
	private boolean isAllKnown(RandomCase full, RandomCase.Evidence[] evidence, int decision) {
		return isAllEntered(full, evidence, decision) && known(full, decision).stream().noneMatch(isNot::contains);
	}

	private static boolean isAllEntered(RandomCase full, RandomCase.Evidence[] evidence, int decision) {
		return known(full, decision).stream().allMatch(node -> evidence[node] != null && isState(evidence[node]));
	}

	/** @param later the other open decision; -1 for none. @return for each option of the first one the expected utility of the best plan */
	private static double[] bestPlan(RandomCase full, float[][] utilities, RandomCase.Evidence[] evidence, double[] joint, int first, int later) {
		double[] ret = new double[full.states[first]];
		int options = later < 0 ? 1 : full.states[later];
		List<Integer> known = known(full, DECISIONS[1]);
		// after a finding below the later decision, its options make the findings more or less probable
		boolean isFindingBelow = later >= 0 && isFindingBelow(full, evidence, later);
		if (isFindingBelow && !isAllEntered(full, evidence, later)) {
			Arrays.fill(ret, NOT_JUDGED);
			return ret;
		}
		int results = 1;
		for (int each : known) {
			results *= full.states[each];
		}
		double[][][] utility = new double[ret.length][results][options];
		double[][] probability = new double[ret.length][options];
		int[][] parents = utilityParents(full);
		for (int c = 0; c < joint.length; c++) {
			int[] state = full.stateOf(c);
			int result = 0;
			for (int each : known) {
				result = result * full.states[each] + state[each];
			}
			double sum = 0;
			for (int u = 0; u < parents.length; u++) {
				sum += utilities[u][state[parents[u][0]] + full.states[parents[u][0]] * state[parents[u][1]]];
			}
			int option = later < 0 ? 0 : state[later];
			utility[state[first]][result][option] += joint[c] * sum;
			probability[state[first]][option] += joint[c];
		}
		for (int d = 0; d < ret.length; d++) {
			if (Arrays.stream(probability[d]).sum() == 0) {
				ret[d] = NOT_JUDGED;
			} else if (isFindingBelow) {
				ret[d] = Double.NEGATIVE_INFINITY;
				for (int option = 0; option < options; option++) {
					double all = 0;
					for (double[] each : utility[d]) {
						all += each[option];
					}
					if (probability[d][option] > 0) {
						ret[d] = Math.max(ret[d], all / probability[d][option]);
					}
				}
			} else {
				for (double[] each : utility[d]) {
					ret[d] += Arrays.stream(each).max().getAsDouble() / probability[d][0]; // the same for every option
				}
			}
		}
		return ret;
	}

	private static boolean isFindingBelow(RandomCase full, RandomCase.Evidence[] evidence, int decision) {
		boolean[] isBelow = new boolean[full.states.length];
		isBelow[decision] = true;
		boolean ret = false;
		for (int i = decision + 1; i < isBelow.length; i++) {
			for (int parent : full.parents[i]) {
				isBelow[i] |= isBelow[parent];
			}
			ret |= isBelow[i] && evidence[i] != null;
		}
		return ret;
	}

	// ---- the calls of UnBBayes ----

	@Override
	public void open(RandomCase now, Random newRandom) throws Exception {
		isNot.clear();
		utilities = utilities(now);
		super.open(expected(now), newRandom);
	}

	private float[][] utilities;

	@Override
	protected Node create(int number) {
		return isDecision(number) ? new DecisionNode() : super.create(number);
	}

	@Override
	protected void fill(int number) {
		if (!isDecision(number)) {
			super.fill(number);
		}
	}

	@Override
	protected void addMore() throws Exception {
		int[][] parents = utilityParents(of);
		for (int u = 0; u < parents.length; u++) {
			UtilityNode node = new UtilityNode();
			node.setName("U" + u);
			node.getProbabilityFunction().addVariable(node);
			network.addNode(node);
			network.addEdge(new Edge(variable(parents[u][0]), node));
			network.addEdge(new Edge(variable(parents[u][1]), node));
		}
		fillUtilities();
	}

	private void fillUtilities() {
		int[][] parents = utilityParents(of);
		for (int u = 0; u < parents.length; u++) {
			PotentialTable table = ((UtilityNode) network.getNode("U" + u)).getProbabilityFunction();
			int size = of.states[parents[u][0]];
			for (int cell = 0; cell < utilities[u].length; cell++) {
				int[] coordinate = new int[table.variableCount()];
				coordinate[table.indexOfVariable(variable(parents[u][0]))] = cell % size;
				coordinate[table.indexOfVariable(variable(parents[u][1]))] = cell / size;
				table.setValue(coordinate, utilities[u][cell]);
			}
		}
	}

	@Override
	public void change(RandomCase to) throws Exception {
		utilities = utilities(to);
		fillUtilities();
		super.change(expected(to));
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) throws Exception {
		super.enter(node, kind, state, numbers);
		isNot.remove(node);
		if (kind == Kind.NOT) {
			isNot.add(node);
		}
	}

	@Override
	public void takeBack(int node) throws Exception {
		if (isDecision(node)) {
			variable(node).resetEvidence();
		} else {
			super.takeBack(node);
		}
	}

	@Override
	public Shown calculate(long samples) throws Refused, Exception {
		super.calculate(samples);
		return shown();
	}

	@Override
	public Shown shown() {
		double[][] numbers = Arrays.copyOf(marginals(), of.states.length + 1);
		numbers[of.states.length] = new double[0];
		for (int decision : DECISIONS) {
			if (decision < of.states.length && !((DecisionNode) (Node) variable(decision)).isMade()) {
				Node node = variable(decision);
				if (MissingUtilities.of(network).containsKey(node)) {
					Arrays.fill(numbers[decision], isWithoutNumbers ? LEFT_OUT : Double.NaN);
				}
				if (numbers[of.states.length].length == 0) {
					numbers[of.states.length] = new double[of.states[decision]];
					BestPlan.Entry entry = BestPlan.of(network).getEntry(node);
					boolean isDue = entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT && isForEachResult
							|| entry.getStatus() == BestPlan.Status.DECIDE_FIRST && isFindingBelowAny;
					Arrays.fill(numbers[of.states.length], isDue ? LEFT_OUT : Double.NaN);
					if (entry.getStatus() == BestPlan.Status.EXPECTED_UTILITIES) {
						numbers[of.states.length] = entry.getValues().clone();
					}
				}
			}
		}
		return new Shown(numbers, null, 0);
	}
}
