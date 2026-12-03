<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [Dependency to JUnit in old protege jars](https://sourceforge.net/p/unbbayes/wiki/Dependency%20to%20JUnit%20in%20old%20protege%20jars/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-04-25  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

# Dependency to JUnit in old protege jars

Old versions of protege seem to depend on classes of JUnit, even when *not* running test units.

This may cause a `ClassNotFoundException` when opening an ontology in UnBBayes (which uses protege internally).
We saw that such cases may happen when trying  to  load some inconsistent OWL ontology.

Distributions of UnBBayes will NOT include JUnit because of the following reasons:

* License incompatibility: JUnit is under Eclipse license, while UnBBayes is under GPL/LGPL. 
* JUnit is a framework for testing programs during the development phase, so it should not be included in a distribution anyway.

Nevertheless, if you really need to run UnBBayes with JUnit enabled, then you can follow the steps below:

1. Download the JAR file of JUnit (version 4.12 is suggested). See the "Downloads" button at <https://search.maven.org/artifact/junit/junit/4.12/jar>.

2. Place the downloaded file (junit-4.12.jar) in the same folder of UnBBayes (i.e., same directory of "unbbayes-4.22.18.jar").

3. Start UnBBayes with the following command (in the command prompt): `java -cp unbbayes-4.22.18.jar;junit-4.12.jar;lib/* unbbayes.Main`

The above procedure will start UnBBayes with JUnit in the classpath.
