package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SelectionSnapshot;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NodeDistribution;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.ParentReference;

/**
 * What the actions and the network window (#3483) need to know about nodes whose table is calculated from a distribution
 * (#2803): what they refuse, and how the tables follow each change. In a network without such a node, nothing here does anything.
 * <p>
 * <b>Not yet public API:</b> only the actions and the network window use it, and it changes with them. Code that changes a
 * network without this, for example a plug-in that calls the network window's controller, has to bring the tables up to date
 * itself, with {@link NumericEdit}.
 */
public final class NumericNodes {

	private NumericNodes() {
	}

	/** @return the node's distribution with its bins, or null for an ordinary node */
	static NumericPart part(Node node) {
		return node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
	}

	/** @return whether the node is a number, so that its states are bins */
	public static boolean isNumber(Node node) {
		return part(node) != null && part(node).isNumeric();
	}

	/** @return whether this state is a bin of a number with more than one value in it */
	static boolean isWideBin(Node node, String state) {
		int bin = NetworkSession.states(node).indexOf(state);
		if (!isNumber(node) || bin < 0) {
			return false;
		}
		BinEdges edges = part(node).getEdges();
		return !part(node).getType().isWhole() || edges.getEdge(bin + 1) - edges.getEdge(bin) > 1;
	}

	/** @return whether the node's table is calculated from a distribution */
	public static boolean isCalculated(Node node) {
		return part(node) != null;
	}

	/** @return whether the child's table is calculated from a distribution that uses this parent */
	public static boolean uses(Node child, Node parent) {
		return part(child) != null && part(child).getDistribution().getParents().contains(new ParentReference(parent.getName(), null));
	}

	/** @return whether the network has a node whose table is calculated */
	public static boolean anyIn(Network network) {
		for (Node node : network.getNodes()) {
			if (part(node) != null) {
				return true;
			}
		}
		return false;
	}

	/** Adds what a node's table is calculated from to a description of the node; nothing for an ordinary node. */
	static void describe(Node node, JSONObject to) {
		NumericPart part = part(node);
		if (part == null) {
			return;
		}
		to.put("distribution", part.getDistribution().toString());
		if (part.isNumeric()) {
			JSONObject number = new JSONObject().put("type", part.getType().toString()).put("bins", part.getWantedBins());
			if (part.getType().getUnit() != null) {
				number.put("unit", part.getType().getUnit());
			}
			if (!part.getUserEdges().isEmpty()) {
				number.put("edges", new JSONArray(part.getUserEdges()));
			}
			to.put("number", number);
		}
	}

	/** @return the states of every number: its bins */
	static Map<Node, List<String>> bins(ProbabilisticNetwork network) {
		Map<Node, List<String>> bins = new IdentityHashMap<Node, List<String>>();
		for (Node node : network.getNodes()) {
			if (isNumber(node)) {
				bins.put(node, NetworkSession.states(node));
			}
		}
		return bins;
	}

	/**
	 * An inverse writes tables by the names of the parents' states, so it can't work once the bins have moved. They can when a
	 * node loses the child whose hand-written table held them.
	 * @param before {@link #bins} before the action
	 * @return the inverse, or null if a number that is still there has other bins now
	 */
	static JSONObject inverseIfSameBins(JSONObject inverse, Map<Node, List<String>> before, ProbabilisticNetwork network) {
		for (Map.Entry<Node, List<String>> now : bins(network).entrySet()) {
			if (!now.getValue().equals(before.get(now.getKey()))) {
				return null;
			}
		}
		return inverse;
	}

