# Inferência aproximada com a API

Esta é a [Inferência aproximada](inferencia-aproximada.md) sem o editor: um programa Java que sorteia 10.000
casos da rede *Asia* por amostragem lógica, depois estima as probabilidades dado um raio X positivo
(`X = yes`) por ponderação pela verossimilhança e por amostragem de Gibbs, mostra cada estimativa ao lado do
valor exato da árvore de junção e mostra a verificação das cadeias de Gibbs. Ao contrário do editor, a API
permite fixar a semente aleatória, então o programa mostra os mesmos números a cada execução: os números
[do tutorial com a interface](inferencia-aproximada.md), cujas imagens usam a mesma semente.

*In English: [Approximate inference with the API](../tutorials/approximate-inference-api.md).*

<!-- api-tutorial: plugin=unbbayes.simulation.sampling.GibbsSampling,unbbayes.simulation.likelihoodweighting.inference main=ApproximateInference args=examples/bn/net/asia.net -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Gibbs and
     likelihood weighting ZIPs (each brings the Monte Carlo plug-in), runs it and compares its output with the
     Output block, on every build (#416, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala os ZIPs dos
    plug-ins de amostragem num download novo do UnBBayes, compila o programa desta página com eles, executa-o
    e confere que ele mostra exatamente a saída daqui. Veja os outros em [Tutoriais](../tutorials/index.md)
    (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes, da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar`, a pasta `lib/` e a rede `examples/bn/net/asia.net`.
- Os três plug-ins de amostragem descompactados na pasta `plugins/`
  ([Instale os plug-ins de amostragem](inferencia-aproximada.md#instale-os-plug-ins-de-amostragem)). Os jars
  deles trazem os amostradores: `MatrixMonteCarloSampling` e `LikelihoodWeightingSampling` vêm com o próprio
  UnBBayes, `LikelihoodWeightingInference` com o plug-in de ponderação pela verossimilhança e `GibbsSampling`
  com o plug-in de Gibbs.

## O programa

Salve-o como `ApproximateInference.java` na sua pasta do UnBBayes.

```java title="ApproximateInference.java"
import java.io.File;
import java.util.Locale;
import java.util.Random;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.simulation.sampling.GibbsSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Estimates the probabilities of the Asia network by sampling, and compares them with the exact ones. */
public class ApproximateInference {

    /** The seed of every sampler: the same seed gives the same numbers on every run. */
    static final long SEED = 417;

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "examples/bn/net/asia.net");

        // 1. Logic sampling: 10,000 cases drawn from the network, parents first
        ProbabilisticNetwork exactPrior = load(file);
        new JunctionTreeAlgorithm(exactPrior).run();
        ProbabilisticNetwork net = load(file);
        MatrixMonteCarloSampling logic = new MatrixMonteCarloSampling();
        logic.setRandom(new Random(SEED));
        logic.start(net, 10000);
        byte[][] cases = logic.getSampledStatesMatrix();
        System.out.println("Logic sampling, " + cases.length + " cases: P(yes) and the share of cases with yes");
        System.out.println(String.format("%-5s %8s %13s", "Node", "Exact", "In the cases"));
        for (int column = 0; column < logic.getSamplingNodeOrderQueue().size(); column++) {
            Node node = logic.getSamplingNodeOrderQueue().get(column);
            int yes = 0;
            for (byte[] c : cases) {
                if (c[column] == 0) { // state 0 is yes
                    yes++;
                }
            }
            System.out.println(String.format(Locale.ROOT, "%-5s %6.2f %% %11.2f %%", node.getName(),
                    100 * yes(exactPrior, node.getName()), 100.0 * yes / cases.length));
        }

        // 2. P(yes | X = yes): exact, by likelihood weighting (100,000 trials) and by Gibbs sampling (defaults)
        ProbabilisticNetwork exact = load(file);
        JunctionTreeAlgorithm junctionTree = new JunctionTreeAlgorithm(exact);
        junctionTree.run();
        enterXRay(exact);
        junctionTree.propagate();

        LikelihoodWeightingInference likelihoodWeighting = new LikelihoodWeightingInference();
        likelihoodWeighting.setNTrials(100000);
        LikelihoodWeightingSampling sampler = new LikelihoodWeightingSampling();
        sampler.setRandom(new Random(SEED));
        likelihoodWeighting.setLikelihoodWeightingSampler(sampler);
        ProbabilisticNetwork byLikelihoodWeighting = compileAndEnterXRay(file, likelihoodWeighting);

        GibbsSampling gibbs = new GibbsSampling(); // 4 chains, at most 1,000,000 trials
        gibbs.setRandom(new Random(SEED));
        ProbabilisticNetwork byGibbs = compileAndEnterXRay(file, gibbs);

        System.out.println();
        System.out.println("P(yes | X = yes)");
        System.out.println(String.format("%-5s %8s %13s %8s", "Node", "Exact", "Likelihood w.", "Gibbs"));
        for (Node node : exact.getNodes()) {
            if (!node.getName().equals("X")) {
                System.out.println(String.format(Locale.ROOT, "%-5s %6.2f %% %11.2f %% %6.2f %%", node.getName(),
                        100 * yes(exact, node.getName()), 100 * yes(byLikelihoodWeighting, node.getName()),
                        100 * yes(byGibbs, node.getName())));
            }
        }

        // 3. The check of the Gibbs chains: do they agree, and how precise is the estimate?
        System.out.println();
        System.out.println(String.format(Locale.ROOT, "Gibbs: %d chains of %d sweeps, largest R-hat %.3f,",
                gibbs.getChains(), gibbs.getSweepsPerChain(), gibbs.getLargestRHat()));
        System.out.println(String.format(Locale.ROOT, "largest standard error %.2f points, reliable: %b",
                100 * gibbs.getLargestStandardError(), gibbs.isReliable()));
    }

    /** What the editor does: Compile runs the algorithm, Propagate evidence runs it again with X = yes. */
    static ProbabilisticNetwork compileAndEnterXRay(File file, IInferenceAlgorithm algorithm) throws Exception {
        ProbabilisticNetwork net = load(file);
        algorithm.setNetwork(net);
        algorithm.run();
        enterXRay(net);
        algorithm.propagate();
        return net;
    }

    static void enterXRay(ProbabilisticNetwork net) {
        ((ProbabilisticNode) net.getNode("X")).addFinding(0); // state 0 is yes
    }

    static float yes(ProbabilisticNetwork net, String node) {
        return ((ProbabilisticNode) net.getNode(node)).getMarginalAt(0);
    }

    static ProbabilisticNetwork load(File file) throws Exception {
        return (ProbabilisticNetwork) new NetIO().load(file);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com cada `<version>` trocado pela versão do plug-in (os nomes das pastas dele em
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.simulation.montecarlo.sampling-<version>/*"
CP="$CP:plugins/unbbayes.simulation.likelihoodweighting.inference-<version>/*"
CP="$CP:plugins/unbbayes.simulation.sampling.GibbsSampling-<version>/*"
javac -cp "$CP" ApproximateInference.java
java -cp ".:$CP" ApproximateInference examples/bn/net/asia.net
```

No Windows, separe o class path com `;` em vez de `:`. O programa mostra antes algumas linhas `log4j:WARN` na
saída de erro; elas são inofensivas.

```text title="Output"
Logic sampling, 10000 cases: P(yes) and the share of cases with yes
Node     Exact  In the cases
A       1.00 %        0.93 %
S      50.00 %       49.02 %
B      45.00 %       45.21 %
L       5.50 %        5.33 %
T       1.04 %        0.76 %
E       6.48 %        6.06 %
X      11.03 %       10.44 %
D      43.60 %       43.52 %

P(yes | X = yes)
Node     Exact Likelihood w.    Gibbs
B      50.63 %       50.34 %  50.67 %
D      64.08 %       63.57 %  63.97 %
A       1.32 %        1.38 %   1.31 %
S      68.78 %       69.25 %  68.75 %
L      48.87 %       48.82 %  48.70 %
T       9.24 %        9.29 %   9.06 %
E      57.60 %       57.63 %  57.50 %

Gibbs: 4 chains of 8448 sweeps, largest R-hat 1.000,
largest standard error 0.49 points, reliable: true
```

A primeira tabela é o passo 1 [do tutorial com a interface](inferencia-aproximada.md); a segunda tem as
colunas de ponderação pela verossimilhança e de Gibbs; as duas últimas linhas são a verificação das cadeias de
Gibbs. Os nós vêm numa ordem diferente: a ordem de cada amostrador, ou a do arquivo da rede.

## Como funciona

1. **Amostragem lógica.** `MatrixMonteCarloSampling.start(net, 10000)` sorteia 10.000 casos, pais antes dos
   filhos. `getSampledStatesMatrix()` tem uma linha por caso e uma coluna por nó, na ordem de
   `getSamplingNodeOrderQueue()`; cada célula é o índice de um estado (0 é `yes` na *Asia*). O editor grava
   essa matriz num arquivo de texto. Ela ignora a evidência.
2. **Sementes.** Todo amostrador tira os seus números aleatórios de um `java.util.Random`, que `setRandom`
   troca: `new Random(417)` torna a execução repetível. Sem isso, cada execução dá outros números, dentro das
   tolerâncias que a página da interface informa.
3. **Ponderação pela verossimilhança.** `LikelihoodWeightingInference` é o algoritmo que o editor roda quando
   você escolhe **Ponderação pela verossimilhança** nas **Opções Globais**. `setNTrials` é o tamanho da amostra
   dessa janela; o amostrador que sorteia os casos é um `LikelihoodWeightingSampling`, definido com
   `setLikelihoodWeightingSampler`.
4. **Gibbs.** `GibbsSampling` é ao mesmo tempo o amostrador e o algoritmo. Por padrão ele roda quatro cadeias
   (`setChains`), cada uma começando de um caso que concorda com a evidência; cada passo sorteia um nó junto
   com o seu bloco (os seus filhos sem evidência e os outros pais dos seus filhos com evidência). A primeira
   metade de cada cadeia é aquecimento. `setSampleSize` é um limite superior para os passos de todas as
   cadeias juntas (1.000.000 por padrão): a amostragem para antes, assim que as cadeias concordam (maior R-hat
   no máximo 1,01) e todo erro padrão é no máximo `getTargetStandardError()`, meio ponto. Uma varredura
   (*sweep*) muda cada nó uma vez.
5. **Compilar e propagar.** Os dois são `IInferenceAlgorithm`s, usados como o editor os usa: `setNetwork` e
   `run()` quando você clica em **Compilar rede bayesiana**, depois `addFinding` e `propagate()` quando você insere `X = yes`
   e clica em **Propagar as evidências**. Cada chamada amostra de novo; as marginais, `getMarginalAt(state)`,
   são as estimativas.
6. **A resposta é confiável?** `isReliable()` é verdadeiro quando o maior R-hat é no máximo 1,05 e todo erro
   padrão no máximo 2 pontos; `getLargestRHat()`, `getLargestStandardError()` e `getSweepsPerChain()` dão os
   números. No editor, uma execução não confiável mostra um aviso. `setChains(1)` roda a cadeia única do
   plug-in antigo, que não tem essa verificação: na *Asia* ela dá `L` 0 %, porque a sua cadeia não consegue
   sair de `E = no` (#550).

A coluna de Gibbs fica dentro da tolerância da exata, e as cadeias concordam. Por que uma cadeia única fica
presa na *Asia*, e como os blocos e a verificação evitam isso, está
[no tutorial com a interface](inferencia-aproximada.md#3-amostragem-de-gibbs)
([#550](https://github.com/UnBBayes/unbbayes/issues/550)).

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes em Java.
- Mude `SEED`, ou os tamanhos das amostras, e veja as estimativas se moverem em torno dos valores exatos.
  Experimente `gibbs.setChains(1)` e veja `L` cair para 0 %.
