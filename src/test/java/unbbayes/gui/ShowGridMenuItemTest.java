package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.GridPreference;
import unbbayes.draw.GridPreferenceTestSupport;
import unbbayes.gui.util.Shortcuts;

/**
 * Tests for the View menu's "Show Grid" item (issue #32). The setting is stored in a
 * throw-away preference node (see {@link GridPreferenceTestSupport}), so the user's real
 * choice is left alone.
 */
public class ShowGridMenuItemTest {

	private static final String BUNDLE = "unbbayes.gui.resources.GuiResources";

	@Before
	public void useScratchPreferences() {
		GridPreferenceTestSupport.useScratchNode();
	}

	@After
	public void restorePreferences() throws Exception {
		GridPreferenceTestSupport.restore();
	}

	@Test
	public void hasEnglishAndPortugueseText() {
		ResourceBundle en = ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH);
		ResourceBundle pt = ResourceBundle.getBundle(BUNDLE, new Locale("pt"));
		assertEquals("Show Grid", new ShowGridMenuItem(en).getText());
		assertEquals("Mostrar Grade", new ShowGridMenuItem(pt).getText());
		assertEquals('G', new ShowGridMenuItem(en).getMnemonic());
	}

	@Test
	public void hasTheShowGridShortcut() {
		ShowGridMenuItem item = new ShowGridMenuItem(ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH));
		assertEquals(Shortcuts.menuKey(KeyEvent.VK_QUOTE), item.getAccelerator());
	}

	@Test
	public void isTickedWhenTheGridIsShown() {
		ResourceBundle en = ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH);
		assertTrue(new ShowGridMenuItem(en).isSelected());
		GridPreference.setShowGrid(false);
		assertFalse(new ShowGridMenuItem(en).isSelected());
	}

	@Test
	public void clickingTogglesAndSavesTheSetting() {
		ShowGridMenuItem item = new ShowGridMenuItem(ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH));
		item.doClick();
		assertFalse(item.isSelected());
		assertFalse(GridPreference.isShowGrid());
		assertFalse(GridPreferenceTestSupport.storedValue());
		item.doClick();
		assertTrue(GridPreference.isShowGrid());
		assertTrue(GridPreferenceTestSupport.storedValue());
	}
}
