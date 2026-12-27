# Redes multisseccionadas com a API

Esta é a página [Redes multisseccionadas](redes-multisseccionadas.md) sem o editor: um programa Java que abre a
mesma pasta de seções, encontra os nós que elas compartilham, compila-as, insere as mesmas duas evidências em
duas seções e lê uma terceira depois de cada uma. Use-o para consultar MSBNs nos seus próprios programas.

*In English: [Multiply-sectioned networks with the API](../tutorials/msbn-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.msbn main=StarTrekMSBN args=modules/unbbayes.prs.msbn/examples/msbn/starTrek -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed MSBN ZIP, runs it
     and compares its output with the Output block, on every build (#418, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in MSBN num download novo do UnBBayes, compila o programa desta página com ele, executa-o e confere que
    ele mostra exatamente a saída daqui. Veja os outros em [Tutoriais](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes, da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in MSBN, `unbbayes.prs.msbn-<version>-dist.zip` da mesma release, descompactado na pasta `plugins/`
  ([Instale o plug-in MSBN](redes-multisseccionadas.md#instale-o-plug-in-msbn)). A pasta
  `examples/msbn/starTrek/` dele tem as seções, descritas em [O modelo](redes-multisseccionadas.md#o-modelo).

## O programa

Salve-o como `StarTrekMSBN.java` na sua pasta do UnBBayes.

```java title="StarTrekMSBN.java"
import java.io.File;
import java.io.PrintStream;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;

/** Opens the Star Trek MSBN, enters evidence in two sections and reads a third one after each. */
public class StarTrekMSBN {

    /** The nodes and states of StarShip0 the program prints. */
    private static final String[][] SHOWN = {
        { "Zone8_ZoneEShips", "C2" },
        { "StarShip0_OperatorSpecies", "Cardassian" },
        { "DistanceTimeslice15_DistFromOwn", "Phaser2Range" },
        { "DistanceTimeslice15_DistFromOwn", "OutOfRange" },
        { "StarShip0_HarmPotential", "True" },
    };

    public static void main(String[] args) throws Exception {
        // The MSBN plug-in prints debugging lines on standard output (#515): send them to the error output
        PrintStream out = System.out;
        System.setOut(System.err);

        // 1. Open the folder: one section per .net file; nodes with the same name are shared
        SingleAgentMSBN msbn = DefaultMSBNIO.newInstance().loadMSBN(new File(args.length > 0 ? args[0] : "starTrek"));
        TreeMap<String, SubNetwork> sections = new TreeMap<String, SubNetwork>();
        for (int i = 0; i < msbn.getNetCount(); i++) {
            sections.put(msbn.getNetAt(i).getId(), msbn.getNetAt(i));
        }
        for (SubNetwork section : sections.values()) {
            out.println("Section " + section.getId() + ": " + nodes(section));
        }
        for (String a : sections.keySet()) {
            for (String b : sections.tailMap(a, false).keySet()) {
                Set<String> shared = nodes(sections.get(a));
                shared.retainAll(nodes(sections.get(b)));
                if (!shared.isEmpty()) {
                    out.println("Shared by " + a + " and " + b + ": " + shared);
                }
            }
        }

        // 2. Compile: the hypertree of sections, and a junction tree in each
        msbn.compile();
        SubNetwork starship = sections.get("StarShip0");
        msbn.shiftAttention(starship);
        float[][] p = new float[3][];
        p[0] = probabilities(starship);

        // 3. Two enemy ships in the zone: evidence in Zone8, then attention back on the starship
        evidence(msbn, sections.get("Zone8"), "Zone8_ZoneEShips", "C2");
        msbn.shiftAttention(starship);
        p[1] = probabilities(starship);

        // 4. Two time steps ago the ship was out of range: evidence in DistanceTimeslice21
        evidence(msbn, sections.get("DistanceTimeslice21"), "DistanceTimeslice21_DistFromOwn", "OutOfRange");
        msbn.shiftAttention(starship);
        p[2] = probabilities(starship);

        out.println("StarShip0 before any evidence, after ZoneEShips = C2, and after DistFromOwn = OutOfRange at time 21:");
        out.println(String.format("%-32s %-13s %8s %10s %10s", "Node", "State", "Before", "C2", "OutOfRange"));
        for (int i = 0; i < SHOWN.length; i++) {
            out.println(String.format(Locale.ROOT, "%-32s %-13s %6.2f %% %8.2f %% %8.2f %%", SHOWN[i][0],
                    SHOWN[i][1], 100 * p[0][i], 100 * p[1][i], 100 * p[2][i]));
        }
    }

    /** Shifts attention to a section and enters a finding in it. */
    private static void evidence(SingleAgentMSBN msbn, SubNetwork section, String nodeName, String state)
            throws Exception {
        msbn.shiftAttention(section);
        ProbabilisticNode node = (ProbabilisticNode) section.getNode(nodeName);
        node.addFinding(stateIndex(node, state));
        section.updateEvidences();
    }

    /** The probabilities of the SHOWN states, read in a section. */
    private static float[] probabilities(SubNetwork section) {
        float[] p = new float[SHOWN.length];
        for (int i = 0; i < SHOWN.length; i++) {
            ProbabilisticNode node = (ProbabilisticNode) section.getNode(SHOWN[i][0]);
            p[i] = node.getMarginalAt(stateIndex(node, SHOWN[i][1]));
        }
        return p;
    }

    private static Set<String> nodes(SubNetwork section) {
        Set<String> names = new TreeSet<String>();
        for (Node node : section.getNodes()) {
            names.add(node.getName());
        }
        return names;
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

Na sua pasta do UnBBayes, com `<msbn>` trocado pela pasta do plug-in em `plugins/`
(`unbbayes.prs.msbn-<version>`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/<msbn>/*" StarTrekMSBN.java
java -cp ".:unbbayes.jar:lib/*:plugins/<msbn>/*" StarTrekMSBN plugins/<msbn>/examples/msbn/starTrek
```

No Windows, separe o class path com `;` em vez de `:`. A saída de erro recebe linhas `log4j:WARN` e as linhas
de depuração do plug-in ([#515](https://github.com/UnBBayes/unbbayes/issues/515)); elas são inofensivas.

```text title="Output"
Section DistanceTimeslice15: [DistanceTimeslice15_DistFromOwn, DistanceTimeslice18_DistFromOwn]
Section DistanceTimeslice18: [DistanceTimeslice18_DistFromOwn, DistanceTimeslice21_DistFromOwn]
Section DistanceTimeslice21: [DistanceTimeslice21_DistFromOwn, DistanceTimeslice21_DistFromOwnPrev]
Section StarShip0: [DistanceTimeslice15_DistFromOwn, StarShip0_CloakMode, StarShip0_HarmPotential, StarShip0_OperatorSpecies, StarShip0_StarshipClass, Zone8_ZoneEShips, Zone8_ZoneFShips]
Section Zone8: [Zone8_CloakMode, Zone8_ZoneEShips, Zone8_ZoneFShips, Zone8_ZoneMD, Zone8_ZoneMDPrev, Zone8_ZoneNature]
Shared by DistanceTimeslice15 and DistanceTimeslice18: [DistanceTimeslice18_DistFromOwn]
Shared by DistanceTimeslice15 and StarShip0: [DistanceTimeslice15_DistFromOwn]
Shared by DistanceTimeslice18 and DistanceTimeslice21: [DistanceTimeslice21_DistFromOwn]
Shared by StarShip0 and Zone8: [Zone8_ZoneEShips, Zone8_ZoneFShips]
StarShip0 before any evidence, after ZoneEShips = C2, and after DistFromOwn = OutOfRange at time 21:
Node                             State           Before         C2 OutOfRange
Zone8_ZoneEShips                 C2              2.41 %   100.00 %   100.00 %
StarShip0_OperatorSpecies        Cardassian      2.90 %    37.62 %    37.62 %
DistanceTimeslice15_DistFromOwn  Phaser2Range   22.14 %    22.14 %    13.60 %
DistanceTimeslice15_DistFromOwn  OutOfRange     18.81 %    18.81 %    43.93 %
StarShip0_HarmPotential          True            8.12 %    57.45 %    36.33 %
```

As seções e os nós compartilhados são os de [O modelo](redes-multisseccionadas.md#o-modelo), e as
probabilidades as [do tutorial com a interface](redes-multisseccionadas.md#5-a-nave-estava-fora-de-alcance).

## Como funciona

1. **Abrir.** `DefaultMSBNIO.loadMSBN(folder)` lê cada arquivo `.net` da pasta como uma `SubNetwork` (uma
   seção) de uma `SingleAgentMSBN`. Arquivos sem a extensão `.net` são ignorados. As seções se ligam pelos nós
   que compartilham, que têm o mesmo nome nos dois arquivos; a tabela de verdade de um nó compartilhado fica
   numa seção, e as outras seções lhe dão uma tabela uniforme.
2. **Compilar.** `compile()` confere as seções, liga-as numa árvore (a *hiperárvore*, com raiz na primeira
   seção), triangula-as para que concordem sobre o que compartilham, monta uma árvore de junção em cada uma e
   torna as suas crenças consistentes. `compile(section)` faz o mesmo e torna aquela seção a ativa.
3. **Mudar a atenção.** `shiftAttention(section)` torna aquela seção a ativa. Uma verossimilhança em um nó que
   ela compartilha passa para ela, para que possa ser mudada ali.
4. **Inserir evidências.** `addFinding(state)` e `updateEvidences()` na seção ativa, como fazem um duplo clique
   na árvore de evidências e **Propagar as evidências**. Todas as seções ficam atualizadas com as evidências de
   todas, em qualquer ordem em que tenham sido inseridas: a evidência em `DistanceTimeslice21` chega a StarShip0
   por DistanceTimeslice18 e DistanceTimeslice15. Se elas não puderem ser todas verdadeiras,
   `updateEvidences()` lança uma `ImpossibleEvidenceException`.
5. **Retirar evidências.** `resetEvidence()` no nó e `updateEvidences()` retiram uma evidência, também uma que
   foi inserida em outra seção em um nó compartilhado. `clearFindings()` da MSBN retira todas.

O plug-in escreve linhas de depuração na saída padrão ([#515](https://github.com/UnBBayes/unbbayes/issues/515)),
então o programa guarda a saída padrão de verdade em `out` e manda o resto para a saída de erro.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes em Java.
- [Redes multisseccionadas](redes-multisseccionadas.md): os mesmos passos no editor.
