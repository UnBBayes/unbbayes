<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [Building a plug-in with Eclipse](https://sourceforge.net/p/unbbayes/wiki/Building%20a%20plug-in%20with%20Eclipse/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-27  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

**Contents**

- [Building an existing UnBBayes plug-in project in Eclipse](#building-an-existing-unbbayes-plug-in-project-in-eclipse)
  - [Checking out the MEBN plug-in project from Subversion (SVN) repository](#checking-out-the-mebn-plug-in-project-from-subversion-svn-repository)
  - [Solving maven dependencies in the plug-in project](#solving-maven-dependencies-in-the-plug-in-project)
  - [Using workspace resolution to solve Maven dependencies to other UnBBayes projects](#using-workspace-resolution-to-solve-maven-dependencies-to-other-unbbayes-projects)
- [Building the plug-in project](#building-the-plug-in-project)

# Building an existing UnBBayes plug-in project in Eclipse

This page will guide users (developers) about how to checkout a plug-in project of UnBBayes and build it with [Eclipse IDE](https://www.eclipse.org/).
It is expected that the user already have [Eclipse IDE](https://www.eclipse.org/) with [Subversion (SVN) plug-in](https://www.eclipse.org/subversive/) and [Maven plug-in](https://www.eclipse.org/m2e/) installed.
Examples in this page will be about the UnBBayes-MEBN plug-in.


## Checking out the MEBN plug-in project from Subversion (SVN) repository

The first step is to checkout (download) a project from the Subversion (SVN) repository to your local Eclipse workspace.

You can trigger a SVN checkout in Eclipse by choosing "*File > Import > SVN > SVN Project*".
Select a new SVN repository, and in the URL use the following location:

[http://svn.code.sf.net/p/unbbayes/code/trunk/unbbayes.prs.mebn/](http://svn.code.sf.net/p/unbbayes/code/trunk/unbbayes.prs.mebn/)

This should checkout the UnBBayes-MEBN plug-in project in read-only mode.

## Solving maven dependencies in the plug-in project


Some versions of Eclipse may not come with Maven nature enabled by default (i.e., Eclipse may not consider a project in its workspace as a Maven project).
You can right-click the project's root folder and choose "*Maven > Enable Maven nature*" or choose "*Configure > Convert to Maven project*" to force Eclipse to enable Maven.


If you are connected to the internet, some maven dependencies (aka libraries) are automatically downloaded by your maven plug-in, but some special libraries may not be available in maven repositories in the internet. Those need to be manually installed to your local maven repository by running the `mvn install:install-file` commands. Please, follow the instructions in the README.txt of each plug-in project in order to manually install the special libraries with the `mvn install:install-file` command.

For instance, **older versions** of UnBBayes-MEBN plug-in may require the following maven install commands to set up the "unavailable" dependencies:

Go to \mvn_lib\powerloom>
`mvn install:install-file -DgroupId=guess -DartifactId=powerloom -Dversion=1.0 -Dpackaging=jar -Dfile=powerloom.jar`
`mvn install:install-file -DgroupId=guess -DartifactId=stella -Dversion=1.0 -Dpackaging=jar -Dfile=stella.jar`

Go to \mvn_lib\protege>
`mvn install:install-file -DgroupId=guess -DartifactId=protege -Dversion=3.2 -Dpackaging=jar -Dfile=protege.jar`

Go to \mvn_lib\protege\edu.stanford.smi.protegex.owl>
`mvn install:install-file -DgroupId=guess -DartifactId=iri -Dversion=2.4 -Dpackaging=jar -Dfile=iri.jar`
`mvn install:install-file -DgroupId=guess -DartifactId=jena -Dversion=2.4 -Dpackaging=jar -Dfile=jena.jar`
`mvn install:install-file -DgroupId=guess -DartifactId=protege-owl -Dversion=3.2 -Dpackaging=jar -Dfile=protege-owl.jar`

Go to \mvn_lib\unbbayes\jpf>
`mvn install:install-file -DgroupId=guess -DartifactId=jpf -Dversion=1.5 -Dpackaging=jar -Dfile=jpf-1.5.jar`


## Using workspace resolution to solve Maven dependencies to other UnBBayes projects

New plug-in projects may declare dependencies to unreleased versions of other plug-ins of UnBBayes (or to unreleased version of UnBBayes core).
Normally, you would have to build a jar file and also run the `maven install` command in order to install the unreleased versions to your local maven repositories, but Eclipse offers workspace resolution of Maven dependencies.  In other word, if dependencies are present in the same Eclipse workspace, it is not mandatory to build a jar file and install it to local Maven repository anymore.

In some versions of Eclipse, workspace resolution may not be enabled by default. 
You can enable workspace resolution by right-clicking the project's root folder and choosing "*Maven > Enable workspace resolution*".

For the case of UnBBayes-MEBN plug-in, it is useful to have UnBBayes core project in the workspace, so that you don't have to manually install the newest jar of UnBBayes core in your local Maven repository. 

Checkout (download) a project from the Subversion (SVN) repository to your local Eclipse workspace by choosing "*File > Import > SVN > SVN Project*" and selecting the following location:

[http://svn.code.sf.net/p/unbbayes/code/trunk/UnBBayes/](http://svn.code.sf.net/p/unbbayes/code/trunk/UnBBayes/)

This should checkout the UnBBayes core in the workspace in read-only mode.
Please, refer to README.TXT in order to install some unresolved maven dependencies to your local repository (similarly to what was mentioned in the Section "*Solving maven dependencies in the plug-in project*").

Similar approach can be used to checkout other UnBBayes plug-in projects that your project depends to, in order to resolve the dependency in the workspace without having to build jar files.

After that, you may need to run "*Maven > Update project*" with the options "*Clean projects*" and "*Force Update of Snapshots/Releases*" turned on. Make sure you checked all the relevant UnBBayes projects in the list of "Available Maven Codebases".

![](building-a-plug-in-with-eclipse/UpdateMavenProject.PNG)

Now that the maven dependencies are settled (and dependency to UnBBayes core is resolved in Eclipse workspace), you should be able to compile and run UnBBayes-MEBN plug-in in your workspace.

You can test (run) the plug-in locally by opening your package explorer or project explorer in Eclipse,  go to *src/test/java/(default package)/UnBBayesMainDelegator.java*, right-click it and choose "Run As > Java Application" or  "Debug As > Java Application".

# Building the plug-in project


If you notice that your Eclipse maven plug-in is not working well, then you can still use the maven command line interface to build jar files and install them to your local maven repository. After that, you can either use the generated jar files directly, or your instance of Eclipse should be able to find the jar files in the local maven repository instead of using the workspace resolution feature.

The following commands can be used to build each projects in the command line:

1. Go to the root folder of your project (e.g., root of the UnBBayes core project).
2. Run the following commands:
    a. `mvn clean`
    b. `mvn assembly:assembly -Dmaven.test.skip=true`
    c. `mvn install:install-file -Dpackaging=jar -DcreateChecksum=true -DpomFile=pom.xml -Dfile=target/(NAME OF THE GENERATED JAR FILE - NOT THE ZIP)`

The 1st command cleans up any garbage in the output (*target*) folder. The 2nd command will build in the output (*target*) folder a jar file and a zip file that looks just like a binary distribution in sourceforge website. The 3rd command will install the generated jar file into the local maven repository so that it can be automatically referred later when you build other projects that depend on the new jar.

Please, refer to the section "CREATING A RELEASE" of README.TXT file of each plug-in project for more details about each plug-in project.
