package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * The test workflows give every run on main and release/* its own concurrency group (issue #1508). A group
 * holds one running and one pending run, and a newer push replaces the pending one: with one group per
 * ref, 4 of the last 8 builds of main were cancelled and those merges were never tested on their own. The
 * run id in the group keeps every run; pull requests and other branches still share one group per PR or
 * ref, so a newer push cancels the stale run.
 */
public class CiConcurrencyTest {

	private static final String[] TEST_WORKFLOWS = { "build", "mcp-tests", "web", "python" };

	private static String read(String name) throws Exception {
		File root = new File(System.getProperty("basedir", System.getProperty("user.dir")));
		return new String(Files.readAllBytes(new File(root, ".github/workflows/" + name + ".yml").toPath()), StandardCharsets.UTF_8);
	}

	/** Each test workflow keys main and release/* runs by run id, and still cancels stale runs elsewhere. */
	@Test
	public void mainAndReleaseRunsAreNeverReplacedByANewerPush() throws Exception {
		for (String name : TEST_WORKFLOWS) {
			String yml = read(name);
			String group = yml.substring(yml.indexOf("\nconcurrency:"));
			group = group.substring(0, group.indexOf("\n\n"));
			assertTrue(name + ": main and release/* must be grouped by run id\n" + group,
					group.contains("github.ref == 'refs/heads/main'") && group.contains("startsWith(github.ref, 'refs/heads/release/')")
							&& group.contains("github.run_id"));
			assertTrue(name + ": a pull request still has one group per number", group.contains("github.event.pull_request.number"));
			assertTrue(name + ": stale runs of other branches are still cancelled", group.contains("cancel-in-progress: ${{ github.ref != 'refs/heads/main' }}"));
			assertEquals(name + ": exactly one concurrency block", yml.indexOf("\nconcurrency:"), yml.lastIndexOf("\nconcurrency:"));
		}
	}
}
