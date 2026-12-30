package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.util.Shortcuts;

/**
 * The line under a canvas with the keys that work there (#2994; "Accessibility" in {@code docs/design/core-5.md}). It shows
 * while the canvas has the focus from the keyboard: after F6 or Tab brought the focus, or after a key was pressed there. A press
 * of the mouse on the canvas takes it away, when the button comes up, and <i>View</i> &rsaquo; <i>Keys</i> hides it for good.
 */
final class KeysLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final String KEY = "showKeys";

	/** Where the choice of <i>View</i> &rsaquo; <i>Keys</i> is kept; replaced by tests, so they leave the real one alone. */
	static Preferences preferences;

	private final Component canvas;
	private final WrappedText text = new WrappedText(false);
	private transient AWTEventListener mouse;
	/** Whether the canvas has the focus from the keyboard. */
	private boolean byKeyboard;
	/** Whether a button of the mouse is down. The line doesn't go then: see {@link #refresh}. */
	private boolean mouseDown;

	private KeysLine(Component canvas, String words) {
		super(new BorderLayout());
		this.canvas = canvas;
		setName("keysLine");
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), UIScale.scale(16), UIScale.scale(6), UIScale.scale(16)));
		text.setMarked(words);
		add(text);
		setVisible(false);
		canvas.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				if (e.getCause() == FocusEvent.Cause.TRAVERSAL || e.getCause() == FocusEvent.Cause.TRAVERSAL_FORWARD
						|| e.getCause() == FocusEvent.Cause.TRAVERSAL_BACKWARD) {
					setByKeyboard(true);
				}
			}

			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) { // a menu or another window: the line stays
					setByKeyboard(false);
				}
			}
		});
		canvas.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				int code = e.getKeyCode();
				if (!e.isMetaDown() && !e.isControlDown() && code != KeyEvent.VK_SHIFT && code != KeyEvent.VK_ALT
						&& code != KeyEvent.VK_META && code != KeyEvent.VK_CONTROL) { // a shortcut says nothing
					setByKeyboard(true);
				}
			}
		});
	}

	/** @return the line under the cards of <i>Beliefs</i> */
	static KeysLine beliefs(Component canvas, ResourceBundle words) {
		return new KeysLine(canvas, title(words) + key("\u2191\u2193", words.getString("keysState"))
				+ key(words.getString("keysSpace"), words.getString("keysObserve"))
				+ key(words.getString("keysArrows") + "\u00a0+\u00a0" + (Shortcuts.isMac() ? "\u2325" : "Alt"), words.getString("keysNode"))
				+ key("F6", words.getString("keysPart")));
	}

	/** @return the line under the canvas of <i>Model</i> */
	static KeysLine model(Component canvas, ResourceBundle words) {
		return new KeysLine(canvas, title(words) + key("Enter", words.getString("keysTable"))
				+ key(Shortcuts.isMac() ? "\u232b" : "Delete", words.getString("keysRemove"))
				+ key("F6", words.getString("keysPart")));
	}

	private static String title(ResourceBundle words) {
		return DecisionWords.BOLD + words.getString("keysTitle") + DecisionWords.BOLD;
	}

	private static String key(String key, String does) {
		return "     " + DecisionWords.BOLD + key + DecisionWords.BOLD + "\u00a0 " + does;
	}

	/** @return this component with the line under it */
	JComponent under(Component above) {
		JPanel both = new JPanel(new BorderLayout());
		both.add(above, BorderLayout.CENTER);
		both.add(this, BorderLayout.SOUTH);
		return both;
	}

	private void setByKeyboard(boolean keyboard) {
		byKeyboard = keyboard;
		refresh();
	}

	/**
	 * Shows or hides the line, which makes the canvas lower or higher. It doesn't go while the mouse is down: the canvas of
	 * <i>Beliefs</i> centres its cards, so they would move, and the button would come up beside what it went down on.
	 */
	private void refresh() {
		boolean shown = byKeyboard && isWanted();
		if (shown != isVisible() && (shown || !mouseDown)) {
			setVisible(shown);
			revalidate();
		}
	}

	/** The shapes on a canvas take the mouse for themselves, so the press is heard for the whole window. */
	@Override
	public void addNotify() {
		super.addNotify();
		mouse = e -> {
			if (e.getID() == MouseEvent.MOUSE_PRESSED) {
				mouseDown = true;
				if (e.getSource() instanceof Component && SwingUtilities.isDescendingFrom((Component) e.getSource(), canvas)) {
					setByKeyboard(false);
				}
			} else if (e.getID() == MouseEvent.MOUSE_RELEASED) {
				mouseDown = false;
				SwingUtilities.invokeLater(this::refresh); // after the canvas has had it
			}
		};
		Toolkit.getDefaultToolkit().addAWTEventListener(mouse, AWTEvent.MOUSE_EVENT_MASK);
	}

	@Override
	public void removeNotify() {
		Toolkit.getDefaultToolkit().removeAWTEventListener(mouse);
		super.removeNotify();
	}

	@Override
	protected void paintComponent(Graphics g) {
		g.setColor(CanvasPalette.current().selectionFill());
		g.fillRect(0, 0, getWidth(), getHeight());
	}

	/** @return whether <i>View</i> &rsaquo; <i>Keys</i> is ticked, as it is until the user says otherwise */
	static boolean isWanted() {
		return preferences().getBoolean(KEY, true);
	}

	/** Keeps the choice and shows or hides the lines of every window. */
	static void setWanted(boolean wanted) {
		preferences().putBoolean(KEY, wanted);
		for (Window window : Window.getWindows()) {
			refreshIn(window);
		}
	}

	private static void refreshIn(Component in) {
		if (in instanceof KeysLine) {
			((KeysLine) in).refresh();
		} else if (in instanceof java.awt.Container) {
			for (Component child : ((java.awt.Container) in).getComponents()) {
				refreshIn(child);
			}
		}
	}

	private static Preferences preferences() {
		if (preferences == null) {
			preferences = Preferences.userNodeForPackage(KeysLine.class);
		}
		return preferences;
	}
}
