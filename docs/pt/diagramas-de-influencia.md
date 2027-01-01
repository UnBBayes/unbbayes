# Tomar uma decisão, janela clássica

*Usa a janela nova do UnBBayes 5? Siga [os passos da janela nova](diagramas-de-influencia-5.md). Esta página é
para o UnBBayes 4 e para a janela clássica do 5.*

Uma rede bayesiana diz o quanto as coisas são prováveis. Um **diagrama de influência** também diz o que
*fazer*: ele acrescenta nós de **decisão** (as escolhas que você pode fazer) e nós de **utilidade** (quanto vale
cada resultado), e o UnBBayes calcula a **utilidade esperada** de cada escolha. A melhor escolha é a de maior
utilidade esperada. Esta página resolve um exemplo clássico, o *oil wildcatter* (o prospector de petróleo), em
uns dez minutos.

*In English: [Make a decision with an influence diagram](../tutorials/influence-diagrams.md).
Sem o editor, em código Java: [Tomar uma decisão com um diagrama de influência com a API](diagramas-de-influencia-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): esta página usa os mesmos botões e a mesma árvore de
evidências. Os diagramas de influência fazem parte do próprio UnBBayes: não há plug-in para instalar. Os nomes
de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em inglês. Os
nomes dos nós e dos estados vêm do arquivo de exemplo e estão em inglês.

