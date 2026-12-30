package unbbayes.prs.id;

import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.exception.InvalidParentException;

/**
 * What follows from the best choice of a decision that is still open (#627).
 * <p>
 * After Compile, the numbers of the nodes after an open decision average over its options, or leave its utility out. This
 * class gives the numbers to show there instead, and what they assume. For <i>oil-wildcatter</i> with nothing entered:
 * <ul>
 * <li><i>Test</i>, the first open decision: 22.5 for yes, 20 for no, so yes is the best choice;</li>
 * <li><i>Seismic</i>: 24%, 35% and 41%, assuming <i>Test</i> = yes;</li>
 * <li><i>Drill</i>, the next decision: its best choice for each result of <i>Seismic</i> (yes 77.5, yes 22.86, no -10).</li>
 * </ul>
 * The rules:
 * <ul>
 * <li>Only one decision is filled in with its best choice for each result: the first open one if something it depends on
 * is not observed yet, otherwise the one after it. Decisions after that, and the nodes after those, are
 * {@link Status#DECIDE_FIRST}.</li>
 * <li>Two choices that are equally good give no numbers for what comes after them ({@link Status#TIE}).</li>
 * <li>A result with probability 0 is left out. If every result gives the same expected utilities, the decision does not
 * depend on them and has one answer ({@link Status#EXPECTED_UTILITIES}): <i>Drill</i> has 20 and 0 after <i>Test</i> =
 * no.</li>
 * <li>A node with likelihood or soft evidence is not observed: its evidence counts, and each of its states is still a
 * possible result.</li>
 * <li>Findings on a node after an open decision leave no plan to follow, so every node is
 * {@link Status#DECIDE_FIRST}. The same goes for a network with a node that is not a chance, decision or utility node
 * with states.</li>
 * <li>In a network that is too large to calculate, every node is {@link Status#TOO_LARGE}.</li>
 * </ul>
 * The calculation uses the junction tree on a copy: the network and its findings are only read. A network without an open
 * decision has no entries, and its usual results are the ones to show.
 */
public final class BestPlan {

	/** The most results for which {@link #of(ProbabilisticNetwork)} gives a best choice each. */
	public static final int DEFAULT_MAX_RESULTS = 100;

	/**
	 * The most cells of the largest clique, times the results to list: the time grows with both, because the junction tree is calculated
	 * again for each result (#3531). At this limit it took about 5 s.
	 */
	static final long MAX_CELLS_TIMES_RESULTS = 1L << 22;

	/** What an {@link Entry} says about its node. */
	public enum Status {
		/** A decision with one answer: the expected utility of each option, and the best choice. */
		EXPECTED_UTILITIES,
		/** A decision with its best choice for each result of what is known by then: see {@link Entry#getResults()}. */
		BEST_FOR_EACH_RESULT,
		/** As {@link #BEST_FOR_EACH_RESULT}, but there are too many results to list. */
		TOO_MANY_RESULTS,
		/** A chance node: its probabilities if the best choices are made. */
		PROBABILITIES,
		/** No numbers: a decision before this node has equally good choices; {@link Entry#getDecision()} says which one. */
		TIE,
		/** No numbers until {@link Entry#getDecision()} is decided. */
		DECIDE_FIRST,
		/**
		 * No numbers: the diagram is too large (#3531). The plan would take too long, usually because there are many results to list in a
		 * large diagram. It can help to enter what is already known: there are fewer results then. Every node has this status, and
		 * {@link Entry#getDecision()} is null, because making a decision usually doesn't help.
		 */
		TOO_LARGE
	}

	/** One result of what is known when a decision is made, and the best choice then. */
	public static final class Result {
		private final Map<String, String> given;
		private final double probability;
		private final double[] utilities;
		private final List<String> best;

		private Result(Map<String, String> given, double probability, double[] utilities, List<String> best) {
			this.given = Collections.unmodifiableMap(given);
			this.probability = probability;
			this.utilities = utilities;
			this.best = Collections.unmodifiableList(best);
		}

		/** @return the state of each node observed by then, by node name; empty if there is nothing new to observe */
		public Map<String, String> getGiven() {
			return given;
		}

