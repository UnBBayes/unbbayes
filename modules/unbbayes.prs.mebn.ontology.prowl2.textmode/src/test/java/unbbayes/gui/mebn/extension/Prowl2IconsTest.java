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
