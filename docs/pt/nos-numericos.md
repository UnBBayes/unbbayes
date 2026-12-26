# Nós numéricos: um nó cujos valores são números

Uma temperatura, um preço ou um número de dias não tem estados: tem um valor. Um **nó numérico** guarda esse valor e diz como ele se
distribui. A partir do Core 4.53.0, uma rede pode ter nós numéricos ao lado dos comuns.

*In English: [Numeric nodes: a node whose values are numbers](../user-guide/numeric-nodes.md).*

Para experimentar, [monte uma rede com um número](nos-numericos-na-janela.md) na janela, ou
[pergunte sobre um número com a API](nos-numericos-api.md). A maioria dos exemplos daqui usa o modelo da segunda página: um forno que
pode estar com defeito, a temperatura dele, um alarme e um detector de fumaça.

## O que é um nó numérico

Ele tem três partes:

| Parte | O que diz | Exemplo |
|---|---|---|
| Tipo | Números reais ou inteiros, talvez com um intervalo e uma unidade | `Real`, `Int[0..10]`, `Real[0..200]` |
| Distribuição | Quão prováveis são os valores, para cada combinação dos pais | `normal(60, 5)`: média 60, desvio padrão 5 |
| Passos de cálculo | Os intervalos com que o UnBBayes calcula | de 52,5 a 53,6 |

O tipo e a distribuição são o seu modelo. Os passos são só a forma de calcular a resposta.

A distribuição pode depender dos pais. Um forno com defeito (`Faulty`) é mais quente:

```text
case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }
```

**As distribuições da primeira versão** são `normal(mean, sd)`, `uniform(low, high)`, `truncate(…, low, high)`, que corta outra
distribuição em dois limites, e `bins { … }`, em que você escreve uma probabilidade para cada intervalo. No texto, os números usam
ponto decimal.

**Um nó com estados pode depender de um número** de três formas:

- **Ele compara o número com um limite:** `case { Temperature >= 80 -> true; else -> false }`.
- **Ele usa o valor numa fórmula:** `bernoulli(logistic(0.2 * Temperature - 18))`. Quanto mais quente, mais provável é a fumaça.
- **Ele tem uma tabela que você preenche,** com uma coluna para cada passo.

## Quando usar

- **Use um nó numérico** quando você conhece uma distribuição, quando observa o próprio valor, ou quando quer uma média ou uma chance
  como *100 ou mais*.
- **Use um nó com estados** quando só alguns grupos importam, como *baixo* e *alto*, ou quando tudo o que você tem é uma tabela para
  eles.

## Na janela da rede

[Montar uma rede com um número](nos-numericos-na-janela.md) mostra estes passos num exemplo, uma máquina com a sua carga e a sua
temperatura.

### Fazer de um nó um número

Selecione um nó de probabilidade e escolha **Valores: Um número**, ao lado do nome. A aba **Distribuição** toma o lugar de **Tabela**. O
nó funciona na hora: de 0 a 100, normal, média 50, desvio padrão 20.

| Campo | O que significa |
|---|---|
| **Mínimo**, **Máximo** | Os extremos da escala. Nenhum valor fica fora deles. Deixe vazio se não houver limite |
| **Unidade** | Aparece ao lado dos valores, como °C |
| **Só números inteiros** | Para contagens. *Normal* dá números com decimais, por isso não dá para escolher os dois: escolha antes *Uniforme* |
| **Forma** | *Normal*, com **Média** e **Desvio** (o desvio padrão), ou *Uniforme*, com **De** e **Até** |

- **Um campo passa a valer quando você sai dele** ou tecla **Enter**. **Desfazer** volta a mudança.
- **A média pode mudar.** Se um extremo da escala corta uma parte visível, a linha de cima dá a média que resulta. Com 10 e desvio padrão
  20, de 0 a 100: *Mantida entre 0 e 100, a média passa a ser 20,2*.
- **De estados para número, ou o contrário,** o UnBBayes pergunta antes se números que você digitou iriam embora, e diz quais.

