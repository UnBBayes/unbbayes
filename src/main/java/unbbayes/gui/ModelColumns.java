package unbbayes.gui;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import unbbayes.gui.util.Shortcuts;
import unbbayes.gui.table.CptTableModel;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.Node;

/**
 * The columns of <i>Model</i> in the window of Core 5.0 (#2985): the list of the nodes, which follows the canvas and is followed
 * by it, the canvas, and a panel for the node that is selected (#2986). With no one node
 * selected, the panel says the network's name and size; closed with its button, it stays closed until another node is selected.
 */
final class ModelColumns extends EditorColumns {

	private static final long serialVersionUID = 1L;

	private final transient GraphPane canvas;
	private final NodeListPanel nodes;
	private final SidePanel nodePanel;
	/** Whether the panel came over the canvas only for the name of a node that was just placed (#4851). */
	private boolean openedForNaming;
	private transient Consumer<Node> whenSelected = node -> { };
	/** What the list shows now: the nodes, and the texts that its rows are made of. */
	private transient List<Node> shown = new ArrayList<Node>();
	private List<String> texts = new ArrayList<String>();
	private boolean waiting;
	private final transient NodePanel about;
	/** The plug-in's section, as the window has it; see {@link #setSection}. */
	private transient PanelSection section;
	/** The node the panel was last opened or closed for. */
	private transient Node panelNode;

	/**
	 * @param canvas the network's canvas
	 * @param middle what stands between the list and the panel: the canvas, with its tools
	 */
	ModelColumns(GraphPane canvas, Component middle, ResourceBundle words) {
		this(canvas, middle, new NodeListPanel(words), new SidePanel(), words);
	}

	/** @return what the panel says about the selected node */
	NodePanel getAboutNode() {
		return about;
	}

	private ModelColumns(GraphPane canvas, Component middle, NodeListPanel nodes, SidePanel nodePanel, ResourceBundle words) {
		super(nodes, middle, nodePanel, words);
		this.canvas = canvas;
		this.nodes = nodes;
		this.nodePanel = nodePanel;
		this.about = new NodePanel(canvas, words);
		nodePanel.setContent(about);
		about.setWhenNamed(() -> {
			if (openedForNaming && isPanelFolded()) { // widened since, the panel is beside the canvas and stays
				setPanelOpen(false);
				canvas.requestFocusInWindow();
			}
		});
		nodes.setWrong(node -> wrongWith(node, words));
		nodes.addChangeListener(e -> canvas.showNode(nodes.getSelectedNode()));
		nodes.setWhenDone(() -> {
			if (isListFolded()) { // it lies over the canvas, where it may cover the node
				setListOpen(false);
				canvas.requestFocusInWindow(); // the keyboard was in the list
			}
		});
		canvas.setSelectionListener(this::lookLater);
		canvas.addMouseListener(new MouseAdapter() { // a click beside the nodes selects none
			@Override
			public void mouseReleased(MouseEvent e) {
				lookLater();
			}
		});
		// the canvas takes all shapes off and puts them back to draw a network again, so look when it is done
		canvas.addContainerListener(new ContainerListener() {
			@Override
			public void componentAdded(ContainerEvent e) {
				lookLater();
			}

			@Override
			public void componentRemoved(ContainerEvent e) {
				lookLater();
			}
		});
		look();
	}

	/** @return why the node's table has to be corrected, as the title line of the table says it, or null if it doesn't */
	private static String wrongWith(Node node, ResourceBundle words) {
		if (!(node instanceof ProbabilisticNode) || node.getType() != Node.PROBABILISTIC_NODE_TYPE || node.getStatesSize() == 0
				|| CptTableModel.tableRefusal(node) != null) { // a calculated table can't be corrected
			return null;
		}
		List<TableCheck.Column> wrong = TableCheck.wrongColumnsOf(((ProbabilisticNode) node).getProbabilityFunction());
		return wrong.isEmpty() ? null : ModelTableDock.problemText(words, wrong);
	}

