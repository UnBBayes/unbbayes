# Arquitetura

Um mapa do código-fonte do núcleo em `main`, para quem quer alterá-lo ou construir sobre ele. O núcleo é o projeto
Maven na raiz do repositório; seu código está em `src/main/java/unbbayes/`. Os plug-ins são projetos separados (veja
[Plug-ins: visão geral](plugins.md)).

*In English: [Architecture](../developer/architecture.md).*

## Os pacotes

| Pacote | Arquivos | O que tem |
|---|---|---|
| [`unbbayes.prs`](../../src/main/java/unbbayes/prs/Network.java) | 83 | **O modelo e a inferência.** `Graph`, `Network`, `Node`, `Edge`; em `prs.bn` a rede bayesiana (`ProbabilisticNetwork`, `ProbabilisticNode`, `PotentialTable`) e a árvore de junção (`JunctionTree`, `Clique`, `JunctionTreeAlgorithm`); em `prs.id` os nós de decisão e de utilidade; em `prs.hybridbn` os nós contínuos. |
| [`unbbayes.io`](../../src/main/java/unbbayes/io/BaseIO.java) | 75 | **Arquivos.** `BaseIO` e uma classe por formato (`NetIO`, `GZIPNetIO`, `DneIO`, `XMLBIFIO`, `LibDAIFactorGraphIO`); `FileExtensionIODelegator`, que escolhe a classe pela extensão do arquivo, e sua subclasse `PluginAwareFileExtensionIODelegator`, que consulta os plug-ins carregados; arquivos de evidência (`EvidenceIO`) e registros. Veja [Abrir e salvar outros formatos](formatos-de-arquivo.md). |
| [`unbbayes.gui`](../../src/main/java/unbbayes/gui/UnBBayesFrame.java) | 90 | **O editor Swing.** A janela principal (`UnBBayesFrame`), a janela de uma rede (`NetworkWindow`) com seu painel de edição (`PNEditionPane`), a área de desenho (`GraphPane`) e o painel compilado (`PNCompilationPane`, `EvidenceTree`); editores de tabela em `gui.table`; janelas de opções; os textos em `gui.resources`. |
| [`unbbayes.draw`](../../src/main/java/unbbayes/draw/UCanvas.java) | 29 | **O desenho da rede**: a área de desenho e uma classe de forma por tipo de nó (`UShapeProbabilisticNode`, `UShapeDecisionNode`, `UShapeUtilityNode`, ...). |
| [`unbbayes.controller`](../../src/main/java/unbbayes/controller/MainController.java) | 25 | **Entre a interface e o modelo.** `MainController` (início, abrir, salvar), `NetworkController` (um por janela de rede, o `INetworkMediator` com que os painéis falam), `SENController` (edição, compilação e evidências de redes de entidade única), configuração, arquivos recentes, impressão. |
| [`unbbayes.util`](../../src/main/java/unbbayes/util/Debug.java) | 82 | **Código compartilhado** e o **framework de plug-ins** em `util.extension`: o plug-in do núcleo (`PluginCore`), os módulos (`UnBBayesModule`), os gerenciadores de plug-ins e a interface de algoritmo de inferência `IInferenceAlgorithm`. |
| [`unbbayes.evaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java) | 14 | A [avaliação](avaliacao.md) dos nós de evidência e seu painel. |
| [`unbbayes.simulation`](../../src/main/java/unbbayes/simulation/likelihoodweighting/ILikelihoodWeightingSampling.java) | 7 | Amostradores de Monte Carlo e de ponderação pela verossimilhança. |
| [`unbbayes.example`](../../src/main/java/unbbayes/example/TextModeRunner.java) | 7 | O modo texto (`TextModeRunner`) e pequenos exemplos da API (`SimpleTextMode`). |

O ponto de entrada é [`unbbayes.Main`](../../src/main/java/unbbayes/Main.java). (Contagem de arquivos: arquivos
`.java` em `main`, dezembro de 2026.)

## Como as peças se encaixam

```text
                    unbbayes.Main
                 /                 \
   opções do modo texto            senão
          |                             |
   example.TextModeRunner        controller.MainController ── gui.UnBBayesFrame (menus, área de trabalho)
          |                             |
          |              abrir um arquivo: io.extension.jpf.PluginAwareFileExtensionIODelegator
          |                     └─ o plug-in BaseIO da extensão (PNIO: NetIO, DneIO, XMLBIFIO...)
          |                             |
          |                      gui.NetworkWindow  (um UnBBayesModule)
          |                     ├─ controller.NetworkController ── controller.SENController
          |                     ├─ gui.PNEditionPane + GraphPane (modo de edição)
          |                     └─ gui.PNCompilationPane + EvidenceTree (modo compilado)
          |                             |
          └──────────────► prs.bn.ProbabilisticNetwork  (nós, arcos, tabelas)
                                        |
                            prs.bn.JunctionTreeAlgorithm  (um IInferenceAlgorithm)
                               run(): compilar;  propagate(): evidências → marginais
```

- **O modelo não conhece a interface.** Uma `ProbabilisticNetwork` guarda os nós e suas tabelas; um
  `IInferenceAlgorithm` (por padrão `JunctionTreeAlgorithm`) a compila e atualiza as marginais de cada nó. O modo
  texto, a [API Java](biblioteca-java.md) e os testes usam essas classes sem janela.
- **A interface passa pelos controladores.** Uma `NetworkWindow` tem um `NetworkController`, que delega edição,
  compilação e evidências ao `SENController`. Os painéis chamam o controlador, não o modelo.
- **Formatos e algoritmos são plug-ins.** Os formatos de arquivo são registrados pelo ponto de extensão `PNIO` e os
  algoritmos por `InferenceAlgorithm` (veja [Plug-ins: visão geral](plugins.md)). A janela **Opções Globais** do
  editor lista os algoritmos carregados.
- **Uma janela de rede é um módulo.** `NetworkWindow` estende `UnBBayesModule`, a classe que os plug-ins estendem
  para acrescentar ferramentas (as janelas de MEBN, OOBN e MSBN também são módulos).

## Swing no núcleo

O modelo ainda não está totalmente livre do Swing. Desde a primeira etapa
([#70](https://github.com/UnBBayes/unbbayes/pull/70)), `INode` não estende mais `javax.swing.tree.TreeNode`, mas
`SingleEntityNetwork` ainda pode montar uma `JTree`, 7 arquivos de `unbbayes.prs` ainda importam `javax.swing`, e
`Node` guarda sua cor e posição em tipos de `java.awt`. O modelo roda sem tela, mas um programa sem interface ainda
carrega algumas classes do Swing. Os testes de proteção ([#67](https://github.com/UnBBayes/unbbayes/pull/67)) impedem
que piore; as etapas que faltam estão em [#54](https://github.com/UnBBayes/unbbayes/issues/54).

## Testes

Os testes estão em `src/test/java`, nos mesmos pacotes do código (`mvn test`; no Linux use `xvfb-run -a mvn test`,
porque alguns testes abrem janelas). Os testes em
[`unbbayes.docs`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java) conferem os números citados nesta
documentação (veja, em inglês, [Contributing to the docs](../project/contributing-docs.md#what-ci-checks)).
