package unbbayes.learning.api;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningProblem.Kind;
import unbbayes.learning.constraint.KnownDirections;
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
		/** The arcs of the network, and between them those that {@link ReviewModel#leaveOutBelow} left out. */
		private final List<LearnedArc> all;
		/** The arcs of the network. */
		private final List<LearnedArc> arcs;
		/** The pairs that the person drew or directed. {@link ReviewModel#leaveOutBelow} never leaves them out. */
		private final Set<Set<String>> chosen;
		/** Below this share, arcs are left out. */
		private final double level;
		/** What the person did to get here, in order, see {@link ReviewModel#steps()}. */
		private List<String[]> steps = Collections.emptyList();
		/**
		 * The learned connections, with the directions that are sure. It keeps those that were removed, because removing an
		 * arc tells nothing about the direction of the others.
		 */
		private final Pdag learned;

		State(List<LearnedArc> all, List<LearnedArc> out, Set<Set<String>> chosen, double level, Pdag learned) {
			this.all = all;
			List<LearnedArc> arcs = new ArrayList<LearnedArc>(all);
			arcs.removeAll(out);
			this.arcs = Collections.unmodifiableList(arcs);
			this.chosen = chosen;
			this.level = level;
			this.learned = learned;
		}

		/** The arcs that {@link ReviewModel#leaveOutBelow} left out. */
		List<LearnedArc> out() {
			List<LearnedArc> out = new ArrayList<LearnedArc>(all);
			out.removeAll(arcs);
			return out;
		}
	}

	/** Another variable competes from this share of the resamples. */
	private static final double COMPETES = 0.25;
	/** How many ways {@link #checkDirections()} tries before it gives up. */
	private static final int MOST_TRIES = 500;

	private final LearningRun run;
	private final LearningRequest request;
	private final StructureConstraints facts;
	private final Deque<State> before = new ArrayDeque<State>();
	private final Deque<State> after = new ArrayDeque<State>();
	/** The connections as they were learned, with the directions that the search was sure of. */
	private final Pdag found;
	/** The same connections, with only the directions that every network has that fits the data as well and obeys the facts. */
	private final Pdag sure;
	/** The arcs as they were learned */
	private final List<LearnedArc> first;
	private State now;
	private List<LeftOutPair> pairs;
	private boolean hasShares;

	/** @param result what was learned; it doesn't change */
	public ReviewModel(LearningResult result) {
		run = result.run();
		request = result.getRequest();
		pairs = result.pairs();
		hasShares = !result.getNoShares().isPresent();
		facts = request.getKnowledge();
		Pdag learned = new Pdag(request.getVariables());
		Pdag shown = new Pdag(request.getVariables());
		for (LearnedArc arc : result.getArcs()) {
			shown.addDirected(arc.getFrom(), arc.getTo());
			if (arc.isOpen()) {
				learned.addUndirected(arc.getFrom(), arc.getTo());
			} else {
				learned.addDirected(arc.getFrom(), arc.getTo());
			}
		}
		found = learned;
		first = result.getArcs();
		sure = KnownDirections.of(shown, facts);
		now = new State(result.getArcs(), Collections.<LearnedArc>emptyList(), Collections.<Set<String>>emptySet(), 0, learned);
	}

	/**
	 * @return what the person did to get to these arcs, in order: {@code add from to}, {@code remove from to},
	 *         {@code level share} or {@code fit}. Doing the same to a new review of the same result gives the same arcs
	 */
	List<String[]> steps() {
		return now.steps;
	}

	/** @return the arcs as they are now, in the order of {@link LearningResult#getArcs()} */
	public List<LearnedArc> getArcs() {
		return now.arcs;
	}

	/** @return whether the person chose the direction of this arc */
	public boolean isChosen(LearnedArc arc) {
		return now.chosen.contains(pair(arc));
	}

	/**
	 * @return the pairs that at least one resample connected but that have no arc now, the most frequent first. That
	 *         includes learned arcs that were removed or left out. {@link #add} brings one back. Empty without shares
	 */
	public List<LeftOutPair> getLeftOut() {
		return LearnedArc.without(pairs, now.arcs);
	}

	/**
	 * Gives the review the shares of the finished run, when it began with {@link LearningListener#arcsFound}. The changes so
	 * far stay, and it isn't a step to undo. If the review has its shares already, or the
	 * result has none either, nothing changes.
	 *
	 * @param result what {@link LearningRun#learn()} of the same run returned
	 * @throws IllegalArgumentException if it comes from another run
	 */
	public void useShares(LearningResult result) {
		if (result.run() != run) {
			throw new IllegalArgumentException("The result comes from another run");
		}
		if (hasShares || result.getNoShares().isPresent()) {
			return;
		}
		pairs = result.pairs();
		hasShares = true;
		now = withShares(now);
		for (Deque<State> states : Arrays.asList(before, after)) {
			List<State> old = new ArrayList<State>(states);
			states.clear();
			for (State state : old) {
				states.add(withShares(state));
			}
		}
	}

	/** @param state one from before the shares, so {@link #leaveOutBelow} has left nothing out */
	private State withShares(State state) {
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		for (LearnedArc arc : state.all) {
			arcs.add(arc(arc.getFrom(), arc.getTo(), arc.isOpen()));
		}
		State shared = leaveOut(new State(arcs, Collections.<LearnedArc>emptyList(), state.chosen, state.level, state.learned),
				state.level);
		shared.steps = state.steps;
		return shared;
	}

	/**
	 * Leaves out the learned arcs that fewer of the resamples connected. A lower share brings back those that a higher one
	 * left out, and 0 all of them; an arc that would close a circle by now stays out. An arc that is required, or that
	 * the person drew or directed, always stays; confirming an arc whose direction the data told doesn't count. Before the
	 * shares are there, this waits for {@link #useShares}.
	 *
	 * @param share from 0 to 1
	 */
	public void leaveOutBelow(double share) {
		if (!(share >= 0 && share <= 1)) {
			throw new IllegalArgumentException("The share must be from 0 to 1, not " + share);
		}
		State next = leaveOut(now, share);
		if (share != now.level || !next.arcs.equals(now.arcs)) {
			change(next, "level", String.valueOf(share));
		}
	}

	private State leaveOut(State state, double share) {
		List<LearnedArc> out = new ArrayList<LearnedArc>();
		List<LearnedArc> back = new ArrayList<LearnedArc>();
		List<LearnedArc> arcs = new ArrayList<LearnedArc>(state.arcs);
		for (LearnedArc arc : state.all) {
			if (arc.getStrength().orElse(1) < share && !arc.isRequired() && !state.chosen.contains(pair(arc))) {
				out.add(arc);
			} else if (!state.arcs.contains(arc)) {
				back.add(arc);
			}
		}
		arcs.removeAll(out);
		Collections.sort(back, Comparator.comparingDouble((LearnedArc arc) -> arc.getStrength().orElse(1)).reversed());
		for (LearnedArc arc : back) {
			arcs.add(arc);
			if (!circle(arcs, arc.getFrom(), arc.getTo()).isEmpty()) {
				arcs.remove(arc);
				out.add(arc);
			}
		}
		return new State(state.all, out, state.chosen, share, state.learned);
	}

	private static Set<String> pair(LearnedArc arc) {
		return new HashSet<String>(Arrays.asList(arc.getFrom(), arc.getTo()));
	}

	/**
	 * Says that an arc points this way, also if it does already. It is no longer open, and other open arcs can get their
	 * direction from it: with {@code a - b - c}, {@code c -> b} leaves only {@code b -> a}. If it points that way already
	 * and isn't open, nothing changes, unless the data couldn't tell its direction and the person hasn't chosen it yet: then
	 * it counts as their choice.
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
	 * Draws an arc, or brings back one that was removed or left out. If the two are connected already, it does what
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
		List<LearnedArc> arcs = new ArrayList<LearnedArc>(now.all);
		arcs.remove(arc);
		change(new State(arcs, now.out(), now.chosen, now.level, now.learned), "remove", from, to);
		return Optional.empty();
	}

	private Optional<LearningProblem> choose(String from, String to) {
		if (!facts.isAllowed(from, to) || facts.isRequired(to, from)) {
			return problem(Kind.CHANGE_AGAINST_KNOWLEDGE, Arrays.asList(from, to));
		}
		LearnedArc old = find(now.all, from, to);
		LearnedArc learnt = LearnedArc.find(first, from, to);
		boolean untold = learnt != null && learnt.isOpen() && old != null && !now.chosen.contains(pair(old));
		if (now.arcs.contains(old) && !old.isOpen() && old.getFrom().equals(from) && !untold) {
			return Optional.empty(); // nothing to change, so nothing to undo
		}
		State next = chosen(now, from, to);
		List<String> circle = circle(next.arcs, from, to);
		if (!circle.isEmpty()) {
			return problem(Kind.CHANGE_CLOSES_CIRCLE, circle);
		}
		change(next, "add", from, to);
		return Optional.empty();
	}

	/**
	 * {@code state} with the arc {@code from -> to} chosen. Between learned variables the other directions are worked out
	 * anew, from the learned ones and all the choices at once: what followed an earlier choice stays only if the choices
	 * still leave it one direction, in whatever order they were made.
	 */
	private State chosen(State state, String from, String to) {
		LearnedArc old = find(state.all, from, to);
		Set<String> pair = new HashSet<String>(Arrays.asList(from, to));
		boolean again = found.isAdjacent(from, to);
		Pdag learned = state.learned;
		Pdag shown = learned;
		List<LearnedArc> base = state.all;
		if (again) {
			learned = new Pdag(found);
			for (Set<String> choice : state.chosen) {
				if (!choice.equals(pair)) {
					keep(learned, state.learned, choice);
				}
			}
			learned.addDirected(from, to);
			KnownDirections.applyAllRules(learned);
			base = new ArrayList<LearnedArc>();
			for (LearnedArc arc : state.all) {
				LearnedArc was = LearnedArc.find(first, arc.getFrom(), arc.getTo());
				boolean asLearned = was != null && !state.chosen.contains(pair(arc));
				base.add(asLearned ? arc(was.getFrom(), was.getTo(), was.isOpen()) : arc);
			}
			shown = directionsNear(learned, base, state);
		}
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		List<LearnedArc> turned = new ArrayList<LearnedArc>();
		List<LearnedArc> out = new ArrayList<LearnedArc>();
		for (int i = 0; i < state.all.size(); i++) {
			LearnedArc arc = state.all.get(i), was = base.get(i);
			if (arc == old) {
				if (arc.getFrom().equals(from)) {
					arcs.add(arc(from, to, false));
				}
				continue;
			}
			boolean wasLearned = learned.isAdjacent(was.getFrom(), was.getTo());
			boolean open = was.isOpen() && (!wasLearned || learned.isUndirected(was.getFrom(), was.getTo()));
			boolean turns = was.isOpen() && wasLearned && shown.isDirected(was.getTo(), was.getFrom());
			LearnedArc next = turns ? arc(was.getTo(), was.getFrom(), open) : arc(was.getFrom(), was.getTo(), open);
			// turned from how it shows now, not from how it was learned
			(next.getFrom().equals(arc.getFrom()) ? arcs : turned).add(next);
			if (!state.arcs.contains(arc)) {
				out.add(next);
			}
		}
		if (old == null || !old.getFrom().equals(from)) {
			turned.add(arc(from, to, false));
		}
		arcs.addAll(turned); // a new parent comes after the others in the table
		arcs = byVariable(arcs);
		Set<Set<String>> chosen = new LinkedHashSet<Set<String>>(state.chosen);
		chosen.remove(pair(arc(from, to, false))); // the newest choice is the last one
		chosen.add(pair(arc(from, to, false)));
		return new State(arcs, out, chosen, state.level, learned);
	}

	/** Gives {@code graph} the direction that the person chose for those two in {@code chosen}, if they chose one. */
	private void keep(Pdag graph, Pdag chosen, Set<String> choice) {
		Iterator<String> two = choice.iterator();
		String one = two.next(), other = two.next();
		if (found.isAdjacent(one, other) && chosen.isDirected(one, other)) {
			graph.addDirected(one, other);
		} else if (found.isAdjacent(one, other) && chosen.isDirected(other, one)) {
			graph.addDirected(other, one);
		}
	}

	/**
	 * Gives each open arc a direction, the one it has now where the sure ones allow it, so that they fit together: they
	 * close no circle, and no two of them meet in a new way.
	 */
	private Pdag directionsNear(Pdag learned, List<LearnedArc> base, State state) {
		Pdag shown = new Pdag(learned);
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		for (int i = 0; i < base.size(); i++) {
			if (state.arcs.contains(state.all.get(i))) {
				arcs.add(base.get(i));
			}
		}
		for (int i = 0; i < base.size(); i++) {
			if (!state.arcs.contains(state.all.get(i))) {
				arcs.add(base.get(i));
			}
		} // last, so that they turn none of the others
		for (LearnedArc arc : arcs) {
			if (shown.isAdjacent(arc.getFrom(), arc.getTo()) && shown.isUndirected(arc.getFrom(), arc.getTo())) {
				shown.addDirected(arc.getFrom(), arc.getTo());
				KnownDirections.applyAllRules(shown);
			}
		}
		return shown;
	}

	/**
	 * Says whether the arcs still fit the data as well as the ones that were learned. They don't if two of them now meet at a
	 * variable where they didn't meet before, or the other way round. It looks only at arcs that were learned, not at
	 * those that the person drew.
	 *
	 * @return whether they fit, and if not, what is in the way and directions that do
	 */
	public DirectionCheck checkDirections() {
		List<LearnedArc> learned = new ArrayList<LearnedArc>();
		for (LearnedArc arc : now.arcs) {
			if (sure.isAdjacent(arc.getFrom(), arc.getTo())) {
				learned.add(arc);
			}
		}
		if (fit(learned)) {
			return new DirectionCheck(true, Collections.<String>emptyList(), now.arcs);
		}
		List<LearnedArc> choices = new ArrayList<LearnedArc>();
		for (Set<String> pair : now.chosen) {
			for (LearnedArc arc : learned) {
				if (pair(arc).equals(pair)) {
					choices.add(arc);
				}
			}
		}
		List<LearnedArc> clash = new ArrayList<LearnedArc>();
		if (!fit(choices)) {
			clash.addAll(choices);
			for (LearnedArc choice : choices) {
				clash.remove(choice);
				if (fit(clash)) {
					clash.add(choice); // the others fit without this one, so it is needed for the clash
				}
			}
		}
		// what to try first: the other choices, then the clash turned round, then the arcs as they are
		List<String[]> wanted = new ArrayList<String[]>();
		for (LearnedArc choice : choices) {
			if (!clash.contains(choice)) {
				wanted.add(new String[] { choice.getFrom(), choice.getTo() });
			}
		}
		for (LearnedArc choice : clash) {
			wanted.add(new String[] { choice.getTo(), choice.getFrom() });
		}
		for (LearnedArc arc : learned) {
			wanted.add(new String[] { arc.getFrom(), arc.getTo() });
		}
		Pdag fitting = complete(sure, wanted, 0, new int[] { MOST_TRIES });
		Set<String> inTheWay = new LinkedHashSet<String>(request.getVariables());
		Set<String> ofClash = new HashSet<String>();
		for (LearnedArc choice : clash) {
			ofClash.addAll(pair(choice));
		}
		inTheWay.retainAll(ofClash);
		return new DirectionCheck(false, inTheWay,
				fitting == null ? Collections.<LearnedArc>emptyList() : turned(fitting, now.arcs));
	}

	/**
	 * Turns the arcs so that they are those of {@link DirectionCheck#getDirections()}. It is one step to undo.
	 *
	 * @return whether the arcs fit now; if no such set was found, nothing changes
	 */
	public boolean useDirectionsThatFit() {
		DirectionCheck check = checkDirections();
		if (check.isFitting()) {
			return true;
		}
		if (check.getDirections().isEmpty()) {
			return false;
		}
		Pdag fitting = new Pdag(sure);
		for (LearnedArc arc : check.getDirections()) {
			if (sure.isAdjacent(arc.getFrom(), arc.getTo())) {
				direct(fitting, arc.getFrom(), arc.getTo());
			}
		}
		for (LearnedArc arc : now.out()) { // not in the network now, but they can come back
			if (sure.isAdjacent(arc.getFrom(), arc.getTo())) {
				direct(fitting, arc.getFrom(), arc.getTo());
			}
		}
		// the person's choices, as they are now, are what other directions depend on
		Pdag learned = new Pdag(sure);
		for (LearnedArc arc : check.getDirections()) {
			if (now.chosen.contains(pair(arc)) && sure.isAdjacent(arc.getFrom(), arc.getTo())) {
				direct(learned, arc.getFrom(), arc.getTo());
			}
		}
		for (LearnedArc arc : turned(fitting, now.all)) {
			boolean wasLearned = found.isAdjacent(arc.getFrom(), arc.getTo());
			if (wasLearned && !found.isUndirected(arc.getFrom(), arc.getTo())) {
				learned.addDirected(arc.getFrom(), arc.getTo());
			}
		}
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		List<LearnedArc> out = new ArrayList<LearnedArc>();
		for (LearnedArc arc : turned(fitting, now.all)) {
			boolean open = learned.isAdjacent(arc.getFrom(), arc.getTo())
					&& learned.isUndirected(arc.getFrom(), arc.getTo());
			LearnedArc next = arc(arc.getFrom(), arc.getTo(), open);
			arcs.add(next);
			if (find(now.arcs, arc.getFrom(), arc.getTo()) == null) {
				out.add(next);
			}
		}
		change(new State(byVariable(arcs), out, now.chosen, now.level, learned), "fit");
		return true;
	}

	/** @return whether one network that fits the data as well as the learned one has all these arcs */
	private boolean fit(List<LearnedArc> arcs) {
		Pdag graph = new Pdag(sure);
		for (LearnedArc arc : arcs) {
			if (!direct(graph, arc.getFrom(), arc.getTo())) {
				return false;
			}
		}
		return true;
	}

	/** Gives a connection this direction, and the others what follows from it. @return false if it has the other one */
	private static boolean direct(Pdag graph, String from, String to) {
		if (graph.isUndirected(from, to)) {
			graph.addDirected(from, to);
			KnownDirections.applyAllRules(graph);
		}
		return graph.isDirected(from, to);
	}

	/** Directs the connections as wanted, or the other way round where that closes a circle with an arc that was drawn. */
	private Pdag complete(Pdag graph, List<String[]> wanted, int next, int[] triesLeft) {
		if (triesLeft[0]-- <= 0 || closesCircle(graph)) {
			return null;
		}
		int at = next;
		while (at < wanted.size() && !graph.isUndirected(wanted.get(at)[0], wanted.get(at)[1])) {
			at++;
		}
		if (at == wanted.size()) {
			return graph;
		}
		String from = wanted.get(at)[0], to = wanted.get(at)[1];
		Pdag one = new Pdag(graph);
		direct(one, from, to);
		Pdag done = complete(one, wanted, at + 1, triesLeft);
		if (done == null) {
			Pdag other = new Pdag(graph);
			direct(other, to, from);
			done = complete(other, wanted, at + 1, triesLeft);
		}
		return done;
	}

	private boolean closesCircle(Pdag graph) {
		List<LearnedArc> arcs = new ArrayList<LearnedArc>();
		for (LearnedArc arc : turned(graph, now.arcs)) {
			if (!graph.isAdjacent(arc.getFrom(), arc.getTo()) || !graph.isUndirected(arc.getFrom(), arc.getTo())) {
				arcs.add(arc);
			}
		}
		return !arcs.isEmpty() && !circle(arcs, arcs.get(0).getFrom(), arcs.get(0).getTo()).isEmpty();
	}

	/** @return the arcs with the directions of the graph, where it has one */
	private List<LearnedArc> turned(Pdag graph, List<LearnedArc> arcs) {
		List<LearnedArc> turned = new ArrayList<LearnedArc>();
		for (LearnedArc arc : arcs) {
			boolean turns = graph.isAdjacent(arc.getFrom(), arc.getTo()) && graph.isDirected(arc.getTo(), arc.getFrom());
			turned.add(turns ? arc(arc.getTo(), arc.getFrom(), arc.isOpen()) : arc);
		}
		return turned;
	}

	/**
	 * Finds the variables that were left out as parents of the variable that an arc points to, although at least 25% of
	 * the resamples connected them to it. If two columns are nearly the same, the data can hardly tell which one belongs there.
	 *
	 * @param arc one of {@link #getArcs()}
	 * @return the arcs that compete with it, the most frequent first. An arc that the facts don't allow isn't there. Empty
	 *         without shares
	 * @throws IllegalArgumentException if the two variables have no arc
	 */
	public List<CompetingArc> getCompeting(LearnedArc arc) {
		LearnedArc current = find(now.arcs, arc.getFrom(), arc.getTo());
		if (current == null) {
			throw new IllegalArgumentException("There is no arc between " + arc.getFrom() + " and " + arc.getTo());
		}
		String to = current.getTo();
		List<CompetingArc> competing = new ArrayList<CompetingArc>();
		for (LeftOutPair pair : getLeftOut()) {
			String other = pair.getTo().equals(to) ? pair.getFrom() : pair.getFrom().equals(to) ? pair.getTo() : null;
			if (other == null || pair.getStrength() < COMPETES || !facts.isAllowed(other, to)) {
				continue;
			}
			competing.add(CompetingArc.of(other, to, pair.getStrength(), request.getData(), current.getFrom()));
		}
		return Collections.unmodifiableList(competing);
	}

	private LearnedArc arc(String from, String to, boolean open) {
		OptionalDouble strength = OptionalDouble.empty();
		if (hasShares) {
			strength = OptionalDouble.of(0); // drawn by the person, and no resample has it
			for (LeftOutPair pair : pairs) {
				if (pair.getFrom().equals(from) && pair.getTo().equals(to)
						|| pair.getFrom().equals(to) && pair.getTo().equals(from)) {
					strength = OptionalDouble.of(pair.getStrength());
				}
			}
		}
		return new LearnedArc(from, to, open, facts.isRequired(from, to), strength);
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
		return LearnedArc.find(arcs, one, other);
	}

	private static Optional<LearningProblem> problem(Kind kind, List<String> variables) {
		return Optional.of(new LearningProblem(kind, variables, null));
	}

	private void change(State next, String... step) {
		List<String[]> steps = new ArrayList<String[]>(now.steps);
		steps.add(step);
		next.steps = Collections.unmodifiableList(steps);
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