		/** @return the probability of this result, if the best choices are made before it */
		public double getProbability() {
			return probability;
		}

		/** @return the expected utility of each option, in the order of the decision's states */
		public double[] getExpectedUtilities() {
			return utilities.clone();
		}

		/** @return the best choice; more than one if they are equally good */
		public List<String> getBest() {
			return best;
		}
	}

	/** What to show for one node. */
	public static final class Entry {
		private final Node node;
		private final Status status;
		private double[] values = new double[0];
		private List<String> best = Collections.emptyList();
		private List<Result> results = Collections.emptyList();
		private Map<String, String> assumed = Collections.emptyMap();
		private String decision;

		private Entry(Node node, Status status) {
			this.node = node;
			this.status = status;
		}

		/** @return the node of the network that was passed in */
		public Node getNode() {
			return node;
		}

		/** @return what this entry says */
		public Status getStatus() {
			return status;
		}

		/**
		 * @return one number for each state of the node: expected utilities for {@link Status#EXPECTED_UTILITIES},
		 *         probabilities for {@link Status#PROBABILITIES}; empty for any other status
		 */
		public double[] getValues() {
			return values.clone();
		}

		/** @return for {@link Status#EXPECTED_UTILITIES}, the best choice; more than one if they are equally good */
		public List<String> getBest() {
			return best;
		}

		/** @return for {@link Status#BEST_FOR_EACH_RESULT}, every result that can happen; empty for any other status */
		public List<Result> getResults() {
			return results;
		}

		/** @return the choices these numbers assume, by the name of the decision; never those the user has made */
		public Map<String, String> getAssumedChoices() {
			return assumed;
		}

		/**
		 * @return for {@link Status#TIE} and {@link Status#DECIDE_FIRST}, the decision to make first. For
		 *         {@link Status#PROBABILITIES}, the decision whose best choice for each result is assumed too, or null if
		 *         there is none. Null for any other status.
		 */
		public String getDecision() {
			return decision;
		}
	}

	private final Map<Node, Entry> entries = new LinkedHashMap<Node, Entry>();
	private String firstOpenDecision;

	private BestPlan() {
	}

	/** @see #of(ProbabilisticNetwork, int) */
	public static BestPlan of(ProbabilisticNetwork net) {
		return of(net, DEFAULT_MAX_RESULTS);
	}

	/**
	 * Calculates the best plan from the findings entered in a network.
	 * @param net an influence diagram; it does not need to be compiled, and it is not changed
	 * @param maxResults the most results for which to give a best choice each
	 * @return the plan
	 * @throws IllegalStateException if the network cannot be compiled (for example, if its decisions have no order), if its
	 *         findings contradict each other, or if it has likelihood evidence that was not propagated yet
	 */
	public static BestPlan of(ProbabilisticNetwork net, int maxResults) {
		BestPlan plan = new BestPlan();
		boolean open = false;
		for (Node node : net.getNodes()) {
			open |= node instanceof DecisionNode && !((DecisionNode) node).isMade();
		}
		if (open) {
			new Solver(net, maxResults, plan).solve();
		}
		return plan;
	}

	/** @return the name of the first decision without a choice, or null if there is none */
	public String getFirstOpenDecision() {
		return firstOpenDecision;
	}

	/** @return one entry for the first open decision and for each node after it, except utility nodes */
	public List<Entry> getEntries() {
		return new ArrayList<Entry>(entries.values());
	}

	/**
	 * @param node a node of the network that was passed in
	 * @return what to show for it, or null if its usual numbers do not depend on an open decision
	 */
	public Entry getEntry(Node node) {
		return entries.get(node);
	}

	/** Leaves the compilation of the copy when the size of its junction tree is known. */
	private static final class TooLarge extends RuntimeException {
		private static final long serialVersionUID = 1L;
	}

