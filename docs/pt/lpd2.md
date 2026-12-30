# Tabelas MEBN em LPD 2: conte e compare os pais

A tabela de probabilidades de um nó residente é um script, chamado **LPD** (distribuição de probabilidade local). A partir do MEBN
1.25.0, você pode escrevê-lo em **LPD 2**, uma nova versão da linguagem. Ela conta pais, compara contagens e diz exatamente de qual
pai se trata.

*In English: [MEBN tables in LPD 2: count and compare the parents](../user-guide/lpd2.md).*

<!-- tutorial-test: unbbayes.docs.Lpd2PageTest -->

!!! success "Verificado por um teste"
    Todos os scripts desta página são compilados para o modelo de exemplo a cada build, por
    [`Lpd2PageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/Lpd2PageTest.java).

**Seus scripts antigos não mudam.** Um script só está em LPD 2 se a primeira palavra dele é `lpd2`. Todos os outros mantêm o
significado, e um modelo pode ter os dois.

Para experimentar, siga o [passo 9 do tutorial de MEBN](mebn.md#9-conte-os-pais-em-uma-tabela). Os exemplos daqui são do mesmo nó,
**DangerToSelf(s, t)**: quanto perigo a nossa nave *s* corre no tempo *t*. Os estados dele são `Un` (inaceitável), `Hi` (alto),
`Medium` (médio) e `Low` (baixo). Os pais são **HarmPotential(st, t)** e **OperatorSpecies(st)** de cada outra nave *st*.

## Um primeiro script

```lpd
lpd2
// Duas ou mais naves que podem nos causar dano são piores do que uma.
let harmful = count { st : HarmPotential(st, t) };
case {
  harmful >= 2 -> { Un: 0.8, Hi: 0.2 };
  harmful = 1 -> { Un: 0.3, Hi: 0.3, rest };
  else -> Low
}
```

- **`let`** dá um nome a um número e termina com `;`.
- **`count { st : … }`** é o número de naves para as quais a condição é verdadeira.
- **`case`** testa as condições de cima para baixo e usa a primeira que é verdadeira. O `else` é obrigatório.
- **`{ Un: 0.8, … }`** dá as probabilidades. Um estado que você não escreve recebe 0.
- **`rest`** dá o que sobra aos outros estados, em partes iguais. Aqui, `Medium` e `Low` recebem 0.2 cada um.
- **`Low`** sozinho significa que `Low` tem probabilidade 1.
- **`//`** começa um comentário.

Para escrevê-lo, clique em **Editar Tabela** no painel do nó residente:

![O editor de tabelas de DangerToSelf com o script em LPD 2: os nós à esquerda, o script à direita, e Salvar, Compilar e Fechar embaixo](../assets/tutorials/mebn-lpd2-pt/light/01-script.png#only-light)
![O editor de tabelas de DangerToSelf com o script em LPD 2: os nós à esquerda, o script à direita, e Salvar, Compilar e Fechar embaixo](../assets/tutorials/mebn-lpd2-pt/dark/01-script.png#only-dark)

**Compilar** verifica o script. Se houver um erro, a mensagem dá a linha e a coluna, e o erro fica selecionado no script. Aqui,
`HarmPotential` está escrito errado, e por isso a mensagem também lista os pais que você pode usar:

![A mensagem "Erros no script: 1": linha 3, coluna 28, 'HarmPotentail' não é um pai de 'DangerToSelf' nem uma função; HarmPotentail está selecionado no script](../assets/tutorials/mebn-lpd2-pt/light/02-error.png#only-light)
![A mensagem "Erros no script: 1": linha 3, coluna 28, 'HarmPotentail' não é um pai de 'DangerToSelf' nem uma função; HarmPotentail está selecionado no script](../assets/tutorials/mebn-lpd2-pt/dark/02-error.png#only-dark)

## Condições

| Você escreve | É verdadeira quando |
|---|---|
| `any { st : C }` | C é verdadeira para pelo menos uma nave |
| `all { st : C }` | C é verdadeira para todas as naves |
| `any { st where D : C }` | C é verdadeira para pelo menos uma das naves para as quais D é verdadeira |
| `count { st : C } >= 2` | C é verdadeira para duas naves ou mais |
| `any { st }` | alguma nave tem um pai na rede |
| `not C`, `C and D`, `C or D` | não C, C e D, C ou D; use parênteses quando misturar `and` e `or` |

Uma condição compara com `=`, `!=`, `<`, `<=`, `>` ou `>=`. Um pai é escrito com os seus argumentos, como em
`OperatorSpecies(st) = Klingon`. Para um pai que é verdadeiro ou falso, basta o nome: `HarmPotential(st, t)`.

Aqui, as duas condições falam da mesma nave, porque estão no mesmo conjunto:

```lpd
lpd2
case {
  any { st : OperatorSpecies(st) = Klingon and HarmPotential(st, t) } -> { Un: 0.6, Hi: 0.4 };
  any { st } and all { st : OperatorSpecies(st) = Friend } -> Low;
  else -> { rest }
}
```

**`all` também é verdadeira quando não há nada para verificar.** Sem `any { st }`, a segunda linha também seria verdadeira sem
nenhuma nave. Quando isso acontece, uma mensagem avisa junto com a resposta.

### Duas coisas ao mesmo tempo: um voo e a sua tripulação

Um conjunto pode ter duas variáveis. Digamos que um nó **Busy(a)**, sobre um aeroporto, tem os pais **Loaded(f)** (carregado) dos voos e
**Senior(c)** (experiente) das tripulações, e que o MFrag dele tem as condições `a = Goal(f)` (destino) e `c = Team(f)` (equipe).

**A partir do MEBN 2.0, só contam os voos e as tripulações que andam juntos.** As condições do MFrag dizem qual é a tripulação de cada voo:

| Condição | É verdadeira se |
|---|---|
| `any { f, c : Loaded(f) and Senior(c) }` | um voo carregado tem uma tripulação experiente |
| `any { f : Loaded(f) and any { c : Senior(c) } }` | o mesmo: um conjunto dentro de outro só usa o que combina com o de fora |
| `any { f : Loaded(f) } and any { c : Senior(c) }` | algum voo está carregado e alguma tripulação é experiente, talvez a de outro voo |
| `any { f, x in Crew : Loaded(f) and Senior(x) }` | o mesmo que a linha acima: `x` é uma variável nova, e nenhuma condição fala dela |

- **Antes do MEBN 2.0,** as duas primeiras linhas combinavam cada voo com cada tripulação e, por isso, significavam o mesmo que as duas
  últimas. A resposta de um modelo com um script assim pode mudar. Para manter o significado antigo, escreva como na terceira ou na quarta linha.
- **A linguagem antiga muda do mesmo jeito:** `if any f.c have ( … )` e `CARDINALITY(f.c)`.
- **Um conjunto com uma só variável conta cada entidade uma vez:** a tripulação de dois voos é uma só em `count { c : Senior(c) }`. Em
  `count { f, c : Senior(c) }`, ela conta duas vezes, uma com cada voo.
- **Um `let` é calculado onde ele está.** `let n = count { c : Senior(c) };` conta todas as tripulações, mesmo quando um conjunto de voos
  usa `n`. Para contar as tripulações de cada voo, escreva o `count` dentro do conjunto.
- **Se nenhum pai tem uma variável do conjunto,** o conjunto está sempre vazio, e **Compilar** avisa. Só com Senior(c) como pai,
  `any { f, c : Senior(c) }` nunca é verdadeira. Tire o `f`.

## Números

Use `+`, `-`, `*`, `/`, parênteses e estas funções: `min`, `max`, `abs`, `exp`, `log`, `sqrt`, `logistic` e `probit`.
`parent_count` é o número de pais que o nó tem na rede.

```lpd
lpd2
let n = count { st : OperatorSpecies(st) = Cardassian and HarmPotential(st, t) };
let un = 0.9 + min(0.1, 0.025 * n);
case {
  n >= 1 -> { Un: un, Hi: (1 - un) * 0.8, Medium: (1 - un) * 0.2 };
  else -> { Un: 0.1, rest }
}
```

**Os números precisam somar 1.** Se não somam, há um erro com a linha e a soma. Escreva `normalize` antes da linha de
probabilidades quando quiser que o UnBBayes as divida pela soma:

```lpd
lpd2
normalize { Un: 1, Hi: 2, Medium: 3, Low: 4 }
```

## Quando algo não está lá

O UnBBayes constrói uma rede para cada pergunta. Por isso, um pai ou uma entidade pode faltar em uma pergunta e estar presente na
seguinte.

| O que falta | O que acontece |
|---|---|
| Um pai que um conjunto cita, para uma nave | O conjunto deixa essa nave de fora, e uma mensagem diz qual é |
| Um pai que uma condição fora de um conjunto cita, como `Alert(s)` | A condição não é verdadeira, nem com `not` ou `or`, e há uma mensagem |
| Um pai de que um número precisa | A pergunta para com um erro, a não ser que uma condição sobre esse pai venha antes |
| Uma entidade em uma condição, como em `Location(s) = L1` | Nada é igual a ela, e há uma mensagem |
| Uma entidade que recebe uma probabilidade | A pergunta para com um erro |

O editor avisa sobre uma entidade desconhecida quando você clica em **Compilar** e sugere um nome parecido. Você pode escrever o
script primeiro e carregar a base de conhecimento depois.

Uma rede pode ter centenas de nós com o mesmo script. Uma mensagem sobre a mesma linha dele aparece só uma vez, com os nomes dos
primeiros nós e quantos mais há. As mensagens sobre uma entidade desconhecida vêm primeiro.

## A partir da linguagem antiga

| Antiga | LPD 2 |
|---|---|
| `if any st have ( OperatorSpecies = Klingon )` | `any { st : OperatorSpecies(st) = Klingon }` em um `case` |
| `~`, `&`, `\|` | `not`, `and`, `or` |
| `[ Un = .9, Hi = .1 ]` | `{ Un: 0.9, Hi: 0.1 }` |
| `CARDINALITY(st)` | `count { … }` com a condição escrita dentro |
| Os estados que você não escreve dividem o que sobra | Eles recebem 0, a não ser que você escreva `rest` |
| Números que somam mais de 1 são reduzidos sem mensagem; uma soma menor que 1 é um erro | Os dois casos são erros, a não ser que você escreva `normalize` |
| `if all` sem nada para verificar é falsa | `all` é verdadeira, e há uma mensagem |

### Um pai duas vezes numa condição

Na linguagem antiga, uma condição lê um pai pelo nome, sem dizer qual deles. Um nó pode ter o mesmo pai duas vezes, por exemplo de dois
nós de entrada, `T(s, x)` e `T(t, x)`, sobre um só *x*. **A partir do MEBN 2.0, dentro de uma condição um nome é sempre um e o mesmo
pai,** e a condição é verificada uma vez para cada um:

| `if any x have (…)` | Os pais | Resultado |
|---|---|---|
| `T = a \| T = b` | dois `T`, ambos `a` | verdadeiro, `CARDINALITY(x)` é 2 |
| `T = a & T = b` | dois `T`, um `b` e outro `a` | falso: nenhum pai é os dois |
| `T = a & U = c` | dois `T`, `a` e `b`; um `U`, `c` | verdadeiro, `CARDINALITY(x)` é 1 |

Antes do MEBN 2.0, os dois `T` podiam entrar juntos numa mesma combinação: o `&` podia ser verdadeiro sem que nenhum pai o tornasse
verdadeiro, e o `CARDINALITY` podia ficar grande demais.

Se **dois pais diferentes** aparecem duas vezes cada um, como `T` e `U` a partir de `T(s, x)`, `T(t, x)`, `U(s, x)` e `U(t, x)`, nada diz
qual `T` vai com qual `U`. A pergunta para com uma mensagem que nomeia os dois. Escreva essa tabela em LPD 2, que nomeia um pai com os
seus argumentos, como em `any { x : T(s, x) = a and U(s, x) = c }`.

### Traduza os seus scripts

O UnBBayes pode traduzir os scripts antigos de um modelo para você. Ele responde às suas perguntas com os scripts antigos e os novos e
compara as tabelas. Um script cuja tabela mudaria fica como está, e o relatório diz por quê. O arquivo do seu modelo não muda: a
tradução vai para um arquivo novo, e nenhum arquivo que já existe é sobrescrito.

1. Escreva as perguntas em um arquivo `call.json`, como para a [linha de comando](mebn-api.md#consultas-sem-janela-em-poucas-linhas):

    ```json
    {"queries": [{"node": "DangerToSelf", "arguments": ["ST4", "T0"]}]}
    ```

2. Execute isto com os jars do UnBBayes e do plug-in MEBN:

    ```bash
    java -cp "<jars do núcleo e do MEBN>" unbbayes.prs.mebn.ssbn.HeadlessMebnCli --model model.ubf --kb facts.plm --input call.json --to-lpd2 model-lpd2.ubf
    ```

    Deixe `--kb facts.plm` de fora se o modelo não tem um arquivo de base de conhecimento.

3. Leia o relatório. Ele tem cada script com:
    - `translated`: se o arquivo novo tem o script em LPD 2. Se não tem, `reason` diz por quê. Se o motivo é um erro do script
      traduzido, esse script vem logo depois.
    - `tablesCompared`: quantas das tabelas dele ficaram iguais. Com 0, nenhuma das suas perguntas precisou do script, então nada foi
      comparado. Faça mais perguntas.
    - `warnings`: o que você deve olhar.

**Um aviso diz que uma condição pode dar uma resposta diferente** quando um pai não está na rede. A linguagem antiga toma só essa
comparação como falsa, e o resto da condição ainda decide. Em LPD 2, a condição inteira é falsa. Isso só importa com `~`, ou com `|`
entre pais diferentes.

A classe Java `Lpd2Translator` traduz um só script.

## O que ainda não é possível

- `noisy_or` e `noisy_max`, para causas que agem de forma independente.
- `mode` sobre um conjunto.
- Antes do MEBN 1.26.0: `sum`, `mean`, `min` e `max` sobre um conjunto (`min(a, b)` e `max(a, b)` funcionam), e distribuições com nome, como `bernoulli`.
- Uma tabela em LPD 2 para um nó com a opção que limita o número de pais ou para um nó de utilidade.
- Tabelas menores para muitos pais: uma [cadeia de contagem](mebn.md#6-outro-algoritmo-de-ssbn-amostragem-de-gibbs) precisa de um script na linguagem antiga.

**Compilar** diz qual parte ainda não é possível e onde ela está.

## Próximos passos

- [Um primeiro modelo MEBN e uma consulta](mebn.md): o tutorial, com uma tabela em LPD 2 no passo 9.
- [Números em um modelo MEBN](mebn-numeros.md): tabelas de uma temperatura ou de uma idade, e tabelas que leem uma.
- [O projeto da LPD 2](../design/lpd2.md#part-b-the-language) (em inglês): a gramática completa e as razões dela.
- [LPD script](../wiki/unbbayes-mebn-lpd-script.md) (em inglês): a linguagem antiga.
