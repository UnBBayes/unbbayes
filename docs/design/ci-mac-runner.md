# Design: a maintainer's Mac as a self-hosted CI runner (#1508)

Status: proposed (Uber TL, 2026-12-12). Decided by the maintainer ("A and B", 2026-12-12): use a
maintainer's Mac as a self-hosted runner for builds from this repository's own branches, next to
running full CI only on ready pull requests (B, #1508). This note says how, what stays on
GitHub-hosted runners, and which steps only the maintainer can do.

## 1. Threat model first

A self-hosted runner runs whatever a workflow file tells it to. On a public repository, a pull
request from a fork can change the workflow files it runs with, so a guard inside our own
workflows (`if: same repository`) does **not** stop a fork from naming the runner's labels.
Five layers make that safe enough:

1. **Fork workflows wait for approval.** Settings → Actions → General → "Approval for running fork
   pull request workflows": **Require approval for all external contributors**. This holds back
   every run of a fork's pull request, whatever it changes. Before approving, the maintainer checks
   the whole diff under `.github/` (new workflows, any changed `runs-on`, changed composite actions)
   and any script a workflow calls, not only the edited lines of existing workflows.
2. **A separate macOS user, `unbbayes-ci`**, standard (not admin). The runner never runs as the
   maintainer's own user, so a job cannot read the maintainer's GitHub token, SSH keys, mail,
   Claude settings or files. macOS gives local users the shared `staff` group, and a home folder is
   `drwxr-x---` for that group. Removing a user from `staff` may not take effect (it can be
   implied for local accounts), so the maintainer's home folder gets a **deny ACL for
   `unbbayes-ci`** instead (`chmod +a "user:unbbayes-ci deny list,search,readattr,readextattr,readsecurity"`):
   it blocks only that user and changes nothing for anyone else.
   The agents' sockets (`/tmp/cc-socks`, mode `0700`) and their temp folders (`0700`) are closed
   to other users already.
3. **No loopback access.** The maintainer's machine has local services on `127.0.0.1` (model
   servers, preview servers, editor and agent ports) that do not authenticate. A `pf` rule blocks
   TCP to the loopback interface for the `unbbayes-ci` user
   (`block return out quick on lo0 proto tcp from any to any user unbbayes-ci`). It lives in its
   own anchor under `com.apple/`, loaded at boot by a launch daemon, so `/etc/pf.conf` is never
   edited and a macOS update that rewrites it does not drop the rule. The shards that move use no
   network services (the MySQL one stays on GitHub); the pilot's equal counts confirm it.
4. **Every job checks the fences first.** A job-started hook (`ACTIONS_RUNNER_HOOK_JOB_STARTED`)
   fails the job unless listing the maintainer's home folder is refused and a TCP connection to
   `127.0.0.1` is refused. If an update, a settings change or a mistake removes either fence, jobs
   stop instead of running unprotected.
5. **Our workflows route only our own builds there**: `push` to this repository, or
   `pull_request` whose head repository is this one
   (`github.event.pull_request.head.repo.full_name == github.repository`). Forks stay on
   GitHub-hosted runners.

The runner gets no repository secrets beyond the job's own `GITHUB_TOKEN` (read-only by our
workflows' `permissions:`). Jobs that publish (Maven Central, releases, deploys) never route to it.

## 2. What runs there, and what stays on GitHub

| Job | Where | Why |
|---|---|---|
| `modules shard (protege)`, `(optimizer)`, `(markov-sbn)` | Mac, after the pilot (§5) | the slow shards; no MySQL, and they must pass headless |
| `modules shard (rest)` | GitHub | PRM.ru's tests need the MySQL service container (Linux only) |
| `build`, `headless`, `plugins`, `newer-java` | GitHub | `xvfb-run` and Linux images; fast enough |
| `launchers`, `learning-macos` | unchanged | already a per-OS matrix |
| Docker `image`, `web`, `python`, publishing workflows | GitHub | Linux containers; secrets |

A job moves only if its surefire counts on the Mac equal its counts on GitHub (§5).

**Fallback switch.** Routing reads a repository variable, so a Mac that is off or asleep never
blocks CI:

```yaml
runs-on: ${{ vars.MAC_RUNNER == 'on' && fromJSON('["self-hosted","macOS","unbbayes-mac"]') || 'ubuntu-latest' }}
```

