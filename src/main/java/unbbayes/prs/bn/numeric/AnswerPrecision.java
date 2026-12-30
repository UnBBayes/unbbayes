package unbbayes.prs.bn.numeric;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Says whether an answer is <b>exact</b>, to the precision of a float, or <b>approximate</b>, because a number was replaced by
 * its mean in each bin. The label holds for the probabilities of states and of bins, and for expected utilities. It also holds for
 * the average of a number and for the chance of any value or more: {@link NumericSummary} calculates them from the distributions
 * themselves, also inside a bin. An end of <i>9 of 10 cases</i> has it too, unless hardly any value is probable there: see
 * {@link NumericSummary.End#isExact()}. A standard deviation isn't calculated that way, so it would be approximate.
 * <p>
 * An answer is exact if every table that can change it reads each of its numeric parents without loss:
 * <ul>
 * <li>the parent's value was observed, or</li>
 * <li>it is only compared with constants that are edges of its bins, or</li>
 * <li>each of its bins is one whole number.</li>
 * </ul>
 * A table written by hand has a column for each bin, so it loses nothing either.
 */
public final class AnswerPrecision {

	static final AnswerPrecision EXACT = new AnswerPrecision(null, null);

	private final Node child;
	private final Node parent;

	/** What was observed: values and ranges of numbers, and the findings that were entered in nodes. */
	static final class Known {
		private final Map<? extends Node, NumericFinding> findings;
		private final Map<Node, Node> copies;
		private final Set<Node> soft;

		/**
		 * @param copies for each node of the network, the one that has its other findings; null if that is the node itself
		 * @param soft the nodes among those whose soft finding isn't in the node any more, because it was propagated
		 */
		Known(Map<? extends Node, NumericFinding> findings, Map<Node, Node> copies, Set<Node> soft) {
			this.findings = findings;
			this.copies = copies;
			this.soft = soft;
		}

		private Node entered(Node node) {
			return copies == null ? node : copies.get(node);
		}
	}

	private AnswerPrecision(Node child, Node parent) {
		this.child = child;
		this.parent = parent;
	}

	/** @return false if the answer is approximate */
	public boolean isExact() {
		return child == null;
	}

	/** @return a node whose table makes the answer approximate, because it uses the value of {@link #getParent()}; null if exact */
	public Node getChild() {
		return child;
	}

	/** @return the number whose bins make the answer approximate; null if it is exact */
	public Node getParent() {
		return parent;
	}

	@Override
	public String toString() {
		return isExact() ? "exact" : "approximate: " + child.getName() + " uses the value of " + parent.getName();
	}

	/**
	 * For the probabilities of a node.
	 * @param network its calculated tables are up to date; findings that were entered in its nodes count
	 * @param query the node that is asked about
	 * @param findings the values and ranges observed of its numbers, see {@link NumericEvidence}
	 */
	public static AnswerPrecision of(Network network, Node query, Map<ProbabilisticNode, NumericFinding> findings) {
		return of(network, query, new Known(findings, null, Collections.<Node>emptySet()));
	}

	/** For the probabilities of a node, with findings that may be in a copy of the network. */
	static AnswerPrecision of(Network network, Node query, Known known) {
		return of(network, Collections.singleton(query), known);
	}

	/**
	 * For the probabilities of several nodes together, with findings that may be in a copy of the network. If they are exact, so is
	 * every number that follows from them, such as the probability of one of the nodes given the others.
	 */
	static AnswerPrecision of(Network network, Collection<? extends Node> asked, Known known) {
		List<Node> queries = new ArrayList<Node>();
		for (Node node : asked) {
			if (!isFixed(node, known)) {
				queries.add(node);
			}
		}
		if (queries.isEmpty()) {
			return EXACT;
		}
		for (Node node : network.getNodes()) {
			if (node instanceof DecisionNode && !isFixed(node, known)) {
				// what is chosen there depends on the utilities, and on all that they depend on
				return check(network, allAbove(network, queries, known), known);
			}
		}
		return check(network, relevant(queries, known), known);
	}

	/** For the expected utilities of a network with decisions, and so for its best choices. */
	public static AnswerPrecision ofUtilities(Network network, Map<ProbabilisticNode, NumericFinding> findings) {
		return ofUtilities(network, new Known(findings, null, Collections.<Node>emptySet()));
	}

	/** For the expected utilities, with findings that may be in a copy of the network. */
	static AnswerPrecision ofUtilities(Network network, Known known) {
		return check(network, allAbove(network, Collections.<Node>emptySet(), known), known);
	}

	/**
	 * For the probability of the evidence itself. It depends on the tables of the nodes with a finding and of those above them, and on
	 * no utility. The options of an open decision count equally, whatever is known when it is made, so nothing above a decision matters.
	 */
	static AnswerPrecision ofEvidence(Network network, Known known) {
		List<Node> observed = new ArrayList<Node>();
		for (Node node : network.getNodes()) {
			if (hasFinding(node, known) || known.findings.containsKey(node)) {
				observed.add(node);
			}
		}
		return check(network, above(observed, false), known);
	}

	private static AnswerPrecision check(Network network, Set<Node> tables, Known known) {
		for (Node node : network.getNodes()) {
			if (tables.contains(node)) {
				Set<Node> parents = approximateParents(node, known);
				if (!parents.isEmpty()) {
					return new AnswerPrecision(node, parents.iterator().next());
				}
			}
		}
		return EXACT;
	}

	/** @return whether a child uses the value of this number, which has only bins, and there is evidence on that child or below it */
	static boolean isValueUsedByEvidence(Node number, Known known) {
		Deque<Node> next = new ArrayDeque<Node>();
		for (INode child : number.getChildNodes()) {
			if (approximateParents((Node) child, known).contains(number)) {
				next.add((Node) child);
			}
		}
		return isEvidenceIn(next, known);
	}

	/** @return whether a child has a table with a column for each bin of this number, and there is evidence on that child or below it */
	static boolean areBinsUsedByEvidence(Node number, Known known) {
		Deque<Node> next = new ArrayDeque<Node>();
		for (INode child : number.getChildNodes()) {
			if (part((Node) child) == null && !approximateParents((Node) child, known).contains(number)) {
				next.add((Node) child);
			}
		}
		return isEvidenceIn(next, known);
	}

	/** @return whether there is evidence on one of these nodes or below it */
	private static boolean isEvidenceIn(Deque<Node> next, Known known) {
		Set<Node> seen = identitySet();
		while (!next.isEmpty()) {
			Node node = next.poll();
			if (known.findings.containsKey(node) || hasFinding(node, known)) {
				return true;
			}
			if (seen.add(node)) {
				for (INode child : node.getChildNodes()) {
					next.add((Node) child);
				}
			}
		}
		return false;
	}

	/** @return the parents whose value the node's table was computed from, and that have only bins, in the order of their use */
	private static Set<Node> approximateParents(Node node, Known known) {
		NumericPart part = part(node);
		if (part != null) {
			return approximateParents(node, part, known);
		}
		Set<Node> found = new LinkedHashSet<Node>();
		if (node instanceof ProbabilisticNode) {
			for (String name : ((ProbabilisticNode) node).getValuesUsed()) {
				for (INode each : node.getParentNodes()) {
					Node parent = (Node) each;
					NumericFinding finding = known.findings.get(parent);
					if (parent.getName().equals(name) && isNumber(parent) && (finding == null || !finding.isValue())
							&& !hasSingleValues(parent)) {
						found.add(parent);
					}
				}
			}
		}
		return found;
	}

	/** @return the parents whose value the node's distribution needs, and that have only bins, in the order of their use */
	private static Set<Node> approximateParents(Node node, NumericPart part, Known known) {
		Set<Node> found = new LinkedHashSet<Node>();
		part.getDistribution().eachUse(new ParentUses() {
			private Node node(ParentReference reference) {
				for (INode parent : node.getParentNodes()) {
					if (parent.getName().equals(reference.getName())) {
						return (Node) parent;
					}
				}
				throw new NumericModelException(node.getName() + ": " + reference + " is not one of its parents.");
			}

			@Override
			public Double observed(ParentReference reference) {
				NumericFinding finding = known.findings.get(node(reference));
				return finding != null && finding.isValue() ? finding.getLow() : null;
			}

			@Override
			public void threshold(ParentReference reference, Comparison comparison, double constant) {
				if (observed(reference) != null) {
					return;
				}
				Node parent = node(reference);
				BinEdges edges = edges(parent);
				if (!edges.getType().isWhole() && (comparison == Comparison.EQUAL || comparison == Comparison.NOT_EQUAL)) {
					value(reference);
					return;
				}
				for (double edge : BinEdges.thresholds(edges.getType(), comparison, constant)) {
					// with a constant outside of the range, all values are on the same side
					if (edge > edges.getType().getLow() && edge < edges.getType().getHigh() && !edges.isEdge(edge)) {
						value(reference);
					}
				}
			}

			@Override
			public void value(ParentReference reference) {
				Node parent = node(reference);
				if (observed(reference) == null && !hasSingleValues(parent)) {
					found.add(parent);
				}
			}

			@Override
			public void state(ParentReference reference, String state) {
				// a state is what it is
			}
		});
		return found;
	}

	private static NumericPart part(Node node) {
		return node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
	}

	private static boolean isNumber(Node node) {
		return part(node) != null && part(node).isNumeric();
	}

	private static BinEdges edges(Node node) {
		BinEdges edges = part(node).getEdges();
		if (edges == null) {
			throw new NumericModelException(node.getName() + ": its bins aren't calculated yet.");
		}
		return edges;
	}

	/** @return whether each bin is one whole number, so that the bin says the value */
	private static boolean hasSingleValues(Node node) {
		BinEdges edges = edges(node);
		boolean single = edges.getType().isWhole();
		for (int i = 0; single && i < edges.getBinCount(); i++) {
			single = edges.getEdge(i + 1) - edges.getEdge(i) == 1;
		}
		return single;
	}

	/**
	 * @return whether the findings say exactly what the node is. That a number is in some bin doesn't: a child that uses its value
	 *         still says something about where in the bin it is, and so about the node's parents
	 */
	private static boolean isFixed(Node node, Known known) {
		NumericFinding finding = known.findings.get(node);
		if (finding != null) {
			return finding.isValue();
		}
		if (!hasFinding(node, known) || isNumber(node) && !hasSingleValues(node)) {
			return false;
		}
		TreeVariable variable = (TreeVariable) known.entered(node);
		return variable.hasEvidence() && !variable.hasLikelihood() && !variable.isNegativeFinding() && variable.getVectorFinding() == null;
	}

	private static boolean hasFinding(Node node, Known known) {
		Node entered = known.entered(node);
		return entered instanceof TreeVariable
				&& (((TreeVariable) entered).hasEvidence() || ((TreeVariable) entered).hasLikelihood() || known.soft.contains(entered));
	}


	/**
	 * Bayes-Ball (Shachter 1998): the nodes whose tables can change the probabilities of the queries together. They are the ones where
	 * another parent wouldn't be d-separated from all the queries.
	 */
	private static Set<Node> relevant(Collection<Node> queries, Known known) {
		Set<Node> tables = identitySet();
		Set<Node> passedDown = identitySet();
		Deque<Node> fromChild = new ArrayDeque<Node>();
		Deque<Node> fromParent = new ArrayDeque<Node>();
		fromChild.addAll(queries);
		while (!fromChild.isEmpty() || !fromParent.isEmpty()) {
			boolean up = !fromChild.isEmpty();
			Node node = up ? fromChild.poll() : fromParent.poll();
			boolean fixed = isFixed(node, known);
			if (up && fixed) {
				continue; // what is above can't change a value that is known
			}
			// a finding below a table, or on its node, says something about the parents
			boolean observed = fixed || hasFinding(node, known) || known.findings.containsKey(node);
			if ((up || observed) && tables.add(node)) {
				for (INode parent : node.getParentNodes()) {
					fromChild.add((Node) parent);
				}
			}
			if (!fixed && passedDown.add(node)) {
				for (INode child : node.getChildNodes()) {
					fromParent.add((Node) child);
				}
			}
		}
		return tables;
	}

	/** @return the queries, the utilities, all nodes with a finding, and everything above them: more than can change the answer */
	private static Set<Node> allAbove(Network network, Collection<Node> queries, Known known) {
		List<Node> from = new ArrayList<Node>(queries);
		for (Node node : network.getNodes()) {
			if (node instanceof UtilityNode || hasFinding(node, known) || known.findings.containsKey(node)) {
				from.add(node);
			}
		}
		return above(from, true);
	}

	/** @return these nodes and everything above them; what is above a decision only if asked for */
	private static Set<Node> above(Collection<Node> nodes, boolean isAboveDecisionsToo) {
		Set<Node> result = identitySet();
		Deque<Node> next = new ArrayDeque<Node>(nodes);
		while (!next.isEmpty()) {
			Node node = next.poll();
			if (result.add(node) && (isAboveDecisionsToo || !(node instanceof DecisionNode))) {
				List<INode> parents = node.getParentNodes();
				for (INode parent : parents) {
					next.add((Node) parent);
				}
			}
		}
		return result;
	}

	private static Set<Node> identitySet() {
		return Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	}
}
