"""Tests for approved_head.py: which pull request a queue entry is, and when its head counts as approved."""
import unittest

import approved_head as ah

H1, H2 = "a1b2c3d" + "0" * 33, "f" * 40


def c(body, when="2026-12-23T10:00:00Z", who="MEMBER"):
    return {"body": body, "created_at": when, "login": who}


def rv(state, commit, when="2026-12-23T10:00:00Z", who="COLLABORATOR", body=""):
    return {"body": body, "submitted_at": when, "login": who, "state": state, "commit_id": commit}


T = {"OWNER", "MEMBER", "COLLABORATOR"}          # the logins with write access in these tests


def decide(head, labels, comments, reviews):
    return ah.decide(head, labels, comments, reviews, T)


OK_REVIEWER = c(f"Agent-Role: reviewer | Verdict: APPROVE (at {H1[:9]})")
OK_TL = c(f"Agent-Role: uber-tl | Verdict: APPROVE at {H1[:7]} (class B)", "2026-12-23T11:00:00Z")


class Ref(unittest.TestCase):
    def test_a_queue_entry_names_its_pull_request(self):
        self.assertEqual(2779, ah.pr_of_ref(f"refs/heads/gh-readonly-queue/main/pr-2779-{H2}"))
        self.assertEqual(7, ah.pr_of_ref(f"refs/heads/gh-readonly-queue/release/4.x/pr-7-{H2}"))

    def test_any_other_ref_is_not_one(self):
        for ref in ("refs/heads/main", "refs/pull/2779/merge", f"refs/heads/gh-readonly-queue/main/pr-x-{H2}",
                    "refs/heads/gh-readonly-queue/main/pr-2779-abc", "", None):
            self.assertIsNone(ah.pr_of_ref(ref), ref)


