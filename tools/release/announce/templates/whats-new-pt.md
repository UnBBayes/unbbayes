# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da 4.52.2 (dezembro de 2026). Baixe-o na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md).

![Uma rede compilada na versão {{core}}: a temperatura observada é de 88 °C, e a chance de defeito agora é de cerca de 37%](../../assets/whats-new/{{core}}/after-pt/light/88-degrees.png#only-light)
![Uma rede compilada na versão {{core}}: a temperatura observada é de 88 °C, e a chance de defeito agora é de cerca de 37%](../../assets/whats-new/{{core}}/after-pt/dark/88-degrees.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

Um nó agora pode ser um número, por exemplo uma temperatura, e você não precisa mais dividi-lo em estados à mão. Diagramas de
influência com decisões ainda em aberto dão os números certos, e por isso **algumas respostas deles mudam**.

## Confira o seu trabalho

- **Diagramas de influência:** com várias decisões, ou com evidências enquanto uma decisão está em aberto, compile de novo e
  veja as utilidades esperadas. Antes elas podiam estar erradas, também sem nenhuma mensagem.
- **Novas probabilidades em um nó** (*Use soft evidence instead of likelihood evidence*): com vários nós assim, ou com outra
  evidência informada depois, as respostas mudam. Os nós agora terminam nos números que você digitou.
- **Arquivos do Netica (`.dne`) com faixas de números** (`levels`): se um nó também tem nomes para os estados, ou um
  limite escrito como `1e+06`, abra de novo o arquivo original e veja os nós abaixo dele. Antes, as respostas deles podiam
  estar erradas, sem nenhuma mensagem. Uma rede que você salvou de um arquivo assim em outro formato continua com a tabela
  errada (#4118).
- **Arquivos salvos depois de uma evidência de verossimilhança:** procure nós com nome `V_…` e exclua-os. As versões
  anteriores podiam gravá-los no arquivo (#3972).
- **Programas Java que compilam a mesma rede de novo** depois de uma evidência de verossimilhança: confira as respostas
  (#3967).

## Novo

- **Um nó pode ser um número** (#2804). *Valores*, ao lado do nome, transforma um nó com estados em um número, e o contrário.
  Você diz como ele se distribui com uma média e um desvio padrão, uma linha para cada caso, e uma fórmula pode usar os
  números acima dele. Depois de **Compilar**, o cartão mostra uma curva e a média. Siga o tutorial
  [Montar uma rede com um número](../nos-numericos-na-janela.md) ou leia o guia, [Nós numéricos](../nos-numericos.md).
- **Informe o que você mediu** (#2804). Dê um duplo clique em um número na janela compilada e diga que ele é 88, ou que está
  entre 80 e 92. O sinal ≈ aparece onde uma resposta é próxima e não exata.
- **Um exemplo para começar** (#3600). **Arquivo > Abrir exemplo** tem *Temperatura de uma máquina*, a rede do tutorial.
- **Desfazer na janela compilada** (#2804). **Desfazer** e **Refazer** também valem para as mudanças das evidências.
- **As tabelas calculadas continuam certas enquanto você edita** (#3483). Se você renomeia um estado ou inverte um arco, as
  tabelas que dependem dele são calculadas de novo no mesmo passo, ou a janela recusa a mudança e diz por quê.
- **Só a árvore de junção calcula um número** (#3847). Os outros algoritmos recusam uma rede assim com uma mensagem.
- **Uma rede aprendida de um arquivo guarda uma nota sobre isso** (#3408): os nomes das colunas e um número aleatório, nunca o
  nome do arquivo nem os dados.

## Corrigido

- **Diagramas de influência com várias decisões** (#3531, #3528, #3520, #3490, #3488). Uma utilidade podia ficar de fora, uma
  opção impossível podia parecer a melhor, e as probabilidades de um nó podiam somar menos de 100%. Quando um número ainda não
  pode estar certo, a janela mostra `?` e diz o que fazer.
- **Arquivos do Netica cujos nós têm nomes e faixas de números** abrem com os estados certos (#4118). Cada estado entrava
  duas vezes, e os nós abaixo podiam mostrar respostas erradas. Uma mensagem agora diz que as faixas ficam de fora, e
  outra diz em quais nós o arquivo tem evidências que o UnBBayes não lê.
- **Você pode descartar uma opção de uma decisão** e deixar as outras em aberto (#3675). Uma utilidade sem ligação com uma
  decisão agora conta (#3491).
- **Novas probabilidades em vários nós** terminam nos números que você digitou, também depois que outra evidência muda (#3494,
  #3804). Se nenhuma probabilidade serve para todos, uma mensagem diz quais são.
- **Acrescentar ou remover um estado ou uma opção** mantém os números das tabelas abaixo (#4015).
- **De volta ao modo de edição, o painel mostra o nó selecionado** (#4084). O nome de um nó podia aparecer sobre a tabela de
  outro, e os números digitados mudavam o nó errado.
- **O teclado fica onde você digita** quando a área de desenho abaixo rola ou muda de altura (#4130). Ele ia para a área de
  desenho, e a próxima tecla *Backspace* ou *Delete* excluía o nó selecionado.
- **O nó que a evidência de verossimilhança acrescenta** some no modo de edição e nunca é salvo (#3972).
- **A versão mais nova de um plug-in é carregada,** em qualquer das pastas de plug-ins (#3421).
- **Os limites** mudam junto com as probabilidades, ao propagar as evidências (#2867).
- **Redes com um nó que tem muitos filhos** compilam mais rápido (#2617).

## Para desenvolvedores

- **No Maven Central pouco depois desta versão:** `org.unbbayes:unbbayes:{{core}}`.
- O pacote novo `unbbayes.prs.bn.numeric` tem os tipos, as distribuições e as fórmulas dos nós numéricos (#2803). Veja
  [Perguntar sobre um número com a API](../nos-numericos-api.md).
- Um algoritmo diz com `IInferenceAlgorithm.canCalculateDistributions()` se está certo para uma rede com um número. O padrão
  é `false` (#3847).
- `JunctionTreeAlgorithm.run()` remove os nós que a evidência de verossimilhança acrescentou, então não é mais preciso chamar
  antes `clearVirtualNodes()` (#3967).
- Com `JeffreyRuleLikelihoodExtractor`, `propagate()` ajusta juntas as novas probabilidades de todos os nós, e lança
  `NewProbabilitiesException` se elas não servem (#3494).
- A ação nova `set_distribution` faz de um nó um número (#2803). Os assistentes de IA a recebem com a próxima versão do
  servidor MCP.

Todas as mudanças, também as da API, estão no [`RELEASE.txt`](../../../RELEASE.txt) (em inglês).

## Limites conhecidos

- **Arquivos com números em uma versão anterior.** Um UnBBayes anterior ao {{core}} abre um arquivo com números como uma rede
  com estados, e perde os números se o salvar.
- **As janelas de amostragem** (*Amostragem lógica*, *Amostragem de Gibbs* e *Ponderação pela verossimilhança*) não recusam
  uma rede com um número, ao contrário dos outros algoritmos. Elas escrevem um número como o passo de cálculo em que ele
  cai, por exemplo `65..67.05`, e não como um valor único (#4061).
- **Pequenos morros em uma curva.** Antes de qualquer evidência, a curva de um número abaixo de outro número pode mostrar em
  cada extremo um pequeno morro que não existe. A média e o intervalo de 9 de 10 casos não são lidos da curva (#4077).
- **Formas de um número.** As linhas em *Distribuição* conhecem duas, *Normal* e *Uniforme*. Uma probabilidade para cada
  intervalo ainda não tem campos: escreva-a como texto, por exemplo `bins { 0..30: 0.2, 30..100: 0.8 }`. Os nós abaixo só
  podem então comparar o número com um extremo de um intervalo, por exemplo 30. Caso contrário, o texto é recusado. Um nó com estados abaixo de um número recebe as chances por limites ou de uma tabela
  própria, e não por uma curva.
- **Evidências muito improváveis.** Muitas evidências que juntas são muito improváveis podem ficar sem resposta em um
  diagrama de influência. Uma mensagem avisa (#2923).
- Depois que evidências se tornam permanentes (`JunctionTreeAlgorithm.setAsPermanentEvidence`) em uma rede com tabelas
  extremas, mais evidências posteriores recebem essa mensagem do que na versão 4.51.0. Nenhuma das respostas dadas estava
  errada (#2923).
- **Programas Java com o plug-in da árvore de junção incremental:** em uma rede com mais de 100 nós, as probabilidades podem
  sair erradas, sem aviso, quando o programa insere evidência e compila de novo depois. Chame
  `setDynamicJunctionTreeNetSizeThreshold(Integer.MAX_VALUE)` antes do primeiro `run()`; assim, ele sempre compila do zero.
  A janela do programa não é afetada (#3923).
- Os plug-ins LPE e MarkovEngine não mostram mensagem quando as evidências não podem ser todas verdadeiras (#2923).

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
