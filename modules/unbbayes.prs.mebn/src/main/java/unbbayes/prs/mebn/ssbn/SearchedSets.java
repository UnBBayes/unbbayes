package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.compiler.lpd.SetVariables;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;

/**
 * What the sets of a script need if a search goes through unknown links (#4192). A helper node for each parent says whether it counts, but not who
 * belongs to whom: with an unknown {@code c = Team(f)}, <i>F1 counts</i> and <i>C1 counts</i> don't say that C1 is F1's crew. A set over both then needs
 * a helper for each flight, with the values of the flight and of its crew. The rule for when that says enough is in
 * docs/research/design/mebn-connected-variables.md.
 */
final class SearchedSets {

	/** The sets that ask about one searched variable and what it leads to, such as a flight and its crew. */
	static final class Family {
		/** the searched variable */
		final OrdinaryVariable searched;
		/** all variables of these sets, with the searched one */
		final Set<OrdinaryVariable> variables = new LinkedHashSet<OrdinaryVariable>();
		/** for each entity of the searched variable, in the order of the knowledge base */
		final Map<String, Member> members = new LinkedHashMap<String, Member>();

		Family(OrdinaryVariable searched) {
			this.searched = searched;
		}

		/** @return whether one helper has the parent's value: all its variables are in these sets */
		boolean has(Collection<OrdinaryVariable> parent, Collection<OrdinaryVariable> own) {
			return !own.containsAll(parent) && parent.stream().allMatch(each -> own.contains(each) || variables.contains(each));
		}
	}

	/** What one entity of the searched variable leads to. */
	static final class Member {
		final List<SearchedLinks.Found> found = new ArrayList<SearchedLinks.Found>();
		/** the values of the family's variables in each way, and the links that lead there */
		final Map<Map<String, String>, List<SearchedLinks.Way>> rows = new LinkedHashMap<Map<String, String>, List<SearchedLinks.Way>>();
		/** whether it counts whatever the links are */
		boolean isAlways;

		/** @return whether the links make no difference */
		boolean isSure() {
			return isAlways && rows.size() == 1;
		}
	}

	final List<Family> families = new ArrayList<Family>();
	/** the sets for which it is enough to know which parents count */
	final List<Set<OrdinaryVariable>> known = new ArrayList<Set<OrdinaryVariable>>();

	private final MFrag mfrag;
	private final Set<OrdinaryVariable> own = new LinkedHashSet<OrdinaryVariable>();
	/** the parents, each with the variables that name it */
	private final Map<ResidentNode, List<List<OrdinaryVariable>>> parents;
	private final List<SearchedLinks.Found> found;
	/** the parents that the script reads outside of the families' sets */
	private final Set<String> readAlone = new HashSet<String>();
	private boolean readsAll;

	private SearchedSets(ResidentNode node, List<OVInstance> arguments, Map<ResidentNode, List<List<OrdinaryVariable>>> parents, List<SearchedLinks.Found> found) {
		this.mfrag = node.getMFrag();
		this.parents = parents;
		this.found = found;
		arguments.forEach(each -> own.add(each.getOv()));
	}

	/**
	 * @param arguments the arguments of the node
	 * @param parents   the parents, each with the variables that name it, without the node itself at an earlier time
	 * @param before    the variables of the node itself at an earlier time; null if that isn't a parent
	 * @param found     what the search finds, with all variables of the parents
	 * @return what the sets need; null if the helpers can't say enough for one of them
	 */
	static SearchedSets of(ResidentNode node, List<OVInstance> arguments, Map<ResidentNode, List<List<OrdinaryVariable>>> parents, List<OrdinaryVariable> before,
			List<SearchedLinks.Found> found) {
		SearchedSets out = new SearchedSets(node, arguments, parents, found);
		return out.read(node, before, new HashSet<OrdinaryVariable>(SearchedLinks.searchedVariables(node.getMFrag(), arguments))) ? out : null;
	}

	private static String nameOf(ResidentNode parent) {
		return Combinations.lower(LpdRename.inTables(parent.getName()));
	}

	/** @return the variables that aren't the node's own arguments */
	private Set<OrdinaryVariable> others(Collection<OrdinaryVariable> variables) {
		Set<OrdinaryVariable> out = new LinkedHashSet<OrdinaryVariable>(variables);
		out.removeAll(own);
		return out;
	}

