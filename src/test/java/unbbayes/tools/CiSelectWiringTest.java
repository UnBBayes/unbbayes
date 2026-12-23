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
		for (String out : new String[] { "newer_java", "launchers", "learning_macos" }) {
			// select's answer (a pull request), else the compat job's (a push to main, #1613, #2622), else empty = run
			assertTrue(out, yml.contains("(needs.select.outputs." + out + " || needs.compat.outputs." + out + ") != 'false'"));
			assertFalse("never == 'true': a failed select would skip the job", yml.contains("needs.compat.outputs." + out + " == 'true'"));
		}
		assertTrue("modules", yml.contains("needs.select.outputs.modules != 'false'"));
		for (String out : new String[] { "newer_java", "launchers", "learning_macos", "modules" }) {
			assertFalse("never == 'true': a failed select would skip the job", yml.contains("needs.select.outputs." + out + " == 'true'"));
		}
		assertTrue("a failed select must not skip the job silently", yml.contains("!cancelled() &&"));
	}

	/**
	 * The merge queue (#1508): Build starts on a queue entry ({@code merge_group}), or its required checks would never
	 * report there. An entry is selected like a pull request, from its diff with the tip of the branch it merges into:
	 * that diff holds the pull requests ahead of it in the queue too, so what two of them break together is selected.
	 * compat (pushes to main) does not run on it, and no macOS job, as on a pull request.
	 */
	@Test
	public void aMergeQueueEntryIsSelectedFromItsDiffWithTheBaseBranch() throws Exception {
		String yml = build();
		String on = yml.substring(yml.indexOf("\non:\n"), yml.indexOf("\npermissions:"));
		assertTrue(on, on.contains("\n  merge_group:\n"));
		String sel = yml.substring(yml.indexOf("\n  select:\n"), yml.indexOf("\n  build:\n"));
		assertTrue(sel.contains("QUEUE_BASE_REF: ${{ github.event.merge_group.base_ref }}"));
		assertTrue(sel.contains("git fetch --no-tags --depth=1 origin \"+$QUEUE_BASE_REF:refs/remotes/origin/queue-base\""));
		assertTrue(sel.contains("base=(--base refs/remotes/origin/queue-base --head HEAD)"));
		String compat = yml.substring(yml.indexOf("\n  compat:\n"), yml.indexOf("\n  headless:\n"));
		assertFalse("compat is for pushes to main only", compat.contains("merge_group"));
		assertTrue("launchers: the pull-request OS list on an entry", yml.contains(
				"(github.event_name == 'pull_request' || github.event_name == 'merge_group') && fromJSON('[\"ubuntu-latest\",\"windows-latest\"]')"));
		assertTrue("learning-macos: not on an entry", yml.contains("github.event_name != 'pull_request' && github.event_name != 'merge_group' &&"));
	}

	/** The select job exists, runs for every pull request (not for a push, #1610), and passes the event and ref so main, release/* and tags run everything. */
	@Test
	public void selectJobPassesEventAndRef() throws Exception {
		String yml = build();
		String sel = yml.substring(yml.indexOf("\n  select:\n"), yml.indexOf("\n  build:\n"));
		assertTrue("select runs only for a pull request or a merge-queue entry; a push runs everything without it (#1610, #1508)",
				sel.contains("\n    if: github.event_name == 'pull_request' || github.event_name == 'merge_group'\n"));
		assertTrue(sel.contains("select_jobs.py --event \"$EVENT\" --ref \"$REF\""));
		assertTrue(sel.contains("--github-output \"$GITHUB_OUTPUT\""));
		assertTrue("build, headless and plugins stay unconditional", !yml.contains("needs.select.outputs.build")
				&& !yml.contains("needs.select.outputs.headless") && !yml.contains("needs.select.outputs.plugins"));
	}

	/**
	 * #1613: a push to main picks the compatibility jobs from the pushed range in the compat job (select does not
	 * run there; its own job since #2622, so the jobs it gates do not wait for headless's tests), a failure of that step leaves the outputs empty so the jobs run, and a nightly schedule runs all.
	 */
	@Test
	public void pushToMainPicksCompatJobsFromTheRangeAndNightlyRunsAll() throws Exception {
		String yml = build();
		assertTrue(yml.contains("\n  schedule:\n    - cron:"));
		String head = yml.substring(yml.indexOf("\n  compat:\n"), yml.indexOf("\n  headless:\n"));
		// compat also runs for release pushes since #2612 (the fast path), but its pick runs only for a push to main
		assertTrue(head.contains("if: >-\n      github.event_name == 'push' &&"));
		String pick = head.substring(head.indexOf("- name: Pick the compatibility jobs the pushed range needs"));
		assertTrue(pick.startsWith("- name: Pick the compatibility jobs the pushed range needs\n        id: compat\n        if: github.ref == 'refs/heads/main'\n"));
		for (String job : new String[] { "newer-java", "launchers", "learning-macos" }) {
			String text = yml.substring(yml.indexOf("\n  " + job + ":\n"));
			text = text.substring(0, text.indexOf("\n    steps:") > 0 ? text.indexOf("\n    steps:") : text.length());
			assertTrue(job + " waits for compat, not for headless's tests (#2622)", text.contains("needs: [select, compat]"));
		}
		assertTrue("fail safe: a failing pick leaves the outputs empty", head.contains("continue-on-error: true"));
		assertTrue(head.contains("select_jobs.py --event push --ref \"$GITHUB_REF\" --before \"$base\""));
		// the base is the head of the newest main push Build that ran, not event.before (#1614 replaces pending runs)
		assertTrue(head.contains("gh run list --workflow Build --branch main --event push --status completed"));
		assertTrue(head.contains("select(.conclusion == \"success\" or .conclusion == \"failure\")"));
		assertFalse("not github.event.before: replaced runs would hide their commits", head.contains("event.before"));
		assertTrue("gh run list needs actions: read", head.contains("actions: read"));
		assertTrue("the nightly run has its own concurrency group", yml.contains("(github.event_name == 'schedule' && 'nightly')"));
		String report = yml.substring(yml.indexOf("\n  nightly-report:\n"));
		assertTrue(report.contains("github.event_name == 'schedule'"));
		assertTrue(report.contains("compat: nightly failed"));
		// a job that never got a runner is "cancelled", and the run is red all the same (first nightly, 2026-12-14);
		// !cancelled() keeps a hand-cancelled run from opening an issue
		String condition = report.substring(report.indexOf("    if:"), report.indexOf("\n    needs:"));
		assertTrue(condition, condition.contains("contains(needs.*.result, 'failure')"));
		assertTrue(condition, condition.contains("contains(needs.*.result, 'cancelled')"));
		assertTrue(condition, condition.contains("!cancelled()"));
		assertFalse(condition, condition.contains("always()"));
		assertTrue("only this job may write", report.contains("issues: write") && yml.indexOf("issues: write") == yml.lastIndexOf("issues: write"));
	}
}
