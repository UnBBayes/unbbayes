package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Runs {@code tools/ci/test_select_jobs.py}, the tests of {@code tools/ci/select_jobs.py} (issue #1508,
 * phase 3a): which jobs of the Build workflow a change needs. One test per rule of the review bar: unknown
 * paths, build files and core sources run everything, docs-only skips only the heavy jobs, a module's
 * tests are skipped only if neither it nor anything it needs changed, and main, release branches and tags
 * always run the full suite. Skipped where python3 is not installed.
 */
public class SelectJobsTest {

	@Test(timeout = 120000)
	public void theJobSelectionFollowsTheReviewBar() throws Exception {
		File script = new File(System.getProperty("basedir", System.getProperty("user.dir")), "tools/ci/test_select_jobs.py");
		Process p;
		try {
			p = new ProcessBuilder("python3", script.getPath()).redirectErrorStream(true).start();
		} catch (java.io.IOException noPython) {
			assumeTrue("python3 is not installed", false);
			return;
		}
		String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals("test_select_jobs.py output:\n" + output, 0, p.waitFor());
	}
}
