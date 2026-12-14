# JPF replacement spike (#1734): step 1, what UnBBayes uses from JPF

Spike notes of Core team · implementer 2. Status: **step 1 (inventory) done; the three prototypes and their
measures follow** and are added to this page and posted on #1734. No production code changes in this issue.

## What JPF does for UnBBayes today

UnBBayes loads plug-ins through JPF 1.5 (`org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`, republished for Central in
#1657). Four things are in use:

| JPF feature | How UnBBayes uses it |
|---|---|
| Descriptors (`plugin.xml`) | 169 files; 134 declare `<requires>`, 192 `<import>` edges, 81 with `plugin-version`; a `<runtime>` section lists each jar (`<library type="code">`) and resource folders |
| Extension points | 14 declared (core: `InferenceAlgorithm`, `Module`, `PNIO`, `PluginNode`, `ProbabilityFunctionPanel`, `ResourceBundle`; MEBN: `KnowledgeBase`, `MEBNEditorPanel`, `MEBNIO`, `MEBNPluginNode`, `MEBNToolPanel`, `SSBN`, two user-defined LPD function points); every extension carries `parameter id="class"` plus a few strings (name, description, icon, category, builder) |
| Class loading | one class loader per plug-in, exporting its libraries (`<export prefix="*"/>`); `PluginManager.getPluginClassLoader` is used to instantiate the `class` parameter |
| Plug-in folder | `UnBBayesPluginContextHolder` scans `plugins/` (name configurable) and `publishPlugins(StandardPluginLocation...)` at start-up; a plug-in is a folder (or zip) with `plugin.xml` + jars |

Extensions in use, by point: Module 50, PNIO 49, MEBNEditorPanel 32, MEBNIO 29, InferenceAlgorithm 18, SSBN 16,
KnowledgeBase 11, ProbabilityFunctionPanel 10, ResourceBundle 4, PluginNode 4, MEBNPluginNode 4.

JPF API surface in the code (imports): `registry.PluginDescriptor` 14, `registry.Extension` 14, `registry.ExtensionPoint`
13, `Extension.Parameter` 10, `PluginManager` 10, `PluginRegistry` 3, `StandardPluginLocation` 2, `PluginPrerequisite` 2,
`Library` 2, `ObjectFactory` 2, plus single uses of `Plugin`, `PluginClassLoader`, `PathResolver`, `IoUtil`,
`IntegrityCheckReport`. 33 source files (core 8, `unbbayes.prs.mebn` 6, MEBN-protege, tests) plus `StandardPluginClassLoader`
(a patched copy of JPF's class in core). Almost all call sites are the per-point "plug-in manager" classes
(`CoreCPFPluginManager`, `CorePluginNodeManager`, `MEBNPluginNodeManager`, `KnowledgeBasePluginManager`, ...), which
read an extension's `class` and string parameters and instantiate it. So the replacement surface is small: a lookup
"give me the providers of point X with their parameters" and "a class loader for plug-in P".

JPF registry calls in the managers: `isPluginDescriptorAvailable` 24, `getPluginDescriptor` 15, `getExtensionPoint` 11,
`getPluginClassLoader` 1, `activatePlugin` 1 (the `registry.run(...)` hits are the unrelated assistant `ActionRegistry`).
`unbbayes.prs.mebn` is both a plug-in and the host of the MEBN extension points (plug-ins extending plug-ins).

## The two plug-ins of the spike

| | PR-OWL 2 (`unbbayes.gui.mebn.ontology.protege`, GUI) | LPE (`...inference.extension.JunctionTreeLPEAlgorithm`, non-GUI) |
|---|---|---|
| Descriptors | 8 `plugin.xml` (own, `unbbayes.core`, `unbbayes.prs.mebn`, UbfIO, UbfIO2, UbfIO2Simple, featuremodel, NetIO) | 10 (own, core, DneIO, GZIPNetIO, XMLBIFIO, NetIO, incrementalJT, valueTree, markov, option panel) |
| Extension points used | `MEBNEditorPanel`, `MEBNIO`, `Module`/`PNIO` ... (prs.mebn points) | `InferenceAlgorithm` (4: MAP, LPE, mutual-information and Bayes-factor edge strength) |
| Requires | core 4.21.18, `prs.mebn` 1.16.13 | core 4.22.19, `prs.bn.incrementalJT` 1.0.3 |
| Libraries | `<runtime>` lists 28 `library` entries; Protégé 4.1 jars (it expects OSGi: the plug-in README says "several adaptations had to be made", and a `resources/` folder holds jars Protégé loads through its own OSGi) | one jar |
| Distribution (baseline, release 1.2.12 / 2.0.2) | zip 39.9 MB, 58 jars, 706 files | zip 245 KB, 1 jar |

**Baseline already worth noting for the Felix option:** PR-OWL 2 embeds Protégé, which itself runs on Felix, so it is the
one plug-in where an OSGi host might remove an adaptation layer, and also the one most likely to show class-loader
clashes under ServiceLoader or PF4J.

## Rows answerable from Maven Central (the Uber TL's comparison rows, agent-org#218)

Measured from the artifacts themselves on 2026-12-14 (class-file versions, POMs, release dates), not from memory.

| Row | JPF 1.5 (today) | ServiceLoader + own manager | PF4J 3.16.1 | Felix 8.1.0 (7.0.5) |
|---|---|---|---|---|
| Java floor (UnBBayes is `--release 8`) | 8 (class files 50) | JDK itself, 8 | **8** (all 97 classes major 52; multi-release jar) | **11** (339 classes major 55); **7.0.5 is 8** (321 classes major 52) but dates from 2022-05 |
| Jar / dependency weight | 202 KB, no deps | 0 (JDK) + our loader code | 143 KB + slf4j-api (62 KB) + java-semver (52 KB) = 257 KB resolved (`asm` is in the POM but not pulled in by a plain `pf4j` dependency) | 822 KB (778 KB for 7.0.5), no deps; plug-ins become bundles with OSGi manifests |
| Install/remove at runtime | publish/unpublish by location | URLClassLoader per plug-in: install and remove work, unload only when the loader is released | `loadPlugin`/`unloadPlugin`/`deletePlugin`, built in | full bundle lifecycle (install, update, uninstall) built in |
| Existing `plugin.xml` | native | a converter (plugin.xml to `META-INF/services` plus a small manifest) | a converter to `plugin.properties`/manifest + `@Extension` | a converter to `MANIFEST.MF` bundles (Import/Export-Package: the largest change) |
| Licence | LGPL (JPF project page; to confirm) | n/a | Apache-2.0 (project page; the POM has no licence element, to double-check before the ADR) | Apache-2.0 (manifest `Bundle-License`) |
| Maintenance (last releases on Central) | none since 2007; republished by us (#1657) | ours | 3.14.0 2025-11, 3.14.1 2026-01, 3.15.0 2026-01, 3.15.1 2026-08, 3.16.0 2026-09, 3.16.1 2026-11 | 8.0.0 2026-10-26, 8.1.0 2026-12-08 (7.0.5 is the last 7.x, 2022) |

Reading: **Felix 8.x raises the Java floor to 11** while UnBBayes still targets 8 (#1440); using Felix 7.0.5 keeps 8 but
is unmaintained since 2022. PF4J keeps 8 and is active, at the cost of 3 small dependencies. Those two facts are
independent of the prototypes; the prototypes measure the rest (start-up time, isolation, code changed).

## Fixed in all three options (from the CoS's comment on #1734)

The plug-in API is plain Java interfaces in the core (actions #1003, inference algorithms, file formats, modules), found
by `ServiceLoader` when the plug-in is on the class path; headless users (MCP, web, the Assistant) and jlinked editions
need no framework.

## Next (steps 2 and 3)

Each prototype loads the same two plug-ins from a plug-ins folder and is measured on: code changed (core loader and per
plug-in), the fate of the 169 descriptors (can a converter generate the new form from `plugin.xml`?), start-up time,
jar count and size, class-loader isolation of PR-OWL 2's libraries, fit for the in-app manager (#1788), editions (#1787)
and jlink/jpackage (#1781), the migration path and a JPF compatibility bridge, and the maintenance outlook.
Prototype branches: `spike/1734-serviceloader`, `spike/1734-pf4j`, `spike/1734-felix` (not merged; no production code).

## Baseline: JPF start-up on the two plug-ins (measured 2026-12-14)

Harness: `src/test/java/unbbayes/spike/JpfBaseline.java` (spike branch only). It publishes a plug-ins folder through
`UnBBayesPluginContextHolder` (as the application does), then, for every extension with a `class` parameter, activates
the plug-in and loads the class through its plug-in class loader (without initialising it). Cold JVM per run, JPF's
DEBUG logging on (it prints to the console and costs time), Java 21 on Apple silicon, 3 runs each; the folders are the
real release ZIPs extracted next to the core's own `plugin.xml` (PR-OWL 2 1.2.12 with `unbbayes.prs.mebn` 1.20.19; LPE
2.0.2 with `incrementalJT`).

| Plug-in set | plug-ins | extensions | classes loaded | publish | resolve + load |
|---|---|---|---|---|---|
| PR-OWL 2 (+ prs.mebn, UbfIO2, core) | 6 | 9 | 9 / 9 | 77, 77, 82 ms | 15 ms |
| LPE (+ incrementalJT, valueTree, markov, option panel, core) | 6 | 9 | 9 / 9 | 70, 72, 75 ms | 6 ms |

Note: this loads each plug-in's extension classes, not PR-OWL 2's Protégé start-up (Protégé's own OSGi boot, which is
the heavy part of opening PR-OWL 2 in the GUI and is the same under every option unless the option replaces it).
These are the numbers each prototype is compared against: publish + resolve + load, same two folders.

## Option 1 prototype: ServiceLoader plus our own manager (measured 2026-12-14)

`src/test/java/unbbayes/spike/OwnLoaderBaseline.java`, about 100 lines, no library: a `URLClassLoader` per plug-in folder
(jars and resource folders from the existing `plugin.xml`'s `<library>` entries, i.e. the converter step done in place),
parent = the application loader, and a delegation to the loaders of the plug-ins it imports (`<import plugin-id>`),
asked first, as JPF does. The extensions' `class` parameters load through the plug-in's own loader. Same two folders,
same cold-JVM method, 3 runs.

| Plug-in set | publish | resolve + load | JPF baseline (publish / resolve+load) |
|---|---|---|---|
| PR-OWL 2 | 9, 6, 6 ms | 26, 12, 12 ms | 77-82 ms / 15 ms |
| LPE | 6, 4, 4 ms | 6, 5, 5 ms | 70-75 ms / 6 ms |

All 18 extension classes load, no failure. **Reading with the caveats it needs:** the prototype's start-up is about
10x faster on publish, but JPF's number includes its DEBUG logging to the console, its XML parsing with DTD validation and
its integrity check (version constraints, cycles); the prototype checks none of that (a real manager needs at least
missing-import and version checks, which add code, not much time). So the fair conclusion is "start-up is not a reason to
keep JPF", not "10x". Isolation: each plug-in has its own loader, so PR-OWL 2's 58 jars load in one loader that no other
plug-in sees (only what it imports is shared); a clash between two plug-ins' libraries cannot happen unless both are
imported by a third. What the prototype does not do: a verified plug-in list with SHA-256 (the Weka-style part), unload
(drop the loader), the `ServiceLoader` lookup by interface (needs the core interfaces of #1003), and a JPF compatibility
bridge (the converter above is the bridge for descriptors; third-party code using `org.java.plugin` classes would still need
JPF on the class path or a shim for the ~15 JPF classes UnBBayes' own managers use).

## Option 2 prototype: PF4J 3.16.1 (measured 2026-12-14)

`spikes/pf4j/Pf4jBaseline.java` (compiled with `javac --release 11` against pf4j; not in the Maven build). Converter first:
each `plugin.xml` folder becomes a PF4J plug-in folder (`plugin.properties` with `plugin.id`, `plugin.version` and
`plugin.dependencies` from the `<import>`s; every jar into `lib/`; `META-INF/extensions.idx` listing the extension
classes). Then `DefaultPluginManager.loadPlugins()` + `startPlugins()`, and each extension class loaded through the
plug-in class loader PF4J built. Same folders, cold JVM, 3 runs.

| Plug-in set | converter (build-time) | PF4J load + start | resolve + load | JPF baseline (publish / resolve+load) | own loader |
|---|---|---|---|---|---|
| PR-OWL 2 | 79, 36, 36 ms (copies 58 jars) | 35, 25, 25 ms | 15, 13, 14 ms | 77-82 / 15 ms | 6-9 / 12-26 ms |
| LPE | 16, 14, 15 ms | 22, 22, 22 ms | 6, 4, 4 ms | 70-75 / 6 ms | 4-6 / 5-6 ms |

All 18 extension classes load, no failure; 6 plug-ins start in each set. Findings:
- **Descriptor conversion is mechanical** for what the 18 extensions use: id, version, imports and the `class`
  parameters map directly (the extensions' other string parameters, name, description, icon, category and builder, have
  no PF4J place: they would stay in a small file read by our managers or become `@Extension` ordinals/attributes). Imports
  with versions (`plugin-version`, a minimum) need PF4J's `id@version` syntax and fail on `-SNAPSHOT` versions, so the
  prototype drops the versions; a real converter must translate them.
- **Extension points are not first-class in PF4J**: extensions are found by a Java interface (`ExtensionPoint`), while ours
  are named points with string parameters (`class`, `name`, `builder`, `category`). The prototype used the legacy
  `extensions.idx` list; the real design in the CoS's scope (plain interfaces in core, found by ServiceLoader) maps onto
  PF4J's `ServiceProviderExtensionFinder` cleanly, but the 14 existing named points would each become an interface.
- **Start-up** is between JPF and the hand-rolled loader, with no JPF-style logging; it does more than the prototype of
  option 1 (dependency graph, start order, state) at about 4x its cost on PR-OWL 2.
- **Weight:** 257 KB of jars (pf4j, slf4j-api, java-semver) against JPF's 202 KB.

## Option 3 prototype: OSGi with Apache Felix 8.1.0 (measured 2026-12-14)

`spikes/felix/FelixBaseline.java` (compiled with `javac --release 11`; Felix 8 needs Java 11 to run). Converter: each
`plugin.xml` folder becomes one bundle: the plug-in's own jars embedded on `Bundle-ClassPath`, `Bundle-SymbolicName` and
`Bundle-Version` from the descriptor, `Require-Bundle` for its `<import>`s, `Export-Package` for every package it holds
(JPF's `<export prefix="*"/>` exports everything), and `DynamicImport-Package: *` so no hand-written `Import-Package` is
needed (the "wrap everything" first step; a proper migration would write real Import-Package lines, which is the largest
cost of this option). The host's packages (core and its libraries) are exported by the system bundle through
`org.osgi.framework.system.packages.extra`. Same folders, cold JVM, 3 runs.

| Plug-in set | converter (build-time) | init + install + start | resolve + load | classes loaded | JPF baseline (publish / resolve+load) |
|---|---|---|---|---|---|
| PR-OWL 2 | 1.1 s (embeds 60 MB, copies jars) | 115, 115, 119 ms | 216, 213, 218 ms | 9 / 9 | 77-82 / 15 ms |
| LPE | 33 ms | 95, 96, 98 ms | 14-16 ms | **8 / 9** | 70-75 / 6 ms |

**Start-up is the slowest of the three** (about 1.2-1.5x JPF on publish and 14x on PR-OWL 2's class resolution, which now
goes through OSGi wiring over 855 packages), but all stay under a quarter of a second for these plug-ins.

**The 1 of 9 that fails is the finding that matters:** `unbbayes.io.ValueTreeNetIO` (in the LPE plug-in, used by the
valueTree plug-in that imports LPE) is not found, because **it lives in a package the core also has (`unbbayes.io`)**.
JPF's loaders merge packages freely; OSGi forbids a bundle exporting a package the host already exports from another
bundle's classes (a *split package*). Counting packages in the plug-in jars that the host (core classes + its libraries)
also contains:
- LPE set: **5 of its 10 packages** are split with the core (`unbbayes.prs.bn`, `unbbayes.prs.bn.inference.extension.edge`,
  `unbbayes.io`, `unbbayes.prs.bn.cpt.impl`, `unbbayes.gui`);
- PR-OWL 2 set: **88 of 855 packages** are split with the host, among them `unbbayes`, `unbbayes.draw` and Protégé's
  bundled `xml-apis`/`xercesImpl` jars, whose `javax.xml.*`, `org.w3c.dom`, `org.xml.sax` duplicate the JDK's.
Fixing this means renaming packages or moving plug-in classes out of core packages (code and API changes visible to
third-party plug-ins), or `Require-Bundle` plus fragment bundles. Neither ServiceLoader-with-own-loader nor PF4J has this
problem, because both delegate by class, not by package. It is also the main cost of this option, ahead of the
manifests.

Protégé note: PR-OWL 2 embeds Protégé 4.1, whose own OSGi runtime (Felix) it boots inside the plug-in today. Under option 3
that runtime would run next to the host's Felix (two frameworks) unless Protégé's bundles were installed into the host's;
this was not attempted in the spike (it is the one place where Felix might remove an adaptation layer).

## What the 168 descriptors use (converter coverage)

Counted over every `plugin.xml` in the repository (168, excluding test resources; all parse): 133 have `<requires>`; 79
imports carry a version; 454 `<library type="code">` and 83 `<library type="resources">` entries; 504 library `<export>`s
(everything is exported); **292 extension-point declarations with 1,036 `parameter-def`s**; 196 extensions whose parameter ids
are `class` 196, `name` 169, `description` 82, `icon` 81, `category` 50, `builder` 45, `panelBuilder` 19, `optionPanel` 10,
`shapeClass` 8, `cursor` 7, `resourceBundle` 3, `toolbar` 1. No re-exported, optional or reverse-lookup imports, and no
nested parameters. So a converter has a small, regular input: id, version, imports (with minimum versions), library paths,
and flat string parameters. The only structural content a converter cannot carry over to PF4J or ServiceLoader as-is are the
named extension points with typed parameter definitions (1,036 of them): they become Java interfaces (or annotations) in
the core, which is the design the CoS fixed for all three options.

## Cross-option summary (the Uber TL's rows, for the ADR)

| | 1. ServiceLoader + own manager | 2. PF4J 3.16.1 | 3. OSGi / Felix 8.1.0 |
|---|---|---|---|
| Java floor (UnBBayes: 8) | 8 | **8** | **11** (7.0.5 is 8, unmaintained since 2022) |
| Jar / dependency weight | 0 (about 100 lines in the prototype, more with checks) | 257 KB (pf4j + slf4j-api + java-semver) | 822 KB, no deps; plug-ins need manifests |
| Runtime install / remove | loader per plug-in; unload on release; verified list is ours to write | built in | built in (full lifecycle) |
| Existing `plugin.xml` | converter (mechanical, see above) | converter (mechanical; PF4J has no place for name, icon, category parameters) | converter to bundles, but **split packages** block it: 5/10 (LPE) and 88/855 (PR-OWL 2) packages overlap the core |
| Start-up, PR-OWL 2 (JPF 77-82 + 15 ms) | 6-9 + 12-26 ms | 25-35 + 13-15 ms | 115-119 + 213-218 ms |
| Start-up, LPE (JPF 70-75 + 6 ms) | 4-6 + 5-6 ms | 22 + 4-6 ms | 95-98 + 14-16 ms |
| Classes loaded (18 / 18 possible) | 18 | 18 | 17 (split package) |
| Isolation of PR-OWL 2's 58 jars | own loader per plug-in | own loader per plug-in | per bundle (strongest; wiring by package) |
| Maintenance | ours | six releases since 2025-11 | Felix 8.0.0 2026-10-26, 8.1.0 2026-12-08 |
| Licence | n/a | Apache-2.0 (to confirm from its repository) | Apache-2.0 |
| Code changed (prototype evidence) | smallest; the 14 per-point managers read parameters from a registry we write | the same managers, plus extension interfaces; a converter | the same, plus manifests, plus moving classes out of shared packages |
| Compatibility bridge for third-party plug-ins | descriptor converter; `org.java.plugin` classes still need a shim (about 15 classes used by our managers) | same | same |

Not measured here, and flagged as analysis rather than numbers: **jlink/jpackage fit (#1781)** favours options 1 and 2
(plain class path or a small jar; no module-layer or bundle cache to carry), **the in-app plug-in manager (#1788)** is
cheapest on option 1 (we own the verified list and the install folder) and has the best ready-made lifecycle on
options 2 and 3, **editions (#1787)** are plain `ServiceLoader` on the class path in every option (the CoS's fixed rule),
and **PR-OWL 2's embedded Protégé OSGi** is only simplified by option 3 and was not attempted. The recommendation and the
decision are the Uber TL's ADR and Rommel's; this page is the evidence.
