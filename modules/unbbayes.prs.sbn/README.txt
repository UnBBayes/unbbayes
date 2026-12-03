CONFIGURING MAVEN
------------------

The first thing needed is to install the maven project in your computer.

After that, it is necessary to install the maven plugin for your IDE.
IDEs like Eclipse usually comes with the Maven plugin embedded by default.

Before using this new Maven project, it is necessary to install the following libraries in
the local repository. These jars cannot be found in the Maven central repository, so
we suggest to checkout these projects and keep them in the workspace (with workspace resolution enabled).

- UnBBayes
- unbbayes.learning

In the near future, these files shall be in unbbayes's remote project.


CREATING A RELEASE
-------------------

-> NEW RELEASE - ZIP FILE
1. Change the pom file so that it defines the right version (majorVersion.NumberOfFeatures.NumberOfFixedBugs).
2. Define the features implemented and bugs fixed in the RELEASE.txt file
3. Create dist file. Go to the projects root folder command line and run*:
mvn clean package

4. If your project is a dependency to another project, then also run the following to install your jar file to your local repository:
mvn install:install-file -Dpackaging=jar -DpomFile=pom.xml -Dfile=<path-to-jar-file>

5. If your project is a multi-module maven project, you may need to also install the top-level pom.xml with the following command:
mvn install:install-file -Dpackaging=pom -DpomFile=pom.xml -Dfile=pom.xml

RUNNING ON UNBBAYES
-------------------
Just place the generated ZIP file into "plugins" folder.