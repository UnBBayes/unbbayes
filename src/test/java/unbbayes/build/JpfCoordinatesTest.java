package unbbayes.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Core must depend only on published versions (docs/design/versioning.md section 8), so the Java Plug-in
 * Framework jar kept in {@code lib/repository} has a fixed version, not a snapshot (#1475,
 * docs/design/maven-central.md, decision 4): {@code org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1}. This test checks
 * that the core POM names those coordinates, that the folder in the repository holds the jar and the POM with
 * correct checksums and a licence, and that no POM or assembly descriptor still asks for the old
 * {@code net.sf.jpf} snapshot.
 */
public class JpfCoordinatesTest {

	private static final String VERSION = "1.5.0-unbbayes.1";
	private static final File FOLDER = new File("lib/repository/org/unbbayes/thirdparty/jpf/" + VERSION);

	private static String read(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** Lower-case hex digest of the file. */
	private static String hex(String algorithm, File file) throws Exception {
		StringBuilder out = new StringBuilder();
		for (byte b : MessageDigest.getInstance(algorithm).digest(Files.readAllBytes(file.toPath()))) {
			out.append(String.format("%02x", b));
		}
		return out.toString();
	}

	/** The core POM depends on the fixed version of the new coordinates, and never on the old snapshot. */
	@Test
	public void corePomDependsOnTheFixedVersion() throws IOException {
		String pom = read(new File("pom.xml"));
		assertTrue(pom.matches("(?s).*<groupId>org\\.unbbayes\\.thirdparty</groupId>\\s*<artifactId>jpf</artifactId>\\s*<version>"
				+ VERSION.replace(".", "\\.") + "</version>.*"));
		assertFalse("no snapshot of JPF", pom.contains("net.sf.jpf"));
	}

	/** The repository holds the jar and the POM, each with md5 and sha1 files that match. */
	@Test
	public void repositoryFolderIsCompleteAndChecksumsMatch() throws Exception {
		for (String name : new String[] { "jpf-" + VERSION + ".jar", "jpf-" + VERSION + ".pom" }) {
			File file = new File(FOLDER, name);
			assertTrue(file + " exists", file.isFile());
			assertEquals(name + " sha1", hex("SHA-1", file), read(new File(FOLDER, name + ".sha1")).trim());
			assertEquals(name + " md5", hex("MD5", file), read(new File(FOLDER, name + ".md5")).trim());
		}
		assertFalse("the old snapshot folder is gone", new File("lib/repository/net/sf/jpf").exists());
	}

	/** The republished POM carries the coordinates, the licence, and says whose work this is. */
	@Test
	public void republishedPomNamesCoordinatesLicenceAndOrigin() throws IOException {
		String pom = read(new File(FOLDER, "jpf-" + VERSION + ".pom"));
		assertTrue(pom.contains("<groupId>org.unbbayes.thirdparty</groupId>"));
		assertTrue(pom.contains("<version>" + VERSION + "</version>"));
		assertTrue(pom.contains("GNU Lesser General Public License, Version 2.1"));
		assertTrue(pom.contains("http://jpf.sourceforge.net/"));
		assertTrue("says which class is patched", pom.contains("StandardPluginClassLoader"));
	}

	/** No POM or assembly descriptor of the repository still names the old coordinates. */
	@Test
	public void noPomStillAsksForTheOldCoordinates() throws IOException {
		List<File> found = new ArrayList<File>();
		walk(new File("."), found);
		assertTrue("found the POMs and descriptors: " + found.size(), found.size() > 30);
		for (File file : found) {
			assertFalse(file + " still asks for net.sf.jpf", asksForOldJpf(read(file)));
		}
	}

	/**
	 * True when the POM or descriptor text asks for {@code net.sf.jpf}, that is, names it anywhere except inside an
	 * {@code <exclusion>...</exclusion>} or an XML comment. A module that depends on a released core whose own POM still
	 * carries the old snapshot (web/server on core 4.48.85) must exclude it, and the exclusion names the old coordinates.
	 */
	static boolean asksForOldJpf(String pom) {
		String text = pom.replaceAll("(?s)<!--.*?-->", "").replaceAll("(?s)<exclusion>.*?</exclusion>", "");
		return text.contains("net.sf.jpf");
	}

	/** An exclusion of the old coordinates and a comment about them are allowed; a dependency or anything else is not. */
	@Test
	public void theOldCoordinatesAreAllowedOnlyInsideAnExclusion() {
		String exclusion = "<dependency><groupId>br.unb.cic</groupId><artifactId>unbbayes</artifactId><exclusions>"
				+ "<exclusion>\n<groupId>net.sf.jpf</groupId>\n<artifactId>jpf</artifactId>\n</exclusion></exclusions></dependency>";
		assertFalse("an exclusion is allowed", asksForOldJpf(exclusion));
		assertFalse("a comment is allowed", asksForOldJpf("<!-- core 4.48.85 depends on net.sf.jpf:jpf:1.5-SNAPSHOT -->"));
		assertTrue("a dependency on net.sf.jpf fails", asksForOldJpf(
				"<dependency><groupId>net.sf.jpf</groupId><artifactId>jpf</artifactId><version>1.5-SNAPSHOT</version></dependency>"));
		assertTrue("a dependency next to an exclusion still fails",
				asksForOldJpf(exclusion + "<dependency><groupId>net.sf.jpf</groupId></dependency>"));
		assertTrue("a descriptor include fails", asksForOldJpf("<include>net.sf.jpf:jpf</include>"));
	}

	/**
	 * The plug-in assemblies that leave JPF out of their zips name exactly {@code org.unbbayes.thirdparty:jpf}, not
	 * every artifact of the {@code org.unbbayes.thirdparty} group (a later third-party jar must not vanish from a
	 * plug-in zip by accident).
	 */
	@Test
	public void pluginAssembliesExcludeOnlyJpf() throws IOException {
		String[] descriptors = { "modules/unbbayes.prs.mebn/dist.xml", "modules/unbbayes.prs.sbn/plugin/dist.xml",
				"modules/unbbayes.simulation.montecarlo.sampling/dist.xml", "modules/unbbayesplugin.hmlp/dist.xml" };
		for (String descriptor : descriptors) {
			String text = read(new File(descriptor));
			assertTrue(descriptor + " excludes org.unbbayes.thirdparty:jpf", text.contains("<exclude>org.unbbayes.thirdparty:jpf</exclude>"));
			assertFalse(descriptor + " must not exclude the whole thirdparty group", text.contains("org.unbbayes.thirdparty:*"));
		}
	}

	private static void walk(File dir, List<File> out) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		for (File child : children) {
			String name = child.getName();
			if (child.isDirectory()) {
				// build output, pinned copies of old artifacts, node modules, the repository itself and the docs
				if (!(name.equals("target") || name.equals("mvn_lib") || name.equals("node_modules") || name.startsWith(".")
						|| name.equals("lib") || name.equals("docs"))) {
					walk(child, out);
				}
			} else if (name.equals("pom.xml") || name.equals("dist.xml")) {
				out.add(child);
			}
		}
	}
}
