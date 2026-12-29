# Releasing the web editor

This page explains how a version of the web editor (`web/`) is released. The first one is Web 1.0,
planned in issue #974. It follows the desktop's habits (README.txt "CREATING A RELEASE",
RELEASE.txt, GitHub releases with SHA256SUMS). The web keeps its own version number and tags,
because it ships on a different schedule.

Only Rommel starts a release. Agents prepare everything up to a **draft**: a draft release is
private until it is published. Pushing a tag, publishing a release and pushing a Docker image all
need his explicit go.

## What a release is

Hosting is "local only for now" (decided 2026-12-07). A release is therefore something people run on
their own computer:

| Artifact | What it is |
|---|---|
| `unbbayes-web-<version>.jar` | The service with the editor inside (`mvn -Pclient package`); `java -jar` it, Java 21 |
| `unbbayes-web-<version>-compose.zip` | `compose.yaml` pinned to the image below, plus a short README (EN and PT) |
| `ghcr.io/unbbayes/unbbayes-web:<version>` | The Docker image from `web/Dockerfile`, on GitHub's container registry |
| `SHA256SUMS.txt` | Checksums of the files above |

Sign-in is off by default ([how to turn it on](web-hosting.md)). So both ways of running it must listen on localhost only:
- `web/compose.yaml` already publishes `127.0.0.1:8080`.
- The jar must default to `server.address=127.0.0.1`, and the image must set `0.0.0.0` inside the
  container.

The public copy (<https://web.unbbayes.org>) is the exception, and only releases are deployed to it (see
[web-hosting.md](web-hosting.md)): a separate Cloud Run deployment (#1266) that
runs with `allow-remote`, deleting turned off and the per-client limits.

## Version numbers

- Semantic versioning: `MAJOR.MINOR.PATCH`, starting at `1.0.0`.
- Tags are `web-v<version>`, and release candidates are `web-v<version>-rc<n>`. These never clash
  with the desktop's `v4.x` tags.
- The number lives in two places, `web/server/pom.xml` and `web/client/package.json`, and a test
  checks that they agree.
  - On `main` it is `<next>-SNAPSHOT` (client: `<next>-dev`).
  - The release commit drops the suffix.
- The jar records the core version it was built against, and `GET /api/info` returns both
  numbers (`version`, `coreVersion`). Showing them in the editor is #990.

## Changelog

`web/CHANGELOG.md` uses the same columns as RELEASE.txt: a FEATURE LIST and a BUG LIST, each row with
an issue number and a one-line summary that a user can understand. Rows are added by the PR that
closes the issue. The release commit puts the version and date on the section headed "Unreleased".
Changes that only touch tests, CI or docs are not listed.

Each release or release candidate has its own section, headed by its version (`## 1.0.0-rc2`), and a
later release never overwrites an earlier one. `web-release.yml` takes a release's notes from the section
with its version, else from "Unreleased". A security fix also gets a security note under `docs/project/`,
in English and Portuguese, like the XMLBIF one (#1194), and a test that keeps it honest.

## The workflow

Before a release, every PR that changes `web/`, the core (`src/main/`), `examples/bn/` or `pom.xml`
runs the Web workflow (`server`, `client`, `e2e`), whether it comes from a fork or a branch of this
repository (#1278). It also runs on `main` after a merge, and by hand from the Actions tab
(*Run workflow*) on any branch.

`.github/workflows/web-release.yml` starts when a tag matching `web-v*` is pushed. It can also be run
by hand (`workflow_dispatch`), and a manual run is always a dry run, even on a tag: it builds
everything and keeps the files as workflow artifacts, with no image push and no release. It runs these steps:

1. Checks that the tagged commit is on `main` and that the tag matches the versions in the pom and
   package.json. Release builds use no caches.
2. Builds the core, then the jar with `-Pclient`, and runs the server, client and end-to-end tests
   (#959).
3. Builds the image and smoke-tests it with `docker compose up`. If a registry refuses a base image, the build asks the next
   one for the same digest: Amazon ECR Public, then Google's mirror, then Docker Hub (`tools/ci/pull-image.sh`, and
   `tools/ci/buildx-web.sh` for the two-platform image).
   - `/actuator/health` answers `UP`;
   - importing `examples/bn/asia.net` and querying it gives the desktop's numbers;
   - port 8080 is bound to 127.0.0.1 only.
4. Smoke-tests the jar the same way with the default (in-memory) profile.
5. Pushes the image to ghcr.io. This step is skipped on a dry run.
6. Makes a **draft** GitHub release with the jar, the compose zip, SHA256SUMS and the changelog
   section as its notes. Release candidates are marked as pre-releases.

## Checklist

Before the release candidate:
- [ ] Every issue in the milestone is closed, or moved to the next milestone with Rommel's agreement.
- [ ] `main` is green: `web`, `build` and `modules`, with known flakes noted.
- [ ] A dry run of `web-release.yml` on `main` passes.
- [ ] The runtime base pin is the current `21-jre` digest: `python3 tools/ci/image_mirror.py` shows no
      `stale-runtime` line, and the last nightly **Image mirror** run passed. Otherwise a PR bumps the digest of
      the last `FROM` in `web/Dockerfile` first, so the image ships the latest JRE patches (#2284).
- [ ] `web/CHANGELOG.md` has a row for every closed issue, in words a user understands.
- [ ] The user guide page (#972) is up to date in EN and PT, with current screenshots.
- [ ] Every user-visible string is in both EN and PT (`i18n.ts` and the server bundles).

Release candidate (needs Rommel's go):
- [ ] A PR moves the version from `-SNAPSHOT` to `<version>-rc<n>`, and it merges.
- [ ] Rommel pushes, or tells an agent to push, the tag `web-v<version>-rc<n>`. The workflow makes a
  draft pre-release.
- [ ] Rommel publishes the draft. He tries it on his Mac with the compose zip and with the jar:
  open, import, edit, evidence, an influence diagram, export.
- [ ] The release's docs, what's-new and tutorial pages are on the branch the release will be tagged
  from. No other release is cut from that branch before this one publishes; otherwise those pages
  say "Coming in X". The news post PR is approved but not merged (Rommel, 2026-12-12: any
  reference to a new release ships with it).
- [ ] Fixes go in as normal PRs, then rc<n+1>.

Final (needs Rommel's go):
- [ ] Same steps with `<version>`. Then a PR moves `main` to the next `-SNAPSHOT` and opens an
  empty "Unreleased" section.
- [ ] The tag contains the release's docs pages and none for another unpublished release. After
  Rommel publishes, merge the news post PR.
- [ ] Right after publishing, a PR in `unbbayes.github.io` changes the tag of the web editor (`id: "web"`) in
  `src/data/releases.ts`, so that the downloads page offers the new version.
- [ ] Deploying the public copy ([web-hosting.md](web-hosting.md#the-gate-copy)), with Rommel's go: build the image, run the
  gate on the gate copy, and **drop the gate copy** (`GATE_DROP=1`) before the preview.
- [ ] If the live database was saved in a snapshot, it is deleted by the date in its name, with Rommel's yes
  ([web-hosting.md](web-hosting.md)). It never ends by itself.
- [ ] Announce it only where Rommel says.
- [ ] Post on #97 when it is done.
