package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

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
}
