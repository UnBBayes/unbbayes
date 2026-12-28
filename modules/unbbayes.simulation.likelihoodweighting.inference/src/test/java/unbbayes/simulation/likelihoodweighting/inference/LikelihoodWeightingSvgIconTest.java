package unbbayes.simulation.likelihoodweighting.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * The Likelihood Weighting Sampling menu item's icon is an SVG that follows the theme (#1807), and the
 * descriptor asks for a core that can draw it. Runs headless: the icon is painted into an
 * image, never shown.
 */
public class LikelihoodWeightingSvgIconTest {

	/** This plug-in's folder, relative to the module (the test's working folder). */
	static final String PLUGIN_DIR = "plugins/unbbayes.simulation.likelihoodweighting.inference";

	@Test
	public void menuIconIsAnSvgThatPaints() throws Exception {
		String xml = read(new File(PLUGIN_DIR, "plugin.xml"));
		Matcher m = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]+)\"").matcher(xml);
		assertTrue("plugin.xml names an icon", m.find());
		assertEquals("likelihood-weighting.svg", m.group(1));

		File file = new File(PLUGIN_DIR, "icons/" + m.group(1));
		assertTrue(file + " is missing", file.isFile());
		assertTrue("drawn in currentColor, so it follows the theme",
				read(file).contains("stroke=\"currentColor\""));
		FlatSVGIcon icon = new FlatSVGIcon(file.toURI().toURL()).derive(24, 24);
		assertTrue(file + " did not parse", icon.hasFound());

		// paint it and count the pixels it touched
		BufferedImage image = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			icon.paintIcon(null, g, 0, 0);
		} finally {
			g.dispose();
		}
		int painted = 0;
		for (int y = 0; y < 24; y++) {
			for (int x = 0; x < 24; x++) {
				if ((image.getRGB(x, y) >>> 24) != 0) {
					painted++;
				}
			}
		}
		assertTrue(file + " painted nothing", painted > 20);
	}

	/**
	 * Core 4.38.64 is the first whose UnBBayesFrame draws an .svg Module icon; an older core
	 * would show the menu item with no icon. plugin.xml asks for 4.52.0, for the "not this state" findings (#4153).
	 */
	@Test
	public void requiresACoreThatDrawsSvgIcons() throws Exception {
		String xml = read(new File(PLUGIN_DIR, "plugin.xml"));
		assertTrue(xml.contains("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"4.52.0\" match=\"greater-or-equal\"/>"));
	}

	private static String read(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}
}
