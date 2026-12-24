package unbbayes.actions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.undo.HierarchyEdit;
import unbbayes.prs.undo.NodeColorEdit;
import unbbayes.prs.undo.NodeEdit;
import unbbayes.prs.undo.NodeGroupEdit;
import unbbayes.prs.undo.NodePositionEdit;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.NodeGroupSnapshot;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Actions that change the network's structure (issue #486): {@code add_node},
 * {@code remove_node}, {@code rename_node}, {@code set_states}, {@code add_edge} and
 * {@code remove_edge}. Each records the same undoable edit the editor records for the same
 * change (ADR-002).
 * <p>
 * Only chance nodes can be added or edited for now (decision 6 of the LLM plan: small
 * Bayesian networks first); networks opened from a file may also hold decision and utility
 * nodes, which describe_network lists.
 */
public final class StructureActions {

	private StructureActions() {
	}

	/** Every action of this class, in the order a reference page lists them. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new AddNode());
		ret.add(new RemoveNode());
		ret.add(new RenameNode());
		ret.add(new SetStates());
		ret.add(new AddEdge());
		ret.add(new RemoveEdge());
		ret.add(new MoveNode());
		ret.add(new LayoutNetwork());
		ret.add(new SetExplanation());
		ret.add(new HierarchyActions.SetHierarchy());
		ret.add(new SetNodeColor());
		return ret;
	}

	/** The undo step names, in the user's language. */
	static final ResourceBundle RESOURCES = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.actions.resources.ActionResources.class.getName());

	/**
	 * Distance between automatically placed nodes, in canvas pixels: across, a belief card's width
	 * ({@link unbbayes.prs.NodeCardSize#MIN_WIDTH}) and a gap, so two cards never overlap once the network compiles
	 * (they did at 160, #1843); down, a card of up to eight states and a gap.
	 */
	static final int GRID_X = unbbayes.prs.NodeCardSize.MIN_WIDTH + 50;
	static final int GRID_Y = unbbayes.prs.NodeCardSize.height(8) + 40;

	/**
	 * Checks a list of state names: at least two, no repeats, no double quotes (which the
	 * .net format cannot hold), within the session's limit.
	 */
	static void checkStates(NetworkSession session, String node, List<String> states) throws ActionException {
		if (states.size() < 2) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, node + " needs at least two states",
					"Give the states as a list, e.g. [\"yes\", \"no\"].");
		}
		if (states.size() > session.getMaxStates()) {
			throw new ActionException(ActionException.TOO_LARGE,
					node + " would have " + states.size() + " states; the limit here is " + session.getMaxStates());
		}
		Set<String> seen = new HashSet<String>();
		for (String state : states) {
			if (state.indexOf('"') >= 0 || state.length() > 64 || !state.trim().equals(state)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "\"" + state + "\" is not a valid state name",
						"Use at most 64 characters, no double quotes, and no spaces at either end.");
			}
			if (!seen.add(state)) {
				throw new ActionException(ActionException.DUPLICATE_NAME, node + " lists the state " + state + " twice");
			}
		}
	}

	/**
	 * The node, which must be of one of {@code types} ("chance", "decision", "utility"), or
	 * {@link ActionException#UNSUPPORTED_NODE} saying what {@code action} works on.
	 */
	static Node nodeOf(NetworkSession session, String name, String action, String... types) throws ActionException {
		Node node = session.node(name);
		String type = NetworkSession.typeOf(node);
		for (String t : types) {
			if (t.equals(type)) {
				return node;
			}
		}
		throw new ActionException(ActionException.UNSUPPORTED_NODE,
				name + " is a " + type + " node; " + action + " works on " + String.join(" and ", types) + " nodes");
	}

	/** Like {@link #chanceNode}, for an action that changes the node: a continuous node is refused as read-only (#1208). */
	static ProbabilisticNode editableChanceNode(NetworkSession session, String name, String action) throws ActionException {
		ContinuousNodes.requireEditable(session.node(name), action);
		return chanceNode(session, name);
	}

	/** True for the nodes that have a table: chance and utility nodes (#908). */
	static boolean hasTable(Node node) {
		String type = NetworkSession.typeOf(node);
		return "chance".equals(type) || "utility".equals(type);
	}

	/** The node, which must be a chance node, or {@link ActionException#UNSUPPORTED_NODE}. */
	static ProbabilisticNode chanceNode(NetworkSession session, String name) throws ActionException {
		Node node = session.node(name);
		if (!"chance".equals(NetworkSession.typeOf(node))) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE,
					name + " is a " + NetworkSession.typeOf(node) + " node; this action works on chance nodes only for now");
		}
		return (ProbabilisticNode) node;
	}

	/** The arc from {@code from} to {@code to}, in that direction, or null. */
	static Edge edge(ProbabilisticNetwork net, Node from, Node to) {
		for (Edge edge : net.getEdges()) {
			if (edge.getOriginNode() == from && edge.getDestinationNode() == to) {
				return edge;
			}
		}
		return null;
	}

	/** True if {@code to} can be reached from {@code from} along arcs. */
	static boolean reaches(Node from, Node to) {
		Set<Node> seen = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		Deque<Node> todo = new ArrayDeque<Node>();
		todo.add(from);
		while (!todo.isEmpty()) {
			Node node = todo.pop();
			if (node == to) {
				return true;
			}
			if (seen.add(node)) {
				todo.addAll(node.getChildren());
			}
		}
		return false;
	}

	/** {@code add_node}. */
	static final class AddNode extends AbstractAction {
		AddNode() {
			super("add_node",
					"Adds a node: by default a chance node (a random variable) with the given states, "
							+ "whose table starts uniform and is flagged as a default until set_cpt sets it; "
							+ "never leave a default table in a model the user relies on, ask them for the "
							+ "numbers. For an influence diagram, type 'decision' adds a decision whose states "
							+ "are its options (no table), and type 'utility' adds a utility node (no states; "
							+ "its table, one utility per combination of its parents, starts at 0 and is set "
							+ "with set_cpt). Add the node's parents afterwards with add_edge.",
					Schema.object()
							.required("name", Schema.string(
									"The node's name: letters, digits and _, starting with a letter (e.g. Has_Fever)"))
							.optional("states", Schema.strings("Its states (a decision's options), at least two, "
									+ "e.g. [\"yes\", \"no\"]; required except for a utility node"))
							.optional("type", Schema.string("chance (the default), decision or utility"))
							.optional("description", Schema.string("A readable label or explanation"))
							.optional("x", Schema.number("Position on the canvas, in pixels; placed automatically if omitted"))
							.optional("y", Schema.number("Position on the canvas, in pixels")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			String name = args.string("name");
			NetworkActions.checkName("node", name);
			if (net.getNode(name) != null) {
				throw new ActionException(ActionException.DUPLICATE_NAME, "there is already a node named " + name,
						"Pick another name, or edit the existing node with set_states.");
			}
			String type = args.optString("type");
			type = type == null ? "chance" : type;
			if (!"chance".equals(type) && !"decision".equals(type) && !"utility".equals(type)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "\"" + type + "\" is not a node type",
						"Use chance, decision or utility.");
			}
			List<String> states;
			if ("utility".equals(type)) {
				if (args.has("states")) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, "a utility node has no states",
							"Leave 'states' out; give its parents with add_edge and its utilities with set_cpt.");
				}
				states = Collections.emptyList();
			} else {
				states = args.strings("states");
				checkStates(session, name, states);
			}
			if (net.getNodeCount() >= session.getMaxNodes()) {
				throw new ActionException(ActionException.TOO_LARGE,
						"the network already has " + net.getNodeCount() + " nodes, the limit here");
			}
			String description = args.optString("description");
			HierarchyActions.checkNotAFolder(net, name, null);
			HierarchyActions.checkNotAFolder(net, description, null);

			// as SENController's insertProbabilisticNode, insertDecisionNode and insertUtilityNode
			Node node = "decision".equals(type) ? new DecisionNode()
					: "utility".equals(type) ? new UtilityNode() : new ProbabilisticNode();
			node.setName(name);
			node.setDescription(description == null ? name : description);
			for (String state : states) {
				node.appendState(state);
			}
			if (!"decision".equals(type)) {
				// the table's first variable is the node itself
				PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
				table.addVariable(node);
			}
			double[] position = position(net, args);
			node.setPosition(position[0], position[1]);
			net.addNode(node);
			if (hasTable(node)) {
				new CptLayout(node).setUniform();
				session.markDefaultTable(node);
			}

			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.singletonList(node),
					Collections.<Edge>emptyList());
			session.record(new NodeGroupEdit(snapshot, net, false, RESOURCES.getString("addNodeEdit"),
					session.refreshHook()));
			JSONObject data = new JSONObject().put("name", name).put("type", type)
					.put("states", new JSONArray(NetworkSession.states(node))).put("x", position[0])
					.put("y", position[1]).put("defaultTable", hasTable(node));
			String summary = "decision".equals(type)
					? "Added decision " + name + " with options " + String.join(", ", states) + "."
					: "utility".equals(type)
							? "Added utility node " + name + "; its utilities are 0 until set_cpt sets them."
							: "Added node " + name + " with states " + String.join(", ", states)
									+ "; its table is uniform until set_cpt sets it.";
			return ok(summary, data, true)
							.withInverse("remove_node", new JSONObject().put("name", name));
		}

		/** The position given, or the first free cell of a grid, left to right, top to bottom. */
		private static double[] position(ProbabilisticNetwork net, Args args) throws ActionException {
			if (args.has("x") || args.has("y")) {
				return new double[] { args.optNumber("x", 100), args.optNumber("y", 100) };
			}
			for (int cell = 0;; cell++) {
				double x = 100 + GRID_X * (cell % 5);
				double y = 80 + GRID_Y * (cell / 5);
				boolean free = true;
				for (Node other : net.getNodes()) {
					free &= Math.abs(other.getPosition().getX() - x) > GRID_X / 2
							|| Math.abs(other.getPosition().getY() - y) > GRID_Y / 2;
				}
				if (free) {
					return new double[] { x, y };
				}
			}
		}
	}

	/** {@code remove_node}. */
	static final class RemoveNode extends AbstractAction {
		RemoveNode() {
			super("remove_node",
					"Removes a node and every arc touching it. Its children lose it as a parent (their "
							+ "tables shrink). Evidence on it is removed. Undo puts it all back, the evidence and "
							+ "the default-table flag included.",
					Schema.object().required("name", Schema.string("The node to remove")), false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			Node node = session.node(args.string("name"));
			ContinuousNodes.requireEditable(node, "remove_node");
			ContinuousNodes.requireNoContinuousChild(node, "remove_node");
			NumericNodes.requireUnused(node, node.getChildren());
			List<String> children = NetworkSession.names(node.getChildren());
			// the inverse needs the node, its arcs and the tables as they are now (#1209)
			Map<Node, List<String>> bins = NumericNodes.bins(net);
			JSONObject inverse = Inverses.forRemoveNode(node);
			NodeHierarchy hierarchy = HierarchyEdit.capture(net);
			HierarchyActions.forget(net, node);
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.singletonList(node),
					Collections.<Edge>emptyList());
			snapshot.removeFrom(net);
			for (Node child : new ArrayList<Node>(net.getNodes())) {
				if (children.contains(child.getName()) && hasTable(child)) {
					new CptLayout(child).repairRows();
				}
			}
			// the node keeps its default flag while it is out of the network (nodesWithDefaultTables
			// lists only nodes in it), so undo brings it back flagged as it was (#810)
			session.record(HierarchyActions.withHierarchy(session, net, new NodeGroupEdit(snapshot, net, true,
					RESOURCES.getString("removeNodeEdit"), session.refreshHook()), hierarchy,
					RESOURCES.getString("removeNodeEdit")));
			List<String> notes = session.pruneEvidence();
			JSONObject data = new JSONObject().put("removed", node.getName())
					.put("childrenChanged", new JSONArray(children)).put("notes", new JSONArray(notes));
			ActionResult result = ok("Removed node " + node.getName()
					+ (children.isEmpty() ? "." : "; the tables of " + children + " no longer depend on it.")
					+ (notes.isEmpty() ? "" : " " + String.join(" ", notes)), data, true);
			inverse = NumericNodes.inverseIfSameBins(inverse, bins, net);
			return inverse == null ? result : result.withInverse("batch", inverse);
		}
	}

	/** The arguments that rename a node back; the description is left out if it was null. */
	private static JSONObject renameBack(String newName, String oldName, String oldDescription) {
		JSONObject back = new JSONObject().put("name", newName).put("new_name", oldName);
		if (oldDescription != null) {
			back.put("description", oldDescription);
		}
		return back;
	}

	/** {@code rename_node}. */
	static final class RenameNode extends AbstractAction {
		RenameNode() {
			super("rename_node",
					"Renames a node, and optionally sets its description. Arcs, tables and evidence "
							+ "follow the node.",
					Schema.object().required("name", Schema.string("The node's current name"))
							.required("new_name", Schema.string("The new name: letters, digits and _"))
							.optional("description", Schema.string("A new readable label or explanation")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			Node node = session.node(args.string("name"));
			ContinuousNodes.requireEditable(node, "rename_node");
			String oldName = node.getName();
			String newName = args.string("new_name");
			NetworkActions.checkName("node", newName);
			Node other = net.getNode(newName);
			if (other != null && other != node) {
				throw new ActionException(ActionException.DUPLICATE_NAME, "there is already a node named " + newName);
			}
			String description = args.optString("description");
			String oldDescription = node.getDescription();
			HierarchyActions.checkNotAFolder(net, newName, oldName);
			HierarchyActions.checkNotAFolder(net, description, oldDescription);
			NodeEdit.State before = NodeEdit.capture(net, node);
			NodeHierarchy hierarchy = HierarchyEdit.capture(net);
			node.setName(newName);
			if (description != null) {
				node.setDescription(description);
			} else if (oldName.equals(node.getDescription())) {
				// the description was just the name (the editor's default): keep it in step
				node.setDescription(newName);
			}
			// a node keeps its folder when its description changes (#969)
			HierarchyActions.relabel(net, node, oldDescription);
			javax.swing.undo.UndoableEdit edit = HierarchyActions.withHierarchy(session, net, NodeEdit.between(before,
					RESOURCES.getString("renameNodeEdit"), null, session.refreshHook()), hierarchy,
					RESOURCES.getString("renameNodeEdit"));
			session.renameEvidence(oldName, newName); // first: record drops evidence on names that are gone
			session.record(edit, NumericNodes.renamed(node, oldName));
			// undoable only if a step was recorded: renaming a node to its own name records none,
			// and an undo after it would take back the edit before (#861)
			return ok("Renamed " + oldName + " to " + newName + ".",
					new JSONObject().put("name", newName).put("oldName", oldName), edit != null)
							.withInverse("rename_node", renameBack(newName, oldName, oldDescription));
		}
	}

	/** {@code set_states}. */
	static final class SetStates extends AbstractAction {
		SetStates() {
			super("set_states",
					"Replaces the states of a chance node or the options of a decision node. States are matched by position: the "
							+ "first stays the first, renamed if its name changed; extra states are added "
							+ "or removed at the end. Renaming keeps the tables; adding or removing states "
							+ "resizes the node's table and its children's, which are then flagged as "
							+ "defaults to set again with set_cpt.",
					Schema.object().required("name", Schema.string("The node"))
							.required("states", Schema.strings("Its new states, at least two")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			ContinuousNodes.requireEditable(session.node(args.string("name")), "set_states");
			ContinuousNodes.requireNoContinuousChild(session.node(args.string("name")), "set_states");
			Node node = nodeOf(session, args.string("name"), "set_states", "chance", "decision");
			NumericNodes.requireOwnStates(node);
			List<String> states = args.strings("states");
			checkStates(session, node.getName(), states);
			List<String> old = NetworkSession.states(node);
			if (old.equals(states)) {
				return ok(node.getName() + " already has the states " + states + ".",
						new JSONObject().put("states", new JSONArray(states)), false);
			}
			NodeEdit.State before = NodeEdit.capture(net, node);
			Map<Node, List<String>> bins = NumericNodes.bins(net);
			JSONObject inverse = Inverses.forSetStates(node, old, states.size()); // #1209
			// add or drop states at the end, as the editor's + and - buttons do, so the
			// tables resize the same way; then rename in place
			while (node.getStatesSize() > states.size()) {
				node.removeLastState();
			}
			while (node.getStatesSize() < states.size()) {
				node.appendState(states.get(node.getStatesSize()));
			}
			for (int i = 0; i < states.size(); i++) {
				node.setStateAt(states.get(i), i);
			}
			List<String> review = new ArrayList<String>();
			if (old.size() != states.size()) {
				List<Node> owners = new ArrayList<Node>();
				owners.add(node);
				owners.addAll(node.getChildren());
				for (Node owner : owners) {
					if (hasTable(owner) && NumericNodes.part(owner) == null) {
						CptLayout layout = new CptLayout(owner);
						if (layout.isUtility()) {
							layout.setUniform(); // the resized cells are copies: start again from 0
						} else {
							layout.repairRows();
						}
						session.markDefaultTable(owner);
						review.add(owner.getName());
					}
				}
			}
			session.record(NodeEdit.between(before, RESOURCES.getString("setStatesEdit"), null,
					session.refreshHook()), NumericNodes.renamedStates(node, old, states));
			List<String> notes = session.pruneEvidence();
			JSONObject data = new JSONObject().put("name", node.getName()).put("states", new JSONArray(states))
					.put("oldStates", new JSONArray(old)).put("tablesToReview", new JSONArray(review))
					.put("notes", new JSONArray(notes));
			ActionResult result = ok("Set the states of " + node.getName() + " to " + String.join(", ", states) + "."
					+ (review.isEmpty() ? "" : " Set the tables of " + review + " again with set_cpt.")
					+ (notes.isEmpty() ? "" : " " + String.join(" ", notes)), data, true);
			inverse = NumericNodes.inverseIfSameBins(inverse, bins, net);
			return inverse == null ? result : result.withInverse("batch", inverse);
		}
	}

	/** {@code add_edge}. */
	static final class AddEdge extends AbstractAction {
		AddEdge() {
			super("add_edge",
					"Adds an arc from a parent to a child: the child's probabilities then depend on the "
							+ "parent. Refuses arcs that would make a cycle. The child's table gets one row "
							+ "per state of the new parent, each a copy of the old row, and is flagged as a "
							+ "default to set with set_cpt.",
					Schema.object().required("from", Schema.string("The parent (the cause)"))
							.required("to", Schema.string("The child (the effect)")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			// in an influence diagram a utility node has no children (#908); an arc into a decision
			// is informational and gives it no table
			ContinuousNodes.requireEditable(session.node(args.string("from")), "add_edge");
			ContinuousNodes.requireEditable(session.node(args.string("to")), "add_edge");
			Node from = nodeOf(session, args.string("from"), "an arc from a node", "chance", "decision");
			Node to = nodeOf(session, args.string("to"), "an arc into a node", "chance", "decision", "utility");
			if (from == to) {
				throw new ActionException(ActionException.WOULD_CREATE_CYCLE, "a node cannot be its own parent");
			}
			if (edge(net, from, to) != null) {
				throw new ActionException(ActionException.ARC_EXISTS,
						"there is already an arc from " + from.getName() + " to " + to.getName());
			}
			if (reaches(to, from)) {
				throw new ActionException(ActionException.WOULD_CREATE_CYCLE,
						"an arc from " + from.getName() + " to " + to.getName() + " would make a cycle, because "
								+ from.getName() + " already depends on " + to.getName(),
						"A Bayesian network has no cycles. Reverse the arc, or remove another arc first.");
			}
			NodeGroupSnapshot.TableState childBefore = NodeGroupSnapshot.captureTables(Collections.singletonList(to));
			Edge edge = new Edge(from, to);
			try {
				net.addEdge(edge);
			} catch (InvalidParentException e) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"cannot add the arc: " + NetworkSession.describe(e), null, e);
			}
			boolean calculated = NumericNodes.part(to) != null;
			if (hasTable(to) && !calculated) {
				session.markDefaultTable(to);
			}
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.<Node>emptyList(),
					Collections.singletonList(edge));
			session.record(new NodeGroupEdit(snapshot, net, false, RESOURCES.getString("addEdgeEdit"),
					session.refreshHook(), childBefore));
			JSONObject data = new JSONObject().put("from", from.getName()).put("to", to.getName())
					.put("parentsOfChild", new JSONArray(NetworkSession.names(to.getParents())));
			if (!hasTable(to)) {
				return ok("Added an arc from " + from.getName() + " to the decision " + to.getName()
						+ ": " + from.getName() + " is known when " + to.getName() + " is decided.", data, true)
								.withInverse("remove_edge", new JSONObject().put("from", from.getName()).put("to", to.getName()));
			}
			CptLayout layout = new CptLayout(to);
			data.put("parentsOfChild", new JSONArray(NetworkSession.names(layout.getParents())))
					.put("rows", layout.getRowCount());
			return ok("Added an arc from " + from.getName() + " to " + to.getName() + ". The table of "
					+ to.getName() + " now has " + layout.getRowCount()
					+ (calculated ? " rows, calculated from its distribution." : " rows (copies of the old one); set it with set_cpt."),
					data, true)
							.withInverse("remove_edge", new JSONObject().put("from", from.getName()).put("to", to.getName()));
		}
	}

	/** {@code remove_edge}. */
	static final class RemoveEdge extends AbstractAction {
		RemoveEdge() {
			super("remove_edge",
					"Removes the arc from a parent to a child. The child's table no longer depends on "
							+ "that parent (its rows are averaged over the parent's states).",
					Schema.object().required("from", Schema.string("The parent"))
							.required("to", Schema.string("The child")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			Node from = session.node(args.string("from"));
			Node to = session.node(args.string("to"));
			ContinuousNodes.requireEditable(from, "remove_edge");
			ContinuousNodes.requireEditable(to, "remove_edge");
			Edge edge = edge(net, from, to);
			if (edge == null) {
				throw new ActionException(ActionException.UNKNOWN_ARC,
						"there is no arc from " + from.getName() + " to " + to.getName(),
						edge(net, to, from) != null ? "The arc goes the other way: from " + to.getName() + " to "
								+ from.getName() + "." : "See describe_network for the arcs.");
			}
			NumericNodes.requireUnused(from, Collections.singletonList(to));
			Map<Node, List<String>> bins = NumericNodes.bins(net);
			JSONObject inverse = Inverses.forRemoveEdge(from, to); // the child's table as it is now (#1209)
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.<Node>emptyList(),
					Collections.singletonList(edge));
			snapshot.removeFrom(net);
			if (hasTable(to)) {
				new CptLayout(to).repairRows();
			}
			session.record(new NodeGroupEdit(snapshot, net, true, RESOURCES.getString("removeEdgeEdit"),
					session.refreshHook()));
			ActionResult result = ok("Removed the arc from " + from.getName() + " to " + to.getName() + ".",
					new JSONObject().put("from", from.getName()).put("to", to.getName()), true);
			inverse = NumericNodes.inverseIfSameBins(inverse, bins, net);
			return inverse == null ? result : result.withInverse("batch", inverse);
		}
	}

	/** {@code move_node}. */
	static final class MoveNode extends AbstractAction {
		MoveNode() {
			super("move_node",
					"Moves a node to a new position on the canvas, in pixels. Nothing else about the node "
							+ "changes. Undo moves it back.",
					Schema.object().required("name", Schema.string("The node to move"))
							.required("x", Schema.number("New horizontal position, in pixels"))
							.required("y", Schema.number("New vertical position, in pixels")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			Node node = session.node(args.string("name"));
			double x = args.optNumber("x", Double.NaN);
			double y = args.optNumber("y", Double.NaN);
			if (!args.has("x") || !args.has("y") || Double.isNaN(x) || Double.isNaN(y)
					|| Double.isInfinite(x) || Double.isInfinite(y)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "move_node needs a finite x and y",
						"Give both x and y, in pixels.");
			}
			double oldX = node.getPosition().getX();
			double oldY = node.getPosition().getY();
			node.setPosition(x, y);
			NodePositionEdit edit = NodePositionEdit.between(node, oldX, oldY, RESOURCES.getString("moveNodeEdit"),
					session.refreshHook());
			if (edit != null) {
				session.recordLayout(edit); // positions only: the compiled tree stays (#633)
			}
			return ok("Moved " + node.getName() + " to (" + x + ", " + y + ").",
					new JSONObject().put("name", node.getName()).put("x", x).put("y", y), edit != null)
							.withInverse("move_node", new JSONObject().put("name", node.getName()).put("x", oldX).put("y", oldY));
		}
	}

	/**
	 * {@code layout_network} (#1729): places every node by {@link LayeredLayout}, causes above
	 * effects, with no two nodes overlapping. All the moves are one undo step, and the inverse
	 * is a {@code batch} of {@code move_node} calls that puts every node back.
	 */
	static final class LayoutNetwork extends AbstractAction {
		LayoutNetwork() {
			super("layout_network",
					"Arranges the whole network in layers: causes above their effects, nodes spaced so none "
							+ "overlap, arcs crossing as little as possible. Use it after building or adding "
							+ "several nodes, instead of moving nodes one at a time with move_node. Nothing but "
							+ "positions changes; undo puts every node back.",
					Schema.object(), false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			List<Node> nodes = new ArrayList<Node>(net.getNodes());
			java.util.Map<Node, double[]> placed = LayeredLayout.positions(nodes);
			javax.swing.undo.CompoundEdit moves = new javax.swing.undo.CompoundEdit() {
				private static final long serialVersionUID = 1L;

				@Override
				public String getPresentationName() {
					return RESOURCES.getString("layoutNetworkEdit");
				}
			};
			JSONArray back = new JSONArray();
			JSONArray moved = new JSONArray();
			for (Node node : nodes) {
				double[] to = placed.get(node);
				double oldX = node.getPosition().getX();
				double oldY = node.getPosition().getY();
				node.setPosition(to[0], to[1]);
				// one edit per node, without a refresh each; the step refreshes once, below
				NodePositionEdit edit = NodePositionEdit.between(node, oldX, oldY,
						RESOURCES.getString("layoutNetworkEdit"), null);
				if (edit != null) {
					moves.addEdit(edit);
					back.put(new JSONObject().put("action", "move_node").put("args",
							new JSONObject().put("name", node.getName()).put("x", oldX).put("y", oldY)));
					moved.put(new JSONObject().put("name", node.getName()).put("x", to[0]).put("y", to[1]));
				}
			}
			moves.end();
			boolean changed = moved.length() > 0;
			if (changed) {
				session.recordLayout(new RefreshingEdit(moves, session.refreshHook())); // positions only: the compiled tree stays (#633)
			}
			ActionResult result = ok(changed
					? "Arranged " + nodes.size() + " nodes in " + layerCount(nodes) + " layers, causes above effects."
					: "The network is already laid out; nothing moved.",
					new JSONObject().put("moved", moved), changed);
			return changed ? result.withInverse("batch",
					new JSONObject().put("actions", back).put("name", RESOURCES.getString("layoutNetworkEdit"))) : result;
		}

		private static int layerCount(List<Node> nodes) {
			int ret = 0;
			for (int layer : LayeredLayout.layers(nodes).values()) {
				ret = Math.max(ret, layer + 1);
			}
			return ret;
		}
	}

	/** An edit that runs a refresh after undo and redo, so the canvas repaints once for a whole layout. */
	static final class RefreshingEdit extends javax.swing.undo.AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;
		private final javax.swing.undo.UndoableEdit inner;
		private final transient Runnable refresh;

		RefreshingEdit(javax.swing.undo.UndoableEdit inner, Runnable refresh) {
			this.inner = inner;
			this.refresh = refresh;
		}

		@Override
		public void undo() {
			super.undo();
			inner.undo();
			if (refresh != null) {
				refresh.run();
			}
		}

		@Override
		public void redo() {
			super.redo();
			inner.redo();
			if (refresh != null) {
				refresh.run();
			}
		}

		@Override
		public String getPresentationName() {
			return inner.getPresentationName();
		}
	}

	/** {@code set_node_color}. */
	static final class SetNodeColor extends AbstractAction {
		SetNodeColor() {
			super("set_node_color",
					"Sets the colour a node is drawn in, as \"#rrggbb\"; without a colour (or null) the node "
							+ "gets its type's default colour again. "
							+ "The colour is saved in .net files. Nothing else about the node changes. Undo puts "
							+ "the old colour back.",
					Schema.object().required("name", Schema.string("The node to colour"))
							.optional("color", Schema.string("The colour as #rrggbb; leave out for the default")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			Node node = session.node(args.string("name"));
			String given = args.optString("color");
			int color = given == null ? NetworkSession.defaultColorOf(node) : parse(given);
			Integer before = node.getColorRGB();
			String oldColor = NetworkSession.customColorOf(node);
			node.setColorRGB(color);
			NodeColorEdit edit = NodeColorEdit.between(node, before, RESOURCES.getString("nodeColorEdit"),
					session.refreshHook());
			if (edit != null) {
				session.recordLabel(edit);
			}
			String now = NetworkSession.customColorOf(node);
			return ok((now == null ? "Gave " + node.getName() + " its default colour." : "Coloured " + node.getName() + " " + now + "."),
					new JSONObject().put("name", node.getName()).put("color", now == null ? JSONObject.NULL : now),
					edit != null).withInverse("set_node_color", new JSONObject().put("name", node.getName())
							.put("color", oldColor == null ? JSONObject.NULL : oldColor));
		}

		private static int parse(String text) throws ActionException {
			if (!text.matches("#[0-9a-fA-F]{6}")) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "color must look like #rrggbb, not " + text,
						"Give six hex digits after #, e.g. #ffcc00, or null for the default colour.");
			}
			return 0xff000000 | Integer.parseInt(text.substring(1), 16);
		}
	}
}