Setting `MAC_RUNNER` to anything else sends every job back to GitHub.

## 3. The runner on the Mac

- **One runner, one job at a time**, registered at repository level with labels
  `self-hosted, macOS, ARM64, unbbayes-mac`, installed as a launch daemon for `unbbayes-ci` so it
  runs without a login session.
- **Low priority.** The service runs under `taskpolicy -b` (background QoS), so the maintainer's
  work and the agents' local builds keep the CPU; it does not take `mvnlock` slots.
- **Java** comes from `actions/setup-java` (Temurin 21), into the runner's tool cache.
- **Headless only (the GUI rule).** The runner's `.env` sets
  `JAVA_TOOL_OPTIONS=-Djava.awt.headless=true -Dapple.awt.UIElement=true`. The `unbbayes-ci`
  user has no window session, so nothing can appear on the maintainer's screen or take focus.
  No `-javaagent` (the window-placement agent the maintainer's own sessions use lives in their home
  folder, which this user cannot read, and it is not needed without a window session).
- **Nothing from the maintainer's home folder.** Java, Maven, the `tools/ci/mvn` shim and every
  other tool come from the checkout, the runner's tool cache, `~unbbayes-ci` or `/Users/Shared`.
  Never a path under the maintainer's home (SDKMAN, `mvnlock`, agent tools): with the deny ACL
  (§1.2) such a path fails, which the pilot's first job would show.
- **Clean workspace, no state between jobs.** `actions/checkout` with `clean: true`, and a
  job-completed hook (`ACTIONS_RUNNER_HOOK_JOB_COMPLETED`) that empties `_work/`, **including the
  tool cache `_work/_tool`** (a JDK kept there could be altered by one job and run by the next;
  `setup-java` downloads and checks it again, about 20 s), **and deletes `~unbbayes-ci/.m2/repository`**. A Maven repository kept between jobs would
  let one job plant an artifact (a `SNAPSHOT` especially) that a later job builds with. Each job
  restores the same `actions/cache` entry as the GitHub-hosted jobs instead (this works on
  self-hosted runners) and downloads the rest through the CI mirror, so the Mac never keeps more
  than GitHub would. The pilot checks that the cache restore hits, so its timings compare like for
  like.
- **Maven Central:** the same CI mirror settings as GitHub-hosted jobs (#1508 B).

## 4. Steps only the maintainer does

Agents never handle the runner's registration token or an admin password.

1. Create the standard user `unbbayes-ci` (System Settings → Users & Groups; needs the admin
   password). No Apple ID, no admin. Add the deny ACL on the home folder (§1.2) and check that
   `unbbayes-ci` cannot list it.
2. Install the `pf` anchor and its launch daemon (§1.3) and check that `sudo -u unbbayes-ci curl -m 2 http://127.0.0.1:<a listening port>/`
   is refused.
3. Set the fork-approval option in §1.1.
4. Download the macOS ARM64 runner from GitHub's own `actions/runner` releases page into
   `~unbbayes-ci/actions-runner`, check its SHA-256 against the release page, and unpack it there.
5. Register it with a token that is never printed or saved (a one-line command, given by the
   Chief of Staff with the exact paths), then install and start the service as `unbbayes-ci`.
6. Set the repository variable `MAC_RUNNER` to `on` when the pilot is ready (§5).

## 5. Pilot, then move

1. A PR routes one shard (`optimizer`) to the Mac behind `MAC_RUNNER`. The pilot passes when its
   surefire counts (tests, failures, errors, skipped) equal the GitHub run's, on three runs.
2. Then `protege` and `markov-sbn`, the same way.
3. Measure: queue plus run time per PR, before and after, on the dashboard's CI numbers.

## 6. Risks

| Risk | Mitigation |
|---|---|
| A fork PR names the runner | fork approval (§1.1); separate user; no secrets |
| The Mac is off, asleep or busy | `MAC_RUNNER` fallback; one job at a time; background QoS |
| A test needs a display | the job stays on GitHub (§2, pilot counts) |
| State leaks between jobs | clean checkout; the job-completed hook deletes `_work/` (with `_tool`) and `.m2/repository` |
| A job reaches local services or the maintainer's files | deny ACL on the home folder, `pf` loopback anchor, `0700` sockets; the job-started hook fails the job if either fence is gone |
| Runner software out of date | the runner updates itself; the maintainer checks it monthly |
