package unbbayes.gui;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.undo.AbstractUndoableEdit;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.undo.HierarchyEdit;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;

import unbbayes.controller.IconController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.util.Debug;


/**
 * @author Mário Henrique Paes Vieira (mariohpv@bol.com.br)
 * @version $1.0 $ (04/11/2002)
 */

public class HierarchicDefinitionPane extends JPanel
{
  /** Serialization runtime version number */
  private static final long serialVersionUID = 0;	
	
  private JSplitPane centerPanel;
  private JScrollPane descriptionScrollPane;
  private JScrollPane explanationScrollPane;
  private HierarchicTree hierarchicTree;
  private DefaultTreeModel model;
  private SingleEntityNetwork net;
  private HierarchicTree explanationTree;
  private NetworkWindow netWindow;
  private JPanel bottomPanel;
  private JPanel topPanel;
  private JButton deleteButton;
  private JButton renameButton;
  private JButton addFolderButton;
  private JToolBar jToolBar;
  private JButton expand;
  private JButton edit;
  private JButton collapse;
  private JLabel statusBar;
  private DefaultMutableTreeNode selectedNode;
  protected IconController iconController = IconController.getInstance();

  /** Load resource file from this package */
  private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
		  unbbayes.gui.resources.GuiResources.class.getName());

  public HierarchicDefinitionPane(SingleEntityNetwork net, NetworkWindow netWindow)
  {
    super();
    this.net = net;
    this.netWindow = netWindow;
    this.setLayout(new BorderLayout());

    jToolBar       = new JToolBar();
    jToolBar.setBorder(null);
    jToolBar.setFloatable(false);
    topPanel       = new JPanel(new GridLayout(0,1));
    centerPanel    = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
    bottomPanel    = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 1));
    statusBar      = new JLabel("Definicao da hierarquia");
    // this pane's own view of the network's node hierarchy (#66): edits are written back to
    // the network, and the network keeps no reference to this view
    hierarchicTree = HierarchicTree.createView(net.getNodeHierarchy());

    //cria botoes que serao usados nodeList toolbars
    deleteButton        = new JButton(iconController.getDeleteFolderIcon());
    renameButton        = new JButton(iconController.getRenameFolderIcon());
    addFolderButton     = new JButton(iconController.getAddFolderIcon());
    expand              = new JButton(iconController.getExpandIcon());
    edit                = new JButton(iconController.getEditIcon());
    collapse            = new JButton(iconController.getColapseIcon());

    //seta tooltip para esses botoes
    deleteButton.setToolTipText("Delete Folder");
    renameButton.setToolTipText("Rename Folder");
    addFolderButton.setToolTipText("Add Folder");
    expand.setToolTipText(resource.getString("expandToolTip"));
    edit.setToolTipText(resource.getString("editToolTip"));
    collapse.setToolTipText(resource.getString("collapseToolTip"));

    deleteButton.addActionListener(new ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        deleteButton_actionPerformed(e);
      }
    });

    renameButton.addActionListener(new ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        renameButton_actionPerformed(e);
      }
    });

    addFolderButton.addActionListener(new ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        addFolderButton_actionPerformed(e);
      }
    });

    expand.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        hierarchicTree.expandTree();
      }
    });

    edit.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        edit_actionPerformed(e);
      }
    });

    collapse.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        hierarchicTree.collapseTree();
      }
    });

    //trata os eventos de mouse para a arvore de hierarquia
    hierarchicTree.addMouseListener(new MouseAdapter()
    {
      private int oldRow = -1;

      public void mousePressed(MouseEvent e)
      {
        int selRow = hierarchicTree.getRowForLocation(e.getX(), e.getY());
        explanationTree.clearSelection();
        if (selRow == -1)
        {
          return;
        }
        else
        {
          if ((oldRow != -1) && (selRow == oldRow))
          {
            hierarchicTree.clearSelection();
            oldRow = -1;
          }
          else
          {
            oldRow = selRow;
          }
        }
      }
    });

    //coloca botoes no toolbar e edte no painel principal
    jToolBar.add(expand);
    jToolBar.add(collapse);

    jToolBar.addSeparator();

    jToolBar.add(addFolderButton, null);

    jToolBar.addSeparator();

    jToolBar.add(renameButton, null);
    jToolBar.add(deleteButton, null);

    jToolBar.addSeparator();

    jToolBar.add(edit, null);
    topPanel.add(jToolBar, BorderLayout.CENTER);

    //adiciona panels ao centerPanel
    descriptionScrollPane = new JScrollPane();
    explanationScrollPane = new JScrollPane();
    centerPanel.add(descriptionScrollPane,JSplitPane.TOP);
    centerPanel.add(explanationScrollPane,JSplitPane.BOTTOM);

    // Definicao da arvore de explanacao
    DefaultMutableTreeNode root = new DefaultMutableTreeNode("root");
    DefaultTreeModel explanationModel = new DefaultTreeModel(root);
    explanationTree = new HierarchicTree(explanationModel);
    hierarchicTree.setDragStep(this::beginStep);
    explanationTree.setDragStep(this::beginStep);

    explanationScrollPane.getViewport().add(explanationTree, null);

    //trata os eventos de mouse para a arvore de explanacao
    explanationTree.addMouseListener(new MouseAdapter()
    {
      private int oldRow = -1;

      public void mousePressed(MouseEvent e)
      {
        int selRow = explanationTree.getRowForLocation(e.getX(), e.getY());
        hierarchicTree.clearSelection();
        if (selRow == -1)
        {
          return;
        }
        else
        {
          if ((oldRow != -1) && (selRow == oldRow))
          {
            explanationTree.clearSelection();
            oldRow = -1;
          }
          else
          {
            oldRow = selRow;
          }
        }
      }

    });

    // adiciona o statusBar ao bottomPanel
    bottomPanel.add(statusBar);

    //adiciona containers para o contentPane
    this.add(topPanel, BorderLayout.NORTH);
    this.add(centerPanel, BorderLayout.CENTER);
    this.add(bottomPanel, BorderLayout.SOUTH);
    setVisible(true);

    updateExplanationTree();
  }

  /**
   * Shows the network's node hierarchy (and its explanation nodes) again: links the hierarchy to
   * the description nodes, adding the missing ones at its top level, and rebuilds both trees.
   * Called each time the pane is shown, and after a folder is deleted.
   */
  public void updateExplanationTree()
  {
    if (hierarchicTree.getNodeHierarchy() != net.getNodeHierarchy())
    {
      // the network's hierarchy was replaced (e.g. by SingleEntityNetwork#setNodeHierarchy)
      hierarchicTree.bindTo(net.getNodeHierarchy());
    }

    hierarchicTree.setProbabilisticNetwork(net,HierarchicTree.DESCRIPTION_TYPE);
    model = (DefaultTreeModel)hierarchicTree.getModel();
    descriptionScrollPane.getViewport().removeAll();
    descriptionScrollPane.getViewport().add(hierarchicTree, null);
    hierarchicTree.expandTree();

    // listed anew: after Undo a node may have stopped being an explanation node
    ((DefaultMutableTreeNode)explanationTree.getModel().getRoot()).removeAllChildren();
    ((DefaultTreeModel)explanationTree.getModel()).reload();
    explanationTree.setProbabilisticNetwork(net,HierarchicTree.EXPLANATION_TYPE);
    explanationScrollPane.getViewport().removeAll();
    explanationScrollPane.getViewport().add(explanationTree, null);

    centerPanel.setDividerLocation(0.5);
  }

  private void deleteButton_actionPerformed(ActionEvent e)
  {
    selectedNode = (DefaultMutableTreeNode)hierarchicTree.getLastSelectedPathComponent();
    if (selectedNode != null)
    {
      asOneStep(() ->
      {
      Enumeration enumeration = selectedNode.breadthFirstEnumeration();
      while (enumeration.hasMoreElements())
      {
        DefaultMutableTreeNode treeNode = (DefaultMutableTreeNode)enumeration.nextElement();
        Debug.println(treeNode.toString());
        Node node = hierarchicTree.getNodeInformation(treeNode);
        if (node != null)
        {
          node.setInformationType(Node.EXPLANATION_TYPE);
        }
      }
      // a folder goes once, with what is in it
      if (hierarchicTree.getNodeInformation(selectedNode) == null && selectedNode.getParent() != null)
      {
        model.removeNodeFromParent(selectedNode);
      }
      });
      updateExplanationTree();
    }
  }

  private void renameButton_actionPerformed(ActionEvent e)
  {
    selectedNode = (DefaultMutableTreeNode)hierarchicTree.getLastSelectedPathComponent();
    if (selectedNode != null)
    {
      disableButtons();
      String newNodeName = JOptionPane.showInternalInputDialog(this,"","New Folder Name",JOptionPane.QUESTION_MESSAGE);
      enableButtons();
      rename(hierarchicTree, selectedNode, newNodeName);
    }
    selectedNode = (DefaultMutableTreeNode)explanationTree.getLastSelectedPathComponent();
    if (selectedNode != null)
    {
      disableButtons();
      String newNodeName = JOptionPane.showInternalInputDialog(this,"","New Folder Name",JOptionPane.QUESTION_MESSAGE);
      enableButtons();
      rename(explanationTree, selectedNode, newNodeName);
    }
  }
  /**
   * Gives a folder, or the node a leaf stands for, another name: one step of Undo, with the node's name in the tree (#4973).
   *
   * @param newName the name typed, or null or empty when none was
   */
  void rename(HierarchicTree tree, DefaultMutableTreeNode treeNode, String newName)
  {
    if (newName == null || newName.equals(""))
    {
      return;
    }
    asOneStep(() ->
    {
      Node node = tree.getNodeInformation(treeNode);
      if (node != null)
      {
        node.setDescription(newName);
      }
      if (node != null || tree == hierarchicTree)
      {
        treeNode.setUserObject(newName);
        DefaultTreeModel shown = (DefaultTreeModel)tree.getModel();
        shown.reload(tree == hierarchicTree ? treeNode : (TreeNode)shown.getRoot());
      }
    });
  }
  private void addFolderButton_actionPerformed(ActionEvent e)
  {
    selectedNode = (DefaultMutableTreeNode)hierarchicTree.getLastSelectedPathComponent();
    Node node = hierarchicTree.getNodeInformation(selectedNode);
    if (node == null)
    {
      disableButtons();
      String newNodeName = JOptionPane.showInternalInputDialog(this,"",
          selectedNode == null ? "Add Top Folder" : "Add Child Folder",JOptionPane.QUESTION_MESSAGE);
      enableButtons();
      addFolder(selectedNode, newNodeName);
    }
  }
  /**
   * Adds a folder, as one step of Undo (#4973).
   *
   * @param parent the folder to add it to, or null for the top
   * @param name the name typed, or null or empty when none was
   */
  void addFolder(DefaultMutableTreeNode parent, String name)
  {
    if (name != null && !name.equals(""))
    {
      asOneStep(() -> insertNewNode(parent == null ? (DefaultMutableTreeNode)model.getRoot() : parent, name));
    }
  }
  /** Runs a change of the folders, or of their nodes, and records what it changed as one step of Undo. */
  private void asOneStep(Runnable change)
  {
    Runnable end = beginStep();
    change.run();
    end.run();
  }
  /** @return what records, when run, everything changed since now as one step of Undo; a drag between the trees ends later */
  Runnable beginStep()
  {
    NodeHierarchy before = HierarchyEdit.capture(net);
    Map<Node, List<Object>> nodesBefore = nodeSettings();
    return () -> record(before, nodesBefore);
  }
  private void record(NodeHierarchy before, Map<Node, List<Object>> nodesBefore)
  {
    GraphPane pane = netWindow.getGraphPane();
    Runnable refresh = () ->
    {
      pane.getStepRefresh().run();
      updateExplanationTree();
    };
    String stepName = unbbayes.util.ResourceController.newInstance()
        .getBundle(unbbayes.actions.resources.ActionResources.class.getName()).getString("hierarchyEdit");
    HierarchyEdit folders = HierarchyEdit.between(net, before, stepName, null);
    Map<Node, List<Object>> nodesAfter = nodeSettings();
    nodesBefore.entrySet().removeIf(each -> each.getValue().equals(nodesAfter.get(each.getKey())));
    nodesAfter.keySet().retainAll(nodesBefore.keySet());
    if (folders == null && nodesBefore.isEmpty())
    {
      return;
    }
    pane.recordStep(new AbstractUndoableEdit()
    {
      private static final long serialVersionUID = 1L;

      @Override
      public void undo()
      {
        super.undo();
        if (folders != null)
        {
          folders.undo();
        }
        apply(nodesBefore);
        refresh.run();
      }

      @Override
      public void redo()
      {
        super.redo();
        if (folders != null)
        {
          folders.redo();
        }
        apply(nodesAfter);
        refresh.run();
      }

      @Override
      public String getPresentationName()
      {
        return stepName;
      }
    });
  }
  /** What the buttons here can change in each node: its full name and whether it is an explanation node. */
  private Map<Node, List<Object>> nodeSettings()
  {
    Map<Node, List<Object>> settings = new IdentityHashMap<Node, List<Object>>();
    for (Node node : net.getNodes())
    {
      settings.put(node, Arrays.<Object>asList(node.getDescription(), node.getInformationType()));
    }
    return settings;
  }
  private static void apply(Map<Node, List<Object>> settings)
  {
    settings.forEach((node, values) ->
    {
      node.setDescription((String)values.get(0));
      node.setInformationType((Integer)values.get(1));
    });
  }
  private void disableButtons()
  {
    deleteButton.setEnabled(false);
    renameButton.setEnabled(false);
    addFolderButton.setEnabled(false);
    expand.setEnabled(false);
    edit.setEnabled(false);
    collapse.setEnabled(false);
  }

  private void enableButtons()
  {
    deleteButton.setEnabled(true);
    renameButton.setEnabled(true);
    addFolderButton.setEnabled(true);
    expand.setEnabled(true);
    edit.setEnabled(true);
    collapse.setEnabled(true);
  }

  private void insertNewNode(DefaultMutableTreeNode node,String nodeName)
  {
    DefaultMutableTreeNode newNode = new DefaultMutableTreeNode(nodeName);
    model.insertNodeInto(newNode,node,node.getChildCount());
    showNewNode(newNode);
  }

  private void showNewNode(DefaultMutableTreeNode newNode)
  {   TreeNode[] nodes = model.getPathToRoot(newNode);
      TreePath path = new TreePath(nodes);
      hierarchicTree.scrollPathToVisible(path);
  }

  private void edit_actionPerformed(ActionEvent e)
  {   netWindow.changeToPNEditionPane();
  }
}