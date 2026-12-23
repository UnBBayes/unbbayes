CONFIGURING MAVEN
------------------

The first thing needed is to install the maven project in your computer.

After that, it is necessary to install the maven plugin for your IDE, in this case, the Eclipse IDE.
The update site for this plugin is: http://q4e.googlecode.com/svn/trunk/updatesite/.

THIRD-PARTY LIBRARIES (#1478)
-----------------------------
Every library UnBMiner needs comes from Maven Central, so nothing has to be installed by hand:
- MiGLayout 5.3 (com.miglayout:miglayout-swing and miglayout-core), BSD licence. It is copied into the
  plug-in zip's lib folder.
UnBMiner no longer uses Ptolemy's PtPlot (it was guess:plot:1.0, under the University of California's
BSD-style licence, and was never on Maven Central). The neural network's error chart is now
unbbayes.datamining.gui.neuralnetwork.ErrorChart.

<If you do not have UnBBayes in your local mvn repository, then execute the below command>
Go to \mvn_lib\unbbayes>
mvn install:install-file -DgroupId=guess -DartifactId=jpf -Dversion=1.5 -Dpackaging=jar -Dfile=jpf-1.5.jar
mvn install:install-file -DpomFile=pom.xml -Dpackaging=jar -Dfile=unbbayes-4.0.0.jar


<If you do not have learning module in your local mvn repository, then execute the below command>
Go to \mvn_lib\unbbayes>
mvn install:install-file -DgroupId=org.unbbayes -DartifactId=unbbayes.learning -Dversion=1.1.0 -Dpackaging=jar -Dfile=unbbayes.learning-1.1.0.jar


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