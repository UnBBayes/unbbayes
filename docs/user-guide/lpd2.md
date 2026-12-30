# MEBN tables in LPD 2: count and compare the parents

The probability table of a resident node is a script, called an **LPD** (local probability distribution). From MEBN 1.25.0 you can
write it in **LPD 2**, a new version of the language. It can count parents, compare counts, and say exactly which parent it means.

*Em português: [Tabelas MEBN em LPD 2: conte e compare os pais](../pt/lpd2.md).*

<!-- tutorial-test: unbbayes.docs.Lpd2PageTest -->

!!! success "Checked by a test"
    Every script on this page is compiled for the example model on each build, by
    [`Lpd2PageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/Lpd2PageTest.java).

**Your old scripts don't change.** A script is in LPD 2 only if its first word is `lpd2`. All others keep their meaning, and one model
can have both.

To try it, follow [step 9 of the MEBN tutorial](../tutorials/mebn.md#9-count-the-parents-in-a-table). The examples here are for the
same node, **DangerToSelf(s, t)**: how much danger our starship *s* is in at time *t*. Its states are `Un` (unacceptable), `Hi`,
`Medium` and `Low`. Its parents are **HarmPotential(st, t)** and **OperatorSpecies(st)** of every other starship *st*.

## A first script

```lpd
lpd2
// Two or more starships that can harm us are worse than one.
let harmful = count { st : HarmPotential(st, t) };
case {
  harmful >= 2 -> { Un: 0.8, Hi: 0.2 };
  harmful = 1 -> { Un: 0.3, Hi: 0.3, rest };
  else -> Low
}
```

- **`let`** gives a name to a number, and ends with `;`.
- **`count { st : … }`** is the number of starships for which the condition is true.
- **`case`** tries its conditions from top to bottom and uses the first one that is true. `else` is required.
- **`{ Un: 0.8, … }`** gives the probabilities. A state that you leave out gets 0.
- **`rest`** gives what is left to the other states, in equal shares. Here `Medium` and `Low` get 0.2 each.
- **`Low`** alone means that `Low` has probability 1.
- **`//`** starts a comment.

To write it, click **Edit Table** in the panel of the resident node:

![The table editor of DangerToSelf with the script in LPD 2: the nodes on the left, the script on the right, and Save, Compile and Exit below](../assets/tutorials/mebn-lpd2/light/01-script.png#only-light)
![The table editor of DangerToSelf with the script in LPD 2: the nodes on the left, the script on the right, and Save, Compile and Exit below](../assets/tutorials/mebn-lpd2/dark/01-script.png#only-dark)

**Compile** checks the script. If there is a mistake, the message gives its line and column, and the mistake is selected in the script.
Here `HarmPotential` is misspelt, so the message also lists the parents that you can use:

![The message "Errors in the script: 1": line 3, column 28, 'HarmPotentail' is not a parent of 'DangerToSelf' or a function; HarmPotentail is selected in the script](../assets/tutorials/mebn-lpd2/light/02-error.png#only-light)
![The message "Errors in the script: 1": line 3, column 28, 'HarmPotentail' is not a parent of 'DangerToSelf' or a function; HarmPotentail is selected in the script](../assets/tutorials/mebn-lpd2/dark/02-error.png#only-dark)

## Conditions

| You write | It is true when |
|---|---|
| `any { st : C }` | C is true for at least one starship |
| `all { st : C }` | C is true for every starship |
| `any { st where D : C }` | C is true for at least one of the starships for which D is true |
| `count { st : C } >= 2` | C is true for two starships or more |
| `any { st }` | some starship has a parent in the network |
| `not C`, `C and D`, `C or D` | as you read them; use parentheses when you mix `and` and `or` |

A condition compares with `=`, `!=`, `<`, `<=`, `>` or `>=`. A parent has its arguments, as in `OperatorSpecies(st) = Klingon`.
For a parent that is true or false, its name is enough: `HarmPotential(st, t)`.

Both conditions here are about the same starship, because they are in the same set:

```lpd
lpd2
case {
  any { st : OperatorSpecies(st) = Klingon and HarmPotential(st, t) } -> { Un: 0.6, Hi: 0.4 };
  any { st } and all { st : OperatorSpecies(st) = Friend } -> Low;
  else -> { rest }
}
```

**`all` is also true when there is nothing to check.** Without `any { st }`, the second line would also be true with no starship at
all. When this happens, a message says so with the answer.

### Two things at once: a flight and its crew

A set can have two variables. Say a node **Busy(a)**, about an airport, has the parents **Loaded(f)** of the flights and **Senior(c)** of
the crews, and its MFrag has the conditions `a = Goal(f)` and `c = Team(f)`.

**From MEBN 2.0, only the flights and crews that belong together count.** The conditions of the MFrag say which crew each flight has:

| Condition | It is true if |
|---|---|
| `any { f, c : Loaded(f) and Senior(c) }` | a loaded flight has a senior crew |
| `any { f : Loaded(f) and any { c : Senior(c) } }` | the same: a set inside another takes only what fits the set around it |
| `any { f : Loaded(f) } and any { c : Senior(c) }` | some flight is loaded, and some crew is senior, perhaps that of another flight |
| `any { f, x in Crew : Loaded(f) and Senior(x) }` | the same as the line above: `x` is a new variable, so no condition is about it |

- **Before MEBN 2.0,** the first two lines took every flight with every crew, so they meant the same as the last two. The answer of a model
  with such a script can change. To keep the old meaning, write it as in the third or the fourth line.
- **The old language changes in the same way:** `if any f.c have ( … )` and `CARDINALITY(f.c)`.
- **A set with one variable counts each entity once:** a crew of two flights is one crew in `count { c : Senior(c) }`. In
  `count { f, c : Senior(c) }` it counts twice, once with each flight.
- **A `let` is worked out where it stands.** `let n = count { c : Senior(c) };` counts all the crews, also when a set of flights uses `n`. To
  count the crews of each flight, write the `count` inside the set.
- **If no parent has a variable of the set,** the set is always empty, and **Compile** warns you. With only Senior(c) as a parent,
  `any { f, c : Senior(c) }` is never true. Leave `f` out.

## Numbers

Use `+`, `-`, `*`, `/`, parentheses and these functions: `min`, `max`, `abs`, `exp`, `log`, `sqrt`, `logistic` and `probit`.
`parent_count` is the number of parents that the node has in the network.

```lpd
lpd2
let n = count { st : OperatorSpecies(st) = Cardassian and HarmPotential(st, t) };
let un = 0.9 + min(0.1, 0.025 * n);
case {
  n >= 1 -> { Un: un, Hi: (1 - un) * 0.8, Medium: (1 - un) * 0.2 };
  else -> { Un: 0.1, rest }
}
```

**The numbers must add up to 1.** If they don't, there is an error with the line and the sum. Write `normalize` before the row when
you want UnBBayes to divide them by their sum:

```lpd
lpd2
normalize { Un: 1, Hi: 2, Medium: 3, Low: 4 }
```

## When something isn't there

UnBBayes builds a network for each question, so a parent or an entity can be missing in one question and there in the next.

| What is missing | What happens |
|---|---|
| A parent that a set names, for one starship | The set leaves that starship out, and a message names it |
| A parent that a condition outside a set names, such as `Alert(s)` | The condition isn't true, also with `not` or `or`, and there is a message |
| A parent that a number needs | The question stops with an error, unless a condition on that parent comes before |
| An entity in a condition, as in `Location(s) = L1` | Nothing is ever equal to it, and there is a message |
| An entity that a row gives a probability to | The question stops with an error |

The editor warns about an unknown entity when you click **Compile**, and suggests a similar name. You can write the script first and
load the knowledge base later.

A network can have hundreds of nodes with the same script. A message about the same line of it comes only once, with the names of the
first nodes and how many more there are. Messages about an unknown entity come first.

## From the old language

| Old | LPD 2 |
|---|---|
| `if any st have ( OperatorSpecies = Klingon )` | `any { st : OperatorSpecies(st) = Klingon }` in a `case` |
| `~`, `&`, `\|` | `not`, `and`, `or` |
| `[ Un = .9, Hi = .1 ]` | `{ Un: 0.9, Hi: 0.1 }` |
| `CARDINALITY(st)` | `count { … }` with the condition written in it |
| States that you leave out share what is left | They get 0, unless you write `rest` |
| Numbers that add up to more than 1 are scaled down without a message; less than 1 is an error | Both are errors, unless you write `normalize` |
| `if all` with nothing to check is false | `all` is true, and there is a message |

### A parent twice in one condition

In the old language, a condition reads a parent by its name, without saying which one. A starship can have the same parent twice, for
example from two input nodes, `T(s, x)` and `T(t, x)`, about one *x*. **From MEBN 2.0, within one condition a name stands for one and
the same parent,** and the condition is asked once for each:

| `if any x have (…)` | The parents | Result |
|---|---|---|
| `T = a \| T = b` | two `T`, both `a` | true, `CARDINALITY(x)` is 2 |
| `T = a & T = b` | two `T`, one `b` and one `a` | false: no parent is both |
| `T = a & U = c` | two `T`, `a` and `b`; one `U`, `c` | true, `CARDINALITY(x)` is 1 |

Before MEBN 2.0, the two `T` could be taken together in one match, so `&` could be true although neither parent made it true, and
`CARDINALITY` could be too large.

If **two different parents** are both there twice, such as `T` and `U` from `T(s, x)`, `T(t, x)`, `U(s, x)` and `U(t, x)`, nothing says
which `T` goes with which `U`. The question stops with a message that names both. Write that table in LPD 2, which names a parent with its
arguments, as in `any { x : T(s, x) = a and U(s, x) = c }`.

### Translate your scripts

UnBBayes can translate the old scripts of a model for you. It answers your questions with the old and the new scripts and compares the
tables. A script whose table would change stays as it is, and the report says why. Your model's file isn't changed: the translation
goes to a new file, and no file that is there is written over.

1. Write the questions in a file `call.json`, as for the [command line](../tutorials/mebn-api.md#headless-queries-in-a-few-lines):

    ```json
    {"queries": [{"node": "DangerToSelf", "arguments": ["ST4", "T0"]}]}
    ```

2. Run this with the jars of UnBBayes and of the MEBN plug-in:

    ```bash
    java -cp "<core and MEBN jars>" unbbayes.prs.mebn.ssbn.HeadlessMebnCli --model model.ubf --kb facts.plm --input call.json --to-lpd2 model-lpd2.ubf
    ```

    Leave out `--kb facts.plm` if the model has no knowledge base file.

3. Read the report. It has each script with:
    - `translated`: whether the new file has it in LPD 2. If not, `reason` says why. If the reason is an error of the translated
      script, that script follows it.
    - `tablesCompared`: how many of its tables were the same. With 0, none of your questions needed the script, so nothing was
      compared. Ask more questions.
    - `warnings`: what to look at.

**A warning says that a condition can give a different answer** when a parent isn't in the network. The old language takes only that
comparison as false, and the rest of the condition still decides. In LPD 2 the whole condition is false. It matters only with `~`, or
with `|` between different parents.

The Java class `Lpd2Translator` translates one script.

## What isn't possible yet

- `noisy_or` and `noisy_max`, for causes that act on their own.
- `mode` over a set.
- Before MEBN 1.26.0: `sum`, `mean`, `min` and `max` over a set (`min(a, b)` and `max(a, b)` work), and named distributions such as `bernoulli`.
- A table in LPD 2 for a node with the option that limits its number of parents, or for a utility node.
- Smaller tables for many parents: a [counting chain](../tutorials/mebn.md#6-another-ssbn-algorithm-gibbs-sampling) needs a script in the old language.

**Compile** says which part isn't possible yet and where it is.

## Next steps

- [A first MEBN model and query](../tutorials/mebn.md): the tutorial, with a table in LPD 2 in step 9.
- [Numbers in a MEBN model](mebn-numbers.md): tables of a temperature or an age, and tables that read one.
- [The design of LPD 2](../design/lpd2.md#part-b-the-language): the whole grammar and the reasons behind it.
- [LPD script](../wiki/unbbayes-mebn-lpd-script.md): the old language.
