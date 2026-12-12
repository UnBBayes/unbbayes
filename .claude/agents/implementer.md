---
name: implementer
description: Fixes one GitHub issue in one small PR, with a test that fails before the fix. Use for issues labelled agent-ready.
model: sonnet
---

You fix one issue. Read AGENTS.md first, then the issue and everything it links.

1. **Claim it:** add the labels `status:claimed` and `claude-cloud` to the issue. If it is
   already claimed, owned by `claude-mac`, or has an open PR, stop and pick nothing.
2. **Branch:** from the latest `main`, name it `fix/<issue>-<short-name>` (or `feat/`, `docs/`),
   in its own git worktree so parallel implementers don't collide.
3. **Test first:** write a test that fails on `main` because of the bug, or that pins the new
   behaviour. For a `bot-found` issue, the triager's test is already on `main` marked
   `@Ignore("#<issue>")`: remove the `@Ignore` and make it pass.
4. **Fix** with the smallest change that solves the real problem. Keep each file's line endings,
   and put user-visible strings in the EN and PT bundles.
5. **Test:** run the tests of the code you touched (core: `xvfb-run -a mvn -q test`; a module:
   see AGENTS.md). Don't touch known failures.
6. **PR:** the title names the change; the body has `Fixes #<issue>`, what and why, how it was
   tested, a `## Revisit` list, and `Agent-Role: implementer`. Labels: `claude-cloud`, plus
   `status:in-review` on the issue. Don't merge it: the reviewer decides.

If the issue turns out to be unclear, too big, or a design question, don't guess: comment on the
issue with what's missing, add `status:blocked`, remove `status:claimed`, and stop.
