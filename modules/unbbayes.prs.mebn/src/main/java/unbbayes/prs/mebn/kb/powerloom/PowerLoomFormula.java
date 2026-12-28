package unbbayes.prs.mebn.kb.powerloom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVForAll;
import unbbayes.prs.mebn.builtInRV.BuiltInRVIff;
import unbbayes.prs.mebn.builtInRV.BuiltInRVImplies;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.BooleanStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * A condition of a context node, for questions to PowerLoom (#3548).
 * <p>
 * PowerLoom answers the single facts, such as {@code IsOwnStarship(ST0)}, and {@link #answer} combines them: with true, false and
 * <i>unknown</i>, where a condition is unknown only when the known facts don't settle it. PowerLoom can't be trusted with a whole
 * condition: its FORALL is unknown even when an entity is known to break the condition, its EXISTS is never false, "unknown AND
 * false" is unknown, and some combinations with "=" make it fail or answer true for something unknown.
 * <ul>
 * <li><b>&#8704; and &#8707;</b> go over the entities of the variable's type that the knowledge base has: in MEBN these are all
 * there are.
 * <li><b>A true-or-false node with arguments</b> is a relation in PowerLoom, not a function, so it can't stand in "=":
 * {@code IsOwnStarship(s) = true} is the node itself, and {@code = false} its negation.
 * </ul>
 * A search ({@link #search}) works the same way. PowerLoom finds the entities for facts, also for several that are joined by
 * &#8743;, and misses some for anything else (#3595). So it gets only those facts of a condition, and {@link #answer} checks the rest
 * for each of the entities that it finds.
 */
class PowerLoomFormula {

	/**
	 * The most combinations of entities that one question may go through. Three variables over 100 entities are a million, and that
	 * for each time the condition is asked.
	 */
	static final int MOST_COMBINATIONS = 1000000;

	private final Function<OrdinaryVariable, List<String>> entities;
	private final Function<String, Boolean> facts;
	private final Map<String, Boolean> known = new HashMap<String, Boolean>(); // of this question: a quantifier asks again and again
	private final int most;
	private int combinations;

	/**
	 * @param entities gives the entities that a variable can stand for, as PowerLoom symbols
	 * @param facts answers a single fact in PowerLoom's language: true, false, or null when it isn't known
	 */
	PowerLoomFormula(Function<OrdinaryVariable, List<String>> entities, Function<String, Boolean> facts) {
		this(entities, facts, MOST_COMBINATIONS);
	}

	/** The same with another limit, for tests. */
	PowerLoomFormula(Function<OrdinaryVariable, List<String>> entities, Function<String, Boolean> facts, int most) {
		this.most = most;
		this.entities = entities;
		this.facts = facts;
	}

	/**
	 * @param formula a complete formula that is true or false
	 * @param instances the entities of its variables; the first one counts when a variable has more
	 * @return true, false, or null when the facts that are known don't settle it
	 * @throws IllegalStateException when there are more than {@link #MOST_COMBINATIONS} to go through
	 */
	Boolean answer(NodeFormulaTree formula, List<OVInstance> instances) {
		return answer(formula, values(instances));
	}

	/** Finds entities for facts. */
	interface FactSearch {

		/**
		 * @param variables the variables to find entities for
		 * @param facts what has to be true, in PowerLoom's language: a fact, or several joined by AND
		 * @return the combinations of entities, as symbols and in the order of the variables
		 */
		List<String[]> find(List<OrdinaryVariable> variables, String facts);
	}

	/**
	 * Searches for the entities that fulfil a formula. The facts that have to be true in any case, those that are the formula itself or
	 * are joined to the rest of it by &#8743;, give the candidates. A variable that is in none of them goes over all its entities. The
	 * rest of the formula is checked part by part, each as soon as its variables have an entity.
	 *
	 * @param searched the variables to find entities for
	 * @return the combinations of entities, as symbols and in the order of the variables, for which the formula is true
	 * @throws IllegalStateException when there are more than {@link #MOST_COMBINATIONS} to go through
	 */
	List<String[]> search(NodeFormulaTree formula, List<OrdinaryVariable> searched, List<OVInstance> instances, FactSearch factSearch) {
		List<NodeFormulaTree> facts = new ArrayList<NodeFormulaTree>();
		List<NodeFormulaTree> checks = new ArrayList<NodeFormulaTree>();
		for (NodeFormulaTree part : parts(formula, new ArrayList<NodeFormulaTree>())) {
			(isFact(part) && !Collections.disjoint(part.getVariableList(), searched) ? facts : checks).add(part);
		}
		// first the variables that the facts find entities for
		List<OrdinaryVariable> order = new ArrayList<OrdinaryVariable>();
		for (OrdinaryVariable variable : searched) {
			if (facts.stream().anyMatch(fact -> fact.getVariableList().contains(variable))) {
				order.add(variable);
			}
		}
		int found = order.size();
		searched.stream().filter(variable -> !order.contains(variable)).forEach(order::add);

		List<String[]> lines = new ArrayList<String[]>();
		Values known = values(instances);
		if (!isTrue(checks, order, 0, known)) {
			return lines; // it doesn't depend on the entities
		}
		if (facts.isEmpty()) {
			search(checks, order, 0, known, searched, lines);
			return lines;
		}
		StringBuilder question = new StringBuilder();
		for (NodeFormulaTree fact : facts) {
			question.append(' ').append(write(fact, known));
		}
		String all = facts.size() == 1 ? question.substring(1) : "(AND" + question + ")";
		for (String[] candidate : factSearch.find(order.subList(0, found), all)) {
			Values values = known;
			boolean fulfilled = true;
			for (int i = 0; i < found && fulfilled; i++) {
				values = new Values(order.get(i), candidate[i], values);
				fulfilled = isTrue(checks, order, i + 1, values);
			}
			if (fulfilled) {
				search(checks, order, found, values, searched, lines);
			}
		}
		return lines;
	}

	/** Goes on with the variables from {@code next} on; the ones before have an entity that fulfils what could be checked. */
	private void search(List<NodeFormulaTree> checks, List<OrdinaryVariable> order, int next, Values values,
			List<OrdinaryVariable> searched, List<String[]> lines) {
		if (next == order.size()) {
			String[] line = new String[searched.size()];
			for (int i = 0; i < line.length; i++) {
				line[i] = value(searched.get(i), values);
			}
			lines.add(line);
			return;
		}
		for (String entity : entities.apply(order.get(next))) {
			count();
			Values one = new Values(order.get(next), entity, values);
			if (isTrue(checks, order, next + 1, one)) {
				search(checks, order, next + 1, one, searched, lines);
			}
		}
	}

	/** Whether the parts are true that can be checked once the first {@code next} variables have an entity, and not before. */
	private boolean isTrue(List<NodeFormulaTree> checks, List<OrdinaryVariable> order, int next, Values values) {
		for (NodeFormulaTree check : checks) {
			boolean now = Collections.disjoint(check.getVariableList(), order.subList(next, order.size()))
					&& (next == 0 || check.getVariableList().contains(order.get(next - 1)));
			if (now && !Boolean.TRUE.equals(answer(check, values))) {
				return false;
			}
		}
		return true;
	}

	/** Takes a formula apart at each &#8743; that isn't inside another operator. */
	private static List<NodeFormulaTree> parts(NodeFormulaTree formula, List<NodeFormulaTree> parts) {
		if (formula.getSubTypeNode() == EnumSubType.AND) {
			for (NodeFormulaTree child : formula.getChildren()) {
				parts(child, parts);
			}
		} else {
			parts.add(formula);
		}
		return parts;
	}

	/**
	 * Whether PowerLoom finds all the entities for this: a true-or-false node, or "=" between nodes with other values and variables.
	 * It misses some when "=" has a state or an entity (#3548), fails with a true-or-false node on both sides, and finds too many when
	 * something is compared with itself, as in {@code IsOwnStarship(s)} &#8743; {@code s = s} &#8743; {@code s = st}.
	 */
	private static boolean isFact(NodeFormulaTree part) {
		if (part.getTypeNode() == EnumType.OPERAND) {
			return part.getSubTypeNode() == EnumSubType.NODE;
		}
		if (part.getSubTypeNode() != EnumSubType.EQUALTO) {
			return false;
		}
		NodeFormulaTree left = part.getChildren().get(0);
		NodeFormulaTree right = part.getChildren().get(1);
		return left.getTypeNode() == EnumType.OPERAND && left.getSubTypeNode() != EnumSubType.ENTITY
				&& right.getTypeNode() == EnumType.OPERAND && right.getSubTypeNode() != EnumSubType.ENTITY
				&& !(isTrueOrFalse(left) && isTrueOrFalse(right)) && !operand(left, null).equals(operand(right, null));
	}

	/** @return whether the formula is only facts, joined by &#8743;, so that PowerLoom finds all the entities for it */
	static boolean isOnlyFacts(NodeFormulaTree formula) {
		return parts(formula, new ArrayList<NodeFormulaTree>()).stream().allMatch(PowerLoomFormula::isFact);
	}

	/**
	 * Writes a formula without quantifiers as one question.
	 *
	 * @param instances the entities of variables; the others become PowerLoom variables
	 * @return the formula with its parentheses
	 */
	static String write(NodeFormulaTree formula, List<OVInstance> instances) {
		return write(formula, values(instances));
	}

	private static Values values(List<OVInstance> instances) {
		Values values = null;
		for (int i = instances.size() - 1; i >= 0; i--) {
			OVInstance instance = instances.get(i);
			if (instance != null) {
				values = new Values(instance.getOv(), PowerLoomNames.symbol(instance.getEntity().getInstanceName()), values);
			}
		}
		return values;
	}

	private Boolean answer(NodeFormulaTree formula, Values values) {
		if (formula.getTypeNode() == EnumType.QUANTIFIER_OPERATOR) {
			return quantifier(formula, values);
		}
		if (formula.getTypeNode() == EnumType.OPERAND) {
			return fact(write(formula, values));
		}
		BuiltInRV operator = (BuiltInRV) formula.getNodeVariable();
		NodeFormulaTree left = formula.getChildren().get(0);
		if (operator instanceof BuiltInRVNot) {
			return not(answer(left, values));
		}
		NodeFormulaTree right = formula.getChildren().get(1);
		if (operator instanceof BuiltInRVAnd) {
			return and(answer(left, values), () -> answer(right, values));
		} else if (operator instanceof BuiltInRVOr) {
			return not(and(not(answer(left, values)), () -> not(answer(right, values))));
		} else if (operator instanceof BuiltInRVImplies) {
			return not(and(answer(left, values), () -> not(answer(right, values))));
		} else if (operator instanceof BuiltInRVIff || isTrueOrFalse(left) && isTrueOrFalse(right)) {
			Boolean first = answer(left, values);
			Boolean second = first == null ? null : answer(right, values);
			return second == null ? null : Boolean.valueOf(first.equals(second));
		} else if (isTrueOrFalse(left) && right.getEntity() instanceof BooleanStateEntity) {
			return hasState(answer(left, values), right.getEntity());
		} else if (isTrueOrFalse(right) && left.getEntity() instanceof BooleanStateEntity) {
			return hasState(answer(right, values), left.getEntity());
		}
		return fact(write(formula, values));
	}

	private Boolean fact(String question) {
		if (!known.containsKey(question)) {
			known.put(question, facts.apply(question));
		}
		return known.get(question);
	}

	private static Boolean not(Boolean value) {
		return value == null ? null : Boolean.valueOf(!value);
	}

	private static Boolean and(Boolean first, Supplier<Boolean> second) {
		if (Boolean.FALSE.equals(first)) {
			return false;
		}
		Boolean other = second.get();
		return Boolean.FALSE.equals(other) ? other : first == null ? null : other;
	}

	private static Boolean hasState(Boolean value, Entity state) {
		if (BooleanStateEntity.TRUE.equals(state.getName())) {
			return value;
		}
		if (BooleanStateEntity.FALSE.equals(state.getName())) {
			return not(value);
		}
		return value == null ? null : Boolean.FALSE; // absurd: neither true nor false
	}

	private Boolean quantifier(NodeFormulaTree formula, Values outside) {
		// "all" looks for an entity that breaks the condition, "exists" for one that fulfils it: the first one settles it
		boolean all = formula.getNodeVariable() instanceof BuiltInRVForAll;
		NodeFormulaTree body = formula.getChildren().get(1);
		List<OrdinaryVariable> bound = new ArrayList<OrdinaryVariable>();
		for (NodeFormulaTree part : formula.getChildren().get(0).getChildren()) {
			bound.add(part.getVariable());
		}
		boolean[] unknown = { false };
		boolean unsettled = each(bound, 0, outside, values -> {
			Boolean one = answer(body, values);
			unknown[0] |= one == null;
			return one == null || one == all;
		});
		return !unsettled ? Boolean.valueOf(!all) : unknown[0] ? null : Boolean.valueOf(all);
	}

	/**
	 * Goes through the combinations of entities of the variables from {@code next} on, until {@code visitor} answers false.
	 *
	 * @return whether it went through them all
	 */
	private boolean each(List<OrdinaryVariable> variables, int next, Values values, Predicate<Values> visitor) {
		if (next == variables.size()) {
			count();
			return visitor.test(values);
		}
		for (String entity : entities.apply(variables.get(next))) {
			// in front of the others, so that it hides a variable with the same name outside
			if (!each(variables, next + 1, new Values(variables.get(next), entity, values), visitor)) {
				return false;
			}
		}
		return true;
	}

	private void count() {
		if (++combinations > most) {
			throw new IllegalStateException("This condition needs more than " + most + " combinations of entities");
		}
	}

	private static String write(NodeFormulaTree formula, Values values) {
		if (formula.getTypeNode() == EnumType.OPERAND) {
			String node = operand(formula, values);
			// without arguments, a true-or-false node is a function in PowerLoom, like the nodes with other states
			return isRelation(formula) ? node : "(= " + node + " " + BooleanStateEntity.TRUE + ")";
		}
		BuiltInRV operator = (BuiltInRV) formula.getNodeVariable();
		List<NodeFormulaTree> children = formula.getChildren();
		if (operator instanceof BuiltInRVNot) {
			return "(NOT " + write(children.get(0), values) + ")";
		}
		if (operator instanceof BuiltInRVEqualTo) {
			return equal(children.get(0), children.get(1), values);
		}
		return "(" + connective(operator) + " " + write(children.get(0), values) + " " + write(children.get(1), values) + ")";
	}

	private static String connective(BuiltInRV operator) {
		if (operator instanceof BuiltInRVAnd) {
			return "AND";
		} else if (operator instanceof BuiltInRVOr) {
			return "OR";
		} else if (operator instanceof BuiltInRVImplies) {
			return "=>";
		} else if (operator instanceof BuiltInRVIff) {
			return "<=>";
		}
		throw new IllegalArgumentException("Not an operator of a condition: " + operator);
	}

	private static String equal(NodeFormulaTree left, NodeFormulaTree right, Values values) {
		if (isTrueOrFalse(left) && isTrueOrFalse(right)) {
			return "(<=> " + write(left, values) + " " + write(right, values) + ")";
		}
		if (isTrueOrFalse(left) && right.getEntity() instanceof BooleanStateEntity) {
			return hasState(write(left, values), right.getEntity());
		}
		if (isTrueOrFalse(right) && left.getEntity() instanceof BooleanStateEntity) {
			return hasState(write(right, values), left.getEntity());
		}
		return "(= " + operand(left, values) + " " + operand(right, values) + ")";
	}

	private static String hasState(String formula, Entity state) {
		if (BooleanStateEntity.TRUE.equals(state.getName())) {
			return formula;
		}
		if (BooleanStateEntity.FALSE.equals(state.getName())) {
			return "(NOT " + formula + ")";
		}
		return "(AND " + formula + " (NOT " + formula + "))"; // absurd: false once the formula is known to be true or false
	}

	/** Whether PowerLoom gets this as something that is true or false, and not as a value. */
	private static boolean isTrueOrFalse(NodeFormulaTree formula) {
		return formula.getTypeNode() == EnumType.SIMPLE_OPERATOR || formula.getTypeNode() == EnumType.QUANTIFIER_OPERATOR
				|| isRelation(formula);
	}

	/** Whether this is a node that {@link PowerLoomKB} defines as a relation: a true-or-false one with arguments. */
	private static boolean isRelation(NodeFormulaTree formula) {
		if (formula.getSubTypeNode() != EnumSubType.NODE) {
			return false;
		}
		ResidentNode node = ((ResidentNodePointer) formula.getNodeVariable()).getResidentNode();
		return node.getTypeOfStates() == IResidentNode.BOOLEAN_RV_STATES && !node.getOrdinaryVariableList().isEmpty();
	}

	private static String operand(NodeFormulaTree operand, Values values) {
		switch (operand.getSubTypeNode()) {
		case OVARIABLE:
			return value(operand.getVariable(), values);
		case ENTITY:
			return PowerLoomNames.symbol(operand.getEntity().getName());
		case NODE:
			ResidentNodePointer node = (ResidentNodePointer) operand.getNodeVariable();
			StringBuilder call = new StringBuilder("(").append(PowerLoomNames.symbol(node.getResidentNode().getName()));
			for (OrdinaryVariable argument : node.getOrdinaryVariableList()) {
				call.append(' ').append(value(argument, values));
			}
			return call.append(')').toString();
		default:
			throw new IllegalArgumentException("Not a value of a condition: " + operand);
		}
	}

	private static String value(OrdinaryVariable variable, Values values) {
		for (Values next = values; next != null; next = next.others) {
			if (next.variable.equals(variable)) {
				return next.entity;
			}
		}
		return PowerLoomNames.variable(variable.getName());
	}

	/** The entities of the variables, the innermost first. */
	private static final class Values {
		private final OrdinaryVariable variable;
		private final String entity;
		private final Values others;

		private Values(OrdinaryVariable variable, String entity, Values others) {
			this.variable = variable;
			this.entity = entity;
			this.others = others;
		}
	}
}
