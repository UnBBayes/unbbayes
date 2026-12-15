package unbbayes.simulation.likelihoodweighting.inference.gui.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.util.Locale;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import unbbayes.util.extension.PluginTexts;

/**
 * The menu name and tool tip of this plug-in follow UnBBayes' language (#552): its
 * {@code unbbayes.simulation.likelihoodweighting.inference.PluginResources} bundle gives the Portuguese texts, and its English texts are
 * those of {@code plugin.xml}, so an older core, which shows {@code plugin.xml}, shows the same English.
 */
public class PluginNamesTest {

	private static final String PLUGIN = "unbbayes.simulation.likelihoodweighting.inference";

	private static final String EXTENSION = "likelihoodWeightingSampling";

	private final ClassLoader loader = getClass().getClassLoader();

	@Test
	public void portugueseMenuNameIsTranslated() {
		assertEquals("Pondera\u00e7\u00e3o pela verossimilhan\u00e7a", PluginTexts.text(loader, PLUGIN, EXTENSION, PluginTexts.NAME, null,
				new Locale("pt", "BR")));
		assertNotEquals(pluginXml("description"), PluginTexts.text(loader, PLUGIN, EXTENSION,
				PluginTexts.DESCRIPTION, null, new Locale("pt", "BR")));
	}

	@Test
	public void englishTextsAreThoseOfPluginXml() throws Exception {
		for (String field : new String[] { PluginTexts.NAME, PluginTexts.DESCRIPTION }) {
			assertEquals(field, pluginXml(field),
					PluginTexts.text(loader, PLUGIN, EXTENSION, field, null, Locale.ENGLISH));
		}
	}

	/**
	 * This plug-in calls the {@code MCMainController} constructor with an owner window, new in Monte Carlo
	 * simulation 1.1.3 (#552): its {@code plugin.xml} must require that version, or next to Monte Carlo 1.1.2 it
	 * would load and then fail with {@code NoSuchMethodError}.
	 */
	@Test
	public void requiresMonteCarloWithTheOwnerConstructor() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		Document xml = factory.newDocumentBuilder().parse(new File("plugins/" + PLUGIN + "/plugin.xml"));
		NodeList imports = xml.getElementsByTagName("import");
		Element monteCarlo = null;
		for (int i = 0; i < imports.getLength(); i++) {
			Element e = (Element) imports.item(i);
			if ("unbbayes.simulation.montecarlo.sampling".equals(e.getAttribute("plugin-id"))) {
				monteCarlo = e;
			}
		}
		assertNotNull("plugin.xml imports the Monte Carlo plug-in", monteCarlo);
		assertEquals("1.1.3", monteCarlo.getAttribute("plugin-version"));
		assertEquals("greater-or-equal", monteCarlo.getAttribute("match"));
	}

	/** @return the value of one parameter of this plug-in's Module extension in {@code plugin.xml} */
	private static String pluginXml(String parameter) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setValidating(false);
			factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
			Document xml = factory.newDocumentBuilder().parse(new File("plugins/" + PLUGIN + "/plugin.xml"));
			NodeList extensions = xml.getElementsByTagName("extension");
			for (int i = 0; i < extensions.getLength(); i++) {
				Element extension = (Element) extensions.item(i);
				if (!EXTENSION.equals(extension.getAttribute("id"))) {
					continue;
				}
				NodeList parameters = extension.getElementsByTagName("parameter");
				for (int j = 0; j < parameters.getLength(); j++) {
					Element p = (Element) parameters.item(j);
					if (parameter.equals(p.getAttribute("id"))) {
						return p.getAttribute("value");
					}
				}
			}
			throw new AssertionError("no " + parameter + " for " + EXTENSION + " in plugin.xml");
		} catch (AssertionError e) {
			throw e;
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}
}
