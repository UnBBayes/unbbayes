package unbbayes.actions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.undo.HierarchyEdit;

/**
 * The hierarchy of folders that groups a network's description nodes (issue #969), as the
 * desktop's hierarchy pane edits it and .net keeps it ({@code tree = "..."}): {@code set_hierarchy},
 * and the view that describe_network lists.
 * <p>
 * The core stores the hierarchy by label, and a leaf whose label is a node's description stands for
 * that node ({@link NodeHierarchy#attachNodes}). The action layer shows and takes it by node name
 * instead: a list of items, each a node name or {@code {"folder": label, "items": [...]}}. A
 * description node that no item names sits at the top level, after the others, as a .net reader
 * puts it. Only folders that hold a node are shown, so a leaf left behind by a removed node does not
 * show as an empty folder.
 */
final class HierarchyActions {

	private HierarchyActions() {
	}

	/** Longest folder name taken. */
	static final int MAX_FOLDER = 64;
	/** Deepest folder nesting taken. */
	static final int MAX_DEPTH = 16;

	/** The nodes that belong in the hierarchy: chance nodes that are not explanation nodes. */
	static List<Node> descriptionNodes(ProbabilisticNetwork net) {
		return net.getDescriptionNodes();
	}

	/**
	 * The hierarchy as describe_network lists it, or null when it has no folder holding a node.
	 * Read-only: it links a copy of the hierarchy, as a .net reader would.
	 */
	static JSONArray view(ProbabilisticNetwork net) {
		NodeHierarchy copy = net.getNodeHierarchy().copy();
		List<Node> nodes = descriptionNodes(net);
		copy.attachNodes(nodes);
		Set<Node> listed = new HashSet<Node>();
		Set<Node> members = new HashSet<Node>(nodes);
		JSONArray items = items(copy.getRoot(), members, listed);
		boolean folders = false;
		for (int i = 0; i < items.length(); i++) {
			folders |= items.get(i) instanceof JSONObject;
		}
		if (!folders) {
			return null;
		}
		// nodes sharing a description share one entry: the ones it lost go at the end
		for (Node node : nodes) {
			if (!listed.contains(node)) {
				items.put(node.getName());
			}
		}
		return items;
	}

	private static JSONArray items(NodeHierarchy.Entry entry, Set<Node> members, Set<Node> listed) {
		JSONArray ret = new JSONArray();
		for (NodeHierarchy.Entry child : entry.getChildren()) {
			Node node = child.getNode();
			if (node != null && members.contains(node)) {
				if (listed.add(node)) {
					ret.put(node.getName());
				}
				// an older file can have entries under a node: show them beside it
				JSONArray under = items(child, members, listed);
				for (int i = 0; i < under.length(); i++) {
					ret.put(under.get(i));
				}
			} else if (!child.isLeaf()) {
				JSONArray inside = items(child, members, listed);
				if (inside.length() > 0) {
					ret.put(new JSONObject().put("folder", child.getLabel()).put("items", inside));
				}
			}
		}
		return ret;
	}

