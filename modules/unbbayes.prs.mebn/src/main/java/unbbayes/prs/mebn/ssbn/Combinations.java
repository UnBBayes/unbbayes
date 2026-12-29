package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.SetVariables;

/**
 * Which entities belong together for the parents of a node (#4192). With the condition {@code c = Team(f)}, a table that asks about a flight and a
 * crew, as in {@code any { f, c : Loaded(f) and Senior(c) }}, only counts each flight with its own crew. The structure step finds these combinations
 * to make the parents.
 */
public final class Combinations {

	/** for the variables of a set, the entities that belong together. All names are in lower case: the knowledge base can write one in another case than the model */
	private final Map<Set<String>, Set<Map<String, String>>> sets;
	private final Set<String> variables = new HashSet<String>();
	/** what belongs together for some of the variables of a set; null if no set has them all */
	private final Map<Set<String>, Set<Map<String, String>>> reduced = new HashMap<Set<String>, Set<Map<String, String>>>();

	/** @param sets for the variables of each set, the entities that belong together */
	Combinations(Map<Set<String>, Set<Map<String, String>>> sets) {
		this.sets = sets;
		sets.keySet().forEach(variables::addAll);
	}

	/**
	 * @param node a node after its parents were made
	 * @return the combinations that meet the conditions of its MFrag; null if its table can't depend on them, because no set of its script has two
	 *         variables, or if they aren't known
	 */
	public static Combinations of(SimpleSSBNNode node) {
		return node.getLinkCases() != null || node.getSearch() != null ? null : of(node, node.getMFragInstance());
	}

	static Combinations of(SimpleSSBNNode node, MFragInstance instance) {
		if (instance == null || instance.isUsingDefaultDistribution()) {
			return null;
		}
		ResidentNode resident = node.getResidentNode();
		Map<String, String> own = new HashMap<String, String>();
		for (int i = 0; i < node.getOvArray().length; i++) {
			own.put(lower(node.getOvArray()[i].getName()), lower(node.getEntityArray()[i].getInstanceName()));
		}
		Set<OrdinaryVariable> named = new LinkedHashSet<OrdinaryVariable>();
		for (ResidentNode parent : resident.getResidentNodeFatherList()) {
			named.addAll(parent.getOrdinaryVariableList());
		}
		for (InputNode parent : resident.getParentInputNodesList()) {
			if (parent.getResidentNodePointer() != null) {
				named.addAll(Arrays.asList(parent.getResidentNodePointer().getOrdinaryVariableArray()));
			}
		}
		named.removeIf(variable -> variable == null || own.containsKey(lower(variable.getName())));
		if (named.size() < 2 || SetVariables.most(resident.getTableFunction(), own.keySet()) < 2) {
			return null;
		}
		List<Map<OrdinaryVariable, String>> paths = new ArrayList<Map<OrdinaryVariable, String>>();
		for (Map<OrdinaryVariable, String> path : instance.getCombinations()) {
			boolean isOfNode = true;
			for (Map.Entry<OrdinaryVariable, String> each : path.entrySet()) {
				String mine = own.get(lower(each.getKey().getName()));
				isOfNode &= mine == null || mine.equals(lower(each.getValue()));
			}
			if (isOfNode) {
				paths.add(path);
				named.retainAll(path.keySet()); // a variable without an entity has no parent, and says nothing about the others
			}
		}
		if (paths.isEmpty() || named.size() < 2) {
			return null;
		}
		Set<String> names = new HashSet<String>();
		named.forEach(variable -> names.add(lower(variable.getName())));
		Set<Map<String, String>> rows = new HashSet<Map<String, String>>();
		for (Map<OrdinaryVariable, String> path : paths) {
			rows.add(entities(path, named));
		}
		return new Combinations(Collections.singletonMap(names, rows));
	}

	/** @return the entities of some variables, in lower case */
	static Map<String, String> entities(Map<OrdinaryVariable, String> values, Collection<OrdinaryVariable> variables) {
		Map<String, String> out = new HashMap<String, String>();
		variables.forEach(variable -> out.put(lower(variable.getName()), lower(values.get(variable))));
		return out;
	}

	static String lower(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	/** @return whether the variable is one of those that the combinations give an entity */
	public boolean has(String variable) {
		return variables.contains(lower(variable));
	}

	/**
	 * @param entities an entity for each of some variables; other variables than those of the combinations don't matter
	 * @return whether these entities belong together: some combination has all of them. One entity alone always fits: its parents are there, so it counts
	 */
	public boolean fit(Map<String, String> entities) {
		Map<String, String> asked = new HashMap<String, String>();
		for (Map.Entry<String, String> each : entities.entrySet()) {
			if (has(each.getKey())) {
				asked.put(lower(each.getKey()), lower(each.getValue()));
			}
		}
		if (asked.size() < 2) {
			return true; // the crew in a combination of a search can be a stand-in with the same values, so it says nothing about a crew alone
		}
		Set<String> names = new HashSet<String>(asked.keySet());
		if (!reduced.containsKey(names)) {
			reduced.put(names, reduce(names));
		}
		Set<Map<String, String>> known = reduced.get(names);
		return known == null || known.contains(asked);
	}

	private Set<Map<String, String>> reduce(Set<String> names) {
		if (sets.containsKey(names)) {
			return sets.get(names);
		}
		Set<Map<String, String>> out = null;
		for (Map.Entry<Set<String>, Set<Map<String, String>>> set : sets.entrySet()) {
			if (set.getKey().containsAll(names)) {
				out = out == null ? new HashSet<Map<String, String>>() : out;
				for (Map<String, String> row : set.getValue()) {
					Map<String, String> one = new HashMap<String, String>(row);
					one.keySet().retainAll(names);
					out.add(one);
				}
			}
		}
		return out;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Combinations && ((Combinations) other).sets.equals(sets);
	}

	@Override
	public int hashCode() {
		return sets.hashCode();
	}

	/** @return the same text for equal combinations, whatever their order */
	@Override
	public String toString() {
		List<String> out = new ArrayList<String>();
		for (Map.Entry<Set<String>, Set<Map<String, String>>> set : sets.entrySet()) {
			List<String> rows = new ArrayList<String>();
			set.getValue().forEach(row -> rows.add(new TreeMap<String, String>(row).toString()));
			Collections.sort(rows);
			out.add(new TreeSet<String>(set.getKey()) + "=" + rows);
		}
		Collections.sort(out);
		return out.toString();
	}
}
