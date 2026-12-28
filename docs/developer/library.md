# Using UnBBayes as a library

The UnBBayes core is a Java library as well as an editor: your program can load a network, compile it,
enter evidence, read the probabilities and save it, with no window. This page shows how from Java, and
where to go for Python and AI chats.

For the MEBN and PR-OWL plug-ins, and for the longer list of example classes, see the wiki page
[Using UnBBayes as API](../wiki/using-unbbayes-as-api.md).

## Get the jars

**With Maven or Gradle**, depend on the core, which is on Maven Central from 4.49.0:

```xml
<dependency>
  <groupId>org.unbbayes</groupId>
  <artifactId>unbbayes</artifactId>
  <version>4.49.0</version>
</dependency>
```

**Without a build tool**, use the jar and the `lib/` folder of the release zip
([`unbbayes-4.49.0.zip`](https://github.com/UnBBayes/unbbayes/releases/tag/v4.49.0)), or of a zip you build from the
source code (see [Install and run](../get-started/install.md#option-b-build-from-the-source-code)). Put the jar **and
every jar in `lib/`** on the classpath:

```sh
javac -cp "unbbayes-4.49.0.jar:lib/*" AsiaExample.java
java  -cp ".:unbbayes-4.49.0.jar:lib/*" AsiaExample
```

On Windows, separate the entries with `;` instead of `:`.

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

### Query a MEBN (UBF) without a window

*From the MEBN plug-in 1.22.0.* A MEBN model in a UBF file
(PR-OWL 1), with its PowerLoom facts, is queried in two calls from the `unbbayes.prs.mebn` module:

```java
HeadlessMebn.Model model = HeadlessMebn.load(new File("VehicleIdentification.ubf"), new File("VehicleIdentification.plm"));
HeadlessMebn.Result result = HeadlessMebn.query(model,
        Arrays.asList(new HeadlessMebn.Finding("ImageTypeReport", new String[] {"Rpt1"}, "Wheeled")),
        Arrays.asList(new HeadlessMebn.Question("ObjectType", "Obj1")));
System.out.println(result.toJson());
// {"precision":"float32","algorithm":"...","pruningRan":true,"ssbn":{"nodes":8,"largestClique":4,"largestCliqueCells":225,"totalCells":283},
//  "provenance":{"engineVersion":"..","buildId":"..","modelSha256":"..","knowledgeBaseSha256":"..","findingsSha256":".."},
//  "answers":[{"node":"ObjectType","arguments":["Obj1"],"ssbnNode":"ObjectType__Obj1",
//              "states":["NonVehicle","Tracked","Wheeled"],"marginals":[0.012691419,0.9174347,0.06987383]}]}
```

Each call builds its own SSBN with the Laskey algorithm the GUI uses, so the posteriors are the GUI's. They are
`float32` (the junction tree's precision, said in the result), not a promise of any tolerance. The facts and findings of the PowerLoom file are used as the GUI uses them, and the findings you pass
count for that call only, and a finding that contradicts a fact of the file is an error. `Options` switches pruning off,
caps the cells of the largest clique and sets a time limit; every failure has an
`ErrorCode` (unknown node, entity or state, a cap or a time limit hit, an SSBN that could not be built, findings of
probability zero). Findings that the model rules out, alone or together, leave a question with no posterior: the call
fails with `IMPOSSIBLE_EVIDENCE`, naming the question and the SSBN's findings, where MEBN 1.22.0 answered with all zeros
(#2731). The zero is checked in double precision, so evidence that is only very improbable is not reported as impossible:
every question with findings is checked that way, and when the junction tree's floats are more than 1e-5 away, or 0 for a
state that is possible, the answer is the double-precision one (#2792, #2926, #3190; the
answer's own `precision`, `getPrecision()` and in the JSON, is then `float64`, otherwise `float32`). If
the check cannot run (a clique too large for one array, out of memory) the call fails with `EVIDENCE_UNDERFLOW`. The check is
needed because many findings that contradict each other can push a state out of the range of floats for good, and what is left
still adds up to 1: MEBN 1.23.0 returned such answers. The check works in logarithms, so no state is lost in it. The MEBN
window says when findings have probability zero (#3185), but it does not check this case yet (#2923). A marginal
that sums to zero is never returned. In a question without findings a state can still read 0 when its probability is
only below the range of floats (about 1e-45); `Options.doublePosterior(true)` gives those values in double precision.
SSBNs grow fast: the StarTrek example's situation 1 gives 33 nodes and a largest clique of 140,625 cells for most
questions, so on models of that size or larger set `maxCells` as the guard, since a time limit cannot stop the engine's
thread. With the cap, a node whose own table passes it is refused before the tables are filled; the largest clique is
checked after the build. Without a cap the engine's own budgets still apply (#2592): a node's table may have at most
the heap over 2,048 bytes a cell (`Runtime.maxMemory() / 2048`, and at least 1,048,576 cells) and the estimated junction tree at most 100,000,000, both checked before any table is built, and
`maxCells` replaces the first. Over a budget the call fails with `CELL_CAP_EXCEEDED`, naming the node or clique. From MEBN 1.24.0
a node over the table budget can get a chain of small tables instead, with the same answer, if all the conditions of its script
are over the same variables (#2593), and from 1.26.0 also if they are over different ones (#3227); otherwise the message also says why it has none. The network then has helper nodes, which
are not nodes of the model: `Result.getSsbnNodes()` doesn't count them, `getHelperNodes()` and `helperNodes` in the JSON (only
if there are any) do, `NodeTable.isHelper()` marks their tables, and `SSBN.getHelperNodes()` gives them to code that reads the
network. `SSBNNode.getParents()` still gives the parents of the model. The property `unbbayes.mebn.countingChains=off` turns
the chains off for the whole program, and `LaskeySSBNGenerator.setCountingChains` for one generator. The
system properties `unbbayes.mebn.maxTableCells` and `unbbayes.mebn.maxJunctionTreeCells` change them for the whole
program (0 turns a check off); `SSBNTableBudget` gives the measurements behind the defaults. Give the JVM the heap the
largest SSBN you expect needs.
`new Options().doublePosterior(true)` adds, per answer, the posterior summed out again in double precision on the SSBN's
own junction tree, labelled in the result as a record beside the float32 answer, never a replacement. A learned MTheory
has no entities of its own: `query(model, entities, findings, questions, options)` adds them for the call. A name the
model already has under another type is a `BAD_ARGUMENTS` error that names both types.
Where entities may come from: a finding's entities must be instances of the model (the UBF file) or the call's own
entities; a question's entities may also come from the PowerLoom file (`.plm`). An entity known only to the `.plm` is an
`UNKNOWN_ENTITY` error in a finding.
From MEBN 1.24.0 the result names the lines of the PowerLoom file that weren't used as they stand, each with its number and the
reason: `Result.getKnowledgeBaseProblems()`, and `knowledgeBaseProblems` in the JSON (only if there are any). Examples are a value that isn't
one of the node's states, an entity of the wrong type, or two values for the same entities, of which neither is used. Look at this
list before you trust an answer. A file that stops making sense, for example because a bracket is missing, is a `BAD_INPUT` error
that names the line. A file with another value than a finding on the model itself (`Model.getMebn()`) is a `BAD_INPUT` error too (#3388).
Entity names stay as in the file. Calls are safe to repeat in one JVM (hundreds of queries give identical
numbers) but run one at a time: PowerLoom is one engine per process. In 1.22.0, a query whose SSBN cannot be built can make later
calls in the same program fail; MEBN 1.23.0 fixes this (#1771). The tests
([`HeadlessMebnTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/ssbn/HeadlessMebnTest.java))
check the posteriors of the shipped VehicleIdentification and StarTrek examples to 1e-6; the VehicleIdentification
values are derived without UnBBayes, by an enumeration that
[`VehicleIdentificationByHandTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/ssbn/VehicleIdentificationByHandTest.java)
re-runs. The same call from a shell prints the JSON
(`java -cp <core and MEBN jars> unbbayes.prs.mebn.ssbn.HeadlessMebnCli --model m.ubf [--kb facts.plm] --input call.json
[--no-prune] [--max-cells N] [--timeout-ms N] [--double] [--to-lpd2 new.ubf]`, the input file has `entities`, `findings` and `queries`; see
the class comment; `--to-lpd2`, from MEBN 1.25.0, [translates the model's scripts](../user-guide/lpd2.md#translate-your-scripts)). Two fresh JVMs give byte-identical output on the two examples (a test checks it). PR-OWL 2 files are not
covered yet (step 2 of [#358](https://github.com/UnBBayes/unbbayes/issues/358)).

From MEBN 1.24.0 `Result.getWarnings()`, and `warnings` in the JSON (only if there are any), say what may make an answer wrong
although it was computed. One such warning names a table that uses a variable its MFrag doesn't have (#3472): the table
compiles, but evidence it should read counts for nothing. Code that generates the network itself finds the same warnings in
`SSBN.getWarningList()`.

From MEBN 1.26.0 a node can stand for a number, and then its answer has more. `Answer.getStates()` and `getMarginals()` are its steps with their
probabilities, `getAverage()` is the average, and `getNineOfTen()` gives the two ends between which 9 of 10 values are. In a network with a number, `getLabel()`
of every answer says `exact` or `approximate`, and `getLabelReason()` names the first formula that made it approximate. The JSON has the same fields: `average`,
`nineOfTen`, `label` and `labelReason`. They are missing in a model without numbers. The finding of a number is its text, such as `28.4`. A table that uses the
values of too many numbers is a `CELL_CAP_EXCEEDED` error that says what helps; the core's limit, `unbbayes.numeric.maxTableCells`, applies there.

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
| probability of the evidence | `net.PET()` (in an influence diagram, the average over the options of the open decisions) |
| expected utilities | on an influence diagram, `decisionNode.getMarginalAt(i)` is the expected utility of option `i` (see [Make a decision with the API](../tutorials/influence-diagrams-api.md)) |
| evaluate evidence nodes | `unbbayes.evaluation.ExactEvaluation` (see [Evaluating a network](../user-guide/evaluation.md#from-java)) |
| build a network in code | [`SimpleTextMode`](../../src/main/java/unbbayes/example/SimpleTextMode.java) adds a node, an arc and a table to Asia |

No display is needed: the example runs on a server without one (the test runs that way in CI).

Evidence stays on the network until you call `reset()`: to ask several independent questions, reset
between them. Do not run two inferences at the same time, even on different networks: the core keeps
some state in static fields.

## From Python, and from AI chats

- **Python:** the `unbbayes` package is a thin client of the UnBBayes web server on your computer; every number comes
  from the engine. See [Use UnBBayes from Python](../tutorials/python.md).
- **AI chats and agents (MCP):** the MCP server lets Claude, ChatGPT and other MCP clients build and query networks
  with exact inference. See [the MCP server](mcp-server.md) and its [user guide](../user-guide/mcp.md).
