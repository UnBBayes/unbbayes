# Aprender uma árvore de decisão com o UnBMiner

!!! warning "Experimental"
    O plug-in de mineração de dados (UnBMiner) é **experimental**: funciona para os passos desta página, mas
    partes dele são antigas, não traduzidas ou quebradas (veja [Problemas conhecidos](#problemas-conhecidos)).
    Ele é testado como os plug-ins suportados, então os números abaixo estão certos, mas espere arestas.

O UnBMiner é a bancada de mineração de dados do UnBBayes: árvores de decisão, Bayes ingênuo, aprendizagem de
redes bayesianas, redes neurais e ferramentas para preparar e avaliar dados. Nesta página você entrega a ele
14 dias de tempo e se houve jogo em cada um, e ele aprende uma árvore de decisão ID3 que diz quando jogar.
Depois você percorre a árvore para decidir sobre um dia novo. Leva uns cinco minutos.

*In English: [Learn a decision tree with UnBMiner](../tutorials/data-mining.md).
Sem o editor, em código Java: [Aprender uma árvore de decisão com a API](mineracao-de-dados-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md). Os nomes de menus e botões abaixo são os da
interface em português; entre parênteses, os da interface em inglês. Parte do UnBMiner aparece em inglês em
qualquer idioma ([#517](https://github.com/UnBBayes/unbbayes/issues/517)).

<!-- tutorial-test: unbbayes.docs.DataMiningPageTest -->
<!-- The test reads the same file, recomputes the gains table and learns the tree with ID3, then reads both
     tables from this page and from docs/tutorials/data-mining.md and checks them (#507, #443). -->

!!! success "Verificado por um teste"
    Os ganhos de informação e a árvore aprendida desta página são recalculados a partir de
    `weather.nominal.arff` a cada build por
    [`DataMiningPageTest`](../../modules/unbbayes.datamining/src/test/java/unbbayes/docs/DataMiningPageTest.java):
    os números que você vê são os que o UnBBayes calcula.

## Instale o plug-in de mineração de dados

O UnBMiner é um plug-in e precisa do plug-in de aprendizagem. Na
[página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.datamining-<versão>-dist.zip` e `unbbayes.learning-<versão>-dist.zip` e descompacte os dois na pasta
`plugins/` da sua pasta do UnBBayes. Abra o UnBBayes de novo: o menu **Ferramentas** (*Tools*) passa a ter
**Data Mining Project**.

### Encontre o plug-in

Abra o menu **Ferramentas** (*Tools*): **Data Mining Project** tem seu próprio ícone, um banco de dados com uma lupa, ao lado dos itens do plug-in de aprendizagem. Desde o plug-in de mineração de dados 1.3.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![O menu Ferramentas com Data Mining Project e seu ícone](../assets/tutorials/data-mining-pt/light/00-menu.png#only-light)
![O menu Ferramentas com Data Mining Project e seu ícone](../assets/tutorials/data-mining-pt/dark/00-menu.png#only-dark)

## Os dados

A pasta do plug-in tem o exemplo `examples/weather.nominal.arff`
(`plugins/unbbayes.datamining-<versão>/examples/` na sua pasta do UnBBayes,
[`modules/unbbayes.datamining/examples/weather.nominal.arff`](../../modules/unbbayes.datamining/examples/weather.nominal.arff)
no código-fonte). É o conjunto clássico do "jogar golfe" no formato ARFF do Weka: um cabeçalho que nomeia cada
atributo e seus valores, depois um dia por linha. Os nomes estão em inglês: *outlook* (céu: *sunny*
ensolarado, *overcast* nublado, *rainy* chuvoso), *temperature* (temperatura), *humidity* (umidade),
*windy* (vento) e *play* (jogar).

```text
@attribute outlook {sunny, overcast, rainy}
@attribute temperature {hot, mild, cool}
@attribute humidity {high, normal}
@attribute windy {TRUE, FALSE}
@attribute play {yes, no}

@data
sunny,hot,high,FALSE,no
sunny,hot,high,TRUE,no
overcast,hot,high,FALSE,yes
...
```

São 14 dias: houve jogo em 9 e não houve em 5. O último atributo, `play`, é a *classe*, aquele que a árvore
aprende a prever a partir dos outros quatro.

## 1. Abra o UnBMiner e o classificador ID3

1. Escolha **Ferramentas > Data Mining Project** (*Tools > Data Mining Project*). A janela **UnBMiner** abre
   dentro do UnBBayes, com menus próprios: **Selecione Programa** (*Select Program*) lista as ferramentas.

    ![A janela do UnBMiner, vazia, com os menus Selecione Programa, Exibir, Opções globais, Janela e Ajuda](../assets/tutorials/data-mining-pt/light/01-unbminer.png#only-light)
    ![A janela do UnBMiner, vazia, com os menus Selecione Programa, Exibir, Opções globais, Janela e Ajuda](../assets/tutorials/data-mining-pt/dark/01-unbminer.png#only-dark)

2. Escolha **Selecione Programa > ID3 Classifier**. A janela **Id3 Classifier** abre.
3. Clique no primeiro botão da barra de ferramentas, **Abre um arquivo** (*Open a file*), e abra
   `weather.nominal.arff`.
4. A janela **Escolha dos Tipos de Atributos** (*Attribute Type Chooser*) mostra as primeiras linhas do
   arquivo e o tipo de cada atributo: todos são *nominal* (uma lista fixa de valores), o que o ID3 exige.
   Clique em **OK**.

    ![A Escolha dos Tipos de Atributos sobre a janela Id3 Classifier: um tipo e uma caixa String por atributo, os primeiros dias do arquivo, OK e Cancelar](../assets/tutorials/data-mining-pt/light/02-types.png#only-light)
    ![A Escolha dos Tipos de Atributos sobre a janela Id3 Classifier: um tipo e uma caixa String por atributo, os primeiros dias do arquivo, OK e Cancelar](../assets/tutorials/data-mining-pt/dark/02-types.png#only-dark)

5. A aba **Atributos** (*Attributes*) mostra a classe, **play**, com os valores *yes* e *no*, e os outros
   quatro atributos. **Selecione Classe** (*Select Class*) escolhe a classe; mantenha **play**.

    ![A aba Atributos: Selecione Classe = play; Classe = play com yes e no; os atributos outlook, temperature, humidity e windy](../assets/tutorials/data-mining-pt/light/03-attributes.png#only-light)
    ![A aba Atributos: Selecione Classe = play; Classe = play com yes e no; os atributos outlook, temperature, humidity e windy](../assets/tutorials/data-mining-pt/dark/03-attributes.png#only-dark)

## 2. Aprenda a árvore

Clique no segundo botão da barra de ferramentas, **Constrói uma Árvore de decisão** (*Learn a decision
tree*), ou em **Aprendizagem > Construir Árvore de Decisão** (*Learning > Learn Decision Tree*). O UnBMiner
aprende a árvore e a mostra na aba **Inferência** (*Inference*).

![A aba Inferência: a árvore aprendida, com outlook na raiz](../assets/tutorials/data-mining-pt/light/04-tree.png#only-light)
![A aba Inferência: a árvore aprendida, com outlook na raiz](../assets/tutorials/data-mining-pt/dark/04-tree.png#only-dark)

O ID3 constrói a árvore de cima para baixo. Em cada nó ele divide pelo atributo de maior *ganho de
informação*: quanto conhecer aquele atributo reduz a incerteza (a entropia) sobre a classe. Nos 14 dias, os
ganhos são:

| Atributo | Ganho de informação (bits) |
|---|---|
| outlook | 0,247 |
| temperature | 0,029 |
| humidity | 0,152 |
| windy | 0,048 |

Por isso `outlook` fica na raiz. Depois o ID3 faz o mesmo dentro de cada ramo, só com os dias daquele ramo,
até que todos os dias de um ramo tenham a mesma classe. A árvore aprendida tem cinco folhas:

| Ramo | Decisão | Dias |
|---|---|---|
| outlook = rainy, windy = FALSE | play = yes | 3 |
| outlook = rainy, windy = TRUE | play = no | 2 |
| outlook = overcast | play = yes | 4 |
| outlook = sunny, humidity = normal | play = yes | 2 |
| outlook = sunny, humidity = high | play = no | 3 |

O número entre parênteses depois de cada folha, na janela, é o número de dias que chegam a ela; somados, são
os 14 dias. A temperatura não aparece na árvore: depois que você sabe o céu, o vento e a umidade, ela não
acrescenta nada.

## 3. Decida sobre um dia novo

Amanhã vai fazer sol, frio, umidade alta e vento. Vai ter jogo?

À direita da aba **Inferência**, o UnBMiner mostra os ramos do nó selecionado como botões. Clique em
**outlook = sunny** e depois em **humidity = high**. A árvore chega à folha **play = no (3.0)**, e o painel
**Mensagens** (*Messages*), embaixo, lista os passos. Temperatura e vento não importam num dia de sol.
**Voltar** (*Back*) sobe um nível.

![A árvore percorrida até humidity = high: a folha play = no (3.0) em vermelho, o botão Voltar e os passos em Mensagens](../assets/tutorials/data-mining-pt/light/05-walk.png#only-light)
![A árvore percorrida até humidity = high: a folha play = no (3.0) em vermelho, o botão Voltar e os passos em Mensagens](../assets/tutorials/data-mining-pt/dark/05-walk.png#only-dark)

Para guardar a árvore, escolha **Arquivo > Salvar Modelo ...** (*File > Save Model ...*): ele salva um
arquivo `.id3` que **Arquivo > Abrir Modelo ...** (*File > Open Model ...*) lê de volta.

## 4. Treine uma rede neural com os mesmos dias

O UnBMiner também aprende uma *rede neural* a partir do mesmo arquivo. O gráfico de treinamento mostra como o
erro da rede cai enquanto ela aprende.

1. Na janela do UnBMiner, escolha **Selecione Programa > Rede Neural** (*Select Program > Neural Network*). A
   janela **Backpropagation Neural Network** se abre.
2. Clique no primeiro botão da barra de ferramentas (*Abrir arquivo de treinamento*), abra `weather.nominal.arff` de novo e clique em
   **OK** no diálogo dos tipos de atributo. A aba **Configurações** mostra a classe, **play**, seus valores e os
   outros atributos, com a taxa de aprendizagem, o momento e a função de ativação à esquerda. Mantenha os
   valores padrão.

![A janela Backpropagation Neural Network, aba Configurações: taxa de aprendizagem 0.3, momento 0.2, função de ativação sigmoide; classe play com yes e no; os atributos outlook, temperature, humidity e windy](../assets/tutorials/data-mining-pt/light/06-nn-settings.png#only-light)
![A janela Backpropagation Neural Network, aba Configurações: taxa de aprendizagem 0.3, momento 0.2, função de ativação sigmoide; classe play com yes e no; os atributos outlook, temperature, humidity e windy](../assets/tutorials/data-mining-pt/dark/06-nn-settings.png#only-dark)

3. Clique no segundo botão da barra de ferramentas (*Aprender dados*). O UnBMiner treina a rede e abre a aba
   **Gráfico de treinamento**: o erro quadrado médio de cada *época* (uma passada pelos 14 dias). O erro começa
   perto de 0,25 e cai para perto de 0 nas primeiras cem épocas; o treino para depois de 400 épocas, o tempo de
   treino padrão (**Opções > Opções avançadas...**). Os pesos iniciais são aleatórios, então a sua curva sai um
   pouco diferente.

![A aba Gráfico de treinamento: Erro Quadrado Médio X Época, uma curva que cai de cerca de 0,25 para quase 0, em 400 épocas](../assets/tutorials/data-mining-pt/light/07-nn-chart.png#only-light)
![A aba Gráfico de treinamento: Erro Quadrado Médio X Época, uma curva que cai de cerca de 0,25 para quase 0, em 400 épocas](../assets/tutorials/data-mining-pt/dark/07-nn-chart.png#only-dark)

O gráfico é do próprio UnBMiner e acompanha o tema claro ou escuro (desde o plug-in de mineração de dados 1.3.0;
antes era um gráfico PtPlot branco nos dois temas). Os botões ajustam os eixos aos pontos, voltam os eixos ao
início, mostram ou escondem a grade e imprimem o gráfico. A aba **Inferência** classifica então um dia novo com
a rede treinada.

## As outras ferramentas do UnBMiner

O menu **Selecione Programa** tem mais ferramentas. Elas tinham uma ajuda JavaHelp própria, removida na
4.37.57 ([#449](https://github.com/UnBBayes/unbbayes/issues/449)); os botões de **Ajuda** delas agora abrem
este site. Em resumo:

| Ferramenta (Selecione Programa) | O que faz |
|---|---|
| **InitializePreprocessors** (o pré-processador; o nome é um bug, [#517](https://github.com/UnBBayes/unbbayes/issues/517)) | Prepara um conjunto de dados antes da aprendizagem: escolhe os atributos a manter, discretiza atributos numéricos em intervalos de mesma largura ou mesma frequência e faz amostragem das instâncias. Salva o resultado em ARFF ou texto. |
| **ID3 Classifier** | Esta página. Aprende uma árvore de decisão pelo ganho de informação; só atributos nominais (discretize os numéricos antes). |
| **C4.5 Classifier** | O sucessor do ID3: divide pela *razão de ganho*, que não favorece atributos com muitos valores; trata atributos numéricos (escolhe um limiar) e valores ausentes, e poda a árvore com um nível de confiança para evitar sobreajuste. |
| **Naive Bayes Classifier** | Aprende P(classe) e P(atributo \| classe) para cada atributo a partir de contagens, supondo os atributos independentes dada a classe, e classifica pela classe mais provável. Mostra o modelo como uma rede bayesiana. Veja [Problemas conhecidos](#problemas-conhecidos). |
| **Bayesian Learning** | Aprende uma rede bayesiana inteira (estrutura e tabelas) a partir dos dados. Abre as janelas do plug-in de aprendizagem, como **Ferramentas > Aprendizagem**: veja [Aprender uma rede a partir de dados](aprendizagem.md). A versão antiga do próprio UnBMiner nunca funcionou e foi removida ([#381](https://github.com/UnBBayes/unbbayes/issues/381)). |
| **Combinatorial Neural Model** | CNM: uma rede neural cuja camada oculta tem um neurônio por combinação de valores de entrada. O treino recompensa e pune as combinações que levam a cada classe; as fortes viram regras legíveis *se ... então* com confiança e suporte. |
| **Neural Network** | Um perceptron de várias camadas treinado por *retropropagação*: o erro nas saídas volta pela rede ajustando os pesos, com taxa de aprendizagem, momento, função de ativação e critério de parada que você define. |
| **Evaluation** | Mede um modelo salvo num conjunto de dados: instâncias classificadas certo e errado com limites de confiança, a matriz de confusão e taxas por classe (verdadeiros e falsos positivos, precisão, revocação). **Avaliação em Lote** (*Batch Evaluation*) faz isso para vários modelos e arquivos. |

## Valores ausentes

Escreva `?` onde falta um valor, num arquivo ARFF ou de texto. Uma palavra numa coluna numérica é um erro que diz a
linha e a coluna. A partir desta versão, uma lacuna nunca é lida como um valor; o que cada ferramenta faz com ela:

| Ferramenta | Uma lacuna nos dados |
|---|---|
| **Pré-processador** (discretização) | Continua ausente: os intervalos vêm dos valores que há. *Frequency (single bin for zeros)* é a exceção: ela faz de `?` um intervalo próprio. |
| **Naive Bayes** e **Combinatorial Neural Model** | A pista ausente fica de fora. |
| **Neural Network** | A pista ausente não soma nada às entradas; a normalização usa os valores que há. |
| **ID3** | Não aprende de um conjunto de dados com lacunas e diz isso. Para classificar uma linha com uma lacuna, segue todos os ramos, cada um valendo tantas linhas quantas ensinaram o ramo. |
| **C4.5** | Aprende de dados com lacunas e classifica uma linha com lacuna como o ID3. |

Uma linha sem a classe fica fora do treino.

## Problemas conhecidos

- [#516](https://github.com/UnBBayes/unbbayes/issues/516): o classificador Bayes ingênuo calcula as
  probabilidades errado: a correção de Laplace é somada uma vez por valor em vez de uma vez por atributo, e
  P(classe) e P(atributo | classe) não somam 1 (P(play = yes) dá 0,625 e P(play = no) 0,333 nestes dados).
  As classificações ficam distorcidas.
- [#519](https://github.com/UnBBayes/unbbayes/issues/519): a **Escolha dos Tipos de Atributos** é estreita
  demais: corta os rótulos e os tipos (*nomi...*) e esconde a última coluna; role-a.
- [#523](https://github.com/UnBBayes/unbbayes/issues/523): os botões de **Ajuda** abrem a referência de
  algoritmos, em inglês, que não fala do UnBMiner; esta página é a mais próxima.
- Avaliar um modelo imprime no console uma linha de depuração com a hora (`instância = 0 hora = ...`, com
  um caractere quebrado) ([#521](https://github.com/UnBBayes/unbbayes/issues/521)).

## Próximos passos

- [Aprender uma árvore de decisão com a API](mineracao-de-dados-api.md): os mesmos passos em código Java, mais
  uma avaliação.
- [Aprender uma rede a partir de dados](aprendizagem.md): aprendizagem de redes bayesianas.
