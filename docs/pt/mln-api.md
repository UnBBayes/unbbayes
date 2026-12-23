# Ler uma rede lógica de Markov com a API

Esta é a parte de [Experimentar redes lógicas de Markov](mln.md) que funciona sem banco de dados, em código
Java: um programa que lê o mesmo programa dos *fumantes* com o Tuffy, o motor do plug-in MLN, e lista seus
predicados e fórmulas com pesos.

*In English: [Read a Markov logic network with the API](../tutorials/mln-api.md).*

!!! warning "Experimental"
    O plug-in MLN é experimental. Carregar evidências e rodar a inferência com o Tuffy precisam de um servidor
    de banco de dados PostgreSQL ([prepare-o](mln.md#3-prepare-o-postgresql-uma-vez)). Esta página só analisa
    o programa, o que funciona sem servidor, então a verificação dela roda a cada build; a inferência está no
    [tutorial do editor](mln.md#4-inferência).

<!-- api-tutorial: plugin=unbbayes.prs.mln main=ReadMln args=modules/unbbayes.prs.mln/samples/smoke/prog.mln -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MLN ZIP,
     runs it and compares its output with the Output block, on every build (#503, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in MLN num download novo do UnBBayes, compila o programa desta página sobre ele, executa-o e confere
    que ele imprime exatamente a saída mostrada aqui. Veja os outros em [Tutoriais](../tutorials/index.md).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases),
  descompactado: `unbbayes.jar` e a pasta `lib/`.
- O plug-in MLN, `unbbayes.prs.mln-<version>-dist.zip` da mesma release, descompactado na pasta `plugins/`
  ([Instale o plug-in MLN](mln.md#instale-o-plug-in-mln)). A pasta `lib/` dele tem o Tuffy, `tuffy-0.3.jar`, e
  a pasta `samples/smoke/` tem o programa, `prog.mln` (descrito em [O exemplo](mln.md#o-exemplo)).

## O programa

Salve-o como `ReadMln.java` na sua pasta do UnBBayes.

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

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.prs.mln-<version>/lib/*" ReadMln.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.prs.mln-<version>/lib/*" ReadMln \
    plugins/unbbayes.prs.mln-<version>/samples/smoke/prog.mln
```

No Windows, separe o class path com `;` em vez de `:`.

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

São os predicados e as fórmulas do passo 2 do [tutorial do editor](mln.md). O Tuffy lista os predicados por
nome; a janela os lista na ordem do programa.

## Como funciona

1. **Analisar o programa.** `MarkovLogicNetwork` guarda uma MLN. `loadProgramsButNotNormalizeClauses` lê os
   arquivos do programa e mantém cada fórmula como foi escrita; `loadPrograms` também as juntaria e
   normalizaria, como faz a inferência. `UIMan.setSilent(true)` desliga as mensagens de progresso do Tuffy.
2. **Os predicados.** `getAllPredOrderByName()` devolve cada `Predicate`, com `getName()`, `arity()`, o tipo
   de cada argumento (`getTypeAt(i)`) e se ele é de mundo fechado (`isClosedWorld()`, um `*` no programa).
3. **As fórmulas.** `getAllUnnormalizedClauses()` devolve cada fórmula como uma `Clause`: o peso
   (`getWeight()`) e os literais (`getRegLiterals()`), cada um com um predicado, seus termos e seu sentido
   (`getSense()` é falso para um literal negado, `!`).

Evidências (`loadEvidences`), perguntas e inferência também passam por `MarkovLogicNetwork`, mas guardam seus
átomos num banco de dados PostgreSQL, então esta página não as usa. Em Java, a inferência é o que **Inferir**
(*Infer*) executa: `unbbayes.prs.mln.NewPartInfer.run(CommandOptions)`, com o banco de dados configurado em
`tuffy.util.Config` (`db_url`, `db_username`, `db_password`); os testes do plug-in `SmokeInferenceTest` e
`JanelaInferTest` fazem isso quando há um servidor disponível
([#511](https://github.com/UnBBayes/unbbayes/issues/511)).

## Próximos passos

- [Experimentar redes lógicas de Markov](mln.md): o mesmo exemplo na janela do MLN.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes
  bayesianas em Java.
