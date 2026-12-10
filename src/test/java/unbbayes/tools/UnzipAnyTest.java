package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Runs {@code tools/ci/test-unzip-any.sh}, which checks the CI helper {@code tools/ci/unzip-any.sh}
 * (issue #1279): it unpacks with {@code unzip} when the runner has it, falls back to {@code jar}
 * when it doesn't (as on GitHub's Windows images), and fails with a clear message when it finds no
 * tool. Skipped on Windows, where the test's PATH tricks (symbolic links) don't work; the launcher
 * job on {@code windows-latest} exercises the helper there.
 */
public class UnzipAnyTest {

	@Test(timeout = 60000)
	public void theHelperFallsBackWhenUnzipIsMissing() throws Exception {
		assumeFalse("the test builds a PATH from symbolic links", System.getProperty("os.name").toLowerCase().contains("win"));
		File script = new File(System.getProperty("basedir", System.getProperty("user.dir")), "tools/ci/test-unzip-any.sh");
		Process p = new ProcessBuilder("bash", script.getPath()).redirectErrorStream(true).start();
		String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals("test-unzip-any.sh output:\n" + output, 0, p.waitFor());
	}
}
