package unbbayes.gui.msbn;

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

import org.junit.Test;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * The MSBN item of File &gt; New and the tool bar (#1808): every icon this plug-in's {@code plugin.xml} names is an SVG that
 * follows the theme, and the descriptor asks for a core that can draw it. Runs headless:
 * icons are painted into an image, never shown.
 */
public class MsbnSvgIconTest {

	/** This plug-in's folder, relative to the module (the test's working folder). */
	static final String PLUGIN_DIR = "plugins/unbbayes.prs.msbn";

	@Test
	public void iconsAreSvgFilesThatPaint() throws Exception {
		String xml = read(new File(PLUGIN_DIR, "plugin.xml"));
		Matcher m = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]+)\"").matcher(xml);
		List<String> names = new ArrayList<>();
		while (m.find()) {
			String name = m.group(1);
			names.add(name);
			File file = new File(PLUGIN_DIR, "icons/" + name);
			assertTrue(file + " is missing", file.isFile());
			assertTrue(name + ": drawn in currentColor, so it follows the theme",
					read(file).contains("stroke=\"currentColor\""));
			FlatSVGIcon icon = new FlatSVGIcon(file.toURI().toURL()).derive(24, 24);
			assertTrue(file + " did not parse", icon.hasFound());
			assertTrue(file + " painted nothing", paintedPixels(icon) > 20);
		}
		assertEquals(Arrays.asList("new-msbn.svg"), names);
	}

	/** Core 4.38.64 is the first whose UnBBayesFrame draws an .svg Module icon; an older core would show the menu item with no icon, so plugin.xml asks for it. */
	@Test
	public void requiresACoreThatDrawsSvgIcons() throws Exception {
		assertTrue(read(new File(PLUGIN_DIR, "plugin.xml")).contains("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"4.38.64\" match=\"greater-or-equal\"/>"));
	}

	/**
	 * Paints an icon into a transparent image and counts the pixels it touched.
	 *
	 * @param icon the icon
	 * @return the number of pixels with any opacity
	 */
	private static int paintedPixels(FlatSVGIcon icon) {
		BufferedImage image = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			icon.paintIcon(null, g, 0, 0);
		} finally {
			g.dispose();
		}
		int count = 0;
		for (int y = 0; y < 24; y++) {
			for (int x = 0; x < 24; x++) {
				if ((image.getRGB(x, y) >>> 24) != 0) {
					count++;
				}
			}
		}
		return count;
	}

	private static String read(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}
}
