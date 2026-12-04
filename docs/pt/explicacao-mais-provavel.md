# Encontrar a explicação mais provável

Uma rede bayesiana costuma responder um nó por vez: *qual a chance de câncer de pulmão, dado o raio X?* Às vezes
você quer uma única história que explique tudo de uma vez: *qual combinação de doenças, hábitos e sintomas é a
mais provável, dado o raio X?* Essa combinação é a **explicação mais provável** (MPE, *most probable
explanation*). O oposto, a **explicação menos provável** (LPE, *least probable explanation*), é a combinação
possível porém menos provável, útil para achar casos estranhos. O plug-in *JunctionTreeLPEAlgorithm* acrescenta
as duas ao UnBBayes. Leva uns dez minutos.

*In English: [Find the most probable explanation](../tutorials/most-probable-explanation.md).
Sem o editor, em código Java (em inglês):
[Find the most probable explanation with the API](../tutorials/most-probable-explanation-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): esta página usa a mesma rede *Asia* e a mesma evidência, um
raio X positivo. Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da
interface em inglês. Os nomes dos algoritmos do plug-in aparecem em inglês em qualquer idioma
([#534](https://github.com/UnBBayes/unbbayes/issues/534)).

<!-- tutorial-test: unbbayes.docs.MostProbableExplanationPageTest -->
<!-- The test runs the plug-in's MPE and LPE algorithms on examples/bn/net/asia.net with X = yes, then reads
     the tables of this page and of docs/tutorials/most-probable-explanation.md and checks them (#419, #443). -->

!!! success "Verificado por um teste"
    Cada estado e cada número desta página são recalculados a partir de `asia.net` a cada build por
    [`MostProbableExplanationPageTest`](../../modules/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm/src/test/java/unbbayes/docs/MostProbableExplanationPageTest.java):
    o que você vê é o que o UnBBayes calcula.

## Instale o plug-in

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe dois ZIPs e
descompacte os dois na pasta `plugins/` da sua pasta do UnBBayes:

- `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<versão>-dist.zip`, o plug-in;
- `unbbayes.prs.bn.incrementalJT-<versão>-dist.zip`, a árvore de junção incremental sobre a qual ele é
  construído.

Inicie o UnBBayes de novo. O plug-in não acrescenta menus: os algoritmos dele aparecem no diálogo **Opções
Globais** (*Global Option*) da janela de uma rede (passo 2).

## 1. Abra o exemplo

1. Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `examples/bn/net/asia.net` da sua pasta do
   UnBBayes ([`examples/bn/net/asia.net`](../../examples/bn/net/asia.net) no código-fonte).
2. Com este plug-in instalado, o UnBBayes tem dois leitores de arquivos `.net` e pergunta qual usar
   ([#531](https://github.com/UnBBayes/unbbayes/issues/531)). Mantenha **NET** e clique em **OK**.

![A pergunta "Mais de um componente de E/S é compatível esta extensão de arquivo", com NET escolhido](../assets/tutorials/most-probable-explanation-pt/light/01-io-conflict.png#only-light)
![A pergunta "Mais de um componente de E/S é compatível esta extensão de arquivo", com NET escolhido](../assets/tutorials/most-probable-explanation-pt/dark/01-io-conflict.png#only-dark)

A rede *Asia* abre no modo de edição. Os nós estão descritos em [Sua primeira rede bayesiana](primeira-rede.md#a-história):
`A` visitou a Ásia, `S` fumante, `T` tuberculose, `L` câncer de pulmão, `B` bronquite, `E` tuberculose ou
câncer, `X` raio X positivo e `D` dispneia, cada um `yes` ou `no`.

## 2. Escolha o algoritmo da MPE

1. Na barra de ferramentas da janela da rede, clique em **Opções Globais** (*Global Option*, o ícone de
   engrenagem; passe o mouse sobre os botões para ver os nomes).
2. Na aba **Algoritmo de Inferência** (*Inference Algorithm*), escolha **Maximum a Posteriori**. Os parâmetros
   listam os nós a considerar; deixe todos marcados: uma explicação sobre *todos* os nós é a MPE. (Com alguns
   nós desmarcados, ele encontra os estados mais prováveis só dos nós marcados, o *máximo a posteriori*, MAP.)
3. Clique em **Confirmar** (*Confirm*).

![O diálogo Opções Globais: Maximum a Posteriori escolhido e a lista dos oito nós, todos marcados](../assets/tutorials/most-probable-explanation-pt/light/02-algorithm.png#only-light)
![O diálogo Opções Globais: Maximum a Posteriori escolhido e a lista dos oito nós, todos marcados](../assets/tutorials/most-probable-explanation-pt/dark/02-algorithm.png#only-dark)

Os outros algoritmos do plug-in são **Junction Tree Least PE** (passo 4), **Árvore de Junção (incremental)**
(do plug-in da árvore de junção incremental) e duas explicações de arcos, **Entropy-based arc explanation** e
**Bayes factor arc explanation**. Alguns nomes aparecem cortados no diálogo
([#532](https://github.com/UnBBayes/unbbayes/issues/532)).

## 3. Compile, insira a evidência, leia a explicação

1. Clique em **Compilar árvore de junção** (*Compile Bayesian Network*) na barra de ferramentas. As
   probabilidades são as de sempre: a MPE aparece quando você propaga.
2. O raio X do paciente é positivo: na árvore de evidências, sob **X**, dê um duplo clique em **yes**.
3. Clique em **Propagar as evidências** (*Propagate evidence*).

![Depois de X = yes e Propagar as evidências: em cada nó, um estado está em 100%, o outro abaixo](../assets/tutorials/most-probable-explanation-pt/light/03-mpe.png#only-light)
![Depois de X = yes e Propagar as evidências: em cada nó, um estado está em 100%, o outro abaixo](../assets/tutorials/most-probable-explanation-pt/dark/03-mpe.png#only-dark)

Agora os números não são probabilidades. Em cada nó, o estado em **100 %** é o estado dele na explicação mais
provável. O outro estado mostra quão provável é a melhor explicação *com esse estado*, comparada com a MPE:

| Nó | Estado na MPE | Melhor explicação com o outro estado |
|---|---|---|
| A Visitou a Ásia? | no | 0,97 % |
| S Fumante? | yes | 58,93 % |
| T Tem tuberculose | no | 9,09 % |
| L Tem câncer de pulmão | yes | 58,93 % |
| B Tem bronquite | yes | 58,93 % |
| E Tuberculose ou câncer | yes | 58,93 % |
| D Dispneia? | yes | 58,93 % |

A história mais provável por trás de um raio X positivo é a de um **fumante com câncer de pulmão e bronquite, e
dispneia**, que não foi à Ásia e não tem tuberculose. Leia a outra coluna assim: a melhor história em que o
paciente *não* é fumante é 58,93 % tão provável quanto esta; a melhor história com tuberculose, só 9,09 %.

A barra de status mostra a probabilidade da explicação inteira junto com a evidência. Com a probabilidade da
evidência (de [Sua primeira rede bayesiana](primeira-rede.md), a probabilidade a priori de `X = yes`), você
obtém quão provável é a história depois de conhecido o raio X:

| Probabilidade | Valor |
|---|---|
| A MPE e X = yes (barra de status) | 2,59 % |
| X = yes | 11,03 % |
| A MPE, dado X = yes | 23,51 % |

A MPE é a história mais provável, mas está longe de ser certa: todas as outras juntas são umas três vezes mais
prováveis. Note também que a MPE não é a lista do estado mais provável de cada nó isolado: dado um raio X
positivo, o câncer de pulmão sozinho é um pouco menos provável que o contrário (veja
[Sua primeira rede bayesiana](primeira-rede.md)), e mesmo assim faz parte da história mais provável.

## 4. A explicação menos provável

1. Clique em **Retornar ao modo de edição** (*Return to edit mode*).
2. Clique de novo em **Opções Globais**, escolha **Junction Tree Least PE** e clique em **Confirmar**.
3. Compile, dê um duplo clique em **yes** sob **X** e clique em **Propagar as evidências**.

![Depois de X = yes com Junction Tree Least PE: a barra de status lista a explicação menos provável](../assets/tutorials/most-probable-explanation-pt/light/04-lpe.png#only-light)
![Depois de X = yes com Junction Tree Least PE: a barra de status lista a explicação menos provável](../assets/tutorials/most-probable-explanation-pt/dark/04-lpe.png#only-dark)

A barra de status lista a explicação menos provável, e em cada nó o estado dela é de novo o que está em 100 %
(os outros números não têm um significado simples aqui):

| Nó | Estado na LPE |
|---|---|
| A Visitou a Ásia? | yes |
| S Fumante? | no |
| T Tem tuberculose | yes |
| L Tem câncer de pulmão | yes |
| B Tem bronquite | yes |
| E Tuberculose ou câncer | yes |
| D Dispneia? | no |

Um não fumante que voltou da Ásia com tuberculose *e* câncer de pulmão, e bronquite, mas sem dispneia. Histórias
impossíveis, como tuberculose com `E = no`, ficam de fora: a LPE é a história menos provável que ainda pode
acontecer. Ela é mesmo muito improvável:

| Probabilidade | LPE |
|---|---|
| A LPE e X = yes | 0,00000735 % |

## Problemas conhecidos

- [#531](https://github.com/UnBBayes/unbbayes/issues/531): com o plug-in instalado, abrir um arquivo `.net`
  pergunta qual de dois leitores usar; mantenha **NET**.
- [#532](https://github.com/UnBBayes/unbbayes/issues/532): o diálogo **Opções Globais** corta nomes longos de
  algoritmos e lista os algoritmos numa ordem diferente a cada vez.
- [#534](https://github.com/UnBBayes/unbbayes/issues/534): os nomes e textos do plug-in (*Maximum a
  Posteriori*, *Select the nodes to consider*, a LPE na barra de status) estão em inglês em qualquer idioma.
- [#537](https://github.com/UnBBayes/unbbayes/issues/537): *Junction Tree Least PE* também imprime a LPE, com a
  data, na saída padrão.

## Próximos passos

- [Find the most probable explanation with the API](../tutorials/most-probable-explanation-api.md) (em inglês):
  as mesmas perguntas em código Java.