	/** One calculation: the copy, its compiled junction tree, and the findings of the user. */
	private static final class Solver {
		private final ProbabilisticNetwork net;
		private final int maxResults;
		private final BestPlan plan;
		/** From each node to its copy. */
		private final Map<Node, Node> copies = new LinkedHashMap<Node, Node>();
		/** Stops before any table is made if the diagram is too large. */
		private final JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm() {
			@Override
			public List<INode> triangulate(ProbabilisticNetwork copy) {
				List<INode> order = super.triangulate(copy);
				if (getLastTriangulationReport().getChosenLargestCliqueCells() > MAX_CELLS_TIMES_RESULTS / resultsToList) {
					throw new TooLarge();
				}
				return order;
			}
		};
		/** The results for each of which the junction tree is calculated again; at least 1. */
		private long resultsToList = 1;
		private final BestOptions bestOptions;
		/** The decisions without a choice, in the order they are made. */
		private final List<DecisionNode> open = new ArrayList<DecisionNode>();

		Solver(ProbabilisticNetwork net, int maxResults, BestPlan plan) {
			this.net = net;
			this.bestOptions = new BestOptions(net);
			this.maxResults = maxResults;
			this.plan = plan;
		}

		void solve() {
			DecisionOrder order = DecisionOrder.of(net.getNodes()); // the same as in the calculation (#4120)
			if (!order.isFound()) {
				throw new IllegalStateException(order.getMissingText(Locale.getDefault()));
			}
			List<DecisionNode> decisions = order.getDecisions();
			for (DecisionNode decision : decisions) {
				if (!decision.isMade()) {
					open.add(decision);
				}
			}
			DecisionNode first = open.get(0);
			plan.firstOpenDecision = first.getName();
			Set<Node> after = after(first);
			boolean findingAfter = false; // under such a finding an option can be impossible, and its number a 0 that means nothing (#3490)
			for (DecisionNode decision : open) {
				findingAfter |= hasFinding(after(decision));
			}
			for (DecisionNode decision : open.subList(0, Math.min(2, open.size()))) { // the plan gets no further
				long results = combinations(unknownWhenDeciding(decision, decisions));
				if (results <= maxResults) {
					resultsToList = Math.max(resultsToList, results);
				}
			}
			boolean decideFirst = !isSupported() || findingAfter;
			if (decideFirst || !copyAndCompile()) {
				for (Node node : net.getNodes()) {
					if (!isObserved(node)) {
						// in a diagram that is too large, a decision that is made brings no numbers (#3531)
						putWithout(node, decideFirst ? Status.DECIDE_FIRST : Status.TOO_LARGE, decideFirst ? first : null);
					}
				}
				return;
			}

			// the first open decision: one best choice if everything it depends on is known
			Map<Node, Integer> assumed = new LinkedHashMap<Node, Integer>();
			DecisionNode next = first;
			List<Node> unknown = unknownWhenDeciding(first, decisions);
			double[] utilities = null;
			if (combinations(unknown) <= maxResults) {
				List<Result> results = new ArrayList<Result>();
				addResults(first, unknown, 0, assumed, 1, results, Collections.<Node, double[]>emptyMap());
				utilities = sameForEachResult(results);
			}
			if (utilities != null) {
				putUtilities(first, utilities, assumed);
				List<Integer> best = bestOptions.of(utilities);
				if (best.size() > 1) {
					for (Node node : net.getNodes()) {
						if (after.contains(node)) {
							putWithout(node, Status.TIE, first);
						}
					}
					return;
				}
				assumed.put(first, best.get(0));
				next = open.size() > 1 ? open.get(1) : null;
				unknown = next == null ? unknown : unknownWhenDeciding(next, decisions);
			}

			// chance nodes that come before the next decision
			Set<Node> afterNext = next == null ? Collections.<Node>emptySet() : after(next);
			propagate(assumed);
			for (Node node : net.getNodes()) {
				if (after.contains(node) && !afterNext.contains(node) && node != next) {
					putProbabilities(node, marginals(node), assumed, null);
				}
			}
			if (next != null) {
				int following = open.indexOf(next) + 1;
				solveNext(next, unknown, assumed, afterNext,
						following < open.size() ? open.get(following) : null, first);
			}
		}

