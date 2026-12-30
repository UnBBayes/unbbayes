package unbbayes.gui;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import unbbayes.gui.util.Shortcuts;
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
	/** What the list shows now: the nodes, and the texts that its rows are made of. */
	private transient List<Node> shown = new ArrayList<Node>();
	private List<String> texts = new ArrayList<String>();
	private boolean waiting;
	private final transient NodePanel about;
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

	private void lookLater() {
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
		if (nodes.getSelectedNode() != one) {
			nodes.setSelectedNode(one);
		}
		about.setSelectedCount(selected.size());
		describe(NodePanel.shows(one) ? one : null);
	}

	/** @return what the node's panel holds */
	NodePanel getNodeFields() {
		return about;
	}

	/** Puts the selected node, or else the network, in the panel; another node opens a panel that was closed. */
	private void describe(Node one) {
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
