package unbbayes.gui;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Rectangle;
import unbbayes.gui.util.Shortcuts;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import unbbayes.actions.NumericNodes;
import unbbayes.controller.NetworkController;
import unbbayes.controller.WindowAnswer;
import unbbayes.controller.IconController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.MissingUtilities;
import unbbayes.util.ArrayMap;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * @author Mário Henrique Paes Vieira
 */
public class EvidenceTree extends JTree {
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
	private SingleEntityNetwork net;
	private NumberFormat nf;

	/**
	 * The nodes whose rows the user collapsed; every other node row is expanded. Kept by
	 * node rather than by row index, so it survives a new order of the rows (issue #57).
	 */
	private final Set<Node> collapsedNodes = new HashSet<Node>();

	/**
	 * True while the tree expands or collapses rows itself (after it is rebuilt or sorted),
	 * so the expansion listener does not take that for a choice of the user.
	 */
	private transient boolean restoringExpansion;

	/**
	 * The order of the node rows; null to follow the user's choice,
	 * {@link EvidenceTreeOrder#getPreferred()} (issue #57).
	 */
	private EvidenceTreeOrder order;
	
	//Link DefaultMutableTreeNode <-> Node
	private ArrayMap<Object, Node> objectsMap = new ArrayMap<Object, Node>();

	/** Run after every {@link #updateTree} (#2589). */
	private final transient List<Runnable> updateListeners = new ArrayList<Runnable>();
     
	protected IconController iconController = IconController.getInstance();

    private final NetworkWindow netWindow; 
    
	private ResourceBundle resource = ResourceController.RS_GUI; 

	/** What an option of a decision shows instead of a number when another option was chosen (#3490). */
	static final String NOT_CHOSEN = "\u2013";

	/** The options that the findings behind the numbers rule out (#3490); see {@link #setFindingsShown}. */
	private transient Map<DecisionNode, Set<Integer>> impossibleOptions = Collections.emptyMap();

	/** What a row shows when the decision has no expected utilities yet (#3528), or a chance node has no answer (#4153). */
	static final String NOT_KNOWN = "?";

	/** The decisions without expected utilities, each with the reason, in the order in which they are made */
	private transient Map<DecisionNode, MissingUtilities> missingUtilities = Collections.emptyMap();
	/** The choice of each decision that was made when the numbers were calculated; see {@link #setFindingsShown}. */
	private transient Map<Node, Integer> choices = Collections.emptyMap();

	/** Cache of {@link #getStateNameColumnWidth(FontMetrics)}: the model it was measured on. */
	private transient Object nameColumnModel;
	/** Cache of {@link #getStateNameColumnWidth(FontMetrics)}: the font it was measured with. */
	private transient Font nameColumnFont;
	/** Cache of {@link #getStateNameColumnWidth(FontMetrics)}; negative when not measured. */
	private transient int nameColumnWidth = -1;
	
