package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import unbbayes.controller.IconController;
import unbbayes.draw.NodeStyle;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;

/**
 * The tools above the canvas of <i>Model</i>, with words (Core 5.0, #2985). A tool is put down after one node or arc; after a
 * double-click, or with Space on the chosen one, it stays until Esc. Each one presses the button of today's tool bar, which is out of sight, so that a plug-in that hides or
 * turns off a button does so with its tool too.
 */
final class ModelTools extends WordToolBar {

	private static final long serialVersionUID = 1L;

	private final transient GraphPane canvas;
	private final ButtonGroup group = new ButtonGroup();
	private final Map<GraphAction, WordTool> tools = new EnumMap<GraphAction, WordTool>(GraphAction.class);
	private final WordTool select;
	private final WordTool delete;

	/** The tool that the user has chosen; the canvas puts it down whenever it draws the network again. */
	private GraphAction chosen = GraphAction.NONE;
	private transient INodeClassDataTransferObject chosenType;
	private boolean kept;

	ModelTools(PNEditionPane pane, GraphPane canvas, ResourceBundle words) {
		super(words.getString("modelTools"));
		this.canvas = canvas;
		setName("modelTools");
		PNEditionPane.ToolBarEdition today = pane.getTbEdition();
		IconController icons = IconController.getInstance();
		select = mode(GraphAction.NONE, icons.getArrowIcon(), words.getString("toolSelect"), today.getBtnResetCursor());
		select.setSelected(true);
		addDivider();
		mode(GraphAction.CREATE_PROBABILISTIC_NODE, new NodeShape(NodeStyle.Kind.CHANCE, false), words.getString("toolChance"),
				today.getBtnAddProbabilisticNode());
		mode(GraphAction.CREATE_DECISION_NODE, new NodeShape(NodeStyle.Kind.DECISION, false), words.getString("toolDecision"),
				today.getBtnAddDecisionNode());
		mode(GraphAction.CREATE_UTILITY_NODE, new NodeShape(NodeStyle.Kind.UTILITY, false), words.getString("toolUtility"),
				today.getBtnAddUtilityNode());
		plugInNodes(today, words);
		mode(GraphAction.CREATE_EDGE, icons.getEdgeIcon(), words.getString("toolArc"), today.getBtnAddEdge());
		addSpace();
		delete = addTool(WordTool.action(icons.getEditDelete(), words.getString("deleteItem")));
		delete.setName("toolDelete");
		delete.setLosesWordFirst(true);
		delete.addActionListener(e -> {
			kept = false;
			putDown();
			today.getBtnDeleteSelectedItem().doClick(0);
		});
		follow(delete, today.getBtnDeleteSelectedItem());
		canvas.setToolListener(new GraphPane.ToolListener() {
			@Override
			public void toolChanged(GraphAction action) {
				changed(action);
			}

			@Override
			public void toolUsed() {
				if (!kept) {
					putDown();
				}
			}

			@Override
			public boolean toolCancelled() {
				return cancel();
			}
		});
		for (GraphAction action : new GraphAction[] {GraphAction.CREATE_PROBABILISTIC_NODE, GraphAction.CREATE_DECISION_NODE,
				GraphAction.CREATE_UTILITY_NODE}) {
			tools.get(action).setToolTipText(words.getString("toolNodeHint"));
		}
		tools.get(GraphAction.CREATE_EDGE).setToolTipText(words.getString("toolArcHint"));
	}

	/** Puts down the tool, also one that was kept. @return false if there is none */
	private boolean cancel() {
		if (chosen == GraphAction.NONE) {
			return false;
		}
		kept = false;
		putDown();
		return true;
	}

	/** <i>Esc</i> on a tool does what it does on the canvas. */
	@Override
	protected boolean processKeyBinding(KeyStroke stroke, KeyEvent e, int condition, boolean pressed) {
		if (pressed && condition == WHEN_ANCESTOR_OF_FOCUSED_COMPONENT && e.getKeyCode() == KeyEvent.VK_ESCAPE
				&& e.getModifiersEx() == 0 && cancel()) {
			return true;
		}
		return super.processKeyBinding(stroke, e, condition, pressed);
	}

	/**
	 * Shows what a plug-in added to today's tool bar, such as OOBN's button for the type of a node: itself, before the space. It
	 * gets a panel of its own, because OOBN opens a menu as far from the button as the button is from the start of its parent.
	 */
	void addPlugInPart(Component part) {
		if (part instanceof AbstractButton && ((AbstractButton) part).getClientProperty("JButton.buttonType") == null) {
			((AbstractButton) part).putClientProperty("JButton.buttonType", "toolBarButton"); // the look it had there
		}
		if (part instanceof JComponent && part.getAccessibleContext() != null && part.getAccessibleContext().getAccessibleName() == null) {
			part.getAccessibleContext().setAccessibleName(((JComponent) part).getToolTipText()); // an icon alone says nothing
		}
		JPanel place = new JPanel(new BorderLayout());
		place.setOpaque(false);
		place.add(part);
		add(place, getComponentZOrder(delete) - 1);
		revalidate();
		repaint();
	}

