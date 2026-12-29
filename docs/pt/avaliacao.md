# Avaliar uma rede

A janela de avaliação responde à pergunta: *se eu observar estes nós de evidência, com que frequência a rede
classifica corretamente o nó alvo?* Ela também mostra quanto cada nó de evidência contribui. Esta página explica o
que a janela calcula, com o exemplo Asia, e como ler os resultados. O método vem do código em `main`
(`unbbayes.evaluation`).

*In English: [Evaluating a network](../user-guide/evaluation.md).*

<!-- Os números desta página são os mesmos de docs/user-guide/evaluation.md, verificados por
     src/test/java/unbbayes/docs/EvaluationPageTest.java. Se mudar um, mude os dois e o teste. -->

## Abrir a janela

Abra uma rede bayesiana, por exemplo [`examples/bn/net/asia.net`](../../examples/bn/net/asia.net), e, no modo de
edição, clique em **Avaliar rede probabilística**. A parte esquerda da janela vira o painel de avaliação; a rede
fica à direita. **Retornar ao modo de edição** (o único botão da barra do painel) volta.

A avaliação funciona em redes bayesianas. Num diagrama de influência ela avisa que a rede tem nós de decisão ou de
utilidade ([#306](https://github.com/UnBBayes/unbbayes/issues/306)).

## Preparar uma avaliação

A tabela no alto lista todos os nós, com as colunas:

| Coluna | O que informar |
|---|---|
| **Nó** | o nome do nó (não editável) |
| **Alvo** | o nó a classificar. Exatamente um; escolher outro desmarca o primeiro. |
| **Evidência** | os nós que você observaria. Pelo menos um. |
| **Custo** | o custo de observar esse nó de evidência, em qualquer unidade (padrão 100,00). Usado só na coluna **Custo marginal**. |
| **Condição** | opcional: um estado em que o nó está durante toda a avaliação. |

Um nó só pode ser alvo, evidência ou condição: escolher um desmarca os outros na mesma linha.

Depois digite o número de amostras em **Tamanho da amostra:** e clique em **Executar**. Uma barra mostra o
progresso. Se não houver alvo ou evidência, ou se **Tamanho da amostra:** estiver vazio ou não for maior que 0, uma
mensagem **Erro de validação** avisa.

### Exemplo

Na Asia, escolha o alvo `B` (bronquite) e as evidências `X` (raio X), `D` (dispneia) e `S` (fumante), deixe os
custos em 100, digite 100000 em **Tamanho da amostra:** e clique em **Executar**. Leva alguns segundos.

## Ler os resultados

Depois da execução, o painel mostra três resultados.

### Probabilidade de classificação correta

A **Probabilidade de classificação correta:** (PCC) do conjunto de evidências inteiro. No exemplo, o valor exato é
**74,62%**; a janela mostra um valor próximo, por exemplo 74,64% (veja [Tamanho da amostra e erro](#tamanho-da-amostra-e-erro)).

### A tabela de evidências

Uma linha por nó de evidência, ordenada pela **MM (%)**, da maior para a menor. As dicas dos cabeçalhos dão os
nomes completos.

| Coluna | Significado |
|---|---|
| **PCCM (%)** | *PCC marginal*: a PCC de todos os nós de evidência **menos** este |
| **MM (%)** | *Melhoria marginal*: a PCC de todos os nós de evidência menos a PCCM, isto é, o que este nó acrescenta aos outros |
| **PCCI (%)** | *PCC individual*: a PCC deste nó de evidência **sozinho** |
| **Custo** | o custo informado para o nó |
| **Custo marginal** | **Custo** dividido por **PCCI (%)**: o custo por ponto de PCC individual (dica: *Custo marginal individual*) |

Valores exatos do exemplo:

| Nó | PCCM (%) | MM (%) | PCCI (%) | Custo | Custo marginal |
|---|---|---|---|---|---|
| D | 54,55 | 20,07 | 73,02 | 100,00 | 1,3695 |
| S | 73,43 | 1,19 | 54,55 | 100,00 | 1,8333 |
| X | 74,10 | 0,52 | 50,08 | 100,00 | 1,9968 |

A dispneia traz quase toda a informação sobre a bronquite: sem ela a PCC cai de 74,62% para 54,55%. Sozinho, o
raio X (50,08%) mal passa de um palpite entre dois estados (50%). Com custos iguais, um **Custo marginal** menor
significa mais PCC pelo mesmo preço.

### A matriz de confusão

A última tabela é a matriz de confusão do alvo. **As colunas são o estado verdadeiro, as linhas o estado que a rede
atribui**, e cada coluna soma 100%. Valores exatos do exemplo:

| | **yes** (verdadeiro) | **no** (verdadeiro) |
|---|---|---|
| **yes** | 72,08% | 22,84% |
| **no** | 27,92% | 77,16% |

Quando o paciente tem bronquite, a rede dá a `yes`, em média, 72,08% da probabilidade.

## O que a janela calcula

Para um alvo T e um conjunto de evidências E, a matriz de confusão é

```text
CM[i][j] = Σ  P(T = i | E = e) × P(E = e | T = j)
           e
```

em que e percorre todas as combinações de estados dos nós de evidência. Em palavras: sorteie a evidência a partir da
rede quando o estado verdadeiro do alvo é j, calcule a probabilidade do alvo dada essa evidência e tire a média da
probabilidade que ela dá ao estado i. É uma classificação *probabilística*: a média é da probabilidade a posteriori;
a rede não escolhe seu estado mais provável.

A **PCC** é a média da diagonal, `(CM[1][1] + ... + CM[n][n]) / n`, em que n é o número de estados do alvo. Cada
estado verdadeiro conta o mesmo, por mais raro que seja; no exemplo, (72,08% + 77,16%) / 2 = 74,62%.

Desde o UnBBayes 4.53.0, um estado do alvo que não pode acontecer sob as condições (sua probabilidade é 0) não conta:
sua linha e sua coluna são zeros, e a PCC é a média dos outros estados. PCCM, MM e PCCI usam a mesma média.
Desde o UnBBayes 5.0, a janela mostra esses estados abaixo da PCC: **Estados do alvo que não podem acontecer: ...**

A janela calcula uma matriz para o conjunto de evidências inteiro, uma para cada nó de evidência sozinho (PCCI) e
uma para cada conjunto sem um dos nós (PCCM): 2k + 1 matrizes para k nós de evidência, todas da mesma amostra.

### Tamanho da amostra e erro

A janela não calcula as somas de forma exata. Ela sorteia **Tamanho da amostra** casos da rede com ponderação pela
verossimilhança
([`FastLWApproximateEvaluation`](../../src/main/java/unbbayes/evaluation/FastLWApproximateEvaluation.java)): as
combinações de estados das evidências são sorteadas e, para cada uma, a probabilidade a posteriori do alvo é
calculada de forma exata com a árvore de junção (#61, #68). Por isso os resultados mudam um pouco de uma execução
para outra, e a estimativa não tem o viés de reusar a amostra.

O campo **Erro:** é o **erro padrão** estimado da PCC, calculado a partir da dispersão das probabilidades sorteadas.
A PCC exata fica a menos de dois erros padrão da PCC da janela em cerca de 95% das vezes. No exemplo, 100.000
amostras dão um erro de cerca de 8E-4 (0,08 ponto percentual); 1.000 amostras, cerca de dez vezes mais. Aumente a
amostra até o erro ficar pequeno perto das diferenças que importam para você. Se um estado do alvo que pode acontecer nunca for
sorteado, sua coluna na matriz de confusão fica zerada, o erro é `NaN` e a janela mostra **Nunca amostrados: ...**:
aumente o tamanho da amostra.

### Condições

Uma **Condição** coloca um achado nesse nó antes do sorteio: os casos são sorteados dado esse achado, e cada matriz
é a da rede dado esse achado.

## Problemas conhecidos

- A avaliação funciona só em redes bayesianas: numa rede com nós de decisão ou de utilidade, a janela avisa
  ([#306](https://github.com/UnBBayes/unbbayes/issues/306)).

## Em Java

O pacote [`unbbayes.evaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java) tem o estimador da janela e
um **exato**, `ExactEvaluation`, que a janela não oferece. Ele enumera todas as combinações de estados do alvo e das
evidências, então só é prático para conjuntos pequenos de evidências:

```java
ExactEvaluation evaluation = new ExactEvaluation();
evaluation.evaluate(net, Arrays.asList("B"), Arrays.asList("X", "D", "S"), false);
float pcc = evaluation.getEvidenceSetPCC();                 // 0.7462
float[][] cm = evaluation.getEvidenceSetCM();               // cm[atribuído][verdadeiro]
for (EvidenceEvaluation row : evaluation.getBestMarginalImprovement()) {
    row.setCost(100f);
    // row.getMarginalPCC(), getMarginalImprovement(), getIndividualPCC(), getMarginalCost()
}
```

`net` é uma `ProbabilisticNetwork` compilada (veja [Usar o UnBBayes como biblioteca Java](biblioteca-java.md)). O
teste [`EvaluationPageTest`](../../src/test/java/unbbayes/docs/EvaluationPageTest.java) roda este código e confere os
números desta página.

## Onde isto está no código

| Parte | Classe |
|---|---|
| O painel | [`EvaluationPane`](../../src/main/java/unbbayes/evaluation/gui/EvaluationPane.java) |
| Execução, validação, condições | [`EvaluationController`](../../src/main/java/unbbayes/evaluation/controller/EvaluationController.java) |
| PCC, PCCM, PCCI, MM, ordenação | [`AEvaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java), [`EvidenceEvaluation`](../../src/main/java/unbbayes/evaluation/EvidenceEvaluation.java) |
| O estimador que a janela usa | [`FastLWApproximateEvaluation`](../../src/main/java/unbbayes/evaluation/FastLWApproximateEvaluation.java) |
| Avaliação exata | [`ExactEvaluation`](../../src/main/java/unbbayes/evaluation/ExactEvaluation.java) |
