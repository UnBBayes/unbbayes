# Sampling relational data from an MTheory (#1911)

Learn-back (evaluation plan, section 2.6) needs data drawn from a whole hand-built MTheory, including the parts that the learner's language
cannot state, with the meaning UnBBayes gives the theory. UnBBayes does the drawing (the TL's decision on #1911): the MTheory is grounded
for a population of known entities, and the ground network is sampled forward. The code is in the Java module `unbbayes.learning.mebn`,
package `unbbayes.learning.mebn.sample`. It is not part of mebn-learning 0.1.0, and `confirm` doesn't use it.

```sh
java -cp <module and MEBN plug-in classpath> unbbayes.learning.mebn.sample.SampleTables MTHEORY.ubf POPULATION.json SEED WORLDS OUT
```

No window opens. On Rommel's Mac, set the window-placement agent and `-Dapple.awt.UIElement=true` in `JAVA_TOOL_OPTIONS` first, as for
any Java run. Exit status: 0 written, 2 bad arguments or input (the message names the cause), 3 a file could not be written.

## The population

```json
{"entities": {"Region": ["r1", "r2"], "Object": ["o1", "o2"]},
 "relations": [{"node": "Location", "args": ["o1"], "value": "r1"},
               {"node": "isProcurementFinished", "args": ["c1"], "value": "true"},
               {"node": "livesAtSameAddress", "args": ["p1", "p2"], "value": "true"}]}
```

- `entities`: the names of each entity type's instances. For an ordered type (such as `TimeStep`) the list order is the order of the
  steps.
- `relations`: the variables given as data. These are never sampled. There are three shapes: a relation to one entity (rule V2, an entity as
  value), a true-or-false relation of two entities (rule V3), and a gate, a true-or-false variable of one entity that contexts read.
- **A variable that a context node reads is given, or drawn first.** UnBBayes leaves an unknown context undecided and then fails while
  grounding (a `NullPointerException` in its context evaluator, which the grounding reports as a missing given variable). In Fraud in Public
  Procurement v04, `isProcurementFinished` is read by two contexts and has no parents, so the population gives it. A context-read variable
  that has parents, such as StarTrek's `ItExists`, is left out of the population instead: the sampler then draws it in a first pass
  ([Two passes](#two-passes-a-context-read-variable-with-parents), #2741).
- **Arguments go in the resident node's argument order, by argument number.** UnBBayes does not check this. It types the entities by
  the finding, and the contexts then fail with no hint of the cause. The grounding checks each argument's type and refuses a wrong one,
  naming the expected type. The resident node's argument list is not always in that order: Fraud v04 lists `isMemberOfCommittee`'s
  procurement first, though the person is argument 1.
- Give a V3 relation for every pair a context reads, `false` pairs included. A pair that is not given is unknown, not false.

## What is grounded and drawn

1. The MTheory's shipped instances and findings are removed, the population's entities are added, and its relations are entered as findings.
2. Every resident node that the population does not give is queried for every combination of its argument instances. Only instances of the
   argument's own type are used: PowerLoom's type query can return entities of other types. Laskey's generator builds one network, with
   no pruning and no junction tree. A combination whose context fails gets the node's default distribution, as the MTheory says. Querying
   only the leaves, as the SciCast `FullSSBNGenerator` does, would ground an inner variable only for the entities that a leaf's context
   reaches: in Fraud v04, `hasAnnualIncome` would cover one person in four.
3. Nodes are drawn parents first (ties go by name). Each node is drawn from its table row given its parents' drawn states. A given relation
   keeps its value. World `k` uses its own random generator, seeded with SplitMix64's finaliser of `seed + (k + 1)·γ`. `java.util.Random`
   seeded with `seed + k` gives correlated first draws.
4. **A kept node, given or with evidence, must have only kept parents.** Otherwise the world would follow do() semantics instead of
   P(world | given), and that node's table would generate no data. Such a node is refused by name (reviewer and TL on #2608). Neither data
   set below has one: their given relations have no parents.
5. **Evidence must be one observed state.** "Not this state", or a number for each state, is refused by name (#4288), because a sampled
   world has no weight to count it with. So is a finding that a propagation showed to be impossible. `SampleTables` can't meet this: the grounding enters no evidence. A program that calls
   `ForwardSampler` with its own network can.

## Two passes: a context-read variable with parents

StarTrek's `ItExists(Starship)` is read by contexts (`StarshipData_MFrag`, `Starship_MFrag`), so it must be decided before those MFrags can
be grounded. It also has drawn parents (`ZoneEShips` and `ZoneFShips`, with `ZoneNature` above them), so giving it would be refused by
step 4: it would sample do(ItExists). When a context reads a variable that the population does not give, `SampleTables` draws each world in
two passes (`TwoPassSampler`, #2741):

1. **First pass:** ground only the context-read variables that are not given, and their ancestors. For StarTrek: `ItExists`, `ZoneEShips`,
   `ZoneFShips`, `ZoneNature`. Sample that network forward.
2. **Second pass:** add the first pass's draws of the context-read variables to the population's relations, so that every context is decided,
   and ground the whole MTheory. Sample it forward, keeping every first-pass draw. Each world grounds its own second pass, since the network's
   shape depends on the draws.

Both passes draw from world `k`'s random generator, first pass first, so a seed still fixes every file. The first-pass variables are written as
sampled variables, with their conditionals from the second pass's nodes, which keep their parents.

**When it is exact.** The two passes sample the joint distribution, not a conditional one, when:

1. no context reads a descendant of a variable drawn first; and
2. every context of an MFrag that holds a first-pass variable reads only relations the population gives.

Then the first pass grounds exactly the ancestral part of the world's network and draws its marginal, and the second draws the rest given
it. `TwoPassSampler.plan` checks both before any grounding and refuses a model that breaks either, naming the context, its MFrag and the
variable it reads. For StarTrek both hold; the run record checks the same from the OWL file ([run record](l-back/run-record.md), section 8).

**Agreement with the engine** (plan 2.6: a sampler's posteriors agree with the engine's within 1e-6 on small cases).
`TwoPassSamplerTest` enumerates the sampler's distribution exactly on a small StarTrek world: our starship and one other in one zone, one
sensor report, one time step. It compares it with UnBBayes' double-precision posteriors by the chain rule over the passes:

- the first pass's marginals, with only the population as findings;
- then the second pass, in one of two forms:
  - **on every pull request** (`theSamplersDistributionAgreesWithTheEngineWithin1e6`, #2786): for each of the 4 assignments of the
    `ItExists` nodes, the marginal of every other variable, ancestors included, with that assignment added to the findings. The sampler's
    side averages the second pass over the first-pass draws that agree with the assignment. 379 probabilities agree, the largest difference
    is 1.1e-8, and the class takes about 2 s;
  - **at night, or with `-Dunbbayes.test.full=true`** (`...DrawByDraw`): for each of the 291 first-pass draws of positive probability, the
    second pass's marginals with that whole draw added to the findings. All 22,426 probabilities agree; the largest difference is 1.2e-8.
    This form also checks the second pass given each ancestor value separately, not only averaged over them, and takes about 13 s (53 s
    on the CI runner). The engine cannot be asked for the joint with `ItExists` unknown:
PowerLoom decides a context by the closed world, so a context reading an unknown `ItExists(st1)` counts as false, while the network gives
`ItExists(st1)` its own probability. `CloakMode(st1)` came out 0.9 there, its default distribution, against 0.891 mixed over `ItExists`.

`sample.json` gets `two_pass`: `drawn_first`, `first_pass` and `ground_nodes_by_world`. Its `ground_nodes` and `sampled_nodes` are world 0's.

The variable and the entities of every ground node are read from the SSBN, not parsed from the node's name. Each is checked against the
name UnBBayes gave the node. A node reached through an input node carries that input node's ordinary variables (`Speed(obj, tPrev)`).

## What is written in `OUT`

The tables follow the link-table rule of section 2.3, as a CSV folder with `database.json`, which `mebn-learning import` reads
([Loading a relational database](loaders.md)):

| what | where |
|---|---|
| an entity type | a table named after the type, key column `id` |
| a sampled variable of one entity | a column of that entity's table |
| a relation to one entity (V2) | a foreign key column of its argument's table, named after the relation |
| a gate | a true-or-false column of its entity's table |
| a true-or-false relation of two entities (V3) | a table of its true pairs, named after the relation |
| a sampled variable of two or more entities | a column of the table of their tuples, named after the types (`Object_TimeStep`; `Person_1`, `Person_2` for one type twice), with a row for each tuple |

Several worlds go into one database as disjoint copies: entity `o1` of world 2 is the row `2:o1`. Every attribute column is declared
`categorical`, since states are names.

It also writes:

- `conditionals.jsonl`: one line per sampled ground node per world, `{"world", "resident", "arguments", "state", "p"}`. The arguments are
  spelled as in the population, and `p` is the table row the state was drawn from, as float32 values. The comparison report (E2, #2581)
  compares learned rows with these within 1e-6. Given relations get no line.
- `states.json`: each sampled resident's states, in table order.
- `sample.json`, the run record: the SHA-256 of the MTheory and the population, the seed, the number of worlds, the ground network's
  size, and `ungrounded_given`, the given relations that no ground node holds. A relation that no context reads is not grounded, which is
  harmless. The list is there so that a miss for any other reason is seen.
- `cost.json`: the time and the JVM's peak heap (#1841).

Every file except `cost.json` is the same, byte for byte, for the same inputs and seed (`TableWriterTest.aSeedFixesEveryFile`).

## The two data sets

The populations are committed in `modules/unbbayes.learning.mebn/samples/`. The sampled data are not: they follow from the population and the seed.

| MTheory | population | ground nodes | drawn | ungrounded given relations |
|---|---|---|---|---|
| Vehicle Identification (`examples/mebn/VehicleIdentification`) | `vehicle-identification.population.json`: 2 regions, 3 objects, 3 reports, 2 time steps | 34 | 25 | none |
| Fraud in Public Procurement v04 (`examples/mebn/CGU/FraudInPublicProcurement-v04.ubf`) | `fraud-in-public-procurement-v04.population.json`: 2 agencies, 3 enterprises, 4 people, 2 procurements | 116 | 70 | `worksFor` (4) and `hasProcurementOwner` (2): no context reads them |

Cost on the Mac (Apple silicon, JDK 21, released core 4.49.0 and MEBN 1.20.20), seed 1911, measured with `/usr/bin/time -l`:

| MTheory | worlds | time | JVM peak heap | peak RSS | CSV rows |
|---|---|---|---|---|---|
| Vehicle Identification | 1 | 1.3 s | 130 MB | 311 MB | 28 |
| Vehicle Identification | 100 | 1.0 s | 130 MB | 321 MB | 2,206 |
| Fraud v04 | 1 | 1.0 s | 129 MB | 321 MB | 62 |
| Fraud v04 | 100 | 1.1 s | 129 MB | 328 MB | 5,210 |

Loading UnBBayes dominates. These populations are far below the known risk of #1911 (a table over every combination of parent instances).
Bigger populations, the sizes and the seeds of a learn-back run are fixed in that run's record, a commit made before any learner runs
(plan 2.6). This page does not fix them.

## Tests

`GrounderTest`, `ForwardSamplerTest` and `TableWriterTest` cover:

- parents before children, and a fixed order;
- the frequencies of parentless nodes against their tables over 4,000 worlds (4.5 standard errors);
- a row with no mass is refused;
- the refusal of a kept node with a drawn parent, and of evidence that isn't one observed state;
- no evidence in a ground network;
- argument order and a wrongly typed argument;
- every node's variable spells its name;
- both MTheories grounded whole;
- the link-table rule;
- the conditionals, and byte-for-byte reproducibility from a seed.

`TwoPassSamplerTest` covers the two passes (#2741):

- StarTrek's plan;
- a world sampled without `ItExists` given, and the command's tables;
- the 1e-6 agreement with the engine, per `ItExists` assignment on every pull request and draw by draw at night;
- the refusal of a context that reads a descendant, and of a first-pass MFrag whose context reads a drawn variable.
