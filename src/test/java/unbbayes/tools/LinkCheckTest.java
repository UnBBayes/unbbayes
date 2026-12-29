package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Runs {@code tools/plugin-check/test-check-released-core.sh}: the check that plug-in ZIPs link against a released core
 * must find a missing class, method, field or library, and pass a plug-in that has all it names (issue #2335).
 * Skipped where bash is not installed.
 */
public class LinkCheckTest {

	@Test(timeout = 240000)
	public void itFindsWhatAReleasedCoreLacks() throws Exception {
		File script = new File(System.getProperty("basedir", System.getProperty("user.dir")),
				"tools/plugin-check/test-check-released-core.sh");
		ProcessBuilder builder = new ProcessBuilder("bash", script.getPath()).redirectErrorStream(true);
		// the java, javac and jar of the JDK that runs the tests
		builder.environment().put("PATH", System.getProperty("java.home") + File.separator + "bin" + File.pathSeparator
				+ System.getenv("PATH"));
		Process p;
		try {
			p = builder.start();
		} catch (java.io.IOException noBash) {
			assumeTrue("bash is not installed", false);
			return;
		}
		String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals("test-check-released-core.sh output:\n" + output, 0, p.waitFor());
	}
}
