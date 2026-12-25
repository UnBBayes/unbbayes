package unbbayes.learning.incrementalLearning.gui.extension;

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
 * The Incremental Learning menu and toolbar icon is an SVG that follows the theme (#1806),
 * and the descriptor asks for a core that can draw it. Runs headless: the icon is painted
 * into an image, never shown.
 */
public class IncrementalLearningSvgIconTest {

	/** This plug-in's folder, relative to the module (the test's working folder). */
	static final String PLUGIN_DIR = "plugins/unbbayes.learning.incrementalLearning";

	@Test
	public void moduleIconIsAnSvgThatPaints() throws Exception {
		String xml = read(new File(PLUGIN_DIR, "plugin.xml"));
		Matcher m = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]+)\"").matcher(xml);
		assertTrue("plugin.xml names an icon", m.find());
		assertEquals("incremental-learning.svg", m.group(1));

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
	 * would show the menu item with no icon, so plugin.xml asks for it or a later 4.x. Which one exactly is
	 * compared with the released core of pom.xml by tools/checks/plugin_imports.py (#3072).
	 */
	@Test
	public void requiresACoreThatDrawsSvgIcons() throws Exception {
		String xml = read(new File(PLUGIN_DIR, "plugin.xml"));
		Matcher core = Pattern.compile("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"([0-9.]+)\" match=\"compatible\"/>")
				.matcher(xml);
		assertTrue("plugin.xml imports a compatible core", core.find());
		assertTrue("asks for core " + core.group(1), atLeast(core.group(1), "4.38.64"));
	}

	/** Whether a version x.y.z is this one or later. */
	private static boolean atLeast(String version, String first) {
		String[] a = version.split("\\.");
		String[] b = first.split("\\.");
		for (int i = 0; i < 3; i++) {
			int difference = Integer.parseInt(a[i]) - Integer.parseInt(b[i]);
			if (difference != 0) {
				return difference > 0;
			}
		}
		return true;
	}

	private static String read(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}
}
