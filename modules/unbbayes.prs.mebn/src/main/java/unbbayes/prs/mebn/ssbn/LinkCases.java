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
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.SearchResult;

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
		private final String name;

		Link(ResidentNode node, List<String> arguments, OrdinaryVariable[] variables) {
			this.name = String.join(",", arguments).toLowerCase(java.util.Locale.ROOT); // ST4 and st4 are the same entity, as for the nodes of the network
			this.node = node;
			this.arguments = arguments;
			this.variables = variables;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Link && ((Link) other).node == node && ((Link) other).name.equals(name);
		}

		@Override
		public int hashCode() {
			return 31 * System.identityHashCode(node) + name.hashCode();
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
		/** the variables that are equal to a link; the knowledge base needn't be asked for them, and not each one can read an entity in a condition */
		final Map<OrdinaryVariable, String> variables = new LinkedHashMap<OrdinaryVariable, String>();
		/** all variables with an entity, also those that are equal to something observed */
		final Map<OrdinaryVariable, String> known = new LinkedHashMap<OrdinaryVariable, String>();
		/** whether such a variable would need two values, so that the conditions don't hold */
		boolean contradiction;
		/** the parents that the node has in this case, each with the variables that name it in the MFrag; none for a node of the same MFrag */
		final Map<SimpleSSBNNode, List<OrdinaryVariable[]>> parents = new LinkedHashMap<SimpleSSBNNode, List<OrdinaryVariable[]>>();
		/** the parents that belong to the same MFrag */
		final Set<SimpleSSBNNode> sameMFrag = new LinkedHashSet<SimpleSSBNNode>();
		/** which entities belong together (#4192); null if the table can't depend on it */
		Combinations combinations;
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
			if (instance.isUsingDefaultDistribution() != other.instance.isUsingDefaultDistribution() || !parents.keySet().equals(other.parents.keySet())
					|| !java.util.Objects.equals(combinations, other.combinations)) {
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
	final List<Case> cases = new ArrayList<Case>();
	private boolean onlyPossible;
	/** whether some cases aren't in the list because they are impossible */
	boolean skipped;
	/** what is known about each link; null for one that nobody knows */
	private final Map<Link, String> found = new HashMap<Link, String>();
	/** links with more than one value, all true at once, such as an individual's classes in an ontology */
	private final Set<Link> several = new HashSet<Link>();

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
		all.split(values(known), new LinkedHashMap<Link, Entity>(links));
		return all.cases;
	}

	/** @return like {@link #of}, without the cases in which a link contradicts a value that is known: see {@link #cases} and {@link #skipped} */
	static LinkCases possible(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb, int most) {
		LinkCases all = new LinkCases(mfrag, kb, most);
		all.onlyPossible = true;
		all.split(values(known), new LinkedHashMap<Link, Entity>());
		return all;
	}

	private static Map<OrdinaryVariable, String> values(List<OVInstance> known) {
		Map<OrdinaryVariable, String> values = new HashMap<OrdinaryVariable, String>();
		for (OVInstance each : known) {
			values.put(each.getOv(), each.getEntity().getInstanceName());
		}
		return values;
	}

	/** @return whether a link is unknown for a node with these arguments */
	static boolean has(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb) {
		return first(mfrag, known, kb) != null;
	}

	/** @return an unknown link of a node with these arguments, or null */
	static Link first(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb) {
		return new LinkCases(mfrag, kb, 0).next(values(known), Collections.<Link, Entity>emptyMap());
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
			one.combinations = first.combinations;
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
			Case one = new Case(new LinkedHashMap<Link, Entity>(links), links.isEmpty() ? mfrag.getContextNodeList() : conditions(values, links));
			one.known.putAll(values);
			decide(one);
			cases.add(one);
			return;
		}
		for (Entity entity : open.node.getPossibleValueListIncludingEntityInstances()) {
			links.put(open, entity);
			if (onlyPossible && isContradiction(values, links)) {
				skipped = true;
				continue;
			}
			split(known, links);
		}
		links.remove(open);
	}

	/** @return whether a condition says that a variable with a value is equal to a link that is something else, whatever the other links are */
	private boolean isContradiction(Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		for (ContextNode condition : mfrag.getContextNodeList()) {
			NodeFormulaTree formula = condition.getFormulaTree();
			if (formula == null || formula.getSubTypeNode() != EnumSubType.EQUALTO || formula.getChildren().size() != 2) {
				continue;
			}
			for (int side = 0; side < 2; side++) {
				NodeFormulaTree variable = formula.getChildren().get(side);
				if (variable.getSubTypeNode() != EnumSubType.OVARIABLE) {
					continue;
				}
				String value = values.get(variable.getNodeVariable());
				Link link = value == null ? null : link(formula.getChildren().get(1 - side), values);
				Entity entity = link == null ? null : links.get(link);
				if (entity != null && isOfItsType(entity, (OrdinaryVariable) variable.getNodeVariable()) && !value.equalsIgnoreCase(entity.getName())) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return false if only the knowledge base knows whether the entity also has the variable's type */
	private static boolean isOfItsType(Entity entity, OrdinaryVariable variable) {
		return entity instanceof ObjectEntityInstance && ((ObjectEntityInstance) entity).getInstanceOf().getType() == variable.getValueType();
	}

	/** Takes out the conditions that are now a variable and the entity that it is equal to. */
	private void decide(Case one) {
		if (one.links.isEmpty()) {
			return;
		}
		for (java.util.Iterator<ContextNode> left = one.conditions.iterator(); left.hasNext();) {
			NodeFormulaTree formula = left.next().getFormulaTree();
			if (formula == null || formula.getSubTypeNode() != EnumSubType.EQUALTO || formula.getChildren().size() != 2) {
				continue;
			}
			boolean first = formula.getChildren().get(0).getSubTypeNode() == EnumSubType.OVARIABLE;
			NodeFormulaTree variable = formula.getChildren().get(first ? 0 : 1), entity = formula.getChildren().get(first ? 1 : 0);
			if (variable.getSubTypeNode() != EnumSubType.OVARIABLE || !(entity.getNodeVariable() instanceof Entity)
					|| !isOfItsType((Entity) entity.getNodeVariable(), (OrdinaryVariable) variable.getNodeVariable())) {
				continue; // the knowledge base knows whether an entity also has another type
			}
			OrdinaryVariable name = (OrdinaryVariable) variable.getNodeVariable();
			String is = ((Entity) entity.getNodeVariable()).getName(), before = one.variables.containsKey(name) ? one.variables.get(name) : one.known.get(name);
			one.contradiction |= before != null && !before.equalsIgnoreCase(is);
			one.variables.put(name, is);
			left.remove();
		}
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

	/**
	 * Adds the unknown links that a condition would have to search for: with {@code a = Goal(f)} and a node about {@code a}, {@code Goal(f)} for each
	 * flight without a finding. The knowledge base doesn't return them, so the node's parents leave them out.
	 *
	 * @param known    the arguments of the node
	 * @param entities the entities of a type, by its name
	 * @param isOpen   whether nobody observed a link
	 * @return the variables with a known entity
	 */
	static Map<OrdinaryVariable, String> searched(MFrag mfrag, List<OVInstance> known, KnowledgeBase kb, java.util.function.Function<String, List<String>> entities, Map<Link, Boolean> isOpen,
			Set<Link> out) {
		LinkCases all = new LinkCases(mfrag, kb, 0);
		Map<OrdinaryVariable, String> values = new HashMap<OrdinaryVariable, String>();
		for (OVInstance each : known) {
			values.put(each.getOv(), each.getEntity().getInstanceName());
		}
		all.next(values, Collections.<Link, Entity>emptyMap()); // the variables behind known links
		Set<OrdinaryVariable> reached = new HashSet<OrdinaryVariable>(values.keySet());
		boolean more = true;
		while (more) { // and behind unknown ones, which have their own cases
			more = false;
			for (ContextNode condition : mfrag.getContextNodeList()) {
				NodeFormulaTree formula = condition.getFormulaTree();
				if (formula == null || formula.getSubTypeNode() != EnumSubType.EQUALTO || formula.getChildren().size() != 2) {
					continue;
				}
				for (int side = 0; side < 2; side++) {
					NodeFormulaTree variable = formula.getChildren().get(side);
					ResidentNodePointer pointer = pointer(formula.getChildren().get(1 - side));
					if (variable.getSubTypeNode() == EnumSubType.OVARIABLE && pointer != null
							&& reached.containsAll(java.util.Arrays.asList(pointer.getOrdinaryVariableArray()))) {
						more |= reached.add((OrdinaryVariable) variable.getNodeVariable());
					}
				}
			}
		}
		for (ContextNode condition : mfrag.getContextNodeList()) {
			if (condition.getFormulaTree() != null) {
				all.searched(condition.getFormulaTree(), values, reached, entities, isOpen, out);
			}
		}
		return values;
	}

	private void searched(NodeFormulaTree part, Map<OrdinaryVariable, String> values, Set<OrdinaryVariable> reached,
			java.util.function.Function<String, List<String>> entities, Map<Link, Boolean> isOpen, Set<Link> out) {
		ResidentNodePointer pointer = pointer(part);
		if (pointer != null && !reached.containsAll(java.util.Arrays.asList(pointer.getOrdinaryVariableArray()))) {
			List<List<String>> arguments = new ArrayList<List<String>>();
			arguments.add(Collections.<String>emptyList());
			for (OrdinaryVariable variable : pointer.getOrdinaryVariableArray()) {
				List<List<String>> longer = new ArrayList<List<String>>();
				for (List<String> before : arguments) {
					for (String entity : values.containsKey(variable) ? Collections.singletonList(values.get(variable)) : entities.apply(variable.getValueType().getName())) {
						List<String> one = new ArrayList<String>(before);
						one.add(entity);
						longer.add(one);
					}
				}
				arguments = longer;
			}
			for (List<String> each : arguments) {
				Link link = new Link(pointer.getResidentNode(), Collections.unmodifiableList(each), pointer.getOrdinaryVariableArray());
				if (isOpen.computeIfAbsent(link, one -> !isKnown(one)) && !isRuledOut(link, values)) {
					out.add(link);
				}
			}
		}
		for (NodeFormulaTree child : part.getChildren()) {
			searched(child, values, reached, entities, isOpen, out);
		}
	}

	/** Takes out the links that the node's own cases already count: they aren't searched. */
	static void removeCovered(Set<Link> open, MFrag mfrag, List<OVInstance> known, KnowledgeBase kb, int most) {
		if (open.isEmpty()) {
			return;
		}
		try {
			for (Case each : of(mfrag, known, Collections.<Link, Entity>emptyMap(), kb, most)) {
				open.removeAll(each.links.keySet());
			}
		} catch (TooManyException e) {
			return; // the node is refused for it later
		}
	}

	/** @return the node of a link that this part of a condition is, or null */
	static ResidentNodePointer pointer(NodeFormulaTree part) {
		if (part.getTypeNode() != EnumType.OPERAND || !(part.getNodeVariable() instanceof ResidentNodePointer)) {
			return null;
		}
		ResidentNodePointer pointer = (ResidentNodePointer) part.getNodeVariable();
		return pointer.getResidentNode() == null || pointer.getResidentNode().getTypeOfStates() != IResidentNode.OBJECT_ENTITY ? null : pointer;
	}

	private Link open(NodeFormulaTree formula, Map<OrdinaryVariable, String> values, Map<Link, Entity> links) {
		Link link = link(formula, values);
		if (link != null && !links.containsKey(link) && !isKnown(link)
				&& !link.node.getPossibleValueListIncludingEntityInstances().isEmpty()) { // without entities there is nothing it could be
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
		ResidentNodePointer pointer = pointer(part);
		if (pointer == null) {
			return null;
		}
		ResidentNode node = pointer.getResidentNode();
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

	/** @return whether a condition can't be true with this link's arguments, whatever the link is. Everything that the condition reads is observed */
	private boolean isRuledOut(Link link, Map<OrdinaryVariable, String> values) {
		Map<OrdinaryVariable, String> all = new HashMap<OrdinaryVariable, String>(values);
		for (int i = 0; i < link.arguments.size(); i++) {
			all.put(link.variables[i], link.arguments.get(i));
		}
		for (ContextNode condition : mfrag.getContextNodeList()) {
			Map<OrdinaryVariable, String> used = new LinkedHashMap<OrdinaryVariable, String>();
			if (condition.getFormulaTree() == null || !isObserved(condition.getFormulaTree(), all, used) || used.isEmpty()) {
				continue;
			}
			List<OVInstance> arguments = new ArrayList<OVInstance>();
			for (Map.Entry<OrdinaryVariable, String> each : used.entrySet()) {
				arguments.add(OVInstance.getInstance(each.getKey(), LiteralEntityInstance.getInstance(each.getValue(), each.getKey().getValueType())));
			}
			if (Boolean.FALSE.equals(kb.evaluateContextNodeFormula(condition, arguments))) {
				return true;
			}
		}
		return false;
	}

	/** @param used gets the variables of the formula */
	private boolean isObserved(NodeFormulaTree part, Map<OrdinaryVariable, String> values, Map<OrdinaryVariable, String> used) {
		List<OrdinaryVariable> variables = new ArrayList<OrdinaryVariable>();
		if (part.getNodeVariable() instanceof ResidentNodePointer) {
			ResidentNodePointer pointer = (ResidentNodePointer) part.getNodeVariable();
			variables.addAll(java.util.Arrays.asList(pointer.getOrdinaryVariableArray()));
			if (!values.keySet().containsAll(variables)) {
				return false;
			}
			List<OVInstance> arguments = new ArrayList<OVInstance>();
			for (int i = 0; i < variables.size(); i++) {
				OrdinaryVariable own = pointer.getResidentNode().getOrdinaryVariableList().get(i);
				arguments.add(OVInstance.getInstance(own, LiteralEntityInstance.getInstance(values.get(variables.get(i)), own.getValueType())));
			}
			StateLink state = kb.searchFinding(pointer.getResidentNode(), arguments);
			if (state == null || state.getState() instanceof SoftEvidenceEntity) {
				return false;
			}
		} else if (part.getNodeVariable() instanceof OrdinaryVariable) {
			variables.add((OrdinaryVariable) part.getNodeVariable());
		}
		for (OrdinaryVariable each : variables) {
			if (!values.containsKey(each)) {
				return false;
			}
			used.put(each, values.get(each));
		}
		for (NodeFormulaTree child : part.getChildren()) {
			if (!isObserved(child, values, used)) {
				return false;
			}
		}
		return true;
	}

	private boolean isKnown(Link link) {
		return finding(link) != null || several.contains(link);
	}

	/** @return the entity that a finding or the knowledge base's own reasoning gives the link, or null */
	private String finding(Link link) {
		if (!found.containsKey(link)) {
			List<OVInstance> arguments = new ArrayList<OVInstance>();
			List<OrdinaryVariable> variables = link.node.getOrdinaryVariableList();
			for (int i = 0; i < variables.size(); i++) {
				arguments.add(OVInstance.getInstance(variables.get(i), LiteralEntityInstance.getInstance(link.arguments.get(i), variables.get(i).getValueType())));
			}
			StateLink state = kb.searchFinding(link.node, arguments);
			// "probably A1" doesn't say what it is
			found.put(link, state == null ? concluded(link) : state.getState() instanceof SoftEvidenceEntity ? null : state.getState().getName());
		}
		return found.get(link);
	}

	/** An ontology's reasoner can know what a link is without a finding. It answers the condition that says what the variable is. */
	private String concluded(Link link) {
		for (ContextNode condition : mfrag.getContextNodeList()) {
			NodeFormulaTree formula = condition.getFormulaTree();
			if (formula == null || formula.getSubTypeNode() != EnumSubType.EQUALTO || formula.getChildren().size() != 2) {
				continue;
			}
			for (int side = 0; side < 2; side++) {
				NodeFormulaTree variable = formula.getChildren().get(side);
				ResidentNodePointer pointer = pointer(formula.getChildren().get(1 - side));
				if (variable.getSubTypeNode() != EnumSubType.OVARIABLE || pointer == null || pointer.getResidentNode() != link.node
						|| java.util.Arrays.asList(pointer.getOrdinaryVariableArray()).contains(variable.getNodeVariable())) {
					continue;
				}
				List<OVInstance> arguments = new ArrayList<OVInstance>();
				for (int i = 0; i < link.arguments.size(); i++) {
					OrdinaryVariable each = pointer.getOrdinaryVariableArray()[i];
					arguments.add(OVInstance.getInstance(each, LiteralEntityInstance.getInstance(link.arguments.get(i), each.getValueType())));
				}
				SearchResult result = kb.evaluateSearchContextNodeFormula(condition, arguments);
				if (result != null && result.getValuesResultList() != null && !result.getValuesResultList().isEmpty()) {
					if (result.getValuesResultList().size() > 1) {
						several.add(link); // the condition holds for each of them
						return null;
					}
					int place = java.util.Arrays.asList(result.getOrdinaryVariableSequence()).indexOf(variable.getNodeVariable());
					return place < 0 ? null : result.getValuesResultList().get(0)[place];
				}
			}
		}
		return null;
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
