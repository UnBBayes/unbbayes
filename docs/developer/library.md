# Using UnBBayes as a library

The UnBBayes core is a Java library as well as an editor: your program can load a network, compile it,
enter evidence, read the probabilities and save it, with no window. This page shows how from Java, from
Python, and what is being prototyped for LLM tools (MCP).

For the MEBN and PR-OWL plug-ins, and for the longer list of example classes, see the wiki page
[Using UnBBayes as API](../wiki/using-unbbayes-as-api.md).

## Get the jars

Use the jar and the `lib/` folder of the release zip, or of a zip you build from the source code (see
[Install and run](../get-started/install.md#option-b-build-from-the-source-code)). Put the jar **and every
jar in `lib/`** on the classpath. With the release:

```sh
javac -cp "unbbayes-4.22.18.jar:lib/*" AsiaExample.java
java  -cp ".:unbbayes-4.22.18.jar:lib/*" AsiaExample
```

On Windows, separate the entries with `;` instead of `:`.

With Maven, `mvn -DskipTests install` in a clone puts the core in your local repository, as
`br.unb.cic:unbbayes:4.22.19-SNAPSHOT` (the version of `pom.xml` on `main`). The core is not published
on Maven Central, and neither is one of its dependencies, the Java Plugin Framework
(`net.sf.jpf:jpf:1.5-SNAPSHOT`): it is in the clone's `lib/repository` folder, which the core's
`pom.xml` declares as a `file://` repository. Building the core copies it into your local Maven
repository too, so a project on the same machine that depends on `br.unb.cic:unbbayes` builds.

## Java: load, compile, query, save

This example opens Asia, compiles it, reads P(T = yes), enters a positive X-ray, reads the new
probability, removes the evidence and saves the network. It runs in the UnBBayes folder, where
`examples/` is:

```java
--8<-- "src/test/java/unbbayes/docs/JavaApiPageTest.java:example"
```

The code above is included in this page, when the site is built, from the test
[`JavaApiPageTest`](../../src/test/java/unbbayes/docs/JavaApiPageTest.java), which runs it with
`mvn test` and checks the numbers in its comments. To run it on its own, put it in a `main` method that
`throws Exception`, with `java.io.File` and the four classes `unbbayes.io.NetIO`,
`unbbayes.prs.bn.JunctionTreeAlgorithm`, `unbbayes.prs.bn.ProbabilisticNetwork` and
`unbbayes.prs.bn.ProbabilisticNode` imported, and set `outputFolder` to a folder of yours.

### More about the API

| To... | Use |
|---|---|
| open other formats | `new DneIO().load(file)` (`.dne`), `new XMLBIFIO().load(file)` (`.xml`), `new GZIPNetIO()` (`.net.gz`), all in `unbbayes.io`; see [File formats](../reference/file-formats.md) |
| list the nodes | `net.getNodes()`; `node.getName()`, `getDescription()`, `getStatesSize()`, `getStateAt(i)`, `getParents()` |
| hard evidence | `node.addFinding(stateIndex)` |
| negative evidence (a state is impossible) | `node.addFinding(stateIndex, true)` |
| likelihood evidence | `node.addLikeliHood(new float[] {1f, 0.8f})`, one value per state ([`SimpleTextMode`](../../src/main/java/unbbayes/example/SimpleTextMode.java) has an example) |
| propagate | `algorithm.propagate()` after entering evidence |
| remove all evidence | `algorithm.reset()` |
| probability of the evidence | `net.PET()` (not meaningful for influence diagrams, [#193](https://github.com/UnBBayes/unbbayes/issues/193)) |
| expected utilities | on an influence diagram, `decisionNode.getMarginalAt(i)` is the expected utility of option `i` (see [Influence diagrams](../user-guide/influence-diagrams.md)) |
| evaluate evidence nodes | `unbbayes.evaluation.ExactEvaluation` (see [Evaluating a network](../user-guide/evaluation.md#from-java)) |
| build a network in code | [`SimpleTextMode`](../../src/main/java/unbbayes/example/SimpleTextMode.java) adds a node, an arc and a table to Asia |

No display is needed: the example runs on a server without one (the test runs that way in CI).

Evidence stays on the network until you call `reset()`: to ask several independent questions, reset
between them. Do not run two inferences at the same time, even on different networks: the core keeps
some state in static fields (see [PR #141](https://github.com/UnBBayes/unbbayes/pull/141)).

## Python

There is no Python package. Two ways work today; both were checked with the zip built from `main`.

### With JPype

[JPype](https://jpype.readthedocs.io/) starts a Java virtual machine inside Python and lets you call the
Java classes directly (`pip install JPype1`; it needs a Java runtime). In the unzipped UnBBayes folder:

```python
import jpype
import jpype.imports

jpype.startJVM(classpath=["unbbayes-4.22.18.jar", "lib/*"])

from java.io import File
from unbbayes.io import NetIO
from unbbayes.prs.bn import JunctionTreeAlgorithm

net = NetIO().load(File("examples/bn/net/asia.net"))
algorithm = JunctionTreeAlgorithm(net)
algorithm.run()

net.getNode("X").addFinding(0)      # X = yes
algorithm.propagate()

for name in ["T", "L", "B"]:
    node = net.getNode(name)
    print(name, [round(float(node.getMarginalAt(i)), 4) for i in range(node.getStatesSize())])
```

```text
T [0.0924, 0.9076]
L [0.4887, 0.5113]
B [0.5063, 0.4937]
```

### With text mode

Without JPype, run UnBBayes in [text mode](../get-started/install.md#command-line-options) and read its
output. Each call starts a Java virtual machine, so this suits a few queries, not thousands:

```python
import pathlib
import subprocess
import tempfile

def posteriors(network, evidence, jar="unbbayes-4.22.18.jar"):
    """Run UnBBayes in text mode; return {node: [P(state 1), P(state 2), ...]}."""
    with tempfile.TemporaryDirectory() as tmp:
        ev = pathlib.Path(tmp, "evidence.txt")
        ev.write_text("".join(f"{node}: {state}\n" for node, state in evidence.items()))
        out = subprocess.run(["java", "-jar", jar, "-n", network, "-i", str(ev)],
                             capture_output=True, text=True, check=True).stdout
    result = {}
    for line in out.splitlines():
        node, sep, values = line.partition("=")
        if sep:
            result[node] = [float(v) for v in values.split(",")]
    return result

p = posteriors("examples/bn/net/asia.net", {"X": "yes"})
print(p["T"])    # [0.092410885, 0.9075891]
```

State names with spaces must be given by their index in the evidence file
([#292](https://github.com/UnBBayes/unbbayes/issues/292)).

The Python examples are not run by CI. A Python package, or a REST API, is not planned yet; see
[issue #151](https://github.com/UnBBayes/unbbayes/issues/151) and
[issue #138](https://github.com/UnBBayes/unbbayes/issues/138).

## LLM tools (MCP): in review, not merged

!!! warning "Prototype in review"
    The MCP server is a prototype in [PR #141](https://github.com/UnBBayes/unbbayes/pull/141), for the
    design proposal in [issue #138](https://github.com/UnBBayes/unbbayes/issues/138). It is **not merged**,
    and the proposal is not approved: names, options and outputs may change. It is not in the release.

The [Model Context Protocol](https://modelcontextprotocol.io) lets LLM clients (desktop assistants, IDEs,
agents) call tools. The prototype is a separate Maven project, `mcp/`, that builds `unbbayes-mcp.jar`, a
read-only MCP server that a client starts as a child process and talks to over stdin and stdout:

```sh
java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root /path/to/networks
```

It has three tools:

| Tool | What it does |
|---|---|
| `open_network(path)` | loads a `.net`, `.dne` or `.xml` file from an allowed folder (`--root`) and compiles it; returns an id, counts, the file's SHA-256 and the load warnings |
| `list_nodes(id)` | each node's name, type (chance, decision, utility), states, parents and children |
| `query(id, evidence, targets)` | enters hard, negative or likelihood evidence, propagates, and returns the posteriors and P(evidence). Each call starts from no evidence. |

Every number comes from UnBBayes's junction tree algorithm; the server calls no LLM and makes no network
calls. It limits file size, network size and time, refuses paths outside the allowed folders, and marks
text taken from the file (names, descriptions) as untrusted. Build, options and the client configuration
are in the `mcp/README.md` of the pull request.

A second step, with expected utilities for influence diagrams, d-separation and probability tables, is in
[PR #191](https://github.com/UnBBayes/unbbayes/pull/191) ([issue #186](https://github.com/UnBBayes/unbbayes/issues/186)),
also not merged.
