package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JRadioButton;
import javax.swing.JToggleButton;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

import unbbayes.draw.CanvasPalette;

/**
 * The start-up setting of Core 5.0's window and the theme colours it turns on (#2980). The colours are checked in
 * the themes of every system, whichever system runs the test. Installing a look and feel needs no display.
 */
public class WindowStyleTest {

	private String savedProperty;
	private LookAndFeel savedLaf;
	private Map<String, String> savedDefaults;

	@Before
	public void save() {
		savedProperty = System.getProperty(WindowStyle.PROPERTY);
		savedLaf = UIManager.getLookAndFeel();
		savedDefaults = FlatLaf.getGlobalExtraDefaults();
	}

	@After
	public void restore() throws Exception {
		if (savedProperty == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, savedProperty);
		}
		FlatLaf.setGlobalExtraDefaults(savedDefaults);
		UIManager.setLookAndFeel(savedLaf);
	}

	/** Without the setting the new window opens (#2995); the build's tests ask for the classic one in {@code .mvn/maven.config}. */
	@Test
	public void theNewWindowOpensUnlessTheClassicOneIsAskedFor() {
		assertEquals(WindowStyle.NEW, WindowStyle.resolve(null));
		assertEquals(WindowStyle.NEW, WindowStyle.resolve(""));
		assertEquals(WindowStyle.NEW, WindowStyle.resolve("nwe")); // a typo
		assertEquals(WindowStyle.NEW, WindowStyle.resolve("new"));
		assertEquals(WindowStyle.CLASSIC, WindowStyle.resolve("classic"));
		assertEquals(WindowStyle.CLASSIC, WindowStyle.resolve(" Classic "));
		System.clearProperty(WindowStyle.PROPERTY);
		assertEquals(WindowStyle.NEW, WindowStyle.current());
	}

	@Test
	public void setupFollowsTheProperty() {
		for (boolean dark : new boolean[] {false, true}) {
			CanvasPalette p = dark ? CanvasPalette.DARK : CanvasPalette.LIGHT;
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
			Theme.setup(dark);
			Map<String, Color> classic = colors();
			System.setProperty(WindowStyle.PROPERTY, "new");
			Theme.setup(dark);
			assertEquals(p.nodeFill(), opaque("Panel.background"));
			assertEquals(p.outline(), opaque("Component.borderColor"));
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
			Theme.setup(dark);
			assertEquals(classic, colors());
		}
	}

	/** With the setting off, only the links and the dark theme's window title bars differ from FlatLaf's colours. */
	@Test
	public void classicKeepsTheThemesColours() throws Exception {
		for (FlatLaf laf : themes()) {
			install(laf, null);
			Map<String, Color> plain = colors();
			install(laf, WindowStyle.CLASSIC);
			Set<String> changed = new TreeSet<String>();
			for (Map.Entry<String, Color> color : colors().entrySet()) {
				if (!color.getValue().equals(plain.get(color.getKey()))) {
					changed.add(color.getKey());
				}
			}
			assertEquals(laf.getName(), new TreeSet<String>(laf.isDark() ? Arrays.asList("Component.linkColor",
					"InternalFrame.activeTitleBackground", "InternalFrame.inactiveTitleBackground",
					"InternalFrame.buttonHoverBackground", "InternalFrame.buttonPressedBackground")
					: Arrays.asList("Component.linkColor")), changed);
		}
	}

	/** The backgrounds are the palette's on every system, so the page's contrasts hold on all of them. */
	@Test
	public void newWindowHasThePalettesBackgrounds() throws Exception {
		for (FlatLaf laf : themes()) {
			install(laf, WindowStyle.NEW);
			CanvasPalette p = CanvasPalette.current();
			assertEquals(laf.getName(), laf.isDark(), p.isDarkPalette());
			assertEquals(laf.getName(), p.nodeFill(), opaque("Panel.background"));
			for (String key : new String[] {"TextField", "List", "Table", "Tree", "CheckBox.icon",
					"CheckBox.icon[filled]"}) {
				assertEquals(laf.getName() + " " + key, p.isDarkPalette() ? p.canvas() : p.nodeFill(),
						opaque(key + ".background"));
			}
		}
	}

	/** Outlines have at least 3:1, and links, text and placeholders at least 4.5:1, wherever they are drawn. */
	@Test
	public void newWindowHasEnoughContrast() throws Exception {
		for (FlatLaf laf : themes()) {
			install(laf, WindowStyle.NEW);
			CanvasPalette p = CanvasPalette.current();
			Color[] backgrounds = {opaque("Panel.background"), opaque("TextField.background"), p.canvas()};
			for (String key : new String[] {"Component.borderColor", "Component.focusedBorderColor",
					"CheckBox.icon.borderColor", "CheckBox.icon.focusedBorderColor", "CheckBox.icon.hoverBorderColor",
					"CheckBox.icon.selectedBorderColor", "CheckBox.icon.checkmarkColor",
					"CheckBox.icon[filled].borderColor", "CheckBox.icon[filled].selectedBackground"}) {
				assertContrast(laf, key, 3, backgrounds);
			}
			assertContrast(laf, "CheckBox.icon[filled].checkmarkColor", 3,
					opaque("CheckBox.icon[filled].selectedBackground"));
			for (String key : new String[] {"Component.linkColor", "Label.foreground", "TextField.foreground",
					"TextField.placeholderForeground"}) {
				assertContrast(laf, key, 4.5, backgrounds);
			}
			// macOS draws a closed combo box like a button, in a shade of its own
			for (String key : new String[] {"ComboBox", "Button"}) {
				assertContrast(laf, key + ".foreground", 4.5, opaque(key + ".background"));
			}
		}
	}

	/** What is selected, and the default button, in every state: at least 4.5:1, and the same blue everywhere. */
	@Test
	public void newWindowHasReadableTextOnBlue() throws Exception {
		Color blue = CanvasPalette.LIGHT.accent();
		for (FlatLaf laf : themes()) {
			install(laf, WindowStyle.NEW);
			for (String key : new String[] {"List", "Table", "Tree", "ComboBox", "Menu", "MenuItem",
					"CheckBoxMenuItem", "RadioButtonMenuItem", "TextField", "FormattedTextField", "PasswordField",
					"TextArea", "TextPane", "EditorPane"}) {
				assertEquals(laf.getName() + " " + key, blue, opaque(key + ".selectionBackground"));
				assertContrast(laf, key + ".selectionForeground", 4.5, blue);
			}
			for (String key : new String[] {"Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
				assertContrast(laf, key + ".acceleratorSelectionForeground", 4.5, blue);
			}
			for (String state : new String[] {"background", "focusedBackground", "hoverBackground",
					"pressedBackground"}) {
				assertContrast(laf, "Button.default.foreground", 4.5, opaque("Button.default." + state));
			}
			assertContrast(laf, "ComboBox.buttonArrowColor", 3, opaque("ComboBox.buttonBackground"));
			for (String key : new String[] {"Button.background", "Button.hoverBackground",
					"Button.pressedBackground"}) {
				assertContrast(laf, "Button.foreground", 4.5, opaque(key));
			}
			assertContrast(laf, "ToggleButton.foreground", 4.5, opaque("ToggleButton.selectedBackground"));
			if (laf.isDark()) {
				assertEquals(laf.getName(), CanvasPalette.DARK.nodeBorder(), opaque("Button.background"));
				assertEquals(laf.getName(), CanvasPalette.DARK.nodeBorder(), opaque("ComboBox.background"));
			}
		}
		install(new FlatMacDarkLaf(), WindowStyle.NEW);
		assertEquals(blue, opaque("ComboBox.buttonBackground"));
	}

	/**
	 * A disabled check box or radio button still shows whether it is ticked: the mark has 3:1 on its box. An empty
	 * one is fainter than an enabled one, but can be seen.
	 */
	@Test
	public void disabledBoxesShowTheirState() throws Exception {
		for (FlatLaf laf : themes()) {
			install(laf, WindowStyle.NEW);
			Color panel = opaque("Panel.background");
			for (JToggleButton box : new JToggleButton[] {new JCheckBox(), new JRadioButton()}) {
				String name = laf.getName() + " " + box.getClass().getSimpleName();
				box.setEnabled(false);
				BufferedImage empty = paintIcon(box, panel);
				box.setSelected(true);
				BufferedImage ticked = paintIcon(box, panel);
				assertTrue(name + ", outline " + strongest(empty, null, panel), strongest(empty, null, panel) >= 1.8);
				assertTrue(name + ", mark " + strongest(ticked, empty, panel), strongest(ticked, empty, panel) >= 3);
			}
		}
	}

	private static BufferedImage paintIcon(JToggleButton box, Color background) {
		Icon icon = UIManager.getIcon(box instanceof JRadioButton ? "RadioButton.icon" : "CheckBox.icon");
		BufferedImage image = new BufferedImage(icon.getIconWidth() * 4, icon.getIconHeight() * 4,
				BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(4, 4);
		g.setColor(background);
		g.fillRect(0, 0, icon.getIconWidth(), icon.getIconHeight());
		icon.paintIcon(box, g, 0, 0);
		g.dispose();
		return image;
	}

	/** The highest contrast with a background among the pixels that differ from {@code other}, or among all. */
	private static double strongest(BufferedImage image, BufferedImage other, Color background) {
		double strongest = 1;
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				if (other == null || image.getRGB(x, y) != other.getRGB(x, y)) {
					strongest = Math.max(strongest,
							CanvasPalette.contrast(new Color(image.getRGB(x, y)), background));
				}
			}
		}
		return strongest;
	}

	private static FlatLaf[] themes() {
		return new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf(), new FlatMacLightLaf(), new FlatMacDarkLaf()};
	}

	/** An open menu is a card with an outline, on every theme (#2983). */
	@Test
	public void openMenusAreCardsWithAnOutline() throws Exception {
		for (FlatLaf laf : themes()) {
			CanvasPalette palette = laf.isDark() ? CanvasPalette.DARK : CanvasPalette.LIGHT;
			install(laf, WindowStyle.NEW);
			for (String key : new String[] {"PopupMenu", "Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
				assertEquals(laf.getName() + " " + key, palette.nodeFill(), opaque(key + ".background"));
			}
			assertEquals(laf.getName(), palette.outline(), opaque("PopupMenu.borderColor"));
			if (com.formdev.flatlaf.util.SystemInfo.isMacOS) {
				assertEquals(laf.getName(), 1f, ((Number) UIManager.get("PopupMenu.roundedBorderWidth")).floatValue(), 0);
			}
		}
	}

	/** Installs a theme with UnBBayes's changes for a window, or without any if {@code style} is null. */
	private static void install(FlatLaf laf, WindowStyle style) throws Exception {
		FlatLaf.setGlobalExtraDefaults(style == null ? null : Theme.uiOverrides(laf.isDark(), style));
		UIManager.setLookAndFeel(laf.getClass().getConstructor().newInstance());
	}

	private static Map<String, Color> colors() {
		Map<String, Color> colors = new HashMap<String, Color>();
		for (Object key : UIManager.getLookAndFeelDefaults().keySet().toArray()) {
			Color color = UIManager.getColor(key);
			if (color != null) {
				colors.put(key.toString(), new Color(color.getRGB(), true));
			}
		}
		assertTrue("only " + colors.size() + " colours", colors.size() > 100);
		return colors;
	}

	private static Color opaque(String key) {
		Color c = UIManager.getColor(key);
		assertEquals(key + " is opaque", 255, c.getAlpha());
		return new Color(c.getRGB());
	}

	private static void assertContrast(FlatLaf laf, String key, double least, Color... backgrounds) {
		for (Color background : backgrounds) {
			double contrast = CanvasPalette.contrast(over(UIManager.getColor(key), background), background);
			assertTrue(laf.getName() + ": " + key + " on " + background + " has " + contrast, contrast >= least);
		}
	}

	/** What a colour looks like on a background: macOS's theme has translucent ones, and contrast() ignores alpha. */
	private static Color over(Color c, Color background) {
		double a = c.getAlpha() / 255.0;
		return new Color((int) Math.round(a * c.getRed() + (1 - a) * background.getRed()),
				(int) Math.round(a * c.getGreen() + (1 - a) * background.getGreen()),
				(int) Math.round(a * c.getBlue() + (1 - a) * background.getBlue()));
	}
}
