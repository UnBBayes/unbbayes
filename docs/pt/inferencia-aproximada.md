# Inferência aproximada: amostragem lógica, ponderação pela verossimilhança e Gibbs

A árvore de junção, que o UnBBayes usa por padrão, dá probabilidades *exatas*. Em redes grandes ou muito
conectadas ela pode precisar de memória demais. Os algoritmos de amostragem trocam exatidão por tamanho:
simulam muitos casos a partir da rede e *estimam* cada probabilidade contando. Este tutorial roda os três
plug-ins de amostragem na rede *Asia* e compara cada estimativa com o valor exato: a **amostragem lógica**
simula casos, a **ponderação pela verossimilhança** (*likelihood weighting*) responde a uma pergunta com
evidência e a **amostragem de Gibbs** responde a ela com cadeias de Markov, e confere a própria resposta. Leva
uns quinze minutos.

*In English: [Approximate inference](../tutorials/approximate-inference.md).
Sem o editor, em código Java: [Inferência aproximada com a API](inferencia-aproximada-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): este tutorial usa a mesma rede e a mesma pergunta, a chance de
câncer de pulmão depois de um raio X positivo (exatamente 48,87 %). Os nomes de menus e botões abaixo são os
da interface em português; entre parênteses, os da interface em inglês.

