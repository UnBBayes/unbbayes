package unbbayes.gui;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import unbbayes.draw.CanvasPalette;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

/**
 * The application's look and feel: FlatLaf in a light or dark variant, or whichever
 * of the two the operating system currently uses.
 * <p>
 * The choice is read, in order, from the {@code unbbayes.theme} system property
 * ({@code light}, {@code dark} or {@code system}), from the user's saved preference,
 * and finally defaults to {@link #SYSTEM}.
 */
public enum Theme {
	LIGHT, DARK, SYSTEM;

	/** System property that overrides the saved preference, e.g. {@code -Dunbbayes.theme=dark}. */
	public static final String PROPERTY = "unbbayes.theme";

	private static final String PREF_KEY = "theme";

	/** The theme chosen since the program started, or null. Package-private for tests. */
	static volatile Theme chosen;

	/** Returns the theme to use: system property, then saved preference, then {@link #SYSTEM}. */
	public static Theme current() {
		return resolve(System.getProperty(PROPERTY), prefs().get(PREF_KEY, null));
	}

	/** The theme that is on: the last one chosen in the menus, or else {@link #current()}. */
	static Theme shown() {
		Theme last = chosen;
		return last != null ? last : current();
	}

	/**
	 * Picks the theme from raw settings, without reading them: a valid property value wins,
	 * then a valid saved value, then {@link #SYSTEM}. Invalid values are ignored rather than
	 * rejected, so a typo in {@code -Dunbbayes.theme} never stops the application starting.
	 *
	 * @param propertyValue value of the {@link #PROPERTY} system property, may be null
	 * @param savedValue    value saved by {@link #apply()}, may be null
	 * @return the theme to use, never null
	 */
	static Theme resolve(String propertyValue, String savedValue) {
		Theme fromProperty = parse(propertyValue);
		if (fromProperty != null) {
			return fromProperty;
		}
		Theme saved = parse(savedValue);
		return saved != null ? saved : SYSTEM;
	}

	/** Parses {@code light}, {@code dark} or {@code system}, ignoring case; returns null otherwise. */
	public static Theme parse(String value) {
		if (value == null) {
			return null;
		}
		for (Theme theme : values()) {
			if (theme.name().equalsIgnoreCase(value.trim())) {
				return theme;
			}
		}
		return null;
	}

	/** True if this theme renders dark; for {@link #SYSTEM}, asks the operating system. */
	public boolean isDark() {
		// only SYSTEM needs to ask the OS, which starts a process, so ask lazily
		return this == DARK || (this == SYSTEM && osPrefersDark());
	}

	/**
	 * Same as {@link #isDark()}, with the operating system's answer passed in (for tests).
	 *
	 * @param osDark whether the operating system is in dark mode
	 */
	boolean isDark(boolean osDark) {
		return this == DARK || (this == SYSTEM && osDark);
	}

	/**
	 * Installs the current theme. Call once, before any Swing component is created:
	 * the macOS properties set here are read only when AWT starts.
	 */
	public static void installAtStartup() {
		boolean dark = current().isDark();
		if (isMac()) {
			// setIfAbsent: a -D option on the command line wins (e.g. screenshots of the
			// in-window menu bar use -Dapple.laf.useScreenMenuBar=false)
			setIfAbsent("apple.laf.useScreenMenuBar", "true");
			setIfAbsent("apple.awt.application.name", "UnBBayes");
			System.setProperty("apple.awt.application.appearance",
					dark ? "NSAppearanceNameDarkAqua" : "NSAppearanceNameAqua");
		}
		setup(dark);
	}

	/**
	 * Switches every open window to this theme and remembers the choice.
	 * On macOS the window title bars keep the appearance chosen at startup until restart.
	 */
	public void apply() {
		prefs().put(PREF_KEY, name());
		chosen = this;
		setup(isDark());
		FlatLaf.updateUI();
	}

	/** Sets a system property unless it is already set. */
	static void setIfAbsent(String key, String value) {
		if (System.getProperty(key) == null) {
			System.setProperty(key, value);
		}
	}

	/**
	 * Installs FlatLaf in the light or dark variant for this platform, with
	 * {@link #uiOverrides(boolean, WindowStyle)} applied. Package-private for tests.
	 */
	static void setup(boolean dark) {
		// global extra defaults survive later FlatLaf.updateUI() calls and theme switches
		FlatLaf.setGlobalExtraDefaults(uiOverrides(dark, WindowStyle.current()));
		if (isMac()) {
			if (dark) {
				FlatMacDarkLaf.setup();
			} else {
				FlatMacLightLaf.setup();
			}
		} else if (dark) {
			FlatDarkLaf.setup();
		} else {
			FlatLightLaf.setup();
		}
	}

