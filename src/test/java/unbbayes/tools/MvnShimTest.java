package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Runs {@code tools/ci/test-mvn-shim.sh}, which checks the CI retry shim {@code tools/ci/mvn}
 * against a fake Maven (issue #1242): a download failure (HTTP 429) is retried, a build or test
 * failure is not, and stdout passes through unchanged. Skipped on Windows, where CI does not use
 * the shim either.
 */
public class MvnShimTest {

	@Test(timeout = 60000)
	public void theShimRetriesDownloadsButNotBuildFailures() throws Exception {
		assumeFalse("the shim is for bash on Linux and macOS", System.getProperty("os.name").toLowerCase().contains("win"));
		File script = new File(System.getProperty("basedir", System.getProperty("user.dir")), "tools/ci/test-mvn-shim.sh");
		Process p = new ProcessBuilder("bash", script.getPath()).redirectErrorStream(true).start();
		String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals("test-mvn-shim.sh output:\n" + output, 0, p.waitFor());
	}
}
