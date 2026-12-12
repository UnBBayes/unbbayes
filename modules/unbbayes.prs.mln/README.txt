CONFIGURING MAVEN
------------------

The first thing needed is to install the maven project in your computer.

After that, it is necessary to install the maven plugin for your IDE, in this case, the Eclipse IDE.
The update site for this plugin is: http://q4e.googlecode.com/svn/trunk/updatesite/.

Before using this new Maven project, it is necessary to install the following libraries in
the local repository. These jars were not found in common remote repositories.

In the near future, these files shall be in unbbayes's remote project.

Go to \mln_lib\tuffy>
mvn install:install-file -DgroupId=tuffy -DartifactId=tuffy -Dversion=0.3 -Dpackaging=jar -Dfile=tuffy.jar

You should have UnBBayes in your local mvn repository (actual version: 4.22.19-SNAPSHOT. Update pom.xml if other)

To test mln plugin you should have Postgres installed on your computer. You should configure file "configuration.properties" appropriately (directory plugins/unbbayes.prs.mln) 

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