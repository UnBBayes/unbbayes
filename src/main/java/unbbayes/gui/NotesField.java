package unbbayes.gui;

import java.awt.AWTKeyStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

/**
 * The <i>Notes</i> at the end of the node's panel (issue #2986): a text of three lines or more, which is taken when the field
 * is left, so one visit is one step of <i>Undo</i>. Esc puts back what was there; Tab goes on to the next field.
 */
final class NotesField extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JTextArea text;
	/** What the empty field says; a node and a network have their own words. */
	private String placeholder;
	private final transient Consumer<String> take;
	/** What the network has; the field's text differs from it only while the user types. */
	private String loaded = "";

	NotesField(String title, String placeholder, Consumer<String> take) {
		this.take = take;
		this.placeholder = placeholder;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setAlignmentX(Component.LEFT_ALIGNMENT);
		text = new JTextArea(3, 0) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				if (getText().isEmpty()) {
					paintPlaceholder(this, NotesField.this.placeholder, g);
				}
			}
		};
		text.setName("notes");
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setBorder(UIManager.getBorder("TextField.border"));
		text.setAlignmentX(Component.LEFT_ALIGNMENT);
		text.getAccessibleContext().setAccessibleName(title);
		text.getAccessibleContext().setAccessibleDescription(placeholder);
		Set<AWTKeyStroke> none = null; // the look and feel's keys for the next and the last field, not the area's
		text.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, none);
		text.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, none);
		text.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) {
					takeIfTyped();
				}
			}
		});
		text.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "putBack");
		text.getActionMap().put("putBack", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				text.setText(loaded);
			}
		});
		JLabel heading = new JLabel(title);
		heading.setLabelFor(text);
		heading.setFont(PartButton.font(java.awt.Font.BOLD, 13f));
		heading.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(heading);
		add(Box.createVerticalStrut(UIScale.scale(6)));
		add(text);
	}

	/** The placeholder wraps as typed text would, which a text area doesn't do by itself. */
	private static void paintPlaceholder(JTextArea area, String placeholder, Graphics g) {
		JLabel label = new JLabel("<html>" + placeholder);
		label.setFont(area.getFont());
		label.setForeground(UIManager.getColor("TextField.placeholderForeground"));
		label.setVerticalAlignment(JLabel.TOP);
		Insets insets = area.getInsets();
		label.setSize(area.getWidth() - insets.left - insets.right, area.getHeight() - insets.top - insets.bottom);
		Graphics inside = g.create(insets.left, insets.top, label.getWidth(), label.getHeight());
		label.paint(inside);
		inside.dispose();
	}

	/** Shows what the network has, and keeps what is being typed while that is the same. */
	void load(String value) {
		String next = value == null ? "" : value;
		if (!next.equals(loaded)) {
			loaded = next;
			text.setText(next);
			revalidate();
		}
	}

	/** @param words what the field says while it is empty, also to a screen reader */
	void setPlaceholder(String words) {
		placeholder = words;
		text.getAccessibleContext().setAccessibleDescription(words);
		text.repaint();
	}

	/** For another node or network: nothing typed for the last one stays. */
	void forget() {
		loaded = "";
		text.setText("");
	}

	/** Takes what is typed, as when the field is left. */
	void takeIfTyped() {
		String typed = text.getText();
		if (!typed.equals(loaded)) {
			loaded = typed;
			take.accept(typed);
		}
	}

	@Override
	public java.awt.Dimension getMaximumSize() {
		return new java.awt.Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

}
