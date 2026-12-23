# Atualizar uma rede com dados novos com a API

Esta é a página [Atualizar uma rede com dados novos](aprendizagem-incremental.md) sem o editor: um programa
Java que atualiza a rede aprendida a partir dos 1.000 pacientes da clínica de doenças do tórax, primeiro com
esses pacientes e depois com 500 novos, e pergunta à rede atualizada sobre um paciente que visitou a Ásia.
Use-o para atualizar redes nos seus próprios programas, por exemplo cada vez que chega um lote novo de dados.

*In English: [Update a network with new data with the API](../tutorials/incremental-learning-api.md).*

<!-- api-tutorial: plugin=unbbayes.learning.incrementalLearning main=UpdateWithNewData args=modules/unbbayes.learning.incrementalLearning/examples/Chest_Clinic_learned.net modules/unbbayes.learning.incrementalLearning/examples/Chest_Clinic.txt modules/unbbayes.learning.incrementalLearning/examples/Chest_Clinic_new_cases.txt -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed Incremental
     Learning ZIP, runs it and compares its output with the Output block, on every build (#415, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in de aprendizagem incremental num download novo do UnBBayes, compila o programa desta página com ele,
    executa-o e confere que ele mostra exatamente a saída daqui. Veja os outros em
    [Tutoriais](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes, da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- Os plug-ins de aprendizagem e de aprendizagem incremental, `unbbayes.learning-<version>-dist.zip` e
  `unbbayes.learning.incrementalLearning-<version>-dist.zip` da mesma release, descompactados na pasta
  `plugins/`
  ([Instale o plug-in de aprendizagem incremental](aprendizagem-incremental.md#instale-o-plug-in-de-aprendizagem-incremental)).
  A pasta `examples/` da aprendizagem incremental tem os três arquivos de
  [Os dados](aprendizagem-incremental.md#os-dados).

## O programa

Salve-o como `UpdateWithNewData.java` na sua pasta do UnBBayes.

```java title="UpdateWithNewData.java"
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import unbbayes.io.NetIO;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.learning.incrementalLearning.controller.ILController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Updates a learned network with new cases, as two runs of Tools > Incremental Learning do. */
public class UpdateWithNewData {

    public static void main(String[] args) throws Exception {
        // the network learned from Chest_Clinic.txt, the cases it was learned from, and the new cases
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(args[0]));
        File firstCases = new File(args[1]);
        File newCases = new File(args[2]);
        List<String> arcsBefore = arcs(net);
        ProbabilisticNetwork before = learnTables(net, firstCases);

        // 1. First update: there is no frontier set yet, so the structure stays and the counts are stored
        List<Object> frontierSet = new ArrayList<Object>();
        update(net, frontierSet, firstCases);
        System.out.println("Arcs after the first update: " + arcs(net).size() + ", "
                + (arcs(net).equals(arcsBefore) ? "the same as before" : "changed"));

        // 2. Second update: the new cases against the stored counts
        update(net, frontierSet, newCases);
        System.out.println("Arcs the new cases add:");
        for (String arc : arcs(net)) {
            if (!arcsBefore.contains(arc)) {
                System.out.println("  " + arc);
            }
        }

        // 3. The tables of the new structure, learned from the new cases, as the plug-in shows them
        ProbabilisticNetwork after = learnTables(net, newCases);
        System.out.println(String.format("%-12s %-10s %8s %10s", "Node", "State", "Before", "After"));
        for (Node node : before.getNodes()) {
            ProbabilisticNode b = (ProbabilisticNode) node;
            ProbabilisticNode a = (ProbabilisticNode) after.getNode(node.getName());
            for (int s = 0; s < b.getStatesSize(); s++) {
                System.out.println(String.format(Locale.ROOT, "%-12s %-10s %6.2f %% %8.2f %%", b.getName(),
                        b.getStateAt(s), 100 * b.getMarginalAt(s), 100 * a.getMarginalAt(s)));
            }
        }

        // 4. A patient who visited Asia
        System.out.println(String.format(Locale.ROOT,
                "P(Tuberculose = Present | Asia = Visit): before %.2f %%, after %.2f %%",
                100 * tuberculosisGivenVisit(before), 100 * tuberculosisGivenVisit(after)));
    }

    /** One run of Tools > Incremental Learning: revises the structure of net and updates frontierSet. */
    private static void update(ProbabilisticNetwork net, List<Object> frontierSet, File data) throws Exception {
        TextModeConstructionController reader = new TextModeConstructionController(data, net);
        new ILController(net, frontierSet, new ArrayList<Node>(reader.getVariablesList()), reader.getMatrix(),
                reader.getRepeatingRows(), reader.getCaseNumber(), reader.isCompacted());
    }

    /** A compiled network with the arcs of net and tables learned from the cases in data. */
    private static ProbabilisticNetwork learnTables(ProbabilisticNetwork net, File data) throws Exception {
        TextModeConstructionController reader = new TextModeConstructionController(data, net);
        List<LearningNode> variables = reader.getVariablesList();
        TextModeLearningToolkit learner = new TextModeLearningToolkit(net, variables);
        learner.setData(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
                reader.isCompacted());
        learner.buildNet(false); // the arcs of net; learn no new ones
        learner.runParameterLearning(variables, reader.getMatrix(), reader.getRepeatingRows(),
                reader.getCaseNumber());
        ProbabilisticNetwork learned = learner.getLearnedNet();
        new JunctionTreeAlgorithm(learned).run();
        return learned;
    }

    /** Enters Asia = Visit, propagates it, and reads P(Tuberculose = Present). */
    private static float tuberculosisGivenVisit(ProbabilisticNetwork net) {
        JunctionTreeAlgorithm inference = new JunctionTreeAlgorithm(net);
        inference.run();
        ProbabilisticNode asia = (ProbabilisticNode) net.getNode("Asia");
        asia.addFinding(stateIndex(asia, "Visit"));
        inference.propagate();
        ProbabilisticNode tuberculosis = (ProbabilisticNode) net.getNode("Tuberculose");
        return tuberculosis.getMarginalAt(stateIndex(tuberculosis, "Present"));
    }

    private static List<String> arcs(ProbabilisticNetwork net) {
        List<String> arcs = new ArrayList<String>();
        for (Node child : net.getNodes()) {
            for (Node parent : child.getParents()) {
                arcs.add(parent.getName() + " -> " + child.getName());
            }
        }
        return arcs;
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

Na sua pasta do UnBBayes, com cada `<version>` trocado pela versão do plug-in (os nomes das pastas deles em
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.learning-<version>/*:plugins/unbbayes.learning.incrementalLearning-<version>/*"
EX=plugins/unbbayes.learning.incrementalLearning-<version>/examples
javac -cp "$CP" UpdateWithNewData.java
java -cp ".:$CP" UpdateWithNewData $EX/Chest_Clinic_learned.net $EX/Chest_Clinic.txt $EX/Chest_Clinic_new_cases.txt
```

No Windows (Prompt de Comando), use `set CP=...` com `;` em vez de `:`, e `%CP%` e `%EX%`. O programa mostra
antes algumas linhas `log4j:WARN` na saída de erro; elas são inofensivas.

```text title="Output"
Arcs after the first update: 7, the same as before
Arcs the new cases add:
  Tuberculose -> Asia
  Dispneia -> Tuberculose
Node         State        Before      After
Asia         No_Visit    98.90 %    48.63 %
Asia         Visit        1.10 %    51.37 %
Tuberculose  Absent      99.30 %    86.34 %
Tuberculose  Present      0.70 %    13.66 %
Fumante      Smoker      48.70 %    47.61 %
Fumante      NonSmoker   51.30 %    52.39 %
Cance        Absent      94.02 %    95.04 %
Cance        Present      5.98 %     4.96 %
TbOrca       False       93.47 %    82.72 %
TbOrca       True         6.53 %    17.28 %
XRay         Normal      87.79 %    77.91 %
XRay         Abnormal    12.21 %    22.09 %
Bronquite    Present     43.92 %    45.63 %
Bronquite    Absent      56.08 %    54.37 %
Dispneia     Present     41.67 %    48.23 %
Dispneia     Absent      58.33 %    51.77 %
P(Tuberculose = Present | Asia = Visit): before 0.70 %, after 25.43 %
```

São os arcos, as probabilidades e a resposta [do tutorial com a interface](aprendizagem-incremental.md).

## Como funciona

1. **Leia os dados com os estados da rede.** `TextModeConstructionController(file, net)` lê um arquivo de
   dados cujas colunas são os nós da rede, usando os estados que a rede dá a eles.
2. **Atualize a estrutura.** `ILController` é o código de **Ferramentas > Aprendizagem Incremental** sem as
   suas janelas. Ele recebe a rede, o conjunto de fronteira (uma lista, vazia da primeira vez), os
   `LearningNode`s dos dados e os dados, e muda os pais da rede ali mesmo. Ele também preenche de novo o
   conjunto de fronteira com as contagens desses dados: guarde a lista (ou salve-a com
   `new ILIO().makeContFile(frontierSet, file)`) para a próxima atualização.
3. **Aprenda as tabelas.** O plug-in aprende as tabelas da nova estrutura a partir dos dados novos. Aqui
   `TextModeLearningToolkit(net, variables)` com `buildNet(false)` pega os arcos de `net` sem aprender nenhum,
   e `runParameterLearning` preenche cada tabela com as contagens dos dados.
4. **Compile e pergunte.** `JunctionTreeAlgorithm.run()` compila a rede; `addFinding` e `propagate()` inserem
   Asia = Visit, como **Propagar as evidências** faz. Salve o resultado com `new NetIO().save(file, net)`.

## Próximos passos

- [Aprender uma rede a partir de dados com a API](aprendizagem-api.md): aprender a primeira rede a partir de dados.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes em Java.
