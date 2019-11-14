/**
 * 
 */
package unbbayes.gui.mebn;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;
import javax.swing.ListSelectionModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeSelectionModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import unbbayes.controller.mebn.IconController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.auxiliary.ListCellRenderer;
import unbbayes.gui.mebn.auxiliary.MebnToolkit;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.ResidentNode;

/**
 * Panel to edit list of equivalent nodes
 * 
 * @author cardialfly
 * @see ResidentNode#addEquivalentNode(ResidentNode)
 */
public class EditAliasNodePanel extends JPanel {

	@SuppressWarnings("deprecation")
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());

	private MEBNController controller;

	private JList<IResidentNode> currentAliasesJList;

	private DefaultListModel<IResidentNode> currentAliasesListModel;

	private InputInstanceOfTree nodeTree;

	private IconController iconController = IconController.getInstance();

	private JButton addButton;

	private JButton removeButton;

	public EditAliasNodePanel(MEBNController controller) {

		super();
		this.controller = controller;

		this.setBorder(MebnToolkit.getBorderForTabPanel(resource.getString("AliasTitle")));

		nodeTree = new InputInstanceOfTree(controller);
		// disable listener related to input node
		for (MouseListener l : nodeTree.getInsertedListeners()) {
			nodeTree.removeMouseListener(l);
		}
		nodeTree.getInsertedListeners().clear();
		
		// include a mouse listener that will add alias to resident node
		MouseListener aliasListener = new MouseAdapter() {
			public void mousePressed(MouseEvent e) {
				// don't do anything if no selection is provided
				if (nodeTree.getRowForLocation(e.getX(), e.getY()) == -1) {
					return;
				}

				TreePath selPath = nodeTree.getPathForLocation(e.getX(), e.getY());
				DefaultMutableTreeNode nodeInTree = (DefaultMutableTreeNode) selPath.getLastPathComponent();
				
				// only consider leaves
				if (nodeInTree.isLeaf()) {
					ResidentNode alias = (ResidentNode) nodeInTree.getUserObject();
					// detect double-click
					if (e.getClickCount() == 2 
							&& e.getModifiers() == MouseEvent.BUTTON1_MASK) {

						ResidentNode resident = getController().getResidentNodeActive();
						try {
							if (resident.getAllEquivalentNodes().contains(alias)) {
								// remove existing alias
								getController().removeEquivalentResidentNode(resident, alias);
							} else {
								// insert alias
								getController().addEquivalentResidentNode(resident, alias);
							}
						} catch (Exception ex) {
							JOptionPane.showMessageDialog(null, ex.getMessage(), "MEBN Construction Error",
									JOptionPane.ERROR_MESSAGE);
						}
					}
				}
				updateList();
			}
		};
		nodeTree.addMouseListener(aliasListener);
		nodeTree.getInsertedListeners().add(aliasListener);

		JScrollPane inputInstanceOfTreeScroll = new JScrollPane(nodeTree);
		inputInstanceOfTreeScroll.setBorder(MebnToolkit.getBorderForTabPanel(resource.getString("SelectAliasBorderLabel")));

		currentAliasesListModel = new DefaultListModel<IResidentNode>();
		currentAliasesJList = new JList<>(currentAliasesListModel);
		currentAliasesJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		currentAliasesJList.setCellRenderer(new ListCellRenderer(iconController .getYellowNodeIcon()));
		currentAliasesJList.setBorder(MebnToolkit.getBorderForTabPanel(resource.getString("EquivalentNodesTitle")));
		
		// add listener that will remove equivalent node from list
		aliasListener = new MouseAdapter() {
			public void mousePressed(MouseEvent e) {
				// detect double-click
				if (e.getClickCount() == 2 
						&& e.getModifiers() == MouseEvent.BUTTON1_MASK) {
					// get the node selected in list
					IResidentNode selectedResident = currentAliasesJList.getSelectedValue();
					// get the node selected in canvas
					IResidentNode mainResident = getController().getActiveResidentNode();
					
					// don't do anything if no selection is provided
					if (selectedResident == null
							|| mainResident == null) {
						return;
					}
					
					getController().removeEquivalentResidentNode(mainResident, selectedResident);
					updateUI();
				}
				
			}
		};
		currentAliasesJList.addMouseListener(aliasListener);
		nodeTree.getInsertedListeners().add(aliasListener);
		
		
		// create buttons to add/remove aliases
		JToolBar buttonsBar = new JToolBar(JToolBar.HORIZONTAL);
		addButton = new JButton(iconController.getMoreIcon());
		addButton.setToolTipText(resource.getString("AddAliasToolTip"));
		removeButton = new JButton(iconController.getLessIcon());
		removeButton.setToolTipText(resource.getString("RemoveAliasToolTip"));
		buttonsBar.add(addButton);
		buttonsBar.add(removeButton);
		
		// add listeners to above buttons
		addButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					// extract selection in tree and currently selected resident node
					Object selection = getNodeTree().getSelectionPath().getLastPathComponent();
					IResidentNode activeNode = getController().getActiveResidentNode();
					if (selection == null
							|| activeNode == null) {
						// nothing to do
						return;
					}
					// add equivalent
					if (selection instanceof IResidentNode) {
						getController().addEquivalentResidentNode(activeNode, (IResidentNode) selection);
					} else if (selection instanceof DefaultMutableTreeNode) {
						getController().addEquivalentResidentNode(activeNode, (IResidentNode) ((DefaultMutableTreeNode)selection).getUserObject());
					}
					
					// refresh list of aliases
					updateList();
				} catch (Exception exc) {/*Ignore exception*/}
			}
		});
		
		removeButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					// extract selection in list and currently selected resident node
					IResidentNode selection = getCurrentAliasesJList().getSelectedValue();
					IResidentNode activeNode = getController().getActiveResidentNode();
					if (selection == null
							|| activeNode == null) {
						// nothing to do
						return;
					}
					// remove relationship
					getController().removeEquivalentResidentNode(activeNode, selection);
					
					// refresh list of aliases
					updateList();
				} catch (Exception exc) {/*Ignore exception*/}
			}
		});

		// the list of options for resident node
		ResidentPaneOptions options = new ResidentPaneOptions(this.controller);
		this.setLayout(new BorderLayout());
		this.add(options, BorderLayout.NORTH);

		// split pane with resident node tree and list of current nodes
		this.add(new JSplitPane(JSplitPane.VERTICAL_SPLIT, inputInstanceOfTreeScroll,
				new JScrollPane(currentAliasesJList)), BorderLayout.CENTER);
		
		this.add(buttonsBar, BorderLayout.SOUTH);

		updateUI();
	}

	public void updateTree() {

		if (controller == null) {
			return;
		}
		nodeTree.updateTree();
		nodeTree.expandTree();
		
		nodeTree.repaint();
	}

	public void updateList() {

		if (controller == null) {
			return;
		}

		// extract the selected node
		ResidentNode resident = controller.getResidentNodeActive();
		if (resident == null) {
			return;
		}
		
		// actually refill list
		currentAliasesListModel.clear();
		for (IResidentNode alias : resident.getAllEquivalentNodes()) {
			currentAliasesListModel.addElement(alias);
		}

		currentAliasesJList.updateUI();
		currentAliasesJList.repaint();
	}

	@Override
	public void updateUI() {
		super.updateUI();

		updateList();
		updateTree();
		
		repaint();
	}

	/**
	 * @return the nodeTree
	 */
	public InputInstanceOfTree getNodeTree() {
		return nodeTree;
	}

	/**
	 * @param nodeTree the nodeTree to set
	 */
	public void setNodeTree(InputInstanceOfTree nodeTree) {
		this.nodeTree = nodeTree;
	}

	/**
	 * @return the controller
	 */
	public MEBNController getController() {
		return controller;
	}

	/**
	 * @param controller the controller to set
	 */
	public void setController(MEBNController controller) {
		this.controller = controller;
	}

	/**
	 * @return the currentAliasesListModel
	 */
	public DefaultListModel<IResidentNode> getCurrentAliasesListModel() {
		return currentAliasesListModel;
	}

	/**
	 * @param currentAliasesListModel the currentAliasesListModel to set
	 */
	public void setCurrentAliasesListModel(DefaultListModel<IResidentNode> currentAliasesListModel) {
		this.currentAliasesListModel = currentAliasesListModel;
	}

	/**
	 * @return the currentAliasesJList
	 */
	public JList<IResidentNode> getCurrentAliasesJList() {
		return currentAliasesJList;
	}

	/**
	 * @param currentAliasesJList the currentAliasesJList to set
	 */
	public void setCurrentAliasesJList(JList<IResidentNode> currentAliasesJList) {
		this.currentAliasesJList = currentAliasesJList;
	}

	/**
	 * @return the addButton
	 */
	public JButton getAddButton() {
		return addButton;
	}

	/**
	 * @param addButton the addButton to set
	 */
	public void setAddButton(JButton addButton) {
		this.addButton = addButton;
	}

	/**
	 * @return the removeButton
	 */
	public JButton getRemoveButton() {
		return removeButton;
	}

	/**
	 * @param removeButton the removeButton to set
	 */
	public void setRemoveButton(JButton removeButton) {
		this.removeButton = removeButton;
	}

}
