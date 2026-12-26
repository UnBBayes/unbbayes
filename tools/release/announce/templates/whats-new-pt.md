# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da 4.53.0 (dezembro de 2026). Baixe-o na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md).

![A janela da rede na versão {{core}} depois de Compilar: o exame positivo vem do arquivo do Netica, e a chance de gripe é de 15,38%](../../assets/whats-new/{{core}}/after-pt/light/netica-evidence.png#only-light)
![A janela da rede na versão {{core}} depois de Compilar: o exame positivo vem do arquivo do Netica, e a chance de gripe é de 15,38%](../../assets/whats-new/{{core}}/after-pt/dark/netica-evidence.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

Arquivos do Netica (`.dne`) dão as respostas certas. O UnBBayes agora insere as evidências com que um arquivo assim foi
salvo, e não usa mais um resultado salvo como tabela. Por isso **algumas respostas mudam**.

## Confira o seu trabalho

- **Arquivos do Netica (`.dne`) com um nó sem tabela:** abra de novo o arquivo original. As versões anteriores usavam
  como tabela o resultado que o Netica tinha salvado junto do nó (`belief`), sem nenhuma mensagem, e as respostas podiam
  estar erradas. Uma rede que você salvou de um arquivo assim com uma versão anterior continua com a tabela errada,
  também como `.dne`. Comece de novo do arquivo que o Netica salvou (#4140).
- **Um nó assim com uma equação:** o UnBBayes não lê equações. Uma mensagem diz qual é o nó, e você preenche a tabela
  dele (#4140).
- **Arquivos do Netica salvos com evidências:** agora o primeiro **Compilar** as insere, e por isso os números não são
  os da 4.53.0. Para ver os números sem evidências, use **Desfazer** ou **Reiniciar** (#4119).

## Novo

- **As evidências de um arquivo do Netica contam** (#4119). O primeiro **Compilar** depois de abrir insere os estados,
  as opções de decisões, as verossimilhanças e os valores medidos com que o arquivo foi salvo. A linha abaixo da rede
  diz quantas são. Depois disso elas são como qualquer outra evidência: **Desfazer** e **Reiniciar** as retiram. O guia
  lista as formas: [Netica DNE](../referencia-formatos.md#netica-dne).
- **Mais arquivos do Netica abrem** (#4119): nós feitos a partir de modelos, estados que só têm números, as linhas de um
  nó em qualquer ordem, e `@imposs` e `@undef` em uma tabela.
- **Decisões que não dependem uma da outra** (#4120). Um diagrama de influência não precisa mais de um arco entre duas
  decisões quando a ordem delas não faz diferença. Quando pode fazer, a mensagem diz quais são as duas decisões e qual
  arco dá a ordem.
- **O modo texto mostra as mensagens sobre o arquivo** ao lado da saída, no fluxo de erros (#4119).

## Corrigido

- **Um nó do Netica sem tabela** recebe a mesma probabilidade para cada estado, como no Netica, e uma mensagem diz qual
  é o nó (#4140).
- **Uma tabela do Netica com valores de menos ou de mais** é recusada, e a mensagem diz o nó e a linha (#4119). Antes, o
  arquivo abria com zeros na tabela, ou terminava em um erro do Java.
- **As mensagens sobre arquivos do Netica** também estão em português (#4119).

## Para desenvolvedores

- `BaseIO.getEvidence()` dá as evidências que o último arquivo tem junto da rede. O leitor não insere nada: chame
  `FileEvidence.enter(network)` depois de compilar a rede, e então `propagate()` (#4119).
- `LoadWarning.DNE_PROBS_MISSING` agora é um só aviso para todos os nós sem tabela, com outros argumentos.
  `DNE_EQUATION_ONLY` e `DNE_PROBS_UNDEFINED` são novos (#4140, #4119).
- `unbbayes.prs.id.DecisionOrder` dá a ordem das decisões, ou as duas cuja ordem falta (#4120).
- **Para diagramas de influência, chame `JunctionTreeAlgorithm.run()`.** O método obsoleto
  `ProbabilisticNetwork.compile()` pode dar utilidades esperadas erradas, sem nenhuma mensagem (#4148).

Todas as mudanças, também as da API, estão no [`RELEASE.txt`](../../../RELEASE.txt) (em inglês).

## Limites conhecidos

- **Arquivos do Netica que não abrem,** cada um com uma mensagem: uma rede ao longo do tempo (`delays`, #1178), um
  número sem faixas, uma tabela com mais de 10 milhões de valores, e mais de 10.000 estados sem nome (`numstates`)
  (#4119).
- **Quem insere as evidências de um arquivo do Netica:** a janela da rede. Os clientes MCP as recebem com a próxima
  versão do servidor MCP, a 1.4.0. O modo texto não as conta e avisa, e a versão web ainda não as conta (#4119).
- **A ponderação pela verossimilhança** não percebe evidências impossíveis, também quando elas vêm de um arquivo. Ela
  então mostra números, ou `NaN`, sem nenhuma mensagem (#4153).
- **MEBN, quando não se sabe a qual objeto algo está ligado,** por exemplo o destino de um voo: o MEBN trata todos os
  candidatos como igualmente prováveis, mesmo que o modelo diga outra coisa, e o que foi observado depois da ligação não
  muda a resposta sobre ela. Essas respostas podem estar erradas, sem nenhuma mensagem. Se você sabe qual é a ligação,
  insira-a como evidência (#4172).
- **Arquivos com números em uma versão anterior.** Um UnBBayes anterior ao 4.53.0 abre um arquivo com números como uma rede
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
