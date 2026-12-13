package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Runs {@code tools/ci/test_ci_tools.py}, which checks the CI helpers that shard the {@code modules} job and
 * count the tests it ran (issue #1508): the shards must hold every module of modules/pom.xml exactly once,
 * so splitting the job loses no test. Skipped where python3 is not installed.
 */
public class CiToolsTest {

	@Test(timeout = 60000)
	public void theShardsHoldEveryModuleOnceAndTheCountsAdd() throws Exception {
		File script = new File(System.getProperty("basedir", System.getProperty("user.dir")), "tools/ci/test_ci_tools.py");
		Process p;
		try {
			p = new ProcessBuilder("python3", script.getPath()).redirectErrorStream(true).start();
		} catch (java.io.IOException noPython) {
			assumeTrue("python3 is not installed", false);
			return;
		}
		String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals("test_ci_tools.py output:\n" + output, 0, p.waitFor());
	}
}
