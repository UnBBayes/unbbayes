# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da [{{published}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{published}}),
publicada em 6 de dezembro de 2026 como a primeira versão no GitHub desde a 4.22.18 (março de 2020). Baixe a {{core}} na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). Os anúncios estão no site principal, em inglês:
[UnBBayes {{core}}: security and reliability fixes](https://unbbayes.org/news/2026-12-core-stable/); o da {{published}}, com imagens de antes e depois, é
[UnBBayes {{published}}: a new editor](https://unbbayes.org/news/2026-12-new-editor/). Esta página lista o que é novo desde a {{published}}; as versões anteriores têm página própria, na lista de
[Novidades](index.md), e a da {{published}} é [esta]({{published}}.md).

![asia.net no editor da {{core}}](../../assets/whats-new/{{core}}/after-pt/light/02-edit.png#only-light)
![asia.net no editor da {{core}}](../../assets/whats-new/{{core}}/after-pt/dark/02-edit.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

A {{published}} foi publicada em 6 de dezembro de 2026. A {{core}} acrescenta {{since_bugs}} correções de erros (números {{since_bug_first}} a {{since_bug_last}} no
[`RELEASE.txt`](../../../RELEASE.txt)), duas pequenas funcionalidades visíveis e uma nova versão de três plug-ins.

### Segurança

- **Arquivos XMLBIF não podem mais ler os seus arquivos.** Os leitores de XMLBIF (`.xml`) resolviam *entidades
  externas de XML* (XXE): um arquivo preparado de propósito podia fazer o UnBBayes ler um arquivo local ou
  acessar uma URL (#752). Agora eles recusam qualquer declaração `DOCTYPE`. A {{published}} e as anteriores
  são afetadas, no aplicativo, no servidor MCP e na importação pela web. O
  [aviso de segurança](../seguranca-xmlbif.md) diz o que fazer; até atualizar, abra arquivos XMLBIF só de
  quem você conhece.

### Arquivos

- **Salvar é atômico** (#1035): um arquivo `.net`, `.dne` ou `.xml` é escrito num arquivo temporário ao lado do
  destino e depois renomeado por cima dele; se algo falhar no meio, o arquivo antigo continua intacto, em vez de
  um arquivo pela metade.
- Corrigidos casos em que salvar e abrir de novo perdia dados: nome de nó `.net` com espaço, vírgula, aspas,
  barra invertida ou parêntese aberto (#775, #879) e `#` em texto de explicação; tabulação ou quebra de linha
  em nome de nó ou de estado do XMLBIF (#777). Um arquivo `.net` truncado agora informa que não está conforme,
  em vez de gerar um `NullPointerException` (#776), e redes cujas tabelas guardam um ruído minúsculo de ponto
  flutuante, como `Pathfinder.net`, compilam em vez de serem recusadas por "não ser uma distribuição" (#714).

### Inferência

- Árvore de junção: absorver uma mensagem estava errado quando as tabelas listavam as variáveis em ordens
  diferentes (#815); propagações na mesma sessão compartilhavam tabelas temporárias e podiam se corromper
  (#816); depois de uma tabela enorme, toda propagação seguinte ficava até 228 vezes mais lenta (#838); as
  marginais perdiam precisão em cliques muito grandes (#847); a inferência não depende mais do código hash de
  identidade dos objetos (#760).
- Evidência: a probabilidade conjunta de "não estado" num nó com três ou mais estados estava errada (#920);
  informar uma nova verossimilhança de evidência suave sem reiniciar aplicava a antiga e a nova (#921);
  evidência suave condicional em nós sem clique em comum dá um erro claro em vez de um `NullPointerException`
  (#922). Diagramas de influência: a probabilidade da evidência era 0 depois de qualquer achado e as marginais
  dos nós de chance não eram normalizadas (#193). `getAllDSeparatedNodes` deixava nós de fora quando recebia
  todos os nós da rede (#192).

### O editor

- A janela, o Dock, a caixa Sobre e os ícones do lançador mostram a **nova marca do UnBBayes**, a mesma do site
  (#1271).
- Redimensionar ou mover um nó enquanto seus arcos eram criados ou removidos podia gerar uma
  `ConcurrentModificationException` (#1289).
- O título da janela de aprendizagem em inglês é "Edit the Learned Network" (#245), e os menus que os plug-ins
  acrescentam nunca vêm depois de **Ajuda**, que é sempre o último menu (#242).

### Plug-ins

- **Aprendizagem** ({{plugin:unbbayes.learning}}): novos algoritmos de aprendizagem de estrutura (escores BDeu, BIC, AIC e K2; busca tabu e subida de
  encosta com reinícios; PC-stable; busca gulosa de equivalência; subida de encosta max-min; força dos arcos por
  bootstrap), arcos obrigatórios e proibidos, e um ajustador de parâmetros com priors e EM. Ferramentas >
  Aprendizagem preenche valores faltantes com um único EM sobre a rede toda.
- **Árvore de junção LPE** ({{plugin:unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm}}) e **Noisy-MAX** ({{plugin:unbbayes.prs.bn.inference.extension.NoisyMax}}): nomes dos algoritmos, painéis de opções, nomes das abas e
  textos de status seguem o idioma da interface (#534, #554).

### Para desenvolvedores

- Um plug-in pode indicar um **resource bundle** para os nomes e descrições dos painéis de função de
  probabilidade que ele acrescenta (o parâmetro opcional `resourceBundle` do ponto de extensão
  `ProbabilityFunctionPanel`), para que os nomes das abas sigam o idioma do usuário (#554).
- Na [camada de ações](../../developer/action-layer.md) (em inglês), `remove_node` não falha mais depois de
  `set_states` numa rede compilada (#789).

## Números de versão

Cada componente do UnBBayes é numerado `maior.funcionalidades.correções`, contando as funcionalidades e as
correções de erros desde a primeira versão dele. Da 4.22.18 à {{core}} o núcleo ganhou **{{features}} funcionalidades**
(números {{feature_first}} a {{feature_last}}) e **{{bugs}} correções** ({{bug_first}} a {{bug_last}}). A lista completa, com a issue do GitHub de cada item, está no
[`RELEASE.txt`](../../../RELEASE.txt) (em inglês). Cada plug-in tem seu próprio número e seu `RELEASE.txt`. A seção
"Names and versions" do [CONTRIBUTING.md](../../../CONTRIBUTING.md) explica o esquema.

## Requisitos

- **Java 21.** O UnBBayes é compilado e testado com o Java 21.
- O arquivo para baixar é `unbbayes-{{core}}.zip`; o programa dentro dele é `unbbayes.jar`. Os plug-ins são
  ZIPs separados, na mesma página.

## Como informar problemas

Informe problemas nas [issues do GitHub](https://github.com/UnBBayes/unbbayes/issues).
