<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [My First Plug-In](https://sourceforge.net/p/unbbayes/wiki/My%20First%20Plug-In/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2022-10-13  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

<b>by Estevão Aguiar, 2012</b>

The Plug-in structure provides a way to run a new project inside the run environment of UnBBayes. The bind between the new plug-in and the core from UnBBayes happens in a way that no changes are needed in the core.

First, to starting the building of a new plug-in for UnBBayes it will be necessary to install [Apache Maven][1]. Maven is a tool for management of a software project. Maven can manage the building and documentation of a project. Second, it will be necessary to install the Maven plug-in in the Eclipse IDE. Finally, a new Maven project must be build using the IDE.

[1]: http://maven.apache.org/

A plug-in for UnBBayes must contain the following elements: 
<ul>
<li>Descriptor file of the plug-in: A XML file which contains metadata about the new plug-in.</li>
<li>Classes: Java code file.</li>
<li>Resources: Images, icons, message files and text.</li></ul>

The new Maven project must contain, essencially, the following structure:
<ul>
	<li> src/main/java: Default directory from Maven. The java code from plug-in must be inside it.</li>
	<li> src/test/java: Default directory from Maven. The code of the test stub "UnBBayesMainDelegator" must be inside it. The stub is used in order to test the new plug-in running inside UnBBayes. </li>
	<li> JRE System Dependencies: Default directory from Maven. Libraries from java environment.</li>
	<li> Maven Dependencies: Default directory from Maven. Maven dependencies which are referenced from Maven repository. The dependencies specifications are in pom.xml file. </li>
	<li> plugins: Essencial directory for UnBBayes plug-in structure. All the used plugins in UnBBayes must be inside it. Essencially it must contain the following plugins, that cam be get from the directory with the same name in UnBBayes core: unbbayes.core and unbbayes.io.NetIO. The new plug-in must be here too, as well. </li> 
		<ul> <li> new plugin name (e.g. unbbayes.plugin.module.stub): Subdirectory of plugins. Plug-in directory. Must contain the itens below:
			<ul><li>  icons: The new plug-in icon that will appear on the interface could be here.</li>
			<li> plugin.xml: It contains informations about the plug-in (e.g. necessary plugins and resources, informations about extension point that binds UnBBayes to the plug-in)</li></ul></ul> 
	<li> pom.xml: Configuration file from a Maven project. It contains the great part of necessary informations for the plug-in building. It is a complex file and it is not necessary to understand all it does, just to know how to use it effectively. It brings plug-in identification informations, besides other informations that could be added, like: licence, mailing and developers. It must have, essencially, plug-in dependencies information.</li></ul>
		
<i>Tip: Download an existing plug-in file for UnBBayes and analyze its operation in order to learn how to build yours.</i>

After all, there is necessary to run the program from the stub test class called UnBBayesMainDelegator. See its code below:

```java
import java.io.IOException;
import java.util.Locale;
import unbbayes.util.Debug;

/**
 * This is just a stub in order to test this plugin
 * on UnBBayes
 * @author Shou Matsumoto
 *
 */
public class UnBBayesMainDelegator {

	/**
	 * Default empty constructor
	 */
	protected UnBBayesMainDelegator() {
		// TODO Auto-generated constructor stub
	}

	/**
	 * It just delegates to UnBBayes' main
	 * @param args
	 * @throws AclFormatException 
	 * @throws IOException 
	 */
	public static void main(String[] args) throws IOException {
		// change default locale
		Locale.setDefault(new Locale("pt"));
		// enable debug mode 
		Debug.setDebug(true);
		// delegate to UnBBayes		
		unbbayes.Main.main(args);
	}
}
```

---

*This page has 1 comment(s) on SourceForge; they were not copied. See [the original page](https://sourceforge.net/p/unbbayes/wiki/My%20First%20Plug-In/).*
