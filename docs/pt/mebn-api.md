# Um primeiro modelo MEBN e uma consulta com a API

Esta é a página [Um primeiro modelo MEBN e uma consulta](mebn.md) sem o editor: um programa Java que abre a
MTheory *Starship*, carrega a mesma situação, pergunta quanto perigo a nossa nave ST0 corre no instante T0,
acrescenta a evidência de que ST3 é um cargueiro (*Freighter*) e pergunta de novo. Use-o para consultar
MTheories a partir dos seus próprios programas, por exemplo para muitas situações de uma vez. Mais dois
programas usam os algoritmos de SSBN dos plug-ins [Noisy-MAX](#outro-algoritmo-de-ssbn-noisy-max) e
de [amostragem de Gibbs](#outro-algoritmo-de-ssbn-amostragem-de-gibbs), outro faz o mesmo tipo de pergunta
em poucas linhas com [`HeadlessMebn`](#consultas-sem-janela-em-poucas-linhas) (plug-in MEBN 1.22.0 e posterior), e o
último [para uma consulta que demora demais](#parar-uma-consulta-que-demora-demais) (1.24.0 e posterior).

*In English: [A first MEBN query with the API](../tutorials/mebn-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=MebnQuery args=modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MEBN ZIP,
     runs it and compares its output with the Output block, on every build (#420, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in MEBN num download novo do UnBBayes, compila o programa desta página com ele, executa o programa e
    confere que ele imprime exatamente a saída mostrada aqui. Faz o mesmo com os programas do
    [Noisy-MAX](#outro-algoritmo-de-ssbn-noisy-max) e da
    [amostragem de Gibbs](#outro-algoritmo-de-ssbn-amostragem-de-gibbs), cada um com o ZIP do seu plug-in. Veja
    os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in MEBN, `unbbayes.prs.mebn-<version>-dist.zip` da mesma release, descompactado na pasta `plugins/`
  ([Instale o plug-in MEBN](mebn.md#instale-o-plug-in-mebn)). A pasta dele,
  `plugins/unbbayes.prs.mebn-<version>/`, tem as classes de MEBN em `unbbayes.prs.mebn-<version>.jar`, as
  bibliotecas de que elas precisam (PowerLoom, Protégé, Jena...) em `lib/` e o exemplo em
  `examples/mebn/StarTrek/` (descrito em [O modelo](mebn.md#o-modelo)).

## O programa

Salve-o como `MebnQuery.java` na sua pasta do UnBBayes.

```java title="MebnQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Opens the Starship MTheory, loads a situation and asks how dangerous it is for our own starship. */
public class MebnQuery {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        // 1. The MTheory (StarTrek.ubf, with StarTrek.owl next to it) and the situation (a PowerLoom file)
        MultiEntityBayesianNetwork mtheory =
                (MultiEntityBayesianNetwork) UbfIO.getInstance().load(new File(args[0]));
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        service.fillKnowledgeBase(mtheory, kb);
        kb.loadModule(new File(args[1]), true);
        // copy the situation's entities and findings into the MTheory, as Load Knowledge Base does
        int findings = 0;
        for (ResidentNode node : mtheory.getDomainResidentNodes()) {
            kb.fillFindings(node);
            findings += node.getRandomVariableFindingList().size();
        }
        System.out.println("Loaded " + mtheory.getObjectEntityContainer().getListEntityInstances().size()
                + " entities and " + findings + " findings.");

        // 2. The query DangerToSelf(ST0, T0): the SSBN for our starship at time T0
        Query query = service.createQuery(mtheory, "DangerToSelf", "ST0", "T0");
        SSBN ssbn = quietly(service, mtheory, kb, query);
        System.out.println("Situation 1, an SSBN of " + ssbn.getNetwork().getNodeCount() + " nodes:");
        print(ssbn);

        // 3. A new finding, StarshipClass(ST3) = Freighter, and the same query again
        ResidentNode starshipClass = mtheory.getDomainResidentNode("StarshipClass");
        ObjectEntityInstance st3 = mtheory.getObjectEntityContainer().getEntityInstanceByName("ST3");
        starshipClass.addRandomVariableFinding(new RandomVariableFinding(starshipClass,
                new ObjectEntityInstance[] { st3 }, state(starshipClass, "Freighter"), mtheory));
        query = service.createQuery(mtheory, "DangerToSelf", "ST0", "T0");
        ssbn = quietly(service, mtheory, kb, query);
        System.out.println("With StarshipClass(ST3) = Freighter:");
        print(ssbn);
    }

    /** Runs the query; old versions of the algorithm print a trace on standard output, so that is muted meanwhile. */
    private static SSBN quietly(MEBNQueryService service, MultiEntityBayesianNetwork mtheory, KnowledgeBase kb,
            Query query) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return service.executeQuery(mtheory, kb, newGenerator(), Collections.singletonList(query));
        } finally {
            System.setOut(out);
        }
    }

    /** The default SSBN algorithm of the editor (Laskey's), with all its steps. */
    private static LaskeySSBNGenerator newGenerator() {
        LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
        LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
        generator.setBuilderStructure(BuilderStructureImpl.newInstance());
        return generator;
    }

    /** Prints the danger to our starship and the harm potential of each other starship, sorted by name. */
    private static void print(SSBN ssbn) {
        List<String> lines = new ArrayList<String>();
        for (Node node : ssbn.getNetwork().getNodes()) {
            if (!node.getName().startsWith("DangerToSelf") && !node.getName().startsWith("HarmPotential")) {
                continue;
            }
            ProbabilisticNode n = (ProbabilisticNode) node;
            for (int s = 0; s < n.getStatesSize(); s++) {
                lines.add(String.format(Locale.ROOT, "  %-22s %-6s %6.2f %%",
                        n.getName(), n.getStateAt(s), 100 * n.getMarginalAt(s)));
            }
        }
        Collections.sort(lines);
        for (String line : lines) {
            System.out.println(line);
        }
    }

    private static Entity state(ResidentNode node, String name) {
        for (StateLink link : node.getPossibleValueLinkList()) {
            if (link.getState().getName().equals(name)) {
                return link.getState();
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + name);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em `plugins/`):

```sh
M=plugins/unbbayes.prs.mebn-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" MebnQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" MebnQuery \
    $M/examples/mebn/StarTrek/StarTrek.ubf $M/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm
```

No Windows, separe o class path com `;` em vez de `:`. Antes das suas próprias linhas, o programa imprime linhas
`INFO` do carregador de plug-ins e, na saída de erro, linhas `log4j:WARN` e linhas `INFO` do Protégé; elas são
inofensivas. Para tirar as linhas do carregador da saída padrão, acrescente
`-Dlog4j.configuration=file:/dev/null` depois de `java`.

```text title="Output"
Loaded 16 entities and 36 findings.
Situation 1, an SSBN of 42 nodes:
  DangerToSelf__ST0_T0   Hi      13.75 %
  DangerToSelf__ST0_T0   Low      4.76 %
  DangerToSelf__ST0_T0   Medium   7.05 %
  DangerToSelf__ST0_T0   Un      74.43 %
  HarmPotential__st1_T0  absurd   0.00 %
  HarmPotential__st1_T0  false   95.00 %
  HarmPotential__st1_T0  true     5.00 %
  HarmPotential__st2_T0  absurd   0.00 %
  HarmPotential__st2_T0  false    0.00 %
  HarmPotential__st2_T0  true   100.00 %
  HarmPotential__st3_T0  absurd   0.00 %
  HarmPotential__st3_T0  false   51.77 %
  HarmPotential__st3_T0  true    48.23 %
  HarmPotential__st4_T0  absurd   0.00 %
  HarmPotential__st4_T0  false    9.19 %
  HarmPotential__st4_T0  true    90.81 %
With StarshipClass(ST3) = Freighter:
  DangerToSelf__ST0_T0   Hi      15.10 %
  DangerToSelf__ST0_T0   Low      5.83 %
  DangerToSelf__ST0_T0   Medium   8.00 %
  DangerToSelf__ST0_T0   Un      71.08 %
  HarmPotential__st1_T0  absurd   0.00 %
  HarmPotential__st1_T0  false   95.00 %
  HarmPotential__st1_T0  true     5.00 %
  HarmPotential__st2_T0  absurd   0.00 %
  HarmPotential__st2_T0  false    0.00 %
  HarmPotential__st2_T0  true   100.00 %
  HarmPotential__st3_T0  absurd   0.00 %
  HarmPotential__st3_T0  false   99.00 %
  HarmPotential__st3_T0  true     1.00 %
  HarmPotential__st4_T0  absurd   0.00 %
  HarmPotential__st4_T0  false    9.19 %
  HarmPotential__st4_T0  true    90.81 %
```

São as probabilidades dos passos 3 e 4 do [tutorial com o editor](mebn.md), com todos os estados. Dois dos 42 nós são nós auxiliares,
que dizem em que zona a nave ST0 conta. A janela não os mostra, e `ssbn.getHelperNodes()` os lista.

!!! note "74,51 % ou 74,58 % em vez de 74,43 %?"
    Você tem uma versão anterior do MEBN: a 1.23.3 responde 74,51 %, e a 1.23.2 e as mais antigas respondem 74,58 %. O
    modelo de exemplo delas tem um erro de digitação no script de `SRDistance`, e por isso um relatório de sensor não diz nada
    sobre a distância de uma nave ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)). As versões anteriores à 1.23.3 também
    mudam a ordem dos passos de tempo quando carregam a situação ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). O MEBN
    1.24.0 não tem nenhuma das duas falhas.

## Como funciona

1. **Abrir a MTheory.** `UbfIO` lê o arquivo `.ubf` e o arquivo PR-OWL que ele cita (`StarTrek.owl`, na mesma
   pasta) num `MultiEntityBayesianNetwork`.
2. **Carregar a situação.** Uma consulta lê os seus fatos de uma base de conhecimento, aqui o PowerLoom
   (`PowerLoomKB`). `MEBNQueryService.fillKnowledgeBase` põe nela as entidades e as variáveis aleatórias da
   MTheory, `loadModule` acrescenta o arquivo da situação, e `fillFindings` copia as evidências de cada variável
   aleatória de volta para a MTheory, como faz **Carregar Base de Conhecimento** (*Load Knowledge Base*). São as
   evidências do painel de evidências.
3. **Perguntar.** `createQuery` indica um nó residente e uma entidade por argumento, na ordem. `executeQuery`
   preenche de novo a base de conhecimento a partir da MTheory (assim as evidências acrescentadas depois contam),
   monta a SSBN com o gerador e a compila. `LaskeySSBNGenerator` é o **Algoritmo Padrão** (*Default Algorithm*)
   do editor. Os nós da SSBN são `ProbabilisticNode`s comuns, com o nome
   `<RandomVariable>__<argument>_<argument>`. Versões antigas do algoritmo imprimem um longo rastro na saída padrão
   ([#557](https://github.com/UnBBayes/unbbayes/issues/557)); por isso o programa o silencia durante a consulta.
4. **Acrescentar uma evidência.** Um `RandomVariableFinding` (uma variável aleatória, os seus argumentos e um
   estado) acrescentado ao nó residente é o que **Adicionar evidência** (*Add finding*) cria no painel de
   evidências. A consulta seguinte a vê.

Os outros algoritmos de SSBN do editor também são geradores: os dois próximos programas os usam.

## Outro algoritmo de SSBN: Noisy-MAX

Esta é a [seção 5](mebn.md#5-outro-algoritmo-de-ssbn-noisy-max) do tutorial com o editor: a consulta **OR(a)**
de `or.ubf`, com o Algoritmo Padrão e com **NoisyMaxSSBN**.

<!-- api-tutorial: plugin=unbbayes.prs.mebn.ssbn.noisymax main=MebnNoisyMax args=modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf -->
<!-- run-api-tutorials.sh runs this program on the installed Noisy-MAX ZIP, with the MEBN plug-in it needs (#691). -->

Você precisa do plug-in MEBN Noisy-MAX, `unbbayes.prs.mebn.ssbn.noisymax-<version>-dist.zip`, descompactado em
`plugins/` ao lado do plug-in MEBN, e do plug-in Noisy-MAX para redes bayesianas em que ele se apoia,
`unbbayes.prs.bn.inference.extension.NoisyMax-<version>-dist.zip`. A pasta `examples/` do MEBN Noisy-MAX tem
`or.ubf` e `or.owl`. Salve o programa como `MebnNoisyMax.java`.

```java title="MebnNoisyMax.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.extension.noisyMax.NoisyMaxSSBNAlgorithm;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Asks OR(a) of or.ubf with the Default Algorithm and with NoisyMaxSSBN, and compares the two SSBNs. */
public class MebnNoisyMax {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        File file = new File(args[0]);
        query("Default Algorithm", file, new LaskeySSBNGenerator(parameters()));
        query("NoisyMaxSSBN", file, new NoisyMaxSSBNAlgorithm(parameters()));
    }

    /** Opens the MTheory afresh, builds the SSBN of OR(a) with the generator and prints it. */
    private static void query(String name, File file, LaskeySSBNGenerator generator) throws Exception {
        generator.setBuilderStructure(BuilderStructureImpl.newInstance());
        MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        SSBN ssbn;
        PrintStream out = System.out;   // the SSBN algorithm prints a trace on standard output: mute it
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            ssbn = service.executeQuery(mtheory, kb, generator,
                    Collections.singletonList(service.createQuery(mtheory, "OR", "a")));
        } finally {
            System.setOut(out);
        }
        List<String> names = new ArrayList<>();
        for (Node node : ssbn.getNetwork().getNodes()) {
            names.add(node.getName());
        }
        Collections.sort(names);
        ProbabilisticNode or = (ProbabilisticNode) ssbn.getNetwork().getNode("OR__a");
        System.out.println(name + ": an SSBN of " + names.size() + " nodes");
        for (String n : names) {
            System.out.println("  " + n);
        }
        List<String> parents = new ArrayList<>();
        for (Node parent : or.getParents()) {
            parents.add(parent.getName());
        }
        Collections.sort(parents);
        System.out.println("  OR__a's parents: " + String.join(", ", parents));
        System.out.println(String.format(Locale.ROOT, "  P(OR__a = Yes) = %.2f %%",
                100 * or.getMarginalAt(or.getStateIndex("Yes"))));
    }

    /** The steps of the editor's SSBN algorithms: all of them. */
    private static LaskeyAlgorithmParameters parameters() {
        LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
        return parameters;
    }
}
```

Compile e execute na sua pasta do UnBBayes, com o jar de cada plug-in no class path:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
javac -cp "$CP" MebnNoisyMax.java
java -cp ".:$CP" MebnNoisyMax plugins/unbbayes.prs.mebn.ssbn.noisymax-<version>/examples/or.ubf
```

```text title="Output"
Default Algorithm: an SSBN of 4 nodes
  OR__a
  Parent__A
  Parent__B
  Parent__C
  OR__a's parents: Parent__A, Parent__B, Parent__C
  P(OR__a = Yes) = 87.50 %
NoisyMaxSSBN: an SSBN of 8 nodes
  Leak_Parent__A
  Leak_Parent__B
  Leak_Parent__C
  OR__a
  Parent__A
  Parent__B
  Parent__C
  Partition_Leak_Parent__B
  OR__a's parents: Leak_Parent__A, Partition_Leak_Parent__B
  P(OR__a = Yes) = 87.50 %
```

São as SSBNs e a tabela da [seção 5](mebn.md#5-outro-algoritmo-de-ssbn-noisy-max). `NoisyMaxSSBNAlgorithm` é
um `LaskeySSBNGenerator`: monta a mesma SSBN, mas a compila com `ICIFactorizationJunctionTreeAlgorithm` (do
plug-in Noisy-MAX para redes bayesianas, o
[tutorial do Noisy-MAX com a API](tabela-noisy-max-api.md)). Esse algoritmo encontra as tabelas que são um
Noisy-MAX, dentro da margem de erro ε (`setProbErrorMargin`), e divide cada uma numa cadeia de nós pequenos: um
nó *Leak* por pai e nós *Partition* que os combinam dois a dois. OR passa a ter dois pais em vez de três, e a
mesma probabilidade.

## Outro algoritmo de SSBN: amostragem de Gibbs

Esta é a [seção 6](mebn.md#6-outro-algoritmo-de-ssbn-amostragem-de-gibbs) do tutorial com o editor: as
consultas **OR(a)** e **DangerToSelf(ST0, T0)** com **Grounded Gibbs Sampling**, ao lado das respostas exatas
do Algoritmo Padrão.

<!-- api-tutorial: plugin=unbbayes.prs.mebn.simulation.sampling.GibbsSampling main=MebnGibbs args=modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- run-api-tutorials.sh runs this program on the installed MEBN Gibbs ZIP, with the plug-ins it needs (#691). -->

Você precisa do plug-in MEBN Gibbs, `unbbayes.prs.mebn.simulation.sampling.GibbsSampling-<version>-dist.zip`,
e dos dois em que ele se apoia, `unbbayes.simulation.sampling.GibbsSampling-<version>-dist.zip` e
`unbbayes.simulation.montecarlo.sampling-<version>-dist.zip`, descompactados em `plugins/` ao lado do plug-in
MEBN. `or.ubf` vem com o plug-in MEBN Noisy-MAX (acima); o programa só o lê. Salve o programa como
`MebnGibbs.java`.

```java title="MebnGibbs.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;
import java.util.Locale;
import java.util.Random;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingSSBNGenerator;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingWarning;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Answers OR(a) and DangerToSelf(ST0, T0) with Grounded Gibbs Sampling and with the exact algorithm. */
public class MebnGibbs {

    /** The sampler's seed: the same seed gives the same estimates on every run. */
    static final long SEED = 556L;

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        File or = new File(args[0]), starTrek = new File(args[1]), situation = new File(args[2]);
        compare(or, null, "OR", new String[] { "a" }, "OR__a = Yes", "Parent__A = Yes");
        compare(starTrek, situation, "DangerToSelf", new String[] { "ST0", "T0" }, "DangerToSelf__ST0_T0 = Un");
    }

    /** Runs a query with both algorithms and prints the probabilities of some "node = state". */
    private static void compare(File mtheory, File situation, String variable, String[] arguments,
            String... nodeStates) throws Exception {
        SSBN sampled = query(mtheory, situation, variable, arguments, gibbs());
        SSBN exact = query(mtheory, situation, variable, arguments, new LaskeySSBNGenerator(parameters()));
        System.out.println(variable + "(" + String.join(", ", arguments) + "), Gibbs warns: "
                + (warned(sampled) ? "yes" : "no"));
        for (String nodeState : nodeStates) {
            String[] parts = nodeState.split(" = ");
            System.out.println(String.format(Locale.ROOT, "  %-28s Gibbs %6.2f %%   exact %6.2f %%", nodeState,
                    percent(sampled, parts[0], parts[1]), percent(exact, parts[0], parts[1])));
        }
    }

    /** Grounded Gibbs Sampling, seeded and without its 10-second limit, so that every run gives the same. */
    private static LaskeySSBNGenerator gibbs() {
        GibbsSamplingSSBNGenerator generator = new GibbsSamplingSSBNGenerator(parameters());
        generator.getGibbsSampler().setRandom(new Random(SEED));
        generator.getGibbsSampler().setElapsedTimeMillis(Long.MAX_VALUE);
        return generator;
    }

    /** The steps of the editor's SSBN algorithms: all of them. */
    private static LaskeyAlgorithmParameters parameters() {
        LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
        parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
        return parameters;
    }

    /** Opens the MTheory afresh, loads the situation if there is one, and builds the SSBN of the query. */
    private static SSBN query(File file, File situation, String variable, String[] arguments,
            LaskeySSBNGenerator generator) throws Exception {
        generator.setBuilderStructure(BuilderStructureImpl.newInstance());
        MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        if (situation != null) {
            service.fillKnowledgeBase(mtheory, kb);
            kb.loadModule(situation, true);
            for (ResidentNode node : mtheory.getDomainResidentNodes()) {
                kb.fillFindings(node);
            }
        }
        PrintStream out = System.out;   // the SSBN algorithm prints a trace on standard output: mute it
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return service.executeQuery(mtheory, kb, generator,
                    Collections.singletonList(service.createQuery(mtheory, variable, arguments)));
        } finally {
            System.setOut(out);
        }
    }

    private static double percent(SSBN ssbn, String node, String state) {
        ProbabilisticNode n = (ProbabilisticNode) ssbn.getNetwork().getNode(node);
        return 100 * n.getMarginalAt(n.getStateIndex(state));
    }

    /** True if Gibbs added a warning that its estimates may be wrong (the chains did not agree in time). */
    private static boolean warned(SSBN ssbn) {
        if (ssbn.getWarningList() != null) {
            for (SSBNWarning warning : ssbn.getWarningList()) {
                if (warning instanceof GibbsSamplingWarning) {
                    return true;
                }
            }
        }
        return false;
    }
}
```

Compile e execute na sua pasta do UnBBayes. Leva uns dez segundos:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
M=plugins/unbbayes.prs.mebn-<version>/examples/mebn/StarTrek
javac -cp "$CP" MebnGibbs.java
java -cp ".:$CP" MebnGibbs plugins/unbbayes.prs.mebn.ssbn.noisymax-<version>/examples/or.ubf \
    $M/StarTrek.ubf $M/KnowledgeBase_Situation1.plm
```

```text title="Output"
OR(a), Gibbs warns: no
  OR__a = Yes                  Gibbs  87.62 %   exact  87.50 %
  Parent__A = Yes              Gibbs  50.00 %   exact  50.00 %
DangerToSelf(ST0, T0), Gibbs warns: no
  DangerToSelf__ST0_T0 = Un    Gibbs  74.45 %   exact  74.43 %
```

São os números da tabela da [seção 6](mebn.md#6-outro-algoritmo-de-ssbn-amostragem-de-gibbs).

- `GibbsSamplingSSBNGenerator` é o **Grounded Gibbs Sampling**: um `LaskeySSBNGenerator` que monta a mesma SSBN
  e depois estima as probabilidades dela com `getGibbsSampler()`, um `GibbsSampling` do plug-in de Gibbs para
  redes bayesianas, em vez de compilar uma árvore de junção.
- O editor não tem opção de semente ([#551](https://github.com/UnBBayes/unbbayes/issues/551)), então os seus
  números mudam a cada execução. Um programa pode dar uma semente ao amostrador, `setRandom(new Random(seed))`,
  e tirar o seu limite de 10 segundos, `setElapsedTimeMillis(Long.MAX_VALUE)`: assim a mesma semente dá os
  mesmos números em qualquer máquina. As imagens do tutorial com o editor usam esta semente.
- Quando as cadeias não concordam a tempo, a `getWarningList()` da SSBN tem um `GibbsSamplingWarning`, o
  alerta que o editor mostra; as probabilidades podem então errar por mais de 2 pontos.

## Consultas sem janela em poucas linhas

A partir da versão 1.22.0, o plug-in MEBN tem `HeadlessMebn`, que faz os passos do primeiro programa numa só
chamada: abre a MTheory e o seu arquivo de situação uma vez, e cada `query` monta a SSBN com o Algoritmo Padrão
(*Default Algorithm*) e devolve, para cada pergunta, os estados com as suas probabilidades. Nenhuma janela se abre,
e as evidências que você passa valem só para aquela chamada. Na 1.22.0, uma consulta cuja SSBN não pode ser montada
pode fazer falhar as chamadas seguintes no mesmo programa; o MEBN 1.23.0 corrige isso
([#1771](https://github.com/UnBBayes/unbbayes/issues/1771)). Aqui ele pergunta que
tipo de objeto é `Obj1` no exemplo *VehicleIdentification*, primeiro só com o arquivo de situação, depois com um
laudo de imagem que diz que o objeto parece ter rodas (*Wheeled*).

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=HeadlessQuery args=modules/unbbayes.prs.mebn/examples/mebn/VehicleIdentification/VehicleIdentification.ubf modules/unbbayes.prs.mebn/examples/mebn/VehicleIdentification/VehicleIdentification.plm -->
<!-- run-api-tutorials.sh runs this program on the installed MEBN ZIP (#358). -->

Você precisa só do plug-in MEBN, versão 1.22.0 ou posterior; o exemplo está na pasta dele,
`examples/mebn/VehicleIdentification/`. Salve o programa como `HeadlessQuery.java`.

```java title="HeadlessQuery.java"
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/** Asks ObjectType(Obj1) of VehicleIdentification without a window, before and after a finding. */
public class HeadlessQuery {

    public static void main(String[] args) throws Exception {
        HeadlessMebn.Model model = HeadlessMebn.load(new File(args[0]), new File(args[1]));
        List<HeadlessMebn.Question> questions =
                Collections.singletonList(new HeadlessMebn.Question("ObjectType", "Obj1"));

        print("The situation file alone:", HeadlessMebn.query(model,
                Collections.<HeadlessMebn.Finding>emptyList(), questions));

        HeadlessMebn.Finding wheeled =
                new HeadlessMebn.Finding("ImageTypeReport", new String[] {"Rpt1"}, "Wheeled");
        print("With ImageTypeReport(Rpt1) = Wheeled:",
                HeadlessMebn.query(model, Arrays.asList(wheeled), questions));
    }

    private static void print(String title, HeadlessMebn.Result result) {
        System.out.println(title + " an SSBN of " + result.getSsbnNodes() + " nodes, "
                + result.getPrecision() + ":");
        for (HeadlessMebn.Answer answer : result.getAnswers()) {
            for (int i = 0; i < answer.getStates().size(); i++) {
                System.out.println(String.format(Locale.ROOT, "  %-20s %-11s %6.2f %%", answer.getSsbnNode(),
                        answer.getStates().get(i), 100 * answer.getMarginals()[i]));
            }
        }
    }
}
```

Compile e execute como [o primeiro programa](#compile-e-execute), com o nome e os arquivos dele:

```sh
M=plugins/unbbayes.prs.mebn-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" HeadlessQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" HeadlessQuery \
    $M/examples/mebn/VehicleIdentification/VehicleIdentification.ubf \
    $M/examples/mebn/VehicleIdentification/VehicleIdentification.plm
```

```text title="Output"
The situation file alone: an SSBN of 6 nodes, float32:
  ObjectType__Obj1     NonVehicle    3.28 %
  ObjectType__Obj1     Tracked      94.91 %
  ObjectType__Obj1     Wheeled       1.81 %
With ImageTypeReport(Rpt1) = Wheeled: an SSBN of 8 nodes, float32:
  ObjectType__Obj1     NonVehicle    1.27 %
  ObjectType__Obj1     Tracked      91.74 %
  ObjectType__Obj1     Wheeled       6.99 %
```

- **Os mesmos números do editor.** `HeadlessMebn` usa o Algoritmo Padrão, então as respostas são as que uma
  consulta no editor dá sobre o mesmo núcleo. Elas são `float32`, a precisão da árvore de junção; o resultado diz
  isso (`getPrecision()`).
- **Erros têm códigos.** Um nó, entidade ou estado desconhecido, uma evidência que contradiz o arquivo de situação
  ou uma SSBN que não pode ser montada lança uma `HeadlessMebnException` cujo `getCode()` diz qual foi. Evidências
  que o modelo exclui (com probabilidade zero, a pergunta não tem posterior) dão `IMPOSSIBLE_EVIDENCE`, com a pergunta
  e as evidências na mensagem; antes do MEBN 1.23.0 essa pergunta era respondida com tudo zero. Desde o MEBN 2.0.0, todas as
  evidências são conferidas em conjunto, também as que não pesam na pergunta; se essa conferência for grande demais para
  calcular, a pergunta é respondida e um aviso diz isso. Uma
  pergunta com evidências também é calculada em precisão dupla, porque muitas evidências que se contradizem podem deixar o
  `float32` errado sem nenhum sinal. Onde os dois diferem mais de 1e-5, ou o `float32` dá 0 para um estado que é
  possível, a resposta é a da precisão dupla, e o `getPrecision()` dela diz `float64`. (Sem evidências, um estado ainda
  pode dar 0 quando está só abaixo de cerca de 1e-45; `doublePosterior(true)` o dá em precisão dupla.) Se
  essa conferência não puder rodar, o código é `EVIDENCE_UNDERFLOW`.
- **Entidades de uma chamada.** `query` também aceita entidades que valem só para aquela chamada: um mapa do nome de cada
  tipo para os nomes das suas entidades, antes das evidências. Num tipo ordenado, como passos de tempo, **a ordem em que
  você os dá é a ordem deles**, o primeiro no começo. Eles vêm depois dos passos que o modelo e o seu arquivo de situação
  já têm. Você também pode citar os passos do próprio modelo, mas só na ordem do modelo: outra ordem dá o erro
  `BAD_ARGUMENTS`. Antes do MEBN 1.24.0, os passos de uma chamada não tinham ordem, e uma pergunta sobre um passo
  posterior recebia a resposta do primeiro ([#3550](https://github.com/UnBBayes/unbbayes/issues/3550)).
- **Passos sem ordem.** Os passos que o seu programa acrescenta com `ObjectEntity.addInstance` não têm ordem até
  você chamar `ObjectEntityInstanceOrdereable.link` com todos os passos do tipo, o primeiro no começo. Um passo
  que um arquivo de fatos usa, mas nunca declara, também não tem lugar na ordem; declare cada passo com uma
  linha como `(ASSERT (TIMESTEP_LABEL T4))`, o primeiro no começo. A partir do MEBN 1.24.0, uma pergunta que
  precisa do passo anterior para, e a mensagem diz quais são os passos. Numa chamada a `query`, o código é
  `SSBN_FAILED`. As outras perguntas são respondidas. Um arquivo PR-OWL (`.owl`) não guarda a ordem; abra o
  arquivo `.ubf` que fica ao lado dele.
- **Um arquivo `.ubf` em que falta algo.** A partir do MEBN 1.24.0, os passos que o arquivo `.owl` tem e o `.ubf`
  não cita ficam no modelo, sem ordem. `getOpeningNotices()`, no `MultiEntityBayesianNetwork` aberto, diz quais
  são, e avisa quando o arquivo termina antes do fim; a lista é vazia para um arquivo completo. O mesmo texto vai
  para a saída de erro ([#3584](https://github.com/UnBBayes/unbbayes/issues/3584)).
- **Linhas do arquivo de situação que não podem ser usadas.** A partir do MEBN 1.24.0, `result.getKnowledgeBaseProblems()` as lista,
  cada uma com o seu número e o motivo: por exemplo, um valor que não é um dos estados do nó, ou dois valores para as mesmas
  entidades, dos quais nenhum é usado. Um arquivo com um valor diferente do de uma evidência do próprio modelo dá o erro
  `BAD_INPUT`; por isso, um programa que antes rodava pode parar aqui
  ([#3388](https://github.com/UnBBayes/unbbayes/issues/3388)).
- **Avisos.** A partir do MEBN 1.24.0, `result.getWarnings()` diz o que pode deixar uma resposta errada mesmo tendo sido calculada,
  por exemplo uma tabela que cita uma variável que a sua MFrag não tem
  ([#3472](https://github.com/UnBBayes/unbbayes/issues/3472)). Olhe as duas listas antes de confiar numa resposta.
- **Limites das condições.** A busca pelas entidades que cumprem uma condição pode deixar algumas de fora, sem mensagem nem aviso:
  [O que uma condição pode dizer](mebn.md#o-que-uma-condição-pode-dizer) diz quando
  ([#3595](https://github.com/UnBBayes/unbbayes/issues/3595)).
- **Mais no resultado.** `result.toJson()` dá a resposta inteira em JSON, com o tamanho da SSBN e hashes SHA-256
  do modelo, da situação e das evidências. `new HeadlessMebn.Options()` desliga a poda, limita as células do maior
  clique (`maxCells`, a proteção a definir em modelos grandes), define um limite de tempo ou acrescenta uma
  posterior em precisão dupla; passe-o como último argumento de `query`.
- **A partir de um shell.** `unbbayes.prs.mebn.ssbn.HeadlessMebnCli` lê as entidades, as evidências e as
  perguntas de um arquivo JSON e imprime o resultado em JSON. A página
  [Usar o UnBBayes como biblioteca Java](biblioteca-java.md) descreve a ferramenta e as opções.
- **O que ainda não lê.** Arquivos PR-OWL 2 (passo 2 da
  [#358](https://github.com/UnBBayes/unbbayes/issues/358)). Alguns exemplos distribuídos são modelos
  inacabados e não respondem a nenhuma consulta; o erro diz o que falta
  ([#2480](https://github.com/UnBBayes/unbbayes/issues/2480)).

## Parar uma consulta que demora demais

A partir da versão 1.24.0, um programa pode parar uma consulta enquanto ela roda, por exemplo depois de um limite de
tempo ou quando o usuário aperta um botão. Este programa faz duas vezes a pergunta do primeiro programa: com um limite
de 1 milissegundo, tão curto que a consulta sempre para, e com um limite de 10 minutos, que ela nunca alcança.

<!-- api-tutorial: plugin=unbbayes.prs.mebn main=StopQuery args=modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm -->
<!-- run-api-tutorials.sh runs this program on the installed MEBN ZIP (#3172). -->

Você precisa só do plug-in MEBN, versão 1.24.0 ou posterior. Salve o programa como `StopQuery.java`.

```java title="StopQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.util.Debug;

/** Asks how dangerous the situation is for our own starship, and gives up when the answer takes too long. */
public class StopQuery {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        // 1. The MTheory and the situation, in a controller that needs no window
        MultiEntityBayesianNetwork mtheory =
                (MultiEntityBayesianNetwork) UbfIO.getInstance().load(new File(args[0]));
        ModelController controller = new ModelController(mtheory);
        quietly(() -> controller.loadFindings(new File(args[1])));
        System.out.println("The algorithm can be stopped: " + controller.isQueryCancellable());

        // 2. The same question with two time limits
        ask(controller, 1);
        ask(controller, 600_000);
    }

    /** Asks DangerToSelf(ST0, T0) and stops the query once the time is up. */
    private static void ask(ModelController controller, long milliseconds) throws Exception {
        List<Query> queries = Collections.singletonList(
                new MEBNQueryService().createQuery(controller.getModel(), "DangerToSelf", "ST0", "T0"));
        long start = System.nanoTime();
        BooleanSupplier timeIsUp = () -> System.nanoTime() - start > milliseconds * 1_000_000;
        System.out.println("With a limit of " + milliseconds + " ms:");
        try {
            SSBN ssbn = quietly(() -> controller.query(queries, timeIsUp));
            ProbabilisticNode danger = (ProbabilisticNode) ssbn.getNetwork().getNode("DangerToSelf__ST0_T0");
            for (int s = 0; s < danger.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "  %-6s %6.2f %%",
                        danger.getStateAt(s), 100 * danger.getMarginalAt(s)));
            }
        } catch (QueryCancelledException e) {
            System.out.println("  stopped, no answer");
        }
    }

    /** Loading and the SSBN algorithm print a trace on standard output, so that is muted meanwhile. */
    private static <T> T quietly(Callable<T> work) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return work.call();
        } finally {
            System.setOut(out);
        }
    }
}
```

Compile e execute como [o primeiro programa](#compile-e-execute), com o nome dele:

```sh
M=plugins/unbbayes.prs.mebn-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" StopQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" StopQuery \
    $M/examples/mebn/StarTrek/StarTrek.ubf $M/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm
```

```text title="Output"
The algorithm can be stopped: true
With a limit of 1 ms:
  stopped, no answer
With a limit of 600000 ms:
  Hi      13.75 %
  Low      4.76 %
  Medium   7.05 %
  Un      74.43 %
```

A segunda resposta é a do primeiro programa: uma consulta parada não deixa nada para trás, e o mesmo modelo pode ser
consultado de novo.

- **O sinal.** `ModelController.query` recebe as perguntas e um `BooleanSupplier`. O algoritmo o chama muitas vezes
  enquanto trabalha e para com uma `QueryCancelledException` na primeira vez que ele devolve `true`. Por isso ele
  precisa ser rápido. Qualquer condição serve: aqui é o tempo; numa janela, um campo `volatile` que um botão
  **Cancelar** muda.
- **Quais algoritmos podem parar.** `isQueryCancellable()` diz se o escolhido pode. O Algoritmo Padrão (*Default
  Algorithm*) pode. O Noisy-MAX e a amostragem de Gibbs ainda não: eles ignoram o sinal e rodam até o fim.
- **Quando para.** Enquanto a SSBN e as suas tabelas são montadas, quase imediatamente. Dois passos não olham o
  sinal: preencher a base de conhecimento, antes da SSBN, e compilar a rede, depois dela
  ([#2913](https://github.com/UnBBayes/unbbayes/issues/2913)). Se o tempo acaba durante um deles, a consulta para quando
  esse passo termina. Compilar uma SSBN grande pode levar vários segundos.
- **`HeadlessMebn` é diferente.** O limite de tempo dele (`timeoutMillis`) devolve o controle ao seu programa, mas a
  consulta continua em segundo plano. A próxima chamada espera até que a consulta antiga termine.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes
  bayesianas a partir de Java.
- [Batch insertion of findings](../wiki/batch-insertion-of-findings-in-mebn.md) (em inglês): evidências a
  partir de um arquivo.