class Decide(unittest.TestCase):
    def ok(self, *a, **k):
        return decide(*a, **k)[0]

    def test_an_approval_that_names_the_head_passes(self):
        ok, why = decide(H1, ["gate:auto"], [OK_REVIEWER], [])
        self.assertTrue(ok)
        self.assertIn("approved by reviewer", why)
        self.assertTrue(self.ok(H1, [], [c(f"Agent-Role: reviewer | Verdict: APPROVE\n\nHead: `{H1}`")], []))
        self.assertTrue(self.ok(H1, [], [OK_TL], []))                       # a former gate:tl, relabelled after the TL's approval

    def test_a_push_after_the_approval_fails_and_says_so(self):
        ok, why = decide(H2, ["gate:auto"], [OK_REVIEWER], [])
        self.assertFalse(ok)
        self.assertIn("names another commit", why)

    def test_an_approval_that_names_no_commit_covers_nothing(self):
        self.assertFalse(self.ok(H1, [], [c("Agent-Role: reviewer | Verdict: APPROVE")], []))
        self.assertFalse(self.ok(H1, [], [c("Agent-Role: reviewer | Verdict: APPROVE (at a1b2)")], []))     # under 7 characters

    def test_no_verdict_at_all_fails(self):
        self.assertFalse(self.ok(H1, [], [c("looks good to me")], []))
        self.assertFalse(self.ok(H1, [], [], []))

    def test_only_people_with_write_access_count(self):
        for who in ("NONE", "CONTRIBUTOR", "FIRST_TIME_CONTRIBUTOR", None):
            self.assertFalse(self.ok(H1, [], [c(OK_REVIEWER["body"], who=who)], []), who)
            self.assertFalse(self.ok(H1, [], [], [rv("APPROVED", H1, who=who)]), who)
        blocked = c("Agent-Role: reviewer | Verdict: REQUEST_CHANGES", "2026-12-23T12:00:00Z", who="NONE")
        self.assertTrue(self.ok(H1, [], [OK_REVIEWER, blocked], []))        # a stranger cannot block either

    def test_the_newest_verdict_of_a_role_counts(self):
        later_no = c(f"Agent-Role: reviewer | Verdict: REQUEST_CHANGES (at {H1[:9]})", "2026-12-23T12:00:00Z")
        ok, why = decide(H1, [], [OK_REVIEWER, later_no], [])
        self.assertFalse(ok)
        self.assertIn("REQUEST_CHANGES", why)
        earlier_no = c("Agent-Role: reviewer | Verdict: REQUEST_CHANGES", "2026-12-23T09:00:00Z")
        self.assertTrue(self.ok(H1, [], [earlier_no, OK_REVIEWER], []))
        self.assertTrue(self.ok(H1, [], [OK_REVIEWER, earlier_no], []))     # the order of the list does not matter

    def test_one_roles_request_for_changes_blocks_the_others_approval(self):
        tl_no = c("Agent-Role: uber-tl | Verdict: REQUEST_CHANGES", "2026-12-23T12:00:00Z")
        self.assertFalse(self.ok(H1, [], [OK_REVIEWER, tl_no], []))

    def test_once_the_tl_has_ruled_its_approval_of_the_head_is_needed_whatever_the_label(self):
        old_tl = c(f"Agent-Role: uber-tl | Verdict: APPROVE at {H2[:7]}", "2026-12-23T09:00:00Z")      # approved an earlier head, relabelled gate:auto
        ok, why = decide(H1, ["gate:auto"], [old_tl, OK_REVIEWER], [])
        self.assertFalse(ok)
        self.assertIn("uber-tl", why)
        self.assertTrue(self.ok(H1, ["gate:auto"], [old_tl, OK_REVIEWER, OK_TL], []))

    def test_a_role_with_a_note_in_brackets_is_read(self):
        self.assertTrue(self.ok(H1, [], [c(f"Agent-Role: reviewer (Core team) | Verdict: APPROVE (at {H1[:9]})")], []))

    def test_bold_and_code_marks_are_read_like_plain_text(self):
        """The first form is the one that dropped #3928 out of the queue on 2026-12-25."""
        for line in ("Agent-Role: reviewer | Verdict: **APPROVE** (at {}). gate:tl.", "Agent-Role: reviewer | **Verdict: APPROVE at {}**",
                     "**Agent-Role: reviewer** | **Verdict:** APPROVE (at `{}`)", "**Agent-Role:** `reviewer` (Core team) | Verdict: `APPROVE`\n\n**Head:** `{}`",
                     "Agent-Role: reviewer | Verdict: APPROVE at **{}**"):
            self.assertTrue(self.ok(H1, [], [c(line.format(H1[:9]))], []), line)
            self.assertFalse(self.ok(H2, [], [c(line.format(H1[:9]))], []), line)

    def test_changes_asked_for_in_bold_block_an_older_approval_of_the_same_head(self):
        for word in ("**REQUEST_CHANGES**", "`REQUEST_CHANGES`", "**REQUEST CHANGES**", "**CHANGES**"):
            later = c(f"Agent-Role: reviewer | Verdict: {word} (at {H1[:9]})", "2026-12-23T12:00:00Z")
            self.assertFalse(self.ok(H1, [], [OK_REVIEWER, later], []), word)
            self.assertFalse(self.ok(H1, ["gate:tl"], [OK_REVIEWER, OK_TL, later], []), word)      # nor does the Uber TL's approval pass over it

    def test_gate_tl_needs_the_uber_tl(self):
        self.assertFalse(self.ok(H1, ["gate:tl"], [OK_REVIEWER], []))
        self.assertTrue(self.ok(H1, ["gate:tl"], [OK_REVIEWER, OK_TL], []))
        self.assertTrue(self.ok(H1, ["gate:tl"], [OK_TL], []))

    def test_mebn_learning_needs_both(self):
        L = ["project:mebn-learning", "gate:auto"]
        self.assertFalse(self.ok(H1, L, [OK_REVIEWER], []))
        self.assertFalse(self.ok(H1, L, [OK_TL], []))
        self.assertTrue(self.ok(H1, L, [OK_REVIEWER, OK_TL], []))
        old_tl = c(f"Agent-Role: uber-tl | Verdict: APPROVE at {H2[:7]}", "2026-12-23T11:00:00Z")
        self.assertFalse(self.ok(H1, L, [OK_REVIEWER, old_tl], []))

    def test_gate_rommel_never_passes(self):
        ok, why = decide(H1, ["gate:rommel"], [OK_REVIEWER, OK_TL], [])
        self.assertFalse(ok)
        self.assertIn("gate:rommel", why)

    def test_other_roles_do_not_approve(self):
        self.assertFalse(self.ok(H1, [], [c(f"Agent-Role: implementer | Verdict: APPROVE (at {H1[:9]})")], []))

    def test_a_verdict_in_a_review_body_counts_like_a_comment(self):
        body = f"Agent-Role: reviewer | Verdict: APPROVE (at {H1[:9]})"
        self.assertTrue(self.ok(H1, [], [], [rv("COMMENTED", H2, body=body)]))
        self.assertFalse(self.ok(H2, [], [], [rv("COMMENTED", H2, body=body)]))     # the text names the head, not the review's commit

    def test_a_github_approval_counts_on_its_own_commit_only(self):
        self.assertTrue(self.ok(H1, [], [], [rv("APPROVED", H1)]))
        self.assertFalse(self.ok(H2, [], [], [rv("APPROVED", H1)]))
        self.assertFalse(self.ok(H1, [], [], [rv("APPROVED", H1), rv("CHANGES_REQUESTED", H1, "2026-12-23T12:00:00Z")]))

    def test_a_head_that_is_not_a_full_commit_id_fails(self):
        for head in (H1[:12], "", None):
            self.assertFalse(self.ok(head, [], [OK_REVIEWER], []))


