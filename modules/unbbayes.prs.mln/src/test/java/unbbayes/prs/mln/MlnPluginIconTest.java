package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import javax.swing.ImageIcon;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import unbbayes.gui.SvgIcons;

/**
 * Issue #334: the MLN module's toolbar icon, named in the plug-in descriptor, is in the plug-in's
 * {@code icons/} folder and loads at toolbar size.
 */
public class MlnPluginIconTest {

	private static final File PLUGIN_DIR = new File("plugins/unbbayes.prs.mln");

	/** The value of the module extension's "icon" parameter in plugin.xml. */
	private static String iconParameter() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		// plugin.xml names the JPF DTD by URL; do not fetch it
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		Document descriptor = factory.newDocumentBuilder().parse(new File(PLUGIN_DIR, "plugin.xml"));
		NodeList extensions = descriptor.getElementsByTagName("extension");
		for (int i = 0; i < extensions.getLength(); i++) {
			Element extension = (Element) extensions.item(i);
			if (!"Module".equals(extension.getAttribute("point-id"))) {
				continue;
			}
			NodeList parameters = extension.getElementsByTagName("parameter");
			for (int j = 0; j < parameters.getLength(); j++) {
				Element parameter = (Element) parameters.item(j);
				if ("icon".equals(parameter.getAttribute("id"))) {
					return parameter.getAttribute("value");
				}
			}
		}
		return null;
	}

	@Test
	public void descriptorNamesAnIconThatShipsWithThePlugin() throws Exception {
		String icon = iconParameter();
		assertNotNull("the MLN module declares no icon", icon);
		assertFalse("the MLN module must not borrow the MSBN icon", icon.contains("msbn"));
		File file = new File(PLUGIN_DIR, "icons/" + icon);
		assertTrue("icon not in the plug-in's icons folder: " + file, file.isFile());
	}

	@Test
	public void iconLoadsAtToolbarSize() throws Exception {
		File file = new File(PLUGIN_DIR, "icons/" + iconParameter());
		ImageIcon icon = SvgIcons.fromUrl(file.toURI().toURL());
		assertNotNull(icon);
		assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconWidth());
		assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconHeight());
	}
}
