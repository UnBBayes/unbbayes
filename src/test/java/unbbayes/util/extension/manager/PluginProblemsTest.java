package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.util.extension.loader.TinyPlugins;

/**
 * #2367: a plug-in whose prerequisite is not installed used to be dropped without a message (MEBN Gibbs did not
 * appear in MEBN Options when the Monte Carlo sampling plug-in was missing). {@link UnBBayesPluginContextHolder#findPluginProblems()}
 * now names it.
 */
@RunWith(Parameterized.class)
public class PluginProblemsTest {

	/** Each test runs with JPF's loader and with ours (#2395). */
	@Parameters(name = "{0}")
	public static Object[] loaders() {
		return new Object[] { "jpf", "own" };
	}

	@Parameter
	public String pluginLoader;

	@Before
	public void chooseTheLoader() {
		TinyPlugins.use(pluginLoader);
	}

	@After
	public void leaveTheLoader() {
		TinyPlugins.reset();
	}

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

	/** Runs {@code publishPlugins()} on the holder and returns what it printed on the standard error. */
	private String publishCapturingErr(UnBBayesPluginContextHolder holder) throws IOException {
		PrintStream original = System.err;
		ByteArrayOutputStream err = new ByteArrayOutputStream();
		System.setErr(new PrintStream(err, true, "UTF-8"));
		try {
			holder.publishPlugins();
		} finally {
			System.setErr(original);
		}
		return new String(err.toByteArray(), StandardCharsets.UTF_8);
	}

	/** How many times {@code text} occurs in {@code in}. */
	private static int count(String in, String text) {
		int n = 0;
		for (int i = in.indexOf(text); i >= 0; i = in.indexOf(text, i + 1)) {
			n++;
		}
		return n;
	}

