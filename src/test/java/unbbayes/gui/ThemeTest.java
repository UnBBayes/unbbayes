package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests for {@link Theme}. They cover the pure decision logic only: installing a
 * look and feel or asking the operating system needs a display and is checked by hand
 * (screenshots in the pull request).
 */
public class ThemeTest {

	@Test
	public void parseAcceptsNamesIgnoringCaseAndSpaces() {
		assertEquals(Theme.LIGHT, Theme.parse("light"));
		assertEquals(Theme.DARK, Theme.parse("DARK"));
		assertEquals(Theme.SYSTEM, Theme.parse(" System "));
	}

	@Test
	public void parseReturnsNullForUnknownValues() {
		assertNull(Theme.parse(null));
		assertNull(Theme.parse(""));
		assertNull(Theme.parse("metal")); // the old look-and-feel names are not themes
	}

	@Test
	public void resolveDefaultsToSystem() {
		assertEquals(Theme.SYSTEM, Theme.resolve(null, null));
	}

	@Test
	public void resolveUsesSavedValueWhenNoProperty() {
		assertEquals(Theme.DARK, Theme.resolve(null, "DARK"));
	}

	@Test
	public void resolvePrefersPropertyOverSavedValue() {
		assertEquals(Theme.LIGHT, Theme.resolve("light", "DARK"));
	}

	@Test
	public void resolveIgnoresInvalidPropertyAndFallsBack() {
		// a typo in -Dunbbayes.theme must not stop the app or override the saved choice
		assertEquals(Theme.DARK, Theme.resolve("drak", "DARK"));
		assertEquals(Theme.SYSTEM, Theme.resolve("drak", "nonsense"));
	}

	@Test
	public void fixedThemesIgnoreTheOperatingSystem() {
		assertFalse(Theme.LIGHT.isDark(true));
		assertTrue(Theme.DARK.isDark(false));
	}

	@Test
	public void systemThemeFollowsTheOperatingSystem() {
		assertTrue(Theme.SYSTEM.isDark(true));
		assertFalse(Theme.SYSTEM.isDark(false));
	}

	@Test
	public void setIfAbsentKeepsAnExistingValue() {
		String key = "unbbayes.test.themeProperty";
		try {
			System.setProperty(key, "from-command-line");
			Theme.setIfAbsent(key, "default");
			assertEquals("from-command-line", System.getProperty(key));
		} finally {
			System.clearProperty(key);
		}
	}

	@Test
	public void setIfAbsentSetsAMissingValue() {
		String key = "unbbayes.test.themeProperty2";
		try {
			Theme.setIfAbsent(key, "default");
			assertEquals("default", System.getProperty(key));
		} finally {
			System.clearProperty(key);
		}
	}

	/** Light keeps FlatLaf's defaults; dark overrides the internal-frame title bars. */
	@Test
	public void uiOverridesOnlyChangeDarkTitleBars() {
		assertTrue(Theme.uiOverrides(false, WindowStyle.CLASSIC).isEmpty());
		assertEquals(new java.util.HashSet<String>(java.util.Arrays.asList("InternalFrame.activeTitleBackground",
				"InternalFrame.inactiveTitleBackground")), Theme.uiOverrides(true, WindowStyle.CLASSIC).keySet());
	}

	/**
	 * Installed dark theme: an active internal-frame title bar is not darker than the window
	 * background (it used to be near black, see the visual review). Works headless: installing
	 * a look and feel does not need a display.
	 */
	@Test
	public void darkTitleBarIsNotDarkerThanBackground() {
		try {
			Theme.setup(true);
			java.awt.Color title = javax.swing.UIManager.getColor("InternalFrame.activeTitleBackground");
			java.awt.Color background = javax.swing.UIManager.getColor("Panel.background");
			assertTrue("title " + title + " vs background " + background,
					luminance(title) >= luminance(background));
		} finally {
			Theme.setup(false);
		}
	}

	private static double luminance(java.awt.Color c) {
		return 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
	}
}
