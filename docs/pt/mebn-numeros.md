# Números em um modelo MEBN

A partir do MEBN 1.26.0, um nó residente pode ser um **número**, como uma temperatura, uma idade ou uma quantia. Você escreve como o
número se distribui, informa o que foi medido e recebe uma média. Para isso, o MEBN precisa do Core 4.53.0 ou mais novo.

*In English: [Numbers in a MEBN model](../user-guide/mebn-numbers.md).*

<!-- tutorial-test: unbbayes.docs.MebnNumbersPageTest -->

!!! success "Verificado por um teste"
    Todos os scripts e todas as respostas desta página são recalculados a cada build por
    [`MebnNumbersPageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/MebnNumbersPageTest.java).

Para experimentar, siga [o passo 10 do tutorial de MEBN](mebn.md#10-pergunte-sobre-um-número). Esta página usa o mesmo exemplo: uma sala
de servidores tem um ar-condicionado que pode estar quebrado, e sensores que medem a temperatura com um pequeno erro.

| Nó | O que é | Depende de |
|---|---|---|
| `Cooling(r)` | o ar-condicionado: `works` (funciona) ou `broken` (quebrado) | |
| `Temperature(r)` | um número: a temperatura da sala *r*, em °C | `Cooling(r)` |
| `Reading(s)` | um número: o que o sensor *s* mostra, em °C | `Temperature` da sala onde *s* está |
| `Alarm(r)` | verdadeiro ou falso | `Reading` de todos os sensores da sala *r* |

Ele está na pasta do plug-in MEBN, em `examples/mebn/ServerRoom/`.

**Você não precisa agrupar os valores.** O UnBBayes divide o número em passos de cálculo quando monta a rede de uma pergunta.
[Nós numéricos](nos-numericos.md) explica os passos, as formas e as respostas; são os mesmos de uma rede comum.

## O tipo de um número

| Parte | Exemplo | Obrigatória? |
|---|---|---|
| Tipo | `Real` para qualquer número, `Int` para números inteiros | sim |
| Menor e maior valor | `Real[-50..150]`, `Int[0..inf]` | não |
| Unidade | °C | não |
| Número de passos | 64 | não: 32 |
| Extremos de passos que você quer | 25, 30 | não |

Um número não tem estados no modelo.

**Para transformar um nó em número,** clique nele no editor. Na página dos estados, clique no botão com a pequena curva, **Um número**.
Preencha o que você sabe e clique em **Transformar em número**. Se o nó tiver estados ou evidências que sumiriam, uma pergunta diz antes quais
são. A tabela fica como está, então escreva-a de novo para um número. A mesma página muda o número depois, com **Mudar**. Os extremos de
passos não têm campo ali: ficam como o arquivo ou [um programa](#em-um-programa) os definiu.

## A tabela de um número

É um script em [LPD 2](lpd2.md). A primeira palavra dele é `lpd2`, e os números usam ponto decimal.

**Uma forma para cada caso.** Uma sala com o ar-condicionado quebrado é mais quente:

```lpd
lpd2                      // Temperature(r)
case {
  Cooling(r) = works -> normal(mean: 22, sd: 2);
  else -> normal(mean: 30, sd: 3)
}
```

**Uma forma que acompanha outro número.** Um sensor mostra a temperatura da sala dele, com erro de cerca de 2 °C:

```lpd
lpd2                      // Reading(s)
truncate(normal(mean: mean { r : Temperature(r) }, sd: 2), -50, 150)
```

- **`truncate`** corta uma forma em dois limites. `Reading` tem o tipo `Real[-50..150]`, e uma distribuição normal não tem fim. Sem
  `truncate`, uma mensagem pede que você o escreva.
- **`mean { r : … }` é necessário mesmo que um sensor esteja em uma só sala.** O script não sabe disso: *r* não é um argumento de
  `Reading(s)` e poderia ser várias salas. A média de uma sala só é a temperatura dela.

**Uma probabilidade para cada intervalo,** quando você não tem uma forma:

```lpd
lpd2                      // Age(p)
bins { 0..18: 0.2, 18..65: 0.6, 65..inf: 0.2 }
```

Nada se sabe dentro de um intervalo desses. Por isso, outras tabelas podem comparar `Age` com 18 ou 65, mas não com 40, e não podem usar o
valor dele em uma fórmula.

| Você escreve | O que é |
|---|---|
| `normal(mean: 22, sd: 2)` | a curva em forma de sino: média 22, desvio padrão 2 |
| `uniform(low: 10, high: 20)` | todos os valores de 10 a 20 são igualmente prováveis |
| `truncate(…, -50, 150)` | outra forma, cortada em dois limites |
| `bins { 0..18: 0.2, … }` | uma probabilidade para cada intervalo |

Para um tipo com números inteiros, use `uniform` ou `bins`: `normal` dá números com decimais.

## Uma tabela que lê um número

**Ela compara o número com um limite.** O alarme dispara se um sensor mostra mais de 30 °C:

```lpd
lpd2                      // Alarm(r)
case {
  any { s : Reading(s) > 30 } -> true;
  else -> false
}
```

**Ela usa o valor em uma fórmula.** Quanto mais quente a sala, mais provável é a fumaça:

```lpd
lpd2                      // Smoke(r)
bernoulli(logistic(0.5 * Temperature(r) - 18))
```

**Ela usa um conjunto de números.** Este aviso acende se a média das leituras passa de 25 °C:

```lpd
lpd2                      // Warm(r)
case {
  mean { s : Reading(s) } > 25 -> true;
  else -> false
}
```

`sum`, `min` e `max` funcionam do mesmo jeito. O número pode estar no mesmo MFrag ou, como nó de entrada, em outro.

**`Reading(s) = 30` é recusado para um `Real`,** porque um número com decimais nunca é exatamente 30. Escreva `Reading(s) > 30`, ou use dois
limites.

## Evidências

Uma evidência é **um número**, na unidade do nó: `28.4`. O MEBN calcula com o próprio valor, não com o passo em volta dele.
Por isso, muitas leituras não custam nada.

Em um arquivo de base de conhecimento (`.plm`), é um número comum:

```text
(ASSERT (= (READING S1) 28.4))
```

| Você informa | O que acontece |
|---|---|
| Um número fora do tipo, como 200 para `Reading` | É recusado. Em um arquivo, a linha fica de fora e aparece em uma lista com o motivo |
| **Um intervalo**, como *de 28 a 30* | **Ainda não é possível** ([#4150](https://github.com/UnBBayes/unbbayes/issues/4150)). Crie um nó que compare o número com os limites e informe a evidência nele |
| Probabilidades em vez de um valor | É recusado para um número. Use um nó para a medição, como `Reading` aqui |
| Evidências que não podem ser verdade juntas | A pergunta para com uma mensagem, qualquer que seja ela (veja abaixo) |

**Todas as suas evidências são conferidas em conjunto.** Se elas não podem ser todas verdadeiras, toda pergunta para com uma
mensagem, também uma que não depende delas. Por exemplo, S3 mostra 31 °C, e você também informa que `Alarm(R1)` é falso. O alarme só depende
das leituras, então as duas não podem ser verdade, e uma pergunta por `Cooling(R1)` também para com a mensagem. Se conferir todas as evidências
for um cálculo grande demais, a pergunta é respondida e um aviso diz que elas não foram conferidas em conjunto. Só o
algoritmo padrão as confere; com outro, a pergunta é respondida com esse aviso.

Só a base de conhecimento PowerLoom, a usual, guarda números. As dos plug-ins de PR-OWL 2 e a de triplas ainda não guardam.

## A resposta

A sala R1 tem três sensores. S1 mostra 28,4 °C e S2 mostra 27,1 °C. Depois, S3 mostra 29,3 °C:

| Pergunta | Sem S3 | Com S3 | Rótulo |
|---|---|---|---|
| O ar-condicionado está quebrado? | 50,4 % | 72,7 % | aproximada |
| `Temperature(R1)`, média | 27,0 °C | 28,0 °C | aproximada |
| `Temperature(R1)`, 9 de 10 casos | 24,4 a 29,9 °C | 25,7 a 30,1 °C | aproximada |

Sem nenhuma leitura, o ar-condicionado está quebrado com 10 %, e a média é 22,8 °C.

**Cada resposta em um modelo com números é *exata* ou *aproximada*,** e diz por quê. Aqui ela é aproximada porque `Reading` usa o valor de
`Temperature`, e ninguém o observou. [Respostas exatas e aproximadas](nos-numericos.md#respostas-exatas-e-aproximadas) diz mais.
Os valores certos aqui são 50,6 % e 73,3 %, calculados sem o UnBBayes.

### Quando uma resposta precisa de mais passos

**Medições precisas longe do esperado precisam de mais passos.** Imagine um modelo em que o ar-condicionado quebra menos (5 %), a sala fica
mais quente quando ele quebra (32 °C, desvio padrão 4) e os sensores erram cerca de 1 °C. Dois deles mostram 29,5 °C e 30,2 °C:

| Passos de `Temperature` | O ar-condicionado está quebrado | Média |
|---|---|---|
| 32 | 48,1 % | 27,9 °C |
| 64 | 79,7 % | 29,0 °C |
| 128 | 95,6 % | 29,9 °C |
| **A resposta certa** | **95,7 %** | **29,9 °C** |

As duas primeiras estão longe do certo. Com poucos passos perto de 30 °C, um só deles fica com quase toda a probabilidade. A resposta sobre
`Temperature` traz então um aviso de **passo largo**; a resposta sobre `Cooling` traz só o rótulo. O aviso pode continuar quando a resposta é
boa: aqui ele ainda aparece com 128 passos.

**Por isso, pergunte de novo com o dobro de passos.** Se a resposta mudar, use mais. É por isso que o exemplo tem 64.

O máximo é 1000 passos. No editor, digite `1000`, sem ponto nem vírgula.

## Quando uma pergunta para

Uma tabela pode ficar grande demais. O MEBN então para antes de calcular, e a mensagem diz o tamanho da tabela e o que ajuda. Ele nunca
diminui os passos sem avisar. Ele só indica um número de passos quando espera que esse número também caiba na memória, por isso às
vezes não indica nenhum: observar alguns dos números continua ajudando. Só contam os números que **ninguém observou**
([#4158](https://github.com/UnBBayes/unbbayes/issues/4158) trata da última linha):

| O quê | Quanto cabe | O que ajuda |
|---|---|---|
| Uma fórmula com os valores de vários números, como um `mean` sobre sensores | três, com 32 passos cada | observar um, ou usar menos passos |
| Um número atrás de [uma ligação que ninguém sabe](mebn-ligacoes-desconhecidas.md), usado em uma fórmula | três candidatos, com 32 passos cada | uma evidência da ligação |
| Comparações com vários números, como em `Alarm` | cerca de 20 | observar alguns |

## Arquivos e versões

- **O `.ubf` guarda tudo.** O MEBN 1.25.0 e os mais antigos recusam o arquivo de um modelo com número e nunca o leem errado. Um modelo sem
  números é salvo como antes.
- **Abra o arquivo `.ubf`, não o `.owl` ao lado dele.** Só o `.owl` não tem o tipo; uma mensagem diz quais são os nós.
- **Uma resposta salva recebe os números observados de novo.** *Salvar ssbn gerada* salva a rede de uma resposta como uma rede comum, que não tem
  achados. Cada número observado tem a sua própria tabela nela, então o arquivo responde certo com qualquer um deles inserido
  ([#4212](https://github.com/UnBBayes/unbbayes/issues/4212)). A exceção: se nós abaixo de um número foram calculados com o valor dele, ou se os
  números discordam demais para duas tabelas guardarem, o arquivo só está certo com eles inseridos. Então uma mensagem avisa e diz quais são.
- **O PR-OWL 2 ainda não guarda números.** A gravação para antes de escrever qualquer coisa.
- **Só o *Algoritmo Padrão* responde perguntas sobre um modelo assim.** O Noisy-MAX, a amostragem de Gibbs e os outros recusam e dizem qual
  é o nó.

## Em um programa

O `HeadlessMebn` recebe o número como texto e dá a média, a faixa e o rótulo. O resto do programa está em
[Consultas sem janela em poucas linhas](mebn-api.md#consultas-sem-janela-em-poucas-linhas).

```java
HeadlessMebn.Finding reading = new HeadlessMebn.Finding("Reading", new String[] {"S3"}, "29.3");
HeadlessMebn.Question question = new HeadlessMebn.Question("Temperature", "R1");
HeadlessMebn.Answer answer = HeadlessMebn.query(model, Arrays.asList(reading), Arrays.asList(question))
        .getAnswers().get(0);
System.out.println(answer.getAverage());                    // 28.0095…
System.out.println(Arrays.toString(answer.getNineOfTen())); // os dois extremos de 9 de 10 casos
System.out.println(answer.getLabel() + ": " + answer.getLabelReason());
```

`getWideStep()` dá o passo largo, ou null se não há nenhum.

## O que ainda não é possível

- Uma evidência que é um intervalo ([#4150](https://github.com/UnBBayes/unbbayes/issues/4150)).
- Um número em um nó de contexto, como *só sensores acima de 30 °C*.
- Um número fixado pelos pais, como `2 * Load(r)`. Escreva a fórmula na tabela que o usa.
- Um nó de decisão ou de utilidade que depende de um número.
- Mudar um número no editor MEBN 2.0, que é uma prévia. Ele mostra e mantém o tipo
  ([#4151](https://github.com/UnBBayes/unbbayes/issues/4151)).

## Próximos passos

- [Pergunte sobre um número](mebn.md#10-pergunte-sobre-um-número): o exemplo na janela.
- [Tabelas MEBN em LPD 2](lpd2.md): a linguagem dos scripts.
- [A nota de projeto](../research/design/mebn-numeric-nodes.md) (em inglês): as regras e as medições por trás delas.
