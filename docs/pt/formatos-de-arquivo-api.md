# Abrir e salvar outros formatos com a API

Esta é a página [Abrir e salvar outros formatos](formatos-de-arquivo.md) sem o editor: um programa Java que abre
uma rede feita no [Netica](https://www.norsys.com/) (`.dne`), salva-a como XMLBIF (`.xml`), como NET compactado
com GZIP (`.net.gz`) e de novo como Netica, abre cada arquivo salvo e confere que as probabilidades são as mesmas.
Use-o para converter redes entre formatos nos seus próprios programas, ou em lote.

*In English: [Open and save other formats with the API](../tutorials/file-formats-tutorial-api.md).*

<!-- api-tutorial: plugin=core main=ConvertFormats args=release-examples/bn/dne/Threat_Assessment.dne target/api-tutorials/file-formats-converted -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the core download (plugin=core:
     these readers and writers are part of it, no ZIP), runs it and compares its output with the Output block, on
     every build (#412, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) descompacta o download
    do UnBBayes, compila o programa desta página com ele, executa o programa e confere que ele imprime exatamente
    a saída mostrada aqui. Veja os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`. Nada mais: os leitores e gravadores desses formatos estão em `unbbayes.jar`,
  e a pasta `plugins/` do download já tem os plug-ins que os mostram no editor (`unbbayes.io.DneIO`,
  `unbbayes.io.XMLBIFIO`, `unbbayes.io.GZIPNetIO`).
- O exemplo `examples/bn/dne/Threat_Assessment.dne`, que vem no download.

## O programa

Salve-o como `ConvertFormats.java` na sua pasta do UnBBayes.

```java title="ConvertFormats.java"
import java.io.File;
import java.util.Locale;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.GZIPNetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Opens a Netica .dne network, saves it as XMLBIF, as NET in GZIP and as Netica again, opens each saved file and
 * checks that the probabilities after compiling are the same.
 */
public class ConvertFormats {

    /** The probabilities to compare: P(node = state). */
    static final String[][] SHOWN = { { "Threat", "High" }, { "AttackProfile", "Aggresive" },
            { "IFF", "Garbled" }, { "IDPlatform", "Airliner" } };

    public static void main(String[] args) throws Exception {
        File dne = new File(args.length > 0 ? args[0] : "examples/bn/dne/Threat_Assessment.dne");
        File folder = new File(args.length > 1 ? args[1] : "converted");
        folder.mkdirs();

        // 1. Open the Netica file and compile it
        ProbabilisticNetwork net = (ProbabilisticNetwork) new DneIO().load(dne);
        System.out.println("Opened " + dne.getName() + ": network " + net.getName() + ", "
                + net.getNodeCount() + " nodes");
        StringBuilder nodes = new StringBuilder(String.format(Locale.ROOT, "%-27s", "File"));
        StringBuilder states = new StringBuilder(String.format(Locale.ROOT, "%-27s", ""));
        for (String[] shown : SHOWN) {
            nodes.append(String.format(Locale.ROOT, " %13s", shown[0]));
            states.append(String.format(Locale.ROOT, " %13s", "= " + shown[1]));
        }
        System.out.println(nodes);
        System.out.println(states.toString().replaceAll("\\s+$", ""));
        show(dne.getName(), net);

        // 2. Save it in each format, open the saved file with the same class, compile it again
        BaseIO[] writers = { new XMLBIFIO(), new GZIPNetIO(), new DneIO() };
        String[] names = { "Threat_Assessment.xml", "Threat_Assessment.net.gz", "Threat_Assessment_copy.dne" };
        for (int i = 0; i < writers.length; i++) {
            File saved = new File(folder, names[i]);
            writers[i].save(saved, net);
            ProbabilisticNetwork back = (ProbabilisticNetwork) writers[i].load(saved);
            show(saved.getName(), back);
        }
    }

    /** Compiles the network and prints one line: the file name and the probabilities of SHOWN. */
    static void show(String label, ProbabilisticNetwork net) {
        new JunctionTreeAlgorithm(net).run();
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "%-27s", label));
        for (String[] shown : SHOWN) {
            ProbabilisticNode node = (ProbabilisticNode) net.getNode(shown[0]);
            int state = -1;
            for (int s = 0; s < node.getStatesSize(); s++) {
                if (node.getStateAt(s).equals(shown[1])) {
                    state = s;
                }
            }
            line.append(String.format(Locale.ROOT, " %11.2f %%", 100 * node.getMarginalAt(state)));
        }
        System.out.println(line);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes:

```sh
javac -cp "unbbayes.jar:lib/*" ConvertFormats.java
java -cp ".:unbbayes.jar:lib/*" ConvertFormats examples/bn/dne/Threat_Assessment.dne converted
```

No Windows, separe o class path com `;` em vez de `:`. O programa pode imprimir algumas linhas `log4j:WARN` na
saída de erro; elas são inofensivas. Ele grava os três arquivos na pasta `converted`.

```text title="Output"
Opened Threat_Assessment.dne: network Threat_Assessment_v3, 13 nodes
File                               Threat AttackProfile           IFF    IDPlatform
                                   = High   = Aggresive     = Garbled    = Airliner
Threat_Assessment.dne             33.55 %       26.00 %       28.85 %       15.37 %
Threat_Assessment.xml             33.55 %       26.00 %       28.85 %       15.37 %
Threat_Assessment.net.gz          33.55 %       26.00 %       28.85 %       15.37 %
Threat_Assessment_copy.dne        33.55 %       26.00 %       28.85 %       15.37 %
```

São os números do [tutorial com o editor](formatos-de-arquivo.md#2-compile-a-rede): todos os formatos dão as
mesmas probabilidades.

## Como funciona

1. **Uma classe por formato.** Cada formato tem uma classe no pacote `unbbayes.io` que implementa `BaseIO`:
   `load(File)` lê uma rede e `save(File, Graph)` grava uma. `DneIO` é o `.dne` do Netica, `XMLBIFIO` é o XMLBIF
   do UnBBayes (lê as versões 0.4 a 0.6 e grava a 0.6), e `GZIPNetIO` é o formato `.net` do Hugin compactado com
   GZIP. `NetIO` é o `.net` simples. O editor usa as mesmas classes, pelos plug-ins da sua pasta `plugins/`, e
   escolhe uma pela extensão do arquivo.
2. **Netica, nos dois sentidos.** Em Java, `DneIO.save` grava um arquivo do Netica que `DneIO.load` lê de volta,
   como mostra a última linha. O editor ainda não oferece isso: o seu **Salvar como...** (*Save as...*) recusa
   um nome `.dne` (veja o [tutorial com o editor](formatos-de-arquivo.md#5-e-salvar-no-formato-do-netica)).
3. **As mesmas probabilidades.** `JunctionTreeAlgorithm` compila cada rede; `getMarginalAt(state)` é a
   probabilidade de um estado. As quatro linhas concordam até a última casa decimal, então as tabelas passaram
   por todos os formatos.

## Próximos passos

- [File formats](../reference/file-formats.md) (em inglês): o que cada formato mantém e perde.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
