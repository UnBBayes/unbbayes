# Install and run

UnBBayes is a Java desktop application. No Java of your own? Take the [desktop app with its own Java](desktop-app.md) instead. Otherwise you need a Java runtime, then either the release zip or a build
from the source code. The same steps work on Windows, macOS and Linux.

*Em português: [Instalar e executar](../pt/instalar.md).*

## 1. Install Java

UnBBayes needs **Java 21 or later**; versions before 5.0 also ran on older ones. Install a Java 21 runtime or JDK, for
example [Eclipse Temurin](https://adoptium.net/) 21. The desktop packages bring their own Java, so with one of them you
can skip this step. Check what you have:

```sh
java -version
```

If the command is not found, install a JDK or JRE and open a new terminal.

## 2. Get UnBBayes

### Option A: the release zip

Releases are published on GitHub. Below, `<version>` stands for the number on the release page.

1. Download `unbbayes-<version>.zip` from the current core release, linked from the
   [download page](https://unbbayes.org/download/#products).
   The same page has the plug-in ZIPs and `SHA256SUMS.txt`, to check the downloads
   (`shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux). [What's new](../project/whats-new/index.md) lists
   the changes.
2. Unzip it anywhere. You get a folder `unbbayes-<version>/` with:

    | File or folder | What it is |
    |---|---|
    | `unbbayes.jar` | the program |
    | `lib/` | the libraries it needs (keep them next to the jar) |
    | `plugins/` | the core plug-ins: file formats `.net`, `.dne`, XMLBIF |
    | `examples/bn/` | example networks, in `net/`, `dne/` and `xml-bif/` |
    | `unbbayes.bat`, `unbbayes.sh` | launchers for Windows and Linux/macOS |
    | `LICENSE.txt`, `RELEASE.txt` | licence and release notes |

Plug-ins (MEBN, learning, sampling and others) are added once UnBBayes runs: see
[Add a plug-in](#4-add-a-plug-in).

Older versions, up to 4.22.18 (2020), are on [SourceForge](https://sourceforge.net/projects/unbbayes/files/).

### Option B: build from the source code

You need [Git](https://git-scm.com/), JDK 21 and [Maven](https://maven.apache.org/) 3.

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -DskipTests -Dgit.commit="$(git rev-parse --short HEAD)" package assembly:single
```

This writes `target/unbbayes-<version>-dist.zip` , with
the same layout as the release zip, except that the jar keeps its version in its name
(`unbbayes-<version>.jar`). Unzip it and continue below; the launchers find either name.
The `-Dgit.commit` part puts the short git commit in the Build ID that Help > About shows; without it the
Build ID ends in `unknown`.

!!! note
    The jar in `target/` alone does not start: it looks for its libraries in a `lib/` folder next to it,
    which only the zip has.

## 3. Start UnBBayes

In the unzipped folder, run the launcher:

=== "Windows"

    Double-click `unbbayes.bat`, or in a command prompt:

    ```bat
    cd unbbayes-<version>
    unbbayes.bat
    ```

=== "Linux and macOS"

    ```sh
    cd unbbayes-<version>
    ./unbbayes.sh
    ```

=== "Any system"

    ```sh
    cd unbbayes-<version>
    java -jar unbbayes.jar
    ```

The launchers run `java -jar` with more memory (`-Xms128M -Xmx1024M`) and an XML setting used when
saving XMLBIF files, and find the plug-ins in their own folder, so they work from any folder.
Large networks may need more memory: raise `-Xmx`, for example `java -Xmx4g -jar unbbayes.jar`, or
`JAVA_OPTS=-Xmx4g ./unbbayes.sh`.

The main window opens with the **File**, **Edit**, **View**, **Window**, **Plugins** and **Help** menus.
**Help → User guide** opens this site. Continue with [Your first Bayesian network](first-network.md).

![The main window with asia.net open](../assets/whats-new/4.38.64/after/light/02-edit.png#only-light)
![The main window with asia.net open](../assets/whats-new/4.38.64/after/dark/02-edit.png#only-dark)

### Language

Menus and messages are in English or Portuguese, following the language of your system. To choose one,
pass it to Java before `-jar`:

```sh
java -Duser.language=pt -jar unbbayes.jar   # português
java -Duser.language=en -jar unbbayes.jar   # English
```

## 4. Add a plug-in

!!! note
    UnBBayes 5.0 isn't out yet. With UnBBayes 4, add a plug-in [by hand](#by-hand).

A plug-in adds a kind of model, a way to calculate or a tool. UnBBayes 5 installs, updates and removes them in one
window: **Plugins > Manage plug-ins…**. It needs the internet.

### Install one

1. Open **Plugins > Manage plug-ins…** and choose **More plug-ins**. To find one, type in **Search plug-ins…**.
2. Click **Install** beside its name. The list says when plug-ins are experimental: they can still change. If the row says *Also installs* or *Also updates*, those come with it.
3. Click **Restart UnBBayes** when you are ready. The plug-in appears after the restart, and until then **Undo** takes
   the click back. UnBBayes asks about unsaved work before it closes.

The pictures are examples: your list and versions will be others.

![The plug-in manager at More plug-ins: each plug-in by theme, with one sentence and an Install button](../assets/plugin-manager/light/more.png#only-light)
![The plug-in manager at More plug-ins: each plug-in by theme, with one sentence and an Install button](../assets/plugin-manager/dark/more.png#only-dark)

Click a plug-in's name to open its page: what it is for, where to find it in UnBBayes, what it needs, its tutorial and
what is new.

![The page of Gibbs sampling: version, size, where it is, what it needs, what it is for and its tutorial](../assets/plugin-manager/light/page.png#only-light)
![The page of Gibbs sampling: version, size, where it is, what it needs, what it is for and its tutorial](../assets/plugin-manager/dark/page.png#only-dark)

### Update or remove one

**Installed** lists what you have. When there are newer versions, the box at the top has **Update all**, and each row
has **Update**. Your models don't change. **Remove** is on the page of a plug-in that you installed; one
that comes with UnBBayes stays. A plug-in that isn't in use is under
*Need your attention*, with the reason.

![The plug-in manager at Installed: a box with Update all, the plug-ins that need your attention, then each plug-in by theme](../assets/plugin-manager/light/installed.png#only-light)
![The plug-in manager at Installed: a box with Update all, the plug-ins that need your attention, then each plug-in by theme](../assets/plugin-manager/dark/installed.png#only-dark)

If you come from UnBBayes 4, a plug-in that you unzipped inside the old UnBBayes folder isn't seen by UnBBayes 5:
install it again here. [Plug-ins: how UnBBayes finds them](../developer/plugins.md#how-unbbayes-finds-them) has the
folders.

### By hand

Do this without the internet, for a plug-in that isn't in the window, or with UnBBayes 4.

1. Download the plug-in's ZIP from its release page on GitHub. The release notes list which plug-ins need another one
   too.
2. Unzip it into a plug-ins folder, so that you get `plugins/<plug-in>/plugin.xml`:
    - **UnBBayes 5:** `.unbbayes/5/plugins` in your home folder. **Open my plug-ins folder**, at the bottom of the
      window above, opens it.
    - **UnBBayes 4:** the `plugins/` folder of your UnBBayes folder.
3. Start UnBBayes again. If the plug-in needs one that isn't there, a notice at the start names both.

## Command-line options

These options are read by `unbbayes.Main`:

| Option | Effect |
|---|---|
| *(none)* | open the editor |
| `-gui` | open the editor even when text-mode options are given (for example with `-n` to open a file) |
| `-d` | debug mode: print diagnostic messages to the console (see [Running UnBBayes in debug mode](../wiki/running-unbbayes-in-debug-mode.md)) |
| `-h` | print the text-mode help and exit |
| `-n FILE` | network file (`.net`, `.dne` or XMLBIF `.xml`). Without `-gui`: run in text mode. With `-gui`: open the file in the editor |
| `-i FILE` | text mode: evidence file, one `NODE: STATE` per line (`#` starts a comment) |
| `-o FILE` | text mode: write the results to a file instead of the console |
| `-q NODE` | text mode: print only this node; repeat for more nodes |
| `-s INDEX` | text mode: print only the state with this index (1 is the first state) |
| `-p` | text mode: start the output with a preamble |
| `-json` | text mode: also write the junction tree (cliques and separators) as JSON |
| `-a CLASS` | text mode: inference algorithm class (default: junction tree) |

Open a network directly in the editor:

```sh
java -jar unbbayes.jar -gui -n examples/bn/net/asia.net
```

Compute probabilities without the editor (*text mode*): it loads the network, compiles it, enters the
evidence and prints the probability of each state of each node, in the file's state order:

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net
```

```text
X=0.11029005,0.88971
B=0.45000002,0.55
D=0.43597063,0.5640294
A=0.009999999,0.98999995
S=0.5,0.5
L=0.055000007,0.945
T=0.010399999,0.9896
E=0.06482801,0.935172
```

An example with evidence is at the end of [Your first Bayesian network](first-network.md#check-it-from-the-command-line).

## Troubleshooting

- **Nothing happens when I double-click the jar or `.bat`.** Run it from a terminal to see the error.
  If `java` is not found, install Java (step 1).
- **`UnsupportedClassVersionError: unbbayes/Main has been compiled by a more recent version of the Java Runtime`.** Your
  Java is older than 21: install Java 21 (step 1). If you did, `java -version` shows which one is used.
- **Messages on the console at start-up**, such as `log4j:WARN No appenders could be found`,
  `java.io.FileNotFoundException: config.cfg` or `Error reading base plugin name from application.properties`.
  They do not stop UnBBayes and can be ignored.
- **`clique of N cells exceeds the 2^31 table limit` when I compile a network.** Compiling builds one probability
  table per clique of the junction tree, and a table cannot hold more than 2^31 - 1 cells (about 2.1 billion).
  `N` is the size this network would need, the product of the numbers of states of the nodes in its largest clique.
  The network is too large for exact inference, so no memory setting will help: remove or merge nodes, reduce
  the number of states of the nodes with most states, remove arcs, or evaluate with sampling instead of exact inference. Before UnBBayes 4.50.0 this showed up as
  `java.lang.NegativeArraySizeException`.
- More notes from the old wiki: [OpenJDK and the Java Plugin Framework](../wiki/compatibility-issue-of-openjdk-and-jpf.md).
