package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * Tests for {@link SvgIcons}. Icons are painted into off-screen images, so the tests run
 * headless as well as on a display.
 */
public class SvgIconsTest {

	/** Test fixture: a 24x24 square stroked with currentColor (see src/test/resources). */
	static final String SQUARE = "svgicons-test/square.svg";

	/** A 24x24 square stroked with currentColor, the same drawing as {@link #SQUARE}. */
	private static final String SQUARE_SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" "
			+ "width=\"24\" height=\"24\" viewBox=\"0 0 24 24\" fill=\"none\" "
			+ "stroke=\"currentColor\" stroke-width=\"2\"><rect x=\"3\" y=\"3\" "
			+ "width=\"18\" height=\"18\"/></svg>";

	/** Where a fake plug-in's resources folder is written. */
	@Rule
	public TemporaryFolder pluginFolder = new TemporaryFolder();

	private LookAndFeel previousLaf;

	@Before
	public void rememberLookAndFeel() {
		previousLaf = UIManager.getLookAndFeel();
	}

	@After
	public void restoreLookAndFeel() throws Exception {
		if (previousLaf != null) {
			UIManager.setLookAndFeel(previousLaf);
		}
	}

	@Test
	public void missingResourceGivesNullSoCallersCanFallBack() {
		assertNull(SvgIcons.load("svgicons-test/no-such-icon.svg", 16));
		assertNull(SvgIcons.lucide("no-such-icon"));
		assertNull(SvgIcons.unbbayes("no-such-icon"));
	}

	@Test
	public void loadsAtRequestedSize() {
		ImageIcon icon = SvgIcons.load(SQUARE, SvgIcons.TOOLBAR_SIZE);
		assertNotNull(icon);
		assertTrue(icon instanceof FlatSVGIcon);
		assertEquals(16, icon.getIconWidth());
		assertEquals(16, icon.getIconHeight());
		assertTrue(((FlatSVGIcon) icon).hasFound());
	}

	@Test
	public void paintsSomethingAt16px() throws Exception {
		UIManager.setLookAndFeel(new FlatLightLaf());
		BufferedImage image = paint(SvgIcons.load(SQUARE, 16));
		assertTrue("icon painted no visible pixels", countOpaque(image) > 0);
	}

	/**
	 * The whole point of currentColor: one SVG must come out dark on the light theme and
	 * light on the dark theme, without a colour filter.
	 */
	@Test
	public void currentColorFollowsTheTheme() throws Exception {
		UIManager.setLookAndFeel(new FlatLightLaf());
		Color onLight = strokeColor(paint(SvgIcons.load(SQUARE, 16)));
		UIManager.setLookAndFeel(new FlatDarkLaf());
		Color onDark = strokeColor(paint(SvgIcons.load(SQUARE, 16)));

		assertTrue("light theme stroke should be dark, was " + onLight, luminance(onLight) < 0.4);
		assertTrue("dark theme stroke should be light, was " + onDark, luminance(onDark) > 0.6);
	}

	@Test
	public void disabledVariantDiffersFromEnabled() throws Exception {
		UIManager.setLookAndFeel(new FlatLightLaf());
		FlatSVGIcon icon = (FlatSVGIcon) SvgIcons.load(SQUARE, 16);
		Color enabled = strokeColor(paint(icon));
		Color disabled = strokeColor(paint(icon.getDisabledIcon()));
		assertTrue("disabled icon should be lighter grey on the light theme",
				luminance(disabled) > luminance(enabled));
	}

	/**
	 * A plug-in's SVG is on the plug-in's class loader only (issue #1804). The core's
	 * loader cannot see it, the plug-in's can, and the icon follows the theme like a core
	 * icon.
	 */
	@Test
	public void loadsAnSvgThatOnlyThePluginsClassLoaderSees() throws Exception {
		String path = "icons/svg/plugin-only-1804.svg";
		File svg = new File(pluginFolder.getRoot(), path);
		assertTrue(svg.getParentFile().mkdirs());
		Files.write(svg.toPath(), SQUARE_SVG.getBytes(StandardCharsets.UTF_8));
		// parent null: like a JPF plug-in loader, it sees its own folder and the JDK only
		try (URLClassLoader pluginLoader = new URLClassLoader(
				new URL[] { pluginFolder.getRoot().toURI().toURL() }, null)) {
			assertNull("the core loader must not see the plug-in's file",
					SvgIcons.load(path, SvgIcons.TOOLBAR_SIZE));

			ImageIcon icon = SvgIcons.load(path, SvgIcons.TOOLBAR_SIZE, pluginLoader);
			assertNotNull(icon);
			assertTrue(((FlatSVGIcon) icon).hasFound());
			assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconWidth());

			UIManager.setLookAndFeel(new FlatLightLaf());
			Color onLight = strokeColor(paint(icon));
			UIManager.setLookAndFeel(new FlatDarkLaf());
			Color onDark = strokeColor(paint(icon));
			assertTrue("light theme stroke should be dark, was " + onLight, luminance(onLight) < 0.4);
			assertTrue("dark theme stroke should be light, was " + onDark, luminance(onDark) > 0.6);
		}
	}

	@Test
	public void pluginLoaderMissingTheFileGivesNull() throws Exception {
		try (URLClassLoader pluginLoader = new URLClassLoader(
				new URL[] { pluginFolder.getRoot().toURI().toURL() }, null)) {
			assertNull(SvgIcons.load(SQUARE, 16, pluginLoader));
		}
	}

	@Test
	public void nullLoaderMeansTheCoresLoader() {
		assertNotNull(SvgIcons.load(SQUARE, 16, null));
	}

	@Test
	public void forPluginUsesTheOwnersLoaderAtToolbarSize() {
		ImageIcon icon = SvgIcons.forPlugin(SvgIconsTest.class, SQUARE);
		assertNotNull(icon);
		assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconWidth());
		assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconHeight());
		assertNull(SvgIcons.forPlugin(SvgIconsTest.class, "svgicons-test/no-such-icon.svg"));
		assertNotNull("a null owner falls back to the core's loader", SvgIcons.forPlugin(null, SQUARE));
	}

	/** Paints an icon at (0,0) on a transparent image, against a fresh themed label. */
	static BufferedImage paint(Icon icon) {
		BufferedImage image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
				BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			icon.paintIcon(new JLabel(), g, 0, 0);
		} finally {
			g.dispose();
		}
		return image;
	}

	/** Number of pixels with any opacity. */
	static int countOpaque(BufferedImage image) {
		int n = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if ((image.getRGB(x, y) >>> 24) != 0) {
					n++;
				}
			}
		}
		return n;
	}

	/** Colour of the most opaque pixel: the core of a stroke, free of anti-aliasing blend. */
	static Color strokeColor(BufferedImage image) {
		int best = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int argb = image.getRGB(x, y);
				if ((argb >>> 24) > (best >>> 24)) {
					best = argb;
				}
			}
		}
		return new Color(best, true);
	}

	/** Relative luminance in [0, 1], good enough to tell dark from light. */
	static double luminance(Color c) {
		return (0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue()) / 255.0;
	}
}
