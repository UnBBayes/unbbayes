# Unknown links in a MEBN model

**Status:** Agreed with the Research lead; sections 1 to 8 are built, section 9, the searched links, comes next — **Issues:** [#4173](https://github.com/UnBBayes/unbbayes/issues/4173), [#4183](https://github.com/UnBBayes/unbbayes/issues/4183) — **Updated:** 2026-12-26 —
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
- **Links that are searched from the other side,** such as *all flights to this airport*, need a second step, in section 9. The shipped examples showed that a warning isn't enough.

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
| The flight itself is searched: `a = Goal(f)`, asked about the airport | Right, with section 9. Where that doesn't fit, it **warns**, and no such answer is *exact* |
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
- **The finished code changes 27 numbers in the shipped examples.** All were calculated again without MEBN. The searched links decide how good they are:

| Example | Changed | Right now | Closer than before | Further away |
|---|---:|---:|---:|---:|
| StarTrek, Situations 1, 3 and 4, and the module's copy of Situation 1 | 4 | 4 | 0 | 0 |
| StarTrek, Situations 2, 5 and 6 | 18 | 0 | 8 | 10 |
| CGU, two models | 4 | 4 | 0 | 0 |
| VehicleIdentification_extended | 1 | 0 | 1 | 0 |

- **All 19 that aren't right have the same cause:** the starships or objects whose place nobody said aren't counted in the search. With that rule in the calculation without MEBN too, all 27 agree.
- **Most steps away are small.** The largest is `StarshipZone(ST0)` in Situation 5: right is .461/.447/.092, before .333 each, now .315/.306/.379.

**A second error came up: possible findings were called impossible.** In StarTrek_Simple_TwoSTs, pruning takes the parent `ZoneNature(Z0)` away from the observed `ZoneEShips(Z0) = C1`. The script then
uses its last `else`, where C1 has the probability 0. 14 questions stopped for this reason before the repair, and 8 more with it. Now an observed node that loses a parent no longer counts, because nothing about the question depends on it. All 22 questions
give the same answer as without pruning, and three questions of StarTrek_Laxmi have an answer again.
StarTrek_Laxmi isn't quite the same case: its findings do contradict each other. Without pruning, the three questions are still refused as impossible. With pruning, the contradiction is in the part that was taken away.

## 6. How it will be tested

- **The random models get every kind of condition from the first table,** several links, links behind links, and entities that don't fit. The sum over all cases stays the reference.
- **The mixture of section 1 is a second test:** MEBN's own answers for each known link, weighted, must give the answer for the unknown one. The weights
  come from the calculation without MEBN. If they came from MEBN's answer about the link, a wrong weight would be on both sides.
- **By hand:** the issue's five rows, the garden and price example, two flights, both ways to write a condition, both kinds of cycle, an uncertain finding on a link, a script that fails for one airport, a number behind a link.
- **Both languages,** the old one and LPD 2, each plug-in of the table above, and all four knowledge bases.
- **The changed answers of the examples:** old, new and right for each, with *right* from a calculation without MEBN. The Research lead sees them before the code is merged.
- **MEBN Learning:** a row whose link nobody knows gets the average over the entities that it could be, compared with a count by hand. Before, some questions took it as a row without related rows, and others were refused.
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
- **D3. The searched flight gets a warning, not a stop,** and stays as a known limit. *Replaced on 26 December 2026:* MEBN 1.26.0 repairs it too ([#4183](https://github.com/UnBBayes/unbbayes/issues/4183)). The warning stays for what doesn't fit. It must also come when pruning took the node away: without the arc from the flight, an observed node can look irrelevant. So before pruning, MEBN adds the missing arcs to a copy of the graph and checks there whether the node's table can matter to the question.
- **D4. A cycle stops,** and the message names the link. This includes links between things of the same kind.
- **D5. The older methods stop** at an unknown link.

## 9. Links that are searched

**Built in MEBN 1.26.0** ([#4183](https://github.com/UnBBayes/unbbayes/issues/4183)). Of StarTrek's 204 answers, 203 are right, and the other one has the warning. The sizes below were calculated before; [what was measured](#what-was-built) is at the end.

A question about an airport searches the flights: with `a = Goal(f)`, *which flights go to A1?* Up to now MEBN counts only the flights whose destination is known. If nobody said where F1 goes, F1 counts for no airport.

### What is right

**The same mixture as in section 1,** over the links of all flights that nobody observed. In each combination of destinations, the airport has the flights that go there. If none goes there, the default distribution counts.
MEBN does exactly this when all destinations are known; the Research lead checked it with Situation 5 of StarTrek.

### One helper node for each parent that may count

The plain way makes each such flight and its link a parent of the airport's node. The table then multiplies all destinations and all loads: with 10 airports, five flights make 6.4 million cells, and the limit is about one million with 2 GB of memory.

But the airport's node doesn't need to know where F1 goes. It only needs to know whether F1 comes *here*, and if so, its load. So MEBN puts a small node in between:

```text
Goal(F1), Loaded(F1)  ->  helper for F1 at A1: doesn't count, true, false  ->  Busy(A1)
```

- **Each helper is certain:** its state follows from its parents. Adding it changes no probability.
- **There is one helper for each parent, not for each flight.** In the CGU models, two procurements can lead to the same object. The object must count once, because a script can ask *how many*. Its helper says that at least one of the two leads there.
- **No helper where the links can't change anything.** In Situation 5, two known starships are in Z0 already, so `ZoneFShips(Z0)` doesn't depend on the others. The same goes for a flight that fits at none of its possible destinations.
- **If the parents don't depend on the search,** one helper is enough. `ZoneEShips(Z0)` has the parent `ZoneNature(Z0)` in any case, and the helper says whether any starship is there.
- **The script sees what it sees today:** for each combination of helper states, it gets the parents that count. So it works for both table languages and for every script.
- **MEBN asks the knowledge base** once for each flight and destination, and not for each combination: 200 questions for 20 flights and 10 airports. All other conditions are part of them.
- **A condition can need several open links:** `a = Goal(f)` with `b = Alt(f)`, a link behind a link, or two flights with the same destination. The helper then has all of them as parents, and MEBN asks for each of their combinations.
- **MEBN counts these questions before the first one,** and warns instead if there are too many: 10,000 flights and 100 airports would be a million.

**Combinations that can't happen must not stop a question.** If a script uses `Loaded(f)` and `Big(f)`, the table also has a column in which one counts and the other doesn't. Its probability is 0. MEBN doesn't compile the script for it and fills in any valid distribution.
If a script fails and MEBN can't tell whether the combination is possible, the question stops.

**If nobody is there, the last `else` of the whole script counts,** not an inner one. `ZoneMD` has an `else` in each part, so the two differ. The tables and the chains keep them apart.

### How large it gets

`Busy` is true or false, and so is `Loaded`. The limit is about 1 million cells with 2 GB of memory:

| 10 airports, flights without a destination | Plain way | Table of `Busy(A1)` with helpers | Each helper |
|---:|---:|---:|---:|
| 5 | 6,400,000 | 486 | 60 |
| 10 | about 2 × 10¹³ | 118,098 | 60 |
| 20 | about 2 × 10²⁶ | about 7 × 10⁹: too large | 60 |

**For 20 flights the table itself must be split.** MEBN can do that already for scripts in the old language that only ask *any*, *all* or *how many*: a chain of small tables, one for each parent. The helpers become the parents in that chain. *At least one leads there* is split in the same way.
These chains didn't come with this repair. They moved to [#4188](https://github.com/UnBBayes/unbbayes/issues/4188), in MEBN 1.27.0, and 20 flights get the warning until then.

| StarTrek | Plain way | Largest table with helpers |
|---|---:|---:|
| `ZoneFShips(Z0)`, Situation 5 (2 of 5 starships open) | 135 | 15, no helper needed |
| `ZoneFShips(Z0)`, Situation 2 (all 5 open) | 3,645 | 486 |
| `ZoneMD(Z0, T1)`, Situation 2 | 1,594,323 | 27,648 |

**The number of airports in one question is the real limit,** because each flight without a destination connects them all. MEBN checks the size of the whole network before it uses the memory; the limit is 100 million cells. With 10 airports, this many flights fit:

| Question about | Helpers only | Helpers and chains |
|---|---|---|
| one airport | 11 | 20 without difficulty: 2,201 cells in all |
| three airports at once | 5, but not 10 | 20: 219,216 cells |
| all ten airports at once | 3, but not 5 | 3; 5 are just over the limit |

**All 102 StarTrek questions of Situations 2, 5 and 6 fit.** The largest, `DangerToSelf(ST0, T1)` in Situation 5, needs 59 million cells. UnBBayes may order the network in another way and need more or less, so its time and memory are measured before the merge. So are 5, 10 and 20 flights.

### What stays a warning

The answer then leaves out the flights without a destination, as today. The warning names them, comes once for each question, and no such answer is *exact*. It also counts observed nodes that pruning took away only because the arc is missing (D3). It appears if:

- **the table is too large and can't be split:** scripts in LPD 2, and scripts that use more than *any*, *all* and *how many*;
- **a parent is a number whose value the script uses,** such as a sum over the flights' weights: a helper has states, not values;
- **the search is inside *for all* or *exists*.**

A node that depends on itself through a searched link stops with the message of D4.

### Which models get other answers

**19 of the 56 shipped examples** have such a link in the network of a question: 189 of their 1,489 questions. This is the most that can change, because the link often makes no difference to the answer. They are eleven StarTrek examples, seven from CGU and VehicleIdentification_extended.

**A missing link means *nobody knows*, in every model.** Some authors list only the links they know, on purpose, and mean *there are no others*. MEBN can't tell the two apart. The answer itself says it, because these authors have no other way to notice:

> Nobody knows Goal for 3 entities, so every possible value counted.

The release page adds:

> A flight without a known destination now counts at every airport where it could be. If it goes nowhere, leave it out of the entities. You can also add an airport that stands for *none* and enter it as the destination.
> Then give *none* a very small probability in the table of `Goal`, such as 0.000001: otherwise it also counts as a possible destination of the other flights, and their answers change. Don't use 0: MEBN then calls the finding impossible when a question is about a cause of `Goal`.

**The same holds for models from MEBN Learning.** The learner never sees a row without a link, so its tables say nothing about a house without a town ([#4190](https://github.com/UnBBayes/unbbayes/issues/4190)). In some questions such a house used to count as one without neighbours. Now the answer is the average over the towns.
If the link has no table, each town counts with the same chance. That is an assumption: in the data, a large town has more houses.

A way to say *there is none* is planned for MEBN 1.27.0 ([#4190](https://github.com/UnBBayes/unbbayes/issues/4190), [#4191](https://github.com/UnBBayes/unbbayes/issues/4191)).

### How it will be tested

- **Random models** with flights that are searched, compared with a sum over all cases without MEBN: known and unknown destinations mixed, two flights that lead to the same parent, scripts with *any*, *all* and *how many*, both table languages, pruning on and off.
- **All 204 answers of the six StarTrek situations** must agree with the calculation without MEBN, and so must VehicleIdentification's. An answer that isn't right must carry the warning; without one, the test fails.
- **With and without helpers:** where the plain way fits, both give the same answers.
- **Special cases:** two parents of one flight with a script that would fail when only one counts; two links in one condition; two flights with the same crew; a zone that is empty in one combination, with an inner `else`; a link without any possible entity.
- **Shipped examples that stop now but gave an answer before** are listed one by one, with the reason.
- **MEBN Learning:** houses without a town in all three forms that the export writes, compared with a count by hand.
- **Time,** with the stop button in between: 118,098 cells are 59,049 combinations, and the script is compiled for each.

### The work

**Roughly one working day for the code and its tests,** without the reviews. This is a rough guess. The cases of section 3 and the chains exist. New are the helpers, the search for each flight, and the warning. MEBN Learning, MEDG and SSMSBN get the same tests as for section 4.

### Decisions

The Research lead and the Uber TL agreed to all three.

- **D6. Helpers instead of the plain way,** from the first flight on, so that there is only one way to test.
- **D7. One helper for each parent,** so that a script that counts doesn't count one object twice.
- **D8. A flight without a known destination counts wherever it could be,** also in models that list only their known links.

### What was built

**The design held, with these additions:**

- **If the network with helpers is too large, MEBN builds it again without the search,** as before the repair, and the warning names what was left out. The same happens if the memory runs out. A cell of the network counts as 48 bytes of memory in this check, because of what the junction tree keeps beside it.
- **A condition that finds an entity never stops the question.** `IsMemberOf(person, a)` searches for `person`: who isn't observed as a member isn't found. A condition that only tests what others found must be observed, else the question stops with the name of the finding.
  A condition about the node's own arguments counts as false, and the default distribution holds, as always in MEBN.
- **A link that the node's own cases already count isn't searched again.** Otherwise it would count twice.
- **A helper also says under which names its parent counts.** With `a = Goal(f)` and `b = Alt(f)`, the wind at A2 can be that at `b` only, or that at both, and the script can treat the two differently. The helper then has the parent's states once for each such set of names.
- **A link is in the network only if it can still decide something.** If one flight leads to a parent for sure, the links of the others don't matter.
- **Helper nodes aren't listed** in the answer, in the window, or in the number of nodes.

**Times, with a memory limit of about 2 GB,** for the airport model with 10 airports, where nobody knows any flight's destination:

| Flights | One airport | Three airports at once | All ten at once |
|---:|---:|---:|---:|
| 3 | less than 0.5 s | 0.02 s | 0.03 s |
| 5 | 0.03 s | 0.01 s | left out, with the warning |
| 10 | 0.1 s | left out, with the warning | left out, with the warning |
| 11 | 0.2 s | left out, with the warning | left out, with the warning |
| 20 | left out, with the warning | left out, with the warning | left out, with the warning |

`DangerToSelf(ST0, T1)` in Situation 5 of StarTrek takes about 0.5 s, 42 million cells and about 1 GB of memory.

**StarTrek, 204 answers:**

| | Before the repair of searched links | After |
|---|---:|---:|
| Right | 176 | 203 |
| Right, but with *The answer can be wrong* | 47 | 2 |
| Wrong, with the warning | 28 | 1 |
| Wrong without a warning | 0 | 0 |

**No question of the shipped examples stops now that had an answer before.** 27 questions about CGU's procurements that used to stop have an answer.
