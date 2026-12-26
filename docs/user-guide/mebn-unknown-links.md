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

## When something is left out

Some conditions would have to *search* for links. An airport is busy if any of its flights is large: which flights go there? MEBN finds the
flights with a finding for `Goal`, and **still leaves out the others**
([#4183](https://github.com/UnBBayes/unbbayes/issues/4183)). A message says so:

> MEBN left 2 entities out (F1, F2), because nobody knows Goal for them.
>
> The answer can be wrong. If you know more, enter it as a finding.

The message is careful: sometimes the answer is right all the same. In the [Star Trek example](../tutorials/mebn.md) it comes with the first question, because
the situation doesn't say in which zone our own ship ST0 is. That answer is right.

## Other limits

- **Too many possible values.** The table of a node that reads the link doubles with each airport. With 8 GB of memory, 16 airports work, and
  with more MEBN stops at once and says how large the table would be.
- **A circle.** If the link's possible values would make a node depend on itself, MEBN stops and names the link.
- **MEDG** (decision models) still gives the old answer, without a message
  ([#4193](https://github.com/UnBBayes/unbbayes/issues/4193)).
- **Two older algorithms**, `BayesBallSSBNGenerator` and `ExplosiveSSBNGenerator`, which only programs can use, stop and name the link.
