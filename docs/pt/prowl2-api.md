# Uma ontologia PR-OWL 2 com a API

Em [Um primeiro modelo MEBN e uma consulta](mebn.md) a MTheory (o modelo MEBN) e a situação são dois arquivos:
uma ontologia PR-OWL e uma base de conhecimento do PowerLoom. O *PR-OWL 2* junta os dois numa só ontologia
OWL 2. As variáveis aleatórias da MTheory ficam ligadas às classes e propriedades da ontologia, e a situação
são os próprios indivíduos e fatos da ontologia, de modo que um raciocinador OWL responde às perguntas que a
MEBN faz sobre ela. O plug-in **PR-OWL 2 em modo texto** lê uma ontologia assim e roda consultas MEBN nela sem
o editor. Neste tutorial você consulta a ontologia *Vehicle identification* (identificação de veículos) a
partir de um programa Java e depois com o comando pronto do plug-in. Leva uns quinze minutos. Mais dois
programas, no fim, fazem o mesmo com os outros plug-ins PR-OWL 2:
[Protégé](#com-o-plug-in-protégé) e [PR-OWL 2 RL](#com-o-plug-in-pr-owl-2-rl).

*In English: [A PR-OWL 2 ontology with the API](../tutorials/prowl2-api.md).
A mesma consulta no editor MEBN: [Uma ontologia PR-OWL 2 no editor MEBN](prowl2.md).*

<!-- api-tutorial: plugin=unbbayes.prs.mebn.ontology.prowl2.textmode main=Prowl2Query args=modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/VehicleIdentification/VehicleIdentification.owl -->
<!-- tutorial-test: unbbayes.docs.Prowl2PageTest -->
<!-- run-api-tutorials.sh compiles and runs the program below on the installed plug-in and compares its output
     with the Output block; Prowl2PageTest (text-mode module) runs the same query and checks the table of
     results (#421, #443). -->

!!! success "Verificado por um teste"
    A cada build,
    [`Prowl2PageTest`](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/docs/Prowl2PageTest.java)
    roda a consulta de novo e confere a tabela de resultados, e `tools/plugin-check/run-api-tutorials.sh`
    compila e executa o programa sobre o plug-in instalado e confere que ele imprime exatamente a saída mostrada
    aqui. Ele faz o mesmo com os programas do Protégé e do PR-OWL 2 RL, sobre os ZIPs desses plug-ins. Veja os
    outros em [Tutoriais](../tutorials/index.md).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases),
  descompactado: `unbbayes.jar` e a pasta `lib/`.
- Dois plug-ins da mesma release, descompactados na pasta `plugins/`: o plug-in MEBN,
  `unbbayes.prs.mebn-<version>-dist.zip`, e o plug-in em modo texto,
  `unbbayes.prs.mebn.ontology.prowl2.textmode-<version>-dist.zip`. A pasta do plug-in em modo texto,
  `plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-<version>/`, tem as classes dele, a OWL API e o
  raciocinador HermiT em `lib/`, e o exemplo em `resources/VehicleIdentification/`.

## A ontologia

`VehicleIdentification.owl`
([código-fonte](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/VehicleIdentification/VehicleIdentification.owl))
é um pequeno problema de vigilância. Um relatório de sensor diz que tipo de objeto viu e a que velocidade ele
se movia; o terreno e o tempo da região mudam o quanto se pode confiar no relatório. A MTheory,
*VehiclesIdentification_MTheory*, tem 6 MFrags e 12 variáveis aleatórias, como **ObjectType(obj)** (veículo de
esteiras, veículo de rodas ou não veículo), **ImageTypeReport(rpt)**, **MTI(rpt, t)** (a velocidade que um
indicador de alvo móvel informa) e **TerrainType(rgn)**. A ontologia também guarda uma situação: o relatório
**Rpt1** é sobre o objeto **Obj1** na região **Rgn1**, a imagem diz *Tracked* (de esteiras), a velocidade em
T1 é *Slow* (lenta) e o terreno é *VeryRough* (muito acidentado). Mantenha `VehicleIdentification.ubf` e
`catalog-v001.xml` ao lado dela: o primeiro guarda o desenho do editor; o segundo faz a importação da
ontologia superior do PR-OWL 2 apontar para a cópia local `../pr-owl2.owl`, para que nada seja baixado.

Que tipo de objeto é Obj1? A consulta **ObjectType(Obj1)** monta uma SSBN (a rede bayesiana específica da
situação) de 7 nós. As evidências vêm dos fatos da ontologia; a resposta é *Tracked*, com 96,84 %:

| Nó | Estado mais provável | Probabilidade |
|---|---|---|
| ObjectType__Obj1 | Tracked | **96,84 %** |
| ImageTypeReport__Rpt1 | Tracked | 100,00 % |
| MTI__Rpt1_T1 | Slow | 100,00 % |
| TerrainType__Rgn1 | VeryRough | 100,00 % |
| Speed__Obj1_T1 | Slow | 72,08 % |
| Speed__Obj1_T0 | Medium | 50,38 % |
| Weather__Rgn1 | Clear | 79,25 % |

Os três nós a 100 % são as evidências. Sem elas, a probabilidade a priori da MTheory para um objeto seria bem
menos certa: o relatório de uma imagem de veículo de esteiras, de um objeto que se move devagar num terreno
muito acidentado, é o que torna *Tracked* provável.

## O programa

Salve-o como `Prowl2Query.java` na sua pasta do UnBBayes. Ele faz o que o comando do plug-in faz (veja
[O comando pronto](#o-comando-pronto)) e imprime o resultado ordenado, em porcentagem.

```java title="Prowl2Query.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/** Opens a PR-OWL 2 ontology, uses the facts it holds as findings, and asks what kind of object Obj1 is. */
public class Prowl2Query {

    public static void main(String[] args) throws Exception {
        Debug.setDebug(false);
        File owl = new File(args[0]);
        // 1. The MTheory, read from the OWL file (the .ubf next to it only keeps the editor's layout)
        MultiEntityBayesianNetwork mtheory = OWLAPICompatiblePROWL2IO.newInstance().loadMebn(owl);
        System.out.println("MTheory " + mtheory.getName() + ": " + mtheory.getMFragList().size() + " MFrags, "
                + mtheory.getDomainResidentNodes().size() + " random variables.");

        // 2. The knowledge base: the individuals and facts of the same ontology, reasoned over with OWL
        PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
        KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
        kb = runner.createKnowledgeBase(kb, mtheory);
        kb.loadModule(owl, true);
        kb = runner.fillFindings(mtheory, kb);

        // 3. The query ObjectType(Obj1); the SSBN algorithm prints a trace, so standard output is muted meanwhile
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        ProbabilisticNetwork ssbn;
        try {
            ssbn = runner.executeQueryLaskeyAlgorithm(
                    Collections.singletonList(runner.buildQuery(mtheory, "ObjectType", "Obj1")), kb, mtheory);
        } finally {
            System.setOut(out);
        }
        System.out.println("ObjectType(Obj1), an SSBN of " + ssbn.getNodeCount() + " nodes:");
        print(ssbn);
    }

    /** Prints every state of every node of the SSBN, in percent, sorted by node name. */
    private static void print(ProbabilisticNetwork ssbn) {
        List<String> lines = new ArrayList<String>();
        for (Node node : ssbn.getNodes()) {
            ProbabilisticNode n = (ProbabilisticNode) node;
            for (int s = 0; s < n.getStatesSize(); s++) {
                lines.add(String.format(Locale.ROOT, "  %-22s %-10s %6.2f %%",
                        n.getName(), n.getStateAt(s), 100 * n.getMarginalAt(s)));
            }
        }
        Collections.sort(lines);
        for (String line : lines) {
            System.out.println(line);
        }
    }
}
```

Três objetos fazem o trabalho:

- `OWLAPICompatiblePROWL2IO` lê a MTheory da ontologia com a OWL API.
- `PROWL2KnowledgeBaseBuilder` cria uma base de conhecimento que responde às perguntas da MEBN (quais
  indivíduos existem, quais fatos valem) a partir da mesma ontologia, com um raciocinador OWL, em vez de um
  arquivo do PowerLoom.
- `PROWL2TextModeRunner` transforma os fatos da base de conhecimento em evidências (`fillFindings`), monta a
  consulta (`buildQuery`) e roda o algoritmo de SSBN de Laskey (`executeQueryLaskeyAlgorithm`), como o editor
  MEBN faz.

## Compile e execute

Na sua pasta do UnBBayes, com cada `<version>` trocado pela versão do plug-in (o nome da pasta dele em
`plugins/`):

```sh
M=plugins/unbbayes.prs.mebn-<version>
T=plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-<version>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*:$T/*:$T/lib/*" Prowl2Query.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*:$T/*:$T/lib/*" Prowl2Query \
    $T/resources/VehicleIdentification/VehicleIdentification.owl
```

No Windows, separe o class path com `;` em vez de `:`. As bibliotecas imprimem algumas linhas `SLF4J` na saída
de erro; elas são inofensivas.

```text title="Output"
MTheory VehiclesIdentification_MTheory: 6 MFrags, 12 random variables.
ObjectType(Obj1), an SSBN of 7 nodes:
  ImageTypeReport__Rpt1  NonVehicle   0.00 %
  ImageTypeReport__Rpt1  Tracked    100.00 %
  ImageTypeReport__Rpt1  Wheeled      0.00 %
  ImageTypeReport__Rpt1  absurd       0.00 %
  MTI__Rpt1_T1           Fast         0.00 %
  MTI__Rpt1_T1           Medium       0.00 %
  MTI__Rpt1_T1           NoReport     0.00 %
  MTI__Rpt1_T1           Slow       100.00 %
  MTI__Rpt1_T1           absurd       0.00 %
  ObjectType__Obj1       NonVehicle   1.14 %
  ObjectType__Obj1       Tracked     96.84 %
  ObjectType__Obj1       Wheeled      2.02 %
  ObjectType__Obj1       absurd       0.00 %
  Speed__Obj1_T0         Fast         0.00 %
  Speed__Obj1_T0         Medium      50.38 %
  Speed__Obj1_T0         Slow        49.62 %
  Speed__Obj1_T0         Stationary   0.00 %
  Speed__Obj1_T0         VeryFast     0.00 %
  Speed__Obj1_T0         absurd       0.00 %
  Speed__Obj1_T1         Fast         0.83 %
  Speed__Obj1_T1         Medium      26.85 %
  Speed__Obj1_T1         Slow        72.08 %
  Speed__Obj1_T1         Stationary   0.24 %
  Speed__Obj1_T1         VeryFast     0.00 %
  Speed__Obj1_T1         absurd       0.00 %
  TerrainType__Rgn1      OffRoad      0.00 %
  TerrainType__Rgn1      Road         0.00 %
  TerrainType__Rgn1      VeryRough  100.00 %
  TerrainType__Rgn1      absurd       0.00 %
  Weather__Rgn1          Clear       79.25 %
  Weather__Rgn1          Cloudy      20.75 %
  Weather__Rgn1          absurd       0.00 %
```

Todo nó tem um estado *absurd*. A MEBN o acrescenta para dizer "esta variável aleatória não se aplica a estes
argumentos" (por exemplo, a velocidade de algo que não é um objeto); aqui ele fica sempre em 0 %.

## O comando pronto

O plug-in tem os mesmos passos num comando, `PROWL2TextModeRunner`, que recebe a ontologia, a variável
aleatória e os argumentos dela:

```sh
java -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*:$T/*:$T/lib/*" unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner \
    $T/resources/VehicleIdentification/VehicleIdentification.owl ObjectType Obj1
```

Ele imprime primeiro o rastro do algoritmo de SSBN, depois cada nó com suas probabilidades como frações, na
ordem da SSBN, por exemplo `State = Tracked, prob = 0.9683617` abaixo de `ObjectType(Obj1) (ObjectType__Obj1)`:
os mesmos números de antes. Ele responde a uma consulta por execução. Use-o para experimentar uma consulta numa
ontologia; use a API, como no programa, para rodar várias consultas ou ler os resultados no código.

## No editor MEBN

Com o plug-in em modo texto instalado, **Arquivo > Abrir** (*File > Open*) também abre arquivos PR-OWL 2 no
editor MEBN, e a mesma consulta lá dá a mesma resposta: veja
[Uma ontologia PR-OWL 2 no editor MEBN](prowl2.md).

## Com o plug-in Protégé

O plug-in **PR-OWL 2 Protégé** tem o próprio leitor, **UnBBayes File with PR-OWL 2.0**, e a própria base de
conhecimento, **Protégé reasoners (for PR-OWL 2)**, os dois construídos sobre o editor Protégé 4.1 que ele
embute ([O editor Protégé](prowl2.md#o-editor-protégé) no tutorial do editor). Este programa faz a mesma
pergunta com eles: abre `VehicleIdentification.ubf` da pasta do plug-in e imprime o estado mais provável de
cada nó.

<!-- api-tutorial: plugin=unbbayes.gui.mebn.ontology.protege main=ProtegeQuery jvm=--add-opens=java.base/java.security=ALL-UNNAMED,--add-opens=java.base/java.net=ALL-UNNAMED display=yes dir=download args=plugins/unbbayes.gui.mebn.ontology.protege-*/examples/VehicleIdentification/VehicleIdentification.ubf -->
<!-- run-api-tutorials.sh runs this program on the installed Protégé ZIP, with the MEBN plug-in it needs, in the
     download's folder and with a display (xvfb-run on CI): see the known issues (#691, #694). -->

Você precisa do plug-in MEBN e do plug-in Protégé, `unbbayes.gui.mebn.ontology.protege-<version>-dist.zip`,
descompactados em `plugins/`. A pasta do Protégé tem o jar do plug-in, os bundles do próprio Protégé em
`resources/` e o exemplo em `examples/VehicleIdentification/`. Salve o programa como `ProtegeQuery.java`.

```java title="ProtegeQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** Opens VehicleIdentification.ubf with the Protégé plug-in and asks what kind of object Obj1 is. */
public class ProtegeQuery {

    public static void main(String[] args) {
        // Protégé sends System.err to its own log, and its threads keep Java running: report a failure on the
        // real error output and end with an exit code
        PrintStream err = System.err;
        try {
            run(args);
        } catch (Throwable t) {
            t.printStackTrace(err);
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run(String[] args) throws Exception {
        Debug.setDebug(false);
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));   // the reader and the query print traces
        ProbabilisticNetwork ssbn;
        try {
            // 1. Open the MTheory with the reader "UnBBayes File with PR-OWL 2.0"
            MultiEntityBayesianNetwork mtheory =
                    (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(new File(args[0]));
            // 2. The knowledge base "Protégé reasoners (for PR-OWL 2)", over the same ontology
            KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
            // 3. The query ObjectType(Obj1), with the Default Algorithm
            LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
            for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION,
                    LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE,
                    LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
                parameters.setParameterValue(step, "true");
            }
            MEBNQueryService service = new MEBNQueryService();
            service.setPolymorphismEnabled(true);   // Obj1 is an Object: a subclass of the argument's type
            SSBN result = service.executeQuery(mtheory, kb, new LaskeySSBNGenerator(parameters),
                    Collections.singletonList(service.createQuery(mtheory, "ObjectType", "Obj1")));
            ssbn = result.getProbabilisticNetwork();
        } finally {
            System.setOut(out);
        }

        // 4. Each node's most probable state, sorted by name; the findings are at 100 %
        System.out.println("An SSBN of " + ssbn.getNodeCount() + " nodes:");
        List<String> lines = new ArrayList<>();
        for (Node node : ssbn.getNodes()) {
            ProbabilisticNode n = (ProbabilisticNode) node;
            int best = 0;
            for (int s = 1; s < n.getStatesSize(); s++) {
                if (n.getMarginalAt(s) > n.getMarginalAt(best)) {
                    best = s;
                }
            }
            lines.add(String.format(Locale.ROOT, "  %-22s %-10s %6.2f %%", n.getName(), n.getStateAt(best),
                    100 * n.getMarginalAt(best)));
        }
        Collections.sort(lines);
        lines.forEach(System.out::println);
    }
}
```

O kit do editor Protégé roda num framework OSGi (Felix) que precisa de coisas que um simples `java -cp` não dá,
e que o editor recebe do `unbbayes.sh` e do carregador de plug-ins: as opções `--add-opens` abaixo, uma tela
e um class path na ordem certa. O jar do próprio plug-in Protégé tem de vir antes dos jars da pasta `lib/`
dele (ele substitui algumas das classes deles), e os bundles do Protégé, em `resources/protege/`, também têm
de estar lá. Rode-o na sua pasta do UnBBayes:

```sh
M=plugins/unbbayes.prs.mebn-<version>
P=plugins/unbbayes.gui.mebn.ontology.protege-<version>
CP="unbbayes.jar:lib/*:$M/*:$M/lib/*:$P/*:$P/lib/*:$(find $P/resources -name '*.jar' | tr '\n' ':'):$P/resources"
javac -cp "$CP" ProtegeQuery.java
java --add-opens java.base/java.security=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED \
    -cp ".:$CP" ProtegeQuery $P/examples/VehicleIdentification/VehicleIdentification.ubf
```

Leva uns vinte segundos. Num computador sem tela, como um servidor, rode-o numa tela virtual,
`xvfb-run -a java ...`: sem tela o leitor não consegue iniciar o Protégé e falha
([#694](https://github.com/UnBBayes/unbbayes/issues/694)). Se o class path estiver em outra ordem, o Protégé
abre a janela de boas-vindas e pergunta, numa janela, onde encontrar a ontologia superior do PR-OWL 2, e o
programa fica esperando.

```text title="Output"
An SSBN of 7 nodes:
  ImageTypeReport__Rpt1  Tracked    100.00 %
  MTI__Rpt1_T1           Slow       100.00 %
  ObjectType__Obj1       Tracked     96.84 %
  Speed__Obj1_T0         Medium      50.38 %
  Speed__Obj1_T1         Slow        72.08 %
  TerrainType__Rgn1      VeryRough  100.00 %
  Weather__Rgn1          Clear       79.25 %
```

A mesma SSBN do programa acima, e a linha da tabela em
[O editor Protégé](prowl2.md#o-editor-protégé): 7 nós, Tracked 96,84 %.

1. **Abrir.** `UbfIO2` é o leitor **UnBBayes File with PR-OWL 2.0**. Ele inicia o kit do editor Protégé e
   carrega nele a ontologia que o arquivo `.ubf` indica.
2. **A base de conhecimento.** `PROWL2KnowledgeBaseBuilder.buildKB(mtheory, null)` dá a base de conhecimento
   **Protégé reasoners (for PR-OWL 2)**, com o raciocinador padrão dela, o HermiT, sobre a ontologia que o
   leitor carregou.
3. **Consulta.** Como no programa acima, com `setPolymorphismEnabled(true)`: `Obj1` é declarado um `Object`,
   uma subclasse do tipo do argumento.
4. **Saída.** O framework do Protégé mantém threads rodando e manda o `System.err` para o próprio log; o
   programa imprime uma falha na saída de erro real e termina com `System.exit`.

## Com o plug-in PR-OWL 2 RL

O plug-in **PR-OWL 2 RL** guarda a situação num repositório de triplas, o GraphDB no
[tutorial do editor](prowl2.md#pr-owl-2-rl), e faz a ele consultas SPARQL. Um programa pode dar à base de
conhecimento dele qualquer repositório que implemente `unbbayes.triplestore.Triplestore`. Este põe os mesmos
três arquivos num repositório em memória (o `MemoryStore` do Sesame, que vem com o plug-in), então não precisa
do GraphDB, e pergunta se `procurement1` é suspeita.

<!-- api-tutorial: plugin=unbbayes.gui.mebn.prowl2rl main=Prowl2RlQuery jvm=--add-opens=java.base/java.security=ALL-UNNAMED,--add-opens=java.base/java.net=ALL-UNNAMED display=yes dir=download args=plugins/unbbayes.gui.mebn.prowl2rl-* -->

Você precisa dos plug-ins MEBN, Protégé e PR-OWL 2 RL, descompactados em `plugins/`. A pasta do RL,
`plugins/unbbayes.gui.mebn.prowl2rl-<version>/`, tem o modelo e a situação em `examples/` e as definições do
PR-OWL 2 RL em `pr-owl/`. O programa recebe essa pasta, e a própria pasta entra no class path, para que o
leitor encontre `pr-owl/pr-owl2rl.owl` ali em vez de buscá-lo na web (#695). Salve-o como
`Prowl2RlQuery.java`.

```java title="Prowl2RlQuery.java"
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import org.openrdf.model.Literal;
import org.openrdf.model.URI;
import org.openrdf.model.Value;
import org.openrdf.query.Binding;
import org.openrdf.query.BindingSet;
import org.openrdf.query.QueryLanguage;
import org.openrdf.query.TupleQueryResult;
import org.openrdf.repository.RepositoryConnection;
import org.openrdf.repository.sail.SailRepository;
import org.openrdf.rio.RDFFormat;
import org.openrdf.sail.memory.MemoryStore;

import unbbayes.io.mebn.UbfIO2RL;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.triplestore.Triplestore;
import unbbayes.util.Debug;

/** Asks whether procurement1 is suspicious, with the PR-OWL 2 RL plug-in and an in-memory triple store. */
public class Prowl2RlQuery {

    public static void main(String[] args) {
        // Protégé sends System.err to its own log, and its threads keep Java running: report a failure on the
        // real error output and end with an exit code
        PrintStream err = System.err;
        try {
            run(args);
        } catch (Throwable t) {
            t.printStackTrace(err);
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run(String[] args) throws Exception {
        Debug.setDebug(false);
        File folder = new File(args[0]);   // the plug-in's folder: examples/ and pr-owl/
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream()));   // the reader and the query print traces
        ProbabilisticNetwork ssbn;
        try {
            // 1. Open the model with the reader "UnBBayes File with PR-OWL 2 RL"
            MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2RL.getInstance()
                    .load(new File(folder, "examples/FraudInPublicProcurement.ubf"));
            // 2. The knowledge base "Triplestore Reasoner", on a store in memory instead of GraphDB, with the
            //    three files the GUI tutorial loads into GraphDB
            TriplestoreKnowledgeBase kb = (TriplestoreKnowledgeBase) TriplestoreKnowledgeBase.getInstance(mtheory);
            kb.getTriplestoreController().setTriplestore(new MemoryTriplestore(
                    new File(folder, "pr-owl/pr-owl2rl.owl"),
                    new File(folder, "examples/FraudInPublicProcurement.owl"),
                    new File(folder, "examples/FraudInPublicProcurement-data.ttl")));
            // 3. The query isSuspiciousProcurement(procurement1), with the Default Algorithm
            LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
            for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION,
                    LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE,
                    LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
                parameters.setParameterValue(step, "true");
            }
            MEBNQueryService service = new MEBNQueryService();
            service.setPolymorphismEnabled(true);
            SSBN result = service.executeQuery(mtheory, kb, new LaskeySSBNGenerator(parameters),
                    Collections.singletonList(service.createQuery(mtheory, "isSuspiciousProcurement",
                            "procurement1")));
            ssbn = result.getProbabilisticNetwork();
        } finally {
            System.setOut(out);
        }

        // 4. P(true) of the query and of the reasons for suspicion
        System.out.println("An SSBN of " + ssbn.getNodeCount() + " nodes:");
        for (String node : new String[] { "isSuspiciousProcurement__procurement1", "ownsSuspendedEnterprise__person1",
                "isCompetitionCompromised__procurement1", "hasSuspiciousCommittee__procurement1",
                "hasRelatedParticipants__procurement1", "hasMemberRelatedToParticipant__procurement1" }) {
            ProbabilisticNode n = (ProbabilisticNode) ssbn.getNode(node);
            System.out.println(String.format(Locale.ROOT, "  P(%s = true) = %.2f %%", node,
                    100 * n.getMarginalAt(n.getStateIndex("true"))));
        }
    }

    /**
     * A triple store in memory (Sesame's MemoryStore), in place of a GraphDB repository: it loads RDF/XML and
     * Turtle files and answers the knowledge base's SPARQL queries.
     */
    static class MemoryTriplestore implements Triplestore {

        private final RepositoryConnection connection;

        MemoryTriplestore(File... files) throws Exception {
            SailRepository repository = new SailRepository(new MemoryStore());
            repository.initialize();
            connection = repository.getConnection();
            for (File file : files) {
                RDFFormat format = file.getName().endsWith(".ttl") ? RDFFormat.TURTLE : RDFFormat.RDFXML;
                connection.add(file, file.toURI().toString(), format);
            }
            // GraphDB's OWL 2 RL rules make every individual owl:sameAs itself; the queries rely on that
            connection.prepareUpdate(QueryLanguage.SPARQL,
                    "INSERT { ?x <http://www.w3.org/2002/07/owl#sameAs> ?x } WHERE { ?x a ?type . FILTER isIRI(?x) }")
                    .execute();
        }

        @Override
        public List<String[]> executeSelectQuery(String query) {
            List<String[]> rows = new ArrayList<>();
            try {
                TupleQueryResult result = connection.prepareTupleQuery(QueryLanguage.SPARQL, query).evaluate();
                while (result.hasNext()) {
                    BindingSet tuple = result.next();
                    List<String> row = new ArrayList<>();
                    for (Iterator<Binding> it = tuple.iterator(); it.hasNext();) {
                        Value value = it.next().getValue();
                        row.add(value instanceof URI ? value.toString() : ((Literal) value).getLabel());
                    }
                    rows.add(row.toArray(new String[0]));
                }
                result.close();
            } catch (Exception e) {
                throw new IllegalStateException(query, e);
            }
            return rows;
        }

        @Override
        public boolean executeAskQuery(String query) {
            try {
                return connection.prepareBooleanQuery(QueryLanguage.SPARQL, query).evaluate();
            } catch (Exception e) {
                throw new IllegalStateException(query, e);
            }
        }

        @Override public void setParameterValue(String parameter, String value) { }
        @Override public String getRepositoryURI() { return "memory:"; }
        @Override public boolean connectRemoteRepository() { return true; }
        @Override public boolean isConnected() { return true; }
        @Override public void shutdown() { }
        @Override public void iterateNamespaces() { }
    }
}
```

Compile e execute como o programa do Protégé, com os jars e a pasta do plug-in RL depois dos do MEBN e do
Protégé:

```sh
M=plugins/unbbayes.prs.mebn-<version>
P=plugins/unbbayes.gui.mebn.ontology.protege-<version>
R=plugins/unbbayes.gui.mebn.prowl2rl-<version>
CP="unbbayes.jar:lib/*:$M/*:$M/lib/*:$P/*:$P/lib/*:$(find $P/resources -name '*.jar' | tr '\n' ':'):$P/resources"
CP="$CP:$R/*:$R/lib/*:$R"
javac -cp "$CP" Prowl2RlQuery.java
java --add-opens java.base/java.security=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED \
    -cp ".:$CP" Prowl2RlQuery plugins/unbbayes.gui.mebn.prowl2rl-<version>
```

```text title="Output"
An SSBN of 26 nodes:
  P(isSuspiciousProcurement__procurement1 = true) = 70.12 %
  P(ownsSuspendedEnterprise__person1 = true) = 100.00 %
  P(isCompetitionCompromised__procurement1 = true) = 0.28 %
  P(hasSuspiciousCommittee__procurement1 = true) = 0.87 %
  P(hasRelatedParticipants__procurement1 = true) = 0.22 %
  P(hasMemberRelatedToParticipant__procurement1 = true) = 0.22 %
```

Os números são os do tutorial do editor: a consulta e os motivos de suspeita, com o GraphDB ou com este
repositório.

1. **Abrir.** `UbfIO2RL` é o leitor **UnBBayes File with PR-OWL 2 RL**.
2. **O repositório.** `TriplestoreKnowledgeBase.getInstance(mtheory)` é o **Triplestore Reasoner**; o
   `setTriplestore` do controlador dele recebe o repositório. O repositório do próprio plug-in,
   `SAILTriplestore`, se conecta a um repositório do GraphDB (ou de qualquer Sesame), como **Connect** faz na
   interface gráfica. O repositório em memória daqui carrega os arquivos; o GraphDB também aplica as regras do
   OWL 2 RL, e a única inferência que estas consultas precisam delas, que cada indivíduo é `owl:sameAs` de si
   mesmo, o repositório acrescenta com uma atualização SPARQL.
3. **Consulta.** Como acima: `isSuspiciousProcurement(procurement1)`, com polimorfismo.

## Problemas conhecidos

- [#557](https://github.com/UnBBayes/unbbayes/issues/557): o algoritmo de SSBN imprime um longo rastro na saída
  padrão; o programa o silencia durante a consulta.
- [#694](https://github.com/UnBBayes/unbbayes/issues/694): sem tela, o leitor do plug-in Protégé volta para a
  OWL API e não consegue ler `VehicleIdentification.owl`; o programa do Protégé precisa de uma tela (ou do
  `xvfb-run`).
- [#695](https://github.com/UnBBayes/unbbayes/issues/695): sem a pasta do plug-in RL no class path, o leitor
  não encontra `pr-owl/pr-owl2rl.owl`, busca-o em pr-owl.org, recebe uma página web, e o Protégé fica esperando
  num diálogo "Load Error". Ponha a pasta no class path, como acima.

## Próximos passos

- [Uma ontologia PR-OWL 2 no editor MEBN](prowl2.md): a mesma consulta, no editor.
- [Um primeiro modelo MEBN e uma consulta](mebn.md): MEBN no editor, com uma MTheory PR-OWL 1 e uma situação
  do PowerLoom.
- [The PR-OWL 2 text-mode plug-in](../wiki/the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md) (em
  inglês): as notas antigas sobre os recursos de editor do plug-in.
- [PR-OWL](https://www.pr-owl.org/): a linguagem e a ontologia superior do PR-OWL 2.
