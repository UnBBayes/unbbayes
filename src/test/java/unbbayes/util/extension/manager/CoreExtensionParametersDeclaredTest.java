package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Issue #1037: every parameter an extension of the core's extension points uses must be declared by the core's
 * {@code plugins/unbbayes.core/plugin.xml}, because JPF leaves out an extension that uses an undeclared one and
 * the plug-in's panel, menu or algorithm is then silently not offered. The Noisy-MAX plug-in's translated tab
 * (#554, PR #645) needed {@code resourceBundle} on {@code ProbabilityFunctionPanel}; this checks that one and every
 * other parameter of every module shipped in the repository.
 */
public class CoreExtensionParametersDeclaredTest {

	private static final String CORE_ID = "unbbayes.util.extension.core";

	private static Element root(File file) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		// the plug-in descriptors point to a DTD of JPF that is not needed here: do not load it
		factory.setValidating(false);
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		Document doc = factory.newDocumentBuilder().parse(file);
		return doc.getDocumentElement();
	}

	/** @return extension point id to the parameter ids the core declares for it */
	private static Map<String, Set<String>> declared() throws Exception {
		Map<String, Set<String>> ret = new HashMap<String, Set<String>>();
		NodeList points = root(new File("plugins/unbbayes.core/plugin.xml")).getElementsByTagName("extension-point");
		for (int i = 0; i < points.getLength(); i++) {
			Element point = (Element) points.item(i);
			Set<String> ids = new HashSet<String>();
			NodeList defs = point.getElementsByTagName("parameter-def");
			for (int j = 0; j < defs.getLength(); j++) {
				ids.add(((Element) defs.item(j)).getAttribute("id"));
			}
			ret.put(point.getAttribute("id"), ids);
		}
		return ret;
	}

	/** The Noisy-MAX parameter itself. */
	@Test
	public void probabilityFunctionPanelDeclaresTheResourceBundle() throws Exception {
		assertTrue(declared().get("ProbabilityFunctionPanel").contains("resourceBundle"));
	}

	/** No module's extension of a core point uses a parameter the core did not declare. */
	@Test
	public void noModuleUsesAnUndeclaredParameter() throws Exception {
		Map<String, Set<String>> declared = declared();
		List<String> problems = new ArrayList<String>();
		int checked = 0;
		File[] modules = new File("modules").listFiles();
		assertTrue("run from the repository root", modules != null);
		for (File module : modules) {
			File[] plugins = new File(module, "plugins").listFiles();
			if (plugins == null) {
				continue;
			}
			for (File dir : plugins) {
				File xml = new File(dir, "plugin.xml");
				if (!xml.isFile()) {
					continue;
				}
				NodeList extensions = root(xml).getElementsByTagName("extension");
				for (int i = 0; i < extensions.getLength(); i++) {
					Element ext = (Element) extensions.item(i);
					if (!CORE_ID.equals(ext.getAttribute("plugin-id"))) {
						continue;
					}
					checked++;
					String point = ext.getAttribute("point-id");
					Set<String> ids = declared.get(point);
					if (ids == null) {
						problems.add(xml + ": undeclared extension point " + point);
						continue;
					}
					NodeList params = ext.getElementsByTagName("parameter");
					for (int j = 0; j < params.getLength(); j++) {
						String id = ((Element) params.item(j)).getAttribute("id");
						if (!ids.contains(id)) {
							problems.add(xml + ": " + point + " uses undeclared parameter " + id);
						}
					}
				}
			}
		}
		assertTrue("checked " + checked, checked > 50);
		assertEquals(problems.toString(), 0, problems.size());
	}
}
