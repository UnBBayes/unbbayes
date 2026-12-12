package unbbayes.gui.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.JPanel;
import javax.swing.KeyStroke;

import org.junit.Test;

/** Unit tests for {@link Shortcuts}. They run with or without a display. */
public class ShortcutsTest {

	/** Any component works as an event source; JPanel needs no display. */
	private final JPanel source = new JPanel();

	private KeyEvent press(int keyCode, int modifiersEx) {
		return new KeyEvent(source, KeyEvent.KEY_PRESSED, 0L, modifiersEx, keyCode,
				KeyEvent.CHAR_UNDEFINED);
	}

	@Test
	public void menuMaskIsCommandOrCtrl() {
		int mask = Shortcuts.menuMask();
		assertTrue("unexpected mask " + mask,
				mask == InputEvent.META_DOWN_MASK || mask == InputEvent.CTRL_DOWN_MASK);
	}

	@Test
	public void commandCountsAsMenuShortcutOnMacMask() {
		// the bug this fixes: with the macOS mask, ⌘C must count and Ctrl+C must not
		int macMask = InputEvent.META_DOWN_MASK;
		assertTrue(Shortcuts.isMenuShortcutDown(press(KeyEvent.VK_C, InputEvent.META_DOWN_MASK), macMask));
		assertFalse(Shortcuts.isMenuShortcutDown(press(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK), macMask));
	}

	@Test
	public void ctrlCountsAsMenuShortcutOnOtherPlatformsMask() {
		int pcMask = InputEvent.CTRL_DOWN_MASK;
		assertTrue(Shortcuts.isMenuShortcutDown(press(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK), pcMask));
		assertFalse(Shortcuts.isMenuShortcutDown(press(KeyEvent.VK_C, 0), pcMask));
	}

	@Test
	public void menuShortcutIgnoresNullEvents() {
		assertFalse(Shortcuts.isMenuShortcutDown(null, InputEvent.CTRL_DOWN_MASK));
		assertFalse(Shortcuts.isMenuShortcutOrCtrlDown(null));
	}

	@Test
	public void ctrlAlwaysCountsForAddToSelection() {
		assertTrue(Shortcuts.isMenuShortcutOrCtrlDown(press(KeyEvent.VK_CONTROL, InputEvent.CTRL_DOWN_MASK)));
		assertTrue(Shortcuts.isMenuShortcutOrCtrlDown(press(KeyEvent.VK_A, Shortcuts.menuMask())));
		assertFalse(Shortcuts.isMenuShortcutOrCtrlDown(press(KeyEvent.VK_A, InputEvent.SHIFT_DOWN_MASK)));
	}

	@Test
	public void menuKeyCombinesTheMenuMaskWithExtraModifiers() {
		KeyStroke save = Shortcuts.menuKey(KeyEvent.VK_S);
		assertEquals(KeyEvent.VK_S, save.getKeyCode());
		assertEquals(Shortcuts.menuMask(), save.getModifiers() & Shortcuts.menuMask());

		KeyStroke saveAs = Shortcuts.menuKey(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK);
		assertTrue((saveAs.getModifiers() & InputEvent.SHIFT_DOWN_MASK) != 0);
		assertTrue((saveAs.getModifiers() & Shortcuts.menuMask()) != 0);
	}

	@Test
	public void deleteAndBackspaceBothDelete() {
		assertTrue(Shortcuts.isDeleteKey(KeyEvent.VK_DELETE));
		assertTrue(Shortcuts.isDeleteKey(KeyEvent.VK_BACK_SPACE));
		assertFalse(Shortcuts.isDeleteKey(KeyEvent.VK_D));
	}

	@Test
	public void helpKeyIsCommandQuestionMarkOnMacAndF1Elsewhere() {
		KeyStroke help = Shortcuts.helpKey();
		if (Shortcuts.isMac()) {
			assertEquals(KeyEvent.VK_SLASH, help.getKeyCode());
			assertTrue((help.getModifiers() & InputEvent.SHIFT_DOWN_MASK) != 0);
		} else {
			assertEquals(KeyEvent.VK_F1, help.getKeyCode());
		}
	}

	@Test
	public void platformDefaultMaskMatchesTheOperatingSystem() {
		int expected = Shortcuts.isMac() ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
		assertEquals(expected, Shortcuts.platformDefaultMask());
		// with or without a display, the menu mask agrees with the platform
		assertEquals(expected, Shortcuts.menuMask());
	}
}
