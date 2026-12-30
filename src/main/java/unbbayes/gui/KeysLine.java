package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.util.Shortcuts;

/**
 * The box on a canvas with the keys that work there (#2994; "Accessibility" in {@code docs/design/core-5.md}). It shows
 * while the canvas has the focus from the keyboard: after F6 or Tab brought the focus, or after a key was pressed there,
 * until the mouse is used. It lies over the canvas, beside the zoom buttons ({@link CanvasScrollPane#setKeys}), so nothing
 * moves when it comes or goes. <i>View</i> &rsaquo; <i>Keys</i> turns it off.
 */
final class KeysLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final String KEY = "showKeys";

	/** Where the choice of <i>View</i> &rsaquo; <i>Keys</i> is kept; replaced by tests, so they leave the real one alone. */
	static Preferences preferences;

	private final Component canvas;
	private final WrappedText text = new WrappedText(false);
	/** The words, with the parts in bold between two marks: for the width they take on one line. */
	private final String words;
	private transient AWTEventListener mouse;
	/** Where the canvas has to stand for its keys to hold, or null for anywhere; see {@link #onlyIn}. */
	private Component home;
	/** Whether the canvas has the focus, or has it but for a menu or another window. */
	private boolean focused;
	/** Whether the keyboard was used last: the program may take the focus away and give it back, as after an update. */
	private boolean byKeyboard;

	private KeysLine(Component canvas, String words) {
		super(new BorderLayout());
		this.canvas = canvas;
		this.words = words;
		setName("keysLine");
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), UIScale.scale(12), UIScale.scale(6), UIScale.scale(12)));
		text.setMarked(words);
		add(text);
		setVisible(false);
		// a press on the box closes it, and does nothing to a card below it
		addMouseListener(new MouseAdapter() {
		});
		canvas.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				focused = true;
				if (e.getCause() == FocusEvent.Cause.TRAVERSAL || e.getCause() == FocusEvent.Cause.TRAVERSAL_FORWARD
						|| e.getCause() == FocusEvent.Cause.TRAVERSAL_BACKWARD) {
					byKeyboard = true;
				}
				changed();
			}

			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) { // a menu or another window: the line stays
					focused = false;
					changed();
				}
			}
		});
		canvas.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				int code = e.getKeyCode();
				if (!e.isMetaDown() && !e.isControlDown() && code != KeyEvent.VK_SHIFT && code != KeyEvent.VK_ALT
						&& code != KeyEvent.VK_META && code != KeyEvent.VK_CONTROL) { // a shortcut says nothing
					focused = true;
					byKeyboard = true;
					changed();
					SwingUtilities.invokeLater(KeysLine.this::changed); // the key may move the focused card under the box
				}
			}
		});
	}

	/** Shows or hides the box, and has the canvas place it again. */
	private void changed() {
		setVisible(isListing());
		Container pane = getParent();
		if (pane != null) {
			pane.revalidate();
			pane.repaint();
		}
	}

	/** @return its size where it may be this wide: on one line, or wrapped between two keys */
	Dimension sizeIn(int room) {
		String[] parts = words.split(String.valueOf(DecisionWords.BOLD), -1);
		int line = 0;
		for (int i = 0; i < parts.length; i++) {
			line += WrappedText.trueMetrics(PartButton.font(i % 2 == 0 ? Font.PLAIN : Font.BOLD, 13)).stringWidth(parts[i]);
		}
		Insets in = getInsets();
		int width = Math.min(room, line + in.left + in.right + UIScale.scale(8));
		setSize(width, Short.MAX_VALUE); // the text takes its width from here
		return new Dimension(width, text.getPreferredSize().height + in.top + in.bottom);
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

	/** One key and what it does; a narrow line wraps between two of them, not inside one. */
	private static String key(String key, String does) {
		return "     " + DecisionWords.BOLD + key + DecisionWords.BOLD + "\u00a0\u00a0" + does.replace(' ', '\u00a0');
	}

	/**
	 * The keys are only listed while the canvas stands in this place: elsewhere, as in the view of a compiled network, they
	 * don't hold.
	 */
	KeysLine onlyIn(Component place) {
		home = place;
		return this;
	}

	/** @return whether the keys are listed now */
	boolean isListing() {
		return focused && byKeyboard && isWanted() && (home == null || SwingUtilities.isDescendingFrom(this, home));
	}

	/** The shapes on a canvas take the mouse for themselves, so a press is heard for every window. */
	@Override
	public void addNotify() {
		super.addNotify();
		mouse = e -> {
			if (e.getID() == MouseEvent.MOUSE_PRESSED) {
				byKeyboard = false;
				// after the press has found what is under the mouse: hidden at once, the box would let it through to a card
				SwingUtilities.invokeLater(this::changed);
			}
		};
		Toolkit.getDefaultToolkit().addAWTEventListener(mouse, AWTEvent.MOUSE_EVENT_MASK);
	}

	@Override
	public void removeNotify() {
		Toolkit.getDefaultToolkit().removeAWTEventListener(mouse);
		super.removeNotify();
	}

	/** The outline and the corners of the zoom box. */
	@Override
	protected void paintComponent(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		float arc = UIScale.scale(16f);
		RoundRectangle2D box = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
		g.setColor(CanvasPalette.current().canvas());
		g.fill(box); // the colour of a selection lets the cards under it through
		g.setColor(CanvasPalette.current().selectionFill());
		g.fill(box);
		g.setColor(CanvasPalette.current().outline());
		g.draw(box);
		g.dispose();
	}

	/** @return whether <i>View</i> &rsaquo; <i>Keys</i> is ticked, as it is until the user says otherwise */
	static boolean isWanted() {
		return preferences().getBoolean(KEY, true);
	}

	/** Keeps the choice, and shows or hides the box in every window. */
	static void setWanted(boolean wanted) {
		preferences().putBoolean(KEY, wanted);
		for (Window window : Window.getWindows()) {
			refreshIn(window);
		}
	}

	private static void refreshIn(Component in) {
		if (in instanceof KeysLine) {
			((KeysLine) in).changed();
		} else if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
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
