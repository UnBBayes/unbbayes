package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Guards the CI wiring of issue #1245 without running Actions: every job that sets up Maven also
 * saves its cache at the end under the same scope (so main keeps its downloads even when a test
 * step fails), {@code newer-java} has a scope of its own, and the assembly plugin is always called
 * by its full name (the {@code assembly:} prefix lookup in Maven Central's metadata failed under
 * load).
 */
public class CiCacheWiringTest {

	private static final File ROOT = new File(System.getProperty("basedir", System.getProperty("user.dir")));

	private static String read(String path) throws Exception {
		File f = new File(ROOT, path);
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
	}

	/** Each {@code maven-setup} use has a {@code maven-cache-save} with the same scope, run with always(). */
	@Test
	public void everyJobSavesTheCacheItSetUp() throws Exception {
		Pattern setup = Pattern.compile("maven-setup\\s*\\n\\s*with:\\s*\\n(?:\\s+[a-z-]+: .*\\n)*?\\s+scope: (\\S+)");
		Pattern save = Pattern.compile("if: always\\(\\)\\s*\\n\\s*uses: \\./\\.github/actions/maven-cache-save\\s*\\n\\s*with:\\s*\\n\\s+scope: (\\S+)\\n(?:\\s+#.*\\n)*\\s+complete: \\$\\{\\{ (job\\.status|steps\\.install\\.outcome) == 'success' \\}\\}");
		int checked = 0;
		for (String wf : new File(ROOT, ".github/workflows").list()) {
			if (!wf.endsWith(".yml")) {
				continue;
			}
			String text = read(".github/workflows/" + wf);
			if (wf.equals("build.yml")) {
				// save-core (#3627) only builds the core without tests: its repository lacks what the tests download, so it must not take the exact key
				int from = text.indexOf("\n  save-core:\n");
				int to = text.indexOf("\n  nightly-report:\n");
				assertTrue("save-core is there", from > 0 && to > from);
				assertFalse("save-core leaves the Maven cache to the others", text.substring(from, to).contains("maven-cache-save"));
				text = text.substring(0, from) + text.substring(to);
			}
			java.util.List<String> setups = new java.util.ArrayList<String>();
			Matcher m = setup.matcher(text);
			while (m.find()) {
				setups.add(m.group(1));
			}
			java.util.List<String> saves = new java.util.ArrayList<String>();
			m = save.matcher(text);
			while (m.find()) {
				saves.add(m.group(1));
			}
			assertEquals(wf + ": one save step per maven-setup, same scopes in the same order", setups, saves);
			checked += setups.size();
		}
		assertTrue("found the Maven jobs", checked >= 8);
	}

	/** newer-java also runs the plug-in check, so it must not share the core cache. */
	@Test
	public void newerJavaHasItsOwnScope() throws Exception {
		String build = read(".github/workflows/build.yml");
		int at = build.indexOf("  newer-java:");
		int scope = build.indexOf("scope: ", at);
		assertTrue(build.substring(scope, scope + 30), build.startsWith("scope: newer-java", scope));
	}

	/**
	 * A failed run may hold a partial repository (e.g. a 429 during the install), so it must never
	 * take the exact pom-hash key: it saves under a -partial-<run id> key, and only a complete run
	 * (job.status, or the install step's outcome for the report-only modules job) saves the exact one (#1252).
	 */
	@Test
	public void aFailedRunNeverTakesTheExactKey() throws Exception {
		String save = read(".github/actions/maven-cache-save/action.yml");
		int complete = save.indexOf("(save, complete run)");
		int partial = save.indexOf("(save, partial run)");
		assertTrue(complete > 0 && partial > complete);
		String completeStep = save.substring(complete, partial);
		String partialStep = save.substring(partial);
		assertTrue(completeStep.contains("inputs.complete == 'true'"));
		assertFalse("exact key only for complete runs", completeStep.contains("-partial-"));
		assertTrue(partialStep.contains("inputs.complete != 'true'"));
		assertTrue(partialStep.contains("-partial-${{ github.run_id }}"));
		// the report-only modules job judges completeness by its install step, not by its tests
		String build = read(".github/workflows/build.yml");
		assertTrue(build.contains("id: install"));
		assertTrue(build.contains("complete: ${{ steps.install.outcome == 'success' }}"));
	}

	/** Only main saves, and only when the exact key was not already in the cache. */
	@Test
	public void onlyMainSavesAndOnlyOnAMiss() throws Exception {
		String save = read(".github/actions/maven-cache-save/action.yml");
		assertTrue(save.contains("github.ref == 'refs/heads/main'"));
		assertTrue(save.contains("env.M2_CACHE_HIT != 'true'"));
		String setup = read(".github/actions/maven-setup/action.yml");
		assertFalse("setup restores only", setup.contains("uses: actions/cache@v4"));
	}

	/** No bare {@code assembly:single}: it needs the prefix lookup. */
	@Test
	public void assemblyPluginIsCalledByItsFullName() throws Exception {
		String full = "org.apache.maven.plugins:maven-assembly-plugin:single";
		for (String path : new String[] { ".github/workflows/build.yml", "tools/plugin-check/check-plugins.sh" }) {
			String text = read(path);
			assertTrue(path, text.contains(full));
			// every command-line use (not the explanatory comment) is the full name
			for (String line : text.split("\n")) {
				if (line.contains("assembly:single") && !line.trim().startsWith("#")) {
					assertTrue(path + ": " + line, line.contains(full));
				}
			}
		}
	}
}
