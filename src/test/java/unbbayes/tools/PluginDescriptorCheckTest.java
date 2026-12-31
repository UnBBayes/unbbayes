package unbbayes.tools;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests of {@link PluginDescriptorCheck} (issue #332): the plug-in descriptors of this repository match their
 * poms, apart from the drifts listed in {@code tools/plugin-check/descriptor-baseline.txt}.
 */
public class PluginDescriptorCheckTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	/** Fails on a new drift, and on a listed drift that was fixed (so the list is removed from, not kept). */
	@Test
	public void theRepositoryDescriptorsMatchTheirPoms() throws Exception {
		File root = new File(System.getProperty("basedir", ".")).getCanonicalFile();
		List<String> problems = PluginDescriptorCheck.check(root);
		List<String> known = PluginDescriptorCheck.readBaseline(new File(root, "tools/plugin-check/descriptor-baseline.txt"));
		List<String> fresh = new ArrayList<String>(problems);
		fresh.removeAll(known);
		List<String> fixed = new ArrayList<String>(known);
		fixed.removeAll(problems);
		assertEquals("new drifts (fix the plugin.xml, or the pom)", Collections.emptyList(), fresh);
		assertEquals("fixed drifts (delete them from descriptor-baseline.txt)", Collections.emptyList(), fixed);
	}

	/** An own plug-in at another version than its pom, and a copy of a core plug-in at an old version. */
	@Test
	public void reportsVersionAndStaleCopies() throws Exception {
		File root = repository("1.1.1-SNAPSHOT", "1.1.0", "1.0.0");
		assertEquals(Arrays.asList(
				"stale modules/m/plugins/unbbayes.io.NetIO/plugin.xml",
				"version modules/m/plugins/m/plugin.xml"), PluginDescriptorCheck.check(root));
	}

	/** A copy of the core plug-in is a stand-in pinned to the core version it was written for, so it is never stale (#475). */
	@Test
	public void aCopyOfTheCorePluginIsNotStale() throws Exception {
		File root = repository("1.1.1-SNAPSHOT", "1.1.1", "1.0.1");
		write(new File(root, "plugins/unbbayes.core/plugin.xml"), plugin(PluginDescriptorCheck.CORE_PLUGIN_ID, "9.0.0", null));
		write(new File(root, "modules/m/plugins/unbbayes.core/plugin.xml"), plugin(PluginDescriptorCheck.CORE_PLUGIN_ID, "4.37.57", null));
		assertEquals(Collections.emptyList(), PluginDescriptorCheck.check(root));
	}

	/** A release candidate's core pom has "-rc1", and its descriptor the release's number (#1438). */
	@Test
	public void theCoreDescriptorOfACandidateHasTheReleasesNumber() throws Exception {
		File root = repository("1.1.1-SNAPSHOT", "1.1.1", "1.0.1");
		write(new File(root, "pom.xml"), "<project><artifactId>unbbayes</artifactId><version>5.0.0-rc1</version></project>");
		File descriptor = new File(root, "plugins/unbbayes.core/plugin.xml");
		write(descriptor, plugin(PluginDescriptorCheck.CORE_PLUGIN_ID, "5.0.0", null));
		assertEquals(Collections.emptyList(), PluginDescriptorCheck.check(root));
		write(descriptor, plugin(PluginDescriptorCheck.CORE_PLUGIN_ID, "5.0.1", null));
		assertEquals(Arrays.asList("version plugins/unbbayes.core/plugin.xml"), PluginDescriptorCheck.check(root));
	}

	/** A pom whose version is a property cannot be compared, so the own plug-in's version is not reported. */
	@Test
	public void aPropertyVersionInThePomIsSkipped() throws Exception {
		File root = repository("${revision}", "1.1.1", "1.0.1");
		assertEquals(Collections.emptyList(), PluginDescriptorCheck.check(root));
	}

	/** A descriptor that declares an external entity still parses, and the entity is not read (hardening). */
	@Test
	public void doesNotResolveExternalEntities() throws Exception {
		File root = repository("1.1.1-SNAPSHOT", "1.1.1", "1.0.1");
		File secret = temp.newFile("secret.txt");
		write(secret, "SECRET");
		write(new File(root, "modules/m/plugins/m/plugin.xml"),
				"<?xml version=\"1.0\" ?>\n<!DOCTYPE plugin [<!ENTITY e SYSTEM \"" + secret.toURI() + "\">]>\n"
				+ "<plugin id=\"m\" version=\"1.1.1\"><!-- &e; --><runtime><library id=\"x\" path=\"m-1.1.1-SNAPSHOT.jar\" type=\"code\"/></runtime></plugin>");
		assertEquals(Collections.emptyList(), PluginDescriptorCheck.check(root));
	}

	@Test
	public void reportsAWrongJarName() throws Exception {
		File root = repository("1.1.1-SNAPSHOT", "1.1.1", "1.0.1");
		write(new File(root, "modules/m/plugins/m/plugin.xml"), plugin("m", "1.1.1", "m-1.1.0.jar"));
		assertEquals(Arrays.asList("jar modules/m/plugins/m/plugin.xml"), PluginDescriptorCheck.check(root));
	}

	@Test
	public void reportsDuplicateIds() throws Exception {
		File root = repository("1.1.1-SNAPSHOT", "1.1.1", "1.0.1");
		write(new File(root, "modules/m/plugins/NetIO2/plugin.xml"), plugin("unbbayes.io.NetIO", "1.0.1", null));
		assertEquals(Arrays.asList(
				"duplicate modules/m/plugins/NetIO2/plugin.xml",
				"duplicate modules/m/plugins/unbbayes.io.NetIO/plugin.xml"), PluginDescriptorCheck.check(root));
	}

	@Test
	public void acceptsConsistentDescriptors() throws Exception {
		assertEquals(Collections.emptyList(), PluginDescriptorCheck.check(repository("1.1.1-SNAPSHOT", "1.1.1", "1.0.1")));
	}

	/** A core with a NetIO plug-in at 1.0.1, and module "m" at the given pom version, with an own plug-in and a NetIO copy. */
	private File repository(String pomVersion, String ownVersion, String netIoCopyVersion) throws IOException {
		File root = temp.newFolder();
		write(new File(root, "pom.xml"), "<project><artifactId>core</artifactId><version>9.0.0-SNAPSHOT</version></project>");
		write(new File(root, "plugins/unbbayes.io.NetIO/plugin.xml"), plugin("unbbayes.io.NetIO", "1.0.1", null));
		write(new File(root, "modules/m/pom.xml"), "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><artifactId>m</artifactId><version>"
				+ pomVersion + "</version></project>");
		write(new File(root, "modules/m/plugins/m/plugin.xml"), plugin("m", ownVersion, "m-" + pomVersion + ".jar"));
		write(new File(root, "modules/m/plugins/unbbayes.io.NetIO/plugin.xml"), plugin("unbbayes.io.NetIO", netIoCopyVersion, null));
		return root;
	}

	private static String plugin(String id, String version, String jar) {
		return "<?xml version=\"1.0\" ?>\n<plugin id=\"" + id + "\" version=\"" + version + "\">"
				+ (jar == null ? "" : "<runtime><library id=\"x\" path=\"" + jar + "\" type=\"code\"/></runtime>") + "</plugin>";
	}

	private static void write(File file, String content) throws IOException {
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
	}
}
