package unbbayes.learning.gui.extension;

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
 * The Learning plug-in's menu and toolbar icons are SVGs that follow the theme (#1806):
 * every icon its {@code plugin.xml} files name is an {@code .svg} drawn in
 * {@code currentColor}, and the descriptors ask for a core that can draw them.
 * Runs headless: icons are painted into an image, never shown.
 */
public class LearningSvgIconsTest {

	/** The Learning plug-in folder, relative to the module (the test's working folder). */
	static final String LEARNING = "plugins/unbbayes.learning";

	/** The second-order junction tree plug-in that ships in the same zip (count tables). */
	static final String COUNT_TABLE = "plugins/unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm";

	/**
	 * The first core whose UnBBayesFrame draws an .svg Module icon (it loads it with
	 * SvgIcons.fromUrl); older cores would show the menu items with no icon.
	 */
	static final String FIRST_CORE_WITH_SVG_MODULE_ICONS = "4.38.64";

	/** {@code <parameter id="icon" value="..."/>} in a plugin.xml. */
	static final Pattern ICON = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]+)\"");

	@Test
	public void learningModuleIconsAreSvgFilesThatPaint() throws Exception {
		assertEquals(Arrays.asList("learning.svg", "tan.svg", "ban.svg", "virtual-evidence.svg"),
				checkIcons(LEARNING));
	}

	@Test
	public void countTableIconIsAnSvgThatPaints() throws Exception {
		assertEquals(Arrays.asList("count-table.svg"), checkIcons(COUNT_TABLE));
	}

	@Test
	public void descriptorsRequireACoreThatDrawsSvgIcons() throws Exception {
		assertCoreImport(LEARNING);
		assertCoreImport(COUNT_TABLE);
	}

	/**
	 * Asserts that a plug-in folder's plugin.xml imports the core at
	 * {@link #FIRST_CORE_WITH_SVG_MODULE_ICONS} or a later 4.x. Which one exactly is compared with the
	 * released core of pom.xml by tools/checks/plugin_imports.py (#3072).
	 *
	 * @param pluginDir plug-in folder, relative to the module
	 */
	static void assertCoreImport(String pluginDir) throws Exception {
		javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
		// the JPF DTD is on the web: don't fetch it
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		org.w3c.dom.NodeList imports = factory.newDocumentBuilder()
				.parse(new File(pluginDir, "plugin.xml")).getElementsByTagName("import");
		org.w3c.dom.Element core = null;
		for (int i = 0; i < imports.getLength(); i++) {
			org.w3c.dom.Element e = (org.w3c.dom.Element) imports.item(i);
			if ("unbbayes.util.extension.core".equals(e.getAttribute("plugin-id"))) {
				core = e;
			}
		}
		assertTrue(pluginDir + " imports the core", core != null);
		String version = core.getAttribute("plugin-version");
		assertTrue(pluginDir + " asks for core " + version, atLeast(version, FIRST_CORE_WITH_SVG_MODULE_ICONS));
		assertEquals(pluginDir, "compatible", core.getAttribute("match"));
	}

	/** Whether a version x.y.z is this one or later. */
	static boolean atLeast(String version, String first) {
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

	/**
	 * Checks every icon a plug-in folder's plugin.xml names: an .svg in the folder's
	 * {@code icons/} library, drawn in {@code currentColor} (so it follows the theme), that
	 * FlatLaf reads and paints with at least some visible pixels at 24 x 24.
	 *
	 * @param pluginDir plug-in folder, relative to the module (the test's working folder)
	 * @return the icon file names, in plugin.xml order
	 */
	static List<String> checkIcons(String pluginDir) throws Exception {
		String xml = new String(Files.readAllBytes(new File(pluginDir, "plugin.xml").toPath()),
				StandardCharsets.UTF_8);
		List<String> names = new ArrayList<>();
		Matcher m = ICON.matcher(xml);
		while (m.find()) {
			String name = m.group(1);
			names.add(name);
			File file = new File(pluginDir, "icons/" + name);
			assertTrue(name + " should be an SVG", name.endsWith(".svg"));
			assertTrue(file + " is missing", file.isFile());
			String svg = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
			assertTrue(file + " should draw in currentColor", svg.contains("stroke=\"currentColor\""));
			FlatSVGIcon icon = new FlatSVGIcon(file.toURI().toURL()).derive(24, 24);
			assertTrue(file + " did not parse", icon.hasFound());
			assertTrue(file + " painted nothing", paintedPixels(icon) > 20);
		}
		return names;
	}

	/**
	 * Paints an icon into a transparent image and counts the pixels it touched.
	 *
	 * @param icon the icon
	 * @return the number of pixels with any opacity
	 */
	static int paintedPixels(FlatSVGIcon icon) {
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