		/** Fills in the next decision, for each result, and the nodes between it and the decision that follows. */
		private void solveNext(DecisionNode next, List<Node> unknown, Map<Node, Integer> assumed, Set<Node> afterNext,
				DecisionNode following, DecisionNode first) {
			Set<Node> later = following == null ? Collections.<Node>emptySet() : after(following);
			boolean tooMany = combinations(unknown) > maxResults;
			Map<Node, double[]> sums = new LinkedHashMap<Node, double[]>();
			for (Node node : net.getNodes()) {
				if (!afterNext.contains(node)) {
					continue;
				}
				if (tooMany || node == following || later.contains(node)) {
					putWithout(node, Status.DECIDE_FIRST, first);
				} else if (!(node instanceof UtilityNode)) {
					sums.put(node, new double[node.getStatesSize()]);
				}
			}
			Entry entry = new Entry(next, tooMany ? Status.TOO_MANY_RESULTS : Status.BEST_FOR_EACH_RESULT);
			entry.assumed = choices(assumed);
			plan.entries.put(next, entry);
			if (tooMany) {
				return;
			}
			List<Result> results = new ArrayList<Result>();
			addResults(next, unknown, 0, assumed, 1, results, sums);
			entry.results = Collections.unmodifiableList(results);
			double[] utilities = sameForEachResult(results);
			if (utilities != null) {
				putUtilities(next, utilities, assumed);
			}
			boolean tie = false;
			for (Result result : results) {
				tie |= result.best.size() > 1;
			}
			// one answer is a choice like the first one; otherwise what follows assumes one choice for each result
			Map<Node, Integer> chosen = new LinkedHashMap<Node, Integer>(assumed);
			if (utilities != null) {
				chosen.put(next, bestOptions.of(utilities).get(0));
			}
			for (Map.Entry<Node, double[]> sum : sums.entrySet()) {
				if (tie) {
					putWithout(sum.getKey(), Status.TIE, next);
				} else {
					putProbabilities(sum.getKey(), sum.getValue(), chosen, utilities == null ? next : null);
				}
			}
		}

		/**
		 * Observes the unknown nodes one after the other, so that each result's probability is a product of marginals.
		 * @param sums for each node after the decision, its probabilities summed over the results so far
		 */
		private void addResults(DecisionNode next, List<Node> unknown, int index, Map<Node, Integer> findings,
				double probability, List<Result> results, Map<Node, double[]> sums) {
			propagate(findings);
			if (index < unknown.size()) {
				Node node = unknown.get(index);
				double[] marginals = marginals(node);
				for (int state = 0; state < marginals.length; state++) {
					if (marginals[state] > 0) {
						Map<Node, Integer> more = new LinkedHashMap<Node, Integer>(findings);
						more.put(node, state);
						addResults(next, unknown, index + 1, more, probability * marginals[state], results, sums);
					}
				}
				return;
			}
			double[] utilities = marginals(next);
			List<Integer> best = bestOptions.of(utilities);
			Map<String, String> given = new LinkedHashMap<String, String>();
			for (Node node : unknown) {
				given.put(node.getName(), node.getStateAt(findings.get(node)));
			}
			results.add(new Result(given, probability, utilities, names(next, best)));
			if (best.size() == 1 && !sums.isEmpty()) {
				Map<Node, Integer> decided = new LinkedHashMap<Node, Integer>(findings);
				decided.put(next, best.get(0));
				propagate(decided);
				for (Map.Entry<Node, double[]> sum : sums.entrySet()) {
					double[] marginals = marginals(sum.getKey());
					for (int i = 0; i < marginals.length; i++) {
						sum.getValue()[i] += probability * marginals[i];
					}
				}
			}
		}

		// ---- the network as it was passed in ----

		/**
		 * What comes after an open decision: the open decisions that are made later, and the nodes that it or one of them can change.
		 * Those are the nodes they lead to, except through a decision that is already made. The later decisions are found by their
		 * order, because the arrows alone miss one behind a decision that is already made (#3806).
		 */
		private Set<Node> after(DecisionNode decision) {
			List<DecisionNode> fromHere = open.subList(open.indexOf(decision), open.size());
			Set<Node> ret = new LinkedHashSet<Node>(fromHere.subList(1, fromHere.size()));
			List<Node> queue = new ArrayList<Node>(fromHere);
			while (!queue.isEmpty()) {
				for (INode child : queue.remove(queue.size() - 1).getChildNodes()) {
					Node node = (Node) child;
					boolean made = node instanceof DecisionNode && ((DecisionNode) node).isMade();
					if (!made && ret.add(node)) {
						queue.add(node);
					}
				}
			}
			return ret;
		}