	/**
	 * by young
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION
	 */
	public String strTextOutputMode = TEXTOUTPUTMODEMODE_USE_NAME;
	
	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME
	 */
	@Deprecated
	public static final String TEXTOUTPUTMODEMODE_USE_NAME		= "UseName";
	
	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION
	 */
	@Deprecated
	public static final String TEXTOUTPUTMODEMODE_USE_DESC		= "UseDescription";

//	private ILikelihoodEvidenceDialogBuilder likelihoodEvidenceDialogBuilder = new LikelihoodEvidenceDialogBuilder(); 
	private ILikelihoodEvidenceDialogBuilder likelihoodEvidenceDialogBuilder = new ConditionalLikelihoodEvidenceDialogBuilder(); 
	/** The dialog for an algorithm that takes new probabilities, see {@link #getLikelihoodEvidenceDialogBuilder()} */
	private ILikelihoodEvidenceDialogBuilder newProbabilitiesDialogBuilder = new SoftEvidenceDialogBuilder();
	
		
	public EvidenceTree(SingleEntityNetwork sen, final NetworkWindow netWindow) {
		
		this.net = sen;
		this.netWindow = netWindow; 
		
		// the interface's locale, as the canvas cards use (#438): 9,24 in Portuguese
		nf = numberFormat(Locale.getDefault());

		// Rows styled like the canvas cards: type glyph and name, then one row per state
		// with its value and a probability bar (issue #33)
		setCellRenderer(new EvidenceTreeCellRenderer());

		// Remember which node rows the user expands or collapses (by double-click, the
		// toggle handle, or the CPT pane), so a rebuild or a new order keeps them
		addTreeExpansionListener(new TreeExpansionListener() {
			public void treeExpanded(TreeExpansionEvent event) {
				Node node = nodeOfPath(event.getPath());
				if (node != null && !restoringExpansion) {
					collapsedNodes.remove(node);
				}
			}
			public void treeCollapsed(TreeExpansionEvent event) {
				Node node = nodeOfPath(event.getPath());
				if (node != null && !restoringExpansion) {
					collapsedNodes.add(node);
				}
			}
		});

		// Mouse events for the evidence tree
		addMouseListener(new MouseAdapter() {
			public void mousePressed(MouseEvent e) {
				int selRow = getRowForLocation(e.getX(), e.getY());
				if (selRow == -1) {
					return;
				}

				TreePath selPath = getPathForLocation(e.getX(), e.getY());
				DefaultMutableTreeNode node =
					(DefaultMutableTreeNode) selPath.getLastPathComponent();

				if (node.isLeaf()) {
					if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
						showLikelihood(
							(DefaultMutableTreeNode) node.getParent());
					} else if (
						e.getClickCount() == 2
							&& (e.getModifiers() & MouseEvent.BUTTON1_MASK) != 0) {
						// if ctrl is pressed, then negative finding (an evidence "NOT" in the clicked state)
						// (⌘ on macOS, where Ctrl+click means right-click; Ctrl still works everywhere)
						if (Shortcuts.isMenuShortcutOrCtrlDown(e)) {
							// "NOT" (negative) evidence
							treeDoubleClick(node, true);
						} else {
							// normal evidence
							treeDoubleClick(node, false);
						}
						//by young
						Node newNode = getNodeMap(node);
						netWindow.getGraphPane().compiled(false, newNode);
					}
				} else {
					if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
						showLikelihood(node);
					}
					if (e.getClickCount() == 1) {
						Node newNode = getNodeMap(node);
						if (newNode != null) {
							netWindow.getGraphPane().selectNode(newNode);
							//by young
							netWindow.getGraphPane().compiled(false, newNode);
						}
					}
					// a double-click toggles the row (JTree's toggle click count); the
					// expansion listener records it in collapsedNodes
				}
			}
		});
		super.treeDidChange();

	}

	/** A double-click on a number, or on one of its rows, opens its small window (#4031), and doesn't close the row. */
	@Override
	protected void processMouseEvent(MouseEvent e) {
		if (e.getID() == MouseEvent.MOUSE_PRESSED && e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
				&& openNumber(getPathForLocation(e.getX(), e.getY()))) {
			e.consume();
			return;
		}
		super.processMouseEvent(e);
	}

	/** @return whether the row belongs to a number, whose small window is open now */
	private boolean openNumber(TreePath path) {
		DefaultMutableTreeNode row = path == null ? null : (DefaultMutableTreeNode) path.getLastPathComponent();
		Node node = row == null ? null : getNodeMap(row);
		if (node == null && row != null && row.getParent() != null) {
			node = getNodeMap((DefaultMutableTreeNode) row.getParent());
		}
		return node != null && netWindow.openNumber(node);
	}

	/** <i>Enter</i> does the same as a double-click. On other nodes it does what the look and feel does. */
	@Override
	protected boolean processKeyBinding(KeyStroke stroke, KeyEvent e, int condition, boolean pressed) {
		if (pressed && condition == WHEN_FOCUSED && e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_ENTER
				&& e.getModifiersEx() == 0 && openNumber(getSelectionPath())) {
			return true;
		}
		return super.processKeyBinding(stroke, e, condition, pressed);
	}

	/**
	 * Width of the state-name column of {@link EvidenceTreeCellRenderer}: the widest state
	 * name in the tree, capped at {@link EvidenceTreeCellRenderer#MAX_NAME_COLUMN}, so the
	 * values and bars of every state row line up.
	 * <p>
	 * Cached per tree model and font, since the renderer asks for it on every row; the model
	 * is replaced by {@link #updateTree(boolean)} whenever the names can change.
	 *
	 * @param fm metrics of the font the state names are drawn with
	 * @return the column width in pixels
	 */
	public int getStateNameColumnWidth(FontMetrics fm) {
		Object model = getModel();
		if (model == nameColumnModel && fm.getFont().equals(nameColumnFont) && nameColumnWidth >= 0) {
			return nameColumnWidth;
		}
		int width = 0;
		Object root = model == null ? null : getModel().getRoot();
		if (root instanceof DefaultMutableTreeNode) {
			Enumeration<?> e = ((DefaultMutableTreeNode) root).depthFirstEnumeration();
			while (e.hasMoreElements()) {
				DefaultMutableTreeNode n = (DefaultMutableTreeNode) e.nextElement();
				if (n.isLeaf() && n.getParent() != null && n.getParent() != root) {
					String name = EvidenceTreeCellRenderer.StateLabel.parse(String.valueOf(n.getUserObject())).name;
					width = Math.max(width, fm.stringWidth(name));
				}
			}
		}
		nameColumnModel = model;
		nameColumnFont = fm.getFont();
		nameColumnWidth = Math.min(EvidenceTreeCellRenderer.MAX_NAME_COLUMN, width);
		return nameColumnWidth;
	}

	/**
	 * Lets the renderer decide each row's height: node rows are taller than state rows
	 * (see {@link EvidenceTreeCellRenderer}). Look and feels set a fixed row height, and a
	 * theme switch installs it again, so this is done on every UI update.
	 */
	@Override
	public void updateUI() {
		super.updateUI();
		setRowHeight(0);
	}

	/**
	 * @deprecated use
	 *             {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)}
	 *             instead.
	 * @param str
	 *            : {@link EvidenceTree#TEXTOUTPUTMODEMODE_USE_DESC} or
	 *            {@link EvidenceTree#TEXTOUTPUTMODEMODE_USE_NAME}
	 */
	@Deprecated
	public void setTextOutputMode(String str) {
		//by young
		strTextOutputMode = str;
		updateTree(false);
	}
	

	/**
	 * @deprecated use
	 *             {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)}
	 *             instead.
	 * @return see {@link EvidenceTree#TEXTOUTPUTMODEMODE_USE_DESC} and
	 *            {@link EvidenceTree#TEXTOUTPUTMODEMODE_USE_NAME}.
	 */
	@Deprecated
	public String getTextOutputMode() {
		//by young
		return strTextOutputMode;
	}

	/**
	 *  Collapses every single nodes from a tree
	 *  
	 */
	public void collapseTree() {
		for (int i = 0; i < getRowCount(); i++) {
			collapseRow(i);
		}
		collapsedNodes.addAll(objectsMap.values());
	}

	/**
	 *  Expand all nodes of the tree
	 *
	 */
	public void expandTree() {
		for (int i = 0; i < getRowCount(); i++) {
			expandRow(i);
		}
		collapsedNodes.clear();
	}

	/**
	 * Expands or collapses every node row as the user left it ({@link #collapsedNodes}).
	 * Works on tree paths, not row numbers, so it does not depend on the order of the rows.
	 */
	private void restoreTree() {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) getModel().getRoot();
		boolean wasRestoring = restoringExpansion;
		restoringExpansion = true;
		try {
			for (int i = 0; i < root.getChildCount(); i++) {
				DefaultMutableTreeNode child = (DefaultMutableTreeNode) root.getChildAt(i);
				TreePath path = new TreePath(child.getPath());
				if (collapsedNodes.contains(getNodeMap(child))) {
					collapsePath(path);
				} else {
					expandPath(path);
				}
			}
		} finally {
			restoringExpansion = wasRestoring;
		}
	}
	
	/**
	 * Reset the evidence tree to its default: every node row expanded. Called before the
	 * network is compiled again, since its nodes may have changed.
	 */
	public void resetTree() {
		collapsedNodes.clear();
		setFindingsShown(false); // a network that is compiled has no findings
	}

	/**
	 * @return the order of the node rows: the one set with {@link #setOrder}, else the
	 *         user's choice ({@link EvidenceTreeOrder#getPreferred()}, by graph position
	 *         unless changed)
	 */
	public EvidenceTreeOrder getOrder() {
		return order != null ? order : EvidenceTreeOrder.getPreferred();
	}

	/**
	 * Orders the node rows of this tree only, whatever the user chose, and sorts the rows
	 * at once.
	 *
	 * @param order the order; null to follow the user's choice again (the default)
	 */
	public void setOrder(EvidenceTreeOrder order) {
		this.order = order;
		applyOrder();
	}

	/**
	 * Sorts the node rows again in {@link #getOrder()}, in place: the rows keep their text
	 * (including a finding entered but not yet propagated), their expanded or collapsed
	 * state and the selection, and the selected row is scrolled into view. Called when the
	 * order changes, and after evidence is entered when the order depends on it.
	 * <p>
	 * Rows are tied to their network nodes by object ({@link #getNodeMap}), never by
	 * position, so evidence entry, likelihood dialogs and the selection on the canvas keep
	 * working whatever the order.
	 */
	public void applyOrder() {
		Object rootObject = getModel() == null ? null : getModel().getRoot();
		if (!(rootObject instanceof DefaultMutableTreeNode)) {
			return;
		}
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) rootObject;

		// current rows, by network node (in file order, the order every sort expects)
		List<DefaultMutableTreeNode> rows = new ArrayList<DefaultMutableTreeNode>();
		List<Node> nodes = new ArrayList<Node>();
		List<Node> fileOrder = net.getNodesCopy();
		for (Node node : fileOrder) {
			DefaultMutableTreeNode row = rowOf(root, node);
			if (row != null && !rows.contains(row)) {
				rows.add(row);
				nodes.add(node);
			}
		}
		// rows without a network node (none in practice) stay at the end, as they are
		List<DefaultMutableTreeNode> sorted = new ArrayList<DefaultMutableTreeNode>();
		for (Node node : inOrder(nodes)) {
			sorted.add(rows.get(nodes.indexOf(node)));
		}
		for (int i = 0; i < root.getChildCount(); i++) {
			if (!sorted.contains(root.getChildAt(i))) {
				sorted.add((DefaultMutableTreeNode) root.getChildAt(i));
			}
		}

		boolean unchanged = sorted.size() == root.getChildCount();
		for (int i = 0; unchanged && i < sorted.size(); i++) {
			unchanged = sorted.get(i) == root.getChildAt(i);
		}
		if (unchanged) {
			return;
		}

		TreePath[] selection = getSelectionPaths();
		TreePath lead = getLeadSelectionPath();
		root.removeAllChildren();
		for (DefaultMutableTreeNode row : sorted) {
			root.add(row);
		}
		// reload collapses every row and clears the selection: put both back
		((DefaultTreeModel) getModel()).reload(root);
		restoreTree();
		if (selection != null) {
			setSelectionPaths(selection);
		}
		keepInView(lead);
	}

	/** @return whether the user's choice in the window of Core 5.0 counts, which has <i>Observed nodes on top</i> beside the order */
	private boolean isOrderOfList() {
		return order == null && WindowStyle.current() == WindowStyle.NEW;
	}

	private List<Node> inOrder(List<Node> nodes) {
		return isOrderOfList() ? EvidenceTreeOrder.sortForList(nodes, this::hasEvidence) : getOrder().sort(nodes, this::hasEvidence);
	}

	/** The row of a network node among the children of root, or null. */
	private DefaultMutableTreeNode rowOf(DefaultMutableTreeNode root, Node node) {
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode child = (DefaultMutableTreeNode) root.getChildAt(i);
			if (getNodeMap(child) == node) {
				return child;
			}
		}
		return null;
	}

	/** The network node of a node row, or of the node row a state row belongs to; else null. */
	Node nodeOfPath(TreePath path) {
		for (TreePath p = path; p != null; p = p.getParentPath()) {
			Object last = p.getLastPathComponent();
			if (last instanceof DefaultMutableTreeNode) {
				Node node = getNodeMap((DefaultMutableTreeNode) last);
				if (node != null) {
					return node;
				}
			}
		}
		return null;
	}

	/**
	 * Scrolls so the node row of the given path is visible. Only its node row is brought
	 * into view, not all its states, so the tree does not jump more than it must.
	 *
	 * @param path a selected path; nothing happens for null
	 */
	private void keepInView(TreePath path) {
		if (path == null) {
			return;
		}
		TreePath nodePath = path;
		while (nodePath.getParentPath() != null && nodePath.getPathCount() > 2) {
			nodePath = nodePath.getParentPath();
		}
		Rectangle bounds = getPathBounds(nodePath);
		if (bounds != null) {
			scrollRectToVisible(bounds);
		}
	}

	/**
	 *  Update the marginals on the tree
	 */
	public void updateTree(boolean reset) {

		// the network nodes selected now, to select them again in the new rows
		List<Node> selectedNodes = new ArrayList<Node>();
		TreePath[] oldSelection = getSelectionPaths();
		if (oldSelection != null) {
			for (TreePath path : oldSelection) {
				Node node = nodeOfPath(path);
				if (node != null && !selectedNodes.contains(node)) {
					selectedNodes.add(node);
				}
			}
		}

		DefaultMutableTreeNode root =
			(DefaultMutableTreeNode) getModel().getRoot();
		root.removeAllChildren();
		objectsMap.clear();
		// only the root label of the node hierarchy is used (its children are removed below);
		// read it from the model instead of building the deprecated Swing view (#66)
		DefaultTreeModel model =
			new DefaultTreeModel(
				new DefaultMutableTreeNode(net.getNodeHierarchy().getRoot().getLabel()));
	
		this.setModel(model);
		
		root = (DefaultMutableTreeNode) getModel().getRoot();
		
		//by young
		root.removeAllChildren();
		
		// node rows in the order chosen by the user (issue #57); file order before that
		List<Node> nodes = inOrder(net.getNodesCopy());
		int size = nodes.size();
		for (int i = 0; i < size; i++) {
			Node node = (Node) nodes.get(i);
			TreeVariable treeVariable = (TreeVariable) node;

			// by young
//			DefaultMutableTreeNode treeNode = null;
//			if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_NAME )
//				treeNode = findUserObject(node.getName(), root);
//			else
//			if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_DESC )
//				treeNode = findUserObject(node.getDescription(), root);
//			
//			if (treeNode == null) 
//			{
//				if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_NAME )
//					treeNode = new DefaultMutableTreeNode(node.getName());
//				else
//				if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_DESC )
//					treeNode = new DefaultMutableTreeNode(node.getDescription());
//				
//			 
//				root.add(treeNode);
//			}

			DefaultMutableTreeNode treeNode = findUserObject(node.getLabel(),
					root);
			if (treeNode == null) {
				treeNode = new DefaultMutableTreeNode(node.getLabel());
				root.add(treeNode);
			}

			objectsMap.put(treeNode, node);

			int statesSize = node.getStatesSize();

			Debug.println("new tree node " + treeNode.toString());

			if (NumericNodes.isNumber(node)) { // not its calculation steps (#4031)
				for (String row : rowsOf((ProbabilisticNode) node)) {
					treeNode.add(new DefaultMutableTreeNode(row));
				}
				continue;
			}

			for (int j = 0; j < statesSize; j++) {
				String stateLabel;
				if (withoutNumber(node, j) != null) {
					stateLabel = node.getStateAt(j) + ": " + withoutNumber(node, j);
				} else if (treeVariable.getType() == Node.PROBABILISTIC_NODE_TYPE) {
					stateLabel = node.getStateAt(j) + ": "
							+ nf.format(treeVariable.getMarginalAt(j) * 100.0);
				} else {
					stateLabel = node.getStateAt(j) + ": "
							+ nf.format(treeVariable.getMarginalAt(j));
				}

				treeNode.add(new DefaultMutableTreeNode(stateLabel));

				Debug.println("new tree node sub " + stateLabel);
			}

		}
		// the model was filled after setModel: measure the state names again
		nameColumnWidth = -1;
		restoreTree();
		((DefaultTreeModel) getModel()).reload(root);
		restoreTree();

		// select the same nodes again and keep the first in view
		List<TreePath> newSelection = new ArrayList<TreePath>();
		for (Node node : selectedNodes) {
			DefaultMutableTreeNode row = rowOf(root, node);
			if (row != null) {
				newSelection.add(new TreePath(row.getPath()));
			}
		}
		if (!newSelection.isEmpty()) {
			setSelectionPaths(newSelection.toArray(new TreePath[newSelection.size()]));
			keepInView(newSelection.get(0));
		}
		
		//by young
		netWindow.getGraphPane().compiled(reset, null);

		fireUpdateListeners();
	}

	/** @return the window's present answer; an empty one in a window of a plug-in that has no such controller */
	private WindowAnswer answer() {
		NetworkController controller = netWindow == null ? null : netWindow.getController();
		return controller == null || controller.getSENController() == null ? new WindowAnswer() : controller.getSENController().getAnswer();
	}

	private String[] rowsOf(ProbabilisticNode number) {
		NumericFinding observed = answer().getObserved(number);
		return observed == null ? NumberTexts.rows(answer().getNumber(number))
				: NumberTexts.observedRows(observed, number.getNumericPart().getType(), answer().getNumber(number));
	}

	/** @return whether a node has evidence of any kind, also on the value of a number, which the node itself doesn't know (#4031) */
	boolean hasEvidence(Node node) {
		return EvidenceTreeCellRenderer.hasEvidence(node) || answer().getObserved(node) != null;
	}

	/** Shows the numbers that took longer to calculate; the rest of the tree stays as it is (#4031). */
	public void updateNumbers() {
		DefaultTreeModel model = (DefaultTreeModel) getModel();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) model.getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
			Node node = getNodeMap(row);
			if (node != null && NumericNodes.isNumber(node)) {
				String[] rows = rowsOf((ProbabilisticNode) node);
				for (int j = 0; j < rows.length && j < row.getChildCount(); j++) {
					((DefaultMutableTreeNode) row.getChildAt(j)).setUserObject(rows[j]);
					model.nodeChanged(row.getChildAt(j));
				}
			}
		}
	}

	boolean isAnyApproximate() {
		return answer().isAnyApproximate();
	}

	/** @return whether what a row says about its node is close and not exact */
	boolean isApproximate(Node node) {
		return answer().isApproximate(node);
	}

	/**
	 * Says whether the numbers of the network include its findings. Call it after a propagation or a reset, before
	 * {@link #updateTree}: only then is it known which options of the decisions have no expected utility (#3490). A finding
	 * that is entered but not propagated yet changes nothing here.
	 *
	 * @param shown true after a propagation that gave an answer; false if the numbers are the ones without findings
	 */
	public void setFindingsShown(boolean shown) {
		impossibleOptions = shown ? answer().getImpossibleOptions(net) : Collections.<DecisionNode, Set<Integer>>emptyMap();
		missingUtilities = shown ? MissingUtilities.of(net) : Collections.<DecisionNode, MissingUtilities>emptyMap();
		choices = new HashMap<Node, Integer>();
		if (shown) {
			for (Node node : net.getNodes()) {
				if (node instanceof DecisionNode && ((DecisionNode) node).isMade()) {
					choices.put(node, ((DecisionNode) node).getChoice());
				}
			}
		}
	}

	/**
	 * @return a sentence for the status line about what has no number: that there is no answer for the evidence (#4153); what to do if
	 *         a decision has no expected utilities yet (#3528); or which options the findings rule out (#3490). Null if there is none
	 */
	public String getImpossibleOptionsText() {
		if (net.getNodes().stream().anyMatch(EvidenceTree::isWithoutAnswer)) {
			return resource.getString("noAnswerStatus");
		}
		if (!missingUtilities.isEmpty()) {
			return missingText(missingUtilities.keySet().iterator().next());
		}
		int count = 0;
		String text = null;
		for (Map.Entry<DecisionNode, Set<Integer>> entry : impossibleOptions.entrySet()) {
			for (int option : entry.getValue()) {
				count++;
				text = noNumberTooltip(entry.getKey(), option);
			}
		}
		return count > 1 ? MessageFormat.format(resource.getString("optionsImpossibleStatus"), count) : text;
	}

	/** @return true if some option shows the word for "impossible", so that the value column must have room for it */
	boolean hasImpossibleOptions() {
		return !impossibleOptions.isEmpty();
	}

	/** @return what a row shows instead of a number; null if it shows its number */
	String withoutNumber(Node node, int state) {
		if (impossibleOptions.containsKey(node) && impossibleOptions.get(node).contains(state)) {
			return resource.getString("optionImpossible");
		}
		if (choices.containsKey(node) && choices.get(node) != state) {
			return NOT_CHOSEN;
		}
		return missingUtilities.containsKey(node) || isWithoutAnswer(node) ? NOT_KNOWN : null;
	}

	private static boolean isWithoutAnswer(Node node) {
		return node instanceof TreeVariable && ((TreeVariable) node).isWithoutAnswer();
	}

	private String missingText(DecisionNode decision) {
		return missingUtilities.get(decision).getText(decision, Node::getLabel, ResourceController.newInstance().getDefaultLocale());
	}

	/** @return why a row shows {@link #withoutNumber} */
	String noNumberTooltip(Node node, int state) {
		if (isWithoutAnswer(node)) {
			return MessageFormat.format(resource.getString("noAnswerTooltip"), node.getLabel());
		}
		if (NOT_KNOWN.equals(withoutNumber(node, state))) {
			return missingText((DecisionNode) node);
		}
		return choices.containsKey(node)
				? MessageFormat.format(resource.getString("optionNotChosenTooltip"), node.getLabel(), node.getStateAt(choices.get(node)))
				: MessageFormat.format(resource.getString("optionImpossibleTooltip"), node.getLabel(), node.getStateAt(state));
	}

	/** Tells whoever shows something that depends on the findings that the beliefs include (the bounds display, #2589). */
	private void fireUpdateListeners() {
		for (Runnable listener : new ArrayList<Runnable>(updateListeners)) {
			listener.run();
		}
	}

	/**
	 * Runs {@code listener} on the Swing thread after every {@link #updateTree}: after a propagation, after a finding is
	 * removed and after the beliefs are reset (issue #2589). The tree is the one place every change of the beliefs passes
	 * through, so a display that goes with them listens here instead of on each button. Since 4.53.0, not when a
	 * double-click sets a finding: the beliefs don't include it until it is propagated (#2867).
	 *
	 * @param listener what to run; added once per call
	 */
	public void addUpdateListener(Runnable listener) {
		updateListeners.add(listener);
	}

	/** @param listener a listener given to {@link #addUpdateListener}; nothing happens if it is not there */
	public void removeUpdateListener(Runnable listener) {
		updateListeners.remove(listener);
	}
	
	//by young, modified
	public void selectTreeItemByNode(Node n)  {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) getModel().getRoot();
		
