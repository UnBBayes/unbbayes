# Atualizar uma rede com dados novos

Você aprendeu uma rede a partir dos 1.000 pacientes de uma clínica de doenças do tórax. Agora chegam 500
pacientes novos, de uma clínica onde metade dos pacientes visitou a Ásia e a tuberculose é comum entre eles. O
plug-in de aprendizagem incremental compara os casos novos com as contagens guardadas da última vez, muda a
estrutura onde os dados mudaram e aprende novas tabelas de probabilidade. Leva uns quinze minutos.

*In English: [Update a network with new data](../tutorials/incremental-learning.md).
Sem o editor, em código Java:
[Atualizar uma rede com dados novos com a API](aprendizagem-incremental-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e faça
[Aprender uma rede a partir de dados](aprendizagem.md): este tutorial parte da rede aprendida lá. Os nomes de
menus e botões abaixo são os da interface em português; entre parênteses, os da interface em inglês. Algumas
janelas do módulo de aprendizagem ainda aparecem em inglês em qualquer idioma
([#492](https://github.com/UnBBayes/unbbayes/issues/492)).

<!-- tutorial-test: unbbayes.docs.IncrementalLearningPageTest -->
<!-- The test runs the two updates with the same files, then reads the added arcs, the probabilities and the
     probabilities given Asia = Visit from this page and from docs/tutorials/incremental-learning.md (#415, #443). -->

!!! success "Verificado por um teste"
    Os arcos acrescentados e cada probabilidade desta página são recalculados a partir dos arquivos de exemplo a
    cada build por
    [`IncrementalLearningPageTest`](../../modules/unbbayes.learning.incrementalLearning/src/test/java/unbbayes/docs/IncrementalLearningPageTest.java):
    os números que você vê são os que o UnBBayes calcula.

## Instale o plug-in de aprendizagem incremental

A aprendizagem incremental é um plug-in e precisa do plug-in de aprendizagem. Na
[página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.learning-<versão>-dist.zip` e `unbbayes.learning.incrementalLearning-<versão>-dist.zip` e descompacte
os dois na pasta `plugins/` da sua pasta do UnBBayes. Abra o UnBBayes de novo: o menu **Ferramentas**
(*Tools*) passa a ter **Aprendizagem Incremental** (*Incremental Learning*), ao lado de **Aprendizagem**.

**Arquivo > Abrir** (*File > Open*) de uma rede continua abrindo-a no editor de redes. Antes da versão 1.2.6, com
este plug-in instalado, ele perguntava "Houve conflito de módulos/plugins." e oferecia *Incremental
Learning* ou *Probabilistic Network* ([#1943](https://github.com/UnBBayes/unbbayes/issues/1943)). A aprendizagem
incremental agora só abre os seus arquivos por **Ferramentas > Aprendizagem Incremental**.

## Como funciona

A aprendizagem incremental guarda um **conjunto de fronteira** (*frontier set*): para cada nó, as contagens
dos dados para os pais atuais e para cada pequena mudança deles (um pai a mais, um pai a menos). Cada
atualização:

1. compara os casos novos com as contagens guardadas, nó a nó. Se as contagens de um nó parecem as mesmas (um
   teste parecido com o de Kolmogorov-Smirnov), os pais dele ficam;
2. senão, escolhe, entre as mudanças guardadas dos pais desse nó, a de melhor pontuação, desde que não crie um
   ciclo. A pontuação é a MDL, com os casos
   guardados e os novos juntos;
3. aprende as tabelas de probabilidade da nova estrutura a partir dos casos novos e guarda as contagens dos
   casos novos como o próximo conjunto de fronteira.

Por isso a primeira atualização de uma rede não tem com o que comparar: só guarda as contagens. Você salva o
conjunto de fronteira (um arquivo `.obj`) ao lado da rede e entrega os dois à próxima atualização.

## Os dados

A pasta do plug-in tem, entre outros exemplos, estes três arquivos
(`plugins/unbbayes.learning.incrementalLearning-<versão>/examples/` na sua pasta do UnBBayes,
[`modules/unbbayes.learning.incrementalLearning/examples/`](../../modules/unbbayes.learning.incrementalLearning/examples/)
no código-fonte):

| Arquivo | O que é |
|---|---|
| `Chest_Clinic_learned.net` | A rede de [Aprender uma rede a partir de dados](aprendizagem.md), aprendida de `Chest_Clinic.txt` com GES e BIC, com o seu arco tracejado Cance → Fumante invertido para Fumante → Cance, como aquela página mostra; é a mesma rede que o K2 e o MDL dão na ordem das colunas. Se você salvou a sua, pode usá-la. |
| `Chest_Clinic.txt` | Os 1.000 pacientes de onde ela veio (descritos em [Os dados](aprendizagem.md#os-dados)). |
| `Chest_Clinic_new_cases.txt` | 500 pacientes novos, com as mesmas colunas. |

Os pacientes novos foram sorteados da rede *Asia* com duas mudanças: metade deles visitou a Ásia (1,1 % em
`Chest_Clinic.txt`) e 30 % desses têm tuberculose (5 % na *Asia*).

## 1. Guarde as contagens dos primeiros dados

1. Escolha **Ferramentas > Aprendizagem Incremental** (*Tools > Incremental Learning*).
2. A primeira janela de arquivo, **Selecione o arquivo de rede** (*Choose the network file*), pede a rede a
   atualizar: abra `Chest_Clinic_learned.net`.

![A janela de arquivo "Selecione o arquivo de rede"](../assets/tutorials/incremental-learning-pt/light/01-network-file.png#only-light)
![A janela de arquivo "Selecione o arquivo de rede"](../assets/tutorials/incremental-learning-pt/dark/01-network-file.png#only-dark)

3. A segunda, **Selecione o conjunto de fronteira.** (*Choose the frontier set*), pede as contagens da última
   atualização. Ainda não há nenhuma: clique em **Cancelar** (*Cancel*).

![A janela de arquivo "Selecione o conjunto de fronteira.", com Abrir e Cancelar](../assets/tutorials/incremental-learning-pt/light/02-frontier-set.png#only-light)
![A janela de arquivo "Selecione o conjunto de fronteira.", com Abrir e Cancelar](../assets/tutorials/incremental-learning-pt/dark/02-frontier-set.png#only-dark)

4. A terceira, **Selecione o conjunto de treinamento.** (*Choose the training set*), pede os dados: abra
   `Chest_Clinic.txt`, os dados de onde a rede foi aprendida.

![A janela de arquivo "Selecione o conjunto de treinamento."](../assets/tutorials/incremental-learning-pt/light/03-training-set.png#only-light)
![A janela de arquivo "Selecione o conjunto de treinamento."](../assets/tutorials/incremental-learning-pt/dark/03-training-set.png#only-dark)

5. Como em [Aprender uma rede a partir de dados](aprendizagem.md#1-escolha-os-dados-e-as-variáveis), responda
   **Não** (No) a *Este é um arquivo compactado (uma coluna conta quantas vezes cada linha ocorre)?* e depois
   mantenha todas as colunas (**OK**).
6. A janela **Edição da Rede de Aprendizagem** (*Edit the Learned Network*) mostra a estrutura: os mesmos arcos da rede, porque não havia com o que
   comparar. Alguns nós ficam fora de vista à direita: role ou aumente a janela
   ([#491](https://github.com/UnBBayes/unbbayes/issues/491)). Clique no segundo botão da barra,
   **Rebuild net structure and return to edit mode**.

![A janela Edição da Rede de Aprendizagem com os arcos da rede aprendida](../assets/tutorials/incremental-learning-pt/light/04-structure.png#only-light)
![A janela Edição da Rede de Aprendizagem com os arcos da rede aprendida](../assets/tutorials/incremental-learning-pt/dark/04-structure.png#only-dark)

7. A rede abre, compilada, como **learned net**, e uma janela pergunta onde salvá-la, **Armazenar arquivo de
   rede** (*Save the network file*): salve-a como `clinica.net`.

![A janela da learned net atrás da janela "Armazenar arquivo de rede"](../assets/tutorials/incremental-learning-pt/light/05-save-network.png#only-light)
![A janela da learned net atrás da janela "Armazenar arquivo de rede"](../assets/tutorials/incremental-learning-pt/dark/05-save-network.png#only-dark)

8. A última, **Armazenar conjunto de fronteira** (*Save the frontier set*), salva as contagens: salve-as como
   `clinica.obj`.

![A janela "Armazenar conjunto de fronteira"](../assets/tutorials/incremental-learning-pt/light/06-save-frontier-set.png#only-light)
![A janela "Armazenar conjunto de fronteira"](../assets/tutorials/incremental-learning-pt/dark/06-save-frontier-set.png#only-dark)

## 2. Atualize a rede com os casos novos

1. Feche a janela **learned net** e escolha **Ferramentas > Aprendizagem Incremental** de novo.
2. Abra `clinica.net` como arquivo de rede, `clinica.obj` como conjunto de fronteira e
   `Chest_Clinic_new_cases.txt` como conjunto de treinamento. Responda **Não** (No) à
   pergunta do arquivo compactado e mantenha todas as colunas (**OK**).
3. A janela **Edição da Rede de Aprendizagem** agora mostra dois arcos novos, chegando em Asia e em Tuberculose. Clique
   em **Rebuild net structure and return to edit mode**.

![A janela Edição da Rede de Aprendizagem com os arcos Tuberculose para Asia e Dispneia para Tuberculose](../assets/tutorials/incremental-learning-pt/light/07-structure.png#only-light)
![A janela Edição da Rede de Aprendizagem com os arcos Tuberculose para Asia e Dispneia para Tuberculose](../assets/tutorials/incremental-learning-pt/dark/07-structure.png#only-dark)

A atualização acrescenta estes arcos e mantém os outros sete:

| De | Para |
|---|---|
| Tuberculose | Asia |
| Dispneia | Tuberculose |

Asia, Tuberculose, TbOrca e XRay não passaram no teste: as contagens novas diferem das guardadas. Asia e
Tuberculose ganharam um pai novo; TbOrca e XRay mantiveram os seus, que continuaram com a melhor pontuação.

- `Tuberculose → Asia`: nos casos novos, tuberculose e visita à Ásia andam juntas. O arco vai da tuberculose
  para a visita, não da causa para o efeito: as duas direções dizem a mesma dependência, e a aprendizagem só
  vê a dependência.
- `Dispneia → Tuberculose`: na rede *Asia*, a tuberculose causa dispneia através de TbOrca, mas a rede
  aprendida não tem arco de TbOrca para Dispneia (veja
  [Confira a estrutura aprendida](aprendizagem.md#3-confira-a-estrutura-aprendida)); este arco devolve a
  dependência.

4. Salve a rede como `clinica-atualizada.net` e o conjunto de fronteira como `clinica-atualizada.obj`.

![A rede atualizada: Asia Visit 51,37 %, Tuberculose Present 13,66 %](../assets/tutorials/incremental-learning-pt/light/08-updated.png#only-light)
![A rede atualizada: Asia Visit 51,37 %, Tuberculose Present 13,66 %](../assets/tutorials/incremental-learning-pt/dark/08-updated.png#only-dark)

As tabelas da rede atualizada são aprendidas só dos 500 casos novos
([#567](https://github.com/UnBBayes/unbbayes/issues/567)):

| Nó | Estado | Antes | Depois dos casos novos |
|---|---|---|---|
| Asia | Visit | 1,10 % | 51,37 % |
| Tuberculose | Present | 0,70 % | 13,66 % |
| Fumante | Smoker | 48,70 % | 47,61 % |
| Cance | Present | 5,98 % | 4,96 % |
| TbOrca | True | 6,53 % | 17,28 % |
| XRay | Abnormal | 12,21 % | 22,09 % |
| Bronquite | Present | 43,92 % | 45,63 % |
| Dispneia | Present | 41,67 % | 48,23 % |

*Antes* é a rede de [Aprender uma rede a partir de dados](aprendizagem.md#4-aprenda-as-probabilidades-e-use-a-rede).

## 3. Pergunte sobre um paciente que visitou a Ásia

Na árvore de evidências, em **Asia**, dê um duplo clique em **Visit** e clique em **Propagar as evidências**
(*Propagate evidence*).

![Depois de Asia = Visit e Propagar as evidências: Tuberculose Present com 25,43 %](../assets/tutorials/incremental-learning-pt/light/09-visit.png#only-light)
![Depois de Asia = Visit e Propagar as evidências: Tuberculose Present com 25,43 %](../assets/tutorials/incremental-learning-pt/dark/09-visit.png#only-dark)

| Nó | Estado | Antes, dado Asia = Visit | Depois, dado Asia = Visit |
|---|---|---|---|
| Tuberculose | Present | 0,70 % | 25,43 % |

Antes da atualização, a rede não tinha arco em Asia, então uma visita não dizia nada sobre tuberculose. A rede
atualizada dá 25,43 %, perto dos 30 % com que os pacientes novos foram sorteados; 500 casos deixam algum erro.

## Problemas conhecidos

- [#491](https://github.com/UnBBayes/unbbayes/issues/491): a janela **Edição da Rede de Aprendizagem** é pequena para a
  rede; role ou aumente a janela.
- [#492](https://github.com/UnBBayes/unbbayes/issues/492): os botões da janela **Edição da Rede de
  Aprendizagem** e o título **learned net** aparecem em inglês em qualquer idioma.
- [#567](https://github.com/UnBBayes/unbbayes/issues/567): as tabelas e o conjunto de fronteira salvo vêm só
  do último lote de casos, não de todos os casos vistos até agora.
- Antes da Aprendizagem Incremental 1.2.5, uma atualização podia dar a dois nós um ao outro como pai
  ([#543](https://github.com/UnBBayes/unbbayes/issues/543)), salvava a rede antiga em vez da atualizada
  ([#544](https://github.com/UnBBayes/unbbayes/issues/544)) e as janelas de salvar diziam **Abrir**
  ([#545](https://github.com/UnBBayes/unbbayes/issues/545)).

## Próximos passos

- [Atualizar uma rede com dados novos com a API](aprendizagem-incremental-api.md): os
  mesmos passos em código Java.
- [Learning](../wiki/unbbayes-learning.md) (em inglês): os outros algoritmos de aprendizagem.