<!-- tutorial-test: unbbayes.docs.InfluenceDiagramPageTest -->
<!-- The test reads every table of this page and of docs/tutorials/influence-diagrams.md and checks it against
     examples/bn/net/oil-wildcatter.net, compiled and propagated with the junction tree as the editor does (#413). -->

!!! success "Verificado por um teste"
    Cada número desta página é lido de `oil-wildcatter.net` ou recalculado a partir dele a cada build por
    [`InfluenceDiagramPageTest`](../../src/test/java/unbbayes/docs/InfluenceDiagramPageTest.java):
    o que você vê é o que o UnBBayes calcula.

## A história

Uma prospectora de petróleo tem o direito de perfurar um campo e precisa decidir se **perfura** (*drill*). O
campo pode estar seco (*dry*), úmido (*wet*) ou encharcado (*soaking*). Antes de perfurar, ela pode pagar por
um **teste sísmico** (*seismic test*), que mostra a estrutura do solo: fechada (*closed*), aberta (*open*) ou
difusa (*diffuse*). Uma estrutura fechada é um bom sinal; uma difusa, um mau sinal. O teste vale o que custa?
E ela deve perfurar?

O exemplo tem seis nós:

- `Oil` (nó de chance, oval): a quantidade de petróleo, `dry`, `wet` ou `soaking`;
- `Test` (nó de decisão, retângulo): fazer o teste sísmico, `yes` ou `no`;
- `Seismic` (nó de chance): o resultado do teste, `closed`, `open` ou `diffuse`;
- `Drill` (nó de decisão): perfurar, `yes` ou `no`. Os pais `Test` e `Seismic` são *arcos de informação*: ela
  decide perfurar depois de saber se testou e o que o teste disse;
- `Cost` (nó de utilidade, losango): o custo do teste;
- `Payoff` (nó de utilidade): o que perfurar ganha ou perde, dada a quantidade de petróleo.

Antes de qualquer teste, a quantidade de petróleo é:

| Quantidade de petróleo | Probabilidade |
|---|---|
| dry | 50 % |
| wet | 30 % |
| soaking | 20 % |

Quando ela faz o teste, o resultado depende do petróleo (cada linha soma 100 %; sem o teste, o resultado não
diz nada):

| Oil | closed | open | diffuse |
|---|---|---|---|
| dry | 10 % | 30 % | 60 % |
| wet | 30 % | 40 % | 30 % |
| soaking | 50 % | 40 % | 10 % |

Perfurar um poço seco perde dinheiro, um úmido ou encharcado ganha; não perfurar não ganha nada. O teste tem um
custo. Em milhares de dólares, digamos:

| Drill | dry | wet | soaking |
|---|---|---|---|
| yes | -70 | 50 | 200 |
| no | 0 | 0 | 0 |

| Test | Custo |
|---|---|
| yes | -10 |
| no | 0 |

## 1. Abra o exemplo

Se a sua versão tem **Arquivo > Abrir exemplo...** (*File > Open Example...*), escolha essa opção, selecione *Prospecção de
petróleo* e clique em **Abrir**. Em uma versão mais antiga, escolha **Arquivo > Abrir...** (*File > Open...*) e abra
`examples/bn/net/oil-wildcatter.net` da sua pasta do
UnBBayes ([`examples/bn/net/oil-wildcatter.net`](../../examples/bn/net/oil-wildcatter.net) no código-fonte).

![O diagrama de influência do prospector no modo de edição: ovais Oil e Seismic, retângulos Test e Drill, losangos Cost e Payoff](../assets/tutorials/influence-diagrams-pt/light/01-open.png#only-light)
![O diagrama de influência do prospector no modo de edição: ovais Oil e Seismic, retângulos Test e Drill, losangos Cost e Payoff](../assets/tutorials/influence-diagrams-pt/dark/01-open.png#only-dark)

O diagrama abre no modo de edição. Alguns nomes aparecem cortados no desenho (`Sei...` é `Seismic`, `Pa...` é
`Payoff`, [#625](https://github.com/UnBBayes/unbbayes/issues/625)); clique num nó para ver o nome inteiro.

## 2. Veja uma tabela de utilidade

Clique no losango `Payoff`. A tabela dele aparece acima do desenho: uma **utilidade** para cada combinação dos
pais, `Drill` e `Oil`, os números da tabela acima. Um nó de chance tem uma tabela de probabilidades, e um nó de
decisão não tem tabela: quem escolhe é você.

![Payoff selecionado: a tabela de utilidade, uma utilidade por opção de Drill e quantidade de petróleo](../assets/tutorials/influence-diagrams-pt/light/02-payoff.png#only-light)
![Payoff selecionado: a tabela de utilidade, uma utilidade por opção de Drill e quantidade de petróleo](../assets/tutorials/influence-diagrams-pt/dark/02-payoff.png#only-dark)

Para montar o seu próprio diagrama, a barra de edição tem **Inserir variável de decisão** (*Insert decision
variable*, retângulo) e **Inserir variável de utilidade** (*Insert utility variable*, losango), ao lado do botão
do nó de chance; veja
[The Bayesian network editor](../user-guide/editor.md) (em inglês).

## 3. Compile: ela deve testar?

Clique em **Compilar rede bayesiana** (*Compile Bayesian Network*) na barra de ferramentas. A árvore de
evidências à esquerda mostra probabilidades para os nós de chance e, para cada nó de decisão, a **utilidade
esperada** de cada opção, um número, não uma porcentagem:

![Depois de compilar: a árvore de evidências mostra a utilidade esperada de cada opção de Test](../assets/tutorials/influence-diagrams-pt/light/03-compiled.png#only-light)
![Depois de compilar: a árvore de evidências mostra a utilidade esperada de cada opção de Test](../assets/tutorials/influence-diagrams-pt/dark/03-compiled.png#only-dark)

| Test | Utilidade esperada |
|---|---|
| yes | 22,5 |
| no | 20 |

Testar é melhor. Esses números já supõem que ela vai tomar a melhor decisão de perfurar para cada resultado do
teste, e contam o custo do teste. Sem o teste, o melhor que ela pode fazer é perfurar às cegas (a linha *no*);
com ele, ela evita os poços secos que o teste anuncia, e isso vale mais que o custo do teste.

Leia primeiro a primeira decisão, e entre a decisão antes de ler qualquer nó depois dela.

### O que os números mostram antes de uma decisão ser entrada

Logo depois de compilar, `Drill` e `Seismic` também mostram números, mas eles vêm *antes* de o teste ser
decidido:

- `Drill` mostra 20 para *yes* e 0 para *no*. Numa decisão que vem depois, o número de uma opção é a maior utilidade
  esperada que você ainda pode alcançar se ficar com essa opção desde já, não importa o que descubra antes, e escolher a
  melhor opção em todas as outras decisões. Se ela já decide perfurar, o teste não muda nada, e o melhor é não pagar por
  ele: 20. Depois de `Test = yes`, as mesmas opções valem 10 e -10 (passo 4).
- `Seismic` mostra closed 28,67 %, open 34,17 %, diffuse 37,17 %. É a média de "com teste" (24, 35 e 41 %) e de
  "sem teste" (um terço cada), como se ela escolhesse jogando uma moeda. Não é o resultado do melhor plano (testar: 24, 35, 41 %) nem algo em que ela
  possa se basear.

Os números não estão errados para o que calculam; eles só respondem a outra pergunta. Só a
primeira decisão do diagrama tem números finais logo depois de compilar (`Test`: 22,5 e 20). Então:

- **Leia uma decisão só depois de entrar todas as decisões e observações antes dela**, na ordem da história:
  `Test`, depois `Seismic`, depois `Drill`. Assim, todos os números estão certos (passos 4 e 5).
- **Não leia os outros nós logo depois de compilar** para escolher um plano, e não copie esses números para um
  relatório.
- O editor não marca esses nós como "ainda não decidido". A partir do UnBBayes 4.52.0, um programa pode obter os números do
  melhor plano: veja [O melhor plano numa chamada só](diagramas-de-influencia-api.md#o-melhor-plano-numa-chamada-só).
  Mostrá-los no editor está planejado ([#2993](https://github.com/UnBBayes/unbbayes/issues/2993)).

## 4. Decida testar

A prospectora segue o conselho. Na árvore de evidências, em **Test**, dê um duplo clique em **yes** e clique em
**Propagar as evidências** (*Propagate evidence*).

![Depois de Test = yes: as probabilidades dos resultados do teste e as utilidades esperadas de Drill](../assets/tutorials/influence-diagrams-pt/light/04-test.png#only-light)
![Depois de Test = yes: as probabilidades dos resultados do teste e as utilidades esperadas de Drill](../assets/tutorials/influence-diagrams-pt/dark/04-test.png#only-dark)

`Seismic` agora mostra a chance de cada resultado do teste (a tabela do passo 5). `Drill` mostra:

| Drill | Utilidade esperada, Test = yes |
|---|---|
| yes | 10 |
| no | -10 |

As duas incluem o custo do teste, já pago. São os valores de perfurar, ou não, *seja qual for o resultado do
teste*: ela ainda não leu o resultado. Esse é o próximo passo.

## 5. Leia o teste e decida perfurar

O teste volta **closed** (fechada). Em **Seismic**, dê um duplo clique em **closed** e clique em **Propagar as
evidências**.

![Depois de Seismic = closed: perfurar tem a maior utilidade esperada](../assets/tutorials/influence-diagrams-pt/light/05-closed.png#only-light)
![Depois de Seismic = closed: perfurar tem a maior utilidade esperada](../assets/tutorials/influence-diagrams-pt/dark/05-closed.png#only-dark)

Perfurar agora vale muito mais que não perfurar: uma estrutura fechada torna um poço seco menos provável. Ela
perfura.

Se o teste voltasse **diffuse** (difusa), o conselho mudaria. Clique em **Reiniciar as crenças** (*Reset
beliefs*; tira todas as evidências), dê um duplo clique em **yes** em **Test**, propague, depois um duplo clique
em **diffuse** em **Seismic** e propague de novo:

![Depois de Test = yes e Seismic = diffuse: não perfurar tem a maior utilidade esperada](../assets/tutorials/influence-diagrams-pt/light/06-diffuse.png#only-light)
![Depois de Test = yes e Seismic = diffuse: não perfurar tem a maior utilidade esperada](../assets/tutorials/influence-diagrams-pt/dark/06-diffuse.png#only-dark)

Agora não perfurar é melhor: ela perde só o custo do teste. Eis os três resultados (experimente **open** você
mesmo). *P(Seismic)* é a probabilidade do resultado depois que ela decide testar, do passo 4:

| Seismic | P(Seismic) | Drill = yes | Drill = no | Melhor decisão |
|---|---|---|---|---|
| closed | 24 % | 77,5 | -10 | perfurar |
| open | 35 % | 22,86 | -10 | perfurar |
| diffuse | 41 % | -40,49 | -10 | não perfurar |

Essa tabela é o plano inteiro: testar, depois perfurar a menos que a estrutura seja difusa. Pese o melhor valor
de cada linha pela sua probabilidade e some: você obtém a utilidade esperada de testar do passo 3. Foi assim que
o UnBBayes resolveu o diagrama.

### Opções sem número

- **–** ao lado de uma opção quer dizer que você escolheu outra opção dessa decisão, como **no** em **Test** depois
  que ela decide testar.
- **impossível** quer dizer que a opção não pode ser verdadeira junto com as evidências. Este diagrama não tem esse caso.
  Pense num remédio e numa reação que só ele pode causar: vista a reação, *sem remédio* é impossível. Essa opção não tem
  utilidade esperada e por isso não pode ser a melhor.
  Desde o UnBBayes 4.53.0, você também pode excluir uma opção sem escolher entre as outras: segure Ctrl (⌘ no Mac), dê um
  duplo clique nela e propague. Se só sobrar uma opção, ela conta como a sua escolha, e as outras mostram **–**.
- **?** quer dizer que o número ainda não pode ser calculado, porque outra decisão está em aberto e parte das evidências
  depende dela. Este diagrama também não tem esse caso. A linha de status diz o que fazer: tomar essa decisão, adicionar
  evidências no que já se sabe naquele momento, ou remover as evidências que dependem dela.

### Evidências que dependem de uma decisão em aberto

Clique em **Reiniciar as crenças**, dê um duplo clique em **closed** em **Seismic** sem escolher nada em **Test** e
propague. `Test` ainda mostra dois números, mas eles respondem a um "e se": *se* o resultado for closed, quão boa foi cada
opção? Eles não dizem qual opção escolher. Cada número conta só os casos que terminam com esta evidência. Uma opção pode
parecer boa porque os casos ruins dela ficam de fora. Por isso, entre primeiro a sua decisão e depois o que você vê depois
dela.

Os outros nós contam as duas opções de `Test`, como se ela tivesse jogado uma moeda e não contasse o resultado. Mas agora os
dois lados não contam o mesmo: um resultado closed é mais provável sem o teste (33 %) do que com ele (24 %), então *sem teste*
conta mais. Para ver as probabilidades com uma opção, escolha essa opção.

### Duas decisões sem uma ordem

Neste diagrama, uma decisão vem depois da outra: `Test` leva a `Drill`, então o teste vem primeiro. No seu diagrama, pode
haver duas decisões, A e B, sem arcos que levem de uma à outra. A partir do UnBBayes 4.54.0:

- **Muitas vezes a ordem não faz diferença, e o UnBBayes calcula o diagrama.** É assim se A e B estão em partes separadas da
  rede (uma utilidade que depende das duas as une), ou se os mesmos nós de probabilidade são conhecidos nas duas. Nenhum
  arco é adicionado à sua rede.
- **Caso contrário, a ordem pode importar, e o UnBBayes pede que você a defina quando você compila.** Digamos que você vê uma
  previsão antes de A, e que o seu ganho depende da previsão e de B. Se A vem primeiro, você já conhece a previsão ao decidir
  B. Se B vem primeiro, não.
  A mensagem diz quais são as duas decisões. Adicione um arco da que você toma primeiro para a outra. Um arco de A para B
  quer dizer que em B se sabe o que já se sabia em A. Se outras decisões também não têm ordem, a próxima mensagem diz quais.
  O UnBBayes olha só os arcos, não os números das tabelas. Por isso, ele também pede uma ordem em alguns diagramas em que ela
  não faria diferença.

## Problemas conhecidos

- [#625](https://github.com/UnBBayes/unbbayes/issues/625): o desenho corta nomes de seis letras ou mais
  (`Sei...`, `Pa...`).
- [#626](https://github.com/UnBBayes/unbbayes/issues/626): no modo compilado, os nós de decisão e de utilidade
  mostram só o nome no desenho; leia as utilidades esperadas na árvore de evidências.
- [#627](https://github.com/UnBBayes/unbbayes/issues/627): antes de uma decisão ser entrada, os nós depois dela
  mostram números que não a usam; entre as decisões e as observações na ordem (veja "O que os números mostram antes de uma decisão ser
  entrada", no passo 3).
- [#291](https://github.com/UnBBayes/unbbayes/issues/291): clicar com o botão direito num estado de um nó de
  decisão na árvore de evidências mostra um erro. Use o duplo clique.

## Próximos passos

- [Tomar uma decisão com um diagrama de influência com a API](diagramas-de-influencia-api.md): os mesmos passos
  em código Java.
- Mude o custo do teste (clique em `Cost` no modo de edição e edite a tabela) e veja quando testar deixa de
  valer a pena.
