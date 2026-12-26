package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * The unknown links in the conditions of an MFrag (#4173). With the condition {@code a = Goal(f)} and nobody saying what {@code Goal(F1)} is, there is
 * one case for each entity that it could be. In a case, the entity stands in place of {@code Goal(f)} in all conditions, so that the knowledge base
 * answers as if the link were known. Several links give a case for each combination, and a link can depend on another one, as in {@code c = City(a)}.
 */
final class LinkCases {

	/** A link that nobody observed: a node whose states are entities, with its arguments. */
	static final class Link {
		final ResidentNode node;
		/** in the order of the node's arguments */
		final List<String> arguments;
		/** what the conditions call the arguments */
		final OrdinaryVariable[] variables;

		Link(ResidentNode node, List<String> arguments, OrdinaryVariable[] variables) {
			this.node = node;
			this.arguments = arguments;
			this.variables = variables;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Link && ((Link) other).node == node && ((Link) other).arguments.equals(arguments);
		}

		@Override
		public int hashCode() {
			return 31 * System.identityHashCode(node) + arguments.hashCode();
		}

		@Override
		public String toString() {
			return node.getName() + "(" + String.join(", ", arguments) + ")";
		}
	}

	/** One combination of entities for the links. */
	static final class Case {
		/** what each link is here, in the order in which the links were found */
		final Map<Link, Entity> links;
		/** the conditions of the MFrag with these entities */
		final List<ContextNode> conditions;
		/** the MFrag with these conditions, when they are evaluated; if they don't hold, it uses the default distribution */
		MFragInstance instance;
		/** the parents that the node has in this case, each with the variables that name it in the MFrag; none for a node of the same MFrag */
		final Map<SimpleSSBNNode, List<OrdinaryVariable[]>> parents = new LinkedHashMap<SimpleSSBNNode, List<OrdinaryVariable[]>>();
		/** the parents that belong to the same MFrag */
		final Set<SimpleSSBNNode> sameMFrag = new LinkedHashSet<SimpleSSBNNode>();
		/** the nodes of the network for the links */
		final Map<SimpleSSBNNode, Entity> nodes = new LinkedHashMap<SimpleSSBNNode, Entity>();

		Case(Map<Link, Entity> links, List<ContextNode> conditions) {
			this.links = links;
			this.conditions = conditions;
		}

		void addParent(SimpleSSBNNode parent) {
			if (!parents.containsKey(parent)) {
				parents.put(parent, new ArrayList<OrdinaryVariable[]>());
			}
		}

		void addName(SimpleSSBNNode parent, OrdinaryVariable[] variables) {
			for (OrdinaryVariable[] each : parents.get(parent)) {
				if (Arrays.equals(each, variables)) {
					return;
				}
			}
			parents.get(parent).add(variables.clone());
		}

		/** A knowledge base can write an entity in another case, and the node's name would get it. */
		String[] inWordsOfModel(String[] entities) {
			String[] out = entities.clone();
			for (Entity link : links.values()) {
				for (int i = 0; i < out.length; i++) {
					out[i] = link.getName().equalsIgnoreCase(out[i]) ? link.getName() : out[i];
				}
			}
			return out;
		}

		private boolean isLike(Case other) {
			if (instance.isUsingDefaultDistribution() != other.instance.isUsingDefaultDistribution() || !parents.keySet().equals(other.parents.keySet())) {
				return false;
			}
			for (SimpleSSBNNode parent : parents.keySet()) {
				if (!names(parent).equals(other.names(parent))) {
					return false;
				}
			}
			return true;
		}

		private Set<List<OrdinaryVariable>> names(SimpleSSBNNode parent) {
			Set<List<OrdinaryVariable>> out = new HashSet<List<OrdinaryVariable>>();
			for (OrdinaryVariable[] each : parents.get(parent)) {
				out.add(Arrays.asList(each));
			}
			return out;
		}
	}

	/** Thrown when there are more combinations than allowed. */
	static final class TooManyException extends RuntimeException {
		private static final long serialVersionUID = 1L;
		final transient List<Link> links;

		TooManyException(List<Link> links) {
			super(links.toString());
			this.links = links;
		}
	}

	private final MFrag mfrag;
	private final KnowledgeBase kb;
	private final int most;
	private final List<Case> cases = new ArrayList<Case>();

	private LinkCases(MFrag mfrag, KnowledgeBase kb, int most) {
		this.mfrag = mfrag;
		this.kb = kb;
		this.most = most;
	}

	/**
	 * @param known the arguments of the node that is built, and other variables with a single entity
	 * @param links links that have an entity already
	 * @param most  the largest number of combinations
	 * @return the cases; a single one without links if every link is known
	 * @throws TooManyException if there are more
	 */
	static List<Case> of(MFrag mfrag, List<OVInstance> known, Map<Link, Entity> links, KnowledgeBase kb, int most) {
		LinkCases all = new LinkCases(mfrag, kb, most);
		Map<OrdinaryVariable, String> values = new HashMap<OrdinaryVariable, String>();
		for (OVInstance each : known) {
			values.put(each.getOv(), each.getEntity().getInstanceName());
		}
		all.split(values, new LinkedHashMap<Link, Entity>(links));
		return all.cases;
	}

	/** @return whether a link is unknown for a node with these arguments */
	static boolean has(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb) {
		return first(mfrag, known, kb) != null;
	}

	/** @return an unknown link of a node with these arguments, or null */
	static Link first(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb) {
		Map<OrdinaryVariable, String> values = new HashMap<OrdinaryVariable, String>();
		for (OVInstance each : known) {
			values.put(each.getOv(), each.getEntity().getInstanceName());
		}
		return new LinkCases(mfrag, kb, 0).next(values, Collections.<Link, Entity>emptyMap());
	}

	/**
	 * The arcs of two cases can close a circle that no single case has, or a case can have one itself. The network can't have a circle.
	 * @return the link behind a circle and a node of it; null if there is no circle through a link
	 */
	static Map.Entry<Link, SimpleSSBNNode> cycle(Collection<SimpleSSBNNode> nodes) {
		if (nodes.stream().allMatch(node -> node.getLinkCases() == null)) {
			return null;
		}
		Set<SimpleSSBNNode> left = Collections.newSetFromMap(new IdentityHashMap<SimpleSSBNNode, Boolean>());
		left.addAll(nodes);
		boolean less = true;
		while (less) { // a node without parents is in no circle
			less = left.removeIf(node -> node.getParents().stream().noneMatch(left::contains));
		}
		for (SimpleSSBNNode node : left) { // on a circle, or below one
			if (node.getLinkCases() == null || !isAbove(node, node, left)) {
				continue;
			}
			for (Case each : node.getLinkCases()) {
				for (Map.Entry<Link, Entity> link : each.links.entrySet()) {
					for (SimpleSSBNNode parent : node.getParents()) {
						if ((each.parents.containsKey(parent) || each.nodes.containsKey(parent)) && (parent == node || isAbove(node, parent, left))) {
							return new java.util.AbstractMap.SimpleEntry<Link, SimpleSSBNNode>(link.getKey(), node);
						}
					}
				}
			}
		}
		return null;
	}

	/** @return whether a way of one arc or more leads down from the first node to the second one */
	private static boolean isAbove(SimpleSSBNNode above, SimpleSSBNNode below, Set<SimpleSSBNNode> among) {
		Set<SimpleSSBNNode> seen = Collections.newSetFromMap(new IdentityHashMap<SimpleSSBNNode, Boolean>());
		java.util.Deque<SimpleSSBNNode> open = new java.util.ArrayDeque<SimpleSSBNNode>();
		open.add(below);
		while (!open.isEmpty()) {
			for (SimpleSSBNNode parent : open.pop().getParents()) {
				if (parent == above) {
					return true;
				}
				if (among.contains(parent) && seen.add(parent)) {
					open.add(parent);
				}
			}
		}
		return false;
	}

	/**
	 * Leaves out the links that make no difference to the parents, such as one that only another node of the MFrag needs.
	 * @param cases with their parents
	 */
	static List<Case> reduced(List<Case> cases) {
		Set<Link> all = new LinkedHashSet<Link>();
		for (Case each : cases) {
			all.addAll(each.links.keySet());
		}
		List<Link> links = new ArrayList<Link>(all);
		Collections.reverse(links); // a link that depends on another one comes first
		List<Case> out = cases;
		for (Link link : links) {
			out = without(link, out);
		}
		return out;
	}

	/** @return the cases without the link, or the same cases if it makes a difference */
	private static List<Case> without(Link link, List<Case> cases) {
		Map<Map<Link, Entity>, List<Case>> groups = new LinkedHashMap<Map<Link, Entity>, List<Case>>();
		List<Case> out = new ArrayList<Case>();
		for (Case each : cases) {
			if (!each.links.containsKey(link)) {
				out.add(each);
				continue;
			}
			Map<Link, Entity> others = new LinkedHashMap<Link, Entity>(each.links);
			others.remove(link);
			groups.computeIfAbsent(others, key -> new ArrayList<Case>()).add(each);
		}
		int entities = link.node.getPossibleValueListIncludingEntityInstances().size();
		for (Map.Entry<Map<Link, Entity>, List<Case>> group : groups.entrySet()) {
			Case first = group.getValue().get(0);
			for (Case each : group.getValue()) {
				if (group.getValue().size() != entities || !first.isLike(each)) {
					return cases;
				}
			}
			Case one = new Case(group.getKey(), first.conditions);
			one.instance = first.instance;
			one.parents.putAll(first.parents);
			out.add(one);
		}
		return out;
	}

	private void split(Map<OrdinaryVariable, String> known, Map<Link, Entity> links) {
		Map<OrdinaryVariable, String> values = new HashMap<OrdinaryVariable, String>(known);
		Link open = next(values, links);
		if (open == null) {
			if (cases.size() >= most) {
				throw new TooManyException(new ArrayList<Link>(links.keySet()));
			}
			cases.add(new Case(new LinkedHashMap<Link, Entity>(links), links.isEmpty() ? mfrag.getContextNodeList() : conditions(values, links)));
			return;
		}
		for (Entity entity : open.node.getPossibleValueListIncludingEntityInstances()) {
			links.put(open, entity);
			split(known, links);
		}
		links.remove(open);
	}

	/** Looks for a link that isn't decided. A variable that is equal to something known gets that value, which can make the arguments of another link known. */
	private Link next(Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		boolean more = true;
		while (more) {
			more = false;
			for (ContextNode condition : mfrag.getContextNodeList()) {
				NodeFormulaTree formula = condition.getFormulaTree();
				if (formula == null || formula.getSubTypeNode() != EnumSubType.EQUALTO || formula.getChildren().size() != 2) {
					continue;
				}
				for (int side = 0; side < 2; side++) {
					NodeFormulaTree variable = formula.getChildren().get(side);
					if (variable.getSubTypeNode() == EnumSubType.OVARIABLE && !values.containsKey(variable.getNodeVariable())) {
						String value = value(formula.getChildren().get(1 - side), values, links);
						if (value != null) {
							values.put((OrdinaryVariable) variable.getNodeVariable(), value);
							more = true;
						}
					}
				}
			}
		}
		for (ContextNode condition : mfrag.getContextNodeList()) {
			Link open = condition.getFormulaTree() == null ? null : open(condition.getFormulaTree(), values, links);
			if (open != null) {
				return open;
			}
		}
		return null;
	}

	private Link open(NodeFormulaTree formula, Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		Link link = link(formula, values);
		if (link != null && !links.containsKey(link) && finding(link) == null) {
			return link;
		}
		for (NodeFormulaTree part : formula.getChildren()) {
			Link open = open(part, values, links);
			if (open != null) {
				return open;
			}
		}
		return null;
	}

	/** @return the link that this part of a condition names; null if it names none, or if one of its arguments isn't known */
	private static Link link(NodeFormulaTree part, Map<OrdinaryVariable, String> values) {
		if (part.getTypeNode() != EnumType.OPERAND || !(part.getNodeVariable() instanceof ResidentNodePointer)) {
			return null;
		}
		ResidentNodePointer pointer = (ResidentNodePointer) part.getNodeVariable();
		ResidentNode node = pointer.getResidentNode();
		if (node == null || node.getTypeOfStates() != IResidentNode.OBJECT_ENTITY) {
			return null;
		}
		List<String> arguments = new ArrayList<String>();
		for (OrdinaryVariable variable : pointer.getOrdinaryVariableArray()) {
			String value = values.get(variable);
			if (value == null) {
				return null;
			}
			arguments.add(value);
		}
		return new Link(node, Collections.unmodifiableList(arguments), pointer.getOrdinaryVariableArray());
	}

	private String value(NodeFormulaTree part, Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		if (part.getSubTypeNode() == EnumSubType.OVARIABLE) {
			return values.get(part.getNodeVariable());
		}
		if (part.getSubTypeNode() == EnumSubType.ENTITY && part.getNodeVariable() instanceof Entity) {
			return ((Entity) part.getNodeVariable()).getName();
		}
		Link link = link(part, values);
		return link == null ? null : links.containsKey(link) ? links.get(link).getName() : finding(link);
	}

	/** @return the entity that a finding gives the link, or null */
	private String finding(Link link) {
		List<OVInstance> arguments = new ArrayList<OVInstance>();
		List<OrdinaryVariable> variables = link.node.getOrdinaryVariableList();
		for (int i = 0; i < variables.size(); i++) {
			arguments.add(OVInstance.getInstance(variables.get(i), LiteralEntityInstance.getInstance(link.arguments.get(i), variables.get(i).getValueType())));
		}
		StateLink found = kb.searchFinding(link.node, arguments);
		return found == null || found.getState() instanceof SoftEvidenceEntity ? null : found.getState().getName(); // "probably A1" doesn't say what it is
	}

	private List<ContextNode> conditions(Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		List<ContextNode> out = new ArrayList<ContextNode>();
		for (ContextNode condition : mfrag.getContextNodeList()) {
			ContextNode copy = new ContextNode(condition.getName(), mfrag); // not added to the MFrag
			copy.setFormulaTree(condition.getFormulaTree() == null ? null : replaced(condition.getFormulaTree(), values, links));
			out.add(copy);
		}
		return out;
	}

	private static NodeFormulaTree replaced(NodeFormulaTree part, Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		Link link = link(part, values);
		if (link != null && links.containsKey(link)) {
			Entity entity = links.get(link);
			return new NodeFormulaTree(entity.getName(), EnumType.OPERAND, EnumSubType.ENTITY, entity);
		}
		NodeFormulaTree copy = new NodeFormulaTree(part.getName(), part.getTypeNode(), part.getSubTypeNode(), part.getNodeVariable());
		copy.setMnemonic(part.getMnemonic());
		for (NodeFormulaTree child : part.getChildren()) {
			copy.addChild(replaced(child, values, links));
		}
		return copy;
	}
}
