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
| Jar / dependency weight | 202 KB, no deps | 0 (JDK) + our loader code | 143 KB + slf4j-api + java-semver + asm (3 compile deps) | 822 KB (778 KB for 7.0.5), no deps; plug-ins become bundles with OSGi manifests |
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
