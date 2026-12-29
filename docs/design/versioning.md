# Versioning and breaking changes across the projects

**Status:** In review (ADR) · **Issue:** #1372 · **Updated:** 2026-12-23 (§3: no notice period for the Java API, #2873); 2026-12-12 (§8 added: released dependencies only, and carried modules released first; §5 correction note)

Rommel asked: *"Did the PMs think about when to makes sense to move to new major release, like moving
core from 4.X.Y to 5?"*, then *"Yes, write the ADR"*. Until now, the roadmap's `core-5.0` cites
"triggers 1, 3", but no document lists the triggers. This record does, for every project.

## Decisions (recommended)

1. **Semantic versioning per project**, each with a written public contract (§1). A major release
   happens only when a numbered trigger (§2) fires. Nothing else counts as a reason.
2. **Raising the minimum Java runtime is a major change for core** (trigger 2). So `--release 21` is
   **core 5.0's first step**, not a 4.x release (§5).
3. **A Java API is removed only in a major release**, with no notice period before it. Each removed or
   changed API has a row in the migration guide, and earlier versions stay available for download.
   Raising the minimum Java runtime also happens only in a major, with no notice period. The other
   contracts keep one minor release and 3 months, and REST v1 keeps 6 months and two minors (§3).
4. **Core moves to plain semver after 4.48.85**, which keeps its number. The next core release is
   4.49.0 for features, or 4.48.86 for fixes only. The plug-ins move too (§4); Shou agreed (§7).
5. **Plug-ins declare the core range they need** in their JPF descriptor. The core's descriptor
   version follows the Maven version, and #1048's API check guards the plug-in-facing packages (§6).
6. **Final releases depend only on released versions** (§8): no `-SNAPSHOT` anywhere in what a final
   release of core, MCP, Web, Python or a plug-in builds against. Release candidates may, if their
   notes say so. A build check enforces it on release builds and tags.

## 1. Projects and their public contracts

