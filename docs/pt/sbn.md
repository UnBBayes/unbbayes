# Experimentar as redes bayesianas subjetivas

Uma rede bayesiana comum diz "a probabilidade é 30 %" e para por aí. Ela não diz se esses 30 % vêm de três
observações ou de três mil. Uma *rede bayesiana subjetiva* (SBN) guarda as contagens por trás de cada
probabilidade e as transforma em *opiniões*: uma crença em cada estado mais uma **incerteza**, a parte que as
evidências não resolvem. Poucas contagens dão uma incerteza grande. Neste tutorial você abre uma rede pequena,
construída a partir de dez noites de observação, lê as suas opiniões e vê o quanto ela pode ter certeza de
que um alarme significa um intruso. Leva uns cinco minutos.

*In English: [Try subjective Bayesian networks](../tutorials/sbn.md).
Sem o editor, em código Java: [Experimentar as redes bayesianas subjetivas com a API](sbn-api.md).*

!!! warning "Experimental"
    O plug-in SBN é **experimental**: funciona nos passos abaixo, mas tem arestas (veja
    [Problemas conhecidos](#problemas-conhecidos)) e pode mudar. Use-o para experimentar a ideia, não para
    decisões importantes.

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md). Os nomes de menus e botões abaixo são os da interface em
português; entre parênteses, os da interface em inglês. Os nomes do plug-in, como **Opinion Table** e
**Monte-Carlo SBN**, aparecem em inglês em qualquer idioma.

<!-- tutorial-test: unbbayes.docs.SbnPageTest -->
<!-- The test opens the same file with the same reader, then reads the opinion tables and the probabilities
     table from this page and from docs/tutorials/sbn.md and checks them (#504, #443). -->

!!! success "Verificado por um teste"
    As opiniões e cada probabilidade desta página são recalculadas a partir de `intruder.net` a cada build por
    [`SbnPageTest`](../../modules/unbbayes.prs.sbn/plugin/src/test/java/unbbayes/docs/SbnPageTest.java): os
    números que você vê são os que o UnBBayes calcula. A última tabela vem de amostragem aleatória: o teste
    confere a média de muitas execuções, com tolerância de 4 pontos.

## Instale o plug-in SBN

O SBN é um plug-in e precisa do plug-in de aprendizagem, versão 1.17.0 ou mais nova. Baixe
`unbbayes.prs.sbn.plugin-<versão>-dist.zip` na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases)
e `unbbayes.learning-1.18.0-dist.zip` no release próprio da aprendizagem, [learning-v1.18.0](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v1.18.0), e descompacte
os dois na pasta `plugins/` da sua pasta do UnBBayes. Abra o UnBBayes de novo.

## A rede

A pasta do plug-in tem o exemplo `examples/intruder.net`
(`plugins/unbbayes.prs.sbn.plugin-<versão>/examples/` na sua pasta do UnBBayes,
[`modules/unbbayes.prs.sbn/plugin/examples/intruder.net`](../../modules/unbbayes.prs.sbn/plugin/examples/intruder.net)
no código-fonte). Ela tem três nós, com nomes em inglês: **Intruder** (intruso: `absent`, ausente;
`present`, presente) e os seus dois efeitos, **Alarm** (alarme: `off`, desligado; `on`, disparou) e **Dog**
(cachorro: `quiet`, quieto; `barks`, late). As suas tabelas guardam *contagens* de dez noites:

- um intruso veio em 3 noites e não veio em 7;
- nas 7 noites tranquilas o alarme ficou desligado 6 vezes e disparou uma vez; nas 3 noites com intruso ficou
  desligado uma vez e disparou duas;
- o cachorro latiu em 2 das 7 noites tranquilas e nas 3 noites com intruso.

O arquivo é um `.net` comum com uma linha a mais, `UnBBayes_Count_Tables`, que diz que as tabelas são
contagens.

## 1. Abra a rede

1. Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `intruder.net`.
2. O UnBBayes pergunta qual leitor usar. Escolha **NET (Dirichlet dist.)**, o leitor que mantém as contagens, e
   clique em **OK**. (Antes do UnBBayes 5.0, **NET** lê as contagens como probabilidades comuns. Desde o
   UnBBayes 5.0, ele também as mantém.)

![A pergunta Conflito de extensão de E/S, com NET (Dirichlet dist.) escolhido](../assets/tutorials/sbn-pt/light/01-reader.png#only-light)
![A pergunta Conflito de extensão de E/S, com NET (Dirichlet dist.) escolhido](../assets/tutorials/sbn-pt/dark/01-reader.png#only-dark)

## 2. Leia as opiniões

Clique em um nó e depois na aba **Opinion Table** acima do desenho. A aba abre baixa demais para mostrar a
tabela: arraste para baixo a barra que fica abaixo dela ([#563](https://github.com/UnBBayes/unbbayes/issues/563)).

![Alarm selecionado, a aba Opinion Table: off, on e uncertainty para cada estado de Intruder](../assets/tutorials/sbn-pt/light/02-opinion.png#only-light)
![Alarm selecionado, a aba Opinion Table: off, on e uncertainty para cada estado de Intruder](../assets/tutorials/sbn-pt/dark/02-opinion.png#only-dark)

Uma opinião divide cada contagem pelo total mais 2 (o número de estados), e a incerteza (`uncertainty`) é o
que sobra. Para Intruder, 7 e 3 noites dão 7/12 e 3/12:

| Estado | Opinião |
|---|---|
| absent | 0,5833 |
| present | 0,2500 |
| uncertainty | 0,1667 |

Para Alarm há uma opinião por estado de Intruder. Com intruso foram só 3 noites, então a incerteza é grande:

| Alarm | Intruder = absent | Intruder = present |
|---|---|---|
| off | 0,6667 | 0,2000 |
| on | 0,1111 | 0,4000 |
| uncertainty | 0,2222 | 0,4000 |

A aba **Tabela** (*Table*) tem as probabilidades comuns, as contagens divididas pelo seu total (6/7 e 1/7,
1/3 e 2/3), e a aba **Absolute frequency** tem as próprias contagens.

A aba **Opinion Table** tem seu próprio ícone, duas opiniões, uma que concorda e outra que discorda. Desde o SBN 0.2.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

## 3. Compile com Monte-Carlo SBN

1. Clique no botão **Opções Globais** (*Global Option*, a engrenagem da barra de ferramentas). Na aba
   **Algoritmo de Inferência**, escolha **Monte-Carlo SBN** e clique em **Confirmar**. Esse algoritmo sorteia
   muitas tabelas de probabilidade a partir das contagens e roda a rede com cada uma.

![A janela Opções Globais com Monte-Carlo SBN escolhido entre os algoritmos disponíveis](../assets/tutorials/sbn-pt/light/03-algorithm.png#only-light)
![A janela Opções Globais com Monte-Carlo SBN escolhido entre os algoritmos disponíveis](../assets/tutorials/sbn-pt/dark/03-algorithm.png#only-dark)

2. Clique em **Compilar** (*Compile*). Cada nó passa a ter um terceiro estado, **uncertainty**.

![A rede compilada: Intruder 70 % absent, 30 % present, 0 % uncertainty; Alarm 70 % off; Dog 50 % quiet](../assets/tutorials/sbn-pt/light/04-compiled.png#only-light)
![A rede compilada: Intruder 70 % absent, 30 % present, 0 % uncertainty; Alarm 70 % off; Dog 50 % quiet](../assets/tutorials/sbn-pt/dark/04-compiled.png#only-dark)

Logo após compilar, os nós mostram as probabilidades comuns e 0 % de incerteza
([#562](https://github.com/UnBBayes/unbbayes/issues/562)); as opiniões aparecem quando você propaga.

## 4. O alarme dispara

Na árvore de evidências, em **Alarm**, dê um duplo clique em **on** e clique em **Propagar as evidências**
(*Propagate evidence*).

![Após Alarm = on e propagar: Intruder tem uma incerteza grande](../assets/tutorials/sbn-pt/light/05-alarm.png#only-light)
![Após Alarm = on e propagar: Intruder tem uma incerteza grande](../assets/tutorials/sbn-pt/dark/05-alarm.png#only-dark)

O algoritmo sorteia ao acaso, e a janela ainda não tem onde escolher a semente
([#296](https://github.com/UnBBayes/unbbayes/issues/296)), então a cada propagação os números mudam alguns
pontos; a sua tela não vai bater exatamente com a figura. Por código dá para fixar a semente e ter sempre os
mesmos números ([página da API](sbn-api.md#resultados-repetíveis)). A
última coluna é a média de muitas execuções:

| Nó | Estado | Após compilar | Dado Alarm = on (média) |
|---|---|---|---|
| Intruder | absent | 70,00 % | 21 % |
| Intruder | present | 30,00 % | 36 % |
| Intruder | uncertainty | 0,00 % | 44 % |
| Alarm | off | 70,00 % | 0 % |
| Alarm | on | 30,00 % | 100 % |
| Alarm | uncertainty | 0,00 % | 0 % |
| Dog | quiet | 50,00 % | 28 % |
| Dog | barks | 50,00 % | 49 % |
| Dog | uncertainty | 0,00 % | 23 % |

Uma rede bayesiana comum diria que agora um intruso tem 67 % de chance (0,3 × 2/3 dividido por 0,7 × 1/7 +
0,3 × 2/3). A SBN diz algo mais honesto: a crença em um intruso (36 %) agora é maior que a crença em nenhum
intruso (21 %), mas 44 % é incerteza, porque até agora o alarme só disparou em três noites. Mais noites de
dados a diminuem.

Para voltar e mudar a rede, clique em **Retornar ao modo de edição** (*Return to edit mode*, o lápis).

## Problemas conhecidos

- [#296](https://github.com/UnBBayes/unbbayes/issues/296): a janela não deixa escolher a semente nem o número
  de amostras de Monte-Carlo SBN, então os resultados mudam a cada execução. A API deixa (`setSeed`,
  `setMaxIterations`, desde o SBN 0.2.0, [#561](https://github.com/UnBBayes/unbbayes/issues/561)).
- [#562](https://github.com/UnBBayes/unbbayes/issues/562): logo após compilar, todos os nós mostram 0 % de
  incerteza até que se propague uma evidência.
- [#563](https://github.com/UnBBayes/unbbayes/issues/563): a aba **Opinion Table** abre baixa demais para
  mostrar a tabela; arraste a barra abaixo dela.
- Os nomes do plug-in (**Opinion Table**, **Monte-Carlo SBN**, **Update original table**) aparecem em inglês em
  qualquer idioma, e a janela Opções Globais não tem parâmetros para o algoritmo
  ([#296](https://github.com/UnBBayes/unbbayes/issues/296)).

## Próximos passos

- [Experimentar as redes bayesianas subjetivas com a API](sbn-api.md): os mesmos passos em
  código Java.
- [Aprender uma rede a partir de dados](aprendizagem.md): de onde contagens como essas podem vir.
