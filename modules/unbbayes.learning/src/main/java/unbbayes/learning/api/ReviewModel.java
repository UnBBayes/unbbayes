package unbbayes.learning.api;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningProblem.Kind;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The learned arcs, and what a person changes in them. One thread uses it: the window's, or the program's.
 * <p>
 * A change that isn't possible changes nothing and returns the reason. A change that worked returns an empty
 * {@link Optional}, and is one step to {@link #undo()}. A variable that isn't there, or two variables without an arc where
 * one is needed, is an {@link IllegalArgumentException}.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class ReviewModel {

	/** The arcs at one moment. It can't change, so undo only goes back to an older one. */
	private static final class State {
		private final List<LearnedArc> arcs;
		/**
		 * The learned connections, with the directions that are sure. It keeps those that were removed, because removing an
		 * arc tells nothing about the direction of the others.
		 */
		private final Pdag learned;

		State(List<LearnedArc> arcs, Pdag learned) {
			this.arcs = Collections.unmodifiableList(arcs);
			this.learned = learned;
		}
	}

	private final LearningRequest request;
	private final StructureConstraints facts;
	private final Deque<State> before = new ArrayDeque<State>();
	private final Deque<State> after = new ArrayDeque<State>();
	private State now;

	/** @param result what was learned; it doesn't change */
	public ReviewModel(LearningResult result) {
		request = result.getRequest();
		facts = request.getKnowledge();
		Pdag learned = new Pdag(request.getVariables());
		for (LearnedArc arc : result.getArcs()) {
			if (arc.isOpen()) {
				learned.addUndirected(arc.getFrom(), arc.getTo());
			} else {
				learned.addDirected(arc.getFrom(), arc.getTo());
			}
		}
		now = new State(result.getArcs(), learned);
	}

	/** @return the arcs as they are now, in the order of {@link LearningResult#getArcs()} */
	public List<LearnedArc> getArcs() {
		return now.arcs;
	}

	/**
	 * Says that an arc points this way, also if it does already. It is no longer open, and other open arcs can get their
	 * direction from it: with {@code a - b - c}, {@code c -> b} leaves only {@code b -> a}.
	 *
	 * @return why it isn't possible, or empty
	 */
	public Optional<LearningProblem> direct(String from, String to) {
		if (find(now.arcs, from, to) == null) {
			throw new IllegalArgumentException("There is no arc between " + from + " and " + to);
		}
		return choose(from, to);
	}

	/**
	 * Draws an arc, or brings back one that was removed. If the two are connected already, it does what
	 * {@link #direct(String, String)} does. A circle can come from an open arc as it is shown now; the new arc is then
	 * possible once that one is turned.
	 *
	 * @return why it isn't possible, or empty
	 */
	public Optional<LearningProblem> add(String from, String to) {
		checkNames(from, to);
		return choose(from, to);
	}

	/**
	 * Removes the arc between two variables, whichever way it points. The others stay as they are, also the open ones.
	 *
	 * @return why it isn't possible, or empty
	 */
	public Optional<LearningProblem> remove(String from, String to) {
		LearnedArc arc = find(now.arcs, from, to);
		if (arc == null) {
			throw new IllegalArgumentException("There is no arc between " + from + " and " + to);
		}
		if (arc.isRequired()) {
			return problem(Kind.CHANGE_AGAINST_KNOWLEDGE, Arrays.asList(arc.getFrom(), arc.getTo()));
		}
		List<LearnedArc> arcs = new ArrayList<LearnedArc>(now.arcs);
		arcs.remove(arc);
		change(new State(arcs, now.learned));
		return Optional.empty();
	}

	private Optional<LearningProblem> choose(String from, String to) {
		if (!facts.isAllowed(from, to) || facts.isRequired(to, from)) {
			return problem(Kind.CHANGE_AGAINST_KNOWLEDGE, Arrays.asList(from, to));
		}
		LearnedArc old = find(now.arcs, from, to);
		if (old != null && !old.isOpen() && old.getFrom().equals(from)) {
			return Optional.empty(); // nothing to change, so nothing to undo
		}
		Pdag learned = now.learned;
		Pdag shown = learned;
		if (learned.isAdjacent(from, to)) {
			learned = new Pdag(learned);
			learned.addDirected(from, to);
			StructureSearch.applyAllRules(learned);
			shown = directionsNear(learned);
		}
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		List<LearnedArc> turned = new ArrayList<LearnedArc>();
		for (LearnedArc arc : now.arcs) {
			if (arc == old) {
				if (arc.getFrom().equals(from)) {
					arcs.add(arc(from, to, false));
				}
				continue;
			}
			boolean wasLearned = learned.isAdjacent(arc.getFrom(), arc.getTo());
			boolean open = arc.isOpen() && learned.isUndirected(arc.getFrom(), arc.getTo());
			if (arc.isOpen() && wasLearned && shown.isDirected(arc.getTo(), arc.getFrom())) {
				turned.add(arc(arc.getTo(), arc.getFrom(), open));
			} else {
				arcs.add(arc(arc.getFrom(), arc.getTo(), open));
			}
		}
		if (old == null || !old.getFrom().equals(from)) {
			turned.add(arc(from, to, false));
		}
		arcs.addAll(turned); // a new parent comes after the others in the table
		arcs = byVariable(arcs);
		List<String> circle = circle(arcs, from, to);
		if (!circle.isEmpty()) {
			return problem(Kind.CHANGE_CLOSES_CIRCLE, circle);
		}
		change(new State(arcs, learned));
		return Optional.empty();
	}

	/**
	 * Gives each open arc a direction, the one it has now where the sure ones allow it, so that they fit together: they
	 * close no circle, and no two of them meet in a new way.
	 */
	private Pdag directionsNear(Pdag learned) {
		Pdag shown = new Pdag(learned);
		for (LearnedArc arc : now.arcs) {
			if (shown.isAdjacent(arc.getFrom(), arc.getTo()) && shown.isUndirected(arc.getFrom(), arc.getTo())) {
				shown.addDirected(arc.getFrom(), arc.getTo());
				StructureSearch.applyAllRules(shown);
			}
		}
		return shown;
	}

	private LearnedArc arc(String from, String to, boolean open) {
		return new LearnedArc(from, to, open, facts.isRequired(from, to));
	}

	private List<LearnedArc> byVariable(List<LearnedArc> arcs) {
		List<LearnedArc> sorted = new ArrayList<LearnedArc>();
		for (String variable : request.getVariables()) {
			for (LearnedArc arc : arcs) {
				if (arc.getTo().equals(variable)) {
					sorted.add(arc);
				}
			}
		}
		return sorted;
	}

	/** @return the variables of a circle, each pointing to the next, if possible one with the new arc; empty if there is none */
	private List<String> circle(List<LearnedArc> arcs, String from, String to) {
		Map<String, List<String>> children = new HashMap<String, List<String>>();
		for (String variable : request.getVariables()) {
			children.put(variable, new ArrayList<String>());
		}
		for (LearnedArc arc : arcs) {
			children.get(arc.getFrom()).add(arc.getTo());
		}
		List<String> starts = new ArrayList<String>(Arrays.asList(from));
		starts.addAll(request.getVariables());
		for (String start : starts) {
			// the shortest way from each child back to the start
			for (String child : start.equals(from) ? Arrays.asList(to) : children.get(start)) {
				Map<String, String> cameFrom = new HashMap<String, String>();
				Deque<String> open = new ArrayDeque<String>(Arrays.asList(child));
				Set<String> seen = new HashSet<String>(open);
				while (!open.isEmpty()) {
					String at = open.remove();
					if (at.equals(start)) {
						List<String> circle = new ArrayList<String>();
						for (String on = cameFrom.get(at); on != null; on = cameFrom.get(on)) {
							circle.add(0, on);
						}
						circle.add(0, start);
						return circle;
					}
					for (String next : children.get(at)) {
						if (seen.add(next)) {
							cameFrom.put(next, at);
							open.add(next);
						}
					}
				}
			}
		}
		return Collections.emptyList();
	}

	private void checkNames(String from, String to) {
		for (String name : Arrays.asList(from, to)) {
			if (!request.getVariables().contains(name)) {
				throw new IllegalArgumentException("No learned variable is named " + name);
			}
		}
		if (from.equals(to)) {
			throw new IllegalArgumentException("An arc from " + from + " to itself is not possible");
		}
	}

	private LearnedArc find(List<LearnedArc> arcs, String one, String other) {
		checkNames(one, other);
		for (LearnedArc arc : arcs) {
			if (arc.getFrom().equals(one) && arc.getTo().equals(other)
					|| arc.getFrom().equals(other) && arc.getTo().equals(one)) {
				return arc;
			}
		}
		return null;
	}

	private static Optional<LearningProblem> problem(Kind kind, List<String> variables) {
		return Optional.of(new LearningProblem(kind, variables, null));
	}

	private void change(State next) {
		before.push(now);
		after.clear();
		now = next;
	}

	/** @return whether there is a change to undo */
	public boolean canUndo() {
		return !before.isEmpty();
	}

	/** @return whether there is an undone change to do again */
	public boolean canRedo() {
		return !after.isEmpty();
	}

	/** Takes back the last change; without one, it does nothing. */
	public void undo() {
		if (canUndo()) {
			after.push(now);
			now = before.pop();
		}
	}

	/** Does the last undone change again; without one, it does nothing. */
	public void redo() {
		if (canRedo()) {
			before.push(now);
			now = after.pop();
		}
	}

	/**
	 * @return a new network with the arcs as they are now
	 * @see LearningResult#createNetwork()
	 */
	public ProbabilisticNetwork createNetwork() {
		return LearnedNetwork.of(request, now.arcs);
	}
}
