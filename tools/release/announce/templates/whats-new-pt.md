# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da 4.51.1 (dezembro de 2026). Baixe-o na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md).

![Arquivo > Abrir exemplo na versão {{core}} do programa: as redes que vêm com o UnBBayes, com uma busca](../../assets/whats-new/{{core}}/after-pt/light/open-example.png#only-light)
![Arquivo > Abrir exemplo na versão {{core}} do programa: as redes que vêm com o UnBBayes, com uma busca](../../assets/whats-new/{{core}}/after-pt/dark/open-example.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

A {{core}} facilita os primeiros minutos e protege o seu trabalho: os exemplos estão a um clique, e o UnBBayes pergunta
antes de descartar mudanças ou substituir um arquivo.

### Novo

- **Arquivo > Abrir exemplo** (#2905) lista as redes que vêm com o UnBBayes e com cada plug-in, com uma busca. Enquanto
  nada está aberto, a janela principal oferece uma rede nova, **Abrir** e três exemplos. O exemplo abre como cópia: ao
  salvar, o UnBBayes pergunta onde guardar, e o exemplo em si nunca muda. Veja
  [Sua primeira rede](../primeira-rede.md#1-abra-o-exemplo).
- **Uma pergunta antes de perder mudanças não salvas** (#2908). Ao fechar uma rede, você escolhe entre **Salvar**, **Não
  salvar** e **Cancelar**. Ao sair, uma lista mostra todas as redes com mudanças, cada uma com uma caixa para salvar.
  Quando o formato do arquivo não consegue guardar uma mudança, a pergunta diz o que se perderia e oferece **Salvar
  como**. Veja [Monte a rede você mesmo](../primeira-rede.md#5-monte-a-rede-você-mesmo).
- **O melhor plano de um diagrama de influência** (#627). Enquanto uma decisão está em aberto, a ação
  `expected_utilities` também diz o que vem depois se a melhor escolha for feita: as probabilidades dos resultados
  seguintes e a melhor decisão seguinte para cada resultado. Programas em Java chamam `BestPlan.of(net)`, e os
  assistentes de IA o recebem com a próxima versão do servidor MCP. Veja
  [Tomar uma decisão com a API](../diagramas-de-influencia-api.md#o-melhor-plano-numa-chamada-só).

### Corrigido

- **Salvar pergunta antes de substituir outro arquivo** (#2905, #3047) e diz o nome de cada arquivo que seria
  substituído. Um modelo MEBN é salvo em três arquivos, e uma MSBN em um para cada seção; a pergunta inclui esses
  arquivos com os plug-ins MSBN 1.2.2, que está na página da versão, e MEBN 1.24.0, que ainda vai sair.
- **Cancelar o Salvar como mantém o arquivo da janela** (#2905). Antes, a janela o esquecia.
- **Arquivos XMLBIF com uma imagem abrem de novo** (#3119). Eles falhavam no Java 9 e nos mais novos. O UnBBayes não
  mostra a imagem e não a grava quando você salva.
- **Diagramas de influência com duas ou mais decisões não perdem mais uma utilidade em muitos casos** (#3531). As
  utilidades esperadas podiam deixar uma de fora, também sem evidência, e uma opção errada podia então ficar com a
  mais alta. O que falta está em [Limites conhecidos](#limites-conhecidos).
- Arquivos de evidências com muitas colunas são gravados mais rápido, com o mesmo conteúdo (#2617).

### Para desenvolvedores

- Um plug-in pode [listar os seus exemplos](../../developer/plugins.md#examples-for-file--open-example) (em inglês) num
  `examples.json` ao lado dos arquivos (#2905).
- A janela de um plug-in que redefine `UnBBayesModule.hasUnsavedChanges()` também entra na pergunta ao fechar e ao sair
  (#2908).
- `BaseIO.getFilesWritten(File, Graph)` diz quais arquivos um formato grava, para que a pergunta ao salvar inclua todos
  (#3047). O método tem um padrão, então os plug-ins existentes não precisam mudar.
- Classes públicas novas: `unbbayes.prs.id.BestPlan` (#627) e `unbbayes.io.xmlbif.PictureConverter` (#3119). Todas as
  mudanças são acréscimos.
- A área de desenho (`GraphPane`) pode ser usada numa janela que não é uma `NetworkWindow` (#2959).

## Limites conhecidos

- **A {{core}} ainda não está no Maven Central.** O envio espera o limite mensal do Central para versões novas de
  artefatos, até 1º de janeiro de 2027 (UTC). Até lá, use o arquivo para baixar.
- **Evidência de verossimilhança em vários nós.** Se você muda ou remove a evidência de um nó, a evidência de
  verossimilhança de outro nó pode deixar de contar. O mesmo pode acontecer depois que o UnBBayes recusa uma evidência
  por ser impossível. As novas probabilidades, da opção *Use soft evidence instead of likelihood evidence*, têm o mesmo
  problema. Não aparece nenhuma mensagem: o outro nó ainda mostra a sua evidência, mas as probabilidades estão erradas.
  Para ter as certas, clique em *Reiniciar as crenças*, informe todas as evidências de novo e clique em *Propagar as
  evidências* (#3686).
- **O editor MEBN ainda não pergunta sobre mudanças não salvas**
  ([#3068](https://github.com/UnBBayes/unbbayes/issues/3068)). Salve o modelo MEBN antes de fechar.
- **Um modelo MEBN salvo depois de carregar uma base de conhecimento com o MEBN 1.23.2 ou anterior** pode ter os passos
  de tempo na ordem errada, e então perguntas sobre eles recebem uma resposta errada, sem aviso
  ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). O MEBN 1.23.3 não muda mais a ordem, mas não consegue
  percebê-la em um arquivo salvo. [A página dessa versão](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.23.3) diz
  como corrigir.
- **Salvar um modelo MEBN pode perder partes das condições:** um estado ou uma entidade em uma condição, e as variáveis
  de ∀ e ∃. Um modelo com ∀ ou ∃ não pode ser aberto de novo. Guarde uma cópia do arquivo anterior
  ([#3545](https://github.com/UnBBayes/unbbayes/issues/3545)). Em uma chamada feita por um programa, passos de
  tempo sem ordem podem receber uma resposta errada ([#3550](https://github.com/UnBBayes/unbbayes/issues/3550)). O
  MEBN 1.24.0 corrigirá os dois problemas.
- **Probabilidades-alvo em vários nós.** Com probabilidades-alvo em vários nós que dependem uns dos outros, um nó
  pode terminar longe dos números que você digitou ([#3494](https://github.com/UnBBayes/unbbayes/issues/3494)).
- **Decisões ainda não tomadas.** Quando uma evidência descarta uma opção de uma delas, as probabilidades dos
  outros nós podem não somar 100% ([#3488](https://github.com/UnBBayes/unbbayes/issues/3488),
  [#3490](https://github.com/UnBBayes/unbbayes/issues/3490)).
- Em um diagrama de influência, evidências que tornam impossível uma opção de uma decisão podem dar utilidades
  esperadas erradas e uma melhor opção errada ([#3490](https://github.com/UnBBayes/unbbayes/issues/3490),
  [#3520](https://github.com/UnBBayes/unbbayes/issues/3520)).
- Diagramas de influência com duas ou mais decisões ainda podem mostrar utilidades esperadas erradas, também sem
  evidência ([#3531](https://github.com/UnBBayes/unbbayes/issues/3531),
  [#3528](https://github.com/UnBBayes/unbbayes/issues/3528)). Para escolher uma opção, leia `bestPlan` na resposta
  de `expected_utilities`. Uma utilidade sem ligação com nenhuma decisão fica de fora dos números, na janela e em
  `bestPlan`, mesmo com uma só decisão. A melhor opção continua a mesma. Em diagramas muito grandes, `bestPlan` não
  dá números.
- **Evidências muito improváveis.** Um diagrama de influência pode não dar resposta quando as evidências são muito
  improváveis em conjunto. Uma mensagem avisa ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)).
- Os plug-ins LPE e MarkovEngine não mostram mensagem quando as evidências não podem ser todas verdadeiras
  ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)).
- **Os limites aceitam só evidências da forma "o nó está no estado S".** Qualquer outra é recusada pelo nome.
- **Os limites mudam assim que você dá um duplo clique num estado; as crenças esperam a propagação da evidência**
  (#2867). Propague antes de comparar.
- Ninguém testou a 4.52.0 à mão no Windows nem no Linux ainda, só no macOS.
- Com o plug-in MEDG instalado, abrir um arquivo `.ubf` pergunta o formato do arquivo. Para um modelo PR-OWL 2, escolha
  **Arquivo UnBBayes com PR-OWL 2.0**: a opção **PR-OWL Decision**, que já vem marcada, não consegue lê-lo
  ([#3117](https://github.com/UnBBayes/unbbayes/issues/3117)). Para um modelo de decisão do MEDG, escolha
  **PR-OWL Decision** ou **PR-OWL 2 Decision**. O plug-in de modo texto do PR-OWL 2 também faz o UnBBayes perguntar sobre
  arquivos PR-OWL 2; escolha **Arquivo UnBBayes com PR-OWL 2.0** ali também. Salve seus outros trabalhos antes de
  abrir um modelo de decisão do MEDG: com o formato errado, o UnBBayes trava
  ([#3333](https://github.com/UnBBayes/unbbayes/issues/3333)).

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
