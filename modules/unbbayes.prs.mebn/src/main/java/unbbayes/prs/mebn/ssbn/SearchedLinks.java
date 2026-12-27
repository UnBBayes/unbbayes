package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * What a condition finds when it has to search, as in {@code a = Goal(f)} for a node about {@code a} (#4183). Each entity that a searched variable can be
 * is tried. With F1 in place of {@code f}, {@code Goal(F1)} is a link like any other, and {@link LinkCases} says what it can be.
 */
final class SearchedLinks {

	/** One entity for each searched variable, such as F1 for {@code f}. */
	static final class Found {
		final Map<OrdinaryVariable, String> searched;
		/** the combinations of unknown links in which all conditions hold; a single one without links if they hold for sure */
		final List<Way> ways = new ArrayList<Way>();
		/** how many combinations there are, with those that a known value rules out counted once; if all are ways, the links make no difference here */
		int combinations;

		Found(Map<OrdinaryVariable, String> searched) {
			this.searched = searched;
		}

		/** @return whether the conditions hold whatever the unknown links are, and lead to the same entities for all variables */
		boolean isSure() {
			return isSure(ways.get(0).values.keySet());
		}

		/** The same for some variables: F1 can go to A1 for sure, though nobody knows its pilot. */
		boolean isSure(Collection<OrdinaryVariable> variables) {
			return ways.size() == combinations && ways.stream().allMatch(way -> variables.stream().allMatch(
					each -> String.valueOf(way.values.get(each)).equalsIgnoreCase(String.valueOf(ways.get(0).values.get(each)))));
		}

		@Override
		public String toString() {
			return searched.values() + " " + (isSure() ? "sure" : ways.toString());
		}
	}

	/** One combination of entities for the unknown links. */
	static final class Way {
		final Map<LinkCases.Link, Entity> links;
		/** all variables that the conditions give an entity, also those that are equal to a link */
		final Map<OrdinaryVariable, String> values;

		Way(Map<LinkCases.Link, Entity> links, Map<OrdinaryVariable, String> values) {
			this.links = links;
			this.values = values;
		}

		@Override
		public String toString() {
			return links.toString();
		}
	}

	/** Thrown before the knowledge base is asked, if there would be too many questions. */
	static final class TooManyException extends RuntimeException {
		private static final long serialVersionUID = 1L;
	}

	/** Told about a condition that nobody observed, if everything else holds. It counts as false then. */
	interface Unobserved {
		/** @param links the unknown links in this combination; none if the condition is missing whatever they are */
		void condition(ContextNode condition, List<OVInstance> arguments, Map<LinkCases.Link, Entity> links);
	}

	private SearchedLinks() {
		super();
	}

	/**
	 * @param known    the arguments of the node
	 * @param entities the entities of a type, by its name
	 * @param most     how many combinations may be asked for
	 * @return the entities for which the conditions can hold, in the order of the knowledge base; those that fit in no combination aren't there
	 * @throws TooManyException           if there are more combinations
	 * @throws LinkCases.TooManyException if there are more for a single entity
	 */
	static List<Found> of(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb, Function<String, List<String>> entities, long most, BooleanSupplier cancelled,
			Unobserved unobserved) {
		List<OrdinaryVariable> searched = searchedVariables(mfrag, known);
		long all = 1;
		for (OrdinaryVariable variable : searched) {
			all *= entities.apply(variable.getValueType().getName()).size();
			if (all > most) {
				throw new TooManyException();
			}
		}
		List<Found> out = new ArrayList<Found>();
		long asked = 0;
		for (Map<OrdinaryVariable, String> each : combinations(searched, entities)) {
			if (cancelled != null && cancelled.getAsBoolean()) {
				throw new unbbayes.prs.mebn.ssbn.exception.QueryCancelledException();
			}
			List<OVInstance> now = new ArrayList<OVInstance>(known);
			for (Map.Entry<OrdinaryVariable, String> one : each.entrySet()) {
				now.add(instance(one.getKey(), one.getValue()));
			}
			LinkCases possible = LinkCases.possible(mfrag, now, kb, BuilderStructureImpl.MAX_LINK_CASES);
			List<LinkCases.Case> cases = possible.cases;
			asked += cases.size();
			if (asked > most) {
				throw new TooManyException();
			}
			Found found = new Found(each);
			found.combinations = cases.size() + (possible.skipped ? 1 : 0);
			for (LinkCases.Case one : cases) {
				Map<OrdinaryVariable, String> values = one.contradiction ? null : values(mfrag, one, now, each.keySet(), kb, unobserved);
				if (values != null) {
					found.ways.add(new Way(one.links, values));
				}
			}
			if (!found.ways.isEmpty()) {
				out.add(found);
			}
		}
		return out;
	}

	/**
	 * A condition that finds an entity is a search, as {@code IsMemberOf(person, a)} for {@code person}: who isn't known to be a member isn't found.
	 * One that only tests what others found must be known. One about the node's own arguments counts as false, as always in MEBN: the default holds.
	 * @return the values of all variables if the conditions hold, else null
	 */
	private static Map<OrdinaryVariable, String> values(MFrag mfrag, LinkCases.Case one, List<OVInstance> known, Set<OrdinaryVariable> searched, KnowledgeBase kb,
			Unobserved unobserved) {
		Map<OrdinaryVariable, String> values = new LinkedHashMap<OrdinaryVariable, String>();
		for (OVInstance each : known) {
			values.put(each.getOv(), each.getEntity().getInstanceName());
		}
		values.putAll(one.variables);
		values.putAll(one.known);
		Set<OrdinaryVariable> own = new HashSet<OrdinaryVariable>(); // what the node itself is about
		known.forEach(each -> own.add(each.getOv()));
		own.removeAll(searched);
		Set<OrdinaryVariable> toFind = new HashSet<OrdinaryVariable>(searched);
		one.links.keySet().forEach(link -> toFind.removeAll(Arrays.asList(link.variables))); // the link found them
		List<ContextNode> left = new ArrayList<ContextNode>();
		for (ContextNode condition : one.conditions) {
			if (condition.getFormulaTree() != null) {
				left.add(condition);
			}
		}
		ContextNode missing = null;
		List<OVInstance> missingArguments = null;
		while (!left.isEmpty()) {
			ContextNode condition = null;
			Set<OrdinaryVariable> used = null;
			int fewest = Integer.MAX_VALUE;
			for (ContextNode each : left) { // first those that have the least to find
				Set<OrdinaryVariable> variables = new LinkedHashSet<OrdinaryVariable>();
				variables(each.getFormulaTree(), variables);
				int open = (int) variables.stream().filter(toFind::contains).count();
				if (open < fewest) {
					fewest = open;
					condition = each;
					used = variables;
				}
			}
			left.remove(condition);
			toFind.removeAll(used);
			List<OVInstance> arguments = new ArrayList<OVInstance>();
			for (OrdinaryVariable each : used) {
				if (!values.containsKey(each)) {
					return null;
				}
				arguments.add(instance(each, values.get(each)));
			}
			Boolean holds;
			try {
				holds = kb.evaluateContextNodeFormula(condition, arguments);
			} catch (RuntimeException e) {
				for (ContextNode original : mfrag.getContextNodeList()) { // so that the message has what the author wrote, not a possible value
					if (original != condition && original.getName().equals(condition.getName())) {
						kb.evaluateContextNodeFormula(original, arguments);
					}
				}
				throw e;
			}
			if (Boolean.FALSE.equals(holds) || holds == null && (fewest > 0 || own.containsAll(used))) {
				return null;
			}
			if (holds == null && missing == null) {
				missing = condition;
				missingArguments = arguments;
			}
		}
		if (missing != null) {
			if (unobserved != null) {
				unobserved.condition(missing, missingArguments, one.links);
			}
			return null;
		}
		return values;
	}

	/**
	 * The variables that nothing known leads to. If {@code c = City(f)}, only {@code f} is searched, because {@code c} follows from it.
	 */
	static List<OrdinaryVariable> searchedVariables(MFrag mfrag, List<OVInstance> known) {
		Set<OrdinaryVariable> reached = new HashSet<OrdinaryVariable>();
		for (OVInstance each : known) {
			reached.add(each.getOv());
		}
		Map<OrdinaryVariable, List<Set<OrdinaryVariable>>> follows = new HashMap<OrdinaryVariable, List<Set<OrdinaryVariable>>>();
		Set<OrdinaryVariable> all = new LinkedHashSet<OrdinaryVariable>();
		for (ContextNode condition : mfrag.getContextNodeList()) {
			NodeFormulaTree formula = condition.getFormulaTree();
			if (formula == null) {
				continue;
			}
			variables(formula, all);
			if (formula.getSubTypeNode() != EnumSubType.EQUALTO || formula.getChildren().size() != 2) {
				continue;
			}
			for (int side = 0; side < 2; side++) {
				NodeFormulaTree variable = formula.getChildren().get(side), other = formula.getChildren().get(1 - side);
				if (variable.getSubTypeNode() == EnumSubType.OVARIABLE
						&& (LinkCases.pointer(other) != null || other.getSubTypeNode() == EnumSubType.OVARIABLE || other.getSubTypeNode() == EnumSubType.ENTITY)) {
					Set<OrdinaryVariable> needs = new HashSet<OrdinaryVariable>();
					variables(other, needs);
					follows.computeIfAbsent((OrdinaryVariable) variable.getNodeVariable(), key -> new ArrayList<Set<OrdinaryVariable>>()).add(needs);
				}
			}
		}
		List<OrdinaryVariable> out = new ArrayList<OrdinaryVariable>();
		while (true) {
			boolean more = true;
			while (more) {
				more = false;
				for (Map.Entry<OrdinaryVariable, List<Set<OrdinaryVariable>>> each : follows.entrySet()) {
					if (!reached.contains(each.getKey()) && each.getValue().stream().anyMatch(reached::containsAll)) {
						more |= reached.add(each.getKey());
					}
				}
			}
			OrdinaryVariable next = null;
			for (OrdinaryVariable each : all) {
				if (!reached.contains(each) && (next == null || follows.containsKey(next) && !follows.containsKey(each))) {
					next = each; // rather one that doesn't follow from another
				}
			}
			if (next == null) {
				return out;
			}
			out.add(next);
			reached.add(next);
		}
	}

	private static void variables(NodeFormulaTree part, Set<OrdinaryVariable> out) {
		if (part.getNodeVariable() instanceof OrdinaryVariable) {
			out.add((OrdinaryVariable) part.getNodeVariable());
		} else if (part.getNodeVariable() instanceof ResidentNodePointer) {
			out.addAll(Arrays.asList(((ResidentNodePointer) part.getNodeVariable()).getOrdinaryVariableArray()));
		}
		for (NodeFormulaTree child : part.getChildren()) {
			variables(child, out);
		}
	}

	private static List<Map<OrdinaryVariable, String>> combinations(List<OrdinaryVariable> variables, Function<String, List<String>> entities) {
		List<Map<OrdinaryVariable, String>> out = new ArrayList<Map<OrdinaryVariable, String>>();
		out.add(new LinkedHashMap<OrdinaryVariable, String>());
		for (OrdinaryVariable variable : variables) {
			List<Map<OrdinaryVariable, String>> longer = new ArrayList<Map<OrdinaryVariable, String>>();
			for (Map<OrdinaryVariable, String> before : out) {
				for (String entity : entities.apply(variable.getValueType().getName())) {
					Map<OrdinaryVariable, String> one = new LinkedHashMap<OrdinaryVariable, String>(before);
					one.put(variable, entity);
					longer.add(one);
				}
			}
			out = longer;
		}
		return out;
	}

	private static OVInstance instance(OrdinaryVariable variable, String entity) {
		return OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entity, variable.getValueType()));
	}
}
