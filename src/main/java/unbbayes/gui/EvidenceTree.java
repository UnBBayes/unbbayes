package unbbayes.gui;

import java.awt.Font;
import java.awt.FontMetrics;
import unbbayes.gui.util.Shortcuts;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import unbbayes.controller.IconController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ArrayMap;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * @author Mário Henrique Paes Vieira
 */
public class EvidenceTree extends JTree {
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
	private SingleEntityNetwork net;
	private NumberFormat nf;
	private boolean[] expandedNodes;
	
	//Link DefaultMutableTreeNode <-> Node
	private ArrayMap<Object, Node> objectsMap = new ArrayMap<Object, Node>();
     
	protected IconController iconController = IconController.getInstance();

    private final NetworkWindow netWindow; 
    
	private ResourceBundle resource = ResourceController.RS_GUI; 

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
	
		
	public EvidenceTree(SingleEntityNetwork sen, final NetworkWindow netWindow) {
		
		this.net = sen;
		this.netWindow = netWindow; 
		
		nf = NumberFormat.getInstance(Locale.US);
		nf.setMaximumFractionDigits(2);

		// Rows styled like the canvas cards: type glyph and name, then one row per state
		// with its value and a probability bar (issue #33)
		setCellRenderer(new EvidenceTreeCellRenderer());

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
					} else if (e.getClickCount() == 2) {
						DefaultMutableTreeNode root = (DefaultMutableTreeNode)getModel().getRoot();
						int index = root.getIndex(node);
						expandedNodes[index] = ! expandedNodes[index];
						/*
						Node newNode = getNodeMap(node);
						if (newNode != null) {
						  index = net.getNodeIndex(newNode.getName());
						  Debug.println(newNode+" "+index);
						  expandedNodes[index] = ! expandedNodes[index];
						}
						*/
					}
				}
			}
		});
		super.treeDidChange();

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

		for (int i = 0; i < expandedNodes.length; i++) {
			expandedNodes[i] = false;
		}
	}

	/**
	 *  Expand all nodes of the tree
	 *
	 */
	public void expandTree() {
		for (int i = 0; i < getRowCount(); i++) {
			expandRow(i);
		}

		for (int i = 0; i < expandedNodes.length; i++) {
			expandedNodes[i] = true;
		}
	}

	private void restoreTree() {
		for (int i = expandedNodes.length-1; i >= 0; i--) {
			if (expandedNodes[i]) {
				expandRow(i);
			} else {
				collapseRow(i);
			}
		}
	}
	
	/**
	 * Reset the evidence tree to its default.
	 */
	public void resetTree() {
		expandedNodes = null;
	}

	/**
	 *  Update the marginals on the tree
	 */
	public void updateTree(boolean reset) {

		if (expandedNodes == null) {
			expandedNodes = new boolean[net.getNodesCopy().size()];
			for (int i = 0; i < expandedNodes.length; i++) {
				expandedNodes[i] = true;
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
		
		ArrayList<Node> nodes = net.getNodesCopy();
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

			for (int j = 0; j < statesSize; j++) {
				String stateLabel;
				if (treeVariable.getType() == Node.PROBABILISTIC_NODE_TYPE) {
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
		
		
		//by young
		netWindow.getGraphPane().compiled(reset, null);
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
	 * Modify the numbers format
	 *
	 * @param local local of number's format.
	 */
	public void setNumberFormat(Locale local) {
		nf = NumberFormat.getInstance(local);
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
		if (obj != null) {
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
				
				//by young
				netWindow.getGraphPane().selectNode(node);
			}
		}
	}

	/**
	 *  Open a new modal window for input the values for the likelihood
	 *
	 * @param  node 
	 */
	private void showLikelihood(final DefaultMutableTreeNode node) {
		try {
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
						}
					}
				});
				
				likelihoodDialog.setVisible(true);
				

				
				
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

	public Node getNodeMap(DefaultMutableTreeNode node) {
		Object obj = objectsMap.get(node);
		if (obj != null) {
			return (Node) obj;
		}
		return null;
	}

	/**
	 * This object is used by {@link #showLikelihood(DefaultMutableTreeNode)} in order to display a dialogue
	 * to a user in order to insert likelihood evidence.
	 * @param likelihoodEvidenceDialogBuilder the likelihoodEvidenceDialogBuilder to set
	 */
	public void setLikelihoodEvidenceDialogBuilder(
			ILikelihoodEvidenceDialogBuilder likelihoodEvidenceDialogBuilder) {
		this.likelihoodEvidenceDialogBuilder = likelihoodEvidenceDialogBuilder;
	}

	/**
	 * This object is used by {@link #showLikelihood(DefaultMutableTreeNode)} in order to display a dialogue
	 * to a user in order to insert likelihood evidence.
	 * @return the likelihoodEvidenceDialogBuilder
	 */
	public ILikelihoodEvidenceDialogBuilder getLikelihoodEvidenceDialogBuilder() {
		return likelihoodEvidenceDialogBuilder;
	}
}
