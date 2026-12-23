# Read a Markov logic network with the API

This is the part of [Try Markov logic networks](mln.md) that works without a database, from Java code: a
program that reads the same *smokers* program with Tuffy, the engine of the MLN plug-in, and lists its
predicates and weighted formulas.

*Em português: [Ler uma rede lógica de Markov com a API](../pt/mln-api.md).*

!!! warning "Experimental"
    The MLN plug-in is experimental. Loading evidence and running inference with Tuffy need a PostgreSQL
    database server ([set it up](mln.md#3-set-up-postgresql-once)). This page only parses the program, which
    works without one, so its check runs on every build; inference is shown in the
    [GUI tutorial](mln.md#4-infer).

<!-- api-tutorial: plugin=unbbayes.prs.mln main=ReadMln args=modules/unbbayes.prs.mln/samples/smoke/prog.mln -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MLN ZIP,
     runs it and compares its output with the Output block, on every build (#503, #443). -->

!!! success "Checked by a test"
    On each build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) installs the MLN
    plug-in's ZIP into a fresh UnBBayes download, compiles the program on this page against it, runs it and
    checks that it prints exactly the output shown here. See [Tutorials](index.md) for the others.

## What you need

- Java 21 and a JDK (`javac`).
- The UnBBayes download from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), unzipped:
  `unbbayes.jar` and the `lib/` folder.
- The MLN plug-in, `unbbayes.prs.mln-<version>-dist.zip` from the same release, unzipped into the `plugins/`
  folder ([Install the MLN plug-in](mln.md#install-the-mln-plug-in)). Its `lib/` folder has Tuffy,
  `tuffy-0.3.jar`, and its `samples/smoke/` folder the program, `prog.mln` (described in
  [The example](mln.md#the-example)).

## The program

Save it as `ReadMln.java` in your UnBBayes folder.

```java title="ReadMln.java"
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import tuffy.mln.Clause;
import tuffy.mln.Literal;
import tuffy.mln.MarkovLogicNetwork;
import tuffy.mln.Predicate;
import tuffy.mln.Term;
import tuffy.util.UIMan;

/** Reads a Markov logic network with Tuffy, the engine of the MLN plug-in, and lists its parts. */
public class ReadMln {

    public static void main(String[] args) throws Exception {
        // 1. Parse the program: the predicates and the weighted formulas (no database needed for this part)
        String program = args.length > 0 ? args[0] : "prog.mln";
        UIMan.setSilent(true); // Tuffy prints its progress otherwise
        MarkovLogicNetwork mln = new MarkovLogicNetwork();
        mln.loadProgramsButNotNormalizeClauses(new String[] { program });

        // 2. The predicates, with the types of their arguments; * marks a closed-world predicate
        System.out.println("Predicates:");
        for (Predicate predicate : mln.getAllPredOrderByName()) {
            List<String> types = new ArrayList<String>();
            for (int i = 0; i < predicate.arity(); i++) {
                types.add(predicate.getTypeAt(i).name());
            }
            System.out.println("  " + (predicate.isClosedWorld() ? "*" : "") + predicate.getName()
                    + "(" + String.join(", ", types) + ")");
        }

        // 3. The formulas: each a clause (literals joined by "v", "or") with a weight
        System.out.println("Formulas:");
        for (Clause clause : mln.getAllUnnormalizedClauses()) {
            List<String> literals = new ArrayList<String>();
            for (Literal literal : clause.getRegLiterals()) {
                List<String> terms = new ArrayList<String>();
                for (Term term : literal.getTerms()) {
                    terms.add(term.toString());
                }
                literals.add((literal.getSense() ? "" : "!") + literal.getPred().getName()
                        + "(" + String.join(", ", terms) + ")");
            }
            System.out.println(String.format(Locale.ROOT, "  %.1f  %s", clause.getWeight(),
                    String.join(" v ", literals)));
        }
    }
}
```

## Compile and run it

In your UnBBayes folder, with `<version>` replaced by the plug-in's version (the name of its folder in
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.prs.mln-<version>/lib/*" ReadMln.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.prs.mln-<version>/lib/*" ReadMln \
    plugins/unbbayes.prs.mln-<version>/samples/smoke/prog.mln
```

On Windows, separate the class path with `;` instead of `:`.

```text title="Output"
Predicates:
  Cancer(person)
  *Friends(person, person)
  Smokes(person)
Formulas:
  0.5  !Smokes(a1) v Cancer(a1)
  0.4  !Friends(a1, a2) v !Smokes(a1) v Smokes(a2)
  0.4  !Friends(a1, a2) v !Smokes(a2) v Smokes(a1)
```

These are the predicates and formulas of step 2 of [the GUI tutorial](mln.md). Tuffy lists the predicates by
name; the window lists them in the program's order.

## How it works

1. **Parse the program.** `MarkovLogicNetwork` holds an MLN. `loadProgramsButNotNormalizeClauses` reads the
   program files and keeps each formula as written; `loadPrograms` would also merge and normalize them, as
   inference does. `UIMan.setSilent(true)` turns off Tuffy's progress messages.
2. **The predicates.** `getAllPredOrderByName()` returns each `Predicate`, with `getName()`, `arity()`, the
   type of each argument (`getTypeAt(i)`) and whether it is closed-world (`isClosedWorld()`, a `*` in the
   program).
3. **The formulas.** `getAllUnnormalizedClauses()` returns each formula as a `Clause`: its weight
   (`getWeight()`) and its literals (`getRegLiterals()`), each a predicate, its terms and its sense
   (`getSense()` is false for a negated literal, `!`).

Evidence (`loadEvidences`), queries and inference also go through `MarkovLogicNetwork`, but they store their
atoms in a PostgreSQL database, so this page doesn't use them. From Java, inference is what **Infer** runs:
`unbbayes.prs.mln.NewPartInfer.run(CommandOptions)`, with the database set in `tuffy.util.Config` (`db_url`,
`db_username`, `db_password`); the plug-in's tests `SmokeInferenceTest` and `JanelaInferTest` do this when a
server is available ([#511](https://github.com/UnBBayes/unbbayes/issues/511)).

## Next steps

- [Try Markov logic networks](mln.md): the same example in the MLN window.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md): open, edit and save Bayesian networks from Java.
