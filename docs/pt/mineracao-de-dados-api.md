# Aprender uma árvore de decisão com a API

Esta é a página [Aprender uma árvore de decisão com o UnBMiner](mineracao-de-dados.md) sem o editor: um programa
Java que lê os mesmos 14 dias de tempo, aprende a mesma árvore de decisão ID3, mede quantos dias ela classifica
certo e decide sobre um dia novo. Use-o para aprender árvores nos seus próprios programas, ou a partir de muitos
arquivos de dados de uma vez.

*In English: [Learn a decision tree with the API](../tutorials/data-mining-api.md).*

!!! warning "Experimental"
    O plug-in de mineração de dados é **experimental**: este programa funciona e é testado, mas a API do plug-in
    é antiga e parte dela está quebrada (veja [Problemas conhecidos](mineracao-de-dados.md#problemas-conhecidos)).

<!-- api-tutorial: plugin=unbbayes.datamining main=LearnDecisionTree args=modules/unbbayes.datamining/examples/weather.nominal.arff -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed data-mining ZIP,
     runs it and compares its output with the Output block, on every build (#507, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in de mineração de dados num download novo do UnBBayes, compila o programa desta página com ele,
    executa-o e confere que ele imprime exatamente a saída mostrada aqui. Veja os outros em
    [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in de mineração de dados, `unbbayes.datamining-<version>-dist.zip`, e o plug-in Learning de que ele
  precisa, `unbbayes.learning-<version>-dist.zip`, da mesma release, descompactados na pasta `plugins/`
  ([Instale o plug-in de mineração de dados](mineracao-de-dados.md#instale-o-plug-in-de-mineração-de-dados)).
  O jar de mineração de dados, `plugins/unbbayes.datamining-<version>/unbbayes.datamining-<version>.jar`, tem
  as classes, e a pasta `examples/` dele tem os dados, `weather.nominal.arff` (descritos em
  [Os dados](mineracao-de-dados.md#os-dados)).

## O programa

Salve-o como `LearnDecisionTree.java` na sua pasta do UnBBayes.

```java title="LearnDecisionTree.java"
import java.io.File;

import unbbayes.datamining.classifiers.decisiontree.Id3;
import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.Attribute;
import unbbayes.datamining.datamanipulation.Instance;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.datamining.evaluation.Evaluation;

/** Learns an ID3 decision tree from weather.nominal.arff, evaluates it and classifies a new day. */
public class LearnDecisionTree {

    public static void main(String[] args) throws Exception {
        // 1. Read the data: an ARFF file, one day per line; the last attribute, play, is the class
        File file = new File(args.length > 0 ? args[0] : "weather.nominal.arff");
        ArffLoader loader = new ArffLoader(file, -1);
        while (loader.getInstance()) {
            // reads one instance per call, until the end of the file
        }
        InstanceSet days = loader.getInstanceSet();
        days.setClassIndex(days.numAttributes() - 1);
        System.out.println("Read " + days.numInstances() + " days of " + days.numAttributes()
                + " attributes; the class is " + days.getClassAttribute().getAttributeName() + ".");

        // 2. Learn the tree, as the Learn button of Select Program > ID3 Classifier does
        Id3 id3 = new Id3();
        id3.buildClassifier(days);
        System.out.println("Decision tree:" + id3);

        // 3. Evaluate it on the same days: how many does it classify right?
        Evaluation evaluation = new Evaluation(days, id3);
        evaluation.evaluateModel(id3, days);
        System.out.println();
        System.out.println("Correctly classified: " + evaluation.correct() + " of " + evaluation.numInstances());
        int[][] matrix = evaluation.getConfusionMatrix();
        Attribute play = days.getClassAttribute();
        for (int actual = 0; actual < matrix.length; actual++) {
            for (int predicted = 0; predicted < matrix[actual].length; predicted++) {
                System.out.println("  play = " + play.value(actual) + ", classified as " + play.value(predicted)
                        + ": " + matrix[actual][predicted]);
            }
        }

        // 4. Classify a new day: sunny, cool, humid and windy
        Instance day = new Instance(days.numAttributes());
        day.setInstanceSet(days);
        String[] values = { "sunny", "cool", "high", "TRUE" };
        for (int i = 0; i < values.length; i++) {
            day.setValue(i, days.getAttribute(i).indexOfValue(values[i]));
        }
        day.setClassMissing();
        day.setWeight(1);
        System.out.println();
        System.out.println("A sunny, cool, humid, windy day: play = " + play.value(id3.classifyInstance(day)));
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pelas versões dos plug-ins (os nomes das pastas deles em
`plugins/`):

```sh
CP="unbbayes.jar:lib/*:plugins/unbbayes.datamining-<version>/*:plugins/unbbayes.datamining-<version>/lib/*:plugins/unbbayes.learning-<version>/*"
javac -cp "$CP" LearnDecisionTree.java
java -cp ".:$CP" LearnDecisionTree plugins/unbbayes.datamining-<version>/examples/weather.nominal.arff
```

No Windows, separe o class path com `;` em vez de `:`. Primeiro o programa imprime algumas linhas `log4j:WARN`
na saída de erro; elas são inofensivas.

```text title="Output"
Read 14 days of 5 attributes; the class is play.
Decision tree:
outlook = rainy
| windy = FALSE: play = yes (3.0)
| windy = TRUE: play = no (2.0)
outlook = overcast: play = yes (4.0)
outlook = sunny
| humidity = normal: play = yes (2.0)
| humidity = high: play = no (3.0)

Correctly classified: 14 of 14
  play = yes, classified as yes: 9
  play = yes, classified as no: 0
  play = no, classified as yes: 0
  play = no, classified as no: 5

A sunny, cool, humid, windy day: play = no
```

É a árvore do passo 2 do [tutorial com o editor](mineracao-de-dados.md#2-aprenda-a-árvore), impressa com um
ramo por linha: `|` marca um nível, e o número entre colchetes é o número de dias que chegam à folha. O dia novo
termina na folha do passo 3.

## Como funciona

1. **Ler os dados.** `ArffLoader` lê um arquivo ARFF, uma instância por chamada de `getInstance()`, e
   `getInstanceSet()` devolve todas. `TxtLoader` faz o mesmo para arquivos de texto com uma linha de cabeçalho.
   A interface pergunta antes o tipo de cada atributo (a **Escolha dos Tipos de Atributos**, *Attribute Type
   Chooser*); sem ela, os tipos vêm do cabeçalho do ARFF. `setClassIndex` diz qual atributo é a classe: aqui o
   último, `play`.
2. **Aprender a árvore.** `Id3.buildClassifier` constrói a árvore por ganho de informação, como o botão de
   aprender faz; `toString()` a imprime e `getTree()` a devolve como uma `JTree` do Swing, que a aba
   **Inferência** mostra. `C45` (mesmo pacote) funciona do mesmo jeito e também aceita atributos numéricos.
3. **Avaliar.** `Evaluation` conta as classificações certas e erradas e preenche a matriz de confusão (linhas:
   a classe verdadeira; colunas: a classe dada). Aqui ela testa a árvore nos dias com que ela aprendeu, então
   acerta todos os 14: o ID3 cresce a árvore até cada ramo ser puro. Teste em dias que a árvore não viu para
   saber quão bem ela generaliza. Chame `evaluateModel(classifier, data)`, com os dados:
   `evaluateModel(classifier)` imprime uma linha de depuração
   ([#521](https://github.com/UnBBayes/unbbayes/issues/521)).
4. **Classificar um dia novo.** Uma `Instance` guarda um índice de valor por atributo (`indexOfValue` converte o
   nome de um valor no seu índice) mais um peso, e conhece seus atributos por `setInstanceSet`. A classe fica
   faltando; `classifyInstance` percorre a árvore e devolve o índice da classe.

Para experimentar o Bayes ingênuo, troque `Id3` por `unbbayes.datamining.classifiers.NaiveBayes`, mas leia antes
a [#516](https://github.com/UnBBayes/unbbayes/issues/516): as probabilidades dele estão erradas.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
- [Aprender uma rede a partir de dados com a API](aprendizagem-api.md): aprender uma rede bayesiana em vez de
  uma árvore.
