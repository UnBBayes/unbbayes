package unbbayes.prs;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

/**
 * Hierarchy of folders that groups the (description) nodes of a network, as edited in the
 * "hierarchy" pane of the GUI and stored in .net ({@code tree = "..."}) and XMLBIF
 * ({@code <hierarchy>}) files.
 * <br/><br/>
 * This is the model of the hierarchy, and needs no Swing (issue #66, stage 1 of #54). Before
 * #66 the hierarchy was a {@code javax.swing.JTree} ({@code unbbayes.gui.HierarchicTree}) owned
 * by the network, which loaded about 230 Swing classes in every headless use of the core. The
 * GUI now builds its tree from this model and writes edits back to it.
 * <br/><br/>
 * The hierarchy is a tree of {@link Entry entries}, each with a label. The file formats store
 * only labels: a leaf whose label is the description ({@link Node#getDescription()}) of a node
 * stands for that node; any other entry is a folder. {@link #attachNodes(Collection)} links
 * entries to nodes by label, as the GUI and the .net reader have always done. The root entry is
 * not shown in the GUI and is not stored in .net files (XMLBIF stores its label).
 * <br/><br/>
 * This class is not thread-safe, like the rest of the network model.
 * @see unbbayes.prs.bn.SingleEntityNetwork#getNodeHierarchy()
 */
public class NodeHierarchy implements Serializable {

	private static final long serialVersionUID = 1L;

	/** Label of the root of a new, empty hierarchy (the label used by networks since before #66). */
	public static final String DEFAULT_ROOT_LABEL = "root";

	/**
	 * One entry (folder or node) of a {@link NodeHierarchy}.
	 */
	public static class Entry implements Serializable {

		private static final long serialVersionUID = 1L;

		private String label;

		private Entry parent;

		private final List<Entry> children = new ArrayList<Entry>();

		/** The node this entry stands for, if any (see {@link NodeHierarchy#attachNodes(Collection)}). */
		private transient Node node;

		/**
		 * Creates an entry that is not in any hierarchy yet.
		 * @param label : label of the entry (a folder name or a node description). Null is stored as "".
		 */
		public Entry(String label) {
			setLabel(label);
		}

		/** @return the label: a folder name, or the description of the node this entry stands for. */
		public String getLabel() {
			return label;
		}

		/** @param label : the new label. Null is stored as "". */
		public void setLabel(String label) {
			this.label = (label == null) ? "" : label;
		}

		/** @return the parent entry, or null for a root (or an entry not in a hierarchy). */
		public Entry getParent() {
			return parent;
		}

		/** @return the children, in order. The list cannot be modified; use {@link #add(Entry)} etc. */
		public List<Entry> getChildren() {
			return Collections.unmodifiableList(children);
		}

		/** @return the number of children. */
		public int getChildCount() {
			return children.size();
		}

		/** @return the child at the given position. */
		public Entry getChildAt(int index) {
			return children.get(index);
		}

		/** @return true if this entry has no children. A leaf can be a node or an empty folder. */
		public boolean isLeaf() {
			return children.isEmpty();
		}

		/**
		 * @return the node this entry stands for, or null if it is a folder or was not linked to a
		 * node (see {@link NodeHierarchy#attachNodes(Collection)}). Not serialized.
		 */
		public Node getNode() {
			return node;
		}

		/** @param node : the node this entry stands for, or null. */
		public void setNode(Node node) {
			this.node = node;
		}

		/**
		 * Adds a child at the end. If the child is in another entry, it is moved.
		 * @return the child
		 */
		public Entry add(Entry child) {
			return insert(child, children.size());
		}

		/**
		 * Adds a new child with the given label at the end.
		 * @return the new child
		 */
		public Entry add(String childLabel) {
			return add(new Entry(childLabel));
		}

