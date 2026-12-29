package unbbayes.gui.mebn.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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

/**
 * Tests for {@link Prowl2Icons} and the PR-OWL 2 text mode plugin.xml icons (#1805).
 * Runs headless: icons are only loaded, never shown.
 */
public class Prowl2IconsTest {

	/** This plug-in's descriptor, relative to the module (the test's working folder). */
	static final String PLUGIN_XML = "plugins/unbbayes.prs.mebn.ontology.prowl2.textmode/plugin.xml";

	/**
	 * The icon code calls SvgIcons.fromUrl and IconController.svgOrBitmap, which first
	 * shipped in core 4.37.52; an older core would throw NoClassDefFoundError or
	 * NoSuchMethodError at the first icon lookup, so plugin.xml asks for a later core (#1805).
	 * Since #3333 it names 4.50.0, the oldest one that the plug-in is tested with, and refuses a 5.0 core (#3167).
	 */
	@Test
	public void requiresACoreWithSvgIcons() throws Exception {
		javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		org.w3c.dom.NodeList imports = factory.newDocumentBuilder()
				.parse(new File(PLUGIN_XML)).getElementsByTagName("import");
		org.w3c.dom.Element core = null;
		for (int i = 0; i < imports.getLength(); i++) {
			org.w3c.dom.Element e = (org.w3c.dom.Element) imports.item(i);
			if ("unbbayes.util.extension.core".equals(e.getAttribute("plugin-id"))) {
				core = e;
			}
		}
		assertTrue("plugin.xml imports the core", core != null);
		assertEquals("4.50.0", core.getAttribute("plugin-version"));
		assertEquals("compatible", core.getAttribute("match"));
	}


	@Test
	public void everyIconIsTheSvg() {
		for (ImageIcon icon : new ImageIcon[] { Prowl2Icons.objectProperty(), Prowl2Icons.dataProperty(),
				Prowl2Icons.annotationProperty(), Prowl2Icons.propertiesToNode() }) {
			assertTrue("expected an SVG, got " + icon, icon instanceof FlatSVGIcon);
			assertTrue(((FlatSVGIcon) icon).hasFound());
			assertEquals(16, icon.getIconWidth());
		}
	}

	@Test
	public void missingSvgFallsBackToTheBitmap() {
		ImageIcon icon = Prowl2Icons.icon("no-such-icon", "/object_properties.png");
		assertNotNull(icon);
		assertTrue("expected the bitmap", !(icon instanceof FlatSVGIcon));
		assertTrue(icon.getIconWidth() > 0);
		assertNull(Prowl2Icons.icon("no-such-icon", "/no-such-bitmap.png"));
	}

	/** The panels keep the icons in constants; they must hold the SVGs too. */
	@Test
	public void panelConstantsUseTheSvgs() {
		assertTrue(DefinesUncertaintyOfPanel.OBJECT_PROPERTY_ICON instanceof FlatSVGIcon);
		assertTrue(DefinesUncertaintyOfPanel.DATA_PROPERTY_ICON instanceof FlatSVGIcon);
		assertTrue(DefinesUncertaintyOfPanel.ANNOTATION_PROPERTY_ICON instanceof FlatSVGIcon);
	}

	/**
	 * The editor tabs this plug-in adds name their icons by class-path location; each must
	 * be an SVG in the plug-in's jar (the MEBN editor loads it with its class loader).
	 */
	@Test
	public void pluginXmlIconsAreSvgsOnTheClassPath() throws Exception {
		String xml = new String(Files.readAllBytes(new File(
				"plugins/unbbayes.prs.mebn.ontology.prowl2.textmode/plugin.xml").toPath()),
				StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("<parameter\\s+id=\"icon\"\\s+value=\"([^\"]+)\"").matcher(xml);
		List<String> names = new ArrayList<>();
		while (m.find()) {
			names.add(m.group(1));
			assertNotNull(m.group(1) + " is not on the class path",
					Prowl2IconsTest.class.getClassLoader().getResource(m.group(1)));
		}
		assertEquals(Arrays.asList("icons/svg/properties2node.svg", "icons/svg/imports.svg"), names);
	}
}