	/**
	 * The edit, or the edit with a hierarchy change in one step: {@code before} is the hierarchy
	 * captured before both changes. Null if neither changed anything.
	 */
	static UndoableEdit withHierarchy(NetworkSession session, ProbabilisticNetwork net, UndoableEdit edit,
			NodeHierarchy before, final String name) {
		HierarchyEdit hierarchy = HierarchyEdit.between(net, before, name, session.refreshHook());
		if (hierarchy == null) {
			return edit;
		}
		if (edit == null) {
			return hierarchy;
		}
		CompoundEdit both = new CompoundEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return name;
			}
		};
		both.addEdit(edit);
		both.addEdit(hierarchy);
		both.end();
		return both;
	}

	/**
	 * Refuses a node name or description that a folder already uses (TL review of #994): files
	 * and readers tell nodes from folders by label, so the folder would quietly turn into the
	 * node's entry. {@code own} is a label the node already has, which is always fine.
	 */
	static void checkNotAFolder(ProbabilisticNetwork net, String label, String own) throws ActionException {
		if (label == null || label.equals(own)) {
			return;
		}
		NodeHierarchy.Entry root = net.getNodeHierarchy().getRoot();
		for (NodeHierarchy.Entry entry : root.breadthFirst()) {
			if (entry != root && !entry.isLeaf() && label.equals(entry.getLabel())) {
				throw new ActionException(ActionException.DUPLICATE_NAME, "there is already a folder named " + label,
						"Files tell nodes from folders by name: pick another name, or rename the folder with set_hierarchy.");
			}
		}
	}

	/** Takes the node's entry out of the hierarchy (when it is removed or becomes an explanation node). */
	static void forget(ProbabilisticNetwork net, Node node) {
		// found by label, as a reader links it; linking the whole hierarchy here would add every
		// node to a hierarchy that has none, and files would then carry it
		NodeHierarchy hierarchy = net.getNodeHierarchy();
		NodeHierarchy.Entry entry = leaf(hierarchy.getRoot(), node.getDescription());
		if (entry != null && entry.getParent() != null && entry.isLeaf()) {
			entry.getParent().remove(entry);
			hierarchy.fireChanged();
		}
	}

	/** The first leaf with this label, breadth first, or null. */
	private static NodeHierarchy.Entry leaf(NodeHierarchy.Entry root, String label) {
		for (NodeHierarchy.Entry entry : root.breadthFirst()) {
			if (entry.isLeaf() && entry != root && entry.getLabel().equals(label)) {
				return entry;
			}
		}
		return null;
	}

	/**
	 * Keeps a node in its folder when its description changes from {@code oldDescription}: the
	 * entry that stood for it takes the new description.
	 */
	static void relabel(ProbabilisticNetwork net, Node node, String oldDescription) {
		if (oldDescription == null || oldDescription.equals(node.getDescription())) {
			return;
		}
		NodeHierarchy hierarchy = net.getNodeHierarchy();
		NodeHierarchy.Entry entry = leaf(hierarchy.getRoot(), oldDescription);
		if (entry != null && entry.getParent() != null) {
			entry.setLabel(node.getDescription());
			entry.setNode(node);
			hierarchy.fireChanged();
		}
	}

	/** {@code set_hierarchy}. */
	static final class SetHierarchy extends AbstractAction {
		SetHierarchy() {
			super("set_hierarchy",
					"Replaces the hierarchy of folders that groups the network's chance nodes, as the desktop's "
							+ "hierarchy pane does; .net files keep it. Give a list of items, each a node name or "
							+ "{\"folder\": name, \"items\": [...]}; folders nest. Chance nodes not listed go at the "
							+ "top level. An empty list removes every folder. Explanation, decision and utility nodes "
							+ "are not in the hierarchy. describe_network lists it as hierarchy while it has a "
							+ "folder. Undo puts the old one back.",
					Schema.object().required("hierarchy",
							Schema.list("The items: node names, or {\"folder\": name, \"items\": [...]}",
									new JSONObject())),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			JSONArray items = args.optArray("hierarchy");
			if (items == null) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "set_hierarchy needs hierarchy",
						"Give a list of node names and {\"folder\": name, \"items\": [...]}; [] removes every folder.");
			}
			List<Node> members = descriptionNodes(net);
			Map<String, Node> byDescription = new HashMap<String, Node>();
			for (Node node : members) {
				Node other = byDescription.put(node.getDescription(), node);
				if (other != null && hasFolder(items)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							other.getName() + " and " + node.getName() + " have the same description",
							"Files keep the hierarchy by description: give them different descriptions first.");
				}
			}
			Set<String> taken = new HashSet<String>();
			for (Node node : net.getNodes()) {
				taken.add(node.getName());
				if (node.getDescription() != null) {
					taken.add(node.getDescription());
				}
			}
			NodeHierarchy built = new NodeHierarchy(NetIO.NET_HIERARCHY_ROOT_LABEL);
			fill(session, built.getRoot(), items, new HashSet<Node>(members), new HashSet<Node>(), taken, 1);

			String name = StructureActions.RESOURCES.getString("hierarchyEdit");
			JSONArray before = view(net);
			NodeHierarchy captured = HierarchyEdit.capture(net);
			net.setNodeHierarchy(built);
			net.updateNodeHierarchy();
			UndoableEdit edit = HierarchyEdit.between(net, captured, name, session.refreshHook());
			if (edit != null) {
				session.recordLabel(edit);
			}
			JSONArray now = view(net);
			int folders = count(now);
			return ok(folders == 0 ? "The network has no folders." : "The hierarchy has " + folders
					+ (folders == 1 ? " folder." : " folders."),
					new JSONObject().put("hierarchy", now == null ? new JSONArray() : now), edit != null)
							.withInverse("set_hierarchy",
									new JSONObject().put("hierarchy", before == null ? new JSONArray() : before));
		}

		private static boolean hasFolder(JSONArray items) {
			for (int i = 0; i < items.length(); i++) {
				if (items.get(i) instanceof JSONObject) {
					return true;
				}
			}
			return false;
		}

		private static int count(JSONArray items) {
			int ret = 0;
			if (items != null) {
				for (int i = 0; i < items.length(); i++) {
					if (items.get(i) instanceof JSONObject) {
						ret += 1 + count(((JSONObject) items.get(i)).getJSONArray("items"));
					}
				}
			}
			return ret;
		}

		/** Adds the items under {@code entry}, checking them. */
		private static void fill(NetworkSession session, NodeHierarchy.Entry entry, JSONArray items, Set<Node> members,
				Set<Node> seen, Set<String> taken, int depth) throws ActionException {
			if (depth > MAX_DEPTH) {
				throw new ActionException(ActionException.TOO_LARGE, "folders nest deeper than " + MAX_DEPTH);
			}
			Set<String> folders = new HashSet<String>();
			for (int i = 0; i < items.length(); i++) {
				Object item = items.get(i);
				if (item instanceof String) {
					Node node = session.node((String) item);
					if (!members.contains(node)) {
						throw new ActionException(ActionException.UNSUPPORTED_NODE, node.getName()
								+ " is not in the hierarchy: only chance nodes that are not explanation nodes are");
					}
					if (!seen.add(node)) {
						throw new ActionException(ActionException.INVALID_ARGUMENTS,
								node.getName() + " is listed twice", "List each node once.");
					}
					entry.add(node.getDescription()).setNode(node);
				} else if (item instanceof JSONObject) {
					JSONObject folder = (JSONObject) item;
					Object label = folder.opt("folder");
					Object inside = folder.opt("items");
					if (!(label instanceof String) || !(inside instanceof JSONArray)
							|| !folder.keySet().equals(new HashSet<String>(java.util.Arrays.asList("folder", "items")))) {
						throw new ActionException(ActionException.INVALID_ARGUMENTS,
								"a folder is {\"folder\": name, \"items\": [...]}, not " + folder,
								"Give each folder a name and a list of items.");
					}
					String text = (String) label;
					if (text.isEmpty() || !text.trim().equals(text) || text.length() > MAX_FOLDER) {
						throw new ActionException(ActionException.INVALID_ARGUMENTS,
								"\"" + text + "\" is not a valid folder name",
								"Use 1 to " + MAX_FOLDER + " characters, with no spaces at either end.");
					}
					if (taken.contains(text)) {
						throw new ActionException(ActionException.DUPLICATE_NAME,
								"the folder " + text + " has the name or description of a node",
								"Files tell nodes from folders by name: pick another folder name.");
					}
					if (!folders.add(text)) {
						throw new ActionException(ActionException.DUPLICATE_NAME,
								"two folders named " + text + " in the same place", "Give them different names.");
					}
					fill(session, entry.add(text), (JSONArray) inside, members, seen, taken, depth + 1);
				} else {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							"item " + (i + 1) + " is neither a node name nor a folder",
							"Give node names and {\"folder\": name, \"items\": [...]}.");
				}
			}
		}
	}

	/** Every action of this class. */
	static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new SetHierarchy());
		return ret;
	}
}
