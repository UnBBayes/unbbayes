package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.ImageIcon;

import org.junit.Test;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import unbbayes.controller.mebn.IconController;

/**
 * The MEBN plug-in's own icons are SVGs that follow the theme (#1805): the icons its
 * {@code plugin.xml} files name, and the MTheory view icon of its {@link IconController}.
 * Runs headless: icons are only loaded, never shown.
 */
public class MebnSvgIconsTest {

	/** {@code <parameter id="icon" value="..."/>} in a plugin.xml. */
	static final Pattern ICON = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]+)\"");

	@Test
	public void pluginXmlIconsAreSvgFilesThatLoad() throws Exception {
		assertEquals(Arrays.asList("new-mebn.svg"), checkIcons("plugins/unbbayes.prs.mebn"));
		assertEquals(Arrays.asList("identity.svg"), checkIcons("plugins/unbbayes.prs.mebn.identity"));
	}

	@Test
	public void mtheoryViewIconIsTheSvg() {
		ImageIcon icon = IconController.getInstance().getMTheoryViewIcon();
		assertTrue("expected the SVG, got " + icon, icon instanceof FlatSVGIcon);
		assertTrue(((FlatSVGIcon) icon).hasFound());
		assertEquals(16, icon.getIconWidth());
	}

	/**
	 * Checks every icon a plug-in folder's plugin.xml names: an .svg in the folder's
	 * {@code icons/} library that FlatLaf can read.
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
			FlatSVGIcon icon = new FlatSVGIcon(file.toURI().toURL());
			assertTrue(file + " did not parse", icon.hasFound() && icon.getIconWidth() > 0);
		}
		return names;
	}
}
