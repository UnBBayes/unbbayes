package unbbayes.prs.id;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * The order in which the decisions of an influence diagram are made (#4120). The calculation needs one for all decisions. Where the arcs
 * leave it open, UnBBayes chooses one itself, <b>only if it can show that every order gives the same answers</b>. No arc is added.
 * <p>
 * Decision A comes <i>before</i> B if arcs lead from A to B, directly or through other nodes. <i>Known</i> at B are the chance nodes with
 * an arc to B or to a decision before B. The order of two decisions doesn't matter if neither comes before the other, and
 * <ol>
 * <li>they are in separate parts of the network: no path joins them, in whatever direction the arcs are read. A utility that depends on
 * both joins them; or</li>
 * <li>the same chance nodes are known at both, also when that is none.</li>
 * </ol>
 * Every pair without an order has to pass.
 * <p>
 * <b>Why this is enough.</b> Any two orders that respect the arcs can be turned into each other by swapping neighbours that have no order
 * between them. In case 2, nothing new is observed between the two, so two maximizations stand side by side and may be swapped:
 *
 * <pre>
 * max over a of (max over b of EU(a, b))  =  max over b of (max over a of EU(a, b))
 * </pre>
 *
 * In case 1 the parts share no table and no utility, and utilities are added up, so what is known in one part changes nothing in the other.
 * The other decisions around the two don't matter either: every pair has passed, so in <i>every</i> order a decision knows what the arcs
 * say, and nothing more about its own part.
 * <p>
 * <b>What is the same in every order</b> are the expected utilities of the options, the probabilities and the value of the best plan.
 * {@link BestPlan} shows a later decision for the best choice at the earlier ones, so its other numbers belong to the chosen order.
 * <p>
 * The rule is careful: some networks that fail it would have the same answers in every order too. It looks at the arcs only, never at
 * numbers or findings.
 */
public final class DecisionOrder {

	private final List<DecisionNode> decisions;
	private final boolean chosen;
	private final DecisionNode first;
	private final DecisionNode second;

	private DecisionOrder(List<DecisionNode> decisions, boolean chosen, DecisionNode first, DecisionNode second) {
		this.decisions = Collections.unmodifiableList(decisions);
		this.chosen = chosen;
		this.first = first;
		this.second = second;
	}

	/**
	 * Goes by the arcs. Among the decisions that could come next, the one with the fewest known chance nodes is taken, and then the first
	 * by name, so that the place in the file never matters.
	 * @param nodes all nodes of a network, or at least its decisions; they are only read
	 * @return the order, or the first pair for which it matters and is missing
	 */
	public static DecisionOrder of(Collection<? extends INode> nodes) {
		// by name first, so that the result doesn't depend on the order of the nodes
		List<DecisionNode> open = new ArrayList<DecisionNode>();
		for (INode node : nodes) {
			if (node instanceof DecisionNode) {
				open.add((DecisionNode) node);
			}
		}
		open.sort(Comparator.comparing(DecisionNode::getName));

		Map<DecisionNode, Set<INode>> before = new LinkedHashMap<DecisionNode, Set<INode>>();
		for (DecisionNode decision : open) {
			Set<INode> above = reach(decision, false);
			above.retainAll(open);
			above.remove(decision);
			before.put(decision, above);
		}
		Map<DecisionNode, Set<INode>> known = new LinkedHashMap<DecisionNode, Set<INode>>();
		for (DecisionNode decision : open) {
			Set<INode> seen = new HashSet<INode>(decision.getParentNodes());
			before.get(decision).forEach(earlier -> seen.addAll(earlier.getParentNodes()));
			seen.removeIf(node -> node instanceof DecisionNode);
			known.put(decision, seen);
		}

		boolean chosen = false;
		for (int i = 0; i < open.size(); i++) {
			Set<INode> part = null;
			for (DecisionNode other : open.subList(i + 1, open.size())) {
				DecisionNode decision = open.get(i);
				if (before.get(decision).contains(other) || before.get(other).contains(decision)) {
					continue;
				}
				chosen = true;
				if (!known.get(decision).equals(known.get(other))) {
					part = part == null ? reach(decision, true) : part;
					if (part.contains(other)) {
						return new DecisionOrder(Collections.<DecisionNode>emptyList(), false, decision, other);
					}
				}
			}
		}

		List<DecisionNode> order = new ArrayList<DecisionNode>();
		while (!open.isEmpty()) {
			Predicate<DecisionNode> canBeNext = decision -> order.containsAll(before.get(decision));
			// min takes the first of equals, and they are sorted by name; in a cycle none can be next, and compiling refuses that itself
			DecisionNode next = open.stream().filter(canBeNext).min(Comparator.comparing(decision -> known.get(decision).size()))
					.orElse(open.get(0));
			order.add(next);
			open.remove(next);
		}
		return new DecisionOrder(order, chosen, null, null);
	}

	/** @return this node and everything that a path leads to: against the arcs only, or in both directions */
	private static Set<INode> reach(INode from, boolean isBothWays) {
		Set<INode> found = new HashSet<INode>();
		List<INode> queue = new ArrayList<INode>();
		found.add(from);
		queue.add(from);
		while (!queue.isEmpty()) {
			INode node = queue.remove(queue.size() - 1);
			List<INode> next = new ArrayList<INode>(node.getParentNodes());
			if (isBothWays) {
				next.addAll(node.getChildNodes());
			}
			for (INode neighbour : next) {
				if (found.add(neighbour)) {
					queue.add(neighbour);
				}
			}
		}
		return found;
	}

	/** @return false if the order of two decisions matters and no arc gives it: {@link #getFirst()} and {@link #getSecond()} */
	public boolean isFound() {
		return first == null;
	}

	/** @return the decisions in the order in which they are made; empty if there is no decision or the order isn't {@link #isFound() found} */
	public List<DecisionNode> getDecisions() {
		return decisions;
	}

	/** @return true if the arcs leave the order open somewhere, so that UnBBayes chose it */
	public boolean isChosen() {
		return chosen;
	}

	/** @return one of the two decisions whose order is missing, the first by name; null if the order is found */
	public DecisionNode getFirst() {
		return first;
	}

	/** @return the other one, or null */
	public DecisionNode getSecond() {
		return second;
	}
}