	/**
	 * Refuses a network with a number, for an answer that has no label <i>exact</i> or <i>approximate</i>.
	 * @param what what can't be done, as the start of a sentence
	 */
	static void requireNoNumber(Network network, String what) throws ActionException {
		Node number = findNumber(network);
		if (number != null) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE, what + " a network with a number, and " + number.getName()
					+ " is one", "query answers with the tables as they are.");
		}
	}

	/** @return the first node that is a number, to be named in a refusal, or null if there is none */
	public static Node findNumber(Network network) {
		for (Node node : network.getNodes()) {
			if (isNumber(node)) {
				return node;
			}
		}
		return null;
	}

	/** Refuses to write numbers into a table that is calculated. */
	static void requireTableByHand(Node node) throws ActionException {
		if (part(node) != null) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE, "the table of " + node.getName()
					+ " is calculated from its distribution, " + part(node).getDistribution() + ", so it can't be set by hand",
					"set_distribution changes the distribution.");
		}
	}

	/** Refuses to edit the states of a number: they are its bins. */
	static void requireOwnStates(Node node) throws ActionException {
		if (isNumber(node)) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE, node.getName()
					+ " is a number: its states are its bins, " + part(node).getEdges() + ", so they can't be edited");
		}
	}

	/** Refuses to take a parent away from children whose distribution uses it. */
	static void requireUnused(Node parent, List<Node> children) throws ActionException {
		for (Node child : children) {
			if (uses(child, parent)) {
				throw new ActionException(ActionException.UNSUPPORTED_NODE, "the distribution of " + child.getName() + " uses "
						+ parent.getName() + ": " + part(child).getDistribution(),
						"Remove " + child.getName() + " first, or give it another distribution.");
			}
		}
	}

	/** @return the children's distributions with a new name for this parent; call it after the node was renamed */
	static Map<ProbabilisticNode, NumericPart> renamed(Node parent, String oldName) {
		return parent.getName().equals(oldName) ? Collections.<ProbabilisticNode, NumericPart>emptyMap()
				: children(parent, oldName, Collections.<String, String>emptyMap());
	}

	/** @return the distributions of the node and its children with new names for its states, matched by position */
	static Map<ProbabilisticNode, NumericPart> renamedStates(Node node, List<String> before, List<String> after) {
		Map<String, String> names = new HashMap<String, String>();
		for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
			if (!before.get(i).equals(after.get(i))) {
				names.put(before.get(i), after.get(i));
			}
		}
		if (names.isEmpty()) {
			return Collections.emptyMap();
		}
		Map<ProbabilisticNode, NumericPart> parts = children(node, node.getName(), names);
		if (part(node) != null) {
			parts.put((ProbabilisticNode) node, part(node).withDistribution(part(node).getDistribution().withOwnStates(names)));
		}
		return parts;
	}

	/** Two states of a node have the same name now, so that a distribution can't tell them apart. */
	public static final class SameStateNamesException extends NumericModelException {
		private static final long serialVersionUID = 1L;

		private final String user;
		private final String node;

		SameStateNamesException(Node user, Node node) {
			super(user.getName() + ": " + node.getName() + " has two states with the same name.");
			this.user = user.getName();
			this.node = node.getName();
		}

		/** @return the node with the distribution; it can be the one with the states */
		public String getUser() {
			return user;
		}

		/** @return the node with the states */
		public String getNode() {
			return node;
		}
	}

	/**
	 * What follows from an edit of one node's name or states that didn't go through an action.
	 * @param oldName the name before the edit
	 * @param oldStates the states before the edit
	 * @return the distributions that name the node or its states, with the new names
	 * @throws NumericModelException if two states have the same name now, so that a distribution can't tell them apart
	 */
	public static Map<ProbabilisticNode, NumericPart> edited(Node node, String oldName, List<String> oldStates) {
		if (!node.getName().equals(oldName)) {
			return renamed(node, oldName);
		}
		List<String> states = NetworkSession.states(node);
		if (isNumber(node) || states.equals(oldStates)) {
			return Collections.emptyMap();
		}
		if (new HashSet<String>(states).size() < states.size()) {
			List<Node> users = new ArrayList<Node>(node.getChildren());
			users.add(0, node);
			for (Node user : users) {
				if (user == node ? part(node) != null : uses(user, node)) {
					throw new SameStateNamesException(user, node);
				}
			}
		}
		return renamedStates(node, oldStates, states);
	}

	private static Map<ProbabilisticNode, NumericPart> children(Node parent, String oldName, Map<String, String> states) {
		Map<ProbabilisticNode, NumericPart> parts = new IdentityHashMap<ProbabilisticNode, NumericPart>();
		for (Node child : parent.getChildren()) {
			if (part(child) != null) {
				parts.put((ProbabilisticNode) child,
						part(child).withDistribution(part(child).getDistribution().renamed(oldName, parent.getName(), states)));
			}
		}
		return parts;
	}

	/**
	 * What a pasted node's table is calculated from: the copied distribution, with the names that its parents and the states have
	 * where it is pasted.
	 * @param copied the node as it was copied, with a numeric part
	 * @param copy the pasted node
	 * @param parents the node that each of the copied node's parents became, in the same order; null for one that isn't linked
	 */
	public static NumericPart pasted(SelectionSnapshot.Entry copied, Node copy, List<Node> parents) {
		NodeDistribution distribution = copied.getNumericPart().getDistribution();
		// one parent can get the name that another one had, so all of them first get a name that nobody has
		for (int i = 0; i < parents.size(); i++) {
			if (parents.get(i) != null) {
				distribution = distribution.renamed(copied.getParentNames().get(i), "\0" + i,
						newNames(copied.getParentStates().get(i), parents.get(i)));
			}
		}
		for (int i = 0; i < parents.size(); i++) {
			if (parents.get(i) != null) {
				distribution = distribution.renamed("\0" + i, parents.get(i).getName(), Collections.<String, String>emptyMap());
			}
		}
		if (!copied.getNumericPart().isNumeric()) {
			distribution = distribution.withOwnStates(newNames(copied.getStates(), copy));
		}
		return copied.getNumericPart().withDistribution(distribution);
	}

	/** @return the states that have another name now, matched by position; none if their number changed */
	public static Map<String, String> newNames(List<String> before, Node node) {
		List<String> now = NetworkSession.states(node);
		Map<String, String> names = new HashMap<String, String>();
		for (int i = 0; now.size() == before.size() && !isNumber(node) && i < now.size(); i++) {
			if (!now.get(i).equals(before.get(i))) {
				names.put(before.get(i), now.get(i));
			}
		}
		return names;
	}

	/**
	 * Brings the calculated tables up to date after an edit, in the same undo step.
	 * @param edit what was changed already; it is undone if the tables can't follow
	 * @param parts nodes that get another distribution with it
	 * @return the step to record: the edit alone if no table changed
	 */
	static UndoableEdit follow(NetworkSession session, UndoableEdit edit, Map<ProbabilisticNode, NumericPart> parts)
			throws ActionException {
		ProbabilisticNetwork network = session.getNetwork();
		if (edit == null || network == null || parts.isEmpty() && !anyIn(network)) {
			return edit;
		}
		Map<Node, List<String>> before = bins(network);
		parts.keySet().forEach(node -> before.put(node, NetworkSession.states(node)));
		Map<Node, Provenance> sources = new IdentityHashMap<Node, Provenance>();
		for (Node node : network.getNodes()) {
			CptLayout layout = part(node) == null && !parts.containsKey(node) ? Provenance.layoutOrNull(node) : null;
			if (layout != null && session.provenance(layout) != null) {
				sources.put(node, session.provenance(layout));
			}
		}
		UndoableEdit step;
		try {
			step = follow(network, edit, parts, session.refreshHook());
		} catch (NumericModelException e) {
			throw new ActionException(ActionException.INVALID_TABLE, e.getMessage(), "Nothing was changed.", e);
		}
		Set<Node> moved = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		for (Map.Entry<Node, List<String>> each : before.entrySet()) {
			Node node = each.getKey();
			int states = node.getStatesSize();
			// the text of a distribution brings edges of its own, also to the numbers above it
			if (isNumber(node) && states > session.getMaxStates() && states > each.getValue().size()) {
				step.undo();
				throw new ActionException(ActionException.TOO_LARGE, node.getName() + " would have " + states
						+ " bins; the limit here is " + session.getMaxStates(),
						"Nothing was changed. Use fewer limits, or fewer intervals in bins { ... }.");
			}
			if (!each.getValue().equals(NetworkSession.states(node))) {
				moved.add(node);
			}
		}
		step = keepSources(session, step, sources, moved);
		List<Node> calculated = new ArrayList<Node>();
		for (Node node : network.getNodes()) {
			if (part(node) != null) {
				calculated.add(node);
			}
		}
		calculated.forEach(session::markTableSet); // nobody has to fill it in
		return step;
	}

	/** A typed table whose bins moved says the same for all of them, so its numbers are still from the same source. */
	private static UndoableEdit keepSources(NetworkSession session, UndoableEdit step, Map<Node, Provenance> sources, Set<Node> moved) {
		List<UndoableEdit> edits = new ArrayList<UndoableEdit>();
		edits.add(step);
		for (Map.Entry<Node, Provenance> each : sources.entrySet()) {
			Node node = each.getKey();
			CptLayout layout = Provenance.layoutOrNull(node);
			if (layout == null || node.getParents().stream().noneMatch(moved::contains)) {
				continue;
			}
			Provenance now = each.getValue().withoutStatesOf(layout, moved, () -> session.addNote("Removed the sources of single rows of "
					+ node.getName() + "'s table, because the bins above it changed."));
			session.putProvenance(node, now);
			edits.add(new Provenance.Edit(session, node, each.getValue(), now, step.getPresentationName()));
		}
		return edits.size() == 1 ? step : together(step.getPresentationName(), edits);
	}

	/**
	 * As {@link #follow(NetworkSession, UndoableEdit, Map)}, for a caller without a session, such as the network window.
	 * @param refresh run after each undo and redo; may be null
	 * @throws NumericModelException if the tables can't follow; then the edit is undone already
	 */
	public static UndoableEdit follow(Network network, UndoableEdit edit, Map<ProbabilisticNode, NumericPart> parts, Runnable refresh) {
		if (parts.isEmpty() && !anyIn(network)) {
			return edit;
		}
		NumericEdit tables;
		try {
			tables = NumericEdit.change(network, parts, edit.getPresentationName(), refresh);
		} catch (NumericModelException e) {
			edit.undo();
			throw e;
		}
		if (tables == null) {
			return edit;
		}
		return together(edit.getPresentationName(), Arrays.asList(edit, tables)); // the tables last, so that they are undone first
	}

	/** @return one step with this name; its edits are undone from the last to the first */
	public static UndoableEdit together(String name, List<? extends UndoableEdit> edits) {
		CompoundEdit all = new CompoundEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return name;
			}
		};
		edits.forEach(all::addEdit);
		all.end();
		return all;
	}
}
