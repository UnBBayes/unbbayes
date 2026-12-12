package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Release gate for issue #1028 (phase 1 exit "opens every example network with no XXE"): every
 * Bayesian network under {@code examples/bn} must load with the loader that the file extension
 * selects, and an XMLBIF file that declares an external entity must not have the entity resolved.
 * The tests use the plain loaders that ship in the release build (no GUI, no plug-ins).
 */
public class ExamplesLoadTest {

	private static final File EXAMPLES_BN = new File("examples/bn");

	/** Text in the local file that the external entity points at. */
	private static final String SECRET = "local-file-contents-1028";

	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	/** @return the files under {@code dir} (recursively) with extension {@code ext}, sorted */
	private static List<File> filesWith(File dir, String ext) {
		List<File> found = new ArrayList<File>();
		File[] children = dir.listFiles();
		if (children == null) {
			return found;
		}
		Arrays.sort(children);
		for (File child : children) {
			if (child.isDirectory()) {
				found.addAll(filesWith(child, ext));
			} else if (child.getName().toLowerCase().endsWith("." + ext)) {
				found.add(child);
			}
		}
		return found;
	}

	/** Loads every file with the given loader; returns one line per failure. */
	private static List<String> loadAll(List<File> files, BaseIO io) {
		List<String> failures = new ArrayList<String>();
		for (File file : files) {
			try {
				Graph g = io.load(file);
				if (g == null) {
					failures.add(file + ": loader returned null");
				}
			} catch (Throwable t) { // any exception, including runtime ones, is a failure
				failures.add(file + ": " + t);
			}
		}
		return failures;
	}

	@Test
	public void testExamplesAreFound() {
		// Guards against the other tests passing because the directory moved.
		assertTrue(filesWith(EXAMPLES_BN, "net").size() >= 15);
		assertTrue(filesWith(EXAMPLES_BN, "dne").size() >= 10);
		assertTrue(filesWith(new File(EXAMPLES_BN, "xml-bif"), "xml").size() >= 15);
	}

	@Test
	public void testAllNetExamplesLoad() {
		List<File> files = filesWith(EXAMPLES_BN, "net");
		List<String> failures = loadAll(files, new NetIO());
		assertEquals("Failed to load: " + failures, 0, failures.size());
	}

	@Test
	public void testAllDneExamplesLoad() {
		List<File> files = filesWith(EXAMPLES_BN, "dne");
		List<String> failures = loadAll(files, new DneIO());
		assertEquals("Failed to load: " + failures, 0, failures.size());
	}

	@Test
	public void testAllXmlbifExamplesLoad() {
		// Every .xml under examples/bn is an XMLBIF file saved by UnBBayes (dne/ holds exports).
		List<File> files = filesWith(EXAMPLES_BN, "xml");
		List<String> failures = loadAll(files, new XMLBIFIO());
		assertEquals("Failed to load: " + failures, 0, failures.size());
	}

	/**
	 * An example XMLBIF file with a DOCTYPE that declares an external entity (referenced in the
	 * network name) is refused or loaded without the entity; the entity's text never appears.
	 */
	@Test
	public void testExampleWithExternalEntityIsNotResolved() throws Exception {
		File secret = tempFolder.newFile("secret.txt");
		Files.write(secret.toPath(), SECRET.getBytes(StandardCharsets.US_ASCII));
		File source = new File(EXAMPLES_BN, "xml-bif/asia.xml");
		String text = new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8);
		int afterDeclaration = text.indexOf("?>") + 2;
		assertTrue("no XML declaration in " + source, afterDeclaration > 1);
		// The root element name differs between XMLBIF versions; the DOCTYPE name is not checked
		// by a non-validating parser, so any name works for this probe.
		String doctype = "\n<!DOCTYPE XMLBIF [<!ENTITY probe SYSTEM \"" + secret.toURI() + "\">]>";
		String body = text.substring(afterDeclaration).replaceFirst("(?i)(<(?:\\w+:)?name>)[^<]*(</)", "$1&probe;$2");
		assertTrue("probe was not inserted", body.contains("&probe;"));
		File probe = tempFolder.newFile("probe.xml");
		Files.write(probe.toPath(), (text.substring(0, afterDeclaration) + doctype + body).getBytes(StandardCharsets.UTF_8));

		try {
			ProbabilisticNetwork net = new XMLBIFIO().load(probe);
			assertFalse("the external entity was resolved", String.valueOf(net.getName()).contains(SECRET));
			for (Object node : net.getNodes()) {
				assertFalse("the external entity was resolved", String.valueOf(node).contains(SECRET));
			}
		} catch (unbbayes.io.exception.LoadException expected) {
			assertFalse("the external entity was resolved in the message",
					String.valueOf(expected.getMessage()).contains(SECRET));
			for (Throwable s : expected.getSuppressed()) {
				assertFalse("the external entity was resolved in a cause", String.valueOf(s.getMessage()).contains(SECRET));
			}
		}
	}
}