<!-- tutorial-test: unbbayes.docs.ApproximateInferencePageTest -->
<!-- The test redoes every step with the same seed as the screenshots, then reads the three tables and the
     samples excerpt from this page and from docs/tutorials/approximate-inference.md and checks them (#416, #443). -->

!!! success "Verificado por um teste"
    Cada número desta página é verificado a cada build por
    [`ApproximateInferencePageTest`](../../modules/unbbayes.simulation.sampling.GibbsSampling/src/test/java/unbbayes/docs/ApproximateInferencePageTest.java):
    os valores exatos contra a árvore de junção, os valores amostrados amostrando de novo com a mesma
    semente, e a distância entre eles contra a tolerância que a página informa.

## Instale os plug-ins de amostragem

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe estes três ZIPs e
descompacte cada um na pasta `plugins/` da sua pasta do UnBBayes:

- `unbbayes.simulation.montecarlo.sampling-<versão>-dist.zip`: amostragem lógica. Os outros dois precisam dele.
- `unbbayes.simulation.likelihoodweighting.inference-<versão>-dist.zip`: ponderação pela verossimilhança.
- `unbbayes.simulation.sampling.GibbsSampling-<versão>-dist.zip`: amostragem de Gibbs.

Abra o UnBBayes de novo. Aparece um menu **Amostragem** (*Sampling*) com **Amostragem lógica** (*Logic
Sampling*), **Ponderação pela verossimilhança** (*Likelihood Weighting Sampling*) e **Amostragem de Gibbs**
(*Gibbs Sampling*), e a janela **Opções Globais** (*Global Option*) do editor de redes passa a listar
**Ponderação pela verossimilhança** (*Likelihood weighting*) e **Gibbs** ao lado de **Árvore de junção**
(*Junction tree*).

## Números aleatórios e esta página

A amostragem sorteia números aleatórios, então duas execuções dão resultados um pouco diferentes. A interface
não tem opção para fixar a semente aleatória ([#551](https://github.com/UnBBayes/unbbayes/issues/551)), então
**os seus números vão ser um pouco diferentes dos daqui**. Para que esta página e as imagens sejam as mesmas a
cada build, o programa que tira as imagens fixa a semente 417 dentro do UnBBayes, e o teste usa a mesma
semente. Em Java você mesmo pode fixá-la: veja [a página da API](inferencia-aproximada-api.md).

Quão longe dos exatos podem ficar os seus números? Cada tabela informa uma tolerância. Ela vem de 200
execuções com 200 sementes diferentes: a tolerância fica um pouco acima da maior diferença vista nessas
execuções, então a sua execução deve ficar dentro dela.

## 1. Simule casos com a amostragem lógica

A amostragem lógica (também chamada amostragem direta ou de Monte Carlo) sorteia um caso de cada vez: primeiro
os nós sem pais, pelas suas probabilidades, depois cada filho pela sua tabela, dados os estados que acabaram de
sair para os pais. Cada caso é um paciente que a rede poderia produzir.

1. Escolha **Amostragem > Amostragem lógica** (*Sampling > Logic Sampling*).
2. Na janela de arquivos, abra `asia.net` (na pasta `examples/bn/net/` da sua pasta do UnBBayes).
3. A janela **Simulação Monte Carlo** (*Sampling / Simulation*) pede o **Número de casos** (*Sample size*).
   Digite `10000` e clique em **OK**.

![A janela Simulação Monte Carlo: Número de casos 10000 e um botão OK](../assets/tutorials/approximate-inference-pt/light/01-sample-size.png#only-light)
![A janela Simulação Monte Carlo: Número de casos 10000 e um botão OK](../assets/tutorials/approximate-inference-pt/dark/01-sample-size.png#only-dark)

4. Na janela para salvar, dê o nome `samples.txt` e clique em **Salvar**. O UnBBayes diz
   *Arquivo com amostragem dos estados salvo com sucesso*; clique em **OK**, e a janela **Simulação Monte
   Carlo** se fecha.

![A mensagem: Arquivo com amostragem dos estados salvo com sucesso](../assets/tutorials/approximate-inference-pt/light/02-saved.png#only-light)
![A mensagem: Arquivo com amostragem dos estados salvo com sucesso](../assets/tutorials/approximate-inference-pt/dark/02-saved.png#only-dark)

`samples.txt` tem uma coluna por nó, na ordem em que foram sorteados (pais primeiro), e um caso por linha,
separados por tabulações:

```text title="samples.txt (primeiras linhas)"
A	S	B	L	T	E	X	D
no	no	no	no	no	no	no	no
yes	yes	yes	no	no	no	no	yes
no	yes	no	no	no	no	no	no
```

Abra o arquivo numa planilha e conte, para cada nó, os casos com `yes`. A parcela de casos fica perto da
probabilidade exata:

| Nó | Exato | Nos casos |
|---|---|---|
| A | 1,00 % | 0,93 % |
| S | 50,00 % | 49,02 % |
| T | 1,04 % | 0,76 % |
| L | 5,50 % | 5,33 % |
| B | 45,00 % | 45,21 % |
| E | 6,48 % | 6,06 % |
| X | 11,03 % | 10,44 % |
| D | 43,60 % | 43,52 % |

**Tolerância: 2 pontos.** Com 10.000 casos, uma parcela tem erro padrão de no máximo 0,5 ponto (para uma
probabilidade de 50 %); nas 200 execuções a maior diferença foi de 1,63 ponto. Dez vezes mais casos deixam o
erro umas três vezes menor.

Um arquivo assim também é um conjunto de dados: você pode [aprender uma rede a partir dele](aprendizagem.md)
e ver o quanto a rede aprendida se aproxima da *Asia*. **Ponderação pela verossimilhança** e **Amostragem de
Gibbs**, no mesmo menu, gravam o mesmo tipo de arquivo com o seu próprio algoritmo.

A amostragem lógica também responde a uma pergunta com evidência, guardando só os casos que concordam com ela.
Mas só 11 % dos casos têm `X = yes`, então 89 % do trabalho vai fora, e com uma evidência mais rara quase todo.
Os dois algoritmos seguintes não jogam casos fora.

## 2. Ponderação pela verossimilhança

A ponderação pela verossimilhança não sorteia os nós de evidência: ela os fixa no estado observado, sorteia os
outros nós como a amostragem lógica e dá a cada caso um *peso*, a probabilidade da evidência dados os estados
sorteados para os seus pais. Um caso com `E = yes` recebe peso 0,98, porque `P(X = yes | E = yes) = 0,98`; um
caso com `E = no` recebe 0,05. A estimativa de uma probabilidade é a parcela ponderada dos casos.

A evidência também pode dizer que um nó **não** está em um estado: segure **Ctrl** (**⌘** no Mac) e dê um duplo clique no
estado. Esse nó é sorteado entre os outros estados, e o peso é a soma das probabilidades deles. Por exemplo, se X não é
`yes`, a probabilidade de L ser `yes` é de apenas 0,12 %.

A **evidência incerta** dá um número a cada estado, em vez de escolher um. O nó é então sorteado em proporção às suas
probabilidades vezes esses números, e o peso é a soma dos produtos. Se os números dependem de outros nós, use a ponderação
pela verossimilhança ou a árvore de junção: a amostragem de Gibbs recusa essa evidência com uma mensagem.

!!! warning "UnBBayes 4: números errados para esses dois tipos de evidência"
    Até o UnBBayes 4.54.0, a ponderação pela verossimilhança e a amostragem de Gibbs tomavam "não `yes`" por "`yes`", e a
    evidência incerta pelo primeiro estado, sem aviso ([#4260](https://github.com/UnBBayes/unbbayes/issues/4260)): com "X não é
    `yes`", L fica em `yes` com cerca de 49 %. Para essa evidência, use a árvore de junção nessas versões.

1. Abra `asia.net` (**Arquivo > Abrir...**, *File > Open...*).
2. Clique no botão **Opções Globais** (*Global Option*, a engrenagem na barra de ferramentas do editor). Na aba
   **Algoritmo de Inferência** (*Inference Algorithm*), escolha **Ponderação pela verossimilhança**
   (*Likelihood weighting*). Mantenha o tamanho da amostra, 100000, e clique em **Confirmar** (*Confirm*).

![A janela Opções Globais: Ponderação pela verossimilhança escolhida, tamanho da amostra 100000](../assets/tutorials/approximate-inference-pt/light/03-options-lw.png#only-light)
![A janela Opções Globais: Ponderação pela verossimilhança escolhida, tamanho da amostra 100000](../assets/tutorials/approximate-inference-pt/dark/03-options-lw.png#only-dark)

3. Clique em **Compilar rede bayesiana** (*Compile Bayesian Network*). O UnBBayes sorteia 100.000 casos em
   vez de montar uma árvore de junção.
4. Na árvore de evidências, sob **X**, dê um duplo clique em **yes** e clique em **Propagar as evidências**
   (*Propagate evidence*). O UnBBayes sorteia de novo, com a evidência.

![Depois de X = yes e Propagar as evidências com ponderação pela verossimilhança: L fica em yes com 48,82%](../assets/tutorials/approximate-inference-pt/light/04-lw.png#only-light)
![Depois de X = yes e Propagar as evidências com ponderação pela verossimilhança: L fica em yes com 48,82%](../assets/tutorials/approximate-inference-pt/dark/04-lw.png#only-dark)

A probabilidade de `yes` de cada nó dado `X = yes`:

| Nó | Exato | Ponderação pela verossimilhança |
|---|---|---|
| A | 1,32 % | 1,38 % |
| S | 68,78 % | 69,25 % |
| T | 9,24 % | 9,29 % |
| L | 48,87 % | **48,82 %** |
| B | 50,63 % | 50,34 % |
| E | 57,60 % | 57,63 % |
| D | 64,08 % | 63,57 % |

**Tolerância: 1,5 ponto.** Nas 200 execuções a maior diferença foi de 1,13 ponto. Os pesos deixam a estimativa
mais ruidosa do que 100.000 casos sem peso deixariam, porque poucos casos pesados contam mais que muitos leves;
quanto mais rara a evidência, mais ruído.

A amostragem para depois de 60 segundos, mesmo que faltem amostras. A linha de status então avisa, por exemplo *A amostragem
parou depois de 60 segundos. Amostras: 1.234.567 de 3.000.000*, e os números vêm das amostras que foram sorteadas.

!!! warning "UnBBayes 4: números errados depois de 60 segundos"
    Até o UnBBayes 4.54.0, as amostras que não foram sorteadas a tempo contavam como casos com todos os nós no primeiro
    estado. Os números saíam errados, sem aviso ([#4259](https://github.com/UnBBayes/unbbayes/issues/4259)). Se **Compilar
    rede bayesiana** ou **Propagar as evidências** levar 60 segundos ou mais nessas versões, escolha uma amostra menor.

## 3. Amostragem de Gibbs

A amostragem de Gibbs é uma cadeia de Markov: começa de um caso que concorda com a evidência e então muda um nó
de cada vez, sorteando o novo estado dados os estados atuais do seu *cobertor de Markov* (os pais, os filhos e
os outros pais dos filhos). Depois de muitos passos, a cadeia visita cada caso mais ou menos na proporção da sua
probabilidade, se conseguir chegar a todos os casos.

A *Asia* tem uma armadilha para uma cadeia assim. O nó **E**, *Tuberculose ou câncer*, é `yes` exatamente quando
T ou L é `yes`: um nó *determinístico*, com probabilidades 0 e 1. A partir de um caso com `T = no`, `L = no` e
`E = no`, a cadeia não consegue mudar L sozinho (dado `E = no`, L tem de ser `no`), nem mudar E enquanto T e L
estão em `no`. Uma cadeia que muda um nó de cada vez fica onde começou, qualquer que seja o tamanho da amostra.
Antes da versão 1.3 do plug-in era isso que acontecia: o câncer de pulmão saía com 0 % na maioria das execuções,
sem aviso ([#550](https://github.com/UnBBayes/unbbayes/issues/550)).

Agora o UnBBayes evita a armadilha de três formas:

- **Blocos.** Cada passo sorteia um nó *junto com* os seus filhos sem evidência, e com os outros pais dos seus
  filhos com evidência, a partir da distribuição conjunta deles. L e E mudam juntos, então a cadeia passa de
  `L = no, E = no` para `L = yes, E = yes` num só passo.
- **Várias cadeias.** Quatro cadeias começam de casos diferentes que concordam com a evidência. A primeira
  metade de cada cadeia é descartada (o *aquecimento*, *burn-in*), porque ainda lembra o ponto de partida.
- **Uma verificação.** As cadeias precisam concordar. O UnBBayes as compara com a estatística *R-hat* (1 quando
  concordam, maior quando não) e mede o *erro padrão* de cada estimativa. Ele para de amostrar quando o R-hat
  é no máximo 1,01 e todo erro padrão é no máximo meio ponto, ou ao chegar ao tamanho da amostra, um limite
  superior.

1. Clique em **Retornar ao modo de edição** (*Return to edit mode*, o lápis na barra de ferramentas).
2. Clique em **Opções Globais** e escolha **Gibbs**. Mantenha os valores padrão: tamanho da amostra 1000000 (um
   limite superior) e 4 cadeias. Clique em **Confirmar**.

![A janela Opções Globais: Gibbs escolhido, tamanho da amostra 1000000, 4 cadeias](../assets/tutorials/approximate-inference-pt/light/05-options-gibbs.png#only-light)
![A janela Opções Globais: Gibbs escolhido, tamanho da amostra 1000000, 4 cadeias](../assets/tutorials/approximate-inference-pt/dark/05-options-gibbs.png#only-dark)

3. Clique em **Compilar rede bayesiana**, dê um duplo clique em **yes** sob **X** e clique em **Propagar as
   evidências**.

![Depois de X = yes e Propagar as evidências com Gibbs: L fica em yes com 48,7%](../assets/tutorials/approximate-inference-pt/light/06-gibbs.png#only-light)
![Depois de X = yes e Propagar as evidências com Gibbs: L fica em yes com 48,7%](../assets/tutorials/approximate-inference-pt/dark/06-gibbs.png#only-dark)

A probabilidade de `yes` de cada nó dado `X = yes`:

| Nó | Exato | Gibbs |
|---|---|---|
| A | 1,32 % | 1,31 % |
| S | 68,78 % | 68,75 % |
| T | 9,24 % | 9,06 % |
| L | 48,87 % | **48,70 %** |
| B | 50,63 % | 50,67 % |
| E | 57,60 % | 57,50 % |
| D | 64,08 % | 63,97 % |

**Tolerância: 2 pontos.** Nas 200 execuções a maior diferença foi de 1,49 ponto, e as cadeias concordaram em
todas. Na *Asia* elas param muito antes do limite superior, em poucos centésimos de segundo.

Se as cadeias não concordarem, ou se uma estimativa ainda estiver incerta demais quando o tamanho da amostra
acabar, o UnBBayes mostra um aviso, *A amostragem de Gibbs não convergiu: estas probabilidades podem estar
erradas*, com o maior R-hat e o maior erro padrão. Aí aumente o tamanho da amostra, ou use a árvore de junção.

O campo **Cadeias** das **Opções Globais** também aceita 1: isso roda a cadeia única do plug-in antigo, um nó de
cada vez, sem blocos nem verificação. Experimente na *Asia*: o câncer de pulmão volta para 0 %, e nenhum aviso
diz isso.

## Qual usar

- **Árvore de junção** sempre que couber na memória: é exata e, na *Asia*, instantânea.
- **Ponderação pela verossimilhança** para redes grandes em que a evidência não é rara demais. Aumente o tamanho
  da amostra até os números pararem de mudar.
  Se nenhuma amostra concordar com a evidência, ela avisa que a evidência é impossível ou rara demais, e não mostra números.
- **Gibbs** para redes grandes, também com nós determinísticos ou evidência rara. Se ela avisar que não
  convergiu, aumente o tamanho da amostra.
- **Amostragem lógica** para gerar dados a partir de uma rede, para testes ou para aprendizagem.

## Problemas conhecidos

- [#551](https://github.com/UnBBayes/unbbayes/issues/551): a interface não tem opção de semente, então não dá
  para repetir uma execução.

## Próximos passos

- [Inferência aproximada com a API](inferencia-aproximada-api.md): os mesmos três
  algoritmos em código Java, com semente fixa.
- [Aprender uma rede a partir de dados](aprendizagem.md).
