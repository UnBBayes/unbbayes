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
- **Um número com uma probabilidade para cada intervalo,** `bins { … }`, ainda não tem campos na janela. Escreva-o em
  [Como texto](#como-texto), por exemplo `bins { 0..30: 0.2, 30..60: 0.3, 60..100: 0.5 }`. Os intervalos ficam dentro da escala, e as
  probabilidades somam 1.
- **De estados para número, ou o contrário,** o UnBBayes pergunta antes se números que você digitou iriam embora, e diz quais.

### Uma linha para cada caso

Quando um número depende de outros nós, **Adicionar um caso** dá a ele mais uma linha.

- **Vale a primeira linha que combina.** **Senão** é sempre a última. Arraste uma linha para movê-la, ou aperte **Alt** com uma seta.
- **Quando** guarda a condição. Para um nó com estados: *é* ou *não é*. Para um número: *abaixo de*, *de … para cima* ou *entre*.
  **Adicionar uma condição** junta mais uma com *e*.
- ***Entre 20 e 50* inclui o 20 e deixa o 50 de fora.** Com *Só números inteiros*, os dois extremos contam: *entre 3 e 5* é 3, 4 e 5.
- **Vale para** conta os casos, que são as combinações dos estados acima. *Parte de 3 casos* quer dizer que uma condição sobre um número
  decide dentro deles. *Nunca usada* quer dizer que as linhas de cima ficam com tudo.

A figura tem uma curva para cada linha, até quatro.

**Mostrar os 12 casos** abre uma tabela com uma linha para cada combinação dos estados acima.

- **Selecione várias linhas para mudá-las juntas.** Copiar e colar funcionam com uma planilha. Se o que você cola não couber, nada é
  colado, e uma mensagem diz por quê.
- **As listas acima da tabela** escolhem os casos que você vê. Mais de 200 vêm em páginas.
- **Juntar casos iguais em linhas** volta às linhas, com o menor número que o UnBBayes encontra.
- **O link fica cinza** enquanto algo precisa ser corrigido, com mais de 20.000 casos, ou se uma linha tem uma condição sobre um número,
  porque uma tabela não mostra isso. A dica do link diz qual é o motivo.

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

**Um arquivo recebe o que a rede usa,** então o que ainda precisa ser corrigido não está nele. Por isso o UnBBayes pergunta:

- **Antes de salvar:** a pergunta diz o que o arquivo recebe para cada nó, como *Temperatura: sem 2 das suas 4 linhas*. **Corrigir antes**
  não salva nada e leva você ao lugar. **Salvar mesmo assim** salva, e o que você digitou fica na janela até você fechá-la.
- **Antes de fechar a janela,** se só o que precisa ser corrigido não está no arquivo. **Fechar mesmo assim** perde isso.
- **Antes de sair do UnBBayes,** a pergunta sobre redes não salvas também diz isso.

![A pergunta antes de salvar: o arquivo recebe os últimos números que a rede pôde usar para Temperatura](../assets/tutorials/numeric-nodes-pt/light/08-save-question.png#only-light)
![A pergunta antes de salvar: o arquivo recebe os últimos números que a rede pôde usar para Temperatura](../assets/tutorials/numeric-nodes-pt/dark/08-save-question.png#only-dark)

### Estados que dependem de um número

Trace um arco do número até um nó com estados, como de Temperatura até Alarme, e selecione esse nó. Um seletor acima das chances tem dois
modos.

**Por limites:** as chances mudam em um valor do número.

- **Adicionar um limite** divide a última linha e copia as chances dela, então nada muda até você digitar. Digite o valor, e depois as
  chances.
- **Cada linha soma 100 %.** Com dois estados, o outro fica com o resto. Com mais, uma linha que não soma 100 % fica marcada.
- **Os nomes dos estados** ficam acima das chances: clique em um para mudá-lo. **+** e **−**, ao lado de **Valores**, acrescentam e retiram
  um estado.
- **Outros nós acima** ficam em **Quando**. **Adicionar um caso** dá a um caso os seus próprios limites.
- **O valor do limite conta como acima dele:** as linhas dizem *abaixo de 90 °C* e *de 90 °C para cima*.
- **Um limite fora da escala** não muda nada, e uma frase diz isso.

![Alarme por limites: abaixo de 90 °C está desligado, de 90 °C para cima está ligado](../assets/tutorials/numeric-nodes-pt/light/04-alarm.png#only-light)
![Alarme por limites: abaixo de 90 °C está desligado, de 90 °C para cima está ligado](../assets/tutorials/numeric-nodes-pt/dark/04-alarm.png#only-dark)

**Minha própria tabela:** uma coluna para cada passo de cálculo, para quando você já tem uma tabela. Passar para ela e voltar não muda
nenhuma chance.

- **O número acima mantém os seus passos** enquanto a tabela existir, e a linha do título diz isso.
- **Por limites fica desligado** quando a tabela muda com mais de um número, quando uma coluna não soma 1, ou quando ela precisaria de mais
  de 40 linhas. A dica diz qual é o motivo.

**Como texto** também pode dar as chances por uma fórmula, como `bernoulli(logistic(0.2 * Temperatura - 18))` para estados chamados *true*
e *false*. Ainda não há campos para uma curva assim. *Por limites* fica então desligado, porque linhas não mostram uma fórmula. *Minha
própria tabela* pergunta antes, porque a fórmula é apagada.

### Crenças e evidências

Depois de *Compilar*, um número mostra o que se acredita sobre ele, e não os seus passos de cálculo.

- **O cartão** tem a curva, com uma marca na média, e os dois extremos do que é mostrado. Com *Só números inteiros*, tem barras.
- **A lista à esquerda** tem a média e **9 de 10 casos**: a faixa em que o valor fica em nove de cada dez casos.
- **Um número com `bins { … }`** tem degraus planos e não tem média, porque nada se sabe dentro de um intervalo. A lista diz qual deles é o
  mais provável.
- **≈** aparece sempre que uma resposta é [próxima e não exata](#respostas-exatas-e-aproximadas), também em nós com estados.

![A rede compilada: Carga e Temperatura têm curvas com uma média](../assets/tutorials/numeric-nodes-pt/light/06-compiled.png#only-light)
![A rede compilada: Carga e Temperatura têm curvas com uma média](../assets/tutorials/numeric-nodes-pt/dark/06-compiled.png#only-dark)

**Para perguntar ou observar,** dê um duplo clique no número, no cartão ou na lista, ou selecione-o e tecle **Enter**. Uma pequena janela se
abre:

- **Chance de … ou mais** dá a chance de um valor que você digita.
- **É** observa um valor, e **De … a**, uma faixa. Um extremo pode ficar vazio: *de 80* é 80 ou mais. Tecle **Enter**, ou saia do campo, e
  as respostas mudam na hora.
- **Nada ainda** volta atrás.
- **Para um número com `bins { … }`** você escolhe os extremos em listas, e um valor que você digita conta como o intervalo inteiro.
- **≈ Próximo, não exato** diz qual número torna a resposta aproximada e em quantos passos ele é calculado.

![A pequena janela sobre Temperatura com 88 °C observados: uma linha verde em 88 e a curva de antes, tracejada](../assets/tutorials/numeric-nodes-pt/light/09-88-degrees.png#only-light)
![A pequena janela sobre Temperatura com 88 °C observados: uma linha verde em 88 e a curva de antes, tracejada](../assets/tutorials/numeric-nodes-pt/dark/09-88-degrees.png#only-dark)

**Quando um valor ou uma faixa de um número foi observado,** a curva de antes fica como uma linha tracejada. Uma linha verde fica no valor,
ou uma faixa verde sobre os valores possíveis. A lista tem o que foi observado, como foi digitado.

- **Se não puder ser usado, nada muda,** e uma frase diz por quê: está fora da escala, por exemplo, ou não pode ser verdade junto com o
  resto.
- **Desfazer** e **Refazer**, no menu **Editar**, voltam e repetem evidências, para todos os tipos de nó.
- **A probabilidade da evidência** não aparece quando um número com decimais foi observado em um só valor, porque um valor exato não tem
  probabilidade.

**! um passo largo** no cartão, no lugar de ≈, quer dizer que a resposta pode estar longe do certo. Uma fórmula vê só a média de cada
passo, e por isso erra quando a maior parte da resposta está em um só passo. Isso acontece depois de uma observação longe do esperado.

- **A pequena janela** diz *! Pode estar longe do certo* e qual é o passo.
- **Acrescentar passos ali** deixa mais finos os passos em volta da resposta e mantém as suas evidências. Isso muda a rede: **Passos**, na
  aba *Precisão*, aumenta. Um só **Desfazer** volta atrás.
- **O quanto isso pode importar:** uma temperatura fica em torno de 80 °C, e um termômetro que erra cerca de 2 °C mostra 130 °C. Então *9 de
  10 casos* diz 108 a 124 °C antes, e 126 a 132 °C depois. O segundo está certo.
- **Não há botão** quando outro nó tem uma tabela própria para esses passos, ou quando mais passos deixariam uma tabela grande demais.

### Precisão

**Você nunca precisa abri-la.** A aba **Precisão**, ao lado de **Distribuição**, diz quantos números o UnBBayes calcula para este nó, e tem o
campo **Passos**, de 1 a 1.000. Ele começa em 32. Com mais passos, as respostas ficam mais próximas e demoram mais.

![A aba Precisão de Temperatura: 2.048 números para calcular, e 32 no campo Passos](../assets/tutorials/numeric-nodes-pt/light/05-accuracy.png#only-light)
![A aba Precisão de Temperatura: 2.048 números para calcular, e 32 no campo Passos](../assets/tutorials/numeric-nodes-pt/dark/05-accuracy.png#only-dark)

- **Se a tabela ficasse grande demais,** nada muda. A linha de cima dá o tamanho e o limite, e uma frase diz quantos passos cabem.
- **Um arco que deixa uma tabela grande demais** é recusado. A mensagem diz quais números acima podem ter menos passos.
- **Pode haver mais passos do que você pediu,** porque um passo também termina em cada limite usado. Para números inteiros pode haver menos:
  de 0 a 10 há só 11 valores. Uma frase diz isso.
- **Passos fica cinza** enquanto outro nó tem uma tabela própria para eles, ou quando o número tem `bins { … }`.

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

**Uma média e uma chance** têm o rótulo da resposta. Um **extremo de *9 de 10 casos*** também pode ser aproximado porque quase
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
| Salvar como `.dne` (Netica) | A janela não oferece este formato. O assistente, um cliente MCP ou um programa recebe uma recusa, porque o formato não tem lugar para uma distribuição. Salve como `.net` ou `.xml` |
| Mudar uma distribuição no arquivo com um editor de texto | As tabelas são calculadas de novo ao abrir, e um aviso diz de quais nós |

Se o UnBBayes não conseguir ler uma distribuição, por exemplo a de uma versão mais nova, o arquivo abre assim mesmo. O nó fica com os
estados e a tabela do arquivo, e um aviso diz isso. Se você salvar o arquivo depois disso, a distribuição se perde.

## Quais algoritmos calculam um número

**Só *Árvore de junção* calcula.** É o que o UnBBayes usa quando você não escolheu outro. Os outros tomariam os passos de um número por
estados comuns, e por isso recusam qualquer rede com uma tabela que vem de uma distribuição. Isso inclui os algoritmos dos plug-ins, como
*Máximo a Posteriori*, *Ponderação pela verossimilhança* e *Gibbs*. Nada muda na sua rede, e a mensagem diz o algoritmo e um nó:

> "Máximo a Posteriori" não consegue calcular esta rede, porque a tabela de Temperatura vem de uma distribuição. Só "Árvore de junção"
> consegue fazer isso.
>
> Abra Opções Globais (a engrenagem na barra de ferramentas), escolha "Árvore de junção" em Algoritmo de Inferência e clique em
> Confirmar. Depois compile a rede de novo.

Um programa que chama ele mesmo o `run()` de um algoritmo não recebe essa mensagem. Ele pode chamar antes
`DistributionRefusedException.check(network, algorithm)`, que lança a exceção se o algoritmo não puder calcular a rede. A classe está
em `unbbayes.prs.bn.numeric`.

**As janelas de amostragem** (*Amostragem lógica*, *Amostragem de Gibbs* e *Ponderação pela verossimilhança*) não recusam um número. Elas o
escrevem como o passo de cálculo em que ele cai, por exemplo `65..67.05`, e não como um valor único.

***Avaliar* não abre para uma rede com um número.** A mensagem diz qual nó é o número: *Avaliar só funciona quando todos os nós têm
estados.*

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
- [Números em um modelo MEBN](mebn-numeros.md): o mesmo para um modelo com muitas entidades.
- [O projeto dos nós numéricos](../design/lpd2.md#part-a-the-numeric-node) (em inglês): as regras e as medições por trás delas.
