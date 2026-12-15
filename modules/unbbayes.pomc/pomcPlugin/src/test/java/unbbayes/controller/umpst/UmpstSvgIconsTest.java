package unbbayes.controller.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ImageIcon;

import org.junit.Test;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * Every UMP-ST icon is an SVG that follows the theme (#1809): each getter of the plug-in's
 * {@link IconController} returns an SVG at the size of the bitmap it replaces, the module icon
 * in {@code plugin.xml} is an SVG, and the descriptor asks for a core that has the SVG calls.
 * Runs headless: icons are painted into an image, never shown.
 */
public class UmpstSvgIconsTest {

	/** This plug-in's folder, relative to the module (the test's working folder). */
	static final String PLUGIN_DIR = "plugins/unbbayes.umpst";

	@Test
	public void everyGetterReturnsAnSvgThatPaints() throws Exception {
		IconController icons = new IconController();
		List<String> checked = new ArrayList<>();
		for (Method m : IconController.class.getDeclaredMethods()) {
			if (!m.getName().startsWith("get") || m.getParameterCount() != 0
					|| m.getReturnType() != ImageIcon.class
					|| java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
				continue;
			}
			ImageIcon icon = (ImageIcon) m.invoke(icons);
			assertTrue(m.getName() + " should be an SVG, was " + icon, icon instanceof FlatSVGIcon);
			assertTrue(m.getName() + " did not load", ((FlatSVGIcon) icon).hasFound());
			assertTrue(m.getName() + " painted nothing", paintedPixels(icon) > 0);
			assertEquals(m.getName() + " is square", icon.getIconWidth(), icon.getIconHeight());
			checked.add(m.getName());
		}
		assertEquals("all 26 getters checked: " + checked, 26, checked.size());
	}

	@Test
	public void gettersKeepTheSizeOfTheBitmapTheyReplace() {
		IconController icons = new IconController();
		assertEquals(10, icons.getRequirementsIcon().getIconWidth());
		assertEquals(22, icons.getAddIcon().getIconWidth());
		assertEquals(16, icons.getAddIconP().getIconWidth());
		assertEquals(32, icons.getCicleGoalIcon().getIconWidth());
		assertEquals(16, icons.getCicleGoalPIcon().getIconWidth());
		assertEquals(16, icons.getUmpstIcon().getIconWidth());
	}

	@Test
	public void gettersCacheTheirIcon() {
		IconController icons = new IconController();
		assertTrue(icons.getCicleRuleIcon() == icons.getCicleRuleIcon());
	}

	@Test
	public void resizeLeavesBitmapsAndNullAlone() {
		ImageIcon bitmap = new ImageIcon(new BufferedImage(5, 5, BufferedImage.TYPE_INT_ARGB));
		assertTrue(IconController.resize(bitmap, 32) == bitmap);
		assertEquals(null, IconController.resize(null, 32));
	}

	@Test
	public void pluginXmlIconIsAnSvgAndTheCoreFloorIsSet() throws Exception {
		String xml = new String(Files.readAllBytes(new File(PLUGIN_DIR, "plugin.xml").toPath()),
				StandardCharsets.UTF_8);
		assertTrue(xml.contains("<parameter id=\"icon\" value=\"svg/umpst.svg\" />"));
		// the icons/ library of the released zip is src/main/resources/icons (dist.xml), and the
		// dev folder plugins/unbbayes.umpst/icons mirrors it: the icon must be in both
		for (File svg : new File[] { new File("src/main/resources/icons/svg/umpst.svg"),
				new File(PLUGIN_DIR, "icons/svg/umpst.svg") }) {
			assertTrue(svg + " is missing", svg.isFile());
		}
		File svg = new File("src/main/resources/icons/svg/umpst.svg");
		assertTrue("drawn in currentColor", new String(Files.readAllBytes(svg.toPath()),
				StandardCharsets.UTF_8).contains("stroke=\"currentColor\""));
		// SvgIcons.fromUrl, SvgIcons.lucide and svgOrBitmap first shipped together in core 4.38.64
		assertTrue(xml.contains("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"4.38.64\" match=\"greater-or-equal\"/>"));
	}

	/**
	 * Paints an icon into a transparent image and counts the pixels it touched.
	 *
	 * @param icon the icon
	 * @return the number of pixels with any opacity
	 */
	private static int paintedPixels(ImageIcon icon) {
		BufferedImage image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
				BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			icon.paintIcon(null, g, 0, 0);
		} finally {
			g.dispose();
		}
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if ((image.getRGB(x, y) >>> 24) != 0) {
					count++;
				}
			}
		}
		return count;
	}
}
