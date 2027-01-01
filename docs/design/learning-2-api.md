# Learning 2.0: the API without windows

**Status:** Built, as a preview — **Issues:** #3130 (this note and the classes), #3131 and #3132 (what they do) — **Updated:** 2026-12-30 — **Owner:** Learning team

## Problem

A Java program that learns a network today puts several classes together: a file reader, a toolkit that takes four strings
(`{"Scoring", "K2", "MDL", ""}`), and another class for how often each arc comes back. Each method returns its result in its own form.
The page of [Learning 2.0](learning-2.md) needs one request, one run and one result, whatever the method.

## Goals and non-goals

**Goals**

- The page, a Java program and a test use the same classes. None of them needs a window.
- The same data, settings and seed give the same result.
- Learning 1.18.0 ships them as a preview, so the first page can show what is missing before 2.0 fixes them.

**Not in 1.18.0**

- Classifiers, filling in the tables of a network, updating with new data, and *Compare* (pieces 9 to 12 of the design). They get classes of their own, or new members here.
- A time limit, which `learn_network` of the MCP server has. It is added when that action moves to these classes. Until then `EngineDataLearner` stays as it is.
- Removing or marking anything old. That is #1154 and #1158.

## Worked example

```java
import java.io.File;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.*;
import unbbayes.prs.bn.ProbabilisticNetwork;

public class LearnAndReview {
    public static void main(String[] args) throws Exception {
        // 1. The data: a .txt or .csv file, with the names in the first row.
        // For other files: LearningData.from(file).missing("-99").countColumn("count").read()
        LearningData data = LearningData.read(new File("Chest_Clinic.txt"));

        // 2. What to learn. Everything that isn't set has the page's recommended value
        LearningRequest request = LearningRequest.of(data)
                .knowledge(new StructureConstraints().require("Asia", "Tuberculose").forbid("XRay", "Cance"))
                .resamples(200) // the default; 0 learns only the arcs, which is much faster
                .seed(1)
                .build();
        for (LearningProblem problem : request.check()) {
            System.out.println(problem); // for example: these lines form a circle
        }
        // learn() refuses a request with a problem that stops the run, so checking first is optional

        // 3. Learn. Another thread may call run.stopAndKeep() or run.cancel()
        LearningRun run = new LearningRun(request);
        run.setListener(progress -> System.out.println(progress));
        LearningResult result = run.learn();
        for (LearnedArc arc : result.getArcs()) {
            System.out.println(arc.getFrom() + " -> " + arc.getTo()
                    + (arc.isOpen() ? ", could point either way" : "")
                    + (arc.getStrength().isPresent() ? ", connected in " + arc.getStrength().getAsDouble() : ""));
        }

        // 4. Correct it, and make the network
        ReviewModel review = new ReviewModel(result);
        review.leaveOutBelow(0.5);
        review.direct("Fumante", "Bronquite"); // this arc points this way
        ProbabilisticNetwork network = review.createNetwork();
    }
}
```

