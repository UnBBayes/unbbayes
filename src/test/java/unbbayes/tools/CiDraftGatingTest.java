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
			if (name.equals("compat")) {
				continue; // only for a push to main (#1613, #2622), so it never runs for a pull request
			}
			if (name.equals("nightly-report") || name.equals("coverage-map")) {
				continue; // only for the schedule event (#1613, #2819), so they never run for a pull request
			}
			if (name.equals("route")) {
				// only where select does not run (#3627), so it never runs for a pull request, a draft included: its first condition says so
				assertTrue("route never runs for a pull request", text.contains("if: >- !cancelled() && github.event_name != 'pull_request' "
						+ "&& github.event_name != 'merge_group' && needs.compat.outputs.release_reuse == '' runs-on:"));
				continue;
			}
			if (name.equals("modules-released-core")) {
				// at night and on a push to a release branch of MEBN (#1438): the whole condition, so nothing can be added to it unseen
				assertTrue("modules-released-core never runs for a pull request", job[1].startsWith("\n    if: github.event_name == 'schedule' "
						+ "|| startsWith(github.ref, 'refs/heads/release/mebn-1.')\n"));
				continue;
			}
			if (name.equals("save-core")) {
				// only on main (#3627): the whole condition, as above
				assertTrue("save-core runs on main only", job[1].startsWith("\n    if: github.ref == 'refs/heads/main' "
						+ "&& (github.event_name == 'push' || github.event_name == 'schedule')\n"));
				continue;
			}
			if (name.equals("build")) {
				String head = job[1].substring(0, job[1].indexOf("steps:"));
				// build must run on a draft too (it compiles): its one condition is the merge-queue one (#1508: not on a push to
				// main the queue already built), which says nothing about drafts
				assertEquals("build has one condition", 1, head.split("\n    if:", -1).length - 1);
				assertTrue("and it is the merge-queue one", head.contains("\n    if: ${{ !cancelled() && needs.compat.outputs.build != 'skip' }}\n"));
				// a release push that reuses a green Build skips them too (#2612); the draft guard is unchanged
				assertTrue("only the tests of build wait for a ready PR", job[1].contains("- name: Test\n        if: (" + HEAVY_GUARD
						+ ") && needs.compat.outputs.release_reuse == ''"));
			} else {
				assertTrue(name + " must skip on a draft: " + HEAVY_GUARD, text.contains(HEAVY_GUARD));
				guarded++;
			}
		}
		assertEquals("headless, newer-java, modules-shard, modules-shard-mac, modules, launchers, learning-macos, plugins", 8, guarded);
	}

	/**
	 * Only the Mac shards may run on the self-hosted runner (#1533, #2490), and only when the step "Route the shards" sends them
	 * there, in {@code select} (pull requests, the merge queue) or in {@code route} (the other events, #3627). Both hold the same rule:
	 * behind the MAC_RUNNER variable and for this repository's own code, never for a fork's pull request.
	 */
	@Test
	public void onlyTheMacShardsUseTheSelfHostedRunnerAndNeverForAFork() throws Exception {
		int selfHosted = 0;
		int routed = 0;
		for (String[] job : jobs(build())) {
			String text = job[1].replaceAll("\\s+", " ");
			if (text.contains("modules-shard.py --route")) {
				routed++;
				assertTrue(job[0], job[0].equals("select") || job[0].equals("route"));
				assertTrue(job[0] + ": behind the switch, and for the same repository only", text.contains("MAC_ON: ${{ vars.MAC_RUNNER == 'on' && "
						+ "(github.event_name != 'pull_request' || github.event.pull_request.head.repo.full_name == github.repository) }}"));
				assertEquals(job[0] + " sets it once", 2, text.split("MAC_ON:", -1).length);
			}
			if (!text.contains("self-hosted")) {
				continue;
			}
			selfHosted++;
			assertEquals("modules-shard-mac", job[0]);
			assertTrue("only the shards route sent to the Mac", text.contains("(needs.select.outputs.mac || needs.route.outputs.mac || '[]') != '[]' strategy:"));
		}
		assertEquals(1, selfHosted);
		assertEquals("select and route", 2, routed);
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
		assertEquals("newer-java, modules-shard, modules-shard-mac, modules, launchers, learning-macos", 6, dependents);
	}

	/** #1610: Java 25 gates and 27 is report-only, in one job: 27's steps cannot fail the job. */
	@Test
	public void newerJavaIsOneJobAndJava27CannotFailIt() throws Exception {
		String yml = build();
		assertFalse("no matrix of Java versions any more", yml.contains("java: ['25', '27']"));
		for (String[] job : jobs(yml)) {
			if (job[0].equals("newer-java")) {
				String text = job[1];
				for (String step : new String[] { "Test on Java 27 (report-only)", "Check that each plug-in loads from its ZIP on Java 27 (report-only)", "Set up Java 27" }) {
					int at = text.indexOf("- name: " + step);
					assertTrue(step, at >= 0);
					int end = text.indexOf("\n      - ", at + 1);
					assertTrue(step + " is report-only", text.substring(at, end < 0 ? text.length() : end).contains("continue-on-error: true"));
					// #1508: Java 27 never gated anything and was 200 s of every run, so it runs on the nightly only
					assertTrue(step + " runs on the nightly only", text.substring(at, end < 0 ? text.length() : end).contains("github.event_name == 'schedule'"));
				}
				assertTrue(text.contains("name: newer-java (25, 27)"));
				// a 27 failure cannot fail the job, so it must leave the job as an output that nightly-report turns into an issue
				assertTrue("the Java 27 verdict is a job output", text.contains("java27: ${{ steps.verdict27.outputs.result }}"));
				assertTrue("nightly-report reads it", yml.contains("needs.newer-java.outputs.java27 == 'failure'"));
				assertTrue("and opens its own issue", yml.contains("title='compat: Java 27 nightly failed'"));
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
