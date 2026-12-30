package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

/**
 * <b>F6</b> and <b>⇧F6</b>, which move the keyboard's focus to the next and the previous part of a window (Core 5.0,
 * #2981): tool bar, list, canvas, panel. A part gets the focus where it had it last, or at its first control. Parts
 * that don't show are skipped, and after the last one comes the first.
 * <p>
 * A {@code JSplitPane} inside a part takes F6 for itself, so take the key out of its input map there.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class PartKeys {

	/**
	 * A part with this client property hands the focus to that component on the first visit, instead of its first control:
	 * the canvas, not the tools above it.
	 */
	public static final String FIRST = "PartKeys.first";

	private final Supplier<JComponent[]> current;
	/** Where the focus was in each part. Weak, so that a part's old content isn't kept. */
	private final WeakHashMap<Component, Integer> last = new WeakHashMap<Component, Integer>();
	private int clock;

	private PartKeys(Supplier<JComponent[]> current) {
		this.current = current;
	}

	/**
	 * Makes F6 and ⇧F6 go through these parts while the focus is inside a component.
	 *
	 * @param window the component that holds all the parts, such as an internal frame's root pane
	 * @param parts  the parts, in their order
	 * @return the keys, which nothing has to keep
	 */
	public static PartKeys install(JComponent window, JComponent... parts) {
		JComponent[] copy = parts.clone();
		return install(window, () -> copy);
	}

	/**
	 * The same for a window whose parts change, such as the main window with its tabs.
	 *
	 * @param current gives the parts of the moment, in their order; asked at every press
	 */
	public static PartKeys install(JComponent window, Supplier<JComponent[]> current) {
		PartKeys keys = new PartKeys(current);
		keys.on(window, KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "nextPart", 1);
		keys.on(window, KeyStroke.getKeyStroke(KeyEvent.VK_F6, InputEvent.SHIFT_DOWN_MASK), "previousPart", -1);
		return keys;
	}

	private void on(JComponent window, KeyStroke key, String name, final int step) {
		window.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(key, name);
		window.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				Component next = move(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner(), step);
				if (next != null) {
					next.requestFocusInWindow();
				}
			}
		});
	}

	/** @return what gets the focus after this component, one part further; null if no part can have it */
	Component move(Component from, int step) {
		JComponent[] parts = current.get();
		int at = -1;
		for (int i = 0; i < parts.length; i++) {
			if (from != null && SwingUtilities.isDescendingFrom(from, parts[i])) {
				at = i;
				last.put(from, clock++);
			}
		}
		if (at < 0 && step < 0) {
			at = 0; // from outside, back goes to the last part
		}
		for (int i = 1; i <= parts.length; i++) {
			Component target = targetIn(parts[Math.floorMod(at + step * i, parts.length)]);
			if (target != null) {
				return target;
			}
		}
		return null;
	}

	/** @return where the focus was in this part, or its first control; null if it can't have the focus */
	private Component targetIn(JComponent part) {
		if (!shows(part)) {
			return null;
		}
		Component latest = null;
		for (Component c : last.keySet()) {
			if (SwingUtilities.isDescendingFrom(c, part) && shows(c) && c.isEnabled() && c.isFocusable()
					&& (latest == null || last.get(c) > last.get(latest))) {
				latest = c;
			}
		}
		if (latest != null) {
			return latest;
		}
		Object first = part.getClientProperty(FIRST);
		if (first instanceof Component && shows((Component) first) && ((Component) first).isFocusable()) {
			return (Component) first;
		}
		return firstControl(part);
	}

	/**
	 * Goes through a part in its own order, and takes the first control. Nothing has to be on the screen.
	 *
	 * @return what gets the focus when the part does: this component or one in it; null if there is none
	 */
	public static Component firstControl(Component c) {
		if (!c.isVisible()) {
			return null;
		}
		if (c instanceof JComboBox && ((JComboBox<?>) c).isEditable()) {
			c = ((JComboBox<?>) c).getEditor().getEditorComponent(); // its field takes the keys
		}
		if (c.isFocusable() && c.isEnabled() && isControl(c)) {
			return c;
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				Component found = firstControl(child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/**
	 * Every Swing component can have the focus; only the ones that do something with keys are worth it. The canvas
	 * listens to its keys, and a table and a combo box have theirs in another input map.
	 */
	private static boolean isControl(Component c) {
		return !(c instanceof JComponent) || listensToKeys(c) || c instanceof JTable
				|| c instanceof JComboBox
				|| ((JComponent) c).getInputMap(JComponent.WHEN_FOCUSED).allKeys() != null;
	}

	/** Swing's tooltips listen to the keys of everything that has one, also of a label. They don't count. */
	private static boolean listensToKeys(Component c) {
		for (KeyListener listener : c.getKeyListeners()) {
			if (listener.getClass().getEnclosingClass() != ToolTipManager.class) {
				return true;
			}
		}
		return false;
	}

	/** Visible, and so is everything around it; unlike isShowing(), it doesn't need a window on the screen. */
	private static boolean shows(Component c) {
		for (Component at = c; at != null && !(at instanceof java.awt.Window); at = at.getParent()) {
			if (!at.isVisible()) {
				return false;
			}
		}
		return true;
	}
}
