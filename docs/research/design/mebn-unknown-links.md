# Unknown links in a MEBN model

**Status:** Design agreed with the Research lead; the code comes next — **Issue:** [#4173](https://github.com/UnBBayes/unbbayes/issues/4173) — **Updated:** 2026-12-26 —
**Owner:** MEBN team · implementer 1

**Context.** A MEBN model can say that a flight's delay depends on the weather at its destination: the condition `a = Goal(f)` picks the airport. If
nobody said what the destination is, the *link* is unknown. MEBN's answers are then often wrong, up to version 1.25.0. This note says how MEBN 1.26.0 repairs that.

**The words.** An *MFrag* is a small group of nodes with *conditions* that say when it applies. If they don't hold, its nodes use their *default
distribution*, the last `else` of the script. For a question, MEBN builds one network from the MFrags, the *SSBN*. *Pruning* takes nodes out of it that don't count for the question.

**In short**

- **The link becomes the real node.** `Goal(F1)` is a parent of `Delay(F1)`, with its own table and causes. Today MEBN makes a separate node that gives
  each airport the same probability.
- **The conditions are decided once for each airport,** with the airport written in place of `Goal(F1)`. This also covers conditions that aren't simply
  a link, where MEBN gives a wrong answer today without a message.
- **A trial gives no wrong answer** in 600 random models, where MEBN 1.25.0's method gave 1,298. The tables have the same size as today.
- **One case isn't repaired and gets a warning:** links that are searched from the other side, such as *all flights to this airport*.

The example, used in the whole note:

```text
Windy(a)  ~ { true: 0.5, false: 0.5 }             a: an airport, A1 or A2
Goal(f)   ~ { A1: 0.9, A2: 0.1 }                  f: a flight
Delay(f)  : true with 0.8 if Windy(a), else 0.1   condition: a = Goal(f)
```

## 1. What is right

**The answer is a mixture of the answers for each possible link:**

> P(answer | findings) = sum over the airports *s* of P(Goal(F1) = *s* | findings) × (the answer if `Goal(F1)` = *s* were a finding)

So the repair needs no new rules. Whatever MEBN does for a known link, it does here for each airport. If an airport doesn't fit the conditions, the default
distribution counts for that airport, as it does today for a known link.

With wind at A1 and not at A2, `Delay(F1)` is 0.9 × 0.8 + 0.1 × 0.1 = 0.73. MEBN 1.25.0 says 0.45.

## 2. What goes wrong today

We asked MEBN's code of 26 December, with wind at A1 and not at A2. `Big(a)` says which airports are big, and it is observed. `Alt(f)`, a
second airport, has the same table as `Goal(f)`, and the script of `Delay` doesn't use it.

| Conditions | Right | Today | A message? |
|---|---:|---:|---|
| `a = Goal(f)` | 0.73 | 0.45 | no |
| `a = Goal(f)` and `Big(a)`; only A1 is big | 0.73 | 0.10 | no |
| `¬(a = Goal(f))` | 0.17 | 0.10 | no |
| `a = Goal(f) ∨ Big(a)`; only A2 is big | 0.73 | 0.10 | no |
| `a = Goal(f)`, asked about a node of the flight *and* the airport A1 | 0.73 | 0.10 | no |
| `a = Goal(f)` and `c = City(a)`, rain in A1's city only, cities known | 0.73 | 0.10 | no |
| `a = Goal(f)` and `b = Alt(f)`, both unknown | 0.73 | stops | yes |
| `a = Goal(f)`, asked about the airport: does any loaded flight go there? | 0.73 | 0.10 | no |

**There are four causes:**

1. **The separate node** has no connection to `Goal(F1)`, so its table and causes don't count, and pruning removes findings behind it.
2. **Two flights share one separate node,** so MEBN calculates as if they always had the same destination. With 20 delayed flights and two airports,
   `Windy(A1)` is 0.75 today, and 0.99999 is right if both airports are equally likely.
3. **One link can get two nodes,** if one MFrag says `a = Goal(f)` and another `Goal(f) = a`.
4. **Any other condition with an unknown link counts as false.** The node then uses its default distribution. We found this while writing this note.

## 3. The design

### The link is the node

When MEBN finds an unknown link, it creates `Goal(F1)` like any other node and makes it a parent. Everything else follows:

- **Pruning needs no change.** It sees the link and its causes, so it keeps every finding that counts.
- **One link is one node.** Nodes are found by their name and entities: two flights have two, and both ways to write a condition lead to the same one.
- **If the MFrag uses `Goal(f)` as a parent too,** it is the same node, and it is in the table once.

The separate node, such as `Airport_equals_Goal_F1`, no longer exists. `Goal__F1` stands in its place, with its causes.

### The conditions are decided for each airport

MEBN writes each airport in place of `Goal(F1)` in *all* conditions of the MFrag, and asks the knowledge base as usual:

| `Goal(F1)` | `a = Goal(f) ∧ Big(a)` becomes | Result, if only A1 is big |
|---|---|---|
| A1 | `a = A1 ∧ Big(a)` | *a* is A1: the script with `Windy(A1)` |
| A2 | `a = A2 ∧ Big(a)` | nothing fits: the default distribution |

**PowerLoom, the usual knowledge base, needs no change,** because a formula can already hold an entity. We tried it with *or*, *not*, a second condition, and the question about a flight
and an airport. Each time the answer was right. The three others (PR-OWL 2 in the window and without it, and the triplestore) haven't been tried. If one can't read such a condition, the question stops
with a message.

**Several unknown links** work the same way, one after the other: MEBN replaces the first, sees which variables have a value now, and looks for the next.
So `c = City(a)` is found as `City(A1)` for one airport and `City(A2)` for the other. Every link that is found becomes a parent.

### The table

The node's table has the links, and all parents that some airport needs. For each combination of links, MEBN compiles the script with only the parents that belong to it, as it does today for each entity. So the old language and LPD 2 both work.

## 4. Questions from the issue

**A link to an entity that doesn't fit, or to none.** The default distribution counts for it, with that entity's probability. `Goal` can have more states than there are
airports, for example if its type is *Place*: a place that is no airport doesn't fit. MEBN has no state *none*; a model that needs it has an entity for it.

**Which conditions are covered?**

| Condition | MEBN 1.26.0 |
|---|---|
| One unknown link, alone or with *and*, *or*, *not*, and other conditions that are known | Right |
| Several unknown links, also one behind another | Right; stops if the tables get too large |
| The flight itself is searched: `a = Goal(f)`, asked about the airport | **Warns.** Flights without a known destination aren't counted, as today. No such answer is *exact* |
| *For all* and *exists* over a variable inside the link | **Warns,** for the same reason |
| A Boolean condition that nobody observed, such as `Big(a)`, beside an unknown link | As today: it counts as false. A message names the condition, because the network shows only the default distribution |
| The same, with the option for uncertain conditions turned on | **Stops** with a message. `Big(A1)` and `Big(A2)` would each be a parent for one airport only, and that isn't part of this repair |
| `Goal(F1)` depends on `Delay(F1)` itself | **Stops,** because the network would have a cycle. Today MEBN answers, and the answer has no meaning |
| A link between things of the same kind, such as `Late(f)` with `Late(q)` and `q = Previous(f)` | **Stops,** as today, but with a clear message. See below |

**Why does a link between things of the same kind stop?** If `Previous(F2)` is unknown, F2 itself is a candidate, so `Late(F2)` would be its own parent. That holds even if the table of `Previous`
gives F2 the probability 0. Then a right answer exists, but MEBN can't calculate it yet. Today's code stops there too, with *Cycle found at …*. The new message names the link and says to enter it
as a finding. Leaving out candidates with probability 0 would repair many of these cases later.

**An uncertain finding on the link itself,** such as *probably A1*, counts. The link is still unknown, and its node now exists, so the finding goes there as for any other node.

**If the script fails for one airport,** for example a `mean` over nothing, the whole question stops, even if that airport is improbable: there is no answer for that part. The message names the airport.

**Why only a warning for the searched flight?** Each flight without a destination would be a parent with its own link, so ten flights already make a table of
more than a million cells. Many models also list only the known links on purpose. The warning names the unknown ones. It appears
whenever such a node is still in the network after pruning, also if the question is about another node.

**Size.** The table is as large as today, because the real node has as many states as the separate one. We measured a question about the wind, with a delay observed for each flight:

| Flights | Airports | Today | Trial |
|---:|---:|---:|---:|
| 1 | 14 | 91 ms | 112 ms |
| 20 | 10 | 57 ms | 55 ms |
| 20 | 14 | 636 ms | 774 ms |
| 1 | 16 | stops | stops |

- **With 16 airports both stop** at the same limit (1,048,576 cells with 2 GB of memory), before memory is reserved. That check stays, and it counts each link once.
- **New is the number of combinations** if a node has several links. MEBN counts them before it asks the knowledge base, with the same limit as for entities today, a million.
- **More airports could fit later:** a chain of small helper tables, one for each airport, grows only linearly. That isn't part of this repair.

**Numbers.** A node with a number gets a `case` with one arm for each combination of links, as today with the separate node. The link has states, so it takes nothing away from
*exact*: the label depends only on the numbers, as in [Numbers in a MEBN model](mebn-numeric-nodes.md). If the script uses the values, three candidates fit, as before.

**Plug-ins and other ways to build a network:**

| Who | What happens |
|---|---|
| The window, the program without a window, the PR-OWL 2 plug-ins, Noisy-MAX | They use the standard method and get the repair |
| Decision graphs (MEDG), SSMSBN | They translate the network with code of their own. Each gets a test with an unknown link; if it can't have the repair in 1.26.0, it stops with a message |
| The two older methods in MEBN (*Explosive* and *Bayes ball*) | They stop at an unknown link and name the standard method |
| MEBN Learning's sampler (`Grounder`) | It uses the standard builder without pruning, so it should draw the link first and then follow it. A test compares its frequencies with the right probabilities |

## 5. The trial

A throwaway version has the first part of the design: the real node for a condition that is exactly `a = Goal(f)`. The replaced conditions were tried separately.

- **600 random models, 4,658 answers: none is wrong.** The test adds up all cases without MEBN. It has models with and without tables, causes of the link,
  two flights, both ways to write the condition, and pruning on and off. With today's method, 1,298 of the answers are wrong.
- **The issue's example** gives the right numbers, 0.52 and 0.73 where today's are 0.45.
- **18 answers of the shipped examples change,** all in StarTrek, by at most 0.046. All others stay within 0.000001:

| Example | Answers that change | Largest change |
|---|---:|---:|
| Situations 1, 3 and 4, and the module's copy of Situation 1 | 1 of 34 each: `StarshipZone(ST0)` | 0.018 |
| Situation 2 | 4 of 34: the ships in both zones | 0.009 |
| Situation 5 | 8 of 34, also `DangerToSelf`, by 0.0001 | 0.046 |
| Situation 6 | 2 of 34: `ItExists` | 0.012 |

**We haven't checked these 18 against a calculation without MEBN yet.** That comes before the code is merged.

## 6. How it will be tested

- **The random models get every kind of condition from the first table,** several links, links behind links, and entities that don't fit. The sum over all cases stays the reference.
- **The mixture of section 1 is a second test:** MEBN's own answers for each known link, weighted, must give the answer for the unknown one. The weights
  come from the calculation without MEBN. If they came from MEBN's answer about the link, a wrong weight would be on both sides.
- **By hand:** the issue's five rows, the garden and price example, two flights, both ways to write a condition, both kinds of cycle, an uncertain finding on a link, a script that fails for one airport, a number behind a link.
- **Both languages,** the old one and LPD 2, each plug-in of the table above, and all four knowledge bases.
- **The 18 StarTrek answers:** old, new and right for each, with *right* from a calculation without MEBN. The Research lead sees them before the code is merged.
- **MEBN Learning:** a learned model whose link has no table gives the same answers as before, unless two rows share a link. With a learned table for the link, the answers change, and the new ones are right.
- **The messages** for the searched flight, the cycles, the unobserved condition and the two older methods, in English and Portuguese.

## 7. What changes for users

- **Answers with an unknown link change.** The release page and the notes say which ones were wrong, and that MEBN gave no message.
- **The network looks different:** `Goal__F1` and its causes are visible. A program that looks for the name `Airport_equals_Goal_F1` has to look for `Goal__F1`.
- **Some questions stop now that gave an answer before:** a cycle, and the two older methods.
- **Files don't change.**

## 8. Decisions

The Research lead agreed to all five on 26 December 2026 ([comment](https://github.com/UnBBayes/unbbayes/pull/4181)).

- **D1. The mixture is what *right* means,** with the default distribution for an entity that doesn't fit.
- **D2. The repair covers every condition with unknown links whose flight is known,** not only `a = Goal(f)`. Without it, five more rows of section 2 would need a
  warning or stay wrong. If several links turn out to be too much for 1.26.0, they stop with a message.
- **D3. The searched flight gets a warning, not a stop,** and stays as a known limit.
- **D4. A cycle stops,** and the message names the link. This includes links between things of the same kind.
- **D5. The older methods stop** at an unknown link.
