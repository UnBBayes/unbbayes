# Plug-ins: visão geral

Quase tudo no UnBBayes além das redes bayesianas e dos diagramas de influência vem em plug-ins: MEBN/PR-OWL, redes
orientadas a objetos e multisseccionadas, aprendizagem, amostragem e até os formatos de arquivo do próprio núcleo.
Esta página explica como os plug-ins funcionam, onde está o código deles e como gerá-los. Os guias passo a passo, em
inglês, são [My first plug-in](../wiki/my-first-plug-in.md) e
[Building a plug-in with Maven](../wiki/building-a-plug-in-with-eclipse.md).

*In English: [Plug-ins: overview](../developer/plugins.md).*

## Como os plug-ins funcionam

Os plug-ins do UnBBayes usam as interfaces e o `plugin.xml` do
[Java Plugin Framework](https://jpf.sourceforge.net/) (JPF), versão 1.5. O UnBBayes 5 os carrega com
[um carregador próprio](#o-carregador-de-plug-ins-do-unbbayes-5); o UnBBayes 4 usava o próprio JPF. Um plug-in é uma
pasta com:

- um **descritor**, `plugin.xml`: o id e a versão do plug-in, os plug-ins de que ele precisa, seus jars e recursos
  (`<runtime>`) e as extensões que ele fornece;
- seu **jar** (ou classes) e recursos, como ícones.

O núcleo também é um plug-in: [`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml) (id
`unbbayes.util.extension.core`) declara os **pontos de extensão**, os lugares onde outros plug-ins podem acrescentar
algo. Um plug-in depende do núcleo e declara uma `<extension>` de um deles, com a classe que a implementa. Por
exemplo, o formato `.net` é o plug-in [`plugins/unbbayes.io.NetIO/plugin.xml`](../../plugins/unbbayes.io.NetIO/plugin.xml):

```xml
<plugin id="unbbayes.io.NetIO" version="1.0.1">
    <requires>
        <import plugin-id="unbbayes.util.extension.core"/>
    </requires>
    <extension plugin-id="unbbayes.util.extension.core" point-id="PNIO" id="NetIO">
        <parameter id="class" value="unbbayes.io.NetIO" />
        <parameter id="name" value="NET" />
    </extension>
</plugin>
```

### Os pontos de extensão do núcleo

| Ponto de extensão | Acrescenta | Implementa | Usado por, por exemplo |
|---|---|---|---|
| `Module` | uma ferramenta inteira em sua própria janela, com item de menu e botão na barra (categoria `bn`: **Novo...**; `tool`: **Ferramentas**; `sampling`: **Amostragem**; nenhuma: **Plugins**) | `unbbayes.util.extension.UnBBayesModule` | `unbbayes.prs.mebn`, `unbbayes.prs.oobn`, `unbbayes.prs.msbn`, `unbbayes.learning`, o exemplo hello-world |
| `PNIO` | um formato de arquivo para redes bayesianas e diagramas de influência | `unbbayes.io.BaseIO` | os formatos `.net`, `.net.gz`, `.dne`, XMLBIF e libDAI do núcleo |
| `InferenceAlgorithm` | um algoritmo de inferência, com seu painel de opções em **Opções Globais** | `unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel` | `unbbayes.prs.bn.incrementalJT`, `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm`, `unbbayes.simulation.likelihoodweighting.inference`, `unbbayes.simulation.sampling.GibbsSampling` |
| `PluginNode` | um novo tipo de nó, com sua forma e seu editor de tabela | `unbbayes.prs.extension.IPluginNode` | `ProbabilisticNodePluginStub` |
| `ProbabilityFunctionPanel` | outro editor para a tabela de um tipo de nó existente | `unbbayes.gui.table.extension.IProbabilityFunctionPanelBuilder` | `unbbayes.prs.bn.inference.extension.NoisyMax` (tabelas noisy-MAX) |
| `ResourceBundle` | traduções | `java.util.ListResourceBundle` | `unbbayes.oobn.resources.ja` (japonês) |

O descritor do núcleo documenta cada um e seus parâmetros. Um plug-in pode declarar pontos de extensão próprios: o
plug-in MEBN tem `MEBNIO`, `KnowledgeBase`, `SSBN`, `MEBNEditorPanel` e `MEBNPluginNode`, que outros plug-ins
estendem.

### Como o UnBBayes os encontra

Ao iniciar, o UnBBayes lê todas as pastas dentro de **`plugins/` no diretório de trabalho** e carrega os plug-ins que
encontrar ali (`UnBBayesPluginContextHolder`). Por isso:

- inicie o UnBBayes a partir da própria pasta (os lançadores fazem isso), senão os plug-ins, e com eles os formatos de
  arquivo, não são encontrados ([#34](https://github.com/UnBBayes/unbbayes/issues/34));
- para instalar um plug-in, **descompacte** o zip de distribuição dentro de `plugins/`, de modo que exista
  `plugins/<plug-in>/plugin.xml`. Copiar o próprio zip para `plugins/` não basta: num teste com o exemplo
  hello-world, o zip foi ignorado e a pasta descompactada funcionou;
- o UnBBayes lê também uma segunda pasta, a do usuário, **`~/.unbbayes/plugins`** (na sua pasta pessoal; criada na
  primeira vez que o UnBBayes inicia). Coloque ali seus próprios plug-ins, descompactados do mesmo modo. É a pasta a
  usar com o aplicativo de desktop sem instalação, cuja pasta `plugins` é somente leitura. Para usar outra pasta,
  inicie o UnBBayes com `-Dunbbayes.user.plugins=<pasta>`;
- o **UnBBayes 5** tem ainda uma pasta só dele, `~/.unbbayes/5/plugins`. O gerenciador de plug-ins,
  **Plugins > Gerenciar plug-ins…**, grava só nela; veja [Adicione um plug-in](instalar.md#4-adicione-um-plug-in);
- se houver várias cópias de um plug-in, **a mais nova é carregada**, esteja em que pasta estiver. Se a versão
  for a mesma, vale a de `plugins/`. Se a mais nova não puder ser usada, por exemplo porque precisa de um UnBBayes mais
  novo, é carregada a mais nova que puder, e um aviso na abertura diz isso. A saída de erro cita cada cópia que ficou de
  fora (desde a versão 4.53.0; antes, uma cópia na sua pasta era recusada, mesmo se fosse mais nova).
  Uma cópia do núcleo do UnBBayes (`unbbayes.util.extension.core`) na sua pasta nunca é carregada;
- **Plugins > Recarregar Plugins** carrega plug-ins acrescentados com o UnBBayes aberto.

Quando um plug-in é carregado, seus itens de menu e botões aparecem: com o exemplo hello-world descompactado em
`plugins/`, a janela principal ganha um menu **Ferramentas** com um item **stub**.

## Onde está o código dos plug-ins

Os plug-ins foram desenvolvidos no mesmo repositório SVN do SourceForge que o núcleo, ao lado dele em `trunk`. Eles
estão neste repositório, com seu histórico, em **`modules/<nome>/`**, uma pasta por projeto SVN
([PR #144](https://github.com/UnBBayes/unbbayes/pull/144)). Cada módulo é um projeto Maven com seu `pom.xml` e uma
pasta `plugins/` com seu descritor; seu `dist.xml` descreve seu zip. A pasta
[`plugins/`](../../plugins/unbbayes.core/plugin.xml) da raiz guarda só os descritores dos plug-ins do próprio núcleo.

Os módulos principais: `unbbayes.prs.mebn` (MEBN e PR-OWL), `unbbayes.gui.mebn.ontology.protege` (PR-OWL 2),
`unbbayes.prs.oobn`, `unbbayes.prs.msbn`, `unbbayes.prs.prm`, `unbbayes.learning`,
`unbbayes.learning.incrementalLearning`, os amostradores `unbbayes.simulation.*` e dois exemplos pequenos,
`unbbayes.plugins.examples.helloworld` e `unbbayes.sample.helloworld`.

## Gerar os plug-ins

[`modules/pom.xml`](../../modules/pom.xml) é um **agregador** ([PR #161](https://github.com/UnBBayes/unbbayes/pull/161))
que gera os módulos que compilam com o núcleo atual, na ordem das dependências. Instale o núcleo primeiro:

```sh
mvn -B -DskipTests install                       # o núcleo, na raiz do repositório
mvn -B -DskipTests install -f modules/pom.xml    # os módulos
```

Para gerar um módulo e seu zip:

```sh
cd modules/unbbayes.plugins.examples.helloworld
mvn -DskipTests package assembly:single          # target/<plug-in>-<versão>-dist.zip
```

Depois descompacte `target/*-dist.zip` na pasta `plugins/` de uma instalação do UnBBayes, ou use os zips de plug-ins
anexados a cada [versão](https://github.com/UnBBayes/unbbayes/releases). O
[`modules/README.md`](../../modules/README.md) lista os módulos, quais o agregador gera e seus testes.

## Escrever o seu

1. Comece por `modules/unbbayes.plugins.examples.helloworld`: um `Module` que abre uma janela.
2. Siga [My first plug-in](../wiki/my-first-plug-in.md) para a estrutura do projeto, o `plugin.xml` e a classe do
   módulo. [Seu primeiro plug-in, nomes traduzidos e ícones](primeiro-plugin.md) resume o que mudou para quem
   escreve plug-ins na 4.50.0: nomes traduzidos e ícones.
3. Siga [Building a plug-in with Maven](../wiki/building-a-plug-in-with-eclipse.md) para gerá-lo, rodá-lo a partir da
   pasta do código (`UnBBayesMainDelegator`) e depurá-lo.
4. Escolha o ponto de extensão na tabela acima e leia o comentário dele no `plugin.xml` do núcleo.

Se você já tem um plug-in, veja [Leve seu plug-in do UnBBayes 4 para o 5](migrar-plug-in-para-5.md): o UnBBayes 5 não carrega
plug-ins feitos para o 4.

Os problemas conhecidos do JPF, usado pelo UnBBayes 4, estão em [Compatibility issue of OpenJDK and JPF](../wiki/compatibility-issue-of-openjdk-and-jpf.md).

## O carregador de plug-ins do UnBBayes 5

O UnBBayes 5 carrega os plug-ins com um carregador próprio, no núcleo
([`unbbayes.util.extension.loader`](../../src/main/java/unbbayes/util/extension/loader/package-info.java)). Ele
implementa as interfaces do JPF (`org.java.plugin`), então um plug-in chama o que já chamava, e procura classes e
recursos na mesma ordem que o JPF. Um plug-in não precisa de uma versão nova por causa do carregador.

### O que ele recusa no `plugin.xml`

Um `plugin.xml` que usa uma destas formas, que o JPF aceita, **não é carregado**, e os plug-ins que importam o seu
também não podem ser usados. Na abertura, o UnBBayes diz o nome do plug-in e o motivo (em inglês).

| Recusado | Escreva no lugar |
|---|---|
| um fragmento (`<plugin-fragment>`) | um plug-in só, com tudo dentro |
| `<import ... optional="true">` | uma importação obrigatória, ou um segundo plug-in para a parte que precisa do outro |
| `<import ... exported="true">` | cada plug-in importa ele mesmo o que usa |
| `<import ... reverse-lookup="true">` | o outro plug-in importa o seu, ou o seu declara um ponto de extensão |
| `<export prefix="...">` com qualquer coisa que não `*` | `<export prefix="*"/>`, e uma biblioteca sem `<export>` para o que é privado |

### O que muda do JPF no código Java

- **Alguns métodos das interfaces do JPF, que nada no UnBBayes chama, lançam `UnsupportedOperationException`:**
  - `PluginManager`: `shutdown`, `deactivatePlugin`, `disablePlugin`, `enablePlugin`, `isPluginEnabled`,
    `registerListener`, `unregisterListener`;
  - `PluginRegistry`: `unregister`, `extractVersion`, `configure`, `registerListener`, `unregisterListener`;
  - `ExtensionPoint`: `getAvailableExtension`, `isExtensionAvailable`, `getConnectedExtension`,
    `isExtensionConnected`, `getDescendants`;
  - `Extension.Parameter`: `getSuperParameter` e todo `valueAs...` menos `valueAsString`. Para os outros, leia
    `rawValue()` e converta você mesmo;
  - `ParameterDefinition`: `getSubDefinition`, `getSuperDefinition`;
  - para a documentação de um `plugin.xml`: `getDocsPath`, e `getDocumentation` em tudo menos no
    `PluginDescriptor` (`PluginDescriptor.getDocumentation()` funciona).
- **Não conte com as classes do próprio JPF** em `org.java.plugin.standard`: o gerenciador, o registro e os
  carregadores de classes são do UnBBayes, então uma conversão (*cast*) para os do JPF falha.
- **Uma biblioteca nativa dentro de um jar** não é extraída. Ponha o arquivo numa biblioteca `type="resources"` do
  plug-in.

### Voltar ao JPF, para comparar

Se um plug-in que funciona com o JPF não funciona com o carregador do UnBBayes, inicie o UnBBayes com o JPF uma vez e
compare, e [relate o problema](https://github.com/UnBBayes/unbbayes/issues/new). A opção do Java é
`-Dunbbayes.plugin.loader=jpf`. Ela existe só na 5.0.x. Com ela, o UnBBayes escreve `Plug-ins are loaded by JPF` no log.

- **O download em zip:** `JAVA_OPTS=-Dunbbayes.plugin.loader=jpf ./unbbayes.sh`; no Windows,
  `set JAVA_OPTS=-Dunbbayes.plugin.loader=jpf` e depois `unbbayes.bat`.
- **O aplicativo instalado:** acrescente a linha `java-options=-Dunbbayes.plugin.loader=jpf` abaixo de `[JavaOptions]`
  em `UnBBayes.app/Contents/app/UnBBayes.cfg` (macOS) ou `UnBBayes/lib/app/UnBBayes.cfg` (Linux), e retire-a depois.
  Isto é para suporte e desenvolvedores: **no macOS, editar o arquivo quebra a assinatura do aplicativo.** Foi testado
  em versões locais para macOS e Linux arm64, nas quais o aplicativo do macOS editado ainda iniciou pelo terminal; uma
  cópia baixada e posta em quarentena pelo macOS não foi testada. O aplicativo instalado no Windows não é coberto aqui:
  não foi testado, portanto compare lá com o download em zip.

## Onde isto está no código

| Parte | Classe |
|---|---|
| Pontos de extensão | [`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml), [`PluginCore`](../../src/main/java/unbbayes/util/extension/PluginCore.java) |
| Carregar os plug-ins | [`UnBBayesPluginContextHolder`](../../src/main/java/unbbayes/util/extension/manager/UnBBayesPluginContextHolder.java) |
| Módulos | [`UnBBayesModule`](../../src/main/java/unbbayes/util/extension/UnBBayesModule.java), [`UnBBayesModuleBuilder`](../../src/main/java/unbbayes/util/extension/UnBBayesModuleBuilder.java) |
| Tipos de nó, editores de tabela, algoritmos | [`CorePluginNodeManager`](../../src/main/java/unbbayes/util/extension/manager/CorePluginNodeManager.java), [`CoreCPFPluginManager`](../../src/main/java/unbbayes/util/extension/manager/CoreCPFPluginManager.java), [`CoreInferenceAlgorithmOptionPanelPluginManager`](../../src/main/java/unbbayes/util/extension/manager/CoreInferenceAlgorithmOptionPanelPluginManager.java) |
