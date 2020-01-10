/*
 *  UnBBayes
 *  Copyright (C) 2002, 2008 Universidade de Brasilia - http://www.unb.br
 *
 *  This file is part of UnBBayes.
 *
 *  UnBBayes is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  UnBBayes is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with UnBBayes.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package unbbayes.gui.mebn;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.ImageIcon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.MutableTreeNode;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;

import unbbayes.controller.IconController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.MTheoryTree.FilteredTreeModel;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.util.ArrayMap;
import unbbayes.util.ResourceController;

/**
 * Tree of the components of the MTheory. Show the MFrags and your 
 * nodes: resident nodes, input nodes and context nodes. 
 */

public class MTheoryTree extends JTree {

	private static final long serialVersionUID = 1L;
	private MultiEntityBayesianNetwork net;

	/*
	 * Contains the relation between the nodes of the tree and the objects of
	 * MTheory that it represent. 
	 */
	private ArrayMap<DefaultMutableTreeNode, Object> nodeTreeMap = new ArrayMap<DefaultMutableTreeNode, Object>(); 	
	private ArrayMap<Object, DefaultMutableTreeNode> inverseNodeMap = new ArrayMap<Object, DefaultMutableTreeNode>();
	
	private Object objectSelected; 
	
	private JPopupMenu popup;
	
	private JPopupMenu popupMFrag; 
	private JPopupMenu popupNode; 
	

	protected IconController iconController = IconController.getInstance();

	public static final String INITIAL_NODE_NAME = "this_is_a_pog_for_permited_names_really_" +
			"very_very_large_because_of_a_bug_in_java_5_that_dont_atualize_the_" +
			"size_of_the_label_of_tree";  
	
	private DefaultMutableTreeNode root; 
	
    private final MEBNController mebnController;	
    private final MEBNGraphPane graphPane;
    
	/** Load resource file from this package */
  	private static ResourceBundle resource =  ResourceController.newInstance().getBundle(
			unbbayes.gui.mebn.resources.Resources.class.getName());;
  
  	/**
  	 * 
  	 * Constructor that delegates to {@link #MTheoryTree(MEBNController, MEBNGraphPane, TreeModel)}
  	 * with null as the {@link TreeModel}
  	 * 
  	 * Pre-requisites: controller should have a MEBN
  	 */
	public MTheoryTree(final MEBNController controller, MEBNGraphPane graphPane) {
		this(controller, graphPane, null);
	}
	
	/**
	 * Default constructor initializing fields.
	 * @param controller
	 * @param graphPane
	 * @param treeModel : tree model to use. If null, {@link DefaultTreeModel} will be used
	 * 
	 * @see FilteredTreeModel
	 */
	public MTheoryTree(final MEBNController controller, MEBNGraphPane graphPane, TreeModel treeModel) {
		
		this.mebnController = controller; 
		this.net = controller.getMultiEntityBayesianNetwork();
		this.graphPane = graphPane; 
		
		/*----------------- build tree --------------------------*/ 
		
		setCellRenderer(new MTheoryTreeCellRenderer());
		
		
		root = new DefaultMutableTreeNode(INITIAL_NODE_NAME);
		if (treeModel == null) {
			// initialize to default if not set
			treeModel = new DefaultTreeModel(root);
		} else {
			root = (DefaultMutableTreeNode) treeModel.getRoot();
		}
	    setModel(treeModel);

	}
	
