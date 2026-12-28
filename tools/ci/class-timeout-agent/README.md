# Class-timeout agent (CI 10x step 4, UnBBayes#2611)

A Java agent that gives every test class a time budget. A class that runs past it fails within
minutes, names itself in the build log, and leaves a thread dump, instead of holding a CI job until
the job's own timeout (as #2600's RoundTripTest hang did).

## How it is loaded

Through `JAVA_TOOL_OPTIONS`, so it reaches the Surefire fork of every module with no pom edit:

```bash
tools/ci/class-timeout-agent/build.sh   # javac and jar alone, about a second; CI uses this (the pom.xml is for the agent's own tests)
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-javaagent:$PWD/tools/ci/class-timeout-agent/target/class-timeout-agent.jar=budgets=$PWD/tools/ci/class-timeouts.properties"
```

`JAVA_TOOL_OPTIONS` also reaches Maven itself, the web and end-to-end JVMs and any `java` a test
starts. The agent checks the JVM's main command first and does nothing, silently, unless it is a
Surefire (or Failsafe) fork (`ForkedBooter`, or the `surefirebooter*.jar` Surefire launches it with).
Every JVM in a step that sets the variable (Maven, compiler daemons, any `java` a test starts)
prints the JVM's own `Picked up JAVA_TOOL_OPTIONS: ...` line on standard error, agent or not. It is
harmless, but anything that parses a JVM's standard error must expect it: the tests that do
already strip it or remove the variable (LauncherLoggingTest, HeadlessMebnCliTest, the MCP ITs).

On Rommel's Mac it goes after the window-placement agent:

```bash
export JAVA_TOOL_OPTIONS="-javaagent:/path/to/window-placement.jar -Dapple.awt.UIElement=true -javaagent:$PWD/tools/ci/class-timeout-agent/target/class-timeout-agent.jar=budgets=$PWD/tools/ci/class-timeouts.properties"
```

## What it does

Once a second it samples the fork's main thread and names the running test class: reading the
stack from the outside in, the first frame below JUnit's runner frames whose class is a test class
(JUnit 3, 4 or 5) is the class the runner invoked. When that class passes its budget:

1. it prints `[class-timeout] <Class> exceeded its budget of ...` and a full thread dump to standard
   error (shown in the build log), and writes both to
   `target/surefire-reports/class-timeouts/<Class>-<time>.txt`, which CI keeps in the test-report
   artifact of a failed job;
2. it interrupts the test thread and waits the grace period (30 s);
3. if the class is still running, it prints `... did not stop within 30s of the interrupt; halting
   the fork (exit 86)` and halts the fork. Surefire fails the build with "The forked VM terminated
   without properly saying goodbye" and lists the class under "Crashed tests";
4. if the test returned on the interrupt (usually failing with `InterruptedException`), the run goes
   on, and the fork still exits with 86 at the end, so the build fails.

When the thread runs tests but no test class can be named, it fires as `[class-timeout] <unknown>`
after the unknown budget (1800 s).

Limits:

- Only the fork's main thread is watched, the thread that runs the tests in a plain Surefire fork.
  Tests run in other threads (Surefire `parallel`, JUnit 5 parallel execution) are not timed. No
  module turns those on today.
- A stack frame names the class that declares the method, so a test method inherited from a base
  test class is timed under the base class's name.

## Budgets

`tools/ci/class-timeouts.properties` holds `class.<FQCN>=<seconds>`, generated from Org · tools'
baseline of the last main runs by `tools/ci/class_timeouts.py`
(`seconds = max(floor, ceil(k * p90))`, with k = 3 and a 300 s floor in the file). A class missing
from it (a new class, or one with fewer than 3 runs) gets the agent's own floor of
180 s and a one-time
`[class-timeout] warning: no budget for ...` line. It was 900 s until a hanging class held a merge-queue Build for
15 minutes (#3627). In 10 merge-queue and 3 nightly Builds on 2026-12-24 the longest of these classes took 59 s. A module may also ship
`src/test/resources/test-timeouts.properties` with the same keys; its entries win.

To refresh the budgets after a new baseline:

```bash
python3 tools/ci/ci_baseline.py collect --runs 20 --cache /tmp/bl
python3 tools/ci/ci_baseline.py report --runs 20 --cache /tmp/bl --csv /tmp/class-times.csv
python3 tools/ci/class_timeouts.py /tmp/class-times.csv --floor 300 --source "last 20 main runs, <date>"
```

## Settings

As agent arguments (`=key=value,key=value`) or system properties `unbbayes.test.timeout.<key>`
(which win):

| Key | Default | Meaning |
|---|---|---|
| `budgets` | none | path of the budgets file |
| `floor` | 180 | seconds for a class with no budget |
| `unknown` | 1800 | seconds of tests with no class named before `<unknown>` fires |
| `grace` | 30 | seconds between the interrupt and the halt (not scaled) |
| `period` | 1000 | milliseconds between samples |
| `scale` | 1.0 | factor on every budget, the floor and `unknown` alike, for slow runners (`unbbayes.test.timeout.scale`); with 2, a class with no budget gets 360 s and `<unknown>` 3600 s |
| `dir` | `target/surefire-reports/class-timeouts` | folder for thread dumps, relative to the module |
| `disabled` | false | `true` turns the agent off (`unbbayes.test.timeout.disabled`) |

A bad value prints `[class-timeout] warning: agent not started: ...` and leaves the tests running
without the agent; it never breaks the build by itself.

## Tests

`mvn -o -q -f tools/ci/class-timeout-agent/pom.xml package` runs the unit tests: settings, the fork
check, budget lookup, class detection on real JUnit stacks, and the watchdog on a test that stops on
the interrupt, one that ignores it (halted with 86), and a quick one (left alone).
`python3 -m unittest tools/ci/test_class_timeouts.py` tests the generator.
