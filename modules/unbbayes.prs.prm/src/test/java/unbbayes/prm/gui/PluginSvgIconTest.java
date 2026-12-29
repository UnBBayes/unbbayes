package unbbayes.prm.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.ImageIcon;
import javax.swing.JLabel;

import org.junit.Test;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import unbbayes.gui.SvgIcons;

/**
 * The PRM plug-in's icon in {@code plugin.xml} is an SVG that follows the light and dark
 * themes (#1810): the file is in the folder the plug-in's zip ships as {@code icons/}, it is
 * drawn in {@code currentColor}, the core loads and paints it, and the descriptor asks for a
 * core that draws {@code .svg} plug-in icons (4.38.64 or later).
 */
public class PluginSvgIconTest {

	/** The plug-in's own descriptor and its icons folder (dist.xml ships it as icons/). */
	private static final File PLUGIN_DIR = new File("plugins/unbbayes.prs.prm");

	/** What {@code plugin.xml} names, in order. */
	private static final String[] ICONS = { "prm.svg" };

	/**
	 * @return the descriptor without its comments, so a commented-out extension doesn't count
	 */
	private static String descriptor() throws Exception {
		String xml = new String(Files.readAllBytes(new File(PLUGIN_DIR, "plugin.xml").toPath()),
				StandardCharsets.UTF_8);
		return xml.replaceAll("(?s)<!--.*?-->", "");
	}

	/** The descriptor's icon parameters are exactly the SVGs this test knows about. */
	@Test
	public void descriptorNamesTheSvgs() throws Exception {
		List<String> named = new ArrayList<>();
		Matcher m = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]*)\"")
				.matcher(descriptor());
		while (m.find()) {
			named.add(m.group(1));
		}
		assertEquals(Arrays.asList(ICONS), named);
	}

	/** Each icon is in the shipped folder, in currentColor, and the core paints it. */
	@Test
	public void iconsLoadAndPaint() throws Exception {
		for (String name : ICONS) {
			File svg = new File(PLUGIN_DIR, "icons/" + name);
			assertTrue(svg + " is missing", svg.isFile());
			String text = new String(Files.readAllBytes(svg.toPath()), StandardCharsets.UTF_8);
			assertTrue(name + " must be drawn in currentColor to follow the theme", text.contains("stroke=\"currentColor\""));

			ImageIcon icon = SvgIcons.fromUrl(svg.toURI().toURL());
			assertTrue(name + " must load as an SVG", icon instanceof FlatSVGIcon);
			assertTrue(name + " must load", ((FlatSVGIcon) icon).hasFound());
			assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconWidth());
			assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconHeight());

			// paint it, and count the pixels it drew: a broken SVG paints nothing
			BufferedImage image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
					BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = image.createGraphics();
			icon.paintIcon(new JLabel(), g, 0, 0);
			g.dispose();
			int drawn = 0;
			for (int x = 0; x < image.getWidth(); x++) {
				for (int y = 0; y < image.getHeight(); y++) {
					if ((image.getRGB(x, y) >>> 24) != 0) {
						drawn++;
					}
				}
			}
			assertTrue(name + " painted nothing", drawn > 10);
		}
	}

	/**
	 * The core floor: 4.38.64 is the first core that draws a plug-in's .svg icon, and 4.51.1 the first with
	 * JunctionTreeAlgorithm.checkEvidence, which the compiler calls (#535).
	 */
	@Test
	public void importsACoreThatDrawsSvgIcons() throws Exception {
		assertTrue("plugin.xml must import core 4.51.1 or later", descriptor().contains("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"4.51.1\" match=\"greater-or-equal\"/>"));
	}
}
