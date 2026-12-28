package unbbayes.gui.table.extension;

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
 * The noisy-MIN/MAX/XOR, noisy average and noisy OR+/OR- tabs of the probability panel (#1808): every icon this plug-in's {@code plugin.xml} names is an SVG that
 * follows the theme, and the descriptor asks for a core that can draw it. Runs headless:
 * icons are painted into an image, never shown.
 */
public class NoisyMaxSvgIconsTest {

	/** This plug-in's folder, relative to the module (the test's working folder). */
	static final String PLUGIN_DIR = "plugins/unbbayes.prs.bn.inference.extension.NoisyMax";

	@Test
	public void iconsAreSvgFilesThatPaint() throws Exception {
		// the commented-out Noisy-Max extension (icon_MIN_MAX_XOR.gif, never shipped) is not loaded
		String xml = read(new File(PLUGIN_DIR, "plugin.xml")).replaceAll("(?s)<!--.*?-->", "");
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
		assertEquals(Arrays.asList("simple-ici.svg", "noisy-average.svg", "noisy-or-plus-minus.svg"), names);
	}

	/** CoreCPFPluginManager draws .svg panel icons from before 4.38.64; the plug-in already needs core 4.48.85 (#1250), so no new floor. */
	@Test
	public void requiresACoreThatDrawsSvgIcons() throws Exception {
		assertTrue(read(new File(PLUGIN_DIR, "plugin.xml")).contains("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"5.0.0\" match=\"compatible\"/>"));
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
