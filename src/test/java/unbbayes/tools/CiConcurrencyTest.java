package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * Concurrency of the test workflows on main, release/* and pull requests (issues #1508 and #1614).
 * <p>
 * mcp-tests, web and python give every run on main and release/* its own concurrency group (#1508). A group
 * holds one running and one pending run, and a newer push replaces the pending one: with one group per
 * ref, 4 of the last 8 builds of main were cancelled and those merges were never tested on their own. The
 * run id in the group keeps every run; pull requests and other branches still share one group per PR or
 * ref, so a newer push cancels the stale run.
 * <p>
 * Build is the heavy one (about 17 jobs), so on main it shares one group that is never cancelled (#1614):
 * one running and one pending, and a newer push replaces the pending run. A burst of merges then holds at
 * most two main Builds. Every commit reaching main has already passed its PR's checks, and a red main run
 * is bisected over the replaced commits. release/* keeps one group per run, because every release commit
 * needs its own evidence.
 */
public class CiConcurrencyTest {

	private static final String[] TEST_WORKFLOWS = { "mcp-tests", "web", "python" };

	/** The {@code concurrency:} block of Build. */
	private static final String BUILD_GROUP = "  group: ${{ github.workflow }}-${{ github.event.pull_request.number"
			+ " || (github.event_name == 'schedule' && 'nightly')" // the nightly run never replaces or waits behind a push (#1613)
			+ " || (github.ref == 'refs/heads/main' && 'main')"
			+ " || (startsWith(github.ref, 'refs/heads/release/') && github.run_id) || github.ref }}\n"
			+ "  cancel-in-progress: ${{ github.ref != 'refs/heads/main' }}";

	private static String read(String name) throws Exception {
		File root = new File(System.getProperty("basedir", System.getProperty("user.dir")));
		return new String(Files.readAllBytes(new File(root, ".github/workflows/" + name + ".yml").toPath()), StandardCharsets.UTF_8);
	}

	/** The workflow's {@code concurrency:} block, up to the blank line after it. */
	private static String concurrency(String yml) {
		String block = yml.substring(yml.indexOf("\nconcurrency:"));
		return block.substring(0, block.indexOf("\n\n"));
	}

	/**
	 * Build: a pull request keeps one group per number (a newer push cancels the stale run); main shares
	 * "Build-main", never cancelled, so GitHub keeps one running and one pending; release/* and tags are
	 * unchanged (one group per run, one per tag).
	 */
	@Test
	public void buildOnMainKeepsOneRunningAndOnePending() throws Exception {
		String yml = read("build");
		assertEquals("one concurrency block", yml.indexOf("\nconcurrency:"), yml.lastIndexOf("\nconcurrency:"));
		// Pinned whole: the order matters (main is tested before release/*, so a main push never falls
		// through to the run id), and cancel-in-progress stays false on main only.
		assertEquals("\nconcurrency:\n" + BUILD_GROUP, concurrency(yml));
	}

	/** Each of mcp-tests, web and python keys main and release/* runs by run id, and still cancels stale runs elsewhere. */
	@Test
	public void mainAndReleaseRunsAreNeverReplacedByANewerPush() throws Exception {
		for (String name : TEST_WORKFLOWS) {
			String yml = read(name);
			String group = concurrency(yml);
			assertTrue(name + ": main and release/* must be grouped by run id\n" + group,
					group.contains("github.ref == 'refs/heads/main'") && group.contains("startsWith(github.ref, 'refs/heads/release/')")
							&& group.contains("github.run_id"));
			assertTrue(name + ": a pull request still has one group per number", group.contains("github.event.pull_request.number"));
			assertTrue(name + ": stale runs of other branches are still cancelled", group.contains("cancel-in-progress: ${{ github.ref != 'refs/heads/main' }}"));
			assertEquals(name + ": exactly one concurrency block", yml.indexOf("\nconcurrency:"), yml.lastIndexOf("\nconcurrency:"));
		}
	}
}
