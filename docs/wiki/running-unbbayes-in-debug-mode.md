<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Running UnBBayes in debug mode](https://sourceforge.net/p/unbbayes/wiki/Running%20UnBBayes%20in%20debug%20mode/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-05-24  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

# Running UnBBayes in debug mode

Sometimes, it is useful to start UnBBayes in the console (command line), preferably in **debug mode**, so that error messages can be printed to the console and analyzed later for debugging.

The following procedure can be used to start UnBBayes in debug mode and to redirect all the console outputs to a text file (so that it can be opened later).
In the commands below, replace `<version>` with the version in the name of your jar file, for example `4.22.18` for the latest release, or the version in `pom.xml` (ending in `-SNAPSHOT`) for a build of `main` (see [Install and run](../get-started/install.md)).

1. Open your console/shell.
2. Go to your UnBBayes' installation folder (the unzipped folder, which has the jar, `lib/` and `plugins/`).
3. Start UnBBayes with the following command:

    ```sh
    java -jar unbbayes-<version>.jar -d > log.txt 2>&1
    ```

    `-d` enables debug mode, and `> log.txt 2>&1` writes everything printed on the console to `log.txt`.
    The same command works in the Windows command prompt.

4. Perform any operation in UnBBayes until you find some error.
5. Close UnBBayes and check the content of `log.txt`. To ask for help, open an
   [issue on GitHub](https://github.com/UnBBayes/unbbayes/issues) and attach the file.

The launchers in the installation folder (`unbbayes.sh`, `unbbayes.bat`) run the same `java -jar` command with
more memory and an XML setting: `-Xms128M -Xmx1024M -Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer`
(see `src/assembly/unbbayes.sh`). To debug with the same settings, add `-d` to that command, for example:

```sh
java -Xms128M -Xmx1024M -Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer -jar unbbayes-<version>.jar -d > log.txt 2>&1
```

## Log4j

`-d` turns on UnBBayes' own debug messages (`unbbayes.util.Debug`; from Java, call `Debug.setDebug(true)`).
Some classes also log through [Log4j 1.2](https://logging.apache.org/log4j/1.x/). UnBBayes does not ship a Log4j
configuration, which is why it prints `log4j:WARN No appenders could be found` at start-up. To see those
messages, give Log4j a configuration file:

```sh
java -Dlog4j.configuration=file:/path/to/log4j.properties -jar unbbayes-<version>.jar -d > log.txt 2>&1
```

A `log4j.properties` file with `log4j.rootLogger = OFF` turns Log4j off. These two kinds of logs are also
described in `README.txt` at the root of the repository ("LOGS AND CONSOLE OUTPUTS").
