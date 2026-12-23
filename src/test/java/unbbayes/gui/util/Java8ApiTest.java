package unbbayes.gui.util;

import static org.junit.Assert.assertEquals;

import java.awt.event.InputEvent;

import org.junit.Test;

/**
 * #1440: the core is compiled with {@code release 8}, so the Java 9 and 10 calls it used to make
 * ({@code getMenuShortcutKeyMaskEx}) has a Java 8 form; these tests pin it. The taskbar icon is in {@code TaskbarIconTest}.
 */
public class Java8ApiTest {

	@Test
	public void oldMaskBecomesTheExtendedMask() {
		assertEquals(InputEvent.CTRL_DOWN_MASK, Shortcuts.toExtendedMask(InputEvent.CTRL_MASK));
		assertEquals(InputEvent.META_DOWN_MASK, Shortcuts.toExtendedMask(InputEvent.META_MASK));
		assertEquals(InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK,
				Shortcuts.toExtendedMask(InputEvent.CTRL_MASK | InputEvent.SHIFT_MASK));
		assertEquals(0, Shortcuts.toExtendedMask(0));
	}

	@Test
	public void menuMaskIsOneOfTheExtendedModifiers() {
		int mask = Shortcuts.menuMask();
		// ⌘ on macOS, Ctrl elsewhere, in the extended form
		assertEquals(true, mask == InputEvent.META_DOWN_MASK || mask == InputEvent.CTRL_DOWN_MASK);
	}
}
