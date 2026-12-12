UNBBAYES PLUG-IN TEMPLATE (HELLO WORLD)
=======================================

This is the template for a new UnBBayes plug-in. It adds a "stub" window under the Tools menu.
UnBBayes loads plug-ins with the Java Plug-in Framework (JPF). A step-by-step guide is the
"My first plug-in" page of the UnBBayes documentation (docs/wiki/my-first-plug-in.md).

License: GNU LGPL v3, like the UnBBayes core.


WHAT IS IN HERE
---------------
pom.xml                    the Maven build. The UnBBayes core is a "provided" dependency.
dist.xml                   what goes into the plug-in ZIP.
src/main/java              the plug-in's code (StubModule extends unbbayes.util.extension.UnBBayesModule).
src/test/java              UnBBayesMainDelegator: starts UnBBayes with this folder's plug-ins (for the IDE).
plugins/unbbayes.plugin.module.stub/plugin.xml
                           the plug-in descriptor: id, version, jar, and the extension it adds
                           (here the core's "Module" extension point).
plugins/unbbayes.core, plugins/unbbayes.io.NetIO
                           copies of core descriptors, only used by UnBBayesMainDelegator.


MAKING YOUR OWN PLUG-IN
-----------------------
1. Copy this folder.
2. In pom.xml, change groupId, artifactId, version, name and description.
3. Rename plugins/unbbayes.plugin.module.stub and, in its plugin.xml, change the plug-in id (it must be
   unique among all installed plug-ins), the version, and the jar name: <artifactId>-<version>.jar.
   Update the folder names in dist.xml.
4. Write your classes. The extension points, and the parameters each one takes, are described in the
   comments of plugins/unbbayes.core/plugin.xml in the UnBBayes core.


BUILDING
--------
Install the UnBBayes core in your local Maven repository first (in the core's folder):

    mvn -DskipTests install

Then, in this folder:

    mvn package

This makes target/unbbayes.plugin.module.stub-1.0.0.jar and the plug-in ZIP,
target/unbbayes.plugin.module.stub-1.0.0-dist.zip.


INSTALLING IN UNBBAYES
----------------------
Unzip the ZIP into the "plugins" folder of an UnBBayes installation. This creates
plugins/unbbayes.plugin.module.stub-1.0.0/. Restart UnBBayes (or use Plugins > Reload
Plugins): "stub" appears under Tools.


RUNNING FROM YOUR IDE
---------------------
Run the main method of src/test/java/UnBBayesMainDelegator.java with this folder as the working
directory, so that UnBBayes finds this folder's "plugins" folder.
