package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.function.Consumer;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import javax.swing.text.AbstractDocument;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.util.Shortcuts;

/**
 * The field for a description, at the bottom of the inspector. The model has each letter at once, so that saving or closing in the
 * middle of a sentence loses nothing; the rest of the editor hears of it when the focus leaves the field.
 */
class Description extends JScrollPane {

	private static final long serialVersionUID = 1L;

	private final JTextArea field;
	/** What <i>Ctrl</i> or <i>Cmd</i> and <i>Z</i> take back in the field: the typing, as in the table. */
	private final transient ScriptHistory history;
	private final transient Consumer<String> use;
	private String shown = "";
	/** On while the model is shown. */
	private boolean quiet;
	/** Whether something was typed that the editor hasn't heard of. */
	private boolean typed;

	/**
	 * @param hint what the empty field says
	 * @param use  puts the text in the model
	 * @param left is run when the user goes elsewhere after typing
	 */
	Description(String accessibleName, String hint, Consumer<String> use, Runnable left) {
		super(VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
		this.use = use;
		field = new JTextArea(2, 0) {

			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				if (getText().isEmpty()) {
					Graphics2D g = (Graphics2D) g0.create();
					g.addRenderingHints(new RenderingHints(RenderingHints.KEY_TEXT_ANTIALIASING,
							RenderingHints.VALUE_TEXT_ANTIALIAS_ON));
					g.setColor(CanvasPalette.current().mutedText());
					g.setFont(getFont());
					Insets in = getInsets();
					g.drawString(hint, in.left, in.top + g.getFontMetrics().getAscent());
					g.dispose();
				}
			}
		};
		field.setLineWrap(true);
		field.setWrapStyleWord(true);
		field.setName("description");
		field.getAccessibleContext().setAccessibleName(accessibleName);
		field.getAccessibleContext().setAccessibleDescription(hint);
		// Tab goes to the next control, as in the fields above
		field.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
		field.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (typed && !e.isTemporary()) {
					typed = false;
					left.run();
				}
			}
		});
		history = new ScriptHistory((AbstractDocument) field.getDocument());
		int menu = Shortcuts.menuMask();
		on(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu), "undoTyping", () -> goTo(history.undo()));
		on(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu | InputEvent.SHIFT_DOWN_MASK), "redoTyping", () -> goTo(history.redo()));
		on(KeyStroke.getKeyStroke(KeyEvent.VK_Y, menu), "redoTyping", () -> goTo(history.redo()));
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				use();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				use();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a style
			}
		});
		setViewportView(field);
	}

	private void on(KeyStroke key, String name, Runnable run) {
		field.getInputMap().put(key, name);
		field.getActionMap().put(name, new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				run.run();
			}
		});
	}

	private void goTo(int place) {
		if (place >= 0) {
			field.setCaretPosition(place);
		}
	}

	private void use() {
		if (!quiet) {
			shown = field.getText();
			typed = true;
			use.accept(shown);
		}
		revalidate(); // it grows with the text
	}

	/** Shows the element's description, unless the field has it already. */
	void refresh(String text) {
		String now = text == null ? "" : text;
		if (!now.equals(shown)) {
			shown = now;
			quiet = true;
			field.setText(now);
			quiet = false;
			history.clear(); // another text
			field.setCaretPosition(0);
		}
	}

	JTextArea getField() {
		return field;
	}

	/** A long text scrolls; the field grows with a short one. */
	@Override
	public Dimension getPreferredSize() {
		Dimension size = super.getPreferredSize();
		return new Dimension(UIScale.scale(120), Math.min(size.height, UIScale.scale(140)));
	}

	@Override
	public Dimension getMaximumSize() {
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
