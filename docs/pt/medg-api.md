# Experimentar os grafos de decisão multi-entidade com a API

Esta é a página [Experimentar os grafos de decisão multi-entidade](medg.md) sem o editor: um programa Java que
abre o MEDG *fisher*, carrega os volumes de peixe observados, monta o diagrama de influência específico da
situação para uma decisão, quanto peixe permitir pescar no Mar do Norte em 2015, e imprime a utilidade esperada
de cada escolha. Use-o para executar decisões MEDG a partir dos seus próprios programas.

*In English: [Try multi-entity decision graphs with the API](../tutorials/medg-api.md).*

!!! warning "Experimental"
    O plug-in MEDG é **experimental**: funciona nos passos abaixo, mas tem arestas (veja os
    [problemas conhecidos](medg.md#problemas-conhecidos) do tutorial com o editor) e pode mudar.

<!-- api-tutorial: plugin=unbbayes.prs.medg main=MedgDecision args=modules/unbbayes.prs.medg/release-examples/fisher/fisher.ubf modules/unbbayes.prs.medg/release-examples/fisher/fisher.plm -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MEDG ZIP,
     runs it and compares its output with the Output block, on every build (#681, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in MEDG, com os plug-ins MEBN e Protégé de que ele precisa, num download novo do UnBBayes, compila o
    programa desta página com eles, executa-o e confere que ele imprime exatamente a saída mostrada aqui. Veja os
    outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in MEDG e os dois de que ele precisa, da mesma release, descompactados na pasta `plugins/`
  ([Instale o plug-in MEDG](medg.md#instale-o-plug-in-medg)). A pasta `examples/fisher/` do MEDG tem o modelo,
  `fisher.ubf` e `fisher.owl`, e as observações, `fisher.plm` (descritos em [O modelo](medg.md#o-modelo)).

## O programa

Salve-o como `MedgDecision.java` na sua pasta do UnBBayes.

```java title="MedgDecision.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import unbbayes.io.medg.MEDGUBFIO2;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.medg.ssid.SSIDGeneratorBuilder;
import unbbayes.util.Debug;

/** Opens the fisher MEDG, loads the observed fish volumes and asks which catch volume to allow in 2015. */
public class MedgDecision {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        // 1. The MEDG (fisher.ubf, with fisher.owl next to it) and the observations (a PowerLoom file)
        MultiEntityBayesianNetwork medg = quietly(() -> (MultiEntityBayesianNetwork) new MEDGUBFIO2().load(
                new File(args[0])));
        KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
        MEBNQueryService service = new MEBNQueryService();
        service.fillKnowledgeBase(medg, kb);
        kb.loadModule(new File(args[1]), true);
        int findings = 0;
        for (ResidentNode node : medg.getDomainResidentNodes()) {
            kb.fillFindings(node);
            findings += node.getRandomVariableFindingList().size();
        }
        System.out.println("Loaded " + medg.getObjectEntityContainer().getListEntityInstances().size()
                + " entities and " + findings + " findings.");

        // 2. The decision AllowableCatchVolume(NORTHSEA, YEAR2015): the situation-specific influence diagram
        List<Query> queries = new ArrayList<>();   // the SSID generator adds the utility nodes to this list
        queries.add(service.createQuery(medg, "AllowableCatchVolume", "NORTHSEA", "YEAR2015"));
        SSBN ssid = quietly(() -> service.executeQuery(medg, kb, new SSIDGeneratorBuilder().buildSSBNGenerator(),
                queries));
        ProbabilisticNetwork network = ssid.getProbabilisticNetwork();
        System.out.println("A situation-specific influence diagram of " + network.getNodeCount() + " nodes.");

        // 3. The expected utility of each catch volume, and what the observations say about the fish
        print(network, "AllowableCatchVolume__NORTHSEA_YEAR2015", "%.1f");
        print(network, "ActualFishVolume__NORTHSEA_YEAR2015", "%.4f");
    }

    /** Prints a node's states and values: expected utilities for a decision, probabilities otherwise. */
    private static void print(ProbabilisticNetwork network, String name, String format) {
        Node node = network.getNode(name);
        System.out.println(name + ":");
        for (int i = 0; i < node.getStatesSize(); i++) {
            System.out.println(String.format(Locale.ROOT, "  %-8s " + format, node.getStateAt(i),
                    ((TreeVariable) node).getMarginalAt(i)));
        }
    }

    interface Step<T> { T run() throws Exception; }

    /** Runs a step with standard output muted: the loader and the SSID algorithm print a trace there. */
    private static <T> T quietly(Step<T> step) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        try {
            return step.run();
        } finally {
            System.setOut(out);
        }
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes:

```sh
CP="unbbayes.jar:lib/*:$(find plugins -name '*.jar' | tr '\n' ':')"
javac -cp "$CP" MedgDecision.java
java -cp ".:$CP" MedgDecision \
    plugins/unbbayes.prs.medg-<version>/examples/fisher/fisher.ubf \
    plugins/unbbayes.prs.medg-<version>/examples/fisher/fisher.plm
```

`<version>` é a versão do plug-in MEDG, o fim do nome da pasta dele em `plugins/`. No Windows, separe o class
path com `;` em vez de `:`. Na saída de erro, o programa imprime linhas `log4j:WARN`, um stack trace que termina
em "Could not use protege's ontology loader. Using OWLAPI instead..." (o leitor do próprio Protégé precisa de
opções extras do Java; a OWL API lê o arquivo igualmente bem) e linhas "Clash occurred" do PowerLoom. Elas são
inofensivas.

```text title="Output"
Loaded 10 entities and 14 findings.
A situation-specific influence diagram of 19 nodes.
AllowableCatchVolume__NORTHSEA_YEAR2015:
  High     400.0
  Low      300.0
  Medium   301.0
ActualFishVolume__NORTHSEA_YEAR2015:
  High     0.0016
  Low      0.9966
  Medium   0.0018
  absurd   0.0000
```

São os números do passo 4 do [tutorial com o editor](medg.md).

## Como funciona

1. **Abrir o MEDG.** `MEDGUBFIO2` é o leitor **PR-OWL 2 Decision** do editor: ele lê o arquivo `.ubf` e o
   arquivo PR-OWL 2 que ele cita (`fisher.owl`, na mesma pasta), com os nós de decisão e de utilidade, num
   `MultiEntityBayesianNetwork`. As definições PR-OWL que esse arquivo importa vêm do jar do plug-in, não da web.
2. **Carregar as observações.** Como numa consulta MEBN ([o tutorial da API do MEBN](mebn-api.md)), o PowerLoom
   (`PowerLoomKB`) guarda os fatos: `fillKnowledgeBase` põe nele as entidades e as
   variáveis aleatórias do modelo, `loadModule` acrescenta `fisher.plm`, e `fillFindings` copia as evidências de
   volta para o modelo.
3. **Montar o diagrama de influência.** `SSIDGeneratorBuilder` é o **SSID generator** do editor. Dado um nó de
   decisão, ele monta o diagrama de influência específico da situação (SSID): as decisões, os nós de chance e os
   nós de utilidade de que a situação precisa, aqui para os anos de 2012 a 2016. Ele acrescenta os nós de
   utilidade à lista de consultas, então a lista precisa poder crescer (um `ArrayList`). `executeQuery` monta e
   compila o diagrama.
4. **Ler os resultados.** Os valores de um nó de decisão são a utilidade esperada de cada escolha, dadas as
   observações; os de um nó de chance são probabilidades. Os nomes dos nós são
   `<RandomVariable>__<argument>_<argument>`, com as entidades escritas como na base de conhecimento, em
   maiúsculas (o PowerLoom não diferencia maiúsculas de minúsculas).

Neste exemplo, a utilidade de um ano depende só da pesca permitida (100 para High, 1 para Medium, 0 para Low),
então High sempre tem a maior utilidade esperada; as observações mudam o peixe, não a escolha. Um modelo cuja
utilidade também olhe para `ActualFishVolume` pesaria a pesca contra o peixe que sobra.

## Próximos passos

- [Um primeiro modelo MEBN e uma consulta com a API](mebn-api.md): os mesmos passos para um modelo sem decisões.
- [Tomar uma decisão com um diagrama de influência com a API](diagramas-de-influencia-api.md): decisões numa
  única rede.