		/**
		 * Inserts a child at the given position. If the child is in another entry, it is moved.
		 * @return the child
		 * @throws IllegalArgumentException if the child is this entry or one of its ancestors
		 */
		public Entry insert(Entry child, int index) {
			for (Entry ancestor = this; ancestor != null; ancestor = ancestor.parent) {
				if (ancestor == child) {
					throw new IllegalArgumentException("An entry cannot be added to itself or to its descendants: " + child);
				}
			}
			if (child.parent != null) {
				child.parent.remove(child);
			}
			children.add(index, child);
			child.parent = this;
			return child;
		}

		/**
		 * Removes the given child (and its descendants).
		 * @return true if it was a child of this entry
		 */
		public boolean remove(Entry child) {
			if (children.remove(child)) {
				child.parent = null;
				return true;
			}
			return false;
		}

		/** Removes all children. */
		public void removeAllChildren() {
			for (Entry child : children) {
				child.parent = null;
			}
			children.clear();
		}

		/**
		 * Finds an entry by label, breadth first, starting with this entry itself
		 * (the search used by the GUI and the readers since before #66).
		 * @return the first entry with this label, or null
		 */
		public Entry find(String label) {
			LinkedList<Entry> queue = new LinkedList<Entry>();
			queue.add(this);
			while (!queue.isEmpty()) {
				Entry entry = queue.removeFirst();
				if (entry.label.equals(label)) {
					return entry;
				}
				queue.addAll(entry.children);
			}
			return null;
		}

		/**
		 * @return this entry and its descendants, breadth first.
		 */
		public List<Entry> breadthFirst() {
			List<Entry> result = new ArrayList<Entry>();
			result.add(this);
			for (int i = 0; i < result.size(); i++) {
				result.addAll(result.get(i).children);
			}
			return result;
		}

		/**
		 * @return a deep copy of this entry and its descendants (node links included), with no parent.
		 */
		public Entry copy() {
			Entry copy = new Entry(label);
			copy.node = node;
			for (Entry child : children) {
				copy.add(child.copy());
			}
			return copy;
		}

		/**
		 * @return the structure as {@code label(child,child(grandchild))}, for debugging and tests.
		 * Labels are not escaped.
		 */
		public String toTreeString() {
			StringBuilder sb = new StringBuilder();
			appendTo(sb);
			return sb.toString();
		}

		private void appendTo(StringBuilder sb) {
			sb.append(label);
			if (!children.isEmpty()) {
				sb.append('(');
				for (int i = 0; i < children.size(); i++) {
					if (i > 0) {
						sb.append(',');
					}
					children.get(i).appendTo(sb);
				}
				sb.append(')');
			}
		}

		/** @return the label (Swing trees and the old file writers display entries by toString()). */
		@Override
		public String toString() {
			return label;
		}
	}

	private Entry root;

	/**
	 * Counts structural changes made through this class, so that views can tell whether
	 * they are up to date. Changes made directly on {@link Entry entries} are counted only
	 * if the caller calls {@link #fireChanged()}.
	 */
	private transient int modificationCount;

	/** Creates an empty hierarchy whose root is labelled {@link #DEFAULT_ROOT_LABEL}. */
	public NodeHierarchy() {
		this(DEFAULT_ROOT_LABEL);
	}

	/** Creates an empty hierarchy with the given root label. */
	public NodeHierarchy(String rootLabel) {
		this.root = new Entry(rootLabel);
	}

	/** @return the root entry. Never null. */
	public Entry getRoot() {
		return root;
	}

	/**
	 * Keeps a node in its folder when its description changes (#969): the leaf that stood for it takes the new description.
	 *
	 * @param node           the node, which has its new description already
	 * @param oldDescription its description before
	 */
	public void relabel(Node node, String oldDescription) {
		if (!relabelLinked(node, oldDescription)) {
			relabel(node, oldDescription, null);
		}
	}

	/**
	 * Like {@link #relabel(Node, String)}, but only for a leaf that is linked to this node already: to take a change back, when
	 * the leaf of another node may have the same label.
	 *
	 * @return whether there was one
	 */
	public boolean relabelLinked(Node node, String oldDescription) {
		return relabel(node, oldDescription, node);
	}

