package unbbayes.prs.mebn.ssbn;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * The unknown links that a node leaves out, because a condition would have to search for them (#4183), if the node's table matters to the question.
 * <p>
 * The network lacks the arcs from what was left out, so an observed node can look irrelevant, and pruning takes it away though it says something about
 * the question. So this runs before pruning, on a graph that has these arcs too. A parent that isn't in the network has one node for all its entities
 * there. That can only connect more, so no link that matters is missed.
 */
final class LeftOutLinks {

	private final SSBN ssbn;
	private final KnowledgeBase kb;
	/** the links that each node leaves out */
	private final Map<SimpleSSBNNode, Set<LinkCases.Link>> links = new LinkedHashMap<SimpleSSBNNode, Set<LinkCases.Link>>();
	/** a node of the network is a SimpleSSBNNode, and one that isn't there a ResidentNode */
	private final Map<Object, Set<Object>> parents = new IdentityHashMap<Object, Set<Object>>();
	private final Map<Object, Set<Object>> children = new IdentityHashMap<Object, Set<Object>>();
	private final Map<ResidentNode, List<SimpleSSBNNode>> built = new IdentityHashMap<ResidentNode, List<SimpleSSBNNode>>();

	private LeftOutLinks(SSBN ssbn, KnowledgeBase kb) {
		this.ssbn = ssbn;
		this.kb = kb;
	}

	/** @param ssbn the network before pruning */
	static Set<LinkCases.Link> of(SSBN ssbn, KnowledgeBase kb) {
		return new LeftOutLinks(ssbn, kb).find();
	}

	private Set<LinkCases.Link> find() {
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			built.computeIfAbsent(node.getResidentNode(), key -> new ArrayList<SimpleSSBNNode>()).add(node);
			for (SimpleSSBNNode parent : node.getParents()) {
				arc(parent, node);
			}
		}
		Map<LinkCases.Link, Boolean> isOpen = new HashMap<LinkCases.Link, Boolean>();
		Map<String, List<String>> entities = new HashMap<String, List<String>>();
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			ssbn.stopIfCancelled();
			if (node.getSearch() != null) {
				continue; // nothing was left out
			}
			List<OVInstance> arguments = new ArrayList<OVInstance>();
			for (int i = 0; i < node.getOvArray().length; i++) {
				arguments.add(OVInstance.getInstance(node.getOvArray()[i], node.getEntityArray()[i]));
			}
			Set<LinkCases.Link> own = new LinkedHashSet<LinkCases.Link>();
			Map<OrdinaryVariable, String> known = LinkCases.searched(node.getResidentNode().getMFrag(), arguments, kb,
					type -> entities.computeIfAbsent(type, kb::getEntityByType), isOpen, own);
			LinkCases.removeCovered(own, node.getResidentNode().getMFrag(), arguments, kb, BuilderStructureImpl.MAX_LINK_CASES);
			if (own.isEmpty()) {
				continue;
			}
			links.put(node, own);
			Map<ResidentNode, Set<List<OrdinaryVariable>>> missing = parentsInModel(node.getResidentNode());
			for (LinkCases.Link link : own) {
				Map<OrdinaryVariable, String> values = new HashMap<OrdinaryVariable, String>(known);
				for (int i = 0; i < link.variables.length; i++) {
					values.put(link.variables[i], link.arguments.get(i));
				}
				for (Map.Entry<ResidentNode, Set<List<OrdinaryVariable>>> parent : missing.entrySet()) {
					for (List<OrdinaryVariable> variables : parent.getValue()) {
						add(parent.getKey(), variables, values, node);
					}
				}
			}
		}
		Set<LinkCases.Link> out = new LinkedHashSet<LinkCases.Link>();
		if (!links.isEmpty()) {
			Set<Object> matter = tablesThatMatter();
			for (Map.Entry<SimpleSSBNNode, Set<LinkCases.Link>> each : links.entrySet()) {
				if (matter.contains(each.getKey())) {
					out.addAll(each.getValue());
				}
			}
		}
		return out;
	}

	private void arc(Object parent, Object child) {
		parents.computeIfAbsent(child, key -> identitySet()).add(parent);
		children.computeIfAbsent(parent, key -> identitySet()).add(child);
	}

	private static Set<Object> identitySet() {
		return Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
	}

	/** Adds the arcs from the parents with these entities; a variable without a value stands for each entity. */
	private void add(ResidentNode parent, List<OrdinaryVariable> variables, Map<OrdinaryVariable, String> values, SimpleSSBNNode child) {
		boolean isThere = false;
		for (SimpleSSBNNode each : built.getOrDefault(parent, Collections.<SimpleSSBNNode>emptyList())) {
			boolean fits = true;
			for (int i = 0; i < variables.size(); i++) {
				String value = values.get(variables.get(i));
				fits &= value == null || value.equalsIgnoreCase(each.getEntityArray()[i].getInstanceName()); // a knowledge base can write it in another case
			}
			if (fits) {
				arc(each, child);
				isThere = true;
			}
		}
		if (!isThere || !values.keySet().containsAll(variables)) {
			arc(notBuilt(parent), child);
		}
	}

	/** @return the node that stands for all entities of a node that aren't in the network, with everything that could be above it */
	private Object notBuilt(ResidentNode node) {
		if (!parents.containsKey(node)) {
			parents.put(node, identitySet());
			for (ResidentNode parent : parentsInModel(node).keySet()) {
				for (SimpleSSBNNode each : built.getOrDefault(parent, Collections.<SimpleSSBNNode>emptyList())) {
					arc(each, node);
				}
				arc(notBuilt(parent), node);
			}
		}
		return node;
	}

	/** @return the parents and the links of the MFrag's conditions, each with the variables that it has in the MFrag */
	private static Map<ResidentNode, Set<List<OrdinaryVariable>>> parentsInModel(ResidentNode node) {
		Map<ResidentNode, Set<List<OrdinaryVariable>>> out = new LinkedHashMap<ResidentNode, Set<List<OrdinaryVariable>>>();
		for (ResidentNode parent : node.getResidentNodeFatherList()) {
			out.computeIfAbsent(parent, key -> new HashSet<List<OrdinaryVariable>>()).add(parent.getOrdinaryVariableList());
		}
		for (InputNode input : node.getParentInputNodesList()) {
			add(input.getResidentNodePointer(), out);
		}
		for (ContextNode condition : node.getMFrag().getContextNodeList()) {
			if (condition.getFormulaTree() != null) {
				links(condition.getFormulaTree(), out);
			}
		}
		return out;
	}

	private static void links(NodeFormulaTree part, Map<ResidentNode, Set<List<OrdinaryVariable>>> out) {
		add(LinkCases.pointer(part), out);
		for (NodeFormulaTree child : part.getChildren()) {
			links(child, out);
		}
	}

	private static void add(ResidentNodePointer pointer, Map<ResidentNode, Set<List<OrdinaryVariable>>> out) {
		if (pointer != null && pointer.getResidentNode() != null) {
			out.computeIfAbsent(pointer.getResidentNode(), key -> new HashSet<List<OrdinaryVariable>>()).add(Arrays.asList(pointer.getOrdinaryVariableArray()));
		}
	}

	/**
	 * A node's table matters if a parent of its own, which only that node has, would be d-connected to the question.
	 * @return the nodes whose table matters
	 */
	private Set<Object> tablesThatMatter() {
		Set<Object> known = identitySet(), aboveFinding = identitySet();
		Deque<Object> open = new ArrayDeque<Object>();
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			if (node.isFinding()) {
				open.add(node);
				if (!(node.getState() instanceof SoftEvidenceEntity)) {
					known.add(node);
				}
			}
		}
		while (!open.isEmpty()) {
			Object node = open.pop();
			if (aboveFinding.add(node)) {
				open.addAll(around(parents, node));
			}
		}
		Set<Object> matter = identitySet(), down = identitySet(); // reached so that the way goes on to the parents, or to the children
		Deque<Object> toParents = new ArrayDeque<Object>(), toChildren = new ArrayDeque<Object>();
		for (Query query : ssbn.getQueryList()) {
			if (query.getSSBNNode() != null) {
				reachFromBelow(query.getSSBNNode(), known, matter, down, toParents, toChildren);
			}
		}
		while (!toParents.isEmpty() || !toChildren.isEmpty()) {
			if (!toParents.isEmpty()) {
				for (Object parent : around(parents, toParents.pop())) {
					reachFromBelow(parent, known, matter, down, toParents, toChildren);
				}
				continue;
			}
			for (Object child : around(children, toChildren.pop())) {
				if (aboveFinding.contains(child) && matter.add(child)) { // two parents of an observed node say something about each other
					toParents.add(child);
				}
				if (!known.contains(child) && down.add(child)) {
					toChildren.add(child);
				}
			}
		}
		return matter;
	}

	private static void reachFromBelow(Object node, Set<Object> known, Set<Object> up, Set<Object> down, Deque<Object> toParents, Deque<Object> toChildren) {
		if (known.contains(node)) {
			return;
		}
		if (up.add(node)) {
			toParents.add(node);
		}
		if (down.add(node)) {
			toChildren.add(node);
		}
	}

	private static Collection<Object> around(Map<Object, Set<Object>> arcs, Object node) {
		return arcs.getOrDefault(node, Collections.<Object>emptySet());
	}
}