	/** @return false if this isn't something that a plug-in added */
	boolean removePlugInPart(Component part) {
		Container place = part.getParent();
		if (place == null || place.getParent() != this) {
			return false;
		}
		place.remove(part);
		remove(place);
		revalidate();
		repaint();
		return true;
	}

	private WordTool mode(GraphAction action, Icon shape, String word, AbstractButton today) {
		WordTool tool = addTool(WordTool.mode(shape, word));
		tool.setName(action.name());
		group.add(tool);
		tools.put(action, tool);
		tool.addActionListener(e -> {
			kept = false;
			if (action == GraphAction.NONE) {
				choose(action);
			}
			today.doClick(0);
		});
		if (action != GraphAction.NONE) {
			keptByDoubleClick(tool);
			keptBySpace(tool, action);
		}
		follow(tool, today);
		return tool;
	}

	private void keptByDoubleClick(WordTool tool) {
		tool.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				kept |= e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && tool.isSelected();
			}
		});
	}

	/** Space on the tool that is already chosen keeps it. */
	private void keptBySpace(WordTool tool, GraphAction action) {
		Action released = tool.getActionMap().get("released"); // the look's own name for letting go of Space on a button
		if (released == null) {
			return;
		}
		tool.getActionMap().put("released", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				boolean again = chosen == action && tool.getModel().isPressed();
				released.actionPerformed(e);
				kept |= again;
			}
		});
	}

	/** The nodes of plug-ins, in a menu: <i>More nodes</i>. It shows only when there are any, like today's button. */
	private void plugInNodes(PNEditionPane.ToolBarEdition today, ResourceBundle words) {
		JPopupMenu menu = new JPopupMenu();
		WordTool more = WordTool.menu(null, words.getString("toolMoreNodes"), menu);
		more.addActionListener(e -> { // before the menu opens: the plug-ins that are loaded now
			menu.removeAll();
			for (java.awt.Component each : today.getBtnAddPluginButton().getMenu().getComponents()) {
				if (each instanceof JMenuItem) {
					JMenuItem type = (JMenuItem) each;
					JMenuItem item = new JMenuItem(type.getText(), type.getIcon());
					item.putClientProperty("html.disable", Boolean.TRUE);
					item.setToolTipText(type.getToolTipText());
					item.addActionListener(chosenItem -> {
						kept = false;
						type.doClick(0);
					});
					menu.add(item);
				}
			}
		});
		more.setName(GraphAction.ADD_PLUGIN_NODE.name());
		addTool(more);
		group.add(more);
		tools.put(GraphAction.ADD_PLUGIN_NODE, more);
		follow(more, today.getBtnAddPluginButton());
		follow(more, today.getBtnAddPluginButton().getDropDownButton()); // the button as a whole is always off
	}

	/** Shows the tool, and leaves it on, as the button that it presses. */
	private static void follow(WordTool tool, java.awt.Component today) {
		tool.setVisible(tool.isVisible() && today.isVisible());
		tool.setEnabled(today.isEnabled());
		today.addPropertyChangeListener("enabled", e -> tool.setEnabled(today.isEnabled()));
		today.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentShown(ComponentEvent e) {
				tool.setVisible(true);
			}

			@Override
			public void componentHidden(ComponentEvent e) {
				tool.setVisible(false);
			}
		});
	}

	private void choose(GraphAction action) {
		chosen = action;
		chosenType = canvas.getNodeDataTransferObject();
		tools.getOrDefault(action, select).setSelected(true);
	}

	private void putDown() {
		choose(GraphAction.NONE);
		canvas.putToolDown();
	}

	/** The canvas has another tool: one that was chosen, or none because it drew the network again. */
	private void changed(GraphAction action) {
		if (action != GraphAction.NONE) {
			choose(action);
		} else if (chosen != GraphAction.NONE) {
			SwingUtilities.invokeLater(() -> {
				if (chosen != GraphAction.NONE && canvas.getAction() == GraphAction.NONE) {
					if (isInModel()) {
						canvas.setAction(chosen, chosenType);
					} else {
						kept = false;
						choose(GraphAction.NONE);
					}
				}
			});
		}
	}

	private boolean isInModel() {
		NetworkWindow window = canvas.getController() == null ? null : canvas.getController().getScreen();
		return window != null && !window.isCompiled() && !window.isCompiling();
	}
}
