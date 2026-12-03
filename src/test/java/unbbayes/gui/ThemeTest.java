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
}
