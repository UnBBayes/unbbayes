package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.UIManager;

import unbbayes.util.extension.UnBBayesModule;

/**
 * The one question of quitting with unsaved changes (#2908): every changed window with its own <i>Save it</i>, already
 * checked, instead of one dialog after another. In the new window of Core 5.0 a network that is still calculating has a line
 * too, and the button is off until it is done (#2984). See "Closing and quitting" in docs/design/core-5.md.
 * @see UnBBayesFrame#confirmQuit()
 */
class QuitDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	/** Lines taller than this scroll. */
	private static final int MAX_LIST_HEIGHT = 360;

	/** How often it looks whether a calculation is done. In milliseconds. */
	private static final int FOLLOW_EVERY = 250;

	private static final String MODULE = "unbbayes.quitModule";

	private static final String EVIDENCE = "unbbayes.quitEvidence";

	/** One changed window, and what the user wants for it. */
	static final class Line {
		final UnBBayesModule module;
		final String name;
		/** What to say about it: that it has changes, or why it wasn't saved. */
		String message;
		/** Whether the last attempt to save it failed; the message then has the reason. */
		boolean failed = false;
		/** Whether its file's format can't keep the changes, so that saving opens the file window. */
		boolean needsAnotherFile = false;
		/** Whether to save it before quitting. */
		boolean save = true;
		/** Whether there is something to save; if not, the line only says what no file has. */
		boolean canSave = true;
		/** Whether the line is about the window's evidence, which has its own save, and not about its file. */
		boolean evidence = false;
		/** Whether the network compiles or updates: nobody can quit until that is done. */
		boolean calculating = false;
		/** While it calculates: its line from before, with what the user chose and why it wasn't saved; or null. */
		Line before = null;

		Line(UnBBayesModule module, String name, String message) {
			this.module = module;
			this.name = name;
			this.message = message;
		}
	}

	private final ResourceBundle resource;
	private final List<JCheckBox> checks = new ArrayList<JCheckBox>();
	private final JPanel list = new JPanel();
	private final JScrollPane scroll;
	/** looks whether a calculation has ended or begun; null if nothing is calculated */
	private Timer follow;
	private List<Line> lines;
	private final JButton quit = new JButton();
	private final JButton keepWorking;
	private boolean quitting = false;
	/** whether quitting loses something that can't be saved */
	private boolean loses = false;

	/**
	 * Builds the dialog; it is not shown.
	 * @param owner the main window
	 * @param lines the changed windows, not empty; what the user checks is written into them
	 */
	QuitDialog(Window owner, List<Line> lines, ResourceBundle resource) {
		super(owner, resource.getString("quitTitle"), ModalityType.APPLICATION_MODAL);
		this.resource = resource;
		setDefaultCloseOperation(DISPOSE_ON_CLOSE); // the same as "Keep working"

		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		fill(lines);
		scroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);

		keepWorking = new JButton(resource.getString("quitKeepWorking"));
		keepWorking.addActionListener(e -> dispose());
		quit.addActionListener(e -> {
			quitting = true;
			dispose();
		});
		updateQuitButton();
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		buttons.add(keepWorking);
		buttons.add(quit);

		JLabel heading = new JLabel(resource.getString("quitTitle")); // the title bar alone is easy to miss
		heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() + 3));

		JPanel content = new JPanel(new BorderLayout(0, 12));
		content.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
		content.add(heading, BorderLayout.NORTH);
		content.add(scroll, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		setContentPane(content);
		updateDefaultButton();
		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		pack();
		scroll.setPreferredSize(sizeOfList());
		pack();
		setLocationRelativeTo(owner);
	}

	private Dimension sizeOfList() {
		return new Dimension(Math.max(420, list.getPreferredSize().width + 20),
				Math.min(list.getPreferredSize().height, MAX_LIST_HEIGHT));
	}

	private void updateDefaultButton() {
		getRootPane().setDefaultButton(loses ? keepWorking : quit); // Enter must not lose what no file has
	}

	private void fill(List<Line> newLines) {
		lines = newLines;
		checks.clear();
		loses = false;
		list.removeAll();
		for (final Line line : lines) {
			if (list.getComponentCount() > 0) {
				list.add(Box.createVerticalStrut(14));
			}
			addLine(line);
		}
		if (lines.isEmpty()) { // what was calculating is done, and there is nothing to save
			addMessage(resource.getString("quitCalculated"));
		}
	}

	/**
	 * Keeps the list right while networks calculate: when one is done, or another begins, the lines are made again.
	 * @param calculating the windows that are calculating now
	 * @param newLines the lines as they are now, with what the user has checked
	 */
	void follow(Supplier<Set<UnBBayesModule>> calculating, Supplier<List<Line>> newLines) {
		follow = new Timer(FOLLOW_EVERY, e -> {
			Set<UnBBayesModule> shown = new HashSet<UnBBayesModule>();
			for (Line line : lines) {
				if (line.calculating) {
					shown.add(line.module);
				}
			}
			if (!shown.equals(calculating.get())) {
				replace(newLines.get());
			}
		});
	}

	private void replace(List<Line> newLines) {
		UnBBayesModule focused = null;
		Object focusedEvidence = null;
		for (JCheckBox check : checks) {
			if (check.isFocusOwner()) {
				focused = (UnBBayesModule) check.getClientProperty(MODULE);
				focusedEvidence = check.getClientProperty(EVIDENCE);
			}
		}
		fill(newLines);
		updateQuitButton();
		updateDefaultButton();
		// it grows, but never shrinks: the buttons must not move away from the mouse
		Dimension needed = sizeOfList();
		Dimension now = scroll.getSize();
		if (needed.width > now.width || needed.height > now.height) {
			scroll.setPreferredSize(new Dimension(Math.max(needed.width, now.width), Math.max(needed.height, now.height)));
			pack();
		}
		list.revalidate();
		list.repaint();
		if (focused != null) {
			keepWorking.requestFocusInWindow();
			for (JCheckBox check : checks) {
				if (check.getClientProperty(MODULE) == focused && focusedEvidence.equals(check.getClientProperty(EVIDENCE))) {
					check.requestFocusInWindow();
				}
			}
		}
	}

	/** @return the lines of now, with what the user has checked */
	List<Line> getLines() {
		return lines;
	}

	private void addLine(final Line line) {
		int at = lines.indexOf(line);
		if (at == 0 || lines.get(at - 1).module != line.module) { // a window's second line stands under its name
			JLabel name = new JLabel(line.name);
			name.putClientProperty("html.disable", Boolean.TRUE); // a file's name is text, never markup
			name.setFont(name.getFont().deriveFont(Font.BOLD));
			addLeft(list, name);
		}

		addMessage(line.message);
		if (line.calculating) {
			return;
		}
		if (!line.canSave) {
			line.save = false;
			loses = true;
			return;
		}
		String action = resource.getString(line.evidence ? "quitSaveEvidence" : line.needsAnotherFile ? "closeSaveAs" : "quitSaveIt");
		final JCheckBox check = new JCheckBox(action, line.save);
		// a screen reader reads the box alone, so its name says which network
		check.getAccessibleContext().setAccessibleName(action + ": " + line.name);
		check.addActionListener(e -> {
			line.save = check.isSelected();
			updateQuitButton();
		});
		check.putClientProperty(MODULE, line.module);
		check.putClientProperty(EVIDENCE, line.evidence);
		checks.add(check);
		addLeft(list, check);
	}

	/** Adds a sentence in a text area, because the reason of a failure can be long. */
	private void addMessage(String text) {
		JTextArea message = new JTextArea(text);
		message.setEditable(false);
		message.setFocusable(false);
		message.setOpaque(false);
		message.setLineWrap(true);
		message.setWrapStyleWord(true);
		message.setFont(UIManager.getFont("Label.font"));
		message.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		message.setSize(400, Short.MAX_VALUE); // so that the wrapped text knows its height
		addLeft(list, message);
	}

	private static void addLeft(JPanel list, JComponent component) {
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		list.add(component);
	}

	/** The button says what it does. */
	private void updateQuitButton() {
		boolean calculating = false;
		for (Line line : lines) {
			calculating |= line.calculating;
		}
		quit.setEnabled(!calculating);
		quit.getAccessibleContext().setAccessibleDescription(calculating ? resource.getString("quitCalculating") : null);
		boolean any = false;
		for (JCheckBox check : checks) {
			any |= check.isSelected();
		}
		quit.setText(resource.getString(any ? "quitSaveAndQuit" : !checks.isEmpty() ? "quitWithoutSaving"
				: loses ? "quitAnyway" : "quitNow"));
	}

	/** Shows the question and waits. @return whether to quit, after saving the checked lines */
	boolean ask() {
		if (follow != null) {
			follow.start();
		}
		try {
			setVisible(true);
		} finally {
			if (follow != null) {
				follow.stop();
			}
		}
		return quitting;
	}
}
