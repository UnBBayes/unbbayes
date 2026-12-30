# Plug-ins: overview

Most of UnBBayes beyond Bayesian networks and influence diagrams comes as plug-ins: MEBN/PR-OWL,
object-oriented and multiply sectioned networks, learning, sampling, and even the core's own file formats.
This page explains how plug-ins work, where their source code is, and how to build them. The step-by-step
guides are the pages [My first plug-in](../wiki/my-first-plug-in.md) and
[Building a plug-in with Maven](../wiki/building-a-plug-in-with-eclipse.md).

## How plug-ins work

UnBBayes plug-ins use the interfaces and the `plugin.xml` of the
[Java Plugin Framework](https://jpf.sourceforge.net/) (JPF), version 1.5. UnBBayes 5 loads them with
[its own loader](#the-plug-in-loader-of-unbbayes-5); UnBBayes 4 used JPF itself. A plug-in is a folder with:

- a **descriptor**, `plugin.xml`: the plug-in's id and version, the plug-ins it requires, its jars and
  resources (`<runtime>`), and the extensions it provides;
- its **jar** (or classes) and resources, such as icons.

The core is a plug-in too: [`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml)
(id `unbbayes.util.extension.core`) declares the **extension points**, the places where other plug-ins
can add something. A plug-in requires the core and declares an `<extension>` of one of them, with the
class that implements it. For example, the `.net` format is the plug-in
[`plugins/unbbayes.io.NetIO/plugin.xml`](../../plugins/unbbayes.io.NetIO/plugin.xml):

```xml
<plugin id="unbbayes.io.NetIO" version="1.0.1">
    <requires>
        <import plugin-id="unbbayes.util.extension.core"/>
    </requires>
    <extension plugin-id="unbbayes.util.extension.core" point-id="PNIO" id="NetIO">
        <parameter id="class" value="unbbayes.io.NetIO" />
        <parameter id="name" value="NET" />
    </extension>
</plugin>
```

### The core's extension points

| Extension point | Adds | Implements | Used by, for example |
|---|---|---|---|
| `Module` | a whole tool in its own window, with a menu item and a toolbar button (category `bn`: **New...**; `tool`: **Tools**; `sampling`: **Sampling**; none: **Plugins**) | `unbbayes.util.extension.UnBBayesModule` | `unbbayes.prs.mebn`, `unbbayes.prs.oobn`, `unbbayes.prs.msbn`, `unbbayes.learning`, the hello-world example |
| `PNIO` | a file format for Bayesian networks and influence diagrams | `unbbayes.io.BaseIO` | the core's `.net`, `.net.gz`, `.dne`, XMLBIF and libDAI formats |
| `InferenceAlgorithm` | an inference algorithm, with its options panel in **Global Option** | `unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel` | `unbbayes.prs.bn.incrementalJT`, `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm`, `unbbayes.simulation.likelihoodweighting.inference`, `unbbayes.simulation.sampling.GibbsSampling` |
| `PluginNode` | a new node type, with its shape and its table editor | `unbbayes.prs.extension.IPluginNode` | `ProbabilisticNodePluginStub` |
| `ProbabilityFunctionPanel` | another editor for the table of an existing node type | `unbbayes.gui.table.extension.IProbabilityFunctionPanelBuilder` | `unbbayes.prs.bn.inference.extension.NoisyMax` (noisy-MAX tables) |
| `ResourceBundle` | translations | `java.util.ListResourceBundle` | `unbbayes.oobn.resources.ja` (Japanese) |

The descriptor of the core documents each one and its parameters. A plug-in can declare extension points
of its own: the MEBN plug-in has `MEBNIO`, `KnowledgeBase`, `SSBN`, `MEBNEditorPanel` and
`MEBNPluginNode`, which other plug-ins extend.

### How UnBBayes finds them

At start-up UnBBayes reads every folder inside **`plugins/` in the working directory** and loads the
plug-ins it finds there (`UnBBayesPluginContextHolder`). So:

- start UnBBayes from its own folder (the launchers do), or the plug-ins, and the file formats with them,
  are not found ([#34](https://github.com/UnBBayes/unbbayes/issues/34));
- to install a plug-in, **unzip** its distribution zip into `plugins/`, so that `plugins/<plug-in>/plugin.xml`
  exists. Copying the zip itself into `plugins/` is not enough: in a test with the hello-world example
  the zip was ignored and the unzipped folder worked;
- UnBBayes also reads a second, per-user folder, **`~/.unbbayes/plugins`** (in your home folder; created the first
  time UnBBayes starts). Put your own plug-ins there, unzipped the same way. This is the folder to use with the
  zero-install desktop app, whose own `plugins` folder is read-only. To use another folder, start UnBBayes with
  `-Dunbbayes.user.plugins=<folder>`;
- **UnBBayes 5** also has a folder of its own, `~/.unbbayes/5/plugins`. Its plug-in manager, **Plugins > Manage
  plug-ins…**, writes only there; see [Add a plug-in](../get-started/install.md#4-add-a-plug-in);
- if there are several copies of a plug-in, **the newest one loads**, whichever folder it is in. Of the same
  version, the one in `plugins/` loads. If the newest can't be used, for example because it needs a newer UnBBayes, the
  newest one that can be used loads, and a notice at start-up says so. The error output names each copy that was left out
  (since version 4.53.0; before, a copy in your folder was refused, also a newer one).
  A copy of UnBBayes' own core (`unbbayes.util.extension.core`) in your folder never loads;
- **Plugins > Reload Plugins** loads plug-ins added while UnBBayes is running.

When a plug-in is loaded, its menu items and buttons appear: with the hello-world example unzipped into
`plugins/`, the main window gets a **Tools** menu with an item **stub**.

## Where the plug-ins' source code is

The plug-ins were developed in the same SourceForge SVN repository as the core, next to it in `trunk`.
They are in this repository, with their history, under **`modules/<name>/`**, one folder per SVN project
([PR #144](https://github.com/UnBBayes/unbbayes/pull/144)). Each module is a Maven project with
its own `pom.xml` and a `plugins/` folder with its descriptor; its `dist.xml` describes its zip. The
folder [`plugins/`](../../plugins/unbbayes.core/plugin.xml) at the root holds only the descriptors of the
core's own plug-ins.

The main modules: `unbbayes.prs.mebn` (MEBN and PR-OWL), `unbbayes.gui.mebn.ontology.protege` (PR-OWL 2),
`unbbayes.prs.oobn`, `unbbayes.prs.msbn`, `unbbayes.prs.prm`, `unbbayes.learning`,
`unbbayes.learning.incrementalLearning`, the samplers `unbbayes.simulation.*`, and two small examples,
`unbbayes.plugins.examples.helloworld` and `unbbayes.sample.helloworld`.

## Build them

[`modules/pom.xml`](../../modules/pom.xml) is an **aggregator**
([PR #161](https://github.com/UnBBayes/unbbayes/pull/161)) that builds the modules that compile against the current core, in
dependency order. Install the core first:

```sh
mvn -B -DskipTests install                       # the core, at the repository root
mvn -B -DskipTests install -f modules/pom.xml    # the modules
```

To build one module, and its zip:

```sh
cd modules/unbbayes.plugins.examples.helloworld
mvn -DskipTests package assembly:single          # target/<plug-in>-<version>-dist.zip
```

Then unzip `target/*-dist.zip` into the `plugins/` folder of an UnBBayes installation, or use the plug-in
zips attached to each [release](https://github.com/UnBBayes/unbbayes/releases). The
[`modules/README.md`](../../modules/README.md) lists the modules, which ones the aggregator builds, and their
tests.

## Write your own

1. Start from `modules/unbbayes.plugins.examples.helloworld`: a `Module` that opens a window.
2. Follow [My first plug-in](../wiki/my-first-plug-in.md) for the project layout, `plugin.xml` and the
   module class. [Seu primeiro plug-in, nomes traduzidos e ícones](../pt/primeiro-plugin.md) (in Portuguese)
   sums up what changed for plug-in authors in 4.50.0: translated names and icons.
3. Follow [Building a plug-in with Maven](../wiki/building-a-plug-in-with-eclipse.md) to build it, run it
   from its source folder (`UnBBayesMainDelegator`) and debug it.
4. Pick the extension point from the table above, and read its comment in the core's `plugin.xml`.

5. Say which core your plug-in needs, as below.

Known issues of JPF, which UnBBayes 4 used, are on [Compatibility issue of OpenJDK and JPF](../wiki/compatibility-issue-of-openjdk-and-jpf.md).

## The plug-in loader of UnBBayes 5

UnBBayes 5 loads plug-ins with its own loader, in the core
([`unbbayes.util.extension.loader`](../../src/main/java/unbbayes/util/extension/loader/package-info.java)). It
implements JPF's interfaces (`org.java.plugin`), so a plug-in calls what it called before, and it looks for classes and
resources in the order that JPF did. A plug-in needs no new version because of the loader.

### What it refuses in `plugin.xml`

A `plugin.xml` that uses one of these forms, which JPF accepts, is **not loaded**, and the plug-ins that import yours
can't be used either. At the start, UnBBayes names the plug-in and the reason.

| Refused | Write instead |
|---|---|
| a fragment (`<plugin-fragment>`) | one plug-in with everything in it |
| `<import ... optional="true">` | a required import, or a second plug-in for the part that needs the other one |
| `<import ... exported="true">` | each plug-in imports by itself what it uses |
| `<import ... reverse-lookup="true">` | the other plug-in imports yours, or yours declares an extension point |
| `<export prefix="...">` with anything but `*` | `<export prefix="*"/>`, and a library without `<export>` for what is private |

### What differs from JPF in Java code

- **Some methods of JPF's interfaces that nothing in UnBBayes calls throw `UnsupportedOperationException`:**
  - `PluginManager`: `shutdown`, `deactivatePlugin`, `disablePlugin`, `enablePlugin`, `isPluginEnabled`,
    `registerListener`, `unregisterListener`;
  - `PluginRegistry`: `unregister`, `extractVersion`, `configure`, `registerListener`, `unregisterListener`;
  - `ExtensionPoint`: `getAvailableExtension`, `isExtensionAvailable`, `getConnectedExtension`,
    `isExtensionConnected`, `getDescendants`;
  - `Extension.Parameter`: `getSuperParameter` and every `valueAs...` except `valueAsString`. For the others, read
    `rawValue()` and convert it yourself;
  - `ParameterDefinition`: `getSubDefinition`, `getSuperDefinition`;
  - for the documentation in a `plugin.xml`: `getDocsPath`, and `getDocumentation` on everything but the
    `PluginDescriptor` (`PluginDescriptor.getDocumentation()` works).
- **Don't count on JPF's own classes** in `org.java.plugin.standard`: the manager, the registry and the class loaders
  are UnBBayes' own, so a cast to JPF's fails.
- **A native library inside a jar** isn't unpacked. Put the file in a `type="resources"` library of the plug-in.

### Go back to JPF, to compare

If a plug-in that works with JPF doesn't work with UnBBayes' loader, start UnBBayes with JPF once and compare, and
[report it](https://github.com/UnBBayes/unbbayes/issues/new). The Java option is `-Dunbbayes.plugin.loader=jpf`. It is
there in 5.0.x only. UnBBayes writes `Plug-ins are loaded by JPF` to its log when it is on.

- **The zip download:** `JAVA_OPTS=-Dunbbayes.plugin.loader=jpf ./unbbayes.sh`; on Windows,
  `set JAVA_OPTS=-Dunbbayes.plugin.loader=jpf` and then `unbbayes.bat`.
- **The installed desktop app:** add the line `java-options=-Dunbbayes.plugin.loader=jpf` under `[JavaOptions]` in
  `UnBBayes.app/Contents/app/UnBBayes.cfg` (macOS) or `UnBBayes/lib/app/UnBBayes.cfg` (Linux), and remove it
  afterwards. This is for support and developers: **on macOS, editing the file breaks the app's signature.** It was tried
  on local arm64 builds for macOS and Linux, where the edited macOS app still started from a terminal; a downloaded copy
  that macOS has quarantined was not tried. The installed Windows app isn't covered here: it wasn't tried, so compare
  with the zip download there.

## Say which core your plug-in needs

Import the core with a version and `match="compatible"`:

```xml
<requires>
    <import plugin-id="unbbayes.util.extension.core" plugin-version="4.49.0" match="compatible"/>
</requires>
```

This means version 4.49.0 or any later 4.x. UnBBayes 5.0 may change or remove what your plug-in calls, so it doesn't load
a plug-in made for 4.x. At the start it names the plug-in and says that it needs a newer version. For a plug-in made for
UnBBayes 5, write `plugin-version="5.0.0" match="compatible"`. [Move your plug-in from UnBBayes 4 to 5](migrate-plug-in-to-5.md)
has all the steps.

- **Which version to write:** the core you build and test with, or an older one that you have tested too. Don't write the
  newest one by habit: people with an older 4.x could then not use your plug-in.
- **Import the core even if you import another plug-in**, such as MEBN. That import says nothing about the core.
- **Without a version, with `match="greater-or-equal"`, or without importing the core at all,** UnBBayes 4.x accepts the
  plug-in on any later core. 5.0 still refuses it, unless the version you write is a 5.x: no version, or no import of
  the core, counts as 4.
- **If your plug-in needs another one that 5.0 refuses,** yours isn't loaded either, and the message names the one it needs.

In this repository, `tools/checks/plugin_imports.py` checks every plug-in that ships. Those that don't follow the rule yet
are listed in `tools/checks/allowlist.toml`. Each one changes with its next version.

## Examples for File > Open Example

Put example models in an `examples/` folder at the top of the plug-in's folder. **File > Open Example...** shows them under
the plug-in's name. To give them names, add `examples/examples.json` (UTF-8):

```json
{
  "examples": [
    {
      "file": "mebn/StarTrek/StarTrek.ubf",
      "name": {"en": "Star Trek", "pt": "Star Trek"},
      "description": {"en": "Which starships are a danger?", "pt": "Quais naves são um perigo?"}
    }
  ]
}
```

- They show in the order of the list. Files that are not on it, such as data files, stay hidden.
- An entry can name the evidence that comes with it, in `evidence`: a list, each with `file`, `name` and `description` as
  above. A plug-in's window reads it with `unbbayes.gui.OpenedExample.of(component)`, which also says where the example is
  (new in core 4.55.0).
- `file` is relative to `examples/` and must be inside it. For a model made of several files, name their folder.
- An entry that names no such file is left out. Without a list, or with one that is not valid JSON, every file UnBBayes can
  open shows by its file name.

## File formats: say which files you write

UnBBayes asks before saving replaces a file. It knows the file the user chose, but not the others a format writes. If your
`BaseIO` adds an extension to the name, or writes a second file beside it, override `getFilesWritten`. The question then
names every one of them that exists:

```java
/** X.ubf, and X.owl beside it. */
@Override
public List<File> getFilesWritten(File output, Graph graph) {
    String base = output.getPath().replaceAll("\\.ubf$", "");
    return Arrays.asList(new File(base + ".ubf"), new File(base + ".owl"));
}
```

`graph` is the network or model that would be saved, for a format that names its files after what is in it. The MSBN
plug-in, for example, saves to a folder, with one file for each section.

The method is optional: by default a format writes the chosen file alone. It is new in core 4.52.0. A plug-in that builds
against an older core leaves `@Override` out: UnBBayes 4.52.0 still calls the method, and older versions ignore it.

### Keep the note *learned from a file*

A network can have a note that its numbers come from somebody's data file:
[`LearnedFromFile`](../../src/main/java/unbbayes/prs/LearnedFromFile.java), new in core 4.53.0. If your format doesn't
keep it, UnBBayes writes it beside the network, in `<file>.provenance.json`, when a person saves in the window. You don't
need to do anything.

To keep it inside your file, which survives when somebody copies only that file, write `LearnedFromFile.textOf(graph)` as it
is, put it back with `LearnedFromFile.setText(graph, text)` when you load, and say so:

```java
@Override
public boolean keepsLearnedFromFile(File file) {
    return true;
}
```

A plug-in that makes a new network from another one should bring the note along: `LearnedFromFile.addFrom(copy,
LearnedFromFile.textOf(original))`.

## Where this is in the code

| Part | Class |
|---|---|
| Extension points | [`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml), [`PluginCore`](../../src/main/java/unbbayes/util/extension/PluginCore.java) |
| Loading plug-ins | [`UnBBayesPluginContextHolder`](../../src/main/java/unbbayes/util/extension/manager/UnBBayesPluginContextHolder.java) |
| Modules | [`UnBBayesModule`](../../src/main/java/unbbayes/util/extension/UnBBayesModule.java), [`UnBBayesModuleBuilder`](../../src/main/java/unbbayes/util/extension/UnBBayesModuleBuilder.java) |
| Node types, table editors, algorithms | [`CorePluginNodeManager`](../../src/main/java/unbbayes/util/extension/manager/CorePluginNodeManager.java), [`CoreCPFPluginManager`](../../src/main/java/unbbayes/util/extension/manager/CoreCPFPluginManager.java), [`CoreInferenceAlgorithmOptionPanelPluginManager`](../../src/main/java/unbbayes/util/extension/manager/CoreInferenceAlgorithmOptionPanelPluginManager.java) |
