# Try Markov logic networks

A Markov logic network (MLN) is a set of logic formulas, each with a weight: the higher the weight, the less
likely a world that breaks the formula. The MLN plug-in opens such a network, with its evidence and its
questions, in a window of UnBBayes, and runs [Tuffy](http://i.stanford.edu/hazy/tuffy/) on it. Here you load
the classic *smokers* example, look at its predicates, formulas and evidence, set up the PostgreSQL database that
Tuffy needs, run inference and compare Tuffy's answers with exact ones. Loading takes about five minutes; setting up
PostgreSQL the first time, about fifteen.

*Em português: [Experimentar redes lógicas de Markov](../pt/mln.md).
Without the editor, from Java code: [Read a Markov logic network with the API](mln-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md).

!!! warning "Experimental"
    The MLN plug-in is experimental: it works only in part, and its window is in English only. Inference
    (**Infer**) needs a PostgreSQL database server ([step 3](#3-set-up-postgresql-once)), and Tuffy's answers are
    rough estimates that change from run to run ([step 5](#5-check-the-answers)); see
    [Known issues](#known-issues).

<!-- tutorial-test: unbbayes.docs.MlnPageTest -->
<!-- The test loads the same three files into the MLN window's panel, reads the tree it builds, and checks the
     branches, predicates and formulas tables of this page and of docs/pt/mln.md (#503, #443). -->

!!! success "Checked by a test"
    The predicates, formulas, weights and counts on this page are read from the example on each build by
    [`MlnPageTest`](../../modules/unbbayes.prs.mln/src/test/java/unbbayes/docs/MlnPageTest.java), the way the
    MLN window reads them, so the numbers you see are the ones UnBBayes shows. The exact probabilities of step 5
    are computed by the same test, and Tuffy's numbers are checked against ten recorded **Infer** runs
    ([`mln-smoke-infer-runs.txt`](../../modules/unbbayes.prs.mln/src/test/resources/unbbayes/docs/mln-smoke-infer-runs.txt)),
    so the build needs no database. See [Tutorials](index.md) for the others.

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

## 3. Set up PostgreSQL (once)

**Infer** runs Tuffy, which keeps its work in a PostgreSQL database. Without a server, **Infer** only says so,
with the address it tried and the settings file to change:

![After Infer without a database server: "MLN: no database. Infer runs Tuffy, which needs a PostgreSQL database server. Could not connect to jdbc:postgresql://localhost:5432/tuffydb as user tuffer: Connection refused", the settings file, and a tip to use the per-user file](../assets/tutorials/mln/light/03-no-database.png#only-light)
![After Infer without a database server: "MLN: no database. Infer runs Tuffy, which needs a PostgreSQL database server. Could not connect to jdbc:postgresql://localhost:5432/tuffydb as user tuffer: Connection refused", the settings file, and a tip to use the per-user file](../assets/tutorials/mln/dark/03-no-database.png#only-dark)

Set up a server on your own computer, for Tuffy only. These commands were tested on macOS with
[Homebrew](https://brew.sh) and PostgreSQL 17; on Linux, install PostgreSQL from your distribution and run the
same `initdb`, `pg_ctl` and `psql` commands. The data folder here is `~/tuffy-db`; any empty folder will do.

```sh
brew install postgresql@17
export PATH="$(brew --prefix postgresql@17)/bin:$PATH"
export LC_ALL=en_US.UTF-8   # on macOS the server doesn't start without a locale

# a new database cluster: your own user logs in on this computer, others need a password
initdb -D ~/tuffy-db --auth-local=peer --auth-host=md5
pg_ctl -D ~/tuffy-db -l ~/tuffy-db/server.log start

# Tuffy's user and database; choose your own password
psql -d postgres -c "SET password_encryption = 'md5'" \
    -c "CREATE ROLE tuffer LOGIN SUPERUSER PASSWORD 'choose-a-password'" \
    -c "CREATE DATABASE tuffydb OWNER tuffer"
```

Why these settings:

- **md5 passwords.** The plug-in ships an old PostgreSQL driver that can't log in with the newer
  `scram-sha-256` passwords, PostgreSQL's default ([#653](https://github.com/UnBBayes/unbbayes/issues/653)), so
  the password is stored as md5 and `--auth-host=md5` asks for it that way.
- **SUPERUSER.** Tuffy creates functions in the C language in its database, which only a superuser may do. The
  server listens on your own computer only (`localhost`, PostgreSQL's default).
- **PostgreSQL 14 or later** needs MLN plug-in 1.0.5 or later ([#652](https://github.com/UnBBayes/unbbayes/issues/652)).

Then tell the plug-in where the server is. Create the file `.unbbayes/mln.properties` in your home folder
(`~/.unbbayes/mln.properties`), with the password you chose:

```properties
jdbc=jdbc:postgresql://localhost:5432/tuffydb
user=tuffer
password=choose-a-password
```

The plug-in reads this file first. Without it, it reads `configuration.properties` in its own folder
(`plugins/unbbayes.prs.mln-<version>/`), which comes without a password; keeping yours in your home folder keeps
it out of the plug-in folder ([#318](https://github.com/UnBBayes/unbbayes/issues/318)).

When you are done, stop the server with `pg_ctl -D ~/tuffy-db stop`. To start it again later:

```sh
export PATH="$(brew --prefix postgresql@17)/bin:$PATH"
LC_ALL=en_US.UTF-8 pg_ctl -D ~/tuffy-db -l ~/tuffy-db/server.log start
```

## 4. Infer

Keep **Inference Type** at **Dual** and click **Infer**. Tuffy runs twice and the **Inference** tab shows both
answers:

- **MAP Inference**: the *most likely world*, the true atoms of the one assignment that satisfies the most formula
  weight. Here: Anna, Bob, Edward and Frank smoke.
- **Marginal**: for each person in question, the probability that they smoke, estimated from samples (Tuffy's
  MC-SAT, 20 samples by default).

![After Infer with a server: the Inference tab shows MAP Inference with Smokes for Anna, Bob, Edward and Frank, and Marginal with one estimate for Frank and one for Bob](../assets/tutorials/mln/light/04-infer.png#only-light)
![After Infer with a server: the Inference tab shows MAP Inference with Smokes for Anna, Bob, Edward and Frank, and Marginal with one estimate for Frank and one for Bob](../assets/tutorials/mln/dark/04-infer.png#only-dark)

Click **Infer** again and the marginals change: Tuffy samples, with no fixed seed. Gary and Helen are not
listed: Tuffy only works on atoms that some formula could make true, and with no smoker among their friends it
leaves both as non-smokers ([#663](https://github.com/UnBBayes/unbbayes/issues/663)).

## 5. Check the answers

This example is small enough to compute exactly: with Anna and Edward known to smoke and `Friends` known, there
are 10 unknown atoms (`Smokes` of four people, `Cancer` of all six), so 1,024 possible worlds. Each world's weight
is *e* raised to the sum of the weights of the formulas it satisfies, and a probability is the weight of the
worlds where something holds over the weight of all worlds. The test of this page does this sum.

The most likely world, and how many of ten recorded **Infer** runs agree with it:

| Person | Most likely world | Infer runs that agree (of 10) |
|---|---|---|
| Anna | smokes (evidence) | 10 |
| Bob | smokes | 9 |
| Edward | smokes (evidence) | 10 |
| Frank | smokes | 10 |
| Gary | doesn't smoke | 10 |
| Helen | doesn't smoke | 10 |

The probability that each person in question smokes, exactly and in those ten runs:

| Person | Exact | Tuffy, lowest | Tuffy, highest |
|---|---|---|---|
| Bob | 54.51 % | 30 % | 65 % |
| Frank | 64.13 % | 40 % | 85 % |
| Gary | 43.48 % | not listed | not listed |
| Helen | 43.48 % | not listed | not listed |

So the MAP answer is right in most runs, and Tuffy's marginals are in the right order (Frank, with two smoking
friends, above Bob, with one), but each run is only a rough estimate: 20 samples can't do better than about ±20
points. More samples don't remove the gap either: Tuffy's sampler is only close to exact
([#663](https://github.com/UnBBayes/unbbayes/issues/663)). Gary and Helen, friends of each other but of no
smoker, are a little less likely to smoke than not (43.48 %): a smoker breaks *smoking causes cancer* unless they
also have cancer, so smoking costs weight.

## Known issues

- [#663](https://github.com/UnBBayes/unbbayes/issues/663): Tuffy's answers are rough: marginals change with each
  run and stay off the exact values even with many samples; the MAP answer misses Bob in about one run of eight;
  people no formula touches are not listed.
- [#653](https://github.com/UnBBayes/unbbayes/issues/653): the plug-in's PostgreSQL driver can't use
  `scram-sha-256` passwords, hence md5 in step 3.
- [#654](https://github.com/UnBBayes/unbbayes/issues/654): if Tuffy fails (for example a formula that uses an
  undeclared predicate), UnBBayes closes. Save your other work before **Infer**.
- [#509](https://github.com/UnBBayes/unbbayes/issues/509): unless UnBBayes is started from its own folder,
  **Tools > MLN** first shows *MLN Plugin Directory not found! Can't find parameters.txt file.* Click **OK**:
  the window still opens, but its **Parameters** tab is empty.
- [#512](https://github.com/UnBBayes/unbbayes/issues/512): the window is in English in every language, with
  typos (*Evidency*) and unclear names (the tabs **tree** and **tree2**; only **tree2** lists anything).
- [#318](https://github.com/UnBBayes/unbbayes/issues/318): older versions of the plug-in shipped
  `configuration.properties` with a database password; keep yours in `~/.unbbayes/mln.properties`.

## Next steps

- [Read a Markov logic network with the API](mln-api.md): parse the same program from Java code.
- The other examples in `samples/` (`cse`, `ie`, `class`; see `samples/USAGE.txt`) are larger MLNs from the
  Alchemy project.
