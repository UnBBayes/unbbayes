CONFIGURING MAVEN
------------------

The first thing needed is to install the maven project in your computer.

After that, it is necessary to install the maven plugin for your IDE, in this case, the Eclipse IDE.
The update site for this plugin is: http://q4e.googlecode.com/svn/trunk/updatesite/.

Before using this new Maven project, it is necessary to install the following libraries in
the local repository. These jars were not found in common remote repositories.

In the near future, these files shall be in unbbayes's remote project.

<If you do not have UnBBayes in your local mvn repository, then execute the below command>

(Recommended procedure)
-Checkout UnBBayes project from Subversion (<https://unbbayes.svn.sourceforge.net/svnroot/unbbayes/trunk/UnBBayes>)
to the current eclipse workspace, and then configure m2e plugin to "enable workspace resolution"

(alternative procedure)
Get the newest UnBBayes' JAR file and run the following command.
Substitute <UnBBayes Jar File> to the actual file name you have.
mvn install:install-file -DgroupId=org.unbbayes -DartifactId=unbbayes -Dversion=4.11.5 -Dpackaging=jar -Dfile=<UnBBayes Jar File>




This plug-in needs no other hand-installed library: its dependencies come from Maven Central
or from the modules aggregator (modules/pom.xml).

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

RUNNING AS A LIBRARY
-------------------

1. Generate a distribution by following the step 3 in Section "CREATING A RELEASE", 
2. Extract the content of the generated ZIP file, 
3. Include all jar files in the "lib" folder and in the root folder 
(you will supposedly find only the "unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<version>.jar" file in the root)
in your classpath.

Note: some useful classes/interfaces in this plug-in (when used as library) are:

The Markov Engine backend of the DAGGRE/SciCast projects (class edu.gmu.ace.scicast.MarkovEngineImpl and
interface edu.gmu.ace.scicast.MarkovEngineInterface) is not in this plug-in: it is the separate module
modules/MarkovEngine, which uses AssetAwareInferenceAlgorithm below.

Class - unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm (UnBBayes' inference algorithm class for most probable explanation algorithm)
Class - unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm (UnBBayes' inference algorithm class for "least" probable explanation algorithm)
Class - unbbayes.prs.bn.inference.extension.AssetAwareInferenceAlgorithm (UnBBayes' inference algorithm class for asset's update algorithm - the core of Markov Engine backend).
Test suite - unbbayes.prs.bn.inference.extension.AssetAwareInferenceAlgorithmTest (Sample usage of AssetAwareInferenceAlgorithm and soft evidence - can also be used as sample for the other algorithms if adapted).
Class - unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm (Bayes factor dynamic qualitative belief propagation -- to display direction and strength of influence with arc coloring and thickness).
Class - unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm (Mutual Information dynamic qualitative explanation -- to display information entropy with arc thickness).