The [tutorial](../tutorials/learning-api.md#one-request-one-run-one-result-preview) has a program like this one, with an output that every build checks.

## The classes

All are in the new package `unbbayes.learning.api`. Their Javadoc says *preview: may change until 2.0*, and they don't have `@PublicApi`.

```mermaid
classDiagram
    class LearningData {
        <<immutable>>
        +read(File)$
        +from(File)$ LearningDataReader
        +of(DataTable, fromFile)$
        names, states, rows, counts, gaps, how it was read
    }
    class LearningRequest {
        <<immutable>>
        data, variables, method, settings, knowledge
        +check() List~LearningProblem~
        +toBuilder()
    }
    class LearningRun {
        +learn() LearningResult
        +stopAndKeep()
        +cancel()
        +setListener(listener)
    }
    class LearningResult {
        <<immutable>>
        request, arcs, left out, resamples used and failed
        +createNetwork()
    }
    class ReviewModel {
        +direct(from, to)
        +add(from, to)
        +remove(from, to)
        +leaveOutBelow(share)
        +useShares(LearningResult)
        +undo()
        +redo()
        +createNetwork()
    }
    LearningRequest --> LearningData
    LearningRun --> LearningRequest
    LearningRun --> LearningResult
    LearningResult --> LearningRequest
    ReviewModel --> LearningResult
```

| Class | What it holds or does |
|---|---|
| `LearningData` | The rows as state numbers, how often each row occurs, and the gaps. `read` reports a bad line with its number |
| `LearningDataReader` | The choices for reading a file: `missing`, `countColumn`, `separator` and `firstRowHasNames`, and then `read()`. See D8 |
| `LearningMethod` | An enum: GES (the default), Tabu, hill climbing, both of these averaged, K2, PC-stable, MMHC and B. It says which settings the method uses, whether it obeys facts, and whether it can learn with gaps |
| `LearningRequest` | The choices of steps 1 to 3, made with a builder. It includes a limit on parents for one variable, which the design keeps for Java programs. When nobody sets a seed, it is 1, and the request in the result names it like any other setting |
| `LearningProblem` | A kind (an enum), whether it stops the run, and the variables it is about. The page writes its own sentence from these, in English or Portuguese. `toString()` is English, for programs |
| `LearningRun` | One run, used once. A second `learn()` throws an `IllegalStateException` |
| `LearningListener` | `progress(LearningProgress)`, and `arcsFound(LearningResult)`, which does nothing by default. See D11 |
| `LearningProgress` | Which of the four parts is running (data, arcs, how often each came back, probabilities), and how many resamples are done |
| `LearningResult` | The same form for every method. If there are no shares, it says why: not asked for, gaps in the data, stopped before the first resample, every resample failed, or not ready yet. It has the number of resamples that count, the number that failed, and the first reason |
| `LearnedArc` | From, to, whether it is open, whether it was required, and the share of resamples that connected the two, if there is one |
| `LeftOutPair` | Two variables with no arc between them that some resamples connected, with the share and the more frequent direction |
| `ReviewModel` | The arcs after the person's changes |

## The fingerprint of the rows

`LearningData.getFingerprint()` is the SHA-256, as 64 hexadecimal digits, of these UTF-8 bytes. A *text* is its length in bytes, a colon and the bytes; a missing value is `?`.

1. The number of columns and the number of rows, each followed by `;`.
2. The name of each column, as a text.
3. For each row, in the order they were read: each value as a text, then the row's count as a text.

The separator and the blanks of the file don't change it. The order of the rows and of the columns does.

## Key decisions

- **D1. The request can't change after it is built.** The run works on another thread, so a request that the page still edits could change under it. The result can also keep the request for *Learned from* and *Learn again…*. The steps write to the builder, and `toBuilder()` starts from an old request. `StructureConstraints` can change, so the request keeps a copy.
- **D2. `learn()` works on the thread that calls it, and there is no `start()`.** The caller chooses the thread. A program gets its result or an exception in the usual way, and a window calls it from a `SwingWorker`, as today. The design's first diagram had `start()`, which would need a second way to return results and errors.
- **D3. Stop and cancel are two things.** `cancel()`, or an interrupt, makes `learn()` throw today's `LearningCancelledException`. `stopAndKeep()` ends only the resampling:
    - The resample in progress is dropped, and those that are done count.
    - If it comes earlier, the arcs are still found from all the rows, and there are no shares. The search for the arcs is never cut short.
    - **The averaged methods** have no search on all the rows: their arcs come from the resamples. After 20 of 50, the network is the average of those 20, the same as a run of 20. The first resample always finishes, as with today's time limit, so there is a network to return.
    - Both can be called from any thread, also before `learn()`. After `cancel()`, `learn()` throws at once. After `stopAndKeep()`, it finds the arcs without resampling, or averages one resample. If both were called, cancel wins. After the end they do nothing.
    - The page decides that its button shows from the 20th resample on.
- **D4. Shares are on by default, with 200 resamples,** as Rommel decided for the page. Programs get the same default (the Uber TL's answer on #3414), so that the same request gives the same result in both. A program that needs only the arcs writes `resamples(0)`. The averaged methods use their own resamples, 50 by default. With gaps in the data the shares are left out and the result says so, but an averaged method is refused.
- **D5. Each resample gets the same request** as the run on all the rows: facts, order, settings and limits on parents. So a required arc is in every resample. Averaging needs more than that, so that no direction gets lost:
    - **Counting:** each resample's equivalence class is taken with the facts applied, as in D6. Today it is taken without them, so a required arc whose direction the data can't tell counts half for each direction.
    - **Averaging:** the arcs whose direction the facts fix go in first, the required ones before the others. The rest can't turn them. An arc that would close a circle with them loses its direction today, and could then be turned into a forbidden one. If the facts allow only that direction, the arc is left out instead, and is in the list of arcs left out.
    - The limit on parents holds in each resample. The averaged network can have more, as today.
- **D6. An arc is open only when the data can't tell its direction.** That comes from the network's equivalence class, with the person's facts applied: the directions that the facts fix, and then all four of Meek's rules. Today's code has the first three, and with facts the fourth can be needed (#885). With the K2 method, or with a score that doesn't rate both directions equally (K2, GH), no arc is called open, because the order or the score chose the direction.
- **D7. A setting that the method doesn't use is kept and reported,** as a problem that doesn't stop the run. The page can then switch between methods without losing choices, and a program doesn't get a setting ignored in silence. Facts are different: a method that can't obey them is refused.
- **D8. A new class for the data.** The other choices are below. Reading a file has the choices of step 1 of the page:
    - **Plain `read(File)`** takes the names from the first row, and `?` and empty cells as missing. A comma in that row means commas; otherwise blanks and tabs separate the columns.
    - **It never uses a column as the count by itself,** because a variable would disappear in silence. `getSuggestedCountColumn()` gives a last column of whole numbers named `count`, `freq` or `frequency`. The page ticks its box from that and reads again. For a program, `check()` reports it as a problem that doesn't stop the run.
    - The data keep how they were read, for *How it was read*, and the number of missing values in each column.
    - `CsvDataSet` already takes the values that mean missing. Other separators, and a file without names, are new.
- **D9. No old helper class shows in the new signatures.** Resampling uses `Dataset` and `Dag` of the `bench` package, which were made for the benchmark. The new classes use them inside only, so 2.0 can still move them.
- **D10. Both `createNetwork()` methods share one piece of code** for arcs, tables and layout. The tables come from `ParameterFitter`, on every row, also those with gaps. They also write the note of #3409, *learned from a file*:
    - One small helper writes the note, and today's window calls it too, because in 1.18.0 that window doesn't use these classes.
    - `LearningData` remembers whether it came from a file. `of(DataTable, boolean fromFile)` asks for it, because a table can't tell, and a note that is missing in silence is worse than one more argument. Its Javadoc says: when you don't know, pass `true`.
- **D11. The arcs can show before the shares are ready.** The design page asks for it. When the arcs from all the rows are found and resamples follow, the listener gets `arcsFound` with a complete result whose shares are *not ready yet*. A review can start with it.
    - When `learn()` returns, `useShares(result)` gives that review the shares and the arcs left out. The person's changes stay, and it isn't a step to undo. It takes only a result of the same run.
    - `leaveOutBelow` waits for the shares, and then never touches an arc that the person changed.
    - The averaged methods don't call `arcsFound`, because their arcs are known only at the end.
- **D12. `learn()` refuses, fails or returns; it never learns something else in silence.**
    - `build()` throws an `IllegalArgumentException` only for a value that is never right, such as a negative number of resamples. Everything about the data and the facts is a `LearningProblem`, so the page can build a request and show what is wrong.
    - `learn()` first calls `check()`. If a problem stops the run, also a method that can't obey the facts, it throws the new `LearningRefusedException`, which has the problems. The others don't stop it.
    - **Some resamples fail:** the shares are over those that worked, and the result has the number that failed. **All fail:** the arcs from all the rows are returned without shares, with the first reason. An averaged method then has nothing to return, and throws an `IllegalStateException` with the first reason, as today.
    - If the search on all the rows fails, its exception comes out of `learn()`, and no resampling starts.
- **D13. The listener is called on the thread of `learn()`,** one call at a time. A window hands it to its own thread, for example with `SwingWorker.publish`. An exception in the listener ends the run and comes out of `learn()`.

| Data class | For | Against |
|---|---|---|
| **New `LearningData`** | Keeps counts of repeated rows and gaps, reads both file types, can't change | One more class |
| Core's `DataTable` | Exists, and the MCP server uses it | Has no counts, so a file with counts must be written out row by row. A change needs a new Core. `LearningData.of(DataTable, boolean)` takes one |
| `bench.Dataset` | The resampling uses it | Takes no gaps and no counts, and belongs to the benchmark |

## Review

`ReviewModel` belongs to one thread, the window's or the program's.

- **`direct(from, to)`** is used for turning an arc and for confirming the direction it already has. Either way, the arc is no longer open.
- **`add(from, to)`** draws a new arc or brings back one that was left out. If the two are already connected, it does what `direct` does.
- **A change that isn't possible changes nothing** and returns the reason as a `LearningProblem`, for the status line: the arc would close a circle, with its nodes, or it goes against a fact. That includes removing a required arc. The person said both things, so the fact has to go first, in step 3. The message names the fact and that step. A change that worked returns an empty `Optional`.
- **A mistake of the program** is an `IllegalArgumentException`: a name that isn't there, or `direct` or `remove` for two variables with no arc.
- **`leaveOutBelow`** never removes an arc that is required, that the person added or directed, or that has no share. It is a level: a lower share brings back what a higher one left out, except an arc that would close a circle by now.
- **Removing an arc changes no other arc.** What was open stays open, because the data still can't tell. Only a chosen direction can make other arcs solid.

#3132 added three things:

1. **`checkDirections()`** says whether the directions still fit the data as well as the learned ones. If not, it has the nodes in the way, and a full set of directions that fits.
    - **In the way** are the nodes of the smallest group of choices that clash. If the choices can all stay and only an older arc is wrong, there are none.
    - **The set** keeps the other choices and turns the ones that clash, as the page's button *Point both away from Fumante* does. `useDirectionsThatFit()` takes it, as one step to undo.
    - It looks only at learned arcs. An arc that the person drew closes no circle with the set. If the search finds no such set, there is none in the answer.
2. **`getCompeting(arc)`** gives the variables that compete with an arc, and in how many rows the two columns differ. Its rule is the one of the page, with 25% and 95%. Columns whose states have other names are compared by pairs of states: *True* and *False* in TbOrca are *Present* and *Absent* in Cance.
3. **Facts that contradict each other** become a `LearningProblem` with the nodes of the circle, also when *must point to* and *comes before* are mixed.
    - `StructureConstraints.comesBefore(A, B)` forbids the arc back, as `forbid(B, A)` does, and remembers why. So *can't point to* never counts in a circle: *A must point to B*, *B must point to C* and *A can't point to C* go well together.
    - The learner may still find a longer way from B back to A, as the page says. Only the person's own lines may not make a circle.

## What changes in today's classes

They only gain members, which `PublicApiTest` checks for the marked ones:

- `StructureConstraints`: a copy, and the nodes of a circle. `check` keeps its text.
- `BootstrapArcStrength`: a second flag, which stops and keeps, and the facts, for D5. Without facts it counts and averages as today.

**Today's window:** its averaging gives the same numbers as before in 90 runs (two methods, three scores, five seeds, with and without counts). Two things changed in #3131, and each has its own line in the release notes:

- **Large counts:** the resamples are drawn from the counts, and the rows aren't written out in memory. Up to 10 million cases, a seed gives the same resamples as before; above that, other ones. More than 2,147,483,647 cases are refused with a message.
- **MDL with counts (#3511):** the score used the number of rows instead of the number of cases. Averaging was right, because it wrote the rows out; a single run wasn't.

## Risks

- **Risk:** the first page needs something else. That is why this is a preview, without `@PublicApi`.
- **Risk:** 200 resamples are slow on large data, and a program has no button. The Javadoc of `learn()` and the tutorial say how to turn them off.

## Plan

| Pull request | Builds | Done when |
|---|---|---|
| 1 (#3130) | Data with the reading choices, method, request with its checks, result, and a run without resamples | Every method gives the same arcs as today's classes on the example data. A request with a problem that stops the run is refused |
| 2 (#3130) | `ReviewModel` with its changes, undo and redo, and `createNetwork()` | The network of an unchanged review has the same arcs and tables as today's |
| 3 (#3131) | Shares, arcs left out, `arcsFound`, stop and keep, facts in each resample and in the average, and the tutorial step in English and Portuguese | A required arc is in every resample. With an averaged method, one required and one forbidden direction hold where the data can't tell them, and also where three facts could make a circle. After a stop at 120, the result equals a run of 120. When every resample fails, the arcs are still there |
| 4 (#3132) | The three additions under *Review* | Tests with a known circle, a known clash of directions and a known pair of columns |