	private boolean relabel(Node node, String oldDescription, Node linkedTo) {
		if (oldDescription == null || oldDescription.equals(node.getDescription())) {
			return false;
		}
		for (Entry entry : root.breadthFirst()) {
			if (entry != root && entry.isLeaf() && entry.getNode() == linkedTo && entry.getLabel().equals(oldDescription)) {
				entry.setLabel(node.getDescription());
				entry.setNode(node);
				fireChanged();
				return true;
			}
		}
		return false;
	}

	/** @return whether a folder, an entry with children, has this label. Files tell nodes from folders by their labels. */
	public boolean hasFolder(String label) {
		for (Entry entry : root.breadthFirst()) {
			if (entry != root && !entry.isLeaf() && entry.getLabel().equals(label)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Replaces the whole tree.
	 * @param root : the new root. Null means an empty hierarchy with the default root label.
	 */
	public void setRoot(Entry root) {
		if (root == null) {
			root = new Entry(DEFAULT_ROOT_LABEL);
		}
		if (root.parent != null) {
			root.parent.remove(root);
		}
		this.root = root;
		fireChanged();
	}

	/** @return true if the root has no children (nothing is written to files in this case). */
	public boolean isEmpty() {
		return root.isLeaf();
	}

	/**
	 * Finds an entry by label, breadth first, root included.
	 * @see Entry#find(String)
	 */
	public Entry find(String label) {
		return root.find(label);
	}

	/**
	 * @return the entry linked to the given node, or null.
	 * @see #attachNodes(Collection)
	 */
	public Entry findEntryOf(Node node) {
		for (Entry entry : root.breadthFirst()) {
			if (entry.node == node && node != null) {
				return entry;
			}
		}
		return null;
	}

	/**
	 * Links entries to the given nodes, and adds the nodes that are not in the hierarchy yet.
	 * <br/>
	 * All existing links are cleared first. Then, for each node in order: the first entry
	 * (breadth first, root included) whose label is the node's description is linked to it;
	 * if there is none, a new entry for the node is added at the end of the root.
	 * <br/><br/>
	 * This is what the GUI did each time the hierarchy pane was shown, and what
	 * {@link unbbayes.io.NetIO} does after loading a file, with the description nodes
	 * ({@link unbbayes.prs.bn.SingleEntityNetwork#getDescriptionNodes()}).
	 * @param nodes : the nodes that belong in the hierarchy
	 */
	public void attachNodes(Collection<? extends Node> nodes) {
		for (Entry entry : root.breadthFirst()) {
			entry.node = null;
		}
		boolean added = false;
		for (Node node : nodes) {
			Entry entry = root.find(node.getDescription());
			if (entry == null) {
				entry = root.add(node.getDescription());
				added = true;
			}
			entry.node = node;
		}
		if (added) {
			fireChanged();
		}
	}

	/**
	 * @return the nodes linked to entries, in breadth-first order.
	 * @see #attachNodes(Collection)
	 */
	public List<Node> getNodes() {
		List<Node> nodes = new ArrayList<Node>();
		for (Entry entry : root.breadthFirst()) {
			if (entry.node != null && !nodes.contains(entry.node)) {
				nodes.add(entry.node);
			}
		}
		return nodes;
	}

	/**
	 * @return a deep copy of this hierarchy (node links included).
	 */
	public NodeHierarchy copy() {
		NodeHierarchy copy = new NodeHierarchy();
		copy.root = root.copy();
		return copy;
	}

	/**
	 * Records that the hierarchy changed. Called by the methods of this class that change
	 * it; call it after changing {@link Entry entries} directly so that views refresh.
	 */
	public void fireChanged() {
		modificationCount++;
	}

	/**
	 * @return a number that changes each time {@link #fireChanged()} is called (views compare it to
	 * know if they must be rebuilt). It is not a listener mechanism on purpose: the model must not
	 * keep references to views, which would keep closed windows in memory (#53).
	 */
	public int getModificationCount() {
		return modificationCount;
	}

	/** @return the structure, root included, as {@code root(child,child(grandchild))}. */
	@Override
	public String toString() {
		return root.toTreeString();
	}
}
