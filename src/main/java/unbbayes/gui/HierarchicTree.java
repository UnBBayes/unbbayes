package unbbayes.gui;

import java.awt.Component;
import java.awt.HeadlessException;
import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DragGestureEvent;
import java.awt.dnd.DragGestureListener;
import java.awt.dnd.DragSource;
import java.awt.dnd.DragSourceDragEvent;
import java.awt.dnd.DragSourceDropEvent;
import java.awt.dnd.DragSourceEvent;
import java.awt.dnd.DragSourceListener;
import java.util.function.Supplier;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.dnd.DropTargetListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Stack;

import javax.swing.ImageIcon;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import unbbayes.controller.IconController;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.util.ArrayMap;
import unbbayes.util.Debug;

/**
 * Swing tree of network nodes and folders, used by the hierarchy pane
 * ({@link HierarchicDefinitionPane}).
 * <br/><br/>
 * Since #66 the node hierarchy of a network is the Swing-free {@link NodeHierarchy}
 * ({@link SingleEntityNetwork#getNodeHierarchy()}), and this tree is a <b>view</b> of it:
 * {@link #createView(NodeHierarchy)} builds a tree bound to a hierarchy. A bound tree shows the
 * hierarchy, and every change of its model (adding, removing, renaming or moving tree nodes,
 * including drag and drop) is written back to the hierarchy. The hierarchy keeps no reference to
 * its views, so a closed window is not kept in memory by the network (#53).
 * <br/>
 * A tree that is not bound (built with {@link #HierarchicTree(DefaultTreeModel)}) works as
 * before #66; the pane uses one for the explanation nodes.
 * @author Mário Henrique Paes Vieira
 * @version 1.0
 */

