# Aprender uma rede a partir de dados com a API

Este é o tutorial [Aprender uma rede a partir de dados](aprendizagem.md) sem o editor: um programa Java que lê
os mesmos 1.000 pacientes, aprende a estrutura e as tabelas de probabilidade com as mesmas configurações e faz
à rede aprendida a mesma pergunta. Use-o para aprender redes nos seus próprios programas, ou a partir de muitos
arquivos de dados de uma vez.

*In English: [Learn a network from data with the API](../tutorials/learning-api.md).*

<!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Learning ZIP,
     runs it and compares its output with the Output block, on every build (#414, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in de aprendizagem num download novo do UnBBayes, compila o programa desta página com ele, executa-o e
    verifica que ele imprime exatamente a saída mostrada aqui. Os outros estão em
    [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in de aprendizagem, `unbbayes.learning-<version>-dist.zip` da mesma release, descompactado na pasta
  `plugins/` ([Instale o plug-in de aprendizagem](aprendizagem.md#instale-o-plug-in-de-aprendizagem)). O seu jar,
  `plugins/unbbayes.learning-<version>/unbbayes.learning-<version>.jar`, tem as classes de aprendizagem, e a sua
  pasta `examples/` tem os dados, `Chest_Clinic.txt` (descritos em [Os dados](aprendizagem.md#os-dados)).

## O programa

Salve-o como `LearnFromData.java` na sua pasta do UnBBayes.

```java title="LearnFromData.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Learns a Bayesian network from Chest_Clinic.txt, then asks it a question. */
public class LearnFromData {

    public static void main(String[] args) throws Exception {
        // 1. Read the data: one case per line, one column per variable, the names in the first line
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        System.out.println("Read " + reader.getCaseNumber() + " cases of "
                + reader.getVariablesList().size() + " variables.");

        // 2. Learn the structure with K2 and the MDL metric on the column order (Tools > Learning
        //    defaults to GES with BIC since Learning 1.15.0, #1083)
        TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
        learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber(), reader.isCompacted());
        learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "K2", "MDL", "" });
        learner.buildNet(true);

        // 3. Learn the probability tables of that structure from the same data
        learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber());
        ProbabilisticNetwork net = learner.getLearnedNet();
        System.out.println("Learned arcs:");
        for (Edge arc : net.getEdges()) {
            System.out.println("  " + arc.getOriginNode().getName() + " -> " + arc.getDestinationNode().getName());
        }

        // 4. Compile: the probability of every state before any evidence
        JunctionTreeAlgorithm inference = new JunctionTreeAlgorithm(net);
        inference.run();
        float[][] before = new float[net.getNodeCount()][];
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            before[i] = new float[node.getStatesSize()];
            for (int s = 0; s < node.getStatesSize(); s++) {
                before[i][s] = node.getMarginalAt(s);
            }
        }

        // 5. Enter an abnormal X-ray and propagate it
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("XRay");
        xray.addFinding(stateIndex(xray, "Abnormal"));
        inference.propagate();

        System.out.println("Probabilities before and after the evidence XRay = Abnormal:");
        System.out.println(String.format("%-12s %-10s %8s %10s", "Node", "State", "Before", "After"));
        for (int i = 0; i < net.getNodeCount(); i++) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
            for (int s = 0; s < node.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "%-12s %-10s %6.2f %% %8.2f %%",
                        node.getName(), node.getStateAt(s), 100 * before[i][s], 100 * node.getMarginalAt(s)));
            }
        }
    }

    private static int stateIndex(ProbabilisticNode node, String state) {
        for (int i = 0; i < node.getStatesSize(); i++) {
            if (node.getStateAt(i).equals(state)) {
                return i;
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + state);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*" LearnFromData.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*" LearnFromData \
    plugins/unbbayes.learning-<version>/examples/Chest_Clinic.txt
```

No Windows, separe o class path com `;` em vez de `:`. O programa imprime antes algumas linhas `log4j:WARN` na
saída de erro; elas são inofensivas.

```text title="Output"
Read 1000 cases of 8 variables.
Learned arcs:
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  Cance -> Dispneia
Probabilities before and after the evidence XRay = Abnormal:
Node         State        Before      After
Asia         No_Visit    98.90 %    98.90 %
Asia         Visit        1.10 %     1.10 %
Tuberculose  Absent      99.30 %    95.22 %
Tuberculose  Present      0.70 %     4.78 %
Fumante      Smoker      48.70 %    62.93 %
Fumante      NonSmoker   51.30 %    37.07 %
Cance        Absent      94.02 %    53.44 %
Cance        Present      5.98 %    46.56 %
TbOrca       False       93.47 %    48.14 %
TbOrca       True         6.53 %    51.86 %
XRay         Normal      87.79 %     0.00 %
XRay         Abnormal    12.21 %   100.00 %
Bronquite    Present     43.92 %    48.02 %
Bronquite    Absent      56.08 %    51.98 %
Dispneia     Present     41.67 %    58.36 %
Dispneia     Absent      58.33 %    41.64 %
```

Este programa aprende com **K2** e MDL; o [tutorial com a interface](aprendizagem.md) aprende com **GES** e BIC, o
padrão de **Ferramentas > Aprendizagem** desde o Learning 1.15.0. Por isso os dois dão resultados diferentes, e cada
um está certo para o seu algoritmo: o GES deixa Cance — Fumante e Fumante — Bronquite sem direção (arcos tracejados
no [passo 3](aprendizagem.md#3-confira-a-estrutura-aprendida)), e depois de XRay = Abnormal dá Cance = Present
46,17 % ([passo 4](aprendizagem.md#4-aprenda-as-probabilidades-e-use-a-rede)), onde este programa dá 46,56 %.
Compare uma execução deste programa com a saída acima, e o editor com os passos dele. Escolher *Scoring*, *K2* e
*MDL* na janela do algoritmo roda o mesmo aprendizado deste programa (ela passa as mesmas quatro strings; veja o
passo 2 de *Como funciona* abaixo). Para aprender com GES em código, veja
[GES: busca entre classes de equivalência](#ges-busca-entre-classes-de-equivalência) abaixo ([#2572](https://github.com/UnBBayes/unbbayes/issues/2572)).

## Como funciona

1. **Leia os dados.** `TextModeConstructionController` lê o arquivo: a primeira linha dá os nomes das
   variáveis, cada uma das outras linhas um caso. Ele cria um `LearningNode` por coluna, cujos estados são os
   valores dessa coluna, e uma matriz de índices de estados. O segundo argumento, `null` aqui, pode ser uma rede
   cujos nós fixam os estados que cada variável pode ter. Desde a versão 1.15.0 ele também lê arquivos
   separados por vírgulas com linha de cabeçalho; veja [Leia um arquivo CSV](#leia-um-arquivo-csv).
2. **Aprenda a estrutura.** `TextModeLearningToolkit` é o código de aprendizagem de **Ferramentas >
   Aprendizagem** (*Tools > Learning*) sem as suas janelas. `setParadigmAlgorithmMetricParam` recebe as escolhas
   da janela do algoritmo: o paradigma (`Scoring` ou `IC`), o algoritmo (`K2`, `B`, `HillClimbing`, `Tabu`,
   `GES`, `GES_DAG` ou `MMHC`; `CBL-A`, `CBL-B`, `PC-stable` ou `PC-stable-DAG` para IC; desde a versão 1.15.0,
   o CBL-B sem ordem das variáveis orienta as suas arestas de modo que nenhum ciclo dirigido apareça,
   [#391](https://github.com/UnBBayes/unbbayes/issues/391)), a métrica (`MDL`, `GH`, `GHS`, `BDEU`, `BIC`, `AIC`
   ou `K2`) e um parâmetro (vazio para o padrão). O K2 segue a ordem das colunas e só mantém um pai se a
   pontuação sobe mais que 10 elevado ao parâmetro; `BIC`, `AIC` e `K2` são logaritmos naturais, 2,3 vezes o
   `MDL` e o `GH`, de base 10, então o mesmo limiar deixa passar mais arcos. Veja
   [Escolha a pontuação e a busca](#escolha-a-pontuação-e-a-busca).
   `buildNet(true)` acrescenta os arcos aos nós de aprendizagem. Em código nada é escolhido por você: o programa
   passa as quatro strings. **Ferramentas > Aprendizagem** começa no GES com BIC desde a versão 1.15.0, o melhor
   algoritmo isolado no benchmark, e avisa antes de rodar o K2 numa ordem das variáveis que ninguém escolheu
   ([#1083](https://github.com/UnBBayes/unbbayes/issues/1083)). Este programa mantém o K2 porque a ordem das
   colunas de Chest_Clinic.txt segue as causas. As arestas não orientadas, que o GES, o PC-stable e o CBL-B
   deixam quando os dados não decidem uma direção, saem de `buildNet` orientadas como um DAG da sua classe de
   equivalência, sem nova estrutura em V ([#1672](https://github.com/UnBBayes/unbbayes/issues/1672)).
3. **Aprenda as probabilidades.** `runParameterLearning` preenche a tabela de cada nó com as contagens dos
   dados, como faz o botão **Remontar a estrutura da rede e voltar para o modo de edição** (*Rebuild net
   structure and return to edit mode*). Até lá toda tabela é uniforme. `getLearnedNet()` é o resultado, uma
   `ProbabilisticNetwork` comum: salve-a com `new NetIO().save(file, net)`.
4. **Compile.** `JunctionTreeAlgorithm.run()` monta a árvore de junção e calcula cada marginal,
   `getMarginalAt(state)`.
5. **Insira a evidência e propague.** `addFinding(state)` põe XRay em Abnormal e `propagate()` atualiza as
   marginais, como faz **Propagar as evidências** (*Propagate evidence*).

Para experimentar outro algoritmo, mude as quatro strings: por exemplo `{ "Scoring", "B", "GHS", "" }`.

## Leia um arquivo CSV

Desde a versão 1.15.0 o leitor aceita arquivos separados por vírgulas com linha de cabeçalho
([#1084](https://github.com/UnBBayes/unbbayes/issues/1084)). Um arquivo é lido como CSV quando o seu nome termina
em `.csv` ou a sua primeira linha tem uma vírgula, então `new TextModeConstructionController(new File("survey.csv"), null)`
funciona como para um arquivo `.txt`. `CsvDataSet` (em `unbbayes.learning.io`) transforma o CSV na tabela
separada por espaços que os algoritmos leem. Ele segue as aspas da RFC 4180, descarta a marca de ordem de bytes
do Excel e troca espaços dentro de um valor por `_`, então `"No visit"` vira o estado `No_visit`. Um campo vazio
é um valor ausente. Outros marcadores, como `-99` ou `NA`, só contam como ausentes quando você os declara
([#1308](https://github.com/UnBBayes/unbbayes/issues/1308)); uma categoria como `None` continua sendo um estado,
a menos que declarada. `CsvDataSet.read` conta os valores ausentes de cada coluna, o que ajuda antes de aprender.

<!-- api-tutorial: plugin=unbbayes.learning main=ReadCsv -->

```java title="ReadCsv.java"
import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Set;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.io.CsvDataSet;
import unbbayes.prs.bn.LearningNode;

/** Reads a comma-separated file with a header row, with -99 declared as a missing value. */
public class ReadCsv {

    public static void main(String[] args) throws Exception {
        // a small export: a quoted value with a space, an empty field, and -99 for "not asked"
        String csv = "Visit,Smoker,Cancer\n"
                + "\"No visit\",yes,absent\n"
                + "Visit,no,absent\n"
                + "\"No visit\",,present\n"
                + "Visit,yes,-99\n";
        File file = File.createTempFile("survey", ".csv");
        file.deleteOnExit();
        Files.write(file.toPath(), csv.getBytes(StandardCharsets.UTF_8));
        Set<String> missing = Collections.singleton("-99");

        // 1. What the reader will make of it: missing values per column
        CsvDataSet.Reading reading = CsvDataSet.read(new StringReader(csv), "?", missing);
        System.out.println("Missing values: " + reading.getMissingCounts());

        // 2. Read it for learning: the header names the variables
        TextModeConstructionController reader = new TextModeConstructionController(
                CsvDataSet.open(file, "?", missing), null);
        System.out.println("Read " + reader.getCaseNumber() + " cases");
        for (LearningNode variable : reader.getVariablesList()) {
            StringBuilder states = new StringBuilder();
            for (int s = 0; s < variable.getStatesSize(); s++) {
                states.append(s == 0 ? "" : ", ").append(variable.getStateAt(s));
            }
            System.out.println("  " + variable.getName() + ": " + states);
        }
    }
}
```

```text title="Output"
Missing values: {Visit=0, Smoker=1, Cancer=1}
Read 4 cases
  Visit: No_visit, Visit
  Smoker: yes, no
  Cancer: absent, present
```

Valores ausentes não são estados: os algoritmos os pulam, e o `ParameterFitter` usa EM para eles (próxima seção).

## Acrescente o que você sabe: restrições, distribuições a priori, contagens e valores ausentes

Muitas vezes só os dados não bastam: faltam casos raros, e uma busca pode apontar arcos para o lado errado.
Quando você (ou um modelo de linguagem) sabe algo sobre o domínio, entregue isso ao algoritmo. O segundo
programa aprende a partir do mesmo arquivo com quatro tipos de conhecimento
(issue [#737](https://github.com/UnBBayes/unbbayes/issues/737)):

- **Restrições de arcos.** `StructureConstraints` guarda os arcos que a rede precisa ter (`require`), os arcos
  que ela não pode ter (`forbid`, ou `forbidEither` para as duas direções) e uma ordem das variáveis, total
  (`setOrder`) ou em camadas (`addTier`): nenhum arco pode ir de uma camada posterior para uma anterior. O hill
  climbing aplica todas elas; o K2 aplica os arcos e tira a sua ordem das variáveis das camadas. Entregue-as a
  `TextModeLearningToolkit.setStructureConstraints`, ou diretamente a `new LocalSearchToolkit(false, ..., constraints)`
  (hill climbing) e a `new K2(..., constraints)`. A antiga classe `HillClimbing` está obsoleta desde a 1.15.0 e
  sai na 2.0.0 ([#889](https://github.com/UnBBayes/unbbayes/issues/889)): ela aprende as mesmas redes. Os outros
  algoritmos as rejeitam.
- **Uma distribuição a priori tirada das tabelas de uma rede.** `ParameterFitter` aprende as tabelas de uma
  estrutura fixa. Com `setPrior(network, weight)` cada coluna de tabela é uma distribuição a priori de
  Dirichlet feita com os números dessa rede, que vale `weight` casos: a probabilidade ajustada é
  `(count + weight × prior) / (cases + weight)`. Com poucos casos o resultado fica perto da distribuição a
  priori; conforme os casos aumentam, os dados ganham. A rede a priori pode ser a própria rede que está sendo
  ajustada. O padrão é a suavização de soma um, como faz **Ferramentas > Aprendizagem**; `setUniformPrior(0)` dá
  as frequências simples.
- **Contagens.** `fitFromCounts(node, counts)` define uma tabela a partir de uma tabela de contagens, uma linha
  por configuração dos pais (o estado do primeiro pai muda mais rápido), com a mesma distribuição a priori.
  `fit(columns, rows, counts)` também aceita uma contagem por linha, então o resultado de uma consulta
  `GROUP BY` também é dado.
- **Valores ausentes.** Em `fit`, um valor ausente é `-1` na matriz (`?`, vazio ou `null` em linhas de nomes de
  estados). As linhas com valores ausentes são preenchidas por EM: cada rodada propaga cada linha incompleta
  distinta pela rede com as suas tabelas atuais e soma as contagens esperadas, até que as tabelas parem de
  mudar. O relatório diz quantas linhas tinham valores ausentes e quantas rodadas o EM levou, e
  `getCounts(node)` dá as contagens de que cada tabela foi feita. **Ferramentas > Aprendizagem** e
  `TextModeLearningToolkit.runParameterLearning` usam esse mesmo EM nas suas tabelas
  (issue [#803](https://github.com/UnBBayes/unbbayes/issues/803)) e salvam essas contagens como as tabelas de
  contagens da rede.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnWithKnowledge args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="LearnWithKnowledge.java"
import java.io.File;
import java.util.Arrays;
import java.util.Locale;

import unbbayes.learning.ParameterFitter;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Learns Chest_Clinic.txt with what an expert knows: arc constraints, a prior, counts, missing values. */
public class LearnWithKnowledge {

    public static void main(String[] args) throws Exception {
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        int[] counts = reader.isCompacted() ? reader.getRepeatingRows() : null;

        // 1. What we know before looking at the data: causes before effects, and two arcs
        StructureConstraints knowledge = new StructureConstraints()
                .addTier(Arrays.asList("Asia", "Fumante"))
                .addTier(Arrays.asList("Tuberculose", "Cance", "Bronquite"))
                .addTier(Arrays.asList("TbOrca"))
                .addTier(Arrays.asList("XRay", "Dispneia"))
                .require("Asia", "Tuberculose")    // too rare in the data to be found
                .forbid("Cance", "Dispneia");      // breathlessness comes through TbOrca

        // 2. Hill climbing with BDeu, under that knowledge, then the tables from the data
        TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
        learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber(), reader.isCompacted());
        learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "HillClimbing", "BDEU", "" });
        learner.setStructureConstraints(knowledge);
        learner.buildNet(true);
        learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber());
        ProbabilisticNetwork net = learner.getLearnedNet();
        System.out.println("Learned arcs:");
        for (Edge arc : net.getEdges()) {
            System.out.println("  " + arc.getOriginNode().getName() + " -> " + arc.getDestinationNode().getName());
        }

        // 3. The data alone say little about tuberculosis after a visit to Asia: 10 visits, no case
        ParameterFitter fitter = new ParameterFitter(net);
        fitter.setUniformPrior(0);                 // maximum likelihood
        fitter.fit(reader.getVariablesList(), reader.getMatrix(), counts);
        print(net, "Data alone (maximum likelihood)");

        // 4. An expert says 5% after a visit, and that this is worth 20 cases
        ProbabilisticNode tb = (ProbabilisticNode) net.getNode("Tuberculose");
        tb.getProbabilityFunction().setValue(new int[] { state(tb, "Present"), state(net, "Asia", "Visit") }, 0.05f);
        tb.getProbabilityFunction().setValue(new int[] { state(tb, "Absent"), state(net, "Asia", "Visit") }, 0.95f);
        fitter.setPrior(net, 20);                  // the network's current numbers are the prior
        System.out.println(fitter.fit(reader.getVariablesList(), reader.getMatrix(), counts));
        print(net, "Data with the expert's prior");

        // 5. A published table of counts for XRay given TbOrca (False, then True; Normal before Abnormal)
        fitter.setUniformPrior(1);
        fitter.fitFromCounts("XRay", new double[][] { { 950, 50 }, { 2, 98 } });
        ProbabilisticNode xray = (ProbabilisticNode) net.getNode("XRay");
        System.out.println(String.format(Locale.ROOT, "P(XRay = Abnormal | TbOrca = True) = %.4f from counts",
                xray.getProbabilityFunction().getValue(new int[] { state(xray, "Abnormal"), state(net, "TbOrca", "True") })));

        // 6. Missing values: hide smoking in every third case; EM fills it in from the other columns
        int[][] partial = new int[reader.getMatrix().length][];
        int fumante = reader.getVariablesList().get(2).getPos();
        for (int row = 0; row < partial.length; row++) {
            partial[row] = reader.getMatrix()[row].clone();
            if (row % 3 == 0) {
                partial[row][fumante] = -1;
            }
        }
        fitter.setUniformPrior(1);
        System.out.println(fitter.fit(reader.getVariablesList(), partial, counts));
        ProbabilisticNode smoker = (ProbabilisticNode) net.getNode("Fumante");
        System.out.println(String.format(Locale.ROOT, "P(Fumante = Smoker) = %.4f with a third of it hidden",
                smoker.getProbabilityFunction().getValue(new int[] { state(smoker, "Smoker") })));
    }

    private static void print(ProbabilisticNetwork net, String title) {
        ProbabilisticNode tb = (ProbabilisticNode) net.getNode("Tuberculose");
        float present = tb.getProbabilityFunction().getValue(
                new int[] { state(tb, "Present"), state(net, "Asia", "Visit") });
        System.out.println(String.format(Locale.ROOT, "%s: P(Tuberculose = Present | Asia = Visit) = %.4f",
                title, present));
    }

    private static int state(ProbabilisticNetwork net, String node, String state) {
        return state((ProbabilisticNode) net.getNode(node), state);
    }

    private static int state(ProbabilisticNode node, String state) {
        for (int i = 0; i < node.getStatesSize(); i++) {
            if (node.getStateAt(i).equals(state)) {
                return i;
            }
        }
        throw new IllegalArgumentException(node.getName() + " has no state " + state);
    }
}
```

Compile e execute como o primeiro programa, com `LearnWithKnowledge` no lugar de `LearnFromData`.

```text title="Output"
Learned arcs:
  Asia -> Tuberculose
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  TbOrca -> Dispneia
Data alone (maximum likelihood): P(Tuberculose = Present | Asia = Visit) = 0.0000
Fitted 8 tables from 1000 rows
Data with the expert's prior: P(Tuberculose = Present | Asia = Visit) = 0.0333
P(XRay = Abnormal | TbOrca = True) = 0.9706 from counts
Fitted 8 tables from 1000 rows; 334 rows with missing values, EM converged in 6 iterations
P(Fumante = Smoker) = 0.4952 with a third of it hidden
```

O que a saída mostra:

1. Com as camadas causais, o arco a partir de Asia e o arco proibido de Cance para Dispneia, o hill climbing
   aprende os oito arcos da rede de onde os dados vieram. O K2 sem eles, no primeiro programa, perdeu
   Asia -> Tuberculose e desenhou Cance -> Dispneia.
2. Dez pacientes visitaram a Ásia e nenhum teve tuberculose, então só os dados dizem 0%.
3. Os 5% do especialista, valendo 20 casos, contra 0 de 10 casos: (0 + 20 × 0,05) / (10 + 20) = 3,33%.
4. A partir das contagens publicadas, 98 de 100, com suavização de soma um: (98 + 1) / (100 + 2) = 97,06%.
5. Com o fumo escondido em 334 casos, o EM estima 49,5% de fumantes; os 1.000 casos completos dão 48,7%.

O `ParameterFitter` muda as tabelas da rede no lugar, e a deixa compilada quando o EM rodou. O seu `Report`
lista os nós ajustados, as colunas que não corresponderam a nenhum nó e qualquer nó cuja distribuição a priori
voltou a ser uniforme porque a rede a priori tem outros pais ou estados para ele.

## Escolha a pontuação e a busca

Desde a issue [#829](https://github.com/UnBBayes/unbbayes/issues/829) as pontuações e as buscas locais também são
classes próprias, para programas que guardam os seus dados como matrizes de índices de estados:

- **Pontuações** (`unbbayes.learning.score`). `Scores.parse` lê `BIC`, `AIC`, `K2` ou `BDEU` (`BDEU:10` define
  o tamanho de amostra equivalente). Elas são logaritmos naturais, maior é melhor, como no bnlearn e no pgmpy.
  Um `DataScore` pontua uma tabela `DiscreteData` (uma coluna por variável, pesos de linha opcionais) e guarda a
  pontuação de cada família num cache, então uma busca só pontua de novo o que um movimento muda. `-1` marca um
  valor ausente, e uma linha com um deles fica de fora de todas as famílias (`getDroppedRowCount` diz quantas),
  então todas as famílias são pontuadas nas mesmas linhas. Preencha antes os valores ausentes se você precisa
  dessas linhas. O MDL é o BIC e o GH é o K2 em logaritmos de base 10; os nomes antigos ainda funcionam em
  `setParadigmAlgorithmMetricParam`.
- **Buscas** (`unbbayes.learning.search`). `TabuSearch` aplica o melhor movimento que não é tabu, mesmo um
  pior, e devolve a melhor rede que viu; `HillClimbingSearch` sobe e, com `setRestarts`, perturba a melhor rede
  com alguns movimentos aleatórios e sobe de novo. As duas aceitam as `StructureConstraints` acima, um limite de
  pais, uma rede inicial e pais candidatos. O resultado tem os pais, a pontuação e a pontuação depois de cada
  movimento (`getTrace`).

```java
DiscreteData data = new DiscreteData(names, arities, rows, null); // rows[r][c]: state index; rows with -1 are left out
DecomposableScore bic = new DataScore(data, Scores.parse("BIC"));
SearchResult tabu = new TabuSearch(bic).setTabuSize(10).setMaxNoImprovement(10)
        .setConstraints(constraints).setMaxParents(4).search();
SearchResult climb = new HillClimbingSearch(bic).setRestarts(10).setPerturbation(3).setSeed(1).search();
System.out.println(tabu);              // score, arcs and moves
int[][] parents = tabu.getParents();   // parents[i]: the parents of column i
```

No `TextModeLearningToolkit` as mesmas buscas são o algoritmo `Tabu`, e o `HillClimbing` com opções no
parâmetro: `{ "Scoring", "Tabu", "BIC", "tabu=10, maxNoImprovement=10" }` ou
`{ "Scoring", "HillClimbing", "BDEU:10", "restarts=10, perturb=3, seed=1" }`. Sem opções, o `HillClimbing`
dá as mesmas redes de antes, com os pais de cada nó na mesma ordem. Em 2.000 casos amostrados da rede Alarm, a
busca tabu com BIC termina em -20.544 contra -20.688 do hill climbing, e a sua rede fica a 27 mudanças de arco
da Alarm em vez de 42.

Desde a 1.16.0 ([#883](https://github.com/UnBBayes/unbbayes/issues/883)) o hill climbing, a busca tabu e o GES
só trocam o melhor movimento achado até então por um que o supere por mais de 1e-9. Pontuações que são iguais em
aritmética exata, como as do BDeu para duas redes equivalentes, podem diferir nos últimos bits de um `double`;
agora a ordem fixa decide entre esses movimentos, não o ruído, então o resultado é o mesmo em qualquer
plataforma. Em dados com esses quase empates as redes podem diferir das da 1.15.0: em 5.000 casos amostrados da
Asia, a distância de Hamming estrutural do hill climbing até a rede verdadeira foi de 2 para 1 com BDeu, e de 9
para 1 com MDL.

## PC-stable sem o toolkit

O algoritmo PC-stable (`unbbayes.learning.constraint`) também trabalha sobre uma matriz simples de índices de
estados, e devolve a classe de equivalência (um CPDAG) em vez de mudar nós de aprendizagem:

```java
// rows[r][v] is the state index of variable v in row r (-1 if missing); arities[v] its number of states
ContingencyTest test = new ContingencyTest(rows, arities, null, ContingencyTest.Statistic.G_SQUARED);
PCStable pc = new PCStable(test, Arrays.asList(names)).setAlpha(0.01);
Pdag cpdag = pc.learn();
System.out.println(cpdag.getEdges());        // e.g. [A -- T, B -> D, ...]; "--" is undirected
Pdag dag = cpdag.toDag().getDag();           // one DAG of the class, every edge directed
```

`ContingencyTest` é o teste G-quadrado ou qui-quadrado de independência condicional, com os graus de liberdade
ajustados para células vazias; `pc.getSepset("A", "E")` dá o conjunto que separou duas variáveis. Em dados
largos ou esparsos, limite o custo: `pc.setMinRowsPerDegreeOfFreedom(5)` trata um teste com menos de 5 linhas
por grau de liberdade como "dados insuficientes" (independência), como faz a janela de aprendizagem, e
`pc.setMaxConditioningSize(3)` para em conjuntos condicionantes de 3 variáveis. O `PCStable` não define nenhum
dos dois por padrão.

Se você também pontua os mesmos dados, monte o teste a partir do `DiscreteData` das pontuações
([#888](https://github.com/UnBBayes/unbbayes/issues/888), desde a 1.16.0), para que testes e pontuações contem as
mesmas linhas com os mesmos pesos:

```java
DiscreteData data = new DiscreteData(names, arities, rows, weights);  // weights: row counts, or null
ContingencyTest test = ContingencyTest.fromData(data, ContingencyTest.Statistic.G_SQUARED);
```

O `DiscreteData` já deixou de fora as linhas com um valor ausente (`data.getRows()`, `data.getWeights()`), então
cada teste conta as mesmas linhas completas que cada pontuação; um teste montado a partir da matriz simples só
pula as linhas em que falta uma das variáveis que ele testa. O MMHC monta os seus testes e a sua pontuação
assim, a partir de um único `DiscreteData`. Os valores-p das duas estatísticas vêm da distribuição
qui-quadrado do commons-math3.

## GES: busca entre classes de equivalência

A busca gulosa por equivalência (issue [#830](https://github.com/UnBBayes/unbbayes/issues/830), Chickering 2002)
anda entre classes de equivalência de Markov em vez de redes: ela insere arcos enquanto a pontuação sobe, depois
os apaga enquanto ela sobe, e devolve a classe como um CPDAG, o mesmo tipo `Pdag` que o PC-stable devolve. Ela
funciona com qualquer `DecomposableScore`; use uma que dê a mesma pontuação a redes equivalentes (`BIC`, `AIC`
ou `BDEU`). Ela aceita as `StructureConstraints` acima e um limite de pais, e desempata pelo nome da variável,
então a ordem das colunas não importa.

```java
DecomposableScore bic = new DataScore(data, Scores.parse("BIC"));
GreedyEquivalenceSearch.Result ges = new GreedyEquivalenceSearch(bic)
        .setConstraints(constraints)             // optional
        .search();
System.out.println(ges.getCpdag().getEdges()); // e.g. [A -- T, B -> D, ...]; "--" is undirected
Pdag dag = ges.getDag();                       // one DAG of the class
double[] trace = ges.getTrace();               // the score after every Insert, Delete and Turn
```

Desde a 1.16.0 ([#1091](https://github.com/UnBBayes/unbbayes/issues/1091)) o GES tem uma fase de inversão: depois
das fases para a frente (Insert) e para trás (Delete) ele inverte arcos obrigatórios enquanto isso aumenta a
pontuação, e roda as três fases de novo até que uma rodada não dê nenhum passo (`getTurns()`, `getRounds()`).
`setTurning(false)` dá as duas fases de Chickering, uma vez cada. O GES também guarda os seus operadores num
cache: depois de um passo, só os alvos cuja vizinhança mudou são enumerados e pontuados de novo
(`getOperatorsReused()`), com o mesmo resultado que `setOperatorCaching(false)`. Na Alarm com 1.000 linhas ele
pontua cerca de 14.000 operadores em vez de 90.000.

No `TextModeLearningToolkit` ele é o algoritmo `GES` ou `GES_DAG`, com qualquer métrica. `AlgorithmController`
deixa as arestas não orientadas da classe como pais mútuos para o `GES`, e o `buildNet` então as orienta como um
DAG da classe (desde a 1.15.0, [#1672](https://github.com/UnBBayes/unbbayes/issues/1672)); o `GES_DAG` dá esse
DAG diretamente; o parâmetro pode ser `maxMoves=N` e `turning=0` (sem fase de inversão). Os pais que as variáveis
já têm são mantidos como arcos obrigatórios. Em dados amostrados da Alarm (37 variáveis, 10.000 casos), o GES
com BIC acha 44 das 46 arestas, com 4 a mais, em cerca de 0,15 segundo, e termina num BIC mais alto que o hill
climbing e a busca tabu.

## MMHC sem o toolkit

`MaxMinHillClimbing` (`unbbayes.learning.search`, issue [#832](https://github.com/UnBBayes/unbbayes/issues/832))
aprende um esqueleto com max-min pais e filhos (`MaxMinParentsChildren`, testes G-quadrado) e depois roda o hill
climbing ou a busca tabu com qualquer pontuação acima, acrescentando arcos só dentro do esqueleto:

```java
MaxMinHillClimbing mmhc = new MaxMinHillClimbing(names, arities, rows, null) // null: no row counts
        .setAlpha(0.05).setScore(Scores.parse("BDEU:10")).setTabu(true)
        .setConstraints(constraints);
SearchResult result = mmhc.learn();
boolean[][] skeleton = mmhc.getSkeleton();   // [x][y]: whether the tests joined x and y
System.out.println(result + ", " + mmhc.getTestCount() + " tests");
```

As linhas com um valor ausente ficam de fora das duas fases. No `TextModeLearningToolkit` ele é o algoritmo
`MMHC`, com opções como `{ "Scoring", "MMHC", "BIC", "alpha=0.01, tabu=10" }` (`maxCond=N` limita os conjuntos
condicionantes). Em 2.000 casos da Alarm ele pontua cerca de 180 famílias, onde o hill climbing sobre todos os
arcos pontua mais de 3.000, e a sua rede fica a 25 mudanças de arco da Alarm com BIC em vez de 36.

## Quão certos estão os dados sobre cada arco? Força dos arcos por bootstrap

Um conjunto de dados dá uma rede aprendida, mas não diz quanto cada arco depende dos casos que calharam de estar
no arquivo. O bootstrap responde a isso ([#833](https://github.com/UnBBayes/unbbayes/issues/833)):
`BootstrapArcStrength` sorteia muitas reamostras dos dados (com tantos casos quanto o arquivo, com reposição),
aprende uma estrutura de cada uma e conta com que frequência cada par de variáveis fica ligado (a *força*) e,
quando fica, com que frequência o arco aponta para cada lado (a *direção*). Esses são os números do
`boot.strength` do bnlearn, em R. As ligações achadas em mais da metade das redes formam a *rede média*.
A janela do algoritmo de Ferramentas > Aprendizagem também aprende a rede média, para a busca tabu e o hill
climbing ([Bootstrap na janela do algoritmo](aprendizagem.md#bootstrap-na-janela-do-algoritmo));
`AveragedNetworkLearner` dá a mesma rede a partir de código.

<!-- api-tutorial: plugin=unbbayes.learning main=BootstrapArcs args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="BootstrapArcs.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.UnBBayesLearner;
import unbbayes.learning.bootstrap.ArcStrength;
import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.BootstrapArcStrength;

/** How sure are the data about each arc? Learns 200 networks from resamples of Chest_Clinic.txt. */
public class BootstrapArcs {

    public static void main(String[] args) throws Exception {
        // 1. Read the data, as in LearnFromData, and keep it as a table of state indexes
        File file = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(file, null);
        Dataset data = Dataset.fromLearningData(reader.getVariablesList(), reader.getMatrix(),
                reader.getRepeatingRows(), reader.isCompacted());

        // 2. Learn with K2 and MDL (in the file's column order) on 200 resamples drawn with seed 1
        ArcStrengths strengths = new BootstrapArcStrength(UnBBayesLearner.k2(), data)
                .setReplicates(200).setSeed(1).run();

        // 3. Each connection seen in at least 10% of the networks, in its more frequent direction;
        //    "--" when both directions are equally frequent
        System.out.println(String.format("%-26s %8s %10s", "Arc", "Strength", "Direction"));
        for (ArcStrength arc : strengths.list()) {
            boolean tie = arc.getDirection() == 0.5;
            if (arc.getStrength() >= 0.1 && (arc.getDirection() > 0.5 || tie && arc.getFrom().compareTo(arc.getTo()) < 0)) {
                System.out.println(String.format(Locale.ROOT, "%-26s %8.2f %10.2f",
                        arc.getFrom() + (tie ? " -- " : " -> ") + arc.getTo(), arc.getStrength(), arc.getDirection()));
            }
        }

        // 4. The averaged network: the connections found in more than half of the networks
        Dag averaged = strengths.averagedNetwork(0.5);
        System.out.println("Averaged network:");
        for (int[] arc : averaged.arcs()) {
            boolean undirected = averaged.hasEdge(arc[0], arc[1]);
            if (!undirected || arc[0] < arc[1]) {
                System.out.println("  " + averaged.getName(arc[0]) + (undirected ? " -- " : " -> ")
                        + averaged.getName(arc[1]));
            }
        }
    }
}
```

Compile e execute como o `LearnFromData` acima, com `BootstrapArcs` no lugar de `LearnFromData`. Leva menos de
um segundo. A saída:

```text title="Output"
Arc                        Strength  Direction
Bronquite -> Dispneia          1.00       1.00
Cance -> TbOrca                1.00       0.99
TbOrca -> XRay                 1.00       0.99
Fumante -> Bronquite           1.00       0.51
Cance -- Fumante               0.99       0.50
Tuberculose -> TbOrca          0.98       1.00
Cance -> Dispneia              0.56       1.00
TbOrca -> Dispneia             0.43       1.00
Averaged network:
  Tuberculose -> TbOrca
  Fumante -- Cance
  Fumante -> Bronquite
  Cance -> TbOrca
  Cance -> Dispneia
  TbOrca -> XRay
  Bronquite -> Dispneia
```

Como lê-la:

- **Força 1.00** quer dizer que todas as 200 redes têm a ligação: os dados têm certeza dela.
- **Asia → Tuberculose não aparece**: está em menos de 10% das redes. Com 11 visitas à Ásia em 1.000
  pacientes, os dados não conseguem mostrar a ligação, qualquer que seja a busca.
- **O segundo pai de Dispneia é incerto**: `Cance → Dispneia` (0.56) e `TbOrca → Dispneia` (0.43) dividem as
  redes entre si, porque a tuberculose é tão rara que "tuberculose ou câncer" é quase "câncer". Uma única
  execução mostra um dos dois arcos e esconde a dúvida; aqui a dúvida aparece como duas forças médias.
- **A direção** é contada na classe de equivalência de cada rede (como faz o bnlearn), então diz o que os
  *dados* decidem. `Fumante → Bronquite` sai do K2 assim todas as vezes, porque Fumante vem antes no arquivo,
  mas a sua direção é 0.51: os dados não distinguem esse arco de `Bronquite → Fumante`. Uma direção perto de 1,
  como a de `Bronquite → Dispneia`, vem de uma estrutura em V que os dados mostram. `Cance -- Fumante` fica
  indeciso (0.50), então a rede média o deixa não orientado.

Opções: `setReplicates` (padrão 200), `setSeed` (padrão 1; a mesma semente dá o mesmo resultado),
`setSampleSize` (casos por reamostra), `setOrder` (a ordem das variáveis para o K2) e `setCpdag(false)` para
contar os arcos como o algoritmo os devolve. Qualquer algoritmo serve: `UnBBayesLearner.b()`, `tabuBic()`,
`hillClimbingBdeu()`, ou o seu próprio `StructureLearner`. `averagedNetwork(t)` mantém as ligações com força
acima de `t`, na sua direção mais frequente; se essas direções fecharem um ciclo, o arco mais fraco do ciclo
fica não orientado. `averagedNetwork(t, 0.75)` só orienta os arcos cuja direção está acima de 0,75 e deixa os
outros não orientados, o que evita estruturas em V que os dados não mostram (veja a página do benchmark).
`writeCsv` escreve a tabela inteira. Os dados precisam estar completos: um valor ausente faz
`Dataset.fromLearningData` parar. Quão bem as forças batem com a verdade nas redes do benchmark está na página
do [benchmark de aprendizagem](../developer/learning-benchmark.md#bootstrap-arc-strength) (em inglês).

## Pare uma busca que demora demais

Desde a versão 1.15.0, o `K2` e a antiga classe `HillClimbing` podem ser parados durante a busca
([#1687](https://github.com/UnBBayes/unbbayes/issues/1687)). Entregue ao construtor um `CancelFlag` e chame
`cancel()` nele a partir de qualquer thread. A busca confere a flag antes de cada pontuação, então para dentro
de uma pontuação. Aí o construtor lança `LearningCancelledException`, uma exceção não verificada. Antes de
lançá-la, ele devolve a lista de pais de cada variável ao que era, então nenhuma rede aprendida pela metade fica
para trás. Interromper a thread que roda a busca tem o mesmo efeito, então um executor com timeout não precisa
de flag:

```java
CancelFlag flag = new CancelFlag();
Future<?> run = executor.submit(() -> new K2(variables, matrix, counts, cases, "MDL", "", compacted, null, flag));
// ... later, from the user interface or a timer:
flag.cancel();          // or run.cancel(true), which interrupts the thread
```

O programa abaixo cancela a flag antes de a busca começar, então a sua saída é sempre a mesma. Depois ele roda
a busca sem flag (`null`) até o fim.

<!-- api-tutorial: plugin=unbbayes.learning main=CancelLearning args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="CancelLearning.java"
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import unbbayes.learning.CancelFlag;
import unbbayes.learning.K2;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.prs.Node;

/** Stops a K2 search with a CancelFlag, then runs it to the end. */
public class CancelLearning {

    public static void main(String[] args) throws Exception {
        File data = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt");
        TextModeConstructionController reader = new TextModeConstructionController(data, null);
        List<Node> variables = new ArrayList<Node>(reader.getVariablesList());

        // 1. A flag that is already cancelled: the search stops at its first score
        CancelFlag flag = new CancelFlag();
        flag.cancel();
        try {
            new K2(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
                    "MDL", "", reader.isCompacted(), null, flag);
        } catch (LearningCancelledException cancelled) {
            System.out.println(cancelled.getMessage() + "; arcs left behind: " + arcs(variables));
        }

        // 2. No flag (null): the search runs to the end
        new K2(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
                "MDL", "", reader.isCompacted(), null, null);
        System.out.println("K2 finished with " + arcs(variables) + " arcs");
    }

    private static int arcs(List<Node> variables) {
        int arcs = 0;
        for (Node variable : variables) {
            arcs += variable.getParents().size();
        }
        return arcs;
    }
}
```

```text title="Output"
The learning was cancelled; arcs left behind: 0
K2 finished with 7 arcs
```

**Ferramentas > Aprendizagem** tem o seu próprio botão **Cancelar execução** (*Cancel run*) para as execuções
com bootstrap; veja o [tutorial de aprendizagem](aprendizagem.md#bootstrap-na-janela-do-algoritmo).

### Dê à busca um limite de tempo

Desde a 1.16.0 ([#1090](https://github.com/UnBBayes/unbbayes/issues/1090)) o hill climbing, a busca tabu, o GES
e o MMHC aceitam um `LearningBudget`: um prazo, mais um `CancelFlag` opcional. Um cancelamento e um prazo
terminam uma execução de modos diferentes:

- **O prazo passa:** a busca para na sua próxima verificação e **devolve a melhor rede que tem até ali**.
  `isStoppedEarly()` no resultado diz isso. Essa rede é válida: é acíclica, mantém os arcos obrigatórios e não
  tem nenhum arco proibido.
- **A flag é cancelada, ou a thread é interrompida:** a busca lança `LearningCancelledException`, como acima.

As buscas conferem o limite antes de cada movimento candidato, operador avaliado ou teste de independência. Assim
uma execução costuma passar do seu prazo por mais ou menos uma dessas unidades. Parte do trabalho entre as
verificações não tem limite: o GES ainda termina de enumerar os seus operadores e aplica no fim as orientações das
restrições. Um limite que já se esgotou (`ofMillis(0)`) dá a rede inicial, com os arcos obrigatórios.

Desde a 1.17.0, interromper a thread também para o hill climbing, a busca tabu, o GES e o MMHC com
`LearningCancelledException`, mesmo sem nenhum limite definido. Antes, só o K2 e a antiga classe `HillClimbing`
percebiam uma interrupção.

```java
CancelFlag flag = new CancelFlag();                  // optional: cancel() still throws
LearningBudget budget = LearningBudget.ofSeconds(30).withCancelFlag(flag);
SearchResult result = new HillClimbingSearch(bic).setBudget(budget).search();
if (result.isStoppedEarly()) {
    System.out.println("time is up; best so far: " + result);
}
GreedyEquivalenceSearch.Result ges = new GreedyEquivalenceSearch(bic)
        .setBudget(LearningBudget.ofSeconds(30)).search();   // ges.isStoppedEarly()
SearchResult mmhc = new MaxMinHillClimbing(names, arities, rows, null)
        .setBudget(LearningBudget.ofSeconds(30)).learn();     // one budget for the skeleton and the search
```

Desde a 1.17.0, o K2 aceita o limite por `K2.withBudget(...)`, que devolve a execução, e assim você pode ler
`isStoppedEarly()`. Quando o prazo passa, as variáveis que o K2 terminou ficam com os pais que ele escolheu, e as que
ele não alcançou ficam como estavam no início. Os toolkits e o `AlgorithmController` têm as mesmas variantes: um
construtor que termina com um `LearningBudget`, e `AlgorithmController.isStoppedEarly()`. Os outros algoritmos
(`AlgorithmController.supportsBudget` diz quais) rodam sem prazo. O bootstrap (`BootstrapArcStrength.setBudget`)
confere o limite entre as reamostras. A primeira reamostra sempre roda, e então as forças são calculadas sobre as
reamostras que ele terminou (`ArcStrengths.isStoppedEarly()`, `getReplicates()`).

O prazo começa quando o limite é criado, então crie um novo limite para cada execução. Um mesmo limite
compartilhado por vários passos limita o tempo deles juntos. O MMHC para na fase do esqueleto se o prazo passar
ali: nenhum arco pode ser acrescentado então, e o resultado é a rede inicial.

## Um pedido, uma execução, um resultado (prévia)

!!! note "Prévia"
    As classes de `unbbayes.learning.api` são novas no Learning 1.18.0 e ainda podem mudar até o Learning 2.0.

Estas classes fazem todos os passos acima do mesmo jeito para qualquer método: ler os dados, dizer o que você já sabe,
aprender, ver quão certo é cada arco, corrigir os arcos e montar a rede. Nenhuma delas precisa de janela.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnAndReview args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="LearnAndReview.java"
import java.io.File;
import java.util.Locale;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.*;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Learns the arcs of Chest_Clinic.txt, says how sure each one is, and corrects them. */
public class LearnAndReview {

    public static void main(String[] args) throws Exception {
        // 1. The data: a table with the names in its first row
        LearningData data = LearningData.read(new File(args.length > 0 ? args[0] : "Chest_Clinic.txt"));

        // 2. What to learn, and what you already know. The rest keeps the recommended values
        LearningRequest request = LearningRequest.of(data)
                .knowledge(new StructureConstraints().require("Asia", "Tuberculose").forbid("XRay", "Cance"))
                .resamples(200) // the default; 0 finds only the arcs, which is much faster
                .build();

        // 3. Learn. Another thread can call run.stopAndKeep() or run.cancel()
        LearningRun run = new LearningRun(request);
        run.setListener(progress -> {
            if (progress.getResamplesDone() % 100 == 0) {
                System.out.println(progress);
            }
        });
        LearningResult result = run.learn();
        System.out.println("Arcs:");
        for (LearnedArc arc : result.getArcs()) {
            System.out.println(String.format(Locale.ROOT, "  %s -> %s  %.0f%%%s", arc.getFrom(), arc.getTo(),
                    100 * arc.getStrength().getAsDouble(),
                    arc.isRequired() ? ", required" : arc.isOpen() ? ", could point either way" : ""));
        }
        System.out.println("Left out:");
        for (LeftOutPair pair : result.getLeftOut()) {
            if (pair.getStrength() >= 0.05) {
                System.out.println(String.format(Locale.ROOT, "  %s -> %s  %.0f%%", pair.getFrom(), pair.getTo(),
                        100 * pair.getStrength()));
            }
        }

        // 4. Correct it, and make the network
        ReviewModel review = new ReviewModel(result);
        review.leaveOutBelow(0.8);
        review.direct("Fumante", "Bronquite");
        ProbabilisticNetwork network = review.createNetwork();
        System.out.println("After the review:");
        for (LearnedArc arc : review.getArcs()) {
            System.out.println("  " + arc.getFrom() + " -> " + arc.getTo() + (arc.isOpen() ? ", could point either way" : ""));
        }
        System.out.println(network.getNodeCount() + " variables, " + network.getEdges().size() + " arcs");
    }
}
```

Leva cerca de dois segundos. A saída:

```text title="Output"
DATA
ARCS
SHARES: 0 of 200
SHARES: 100 of 200
SHARES: 200 of 200
Arcs:
  Asia -> Tuberculose  100%, required
  Cance -> Fumante  73%, could point either way
  Tuberculose -> TbOrca  100%
  Cance -> TbOrca  100%
  TbOrca -> XRay  100%
  Fumante -> Bronquite  100%, could point either way
  Cance -> Dispneia  51%
  Bronquite -> Dispneia  100%
Left out:
  TbOrca -> Dispneia  48%
  TbOrca -> Fumante  15%
  XRay -> Fumante  13%
  Cance -> Bronquite  5%
After the review:
  Asia -> Tuberculose
  Tuberculose -> TbOrca
  Cance -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
8 variables, 6 arcs
```

Como ler:

- **Os arcos** vêm de todas as linhas. **A porcentagem** diz em quantas das 200 reamostras as duas variáveis ficaram
  ligadas, em qualquer direção. Ela não diz nada sobre a direção.
- **Could point either way** (pode apontar para qualquer lado): os dados e o que você já sabe combinam igualmente bem com
  a outra direção.
- **Left out** (ficaram de fora): pares que algumas reamostras ligaram, mas que não têm arco.
- **`leaveOutBelow(0.8)`** tirou *Cance → Fumante* (73%) e *Cance → Dispneia* (51%). Um valor menor traz os dois de volta.
  Um arco que você exigiu, desenhou ou direcionou sempre fica. Confirmar um arco que já tem direção certa não muda nada,
  então ele ainda pode sair. `review.undo()` desfaz um passo.
- **`review.checkDirections()`** diz se os arcos ainda se ajustam aos dados tão bem quanto os aprendidos, depois que você
  virou alguns. Se não, ele diz quais variáveis atrapalham e traz direções que se ajustam. `useDirectionsThatFit()` as usa.
- **`review.getCompeting(arc)`** dá as variáveis que poderiam ser o pai no lugar da atual. *Cance → Dispneia* compete com
  *TbOrca → Dispneia*, porque as colunas TbOrca e Cance diferem em só 6 das 1.000 linhas.
- **`comesBefore("Fumante", "Cance")`,** ao lado de `require` e `forbid`, só proíbe o arco de volta. Se o que você exige e
  o que vem antes formam um círculo, `request.check()` o encontra e diz quais são as variáveis.

Outras escolhas:

- **Muitos dados:** 200 reamostras levam mais ou menos o tempo de encontrar os arcos 200 vezes. Use menos, ou
  `resamples(0)` para ter só os arcos. `run.stopAndKeep()`, de qualquer thread, devolve o que já está pronto.
  `run.cancel()` faz `learn()` lançar uma `LearningCancelledException`.
- **Sem porcentagens:** `result.getNoShares()` diz por quê. Por exemplo, as reamostras precisam de linhas sem valores
  ausentes.
- **Outro método:** `.method(LearningMethod.TABU)`, por exemplo. `request.check()` diz quais escolhas o método não usa e o
  que impediria a execução.
- **Uma coluna que conta as linhas:** `LearningData.from(file).countColumn("count").read()`.

## Aprenda pela camada de ações

Desde a versão 1.16.0 do plug-in de aprendizagem, a mesma aprendizagem roda como três ações da
[camada de ações](../developer/action-layer.md#learning-from-data) (em inglês) do núcleo, as chamadas que o
servidor MCP, o Assistente e o serviço web compartilham ([#1088](https://github.com/UnBBayes/unbbayes/issues/1088)).
Cada uma recebe e devolve JSON, e os erros voltam como um `code` e uma dica, nunca como uma exceção:

- `load_data` guarda um conjunto de dados na sessão, lido de um arquivo (`path`: um arquivo `.csv` com linha de
  cabeçalho, ou o formato de texto de aprendizagem do `Chest_Clinic.txt`) ou dado diretamente (`columns` e
  `rows`). `missing` lista valores que querem dizer ausente, como `-99`. Uma sessão só lê arquivos nas pastas que
  ela permite (`session.setFileAccess`).
- `learn_network` aprende uma estrutura e as suas tabelas a partir dele. Aceita `algorithm` (GES por padrão,
  `K2`, `HillClimbing`, `Tabu` ou `MMHC`), `order`, `required_arcs` e `forbidden_arcs`, e abre o resultado na
  sessão. Desde a 1.17.0 ([#1090](https://github.com/UnBBayes/unbbayes/issues/1090)) aceita também
  `time_limit_seconds`: o tempo da chamada inteira, por padrão o limite de aprendizagem da sessão. A busca recebe 80%
  dele e, quando esse tempo acaba, fica com a melhor rede que achou (veja
  [Dê à busca um limite de tempo](#dê-à-busca-um-limite-de-tempo)). O resultado então diz `"stopped_early": true`, e
  a rede continua inteira, com todas as tabelas. A opção precisa do núcleo 4.51.0 ou mais novo: o `learn_network` do
  núcleo 4.50.0 a recusa com o código `invalid_arguments` e não aprende nada. Nesse núcleo, deixe a opção de fora; a
  busca então não tem prazo próprio. Com o `MMHC`, um limite de tempo curto demais pode dar uma rede sem arcos, ou só
  com os obrigatórios: quando o tempo acaba na primeira fase, a dos testes, ele ainda não acrescentou nenhum arco.
- `fit_cpts` aprende as tabelas da rede aberta no momento e mantém a sua estrutura. Use-a para uma estrutura que
  você ou um modelo de linguagem desenhou; `prior_weight` mantém as tabelas atuais como distribuição a priori
  valendo esse número de casos por linha. Sem distribuição a priori, cada célula ganha um caso de suavização,
  então nenhuma probabilidade é 0 por falta de um caso; `pseudocount` define outro número (`1e-6` fica perto das
  frequências simples, para comparar com o ajuste de máxima verossimilhança de outra ferramenta).

Você não registra nada: com o jar de aprendizagem no class path, `ActionRegistry.standard()` acha o algoritmo
de aprendizagem e acrescenta as três ações. A busca para no seu prazo com o que tem, então o `learn_network` só falha
com o código `timeout` se a chamada inteira ainda passar de `time_limit_seconds` (o limite de aprendizagem da sessão,
120 s por padrão, `session.setLearnTimeoutSeconds`). A sessão então fica como estava.

<!-- api-tutorial: plugin=unbbayes.learning main=LearnWithActions args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->

```java title="LearnWithActions.java"
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/** Learns a network through the action layer: load_data, learn_network, fit_cpts and query. */
public class LearnWithActions {

    public static void main(String[] args) throws Exception {
        // the Learning jar is on the class path, so the standard registry has the learning actions
        ActionRegistry actions = ActionRegistry.standard();
        NetworkSession session = new NetworkSession();

        // 1. load_data: a file whose first line names the columns, then one case per line
        //    (inline data works too: "columns" and "rows" in place of "path")
        String file = new File(args.length > 0 ? args[0] : "Chest_Clinic.txt").getAbsolutePath();
        JSONObject data = new JSONObject().put("name", "chest").put("path", file);
        System.out.println(run(actions, session, "load_data", data).getSummary());

        // 2. learn_network: K2 with a causal order, and one arc ruled out
        JSONObject learn = new JSONObject().put("algorithm", "K2")
                .put("order", new JSONArray("[\"Asia\", \"Fumante\", \"Tuberculose\", \"Cance\", \"Bronquite\","
                        + " \"TbOrca\", \"XRay\", \"Dispneia\"]"))
                .put("forbidden_arcs", new JSONArray("[[\"Asia\", \"Bronquite\"]]"));
        JSONObject learned = run(actions, session, "learn_network", learn).getData();
        JSONArray arcs = learned.getJSONArray("arcs");
        for (int i = 0; i < arcs.length(); i++) {
            System.out.println("  " + arcs.getJSONArray(i).getString(0) + " -> " + arcs.getJSONArray(i).getString(1));
        }

        // 3. fit_cpts: learn the tables again, the current ones worth 10 cases per row
        System.out.println(run(actions, session, "fit_cpts", new JSONObject().put("prior_weight", 10)).getSummary());

        // 4. query: the chance of cancer (column Cance) for a smoker
        JSONObject query = new JSONObject().put("targets", new JSONArray().put("Cance"))
                .put("evidence", new JSONObject().put("Fumante", "Smoker"));
        JSONObject cancer = run(actions, session, "query", query).getData().getJSONArray("posteriors").getJSONObject(0);
        int present = cancer.getJSONArray("states").toList().indexOf("Present");
        System.out.printf("P(Cance = Present | Fumante = Smoker) = %.3f%n",
                cancer.getJSONArray("probabilities").getDouble(present));
    }

    private static ActionResult run(ActionRegistry actions, NetworkSession session, String name, JSONObject args) {
        ActionResult result = actions.run(session, name, args);
        if (!result.isOk()) {
            throw new IllegalStateException(result.toString());
        }
        return result;
    }
}
```

```text title="Output"
Loaded chest from Chest_Clinic.txt: 1000 rows of 8 variables.
  Fumante -> Cance
  Cance -> TbOrca
  Tuberculose -> TbOrca
  TbOrca -> XRay
  Fumante -> Bronquite
  Bronquite -> Dispneia
  Cance -> Dispneia
Fitted 8 tables from chest (1000 rows, the current tables worth 10 cases per row).
P(Cance = Present | Fumante = Smoker) = 0.099
```

A ordem mantém todo arco apontando da causa para o efeito. O K2 não acha nenhum arco saindo de `Asia`: nesta
amostra, uma visita à Ásia muda pouco demais a chance de tuberculose para pagar pela tabela extra.

## Em quais classes você pode se apoiar: a API pública

Desde o Learning 1.17.0 ([#1720](https://github.com/UnBBayes/unbbayes/issues/1720)), as classes em que outros módulos
se apoiam levam a marca `@PublicApi` (`unbbayes.learning.PublicApi`). Dentro de uma versão maior do Learning, seus
membros públicos e protegidos ficam como estão, e o código escrito sobre elas continua compilando. Um membro novo pode
aparecer, mas nenhum é removido ou mudado antes do Learning 2.0.0. As classes marcadas são:

- os escores de `unbbayes.learning.score`: `DecomposableScore`, `LocalScore`, `BDeuScore`, `BayesianDirichletScore`,
  `CachedDecomposableScore` e `DiscreteData`;
- `unbbayes.learning.StructureConstraints`, os arcos obrigatórios e proibidos e a ordem;
- `unbbayes.learning.io.LearningDataSetIO`, que lê os arquivos de dados.

O resto do módulo é interno e pode mudar em qualquer versão. A marca fica disponível em tempo de execução, então um
programa ou uma verificação do build pode consultá-la:

```java
import unbbayes.learning.PublicApi;
import unbbayes.learning.score.BDeuScore;
import unbbayes.learning.search.HillClimbingSearch;

System.out.println(BDeuScore.class.isAnnotationPresent(PublicApi.class));          // true: safe to build on
System.out.println(HillClimbingSearch.class.isAnnotationPresent(PublicApi.class)); // false: internal, may change
```

Os testes do próprio módulo mantêm a promessa: o `PublicApiTest` compara as assinaturas de cada classe marcada com
`src/test/resources/unbbayes/learning/public-api.txt` e falha em qualquer diferença.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir de Java.
- [Learning](../wiki/unbbayes-learning.md) (em inglês): TAN, BAN, valores ausentes e arquivos compactados.
