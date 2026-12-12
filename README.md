# UnBBayes

[![License: LGPL v3](https://img.shields.io/badge/License-LGPL_v3-blue.svg)](LICENSE.txt)

UnBBayes is a plug-in based open source framework, written in Java, for
modelling, learning and reasoning with probabilistic networks. It has a GUI
and an API for inference, sampling, machine learning and evaluation. It
supports Bayesian networks, influence diagrams, multiple-sectioned and
object-oriented Bayesian networks, hybrid Bayesian networks, Multi-Entity
Bayesian Networks (MEBN) and PR-OWL, probabilistic relational models, and
structure and parameter learning of Bayesian networks (see [`paper.md`](paper.md)).

UnBBayes is developed at the University of Brasília (UnB) and George Mason
University (GMU), and has been in development since 2001.

- Source, issues and releases: <https://github.com/UnBBayes/unbbayes> (official home since December 2026)
- Former project page (read-only archive, mailing lists): <https://sourceforge.net/projects/unbbayes/>
- Paper / citation: [`paper.md`](paper.md)
- Release notes: [`RELEASE.txt`](RELEASE.txt)
- Older notes (Maven/Eclipse set-up, release steps, logging): [`README.txt`](README.txt)

## Where development happens

**This GitHub repository is the official home of UnBBayes.** The
maintainers agreed in December 2026 to move development here from
SourceForge. The whole Subversion history (trunk, branches and tags) has been
imported (issues #140 and #184), and new work happens through GitHub issues
and pull requests. See [`CONTRIBUTING.md`](CONTRIBUTING.md).

The SourceForge project and its Subversion repository stay online for now as
a read-only archive; please do not commit there. Open SourceForge tickets are
being moved to GitHub issues (#187).

## Download a release

Released versions are published as zips on [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases); older downloads are also on the SourceForge project page.
The zip contains the UnBBayes jar, `lib/` (dependencies), `plugins/`,
`examples/`, `LICENSE.txt`, `RELEASE.txt` and the launchers `unbbayes.sh`
and `unbbayes.bat`.

## Build

Requirements: a JDK and Maven. The code is compiled for Java 8
(`<source>`/`<target>` 1.8 in `pom.xml`); it builds and its tests pass with
JDK 21 and Maven 3.9. Dependencies that are not on Maven Central are in
`lib/repository`, which `pom.xml` declares as a local repository, so no
extra step is needed.

```sh
mvn -DskipTests package                   # target/unbbayes-<version>.jar
mvn -DskipTests package assembly:single   # target/unbbayes-<version>-dist.zip
```

The jar's manifest sets `unbbayes.Main` as the main class and expects the
dependencies in a `lib/` folder next to it, so `target/unbbayes-<version>.jar`
does not start on its own. Use the dist zip (layout from
[`src/assembly/dist.xml`](src/assembly/dist.xml)).

## Run

Unzip the dist zip (or a release) and, in the unzipped folder, run
`./unbbayes.sh` (Linux/macOS) or `unbbayes.bat` (Windows), or:

```sh
java -jar unbbayes-<version>.jar
```

The launchers add `-Xms128M -Xmx1024M` and
`-Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer`,
and name the jar of the version they were built with; run them from the
unzipped folder.

Command-line options (see `unbbayes.Main` and `unbbayes.example.TextModeRunner`):

- `-d` turns on debug output (`unbbayes.util.Debug`).
- `-h` prints the text-mode options. `-n FILE` together with options such as
  `-i`, `-o`, `-q` runs inference in text mode without the GUI.
- `-gui -n FILE` opens the network `FILE` (`.net`, `.xml` XMLBIF, `.dne`) in the GUI.

The look and feel (Metal, Motif or the system one) is chosen in
**View > Look and Feel** for the running session. Settings such as recently
opened files are kept in `config.cfg`, read from and written to the current
working directory.

> **In progress.** Open pull requests change some of the above: FlatLaf light,
> dark and system themes (with a `-Dunbbayes.theme` option), a per-user
> `config.cfg`, and fixes to the launchers. They are not on `main` yet; see
> the review guide in issue [#97](https://github.com/UnBBayes/unbbayes/issues/97).

## License

[![License: LGPL v3](https://img.shields.io/badge/License-LGPL_v3-blue.svg)](LICENSE.txt)

UnBBayes is free software under the [GNU LGPL v3](LICENSE.txt): you can use it as a library in proprietary applications. If you distribute a modified UnBBayes, you must share those changes under the same licence.

The full text is the GNU Lesser General Public License, version 3, in [`LICENSE.txt`](LICENSE.txt).
