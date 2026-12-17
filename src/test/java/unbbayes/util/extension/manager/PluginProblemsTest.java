package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * #2367: a plug-in whose prerequisite is not installed used to be dropped without a message (MEBN Gibbs did not
 * appear in MEBN Options when the Monte Carlo sampling plug-in was missing). {@link UnBBayesPluginContextHolder#findPluginProblems()}
 * now names it.
 */
public class PluginProblemsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Writes {@code <plugins>/<id>/plugin.xml} with the given prerequisite ids (empty for none). */
	private void plugin(File plugins, String id, String... requires) throws IOException {
		File dir = new File(plugins, id);
		dir.mkdirs();
		StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"1.0.0\">\n");
		if (requires.length > 0) {
			xml.append("<requires>\n");
			for (String r : requires) {
				xml.append("<import plugin-id=\"").append(r).append("\"/>\n");
			}
			xml.append("</requires>\n");
		}
		xml.append("</plugin>\n");
		Files.write(new File(dir, "plugin.xml").toPath(), xml.toString().getBytes(StandardCharsets.UTF_8));
	}

	private UnBBayesPluginContextHolder holderFor(File plugins) throws IOException {
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.publishPlugins();
		return holder;
	}

	@Test
	public void aMissingPrerequisiteIsNamed() throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.sampling.gibbs", "test.sampling.montecarlo"); // the Monte Carlo plug-in is not installed
		plugin(plugins, "test.mebn.gibbs", "test.sampling.gibbs");
		List<String> problems = holderFor(plugins).findPluginProblems();
		assertTrue(problems.toString(), problems.stream().anyMatch(p -> p.contains("test.sampling.gibbs")
				&& p.contains("test.sampling.montecarlo") && p.contains("Install the ZIP")));
	}

	@Test
	public void completePluginsReportNothing() throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.sampling.montecarlo");
		plugin(plugins, "test.sampling.gibbs", "test.sampling.montecarlo");
		assertEquals(0, holderFor(plugins).findPluginProblems().size());
	}
}
