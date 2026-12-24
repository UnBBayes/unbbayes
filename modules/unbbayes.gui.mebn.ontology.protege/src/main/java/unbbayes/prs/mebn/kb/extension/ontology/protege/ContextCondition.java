package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException.Reason;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * The condition of a context node, as an OWL 2 knowledge base can answer it (#3583): a yes-or-no node, or a comparison with
 * <code>=</code> of a variable, a state or an entity with another one or with a node, and <code>¬</code> in front of these.
 * Anything else stops with a {@link ConditionNotAnsweredException}.
 * <p>
 * A comparison is answered from the findings: the value of the node for these arguments is looked up and compared. No finding
 * means that the condition isn't known to hold, also after <code>¬</code>. Two values are different only if the reasoner says so. The
 * structural reasoner of the text mode does for any two names; HermiT needs the ontology to declare them.
 * <p>
 * The PR-OWL 2 plug-in and its text mode have a copy each, because neither depends on the other.
 */
public final class ContextCondition {

	/** What a comparison asks the knowledge base. Individuals are given by name. */
	public interface Findings {
		/** @return the known value of the node for these arguments, which have the node's own variables, or null */
		String valueOf(ResidentNode node, List<OVInstance> arguments);

		/** @return the individuals of a type */
		Collection<String> individualsOf(OrdinaryVariable variable);

		/** @return the names of the same individual, with this one */
		Collection<String> sameAs(String individual);

		/** @return whether the reasoner says that they are different */
		boolean areDifferent(String individual, String other);
	}

	private final ContextNode context;

	/** false after an odd number of ¬ */
	private final boolean positive;

	/** the two sides of the comparison; for a yes-or-no node, the node and null */
	private final Object left;
	private final Object right;

	private ContextCondition(ContextNode context, boolean positive, Object left, Object right) {
		this.context = context;
		this.positive = positive;
		this.left = left;
		this.right = right;
	}

	/**
	 * @param context a context node with a condition
	 * @return its condition
	 * @throws ConditionNotAnsweredException if the knowledge base has no way to ask it, or to ask a part of it
	 */
	public static ContextCondition of(ContextNode context) {
		ContextCondition condition = of(context, context.getFormulaTree());
		if (condition == null) {
			throw new ConditionNotAnsweredException(Reason.NOT_SUPPORTED, context, null, null);
		}
		return condition;
	}

	/**
	 * @param context a context node
	 * @param tree    its condition, or a part of it
	 * @return the condition, or null if it is of another kind than those above
	 */
	public static ContextCondition of(ContextNode context, NodeFormulaTree tree) {
		boolean positive = true;
		while (tree != null && tree.getNodeVariable() instanceof BuiltInRVNot && children(tree).size() == 1) {
			positive = !positive;
			tree = children(tree).get(0);
		}
		if (tree != null && isNode(tree, true)) {
			return new ContextCondition(context, positive, tree.getNodeVariable(), null);
		}
		if (tree != null && tree.getNodeVariable() instanceof BuiltInRVEqualTo && children(tree).size() == 2) {
			NodeFormulaTree left = children(tree).get(0);
			NodeFormulaTree right = children(tree).get(1);
			if (isValue(left) && (isValue(right) || isNode(right, false)) || isNode(left, false) && isValue(right)) {
				return new ContextCondition(context, positive, left.getNodeVariable(), right.getNodeVariable());
			}
		}
		return null;
	}

	/**
	 * Stops a search for a variable whose type has no entity in the model: there is nothing to search in.
	 *
	 * @param context a context node
	 * @param known   the values that are known
	 * @param model   the model that has the entities
	 * @throws ConditionNotAnsweredException if there is such a variable
	 */
	public static void checkEntities(ContextNode context, List<OVInstance> known, MultiEntityBayesianNetwork model) {
		for (OrdinaryVariable variable : context.getOVFaultForOVInstanceSet(known)) {
			if (model.getObjectEntityContainer().getObjectEntityByType(variable.getValueType()) == null) {
				throw new ConditionNotAnsweredException(Reason.NO_ENTITY, context, variable.getName(), null);
			}
		}
	}

	private static List<NodeFormulaTree> children(NodeFormulaTree tree) {
		return tree.getChildren() == null ? Collections.<NodeFormulaTree>emptyList() : tree.getChildren();
	}

	/** @return whether this is a node with all its arguments, of the kind yes-or-no or of another kind */
	private static boolean isNode(NodeFormulaTree tree, boolean yesOrNo) {
		if (tree == null || !(tree.getNodeVariable() instanceof ResidentNodePointer)) {
			return false;
		}
		ResidentNodePointer pointer = (ResidentNodePointer) tree.getNodeVariable();
		ResidentNode node = pointer.getResidentNode();
		if (node == null || (node.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) != yesOrNo) {
			return false;
		}
		for (int i = 0; i < node.getOrdinaryVariableList().size(); i++) {
			if (pointer.getArgument(i) == null) {
				return false;
			}
		}
		return true;
	}

	private static boolean isValue(NodeFormulaTree tree) {
		return tree != null && (tree.getNodeVariable() instanceof OrdinaryVariable || tree.getNodeVariable() instanceof Entity
				|| tree.getNodeVariable() instanceof StateLink);
	}

	/** @return whether {@link #holds} and {@link #search} can answer it; a yes-or-no node is left to the knowledge base */
	public boolean isComparison() {
		return right != null;
	}

	/** @return false if the condition has an odd number of <code>&not;</code> in front */
	public boolean isPositive() {
		return positive;
	}

	/** @return the left side of the comparison, or the yes-or-no node */
	public Object getLeft() {
		return left;
	}

	/** @return the right side of the comparison, or null for a yes-or-no node */
	public Object getRight() {
		return right;
	}

	/**
	 * @return whether it is <code>variable = node(argument)</code>: one question to the reasoner finds what is missing there,
	 *         and {@link #search} would ask once for each individual. Not for <code>z = node(z)</code>: that one question
	 *         doesn't ask that both are the same individual
	 */
	public boolean isVariableEqualToSimpleNode() {
		Object value = left instanceof ResidentNodePointer ? right : left;
		Object node = left instanceof ResidentNodePointer ? left : right;
		return positive && value instanceof OrdinaryVariable && node instanceof ResidentNodePointer
				&& ((ResidentNodePointer) node).getResidentNode().getOrdinaryVariableList().size() == 1
				&& !isArgument((OrdinaryVariable) value, node);
	}

	/**
	 * @param known    a value for each variable of the condition; others don't matter
	 * @param findings the knowledge base
	 * @return whether the comparison is known to hold
	 */
	public boolean holds(List<OVInstance> known, Findings findings) {
		return holds(names(known), findings);
	}

	private boolean holds(Map<OrdinaryVariable, String> names, Findings findings) {
		String one = value(left, names, findings);
		String other = one == null ? null : value(right, names, findings);
		if (one == null || other == null) {
			return false; // no finding
		}
		boolean same = one.equals(other) || findings.sameAs(one).contains(other);
		if (positive || same) {
			return positive == same;
		}
		if (findings.areDifferent(one, other)) {
			return true;
		}
		throw new ConditionNotAnsweredException(Reason.NOT_KNOWN_DIFFERENT, context, one + ", " + other, null);
	}

	/**
	 * @param known    the values that are known
	 * @param findings the knowledge base
	 * @return the values of the other variables for which the comparison is known to hold
	 */
	public SearchResult search(List<OVInstance> known, Findings findings) {
		List<OrdinaryVariable> missing = context.getOVFaultForOVInstanceSet(known);
		SearchResult result = new SearchResult(missing.toArray(new OrdinaryVariable[missing.size()]));
		search(new ArrayList<OrdinaryVariable>(missing), names(known), findings, missing, result);
		return result;
	}

	private void search(List<OrdinaryVariable> open, Map<OrdinaryVariable, String> names, Findings findings,
			List<OrdinaryVariable> sequence, SearchResult result) {
		if (open.isEmpty()) {
			if (holds(names, findings)) {
				String[] values = new String[sequence.size()];
				for (int i = 0; i < values.length; i++) {
					values[i] = nameOf(sequence.get(i), names);
				}
				result.addResult(values);
			}
			return;
		}
		// last comes a variable that is one side by itself: then the other side already says what it can be
		OrdinaryVariable next = open.get(0);
		if (open.size() > 1 && (next.equals(left) || next.equals(right))) {
			next = open.get(1);
		}
		List<OrdinaryVariable> rest = new ArrayList<OrdinaryVariable>(open);
		rest.remove(next);
		Collection<String> candidates = findings.individualsOf(next);
		if (rest.isEmpty() && positive && !left.equals(right) && (next.equals(left) || next.equals(right))
				&& !isArgument(next, next.equals(left) ? right : left)) {
			String value = value(next.equals(left) ? right : left, names, findings);
			List<String> possible = new ArrayList<String>();
			if (value != null) {
				possible.addAll(findings.sameAs(value));
				if (!possible.contains(value)) {
					possible.add(value);
				}
			}
			possible.retainAll(candidates);
			candidates = possible;
		}
		for (String candidate : candidates) {
			Map<OrdinaryVariable, String> more = new HashMap<OrdinaryVariable, String>(names);
			more.put(next, candidate);
			search(rest, more, findings, sequence, result);
		}
	}

	private static boolean isArgument(OrdinaryVariable variable, Object side) {
		if (side instanceof ResidentNodePointer) {
			ResidentNodePointer pointer = (ResidentNodePointer) side;
			for (int i = 0; i < pointer.getResidentNode().getOrdinaryVariableList().size(); i++) {
				if (variable.equals(pointer.getArgument(i))) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return the name of the value of one side, or null if it isn't known */
	private static String value(Object side, Map<OrdinaryVariable, String> names, Findings findings) {
		if (side instanceof OrdinaryVariable) {
			return nameOf((OrdinaryVariable) side, names);
		}
		if (side instanceof StateLink) {
			return name(((StateLink) side).getState());
		}
		if (side instanceof Entity) {
			return name((Entity) side);
		}
		ResidentNodePointer pointer = (ResidentNodePointer) side;
		ResidentNode node = pointer.getResidentNode();
		List<OVInstance> arguments = new ArrayList<OVInstance>();
		for (int i = 0; i < node.getOrdinaryVariableList().size(); i++) {
			String name = nameOf(pointer.getArgument(i), names);
			if (name == null) {
				return null;
			}
			OrdinaryVariable own = node.getOrdinaryVariableList().get(i); // getArgumentList() can have another order
			arguments.add(OVInstance.getInstance(own, LiteralEntityInstance.getInstance(name, own.getValueType())));
		}
		return findings.valueOf(node, arguments);
	}

	private static String name(Entity entity) {
		return entity instanceof ObjectEntityInstance ? ((ObjectEntityInstance) entity).getInstanceName() : entity.getName();
	}

	/** Equal variables can have different hash codes, so this doesn't use Map.get. */
	private static String nameOf(OrdinaryVariable variable, Map<OrdinaryVariable, String> names) {
		for (Map.Entry<OrdinaryVariable, String> entry : names.entrySet()) {
			if (variable.equals(entry.getKey())) {
				return entry.getValue();
			}
		}
		return null;
	}

	private static Map<OrdinaryVariable, String> names(List<OVInstance> known) {
		Map<OrdinaryVariable, String> names = new HashMap<OrdinaryVariable, String>();
		if (known != null) {
			for (OVInstance instance : known) {
				names.put(instance.getOv(), instance.getEntity().getInstanceName());
			}
		}
		return names;
	}
}
