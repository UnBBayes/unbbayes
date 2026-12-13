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

	private static String read(String path) throws Exception {
		return new String(Files.readAllBytes(new File(root(), path).toPath()), StandardCharsets.UTF_8);
	}

	/** Every job's summary shows `mvn -v`, so the Maven 3.9+ the mirror settings need is visible in each run (#1704). */
	@Test
	public void theActionShowsTheMavenVersionInTheRunSummary() throws Exception {
		String setup = read(".github/actions/maven-setup/action.yml");
		int show = setup.indexOf("- name: Show the Maven version");
		assertTrue(show > 0);
		String step = setup.substring(show, setup.indexOf("- name: Retry failed Maven downloads"));
		assertTrue(step.contains("mvn -v"));
		assertTrue(step.contains("GITHUB_STEP_SUMMARY"));
		// before the shim step, so the real mvn answers, and for every job (no condition)
		assertFalse(step.contains("if:"));
	}

	/** The action uses the mirror only when a job asks for it (central-mirror: 'true'); the default is off. */
	@Test
	public void theMirrorIsOptInInTheAction() throws Exception {
		String setup = read(".github/actions/maven-setup/action.yml");
		assertTrue(setup.contains("central-mirror:"));
		assertTrue(setup.contains("default: 'false'"));
		assertTrue(setup.contains("if: inputs.central-mirror == 'true'"));
		assertTrue(setup.contains("MAVEN_ARGS=-s "));
		assertTrue(setup.contains("tools/ci/settings.xml"));
	}

	/** Jobs that build what we publish download from Central itself: none of them enables the mirror. */
	@Test
	public void releaseBuildingWorkflowsDoNotEnableTheMirror() throws Exception {
		File dir = new File(root(), ".github/workflows");
		int checked = 0;
		for (File f : dir.listFiles()) {
			String n = f.getName();
			if (n.startsWith("mcp-packages") || n.startsWith("maven-central") || n.startsWith("web-release")) {
				String yml = read(".github/workflows/" + n);
				assertFalse(n + " must not enable the mirror", yml.contains("central-mirror") || yml.contains("MAVEN_ARGS"));
				checked++;
			}
		}
		assertTrue("mcp-packages, maven-central, maven-central-dry-run and web-release exist", checked >= 4);
	}

	/** The test workflows do enable it, in every maven-setup step, so the shards avoid Central's 429s. */
	@Test
	public void testWorkflowsEnableTheMirrorInEverySetup() throws Exception {
		for (String n : new String[] { "build", "mcp-tests", "web" }) {
			String yml = read(".github/workflows/" + n + ".yml");
			int setups = yml.split("uses: \\./\\.github/actions/maven-setup", -1).length - 1;
			int on = yml.split("central-mirror: 'true'", -1).length - 1;
			assertTrue(n, setups > 0);
			assertEquals(n + ": every maven-setup step sets central-mirror", setups, on);
		}
	}
}
