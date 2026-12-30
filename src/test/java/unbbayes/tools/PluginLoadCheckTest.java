package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Tests of {@link PluginLoadCheck} (issue #409). The check itself runs against unpacked downloads in
 * {@code tools/plugin-check/check-plugins.sh}; here it runs on the plug-ins this repository ships.
 */
public class PluginLoadCheckTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	/** The bundled plug-ins (file formats and the core's extension points) all load. */
	@Test
	public void theBundledPluginsLoad() throws Exception {
		File plugins = new File(System.getProperty("basedir", "."), "plugins");
		Set<String> ids = PluginLoadCheck.declaredIds(Collections.singletonList(plugins));
		assertTrue("ids found: " + ids, ids.contains("unbbayes.io.NetIO") && ids.contains("unbbayes.util.extension.core"));
		String previous = System.getProperty("unbbayes.home");
		System.setProperty("unbbayes.home", plugins.getParentFile().getAbsolutePath());
		try {
			assertEquals("problems", Collections.emptyList(), PluginLoadCheck.check(ids));
		} finally {
			if (previous == null) {
				System.clearProperty("unbbayes.home");
			} else {
				System.setProperty("unbbayes.home", previous);
			}
		}
	}

	/** #2395: every difference between two loaders' reports is printed with the plug-in, the name and both places. */
	@Test
	public void differencesBetweenTwoLoadersAreNamed() {
		Map<String, String> jpf = new LinkedHashMap<String, String>();
		jpf.put("class\tt.a\tx.Same", "<download>/plugins/t.a/a.jar");
		jpf.put("getResource\tt.a\tdata.txt", "<download>/plugins/t.a/data.txt");
		jpf.put("plugin\tt.b\t1.0.0", "starts");
		Map<String, String> own = new LinkedHashMap<String, String>(jpf);
		assertEquals(Collections.emptyList(), PluginLoadCheck.differences("jpf", jpf, "own", own));

		own.put("class\tt.a\tx.Same", "<download>/plugins/t.b/b.jar");
		own.remove("plugin\tt.b\t1.0.0");
		assertEquals(Arrays.asList(
				"plug-in t.a, class x.Same: loader jpf gives <download>/plugins/t.a/a.jar; loader own gives <download>/plugins/t.b/b.jar",
				"plug-in t.b, plugin 1.0.0: loader jpf gives starts; loader own gives (not asked)"),
				PluginLoadCheck.differences("jpf", jpf, "own", own));
	}

	/** The files of a folder and of a jar, which are what a plug-in can see there. */
	@Test
	public void namesOfFolderAndJar() throws Exception {
		File folder = temp.newFolder("lib");
		new File(folder, "a/b").mkdirs();
		Files.write(new File(folder, "a/b/C.class").toPath(), new byte[0]);
		File jar = temp.newFile("x.jar");
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar.toPath()))) {
			out.putNextEntry(new JarEntry("d/e.txt"));
			out.closeEntry();
		}
		assertEquals(Collections.singleton("a/b/C.class"), PluginLoadCheck.names(folder.toURI().toURL()));
		assertEquals(Collections.singleton("d/e.txt"), PluginLoadCheck.names(jar.toURI().toURL()));
		assertEquals(Collections.emptySet(), PluginLoadCheck.names(new File(folder, "none.jar").toURI().toURL()));
	}

	/** #4732: a plug-in that is missing comes with the manager's state. */
	@Test
	public void theManagersStateNamesWhatItHas() throws Exception {
		List<String> state = PluginLoadCheck.state(UnBBayesPluginContextHolder.newInstance());
		assertTrue(state.toString(), state.get(0).startsWith("state: manager "));
	}

	/** Ids are read from every plugin.xml under the folders, whatever attributes come first. */
	@Test
	public void declaredIdsReadEveryDescriptor() throws Exception {
		File a = temp.newFolder("a", "unbbayes.prs.x-1.0");
		File b = temp.newFolder("b", "unbbayes.io.y");
		Files.write(new File(a, "plugin.xml").toPath(),
				"<?xml version=\"1.0\"?>\n<plugin version=\"1.0\" id=\"unbbayes.prs.x\">\n</plugin>".getBytes(StandardCharsets.UTF_8));
		Files.write(new File(b, "plugin.xml").toPath(),
				"<plugin id=\"unbbayes.io.y\" version=\"2\"/>".getBytes(StandardCharsets.UTF_8));
		assertEquals(Arrays.asList("unbbayes.prs.x", "unbbayes.io.y"),
				Arrays.asList(PluginLoadCheck.declaredIds(Arrays.asList(a.getParentFile(), b.getParentFile())).toArray()));
	}

	/** A library that plugin.xml names but the installed plug-in lacks is reported; one that exists is not (#585). */
	@Test
	public void missingLibraryIsReported() throws Exception {
		File plugin = temp.newFolder("unbbayes.x-1.0");
		File lib = new File(plugin, "lib");
		lib.mkdirs();
		File shipped = new File(lib, "shipped-1.1.jar");
		Files.write(shipped.toPath(), new byte[0]);

		assertNull(PluginLoadCheck.missingLibrary("unbbayes.x", "lib/shipped-1.1.jar", shipped.toURI().toURL()));
		assertNull("a folder library", PluginLoadCheck.missingLibrary("unbbayes.x", "lib/", lib.toURI().toURL()));
		String problem = PluginLoadCheck.missingLibrary("unbbayes.x", "lib/shipped-1.0.jar",
				new File(lib, "shipped-1.0.jar").toURI().toURL());
		assertTrue(problem, problem.startsWith("unbbayes.x: library lib/shipped-1.0.jar is not in the plug-in"));
		assertNull("a missing folder only adds nothing to the class path",
				PluginLoadCheck.missingLibrary("unbbayes.x", "icons/", new File(plugin, "icons").toURI().toURL()));
		assertTrue("unresolved", PluginLoadCheck.missingLibrary("unbbayes.x", "lib/a.jar", null).contains("cannot be resolved"));
		assertNull("not a file: location", PluginLoadCheck.missingLibrary("unbbayes.x", "lib/a.jar",
				new java.net.URL("jar:file:/nowhere.zip!/lib/a.jar")));
	}
}
