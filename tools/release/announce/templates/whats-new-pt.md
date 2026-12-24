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
  "sensibilidade entre 0,85 e 0,95". Abra uma rede salva com intervalos e compile: sob a árvore de evidências, **Limites
  pelos intervalos das tabelas** dá a menor e a maior probabilidade de cada estado dadas as suas evidências. O quadro
  diz se o intervalo é exato ou um mais largo, que com certeza contém o exato. A nova ação `bounds` dá a mesma resposta
  a programas em Java, e os assistentes de IA a recebem com a versão 1.3.0 do servidor MCP ([passo 9 do tutorial](../tutorial-mcp.md#9-quão-certa-é-a-resposta-intervalos-e-limites)). Siga
  [Veja quão certa é uma resposta](../respostas-em-intervalo.md).
- **Uma pasta de plug-ins só sua** (#1782). O UnBBayes também carrega plug-ins de `~/.unbbayes/plugins`, então eles
  continuam lá quando você troca a instalação. Veja
  [Instale o plug-in MEBN](../mebn.md#instale-o-plug-in-mebn).
- **Um aviso para plug-ins que não podem ser usados** (#2377, #2866). Um só aviso na abertura diz quais são, o motivo
  (por exemplo, falta um plug-in de que ele precisa, ou esse plug-in é antigo demais) e o que fazer, com o endereço da
  página de instalação. Ele aparece uma vez por sessão e substitui a janela de erro antiga.
- **Limite de tempo no `learn_network`** (#1090). `time_limit_seconds` limita a chamada inteira; um aprendiz que
  aceita o limite guarda a melhor rede encontrada até ali. Precisa do plug-in Learning
  {{plugin:unbbayes.learning}}. Veja [Aprendizagem pela API](../aprendizagem-api.md).

### Corrigido

- **Redes grandes compilam e propagam mais rápido**, com os mesmos resultados (#2684, #2692, #2693).
- **Abrir e Salvar não começam mais na raiz do disco** (#2905). Quando o UnBBayes é aberto a partir dela, eles
  começam na sua pasta Documentos; senão, na pasta em que ele foi aberto.
- **A abertura não consulta mais o nome do computador** (#2903), que o UnBBayes não usa. No Linux, o próprio Java
  ainda o consulta uma vez.
- **Os cartões de crença não se sobrepõem mais** nas redes criadas sem posições pela camada de ações (#1843). O
  servidor MCP tem isso desde a versão 1.2.3.
- Carregar e salvar mais de 1.000 linhas de dados termina assim que o trabalho acaba (#2694).
- Os botões da barra de ferramentas da janela principal têm nomes para leitores de tela (#2385).

### Para desenvolvedores

- Tipos públicos novos em `unbbayes.prs.bn`: `PosteriorBounds`, `RowRanges`, `BoundsResult` e
  `BoundsRefusedException` (#2587). A matemática e os limites estão na
  [nota de projeto](../../design/interval-answers.md) (em inglês).
- `DataLearner.Request` ganha um construtor com limite de busca (#1090), e `UnBBayesPluginContextHolder` ganha a
  pasta de plug-ins do usuário (#1782). `UnBBayesFrame.showPluginDependencyError()` fica
  obsoleto, porque o novo aviso o substitui (#2866). Todo o resto são acréscimos.

## Limites conhecidos

- **A {{core}} ainda não está no Maven Central.** O envio espera o limite mensal do Central para versões novas de
  artefatos, até 1º de janeiro de 2027 (UTC). Até lá, use o arquivo para baixar.
- **Quatro problemas com evidências, também na 4.50.0.** São os quatro itens a seguir; as correções estão planejadas para
  a 4.51.1.
- **Observações que não podem ser todas verdadeiras** mostram todas as probabilidades como 0, sem mensagem (#2923). Se
  depois você remover uma delas, os números parecem normais, mas estão errados. Clique em **Reiniciar as crenças** e
  informe as evidências de novo para obter os certos.
- **Muitas observações fortes podem dar uma resposta errada sem nenhum erro** quando se contradizem (#2923). Num teste
  com um nó de três estados, bastaram 15 observações para cada estado. Observações demais que concordam entre si podem
  mostrar NaN em vez de uma resposta; no mesmo teste, bastaram 100.
- **A probabilidade da evidência pode sair grande demais** quando muitos nós são observados (#2916).
- **A evidência de verossimilhança num diagrama de influência vira certeza** quando você propaga pela segunda vez, sem
  mensagem. Antes de cada nova propagação, clique em **Reiniciar as crenças** e informe todas as evidências de novo
  (#3049).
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
