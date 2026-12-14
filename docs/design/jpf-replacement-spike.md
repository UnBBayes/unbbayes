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
