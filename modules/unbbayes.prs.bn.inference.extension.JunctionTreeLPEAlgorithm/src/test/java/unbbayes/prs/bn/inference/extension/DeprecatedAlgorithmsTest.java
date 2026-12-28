package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import unbbayes.gui.option.extension.AssetAwareJunctionTreeOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeLPEComplementOptionPanel;

/**
 * Two algorithms of this plug-in never give an answer in a window, so their classes are deprecated and
 * <code>plugin.xml</code> doesn't offer them (issues #4284 and #4297).
 */
public class DeprecatedAlgorithmsTest {

	private static final String PLUGIN_XML =
			"plugins/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm/plugin.xml";

	/** Whoever uses one of the classes in a program gets a warning from the compiler. */
	@Test
	public void theClassesThatNeverAnswerAreDeprecated() {
		assertTrue(JunctionTreeLPEComplementAlgorithm.class.isAnnotationPresent(Deprecated.class));
		assertTrue(JunctionTreeLPEComplementOptionPanel.class.isAnnotationPresent(Deprecated.class));
		assertTrue(AssetAwareJunctionTreeOptionPanel.class.isAnnotationPresent(Deprecated.class));
	}

	/** No class that a user can choose is deprecated. The parser skips what is commented out in the file. */
	@Test
	public void pluginXmlOffersNoDeprecatedClass() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		// the DTD of plugin.xml is on the web: the test must not need a connection
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		NodeList parameters = factory.newDocumentBuilder().parse(new File(PLUGIN_XML)).getElementsByTagName("parameter");
		int offered = 0;
		for (int i = 0; i < parameters.getLength(); i++) {
			Element parameter = (Element) parameters.item(i);
			if ("class".equals(parameter.getAttribute("id"))) {
				String name = parameter.getAttribute("value");
				assertFalse(name, Class.forName(name).isAnnotationPresent(Deprecated.class));
				offered++;
			}
		}
		assertTrue("no class found in " + PLUGIN_XML, offered > 0);
	}
}
