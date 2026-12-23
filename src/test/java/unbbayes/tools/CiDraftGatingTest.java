package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * "Full CI only on ready pull requests" (issue #1508, decided by the TL): a draft PR runs only the cheap
 * part of the Build workflow (the core compiles and packages), a PR that is marked ready for review runs
 * everything, and main, release branches and tags always run everything. The tests read the workflow
 * text, because the guard is an expression only GitHub evaluates; {@link #runs} restates it, so the table
 * below pins what each event must do, and the text checks pin that the workflow says exactly that.
 */
public class CiDraftGatingTest {

	/** The guard of every job except {@code build}, as it is written in the workflow. */
	private static final String HEAVY_GUARD = "github.event_name != 'pull_request' || github.event.pull_request.draft == false";

	private static String build() throws Exception {
		File root = new File(System.getProperty("basedir", System.getProperty("user.dir")));
		return new String(Files.readAllBytes(new File(root, ".github/workflows/build.yml").toPath()), StandardCharsets.UTF_8);
	}

	/** The guard above, evaluated for an event and a draft flag. */
	private static boolean runs(String event, boolean draft) {
		return !event.equals("pull_request") || !draft;
	}

	/** The jobs and their guards: the text after "  name:" up to the next job. */
	private static List<String[]> jobs(String yml) {
		List<String[]> jobs = new ArrayList<String[]>();
		String body = yml.substring(yml.indexOf("\njobs:\n") + 6);
		Matcher m = Pattern.compile("(?m)^  ([a-z-]+):\\s*$").matcher(body);
		List<int[]> at = new ArrayList<int[]>();
		List<String> names = new ArrayList<String>();
		while (m.find()) {
			names.add(m.group(1));
			at.add(new int[] { m.start(), m.end() });
		}
		for (int i = 0; i < names.size(); i++) {
			int end = i + 1 < names.size() ? at.get(i + 1)[0] : body.length();
			jobs.add(new String[] { names.get(i), body.substring(at.get(i)[1], end) });
		}
		return jobs;
	}

	/** What a draft, a ready PR and a push each run. */
	@Test
	public void aDraftSkipsTheHeavyJobsAndReadyForReviewRunsThem() {
		assertFalse("a draft PR skips the heavy jobs", runs("pull_request", true));
		assertTrue("a ready PR runs them", runs("pull_request", false));
		assertTrue("main, release branches and tags (push) run them", runs("push", false));
	}

	/** Every job but {@code build} carries the guard; {@code build} always runs, and only its tests wait. */
	@Test
	public void everyJobButBuildIsGuardedAndBuildOnlyWaitsWithItsTests() throws Exception {
		String yml = build();
		int guarded = 0;
		for (String[] job : jobs(yml)) {
			String name = job[0];
			String text = job[1].replaceAll("\\s+", " ");
			if (name.equals("select")) {
				continue; // always runs, even on a draft: it only reads the diff
			}
			if (name.equals("nightly-report")) {
				continue; // only for the schedule event (#1613), so it never runs for a pull request
			}
			if (name.equals("build")) {
				String head = job[1].substring(0, job[1].indexOf("steps:"));
				assertFalse("build must run on a draft too (it compiles)", head.contains("\n    if:"));
				assertTrue("only the tests of build wait for a ready PR", job[1].contains("- name: Test\n        if: " + HEAVY_GUARD));
			} else {
				assertTrue(name + " must skip on a draft: " + HEAVY_GUARD, text.contains(HEAVY_GUARD));
				guarded++;
			}
		}
		assertEquals("headless, newer-java, route, modules-shard, modules-shard-mac, modules, launchers, learning-macos, plugins", 9, guarded);
	}

	/**
	 * Only the Mac shards may run on the self-hosted runner (#1533, #2490), and only when {@code route} sends them there:
	 * behind the MAC_RUNNER variable and for this repository's own code, never for a fork's pull request.
	 */
	@Test
	public void onlyTheMacShardsUseTheSelfHostedRunnerAndNeverForAFork() throws Exception {
		int selfHosted = 0;
		String route = "";
		for (String[] job : jobs(build())) {
			String text = job[1].replaceAll("\\s+", " ");
			if (job[0].equals("route")) {
				route = text;
			}
			if (!text.contains("self-hosted")) {
				continue;
			}
			selfHosted++;
			assertEquals("modules-shard-mac", job[0]);
			assertTrue("only the shards route sent to the Mac", text.contains("needs.route.outputs.mac != ''"));
		}
		assertEquals(1, selfHosted);
		assertTrue("behind the switch", route.contains("vars.MAC_RUNNER == 'on'"));
		assertTrue("same repository only", route.contains(
				"github.event_name != 'pull_request' || github.event.pull_request.head.repo.full_name == github.repository"));
	}

	/** A Mac that is asleep leaves its shards queued; no check may wait for them except the report-only {@code modules} summary. */
	@Test
	public void noJobWaitsForTheMacShardsExceptTheSummary() throws Exception {
		int waiting = 0;
		for (String[] job : jobs(build())) {
			Matcher m = Pattern.compile("(?m)^    needs:\\s*(.*)$").matcher(job[1]);
			if (m.find() && m.group(1).contains("modules-shard-mac")) {
				waiting++;
				assertEquals("modules", job[0]);
				assertTrue("report-only", job[1].contains("continue-on-error: true"));
			}
		}
		assertEquals(1, waiting);
	}

	/**
	 * #1610: {@code select} runs only for a pull request, because a push to main, release/* or a tag always runs
	 * everything and the shards must not queue behind a job whose answer is fixed. So every job that needs it must
	 * still run when it is skipped: its guard holds a status function ({@code !cancelled()} or {@code always()}),
	 * and no job reads a select output without a fallback.
	 */
	@Test
	public void selectRunsOnlyForPullRequestsAndNoJobWaitsOnItBlindly() throws Exception {
		int dependents = 0;
		for (String[] job : jobs(build())) {
			String text = job[1].replaceAll("\\s+", " ");
			if (job[0].equals("select")) {
				assertTrue("select runs only for a pull request", text.contains("if: github.event_name == 'pull_request'"));
				continue;
			}
			Matcher m = Pattern.compile("(?m)^    needs:\\s*(.*)$").matcher(job[1]);
			if (m.find() && m.group(1).contains("select")) {
				dependents++;
				assertTrue(job[0] + " must still run when select is skipped", text.contains("!cancelled()") || text.contains("always()"));
			}
			if (text.contains("fromJSON(needs.select.outputs.shards")) {
				assertTrue(job[0] + " needs a fallback shard list for a push", text.contains("needs.select.outputs.shards || '["));
			}
		}
		assertEquals("newer-java, route, modules-shard, modules-shard-mac, modules, launchers, learning-macos", 7, dependents);
	}

	/**
	 * #2610: Java 25 and 27 run side by side as a matrix (one serial job was the last job of a main run). 25 gates; on 27 every
	 * step that can fail is report-only, so a 27 failure cannot fail the job or show a red check.
	 */
	@Test
	public void newerJavaRunsTwoJobsAndJava27CannotFailIts() throws Exception {
		String yml = build();
		for (String[] job : jobs(yml)) {
			if (job[0].equals("newer-java")) {
				String text = job[1];
				assertTrue("a matrix of Java versions", text.contains("java: ['25', '27']"));
				assertTrue(text.contains("fail-fast: false"));
				assertTrue(text.contains("name: newer-java (${{ matrix.java }})"));
				for (String step : new String[] { "- uses: ./.github/actions/maven-setup", "- name: Test on Java ${{ matrix.java }}",
						"- name: Check that each plug-in loads from its ZIP on Java ${{ matrix.java }}" }) {
					int at = text.indexOf(step);
					assertTrue(step, at >= 0);
					int end = text.indexOf("\n      - ", at + 1);
					assertTrue(step + " is report-only on 27 only",
							text.substring(at, end < 0 ? text.length() : end).contains("continue-on-error: ${{ matrix.java == '27' }}"));
				}
				assertFalse("no step is report-only on 25", text.contains("continue-on-error: true"));
				assertTrue("one writer for the cache", text.contains("if: ${{ always() && matrix.java == '25' }}"));
				return;
			}
		}
		fail("newer-java job not found");
	}

	/** Marking a draft ready, and converting to draft, are event types of their own: not in the default list. */
	@Test
	public void theWorkflowListensForReadyForReviewAndConvertedToDraft() throws Exception {
		String yml = build();
		String on = yml.substring(yml.indexOf("\non:\n"), yml.indexOf("\npermissions:"));
		assertTrue(on, on.contains("types: [opened, reopened, synchronize, ready_for_review, converted_to_draft]"));
	}

	/** Pushes build only main, release/* and the release tags (a PR covers every other branch). */
	@Test
	public void pushBuildsOnlyMainReleaseBranchesAndTags() throws Exception {
		String yml = build();
		String on = yml.substring(yml.indexOf("\non:\n"), yml.indexOf("  pull_request:"));
		for (String ref : new String[] { "- main", "- 'release/**'", "- 'v*'", "- 'mcp-v*'", "- 'web-v*'", "- 'learning-v*'", "- 'plugins-v*'", "- 'assistant-v*'" }) {
			assertTrue("push must list " + ref, on.contains(ref));
		}
		assertTrue(on.contains("branches:") && on.contains("tags:"));
		// #1565: working branches release/*-commit are built by their pull request, not twice. The exclusion
		// must come after the inclusion, or GitHub would let release/** match them again.
		assertTrue(on.contains("- '!release/**-commit'"));
		assertTrue(on.indexOf("- '!release/**-commit'") > on.indexOf("- 'release/**'"));
	}

	/** The old guard that skipped a same-repository PR's own run must be gone, or no PR would build. */
	@Test
	public void sameRepositoryPullRequestsBuildThroughTheirOwnEvent() throws Exception {
		assertFalse(build().contains("head.repo.full_name != github.repository"));
	}
}
