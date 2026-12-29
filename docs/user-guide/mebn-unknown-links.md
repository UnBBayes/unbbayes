# When nobody knows a link in MEBN

In MEBN, a **link** is a node whose value is another entity: the destination of a flight, the town of a house, the zone of a starship.
A condition such as `a = Goal(f)` reads it. This page says what MEBN answers when no finding says what the link is.

*Em português: [Quando ninguém sabe uma ligação no MEBN](../pt/mebn-ligacoes-desconhecidas.md).*

<!-- tutorial-test: unbbayes.prs.mebn.ssbn.UnknownLinkFindingsTest -->

!!! success "Checked by a test"
    The answers 59 % and 45 % of the example are calculated again on each build by
    [`UnknownLinkFindingsTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/ssbn/UnknownLinkFindingsTest.java).

!!! note "From MEBN 1.26.0"
    Earlier versions gave wrong answers to such questions, without a message. If you saved any, ask them again.

## Every possible value counts

A flight F1 goes to airport A1 or A2, and nobody knows which. The table of `Goal` says A1 with 70 %. It is windy at A1 and calm at A2.
A flight is late with 80 % if it is windy at its destination, else with 10 %.

| `Goal(F1)` | Its probability | F1 is late | Together |
|---|---|---|---|
| A1 | 70 % | 80 % | 56 % |
| A2 | 30 % | 10 % | 3 % |
| **Answer** | | | **59 %** |

Findings count in both directions: if F1 is late, A1 becomes more likely. A finding with probabilities on the link counts too.

The answer comes with a message:

> Nobody knows Goal(F1), so every possible value counted.

If you know the link, enter it as a finding. The message is then gone.

## If the link has no table

**Each possible value then counts with the same chance.** That is an assumption, and the message says so. In the example, the answer
would be 45 %. If some values are more likely than others, give the link a table.

This is also so in a model from MEBN Learning, which doesn't learn how likely each town is for a house. In the data, a large town has more houses.

## If there is no link at all

A flight may have no destination, or a house may be in no town. **In 1.26.0 you can't tell MEBN that.** A link without a finding always means that
nobody knows it.

A model from MEBN Learning has no answer for such a row: it learned only from rows that have the link.

As a way around, add an entity that stands for *none*, and enter it as a finding. Then give it a very small probability in the link's
table, such as 0.000001: otherwise it also counts as a possible value of every unknown link, and other answers change. Don't use 0: MEBN can
then call the finding impossible.

## Links that are searched

An airport is busy if any of its flights is large. For that question MEBN must *search*: which flights go there? **A flight counts at each airport
where it could be,** with the probability that it goes there. This is also so if the flight has no table for its destination.

The network then has a small extra node for each such flight and airport. It says whether the flight counts there. UnBBayes doesn't list these nodes in the answer.

**If a flight goes nowhere,** leave it out of the entities, or use an entity that stands for *none*, as above. Otherwise it counts wherever it could be.

### When something is still left out

Sometimes the network with all possible flights is too large, or MEBN can't build it. MEBN then uses only the flights whose destination it knows, and a message says so:

> MEBN left 2 entities out (F1, F2), because nobody knows Goal for them.
>
> The answer can be wrong. If you know more, enter it as a finding.

This happens if:

- **the network would be too large,** because many flights have no known destination or there are many airports;
- **the script uses the value of a number** that belongs to such a flight, as in a sum of weights;
- **the search is inside *for all* or *exists*;**
- **the script asks about two things at once, such as a flight and its crew,** in one of the ways that the next section lists.

**How much is too large depends on the memory** that Java may use. The same question can have the warning on a small computer and a complete answer on a larger one.

### A flight and its crew

*From MEBN 2.0.* A table can ask about two things that a link connects: is there a flight that is loaded and whose crew is senior? If nobody knows who the
crew is, MEBN tries each possible crew for each flight, with its probability. With the condition `c = Team(f)`, these work:

```text
any { f, c : Loaded(f) and Senior(c) }
any { f : Loaded(f) and any { c : Senior(c) } }
count { c : Senior(c) } >= 2
```

If `Team(f)` is unknown, these get the message that entities were left out:

| The script | What helps |
|---|---|
| has the crew outside and the flight inside: `any { c : Senior(c) and any { f : Loaded(f) } }` | For `any`, write the flight first, as above |
| counts the crews that share something: `count { c : any { f : Loaded(f) } }` | Enter the crews as findings |
| compares the crew in a set with the flight: `any { f, c : Loaded(f) and c = C1 }` | Enter the crews as findings |
| uses the value of a number: `mean { f, c : Hours(c) }` | Enter the crews as findings |
| asks about two flights with the same crew | Enter the crews as findings |

In some models such a script stops the question instead: a condition then checks something about a flight that another condition already found, and nobody
observed it. The message names the missing finding and what helps in the script.

A set about the crews alone may compare them: `any { c : c = C1 and Senior(c) }` works. And if the table has a parent with both, such as `Trained(c, f)`, all of
these scripts work, except those of the last two rows.

**Asking about both in one script needs more memory.** If a script asks about flight and crew together and also about the crews alone, or uses `parent_count`,
fewer flights fit. In our test, with nobody knowing any airport or crew, 3 flights worked with 2 GB of memory and 4 with 3 GB. Without the second question,
7 flights worked with 2 GB. The test had two airports and as many crews as flights.

If you get the message for such a script, give Java more memory, or enter what you know as findings. In the test with 4 flights and 2 GB, it was enough to know the
airport of one flight, or the crews of two.

## Other conditions that nobody observed

A condition can also ask for something that is true or false, such as `¬ isClosed(a)`. If nobody observed it, there are two cases:

- **It is about the entity that you ask about, or about a flight that is known to be there.** For the entity itself, the condition counts as false, and the default distribution is used. For the
  flight, MEBN stops and says which finding is missing.
- **It is about a flight that only might be there.** The condition then counts as false for that flight.

## Other limits

- **Too many possible values.** The table of a node that reads the link doubles with each airport. With 8 GB of memory, 16 airports work, and
  with more MEBN stops at once and says how large the table would be.
- **A circle.** If the link's possible values would make a node depend on itself, MEBN stops and names the link.
- **MEDG** (decision models) uses the link's table too, and gives the same message. MEDG 0.1.3 and older stop with an error if a condition has to
  search for such a link, such as for all flights to one airport ([#4193](https://github.com/UnBBayes/unbbayes/issues/4193)).
- **Two older algorithms** stop and name the link: *Bayes-Ball Algorithm*, which you can choose in the MEBN options, and `ExplosiveSSBNGenerator`, which only programs can use.
  *Bayes-Ball Algorithm* can also give a wrong answer when all links are known. A warning says so with each answer ([#4204](https://github.com/UnBBayes/unbbayes/issues/4204)). Use the *Default Algorithm*.
