# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da [{{published}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{published}}),
publicada em 6 de dezembro de 2026 como a primeira versão no GitHub desde a 4.22.18 (março de 2020). Baixe a {{core}} na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](instalar.md). Os anúncios estão no site principal, em inglês:
[UnBBayes {{core}}: security and reliability fixes](https://unbbayes.org/news/2026-12-core-stable/); o da {{published}}, com imagens de antes e depois, é
[UnBBayes {{published}}: a new editor](https://unbbayes.org/news/2026-12-new-editor/). Esta página lista todas as mudanças: primeiro o que é novo desde a {{published}}, depois
tudo desde a 4.22.18.

![asia.net no editor da {{core}}](../assets/whats-new/after-pt/light/02-edit.png#only-light)
![asia.net no editor da {{core}}](../assets/whats-new/after-pt/dark/02-edit.png#only-dark)

*In English: [What's new in {{core}}](../project/whats-new.md).*

## Novo desde a {{published}}

A {{published}} foi publicada em 6 de dezembro de 2026. A {{core}} acrescenta {{since_bugs}} correções de erros (números {{since_bug_first}} a {{since_bug_last}} no
[`RELEASE.txt`](../../RELEASE.txt)), duas pequenas funcionalidades visíveis e uma nova versão de três plug-ins.

### Segurança

- **Arquivos XMLBIF não podem mais ler os seus arquivos.** Os leitores de XMLBIF (`.xml`) resolviam *entidades
  externas de XML* (XXE): um arquivo preparado de propósito podia fazer o UnBBayes ler um arquivo local ou
  acessar uma URL (#752). Agora eles recusam qualquer declaração `DOCTYPE`. A {{published}} e as anteriores
  são afetadas, no aplicativo, no servidor MCP e na importação pela web. O
  [aviso de segurança](seguranca-xmlbif.md) diz o que fazer; até atualizar, abra arquivos XMLBIF só de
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
- Na [camada de ações](../developer/action-layer.md) (em inglês), `remove_node` não falha mais depois de
  `set_states` numa rede compilada (#789).

## Desde a 4.22.18

Tudo o que vem a seguir já estava na {{published}} (a tabela de plug-ins mostra também as mudanças acima).

## Números de versão

Cada componente do UnBBayes é numerado `maior.funcionalidades.correções`, contando as funcionalidades e as
correções de erros desde a primeira versão dele. Da 4.22.18 à {{core}} o núcleo ganhou **{{features}} funcionalidades**
(números {{feature_first}} a {{feature_last}}) e **{{bugs}} correções** ({{bug_first}} a {{bug_last}}). A lista completa, com a issue do GitHub de cada item, está no
[`RELEASE.txt`](../../RELEASE.txt) (em inglês). Cada plug-in tem seu próprio número e seu `RELEASE.txt`. A seção
"Names and versions" do [CONTRIBUTING.md](../../CONTRIBUTING.md) explica o esquema.

## Requisitos

- **Java 21.** O UnBBayes é compilado e testado com o Java 21.
- O arquivo para baixar é `unbbayes-{{core}}.zip`; o programa dentro dele é `unbbayes.jar`. Os plug-ins são
  ZIPs separados, na mesma página.

## O editor

- Um visual novo (FlatLaf) com **temas claro, escuro e do sistema**: os botões de sol, lua e tela na barra de
  ferramentas. A área de desenho e o editor de tabelas de probabilidade seguem o tema.
- **Nós com formas modernas** e ícones SVG. Os editores de tabela, de nós de decisão, de utilidade e contínuos
  seguem o estilo da área de desenho.
- Um **menu Editar** com Desfazer, Refazer, Recortar, Copiar, Colar, Excluir e Selecionar tudo. Recortar,
  copiar e colar mantêm os arcos entre os nós copiados e as tabelas deles.
- **Desfazer e refazer para toda edição**: criar, excluir, mover e redimensionar nós; arcos; nomes, descrições,
  estados e células da tabela.
- **Zoom e deslocamento** da área de desenho (também com o gesto de pinça no trackpad do Mac) e
  **Exibir → Mostrar Grade**.
- **Atalhos com ⌘ no macOS** e Ctrl nos outros sistemas.
- A **árvore de evidências** desenhada como a área de desenho, na ordem que você escolher: posição no grafo,
  alfabética, evidências primeiro ou ordem do arquivo. Os números usam vírgula decimal quando a interface está
  em português.
- **Ajuda → Guia do usuário** abre este site, em português quando a interface está em português. A antiga
  ajuda embutida foi removida.
- As configurações são salvas por usuário, em `~/.unbbayes/config.cfg`.
- As **Opções Globais** listam um algoritmo por linha, em ordem alfabética, com o nome inteiro.

## Arquivos

- Diagramas de influência são lidos e salvos no formato **`.dne`** do Netica.
- Muitas correções em `.dne`, `.net` e XMLBIF: escape de textos e rótulos, nomes de nós com parênteses,
  arquivos sem extensão, pais na ordem da tabela, o gravador de XMLBIF 0.4. Todos os formatos agora têm testes
  de ida e volta (salvar e abrir de novo).
- Problemas que não impedem um arquivo de abrir são **listados depois de abri-lo**, traduzidos e com o número da
  linha, em vez de irem para o console.

## Inferência e avaliação

- Compilar e avaliar **rodam em segundo plano e podem ser cancelados**: a janela não trava mais com redes
  grandes.
- A janela de avaliação está em português e em inglês. As avaliações por Monte Carlo e por ponderação de
  verossimilhança usam a probabilidade a posteriori exata de cada evidência amostrada e dão uma estimativa de
  erro real; avaliações exatas grandes demais são recusadas em vez de esgotar a memória.
- Correções em evidências de verossimilhança e em achados que se perdiam depois de uma avaliação.

## Plug-ins

Todos os plug-ins agora são compilados neste repositório com o núcleo atual, e a integração contínua instala o
ZIP de cada plug-in numa cópia nova do UnBBayes e confere que ele carrega. Os plug-ins **suportados** têm cada
um um [tutorial testado](../tutorials/index.md) (em inglês); os **experimentais** têm uma página curta para
experimentar.

| Plug-in | Versão | Principais mudanças |
|---|---|---|
| MEBN / PR-OWL (`unbbayes.prs.mebn`) | {{plugin:unbbayes.prs.mebn}} | Um serviço de consultas que roda sem a interface; erros e avisos de SSBN mais claros. |
| PR-OWL 2 (`unbbayes.gui.mebn.ontology.protege`) | {{plugin:unbbayes.gui.mebn.ontology.protege}} | O ZIP volta a carregar; abrir um segundo arquivo PR-OWL 2 não mostra mais a ontologia do primeiro. |
| PR-OWL 2 em modo texto | {{plugin:unbbayes.prs.mebn.ontology.prowl2.textmode}} | Ontologias importadas são lidas de cópias locais. |
| Aprendizagem (`unbbayes.learning`) | {{plugin:unbbayes.learning}} | Novos algoritmos de aprendizagem de estrutura desde a {{published}} (acima); correções no TAN, no EM com dados faltantes, nas linhas com peso e na aprendizagem de parâmetros; erros ao ler os dados são informados. |
| Aprendizagem incremental | {{plugin:unbbayes.learning.incrementalLearning}} | O novo conjunto de dados é usado na busca da estrutura. |
| MSBN | {{plugin:unbbayes.prs.msbn}} | Pastas com arquivos sem extensão abrem; salvar como XMLBIF funciona. |
| Amostragem de Gibbs para MEBN | {{plugin:unbbayes.prs.mebn.simulation.sampling.GibbsSampling}} | Tem um ZIP pela primeira vez. |
| Árvore de junção LPE | {{plugin:unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm}} | Força das arestas por fator de Bayes estável; evidência permanente corrigida; nomes e textos em português e em inglês. |
| Amostragem Monte Carlo | {{plugin:unbbayes.simulation.montecarlo.sampling}} | Cancelar a escolha do arquivo da rede não gera mais uma exceção (vale também para ponderação de verossimilhança e Gibbs). |
| Mineração de dados (UnBMiner, experimental) | {{plugin:unbbayes.datamining}} | Janelas em português e em inglês; as probabilidades do Bayes ingênuo voltam a somar 1 (a correção de Laplace era somada uma vez por valor). |
| Noisy-MAX | {{plugin:unbbayes.prs.bn.inference.extension.NoisyMax}} | Pesos e épsilon aceitam vírgula decimal; nomes e textos em português e em inglês. |
| OOBN | {{plugin:unbbayes.prs.oobn}} | Compilar dá as seções sempre na mesma ordem; textos em inglês corrigidos. |
| MEDG (grafos de decisão multi-entidade, experimental) | {{plugin:unbbayes.prs.medg}} | Abre o exemplo sem internet; um tutorial testado para experimentar. A janela da decisão abre na pergunta feita; as opções estão também em português. |
| MLN, SBN, PRM, metáfora, UMP-ST (experimentais) | veja as notas da versão | Os ZIPs carregam; as correções estão no `RELEASE.txt` de cada um. |

A tabela completa dos ZIPs, com os plug-ins de que cada um precisa, está nas
[notas da versão](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) (em inglês).

## Para desenvolvedores

- Uma **camada de ações**: uma API Java para montar, editar e consultar redes bayesianas sem a interface. Veja
  [Action layer](../developer/action-layer.md) (em inglês).
- Java 21 e Maven; um comando compila o núcleo (`mvn package`) e um agregador compila todos os módulos.
- Integração contínua no GitHub Actions com cerca de 850 testes que rodam sem tela, mais a verificação dos ZIPs
  dos plug-ins e os testes dos tutoriais.
- Os tutoriais deste site são testados: a integração contínua repete os passos de cada tutorial pela API e
  confere cada número que a página mostra. Os 25 programas Java dos tutoriais de API são compilados e rodados
  com os ZIPs dos plug-ins instalados, agora também PR-OWL 2 (Protégé e RL), Gibbs e Noisy-MAX para MEBN,
  PRM 2 e AFIN.
- A documentação saiu da wiki do SourceForge e veio para este site.

## Como informar problemas

Informe problemas nas [issues do GitHub](https://github.com/UnBBayes/unbbayes/issues).
