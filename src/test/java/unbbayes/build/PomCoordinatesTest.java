package unbbayes.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * The Maven coordinates and POM metadata that Maven Central needs (#1474, design: docs/design/maven-central.md).
 * Every POM of the repository declares the groupId {@code org.unbbayes} (the old {@code br.unb.cic} is gone from
 * them), and carries a name, description, url, licence, developers and scm. Left out on purpose:
 * {@code mvn_lib/} folders (pinned copies of old artifacts, which keep the coordinates they were built with) and
 * {@code modules/unbbayes.server.springframework.boot} (not changed by agents).
 */
public class PomCoordinatesTest {

	/** The POMs of the repository that this rule covers. */
	private static List<File> poms() throws IOException {
		List<File> found = new ArrayList<File>();
		collect(new File(".").getCanonicalFile(), found);
		assertTrue("found the POMs of the repository: " + found.size(), found.size() > 30);
		return found;
	}

	private static void collect(File dir, List<File> out) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		for (File child : children) {
			String name = child.getName();
			if (child.isDirectory()) {
				// build output, pinned copies of old artifacts, node modules and the untouched Spring Boot module
				if (!(name.equals("target") || name.equals("mvn_lib") || name.equals("node_modules") || name.startsWith(".")
						|| name.equals("unbbayes.server.springframework.boot") || name.equals("lib"))) {
					collect(child, out);
				}
			} else if (name.equals("pom.xml")) {
				out.add(child);
			}
		}
	}

	private static Element project(File pom) throws Exception {
		Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pom);
		return document.getDocumentElement();
	}

	/** Text of the direct child {@code tag} of the project, or null when there is none. */
	private static String child(Element project, String tag) {
		for (Node n = project.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && ((Element) n).getTagName().equals(tag)) {
				return n.getTextContent().trim();
			}
		}
		return null;
	}

	/** Every POM declares the groupId org.unbbayes itself, and no covered file still names br.unb.cic. */
	@Test
	public void everyPomUsesTheNewGroupId() throws Exception {
		for (File pom : poms()) {
			Element project = project(pom);
			String group = child(project, "groupId");
			if (group == null) {
				// a child module inherits the groupId of its parent POM
				for (Node n = project.getFirstChild(); n != null; n = n.getNextSibling()) {
					if (n instanceof Element && ((Element) n).getTagName().equals("parent")) {
						group = child((Element) n, "groupId");
					}
				}
			}
			assertEquals(pom + ": groupId", "org.unbbayes", group);
			String text = new String(Files.readAllBytes(pom.toPath()), StandardCharsets.UTF_8);
			assertFalse(pom + " still mentions br.unb.cic", text.contains("br.unb.cic"));
		}
	}

	/** Every POM has the metadata Central requires: name, description, url, licence, developers and scm. */
	@Test
	public void everyPomHasTheMetadataCentralRequires() throws Exception {
		for (File pom : poms()) {
			Element project = project(pom);
			for (String tag : new String[] { "name", "description", "url", "licenses", "developers", "scm" }) {
				String value = child(project, tag);
				assertTrue(pom + " has <" + tag + ">", value != null && !value.isEmpty());
			}
			assertFalse(pom + ": url is not the old SourceForge site", child(project, "url").contains("sourceforge"));
		}
	}

	/** The assembly of the core zip leaves the core jar out of lib/ under its new coordinates. */
	@Test
	public void coreZipExcludesTheCoreJarByItsNewCoordinates() throws Exception {
		String dist = new String(Files.readAllBytes(new File("src/assembly/dist.xml").toPath()), StandardCharsets.UTF_8);
		assertTrue(dist.contains("<exclude>org.unbbayes:unbbayes</exclude>"));
		assertFalse(dist.contains("br.unb.cic"));
	}
}
