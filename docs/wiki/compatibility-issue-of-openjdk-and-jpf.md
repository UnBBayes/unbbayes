<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Compatibility issue of OpenJDK and JPF](https://sourceforge.net/p/unbbayes/wiki/Compatibility%20issue%20of%20OpenJDK%20and%20JPF/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-04-09  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Built `main` (2aa972a71, core 4.22.19-SNAPSHOT) with `mvn -DskipTests package assembly:single` and started it with Java 21 (Temurin 21.0.13) on macOS, with the UnBBayes-MEBN plug-in (1.19.15-SNAPSHOT, PR #161) and an example plug-in unzipped into `plugins/`. JPF started all nine plug-ins, including `unbbayes.io.mebn.UbfIO`, a plug-in of the UnBBayes-MEBN plug-in, and loaded classes from the plug-ins' jars and from UnBBayes-MEBN's `lib/protege-owl-3.2.jar`. Not checked: the two jars on SourceForge and the published releases.

# Compatibility issue of OpenJDK and Java Plugin Framework

!!! success "Fixed in current builds"
    Current builds do not need the workaround below. The fix (retry a plug-in library's URL without `jar:file:` and
    `!/`) is in the core since April 2021 (commit 43f6cdc56, a patched copy of JPF's `StandardPluginClassLoader` in
    `src/main/java/org/java/plugin/standard/`), and the JPF jar the core builds with,
    `lib/repository/org/unbbayes/thirdparty/jpf/1.5.0-unbbayes.1/`, also has a patched
    `StandardPluginClassLoader` (dated 2021-04-16; its other classes date from 2007). The workaround is only for older releases
    (which releases have the fix was not checked).

UnBBayes uses [Java Plugin Framework (JPF)](http://jpf.sourceforge.net/) to load plug-ins, but it has some incompatibilities with newer versions of OpenJDK, due to changes in the way URI/URLs of JAR files are handled.

URI/URL of a JAR file in OpenJDK has a format like `jar:file:/<LOCATION>/<FILE NAME>.jar!/`, which is not supported by JPF.

This issue can cause UnBBayes to stop loading plug-ins of plug-ins when executed in an OpenJDK environment.
A workaround is available at <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/jpf-1.5.jar/download>
and <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/older/jpf-1.5.jar/download> (please, try both and use the one that works in your environment).

You can download the `jpf-1.5.jar` file from above link and use it to overwrite the JPF jar in the `lib/` folder of your UnBBayes installation, in order to fix the URI/URL incompatibility issue of JPF running on newer versions of OpenJDK. Keep the file name of the jar it replaces: the UnBBayes jar lists its libraries by file name in its manifest (for a build of `main`, `lib/jpf-1.5-20211106.193911-1.jar`, the snapshot's timestamped name, or `lib/jpf-1.5-SNAPSHOT.jar` if JPF was installed in the local Maven repository with `lib/install_repository.sh`; `ls lib/jpf*` shows it).
If you build UnBBayes from source (see [Install and run](../get-started/install.md#option-b-build-from-the-source-code)), the JPF jar comes from `lib/repository/org/unbbayes/thirdparty/jpf/1.5.0-unbbayes.1/` in the repository and already has the fix.
