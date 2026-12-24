# Algoritmos de inferência e de aprendizagem

<!-- tutorial-test: unbbayes.docs.AlgorithmsPageTest -->

Quais algoritmos o UnBBayes tem, quando usar cada um, onde escolhê-lo no editor e no modo texto, e qual é a sua
classe. A primeira parte trata do programa principal; os [plug-ins](#em-plug-ins) estão no fim.

*In English: [Inference and learning algorithms](../reference/algorithms.md).*

!!! success "Conferido por um teste"
    A cada compilação, o
    [`AlgorithmsPageTest`](../../src/test/java/unbbayes/docs/AlgorithmsPageTest.java) confere se todas as classes e
    todos os plug-ins das tabelas existem, e executa cada algoritmo do modo texto na rede Asia com a evidência
    `X: yes`. As opções do editor foram lidas no programa em execução, sem plug-ins.

## Qual usar

- **A árvore de junção**, a não ser que você tenha um motivo para usar outro. Ela é exata e é o padrão.
- **A rede é grande demais para compilar**: ponderação pela verossimilhança, ou amostragem de Gibbs se a evidência
  for rara. As duas são aproximadas e são [plug-ins](#em-plug-ins).
- **Você quer o estado mais provável de todos os nós juntos**, e não de cada nó sozinho: a explicação mais provável,
  um plug-in.
- **As tabelas têm contagens, e não probabilidades**: os algoritmos de
  [segunda ordem](#redes-bayesianas-de-segunda-ordem), a partir do Java.
- **Você tem dados e ainda não tem uma rede**: a [aprendizagem](aprendizagem.md), um plug-in.

## Resumo

| Algoritmo | Classe | Editor | Modo texto (`-a CLASSE`) |
|---|---|---|---|
| Árvore de junção (exato) | `unbbayes.prs.bn.JunctionTreeAlgorithm` | **Junction tree**, o padrão e, sem plug-ins, a única opção | padrão |
| Árvore de junção, com outra heurística de triangulação | `unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm` | não | sim |
| Redes bayesianas de segunda ordem | `unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm` | não | sim |
| Sensibilidade de segunda ordem (quase Monte Carlo) | `unbbayes.prs.bn.sensitivity.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm` | não | sim |
| Mistura de gaussianas (obsoleto) | `unbbayes.prs.hybridbn.GaussianMixture` | não | executa, mas dá uma saída errada |
| Amostragem com ponderação pela verossimilhança | `unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling` | só dentro de **Avaliar rede probabilística** | não |
| Amostragem direta (lógica) | `unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling`, `MapMonteCarloSampling` | não | não |

A amostragem de Gibbs, a aprendizagem e outros estão em [plug-ins](#em-plug-ins).

## Escolher o algoritmo

### No editor

Na janela da rede, clique em **Opções Globais**. A aba dos algoritmos de inferência os lista em **Algoritmos
disponíveis**. Sem plug-ins a lista tem um só item, **Junction tree** (a árvore de junção). O nome dele e os dos
seus parâmetros aparecem em inglês também na interface em português:

- **Delete virtual nodes when returning to edit mode**: apaga os nós virtuais ao voltar para o modo de edição;
- **Use soft evidence instead of likelihood evidence**: usa evidência *soft* no lugar da verossimilhança;
- **Show Junction Tree structure (beta)**: mostra a estrutura da árvore de junção.

Plug-ins podem acrescentar algoritmos a essa lista pelo ponto de extensão `InferenceAlgorithm` do
[`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml); cada um traz um painel de opções
(`unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel`). Os plug-ins que vêm no zip do núcleo não
acrescentam nenhum. A escolha vale para **Compilar rede bayesiana**
([`SENController`](../../src/main/java/unbbayes/controller/SENController.java)).

### No modo texto

O [`TextModeRunner`](../../src/main/java/unbbayes/example/TextModeRunner.java) usa a árvore de junção, a não ser que
`-a` indique outra classe:

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net -i evidencias.txt -q T -q L \
     -a unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm
```

`-a` recebe o nome completo de uma classe que implementa
[`unbbayes.util.extension.bn.inference.IInferenceAlgorithm`](../../src/main/java/unbbayes/util/extension/bn/inference/IInferenceAlgorithm.java)
e tem um construtor público sem argumentos. O modo texto a procura primeiro entre os algoritmos dos plug-ins e
depois no *class path*.

!!! note "Um nome de classe errado"
    Se a classe não puder ser carregada (um erro de digitação, um plug-in que falta), o modo texto mostra um aviso em
    inglês e usa a árvore de junção: `Warning: could not use inference algorithm no.such.Class given with -a (...).
    Using the junction tree algorithm instead.` As versões anteriores à 4.38.64 usavam a árvore de junção sem avisar.

## Inferência exata

### Árvore de junção

O [`JunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java) compila a rede em uma
árvore de junção (moralização, triangulação, cliques e separadores) e propaga nela as evidências. Os resultados são
exatos. É o algoritmo por trás de **Compilar rede bayesiana** e **Propagar as evidências** no editor e do modo texto.
Ele trata redes bayesianas e diagramas de influência (nós de decisão e de utilidade) e os tipos de evidência que o
editor oferece: certa, negativa e por verossimilhança (ou *soft*).

Os números de [Sua primeira rede bayesiana](primeira-rede.md) foram calculados com ele. Para ver os cliques e os
separadores, use **Show Junction Tree structure (beta)** no editor ou `-json` no modo texto (veja
[File formats](../reference/file-formats.md#junction-tree-structure-json), em inglês).

### Heurística de triangulação por pesos iguais

O [`EqualWeightHeuristicsJunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/EqualWeightHeuristicsJunctionTreeAlgorithm.java)
é a árvore de junção com outra heurística de triangulação: dá prioridade aos nós cujos vizinhos têm números de
estados parecidos, em vez do peso mínimo, que é o padrão. Isso muda os cliques, e não os resultados: na Asia ele
imprime as mesmas probabilidades que a árvore de junção (até 7 dígitos). Só no modo texto.

## Redes bayesianas de segunda ordem

O [`IterativeSecondOrderJunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/IterativeSecondOrderJunctionTreeAlgorithm.java)
é para redes cujas tabelas são distribuições, e não números: tabelas de contagens (parâmetros de distribuições
Dirichlet-multinomiais), lidas de arquivos `.net` pelo `CountCompatibleNetIO` (veja
[File formats](../reference/file-formats.md#hugin-net), em inglês). Ele sorteia tabelas a partir das contagens,
executa a árvore de junção em cada amostra e guarda nos nós a média e o desvio padrão de cada marginal. O
[`SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm`](../../src/main/java/unbbayes/prs/bn/sensitivity/SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm.java)
o estende com iterações quase Monte Carlo, para medir o quanto os nós variam com a evidência.

Os dois funcionam no modo texto com `-a`, mas o modo texto só imprime as marginais, e não as médias e os desvios
padrão: na `asia.net` e na [`src/test/resources/N1N2N3_counts.net`](../../src/test/resources/N1N2N3_counts.net) a
saída foi igual à da árvore de junção. Para ler os outros resultados, use-os a partir do Java.

## Nós contínuos

O [`GaussianMixture`](../../src/main/java/unbbayes/prs/hybridbn/GaussianMixture.java) calculava as probabilidades a
priori de redes com nós contínuos (gaussianos). Ele está obsoleto: sua documentação diz que a propagação nunca foi
implementada e que os nós contínuos passaram para um plug-in. O editor não o oferece. O modo texto o aceita, mas na
Asia ele imprime `-0.0` para todos os estados, sem erro. Não o use.

## Avaliação

**Avaliar rede probabilística**, no editor (veja [Avaliar uma rede](avaliacao.md)), estima o quanto um conjunto de nós
de evidência classifica bem um nó alvo: a probabilidade de classificação correta (PCC) e, para cada nó de evidência,
as PCC marginal e individual e os custos. A avaliação não calcula as probabilidades a posteriori para você; ela
sorteia casos da rede.

O editor usa o `FastLWApproximateEvaluation`, que sorteia o número de amostras de **Tamanho da amostra:** com o
[`LikelihoodWeightingSampling`](../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java).
O pacote [`unbbayes.evaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java) tem mais três avaliações,
usadas só a partir do Java:

| Classe | Método |
|---|---|
| `ExactEvaluation` | exato, a partir da distribuição conjunta do alvo e das evidências |
| `FastMCApproximateEvaluation` | amostragem direta com `MatrixMonteCarloSampling` |
| `MemoryEfficientApproximateEvaluation` | amostragem direta com `MapMonteCarloSampling` |
| `FastLWApproximateEvaluation` | ponderação pela verossimilhança (a escolha do editor) |

!!! note "Resultados de versões anteriores à 4.38.64"
    Nas versões antigas, as avaliações por amostragem davam uma PCC alta demais. Isso foi corrigido
    ([#56](https://github.com/UnBBayes/unbbayes/issues/56),
    [#61](https://github.com/UnBBayes/unbbayes/issues/61)): a estimativa não tem mais esse viés, e a janela mostra o
    [erro padrão](avaliacao.md#tamanho-da-amostra-e-erro).

## Amostragem

O pacote `unbbayes.simulation` gera amostras (casos) a partir de uma rede:

- [`MatrixMonteCarloSampling`](../../src/main/java/unbbayes/simulation/montecarlo/sampling/MatrixMonteCarloSampling.java)
  e [`MapMonteCarloSampling`](../../src/main/java/unbbayes/simulation/montecarlo/sampling/MapMonteCarloSampling.java):
  amostragem direta (lógica). Cada nó é sorteado da sua tabela, dados os pais já sorteados. O primeiro guarda as
  amostras em uma matriz; o segundo, em um mapa de casos distintos, que usa menos memória.
- [`LikelihoodWeightingSampling`](../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java):
  amostragem direta em que os nós de evidência não são sorteados, e sim fixados na evidência; cada amostra tem como
  peso a probabilidade da evidência dados os pais.

No núcleo, essas classes são usadas pelas avaliações acima e a partir do Java. O menu **Amostragem** do editor fica
escondido até que um [plug-in](#em-plug-ins) de amostragem o preencha.

## Em plug-ins

Estes algoritmos também estão neste repositório, cada um em um plug-in com seu próprio zip na
[página de versões](https://github.com/UnBBayes/unbbayes/releases). Descompacte-o na pasta `plugins/`; o tutorial
mostra onde o algoritmo aparece e como usá-lo.

| Algoritmo | Plug-in | Para quê | Tutorial |
|---|---|---|---|
| Ponderação pela verossimilhança | [`unbbayes.simulation.likelihoodweighting.inference`](../../modules/unbbayes.simulation.likelihoodweighting.inference/pom.xml) | redes grandes, quando a evidência não é rara demais | [Inferência aproximada](inferencia-aproximada.md#2-ponderação-pela-verossimilhança) |
| Amostragem de Gibbs | [`unbbayes.simulation.sampling.GibbsSampling`](../../modules/unbbayes.simulation.sampling.GibbsSampling/pom.xml) | redes grandes, também com evidência rara ou nós determinísticos. Se o UnBBayes avisar que ela não convergiu, os números podem estar errados | [Inferência aproximada](inferencia-aproximada.md#3-amostragem-de-gibbs) |
| Amostragem lógica | [`unbbayes.simulation.montecarlo.sampling`](../../modules/unbbayes.simulation.montecarlo.sampling/pom.xml) | gerar dados a partir de uma rede | [Inferência aproximada](inferencia-aproximada.md#1-simule-casos-com-a-amostragem-lógica) |
| Árvore de junção incremental | [`unbbayes.prs.bn.incrementalJT`](../../modules/unbbayes.prs.bn.incrementalJT/pom.xml) | redes grandes compiladas de novo depois de uma pequena edição, a partir do Java; no editor ela ainda não economiza tempo | [Escolher a árvore de junção incremental](arvore-de-juncao-incremental.md) |
| Explicação mais (e menos) provável | [`unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm`](../../modules/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm/pom.xml) | o estado mais provável de todos os nós juntos | [Encontrar a explicação mais provável](explicacao-mais-provavel.md) |
| Noisy-MAX | [`unbbayes.prs.bn.inference.extension.NoisyMax`](../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/pom.xml) | nós com muitas causas independentes | [Preencher uma tabela com Noisy-MAX](tabela-noisy-max.md) |
| Aprendizagem da estrutura e das tabelas | [`unbbayes.learning`](../../modules/unbbayes.learning/pom.xml) | criar uma rede a partir de dados | [Aprender uma rede a partir de dados](aprendizagem.md) |
| MEBN (monta uma rede bayesiana para a situação e executa a árvore de junção) | [`unbbayes.prs.mebn`](../../modules/unbbayes.prs.mebn/pom.xml) | modelos com entidades e relações | [Um primeiro modelo MEBN e uma consulta](mebn.md) |