### Uma linha para cada caso

Quando um número depende de outros nós, **Adicionar um caso** dá a ele mais uma linha.

- **Vale a primeira linha que combina.** **Senão** é sempre a última. Arraste uma linha para movê-la, ou aperte **Alt** com uma seta.
- **Quando** guarda a condição. Para um nó com estados: *é* ou *não é*. Para um número: *abaixo de*, *de … para cima* ou *entre*.
  **Adicionar uma condição** junta mais uma com *e*.
- ***Entre 20 e 50* inclui o 20 e deixa o 50 de fora.** Por isso, para os números inteiros 3, 4 e 5, escreva *entre 3 e 6*.
- **Vale para** conta os casos, que são as combinações dos estados acima. *Parte de 3 casos* quer dizer que uma condição sobre um número
  decide dentro deles. *Nunca usada* quer dizer que as linhas de cima ficam com tudo.

A figura tem uma curva para cada linha, até quatro.

!!! failure "Lacuna: espera a parte E1 de #2804"
    *Mostrar os … casos*: todas as combinações numa tabela.

### Uma fórmula

**Média**, **Desvio**, **De** e **Até** aceitam um número ou uma fórmula, como `40 + 0.5 * Carga`.

- **Ela usa os nomes dos números acima,** como estão em **Nome**. Enquanto você digita, uma lista os oferece. Um nó com estados não pode
  estar numa fórmula: use-o em **Quando**.
- **O sinal decimal é um ponto** em qualquer idioma. Um número sozinho pode ter vírgula.
- **A figura** mostra uma fórmula na média dos nós que ela usa, e diz que valor é esse.

### Como texto

**Como texto** mostra a distribuição na linguagem desta página e dos arquivos; **Como linhas** volta. O texto passa a valer quando você
sai dele, ou com **Ctrl+Enter** (**⌘+Enter** no Mac).

- **Um texto pode dizer mais do que as linhas,** por exemplo `or`:
  `case { Defeito = sim or Carga < 20 -> normal(95, 10); else -> normal(40 + 0.5 * Carga, 5) }`. *Como linhas* fica então cinza, e uma
  frase diz por quê.
- **A escala vale aqui também.** Numa escala de 0 a 200, o UnBBayes escreve `normal(95, 10)` como
  `truncate(normal(mean: 95, sd: 10), 0, 200)`.
- **Comentários somem,** porque o arquivo não os guarda.

### Quando algo está errado

- **O que você digitou fica,** com um contorno, e a linha de cima diz o que está errado. Se der para saber o que você quis dizer, um botão
  corrige, como **Usar Carga**.
- **A rede mantém os últimos números que estavam certos.** *Compilar* não calcula enquanto você não corrigir o texto: leva você até ele.
- **Se um nó ou um estado acima some,** as linhas que o usam ficam, marcadas, com **Remover esta linha**. A rede continua sem elas. Se
  *Senão* ou um texto o usa, o nó fica com os números iniciais da escala até você corrigir.

