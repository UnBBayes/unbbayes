package unbbayes.learning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Background knowledge for structure learning (issue #737): arcs the learned network must have,
 * arcs it must not have, and an optional order of the variables. This is how knowledge from an
 * expert or a language model enters a search that would otherwise use the data alone.
 * <p>
 * Variables are named, so the same constraints work for any list of variables with those names.
 * <ul>
 * <li>A <b>required</b> arc {@code from -> to} is in the result whatever the data say. Required arcs
 * do not count against a variable's parent limit.</li>
 * <li>A <b>forbidden</b> arc {@code from -> to} is never added; the opposite arc {@code to -> from}
 * stays allowed unless it is forbidden too (use {@link #forbidEither(String, String)}).</li>
 * <li>An <b>order</b> (a list of names, possibly of only some variables) forbids every arc from a
 * variable to one that comes before it in the order. In hill climbing, variables not in the order
 * are not constrained by it (K2 differs; see below). A partial order, such as "background causes first, symptoms last", is given as
 * tiers with {@link #addTier(Collection)}: no arc may go from a later tier to an earlier one.</li>
 * </ul>
 * {@link HillClimbing} applies all three. {@link K2} applies required and forbidden arcs and uses the
 * order for its own variable order (see {@link #orderVariables(List)}). K2 needs a total order, so
 * it puts the variables outside the order after all the ordered ones: with K2 (not with hill
 * climbing) such a variable can never be a parent of an ordered one, and a required arc from it to
 * an ordered variable is rejected. Put every variable in a tier to avoid this. Other algorithms reject
 * constraints (see {@link TextModeLearningToolkit#setStructureConstraints(StructureConstraints)}).
 * <p>
 * Example:
 *
 * <pre>
 * StructureConstraints knowledge = new StructureConstraints()
 *         .require("Smoker", "Cancer")
 *         .forbid("Dyspnea", "Cancer")
 *         .addTier(Arrays.asList("VisitAsia", "Smoker"));
 * </pre>
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 */
@PublicApi
public class StructureConstraints {

	/** Arcs that must be in the result: child name to its required parent names. */
	private final Map<String, Set<String>> required = new HashMap<String, Set<String>>();

	/** Arcs that must not be in the result: child name to its forbidden parent names. */
	private final Map<String, Set<String>> forbidden = new HashMap<String, Set<String>>();

	/** What comes before what: a variable to those that come before it. Each pair is also in {@link #forbidden}. */
	private final Map<String, Set<String>> before = new HashMap<String, Set<String>>();

	/** Tier of each variable in the order; a lower tier comes first. */
	private final Map<String, Integer> tier = new HashMap<String, Integer>();

	/** The tiers in order, to report them and to order K2's variables. */
	private final List<List<String>> tiers = new ArrayList<List<String>>();

	/**
	 * Requires the arc {@code from -> to}.
	 *
	 * @return this object, to chain calls.
	 */
	public StructureConstraints require(String from, String to) {
		checkPair(from, to);
		add(required, from, to);
		return this;
	}

	/**
	 * Forbids the arc {@code from -> to}; {@code to -> from} stays allowed.
	 *
	 * @return this object, to chain calls.
	 */
	public StructureConstraints forbid(String from, String to) {
		checkPair(from, to);
		add(forbidden, from, to);
		return this;
	}

	/**
	 * Forbids an arc in either direction between two variables: they are not adjacent.
	 *
	 * @return this object, to chain calls.
	 */
	public StructureConstraints forbidEither(String a, String b) {
		return forbid(a, b).forbid(b, a);
	}

	/**
	 * Says that a variable comes before another one, for example in time. It forbids the arc {@code later -> first}, as
	 * {@link #forbid} does. The arc {@code first -> later} stays possible, and nothing is said about other variables.
	 * Unlike a forbidden arc, it counts in {@link #getCircle()} (issue #3132).
	 *
	 * @return this object, to chain calls.
	 */
	public StructureConstraints comesBefore(String first, String later) {
		forbid(later, first);
		add(before, first, later);
		return this;
	}

	/** @return whether {@link #comesBefore} was called with these two variables (issue #3132). */
	public boolean isBefore(String first, String later) {
		Set<String> earlier = before.get(later);
		return earlier != null && earlier.contains(first);
	}

	/**
	 * Sets a total order on the given variables: no arc may go from a variable to one listed
	 * before it. It replaces any order or tiers given before.
	 *
	 * @param names the variables, first to last; each name once.
	 * @return this object, to chain calls.
	 */
	public StructureConstraints setOrder(List<String> names) {
		tier.clear();
		tiers.clear();
		for (String name : names) {
			addTier(Collections.singletonList(name));
		}
		return this;
	}

	/**
	 * Appends a tier to the order: its variables come after those of every earlier tier, and arcs
	 * between variables of the same tier are free.
	 *
	 * @param names the variables of the tier; none may be in an earlier tier.
	 * @return this object, to chain calls.
	 */
	public StructureConstraints addTier(Collection<String> names) {
		List<String> list = new ArrayList<String>(new LinkedHashSet<String>(names));
		for (String name : list) {
			if (name == null) {
				throw new IllegalArgumentException("A tier has a null variable name");
			}
			if (tier.containsKey(name)) {
				throw new IllegalArgumentException(name + " is already in tier " + (tier.get(name) + 1));
			}
		}
		for (String name : list) {
			tier.put(name, tiers.size());
		}
		tiers.add(Collections.unmodifiableList(list));
		return this;
	}

	/** @return the tiers of the order, first to last (empty when there is no order). */
	public List<List<String>> getTiers() {
		return Collections.unmodifiableList(tiers);
	}

	/** @return whether the arc {@code from -> to} is required. */
	public boolean isRequired(String from, String to) {
		Set<String> parents = required.get(to);
		return parents != null && parents.contains(from);
	}

	/**
	 * @return whether the arc {@code from -> to} may be in the result: it is neither forbidden nor
	 *         against the order. A required arc is always allowed (see {@link #check(Collection)}).
	 */
	public boolean isAllowed(String from, String to) {
		if (from.equals(to)) {
			return false;
		}
		Set<String> parents = forbidden.get(to);
		if (parents != null && parents.contains(from)) {
			return false;
		}
		Integer fromTier = tier.get(from);
		Integer toTier = tier.get(to);
		return fromTier == null || toTier == null || fromTier <= toTier;
	}

	/** @return the names of the required parents of {@code child} (empty if none). */
	public Set<String> getRequiredParents(String child) {
		Set<String> parents = required.get(child);
		return parents == null ? Collections.<String>emptySet() : Collections.unmodifiableSet(parents);
	}

	/** @return every required arc as {from, to} pairs. */
	public List<String[]> getRequiredArcs() {
		return arcs(required);
	}

	/** @return every forbidden arc as {from, to} pairs. */
	public List<String[]> getForbiddenArcs() {
		return arcs(forbidden);
	}

	/** @return a copy; a change to one of the two doesn't change the other (issue #3130). */
	public StructureConstraints copy() {
		StructureConstraints copy = new StructureConstraints();
		for (Map.Entry<String, Set<String>> arcs : required.entrySet()) {
			copy.required.put(arcs.getKey(), new LinkedHashSet<String>(arcs.getValue()));
		}
		for (Map.Entry<String, Set<String>> arcs : forbidden.entrySet()) {
			copy.forbidden.put(arcs.getKey(), new LinkedHashSet<String>(arcs.getValue()));
		}
		for (Map.Entry<String, Set<String>> pairs : before.entrySet()) {
			copy.before.put(pairs.getKey(), new LinkedHashSet<String>(pairs.getValue()));
		}
		copy.tier.putAll(tier);
		copy.tiers.addAll(tiers);
		return copy;
	}

	/**
	 * @return the variables of a circle that the required arcs make, each one pointing to the next and the last to the
	 *         first; empty if they make none (issue #3130).
	 */
	public List<String> getRequiredCircle() {
		List<String> circle = cycle(required);
		Collections.reverse(circle); // the walk goes from a child to its parents
		return circle;
	}

	/**
	 * Looks for a circle of required arcs and of pairs from {@link #comesBefore}. If a must point to b, b to c, and c comes
	 * before a, no network breaks a single one of the three, but they can't all be true. Forbidden arcs and
	 * the order have no part in it.
	 *
	 * @return the variables of a circle, each one before the next and the last before the first; empty if there is none
	 *         (issue #3132).
	 */
	public List<String> getCircle() {
		Map<String, Set<String>> earlier = new HashMap<String, Set<String>>();
		for (Map<String, Set<String>> pairs : Arrays.asList(required, before)) {
			for (Map.Entry<String, Set<String>> pair : pairs.entrySet()) {
				for (String first : pair.getValue()) {
					add(earlier, first, pair.getKey());
				}
			}
		}
		List<String> circle = cycle(earlier);
		Collections.reverse(circle);
		return circle;
	}

	/** @return whether there are no constraints at all. */
	public boolean isEmpty() {
		return required.isEmpty() && forbidden.isEmpty() && tiers.isEmpty();
	}

	/**
	 * Checks the constraints against the variables they will be used with: every name exists, no
	 * required arc is also forbidden or against the order, and the required arcs have no cycle.
	 *
	 * @param variableNames the names of the variables to learn.
	 * @throws IllegalArgumentException with every problem found, one per line.
	 */
	public void check(Collection<String> variableNames) {
		Set<String> names = new HashSet<String>(variableNames);
		List<String> problems = new ArrayList<String>();
		Set<String> mentioned = new LinkedHashSet<String>(tier.keySet());
		for (String[] arc : getRequiredArcs()) {
			mentioned.add(arc[0]);
			mentioned.add(arc[1]);
			if (!isAllowed(arc[0], arc[1])) {
				problems.add("The arc " + arc[0] + " -> " + arc[1]
						+ " is required but also forbidden, directly or by the order");
			}
		}
		for (String[] arc : getForbiddenArcs()) {
			mentioned.add(arc[0]);
			mentioned.add(arc[1]);
		}
		for (String name : mentioned) {
			if (!names.contains(name)) {
				problems.add("No variable is named " + name);
			}
		}
		String cycle = findRequiredCycle();
		if (cycle != null) {
			problems.add("The required arcs make a cycle: " + cycle);
		}
		if (!problems.isEmpty()) {
			StringBuilder message = new StringBuilder("Invalid structure constraints:");
			for (String problem : problems) {
				message.append('\n').append(problem);
			}
			throw new IllegalArgumentException(message.toString());
		}
	}

	/**
	 * Orders variables for {@link K2}: the variables of the order's tiers first, tier by tier, each
	 * tier in the order of {@code variables}, then the variables outside the order in their own
	 * order. With no order, the list is returned as it is. K2 then never makes a variable outside
	 * the order a parent of one inside it.
	 *
	 * @param variables the variables, as given to the search.
	 * @param <T> the variable type.
	 * @return a new list with the same variables.
	 */
	public <T extends unbbayes.prs.INode> List<T> orderVariables(List<T> variables) {
		List<T> ordered = new ArrayList<T>(variables.size());
		for (int t = 0; t < tiers.size(); t++) {
			for (T variable : variables) {
				Integer variableTier = tier.get(variable.getName());
				if (variableTier != null && variableTier == t) {
					ordered.add(variable);
				}
			}
		}
		for (T variable : variables) {
			if (!tier.containsKey(variable.getName())) {
				ordered.add(variable);
			}
		}
		return ordered;
	}

	@Override
	public String toString() {
		StringBuilder text = new StringBuilder("required ");
		appendArcs(text, getRequiredArcs());
		text.append(", forbidden ");
		appendArcs(text, getForbiddenArcs());
		text.append(", tiers ").append(tiers);
		return text.toString();
	}

	private static void appendArcs(StringBuilder text, List<String[]> arcs) {
		text.append('[');
		for (int i = 0; i < arcs.size(); i++) {
			if (i > 0) {
				text.append(", ");
			}
			text.append(arcs.get(i)[0]).append(" -> ").append(arcs.get(i)[1]);
		}
		text.append(']');
	}

	private static void checkPair(String from, String to) {
		if (from == null || to == null) {
			throw new IllegalArgumentException("An arc needs two variable names");
		}
		if (from.equals(to)) {
			throw new IllegalArgumentException("An arc from " + from + " to itself is not allowed");
		}
	}

	private static void add(Map<String, Set<String>> arcs, String from, String to) {
		Set<String> parents = arcs.get(to);
		if (parents == null) {
			parents = new LinkedHashSet<String>();
			arcs.put(to, parents);
		}
		parents.add(from);
	}

	private static List<String[]> arcs(Map<String, Set<String>> arcs) {
		List<String[]> list = new ArrayList<String[]>();
		List<String> children = new ArrayList<String>(arcs.keySet());
		Collections.sort(children);
		for (String child : children) {
			for (String parent : arcs.get(child)) {
				list.add(new String[] { parent, child });
			}
		}
		return list;
	}

	/** @return a cycle of required arcs as text, or null if there is none. */
	private String findRequiredCycle() {
		List<String> path = cycle(required);
		if (path.isEmpty()) {
			return null;
		}
		StringBuilder cycle = new StringBuilder();
		for (String name : path) {
			cycle.append(name).append(" <- ");
		}
		return cycle.append(path.get(0)).toString();
	}

	/** @return a cycle of these arcs, each variable before its parent; empty if there is none. */
	private static List<String> cycle(Map<String, Set<String>> parents) {
		Map<String, Integer> state = new HashMap<String, Integer>(); // 1 on the path, 2 done
		for (String start : parents.keySet()) {
			List<String> path = new ArrayList<String>();
			if (visit(start, parents, state, path)) {
				return path;
			}
		}
		return new ArrayList<String>();
	}

	/** Depth-first walk up the parents; true when it meets a variable on the path. */
	private static boolean visit(String name, Map<String, Set<String>> parents, Map<String, Integer> state, List<String> path) {
		Integer mark = state.get(name);
		if (mark != null) {
			if (mark == 1) {
				// keep only the cycle itself
				path.subList(0, path.indexOf(name)).clear();
				return true;
			}
			return false;
		}
		state.put(name, 1);
		path.add(name);
		Set<String> ofThis = parents.get(name);
		for (String parent : ofThis == null ? Collections.<String>emptySet() : ofThis) {
			if (visit(parent, parents, state, path)) {
				return true;
			}
		}
		path.remove(path.size() - 1);
		state.put(name, 2);
		return false;
	}
}
