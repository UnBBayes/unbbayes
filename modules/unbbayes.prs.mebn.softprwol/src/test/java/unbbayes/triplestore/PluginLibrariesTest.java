package unbbayes.triplestore;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.openrdf.rio.RDFFormat;
import org.openrdf.rio.RDFParserFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * The plug-in's class path, as its {@code plugin.xml} lists it, can read what GraphDB sends on Connect (#606).
 * <p>
 * Connect asks the server for the SYSTEM repository's statements in a format with contexts. Sesame 2.7 picks the
 * formats it can parse: inside UnBBayes, only the parsers in the jars {@code plugin.xml} lists, because each plug-in
 * has its own class loader. With TriG alone, GraphDB 10 answers the request for {@code application/x-trig} as
 * {@code application/trig}, which Sesame 2.7 does not know, and Connect failed with "Unable to establish a connection
 * with the server". Binary RDF and TriX have one MIME type each, the same in Sesame 2.7 and RDF4J. Tests run on the
 * Maven class path, which has every parser, so this test reads {@code plugin.xml} instead of connecting.
 */
public class PluginLibrariesTest {

	/** The plug-in descriptor, from the module folder (Maven runs tests there). */
	static final File PLUGIN_XML = new File("plugins/unbbayes.prs.mebn.prowl2rl/plugin.xml");

	/**
	 * @return the file names of the jars {@code plugin.xml} lists, e.g. {@code sesame-rio-trig-2.7.14.jar}
	 * @throws Exception if the descriptor cannot be read
	 */
	static Set<String> listedJars() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setValidating(false);
		// plugin.xml names the JPF DTD by URL: do not fetch it
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		NodeList libraries = factory.newDocumentBuilder().parse(PLUGIN_XML).getElementsByTagName("library");
		Set<String> jars = new HashSet<String>();
		for (int i = 0; i < libraries.getLength(); i++) {
			String path = ((Element) libraries.item(i)).getAttribute("path");
			if (path.endsWith(".jar")) {
				jars.add(path.substring(path.lastIndexOf('/') + 1));
			}
		}
		return jars;
	}

	/**
	 * @return the RDF formats of the parsers in the jars {@code plugin.xml} lists: those Sesame would register inside
	 *         UnBBayes
	 * @throws Exception if a parser factory cannot be loaded
	 */
	static List<RDFFormat> parserFormatsOfListedJars() throws Exception {
		Set<String> jars = listedJars();
		List<RDFFormat> formats = new ArrayList<RDFFormat>();
		ClassLoader loader = PluginLibrariesTest.class.getClassLoader();
		Enumeration<URL> services = loader.getResources("META-INF/services/" + RDFParserFactory.class.getName());
		while (services.hasMoreElements()) {
			URL service = services.nextElement();
			// jar:file:/.../sesame-rio-trig-2.7.14.jar!/META-INF/services/...
			String jar = service.toString().replaceFirst("!/.*$", "");
			if (!jars.contains(jar.substring(jar.lastIndexOf('/') + 1))) {
				continue;
			}
			BufferedReader in = new BufferedReader(new InputStreamReader(service.openStream(), "UTF-8"));
			try {
				for (String line; (line = in.readLine()) != null;) {
					line = line.replaceFirst("#.*$", "").trim();
					if (!line.isEmpty()) {
						formats.add(((RDFParserFactory) Class.forName(line, true, loader).newInstance()).getRDFFormat());
					}
				}
			} finally {
				in.close();
			}
		}
		return formats;
	}

	/** The plug-in can parse a format with contexts other than TriG, so Connect works with GraphDB 10. */
	@Test
	public void listsAParserGraphDBCanAnswerWith() throws Exception {
		List<RDFFormat> formats = parserFormatsOfListedJars();
		assertFalse("plugin.xml lists no Rio parser at all: " + listedJars(), formats.isEmpty());
		assertTrue("plugin.xml must list sesame-rio-binary or sesame-rio-trix; parsers listed: " + formats,
				formats.contains(RDFFormat.BINARY) || formats.contains(RDFFormat.TRIX));
	}
}
