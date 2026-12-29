package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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

	/** the variables, in lower case, in the order of each row */
	private final List<String> variables;
	/** the entities, in lower case: the knowledge base can write one in another case than the model */
	private final Set<List<String>> rows;
	/** the rows, reduced to some of the variables */
	private final Map<Set<String>, Set<Map<String, String>>> reduced = new HashMap<Set<String>, Set<Map<String, String>>>();

	private Combinations(List<String> variables, Set<List<String>> rows) {
		this.variables = Collections.unmodifiableList(variables);
		this.rows = Collections.unmodifiableSet(rows);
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
		Set<List<String>> rows = new LinkedHashSet<List<String>>();
		for (Map<OrdinaryVariable, String> path : paths) {
			List<String> row = new ArrayList<String>();
			for (OrdinaryVariable variable : named) {
				row.add(lower(path.get(variable)));
			}
			rows.add(row);
		}
		List<String> names = new ArrayList<String>();
		for (OrdinaryVariable variable : named) {
			names.add(lower(variable.getName()));
		}
		return new Combinations(names, rows);
	}

	private static String lower(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	/** @return whether the variable is one of those that the combinations give an entity */
	public boolean has(String variable) {
		return variables.contains(lower(variable));
	}

	/**
	 * @param entities an entity for each of some variables; other variables than those of the combinations don't matter
	 * @return whether these entities belong together: some combination has all of them
	 */
	public boolean fit(Map<String, String> entities) {
		Map<String, String> asked = new HashMap<String, String>();
		for (Map.Entry<String, String> each : entities.entrySet()) {
			if (has(each.getKey())) {
				asked.put(lower(each.getKey()), lower(each.getValue()));
			}
		}
		return reduced.computeIfAbsent(new HashSet<String>(asked.keySet()), this::reduce).contains(asked);
	}

	private Set<Map<String, String>> reduce(Set<String> names) {
		Set<Map<String, String>> out = new HashSet<Map<String, String>>();
		for (List<String> row : rows) {
			Map<String, String> one = new HashMap<String, String>();
			for (int i = 0; i < row.size(); i++) {
				if (names.contains(variables.get(i))) {
					one.put(variables.get(i), row.get(i));
				}
			}
			out.add(one);
		}
		return out;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Combinations && ((Combinations) other).variables.equals(variables) && ((Combinations) other).rows.equals(rows);
	}

	@Override
	public int hashCode() {
		return 31 * variables.hashCode() + rows.hashCode();
	}

	/** @return the same text for equal combinations, whatever their order */
	@Override
	public String toString() {
		List<String> out = new ArrayList<String>();
		for (List<String> row : rows) {
			out.add(row.toString());
		}
		Collections.sort(out);
		return variables + "=" + out;
	}
}