	private boolean read(ResidentNode node, List<OrdinaryVariable> before, Set<OrdinaryVariable> searched) {
		Map<String, OrdinaryVariable> named = new HashMap<String, OrdinaryVariable>();
		Set<String> names = new HashSet<String>(), ownNames = new HashSet<String>();
		own.forEach(each -> ownNames.add(Combinations.lower(each.getName())));
		parents.forEach((parent, all) -> {
			names.add(nameOf(parent));
			all.forEach(variables -> others(variables).forEach(each -> named.put(Combinations.lower(each.getName()), each)));
		});
		names.add(nameOf(node));
		SetVariables script = SetVariables.of(node.getTableFunction(), ownNames, names);
		readsAll = script.isCountingParents();
		script.getOutside().forEach(each -> readAlone.add(each.parent));
		Map<Set<OrdinaryVariable>, OrdinaryVariable> together = new LinkedHashMap<Set<OrdinaryVariable>, OrdinaryVariable>();
		Map<Set<OrdinaryVariable>, List<SetVariables.Outermost>> written = new HashMap<Set<OrdinaryVariable>, List<SetVariables.Outermost>>();
		for (SetVariables.Outermost set : script.getSets()) {
			Set<OrdinaryVariable> variables = variables(set, named);
			OrdinaryVariable leads = null;
			if (variables.size() > 1 && isKnown(variables)) {
				known.add(variables);
			} else if (variables.size() > 1) {
				leads = leads(set, variables, named, searched, node, before);
				if (leads != null) {
					together.put(variables, leads);
					written.computeIfAbsent(variables, key -> new ArrayList<SetVariables.Outermost>()).add(set);
				} else {
					ResidentNode shows = showing(variables, node);
					if (shows == null) {
						return false;
					}
					known.add(variables);
					readAlone.add(nameOf(shows));
				}
			}
			if (leads == null) {
				readAlone(set);
			}
		}
		boolean more = true;
		while (more) { // a parent with all variables of a set, whose helpers are needed anyway: they are enough, and both kinds would make the table larger
			more = false;
			for (Set<OrdinaryVariable> variables : new ArrayList<Set<OrdinaryVariable>>(together.keySet())) {
				ResidentNode shows = showing(variables, node);
				if (shows != null && (readsAll || readAlone.contains(nameOf(shows)))) {
					together.remove(variables);
					known.add(variables);
					readAlone.add(nameOf(shows));
					written.get(variables).forEach(this::readAlone);
					more = true;
				}
			}
		}
		for (Map.Entry<Set<OrdinaryVariable>, OrdinaryVariable> set : together.entrySet()) {
			Family family = families.stream().filter(each -> each.searched == set.getValue()).findFirst().orElse(null);
			if (family == null) {
				family = new Family(set.getValue());
				families.add(family);
			}
			family.variables.addAll(set.getKey());
			// the helpers give each flight some crew with the right values. Another set over the same two variables would need the real one
			List<Set<OrdinaryVariable>> others = new ArrayList<Set<OrdinaryVariable>>(known);
			together.forEach((variables, leads) -> {
				if (leads != set.getValue()) {
					others.add(variables);
				}
			});
			for (Set<OrdinaryVariable> other : others) {
				Set<OrdinaryVariable> both = new HashSet<OrdinaryVariable>(other);
				both.retainAll(set.getKey());
				if (both.size() > 1 && !both.contains(set.getValue())) {
					return false;
				}
			}
		}
		List<List<OrdinaryVariable>> itself = parents.getOrDefault(node, new ArrayList<List<OrdinaryVariable>>());
		return families.stream().allMatch(family -> itself.stream().noneMatch(each -> family.has(each, own)) && findMembers(family));
	}

	private void readAlone(SetVariables.Outermost set) {
		set.reads.forEach(each -> readAlone.add(each.parent));
		readsAll |= set.isFindingEntities;
	}

	/** @return the variables of the MFrag that the set asks about */
	private Set<OrdinaryVariable> variables(SetVariables.Outermost set, Map<String, OrdinaryVariable> named) {
		Set<OrdinaryVariable> out = new LinkedHashSet<OrdinaryVariable>();
		set.all.stream().filter(named::containsKey).forEach(each -> out.add(named.get(each)));
		if (out.size() > 1 && set.reads.stream().anyMatch(each -> each.arguments == null)) { // the old language asks the parents that it reads, and nothing else
			out.clear();
			set.reads.forEach(each -> namesOf(each.parent).forEach(variables -> out.addAll(others(variables))));
		}
		return out;
	}