	private void createPopupMenuMFrag(){
		
		popupMFrag = new JPopupMenu(); 
		
		JMenuItem itemOpen =     new JMenuItem(resource.getString("menuOpen")); 
		JMenuItem itemDelete =   new JMenuItem(resource.getString("menuDelete")); 
		JMenuItem itemContext =  new JMenuItem(resource.getString("menuAddContext"));
		JMenuItem itemInput =    new JMenuItem(resource.getString("menuAddInput")); 
		JMenuItem itemResident = new JMenuItem(resource.getString("menuAddResident"));

		itemOpen.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent ae){
				mebnController.setCurrentMFrag((MFrag)objectSelected);
			}
		}); 
		
		itemDelete.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent ae){
				mebnController.removeDomainMFrag((MFrag)objectSelected); 
				repaint(); 
			}
		}); 		
		
		itemContext.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent ae){
				mebnController.setCurrentMFrag((MFrag)objectSelected);
				mebnController.setActionGraphCreateContextNode(); 
			}
		}); 
		
		itemInput.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent ae){
				mebnController.setCurrentMFrag((MFrag)objectSelected);
				mebnController.setActionGraphCreateInputNode();  				
			}
		}); 
		
		itemResident.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent ae){
				mebnController.setCurrentMFrag((MFrag)objectSelected);
				mebnController.setActionGraphCreateResidentNode();  								
			}
		}); 		
		
		popupMFrag.add(itemOpen); 
		popupMFrag.add(itemDelete); 
		popupMFrag.add(itemContext); 
		popupMFrag.add(itemResident); 
		popupMFrag.add(itemInput); 
	}

	private void createPopupMenuNode(){
		
		popupNode = new JPopupMenu(); 
		
		JMenuItem itemDelete =   new JMenuItem(resource.getString("menuDelete")); 

		itemDelete.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent ae){
				mebnController.deleteSelected(objectSelected); 
				//by young
				mebnController.getScreen().getGraphPane().update(); 
			}
		}); 		
		
		popupNode.add(itemDelete); 
	}
	
	private void createPopupMenu() {
		popup = new JPopupMenu();
		
		JMenuItem itemAddDomainMFrag = new JMenuItem(resource.getString("menuAddDomainMFrag"));
		itemAddDomainMFrag.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae)
            {   
            	mebnController.insertDomainMFrag(); 
            }
        });
		
        popup.add(itemAddDomainMFrag);
	}

	
	private void createTree() {
		
		List<MFrag> mFragList = net.getMFragList();
		
		for (MFrag mFrag : mFragList) {
			
			DefaultMutableTreeNode mFragTreeNode = new DefaultMutableTreeNode(INITIAL_NODE_NAME);
			root.add(mFragTreeNode);
//			scrollPathToVisible(new TreePath(mFragTreeNode.getPath()));
			mFragTreeNode.setUserObject(mFrag); 
			inverseNodeMap.put(mFrag, mFragTreeNode); 
			nodeTreeMap.put(mFragTreeNode, mFrag); 

			//Resident Nodes
			List<ResidentNode> residentNodeList = mFrag.getResidentNodeList(); 
			for(ResidentNode residentNode: residentNodeList){
				DefaultMutableTreeNode treeNodeChild = new DefaultMutableTreeNode(INITIAL_NODE_NAME);
				mFragTreeNode.add(treeNodeChild); 
//				scrollPathToVisible(new TreePath(treeNodeChild.getPath()));
				treeNodeChild.setUserObject(residentNode); 
				nodeTreeMap.put(treeNodeChild, residentNode);     
				inverseNodeMap.put(residentNode, treeNodeChild); 
			}

			//Input Nodes
			List<InputNode> inputNodeList = mFrag.getInputNodeList(); 
			for(InputNode inputNode: inputNodeList){
				DefaultMutableTreeNode treeNodeChild; 
				treeNodeChild = new DefaultMutableTreeNode(INITIAL_NODE_NAME);
				mFragTreeNode.add(treeNodeChild); 
//				scrollPathToVisible(new TreePath(treeNodeChild.getPath()));
				treeNodeChild.setUserObject(inputNode); 
				nodeTreeMap.put(treeNodeChild, inputNode);     
				inverseNodeMap.put(inputNode, treeNodeChild); 
			}

			//Context Nodes
			List<ContextNode> contextNodeList = mFrag.getContextNodeList(); 
			for(ContextNode contextNode: contextNodeList){
				DefaultMutableTreeNode treeNodeChild = new DefaultMutableTreeNode(INITIAL_NODE_NAME);
				mFragTreeNode.add(treeNodeChild); 
//				scrollPathToVisible(new TreePath(treeNodeChild.getPath()));
				treeNodeChild.setUserObject(contextNode); 
				nodeTreeMap.put(treeNodeChild, contextNode);  
				inverseNodeMap.put(contextNode, treeNodeChild); 
			}			    
			
		}
		
		for(int i = 0 ; i < this.getRowCount(); i++){
			this.expandRow(i); 
		}
	}

	/**
	 * Add a MFrag to the Tree how child of the Root node
	 */
	public void addMFrag(MFrag mFrag){
		resetFilter();
		
		DefaultMutableTreeNode newChild = new DefaultMutableTreeNode(INITIAL_NODE_NAME); 
		
		((DefaultTreeModel)getModel()).insertNodeInto(newChild, root, 
				root.getChildCount()); 
		
		scrollPathToVisible(new TreePath(newChild.getPath()));
		
		newChild.setUserObject(mFrag); 
		
		nodeTreeMap.put(newChild, mFrag); 
		inverseNodeMap.put(mFrag, newChild); 
		
		scrollPathToVisible(new TreePath(newChild.getPath()));
		
//		repaint(); 
		super.treeDidChange();
	}
	
	private void resetFilter() {
		TreeModel model = getModel();
		if (model instanceof FilteredTreeModel) {
			((FilteredTreeModel) model).getFilterTextField().setText("");
		}
	}

	/**
	 * Add a node into the tree how child of a MFrag
	 * 
	 * @param mFrag
	 * @param node
	 */
	public void addNode(MFrag mFrag, Node node){
		resetFilter();
		
		DefaultMutableTreeNode nodeFather = inverseNodeMap.get(mFrag);
		DefaultMutableTreeNode newChild = new DefaultMutableTreeNode(INITIAL_NODE_NAME); 
		((DefaultTreeModel)getModel()).insertNodeInto(newChild, nodeFather, 
				nodeFather.getChildCount()); 

		scrollPathToVisible(new TreePath(newChild.getPath()));
		
		newChild.setUserObject(node); 
		
		nodeFather.add(newChild);
		nodeTreeMap.put(newChild, (Node)node); 
		inverseNodeMap.put(node, newChild); 
		
		scrollPathToVisible(new TreePath(newChild.getPath()));

		repaint(); 
	}
	
	public void removeMFrag(MFrag mFrag){
		resetFilter();
		
		DefaultMutableTreeNode treeNode = inverseNodeMap.get(mFrag); 
		
		//remove childs
		if(treeNode.getChildCount() != 0){
			for(int i = 0; i < treeNode.getChildCount(); i++){
				((DefaultTreeModel)getModel()).removeNodeFromParent(
						(MutableTreeNode)treeNode.getChildAt(0)); 
			}
		}
		
		//remove mFrag node
		((DefaultTreeModel)getModel()).removeNodeFromParent(treeNode); 

		repaint(); 
	}
	
	public void removeNode(Node node){
		resetFilter();
		
		DefaultMutableTreeNode treeNode = inverseNodeMap.get(node); 
		if(treeNode != null
				&& treeNode.getParent() != null){
			((DefaultTreeModel)getModel()).removeNodeFromParent(treeNode); 
		}
		repaint(); 
	}
	
	public void renameNode(Node node){
		DefaultMutableTreeNode treeNode = inverseNodeMap.get(node); 
		scrollPathToVisible(new TreePath(treeNode.getPath()));
		repaint(); 
	}
	
	public void renameMFrag(MFrag mFrag){
		DefaultMutableTreeNode treeNode = inverseNodeMap.get(mFrag); 
		scrollPathToVisible(new TreePath(treeNode.getPath()));
		repaint(); 
	}
	
	public void renameMTheory(String name){
		root.setUserObject(name); 
		scrollPathToVisible(new TreePath(root.getPath()));
		repaint(); 
	}
	
	
	
	@Override
	public void setModel(TreeModel newModel) {
		
		TreeModel oldModel = getModel();
		
		super.setModel(newModel);
		
		if (oldModel != null
				&& newModel != null
				&& newModel != oldModel) {
			// update tree if model has changed
			
			root = (DefaultMutableTreeNode) newModel.getRoot();
			
			scrollPathToVisible(new TreePath(root.getPath()));
			
			root.setUserObject(net.getName());
			
			createTree();
			
			scrollPathToVisible(new TreePath(root.getPath()));
			
			//Popups for each node
			createPopupMenu();
			createPopupMenuMFrag(); 
			createPopupMenuNode(); 
			
			addMouseListener(new MousePressedListener()); 
			
			super.treeDidChange();
		}
	}
	

	/**
	 * Expands all rows in this tree.
	 */
	public void expandTree() {
		for (int row = 0; row < getRowCount(); row++) {
			expandRow(row);
		}
	}
	
	/**
	 * Listener for the events of mouse in the tree
	 * @author Laecio Lima dos Santos
	 *
	 */
	private class MousePressedListener extends MouseAdapter{

		public void mousePressed(MouseEvent e) {
			
			int selRow = getRowForLocation(e.getX(), e.getY());
			if (selRow == -1) {
				return;
			}

			TreePath selPath = getPathForLocation(e.getX(), e.getY());
			DefaultMutableTreeNode mutableTreeNode = (DefaultMutableTreeNode) selPath
					.getLastPathComponent();

			if (mutableTreeNode.isLeaf()) {
				
				Object nodeLeaf = nodeTreeMap.get(mutableTreeNode); 
				objectSelected = nodeLeaf; 
				
				if (nodeLeaf instanceof MFrag){
					if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
						
						popupMFrag.setEnabled(true);
						popupMFrag.show(e.getComponent(),e.getX(),e.getY());
						
					} else if (e.getClickCount() == 2
							&& e.getModifiers() == MouseEvent.BUTTON1_MASK) {
						
						mebnController.setCurrentMFrag((MFrag)nodeLeaf); 
						
					} else if (e.getClickCount() == 1) {
						
					}
				}
				else{
					if (nodeLeaf instanceof IMultiEntityNode){
						if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
							
							popupNode.setEnabled(true);
							popupNode.show(e.getComponent(),e.getX(),e.getY());
						
						} else if (e.getClickCount() == 2
								&& e.getModifiers() == MouseEvent.BUTTON1_MASK) {
							 
							Object fatherNode = objectSelected;
							TreeNode treeNode = mutableTreeNode; 
							
							while (!(fatherNode instanceof MFrag)){
								treeNode = treeNode.getParent(); 
								fatherNode = nodeTreeMap.get(treeNode); 
							}
							
							mebnController.setCurrentMFrag((MFrag)fatherNode); 
							mebnController.selectNode((Node)objectSelected); 
							
						} else if (e.getClickCount() == 1) {
							
						}
					}					
				}
				
				
			} 
			else { //Not is a leaf 
				
				Object nodeSelected = nodeTreeMap.get(mutableTreeNode); 
				objectSelected = nodeSelected; 
				
				if (nodeSelected instanceof MFrag){
					if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
						
						popupMFrag.setEnabled(true);
						popupMFrag.show(e.getComponent(),e.getX(),e.getY());
					
					} else if (e.getClickCount() == 2
							&& e.getModifiers() == MouseEvent.BUTTON1_MASK) {
						
						mebnController.setCurrentMFrag((MFrag)nodeSelected);
						MTheoryTree.this.expandRow(selRow);
						
					} else if (e.getClickCount() == 1) {
					    
						//Do nothing
						
					}
				}
				else{
					if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
						
						if (e.getModifiers() == MouseEvent.BUTTON3_MASK) {
							popup.setEnabled(true);
							popup.show(e.getComponent(),e.getX(),e.getY());
						}
						
					}
					if (e.getClickCount() == 1) {
						
						//Do nothing
						
					} else if (e.getClickCount() == 2) {

						//Do nothing
						
					}
				}
			}
		}
	}

	
	private class MTheoryTreeCellRenderer extends DefaultTreeCellRenderer {

		/** Serialization runtime version number */
		private static final long serialVersionUID = 0;

		private ImageIcon contextNodeIcon = iconController.getGreenNodeIcon();
		private ImageIcon residentNodeIcon = iconController.getYellowNodeIcon(); 
		private ImageIcon inputNodeIcon = iconController.getGrayNodeIcon(); 
		
		private ImageIcon orangeNodeIcon = iconController.getOrangeNodeIcon(); 
		private ImageIcon mTheoryNodeIcon = iconController.getMTheoryNodeIcon(); 
		
		public Component getTreeCellRendererComponent(JTree tree, Object value,
				boolean sel, boolean expanded, boolean leaf, int row,
				boolean hasFocus) {
			
			super.getTreeCellRendererComponent(tree, value, sel, expanded,
					leaf, row, hasFocus);
			
			Object obj = nodeTreeMap.get(value);
			
			if (leaf) {

				if (obj != null) {
					
					if (obj instanceof IResidentNode){ 
						setIcon(residentNodeIcon);
						}
										
					else{
						if (obj instanceof InputNode){
							setIcon(inputNodeIcon); 
						}
						else{ 
							if (obj instanceof ContextNode){
						       setIcon(contextNodeIcon);
							}
							else{ 
                                if (obj instanceof MFrag){ 
								   setIcon(orangeNodeIcon); 
                                }
                                else{
                                	setIcon(mTheoryNodeIcon); 
                                }
							}
						}
					}
				} else {
					setOpenIcon(mTheoryNodeIcon);
					setClosedIcon(mTheoryNodeIcon);                	 
					setIcon(mTheoryNodeIcon); 
				}
				
			} else {
                if (obj instanceof MFrag){ 
    				setOpenIcon(orangeNodeIcon);
    				setClosedIcon(orangeNodeIcon);
    				setIcon(orangeNodeIcon);
                 }
                 else{
     				setOpenIcon(mTheoryNodeIcon);
    				setClosedIcon(mTheoryNodeIcon);                	 
                 	setIcon(mTheoryNodeIcon); 
                 }	
			}
			
			return this;
		}
	}
	
	

	/**
	 * This is a tree model that supports node filtering.
	 * 
	 * @author cardialfly
	 *
	 */
	public class FilteredTreeModel extends DefaultTreeModel {

		private static final long serialVersionUID = 1063790913331621994L;
		
//		private final TreeModel treeModel;
		private String filter;

		private JTextField filterTextField;

		public FilteredTreeModel(TreeNode root, JTextField filterTextField) {
//			super((TreeNode) treeModel.getRoot());
			super(root);
			this.setFilterTextField(filterTextField);
//			this.treeModel = treeModel;
			this.filter = "";
		}

//		public TreeModel getTreeModel() {
//			return treeModel;
//		}

		public void setFilter(String filter) {
			if (filter != null) {
				filter = filter.trim();
			}
			this.filter = filter;
			
//			DefaultTreeModel treeModel = (DefaultTreeModel) this.getTreeModel();
//			treeModel.reload();
			reload();
			
			expandTree();
		}
		

		protected boolean recursiveMatch(final Object node, final String filter) {
			
			// will match if filter is null or empty
			boolean matches = true;
			if (filter != null && !filter.isEmpty()) {
				matches = node.toString().toUpperCase().contains(filter.toUpperCase());
			}
			
			if (matches) {
				return true;
			}
			
//			int childCount = treeModel.getChildCount(node);
			int childCount = super.getChildCount(node);

			for (int i = 0; i < childCount; i++) {

//				Object child = treeModel.getChild(node, i);
				Object child = super.getChild(node, i);

				matches |= recursiveMatch(child, filter);

				if (matches) {
					return true;
				}
				
			}

			return matches;
		}

//		@Override
//		public Object getRoot() {
//			return treeModel.getRoot();
//		}

		@Override
		public Object getChild(final Object parent, final int index) {
			int count = 0;
//			int childCount = treeModel.getChildCount(parent);
			int childCount = super.getChildCount(parent);
			for (int i = 0; i < childCount; i++) {
//				Object child = treeModel.getChild(parent, i);
				Object child = super.getChild(parent, i);
				if (recursiveMatch(child, filter)) {
					if (count == index) {
						return child;
					}
					count++;
				}
			}
			return null;
		}

		@Override
		public int getChildCount(final Object parent) {
			int count = 0;
//			int childCount = treeModel.getChildCount(parent);
			int childCount = super.getChildCount(parent);
			for (int i = 0; i < childCount; i++) {
//				Object child = treeModel.getChild(parent, i);
				Object child = super.getChild(parent, i);
				if (recursiveMatch(child, filter)) {
					count++;
				}
			}
			return count;
		}

//		@Override
//		public boolean isLeaf(final Object node) {
//			return treeModel.isLeaf(node);
//		}

//		@Override
//		public void valueForPathChanged(final TreePath path, final Object newValue) {
//			treeModel.valueForPathChanged(path, newValue);
//		}

		@Override
		public int getIndexOfChild(final Object parent, final Object childToFind) {
//			int childCount = treeModel.getChildCount(parent);
			int childCount = super.getChildCount(parent);
			for (int i = 0; i < childCount; i++) {
//				Object child = treeModel.getChild(parent, i);
				Object child = super.getChild(parent, i);
				if (recursiveMatch(child, filter)) {
					if (childToFind.equals(child)) {
						return i;
					}
				}
			}
			return -1;
		}

		/**
		 * @return the filterTextField
		 */
		public JTextField getFilterTextField() {
			return filterTextField;
		}

		/**
		 * @param filterTextField the filterTextField to set
		 */
		public void setFilterTextField(JTextField filterTextField) {
			this.filterTextField = filterTextField;
			

	        // add listener to filter text field
			this.filterTextField.getDocument().addDocumentListener(new DocumentListener() {
				@Override
				public void removeUpdate(DocumentEvent e) {
					// run the same routine of changeUpdate
					this.changedUpdate(e);
				}
				
				@Override
				public void insertUpdate(DocumentEvent e) {
					// run the same routine of changeUpdate
					this.changedUpdate(e);
				}
				
				@Override
				public void changedUpdate(DocumentEvent e) {
					// update filter in tree model
					TreeModel treeModel = getModel();
					if (treeModel instanceof FilteredTreeModel) {
						
						String filterText = FilteredTreeModel.this.filterTextField.getText();
						
						((FilteredTreeModel) treeModel).setFilter(filterText);
						
						if (filterText != null 
								&& !filterText.trim().isEmpty()) {
							MTheoryTree.this.setBackground(new Color(255, 255, 200));
						} else {
							MTheoryTree.this.setBackground(Color.WHITE);
						}
					}
					
				}
			});
		}

//		@Override
//		public void addTreeModelListener(final TreeModelListener l) {
//			treeModel.addTreeModelListener(l);
//		}
//
//		@Override
//		public void removeTreeModelListener(final TreeModelListener l) {
//			treeModel.removeTreeModelListener(l);
//		}
		
		
	}

}