class Main(unittest.TestCase):
    def test_a_ref_that_is_not_a_queue_entry_fails_before_any_call(self):
        self.assertEqual(1, ah.main(["--repo", "o/n", "--ref", "refs/heads/main"]))

    def test_an_unreadable_pull_request_fails_closed(self):
        real = ah.gh_lines
        try:
            def boom(path, jq, tries=3):
                raise RuntimeError("HTTP 502")
            ah.gh_lines = boom
            self.assertEqual(1, ah.main(["--repo", "o/n", "--ref", f"refs/heads/gh-readonly-queue/main/pr-5-{H2}"]))
            def fake(perm):
                def lines(path, jq, tries=3):
                    if "/collaborators/" in path:
                        self.assertTrue(path.endswith("/collaborators/MEMBER/permission"), path)
                        return [{"permission": perm}]
                    if "comments" in path:
                        return [OK_REVIEWER]
                    return [] if "reviews" in path else [{"head": H1, "labels": []}]
                return lines
            ref = f"refs/heads/gh-readonly-queue/main/pr-5-{H2}"
            ah.gh_lines = fake("write")
            self.assertEqual(0, ah.main(["--repo", "o/n", "--ref", ref]))
            ah.gh_lines = fake("read")                     # the author of the verdict has no write access: not approved
            self.assertEqual(1, ah.main(["--repo", "o/n", "--ref", ref]))
        finally:
            ah.gh_lines = real


class Access(unittest.TestCase):
    def test_only_authors_of_verdicts_and_deciding_reviews_are_looked_up(self):
        chat = {"body": "looks good", "created_at": "x", "login": "passerby"}
        self.assertEqual({"MEMBER", "COLLABORATOR"}, ah.authors([OK_REVIEWER, chat], [rv("APPROVED", H1), rv("COMMENTED", H1, who="other")]))

    def test_write_access_is_admin_maintain_or_write_and_an_error_is_no_access(self):
        answers = {"a": "admin", "m": "maintain", "w": "write", "t": "triage", "r": "read", "n": "none"}

        def lines(path, jq, tries=3):
            login = path.split("/collaborators/")[1].split("/")[0]
            if login == "gone":
                raise RuntimeError("HTTP 404")
            return [{"permission": answers[login]}]
        self.assertEqual({"a", "m", "w"}, ah.with_write_access("o/n", set(answers) | {"gone"}, lines))

    def test_the_association_github_shows_is_not_used(self):
        # A member with private membership reads as CONTRIBUTOR to the workflow's token: the first real queue entries failed on that.
        as_seen = {"body": OK_REVIEWER["body"], "created_at": OK_REVIEWER["created_at"], "login": "org-account", "author_association": "CONTRIBUTOR"}
        self.assertTrue(ah.decide(H1, [], [as_seen], [], {"org-account"})[0])
        self.assertFalse(ah.decide(H1, [], [as_seen], [], set())[0])


if __name__ == "__main__":
    unittest.main()