	/** @return how the MFrag names the parent */
	private List<List<OrdinaryVariable>> namesOf(String parent) {
		List<List<OrdinaryVariable>> out = new ArrayList<List<OrdinaryVariable>>();
		parents.forEach((each, names) -> {
			if (nameOf(each).equals(parent)) {
				out.addAll(names);
			}
		});
		return out;
	}

	/** @return whether a parent has the variable, and no other ones than those of the set and the node's own */
	private boolean isShown(OrdinaryVariable variable, Set<OrdinaryVariable> set) {
		return parents.values().stream().anyMatch(names -> names.stream().anyMatch(each -> each.contains(variable) && set.containsAll(others(each))));
	}

	/** @return a parent with all variables of the set. If it counts for some entities, then these belong together; null if there is no such parent */
	private ResidentNode showing(Set<OrdinaryVariable> set, ResidentNode node) {
		return parents.entrySet().stream().filter(each -> each.getKey() != node && each.getValue().stream().anyMatch(names -> others(names).equals(set)))
				.map(Map.Entry::getKey).findFirst().orElse(null);
	}

	/**
	 * Whether no unknown link says who belongs to whom. That is so if each unknown condition is about a single variable of the set: then it holds for
	 * exactly the entities that count. Conditions that have nothing to do with the set don't matter.
	 */
	private boolean isKnown(Set<OrdinaryVariable> set) {
		Set<ResidentNode> unknown = new HashSet<ResidentNode>();
		for (SearchedLinks.Found each : found) {
			if (!each.isSure(set)) {
				each.ways.forEach(way -> way.links.keySet().forEach(link -> unknown.add(link.node)));
			}
		}
		List<Set<OrdinaryVariable>> all = new ArrayList<Set<OrdinaryVariable>>(), open = new ArrayList<Set<OrdinaryVariable>>();
		for (ContextNode condition : mfrag.getContextNodeList()) {
			if (condition.getFormulaTree() != null) {
				Set<OrdinaryVariable> variables = new LinkedHashSet<OrdinaryVariable>();
				SearchedLinks.variables(condition.getFormulaTree(), variables);
				all.add(others(variables));
				if (reads(condition.getFormulaTree(), unknown)) {
					open.add(others(variables));
				}
			}
		}
		Set<OrdinaryVariable> connected = new HashSet<OrdinaryVariable>(set);
		boolean more = true;
		while (more) {
			more = false;
			for (Set<OrdinaryVariable> each : all) {
				more |= each.stream().anyMatch(connected::contains) && connected.addAll(each);
			}
		}
		return open.stream().filter(each -> each.stream().anyMatch(connected::contains))
				.allMatch(each -> each.size() == 1 && set.containsAll(each) && isShown(each.iterator().next(), set));
	}

	private static boolean reads(NodeFormulaTree part, Set<ResidentNode> nodes) {
		return part.getNodeVariable() instanceof ResidentNodePointer && nodes.contains(((ResidentNodePointer) part.getNodeVariable()).getResidentNode())
				|| part.getChildren().stream().anyMatch(child -> reads(child, nodes));
	}

	/** @return the searched variable whose helpers say enough for the set; null if none do */
	private OrdinaryVariable leads(SetVariables.Outermost set, Set<OrdinaryVariable> variables, Map<String, OrdinaryVariable> named, Set<OrdinaryVariable> searched,
			ResidentNode node, List<OrdinaryVariable> before) {
		Set<OrdinaryVariable> leading = new HashSet<OrdinaryVariable>(variables);
		leading.retainAll(searched);
		if (leading.size() != 1) {
			return null;
		}
		OrdinaryVariable leads = leading.iterator().next();
		if (!set.first.contains(Combinations.lower(leads.getName()))) {
			return null; // a set over the crews asks which flights share one
		}
		for (OrdinaryVariable each : variables) {
			String name = Combinations.lower(each.getName());
			if (!set.all.contains(name) || !isShown(each, variables) || each != leads && set.compared.contains(name)) {
				return null; // the helpers don't have the names of the crews
			}
		}
		if (set.typed.stream().anyMatch(each -> !named.containsKey(each))) {
			return null; // such a variable goes through all entities
		}
		for (SetVariables.Read read : set.reads) {
			List<List<OrdinaryVariable>> names = namesOf(read.parent);
			if (before != null && nameOf(node).equals(read.parent)) {
				names.add(before);
			}
			names.removeIf(each -> read.arguments != null && !isWritten(each, read.arguments));
			if (names.isEmpty() || !names.stream().allMatch(each -> each == before || variables.containsAll(others(each)))) {
				return null;
			}
		}
		return leads;
	}

