package unbbayes.actions;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Builds the inverses of {@code remove_edge}, {@code set_cpt}, {@code set_states} and
 * {@code remove_node} (issue #1209), the actions whose inverse needs the state from <em>before</em>
 * the change.
 * <p>
 * Each builder is called <em>before</em> the action changes the network. It reads what the
 * action will destroy and returns the arguments of an action ({@code set_cpt}, {@code add_edge}
 * or {@code set_states}) or of a {@code batch} of existing actions that put it back. A table is
 * written back with the {@code rows} form of {@code set_cpt}, whose rows are named by the
 * parents' <em>states</em>, not by position: so the table comes back right even when the
 * parents are listed in another order than before (an arc added again is always the node's last
 * parent).
 * <p>
 * What an inverse does not bring back: a table's provenance (its source, reference and range),
 * the flag that a table is a default, evidence on a removed node, its folder, colour and
 * explanation, and the order of a node's parents. See docs/developer/action-layer.md.
 * <p>
 * Every builder returns null when it cannot give an exact inverse (a table that is not valid,
 * for example): the action then has no inverse, as before.
 */
final class Inverses {

	private Inverses() {
	}

	/** A call: {@code {"action": name, "args": args}}, the shape batch takes. */
	private static JSONObject call(String action, JSONObject args) {
		return new JSONObject().put("action", action).put("args", args);
	}

	/**
	 * The {@code set_cpt} arguments that write back the table {@code node} has now, or null if
	 * the node has no table to write or its table is not valid (set_cpt would refuse it).
	 * <p>
	 * A node without parents gets the flat {@code probabilities} form, any other the
	 * {@code rows} form, each row with its {@code given} configuration. Numbers are written as
	 * the shortest decimal that reads back as the same float, so the table comes back bit for bit.
	 */
	static JSONObject tableArgs(Node node) {
		if (!StructureActions.hasTable(node)) {
			return null;
		}
		CptLayout layout;
		try {
			layout = new CptLayout(node);
		} catch (ActionException e) {
			return null; // a table the layout cannot read has no exact inverse
		}
		if (!layout.isValid()) {
			return null;
		}
		JSONObject args = new JSONObject().put("node", node.getName());
		if (layout.getParents().isEmpty()) {
			JSONArray values = new JSONArray();
			for (int s = 0; s < layout.getStateCount(); s++) {
				values.put(NetworkSession.decimal(layout.get(0, s)));
			}
			return args.put("probabilities", values);
		}
		JSONArray rows = new JSONArray();
		for (int r = 0; r < layout.getRowCount(); r++) {
			JSONArray values = new JSONArray();
			for (int s = 0; s < layout.getStateCount(); s++) {
				values.put(NetworkSession.decimal(layout.get(r, s)));
			}
			rows.put(new JSONObject().put("given", layout.configuration(r)).put("probabilities", values));
		}
		return args.put("rows", rows);
	}

	/**
	 * Adds a {@code set_cpt} call for each of {@code owners} that has a table.
	 *
	 * @return false if a table could not be captured (the caller then gives no inverse)
	 */
	private static boolean addTables(List<JSONObject> calls, List<Node> owners) {
		for (Node owner : owners) {
			// a table that is calculated from a distribution follows by itself
			if (StructureActions.hasTable(owner) && NumericNodes.part(owner) == null) {
				JSONObject args = tableArgs(owner);
				if (args == null) {
					return false;
				}
				calls.add(call("set_cpt", args));
			}
		}
		return true;
	}

	/** The arguments of a {@code batch} of {@code calls}. */
	private static JSONObject batch(List<JSONObject> calls, String name) {
		return new JSONObject().put("actions", new JSONArray(calls)).put("name", name);
	}

	/**
	 * The inverse of {@code set_cpt} on {@code node}: the same action with the table as it is
	 * now. Call before the table changes.
	 *
	 * @return the action's arguments, or null if there is no exact inverse
	 */
	static JSONObject forSetCpt(Node node) {
		return tableArgs(node);
	}

	/**
	 * The inverse of {@code remove_edge}, as a {@code batch}: add the arc again, then write back
	 * the child's table (removing the arc averaged its rows over the parent's states). A child
	 * without a table (a decision) needs only the arc. Call before the arc is removed.
	 *
	 * @return the {@code batch} arguments, or null if there is no exact inverse
	 */
	static JSONObject forRemoveEdge(Node from, Node to) {
		List<JSONObject> calls = new ArrayList<JSONObject>();
		calls.add(call("add_edge", new JSONObject().put("from", from.getName()).put("to", to.getName())));
		List<Node> owners = new ArrayList<Node>();
		owners.add(to);
		if (!addTables(calls, owners)) {
			return null;
		}
		return batch(calls, "Add the arc " + from.getName() + " -> " + to.getName() + " again");
	}

	/**
	 * The inverse of {@code set_states} on {@code node}, which is about to get {@code newSize}
	 * states. If the count stays the same only names change and the tables keep their numbers,
	 * so {@code set_states} with the old names is enough (a batch of that one call). If it
	 * changes, the node's table and its children's are resized, so the batch also writes each
	 * of them back. Call before the change.
	 *
	 * @param oldStates the node's states now
	 * @param newSize   how many states it will have
	 * @return the {@code batch} arguments, or null if there is no exact inverse
	 */
	static JSONObject forSetStates(Node node, List<String> oldStates, int newSize) {
		List<JSONObject> calls = new ArrayList<JSONObject>();
		calls.add(call("set_states",
				new JSONObject().put("name", node.getName()).put("states", new JSONArray(oldStates))));
		if (oldStates.size() != newSize) {
			List<Node> owners = new ArrayList<Node>();
			owners.add(node);
			owners.addAll(node.getChildren());
			if (!addTables(calls, owners)) {
				return null;
			}
		}
		return batch(calls, "Put the states of " + node.getName() + " back");
	}

	/**
	 * The inverse of {@code remove_node}, as a {@code batch}, in the order that works: the node
	 * (type, states or options, description, position), its arcs from its parents and to its
	 * children, then its own table and the tables of its children, which the arcs resized and
	 * removing the node had shrunk. Call before the node is removed.
	 *
	 * @return the {@code batch} arguments, or null if there is no exact inverse
	 */
	static JSONObject forRemoveNode(Node node) {
		if (NumericNodes.part(node) != null) {
			return null; // undo gives it back; its bins, which its children's tables may need, aren't in any call
		}
		List<JSONObject> calls = new ArrayList<JSONObject>();
		JSONObject add = new JSONObject().put("name", node.getName())
				.put("x", node.getPosition().getX()).put("y", node.getPosition().getY());
		if (node instanceof UtilityNode) {
			add.put("type", "utility");
		} else {
			if (node instanceof DecisionNode) {
				add.put("type", "decision");
			} else if (!(node instanceof ProbabilisticNode)) {
				return null; // some other kind of node: no action builds it
			}
			add.put("states", new JSONArray(NetworkSession.states(node)));
		}
		if (node.getDescription() != null) {
			add.put("description", node.getDescription());
		}
		calls.add(call("add_node", add));
		for (Node parent : node.getParents()) {
			calls.add(call("add_edge", new JSONObject().put("from", parent.getName()).put("to", node.getName())));
		}
		for (Node child : node.getChildren()) {
			calls.add(call("add_edge", new JSONObject().put("from", node.getName()).put("to", child.getName())));
		}
		List<Node> owners = new ArrayList<Node>();
		owners.add(node);
		owners.addAll(node.getChildren());
		if (!addTables(calls, owners)) {
			return null;
		}
		return batch(calls, "Put " + node.getName() + " back");
	}
}
