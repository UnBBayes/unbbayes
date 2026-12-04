# `lib/`: jars the Eclipse project puts on its build path

These jars came from SVN with the module. Maven does not use them: `pom.xml` names none of
them, and `dist.xml` does not copy `lib/` into the plug-in ZIP. Only the Eclipse
`.classpath` lists them. The module is not in the aggregator build (it needs
`prognos.unbbayesplugin.continuous`, which is not in the repository; see `modules/README.md`).

Issue #354 removed the jars whose purpose was clear and which were redundant: two of the three
SLF4J bindings (`slf4j-nop`, `slf4j-simple`) and JUnit with Hamcrest, which no source in this
module uses. The rest are listed below. Their licence or their use is unclear, so they were not
deleted. Before a release that ships them, check each licence and replace it with a Maven
dependency where one exists. The licence column gives the upstream project's usual licence; it
was not read from these jars, which mostly carry no licence file.

| Jar | What it is | Used by this module's sources | Licence |
|---|---|---|---|
| `HMLP_LN_RN_Mlib_v001.jar` | MEBN-RM / MEBN-LN code (packages `mebn_rm`, `mebn_ln`, `util`, `network`), plus bundled examples, projects and a `.ubf` model (14 MB). Its source is not in this repository. | Yes, imported directly (16 files) | Unknown (GMU / UnBBayes research code?) |
| `tetrad-development.jar` | Tetrad (CMU causal discovery), a development build, 10 MB | Not directly; probably needed by the HMLP jar | Tetrad is GPL; check the version |
| `JavaMI.jar` | JavaMI, mutual information | Not directly | Unknown (JavaMI is LGPL upstream) |
| `Jama-1.0.3.jar` | JAMA matrix library | Not directly | Public domain |
| `colt.jar` | CERN Colt | Not directly | CERN licence (parts LGPL) |
| `concurrent.jar` | Doug Lea's `EDU.oswego.cs.dl.util.concurrent` | Not directly | Public domain |
| `commons-collections-3.1.jar`, `commons-collections4-4.1.jar`, `commons-lang3-3.5.jar`, `commons-math3-3.6.1.jar` | Apache Commons | Not directly | Apache 2.0. Note: commons-collections 3.1 has known deserialization vulnerabilities |
| `javahelp.jar` | JavaHelp | Not directly | GPL with Classpath Exception |
| `jdepend-2.9.jar` | JDepend, package dependency metrics | Not directly | BSD |
| `mysql-connector-java-3.0.17-ga-bin.jar` | MySQL JDBC driver, a very old version | Not directly | GPL 2 (FOSS exception) |
| `opencsv.jar` | opencsv (`au.com.bytecode.opencsv`) | Not directly | Apache 2.0 |
| `reflections-0.9.10.jar` | Reflections (classpath scanning) | Not directly | WTFPL / BSD |
| `slf4j-api-1.7.25.jar` | SLF4J API | Not directly | MIT |
| `slf4j-log4j12-1.7.25.jar` | SLF4J binding to log4j 1.2, the logger UnBBayes uses | Not directly | MIT |
| `xom-1.2.10.jar` | XOM XML library | Not directly | LGPL |
