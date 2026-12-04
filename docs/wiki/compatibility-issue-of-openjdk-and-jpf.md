<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Compatibility issue of OpenJDK and JPF](https://sourceforge.net/p/unbbayes/wiki/Compatibility%20issue%20of%20OpenJDK%20and%20JPF/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-04-09  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

# Compatibility issue of OpenJDK and Java Plugin Framework

!!! warning "Needs review"
    This page was written in 2021 for the released jars. Two things were not checked for #150: whether the
    JPF jar that the core now builds with (`net.sf.jpf:jpf:1.5-SNAPSHOT`, kept in `lib/repository/` of this
    repository and copied to `lib/` of the distribution zip) already contains the fix below, and whether the
    problem still happens on current JDKs. If it is fixed, this page can say so or be removed.

UnBBayes uses [Java Plugin Framework (JPF)](http://jpf.sourceforge.net/) to load plug-ins, but it has some incompatibilities with newer versions of OpenJDK, due to changes in the way URI/URLs of JAR files are handled.

URI/URL of a JAR file in OpenJDK has a format like `jar:file:/<LOCATION>/<FILE NAME>.jar!/`, which is not supported by JPF.

This issue can cause UnBBayes to stop loading plug-ins of plug-ins when executed in an OpenJDK environment.
A workaround is available at <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/jpf-1.5.jar/download>
and <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/older/jpf-1.5.jar/download> (please, try both and use the one that works in your environment).

You can download the `jpf-1.5.jar` file from above link and use it to overwrite the JPF jar in the `lib/` folder of your UnBBayes installation, in order to fix the URI/URL incompatibility issue of JPF running on newer versions of OpenJDK. Keep the file name of the jar it replaces: the UnBBayes jar lists its libraries by file name in its manifest (for a build of `main`, `lib/jpf-1.5-SNAPSHOT.jar`).
If you build UnBBayes from source (see [Install and run](../get-started/install.md#option-b-build-from-the-source-code)), the JPF jar comes from `lib/repository/net/sf/jpf/jpf/1.5-SNAPSHOT/` in the repository.