!!! failure "Lacuna: espera a parte A4 de #4031"
    O que o UnBBayes pergunta quando você salva ou fecha com algo marcado. A linha sobre `.dne` em [Arquivos](#arquivos) muda junto.

### Estados que dependem de um número

!!! failure "Lacuna: espera a parte E2 de #2804"
    *Por limites* e *Minha própria tabela*.

### Crenças e evidências

!!! failure "Lacuna: espera a parte E3 de #2804 e as partes A1 a A3 de #4031"
    A curva e a média no cartão, ≈, *Chance de … ou mais*, *É* e *De … a*, o aviso sobre um passo largo, e o campo dos passos.

## Como os passos são escolhidos

1. **Todo limite com que um filho compara o número** é o fim de um passo. O 80 do alarme é um deles.
2. **Os extremos que você pede** são acrescentados e nunca mudam de lugar.
3. **O UnBBayes completa até 32 passos** (você pode pedir outro número), de modo que cada um seja mais ou menos tão provável quanto os
   outros.

Os passos de um nó com `bins { … }` são os intervalos que você escreveu, e nenhum outro.

## O que você pode dizer sobre o número

| O que você sabe | Exemplo | O que acontece |
|---|---|---|
| O valor | A temperatura é 75 | O UnBBayes calcula com o próprio 75, não com o passo em volta dele |
| Um intervalo | de 70 a 80 | Ele pode terminar dentro de um passo |
| Um passo | o passo de 52,5 a 53,6 | Como um estado de qualquer outro nó |

A rede e as suas tabelas não mudam: um valor ou um intervalo vale para uma pergunta.

## Respostas exatas e aproximadas

Cada resposta tem um de dois rótulos.

- **Exata** (*exact*): a resposta é a do próprio modelo, fora o arredondamento do computador.
- **Aproximada** (*approximate*): os passos podem ter mudado a resposta. Muitas vezes é pouco, mas o rótulo não diz quanto. Mais
  passos em geral a deixam mais próxima, mas nem sempre.

**O que torna uma resposta aproximada** é um filho que usa o valor de um número, quando esse valor não foi observado e o filho pode
afetar a resposta. Dentro de um passo, o UnBBayes calcula então com um só valor para o passo inteiro. Um filho que só compara o
número com um limite fixo, como 80, não perde nada. Comparar dois números entre si pode tornar a resposta aproximada.

Saber só um intervalo não é o mesmo que observar o valor. Com números inteiros, nada se perde se cada passo é um só número.

| O forno está com defeito, se… | Rótulo | 4 passos | 32 passos | 128 passos | Valor exato |
|---|---|---|---|---|---|
| há um alarme | exata | 99,91 % | 99,91 % | 99,91 % | 99,91 % |
| a temperatura é 75 | exata | 58,96 % | 58,96 % | 58,96 % | 58,96 % |
| há fumaça | aproximada | 83,07 % | 81,77 % | 82,13 % | 82,10 % |

Com fumaça, os 32 passos de costume erram por 0,33 ponto percentual, e 4 passos erram por 0,97. O valor exato foi calculado sem o
UnBBayes, por integração numérica. **Em outro modelo pode ser muito mais,** sobretudo se poucos passos têm quase toda a
probabilidade depois do que foi observado. Numa cadeia longa de números, isso acontece facilmente quando as observações ficam longe do
esperado. Para ver quanto os passos importam, pergunte de novo com mais deles.

**Uma média e uma chance** têm o rótulo da resposta. Um **extremo de *9 de cada 10 casos*** também pode ser aproximado porque quase
nenhum valor é provável perto dele: então uma diferença mínima o leva para longe, e mais passos não ajudam.

## Com o assistente ou um cliente MCP

O assistente do UnBBayes e qualquer programa conectado ao [servidor MCP](guia-mcp.md) (1.4.0 ou mais novo) podem fazer de um nó um
número, mudá-lo e perguntar sobre ele. Diga o que você sabe com as suas palavras, como *um forno bom fica em torno de 60 °C, 5 para mais
ou para menos*. O [tutorial do MCP](tutorial-mcp.md#12-um-número-o-forno-está-com-defeito) monta este forno.

| Ferramenta | O que faz aqui |
|---|---|
| `set_distribution` | dá ao nó a sua distribuição. Com `type`, o nó vira um número; sem ele, um nó com estados recebe a tabela de uma fórmula |
| `set_evidence`, `query` | aceitam um valor, `{"value": 75}`, ou um intervalo, `{"range": [70, 80]}` |
| `describe_network`, `get_cpt` | mostram a distribuição, o tipo e a unidade |

Um desfazer volta uma mudança inteira, com todas as tabelas que vieram dela. **A tabela de um filho que você preencheu mantém os passos
no lugar.** Uma mudança que os moveria é recusada, e a mensagem diz qual é o filho. Uma tabela que ninguém preencheu ainda acompanha os
passos.

## Arquivos

**`.net` e `.xml` guardam tudo:** o tipo, a distribuição, os passos e as tabelas. Os passos são salvos como estados comuns, e o resto vai
em linhas extras.

| O que você faz | O que acontece |
|---|---|
| Abrir o arquivo numa versão anterior à 4.53.0 | Ele abre, como uma rede com estados, e dá as mesmas probabilidades para eles |
| **Salvar ali** | **Os números se perdem:** o arquivo passa a ter só estados e tabelas. Guarde uma cópia do seu arquivo |
| Salvar como `.dne` (Netica) | É recusado, porque o formato não tem lugar para uma distribuição. Salve como `.net` ou `.xml` |
| Mudar uma distribuição no arquivo com um editor de texto | As tabelas são calculadas de novo ao abrir, e um aviso diz de quais nós |

Se o UnBBayes não conseguir ler uma distribuição, por exemplo a de uma versão mais nova, o arquivo abre assim mesmo. O nó fica com os
estados e a tabela do arquivo, e um aviso diz isso. Se você salvar o arquivo depois disso, a distribuição se perde.

## Quais algoritmos calculam um número

**Só *Árvore de Junção* calcula.** É o que o UnBBayes usa quando você não escolheu outro. Os outros tomariam os passos de um número por
estados comuns, e por isso recusam qualquer rede com uma tabela que vem de uma distribuição. Isso inclui os algoritmos dos plug-ins, como
*Máximo a Posteriori*, *Ponderação pela verossimilhança* e *Gibbs*. Nada muda na sua rede, e a mensagem diz o algoritmo e um nó:

> "Máximo a Posteriori" não consegue calcular esta rede, porque a tabela de Temperatura vem de uma distribuição. Só "Árvore de Junção"
> consegue fazer isso.
>
> Abra Opções Globais (a engrenagem na barra de ferramentas), escolha "Árvore de Junção" em Algoritmo de Inferência e clique em
> Confirmar. Depois compile a rede de novo.

Um programa que chama ele mesmo o `run()` de um algoritmo não recebe essa mensagem. Ele pode chamar antes
`DistributionRefusedException.check(network, algorithm)`, que lança a exceção se o algoritmo não puder calcular a rede. A classe está
em `unbbayes.prs.bn.numeric`.

## O que não é possível

O UnBBayes recusa estes casos com uma mensagem, em inglês, e não muda nada:

| O quê | A mensagem | O que fazer |
|---|---|---|
| Uma distribuição que pode sair do intervalo | `Temperature: normal(mean: 85, sd: 10) can leave the range of Real[0..200]. Write truncate(normal(mean: 85, sd: 10), 0, 200) if that is what you mean.` | Escreva o que ela sugere |
| Um número determinado pelos pais | `X: The value 2 * W is fixed by the parents, so it has no density. …` | Escreva a fórmula no filho que o usa |
| Uma decisão ou uma utilidade abaixo de um número | `Stop: a decision can't use the number Temperature yet. Put a node with states between them.` | Ponha um nó com estados entre eles. Uma decisão *acima* de um número funciona |
| Um limite dentro de um intervalo de `bins { … }` | `Age: Old needs an edge at 40, but nothing is known inside a bin of bins { ... }. The edges there are 0, 30, 60.` | Escreva um intervalo que termine ali |
| Uma tabela grande demais | `Sum: its table would have 16,777,216 cells: 64 (Sum) x 64 (A) x 64 (B) x 64 (C). …` | Menos passos ou menos pais |
| Um valor fora do intervalo | `Temperature: 250 is not a value of type Real[0..200].` | Confira o valor |

O UnBBayes nunca diminui o número de passos sem dizer. Ele também recusa evidências que não podem ser todas verdadeiras, como uma
temperatura de 75 junto com um alarme que começa em 80.

## Próximos passos

- [Montar uma rede com um número](nos-numericos-na-janela.md): na janela, passo a passo.
- [Perguntar sobre um número com a API](nos-numericos-api.md): construa este modelo e faça perguntas a ele.
- [O projeto dos nós numéricos](../design/lpd2.md#part-a-the-numeric-node) (em inglês): as regras e as medições por trás delas.
