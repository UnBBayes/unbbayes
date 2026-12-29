package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The line at the bottom of a window that says what the last action did (MEBN editor 2.0, #2876): a text on the left,
 * the number of warnings if there are any, and a value such as the zoom on the right. The number opens the list of
 * warnings. A line in the divider's colour separates it from what is above.
 * <p>
 * It needs nothing from the main window, so it works in any window, and it follows a change of theme while it is open.
 * Use it on the interface thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class StatusLine extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The text's size, in pixels at 100%. */
	private static final float FONT_SIZE = 12f;
	/** The widest and the tallest the list of warnings gets, in pixels at 100%. */
	private static final int LIST_WIDTH = 420;
	private static final int LIST_HEIGHT = 240;

	/**
	 * Swing's property that shows a text as it is, even if it starts with {@code <html>}. The texts can hold names from
	 * a file someone else made, and Swing would load an image such a name points to.
	 */
	private static final String HTML_DISABLE = "html.disable";

	private final ResourceBundle resource;
	private final CutLabel text = new CutLabel();
	private final JButton warningCount = new JButton() {
		private static final long serialVersionUID = 1L;

		/** No taller than the text, so the line doesn't jump when the first warning arrives. */
		@Override
		public Dimension getPreferredSize() {
			return new Dimension(super.getPreferredSize().width, text.getPreferredSize().height);
		}
	};
	/** Between the text and its action. */
	private final JLabel dot = new JLabel("\u00b7");
	private final JButton action = new JButton() {
		private static final long serialVersionUID = 1L;

		/** No taller than the text, so the line keeps its height. */
		@Override
		public Dimension getPreferredSize() {
			return new Dimension(super.getPreferredSize().width, text.getPreferredSize().height);
		}
	};
	/** Keeps the outline of the action off the number of warnings in a narrow line. */
	private final Component afterAction = Box.createHorizontalStrut(UIScale.scale(8));
	/** What the action does; null while the text has none. */
	private transient Runnable onAction;
	/** Where the keyboard's focus was before it came to the action, or null. */
	private Component focusBeforeAction;
	/** Moves while the program calculates; null otherwise. */
	private JComponent bar;
	private final JLabel value = new JLabel();
	private List<String> warnings = Collections.emptyList();
	/** The button that has the keyboard's focus, or null. */
	private JButton focusedButton;
	/** The list of warnings opened last, or null; it may be closed by now. */
	private JPopupMenu openList;
	/** When the mouse press happened that closed the list last ({@link MouseEvent#getWhen()}), or -1. */
	private long closedByPressAt = -1;
	/** Whether the click going on now has closed the list already, so that it must not open it again. */
	private boolean clickClosedTheList;

	/** An empty status line, in the program's language. */
	public StatusLine() {
		this(unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	StatusLine(ResourceBundle resource) {
		this.resource = resource;
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
		warningCount.putClientProperty(FlatClientProperties.BUTTON_TYPE,
				FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON); // flat, with FlatLaf's hover
		warningCount.setName("warningCount"); // the same in every language, for tests and picture scenarios
		warningCount.setFocusPainted(false); // the focus outline is the new design's only: see paintChildren
		warningCount.putClientProperty(HTML_DISABLE, true);
		warningCount.setIcon(SvgIcons.load(SvgIcons.LUCIDE_DIR + "triangle-alert.svg", 12));
		warningCount.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		warningCount.addActionListener(e -> {
			if (!clickClosedTheList) {
				showWarnings();
			}
		});
		// Swing closes an open list at the press, before the button sees it; the click must not open it again
		warningCount.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				clickClosedTheList = e.getWhen() == closedByPressAt;
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				// later, because the button may act after this listener
				SwingUtilities.invokeLater(() -> clickClosedTheList = false);
			}
		});
		outlineFocus(warningCount);
		prepareAction();
		add(text);
		add(dot);
		add(action);
		add(afterAction);
		add(Box.createHorizontalGlue());
		add(warningCount);
		value.putClientProperty(HTML_DISABLE, true);
		add(value);
		setValue("");
		setWarnings(null);
		applyTheme();
	}

	/** The action after the text: a flat button that looks like a link, for the mouse, Tab, Space and Enter. */
	private void prepareAction() {
		action.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
		action.setName("statusAction"); // the same in every language, for tests and picture scenarios
		action.setFocusPainted(false); // see paintChildren
		action.setRequestFocusEnabled(false); // a click leaves the focus where the user is working
		action.putClientProperty(HTML_DISABLE, true);
		action.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		// Swing gives Enter only to a dialog's default button
		action.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, false), "pressed");
		action.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, true), "released");
		action.addActionListener(e -> {
			Runnable chosen = onAction;
			takeActionAway(); // first, because it works once and what it does may say something new
			if (chosen != null) {
				chosen.run();
			}
		});
		action.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				if (e.getOppositeComponent() != null) { // null: the whole window got the focus back
					focusBeforeAction = e.getOppositeComponent();
				}
			}
		});
		outlineFocus(action);
		dot.setVisible(false);
		action.setVisible(false);
		afterAction.setVisible(false);
	}

	/** Remembers when a button has the focus, for the outline that {@link #paintChildren} draws. */
	private void outlineFocus(JButton button) {
		button.addFocusListener(new FocusListener() {
			@Override
			public void focusGained(FocusEvent e) {
				focusedButton = button;
				repaint();
			}

			@Override
			public void focusLost(FocusEvent e) {
				focusedButton = null;
				repaint();
			}
		});
	}

	/** Hides the action. If it has the keyboard's focus, the focus goes back to where it came from. */
	private void takeActionAway() {
		onAction = null;
		if (action.isVisible() && focusOwner() == action) {
			giveFocusBack(focusBeforeAction);
		}
		focusBeforeAction = null;
		dot.setVisible(false);
		action.setVisible(false);
		afterAction.setVisible(false);
		spaceAfterText();
	}

	/** @param before where the focus was; null, or a component that is gone, for the one before the action; a test counts the calls */
	void giveFocusBack(Component before) {
		if (before == null || !before.isShowing() || !before.requestFocusInWindow()) {
			action.transferFocusBackward();
		}
	}

	/**
	 * Says what the last action did, and offers one thing to do about it: <i>Nodes arranged. &middot; Undo</i>. The offer goes
	 * when it is taken, and with the next text.
	 *
	 * @param message the text, as in {@link #setText(String)}
	 * @param label   what the offer is called, such as "Undo"; null or empty for none
	 * @param run     what it does, on the interface thread; null for no offer
	 */
	public void setText(String message, String label, Runnable run) {
		setText(message);
		if (label == null || label.isEmpty() || run == null) {
			return;
		}
		onAction = run;
		action.setText(label);
		action.getAccessibleContext().setAccessibleName(label);
		action.getAccessibleContext().setAccessibleDescription(getText()); // what it is about
		dot.setVisible(true);
		action.setVisible(true);
		afterAction.setVisible(true);
		spaceAfterText();
	}

	/**
	 * Says what the last action did. An offer of the text before, such as <i>Undo</i>, goes.
	 *
	 * @param message the text, or null for none; it is cut with an ellipsis when there is no room, and then its tooltip
	 *                gives it whole
	 */
	public void setText(String message) {
		String before = getText();
		takeActionAway();
		explain(null);
		// a blank keeps the line's height
		text.setText(message == null || message.isEmpty() ? " " : message);
		// fires a change of the accessible name, which is how a screen reader learns of it; the same text again, such
		// as for a second "Deleted.", is a change only if the name was another one in between
		AccessibleContext accessible = text.getAccessibleContext();
		if (getText().equals(before)) {
			accessible.setAccessibleName(null);
		}
		accessible.setAccessibleName(getText());
	}

	/**
	 * Explains the text in its tooltip, until the next text.
	 *
	 * @param explanation one or two sentences; null for none
	 */
	public void explain(String explanation) {
		text.setExplanation(explanation);
		text.getAccessibleContext().setAccessibleDescription(explanation);
	}

	/** @param busy whether a bar beside the text shows that the program calculates */
	void setBusy(boolean busy) {
		if (busy == (bar != null)) {
			return;
		}
		if (busy) {
			bar = WindowWait.bar(80, 4);
			bar.setName("statusBar");
			add(bar, 1);
		} else {
			remove(bar);
			bar = null;
		}
		revalidate();
		repaint();
	}

	/** @return the text, or an empty one */
	public String getText() {
		return text.getText().trim();
	}

	/**
	 * @param shown the value on the right, such as "100%"; null or empty for none. It is left out while the line is too
	 *              narrow for it
	 */
	public void setValue(String shown) {
		value.setText(shown);
		value.setVisible(shown != null && !shown.isEmpty());
	}

	/** @return the value on the right; null or empty if there is none */
	public String getValue() {
		return value.getText();
	}

	/**
	 * Shows how many warnings there are, in a button that opens their list. A list that is open closes, because its
	 * warnings are the old ones.
	 *
	 * @param messages the warnings; null or empty takes the button away
	 */
	public void setWarnings(List<String> messages) {
		if (openList != null) {
			openList.setVisible(false);
			openList = null;
		}
		warnings = messages == null ? Collections.<String>emptyList()
				: Collections.unmodifiableList(new ArrayList<String>(messages));
		warningCount.setText(MessageFormat.format(resource.getString("statusLineWarnings"), warnings.size()));
		warningCount.setToolTipText(resource.getString("statusLineWarningsToolTip"));
		warningCount.setVisible(!warnings.isEmpty());
	}

	/** @return the warnings, not null */
	public List<String> getWarnings() {
		return warnings;
	}

	/**
	 * Opens the list of warnings above their number, if there are any. Esc, a click elsewhere or a second click on the
	 * number closes it, and the number gets the keyboard's focus back.
	 */
	public void showWarnings() {
		if (warnings.isEmpty() || !warningCount.isShowing()) {
			return;
		}
		JPopupMenu popup = new JPopupMenu();
		popup.setBorder(BorderFactory.createLineBorder(CanvasPalette.current().nodeBorder()));
		JScrollPane list = warningList();
		popup.add(list);
		// the list has the focus, so it hears Esc itself; Swing's own Esc for menus depends on where the menu opened
		list.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
		list.getActionMap().put("close", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				popup.setVisible(false);
			}
		});
		popup.addPopupMenuListener(new ListCloses(popup));
		Dimension size = popup.getPreferredSize();
		// against the line's right end when the list is wider than the room to the right of the button
		int x = Math.min(0, getWidth() - warningCount.getX() - size.width);
		popup.show(warningCount, x, -warningCount.getY() - size.height); // its bottom on the line's top
		openList = popup;
		Window window = SwingUtilities.getWindowAncestor(this);
		// Later, because Swing's menus have just asked for the focus themselves and would take it back.
		SwingUtilities.invokeLater(() -> {
			if (popup.isVisible() && window.isFocused()) { // a window without the keyboard doesn't take it from another one
				// So the arrow keys scroll it. FlatLaf opens the list in a window of its own, out of requestFocusInWindow's reach.
				list.getViewport().getView().requestFocus();
			}
		});
	}

	/** @return the component with the keyboard's focus, or null; a test, whose windows never take the focus, says which */
	Component focusOwner() {
		return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
	}

	/** Puts the keyboard's focus on the number of warnings; a test counts the calls. */
	void focusWarningCount() {
		warningCount.requestFocusInWindow();
	}

	/** Gives the focus back when the list closes, and remembers the click that closed it. */
	private final class ListCloses implements PopupMenuListener {
		private final JPopupMenu popup;

		ListCloses(JPopupMenu popup) {
			this.popup = popup;
		}

		@Override
		public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
			AWTEvent cause = EventQueue.getCurrentEvent();
			closedByPressAt = cause instanceof MouseEvent && cause.getID() == MouseEvent.MOUSE_PRESSED
					? ((MouseEvent) cause).getWhen() : -1;
			Component focused = focusOwner();
			// not when the user went on elsewhere already; a click on something else takes the focus after this
			if (focused != null && SwingUtilities.isDescendingFrom(focused, popup)) {
				focusWarningCount();
			}
		}

		@Override
		public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
			// only closing matters
		}

		@Override
		public void popupMenuCanceled(PopupMenuEvent e) {
			// popupMenuWillBecomeInvisible comes too
		}
	}

	/** The list that {@link #showWarnings()} opens, as tall as its warnings need up to a limit. */
	JScrollPane warningList() {
		CanvasPalette palette = CanvasPalette.current();
		StringBuilder lines = new StringBuilder();
		for (String warning : warnings) {
			lines.append(lines.length() == 0 ? "\u2022 " : "\n\u2022 ").append(warning);
		}
		JTextArea area = new JTextArea(lines.toString());
		area.setEditable(false);
		area.setLineWrap(true);
		// these keys would move the text's cursor, which isn't seen here; without an action they go on to the scroll pane
		for (int key : new int[] { KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_PAGE_UP, KeyEvent.VK_PAGE_DOWN }) {
			area.getInputMap().put(KeyStroke.getKeyStroke(key, 0), "none");
		}
		area.setWrapStyleWord(true);
		area.setFont(font());
		area.setForeground(palette.text());
		area.setBackground(palette.nodeFill());
		area.setMargin(new Insets(8, 12, 8, 12)); // FlatLaf scales it
		area.setCaretPosition(0);
		area.getAccessibleContext().setAccessibleName(warningCount.getText());
		int width = UIScale.scale(LIST_WIDTH);
		area.setSize(width, Short.MAX_VALUE); // wraps the text, so that its height is known
		int height = Math.min(area.getPreferredSize().height, UIScale.scale(LIST_HEIGHT));
		JScrollPane list = new JScrollPane(area, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		list.setBorder(BorderFactory.createEmptyBorder());
		list.setPreferredSize(new Dimension(width, height));
		return list;
	}

	/** Leaves the value out when there is no room for it, instead of letting it run out of the line. */
	@Override
	public void doLayout() {
		super.doLayout();
		if (value.isVisible() && value.getX() + value.getWidth() > getWidth() - getInsets().right) {
			value.setSize(0, value.getHeight());
		}
	}

	/** Adds the focus outline of the new design: 2 px in the text colour, 3 px outside the button. */
	@Override
	protected void paintChildren(Graphics g) {
		super.paintChildren(g);
		if (focusedButton == null || !focusedButton.isVisible()) {
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(CanvasPalette.current().text());
		float width = UIScale.scale(2f);
		g2.setStroke(new BasicStroke(width));
		float out = UIScale.scale(3f) + width / 2; // the middle of the stroke
		Rectangle b = focusedButton.getBounds();
		float arc = UIScale.scale(8f);
		g2.draw(new RoundRectangle2D.Float(b.x - out, b.y - out, b.width + 2 * out, b.height + 2 * out, arc, arc));
		g2.dispose();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (text != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	/** Colours, font and margins, which the theme and its scale decide. */
	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(Math.max(1, UIScale.scale(1)), 0, 0, 0, palette.divider()),
				BorderFactory.createEmptyBorder(UIScale.scale(5), UIScale.scale(12), UIScale.scale(6),
						UIScale.scale(12))));
		Font font = font();
		text.setFont(font);
		text.setForeground(palette.mutedText());
		spaceAfterText();
		dot.setFont(font);
		dot.setForeground(palette.mutedText());
		dot.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(7))); // outside the outline of the action
		action.setFont(font);
		action.setForeground(palette.accent());
		action.setMargin(new Insets(0, 1, 0, 1));
		value.setFont(font);
		value.setForeground(palette.mutedText());
		value.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(12), 0, 0));
		warningCount.setFont(font);
		warningCount.setForeground(palette.warning());
		warningCount.setIconTextGap(UIScale.scale(5));
		warningCount.setMargin(new Insets(0, 4, 0, 4));
	}

	/** Room for the focus outline of the button beside the text when the text is cut; the dot stands closer. */
	private void spaceAfterText() {
		text.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(onAction == null ? 12 : 8)));
	}

	private static Font font() {
		Font base = javax.swing.UIManager.getFont("Label.font");
		return (base == null ? new JLabel().getFont() : base).deriveFont(Font.PLAIN, UIScale.scale(FONT_SIZE));
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJPanel() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.STATUS_BAR;
				}
			};
		}
		return accessibleContext;
	}

	/** @return the button with the number of warnings, for tests */
	JButton getWarningCount() {
		return warningCount;
	}

	/** @return the button with the text's action, for tests */
	JButton getAction() {
		return action;
	}

	/** @return the list of warnings opened last, or null once the warnings changed, for tests */
	JPopupMenu getOpenList() {
		return openList;
	}

	/** @return the label with the value on the right, for tests */
	JLabel getValueLabel() {
		return value;
	}

	/** @return the label with the text, for tests */
	JLabel getTextLabel() {
		return text;
	}
}