	/** Makes the find key of the pane, and of the canvas in it, go to the filter. */
	void findIn(JComponent pane) {
		canvas.setFinder(this::find);
		pane.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(Shortcuts.menuKey(KeyEvent.VK_F), "findNode");
		pane.getActionMap().put("findNode", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				find();
			}
		});
	}

	private void find() {
		setListOpen(true);
		nodes.focusFilter();
	}

	/** @return the list of the nodes */
	NodeListPanel getNodeList() {
		return nodes;
	}

	/** @return the panel for the node that is selected */
	SidePanel getNodePanel() {
		return nodePanel;
	}

	void lookLater() {
		if (!waiting) {
			waiting = true;
			SwingUtilities.invokeLater(() -> {
				waiting = false;
				look();
			});
		}
	}

	private void look() {
		if (canvas.getController() == null || canvas.getController().getGraph() == null) {
			return;
		}
		List<Node> now = EvidenceTreeOrder.byGraphPosition(new ArrayList<Node>(canvas.getController().getGraph().getNodes()));
		List<String> textsNow = new ArrayList<String>();
		for (Node node : now) {
			textsNow.add(node.getName() + '\n' + node.getDescription() + '\n' + node.getType() + '\n' + node.getInformationType());
		}
		// not each time: it scrolls the list back to the node that is selected
		if (!sameNodes(shown, now) || !texts.equals(textsNow)) {
			shown = now;
			texts = textsNow;
			nodes.setNodes(now);
		}
		List<Node> selected = canvas.getSelectedGroup();
		Node one = selected.size() == 1 ? selected.get(0) : null;
		nodes.repaint(); // a table may have been corrected or spoiled, which the marks show
		if (nodes.getSelectedNode() != one) {
			nodes.setSelectedNode(one);
		}
		about.setSelectedCount(selected.size());
		describe(NodePanel.shows(one) ? one : null);
		whenSelected.accept(one);
		nodePanel.getSectionBox().show(section, one, selected.size() > 1);
	}

	/** @param now what a plug-in adds below the panel's content; null for nothing */
	void setSection(PanelSection now) {
		section = now;
		nodePanel.getSectionBox().forget();
		lookLater();
	}

	/** @param follower is told the one node that is selected, or null, each time the panel looks at the canvas */
	void setWhenSelected(Consumer<Node> follower) {
		whenSelected = follower;
		lookLater();
	}

	/** Brings the panel up to date now, not when the canvas is done. */
	void lookNow() {
		look();
	}

	/** Opens the panel, also over the canvas of a narrow window, with the selected node's name ready to type (#2985, #4851). */
	void startNaming() {
		boolean byItself = openedForNaming || isPanelFolded() && !isPanelOpen();
		look(); // the node was just placed, and the panel may not have heard of it yet
		setPanelOpen(true);
		openedForNaming = byItself; // then Enter or Esc closes it again
		about.startNaming();
		// again, after the focus and the caret have had their say: the label above the name shows too
		SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(nodePanel::scrollToTop));
	}

	/** A panel that was closed, or opened by the person, stays as the person leaves it. */
	@Override
	public void setPanelOpen(boolean open) {
		openedForNaming = false;
		super.setPanelOpen(open);
	}

	/** @return what the node's panel holds */
	NodePanel getNodeFields() {
		return about;
	}

	/** Puts the selected node, or else the network, in the panel; another node opens a panel that was closed. */
	private void describe(Node one) {
		// openedForNaming stays: a second new node is described before startNaming, and the panel is still there by itself
		about.show(one);
		nodePanel.setTitle(one == null ? null : about.shapeOf(one), about.titleOf(one));
		if (one != panelNode && one != null && !isPanelFolded()) { // in a narrow window it would lie over the canvas
			setPanelOpen(true);
		}
		panelNode = one;
	}

	/** By identity: two nodes with the same name are equal. */
	private static boolean sameNodes(List<Node> some, List<Node> others) {
		if (some.size() != others.size()) {
			return false;
		}
		for (int i = 0; i < some.size(); i++) {
			if (some.get(i) != others.get(i)) {
				return false;
			}
		}
		return true;
	}
}
