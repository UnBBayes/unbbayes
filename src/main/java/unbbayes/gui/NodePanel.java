package unbbayes.gui;

import unbbayes.prs.extension.IPluginNode;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;
import unbbayes.util.extension.manager.CorePluginNodeManager;
import unbbayes.io.NetIO;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import unbbayes.gui.table.CptTableModel;
import javax.swing.JButton;
import java.util.List;
import java.util.ArrayList;
import java.awt.BorderLayout;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.UShape;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.StateOrder;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * What the panel on the right says about the node that is selected, in the window of Core 5.0 (#2986): its name and its short
 * name, both changed in place, and the nodes it depends on; with no one node selected, the network's name and size. A change is made with Enter or by leaving the field, as one step of
 * <i>Undo</i>; Esc puts the old text back.
 */
final class NodePanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient GraphPane canvas;
	private final ResourceBundle words;
	private final NotesField notes;
	private final Field name;
	private final Field shortName;
	private final JLabel dependsTitle = new JLabel();
	private final JPanel depends = column();
	private final JPanel about = column();
	private final JLabel networkName = new JLabel();
	private final JLabel networkSize = new JLabel();
	/** The states, or a decision's options: a line of their names, or a field for each after <i>Edit…</i>. */
	private final JPanel valuesPlace = column();
	private final Component dependsGap = Box.createVerticalStrut(UIScale.scale(6));
	private final Component dependsEnd = Box.createVerticalStrut(UIScale.scale(18));
	private transient Runnable whenNamed = () -> { };
	private final JPanel states = column();
	private final NodeAppearance appearance;
	private final NodeTableLine table;
	/** A plug-in's node has this in the place of the table's line. */
	private final JPanel pluginLine = column();
	private transient Consumer<Node> tableOpener = node -> { };
	private final JLabel statesTitle = new JLabel();
	private final JButton statesEdit = NodeValueList.link("");
	private final JPanel statesList = column();
	private final List<Field> stateFields = new ArrayList<Field>();
	private boolean editingStates;
	private final List<JButton> removeButtons = new ArrayList<JButton>();
	/** The button whose press made a field refuse its text: that click only shows why. */
	private transient Component held;
	/** Above this many states, the line shows their number, as the node does in <i>Model</i>. */
	private static final int NAMED_STATES = 10;
	private transient Node node;
	/** How many nodes are selected, when the panel is about no single one. */
	private int selected;
	/** The last line of a node's panel while the network has no arcs. */
	private final JPanel arcHint = column();

	NodePanel(GraphPane canvas, ResourceBundle words) {
		this.canvas = canvas;
		appearance = new NodeAppearance(canvas, words);
		table = new NodeTableLine(words);
		this.words = words;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		name = new Field("nodeName", "nodePanelName", this::rename);
		shortName = new Field("nodeShortName", "nodePanelShortName", this::renameShort);
		about.add(name);
		about.add(Box.createVerticalStrut(UIScale.scale(12)));
		about.add(shortName);
		about.add(Box.createVerticalStrut(UIScale.scale(18)));
		JPanel heading = new JPanel(new BorderLayout());
		heading.setOpaque(false);
		heading.add(statesTitle, BorderLayout.LINE_START);
		heading.add(statesEdit, BorderLayout.LINE_END);
		statesEdit.setName("editStates");
		statesEdit.addActionListener(e -> {
			if (onlyShowsWhy(statesEdit)) {
				return;
			}
			editingStates = !editingStates;
			show(node);
		});
		states.add(left(heading));
		states.add(Box.createVerticalStrut(UIScale.scale(6)));
		states.add(statesList);
		states.add(Box.createVerticalStrut(UIScale.scale(18)));
		about.add(valuesPlace);
		about.add(states);
		about.add(left(dependsTitle));
		about.add(dependsGap);
		about.add(depends);
		about.add(arcHint);
		about.add(dependsEnd);
		about.add(left(table));
		JButton openPanel = new JButton(words.getString("nodePanelOpenPanel"));
		openPanel.setName("openPluginPanel");
		openPanel.addActionListener(e -> tableOpener.accept(node));
		pluginLine.add(left(openPanel));
		pluginLine.add(Box.createVerticalStrut(UIScale.scale(18)));
		about.add(pluginLine);
		about.add(left(appearance));
		add(about);
		networkName.setName("networkName");
		networkSize.setName("networkSize");
		add(left(networkName));
		add(Box.createVerticalStrut(UIScale.scale(6)));
		add(left(networkSize));
		notes = new NotesField(words.getString("nodePanelNotes"), words.getString("nodePanelNotesEmpty"),
				text -> canvas.setNotes(node, text));
		add(notes);
	}

	/**
	 * @return whether the panel does all that the row above the canvas did for this node: its names, and its states where it
	 *         has any (#4851)
	 */
	static boolean editsAllOf(Node node) {
		// a plug-in's node with states, such as Noisy-Max, gets and loses them only in the row above the canvas
		return shows(node) && !(node instanceof IPluginNode && node.getStatesSize() > 0);
	}

	/** @return whether the panel has something to say about this node: one of the three kinds of Core, or a plug-in's */
	static boolean shows(Node node) {
		return node != null && (node.getClass() == ProbabilisticNode.class || node.getClass() == DecisionNode.class
				|| node.getClass() == UtilityNode.class || node.getClass() == ContinuousNode.class || node instanceof IPluginNode);
	}

	/** @return the heading for the node, such as <i>Chance node</i>, or for the network when there is none */
	String titleOf(Node shown) {
		if (shown == null && selected > 1) {
			return MessageFormat.format(words.getString("nodesSelected"), selected);
		}
		if (shown instanceof IPluginNode) {
			return kindOf(shown);
		}
		if (shown instanceof ContinuousNode) {
			return words.getString("nodePanelContinuous");
		}
		return words.getString(shown == null ? "nodePanelNetwork" : shown instanceof DecisionNode ? "nodePanelDecision"
				: shown instanceof UtilityNode ? "nodePanelUtility" : "nodePanelChance");
	}

	/** @return the name of the plug-in's kind of node as the plug-in gives it, the same as in <i>More nodes</i> */
	private String kindOf(Node shown) {
		CorePluginNodeManager kinds = canvas.getPluginNodeManager();
		INodeClassDataTransferObject kind = kinds == null ? null : kinds.getPluginNodeInformation(shown.getClass());
		String called = kind == null ? null : kind.getName();
		return called == null || called.trim().isEmpty() ? words.getString("nodePanelPlugin") : called;
	}

	/** @return the shape of the node's kind, as the list of the nodes shows it */
	Icon shapeOf(Node shown) {
		return NodeShape.of(shown);
	}

	/** @param opener opens the table of a node, for <i>Edit table</i> */
	void setTableOpener(Consumer<Node> opener) {
		tableOpener = opener;
		table.setOpener(opener);
	}

	/** Call it when a number of a table was changed: the line about the table says what it is like now. */
	void tableChanged() {
		table.show(node);
	}

	/** @param count how many nodes are selected; with more than one the panel says that, not the network */
	/** Where the choice of Values sits in the panel, and the choice; see {@link #takeValuesBack}. */
	private Component valuesChoice;
	private JPanel valuesHolder;

	/**
	 * Puts <i>Values</i>, the choice <i>States</i> or <i>A number</i>, above the states (#4851). The line takes no room while the
	 * choice is hidden, as it is for a node whose values can't be changed here.
	 */
	void setValuesLine(JLabel title, Component choice) {
		title.setText(title.getText().replace(":", "").trim()); // a heading, as the others here, and not a label before a box
		title.setFont(PartButton.font(Font.BOLD, 13f));
		JPanel line = new JPanel(new BorderLayout(0, UIScale.scale(6))) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return choice.isVisible() ? super.getPreferredSize() : new Dimension();
			}

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		line.setOpaque(false);
		line.setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(18), 0));
		line.add(title, BorderLayout.NORTH);
		JPanel start = new JPanel(new BorderLayout());
		start.setOpaque(false);
		start.add(choice, BorderLayout.LINE_START);
		line.add(start, BorderLayout.CENTER);
		valuesChoice = choice;
		valuesHolder = start;
		valuesPlace.add(left(line));
	}

	/**
	 * Takes the choice of <i>Values</i> back into the panel, after the row had it for a node the panel does not edit (#4851).
	 */
	void takeValuesBack() {
		if (valuesHolder != null && valuesChoice.getParent() != valuesHolder) {
			valuesHolder.add(valuesChoice, BorderLayout.LINE_START);
		}
	}

	/**
	 * @param done is run when one of the two names is done with: after Enter, unless the name is refused, and after Esc with
	 * nothing typed (#4851)
	 */
	void setWhenNamed(Runnable done) {
		whenNamed = done;
		name.done = () -> whenNamed.run();
		shortName.done = () -> whenNamed.run();
	}

	/** Selects the name, ready to type, as for a node that was just placed (#2985). */
	void startNaming() {
		name.text.requestFocusInWindow();
		name.text.selectAll();
	}

	void setSelectedCount(int count) {
		selected = count;
	}

	/**
	 * @return why Save can't take the short name that stands in its field, with a sentence that says what it is about; null when
	 *         the short name is not what was refused
	 */
	String getRefusedShortName(boolean quitting) {
		if (shortName.getRefused() == null) {
			return null;
		}
		return MessageFormat.format(words.getString(quitting ? "nodePanelShortNameWrong" : "nodePanelNotSaved"),
				NamesPreference.fullNameOf(node)) + " " + shortName.getRefused();
	}

	/** Puts the focus back in the field whose text stopped Save. */
	void focusRefused() {
		if (shortName.getRefused() != null) {
			shortName.text.requestFocusInWindow();
		}
	}

	/** Takes what is typed in the two fields, as when they are left: before Save, <i>Undo</i> and the beliefs. */
	void applyTypedText() {
		name.takeIfTyped();
		shortName.takeIfTyped();
		notes.takeIfTyped();
		for (Field each : new ArrayList<Field>(stateFields)) {
			each.takeIfTyped();
		}
	}

	/** @return why a text that stands in a field wasn't taken, or null when nothing refused is there */
	String getRefused() {
		for (Field each : stateFields) {
			if (each.getRefused() != null) {
				return each.getRefused();
			}
		}
		return name.getRefused() != null ? name.getRefused() : shortName.getRefused();
	}

	/**
	 * Shows a node. What was typed for the node before and not yet taken is taken first. What the user is typing for the same
	 * node stays in its field.
	 */
	void show(Node shown) {
		if (node != shown) {
			applyTypedText();
			node = shown;
			name.forget();
			shortName.forget();
			notes.forget();
			editingStates = false;
			stateFields.clear();
			statesList.removeAll();
		}
		about.setVisible(node != null);
		boolean plugin = node instanceof IPluginNode;
		// a plug-in draws its own shape and edits its own numbers
		appearance.show(plugin ? null : node);
		appearance.setVisible(!plugin); // it stays as it was for the node before
		table.show(plugin ? null : node);
		pluginLine.setVisible(plugin);
		networkName.setVisible(node == null && selected <= 1);
		networkSize.setVisible(node == null && selected <= 1);
		// not the network's while a node is selected that this panel has no fields for, such as a plug-in's
		// nor a continuous node's: a network with one is saved only as .xml, which keeps no notes of it (#4851)
		notes.setVisible(node != null && !(node instanceof ContinuousNode) || node == null && selected == 0);
		// under a node's last part there is room already
		notes.setBorder(BorderFactory.createEmptyBorder(node == null ? UIScale.scale(18) : 0, 0, 0, 0));
		notes.setPlaceholder(words.getString(node == null ? "nodePanelNetworkNotesEmpty" : "nodePanelNotesEmpty"));
		if (node != null) {
			notes.load(node.getExplanationDescription());
		}
		if (node == null) {
			if (canvas.getController() != null && canvas.getController().getGraph() instanceof Network) {
				Network network = (Network) canvas.getController().getGraph();
				notes.load((String) network.getProperty(NetIO.NOTES));
				networkName.setText(network.getName());
				networkName.setFont(PartButton.font(Font.BOLD, 13f));
				networkSize.setText(MessageFormat.format(words.getString("networkSize"), network.getNodes().size(),
						network.getEdges().size()));
			}
			return;
		}
		name.load(NamesPreference.fullNameOf(node));
		shortName.load(node.getName());
		name.setEditable(canvas.isStructureEditable());
		shortName.setEditable(canvas.isStructureEditable());
		showStates();
		dependsTitle.setText(words.getString(node instanceof DecisionNode ? "nodePanelKnown" : "nodePanelDependsOn"));
		dependsTitle.setFont(PartButton.font(Font.BOLD, 13f));
		depends.removeAll();
		for (INode parent : node.getParentNodes()) {
			JLabel row = new JLabel(NamesPreference.fullNameOf((Node) parent), shapeOf((Node) parent), JLabel.LEFT);
			row.setToolTipText(row.getText()); // a long name is cut in the panel
			row.setIconTextGap(UIScale.scale(8));
			row.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), 0, UIScale.scale(3), 0));
			depends.add(left(row));
		}
		dependsTitle.setVisible(depends.getComponentCount() > 0);
		dependsGap.setVisible(dependsTitle.isVisible());
		arcHint.removeAll();
		if (canvas.getController() != null && canvas.getController().getGraph() instanceof Network
				&& ((Network) canvas.getController().getGraph()).getEdges().isEmpty()) {
			arcHint.add(note("arcHint", words.getString("nodePanelDrawArc")));
		}
		dependsEnd.setVisible(dependsTitle.isVisible() || arcHint.getComponentCount() > 0); // no second gap for nothing
		revalidate();
		repaint();
	}

	/** Shows the node's states: their names on one line, or a field for each. A utility has none. */
	private void showStates() {
		boolean plugin = node instanceof IPluginNode;
		boolean none = node instanceof UtilityNode || node instanceof ContinuousNode || plugin && node.getStatesSize() == 0;
		states.setVisible(!none);
		if (none) {
			return;
		}
		boolean decision = node instanceof DecisionNode;
		String calculated = CptTableModel.statesRefusal(node);
		// a plug-in's states are its panel's to change, as in today's window, which has no buttons for them there
		boolean editable = canvas.isStructureEditable() && calculated == null && !plugin;
		boolean open = editingStates && editable;
		statesTitle.setText(words.getString(decision ? "nodePanelOptions" : "nodePanelStates"));
		statesTitle.setFont(PartButton.font(Font.BOLD, 13f));
		statesEdit.setText(words.getString(open ? "nodePanelDone" : "nodePanelEdit"));
		statesEdit.setVisible(editable);
		if (open && stateFields.size() == node.getStatesSize()) { // the fields stay, so that the focus does
			for (int i = 0; i < stateFields.size(); i++) {
				stateFields.get(i).load(node.getStateAt(i));
				describeRemove(i);
			}
			return;
		}
		stateFields.clear();
		removeButtons.clear();
		statesList.removeAll();
		if (!open) {
			List<String> lines = ModelNodeLines.of(node); // the names and their number, or a number's scale
			if (!lines.isEmpty()) {
				statesList.add(note("stateNames", lines.get(node.getStatesSize() > NAMED_STATES && lines.size() > 1 ? 1 : 0)));
			}
			if (calculated != null) {
				statesList.add(note("statesCalculated", calculated));
			}
			return;
		}
		for (int i = 0; i < node.getStatesSize(); i++) {
			statesList.add(stateRow(i));
			statesList.add(Box.createVerticalStrut(UIScale.scale(6)));
		}
		JButton add = new JButton(words.getString(decision ? "nodePanelAddOption" : "nodePanelAddState"));
		add.setName("addState");
		add.addActionListener(e -> {
			if (changeStates(add, "addStateEdit", () -> canvas.getController().insertState(node))) {
				Field added = stateFields.get(stateFields.size() - 1);
				added.text.requestFocusInWindow();
				added.text.selectAll(); // ready to type, as a new node's name
			}
		});
		statesList.add(left(add));
		if (node.getStatesSize() > 1) {
			statesList.add(Box.createVerticalStrut(UIScale.scale(4)));
			String stays = orderStays();
			String order = stays != null ? stays : decision ? "nodePanelOptionOrder" : "nodePanelStateOrder";
			statesList.add(note("statesOrder", words.getString(order)));
		}
	}

	/** @return the key of the text that says why the states keep their order, or null when they can be moved */
	private String orderStays() {
		if (StateOrder.hasContinuousChild(node)) {
			return "nodePanelStateFixed";
		}
		return !StateOrder.canMove(node) || canvas.hasUnfinishedLines(node) ? "nodePanelStateFixedFormula" : null;
	}

	/**
	 * Moves a state to another place, with its numbers, as one step of <i>Undo</i>.
	 *
	 * @return whether it was done
	 */
	private boolean moveState(int from, int to) {
		if (from == to || !isThere() || orderStays() != null) {
			return false;
		}
		applyTypedText();
		if (getRefused() != null) {
			return false;
		}
		canvas.recordingStateMove(node, StateOrder.moving(node.getStatesSize(), from, to),
				() -> canvas.getController().moveState(node, from, to));
		canvas.update();
		refreshFields();
		show(node);
		return true;
	}

	private JPanel stateRow(int index) {
		String spoken = MessageFormat.format(
				words.getString(node instanceof DecisionNode ? "nodePanelOptionNumber" : "nodePanelStateNumber"), index + 1);
		Field field = new Field("state" + index, null, spoken, typed -> renameState(index, typed));
		field.load(node.getStateAt(index));
		stateFields.add(field);
		JButton remove = new JButton("\u00d7");
		remove.setName("removeState" + index);
		remove.putClientProperty("JButton.buttonType", "borderless");
		removeButtons.add(remove);
		describeRemove(index);
		remove.addActionListener(e -> {
			if (changeStates(remove, "removeStateEdit", () -> canvas.getController().removeState(node, index))) {
				int next = Math.min(index, stateFields.size() - 1);
				JButton after = removeButtons.get(next);
				(after.isEnabled() ? after : stateFields.get(next).text).requestFocusInWindow();
			}
		});
		JPanel row = new StateHandle.Row(new BorderLayout(UIScale.scale(4), 0));
		row.setOpaque(false);
		row.add(field, BorderLayout.CENTER);
		if (node.getStatesSize() > 1 && orderStays() == null) {
			StateHandle handle = new StateHandle(statesList, index, this::moveState);
			handle.setToolTipText(words.getString("nodePanelMoveState"));
			JPanel beside = column(); // the dots stay beside the field, also when a reason shows under it
			beside.add(Box.createVerticalStrut(UIScale.scale(7)));
			beside.add(handle);
			row.add(beside, BorderLayout.WEST);
			field.onArrows(words.getString("nodePanelMoveState"), step -> {
				int to = index + step;
				if (to >= 0 && to < node.getStatesSize() && moveState(index, to)) {
					stateFields.get(to).text.requestFocusInWindow(); // the focus goes with the state
				}
			});
		}
		JPanel top = column();
		top.add(remove);
		row.add(top, BorderLayout.LINE_END);
		return left(row);
	}

	/** Gives the <i>×</i> of a state its words. It is off for the only state, and then its tooltip says why. */
	private void describeRemove(int index) {
		JButton remove = removeButtons.get(index);
		String spoken = MessageFormat.format(words.getString("nodePanelRemoveState"), node.getStateAt(index));
		boolean only = node.getStatesSize() <= 1;
		String why = only ? words.getString(node instanceof DecisionNode ? "nodePanelLastOption" : "nodePanelLastState") : null;
		remove.setEnabled(!only);
		remove.setToolTipText(only ? why : spoken);
		remove.getAccessibleContext().setAccessibleName(spoken);
		remove.getAccessibleContext().setAccessibleDescription(why);
	}

	/**
	 * Takes what is typed before a button of the states does its work.
	 *
	 * @return whether this click must do nothing else, because a text was just refused and its reason has to be read
	 */
	private boolean onlyShowsWhy(JButton button) {
		boolean refusedByThisPress = button == held;
		held = null;
		if (refusedByThisPress) {
			return true;
		}
		boolean reasonBefore = getRefused() != null;
		applyTypedText();
		return !reasonBefore && getRefused() != null;
	}

	/**
	 * Adds or removes a state, as one step of <i>Undo</i>.
	 *
	 * @return whether it was done
	 */
	private boolean changeStates(JButton button, String edit, Runnable change) {
		if (onlyShowsWhy(button) || !isThere()) {
			return false;
		}
		canvas.recordingNodeEdit(node, edit, change);
		canvas.update();
		refreshFields();
		show(node);
		return true;
	}

	/** @return why the state can't have this name, or null when it was taken */
	private String renameState(int index, String typed) {
		if (typed.isEmpty()) {
			return words.getString(node instanceof DecisionNode ? "nodePanelNoOptionName" : "nodePanelNoStateName");
		}
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (i != index && node.getStateAt(i).equals(typed)) {
				return MessageFormat.format(words.getString(node instanceof DecisionNode ? "nodePanelOptionTaken"
						: "nodePanelStateTaken"), typed);
			}
		}
		if (!typed.equals(node.getStateAt(index))) {
			canvas.recordingNodeEdit(node, "renameStateEdit", () -> node.setStateAt(typed, index));
		}
		return null;
	}

	/** A line of small text that wraps to the panel's width. */
	private JTextArea note(String componentName, String text) {
		JTextArea note = new JTextArea(text) {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Dimension getPreferredSize() {
				int width = NodePanel.this.getWidth() - NodePanel.this.getInsets().left - NodePanel.this.getInsets().right;
				if (width > 0) {
					setSize(width, Short.MAX_VALUE);
				}
				return super.getPreferredSize();
			}
		};
		note.setName(componentName);
		note.setEditable(false);
		note.setFocusable(false);
		note.setOpaque(false);
		note.setLineWrap(true);
		note.setWrapStyleWord(true);
		note.setFont(PartButton.font(Font.PLAIN, 13f));
		note.setBorder(BorderFactory.createEmptyBorder());
		return left(note);
	}

	/** Has the fields above the canvas show the new name too, while the node is still the one that is selected. */
	private void refreshFields() {
		UShape shape = canvas.getNodeUShape(node);
		if (shape != null && canvas.getSelectedGroup().size() == 1 && canvas.getSelectedGroup().get(0) == node) {
			canvas.onShapeChanged(shape);
		}
	}

	/** @return whether the node is still in the network: it may have been deleted while its name was being typed */
	private boolean isThere() {
		if (node == null || canvas.getController() == null || canvas.getController().getGraph() == null) {
			return false;
		}
		for (Node each : canvas.getController().getGraph().getNodes()) {
			if (each == node) {
				return true;
			}
		}
		return false;
	}

	/** @return why the full name can't be this, or null when it was taken */
	private String rename(String typed) {
		String full = typed.isEmpty() ? node.getName() : typed;
		if (full.equals(NamesPreference.fullNameOf(node))) {
			return null;
		}
		if (canvas.nameNewNode(node, full) || nameNewNodeWithOneWord(full)) {
			return null; // a new node got its short name from the full one
		}
		String before = node.getDescription();
		canvas.recordingNodeEdit(node, "renameEdit", () -> {
			node.setDescription(full);
			NodeHierarchy folders = canvas.getController().getGraph() instanceof SingleEntityNetwork
					? ((SingleEntityNetwork) canvas.getController().getGraph()).getNodeHierarchy() : null;
			if (folders != null) {
				folders.relabel(node, before);
			}
		});
		return null;
	}

	/**
	 * A new node named with one word, such as <i>Rain</i>, takes it as both names, or as <i>Rain_2</i> for the short one when
	 * another node has it. {@link GraphPane#nameNewNode} leaves such a text to the caller.
	 *
	 * @return whether the node was new and the word has a letter
	 */
	private boolean nameNewNodeWithOneWord(String word) {
		if (!canvas.getController().isNewNode(node) || !Node.DEFAULT_NODE_NAME_PATTERN.matcher(word).matches()
				|| !word.matches(".*[a-zA-Z].*")) {
			return false;
		}
		String unused = word;
		for (int i = 2; isUsed(unused); i++) {
			unused = word + "_" + i;
		}
		String shortOne = unused;
		canvas.recordingNodeEdit(node, "renameEdit", () -> {
			canvas.getController().setNodeName(node, shortOne);
			node.setDescription(word);
		});
		return true;
	}

	private boolean isUsed(String shortOne) {
		for (Node other : canvas.getController().getGraph().getNodes()) {
			if (other != node && other.getName().equals(shortOne)) {
				return true;
			}
		}
		return false;
	}

	/** @return why the short name can't be this, or null when it was taken */
	private String renameShort(String typed) {
		if (typed.equals(node.getName())) {
			return null;
		}
		if (typed.isEmpty()) {
			return words.getString("nodePanelNoName");
		}
		if (!Node.DEFAULT_NODE_NAME_PATTERN.matcher(typed).matches()) {
			return words.getString("nodePanelBadName");
		}
		if (isUsed(typed)) {
			return words.getString("nodePanelNameUsed");
		}
		canvas.recordingNodeEdit(node, "renameEdit", () -> canvas.getController().setNodeName(node, typed));
		return null;
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		column.setAlignmentX(Component.LEFT_ALIGNMENT);
		return column;
	}

	private static <T extends JComponent> T left(T part) {
		part.setAlignmentX(Component.LEFT_ALIGNMENT);
		return part;
	}

	/** A caption, the text field under it, and under that why a text was not taken. */
	private final class Field extends JPanel {

		private static final long serialVersionUID = 1L;

		private final JTextField text = new JTextField();
		private transient Runnable done = () -> { };
		private final JTextArea error = new JTextArea() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Dimension getPreferredSize() {
				int width = Field.this.getWidth();
				if (width > 0) {
					setSize(width, Short.MAX_VALUE); // so that the wrapped text knows its height
				}
				return super.getPreferredSize();
			}
		};
		/** Set while the panel itself changes the text, which doesn't take the reason away. */
		private boolean setting;
		private final transient java.util.function.Function<String, String> take;
		private String loaded = "";
		/** What the field's keys do besides typing; null for nothing. */
		private String hint;

		Field(String key, String caption, java.util.function.Function<String, String> take) {
			this(key, words.getString(caption), words.getString(caption), take);
		}

		/** @param caption the words above the field, or null for none; @param spoken its name for a screen reader */
		Field(String key, String caption, String spoken, java.util.function.Function<String, String> take) {
			this.take = take;
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setOpaque(false);
			setAlignmentX(Component.LEFT_ALIGNMENT);
			text.setName(key);
			text.getAccessibleContext().setAccessibleName(spoken);
			error.setName(key + "Error");
			error.setEditable(false);
			error.setFocusable(false);
			error.setOpaque(false);
			error.setLineWrap(true);
			error.setWrapStyleWord(true);
			error.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), 0, 0, 0));
			error.setVisible(false);
			if (caption != null) {
				JLabel label = left(new JLabel(caption));
				label.setLabelFor(text);
				label.setFont(PartButton.font(Font.PLAIN, 12f));
				add(label);
				add(Box.createVerticalStrut(UIScale.scale(3)));
			}
			add(left(text));
			add(left(error));
			text.getDocument().addDocumentListener(new DocumentListener() {
				@Override
				public void insertUpdate(DocumentEvent e) {
					typed();
				}

				@Override
				public void removeUpdate(DocumentEvent e) {
					typed();
				}

				@Override
				public void changedUpdate(DocumentEvent e) {
					typed();
				}
			});
			text.addActionListener(e -> {
				takeIfTyped();
				if (!error.isVisible()) {
					done.run();
				}
			});
			text.addFocusListener(new FocusAdapter() {
				@Override
				public void focusLost(FocusEvent e) {
					if (!e.isTemporary()) {
						held = null;
						boolean reasonBefore = error.isVisible();
						takeIfTyped();
						Component to = e.getOppositeComponent();
						if (!reasonBefore && error.isVisible() && to instanceof AbstractButton
								&& ((AbstractButton) to).getModel().isPressed()) {
							held = to;
						}
						if (error.isVisible()) {
							put(loaded); // show what the node has; why the other text was not taken stays
						}
					}
				}
			});
			text.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "putBack");
			text.getActionMap().put("putBack", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					boolean typed = !text.getText().equals(loaded) || error.isVisible();
					put(loaded);
					say(null);
					if (!typed) {
						done.run();
					}
				}
			});
		}

		@Override
		public java.awt.Dimension getMaximumSize() {
			return new java.awt.Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		/**
		 * Makes ⌥ with the up or down arrow move the state: {@code move} takes -1 or 1. A screen reader hears {@code keys}
		 * from the field itself, since the dots that show it as a tooltip can't get the focus.
		 */
		void onArrows(String keys, java.util.function.IntConsumer move) {
			hint = keys;
			describe(error.isVisible() ? error.getText() : null);
			for (int step : new int[] { -1, 1 }) {
				String name = "move" + step;
				text.getInputMap().put(KeyStroke.getKeyStroke(step < 0 ? KeyEvent.VK_UP : KeyEvent.VK_DOWN,
						java.awt.event.InputEvent.ALT_DOWN_MASK), name);
				text.getActionMap().put(name, new AbstractAction() {
					private static final long serialVersionUID = 1L;

					@Override
					public void actionPerformed(ActionEvent e) {
						move.accept(step);
					}
				});
			}
		}

		void setEditable(boolean editable) {
			text.setEditable(editable);
		}

		/** Shows what the node has, unless the user has typed something else. */
		void load(String value) {
			String shown = value.replace('\n', ' '); // as a field shows it: a line break is no change to take
			if (text.getText().equals(loaded) && !text.getText().equals(shown)) { // setting the same text drops the selection
				put(shown);
			}
			loaded = shown;
		}

		private String getRefused() {
			return error.isVisible() && !text.getText().equals(loaded) ? error.getText() : null;
		}

		private void put(String value) {
			setting = true;
			text.setText(value);
			setting = false;
		}

		private void typed() {
			if (!setting && error.isVisible()) {
				say(null);
			}
		}

		/** Shows why a text was not taken, also to a screen reader, or takes the reason away. */
		private void say(String why) {
			error.setText(why);
			error.setVisible(why != null);
			error.setFont(PartButton.font(Font.PLAIN, 12f));
			error.setForeground(CanvasPalette.current().warning());
			describe(why);
			revalidate();
		}

		/** A reason that stands under the field comes before what the keys do. */
		private void describe(String why) {
			text.getAccessibleContext().setAccessibleDescription(why == null ? hint : hint == null ? why : why + " " + hint);
		}

		void forget() {
			loaded = "";
			put("");
			say(null);
		}

		void takeIfTyped() {
			if (text.getText().equals(loaded) || !text.isEditable() || !isThere()) {
				return;
			}
			String why = take.apply(text.getText().trim());
			say(why);
			if (why == null) {
				loaded = text.getText();
				canvas.update();
				refreshFields();
				NodePanel.this.show(node);
			}
		}
	}
}
