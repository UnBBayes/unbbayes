package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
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
import javax.swing.KeyStroke;

import unbbayes.controller.NetworkController;
import unbbayes.prs.Node;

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
			main = button("save", words.getString("pictureSave"), controller::saveNetImage, controller::saveTableImage);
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

	/** The tables of the selected nodes are printed, or else the one in the window; a picture is always of that one. */
	private static List<Node> printed(NetworkWindow window, boolean picture) {
		return picture ? java.util.Collections.<Node>emptyList() : window.getGraphPane().getSelectedGroup();
	}

	private static boolean hasTable(NetworkWindow window, boolean picture) {
		List<Node> selected = printed(window, picture);
		for (Node node : selected) {
			if (node.getStatesSize() == 0) { // a number has no table
				return false;
			}
		}
		if (!selected.isEmpty()) {
			return true;
		}
		return window.getTableOwner() != null && window.getTable() != null && window.getTable().getTable() != null
				&& window.getTable().getTable().getWidth() > 0 && window.getTable().getTable().getHeight() > 0;
	}

	private static String tableText(NetworkWindow window, boolean picture, ResourceBundle words) {
		if (!hasTable(window, picture)) {
			return words.getString("printNoTable");
		}
		List<Node> selected = printed(window, picture);
		if (selected.size() > 1) {
			return MessageFormat.format(words.getString("printTables"), selected.size());
		}
		Node node = selected.isEmpty() ? window.getTableOwner() : selected.get(0);
		return MessageFormat.format(words.getString("printTable"), node.getName());
	}
}