	/**
	 * UnBBayes's changes to FlatLaf's defaults, as FlatLaf property values.
	 * <p>
	 * Dark: FlatLaf draws internal-frame title bars 10% darker than the window background,
	 * which on the macOS dark theme is almost pure black and stood out more than anything
	 * else on screen (visual review). UnBBayes's network windows are internal frames, so
	 * their title bars are drawn slightly <em>lighter</em> than the background instead.
	 * <p>
	 * Links are small text and need a contrast of 4.5:1. FlatLaf's go down to 3.2:1, so they get the palette's blue. In the
	 * dark theme it is a little lighter, because the fields of Windows and Linux are lighter there than those of macOS.
	 * <p>
	 * With the {@link WindowStyle#NEW new window}, see {@link #newWindowColors(CanvasPalette)}.
	 *
	 * @param dark  whether the dark variant is being installed
	 * @param style the window that the program shows
	 * @return key → FlatLaf property value; never empty
	 */
	static java.util.Map<String, String> uiOverrides(boolean dark, WindowStyle style) {
		java.util.Map<String, String> overrides = new java.util.HashMap<String, String>();
		overrides.put("Component.linkColor", dark ? "lighten(" + hex(CanvasPalette.DARK.accent()) + ",10%)" : hex(CanvasPalette.LIGHT.accent()));
		if (dark) {
			overrides.put("InternalFrame.activeTitleBackground", "lighten(@background,6%)");
			overrides.put("InternalFrame.inactiveTitleBackground", "lighten(@background,3%)");
		}
		if (style == WindowStyle.NEW) {
			overrides.putAll(newWindowColors(dark ? CanvasPalette.DARK : CanvasPalette.LIGHT));
		}
		return overrides;
	}