public class HierarchicTree extends JTree implements DropTargetListener,
		DragSourceListener, DragGestureListener {
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private SingleEntityNetwork net;

	private ArrayList<Node> nodes;

	private ArrayMap<DefaultMutableTreeNode, Node> objectsMap = new ArrayMap<DefaultMutableTreeNode, Node>();

	public static final boolean EXPLANATION_TYPE = true;

	public static final boolean DESCRIPTION_TYPE = false;

	/** enables this component to be a dropTarget */
	private DropTarget dropTarget = null;

	/** enables this component to be a Drag Source */
	private DragSource dragSource = null;

	/** Starts a step of Undo for a drag from this tree and gives what ends it; see {@link #setDragStep}. */
	private Supplier<Runnable> dragStep;
	private Runnable endDrag;

	/** @param dragStep run when a drag starts from this tree; what it returns is run when the drag has ended (#4973) */
	void setDragStep(Supplier<Runnable> dragStep) {
		this.dragStep = dragStep;
	}

	protected IconController iconController = IconController.getInstance();

	/**
	 * Hierarchy this tree is a view of, or null if it is not bound.
	 * @see #bindTo(NodeHierarchy)
	 */
	private NodeHierarchy nodeHierarchy;

	/** {@link NodeHierarchy#getModificationCount()} when this view last matched its hierarchy. */
	private int syncedModificationCount;

	/** True while this view rebuilds its model from the hierarchy (its own events are then ignored). */
	private boolean rebuilding;

	/** Writes changes of the tree model back to {@link #nodeHierarchy}. */
	private final TreeModelListener writeBackListener = new TreeModelListener() {
		public void treeNodesChanged(TreeModelEvent e) {
			writeBack();
		}
		public void treeNodesInserted(TreeModelEvent e) {
			writeBack();
		}
		public void treeNodesRemoved(TreeModelEvent e) {
			writeBack();
		}
		public void treeStructureChanged(TreeModelEvent e) {
			writeBack();
		}
	};

	/**
	 * Creates a tree that shows the given hierarchy and writes edits back to it (#66).
	 * Call {@link #setProbabilisticNetwork(SingleEntityNetwork, boolean)} with
	 * {@link #DESCRIPTION_TYPE} to link it to the network's description nodes (this is also
	 * what enables dropping nodes on it).
	 * @param hierarchy : the hierarchy to show, e.g. {@link SingleEntityNetwork#getNodeHierarchy()}
	 * @return a new tree bound to the hierarchy
	 */
	public static HierarchicTree createView(NodeHierarchy hierarchy) {
		HierarchicTree tree = new HierarchicTree(new DefaultTreeModel(new DefaultMutableTreeNode(hierarchy.getRoot().getLabel())));
		tree.bindTo(hierarchy);
		return tree;
	}

	/**
	 * Copies the content of a tree into a new {@link NodeHierarchy}: one entry per tree node,
	 * labelled with the tree node's {@code toString()}, and linked to the network node this tree
	 * shows for it, if any.
	 * @param tree : any tree, bound or not
	 * @return a new hierarchy
	 */
	public static NodeHierarchy toNodeHierarchy(HierarchicTree tree) {
		NodeHierarchy hierarchy = new NodeHierarchy();
		TreeModel model = tree.getModel();
		if (model != null && model.getRoot() != null) {
			hierarchy.setRoot(tree.toLinkedEntry(model, model.getRoot()));
		}
		return hierarchy;
	}

	/**
	 * Copies a tree node and its descendants into a new hierarchy entry (labels only).
	 * Used by deprecated methods of the I/O classes (#66).
	 * @param model : the model of the tree
	 * @param treeNode : a node of the model
	 * @return a new entry labelled with {@code treeNode.toString()}, with copies of the descendants
	 */
	public static NodeHierarchy.Entry toEntry(TreeModel model, Object treeNode) {
		NodeHierarchy.Entry entry = new NodeHierarchy.Entry(String.valueOf(treeNode));
		int count = model.getChildCount(treeNode);
		for (int i = 0; i < count; i++) {
			entry.add(toEntry(model, model.getChild(treeNode, i)));
		}
		return entry;
	}

	/**
	 * Adds a copy of the children of the given entry (and their descendants) to a Swing tree node.
	 * Used by deprecated methods of the I/O classes (#66).
	 * @param parent : the tree node to add to
	 * @param entry : the entry whose children are copied
	 */
	public static void addTreeNodes(DefaultMutableTreeNode parent, NodeHierarchy.Entry entry) {
		for (NodeHierarchy.Entry child : entry.getChildren()) {
			DefaultMutableTreeNode treeNode = new DefaultMutableTreeNode(child.getLabel());
			parent.add(treeNode);
			addTreeNodes(treeNode, child);
		}
	}

	/**
	 * Makes this tree a view of the given hierarchy: its model is rebuilt from the hierarchy, and
	 * later changes of its model are written back to it.
	 * @param hierarchy : the hierarchy. Null unbinds the tree (its content is kept).
	 */
	public void bindTo(NodeHierarchy hierarchy) {
		this.nodeHierarchy = hierarchy;
		if (hierarchy != null) {
			rebuildFromNodeHierarchy();
		}
	}

	/**
	 * Copies the content of this tree into a new hierarchy (see {@link #toNodeHierarchy(HierarchicTree)})
	 * and binds this tree to it, keeping the tree's own nodes: code that holds nodes of this
	 * tree's model can go on editing them, and the edits are written to the new hierarchy.
	 * Used by the deprecated {@link SingleEntityNetwork#setHierarchicTree(HierarchicTree)}.
	 * @return the new hierarchy
	 */
	public NodeHierarchy bindToCopyOfContent() {
		NodeHierarchy hierarchy = toNodeHierarchy(this);
		this.nodeHierarchy = hierarchy;
		this.syncedModificationCount = hierarchy.getModificationCount();
		return hierarchy;
	}

	/** @return the hierarchy this tree is a view of, or null if it is not bound. */
	public NodeHierarchy getNodeHierarchy() {
		return nodeHierarchy;
	}

	/**
	 * Rebuilds the model of a bound tree from its hierarchy if the hierarchy changed since the
	 * tree last matched it (e.g. it was edited through another view). Does nothing otherwise.
	 */
	public void refreshFromNodeHierarchy() {
		if (nodeHierarchy != null && nodeHierarchy.getModificationCount() != syncedModificationCount) {
			rebuildFromNodeHierarchy();
		}
	}

	/**
	 * Replaces the content of the model by the entries of the bound hierarchy.
	 */
	private void rebuildFromNodeHierarchy() {
		objectsMap.clear();
		DefaultMutableTreeNode root = toTreeNode(nodeHierarchy.getRoot());
		rebuilding = true;
		try {
			TreeModel model = getModel();
			if (model instanceof DefaultTreeModel) {
				((DefaultTreeModel) model).setRoot(root);
			} else {
				setModel(new DefaultTreeModel(root));
			}
		} finally {
			rebuilding = false;
		}
		syncedModificationCount = nodeHierarchy.getModificationCount();
	}

	private DefaultMutableTreeNode toTreeNode(NodeHierarchy.Entry entry) {
		DefaultMutableTreeNode treeNode = new DefaultMutableTreeNode(entry.getLabel());
		if (entry.getNode() != null) {
			objectsMap.put(treeNode, entry.getNode());
		}
		for (NodeHierarchy.Entry child : entry.getChildren()) {
			treeNode.add(toTreeNode(child));
		}
		return treeNode;
	}

	private NodeHierarchy.Entry toLinkedEntry(TreeModel model, Object treeNode) {
		NodeHierarchy.Entry entry = new NodeHierarchy.Entry(String.valueOf(treeNode));
		if (treeNode instanceof DefaultMutableTreeNode) {
			entry.setNode(objectsMap.get((DefaultMutableTreeNode) treeNode));
		}
		int count = model.getChildCount(treeNode);
		for (int i = 0; i < count; i++) {
			entry.add(toLinkedEntry(model, model.getChild(treeNode, i)));
		}
		return entry;
	}

	/**
	 * Writes the content of the model to the bound hierarchy (in place: its root entry is kept).
	 */
	private void writeBack() {
		if (rebuilding || nodeHierarchy == null || getModel() == null || getModel().getRoot() == null) {
			return;
		}
		NodeHierarchy.Entry copy = toLinkedEntry(getModel(), getModel().getRoot());
		NodeHierarchy.Entry root = nodeHierarchy.getRoot();
		root.setLabel(copy.getLabel());
		root.setNode(copy.getNode());
		root.removeAllChildren();
		while (copy.getChildCount() > 0) {
			root.add(copy.getChildAt(0));
		}
		nodeHierarchy.fireChanged();
		syncedModificationCount = nodeHierarchy.getModificationCount();
	}

	public HierarchicTree(DefaultTreeModel model) {
		super(model);

		// set up node icons
		setCellRenderer(new HierarchicTreeCellRenderer());

		// initializes the DropTarget and DragSource.
		try {
			dropTarget = new DropTarget(this, this);
			dragSource = new DragSource();
			dragSource.createDefaultDragGestureRecognizer(this,
					DnDConstants.ACTION_MOVE, this);
		} catch (HeadlessException e) {
			Debug.println(getClass(), e.getMessage() + ": no GUI was found. Ignoring HierarchicTree...");
		}

		// initializes other features
		this.setRootVisible(false);
		this.setEditable(false);
		this.getSelectionModel().setSelectionMode(
				TreeSelectionModel.SINGLE_TREE_SELECTION);

		// write edits back to the bound hierarchy, also if the model is replaced (#66)
		if (getModel() != null) {
			getModel().addTreeModelListener(writeBackListener);
		}
		addPropertyChangeListener(TREE_MODEL_PROPERTY, new PropertyChangeListener() {
			public void propertyChange(PropertyChangeEvent event) {
				if (event.getOldValue() != null) {
					((TreeModel) event.getOldValue()).removeTreeModelListener(writeBackListener);
				}
				if (event.getNewValue() != null) {
					((TreeModel) event.getNewValue()).addTreeModelListener(writeBackListener);
				}
			}
		});
	}

	private class HierarchicTreeCellRenderer extends DefaultTreeCellRenderer {
		/** Serialization runtime version number */
		private static final long serialVersionUID = 0;

		private ImageIcon folderSmallIcon = iconController.getFolderSmallIcon();

		private ImageIcon yellowBallIcon = iconController.getYellowBallIcon();

		private ImageIcon greenBallIcon = iconController.getGreenBallIcon();

		public Component getTreeCellRendererComponent(JTree tree,
				DefaultMutableTreeNode value, boolean sel, boolean expanded,
				boolean leaf, int row, boolean hasFocus) {
			super.getTreeCellRendererComponent(tree, value, sel, expanded,
					leaf, row, hasFocus);
			if (leaf) {
				Node node = objectsMap.get((DefaultMutableTreeNode) value);
				if (node != null) {
					if (node.getInformationType() == Node.DESCRIPTION_TYPE) {
						setIcon(yellowBallIcon);
					} else {
						setIcon(greenBallIcon);
					}

				} else {
					setIcon(folderSmallIcon);
				}
			} else {
				this.setOpenIcon(folderSmallIcon);
				this.setClosedIcon(folderSmallIcon);
			}
			return this;
		}
	}

	/**
	 * Shows the description nodes ({@link #DESCRIPTION_TYPE}) or the explanation nodes
	 * ({@link #EXPLANATION_TYPE}) of the network. Nodes already in the tree (found by description)
	 * are linked to it, the others are added at the top level.
	 * <br/>
	 * For a tree bound to a hierarchy (see {@link #createView(NodeHierarchy)}) and
	 * {@link #DESCRIPTION_TYPE}, this is done on the hierarchy
	 * ({@link NodeHierarchy#attachNodes(java.util.Collection)}), and the tree is rebuilt from it.
	 */
	public void setProbabilisticNetwork(SingleEntityNetwork net,
			boolean nodeType) {
		if (net != null && nodeHierarchy != null && nodeType == DESCRIPTION_TYPE) {
			this.net = net;
			nodeHierarchy.attachNodes(net.getDescriptionNodes());
			rebuildFromNodeHierarchy();
			return;
		}
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) getModel()
				.getRoot();

		if (net != null) {
			this.net = net;
			objectsMap.clear();
			ArrayList<Node> nos;
			if (nodeType == EXPLANATION_TYPE) {
				nos = net.getExplanationNodes();
			} else {
				nos = net.getDescriptionNodes();
			}
			int size = nos.size();
			for (int i = 0; i < size; i++) {
				Node node = (Node) nos.get(i);
				DefaultMutableTreeNode treeNode = findUserObject(node
						.getDescription(), root);
				if (treeNode != null) {
					objectsMap.put(treeNode, node);
				} else {
					DefaultMutableTreeNode newNode = new DefaultMutableTreeNode(
							node.getDescription());
					objectsMap.put(newNode, node);
					root.add(newNode);
				}
			}
			((DefaultTreeModel) getModel()).reload(root);
		}
	}

	private DefaultMutableTreeNode findUserObject(String treeNode,
			DefaultMutableTreeNode root) {
		Enumeration e = root.breadthFirstEnumeration();
		while (e.hasMoreElements()) {
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) e
					.nextElement();
			if (node.getUserObject().toString().equals(treeNode))
				return node;
		}
		return null;
	}

	/**
	 * Expande todos os nos da arvore.
	 * 
	 * @see JTree
	 */
	public void expandTree() {
		for (int i = 0; i < getRowCount(); i++) {
			expandRow(i);
		}
	}

	/**
	 * Retrai todos os nos da arvore.
	 * 
	 * @see JTree
	 */
	public void collapseTree() {
		for (int i = 0; i < getRowCount(); i++) {
			collapseRow(i);
		}
	}

	public JTree copyTree() {
		Stack<TreeNode> stack = new Stack<TreeNode>();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) getModel()
				.getRoot();
		DefaultMutableTreeNode newRoot = new DefaultMutableTreeNode(root
				.toString());
		JTree jTree = new JTree(newRoot);
		stack.push(root);
		int i;
		while (!stack.empty()) {
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) stack.pop();
			int size = node.getChildCount();
			TreeNode child;
			for (i = 0; i < size; i++) {
				child = node.getChildAt(i);
				DefaultMutableTreeNode mutableTreeNode = findUserObject(node
						.toString(), newRoot);
				if (mutableTreeNode != null)
					((DefaultTreeModel) jTree.getModel()).insertNodeInto(
							new DefaultMutableTreeNode(child.toString()),
							mutableTreeNode, mutableTreeNode.getChildCount());
				stack.push(child);
			}
		}
		return jTree;
	}

	public Node getNodeInformation(DefaultMutableTreeNode treeNode) {
		return objectsMap.get(treeNode);
	}

	/** is invoked when you are dragging over the DropSite */
	public void dragEnter(DropTargetDragEvent event) {
		event.acceptDrag(DnDConstants.ACTION_MOVE);
	}

	/** is invoked when you are exit the DropSite without dropping */
	public void dragExit(DropTargetEvent event) {
	}

	/** is invoked when a drag operation is going on */
	public void dragOver(DropTargetDragEvent event) {
	}

	/** a drop has occurred */
	public void drop(DropTargetDropEvent event) {
		try {
			Transferable transferable = event.getTransferable();

			if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
				String s = (String) transferable
						.getTransferData(DataFlavor.stringFlavor);
				// net is null until setProbabilisticNetwork is called
				Node draggedNode = (net == null) ? null : net.getNode(s);
				if (draggedNode != null) {
					DefaultMutableTreeNode root = (DefaultMutableTreeNode) getModel()
							.getRoot();
					DefaultMutableTreeNode treeNode = findUserObject(
							draggedNode.getDescription(), root);
					if (treeNode == null) {
						event.acceptDrop(DnDConstants.ACTION_MOVE);
						int informationType = draggedNode.getInformationType();
						if (informationType == Node.DESCRIPTION_TYPE) {
							draggedNode
									.setInformationType(Node.EXPLANATION_TYPE);
						} else {
							draggedNode
									.setInformationType(Node.DESCRIPTION_TYPE);
						}
						Point d = event.getLocation();
						TreePath treePath = getPathForLocation((int) d.getX(),
								(int) d.getY());
						if (treePath != null) {
							root = (DefaultMutableTreeNode) treePath
									.getLastPathComponent();
						}
						Node dum = getNodeInformation(root);
						DefaultTreeModel model = (DefaultTreeModel) getModel();
						DefaultMutableTreeNode newNode = new DefaultMutableTreeNode(
								draggedNode.getDescription());
						objectsMap.put(newNode, draggedNode);
						if (dum != null) {
							root = (DefaultMutableTreeNode) root.getParent();
						}
						root.add(newNode);
						model.reload(root);
						event.getDropTargetContext().dropComplete(true);
					}
				} else {
					event.rejectDrop();
				}
			}
		} catch (IOException ioe) {
    		Debug.println(getClass(), "Error during drop", ioe);
			System.err.println("Exception" + ioe.getMessage());
			event.rejectDrop();
		} catch (UnsupportedFlavorException ufe) {
    		Debug.println(getClass(), "Error during drop", ufe);
			System.err.println("Exception" + ufe.getMessage());
			event.rejectDrop();
		}
	}

	/** is invoked if the use modifies the current drop gesture */
	public void dropActionChanged(DropTargetDragEvent event) {
	}

	/** a drag gesture has been initiated */
	public void dragGestureRecognized(DragGestureEvent event) {
		DefaultMutableTreeNode selectedNode = (DefaultMutableTreeNode) getLastSelectedPathComponent();
		if (selectedNode != null) {
			Node node = getNodeInformation(selectedNode);
			if (node != null) {
				StringSelection text = new StringSelection(node.getName());
				endDrag = dragStep == null ? null : dragStep.get();
				// as the name suggests, starts the dragging
				dragSource.startDrag(event, DragSource.DefaultMoveDrop, text,
						this);
			}
		}
	}

	/**
	 * this message goes to DragSourceListener, informing it that the dragging
	 * has ended
	 */
	public void dragDropEnd(DragSourceDropEvent event) {
		if (event.getDropSuccess()) {
			((DefaultTreeModel) getModel())
					.removeNodeFromParent((DefaultMutableTreeNode) getLastSelectedPathComponent());
		}
		if (endDrag != null) {
			endDrag.run(); // the drop and this removal are one step; nothing changed records nothing
			endDrag = null;
		}
	}

	/**
	 * this message goes to DragSourceListener, informing it that the dragging
	 * has entered the DropSite
	 */
	public void dragEnter(DragSourceDragEvent event) {
	}

	/**
	 * this message goes to DragSourceListener, informing it that the dragging
	 * has exited the DropSite
	 */
	public void dragExit(DragSourceEvent event) {
	}

	/**
	 * this message goes to DragSourceListener, informing it that the dragging
	 * is currently ocurring over the DropSite
	 */
	public void dragOver(DragSourceDragEvent event) {
	}

	/** is invoked when the user changes the dropAction */
	public void dropActionChanged(DragSourceDragEvent event) {
	}

	/**
	 * Extracts all nodes managed by this class
	 * 
	 * @return list of those nodes
	 */
	public ArrayList<Node> getAllNodeInformations() {
		this.objectsMap.values().toArray();
		return new ArrayList<Node>(this.objectsMap.values());
	}
}
