<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [Compatibility issue of OpenJDK and JPF](https://sourceforge.net/p/unbbayes/wiki/Compatibility%20issue%20of%20OpenJDK%20and%20JPF/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-04-09  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

# Compatibility issue of OpenJDK and Java Plugin Framework

UnBBayes uses [Java Plugin Framework (JPF)](http://jpf.sourceforge.net/) to load plug-ins, but it has some incompatibilities with newer versions of OpenJDK, due to changes in the way URI/URLs of JAR files are handled.

URI/URL of a JAR file in OpenJDK has a format like `**jar:file:/<LOCATION>/<FILE NAME>.jar!/**`, which is not supported by JPF.

This issue can cause UnBBayes to stop loading plug-ins of plug-ins when executed in an OpenJDK environment.
A workaround is available at <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/jpf-1.5.jar/download> 
and <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/older/jpf-1.5.jar/download> (please, try both and use the one that works in your environment).

You can download the *jpf-1.5.jar* file from above link and overwrite the one you can find at `*<UNBBAYES INSTALLATION>/lib*` in order to fix the URI/URL incompatibility issue of JPF running on newer versions of OpenJDK.
