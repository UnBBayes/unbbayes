# Conditions over two variables in a MEBN table

**Status:** Proposal, nothing is built — **Issue:** [#4192](https://github.com/UnBBayes/unbbayes/issues/4192), for MEBN 2.0 — **Updated:** 2026-12-28 —
**Owner:** MEBN team · implementer 1

**Context.** A table can ask about two things at once: *is there a flight and a crew where the flight is loaded and the crew is senior?* MEBN tries
every flight with every crew, even if the model says which crew belongs to which flight. The Research lead decided that only the combinations that
meet the model's conditions count. This note says how to build that, and what it costs.

**In short**

- **MEBN already knows the combinations.** It works them out to find a node's parents, and then drops them. The table should get them too.
- **With known links, no table changes its size,** and the extra time is too small to notice.
- **With unknown links, one new kind of helper node is needed.** For conditions that only ask about flight and crew together, the tables get smaller
  than today. They get larger only for a script that also asks about crews alone (section 3).
- **30 or 100 flights stay too many,** as today. This change neither causes that nor repairs it.
- **Two pull requests.**
- **Two questions for the Research lead** are in section 5.

The example, used in the whole note. The question is `Busy(A1)`, about the airport A1:

```text
Conditions:   a = Goal(f)      the flight f goes to the airport a
              c = Team(f)      c is the crew of the flight f
Parents:      Loaded(f), Senior(c)
Table:        lpd2 case { any { f, c : Loaded(f) and Senior(c) } -> …; else -> … }
```

A *link* is a condition such as `c = Team(f)`. It is *known* if somebody said who the crew is, and *unknown* if not.

## 1. How the table learns which combinations count

**Known links.** While MEBN looks for the parents, it holds a list such as *(F1, C2), (F2, C1)*. Only the parents reach the table today. The node gets
the list as well, and both languages leave out every combination that isn't in it. If the MFrag has more variables than the set, the list is reduced to the
variables of the set.

**Unknown links, asked about the flight itself.** Here the table already has one part for each possible value of the link, and MEBN has a separate list for
each part. So each part uses its own list, and the size stays the same.

**Unknown links that are searched,** such as *all flights to this airport*. This is the hard case, because the repair in MEBN 1.26.0 relies on a rule
(D7 in [its design](mebn-unknown-links.md)): the table depends only on *which parents count*. Now it can also depend on *who belongs to whom*:

| Unknown | Do the helper nodes of today say enough? |
|---|---|
| Only `Goal(f)` | Yes. The crews are known, so *F1 counts* also says that F1 and its crew count |
| `Team(f)`, alone or with `Goal(f)` | No. *F1 counts* and *C1 counts* don't say that C1 is F1's crew |

For the second row, each flight gets **one helper for the combination**. Its states are *doesn't count* and the values that matter:

| State of the helper for F1 | Loaded(F1) | Senior(the crew of F1) |
|---|---|---|
| doesn't count | | |
| 1 | true | true |
| 2 | true | false |
| 3 | false | true |
| 4 | false | false |

The table needn't know *which* crew it is, only whether that crew is senior. D7 then reads: *the table depends on which combinations count, and on
the values of their parents.* The helper follows with certainty from its own parents, so it changes no probability, as in D6.

## 2. What it costs with known links

Each flight has its own crew. Both were run with 2 GB of memory:

| Flights and crews | Cells in the table, today and new | LPD 2: today, new | Old language: today, new |
|---:|---:|---:|---:|
| 8 | 131,072 | 0.06 s, 0.08 s | 0.19 s, 0.55 s |
| 9 | 524,288 | 0.20 s, 0.26 s | 0.88 s, 1.4 s |
| 10 | 2,097,152 | stops: over the limit | stops |
| 30 | about 2 × 10¹⁸ | stops | stops |
| 100 | about 3 × 10⁶⁰ | stops | stops |

- **The limit is today's.** It depends on the memory; with 2 GB it is about 1 million cells. The message stays the same.
- **The old language is slower in the trial** because the trial tries all 81 pairs and then rejects 72. The build should go through the 9 that count.
- **Making the list** took less than 0.1 ms for 9 flights.
- **For 30 or 100 flights,** the large table would have to be split into a chain of small ones. MEBN does that today only if every parent in the set has all of
  its variables. Pairs would make a chain possible here too, one flight after the other. That is work of its own, near
  [#4188](https://github.com/UnBBayes/unbbayes/issues/4188), and not part of this.

## 3. What it costs with unknown links

Cells in the table of `Busy(A1)`, with two airports and as many crews as flights. *Largest* is the largest table that the calculation needs:

| Flights | `Team` unknown: today | New | Largest | `Goal` and `Team` unknown: today | New | Largest |
|---:|---:|---:|---:|---:|---:|---:|
| 2 | 72 | 32 | 64 | 162 | 50 | 160 |
| 3 | 432 | 128 | 512 | 1,458 | 250 | 1,000 |
| 4 | 2,592 | 512 | 4,096 | 13,122 | 1,250 | 10,000 |
| 5 | 15,552 | 2,048 | 32,768 | left out, with a warning | 6,250 | 100,000 |
| 6 | 93,312 | 8,192 | 262,144 | left out | not run | not run |
| 7 | left out | not run | not run | left out | not run | not run |

The new networks were built by hand and calculated with UnBBayes. **All nine give the exact answer** to six decimals. If only `Goal` is unknown, nothing
changes: up to 5 flights, with the same tables.

**Where it does get larger.** If a script asks about flight and crew together *and* about crews alone, such as `count { c : Senior(c) }`, it needs the new helpers
and today's. The size is then calculated, not run: 6,750 cells for 3 flights (today 1,458), 101,250 for 4 (today 13,122), and too many for 5. The flights that
don't fit are left out with today's warning.

**What stays a warning:** a set that names two found variables but not the one that was searched, such as crew and city without the flight. Two flights can
have the same crew and city, which has to count once, and the helpers don't show that. Such a model gets today's warning, not a wrong answer.

## 4. What the trial showed

The Research lead's five answers, in a trial that isn't part of the product:

| Condition | Right | Today | New, LPD 2 | New, old language |
|---|---|---|---|---|
| `any { f, c : Loaded(f) and Senior(c) }` | false | true | false | false |
| `count { f, c : Loaded(f) or Senior(c) }` | 2 | 3 | 2 | 2 |
| `all { f, c : Loaded(f) or Senior(c) }` | true | false | true | true |
| `any { f : Loaded(f) } and any { c : Senior(c) }` | true | true | true | not run |
| The first, when F1 has C1 | true | true | true | true |

If no condition connects flight and crew, the answers stay the same (run in LPD 2 with 2 to 9 of each).

**Three things to watch in the build:**
- MEBN keeps `f1` in its list where the model says `F1`. The first trial of the old language therefore rejected every pair, without a message.
- MEBN leaves out an unknown link if it doesn't change *which parents count*. It has to stay if it changes *who belongs to whom*.
- Decision graphs (MEDG) and SSMSBN translate the network with their own code. Each needs the list, and a test.

## 5. Questions for the Research lead

**Q1. A set inside a set.** Should these two mean the same?

```text
any { f, c : Loaded(f) and Senior(c) }
any { f : Loaded(f) and any { c : Senior(c) } }
```

In logic they do. By rule 4 of the decision, the inner set has one variable, so all crews would count, and the second is true where the first is false (run).
**Proposal:** inside a set, the inner set takes only what fits the outer flight. Then both are false. Today's meaning can still be written with two sets side by side
(rule 6). The old language can't write a set inside a condition.

**Q2. A variable that no parent has.** If `Loaded(f)` isn't a parent, `count { f, c : Senior(c) }` is 0 today, because MEBN finds no flights. By rule 1
it would be 2. **Proposal:** it stays 0. The new rule then only takes combinations away and never adds any, which is easy to explain and to test.

## 6. The work

| Pull request | What |
|---|---|
| 1 | The list, for both languages; known links and links asked about the flight itself; MEDG and SSMSBN; the five answers; every golden answer and shipped model compared, old and new; MEBN Learning's exported models |
| 2 | The helper for searched links; random models against a calculation without MEBN, some with unknown links; the measurements again; the guide and the release notes in English and Portuguese |

- **Both go in after MEBN 1.27.0 has its own branch,** because that version keeps today's answers.
- **MEBN 2.0 waits for both.** Between them, searched links would still follow the old rule.

The trial is a patch, kept outside the repository. It isn't a start for the build.
