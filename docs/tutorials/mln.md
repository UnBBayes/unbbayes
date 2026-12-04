# Try Markov logic networks

A Markov logic network (MLN) is a set of logic formulas, each with a weight: the higher the weight, the less
likely a world that breaks the formula. The MLN plug-in opens such a network, with its evidence and its
questions, in a window of UnBBayes, and runs [Tuffy](http://i.stanford.edu/hazy/tuffy/) on it. Here you load
the classic *smokers* example and look at its predicates, formulas and evidence. It takes about five minutes.

*Em português: [Experimentar redes lógicas de Markov](../pt/mln.md).
Without the editor, from Java code: [Read a Markov logic network with the API](mln-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md).

!!! warning "Experimental"
    The MLN plug-in is experimental: it works only in part, and its window is in English only. Inference
    (**Infer**) needs a PostgreSQL database server, which this page does not cover; see
    [Known issues](#known-issues).

<!-- tutorial-test: unbbayes.docs.MlnPageTest -->
<!-- The test loads the same three files into the MLN window's panel, reads the tree it builds, and checks the
     branches, predicates and formulas tables of this page and of docs/pt/mln.md (#503, #443). -->

!!! success "Checked by a test"
    The predicates, formulas, weights and counts on this page are read from the example on each build by
    [`MlnPageTest`](../../modules/unbbayes.prs.mln/src/test/java/unbbayes/docs/MlnPageTest.java), the way the
    MLN window reads them, so the numbers you see are the ones UnBBayes shows. See [Tutorials](index.md) for the
    others.

## Install the MLN plug-in

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.prs.mln-<version>-dist.zip` and unzip it into the `plugins/` folder of your UnBBayes folder. Start
UnBBayes from its folder (`cd` into it, then `./unbbayes.sh`, or `unbbayes.bat` on Windows; see
[Known issues](#known-issues)). The **Tools** menu now has **MLN**.

## The example

The plug-in folder has examples in `samples/` (`plugins/unbbayes.prs.mln-<version>/samples/` in your UnBBayes
folder, [`modules/unbbayes.prs.mln/samples/`](../../modules/unbbayes.prs.mln/samples/) in the source code).
This page uses `samples/smoke`, three text files:

- `prog.mln`, the program: the predicates and the weighted formulas. *Smoking causes cancer* and *friends
  smoke alike* are written as clauses, where `!` is *not* and `v` is *or*: `!Smokes(a1) v Cancer(a1)` reads
  "a1 doesn't smoke, or a1 has cancer".
- `evidence.db`, what is known: who is friends with whom, and who smokes.
- `query.db`, the question: `Smokes`, for the people whose smoking is unknown.

## 1. Open the MLN window

Choose **Tools > MLN**. The **Tuffy-UnBBayes** window opens: on the left, the files and a tree of what they
hold; on the right, the inference type, the **Infer** button and three tabs, **Inference**, **MLN** (the
program's text) and **Parameters** (Tuffy's settings).

![The empty Tuffy-UnBBayes window: MLN File, Evidency File and Query File, each with Load and Save buttons; Inference Type Dual and a disabled Infer button](../assets/tutorials/mln/light/01-window.png#only-light)
![The empty Tuffy-UnBBayes window: MLN File, Evidency File and Query File, each with Load and Save buttons; Inference Type Dual and a disabled Infer button](../assets/tutorials/mln/dark/01-window.png#only-dark)

## 2. Load the example

1. Next to **MLN File**, click **Load** and open `samples/smoke/prog.mln`.
2. Next to **Evidency File** ([#512](https://github.com/UnBBayes/unbbayes/issues/512)), click **Load** and open
   `samples/smoke/evidence.db`.
3. Next to **Query File**, click **Load** and open `samples/smoke/query.db`. **Infer** is now enabled.
4. The **tree2** tab on the left lists what the files hold. Double-click **Predicates**, **Formulas** and
   **Evidences** to open them. Click the **MLN** tab on the right to see the program's text.

![The smoke example loaded: the tree lists 3 predicates, 3 formulas and 8 pieces of evidence; the MLN tab shows prog.mln](../assets/tutorials/mln/light/02-loaded.png#only-light)
![The smoke example loaded: the tree lists 3 predicates, 3 formulas and 8 pieces of evidence; the MLN tab shows prog.mln](../assets/tutorials/mln/dark/02-loaded.png#only-dark)

| Branch | Items |
|---|---|
| Predicates | 3 |
| Formulas | 3 |
| Evidences | 8 |

The predicates, each with the type of its arguments. A `*` marks a *closed-world* predicate: what the
evidence doesn't say is false.

| Predicate | In this example |
|---|---|
| `*Friends(person, person)` | evidence only: who is friends with whom |
| `Smokes(person)` | known for some people, asked for the others |
| `Cancer(person)` | not in the evidence |

The formulas, with their weights:

| Weight | Formula | Meaning |
|---|---|---|
| 0.5 | `!Smokes(a1) v Cancer(a1)` | smoking causes cancer |
| 0.4 | `!Friends(a1,a2) v !Smokes(a1) v Smokes(a2)` | a friend of a smoker smokes |
| 0.4 | `!Friends(a1,a2) v !Smokes(a2) v Smokes(a1)` | and the other way round |

The evidence says that Anna is friends with Bob, Edward and Frank, Edward with Frank, and Gary with Helen but not
with Frank; Anna and Edward smoke. The question is whether the others smoke: Bob and Frank are friends of
smokers, Gary and Helen are not, and the formulas weigh that.

## 3. Infer (needs PostgreSQL)

**Infer** runs Tuffy with the **Inference Type** chosen above it (*Dual*, *Marginal* or *MAP Inference*), and
the answer appears in the **Inference** tab. Tuffy keeps its work in a PostgreSQL database, set in
`plugins/unbbayes.prs.mln-<version>/configuration.properties` (`jdbc`, `user`, `password`). Without a
PostgreSQL server, **Infer** only shows an error:

![After Infer without a database server: the error "Connection to the database fail! Verify the configuration.properties file."](../assets/tutorials/mln/light/03-infer.png#only-light)
![After Infer without a database server: the error "Connection to the database fail! Verify the configuration.properties file."](../assets/tutorials/mln/dark/03-infer.png#only-dark)

This page stops here: inference is not tested yet ([#511](https://github.com/UnBBayes/unbbayes/issues/511)).

## Known issues

- [#511](https://github.com/UnBBayes/unbbayes/issues/511): **Infer** needs a PostgreSQL server, and neither the
  window nor the plug-in says so; without one, the error above.
- [#509](https://github.com/UnBBayes/unbbayes/issues/509): unless UnBBayes is started from its own folder,
  **Tools > MLN** first shows *MLN Plugin Directory not found! Can't find parameters.txt file.* Click **OK**:
  the window still opens, but its **Parameters** tab is empty.
- [#512](https://github.com/UnBBayes/unbbayes/issues/512): the window is in English in every language, with
  typos (*Evidency*) and unclear names (the tabs **tree** and **tree2**; only **tree2** lists anything).
- [#318](https://github.com/UnBBayes/unbbayes/issues/318): `configuration.properties` ships with a database
  password; change it to your own.

## Next steps

- [Read a Markov logic network with the API](mln-api.md): parse the same program from Java code.
- The other examples in `samples/` (`cse`, `ie`, `class`; see `samples/USAGE.txt`) are larger MLNs from the
  Alchemy project.
