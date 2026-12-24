# Learning 2.0: the API without windows

**Status:** In review — **Issues:** #3130 (this note and the classes), #3131 and #3132 (what they do) — **Updated:** 2026-12-24 — **Owner:** Learning team

## Problem

A Java program that learns a network today puts several classes together: a file reader, a toolkit that takes four strings
(`{"Scoring", "K2", "MDL", ""}`), and another class for how sure each arc is. Each method returns its result in its own form.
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
        // 1. The data: a .txt or .csv file, with the names in the first row
        LearningData data = LearningData.read(new File("Chest_Clinic.txt"));

        // 2. What to learn. Everything that isn't set has the page's recommended value
        LearningRequest request = LearningRequest.of(data)
                .knowledge(new StructureConstraints().require("Asia", "Tuberculose").forbid("XRay", "Cance"))
                .resamples(200)
                .seed(1)
                .build();
        for (LearningProblem problem : request.check()) {
            System.out.println(problem); // for example: these lines form a circle
        }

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

The output isn't shown, because the classes don't exist yet. The tutorial step of #3131 will have a program like this one, with an output that every build checks.

## The classes

All are in the new package `unbbayes.learning.api`. Their Javadoc says *preview: may change until 2.0*, and they don't have `@PublicApi`.

```mermaid
classDiagram
    class LearningData {
        <<immutable>>
        +read(File)$
        +of(DataTable)$
        names, states, rows, counts, gaps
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
        request, arcs, left out, resamples used
        +createNetwork()
    }
    class ReviewModel {
        +direct(from, to)
        +add(from, to)
        +remove(from, to)
        +leaveOutBelow(share)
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
| `LearningMethod` | An enum: GES (the default), Tabu, hill climbing, both of these averaged, K2, PC-stable, MMHC and B. It says which settings the method uses, whether it obeys facts, and whether it can learn with gaps |
| `LearningRequest` | The choices of steps 1 to 3, made with a builder. It includes a limit on parents for one variable, which the design keeps for Java programs |
| `LearningProblem` | A kind (an enum), whether it stops the run, and the variables it is about. The page writes its own sentence from these, in English or Portuguese. `toString()` is English, for programs |
| `LearningRun` | One run, used once |
| `LearningProgress` | Which of the four parts is running (data, arcs, how sure, probabilities), and how many resamples are done |
| `LearningResult` | The same form for every method. If there are no shares, it says why: not asked for, gaps in the data, or stopped before the first resample |
| `LearnedArc` | From, to, whether it is open, whether it was required, and the share of resamples that connected the two, if there is one |
| `LeftOutPair` | Two variables with no arc between them that some resamples connected, with the share and the more frequent direction |
| `ReviewModel` | The arcs after the person's changes |

## Key decisions

- **D1. The request can't change after it is built.** The run works on another thread, so a request that the page still edits could change under it. The result can also keep the request for *Learned from* and *Learn again…*. The steps write to the builder, and `toBuilder()` starts from an old request. `StructureConstraints` can change, so the request keeps a copy.
- **D2. `learn()` works on the thread that calls it, and there is no `start()`.** A program gets its result or an exception in the usual way, and a window calls it from a `SwingWorker`, as today. The design's diagram shows `start()`: it would need a second way to return results and errors.
- **D3. Stop and cancel are two things.** `cancel()`, or an interrupt, makes `learn()` throw today's `LearningCancelledException`. `stopAndKeep()` ends only the resampling:
    - The resample in progress is dropped, and those that are done count.
    - If it comes earlier, the arcs are still found from all the rows, and there are no shares. The search for the arcs is never cut short.
    - The page decides that its button shows from the 20th resample on.
- **D4. Shares are on by default, with 200 resamples,** as Rommel decided for the page. A program that needs only the arcs writes `resamples(0)`. The averaged methods use their own resamples, 50 by default. With gaps in the data the shares are left out and the result says so, but an averaged method is refused.
- **D5. Each resample gets the same request** as the run on all the rows: facts, order, settings and limits on parents. So a required arc is in every resample.
- **D6. An arc is open only when the data can't tell its direction.** That comes from the network's equivalence class, with the person's facts applied. With the K2 method, or with a score that doesn't rate both directions equally (K2, GH), no arc is called open, because the order or the score chose the direction.
- **D7. A setting that the method doesn't use is kept and reported,** as a problem that doesn't stop the run. The page can then switch between methods without losing choices, and a program doesn't get a setting ignored in silence. Facts are different: a method that can't obey them is refused.
- **D8. A new class for the data.** The other choices are below.
- **D9. No old helper class shows in the new signatures.** Resampling uses `Dataset` and `Dag` of the `bench` package, which were made for the benchmark. The new classes use them inside only, so 2.0 can still move them.
- **D10. Both `createNetwork()` methods share one piece of code** for arcs, tables and layout. The tables come from `ParameterFitter`, on every row, also those with gaps. This is also where the note of #3409, *learned from a file*, is written.

| Data class | For | Against |
|---|---|---|
| **New `LearningData`** | Keeps counts of repeated rows and gaps, reads both file types, can't change | One more class |
| Core's `DataTable` | Exists, and the MCP server uses it | Has no counts, so a file with counts must be written out row by row. A change needs a new Core. `LearningData.of(DataTable)` takes one |
| `bench.Dataset` | The resampling uses it | Takes no gaps and no counts, and belongs to the benchmark |

## Review

`ReviewModel` belongs to one thread, the window's or the program's.

- **`direct(from, to)`** is used for turning an arc and for confirming the direction it already has. Either way, the arc is no longer open. It replaces `turn(arc)` of the design's diagram.
- **An arc that would close a circle** is refused. `findCircle(from, to)` gives the nodes of the circle first, for the status line.
- **`leaveOutBelow`** never removes an arc that is required, that the person added or directed, or that has no share.
- **Removing an arc changes no other arc.** What was open stays open, because the data still can't tell. Only a chosen direction can make other arcs solid.

#3132 adds three things:

1. **`checkDirections()`** says whether the chosen directions fit. If not, it has the nodes in the way, and a set of directions that fits if there is one. It takes the place of `fits()`.
2. **`getCompeting(arc)`** gives the variables that compete with an arc, and in how many rows the two columns differ.
3. **Facts that contradict each other** become a `LearningProblem` with the nodes of the circle, also when *must point to* and *comes before* are mixed.

## What changes in today's classes

They only gain members, which `PublicApiTest` checks for the marked ones:

- `StructureConstraints`: a copy, and the nodes of a circle. `check` keeps its text.
- `BootstrapArcStrength`: a second flag, which stops and keeps.

**Today's window should not change.** It has no *must* or *can't* lines. Its averaging already gives each resample the arcs of *Relations* and the limits on parents. #3131 checks this with a test. If a number does change there, it is a fix with its own line in the release notes and the numbers before and after.

## Risks and open questions

- **Risk:** the first page needs something else. That is why this is a preview, without `@PublicApi`.
- **Risk:** 200 resamples are slow on large data, and a program has no button. The Javadoc of `learn()` and the tutorial say how to turn them off.
- **Question for the Uber TL:** is D2 right, with no `start()`?
- **Question for the Uber TL:** is D4's default right for programs too? The other choice is 0 for programs, with the page asking for 200. The same request would then give a program less than the page.

## Plan

| Pull request | Builds | Done when |
|---|---|---|
| 1 (#3130) | Data, method, request with its checks, result, and a run without resamples | Every method gives the same arcs as today's classes on the example data |
| 2 (#3130) | `ReviewModel` with its changes, undo and redo, and `createNetwork()` | The network of an unchanged review has the same arcs and tables as today's |
| 3 (#3131) | Shares, arcs left out, stop and keep, facts in each resample, and the tutorial step in English and Portuguese | A required arc is in every resample. After a stop at 120, the result equals a run of 120 |
| 4 (#3132) | The three additions under *Review* | Tests with a known circle, a known clash of directions and a known pair of columns |
