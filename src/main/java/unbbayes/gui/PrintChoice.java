package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import unbbayes.controller.NetworkController;
import unbbayes.draw.UShape;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * <i>Print&hellip;</i> and <i>Save as picture&hellip;</i> of the window of Core 5.0 (#2998): the network or a table, and
 * then the windows that UnBBayes 4 opens for them.
 */
final class PrintChoice extends JDialog {

	private static final long serialVersionUID = 1L;

	/** The widest the window gets for the name of a node, in pixels. */
	private static final int MAX_WIDTH = 520;

	private final JRadioButton network;
	private final JRadioButton table;
	/** The cards of <i>Beliefs</i>, if they show; else null. */
	private final transient NetworkBeliefs beliefs;
	/** What the user chose to do; null for Cancel. */
	private transient Runnable chosen;

	/**
	 * Builds the window; it is not shown.
	 * @param window     the network's window
	 * @param controller what prints and saves
	 * @param picture    true to save a picture, false to print
	 */
	PrintChoice(Window owner, NetworkWindow window, NetworkController controller, boolean picture, ResourceBundle words) {
		super(owner, words.getString(picture ? "pictureTitle" : "printTitle"), ModalityType.APPLICATION_MODAL);
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		GraphPane canvas = window.getGraphPane();
		beliefs = beliefsOn(window);

		JLabel heading = new JLabel(getTitle());
		heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() + 3));
		network = new JRadioButton(words.getString("printNetwork"), true);
		network.setName("network");
		table = new JRadioButton(tableText(window, picture, words));
		table.setName("table");
		table.putClientProperty("html.disable", Boolean.TRUE); // a node's name is text, never markup
		table.setEnabled(hasTable(window, picture));
		ButtonGroup group = new ButtonGroup();
		group.add(network);
		group.add(table);

		JPanel choices = new JPanel();
		choices.setLayout(new BoxLayout(choices, BoxLayout.Y_AXIS));
		choices.add(network);
		choices.add(Box.createVerticalStrut(4));
		choices.add(table);
		for (Component each : choices.getComponents()) {
			((JComponent) each).setAlignmentX(Component.LEFT_ALIGNMENT);
		}

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		JButton cancel = new JButton(words.getString("cancelLabel"));
		cancel.setName("cancel");
		cancel.addActionListener(e -> dispose());
		buttons.add(cancel);
		JButton main;
		if (picture) {
			Runnable ofNetwork = beliefs == null ? controller::saveNetImage
					: () -> controller.saveNetImage(beliefs.getCanvas().getPicture());
			// a table that isn't on screen is made for the picture
			Runnable ofTable = beliefs == null && !isTableClosed(window) ? controller::saveTableImage
					: () -> controller.saveTableImage(printed(window, true).get(0));
			main = button("save", words.getString("pictureSave"), ofNetwork, ofTable);
		} else if (beliefs != null) {
			buttons.add(button("preview", words.getString("printPreview"), () -> {
				JComponent cards = beliefs.getCanvas().getPicture();
				controller.previewPrintNet(cards, new Rectangle(cards.getSize()));
			}, () -> {
				beliefs.select(printed(window, false)); // the tables are those of the nodes that are selected in Model
				controller.previewPrintTable();
			}));
			main = button("print", words.getString("printNow"), () -> {
				JComponent cards = beliefs.getCanvas().getPicture();
				controller.printNet(cards, new Rectangle(cards.getSize()));
			}, () -> {
				beliefs.select(printed(window, false));
				controller.printTable();
			});
		} else {
			buttons.add(button("preview", words.getString("printPreview"),
					() -> controller.previewPrintNet(canvas, controller.calculateNetRectangle()),
					controller::previewPrintTable));
			main = button("print", words.getString("printNow"),
					() -> controller.printNet(canvas, controller.calculateNetRectangle()), controller::printTable);
		}
		buttons.add(main);

		JPanel content = new JPanel(new BorderLayout(0, 12));
		content.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
		content.add(heading, BorderLayout.NORTH);
		content.add(choices, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		setContentPane(content);
		getRootPane().setDefaultButton(main);
		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		pack();
		setSize(Math.max(360, Math.min(MAX_WIDTH, getWidth())), getHeight());
		setLocationRelativeTo(owner);
	}

	private JButton button(String name, String text, Runnable forNetwork, Runnable forTable) {
		JButton button = new JButton(text);
		button.setName(name);
		button.addActionListener(e -> {
			chosen = table.isSelected() ? forTable : forNetwork;
			dispose();
		});
		return button;
	}

	/** @return whether a window shows a network that can be printed now; a plug-in's own window prints by itself */
	static boolean canPrint(Component window) {
		return window instanceof NetworkWindow && ((NetworkWindow) window).getNetWindowEdition() != null
				&& ((NetworkWindow) window).getGraphPane() != null && !((NetworkWindow) window).isCompiling();
	}

	/** Asks what to print or to save, and does it. Without a network to print, it does nothing. */
	static void ask(Window owner, Component window, boolean picture, ResourceBundle words) {
		if (canPrint(window)) {
			NetworkWindow shown = (NetworkWindow) window;
			new PrintChoice(owner, shown, shown.getController(), picture, words).ask();
		}
	}

	/** Shows the window, waits, and does what was chosen. */
	void ask() {
		setVisible(true);
		if (chosen != null) {
			chosen.run();
		}
	}

	private static NetworkBeliefs beliefsOn(NetworkWindow window) {
		NetworkBeliefs beliefs = window.getBeliefs();
		return beliefs != null && beliefs.isOpen() ? beliefs : null;
	}

	/** @return whether this is <i>Model</i> in the window of Core 5.0 with its table closed (#2987) */
	private static boolean isTableClosed(NetworkWindow window) {
		ModelTableDock dock = window.getNetWindowEdition().getTableDock();
		return dock != null && !dock.isOpen();
	}

	/**
	 * The tables of the selected nodes are printed, or else the one in the window; a picture is always of that one. <i>Beliefs</i> has no
	 * table, and neither has <i>Model</i> while its table is closed: there it is always the selected nodes, and for a picture one of
	 * them, the one whose table would open if it is among them.
	 */
	private static List<Node> printed(NetworkWindow window, boolean picture) {
		if (beliefsOn(window) != null) {
			List<Node> selected = beliefsOn(window).getCanvas().getSelectedNodes();
			return picture && selected.size() > 1 ? selected.subList(0, 1) : selected;
		}
		if (picture && isTableClosed(window)) {
			List<Node> selected = window.getGraphPane().getSelectedGroup();
			for (Node node : selected) {
				if (node == window.getTableOwner()) { // by identity: two nodes with the same name are equal
					return java.util.Collections.singletonList(node);
				}
			}
			return selected.isEmpty() ? selected : selected.subList(0, 1);
		}
		return picture ? java.util.Collections.<Node>emptyList() : window.getGraphPane().getSelectedGroup();
	}

	private static boolean hasTable(NetworkWindow window, boolean picture) {
		List<Node> selected = printed(window, picture);
		return selected.isEmpty() ? beliefsOn(window) == null && isTableOnScreen(window) : firstWithoutTable(selected) == null;
	}

	/** @return whether today's print windows can make a table of the node: its probabilities, or the options of a decision */
	private static boolean hasTable(Node node) {
		return node.getStatesSize() > 0 && !(node instanceof ContinuousNode) && (!(node instanceof IRandomVariable)
				|| ((IRandomVariable) node).getProbabilityFunction() instanceof PotentialTable);
	}

	/** @return the first node that has no table, such as a continuous one, or null */
	private static Node firstWithoutTable(List<Node> nodes) {
		for (Node node : nodes) {
			if (!hasTable(node)) {
				return node;
			}
		}
		return null;
	}

	/**
	 * @return whether the window shows the table it holds. After a node with a panel of its own, such as a continuous one,
	 *         it still holds the table of the node before
	 */
	private static boolean isTableOnScreen(NetworkWindow window) {
		JTable shown = window.getTable() == null ? null : window.getTable().getTable();
		return window.getTableOwner() != null && shown != null && shown.getWidth() > 0 && shown.getHeight() > 0
				&& SwingUtilities.isDescendingFrom(shown, window.getNetWindowEdition().getCenterPanel());
	}

	/** @return the node's name as the canvas shows it, short or full */
	private static String nameOf(NetworkWindow window, Node node) {
		for (Component each : window.getGraphPane().getComponents()) {
			if (each instanceof UShape && ((UShape) each).getNode() == node) {
				String shown = ((UShape) each).getLabel();
				if (shown != null && !shown.trim().isEmpty()) {
					return shown;
				}
			}
		}
		return node.getLabel() == null || node.getLabel().isEmpty() ? node.getName() : node.getLabel();
	}

	private static String tableText(NetworkWindow window, boolean picture, ResourceBundle words) {
		List<Node> selected = printed(window, picture);
		if (!hasTable(window, picture)) {
			if (picture && beliefsOn(window) == null) {
				selected = window.getGraphPane().getSelectedGroup();
			}
			Node without = beliefsOn(window) == null ? window.getTableOwner() : null;
			if (!selected.isEmpty()) {
				without = firstWithoutTable(selected) != null ? firstWithoutTable(selected) : selected.get(0);
			}
			return without == null ? words.getString("printNoTable")
					: MessageFormat.format(words.getString("printNodeWithoutTable"), nameOf(window, without));
		}
		if (selected.size() > 1) {
			return MessageFormat.format(words.getString("printTables"), selected.size());
		}
		return MessageFormat.format(words.getString("printTable"),
				nameOf(window, selected.isEmpty() ? window.getTableOwner() : selected.get(0)));
	}
}
