# Publishing releases to Maven Central

**Status:** In review (ADR) · **Issue:** filed by the PM from this record · **Updated:** 2026-12-12

**Decision (Rommel, 2026-12-12: "lets push to Maven the releases").** Today a project that wants
UnBBayes as a library downloads a zip, or builds core from its tag (as MCP 1.0 does, #1471). Final
releases also have to build only on released versions (`versioning.md` §8). Publishing to Maven
Central makes both easy: `<dependency>org.unbbayes:unbbayes:4.49.0</dependency>` just works.

Facts about Central below are from Sonatype's Central Portal documentation as of 2026; the
implementation issue re-checks them before the first upload. *(Uncertain points are marked.)*

## Decisions (recommended)

1. **Namespace `org.unbbayes`**, verified by a DNS TXT record on `unbbayes.org`, which Rommel
   controls in Cloudflare. `br.unb.cic` can't be verified (the university owns `unb.br`). The
   fallback is `io.github.unbbayes`, verified through the GitHub organisation.
2. **The groupId moves from `br.unb.cic` to `org.unbbayes` in core 4.49.0**, with the artifact ids
   unchanged (`unbbayes`, `unbbayes-mcp`, the plug-in ids). Nothing was ever published to Central
   under `br.unb.cic` *(to re-check on search.maven.org)*, so no Central user breaks and this isn't a
   §2 trigger. **No relocation POMs on Central:** they would have to be published under
   `br.unb.cic`, which we can't verify. The release notes and the docs say how to change the
   coordinates. A relocation POM can sit in `lib/repository` for local builds if anyone needs one.
3. **What's published:** libraries whose whole dependency tree resolves from Central.
   - **core** (`org.unbbayes:unbbayes`) from 4.49.0, once its JPF dependency is fixed (below);
   - **the MCP module** (`org.unbbayes:unbbayes-mcp`) from the first MCP release built on a Central
     core (mcp-1.1.0). MCP 1.0.0 doesn't wait; it ships on #1471's release branch;
   - **plug-ins** whose dependencies are all on Central, each from its next release. Plug-ins that
     need `lib/repository` jars (datamining and MEBN with the `guess:*` jars, MLN with `tuffy`) wait
     until those jars are on Central under `org.unbbayes.thirdparty` (licences permitting) or are
     replaced. One issue per plug-in, in its team's release;
   - **not** the web server or the MCP launch zips. They're applications, shipped as GitHub releases
     and the `ghcr.io` image. Python goes to PyPI (python-0.2.0).
4. **JPF.** Core depends on `net.sf.jpf:jpf:1.5-SNAPSHOT` from `lib/repository`. Publish the same jar
   as **`org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`** (LGPL; same bytes, a sources jar from its
   source, and a POM naming the original project), and switch core to it in 4.49.0. That also
   clears `versioning.md` §8's blocker.
   **Published late (#1657).** Core 4.49.0 reached Central naming this JPF before it was uploaded, so core did not
   resolve for anyone. No new core release is needed: `maven-central-jpf.yml` uploads the jar, sources and POM
   from `lib/repository` unchanged, plus a javadoc jar holding a README (a third-party republish has no API pages),
   signed, as one bundle built by `tools/release/central/jpf-bundle.sh`. It runs by hand on a tag
   `thirdparty-jpf-v1.5.0-unbbayes.1` (never on a push), in the `maven-central` environment, with one upload attempt
   and no retry; the Portal then waits for the maintainer's Publish. **Why a new tag prefix:** a `v*` tag is a core
   release tag (Build, docs and `check-tag.sh` treat it as one), and `v4.49.0` is fixed and cannot carry the workflow.
   The maintainer must add `thirdparty-*` to the environment's tag policy and to the "release tags" ruleset once.
   **Guard against a repeat:** before any core upload, `check-deps-on-central.sh` resolves the pom's compile and
   runtime dependencies with Central as the only repository and an empty local repository, and fails naming what is missing.
5. **What each upload contains** (Central's rules): the jar, a `-sources.jar`, a `-javadoc.jar`
   (doclint off, so old Javadoc doesn't fail the build), `.asc` GPG signatures and checksums for
   each file, and a POM with name, description, url, licence, developers and scm. The root POM's
   `url` (still SourceForge) and the dead `ciManagement` and `distributionManagement` entries are
   updated in the same change.
6. **How:** a `release` Maven profile with `maven-source-plugin`, `maven-javadoc-plugin`,
   `maven-gpg-plugin` and Sonatype's `central-publishing-maven-plugin`, plus the §8 enforcer check.
   A GitHub workflow runs it **by hand on a final tag** (`v*` for core, `mcp-v*` for MCP, `learning-v*` for Learning), in a
   GitHub **environment `maven-central` with Rommel as required reviewer**, limited to those tags.
   For core it runs at **step 1 of the three-step cut** (`versioning.md` §8), because the carried
   modules pin that core in step 2: push the tag, then `gh workflow run maven-central.yml --ref
   v4.49.0`. There is no tag-push trigger (a release candidate or a mistaken tag must not start an
   upload) and no trigger on the GitHub release (at step 3 the version is already on Central). The job
   refuses a tag that isn't `v<major>.<minor>.<patch>`, a tagged commit whose `pom.xml` is a
   `-SNAPSHOT` or names another version than the tag, and a tagged commit that is not the tip of
   `release/<version>` (#1510, #1634, `tools/release/central/check-tag.sh`; the first `v4.49.0` pointed at main). So nothing reaches Central without his approval of that run, the same rule as
   deploys. The plugin uploads one bundle; publishing can be manual in the Portal at first
   (`autoPublish=false`), then automatic once the first releases look right. Central releases can't
   be deleted or replaced, so the first uploads are checked by hand.
7. **4.48.85 isn't republished.** It was built as `br.unb.cic` with the JPF snapshot inside. Changing
   either makes artifacts that differ from the tag. The first Central release is **core 4.49.0**.
8. **No snapshots on Central.** Development builds stay local or in CI.

## Rommel's steps (agents never handle the key or the tokens)

1. Create a Central Portal account (central.sonatype.com, sign in with GitHub).
2. Add the namespace `org.unbbayes`. The Portal shows a verification key; add it as a **DNS TXT**
   record on `unbbayes.org` in Cloudflare, then press Verify.
3. Generate a GPG key for UnBBayes releases on his machine, and publish the **public** key to a
   key server (keyserver.ubuntu.com or keys.openpgp.org). Keep the private key and its passphrase
   in his password manager.
4. Generate a Portal **user token**.
5. In GitHub (UnBBayes/unbbayes → Settings → Environments), create the environment `maven-central`
   with himself as required reviewer, and add four environment secrets: `CENTRAL_TOKEN_USER`,
   `CENTRAL_TOKEN_PASSWORD`, `MAVEN_GPG_PRIVATE_KEY` (the armoured key) and `MAVEN_GPG_PASSPHRASE`.
6. For each release, at step 1 (the tag is pushed): approve the `maven-central` run; at first, press
   Publish in the Portal after checking the deployment.

**Status (2026-12-12): steps 1–5 are done.** The namespace `org.unbbayes` is Verified. The
`maven-central` environment has Rommel as required reviewer and allows deployments only from tags
`v*` and `mcp-v*`. The four secrets are present. On 2026-12-14 Rommel added `learning-v*` (Learning
on Central, #1482) and `thirdparty-jpf-v*` (the JPF jar, #1657).

Under the three-step cut (versioning.md §8), core goes to Central at **step 1**. The run is
dispatched on the tag itself: `gh workflow run maven-central.yml --ref v<version>` (#1510).

### When the run fails (#1639)

The publish workflow has two Maven steps, so that the bundle is uploaded at most once per run:

1. **Resolve and package** (`mvn -P release -DskipTests verify`) runs through the CI retry shim
   (`tools/ci/mvn`), which runs it again, up to 3 times, when a *download* failed, with resolver timeouts of
   15 s to connect and 60 s per request. Nothing leaves the runner. If this step fails, nothing was uploaded:
   dispatch the workflow again.
2. **Upload** (`MVN_SHIM_RETRIES=0 mvn -P release -DskipTests deploy`) is one attempt, with no resolver
   timeout. A slow answer from Central after it accepted the bundle must not look like a failure that is retried.

If step 2 fails, **a person checks the Central Portal (Deployments) before any re-dispatch**: a deployment for
this version may exist even though the run reports an error (for example when the answer was lost). Publish it,
or drop it, as the Portal shows, and only then run the workflow again.

### Verifying signatures

Every artifact on Central is signed with the UnBBayes release key:

| | |
|---|---|
| Key | RSA 4096, key ID `9EC908EC9EE2E1A7`, expires 2029-12-11 |
| Fingerprint | `5E0F FF8C 50F9 740A 3306 8D59 9EC9 08EC 9EE2 E1A7` |
| Published on | keyserver.ubuntu.com, keys.openpgp.org |

```sh
gpg --keyserver keys.openpgp.org --recv-keys 5E0FFF8C50F9740A33068D599EC908EC9EE2E1A7
gpg --verify unbbayes-<version>.jar.asc unbbayes-<version>.jar
```

Two earlier keys, `AF74A9B8889FFA8E` and `34DA14AF743E8647`, are revoked and published as revoked.
Nothing was ever signed with them, so a signature by either one isn't from UnBBayes.

## Implementation (issues for the PM; release in brackets)

1. **Namespace and coordinates** [core-desktop-next, 4.49.0]: the groupId moves to `org.unbbayes`
   in every POM (core, modules, plug-ins, MCP, web server), plus the POM metadata of decision 5 and
   the docs' coordinates. Size M.
2. **JPF as `org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`** [4.49.0]: the rename in
   `lib/repository`, its sources jar, and core switched to it. Size S.
3. **The `release` profile and the publish workflow** [4.49.0], with the §8 enforcer check, and a
   dry run that builds and signs a bundle with a throwaway key in CI without uploading. Size M.
   Needs Rommel's steps 1–5 before the first real run.
4. **MCP on Central** [mcp-1.1.0]: depends on core 4.49.0 from Central. Size S. The `release` profile and dry
   run are in (#1477); the publish is `maven-central-mcp.yml`, run by hand on `mcp-v<version>` the same way
   (tip of `release/mcp-<version>`, `mcp/pom.xml` final and equal to the tag, dependencies resolve from
   Central), in the same environment (#1673). Its real run waits for the JPF jar (#1657) and the release go.
5. **One issue per plug-in** in its team's release; for those with `lib/repository` jars, first
   the third-party jars (licences checked) or a replacement. Sizes vary.
   - **Learning** [learning-1.15.0] (#1482): `unbbayes.learning` and `unbbayes.learning.incrementalLearning`.
     Their `release` profiles build the bundles; flatten writes the published POMs without test-scope
     dependencies, and `check-published-pom.sh` refuses a POM with a SNAPSHOT or a test-scope dependency
     (#1686). The dry run is `dry-run-learning.sh`. The publish is `maven-central-learning.yml`, run by hand
     on `learning-v<version>`, which must be the tip of `release/learning-<version>` with Learning's POM
     final and equal to the tag; incrementalLearning's version must be final too and its Learning
     dependency must be that version. One run uploads both bundles, Learning first. In the Portal, publish
     Learning's deployment before incrementalLearning's, or both together, never incrementalLearning alone:
     it depends on that Learning version, which must be on Central for it to resolve. Until #1642 puts the
     core's tests jar on Central, the run builds the core from the tagged commit so that the test-scope
     dependency resolves; nothing built against it is published. Learning 1.14.11's tag predates all
     this, so 1.15.0 is the first Learning version on Central.
   - **The Plug-ins team's plug-ins** [plugins-p2] (#2040, the template for the splits of #1481): one list,
     `tools/release/central/plugins.txt`, names the plug-ins to publish, in order. Each listed plug-in pins a
     released core with the `unbbayes.core.release` property and has Learning's `release` profile (enforcer,
     sources, javadoc, signing, flatten, Central publishing with autoPublish off); metaphor is the first. The dry
     run is `dry-run-plugins.sh`, in `maven-central-dry-run.yml`. The publish is `maven-central-plugins.yml`, run by
     hand on the team's tag `plugins-v<core>-p<n>` (as `plugins-v4.49.0-p1`), which must be the tip of
     `release/plugins-<core>-p<n>`; `check-tag.sh plugins` also checks that every listed plug-in has a final
     version and pins the tag's core. One run uploads every listed bundle, in order, one attempt each. **Rommel adds
     `plugins-v*` to the `maven-central` environment's tags once.** Adding a plug-in: give it the profile, add it to
     `plugins.txt` and its `pom.xml` to the dry run's paths, in one PR (the note on #1481 has the steps).
   - **A pin on a SNAPSHOT (#1438).** On the way to a new major version, the modules pin `main`'s own core, because no
     released core takes them. Then the dry runs of Learning and of the plug-ins are skipped with a warning, but on a
     Learning or plug-ins tag they fail. As soon as the pin names a released core, they run again.
     MEBN Learning's bridge check goes on: it takes the core of the same commit, and MEBN too as long as the released MEBN is
     made for another major version than the pinned core. On a MEBN Learning tag it stops and names what is missing.

## Alternatives considered

- **`io.github.unbbayes`.** Verification needs no DNS, but the coordinates tie the project to
  GitHub. Kept as the fallback if DNS verification fails.
- **GitHub Packages.** Maven users need a GitHub token even to read public packages, and every
  consumer must add a repository. Rejected.
- **Republishing 4.48.85.** Rejected (decision 7).

## Risks

- **Irreversible uploads.** A wrong POM stays on Central for good; mitigated by the dry run, manual
  publishing at first, and Rommel's approval of each run.
- **Key custody.** The private key lives only in Rommel's password manager and the environment
  secret; a leak means revoking it on the key server and rotating the secret.
- **Third-party jars.** Re-publishing `guess:*` and `tuffy` needs their licences checked; some may
  not allow it, and those plug-ins then stay off Central.