| Project | Version today | Public contract (a break needs a major) | Not part of the contract |
|---|---|---|---|
| **core** (library, desktop, `actions`) | 4.46.66 on `main` (shipping: 4.48.85) | the plug-in-facing API (JPF extension points and the classes plug-ins import: #1048's list); the action registry (names, arguments, result fields: MCP, web and the assistant use it); file formats it reads and writes (`.net`, XMLBIF `.xml`, `.dne`); the launcher's command line; the minimum Java runtime | Swing layouts, menus, internal classes outside #1048's list, log output |
| **modules and plug-ins** (MEBN, PR-OWL, learning, medg, …) | each its own (for example prs.mebn 1.13.10) | each plug-in's own extension points and file formats (`.ubf`, PR-OWL `.owl`), plus the **core range** it declares (§6) | its GUI |
| **web** | 1.0.0-rc1 | REST `/api/v1` (#1329, with its own §4 rules); the self-hosted configuration (environment variables, `auth.mode`); database migrations are forward-only | the WebSocket protocol (client and server ship together), the UI |
| **mcp** | 0.2.0 | tool names, argument schemas and result shapes (from the action registry, plus MCP-only tools); the server's flags; the bundle manifest | tool descriptions' wording |
| **python** | not released | the `unbbayes` package's public functions and classes; the supported Python versions; it follows REST v1's major | private modules (`_…`) |
| **learning** | 1.14.10 (its plug-in; next: 1.14.11) | its algorithms' names and parameters in the action registry, and its file formats (data readers) | scores' internal tables |

**Numbers that change with a bug fix aren't a break.** A fix that moves beliefs beyond a parity
case's tolerance updates the corpus in the same PR, under `gate:tl`, with the reason in the
changelog (#1329 §6). It's a patch or a minor, not a major.

## 2. Breaking-change triggers

A **major** release is needed when, and only when, a change does one of these to a project's public
contract (§1):

1. **The plug-in API.** It removes, or changes incompatibly, a plug-in-facing class, method or
   extension point. #1048's check (japicmp) reports it as a binary or source break.
2. **The minimum runtime.** It raises the minimum Java version (core and modules), or drops a Python
   version (python).
3. **Model semantics plug-ins rely on.** It changes identity, equality or threading in the model: for
   example node equality by id instead of name (#37), or the Swing types removed from the model (#54).
4. **Files.** It saves a file that earlier releases of the same major can't open, or it stops reading
   a format. Writing an optional element that old readers ignore is a minor.
5. **Names.** It removes or renames an action, argument, result field, CLI option, MCP tool or REST
   endpoint or field, or changes a status code. REST v1 has its own rules and one announced exception
   (#1329 §4).
6. **Configuration.** It removes or renames a setting that self-hosted installs or plug-ins use, or
   changes a default in a way that changes behaviour (for example `auth.mode`).

`core-5.0`'s "triggers 1, 3" now resolve: the plug-in API (#1048, #1049) and the Swing-free model
(#54, #37). With decision 2, trigger 2 joins them (§5).

**Why the minimum runtime counts as major** (trigger 2):
- **Who it breaks:** anyone who embeds the core library, or runs the jar on Java 8 to 20. Class files
  built with `--release 21` don't load on an older JVM.
- **Who it doesn't break:** desktop users who use the bundled runtime aren't affected, and plug-ins
  compiled for Java 8 still run on 21.
- **Why major anyway:** the version number is the only signal a library user gets. Spring 6 and
  Hibernate 6 made the same call.
- **The alternative** (a 4.x minor, as Jackson 2.x did) is cheaper. But it would let a Maven
  dependency update break a Java 11 build with no warning, so this record doesn't recommend it.

## 3. Deprecation policy

- **The Java API: removed only in a major, with no notice period.** This is the plug-in-facing API
  of §1: extension points and the classes plug-ins import. No earlier release has to deprecate it first.
  Instead:
  - every removed or changed API has a row in the [migration guide](../developer/migrate-plug-in-to-5.md) (#1050): what it was, what replaces
    it, and the last 4.x (or N.x) release that has it. The major doesn't ship without the guide;
  - earlier versions stay available for download.

  Rommel decided this on 2026-12-23 ([#1049](https://github.com/UnBBayes/unbbayes/issues/1049#issuecomment-8006676402)): *"no need for this 3 month notice. We do not
  have a big user base and they can always continue to use previous versions if they prefer, so move
  on without any worry."* Until then, this rule asked for one minor release and at least 3 months.
  His words are about the 3 months; dropping the minor release too is the [Uber TL's reading](https://github.com/UnBBayes/unbbayes/issues/1049#issuecomment-8006841449)
  of his reason.
- **Raising the minimum Java runtime** (trigger 2) happens only in a major, with no notice period. The
  major's release notes and the migration guide (#1050) name the new minimum and the last release that
  runs on the old one. This is the [Uber TL's reading](https://github.com/UnBBayes/unbbayes/pull/2890#issuecomment-8007441327) too: Rommel's words are about the
  3-month notice for the API.
- **The rest of §1** (actions, MCP tools, file formats, the launcher's command line, settings, the
  Python package and dropping a Python version) is deprecated in a minor release first. The major that removes it comes at least one
  minor release and at least 3 months later. REST v1 keeps its longer window: 6 months and two minors.
- **How it's marked:**
  - Java (optional, when the replacement already exists): `@Deprecated` and a Javadoc `@deprecated` tag
    that says *since* which version, *why*, and *what to use instead*. While core compiles with
    `--release 8`, the annotation's `since` and `forRemoval` attributes aren't available (they're
    Java 9), so the Javadoc carries them.
  - Actions and MCP tools: a `deprecated` note in the tool description, and a warning field in the
    result.
  - REST: `Deprecation` and `Sunset` headers (#1329 §4).
- **How it's announced:**
  - a "Deprecated" section in `RELEASE.txt` and in the release notes;
  - the migration guide (#1050) for anything plug-ins use;
  - a news post before the major ships.
- **Core 5.0 (#1049):** the name-based node lookups and Swing-typed methods are removed in 5.0 itself,
  with their rows in the migration guide (#1050) and the project's own plug-ins migrated in the same
  release. No 4.x release has to deprecate them first.

## 4. Numbering for core and the plug-ins

- **Today:** every component, core and each plug-in, is numbered `major.features.bugs`, where
  features and bugs are running counts since the component's first release (README.txt, "CREATING A
  RELEASE"; the header of `tools/release/versions.txt`, #475). `RELEASE.txt`'s FEATURE LIST and BUG
  LIST carry the counts. The release now being cut (#1027) is 4.48.85 by those
  counts: `RELEASE.txt` on `main` runs to feature 48 and bug 85. `versions.txt` (4.47.83), the
  `RELEASE.txt` header and the pom are updated to it by #1027's release work. The numbers say how much changed, not whether it's compatible,
  so a plug-in range (§6) can't be written against them.
- **Recommendation: plain semver for core and every plug-in from the release after 4.48.85.** Shou
  agreed (§7).
  - **4.48.85, the release now being cut, keeps its number.** If entries land before #1027 cuts it,
    it takes their count, and the next numbers below shift to match.
  - After it:
    - a release with any feature is **4.49.0**, then 4.50.0, …;
    - a fixes-only release is **4.48.86**, …;
    - the first major is **5.0.0**.
  - Numbers keep increasing, so nothing collides with an old tag.
  - **Plug-ins:** each plug-in's next release bumps its own minor (features) or patch (fixes only)
    from its current number in `versions.txt`, and its major only on a §2 trigger. `versions.txt`
    keeps one line per component, with no counts. Its rule for a plug-in's base number (the higher
    of `RELEASE.txt` and its pom at the SVN import) is retired, since every plug-in has a base by now.
  - `RELEASE.txt` keeps its FEATURE LIST and BUG LIST, numbered per release instead of as running
    totals.
  - **Fragments decide the next version** (the Uber TL's ruling, 2026-12-24, #2797). Since Core 4.52.0's
    cut, a pull request adds a file in `release-notes/` and leaves `versions.txt` alone. `tools/release/fragments.py
    assemble` works out the number at release prep: the last released version, raised by the highest type among the
    component's fragments. A number raised by hand stays if it is higher. A major needs `--allow-major`, and a release
    branch refuses a fragment that asks for more than the version it ships.
    - **Until then main shows a changed plug-in with the number it had after the last release.** So that number doesn't say
      whether a plug-in changed: `fragments.py next` does. A ZIP built from main isn't published.
    - `--check-shipped-notes` fails on a release branch or tag while a fragment of what it ships is left.
  - **Every version that ships gets a section** (the Uber TL's ruling, 2026-12-17, #2318). Any version of a
    module that a release publishes in a ZIP has a `RELEASE.txt` section, even one that only says "released with
    UnBBayes 4.49.0, no bug fixes or features". v4.49.0 shipped 17 module versions without one.
    - The pre-tag check is `python3 tools/release/set_versions.py tools/release/versions.txt --check-shipped-notes`
      (#2319). It fails when a module's `versions.txt` version, or a version that a published final release
      shipped (its `<artifactId>-<version>-dist.zip`, or the core's ZIP), has no section.
    - **Baseline: v4.49.0** (the Uber TL's ruling on #2319). Every version shipped in v4.49.0 or in a release
      published after it must have a section; older releases aren't checked (their gaps are #2321). The check
      reads the published final releases with `gh`, from v4.49.0's publish time on; `--since all` counts every
      release.
    - It runs in the Build workflow on `release/**` branches, release tags and pull requests into a `release/**`
      branch (#2360), so a pull request that drops a section fails before it merges, a release branch is red
      while it fails, and the TL's pre-tag GO needs it green. It isn't run on `main` or on other pull requests, where
      `versions.txt` may name the next patch, which has no section until its release.
    - A frozen section (above) is never renamed to fix this: the missing version gets a new section of its own.
  - **A core release may carry an older plug-in** (the Uber TL's ruling, 2026-12-23, #2856). A plug-in can be cut or
    published again between a core release's cut and its tag: 4.51.0 carries MEBN 1.23.0, and MEBN 1.23.1 was cut
    before its tag. On a core release branch (`release/x.y.z`), in pull requests into it and on its tag:
    - a whole `RELEASE.txt` section may be missing when `versions.txt` names an older version of that module
      (`--check-frozen-pr`, `--check-shipped-notes`);
    - `versions.txt` may name an older released version of a plug-in, never of the core (`check_version_steps.py`).
    - the core's own number is compared with core releases up to the branch's version. A patch of an older line,
      such as 4.51.1, still passes when 4.52.0 is cut or released already (#3290).

    An edit inside a frozen section still fails, and so does dropping the section of the carried version or an older
    one. Each check prints a line for every case it lets through. On main nothing changes, and on product branches
    only the next rule applies.
  - **A plug-ins release may carry an older plug-in that it doesn't ship** (#3232, #4274). Two plug-ins releases can be
    open at once: `plugins-4.54.1-p6` shipped two samplers while `plugins-4.54.0-p7` had cut MLN 1.0.9. On
    `release/plugins-x.y.z-pN`, in pull requests into it and on its tag, `versions.txt` may name an older released version
    of MEBN and Learning, and of a plug-in whose line is still the one at the core tag `vx.y.z`. A plug-in that the
    release raises is checked in full.
  - **A release isn't asked for notes published after its cut** (the Uber TL's ruling, 2026-12-23, #3065). On every
    release branch (`release/**`), in pull requests into it and on every release tag, `--check-shipped-notes` doesn't
    ask for a published version newer than the one in that branch's `versions.txt`, and prints a line for each one it
    lets through. The version in `versions.txt` and every older published one still need their section. Where the
    check is run for main, or without `--target`, every published version needs one. `--check-frozen-pr` keeps the
    rule above: a product branch never removes another module's section.
  - **Main takes the final notes before the tag** (the Uber TL's ruling, 2026-12-24, #3112). A pull request into main may
    change the section of a cut release to exactly the one on its release branch, the whole section; any other edit still
    fails `--check-frozen-pr`. `--compare-notes release/4.51.1` compares the two on GitHub and names each difference. The
    captain runs it before the tag: after it, `--check-frozen` stops every merge into main until they are equal. For a
    release that is tagged already, main may be the right side: compare with the module's own tag first.
  - **A release branch may keep the notes it was cut with** (the Uber TL's ruling, 2026-12-24, #3170).
    `plugins-v4.50.0-p3` was cut before Core 4.51.0 and tagged after it, so its 4.51.0 section was older than the released
    one. On a release branch or tag, and in pull requests into a release branch, `--check-frozen` lets a section differ
    from the newest Core tag if it is exactly the copy the branch got at its cut, the merge base with main, or is missing
    in both. It prints a line for each one. Any other difference still fails, and if the cut can't be found, every
    difference does. On main nothing changes.
  - **A cut plug-ins branch counts as cut** (#3079). `release/plugins-4.50.0-p3` ships many modules, and its name has none of
    their versions. So both checks read its `pom.xml` files: from the cut on, a module with a final version there
    (no `-SNAPSHOT`) has its `RELEASE.txt` section of that version frozen, and main may take the module's next version.
  - **A release is checked with main's scripts** (the Uber TL's ruling, 2026-12-24, #3279). A release branch keeps the
    scripts it was cut with, and those don't know the releases made since. So on release branches and tags, and in pull
    requests into a release branch, `tools/release/release_checks.py` fetches main's newest commit and runs that commit's
    checks on the branch's files. The log starts with `Release checks from main at <commit>`. If main can't be fetched, the
    check fails. The scripts' own unit tests stay the branch's.
    - **On a product's branch or tag, `--check-shipped-notes` asks only for that product's own modules**, as the version
      steps do. A plug-ins release asks for every plug-in. Main and a core release ask for every module.
    - **On a release, `--check-core-version` reads the core that each module is built with** (`unbbayes.core.version`,
      #4169). On a core release it must be that core. On any other release it is this tree's core, a SNAPSHOT from main
      included, or a core with a final number: a plug-in may be built for an older one.
    - **Every module is built and tested on `main`'s core; only its release is built on a released one** (#1438). The first is
      `unbbayes.core.version` in its `pom.xml`, the second `unbbayes.core.release`. So a module on `main` may use what is new in
      the core, and from then on a 4.x release of it starts at its newest 4.x tag. **MEBN and the Protégé module wait with that**
      until MEBN 1.27.0 is published. The job `modules-released-core` builds and tests both on the released core, MEBN's golden
      tests included: every night on `main`, on each push to `release/mebn-1.*`, and by hand (Actions, *modules on the released
      core*). The link check isn't enough there, because a method can exist in the released core and give another answer, and
      the other jobs of the branch test on `main`'s core. **The technical go for MEBN 1.27.0 needs this job green at the tagged
      commit.** If it fails because something exists only in `main`'s core, that change or test doesn't belong in 1.27.0.
      When 1.27.0 is published, the job goes.
    - **If a change on main turns a release branch red by mistake**, fix main and run the failed job again: it fetches main
      again. If that can't wait, the captain pins the branch: `tools/release/checks-commit.txt`, with a commit of main on
      the first line and the reason on the second. The job's summary shows the pin, and the captain names it when asking
      for the technical go. Delete the file before the branch is merged into main: the checks refuse it there.
    - **A tag can't get a pin**, because a new commit would end the technical go. Fix main first, then run the tag's failed
      job again.
    - Branches cut before this rule keep their own scripts.
- **The JPF descriptor follows.** The core's plug-in descriptor (`unbbayes.util.extension.core`) takes
  the Maven version from that release on. Today it's set by hand, and plug-ins import versions from
  4.11.4 to 4.22.19.
- **The alternative** is to keep the counts and document them. It's cheaper today, but the counts
  would still have to be explained at every major, and plug-in ranges stay meaningless. Not
  recommended.

## 5. Where `core-java-21` goes

- **The recommendation:** core 5.0 starts with Java 21. The work in today's `core-java-21` becomes
  **5.0's first milestone**:
  - step a stays in 4.x: one declared `--release 8`, which isn't a break and already rides
    `core-robust-edges` (#1327);
  - `--release 21`, the SecurityManager removals and the JDK 25 CI follow in 5.0.

  The plug-in API work (#1048, then #1049's removals, #54 and #37) lands in the same 5.0. Plug-in
  authors then migrate once, for both.
- **Requirement: migrate every dependency Java 21 or 25 breaks** (Shou's condition, §7). Before 5.0
  ships:
  - an inventory of the libraries and calls that break on Java 21 or 25: at least JPF (the plug-in
    loader), log4j 1.2, the OWL API and Protégé 3 used by the PR-OWL modules, the SecurityManager
    calls, and any others the JDK 21 and 25 builds turn up;
  - one tracked migration issue for each, closed before the release;
  - the #916 plug-in re-check green on JDK 21 and 25.

  The inventory is 5.0's M0 first task. It's filed by the PM as an issue under `core-5.0`.
  **Done:** [What Java 21 and 25 break](java-21-inventory.md) (#1433).

  > **Correction (2026-12-12).** Two facts above were wrong when written. The decisions don't change.
  > - **No SecurityManager calls are left.** On `main` no Java file calls or names `SecurityManager`, so
  >   there is nothing to remove. The inventory should confirm this with the JDK 21 and 25 builds and
  >   record it, instead of filing a migration issue. This also corrects §7's "Trigger 2" line.
  >   Trigger 2 doesn't depend on it: it is about the minimum Java version (§2).
  > - **The PR-OWL 2 modules use Protégé 4.1 with OWL API 3.1, not Protégé 3.** They are
  >   `unbbayes.gui.mebn.ontology.protege`, with `protege.version` 4.1.0.b213 and
  >   `org.semanticweb.owl.owlapi` 3.1.0.1620. Protégé 3.2 appears only in the old core POMs copied
  >   into `mvn_lib/` of the datamining and incremental-learning modules. The inventory should list
  >   "Protégé 4.1 and OWL API 3.1", and check whether anything still uses those `mvn_lib` copies.
- **Why not keep Java 21 in 4.x:** that only works if trigger 2 is rejected (see §2).
- **Why not fold everything into one big 5.0:** with Java 21 as its first milestone, 5.0 can start as
  soon as the runtime work is ready. The API work follows inside the same major, behind #1048's check.

**Effect on Core's order** (`sequence.md`, "Order per team", #1345):
- before: … `core-io-uai` → `plugins-p12` (soft) → `core-java-21` → `core-causal-1` → … → `core-5.0`;
- after: … `core-io-uai` → `plugins-p12` (soft) → **`core-5.0`** (M0 Java 21, M1 guard rails #1048,
  M2 refactor #54/#37, M3 removals) → `core-causal-1`, `core-dbn-1` and `core-desktop-polish` as 5.x
  minors.

#1049 is part of 5.0, delivered with the migration guide (#1050). No 4.x release has to carry its
deprecations first (§3, 2026-12-23).

**Edits the PM makes to #1345 once Rommel decides:**
1. `core.md`:
   - remove the `core-java-21` section, and move its milestones into `core-5.0` as M0;
   - change `core-5.0`'s title from "5.0 (if contracts break)" to "5.0: Java 21, Swing-free core,
     stable plug-in API";
   - replace "TL design (triggers 1, 3)" with "triggers 1, 2, 3 (`versioning.md` §2)".
2. `core.md`: `core-causal-1`'s "comes after `core-java-21`" becomes "after `core-5.0`", and its slot
   text becomes "a 5.x".
3. `core.md`: put #1049 in `core-5.0`, with the migration guide (#1050) (§3, 2026-12-23).
4. `sequence.md`: Core's order as above. Re-date the targets after `core-io-uai`.
5. `releases.md`: core's version line follows §4 (4.49.0 or 4.48.86 next; 5.0.0 for the major).
6. #1327: its release becomes `core-5.0` (M0). Step a stays in `core-robust-edges`.
7. The strategy (`portfolio.yaml`, agent-org): rename the release id `core-java-21` to `core-5.0`, or
   drop it. That's a PM PR, reviewed by the Uber TL.

If Rommel rejects trigger 2, only edit 7's id rename is skipped, and `core-java-21` stays a 4.x.

## 6. Plug-in compatibility

- **What a plug-in declares:** `<import plugin-id="unbbayes.util.extension.core" plugin-version="4.49.0"
  match="compatible"/>`, which in JPF means the same major and at least that version. #1434 checked this
  against JPF 1.5 on Java 21 and 25 (`PluginVersionMatchTest`): a 5.0 core refuses such a plug-in **at load,
  with a clear message**, not with a `NoSuchMethodError` in the middle of a session. A version without
  `match` means the same.
- **What doesn't protect a 5.0 core:** `match="greater-or-equal"`, and an import without a version. JPF
  accepts any later core for both, 5.0 included. On 2026-12-23, 80 of the 114 core imports in this
  repository's descriptors were like that (20 and 60), so those 4.x plug-ins would load on 5.0 (#3167).
- **Core 5.0 refuses the older ZIPs** (Uber TL, 2026-12-24, #3167). JPF alone would accept most of them, so UnBBayes
  applies the rule when it chooses the copies to load (`PluginCopies`, #2395), before JPF or our own loader starts. It
  changes nothing on a 4.x core:
  - a plug-in whose import of the core names another major version than the running core, or no version, or a
    plug-in that doesn't import the core at all, isn't loaded. The last two count as 4, and
    `match="greater-or-equal"` doesn't get around the rule;
  - a plug-in that needs a refused one isn't loaded either, and the message says which one is missing;
  - one message, in English and Portuguese, names every plug-in that has no copy that can be used, or whose newest copy
    can't be used, with its version, and says that it was made for UnBBayes 4 and needs a newer version. UnBBayes and the
    other plug-ins start normally;
  - it applies to plug-ins made by others too, so the migration guide (#1050) tells their authors what to change.
- **Our own plug-ins** move to `match="compatible"` one by one, each with its next version, and none gets a new
  version only for this. `tools/checks/plugin_imports.py` fails for a plug-in that ships without it, unless it is on
  the list in `tools/checks/allowlist.toml`. The list only gets shorter, and it is empty before 5.0 is cut (#1438).
- **What #1048 enforces in CI** (`tools/checks/plugin_api.py`; what it compares is in `tools/checks/plugin_api.toml`):
  - japicmp compares the packages that plug-ins use, and a script the core's extension points, with a released core: for 5.0 the
    last 4.x release, after that the last release of the same major. Whoever prepares a release of the core raises `baseline`
    there once it is published;
  - a binary or source break fails the build, unless the file accepts exactly that change, with its issue. It can only do that for the next major;
  - an addition passes;
  - the list of packages is checked in, so a change to it is reviewed (`gate:tl`). A plug-in of ours that uses another package
    fails the check too;
  - it can't see a method that is still there but behaves differently.
- **The project's own plug-ins** (in `modules/` and `plugins/`) are rebuilt and their tests run
  against every core change, as today in the `modules` and `plugins` jobs. A 5.0 release ships only
  when all of them are migrated (the release gate: "every plug-in and module works").

## 7. Shou

Shou is the principal maintainer of core and most plug-ins: MEBN, PR-OWL 1 and 2, SBN, learning,
sampling, LPE, NoisyMax, MEDG and datamining. That's from the SVN history since 2019, where he made
most human commits in each of them. His current work is PR-OWL 2 text mode. (The early Spring Boot server,
`unbbayes.server.springframework.boot`, was retired in 4.50.0, #1564; REST API v1 replaces it.) Decisions that change
contracts in his areas need his agreement, as `core-5.0` said.

**His agreement is given.** Rommel recorded it on 2026-12-12, after talking with him. It covers the
changes in this record, the move to newer Java included, so it no longer gates core 5.0 or the
plug-ins' switch to semver. **Shou's one condition:** a newer Java may break library dependencies, and
they must be migrated and their problems fixed. That's a requirement on core 5.0 (§5). The points his
agreement covers:
- **Trigger 3 and the 5.0 refactor** (#54, #37): core's model is his, and MEBN, SBN and MEDG
  subclass its nodes.
- **Trigger 2:** the Protégé-based modules install a SecurityManager (`ProtegeBundleLauncher`), and
  that call has to go for Java 21. (Corrected 2026-12-12: the call is already gone; see the correction
  note in §5.)
- **§4 and §6:** the numbering change covers his plug-ins' own versions, and every plug-in descriptor
  needs the new range form at the first semver release.
- **File formats** (trigger 4): `.ubf` and PR-OWL are his.
- **REST v1 and the Spring Boot server:** settled (2026-12-12, via Rommel). Shou knows the project
  moves forward with the new web server and its REST v1 (#1329), not his SVN Spring Boot server. He
  doesn't plan to resume that server soon; when he does, he may contribute to the new one.

## 8. Released dependencies only

**Decision (Rommel, 2026-12-12: "Yes, lets use that rule").** Found while cutting 4.48.85 and Web 1.0.0
rc2: Web rc2 builds core and the MCP module as `-SNAPSHOT` from the same tree (#1453, #1470), and MCP
1.0 needed a release branch to bundle the released core (#1471).

- **Final releases** of core, MCP, Web, Python and every plug-in depend only on **released**
  versions: no `-SNAPSHOT` in the release's own version, in a dependency, in a plug-in or parent
  version, or in a jar a package bundles. "Released" means tagged and published as a GitHub release
  today, and on Maven Central once that ships (`docs/design/maven-central.md`).
- **Release candidates** (`-rcN`, alphas, betas) may use snapshots, and their notes **must say which**
  (as Web rc2's changelog does).
- **Enforced by the build.** A `release` Maven profile runs maven-enforcer's `requireReleaseDeps`
  (with `onlyWhenRelease=false`, so it also checks the project's own version) and
  `requireReleaseVersion`. Every release workflow runs with that profile when the tag is a final
  release (no `-rc`, `-alpha`, `-beta`), and fails otherwise. Python: the wheel's metadata pins only
  released versions, and a release job fails on a dev or local version.
- **How a project gets there.** Cut a release branch and set its dependency versions to the released
  ones in a release commit, as #1471 does for MCP. `main` keeps the development versions (§4), so
  nothing on main pins an old release.
- **Order.** A project's final release waits for the releases it depends on: Web 1.0.0 final needs a
  released core and MCP module (#1452), and Python 0.1.0 needs a released Web (agent-org#59).
- **A plug-in's final ZIP links against the released core it targets** (#2335): run
  `tools/plugin-check/check-released-core.sh` on the final ZIPs, a release-kit step described in
  [tools/plugin-check](https://github.com/UnBBayes/unbbayes/blob/main/tools/plugin-check/README.md#against-the-released-core-release-kit). Release branches run it
  in CI too.
- **The same commit gives the same ZIP** (#3058), for the plug-ins whose POM sets `project.build.outputTimestamp`
  (MEBN from 1.24.0): every file in the jar and the ZIP gets that one time. The value is a constant, not the release's
  date, so a release doesn't change it. **Before the tag, compare checksums.** Build the ZIP from a fresh clone of the
  commit to be tagged, with an empty local repository, the same JDK major version and a umask of 022 or 002 (the ZIP
  stores file permissions, and 077 gives other ones). In the clone's root folder:

  ```bash
  REPO="$(mktemp -d)"
  # the core first: the plug-in's tests need its tests jar, which is not on Maven Central
  mvn -Dmaven.repo.local="$REPO" -DskipTests clean install
  cd modules/unbbayes.prs.mebn
  mvn -Dmaven.repo.local="$REPO" -Prelease -DskipTests clean package assembly:single
  shasum -a 256 target/*-dist.zip
  ```

  The checksum must be that of the ZIP that was tested. If it differs, don't tag; compare the two ZIPs file by file, and
  the jar inside. Always build with `clean`: a file left in `target/classes` goes into the jar.
- **Carried modules are released first** (Rommel, 2026-12-12: "let's always make sure we release the
  plugin before the core makes it available then"). Every module a Core release carries with its own
  version (Learning, each plug-in, the Assistant) is released on its own before the Core release
  that makes it available goes final: its own tag (for example `learning-v1.14.11`), version, notes
  and release kit, with its reviewer's sign-off. Core's RC may still carry candidate builds, named
  in its notes.
  - **What "released" means for a module with no separate download:** a tag plus a published
    GitHub release with notes and the module's jar attached; Maven Central too, once the
    `org.unbbayes` namespace is live.
  - **The cycle, and how the cut breaks it.** A carried module builds against core (Learning 1.14.11
    on main depends on `unbbayes 4.49.0-SNAPSHOT`), so under this section its final needs a released
    core, while the rule above wants the module released before core goes final. The cut runs in
    three steps:
    1. **Core library: tag only.** Push the core tag (`v4.49.0`) from the release branch: no GitHub
       release, no bundle, no news. A tag push doesn't run the docs deploy (`docs.yml` runs on
       `release: published`) and doesn't mint a Zenodo DOI. Once the `org.unbbayes` namespace is
       live, this step also publishes the core jars to Maven Central. For this section, a
       module may pin a core that is tagged this way: the version is fixed, and the module's
       release build compiles core from that tag (as `mcp-packages.yml` does).
    2. **Modules.** Each carried module cuts its release branch from the core tag, pins that core,
       and ships its own tag, GitHub release (notes and jar), and kit, with its reviewer's
       sign-off. Their GitHub releases must not deploy the docs: the docs at those tags already
       describe 4.49.0. No release deploys its own tag's docs: *Docs site* deploys the pages of the releases that its manifest names
       (#2158, #3129), so the pages of 4.49.0 go live in step 3, when the manifest names its docs release. Each GitHub release still mints its own Zenodo DOI.
    3. **Core release.** The desktop bundle is built only from released core and released
       modules, so the enforcer passes. Then the GitHub release for `v4.49.0` is created with the
       bundle attached. That publication starts the docs deploy, and the news follows.
       The `v4.49.0` tag was cut at step 1, before the 4.49.0 pages and the carried releases' docs existed, and tags
       cannot move; so its own tree has older docs. Step 3 therefore also publishes a **docs release**:
       tag `docs-v4.49.0` on a reviewed commit of `release/4.49.0` with those pages, a GitHub release with
       `--latest=false`, after the core's release, so the live docs are the ones of that commit
       (`docs/developer/docs-on-release.md`).

    Core 4.49.0 counts as **released** only at step 3, when its GitHub release is published. Between
    steps 1 and 3 it stays active in the portfolio ("library tagged; final waits on its bundled
    modules"), and deploy checks and promotions don't treat the bare tag as a release. Step 3
    is the moment "the core makes it available". A module that needs nothing from the new core may
    instead pin the previous released core and ship before step 1.
- **Known blockers today:**
  - **core depends on `net.sf.jpf:jpf:1.5-SNAPSHOT`**, a jar kept in `lib/repository`. Core can't
    pass the check until that jar is published as a fixed version: rename it to a release number
    (for example `1.5.0-unbbayes.1`) in `lib/repository`, which is a pure rename if the bytes are
    the same, or move to a JPF release on Central if one fits. One issue, before 4.49.0 final.
  - **plug-ins with local-repository jars** (`guess:*` in datamining and MEBN, `tuffy` in MLN) are
    fixed versions already, so they pass this rule. They matter for Maven Central, not here.
- **4.48.85** shipped before this rule, with the JPF snapshot inside. That's recorded here, and it
  isn't re-cut.

## Decisions for Rommel

1. **Semver per project**, with the contracts in §1 and the triggers in §2. Accept?
2. **A minimum Java raise is a major** (trigger 2), so Java 21 starts core 5.0. Or keep it as a 4.x
   minor?
3. **Deprecation:** decided by Rommel on 2026-12-23 ([#1049](https://github.com/UnBBayes/unbbayes/issues/1049#issuecomment-8006676402)): no notice period for the Java API.
   It is removed only in a major, each removal has a row in the migration guide (#1050), and earlier
   versions stay available for download. Raising the minimum Java runtime needs none
   either, by the Uber TL's ruling. The other contracts keep one minor release and 3 months, and REST v1
   keeps 6 months and two minors (§3).
4. **Numbering:** plain semver for core after 4.48.85 (next 4.49.0 or 4.48.86), and for the plug-ins
   too. Or keep the counts?
5. **Placement:** `core-java-21` becomes 5.0's first milestone, with the order and the #1345 edits in
   §5. Accept?
6. **Shou:** his agreement is recorded as given (2026-12-12, via Rommel), with one condition: every
   library dependency that Java 21 or 25 breaks is migrated, with a tracked issue each and the #916
   re-check green, before 5.0 ships (§5). Accept?
7. **Released dependencies only** (§8): decided by Rommel on 2026-12-12 ("Yes, lets use that rule").
8. **Carried modules released first** (§8): rule given by Rommel on 2026-12-12, and the three-step cut
   accepted by him the same day ("Yes, accept it").
