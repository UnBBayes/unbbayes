CONFIGURING MAVEN
------------------

No manual "mvn install:install-file" step is needed any more.

- Protege 3.2, Jena 2.4 and PowerLoom come with unbbayes.prs.mebn, which serves them from its
  in-project repository (modules/unbbayes.prs.mebn/lib/repository). JPF and the UnBBayes jar come
  with the core (its lib/repository, at the root of the repository).
- The Protege 4.1 jars (its bundles in src/test/resources/protege and the five libraries nested in
  them, kept in mvn_lib/Protege_4.1_beta/lib) are installed into the local Maven repository by the
  sub-project protege-libs. The modules aggregator (modules/pom.xml) builds it first; to build this
  plug-in alone:

    mvn -B install -f modules/unbbayes.gui.mebn.ontology.protege/protege-libs/pom.xml
    mvn -B install -f modules/unbbayes.gui.mebn.ontology.protege/pom.xml

mvn_lib/ holds only the jars protege-libs/pom.xml installs; MvnLibHasOnlyInstalledJarsTest checks it
(issue #216). See modules/README.md for the other modules.


CREATING A RELEASE
-------------------

-> NEW RELEASE - ZIP FILE
1. Change the pom file so that it defines the right version (majorVersion.NumberOfFeatures.NumberOfFixedBugs).
2. Define the features implemented and bugs fixed in the RELEASE.txt file
3. Create dist file. Go to the projects root folder command line and run*:
mvn assembly:assembly -Dmaven.test.skip=true

RUNNING ON UNBBAYES
-------------------
Just place the generated ZIP file into "plugins" folder.