		/** What is known when a decision is made (nothing known before is forgotten) but has no state yet. */
		private static List<Node> unknownWhenDeciding(DecisionNode decision, List<DecisionNode> decisions) {
			List<Node> ret = new ArrayList<Node>();
			for (DecisionNode earlier : decisions.subList(0, decisions.indexOf(decision) + 1)) {
				for (INode parent : earlier.getParentNodes()) {
					if (parent instanceof ProbabilisticNode && !isObserved((Node) parent) && !ret.contains(parent)) {
						ret.add((Node) parent);
					}
				}
			}
			return ret;
		}

		/** True for a decision that was made and a chance node with a state; false for "not this state" and a likelihood. */
		private static boolean isObserved(Node node) {
			if (node instanceof DecisionNode) {
				return ((DecisionNode) node).isMade();
			}
			return node instanceof TreeVariable && ((TreeVariable) node).hasEvidence() && !((TreeVariable) node).isNegativeFinding()
					&& ((TreeVariable) node).getVectorFinding() == null;
		}

		/** True if a chance node has any evidence, certain or not. */
		private static boolean hasFinding(Set<Node> nodes) {
			for (Node node : nodes) {
				if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).hasEvidence()) {
					return true;
				}
			}
			return false;
		}

		private boolean isSupported() {
			for (Node node : net.getNodes()) {
				boolean known = node instanceof ProbabilisticNode || node instanceof DecisionNode;
				if (!(node instanceof UtilityNode) && (!known || node.getStatesSize() == 0)) {
					return false;
				}
				if (node instanceof TreeVariable && ((TreeVariable) node).hasLikelihood()) {
					throw new IllegalStateException("Propagate the likelihood evidence of " + node + " first");
				}
			}
			return true;
		}

		// ---- the copy ----

		private static PotentialTable table(Node node) {
			return node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getProbabilityFunction()
					: node instanceof UtilityNode ? ((UtilityNode) node).getProbabilityFunction() : null;
		}

		/** @return false if the copy is too large: see {@link Status#TOO_LARGE} */
		private boolean copyAndCompile() {
			ProbabilisticNetwork copy = new ProbabilisticNetwork(net.getName());
			copy.setCreateLog(false);
			for (Node node : net.getNodes()) {
				Node twin = node instanceof DecisionNode ? new DecisionNode()
						: node instanceof UtilityNode ? new UtilityNode() : new ProbabilisticNode();
				twin.setName(node.getName());
				if (!(node instanceof UtilityNode)) { // a utility node has no states of its own
					for (int i = 0; i < node.getStatesSize(); i++) {
						twin.appendState(node.getStateAt(i));
					}
				}
				PotentialTable table = table(twin);
				if (table != null && table.getVariablesSize() == 0) {
					table.addVariable(twin);
				}
				copy.addNode(twin);
				copies.put(node, twin);
			}
			try {
				for (Node node : net.getNodes()) {
					PotentialTable table = table(node);
					List<INode> parents = new ArrayList<INode>();
					if (table == null) {
						parents.addAll(node.getParentNodes());
					} else { // in the order of the table, so that its values can be copied as they are
						for (int i = 1; i < table.getVariablesSize(); i++) {
							parents.add(table.getVariableAt(i));
						}
					}
					for (INode parent : parents) {
						copy.addEdge(new Edge(copies.get(parent), copies.get(node)));
					}
					if (table != null) {
						table(copies.get(node)).setValues(table.getValues());
					}
				}
			} catch (InvalidParentException e) {
				throw new IllegalStateException(e.getMessage(), e);
			}
			algorithm.setNetwork(copy);
			try {
				algorithm.run();
			} catch (IllegalStateException e) {
				if (e.getCause() instanceof TooLarge) {
					return false;
				}
				throw e;
			}
			return true;
		}

		/** Enters the user's findings and then these ones, which win, and updates every marginal of the copy. */
		private void propagate(Map<Node, Integer> findings) {
			algorithm.reset();
			for (Node node : net.getNodes()) {
				if (node instanceof TreeVariable && ((TreeVariable) node).hasEvidence() && !findings.containsKey(node)) {
					TreeVariable variable = (TreeVariable) node;
					if (variable.getVectorFinding() != null) {
						((TreeVariable) copies.get(node)).addLikeliHood(variable.getVectorFinding());
					} else {
						((TreeVariable) copies.get(node)).addFinding(variable.getEvidence(), variable.isNegativeFinding());
					}
				}
			}
			for (Map.Entry<Node, Integer> finding : findings.entrySet()) {
				((TreeVariable) copies.get(finding.getKey())).addFinding(finding.getValue());
			}
			try {
				algorithm.propagate();
			} catch (RuntimeException e) {
				throw new IllegalStateException("The findings contradict each other", e);
			}
			if (findings.isEmpty()) {
				// the user's findings alone, always the first ones: from zeros, every option would be a best one (#3188). The results
				// that the plan tries out can happen, however rare they are, so they are no reason to refuse the plan
				JunctionTreeAlgorithm.checkEvidence(algorithm);
			}
		}

		/** The probabilities of a chance node, or the expected utilities of a decision, in the copy as it is now. */
		private double[] marginals(Node node) {
			if (node instanceof UtilityNode) {
				return new double[0];
			}
			double[] ret = new double[node.getStatesSize()];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = ((TreeVariable) copies.get(node)).getMarginalAt(i);
				if (Double.isNaN(ret[i]) || Double.isInfinite(ret[i])) {
					throw new IllegalStateException("The findings contradict each other");
				}
				if (node instanceof DecisionNode && !((DecisionNode) node).isOpen(i)) {
					ret[i] = Double.NaN; // ruled out, so its 0 is no expected utility and it is never the best (#3675)
				}
			}
			return ret;
		}

		// ---- the answer ----

		private static long combinations(List<Node> unknown) {
			long ret = 1;
			for (Node node : unknown) {
				ret = Math.min(ret * node.getStatesSize(), Integer.MAX_VALUE);
			}
			return ret;
		}

		/** The expected utilities if they are the same for every result, or null if they depend on it. */
		private double[] sameForEachResult(List<Result> results) {
			double[] ret = results.get(0).utilities;
			for (Result result : results) {
				for (int i = 0; i < ret.length; i++) {
					if (!Double.isNaN(ret[i]) && !bestOptions.areEqual(result.utilities[i], ret[i])) {
						return null;
					}
				}
			}
			return ret;
		}

		private void putUtilities(DecisionNode decision, double[] utilities, Map<Node, Integer> assumed) {
			Entry entry = new Entry(decision, Status.EXPECTED_UTILITIES);
			entry.values = utilities;
			entry.best = names(decision, bestOptions.of(utilities));
			entry.assumed = choices(assumed);
			plan.entries.put(decision, entry);
		}

		private static List<String> names(Node node, List<Integer> states) {
			List<String> ret = new ArrayList<String>();
			for (int state : states) {
				ret.add(node.getStateAt(state));
			}
			return Collections.unmodifiableList(ret);
		}

		private static Map<String, String> choices(Map<Node, Integer> assumed) {
			Map<String, String> ret = new LinkedHashMap<String, String>();
			for (Map.Entry<Node, Integer> choice : assumed.entrySet()) {
				ret.put(choice.getKey().getName(), choice.getKey().getStateAt(choice.getValue()));
			}
			return Collections.unmodifiableMap(ret);
		}

		private void putProbabilities(Node node, double[] values, Map<Node, Integer> assumed, DecisionNode next) {
			if (!(node instanceof UtilityNode)) {
				Entry entry = new Entry(node, Status.PROBABILITIES);
				entry.values = values;
				entry.assumed = choices(assumed);
				entry.decision = next == null ? null : next.getName();
				plan.entries.put(node, entry);
			}
		}

		private void putWithout(Node node, Status status, DecisionNode decision) {
			if (!(node instanceof UtilityNode)) {
				Entry entry = new Entry(node, status);
				entry.decision = decision == null ? null : decision.getName();
				plan.entries.put(node, entry);
			}
		}
	}
}