	/**
	 * The theme colours of Core 5.0's window (#2980; docs/design/core-5.md, D4). FlatLaf's own differ between
	 * macOS and the other systems, and its outlines and some of its links are too faint. So every system gets
	 * the palette's backgrounds, outlines of at least 3:1 and links and placeholders of at least 4.5:1.
	 *
	 * @param p the palette of the variant being installed
	 * @return key → FlatLaf property value
	 */
	private static java.util.Map<String, String> newWindowColors(CanvasPalette p) {
		java.util.Map<String, String> colors = new java.util.HashMap<String, String>();
		colors.put("@background", hex(p.nodeFill()));
		// fields, lists, tables, trees and check boxes
		String field = hex(p.isDarkPalette() ? p.canvas() : p.nodeFill());
		for (String key : new String[] {"@componentBackground", "CheckBox.icon.background",
				"CheckBox.icon[filled].background"}) {
			colors.put(key, field);
		}
		for (String key : new String[] {"Component.borderColor", "CheckBox.icon.borderColor",
				"CheckBox.icon[filled].borderColor"}) { // radio buttons use the check box's
			colors.put(key, hex(p.controlOutline()));
		}
		// macOS's dark theme draws no outline; FlatLaf uses the ticked width for every disabled box, ticked or not
		for (String width : new String[] {"borderWidth", "selectedBorderWidth", "disabledSelectedBorderWidth"}) {
			colors.put("CheckBox.icon[filled]." + width, "1");
		}
		for (String key : new String[] {"Component.focusedBorderColor", "CheckBox.icon.focusedBorderColor",
				"CheckBox.icon.hoverBorderColor", "Component.linkColor",
				// a ticked box: a blue mark, or a blue box where the theme fills it ("filled": macOS)
				"CheckBox.icon.selectedBorderColor", "CheckBox.icon.checkmarkColor",
				"CheckBox.icon[filled].selectedBorderColor", "CheckBox.icon[filled].selectedBackground"}) {
			colors.put(key, hex(p.accent()));
		}
		colors.put("CheckBox.icon[filled].checkmarkColor", field);
		// FlatLaf derives the disabled mark from the mark above, which made it black on black in macOS's dark theme
		for (String icon : new String[] {"CheckBox.icon", "CheckBox.icon[filled]"}) {
			colors.put(icon + ".disabledBackground", hex(p.nodeFill()));
			colors.put(icon + ".disabledBorderColor", "mix(" + hex(p.controlOutline()) + "," + hex(p.nodeFill()) + ",60%)");
			colors.put(icon + ".disabledCheckmarkColor", hex(p.controlOutline()));
		}
		for (String key : new String[] {"TextField", "FormattedTextField", "PasswordField", "ComboBox"}) {
			colors.put(key + ".placeholderForeground", hex(p.mutedText()));
		}
		if (p.isDarkPalette()) {
			colors.put("Button.background", hex(p.nodeBorder()));
			colors.put("ComboBox.background", hex(p.nodeBorder()));
			colors.put("ToggleButton.selectedBackground", "lighten(" + hex(p.nodeBorder()) + ",10%)");
		}
		// an open menu is a card with an outline; the bar of the menus keeps its grey
		for (String key : new String[] {"PopupMenu", "Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
			colors.put(key + ".background", hex(p.nodeFill()));
		}
		colors.put("PopupMenu.borderColor", hex(p.outline()));
		colors.put("[mac]PopupMenu.roundedBorderWidth", "1"); // the light theme has none there
		colors.put("ComboBox.editableBackground", field); // typed into, so it looks like a field
		colors.putAll(whiteOnBlue());
		return colors;
	}

	/**
	 * What is selected, and a window's default button: white on the light palette's blue (5.2:1), in both
	 * variants. FlatLaf's own pairs go down to 2.9:1. The accent colour alone doesn't change them all.
	 */
	private static java.util.Map<String, String> whiteOnBlue() {
		java.util.Map<String, String> colors = new java.util.HashMap<String, String>();
		String blue = hex(CanvasPalette.LIGHT.accent());
		String white = hex(java.awt.Color.WHITE);
		colors.put("@accentColor", blue); // e.g. behind the arrows of macOS's combo boxes
		for (String key : new String[] {"List", "Table", "Tree", "ComboBox", "Menu", "MenuItem", "CheckBoxMenuItem",
				"RadioButtonMenuItem", "TextField", "FormattedTextField", "PasswordField", "TextArea", "TextPane",
				"EditorPane"}) {
			colors.put(key + ".selectionBackground", blue);
			colors.put(key + ".selectionForeground", white);
		}
		for (String key : new String[] {"Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
			colors.put(key + ".acceleratorSelectionForeground", white);
		}
		for (String key : new String[] {"background", "focusedBackground", "borderColor"}) {
			colors.put("Button.default." + key, blue);
		}
		colors.put("Button.default.foreground", white);
		colors.put("Button.default.hoverBackground", "darken(" + blue + ",4%)");
		colors.put("Button.default.pressedBackground", "darken(" + blue + ",8%)");
		return colors;
	}

	/** An opaque colour as a FlatLaf property value, e.g. {@code #1e2129}. */
	private static String hex(java.awt.Color c) {
		return String.format("#%06x", c.getRGB() & 0xFFFFFF);
	}

	private static Preferences prefs() {
		return Preferences.userNodeForPackage(Theme.class);
	}

	private static boolean isMac() {
		return System.getProperty("os.name", "").toLowerCase().startsWith("mac");
	}

	private static boolean isWindows() {
		return System.getProperty("os.name", "").toLowerCase().startsWith("windows");
	}

	/** Best effort: false whenever the answer is unknown. */
	static boolean osPrefersDark() {
		if (isMac()) {
			// Prints "Dark" in dark mode; fails (no such key) in light mode.
			String out = run("defaults", "read", "-g", "AppleInterfaceStyle");
			return out != null && out.trim().equalsIgnoreCase("dark");
		}
		if (isWindows()) {
			String out = run("reg", "query",
					"HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
					"/v", "AppsUseLightTheme");
			return out != null && out.contains("0x0");
		}
		return false;
	}

	/** Runs a short command and returns its output, or null if it fails or takes over 2 seconds. */
	private static String run(String... command) {
		try {
			Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
			StringBuilder out = new StringBuilder();
			BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
			try {
				String line;
				while ((line = reader.readLine()) != null) {
					out.append(line).append('\n');
				}
			} finally {
				reader.close();
			}
			if (!process.waitFor(2, TimeUnit.SECONDS)) {
				process.destroy();
				return null;
			}
			return process.exitValue() == 0 ? out.toString() : null;
		} catch (Exception e) {
			return null;
		}
	}
}
