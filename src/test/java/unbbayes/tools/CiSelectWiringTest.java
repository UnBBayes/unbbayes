package unbbayes.tools;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * Phase 3b of #1508: the Build workflow's {@code select} job (tools/ci/select_jobs.py) decides which heavy
 * jobs a change needs. The TL's bar: never a workflow-level {@code paths:} filter (a required check must
 * always report), skipped jobs keep their check names, and anything unknown or uncertain runs everything.
 */
public class CiSelectWiringTest {

	private static String build() throws Exception {
		File root = new File(System.getProperty("basedir", System.getProperty("user.dir")));
		return new String(Files.readAllBytes(new File(root, ".github/workflows/build.yml").toPath()), StandardCharsets.UTF_8);
	}

	/** No path filter anywhere in the triggers: a skipped workflow would leave required checks pending. */
	@Test
	public void noWorkflowLevelPathFilter() throws Exception {
		String yml = build();
		String on = yml.substring(yml.indexOf("\non:\n"), yml.indexOf("\npermissions:"));
		assertFalse(on, on.contains("paths:") || on.contains("paths-ignore:"));
	}

	/** Each selectable job reads its select output with != 'false', so a failed select runs everything. */
	@Test
	public void selectableJobsFailSafe() throws Exception {
		String yml = build().replaceAll("\\s+", " ");
		for (String out : new String[] { "newer_java", "launchers", "learning_macos", "modules" }) {
			assertTrue(out, yml.contains("needs.select.outputs." + out + " != 'false'"));
			assertFalse("never == 'true': a failed select would skip the job", yml.contains("needs.select.outputs." + out + " == 'true'"));
		}
		assertTrue("a failed select must not skip the job silently", yml.contains("!cancelled() &&"));
	}

	/** The select job exists, runs for every pull request (not for a push, #1610), and passes the event and ref so main, release/* and tags run everything. */
	@Test
	public void selectJobPassesEventAndRef() throws Exception {
		String yml = build();
		String sel = yml.substring(yml.indexOf("\n  select:\n"), yml.indexOf("\n  build:\n"));
		assertTrue("select runs only for a pull request; a push runs everything without it (#1610)",
				sel.contains("\n    if: github.event_name == 'pull_request'\n"));
		assertTrue(sel.contains("select_jobs.py --event \"$EVENT\" --ref \"$REF\""));
		assertTrue(sel.contains("--github-output \"$GITHUB_OUTPUT\""));
		assertTrue("build, headless and plugins stay unconditional", !yml.contains("needs.select.outputs.build")
				&& !yml.contains("needs.select.outputs.headless") && !yml.contains("needs.select.outputs.plugins"));
	}
}
