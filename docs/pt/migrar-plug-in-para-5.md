# Leve seu plug-in do UnBBayes 4 para o 5

*In English: [Move your plug-in from UnBBayes 4 to 5](../developer/migrate-plug-in-to-5.md).*

**O UnBBayes 5 não carrega um plug-in feito para o UnBBayes 4, então todo plug-in precisa de uma versão nova.** Para a
maioria, são três mudanças pequenas e uma nova compilação. Esta página é para quem escreve plug-ins; se você só os usa, veja
[Instalar e executar](instalar.md).

!!! note "O UnBBayes 5.0 ainda não saiu"
    Esta página descreve o que já está decidido e pronto. Ela ganha uma linha nova para cada classe ou método que mudar
    antes da publicação do 5.0.

## Em resumo

1. Compile com o **JDK 21**, para o Java 21.
2. No `pom.xml`, dependa do núcleo **5.0.0**.
3. No `plugin.xml`, importe o núcleo com **`plugin-version="5.0.0" match="compatible"`**.
4. Procure o que você usa em [O que mudou no núcleo](#o-que-mudou-no-núcleo).
5. Dê uma **versão nova** ao plug-in, gere o ZIP e experimente no UnBBayes 5.

Sua versão para o UnBBayes 4 fica como está. Quem continua no 4.x continua a usá-la.

## 1. Java 21

O núcleo é compilado para o Java 21. A última versão que roda no Java 8 é a 4.54.

- **Para compilar, você precisa do JDK 21 ou mais novo.** Um compilador mais antigo não lê as classes do núcleo e para com
  *class file has wrong version 65.0*.
- **Compile para o 21 também.** Quem roda o UnBBayes 5 tem o Java 21, porque os pacotes de desktop já o trazem. Um nível
  mais antigo ainda compila enquanto os métodos do núcleo que você chama não usarem um tipo mais novo, como um record.
  Versões futuras podem usar.

No `pom.xml`, esta única linha substitui `maven.compiler.source` e `maven.compiler.target`:

```xml
<maven.compiler.release>21</maven.compiler.release>
```

Se você só testou o plug-in no Java 8, experimente-o antes no 21, ainda com o UnBBayes 4. O próprio Java retirou alguns
pacotes desde então. [What Java 21 and 25 break](../design/java-21-inventory.md) (em inglês) lista o que achamos nos nossos
plug-ins.

## 2. O núcleo no `pom.xml`

```xml
<dependency>
    <groupId>org.unbbayes</groupId>
    <artifactId>unbbayes</artifactId>
    <version>5.0.0</version>
    <scope>provided</scope>
</dependency>
```

Antes da publicação da 5.0.0, compile o núcleo a partir da `main` e use a versão que está no `pom.xml` dele
([como fazer, em inglês](../wiki/building-a-plug-in-with-eclipse.md#installing-the-unbbayes-core-in-your-local-maven-repository)).

Se o seu plug-in usa outro plug-in, como o MEBN, use a versão dele para o UnBBayes 5.

## 3. O núcleo no `plugin.xml`

Esta é a linha que decide se o UnBBayes 5 carrega o seu plug-in:

```xml
<import plugin-id="unbbayes.util.extension.core" plugin-version="5.0.0" match="compatible"/>
```

Ela significa 5.0.0 ou qualquer 5.x posterior. O que o UnBBayes 5 faz com outras linhas:

| Seu `plugin.xml` | UnBBayes 5 |
|---|---|
| importa o núcleo com uma versão 5.x, até a que está rodando, e `match="compatible"` | carrega |
| importa o núcleo com uma versão 4.x, com qualquer `match`, também `greater-or-equal` | recusa |
| importa o núcleo sem versão | recusa: sem versão conta como 4 |
| não importa o núcleo, só outro plug-in | recusa: isso também conta como 4 |
| precisa de um plug-in recusado | recusa, e diz de qual ele precisa |

Por isso, importe o núcleo mesmo que você importe um plug-in que já o importa.

**O que as pessoas veem** se ainda têm a sua versão antiga: o UnBBayes e os outros plug-ins iniciam como sempre, e uma única
mensagem cita todos os recusados.

```text
Estes plug-ins não funcionam com esta versão do UnBBayes:

Instale uma versão mais nova deles, feita para este UnBBayes. Todo o resto funciona como sempre.

- unbbayes.plugin.module.stub 1.0.0: feito para o UnBBayes 4.
```

## 4. Uma versão nova

Aumente a versão do plug-in no `pom.xml` e no `plugin.xml`, e o nome do jar no `plugin.xml`. Sugerimos mudar o primeiro
número, por exemplo de 1.0.0 para 2.0.0, porque a versão nova não roda no UnBBayes 4.

**Um ZIP não serve para os dois.** A importação cita uma única versão principal. Deixe o ZIP antigo na sua página de
download e diga para qual UnBBayes é cada um. Quem tem as duas versões instaladas recebe a certa: o UnBBayes 5 carrega a
nova, e o 4.53.0 ou mais novo carrega a antiga.

## 5. Experimente

```sh
mvn package
```

Se o seu `pom.xml` não gera o ZIP sozinho, use `mvn package assembly:single`. Descompacte-o em `.unbbayes/5/plugins` na sua
pasta pessoal e inicie o UnBBayes 5 por um terminal.

- **Funciona** se o seu item de menu, formato de arquivo ou algoritmo aparece, e o terminal não cita o seu plug-in.
- **A mensagem acima o cita?** Veja de novo a importação, no `plugin.xml` *dentro da pasta descompactada*.
- **Um teste seu pode conferir a importação antiga.** Nosso exemplo hello-world tem um assim.

## Como seus usuários o instalam

O UnBBayes 5 tem uma janela para instalar e atualizar plug-ins, **Plugins > Gerenciar plug-ins…**. Ela oferece apenas
os plug-ins publicados por este projeto. Seus usuários continuam adicionando o seu [à mão](instalar.md#à-mão); a janela
então o mostra em *Adicionados à mão*, onde podem removê-lo. Uma cópia instalada feita para o UnBBayes 4 aparece em
*Precisam de atenção*, então diga a eles onde baixar o seu ZIP novo.

## O novo carregador de plug-ins

O UnBBayes 5 carrega os plug-ins com um carregador próprio em vez do JPF. Seu plug-in não precisa de uma versão
nova por causa dele, e o `plugin.xml` e as interfaces de `org.java.plugin` continuam. Confira:

- seu `plugin.xml` não tem fragmento nem importação opcional, exportada ou *reverse-lookup*, e exporta só `*`;
- seu código não chama nenhum
  [dos métodos que agora lançam exceção](plugins.md#o-que-muda-do-jpf-no-código-java), como `Parameter.valueAsBoolean()`;
- seu código não conta com as classes do JPF em `org.java.plugin.standard`.

Se o seu plug-in se comportar de outro modo, [inicie o UnBBayes com o JPF](plugins.md#voltar-ao-jpf-para-comparar)
(`-Dunbbayes.plugin.loader=jpf`, só na 5.0.x) e compare.

## O que mudou no núcleo

**A 5.0 retira os caminhos pelos quais o modelo e os algoritmos chegavam à janela, e alguns nomes antigos que tinham
substituto,** todos listados [abaixo](#retirados-na-50). Fora isso, até agora nenhuma classe e nenhum método público da 4.54.0 sumiu ou mudou de assinatura. Comparamos todos os públicos e
protegidos com o núcleo da `main` em 29 de dezembro de 2026. Estes funcionam de outro modo, e um plug-in que os usa talvez
precise mudar:

| O quê | Até a 4.54 | Na 5.0 | O que fazer |
|---|---|---|---|
| `Node.equals` e `hashCode` | dois nós com o mesmo nome eram iguais, e renomear mudava o código de hash | um nó é igual só a si mesmo, e o código de hash dele não muda ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | Onde você quer dizer o nó com este nome em outra rede ou numa cópia, use `unbbayes.prs.SameName`. Procure `contains`, `indexOf`, `remove`, buscas em mapas e arcos entre nós de duas redes |
| `JunctionTreeAlgorithm.run()` | aceitava tabelas com colunas que não somam 1 | lança `TablesRefusedException`, que diz qual é a coluna. Um arredondamento pequeno ainda é aceito ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)) | Se o seu plug-in cria tabelas, chame antes `new NormalizeTableFunction().applyFunction(table)` para cada tabela de probabilidades. Não para uma tabela de utilidades: ele mudaria as utilidades |
| `ProbabilisticNetwork.compile()`, tabelas | já as recusava, também as arredondadas, como 0,333 e 0,666 | aceita um arredondamento pequeno. Para as outras, ainda lança uma `Exception`, agora com a `TablesRefusedException` como causa ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)) | Para saber qual é a coluna, veja `getCause()`: um `catch (TablesRefusedException e)` em volta de `compile()` não captura nada |
| `ProbabilisticNetwork.compile()`, diagramas de influência | podia dar utilidades esperadas erradas com várias decisões | dá as de `JunctionTreeAlgorithm.run()` ([#4148](https://github.com/UnBBayes/unbbayes/issues/4148)). A 4.54.1 também | Se você guardou resultados dele, calcule-os de novo |
| `NetIO`, para um arquivo `.net` com contagens | carregava as contagens como a tabela | carrega probabilidades. As contagens são uma propriedade da rede, com o nome `CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX` mais o nome do nó ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)) | Se você precisa das contagens, leia essa propriedade |
| `NetworkController.setNodeName(Node, String)` | mudava só o nome | muda também uma descrição que era o nome antigo ([#2985](https://github.com/UnBBayes/unbbayes/issues/2985)) | Nada, a não ser que você contasse com a descrição antiga |
| `SENController.setInferenceAlgorithm` | mantinha os números do algoritmo anterior numa rede compilada | compila de novo e informa as evidências de novo ([#4295](https://github.com/UnBBayes/unbbayes/issues/4295)) | Retire a sua segunda compilação, se tinha uma |
| `EvidenceTree.setLikelihoodEvidenceDialogBuilder` | escolhia a janela para evidências incertas e, com isso, se as pessoas digitam verossimilhanças ou novas probabilidades | quem escolhe é o `takesNewProbabilities()` do algoritmo. O método só troca a janela do tipo que você passa ([#4289](https://github.com/UnBBayes/unbbayes/issues/4289)) | Se você define um `SoftEvidenceDialogBuilder`, sobrescreva `takesNewProbabilities()` e `getNewProbabilities(INode)` no seu algoritmo. Senão, as pessoas têm de digitar verossimilhanças, sem nenhuma mensagem |
| `PotentialTable.opTab(table, operator)` | com uma variável que falta na sua tabela, usava só os números do primeiro estado dela, sem nenhuma mensagem | lança `IllegalArgumentException` ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | Se falta de propósito uma variável na sua tabela, como nas utilidades de um clique, chame `opTab(table, operator, leftOut)` |
| `ProbabilisticTable.removeVariable(INode)` | não conferia se a variável está na tabela | lança `IllegalArgumentException` se não está ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | Se isso pode acontecer no seu plug-in, pergunte antes: `if (table.getVariableIndex((Node) variable) >= 0) table.removeVariable(variable);` |
| `removeNode`, de um nó com filhos em uma rede compilada | o `propagate()` seguinte dava probabilidades inexatas, sem mensagem | o `propagate()` lança `IllegalStateException`, e o `getJointProbability` uma `RuntimeException` ([#4482](https://github.com/UnBBayes/unbbayes/issues/4482)) | Compile de novo com `run()`. O `setAsPermanentEvidence` não pede uma nova compilação, como antes |
| `Network.removeNode`, com o nó de outra rede, como uma cópia | deixava os arcos do nó desta rede | retira os arcos também ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | Nada, a não ser que você retirasse os arcos depois |
| `BestPlan`, o melhor plano de um diagrama de influência | com achados que não podem ser todos verdadeiros, dava zeros, e todas as opções eram as melhores | recusa esses achados com uma exceção ([#3188](https://github.com/UnBBayes/unbbayes/issues/3188)) | Capture a exceção e avise o usuário |
| `FastLWApproximateEvaluation.evaluate(…)`, *Avaliar rede probabilística* | com achados que não podem ser todos verdadeiros, devolvia um resultado feito de zeros | lança `EvaluationException` ([#3188](https://github.com/UnBBayes/unbbayes/issues/3188)) | Capture a exceção e mostre a mensagem dela |
| `IncrementalJunctionTreeAlgorithm`, o construtor da árvore de junção | era posto também na rede | fica com o algoritmo ([#4434](https://github.com/UnBBayes/unbbayes/issues/4434)) | Se você compila uma rede dessas sem o algoritmo, ponha-o antes: `net.setJunctionTreeBuilder(algorithm.getJunctionTreeBuilder())` |

**Se o seu plug-in é um algoritmo de inferência,** `IInferenceAlgorithm` tem métodos novos. Cada um tem um valor padrão, e por
isso a sua classe ainda compila. Confira se o padrão vale para o seu:

| Método novo | Padrão | Sobrescreva se |
|---|---|---|
| `takesNewProbabilities()` | `false`: os números da evidência incerta são verossimilhanças | seu algoritmo os toma como novas probabilidades, ou passa a evidência a um que faz isso |
| `evidenceRemoved(INode)` | não faz nada | seu algoritmo guarda algo sobre a evidência fora do nó, ou passa a evidência a outro algoritmo: repasse a chamada ([#4294](https://github.com/UnBBayes/unbbayes/issues/4294)) |
| `returnToEditing()` | não faz nada | seu algoritmo muda a rede quando compila (cria estados ou nós, inverte arcos): desfaça isso aqui, também depois de uma compilação que falhou no meio. Ou passa o trabalho a outro algoritmo: repasse a chamada ([#54](https://github.com/UnBBayes/unbbayes/issues/54)) |
| `getNewProbabilities(INode)` | `null` | você sobrescreve `takesNewProbabilities()` |
| `propagationChangesNetwork()` | `false` | propagar apaga nós ou muda a rede de vez |
| `getNodesToBeRemoved()` | `null`: não sabe dizer | você sobrescreve `propagationChangesNetwork()`: devolva os nós que o próximo `propagate()` vai apagar, ou uma lista vazia se nenhum sai. A consulta deve ser rápida e não mudar nada. Ou seu algoritmo passa a evidência a outro: repasse a resposta dele ([#2989](https://github.com/UnBBayes/unbbayes/issues/2989)) |
| `getStatusNotice()` | `null` | as pessoas devem saber algo sobre o último cálculo, por exemplo que ele parou antes do fim |

**Se o seu plug-in usa o MEBN** e cria os próprios `SSBNNode` a partir de `SimpleSSBNNode`, chame
`node.setCombinations(Combinations.of(simpleNode))` depois de adicionar os pais. Sem isso, uma tabela que pergunta sobre duas
coisas ao mesmo tempo combina cada entidade com todas as outras ([#4192](https://github.com/UnBBayes/unbbayes/issues/4192)).

### Retirados na 5.0

O modelo e os algoritmos não conhecem mais nenhuma janela ([#54](https://github.com/UnBBayes/unbbayes/issues/54)):

| Retirado | No lugar |
|---|---|
| `IInferenceAlgorithm.setMediator`, `getMediator` | o painel de opções tem a janela: `InferenceAlgorithmOptionPanel.getMediator()`. Para saber que o usuário voltou à edição, sobrescreva `returnToEditing()` |
| `JunctionTreeAlgorithm.getOptionPanel`, `setOptionPanel` | o painel guarda o seu algoritmo, e não o contrário |
| `JunctionTreeAlgorithm.getResource`, `setResource` | um arquivo de textos seu |
| `SingleEntityNetwork.getHierarchicTree`, `setHierarchicTree`, e o campo `hierarchicTree` | `getNodeHierarchy()` e `setNodeHierarchy`; numa janela, `HierarchicTree.createView(hierarchy)` |
| `NetIO.loadHierarchicTree`, `saveHierarchicTree`, `processTreeNode` (protected) | `loadNodeHierarchy` e `saveNodeHierarchy` |
| `JunctionTreeAlgorithmGUIListener.getInstance`, `install(algorithm)` | `install(algorithm, this::getMediator)`; um painel de opções já faz isso em `setMediator` |
| `AbstractEdgeStrengthAlgorithm.getMediator`, `setMediator` | `setNetworkRestoredAction`, chamado pelo seu painel de opções: desenhe a rede de novo ali |

**Um `setMediator` seu num algoritmo não é mais chamado,** e sem `@Override` ele ainda compila, por isso nada avisa você.
Leve o que ele fazia para o painel de opções:

```java
// in your option panel (it extends InferenceAlgorithmOptionPanel)
@Override
public void setMediator(INetworkMediator mediator) {
    super.setMediator(mediator);
    // your algorithm no longer asks for the window: give it what it did with it
    algorithm.setStatusListener(text -> mediator.getScreen().setStatus(text));
}
```

(`setStatusListener` representa um método do seu próprio algoritmo.)

Nomes antigos que tinham substituto também saem. Nenhum plug-in daqui os usava; a última versão com eles é a 4.54.1:

| Retirado | No lugar |
|---|---|
| `NodeList` | `java.util.List<Node>` |
| `unbbayes.gui.undo.NodeEdit`, `NodeGroupEdit` | as classes de mesmo nome em `unbbayes.prs.undo` |
| `UShapeState.getStandardDeviation`, `setStandardDeviation` (deixaram de ser públicos) | `getStateStatistics()` e `setStateStatistics(..)` |
| `UShape.finalize()`, `UShapeLine.finalize()`, que o canvas chamava quando uma forma saía dele | sobrescreva `detach()`: um `finalize()` seu ainda compila, mas nada o chama |
| `EvidenceTree.getTextOutputMode`, `setTextOutputMode`, o campo `strTextOutputMode` e os dois `TEXTOUTPUTMODEMODE_*` | `GraphPane.setLabelUpdaterChain(..)` |
| `GraphPane.useNameAllShape`, `useDescAllShape` | `setLabelUpdaterChain(..)` e `update()` |
| `GraphPane.updateAllNodesName` | `setLabelUpdaterChain(..)` |
| o campo `GraphPane.net` (deixou de ser público) | `getGraph()` |
| `GlobalOptionsDialog.getPluginManager`, `getPluginDirectory`, `setPluginDirectory`, `getPluginCoreID`, `setPluginCoreID`, `getAlgorithmExtensionPoint`, `setAlgorithmExtensionPoint` | `getAlgorithmOptionPanelPluginManager()` |
| `GlobalOptionsDialog.getDefaultAlgorithms` | nada: os algoritmos padrão são carregados como plug-ins |
| `HierarchicDefinitionPane.release` | nada a chamar |
| `UnBBayesFrame.showPluginDependencyError` | `PluginProblemsNotice` diz o nome dos plug-ins |
| `JunctionTree.distributeEvidences(Clique)` | `distributeEvidences(Clique, boolean)` com `true` |
| `JunctionTreeAlgorithm.isDecisionLinksLeftOut` | nada: nenhum arco é deixado de fora |
| `DebuggingObjectOutputStream` | sem substituto: não carregava no Java 17 ou mais novo |
| `unbbayes.util.XalanIndentNumberBugFixer` | nada: o transformador de XML do próprio Java aceita `indent-number` ([#5009](https://github.com/UnBBayes/unbbayes/issues/5009)) |
| `DirichletSampler(double[], boolean)`, `getDirichlet`, `setDirichlet`, que usavam o `Dirichlet` do Mallet | `new DirichletSampler(alphas)`; `sample(random)` sorteia com um gerador seu ([#5008](https://github.com/UnBBayes/unbbayes/issues/5008)) |

**O core não traz mais o Mallet,** nem os jars que vinham com ele (BeanShell, JGraphT, JWNL, Trove, MTJ, JDOM,
netlib-java, ARPACK e JUnit 4.10). Se o seu plug-in usa um deles, declare-o no seu próprio `pom.xml`
([#5008](https://github.com/UnBBayes/unbbayes/issues/5008)).

**O core não traz mais o Xalan.** Se o seu plug-in usa `org.apache.xalan` ou `org.apache.xpath`, declare o Xalan no seu
próprio `pom.xml` e empacote-o com o plug-in.

**Se a sua classe estende `LikelihoodWeightingSampling`** e tem o seu próprio `simulate(int)`: chame `sampleWithEvidence` para
um nó com evidência incerta ou com o achado *não é este estado*, e `weighDependentEvidence` no fim de cada tentativa
([#4260](https://github.com/UnBBayes/unbbayes/issues/4260)). Depois de uma parada antecipada, `getSampledStatesMatrix()` tem
menos linhas do que você pediu ([#4259](https://github.com/UnBBayes/unbbayes/issues/4259)). A versão 4.54.1 também tem essas
duas mudanças.

**Vem de uma versão anterior à 4.54?** As mudanças menores de cada versão 4.x estão em *API CHANGES*, no
[`RELEASE.txt`](../../RELEASE.txt) (em inglês), e as da 4.50.0 para plug-ins estão em
[Seu primeiro plug-in](primeiro-plugin.md#mudança-de-api-no-4500).

## Falta alguma coisa?

Se o seu plug-in precisa de uma mudança que não está nesta página,
[abra uma issue](https://github.com/UnBBayes/unbbayes/issues/new), por favor. Outras pessoas vão precisar dela também.
