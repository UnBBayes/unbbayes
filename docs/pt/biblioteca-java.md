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
| probabilidade da evidência | `net.PET()` (sem sentido em diagramas de influência, [#193](https://github.com/UnBBayes/unbbayes/issues/193)) |
| utilidades esperadas | num diagrama de influência, `decisionNode.getMarginalAt(i)` é a utilidade esperada da opção `i` (veja [Tomar uma decisão com um diagrama de influência](diagramas-de-influencia.md)) |
| avaliar nós de evidência | `unbbayes.evaluation.ExactEvaluation` (veja [Avaliar uma rede](avaliacao.md#em-java)) |
| montar uma rede em código | [`SimpleTextMode`](../../src/main/java/unbbayes/example/SimpleTextMode.java) acrescenta um nó, um arco e uma tabela à Asia |

Não é preciso tela: o exemplo roda num servidor sem monitor (o teste roda assim na integração contínua).

A evidência fica na rede até você chamar `reset()`: para fazer várias perguntas independentes, chame `reset()` entre
elas. Não rode duas inferências ao mesmo tempo, nem em redes diferentes: o núcleo guarda parte do estado em campos
estáticos.

## A partir do Python e de chats com IA

- **Python:** o pacote `unbbayes` é um cliente leve do servidor web do UnBBayes no seu computador; todo número vem do
  motor. Veja [Use o UnBBayes a partir do Python](tutorial-python.md).
- **Chats e agentes de IA (MCP):** o servidor MCP permite que o Claude, o ChatGPT e outros clientes MCP montem e
  consultem redes com inferência exata. Veja [Usar o UnBBayes a partir de um chat com IA](servidor-mcp.md) e
  [O servidor MCP do UnBBayes](guia-mcp.md).
