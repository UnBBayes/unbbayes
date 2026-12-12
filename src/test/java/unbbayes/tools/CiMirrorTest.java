package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

/**
 * The CI-only Maven settings of issue #1508: downloads come from Google's mirror of Maven Central, with
 * checksum failures as errors, and only the {@code maven-setup} action points Maven at them (through
 * MAVEN_ARGS), so a local build and the Central publishing workflow never use the mirror.
 */
public class CiMirrorTest {

	private static File root() {
		return new File(System.getProperty("basedir", System.getProperty("user.dir")));
	}

	private static Document settings() throws Exception {
		return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(root(), "tools/ci/settings.xml"));
	}

	/** One mirror of central at Google's address, and checksum policy fail on central's repositories. */
	@Test
	public void settingsMirrorCentralAndFailOnBadChecksums() throws Exception {
		Document doc = settings();
		assertEquals("central", doc.getElementsByTagName("mirrorOf").item(0).getTextContent().trim());
		assertEquals("https://maven-central.storage-download.googleapis.com/maven2/",
				doc.getElementsByTagName("url").item(0).getTextContent().trim());
		NodeList policies = doc.getElementsByTagName("checksumPolicy");
		assertEquals("a policy for the repository and for the plug-in repository", 2, policies.getLength());
		for (int i = 0; i < policies.getLength(); i++) {
			assertEquals("fail", policies.item(i).getTextContent().trim());
		}
		assertEquals("ci-checksums", doc.getElementsByTagName("activeProfile").item(0).getTextContent().trim());
	}

	/** The maven-setup action sets MAVEN_ARGS to these settings; the publishing workflow does not use it. */
	@Test
	public void onlyTheCiSetupUsesTheMirror() throws Exception {
		String setup = new String(Files.readAllBytes(new File(root(), ".github/actions/maven-setup/action.yml").toPath()), StandardCharsets.UTF_8);
		assertTrue(setup.contains("MAVEN_ARGS=-s "));
		assertTrue(setup.contains("tools/ci/settings.xml"));
		String publish = new String(Files.readAllBytes(new File(root(), ".github/workflows/maven-central.yml").toPath()), StandardCharsets.UTF_8);
		assertFalse("publishing resolves from Central itself", publish.contains("maven-setup") || publish.contains("MAVEN_ARGS"));
	}
}
