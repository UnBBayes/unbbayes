package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;
import java.awt.KeyEventDispatcher;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import unbbayes.gui.table.TableKeys;

/**
 * <b>F6</b> and <b>⇧F6</b>, which move the keyboard's focus to the next and the previous part of a window (Core 5.0,
 * #2981): tool bar, list, canvas, panel. A part gets the focus where it had it last, or at its first control. Parts
 * that don't show are skipped, and after the last one comes the first.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class PartKeys {

	/**
	 * A part with this client property hands the focus to that component on the first visit, instead of its first control:
	 * the canvas, not the tools above it.
	 */
	public static final String FIRST = "PartKeys.first";

	/** On the component that the keys are installed on, the keys: an outer window finds them there. */
	private static final String INSTALLED = "PartKeys.installed";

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
		window.putClientProperty(INSTALLED, keys);
		keys.listen(window);
		return keys;
	}

	/**
	 * @return the keys of an editor inside this component that shows, such as the MEBN editor, or null. A window around
	 *         it goes through that editor's parts, between its own.
	 */
	static PartKeys under(Container in) {
		for (Component child : in.getComponents()) {
			if (!child.isVisible()) {
				continue;
			}
			Object keys = child instanceof JComponent ? ((JComponent) child).getClientProperty(INSTALLED) : null;
			if (keys == null && child instanceof Container) {
				keys = under((Container) child);
			}
			if (keys != null) {
				return (PartKeys) keys;
			}
		}
		return null;
	}

	/** @return the parts of this moment */
	JComponent[] getParts() {
		return current.get();
	}

	/**
	 * Takes F6 before the component with the focus and everything around it: a split pane and a table's cell have their own
	 * uses for the key, which would keep the focus where it is. It listens only while the window can show.
	 */
	private void listen(final JComponent window) {
		final KeyboardFocusManager focus = KeyboardFocusManager.getCurrentKeyboardFocusManager();
		final KeyEventDispatcher keys = e -> pressed(window, focus.getFocusOwner(), e);
		window.addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0) {
				focus.removeKeyEventDispatcher(keys); // never twice
				if (window.isDisplayable()) {
					focus.addKeyEventDispatcher(keys);
				}
			}
		});
		if (window.isDisplayable()) {
			focus.addKeyEventDispatcher(keys);
		}
	}

	/**
	 * @return whether this was F6 or Shift+F6 inside the window, which then does nothing else. A number that is being typed
	 *         in a table counts first; if the table doesn't take it, the focus stays.
	 */
	private boolean pressed(JComponent window, Component from, KeyEvent e) {
		if (e.getID() != KeyEvent.KEY_PRESSED || e.getKeyCode() != KeyEvent.VK_F6
				|| (e.getModifiersEx() & ~InputEvent.SHIFT_DOWN_MASK) != 0
				|| from == null || !SwingUtilities.isDescendingFrom(from, window)) {
			return false;
		}
		for (Container outer = window.getParent(); outer != null; outer = outer.getParent()) {
			if (outer instanceof JComponent && ((JComponent) outer).getClientProperty(INSTALLED) != null) {
				return false; // the window around goes through these parts too
			}
		}
		JTable table = (JTable) SwingUtilities.getAncestorOfClass(JTable.class, from);
		if (table != null && table.isEditing() && !TableKeys.counted(table)) {
			return true;
		}
		Component next = move(table != null ? table : from, e.isShiftDown() ? -1 : 1, window);
		if (next != null) {
			// says that the keyboard brought the focus, which the line of keys under a canvas asks
			next.requestFocusInWindow(e.isShiftDown() ? FocusEvent.Cause.TRAVERSAL_BACKWARD : FocusEvent.Cause.TRAVERSAL_FORWARD);
		}
		return true;
	}

	/** @return what gets the focus after this component, one part further; null if no part can have it */
	Component move(Component from, int step) {
		return move(from, step, null);
	}

	/** @param inside if not null, a part that was taken out of this component, such as a closed table, is skipped */
	private Component move(Component from, int step, Component inside) {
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
			JComponent part = parts[Math.floorMod(at + step * i, parts.length)];
			Component target = inside == null || SwingUtilities.isDescendingFrom(part, inside) ? targetIn(part) : null;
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
