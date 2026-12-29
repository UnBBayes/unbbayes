package unbbayes.docs;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * A user of the release cannot follow a tutorial that opens a network the core zip does not contain (#1404:
 * the incremental junction tree tutorials open {@code examples/bn/net/Pathfinder.net}). This test reads the
 * assembly descriptor {@code src/assembly/dist.xml}, works out which files it puts under {@code examples/},
 * and fails for every {@code examples/bn/...} network that a tutorial, the get-started pages or the user guide
 * (English and Portuguese) names but the zip lacks.
 */
public class TutorialNetworksInZipTest {

	private static final String[] DOC_FOLDERS = { "docs/tutorials", "docs/pt", "docs/get-started", "docs/user-guide" };

	/** A core example network named in the text: {@code examples/bn/<folder>/<file>.net|dne|xml}. */
	private static final Pattern NETWORK = Pattern.compile("examples/bn/[A-Za-z0-9_/.-]*[A-Za-z0-9_]\\.(?:net|dne|xml)");

	private static File root(String path) {
		return TutorialPage.projectFile(path);
	}

	/** Every file below {@code dir}, as paths relative to it with '/' separators. */
	private static void walk(File dir, String prefix, Set<String> out) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		for (File child : children) {
			if (child.isDirectory()) {
				walk(child, prefix + child.getName() + "/", out);
			} else {
				out.add(prefix + child.getName());
			}
		}
	}

	/**
	 * The paths the assembly puts under {@code examples/}. Supports the two include forms the descriptor uses: a
	 * literal file name, and {@code **}{@code /*.*} (everything below the directory).
	 */
	static Set<String> examplesInZip() throws Exception {
		Document dist = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(root("src/assembly/dist.xml"));
		Set<String> inZip = new HashSet<String>();
		NodeList fileSets = dist.getElementsByTagName("fileSet");
		for (int i = 0; i < fileSets.getLength(); i++) {
			Element fileSet = (Element) fileSets.item(i);
			String out = text(fileSet, "outputDirectory");
			if (!out.equals("examples") && !out.startsWith("examples/")) {
				continue;
			}
			File directory = root(text(fileSet, "directory"));
			Set<String> all = new HashSet<String>();
			walk(directory, "", all);
			NodeList includes = fileSet.getElementsByTagName("include");
			for (int j = 0; j < includes.getLength(); j++) {
				String include = includes.item(j).getTextContent().trim();
				for (String file : all) {
					if (include.equals("**/*.*") || include.equals(file)) {
						inZip.add(out + "/" + file);
					}
				}
			}
		}
		return inZip;
	}

	private static String text(Element parent, String tag) {
		return parent.getElementsByTagName(tag).item(0).getTextContent().trim();
	}

	/** The networks named by the pages of the given folders (recursively), with the page that names each. */
	private static List<String[]> networksNamedByTutorials() throws IOException {
		List<String[]> found = new ArrayList<String[]>();
		for (String folder : DOC_FOLDERS) {
			Set<String> pages = new HashSet<String>();
			walk(root(folder), "", pages);
			for (String page : pages) {
				if (!page.endsWith(".md")) {
					continue;
				}
				String text = new String(Files.readAllBytes(new File(root(folder), page).toPath()), StandardCharsets.UTF_8);
				Matcher m = NETWORK.matcher(text);
				while (m.find()) {
					found.add(new String[] { m.group(), folder + "/" + page });
				}
			}
		}
		return found;
	}

	/** Every core example network a tutorial opens is in the zip. */
	@Test
	public void everyNetworkATutorialOpensIsInTheZip() throws Exception {
		Set<String> inZip = examplesInZip();
		List<String[]> named = networksNamedByTutorials();
		assertTrue("the tutorials name some examples/bn networks", named.size() > 10);
		for (String[] network : named) {
			assertTrue(network[1] + " opens " + network[0] + ", which the core zip (src/assembly/dist.xml) does not contain",
					inZip.contains(network[0]));
		}
	}

	/** The incremental junction tree tutorials open Pathfinder.net (#1404): the check above must see that. */
	@Test
	public void pathfinderIsNamedAndShipped() throws Exception {
		boolean named = false;
		for (String[] network : networksNamedByTutorials()) {
			named |= network[0].equals("examples/bn/net/Pathfinder.net");
		}
		assertTrue("a tutorial names Pathfinder.net", named);
		assertTrue("the zip contains Pathfinder.net", examplesInZip().contains("examples/bn/net/Pathfinder.net"));
		assertTrue("the file exists", root("examples/bn/net/Pathfinder.net").isFile());
	}

	/** The interval answers tutorial needs its network and the side file with the ranges; the network alone has none. */
	@Test
	public void theIntervalExampleShipsWithItsRanges() throws Exception {
		Set<String> inZip = examplesInZip();
		assertTrue("the network", inZip.contains("examples/bn/net/DiseaseTest.net"));
		assertTrue("its ranges", inZip.contains("examples/bn/net/DiseaseTest.net.provenance.json"));
	}
}