	/**
	 * #2377: a plug-in reload finds the same problem again; it is printed once per session, and the GUI gets it once.
	 */
	@Test
	public void aReloadReportsEachProblemOnce() throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.sampling.gibbs", "test.sampling.montecarlo");
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());

		String first = publishCapturingErr(holder);
		assertEquals(first, 1, count(first, "[WARNING] the plug-in test.sampling.gibbs"));
		List<String> shown = holder.takeUnshownPluginProblems();
		assertEquals(shown.toString(), 1, shown.size());
		assertTrue(shown.get(0).contains("test.sampling.montecarlo"));

		String reload = publishCapturingErr(holder); // what Plugins > Reload does
		assertEquals(reload, 0, count(reload, "[WARNING] the plug-in test.sampling.gibbs"));
		assertEquals(Collections.emptyList(), holder.takeUnshownPluginProblems());
		assertEquals("the problem is still there", 1, holder.findPluginProblems().size());
	}

	/** #2377: a problem that appears only at a reload (a new ZIP with a missing prerequisite) is reported then, alone. */
	@Test
	public void aNewProblemAtAReloadIsReportedAlone() throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.sampling.gibbs", "test.sampling.montecarlo");
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		publishCapturingErr(holder);
		holder.takeUnshownPluginProblems();

		plugin(plugins, "test.prm", "test.database"); // the user unzips another plug-in, then reloads
		String reload = publishCapturingErr(holder);
		assertEquals(reload, 1, count(reload, "[WARNING] the plug-in test.prm"));
		assertEquals(reload, 0, count(reload, "[WARNING] the plug-in test.sampling.gibbs"));
		List<String> shown = holder.takeUnshownPluginProblems();
		assertEquals(shown.toString(), 1, shown.size());
		assertTrue(shown.get(0).contains("test.database"));
	}

	/** #2866: a plug-in that needs an unusable plug-in is named too, at any depth; one with no such need is not. */
	@Test
	public void thePluginsThatNeedAnUnusableOneAreNamed() throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.sampling.gibbs", "test.sampling.montecarlo"); // Monte Carlo is not installed
		plugin(plugins, "test.mebn.gibbs", "test.sampling.gibbs");
		plugin(plugins, "test.report", "test.mebn.gibbs");
		plugin(plugins, "test.other");
		List<String> problems = holderFor(plugins).findPluginProblems();
		assertEquals(problems.toString(), 3, problems.size());
		assertTrue(problems.toString(), problems.stream().anyMatch(p -> p.startsWith("the plug-in test.mebn.gibbs ")
				&& p.contains("it needs the plug-in test.sampling.gibbs, which cannot be used either")));
		assertTrue(problems.toString(), problems.stream().anyMatch(p -> p.startsWith("the plug-in test.report ")
				&& p.contains("it needs the plug-in test.mebn.gibbs, which cannot be used either")));
	}

	/** The only problem found in a folder with a plug-in {@code test.old} 1.0.0 and one that needs it as given. */
	private String problemWithVersion(String version) throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.old"); // version 1.0.0
		plugin(plugins, "test.user", "test.old\" plugin-version=\"" + version);
		List<String> problems = holderFor(plugins).findPluginProblems();
		assertEquals(problems.toString(), 1, problems.size());
		return problems.get(0);
	}

	/** #2866: the plug-in it needs is installed, but too old: both versions are named, and what to replace. */
	@Test
	public void anOlderInstalledPrerequisiteIsNamedWithBothVersions() throws IOException {
		assertEquals("the plug-in test.user cannot be used and will not appear in UnBBayes: it needs version 2.0.0 or newer "
				+ "of the plug-in test.old, and version 1.0.0 is installed. Install the newer ZIP of test.old in its place.",
				problemWithVersion("2.0.0\" match=\"greater-or-equal"));
	}

	/** #2866: with an exact match, "or newer" would be wrong. */
	@Test
	public void anExactVersionIsNotCalledOrNewer() throws IOException {
		String problem = problemWithVersion("2.0.0\" match=\"equal");
		assertTrue(problem, problem.contains("it needs version 2.0.0 of the plug-in test.old, and version 1.0.0 is installed"));
	}

	/** #2866: without a match rule, a newer major version does not fit either; it is the other plug-in that must change. */
	@Test
	public void aNewerInstalledPrerequisiteIsNotCalledTooOld() throws IOException {
		String problem = problemWithVersion("0.9.0");
		assertTrue(problem, problem.endsWith("it was made for version 0.9.0 of the plug-in test.old, and version 1.0.0 is "
				+ "installed. Install a version of this plug-in made for it."));
	}

	/** The only problem of a plug-in that needs the core as given, beside a 4.x core. From 5 on: RefusedPluginTest. */
	private String problemWithCore(String version) throws IOException {
		File plugins = tmp.newFolder("plugins");
		File core = new File(plugins, "unbbayes.core");
		core.mkdirs();
		String descriptor = new String(Files.readAllBytes(new File("plugins/unbbayes.core/plugin.xml").toPath()), StandardCharsets.UTF_8);
		Files.write(new File(core, "plugin.xml").toPath(), descriptor.replaceFirst(
				"(id=\"unbbayes.util.extension.core\"\\s+version=)\"[^\"]*\"", "$1\"4.55.0\"").getBytes(StandardCharsets.UTF_8));
		plugin(plugins, "test.user", "unbbayes.util.extension.core\" plugin-version=\"" + version);
		List<String> problems = holderFor(plugins).findPluginProblems();
		assertEquals(problems.toString(), 1, problems.size());
		return problems.get(0);
	}

	/** #2866: a plug-in for a newer UnBBayes: there is no ZIP to add, the user updates UnBBayes. */
	@Test
	public void aPluginForANewerCoreSaysToUpdateUnBBayes() throws IOException {
		String problem = problemWithCore("99.0.0\" match=\"greater-or-equal");
		assertTrue(problem, problem.matches(".*: it needs UnBBayes 99\\.0\\.0 or newer, and this is UnBBayes "
				+ "\\d+\\.\\d+\\.\\d+\\. Update UnBBayes\\."));
		assertTrue(problem, !problem.contains("ZIP") && !problem.contains("extension.core"));
	}

	/** #2866: a plug-in for an older major version of UnBBayes: updating UnBBayes would not help. */
	@Test
	public void aPluginForAnOlderCoreSaysToChangeThePlugin() throws IOException {
		String problem = problemWithCore("3.0.0");
		assertTrue(problem, problem.contains("it was made for UnBBayes 3.0.0, and this is UnBBayes "));
		assertTrue(problem, problem.endsWith("Install a version of the plug-in made for this UnBBayes."));
	}

	/**
	 * #2866: a plug-in that can do without the missing one (an optional prerequisite) is not named. Our own loader (#2395)
	 * refuses optional imports, so there it is named, with that reason.
	 */
	@Test
	public void anOptionalPrerequisiteIsNoProblem() throws IOException {
		File plugins = tmp.newFolder("plugins");
		plugin(plugins, "test.sampling.gibbs", "test.sampling.montecarlo");
		plugin(plugins, "test.mebn", "test.sampling.gibbs\" optional=\"true");
		List<String> problems = holderFor(plugins).findPluginProblems();
		boolean own = "own".equals(pluginLoader);
		assertEquals(problems.toString(), own ? 2 : 1, problems.size());
		assertTrue(problems.toString(), problems.stream().anyMatch(p -> p.startsWith("the plug-in test.sampling.gibbs ")));
		assertEquals(problems.toString(), own, problems.stream().anyMatch(p -> p.startsWith("the plug-in test.mebn ")
				&& p.contains("optional=\"true\"")));
	}

	/** A fresh holder has nothing to show. */
	@Test
	public void nothingToShowBeforePublishing() {
		assertEquals(Collections.emptyList(), new UnBBayesPluginContextHolder().takeUnshownPluginProblems());
	}
}
