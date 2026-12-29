package unbbayes.gui;

import java.awt.Component;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.UShape;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNode;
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
	private final Field name;
	private final Field shortName;
	private final JLabel dependsTitle = new JLabel();
	private final JPanel depends = column();
	private final JPanel about = column();
	private final JLabel networkName = new JLabel();
	private final JLabel networkSize = new JLabel();
	private transient Node node;

	NodePanel(GraphPane canvas, ResourceBundle words) {
		this.canvas = canvas;
		this.words = words;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		name = new Field("nodeName", "nodePanelName", this::rename);
		shortName = new Field("nodeShortName", "nodePanelShortName", this::renameShort);
		about.add(name);
		about.add(Box.createVerticalStrut(UIScale.scale(12)));
		about.add(shortName);
		about.add(Box.createVerticalStrut(UIScale.scale(18)));
		about.add(left(dependsTitle));
		about.add(Box.createVerticalStrut(UIScale.scale(6)));
		about.add(depends);
		add(about);
		networkName.setName("networkName");
		networkSize.setName("networkSize");
		add(left(networkName));
		add(Box.createVerticalStrut(UIScale.scale(6)));
		add(left(networkSize));
	}

	/** @return whether the panel has something to say about this node; a plug-in's own kind of node has none yet */
	static boolean shows(Node node) {
		return node != null && (node.getClass() == ProbabilisticNode.class || node.getClass() == DecisionNode.class
				|| node.getClass() == UtilityNode.class);
	}

	/** @return the heading for the node, such as <i>Chance node</i>, or for the network when there is none */
	String titleOf(Node shown) {
		return words.getString(shown == null ? "nodePanelNetwork" : shown instanceof DecisionNode ? "nodePanelDecision"
				: shown instanceof UtilityNode ? "nodePanelUtility" : "nodePanelChance");
	}

	/** @return the shape of the node's kind, as the list of the nodes shows it */
	Icon shapeOf(Node shown) {
		return NodeShape.of(shown);
	}

	/**
	 * Shows a node. What was typed for the node before and not yet taken is taken first. What the user is typing for the same
	 * node stays in its field.
	 */
	void show(Node shown) {
		if (node != shown) {
			name.takeIfTyped();
			shortName.takeIfTyped();
			node = shown;
			name.forget();
			shortName.forget();
		}
		about.setVisible(node != null);
		networkName.setVisible(node == null);
		networkSize.setVisible(node == null);
		if (node == null) {
			if (canvas.getController() != null && canvas.getController().getGraph() instanceof Network) {
				Network network = (Network) canvas.getController().getGraph();
				networkName.setText(network.getName());
				networkName.setFont(PartButton.font(Font.BOLD, 13f));
				networkSize.setText(MessageFormat.format(words.getString("nodePanelSize"), network.getNodes().size(),
						network.getEdges().size()));
			}
			return;
		}
		name.load(NamesPreference.fullNameOf(node));
		shortName.load(node.getName());
		name.setEditable(canvas.isStructureEditable());
		shortName.setEditable(canvas.isStructureEditable());
		dependsTitle.setText(words.getString(node instanceof DecisionNode ? "nodePanelKnown" : "nodePanelDependsOn"));
		dependsTitle.setFont(PartButton.font(Font.BOLD, 13f));
		depends.removeAll();
		for (INode parent : node.getParentNodes()) {
			JLabel row = new JLabel(NamesPreference.fullNameOf((Node) parent), shapeOf((Node) parent), JLabel.LEFT);
			row.setIconTextGap(UIScale.scale(8));
			row.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), 0, UIScale.scale(3), 0));
			depends.add(left(row));
		}
		dependsTitle.setVisible(depends.getComponentCount() > 0);
		revalidate();
		repaint();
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
		if (canvas.nameNewNode(node, full)) {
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

	/** @return why the short name can't be this, or null when it was taken */
	private String renameShort(String typed) {
		if (typed.equals(node.getName())) {
			return null;
		}
		if (typed.isEmpty() || !Node.DEFAULT_NODE_NAME_PATTERN.matcher(typed).matches()) {
			return words.getString("nameError");
		}
		for (Node other : canvas.getController().getGraph().getNodes()) {
			if (other != node && other.getName().equals(typed)) {
				return words.getString("nodePanelNameUsed");
			}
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
		private final JLabel error = new JLabel();
		private final transient java.util.function.Function<String, String> take;
		private String loaded = "";

		Field(String key, String caption, java.util.function.Function<String, String> take) {
			this.take = take;
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setOpaque(false);
			setAlignmentX(Component.LEFT_ALIGNMENT);
			JLabel label = left(new JLabel(words.getString(caption)));
			label.setLabelFor(text);
			label.setFont(PartButton.font(Font.PLAIN, 12f));
			text.setName(key);
			text.getAccessibleContext().setAccessibleName(words.getString(caption));
			error.setName(key + "Error");
			error.setVisible(false);
			add(label);
			add(Box.createVerticalStrut(UIScale.scale(3)));
			add(left(text));
			add(left(error));
			text.addActionListener(e -> takeIfTyped());
			text.addFocusListener(new FocusAdapter() {
				@Override
				public void focusLost(FocusEvent e) {
					if (!e.isTemporary()) {
						takeIfTyped();
						if (error.isVisible()) { // left as it was: show what the node has
							forget();
							load(loaded);
						}
					}
				}
			});
			text.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "putBack");
			text.getActionMap().put("putBack", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					String old = loaded;
					forget();
					load(old);
				}
			});
		}

		@Override
		public java.awt.Dimension getMaximumSize() {
			return new java.awt.Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		void setEditable(boolean editable) {
			text.setEditable(editable);
		}

		/** Shows what the node has, unless the user has typed something else. */
		void load(String value) {
			if (text.getText().equals(loaded) || text.getText().isEmpty()) {
				text.setText(value);
			}
			loaded = value;
		}

		void forget() {
			loaded = "";
			text.setText("");
			error.setVisible(false);
		}

		void takeIfTyped() {
			if (text.getText().equals(loaded) || !text.isEditable() || !isThere()) {
				return;
			}
			String why = take.apply(text.getText().trim());
			error.setVisible(why != null);
			if (why == null) {
				loaded = text.getText();
				canvas.update();
				refreshFields();
				NodePanel.this.show(node);
			} else {
				error.setText(why);
				error.setForeground(CanvasPalette.current().warning());
			}
			revalidate();
		}
	}
}
