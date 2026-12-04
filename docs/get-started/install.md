# Install and run

UnBBayes is a Java desktop application. You need a Java runtime, then either the release zip or a build
from the source code. The same steps work on Windows, macOS and Linux.

*Em português: [Instalar e executar](../pt/instalar.md).*

## 1. Install Java

UnBBayes needs **Java 8 or later** (the code is compiled for Java 1.8, see `pom.xml`). Any current
Java runtime works, for example [Eclipse Temurin](https://adoptium.net/) 21. Check what you have:

```sh
java -version
```

If the command is not found, install a JDK or JRE and open a new terminal.

## 2. Get UnBBayes

### Option A: the release zip

The latest release is **4.22.18** (March 2020). It is published on GitHub Releases:

1. Download [`unbbayes-4.22.18-dist.zip`](https://github.com/UnBBayes/unbbayes/releases/download/core-4.22.18/unbbayes-4.22.18-dist.zip)
   from the [core-4.22.18 release](https://github.com/UnBBayes/unbbayes/releases/tag/core-4.22.18).
   [Downloads](downloads.md) lists all releases, the plug-ins, the unofficial 4.22.19 snapshots
   and how to check a download. The same files are on the
   [SourceForge mirror](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.22.X/).
2. Unzip it anywhere. You get a folder `unbbayes-4.22.18/` with:

    | File or folder | What it is |
    |---|---|
    | `unbbayes-4.22.18.jar` | the program |
    | `lib/` | the libraries it needs (keep them next to the jar) |
    | `plugins/` | the core plug-ins: file formats `.net`, `.dne`, XMLBIF |
    | `examples/bn/` | example networks, in `net/`, `dne/` and `xml-bif/` |
    | `unbbayes.bat`, `unbbayes.sh` | launchers for Windows and Linux/macOS |
    | `LICENSE.txt`, `RELEASE.txt` | licence and release notes |

The release is older than `main`: it does not have the fixes and the new editor look being merged on
GitHub. To run the current code, build it (option B).

### Option B: build from the source code

You need [Git](https://git-scm.com/), a JDK 8 or later and [Maven](https://maven.apache.org/) 3.

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -DskipTests package assembly:single
```

This writes `target/unbbayes-<version>-dist.zip` (for example `unbbayes-4.22.19-SNAPSHOT-dist.zip`), with
the same layout as the release zip. Unzip it and continue below.

!!! note
    The jar in `target/` alone does not start: it looks for its libraries in a `lib/` folder next to it,
    which only the zip has.

## 3. Start UnBBayes

In the unzipped folder, run the launcher:

=== "Windows"

    Double-click `unbbayes.bat`, or in a command prompt:

    ```bat
    cd unbbayes-4.22.18
    unbbayes.bat
    ```

=== "Linux and macOS"

    ```sh
    cd unbbayes-4.22.18
    sh unbbayes.sh
    ```

    (`unbbayes.sh` is not marked executable in the zip, hence `sh`.)

=== "Any system"

    ```sh
    cd unbbayes-4.22.18
    java -jar unbbayes-4.22.18.jar
    ```

The launchers run `java -jar` with more memory (`-Xms128M -Xmx1024M`) and an XML setting used when
saving XMLBIF files. Run them from the unzipped folder: they refer to the jar by its file name only.
Large networks may need more memory: raise `-Xmx`, for example `java -Xmx4g -jar unbbayes-4.22.18.jar`.

The main window opens with the **File**, **View**, **Window**, **Plugins** and **Help** menus.
Continue with [Your first Bayesian network](first-network.md).

> *Screenshot pending (new look): the editor's look is being renewed in open pull requests. A picture of
> the main window will be added once they are merged.*

### Language

Menus and messages are in English or Portuguese, following the language of your system. To choose one,
pass it to Java before `-jar`:

```sh
java -Duser.language=pt -jar unbbayes-4.22.18.jar   # português
java -Duser.language=en -jar unbbayes-4.22.18.jar   # English
```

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
java -jar unbbayes-4.22.18.jar -gui -n examples/bn/net/asia.net
```

Compute probabilities without the editor (*text mode*): it loads the network, compiles it, enters the
evidence and prints the probability of each state of each node, in the file's state order:

```sh
java -jar unbbayes-4.22.18.jar -n examples/bn/net/asia.net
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
- **Messages on the console at start-up**, such as `log4j:WARN No appenders could be found`,
  `java.io.FileNotFoundException: config.cfg` or `Error reading base plugin name from application.properties`.
  They do not stop UnBBayes and can be ignored.
- More notes from the old wiki: [OpenJDK and the Java Plugin Framework](../wiki/compatibility-issue-of-openjdk-and-jpf.md).