//		DefaultMutableTreeNode treeNode = null;
//		
//		if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_NAME )
//			treeNode = findUserObject(n.getName(), root);
//		else
//		if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_DESC )
//			treeNode = findUserObject(n.getDescription(), root);
		
		DefaultMutableTreeNode treeNode = findUserObject(n.getLabel(), root);
		
		if( treeNode != null ) {
			TreePath tp = new TreePath(treeNode.getPath());
	        expandPath(tp);
			scrollPathToVisible(tp);
			setSelectionPath(tp);
		}
	}
	
	//by young 
	public void selectTreeItemByState(Node node, String stateName) {
		DefaultMutableTreeNode parent = findUserObject(node);
		if (parent == null) {
			throw new IllegalArgumentException(
					"Unable to find an entry in this tree associated with the node "
							+ node);
		}
		if (NumericNodes.isNumber(node)) {
			return; // its rows aren't its states (#4031)
		}
		for (int i = 0; i < parent.getChildCount(); i++) {
			DefaultMutableTreeNode auxNode = (DefaultMutableTreeNode) parent
					.getChildAt(i);

			int n = parent.getIndex(auxNode);
			if (node.getStateAt(n).equals(stateName)) {
				treeDoubleClick(auxNode,
						// false means that this is not a "negative" evidence
						// (i.e. this is a normal evidence)
						false);
				return;
			}
		}
	}

	/**
	 * The format of the values in the tree: at most two decimals, the locale's decimal
	 * separator (a comma in Portuguese, #438) and no grouping, so a utility of 1234.5 is
	 * written {@code 1234,5} and never {@code 1.234,5}, which the renderer could not read.
	 *
	 * @param locale the locale of the interface
	 * @return a new format
	 */
	static NumberFormat numberFormat(Locale locale) {
		NumberFormat format = NumberFormat.getInstance(locale);
		format.setMaximumFractionDigits(2);
		format.setGroupingUsed(false);
		return format;
	}

	

	/**
	 * Modify the numbers format
	 *
	 * @param local local of number's format.
	 */
	public void setNumberFormat(Locale local) {
		nf = numberFormat(local);
	}

	private DefaultMutableTreeNode findUserObject(Node node) {
//		String name = null;
//		if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_NAME )
//			name = node.getName();
//		else
//		if( getTextOutputMode() == TEXTOUTPUTMODEMODE_USE_DESC )
//			name = node.getDescription();
//		
//		return findUserObject( name );
		
		return findUserObject( node.getLabel() );
	}
	
	private DefaultMutableTreeNode findUserObject(String treeNode)
	{
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) getModel().getRoot();
		return findUserObject( treeNode, root );
	}
	
	private DefaultMutableTreeNode findUserObject(
		String treeNode,
		DefaultMutableTreeNode root) {
		Enumeration e = root.breadthFirstEnumeration();
		while (e.hasMoreElements()) {
			DefaultMutableTreeNode node =
				(DefaultMutableTreeNode) e.nextElement();
			if (node.getUserObject().toString().equals(treeNode)) {
				return node;
			}
		}
		return null;
	}

	/**
	 * Add a evidence
	 *
	 * @param  treeNode  path to the state be set as evidence
	 * @param isNegativeEvidence : if set to true, all states except for the state in treeNode will be considered as a evidence (i.e. the treeNode
	 * will be considered as a "negative" evidence - an evidence about probability "NOT" in the given state).
	 * @see             TreePath
	 */
	private void treeDoubleClick(DefaultMutableTreeNode treeNode, boolean isNegativeEvidence) {
		DefaultMutableTreeNode parent =
			(DefaultMutableTreeNode) ((treeNode).getParent());
		Object obj = objectsMap.get((DefaultMutableTreeNode) parent);
		if (obj != null && !NumericNodes.isNumber((Node) obj)) { // the rows of a number aren't states
			TreeVariable node = (TreeVariable) obj;

			if ((node.getInformationType() == Node.DESCRIPTION_TYPE) || (node.getInformationType() == Node.EXPLANATION_TYPE)) {
				for (int i = 0; i < parent.getChildCount(); i++) {
					DefaultMutableTreeNode auxNode =
						(DefaultMutableTreeNode) parent.getChildAt(i);
					auxNode.setUserObject(node.getStateAt(i) + (isNegativeEvidence?": 100":": 0"));
				}

				if (node.getType() == Node.PROBABILISTIC_NODE_TYPE) {
					treeNode.setUserObject(						
						node.getStateAt(parent.getIndex(treeNode)) + (isNegativeEvidence?": 0":": 100"));
				} else {
					treeNode.setUserObject(
						node.getStateAt(parent.getIndex(treeNode)) + ": **");
				}
				node.addFinding(parent.getIndex(treeNode), isNegativeEvidence);
				((DefaultTreeModel) getModel()).reload(parent);
				// "evidence first" moves the node up now, not only after propagation
				applyOrderIfEvidenceMatters();
				
				//by young
				netWindow.getGraphPane().selectNode(node);
				netWindow.evidenceEntered();
				// the update listeners wait for the propagation, like the beliefs (#2867)
			}
		}
	}

	/**
	 * Whether a row's node can have likelihood evidence (#291): only a chance node ({@link ProbabilisticNode}) can. The
	 * right-click gesture that opens the likelihood dialog is ignored for any other node, such as a decision or a
	 * utility node of an influence diagram.
	 *
	 * @param mapped the node a tree row stands for, or null when the row has none
	 * @return true when {@code mapped} is a chance node and not a number, for which the engine has no uncertain evidence
	 */
	static boolean takesLikelihood(Object mapped) {
		return mapped instanceof ProbabilisticNode && !NumericNodes.isNumber((Node) mapped);
	}

	/**
	 *  Open a new modal window for input the values for the likelihood
	 *
	 * @param  node 
	 */
	private void showLikelihood(final DefaultMutableTreeNode node) {
		try {
			// Only chance nodes take likelihood evidence (#291): a decision or utility node has none, and casting it made
			// a right-click on its state show "DecisionNode cannot be cast to ProbabilisticNode". Do nothing for those.
			if (!takesLikelihood(objectsMap.get(node))) {
				return;
			}
			final ProbabilisticNode auxProbNode = (ProbabilisticNode) objectsMap.get(node);
			
			if (   (auxProbNode != null)
				&& (auxProbNode.getInformationType() == Node.DESCRIPTION_TYPE)) {
				
				// build panel
				JDialog likelihoodDialog = this.getLikelihoodEvidenceDialogBuilder().buildDialog(net, auxProbNode, this.netWindow.getGraphPane());
				likelihoodDialog.setLocationRelativeTo(null);	//place at the center
				likelihoodDialog.pack();
				
				// add listener to update marginal when prompted
				likelihoodDialog.addComponentListener(new ComponentListener() {
					public void componentShown(ComponentEvent e) {}
					public void componentResized(ComponentEvent e) {}
					public void componentMoved(ComponentEvent e) {}
					public void componentHidden(ComponentEvent e) {
						if (auxProbNode.hasLikelihood()) {
							//Reset text with the values of probabilities 
							if (auxProbNode.getLikelihood().length == node.getChildCount()) {
								// Unconditional evidence 
								for (int i = 0; i < node.getChildCount(); i++) {
									DefaultMutableTreeNode auxNode = (DefaultMutableTreeNode) node.getChildAt(i);
									String str = (String) auxNode.getUserObject();
									auxNode.setUserObject(
											str.substring(0, str.lastIndexOf(':') + 1)
											+ nf.format(auxProbNode.getLikelihood()[i] * 100));
								}
							} else {
								// conditional evidence
								for (int i = 0; i < node.getChildCount(); i++) {
									DefaultMutableTreeNode auxNode = (DefaultMutableTreeNode) node.getChildAt(i);
									String str = (String) auxNode.getUserObject();
									auxNode.setUserObject(
											str.substring(0, str.lastIndexOf(':') + 1)
											+ "*");
								}
							}
							
							((DefaultTreeModel) getModel()).reload(node);
							applyOrderIfEvidenceMatters();
						}
					}
				});
				
				likelihoodDialog.setVisible(true);
				netWindow.evidenceEntered();
				

				
				
//				int i;
//				JPanel panel = new JPanel();
//				JTable table = new JTable(auxProbNode.getStatesSize(), 2); 
//				for (i = 0; i < auxProbNode.getStatesSize(); i++) {
//					table.setValueAt(auxProbNode.getStateAt(i), i, 0);
//					table.setValueAt("100", i, 1);
//				}
//				JLabel label = new JLabel(auxProbNode.toString());
//				panel.add(label);
//				panel.add(table);
//				
//				//Ask the user the confirmation
//				int option = JOptionPane.showConfirmDialog(
////						this.netWindow.getDesktopPane(),
//						this.netWindow,
//						panel,
//						resource.getString("likelihoodName"),
//						JOptionPane.OK_CANCEL_OPTION);
//				
//				// commit changes
//				if (option == JOptionPane.OK_OPTION) {
//					//Get the original probabilities values
//					DefaultMutableTreeNode auxNode;
//					
//					float[] stateProbabilities = new float[auxProbNode.getStatesSize()];
//					
//					try {
//						for (i = 0; i < auxProbNode.getStatesSize(); i++) {
//							stateProbabilities[i] = 
//								nf.parse((String) table.getValueAt(i, 1)).floatValue();
//						}
//					} catch (ParseException e) {
//						System.err.println(e.getMessage());
//						return;
//					}
//					
//					//Get the total probability 
//					float totalProbability = 0; 
//					for (i = 0; i < auxProbNode.getStatesSize(); i++) {
//						totalProbability += stateProbabilities[i];
//					}
//					
//					if (totalProbability == 0.0) {
//						System.err.println("likelihoodException");
//						return;
//					}
//					
//					//Normalize the probabilities values
//					// Also verify the state that has the highest probability
//					for (i = 0; i < auxProbNode.getStatesSize(); i++) {
//						stateProbabilities[i] = stateProbabilities[i] / totalProbability;
//					}
//					
//					
//					//Reset text with the values of probabilities 
//					String str;
//					for (i = 0; i < node.getChildCount(); i++) {
//						auxNode = (DefaultMutableTreeNode) node.getChildAt(i);
//						str = (String) auxNode.getUserObject();
//						auxNode.setUserObject(
//								str.substring(0, str.lastIndexOf(':') + 1)
//								+ nf.format(stateProbabilities[i] * 100));
//					}
//					
////					auxProbNode.addFinding(1);
//					auxProbNode.addLikeliHood(stateProbabilities);
//					((DefaultTreeModel) getModel()).reload(node);
//				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Error when showing likelihood", e);
			JOptionPane.showMessageDialog(this, e.getMessage(), resource.getString("error"), JOptionPane.WARNING_MESSAGE);
		}
		
	}

	/**
	 * Sorts the rows again if the order depends on evidence ({@link EvidenceTreeOrder#EVIDENCE_FIRST}),
	 * after evidence was entered without rebuilding the tree.
	 */
	private void applyOrderIfEvidenceMatters() {
		if (isOrderOfList() ? EvidenceTreeOrder.isObservedOnTop() : getOrder().dependsOnEvidence()) {
			applyOrder();
		}
	}

	/**
	 * @param node a row of this tree
	 * @return the network node shown by a node row; null for state rows and unknown rows.
	 *         Rows map to nodes by object, so this works whatever the order of the rows.
	 */
	public Node getNodeMap(DefaultMutableTreeNode node) {
		Object obj = objectsMap.get(node);
		if (obj != null) {
			return (Node) obj;
		}
		return null;
	}

	/**
	 * This object is used by {@link #showLikelihood(DefaultMutableTreeNode)} in order to display a dialogue
	 * to a user in order to insert likelihood evidence. It is used while the algorithm takes the numbers that this dialog asks for:
	 * new probabilities for a {@link SoftEvidenceDialogBuilder}, and likelihoods for any other. So it can't choose what the numbers
	 * mean (#4289).
	 * @param likelihoodEvidenceDialogBuilder the likelihoodEvidenceDialogBuilder to set
	 */
	public void setLikelihoodEvidenceDialogBuilder(
			ILikelihoodEvidenceDialogBuilder likelihoodEvidenceDialogBuilder) {
		if (likelihoodEvidenceDialogBuilder instanceof SoftEvidenceDialogBuilder) {
			this.newProbabilitiesDialogBuilder = likelihoodEvidenceDialogBuilder;
		} else {
			this.likelihoodEvidenceDialogBuilder = likelihoodEvidenceDialogBuilder;
		}
	}

	/**
	 * This object is used by {@link #showLikelihood(DefaultMutableTreeNode)} in order to display a dialogue
	 * to a user in order to insert likelihood evidence. The algorithm that is chosen now decides which one it is, so that both mean
	 * the same by the numbers (#4289).
	 * @return the dialog for new probabilities if the algorithm takes those, else the one for likelihoods
	 */
	public ILikelihoodEvidenceDialogBuilder getLikelihoodEvidenceDialogBuilder() {
		NetworkController controller = netWindow == null ? null : netWindow.getController();
		IInferenceAlgorithm algorithm = controller == null ? null : controller.getInferenceAlgorithm();
		return algorithm != null && algorithm.takesNewProbabilities() ? newProbabilitiesDialogBuilder : likelihoodEvidenceDialogBuilder;
	}
}
