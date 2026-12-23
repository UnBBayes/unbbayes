# Redes orientadas a objetos com a API

Esta é a página [Redes orientadas a objetos](redes-orientadas-a-objetos.md) sem o editor: um programa Java que
abre as mesmas classes de Star Trek, compila a classe principal numa rede multisseccionada (MSBN), insere as
mesmas evidências e lê as mesmas probabilidades. Use-o para montar e consultar OOBNs nos seus próprios
programas.

*In English: [Object-oriented networks with the API](../tutorials/oobn-api.md).*

<!-- api-tutorial: plugin=unbbayes.prs.oobn main=StarTrekOOBN args=modules/unbbayes.prs.oobn/examples/oobn/StarTrek/HarmPotentialST4T3.oobn -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed OOBN ZIP (with the
     MSBN ZIP it needs), runs it and compares its output with the Output block, on every build (#417, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala os ZIPs dos
    plug-ins OOBN e MSBN num download novo do UnBBayes, compila o programa desta página com eles, executa-o e
    confere que ele mostra exatamente a saída daqui. Veja os outros em [Tutoriais](../tutorials/index.md) (em
    inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes, da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- Os plug-ins OOBN e MSBN, `unbbayes.prs.oobn-<version>-dist.zip` e `unbbayes.prs.msbn-<version>-dist.zip`
  da mesma release, descompactados na pasta `plugins/`
  ([Instale o plug-in OOBN](redes-orientadas-a-objetos.md#instale-o-plug-in-oobn)). A pasta
  `examples/oobn/StarTrek/` do OOBN tem as classes, descritas em
  [O modelo](redes-orientadas-a-objetos.md#o-modelo).

## O programa

Salve-o como `StarTrekOOBN.java` na sua pasta do UnBBayes.

```java title="StarTrekOOBN.java"
import java.io.File;
import java.io.PrintStream;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IOOBNNode;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/** Opens the Star Trek OOBN, compiles it into an MSBN and asks it whether a ship may harm you. */
public class StarTrekOOBN {

    /** The nodes and states of StarShip0 the program prints. */
    private static final String[][] SHOWN = {
        { "Zone8_ZoneEShips", "C2" },
        { "StarShip0_OperatorSpecies", "Absurd" },
        { "StarShip0_OperatorSpecies", "Romulan" },
        { "StarShip0_OperatorSpecies", "Cardassian" },
        { "StarShip0_StarshipClass", "WarBird" },
        { "StarShip0_CloakMode", "True" },
        { "StarShip0_HarmPotential", "True" },
    };

    public static void main(String[] args) throws Exception {
        // The OOBN and MSBN plug-ins print debugging lines on standard output (#515): send them to the error output
        PrintStream out = System.out;
        System.setOut(System.err);

        // 1. Open the file; the classes it uses are read from the same folder
        File file = new File(args.length > 0 ? args[0] : "HarmPotentialST4T3.oobn");
        IObjectOrientedBayesianNetwork oobn = (IObjectOrientedBayesianNetwork) DefaultOOBNIO
                .newInstance(ObjectOrientedBayesianNetwork.newInstance("StarTrek")).load(file);
        IOOBNClass top = null;
        for (IOOBNClass oobnClass : oobn.getOOBNClassList()) {
            out.println("Class " + oobnClass.getClassName() + ": inputs " + names(oobnClass.getInputNodes())
                    + ", outputs " + names(oobnClass.getOutputNodes()));
            if (oobnClass.getClassName().equals("HarmPotentialST4T3")) {
                top = oobnClass;
            }
        }

        // 2. Compile the top class into an MSBN, one section per instance, then compile the MSBN
        SingleAgentMSBN msbn = (SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, top);
        Set<String> sections = new TreeSet<String>();
        for (int i = 0; i < msbn.getNetCount(); i++) {
            sections.add(msbn.getNetAt(i).getId());
        }
        out.println("Sections: " + sections);
        msbn.compile();

        // 3. The starship before any evidence: shift attention to its section and read it
        SubNetwork starship = section(msbn, "StarShip0");
        SubNetwork zone = section(msbn, "Zone8");
        msbn.shiftAttention(starship);
        float[] before = probabilities(starship);

        // 4. Two enemy ships in the zone: evidence in Zone8, then attention back on the starship
        msbn.shiftAttention(zone);
        ProbabilisticNode ships = (ProbabilisticNode) zone.getNode("Zone8_ZoneEShips");
        ships.addFinding(stateIndex(ships, "C2"));
        zone.updateEvidences();
        msbn.shiftAttention(starship);
        float[] after = probabilities(starship);

        out.println("StarShip0 before and after the evidence Zone8_ZoneEShips = C2:");
        out.println(String.format("%-26s %-11s %8s %10s", "Node", "State", "Before", "After"));
        for (int i = 0; i < SHOWN.length; i++) {
            out.println(String.format(Locale.ROOT, "%-26s %-11s %6.2f %% %8.2f %%", SHOWN[i][0], SHOWN[i][1],
                    100 * before[i], 100 * after[i]));
        }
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

    private static SubNetwork section(SingleAgentMSBN msbn, String id) {
        for (int i = 0; i < msbn.getNetCount(); i++) {
            if (msbn.getNetAt(i).getId().equals(id)) {
                return msbn.getNetAt(i);
            }
        }
        throw new IllegalArgumentException("no section " + id);
    }

    private static Set<String> names(Set<IOOBNNode> nodes) {
        Set<String> names = new TreeSet<String>();
        for (IOOBNNode node : nodes) {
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

Na sua pasta do UnBBayes, com `<oobn>` e `<msbn>` trocados pelas pastas dos plug-ins em `plugins/`
(`unbbayes.prs.oobn-<version>` e `unbbayes.prs.msbn-<version>`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/<oobn>/*:plugins/<msbn>/*" StarTrekOOBN.java
java -cp ".:unbbayes.jar:lib/*:plugins/<oobn>/*:plugins/<msbn>/*" StarTrekOOBN \
    plugins/<oobn>/examples/oobn/StarTrek/HarmPotentialST4T3.oobn
```

No Windows, separe o class path com `;` em vez de `:`. A saída de erro recebe linhas `log4j:WARN` e as linhas
de depuração dos plug-ins ([#515](https://github.com/UnBBayes/unbbayes/issues/515)); elas são inofensivas.

```text title="Output"
Class StarShip: inputs [StarShip_ZoneEShips, StarShip_ZoneFShips, Starship_DistFromOwn], outputs [CloakMode, HarmPotential, OperatorSpecies, StarshipClass]
Class Zone: inputs [CloakMode, ZoneMDPrev], outputs [ZoneEShips, ZoneFShips, ZoneMD, ZoneNature]
Class DistanceTimeslice: inputs [DistFromOwnPrev], outputs [DistFromOwn]
Class HarmPotentialST4T3: inputs [], outputs []
Sections: [DistanceTimeslice15, DistanceTimeslice18, DistanceTimeslice21, StarShip0, Zone8]
StarShip0 before and after the evidence Zone8_ZoneEShips = C2:
Node                       State         Before      After
Zone8_ZoneEShips           C2            2.41 %   100.00 %
StarShip0_OperatorSpecies  Absurd       86.07 %     0.19 %
StarShip0_OperatorSpecies  Romulan       2.72 %    24.59 %
StarShip0_OperatorSpecies  Cardassian    2.90 %    37.62 %
StarShip0_StarshipClass    WarBird       4.08 %    35.92 %
StarShip0_CloakMode        True          3.13 %    24.05 %
StarShip0_HarmPotential    True          8.12 %    57.45 %
```

As classes são as de [O modelo](redes-orientadas-a-objetos.md#o-modelo), e as probabilidades as do passo 4
[do tutorial com a interface](redes-orientadas-a-objetos.md#4-duas-naves-inimigas).

## Como funciona

1. **Abrir.** `DefaultOOBNIO` lê o arquivo `.oobn` e cada classe que ele cita, da mesma pasta, num
   `IObjectOrientedBayesianNetwork`. Cada `IOOBNClass` tem os seus nós de entrada (`getInputNodes()`), os seus
   nós de saída (`getOutputNodes()`) e todos os seus nós (`getAllNodes()`); na classe principal, as instâncias
   são nós do tipo `IOOBNNode.TYPE_INSTANCE`.
2. **Compilar a classe.** `OOBNToSingleAgentMSBNCompiler.compile(oobn, top)` faz o que o botão de compilar da
   lista de classes faz: monta uma `SingleAgentMSBN` com uma `SubNetwork` (seção) por instância, cujos nós
   levam o nome da instância (`Zone8_ZoneEShips`). Seções que compartilham nós se ligam por eles.
   `msbn.compile()` monta a hiperárvore e a árvore de junção de cada seção, como o botão de compilar da janela
   da MSBN.
3. **Ler uma seção.** Só a seção ativa está atualizada. `shiftAttention(section)` torna outra seção a ativa,
   levando a evidência pela hiperárvore, como um clique numa seção faz na interface.
4. **Inserir evidências.** `addFinding(state)` e `updateEvidences()` na seção ativa, como um duplo clique na
   árvore de evidências e **Propagar as evidências**. A nave vê a evidência depois do próximo
   `shiftAttention(starship)`.

Os plug-ins escrevem linhas de depuração na saída padrão ([#515](https://github.com/UnBBayes/unbbayes/issues/515)),
então o programa guarda a saída padrão de verdade em `out` e manda o resto para a saída de erro.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes em Java.
- [Redes orientadas a objetos](redes-orientadas-a-objetos.md): as classes e instâncias desenhadas no editor.
