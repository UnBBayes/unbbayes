CONFIGURING MAVEN
------------------

The first thing needed is to install the maven project in your computer.

After that, it is necessary to install the maven plugin for your IDE, in this case, the Eclipse IDE.
The update site for this plugin is: http://q4e.googlecode.com/svn/trunk/updatesite/.

This maven project depends on UnBBayes-MEBN (unbbayes.prs.mebn) project.
You should also checkout the UnBBayes-MEBN project (see https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.prs.mebn/)
and have it in the maven dependency (e.g., enable local dependency resolution in your IDE/eclipse),
or build it and use mvn install to include its jar into your local maven repository.

In order to include the UnBBayes-MEBN into your local maven repository, you can follow the steps below:

1. Checkout unbbayes.prs.mebn (see https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.prs.mebn/) and
follow the steps in its README.TXT to have it ready for a build. 
You may also need to checkout UnBBayes core (see https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/UnBBayes/)
because UnBBayes-MEBN depends on the core. Please, follow the README.TXT of the UnBBayes core maven project.

2. Generate a jar file of unbbayes.prs.mebn by running the command "mvn package -Dmaven.test.skip=true"
in a command prompt, in the root directory of unbbayes.prs.mebn. 
This will build a jar file in the target folder.

3. Copy the pom.xml of unbbayes.prs.mebn to the target folder, so that we have the pom and the jar in the same target folder.

4. Go to the target folder and run "mvn install:install-file -Dpackaging=jar -DpomFile=pom.xml -Dfile=<the generated JAR file>".
This will install the jar file in your local maven repository.

You may need to run these for the UnBBayes core as well, if you never did so.

Once you run the above steps, the dependencies will be available in the Maven repository, so 
the maven plug-in of eclipse will be able to resolve the dependencies and build the project.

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