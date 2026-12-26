# Usar o UnBBayes como biblioteca Java

O núcleo do UnBBayes é uma biblioteca Java, além de um editor: seu programa pode abrir uma rede, compilá-la, inserir
evidências, ler as probabilidades e salvá-la, sem nenhuma janela. Esta página mostra como fazer isso em Java, e
aonde ir para Python e para chats com IA.

*In English: [Using UnBBayes as a library](../developer/library.md).* Para os plug-ins MEBN e PR-OWL, e para a lista
maior de classes de exemplo, veja a página do wiki (em inglês) [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md).

## Obter os jars

**Com Maven ou Gradle**, dependa do núcleo, que está no Maven Central a partir da 4.49.0:

```xml
<dependency>
  <groupId>org.unbbayes</groupId>
  <artifactId>unbbayes</artifactId>
  <version>4.49.0</version>
</dependency>
```

**Sem ferramenta de build**, use o jar e a pasta `lib/` do zip da versão
([`unbbayes-4.49.0.zip`](https://github.com/UnBBayes/unbbayes/releases/tag/v4.49.0)), ou de um zip que você gere a
partir do código-fonte (veja [Instalar e executar](instalar.md)). Coloque o jar **e todos os jars de `lib/`** no
classpath:

```sh
javac -cp "unbbayes-4.49.0.jar:lib/*" AsiaExample.java
java  -cp ".:unbbayes-4.49.0.jar:lib/*" AsiaExample
```

No Windows, separe as entradas com `;` em vez de `:`.

## Java: abrir, compilar, consultar, salvar

Este exemplo abre a Asia, compila, lê P(T = yes), insere um raio X positivo, lê a nova probabilidade, remove a
evidência e salva a rede. Ele roda na pasta do UnBBayes, onde está `examples/`:

```java
--8<-- "src/test/java/unbbayes/docs/JavaApiPageTest.java:example"
```

O código acima é incluído nesta página, quando o site é gerado, a partir do teste
[`JavaApiPageTest`](../../src/test/java/unbbayes/docs/JavaApiPageTest.java), que o executa com `mvn test` e confere os
números dos comentários. Para rodá-lo sozinho, coloque-o num método `main` que declare `throws Exception`, importe
`java.io.File` e as quatro classes `unbbayes.io.NetIO`, `unbbayes.prs.bn.JunctionTreeAlgorithm`,
`unbbayes.prs.bn.ProbabilisticNetwork` e `unbbayes.prs.bn.ProbabilisticNode`, e aponte `outputFolder` para uma pasta
sua.

### Mais sobre a API

| Para... | Use |
|---|---|
| abrir outros formatos | `new DneIO().load(file)` (`.dne`), `new XMLBIFIO().load(file)` (`.xml`), `new GZIPNetIO()` (`.net.gz`), todos em `unbbayes.io`; veja [Abrir e salvar outros formatos](formatos-de-arquivo.md) |
| listar os nós | `net.getNodes()`; `node.getName()`, `getDescription()`, `getStatesSize()`, `getStateAt(i)`, `getParents()` |
| evidência firme | `node.addFinding(stateIndex)` |
| evidência negativa (um estado é impossível) | `node.addFinding(stateIndex, true)` |
| evidência de verossimilhança | `node.addLikeliHood(new float[] {1f, 0.8f})`, um valor por estado ([`SimpleTextMode`](../../src/main/java/unbbayes/example/SimpleTextMode.java) tem um exemplo) |
| propagar | `algorithm.propagate()` depois de inserir as evidências |
| remover todas as evidências | `algorithm.reset()` |
| probabilidade da evidência | `net.PET()` (num diagrama de influência, a média das opções das decisões em aberto) |
| utilidades esperadas | num diagrama de influência, `decisionNode.getMarginalAt(i)` é a utilidade esperada da opção `i` (veja [Tomar uma decisão com um diagrama de influência](diagramas-de-influencia.md)) |
| avaliar nós de evidência | `unbbayes.evaluation.ExactEvaluation` (veja [Avaliar uma rede](avaliacao.md#em-java)) |
| montar uma rede em código | [`SimpleTextMode`](../../src/main/java/unbbayes/example/SimpleTextMode.java) acrescenta um nó, um arco e uma tabela à Asia |

Não é preciso tela: o exemplo roda num servidor sem monitor (o teste roda assim na integração contínua).

A evidência fica na rede até você chamar `reset()`: para fazer várias perguntas independentes, chame `reset()` entre
elas. Não rode duas inferências ao mesmo tempo, nem em redes diferentes: o núcleo guarda parte do estado em campos
estáticos.

### Consultar uma MEBN (UBF) sem janela

A partir da versão 1.22.0, o plug-in MEBN tem `HeadlessMebn`: ele abre uma MTeoria (arquivo UBF, PR-OWL 1) e o seu
arquivo de situação PowerLoom (`.plm`) uma vez, e cada `query` monta a SSBN com o algoritmo padrão do editor e
devolve, para cada pergunta, os estados com as suas probabilidades. Nenhuma janela se abre, e os achados que você
passa valem só para aquela chamada. Na 1.22.0, uma consulta cuja SSBN não pode ser montada pode fazer falhar as
chamadas seguintes no mesmo programa; o MEBN 1.23.0 corrige isso (#1771).

Este programa pergunta que tipo de objeto é `Obj1` no exemplo *VehicleIdentification*, primeiro só com o arquivo de
situação, depois com um relatório de imagem que diz que o objeto parece ter rodas (`Wheeled`). Ele precisa só do
plug-in MEBN 1.22.0 ou posterior; o exemplo está na pasta dele, `examples/mebn/VehicleIdentification/`. Salve-o como
`HeadlessQuery.java`:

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

Compile e rode na pasta do UnBBayes, com o plug-in em `plugins/`:

```sh
M=plugins/unbbayes.prs.mebn-<versão>
javac -cp "unbbayes.jar:lib/*:$M/*:$M/lib/*" HeadlessQuery.java
java -cp ".:unbbayes.jar:lib/*:$M/*:$M/lib/*" HeadlessQuery \
    $M/examples/mebn/VehicleIdentification/VehicleIdentification.ubf \
    $M/examples/mebn/VehicleIdentification/VehicleIdentification.plm
```

```text title="Saída"
The situation file alone: an SSBN of 6 nodes, float32:
  ObjectType__Obj1     NonVehicle    3.28 %
  ObjectType__Obj1     Tracked      94.91 %
  ObjectType__Obj1     Wheeled       1.81 %
With ImageTypeReport(Rpt1) = Wheeled: an SSBN of 8 nodes, float32:
  ObjectType__Obj1     NonVehicle    1.27 %
  ObjectType__Obj1     Tracked      91.74 %
  ObjectType__Obj1     Wheeled       6.99 %
```

Os números são os de uma consulta no editor, em `float32` (a precisão da árvore de junção; `getPrecision()` diz).
Um nó, entidade ou estado desconhecido, um achado que contradiz o arquivo de situação ou uma SSBN que não pode ser
montada lança uma `HeadlessMebnException` cujo `getCode()` diz qual foi; evidências de probabilidade zero no
modelo dão `IMPOSSIBLE_EVIDENCE`, e uma pergunta com evidências é conferida em
precisão dupla e, se os `float32` diferem mais de 1e-5 ou dão 0 para um estado possível, respondida em precisão dupla, com `getPrecision()` igual a `float64` (ou dão `EVIDENCE_UNDERFLOW`, se a conferência não puder rodar). `result.toJson()` dá a resposta inteira em
JSON, e `new HeadlessMebn.Options()` desliga a poda, limita as células do maior clique (`maxCells`), define um tempo
limite ou acrescenta uma posterior em precisão dupla. Sem `maxCells`, valem os limites do próprio motor: o heap dividido por 2.048 bytes
por célula (no mínimo 1.048.576 células) na tabela de um nó e 100.000.000 na árvore de junção estimada, verificados antes de montar as tabelas
(`CELL_CAP_EXCEEDED` acima deles). `unbbayes.prs.mebn.ssbn.HeadlessMebnCli` faz o mesmo a partir de
um arquivo JSON, na linha de comando.

A partir da versão 1.24.0, o resultado diz quais linhas do arquivo de situação não foram usadas como estão, cada uma com o seu número e o
motivo: `result.getKnowledgeBaseProblems()`, e `knowledgeBaseProblems` no JSON (só se houver alguma). Por exemplo: um valor que não é um
dos estados do nó, uma entidade do tipo errado ou dois valores para as mesmas entidades (nenhum dos dois é usado). Olhe essa lista antes de
confiar numa resposta. Um arquivo que deixa de fazer sentido, por exemplo porque falta um parêntese, dá o erro `BAD_INPUT`, que diz a linha.
Um arquivo com um valor diferente do de um achado que já está no próprio modelo (`model.getMebn()`) também dá `BAD_INPUT`.

Os detalhes estão no
[guia da biblioteca](../developer/library.md#query-a-mebn-ubf-without-a-window) (em inglês). Arquivos PR-OWL 2 ainda
não são lidos ([#358](https://github.com/UnBBayes/unbbayes/issues/358)).

A partir do MEBN 1.24.0, `Result.getWarnings()`, e `warnings` no JSON (só se houver algum aviso), dizem o que pode deixar uma
resposta errada mesmo que ela tenha sido calculada. Um desses avisos aponta uma tabela que usa uma variável que a MFrag dela
não tem (#3472): a tabela compila, mas as evidências que ela deveria ler não contam. O código que gera a rede por conta
própria encontra os mesmos avisos em `SSBN.getWarningList()`.

A partir do MEBN 1.26.0, um nó pode ser um número, e a resposta dele traz mais informações. `Answer.getStates()` e `getMarginals()` são os
passos do número, com as probabilidades deles; `getAverage()` é a média, e `getNineOfTen()` dá os dois extremos entre os quais ficam 9 de cada 10
valores. Em uma rede com um número, `getLabel()` de cada resposta diz `exact` (exata) ou `approximate` (aproximada), e `getLabelReason()` aponta a
primeira fórmula que a tornou aproximada. O JSON tem os mesmos campos: `average`, `nineOfTen`, `label` e `labelReason`. Eles não aparecem em um modelo
sem números. A evidência de um número é o texto dele, como `28.4`. Uma tabela que usa os valores de números demais gera um erro
`CELL_CAP_EXCEEDED` que diz o que ajuda; ali vale o limite do núcleo, `unbbayes.numeric.maxTableCells`.

## A partir do Python e de chats com IA

- **Python:** o pacote `unbbayes` é um cliente leve do servidor web do UnBBayes no seu computador; todo número vem do
  motor. Veja [Use o UnBBayes a partir do Python](tutorial-python.md).
- **Chats e agentes de IA (MCP):** o servidor MCP permite que o Claude, o ChatGPT e outros clientes MCP montem e
  consultem redes com inferência exata. Veja [Usar o UnBBayes a partir de um chat com IA](servidor-mcp.md) e
  [O servidor MCP do UnBBayes](guia-mcp.md).
