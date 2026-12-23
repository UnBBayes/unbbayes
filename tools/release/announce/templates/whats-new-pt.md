# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da 4.50.0 (23 de dezembro de 2026). Baixe-o na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md).

![Uma rede compilada na versão {{core}} do programa: sob a árvore de evidências, os limites de Disease = yes, 5,07% a 39,26%, dado Test = positive](../../assets/whats-new/{{core}}/after-pt/light/bounds.png#only-light)
![Uma rede compilada na versão {{core}} do programa: sob a árvore de evidências, os limites de Disease = yes, 5,07% a 39,26%, dado Test = positive](../../assets/whats-new/{{core}}/after-pt/dark/bounds.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

A {{core}} responde à pergunta "quão certo é este número?". Quando os números de uma tabela são conhecidos só como
intervalos, o UnBBayes dá a menor e a maior probabilidade que eles permitem, e não um número só que parece exato.

### Novo

- **Respostas em intervalo** (#2587, #2588, #2589). Um número publicado muitas vezes vem como intervalo, como
  "sensibilidade entre 0,85 e 0,95". Registre o intervalo junto com a fonte da tabela (o `range` do `set_cpt`), e a
  nova ação `bounds`, que também é uma ferramenta do servidor MCP, dá a menor e a maior probabilidade de cada estado
  dadas as suas evidências. A resposta diz se o intervalo é exato ou um mais largo, que com certeza contém o exato, e
  quais intervalos de tabelas usou. No programa, uma rede compilada e salva com intervalos mostra **Limites pelos
  intervalos das tabelas** sob a árvore de evidências. Siga o
  [passo 9 do tutorial do MCP](../tutorial-mcp.md#9-quão-certa-é-a-resposta-intervalos-e-limites).
- **Uma pasta de plug-ins só sua** (#1782). O UnBBayes também carrega plug-ins de `~/.unbbayes/plugins`, então eles
  continuam lá quando você troca a instalação. Veja
  [Instale o plug-in MEBN](../mebn.md#instale-o-plug-in-mebn).
- **Um aviso para plug-in que falta** (#2377). Se um plug-in precisa de outro que não está instalado, um aviso na
  abertura diz qual é, o que instalar e onde está a página de instalação. Ele aparece uma vez por sessão.
- **Limite de tempo no `learn_network`** (#1090). `time_limit_seconds` limita a chamada inteira; um aprendiz que
  aceita o limite guarda a melhor rede encontrada até ali. Precisa do plug-in Learning
  {{plugin:unbbayes.learning}}. Veja [Aprendizagem pela API](../aprendizagem-api.md).

### Corrigido

- **Redes grandes compilam e propagam mais rápido**, com os mesmos resultados (#2692, #2693).
- **Consultas PR-OWL 2** que citam um indivíduo ficaram de 2 a 3 vezes mais rápidas com a base de conhecimento do
  Protégé (#2617).
- **Os cartões de crença não se sobrepõem mais** nas redes criadas sem posições pelo servidor MCP ou pela camada de
  ações (#1843).
- Carregar e salvar mais de 1.000 linhas de dados termina assim que o trabalho acaba (#2694).
- Os botões da barra de ferramentas da janela principal têm nomes para leitores de tela (#2385).

### Para desenvolvedores

- Tipos públicos novos em `unbbayes.prs.bn`: `PosteriorBounds`, `RowRanges`, `BoundsResult` e
  `BoundsRefusedException` (#2587). A matemática e os limites estão na
  [nota de projeto](../../design/interval-answers.md) (em inglês).
- `DataLearner.Request` ganha um construtor com limite de busca (#1090), e `UnBBayesPluginContextHolder` ganha a
  pasta de plug-ins do usuário (#1782). Tudo são acréscimos.

## Limites conhecidos

- **A {{core}} ainda não está no Maven Central.** O envio espera o limite mensal do Central para versões novas de
  artefatos, até 1º de janeiro de 2027 (UTC). Até lá, use o arquivo para baixar.
- **Os limites aceitam só evidências da forma "o nó está no estado S".** Qualquer outra é recusada pelo nome.
- **Os limites mudam assim que você dá um duplo clique num estado; as crenças esperam a propagação da evidência**
  (#2867). Propague antes de comparar.
- Com os plug-ins de amostragem instalados (Gibbs Sampling, Logic Sampling, Likelihood Weighting Sampling), abrir uma
  rede pergunta qual módulo deve tratá-la. Escolha **Probabilistic Network** para abrir no editor com inferência exata
  (árvore de junção), como nos tutoriais ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- Com o plug-in PR-OWL 2 RL instalado, abrir um arquivo `.ubf` pergunta o formato do arquivo. Escolha **Arquivo
  UnBBayes com PR-OWL 2.0** para modelos PR-OWL 2 ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- O Assistente é alfa.

## Números de versão

Cada componente do UnBBayes é numerado `maior.funcionalidades.correções`, contando as funcionalidades e as
correções de erros desde a primeira versão dele. Da 4.22.18 à {{core}} o núcleo ganhou **{{features}} funcionalidades**
(números {{feature_first}} a {{feature_last}}) (o número de correção recomeça a cada funcionalidade nova, então as correções não são contadas aqui). A lista completa, com a issue do GitHub de cada item, está no
[`RELEASE.txt`](../../../RELEASE.txt) (em inglês). Cada plug-in tem seu próprio número e seu `RELEASE.txt`. A seção
"Names and versions" do [CONTRIBUTING.md](../../../CONTRIBUTING.md) explica o esquema.

## Requisitos

- **Java 21.** O UnBBayes é compilado e testado com o Java 21.
- O arquivo para baixar é `unbbayes-{{core}}.zip`; o programa dentro dele é `unbbayes.jar`. Os plug-ins são
  ZIPs separados, na mesma página.

## Como informar problemas

Informe problemas nas [issues do GitHub](https://github.com/UnBBayes/unbbayes/issues).
