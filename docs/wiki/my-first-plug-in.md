<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [My First Plug-In](https://sourceforge.net/p/unbbayes/wiki/My%20First%20Plug-In/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2022-10-13  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Created the plug-in below in a new folder (the `plugin.xml` and `UnBBayesMainDelegator` of this page, a small `StubModule`, the `pom.xml` and `dist.xml` below, and `plugins/unbbayes.core` and `plugins/unbbayes.io.NetIO` copied from the core). Built it against core 4.22.19-SNAPSHOT (branch `build/148-modules-aggregator`, PR #161) with Java 21 (Temurin 21.0.13), Maven 3.10.2, macOS. `UnBBayesMainDelegator` started UnBBayes with `plug-in started - unbbayes.plugin.module.stub@1.0.0` in the log, and so did the zip unzipped into `plugins/` of a build of `main` (2aa972a71); JPF loaded `StubModule` from the plug-in's jar. Opening the Stub window from the menu was not checked.

<b>by Estevão Aguiar, 2012</b>

The Plug-in structure provides a way to run a new project inside the run environment of UnBBayes. The bind between the new plug-in and the core from UnBBayes happens in a way that no changes are needed in the core.
UnBBayes loads plug-ins with the [Java Plugin Framework (JPF)](http://jpf.sourceforge.net/).

First, to start building a new plug-in for UnBBayes it will be necessary to install [Apache Maven](https://maven.apache.org/). Maven is a tool for management of a software project. Maven can manage the building and documentation of a project. Then create a new Maven project, from the command line or with any IDE that supports Maven. The plug-in depends on the UnBBayes core, so install the core in your local Maven repository first, as described in [Building a plug-in](building-a-plug-in-with-eclipse.md#installing-the-unbbayes-core-in-your-local-maven-repository).

!!! tip "Start from an example"
    The simplest way to start is to copy an existing plug-in. Two small examples, each adding a "Stub" window
    (a module of category `tool`), are imported by [PR #144](https://github.com/UnBBayes/unbbayes/pull/144):
    `modules/unbbayes.plugins.examples.helloworld` and `modules/unbbayes.sample.helloworld`. Both build with
    `modules/pom.xml` ([PR #161](https://github.com/UnBBayes/unbbayes/pull/161)). The code and file names below
    come from `modules/unbbayes.plugins.examples.helloworld`.

A plug-in for UnBBayes must contain the following elements:

- Descriptor file of the plug-in: An XML file (`plugin.xml`) which contains metadata about the new plug-in.
- Classes: Java code files.
- Resources: Images, icons, message files and text.

The new Maven project must contain, essentially, the following structure:

- `src/main/java`: Default directory from Maven. The Java code of the plug-in must be inside it.
- `src/test/java`: Default directory from Maven. The code of the test stub `UnBBayesMainDelegator` must be inside it. The stub is used in order to test the new plug-in running inside UnBBayes.
- `plugins`: Essential directory for UnBBayes plug-in structure. All the plug-ins used in UnBBayes must be inside it. Essentially it must contain `unbbayes.core` (which declares the extension points) and the plug-ins your plug-in needs, for example `unbbayes.io.NetIO` to open `.net` files. They can be copied from the directory with the same name in the UnBBayes core (which today also has `unbbayes.io.DneIO`, `unbbayes.io.GZIPNetIO`, `unbbayes.io.LibDAIFactorGraphIO`, `unbbayes.io.XMLBIFIO` and `unbbayes.prs.extension.impl.ProbabilisticNodePluginStub`). The new plug-in must be here too, as well:
    - new plug-in name (e.g. `unbbayes.plugin.module.stub`): Subdirectory of `plugins`. Plug-in directory. Must contain the items below:
        - `icons`: The new plug-in icon that will appear on the interface could be here.
        - `plugin.xml`: It contains information about the plug-in (e.g. necessary plug-ins and resources, information about the extension point that binds UnBBayes to the plug-in).
- `pom.xml`: Configuration file of a Maven project. It contains most of the information needed to build the plug-in: its identification, its dependencies (at least the UnBBayes core, `org.unbbayes:unbbayes`, with scope `provided`), and, optionally, licence, mailing lists and developers. It is a complex file and it is not necessary to understand all it does, just to know how to use it effectively.

The example's `plugins/unbbayes.plugin.module.stub/plugin.xml` declares a plug-in that requires the core plug-in,
puts its jar and its icons on the plug-in's class path, and extends the core's `Module` extension point with the
class `unbbayes.plugin.module.stub.StubModule` (a subclass of `unbbayes.util.extension.UnBBayesModule`):

```xml
<plugin id="unbbayes.plugin.module.stub" version="1.0.0">
    <requires>
        <import plugin-id="unbbayes.util.extension.core"/>
    </requires>
    <runtime>
        <library type="resources" path="icons/" id="icons">
            <export prefix="*"/>
        </library>
        <library id="unbbayes.plugin.module.stub" path="unbbayes.plugin.module.stub-1.0.0.jar" type="code">
            <export prefix="*"/>
        </library>
    </runtime>
    <extension plugin-id="unbbayes.util.extension.core" point-id="Module" id="stub">
        <parameter id="class" value="unbbayes.plugin.module.stub.StubModule" />
        <parameter id="name" value="stub" />
        <parameter id="description" value="Stub" />
        <parameter id="icon" value="plugin-icon.png" />
        <parameter id="category" value="tool" />
    </extension>
</plugin>
```

UnBBayes 5 refuses a plug-in that imports the core without a version, as above. Write the version too:
[Say which core your plug-in needs](../developer/plugins.md#say-which-core-your-plug-in-needs).

The extension points, and the parameters each one takes, are described in the comments of
[`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml) in the core.

### The menu name in other languages

`name` and `description` are one text each, in one language. From core 4.50.0, a plug-in can translate them
([#552](https://github.com/UnBBayes/unbbayes/issues/552)): put a resource bundle named after the plug-in id,
`<plugin id>.PluginResources`, in the plug-in's jar, with the keys `<extension id>.name` (the menu item) and
`<extension id>.description` (its tool tip). For the stub above, `src/main/resources/unbbayes/plugin/module/stub/PluginResources_pt.properties`:

```properties
stub.name=Esbo\u00e7o
stub.description=Um m\u00f3dulo de exemplo
```

UnBBayes shows the text for the language it runs in, and `plugin.xml`'s text when the bundle has
none. Keep the English bundle, if you add one, equal to `plugin.xml`: older cores show `plugin.xml`. It is a
naming convention, not a `plugin.xml` parameter, because the plug-in framework rejects an extension with a
parameter its extension point does not declare. Write letters outside ASCII as `\u` escapes, so Java 8 reads
them too.

### Icons that follow the theme

The `icon` parameter can name an `.svg` file instead of a `.png` or `.gif`. UnBBayes draws an SVG icon like
its own toolbar icons: at 16 pixels, sharp on HiDPI screens, and in the text colour, so it is dark on the light
theme and light on the dark theme. Draw the SVG on a 24×24 view box with `stroke="currentColor"` and no fill,
like the [Lucide](https://lucide.dev) icons the core uses.

An icon the plug-in loads in its own code, for a button or a tab, comes from the plug-in's jar, which only the
plug-in's class loader sees. From core 4.50.0, `unbbayes.gui.SvgIcons.forPlugin` loads it through the
class loader of a class you pass ([#1804](https://github.com/UnBBayes/unbbayes/issues/1804)):

```java
ImageIcon icon = SvgIcons.forPlugin(getClass(), "icons/svg/my-action.svg");
if (icon == null) { // no such file: keep the old bitmap
    icon = new ImageIcon(getClass().getResource("/icons/my-action.png"));
}
```

The path has no leading slash. `SvgIcons.load(path, size, classLoader)` does the same at another size.

### API changes in core 4.50.0

`GlobalOptionsDialog.getAlgorithmToOptionMap()`, and its protected `loadAlgorithmsAsPlugins()` and
`getDefaultAlgorithms()`, now use `Map<JRadioButton, InferenceAlgorithmOptionPanel>` instead of
`JRadioButtonMenuItem` keys ([#552](https://github.com/UnBBayes/unbbayes/issues/552)). The change is
incompatible in source and in binary. If your plug-in calls or overrides them, change the key type and rebuild it
against 4.50.0. Nothing else in the repository uses them.

To test the plug-in, run the program from the stub test class called `UnBBayesMainDelegator`, with the plug-in project's folder as working directory, so that UnBBayes finds its `plugins` folder (see [Running the plug-in from its source code](building-a-plug-in-with-eclipse.md#running-the-plug-in-from-its-source-code)). See its code below:

```java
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
	}

	/**
	 * It just delegates to UnBBayes' main
	 * @param args
	 */
	public static void main(String[] args) {
		// change default locale
		Locale.setDefault(Locale.forLanguageTag("pt"));
		// enable debug mode
		Debug.setDebug(true);
		// delegate to UnBBayes
		unbbayes.Main.main(args);
	}
}
```

A minimal `pom.xml` for this plug-in (the example's `pom.xml` has the same coordinates, plus a licence, mailing
lists and developers):

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>org.unbbayes</groupId>
  <artifactId>unbbayes.plugin.module.stub</artifactId>
  <!-- the jar name in plugin.xml must match: unbbayes.plugin.module.stub-1.0.0.jar -->
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>8</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.unbbayes</groupId>
      <artifactId>unbbayes</artifactId>
      <!-- the version of the core you installed (core pom.xml) -->
      <version>4.22.19-SNAPSHOT</version>
      <scope>provided</scope>
    </dependency>
  </dependencies>
  <build>
    <plugins>
      <plugin>
        <artifactId>maven-assembly-plugin</artifactId>
        <version>3.7.1</version>
        <configuration>
          <descriptors>
            <descriptor>dist.xml</descriptor>
          </descriptors>
        </configuration>
      </plugin>
    </plugins>
  </build>
</project>
```

To install the plug-in in UnBBayes, build its zip with `mvn -DskipTests package assembly:single` and unzip it into
the `plugins` folder of an UnBBayes installation. The zip's content is described by the project's `dist.xml`. This
one puts the plug-in's folder (`plugin.xml`, `icons/` and the jar) at the root of the zip:

```xml
<assembly>
  <id>dist</id>
  <formats>
    <format>zip</format>
  </formats>
  <includeBaseDirectory>false</includeBaseDirectory>
  <fileSets>
    <fileSet>
      <directory>plugins/unbbayes.plugin.module.stub</directory>
      <outputDirectory>unbbayes.plugin.module.stub</outputDirectory>
    </fileSet>
    <fileSet>
      <directory>target</directory>
      <outputDirectory>unbbayes.plugin.module.stub</outputDirectory>
      <includes>
        <include>*.jar</include>
      </includes>
    </fileSet>
  </fileSets>
</assembly>
```

The `dist.xml` of `modules/unbbayes.plugins.examples.helloworld` copies the plug-in's folder into `icons/`, so its
zip has the icon at `icons/icons/plugin-icon.png`, not at `icons/plugin-icon.png` where `plugin.xml` looks for it.

---

*This page has 1 comment(s) on SourceForge; they were not copied. See [the original page](https://sourceforge.net/p/unbbayes/wiki/My%20First%20Plug-In/).*
