# Conditions over two variables in a MEBN table

**Status:** Agreed with the Research lead and the Uber TL, both parts are built and in review — **Issue:** [#4192](https://github.com/UnBBayes/unbbayes/issues/4192), for MEBN 2.0 — **Updated:** 2026-12-28 —
**Owner:** MEBN team · implementer 1

**Context.** A table can ask about two things at once: *is there a flight and a crew where the flight is loaded and the crew is senior?* MEBN tries
every flight with every crew, even if the model says which crew belongs to which flight. The Research lead decided that only the combinations that
meet the model's conditions count. This note says how to build that, and what it costs.

**In short**

- **MEBN already knows the combinations.** It works them out to find a node's parents, and then drops them. The table should get them too.
- **With known links, no table changes its size,** and the extra time is too small to notice.
- **With unknown links, one new kind of helper node is needed.** In the example, the tables get smaller than today. They can get larger if a parent has
  many states, or if a script also asks about crews alone: then 3 flights fit in 2 GB of memory, and 4 need 3 GB (section 3).
- **Some scripts keep a warning** if links are unknown: those that compare the name of a crew, for example (section 1).
- **30 or 100 flights stay too many,** as today. This change neither causes that nor repairs it.
- **Two pull requests.**
- **Two cases that the decision left open** are settled in section 5.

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

For this script, the table needn't know *which* crew it is, only whether that crew is senior. D7 then reads: *the table depends on which combinations
count, and on the values of their parents.* The helper follows with certainty from its own parents, so it changes no probability, as in D6.

**When this helper may be used.** Some scripts do need the name of the crew. Then the helper doesn't say enough, and the answer would be wrong without a
message. The rule is asked of **each set, together with the sets inside it,** and not of the whole script. A `where` counts as a part of its set.

- **All of it has one variable:** it uses today's helpers, as before. They know each crew by name, so comparing a name is fine.
- **No unknown link says who belongs to whom:** it uses today's helpers too. This is so if each unknown condition names only one variable, apart
  from the airport asked about, and that variable is in the set. Conditions that have nothing to do with the set's variables don't matter.
- **Otherwise,** it uses the new helper if all four of these hold. If not, it gets today's warning.
    1. **Exactly one of the variables is searched,** here `f`.
    2. **The searched variable belongs to the outermost set.** A set over the crew with the flight inside it asks which flights share a crew, and
       the new helpers don't say that.
    3. **A found variable, here `c`, is never compared:** not with an entity, not with another variable, and not with the value of a parent.
       Comparing the searched one, as in `f = F1`, is fine, because each flight has its own helper.
    4. **The set doesn't use the value of a number,** as `mean` over the crew's hours does. This is today's limit too
       ([design for unknown links](mebn-unknown-links.md)).

**Added in the build: a parent with all variables of the set.** If none of the above applies, but one parent has all variables of the set and of the sets inside
it, such as `Trained(c, f)`, the set uses today's helpers. A crew and a flight count exactly if that parent counts for them, so nothing is missing, not even for
scripts that compare names or count a shared crew. The Uber TL agreed on 28 December 2026.

- **The helper of that parent decides,** also if the script never uses the parent. A parent with a variable outside the set doesn't decide.
- **The value of a number still gets today's warning.**
- **If a script needs today's helper of that parent anyway,** because of `parent_count` or another set, the set uses only today's helpers. Both kinds would make the
  table larger and say nothing more.
- **The same parent under two names,** such as `Knows(x, y)` and `Knows(y, x)`: its helper says under which names it counts, so each pair is told apart.

The shipped example `CGU/Licitacao.ubf` has such a set. A question about it needs this case.

**A refused set can also stop the question.** Without the search, a condition that only tests what others found must be observed, as in
[the design for unknown links](mebn-unknown-links.md). The message then names the missing finding, and says what helps in the script.

A script with both kinds of set gets both kinds of helper. So does a script with a set of the new kind and `parent_count`: that is the number of
parents, and only today's helpers say whether two flights have the same crew.

| Condition | If `Team(f)` is unknown |
|---|---|
| `any { f, c : Loaded(f) and Senior(c) }`, also with `all` or `count` | the new helper |
| `sum`, `mean`, `min` or `max` over flight and crew that uses the value of a number, such as `mean { f, c where Loaded(f) : Hours(c) }` | today's warning: a helper has states, not values |
| `any { f : Loaded(f) and any { c : Senior(c) } }` | the new helper: the flight is in the outermost set |
| `count { f : Loaded(f) }`, `count { c : Senior(c) }` | today's helpers |
| `any { c : c = C1 and Senior(c) }` | today's helpers: it has one variable |
| `any { f, c : Loaded(f) and Senior(c) }` and, elsewhere in the script, `any { c : c = C1 and Senior(c) }` | both kinds of helper |
| `any { f, c : … }` and `parent_count` in the same script | both kinds of helper |
| `count { c : Senior(c) and any { f : Loaded(f) } }` | today's warning: two flights can have the same crew, which counts once |
| `any { c : count { f : Loaded(f) } >= 2 }`, `any { c : all { f : Loaded(f) } }` | today's warning, for the same reason |
| `any { c : Senior(c) and any { f : Loaded(f) } }` | today's warning, although the helper would do; written with the flight first, it works |
| `any { f, c : Loaded(f) and c = C1 }` | today's warning |
| `any { f : Loaded(f) and count { c : c != C1 } >= 1 }` | today's warning |
| `any { f, f2 : … }` with the same crew for both flights | today's warning |
| A set over crew and city, without the flight | today's warning: two flights can have the same pair, which counts once |

If only `Goal(f)` is unknown, all of these use today's helpers and get no warning. The same holds with the links `a = Goal(f)` and `a = Base(c)`, even if
both are unknown. In neither case does an unknown link say who belongs to whom.

**How the rule was checked.** A small script went through every case of these conditions, with 2 and with 3 flights and crews: do the same states of
the helpers always give the same answer? They do wherever the table says *the new helper* or *both kinds*, and they don't for the three sets that count
a shared crew. A condition on a variable outside the set needs care: with `p = Plan(f)` and `p = Shift(c)`, both known, and an unknown condition on
`p` alone, today's helpers aren't enough. That is why the variable has to be in the set.

*Today's warning* means that the entities behind the unknown link are left out, and the user is told, or that the question stops as above. The refused rows hold
for a table without a parent that has all variables of the set. The names of the crews could be put into the
helper later ([#4339](https://github.com/UnBBayes/unbbayes/issues/4339)). That would also help the sets over a shared crew. Some models that get an answer today, by the old rule, will get this warning.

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
| 6 | 93,312 | 8,192 | 262,144 | left out | 31,250 | 1,000,000 |
| 7 | left out | 32,768 | 2,097,152 | left out | 156,250 | 10,000,000 |

The new sizes were run with the finished code and 2 GB of memory. **All twelve give the exact answer** to six decimals. If only `Goal` is unknown, nothing
changes: up to 5 flights, with the same tables.

**Where it does get larger.** If a script asks about flight and crew together *and* about crews alone, such as `count { c : Senior(c) }`, or uses `parent_count`, it needs the new helpers
and today's. With `Goal` and `Team` unknown:

| Flights | Table today | New | Largest today | Largest, new | Memory |
|---:|---:|---:|---:|---:|---|
| 3 | 1,458 | 6,750 | 17,496 | 233,280 | 2 GB is enough |
| 4 | 13,122 | 101,250 | 995,328 | 26,542,080 | left out with 2 GB, runs with 3 GB |
| 5 | left out | left out | | | left out also with 30 GB |

**So 4 flights fitted in 2 GB before and don't now.** They gave 0.443 where 0.374 is right, so the Uber TL accepted this: a refusal with a warning is better than a
wrong number. With 2 GB, knowing the airport of one flight or the crews of two is enough to get an answer.
A smaller calculation is [#4374](https://github.com/UnBBayes/unbbayes/issues/4374), for after MEBN 2.0.

**More parents, or more states, make the helper larger,** because it has a state for each combination of its parents' values. So *smaller than today* isn't a
general promise. Run with 2 GB of memory, with `Goal` and `Team` unknown:

| Parents | Flights | Table today | New | Largest |
|---|---:|---:|---:|---:|
| `Loaded(f)` and a rank of the crew with five states | 3 | 11,664 | 2,662 | 166,375 |
| | 4 | 209,952 | 29,282 | 9,150,625 |
| Three parents: `Loaded(f)`, `Urgent(f)`, `Senior(c)` | 3 | 39,366 | 1,458 | 5,832 |
| | 4 | 1,062,882: too large | 13,122 | 104,976 |

With the rank, 4 flights still fit, as they do today. 5 are left out, also with 4 GB.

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

**To watch in the build:**
- `CARDINALITY(f.c)` in the old language, and `sum`, `mean`, `min` and `max` over a set in LPD 2, use the same list.
- A set warns today when it leaves out a combination because a parent is missing. A pair that the conditions exclude is left out rightly and gets no warning.
- MEBN keeps `f1` in its list where the model says `F1`. The first trial of the old language therefore rejected every pair, without a message.
- MEBN leaves out an unknown link if it doesn't change *which parents count*. It has to stay if it changes *who belongs to whom*.
- Decision graphs (MEDG) and SSMSBN translate the network with their own code. Each needs the list, and a test.

## 5. Two cases that the decision left open

The Research lead agreed to both on 28 December 2026.

**A set inside a set.** These two mean the same:

```text
any { f, c : Loaded(f) and Senior(c) }
any { f : Loaded(f) and any { c : Senior(c) } }
```

The inner set takes only what fits the entities of *all* sets around it. So `count { f : count { c : Senior(c) } >= 2 }` counts the flights that have two
senior crews of their own. Today the inner set takes all crews. This replaces rule 4 of the decision for inner sets.

**A `let` is worked out where it stands.** `let n = count { c : Senior(c) };` counts all crews, also when a set uses `n`. So moving a count from a `let` into a
set can change the answer. The guide has to say so.

**A variable that no parent has.** If `Loaded(f)` isn't a parent, `count { f, c : Senior(c) }` is 0 today, because MEBN finds no flights. It stays 0, so the
new rule only takes combinations away and never adds any. But nobody expects `any { f, c : Senior(c) }` to be false with a senior crew there, so
**checking the script gives a warning:** no parent has `f`, so the set is always empty; leave `f` out, or add a parent that has it.

## 6. The work

| Pull request | What |
|---|---|
| 1 | The list, for both languages; known links and links asked about the flight itself; sets inside sets; the warning for a variable that no parent has; the same numbers and warnings as before for a script whose sets all have one variable, with none inside another; MEDG and SSMSBN; the five answers; every golden answer and shipped model compared, old and new; MEBN Learning's exported models |
| 2 | The helper for searched links, and the rule for when it may be used; random models against a calculation without MEBN, some with unknown links, some with scripts that compare names, with sets in both orders (flight first, crew first), `parent_count`, and `sum`, `mean`, `min` and `max`, which have to give the warning when they use the value of a number; each row of the table in section 1; every size of section 3 run, also those that are only calculated here; the guide and the release notes in English and Portuguese |

- **Both go in after MEBN 1.27.0 has its own branch,** because that version keeps today's answers.
- **The Research lead checks** the golden answers that change, before each merge.
- **MEBN 2.0 waits for both,** also its release candidate. Between them, searched links would still follow the old rule.
- **If a size turns out to hold fewer flights than section 3 says,** it goes back to the Uber TL.
- **The release notes** say which scripts change their answer, which ones now get the warning and what helps, and how to write the old meaning.

The trial is a patch, kept outside the repository. It isn't a start for the build.