	private static boolean isWritten(List<OrdinaryVariable> variables, List<String> names) {
		List<String> out = new ArrayList<String>();
		variables.forEach(each -> out.add(Combinations.lower(each.getName())));
		return out.equals(names);
	}

	/** @return false if an entity can lead to two crews at once */
	private boolean findMembers(Family family) {
		for (SearchedLinks.Found each : found) {
			Member member = family.members.computeIfAbsent(Combinations.lower(each.ways.get(0).values.get(family.searched)), key -> new Member());
			member.found.add(each);
			member.isAlways |= each.ways.size() == each.combinations;
			for (SearchedLinks.Way way : each.ways) {
				member.rows.computeIfAbsent(Combinations.entities(way.values, family.variables), key -> new ArrayList<SearchedLinks.Way>()).add(way);
			}
		}
		for (Member member : family.members.values()) {
			if (member.found.size() == 1 || member.rows.size() == 1) {
				continue; // the ways of one search exclude each other
			}
			List<Map.Entry<Map<String, String>, List<SearchedLinks.Way>>> rows = new ArrayList<Map.Entry<Map<String, String>, List<SearchedLinks.Way>>>(member.rows.entrySet());
			long pairs = 0;
			for (int i = 0; i < rows.size(); i++) {
				for (int j = 0; j < i; j++) {
					pairs += (long) rows.get(i).getValue().size() * rows.get(j).getValue().size();
					if (pairs > MAX_PAIRS) {
						return false;
					}
					for (SearchedLinks.Way a : rows.get(i).getValue()) {
						if (rows.get(j).getValue().stream().anyMatch(b -> isPossible(a.links, b.links))) {
							return false;
						}
					}
				}
			}
		}
		return true;
	}

	/** The most pairs of ways that are compared for one entity. */
	private static final long MAX_PAIRS = 1000000;

	/** @return whether the links can be both at once */
	private static boolean isPossible(Map<LinkCases.Link, Entity> a, Map<LinkCases.Link, Entity> b) {
		return a.entrySet().stream().allMatch(each -> !b.containsKey(each.getKey()) || b.get(each.getKey()).getName().equalsIgnoreCase(each.getValue().getName()));
	}

	/** @return whether the parent needs a helper of its own, that says whether it counts */
	boolean isCounted(ResidentNode parent, List<OrdinaryVariable> variables) {
		if (families.isEmpty()) {
			return true;
		}
		if (own.containsAll(variables)) {
			return false; // it counts if something was found, and the families' helpers say that
		}
		boolean isInFamily = false;
		for (Family family : families) {
			if (family.has(variables, own)) {
				if (others(variables).equals(java.util.Collections.singleton(family.searched))) {
					return false; // F1 counts if its helper says so
				}
				isInFamily = true;
			}
		}
		return !isInFamily || readsAll || readAlone.contains(nameOf(parent)) || known.stream().anyMatch(set -> set.containsAll(others(variables)));
	}

	/** @return the parents whose variables are all in the set, or are the node's own; without those that have only its own */
	Map<ResidentNode, List<List<OrdinaryVariable>>> parentsOf(Set<OrdinaryVariable> set) {
		Map<ResidentNode, List<List<OrdinaryVariable>>> out = new LinkedHashMap<ResidentNode, List<List<OrdinaryVariable>>>();
		parents.forEach((parent, names) -> names.forEach(variables -> {
			if (!own.containsAll(variables) && set.containsAll(others(variables))) {
				out.computeIfAbsent(parent, key -> new ArrayList<List<OrdinaryVariable>>()).add(variables);
			}
		}));
		return out;
	}
}
