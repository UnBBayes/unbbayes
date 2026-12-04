# Experimentar redes lógicas de Markov

Uma rede lógica de Markov (MLN, *Markov logic network*) é um conjunto de fórmulas lógicas, cada uma com um
peso: quanto maior o peso, menos provável é um mundo que viola a fórmula. O plug-in MLN abre uma rede dessas,
com suas evidências e perguntas, numa janela do UnBBayes, e roda o [Tuffy](http://i.stanford.edu/hazy/tuffy/)
sobre ela. Aqui você carrega o exemplo clássico dos *fumantes* e examina seus predicados, fórmulas e evidências.
Leva uns cinco minutos.

*In English: [Try Markov logic networks](../tutorials/mln.md).
Sem o editor, em código Java (em inglês): [Read a Markov logic network with the API](../tutorials/mln-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md). Os nomes de menus abaixo são os da interface em
português; entre parênteses, os da interface em inglês. A janela do plug-in MLN aparece em inglês em qualquer
idioma ([#512](https://github.com/UnBBayes/unbbayes/issues/512)).

!!! warning "Experimental"
    O plug-in MLN é experimental: funciona só em parte, e sua janela está apenas em inglês. A inferência
    (**Infer**) precisa de um servidor de banco de dados PostgreSQL, que esta página não cobre; veja
    [Problemas conhecidos](#problemas-conhecidos).

<!-- tutorial-test: unbbayes.docs.MlnPageTest -->
<!-- The test loads the same three files into the MLN window's panel, reads the tree it builds, and checks the
     branches, predicates and formulas tables of this page and of docs/tutorials/mln.md (#503, #443). -->

!!! success "Verificado por um teste"
    Os predicados, fórmulas, pesos e contagens desta página são lidos do exemplo a cada build por
    [`MlnPageTest`](../../modules/unbbayes.prs.mln/src/test/java/unbbayes/docs/MlnPageTest.java), do mesmo jeito
    que a janela do MLN os lê: os números que você vê são os que o UnBBayes mostra.

## Instale o plug-in MLN

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.mln-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes. Abra o
UnBBayes a partir da pasta dele (entre nela com `cd` e execute o UnBBayes; veja
[Problemas conhecidos](#problemas-conhecidos)). O menu **Ferramentas** (*Tools*) passa a ter **MLN**.

## O exemplo

A pasta do plug-in tem exemplos em `samples/` (`plugins/unbbayes.prs.mln-<versão>/samples/` na sua pasta do
UnBBayes, [`modules/unbbayes.prs.mln/samples/`](../../modules/unbbayes.prs.mln/samples/) no código-fonte).
Esta página usa `samples/smoke`, três arquivos de texto:

- `prog.mln`, o programa: os predicados e as fórmulas com pesos. *Fumar causa câncer* e *amigos fumam igual*
  estão escritas como cláusulas, em que `!` é *não* e `v` é *ou*: `!Smokes(a1) v Cancer(a1)` se lê "a1 não fuma,
  ou a1 tem câncer".
- `evidence.db`, o que se sabe: quem é amigo de quem, e quem fuma.
- `query.db`, a pergunta: `Smokes`, para as pessoas cujo hábito de fumar não se conhece.

## 1. Abra a janela do MLN

Escolha **Ferramentas > MLN** (*Tools > MLN*). Abre-se a janela **Tuffy-UnBBayes**: à esquerda, os arquivos e uma
árvore com o que eles contêm; à direita, o tipo de inferência, o botão **Infer** e três abas, **Inference**,
**MLN** (o texto do programa) e **Parameters** (as configurações do Tuffy).

![A janela Tuffy-UnBBayes vazia: MLN File, Evidency File e Query File, cada um com botões Load e Save; Inference Type Dual e o botão Infer desabilitado](../assets/tutorials/mln-pt/light/01-window.png#only-light)
![A janela Tuffy-UnBBayes vazia: MLN File, Evidency File e Query File, cada um com botões Load e Save; Inference Type Dual e o botão Infer desabilitado](../assets/tutorials/mln-pt/dark/01-window.png#only-dark)

## 2. Carregue o exemplo

1. Ao lado de **MLN File**, clique em **Load** e abra `samples/smoke/prog.mln`.
2. Ao lado de **Evidency File** (*arquivo de evidências*), clique em **Load** e abra `samples/smoke/evidence.db`.
3. Ao lado de **Query File**, clique em **Load** e abra `samples/smoke/query.db`. O botão **Infer** fica
   habilitado.
4. A aba **tree2**, à esquerda, lista o que os arquivos contêm. Dê um clique duplo em **Predicates**,
   **Formulas** e **Evidences** para abri-los. Clique na aba **MLN**, à direita, para ver o texto do programa.

![O exemplo carregado: a árvore lista 3 predicados, 3 fórmulas e 8 evidências; a aba MLN mostra prog.mln](../assets/tutorials/mln-pt/light/02-loaded.png#only-light)
![O exemplo carregado: a árvore lista 3 predicados, 3 fórmulas e 8 evidências; a aba MLN mostra prog.mln](../assets/tutorials/mln-pt/dark/02-loaded.png#only-dark)

| Ramo | Itens |
|---|---|
| Predicates (predicados) | 3 |
| Formulas (fórmulas) | 3 |
| Evidences (evidências) | 8 |

Os predicados, cada um com o tipo dos seus argumentos. Um `*` marca um predicado de *mundo fechado*: o que as
evidências não dizem é falso.

| Predicado | Neste exemplo |
|---|---|
| `*Friends(person, person)` | só evidência: quem é amigo de quem |
| `Smokes(person)` | conhecido para algumas pessoas, perguntado para as outras |
| `Cancer(person)` | fora das evidências |

As fórmulas, com seus pesos:

| Peso | Fórmula | Significado |
|---|---|---|
| 0,5 | `!Smokes(a1) v Cancer(a1)` | fumar causa câncer |
| 0,4 | `!Friends(a1,a2) v !Smokes(a1) v Smokes(a2)` | o amigo de um fumante fuma |
| 0,4 | `!Friends(a1,a2) v !Smokes(a2) v Smokes(a1)` | e vice-versa |

As evidências dizem que Anna é amiga de Bob, Edward e Frank, Edward de Frank, e Gary de Helen mas não de Frank;
Anna e Edward fumam. A pergunta é se os outros fumam: Bob e Frank são amigos de fumantes, Gary e Helen não, e as
fórmulas pesam isso.

## 3. Inferência (precisa de PostgreSQL)

**Infer** roda o Tuffy com o **Inference Type** escolhido acima dele (*Dual*, *Marginal* ou *MAP Inference*), e
a resposta aparece na aba **Inference**. O Tuffy guarda seu trabalho num banco de dados PostgreSQL, configurado
em `plugins/unbbayes.prs.mln-<versão>/configuration.properties` (`jdbc`, `user`, `password`). Sem um servidor
PostgreSQL, **Infer** só mostra um erro:

![Depois de Infer sem servidor de banco de dados: o erro "Connection to the database fail! Verify the configuration.properties file."](../assets/tutorials/mln-pt/light/03-infer.png#only-light)
![Depois de Infer sem servidor de banco de dados: o erro "Connection to the database fail! Verify the configuration.properties file."](../assets/tutorials/mln-pt/dark/03-infer.png#only-dark)

Esta página para aqui: a inferência ainda não é testada ([#511](https://github.com/UnBBayes/unbbayes/issues/511)).

## Problemas conhecidos

- [#511](https://github.com/UnBBayes/unbbayes/issues/511): **Infer** precisa de um servidor PostgreSQL, e nem a
  janela nem o plug-in avisam; sem ele, o erro acima.
- [#509](https://github.com/UnBBayes/unbbayes/issues/509): se o UnBBayes não for aberto a partir da pasta dele,
  **Ferramentas > MLN** mostra antes *MLN Plugin Directory not found! Can't find parameters.txt file.* Clique em
  **OK**: a janela abre mesmo assim, mas a aba **Parameters** fica vazia.
- [#512](https://github.com/UnBBayes/unbbayes/issues/512): a janela está em inglês em qualquer idioma, com erros
  (*Evidency*) e nomes pouco claros (as abas **tree** e **tree2**; só **tree2** lista algo).
- [#318](https://github.com/UnBBayes/unbbayes/issues/318): `configuration.properties` vem com uma senha de banco
  de dados; troque-a pela sua.

## Próximos passos

- [Read a Markov logic network with the API](../tutorials/mln-api.md) (em inglês): ler o mesmo programa em
  código Java.
- Os outros exemplos em `samples/` (`cse`, `ie`, `class`; veja `samples/USAGE.txt`) são MLNs maiores do projeto
  Alchemy.
