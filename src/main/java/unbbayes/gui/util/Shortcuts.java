package unbbayes.gui.util;

import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.KeyStroke;

/**
 * Keyboard shortcuts that follow the platform's conventions: the menu shortcut key is
 * Command (⌘) on macOS and Ctrl on Windows and Linux.
 * <p>
 * Use these helpers instead of {@code isControlDown()} or {@code CTRL_DOWN_MASK}: on macOS,
 * Ctrl+click is a right-click and Ctrl+C is not "copy", so hard-coded Ctrl shortcuts silently
 * do nothing there.
 */
public final class Shortcuts {

	private Shortcuts() {
		// static helpers only
	}

	/**
	 * The platform's menu shortcut modifier, as an extended ({@code *_DOWN_MASK}) mask:
	 * {@link InputEvent#META_DOWN_MASK} on macOS, {@link InputEvent#CTRL_DOWN_MASK} elsewhere.
	 * Without a display (headless tests, servers) it is decided from the OS name, so it
	 * still matches the key bindings look-and-feels install (FlatLaf uses ⌘ on macOS).
	 */
	public static int menuMask() {
		if (GraphicsEnvironment.isHeadless()) {
			return platformDefaultMask();
		}
		try {
			return toExtendedMask(Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
		} catch (HeadlessException e) {
			return platformDefaultMask();
		}
	}

	/**
	 * The extended (<code>*_DOWN_MASK</code>) form of an old-style modifier mask. {@code Toolkit.getMenuShortcutKeyMaskEx()}
	 * is Java 10, so the core, compiled for Java 8 (#1440), asks for the old mask and converts it here.
	 *
	 * @param oldMask a mask of {@code InputEvent.*_MASK} bits
	 * @return the same modifiers as {@code InputEvent.*_DOWN_MASK} bits
	 */
	static int toExtendedMask(int oldMask) {
		int ex = 0;
		if ((oldMask & java.awt.event.InputEvent.SHIFT_MASK) != 0) ex |= java.awt.event.InputEvent.SHIFT_DOWN_MASK;
		if ((oldMask & java.awt.event.InputEvent.CTRL_MASK) != 0) ex |= java.awt.event.InputEvent.CTRL_DOWN_MASK;
		if ((oldMask & java.awt.event.InputEvent.META_MASK) != 0) ex |= java.awt.event.InputEvent.META_DOWN_MASK;
		if ((oldMask & java.awt.event.InputEvent.ALT_MASK) != 0) ex |= java.awt.event.InputEvent.ALT_DOWN_MASK;
		if ((oldMask & java.awt.event.InputEvent.ALT_GRAPH_MASK) != 0) ex |= java.awt.event.InputEvent.ALT_GRAPH_DOWN_MASK;
		return ex;
	}

	/** ⌘ on macOS, Ctrl elsewhere, without asking the toolkit. */
	static int platformDefaultMask() {
		return isMac() ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
	}

	/** True if the platform's menu shortcut key (⌘ or Ctrl) is held during {@code event}. */
	public static boolean isMenuShortcutDown(InputEvent event) {
		return isMenuShortcutDown(event, menuMask());
	}

	/**
	 * True if {@code event} has the modifier in {@code menuMask} held.
	 * Split out from {@link #isMenuShortcutDown(InputEvent)} so tests can pass either mask.
	 */
	static boolean isMenuShortcutDown(InputEvent event, int menuMask) {
		return event != null && (event.getModifiersEx() & menuMask) != 0;
	}

	/**
	 * True if {@code event} is "add to selection" style: the menu shortcut key, or Ctrl.
	 * Ctrl is kept so existing Windows/Linux habits and old documentation still work;
	 * on macOS, ⌘ is the expected key.
	 */
	public static boolean isMenuShortcutOrCtrlDown(InputEvent event) {
		return event != null && (isMenuShortcutDown(event) || event.isControlDown());
	}

	/** A key stroke for {@code keyCode} with the menu shortcut key, e.g. ⌘S / Ctrl+S. */
	public static KeyStroke menuKey(int keyCode) {
		return menuKey(keyCode, 0);
	}

	/**
	 * A key stroke for {@code keyCode} with the menu shortcut key plus {@code extraModifiers}
	 * (extended masks, e.g. {@link InputEvent#SHIFT_DOWN_MASK} for ⇧⌘S).
	 */
	public static KeyStroke menuKey(int keyCode, int extraModifiers) {
		return KeyStroke.getKeyStroke(keyCode, menuMask() | extraModifiers);
	}

	/**
	 * True for the keys that should delete a selection: Delete, and Backspace, which is
	 * what the key labelled "delete" on Mac keyboards sends.
	 */
	public static boolean isDeleteKey(int keyCode) {
		return keyCode == KeyEvent.VK_DELETE || keyCode == KeyEvent.VK_BACK_SPACE;
	}

	/** True when running on macOS. */
	public static boolean isMac() {
		return System.getProperty("os.name", "").toLowerCase().startsWith("mac");
	}

	/**
	 * The Help shortcut: ⌘? on macOS (as in other Mac apps), F1 elsewhere.
	 */
	public static KeyStroke helpKey() {
		return isMac() ? menuKey(KeyEvent.VK_SLASH, InputEvent.SHIFT_DOWN_MASK)
				: KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0);
	}
}
