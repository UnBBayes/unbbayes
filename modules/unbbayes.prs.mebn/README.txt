CONFIGURING MAVEN
------------------

The first thing needed is to install the maven project in your computer.

After that, it is necessary to install the maven plugin for your IDE, in this case, the Eclipse IDE.
The update site for this plugin is: http://q4e.googlecode.com/svn/trunk/updatesite/.

Before using this new Maven project, it is necessary to install the UnBBayes libraries/jars in
your local maven repository. These jars were not found in common remote repositories.

In Windows, go to "<MEBN>/lib/" and run the "install_repository.bat" script to install all jars under "<MEBN>/lib/".
In Unix-like systems, go to "<MEBN>/lib/" and run the "install_repository.sh" instead.

If you do not have UnBBayes core in your local mvn repository already, 
then please build a jar file of UnBBayes core (or download it from sourceforge <https://sourceforge.net/projects/unbbayes/>)
and run the "mvn install:install-file" command.
For example: mvn install:install-file -DgroupId=br.unb.cic -DartifactId=unbbayes -Dversion=<VERSION OF YOUR JAR> -Dpackaging=jar -Dfile=<YOUR JAR FILE>

In the near future, these files shall be in unbbayes's remote project.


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