package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyBoundsListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.CaseLines.Name;

/**
 * Offers names while a formula or a text is typed (issue #2804, docs/design/numeric-nodes.md): a small list under the word, in
 * which the first name is chosen. Enter, Tab or a click puts the chosen name in, the arrows choose another one, and Esc closes the
 * list. The focus stays in the field. The list lies above the window's content, as the one of {@link ConditionEditor}.
 */
final class NamesList {

	/** So many are shown at once; the others are reached with the arrows. */
	private static final int MOST_ROWS = 6;

	private final JTextComponent field;
	/** gives the names that fit the text and the place of the caret in it */
	private final BiFunction<String, Integer, List<Name>> names;
	private final JList<Name> list = new JList<Name>();
	private final JScrollPane box = new JScrollPane(list);
	/** where the field was, and how large the window */
	private Rectangle opened;
	/** where the word ends for which the list is open */
	private int caret = -1;
	private final AWTEventListener presses = this::pressed;
	private boolean putting;
	/** what a screen reader hears of the field without the list */
	private String description;

	/** Listens to this field from now on. */
	static void offer(JTextComponent field, BiFunction<String, Integer, List<Name>> names) {
		new NamesList(field, names);
	}

	private NamesList(JTextComponent field, BiFunction<String, Integer, List<Name>> names) {
		this.field = field;
		this.names = names;
		list.setName("names");
		list.setFocusable(false);
		box.setFocusable(false);
		box.getVerticalScrollBar().setFocusable(false);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.getAccessibleContext().setAccessibleName(DistributionPanel.word("namesOffered"));
		list.setCellRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> all, Object value, int index, boolean selected, boolean focus) {
				Name name = (Name) value;
				String text = name.getLongName() == null ? name.getName() : name.getName() + "  \u2013  " + name.getLongName();
				super.getListCellRendererComponent(all, text, index, selected, false);
				putClientProperty("html.disable", Boolean.TRUE); // a name is no page
				setText(text);
				return this;
			}
		});
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				int row = list.locationToIndex(e.getPoint());
				if (row >= 0) {
					list.setSelectedIndex(row);
					put();
				}
			}
		});
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				// one letter is typed; more at once are pasted, or put in by the program
				changed(e.getLength() == 1 ? e.getOffset() + 1 : -1);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				changed(isOpen() && e.getLength() == 1 ? e.getOffset() : -1);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// the look of the text
			}
		});
		field.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (isOpen() && key(e.getKeyCode(), e.getModifiersEx())) {
					e.consume();
				}
			}
		});
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				close();
			}
		});
		field.addHierarchyBoundsListener(new HierarchyBoundsListener() {
			@Override
			public void ancestorMoved(HierarchyEvent e) {
				moved();
			}

			@Override
			public void ancestorResized(HierarchyEvent e) {
				moved();
			}
		});
		field.addHierarchyListener(e -> {
			if (!field.isShowing()) {
				close();
			}
		});
		field.addCaretListener(e -> {
			if (isOpen() && !putting && e.getDot() != caret) {
				close(); // it went to another word
			}
		});
	}

	private boolean isOpen() {
		return box.getParent() != null;
	}

	private void changed(int at) {
		JRootPane root = field.getRootPane();
		List<Name> found = at < 0 || root == null || putting ? Collections.<Name>emptyList() : names.apply(field.getText(), at);
		if (found.isEmpty()) {
			close();
			return;
		}
		caret = at;
		list.setListData(found.toArray(new Name[0]));
		list.setSelectedIndex(0);
		list.setVisibleRowCount(Math.min(MOST_ROWS, found.size()));
		// what Enter puts in has the colour of a list with the focus, which this one never has
		list.setSelectionBackground(new Color(UIManager.getColor("List.selectionBackground").getRGB()));
		list.setSelectionForeground(new Color(UIManager.getColor("List.selectionForeground").getRGB()));
		box.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
		if (!isOpen()) {
			root.getLayeredPane().add(box, JLayeredPane.POPUP_LAYER);
			Toolkit.getDefaultToolkit().addAWTEventListener(presses, AWTEvent.MOUSE_EVENT_MASK);
			description = field.getAccessibleContext().getAccessibleDescription();
			field.setFocusTraversalKeysEnabled(false); // else Tab goes to the next field before a listener hears of it
		}
		tell();
		opened = where();
		// the text is painted, and the field scrolled, only after this event
		place(found.get(0).getStart());
		SwingUtilities.invokeLater(() -> {
			if (isOpen()) {
				place(list.getModel().getElementAt(0).getStart());
			}
		});
	}

	/** The focus stays in the field, so a screen reader hears the chosen name from there. */
	private void tell() {
		field.getAccessibleContext().setAccessibleDescription(GraphPane.text("namesChosen", list.getSelectedValue().getName(),
				list.getSelectedIndex() + 1, list.getModel().getSize()));
	}

	private void place(int start) {
		JComponent pane = (JComponent) box.getParent();
		Rectangle word = word(start);
		Point at = SwingUtilities.convertPoint(field, word.x, word.y, pane);
		Dimension size = box.getPreferredSize();
		size.width = Math.min(size.width + UIScale.scale(8), pane.getWidth());
		int gap = UIScale.scale(4);
		int below = at.y + word.height + gap;
		int y = below + size.height <= pane.getHeight() ? below : Math.max(0, at.y - gap - size.height); // never over the word
		box.setBounds(Math.max(0, Math.min(at.x, pane.getWidth() - size.width)), y, size.width, size.height);
		box.validate();
		pane.repaint();
	}

	private Rectangle where() {
		return new Rectangle(SwingUtilities.convertPoint(field, 0, 0, box.getParent()), box.getParent().getSize());
	}

	/** The list goes along when the panel scrolls, as it does to follow the caret, until the word is out of sight. */
	private void moved() {
		if (!isOpen() || where().equals(opened)) {
			return;
		}
		Rectangle now = where();
		Rectangle word = word(list.getModel().getElementAt(0).getStart());
		if (!now.getSize().equals(opened.getSize()) || !field.getVisibleRect().intersects(word)) {
			close();
			return;
		}
		opened = now;
		place(list.getModel().getElementAt(0).getStart());
	}

	private Rectangle word(int start) {
		Rectangle word;
		try {
			word = field.modelToView(Math.min(start, field.getDocument().getLength()));
		} catch (BadLocationException e) {
			word = null;
		}
		return word == null ? new Rectangle(0, 0, 1, field.getHeight()) : word; // it has no size yet
	}

	/** @return whether the list has used the key */
	private boolean key(int code, int modifiers) {
		if (code == KeyEvent.VK_TAB && modifiers != 0) { // it goes back, as without the list
			close();
			if (modifiers == KeyEvent.SHIFT_DOWN_MASK) {
				field.transferFocusBackward();
			}
			return true;
		}
		if (modifiers != 0) {
			return false;
		}
		int count = list.getModel().getSize();
		switch (code) {
		case KeyEvent.VK_DOWN:
		case KeyEvent.VK_UP:
			list.setSelectedIndex((list.getSelectedIndex() + (code == KeyEvent.VK_DOWN ? 1 : count - 1)) % count);
			list.ensureIndexIsVisible(list.getSelectedIndex());
			tell();
			return true;
		case KeyEvent.VK_ENTER:
		case KeyEvent.VK_TAB:
			if (!isThere()) {
				put();
				return true;
			}
			close(); // the name is there already, so the key does what it does without the list
			if (code == KeyEvent.VK_TAB) {
				field.transferFocus();
			}
			return code == KeyEvent.VK_TAB;
		case KeyEvent.VK_ESCAPE:
			close();
			return true;
		default:
			return false;
		}
	}

	private boolean isThere() {
		Name name = list.getSelectedValue();
		return field.getText().substring(name.getStart(), caret).equals(name.getWritten());
	}

	/** A sentence or an empty place doesn't take the focus, so a click there is heard here. */
	private void pressed(AWTEvent event) {
		if (event.getID() == MouseEvent.MOUSE_PRESSED && !SwingUtilities.isDescendingFrom(((MouseEvent) event).getComponent(), box)) {
			close();
		}
	}

	/** Puts the chosen name where the word is. */
	private void put() {
		Name name = list.getSelectedValue();
		int end = caret;
		close();
		putting = true;
		try {
			field.select(name.getStart(), end);
			field.replaceSelection(name.getWritten());
		} finally {
			putting = false;
		}
	}

	private void close() {
		JComponent pane = (JComponent) box.getParent();
		if (pane != null) {
			pane.remove(box);
			Toolkit.getDefaultToolkit().removeAWTEventListener(presses);
			field.setFocusTraversalKeysEnabled(true);
			field.getAccessibleContext().setAccessibleDescription(description);
			pane.repaint();
		}
	}
}
